package com.oxford3000.daily.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oxford3000.daily.data.QuizSource
import com.oxford3000.daily.data.StudyViewMode
import com.oxford3000.daily.data.WordEntry
import com.oxford3000.daily.ui.OxfordUiState
import com.oxford3000.daily.ui.components.CefrBadge
import com.oxford3000.daily.ui.components.WordStudyCard
import com.oxford3000.daily.ui.theme.SuccessGreenDark
import com.oxford3000.daily.ui.theme.SuccessGreenLight
import com.oxford3000.daily.ui.theme.SuccessGreenSoftDark
import com.oxford3000.daily.ui.theme.SuccessGreenSoftLight
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(
    uiState: OxfordUiState,
    onSpeak: (String) -> Unit,
    onToggleLearned: (Int) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onRevealMeaning: (Int) -> Unit,
    onTapSentenceWord: (WordEntry, Int, Int, String) -> Unit,
    onDismissGloss: () -> Unit,
    onToggleSentenceTranslation: (Int, Int) -> Unit,
    onToggleHideMeanings: () -> Unit,
    onToggleSlowSpeech: () -> Unit,
    onChangeViewMode: (StudyViewMode) -> Unit,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onStartDayQuiz: () -> Unit
) {
    val dataset = uiState.dataset ?: return
    val dayWords = uiState.currentDayWords
    val progress = uiState.progress
    val learnedCount = dayWords.count { it.id in progress.learnedIds }
    val allDone = dayWords.isNotEmpty() && learnedCount == dayWords.size
    val totalDays = dataset.totalDays
    val levelLabel = dayWords.firstOrNull()?.level ?: "A1"

    val isDark = isSystemInDarkTheme()
    val successColor = if (isDark) SuccessGreenDark else SuccessGreenLight
    val successSoft = if (isDark) SuccessGreenSoftDark else SuccessGreenSoftLight

    if (progress.viewMode == StudyViewMode.SWIPE && dayWords.isNotEmpty()) {
        val pagerState = rememberPagerState(pageCount = { dayWords.size })
        val scope = rememberCoroutineScope()

        LaunchedEffect(progress.currentDay) {
            pagerState.scrollToPage(0)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            DayControlHeader(
                levelLabel = levelLabel,
                currentDay = progress.currentDay,
                totalDays = totalDays,
                learnedCount = learnedCount,
                dayTotal = dayWords.size,
                viewMode = progress.viewMode,
                hideMeanings = progress.hideMeanings,
                slowSpeech = progress.slowSpeech,
                onChangeViewMode = onChangeViewMode,
                onToggleHideMeanings = onToggleHideMeanings,
                onToggleSlowSpeech = onToggleSlowSpeech,
                onPrevDay = onPrevDay,
                onNextDay = onNextDay
            )

            if (allDone) {
                Spacer(Modifier.height(10.dp))
                CompletionCard(
                    currentDay = progress.currentDay,
                    hasNextDay = progress.currentDay < totalDays,
                    successColor = successColor,
                    successSoft = successSoft,
                    onStartDayQuiz = onStartDayQuiz,
                    onNextDay = onNextDay
                )
            }

            Spacer(Modifier.height(10.dp))

            // Swipe page indicator strip (tap any dot or swipe card left/right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kart ${pagerState.currentPage + 1} / ${dayWords.size} · Kaydırarak geç",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayWords.forEachIndexed { idx, w ->
                        val active = idx == pagerState.currentPage
                        val done = w.id in progress.learnedIds
                        Box(
                            modifier = Modifier
                                .size(if (active) 12.dp else 9.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        active -> MaterialTheme.colorScheme.primary
                                        done -> successColor
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                )
                                .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            HorizontalPager(
                state = pagerState,
                pageSpacing = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("swipe_pager")
            ) { page ->
                val entry = dayWords[page]
                WordStudyCard(
                    entry = entry,
                    indexInDay = page,
                    isLearned = entry.id in progress.learnedIds,
                    isFavorite = entry.id in progress.favoriteIds,
                    hideMeaning = progress.hideMeanings && entry.id !in uiState.revealedMeaningIds,
                    openTranslations = uiState.openSentenceTranslations,
                    activeGloss = uiState.activeGloss,
                    onSpeak = onSpeak,
                    onToggleLearned = { onToggleLearned(entry.id) },
                    onToggleFavorite = { onToggleFavorite(entry.id) },
                    onRevealMeaning = { onRevealMeaning(entry.id) },
                    onTapSentenceWord = { sIdx, tIdx, text -> onTapSentenceWord(entry, sIdx, tIdx, text) },
                    onDismissGloss = onDismissGloss,
                    onToggleSentenceTranslation = { sIdx -> onToggleSentenceTranslation(entry.id, sIdx) },
                    dayNumber = progress.currentDay
                )
            }

            Spacer(Modifier.height(12.dp))

            // Thumb-friendly card prev/next controls for swipe mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedButton(
                    onClick = { scope.launch { pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0)) } },
                    enabled = pagerState.currentPage > 0,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Önceki Kart")
                }

                if (pagerState.currentPage < dayWords.lastIndex) {
                    Button(
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("next_card_btn")
                    ) {
                        Text("Sonraki Kart")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                } else {
                    Button(
                        onClick = onStartDayQuiz,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("start_quiz_cta")
                    ) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Günün Testi")
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    } else {
        // LIST mode: all 5 words stacked in LazyColumn
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DayControlHeader(
                    levelLabel = levelLabel,
                    currentDay = progress.currentDay,
                    totalDays = totalDays,
                    learnedCount = learnedCount,
                    dayTotal = dayWords.size,
                    viewMode = progress.viewMode,
                    hideMeanings = progress.hideMeanings,
                    slowSpeech = progress.slowSpeech,
                    onChangeViewMode = onChangeViewMode,
                    onToggleHideMeanings = onToggleHideMeanings,
                    onToggleSlowSpeech = onToggleSlowSpeech,
                    onPrevDay = onPrevDay,
                    onNextDay = onNextDay
                )
            }

            if (allDone) {
                item {
                    CompletionCard(
                        currentDay = progress.currentDay,
                        hasNextDay = progress.currentDay < totalDays,
                        successColor = successColor,
                        successSoft = successSoft,
                        onStartDayQuiz = onStartDayQuiz,
                        onNextDay = onNextDay
                    )
                }
            }

            itemsIndexed(dayWords, key = { _, w -> w.id }) { idx, entry ->
                WordStudyCard(
                    entry = entry,
                    indexInDay = idx,
                    isLearned = entry.id in progress.learnedIds,
                    isFavorite = entry.id in progress.favoriteIds,
                    hideMeaning = progress.hideMeanings && entry.id !in uiState.revealedMeaningIds,
                    openTranslations = uiState.openSentenceTranslations,
                    activeGloss = uiState.activeGloss,
                    onSpeak = onSpeak,
                    onToggleLearned = { onToggleLearned(entry.id) },
                    onToggleFavorite = { onToggleFavorite(entry.id) },
                    onRevealMeaning = { onRevealMeaning(entry.id) },
                    onTapSentenceWord = { sIdx, tIdx, text -> onTapSentenceWord(entry, sIdx, tIdx, text) },
                    onDismissGloss = onDismissGloss,
                    onToggleSentenceTranslation = { sIdx -> onToggleSentenceTranslation(entry.id, sIdx) },
                    dayNumber = progress.currentDay
                )
            }

            item {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = onPrevDay,
                        enabled = progress.currentDay > 1,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("← Önceki Gün")
                    }
                    Button(
                        onClick = onNextDay,
                        enabled = progress.currentDay < totalDays,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Sonraki 5 Kelime →")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun DayControlHeader(
    levelLabel: String,
    currentDay: Int,
    totalDays: Int,
    learnedCount: Int,
    dayTotal: Int,
    viewMode: StudyViewMode,
    hideMeanings: Boolean,
    slowSpeech: Boolean,
    onChangeViewMode: (StudyViewMode) -> Unit,
    onToggleHideMeanings: () -> Unit,
    onToggleSlowSpeech: () -> Unit,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CefrBadge(levelLabel)
                    Column {
                        Text(
                            text = "Gün $currentDay / $totalDays",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Bugün: $learnedCount / $dayTotal kelime",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("day_progress_text")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onPrevDay,
                        enabled = currentDay > 1,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.testTag("prev_day_btn")
                    ) {
                        Text("←", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onNextDay,
                        enabled = currentDay < totalDays,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.testTag("next_day_btn")
                    ) {
                        Text("Sonraki 5 →", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { learnedCount.toFloat() / dayTotal.coerceAtLeast(1).toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp)),
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(Modifier.height(10.dp))

            // Mode & study option chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = viewMode == StudyViewMode.SWIPE,
                    onClick = {
                        onChangeViewMode(
                            if (viewMode == StudyViewMode.SWIPE) StudyViewMode.LIST else StudyViewMode.SWIPE
                        )
                    },
                    label = {
                        Text(
                            if (viewMode == StudyViewMode.SWIPE) "Kaydır" else "Liste",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (viewMode == StudyViewMode.SWIPE) Icons.Rounded.Swipe else Icons.AutoMirrored.Rounded.ViewList,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("toggle_view_mode_chip")
                )

                FilterChip(
                    selected = hideMeanings,
                    onClick = onToggleHideMeanings,
                    label = { Text("Gizle", style = MaterialTheme.typography.labelSmall) }
                )

                FilterChip(
                    selected = slowSpeech,
                    onClick = onToggleSlowSpeech,
                    label = { Text("Yavaş Ses", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}

@Composable
private fun CompletionCard(
    currentDay: Int,
    hasNextDay: Boolean,
    successColor: Color,
    successSoft: Color,
    onStartDayQuiz: () -> Unit,
    onNextDay: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("day_completion_banner"),
        color = successSoft,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, successColor)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Tebrikler! Gün $currentDay tamamlandı.",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = successColor
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Günün kelimeleriyle kısa test çözebilir veya sonraki 5 kelimeye geçebilirsin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onStartDayQuiz, shape = RoundedCornerShape(10.dp)) {
                    Text("Günün Testi")
                }
                if (hasNextDay) {
                    OutlinedButton(onClick = onNextDay, shape = RoundedCornerShape(10.dp)) {
                        Text("Sonraki 5 Kelime →")
                    }
                }
            }
        }
    }
}
