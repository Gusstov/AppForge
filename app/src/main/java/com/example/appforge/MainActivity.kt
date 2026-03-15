package com.example.appforge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.appforge.data.ApiKeyRepository
import com.example.appforge.ui.screens.MainScreen
import com.example.appforge.ui.screens.SetupScreen
import com.example.appforge.ui.theme.AppForgeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repo = ApiKeyRepository(this)

        setContent {
            AppForgeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    val start = if (repo.isConfigured()) "main" else "setup"

                    NavHost(navController = navController, startDestination = start) {
                        composable("setup") {
                            SetupScreen(
                                apiKeyRepository = repo,
                                onSetupComplete = {
                                    navController.navigate("main") {
                                        popUpTo("setup") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("main") {
                            MainScreen(
                                apiKeyRepository = repo,
                                onOpenSettings = {
                                    repo.clearAll()
                                    navController.navigate("setup") {
                                        popUpTo("main") { inclusive = true }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
