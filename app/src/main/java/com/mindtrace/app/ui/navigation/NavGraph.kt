package com.mindtrace.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.mindtrace.app.ui.home.HomeScreen
import com.mindtrace.app.ui.settings.SettingsScreen

/**
 * 导航路由定义
 */
object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
}

/**
 * 导航图
 */
@Composable
fun NavGraph(
    navController: NavHostController,
    onToggleService: (Boolean) -> Unit,
    onRequestStartListening: () -> Unit
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onNavigateToSettings = {
                    navController.navigate(Routes.SETTINGS)
                },
                onRequestStartListening = onRequestStartListening
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onToggleService = onToggleService
            )
        }
    }
}
