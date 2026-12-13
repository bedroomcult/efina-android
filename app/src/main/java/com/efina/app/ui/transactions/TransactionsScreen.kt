package com.efina.app.ui.transactions

import androidx.compose.animation.animateContentSize
import com.efina.app.ui.theme.EfinaMotion
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import com.efina.app.R
import com.efina.app.domain.model.Transaction
import com.efina.app.domain.model.TransactionType
import com.efina.app.ui.components.*
import com.efina.app.ui.theme.EfinaCorners
import com.efina.app.ui.theme.EfinaType
import com.efina.app.ui.theme.revealModifier
import com.efina.app.ui.theme.efinaAnimateItem
import com.efina.app.ui.theme.springClick
import com.efina.app.ui.components.ContentWidth
import com.efina.app.ui.components.WidthCapped
import com.efina.app.ui.theme.RevealLatch
import com.efina.app.ui.theme.Haptic
import com.efina.app.ui.theme.rememberHaptics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune

import com.efina.app.ui.theme.LocalMoneyPalette
import com.efina.app.ui.components.BadgeToastHost
import com.efina.app.ui.components.BadgeTone
import com.efina.app.ui.components.DockClearance
import com.efina.app.ui.components.SyncChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    onNavigateToCreate: () -> Unit,
    onNavigateToEdit: (Long) -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
    syncViewModel: com.efina.app.ui.sync.SyncStatusViewModel = hiltViewModel(),
    categoriesViewModel: com.efina.app.ui.categories.CategoriesViewModel = hiltViewModel(),
    pendingCount: Int = 0,
    syncing: Boolean = false,
    onOpenSyncSettings: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val pagedItems = viewModel.paged.collectAsLazyPagingItems()
    val haptics = rememberHaptics()
    // Marks this screen as having played its entrance, so returning to the tab
    // does not replay the staggered reveal. Set in an effect, not during
    // composition, to avoid mutating shared state in the composition pass.
    LaunchedEffect(Unit) { RevealLatch.currentScreen = "transactions" }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Transaction?>(null) }
    val deleteManager = remember(viewModel) { PendingDeleteManager { viewModel.delete(it) } }
    var detail by remember { mutableStateOf<Transaction?>(null) }
    var splitFrom by remember { mutableStateOf<Transaction?>(null) }
    val categoriesState by categoriesViewModel.state.collectAsState()
    val listState = rememberLazyListState()

    // A failed save is the one moment a user needs to notice without reading.
    var badge by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.error) {
        state.error?.let {
            haptics(Haptic.Reject)
            badge = it.lineSequence().first().take(48)
            viewModel.clearError()
        }
    }

    // Infinite scroll: request the next page when the last item is visible.
    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= state.transactions.size - 3 && state.hasMore && !state.loadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    Scaffold(
        snackbarHost = { Box { BadgeToastHost(badge, BadgeTone.Error) { badge = null }; deleteManager.UndoHost() } },
        topBar = {
            if (searchOpen) {
                SearchBar(
                    query = query,
                    onQueryChange = { query = it; viewModel.search(it) },
                    onSearch = { viewModel.search(it) },
                    active = false,
                    onActiveChange = {},
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    placeholder = { Text("Search transactions") },
                    trailingIcon = {
                        TextButton(onClick = {
                            searchOpen = false; query = ""; viewModel.search("")
                        }) { Text("Cancel") }
                    }
                ) {}
            } else {
                TopAppBar(
                    title = { Text("Transactions", style = EfinaType.titleLargeEmphasized) },
                    actions = {
                        // The user asked for a top-bar chip alongside the offline
                        // strip, so the pending count is visible from the list
                        // without opening Settings.
                        SyncChip(
                            pendingCount = pendingCount,
                            syncing = syncing,
                            onClick = onOpenSyncSettings,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                        IconButton(onClick = { searchOpen = true }) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                    }
                )
            }
        },
        // Lifted clear of the floating dock, which is drawn over the NavHost.
        floatingActionButton = {
            // Clears the floating dock, which is drawn over the NavHost.
            Box(Modifier.padding(bottom = DockClearance)) {
                FloatingActionButton(
                    onClick = onNavigateToCreate,
                    shape = EfinaCorners.menu
                ) { Icon(Icons.Default.Add, contentDescription = "Add transaction") }
            }
        }
    ) { padding ->

        WidthCapped(ContentWidth.List) { SyncPullToRefresh(syncViewModel) { Column(Modifier.fillMaxSize().padding(padding)) {
            TypeFilterRow(selected = state.filter.type) { viewModel.setType(it) }

            when {
                state.loading -> LoadingList(rows = 6, modifier = Modifier.padding(16.dp))
                state.isEmpty -> EmptyState(
                    title = "No transactions yet",
                    message = "Record your first income or expense to see it here."
                )
                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // `items(itemCount)` + `pagedItems[index]` is what actually
                    // drives Paging: reading by index is how LazyPagingItems
                    // learns it should fetch the next page. Iterating a snapshot
                    // list would show the first page and stop.
                    items(count = pagedItems.itemCount, key = { index -> pagedItems.peek(index)?.id ?: index }) { index ->
                        val tx = pagedItems[index]
                        if (tx == null) {
                            // Placeholder while the next page loads.
                            Box(
                                Modifier.fillMaxWidth().padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
                        } else if (!deleteManager.isHidden(tx.id)) {
                        SwipeUndoRow(
                            modifier = efinaAnimateItem(revealModifier(index)),
                            onEdit = { onNavigateToEdit(tx.id) },
                            onSwipeDelete = { haptics(Haptic.Confirm); deleteManager.begin(tx.id, tx.description ?: tx.categoryName ?: "Transaction") }
                        ) {
                            TransactionRow(
                                tx = tx,
                                // Tap opens the detail sheet rather than the edit form: most
                                // taps are "what was this?", and jumping into the form made
                                // looking cost an accidental edit.
                                onClick = { detail = tx },
                                onLongClick = { pendingDelete = tx },
                                currentUserId = state.currentUserId
                            )
                        }
                        }
                    }
                    item {
                        Text(
                            text = "Showing ${pagedItems.itemCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                        )
                    }
                }
            }
        } }
    
        }
    }

    detail?.let { tx ->
        TransactionDetailSheet(
            transaction = tx,
            onDismiss = { detail = null },
            onEdit = {
                detail = null
                onNavigateToEdit(tx.id)
            },
            onDelete = {
                // Reuse the existing confirmation instead of deleting straight from the
                // sheet: a transaction is financial history.
                detail = null
                pendingDelete = tx
            },
            onSplit = if (tx.transferPairId == null) {
                { detail = null; splitFrom = tx }
            } else null
        )
    }

    splitFrom?.let { tx ->
        SplitTransactionSheet(
            transaction = tx,
            categories = categoriesState.categories,
            saving = state.saving,
            error = state.error,
            onDismiss = { splitFrom = null },
            onSplit = { req ->
                viewModel.split(tx.id, req) { splitFrom = null; haptics(Haptic.Confirm) }
            }
        )
    }

    pendingDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete transaction?") },
            text = { Text("This reverses the balance change and cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(tx.id); haptics(Haptic.Confirm); pendingDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TypeFilterRow(selected: TransactionType?, onSelect: (TransactionType?) -> Unit) {
    val options = listOf(
        null to "All",
        TransactionType.EXPENSE to "Expense",
        TransactionType.INCOME to "Income",
        TransactionType.TRANSFER to "Transfer"
    )
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (type, label) ->
            FilterChip(
                selected = selected == type,
                onClick = { onSelect(type) },
                label = { Text(label) },
                shape = EfinaCorners.pill
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionRow(
    tx: Transaction,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    currentUserId: Long? = null
) {
    // springClick rather than Surface(onClick): the latter keeps its interaction
    // source private, so the press scale and focus ring cannot hook in. Long-press
    // stays on the combinedClickable inside springClick's caller.
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .springClick(EfinaCorners.menu, onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = EfinaCorners.menu
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Direction icon on the left, in the money colour for the type. The row
            // previously carried no visual marker, so income and expense were only
            // distinguishable by reading the sign on the amount at the far right.
            val money = LocalMoneyPalette.current
            val (tint, container, glyph) = when (tx.type) {
                TransactionType.INCOME ->
                    Triple(money.income, money.onIncome, Icons.Filled.ArrowDownward)
                TransactionType.EXPENSE ->
                    Triple(money.expense, money.onExpense, Icons.Filled.ArrowUpward)
                TransactionType.TRANSFER ->
                    Triple(money.transfer, money.onTransfer, Icons.Filled.SwapHoriz)
                TransactionType.ADJUSTMENT ->
                    Triple(
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        Icons.Filled.Tune
                    )
                else -> Triple(
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    Icons.Default.Add
                )
            }
            // While the write is queued the ring itself is the circle: the
            // filled disc fades out and a 36dp spinner takes its place, so the
            // pending state reads as the circle loading rather than as a badge
            // stuck on top of it. When the write lands the disc fades back in
            // with the direction icon inside.
            val discColor by animateColorAsState(
                targetValue = if (tx.pending) Color.Transparent else container,
                animationSpec = tween(if (EfinaMotion.enabled) 180 else 0),
                label = "disc",
            )
            Box(
                Modifier
                    .padding(end = 12.dp)
                    .size(36.dp)
                    .background(discColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val description = when (tx.type) {
                    TransactionType.INCOME -> "Income"
                    TransactionType.EXPENSE -> "Expense"
                    TransactionType.TRANSFER -> "Transfer"
                    TransactionType.ADJUSTMENT -> "Adjustment"
                    else -> throw IllegalStateException("Unknown transaction type: ${tx.type}")
                }
                val content: @Composable (Boolean) -> Unit = { pending ->
                    if (pending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            strokeWidth = 2.5.dp,
                            color = tint,
                        )
                    } else {
                        Icon(
                            imageVector = glyph,
                            contentDescription = description,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (EfinaMotion.enabled) {
                    AnimatedContent(
                        targetState = tx.pending,
                        transitionSpec = {
                            (fadeIn(tween(180)) +
                                scaleIn(initialScale = 0.6f, animationSpec = tween(180)))
                                .togetherWith(
                                    fadeOut(tween(120)) +
                                        scaleOut(targetScale = 0.6f, animationSpec = tween(120))
                                )
                        },
                        label = "pendingMorph",
                    ) { pending -> content(pending) }
                } else {
                    content(tx.pending)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    tx.description ?: tx.categoryName ?: "Untitled",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = formatDate(tx.date) +
                            (tx.accountName?.let { " · $it" } ?: stringResource(R.string.private_account)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    // Family badge: shown when a different family member created this row.
                    if (tx.creatorUserId != null && tx.creatorUserId != currentUserId) {
                        Spacer(Modifier.width(4.dp))
                        Box(
                            Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.family),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            AmountText(
                amount = tx.amount,
                type = tx.type,
                currency = tx.currency
            )
        }
    }
}
