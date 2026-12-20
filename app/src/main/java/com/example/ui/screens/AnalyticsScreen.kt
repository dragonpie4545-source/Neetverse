package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.catalog.SyllabusCatalog
import com.example.data.model.AsyncState
import com.example.data.model.ChapterProgress
import com.example.data.model.MockAttempt
import com.example.data.model.NeetSubject
import com.example.data.model.QuestionState
import com.example.data.model.StudySession
import com.example.ui.components.BarChartPoint
import com.example.ui.components.CircularProgressGauge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.InteractiveBarChart
import com.example.ui.components.ScoreTrendLineChart
import com.example.ui.components.StatMiniTile
import com.example.ui.components.subjectColor
import com.example.ui.theme.NeetverseTheme
import com.example.viewmodel.offsetDateKey

@Composable
fun AnalyticsScreen(
    chaptersState: AsyncState<List<ChapterProgress>>,
    sessionsState: AsyncState<List<StudySession>>,
    mockAttemptsState: AsyncState<List<MockAttempt>>,
    questionStatesState: AsyncState<List<QuestionState>>,
    onExportReport: () -> Unit,
) {
    var rangeMode by remember { mutableStateOf("Weekly") } // Daily | Weekly | Monthly

    val chapters = (chaptersState as? AsyncState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? AsyncState.Success)?.data.orEmpty()
    val mocks = (mockAttemptsState as? AsyncState.Success)?.data.orEmpty()
    val qStates = (questionStatesState as? AsyncState.Success)?.data.orEmpty()

    val totalCatalog = SyllabusCatalog.allChapters.size
    val completedCh = chapters.count { it.completed }
    val totalStudyHrs = sessions.sumOf { it.durationSeconds } / 3600.0
    val totalCorrect = mocks.sumOf { it.correctCount }
    val totalIncorrect = mocks.sumOf { it.incorrectCount }
    val overallAcc = if (totalCorrect + totalIncorrect == 0) 0 else (totalCorrect * 100) / (totalCorrect + totalIncorrect)
    val avgSecPerQ = remember(mocks) {
        val totalQs = mocks.sumOf { it.correctCount + it.incorrectCount + it.unattemptedCount }
        val totalSec = mocks.sumOf { it.totalTimeSpentSeconds }
        if (totalQs == 0) 0 else totalSec / totalQs
    }

    val physicsColor = NeetverseTheme.colors.physics
    val chemistryColor = NeetverseTheme.colors.chemistry
    val subjectColorMap = NeetSubject.entries.associateWith { subjectColor(it) }

    val studyPoints = remember(sessions, rangeMode, physicsColor, chemistryColor, subjectColorMap) {
        when (rangeMode) {
            "Daily" -> NeetSubject.entries.map { subj ->
                val hrs = sessions.filter { it.subject == subj.displayName && it.dateKey == offsetDateKey(0) }
                    .sumOf { it.durationSeconds } / 3600f
                BarChartPoint(subj.shortCode, hrs, subjectColorMap.getValue(subj), "${"%.1f".format(hrs)}h")
            }
            "Monthly" -> (3 downTo 0).map { weekOffset ->
                val keys = ((weekOffset * 7 + 6) downTo (weekOffset * 7)).map { offsetDateKey(-it) }.toSet()
                val hrs = sessions.filter { it.dateKey in keys }.sumOf { it.durationSeconds } / 3600f
                BarChartPoint("W${4 - weekOffset}", hrs, physicsColor, "${"%.1f".format(hrs)}h")
            }
            else -> (6 downTo 0).map { daysAgo ->
                val key = offsetDateKey(-daysAgo)
                val hrs = sessions.filter { it.dateKey == key }.sumOf { it.durationSeconds } / 3600f
                BarChartPoint(key.takeLast(2), hrs, chemistryColor, if (hrs > 0f) "${"%.1f".format(hrs)}" else "0")
            }
        }
    }

    val mockTrend = remember(mocks) {
        mocks.take(8).reversed().mapIndexed { idx, m ->
            val pct = if (m.maxScore == 0) 0f else (m.totalScore.coerceAtLeast(0) * 100f) / m.maxScore
            "M${idx + 1}" to pct
        }
    }

    val subjectCompletionPoints = remember(chapters, subjectColorMap) {
        NeetSubject.entries.map { subj ->
            val total = SyllabusCatalog.chaptersFor(subj).size.coerceAtLeast(1)
            val done = chapters.count { it.subject == subj.displayName && it.completed }
            val pct = (done * 100f) / total
            BarChartPoint(subj.shortCode, pct, subjectColorMap.getValue(subj), "${pct.toInt()}%")
        }
    }

    val weakChapters = remember(mocks, qStates) {
        val fromMocks = mocks.flatMap { it.weakChapters }
        val fromMistakes = qStates.filter { it.inMistakeNotebook }.mapNotNull { SyllabusCatalog.findById(it.chapterId)?.title }
        (fromMocks + fromMistakes).groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Performance Analytics", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Live data strictly from your logged sessions & attempts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onExportReport,
                    modifier = Modifier.testTag("export_analytics_button"),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = "Export performance report", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMiniTile("Study Hrs", "${"%.1f".format(totalStudyHrs)}h", MaterialTheme.colorScheme.primary, Icons.Filled.Timer, Modifier.weight(1f))
                StatMiniTile("Accuracy", "$overallAcc%", NeetverseTheme.colors.success, Icons.Filled.CheckCircle, Modifier.weight(1f))
                StatMiniTile("Avg Speed", "${avgSecPerQ}s/Q", MaterialTheme.colorScheme.secondary, Icons.Filled.Speed, Modifier.weight(1f))
            }
        }

        // Study Hours Chart
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Study Hours", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Daily", "Weekly", "Monthly").forEach { mode ->
                            FilterChip(selected = rangeMode == mode, onClick = { rangeMode = mode }, label = { Text(mode) })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                InteractiveBarChart(points = studyPoints, height = 148.dp)
            }
        }

        // Mock Score Trend
        item {
            GlassCard {
                Text("Mock Test Score Trend", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                if (mockTrend.isEmpty()) {
                    EmptyStateCard(
                        title = "No mock trend yet",
                        message = "Complete your first mock test to unlock real score progression tracking.",
                        icon = Icons.Filled.Assessment,
                    )
                } else {
                    ScoreTrendLineChart(scores = mockTrend, height = 148.dp)
                }
            }
        }

        // Chapter Completion Gauge + Subject Breakdown
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Syllabus Completion", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "$completedCh / $totalCatalog chapters finished",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    CircularProgressGauge(
                        progress = if (totalCatalog == 0) 0f else completedCh.toFloat() / totalCatalog.toFloat(),
                        centerText = "${if (totalCatalog == 0) 0 else (completedCh * 100) / totalCatalog}%",
                        subtitle = "Done",
                        sizeDp = 84.dp,
                        strokeWidth = 8.dp,
                    )
                }
                Spacer(Modifier.height(12.dp))
                InteractiveBarChart(points = subjectCompletionPoints, height = 132.dp)
            }
        }

        // Weakness Analysis
        item {
            GlassCard(borderColor = NeetverseTheme.colors.warning.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = NeetverseTheme.colors.warning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Weak Chapters to Prioritize", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                if (weakChapters.isEmpty()) {
                    Text(
                        "No weak-chapter flags yet. Mistakes from practice and mock tests automatically appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    weakChapters.forEach { (title, hits) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(
                                "$hits error(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}
