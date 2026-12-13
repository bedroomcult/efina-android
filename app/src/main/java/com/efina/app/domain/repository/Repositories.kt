package com.efina.app.domain.repository

import com.efina.app.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Repository contracts. Each maps 1:1 onto endpoints that exist in
 * functions/api/, verified by tools/check-api-contract.mjs.
 */

interface AuthRepository {
    suspend fun login(email: String, password: String): Result<User>
    suspend fun loginWithGoogle(credential: String): Result<User>
    suspend fun register(name: String, email: String, password: String): Result<User>
    /** Restores the session from encrypted storage without a network call. */
    fun currentUserFlow(): Flow<User?>
    suspend fun refreshCurrentUser(): Result<User>

    /**
     * Re-issues the CSRF token. Required because CSRF JWTs expire in 24 h while
     * the session lasts 7 days; without it every write 403s after a day.
     */
    suspend fun refreshCsrfToken(): Result<Unit>
    suspend fun logout(): Result<Unit>
    /** Clears the local session immediately, without a network call. */
    fun clearSession()
    fun isLoggedIn(): Boolean
    suspend fun requestPasswordReset(email: String): Result<Unit>
    /** After a successful reset the server invalidates every session; caller clears local state. */
    suspend fun confirmPasswordReset(token: String, password: String): Result<Unit>
    suspend fun getSessions(): Result<List<DeviceSession>>
    suspend fun revokeSession(id: String): Result<Unit>
    suspend fun revokeOtherSessions(): Result<Unit>
    suspend fun updateProfile(name: String): Result<User>
    suspend fun getUserExport(): Result<String>
}

interface AccountRepository {
    suspend fun getAccounts(): Result<List<Account>>

    /**
     * The local mirror, as a stream.
     *
     * Room is the source of truth, so a screen observes this instead of calling
     * [getAccounts] and holding the result. The default keeps any other
     * implementation working; the real one reads the database.
     */
    fun observeAccounts(): Flow<List<Account>> = flow { emit(getAccounts().getOrDefault(emptyList())) }
    suspend fun createAccount(request: CreateAccountRequest): Result<Account>
    suspend fun updateAccount(id: Long, request: UpdateAccountRequest): Result<Account>
    suspend fun deleteAccount(id: Long): Result<Unit>
    suspend fun setShared(id: Long, familyId: Long?): Result<Account>
    suspend fun getMembers(id: Long): Result<AccountMembers>
    suspend fun shareWith(id: Long, userId: Long, role: AccountShareRole): Result<Unit>
    suspend fun removeMember(id: Long, userId: Long): Result<Unit>
}

data class AccountMembers(
    val role: AccountShareRole?,
    val owner: FamilyMember?,
    val members: List<AccountMember>
)

interface TransactionRepository {
    suspend fun getTransactions(filter: TransactionFilter): Result<TransactionPage>

    /** The local mirror, as a stream. See [AccountRepository.observeAccounts]. */
    fun observeTransactions(): Flow<List<Transaction>> =
        flow { emit(getTransactions(TransactionFilter(limit = 500)).getOrNull()?.transactions ?: emptyList()) }

    /**
     * The mirrored window, paged.
     *
     * The mirror already holds the whole 12-month window, so paging here is a
     * local query rather than a network walk: scrolling never waits and works
     * offline. Filters and search become SQL.
     */
    fun pagedTransactions(filter: TransactionFilter): Flow<androidx.paging.PagingData<Transaction>> =
        flow { emit(androidx.paging.PagingData.empty()) }
    suspend fun createTransaction(request: CreateTransactionRequest): Result<Transaction>
    suspend fun updateTransaction(id: Long, request: UpdateTransactionRequest): Result<Transaction>
    suspend fun deleteTransaction(id: Long): Result<Unit>
    suspend fun createTransfer(request: CreateTransferRequest): Result<Unit>
    /** Server-side atomic split; balance unchanged. Direct call, then mirror pull. */
    suspend fun splitTransaction(id: Long, request: SplitTransactionRequest): Result<Transaction>
    suspend fun getAnomalies(): Result<AnomalyReport>
}

data class TransactionPage(
    val transactions: List<Transaction>,
    val total: Int,
    val limit: Int,
    val offset: Int
) {
    val hasMore: Boolean get() = offset + transactions.size < total
}

interface CategoryRepository {
    suspend fun getCategories(): Result<List<Category>>

    /** The local mirror, as a stream. See [AccountRepository.observeAccounts]. */
    fun observeCategories(): Flow<List<Category>> = flow { emit(getCategories().getOrDefault(emptyList())) }
    suspend fun createCategory(request: CreateCategoryRequest): Result<Category>
    suspend fun updateCategory(id: Long, request: UpdateCategoryRequest): Result<Category>
    suspend fun deleteCategory(id: Long): Result<Unit>
}

