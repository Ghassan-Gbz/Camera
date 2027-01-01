package com.gbz.spycamera.networking

import com.gbz.spycamera.domain.ConnectionQuality
import com.gbz.spycamera.domain.ControlCommand
import com.gbz.spycamera.domain.StreamMetrics
import com.gbz.spycamera.security.SessionCrypto
import com.gbz.spycamera.streaming.StreamProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import javax.crypto.SecretKey

/**
 * Viewer-side encrypted TCP streaming client with live FPS, bitrate, and RTT latency calculation.
 */
class StreamClient(
    private val scope: CoroutineScope,
    private val onConnected: () -> Unit,
    private val onVideoConfig: (ByteArray) -> Unit,
    private val onVideoFrame: (ByteArray) -> Unit,
    private val onMetrics: (StreamMetrics) -> Unit,
    private val onError: (String) -> Unit,
    private val onDisconnected: () -> Unit
) {
    private val json = Json { ignoreUnknownKeys = true }
    private var socket: Socket? = null
    private var output: DataOutputStream? = null
    private var sessionKey: SecretKey? = null
    private var readJob: Job? = null
    private var pingJob: Job? = null
    private var framesInWindow = 0
    private var bytesInWindow = 0
    private var windowStartMs = 0L
    private var lastLatencyMs = 0

    fun connect(
        host: String,
        port: Int,
        pairingCode: String,
        sessionToken: String,
        viewerName: String,
        width: Int,
        height: Int
    ) {
        disconnect()
        readJob = scope.launch(Dispatchers.IO) {
            runCatching {
                val sock = Socket().apply {
                    tcpNoDelay = true
                    connect(InetSocketAddress(host, port), 5_000)
                }
                socket = sock
                val input = DataInputStream(sock.getInputStream())
                val out = DataOutputStream(sock.getOutputStream())
                output = out

                val authPayload = "$pairingCode|$sessionToken|$viewerName".toByteArray(Charsets.UTF_8)
                StreamProtocol.writePacket(out, StreamProtocol.PacketType.AUTH_REQ, authPayload)

                val response = StreamProtocol.readPacket(input)
                    ?: throw IllegalStateException("No authentication response from camera device")
                if (response.type != StreamProtocol.PacketType.AUTH_OK) {
                    val reason = String(response.payload, Charsets.UTF_8)
                    throw IllegalStateException("Connection rejected: $reason")
                }

                val key = SessionCrypto.deriveKey(pairingCode, sessionToken)
                sessionKey = key
                windowStartMs = System.currentTimeMillis()
                onConnected()
                startPingLoop(out)

                while (isActive) {
                    val packet = StreamProtocol.readPacket(input) ?: break
                    when (packet.type) {
                        StreamProtocol.PacketType.VIDEO_CONFIG -> {
                            onVideoConfig(SessionCrypto.decrypt(packet.payload, key))
                        }
                        StreamProtocol.PacketType.VIDEO_FRAME -> {
                            val raw = SessionCrypto.decrypt(packet.payload, key)
                            onVideoFrame(raw)
                            framesInWindow++
                            bytesInWindow += raw.size
                            reportMetrics(width, height)
                        }
                        StreamProtocol.PacketType.PONG -> {
                            if (packet.payload.size == 8) {
                                val sent = ByteBuffer.wrap(packet.payload).long
                                lastLatencyMs = (System.currentTimeMillis() - sent).toInt().coerceAtLeast(1)
                            }
                        }
                        StreamProtocol.PacketType.DISCONNECT -> break
                        else -> Unit
                    }
                }
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Unable to connect to camera device")
            }
            disconnect()
        }
    }

    private fun startPingLoop(out: DataOutputStream) {
        pingJob?.cancel()
        pingJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                runCatching {
                    val now = ByteBuffer.allocate(8).putLong(System.currentTimeMillis()).array()
                    StreamProtocol.writePacket(out, StreamProtocol.PacketType.PING, now)
                }
                delay(1_500)
            }
        }
    }

    private fun reportMetrics(width: Int, height: Int) {
        val elapsed = System.currentTimeMillis() - windowStartMs
        if (elapsed >= 1_000L) {
            val fps = ((framesInWindow * 1_000L) / elapsed).toInt()
            val kbps = ((bytesInWindow * 8L) / elapsed).toInt()
            val quality = when {
                lastLatencyMs in 1..45 && fps >= 22 -> ConnectionQuality.EXCELLENT
                lastLatencyMs in 1..95 && fps >= 16 -> ConnectionQuality.GOOD
                lastLatencyMs in 1..180 -> ConnectionQuality.FAIR
                else -> ConnectionQuality.POOR
            }
            onMetrics(
                StreamMetrics(
                    width = width,
                    height = height,
                    fps = fps,
                    bitrateKbps = kbps,
                    latencyMs = lastLatencyMs,
                    quality = quality
                )
            )
            framesInWindow = 0
            bytesInWindow = 0
            windowStartMs = System.currentTimeMillis()
        }
    }

    fun sendControlCommand(command: ControlCommand) {
        val out = output ?: return
        val key = sessionKey ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val payload = json.encodeToString(command).toByteArray(Charsets.UTF_8)
                StreamProtocol.writePacket(out, StreamProtocol.PacketType.CONTROL, SessionCrypto.encrypt(payload, key))
            }
        }
    }

    fun disconnect() {
        pingJob?.cancel()
        pingJob = null
        readJob?.cancel()
        readJob = null
        runCatching {
            output?.let { StreamProtocol.writePacket(it, StreamProtocol.PacketType.DISCONNECT, ByteArray(0)) }
        }
        runCatching { socket?.close() }
        socket = null
        output = null
        sessionKey = null
        onDisconnected()
    }
}
