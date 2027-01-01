package com.example.domain

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Cryptographic helpers for D Delivery:
 * - SecureRandom single-use collection tokens & manual fallback codes
 * - SHA-256 token hashing (raw tokens are never stored in the database)
 * - Keyed HMAC-SHA256 identity fingerprints (secret key stored outside the SQLite database)
 * - Constant-time digest comparison
 */
object SecurityCrypto {
    private val secureRandom = SecureRandom()
    private const val PREF_FILE = "ddelivery_keystore_meta"
    private const val KEY_HMAC_SECRET = "identity_hmac_secret_v1"
    private const val MANUAL_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun getOrCreateHmacKey(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_HMAC_SECRET, null)
        if (!existing.isNullOrBlank()) {
            return Base64.decode(existing, Base64.NO_WRAP)
        }
        val keyBytes = ByteArray(32)
        secureRandom.nextBytes(keyBytes)
        prefs.edit().putString(KEY_HMAC_SECRET, Base64.encodeToString(keyBytes, Base64.NO_WRAP)).apply()
        return keyBytes
    }

    fun hmacIdentityFingerprint(context: Context, normalizedValue: String): String {
        val clean = normalizedValue.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        if (clean.isEmpty()) return ""
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(getOrCreateHmacKey(context), "HmacSHA256"))
        val digest = mac.doFinal(clean.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.trim().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun constantTimeEqualsHex(a: String, b: String): Boolean {
        if (a.length != b.length || a.isEmpty()) return false
        return MessageDigest.isEqual(
            a.toByteArray(Charsets.UTF_8),
            b.toByteArray(Charsets.UTF_8)
        )
    }

    fun generateSecureTokenHex(byteLength: Int = 16): String {
        val bytes = ByteArray(byteLength)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateManualCode(length: Int = 8): String {
        val chars = CharArray(length) {
            MANUAL_CODE_ALPHABET[secureRandom.nextInt(MANUAL_CODE_ALPHABET.length)]
        }
        return "${String(chars, 0, 4)}-${String(chars, 4, length - 4)}"
    }

    fun generateNumericOtp(digits: Int = 6): String {
        val sb = StringBuilder(digits)
        repeat(digits) { sb.append(secureRandom.nextInt(10)) }
        return sb.toString()
    }

    fun generateBookingRef(): String {
        val num = 100000 + secureRandom.nextInt(900000)
        return "DD-$num"
    }

    fun generateDriverPublicId(): String {
        val num = 1000 + secureRandom.nextInt(9000)
        return "DD-HRE-$num"
    }

    fun generateId(prefix: String): String {
        val bytes = ByteArray(6)
        secureRandom.nextBytes(bytes)
        val suffix = bytes.joinToString("") { "%02x".format(it) }
        return "${prefix}_$suffix"
    }

    fun maskToken(raw: String): String {
        val clean = raw.trim()
        return if (clean.length <= 4) "****" else "${clean.take(2)}•••${clean.takeLast(2)}"
    }
}
