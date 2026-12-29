package com.reelsban.app.blocker

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

enum class AccessibilityServiceStatus {
    RUNNING,
    CRASHED_OR_DISCONNECTED,
    DISABLED,
}

object AccessibilityUtils {

    fun resolveServiceStatus(
        isServiceConnected: Boolean,
        isListedInSecureSettings: Boolean,
        isAccessibilityGloballyEnabled: Boolean,
    ): AccessibilityServiceStatus = when {
        isServiceConnected -> AccessibilityServiceStatus.RUNNING
        isListedInSecureSettings -> AccessibilityServiceStatus.CRASHED_OR_DISCONNECTED
        else -> AccessibilityServiceStatus.DISABLED
    }

    fun getServiceStatus(context: Context): AccessibilityServiceStatus {
        val isConnected = ShortsBlockerAccessibilityService.isConnected
        val isListed = isListedInEnabledServices(context)
        val isGloballyEnabled = isAccessibilityGloballyEnabled(context)
        return resolveServiceStatus(
            isServiceConnected = isConnected,
            isListedInSecureSettings = isListed,
            isAccessibilityGloballyEnabled = isGloballyEnabled,
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean =
        getServiceStatus(context) == AccessibilityServiceStatus.RUNNING

    private fun isListedInEnabledServices(context: Context): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false

        val componentName = ComponentName(context, ShortsBlockerAccessibilityService::class.java)
        val fullName = componentName.flattenToString()
        val shortName = componentName.flattenToShortString()
        return enabledServices.split(':').any { entry ->
            entry.equals(fullName, ignoreCase = true) || entry.equals(shortName, ignoreCase = true)
        }
    }

    private fun isAccessibilityGloballyEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val secureFlag = runCatching {
            Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1
        }.getOrDefault(false)
        return (am?.isEnabled == true) || secureFlag
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        startSettingsIntent(context, intent)
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        startSettingsIntent(context, intent)
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val guide = DeviceCompatibility.getOemPowerGuide(Build.MANUFACTURER, Build.BRAND)
        if (guide.preferAppDetailsIntent) {
            openAppDetailsSettings(context)
            return
        }
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        if (!tryStartActivity(context, intent)) {
            openAppDetailsSettings(context)
        }
    }

    private fun startSettingsIntent(context: Context, intent: Intent) {
        if (!tryStartActivity(context, intent)) {
            tryStartActivity(context, Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
        }.isSuccess
    }
}