interface BudgetRepository {
    suspend fun getBudgets(): Result<List<Budget>>

    /** The local mirror, as a stream. See [AccountRepository.observeAccounts]. */
    fun observeBudgets(): Flow<List<Budget>> = flow { emit(getBudgets().getOrDefault(emptyList())) }
    suspend fun createBudget(request: CreateBudgetRequest): Result<Budget>
    suspend fun updateBudget(id: Long, request: UpdateBudgetRequest): Result<Budget>
    suspend fun deleteBudget(id: Long): Result<Unit>
    /** Share with a family, or pass null to make it personal again. */
    suspend fun setBudgetSharing(id: Long, familyId: Long?): Result<Budget>
    suspend fun getBudgetVsActual(): Result<List<BudgetVsActual>>
}

interface GoalRepository {
    suspend fun getGoals(): Result<List<Goal>>

    /** The local mirror, as a stream. See [AccountRepository.observeAccounts]. */
    fun observeGoals(): Flow<List<Goal>> = flow { emit(getGoals().getOrDefault(emptyList())) }
    suspend fun createGoal(request: CreateGoalRequest): Result<Goal>
    suspend fun updateGoal(id: Long, request: UpdateGoalRequest): Result<Goal>
    suspend fun deleteGoal(id: Long): Result<Unit>
    suspend fun addFunds(id: Long, amount: Double, accountId: Long): Result<Unit>
}

interface DebtRepository {
    suspend fun getDebts(): Result<List<Debt>>

    /** The local mirror, as a stream. See [AccountRepository.observeAccounts]. */
    fun observeDebts(): Flow<List<Debt>> = flow { emit(getDebts().getOrDefault(emptyList())) }
    suspend fun createDebt(request: CreateDebtRequest): Result<Debt>
    suspend fun updateDebt(id: Long, request: UpdateDebtRequest): Result<Debt>
    suspend fun deleteDebt(id: Long): Result<Unit>
    suspend fun payDebt(id: Long, request: PayDebtRequest): Result<Unit>
}

interface ScheduledRepository {
    suspend fun getScheduled(): Result<List<ScheduledTransaction>>

    /** The local mirror, as a stream. See [AccountRepository.observeAccounts]. */
    fun observeScheduled(): Flow<List<ScheduledTransaction>> =
        flow { emit(getScheduled().getOrDefault(emptyList())) }
    suspend fun createScheduled(request: CreateScheduledRequest): Result<ScheduledTransaction>
    suspend fun deleteScheduled(id: Long): Result<Unit>
    suspend fun setScheduledActive(id: Long, active: Boolean): Result<Unit>
    suspend fun confirmScheduled(id: Long): Result<ScheduledActionResult>
    suspend fun skipScheduled(id: Long): Result<ScheduledActionResult>
    suspend fun payNowScheduled(id: Long): Result<ScheduledActionResult>
    suspend fun processScheduled(): Result<ScheduledActionResult>
}

interface SettingsRepository {
    suspend fun getSettings(): Result<UserSettings>
    suspend fun updateSettings(request: UpdateSettingsRequest): Result<UserSettings>
    suspend fun changePassword(current: String, next: String): Result<Unit>
}

interface InsightsRepository {
    suspend fun getAchievements(): Result<List<Achievement>>
    suspend fun markAchievementSeen(id: String): Result<Unit>
    suspend fun getLeaderboard(limit: Int = 20): Result<List<LeaderboardEntry>>
    suspend fun getForecast(days: Int = 30): Result<Forecast>
    suspend fun getHealthScore(): Result<HealthScore>
    suspend fun getUserStats(): Result<UserStats>
    suspend fun getHeatmap(): Result<List<HeatmapDay>>
    suspend fun getMonthlyStats(months: Int = 6): Result<List<MonthlyStat>>
    suspend fun getXpHistory(limit: Int = 50): Result<XpHistory>
    suspend fun getNotifications(limit: Int = 50): Result<List<AppNotification>>
    suspend fun deleteNotification(id: Long): Result<Unit>
    suspend fun markAllNotificationsRead(): Result<Unit>
}

interface FamilyRepository {
    suspend fun getFamilies(): Result<List<FamilyGroup>>
    suspend fun createFamily(name: String): Result<FamilyGroup>
    suspend fun getFamily(id: Long): Result<FamilyGroup>
    suspend fun createInvite(id: Long): Result<String>
    suspend fun acceptInvite(code: String): Result<FamilyGroup>
    suspend fun removeMember(id: Long, userId: Long): Result<Unit>
}

interface ChatRepository {
    suspend fun send(message: String, history: List<ChatMessage>): Result<ChatResponse>
}
