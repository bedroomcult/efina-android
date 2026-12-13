package com.efina.app.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.efina.app.ui.accounts.AccountFormScreen
import com.efina.app.ui.accounts.AccountSharingScreen
import com.efina.app.ui.accounts.AccountsScreen
import com.efina.app.ui.accounts.AccountsViewModel
import com.efina.app.ui.auth.AuthViewModel
import com.efina.app.ui.auth.LoginScreen
import com.efina.app.ui.auth.PasswordResetScreen
import com.efina.app.ui.budgets.BudgetsScreen
import com.efina.app.ui.budgets.GoalsScreen
import com.efina.app.ui.categories.CategoriesScreen
import com.efina.app.ui.debts.DebtsScreen
import com.efina.app.ui.scheduled.ScheduledScreen
import com.efina.app.ui.family.FamilyScreen
import com.efina.app.ui.home.HomeScreen
import com.efina.app.ui.notifications.NotificationsScreen
import com.efina.app.ui.profile.ProfileScreen
import com.efina.app.ui.settings.DevicesScreen
import com.efina.app.ui.settings.SettingsScreen
import com.efina.app.ui.stats.StatsScreen
import com.efina.app.ui.transactions.TransactionFormScreen
import com.efina.app.ui.transactions.TransactionsScreen
import com.efina.app.ui.transactions.TransactionsViewModel
import com.efina.app.data.remote.DataEvents
import com.efina.app.ui.theme.EfinaTheme
import com.efina.app.ui.theme.ThemePreference
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.efina.app.ui.components.DockItem
import com.efina.app.ui.components.DockVisibility
import com.efina.app.ui.components.EfinaSideRail
import com.efina.app.ui.components.FloatingDock
import com.efina.app.ui.components.OfflineBanner
import com.efina.app.ui.components.ReauthBanner
import com.efina.app.ui.sync.SyncStatusViewModel
import com.efina.app.ui.conflicts.ConflictsScreen
import com.efina.app.ui.components.WIDE_LAYOUT_BREAKPOINT_DP
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import com.efina.app.ui.theme.EfinaMotion
import com.efina.app.ui.theme.accountIconBounds
import android.content.Intent
import android.net.Uri
import com.efina.app.ui.theme.SyncSystemBars
import com.efina.app.util.UpdateChecker

/**
 * Navigation graph.
 *
 * Routes mirror the web app's primary destinations (Dashboard, Transactions,
 * Statistics, Profile/Settings, Family) plus the money-path detail screens.
 * Budgets and Goals are top-level here rather than tabs, because the reference
 * design favours a short bottom bar; PARITY.md records that.
 */

/**
 * Re-reads a screen's data when a write happens anywhere in [domains].
 *
 * Every ViewModel loads once in `init`, and Android keeps that instance alive
 * while its destination sits on the back stack. Without this, creating a
 * transaction and popping back showed the old list — money moved and the screen
 * did not.
 */
@Composable
private fun ReloadOnChange(vararg domains: DataEvents.Domain, reload: () -> Unit) {
    LaunchedEffect(domains.toList()) {
        DataEvents.changed.collect { changed ->
            if (changed in domains) reload()
        }
    }
}

sealed class Screen(val route: String) {
    data object Login : Screen("login")
    data object Home : Screen("home")
    data object Accounts : Screen("accounts")
    data object AccountForm : Screen("account_form?accountId={accountId}") {
        fun route(accountId: Long?) =
            if (accountId == null) "account_form" else "account_form?accountId=$accountId"
    }
    data object AccountSharing : Screen("account_sharing/{accountId}") {
        fun route(id: Long) = "account_sharing/$id"
    }
    data object Transactions : Screen("transactions")
    data object TransactionForm : Screen("transaction_form?transactionId={transactionId}&mode={mode}") {
        fun route(id: Long?) =
            if (id == null) "transaction_form" else "transaction_form?transactionId=$id"
        fun createRoute(mode: String? = null) =
            if (mode == null) route(null) else route(null) + "?mode=$mode"
    }
    data object Budgets : Screen("budgets")
    data object Goals : Screen("goals")
    data object Statistics : Screen("statistics")
    data object Profile : Screen("profile")
    data object Settings : Screen("settings")
    data object Categories : Screen("categories")
    data object Family : Screen("family")
    data object Debts : Screen("debts")
    data object Scheduled : Screen("scheduled")
    data object Notifications : Screen("notifications")
    data object Conflicts : Screen("conflicts")
    data object Devices : Screen("devices")
    data object PasswordReset : Screen("reset_password?token={token}") {
        fun route(token: String? = null) =
            if (token.isNullOrBlank()) "reset_password"
            // URLEncoder, not android.net.Uri.encode: identical %-encoding for
            // JWT chars and usable from local unit tests (Uri is stubbed there).
            else "reset_password?token=" + java.net.URLEncoder.encode(token, "UTF-8").replace("+", "%20")
    }
}

