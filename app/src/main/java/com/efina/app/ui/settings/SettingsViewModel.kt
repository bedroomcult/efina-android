package com.efina.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.efina.app.domain.model.UpdateSettingsRequest
import com.efina.app.ui.theme.ThemePreference
import com.efina.app.ui.theme.EfinaMotion
import com.efina.app.domain.model.User
import com.efina.app.domain.model.UserSettings
import com.efina.app.domain.repository.AuthRepository
import com.efina.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val settings: UserSettings? = null,
    val user: User? = null,
    val error: String? = null,
    val savedMessage: String? = null,
    val updateNotifications: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val preferences: com.efina.app.util.PreferencesManager
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        // Write-through so a theme change survives process death; before this,
        // ThemePreference was memory-only and reset on every cold start.
        ThemePreference.persist = { value ->
            viewModelScope.launch { preferences.setTheme(value) }
        }
        load()
    }

    fun load() {
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            val userResult = authRepository.refreshCurrentUser().getOrNull()
            val notifications = preferences.updateNotifications.first()
            settingsRepository.getSettings()
                .onSuccess {
                    // Push the saved preference into the theme so a restart shows
                    // the user's choice rather than the default.
                    ThemePreference.apply(it.theme)
                    val motionOn = it.animationLevel != "disabled"
                    EfinaMotion.enabled = motionOn
                    preferences.setAnimationsEnabled(motionOn)
                    _state.value = _state.value.copy(
                        loading = false,
                        settings = it,
                        user = userResult,
                        updateNotifications = notifications
                    )
                }
                .onFailure {
                    _state.value = _state.value.copy(loading = false, user = userResult, error = it.message)
                }
        }
    }

    fun update(request: UpdateSettingsRequest) {
        _state.value = _state.value.copy(saving = true, error = null, savedMessage = null)
        viewModelScope.launch {
            settingsRepository.updateSettings(request)
                .onSuccess {
                    ThemePreference.apply(it.theme)
                    val motionOn = it.animationLevel != "disabled"
                    EfinaMotion.enabled = motionOn
                    preferences.setAnimationsEnabled(motionOn)
                    _state.value = _state.value.copy(
                        saving = false,
                        settings = it,
                        savedMessage = "Saved"
                    )
                }
                .onFailure {
                    _state.value = _state.value.copy(saving = false, error = it.message)
                }
        }
    }

    fun updateProfile(name: String, onDone: () -> Unit) {
        _state.value = _state.value.copy(saving = true, error = null, savedMessage = null)
        viewModelScope.launch {
            authRepository.updateProfile(name)
                .onSuccess {
                    _state.value = _state.value.copy(saving = false, user = it, savedMessage = "Profile updated")
                    onDone()
                }
                .onFailure { _state.value = _state.value.copy(saving = false, error = it.message) }
        }
    }

    fun exportData(onResult: (Result<String>) -> Unit) {
        viewModelScope.launch { onResult(authRepository.getUserExport()) }
    }

    fun changePassword(current: String, next: String, onDone: () -> Unit) {
        _state.value = _state.value.copy(saving = true, error = null)
        viewModelScope.launch {
            settingsRepository.changePassword(current, next)
                .onSuccess {
                    _state.value = _state.value.copy(saving = false, savedMessage = "Password updated")
                    onDone()
                }
                .onFailure { _state.value = _state.value.copy(saving = false, error = it.message) }
        }
    }

    fun clearMessages() {
        _state.value = _state.value.copy(error = null, savedMessage = null)
    }

    fun setUpdateNotifications(enabled: Boolean) {
        _state.value = _state.value.copy(updateNotifications = enabled)
        viewModelScope.launch {
            preferences.setUpdateNotifications(enabled)
        }
    }
}
