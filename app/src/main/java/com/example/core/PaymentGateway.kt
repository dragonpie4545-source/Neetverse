package com.example.core

import com.example.BuildConfig
import com.example.data.model.BillingCycle
import com.example.data.model.MembershipTier
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Dynamic Scan & Pay UPI QR payment configuration for NEETVERSE.
 *
 * SECURITY BOUNDARY:
 * - Zero hardcoded merchant UPI IDs, API keys, secrets, or personal QR images.
 * - Reads only public BuildConfig values populated from AI Studio Secrets / `.env`.
 * - Razorpay Key Secret MUST stay strictly on the trusted HTTPS backend server.
 * - Entitlements unlock ONLY after the backend verifies the payment directly with
 *   the payment provider (HMAC-SHA256 webhook / server API) and writes to Firestore.
 */
object PaymentGatewayConfig {
    const val MERCHANT_NAME: String = "NEETVERSE"
    const val CREATE_QR_PATH: String = "/payments/create-upi-qr"
    const val CHECK_STATUS_PATH: String = "/payments/status"

    private val UPI_VPA_REGEX = Regex("^[a-zA-Z0-9.\\-_]{2,64}@[a-zA-Z0-9]{2,32}$")

    val backendBaseUrl: String
        get() = BuildConfig.PAYMENT_API_BASE_URL.trim().trimEnd('/')

    val merchantUpiVpa: String
        get() = BuildConfig.UPI_MERCHANT_VPA.trim()

    val razorpayKeyId: String
        get() = BuildConfig.RAZORPAY_KEY_ID.trim()

    val isBackendConfigured: Boolean
        get() = backendBaseUrl.startsWith("https://", ignoreCase = true)

    val isValidMerchantUpiConfigured: Boolean
        get() = isBackendConfigured && UPI_VPA_REGEX.matches(merchantUpiVpa)

    val providerLabel: String
        get() = if (isBackendConfigured) "Razorpay Dynamic UPI QR (Connected)" else "Razorpay Dynamic UPI QR (Setup Required)"

    fun buildStandardUpiUri(
        tier: MembershipTier,
        cycle: BillingCycle,
        amountInr: Int,
        transactionRef: String,
    ): String? {
        if (!isValidMerchantUpiConfigured || amountInr <= 0 || transactionRef.isBlank()) return null
        val pa = URLEncoder.encode(merchantUpiVpa, "UTF-8")
        val pn = URLEncoder.encode(MERCHANT_NAME, "UTF-8")
        val tr = URLEncoder.encode(transactionRef.take(35), "UTF-8")
        val tn = URLEncoder.encode("${tier.displayName} (${cycle.label})", "UTF-8")
        return "upi://pay?pa=$pa&pn=$pn&am=$amountInr.00&cu=INR&tr=$tr&tn=$tn"
    }
}

enum class ScanPayStatus(val displayLabel: String) {
    SETUP_REQUIRED("Setup Required"),
    PENDING("Pending"),
    SUCCESSFUL("Successful"),
    FAILED("Failed"),
    EXPIRED("Expired");

    companion object {
        fun fromWire(raw: String): ScanPayStatus = when (raw.lowercase()) {
            "successful", "success", "paid", "captured", "active", "verified" -> SUCCESSFUL
            "failed", "failure", "declined", "cancelled", "canceled" -> FAILED
            "expired", "timed_out" -> EXPIRED
            "pending", "created", "processing", "pending_verification" -> PENDING
            else -> PENDING
        }
    }
}

data class DynamicQrSession(
    val merchantName: String = PaymentGatewayConfig.MERCHANT_NAME,
    val tier: MembershipTier,
    val cycle: BillingCycle,
    val amountInr: Int,
    val upiVpa: String = "",
    val qrPayloadUri: String? = null,
    val orderRefId: String = "",
    val paymentDateEpochMs: Long = 0L,
    val expiresAtEpochMs: Long = 0L,
    val status: ScanPayStatus = ScanPayStatus.SETUP_REQUIRED,
    val statusMessage: String = "",
)

interface ScanPayGatewayClient {
    val isConfigured: Boolean

    suspend fun createDynamicQr(
        tier: MembershipTier,
        cycle: BillingCycle,
        amountInr: Int,
    ): DynamicQrSession

    suspend fun refreshPaymentStatus(
        orderRefId: String,
        tier: MembershipTier,
        cycle: BillingCycle,
        amountInr: Int,
    ): DynamicQrSession
}

/**
 * Production-ready HTTPS gateway client backed by Razorpay (or any compliant UPI QR backend).
 * Automatically authenticates every request with the user's Firebase ID token.
 * When `PAYMENT_API_BASE_URL` is empty, it honestly returns `SETUP_REQUIRED` with no fake QR.
 */
class RazorpayQrGatewayClient : ScanPayGatewayClient {
    override val isConfigured: Boolean
        get() = PaymentGatewayConfig.isBackendConfigured

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private suspend fun fetchFirebaseIdToken(): String {
        val user = Firebase.auth.currentUser
            ?: throw IllegalStateException("Please sign in with Google before starting payment.")
        return user.getIdToken(false).await().token
            ?: throw IllegalStateException("Could not obtain verification token.")
    }

