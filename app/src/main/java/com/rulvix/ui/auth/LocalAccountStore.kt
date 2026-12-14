package com.rulvix.ui.auth

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Tiny on-device account store used by the Welcome / Sign in / Create account screens.
 *
 * - Nothing leaves the phone: there is no server and no Google token. "Google" only means the
 *   e-mail address was picked from a Google account that already exists on this phone.
 * - Passwords are never stored in clear text: only a random salt and a PBKDF2-HMAC-SHA256 hash.
 * - Guest mode stores no e-mail and no password.
 */
object LocalAccountStore {
    enum class Mode { NONE, GUEST, GOOGLE }

    private const val PREFS = "rulvix_account"
    private const val KEY_MODE = "mode"
    private const val KEY_EMAIL = "email"
    private const val ITERATIONS = 60_000
    private const val KEY_BITS = 256

    private const val KEY_SIGNED_OUT = "signed_out"
    private val _signedOut = MutableStateFlow(false)

    /** True after the user chose Sign Out in the app; the app then shows the Welcome page again. */
    val signedOut: StateFlow<Boolean> = _signedOut.asStateFlow()

    fun loadSignedOut(context: Context) {
        _signedOut.value = prefs(context).getBoolean(KEY_SIGNED_OUT, false)
    }

    fun signOutFromApp(context: Context) {
        signOut(context)
        prefs(context).edit().putBoolean(KEY_SIGNED_OUT, true).apply()
        _signedOut.value = true
    }

    fun clearSignedOut(context: Context) {
        prefs(context).edit().putBoolean(KEY_SIGNED_OUT, false).apply()
        _signedOut.value = false
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun norm(email: String) = email.trim().lowercase()

    fun mode(context: Context): Mode {
        val raw = prefs(context).getString(KEY_MODE, null) ?: return Mode.NONE
        return try {
            Mode.valueOf(raw)
        } catch (_: IllegalArgumentException) {
            Mode.NONE
        }
    }

    fun currentEmail(context: Context): String? =
        prefs(context).getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() }

    fun hasAccount(context: Context, email: String): Boolean =
        prefs(context).contains("hash." + norm(email))

    fun startGuest(context: Context) {
        prefs(context).edit().putString(KEY_MODE, Mode.GUEST.name).remove(KEY_EMAIL).apply()
    }

    fun register(context: Context, email: String, password: String) {
        val e = norm(email)
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hash(password, salt)
        prefs(context).edit()
            .putString("salt.$e", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash.$e", Base64.encodeToString(hash, Base64.NO_WRAP))
            .putString(KEY_MODE, Mode.GOOGLE.name)
            .putString(KEY_EMAIL, e)
            .apply()
    }

    fun verifyAndSignIn(context: Context, email: String, password: String): Boolean {
        val e = norm(email)
        val p = prefs(context)
        val saltB64 = p.getString("salt.$e", null) ?: return false
        val hashB64 = p.getString("hash.$e", null) ?: return false
        val expected = Base64.decode(hashB64, Base64.NO_WRAP)
        val actual = hash(password, Base64.decode(saltB64, Base64.NO_WRAP))
        val ok = MessageDigest.isEqual(expected, actual)
        if (ok) {
            p.edit().putString(KEY_MODE, Mode.GOOGLE.name).putString(KEY_EMAIL, e).apply()
        }
        return ok
    }

    /** Signs out of the current session but keeps the saved account so it can sign in again. */
    fun signOut(context: Context) {
        prefs(context).edit().remove(KEY_MODE).remove(KEY_EMAIL).apply()
    }

    /** Forgets the saved account for [email] (used by "Forgot password"; there is no server to recover from). */
    fun forgetAccount(context: Context, email: String) {
        val e = norm(email)
        prefs(context).edit().remove("salt.$e").remove("hash.$e").apply()
    }

    private fun hash(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
