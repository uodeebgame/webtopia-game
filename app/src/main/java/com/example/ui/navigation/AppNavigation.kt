package com.example.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.TempleType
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
import com.example.ui.util.SoundManager
import com.example.viewmodel.ChallengeViewModel
import com.example.viewmodel.GameViewModel

private fun NavHostController.safePopBackStack() {
    if (previousBackStackEntry != null) {
        popBackStack()
    }
}

private fun NavHostController.safeNavigateSingleTop(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) {
        launchSingleTop = true
    }
}

@Composable
fun AppNavigation(
    gameViewModel: GameViewModel = viewModel(),
    challengeViewModel: ChallengeViewModel = viewModel()
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val settings by gameViewModel.gameSettings.collectAsState()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()

    val activeTemple: TempleType? = when (currentBackStackEntry?.destination?.route) {
        Screen.TempleLevelSelect.route -> {
            val rawTempleId = currentBackStackEntry?.arguments?.getString("templeId")
            val templeId = rawTempleId?.let { runCatching { Uri.decode(it) }.getOrDefault(it) }
            templeId?.let { TempleType.fromId(it) }
        }
        Screen.Challenge.route -> {
            val rawChallengeId = currentBackStackEntry?.arguments?.getString("challengeId")
            val challengeId = rawChallengeId?.let { runCatching { Uri.decode(it) }.getOrDefault(it) }
            challengeId?.let { id ->
                gameViewModel.challengeRepo.getChallengeById(id)?.temple?.let { TempleType.fromId(it) }
            }
        }
        else -> null
    }

    LaunchedEffect(activeTemple, settings.musicEnabled) {
        if (activeTemple != null) {
            SoundManager.enterTemple(context, activeTemple, settings.musicEnabled)
        } else {
            SoundManager.leaveTemple()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            SoundManager.leaveTemple()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Screen.EgyptPhsSplash.route
    ) {
        composable(Screen.EgyptPhsSplash.route) {
            EgyptPhsSplashScreen(
                onNavigateToWebtopiaSplash = {
                    if (navController.currentDestination?.route == Screen.EgyptPhsSplash.route) {
                        navController.navigate(Screen.Splash.route) {
                            popUpTo(Screen.EgyptPhsSplash.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        composable(Screen.Splash.route) {
            SplashScreen(
                onNavigateToMenu = {
                    if (navController.currentDestination?.route == Screen.Splash.route) {
                        navController.navigate(Screen.MainMenu.route) {
                            popUpTo(Screen.Splash.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        composable(Screen.MainMenu.route) {
            MainMenuScreen(
                gameViewModel = gameViewModel,
                onNavigateToWorldMap = {
                    navController.safeNavigateSingleTop(Screen.WorldMap.route)
                },
                onNavigateToProfile = {
                    navController.safeNavigateSingleTop(Screen.Profile.route)
                },
                onNavigateToSettings = {
                    navController.safeNavigateSingleTop(Screen.Settings.route)
                },
                onNavigateToHelp = {
                    navController.safeNavigateSingleTop(Screen.Help.route)
                },
                onNavigateToShop = {
                    navController.safeNavigateSingleTop(Screen.DojoShop.route)
                }
            )
        }

        composable(Screen.DojoShop.route) {
            DojoShopScreen(
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.safePopBackStack()
                }
            )
        }

        composable(Screen.WorldMap.route) {
            WorldMapScreen(
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.safePopBackStack()
                },
                onSelectTemple = { templeId ->
                    navController.navigate(Screen.TempleLevelSelect.createRoute(templeId)) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = Screen.TempleLevelSelect.route,
            arguments = listOf(navArgument("templeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val rawTempleId = backStackEntry.arguments?.getString("templeId") ?: "html"
            val templeId = runCatching { Uri.decode(rawTempleId) }.getOrDefault(rawTempleId)
            TempleLevelSelectScreen(
                templeId = templeId,
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.safePopBackStack()
                },
                onSelectChallenge = { challengeId ->
                    navController.navigate(Screen.Challenge.createRoute(challengeId)) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = Screen.Challenge.route,
            arguments = listOf(navArgument("challengeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val rawChallengeId = backStackEntry.arguments?.getString("challengeId") ?: "html_1"
            val challengeId = runCatching { Uri.decode(rawChallengeId) }.getOrDefault(rawChallengeId)
            ChallengeScreen(
                challengeId = challengeId,
                challengeViewModel = challengeViewModel,
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.safePopBackStack()
                },
                onNavigateToFeedback = { id, earnedXp, isCapstone ->
                    if (navController.currentDestination?.route == Screen.Challenge.route) {
                        navController.navigate(Screen.Feedback.createRoute(id, earnedXp, isCapstone)) {
                            popUpTo(Screen.Challenge.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                onNavigateToShop = {
                    navController.safeNavigateSingleTop(Screen.DojoShop.route)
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
            val rawChallengeId = backStackEntry.arguments?.getString("challengeId") ?: "html_1"
            val challengeId = runCatching { Uri.decode(rawChallengeId) }.getOrDefault(rawChallengeId)
            val earnedXp = backStackEntry.arguments?.getInt("earnedXp") ?: 100
            val isCapstone = backStackEntry.arguments?.getBoolean("isCapstone") ?: false

            FeedbackScreen(
                challengeId = challengeId,
                earnedXp = earnedXp,
                isCapstone = isCapstone,
                gameViewModel = gameViewModel,
                onContinue = {
                    val challenge = gameViewModel.challengeRepo.getChallengeById(challengeId)
                    val poppedToTemple = if (challenge != null) {
                        navController.popBackStack(
                            Screen.TempleLevelSelect.createRoute(challenge.temple),
                            inclusive = false
                        )
                    } else {
                        false
                    }
                    if (!poppedToTemple) {
                        val poppedToWorldMap = navController.popBackStack(
                            Screen.WorldMap.route,
                            inclusive = false
                        )
                        if (!poppedToWorldMap) {
                            navController.navigate(Screen.WorldMap.route) {
                                popUpTo(Screen.MainMenu.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    }
                }
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.safePopBackStack()
                },
                onNavigateToShop = {
                    navController.safeNavigateSingleTop(Screen.DojoShop.route)
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.safePopBackStack()
                }
            )
        }

        composable(Screen.Help.route) {
            HelpScreen(
                gameViewModel = gameViewModel,
                onNavigateBack = {
                    navController.safePopBackStack()
                }
            )
        }
    }
}
