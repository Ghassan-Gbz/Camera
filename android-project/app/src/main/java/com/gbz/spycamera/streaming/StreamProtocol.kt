package com.gbz.spycamera.streaming

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/**
 * Binary framed TCP protocol for low-latency encrypted streaming over local Wi-Fi / Wi-Fi Direct.
 * Header: 4-byte magic ("GBZS") | 1-byte version | 1-byte PacketType | 4-byte payload length
 */
object StreamProtocol {
    val MAGIC = byteArrayOf('G'.code.toByte(), 'B'.code.toByte(), 'Z'.code.toByte(), 'S'.code.toByte())
    const val VERSION: Byte = 1
    const val MAX_PACKET_BYTES = 4 * 1024 * 1024

    enum class PacketType(val code: Byte) {
        AUTH_REQ(1),
        AUTH_OK(2),
        AUTH_FAIL(3),
        VIDEO_CONFIG(4),
        VIDEO_FRAME(5),
        CONTROL(6),
        PING(7),
        PONG(8),
        DISCONNECT(9);

        companion object {
            fun fromCode(code: Byte): PacketType? = entries.firstOrNull { it.code == code }
        }
    }

    data class Packet(val type: PacketType, val payload: ByteArray)

    @Throws(IOException::class)
    fun writePacket(out: DataOutputStream, type: PacketType, payload: ByteArray) {
        require(payload.size <= MAX_PACKET_BYTES) { "Packet exceeds maximum size" }
        synchronized(out) {
            out.write(MAGIC)
            out.writeByte(VERSION.toInt())
            out.writeByte(type.code.toInt())
            out.writeInt(payload.size)
            if (payload.isNotEmpty()) {
                out.write(payload)
            }
            out.flush()
        }
    }

    @Throws(IOException::class)
    fun readPacket(input: DataInputStream): Packet? {
        val magic = ByteArray(4)
        input.readFully(magic)
        if (!magic.contentEquals(MAGIC)) return null
        val version = input.readByte()
        if (version != VERSION) return null
        val type = PacketType.fromCode(input.readByte()) ?: return null
        val length = input.readInt()
        if (length < 0 || length > MAX_PACKET_BYTES) return null
        val payload = ByteArray(length)
        if (length > 0) {
            input.readFully(payload)
        }
        return Packet(type, payload)
    }
}
