package ug.formpilot.security

import android.content.Context
import android.util.Base64
import java.nio.charset.StandardCharsets

class GeminiKeyStore(context: Context, private val vault: SecureVault) {
    private val preferences = context.getSharedPreferences("formpilot_ai", Context.MODE_PRIVATE)

    fun hasKey(): Boolean =
        preferences.contains(KEY_IV) && preferences.contains(KEY_CIPHERTEXT)

    fun save(apiKey: String) {
        val normalized = apiKey.trim()
        require(normalized.isNotEmpty()) { "Enter a Gemini API key." }
        val sealed = vault.encrypt(normalized.toByteArray(StandardCharsets.UTF_8))
        val saved = preferences.edit()
            .putString(KEY_IV, Base64.encodeToString(sealed.iv, Base64.NO_WRAP))
            .putString(KEY_CIPHERTEXT, Base64.encodeToString(sealed.ciphertext, Base64.NO_WRAP))
            .commit()
        check(saved) { "The encrypted API key could not be stored." }
    }

    fun load(): String {
        val ivValue = requireNotNull(preferences.getString(KEY_IV, null)) {
            "No Gemini API key has been saved."
        }
        val ciphertextValue = requireNotNull(preferences.getString(KEY_CIPHERTEXT, null)) {
            "No Gemini API key has been saved."
        }
        val cleartext = vault.decrypt(
            Base64.decode(ivValue, Base64.NO_WRAP),
            Base64.decode(ciphertextValue, Base64.NO_WRAP)
        )
        return String(cleartext, StandardCharsets.UTF_8)
    }

    fun remove() {
        val removed = preferences.edit()
            .remove(KEY_IV)
            .remove(KEY_CIPHERTEXT)
            .commit()
        check(removed) { "The saved Gemini API key could not be removed." }
    }

    private companion object {
        const val KEY_IV = "gemini_key_iv"
        const val KEY_CIPHERTEXT = "gemini_key_ciphertext"
    }
}
