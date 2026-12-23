package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive user values (such as the TikTok RTMP Stream Key) at rest using
 * an Android Keystore AES-256-GCM key. Never falls back to hardcoded keys.
 */
object KeystoreSecretBox {

  private const val ANDROID_KEYSTORE = "AndroidKeyStore"
  private const val KEY_ALIAS = "loopcast_stream_key_aes"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val IV_LENGTH_BYTES = 12
  private const val TAG_LENGTH_BITS = 128
  private const val PREFIX = "enc_v1:"

  fun encrypt(plaintext: String): String {
    if (plaintext.isEmpty()) return ""
    return runCatching {
        val secretKey = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
      }
      .getOrDefault("")
  }

  fun decrypt(stored: String?): String {
    if (stored.isNullOrEmpty()) return ""
    if (!stored.startsWith(PREFIX)) {
      // Legacy unencrypted value: return once so it can be re-saved encrypted on next edit.
      return ""
    }
    return runCatching {
        val encoded = stored.removePrefix(PREFIX)
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= IV_LENGTH_BYTES) return ""
        val iv = combined.copyOfRange(0, IV_LENGTH_BYTES)
        val ciphertext = combined.copyOfRange(IV_LENGTH_BYTES, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
      }
      .getOrDefault("")
  }

  fun isEncrypted(stored: String?): Boolean = stored?.startsWith(PREFIX) == true

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
          KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setRandomizedEncryptionRequired(true)
        .build()
    generator.init(spec)
    return generator.generateKey()
  }
}
