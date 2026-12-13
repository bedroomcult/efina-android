package com.efina.app.domain.model

/**
 * Secondary domain models. Kept separate from MoneyModels.kt because these are
 * supporting features; the money path lives there.
 */

data class Transfer(
    val id: Long,
    val fromAccountId: Long,
    val fromAccountName: String?,
    val toAccountId: Long,
    val toAccountName: String?,
    val amount: Double,
    val description: String?,
    val date: String,
    val transferPairId: String?
)

data class CreateTransferRequest(
    val fromAccountId: Long,
    val toAccountId: Long,
    val amount: Double,
    val date: String,
    val description: String? = null
)

data class Debt(
    val id: Long,
    val name: String,
    val amount: Double,
    val remainingAmount: Double,
    val dueDate: String?,
    val type: DebtType,
    val status: String,
    val notes: String?
) {
    val isSettled: Boolean get() = remainingAmount <= 0.0
    val progress: Float
        get() = if (amount <= 0.0) 0f
        else (((amount - remainingAmount) / amount) * 100.0).toFloat().coerceIn(0f, 100f)
}

/**
 * `type` records which side owes. The backend stores 'borrow' and 'lend'.
 */
enum class DebtType(val value: String, val label: String) {
    BORROW("borrow", "I owe"),
    LEND("lend", "Owed to me");

    companion object {
        fun from(value: String?): DebtType =
            entries.firstOrNull { it.value.equals(value, ignoreCase = true) } ?: BORROW
    }
}

data class CreateDebtRequest(
    val name: String,
    val amount: Double,
    val dueDate: String? = null,
    val type: DebtType = DebtType.BORROW,
    val notes: String? = null
)

data class UpdateDebtRequest(
    val name: String? = null,
    val amount: Double? = null,
    val dueDate: String? = null,
    val type: DebtType? = null,
    val notes: String? = null
)

data class PayDebtRequest(
    val amount: Double,
    val accountId: Long? = null,
    val createTransaction: Boolean = false,
    val date: String? = null
)

data class ScheduledTransaction(
    val id: Long,
    val accountId: Long,
    val categoryId: Long?,
    val amount: Double,
    val type: TransactionType,
    val description: String?,
    val frequency: String,
    val nextDate: String?,
    val isActive: Boolean,
    val isRecurring: Boolean = true,
    val requiresConfirmation: Boolean = false,
    val intervalValue: Int = 1
)

/** Full gamification profile from GET user/stats. */
data class UserStats(
    val activeStreak: Int,
    val totalTransactions: Int,
    val lastTransactionDate: String?,
    val role: String?,
    val createdAt: String?,
    val xp: Int,
    val level: Int,
    val tier: String?,
    val xpToNextLevel: Int,
    val xpProgressPercent: Int
)

data class DeviceSession(
    val id: String,
    val deviceInfo: String?,
    val ipAddress: String?,
    val lastActive: String?,
    val createdAt: String?,
    val isCurrent: Boolean
)

data class HeatmapDay(val date: String, val count: Int, val total: Double)

data class XpHistoryEntry(val id: Long, val amount: Int, val source: String?, val sourceId: String?, val createdAt: String?)
data class XpHistory(val entries: List<XpHistoryEntry>, val total: Int, val totalXp: Int)

data class SplitTransactionRequest(
    val splitAmount: Double,
    val categoryId: Long? = null,
    val description: String? = null,
    val date: String,
    val mood: String? = null
)

// Reply from scheduled confirm/skip/pay-now/process (functions/api/scheduled/*).
data class ScheduledActionResult(
    val success: Boolean = true,
    val message: String? = null,
    val processed: Int? = null,
    val pendingConfirmation: Int? = null
)

/** Shared anomaly row for transactions/anomalies categories + outliers. */
data class AnomalyReport(
    val categories: List<AnomalyCategory>,
    val outliers: List<AnomalyOutlier>,
    val thisMonth: Double,
    val lastMonth: Double,
    val diff: Double
)
data class AnomalyCategory(val category: String?, val thisMonth: Double, val lastMonth: Double)
data class AnomalyOutlier(val amount: Double, val description: String?, val category: String?)

data class CreateScheduledRequest(
    val accountId: Long,
    val categoryId: Long? = null,
    val amount: Double,
    val type: TransactionType,
    val description: String? = null,
    val frequency: String = "monthly",
    val nextDate: String? = null
)

data class HealthScore(
    val score: Int,
    val factors: Map<String, HealthFactor>
)

data class HealthFactor(
    val score: Int,
    val value: String?,
    val label: String?,
    val recommendation: String?
)

data class Forecast(
    val points: List<ForecastPoint>,
    val averageMonthlyExpense: Double
)

data class ForecastPoint(
    val month: String,
    val predictedExpense: Double
)

data class MonthlyStat(
    val month: String,
    val income: Double,
    val expense: Double,
    val net: Double
)

data class BudgetVsActual(
    val categoryId: Long,
    val name: String,
    val budget: Double,
    val spent: Double,
    val percentage: Double
)

data class ChatMessage(
    val role: String,
    val content: String
)

data class ChatResponse(
    val text: String,
    val actions: List<SuggestedAction> = emptyList()
)

data class SuggestedAction(
    val type: String,
    val data: Map<String, String> = emptyMap()
)

data class UserSettings(
    val currency: String,
    val dateFormat: String?,
    val language: String,
    val timezone: String,
    val theme: String,
    val hasSeenTutorial: Boolean,
    val animationMode: String?,
    /** "full", "reduced" or "disabled". */
    val animationLevel: String
)

data class UpdateSettingsRequest(
    val currency: String? = null,
    val dateFormat: String? = null,
    val language: String? = null,
    val timezone: String? = null,
    val theme: String? = null,
    val animationMode: String? = null,
    val animationLevel: String? = null
)
