package com.projectx.pa.connection

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val STORE = "AndroidKeyStore"
private const val KEY_NAME = "pa_device_token"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val TAG_BITS = 128

/**
 * Locks the device token with an AES key held in Android Keystore (architecture §7, threat T-05).
 * The key never leaves the phone, so a copy of the app's files cannot be opened elsewhere.
 */
class KeystoreBox : SecretBox {

    override fun seal(secret: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, existingKey() ?: newKey())
        val locked = cipher.doFinal(secret.toByteArray())
        return encode(cipher.iv) + ":" + encode(locked)
    }

    override fun open(sealed: String): String? = try {
        val (iv, locked) = sealed.split(':', limit = 2).map { Base64.decode(it, Base64.NO_WRAP) }
        existingKey()?.let { key ->
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(locked))
        }
    } catch (_: Exception) {
        // A key store that fails, or a value this phone did not write, means "not set up", not a crash.
        null
    }

    private fun existingKey(): SecretKey? =
        KeyStore.getInstance(STORE).apply { load(null) }.getKey(KEY_NAME, null) as SecretKey?

    private fun newKey(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).run {
        init(
            KeyGenParameterSpec.Builder(KEY_NAME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        generateKey()
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
}
