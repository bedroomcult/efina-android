package com.efina.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wire models for the Efina backend.
 *
 * Field names mirror the JSON the Pages Functions actually return, which in turn
 * mirrors the D1 column names (snake_case). Nothing here is renamed to "look
 * Kotlin"; a mapping layer in Mappers.kt handles the domain translation, so a
 * backend column rename surfaces as one compile error instead of silent nulls.
 *
 * The JSON reader is configured with `ignoreUnknownKeys = true` (AppModule), so
 * adding a backend column never breaks the client.
 */

// ─────────────────────────── Auth ───────────────────────────

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String
)

@Serializable
data class RegisterRequestDto(
    val email: String,
    val password: String,
    val name: String? = null
)

@Serializable
data class CsrfTokenDto(val csrfToken: String)

@Serializable
data class GoogleLoginRequestDto(
    val credential: String
)

@Serializable
data class ForgotPasswordRequestDto(
    val email: String
)

/** POST auth/reset-password/confirm {token,password}; password min 6 server-side. */
@Serializable
data class ResetPasswordConfirmRequestDto(
    val token: String,
    val password: String
)

/** GET auth/sessions row: bare array, id is a UUID string. */
@Serializable
data class SessionDeviceDto(
    val id: String,
    val device_info: String? = null,
    val ip_address: String? = null,
    val last_active: String? = null,
    val created_at: String? = null,
    val is_current: Int = 0
)

/** `POST auth/login` and `POST auth/register` both return this. */
@Serializable
data class AuthResponseDto(
    val token: String,
    val csrfToken: String? = null,
    val user: UserDto
)

// ─────────────────────────── User ───────────────────────────

@Serializable
data class UserDto(
    val id: Long,
    val email: String,
    val name: String? = null,
    val role: String = "user",
    val plan_id: String = "free",
    @SerialName("theme") val theme: String? = null,
    val language: String? = null,
    val currency: String? = null,
    val timezone: String? = null,
    @Serializable(with = LenientBoolean::class)
    val has_seen_tutorial: Boolean = false,
    @Serializable(with = LenientBoolean::class)
    val force_onboarding: Boolean = false,
    val account_count: Int = 0
)

@Serializable
data class UpdateUserRequestDto(
    val name: String? = null,
    val force_onboarding: Int? = null
)

@Serializable
data class ChangePasswordRequestDto(
    /** functions/api/user/change-password.js destructures oldPassword/newPassword. */
    val oldPassword: String,
    val newPassword: String
)

// ─────────────────────────── Accounts ───────────────────────────

@Serializable
data class AccountDto(
    val id: Long,
    /** Not sent by thin projections such as /ai/context. */
    val user_id: Long = 0,
    val name: String,
    val type: String = "Bank",
    val balance: Double = 0.0,
    val currency: String = "IDR",
    val description: String? = null,
    val initial_balance: Double = 0.0,
    /** accounts are ordered by display_order; order_index is always 0. */
    val display_order: Int = 0,
    val disabled: Int = 0,
    val color: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
    // Sharing (migration 0079)
    val family_id: Long? = null,
    val is_shared: Int = 0,
    /** 'admin' | 'member' | 'viewer' — computed per caller by the API. */
    val account_role: String? = null,
    val member_count: Int = 0,

    /** Server version, for the offline delta and conflict checks. */
    val sync_seq: Long = 0
)

@Serializable
data class CreateAccountRequestDto(
    val name: String,
    val type: String,
    val balance: Double = 0.0,
    val currency: String = "IDR",
    val description: String? = null,
    val color: String? = null,
    val family_id: Long? = null
)

@Serializable
data class UpdateAccountRequestDto(
    val name: String,
    val type: String,
    val balance: Double,
    val currency: String,
    val description: String? = null,
    val color: String? = null,
    /**
     * "adjustment" or "starting_balance". accounts/[id].js only writes the
     * reconciliation transaction, or shifts initial_balance, when this is set;
     * omitting it silently takes the plain-UPDATE branch.
     */
    val update_strategy: String? = null,
    val date: String? = null
)

