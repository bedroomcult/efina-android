package com.efina.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.efina.app.MainActivity
import com.efina.app.R
import com.efina.app.data.local.EfinaDatabase
import com.efina.app.data.remote.interceptor.SecurePrefs
import com.efina.app.data.remote.interceptor.TokenManager
import com.efina.app.ui.components.formatMoney
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home-screen widget: total balance + today's outflow, read straight from the
 * Room mirror (works offline, no network on the widget path).
 *
 * ponytail: RemoteViews, not Glance — no new dependency for one screen.
 * Refresh: `updatePeriodMillis=0` + an explicit APPWIDGET_UPDATE broadcast from
 * SyncEngine after a successful pull, and onReceive re-renders on that action.
 * A periodic timer would wake the process for stale numbers; sync is the truth.
 */
class EfinaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // AppWidgetProvider.onUpdate is called on the main thread with no
        // coroutine scope of its own; hand off to IO for the DB read.
        CoroutineScope(Dispatchers.IO).launch {
            ids.forEach { updateWidget(context, manager, it) }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = intent.getIntArrayExtra(
                AppWidgetManager.EXTRA_APPWIDGET_IDS
            ) ?: manager.getAppWidgetIds(ComponentName(context, EfinaWidgetProvider::class.java))
            CoroutineScope(Dispatchers.IO).launch {
                ids.forEach { updateWidget(context, manager, it) }
            }
        }
    }

    private suspend fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_efina)

        // Whole widget (balance area) opens the app at Home; the quick-add line opens
        // the new-transaction form. Both go through MainActivity deep links.
        views.setOnClickPendingIntent(
            R.id.widget_open,
            deepLink(context, "efina://app/", requestCode = 100)
        )
        views.setOnClickPendingIntent(
            R.id.widget_add,
            deepLink(context, "efina://app/new", requestCode = 101)
        )
        views.setOnClickPendingIntent(
            R.id.widget_balance,
            deepLink(context, "efina://app/", requestCode = 100)
        )

        val (balanceText, outflowLine) = runCatching { readFigures(context) }
            .getOrElse { context.getString(R.string.widget_balance_unavailable) to "" }
        views.setTextViewText(R.id.widget_balance, balanceText)
        views.setTextViewText(R.id.widget_today_outflow, outflowLine)

        manager.updateAppWidget(id, views)
    }

    private suspend fun readFigures(context: Context): Pair<String, String> {
        // No logged-in session -> nothing to show but the placeholder.
        // TokenManager owns the encrypted store; constructing it the same way
        // Hilt does (SecurePrefs) avoids needing a generated entry point.
        val tm = TokenManager(SecurePrefs(context.applicationContext))
        if (!tm.isLoggedIn()) {
            return context.getString(R.string.widget_balance_unavailable) to ""
        }
        val passphrase = tm.getDbPassphrase()
            ?: return context.getString(R.string.widget_balance_unavailable) to ""
        val db = EfinaDatabase.build(context.applicationContext, passphrase)
        try {
            val accounts = db.accountDao().observeAll().first()
            // Group by currency is overkill for a glance widget; the mirror's
            // accounts share the user's home currency in practice. Sum all and
            // format in the first account's currency — matches Home's hero
            // total when a single currency is in use.
            val total = accounts.sumOf { it.balance }
            val currency = accounts.firstOrNull()?.currency ?: "IDR"
            val balance = formatMoney(total, currency)

            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val txs = db.transactionDao().observeAll().first()
            val outflow = txs
                .filter { it.type.equals("expense", true) && it.date.startsWith(today) }
                .sumOf { kotlin.math.abs(it.amount) }
            val outflowLine = context.getString(
                R.string.widget_today_outflow,
                formatMoney(outflow, currency)
            )
            return balance to outflowLine
        } finally {
            db.close()
        }
    }

    private fun deepLink(context: Context, uri: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = android.net.Uri.parse(uri)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        /**
         * Ask the launcher to re-render every placed widget. Called from
         * SyncEngine after a successful pull/flush (see SyncEngine.sync()).
         */
        fun requestUpdate(context: Context) {
            val intent = Intent(context, EfinaWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_IDS,
                    AppWidgetManager.getInstance(context)
                        .getAppWidgetIds(ComponentName(context, EfinaWidgetProvider::class.java))
                )
            }
            context.sendBroadcast(intent)
        }
    }
}
