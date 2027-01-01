package com.example.data.supabase

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class SupabaseEmailAuthRequest(
    val email: String,
    val password: String,
    val data: Map<String, String>? = null
)

@JsonClass(generateAdapter = true)
data class SupabaseOtpRequest(
    val phone: String? = null,
    val email: String? = null,
    @Json(name = "create_user") val createUser: Boolean = true
)

@JsonClass(generateAdapter = true)
data class SupabaseVerifyOtpRequest(
    val phone: String? = null,
    val email: String? = null,
    val token: String,
    val type: String
)

@JsonClass(generateAdapter = true)
data class SupabaseRecoverRequest(val email: String)

data class SupabaseUserDto(
    val id: String,
    val email: String? = null,
    val phone: String? = null,
    @Json(name = "user_metadata") val userMetadata: Map<String, Any?>? = null
)

@JsonClass(generateAdapter = true)
data class SupabaseAuthResponse(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "token_type") val tokenType: String? = null,
    @Json(name = "expires_in") val expiresIn: Long? = null,
    val user: SupabaseUserDto? = null
)

interface SupabaseAuthApi {
    @POST("auth/v1/signup")
    suspend fun signUp(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseEmailAuthRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/token")
    suspend fun signInWithPassword(
        @Header("apikey") apiKey: String,
        @Query("grant_type") grantType: String = "password",
        @Body body: SupabaseEmailAuthRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/otp")
    suspend fun sendOtp(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseOtpRequest
    ): Response<Unit>

    @POST("auth/v1/verify")
    suspend fun verifyOtp(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseVerifyOtpRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/recover")
    suspend fun recoverPassword(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseRecoverRequest
    ): Response<Unit>

    @GET("auth/v1/user")
    suspend fun getUser(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String
    ): Response<SupabaseUserDto>

    @POST("auth/v1/logout")
    suspend fun logout(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String
    ): Response<Unit>
}

data class SupabaseSession(
    val userId: String,
    val email: String,
    val phone: String,
    val fullName: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long
)

/**
 * Real Supabase GoTrue authentication repository.
 * Reads SUPABASE_URL and SUPABASE_ANON_KEY strictly from BuildConfig (configured in AI Studio Secrets).
 * Never stores or ships a Supabase service-role key.
 */
class SupabaseAuthRepository(private val context: Context) {
    private val prefs = EncryptedSessionStore(context)
    private val legacyPrefs = context.getSharedPreferences("ddelivery_supabase_session", Context.MODE_PRIVATE)

    val supabaseUrl: String
        get() = readBuildConfigSafe("SUPABASE_URL").trim().trimEnd('/')

    val anonKey: String
        get() = readBuildConfigSafe("SUPABASE_ANON_KEY").trim()

    val isConfigured: Boolean
        get() = supabaseUrl.startsWith("https://") &&
            !supabaseUrl.contains("YOUR_PROJECT", ignoreCase = true) &&
            anonKey.length > 20 &&
            !anonKey.contains("YOUR_ANON", ignoreCase = true)

    private fun readBuildConfigSafe(fieldName: String): String {
        return try {
            val field = BuildConfig::class.java.getField(fieldName)
            field.get(null) as? String ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun buildApi(): SupabaseAuthApi {
        val base = if (supabaseUrl.endsWith("/")) supabaseUrl else "$supabaseUrl/"
        val logging = HttpLoggingInterceptor().apply {
            // Never log tokens, passwords, or OTP bodies
            level = HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        return Retrofit.Builder()
            .baseUrl(base)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SupabaseAuthApi::class.java)
    }

    suspend fun signUpWithEmail(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Supabase is not configured yet. Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets.")
            )
        }
        try {
            val response = buildApi().signUp(
                apiKey = anonKey,
                body = SupabaseEmailAuthRequest(
                    email = email.trim(),
                    password = password,
                    data = mapOf("full_name" to fullName.trim(), "phone" to phone.trim())
                )
            )
            if (response.isSuccessful) {
                val body = response.body()
                val user = body?.user
                    ?: return@withContext Result.failure(IllegalStateException("Account created; please verify your email inbox before signing in."))
                val token = body.accessToken
                    ?: return@withContext Result.failure(IllegalStateException("Confirmation email sent. Verify your email, then sign in."))
                val session = SupabaseSession(
                    userId = user.id,
                    email = user.email ?: email.trim(),
                    phone = user.phone ?: phone.trim(),
                    fullName = fullName.trim().ifEmpty { email.substringBefore("@") },
                    accessToken = token,
                    refreshToken = body.refreshToken.orEmpty(),
                    expiresAtMs = System.currentTimeMillis() + ((body.expiresIn ?: 3600L) * 1000L)
                )
                saveSession(session)
                Result.success(session)
            } else {
                Result.failure(IllegalStateException(parseFriendlyError(response.code(), response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not reach Supabase Auth: ${e.localizedMessage ?: "Network error"}"))
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<SupabaseSession> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) {
                return@withContext Result.failure(
                    IllegalStateException("Supabase is not configured yet. Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets.")
                )
            }
            try {
                val response = buildApi().signInWithPassword(
                    apiKey = anonKey,
                    body = SupabaseEmailAuthRequest(email = email.trim(), password = password)
                )
                if (response.isSuccessful) {
                    val body = response.body()
                    val token = body?.accessToken
                        ?: return@withContext Result.failure(IllegalStateException("Missing session token from Supabase."))
                    val user = body.user
                        ?: return@withContext Result.failure(IllegalStateException("Missing user profile from Supabase."))
                    val metaName = (user.userMetadata?.get("full_name") as? String).orEmpty()
                    val metaPhone = (user.userMetadata?.get("phone") as? String).orEmpty()
                    val session = SupabaseSession(
                        userId = user.id,
                        email = user.email ?: email.trim(),
                        phone = user.phone ?: metaPhone,
                        fullName = metaName.ifBlank { email.substringBefore("@") },
                        accessToken = token,
                        refreshToken = body.refreshToken.orEmpty(),
                        expiresAtMs = System.currentTimeMillis() + ((body.expiresIn ?: 3600L) * 1000L)
                    )
                    saveSession(session)
                    Result.success(session)
                } else {
                    Result.failure(IllegalStateException(parseFriendlyError(response.code(), response.errorBody()?.string())))
                }
            } catch (e: Exception) {
                Result.failure(IllegalStateException("Could not reach Supabase Auth: ${e.localizedMessage ?: "Network error"}"))
            }
        }

    suspend fun sendPhoneOtp(phoneE164: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Supabase is not configured yet. Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets.")
            )
        }
        try {
            val response = buildApi().sendOtp(
                apiKey = anonKey,
                body = SupabaseOtpRequest(phone = phoneE164.trim())
            )
            if (response.isSuccessful) Result.success(Unit)
            else Result.failure(IllegalStateException(parseFriendlyError(response.code(), response.errorBody()?.string())))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not send OTP: ${e.localizedMessage ?: "Network error"}"))
        }
    }

    suspend fun verifyPhoneOtp(phoneE164: String, otpCode: String): Result<SupabaseSession> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) {
                return@withContext Result.failure(
                    IllegalStateException("Supabase is not configured yet.")
                )
            }
            try {
                val response = buildApi().verifyOtp(
                    apiKey = anonKey,
                    body = SupabaseVerifyOtpRequest(phone = phoneE164.trim(), token = otpCode.trim(), type = "sms")
                )
                if (response.isSuccessful) {
                    val body = response.body()
                    val token = body?.accessToken ?: return@withContext Result.failure(IllegalStateException("Invalid OTP response."))
                    val user = body.user ?: return@withContext Result.failure(IllegalStateException("User not returned."))
                    val session = SupabaseSession(
                        userId = user.id,
                        email = user.email.orEmpty(),
                        phone = user.phone ?: phoneE164.trim(),
                        fullName = (user.userMetadata?.get("full_name") as? String).orEmpty().ifBlank { "Harare User" },
                        accessToken = token,
                        refreshToken = body.refreshToken.orEmpty(),
                        expiresAtMs = System.currentTimeMillis() + ((body.expiresIn ?: 3600L) * 1000L)
                    )
                    saveSession(session)
                    Result.success(session)
                } else {
                    Result.failure(IllegalStateException(parseFriendlyError(response.code(), response.errorBody()?.string())))
                }
            } catch (e: Exception) {
                Result.failure(IllegalStateException("OTP verification failed: ${e.localizedMessage ?: "Network error"}"))
            }
        }

    suspend fun sendPasswordRecovery(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured yet."))
        }
        try {
            val response = buildApi().recoverPassword(
                apiKey = anonKey,
                body = SupabaseRecoverRequest(email = email.trim())
            )
            if (response.isSuccessful) Result.success(Unit)
            else Result.failure(IllegalStateException(parseFriendlyError(response.code(), response.errorBody()?.string())))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Recovery request failed: ${e.localizedMessage ?: "Network error"}"))
        }
    }

    suspend fun signOut(): Unit = withContext(Dispatchers.IO) {
        val session = loadSession()
        if (isConfigured && session != null && session.accessToken.isNotBlank()) {
            try {
                buildApi().logout(anonKey, "Bearer ${session.accessToken}")
            } catch (_: Exception) {
            }
        }
        prefs.clear()
    }

    fun googleOAuthAuthorizeUrl(): String? {
        if (!isConfigured) return null
        val redirectUri = Uri.encode("com.aistudio.ddelivery.hrekmz://login-callback")
        return "$supabaseUrl/auth/v1/authorize?provider=google&redirect_to=$redirectUri"
    }

    suspend fun completeGoogleOAuthRedirect(uri: Uri): Result<SupabaseSession> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) {
                return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
            }
            try {
                val fragmentValues = uri.fragment.orEmpty()
                    .split("&")
                    .mapNotNull { part ->
                        val pair = part.split("=", limit = 2)
                        if (pair.size == 2) Uri.decode(pair[0]) to Uri.decode(pair[1]) else null
                    }.toMap()
                fun tokenValue(name: String): String? =
                    uri.getQueryParameter(name) ?: fragmentValues[name]

                val oauthError = tokenValue("error_description") ?: tokenValue("error")
                if (!oauthError.isNullOrBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Google sign-in was not completed: $oauthError")
                    )
                }

                val accessToken = tokenValue("access_token").orEmpty()
                val refreshToken = tokenValue("refresh_token").orEmpty()
                if (accessToken.isBlank() || refreshToken.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Google sign-in returned an incomplete session. Please try again.")
                    )
                }

