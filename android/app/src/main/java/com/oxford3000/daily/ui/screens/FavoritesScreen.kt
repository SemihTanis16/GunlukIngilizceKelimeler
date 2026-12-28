package com.oxford3000.daily.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oxford3000.daily.data.WordEntry
import com.oxford3000.daily.ui.OxfordUiState
import com.oxford3000.daily.ui.components.WordStudyCard

@Composable
fun FavoritesScreen(
    uiState: OxfordUiState,
    onSpeak: (String) -> Unit,
    onToggleLearned: (Int) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onRevealMeaning: (Int) -> Unit,
    onTapSentenceWord: (WordEntry, Int, Int, String) -> Unit,
    onDismissGloss: () -> Unit,
    onToggleSentenceTranslation: (Int, Int) -> Unit,
    onStartFavoritesQuiz: () -> Unit,
    onGoToToday: () -> Unit
) {
    val favorites = uiState.favoriteWords

    if (favorites.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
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
                    Icon(
                        imageVector = Icons.Rounded.StarBorder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Henüz favori kelimen yok",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Zorlandığın kelimelerin sağ üstündeki yıldız simgesine dokunarak tekrar listene ekleyebilirsin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onGoToToday, shape = RoundedCornerShape(10.dp)) {
                        Text("Günün Kelimelerine Git")
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Favoriler (${favorites.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tekrar etmek istediğin kelimeler",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onStartFavoritesQuiz, shape = RoundedCornerShape(10.dp)) {
                    Text("Test Çöz")
                }
            }
        }

        items(favorites, key = { it.id }) { entry ->
            WordStudyCard(
                entry = entry,
                indexInDay = null,
                isLearned = entry.id in uiState.progress.learnedIds,
                isFavorite = true,
                hideMeaning = uiState.progress.hideMeanings && entry.id !in uiState.revealedMeaningIds,
                openTranslations = uiState.openSentenceTranslations,
                activeGloss = uiState.activeGloss,
                onSpeak = onSpeak,
                onToggleLearned = { onToggleLearned(entry.id) },
                onToggleFavorite = { onToggleFavorite(entry.id) },
                onRevealMeaning = { onRevealMeaning(entry.id) },
                onTapSentenceWord = { sIdx, tIdx, text -> onTapSentenceWord(entry, sIdx, tIdx, text) },
                onDismissGloss = onDismissGloss,
                onToggleSentenceTranslation = { sIdx -> onToggleSentenceTranslation(entry.id, sIdx) },
                dayNumber = uiState.dataset?.dayNumberForWord(entry.id) ?: 1
            )
        }
    }
}
