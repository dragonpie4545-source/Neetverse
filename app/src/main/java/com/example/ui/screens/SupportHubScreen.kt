package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppFeedback
import com.example.data.model.AsyncState
import com.example.data.model.SupportCatalog
import com.example.data.model.SupportFaq
import com.example.data.model.SupportTicket
import com.example.data.model.SupportTicketMessage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.PillBadge
import com.example.ui.theme.NeetverseTheme

@Composable
fun SupportHubScreen(
    isAdmin: Boolean,
    faqsAsync: AsyncState<List<SupportFaq>>,
    myTicketsAsync: AsyncState<List<SupportTicket>>,
    allTicketsAdminAsync: AsyncState<List<SupportTicket>>,
    allFeedbackAdminAsync: AsyncState<List<AppFeedback>>,
    ticketMessagesAsync: AsyncState<List<SupportTicketMessage>>,
    onBack: () -> Unit,
    onCreateTicket: (category: String, subject: String, desc: String, screenshotUri: String, onCreated: (String) -> Unit) -> Unit,
    onOpenTicketThread: (String) -> Unit,
    onSendReply: (ticketId: String, text: String, asAdmin: Boolean) -> Unit,
    onUpdateTicketStatus: (ticketId: String, status: String) -> Unit,
    onSubmitFeedback: (rating: Int, category: String, message: String, onDone: () -> Unit) -> Unit,
    onSaveFaq: (category: String, question: String, answer: String) -> Unit,
    onDeleteFaq: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf("Help") } // Help | Contact | Tickets | Problem | Feedback | Admin
    var selectedTicket by remember { mutableStateOf<SupportTicket?>(null) }
    var viewingAsAdminThread by remember { mutableStateOf(false) }

    val cloudFaqs = (faqsAsync as? AsyncState.Success)?.data.orEmpty()
    val allFaqs = remember(cloudFaqs) { SupportCatalog.builtInGuides + cloudFaqs }
    val myTickets = (myTicketsAsync as? AsyncState.Success)?.data.orEmpty()
    val adminTickets = (allTicketsAdminAsync as? AsyncState.Success)?.data.orEmpty()
    val adminFeedback = (allFeedbackAdminAsync as? AsyncState.Success)?.data.orEmpty()

    val tabs = remember(isAdmin) {
        buildList {
            add("Help")
            add("Contact")
            add("Tickets")
            add("Problem")
            add("Feedback")
            if (isAdmin) add("Admin")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("support_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Support Hub", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Help Centre, tickets, problem reports & feedback",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs) { t ->
                    FilterChip(
                        selected = activeTab == t,
                        onClick = {
                            activeTab = t
                            selectedTicket = null
                        },
                        label = { Text(t) },
                        leadingIcon = if (t == "Admin") {
                            { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("support_tab_${t.lowercase()}"),
                    )
                }
            }
        }

        // Open conversation view when a ticket is tapped
        val openTicket = selectedTicket
        if (openTicket != null) {
            item {
                var replyDraft by remember { mutableStateOf("") }
                val msgs = (ticketMessagesAsync as? AsyncState.Success)?.data.orEmpty()

                GlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            PillBadge(text = statusLabel(openTicket.status), color = statusColor(openTicket.status))
                            Spacer(Modifier.height(4.dp))
                            Text(openTicket.subject, style = MaterialTheme.typography.titleMedium)
                            Text("ID: ${openTicket.id.take(8).uppercase()} • ${openTicket.category}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { selectedTicket = null }) { Text("Close") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(openTicket.description, style = MaterialTheme.typography.bodyMedium)

                    if (viewingAsAdminThread && isAdmin) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("open" to "Open", "in_progress" to "In Progress", "resolved" to "Resolved").forEach { (key, label) ->
                                FilterChip(
                                    selected = openTicket.status == key,
                                    onClick = {
                                        onUpdateTicketStatus(openTicket.id, key)
                                        selectedTicket = openTicket.copy(status = key)
                                    },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Conversation", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    if (msgs.isEmpty()) {
                        Text("No replies yet. Genuine replies will appear here when posted.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        msgs.forEach { m ->
                            val isSupport = m.senderRole == "support"
                            GlassCard(
                                modifier = Modifier.padding(vertical = 3.dp),
                                borderColor = if (isSupport) NeetverseTheme.colors.success.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant,
                            ) {
                                Text(
                                    "${m.senderName}${if (isSupport) " • Support" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSupport) NeetverseTheme.colors.success else MaterialTheme.colorScheme.primary,
                                )
                                Text(m.text, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = replyDraft,
                            onValueChange = { replyDraft = it },
                            label = { Text(if (viewingAsAdminThread) "Reply to student" else "Add a reply") },
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            onSendReply(openTicket.id, replyDraft, viewingAsAdminThread)
                            replyDraft = ""
                        }) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send reply", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        } else {
            when (activeTab) {
            "Help" -> {
                items(allFaqs, key = { it.id }) { faq ->
                    GlassCard {
                        PillBadge(text = faq.category, color = NeetverseTheme.colors.cyanGlow)
                        Spacer(Modifier.height(6.dp))
                        Text(faq.question, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(faq.answer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            "Contact", "Problem" -> {
                item {
                    val categories = if (activeTab == "Problem") SupportCatalog.problemCategories else SupportCatalog.ticketCategories
                    var category by remember(activeTab) { mutableStateOf(categories.first()) }
                    var subject by remember { mutableStateOf("") }
                    var desc by remember { mutableStateOf("") }
                    var screenshotUri by remember { mutableStateOf("") }

                    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                        if (uri != null) screenshotUri = uri.toString()
                    }

                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (activeTab == "Problem") Icons.Filled.BugReport else Icons.Filled.SupportAgent,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (activeTab == "Problem") "Report a Problem" else "Contact Support", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(categories) { c ->
                                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Issue subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Describe the problem in detail") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { picker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (screenshotUri.isBlank()) "Attach Screenshot (optional)" else "Screenshot Attached ✓")
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                onCreateTicket(category, subject, desc, screenshotUri) {
                                    subject = ""
                                    desc = ""
                                    screenshotUri = ""
                                    activeTab = "Tickets"
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("submit_support_ticket_button"),
                        ) {
                            Text("Submit Ticket")
                        }
                    }
                }
            }

            "Tickets" -> {
                if (myTickets.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No support tickets submitted",
                            message = "Submit a ticket from Contact Support or Report a Problem to receive a Ticket ID and track real Open / In Progress / Resolved updates.",
                            icon = Icons.Filled.Help,
                            actionLabel = "Contact Support",
                            onAction = { activeTab = "Contact" },
                        )
                    }
                } else {
                    items(myTickets, key = { it.id }) { ticket ->
                        TicketSummaryCard(ticket = ticket) {
                            viewingAsAdminThread = false
                            selectedTicket = ticket
                            onOpenTicketThread(ticket.id)
                        }
                    }
                }
            }

            "Feedback" -> {
                item {
                    var rating by remember { mutableIntStateOf(5) }
                    var category by remember { mutableStateOf(SupportCatalog.feedbackCategories.first()) }
                    var message by remember { mutableStateOf("") }

                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Feedback, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("Feedback & Feature Suggestions", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Rate your NEETVERSE experience", style = MaterialTheme.typography.labelLarge)
                        Row {
                            (1..5).forEach { star ->
                                IconButton(onClick = { rating = star }) {
                                    Icon(
                                        if (star <= rating) Icons.Filled.Star else Icons.Filled.StarBorder,
                                        contentDescription = "Rate $star stars",
                                        tint = NeetverseTheme.colors.warning,
                                    )
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(SupportCatalog.feedbackCategories) { c ->
                                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it },
                            label = { Text("Share suggestions, feature ideas, or feedback") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { onSubmitFeedback(rating, category, message) { message = "" } },
                            modifier = Modifier.fillMaxWidth().testTag("submit_feedback_button"),
                        ) {
                            Text("Submit Feedback")
                        }
                    }
                }
            }

            "Admin" -> {
                if (!isAdmin) {
                    item {
                        EmptyStateCard(
                            title = "Admin access restricted",
                            message = "This dashboard is strictly protected by verified admin authentication in Firestore security rules.",
                        )
                    }
                } else {
                    item {
                        var faqCat by remember { mutableStateOf("General") }
                        var faqQ by remember { mutableStateOf("") }
                        var faqA by remember { mutableStateOf("") }
                        GlassCard(borderColor = NeetverseTheme.colors.warning.copy(alpha = 0.35f)) {
                            Text("Manage FAQs (Admin)", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = faqCat, onValueChange = { faqCat = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = faqQ, onValueChange = { faqQ = it }, label = { Text("Question") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = faqA, onValueChange = { faqA = it }, label = { Text("Answer") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (faqQ.isNotBlank() && faqA.isNotBlank()) {
                                        onSaveFaq(faqCat, faqQ, faqA)
                                        faqQ = ""
                                        faqA = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Publish FAQ") }
                        }
                    }
                    if (cloudFaqs.isNotEmpty()) {
                        items(cloudFaqs, key = { "adm_faq_${it.id}" }) { f ->
                            GlassCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(f.question, style = MaterialTheme.typography.titleSmall)
                                        Text(f.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onDeleteFaq(f.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete FAQ")
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Text("All User Tickets (${adminTickets.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    items(adminTickets, key = { "adm_t_${it.id}" }) { t ->
                        TicketSummaryCard(ticket = t) {
                            viewingAsAdminThread = true
                            selectedTicket = t
                            onOpenTicketThread(t.id)
                        }
                    }
                    item {
                        Text("User Feedback (${adminFeedback.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    items(adminFeedback, key = { "adm_fb_${it.id}" }) { fb ->
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${fb.userName} • ${fb.category}", style = MaterialTheme.typography.labelMedium)
                                Text("${fb.rating}/5 ★", color = NeetverseTheme.colors.warning, fontWeight = FontWeight.Bold)
                            }
                            Text(fb.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun TicketSummaryCard(ticket: SupportTicket, onClick: () -> Unit) {
    GlassCard(onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(ticket.subject, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            PillBadge(text = statusLabel(ticket.status), color = statusColor(ticket.status))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "ID: ${ticket.id.take(8).uppercase()} • ${ticket.category} • ${ticket.userName}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun statusLabel(status: String): String = when (status) {
    "in_progress" -> "In Progress"
    "resolved" -> "Resolved"
    else -> "Open"
}

@Composable
private fun statusColor(status: String) = when (status) {
    "resolved" -> NeetverseTheme.colors.success
    "in_progress" -> NeetverseTheme.colors.warning
    else -> NeetverseTheme.colors.cyanGlow
}
