package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiMessage
import com.example.data.model.AsyncState
import com.example.data.model.NeetSubject
import com.example.data.model.QuestionItem
import com.example.data.repository.AiTutorRepository
import com.example.data.repository.NeetverseRepository
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AiTutorVM"

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val partialText: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

class AiTutorViewModel(
    private val uid: String,
    private val firestoreRepo: NeetverseRepository,
    private val aiRepo: AiTutorRepository,
) : ViewModel() {

    val tutorModes = listOf(
        "Explain Concept",
        "Physics Numerical",
        "Chemistry Mechanism",
        "Biology Diagram",
        "Analyze Mistake",
        "Revision Notes",
        "Study Plan",
    )

    private val _selectedLanguage = MutableStateFlow("hinglish")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _selectedMode = MutableStateFlow(tutorModes.first())
    val selectedMode: StateFlow<String> = _selectedMode.asStateFlow()

    private val _draftInput = MutableStateFlow("")
    val draftInput: StateFlow<String> = _draftInput.asStateFlow()

    private val _attachedImage = MutableStateFlow<Bitmap?>(null)
    val attachedImage: StateFlow<Bitmap?> = _attachedImage.asStateFlow()

    private val _streamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val streamState: StateFlow<AiStreamState> = _streamState.asStateFlow()

    private val _generatedMcqs = MutableStateFlow<List<QuestionItem>>(emptyList())
    val generatedMcqs: StateFlow<List<QuestionItem>> = _generatedMcqs.asStateFlow()

    private val _mcqLoading = MutableStateFlow(false)
    val mcqLoading: StateFlow<Boolean> = _mcqLoading.asStateFlow()

    private val _mcqError = MutableStateFlow<String?>(null)
    val mcqError: StateFlow<String?> = _mcqError.asStateFlow()

    val messagesState: StateFlow<AsyncState<List<AiMessage>>> =
        firestoreRepo.observeAiMessages(uid)
            .map<List<AiMessage>, AsyncState<List<AiMessage>>> { AsyncState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                emit(AsyncState.Error(root.message ?: "Failed to load chat history."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = AsyncState.Loading,
            )

    fun setLanguage(lang: String) {
        _selectedLanguage.value = if (lang == "english") "english" else "hinglish"
    }

    fun setMode(mode: String) {
        _selectedMode.value = mode
    }

    fun updateDraft(text: String) {
        _draftInput.value = text
    }

    fun appendVoiceTranscript(text: String) {
        val current = _draftInput.value.trim()
        _draftInput.value = if (current.isBlank()) text else "$current $text"
    }

    fun setAttachedImage(bitmap: Bitmap?) {
        _attachedImage.value = bitmap?.let(::scaleBitmapSafely)
    }

    fun clearError() {
        _streamState.value = AiStreamState.Idle
        _mcqError.value = null
    }

    fun prefillAndSend(prompt: String, mode: String) {
        _selectedMode.value = mode
        _draftInput.value = prompt
        sendDoubt()
    }

    fun sendDoubt() {
        val prompt = _draftInput.value.trim()
        val image = _attachedImage.value
        if (prompt.isBlank() && image == null) return
        if (_streamState.value is AiStreamState.Loading || _streamState.value is AiStreamState.Streaming) return

        val effectivePrompt = prompt.ifBlank { "Please read this question image carefully and solve it step by step." }
        val mode = _selectedMode.value
        val language = _selectedLanguage.value
        val hasImage = image != null

        _draftInput.value = ""
        _attachedImage.value = null
        _streamState.value = AiStreamState.Loading

        val existingHistory = (messagesState.value as? AsyncState.Success)?.data.orEmpty()
            .takeLast(12)
            .map { msg ->
                content(role = if (msg.role == "model") "model" else "user") {
                    text(msg.text.take(2500))
                }
            }

        viewModelScope.launch {
            firestoreRepo.saveAiMessage("user", mode, language, effectivePrompt, hasImage)
            try {
                val reply = aiRepo.streamDoubtReply(
                    prompt = effectivePrompt,
                    mode = mode,
                    language = language,
                    attachedImage = image,
                    history = existingHistory,
                    onPartialText = { partial ->
                        _streamState.value = AiStreamState.Streaming(partial)
                    },
                )
                if (reply.isNotBlank()) {
                    firestoreRepo.saveAiMessage("model", mode, language, reply, false)
                    firestoreRepo.awardXpAndStreak(12, todayDateKey(), yesterdayDateKey())
                    _streamState.value = AiStreamState.Idle
                } else {
                    _streamState.value = AiStreamState.Error("AI returned an empty reply. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Tutor timed out", e)
                _streamState.value = AiStreamState.Error("Request timed out. Check connection and tap Retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Tutor inference error", e)
                _streamState.value = AiStreamState.Error(e.localizedMessage ?: "AI service error. Please verify Firebase AI Logic/App Check.")
            }
        }
    }

    fun generatePracticeMcqs(topic: String, subject: NeetSubject, difficulty: String, count: Int) {
        if (topic.isBlank() || _mcqLoading.value) return
        _mcqLoading.value = true
        _mcqError.value = null
        viewModelScope.launch {
            try {
                val mcqs = aiRepo.generateMcqs(
                    topic = topic.trim(),
                    subject = subject,
                    difficulty = difficulty,
                    count = count,
                    language = _selectedLanguage.value,
                )
                _generatedMcqs.value = mcqs
                firestoreRepo.awardXpAndStreak(15, todayDateKey(), yesterdayDateKey())
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "MCQ generation timed out", e)
                _mcqError.value = "MCQ generation timed out. Try fewer questions (2-3)."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "MCQ generation failed", e)
                _mcqError.value = e.localizedMessage ?: "Failed to generate MCQs."
            } finally {
                _mcqLoading.value = false
            }
        }
    }

    fun clearChatHistory() {
        val ids = (messagesState.value as? AsyncState.Success)?.data.orEmpty().map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            firestoreRepo.clearAiHistory(uid, ids)
        }
    }

    private fun scaleBitmapSafely(src: Bitmap): Bitmap {
        val maxDim = 1280
        val largest = maxOf(src.width, src.height)
        if (largest <= maxDim) return src
        val ratio = maxDim.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }
}
