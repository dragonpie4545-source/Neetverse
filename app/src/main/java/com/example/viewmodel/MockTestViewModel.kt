package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MockAnalysisSummary
import com.example.data.model.MockTestConfig
import com.example.data.model.NeetSubject
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionPaletteStatus
import com.example.data.model.SubjectPerformance
import com.example.data.repository.NeetverseRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ActiveMockExamState(
    val config: MockTestConfig,
    val questions: List<QuestionItem>,
    val currentIndex: Int = 0,
    val selectedSubjectFilter: NeetSubject? = null,
    val selectedAnswers: Map<String, Int> = emptyMap(),
    val paletteStatuses: Map<String, QuestionPaletteStatus> = emptyMap(),
    val timePerQuestionSec: Map<String, Int> = emptyMap(),
    val remainingSeconds: Int,
    val totalDurationSeconds: Int,
    val submitted: Boolean = false,
    val autoSubmitted: Boolean = false,
    val showSubmitDialog: Boolean = false,
    val saveStatusMessage: String? = null,
)

class MockTestViewModel(
    private val repo: NeetverseRepository,
) : ViewModel() {

    private val _activeExam = MutableStateFlow<ActiveMockExamState?>(null)
    val activeExam: StateFlow<ActiveMockExamState?> = _activeExam.asStateFlow()

    private val _latestAnalysis = MutableStateFlow<MockAnalysisSummary?>(null)
    val latestAnalysis: StateFlow<MockAnalysisSummary?> = _latestAnalysis.asStateFlow()

    private var countdownJob: Job? = null

    fun startTest(config: MockTestConfig, questionPool: List<QuestionItem>): Boolean {
        val filtered = questionPool.filter { q ->
            val subjMatch = q.subject in config.selectedSubjects
            val chapMatch = config.selectedChapterId == null || q.chapterId == config.selectedChapterId
            subjMatch && chapMatch
        }
        val selected = filtered.shuffled().take(config.questionCount.coerceIn(1, filtered.size.coerceAtLeast(1)))
        if (selected.isEmpty()) return false

        val initialStatuses = selected.associateIndexed { idx, q ->
            q.id to if (idx == 0) QuestionPaletteStatus.NOT_ANSWERED else QuestionPaletteStatus.NOT_VISITED
        }
        val durationSec = config.durationMinutes.coerceIn(1, 300) * 60
        _activeExam.value = ActiveMockExamState(
            config = config.copy(questionCount = selected.size),
            questions = selected,
            currentIndex = 0,
            selectedSubjectFilter = null,
            selectedAnswers = emptyMap(),
            paletteStatuses = initialStatuses,
            timePerQuestionSec = emptyMap(),
            remainingSeconds = durationSec,
            totalDurationSeconds = durationSec,
        )
        startTimerLoop()
        return true
    }

    private fun startTimerLoop() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val exam = _activeExam.value ?: break
                if (exam.submitted) break
                val currentQ = exam.questions.getOrNull(exam.currentIndex)
                val updatedTimes = if (currentQ != null) {
                    exam.timePerQuestionSec.toMutableMap().apply {
                        put(currentQ.id, (get(currentQ.id) ?: 0) + 1)
                    }
                } else exam.timePerQuestionSec
                val nextRemaining = exam.remainingSeconds - 1
                if (nextRemaining <= 0) {
                    _activeExam.value = exam.copy(remainingSeconds = 0, timePerQuestionSec = updatedTimes)
                    submitTest(autoSubmitted = true)
                    break
                } else {
                    _activeExam.value = exam.copy(remainingSeconds = nextRemaining, timePerQuestionSec = updatedTimes)
                }
            }
        }
    }

    fun selectSubjectFilter(subject: NeetSubject?) {
        val exam = _activeExam.value ?: return
        val firstMatchingIdx = if (subject == null) {
            exam.currentIndex
        } else {
            exam.questions.indexOfFirst { it.subject == subject }.takeIf { it >= 0 } ?: exam.currentIndex
        }
        jumpToIndex(firstMatchingIdx, subjectFilter = subject)
    }

    fun jumpToIndex(index: Int, subjectFilter: NeetSubject? = _activeExam.value?.selectedSubjectFilter) {
        val exam = _activeExam.value ?: return
        val safeIdx = index.coerceIn(0, (exam.questions.size - 1).coerceAtLeast(0))
        val targetQ = exam.questions[safeIdx]
        val updatedStatuses = exam.paletteStatuses.toMutableMap()
        if (updatedStatuses[targetQ.id] == QuestionPaletteStatus.NOT_VISITED) {
            updatedStatuses[targetQ.id] = QuestionPaletteStatus.NOT_ANSWERED
        }
        _activeExam.value = exam.copy(
            currentIndex = safeIdx,
            selectedSubjectFilter = subjectFilter,
            paletteStatuses = updatedStatuses,
        )
    }

    fun selectOption(optionIndex: Int) {
        val exam = _activeExam.value ?: return
        if (exam.submitted) return
        val q = exam.questions.getOrNull(exam.currentIndex) ?: return
        val updatedAnswers = exam.selectedAnswers.toMutableMap().apply { put(q.id, optionIndex) }
        val updatedStatuses = exam.paletteStatuses.toMutableMap()
        val cur = updatedStatuses[q.id]
        updatedStatuses[q.id] = if (cur == QuestionPaletteStatus.MARKED || cur == QuestionPaletteStatus.ANSWERED_MARKED) {
            QuestionPaletteStatus.ANSWERED_MARKED
        } else {
            QuestionPaletteStatus.ANSWERED
        }
        _activeExam.value = exam.copy(selectedAnswers = updatedAnswers, paletteStatuses = updatedStatuses)
    }

    fun clearResponse() {
        val exam = _activeExam.value ?: return
        val q = exam.questions.getOrNull(exam.currentIndex) ?: return
        val updatedAnswers = exam.selectedAnswers.toMutableMap().apply { remove(q.id) }
        val updatedStatuses = exam.paletteStatuses.toMutableMap().apply {
            val cur = get(q.id)
            put(
                q.id,
                if (cur == QuestionPaletteStatus.ANSWERED_MARKED || cur == QuestionPaletteStatus.MARKED)
                    QuestionPaletteStatus.MARKED
                else QuestionPaletteStatus.NOT_ANSWERED,
            )
        }
        _activeExam.value = exam.copy(selectedAnswers = updatedAnswers, paletteStatuses = updatedStatuses)
    }

    fun markForReviewAndNext() {
        val exam = _activeExam.value ?: return
        val q = exam.questions.getOrNull(exam.currentIndex) ?: return
        val hasAnswer = exam.selectedAnswers.containsKey(q.id)
        val updatedStatuses = exam.paletteStatuses.toMutableMap().apply {
            put(q.id, if (hasAnswer) QuestionPaletteStatus.ANSWERED_MARKED else QuestionPaletteStatus.MARKED)
        }
        _activeExam.value = exam.copy(paletteStatuses = updatedStatuses)
        val next = (exam.currentIndex + 1).coerceAtMost(exam.questions.lastIndex)
        jumpToIndex(next)
    }

    fun saveAndNext() {
        val exam = _activeExam.value ?: return
        val q = exam.questions.getOrNull(exam.currentIndex) ?: return
        val updatedStatuses = exam.paletteStatuses.toMutableMap()
        updatedStatuses[q.id] = if (exam.selectedAnswers.containsKey(q.id)) {
            QuestionPaletteStatus.ANSWERED
        } else {
            QuestionPaletteStatus.NOT_ANSWERED
        }
        _activeExam.value = exam.copy(paletteStatuses = updatedStatuses)
        if (exam.currentIndex < exam.questions.lastIndex) {
            jumpToIndex(exam.currentIndex + 1)
        }
    }

    fun setShowSubmitDialog(show: Boolean) {
        _activeExam.value = _activeExam.value?.copy(showSubmitDialog = show)
    }

    fun submitTest(autoSubmitted: Boolean = false) {
        val exam = _activeExam.value ?: return
        if (exam.submitted) return
        countdownJob?.cancel()

        val markCorrect = exam.config.markCorrect
        val markWrong = exam.config.markWrong
        var correct = 0
        var incorrect = 0
        var unattempted = 0
        val wrongIds = mutableListOf<String>()
        val wrongChapterCounts = mutableMapOf<String, Int>()

        val subjectGroups = exam.questions.groupBy { it.subject.displayName }
        val subjectBreakdowns = subjectGroups.map { (subj, qs) ->
            var sc = 0
            var si = 0
            var su = 0
            qs.forEach { q ->
                val ans = exam.selectedAnswers[q.id]
                when {
                    ans == null -> {
                        su++; unattempted++
                    }
                    ans == q.correctIndex -> {
                        sc++; correct++
                    }
                    else -> {
                        si++; incorrect++
                        wrongIds.add(q.id)
                        wrongChapterCounts[q.chapterTitle] = (wrongChapterCounts[q.chapterTitle] ?: 0) + 1
                    }
                }
            }
            val score = sc * markCorrect + si * markWrong
            val maxScore = qs.size * markCorrect
            val attempted = sc + si
            val acc = if (attempted == 0) 0 else ((sc * 100.0) / attempted).toInt()
            SubjectPerformance(subj, qs.size, sc, si, su, score, maxScore, acc)
        }

        val totalScore = correct * markCorrect + incorrect * markWrong
        val maxScore = exam.questions.size * markCorrect
        val totalAttempted = correct + incorrect
        val overallAccuracy = if (totalAttempted == 0) 0 else ((correct * 100.0) / totalAttempted).toInt()
        val timeSpent = (exam.totalDurationSeconds - exam.remainingSeconds).coerceAtLeast(1)
        val avgSec = if (exam.questions.isEmpty()) 0 else timeSpent / exam.questions.size
        val weakChapters = wrongChapterCounts.entries.sortedByDescending { it.value }.map { it.key }.take(5)

        val suggestions = buildList {
            if (overallAccuracy < 65) add("Prioritize accuracy over guessing — each wrong answer costs $markWrong mark(s).")
            if (unattempted > exam.questions.size / 3) add("Time management check: ${unattempted} question(s) left unattempted. Aim for ~50 sec per Biology question.")
            val weakest = subjectBreakdowns.minByOrNull { it.accuracyPercent }
            if (weakest != null && weakest.accuracyPercent < 70) {
                add("Focus next revision block on ${weakest.subject} (${weakest.accuracyPercent}% accuracy).")
            }
            if (weakChapters.isNotEmpty()) {
                add("Revise NCERT lines & solve targeted MCQs for: ${weakChapters.take(2).joinToString(", ")}.")
            }
            if (isEmpty()) add("Excellent accuracy! Increase difficulty level or attempt a full 4-subject mock next.")
        }

        val summary = MockAnalysisSummary(
            title = exam.config.title,
            testType = exam.config.testType,
            markCorrect = markCorrect,
            markWrong = markWrong,
            totalScore = totalScore,
            maxScore = maxScore,
            correctCount = correct,
            incorrectCount = incorrect,
            unattemptedCount = unattempted,
            durationSeconds = exam.totalDurationSeconds,
            totalTimeSpentSeconds = timeSpent,
            avgSecondsPerQuestion = avgSec,
            accuracyPercent = overallAccuracy,
            subjectBreakdowns = subjectBreakdowns,
            weakChapters = weakChapters,
            wrongQuestionIds = wrongIds,
            questions = exam.questions,
            selectedAnswers = exam.selectedAnswers,
            timePerQuestionSec = exam.timePerQuestionSec,
            suggestions = suggestions,
        )

        _latestAnalysis.value = summary
        _activeExam.value = exam.copy(submitted = true, autoSubmitted = autoSubmitted, showSubmitDialog = false)

        viewModelScope.launch {
            val subjectScoreMap = subjectBreakdowns.associate { it.subject to it.score }
            val result = repo.saveMockAttempt(
                testTitle = summary.title,
                testType = summary.testType,
                markCorrect = markCorrect,
                markWrong = markWrong,
                totalScore = totalScore,
                maxScore = maxScore,
                correctCount = correct,
                incorrectCount = incorrect,
                unattemptedCount = unattempted,
                durationSeconds = exam.totalDurationSeconds,
                totalTimeSpentSeconds = timeSpent,
                subjectScores = subjectScoreMap,
                weakChapters = weakChapters,
                wrongQuestionIds = wrongIds,
            )
            if (result.isSuccess) {
                val xpGain = (correct * 12 + 30).coerceAtLeast(20)
                val normalizedOut720 = if (maxScore > 0) ((totalScore.coerceAtLeast(0) * 720.0) / maxScore).toInt() else 0
                repo.awardXpAndStreak(
                    addXp = xpGain,
                    todayKey = todayDateKey(),
                    yesterdayKey = yesterdayDateKey(),
                    candidateBestScore = normalizedOut720.coerceIn(0, 720),
                )
            }
            _activeExam.value = _activeExam.value?.copy(
                saveStatusMessage = if (result.isSuccess) "Saved to cloud & analytics." else "Score computed locally; sync pending (${result.exceptionOrNull()?.message})."
            )
        }
    }

    fun pushMistakesToNotebook(summary: MockAnalysisSummary, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            var count = 0
            summary.wrongQuestionIds.forEach { qId ->
                val q = summary.questions.firstOrNull { it.id == qId } ?: return@forEach
                repo.upsertQuestionState(
                    questionId = q.id,
                    subject = q.subject.displayName,
                    chapterId = q.chapterId,
                    inMistakeNotebook = true,
                    lastAttemptCorrect = false,
                    incrementAttempt = true,
                ).onSuccess { count++ }
            }
            onDone(count)
        }
    }

    fun abandonExam() {
        countdownJob?.cancel()
        _activeExam.value = null
    }

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }
}

private inline fun <T, K, V> List<T>.associateIndexed(transform: (Int, T) -> Pair<K, V>): Map<K, V> {
    val map = LinkedHashMap<K, V>(size)
    for (i in indices) {
        val (k, v) = transform(i, this[i])
        map[k] = v
    }
    return map
}
