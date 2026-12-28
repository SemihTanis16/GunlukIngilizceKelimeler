package com.oxford3000.daily

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oxford3000.daily.audio.PronunciationHelper
import com.oxford3000.daily.audio.QuizFeedbackHelper
import com.oxford3000.daily.data.AppTab
import com.oxford3000.daily.data.QuizSource
import com.oxford3000.daily.ui.OxfordViewModel
import com.oxford3000.daily.ui.components.ReminderDialog
import com.oxford3000.daily.ui.components.UpdateDialog
import com.oxford3000.daily.ui.screens.FavoritesScreen
import com.oxford3000.daily.ui.screens.LibraryScreen
import com.oxford3000.daily.ui.screens.QuizScreen
import com.oxford3000.daily.ui.screens.TodayScreen
import com.oxford3000.daily.ui.theme.Oxford3000Theme

class MainActivity : ComponentActivity() {

    private lateinit var pronunciationHelper: PronunciationHelper
    private lateinit var quizFeedbackHelper: QuizFeedbackHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pronunciationHelper = PronunciationHelper(this)
        quizFeedbackHelper = QuizFeedbackHelper(this)

        setContent {
            Oxford3000Theme {
                val vm: OxfordViewModel = viewModel()
                OxfordAppRoot(
                    viewModel = vm,
                    onSpeak = { text, slow -> pronunciationHelper.speak(text, slow) },
                    onQuizFeedback = { isCorrect -> quizFeedbackHelper.playFeedback(isCorrect) }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::pronunciationHelper.isInitialized) {
            pronunciationHelper.shutdown()
        }
        if (::quizFeedbackHelper.isInitialized) {
            quizFeedbackHelper.release()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OxfordAppRoot(
    viewModel: OxfordViewModel,
    onSpeak: (text: String, slow: Boolean) -> Unit,
    onQuizFeedback: (isCorrect: Boolean) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // User answered notification permission dialog
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Column {
                        Text(
                            text = "Oxford 3000 Günlük",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val total = uiState.dataset?.total ?: 3308
                        Text(
                            text = "${uiState.progress.learnedIds.size} / $total kelime öğrenildi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("header_learned_count")
                        )
                    }
                },
                actions = {
                    // Streak badge
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("header_streak_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Günlük seri",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${uiState.progress.streak} gün",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // In-app update checker
                    IconButton(
                        onClick = { viewModel.openUpdateDialog() },
                        modifier = Modifier.testTag("update_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = "Güncelleme kontrol et",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Daily reminder bell
                    IconButton(
                        onClick = { viewModel.openReminderDialog() },
                        modifier = Modifier.testTag("reminder_bell_btn")
                    ) {
                        Icon(
                            imageVector = if (uiState.progress.reminderEnabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsNone
                            },
                            contentDescription = "Günlük hatırlatma ayarları",
                            tint = if (uiState.progress.reminderEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                val favCount = uiState.progress.favoriteIds.size
                val navItems = listOf(
                    Triple(AppTab.TODAY, Icons.Rounded.AutoStories, "Bugün"),
                    Triple(AppTab.QUIZ, Icons.Rounded.Quiz, "Test"),
                    Triple(AppTab.FAVORITES, Icons.Rounded.Star, "Favoriler"),
                    Triple(AppTab.LIBRARY, Icons.AutoMirrored.Rounded.MenuBook, "Sözlük")
                )
                navItems.forEach { (tab, icon, label) ->
                    NavigationBarItem(
                        selected = uiState.activeTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                        icon = {
                            if (tab == AppTab.FAVORITES && favCount > 0) {
                                BadgedBox(badge = { Badge { Text("$favCount") } }) {
                                    Icon(icon, contentDescription = label)
                                }
                            } else {
                                Icon(icon, contentDescription = label)
                            }
                        },
                        label = { Text(label, fontWeight = FontWeight.Medium) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.isLoading || uiState.dataset == null) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Oxford 3000 kelimeleri yükleniyor...",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val speakAction: (String) -> Unit = { txt -> onSpeak(txt, uiState.progress.slowSpeech) }
                when (uiState.activeTab) {
                    AppTab.TODAY -> TodayScreen(
                        uiState = uiState,
                        onSpeak = speakAction,
                        onToggleLearned = viewModel::toggleLearned,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onRevealMeaning = viewModel::revealMeaning,
                        onTapSentenceWord = viewModel::tapSentenceWord,
                        onDismissGloss = viewModel::dismissGloss,
                        onToggleSentenceTranslation = viewModel::toggleSentenceTranslation,
                        onToggleHideMeanings = viewModel::toggleHideMeanings,
                        onToggleSlowSpeech = viewModel::toggleSlowSpeech,
                        onChangeViewMode = viewModel::setStudyViewMode,
                        onPrevDay = viewModel::goToPrevDay,
                        onNextDay = viewModel::goToNextDay,
                        onStartDayQuiz = { viewModel.startQuiz(QuizSource.DAY) }
                    )
                    AppTab.QUIZ -> QuizScreen(
                        uiState = uiState,
                        onStartQuiz = viewModel::startQuiz,
                        onAnswer = { idx ->
                            viewModel.answerQuiz(idx)?.let { isCorrect ->
                                onQuizFeedback(isCorrect)
                            }
                        },
                        onNextQuestion = viewModel::nextQuizQuestion,
                        onRestartQuiz = {
                            val src = uiState.quizState?.source ?: QuizSource.DAY
                            viewModel.startQuiz(src)
                        },
                        onRetryWrongWords = viewModel::startWrongWordsQuiz,
                        onResetQuiz = viewModel::resetQuiz,
                        onGoToToday = { viewModel.selectTab(AppTab.TODAY) },
                        onSpeak = speakAction
                    )
                    AppTab.FAVORITES -> FavoritesScreen(
                        uiState = uiState,
                        onSpeak = speakAction,
                        onToggleLearned = viewModel::toggleLearned,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onRevealMeaning = viewModel::revealMeaning,
                        onTapSentenceWord = viewModel::tapSentenceWord,
                        onDismissGloss = viewModel::dismissGloss,
                        onToggleSentenceTranslation = viewModel::toggleSentenceTranslation,
                        onStartFavoritesQuiz = { viewModel.startQuiz(QuizSource.FAVORITES) },
                        onGoToToday = { viewModel.selectTab(AppTab.TODAY) }
                    )
                    AppTab.LIBRARY -> LibraryScreen(
                        uiState = uiState,
                        onQueryChange = viewModel::updateLibraryQuery,
                        onLevelFilterChange = viewModel::updateLibraryLevel,
                        onStatusFilterChange = viewModel::updateLibraryStatus,
                        onSpeak = speakAction,
                        onJumpToDay = viewModel::jumpToDay
                    )
                }
            }
        }
    }

    if (uiState.showReminderDialog) {
        ReminderDialog(
            initialEnabled = uiState.progress.reminderEnabled,
            initialHour = uiState.progress.reminderHour,
            initialMinute = uiState.progress.reminderMinute,
            onDismiss = viewModel::closeReminderDialog,
            onSave = { enabled, hour, minute ->
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                viewModel.saveReminderSettings(enabled, hour, minute)
            },
            onSendTest = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                viewModel.sendTestReminder()
            }
        )
    }

    if (uiState.showUpdateDialog) {
        UpdateDialog(
            initialUrl = uiState.progress.updateUrl,
            updateState = uiState.updateState,
            onDismiss = viewModel::closeUpdateDialog,
            onCheckUpdate = viewModel::checkForUpdates,
            onDownloadAndInstall = viewModel::downloadAndInstallUpdate,
            onLaunchInstall = viewModel::installDownloadedApk
        )
    }
    }
}
