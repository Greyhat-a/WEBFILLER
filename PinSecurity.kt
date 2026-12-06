package ug.formpilot.security

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.min

class PinSecurity(context: Context) {
    private val preferences = context.getSharedPreferences("formpilot_lock", Context.MODE_PRIVATE)

    fun hasPin(): Boolean = preferences.contains(KEY_HASH) && preferences.contains(KEY_SALT)

    fun createPin(pin: CharArray, confirmation: CharArray): Boolean {
        return try {
            if (pin.size !in 6..12 || !pin.all { it.isDigit() }) return false
            if (!pin.contentEquals(confirmation)) return false
            val salt = ByteArray(16).also(SecureRandom()::nextBytes)
            val hash = derive(pin, salt)
            val stored = preferences.edit()
                .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .putInt(KEY_ATTEMPTS, 0)
                .putLong(KEY_LOCK_UNTIL, 0L)
                .commit()
            check(stored) { "The local PIN could not be stored." }
            true
        } finally {
            pin.fill('\u0000')
            confirmation.fill('\u0000')
        }
    }

    fun verify(pin: CharArray): Boolean {
        return try {
            if (!hasPin()) return false
            if (System.currentTimeMillis() < preferences.getLong(KEY_LOCK_UNTIL, 0L)) return false

            val salt = decodeRequired(KEY_SALT)
            val expected = decodeRequired(KEY_HASH)
            val matches = MessageDigest.isEqual(expected, derive(pin, salt))
            if (matches) {
                val reset = preferences.edit()
                    .putInt(KEY_ATTEMPTS, 0)
                    .putLong(KEY_LOCK_UNTIL, 0L)
                    .commit()
                check(reset) { "The PIN retry counter could not be reset." }
                return true
            }

            val attempts = preferences.getInt(KEY_ATTEMPTS, 0) + 1
            val waitSeconds = if (attempts < 5) 0L else min(60L * (1L shl min(attempts - 5, 6)), 3600L)
            val stored = preferences.edit()
                .putInt(KEY_ATTEMPTS, attempts)
                .putLong(KEY_LOCK_UNTIL, System.currentTimeMillis() + waitSeconds * 1000)
                .commit()
            check(stored) { "The failed PIN attempt could not be recorded." }
            false
        } finally {
            pin.fill('\u0000')
        }
    }

    fun remainingLockMillis(): Long =
        (preferences.getLong(KEY_LOCK_UNTIL, 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    fun erasePin() {
        preferences.edit().clear().commit()
    }

    private fun decodeRequired(key: String): ByteArray =
        Base64.decode(requireNotNull(preferences.getString(key, null)), Base64.NO_WRAP)

    private fun derive(pin: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, salt, PBKDF2_ITERATIONS, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private companion object {
        const val KEY_SALT = "pin_salt"
        const val KEY_HASH = "pin_hash"
        const val KEY_ATTEMPTS = "failed_attempts"
        const val KEY_LOCK_UNTIL = "lock_until"
        const val PBKDF2_ITERATIONS = 210_000
        const val HASH_BITS = 256
    }
}