private data class NavItem(val screen: Screen, val icon: ImageVector, val label: String)

private val bottomNavItems = listOf(
    NavItem(Screen.Home, Icons.Default.Home, "Home"),
    NavItem(Screen.Transactions, Icons.Default.Receipt, "Activity"),
    NavItem(Screen.Budgets, Icons.Default.PieChart, "Budgets"),
    NavItem(Screen.Statistics, Icons.Default.BarChart, "Statistics"),
    NavItem(Screen.Profile, Icons.Default.Person, "Profile")
)

/** The same five tabs as the dock/rail, in the shell's own type. */
private val dockItems: List<DockItem> = bottomNavItems.map {
    DockItem(route = it.screen.route, icon = it.icon, label = it.label)
}

/** True for the five tab routes, which use the fade-through transition. */
private fun isTabRoute(route: String?): Boolean =
    bottomNavItems.any { it.screen.route == route }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun EfinaAppRoot(
    navController: NavHostController = rememberNavController(),
    authViewModel: AuthViewModel = hiltViewModel(),
    /** Route resolved from the launch Intent or a later onNewIntent. */
    deepLinkRoute: StateFlow<String?> = MutableStateFlow(null),
    /** Update available from the startup GitHub check, if any. */
    updateAvailable: StateFlow<UpdateChecker.UpdateInfo?> = MutableStateFlow(null)
) {
    val authState by authViewModel.state.collectAsState()
    val update by updateAvailable.collectAsState()

    // Sync state for the shell: the offline strip, the re-auth strip and the
    // pending count. Collected here rather than per screen so every screen shows
    // the same thing without knowing sync exists.
    val syncViewModel: SyncStatusViewModel = hiltViewModel()
    val syncState by syncViewModel.state.collectAsState()

    // Wait for the stored session to be read before deciding the start screen,
    // otherwise a logged-in user sees a flash of the login form.
    val (themeName, darkTheme) = ThemePreference.current()

    if (!authState.checked) {
        EfinaTheme(
            themeName = themeName,
            darkTheme = darkTheme,
            dynamicColor = themeName == "dynamic"
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    // First launch after install or update: the mirror is empty, so every screen
    // would be blank until the first pull lands. Gate on the first completed
    // sync, and only while online so an offline start is not a dead end.
    if (authState.isLoggedIn && syncState.online && syncState.lastSyncedAt == null) {
        EfinaTheme(themeName = themeName, darkTheme = darkTheme) {
            com.efina.app.ui.sync.FullSyncScreen(
                syncing = syncState.syncing,
                // Passing null here made the retry unreachable: the gate below
                // keys on lastSyncedAt == null, so a failed first pull left the
                // user on "Preparing your data" with no way out.
                error = syncState.lastError,
                onRetry = { syncViewModel.syncNow() },
            )
        }
        LaunchedEffect(Unit) { syncViewModel.syncNow() }
        return
    }

    val startDestination = if (authState.isLoggedIn) Screen.Home.route else Screen.Login.route

    // A 401 anywhere clears the session. The NavHost's startDestination is only
    // read on first composition, so without this the user stays on a data screen
    // showing "Session expired" and can never reach the login form.
    LaunchedEffect(authState.isLoggedIn) {
        if (!authState.isLoggedIn &&
            navController.currentDestination != null &&
            navController.currentBackStackEntry?.destination?.route != Screen.Login.route &&
            navController.currentBackStackEntry?.destination?.route != Screen.PasswordReset.route
        ) {
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // Apply an inbound deep link once the graph exists and the user is signed in.
    // Keyed on the StateFlow so a link arriving while the app runs also navigates.
    // Exception: a password-reset link must land while signed OUT — that is the
    // whole point of the flow — so it navigates regardless of session state.
    val link by deepLinkRoute.collectAsState()
    LaunchedEffect(authState.isLoggedIn, link) {
        val target = link
        val isReset = target?.startsWith(Screen.PasswordReset.route.substringBefore('?')) == true
        if (target != null && (authState.isLoggedIn || isReset)) {
            navController.navigate(target)
        }
    }

    EfinaTheme(themeName = themeName, darkTheme = darkTheme) {
        // Inside the theme so it can read the resolved background colour.
        SyncSystemBars()

        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route
        val showDock = bottomNavItems.any { it.screen.route == currentRoute }

        val onSelect: (DockItem) -> Unit = { item ->
            if (currentRoute != item.route) {
                navController.navigate(item.route) {
                    popUpTo(Screen.Home.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= WIDE_LAYOUT_BREAKPOINT_DP.dp
            Row(Modifier.fillMaxSize()) {
                if (wide && showDock) {
                    EfinaSideRail(dockItems, currentRoute, onSelect)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    // The offline and re-auth strips sit above the NavHost so they
                    // are present on every screen without each one having to know
                    // about sync. They are inside the theme and above the content,
                    // so they push the screen down rather than covering it.
                    Column(Modifier.fillMaxSize()) {
                        OfflineBanner(
                            visible = syncState.showOfflineBanner,
                            pendingCount = syncState.pendingCount,
                        )
                        ReauthBanner(
                            visible = syncState.showReauthBanner,
                            pendingCount = syncState.pendingCount,
                            onSignIn = {
                                navController.navigate(Screen.Login.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                        )
                        Box(Modifier.weight(1f)) {
                    // SharedTransitionLayout hosts the account-icon shared element for
                    // the list-to-detail flight. Tab switches fade-through; detail
                    // screens slide in expressively. Both collapse when animations
                    // are disabled via EfinaMotion. The opaque background above is
                    // load-bearing: without it the window shows through while the
                    // outgoing tab fades and the incoming one scales in.
                    SharedTransitionLayout(Modifier.fillMaxSize()) {
                    val sharedScope = this
                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier.fillMaxSize(),
                        enterTransition = {
                            if (isTabRoute(initialState.destination.route) &&
                                isTabRoute(targetState.destination.route)
                            ) EfinaMotion.tabEnter() else EfinaMotion.detailEnter()
                        },
                        exitTransition = {
                            if (isTabRoute(initialState.destination.route) &&
                                isTabRoute(targetState.destination.route)
                            ) EfinaMotion.tabExit() else EfinaMotion.detailExit()
                        },
                        popEnterTransition = {
                            if (isTabRoute(initialState.destination.route) &&
                                isTabRoute(targetState.destination.route)
                            ) EfinaMotion.tabEnter() else EfinaMotion.detailPopEnter()
                        },
                        popExitTransition = {
                            if (isTabRoute(initialState.destination.route) &&
                                isTabRoute(targetState.destination.route)
                            ) EfinaMotion.tabExit() else EfinaMotion.detailPopExit()
                        }
                    ) {
                composable(Screen.Login.route) {
                    LoginScreen(
                        onLoginSuccess = {
                            navController.navigate(Screen.Home.route) {
                                popUpTo(Screen.Login.route) { inclusive = true }
                            }
                        },
                        onNavigateToRegister = { },
                        onNavigateToForgotPassword = {
                            navController.navigate(Screen.PasswordReset.route())
                        }
                    )
                }

                composable(
                    route = Screen.PasswordReset.route,
                    arguments = listOf(
                        navArgument("token") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { entry ->
                    PasswordResetScreen(
                        token = entry.arguments?.getString("token"),
                        onNavigateBack = { navController.popBackStack() },
                        onDone = {
                            navController.navigate(Screen.Login.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Screen.Devices.route) {
                    DevicesScreen(onNavigateBack = { navController.popBackStack() })
                }

                composable(Screen.Home.route) {
                    val homeVm: com.efina.app.ui.home.HomeViewModel = hiltViewModel()
                    ReloadOnChange(DataEvents.Domain.TRANSACTIONS, DataEvents.Domain.ACCOUNTS, DataEvents.Domain.BUDGETS, DataEvents.Domain.GOALS) { homeVm.refresh() }
                    HomeScreen(
                        onNavigateToAccounts = { navController.navigate(Screen.Accounts.route) },
                        onNavigateToTransactions = { navController.navigate(Screen.Transactions.route) },
                        onNavigateToBudgets = { navController.navigate(Screen.Budgets.route) },
                        onNavigateToGoals = { navController.navigate(Screen.Goals.route) },
                        onNavigateToStatistics = { navController.navigate(Screen.Statistics.route) },
                        onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                        onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) }
                    )
                }

                composable(Screen.Accounts.route) {
                    val visibilityScope = this
                    val accVm: AccountsViewModel = hiltViewModel()
                    ReloadOnChange(DataEvents.Domain.ACCOUNTS) { accVm.load() }
                    AccountsScreen(
                        onNavigateToCreate = { navController.navigate(Screen.AccountForm.route(null)) },
                        onNavigateToEdit = { id -> navController.navigate(Screen.AccountForm.route(id)) },
                        onNavigateToShare = { id ->
                            navController.navigate(Screen.AccountSharing.route(id))
                        },
                        sharedIconModifier = { id ->
                            sharedScope.accountIconBounds(id, visibilityScope)
                        }
                    )
                }

                composable(
                    route = Screen.AccountForm.route,
                    arguments = listOf(
                        navArgument("accountId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val visibilityScope = this
                    val id = entry.arguments?.getLong("accountId")?.takeIf { it > 0 }
                    // Share the list's ViewModel so the account is already loaded when
                    // the form enters; otherwise the shared icon has no target.
                    val parentEntry = remember(entry) {
                        navController.getBackStackEntry(Screen.Accounts.route)
                    }
                    val accountsVm: AccountsViewModel = hiltViewModel(parentEntry)
                    val accountsState by accountsVm.state.collectAsState()
                    val existing = accountsState.accounts.firstOrNull { it.id == id }
                    // Fetch once so edit mode has the row before first composition.
                    LaunchedEffect(id) { if (id != null && existing == null) accountsVm.load() }

                    AccountFormScreen(
                        account = existing,
                        onNavigateBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                        sharedIconModifier = { accountId ->
                            sharedScope.accountIconBounds(accountId, visibilityScope)
                        },
                        viewModel = accountsVm
                    )
                }

                composable(
                    route = Screen.AccountSharing.route,
                    arguments = listOf(navArgument("accountId") { type = NavType.LongType })
                ) { entry ->
                    val visibilityScope = this
                    val id = entry.arguments?.getLong("accountId") ?: return@composable
                    val parentEntry = remember(entry) {
                        navController.getBackStackEntry(Screen.Accounts.route)
                    }
                    val accountsVm: AccountsViewModel = hiltViewModel(parentEntry)
                    AccountSharingScreen(
                        accountId = id,
                        onNavigateBack = { navController.popBackStack() },
                        sharedIconModifier = { accountId ->
                            sharedScope.accountIconBounds(accountId, visibilityScope)
                        },
                        viewModel = accountsVm
                    )
                }

                composable(Screen.Transactions.route) {
                    val txListVm: TransactionsViewModel = hiltViewModel()
                    ReloadOnChange(DataEvents.Domain.TRANSACTIONS, DataEvents.Domain.ACCOUNTS) { txListVm.load() }
                    TransactionsScreen(
                        onNavigateToCreate = { navController.navigate(Screen.TransactionForm.route(null)) },
                        onNavigateToEdit = { id ->
                            navController.navigate(Screen.TransactionForm.route(id))
                        },
                        // The chip is useless without these: defaults would render
                        // nothing and the pending count would never appear.
                        pendingCount = syncState.pendingCount,
                        syncing = syncState.syncing,
                        onOpenSyncSettings = { navController.navigate(Screen.Settings.route) },
                    )
                }

                composable(
                    route = Screen.TransactionForm.route,
                    arguments = listOf(
                        navArgument("transactionId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        },
                        navArgument("mode") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { entry ->
                    val id = entry.arguments?.getLong("transactionId")?.takeIf { it > 0 }
                    val initialMode = entry.arguments?.getString("mode")
                    val txVm: TransactionsViewModel = hiltViewModel()
                    val txState by txVm.state.collectAsState()
                    val existing = txState.transactions.firstOrNull { it.id == id }
                    LaunchedEffect(id) { if (id != null && existing == null) txVm.load() }

                    TransactionFormScreen(
                        existing = existing,
                        initialMode = initialMode,
                        onNavigateBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                        viewModel = txVm
                    )
                }

                composable(Screen.Budgets.route) {
                    val bVm: com.efina.app.ui.budgets.BudgetsViewModel = hiltViewModel()
                    ReloadOnChange(DataEvents.Domain.BUDGETS, DataEvents.Domain.TRANSACTIONS) { bVm.load() }
                    BudgetsScreen(viewModel = bVm)
                }
                composable(Screen.Goals.route) {
                    val gVm: com.efina.app.ui.budgets.GoalsViewModel = hiltViewModel()
                    ReloadOnChange(DataEvents.Domain.GOALS, DataEvents.Domain.ACCOUNTS) { gVm.load() }
                    GoalsScreen(viewModel = gVm)
                }
                composable(Screen.Statistics.route) {
                    StatsScreen(viewModel = hiltViewModel())
                }

                composable(Screen.Profile.route) {
                    ProfileScreen(
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                    )
                }

                composable(Screen.Settings.route) {
                    SettingsScreen(
                        onNavigateToConflicts = { navController.navigate(Screen.Conflicts.route) },
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToCategories = { navController.navigate(Screen.Categories.route) },
                        onNavigateToFamily = { navController.navigate(Screen.Family.route) },
                        onNavigateToDebts = { navController.navigate(Screen.Debts.route) },
                        onNavigateToScheduled = { navController.navigate(Screen.Scheduled.route) },
                        onNavigateToDevices = { navController.navigate(Screen.Devices.route) },
                        onLogout = {
                            authViewModel.logout()
                            navController.navigate(Screen.Login.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Screen.Categories.route) {
                    CategoriesScreen(onNavigateBack = { navController.popBackStack() })
                }

                composable(Screen.Family.route) {
                    FamilyScreen(onNavigateBack = { navController.popBackStack() })
                }

                composable(Screen.Debts.route) {
                    DebtsScreen(onNavigateBack = { navController.popBackStack() })
                }

                composable(Screen.Scheduled.route) {
                    ScheduledScreen(onNavigateBack = { navController.popBackStack() })
                }

                composable(Screen.Notifications.route) {
                    NotificationsScreen(
                        onNavigateBack = { navController.popBackStack() },
                        onOpenLink = { link -> routeForUri(link)?.let { navController.navigate(it) } },
                    )
                }

                composable(Screen.Conflicts.route) {
                    ConflictsScreen(onNavigateBack = { navController.popBackStack() })
                }
                    }
                    }
                        }
                    }
                }
            }
            if (!wide && showDock) {
                // Reset per tab so leaving a scrolled-down tab doesn't leave the
                // dock hidden on the next one; the incoming tab's BindDockToList
                // re-controls it from its first frames.
                LaunchedEffect(currentRoute) { DockVisibility.visible.value = true }
                FloatingDock(
                    items = dockItems,
                    currentRoute = currentRoute,
                    onSelect = onSelect,
                    visible = DockVisibility.visible.value,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                )
            }
        }

        // Update dialog — shown inside EfinaTheme so it inherits proper theming.
        var updateDismissed by remember { mutableStateOf(false) }
        val updateInfo = update
        if (updateInfo != null && !updateDismissed) {
            UpdateDialog(
                version = updateInfo.version,
                url = updateInfo.url,
                onDismiss = { updateDismissed = true }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdateDialog(
    version: String,
    url: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update available") },
        text = { Text("Version $version is available. Update now?") },
        confirmButton = {
            val context = LocalContext.current
            TextButton(
                onClick = {
                    onDismiss()
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        data = Uri.parse(url)
                    }
                    context.startActivity(intent)
                }
            ) { Text("Update") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss
            ) { Text("Later") }
        }
    )
}

