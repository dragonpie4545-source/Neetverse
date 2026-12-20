package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AppFeedback
import com.example.data.model.BookAnnotation
import com.example.data.model.BookLibraryItem
import com.example.data.model.SupportFaq
import com.example.data.model.SupportTicket
import com.example.data.model.SupportTicketMessage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Reuses the existing named NEETVERSE Firestore database (`R.string.firestore_database_id`)
 * for Smart Book Pass library/annotations and Support Hub tickets/feedback/FAQs.
 */
class BookPassAndSupportRepository(context: Context) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    )
    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> safeFlow(uid: String, path: String, inner: Flow<T>): Flow<T> =
        inner.catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            if (auth.currentUser?.uid == uid) {
                handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
            }
            throw (fsErr ?: error)
        }

    // ==================== SMART BOOK PASS ====================
    fun observeBooks(uid: String): Flow<List<BookLibraryItem>> = flow {
        val ref = userDoc(uid).collection("bookLibrary")
            .orderBy("lastOpenedEpochMs", Query.Direction.DESCENDING)
            .limit(100)
        emitAll(
            safeFlow(uid, "users/$uid/bookLibrary", ref.snapshots().map { snap ->
                snap.toObjects(BookLibraryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            })
        )
    }

    fun observeAnnotations(uid: String): Flow<List<BookAnnotation>> = flow {
        val ref = userDoc(uid).collection("bookAnnotations")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(300)
        emitAll(
            safeFlow(uid, "users/$uid/bookAnnotations", ref.snapshots().map { snap ->
                snap.toObjects(BookAnnotation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            })
        )
    }

    suspend fun addBook(
        title: String,
        description: String,
        subject: String,
        subCategory: String,
        classLevel: String,
        localUri: String,
        totalPages: Int,
        accessTier: String = "free",
    ): Result<String> = runCatching {
        val uid = requireUid()
        val ref = userDoc(uid).collection("bookLibrary").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Untitled Study PDF" }.take(160),
                "description" to description.trim().take(1000),
                "subject" to subject,
                "subCategory" to subCategory.take(60),
                "classLevel" to if (classLevel in listOf("11", "12")) classLevel else "11",
                "localUri" to localUri.take(1200),
                "totalPages" to totalPages.coerceIn(0, 5000),
                "lastPage" to 0,
                "favorite" to false,
                "readingSeconds" to 0,
                "lastOpenedEpochMs" to System.currentTimeMillis(),
                "accessTier" to accessTier,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        ref.id
    }

    suspend fun updateBookProgress(
        bookId: String,
        lastPage: Int,
        totalPages: Int,
        addSeconds: Int = 0,
        currentReadingSeconds: Int = 0,
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val ref = userDoc(uid).collection("bookLibrary").document(bookId)
        val safePages = totalPages.coerceIn(0, 5000)
        val updates = mutableMapOf<String, Any>(
            "lastPage" to lastPage.coerceIn(0, safePages.coerceAtLeast(0)),
            "totalPages" to safePages,
            "lastOpenedEpochMs" to System.currentTimeMillis(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (addSeconds > 0) {
            updates["readingSeconds"] = (currentReadingSeconds + addSeconds).coerceIn(0, 10_000_000)
        }
        ref.update(updates).await()
    }

    suspend fun toggleBookFavorite(bookId: String, current: Boolean): Result<Unit> = runCatching {
        val uid = requireUid()
        userDoc(uid).collection("bookLibrary").document(bookId)
            .update(
                mapOf(
                    "favorite" to !current,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
    }

    suspend fun relinkBookUri(bookId: String, localUri: String, totalPages: Int): Result<Unit> = runCatching {
        val uid = requireUid()
        userDoc(uid).collection("bookLibrary").document(bookId)
            .update(
                mapOf(
                    "localUri" to localUri.take(1200),
                    "totalPages" to totalPages.coerceIn(0, 5000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
    }

    suspend fun deleteBook(bookId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        userDoc(uid).collection("bookLibrary").document(bookId).delete().await()
    }

    suspend fun saveAnnotation(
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
    ): Result<String> = runCatching {
        val uid = requireUid()
        val col = userDoc(uid).collection("bookAnnotations")
        val ref = if (!existingDocId.isNullOrBlank()) col.document(existingDocId) else col.document()
        if (!existingDocId.isNullOrBlank()) {
            ref.update(
                mapOf(
                    "subject" to subject,
                    "chapterTitle" to chapterTitle.take(120),
                    "pageNumber" to pageNumber.coerceIn(0, 5000),
                    "kind" to kind,
                    "colorName" to colorName,
                    "excerpt" to excerpt.take(4000),
                    "noteText" to noteText.take(8000),
                    "strokeDataJson" to strokeDataJson.take(59_000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "bookId" to bookId,
                    "subject" to subject,
                    "chapterTitle" to chapterTitle.take(120),
                    "pageNumber" to pageNumber.coerceIn(0, 5000),
                    "kind" to kind,
                    "colorName" to colorName,
                    "excerpt" to excerpt.take(4000),
                    "noteText" to noteText.take(8000),
                    "strokeDataJson" to strokeDataJson.take(59_000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        ref.id
    }

    suspend fun deleteAnnotation(annotationId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        userDoc(uid).collection("bookAnnotations").document(annotationId).delete().await()
    }

    // ==================== SUPPORT HUB ====================
    fun observeMyTickets(uid: String): Flow<List<SupportTicket>> = flow {
        val ref = db.collection("supportTickets")
            .whereEqualTo("userId", uid)
            .limit(80)
        emitAll(
            safeFlow(uid, "supportTickets", ref.snapshots().map { snap ->
                snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            })
        )
    }

    fun observeAllTicketsAdmin(uid: String): Flow<List<SupportTicket>> = flow {
        val ref = db.collection("supportTickets")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(150)
        emitAll(
            safeFlow(uid, "supportTickets", ref.snapshots().map { snap ->
                snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            })
        )
    }

    fun observeTicketMessages(uid: String, ticketId: String): Flow<List<SupportTicketMessage>> = flow {
        val ref = db.collection("supportTickets").document(ticketId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(150)
        emitAll(
            safeFlow(uid, "supportTickets/$ticketId/messages", ref.snapshots().map { snap ->
                snap.toObjects(SupportTicketMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            })
        )
    }

    fun observeFaqs(uid: String): Flow<List<SupportFaq>> = flow {
        val ref = db.collection("supportFaqs").limit(100)
        emitAll(
            safeFlow(uid, "supportFaqs", ref.snapshots().map { snap ->
                snap.toObjects(SupportFaq::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            })
        )
    }

    fun observeAllFeedbackAdmin(uid: String): Flow<List<AppFeedback>> = flow {
        val ref = db.collection("appFeedback")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
        emitAll(
            safeFlow(uid, "appFeedback", ref.snapshots().map { snap ->
                snap.toObjects(AppFeedback::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            })
        )
    }

    suspend fun createSupportTicket(
        userName: String,
        userEmail: String,
        category: String,
        subject: String,
        description: String,
        screenshotUri: String = "",
    ): Result<String> = runCatching {
        val uid = requireUid()
        val ref = db.collection("supportTickets").document()
        val payload = mutableMapOf<String, Any>(
            "userId" to uid,
            "userName" to userName.trim().ifBlank { "NEET Aspirant" }.take(80),
            "userEmail" to userEmail.trim().take(160),
            "category" to category,
            "subject" to subject.trim().take(140),
            "description" to description.trim().take(4000),
            "status" to "open",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (screenshotUri.isNotBlank()) payload["screenshotUri"] = screenshotUri.take(1200)
        ref.set(payload).await()
        ref.id
    }

    suspend fun addTicketMessage(
        ticketId: String,
        senderName: String,
        senderRole: String,
        text: String,
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("supportTickets").document(ticketId)
            .collection("messages").document()
            .set(
                mapOf(
                    "senderId" to uid,
                    "senderName" to senderName.trim().ifBlank { if (senderRole == "support") "Support" else "Student" }.take(80),
                    "senderRole" to senderRole,
                    "text" to text.trim().take(4000),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
    }

    suspend fun updateTicketStatusAdmin(ticketId: String, newStatus: String): Result<Unit> = runCatching {
        requireUid()
        db.collection("supportTickets").document(ticketId)
            .update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
    }

    suspend fun submitFeedback(
        userName: String,
        rating: Int,
        category: String,
        message: String,
    ): Result<String> = runCatching {
        val uid = requireUid()
        val ref = db.collection("appFeedback").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "userName" to userName.trim().ifBlank { "NEET Aspirant" }.take(80),
                "rating" to rating.coerceIn(1, 5),
                "category" to category,
                "message" to message.trim().take(3000),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        ref.id
    }

    suspend fun saveFaqAdmin(category: String, question: String, answer: String, existingId: String? = null): Result<Unit> = runCatching {
        requireUid()
        val col = db.collection("supportFaqs")
        val ref = if (!existingId.isNullOrBlank()) col.document(existingId) else col.document()
        ref.set(
            mapOf(
                "category" to category.trim().take(60),
                "question" to question.trim().take(300),
                "answer" to answer.trim().take(3000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun deleteFaqAdmin(faqId: String): Result<Unit> = runCatching {
        requireUid()
        db.collection("supportFaqs").document(faqId).delete().await()
    }
}
