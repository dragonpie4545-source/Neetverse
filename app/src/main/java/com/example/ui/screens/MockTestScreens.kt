package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AsyncState
import com.example.data.model.MockAnalysisSummary
import com.example.data.model.MockAttempt
import com.example.data.model.MockTestConfig
import com.example.data.model.NeetSubject
import com.example.data.model.QuestionPaletteStatus
import com.example.ui.components.BarChartPoint
import com.example.ui.components.CircularProgressGauge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientAccentCard
import com.example.ui.components.InteractiveBarChart
import com.example.ui.components.PillBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatMiniTile
import com.example.ui.components.subjectColor
import com.example.ui.components.subjectColorByName
import com.example.ui.theme.NeetverseTheme
import com.example.viewmodel.ActiveMockExamState
import com.example.viewmodel.formatDurationHms

// ==================== 1. MOCK TEST LOBBY ====================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MockTestLobbyScreen(
    questionCountAvailable: Int,
    mockAttemptsAsync: AsyncState<List<MockAttempt>>,
    onBack: () -> Unit,
    onStartMock: (MockTestConfig) -> Unit,
) {
    BackHandler(onBack = onBack)
    var showCustomBuilder by remember { mutableStateOf(false) }
    val attempts = (mockAttemptsAsync as? AsyncState.Success)?.data.orEmpty()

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
                    Text("NEET Mock Test System", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Real exam UI • 180m timer • Negative marking • Full analysis",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Full-Length Mock Card
        item {
            GradientAccentCard {
                PillBadge(text = "RECOMMENDED EXAM MODE", color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(10.dp))
                Text("Full-Length NEET Mock Test", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Covers Physics, Chemistry, Botany & Zoology • 180-minute countdown timer • +4 Correct / -1 Incorrect / 0 Unattempted • Question Palette with Mark for Review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Available pool: $questionCountAvailable NCERT-based & AI practice questions",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeetverseTheme.colors.cyanGlow,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            onStartMock(
                                MockTestConfig(
                                    title = "Full NEET Mock (180m)",
                                    testType = "full",
                                    selectedSubjects = NeetSubject.entries,
                                    questionCount = questionCountAvailable.coerceAtMost(44),
                                    durationMinutes = 180,
                                    markCorrect = 4,
                                    markWrong = -1,
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_full_mock_button"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start 180m Exam")
                    }
                    OutlinedButton(
                        onClick = { showCustomBuilder = !showCustomBuilder },
                        modifier = Modifier.testTag("toggle_custom_mock_button"),
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Custom")
                    }
                }
            }
        }

        // Custom Test Builder
        if (showCustomBuilder) {
            item {
                CustomTestBuilderCard(
                    maxAvailable = questionCountAvailable.coerceAtLeast(1),
                    onLaunch = { config ->
                        showCustomBuilder = false
                        onStartMock(config)
                    },
                )
            }
        }

        // Subject-Wise Mock Cards
        item {
            SectionHeader(title = "Subject-Wise Tests", subtitle = "Targeted 45-minute drills")
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeetSubject.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { subj ->
                            val accent = subjectColor(subj)
                            GlassCard(
                                modifier = Modifier.weight(1f),
                                borderColor = accent.copy(alpha = 0.35f),
                                onClick = {
                                    onStartMock(
                                        MockTestConfig(
                                            title = "${subj.displayName} Drill Mock",
                                            testType = "subject",
                                            selectedSubjects = listOf(subj),
                                            questionCount = 12,
                                            durationMinutes = 45,
                                            markCorrect = 4,
                                            markWrong = -1,
                                        )
                                    )
                                },
                            ) {
                                Text(subj.displayName, style = MaterialTheme.typography.titleMedium, color = accent)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "45 min • +4/-1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent History
        item {
            SectionHeader(title = "Past Mock Attempts", subtitle = "Saved to your cloud analytics")
        }

        if (attempts.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No mock tests submitted yet",
                    message = "Start a Full NEET Mock or a quick Subject Drill to benchmark your score and accuracy.",
                )
            }
        } else {
            items(attempts, key = { it.id }) { a ->
                val attempted = a.correctCount + a.incorrectCount
                val acc = if (attempted == 0) 0 else (a.correctCount * 100) / attempted
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(a.testTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Correct: ${a.correctCount} • Wrong: ${a.incorrectCount} • Skip: ${a.unattemptedCount} • Acc: $acc%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (a.weakChapters.isNotEmpty()) {
                                Text(
                                    "Weak: ${a.weakChapters.take(2).joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeetverseTheme.colors.warning,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "${a.totalScore}/${a.maxScore}",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                formatDurationHms(a.totalTimeSpentSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomTestBuilderCard(
    maxAvailable: Int,
    onLaunch: (MockTestConfig) -> Unit,
) {
    val selectedSubjects = remember { mutableStateListOf(*NeetSubject.entries.toTypedArray()) }
    var qCount by remember { mutableIntStateOf(15.coerceAtMost(maxAvailable)) }
    var durationMin by remember { mutableIntStateOf(60) }
    var negativeMark by remember { mutableIntStateOf(-1) }

    GlassCard(borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)) {
        Text("Custom Test Builder", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(10.dp))
        Text("Subjects", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeetSubject.entries.forEach { subj ->
                val isSel = subj in selectedSubjects
                FilterChip(
                    selected = isSel,
                    onClick = {
                        if (isSel && selectedSubjects.size > 1) selectedSubjects.remove(subj)
                        else if (!isSel) selectedSubjects.add(subj)
                    },
                    label = { Text(subj.displayName) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Questions: $qCount", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = qCount.toFloat(),
            onValueChange = { qCount = it.toInt() },
            valueRange = 5f..maxAvailable.coerceAtLeast(5).toFloat(),
        )
        Text("Timer: $durationMin minutes", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = durationMin.toFloat(),
            onValueChange = { durationMin = it.toInt() },
            valueRange = 10f..180f,
        )
        Text("Marking Scheme (+4 correct)", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(-1 to "-1 Negative", -2 to "-2 Strict", 0 to "0 No Neg").forEach { (valNeg, label) ->
                FilterChip(
                    selected = negativeMark == valNeg,
                    onClick = { negativeMark = valNeg },
                    label = { Text(label) },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                onLaunch(
                    MockTestConfig(
                        title = "Custom Mock ($qCount Qs • ${durationMin}m)",
                        testType = "custom",
                        selectedSubjects = selectedSubjects.toList(),
                        questionCount = qCount,
                        durationMinutes = durationMin,
                        markCorrect = 4,
                        markWrong = negativeMark,
                    )
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Launch Custom Test")
        }
    }
}

// ==================== 2. REAL NEET EXAM INTERFACE ====================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MockExamScreen(
    exam: ActiveMockExamState,
    onSelectSubjectFilter: (NeetSubject?) -> Unit,
    onJumpToIndex: (Int) -> Unit,
    onSelectOption: (Int) -> Unit,
    onClearResponse: () -> Unit,
    onMarkReviewNext: () -> Unit,
    onSaveNext: () -> Unit,
    onRequestSubmitDialog: (Boolean) -> Unit,
    onConfirmSubmit: () -> Unit,
    onExitExam: () -> Unit,
) {
    var showPaletteSheet by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    BackHandler { showExitConfirm = true }

    val q = exam.questions.getOrNull(exam.currentIndex) ?: return
    val selectedOpt = exam.selectedAnswers[q.id]
    val statusCounts = remember(exam.paletteStatuses) {
        QuestionPaletteStatus.entries.associateWith { st ->
            exam.paletteStatuses.values.count { it == st }
        }
    }
    val timerColor = when {
        exam.remainingSeconds <= 300 -> MaterialTheme.colorScheme.error
        exam.remainingSeconds <= 900 -> NeetverseTheme.colors.warning
        else -> MaterialTheme.colorScheme.primary
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 780.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Exam Header with Countdown Timer
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                exam.config.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "+${exam.config.markCorrect} / ${exam.config.markWrong} / 0 • Q${exam.currentIndex + 1} of ${exam.questions.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = timerColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, timerColor.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.Timer, contentDescription = "Time left", tint = timerColor, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = formatDurationHms(exam.remainingSeconds),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = timerColor,
                                )
                            }
                        }
                        if (!isWide) {
                            IconButton(
                                onClick = { showPaletteSheet = true },
                                modifier = Modifier.testTag("open_question_palette_button"),
                            ) {
                                Icon(Icons.Filled.GridView, contentDescription = "Open question palette")
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    // Subject Filter Tabs
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = exam.selectedSubjectFilter == null,
                                onClick = { onSelectSubjectFilter(null) },
                                label = { Text("All (${exam.questions.size})") },
                            )
                        }
                        items(exam.config.selectedSubjects) { subj ->
                            val count = exam.questions.count { it.subject == subj }
                            if (count > 0) {
                                FilterChip(
                                    selected = exam.selectedSubjectFilter == subj,
                                    onClick = { onSelectSubjectFilter(subj) },
                                    label = { Text("${subj.shortCode} ($count)") },
                                )
                            }
                        }
                    }
                }
            }

            // Main Body (Question Area + Side Palette on Tablet/Wide)
            Row(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PillBadge(text = "Q${exam.currentIndex + 1}", color = MaterialTheme.colorScheme.primary)
                                PillBadge(text = q.subject.displayName, color = subjectColor(q.subject))
                                PillBadge(text = q.format.label, color = MaterialTheme.colorScheme.secondary)
                            }
                            Text(
                                "${exam.timePerQuestionSec[q.id] ?: 0}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        PillBadge(text = q.sourceBadge, color = NeetverseTheme.colors.cyanGlow)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = q.stem,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    q.options.forEachIndexed { idx, opt ->
                        val isSel = selectedOpt == idx
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clickable { onSelectOption(idx) }
                                .testTag("exam_option_$idx"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isSel) 2.dp else 1.dp,
                                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSel) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "${'A' + idx}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(opt, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Tip: Marking an answered question for review still counts toward final grading unless you clear it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Side Question Palette on Expanded Screens
                if (isWide) {
                    Surface(
                        modifier = Modifier
                            .width(290.dp)
                            .fillMaxHeight(),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        QuestionPaletteContent(
                            exam = exam,
                            statusCounts = statusCounts,
                            onJumpToIndex = onJumpToIndex,
                            onSubmitClick = { onRequestSubmitDialog(true) },
                        )
                    }
                }
            }

            // Bottom Action Bar (Clear | Mark Review | Save & Next | Submit)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onClearResponse,
                        enabled = selectedOpt != null,
                        modifier = Modifier.testTag("exam_clear_button"),
                    ) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = onMarkReviewNext,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("exam_mark_review_button"),
                    ) {
                        Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(4.dp))
                        Text("Review", maxLines = 1)
                    }
                    Button(
                        onClick = onSaveNext,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("exam_save_next_button"),
                    ) {
                        Text(
                            if (exam.currentIndex == exam.questions.lastIndex) "Save" else "Save & Next",
                            maxLines = 1,
                        )
                    }
                    Button(
                        onClick = { onRequestSubmitDialog(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeetverseTheme.colors.success),
                        modifier = Modifier.testTag("exam_submit_button"),
                    ) {
                        Text("Submit", maxLines = 1, color = Color.White)
                    }
                }
            }
        }
    }

    if (showPaletteSheet) {
        ModalBottomSheet(onDismissRequest = { showPaletteSheet = false }) {
            QuestionPaletteContent(
                exam = exam,
                statusCounts = statusCounts,
                onJumpToIndex = { idx ->
                    onJumpToIndex(idx)
                    showPaletteSheet = false
                },
                onSubmitClick = {
                    showPaletteSheet = false
                    onRequestSubmitDialog(true)
                },
            )
        }
    }

    if (exam.showSubmitDialog) {
        val ans = exam.selectedAnswers.size
        val marked = exam.paletteStatuses.values.count {
            it == QuestionPaletteStatus.MARKED || it == QuestionPaletteStatus.ANSWERED_MARKED
        }
        val unans = exam.questions.size - ans
        AlertDialog(
            onDismissRequest = { onRequestSubmitDialog(false) },
            title = { Text("Submit Mock Test?") },
            text = {
                Text("Answered: $ans\nUnanswered: $unans\nMarked for Review: $marked\nTime left: ${formatDurationHms(exam.remainingSeconds)}\n\nMarking: +${exam.config.markCorrect} / ${exam.config.markWrong} / 0")
            },
            confirmButton = {
                Button(onClick = onConfirmSubmit, modifier = Modifier.testTag("confirm_submit_mock_button")) {
                    Text("Submit Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { onRequestSubmitDialog(false) }) { Text("Resume Exam") }
            },
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Exit Exam?") },
            text = { Text("Leaving now will discard this active attempt. Submit instead if you want your score saved.") },
            confirmButton = {
                TextButton(onClick = { showExitConfirm = false; onExitExam() }) { Text("Discard & Exit", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("Stay") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionPaletteContent(
    exam: ActiveMockExamState,
    statusCounts: Map<QuestionPaletteStatus, Int>,
    onJumpToIndex: (Int) -> Unit,
    onSubmitClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Question Palette", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        // Legend
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LegendDot("Answered (${statusCounts[QuestionPaletteStatus.ANSWERED] ?: 0})", NeetverseTheme.colors.success)
            LegendDot("Not Ans (${statusCounts[QuestionPaletteStatus.NOT_ANSWERED] ?: 0})", MaterialTheme.colorScheme.error)
            LegendDot("Review (${statusCounts[QuestionPaletteStatus.MARKED] ?: 0})", MaterialTheme.colorScheme.secondary)
            LegendDot("Ans+Rev (${statusCounts[QuestionPaletteStatus.ANSWERED_MARKED] ?: 0})", NeetverseTheme.colors.warning)
            LegendDot("Unvisited (${statusCounts[QuestionPaletteStatus.NOT_VISITED] ?: 0})", MaterialTheme.colorScheme.outline)
        }
        Spacer(Modifier.height(14.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            exam.questions.forEachIndexed { idx, q ->
                val st = exam.paletteStatuses[q.id] ?: QuestionPaletteStatus.NOT_VISITED
                val bg = when (st) {
                    QuestionPaletteStatus.ANSWERED -> NeetverseTheme.colors.success
                    QuestionPaletteStatus.NOT_ANSWERED -> MaterialTheme.colorScheme.error
                    QuestionPaletteStatus.MARKED -> MaterialTheme.colorScheme.secondary
                    QuestionPaletteStatus.ANSWERED_MARKED -> NeetverseTheme.colors.warning
                    QuestionPaletteStatus.NOT_VISITED -> MaterialTheme.colorScheme.surfaceVariant
                }
                val isCurrent = idx == exam.currentIndex
                val txtColor = if (st == QuestionPaletteStatus.NOT_VISITED) MaterialTheme.colorScheme.onSurface else Color.White

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .border(
                            width = if (isCurrent) 2.5.dp else 0.dp,
                            color = if (isCurrent) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable { onJumpToIndex(idx) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${idx + 1}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = txtColor,
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(onClick = onSubmitClick, modifier = Modifier.fillMaxWidth()) {
            Text("Finish & Submit Test")
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ==================== 3. POST-TEST PERFORMANCE ANALYSIS DASHBOARD ====================
@Composable
fun MockAnalysisScreen(
    summary: MockAnalysisSummary,
    saveStatusMessage: String?,
    onBackToLobby: () -> Unit,
    onPushMistakes: () -> Unit,
    onAskAiAnalyze: (MockAnalysisSummary) -> Unit,
) {
    BackHandler(onBack = onBackToLobby)
    var showSolutions by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackToLobby) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Performance Analysis", style = MaterialTheme.typography.headlineMedium)
                    Text(summary.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Hero Score Summary Card
        item {
            GradientAccentCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        PillBadge(
                            text = "MARKING +${summary.markCorrect} / ${summary.markWrong}",
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${summary.totalScore} / ${summary.maxScore}",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Time: ${formatDurationHms(summary.totalTimeSpentSeconds)} • Avg ${summary.avgSecondsPerQuestion}s / Q",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        saveStatusMessage?.let {
                            Spacer(Modifier.height(4.dp))
                            Text(it, style = MaterialTheme.typography.labelSmall, color = NeetverseTheme.colors.success)
                        }
                    }
                    CircularProgressGauge(
                        progress = summary.accuracyPercent / 100f,
                        centerText = "${summary.accuracyPercent}%",
                        subtitle = "Accuracy",
                        sizeDp = 104.dp,
                    )
                }
            }
        }

        // Correct / Incorrect / Unattempted Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMiniTile("Correct", "${summary.correctCount}", NeetverseTheme.colors.success, Icons.Filled.CheckCircle, Modifier.weight(1f))
                StatMiniTile("Wrong", "${summary.incorrectCount}", MaterialTheme.colorScheme.error, Icons.Filled.Clear, Modifier.weight(1f))
                StatMiniTile("Skipped", "${summary.unattemptedCount}", MaterialTheme.colorScheme.onSurfaceVariant, Icons.Filled.Flag, Modifier.weight(1f))
            }
        }

        // Subject-Wise Accuracy Bar Chart
        item {
            val points = summary.subjectBreakdowns.map { b ->
                BarChartPoint(
                    label = b.subject.take(4),
                    value = b.accuracyPercent.toFloat(),
                    color = subjectColorByName(b.subject),
                    valueText = "${b.accuracyPercent}%",
                )
            }
            GlassCard {
                Text("Subject-Wise Accuracy", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                InteractiveBarChart(points = points, height = 140.dp)
                Spacer(Modifier.height(10.dp))
                summary.subjectBreakdowns.forEach { b ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(b.subject, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${b.score}/${b.maxScore}  (C:${b.correct} W:${b.incorrect} S:${b.unattempted})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Weak Chapters & Improvement Suggestions
        item {
            GlassCard(borderColor = NeetverseTheme.colors.warning.copy(alpha = 0.4f)) {
                Text("Weak Chapters & Suggestions", style = MaterialTheme.typography.titleMedium, color = NeetverseTheme.colors.warning)
                Spacer(Modifier.height(6.dp))
                if (summary.weakChapters.isNotEmpty()) {
                    Text(
                        "Needs revision: ${summary.weakChapters.joinToString(" • ")}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                summary.suggestions.forEach { tip ->
                    Text("• $tip", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (summary.wrongQuestionIds.isNotEmpty()) {
                        OutlinedButton(onClick = onPushMistakes, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Mistakes", maxLines = 1)
                        }
                    }
                    Button(onClick = { onAskAiAnalyze(summary) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI Analysis", maxLines = 1)
                    }
                }
            }
        }

        // Solution Review Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Answer Key & Solutions", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { showSolutions = !showSolutions }) {
                    Text(if (showSolutions) "Hide" else "Show")
                }
            }
        }

        if (showSolutions) {
            items(summary.questions, key = { it.id }) { q ->
                val chosen = summary.selectedAnswers[q.id]
                val isCorrect = chosen == q.correctIndex
                val statusLabel = when {
                    chosen == null -> "Skipped (0)"
                    isCorrect -> "Correct (+${summary.markCorrect})"
                    else -> "Incorrect (${summary.markWrong})"
                }
                val statusColor = when {
                    chosen == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    isCorrect -> NeetverseTheme.colors.success
                    else -> MaterialTheme.colorScheme.error
                }
                GlassCard(borderColor = statusColor.copy(alpha = 0.3f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        PillBadge(text = statusLabel, color = statusColor)
                        Text(
                            "${summary.timePerQuestionSec[q.id] ?: 0}s spent",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(q.stem, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    if (chosen != null) {
                        Text(
                            "Your answer: ${'A' + chosen}. ${q.options.getOrNull(chosen).orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor,
                        )
                    }
                    Text(
                        "Correct: ${'A' + q.correctIndex}. ${q.options[q.correctIndex]}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeetverseTheme.colors.success,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(q.solution, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
