package com.example.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.catalog.QuestionBankCatalog
import com.example.data.catalog.SyllabusCatalog
import com.example.data.model.AsyncState
import com.example.data.model.BacklogItem
import com.example.data.model.ChapterProgress
import com.example.data.model.Flashcard
import com.example.data.model.MockAttempt
import com.example.data.model.NcertNoteDoc
import com.example.data.model.NeetSubject
import com.example.data.model.PlannerTask
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionState
import com.example.data.model.StudySession
import com.example.data.model.UserProfile
import com.example.data.repository.NeetverseRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class StudyTimerState(
    val running: Boolean = false,
    val mode: String = "pomodoro", // stopwatch | pomodoro
    val sessionType: String = "self_study", // lecture | self_study
    val selectedSubject: NeetSubject = NeetSubject.PHYSICS,
    val elapsedSeconds: Int = 0,
    val pomodoroMinutes: Int = 25,
    val breakReminderMinutes: Int = 25,
    val breakAlertMessage: String? = null,
)

class NeetverseViewModel(
    private val uid: String,
    private val displayNameFallback: String,
    val repo: NeetverseRepository,
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _timerState = MutableStateFlow(StudyTimerState())
    val timerState: StateFlow<StudyTimerState> = _timerState.asStateFlow()

    private val _extraQuestions = MutableStateFlow<List<QuestionItem>>(emptyList())
    val extraQuestions: StateFlow<List<QuestionItem>> = _extraQuestions.asStateFlow()

    private var timerJob: Job? = null

    private fun <T> Flow<T>.asAsyncState(errorLabel: String): StateFlow<AsyncState<T>> =
        map<T, AsyncState<T>> { AsyncState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                emit(AsyncState.Error(root.message ?: errorLabel))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = AsyncState.Loading,
            )

    val profileState: StateFlow<AsyncState<UserProfile?>> =
        repo.observeProfile(uid).asAsyncState("Failed to load profile.")

    val chaptersState: StateFlow<AsyncState<List<ChapterProgress>>> =
        repo.observeChapters(uid).asAsyncState("Failed to load syllabus progress.")

    val sessionsState: StateFlow<AsyncState<List<StudySession>>> =
        repo.observeStudySessions(uid).asAsyncState("Failed to load study sessions.")

    val mockAttemptsState: StateFlow<AsyncState<List<MockAttempt>>> =
        repo.observeMockAttempts(uid).asAsyncState("Failed to load mock history.")

    val questionStatesState: StateFlow<AsyncState<List<QuestionState>>> =
        repo.observeQuestionStates(uid).asAsyncState("Failed to load question states.")

    val flashcardsState: StateFlow<AsyncState<List<Flashcard>>> =
        repo.observeFlashcards(uid).asAsyncState("Failed to load flashcards.")

    val backlogsState: StateFlow<AsyncState<List<BacklogItem>>> =
        repo.observeBacklogs(uid).asAsyncState("Failed to load backlog items.")

    val plannerTasksState: StateFlow<AsyncState<List<PlannerTask>>> =
        repo.observePlannerTasks(uid).asAsyncState("Failed to load timetable.")

    val ncertDocsState: StateFlow<AsyncState<List<NcertNoteDoc>>> =
        repo.observeNcertDocs(uid).asAsyncState("Failed to load NCERT library.")

    // ---------- Subscription & Dynamic Scan & Pay QR ----------
    private val scanPayGateway: com.example.core.ScanPayGatewayClient = com.example.core.RazorpayQrGatewayClient()

    val subscriptionState: StateFlow<AsyncState<com.example.data.model.UserSubscription?>> =
        repo.observeSubscription(uid).asAsyncState("Failed to load subscription status.")

    val paymentHistoryState: StateFlow<AsyncState<List<com.example.data.model.PaymentHistoryRecord>>> =
        repo.observePaymentHistory(uid).asAsyncState("Failed to load payment history.")

    val entitlements: StateFlow<com.example.data.model.SubscriptionEntitlements> =
        subscriptionState
            .map { state ->
                val sub = (state as? AsyncState.Success)?.data
                com.example.data.model.SubscriptionEntitlements.fromSubscription(sub)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = com.example.data.model.SubscriptionEntitlements(),
            )

    private val _qrLoading = MutableStateFlow(false)
    val qrLoading: StateFlow<Boolean> = _qrLoading.asStateFlow()

    private val _qrSession = MutableStateFlow(
        com.example.core.DynamicQrSession(
            tier = com.example.data.model.MembershipTier.PLUS,
            cycle = com.example.data.model.BillingCycle.MONTHLY,
            amountInr = 49,
            status = if (com.example.core.PaymentGatewayConfig.isBackendConfigured) {
                com.example.core.ScanPayStatus.PENDING
            } else {
                com.example.core.ScanPayStatus.SETUP_REQUIRED
            },
            statusMessage = if (com.example.core.PaymentGatewayConfig.isBackendConfigured) {
                "Tap Generate QR to create a secure payment order."
            } else {
                "Connect PAYMENT_API_BASE_URL (Razorpay HTTPS backend) to generate live dynamic UPI QR codes."
            },
        )
    )
    val qrSession: StateFlow<com.example.core.DynamicQrSession> = _qrSession.asStateFlow()

    fun generateScanPayQr(
        tier: com.example.data.model.MembershipTier,
        cycle: com.example.data.model.BillingCycle,
    ) {
        if (tier == com.example.data.model.MembershipTier.FREE) return
        val plan = com.example.data.model.SubscriptionCatalog.plans.firstOrNull { it.tier == tier } ?: return
        val amount = plan.priceFor(cycle)
        viewModelScope.launch {
            _qrLoading.value = true
            val session = scanPayGateway.createDynamicQr(tier, cycle, amount)
            _qrSession.value = session
            _qrLoading.value = false
            if (session.status == com.example.core.ScanPayStatus.SETUP_REQUIRED) {
                _toastMessage.value = session.statusMessage
            }
        }
    }

    fun refreshScanPayStatus() {
        val current = _qrSession.value
        viewModelScope.launch {
            _qrLoading.value = true
            val updated = scanPayGateway.refreshPaymentStatus(
                orderRefId = current.orderRefId,
                tier = current.tier,
                cycle = current.cycle,
                amountInr = current.amountInr,
            )
            _qrSession.value = updated.copy(
                qrPayloadUri = if (updated.status == com.example.core.ScanPayStatus.PENDING) current.qrPayloadUri else null
            )
            _qrLoading.value = false
            _toastMessage.value = when {
                entitlements.value.verifiedActive ->
                    "Verified! ${entitlements.value.effectiveTier.displayName} is active."
                updated.status == com.example.core.ScanPayStatus.SUCCESSFUL ->
                    "Payment verified! Syncing your subscription status..."
                else -> updated.statusMessage
            }
        }
    }

    fun requestPlanChange(
        targetTier: com.example.data.model.MembershipTier,
        cycle: com.example.data.model.BillingCycle,
    ) {
        if (targetTier == com.example.data.model.MembershipTier.FREE) {
            _toastMessage.value = if (entitlements.value.verifiedActive) {
                "To downgrade to Free, cancel auto-renewal from your payment provider. Access continues until expiry."
            } else {
                "You are already on the Free plan (₹0)."
            }
            return
        }
        generateScanPayQr(targetTier, cycle)
    }

    fun requestCancelSubscription() {
        val ent = entitlements.value
        _toastMessage.value = if (ent.verifiedActive) {
            "Cancellation is processed by your payment provider (Razorpay backend). Your ${ent.effectiveTier.displayName} access continues until expiry."
        } else {
            "You are on the Free plan (₹0). There is no active paid subscription to cancel."
        }
    }

    init {
        viewModelScope.launch {
            repo.ensureProfileExists(displayNameFallback, todayDateKey())
                .onFailure { _toastMessage.value = it.message ?: "Could not initialize profile." }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun addAiGeneratedQuestions(questions: List<QuestionItem>) {
        if (questions.isEmpty()) return
        val existingIds = _extraQuestions.value.map { it.id }.toSet()
        _extraQuestions.value = questions.filterNot { it.id in existingIds } + _extraQuestions.value
        _toastMessage.value = "Added ${questions.size} AI-generated practice question(s)."
    }

    fun allAvailableQuestions(): List<QuestionItem> =
        _extraQuestions.value + QuestionBankCatalog.allQuestions

    // ---------- Profile ----------
    fun updateProfile(
        displayName: String,
        targetYear: Int,
        targetScore: Int,
        dailyGoalHours: Double,
        preferredLanguage: String,
    ) {
        viewModelScope.launch {
            repo.updateProfile(displayName, targetYear, targetScore, dailyGoalHours, preferredLanguage)
                .onSuccess { _toastMessage.value = "Profile saved." }
                .onFailure { _toastMessage.value = it.message ?: "Failed to save profile." }
        }
    }

    // ---------- Syllabus Chapter Progress ----------
    fun saveChapterProgress(
        chapterId: String,
        subject: String,
        completed: Boolean,
        lecturesDone: Int,
        lecturesTotal: Int,
        notes: String,
        revisionStage: Int,
        ncertChecks: List<Boolean>,
        difficulty: String,
    ) {
        viewModelScope.launch {
            repo.saveChapterProgress(
                chapterId, subject, completed, lecturesDone, lecturesTotal, notes, revisionStage, ncertChecks, difficulty
            ).onSuccess {
                if (completed) {
                    repo.awardXpAndStreak(40, todayDateKey(), yesterdayDateKey())
                }
                _toastMessage.value = "Chapter progress saved offline & synced."
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to save chapter."
            }
        }
    }

    // ---------- Question Bank ----------
    fun toggleBookmark(question: QuestionItem, current: Boolean) {
        viewModelScope.launch {
            repo.upsertQuestionState(
                questionId = question.id,
                subject = question.subject.displayName,
                chapterId = question.chapterId,
                bookmarked = !current,
            ).onFailure { _toastMessage.value = it.message ?: "Failed to update bookmark." }
        }
    }

    fun recordQuestionAttempt(question: QuestionItem, correct: Boolean) {
        viewModelScope.launch {
            repo.upsertQuestionState(
                questionId = question.id,
                subject = question.subject.displayName,
                chapterId = question.chapterId,
                inMistakeNotebook = !correct,
                lastAttemptCorrect = correct,
                incrementAttempt = true,
            ).onSuccess {
                if (correct) {
                    repo.awardXpAndStreak(10, todayDateKey(), yesterdayDateKey())
                }
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to save attempt."
            }
        }
    }

    fun resolveMistake(questionState: QuestionState) {
        viewModelScope.launch {
            repo.upsertQuestionState(
                questionId = questionState.questionId,
                subject = questionState.subject,
                chapterId = questionState.chapterId,
                inMistakeNotebook = false,
            ).onSuccess { _toastMessage.value = "Marked resolved in Mistake Notebook." }
        }
    }

    // ---------- Smart Study Timer ----------
    fun setTimerMode(mode: String) {
        _timerState.value = _timerState.value.copy(mode = mode, breakAlertMessage = null)
    }

    fun setTimerSubject(subject: NeetSubject) {
        _timerState.value = _timerState.value.copy(selectedSubject = subject)
    }

    fun setTimerSessionType(type: String) {
        _timerState.value = _timerState.value.copy(sessionType = type)
    }

    fun setPomodoroMinutes(mins: Int) {
        _timerState.value = _timerState.value.copy(pomodoroMinutes = mins.coerceIn(5, 90), breakReminderMinutes = mins.coerceIn(5, 90))
    }

    fun toggleTimer() {
        val current = _timerState.value
        if (current.running) {
            timerJob?.cancel()
            _timerState.value = current.copy(running = false)
        } else {
            _timerState.value = current.copy(running = true, breakAlertMessage = null)
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (isActive && _timerState.value.running) {
                    delay(1000L)
                    val s = _timerState.value
                    val nextElapsed = s.elapsedSeconds + 1
                    val targetSec = s.pomodoroMinutes * 60
                    if (s.mode == "pomodoro" && nextElapsed >= targetSec) {
                        _timerState.value = s.copy(
                            elapsedSeconds = targetSec,
                            running = false,
                            breakAlertMessage = "Pomodoro complete! Take a 5-minute stretch & water break.",
                        )
                        saveCurrentTimerSession()
                        break
                    } else {
                        val breakMsg = if (s.mode == "stopwatch" && nextElapsed > 0 && nextElapsed % (s.breakReminderMinutes * 60) == 0) {
                            "Reminder: ${s.breakReminderMinutes} min focused! Rest your eyes for 2 minutes."
                        } else s.breakAlertMessage
                        _timerState.value = s.copy(elapsedSeconds = nextElapsed, breakAlertMessage = breakMsg)
                    }
                }
            }
        }
    }

    fun dismissBreakAlert() {
        _timerState.value = _timerState.value.copy(breakAlertMessage = null)
    }

    fun resetTimer() {
        timerJob?.cancel()
        _timerState.value = _timerState.value.copy(running = false, elapsedSeconds = 0, breakAlertMessage = null)
    }

    fun saveCurrentTimerSession() {
        val s = _timerState.value
        if (s.elapsedSeconds < 5) {
            _toastMessage.value = "Study at least 5 seconds to log a session."
            return
        }
        timerJob?.cancel()
        val duration = s.elapsedSeconds
        _timerState.value = s.copy(running = false, elapsedSeconds = 0)
        viewModelScope.launch {
            repo.logStudySession(
                subject = s.selectedSubject.displayName,
                mode = s.mode,
                sessionType = s.sessionType,
                durationSeconds = duration,
                dateKey = todayDateKey(),
            ).onSuccess {
                val xpGain = (duration / 60).coerceAtLeast(5) * 2
                repo.awardXpAndStreak(xpGain, todayDateKey(), yesterdayDateKey())
                _toastMessage.value = "Logged ${duration / 60}m ${duration % 60}s of ${s.selectedSubject.displayName} (+$xpGain XP)!"
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to save study session."
            }
        }
    }

    // ---------- Spaced Repetition Flashcards ----------
    fun addFlashcard(front: String, back: String, subject: String) {
        if (front.isBlank() || back.isBlank()) {
            _toastMessage.value = "Enter both question and answer."
            return
        }
        viewModelScope.launch {
            repo.addFlashcard(front, back, subject)
                .onSuccess {
                    repo.awardXpAndStreak(10, todayDateKey(), yesterdayDateKey())
                    _toastMessage.value = "Flashcard saved for offline revision."
                }
                .onFailure { _toastMessage.value = it.message ?: "Failed to save flashcard." }
        }
    }

    fun seedStarterFlashcards() {
        viewModelScope.launch {
            var count = 0
            QuestionBankCatalog.starterFlashcards.forEach { (subject, front, back) ->
                repo.addFlashcard(front, back, subject).onSuccess { count++ }
            }
            _toastMessage.value = "Added $count starter NCERT flashcards."
        }
    }

    // SM-2 rating: 0 = Again, 1 = Hard, 2 = Good, 3 = Easy
    fun reviewFlashcard(card: Flashcard, quality: Int) {
        val now = System.currentTimeMillis()
        val (newReps, newInterval, newEase) = when (quality) {
            0 -> Triple(0, 0, (card.easeFactor - 0.2).coerceAtLeast(1.3))
            1 -> Triple(card.reps + 1, 1.coerceAtLeast((card.intervalDays * 1.2).toInt()), (card.easeFactor - 0.1).coerceAtLeast(1.3))
            2 -> {
                val interval = when (card.reps) {
                    0 -> 1
                    1 -> 3
                    else -> (card.intervalDays * card.easeFactor).toInt().coerceAtLeast(2)
                }
                Triple(card.reps + 1, interval, card.easeFactor)
            }
            else -> {
                val interval = when (card.reps) {
                    0 -> 4
                    else -> (card.intervalDays * card.easeFactor * 1.3).toInt().coerceAtLeast(5)
                }
                Triple(card.reps + 1, interval, (card.easeFactor + 0.15).coerceAtMost(3.5))
            }
        }
        val nextEpoch = if (newInterval == 0) now + 10 * 60_000L else now + newInterval * 86_400_000L
        viewModelScope.launch {
            repo.reviewFlashcard(card.id, newEase, newInterval, newReps, nextEpoch)
                .onSuccess { repo.awardXpAndStreak(8, todayDateKey(), yesterdayDateKey()) }
        }
    }

    fun deleteFlashcard(cardId: String) {
        viewModelScope.launch { repo.deleteFlashcard(cardId) }
    }

    // ---------- Backlog Manager ----------
    fun addBacklog(title: String, subject: String, itemType: String, priority: String, targetDateKey: String) {
        if (title.isBlank()) {
            _toastMessage.value = "Enter backlog title."
            return
        }
        viewModelScope.launch {
            repo.addBacklog(title, subject, itemType, priority, targetDateKey.ifBlank { todayDateKey() })
                .onSuccess { _toastMessage.value = "Added to Backlog Manager." }
                .onFailure { _toastMessage.value = it.message ?: "Failed to add backlog." }
        }
    }

    fun toggleBacklogDone(item: BacklogItem) {
        viewModelScope.launch {
            repo.updateBacklog(item.id, done = !item.done)
                .onSuccess {
                    if (!item.done) repo.awardXpAndStreak(20, todayDateKey(), yesterdayDateKey())
                }
        }
    }

    fun autoDistributeBacklogs(pending: List<BacklogItem>, dailyTarget: Int) {
        if (pending.isEmpty()) return
        val safeTarget = dailyTarget.coerceIn(1, 10)
        val priorityOrder = mapOf("high" to 0, "medium" to 1, "low" to 2)
        val sorted = pending.sortedBy { priorityOrder[it.priority] ?: 1 }
        viewModelScope.launch {
            sorted.forEachIndexed { idx, item ->
                val dayOffset = idx / safeTarget
                val targetKey = offsetDateKey(dayOffset)
                repo.updateBacklog(item.id, targetDateKey = targetKey)
            }
            val totalDays = ((sorted.size - 1) / safeTarget) + 1
            _toastMessage.value = "Distributed ${sorted.size} tasks across $totalDays day(s) ($safeTarget/day)."
        }
    }

    fun deleteBacklog(backlogId: String) {
        viewModelScope.launch { repo.deleteBacklog(backlogId) }
    }

    // ---------- Smart Daily Planner / Timetable ----------
    fun addPlannerTask(title: String, category: String, subject: String?, startTime: String, durationMinutes: Int, dateKey: String) {
        if (title.isBlank()) {
            _toastMessage.value = "Enter task title."
            return
        }
        viewModelScope.launch {
            repo.addPlannerTask(title, category, subject, startTime, durationMinutes, dateKey.ifBlank { todayDateKey() })
                .onSuccess { _toastMessage.value = "Added to timetable." }
                .onFailure { _toastMessage.value = it.message ?: "Failed to add task." }
        }
    }

    fun updatePlannerStatus(task: PlannerTask, newStatus: String) {
        viewModelScope.launch {
            repo.updatePlannerTask(task.id, status = newStatus)
                .onSuccess {
                    if (newStatus == "done") repo.awardXpAndStreak(15, todayDateKey(), yesterdayDateKey())
                }
        }
    }

    fun rescheduleMissedTasks(tasks: List<PlannerTask>) {
        val missed = tasks.filter { it.status == "missed" || (it.status == "pending" && it.dateKey < todayDateKey()) }
        if (missed.isEmpty()) {
            _toastMessage.value = "No missed tasks to reschedule!"
            return
        }
        val tomorrow = offsetDateKey(1)
        val slots = listOf("06:00 AM", "07:30 AM", "04:00 PM", "05:30 PM", "07:30 PM", "09:00 PM")
        viewModelScope.launch {
            missed.forEachIndexed { idx, task ->
                repo.updatePlannerTask(
                    taskId = task.id,
                    status = "pending",
                    dateKey = tomorrow,
                    startTimeLabel = slots[idx % slots.size],
                )
            }
            _toastMessage.value = "Rescheduled ${missed.size} missed task(s) to $tomorrow."
        }
    }

    fun seedStarterTimetable() {
        val today = todayDateKey()
        val items = listOf(
            Triple("Morning NCERT Biology Revision", "revision" to "Botany", "06:00 AM" to 60),
            Triple("School / Self-Study Slot", "school" to "General", "08:30 AM" to 180),
            Triple("Physics Numericals Block", "self_study" to "Physics", "02:30 PM" to 90),
            Triple("Coaching Lecture", "coaching" to "Chemistry", "04:30 PM" to 120),
            Triple("Break & Hydration", "break" to "General", "06:45 PM" to 30),
            Triple("Daily MCQ Practice & Mistakes", "homework" to "Zoology", "08:00 PM" to 60),
        )
        viewModelScope.launch {
            items.forEach { (title, catSub, timeDur) ->
                repo.addPlannerTask(title, catSub.first, catSub.second, timeDur.first, timeDur.second, today)
            }
            _toastMessage.value = "Loaded balanced NEET daily template."
        }
    }

    fun deletePlannerTask(taskId: String) {
        viewModelScope.launch { repo.deletePlannerTask(taskId) }
    }

    // ---------- NCERT Personal Library ----------
    fun saveNcertDoc(
        docId: String? = null,
        classLevel: String,
        subject: String,
        title: String,
        localUri: String? = null,
        personalNotes: String = "",
        highlights: String = "",
        bookmarked: Boolean = false,
    ) {
        if (title.isBlank()) {
            _toastMessage.value = "Enter a document or note title."
            return
        }
        viewModelScope.launch {
            repo.saveNcertDoc(docId, classLevel, subject, title, localUri, personalNotes, highlights, bookmarked)
                .onSuccess { _toastMessage.value = "Saved to NCERT Personal Library." }
                .onFailure { _toastMessage.value = it.message ?: "Failed to save note." }
        }
    }

    fun deleteNcertDoc(docId: String) {
        viewModelScope.launch { repo.deleteNcertDoc(docId) }
    }

    // ---------- Report Export (Android Sharesheet) ----------
    fun sharePerformanceReport(context: Context) {
        val profile = (profileState.value as? AsyncState.Success)?.data
        val chapters = (chaptersState.value as? AsyncState.Success)?.data.orEmpty()
        val sessions = (sessionsState.value as? AsyncState.Success)?.data.orEmpty()
        val mocks = (mockAttemptsState.value as? AsyncState.Success)?.data.orEmpty()

        val completedCh = chapters.count { it.completed }
        val totalCh = SyllabusCatalog.allChapters.size
        val totalHours = sessions.sumOf { it.durationSeconds } / 3600.0
        val avgMock = if (mocks.isEmpty()) 0 else mocks.map { it.totalScore }.average().toInt()
        val bestMock = mocks.maxOfOrNull { it.totalScore } ?: 0

        val report = buildString {
            appendLine("NEETVERSE Performance Report")
            appendLine("Student: ${profile?.displayName ?: "Aspirant"}")
            appendLine("Target: NEET ${profile?.targetYear ?: 2027} • Score Goal ${profile?.targetScore ?: 680}/720")
            appendLine("Streak: ${profile?.streakDays ?: 0} days • XP: ${profile?.xp ?: 0}")
            appendLine("---------------------------------")
            appendLine("Syllabus Progress: $completedCh / $totalCh chapters completed")
            appendLine("Logged Study Time: ${"%.1f".format(totalHours)} hrs across ${sessions.size} session(s)")
            appendLine("Mock Tests Taken: ${mocks.size}")
            if (mocks.isNotEmpty()) {
                appendLine("Best Mock Score: $bestMock | Avg Score: $avgMock")
                mocks.take(5).forEach { m ->
                    appendLine("  • ${m.testTitle}: ${m.totalScore}/${m.maxScore} (C:${m.correctCount} I:${m.incorrectCount} U:${m.unattemptedCount})")
                }
            }
            appendLine("---------------------------------")
            appendLine("Generated by NEETVERSE • One Goal. One Journey. One White Coat.")
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "NEETVERSE Performance Report")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        context.startActivity(Intent.createChooser(intent, "Export Performance Report"))
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}

fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun yesterdayDateKey(): String = offsetDateKey(-1)

fun offsetDateKey(daysOffset: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, daysOffset)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

fun formatDurationHms(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%02d:%02d", m, sec)
}

fun daysUntilNextNeet(targetYear: Int): Long {
    val target = Calendar.getInstance().apply {
        set(Calendar.YEAR, targetYear)
        set(Calendar.MONTH, Calendar.MAY)
        set(Calendar.DAY_OF_MONTH, 4)
        set(Calendar.HOUR_OF_DAY, 14)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
    }
    val diffMs = target.timeInMillis - System.currentTimeMillis()
    return (diffMs / 86_400_000L).coerceAtLeast(0L)
}