/**
 * PATCH accounts/{id} is polymorphic: sharing returns a full account row plus
 * account_role, unsharing returns only `{ is_shared: false, family_id: null }`.
 * Every field is optional so either branch parses; callers reload the account
 * rather than trusting this payload.
 */
@Serializable
data class SharingResultDto(
    val id: Long? = null,
    val name: String? = null,
    /** SQLite 1 on the share branch, `false` on the unshare branch. */
    @Serializable(with = LenientBoolean::class)
    val is_shared: Boolean = false,
    val family_id: Long? = null,
    val account_role: String? = null
)

@Serializable
data class UpdateAccountSharingRequestDto(
    val family_id: Long? = null
)

@Serializable
data class RecalculateResultDto(
    val id: Long,
    val name: String,
    val currentBalance: Double = 0.0,
    val calculatedBalance: Double = 0.0,
    val discrepancy: Boolean = false,
    val currency: String = "IDR"
)

// ─────────────────────────── Transactions ───────────────────────────

/** `GET transactions` returns an envelope, not a bare array. */
@Serializable
data class TransactionsPageDto(
    val transactions: List<TransactionDto> = emptyList(),
    val total: Int = 0,
    val limit: Int = 20,
    val offset: Int = 0
)

@Serializable
data class TransactionDto(
    val id: Long,
    val user_id: Long = 0,
    val account_id: Long,
    val category_id: Long? = null,
    val amount: Double,
    val type: String,
    val description: String? = null,
    val date: String,
    val created_at: String? = null,
    val updated_at: String? = null,
    val to_account_id: Long? = null,
    val transfer_pair_id: String? = null,
    val debt_id: Long? = null,
    val mood: String? = null,
    val source: String? = null,
    val family_id: Long? = null,
    // Joined by the list query
    val account_name: String? = null,
    val account_color: String? = null,
    val account_role: String? = null,
    /** Present only if the backend joins it; the client falls back to the
     *  accounts list, since the transactions query does not select currency. */
    val account_currency: String? = null,
    val to_account_name: String? = null,
    val category_name: String? = null,
    val category_color: String? = null,
    val category_icon: String? = null,
    /** The user who originally created this row. Stays unchanged on ownership transfer. */
    val creator_user_id: Long? = null,
    /** Resolved name of the creator (from the users table). */
    val creator_name: String? = null,

    /** Server version, for the offline delta and conflict checks. */
    val sync_seq: Long = 0
)

/**
 * POST /api/transactions returns `{ transaction, gamification }`, not a bare
 * transaction — functions/api/transactions/index.js returns that envelope at
 * 201. PUT returns a flat row. The asymmetry is real, so it is modelled rather
 * than papered over.
 *
 * `gamification` is kept as a generic map: the client does not act on it yet, and
 * pinning its shape here would break the moment the backend adds a field.
 */
@Serializable
data class CreatedTransactionDto(
    val transaction: TransactionDto,
    val gamification: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()
)

@Serializable
data class CreateTransactionRequestDto(
    val account_id: Long,
    val category_id: Long? = null,
    val amount: Double,
    val type: String,
    val description: String? = null,
    val date: String,
    val mood: String? = null,
    val source: String = "android"
)

@Serializable
data class UpdateTransactionRequestDto(
    val account_id: Long,
    val category_id: Long? = null,
    val amount: Double,
    val type: String,
    val description: String? = null,
    val date: String,
    val mood: String? = null
)

// ─────────────────────────── Transfers ───────────────────────────

@Serializable
data class CreateTransferRequestDto(
    val from_account_id: Long,
    val to_account_id: Long,
    val amount: Double,
    val date: String,
    val description: String? = null
)

/** `POST transfers` returns the pair plus the shared pair id. */
@Serializable
data class TransferResultDto(
    val transfer_pair_id: String? = null,
    val from_transaction: TransactionDto? = null,
    val to_transaction: TransactionDto? = null
)

// ─────────────────────────── Categories ───────────────────────────

