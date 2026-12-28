package com.oxford3000.daily.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oxford3000.daily.BuildConfig
import com.oxford3000.daily.data.AppProgressState
import com.oxford3000.daily.data.AppTab
import com.oxford3000.daily.data.OxfordDataset
import com.oxford3000.daily.data.OxfordRepository
import com.oxford3000.daily.data.ProgressLogic
import com.oxford3000.daily.data.ProgressStore
import com.oxford3000.daily.data.QuizSource
import com.oxford3000.daily.data.QuizState
import com.oxford3000.daily.data.StudyViewMode
import com.oxford3000.daily.data.WordEntry
import com.oxford3000.daily.data.WordGloss
import com.oxford3000.daily.notifications.ReminderScheduler
import com.oxford3000.daily.update.AppUpdater
import com.oxford3000.daily.update.InstallLaunchResult
import com.oxford3000.daily.update.RemoteUpdateInfo
import com.oxford3000.daily.update.UpdateCheckState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class OxfordUiState(
    val isLoading: Boolean = true,
    val dataset: OxfordDataset? = null,
    val progress: AppProgressState = ProgressLogic.initialState(),
    val activeTab: AppTab = AppTab.TODAY,
    val openSentenceTranslations: Set<String> = emptySet(),
    val activeGloss: WordGloss? = null,
    val revealedMeaningIds: Set<Int> = emptySet(),
    val quizState: QuizState? = null,
    val libraryQuery: String = "",
    val libraryLevelFilter: String = "ALL",
    val libraryStatusFilter: String = "ALL",
    val showReminderDialog: Boolean = false,
    val showUpdateDialog: Boolean = false,
    val updateState: UpdateCheckState = UpdateCheckState.Idle,
    val statusMessage: String? = null
) {
    val currentDayWords: List<WordEntry>
        get() = dataset?.let { OxfordRepository.getDayWords(it.dailyWords, progress.currentDay) } ?: emptyList()

    val favoriteWords: List<WordEntry>
        get() = dataset?.words?.filter { it.id in progress.favoriteIds } ?: emptyList()

    val learnedWords: List<WordEntry>
        get() = dataset?.words?.filter { it.id in progress.learnedIds } ?: emptyList()
}

class OxfordViewModel(application: Application) : AndroidViewModel(application) {

    private val store = ProgressStore(application)
    private val _uiState = MutableStateFlow(OxfordUiState())
    val uiState: StateFlow<OxfordUiState> = _uiState.asStateFlow()

    init {
        loadDataset()
    }

