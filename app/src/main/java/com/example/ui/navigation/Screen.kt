package com.example.ui.navigation

import android.net.Uri

sealed class Screen(val route: String) {
    object EgyptPhsSplash : Screen("egyphs_splash")
    object Splash : Screen("splash")
    object MainMenu : Screen("main_menu")
    object WorldMap : Screen("world_map")
    object TempleLevelSelect : Screen("temple/{templeId}") {
        fun createRoute(templeId: String) = "temple/${Uri.encode(templeId)}"
    }
    object Challenge : Screen("challenge/{challengeId}") {
        fun createRoute(challengeId: String) = "challenge/${Uri.encode(challengeId)}"
    }
    object Feedback : Screen("feedback/{challengeId}/{earnedXp}/{isCapstone}") {
        fun createRoute(challengeId: String, earnedXp: Int, isCapstone: Boolean) =
            "feedback/${Uri.encode(challengeId)}/$earnedXp/$isCapstone"
    }
    object Profile : Screen("profile")
    object Settings : Screen("settings")
    object Help : Screen("help")
    object DojoShop : Screen("dojo_shop")
}