    override suspend fun createDynamicQr(
        tier: MembershipTier,
        cycle: BillingCycle,
        amountInr: Int,
    ): DynamicQrSession = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext DynamicQrSession(
                tier = tier,
                cycle = cycle,
                amountInr = amountInr,
                status = ScanPayStatus.SETUP_REQUIRED,
                statusMessage = "Dynamic UPI QR backend is not configured yet. Connect PAYMENT_API_BASE_URL (HTTPS Razorpay QR backend) in Secrets to generate live scannable QR codes.",
            )
        }
        try {
            val idToken = fetchFirebaseIdToken()
            val bodyJson = JSONObject()
                .put("planTier", tier.wireValue)
                .put("billingCycle", cycle.wireValue)
                .put("amountInr", amountInr)
                .toString()

            val request = Request.Builder()
                .url("${PaymentGatewayConfig.backendBaseUrl}${PaymentGatewayConfig.CREATE_QR_PATH}")
                .addHeader("Authorization", "Bearer $idToken")
                .addHeader("Accept", "application/json")
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext DynamicQrSession(
                        tier = tier,
                        cycle = cycle,
                        amountInr = amountInr,
                        status = ScanPayStatus.FAILED,
                        statusMessage = "Could not create payment QR (HTTP ${resp.code}). Please retry.",
                    )
                }
                val json = JSONObject(raw)
                val orderRefId = json.optString("orderRefId").ifBlank { json.optString("qrId") }
                val returnedUri = json.optString("qrPayloadUri").ifBlank { json.optString("upiUri") }
                val vpa = json.optString("upiVpa").ifBlank { PaymentGatewayConfig.merchantUpiVpa }
                val finalUri = returnedUri.takeIf { it.startsWith("upi://pay?", ignoreCase = true) }
                    ?: PaymentGatewayConfig.buildStandardUpiUri(tier, cycle, amountInr, orderRefId)
                val status = ScanPayStatus.fromWire(json.optString("status", "pending"))

                if (finalUri == null) {
                    return@withContext DynamicQrSession(
                        tier = tier,
                        cycle = cycle,
                        amountInr = amountInr,
                        status = ScanPayStatus.FAILED,
                        statusMessage = "Payment backend did not return a valid UPI QR payload. Please retry.",
                    )
                }

                DynamicQrSession(
                    merchantName = json.optString("merchantName", PaymentGatewayConfig.MERCHANT_NAME),
                    tier = tier,
                    cycle = cycle,
                    amountInr = json.optInt("amountInr", amountInr),
                    upiVpa = vpa,
                    qrPayloadUri = finalUri,
                    orderRefId = orderRefId,
                    expiresAtEpochMs = json.optLong("expiresAtEpochMs", System.currentTimeMillis() + 15 * 60_000L),
                    status = status,
                    statusMessage = json.optString(
                        "message",
                        "Scan with any UPI app and tap Refresh Payment Status after completing payment.",
                    ),
                )
            }
        } catch (e: Exception) {
            DynamicQrSession(
                tier = tier,
                cycle = cycle,
                amountInr = amountInr,
                status = ScanPayStatus.FAILED,
                statusMessage = e.message ?: "Unable to connect to payment server. Tap Retry.",
            )
        }
    }

    override suspend fun refreshPaymentStatus(
        orderRefId: String,
        tier: MembershipTier,
        cycle: BillingCycle,
        amountInr: Int,
    ): DynamicQrSession = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext DynamicQrSession(
                tier = tier,
                cycle = cycle,
                amountInr = amountInr,
                status = ScanPayStatus.SETUP_REQUIRED,
                statusMessage = "Payment verification backend is not configured yet. Subscriptions unlock only after server-verified payment confirmation.",
            )
        }
        if (orderRefId.isBlank()) {
            return@withContext DynamicQrSession(
                tier = tier,
                cycle = cycle,
                amountInr = amountInr,
                status = ScanPayStatus.PENDING,
                statusMessage = "No active QR payment order found. Select a plan to generate a live QR code.",
            )
        }
        try {
            val idToken = fetchFirebaseIdToken()
            val bodyJson = JSONObject().put("orderRefId", orderRefId).toString()
            val request = Request.Builder()
                .url("${PaymentGatewayConfig.backendBaseUrl}${PaymentGatewayConfig.CHECK_STATUS_PATH}")
                .addHeader("Authorization", "Bearer $idToken")
                .addHeader("Accept", "application/json")
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext DynamicQrSession(
                        tier = tier,
                        cycle = cycle,
                        amountInr = amountInr,
                        orderRefId = orderRefId,
                        status = ScanPayStatus.FAILED,
                        statusMessage = "Status check failed (HTTP ${resp.code}). Please try again.",
                    )
                }
                val json = JSONObject(raw)
                val status = ScanPayStatus.fromWire(json.optString("status", "pending"))
                DynamicQrSession(
                    merchantName = json.optString("merchantName", PaymentGatewayConfig.MERCHANT_NAME),
                    tier = tier,
                    cycle = cycle,
                    amountInr = json.optInt("amountInr", amountInr),
                    upiVpa = json.optString("upiVpa").ifBlank { PaymentGatewayConfig.merchantUpiVpa },
                    orderRefId = json.optString("transactionId").ifBlank { orderRefId },
                    paymentDateEpochMs = json.optLong("paidAtEpochMs", 0L),
                    status = status,
                    statusMessage = json.optString(
                        "message",
                        when (status) {
                            ScanPayStatus.SUCCESSFUL -> "Payment verified by backend! Your subscription is now active."
                            ScanPayStatus.FAILED -> "Payment failed. Tap Retry Payment to generate a fresh QR."
                            ScanPayStatus.EXPIRED -> "QR code expired. Tap Retry Payment to generate a fresh QR."
                            else -> "Payment still pending confirmation from the payment provider."
                        },
                    ),
                )
            }
        } catch (e: Exception) {
            DynamicQrSession(
                tier = tier,
                cycle = cycle,
                amountInr = amountInr,
                orderRefId = orderRefId,
                status = ScanPayStatus.FAILED,
                statusMessage = e.message ?: "Could not verify payment status. Tap Retry.",
            )
        }
    }
}
