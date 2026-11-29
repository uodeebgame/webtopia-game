package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ads.AdManager
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.WebtopiaTheme
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        AdManager.initialize(this)
        setContent {
            val gameViewModel: GameViewModel = viewModel()
            val settings by gameViewModel.gameSettings.collectAsState()

            WebtopiaTheme(
                largeFontMode = settings.largeFontMode,
                highContrastMode = settings.highContrastMode
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(gameViewModel = gameViewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AdManager.refreshExpiredAdsIfNeeded(this)
        com.example.billing.BillingManager.refreshPurchasesOnResume()
    }
}
