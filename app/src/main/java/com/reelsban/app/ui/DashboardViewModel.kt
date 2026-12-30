package com.reelsban.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.reelsban.app.blocker.AccessibilityServiceStatus
import com.reelsban.app.blocker.AccessibilityUtils
import com.reelsban.app.blocker.ShortsBlockerAccessibilityService
import com.reelsban.app.data.BlockStatsRepository
import com.reelsban.app.model.BlockActionMode
import com.reelsban.app.model.BlockSettings
import com.reelsban.app.model.DashboardStats
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val settings: BlockSettings = BlockSettings(),
    val stats: DashboardStats = DashboardStats(),
    val todayYouTubeUsedSeconds: Int = 0,
    val serviceStatus: AccessibilityServiceStatus = AccessibilityServiceStatus.DISABLED,
    val isBatteryOptimizationIgnored: Boolean = false,
) {
    val isAccessibilityEnabled: Boolean
        get() = serviceStatus == AccessibilityServiceStatus.RUNNING
}

class DashboardViewModel(
    private val repository: BlockStatsRepository,
) : ViewModel() {

    private val systemStatusFlow = MutableStateFlow(SystemPermissionStatus())
    private val currentDateFlow = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.settingsFlow,
        repository.observeStats(currentDateFlow),
        repository.observeYouTubeUsage(currentDateFlow),
        ShortsBlockerAccessibilityService.isConnectedFlow,
        systemStatusFlow,
    ) { settings, stats, youtubeUsage, serviceConnected, systemStatus ->
        val resolvedStatus = if (serviceConnected) {
            AccessibilityServiceStatus.RUNNING
        } else {
            systemStatus.serviceStatus
        }
        DashboardUiState(
            settings = settings,
            stats = stats,
            todayYouTubeUsedSeconds = youtubeUsage.usedSeconds,
            serviceStatus = resolvedStatus,
            isBatteryOptimizationIgnored = systemStatus.isBatteryOptimizationIgnored,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(),
    )

    fun refreshSystemStatus(context: Context) {
        currentDateFlow.value = LocalDate.now()
        systemStatusFlow.value = SystemPermissionStatus(
            serviceStatus = AccessibilityUtils.getServiceStatus(context),
            isBatteryOptimizationIgnored = AccessibilityUtils.isBatteryOptimizationIgnored(context),
        )
    }

    fun toggleMaster(enabled: Boolean) {
        viewModelScope.launch { repository.setMasterEnabled(enabled) }
    }

    fun toggleYouTube(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockYouTubeShorts(enabled) }
    }

    fun toggleInstagram(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockInstagramReels(enabled) }
    }

    fun toggleBrowserBypass(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockBrowserShortsAndReels(enabled) }
    }

    fun toggleYouTubeDailyLimit(enabled: Boolean) {
        viewModelScope.launch { repository.setYouTubeDailyLimitEnabled(enabled) }
    }

    fun selectYouTubeDailyLimitMinutes(minutes: Int) {
        viewModelScope.launch { repository.setYouTubeDailyLimitMinutes(minutes) }
    }

    fun resetTodayYouTubeUsage() {
        viewModelScope.launch { repository.resetTodayYouTubeUsage(currentDateFlow.value.toString()) }
    }

    fun selectActionMode(mode: BlockActionMode) {
        viewModelScope.launch { repository.setActionMode(mode) }
    }

    fun toggleToastFeedback(enabled: Boolean) {
        viewModelScope.launch { repository.setShowToastFeedback(enabled) }
    }

    fun selectMinutesSaved(minutes: Int) {
        viewModelScope.launch { repository.setMinutesSavedPerBlock(minutes) }
    }

    fun resetStats() {
        viewModelScope.launch { repository.resetStats() }
    }

    private data class SystemPermissionStatus(
        val serviceStatus: AccessibilityServiceStatus = AccessibilityServiceStatus.DISABLED,
        val isBatteryOptimizationIgnored: Boolean = false,
    )

    companion object {
        fun factory(repository: BlockStatsRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
                        return DashboardViewModel(repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
