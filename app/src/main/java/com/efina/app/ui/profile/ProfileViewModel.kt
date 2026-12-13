package com.efina.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.efina.app.domain.model.Achievement
import com.efina.app.domain.model.HeatmapDay
import com.efina.app.domain.model.LeaderboardEntry
import com.efina.app.domain.model.User
import com.efina.app.domain.model.UserStats
import com.efina.app.domain.model.XpHistoryEntry
import com.efina.app.domain.repository.AuthRepository
import com.efina.app.domain.repository.InsightsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val loading: Boolean = true,
    val user: User? = null,
    val stats: UserStats? = null,
    val heatmap: List<HeatmapDay> = emptyList(),
    val xpHistory: List<XpHistoryEntry> = emptyList(),
    val achievements: List<Achievement> = emptyList(),
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val insights: InsightsRepository,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            val me = auth.refreshCurrentUser().getOrNull() ?: _state.value.user
            val heat = async { insights.getHeatmap() }
            val xp = async { insights.getXpHistory(limit = 50) }
            val ach = async { insights.getAchievements() }
            val board = async { insights.getLeaderboard(limit = 20) }
            val stats = async { insights.getUserStats() }
            _state.value = ProfileUiState(
                loading = false,
                user = me,
                stats = stats.await().getOrNull(),
                heatmap = heat.await().getOrDefault(emptyList()),
                xpHistory = xp.await().getOrNull()?.entries ?: emptyList(),
                achievements = ach.await().getOrDefault(emptyList()),
                leaderboard = board.await().getOrDefault(emptyList()),
                error = null,
            )
        }
    }

    fun markSeen(id: String) {
        viewModelScope.launch { insights.markAchievementSeen(id) }
    }

    fun clearError() { _state.value = _state.value.copy(error = null) }
}
