package com.efina.app.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.efina.app.domain.model.DeviceSession
import com.efina.app.domain.repository.AuthRepository
import com.efina.app.ui.components.ErrorState
import com.efina.app.ui.components.LoadingList
import com.efina.app.ui.components.PillTag
import com.efina.app.ui.components.SectionHeader
import com.efina.app.ui.components.SegmentedColumn
import com.efina.app.ui.components.WidthCapped
import com.efina.app.ui.components.ContentWidth
import com.efina.app.ui.theme.EfinaType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DevicesUiState(
    val loading: Boolean = true,
    val sessions: List<DeviceSession> = emptyList(),
    val error: String? = null,
    val message: String? = null,
    val busyId: String? = null,
    val revokingOthers: Boolean = false
)

@HiltViewModel
class DevicesViewModel @Inject constructor(
    private val repository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DevicesUiState())
    val state: StateFlow<DevicesUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            repository.getSessions()
                .onSuccess { rows -> _state.value = DevicesUiState(loading = false, sessions = rows) }
                .onFailure { _state.update { s -> s.copy(loading = false, error = it.message) } }
        }
    }

    fun revoke(session: DeviceSession) {
        _state.update { it.copy(busyId = session.id) }
        viewModelScope.launch {
            repository.revokeSession(session.id)
                .onSuccess {
                    _state.update { s ->
                        s.copy(
                            busyId = null,
                            sessions = s.sessions.filterNot { it.id == session.id },
                            message = "Device signed out"
                        )
                    }
                }
                .onFailure {
                    _state.update { s -> s.copy(busyId = null, error = it.message) }
                }
        }
    }

    fun revokeOthers() {
        _state.update { it.copy(revokingOthers = true) }
        viewModelScope.launch {
            repository.revokeOtherSessions()
                .onSuccess {
                    _state.update { s ->
                        s.copy(
                            revokingOthers = false,
                            sessions = s.sessions.filter { it.isCurrent },
                            message = "Other devices signed out"
                        )
                    }
                }
                .onFailure {
                    _state.update { s -> s.copy(revokingOthers = false, error = it.message) }
                }
        }
    }

    fun clearMessages() { _state.update { it.copy(error = null, message = null) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    onNavigateBack: () -> Unit,
    viewModel: DevicesViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    var confirmRevokeOthers by remember { mutableStateOf(false) }
    var pendingRevoke by remember { mutableStateOf<DeviceSession?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Devices", style = EfinaType.titleLargeEmphasized) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        WidthCapped(ContentWidth.List) {
            when {
                state.loading -> LoadingList(rows = 4, modifier = Modifier.padding(padding).padding(16.dp))
                state.error != null && state.sessions.isEmpty() -> ErrorState(
                    message = state.error ?: "Could not load devices.",
                    onRetry = { viewModel.load() },
                    modifier = Modifier.padding(padding).padding(16.dp)
                )
                else -> LazyColumn(
                    modifier = Modifier.padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            "Every browser and device signed in to your account. " +
                                "Revoking a device signs it out immediately.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.message?.let { message ->
                        item {
                            Text(
                                message, style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    state.error?.let { error ->
                        item {
                            Text(
                                error, style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (state.sessions.isEmpty()) {
                        item { SectionHeader("No devices found") }
                    } else {
                        item {
                            SegmentedColumn {
                                state.sessions.forEachIndexed { index, session ->
                                    DeviceRow(
                                        session = session,
                                        first = index == 0,
                                        last = index == state.sessions.lastIndex,
                                        busy = state.busyId == session.id,
                                        onRevoke = { pendingRevoke = session }
                                    )
                                }
                            }
                        }
                        if (state.sessions.any { !it.isCurrent }) {
                            item {
                                Button(
                                    onClick = { confirmRevokeOthers = true },
                                    enabled = !state.revokingOthers,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (state.revokingOthers) "Signing out…" else "Sign out all other devices")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRevoke?.let { session ->
        AlertDialog(
            onDismissRequest = { pendingRevoke = null },
            title = { Text("Sign out this device?") },
            text = {
                Text(
                    "${session.deviceInfo ?: "Unknown device"}" +
                        (session.ipAddress?.let { " ($it)" } ?: "") +
                        " will need to sign in again."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRevoke = null
                    viewModel.revoke(session)
                }) { Text("Sign out", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRevoke = null }) { Text("Cancel") }
            }
        )
    }

    if (confirmRevokeOthers) {
        AlertDialog(
            onDismissRequest = { confirmRevokeOthers = false },
            title = { Text("Sign out all other devices?") },
            text = { Text("This device stays signed in. Every other browser and device will need to sign in again.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRevokeOthers = false
                    viewModel.revokeOthers()
                }) { Text("Sign out others", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRevokeOthers = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DeviceRow(
    session: DeviceSession,
    first: Boolean,
    last: Boolean,
    busy: Boolean,
    onRevoke: () -> Unit
) {
    com.efina.app.ui.components.SegmentedRow(first = first, last = last) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    session.deviceInfo?.takeIf { it.isNotBlank() } ?: "Unknown device",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1
                )
                if (session.isCurrent) PillTag("This device")
            }
            val meta = listOfNotNull(
                session.ipAddress?.takeIf { it.isNotBlank() },
                session.lastActive?.let { "Active $it" }
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    meta, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                )
            }
        }
        if (!session.isCurrent) {
            TextButton(onClick = onRevoke, enabled = !busy) {
                Text(
                    if (busy) "…" else "Revoke",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
