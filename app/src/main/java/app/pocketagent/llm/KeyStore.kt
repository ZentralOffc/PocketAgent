package app.pocketagent.llm

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * API keys encrypted with an AES-GCM key that lives in AndroidKeystore (not exportable).
 * Ciphertext sits in plain SharedPreferences. Avoids the deprecated EncryptedSharedPreferences.
 */
class KeyStoreVault(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("pa_keys", Context.MODE_PRIVATE)

    fun put(providerId: String, apiKey: String) {
        val c = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, secret()) }
        val blob = c.iv + c.doFinal(apiKey.toByteArray())
        prefs.edit().putString(providerId, Base64.encodeToString(blob, Base64.NO_WRAP)).apply()
    }

    fun get(providerId: String): String? {
        val raw = prefs.getString(providerId, null) ?: return null
        return runCatching {
            val blob = Base64.decode(raw, Base64.NO_WRAP)
            val c = Cipher.getInstance(TRANSFORM)
            c.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, blob, 0, IV_LEN))
            String(c.doFinal(blob, IV_LEN, blob.size - IV_LEN))
        }.getOrNull()
    }

    fun has(providerId: String) = prefs.contains(providerId)
    fun remove(providerId: String) = prefs.edit().remove(providerId).apply()

    private fun secret(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private companion object {
        const val ALIAS = "pocketagent_keys"
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val IV_LEN = 12
    }
}
