package com.efina.app.data.reminders

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.efina.app.data.local.EfinaDatabase
import com.efina.app.data.remote.interceptor.TokenManager
import com.efina.app.ui.components.formatMoney
import com.efina.app.util.NotificationHelper
import com.efina.app.util.PreferencesManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Daily reminder check over the Room mirror — no FCM, no server push. The
 * one-shot [com.efina.app.data.sync.SyncWorker] keeps data fresh; this job
 * nudges about what that data means: budgets ≥90% (or over), overdue debts,
 * scheduled transactions due today. Runs daily via WorkManager; WorkManager
 * itself decides the exact time within the interval.
 *
 * Fired keys persist in [PreferencesManager] (filtered to today's date), so
 * re-running the check never re-posts the same reminder twice in a day.
 */
@HiltWorker
class ReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val db: EfinaDatabase,
    private val tokenManager: TokenManager,
    private val preferences: PreferencesManager,
    private val notificationHelper: NotificationHelper,
) : CoroutineWorker(context, params) {

    @androidx.annotation.RequiresPermission(android.Manifest.permission.POST_NOTIFICATIONS)
    override suspend fun doWork(): Result {
        if (!tokenManager.isLoggedIn()) return Result.success()
        val today = ReminderRules.todayString()
        val fired = preferences.firedReminders.first()
        val budgets = db.budgetDao().observeAll().first()
        val debts = db.debtDao().observeAll().first()
        val scheduled = db.scheduledDao().observeAll().first()
        val currency = db.accountDao().observeAll().first().firstOrNull()?.currency ?: "IDR"

        val reminders = ReminderRules.evaluate(budgets, debts, scheduled, today, currency) { amt, cur ->
            formatMoney(amt, cur)
        }
        reminders.filter { it.key(today) !in fired }.forEach { r ->
            notificationHelper.notifyReminder(
                kind = r.kind,
                entityId = r.entityId,
                title = r.title,
                text = r.text,
                deepLink = r.deepLink,
                requestCode = r.requestCode,
            )
            preferences.addFiredReminder(r.key(today))
        }
        return Result.success()
    }

    companion object {
        const val NAME = "efina-reminders"

        /** Daily periodic check. Never needs network — the mirror is the source. */
        fun enqueuePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        /** One-time run (e.g. after login / on app start). */
        fun runOnce(context: Context) {
            WorkManager.getInstance(context).enqueue(
                androidx.work.OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setConstraints(
                        Constraints.Builder()
                            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                            .build()
                    )
                    .build()
            )
        }
    }
}
