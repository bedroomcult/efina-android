package com.efina.app.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.efina.app.ui.components.BadgeTone
import com.efina.app.ui.components.BadgeToastHost
import com.efina.app.ui.theme.EfinaCorners
import com.efina.app.ui.theme.EfinaType

/**
 * Password reset, two steps: request by email, then confirm with the token
 * from the emailed link (web `/reset-password?token=`, delivered here as an
 * app link). The request endpoint always answers success, so the client
 * says "if an account exists" too — never reveal whether the email exists.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordResetScreen(
    token: String?,
    onNavigateBack: () -> Unit,
    onDone: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    var badge by remember { mutableStateOf<String?>(null) }
    Scaffold(
        snackbarHost = { BadgeToastHost(badge, BadgeTone.Error) { badge = null } },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Reset password", style = EfinaType.titleLargeEmphasized) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "efina",
                style = EfinaType.displaySmallEmphasized,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (token.isNullOrBlank()) "Enter your email and we'll send a reset link"
                else "Choose a new password",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(40.dp))

            if (token.isNullOrBlank()) {
                RequestResetForm(onError = { badge = it }) { message -> badge = message }
            } else {
                ConfirmResetForm(
                    token = token,
                    viewModel = viewModel,
                    onError = { badge = it },
                    onDone = onDone
                )
            }
        }
    }
}

@Composable
private fun RequestResetForm(onError: (String) -> Unit, onSent: (String) -> Unit) {
    val viewModel: AuthViewModel = hiltViewModel()
    var email by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }

    if (sent) {
        Text(
            text = "If an account exists for $email, a reset link is on its way. " +
                "It expires in 1 hour — open it on this device to set a new password.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        return
    }

    OutlinedTextField(
        value = email, onValueChange = { email = it },
        label = { Text("Email") }, singleLine = true,
        shape = EfinaCorners.menu,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(24.dp))
    Button(
        onClick = {
            if (email.isBlank() || !email.contains('@')) {
                onError("Enter a valid email address")
                return@Button
            }
            sending = true
            viewModel.requestPasswordReset(email) { result ->
                sending = false
                result.onSuccess { sent = true; onSent("Reset link sent") }
                    .onFailure { onError(it.message ?: "Could not send reset link") }
            }
        },
        enabled = !sending,
        shape = EfinaCorners.menu,
        modifier = Modifier.fillMaxWidth().height(52.dp)
    ) {
        if (sending) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp), strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text("Send reset link", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ConfirmResetForm(
    token: String,
    viewModel: AuthViewModel,
    onError: (String) -> Unit,
    onDone: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val context = LocalContext.current

    @Composable
    fun passwordField(
        value: String, onChange: (String) -> Unit, label: String, ime: ImeAction
    ) {
        OutlinedTextField(
            value = value, onValueChange = onChange,
            label = { Text(label) }, singleLine = true,
            shape = EfinaCorners.menu,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ime),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (visible) "Hide password" else "Show password"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }

    passwordField(password, { password = it }, "New password", ImeAction.Next)
    Spacer(Modifier.height(12.dp))
    passwordField(confirm, { confirm = it }, "Confirm new password", ImeAction.Done)
    Spacer(Modifier.height(24.dp))
    Button(
        onClick = {
            when {
                password.length < 6 -> onError("Password must be at least 6 characters")
                password != confirm -> onError("Passwords do not match")
                else -> {
                    saving = true
                    viewModel.confirmPasswordReset(token, password) { result ->
                        saving = false
                        result.onSuccess {
                            android.widget.Toast.makeText(
                                context,
                                "Password reset. Sign in with your new password.",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                            onDone()
                        }.onFailure { onError(it.message ?: "Could not reset password") }
                    }
                }
            }
        },
        enabled = !saving,
        shape = EfinaCorners.menu,
        modifier = Modifier.fillMaxWidth().height(52.dp)
    ) {
        if (saving) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp), strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text("Reset password", fontWeight = FontWeight.Bold)
        }
    }
    Spacer(Modifier.height(16.dp))
    Text(
        text = "Resetting signs out every device, including web.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}
