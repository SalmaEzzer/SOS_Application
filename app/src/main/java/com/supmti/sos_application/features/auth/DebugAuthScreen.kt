package com.supmti.sos_application.features.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.network.SessionState
import com.supmti.sos_application.core.network.UiState

/** Diagnostic-only API screen; the production app's login and registration flows remain out of scope. */
@Composable
fun DebugAuthScreen(onBack: () -> Unit) {
    val application = LocalContext.current.applicationContext as SOSApplication
    val client = remember(application) { application.apiClient }
    val factory = remember(client) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AuthViewModel(client.authRepository, client.sessionManager) as T
        }
    }
    val viewModel: AuthViewModel = viewModel(factory = factory)
    val session by viewModel.sessionState.collectAsState()
    val result by viewModel.result.collectAsState()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Diagnostic réseau (debug)", style = MaterialTheme.typography.titleLarge)
            OutlinedButton(onClick = onBack) { Text("Retour") }
        }
        Text("URL : ${com.supmti.sos_application.BuildConfig.API_BASE_URL}")
        Text("Session : ${sessionLabel(session)}")
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Adresse e-mail de test") },
            singleLine = true,
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Mot de passe de test (12 caractères minimum)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
        )
        Button(onClick = viewModel::checkHealth, modifier = Modifier.fillMaxWidth()) {
            Text("Vérifier GET /health")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.register(email.trim(), password) }, modifier = Modifier.weight(1f)) {
                Text("Inscription")
            }
            OutlinedButton(onClick = { viewModel.login(email.trim(), password) }, modifier = Modifier.weight(1f)) {
                Text("Connexion")
            }
        }
        OutlinedButton(onClick = viewModel::loadProfile, modifier = Modifier.fillMaxWidth()) {
            Text("Charger GET /users/me")
        }
        OutlinedButton(onClick = viewModel::refresh, modifier = Modifier.fillMaxWidth()) {
            Text("Renouveler la session")
        }
        OutlinedButton(onClick = viewModel::logout, modifier = Modifier.fillMaxWidth()) {
            Text("Déconnexion")
        }
        when (val current = result) {
            UiState.Loading -> CircularProgressIndicator()
            is UiState.Success -> Text(current.value)
            is UiState.Error -> Text(
                AuthViewModel.messageFor(current.error),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

private fun sessionLabel(session: SessionState): String = when (session) {
    SessionState.Guest -> "Invité"
    SessionState.Authenticated -> "Authentifié"
    SessionState.SessionExpired -> "Session expirée"
}
