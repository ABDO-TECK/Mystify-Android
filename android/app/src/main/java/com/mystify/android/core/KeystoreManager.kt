package com.mystify.android.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Manages the 32-byte AES-256-GCM master key passed to the Rust core for encrypting
 * `session.json` and `proxy.json`.
 *
 * The raw 32-byte key is generated once with [SecureRandom], wrapped inside the hardware-backed
 * `AndroidKeyStore` key (`mystify_session_master_key`), and only unwrapped in RAM at runtime.
 */
object KeystoreManager {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "mystify_session_master_key"
    private const val PREFS_NAME = "mystify_keystore_prefs"
    private const val PREF_WRAPPED_KEY = "wrapped_master_key_v1"
    private const val GCM_TAG_BITS = 128
    private const val KEY_SIZE_BYTES = 32
    private const val IV_SIZE_BYTES = 12

    @Synchronized
    fun getOrCreateMasterKey(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(PREF_WRAPPED_KEY, null)
        if (!existing.isNullOrEmpty()) {
            val unwrapped = runCatching { unwrap(existing) }.getOrNull()
            if (unwrapped != null && unwrapped.size == KEY_SIZE_BYTES) {
                return unwrapped
            }
        }

        val fresh = ByteArray(KEY_SIZE_BYTES)
        SecureRandom().nextBytes(fresh)
        val wrapped = wrap(fresh)
        prefs.edit().putString(PREF_WRAPPED_KEY, wrapped).apply()
        return fresh
    }

    private fun getOrCreateKeystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun wrap(rawKey: ByteArray): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(rawKey)
        val blob = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, blob, 0, iv.size)
        System.arraycopy(ciphertext, 0, blob, iv.size, ciphertext.size)
        return Base64.encodeToString(blob, Base64.NO_WRAP)
    }

    private fun unwrap(encoded: String): ByteArray {
        val blob = Base64.decode(encoded, Base64.NO_WRAP)
        require(blob.size > IV_SIZE_BYTES) { "Wrapped key blob too short" }
        val iv = blob.copyOfRange(0, IV_SIZE_BYTES)
        val ciphertext = blob.copyOfRange(IV_SIZE_BYTES, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }
}
