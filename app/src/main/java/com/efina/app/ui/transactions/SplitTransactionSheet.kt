package com.efina.app.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.efina.app.domain.model.Category
import com.efina.app.domain.model.SplitTransactionRequest
import com.efina.app.domain.model.Transaction
import com.efina.app.ui.components.CategoryPickerSheet
import com.efina.app.ui.components.DateTimeField
import com.efina.app.ui.components.categoryLabel
import com.efina.app.ui.components.formatMoney
import com.efina.app.ui.theme.EfinaCorners
import com.efina.app.ui.theme.EfinaType

/**
 * Split one transaction into two rows (web TransactionModal split mode).
 * Server does the arithmetic atomically; here we only collect amount, category,
 * description, date and (expense only) mood. Remaining stays on the original.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitTransactionSheet(
    transaction: Transaction,
    categories: List<Category>,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSplit: (SplitTransactionRequest) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var description by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(transaction.date.take(10)) }
    var time by remember { mutableStateOf(transaction.date.drop(11).take(8).ifBlank { "00:00:00" }) }
    var mood by remember { mutableStateOf<String?>(null) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val selectable = categories.filter {
        it.type == null || it.type.equals(transaction.type.value, true)
    }
    val chosen = selectable.firstNotNullOfOrNull { root ->
        if (root.id == categoryId) root else root.children.firstOrNull { it.id == categoryId }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Split transaction", style = EfinaType.titleLargeEmphasized)
            Text(
                "Splitting ${formatMoney(kotlin.math.abs(transaction.amount), transaction.currency)} — the rest stays as-is.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Split amount") },
                shape = EfinaCorners.menu,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Category", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(
                onClick = { showCategoryPicker = true },
                shape = EfinaCorners.menu,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = chosen?.let {
                        categoryLabel(selectable.firstOrNull { r -> r.id == it.parentId }, it)
                    } ?: "Same as original",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (chosen == null) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Show categories",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (showCategoryPicker) {
                CategoryPickerSheet(
                    roots = selectable,
                    selectedId = categoryId,
                    onSelect = { categoryId = it.id; showCategoryPicker = false },
                    onDismiss = { showCategoryPicker = false },
                )
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                shape = EfinaCorners.menu,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            DateTimeField(date = date, time = time, onDate = { date = it }, onTime = { time = it })

            if (transaction.type == com.efina.app.domain.model.TransactionType.EXPENSE) {
                Text("Mood", style = MaterialTheme.typography.labelLarge)
                MoodPickerChips(selected = mood, onSelect = { mood = it })
            }

            (localError ?: error)?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, shape = EfinaCorners.menu, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val parsed = amountText.toDoubleOrNull()
                        localError = when {
                            parsed == null || parsed <= 0.0 -> "Enter a split amount greater than zero"
                            parsed >= kotlin.math.abs(transaction.amount) ->
                                "Split amount must be less than the original amount"
                            else -> null
                        }
                        if (localError == null) {
                            val dateTime = if (time.length == 5) "$date${'T'}$time:00" else "$date${'T'}$time"
                            onSplit(
                                SplitTransactionRequest(
                                    splitAmount = parsed!!,
                                    categoryId = categoryId,
                                    description = description.ifBlank { null },
                                    date = dateTime,
                                    mood = if (transaction.type == com.efina.app.domain.model.TransactionType.EXPENSE) mood else null,
                                )
                            )
                        }
                    },
                    enabled = !saving,
                    shape = EfinaCorners.menu,
                    modifier = Modifier.weight(1f),
                ) {
                    if (saving) CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                    else Text("Split")
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
