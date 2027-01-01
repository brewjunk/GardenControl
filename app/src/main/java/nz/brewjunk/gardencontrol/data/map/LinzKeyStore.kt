package nz.brewjunk.gardencontrol.data.map

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class LinzKeyStore(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getApiKey(): String {
    val stored = prefs.getString(KEY_LINZ_API, "").orEmpty()
    if (stored.isBlank()) return ""
    return if (stored.startsWith(ENCRYPTED_PREFIX)) {
      decrypt(stored).orEmpty()
    } else {
      val trimmed = stored.trim()
      if (isValidLinzApiKey(trimmed)) {
        val encrypted = encrypt(trimmed)
        if (encrypted != null) {
          prefs.edit { putString(KEY_LINZ_API, encrypted) }
          trimmed
        } else {
          prefs.edit { remove(KEY_LINZ_API) }
          ""
        }
      } else {
        prefs.edit { remove(KEY_LINZ_API) }
        ""
      }
    }
  }

  fun saveApiKey(apiKey: String): Boolean {
    val trimmed = apiKey.trim()
    if (trimmed.isEmpty()) {
      prefs.edit { remove(KEY_LINZ_API) }
      return true
    }
    if (!isValidLinzApiKey(trimmed)) return false
    val encrypted = encrypt(trimmed) ?: return false
    prefs.edit { putString(KEY_LINZ_API, encrypted) }
    return true
  }

  private fun getOrCreateAesKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
    if (existing != null) return existing
    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      KEYSTORE_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  private fun encrypt(plaintext: String): String? = runCatching {
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
    val iv = cipher.iv
    val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
    val combined = ByteArray(iv.size + ciphertext.size)
    System.arraycopy(iv, 0, combined, 0, iv.size)
    System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
    ENCRYPTED_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
  }.getOrNull()

  private fun decrypt(encoded: String): String? = runCatching {
    val payload = Base64.decode(encoded.removePrefix(ENCRYPTED_PREFIX), Base64.NO_WRAP)
    if (payload.size <= GCM_IV_LENGTH_BYTES) return null
    val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
    val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
    String(cipher.doFinal(ciphertext), Charsets.UTF_8)
  }.getOrNull()

  private companion object {
    const val PREFS_NAME = "garden_control_aerial_prefs"
    const val KEY_LINZ_API = "linz_api_key"
    const val ANDROID_KEYSTORE = "AndroidKeyStore"
    const val KEYSTORE_ALIAS = "nz.brewjunk.gardencontrol.linz_api_key"
    const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    const val ENCRYPTED_PREFIX = "enc:v1:"
    const val GCM_IV_LENGTH_BYTES = 12
    const val GCM_TAG_LENGTH_BITS = 128
  }
}
