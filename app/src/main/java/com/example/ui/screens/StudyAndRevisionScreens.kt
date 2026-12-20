package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.catalog.SyllabusCatalog
import com.example.data.model.AsyncState
import com.example.data.model.Flashcard
import com.example.data.model.NeetSubject
import com.example.data.model.StudySession
import com.example.data.model.SubRoute
import com.example.ui.components.CircularProgressGauge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.PillBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatMiniTile
import com.example.ui.components.subjectColor
import com.example.ui.components.subjectColorByName
import com.example.ui.theme.NeetverseTheme
import com.example.viewmodel.StudyTimerState
import com.example.viewmodel.formatDurationHms
import com.example.viewmodel.offsetDateKey
import com.example.viewmodel.todayDateKey

@Composable
fun MoreHubScreen(
    onBack: () -> Unit,
    onNavigate: (SubRoute) -> Unit,
) {
    BackHandler(onBack = onBack)
    val tools = listOf(
        Triple("Mock Test System", "180m real exam, palette & analysis", SubRoute.MockLobby to (Icons.Filled.Quiz to MaterialTheme.colorScheme.primary)),
        Triple("Smart Study Timer", "Stopwatch, Pomodoro & subject reports", SubRoute.StudyTimer to (Icons.Filled.Timer to NeetverseTheme.colors.success)),
        Triple("Revision Centre", "SM-2 flashcards, formulas & NCERT lines", SubRoute.RevisionCentre to (Icons.Filled.Style to NeetverseTheme.colors.warning)),
        Triple("Backlog Manager", "Track pending lectures & auto-distribute", SubRoute.BacklogManager to (Icons.AutoMirrored.Filled.Assignment to NeetverseTheme.colors.zoology)),
        Triple("Daily Timetable", "Plan school, coaching & auto-reschedule", SubRoute.Timetable to (Icons.Filled.CalendarMonth to NeetverseTheme.colors.cyanGlow)),
        Triple("NCERT Library", "Attach personal PDFs, notes & highlights", SubRoute.NcertLibrary to (Icons.Filled.LibraryBooks to MaterialTheme.colorScheme.secondary)),
        Triple("White Coat Milestones", "XP levels, badges & weekly challenges", SubRoute.Gamification to (Icons.Filled.EmojiEvents to NeetverseTheme.colors.warning)),
        Triple("Global Search", "Find chapters, formulas, Qs & notes", SubRoute.GlobalSearch to (Icons.Filled.Search to MaterialTheme.colorScheme.primary)),
        Triple("Membership & Scan & Pay", "Free, Plus (₹49) & Pro (₹99) dynamic QR", SubRoute.Subscription to (Icons.Filled.QrCode2 to NeetverseTheme.colors.warning)),
        Triple("Profile & Settings", "Target score, theme, reminders & account", SubRoute.ProfileSettings to (Icons.Filled.Person to MaterialTheme.colorScheme.onSurfaceVariant)),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("More Tools", style = MaterialTheme.typography.headlineMedium)
                    Text("All-in-one NEET preparation suite", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        items(tools) { (title, subtitle, routeMeta) ->
            val (route, iconTint) = routeMeta
            MoreToolRow(title = title, subtitle = subtitle, icon = iconTint.first, tint = iconTint.second) {
                onNavigate(route)
            }
        }
    }
}

@Composable
private fun MoreToolRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    GlassCard(onClick = onClick, borderColor = tint.copy(alpha = 0.25f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ==================== SMART STUDY TIMER ====================
@Composable
fun StudyTimerScreen(
    state: StudyTimerState,
    sessionsAsync: AsyncState<List<StudySession>>,
    onBack: () -> Unit,
    onSetMode: (String) -> Unit,
    onSetSubject: (NeetSubject) -> Unit,
    onSetSessionType: (String) -> Unit,
    onSetPomodoroMin: (Int) -> Unit,
    onToggleRun: () -> Unit,
    onReset: () -> Unit,
    onSaveSession: () -> Unit,
    onDismissBreak: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val sessions = (sessionsAsync as? AsyncState.Success)?.data.orEmpty()
    val todayKey = remember { todayDateKey() }
    val weekKeys = remember { (0..6).map { offsetDateKey(-it) }.toSet() }
    val todayMin = sessions.filter { it.dateKey == todayKey }.sumOf { it.durationSeconds } / 60
    val weekHrs = sessions.filter { it.dateKey in weekKeys }.sumOf { it.durationSeconds } / 3600.0
    val selfPct = remember(sessions) {
        val total = sessions.sumOf { it.durationSeconds }.coerceAtLeast(1)
        val self = sessions.filter { it.sessionType == "self_study" }.sumOf { it.durationSeconds }
        (self * 100) / total
    }

    val targetSec = state.pomodoroMinutes * 60
    val displayedSec = if (state.mode == "pomodoro") (targetSec - state.elapsedSeconds).coerceAtLeast(0) else state.elapsedSeconds
    val progress = if (state.mode == "pomodoro") (state.elapsedSeconds.toFloat() / targetSec.coerceAtLeast(1)) else ((state.elapsedSeconds % 3600) / 3600f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("Smart Study Timer", style = MaterialTheme.typography.headlineMedium)
            }
        }

        state.breakAlertMessage?.let { msg ->
            item { ErrorBanner(message = msg, onDismiss = onDismissBreak) }
        }

        item {
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = state.mode == "pomodoro", onClick = { onSetMode("pomodoro") }, label = { Text("Pomodoro") })
                    FilterChip(selected = state.mode == "stopwatch", onClick = { onSetMode("stopwatch") }, label = { Text("Stopwatch") })
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = state.sessionType == "self_study", onClick = { onSetSessionType("self_study") }, label = { Text("Self-Study") })
                    FilterChip(selected = state.sessionType == "lecture", onClick = { onSetSessionType("lecture") }, label = { Text("Lecture") })
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NeetSubject.entries) { subj ->
                        FilterChip(selected = state.selectedSubject == subj, onClick = { onSetSubject(subj) }, label = { Text(subj.displayName) })
                    }
                }
                if (state.mode == "pomodoro") {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25, 45, 60).forEach { m ->
                            FilterChip(selected = state.pomodoroMinutes == m, onClick = { onSetPomodoroMin(m) }, label = { Text("${m}m") })
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressGauge(
                        progress = progress,
                        centerText = formatDurationHms(displayedSec),
                        subtitle = state.selectedSubject.displayName,
                        sizeDp = 188.dp,
                        strokeWidth = 12.dp,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onToggleRun,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("timer_play_pause_button"),
                    ) {
                        Icon(if (state.running) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.running) "Pause" else "Start")
                    }
                    OutlinedButton(onClick = onReset, modifier = Modifier.weight(0.8f)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reset")
                    }
                    OutlinedButton(onClick = onSaveSession, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log")
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMiniTile("Today", "${todayMin / 60}h ${todayMin % 60}m", MaterialTheme.colorScheme.primary, Icons.Filled.Timer, Modifier.weight(1f))
                StatMiniTile("7 Days", "${"%.1f".format(weekHrs)}h", MaterialTheme.colorScheme.secondary, Icons.Filled.Timer, Modifier.weight(1f))
                StatMiniTile("Self-Study", "$selfPct%", NeetverseTheme.colors.success, Icons.Filled.Timer, Modifier.weight(1f))
            }
        }

        item { SectionHeader(title = "Session History", subtitle = "${sessions.size} logged session(s)") }

        if (sessions.isEmpty()) {
            item { EmptyStateCard("No sessions yet", "Start the timer above and tap Log to build your real daily report.") }
        } else {
            items(sessions.take(25), key = { it.id }) { s ->
                GlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("${s.subject} • ${if (s.sessionType == "lecture") "Lecture" else "Self-Study"}", style = MaterialTheme.typography.titleSmall, color = subjectColorByName(s.subject))
                            Text("${s.dateKey} • ${s.mode.replaceFirstChar { it.uppercase() }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(formatDurationHms(s.durationSeconds), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ==================== SMART REVISION CENTRE ====================
@Composable
fun RevisionCentreScreen(
    flashcardsAsync: AsyncState<List<Flashcard>>,
    onBack: () -> Unit,
    onAddCard: (String, String, String) -> Unit,
    onSeedStarters: () -> Unit,
    onReviewCard: (Flashcard, Int) -> Unit,
    onDeleteCard: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableStateOf("Flashcards") } // Flashcards | Formulas | Diagrams | NCERT Lines
    var frontInput by remember { mutableStateOf("") }
    var backInput by remember { mutableStateOf("") }
    var subjInput by remember { mutableStateOf(NeetSubject.BOTANY) }
    var activeCardIndex by remember { mutableStateOf(0) }
    var showAnswer by remember { mutableStateOf(false) }
    var showAddForm by remember { mutableStateOf(false) }

    val cards = (flashcardsAsync as? AsyncState.Success)?.data.orEmpty()
    val now = System.currentTimeMillis()
    val dueCards = cards.filter { it.nextReviewEpochMs <= now }.ifEmpty { cards }
    val activeCard = dueCards.getOrNull(activeCardIndex % dueCards.size.coerceAtLeast(1))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    Text("Revision Centre", style = MaterialTheme.typography.headlineMedium)
                }
                IconButton(onClick = { showAddForm = !showAddForm }) {
                    Icon(Icons.Filled.Add, contentDescription = "Add flashcard")
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Flashcards", "Formulas", "Diagrams", "NCERT Lines")) { t ->
                    FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t) })
                }
            }
        }

        if (tab == "Flashcards") {
            if (showAddForm) {
                item {
                    GlassCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
                        Text("Create Spaced-Repetition Card", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(NeetSubject.entries) { s ->
                                FilterChip(selected = subjInput == s, onClick = { subjInput = s }, label = { Text(s.shortCode) })
                            }
                        }
                        OutlinedTextField(value = frontInput, onValueChange = { frontInput = it }, label = { Text("Front (Prompt / Formula)") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = backInput, onValueChange = { backInput = it }, label = { Text("Back (Answer / Concept)") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            onAddCard(frontInput, backInput, subjInput.displayName)
                            frontInput = ""
                            backInput = ""
                            showAddForm = false
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text("Save Flashcard")
                        }
                    }
                }
            }

            if (activeCard == null) {
                item {
                    EmptyStateCard(
                        title = "No flashcards yet",
                        message = "Create your own NCERT active-recall cards or load our starter deck for offline revision.",
                        actionLabel = "Load Starter Deck (8 Cards)",
                        onAction = onSeedStarters,
                    )
                }
            } else {
                item {
                    GlassCard(
                        borderColor = subjectColorByName(activeCard.subject).copy(alpha = 0.45f),
                        onClick = { showAnswer = !showAnswer },
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            PillBadge(text = activeCard.subject, color = subjectColorByName(activeCard.subject))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Due: ${cards.count { it.nextReviewEpochMs <= now }}/${cards.size}", style = MaterialTheme.typography.labelSmall)
                                IconButton(onClick = { onDeleteCard(activeCard.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete flashcard", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(activeCard.front, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(12.dp))
                        if (showAnswer) {
                            Text(activeCard.back, style = MaterialTheme.typography.bodyLarge, color = NeetverseTheme.colors.cyanGlow)
                            Spacer(Modifier.height(14.dp))
                            Text("How well did you recall?", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0 to "Again", 1 to "Hard", 2 to "Good", 3 to "Easy").forEach { (q, lbl) ->
                                    OutlinedButton(
                                        onClick = {
                                            onReviewCard(activeCard, q)
                                            showAnswer = false
                                            activeCardIndex++
                                        },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                    ) { Text(lbl, maxLines = 1) }
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text("Tap card to reveal answer", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        } else if (tab == "Formulas") {
            items(SyllabusCatalog.allChapters.filter { it.formulas.isNotEmpty() }, key = { it.id }) { ch ->
                GlassCard(borderColor = subjectColor(ch.subject).copy(alpha = 0.28f)) {
                    PillBadge(text = "${ch.subject.shortCode} • Class ${ch.classLevel}", color = subjectColor(ch.subject))
                    Spacer(Modifier.height(4.dp))
                    Text(ch.title, style = MaterialTheme.typography.titleSmall)
                    ch.formulas.forEach { f ->
                        Text("• $f", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        } else if (tab == "Diagrams") {
            items(SyllabusCatalog.allChapters, key = { it.id }) { ch ->
                GlassCard {
                    PillBadge(text = ch.subject.displayName, color = subjectColor(ch.subject))
                    Spacer(Modifier.height(4.dp))
                    Text(ch.title, style = MaterialTheme.typography.titleSmall)
                    ch.diagramNotes.forEach { d ->
                        Text("• $d", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        } else {
            items(SyllabusCatalog.allChapters, key = { it.id }) { ch ->
                GlassCard {
                    PillBadge(text = "${ch.subject.shortCode} • Class ${ch.classLevel}", color = subjectColor(ch.subject))
                    Spacer(Modifier.height(4.dp))
                    Text(ch.title, style = MaterialTheme.typography.titleSmall)
                    ch.ncertLines.forEach { line ->
                        Text("✓ $line", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        }
    }
}
