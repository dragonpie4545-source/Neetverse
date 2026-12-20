package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.catalog.SyllabusCatalog
import com.example.data.model.AsyncState
import com.example.data.model.BacklogItem
import com.example.data.model.Flashcard
import com.example.data.model.NcertNoteDoc
import com.example.data.model.NeetSubject
import com.example.data.model.PlannerTask
import com.example.data.model.QuestionItem
import com.example.data.model.SubscriptionEntitlements
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientAccentCard
import com.example.ui.components.PillBadge
import com.example.ui.components.subjectColorByName
import com.example.ui.theme.NeetverseTheme
import com.example.viewmodel.offsetDateKey
import com.example.viewmodel.todayDateKey

// ==================== BACKLOG MANAGER ====================
@Composable
fun BacklogManagerScreen(
    backlogsAsync: AsyncState<List<BacklogItem>>,
    onBack: () -> Unit,
    onAdd: (title: String, subject: String, type: String, priority: String, dateKey: String) -> Unit,
    onToggleDone: (BacklogItem) -> Unit,
    onAutoDistribute: (List<BacklogItem>, Int) -> Unit,
    onDelete: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val itemsList = (backlogsAsync as? AsyncState.Success)?.data.orEmpty()
    val pending = itemsList.filter { !it.done }
    val doneCount = itemsList.count { it.done }
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(NeetSubject.PHYSICS) }
    var itemType by remember { mutableStateOf("lecture") }
    var priority by remember { mutableStateOf("high") }
    var dailyTarget by remember { mutableIntStateOf(2) }
    val estDays = if (pending.isEmpty()) 0 else ((pending.size - 1) / dailyTarget) + 1

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("Backlog Manager", style = MaterialTheme.typography.headlineMedium)
            }
        }
        item {
            GlassCard {
                Text("Progress: $doneCount done • ${pending.size} remaining", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { if (itemsList.isEmpty()) 0f else doneCount.toFloat() / itemsList.size },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                )
                Spacer(Modifier.height(8.dp))
                Text("Daily Target: $dailyTarget task(s)/day • Est. Finish: ${if (estDays == 0) "Cleared!" else "$estDays day(s)"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Slider(value = dailyTarget.toFloat(), onValueChange = { dailyTarget = it.toInt() }, valueRange = 1f..6f, steps = 4)
                OutlinedButton(
                    onClick = { onAutoDistribute(pending, dailyTarget) },
                    enabled = pending.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Auto-Distribute Pending Tasks")
                }
            }
        }
        item {
            GlassCard {
                Text("Add Pending Backlog", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("e.g. Rotational Motion Lec 5") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(NeetSubject.entries) { s -> FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s.shortCode) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("lecture", "chapter", "assignment").forEach { t ->
                        FilterChip(selected = itemType == t, onClick = { itemType = t }, label = { Text(t.replaceFirstChar { it.uppercase() }) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("high", "medium", "low").forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.replaceFirstChar { it.uppercase() }) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Button(onClick = {
                    onAdd(title, subject.displayName, itemType, priority, todayDateKey())
                    title = ""
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add to Backlog")
                }
            }
        }
        if (itemsList.isEmpty()) {
            item { EmptyStateCard("Zero backlog!", "Add any pending coaching lecture, chapter, or DPP above.") }
        } else {
            items(itemsList, key = { it.id }) { item ->
                GlassCard(borderColor = if (item.done) NeetverseTheme.colors.success.copy(alpha = 0.35f) else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = item.done, onCheckedChange = { onToggleDone(item) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall)
                            Text("${item.subject} • ${item.itemType} • ${item.priority.uppercase()} • Due ${item.targetDateKey}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDelete(item.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete backlog", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

// ==================== SMART DAILY PLANNER / TIMETABLE ====================
@Composable
fun TimetableScreen(
    tasksAsync: AsyncState<List<PlannerTask>>,
    onBack: () -> Unit,
    onAddTask: (title: String, category: String, subject: String, startTime: String, durationMin: Int, dateKey: String) -> Unit,
    onUpdateStatus: (PlannerTask, String) -> Unit,
    onRescheduleMissed: (List<PlannerTask>) -> Unit,
    onSeedTemplate: () -> Unit,
    onDeleteTask: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val tasks = (tasksAsync as? AsyncState.Success)?.data.orEmpty()
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("self_study") }
    var subject by remember { mutableStateOf(NeetSubject.PHYSICS) }
    var startTime by remember { mutableStateOf("06:00 PM") }
    var duration by remember { mutableIntStateOf(60) }
    val today = remember { todayDateKey() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("Smart Daily Planner", style = MaterialTheme.typography.headlineMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onRescheduleMissed(tasks) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reschedule Missed", maxLines = 1)
                }
                if (tasks.isEmpty()) {
                    Button(onClick = onSeedTemplate, modifier = Modifier.weight(1f)) {
                        Text("Load Template", maxLines = 1)
                    }
                }
            }
        }
        item {
            GlassCard {
                Text("Add Timetable Block", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("school", "coaching", "self_study", "homework", "revision", "mock", "break", "sleep")) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.replace("_", " ").replaceFirstChar { it.uppercase() }) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("Time") }, singleLine = true, modifier = Modifier.weight(1f))
                    Text("${duration}m", style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.CenterVertically))
                }
                Slider(value = duration.toFloat(), onValueChange = { duration = it.toInt() }, valueRange = 15f..240f)
                Button(onClick = {
                    onAddTask(title, category, subject.displayName, startTime, duration, today)
                    title = ""
                }, modifier = Modifier.fillMaxWidth()) { Text("Add Block") }
            }
        }
        if (tasks.isEmpty()) {
            item { EmptyStateCard("No slots scheduled", "Tap Load Template or add your custom school, coaching & self-study blocks.", actionLabel = "Load Template", onAction = onSeedTemplate) }
        } else {
            items(tasks, key = { it.id }) { t ->
                GlassCard(
                    borderColor = when (t.status) {
                        "done" -> NeetverseTheme.colors.success.copy(alpha = 0.4f)
                        "missed" -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                        else -> null
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PillBadge(text = t.startTimeLabel, color = MaterialTheme.colorScheme.primary)
                                PillBadge(text = t.category.replace("_", " ").uppercase(), color = MaterialTheme.colorScheme.secondary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(t.title, style = MaterialTheme.typography.titleSmall)
                            Text("${t.dateKey} • ${t.durationMinutes} min • Status: ${t.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteTask(t.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = t.status == "done", onClick = { onUpdateStatus(t, "done") }, label = { Text("Done") })
                        FilterChip(selected = t.status == "missed", onClick = { onUpdateStatus(t, "missed") }, label = { Text("Missed") })
                        FilterChip(selected = t.status == "pending", onClick = { onUpdateStatus(t, "pending") }, label = { Text("Pending") })
                    }
                }
            }
        }
    }
}

// ==================== NCERT PERSONAL LIBRARY ====================
@Composable
fun NcertLibraryScreen(
    docsAsync: AsyncState<List<NcertNoteDoc>>,
    onBack: () -> Unit,
    onSaveDoc: (docId: String?, classLevel: String, subject: String, title: String, localUri: String?, notes: String, highlights: String, bookmarked: Boolean) -> Unit,
    onDeleteDoc: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val docs = (docsAsync as? AsyncState.Success)?.data.orEmpty()
    var classFilter by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var classLevel by remember { mutableStateOf("11") }
    var subject by remember { mutableStateOf(NeetSubject.BOTANY) }
    var notes by remember { mutableStateOf("") }
    var highlights by remember { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<String?>(null) }

    // Zero-permission SAF PDF picker (no broad storage permissions, no copyrighted PDFs bundled)
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            pickedUri = uri.toString()
        }
    }

    val filtered = docs.filter { d ->
        (classFilter == "All" || d.classLevel == classFilter) &&
            (searchQuery.isBlank() || d.title.contains(searchQuery, ignoreCase = true) ||
                d.personalNotes.contains(searchQuery, ignoreCase = true) ||
                d.highlights.contains(searchQuery, ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column {
                    Text("NCERT Personal Library", style = MaterialTheme.typography.headlineMedium)
                    Text("Attach your own authorized PDFs, notes & highlights", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = { Text("Search notes & highlights") }, leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "11", "12").forEach { c ->
                    FilterChip(selected = classFilter == c, onClick = { classFilter = c }, label = { Text(if (c == "All") "All Classes" else "Class $c") })
                }
            }
        }
        item {
            GlassCard {
                Text("Add Personal PDF / Note Entry", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("11", "12").forEach { c -> FilterChip(selected = classLevel == c, onClick = { classLevel = c }, label = { Text("Class $c") }) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(NeetSubject.entries) { s -> FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s.shortCode) }) }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (e.g. Ch. 8 Cell Notes)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Personal notes") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = highlights, onValueChange = { highlights = it }, label = { Text("Key highlights") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (pickedUri == null) "Attach PDF" else "PDF Linked", maxLines = 1)
                    }
                    Button(onClick = {
                        onSaveDoc(null, classLevel, subject.displayName, title, pickedUri, notes, highlights, false)
                        title = ""; notes = ""; highlights = ""; pickedUri = null
                    }, modifier = Modifier.weight(1f)) { Text("Save") }
                }
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard("Shelf is empty", "Attach your personal PDF notes or save NCERT line highlights offline.") }
        } else {
            items(filtered, key = { it.id }) { d ->
                GlassCard(borderColor = subjectColorByName(d.subject).copy(alpha = 0.3f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PillBadge("Class ${d.classLevel}", MaterialTheme.colorScheme.primary)
                            PillBadge(d.subject, subjectColorByName(d.subject))
                            if (d.localUri.isNotBlank()) PillBadge("PDF", NeetverseTheme.colors.cyanGlow)
                        }
                        Row {
                            IconButton(onClick = { onSaveDoc(d.id, d.classLevel, d.subject, d.title, d.localUri, d.personalNotes, d.highlights, !d.bookmarked) }) {
                                Icon(if (d.bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, contentDescription = "Bookmark", tint = NeetverseTheme.colors.warning)
                            }
                            IconButton(onClick = { onDeleteDoc(d.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Text(d.title, style = MaterialTheme.typography.titleMedium)
                    if (d.personalNotes.isNotBlank()) Text(d.personalNotes, style = MaterialTheme.typography.bodySmall)
                    if (d.highlights.isNotBlank()) Text("Highlight: ${d.highlights}", style = MaterialTheme.typography.labelSmall, color = NeetverseTheme.colors.warning)
                }
            }
        }
    }
}

// ==================== WHITE COAT GAMIFICATION ====================
@Composable
fun GamificationScreen(
    profileAsync: AsyncState<UserProfile?>,
    mockCount: Int,
    chaptersDone: Int,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val profile = (profileAsync as? AsyncState.Success)?.data
    val xp = profile?.xp ?: 0
    val streak = profile?.streakDays ?: 0
    val best = profile?.bestScore ?: 0
    val level = whiteCoatLevelTitle(xp)
    val nextGoal = when {
        xp < 300 -> 300
        xp < 800 -> 800
        xp < 1500 -> 1500
        xp < 2500 -> 2500
        else -> 5000
    }

    val badges = listOf(
        Triple("First Step", "Complete 1 chapter", chaptersDone >= 1),
        Triple("Mock Warrior", "Submit 1st mock test", mockCount >= 1),
        Triple("Streak Ignition", "3-day study streak", streak >= 3),
        Triple("XP Climber", "Reach 300 XP", xp >= 300),
        Triple("600+ Club", "Normalized score ≥ 600", best >= 600),
        Triple("Consistent Medico", "7-day study streak", streak >= 7),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("White Coat Milestones", style = MaterialTheme.typography.headlineMedium)
            }
        }
        item {
            GradientAccentCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.img_white_coat_badge_1797746336520),
                        contentDescription = "White coat milestone badge",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(86.dp).clip(RoundedCornerShape(18.dp)),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        PillBadge(level.uppercase(), NeetverseTheme.colors.cyanGlow)
                        Spacer(Modifier.height(6.dp))
                        Text("$xp / $nextGoal XP", style = MaterialTheme.typography.headlineMedium)
                        Text("Streak: $streak days • Best: $best/720", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (xp.toFloat() / nextGoal).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                )
            }
        }
        items(badges) { (title, desc, unlocked) ->
            GlassCard(borderColor = if (unlocked) NeetverseTheme.colors.success.copy(alpha = 0.45f) else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (unlocked) Icons.Filled.CheckCircle else Icons.Filled.Star,
                        contentDescription = null,
                        tint = if (unlocked) NeetverseTheme.colors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PillBadge(if (unlocked) "Unlocked" else "Locked", if (unlocked) NeetverseTheme.colors.success else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ==================== PROFILE & SETTINGS ====================
@Composable
fun ProfileSettingsScreen(
    profileAsync: AsyncState<UserProfile?>,
    entitlements: SubscriptionEntitlements = SubscriptionEntitlements(),
    darkTheme: Boolean,
    notificationsEnabled: Boolean,
    onBack: () -> Unit,
    onOpenSubscription: () -> Unit = {},
    onSaveProfile: (name: String, year: Int, score: Int, dailyHrs: Double, lang: String) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onExportReport: () -> Unit,
    onSignOut: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val profile = (profileAsync as? AsyncState.Success)?.data
    var name by remember(profile) { mutableStateOf(profile?.displayName ?: "NEET Aspirant") }
    var targetYear by remember(profile) { mutableIntStateOf(profile?.targetYear ?: 2027) }
    var targetScore by remember(profile) { mutableIntStateOf(profile?.targetScore ?: 680) }
    var dailyHrs by remember(profile) { mutableIntStateOf((profile?.dailyGoalHours ?: 8.0).toInt()) }
    var lang by remember(profile) { mutableStateOf(profile?.preferredLanguage ?: "hinglish") }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onToggleNotifications(granted)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("Profile & Settings", style = MaterialTheme.typography.headlineMedium)
            }
        }
        item {
            GlassCard(
                borderColor = NeetverseTheme.colors.warning.copy(alpha = 0.35f),
                onClick = onOpenSubscription,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Membership & Scan & Pay", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (entitlements.verifiedActive) "${entitlements.effectiveTier.displayName} • ${entitlements.daysRemaining}d remaining"
                            else "Free (₹0) • Plus (₹49) & Pro (₹99) UPI QR",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = onOpenSubscription) { Text("Manage") }
                }
            }
        }
        item {
            GlassCard {
                Text("Student Profile & Targets", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Student name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Target Year: $targetYear", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2027, 2028, 2029).forEach { y -> FilterChip(selected = targetYear == y, onClick = { targetYear = y }, label = { Text("$y") }) }
                }
                Text("Target Score: $targetScore / 720", style = MaterialTheme.typography.labelLarge)
                Slider(value = targetScore.toFloat(), onValueChange = { targetScore = it.toInt() }, valueRange = 450f..720f)
                Text("Daily Goal: $dailyHrs hrs/day", style = MaterialTheme.typography.labelLarge)
                Slider(value = dailyHrs.toFloat(), onValueChange = { dailyHrs = it.toInt() }, valueRange = 2f..14f)
                Text("Preferred Tutor Language", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = lang == "hinglish", onClick = { lang = "hinglish" }, label = { Text("Hinglish") })
                    FilterChip(selected = lang == "english", onClick = { lang = "english" }, label = { Text("English") })
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onSaveProfile(name, targetYear, targetScore, dailyHrs.toDouble(), lang) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Save Profile")
                }
            }
        }
        item {
            GlassCard {
                Text("App Preferences", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark Mode (Obsidian & Navy)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = darkTheme, onCheckedChange = onToggleTheme)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Study & Break Reminders", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = notificationsEnabled, onCheckedChange = { enable ->
                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onToggleNotifications(enable)
                        }
                    })
                }
            }
        }
        item {
            GlassCard {
                OutlinedButton(onClick = onExportReport, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export Performance Report")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

// ==================== GLOBAL SEARCH ====================
@Composable
fun GlobalSearchScreen(
    allQuestions: List<QuestionItem>,
    flashcards: List<Flashcard>,
    ncertDocs: List<NcertNoteDoc>,
    onBack: () -> Unit,
    onOpenChapter: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    var query by remember { mutableStateOf("") }
    val q = query.trim()

    val matchingChapters = remember(q) {
        if (q.isBlank()) SyllabusCatalog.allChapters.take(6)
        else SyllabusCatalog.allChapters.filter {
            it.title.contains(q, true) || it.formulas.any { f -> f.contains(q, true) } || it.importantTopics.any { t -> t.contains(q, true) }
        }
    }
    val matchingQuestions = remember(q, allQuestions) {
        if (q.isBlank()) emptyList()
        else allQuestions.filter { it.stem.contains(q, true) || it.chapterTitle.contains(q, true) }.take(8)
    }
    val matchingCards = remember(q, flashcards) {
        if (q.isBlank()) emptyList()
        else flashcards.filter { it.front.contains(q, true) || it.back.contains(q, true) }.take(6)
    }
    val matchingDocs = remember(q, ncertDocs) {
        if (q.isBlank()) emptyList()
        else ncertDocs.filter { it.title.contains(q, true) || it.personalNotes.contains(q, true) }.take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search chapters, formulas, MCQs, notes...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        items(matchingChapters, key = { "ch_${it.id}" }) { ch ->
            GlassCard(onClick = { onOpenChapter(ch.id) }) {
                PillBadge("Chapter • ${ch.subject.shortCode}", subjectColorByName(ch.subject.displayName))
                Spacer(Modifier.height(4.dp))
                Text(ch.title, style = MaterialTheme.typography.titleSmall)
                Text(ch.formulas.firstOrNull().orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(matchingQuestions, key = { "q_${it.id}" }) { item ->
            GlassCard {
                PillBadge("Question • ${item.sourceBadge}", NeetverseTheme.colors.cyanGlow)
                Spacer(Modifier.height(4.dp))
                Text(item.stem, style = MaterialTheme.typography.bodySmall)
            }
        }
        items(matchingCards, key = { "fc_${it.id}" }) { fc ->
            GlassCard {
                PillBadge("Flashcard", NeetverseTheme.colors.warning)
                Spacer(Modifier.height(4.dp))
                Text(fc.front, style = MaterialTheme.typography.titleSmall)
            }
        }
        items(matchingDocs, key = { "doc_${it.id}" }) { doc ->
            GlassCard {
                PillBadge("NCERT Note", MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(4.dp))
                Text(doc.title, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