    private fun loadDataset() {
        viewModelScope.launch(Dispatchers.IO) {
            val dataset = OxfordRepository.loadFromAssets(getApplication())
            val progress = store.load(dataset.totalDays)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    dataset = dataset,
                    progress = progress
                )
            }
        }
    }

    /** Test-friendly synchronous initialization with pre-parsed dataset. */
    fun initForTesting(dataset: OxfordDataset, initialProgress: AppProgressState? = null) {
        val progress = initialProgress ?: store.load(dataset.totalDays)
        _uiState.value = OxfordUiState(
            isLoading = false,
            dataset = dataset,
            progress = progress
        )
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab, activeGloss = null) }
    }

    fun tapSentenceWord(wordEntry: WordEntry, sentenceIdx: Int, tokenIdx: Int, tokenText: String) {
        val dataset = _uiState.value.dataset ?: return
        val sentenceKey = "${wordEntry.id}_$sentenceIdx"
        val key = "${sentenceKey}_$tokenIdx"
        _uiState.update { current ->
            if (current.activeGloss?.key == key) {
                current.copy(activeGloss = null)
            } else {
                val gloss = OxfordRepository.lookupWordMeaning(
                    tokenText = tokenText,
                    dict = dataset.dict,
                    targetEntry = wordEntry,
                    key = key,
                    sentenceKey = sentenceKey
                )
                current.copy(activeGloss = gloss)
            }
        }
    }

    fun dismissGloss() {
        _uiState.update { it.copy(activeGloss = null) }
    }

    fun toggleSentenceTranslation(wordId: Int, sentenceIdx: Int) {
        val key = "${wordId}_$sentenceIdx"
        _uiState.update { current ->
            val next = current.openSentenceTranslations.toMutableSet()
            if (!next.add(key)) next.remove(key)
            current.copy(openSentenceTranslations = next)
        }
    }

    fun toggleLearned(wordId: Int) {
        val dataset = _uiState.value.dataset ?: return
        val wasLearned = wordId in _uiState.value.progress.learnedIds
        val updated = ProgressLogic.toggleLearnedWord(
            state = _uiState.value.progress,
            wordId = wordId,
            words = dataset.dailyWords,
            todayKey = ProgressLogic.todayKey()
        )
        store.save(updated)
        _uiState.update {
            it.copy(
                progress = updated,
                statusMessage = if (!wasLearned) "Kelime öğrenildi olarak işaretlendi" else null
            )
        }
    }

    fun toggleFavorite(wordId: Int) {
        val wasFav = wordId in _uiState.value.progress.favoriteIds
        val updated = ProgressLogic.toggleFavoriteWord(_uiState.value.progress, wordId)
        store.save(updated)
        _uiState.update {
            it.copy(
                progress = updated,
                statusMessage = if (wasFav) "Favorilerden çıkarıldı" else "Favorilere eklendi"
            )
        }
    }

    fun revealMeaning(wordId: Int) {
        _uiState.update { it.copy(revealedMeaningIds = it.revealedMeaningIds + wordId) }
    }

    fun toggleHideMeanings() {
        val updated = _uiState.value.progress.copy(hideMeanings = !_uiState.value.progress.hideMeanings)
        store.save(updated)
        _uiState.update { it.copy(progress = updated, revealedMeaningIds = emptySet()) }
    }

    fun toggleSlowSpeech() {
        val updated = _uiState.value.progress.copy(slowSpeech = !_uiState.value.progress.slowSpeech)
        store.save(updated)
        _uiState.update {
            it.copy(
                progress = updated,
                statusMessage = if (updated.slowSpeech) "Yavaş telaffuz açıldı (0.7x)" else "Normal telaffuz hızı (1x)"
            )
        }
    }

    fun setStudyViewMode(mode: StudyViewMode) {
        val updated = _uiState.value.progress.copy(viewMode = mode)
        store.save(updated)
        _uiState.update { it.copy(progress = updated, activeGloss = null) }
    }

    fun goToPrevDay() {
        val current = _uiState.value.progress
        if (current.currentDay <= 1) return
        val updated = current.copy(currentDay = current.currentDay - 1)
        store.save(updated)
        _uiState.update {
            it.copy(progress = updated, activeGloss = null, revealedMeaningIds = emptySet())
        }
    }

    fun goToNextDay() {
        val dataset = _uiState.value.dataset ?: return
        val current = _uiState.value.progress
        if (current.currentDay >= dataset.totalDays) return
        val nextDay = current.currentDay + 1
        val updated = current.copy(
            currentDay = nextDay,
            unlockedDay = maxOf(current.unlockedDay, nextDay)
        )
        store.save(updated)
        _uiState.update {
            it.copy(progress = updated, activeGloss = null, revealedMeaningIds = emptySet())
        }
    }

    fun jumpToDay(dayNumber: Int) {
        val dataset = _uiState.value.dataset ?: return
        val safeDay = dayNumber.coerceIn(1, dataset.totalDays)
        val current = _uiState.value.progress
        val updated = current.copy(
            currentDay = safeDay,
            unlockedDay = maxOf(current.unlockedDay, safeDay)
        )
        store.save(updated)
        _uiState.update {
            it.copy(
                progress = updated,
                activeTab = AppTab.TODAY,
                activeGloss = null,
                revealedMeaningIds = emptySet()
            )
        }
    }

    fun startQuiz(source: QuizSource) {
        val state = _uiState.value
        val dataset = state.dataset ?: return
        val words = when (source) {
            QuizSource.DAY -> state.currentDayWords
            QuizSource.FAVORITES -> state.favoriteWords.shuffled()
            QuizSource.LEARNED -> state.learnedWords.shuffled()
            QuizSource.WRONG_REVIEW -> {
                val previousTargets = state.quizState?.questions?.map { it.target }.orEmpty()
                if (previousTargets.isNotEmpty()) previousTargets else state.currentDayWords
            }
        }
        if (words.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Bu listede henüz kelime yok") }
            return
        }
        val label = when (source) {
            QuizSource.DAY -> "Gün ${state.progress.currentDay} Kelimeleri"
            QuizSource.FAVORITES -> "Favori Kelimeler"
            QuizSource.LEARNED -> "Öğrendiklerim"
            QuizSource.WRONG_REVIEW -> "Yanlış Yapılanlar (${words.size})"
        }
        val questions = OxfordRepository.generateQuiz(words, dataset.words, count = minOf(5, words.size))
        _uiState.update {
            it.copy(
                activeTab = AppTab.QUIZ,
                quizState = QuizState(source = source, sourceLabel = label, questions = questions)
            )
        }
    }

    fun startWrongWordsQuiz() {
        val state = _uiState.value
        val dataset = state.dataset ?: return
        val wrong = state.quizState?.wrongWords.orEmpty()
        if (wrong.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Tekrar çözülecek yanlış kelime yok") }
            return
        }
        val questions = OxfordRepository.generateQuiz(wrong, dataset.words, count = wrong.size)
        _uiState.update {
            it.copy(
                activeTab = AppTab.QUIZ,
                quizState = QuizState(
                    source = QuizSource.WRONG_REVIEW,
                    sourceLabel = "Yanlış Yapılanlar (${wrong.size})",
                    questions = questions
                )
            )
        }
    }

    fun answerQuiz(optionIndex: Int): Boolean? {
        var result: Boolean? = null
        _uiState.update { state ->
            val qz = state.quizState ?: return@update state
            if (qz.answered || qz.isFinished) return@update state
            val q = qz.questions[qz.currentIndex]
            val isCorrect = q.options.getOrNull(optionIndex)?.isCorrect == true
            result = isCorrect
            val updatedWrong = if (!isCorrect && qz.wrongWords.none { it.id == q.target.id }) {
                qz.wrongWords + q.target
            } else {
                qz.wrongWords
            }
            state.copy(
                quizState = qz.copy(
                    answered = true,
                    selectedOptionIndex = optionIndex,
                    score = if (isCorrect) qz.score + 1 else qz.score,
                    wrongWords = updatedWrong
                )
            )
        }
        return result
    }

    fun nextQuizQuestion() {
        _uiState.update { state ->
            val qz = state.quizState ?: return@update state
            state.copy(
                quizState = qz.copy(
                    currentIndex = qz.currentIndex + 1,
                    answered = false,
                    selectedOptionIndex = null
                )
            )
        }
    }

    fun resetQuiz() {
        _uiState.update { it.copy(quizState = null) }
    }

    fun updateLibraryQuery(query: String) {
        _uiState.update { it.copy(libraryQuery = query) }
    }

    fun updateLibraryLevel(level: String) {
        _uiState.update { it.copy(libraryLevelFilter = level) }
    }

    fun updateLibraryStatus(status: String) {
        _uiState.update { it.copy(libraryStatusFilter = status) }
    }

    fun openReminderDialog() {
        _uiState.update { it.copy(showReminderDialog = true) }
    }

    fun closeReminderDialog() {
        _uiState.update { it.copy(showReminderDialog = false) }
    }

    fun openUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = true) }
    }

    fun closeUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun saveUpdateUrl(url: String) {
        val cleaned = url.trim()
        val updated = _uiState.value.progress.copy(updateUrl = cleaned)
        store.save(updated)
        _uiState.update { it.copy(progress = updated) }
    }

    fun checkForUpdates(urlInput: String) {
        val cleaned = urlInput.trim()
        saveUpdateUrl(cleaned)
        _uiState.update { it.copy(updateState = UpdateCheckState.Checking) }
        viewModelScope.launch {
            val result = AppUpdater.checkForUpdate(
                urlInput = cleaned,
                currentVersionCode = BuildConfig.VERSION_CODE,
                currentVersionName = BuildConfig.VERSION_NAME
            )
            _uiState.update { it.copy(updateState = result) }
        }
    }

    fun downloadAndInstallUpdate(info: RemoteUpdateInfo) {
        _uiState.update { it.copy(updateState = UpdateCheckState.Downloading(info, 0)) }
        viewModelScope.launch {
            try {
                val apkFile = AppUpdater.downloadApk(getApplication(), info) { pct ->
                    _uiState.update {
                        it.copy(updateState = UpdateCheckState.Downloading(info, pct))
                    }
                }
                _uiState.update {
                    it.copy(updateState = UpdateCheckState.ReadyToInstall(info, apkFile.absolutePath))
                }
                installDownloadedApk(apkFile.absolutePath)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        updateState = UpdateCheckState.Error(
                            "İndirme hatası: ${e.localizedMessage ?: "Bilinmeyen hata"}"
                        )
                    )
                }
            }
        }
    }

    fun installDownloadedApk(filePath: String) {
        val result = AppUpdater.launchApkInstall(getApplication(), File(filePath))
        val msg = when (result) {
            InstallLaunchResult.LAUNCHED -> "Kurulum ekranı açılıyor..."
            InstallLaunchResult.NEEDS_PERMISSION -> "Lütfen 'Bu kaynaktan yükle' iznini açıp tekrar 'Kurulumu Başlat'a dokunun."
            InstallLaunchResult.FAILED -> "Kurulum başlatılamadı. Dosyayı tekrar indirmeyi deneyin."
        }
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun saveReminderSettings(enabled: Boolean, hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMin = minute.coerceIn(0, 59)
        val updated = _uiState.value.progress.copy(
            reminderEnabled = enabled,
            reminderHour = safeHour,
            reminderMinute = safeMin
        )
        store.save(updated)
        runCatching {
            if (enabled) {
                ReminderScheduler.scheduleDaily(getApplication(), safeHour, safeMin)
            } else {
                ReminderScheduler.cancelDaily(getApplication())
            }
        }
        val formattedTime = String.format("%02d:%02d", safeHour, safeMin)
        _uiState.update {
            it.copy(
                progress = updated,
                showReminderDialog = false,
                statusMessage = if (enabled) "Günlük hatırlatma $formattedTime için kuruldu" else "Günlük hatırlatma kapatıldı"
            )
        }
    }

    fun sendTestReminder() {
        val shown = runCatching { ReminderScheduler.showReminderNotification(getApplication()) }.getOrDefault(false)
        _uiState.update {
            it.copy(
                statusMessage = if (shown) "Test bildirimi gönderildi" else "Bildirim izni gerekli"
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
