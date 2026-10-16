package io.github.vanowarna.afterlens

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.security.Credentials
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The RTSP login (P5-T01, doc 07 §3). Generated on first use; the password is stored encrypted
 * with an AES-GCM key that never leaves the Android Keystore.
 */
class CredentialStore(context: Context) {
    private val prefs = context.getSharedPreferences("credentials", Context.MODE_PRIVATE)

    private val _credentials = MutableStateFlow(load() ?: createAndSave())
    val credentials: StateFlow<Credentials> = _credentials.asStateFlow()

    /** Replaces the password. Running streams keep the old one until they restart. */
    fun regenerate(): Credentials = createAndSave().also { _credentials.value = it }

    /** Debug builds only (CI): use a known password. */
    fun setForDebug(password: String) {
        val next = Credentials(Credentials.DEFAULT_USERNAME, password)
        save(next)
        _credentials.value = next
    }

    private fun createAndSave(): Credentials = Credentials.generate().also(::save)

    private fun save(credentials: Credentials) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(credentials.password.toByteArray())
        prefs.edit()
            .putString(KEY_USERNAME, credentials.username)
            .putString(KEY_IV, encode(cipher.iv))
            .putString(KEY_PASSWORD, encode(encrypted))
            .apply()
    }

    private fun load(): Credentials? {
        val username = prefs.getString(KEY_USERNAME, null) ?: return null
        val iv = prefs.getString(KEY_IV, null) ?: return null
        val encrypted = prefs.getString(KEY_PASSWORD, null) ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, decode(iv)))
            Credentials(username, String(cipher.doFinal(decode(encrypted))))
        } catch (e: GeneralSecurityException) {
            // The key is gone (for example after a device restore): start with a new password.
            Logger.w(TAG, "Stored password unreadable; generating a new one", e)
            null
        } catch (e: IllegalArgumentException) {
            Logger.w(TAG, "Stored password corrupt; generating a new one", e)
            null
        }
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build()
        )
        return generator.generateKey()
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)

    private companion object {
        const val TAG = "CredentialStore"
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "afterlens_rtsp_credentials"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
        const val KEY_BITS = 256
        const val KEY_USERNAME = "username"
        const val KEY_IV = "iv"
        const val KEY_PASSWORD = "password"
    }
}
