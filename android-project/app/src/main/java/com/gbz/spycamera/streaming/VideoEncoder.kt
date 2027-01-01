package com.gbz.spycamera.streaming

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.os.Bundle
import androidx.camera.core.ImageProxy
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hardware-accelerated H.264 (video/avc) MediaCodec encoder converting CameraX YUV_420_888
 * frames into low-latency Annex-B NAL chunks with dynamic bitrate adjustment.
 */
class VideoEncoder(
    private val width: Int,
    private val height: Int,
    private val fps: Int,
    private var bitrateBps: Int,
    private val onConfig: (ByteArray) -> Unit,
    private val onEncodedFrame: (data: ByteArray, timestampUs: Long, isKeyFrame: Boolean) -> Unit
) {
    private var codec: MediaCodec? = null
    private val running = AtomicBoolean(false)
    private val bufferInfo = MediaCodec.BufferInfo()
    private var startTimeNs = 0L

    fun start() {
        if (running.getAndSet(true)) return
        startTimeNs = System.nanoTime()

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
            )
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
        }

        codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
            configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }
    }

    fun updateBitrate(newBitrateBps: Int) {
        bitrateBps = newBitrateBps.coerceIn(350_000, 6_000_000)
        val params = Bundle().apply {
            putInt(MediaCodec.PARAMETER_KEY_VIDEO_BITRATE, bitrateBps)
        }
        runCatching { codec?.setParameters(params) }
    }

    fun requestKeyFrame() {
        val params = Bundle().apply {
            putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
        }
        runCatching { codec?.setParameters(params) }
    }

    fun encodeFrame(image: ImageProxy) {
        val activeCodec = codec ?: return
        if (!running.get()) return

        runCatching {
            val inputIndex = activeCodec.dequeueInputBuffer(8_000L)
            if (inputIndex >= 0) {
                val inputBuffer = activeCodec.getInputBuffer(inputIndex) ?: return@runCatching
                inputBuffer.clear()
                val written = copyYuv420ToBuffer(image, inputBuffer)
                val ptsUs = (System.nanoTime() - startTimeNs) / 1_000L
                activeCodec.queueInputBuffer(inputIndex, 0, written, ptsUs, 0)
            }
            drainOutput(activeCodec)
        }
    }

    private fun drainOutput(activeCodec: MediaCodec) {
        while (running.get()) {
            val outputIndex = activeCodec.dequeueOutputBuffer(bufferInfo, 0L)
            when {
                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val fmt = activeCodec.outputFormat
                    val sps = fmt.getByteBuffer("csd-0")
                    val pps = fmt.getByteBuffer("csd-1")
                    if (sps != null && pps != null) {
                        val cfg = ByteArray(sps.remaining() + pps.remaining())
                        val spsCopy = sps.duplicate()
                        val ppsCopy = pps.duplicate()
                        val spsLen = spsCopy.remaining()
                        spsCopy.get(cfg, 0, spsLen)
                        ppsCopy.get(cfg, spsLen, ppsCopy.remaining())
                        onConfig(cfg)
                    }
                }
                outputIndex >= 0 -> {
                    val outBuf = activeCodec.getOutputBuffer(outputIndex)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val bytes = ByteArray(bufferInfo.size)
                        outBuf.get(bytes)
                        val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                        val isKey = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                        if (isConfig) {
                            onConfig(bytes)
                        } else {
                            onEncodedFrame(bytes, bufferInfo.presentationTimeUs, isKey)
                        }
                    }
                    activeCodec.releaseOutputBuffer(outputIndex, false)
                }
                else -> break
            }
        }
    }

    private fun copyYuv420ToBuffer(image: ImageProxy, dest: ByteBuffer): Int {
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yWidth = image.width
        val yHeight = image.height
        val uvWidth = yWidth / 2
        val uvHeight = yHeight / 2

        val initialPos = dest.position()
        val yBuf = yPlane.buffer.duplicate()
        for (row in 0 until yHeight) {
            val rowStart = row * yPlane.rowStride
            for (col in 0 until yWidth) {
                if (!dest.hasRemaining()) return dest.position() - initialPos
                dest.put(yBuf.get(rowStart + col * yPlane.pixelStride))
            }
        }

        // Write semi-planar NV12 (interleaved U/V) for broad hardware encoder compatibility
        val uBuf = uPlane.buffer.duplicate()
        val vBuf = vPlane.buffer.duplicate()
        for (row in 0 until uvHeight) {
            val uRow = row * uPlane.rowStride
            val vRow = row * vPlane.rowStride
            for (col in 0 until uvWidth) {
                if (dest.remaining() < 2) return dest.position() - initialPos
                dest.put(uBuf.get(uRow + col * uPlane.pixelStride))
                dest.put(vBuf.get(vRow + col * vPlane.pixelStride))
            }
        }
        return dest.position() - initialPos
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        codec = null
    }
}
