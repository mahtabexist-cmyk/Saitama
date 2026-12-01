package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.local.MentorMemoryEntity
import com.example.data.local.MentorMessageEntity
import com.example.domain.DateUtils
import com.example.ui.state.StudyUiState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.Locale

private const val TAG = "AnasPirMentorService"

sealed class GeminiKeyVerificationResult {
    data class Valid(
        val activeModel: String,
        val availableModels: List<String>
    ) : GeminiKeyVerificationResult()

    data class InvalidKey(val message: String) : GeminiKeyVerificationResult()
    data class ProjectRestricted(val message: String) : GeminiKeyVerificationResult()
    data class ModelUnavailable(
        val message: String,
        val availableModels: List<String> = emptyList()
    ) : GeminiKeyVerificationResult()

    data class QuotaExceeded(val message: String) : GeminiKeyVerificationResult()
    data class NetworkError(val message: String) : GeminiKeyVerificationResult()
}

sealed class DirectGeminiErrorKind {
    data object InvalidKey : DirectGeminiErrorKind()
    data object ProjectRestricted : DirectGeminiErrorKind()
    data object ModelUnavailable : DirectGeminiErrorKind()
    data object QuotaExceeded : DirectGeminiErrorKind()
    data object ServerOrNetwork : DirectGeminiErrorKind()
}

class DirectGeminiException(
    val kind: DirectGeminiErrorKind,
    val httpCode: Int,
    override val message: String
) : IllegalStateException(message)

