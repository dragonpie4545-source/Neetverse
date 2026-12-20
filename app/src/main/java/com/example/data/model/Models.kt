package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

// ---------- UI State ----------
sealed interface AsyncState<out T> {
    data object Loading : AsyncState<Nothing>
    data class Success<T>(val data: T) : AsyncState<T>
    data class Error(val message: String) : AsyncState<Nothing>
}

// ---------- Navigation ----------
enum class MainTab(val label: String) {
    HOME("Home"),
    SYLLABUS("Syllabus"),
    PRACTICE("Practice"),
    AI_TUTOR("AI Tutor"),
    ANALYTICS("Analytics"),
}

sealed interface SubRoute {
    data object None : SubRoute
    data class ChapterDetail(val chapterId: String) : SubRoute
    data object MockLobby : SubRoute
    data object MockExam : SubRoute
    data object MockAnalysis : SubRoute
    data object MoreHub : SubRoute
    data object StudyTimer : SubRoute
    data object RevisionCentre : SubRoute
    data object BacklogManager : SubRoute
    data object Timetable : SubRoute
    data object NcertLibrary : SubRoute
    data object Gamification : SubRoute
    data object ProfileSettings : SubRoute
    data object Subscription : SubRoute
    data object GlobalSearch : SubRoute
}

// ---------- Immutable Catalog Models ----------
enum class NeetSubject(val displayName: String, val shortCode: String) {
    PHYSICS("Physics", "PHY"),
    CHEMISTRY("Chemistry", "CHEM"),
    BOTANY("Botany", "BOT"),
    ZOOLOGY("Zoology", "ZOO");

    companion object {
        fun fromString(raw: String): NeetSubject =
            entries.firstOrNull { it.displayName.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: PHYSICS
    }
}

enum class QuestionFormat(val label: String) {
    MCQ("MCQ"),
    ASSERTION_REASON("Assertion-Reason"),
    STATEMENT("Statement-Based"),
    MATCH_FOLLOWING("Match Following"),
    HIGH_DIFFICULTY("High Difficulty"),
}

data class ChapterCatalogItem(
    val id: String,
    val subject: NeetSubject,
    val classLevel: String, // "11" or "12"
    val title: String,
    val unitName: String,
    val defaultLectures: Int,
    val defaultDifficulty: String, // Easy / Medium / Hard
    val weightageLabel: String,
    val importantTopics: List<String>,
    val ncertLines: List<String>,
    val formulas: List<String>,
    val diagramNotes: List<String>,
    val pyqGuidance: String,
)

data class QuestionItem(
    val id: String,
    val subject: NeetSubject,
    val chapterId: String,
    val chapterTitle: String,
    val format: QuestionFormat,
    val difficulty: String, // Easy / Medium / Hard
    val sourceBadge: String, // Always honest: "NCERT-Based Practice", "Concept Check", "AI-Generated Practice"
    val stem: String,
    val options: List<String>, // 4 options
    val correctIndex: Int, // 0..3
    val solution: String,
    val ncertRef: String,
)

// ---------- Mock Test Runtime Models ----------
enum class QuestionPaletteStatus {
    NOT_VISITED,
    NOT_ANSWERED,
    ANSWERED,
    MARKED,
    ANSWERED_MARKED,
}

data class MockTestConfig(
    val title: String,
    val testType: String, // full / subject / chapter / custom
    val selectedSubjects: List<NeetSubject> = NeetSubject.entries,
    val selectedChapterId: String? = null,
    val questionCount: Int = 20,
    val durationMinutes: Int = 180,
    val markCorrect: Int = 4,
    val markWrong: Int = -1,
)

data class SubjectPerformance(
    val subject: String,
    val total: Int,
    val correct: Int,
    val incorrect: Int,
    val unattempted: Int,
    val score: Int,
    val maxScore: Int,
    val accuracyPercent: Int,
)

data class MockAnalysisSummary(
    val title: String,
    val testType: String,
    val markCorrect: Int,
    val markWrong: Int,
    val totalScore: Int,
    val maxScore: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val unattemptedCount: Int,
    val durationSeconds: Int,
    val totalTimeSpentSeconds: Int,
    val avgSecondsPerQuestion: Int,
    val accuracyPercent: Int,
    val subjectBreakdowns: List<SubjectPerformance>,
    val weakChapters: List<String>,
    val wrongQuestionIds: List<String>,
    val questions: List<QuestionItem>,
    val selectedAnswers: Map<String, Int>,
    val timePerQuestionSec: Map<String, Int>,
    val suggestions: List<String>,
)

// ---------- Firestore Persisted Models (Zero `is`-prefixed Booleans, No `id` written in maps) ----------
@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "NEET Aspirant",
    val targetYear: Int = 2027,
    val targetScore: Int = 680,
    val dailyGoalHours: Double = 8.0,
    val preferredLanguage: String = "hinglish",
    val xp: Int = 0,
    val streakDays: Int = 0,
    val bestScore: Int = 0,
    val lastStudyDateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChapterProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chapterId: String = "",
    val subject: String = "Physics",
    val completed: Boolean = false,
    val lecturesDone: Int = 0,
    val lecturesTotal: Int = 6,
    val notes: String = "",
    val revisionStage: Int = 0,
    val ncertChecks: List<Boolean> = emptyList(),
    val difficulty: String = "Medium",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Physics",
    val mode: String = "pomodoro",
    val sessionType: String = "self_study",
    val durationSeconds: Int = 0,
    val dateKey: String = "",
    val chapterId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MockAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val testTitle: String = "",
    val testType: String = "full",
    val markCorrect: Int = 4,
    val markWrong: Int = -1,
    val totalScore: Int = 0,
    val maxScore: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val unattemptedCount: Int = 0,
    val durationSeconds: Int = 10800,
    val totalTimeSpentSeconds: Int = 0,
    val subjectScores: Map<String, Long> = emptyMap(),
    val weakChapters: List<String> = emptyList(),
    val wrongQuestionIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class QuestionState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val questionId: String = "",
    val subject: String = "Physics",
    val chapterId: String = "",
    val bookmarked: Boolean = false,
    val inMistakeNotebook: Boolean = false,
    val lastAttemptCorrect: Boolean = false,
    val attemptCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Flashcard(
    @DocumentId val id: String = "",
    val userId: String = "",
    val front: String = "",
    val back: String = "",
    val subject: String = "Botany",
    val chapterId: String = "",
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 1,
    val reps: Int = 0,
    val nextReviewEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BacklogItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "Physics",
    val itemType: String = "lecture",
    val priority: String = "high",
    val targetDateKey: String = "",
    val done: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlannerTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "self_study",
    val subject: String = "Physics",
    val startTimeLabel: String = "06:00 AM",
    val durationMinutes: Int = 60,
    val dateKey: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NcertNoteDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val classLevel: String = "11",
    val subject: String = "Botany",
    val title: String = "",
    val localUri: String = "",
    val personalNotes: String = "",
    val highlights: String = "",
    val bookmarked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AiMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val mode: String = "Explain Concept",
    val language: String = "hinglish",
    val text: String = "",
    val hasImage: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)