                val userResponse = buildApi().getUser(anonKey, "Bearer $accessToken")
                if (!userResponse.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Could not verify the Google session with Supabase (HTTP ${userResponse.code()}).")
                    )
                }
                val user = userResponse.body()
                    ?: return@withContext Result.failure(IllegalStateException("Supabase did not return the signed-in user."))
                val metadata = user.userMetadata
                val expiresIn = tokenValue("expires_in")?.toLongOrNull() ?: 3600L
                val session = SupabaseSession(
                    userId = user.id,
                    email = user.email.orEmpty(),
                    phone = user.phone.orEmpty(),
                    fullName = (metadata?.get("full_name") as? String)
                        ?: (metadata?.get("name") as? String)
                        ?: user.email.orEmpty().substringBefore("@"),
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresAtMs = System.currentTimeMillis() + (expiresIn * 1000L)
                )
                saveSession(session)
                Result.success(session)
            } catch (e: Exception) {
                Result.failure(IllegalStateException("Google sign-in failed: ${e.localizedMessage ?: "Network error"}"))
            }
        }

    fun loadSession(): SupabaseSession? {
        val userId = prefs.getString("user_id") ?: run {
            // One-time migration from the previous plaintext store. Clear it immediately.
            val legacyId = legacyPrefs.getString("user_id", null) ?: return null
            val migrated = SupabaseSession(
                userId = legacyId,
                email = legacyPrefs.getString("email", "").orEmpty(),
                phone = legacyPrefs.getString("phone", "").orEmpty(),
                fullName = legacyPrefs.getString("full_name", "D Delivery User").orEmpty(),
                accessToken = legacyPrefs.getString("access_token", "").orEmpty(),
                refreshToken = legacyPrefs.getString("refresh_token", "").orEmpty(),
                expiresAtMs = legacyPrefs.getLong("expires_at_ms", 0L)
            )
            if (migrated.accessToken.isBlank()) return null
            saveSession(migrated)
            legacyPrefs.edit().clear().apply()
            return migrated
        }
        val accessToken = prefs.getString("access_token") ?: return null
        return SupabaseSession(
            userId = userId,
            email = prefs.getString("email").orEmpty(),
            phone = prefs.getString("phone").orEmpty(),
            fullName = prefs.getString("full_name") ?: "D Delivery User",
            accessToken = accessToken,
            refreshToken = prefs.getString("refresh_token").orEmpty(),
            expiresAtMs = prefs.getString("expires_at_ms")?.toLongOrNull() ?: 0L
        )
    }

    private fun saveSession(session: SupabaseSession) {
        prefs.putString("user_id", session.userId)
        prefs.putString("email", session.email)
        prefs.putString("phone", session.phone)
        prefs.putString("full_name", session.fullName)
        prefs.putString("access_token", session.accessToken)
        prefs.putString("refresh_token", session.refreshToken)
        prefs.putString("expires_at_ms", session.expiresAtMs.toString())
        legacyPrefs.edit().clear().apply()
    }

    private fun parseFriendlyError(code: Int, rawBody: String?): String {
        val clean = rawBody.orEmpty()
        return when {
            clean.contains("Invalid login credentials", ignoreCase = true) -> "Incorrect email or password."
            clean.contains("already registered", ignoreCase = true) -> "An account with this email already exists."
            clean.contains("Email not confirmed", ignoreCase = true) -> "Please confirm your email address first."
            code == 429 -> "Too many attempts. Please wait a moment and try again."
            clean.isNotBlank() && clean.length < 180 -> "Auth error ($code): $clean"
            else -> "Supabase Auth returned HTTP $code."
        }
    }
}
