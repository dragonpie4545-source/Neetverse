package com.example.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PdfBookOpener
import com.example.data.model.AppFeedback
import com.example.data.model.AsyncState
import com.example.data.model.BookAnnotation
import com.example.data.model.BookLibraryItem
import com.example.data.model.NeetSubject
import com.example.data.model.QuestionItem
import com.example.data.model.SupportCatalog
import com.example.data.model.SupportFaq
import com.example.data.model.SupportTicket
import com.example.data.model.SupportTicketMessage
import com.example.data.repository.AiTutorRepository
import com.example.data.repository.BookPassAndSupportRepository
import com.example.data.repository.NeetverseRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookPassAndSupportViewModel(
    private val uid: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val bookRepo: BookPassAndSupportRepository,
    private val appRepo: NeetverseRepository,
    private val aiRepo: AiTutorRepository,
) : ViewModel() {

    val isSupportAdmin: Boolean
        get() {
            val u = Firebase.auth.currentUser ?: return false
            return u.isEmailVerified && u.email.equals(SupportCatalog.ADMIN_EMAIL, ignoreCase = true)
        }

    private fun <T> Flow<T>.toAsyncState(err: String): StateFlow<AsyncState<T>> =
        map<T, AsyncState<T>> { AsyncState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(AsyncState.Error((fsErr ?: error).message ?: err))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AsyncState.Loading)

    val booksState: StateFlow<AsyncState<List<BookLibraryItem>>> =
        bookRepo.observeBooks(uid).toAsyncState("Failed to load book library.")

    val annotationsState: StateFlow<AsyncState<List<BookAnnotation>>> =
        bookRepo.observeAnnotations(uid).toAsyncState("Failed to load saved annotations.")

    val myTicketsState: StateFlow<AsyncState<List<SupportTicket>>> =
        bookRepo.observeMyTickets(uid).toAsyncState("Failed to load support tickets.")

    val faqsState: StateFlow<AsyncState<List<SupportFaq>>> =
        bookRepo.observeFaqs(uid).toAsyncState("Failed to load FAQs.")

    val allTicketsAdminState: StateFlow<AsyncState<List<SupportTicket>>> =
        if (isSupportAdmin) {
            bookRepo.observeAllTicketsAdmin(uid).toAsyncState("Failed to load admin tickets.")
        } else {
            MutableStateFlow(AsyncState.Success(emptyList()))
        }

    val allFeedbackAdminState: StateFlow<AsyncState<List<AppFeedback>>> =
        if (isSupportAdmin) {
            bookRepo.observeAllFeedbackAdmin(uid).toAsyncState("Failed to load feedback.")
        } else {
            MutableStateFlow(AsyncState.Success(emptyList()))
        }

    // Active ticket messages stream
    private val _ticketMessages = MutableStateFlow<AsyncState<List<SupportTicketMessage>>>(AsyncState.Success(emptyList()))
    val ticketMessages: StateFlow<AsyncState<List<SupportTicketMessage>>> = _ticketMessages.asStateFlow()
    private var ticketMsgJob: Job? = null

    // Reader AI assistant state (real Firebase AI Logic — zero fake responses!)
    private val _readerAiLoading = MutableStateFlow(false)
    val readerAiLoading: StateFlow<Boolean> = _readerAiLoading.asStateFlow()

    private val _readerAiAnswer = MutableStateFlow<String?>(null)
    val readerAiAnswer: StateFlow<String?> = _readerAiAnswer.asStateFlow()

    private val _readerAiError = MutableStateFlow<String?>(null)
    val readerAiError: StateFlow<String?> = _readerAiError.asStateFlow()

    private val _readerAiMcqs = MutableStateFlow<List<QuestionItem>>(emptyList())
    val readerAiMcqs: StateFlow<List<QuestionItem>> = _readerAiMcqs.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearReaderAiState() {
        _readerAiAnswer.value = null
        _readerAiError.value = null
        _readerAiMcqs.value = emptyList()
    }

    // ---------- Smart Book Pass Actions ----------
    fun addPdfBook(
        context: Context,
        title: String,
        description: String,
        subject: String,
        subCategory: String,
        classLevel: String,
        uriString: String,
        onAdded: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            val pages = if (uriString.isNotBlank()) PdfBookOpener.inspectPageCount(context, uriString) else 0
            bookRepo.addBook(title, description, subject, subCategory, classLevel, uriString, pages)
                .onSuccess { id ->
                    _statusMessage.value = "Added \"$title\" to Smart Book Pass ($pages pages)."
                    onAdded(id)
                }
                .onFailure { _statusMessage.value = it.message ?: "Failed to add book." }
        }
    }

    fun relinkPdf(context: Context, bookId: String, uriString: String) {
        viewModelScope.launch {
            val pages = PdfBookOpener.inspectPageCount(context, uriString)
            bookRepo.relinkBookUri(bookId, uriString, pages)
                .onSuccess { _statusMessage.value = "PDF re-linked ($pages pages)." }
                .onFailure { _statusMessage.value = it.message ?: "Failed to re-link PDF." }
        }
    }

    fun saveReadingProgress(book: BookLibraryItem, pageIndex: Int, totalPages: Int, addSeconds: Int) {
        viewModelScope.launch {
            bookRepo.updateBookProgress(book.id, pageIndex, totalPages, addSeconds, book.readingSeconds)
        }
    }

    fun toggleFavorite(book: BookLibraryItem) {
        viewModelScope.launch {
            bookRepo.toggleBookFavorite(book.id, book.favorite)
        }
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            bookRepo.deleteBook(bookId)
                .onSuccess { _statusMessage.value = "Book removed from your library." }
                .onFailure { _statusMessage.value = it.message ?: "Failed to remove book." }
        }
    }

    fun saveAnnotation(
        bookId: String,
        subject: String,
        chapterTitle: String,
        pageNumber: Int,
        kind: String,
        colorName: String,
        excerpt: String,
        noteText: String,
        strokeDataJson: String = "",
        existingDocId: String? = null,
    ) {
        viewModelScope.launch {
            bookRepo.saveAnnotation(
                bookId = bookId,
                subject = subject,
                chapterTitle = chapterTitle,
                pageNumber = pageNumber,
                kind = kind,
                colorName = colorName,
                excerpt = excerpt,
                noteText = noteText,
                strokeDataJson = strokeDataJson,
                existingDocId = existingDocId,
            ).onSuccess {
                _statusMessage.value = "Saved ${kind.replace('_', ' ')} on page ${pageNumber + 1}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Failed to save annotation."
            }
        }
    }

    fun deleteAnnotation(annotationId: String) {
        viewModelScope.launch {
            bookRepo.deleteAnnotation(annotationId)
                .onSuccess { _statusMessage.value = "Annotation deleted." }
                .onFailure { _statusMessage.value = it.message ?: "Failed to delete annotation." }
        }
    }

    fun saveHighlightAsFlashcard(subject: String, front: String, back: String) {
        viewModelScope.launch {
            appRepo.addFlashcard(
                front = front.trim().ifBlank { "Key NEET Concept" },
                back = back.trim().ifBlank { front.trim() },
                subject = subject,
                chapterId = "book_pass",
            ).onSuccess {
                _statusMessage.value = "Saved to SM-2 Flashcards in Revision Centre!"
            }.onFailure {
                _statusMessage.value = it.message ?: "Could not save flashcard."
            }
        }
    }

    fun exportAnnotationsText(context: Context, annotations: List<BookAnnotation>) {
        if (annotations.isEmpty()) {
            _statusMessage.value = "No annotations to export yet."
            return
        }
        val body = buildString {
            appendLine("NEETVERSE Smart Book Pass — Saved Highlights & Notes")
            appendLine("Total items: ${annotations.size}")
            appendLine()
            annotations.forEach { a ->
                appendLine("[${a.subject} • ${a.chapterTitle.ifBlank { "Page ${a.pageNumber + 1}" }} • ${a.kind.uppercase()} • ${a.colorName}]")
                if (a.excerpt.isNotBlank()) appendLine("Excerpt: ${a.excerpt}")
                if (a.noteText.isNotBlank()) appendLine("Note: ${a.noteText}")
                appendLine("---")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "NEETVERSE Book Pass Notes")
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, "Export Highlights & Notes"))
    }

    // ---------- Real AI Reading Assistant ----------
    fun askAiAboutPage(
        bookTitle: String,
        subject: String,
        pageNumber: Int,
        excerpt: String,
        actionPrompt: String,
        language: String,
    ) {
        viewModelScope.launch {
            _readerAiLoading.value = true
            _readerAiError.value = null
            _readerAiAnswer.value = ""
            val contextualPrompt = buildString {
                appendLine("Book Context: \"$bookTitle\" | Subject: $subject | Page: ${pageNumber + 1}")
                if (excerpt.isNotBlank()) {
                    appendLine("Selected Text / Topic: \"$excerpt\"")
                }
                appendLine("Task: $actionPrompt")
            }
            try {
                aiRepo.streamDoubtReply(
                    prompt = contextualPrompt,
                    mode = "Smart Book Pass",
                    language = language,
                    attachedImage = null,
                    history = emptyList(),
                    onPartialText = { accumulated ->
                        _readerAiAnswer.value = accumulated
                    },
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Exception) {
                _readerAiError.value = err.message ?: "AI service is unavailable. Verify Firebase AI Logic setup & internet."
            } finally {
                _readerAiLoading.value = false
            }
        }
    }

    fun generateMcqsFromPage(
        bookTitle: String,
        subject: NeetSubject,
        topic: String,
        difficulty: String = "Medium",
        language: String = "english",
    ) {
        viewModelScope.launch {
            _readerAiLoading.value = true
            _readerAiError.value = null
            try {
                val list = aiRepo.generateMcqs(
                    topic = "$bookTitle • $topic".take(60),
                    subject = subject,
                    difficulty = difficulty,
                    count = 3,
                    language = language,
                )
                _readerAiMcqs.value = list
                _statusMessage.value = "Generated ${list.size} AI-Generated Practice MCQs."
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Exception) {
                _readerAiError.value = err.message ?: "Could not generate MCQs right now."
            } finally {
                _readerAiLoading.value = false
            }
        }
    }

    // ---------- Support Hub Actions ----------
    fun openTicketThread(ticketId: String) {
        ticketMsgJob?.cancel()
        _ticketMessages.value = AsyncState.Loading
        ticketMsgJob = viewModelScope.launch {
            bookRepo.observeTicketMessages(uid, ticketId)
                .catch { _ticketMessages.value = AsyncState.Error(it.message ?: "Could not load conversation.") }
                .collect { _ticketMessages.value = AsyncState.Success(it) }
        }
    }

    fun createTicket(
        category: String,
        subject: String,
        description: String,
        screenshotUri: String,
        onCreated: (String) -> Unit,
    ) {
        if (subject.trim().length < 3 || description.trim().length < 5) {
            _statusMessage.value = "Please enter a clear subject and problem description."
            return
        }
        viewModelScope.launch {
            bookRepo.createSupportTicket(userDisplayName, userEmail, category, subject, description, screenshotUri)
                .onSuccess { id ->
                    _statusMessage.value = "Ticket submitted! ID: ${id.take(8).uppercase()}"
                    onCreated(id)
                }
                .onFailure { _statusMessage.value = it.message ?: "Could not submit ticket." }
        }
    }

    fun sendTicketReply(ticketId: String, text: String, asSupportAdmin: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val role = if (asSupportAdmin && isSupportAdmin) "support" else "user"
            val name = if (role == "support") "NEETVERSE Support" else userDisplayName
            bookRepo.addTicketMessage(ticketId, name, role, clean)
                .onFailure { _statusMessage.value = it.message ?: "Failed to send message." }
        }
    }

    fun updateTicketStatus(ticketId: String, newStatus: String) {
        if (!isSupportAdmin) return
        viewModelScope.launch {
            bookRepo.updateTicketStatusAdmin(ticketId, newStatus)
                .onSuccess { _statusMessage.value = "Ticket status updated to ${newStatus.replace('_', ' ')}." }
                .onFailure { _statusMessage.value = it.message ?: "Could not update status." }
        }
    }

    fun submitFeedback(rating: Int, category: String, message: String, onDone: () -> Unit) {
        if (message.trim().length < 3) {
            _statusMessage.value = "Please share a short note with your feedback."
            return
        }
        viewModelScope.launch {
            bookRepo.submitFeedback(userDisplayName, rating, category, message)
                .onSuccess {
                    _statusMessage.value = "Thank you! Your feedback has been saved."
                    onDone()
                }
                .onFailure { _statusMessage.value = it.message ?: "Could not save feedback." }
        }
    }

    fun saveFaq(category: String, question: String, answer: String, existingId: String? = null) {
        if (!isSupportAdmin) return
        viewModelScope.launch {
            bookRepo.saveFaqAdmin(category, question, answer, existingId)
                .onSuccess { _statusMessage.value = "FAQ saved." }
                .onFailure { _statusMessage.value = it.message ?: "Failed to save FAQ." }
        }
    }

    fun deleteFaq(faqId: String) {
        if (!isSupportAdmin) return
        viewModelScope.launch {
            bookRepo.deleteFaqAdmin(faqId)
                .onSuccess { _statusMessage.value = "FAQ deleted." }
                .onFailure { _statusMessage.value = it.message ?: "Failed to delete FAQ." }
        }
    }
}
