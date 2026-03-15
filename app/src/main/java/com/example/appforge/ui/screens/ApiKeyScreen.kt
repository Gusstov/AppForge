package com.example.appforge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.appforge.data.ApiKeyRepository
import com.example.appforge.data.models.AnthropicMessage
import com.example.appforge.data.models.AnthropicRequest
import com.example.appforge.network.NetworkModule
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(
    apiKeyRepository: ApiKeyRepository,
    onSetupComplete: () -> Unit
) {
    var apiKey by remember { mutableStateOf(apiKeyRepository.getApiKey() ?: "") }
    var serverUrl by remember { mutableStateOf(apiKeyRepository.getServerUrl() ?: "") }
    var showKey by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "AppForge",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Generate & install Android apps with AI",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(40.dp))

        // ── Anthropic API Key ──────────────────────────────────────────────
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it; errorMessage = null },
            label = { Text("Anthropic API Key") },
            placeholder = { Text("sk-ant-api03-…") },
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                    Icon(
                        imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = null
                    )
                }
            },
            isError = errorMessage != null,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Get your key at console.anthropic.com",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(24.dp))

        // ── Build Server URL ───────────────────────────────────────────────
        OutlinedTextField(
            value = serverUrl,
            onValueChange = { serverUrl = it; errorMessage = null },
            label = { Text("Build Server URL") },
            placeholder = { Text("https://your-app.up.railway.app") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            isError = errorMessage != null,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Deploy the backend folder to Railway, Render, or Fly.io to get this URL — see README.md",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                scope.launch {
                    isSaving = true
                    errorMessage = null

                    if (apiKey.isBlank()) {
                        errorMessage = "Please enter your Anthropic API key"
                        isSaving = false
                        return@launch
                    }
                    if (serverUrl.isBlank()) {
                        errorMessage = "Please enter your build server URL"
                        isSaving = false
                        return@launch
                    }

                    // Validate API key against Anthropic
                    try {
                        val response = NetworkModule.anthropicService.sendMessage(
                            apiKey = apiKey.trim(),
                            request = AnthropicRequest(
                                maxTokens = 10,
                                system = "You are helpful.",
                                messages = listOf(AnthropicMessage("user", "Hi"))
                            )
                        )
                        if (!response.isSuccessful) {
                            errorMessage = when (response.code()) {
                                401 -> "Invalid API key — check it and try again"
                                403 -> "API key doesn't have Messages API access"
                                else -> "API key validation failed (${response.code()})"
                            }
                            isSaving = false
                            return@launch
                        }
                    } catch (e: Exception) {
                        errorMessage = "Network error validating API key: ${e.message}"
                        isSaving = false
                        return@launch
                    }

                    apiKeyRepository.saveApiKey(apiKey.trim())
                    apiKeyRepository.saveServerUrl(serverUrl.trim().trimEnd('/'))
                    onSetupComplete()
                }
            },
            enabled = !isSaving && apiKey.isNotBlank() && serverUrl.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Validating…")
            } else {
                Text("Save & Continue")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Your API key is stored encrypted on-device using Android Keystore.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
