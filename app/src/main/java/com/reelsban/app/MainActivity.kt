package com.reelsban.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.reelsban.app.blocker.AccessibilityUtils
import com.reelsban.app.ui.DashboardScreen
import com.reelsban.app.ui.DashboardViewModel
import com.reelsban.app.ui.theme.ReelsBanTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as ReelsBanApp).repository

        setContent {
            ReelsBanTheme {
                val context = LocalContext.current
                val dashboardViewModel: DashboardViewModel = viewModel(
                    factory = DashboardViewModel.factory(repository),
                )
                val uiState by dashboardViewModel.uiState.collectAsState()

                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    dashboardViewModel.refreshSystemStatus(context)
                }

                DashboardScreen(
                    uiState = uiState,
                    onOpenAccessibilitySettings = {
                        AccessibilityUtils.openAccessibilitySettings(context)
                    },
                    onOpenAppDetailsSettings = {
                        AccessibilityUtils.openAppDetailsSettings(context)
                    },
                    onOpenBatteryOptimizationSettings = {
                        AccessibilityUtils.openBatteryOptimizationSettings(context)
                    },
                    onToggleMaster = dashboardViewModel::toggleMaster,
                    onToggleYouTube = dashboardViewModel::toggleYouTube,
                    onToggleInstagram = dashboardViewModel::toggleInstagram,
                    onToggleBrowserBypass = dashboardViewModel::toggleBrowserBypass,
                    onToggleYouTubeDailyLimit = dashboardViewModel::toggleYouTubeDailyLimit,
                    onSelectYouTubeDailyLimitMinutes = dashboardViewModel::selectYouTubeDailyLimitMinutes,
                    onResetTodayYouTubeUsage = dashboardViewModel::resetTodayYouTubeUsage,
                    onSelectActionMode = dashboardViewModel::selectActionMode,
                    onToggleToastFeedback = dashboardViewModel::toggleToastFeedback,
                    onSelectMinutesSaved = dashboardViewModel::selectMinutesSaved,
                    onResetStats = dashboardViewModel::resetStats,
                )
            }
        }
    }
}
