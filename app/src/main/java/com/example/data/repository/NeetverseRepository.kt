package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AiMessage
import com.example.data.model.BacklogItem
import com.example.data.model.ChapterProgress
import com.example.data.model.Flashcard
import com.example.data.model.MockAttempt
import com.example.data.model.NcertNoteDoc
import com.example.data.model.PlannerTask
import com.example.data.model.QuestionState
import com.example.data.model.StudySession
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NeetverseRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ).also { instance ->
            try {
                instance.firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
            } catch (_: Exception) {
                // Already initialized; keep existing persistent settings
            }
        }
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google before accessing NEETVERSE data.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> safeSnapshotFlow(
        uid: String,
        path: String,
        inner: Flow<T>,
    ): Flow<T> = inner.catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val ex = fsError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, OperationType.LIST, path)
        }
        throw error
    }

    private fun <T> observeList(
        uid: String,
        subcollection: String,
        clazz: Class<T>,
        orderByField: String? = null,
        descending: Boolean = true,
        limitCount: Long? = null,
    ): Flow<List<T>> = flow {
        require(uid.isNotBlank()) { "Authenticated UID required" }
        val path = "users/$uid/$subcollection"
        var query: Query = userDoc(uid).collection(subcollection)
        if (orderByField != null) {
            query = query.orderBy(orderByField, if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING)
        }
        if (limitCount != null) {
            query = query.limit(limitCount)
        }
        emitAll(
            safeSnapshotFlow(
                uid = uid,
                path = path,
                inner = query.snapshots().map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                },
            )
        )
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "Authenticated UID required" }
        val path = "users/$uid"
        emitAll(
            safeSnapshotFlow(
                uid = uid,
                path = path,
                inner = userDoc(uid).snapshots().map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                },
            )
        )
    }

    fun observeChapters(uid: String): Flow<List<ChapterProgress>> =
        observeList(uid, "chapters", ChapterProgress::class.java)

    fun observeStudySessions(uid: String): Flow<List<StudySession>> =
        observeList(uid, "studySessions", StudySession::class.java, "createdAt", descending = true, limitCount = 120)

    fun observeMockAttempts(uid: String): Flow<List<MockAttempt>> =
        observeList(uid, "mockAttempts", MockAttempt::class.java, "createdAt", descending = true, limitCount = 60)

    fun observeQuestionStates(uid: String): Flow<List<QuestionState>> =
        observeList(uid, "questionStates", QuestionState::class.java)

    fun observeFlashcards(uid: String): Flow<List<Flashcard>> =
        observeList(uid, "flashcards", Flashcard::class.java, "createdAt", descending = true, limitCount = 200)

    fun observeBacklogs(uid: String): Flow<List<BacklogItem>> =
        observeList(uid, "backlogs", BacklogItem::class.java, "createdAt", descending = true, limitCount = 150)

    fun observePlannerTasks(uid: String): Flow<List<PlannerTask>> =
        observeList(uid, "plannerTasks", PlannerTask::class.java, "createdAt", descending = false, limitCount = 150)

    fun observeNcertDocs(uid: String): Flow<List<NcertNoteDoc>> =
        observeList(uid, "ncertDocs", NcertNoteDoc::class.java, "createdAt", descending = true, limitCount = 100)

    fun observeAiMessages(uid: String): Flow<List<AiMessage>> =
        observeList(uid, "aiMessages", AiMessage::class.java, "createdAt", descending = false, limitCount = 100)

    fun observeSubscription(uid: String): Flow<com.example.data.model.UserSubscription?> = flow {
        require(uid.isNotBlank()) { "Authenticated UID required" }
        val ref = userDoc(uid).collection("subscriptions").document("current")
        emitAll(
            safeSnapshotFlow(
                uid = uid,
                path = ref.path,
                inner = ref.snapshots().map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            com.example.data.model.UserSubscription::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else null
                },
            )
        )
    }

    fun observePaymentHistory(uid: String): Flow<List<com.example.data.model.PaymentHistoryRecord>> =
        observeList(
            uid = uid,
            subcollection = "paymentHistory",
            clazz = com.example.data.model.PaymentHistoryRecord::class.java,
            orderByField = "createdAt",
            descending = true,
            limitCount = 50,
        )

    // ---------- Mutations (Result<T>, partial updates, serverTimestamp) ----------
    suspend fun ensureProfileExists(displayName: String, todayKey: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "NEET Aspirant" }.take(80)
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "targetYear" to 2027,
                        "targetScore" to 680,
                        "dailyGoalHours" to 8.0,
                        "preferredLanguage" to "hinglish",
                        "xp" to 0,
                        "streakDays" to 0,
                        "bestScore" to 0,
                        "lastStudyDateKey" to todayKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        targetYear: Int,
        targetScore: Int,
        dailyGoalHours: Double,
        preferredLanguage: String,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "displayName" to displayName.trim().ifBlank { "NEET Aspirant" }.take(80),
                    "targetYear" to targetYear.coerceIn(2025, 2035),
                    "targetScore" to targetScore.coerceIn(100, 720),
                    "dailyGoalHours" to dailyGoalHours.coerceIn(1.0, 18.0),
                    "preferredLanguage" to if (preferredLanguage == "english") "english" else "hinglish",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun awardXpAndStreak(
        addXp: Int,
        todayKey: String,
        yesterdayKey: String,
        candidateBestScore: Int? = null,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val currentXp = (snap.get("xp") as? Number)?.toInt() ?: 0
            val currentStreak = (snap.get("streakDays") as? Number)?.toInt() ?: 0
            val lastKey = snap.getString("lastStudyDateKey").orEmpty()
            val bestScore = (snap.get("bestScore") as? Number)?.toInt() ?: 0
            val newStreak = when {
                lastKey == todayKey -> if (currentStreak == 0) 1 else currentStreak
                lastKey == yesterdayKey -> currentStreak + 1
                else -> 1
            }
            val updates = mutableMapOf<String, Any>(
                "xp" to (currentXp + addXp.coerceAtLeast(0)),
                "streakDays" to newStreak,
                "lastStudyDateKey" to todayKey,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (candidateBestScore != null && candidateBestScore > bestScore) {
                updates["bestScore"] = candidateBestScore.coerceIn(0, 720)
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveChapterProgress(
        chapterId: String,
        subject: String,
        completed: Boolean,
        lecturesDone: Int,
        lecturesTotal: Int,
        notes: String,
        revisionStage: Int,
        ncertChecks: List<Boolean>,
        difficulty: String,
    ): Result<Unit> {
        var path = "chapters/$chapterId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("chapters").document(chapterId)
            path = ref.path
            val safeTotal = lecturesTotal.coerceIn(1, 100)
            val safeDone = lecturesDone.coerceIn(0, safeTotal)
            val safeNotes = notes.take(8000)
            val safeDiff = if (difficulty in listOf("Easy", "Medium", "Hard")) difficulty else "Medium"
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "completed" to completed,
                        "lecturesDone" to safeDone,
                        "lecturesTotal" to safeTotal,
                        "notes" to safeNotes,
                        "revisionStage" to revisionStage.coerceIn(0, 5),
                        "ncertChecks" to ncertChecks.take(20),
                        "difficulty" to safeDiff,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "chapterId" to chapterId.take(80),
                        "subject" to subject,
                        "completed" to completed,
                        "lecturesDone" to safeDone,
                        "lecturesTotal" to safeTotal,
                        "notes" to safeNotes,
                        "revisionStage" to revisionStage.coerceIn(0, 5),
                        "ncertChecks" to ncertChecks.take(20),
                        "difficulty" to safeDiff,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun logStudySession(
        subject: String,
        mode: String,
        sessionType: String,
        durationSeconds: Int,
        dateKey: String,
        chapterId: String? = null,
    ): Result<Unit> {
        var path = "studySessions"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("studySessions").document()
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "subject" to subject,
                "mode" to if (mode == "stopwatch") "stopwatch" else "pomodoro",
                "sessionType" to if (sessionType == "lecture") "lecture" else "self_study",
                "durationSeconds" to durationSeconds.coerceIn(1, 86400),
                "dateKey" to dateKey.take(20),
                "chapterId" to chapterId?.takeIf { it.isNotBlank() }?.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMockAttempt(
        testTitle: String,
        testType: String,
        markCorrect: Int,
        markWrong: Int,
        totalScore: Int,
        maxScore: Int,
        correctCount: Int,
        incorrectCount: Int,
        unattemptedCount: Int,
        durationSeconds: Int,
        totalTimeSpentSeconds: Int,
        subjectScores: Map<String, Int>,
        weakChapters: List<String>,
        wrongQuestionIds: List<String>,
    ): Result<Unit> {
        var path = "mockAttempts"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("mockAttempts").document()
            path = ref.path
            val safeType = if (testType in listOf("full", "subject", "chapter", "custom")) testType else "custom"
            ref.set(
                mapOf(
                    "userId" to uid,
                    "testTitle" to testTitle.trim().ifBlank { "NEET Mock Test" }.take(120),
                    "testType" to safeType,
                    "markCorrect" to markCorrect.coerceIn(1, 10),
                    "markWrong" to markWrong.coerceIn(-5, 0),
                    "totalScore" to totalScore.coerceIn(-1000, 2000),
                    "maxScore" to maxScore.coerceIn(1, 2000),
                    "correctCount" to correctCount.coerceIn(0, 300),
                    "incorrectCount" to incorrectCount.coerceIn(0, 300),
                    "unattemptedCount" to unattemptedCount.coerceIn(0, 300),
                    "durationSeconds" to durationSeconds.coerceIn(60, 18000),
                    "totalTimeSpentSeconds" to totalTimeSpentSeconds.coerceIn(0, 18000),
                    "subjectScores" to subjectScores.mapValues { it.value.toLong() },
                    "weakChapters" to weakChapters.distinct().take(40),
                    "wrongQuestionIds" to wrongQuestionIds.distinct().take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertQuestionState(
        questionId: String,
        subject: String,
        chapterId: String,
        bookmarked: Boolean? = null,
        inMistakeNotebook: Boolean? = null,
        lastAttemptCorrect: Boolean? = null,
        incrementAttempt: Boolean = false,
    ): Result<Unit> {
        var path = "questionStates/$questionId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("questionStates").document(questionId)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val curBookmarked = snap.getBoolean("bookmarked") ?: false
                val curMistake = snap.getBoolean("inMistakeNotebook") ?: false
                val curAttempts = (snap.get("attemptCount") as? Number)?.toInt() ?: 0
                val updates = mutableMapOf<String, Any?>(
                    "bookmarked" to (bookmarked ?: curBookmarked),
                    "inMistakeNotebook" to (inMistakeNotebook ?: curMistake),
                    "attemptCount" to if (incrementAttempt) (curAttempts + 1).coerceAtMost(1000) else curAttempts,
                    "lastAttemptCorrect" to (lastAttemptCorrect ?: snap.getBoolean("lastAttemptCorrect")),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "questionId" to questionId.take(80),
                    "subject" to subject,
                    "chapterId" to chapterId.take(80),
                    "bookmarked" to (bookmarked ?: false),
                    "inMistakeNotebook" to (inMistakeNotebook ?: false),
                    "lastAttemptCorrect" to lastAttemptCorrect,
                    "attemptCount" to if (incrementAttempt) 1 else 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addFlashcard(
        front: String,
        back: String,
        subject: String,
        chapterId: String? = null,
    ): Result<Unit> {
        var path = "flashcards"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("flashcards").document()
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "front" to front.trim().take(500),
                "back" to back.trim().take(1500),
                "subject" to subject,
                "chapterId" to chapterId?.takeIf { it.isNotBlank() }?.take(80),
                "easeFactor" to 2.5,
                "intervalDays" to 0,
                "reps" to 0,
                "nextReviewEpochMs" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewFlashcard(
        cardId: String,
        easeFactor: Double,
        intervalDays: Int,
        reps: Int,
        nextReviewEpochMs: Long,
    ): Result<Unit> {
        var path = "flashcards/$cardId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("flashcards").document(cardId)
            path = ref.path
            ref.update(
                mapOf(
                    "easeFactor" to easeFactor.coerceIn(1.3, 4.0),
                    "intervalDays" to intervalDays.coerceIn(0, 3650),
                    "reps" to reps.coerceIn(0, 1000),
                    "nextReviewEpochMs" to nextReviewEpochMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFlashcard(cardId: String): Result<Unit> {
        var path = "flashcards/$cardId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("flashcards").document(cardId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addBacklog(
        title: String,
        subject: String,
        itemType: String,
        priority: String,
        targetDateKey: String,
    ): Result<Unit> {
        var path = "backlogs"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("backlogs").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(160),
                    "subject" to subject,
                    "itemType" to if (itemType in listOf("lecture", "chapter", "assignment")) itemType else "lecture",
                    "priority" to if (priority in listOf("high", "medium", "low")) priority else "medium",
                    "targetDateKey" to targetDateKey.take(20),
                    "done" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBacklog(backlogId: String, done: Boolean? = null, targetDateKey: String? = null): Result<Unit> {
        var path = "backlogs/$backlogId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("backlogs").document(backlogId)
            path = ref.path
            val updates = mutableMapOf<String, Any?>(
                "done" to done,
                "targetDateKey" to targetDateKey?.take(20),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBacklog(backlogId: String): Result<Unit> {
        var path = "backlogs/$backlogId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("backlogs").document(backlogId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addPlannerTask(
        title: String,
        category: String,
        subject: String?,
        startTimeLabel: String,
        durationMinutes: Int,
        dateKey: String,
    ): Result<Unit> {
        var path = "plannerTasks"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("plannerTasks").document()
            path = ref.path
            val allowedCats = listOf("school", "coaching", "self_study", "homework", "revision", "mock", "break", "sleep")
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to title.trim().take(160),
                "category" to if (category in allowedCats) category else "self_study",
                "subject" to subject?.takeIf { it.isNotBlank() }?.take(40),
                "startTimeLabel" to startTimeLabel.trim().ifBlank { "06:00 PM" }.take(20),
                "durationMinutes" to durationMinutes.coerceIn(5, 720),
                "dateKey" to dateKey.take(20),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePlannerTask(
        taskId: String,
        status: String? = null,
        dateKey: String? = null,
        startTimeLabel: String? = null,
    ): Result<Unit> {
        var path = "plannerTasks/$taskId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("plannerTasks").document(taskId)
            path = ref.path
            val updates = mutableMapOf<String, Any?>(
                "status" to status?.takeIf { it in listOf("pending", "done", "missed") },
                "dateKey" to dateKey?.take(20),
                "startTimeLabel" to startTimeLabel?.take(20),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlannerTask(taskId: String): Result<Unit> {
        var path = "plannerTasks/$taskId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("plannerTasks").document(taskId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveNcertDoc(
        docId: String? = null,
        classLevel: String,
        subject: String,
        title: String,
        localUri: String? = null,
        personalNotes: String = "",
        highlights: String = "",
        bookmarked: Boolean = false,
    ): Result<Unit> {
        var path = "ncertDocs"
        return try {
            val uid = requireUserId()
            val ref = if (docId.isNullOrBlank()) {
                userDoc(uid).collection("ncertDocs").document()
            } else {
                userDoc(uid).collection("ncertDocs").document(docId)
            }
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "classLevel" to if (classLevel == "12") "12" else "11",
                    "subject" to subject,
                    "title" to title.trim().take(160),
                    "localUri" to localUri?.takeIf { it.isNotBlank() }?.take(1000),
                    "personalNotes" to personalNotes.take(10000),
                    "highlights" to highlights.take(4000),
                    "bookmarked" to bookmarked,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "classLevel" to if (classLevel == "12") "12" else "11",
                    "subject" to subject,
                    "title" to title.trim().take(160),
                    "localUri" to localUri?.takeIf { it.isNotBlank() }?.take(1000),
                    "personalNotes" to personalNotes.take(10000),
                    "highlights" to highlights.take(4000),
                    "bookmarked" to bookmarked,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNcertDoc(docId: String): Result<Unit> {
        var path = "ncertDocs/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("ncertDocs").document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAiMessage(
        role: String,
        mode: String,
        language: String,
        text: String,
        hasImage: Boolean,
    ): Result<Unit> {
        var path = "aiMessages"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("aiMessages").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "role" to if (role == "model") "model" else "user",
                    "mode" to mode.take(60),
                    "language" to language.take(20),
                    "text" to text.trim().ifBlank { "(empty)" }.take(20000),
                    "hasImage" to hasImage,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAiHistory(uid: String, messageIds: List<String>): Result<Unit> {
        var path = "users/$uid/aiMessages"
        return try {
            val activeUid = requireUserId()
            val batch = db.batch()
            messageIds.take(400).forEach { id ->
                batch.delete(userDoc(activeUid).collection("aiMessages").document(id))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
