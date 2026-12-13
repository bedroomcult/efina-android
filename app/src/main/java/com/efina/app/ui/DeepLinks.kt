package com.efina.app.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController

/**
 * Deep links and back handling.
 *
 * A navigation graph is not usable on Android without deciding two things, and
 * neither is automatic with Navigation Compose:
 *
 *  1. What an inbound link becomes. The manifest declares app links for
 *     https://efina.himz.my.id/..., https://efina.app/... and efina://app/...
 *     but an intent-filter alone does nothing; the MainActivity must hand the
 *     Intent data to the graph.
 *
 *  2. What the system back button does at the graph root. Without a handler the
 *     activity finishes from the start destination, which loses the session.
 */

/** Paths the web app serves that map onto a native destination. */
private val DEEP_LINK_ROUTES = mapOf(
    "/" to Screen.Home.route,
    "/dashboard" to Screen.Home.route,
    "/transactions" to Screen.Transactions.route,
    "/budgets" to Screen.Budgets.route,
    "/goals" to Screen.Goals.route,
    "/statistics" to Screen.Statistics.route,
    "/settings" to Screen.Settings.route,
    "/profile" to Screen.Profile.route,
    "/family" to Screen.Family.route,
    "/categories" to Screen.Categories.route,
    "/debts" to Screen.Debts.route,
    "/scheduled" to Screen.Scheduled.route,
    "/notifications" to Screen.Notifications.route,
    "/accounts" to Screen.Accounts.route,
    // Widget + launcher shortcuts (efina://app/new, /transfer). Both land on the
    // create form; /transfer prefills the mode via the `mode` query arg.
    "/new" to Screen.TransactionForm.route(null),
    "/transfer" to Screen.TransactionForm.route(null) + "?mode=transfer",
    // Password-reset email link (web origin /reset-password?token=, caught by
    // the manifest app-link filters). Token must survive into the route.
    "/reset-password" to Screen.PasswordReset.route()
)

/**
 * Convert an inbound URI to a graph route, or null when the path is unknown.
 *
 * Accepts the three schemes the manifest declares and tolerates a hash or query,
 * because the web app serves /family/3 and /transactions?account_id=2 shapes.
 */
fun routeForUri(uri: String?): String? {
    if (uri.isNullOrBlank()) return null

    val path = uri
        // strip scheme + host for the two https hosts
        .removePrefix("https://efina.himz.my.id")
        .removePrefix("https://efina.app")
        .removePrefix("efina://app")
        .substringBefore('#')

    if (path.isBlank()) return Screen.Home.route
    val normalised = if (path.startsWith('/')) path.substringBefore('?') else "/" + path.substringBefore('?')
    val query = path.substringAfter('?', "")

    // Longest-prefix match so /family/3 resolves to the family destination.
    DEEP_LINK_ROUTES.entries
        .filter { normalised == it.key || normalised.startsWith(it.key + "/") }
        .maxByOrNull { it.key.length }
        ?.let { entry ->
            // /new?mode=transfer (and the static /transfer table entry) both mean
            // "create form, transfer tab".
            val mode = decodeQueryParam(query, "mode")
            // Reset links carry ?token=; without it the confirm form can't submit.
            val token = decodeQueryParam(query, "token")
            return when {
                entry.key == "/new" && mode == "transfer" ->
                    Screen.TransactionForm.route(null) + "?mode=transfer"
                entry.key == "/reset-password" -> Screen.PasswordReset.route(token)
                else -> entry.value
            }
        }

    return null
}

private fun decodeQueryParam(query: String, key: String): String? =
    query.split('&').firstOrNull { it.substringBefore('=') == key }
        ?.substringAfter('=', "")
        ?.takeIf { it.isNotBlank() }

/**
 * Back handling is deliberately absent.
 *
 * Navigation Compose already does the right thing: below the graph root, back
 * pops the previous destination; at the root, back is not consumed and the
 * system finishes the activity, which is the platform convention for leaving an
 * app.
 *
 * An earlier version installed a BackHandler at the root that navigated to Home
 * with popUpTo(inclusive = true). That consumed the event without changing the
 * screen, so the back button became a no-op and the user could never leave the
 * app. The handler was worse than no handler, so it is gone rather than patched.
 *
 * Dialogs and sheets handle back themselves through their Material components,
 * which intercept before the activity sees the event.
 */

