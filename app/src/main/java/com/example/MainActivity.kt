package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.SecretClockViewModel
import com.example.ui.screens.ClockScreen
import com.example.ui.screens.PatternLockScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.SecretClockTheme

object AppRoutes {
    const val ROUTE_SETUP = "setup"
    const val ROUTE_CLOCK = "clock"
    const val ROUTE_PATTERN = "pattern"
    const val ROUTE_VAULT = "vault"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SecretClockTheme {
                val viewModel: SecretClockViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val navController = rememberNavController()

                val startDestination = if (uiState.isSetupComplete) {
                    AppRoutes.ROUTE_CLOCK
                } else {
                    AppRoutes.ROUTE_SETUP
                }

                NavHost(
                    navController = navController,
                    startDestination = startDestination
                ) {
                    composable(AppRoutes.ROUTE_SETUP) {
                        SetupScreen(
                            onSetupComplete = { patternDigits, rawGesture ->
                                viewModel.completeInitialSetup(patternDigits, rawGesture)
                                navController.navigate(AppRoutes.ROUTE_CLOCK) {
                                    popUpTo(AppRoutes.ROUTE_SETUP) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(AppRoutes.ROUTE_CLOCK) {
                        ClockScreen(
                            use24Hour = uiState.use24HourClock,
                            onToggleFormat = { viewModel.toggleClockFormat() },
                            onCheckGesture = { stroke -> viewModel.matchesSecretGesture(stroke) },
                            onSecretGestureMatched = {
                                navController.navigate(AppRoutes.ROUTE_PATTERN) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(AppRoutes.ROUTE_PATTERN) {
                        PatternLockScreen(
                            onVerifyPattern = { digits -> viewModel.verifyPattern(digits) },
                            onUnlocked = {
                                navController.navigate(AppRoutes.ROUTE_VAULT) {
                                    popUpTo(AppRoutes.ROUTE_PATTERN) { inclusive = true }
                                }
                            },
                            onCancelToClock = {
                                navController.popBackStack(AppRoutes.ROUTE_CLOCK, inclusive = false)
                            }
                        )
                    }

                    composable(AppRoutes.ROUTE_VAULT) {
                        VaultScreen(
                            uiState = uiState,
                            viewModel = viewModel,
                            onLockToClock = {
                                navController.popBackStack(AppRoutes.ROUTE_CLOCK, inclusive = false)
                            }
                        )
                    }
                }
            }
        }
    }
}
