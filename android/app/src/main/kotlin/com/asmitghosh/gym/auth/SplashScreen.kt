package com.asmitghosh.gym.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun SplashScreen(
    viewModel: BootstrapViewModel,
    onReady: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    LaunchedEffect(state) {
        if (state == BootstrapUiState.Ready) onReady()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Gym",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(24.dp))

        when (val currentState = state) {
            BootstrapUiState.Loading,
            BootstrapUiState.Ready,
            -> CircularProgressIndicator()

            BootstrapUiState.SignedOut -> {
                SignInForm(
                    email = email,
                    password = password,
                    errorMessage = null,
                    onEmailChange = { email = it },
                    onPasswordChange = { password = it },
                    onSubmit = { viewModel.signIn(email, password) },
                )
            }

            is BootstrapUiState.Error -> {
                SignInForm(
                    email = email,
                    password = password,
                    errorMessage = currentState.message,
                    onEmailChange = { email = it },
                    onPasswordChange = { password = it },
                    onSubmit = { viewModel.signIn(email, password) },
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = viewModel::retry) {
                    Text("Check saved session")
                }
            }
        }
    }
}

@Composable
private fun SignInForm(
    email: String,
    password: String,
    errorMessage: String?,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Text(
        text = "Sign in to sync your workouts, meals and Health Connect imports.",
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(20.dp))
    OutlinedTextField(
        value = email,
        onValueChange = onEmailChange,
        label = { Text("Email") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
    )
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
        value = password,
        onValueChange = onPasswordChange,
        label = { Text("Password") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
    errorMessage?.let {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = it,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.error,
        )
    }
    Spacer(modifier = Modifier.height(16.dp))
    Button(onClick = onSubmit) {
        Text("Sign in")
    }
}
