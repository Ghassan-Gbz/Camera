package com.gbz.spycamera.networking

import com.gbz.spycamera.domain.ControlCommand
import com.gbz.spycamera.domain.DEFAULT_STREAM_PORT
import com.gbz.spycamera.security.SessionCrypto
import com.gbz.spycamera.streaming.StreamProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import java.net.Socket
import javax.crypto.SecretKey

/**
 * Camera-side TCP streaming server. Requires explicit owner approval and matching
 * pairing code + session token before encrypting and relaying H.264 frames.
 */
class StreamServer(
    private val port: Int = DEFAULT_STREAM_PORT,
    private val scope: CoroutineScope,
    private val onViewerApprovalNeeded: suspend (remoteAddress: String, deviceName: String) -> Boolean,
    private val onViewerConnected: (deviceName: String, remoteAddress: String) -> Unit,
    private val onViewerDisconnected: () -> Unit,
    private val onControlCommand: (ControlCommand) -> Unit
) {
    private val json = Json { ignoreUnknownKeys = true }
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var clientOut: DataOutputStream? = null
    private var sessionKey: SecretKey? = null
    private var serverJob: Job? = null
    private var expectedCode: String = ""
    private var expectedToken: String = ""
    private var cachedConfig: ByteArray? = null

    fun start(pairingCode: String, sessionToken: String) {
        stop()
        expectedCode = pairingCode
        expectedToken = sessionToken

        serverJob = scope.launch(Dispatchers.IO) {
            runCatching {
                val socket = ServerSocket(port).apply { reuseAddress = true }
                serverSocket = socket
                while (isActive) {
                    val incoming = socket.accept()
                    handleClient(incoming)
                }
            }
        }
    }

    private suspend fun handleClient(socket: Socket) {
        val input = DataInputStream(socket.getInputStream())
        val output = DataOutputStream(socket.getOutputStream())
        val remoteIp = socket.inetAddress.hostAddress ?: "Unknown"

        val authPacket = runCatching { StreamProtocol.readPacket(input) }.getOrNull()
        if (authPacket == null || authPacket.type != StreamProtocol.PacketType.AUTH_REQ) {
            socket.close()
            return
        }

        val parts = String(authPacket.payload, Charsets.UTF_8).split("|")
        val providedCode = parts.getOrNull(0).orEmpty()
        val providedToken = parts.getOrNull(1).orEmpty()
        val viewerName = parts.getOrNull(2)?.ifBlank { "GBZ Viewer" } ?: "GBZ Viewer"

        val codeOk = SessionCrypto.constantTimeEquals(providedCode, expectedCode)
        val tokenOk = SessionCrypto.constantTimeEquals(providedToken, expectedToken)
        if (!codeOk || !tokenOk) {
            StreamProtocol.writePacket(output, StreamProtocol.PacketType.AUTH_FAIL, "INVALID_CREDENTIALS".toByteArray())
            socket.close()
            return
        }

        val approved = onViewerApprovalNeeded(remoteIp, viewerName)
        if (!approved) {
            StreamProtocol.writePacket(output, StreamProtocol.PacketType.AUTH_FAIL, "OWNER_DENIED".toByteArray())
            socket.close()
            return
        }

        val key = SessionCrypto.deriveKey(expectedCode, expectedToken)
        sessionKey = key
        clientSocket = socket
        clientOut = output

        StreamProtocol.writePacket(output, StreamProtocol.PacketType.AUTH_OK, "READY".toByteArray())
        cachedConfig?.let { sendEncrypted(StreamProtocol.PacketType.VIDEO_CONFIG, it) }
        onViewerConnected(viewerName, remoteIp)

        runCatching {
            while (true) {
                val packet = StreamProtocol.readPacket(input) ?: break
                when (packet.type) {
                    StreamProtocol.PacketType.PING -> {
                        StreamProtocol.writePacket(output, StreamProtocol.PacketType.PONG, packet.payload)
                    }
                    StreamProtocol.PacketType.CONTROL -> {
                        val plaintext = SessionCrypto.decrypt(packet.payload, key)
                        val cmd = json.decodeFromString<ControlCommand>(String(plaintext, Charsets.UTF_8))
                        onControlCommand(cmd)
                    }
                    StreamProtocol.PacketType.DISCONNECT -> break
                    else -> Unit
                }
            }
        }

        disconnectClient()
    }

    fun sendVideoConfig(config: ByteArray) {
        cachedConfig = config
        sendEncrypted(StreamProtocol.PacketType.VIDEO_CONFIG, config)
    }

    fun sendVideoFrame(frame: ByteArray) {
        sendEncrypted(StreamProtocol.PacketType.VIDEO_FRAME, frame)
    }

    private fun sendEncrypted(type: StreamProtocol.PacketType, payload: ByteArray) {
        val out = clientOut ?: return
        val key = sessionKey ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val encrypted = SessionCrypto.encrypt(payload, key)
                StreamProtocol.writePacket(out, type, encrypted)
            }.onFailure {
                disconnectClient()
            }
        }
    }

    fun disconnectClient() {
        runCatching {
            clientOut?.let { StreamProtocol.writePacket(it, StreamProtocol.PacketType.DISCONNECT, ByteArray(0)) }
        }
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientOut = null
        sessionKey = null
        onViewerDisconnected()
    }

    fun stop() {
        disconnectClient()
        runCatching { serverSocket?.close() }
        serverSocket = null
        serverJob?.cancel()
        serverJob = null
    }

    @Suppress("unused")
    fun encodeControlAck(cmd: ControlCommand): String = json.encodeToString(cmd)
}
