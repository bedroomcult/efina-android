package com.efina.app.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.efina.app.ui.components.charts.CashFlowLineChart
import com.efina.app.ui.components.charts.CashFlowPoint
import com.efina.app.ui.components.charts.MonthlyBarsChart
import com.efina.app.ui.components.*
import com.efina.app.ui.theme.EfinaCorners
import com.efina.app.ui.theme.EfinaSemantic
import com.efina.app.ui.theme.EfinaType
import com.efina.app.ui.theme.LocalMoneyPalette
import androidx.compose.foundation.layout.BoxWithConstraints
import com.efina.app.ui.components.ContentWidth
import com.efina.app.ui.theme.RevealLatch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(viewModel: StatsViewModel = hiltViewModel(),
    syncViewModel: com.efina.app.ui.sync.SyncStatusViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val listState = rememberLazyListState()
    BindDockToList(listState)
    // Marks this screen as having played its entrance, so returning to the tab
    // does not replay the staggered reveal.
    RevealLatch.currentScreen = "stats"

    // Width cap from design.md §11, applied to the Scaffold's own modifier so the
    // content lambda and its early returns are untouched.
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val side = ((maxWidth - ContentWidth.List.max.dp) / 2).coerceAtLeast(0.dp)
    Scaffold(
        modifier = Modifier.padding(horizontal = side),
        topBar = {
            TopAppBar(
                title = { Text("Statistics", style = EfinaType.titleLargeEmphasized, color = MaterialTheme.colorScheme.onSurface) }
            )
        },
    ) { padding ->
        if (state.fatalError) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                ErrorState(message = state.error ?: "Could not load statistics.", onRetry = { viewModel.load(state.timeRange) })
            }
            return@Scaffold
        }

        if (state.loading) {
            LoadingList(rows = 6, modifier = Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }

        SyncPullToRefresh(syncViewModel) { LazyColumn(
            state = listState,
            modifier = Modifier.padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
        ) {
            // These figures are computed server-side, so offline they are a
            // snapshot. Saying when it was taken is the difference between
            // "this is old" and "this is wrong".
            item {
                val updated = state.lastUpdatedAt
                if (updated != null) {
                    Text(
                        text = "Insights updated ${relativeAge(updated)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            // Time-range segmented button filter (pill style matching expense|income|transfer)
            item {
                val selectedIndex = TimeRange.entries.indexOf(state.timeRange)
                val moneyColors = listOf(
                    LocalMoneyPalette.current.income,
                    LocalMoneyPalette.current.expense,
                    LocalMoneyPalette.current.transfer
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TimeRange.entries.forEachIndexed { index, range ->
                        val isSelected = index == selectedIndex
                        val accent = moneyColors[index]
                        val onAccent = if (accent.luminance() > 0.5f) Color.Black else Color.White
                        SegmentedButton(
                            selected = isSelected,
                            onClick = { viewModel.load(TimeRange.entries[index]) },
                            shape = SegmentedButtonDefaults.itemShape(index, TimeRange.entries.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = accent,
                                activeContentColor = onAccent,
                                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Text(
                                text = range.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) onAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(16.dp))
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        "Income", state.income, LocalMoneyPalette.current.income,
                        MaterialTheme.colorScheme.surfaceContainerLow, Modifier.weight(1f)
                    )
                    StatTile(
                        "Expense", state.expense, LocalMoneyPalette.current.expense,
                        MaterialTheme.colorScheme.surfaceContainerLow, Modifier.weight(1f)
                    )
                }
            }

            item {
                Spacer(Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = EfinaCorners.menu,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Net this month", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        AnimatedMoney(
                            amount = state.net,
                            style = EfinaType.amountMedium,
                            color = if (state.net >= 0) LocalMoneyPalette.current.income
                            else LocalMoneyPalette.current.expense
                        )
                        Text(
                            "Savings rate ${"%.0f".format(state.savingsRate)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = EfinaCorners.menu,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Cash flow", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        CashFlowLineChart(
                            points = state.chartPoints,
                            modifier = Modifier.fillMaxWidth().height(200.dp)
                        )
                    }
                }
            }

            if (state.monthlyStats.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = EfinaCorners.menu,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Last 6 months", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            MonthlyBarsChart(state.monthlyStats)
                        }
                    }
                }
            }

            if (state.health != null) {
                item {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = EfinaCorners.menu,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Financial health", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${state.health!!.score}/100",
                                style = EfinaType.amountMedium,
                                color = when {
                                    state.health!!.score >= 70 -> EfinaSemantic.safe
                                    state.health!!.score >= 40 -> EfinaSemantic.caution
                                    else -> MaterialTheme.colorScheme.error
                                }
                            )
                            state.health!!.factors.entries.take(4).forEach { (key, factor) ->
                                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                    Text(
                                        key.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        factor.value ?: factor.label ?: "${factor.score}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.byCategory.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    SectionHeader("Where it went")
                }
                items(state.byCategory) { slice ->
                    val max = state.byCategory.maxOf { it.total }.coerceAtLeast(1.0)
                    Column(Modifier.fillMaxWidth()) {
                        Row {
                            Text(
                                slice.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1
                            )
                            Text(
                                formatMoney(slice.total),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        val sliceTarget = (slice.total / max).toFloat().coerceIn(0f, 1f)
                        val sliceFilled by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = sliceTarget,
                            animationSpec = if (com.efina.app.ui.theme.EfinaMotion.enabled)
                                androidx.compose.animation.core.tween(
                                    durationMillis = 900,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                )
                            else androidx.compose.animation.core.tween(durationMillis = 0),
                            label = "categoryFill"
                        )
                        LinearProgressIndicator(
                            progress = { sliceFilled },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
            }

            if (state.budgetVsActual.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    SectionHeader("Budget vs actual")
                }
                items(state.budgetVsActual, key = { it.categoryId }) { b ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Row {
                            Text(
                                b.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1
                            )
                            Text(
                                "${formatMoney(b.spent)} / ${formatMoney(b.budget)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        val bvaTarget = (b.spent / b.budget.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
                        val bvaFilled by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = bvaTarget,
                            animationSpec = if (com.efina.app.ui.theme.EfinaMotion.enabled)
                                androidx.compose.animation.core.tween(
                                    durationMillis = 900,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                )
                            else androidx.compose.animation.core.tween(durationMillis = 0),
                            label = "budgetVsActualFill"
                        )
                        LinearProgressIndicator(
                            progress = { bvaFilled },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = if (b.spent > b.budget) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
            }

            if (state.forecast != null && state.forecast!!.points.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    SectionHeader("Forecast")
                }
                items(state.forecast!!.points.take(3)) { point ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(point.month, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f))
                        Text(
                            formatMoney(point.predictedExpense),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (state.achievements.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    SectionHeader("Achievements")
                }
                items(state.achievements.take(5)) { a ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(a.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                            a.description?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        if (a.achieved) PillTag("Unlocked")
                        else Text(
                            "${a.progress}/${a.target}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (state.leaderboard.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    SectionHeader("Leaderboard")
                }
                items(state.leaderboard) { entry ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Text(
                            "#${entry.rank}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(40.dp)
                        )
                        Text(
                            entry.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1
                        )
                        Text(
                            "${entry.xp} XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } }
    }
    }
}

@Composable
private fun StatTile(
    label: String,
    amount: Double,
    contentColor: androidx.compose.ui.graphics.Color,
    container: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(modifier.background(container, EfinaCorners.menu).padding(16.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        AnimatedMoney(amount = amount, style = EfinaType.amountSmall, color = contentColor)
    }
}


/** "just now", "5 min ago", "3 h ago", "2 d ago". */
private fun relativeAge(at: Long): String {
    val secs = ((System.currentTimeMillis() - at) / 1000).coerceAtLeast(0)
    return when {
        secs < 60 -> "just now"
        secs < 3600 -> "${secs / 60} min ago"
        secs < 86_400 -> "${secs / 3600} h ago"
        else -> "${secs / 86_400} d ago"
    }
}
