package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class MembershipTier(val wireValue: String, val displayName: String, val shortLabel: String, val rank: Int) {
    FREE("free", "Free", "Free", 0),
    PLUS("plus", "NEETVERSE Plus", "Plus", 1),
    PRO("pro", "NEETVERSE Pro", "Pro", 2);

    companion object {
        fun fromWire(raw: String): MembershipTier = when (raw.lowercase()) {
            "plus" -> PLUS
            "pro", "premium" -> PRO
            else -> FREE
        }
    }
}

enum class BillingCycle(val wireValue: String, val label: String) {
    MONTHLY("monthly", "Monthly"),
    YEARLY("yearly", "Yearly");

    companion object {
        fun fromWire(raw: String): BillingCycle =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: MONTHLY
    }
}

data class SubscriptionPlan(
    val tier: MembershipTier,
    val tagline: String,
    val monthlyPriceInr: Int,
    val yearlyPriceInr: Int,
    val highlights: List<String>,
    val badge: String? = null,
) {
    fun priceFor(cycle: BillingCycle): Int = when (cycle) {
        BillingCycle.MONTHLY -> monthlyPriceInr
        BillingCycle.YEARLY -> yearlyPriceInr
    }
}

data class FeatureComparisonRow(
    val feature: String,
    val freeValue: String,
    val plusValue: String,
    val proValue: String,
)

/**
 * Server-verified subscription record read from `/users/{uid}/subscriptions/current`.
 * Client rules strictly deny create/update/delete so entitlements can never be forged.
 */
@Keep
@IgnoreExtraProperties
data class UserSubscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tier: String = "free",
    val billingCycle: String = "monthly",
    val status: String = "active", // active | expired | canceled | pending_verification | failed
    val verifiedPayment: Boolean = false,
    val paymentProvider: String = "",
    val paymentRefId: String = "",
    val startedAtEpochMs: Long = 0L,
    val expiresAtEpochMs: Long = 0L,
    val autoRenew: Boolean = false,
    val updatedAt: Timestamp? = null,
)

/**
 * Server-verified payment transaction history read from `/users/{uid}/paymentHistory/{txId}`.
 * Strictly read-only from Android client.
 */
@Keep
@IgnoreExtraProperties
data class PaymentHistoryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planTier: String = "free",
    val billingCycle: String = "monthly",
    val amountInr: Int = 0,
    val status: String = "pending", // verified | successful | failed | refunded | pending
    val paymentProvider: String = "razorpay",
    val paymentRefId: String = "",
    val createdAt: Timestamp? = null,
)

/**
 * Single source of truth for entitlement gating & expiry checks.
 * Any missing, unverified, failed, canceled, or expired record safely resolves to MembershipTier.FREE.
 */
data class SubscriptionEntitlements(
    val effectiveTier: MembershipTier = MembershipTier.FREE,
    val billingCycle: BillingCycle = BillingCycle.MONTHLY,
    val verifiedActive: Boolean = false,
    val expired: Boolean = false,
    val pendingVerification: Boolean = false,
    val failed: Boolean = false,
    val expiresAtEpochMs: Long = 0L,
    val daysRemaining: Int = 0,
    val autoRenew: Boolean = false,
    val paymentProvider: String = "",
    val paymentRefId: String = "",
) {
    val canAccessCorePrep: Boolean get() = true
    val canAccessUnlimitedAiTutor: Boolean get() = effectiveTier.rank >= MembershipTier.PLUS.rank
    val canExportPdfReports: Boolean get() = effectiveTier.rank >= MembershipTier.PLUS.rank
    val canAccessProDeepExamAnalytics: Boolean get() = effectiveTier.rank >= MembershipTier.PRO.rank
    val canAccessProCustomAiMcqPacks: Boolean get() = effectiveTier.rank >= MembershipTier.PRO.rank

    companion object {
        fun fromSubscription(sub: UserSubscription?, nowMs: Long = System.currentTimeMillis()): SubscriptionEntitlements {
            if (sub == null) {
                return SubscriptionEntitlements(effectiveTier = MembershipTier.FREE)
            }
            val parsedTier = MembershipTier.fromWire(sub.tier)
            val parsedCycle = BillingCycle.fromWire(sub.billingCycle)
            val isExpired = parsedTier != MembershipTier.FREE && sub.expiresAtEpochMs > 0L && sub.expiresAtEpochMs <= nowMs
            val isPending = sub.status.equals("pending_verification", ignoreCase = true) ||
                sub.status.equals("pending", ignoreCase = true)
            val isFailed = sub.status.equals("failed", ignoreCase = true)
            val isVerifiedActive = parsedTier != MembershipTier.FREE &&
                sub.verifiedPayment &&
                sub.status.equals("active", ignoreCase = true) &&
                !isExpired

            val remainingMs = (sub.expiresAtEpochMs - nowMs).coerceAtLeast(0L)
            val daysLeft = if (sub.expiresAtEpochMs > 0L && !isExpired) {
                ((remainingMs + 86_399_999L) / 86_400_000L).toInt()
            } else {
                0
            }

            return SubscriptionEntitlements(
                effectiveTier = if (isVerifiedActive) parsedTier else MembershipTier.FREE,
                billingCycle = parsedCycle,
                verifiedActive = isVerifiedActive,
                expired = isExpired,
                pendingVerification = isPending,
                failed = isFailed,
                expiresAtEpochMs = sub.expiresAtEpochMs,
                daysRemaining = daysLeft,
                autoRenew = sub.autoRenew,
                paymentProvider = sub.paymentProvider,
                paymentRefId = sub.paymentRefId,
            )
        }
    }
}

