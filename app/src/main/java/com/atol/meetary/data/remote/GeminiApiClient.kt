package com.atol.meetary.data.remote

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class GeminiApiException(
    val statusCode: Int?,
    override val message: String
) : IOException(message)

data class TokenUsageReport(
    val promptTokens: Int = 0,
    val outputTokens: Int = 0,
    val totalTokens: Int = 0
)

data class GeminiCallResult<T>(
    val value: T,
    val usage: TokenUsageReport
)

@Serializable
private data class GenerateContentRequest(
    @SerialName("system_instruction")
    val systemInstruction: GeminiContent? = null,
    val contents: List<GeminiContent>,
    val generationConfig: GenerationConfig = GenerationConfig()
)

@Serializable
private data class GenerationConfig(
    val responseMimeType: String? = "application/json",
    val temperature: Double = 0.2,
    val maxOutputTokens: Int? = null
)

@Serializable
private data class GeminiContent(
    val role: String = "user",
    val parts: List<GeminiPart>
)

@Serializable
private data class GeminiPart(
    val text: String? = null,
    @SerialName("inline_data")
    val inlineData: InlineData? = null
)

@Serializable
private data class InlineData(
    @SerialName("mime_type")
    val mimeType: String,
    val data: String
)

@Serializable
private data class GenerateContentResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val usageMetadata: GeminiUsageMetadata? = null,
    val error: GeminiErrorBody? = null
)

@Serializable
private data class GeminiUsageMetadata(
    val promptTokenCount: Int = 0,
    val candidatesTokenCount: Int = 0,
    val totalTokenCount: Int = 0
)

@Serializable
private data class GeminiCandidate(
    val content: GeminiCandidateContent? = null
)

@Serializable
private data class GeminiCandidateContent(
    val parts: List<GeminiResponsePart> = emptyList()
)

@Serializable
private data class GeminiResponsePart(
    val text: String? = null
)

@Serializable
private data class GeminiErrorEnvelope(
    val error: GeminiErrorBody? = null
)

@Serializable
private data class GeminiErrorBody(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null
)

@Serializable
private data class ModelMetadataResponse(
    val name: String? = null,
    val displayName: String? = null,
    val supportedGenerationMethods: List<String> = emptyList()
)

@Serializable
private data class ModelsListResponse(
    val models: List<ModelMetadataResponse> = emptyList()
)

data class ConnectionCheckResult(
    val success: Boolean,
    val resolvedModelName: String = "",
    val errorMessage: String = ""
)

class GeminiApiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()
) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    suspend fun testConnection(apiKey: String, modelId: String): ConnectionCheckResult =
        withContext(Dispatchers.IO) {
            val cleanedKey = apiKey.trim()
            val cleanedModel = normalizeModelId(modelId)
            if (cleanedKey.isEmpty()) {
                return@withContext ConnectionCheckResult(false, errorMessage = "API key is empty")
            }

            val request = Request.Builder()
                .url("$BASE_URL/models/$cleanedModel")
                .addHeader("x-goog-api-key", cleanedKey)
                .get()
                .build()

            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val meta = runCatching { json.decodeFromString<ModelMetadataResponse>(body) }.getOrNull()
                        ConnectionCheckResult(
                            success = true,
                            resolvedModelName = meta?.displayName ?: cleanedModel
                        )
                    } else {
                        ConnectionCheckResult(
                            success = false,
                            errorMessage = extractErrorMessage(response.code, body)
                        )
                    }
                }
            }.getOrElse { error ->
                ConnectionCheckResult(
                    success = false,
                    errorMessage = error.localizedMessage ?: "Network request failed"
                )
            }
        }

    suspend fun listAvailableModels(apiKey: String): Result<List<GeminiModelOption>> =
        withContext(Dispatchers.IO) {
            val cleanedKey = apiKey.trim()
            if (cleanedKey.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("API key is empty"))
            }

            val request = Request.Builder()
                .url("$BASE_URL/models?pageSize=100")
                .addHeader("x-goog-api-key", cleanedKey)
                .get()
                .build()

            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw GeminiApiException(response.code, extractErrorMessage(response.code, body))
                    }
                    val parsed = json.decodeFromString<ModelsListResponse>(body)
                    parsed.models
                        .filter { model ->
                            val id = model.name.orEmpty().removePrefix("models/").lowercase()
                            model.supportedGenerationMethods.contains("generateContent") &&
                                id.startsWith("gemini-") &&
                                !id.contains("embedding") &&
                                !id.contains("imagen") &&
                                !id.contains("veo") &&
                                !id.contains("tts") &&
                                !id.contains("robotics")
                        }
                        .map { model ->
                            val id = model.name.orEmpty().removePrefix("models/")
                            GeminiModelCatalog.inferMetadata(
                                modelId = id,
                                displayName = model.displayName.orEmpty(),
                                isLiveSynced = true
                            )
                        }
                }
            }
        }

    suspend fun analyzeAudioChunk(
        apiKey: String,
        modelId: String,
        audioFile: File,
        prompt: String,
        systemInstruction: String? = null
    ): GeminiCallResult<ChunkExtractionPayload> = withContext(Dispatchers.IO) {
        if (!audioFile.exists() || audioFile.length() == 0L) {
            throw GeminiApiException(null, "Audio chunk file is missing or empty")
        }

        val audioBytes = audioFile.readBytes()
        val encodedAudio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        val mimeType = detectAudioMimeType(audioFile)

        val payload = GenerateContentRequest(
            systemInstruction = buildSystemInstruction(systemInstruction),
            contents = listOf(
                GeminiContent(
                    parts = listOf(
                        GeminiPart(
                            inlineData = InlineData(
                                mimeType = mimeType,
                                data = encodedAudio
                            )
                        ),
                        GeminiPart(text = prompt)
                    )
                )
            ),
            generationConfig = GenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.2,
                maxOutputTokens = 4096
            )
        )

        val result = executeGenerateContent(apiKey, modelId, payload)
        GeminiCallResult(
            value = GeminiPrompts.parseChunkExtraction(result.value),
            usage = result.usage
        )
    }

    suspend fun mergeMeetingSummary(
        apiKey: String,
        modelId: String,
        prompt: String,
        systemInstruction: String? = null
    ): GeminiCallResult<FinalSummaryPayload> = withContext(Dispatchers.IO) {
        val payload = GenerateContentRequest(
            systemInstruction = buildSystemInstruction(systemInstruction),
            contents = listOf(
                GeminiContent(
                    parts = listOf(GeminiPart(text = prompt))
                )
            ),
            generationConfig = GenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.2,
                maxOutputTokens = 8192
            )
        )

        val result = executeGenerateContent(apiKey, modelId, payload)
        GeminiCallResult(
            value = GeminiPrompts.parseFinalSummary(result.value),
            usage = result.usage
        )
    }

    suspend fun editMeetingSummaryWithAi(
        apiKey: String,
        modelId: String,
        prompt: String,
        systemInstruction: String? = null
    ): GeminiCallResult<AiMomEditPayload> = withContext(Dispatchers.IO) {
        val payload = GenerateContentRequest(
            systemInstruction = buildSystemInstruction(systemInstruction),
            contents = listOf(
                GeminiContent(
                    parts = listOf(GeminiPart(text = prompt))
                )
            ),
            generationConfig = GenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.2,
                maxOutputTokens = 8192
            )
        )

        val result = executeGenerateContent(apiKey, modelId, payload)
        GeminiCallResult(
            value = GeminiPrompts.parseAiMomEdit(result.value),
            usage = result.usage
        )
    }

    suspend fun askMeetingQuestion(
        apiKey: String,
        modelId: String,
        prompt: String,
        systemInstruction: String? = null
    ): GeminiCallResult<String> = withContext(Dispatchers.IO) {
        val payload = GenerateContentRequest(
            systemInstruction = buildSystemInstruction(systemInstruction),
            contents = listOf(
                GeminiContent(
                    parts = listOf(GeminiPart(text = prompt))
                )
            ),
            generationConfig = GenerationConfig(
                responseMimeType = "text/plain",
                temperature = 0.2,
                maxOutputTokens = 3072
            )
        )
        executeGenerateContent(apiKey, modelId, payload)
    }

    suspend fun analyzeDocumentBreakdown(
        apiKey: String,
        modelId: String,
        prompt: String,
        fallbackTitle: String,
        pdfBytes: ByteArray? = null,
        systemInstruction: String? = null
    ): GeminiCallResult<DocumentBreakdownPayload> = withContext(Dispatchers.IO) {
        val parts = buildList {
            if (pdfBytes != null && pdfBytes.isNotEmpty()) {
                add(
                    GeminiPart(
                        inlineData = InlineData(
                            mimeType = "application/pdf",
                            data = Base64.encodeToString(pdfBytes, Base64.NO_WRAP)
                        )
                    )
                )
            }
            add(GeminiPart(text = prompt))
        }
        val payload = GenerateContentRequest(
            systemInstruction = buildSystemInstruction(systemInstruction),
            contents = listOf(GeminiContent(parts = parts)),
            generationConfig = GenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.2,
                maxOutputTokens = 8192
            )
        )
        val result = executeGenerateContent(apiKey, modelId, payload)
        GeminiCallResult(
            value = GeminiPrompts.parseDocumentBreakdown(result.value, fallbackTitle),
            usage = result.usage
        )
    }

    suspend fun editDocumentBrainstormingWithAi(
        apiKey: String,
        modelId: String,
        prompt: String,
        systemInstruction: String? = null
    ): GeminiCallResult<AiBrainstormEditPayload> = withContext(Dispatchers.IO) {
        val payload = GenerateContentRequest(
            systemInstruction = buildSystemInstruction(systemInstruction),
            contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt)))),
            generationConfig = GenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.25,
                maxOutputTokens = 4096
            )
        )
        val result = executeGenerateContent(apiKey, modelId, payload)
        GeminiCallResult(
            value = GeminiPrompts.parseAiBrainstormEdit(result.value),
            usage = result.usage
        )
    }

    private fun buildSystemInstruction(raw: String?): GeminiContent? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        return GeminiContent(role = "user", parts = listOf(GeminiPart(text = cleaned)))
    }

    private fun executeGenerateContent(
        apiKey: String,
        modelId: String,
        requestPayload: GenerateContentRequest
    ): GeminiCallResult<String> {
        val cleanedKey = apiKey.trim()
        if (cleanedKey.isEmpty()) {
            throw GeminiApiException(401, "Google AI Studio API key has not been configured")
        }
        val cleanedModel = normalizeModelId(modelId)
        val requestBody = json.encodeToString(requestPayload)
            .toRequestBody(JSON_MEDIA_TYPE)

        val request = Request.Builder()
            .url("$BASE_URL/models/$cleanedModel:generateContent")
            .addHeader("x-goog-api-key", cleanedKey)
            .post(requestBody)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyString = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw GeminiApiException(response.code, extractErrorMessage(response.code, bodyString))
            }
            val parsed = json.decodeFromString<GenerateContentResponse>(bodyString)
            val text = parsed.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.mapNotNull { it.text }
                ?.joinToString("\n")
                ?.trim()
                .orEmpty()
            if (text.isEmpty()) {
                throw GeminiApiException(response.code, "Gemini returned an empty response")
            }
            val meta = parsed.usageMetadata
            val usage = TokenUsageReport(
                promptTokens = meta?.promptTokenCount ?: 0,
                outputTokens = meta?.candidatesTokenCount ?: 0,
                totalTokens = meta?.totalTokenCount ?: ((meta?.promptTokenCount ?: 0) + (meta?.candidatesTokenCount ?: 0))
            )
            return GeminiCallResult(text, usage)
        }
    }

    private fun detectAudioMimeType(file: File): String = when (file.extension.lowercase()) {
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "ogg", "opus" -> "audio/ogg"
        "webm" -> "audio/webm"
        "flac" -> "audio/flac"
        "aac" -> "audio/aac"
        else -> "audio/mp4"
    }

    private fun extractErrorMessage(statusCode: Int, rawBody: String): String {
        val apiMessage = runCatching {
            json.decodeFromString<GeminiErrorEnvelope>(rawBody).error?.message
        }.getOrNull()

        return when {
            !apiMessage.isNullOrBlank() -> "HTTP $statusCode: $apiMessage"
            statusCode == 400 -> "HTTP 400: Invalid request or unsupported audio payload"
            statusCode == 401 || statusCode == 403 -> "HTTP $statusCode: API key rejected by Google AI Studio"
            statusCode == 404 -> "HTTP 404: Model not found"
            statusCode == 429 -> "HTTP 429: Gemini rate limit exceeded, retry shortly"
            else -> "HTTP $statusCode: Gemini API error"
        }
    }

    private fun normalizeModelId(modelId: String): String =
        modelId.trim().removePrefix("models/").ifEmpty { GeminiModelCatalog.DEFAULT_MODEL_ID }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