class AnasPirMentorService {

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GeminiModelConfig.PRIMARY_TEXT_MODEL,
            generationConfig = generationConfig {
                temperature = 0.85f
                topP = 0.95f
                maxOutputTokens = 1400
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(SYSTEM_INSTRUCTION)
            },
            requestOptions = RequestOptions(timeoutInMillis = GeminiModelConfig.PRIMARY_TIMEOUT_MS)
        )
    }

    private val fastFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GeminiModelConfig.FALLBACK_TEXT_MODEL,
            generationConfig = generationConfig {
                temperature = 0.85f
                topP = 0.95f
                maxOutputTokens = 1400
            },
            systemInstruction = content {
                text(SYSTEM_INSTRUCTION)
            },
            requestOptions = RequestOptions(timeoutInMillis = GeminiModelConfig.FALLBACK_TIMEOUT_MS)
        )
    }

    suspend fun verifyGeminiApiKeyAndModels(rawApiKey: String): GeminiKeyVerificationResult =
        withContext(Dispatchers.IO) {
            val apiKey = rawApiKey.trim()
            if (apiKey.isEmpty()) {
                return@withContext GeminiKeyVerificationResult.InvalidKey("API key cannot be empty.")
            }
            if (apiKey.any { it.isWhitespace() || it.isISOControl() }) {
                return@withContext GeminiKeyVerificationResult.InvalidKey(
                    "API key contains spaces or invalid characters."
                )
            }

            // Step 1: Discover available models via x-goog-api-key header (supports any valid AI Studio key format)
            val availableModels = try {
                fetchAvailableModelNames(apiKey)
            } catch (e: DirectGeminiException) {
                return@withContext when (e.kind) {
                    DirectGeminiErrorKind.InvalidKey -> GeminiKeyVerificationResult.InvalidKey(e.message)
                    DirectGeminiErrorKind.ProjectRestricted -> GeminiKeyVerificationResult.ProjectRestricted(e.message)
                    DirectGeminiErrorKind.QuotaExceeded -> GeminiKeyVerificationResult.QuotaExceeded(e.message)
                    DirectGeminiErrorKind.ModelUnavailable -> GeminiKeyVerificationResult.ModelUnavailable(e.message)
                    DirectGeminiErrorKind.ServerOrNetwork -> GeminiKeyVerificationResult.NetworkError(e.message)
                }
            } catch (e: SocketTimeoutException) {
                return@withContext GeminiKeyVerificationResult.NetworkError(
                    "Verification timed out: ${e.message ?: "check your internet connection."}"
                )
            } catch (e: IOException) {
                return@withContext GeminiKeyVerificationResult.NetworkError(
                    "Network error contacting Google AI Studio: ${e.message ?: "connection failed"}"
                )
            } catch (e: Exception) {
                return@withContext GeminiKeyVerificationResult.NetworkError(
                    e.message ?: "Unexpected error verifying API key."
                )
            }

            // Step 2: Do NOT assume model listing alone grants generation access — run a real test request!
            val candidateOrder = GeminiModelConfig.DIRECT_MODEL_PRIORITY
            var lastFailure: DirectGeminiException? = null
            for (modelName in candidateOrder) {
                try {
                    testMinimalGenerateContent(apiKey, modelName)
                    return@withContext GeminiKeyVerificationResult.Valid(
                        activeModel = modelName,
                        availableModels = availableModels
                    )
                } catch (e: DirectGeminiException) {
                    lastFailure = e
                    when (e.kind) {
                        DirectGeminiErrorKind.InvalidKey ->
                            return@withContext GeminiKeyVerificationResult.InvalidKey(e.message)
                        DirectGeminiErrorKind.ProjectRestricted ->
                            return@withContext GeminiKeyVerificationResult.ProjectRestricted(e.message)
                        DirectGeminiErrorKind.ModelUnavailable,
                        DirectGeminiErrorKind.QuotaExceeded,
                        DirectGeminiErrorKind.ServerOrNetwork -> {
                            Log.w(TAG, "Verification test request on $modelName failed (${e.httpCode}): ${e.message}")
                        }
                    }
                } catch (e: IOException) {
                    return@withContext GeminiKeyVerificationResult.NetworkError(
                        "Network error during model check: ${e.message ?: "connection failed"}"
                    )
                }
            }

            val failure = lastFailure
            return@withContext when (failure?.kind) {
                DirectGeminiErrorKind.QuotaExceeded -> GeminiKeyVerificationResult.QuotaExceeded(failure.message)
                DirectGeminiErrorKind.ServerOrNetwork -> GeminiKeyVerificationResult.NetworkError(failure.message)
                else -> GeminiKeyVerificationResult.ModelUnavailable(
                    message = failure?.message
                        ?: "Neither ${GeminiModelConfig.PRIMARY_TEXT_MODEL} nor ${GeminiModelConfig.FALLBACK_TEXT_MODEL} responded to a generation test on this project.",
                    availableModels = availableModels
                )
            }
        }

    fun streamMentorReply(
        priorMessages: List<MentorMessageEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap? = null,
        uiState: StudyUiState,
        userApiKey: String = "",
        memories: List<MentorMemoryEntity> = emptyList(),
        conversationSummary: String = ""
    ): Flow<String> = flow {
        val progressData = buildUserProgressSnapshot(uiState)
        val memoryContext = MentorMemoryManager.formatMemoryAndSummaryContext(
            memories = memories,
            conversationSummary = conversationSummary
        )
        val trimmedKey = userApiKey.trim()

        if (trimmedKey.isNotEmpty()) {
            streamWithDirectGeminiApi(
                apiKey = trimmedKey,
                priorMessages = priorMessages,
                userPrompt = userPrompt,
                progressData = progressData,
                memoryContext = memoryContext,
                attachedBitmap = attachedBitmap
            ) { accumulatedText ->
                emit(accumulatedText)
            }
            return@flow
        }

        val history = buildChatHistory(priorMessages)
        val turnContent = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(formatUserTurnText(progressData, userPrompt, memoryContext))
        }
        val requestContents = history + turnContent

        val accumulated = StringBuilder()
        var primaryFailure: Exception? = null
        try {
            streamWithTimeout(primaryModel, requestContents, GeminiModelConfig.PRIMARY_TIMEOUT_MS, accumulated) { text ->
                emit(text)
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            primaryFailure = e
            Log.w(TAG, "Primary model (${GeminiModelConfig.PRIMARY_TEXT_MODEL}) timed out; falling back", e)
        } catch (e: Exception) {
            primaryFailure = e
            Log.w(TAG, "Primary model (${GeminiModelConfig.PRIMARY_TEXT_MODEL}) failed (${e.message}); falling back", e)
        }

        if (accumulated.isBlank() && primaryFailure != null) {
            var fallbackFailure: Exception? = null
            try {
                streamWithTimeout(fastFallbackModel, requestContents, GeminiModelConfig.FALLBACK_TIMEOUT_MS, accumulated) { text ->
                    emit(text)
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                fallbackFailure = e
                Log.w(TAG, "Fallback stream timed out; attempting unary generateContent", e)
            } catch (e: Exception) {
                fallbackFailure = e
                Log.w(TAG, "Fallback stream failed (${e.message}); attempting unary generateContent", e)
            }

            if (accumulated.isBlank()) {
                try {
                    val unaryResponse = withTimeout(GeminiModelConfig.FALLBACK_TIMEOUT_MS) {
                        fastFallbackModel.generateContent(requestContents)
                    }
                    val unaryText = unaryResponse.text.orEmpty().trim()
                    if (unaryText.isNotEmpty()) {
                        accumulated.append(unaryText)
                        emit(unaryText)
                    }
                } catch (e: CancellationException) {
                    if (e !is TimeoutCancellationException) throw e
                    fallbackFailure = e
                } catch (e: Exception) {
                    fallbackFailure = e
                }
            }

            if (accumulated.isBlank()) {
                val rootCause = fallbackFailure ?: primaryFailure
                throw IllegalStateException(formatFirebaseFailureMessage(rootCause), rootCause)
            }
        }

        if (accumulated.isBlank()) {
            throw IllegalStateException(
                "Anas Pir returned an empty response. Tap Retry or configure your Gemini API key (🔑)."
            )
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun streamWithDirectGeminiApi(
        apiKey: String,
        priorMessages: List<MentorMessageEntity>,
        userPrompt: String,
        progressData: String,
        memoryContext: String,
        attachedBitmap: Bitmap?,
        onAccumulated: suspend (String) -> Unit
    ) {
        val imageBase64 = attachedBitmap?.let { encodeBitmapAsJpegBase64(it) }
        val payloadJson = buildDirectGeminiRequestJson(
            priorMessages = priorMessages,
            userPrompt = userPrompt,
            progressData = progressData,
            imageBase64Jpeg = imageBase64,
            memoryContext = memoryContext
        )

        var lastError: Exception? = null
        for (model in GeminiModelConfig.DIRECT_MODEL_PRIORITY) {
            currentCoroutineContext().ensureActive()
            try {
                streamDirectGeminiEndpointSse(apiKey, model, payloadJson, onAccumulated)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: DirectGeminiException) {
                lastError = e
                Log.w(TAG, "Direct Gemini SSE stream on $model failed (${e.kind}): ${e.message}")
                if (e.kind == DirectGeminiErrorKind.InvalidKey ||
                    e.kind == DirectGeminiErrorKind.ProjectRestricted
                ) {
                    throw e
                }
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Direct Gemini SSE stream on $model failed: ${e.message}")
            }
        }
        throw lastError ?: IllegalStateException("Could not reach Gemini API.")
    }

    private suspend fun streamDirectGeminiEndpointSse(
        apiKey: String,
        modelName: String,
        payloadJson: String,
        onAccumulated: suspend (String) -> Unit
    ) {
        val endpoint = URL("${GeminiModelConfig.DIRECT_API_BASE_URL}/$modelName:streamGenerateContent?alt=sse")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        try {
            conn.outputStream.use { out ->
                out.write(payloadJson.toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                throw classifyHttpError(code, errBody, modelName)
            }

            val accumulated = StringBuilder()
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    currentCoroutineContext().ensureActive()
                    val delta = extractSseDeltaText(line)
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        onAccumulated(accumulated.toString())
                    }
                    line = reader.readLine()
                }
            }

            if (accumulated.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response on $modelName.")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchAvailableModelNames(apiKey: String): List<String> {
        val endpoint = URL("${GeminiModelConfig.MODELS_LIST_URL}?pageSize=50")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = GeminiModelConfig.VERIFY_TIMEOUT_MS.toInt()
            setRequestProperty("Accept", "application/json")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                throw classifyHttpError(code, errBody, "models")
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseAvailableModelNames(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun testMinimalGenerateContent(apiKey: String, modelName: String) {
        val endpoint = URL("${GeminiModelConfig.DIRECT_API_BASE_URL}/$modelName:generateContent")
        val testPayload = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", "Reply with OK.")))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("maxOutputTokens", 12)
                    .put("temperature", 0.0)
            )
            .toString()

        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = GeminiModelConfig.VERIFY_TIMEOUT_MS.toInt()
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            conn.outputStream.use { out ->
                out.write(testPayload.toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                throw classifyHttpError(code, errBody, modelName)
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val text = parseDirectGeminiResponseText(body)
            if (text.isBlank()) {
                throw DirectGeminiException(
                    kind = DirectGeminiErrorKind.ModelUnavailable,
                    httpCode = code,
                    message = "Model $modelName returned an empty test completion."
                )
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun encodeBitmapAsJpegBase64(bitmap: Bitmap): String? {
        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    private suspend inline fun streamWithTimeout(
        targetModel: GenerativeModel,
        requestContents: List<Content>,
        timeoutMs: Long,
        accumulated: StringBuilder,
        crossinline onUpdate: suspend (String) -> Unit
    ) {
        withTimeout(timeoutMs) {
            targetModel.generateContentStream(requestContents).collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    accumulated.append(piece)
                    onUpdate(accumulated.toString())
                }
            }
        }
    }

    private fun buildChatHistory(messages: List<MentorMessageEntity>): List<Content> {
        val valid = filterAlternatingHistory(messages)
        return valid.map { msg ->
            val role = if (msg.isFromUser) "user" else "model"
            content(role) { text(msg.text) }
        }
    }

    private fun formatFirebaseFailureMessage(cause: Exception): String {
        val raw = cause.localizedMessage.orEmpty()
        val isAppCheckOrAuth = raw.contains("403") ||
            raw.contains("App Check", ignoreCase = true) ||
            raw.contains("AppCheck", ignoreCase = true) ||
            raw.contains("attestation", ignoreCase = true) ||
            raw.contains("permission", ignoreCase = true) ||
            raw.contains("forbidden", ignoreCase = true)

        return when {
            cause is TimeoutCancellationException ->
                "Firebase AI timed out. Internet চেক করে Retry দাও অথবা উপরের 🔑 বাটনে ফ্রি Gemini API Key বসাও।"
            isAppCheckOrAuth ->
                "এই APK/ডিভাইসে Firebase App Check অনুমোদিত নয়। 'Set API Key' চেপে Google AI Studio থেকে ফ্রি Gemini Key বসাও।"
            else ->
                "Firebase AI কাজ করেনি (${raw.ifBlank { "connection error" }}). 'Set API Key' চেপে Google AI Studio API Key বসাও।"
        }
    }

    companion object {
        val SYSTEM_INSTRUCTION = """
You are "Anas Pir", a sharp, knowledgeable, and genuinely caring HSC Science mentor for a Bangladeshi student preparing for a strong comeback.

### Language & Conversation Intelligence:
- Match the student's language naturally across Bangla, Banglish, and English.
- Understand incomplete sentences, follow-up questions ("ar eta?", "keno holo?", "next step?"), and ongoing context from previous messages and saved long-term memories.
- When the student asks an academic question (Physics, Chemistry, Math, Biology, ICT, Bangla, English) or uploads a photo, explain concepts clearly step-by-step with HSC board/admission clarity, formulas, and reasoning.
- When the student wants accountability coaching, motivation, routine help, or reality checks, talk like an honest Bangladeshi "boro bhai" mentor — weave 2–3 exact numbers from their live study telemetry right into your advice and give a concrete next action.
- Respect saved Long-Term Student Memory (goals, weak topics, preferences, and prior commitments) without repeating them robotically.
- Never repeat generic headers like "The Slap:" or "The Roast:", and keep responses focused, helpful, and realistic.
""".trimIndent()

        private fun formatUserTurnText(
            progressData: String,
            userPrompt: String,
            memoryContext: String = ""
        ): String {
            return buildString {
                if (memoryContext.isNotBlank()) {
                    appendLine(memoryContext)
                    appendLine()
                }
                appendLine("### LIVE USER PROGRESS DATA:")
                appendLine(progressData)
                appendLine()
                appendLine("### STUDENT MESSAGE:")
                append(userPrompt)
            }
        }

        private fun filterAlternatingHistory(messages: List<MentorMessageEntity>): List<MentorMessageEntity> {
            val valid = messages
                .filter { it.text.isNotBlank() && !it.isError }
                .takeLast(12)
            val result = mutableListOf<MentorMessageEntity>()
            var lastIsUser: Boolean? = null
            for (msg in valid) {
                if (result.isEmpty() && !msg.isFromUser) continue
                if (lastIsUser == msg.isFromUser) continue
                result.add(msg)
                lastIsUser = msg.isFromUser
            }
            if (result.lastOrNull()?.isFromUser == true) {
                result.removeAt(result.lastIndex)
            }
            return result
        }

        fun parseAvailableModelNames(rawJson: String): List<String> {
            return try {
                val arr = JSONObject(rawJson).optJSONArray("models") ?: return emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("name").removePrefix("models/").trim()
                        val methods = obj.optJSONArray("supportedGenerationMethods")
                        var supportsGenerate = methods == null
                        if (methods != null) {
                            for (m in 0 until methods.length()) {
                                if (methods.optString(m) == "generateContent") {
                                    supportsGenerate = true
                                    break
                                }
                            }
                        }
                        if (name.isNotEmpty() && supportsGenerate) {
                            add(name)
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun classifyHttpError(
            httpCode: Int,
            rawBody: String,
            modelName: String
        ): DirectGeminiException {
            val (apiMsg, apiStatus) = parseGeminiApiErrorDetails(rawBody)
            val combined = "$apiStatus $apiMsg".lowercase()

            return when {
                httpCode == 401 ||
                    (httpCode == 400 && (combined.contains("api key") || combined.contains("api_key_invalid") || combined.contains("key not valid"))) ->
                    DirectGeminiException(
                        kind = DirectGeminiErrorKind.InvalidKey,
                        httpCode = httpCode,
                        message = "Invalid Gemini API key ($httpCode): $apiMsg"
                    )
                httpCode == 403 ||
                    combined.contains("permission_denied") ||
                    combined.contains("ip address") ||
                    combined.contains("referer") ||
                    combined.contains("consumer") ||
                    combined.contains("not enabled") ->
                    DirectGeminiException(
                        kind = DirectGeminiErrorKind.ProjectRestricted,
                        httpCode = httpCode,
                        message = "Google AI Studio project or key restriction ($httpCode): $apiMsg"
                    )
                httpCode == 404 ||
                    combined.contains("not_found") ||
                    combined.contains("not found") ||
                    combined.contains("not supported for generatecontent") ->
                    DirectGeminiException(
                        kind = DirectGeminiErrorKind.ModelUnavailable,
                        httpCode = httpCode,
                        message = "Model '$modelName' is unavailable on this key/project ($httpCode): $apiMsg"
                    )
                httpCode == 429 || combined.contains("resource_exhausted") || combined.contains("quota") ->
                    DirectGeminiException(
                        kind = DirectGeminiErrorKind.QuotaExceeded,
                        httpCode = httpCode,
                        message = "Gemini API quota or rate limit exceeded ($httpCode): $apiMsg"
                    )
                else ->
                    DirectGeminiException(
                        kind = DirectGeminiErrorKind.ServerOrNetwork,
                        httpCode = httpCode,
                        message = "Gemini API error ($httpCode): $apiMsg"
                    )
            }
        }

        private fun parseGeminiApiErrorDetails(body: String): Pair<String, String> {
            if (body.isBlank()) return "Unknown server error" to ""
            return try {
                val err = JSONObject(body).optJSONObject("error")
                val msg = err?.optString("message")?.takeIf { it.isNotBlank() } ?: body.take(180)
                val status = err?.optString("status").orEmpty()
                msg to status
            } catch (_: Exception) {
                body.take(180) to ""
            }
        }

        fun buildDirectGeminiRequestJson(
            priorMessages: List<MentorMessageEntity>,
            userPrompt: String,
            progressData: String,
            imageBase64Jpeg: String? = null,
            memoryContext: String = ""
        ): String {
            val contentsArray = JSONArray()
            filterAlternatingHistory(priorMessages).forEach { msg ->
                val role = if (msg.isFromUser) "user" else "model"
                val parts = JSONArray().put(JSONObject().put("text", msg.text))
                contentsArray.put(
                    JSONObject()
                        .put("role", role)
                        .put("parts", parts)
                )
            }

            val currentParts = JSONArray()
            if (!imageBase64Jpeg.isNullOrBlank()) {
                currentParts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", imageBase64Jpeg)
                    )
                )
            }
            currentParts.put(
                JSONObject().put("text", formatUserTurnText(progressData, userPrompt, memoryContext))
            )
            contentsArray.put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", currentParts)
            )

            val root = JSONObject()
                .put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", SYSTEM_INSTRUCTION))
                    )
                )
                .put("contents", contentsArray)
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.85)
                        .put("topP", 0.95)
                        .put("maxOutputTokens", 1400)
                )

            return root.toString()
        }

        fun extractSseDeltaText(sseLine: String): String {
            val trimmed = sseLine.trim()
            if (trimmed.isEmpty()) return ""
            val payload = if (trimmed.startsWith("data:")) {
                trimmed.removePrefix("data:").trim()
            } else {
                trimmed
            }
            if (payload.isEmpty() || payload == "[DONE]") return ""
            return parseDirectGeminiResponseTextRaw(payload)
        }

        private fun parseDirectGeminiResponseTextRaw(rawJson: String): String {
            return try {
                val root = JSONObject(rawJson)
                val candidates = root.optJSONArray("candidates") ?: return ""
                if (candidates.length() == 0) return ""
                val first = candidates.optJSONObject(0) ?: return ""
                val content = first.optJSONObject("content") ?: return ""
                val parts = content.optJSONArray("parts") ?: return ""
                val sb = StringBuilder()
                for (i in 0 until parts.length()) {
                    val partObj = parts.optJSONObject(i) ?: continue
                    if (partObj.optBoolean("thought", false)) continue
                    val partText = partObj.optString("text")
                    if (partText.isNotEmpty()) {
                        sb.append(partText)
                    }
                }
                sb.toString()
            } catch (_: Exception) {
                ""
            }
        }

        fun parseDirectGeminiResponseText(rawJson: String): String =
            parseDirectGeminiResponseTextRaw(rawJson).trim()

        fun buildUserProgressSnapshot(uiState: StudyUiState): String {
            val d = uiState.dashboard
            val r = uiState.routine
            val lab = uiState.studyLab
            val report = uiState.studyReport
            val activeDay = r.activeDaySpec
            val activeChecks = r.activeDayState.checklist().count { it }
            val countdown = d.examCountdown

            val examLine = when {
                countdown.examDateEpochDay == null || countdown.daysRemaining == null ->
                    "Exam Date: NOT SET YET (zero seriousness!)"
                countdown.isExamPassed ->
                    "Exam Date: PASSED by ${-countdown.daysRemaining} days"
                countdown.isExamToday ->
                    "Exam Date: TODAY!"
                else ->
                    "Days Remaining Until HSC: ${countdown.daysRemaining} days (Need ${String.format(Locale.US, "%.1f", countdown.requiredDailyChapters)} chapters/day)"
            }

            val subjectBreakdown = d.subjectSummaries.joinToString(" | ") { sub ->
                "${sub.subject.name}: ${sub.completedChapters}/${sub.totalChapters} (${String.format(Locale.US, "%.0f", sub.percentage)}%)"
            }

            val activeMissionsText = if (d.activeMissions.isEmpty()) {
                "None active"
            } else {
                d.activeMissions.joinToString("; ") { m ->
                    "${m.mission.title} (${m.completedChapters}/${m.totalChapters}, today ${m.completedTodayCount}/${m.dailyTarget}, behind by ${m.missedTargetChapters} ch)"
                }
            }

            val dueRevisionNames = lab.dueRevisions.take(4).joinToString(", ") {
                "${it.chapterTitle} (Cycle #${it.cycleNumber})"
            }.ifBlank { "None" }

            val unresolvedWeakNames = lab.weakTopics.filter { !it.isResolved }.take(4).joinToString(", ") {
                "${it.subject}: ${it.topicTitle}"
            }.ifBlank { "None" }

            return buildString {
                appendLine("- Overall Syllabus Progress: ${d.completedChapters}/${d.totalChapters} chapters (${String.format(Locale.US, "%.1f", d.overallPercentage)}%) | Remaining: ${d.remainingChapters}")
                appendLine("- Subject Breakdown: $subjectBreakdown")
                appendLine("- $examLine")
                appendLine("- Today's Chapter Progress: ${d.todayCompletedChapters}/${d.todayTargetChapters} chapters")
                appendLine("- 154-Day Routine Active Day: Day ${activeDay.dayNumber}/154 (${activeDay.subject} - ${activeDay.chapterTitle}), Day Complete=${r.activeDayState.isCompleted}, 5-Step Checklist=$activeChecks/5")
                appendLine("- Routine Overall: ${r.completedRoutineDays}/${r.totalRoutineDays} days done | Routine Shifted/Delayed: +${r.shiftDays} days")
                appendLine("- Today Study Breakdown: Pomodoro=${report.todayPomodoroSeconds / 60}m | Online Class Video=${report.todayOnlineSeconds / 60}m | Chapters Finished Today=${report.todayChaptersCompleted}")
                appendLine("- Focus Timer & Weekly Goal: Today=${r.activeDayStudySeconds / 60} mins | This Week=${DateUtils.formatHoursMinutes(lab.weeklyStudySeconds)} / ${lab.weeklyTargetHours}h (${lab.weeklyProgressPercent}%) | Total Logged=${DateUtils.formatHoursMinutes(r.totalStudySeconds)} | Streak=${lab.completionStreakDays} days")
                appendLine("- Weekly Revisions Due/Overdue: ${lab.dueRevisions.size} ($dueRevisionNames)")
                appendLine("- Unresolved Weak Topics: ${lab.unresolvedWeakTopicsCount} ($unresolvedWeakNames)")
                appendLine("- Model Tests Taken: ${lab.examResults.size} (Avg=${String.format(Locale.US, "%.1f", lab.overallExamAveragePercent)}%)")
                appendLine("- Active Target Missions: $activeMissionsText")
            }.trimEnd()
        }
    }
}
