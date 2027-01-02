package com.zenkai.v2.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed (StrongBox/TEE where supported) AES-256-GCM encryption
 * using AndroidKeyStore. Generates a non-exportable 256-bit key on-device with
 * a fresh 12-byte random IV per encryption and no hardcoded secrets.
 */
object ZenkaiKeystoreCrypto {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "zenkai_v2_aes256_master"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_LEN_BYTES = 12
    private const val ENC_PREFIX = "zk_v2_gcm:"

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        fun buildSpec(useStrongBox: Boolean): KeyGenParameterSpec {
            val builder = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
            if (useStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                builder.setIsStrongBoxBacked(true)
            }
            return builder.build()
        }

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    generator.init(buildSpec(useStrongBox = true))
                    generator.generateKey()
                } catch (_: Throwable) {
                    generator.init(buildSpec(useStrongBox = false))
                    generator.generateKey()
                }
            } else {
                generator.init(buildSpec(useStrongBox = false))
                generator.generateKey()
            }
        } catch (e: Throwable) {
            generator.init(buildSpec(useStrongBox = false))
            generator.generateKey()
        }
    }

    @Synchronized
    private fun deleteKey() {
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(KEY_ALIAS)) ks.deleteEntry(KEY_ALIAS)
        }
    }

    fun encryptString(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ct.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ct, 0, combined, iv.size, ct.size)
            ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrElse { err ->
            if (err is KeyPermanentlyInvalidatedException) deleteKey()
            ""
        }
    }

    fun decryptString(stored: String): String? {
        if (stored.isBlank()) return ""
        if (!stored.startsWith(ENC_PREFIX)) return stored // seamless migration of legacy plaintext prefs
        return runCatching {
            val combined = Base64.decode(stored.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
            if (combined.size <= IV_LEN_BYTES) return@runCatching null
            val iv = combined.copyOfRange(0, IV_LEN_BYTES)
            val ct = combined.copyOfRange(IV_LEN_BYTES, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrElse { err ->
            if (err is KeyPermanentlyInvalidatedException) deleteKey()
            null
        }
    }

    fun isEncrypted(stored: String): Boolean = stored.startsWith(ENC_PREFIX)
}
