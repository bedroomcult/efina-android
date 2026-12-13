package com.efina.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.efina.app.ui.theme.EfinaCorners
import com.efina.app.ui.theme.Haptic
import com.efina.app.ui.theme.rememberHaptics
import kotlinx.coroutines.delay

/**
 * Swipe-to-delete (end→start) / swipe-to-edit (start→end) row with deferred undo.
 *
 * Delete is DEFERRED: the row vanishes instantly, but the real delete (which sets
 * PENDING_DELETE and enqueues a queued mutation that flushes immediately) only
 * fires after a 5 s undo window. Undo therefore just un-hides the row — no
 * re-create call, no race with SyncWorker's flush. ponytail: screen-local hidden
 * set instead of a repository restore API that would need to un-delete a tombstone.
 *
 * The undo surface is the BadgeToast pill extended with an action (see
 * [UndoBadgeHost]); it sits above the dock like every other badge in the app.
 * Only one pending delete at a time — a second swipe commits the first early.
 */
class PendingDeleteManager(private val onCommit: (Long) -> Unit) {
    var pendingId by mutableStateOf<Long?>(null)
        private set
    var hiddenIds by mutableStateOf<Set<Long>>(emptySet())
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun begin(id: Long, label: String) {
        // Commit any previous pending delete early: one undo window at a time.
        pendingId?.let { commit(it) }
        hiddenIds = hiddenIds + id
        pendingId = id
        message = "$label deleted"
    }

    fun undo() {
        val id = pendingId ?: return
        hiddenIds = hiddenIds - id
        pendingId = null
        message = null
    }

    fun commit(id: Long) {
        if (pendingId == id) {
            pendingId = null
            message = null
        }
        hiddenIds = hiddenIds - id
        onCommit(id)
    }

    fun isHidden(id: Long) = id in hiddenIds
}

/**
 * Hosts the undo badge. Put in a Scaffold's snackbarHost slot:
 * `snackbarHost = { deleteManager.UndoHost() }` — but a screen's snackbarHost
 * slot already carries the error badge. Screens with both place this BELOW the
 * error host in composition order, e.g. stack them in a Box via
 * `Column { BadgeToastHost(...); manager.UndoHost() }`. Simpler: screens render
 * error badge and undo badge as siblings — the slot is a Box, both stack.
 */
@Composable
fun PendingDeleteManager.UndoHost() {
    val message = message ?: return
    val id = pendingId ?: return
    UndoBadge(
        message = message,
        onUndo = { undo() },
        onTimeout = { commit(id) }
    )
}

@Composable
fun UndoBadge(
    message: String,
    onUndo: () -> Unit,
    onTimeout: () -> Unit,
    durationMillis: Long = 5000
) {
    var visible by remember(message) { mutableStateOf(true) }
    LaunchedEffect(message) {
        delay(durationMillis)
        visible = false
        onTimeout()
    }
    if (!visible) return
    // Reuse the badge pill shape/placement so undo looks like every other toast.
    Box(
        Modifier.fillMaxSize().padding(bottom = DockClearance),
        contentAlignment = Alignment.BottomCenter
    ) {
        androidx.compose.material3.Surface(
            shape = EfinaCorners.pill,
            color = MaterialTheme.colorScheme.secondaryContainer,
            shadowElevation = 6.dp
        ) {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            ) {
                androidx.compose.material3.Text(
                    text = message,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(end = 8.dp),
                    maxLines = 1
                )
                androidx.compose.material3.TextButton(onClick = {
                    visible = false
                    onUndo()
                }) {
                    androidx.compose.material3.Text(
                        "Undo",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SwipeUndoRow(
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    onSwipeDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    val haptics = rememberHaptics()
    var trippedDelete by remember { mutableStateOf(false) }
    var trippedEdit by remember { mutableStateOf(false) }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onSwipeDelete() // parent hides the row immediately
                    true
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (onEdit != null) { onEdit(); true } else false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    // ponytail: reset after the action fires. Delete rows are hidden by the
    // parent before this animates; edit rows snap back on return.
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) dismissState.reset()
    }

    // Trip-point haptics: fire once as the threshold is crossed, either way.
    LaunchedEffect(dismissState.currentValue, dismissState.targetValue) {
        if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart && !trippedDelete) {
            trippedDelete = true
            haptics(Haptic.Selection)
        }
        if (dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd && !trippedEdit) {
            trippedEdit = true
            haptics(Haptic.Selection)
        }
        if (dismissState.targetValue == SwipeToDismissBoxValue.Settled) {
            trippedDelete = false
            trippedEdit = false
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = onEdit != null,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            SwipeBackground(
                direction = dismissState.dismissDirection,
                editEnabled = onEdit != null
            )
        }
    ) {
        content()
    }
}

@Composable
private fun SwipeBackground(direction: SwipeToDismissBoxValue, editEnabled: Boolean) {
    val isDelete = direction == SwipeToDismissBoxValue.EndToStart
    val isEdit = direction == SwipeToDismissBoxValue.StartToEnd && editEnabled
    val color: Color = when {
        isDelete -> MaterialTheme.colorScheme.errorContainer
        isEdit -> MaterialTheme.colorScheme.primaryContainer
        else -> Color.Transparent
    }
    val iconColor = when {
        isDelete -> MaterialTheme.colorScheme.onErrorContainer
        isEdit -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> Color.Transparent
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(color, EfinaCorners.menu)
            .padding(horizontal = 20.dp),
        contentAlignment = if (isDelete) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        if (isDelete || isEdit) {
            Icon(
                imageVector = if (isDelete) Icons.Filled.Delete else Icons.Filled.Edit,
                contentDescription = if (isDelete) "Delete" else "Edit",
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
