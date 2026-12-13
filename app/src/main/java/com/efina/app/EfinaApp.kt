package com.efina.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.efina.app.util.CrashReporter
import com.efina.app.ui.theme.ThemePreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class EfinaApp : Application(), Configuration.Provider {

    @Inject
    lateinit var preferences: com.efina.app.util.PreferencesManager

    /**
     * WorkManager builds its workers through this factory, which is what lets
     * [com.efina.app.data.sync.SyncWorker] receive the sync engine. The default
     * initializer is removed in the manifest, so without this the worker would
     * be constructed with no dependencies and fail at runtime.
     */
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // Installed before anything else runs, so a crash during Hilt graph
        // construction or the first composition still reaches the server.
        CrashReporter.install(this)

        // Restore the saved theme before any composition, so the first frame uses
        // the user's palette instead of flashing the default.
        runBlocking {
            ThemePreference.apply(preferences.theme.first())
        }

        // Daily reminder check (budget/debt/scheduled) over the Room mirror.
        // KEEP policy makes repeat calls no-ops; the worker no-ops itself when
        // logged out, so enqueueing unconditionally is safe.
        com.efina.app.data.reminders.ReminderWorker.enqueuePeriodic(this)
        com.efina.app.data.reminders.ReminderWorker.runOnce(this)
    }
}
