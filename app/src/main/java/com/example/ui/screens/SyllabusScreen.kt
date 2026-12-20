package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Circle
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.catalog.SyllabusCatalog
import com.example.data.model.AsyncState
import com.example.data.model.ChapterProgress
import com.example.data.model.NeetSubject
import com.example.ui.components.GlassCard
import com.example.ui.components.PillBadge
import com.example.ui.components.subjectColor
import com.example.ui.theme.NeetverseTheme

@Composable
fun SyllabusScreen(
    chaptersState: AsyncState<List<ChapterProgress>>,
    initialSubject: NeetSubject = NeetSubject.PHYSICS,
    onOpenChapter: (String) -> Unit,
) {
    var selectedSubject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var classFilter by remember { mutableStateOf("All") } // All, 11, 12

    val progressMap = remember(chaptersState) {
        (chaptersState as? AsyncState.Success)?.data.orEmpty().associateBy { it.chapterId }
    }
    val subjectChapters = remember(selectedSubject, classFilter) {
        SyllabusCatalog.chaptersFor(selectedSubject).filter {
            classFilter == "All" || it.classLevel == classFilter
        }
    }
    val totalSubj = SyllabusCatalog.chaptersFor(selectedSubject).size
    val doneSubj = SyllabusCatalog.chaptersFor(selectedSubject).count { progressMap[it.id]?.completed == true }
    val subjAccent = subjectColor(selectedSubject)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Complete NEET Syllabus", style = MaterialTheme.typography.headlineLarge)
            Text(
                "NCERT Class 11 & 12 • Track lectures, formulas, notes & revisions",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Subject Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NeetSubject.entries) { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { selectedSubject = subj },
                        label = { Text(subj.displayName) },
                        modifier = Modifier.testTag("syllabus_subject_${subj.name.lowercase()}"),
                    )
                }
            }
        }

        // Class Filter & Progress Bar
        item {
            GlassCard(borderColor = subjAccent.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(selectedSubject.displayName, style = MaterialTheme.typography.titleMedium, color = subjAccent)
                        Text(
                            "$doneSubj of $totalSubj chapters completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("All", "11", "12").forEach { cls ->
                            FilterChip(
                                selected = classFilter == cls,
                                onClick = { classFilter = cls },
                                label = { Text(if (cls == "All") "All" else "Class $cls") },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { if (totalSubj == 0) 0f else doneSubj.toFloat() / totalSubj.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = subjAccent,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }

        items(subjectChapters, key = { it.id }) { chapter ->
            val p = progressMap[chapter.id]
            val lecturesDone = p?.lecturesDone ?: 0
            val lecturesTotal = p?.lecturesTotal ?: chapter.defaultLectures
            val isCompleted = p?.completed == true
            val diff = p?.difficulty ?: chapter.defaultDifficulty
            val revStage = p?.revisionStage ?: 0

            GlassCard(
                onClick = { onOpenChapter(chapter.id) },
                modifier = Modifier.testTag("chapter_card_${chapter.id}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                        contentDescription = if (isCompleted) "Completed" else "Incomplete",
                        tint = if (isCompleted) NeetverseTheme.colors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(chapter.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Class ${chapter.classLevel} • ${chapter.unitName} • ${chapter.weightageLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PillBadge(
                        text = diff,
                        color = when (diff) {
                            "Easy" -> NeetverseTheme.colors.success
                            "Hard" -> MaterialTheme.colorScheme.error
                            else -> NeetverseTheme.colors.warning
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Lectures: $lecturesDone/$lecturesTotal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Revision Stage: $revStage/5",
                        style = MaterialTheme.typography.labelSmall,
                        color = subjAccent,
                    )
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (lecturesDone.toFloat() / lecturesTotal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = if (isCompleted) NeetverseTheme.colors.success else subjAccent,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

@Composable
fun ChapterDetailScreen(
    chapterId: String,
    existing: ChapterProgress?,
    onBack: () -> Unit,
    onSave: (
        completed: Boolean,
        lecturesDone: Int,
        lecturesTotal: Int,
        notes: String,
        revisionStage: Int,
        ncertChecks: List<Boolean>,
        difficulty: String,
    ) -> Unit,
    onStartChapterMock: (NeetSubject, String, String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val chapter = remember(chapterId) { SyllabusCatalog.findById(chapterId) } ?: return
    val accent = subjectColor(chapter.subject)

    var completed by remember(existing) { mutableStateOf(existing?.completed ?: false) }
    var lecturesDone by remember(existing) { mutableIntStateOf(existing?.lecturesDone ?: 0) }
    var lecturesTotal by remember(existing) { mutableIntStateOf(existing?.lecturesTotal ?: chapter.defaultLectures) }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var revisionStage by remember(existing) { mutableIntStateOf(existing?.revisionStage ?: 0) }
    var difficulty by remember(existing) { mutableStateOf(existing?.difficulty ?: chapter.defaultDifficulty) }
    val checks = remember(existing, chapter.id) {
        mutableStateListOf<Boolean>().apply {
            val saved = existing?.ncertChecks.orEmpty()
            chapter.ncertLines.indices.forEach { idx ->
                add(saved.getOrNull(idx) ?: false)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(chapter.title, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${chapter.subject.displayName} • Class ${chapter.classLevel} • ${chapter.weightageLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                    )
                }
            }
        }

        // Status, Lecture Tracker & Revision Stage
        item {
            GlassCard(borderColor = accent.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Chapter Completed", style = MaterialTheme.typography.titleMedium)
                    Checkbox(
                        checked = completed,
                        onCheckedChange = { completed = it },
                        modifier = Modifier.testTag("chapter_completed_checkbox"),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Lectures: $lecturesDone / $lecturesTotal", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (lecturesDone > 0) lecturesDone-- }) {
                            Icon(Icons.Filled.Remove, contentDescription = "Decrease lectures")
                        }
                        IconButton(onClick = { if (lecturesDone < lecturesTotal) lecturesDone++ }) {
                            Icon(Icons.Filled.Add, contentDescription = "Increase lectures")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Revision Stage: $revisionStage / 5", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = revisionStage.toFloat(),
                    onValueChange = { revisionStage = it.toInt() },
                    valueRange = 0f..5f,
                    steps = 4,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Easy", "Medium", "Hard").forEach { d ->
                        FilterChip(
                            selected = difficulty == d,
                            onClick = { difficulty = d },
                            label = { Text(d) },
                        )
                    }
                }
            }
        }

        // Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        onSave(completed, lecturesDone, lecturesTotal, notes, revisionStage, checks.toList(), difficulty)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_chapter_button"),
                ) {
                    Text("Save Progress")
                }
                OutlinedButton(
                    onClick = { onStartChapterMock(chapter.subject, chapter.id, chapter.title) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Chapter Test")
                }
            }
        }

        // Important NCERT Lines Checklist
        item {
            GlassCard {
                Text("Important NCERT Lines Checklist", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                chapter.ncertLines.forEachIndexed { idx, line ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = checks.getOrNull(idx) == true,
                            onCheckedChange = { checked ->
                                if (idx < checks.size) checks[idx] = checked
                            },
                        )
                        Text(line, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Formula Sheet & Diagram Notes
        item {
            GlassCard {
                Text("Formula & High-Yield Sheet", style = MaterialTheme.typography.titleMedium, color = accent)
                Spacer(Modifier.height(6.dp))
                chapter.formulas.forEach { f ->
                    Text(
                        "• $f",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 3.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("Important Diagrams", style = MaterialTheme.typography.titleSmall)
                chapter.diagramNotes.forEach { d ->
                    Text(
                        "• $d",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("PYQ Strategy Note", style = MaterialTheme.typography.titleSmall)
                Text(
                    chapter.pyqGuidance,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Personal Notes (Offline-synced via Firestore Cache)
        item {
            GlassCard {
                Text("Personal Notes (Synced Offline)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("Add shortcuts, traps, coaching tips...") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
