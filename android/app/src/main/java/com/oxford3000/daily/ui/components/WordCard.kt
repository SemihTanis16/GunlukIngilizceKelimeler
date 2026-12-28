package com.oxford3000.daily.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oxford3000.daily.data.OxfordDataset
import com.oxford3000.daily.data.OxfordRepository
import com.oxford3000.daily.data.SentencePair
import com.oxford3000.daily.data.WordEntry
import com.oxford3000.daily.data.WordGloss
import com.oxford3000.daily.ui.theme.SuccessGreenDark
import com.oxford3000.daily.ui.theme.SuccessGreenLight
import com.oxford3000.daily.ui.theme.WarningAmberDark
import com.oxford3000.daily.ui.theme.WarningAmberLight

@Composable
fun CefrBadge(level: String, modifier: Modifier = Modifier) {
    val isDark = isSystemInDarkTheme()
    val (bg, fg) = when (level) {
        "A1" -> if (isDark) Color(0xFF173123) to Color(0xFF86EFAC) else Color(0xFFDCFCE7) to Color(0xFF166534)
        "A2" -> if (isDark) Color(0xFF153042) to Color(0xFF7DD3FC) else Color(0xFFE0F2FE) to Color(0xFF075985)
        "B1" -> if (isDark) Color(0xFF3A2D12) to Color(0xFFFCD34D) else Color(0xFFFEF3C7) to Color(0xFF92400E)
        else -> if (isDark) Color(0xFF3B192A) to Color(0xFFF9A8D4) else Color(0xFFFCE7F3) to Color(0xFF9D174D)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = level,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun WordStudyCard(
    entry: WordEntry,
    indexInDay: Int?,
    isLearned: Boolean,
    isFavorite: Boolean,
    hideMeaning: Boolean,
    openTranslations: Set<String>,
    activeGloss: WordGloss?,
    onSpeak: (String) -> Unit,
    onToggleLearned: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRevealMeaning: () -> Unit,
    onTapSentenceWord: (sentenceIdx: Int, tokenIdx: Int, tokenText: String) -> Unit,
    onDismissGloss: () -> Unit,
    onToggleSentenceTranslation: (sentenceIdx: Int) -> Unit,
    modifier: Modifier = Modifier,
    dayNumber: Int = (entry.id - 1) / OxfordDataset.WORDS_PER_DAY + 1
) {
    val isDark = isSystemInDarkTheme()
    val successColor = if (isDark) SuccessGreenDark else SuccessGreenLight
    val warningColor = if (isDark) WarningAmberDark else WarningAmberLight

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("word_card_${entry.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isLearned) 1.5.dp else 1.dp,
            color = if (isLearned) successColor else MaterialTheme.colorScheme.outline
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Top metadata + actions row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (indexInDay != null) "#${indexInDay + 1}" else "Gün $dayNumber",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CefrBadge(entry.level)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = entry.posTr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("fav_btn_${entry.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (isFavorite) "Favorilerden çıkar" else "Favorilere ekle",
                        tint = if (isFavorite) warningColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (entry.hint.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Anlam ayrımı: ${entry.hint}",
                    style = MaterialTheme.typography.labelSmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))

            // Word headline + Audio button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = entry.word,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        onClick = { onSpeak(entry.spokenWord) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("speak_word_${entry.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "${entry.word} telaffuzunu dinle",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Turkish meaning box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (hideMeaning) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onRevealMeaning)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("reveal_meaning_${entry.id}")
                    ) {
                        Text(
                            text = "Türkçe anlamını görmek için dokun",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Türkçe: ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = entry.tr,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Sentences section header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ÖRNEK CÜMLELER",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Anlamı için kelimelere dokun",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(8.dp))

            entry.sentences.forEachIndexed { sIdx, pair ->
                val sentenceKey = "${entry.id}_$sIdx"
                InteractiveSentenceBox(
                    entry = entry,
                    sentenceIdx = sIdx,
                    pair = pair,
                    isTranslated = sentenceKey in openTranslations,
                    activeGloss = activeGloss?.takeIf { it.sentenceKey == sentenceKey },
                    onTapWord = { tIdx, text -> onTapSentenceWord(sIdx, tIdx, text) },
                    onDismissGloss = onDismissGloss,
                    onToggleTranslation = { onToggleSentenceTranslation(sIdx) },
                    onSpeak = onSpeak
                )
                if (sIdx < entry.sentences.lastIndex) {
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(14.dp))

            // Bottom thumb-friendly "Öğrendim" button
            if (isLearned) {
                Button(
                    onClick = onToggleLearned,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("learned_btn_${entry.id}"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = successColor,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Öğrendim", fontWeight = FontWeight.SemiBold)
                }
            } else {
                OutlinedButton(
                    onClick = onToggleLearned,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("learned_btn_${entry.id}"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Öğrendim İşaretle", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveSentenceBox(
    entry: WordEntry,
    sentenceIdx: Int,
    pair: SentencePair,
    isTranslated: Boolean,
    activeGloss: WordGloss?,
    onTapWord: (tokenIdx: Int, tokenText: String) -> Unit,
    onDismissGloss: () -> Unit,
    onToggleTranslation: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val tokens = remember(pair.en) { OxfordRepository.tokenizeSentence(pair.en) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    // Group punctuation with the preceding word so punctuation never wraps awkwardly onto a new line
    val displayItems = remember(tokens) {
        val items = mutableListOf<Triple<Int, String, String>>() // tokenIdx, wordText, trailingPunct
        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]
            if (tok.isWord) {
                var punct = ""
                if (i + 1 < tokens.size && !tokens[i + 1].isWord) {
                    val rawSep = tokens[i + 1].text.trim()
                    if (rawSep.isNotEmpty()) punct = rawSep
                }
                items.add(Triple(i, tok.text, punct))
            }
            i++
        }
        items
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                displayItems.forEach { (tokIdx, wordText, punct) ->
                    val isTarget = remember(wordText, entry.word) {
                        OxfordRepository.isTargetToken(wordText, entry.word)
                    }
                    val wordKey = "${entry.id}_${sentenceIdx}_$tokIdx"
                    val isActive = activeGloss?.key == wordKey

                    Row(verticalAlignment = Alignment.Bottom) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when {
                                        isActive -> primaryColor
                                        isTarget -> primaryContainer
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { onTapWord(tokIdx, wordText) }
                                .drawBehind {
                                    if (!isActive) {
                                        val y = size.height - 2.dp.toPx()
                                        drawLine(
                                            color = if (isTarget) primaryColor else dotColor,
                                            start = Offset(2.dp.toPx(), y),
                                            end = Offset(size.width - 2.dp.toPx(), y),
                                            strokeWidth = if (isTarget) 2.dp.toPx() else 1.4.dp.toPx(),
                                            pathEffect = if (isTarget) null else PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
                                        )
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 3.dp)
                                .testTag("sent_word_${entry.id}_${sentenceIdx}_$tokIdx")
                        ) {
                            Text(
                                text = wordText,
                                fontSize = 16.sp,
                                fontWeight = if (isTarget || isActive) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    isActive -> onPrimary
                                    isTarget -> primaryColor
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        if (punct.isNotEmpty()) {
                            Text(
                                text = punct,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                    }
                }
            }

            // Inline tapped word meaning bar
            AnimatedVisibility(visible = activeGloss != null) {
                activeGloss?.let { gloss ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("word_gloss_bar_${entry.id}_$sentenceIdx"),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, primaryColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = gloss.wordText,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = " → ",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = gloss.meaning,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onSpeak(gloss.wordText) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Kelimeyi dinle",
                                        tint = primaryColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onDismissGloss,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Kapat",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Full sentence translation button + Listen button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleTranslation,
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isTranslated) primaryContainer else Color.Transparent,
                        contentColor = if (isTranslated) primaryColor else MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isTranslated) primaryColor else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("translate_btn_${entry.id}_$sentenceIdx")
                ) {
                    Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isTranslated) "Çeviriyi Gizle" else "Cümlenin Tamamını Çevir",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = { onSpeak(pair.en) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Dinle", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Full Turkish sentence translation panel
            AnimatedVisibility(visible = isTranslated) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(primaryContainer)
                        .border(1.dp, primaryColor.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 11.dp, vertical = 9.dp)
                        .testTag("sentence_tr_${entry.id}_$sentenceIdx"),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "TR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryColor,
                        modifier = Modifier.padding(top = 2.dp, end = 8.dp)
                    )
                    Text(
                        text = pair.tr,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
