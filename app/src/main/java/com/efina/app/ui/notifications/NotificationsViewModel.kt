package com.efina.app.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.efina.app.domain.model.AppNotification
import com.efina.app.domain.repository.InsightsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationsUiState(
    val loading: Boolean = true,
    val items: List<AppNotification> = emptyList(),
    val message: String? = null,
) {
    val unreadCount: Int get() = items.count { !it.isRead }
    val isEmpty: Boolean get() = !loading && items.isEmpty()
}

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: InsightsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(NotificationsUiState())
    val state: StateFlow<NotificationsUiState> = _state.asStateFlow()

    init { load(markRead = true) }

    fun load(markRead: Boolean = false) {
        viewModelScope.launch {
            repository.getNotifications()
                .onSuccess { rows ->
                    _state.value = NotificationsUiState(loading = false, items = rows)
                    if (markRead && rows.any { !it.isRead }) {
                        // Web bell marks read on open; mirror that, then reflect locally.
                        repository.markAllNotificationsRead()
                        _state.update { s ->
                            s.copy(items = s.items.map { it.copy(isRead = true) })
                        }
                    }
                }
                .onFailure {
                    _state.update { s -> s.copy(loading = false, message = it.message) }
                }
        }
    }

    fun refresh() = load()

    fun dismiss(id: Long) {
        _state.update { s -> s.copy(items = s.items.filter { it.id != id }) }
        viewModelScope.launch {
            repository.deleteNotification(id).onFailure { e ->
                _state.update { s -> s.copy(message = e.message) }
                load()
            }
        }
    }

    fun clearAll() {
        val ids = _state.value.items.map { it.id }
        _state.update { it.copy(items = emptyList()) }
        viewModelScope.launch {
            ids.forEach { repository.deleteNotification(it) }
            load()
        }
    }

    fun clearMessage() { _state.update { it.copy(message = null) } }
}