@Serializable
data class CategoryDto(
    val id: Long,
    val user_id: Long = 0,
    val name: String,
    val icon: String? = null,
    val color: String? = null,
    val parent_id: Long? = null,
    val is_system: Int = 0,
    val family_id: Long? = null,
    val created_at: String? = null,
    /** Present on some list responses. */
    val type: String? = null,
    /** True when the category is shared with the caller's family. */
    @Serializable(with = LenientBoolean::class)
    val is_shared: Boolean = false,
    /** GET categories returns roots with their children nested one level deep. */
    val subcategories: List<CategoryDto> = emptyList(),

    /** Server version, for the offline delta and conflict checks. */
    val sync_seq: Long = 0
)

@Serializable
data class CreateCategoryRequestDto(
    val name: String,
    val type: String? = null,
    val parent_id: Long? = null,
    val color: String? = null,
    val icon: String? = null
)

@Serializable
data class UpdateCategoryRequestDto(
    val name: String? = null,
    val parent_id: Long? = null,
    val color: String? = null,
    val icon: String? = null
)

// ─────────────────────────── Budgets ───────────────────────────

@Serializable
data class BudgetDto(
    val id: Long,
    val user_id: Long = 0,
    val category_id: Long,
    val amount: Double,
    val period_type: String,
    val period_start: String? = null,
    /** Computed by the list endpoint, not a column. */
    val period_end: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
    // Joined by the list query
    val category_name: String? = null,
    val category_color: String? = null,
    val category_icon: String? = null,
    val spent: Double = 0.0,
    /** Which family this budget is shared with; null for a personal budget. */
    val family_id: Long? = null,
    /**
     * 1 when shared. Held as Int rather than Boolean for the same reason as
     * AccountDto.is_shared: D1 returns the raw SQLite integer, and LenientBoolean would
     * only be needed if this were a Boolean.
     */
    val is_shared: Int = 0,

    /** Server version, for the offline delta and conflict checks. */
    val sync_seq: Long = 0
)

/**
 * `PATCH budgets/{id}` — toggle sharing.
 *
 * An absent or null `family_id` makes the budget personal again. The client JSON is
 * configured with explicitNulls = false, so a null is omitted from the body entirely; the
 * handler tests `familyId === null || familyId === undefined`, which is why both forms
 * unshare. Documented because "unshare sends nothing" is surprising on the wire.
 */
@Serializable
data class UpdateBudgetSharingRequestDto(
    val family_id: Long? = null
)

@Serializable
data class CreateBudgetRequestDto(
    val category_id: Long,
    val amount: Double,
    val period_type: String
)

@Serializable
data class UpdateBudgetRequestDto(
    /** budgets/[id].js PUT reads only these two; category_id is ignored server-side. */
    val amount: Double? = null,
    val period_type: String? = null
)

@Serializable
data class BudgetVsActualDto(
    val period_type: String? = null,
    val total_budget: Double = 0.0,
    val total_spent: Double = 0.0,
    val categories: List<BudgetVsActualItemDto> = emptyList()
)

@Serializable
data class BudgetVsActualItemDto(
    val category_id: Long,
    val category_name: String? = null,
    val budget: Double = 0.0,
    val spent: Double = 0.0,
    val remaining: Double = 0.0,
    val percentage: Double = 0.0
)

// ─────────────────────────── Goals ───────────────────────────

@Serializable
data class GoalDto(
    val id: Long,
    val user_id: Long = 0,
    val name: String,
    val target_amount: Double,
    val current_amount: Double = 0.0,
    val target_date: String? = null,
    val icon: String? = null,
    val linked_account_id: Long? = null,
    val goal_id: Long? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
    val start_date: String? = null,
    val period_type: String? = null,
    /** The backend joins accounts and returns this; it was being dropped. */
    val account_name: String? = null,

    /** Server version, for the offline delta and conflict checks. */
    val sync_seq: Long = 0
)

@Serializable
data class CreateGoalRequestDto(
    val name: String,
    val target_amount: Double,
    val current_amount: Double = 0.0,
    /** Required by the handler, and only YYYY-MM-DD is accepted. */
    val start_date: String,
    val target_date: String,
    val period_type: String = "monthly",
    val linked_account_id: Long? = null
    // functions/api/goals/index.js destructures exactly these seven; it does not
    // read an icon, so sending one would be silently discarded.
)

