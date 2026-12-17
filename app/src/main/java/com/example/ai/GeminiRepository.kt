package com.example.ai

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

enum class GeminiConnectionStatus {
    CONNECTED,
    KEY_MISSING,
    OFFLINE,
    ERROR
}

sealed interface GeminiResult {
    data class Success(
        val replyText: String,
        val totalTokens: Int?,
        val latencyMs: Long
    ) : GeminiResult

    sealed interface Failure : GeminiResult {
        val userMessage: String

        data object MissingApiKey : Failure {
            override val userMessage: String =
                "Gemini API key is not configured. Open Settings to securely add your API key."
        }

        data object NetworkOffline : Failure {
            override val userMessage: String =
                "No internet connection detected. Check your network and tap Retry."
        }

        data class HttpFailure(val code: Int, override val userMessage: String) : Failure
        data class TransportFailure(override val userMessage: String) : Failure
    }
}

class GeminiRepository(
    baseUrl: String = GEMINI_BASE_URL
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    // Intentionally omits HTTP body/header logging so API keys are never printed to logcat.
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val apiService: GeminiApiService = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GeminiApiService::class.java)

    suspend fun generateReply(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        conversationHistory: List<GeminiContent>,
        temperature: Float,
        maxOutputTokens: Int,
        isOnline: Boolean
    ): GeminiResult {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty() || trimmedKey == PLACEHOLDER_KEY) {
            return GeminiResult.Failure.MissingApiKey
        }
        if (!isOnline) {
            return GeminiResult.Failure.NetworkOffline
        }

        val startTime = System.currentTimeMillis()
        val request = GenerateContentRequest(
            systemInstruction = GeminiContent(
                parts = listOf(GeminiPart(text = systemPrompt))
            ),
            contents = conversationHistory,
            generationConfig = GeminiGenerationConfig(
                temperature = temperature.coerceIn(0.0f, 1.5f),
                maxOutputTokens = maxOutputTokens.coerceIn(256, 8192)
            )
        )

        return try {
            val response = apiService.generateContent(
                model = modelId,
                apiKey = trimmedKey,
                request = request
            )
            val latency = System.currentTimeMillis() - startTime
            if (response.isSuccessful) {
                val body = response.body()
                val text = body?.candidates
                    ?.firstOrNull()
                    ?.content
                    ?.parts
                    ?.joinToString(separator = "\n") { it.text }
                    ?.trim()
                if (!text.isNullOrEmpty()) {
                    GeminiResult.Success(
                        replyText = text,
                        totalTokens = body.usageMetadata?.totalTokenCount,
                        latencyMs = latency
                    )
                } else {
                    GeminiResult.Failure.TransportFailure(
                        "Gemini returned an empty response. Please try rephrasing or retry."
                    )
                }
            } else {
                val code = response.code()
                val rawError = response.errorBody()?.string()
                val parsedMessage = parseErrorMessage(rawError)
                val friendly = when (code) {
                    400 -> parsedMessage ?: "Invalid request sent to Gemini ($modelId)."
                    401, 403 -> "Gemini API key was rejected ($code). Verify your key in Settings."
                    404 -> "Selected model '$modelId' is unavailable. Try switching models in Settings."
                    429 -> "Gemini rate limit reached. Please wait a moment and tap Retry."
                    in 500..599 -> "Gemini service is temporarily unavailable ($code). Please retry."
                    else -> parsedMessage ?: "Gemini request failed with status $code."
                }
                GeminiResult.Failure.HttpFailure(code = code, userMessage = friendly)
            }
        } catch (_: UnknownHostException) {
            GeminiResult.Failure.NetworkOffline
        } catch (_: SocketTimeoutException) {
            GeminiResult.Failure.TransportFailure("Gemini request timed out. Tap Retry to try again.")
        } catch (io: IOException) {
            GeminiResult.Failure.TransportFailure(
                io.localizedMessage ?: "Network communication error occurred."
            )
        } catch (e: Exception) {
            GeminiResult.Failure.TransportFailure(
                e.localizedMessage ?: "Unexpected error communicating with Gemini."
            )
        }
    }

    suspend fun verifyConnectivity(
        apiKey: String,
        modelId: String,
        isOnline: Boolean
    ): GeminiResult {
        return generateReply(
            apiKey = apiKey,
            modelId = modelId,
            systemPrompt = "Reply with a single word: ONLINE",
            conversationHistory = listOf(
                GeminiContent(role = "user", parts = listOf(GeminiPart("Ping")))
            ),
            temperature = 0.0f,
            maxOutputTokens = 256,
            isOnline = isOnline
        )
    }

    private fun parseErrorMessage(rawJson: String?): String? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching {
            val adapter = moshi.adapter(GenerateContentResponse::class.java)
            adapter.fromJson(rawJson)?.error?.message
        }.getOrNull()
    }

    companion object {
        const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/"
        const val PLACEHOLDER_KEY = "MY_GEMINI_API_KEY"
    }
}
