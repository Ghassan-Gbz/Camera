package com.gbz.spycamera.security

import android.net.Uri
import android.util.Base64
import com.gbz.spycamera.domain.ConnectionMethod
import com.gbz.spycamera.domain.DEFAULT_STREAM_PORT
import com.gbz.spycamera.domain.PairingPayload
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Provides CSPRNG pairing codes, session tokens, AES-256-GCM encryption for local
 * streaming frames/control packets, and QR pairing URI encoding/decoding.
 */
object SessionCrypto {
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private val secureRandom = SecureRandom()

    fun generatePairingCode(): String {
        val code = secureRandom.nextInt(900_000) + 100_000
        return code.toString()
    }

    fun generateSessionToken(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    fun tokenFingerprint(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString("") { "%02X".format(it) }
    }

    fun deriveKey(pairingCode: String, sessionToken: String): SecretKey {
        val material = "$pairingCode:$sessionToken:GBZ-SPY-CAMERA-V1".toByteArray(Charsets.UTF_8)
        val sha256 = MessageDigest.getInstance("SHA-256").digest(material)
        return SecretKeySpec(sha256, "AES")
    }

    fun encrypt(plaintext: ByteArray, key: SecretKey): ByteArray {
        val iv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)
        return ByteArray(iv.size + ciphertext.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(ciphertext, 0, this, iv.size, ciphertext.size)
        }
    }

    fun decrypt(payload: ByteArray, key: SecretKey): ByteArray {
        require(payload.size > GCM_IV_LENGTH) { "Encrypted payload too short" }
        val iv = payload.copyOfRange(0, GCM_IV_LENGTH)
        val ciphertext = payload.copyOfRange(GCM_IV_LENGTH, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(
            a.toByteArray(Charsets.UTF_8),
            b.toByteArray(Charsets.UTF_8)
        )
    }

    fun encodePairingUri(payload: PairingPayload): String {
        return Uri.Builder()
            .scheme("gbzspy")
            .authority("pair")
            .appendQueryParameter("host", payload.host)
            .appendQueryParameter("port", payload.port.toString())
            .appendQueryParameter("code", payload.code)
            .appendQueryParameter("token", payload.token)
            .appendQueryParameter("name", payload.name)
            .appendQueryParameter("transport", payload.transport.name)
            .build()
            .toString()
    }

    fun decodePairingUri(raw: String): PairingPayload? {
        return runCatching {
            val uri = Uri.parse(raw)
            if (uri.scheme != "gbzspy" || uri.host != "pair") return null
            val host = uri.getQueryParameter("host")?.takeIf { it.isNotBlank() } ?: return null
            val code = uri.getQueryParameter("code")?.takeIf { it.length == 6 && it.all(Char::isDigit) } ?: return null
            val token = uri.getQueryParameter("token")?.takeIf { it.length >= 16 } ?: return null
            val port = uri.getQueryParameter("port")?.toIntOrNull()?.takeIf { it in 1024..65535 } ?: DEFAULT_STREAM_PORT
            val name = uri.getQueryParameter("name")?.takeIf { it.isNotBlank() } ?: "GBZ Camera"
            val transport = runCatching {
                ConnectionMethod.valueOf(uri.getQueryParameter("transport") ?: "WIFI_DIRECT")
            }.getOrDefault(ConnectionMethod.WIFI_DIRECT)
            PairingPayload(host = host, port = port, code = code, token = token, name = name, transport = transport)
        }.getOrNull()
    }
}
