package com.lagradost.cloudstream3.extractors.helper

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * CloudStream-compatible OpenSSL / CryptoJS AES helper used by plugins such as StreamPlay and Donghuastream.
 */
object AesHelper {
    private val SALTED_PREFIX = "Salted__".toByteArray(Charsets.US_ASCII)

    suspend fun cryptoAESHandler(
        data: String,
        pass: ByteArray,
        encrypt: Boolean = true,
        padding: Boolean = true
    ): String? = withContext(Dispatchers.Default) {
        runCatching {
            val transformation = if (padding) "AES/CBC/PKCS5Padding" else "AES/CBC/NoPadding"
            if (encrypt) {
                val salt = ByteArray(8)
                java.security.SecureRandom().nextBytes(salt)
                val (key, iv) = deriveKeyAndIv(pass, salt)
                val cipher = Cipher.getInstance(transformation)
                cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
                val encrypted = cipher.doFinal(data.toByteArray(Charsets.UTF_8))
                val combined = SALTED_PREFIX + salt + encrypted
                runCatching { Base64.encodeToString(combined, Base64.NO_WRAP) }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?: java.util.Base64.getEncoder().encodeToString(combined)
            } else {
                val cleanData = data.filterNot { it.isWhitespace() }
                val decoded = runCatching { Base64.decode(cleanData, Base64.DEFAULT) }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() || cleanData.isEmpty() }
                    ?: java.util.Base64.getDecoder().decode(cleanData)
                if (decoded.size >= 16 &&
                    decoded.copyOfRange(0, SALTED_PREFIX.size).contentEquals(SALTED_PREFIX)
                ) {
                    val salt = decoded.copyOfRange(8, 16)
                    val cipherBytes = decoded.copyOfRange(16, decoded.size)
                    val (key, iv) = deriveKeyAndIv(pass, salt)
                    val cipher = Cipher.getInstance(transformation)
                    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
                    val plain = cipher.doFinal(cipherBytes)
                    String(plain, Charsets.UTF_8).trimEnd('\u0000')
                } else {
                    // Fallback: raw 16/32-byte key directly when unsalted
                    val keyBytes = if (pass.size in listOf(16, 24, 32)) pass else MessageDigest.getInstance("MD5").digest(pass)
                    val ivBytes = ByteArray(16)
                    val cipher = Cipher.getInstance(transformation)
                    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(ivBytes))
                    String(cipher.doFinal(decoded), Charsets.UTF_8).trimEnd('\u0000')
                }
            }
        }.getOrNull()
    }

    suspend fun cryptoAESHandler(
        data: String,
        pass: String,
        encrypt: Boolean = true,
        padding: Boolean = true
    ): String? = cryptoAESHandler(data, pass.toByteArray(Charsets.UTF_8), encrypt, padding)

    private fun deriveKeyAndIv(password: ByteArray, salt: ByteArray): Pair<ByteArray, ByteArray> {
        val md5 = MessageDigest.getInstance("MD5")
        val derived = ByteArray(48)
        var block: ByteArray? = null
        var offset = 0
        while (offset < derived.size) {
            md5.reset()
            if (block != null) md5.update(block)
            md5.update(password)
            md5.update(salt)
            block = md5.digest()
            val copyLen = minOf(block.size, derived.size - offset)
            System.arraycopy(block, 0, derived, offset, copyLen)
            offset += copyLen
        }
        return derived.copyOfRange(0, 32) to derived.copyOfRange(32, 48)
    }
}
