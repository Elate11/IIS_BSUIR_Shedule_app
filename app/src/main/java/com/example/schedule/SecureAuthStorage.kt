package com.example.schedule

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed AES-256-GCM credential & cookie vault using AndroidKeyStore (minSdk 26+).
 * - Automatically migrates legacy plaintext entries from app_prefs / app_network_cookies and wipes them.
 * - Self-heals if the Keystore key is invalidated after an OS update or lock-screen reset.
 */
object SecureAuthStorage {
    private const val KEY_ALIAS = "iis_bsuir_auth_aes_key_v1"
    private const val PREFS_NAME = "secure_auth_prefs"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_LEN = 12
    private const val TAG_BITS = 128

    const val KEY_AUTH_TOKEN = "auth_token"
    const val KEY_SAVED_PASSWORD = "saved_password"
    const val KEY_SAVED_COOKIES = "saved_cookies"

    private val keyLock = Any()

    private fun deleteKeyLocked() {
        try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (ks.containsAlias(KEY_ALIAS)) {
                ks.deleteEntry(KEY_ALIAS)
            }
        } catch (_: Throwable) {
        }
    }

    private fun getOrCreateKey(forceRecreate: Boolean = false): SecretKey? = synchronized(keyLock) {
        try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (forceRecreate && ks.containsAlias(KEY_ALIAS)) {
                ks.deleteEntry(KEY_ALIAS)
            }
            (ks.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                    init(spec)
                    generateKey()
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun encrypt(plainText: String): String? {
        fun tryEncrypt(key: SecretKey): String {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val enc = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + enc.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(enc, 0, combined, iv.size, enc.size)
            return Base64.encodeToString(combined, Base64.NO_WRAP)
        }
        return try {
            val key = getOrCreateKey() ?: return null
            tryEncrypt(key)
        } catch (_: KeyPermanentlyInvalidatedException) {
            try {
                val freshKey = getOrCreateKey(forceRecreate = true) ?: return null
                tryEncrypt(freshKey)
            } catch (_: Throwable) {
                null
            }
        } catch (_: Throwable) {
            // Self-heal broken keystore state once
            try {
                val freshKey = getOrCreateKey(forceRecreate = true) ?: return null
                tryEncrypt(freshKey)
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun decrypt(encoded: String): String? {
        return try {
            val key = getOrCreateKey() ?: return null
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= IV_LEN) return null
            val iv = combined.copyOfRange(0, IV_LEN)
            val enc = combined.copyOfRange(IV_LEN, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(enc), Charsets.UTF_8)
        } catch (_: KeyPermanentlyInvalidatedException) {
            synchronized(keyLock) { deleteKeyLocked() }
            null
        } catch (_: AEADBadTagException) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun putSecret(context: Context, key: String, value: String?) {
        val sp = prefs(context)
        if (value.isNullOrEmpty()) {
            sp.edit().remove(key).apply()
            return
        }
        val enc = encrypt(value)
        if (enc != null) {
            sp.edit().putString(key, enc).apply()
        }
    }

    fun getSecret(
        context: Context,
        key: String,
        legacyPrefsName: String? = null,
        legacyKey: String = key
    ): String? {
        val sp = prefs(context)
        val stored = sp.getString(key, null)
        if (!stored.isNullOrEmpty()) {
            val decrypted = decrypt(stored)
            if (decrypted != null) {
                // Ensure legacy plaintext copy is wiped if it still exists
                if (legacyPrefsName != null) {
                    val legacySp = context.applicationContext.getSharedPreferences(legacyPrefsName, Context.MODE_PRIVATE)
                    if (legacySp.contains(legacyKey)) {
                        legacySp.edit().remove(legacyKey).apply()
                    }
                }
                return decrypted
            } else {
                // Corrupted / invalidated ciphertext — remove stale entry
                sp.edit().remove(key).apply()
            }
        }
        // Migrate legacy plaintext secret once and wipe it from unencrypted prefs
        if (legacyPrefsName != null) {
            val legacySp = context.applicationContext.getSharedPreferences(legacyPrefsName, Context.MODE_PRIVATE)
            val legacyVal = legacySp.getString(legacyKey, null)
            if (!legacyVal.isNullOrEmpty()) {
                putSecret(context, key, legacyVal)
                legacySp.edit().remove(legacyKey).apply()
                return legacyVal
            }
        }
        return null
    }

    // Convenience typed accessors with automatic legacy migration + plaintext wipe
    fun getAuthToken(context: Context): String =
        getSecret(context, KEY_AUTH_TOKEN, legacyPrefsName = "app_prefs", legacyKey = KEY_AUTH_TOKEN).orEmpty()

    fun setAuthToken(context: Context, token: String?) {
        putSecret(context, KEY_AUTH_TOKEN, token)
        context.applicationContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            .edit().remove(KEY_AUTH_TOKEN).apply()
    }

    fun getSavedPassword(context: Context): String =
        getSecret(context, KEY_SAVED_PASSWORD, legacyPrefsName = "app_prefs", legacyKey = KEY_SAVED_PASSWORD).orEmpty()

    fun setSavedPassword(context: Context, password: String?) {
        putSecret(context, KEY_SAVED_PASSWORD, password)
        context.applicationContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            .edit().remove(KEY_SAVED_PASSWORD).apply()
    }

    fun getSavedCookies(context: Context): String? =
        getSecret(context, KEY_SAVED_COOKIES, legacyPrefsName = "app_network_cookies", legacyKey = KEY_SAVED_COOKIES)

    fun setSavedCookies(context: Context, cookies: String?) {
        putSecret(context, KEY_SAVED_COOKIES, cookies)
        context.applicationContext.getSharedPreferences("app_network_cookies", Context.MODE_PRIVATE)
            .edit().remove(KEY_SAVED_COOKIES).apply()
    }

    /** Proactively migrates any plaintext secrets from legacy prefs on app startup. */
    fun migrateLegacySecrets(context: Context) {
        getAuthToken(context)
        getSavedPassword(context)
        getSavedCookies(context)
    }

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
        context.applicationContext.getSharedPreferences("app_network_cookies", Context.MODE_PRIVATE)
            .edit().remove(KEY_SAVED_COOKIES).apply()
        context.applicationContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SAVED_PASSWORD)
            .remove(KEY_AUTH_TOKEN)
            .apply()
    }
}
