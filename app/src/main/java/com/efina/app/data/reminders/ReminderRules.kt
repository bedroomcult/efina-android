package com.efina.app.data.reminders

import com.efina.app.data.local.BudgetEntity
import com.efina.app.data.local.DebtEntity
import com.efina.app.data.local.PendingState
import com.efina.app.data.local.ScheduledEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure reminder rules, evaluated against the Room mirror by [ReminderWorker].
 * Kept Android-free so the thresholds are unit-testable without a device.
 */
object ReminderRules {

    data class Reminder(
        val kind: String,
        val entityId: Long,
        val title: String,
        val text: String,
        val deepLink: String,
        val requestCode: Int,
    ) {
        /** Stable dedupe key: one posting per entity per day. */
        fun key(today: String): String = "$kind:$entityId:$today"
    }

    fun evaluate(
        budgets: List<BudgetEntity>,
        debts: List<DebtEntity>,
        scheduled: List<ScheduledEntity>,
        today: String,
        currency: String = "IDR",
        format: (Double, String) -> String,
    ): List<Reminder> {
        val out = mutableListOf<Reminder>()

        budgets.filter { it.pendingState != PendingState.PENDING_DELETE && it.amount > 0 }
            .forEach { b ->
                val pct = (b.spent / b.amount * 100.0)
                if (pct >= 100.0) {
                    out += Reminder(
                        kind = "budget",
                        entityId = b.id,
                        title = "Budget exceeded",
                        text = "${b.categoryName ?: "Budget"} is ${format(b.spent, currency)} of ${format(b.amount, currency)} spent",
                        deepLink = "efina://app/budgets",
                        requestCode = 200,
                    )
                } else if (pct >= 90.0) {
                    out += Reminder(
                        kind = "budget",
                        entityId = b.id,
                        title = "Budget almost full",
                        text = "${b.categoryName ?: "Budget"} is ${pct.toInt()}% used — ${format(b.amount - b.spent, currency)} left",
                        deepLink = "efina://app/budgets",
                        requestCode = 200,
                    )
                }
            }

        debts.filter { it.pendingState != PendingState.PENDING_DELETE && it.remainingAmount > 0 && !it.dueDate.isNullOrBlank() }
            .forEach { d ->
                val due = d.dueDate!!.substringBefore('T').substringBefore(' ')
                if (due <= today) {
                    out += Reminder(
                        kind = "debt",
                        entityId = d.id,
                        title = if (due == today) "Debt due today" else "Debt overdue",
                        text = "${d.name} — ${format(d.remainingAmount, currency)} remaining",
                        deepLink = "efina://app/debts",
                        requestCode = 201,
                    )
                }
            }

        scheduled.filter { it.pendingState != PendingState.PENDING_DELETE && it.isActive && !it.nextDate.isNullOrBlank() }
            .forEach { s ->
                val next = s.nextDate!!.substringBefore('T').substringBefore(' ')
                // Due today or overdue-and-missed: both are "act now".
                if (next <= today) {
                    out += Reminder(
                        kind = "scheduled",
                        entityId = s.id,
                        title = "Scheduled transaction due",
                        text = "${s.description ?: "Scheduled"} — ${format(s.amount, currency)}",
                        deepLink = "efina://app/scheduled",
                        requestCode = 202,
                    )
                }
            }

        return out
    }

    fun todayString(now: Date = Date()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
}
