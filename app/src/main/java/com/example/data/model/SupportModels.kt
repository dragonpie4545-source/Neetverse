package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val category: String = "General",
    val subject: String = "",
    val description: String = "",
    val screenshotUri: String = "",
    val status: String = "open", // open | in_progress | resolved
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SupportTicketMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "user", // user | support
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppFeedback(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val rating: Int = 5,
    val category: String = "General Feedback",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SupportFaq(
    @DocumentId val id: String = "",
    val category: String = "General",
    val question: String = "",
    val answer: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

object SupportCatalog {
    const val ADMIN_EMAIL: String = "dragonpie4545@gmail.com"

    val ticketCategories = listOf(
        "Account & Login",
        "Subscription & Payment",
        "Smart Book Pass",
        "Bug Report",
        "Incorrect Content",
        "Technical Problem",
        "General",
    )

    val problemCategories = listOf(
        "Bug Report",
        "Subscription & Payment",
        "Incorrect Content",
        "Technical Problem",
    )

    val feedbackCategories = listOf(
        "General Feedback",
        "Feature Suggestion",
        "Bug Report",
        "Content Quality",
    )

    // Helpful built-in reference guides (combined with admin-managed Firestore FAQs)
    val builtInGuides: List<SupportFaq> = listOf(
        SupportFaq(
            id = "guide_login",
            category = "Account & Login",
            question = "How do I sign in and keep my study data synced?",
            answer = "NEETVERSE uses Google Sign-In via Android Credential Manager. All syllabus progress, mock tests, bookmarks, flashcards, and Book Pass annotations sync securely to your private cloud account and remain cached offline.",
        ),
        SupportFaq(
            id = "guide_usage",
            category = "App Usage Guides",
            question = "How do Mock Tests and negative marking work?",
            answer = "Open Practice → Mocks to launch a full 180-minute or custom drill. You can jump via the question palette, mark questions for review, and configure +4 / −1 scoring. Every attempt generates full subject accuracy and weak-chapter analysis.",
        ),
        SupportFaq(
            id = "guide_sub",
            category = "Subscription & Payment",
            question = "Why is payment checkout currently disabled?",
            answer = "NEETVERSE never simulates fake payments or unlocks paid tiers without server verification. Once a merchant UPI/gateway provider and verification webhook are configured, checkout activates automatically. Essential NEET preparation remains free.",
        ),
        SupportFaq(
            id = "guide_bookpass",
            category = "Smart Book Pass",
            question = "How do I open my PDFs and save highlights?",
            answer = "Go to Smart Book Pass → Library → Add PDF and choose any legitimate PDF on your device. Read in Dark, Light, or Sepia mode, draw ink annotations with Undo/Redo/Eraser, bookmark pages, add notes, and tap 'Ask AI' with page context.",
        ),
    )
}
