package com.oxford3000.daily.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oxford3000.daily.data.OxfordDataset
import com.oxford3000.daily.ui.OxfordUiState
import com.oxford3000.daily.ui.components.CefrBadge
import com.oxford3000.daily.ui.theme.SuccessGreenDark
import com.oxford3000.daily.ui.theme.SuccessGreenLight

@Composable
fun LibraryScreen(
    uiState: OxfordUiState,
    onQueryChange: (String) -> Unit,
    onLevelFilterChange: (String) -> Unit,
    onStatusFilterChange: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onJumpToDay: (Int) -> Unit
) {
    val dataset = uiState.dataset ?: return
    val learnedIds = uiState.progress.learnedIds
    val isDark = isSystemInDarkTheme()
    val successColor = if (isDark) SuccessGreenDark else SuccessGreenLight

    val levelStats = remember(dataset, learnedIds) {
        listOf("A1", "A2", "B1", "B2").map { lv ->
            val total = dataset.levelCounts[lv] ?: 0
            val done = dataset.words.count { it.level == lv && it.id in learnedIds }
            Triple(lv, done, total)
        }
    }

    val filtered = remember(
        dataset,
        learnedIds,
        uiState.libraryQuery,
        uiState.libraryLevelFilter,
        uiState.libraryStatusFilter
    ) {
        val q = uiState.libraryQuery.trim().lowercase()
        dataset.words.filter { w ->
            val levelOk = uiState.libraryLevelFilter == "ALL" || w.level == uiState.libraryLevelFilter
            val statusOk = when (uiState.libraryStatusFilter) {
                "LEARNED" -> w.id in learnedIds
                "TODO" -> w.id !in learnedIds
                else -> true
            }
            val queryOk = q.isEmpty() || w.word.lowercase().contains(q) || w.tr.lowercase().contains(q)
            levelOk && statusOk && queryOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // CEFR 2x2 progress overview
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            levelStats.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { (lv, done, total) ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CefrBadge(lv)
                                    Text(
                                        text = "$done / $total",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { done.toFloat() / total.coerceAtLeast(1).toFloat() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = uiState.libraryQuery,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("library_search_input"),
            placeholder = { Text("İngilizce veya Türkçe kelime ara (3.308 kelime)...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ALL" to "Tümü", "A1" to "A1", "A2" to "A2", "B1" to "B1", "B2" to "B2").forEach { (key, label) ->
                FilterChip(
                    selected = uiState.libraryLevelFilter == key,
                    onClick = { onLevelFilterChange(key) },
                    label = { Text(label) }
                )
            }
            listOf("ALL" to "Hepsi", "LEARNED" to "Öğrendiklerim", "TODO" to "Öğrenilecek").forEach { (key, label) ->
                FilterChip(
                    selected = uiState.libraryStatusFilter == key,
                    onClick = { onStatusFilterChange(key) },
                    label = { Text(label) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "${filtered.size} kelime bulundu",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("library_count_text")
        )
        Spacer(Modifier.height(6.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Aramana uygun kelime bulunamadı.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered, key = { it.id }) { word ->
                        val dayNum = dataset.dayNumberForWord(word.id)
                        val isLearned = word.id in learnedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CefrBadge(word.level)
                                    Text(
                                        text = word.word,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isLearned) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Öğrenildi",
                                            tint = successColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${word.tr} · ${word.posTr}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onSpeak(word.spokenWord) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Dinle",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                OutlinedButton(
                                    onClick = { onJumpToDay(dayNum) },
                                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Gün $dayNum", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}