@Serializable
data class UpdateGoalRequestDto(
    val name: String? = null,
    val target_amount: Double? = null,
    val current_amount: Double? = null,
    /** goals/[id].js binds these straight into the UPDATE, so null means a D1 type error. */
    val start_date: String? = null,
    val target_date: String? = null,
    val period_type: String? = null,
    val linked_account_id: Long? = null
)

/** `POST goals/{id}/add-funds` returns a summary, not a goal row. */
@Serializable
data class GoalFundsResultDto(
    val success: Boolean = false,
    val current_amount: Double = 0.0,
    val progress: Double = 0.0,
    val status: String = "active",
    val message: String? = null
)

@Serializable
data class AddGoalFundsRequestDto(
    val amount: Double,
    val account_id: Long
)

// ─────────────────────────── Debts ───────────────────────────

/** `GET debts` wraps the rows; POST and PUT return a bare row. */
@Serializable
data class DebtsResponseDto(
    val debts: List<DebtDto> = emptyList()
)

/** Mirrors a `SELECT * FROM debts` row. Column names, not domain names. */
@Serializable
data class DebtDto(
    val id: Long,
    val user_id: Long = 0,
    val person_name: String = "",
    val total_amount: Double = 0.0,
    val remaining_amount: Double = 0.0,
    val interest_rate: Double? = null,
    val minimum_payment: Double? = null,
    val due_date: String? = null,
    val account_id: Long? = null,
    val type: String = "debt",
    val status: String = "active",
    val notes: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,

    /** Server version, for the offline delta and conflict checks. */
    val sync_seq: Long = 0
)

@Serializable
data class CreateDebtRequestDto(
    /** The handler requires person_name and reads description (into notes). */
    val person_name: String,
    val amount: Double,
    val due_date: String? = null,
    val type: String = "debt",
    val description: String? = null
)

@Serializable
data class UpdateDebtRequestDto(
    val person_name: String? = null,
    val amount: Double? = null,
    val remaining_amount: Double? = null,
    val due_date: String? = null,
    val type: String? = null,
    val description: String? = null
)

/** `POST debts/{id}/pay` returns a summary, not a debt row. */
@Serializable
data class DebtPaymentResponseDto(
    val success: Boolean = false,
    val remaining_amount: Double = 0.0,
    val status: String = "active",
    val message: String? = null
)

@Serializable
data class PayDebtRequestDto(
    val amount: Double,
    val account_id: Long? = null,
    val create_transaction: Boolean = false,
    val date: String? = null
)

// ─────────────────────────── Scheduled ───────────────────────────

@Serializable
data class ScheduledDto(
    val id: Long,
    val user_id: Long = 0,
    val account_id: Long,
    val category_id: Long? = null,
    val amount: Double,
    val type: String,
    val description: String? = null,
    val frequency: String = "monthly",
    /** Column is next_run_date; the client previously sent next_date and got a 400. */
    val next_run_date: String? = null,
    val last_run_date: String? = null,
    val interval_value: Int = 1,
    val day_of_month: Int? = null,
    val is_active: Int = 1,
    /** D1 returns 0/1 or true/false; parse leniently. */
    @Serializable(with = LenientBoolean::class)
    val requires_confirmation: Boolean = false,
    val is_recurring: Int = 1,
    val total_occurrences: Int? = null,
    val completed_occurrences: Int = 0,
    val created_at: String? = null,

    /** Server version, for the offline delta and conflict checks. */
    val sync_seq: Long = 0
)

@Serializable
data class CreateScheduledRequestDto(
    val account_id: Long,
    val category_id: Long? = null,
    val amount: Double,
    val type: String,
    val description: String? = null,
    val frequency: String = "monthly",
    val interval_value: Int = 1,
    val day_of_month: Int? = null,
    /** Required by the handler; it rejects a body without it. */
    val next_run_date: String,
    val is_recurring: Int = 1,
    val total_occurrences: Int? = null
)

@Serializable
data class UpdateScheduledRequestDto(
    val account_id: Long? = null,
    val category_id: Long? = null,
    val amount: Double? = null,
    val type: String? = null,
    val description: String? = null,
    val frequency: String? = null,
    val interval_value: Int? = null,
    val day_of_month: Int? = null,
    val next_run_date: String? = null,
    val is_active: Int? = null,
    val is_recurring: Int? = null,
    val total_occurrences: Int? = null
)

