package com.efina.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.efina.app.domain.model.Achievement
import com.efina.app.domain.model.HeatmapDay
import com.efina.app.ui.components.BadgeTone
import com.efina.app.ui.components.BadgeToastHost
import com.efina.app.ui.components.ContentWidth
import com.efina.app.ui.components.LoadingList
import com.efina.app.ui.components.PillTag
import com.efina.app.ui.components.WidthCapped
import com.efina.app.ui.theme.EfinaCorners
import com.efina.app.ui.theme.EfinaShapes
import com.efina.app.ui.theme.EfinaType
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onNavigateBack: () -> Unit,
    onNavigateToSettings: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile", style = EfinaType.titleLargeEmphasized) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = { TextButton(onClick = onNavigateToSettings) { Text("Settings") } },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { inner ->
        WidthCapped(ContentWidth.List, Modifier.padding(inner)) {
            if (state.loading) {
                LoadingList(rows = 6, modifier = Modifier.padding(16.dp))
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        val s = state.stats
                        val user = state.user
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = EfinaCorners.media,
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    user?.name?.takeIf { it.isNotBlank() } ?: "You",
                                    style = EfinaType.titleLargeEmphasized,
                                )
                                user?.email?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(12.dp))
                                if (s != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Level ${s.level}", style = EfinaType.titleMediumEmphasized)
                                        Spacer(Modifier.width(8.dp))
                                        s.tier?.takeIf { it.isNotBlank() }?.let { PillTag(it) }
                                        Spacer(Modifier.width(8.dp))
                                        Icon(Icons.Default.LocalFireDepartment, contentDescription = "Streak",
                                            tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        Text(" ${s.activeStreak} day streak",
                                            style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { s.xpProgressPercent.coerceIn(0, 100) / 100f },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(EfinaCorners.pill),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "${s.xp} XP · ${s.xpToNextLevel} to next level · ${s.totalTransactions} transactions",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (state.heatmap.isNotEmpty()) {
                        item { SectionTitle("Activity") }
                        item { HeatmapGrid(state.heatmap) }
                    }

                    if (state.achievements.isNotEmpty()) {
                        item { SectionTitle("Achievements") }
                        items(state.achievements, key = { it.id }) { a ->
                            AchievementRow(a, onClick = { viewModel.markSeen(a.id) })
                        }
                    }

                    if (state.leaderboard.isNotEmpty()) {
                        item { SectionTitle("Leaderboard") }
                        val mine = state.user?.id
                        items(state.leaderboard.take(5), key = { it.rank }) { e ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("#${e.rank}", style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.width(36.dp))
                                Text(e.name, modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (e.userId == mine) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface)
                                Text("${e.xp} XP · Lv ${e.level}", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    if (state.xpHistory.isNotEmpty()) {
                        item { SectionTitle("XP history") }
                        items(state.xpHistory, key = { it.id }) { e ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(e.source ?: "XP", style = MaterialTheme.typography.bodyMedium)
                                    e.createdAt?.let {
                                        Text(it.take(10), style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(if (e.amount >= 0) "+${e.amount}" else "${e.amount}",
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
        BadgeToastHost(message = state.error, tone = BadgeTone.Error, onDismissed = viewModel::clearError)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = EfinaType.titleMediumEmphasized, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun AchievementRow(a: Achievement, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.EmojiEvents, contentDescription = null,
            tint = if (a.achieved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.bodyMedium)
            a.description?.let {
                Text(it, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            if (!a.achieved && a.target > 0) {
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (a.progress.toFloat() / a.target).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(EfinaCorners.pill),
                )
                Text("${a.progress}/${a.target}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(onClick = onClick) { Text(if (a.achieved) "Seen" else "Mark seen") }
    }
}

/** Last ~26 weeks as columns of day cells (GitHub-style), server heatmap joined by date. */
@Composable
private fun HeatmapGrid(days: List<HeatmapDay>) {
    val byDate = days.associateBy { it.date.take(10) }
    val today = LocalDate.now()
    val start = today.minusWeeks(26).with(java.time.DayOfWeek.MONDAY)
    val cells = rememberCells(start, today)
    val maxCount = days.maxOfOrNull { it.count } ?: 1
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            cells.chunked(7).forEach { week ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    week.forEach { date ->
                        val count = byDate[date.toString()]?.count ?: 0
                        val alpha = when {
                            count == 0 -> 0.12f
                            maxCount <= 1 -> 0.9f
                            else -> 0.25f + 0.75f * (count.toFloat() / maxCount)
                        }
                        Box(
                            Modifier.size(12.dp).clip(EfinaShapes.small)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "${days.sumOf { it.count }} transactions in the last 26 weeks",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun rememberCells(start: LocalDate, today: LocalDate): List<LocalDate> {
    val out = mutableListOf<LocalDate>()
    var d = start
    while (!d.isAfter(today)) { out += d; d = d.plusDays(1) }
    return out
}
