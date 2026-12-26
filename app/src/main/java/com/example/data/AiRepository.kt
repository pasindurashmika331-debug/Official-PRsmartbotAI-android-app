package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val TAG = "AiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_EDGE_PX = 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiRepository {

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String? = null,
        responseSchema: Schema? = null,
        maxTokens: Int? = null,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            if (responseSchema != null) {
                responseMimeType = "application/json"
                this.responseSchema = responseSchema
            }
            if (maxTokens != null) {
                maxOutputTokens = maxTokens
            }
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstructionText?.let { text ->
            content { text(text) }
        },
    )

    private fun isAppCheckFailure(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        return "app check" in message || "appcheck" in message
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if (isAppCheckFailure(e) || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithAppCheckRetry(
        model: GenerativeModel,
        timeoutMs: Long,
        onRetry: (() -> Unit)?,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(timeoutMs) { block(model) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isAppCheckFailure(e)) {
                throw e
            }
            Log.w(TAG, "App Check token rejected; forcing single token refresh and retry.", e)
            val refreshResult = withTimeout(12_000L) {
                refreshAppCheckToken(forceRefresh = true)
            }
            refreshResult.onFailure { cause ->
                val detail = cause.localizedMessage ?: cause.javaClass.simpleName
                throw IllegalStateException(
                    "App Check verification failed: $detail. Check internet connection, date/time settings, and Google Play Services.",
                    cause,
                )
            }
            onRetry?.invoke()
            return try {
                withTimeout(timeoutMs) { block(model) }
            } catch (retryError: CancellationException) {
                throw retryError
            } catch (retryError: Exception) {
                if (isAppCheckFailure(retryError)) {
                    throw IllegalStateException(
                        "App Check token was refreshed but rejected by the server (${retryError.localizedMessage ?: "HTTP 403"}).",
                        retryError,
                    )
                }
                throw retryError
            }
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        onRetryWithFallback: (() -> Unit)? = null,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return runWithAppCheckRetry(primary, PRIMARY_TIMEOUT_MS, onRetryWithFallback, block)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        onRetryWithFallback?.invoke()
        return runWithAppCheckRetry(fallback, FALLBACK_TIMEOUT_MS, onRetryWithFallback, block)
    }

    suspend fun streamChatReply(
        historyMessages: List<MessageEntity>,
        userPrompt: String,
        attachedImage: Bitmap?,
        persona: AiPersona,
        preferences: UserPreferences,
        onChunk: (accumulatedText: String) -> Unit,
    ): String {
        val systemText = buildString {
            append(DeveloperIdentity.SYSTEM_INSTRUCTION)
            append("\n\n")
            append(persona.systemPrompt)
            append("\n")
            append(preferences.language.instruction)
            append("\n")
            append(preferences.responseLength.instruction)
            append("\nBe helpful, safe, and respectful. Refuse harmful or illegal requests politely.")
        }

        val primary = buildModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            systemInstructionText = systemText,
        )
        val fallback = buildModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = systemText,
        )

        // Keep up to the last 20 messages for crisp context and low latency.
        val history: List<Content> = historyMessages.takeLast(20).map { msg ->
            content(role = msg.role) {
                text(msg.content)
            }
        }

        val userContent: Content = content(role = "user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(userPrompt.ifBlank { "Please analyze this image and explain what you see." })
        }

        return runWithFallback(
            primary = primary,
            fallback = fallback,
            onRetryWithFallback = { onChunk("") },
        ) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamToolResponse(
        tool: AiTool,
        option: String,
        userInput: String,
        preferences: UserPreferences,
        onChunk: (accumulatedText: String) -> Unit,
    ): String {
        val prompt = when (tool) {
            AiTool.SUMMARIZER ->
                "Summarize the following text using the format '$option'. Highlight key facts clearly.\n\n$userInput"
            AiTool.TRANSLATOR ->
                "Translate the following text using target mode '$option'. Provide the translation clearly first, followed by brief pronunciation or tone notes only if helpful.\n\n$userInput"
            AiTool.EMAIL_WRITER ->
                "Write a ready-to-send email or message in a '$option' tone based on these notes. Include a concise subject line if it is an email.\n\n$userInput"
            AiTool.CODE_HELPER ->
                "Perform the task '$option' for this code/request. Use fenced code blocks with the language tag and concise explanations.\n\n$userInput"
            AiTool.GRAMMAR ->
                "Improve and polish the following text with mode '$option'. Show the corrected version first, then a short bullet list of key edits.\n\n$userInput"
            AiTool.IDEAS ->
                "Generate creative '$option' for:\n\n$userInput"
        }

        val systemText = buildString {
            append(DeveloperIdentity.SYSTEM_INSTRUCTION)
            append("\n\nYou are PR Smartbot AI's dedicated productivity assistant. Format cleanly in Markdown. ")
            append(preferences.language.instruction)
            append(" ")
            append(preferences.responseLength.instruction)
        }

        val primary = buildModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            systemInstructionText = systemText,
        )
        val fallback = buildModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = systemText,
        )

        return runWithFallback(
            primary = primary,
            fallback = fallback,
            onRetryWithFallback = { onChunk("") },
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    private val ideasSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "ideas" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(description = "Short punchy title or label"),
                            "body" to Schema.string(description = "The full ready-to-use caption, title, or idea"),
                            "tag" to Schema.string(description = "One-word mood or category tag"),
                        )
                    ),
                    description = "Exactly 5 distinct high-quality ideas",
                )
            )
        )
    }

    private val primaryIdeasModel by lazy {
        buildModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            systemInstructionText = "${DeveloperIdentity.SYSTEM_INSTRUCTION}\n\nGenerate exactly 5 crisp, creative, original ideas tailored to the user's language and topic.",
            responseSchema = ideasSchema,
            maxTokens = 4096,
        )
    }

    private val fallbackIdeasModel by lazy {
        buildModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = "${DeveloperIdentity.SYSTEM_INSTRUCTION}\n\nGenerate exactly 5 crisp, creative, original ideas tailored to the user's language and topic.",
            responseSchema = ideasSchema,
            maxTokens = 4096,
        )
    }

    suspend fun generateStructuredIdeas(
        option: String,
        topic: String,
        preferences: UserPreferences,
    ): List<StructuredIdea> {
        val prompt = buildString {
            append("Create 5 distinct, ready-to-use '$option' for the following topic:\n\n")
            append(topic)
            append("\n\nLanguage guidance: ")
            append(preferences.language.instruction)
        }

        val jsonText = runWithFallback(primaryIdeasModel, fallbackIdeasModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned an empty response.")
        }

        val root = JSONObject(jsonText)
        val array = root.getJSONArray("ideas")
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    StructuredIdea(
                        title = obj.optString("title", "Idea ${i + 1}"),
                        body = obj.optString("body", ""),
                        tag = obj.optString("tag", option),
                    )
                )
            }
        }
    }

    companion object {
        suspend fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
            try {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext null
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
                var sampleSize = 1
                val maxEdge = max(boundsOpts.outWidth, boundsOpts.outHeight)
                while (maxEdge / sampleSize > MAX_IMAGE_EDGE_PX) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                    ?: return@withContext null
                // Re-encode lightly in memory to ensure compact upload (< 20MB limit).
                val baos = ByteArrayOutputStream()
                decoded.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                val compressed = baos.toByteArray()
                BitmapFactory.decodeByteArray(compressed, 0, compressed.size) ?: decoded
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode selected photo", e)
                null
            }
        }
    }
}
