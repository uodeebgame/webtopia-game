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
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ads.AdManager
import com.example.billing.BillingManager
import com.example.data.cloud.CloudAuthManager
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.WebtopiaTheme
import com.example.ui.util.SoundManager
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            )
        } catch (_: Throwable) {
            // Ignore edge-to-edge failure on OEM devices with non-standard WindowInsets
        }
        try {
            AdManager.initialize(this)
        } catch (_: Throwable) {
            // Defensive guard so ad SDK startup never crashes app launch
        }
        try {
            CloudAuthManager.attemptAutoSignIn(
                context = this,
                scope = lifecycleScope,
                onAuthSuccess = { /* authAccountFlow syncs automatically */ }
            )
        } catch (_: Throwable) {
            // Defensive guard so credential lookup never blocks offline launch
        }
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

    private fun currentMusicSetting(): Boolean {
        return try {
            ViewModelProvider(this)[GameViewModel::class.java].gameSettings.value.musicEnabled
        } catch (_: Throwable) {
            true
        }
    }

    override fun onStart() {
        super.onStart()
        try {
            SoundManager.onActivityStarted(this, currentMusicSetting())
        } catch (_: Throwable) {
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            SoundManager.onActivityPaused()
        } catch (_: Throwable) {
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            SoundManager.onActivityResumed(this, currentMusicSetting())
        } catch (_: Throwable) {
        }
        try {
            AdManager.refreshExpiredAdsIfNeeded(this)
        } catch (_: Throwable) {
        }
        try {
            BillingManager.refreshPurchasesOnResume()
        } catch (_: Throwable) {
        }
    }

    override fun onStop() {
        super.onStop()
        try {
            SoundManager.onActivityStopped()
        } catch (_: Throwable) {
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations) {
            try {
                SoundManager.leaveTemple()
            } catch (_: Throwable) {
            }
        }
    }
}
