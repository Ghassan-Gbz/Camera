package com.gbz.spycamera.streaming

import android.media.MediaCodec
import android.media.MediaFormat
import android.view.Surface
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hardware-accelerated H.264 (video/avc) MediaCodec decoder rendering directly to a
 * SurfaceView surface for minimal memory overhead and low glass-to-glass latency.
 */
class VideoDecoder(
    private val surface: Surface,
    private val width: Int,
    private val height: Int
) {
    private var codec: MediaCodec? = null
    private val started = AtomicBoolean(false)
    private val bufferInfo = MediaCodec.BufferInfo()
    private var lastPtsUs = 0L

    fun start(csdData: ByteArray? = null) {
        if (started.getAndSet(true)) return
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            if (csdData != null && csdData.isNotEmpty()) {
                setByteBuffer("csd-0", ByteBuffer.wrap(csdData))
            }
            setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
        }
        codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
            configure(format, surface, null, 0)
            start()
        }
    }

    fun decodeFrame(frameBytes: ByteArray, timestampUs: Long = System.nanoTime() / 1_000L) {
        val activeCodec = codec ?: return
        if (!started.get()) return
        runCatching {
            val inputIndex = activeCodec.dequeueInputBuffer(8_000L)
            if (inputIndex >= 0) {
                val inputBuf = activeCodec.getInputBuffer(inputIndex) ?: return@runCatching
                inputBuf.clear()
                inputBuf.put(frameBytes)
                val pts = if (timestampUs > lastPtsUs) timestampUs else lastPtsUs + 33_333L
                lastPtsUs = pts
                activeCodec.queueInputBuffer(inputIndex, 0, frameBytes.size, pts, 0)
            }

            var outputIndex = activeCodec.dequeueOutputBuffer(bufferInfo, 0L)
            while (outputIndex >= 0) {
                activeCodec.releaseOutputBuffer(outputIndex, true)
                outputIndex = activeCodec.dequeueOutputBuffer(bufferInfo, 0L)
            }
        }
    }

    fun release() {
        if (!started.getAndSet(false)) return
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        codec = null
    }
}
