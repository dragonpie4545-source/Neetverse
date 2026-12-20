package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.NeetSubject
import com.example.data.model.QuestionFormat
import com.example.data.model.QuestionItem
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
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "AiTutorRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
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

private const val NEET_TUTOR_SYSTEM_PROMPT = """
You are NEETVERSE AI Mentor, an expert Indian NEET UG tutor for Physics, Chemistry, Botany, and Zoology.
Rules:
1. Keep explanations crystal-clear, structured with clean headings/bullet steps, and strictly aligned with NCERT Class 11 & 12 concepts.
2. When language is Hinglish, explain naturally in warm, simple Hinglish (Hindi + English mix in Latin script) while keeping scientific terms, formulas, SI units, and reactions in accurate English.
3. For Physics numericals, ALWAYS show: Given -> Formula -> Substitution -> Calculation -> Final Answer with SI Unit + Common NEET Trap.
4. For Chemistry reactions & mechanisms, ALWAYS show: Reactants/Reagent -> Intermediate/Mechanism -> Major Product -> Stereochemistry/Exception.
5. For Biology concepts, include high-yield NCERT lines, a clean ASCII text diagram or flowchart when helpful, and memory mnemonics.
6. NEVER claim generated practice questions are actual official NEET PYQs.
7. Be concise yet thorough so students can read easily on a mobile screen.
"""

class AiTutorRepository {
    private val mcqSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "stem" to Schema.string(description = "Clear NEET-level question stem"),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Exactly 4 answer options",
                            ),
                            "correctIndex" to Schema.integer(description = "Zero-based correct option index from 0 to 3"),
                            "solution" to Schema.string(description = "Step-by-step NCERT-aligned solution"),
                            "difficulty" to Schema.string(description = "Easy, Medium, or Hard"),
                            "ncertRef" to Schema.string(description = "Short NCERT chapter reference"),
                        ),
                    ),
                    description = "Generated practice MCQs",
                ),
            ),
        )
    }

    private fun buildTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(NEET_TUTOR_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private fun buildJsonModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(NEET_TUTOR_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = mcqSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryTextModel by lazy {
        buildTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        buildTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryMcqModel by lazy {
        buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackMcqModel by lazy {
        buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamDoubtReply(
        prompt: String,
        mode: String,
        language: String,
        attachedImage: Bitmap?,
        history: List<Content>,
        onPartialText: (String) -> Unit,
    ): String {
        val langInstruction = if (language.equals("hinglish", ignoreCase = true)) {
            "Respond in friendly, simple Hinglish (Roman Hindi + English scientific terms)."
        } else {
            "Respond in clear, structured academic English."
        }
        val composedPrompt = "Mode: $mode\nLanguage: $langInstruction\n\nStudent Question:\n$prompt"

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val accumulated = StringBuilder()
            val stream = if (attachedImage != null) {
                val multimodalContent = content {
                    image(attachedImage)
                    text(composedPrompt)
                }
                model.generateContentStream(multimodalContent)
            } else {
                val chat = model.startChat(history = history)
                chat.sendMessageStream(composedPrompt)
            }
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun generateMcqs(
        topic: String,
        subject: NeetSubject,
        difficulty: String,
        count: Int,
        language: String,
    ): List<QuestionItem> {
        val safeCount = count.coerceIn(1, 5)
        val prompt = """
            Generate exactly $safeCount high-yield NEET UG practice MCQs on "$topic" under ${subject.displayName}.
            Difficulty: $difficulty.
            Explanation style: ${if (language == "hinglish") "Simple Hinglish" else "Clear English"}.
            Strictly NCERT-aligned. Return 4 distinct options per question and accurate zero-based correctIndex.
        """.trimIndent()

        val jsonRaw = runWithFallback(primaryMcqModel, fallbackMcqModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonRaw.isBlank()) throw IllegalStateException("AI returned an empty MCQ payload.")
        val root = JSONObject(jsonRaw)
        val arr = root.getJSONArray("questions")
        val results = mutableListOf<QuestionItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val optsArr = obj.getJSONArray("options")
            val options = (0 until optsArr.length()).map { optsArr.getString(it) }.take(4)
            if (options.size < 4) continue
            val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, 3)
            results.add(
                QuestionItem(
                    id = "ai_${UUID.randomUUID().toString().take(8)}",
                    subject = subject,
                    chapterId = "ai_generated",
                    chapterTitle = topic.take(60),
                    format = QuestionFormat.MCQ,
                    difficulty = obj.optString("difficulty", difficulty).ifBlank { difficulty },
                    sourceBadge = "AI-Generated Practice",
                    stem = obj.getString("stem"),
                    options = options,
                    correctIndex = correctIdx,
                    solution = obj.optString("solution", "Refer to NCERT notes for this concept."),
                    ncertRef = obj.optString("ncertRef", "AI-Generated • NCERT Aligned"),
                )
            )
        }
        return results
    }
}
