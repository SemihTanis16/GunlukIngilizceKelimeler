package com.oxford3000.daily.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oxford3000.daily.data.QuizMode
import com.oxford3000.daily.data.QuizSource
import com.oxford3000.daily.ui.OxfordUiState
import com.oxford3000.daily.ui.theme.ErrorRedDark
import com.oxford3000.daily.ui.theme.ErrorRedLight
import com.oxford3000.daily.ui.theme.ErrorRedSoftDark
import com.oxford3000.daily.ui.theme.ErrorRedSoftLight
import com.oxford3000.daily.ui.theme.SuccessGreenDark
import com.oxford3000.daily.ui.theme.SuccessGreenLight
import com.oxford3000.daily.ui.theme.SuccessGreenSoftDark
import com.oxford3000.daily.ui.theme.SuccessGreenSoftLight

@Composable
fun QuizScreen(
    uiState: OxfordUiState,
    onStartQuiz: (QuizSource) -> Unit,
    onAnswer: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    onRestartQuiz: () -> Unit,
    onRetryWrongWords: () -> Unit,
    onResetQuiz: () -> Unit,
    onGoToToday: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val quiz = uiState.quizState
    val isDark = isSystemInDarkTheme()
    val successColor = if (isDark) SuccessGreenDark else SuccessGreenLight
    val successSoft = if (isDark) SuccessGreenSoftDark else SuccessGreenSoftLight
    val errorColor = if (isDark) ErrorRedDark else ErrorRedLight
    val errorSoft = if (isDark) ErrorRedSoftDark else ErrorRedSoftLight

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (quiz == null) {
            // Quiz launcher
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Kısa Tekrar Testi",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Kelimeleri pekiştirmek için hangi listeden test çözmek istersin?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))

                    QuizModeChoiceCard(
                        title = "Gün ${uiState.progress.currentDay} Kelimeleri",
                        subtitle = "Bugünün 5 kelimesiyle hızlı 5 soruluk test",
                        enabled = uiState.currentDayWords.isNotEmpty(),
                        tag = "quiz_launch_day",
                        onClick = { onStartQuiz(QuizSource.DAY) }
                    )
                    Spacer(Modifier.height(10.dp))
                    val favCount = uiState.favoriteWords.size
                    QuizModeChoiceCard(
                        title = "Favori Kelimeler ($favCount)",
                        subtitle = if (favCount > 0) "Zorlandığın kelimeleri tekrar et" else "Önce yıldız simgesiyle favori kelime ekle",
                        enabled = favCount > 0,
                        tag = "quiz_launch_fav",
                        onClick = { onStartQuiz(QuizSource.FAVORITES) }
                    )
                    Spacer(Modifier.height(10.dp))
                    val learnedCount = uiState.learnedWords.size
                    QuizModeChoiceCard(
                        title = "Öğrendiklerim ($learnedCount)",
                        subtitle = if (learnedCount > 0) "Öğrendiğin kelimelerden rastgele 5 soru" else "Önce kelimeleri 'Öğrendim' olarak işaretle",
                        enabled = learnedCount > 0,
                        tag = "quiz_launch_learned",
                        onClick = { onStartQuiz(QuizSource.LEARNED) }
                    )
                }
            }
            return
        }

        if (quiz.isFinished) {
            val total = quiz.questions.size.coerceAtLeast(1)
            val pct = (quiz.score * 100) / total
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (quiz.wrongWords.isEmpty()) successSoft else MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(
                            2.dp,
                            if (quiz.wrongWords.isEmpty()) successColor else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.size(88.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${quiz.score} / $total",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (quiz.wrongWords.isEmpty()) successColor else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = when {
                            pct >= 80 -> "Harika Gidiyorsun!"
                            pct >= 50 -> "İyi Çalışma!"
                            else -> "Biraz Daha Tekrar Edelim"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${quiz.sourceLabel} testinde %$pct başarı sağladın.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (quiz.wrongWords.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = errorSoft,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, errorColor)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = errorColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Yanlış Yaptığın Kelimeler (${quiz.wrongWords.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = errorColor
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                quiz.wrongWords.forEachIndexed { idx, w ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = w.word,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = w.tr,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (idx < quiz.wrongWords.lastIndex) {
                                        HorizontalDivider(color = errorColor.copy(alpha = 0.25f))
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onRetryWrongWords,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = errorColor,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quiz_retry_wrong_btn")
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Yanlışları Tekrar Çöz (${quiz.wrongWords.size})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRestartQuiz, shape = RoundedCornerShape(10.dp)) {
                            Text("Tekrar Çöz")
                        }
                        OutlinedButton(onClick = onResetQuiz, shape = RoundedCornerShape(10.dp)) {
                            Text("Başka Test")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onGoToToday, shape = RoundedCornerShape(10.dp)) {
                        Text("Kelimelere Dön")
                    }
                }
            }
            return
        }

        // Active question card
        val q = quiz.questions[quiz.currentIndex]
        val qNum = quiz.currentIndex + 1
        val total = quiz.questions.size
        val selectedOption = quiz.selectedOptionIndex?.let { q.options.getOrNull(it) }
        val correctOption = q.options.firstOrNull { it.isCorrect }
        val wasCorrect = quiz.answered && selectedOption?.isCorrect == true
        val wasWrong = quiz.answered && selectedOption != null && !selectedOption.isCorrect

        // Shake animation triggered whenever the user picks a wrong answer
        val shakeOffset = remember(quiz.currentIndex) { Animatable(0f) }
        LaunchedEffect(quiz.currentIndex, quiz.answered) {
            if (wasWrong) {
                val offsets = listOf(-18f, 18f, -14f, 14f, -8f, 8f, -4f, 4f, 0f)
                for (target in offsets) {
                    shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 38))
                }
            } else {
                shakeOffset.snapTo(0f)
            }
        }

        val cardBorderColor = when {
            wasWrong -> errorColor
            wasCorrect -> successColor
            else -> MaterialTheme.colorScheme.outline
        }
        val cardBorderWidth = when {
            wasWrong -> 2.dp
            wasCorrect -> 1.5.dp
            else -> 1.dp
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(cardBorderWidth, cardBorderColor)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = quiz.sourceLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Soru $qNum / $total · Doğru: ${quiz.score}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (qNum - 1).toFloat() / total.coerceAtLeast(1).toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    text = if (q.mode == QuizMode.EN_TO_TR) {
                        "Bu İngilizce kelimenin Türkçe karşılığı nedir?"
                    } else {
                        "Bu Türkçe anlamın İngilizce karşılığı hangisidir?"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = q.prompt,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    if (q.mode == QuizMode.EN_TO_TR) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = { onSpeak(q.target.spokenWord) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Dinle",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (q.contextSentence.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = q.contextSentence,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Symmetric 2x2 options grid
                val rows = q.options.chunked(2)
                rows.forEachIndexed { rowIdx, rowOpts ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowOpts.forEachIndexed { colIdx, opt ->
                            val optIdx = rowIdx * 2 + colIdx
                            val isSelected = quiz.selectedOptionIndex == optIdx
                            val isWrongChoice = quiz.answered && isSelected && !opt.isCorrect
                            val isCorrectChoice = quiz.answered && opt.isCorrect
                            val isDimmed = quiz.answered && !opt.isCorrect && !isSelected

                            val bgColor = when {
                                isCorrectChoice -> successSoft
                                isWrongChoice -> errorSoft
                                else -> MaterialTheme.colorScheme.background
                            }
                            val borderColor = when {
                                isCorrectChoice -> successColor
                                isWrongChoice -> errorColor
                                else -> MaterialTheme.colorScheme.outline
                            }
                            val borderWidth = when {
                                isWrongChoice -> 2.5.dp
                                isCorrectChoice -> 2.dp
                                else -> 1.2.dp
                            }
                            val textColor = when {
                                isCorrectChoice -> successColor
                                isWrongChoice -> errorColor
                                else -> MaterialTheme.colorScheme.onSurface
                            }

                            OutlinedButton(
                                onClick = { onAnswer(optIdx) },
                                enabled = !quiz.answered,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = bgColor,
                                    contentColor = textColor,
                                    disabledContainerColor = bgColor,
                                    disabledContentColor = textColor
                                ),
                                border = BorderStroke(borderWidth, borderColor),
                                modifier = Modifier
                                    .weight(1f)
                                    .alpha(if (isDimmed) 0.55f else 1f)
                                    .graphicsLayer {
                                        if (isWrongChoice) {
                                            translationX = shakeOffset.value
                                        }
                                    }
                                    .testTag("quiz_opt_$optIdx")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (isCorrectChoice) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Doğru şık",
                                            tint = successColor,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .padding(end = 2.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    } else if (isWrongChoice) {
                                        Icon(
                                            imageVector = Icons.Rounded.Cancel,
                                            contentDescription = "Yanlış şık",
                                            tint = errorColor,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .padding(end = 2.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = opt.label,
                                        fontWeight = if (isCorrectChoice || isWrongChoice) FontWeight.Bold else FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                    if (rowIdx < rows.lastIndex) Spacer(Modifier.height(8.dp))
                }

                if (quiz.answered) {
                    Spacer(Modifier.height(16.dp))
                    if (wasWrong) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { translationX = shakeOffset.value }
                                .testTag("quiz_wrong_banner"),
                            color = errorSoft,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(2.dp, errorColor)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = "Yanlış cevap",
                                        tint = errorColor,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Text(
                                        text = "Yanlış Cevap!",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = errorColor
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Senin seçimin: ${selectedOption?.label.orEmpty()}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = errorColor
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Doğru cevap: ${correctOption?.label.orEmpty()}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = successColor
                                )
                                Spacer(Modifier.height(8.dp))
                                HorizontalDivider(color = errorColor.copy(alpha = 0.25f))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "${q.target.word} (${q.target.posTr}) = ${q.target.tr}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                q.target.sentences.firstOrNull()?.let { s ->
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${s.en} — ${s.tr}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quiz_correct_banner"),
                            color = successSoft,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, successColor)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Doğru cevap",
                                        tint = successColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = "Harika, Doğru Cevap!",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = successColor
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "${q.target.word} (${q.target.posTr}) = ${q.target.tr}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                q.target.sentences.firstOrNull()?.let { s ->
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${s.en} — ${s.tr}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onNextQuestion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quiz_next_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (qNum < total) "Sonraki Soru →" else "Sonucu Gör")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizModeChoiceCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
