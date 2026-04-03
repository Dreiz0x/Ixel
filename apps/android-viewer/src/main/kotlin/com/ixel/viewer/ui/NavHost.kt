package com.ixel.viewer.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ixel.viewer.ui.screens.*

sealed class Screen(val route: String) {
    object Projects : Screen("projects")
    object Tree : Screen("projects/{projectId}/tree") {
        fun route(id: String) = "projects/$id/tree"
    }
    object Issues : Screen("projects/{projectId}/issues") {
        fun route(id: String) = "projects/$id/issues"
    }
    object Diff : Screen("projects/{projectId}/diff") {
        fun route(id: String) = "projects/$id/diff"
    }
    object Symbol : Screen("projects/{projectId}/symbol/{symbolId}") {
        fun route(projectId: String, symbolId: String) = "projects/$projectId/symbol/$symbolId"
    }
}

@Composable
fun IxelNavHost() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Screen.Projects.route) {

        composable(Screen.Projects.route) {
            ProjectsScreen(
                onProjectClick = { projectId ->
                    navController.navigate(Screen.Tree.route(projectId))
                }
            )
        }

        composable(
            route = Screen.Tree.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
        ) { backStack ->
            val projectId = backStack.arguments?.getString("projectId")!!
            TreeScreen(
                projectId = projectId,
                onSymbolClick = { symbolId ->
                    navController.navigate(Screen.Symbol.route(projectId, symbolId))
                },
                onIssuesClick = { navController.navigate(Screen.Issues.route(projectId)) },
                onDiffClick = { navController.navigate(Screen.Diff.route(projectId)) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.Issues.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
        ) { backStack ->
            val projectId = backStack.arguments?.getString("projectId")!!
            IssuesScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.Diff.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
        ) { backStack ->
            val projectId = backStack.arguments?.getString("projectId")!!
            DiffScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.Symbol.route,
            arguments = listOf(
                navArgument("projectId") { type = NavType.StringType },
                navArgument("symbolId") { type = NavType.StringType }
            )
        ) { backStack ->
            val projectId = backStack.arguments?.getString("projectId")!!
            val symbolId = backStack.arguments?.getString("symbolId")!!
            SymbolDetailScreen(
                projectId = projectId,
                symbolId = symbolId,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
