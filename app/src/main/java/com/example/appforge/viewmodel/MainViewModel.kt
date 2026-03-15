package com.example.appforge.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.appforge.data.models.AnthropicMessage
import com.example.appforge.data.models.AnthropicRequest
import com.example.appforge.data.models.BuildRequest
import com.example.appforge.network.NetworkModule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed class GenerationState {
    object Idle : GenerationState()
    data class Loading(val message: String) : GenerationState()
    data class Success(val apkFile: File) : GenerationState()
    data class Error(val message: String) : GenerationState()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val state: StateFlow<GenerationState> = _state.asStateFlow()

    companion object {
        private const val TAG = "MainViewModel"

        private val SYSTEM_PROMPT = """
You are an expert Android developer. Generate a complete, compilable MainActivity.kt file for an Android app using Kotlin and Jetpack Compose.

REQUIREMENTS:
1. The first line must be: package com.generated.app
2. Single self-contained file — no other source files will exist
3. Use Jetpack Compose with Material3
4. Wrap all UI content with MaterialTheme { YourScreen() }
5. Implement exactly what the user describes — keep it focused and simple
6. Include ALL necessary imports
7. MainActivity must extend ComponentActivity with setContent { }
8. Use remember / mutableStateOf for any local state
9. No external network calls unless explicitly requested

AVAILABLE DEPENDENCIES in build.gradle — do NOT add others:
- androidx.compose:compose-bom:2024.02.00 (Material3, UI, Foundation, Runtime, etc.)
- androidx.activity:activity-compose:1.8.2
- androidx.core:core-ktx:1.12.0
- androidx.lifecycle:lifecycle-runtime-ktx:2.7.0
- androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0

OUTPUT: Return ONLY the raw Kotlin source code. Start directly with "package com.generated.app". No explanations, no markdown fences.
        """.trimIndent()
    }

    fun generateAndInstall(
        description: String,
        apiKey: String,
        appName: String,
        serverUrl: String
    ) {
        viewModelScope.launch {
            try {
                _state.value = GenerationState.Loading("Asking Claude to write your app…")
                val code = generateCode(description, apiKey, appName)

                _state.value = GenerationState.Loading("Building APK — this takes 1–3 minutes…")
                val apkBytes = buildApk(code, appName, serverUrl)

                val apkFile = saveApk(apkBytes, appName)
                _state.value = GenerationState.Success(apkFile)

            } catch (e: Exception) {
                Log.e(TAG, "Generation failed", e)
                _state.value = GenerationState.Error(e.message ?: "An unexpected error occurred")
            }
        }
    }

    private suspend fun generateCode(description: String, apiKey: String, appName: String): String {
        val response = NetworkModule.anthropicService.sendMessage(
            apiKey = apiKey,
            request = AnthropicRequest(
                system = SYSTEM_PROMPT,
                messages = listOf(
                    AnthropicMessage(
                        role = "user",
                        content = "Create an Android app named \"$appName\" that: $description"
                    )
                )
            )
        )

        if (!response.isSuccessful) {
            throw Exception("Claude API error (${response.code()}): ${response.errorBody()?.string()}")
        }

        val text = response.body()?.content?.firstOrNull()?.text
            ?: throw Exception("Claude returned no code. Try rephrasing your description.")

        return text.trim()
            .removePrefix("```kotlin")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    private suspend fun buildApk(sourceCode: String, appName: String, serverUrl: String): ByteArray {
        val response = NetworkModule.buildServerService(serverUrl).buildApk(
            BuildRequest(sourceCode = sourceCode, appName = appName)
        )

        if (!response.isSuccessful) {
            val error = response.errorBody()?.string() ?: "Build server error (${response.code()})"
            throw Exception("Build failed: $error")
        }

        return response.body()?.bytes()
            ?: throw Exception("Build server returned an empty APK")
    }

    private fun saveApk(bytes: ByteArray, appName: String): File {
        val context = getApplication<Application>()
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val safeName = appName.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "${safeName}_generated.apk")
        file.writeBytes(bytes)
        return file
    }

    fun installApk(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun resetState() {
        _state.value = GenerationState.Idle
    }
}
