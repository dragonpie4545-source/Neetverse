package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.PreferencesStore
import com.example.core.attemptAutoSignIn
import com.example.core.configureAppCheck
import com.example.core.performSignOut
import com.example.data.model.AsyncState
import com.example.data.model.MainTab
import com.example.data.model.MockTestConfig
import com.example.data.model.NeetSubject
import com.example.data.model.SubRoute
import com.example.data.repository.AiTutorRepository
import com.example.data.repository.NeetverseRepository
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BacklogManagerScreen
import com.example.ui.screens.ChapterDetailScreen
import com.example.ui.screens.GamificationScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MockAnalysisScreen
import com.example.ui.screens.MockExamScreen
import com.example.ui.screens.MockTestLobbyScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.NcertLibraryScreen
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.RevisionCentreScreen
import com.example.ui.screens.StudyTimerScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.screens.SyllabusScreen
import com.example.ui.screens.TimetableScreen
import com.example.ui.theme.NeetverseTheme
import com.example.viewmodel.AiTutorViewModel
import com.example.viewmodel.MockTestViewModel
import com.example.viewmodel.NeetverseViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge layout
        enableEdgeToEdge()

        val prefsStore = PreferencesStore(applicationContext)

        setContent {
            val isDarkTheme by prefsStore.darkThemeFlow.collectAsStateWithLifecycle(initialValue = true)
            val notificationsEnabled by prefsStore.notificationsFlow.collectAsStateWithLifecycle(initialValue = true)
            val scope = rememberCoroutineScope()

            NeetverseTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    NeetverseRoot(
                        darkTheme = isDarkTheme,
                        notificationsEnabled = notificationsEnabled,
                        onToggleTheme = { enabled -> scope.launch { prefsStore.setDarkTheme(enabled) } },
                        onToggleNotifications = { enabled -> scope.launch { prefsStore.setNotificationsEnabled(enabled) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun NeetverseRoot(
    darkTheme: Boolean,
    notificationsEnabled: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            NeetverseAuthenticatedShell(
                uid = user.uid,
                displayNameFallback = user.displayName ?: "NEET Aspirant",
                darkTheme = darkTheme,
                notificationsEnabled = notificationsEnabled,
                onToggleTheme = onToggleTheme,
                onToggleNotifications = onToggleNotifications,
                onSignOut = {
                    performSignOut(credentialManager, scope) {
                        currentUser = null
                    }
                },
            )
        }
    }
}

@Composable
private fun NeetverseAuthenticatedShell(
    uid: String,
    displayNameFallback: String,
    darkTheme: Boolean,
    notificationsEnabled: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val appRepo = remember(context) { NeetverseRepository(context) }
    val aiRepo = remember { AiTutorRepository() }

    val mainVm: NeetverseViewModel = viewModel(
        key = "main_$uid",
        factory = viewModelFactory {
            initializer { NeetverseViewModel(uid, displayNameFallback, appRepo) }
        },
    )
    val mockVm: MockTestViewModel = viewModel(
        key = "mock_$uid",
        factory = viewModelFactory {
            initializer { MockTestViewModel(appRepo) }
        },
    )
    val aiVm: AiTutorViewModel = viewModel(
        key = "ai_$uid",
        factory = viewModelFactory {
            initializer { AiTutorViewModel(uid, appRepo, aiRepo) }
        },
    )

    val profileState by mainVm.profileState.collectAsStateWithLifecycle()
    val chaptersState by mainVm.chaptersState.collectAsStateWithLifecycle()
    val sessionsState by mainVm.sessionsState.collectAsStateWithLifecycle()
    val mockAttemptsState by mainVm.mockAttemptsState.collectAsStateWithLifecycle()
    val questionStatesState by mainVm.questionStatesState.collectAsStateWithLifecycle()
    val flashcardsState by mainVm.flashcardsState.collectAsStateWithLifecycle()
    val backlogsState by mainVm.backlogsState.collectAsStateWithLifecycle()
    val plannerTasksState by mainVm.plannerTasksState.collectAsStateWithLifecycle()
    val ncertDocsState by mainVm.ncertDocsState.collectAsStateWithLifecycle()
    val timerState by mainVm.timerState.collectAsStateWithLifecycle()
    val extraQuestions by mainVm.extraQuestions.collectAsStateWithLifecycle()
    val toastMessage by mainVm.toastMessage.collectAsStateWithLifecycle()
    val entitlements by mainVm.entitlements.collectAsStateWithLifecycle()
    val paymentHistoryState by mainVm.paymentHistoryState.collectAsStateWithLifecycle()
    val qrSession by mainVm.qrSession.collectAsStateWithLifecycle()
    val qrLoading by mainVm.qrLoading.collectAsStateWithLifecycle()

    val activeExam by mockVm.activeExam.collectAsStateWithLifecycle()
    val latestAnalysis by mockVm.latestAnalysis.collectAsStateWithLifecycle()

    val aiMessages by aiVm.messagesState.collectAsStateWithLifecycle()
    val aiLang by aiVm.selectedLanguage.collectAsStateWithLifecycle()
    val aiMode by aiVm.selectedMode.collectAsStateWithLifecycle()
    val aiDraft by aiVm.draftInput.collectAsStateWithLifecycle()
    val aiImage by aiVm.attachedImage.collectAsStateWithLifecycle()
    val aiStream by aiVm.streamState.collectAsStateWithLifecycle()
    val aiMcqs by aiVm.generatedMcqs.collectAsStateWithLifecycle()
    val aiMcqLoading by aiVm.mcqLoading.collectAsStateWithLifecycle()
    val aiMcqError by aiVm.mcqError.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var subRoute by remember { mutableStateOf<SubRoute>(SubRoute.None) }
    var selectedSyllabusSubject by remember { mutableStateOf(NeetSubject.PHYSICS) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Automatically open analysis screen when exam finishes (manual or 00:00 auto-submit)
    LaunchedEffect(activeExam?.submitted) {
        if (activeExam?.submitted == true && subRoute == SubRoute.MockExam) {
            subRoute = SubRoute.MockAnalysis
        }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            mainVm.clearToast()
        }
    }

    val allQuestions = remember(extraQuestions) { mainVm.allAvailableQuestions() }
    val showChrome = subRoute == SubRoute.None

    val navItems = listOf(
        Triple(MainTab.HOME, Icons.Filled.Home, Icons.Outlined.Home),
        Triple(MainTab.SYLLABUS, Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
        Triple(MainTab.PRACTICE, Icons.Filled.Quiz, Icons.Outlined.Quiz),
        Triple(MainTab.AI_TUTOR, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
        Triple(MainTab.ANALYTICS, Icons.Filled.Analytics, Icons.Outlined.Analytics),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 780.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { (tab, selIcon, unselIcon) ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) selIcon else unselIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showChrome && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { (tab, selIcon, unselIcon) ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(if (selected) selIcon else unselIcon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val contentKey: Any = if (subRoute != SubRoute.None) subRoute else currentTab
                    AnimatedContent(
                        targetState = contentKey,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "screenTransition",
                    ) { dest ->
                        when (dest) {
                            is SubRoute.ChapterDetail -> {
                                val existing = (chaptersState as? AsyncState.Success)?.data?.firstOrNull { it.chapterId == dest.chapterId }
                                ChapterDetailScreen(
                                    chapterId = dest.chapterId,
                                    existing = existing,
                                    onBack = { subRoute = SubRoute.None },
                                    onSave = { completed, done, total, notes, rev, checks, diff ->
                                        val subj = com.example.data.catalog.SyllabusCatalog.findById(dest.chapterId)?.subject?.displayName ?: "Physics"
                                        mainVm.saveChapterProgress(dest.chapterId, subj, completed, done, total, notes, rev, checks, diff)
                                    },
                                    onStartChapterMock = { subj, chapId, title ->
                                        val started = mockVm.startTest(
                                            MockTestConfig(
                                                title = "$title Test",
                                                testType = "chapter",
                                                selectedSubjects = listOf(subj),
                                                selectedChapterId = chapId,
                                                questionCount = 10,
                                                durationMinutes = 30,
                                            ),
                                            allQuestions,
                                        )
                                        if (started) subRoute = SubRoute.MockExam
                                        else mainVm.showToast("No chapter-specific questions found; try a Subject Drill.")
                                    },
                                )
                            }

                            SubRoute.MockLobby -> MockTestLobbyScreen(
                                questionCountAvailable = allQuestions.size,
                                mockAttemptsAsync = mockAttemptsState,
                                onBack = { subRoute = SubRoute.None },
                                onStartMock = { cfg ->
                                    if (mockVm.startTest(cfg, allQuestions)) subRoute = SubRoute.MockExam
                                    else mainVm.showToast("Not enough questions for the selected filter.")
                                },
                            )

                            SubRoute.MockExam -> {
                                val exam = activeExam
                                if (exam != null) {
                                    MockExamScreen(
                                        exam = exam,
                                        onSelectSubjectFilter = mockVm::selectSubjectFilter,
                                        onJumpToIndex = { mockVm.jumpToIndex(it) },
                                        onSelectOption = mockVm::selectOption,
                                        onClearResponse = mockVm::clearResponse,
                                        onMarkReviewNext = mockVm::markForReviewAndNext,
                                        onSaveNext = mockVm::saveAndNext,
                                        onRequestSubmitDialog = mockVm::setShowSubmitDialog,
                                        onConfirmSubmit = { mockVm.submitTest(autoSubmitted = false) },
                                        onExitExam = {
                                            mockVm.abandonExam()
                                            subRoute = SubRoute.MockLobby
                                        },
                                    )
                                }
                            }

                            SubRoute.MockAnalysis -> {
                                val summary = latestAnalysis
                                if (summary != null) {
                                    MockAnalysisScreen(
                                        summary = summary,
                                        saveStatusMessage = activeExam?.saveStatusMessage,
                                        onBackToLobby = {
                                            mockVm.abandonExam()
                                            subRoute = SubRoute.MockLobby
                                        },
                                        onPushMistakes = {
                                            mockVm.pushMistakesToNotebook(summary) { cnt ->
                                                mainVm.showToast("Saved $cnt wrong question(s) to Mistake Notebook.")
                                            }
                                        },
                                        onAskAiAnalyze = { s ->
                                            val breakdown = s.subjectBreakdowns.joinToString("; ") { "${it.subject}: ${it.score}/${it.maxScore} (${it.accuracyPercent}%)" }
                                            val weak = s.weakChapters.joinToString(", ").ifBlank { "General accuracy" }
                                            subRoute = SubRoute.None
                                            currentTab = MainTab.AI_TUTOR
                                            aiVm.prefillAndSend(
                                                "Analyze my NEET mock test (${s.title}): Score ${s.totalScore}/${s.maxScore}, Accuracy ${s.accuracyPercent}%, Avg ${s.avgSecondsPerQuestion}s/Q. Breakdown: $breakdown. Weak chapters: $weak. Give me a concrete 7-day improvement plan.",
                                                "Analyze Mistake",
                                            )
                                        },
                                    )
                                }
                            }

                            SubRoute.MoreHub -> MoreHubScreen(
                                onBack = { subRoute = SubRoute.None },
                                onNavigate = { subRoute = it },
                            )

                            SubRoute.StudyTimer -> StudyTimerScreen(
                                state = timerState,
                                sessionsAsync = sessionsState,
                                onBack = { subRoute = SubRoute.None },
                                onSetMode = mainVm::setTimerMode,
                                onSetSubject = mainVm::setTimerSubject,
                                onSetSessionType = mainVm::setTimerSessionType,
                                onSetPomodoroMin = mainVm::setPomodoroMinutes,
                                onToggleRun = mainVm::toggleTimer,
                                onReset = mainVm::resetTimer,
                                onSaveSession = mainVm::saveCurrentTimerSession,
                                onDismissBreak = mainVm::dismissBreakAlert,
                            )

                            SubRoute.RevisionCentre -> RevisionCentreScreen(
                                flashcardsAsync = flashcardsState,
                                onBack = { subRoute = SubRoute.None },
                                onAddCard = mainVm::addFlashcard,
                                onSeedStarters = mainVm::seedStarterFlashcards,
                                onReviewCard = mainVm::reviewFlashcard,
                                onDeleteCard = mainVm::deleteFlashcard,
                            )

                            SubRoute.BacklogManager -> BacklogManagerScreen(
                                backlogsAsync = backlogsState,
                                onBack = { subRoute = SubRoute.None },
                                onAdd = mainVm::addBacklog,
                                onToggleDone = mainVm::toggleBacklogDone,
                                onAutoDistribute = mainVm::autoDistributeBacklogs,
                                onDelete = mainVm::deleteBacklog,
                            )

                            SubRoute.Timetable -> TimetableScreen(
                                tasksAsync = plannerTasksState,
                                onBack = { subRoute = SubRoute.None },
                                onAddTask = mainVm::addPlannerTask,
                                onUpdateStatus = mainVm::updatePlannerStatus,
                                onRescheduleMissed = mainVm::rescheduleMissedTasks,
                                onSeedTemplate = mainVm::seedStarterTimetable,
                                onDeleteTask = mainVm::deletePlannerTask,
                            )

                            SubRoute.NcertLibrary -> NcertLibraryScreen(
                                docsAsync = ncertDocsState,
                                onBack = { subRoute = SubRoute.None },
                                onSaveDoc = mainVm::saveNcertDoc,
                                onDeleteDoc = mainVm::deleteNcertDoc,
                            )

                            SubRoute.Gamification -> GamificationScreen(
                                profileAsync = profileState,
                                mockCount = (mockAttemptsState as? AsyncState.Success)?.data.orEmpty().size,
                                chaptersDone = (chaptersState as? AsyncState.Success)?.data.orEmpty().count { it.completed },
                                onBack = { subRoute = SubRoute.None },
                            )

                            SubRoute.ProfileSettings -> ProfileSettingsScreen(
                                profileAsync = profileState,
                                entitlements = entitlements,
                                darkTheme = darkTheme,
                                notificationsEnabled = notificationsEnabled,
                                onBack = { subRoute = SubRoute.None },
                                onOpenSubscription = { subRoute = SubRoute.Subscription },
                                onSaveProfile = mainVm::updateProfile,
                                onToggleTheme = onToggleTheme,
                                onToggleNotifications = onToggleNotifications,
                                onExportReport = { mainVm.sharePerformanceReport(context) },
                                onSignOut = onSignOut,
                            )

                            SubRoute.Subscription -> SubscriptionScreen(
                                entitlements = entitlements,
                                paymentHistoryAsync = paymentHistoryState,
                                qrSession = qrSession,
                                qrLoading = qrLoading,
                                onBack = { subRoute = SubRoute.None },
                                onSelectScanPayPlan = mainVm::generateScanPayQr,
                                onRefreshPaymentStatus = mainVm::refreshScanPayStatus,
                                onRetryPaymentQr = mainVm::generateScanPayQr,
                                onRequestPlanChange = mainVm::requestPlanChange,
                                onCancelSubscription = mainVm::requestCancelSubscription,
                                onCopyToast = mainVm::showToast,
                            )

                            SubRoute.GlobalSearch -> GlobalSearchScreen(
                                allQuestions = allQuestions,
                                flashcards = (flashcardsState as? AsyncState.Success)?.data.orEmpty(),
                                ncertDocs = (ncertDocsState as? AsyncState.Success)?.data.orEmpty(),
                                onBack = { subRoute = SubRoute.None },
                                onOpenChapter = { chId -> subRoute = SubRoute.ChapterDetail(chId) },
                            )

                            MainTab.HOME -> HomeScreen(
                                profileState = profileState,
                                chaptersState = chaptersState,
                                sessionsState = sessionsState,
                                mockAttemptsState = mockAttemptsState,
                                plannerTasksState = plannerTasksState,
                                backlogsState = backlogsState,
                                questionStatesState = questionStatesState,
                                entitlements = entitlements,
                                onNavigateSubRoute = { subRoute = it },
                                onJumpToAiTutor = { currentTab = MainTab.AI_TUTOR },
                                onJumpToSyllabus = { subject ->
                                    selectedSyllabusSubject = subject
                                    currentTab = MainTab.SYLLABUS
                                },
                                onJumpToAnalytics = { currentTab = MainTab.ANALYTICS },
                                onJumpToPractice = { currentTab = MainTab.PRACTICE },
                            )

                            MainTab.SYLLABUS -> SyllabusScreen(
                                chaptersState = chaptersState,
                                initialSubject = selectedSyllabusSubject,
                                onOpenChapter = { chId -> subRoute = SubRoute.ChapterDetail(chId) },
                            )

                            MainTab.PRACTICE -> PracticeScreen(
                                allQuestions = allQuestions,
                                questionStatesAsync = questionStatesState,
                                mockAttemptsAsync = mockAttemptsState,
                                onBookmarkToggle = mainVm::toggleBookmark,
                                onAttemptQuestion = mainVm::recordQuestionAttempt,
                                onResolveMistake = mainVm::resolveMistake,
                                onOpenMockLobby = { subRoute = SubRoute.MockLobby },
                                onAskAiExplain = { q, chosen ->
                                    val chosenText = chosen?.let { "I picked ${'A' + it}. ${q.options.getOrNull(it)}." } ?: ""
                                    currentTab = MainTab.AI_TUTOR
                                    aiVm.prefillAndSend(
                                        "Explain this ${q.subject.displayName} question simply: ${q.stem}\nOptions: ${q.options.mapIndexed { i, o -> "${'A' + i}) $o" }.joinToString(" | ")}\n$chosenText Correct answer is ${'A' + q.correctIndex}.",
                                        "Analyze Mistake",
                                    )
                                },
                            )

                            MainTab.AI_TUTOR -> AiTutorScreen(
                                viewModel = aiVm,
                                messagesState = aiMessages,
                                language = aiLang,
                                mode = aiMode,
                                draft = aiDraft,
                                attachedImage = aiImage,
                                streamState = aiStream,
                                generatedMcqs = aiMcqs,
                                mcqLoading = aiMcqLoading,
                                mcqError = aiMcqError,
                                onSaveMcqsToBank = mainVm::addAiGeneratedQuestions,
                            )

                            MainTab.ANALYTICS -> AnalyticsScreen(
                                chaptersState = chaptersState,
                                sessionsState = sessionsState,
                                mockAttemptsState = mockAttemptsState,
                                questionStatesState = questionStatesState,
                                onExportReport = { mainVm.sharePerformanceReport(context) },
                            )

                            else -> {}
                        }
                    }
                }
            }
        }
    }
}
