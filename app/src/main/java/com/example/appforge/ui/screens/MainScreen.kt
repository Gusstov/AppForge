package com.example.appforge.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appforge.data.ApiKeyRepository
import com.example.appforge.viewmodel.GenerationState
import com.example.appforge.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    apiKeyRepository: ApiKeyRepository,
    onOpenSettings: () -> Unit,
    viewModel: MainViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    var appName by rememberSaveable { mutableStateOf("") }
    var appDescription by rememberSaveable { mutableStateOf("") }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        val s = state
        if (s is GenerationState.Success && context.packageManager.canRequestPackageInstalls()) {
            viewModel.installApk(context, s.apkFile)
        }
    }

    fun requestInstall() {
        val s = state as? GenerationState.Success ?: return
        if (context.packageManager.canRequestPackageInstalls()) {
            viewModel.installApk(context, s.apkFile)
        } else {
            installPermissionLauncher.launch(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AppForge") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = appName,
                onValueChange = { appName = it },
                label = { Text("App name") },
                placeholder = { Text("e.g. Unit Converter") },
                singleLine = true,
                enabled = state is GenerationState.Idle || state is GenerationState.Error,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = appDescription,
                onValueChange = { appDescription = it },
                label = { Text("Describe your app") },
                placeholder = { Text("e.g. A tip calculator where the user enters a bill amount and tip percentage, and sees the tip and total.") },
                minLines = 4,
                maxLines = 8,
                enabled = state is GenerationState.Idle || state is GenerationState.Error,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val apiKey = apiKeyRepository.getApiKey() ?: return@Button
                    val serverUrl = apiKeyRepository.getServerUrl() ?: return@Button
                    viewModel.generateAndInstall(
                        description = appDescription,
                        apiKey = apiKey,
                        appName = appName.ifBlank { "My App" },
                        serverUrl = serverUrl
                    )
                },
                enabled = appDescription.isNotBlank() &&
                        (state is GenerationState.Idle || state is GenerationState.Error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Generate & Install")
            }

            when (val s = state) {
                is GenerationState.Loading -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(s.message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                is GenerationState.Success -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "APK built successfully!",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                s.apkFile.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { requestInstall() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Install App")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.resetState() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("New App")
                                }
                            }
                            if (!context.packageManager.canRequestPackageInstalls()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "\"Install App\" will open Settings to allow installs from AppForge.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                is GenerationState.Error -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Something went wrong",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                s.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(onClick = { viewModel.resetState() }) {
                                Text("Try Again")
                            }
                        }
                    }
                }

                is GenerationState.Idle -> { /* nothing */ }
            }
        }
    }
}