/** POST transactions/{id}/split. Sign derived server-side; date must be YYYY-MM-DDTHH:mm:ss. */
@Serializable
data class SplitTransactionRequestDto(
    val split_amount: Double,
    val category_id: Long? = null,
    val description: String? = null,
    val date: String,
    val mood: String? = null
)

/** scheduled confirm/skip/pay-now/process replies. */
@Serializable
data class ScheduledActionResultDto(
    val success: Boolean = false,
    val message: String? = null,
    val next_run_date: String? = null,
    val processed: Int? = null,
    val pendingConfirmation: Int? = null
)

/** GET user/stats: {stats:{...userStats,xp_progress_percent}, achievements:[...]}. */
@Serializable
data class UserStatsResponseDto(
    val stats: UserStatsDto = UserStatsDto(),
    val achievements: List<AchievementDto> = emptyList()
)

@Serializable
data class UserStatsDto(
    val active_streak: Int = 0,
    val total_transactions: Int = 0,
    val last_transaction_date: String? = null,
    val role: String? = null,
    val profile_picture: String? = null,
    val created_at: String? = null,
    val xp: Int = 0,
    val level: Int = 1,
    val tier: String? = null,
    val xp_to_next_level: Int = 0,
    val last_level_up_at: String? = null,
    val xp_progress_percent: Int = 0
)

/** GET user/heatmap returns {data:[...]} — the wire wrapper. */
@Serializable
data class HeatmapResponseDto(
    val data: List<HeatmapDayDto> = emptyList(),
    val user_created_at: String? = null
)

/** GET user/export payload. All lists keep the backend join columns. */
@Serializable
data class UserExportDto(
    val export_date: String? = null,
    val user: UserExportUserDto? = null,
    val settings: UserExportSettingsDto? = null,
    val accounts: List<AccountDto> = emptyList(),
    val transactions: List<ExportTransactionDto> = emptyList(),
    val categories: List<CategoryDto> = emptyList(),
    val budgets: List<BudgetDto> = emptyList()
)

@Serializable
data class UserExportUserDto(
    val id: Long = 0,
    val email: String? = null,
    val name: String? = null,
    val created_at: String? = null
)

@Serializable
data class UserExportSettingsDto(
    val currency: String? = null,
    val language: String? = null,
    val timezone: String? = null,
    val theme: String? = null
)

@Serializable
data class ExportTransactionDto(
    val id: Long = 0,
    val account_id: Long = 0,
    val category_id: Long? = null,
    val amount: Double = 0.0,
    val type: String? = null,
    val description: String? = null,
    val date: String? = null,
    val mood: String? = null,
    val account_name: String? = null,
    val category_name: String? = null,
    val parent_category_name: String? = null
)

/** GET transactions/anomalies -> {categories,outliers,totals}. */
@Serializable
data class AnomaliesResponseDto(
    val categories: List<AnomalyCategoryDto> = emptyList(),
    val outliers: List<AnomalyOutlierDto> = emptyList(),
    val totals: AnomalyTotalsDto? = null
)

@Serializable
data class AnomalyCategoryDto(
    val category: String? = null,
    val this_month: Double = 0.0,
    val last_month: Double = 0.0
)

@Serializable
data class AnomalyOutlierDto(
    val amount: Double = 0.0,
    val description: String? = null,
    val category: String? = null
)

@Serializable
data class AnomalyTotalsDto(
    val thisMonth: Double = 0.0,
    val lastMonth: Double = 0.0,
    val diff: Double = 0.0
)

/** POST achievements/{id}/seen body (seen_at optional server-side). */
@Serializable
data class AchievementSeenRequestDto(
    val seen_at: String? = null
)

// ─────────────────────────── Notifications ───────────────────────────

@Serializable
data class NotificationDto(
    val id: Long,
    val user_id: Long = 0,
    val title: String,
    /** The column is `message`; `body` never existed. */
    val message: String? = null,
    val type: String = "info",
    val link: String? = null,
    val is_read: Int = 0,
    val created_at: String? = null
)

// ─────────────────────────── Settings ───────────────────────────

