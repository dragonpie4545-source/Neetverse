package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AsyncState
import com.example.data.model.MockAttempt
import com.example.data.model.NeetSubject
import com.example.data.model.QuestionFormat
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientAccentCard
import com.example.ui.components.PillBadge
import com.example.ui.components.subjectColor
import com.example.ui.theme.NeetverseTheme

@Composable
fun PracticeScreen(
    allQuestions: List<QuestionItem>,
    questionStatesAsync: AsyncState<List<QuestionState>>,
    mockAttemptsAsync: AsyncState<List<MockAttempt>>,
    onBookmarkToggle: (QuestionItem, Boolean) -> Unit,
    onAttemptQuestion: (QuestionItem, Boolean) -> Unit,
    onResolveMistake: (QuestionState) -> Unit,
    onOpenMockLobby: () -> Unit,
    onAskAiExplain: (QuestionItem, Int?) -> Unit,
) {
    var modeTab by remember { mutableStateOf("Bank") } // Bank | Saved | Mistakes | History
    var subjectFilter by remember { mutableStateOf<NeetSubject?>(null) }
    var chapterFilterId by remember { mutableStateOf<String?>(null) }
    var sourceFilter by remember { mutableStateOf("All") } // All | PYQ | NCERT | Concept | AI
    var formatFilter by remember { mutableStateOf<QuestionFormat?>(null) }
    var diffFilter by remember { mutableStateOf("All") }
    var negativeMarkingOn by remember { mutableStateOf(true) } // +4 / -1 vs +4 / 0
    val selectedOptionMap = remember { mutableStateMapOf<String, Int>() }
    var shuffleSeed by remember { mutableIntStateOf(0) }

    val stateMap = remember(questionStatesAsync) {
        (questionStatesAsync as? AsyncState.Success)?.data.orEmpty().associateBy { it.questionId }
    }
    val mockCount = (mockAttemptsAsync as? AsyncState.Success)?.data.orEmpty().size

    val pyqCount = remember(allQuestions) {
        allQuestions.count { it.sourceBadge.startsWith("Verified PYQ", ignoreCase = true) }
    }
    val aiCount = remember(allQuestions) {
        allQuestions.count { it.sourceBadge.contains("AI-Generated", ignoreCase = true) }
    }

    // Available chapter chips dynamically derived from the selected subject
    val availableChapters = remember(allQuestions, subjectFilter) {
        allQuestions
            .filter { subjectFilter == null || it.subject == subjectFilter }
            .distinctBy { it.chapterId }
            .map { it.chapterId to it.chapterTitle }
            .sortedBy { it.second }
    }

    // Persisted Firestore practice accuracy & totals
    val attemptedStates = remember(stateMap) { stateMap.values.filter { it.attemptCount > 0 } }
    val totalAttemptedCount = attemptedStates.size
    val totalCorrectLast = attemptedStates.count { it.lastAttemptCorrect }
    val totalIncorrectLast = totalAttemptedCount - totalCorrectLast
    val overallAccuracyPct = if (totalAttemptedCount == 0) 0 else (totalCorrectLast * 100) / totalAttemptedCount

    // Live session scoring (respects negative marking toggle)
    val sessionCorrect = remember(selectedOptionMap.toMap(), allQuestions) {
        selectedOptionMap.entries.count { (id, chosen) ->
            allQuestions.firstOrNull { it.id == id }?.correctIndex == chosen
        }
    }
    val sessionIncorrect = selectedOptionMap.size - sessionCorrect
    val sessionScore = if (negativeMarkingOn) {
        (sessionCorrect * 4) - sessionIncorrect
    } else {
        sessionCorrect * 4
    }

    val filtered = remember(
        allQuestions, subjectFilter, chapterFilterId, sourceFilter, formatFilter, diffFilter, modeTab, stateMap, shuffleSeed
    ) {
        val base = allQuestions.filter { q ->
            val st = stateMap[q.id]
            val tabOk = when (modeTab) {
                "Saved" -> st?.bookmarked == true
                "Mistakes" -> st?.inMistakeNotebook == true
                "History" -> (st?.attemptCount ?: 0) > 0
                else -> true
            }
            val subjOk = subjectFilter == null || q.subject == subjectFilter
            val chapOk = chapterFilterId == null || q.chapterId == chapterFilterId
            val srcOk = when (sourceFilter) {
                "PYQ" -> q.sourceBadge.startsWith("Verified PYQ", ignoreCase = true)
                "NCERT" -> q.sourceBadge.contains("NCERT-Based", ignoreCase = true)
                "Concept" -> q.sourceBadge.contains("Concept Check", ignoreCase = true)
                "AI" -> q.sourceBadge.contains("AI-Generated", ignoreCase = true)
                else -> true
            }
            val fmtOk = formatFilter == null || q.format == formatFilter
            val diffOk = diffFilter == "All" || q.difficulty.equals(diffFilter, ignoreCase = true)
            tabOk && subjOk && chapOk && srcOk && fmtOk && diffOk
        }
        val ordered = if (modeTab == "History") {
            base.sortedByDescending { stateMap[it.id]?.attemptCount ?: 0 }
        } else {
            base
        }
        if (shuffleSeed > 0) ordered.shuffled() else ordered
    }

    val savedCount = stateMap.values.count { it.bookmarked }
    val mistakeCount = stateMap.values.count { it.inMistakeNotebook }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Question Bank", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "${allQuestions.size} questions • $pyqCount verified PYQs • $aiCount AI-generated",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { shuffleSeed++ },
                    modifier = Modifier.testTag("practice_shuffle_button"),
                ) {
                    Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle practice order")
                }
            }
        }

        // Mock Test Banner
        item {
            GradientAccentCard(onClick = onOpenMockLobby, modifier = Modifier.testTag("practice_mock_lobby_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("NEET Mock Test Centre", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "180-min real exam interface, palette, negative marking • $mockCount taken",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onOpenMockLobby, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mocks")
                    }
                }
            }
        }

        // Live Score, Negative Marking & Accuracy Card
        item {
            GlassCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Accuracy & Scoring", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (negativeMarkingOn) "Exam mode: +4 correct, −1 wrong"
                            else "Study mode: +4 correct, 0 wrong",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "−1",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (negativeMarkingOn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = negativeMarkingOn,
                            onCheckedChange = { negativeMarkingOn = it },
                            modifier = Modifier.testTag("practice_negative_marking_switch"),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PracticeMetricBox(
                        label = "Session",
                        value = if (sessionScore >= 0) "+$sessionScore" else "$sessionScore",
                        sub = "${sessionCorrect}✓ ${sessionIncorrect}✗",
                        color = if (sessionScore >= 0) NeetverseTheme.colors.success else MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    PracticeMetricBox(
                        label = "Accuracy",
                        value = "$overallAccuracyPct%",
                        sub = "$totalCorrectLast/$totalAttemptedCount saved",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    PracticeMetricBox(
                        label = "Mistakes",
                        value = "$mistakeCount",
                        sub = "$savedCount saved",
                        color = if (mistakeCount > 0) NeetverseTheme.colors.warning else NeetverseTheme.colors.success,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                // Subject-wise accuracy bars from persisted attempts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NeetSubject.entries.forEach { subj ->
                        val sItems = attemptedStates.filter { it.subject == subj.displayName }
                        val sDone = sItems.size
                        val sCorrect = sItems.count { it.lastAttemptCorrect }
                        val sRatio = if (sDone == 0) 0f else sCorrect.toFloat() / sDone.toFloat()
                        val sColor = subjectColor(subj)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(subj.shortCode, style = MaterialTheme.typography.labelSmall, color = sColor)
                                Text(
                                    if (sDone == 0) "—" else "${(sRatio * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { sRatio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = sColor,
                                trackColor = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                }
            }
        }

        // Mode Tabs (Bank / Saved / Mistakes / History)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = modeTab == "Bank",
                        onClick = { modeTab = "Bank" },
                        label = { Text("All (${allQuestions.size})") },
                        modifier = Modifier.testTag("practice_tab_all"),
                    )
                }
                item {
                    FilterChip(
                        selected = modeTab == "Saved",
                        onClick = { modeTab = "Saved" },
                        label = { Text("Saved ($savedCount)") },
                        modifier = Modifier.testTag("practice_tab_saved"),
                    )
                }
                item {
                    FilterChip(
                        selected = modeTab == "Mistakes",
                        onClick = { modeTab = "Mistakes" },
                        label = { Text("Mistakes ($mistakeCount)") },
                        modifier = Modifier.testTag("practice_tab_mistakes"),
                    )
                }
                item {
                    FilterChip(
                        selected = modeTab == "History",
                        onClick = { modeTab = "History" },
                        label = { Text("History ($totalAttemptedCount)") },
                        leadingIcon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("practice_tab_history"),
                    )
                }
            }
        }

        // Filters: Subject, Source, Chapter, Difficulty, Format
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = subjectFilter == null,
                            onClick = {
                                subjectFilter = null
                                chapterFilterId = null
                            },
                            label = { Text("All Subjects") },
                        )
                    }
                    items(NeetSubject.entries) { subj ->
                        FilterChip(
                            selected = subjectFilter == subj,
                            onClick = {
                                subjectFilter = if (subjectFilter == subj) null else subj
                                chapterFilterId = null
                            },
                            label = { Text(subj.displayName) },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val sources = listOf(
                        "All" to "All Sources",
                        "PYQ" to "Verified PYQ ($pyqCount)",
                        "NCERT" to "NCERT-Based",
                        "Concept" to "Concept Check",
                        "AI" to "AI-Generated ($aiCount)",
                    )
                    items(sources) { (key, label) ->
                        FilterChip(
                            selected = sourceFilter == key,
                            onClick = { sourceFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("practice_source_${key.lowercase()}"),
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = chapterFilterId == null,
                            onClick = { chapterFilterId = null },
                            label = { Text("All Chapters") },
                        )
                    }
                    items(availableChapters) { (chId, chTitle) ->
                        FilterChip(
                            selected = chapterFilterId == chId,
                            onClick = { chapterFilterId = if (chapterFilterId == chId) null else chId },
                            label = {
                                Text(
                                    text = chTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Easy", "Medium", "Hard")) { diff ->
                        FilterChip(
                            selected = diffFilter == diff,
                            onClick = { diffFilter = if (diffFilter == diff) "All" else diff },
                            label = { Text(diff) },
                        )
                    }
                    items(QuestionFormat.entries) { fmt ->
                        FilterChip(
                            selected = formatFilter == fmt,
                            onClick = { formatFilter = if (formatFilter == fmt) null else fmt },
                            label = { Text(fmt.label) },
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No matching questions",
                    message = when (modeTab) {
                        "Mistakes" -> "Great job! Your Mistake Notebook is clear for this filter."
                        "History" -> "No practice history yet. Answer questions in the Bank to track accuracy here."
                        "Saved" -> "Bookmark important PYQs or tricky concepts to revise them quickly here."
                        else -> "Try adjusting subject, source, chapter, or difficulty filters."
                    },
                    actionLabel = "Reset Filters",
                    onAction = {
                        modeTab = "Bank"
                        subjectFilter = null
                        chapterFilterId = null
                        sourceFilter = "All"
                        formatFilter = null
                        diffFilter = "All"
                    },
                )
            }
        } else {
            items(filtered, key = { it.id }) { q ->
                val qState = stateMap[q.id]
                val bookmarked = qState?.bookmarked == true
                val chosen = selectedOptionMap[q.id]
                val accent = subjectColor(q.subject)
                val isPyq = q.sourceBadge.startsWith("Verified PYQ", ignoreCase = true)
                val isAi = q.sourceBadge.contains("AI-Generated", ignoreCase = true)
                val sourceColor = when {
                    isPyq -> NeetverseTheme.colors.success
                    isAi -> MaterialTheme.colorScheme.secondary
                    else -> NeetverseTheme.colors.cyanGlow
                }
                val sourceIcon = when {
                    isPyq -> Icons.Filled.Verified
                    isAi -> Icons.Filled.AutoAwesome
                    else -> null
                }

                GlassCard(
                    borderColor = if (isPyq) NeetverseTheme.colors.success.copy(alpha = 0.28f) else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            PillBadge(text = q.subject.shortCode, color = accent)
                            PillBadge(text = q.format.label, color = MaterialTheme.colorScheme.secondary)
                            PillBadge(text = q.difficulty, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onBookmarkToggle(q, bookmarked) }) {
                            Icon(
                                imageVector = if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (bookmarked) "Remove bookmark" else "Bookmark question",
                                tint = if (bookmarked) NeetverseTheme.colors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PillBadge(text = q.sourceBadge, color = sourceColor, icon = sourceIcon)
                        if (qState != null && qState.attemptCount > 0) {
                            Text(
                                text = "${qState.attemptCount}x • ${if (qState.lastAttemptCorrect) "Last: ✓" else "Last: ✗"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (qState.lastAttemptCorrect) NeetverseTheme.colors.success else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = q.chapterTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(q.stem, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(10.dp))

                    q.options.forEachIndexed { idx, opt ->
                        val isSelected = chosen == idx
                        val isCorrect = idx == q.correctIndex
                        val borderColor = when {
                            chosen == null -> MaterialTheme.colorScheme.outline
                            isCorrect -> NeetverseTheme.colors.success
                            isSelected && !isCorrect -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                        val fillColor = when {
                            chosen == null -> MaterialTheme.colorScheme.surface
                            isCorrect -> NeetverseTheme.colors.successContainer.copy(alpha = 0.7f)
                            isSelected && !isCorrect -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            else -> MaterialTheme.colorScheme.surface
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable(enabled = chosen == null) {
                                    selectedOptionMap[q.id] = idx
                                    onAttemptQuestion(q, idx == q.correctIndex)
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = fillColor,
                            border = BorderStroke(1.dp, borderColor),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${'A' + idx}.",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (chosen != null && isCorrect) NeetverseTheme.colors.success else MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(opt, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    if (chosen != null) {
                        Spacer(Modifier.height(8.dp))
                        val isRight = chosen == q.correctIndex
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = if (isRight) "Correct! (+4 marks • +10 XP)"
                                    else if (negativeMarkingOn) "Incorrect (−1 mark) — added to Mistake Notebook"
                                    else "Incorrect (0 penalty in Study Mode) — added to Mistake Notebook",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isRight) NeetverseTheme.colors.success else MaterialTheme.colorScheme.error,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(q.solution, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(4.dp))
                                Text("Ref: ${q.ncertRef}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                OutlinedButton(onClick = { onAskAiExplain(q, chosen) }) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("AI Explain")
                                }
                            }
                            item {
                                OutlinedButton(onClick = { selectedOptionMap.remove(q.id) }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                            if (modeTab == "Mistakes" && qState != null) {
                                item {
                                    OutlinedButton(onClick = { onResolveMistake(qState) }) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Resolved")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticeMetricBox(
    label: String,
    value: String,
    sub: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