object SubscriptionCatalog {
    val plans: List<SubscriptionPlan> = listOf(
        SubscriptionPlan(
            tier = MembershipTier.FREE,
            tagline = "Essential NEET UG preparation — free forever",
            monthlyPriceInr = 0,
            yearlyPriceInr = 0,
            highlights = listOf(
                "Complete Class 11 & 12 Physics, Chemistry, Botany & Zoology syllabus",
                "Chapter tracker, notes, formulas & NCERT checklists",
                "Question Bank with verified NEET PYQs (2022–2024)",
                "Instant checking, negative marking (+4/−1), bookmarks & mistakes",
                "Core Mock Tests, Study Timer, Planner, Backlog & Flashcards",
                "Standard AI Tutor doubts (Hinglish & English)",
            ),
        ),
        SubscriptionPlan(
            tier = MembershipTier.PLUS,
            tagline = "Built for serious daily revision & deeper accuracy",
            monthlyPriceInr = 49,
            yearlyPriceInr = 470, // ~20% savings vs ₹588
            badge = "Most Popular",
            highlights = listOf(
                "Everything in Free included",
                "Higher daily AI Tutor Hinglish & English doubt allowance",
                "AI-powered Mistake Analysis & 7-day study recovery plan",
                "Unlimited custom flashcard decks & spaced-repetition sets",
                "Downloadable / shareable performance report exports",
                "Subject-wise weakness trend breakdown",
            ),
        ),
        SubscriptionPlan(
            tier = MembershipTier.PRO,
            tagline = "Complete rank-booster toolkit with AI depth",
            monthlyPriceInr = 99,
            yearlyPriceInr = 950, // ~20% savings vs ₹1,188
            badge = "Best Value",
            highlights = listOf(
                "Everything in NEETVERSE Plus included",
                "Priority multimodal camera/image doubt solving",
                "AI-Generated custom NEET-level Hard MCQ packs",
                "Pro deep exam analytics & time-per-question diagnostics",
                "Smart auto-distributed backlog scheduler",
                "Early access to newly verified PYQ drops",
            ),
        ),
    )

    val comparisonRows: List<FeatureComparisonRow> = listOf(
        FeatureComparisonRow("Class 11 & 12 Syllabus Tracker", "Included", "Included", "Included"),
        FeatureComparisonRow("Question Bank & Verified PYQs", "Included", "Included", "Included"),
        FeatureComparisonRow("Bookmarks & Mistake Notebook", "Included", "Included", "Included"),
        FeatureComparisonRow("Mock Tests (180m, +4/−1)", "Included", "Included", "Included"),
        FeatureComparisonRow("Study Timer, Planner & Backlog", "Included", "Included", "Included"),
        FeatureComparisonRow("Revision Flashcards (SM-2)", "Starter + Custom", "Unlimited Decks", "Unlimited Decks"),
        FeatureComparisonRow("AI Tutor (Hinglish / English)", "Standard", "Expanded", "Priority + Image"),
        FeatureComparisonRow("AI Mistake & 7-Day Plan", "Basic", "Full", "Full"),
        FeatureComparisonRow("AI Hard MCQ Packs", "Locked", "Locked", "Included"),
        FeatureComparisonRow("Deep Time-Per-Q Analytics", "Standard", "Plus Reports", "Pro Diagnostics"),
    )
}