@Serializable
data class UserSettingsDto(
    val user_id: Long = 0,
    val currency: String = "IDR",
    val date_format: String? = null,
    val language: String = "id",
    val timezone: String = "Asia/Jakarta",
    val theme: String = "light",
    val has_seen_tutorial: Int = 0,
    val animation_mode: String? = null,
    /** D1 column is TEXT DEFAULT 'reduced'; values are full|reduced|disabled. */
    val animation_level: String = "reduced"
)

@Serializable
data class UpdateSettingsRequestDto(
    val currency: String? = null,
    val date_format: String? = null,
    val language: String? = null,
    val timezone: String? = null,
    val theme: String? = null,
    val animation_mode: String? = null,
    val animation_level: String? = null
)

// ─────────────────────────── AI ───────────────────────────

@Serializable
data class ChatRequestDto(
    val message: String,
    val history: List<ChatMessageDto> = emptyList(),
    /**
     * ai/chat.js only builds the financial prompt when this object is present, and
     * reads it field by field (totalBalance, accountCount, activeGoals, accounts[],
     * categories[], budgets[], planned[], trends). It was typed String here, which
     * the server could never read. No chat screen calls this yet, so the shape is
     * declared correctly rather than left wrong for whoever wires it up.
     */
    val context: ChatFinancialContextDto? = null
)

/** The fields functions/api/ai/chat.js actually reads off `context`. */
@Serializable
data class ChatFinancialContextDto(
    val totalBalance: Double = 0.0,
    val accountCount: Int = 0,
    val activeGoals: Int = 0,
    val accounts: List<ChatContextAccountDto> = emptyList(),
    val categories: List<ChatContextCategoryDto> = emptyList(),
    val budgets: List<ChatContextBudgetDto> = emptyList(),
    val planned: List<ChatContextPlannedDto> = emptyList(),
    val trends: ChatContextTrendsDto? = null
)

@Serializable
data class ChatContextAccountDto(val id: Long, val name: String, val balance: Double = 0.0)

@Serializable
data class ChatContextCategoryDto(
    val id: Long,
    val name: String,
    val subcategories: List<ChatContextCategoryDto> = emptyList()
)

@Serializable
data class ChatContextBudgetDto(
    val category: String,
    val spent: Double = 0.0,
    val limit: Double = 0.0,
    val percent: Double = 0.0
)

@Serializable
data class ChatContextPlannedDto(
    val description: String,
    val amount: Double = 0.0,
    val frequency: String = "",
    val nextDate: String = ""
)

@Serializable
data class ChatContextTrendsDto(val avgDailyExpense: Double = 0.0)

@Serializable
data class ChatMessageDto(
    val role: String,
    val content: String
)

@Serializable
data class ChatResponseDto(
    val response: String = "",
    val reply: String? = null,
    val actions: List<SuggestedActionDto> = emptyList()
)

@Serializable
data class SuggestedActionDto(
    val type: String,
    val data: Map<String, String> = emptyMap()
)

@Serializable
data class AiContextDto(
    val accounts: List<AccountDto> = emptyList(),
    val summary: Map<String, String> = emptyMap()
)

// ─────────────────────────── Gamification ───────────────────────────

@Serializable
data class AchievementDto(
    /** `achievements.id` is TEXT PRIMARY KEY, not an integer. */
    val id: String,
    val name: String,
    val description: String? = null,
    val icon: String? = null,
    val color: String? = null,
    val type: String? = null,
    val tier: String? = null,
    val xp_reward: Int = 0,
    val target: Int = 0,
    val progress: Int = 0,
    /** The server only sends achieved_at; unlocked is derived from it. */
    val achieved_at: String? = null
) {
    val achieved: Boolean get() = !achieved_at.isNullOrBlank()
}

@Serializable
data class XpHistoryDto(
    val history: List<XpHistoryEntryDto> = emptyList(),
    val total: Int = 0,
    @SerialName("totalXP") val totalXp: Int = 0,
    @SerialName("xpBySource") val xpBySource: List<Map<String, String>> = emptyList()
)

@Serializable
data class XpHistoryEntryDto(
    val id: Long,
    val amount: Int = 0,
    val source: String? = null,
    val source_id: String? = null,
    val created_at: String? = null
)

