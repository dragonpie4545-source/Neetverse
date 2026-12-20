package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DynamicQrSession
import com.example.core.PaymentGatewayConfig
import com.example.core.QrCodeGenerator
import com.example.core.ScanPayStatus
import com.example.data.model.AsyncState
import com.example.data.model.BillingCycle
import com.example.data.model.MembershipTier
import com.example.data.model.PaymentHistoryRecord
import com.example.data.model.SubscriptionCatalog
import com.example.data.model.SubscriptionEntitlements
import com.example.data.model.SubscriptionPlan
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientAccentCard
import com.example.ui.components.PillBadge
import com.example.ui.theme.NeetverseTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SubscriptionScreen(
    entitlements: SubscriptionEntitlements,
    paymentHistoryAsync: AsyncState<List<PaymentHistoryRecord>>,
    qrSession: DynamicQrSession,
    qrLoading: Boolean,
    onBack: () -> Unit,
    onSelectScanPayPlan: (MembershipTier, BillingCycle) -> Unit,
    onRefreshPaymentStatus: () -> Unit,
    onRetryPaymentQr: (MembershipTier, BillingCycle) -> Unit,
    onRequestPlanChange: (MembershipTier, BillingCycle) -> Unit,
    onCancelSubscription: () -> Unit,
    onCopyToast: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    var billingCycle by remember { mutableStateOf(BillingCycle.MONTHLY) }
    var selectedQrTier by remember { mutableStateOf(qrSession.tier.takeIf { it != MembershipTier.FREE } ?: MembershipTier.PLUS) }
    val clipboardManager = LocalClipboardManager.current

    val expiryLabel = remember(entitlements.expiresAtEpochMs, entitlements.expired, entitlements.effectiveTier) {
        when {
            entitlements.expiresAtEpochMs <= 0L -> "No expiry (Free plan)"
            entitlements.expired -> "Expired on ${formatEpochDate(entitlements.expiresAtEpochMs)}"
            else -> "Valid until ${formatEpochDate(entitlements.expiresAtEpochMs)} (${entitlements.daysRemaining}d left)"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("subscription_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("NEETVERSE Membership", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Essential NEET prep stays free forever",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Current Subscription Management Card
        item {
            GradientAccentCard(modifier = Modifier.testTag("subscription_status_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        PillBadge(
                            text = when {
                                entitlements.verifiedActive -> "VERIFIED ACTIVE"
                                entitlements.pendingVerification -> "PAYMENT PENDING"
                                entitlements.failed -> "PAYMENT FAILED"
                                entitlements.expired -> "EXPIRED"
                                else -> "FREE PLAN"
                            },
                            color = when {
                                entitlements.verifiedActive -> NeetverseTheme.colors.success
                                entitlements.pendingVerification -> NeetverseTheme.colors.warning
                                entitlements.failed || entitlements.expired -> MaterialTheme.colorScheme.error
                                else -> NeetverseTheme.colors.cyanGlow
                            },
                            icon = if (entitlements.verifiedActive) Icons.Filled.Verified else Icons.Filled.WorkspacePremium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = entitlements.effectiveTier.displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = expiryLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (entitlements.paymentRefId.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Txn ID: ${entitlements.paymentRefId} • ${if (entitlements.autoRenew) "Auto-renew ON" else "Auto-renew OFF"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        tint = if (entitlements.effectiveTier == MembershipTier.PRO) NeetverseTheme.colors.warning
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onRefreshPaymentStatus,
                        modifier = Modifier.weight(1f).testTag("manage_subscription_refresh_button"),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Refresh", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onCancelSubscription,
                        modifier = Modifier.weight(1f).testTag("cancel_subscription_button"),
                    ) {
                        Text("Cancel Plan", maxLines = 1)
                    }
                }
            }
        }

        // Billing Cycle Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = billingCycle == BillingCycle.MONTHLY,
                    onClick = {
                        billingCycle = BillingCycle.MONTHLY
                        onSelectScanPayPlan(selectedQrTier, BillingCycle.MONTHLY)
                    },
                    label = { Text("Monthly") },
                    modifier = Modifier.testTag("billing_monthly_chip"),
                )
                Spacer(Modifier.width(10.dp))
                FilterChip(
                    selected = billingCycle == BillingCycle.YEARLY,
                    onClick = {
                        billingCycle = BillingCycle.YEARLY
                        onSelectScanPayPlan(selectedQrTier, BillingCycle.YEARLY)
                    },
                    label = { Text("Yearly • Save 20%") },
                    modifier = Modifier.testTag("billing_yearly_chip"),
                )
            }
        }

        // Dedicated Large Scan & Pay Dynamic UPI QR Section
        item {
            ScanAndPayDynamicQrSection(
                selectedTier = selectedQrTier,
                billingCycle = billingCycle,
                qrSession = qrSession,
                qrLoading = qrLoading,
                entitlements = entitlements,
                onSelectTier = { tier ->
                    selectedQrTier = tier
                    onSelectScanPayPlan(tier, billingCycle)
                },
                onCopyUpiId = { vpa ->
                    clipboardManager.setText(AnnotatedString(vpa))
                    onCopyToast("Merchant UPI ID copied.")
                },
                onRefreshStatus = onRefreshPaymentStatus,
                onRetryQr = { onRetryPaymentQr(selectedQrTier, billingCycle) },
            )
        }

        // Three Plan Cards
        SubscriptionCatalog.plans.forEach { plan ->
            item(key = plan.tier.wireValue) {
                SubscriptionPlanCard(
                    plan = plan,
                    billingCycle = billingCycle,
                    currentTier = entitlements.effectiveTier,
                    backendConfigured = PaymentGatewayConfig.isBackendConfigured,
                    onAction = {
                        if (plan.tier != MembershipTier.FREE) {
                            selectedQrTier = plan.tier
                        }
                        onRequestPlanChange(plan.tier, billingCycle)
                    },
                )
            }
        }

        // Feature Comparison Table
        item {
            GlassCard {
                Text("Feature Comparison", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("Feature", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1.7f), fontWeight = FontWeight.Bold)
                    Text("Free", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center, color = NeetverseTheme.colors.cyanGlow, fontWeight = FontWeight.Bold)
                    Text("Plus", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Pro", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center, color = NeetverseTheme.colors.warning, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SubscriptionCatalog.comparisonRows.forEachIndexed { idx, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(row.feature, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.7f))
                        Text(row.freeValue, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(row.plusValue, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary)
                        Text(row.proValue, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center, color = NeetverseTheme.colors.warning)
                    }
                    if (idx < SubscriptionCatalog.comparisonRows.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }

        // Subscription & Payment History (Server-Verified Records Only)
        item {
            val history = (paymentHistoryAsync as? AsyncState.Success)?.data.orEmpty()
            GlassCard(modifier = Modifier.testTag("payment_history_section")) {
                Text("Payment & Subscription History", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                when {
                    paymentHistoryAsync is AsyncState.Loading -> {
                        Text(
                            "Loading payment history...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    paymentHistoryAsync is AsyncState.Error -> {
                        Text(
                            paymentHistoryAsync.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    history.isEmpty() -> {
                        Text(
                            "No verified payments recorded yet. Transaction IDs and payment dates appear here automatically after server verification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    else -> {
                        history.forEachIndexed { idx, rec ->
                            val dateStr = rec.createdAt?.toDate()?.time?.let { formatEpochDate(it) } ?: "Pending"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${MembershipTier.fromWire(rec.planTier).displayName} (${rec.billingCycle.replaceFirstChar { it.uppercase() }})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "$dateStr • ${rec.paymentProvider.uppercase()}${if (rec.paymentRefId.isNotBlank()) " • ${rec.paymentRefId}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("₹${rec.amountInr}", style = MaterialTheme.typography.titleSmall)
                                    PillBadge(
                                        text = rec.status.uppercase(),
                                        color = when (rec.status.lowercase()) {
                                            "verified", "successful" -> NeetverseTheme.colors.success
                                            "failed" -> MaterialTheme.colorScheme.error
                                            else -> NeetverseTheme.colors.warning
                                        },
                                    )
                                }
                            }
                            if (idx < history.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // Verified Payment Security Notice
        item {
            GlassCard(borderColor = NeetverseTheme.colors.success.copy(alpha = 0.25f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = NeetverseTheme.colors.success, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Verified Payment Protection", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "• Dynamic QR codes are generated only by a configured HTTPS payment gateway backend (no fake QR codes or hardcoded UPI IDs).\n" +
                        "• Screenshots and frontend taps never unlock paid plans.\n" +
                        "• Plus/Pro subscriptions unlock automatically only after server-verified confirmation writes to Firestore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Gateway: ${PaymentGatewayConfig.providerLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ScanAndPayDynamicQrSection(
    selectedTier: MembershipTier,
    billingCycle: BillingCycle,
    qrSession: DynamicQrSession,
    qrLoading: Boolean,
    entitlements: SubscriptionEntitlements,
    onSelectTier: (MembershipTier) -> Unit,
    onCopyUpiId: (String) -> Unit,
    onRefreshStatus: () -> Unit,
    onRetryQr: () -> Unit,
) {
    val selectedPlan = SubscriptionCatalog.plans.first { it.tier == selectedTier }
    val amount = selectedPlan.priceFor(billingCycle)
    val effectiveStatus = when {
        entitlements.verifiedActive && entitlements.effectiveTier == selectedTier -> ScanPayStatus.SUCCESSFUL
        entitlements.failed -> ScanPayStatus.FAILED
        qrSession.status == ScanPayStatus.SUCCESSFUL && !entitlements.verifiedActive -> ScanPayStatus.PENDING
        else -> qrSession.status
    }
    val validVpa = qrSession.upiVpa.trim().ifBlank { PaymentGatewayConfig.merchantUpiVpa }
    val canCopyUpi = PaymentGatewayConfig.isBackendConfigured && validVpa.contains("@")
    val qrBitmap = remember(qrSession.qrPayloadUri) {
        qrSession.qrPayloadUri?.let { QrCodeGenerator.generateQrBitmap(it, 640) }
    }
    val statusColor = when (effectiveStatus) {
        ScanPayStatus.SUCCESSFUL -> NeetverseTheme.colors.success
        ScanPayStatus.FAILED, ScanPayStatus.EXPIRED -> MaterialTheme.colorScheme.error
        ScanPayStatus.PENDING -> NeetverseTheme.colors.warning
        ScanPayStatus.SETUP_REQUIRED -> NeetverseTheme.colors.cyanGlow
    }
    val statusIcon = when (effectiveStatus) {
        ScanPayStatus.SUCCESSFUL -> Icons.Filled.CheckCircle
        ScanPayStatus.FAILED, ScanPayStatus.EXPIRED -> Icons.Filled.ErrorOutline
        ScanPayStatus.PENDING -> Icons.Filled.Schedule
        ScanPayStatus.SETUP_REQUIRED -> Icons.Filled.Lock
    }

    GlassCard(
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
        modifier = Modifier.testTag("scan_and_pay_section"),
    ) {
        // Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Scan & Pay", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Dynamic UPI QR • Verified by backend",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            PillBadge(
                text = effectiveStatus.displayLabel.uppercase(),
                color = statusColor,
                icon = statusIcon,
            )
        }

        Spacer(Modifier.height(12.dp))

        // Auto-updating Plan Selection Chips (NEETVERSE Plus ₹49 / NEETVERSE Pro ₹99)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val plusPrice = SubscriptionCatalog.plans[1].priceFor(billingCycle)
            val proPrice = SubscriptionCatalog.plans[2].priceFor(billingCycle)
            FilterChip(
                selected = selectedTier == MembershipTier.PLUS,
                onClick = { onSelectTier(MembershipTier.PLUS) },
                label = { Text("Plus • ₹$plusPrice", maxLines = 1) },
                modifier = Modifier.weight(1f).testTag("qr_tier_plus"),
            )
            FilterChip(
                selected = selectedTier == MembershipTier.PRO,
                onClick = { onSelectTier(MembershipTier.PRO) },
                label = { Text("Pro • ₹$proPrice", maxLines = 1) },
                modifier = Modifier.weight(1f).testTag("qr_tier_pro"),
            )
        }

        Spacer(Modifier.height(12.dp))

        // Dark Neon Branded QR Display Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0E162B), Color(0xFF070B14))
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                        )
                    ),
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Merchant Branding Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_neetverse_fg_1797746331276),
                        contentDescription = "NEETVERSE logo",
                        modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = PaymentGatewayConfig.MERCHANT_NAME,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = "${selectedPlan.tier.displayName} • ${billingCycle.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeetverseTheme.colors.cyanGlow,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Exact Amount Display
                Text(
                    text = "₹$amount",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )

                Spacer(Modifier.height(14.dp))

                when {
                    qrLoading -> {
                        Box(
                            modifier = Modifier.size(224.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = NeetverseTheme.colors.cyanGlow)
                                Spacer(Modifier.height(10.dp))
                                Text("Generating secure QR...", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            }
                        }
                    }

                    qrBitmap != null && effectiveStatus == ScanPayStatus.PENDING -> {
                        // Large, crisp, easily scannable QR code with generous white quiet zone
                        Box(
                            modifier = Modifier
                                .size(236.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White)
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = qrBitmap,
                                contentDescription = "Scannable UPI QR code for ${selectedPlan.tier.displayName} ₹$amount",
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White)
                                    .padding(4.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_neetverse_fg_1797746331276),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp)),
                                )
                            }
                        }
                        if (qrSession.orderRefId.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Order Ref: ${qrSession.orderRefId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8),
                            )
                        }
                    }

                    effectiveStatus == ScanPayStatus.SUCCESSFUL -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = NeetverseTheme.colors.success.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NeetverseTheme.colors.success.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NeetverseTheme.colors.success, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("Payment Successful", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    "${entitlements.effectiveTier.displayName} is verified and active on your account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    effectiveStatus == ScanPayStatus.FAILED || effectiveStatus == ScanPayStatus.EXPIRED -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(42.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    if (effectiveStatus == ScanPayStatus.EXPIRED) "QR Code Expired" else "Payment Failed",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    qrSession.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    else -> {
                        // Honest Setup Required State — NEVER renders a fake QR code or hardcoded UPI ID
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, NeetverseTheme.colors.cyanGlow.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = "Gateway setup required",
                                    tint = NeetverseTheme.colors.cyanGlow,
                                    modifier = Modifier.size(38.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Payment Gateway Setup Required",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "To display a real dynamic UPI QR for ₹$amount (${selectedPlan.tier.displayName}), configure your HTTPS Razorpay QR backend in PAYMENT_API_BASE_URL. No fake QR codes or hardcoded UPI IDs are shown.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Copy Merchant UPI ID Button (enabled strictly when real merchant UPI ID is configured)
        OutlinedButton(
            onClick = { if (canCopyUpi) onCopyUpiId(validVpa) },
            enabled = canCopyUpi,
            modifier = Modifier.fillMaxWidth().testTag("copy_upi_id_button"),
        ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (canCopyUpi) "Copy UPI ID ($validVpa)" else "Copy UPI ID (Available once configured)",
                maxLines = 1,
            )
        }

        Spacer(Modifier.height(8.dp))

        // Action Buttons: Refresh Payment Status + Retry Payment (when Failed/Expired)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onRefreshStatus,
                enabled = !qrLoading,
                modifier = Modifier.weight(1f).testTag("refresh_payment_status_button"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Refresh Status", maxLines = 1)
            }
            if (effectiveStatus == ScanPayStatus.FAILED || effectiveStatus == ScanPayStatus.EXPIRED || effectiveStatus == ScanPayStatus.SETUP_REQUIRED) {
                Button(
                    onClick = onRetryQr,
                    enabled = !qrLoading,
                    modifier = Modifier.weight(1f).testTag("retry_payment_qr_button"),
                ) {
                    Text(
                        if (effectiveStatus == ScanPayStatus.SETUP_REQUIRED) "Generate QR" else "Retry Payment",
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Live Status Summary Box
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("payment_status_panel"),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    "Payment Status: ${effectiveStatus.displayLabel}",
                    style = MaterialTheme.typography.labelLarge,
                    color = statusColor,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = qrSession.statusMessage.ifBlank {
                        "Scanning a QR code never unlocks a plan alone. Backend confirmation activates your subscription automatically."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (qrSession.paymentDateEpochMs > 0L) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Payment Date: ${formatEpochDate(qrSession.paymentDateEpochMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubscriptionPlanCard(
    plan: SubscriptionPlan,
    billingCycle: BillingCycle,
    currentTier: MembershipTier,
    backendConfigured: Boolean,
    onAction: () -> Unit,
) {
    val isCurrent = plan.tier == currentTier
    val isUpgrade = plan.tier.rank > currentTier.rank
    val price = plan.priceFor(billingCycle)
    val accent = when (plan.tier) {
        MembershipTier.FREE -> NeetverseTheme.colors.cyanGlow
        MembershipTier.PLUS -> MaterialTheme.colorScheme.primary
        MembershipTier.PRO -> NeetverseTheme.colors.warning
    }

    GlassCard(borderColor = if (isCurrent) accent else accent.copy(alpha = 0.28f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(plan.tier.displayName, style = MaterialTheme.typography.titleLarge, color = accent)
                    plan.badge?.let { PillBadge(text = it, color = accent) }
                }
                Text(plan.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "₹$price",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (billingCycle == BillingCycle.MONTHLY) "/month" else "/year",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        plan.highlights.forEach { bullet ->
            Row(modifier = Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                Spacer(Modifier.width(8.dp))
                Text(bullet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        Spacer(Modifier.height(12.dp))
        val buttonLabel = when {
            isCurrent -> "Current Plan"
            isUpgrade && !backendConfigured -> "Setup Required for Checkout"
            isUpgrade -> "Select & Scan QR (₹$price)"
            else -> "Downgrade to ${plan.tier.shortLabel}"
        }
        if (isCurrent) {
            OutlinedButton(
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth().testTag("plan_btn_${plan.tier.wireValue}"),
            ) {
                Text(buttonLabel)
            }
        } else {
            Button(
                onClick = onAction,
                colors = if (isUpgrade) ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth().testTag("plan_btn_${plan.tier.wireValue}"),
            ) {
                if (isUpgrade && !backendConfigured) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(buttonLabel, maxLines = 1)
            }
        }
    }
}

private fun formatEpochDate(epochMs: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    return sdf.format(Date(epochMs))
}
