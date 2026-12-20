package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.catalog.QuestionBankCatalog
import com.example.data.catalog.SyllabusCatalog
import com.example.data.model.AsyncState
import com.example.data.model.BacklogItem
import com.example.data.model.ChapterProgress
import com.example.data.model.MockAttempt
import com.example.data.model.NeetSubject
import com.example.data.model.PlannerTask
import com.example.data.model.QuestionState
import com.example.data.model.StudySession
import com.example.data.model.SubRoute
import com.example.data.model.SubscriptionEntitlements
import com.example.data.model.UserProfile
import com.example.ui.components.CircularProgressGauge
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientAccentCard
import com.example.ui.components.PillBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatMiniTile
import com.example.ui.components.subjectColor
import com.example.ui.theme.NeetverseTheme
import com.example.viewmodel.daysUntilNextNeet
import com.example.viewmodel.todayDateKey
import java.util.Calendar

@Composable
fun HomeScreen(
    profileState: AsyncState<UserProfile?>,
    chaptersState: AsyncState<List<ChapterProgress>>,
    sessionsState: AsyncState<List<StudySession>>,
    mockAttemptsState: AsyncState<List<MockAttempt>>,
    plannerTasksState: AsyncState<List<PlannerTask>>,
    backlogsState: AsyncState<List<BacklogItem>>,
    questionStatesState: AsyncState<List<QuestionState>>,
    entitlements: SubscriptionEntitlements = SubscriptionEntitlements(),
    onNavigateSubRoute: (SubRoute) -> Unit,
    onJumpToAiTutor: () -> Unit,
    onJumpToSyllabus: (NeetSubject) -> Unit,
    onJumpToAnalytics: () -> Unit,
    onJumpToPractice: () -> Unit,
) {
    val profile = (profileState as? AsyncState.Success)?.data
    val chapters = (chaptersState as? AsyncState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? AsyncState.Success)?.data.orEmpty()
    val mocks = (mockAttemptsState as? AsyncState.Success)?.data.orEmpty()
    val tasks = (plannerTasksState as? AsyncState.Success)?.data.orEmpty()
    val backlogs = (backlogsState as? AsyncState.Success)?.data.orEmpty()
    val qStates = (questionStatesState as? AsyncState.Success)?.data.orEmpty()
    val qAttempted = qStates.count { it.attemptCount > 0 }
    val qCorrect = qStates.count { it.attemptCount > 0 && it.lastAttemptCorrect }
    val qAccuracy = if (qAttempted == 0) 0 else (qCorrect * 100) / qAttempted
    val qMistakes = qStates.count { it.inMistakeNotebook }

    val todayKey = remember { todayDateKey() }
    val todayMinutes = remember(sessions, todayKey) {
        sessions.filter { it.dateKey == todayKey }.sumOf { it.durationSeconds } / 60
    }
    val totalHours = remember(sessions) { sessions.sumOf { it.durationSeconds } / 3600.0 }
    val dailyGoalMin = ((profile?.dailyGoalHours ?: 8.0) * 60).toInt().coerceAtLeast(60)
    val completedChapters = chapters.count { it.completed }
    val totalCatalogChapters = SyllabusCatalog.allChapters.size
    val overallPct = if (totalCatalogChapters == 0) 0 else (completedChapters * 100) / totalCatalogChapters
    val todayTasks = tasks.filter { it.dateKey == todayKey }
    val doneTodayTasks = todayTasks.count { it.status == "done" }
    val pendingBacklogs = backlogs.count { !it.done }
    val targetYear = profile?.targetYear ?: 2027
    val daysLeft = remember(targetYear) { daysUntilNextNeet(targetYear) }
    val quote = remember {
        val dayIdx = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        QuestionBankCatalog.motivationalQuotes[dayIdx % QuestionBankCatalog.motivationalQuotes.size]
    }
    val xp = profile?.xp ?: 0
    val coatLevel = whiteCoatLevelTitle(xp)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome back,",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = profile?.displayName ?: "NEET Aspirant",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    PillBadge(
                        text = if (entitlements.verifiedActive) {
                            "${entitlements.effectiveTier.shortLabel} • ${entitlements.daysRemaining}d left"
                        } else {
                            "Free Plan • Scan & Pay"
                        },
                        color = if (entitlements.verifiedActive) NeetverseTheme.colors.warning else NeetverseTheme.colors.cyanGlow,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onNavigateSubRoute(SubRoute.Subscription) }
                            .testTag("home_membership_pill"),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onNavigateSubRoute(SubRoute.GlobalSearch) },
                        modifier = Modifier.testTag("home_search_button"),
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Search NEETVERSE")
                    }
                    IconButton(
                        onClick = { onNavigateSubRoute(SubRoute.MoreHub) },
                        modifier = Modifier.testTag("home_more_button"),
                    ) {
                        Icon(Icons.Filled.DashboardCustomize, contentDescription = "More tools")
                    }
                    IconButton(
                        onClick = { onNavigateSubRoute(SubRoute.ProfileSettings) },
                        modifier = Modifier.testTag("home_profile_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = "Profile and settings",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // Error indicator if any core stream errored
        if (profileState is AsyncState.Error) {
            item { ErrorBanner(message = profileState.message) }
        }

        // Countdown Hero Card with Artwork
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { onNavigateSubRoute(SubRoute.Gamification) },
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_white_coat_hero_1797746330998),
                    contentDescription = "White coat goal banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xEE07090F), Color(0xBB0D1424), Color(0x3307090F))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        PillBadge(
                            text = "NEET UG $targetYear • $coatLevel",
                            color = NeetverseTheme.colors.cyanGlow,
                            icon = Icons.Filled.Bolt,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "$daysLeft Days Left",
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Target: ${profile?.targetScore ?: 680}/720 • $xp XP",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "One Goal. One Journey. One White Coat.",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeetverseTheme.colors.cyanGlow,
                        )
                    }
                    CircularProgressGauge(
                        progress = overallPct / 100f,
                        centerText = "$overallPct%",
                        subtitle = "Syllabus",
                        sizeDp = 96.dp,
                        strokeWidth = 9.dp,
                    )
                }
            }
        }

        // Core KPI Row (Real Logged Data Only)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatMiniTile(
                    label = "Streak",
                    value = "${profile?.streakDays ?: 0}d",
                    accent = NeetverseTheme.colors.warning,
                    icon = Icons.Filled.LocalFireDepartment,
                    modifier = Modifier.weight(1f),
                )
                StatMiniTile(
                    label = "Today",
                    value = "${todayMinutes / 60}h ${todayMinutes % 60}m",
                    accent = MaterialTheme.colorScheme.primary,
                    icon = Icons.Filled.Schedule,
                    modifier = Modifier.weight(1f),
                )
                StatMiniTile(
                    label = "Total Hrs",
                    value = "${"%.1f".format(totalHours)}h",
                    accent = MaterialTheme.colorScheme.secondary,
                    icon = Icons.Filled.Timer,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Daily Target & Tasks Bar
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Daily Study Target", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${todayMinutes / 60}h ${todayMinutes % 60}m / ${"%.0f".format(profile?.dailyGoalHours ?: 8.0)}h",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (todayMinutes.toFloat() / dailyGoalMin.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NeetverseTheme.colors.success, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Tasks today: $doneTodayTasks/${todayTasks.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "Pending backlog: $pendingBacklogs",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (pendingBacklogs > 0) NeetverseTheme.colors.warning else NeetverseTheme.colors.success,
                    )
                }
            }
        }

        // Quick Launchers
        item {
            SectionHeader(title = "Quick Actions", subtitle = "Jump straight into study mode")
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickLaunchTile(
                    title = "Mock Test",
                    subtitle = "180m Exam",
                    icon = Icons.Filled.Quiz,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_mock_test_tile"),
                    onClick = { onNavigateSubRoute(SubRoute.MockLobby) },
                )
                QuickLaunchTile(
                    title = "AI Tutor",
                    subtitle = "Hinglish Doubt",
                    icon = Icons.Filled.AutoAwesome,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_ai_tutor_tile"),
                    onClick = onJumpToAiTutor,
                )
                QuickLaunchTile(
                    title = "Study Timer",
                    subtitle = "Pomodoro",
                    icon = Icons.Filled.Timer,
                    color = NeetverseTheme.colors.success,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_timer_tile"),
                    onClick = { onNavigateSubRoute(SubRoute.StudyTimer) },
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickLaunchTile(
                    title = "Revision",
                    subtitle = "Flashcards",
                    icon = Icons.Filled.Style,
                    color = NeetverseTheme.colors.warning,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateSubRoute(SubRoute.RevisionCentre) },
                )
                QuickLaunchTile(
                    title = "Backlog",
                    subtitle = "$pendingBacklogs Pending",
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    color = NeetverseTheme.colors.zoology,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateSubRoute(SubRoute.BacklogManager) },
                )
                QuickLaunchTile(
                    title = "Timetable",
                    subtitle = "Planner",
                    icon = Icons.Filled.CalendarMonth,
                    color = NeetverseTheme.colors.cyanGlow,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateSubRoute(SubRoute.Timetable) },
                )
            }
        }

        // Subject Progress — 2x2 Interactive Subject Cards
        item {
            SectionHeader(
                title = "Subject Progress",
                subtitle = "$completedChapters of $totalCatalogChapters Class 11 & 12 chapters completed",
                actionLabel = "Syllabus",
                onActionClick = { onJumpToSyllabus(NeetSubject.PHYSICS) },
            )
            Spacer(Modifier.height(10.dp))
            val subjectRows = NeetSubject.entries.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                subjectRows.forEach { rowSubjects ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowSubjects.forEach { subj ->
                            val allSubjChapters = SyllabusCatalog.chaptersFor(subj)
                            val subjTotal = allSubjChapters.size
                            val subjDone = chapters.count { it.subject == subj.displayName && it.completed }
                            val class11Count = allSubjChapters.count { it.classLevel == "11" }
                            val class12Count = allSubjChapters.count { it.classLevel == "12" }
                            val ratio = if (subjTotal == 0) 0f else subjDone.toFloat() / subjTotal.toFloat()
                            val pct = (ratio * 100).toInt()
                            val color = subjectColor(subj)
                            val icon = when (subj) {
                                NeetSubject.PHYSICS -> Icons.Filled.Speed
                                NeetSubject.CHEMISTRY -> Icons.Filled.Science
                                NeetSubject.BOTANY -> Icons.Filled.Biotech
                                NeetSubject.ZOOLOGY -> Icons.Filled.Pets
                            }
                            GlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_subject_card_${subj.name.lowercase()}"),
                                borderColor = color.copy(alpha = 0.32f),
                                onClick = { onJumpToSyllabus(subj) },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(color.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(icon, contentDescription = subj.displayName, tint = color, modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = "$pct%",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = color,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = subj.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$subjDone/$subjTotal • XI:$class11Count XII:$class12Count",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = color,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Question Bank Accuracy Shortcut
        item {
            GlassCard(
                modifier = Modifier.testTag("home_question_bank_card"),
                borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f),
                onClick = onJumpToPractice,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Quiz,
                                contentDescription = "Question bank",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Question Bank & PYQs", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${QuestionBankCatalog.allQuestions.size} MCQs • $qAccuracy% accuracy • $qMistakes mistake(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        "Practice",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }

        // Performance Analytics Shortcut
        item {
            GlassCard(
                modifier = Modifier.testTag("home_analytics_card"),
                borderColor = NeetverseTheme.colors.cyanGlow.copy(alpha = 0.30f),
                onClick = onJumpToAnalytics,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NeetverseTheme.colors.cyanGlow.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Analytics,
                                contentDescription = "Performance analytics",
                                tint = NeetverseTheme.colors.cyanGlow,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Performance Analytics", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${mocks.size} mock(s) • ${"%.1f".format(totalHours)}h logged • Accuracy & weak chapters",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        "Open",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeetverseTheme.colors.cyanGlow,
                    )
                }
            }
        }

        // Today's Study Plan Preview
        item {
            SectionHeader(
                title = "Today's Study Plan",
                subtitle = if (todayTasks.isEmpty()) "No tasks scheduled yet" else "$doneTodayTasks of ${todayTasks.size} tasks completed",
                actionLabel = "Planner",
                onActionClick = { onNavigateSubRoute(SubRoute.Timetable) },
            )
            Spacer(Modifier.height(8.dp))
            GlassCard(
                modifier = Modifier.testTag("home_planner_preview_card"),
                onClick = { onNavigateSubRoute(SubRoute.Timetable) },
            ) {
                if (todayTasks.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Structure your NEET day", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Add time blocks or load a balanced Class 11/12 template.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        PillBadge(text = "Plan Now", color = NeetverseTheme.colors.cyanGlow)
                    }
                } else {
                    todayTasks.take(3).forEachIndexed { idx, task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = if (task.status == "done") NeetverseTheme.colors.success else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${task.subject} • ${task.startTimeLabel} (${task.durationMinutes}m)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            PillBadge(
                                text = if (task.status == "done") "Done" else "Pending",
                                color = if (task.status == "done") NeetverseTheme.colors.success else NeetverseTheme.colors.warning,
                            )
                        }
                        if (idx < todayTasks.take(3).lastIndex) Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }

        // Upcoming Mock Test CTA & Latest Attempt
        item {
            GradientAccentCard(onClick = { onNavigateSubRoute(SubRoute.MockLobby) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        PillBadge(
                            text = if (mocks.isEmpty()) "READY TO BENCHMARK" else "${mocks.size} MOCK(S) LOGGED",
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = mocks.firstOrNull()?.let { "Last: ${it.testTitle} (${it.totalScore}/${it.maxScore})" }
                                ?: "Take Your First Full NEET Mock",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Real 180-min exam interface • +4 / -1 marking • Full analysis",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = { onNavigateSubRoute(SubRoute.MockLobby) },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Start")
                    }
                }
            }
        }

        // Daily Motivational Quote
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            "Daily Mentor Note",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "“$quote”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickLaunchTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = modifier,
        borderColor = color.copy(alpha = 0.28f),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

fun whiteCoatLevelTitle(xp: Int): String = when {
    xp >= 2500 -> "White Coat Ready"
    xp >= 1500 -> "Resident"
    xp >= 800 -> "Intern"
    xp >= 300 -> "Clinician"
    else -> "Aspirant"
}
