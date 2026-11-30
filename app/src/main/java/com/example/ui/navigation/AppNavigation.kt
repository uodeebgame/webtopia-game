package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.ChallengeScreen
import com.example.ui.screens.DojoShopScreen
import com.example.ui.screens.FeedbackScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.EgyptPhsSplashScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TempleLevelSelectScreen
import com.example.ui.screens.WorldMapScreen
import com.example.viewmodel.ChallengeViewModel
import com.example.viewmodel.GameViewModel

@Composable
fun AppNavigation(
    gameViewModel: GameViewModel = viewModel(),
    challengeViewModel: ChallengeViewModel = viewModel()
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.EgyptPhsSplash.route
    ) {
        composable(Screen.EgyptPhsSplash.route) {
            EgyptPhsSplashScreen(
                onNavigateToWebtopiaSplash = {
                    navController.navigate(Screen.Splash.route) {
                        popUpTo(Screen.EgyptPhsSplash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Splash.route) {
            SplashScreen(
                onNavigateToMenu = {
                    navController.navigate(Screen.MainMenu.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.MainMenu.route) {
            MainMenuScreen(
                gameViewModel = gameViewModel,
                onNavigateToWorldMap = {
                    navController.navigate(Screen.WorldMap.route)
                },
                onNavigateToProfile = {
                    navController.navigate(Screen.Profile.route)
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onNavigateToHelp = {
                    navController.navigate(Screen.Help.route)
                },
                onNavigateToShop = {
                    navController.navigate(Screen.DojoShop.route)
                }
            )
        }

        composable(Screen.DojoShop.route) {
            DojoShopScreen(
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.WorldMap.route) {
            WorldMapScreen(
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onSelectTemple = { templeId ->
                    navController.navigate(Screen.TempleLevelSelect.createRoute(templeId))
                }
            )
        }

        composable(
            route = Screen.TempleLevelSelect.route,
            arguments = listOf(navArgument("templeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val templeId = backStackEntry.arguments?.getString("templeId") ?: "html"
            TempleLevelSelectScreen(
                templeId = templeId,
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onSelectChallenge = { challengeId ->
                    navController.navigate(Screen.Challenge.createRoute(challengeId))
                }
            )
        }

        composable(
            route = Screen.Challenge.route,
            arguments = listOf(navArgument("challengeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val challengeId = backStackEntry.arguments?.getString("challengeId") ?: "html_1"
            ChallengeScreen(
                challengeId = challengeId,
                challengeViewModel = challengeViewModel,
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToFeedback = { id, earnedXp, isCapstone ->
                    navController.navigate(Screen.Feedback.createRoute(id, earnedXp, isCapstone)) {
                        popUpTo(Screen.Challenge.route) { inclusive = true }
                    }
                },
                onNavigateToShop = {
                    navController.navigate(Screen.DojoShop.route)
                }
            )
        }

        composable(
            route = Screen.Feedback.route,
            arguments = listOf(
                navArgument("challengeId") { type = NavType.StringType },
                navArgument("earnedXp") { type = NavType.IntType },
                navArgument("isCapstone") { type = NavType.BoolType }
            )
        ) { backStackEntry ->
            val challengeId = backStackEntry.arguments?.getString("challengeId") ?: "html_1"
            val earnedXp = backStackEntry.arguments?.getInt("earnedXp") ?: 100
            val isCapstone = backStackEntry.arguments?.getBoolean("isCapstone") ?: false

            FeedbackScreen(
                challengeId = challengeId,
                earnedXp = earnedXp,
                isCapstone = isCapstone,
                gameViewModel = gameViewModel,
                onContinue = {
                    val challenge = gameViewModel.challengeRepo.getChallengeById(challengeId)
                    if (challenge != null) {
                        navController.popBackStack(Screen.TempleLevelSelect.createRoute(challenge.temple), inclusive = false)
                    } else {
                        navController.navigate(Screen.WorldMap.route) {
                            popUpTo(Screen.WorldMap.route) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToShop = {
                    navController.navigate(Screen.DojoShop.route)
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Help.route) {
            HelpScreen(
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
