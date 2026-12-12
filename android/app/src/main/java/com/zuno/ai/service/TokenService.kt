package com.zuno.ai.service

import android.content.Context
import com.zuno.ai.BuildConfig
import com.zuno.ai.R
import com.zuno.ai.data.AppLanguagePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class TokenResult(
    val token: String,
    val room: String,
    val url: String,
)

class SessionExpiredException(
    message: String = "Your session has expired. Please sign in again.",
) : Exception(message)

/** Fetches LiveKit access tokens from the backend for the signed-in user (Cartesia multilingual TTS). */
object TokenService {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val tokenUrl = "${BuildConfig.AUTH_BASE_URL.trimEnd('/')}/api/livekit/token"

    suspend fun fetchToken(
        sessionToken: String,
        language: String? = null,
        conversationId: String? = null,
        speakLastReply: Boolean = false,
        context: Context? = null,
    ): TokenResult = withContext(Dispatchers.IO) {
        val bodyJson = JSONObject().apply {
            language?.let { put("language", it) }
            conversationId?.let { put("conversationId", it) }
            if (speakLastReply) put("speakLastReply", true)
        }
        postTokenRequest(sessionToken, bodyJson, context)
    }

    suspend fun fetchOnboardingToken(
        sessionToken: String,
        step: String,
        targetLanguage: String,
        nativeLanguage: String,
        accent: String? = null,
        name: String? = null,
        level: String? = null,
        context: Context? = null,
    ): TokenResult = withContext(Dispatchers.IO) {
        val onboardingObj = JSONObject().apply {
            put("step", step)
            put("targetLanguage", targetLanguage)
            put("nativeLanguage", nativeLanguage)
            accent?.takeIf { it.isNotBlank() }?.let { put("accent", it) }
            name?.takeIf { it.isNotBlank() }?.let { put("name", it) }
            level?.takeIf { it.isNotBlank() }?.let { put("level", it) }
        }
        val bodyJson = JSONObject().apply {
            put("mode", "onboarding")
            put("language", nativeLanguage)
            put("onboarding", onboardingObj)
        }
        postTokenRequest(sessionToken, bodyJson, context)
    }

    private fun postTokenRequest(sessionToken: String, bodyJson: JSONObject, context: Context? = null): TokenResult {
        val loc = context?.let { AppLanguagePrefs.localizedContext(it) }
        val langTag = context?.let { AppLanguagePrefs.activeLanguageTag(it) }
            ?: java.util.Locale.getDefault().toLanguageTag()
        val request = Request.Builder()
            .url(tokenUrl)
            .header("Authorization", "Bearer $sessionToken")
            .header("Accept-Language", langTag)
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            val msg = loc?.getString(R.string.auth_error_connection)
                ?: "Can't reach the server. Check your connection and try again."
            throw IOException(msg, e)
        }
        response.use {
            if (it.code == 401) {
                val msg = loc?.getString(R.string.api_error_session_expired)
                    ?: "Your session has expired. Please sign in again."
                throw SessionExpiredException(msg)
            }
            if (!it.isSuccessful) {
                val msg = loc?.getString(R.string.voice_error_start_session, it.code)
                    ?: "Couldn't start a voice session (${it.code})."
                throw IOException(msg)
            }
            val json = JSONObject(it.body?.string().orEmpty())
            return TokenResult(
                token = json.getString("token"),
                room = json.getString("room"),
                url = json.getString("url"),
            )
        }
    }
}
