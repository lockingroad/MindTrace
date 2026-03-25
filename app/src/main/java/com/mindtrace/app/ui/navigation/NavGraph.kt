package com.mindtrace.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mindtrace.app.ui.home.HomeScreen
import com.mindtrace.app.ui.record.RecordDetailScreen
import com.mindtrace.app.ui.settings.AboutScreen
import com.mindtrace.app.ui.settings.SettingsScreen

/**
 * 导航路由定义
 */
object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val RECORD_DETAIL = "record_detail/{recordId}"
    
    fun recordDetail(id: Long) = "record_detail/$id"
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
                onNavigateToRecordDetail = { recordId ->
                    navController.navigate(Routes.recordDetail(recordId))
                },
                onRequestStartListening = onRequestStartListening,
                onToggleService = onToggleService
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToAbout = {
                    navController.navigate(Routes.ABOUT)
                },
                onToggleService = onToggleService
            )
        }
        composable(Routes.ABOUT) {
            AboutScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
        composable(
            route = Routes.RECORD_DETAIL,
            arguments = listOf(navArgument("recordId") { type = NavType.LongType })
        ) { backStackEntry ->
            val recordId = backStackEntry.arguments?.getLong("recordId") ?: 0L
            RecordDetailScreen(
                recordId = recordId,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
