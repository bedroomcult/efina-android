package com.efina.app.data.reminders

import com.efina.app.data.local.BudgetEntity
import com.efina.app.data.local.DebtEntity
import com.efina.app.data.local.ScheduledEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderRulesTest {

    private fun budget(id: Long = 1, amount: Double = 100.0, spent: Double = 0.0, name: String? = "Food") =
        BudgetEntity(id = id, userId = 1, categoryId = 1, categoryName = name, categoryColor = null,
            amount = amount, spent = spent, periodType = "monthly", periodStart = null, periodEnd = null,
            familyId = null, isShared = false)

    private fun debt(id: Long = 1, remaining: Double = 50.0, due: String? = "2026-12-13", name: String = "Loan") =
        DebtEntity(id = id, userId = 1, name = name, amount = 100.0, remainingAmount = remaining,
            dueDate = due, type = "borrow", status = "active", notes = null, createdAt = null)

    private fun scheduled(id: Long = 1, next: String? = "2026-12-13", active: Boolean = true) =
        ScheduledEntity(id = id, userId = 1, accountId = 1, categoryId = null, amount = 25.0,
            type = "expense", description = "Rent", frequency = "monthly", nextDate = next,
            isActive = active, createdAt = null)

    private val fmt: (Double, String) -> String = { amt, _ -> "$amt" }

    @Test
    fun budgetOverLimitFiresExceeded() {
        val r = ReminderRules.evaluate(listOf(budget(spent = 120.0)), emptyList(), emptyList(), "2026-12-13", format = fmt)
        assertEquals(1, r.size)
        assertEquals("Budget exceeded", r[0].title)
        assertEquals("efina://app/budgets", r[0].deepLink)
    }

    @Test
    fun budgetAt90FiresAlmostFull() {
        val r = ReminderRules.evaluate(listOf(budget(spent = 90.0)), emptyList(), emptyList(), "2026-12-13", format = fmt)
        assertEquals(1, r.size)
        assertEquals("Budget almost full", r[0].title)
    }

    @Test
    fun budgetBelow90Silent() {
        val r = ReminderRules.evaluate(listOf(budget(spent = 89.9)), emptyList(), emptyList(), "2026-12-13", format = fmt)
        assertTrue(r.isEmpty())
    }

    @Test
    fun debtDueTodayAndOverdueFire_futureDoesNot() {
        val today = ReminderRules.evaluate(emptyList(), listOf(debt(due = "2026-12-13")), emptyList(), "2026-12-13", format = fmt)
        assertEquals("Debt due today", today.single().title)
        val overdue = ReminderRules.evaluate(emptyList(), listOf(debt(due = "2026-12-01")), emptyList(), "2026-12-13", format = fmt)
        assertEquals("Debt overdue", overdue.single().title)
        val future = ReminderRules.evaluate(emptyList(), listOf(debt(due = "2026-12-31")), emptyList(), "2026-12-13", format = fmt)
        assertTrue(future.isEmpty())
        val settled = ReminderRules.evaluate(emptyList(), listOf(debt(remaining = 0.0)), emptyList(), "2026-12-13", format = fmt)
        assertTrue(settled.isEmpty())
    }

    @Test
    fun scheduledDueTodayFires_inactiveSilent() {
        val r = ReminderRules.evaluate(emptyList(), emptyList(), listOf(scheduled()), "2026-12-13", format = fmt)
        assertEquals(1, r.size)
        assertEquals("efina://app/scheduled", r[0].deepLink)
        val off = ReminderRules.evaluate(emptyList(), emptyList(), listOf(scheduled(active = false)), "2026-12-13", format = fmt)
        assertTrue(off.isEmpty())
    }

    @Test
    fun dedupeKeyIsStablePerDay() {
        val r = ReminderRules.evaluate(listOf(budget(spent = 95.0)), emptyList(), emptyList(), "2026-12-13", format = fmt).single()
        assertEquals("budget:1:2026-12-13", r.key("2026-12-13"))
    }
}