@Serializable
data class LeaderboardPageDto(
    val leaderboard: List<LeaderboardEntryDto> = emptyList(),
    val total: Int = 0,
    /** The backend sends `userRank`; `currentUserRank` never existed. */
    @SerialName("userRank") val userRank: Int? = null
)

@Serializable
data class LeaderboardEntryDto(
    val rank: Int = 0,
    /** The server selects `u.id`; a required `user_id` threw MissingFieldException. */
    @SerialName("user_id") val userIdAlias: Long? = null,
    val id: Long? = null,
    val name: String? = null,
    val xp: Int = 0,
    val level: Int = 1,
    val tier: String? = null
) {
    val userId: Long get() = userIdAlias ?: id ?: 0L
}

// ─────────────────────────── Reporting ───────────────────────────

@Serializable
data class ForecastDto(
    val forecast: List<ForecastPointDto> = emptyList(),
    val average_monthly_expense: Double = 0.0,
    val averageMonthlyExpense: Double? = null
)

@Serializable
data class ForecastPointDto(
    val date: String = "",
    val projectedBalance: Double = 0.0,
    val income: Double = 0.0,
    val expense: Double = 0.0,
    val netChange: Double = 0.0
)

@Serializable
data class HealthScoreDto(
    val score: Int = 0,
    /** The server sends `components`. */
    val components: Map<String, HealthFactorDto> = emptyMap()
)

@Serializable
data class HealthFactorDto(
    val score: Int = 0,
    val value: Double = 0.0,
    val label: String? = null,
    val recommendation: String? = null
)

@Serializable
data class HeatmapDayDto(
    val date: String,
    val count: Int = 0,
    val total: Double = 0.0
)

/** `GET user/monthly-stats` — server returns {monthlyStats:[...]} (verified). */
@Serializable
data class MonthlyStatsResponseDto(
    val monthlyStats: List<MonthlyStatDto> = emptyList()
)

@Serializable
data class MonthlyStatDto(
    val month: String,
    val income: Double = 0.0,
    val expense: Double = 0.0,
    val net: Double = 0.0
)

// ─────────────────────────── Family ───────────────────────────

@Serializable
data class FamilyGroupDto(
    val id: Long,
    val name: String,
    val created_by_user_id: Long = 0,
    val created_at: String? = null,
    val member_role: String? = null,
    val member_count: Int = 0,
    val members: List<FamilyMemberDto> = emptyList()
)

@Serializable
data class FamilyMemberDto(
    val id: Long = 0,
    val user_id: Long,
    val role: String = "member",
    val joined_at: String? = null,
    val name: String? = null,
    val email: String? = null
)

@Serializable
data class CreateFamilyRequestDto(
    val name: String
)

@Serializable
data class InviteFamilyMemberRequestDto(
    val email: String? = null
)

@Serializable
data class FamilyInviteDto(
    val code: String,
    val expires_at: String? = null
)

/** `POST families/invites/accept` returns { family: {id,name}, member_role }. */
@Serializable
data class AcceptInviteResponseDto(
    val family: FamilyGroupDto? = null,
    val member_role: String = "member"
)

@Serializable
data class AcceptInviteRequestDto(
    val code: String
)

// ─────────────────────────── Shared accounts ───────────────────────────

@Serializable
data class AccountMembersDto(
    val account_role: String? = null,
    val family_id: Long? = null,
    val is_shared: Boolean = false,
    val owner: AccountOwnerDto? = null,
    val members: List<AccountMemberDto> = emptyList()
)

@Serializable
data class AccountOwnerDto(
    val user_id: Long,
    val name: String? = null,
    val email: String? = null
)

@Serializable
data class AccountMemberDto(
    val id: Long = 0,
    val user_id: Long,
    val role: String = "member",
    val joined_at: String? = null,
    val name: String? = null,
    val email: String? = null
)

@Serializable
data class ShareAccountRequestDto(
    val userId: Long,
    val role: String = "member",
    val family_id: Long? = null
)

@Serializable
data class RemoveMemberRequestDto(
    val userId: Long
)

// ─────────────────────────── Errors ───────────────────────────

@Serializable
data class ErrorResponseDto(
    val error: String? = null,
    val code: String? = null
)
