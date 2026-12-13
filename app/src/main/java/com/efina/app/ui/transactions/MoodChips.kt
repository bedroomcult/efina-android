package com.efina.app.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Web keys (TransactionModal.jsx MOOD_CONFIG / moodService.ts). Emoji is the label glyph. */
val TRANSACTION_MOODS: List<Pair<String, String>> = listOf(
    "necessity" to "✅ Necessity",
    "impulsive" to "💸 Impulsive",
    "stressBuy" to "😫 Stress-buy",
    "investment" to "📈 Investment",
    "gift" to "🎁 Gift",
    "leisure" to "🎭 Leisure",
    "other" to "✨ Other",
)

fun moodLabel(key: String?): String? =
    TRANSACTION_MOODS.firstOrNull { it.first == key }?.second?.substringAfter(' ') ?: key

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodPickerChips(selected: String?, onSelect: (String?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TRANSACTION_MOODS.forEach { (key, label) ->
            FilterChip(
                selected = selected == key,
                onClick = { onSelect(if (selected == key) null else key) },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
                modifier = Modifier.padding(0.dp),
            )
        }
    }
}
