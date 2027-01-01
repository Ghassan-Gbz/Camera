package com.gbz.spycamera

import com.gbz.spycamera.streaming.StreamProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

class StreamProtocolTest {
    @Test
    fun roundTripsPacketWithMagicAndPayload() {
        val outBytes = ByteArrayOutputStream()
        val payload = "GBZ-TEST-FRAME".toByteArray(Charsets.UTF_8)
        StreamProtocol.writePacket(DataOutputStream(outBytes), StreamProtocol.PacketType.VIDEO_FRAME, payload)

        val decoded = StreamProtocol.readPacket(DataInputStream(ByteArrayInputStream(outBytes.toByteArray())))
        assertNotNull(decoded)
        assertEquals(StreamProtocol.PacketType.VIDEO_FRAME, decoded!!.type)
        assertArrayEquals(payload, decoded.payload)
    }

    @Test
    fun rejectsCorruptedMagicHeader() {
        val bad = byteArrayOf(0, 1, 2, 3, 1, 5, 0, 0, 0, 0)
        val decoded = StreamProtocol.readPacket(DataInputStream(ByteArrayInputStream(bad)))
        assertNull(decoded)
    }
}
