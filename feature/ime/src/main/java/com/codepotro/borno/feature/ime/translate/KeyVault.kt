package com.codepotro.borno.feature.ime.translate

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts API keys with an Android Keystore key that never leaves the device, so a copy of the
 * app's data files (backup, rooted phone) does not reveal them. If the keystore is unavailable the
 * key is NOT saved at all (it is never written as plain text).
 */
internal object KeyVault {
    private const val ALIAS = "kiebord_translator_keys"
    private const val PREFIX = "enc1:"

    fun isEncrypted(stored: String) = stored.startsWith(PREFIX)

    private fun key(): SecretKey? = try {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generateKey()
        }
    } catch (_: Throwable) { null }

    /** The encrypted text, or null when the keystore cannot be used (then nothing must be stored). */
    fun encrypt(plain: String): String? {
        if (plain.isEmpty()) return ""
        return try {
            val k = key() ?: return null
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, k) }
            PREFIX + Base64.encodeToString(c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        } catch (_: Throwable) { null }
    }

    /** Plain text for an encrypted value; empty if it cannot be decrypted (e.g. restored on another phone). */
    fun decrypt(stored: String): String {
        if (!isEncrypted(stored)) return stored
        return try {
            val raw = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key() ?: return "", GCMParameterSpec(128, raw, 0, 12))
            }
            String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
        } catch (_: Throwable) { "" }
    }
}
