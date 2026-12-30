package com.reelsban.app.blocker

import android.app.Application
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.shadows.ShadowAccessibilityNodeInfo
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 30, 34], shadows = [TestAccessibilityNodeInfoShadow::class])
class RobolectricDeviceMatrixTest {

    @Test
    fun snapshotAndFastViewIdLookupWorkAcrossApiLevels() {
        val root = obtainNode(
            viewId = "com.google.android.youtube:id/root_container",
            visible = true,
        )
        val player = obtainNode(
            viewId = "com.google.android.youtube:id/reel_player_page_container",
            visible = true,
        )
        val hiddenChild = obtainNode(
            viewId = "com.google.android.youtube:id/reel_progress_bar",
            visible = false,
        )
        shadowOf(root).addChild(player)
        shadowOf(root).addChild(hiddenChild)

        val snapshot = AccessibilityNodeSnapshotter.snapshot(root)
        assertEquals("com.google.android.youtube:id/root_container", snapshot?.viewIdResourceName)
        assertEquals(1, snapshot?.children?.size)
        assertEquals("reel_player_page_container", snapshot?.children?.first()?.shortId)

        val foundFastId = AccessibilityNodeSnapshotter.findFirstVisibleViewId(
            root = root,
            fullViewIds = ShortsDetector.YOUTUBE_FAST_VIEW_IDS,
        )
        assertEquals("reel_player_page_container", foundFastId)

        val hiddenOnlyRoot = obtainNode(viewId = "com.google.android.youtube:id/root", visible = true)
        shadowOf(hiddenOnlyRoot).addChild(
            obtainNode(viewId = "com.google.android.youtube:id/reel_progress_bar", visible = false),
        )
        assertNull(
            AccessibilityNodeSnapshotter.findFirstVisibleViewId(
                root = hiddenOnlyRoot,
                fullViewIds = ShortsDetector.YOUTUBE_FAST_VIEW_IDS,
            ),
        )
    }

    @Test
    fun findVisibleBrowserUrlHandlesVisibleHiddenFallbackFocusedAndOemBrowsers() {
        // Focused URL bar must be ignored so typing isn't interrupted
        val focusedRoot = obtainNode(viewId = "com.android.chrome:id/root", visible = true)
        shadowOf(focusedRoot).addChild(
            obtainNode(
                viewId = "com.android.chrome:id/url_bar",
                text = "youtube.com/shorts/typing",
                visible = true,
                focused = true,
            ),
        )
        assertNull(AccessibilityNodeSnapshotter.findVisibleBrowserUrl(focusedRoot))

        // Auto-hidden fallback URL is returned when no visible URL bar exists
        val hiddenFallbackRoot = obtainNode(viewId = "com.sec.android.app.sbrowser:id/root", visible = true)
        shadowOf(hiddenFallbackRoot).addChild(
            obtainNode(
                viewId = "com.sec.android.app.sbrowser:id/location_bar_text",
                text = "https://m.youtube.com/shorts/hidden1",
                visible = false,
            ),
        )
        assertEquals(
            "https://m.youtube.com/shorts/hidden1",
            AccessibilityNodeSnapshotter.findVisibleBrowserUrl(hiddenFallbackRoot),
        )

        // Visible URL takes priority over hidden fallback
        val mixedRoot = obtainNode(viewId = "com.android.chrome:id/root", visible = true)
        shadowOf(mixedRoot).addChild(
            obtainNode(
                viewId = "com.sec.android.app.sbrowser:id/location_bar_text",
                text = "https://m.youtube.com/shorts/hidden",
                visible = false,
            ),
        )
        shadowOf(mixedRoot).addChild(
            obtainNode(
                viewId = "com.android.chrome:id/url_bar",
                text = "https://www.instagram.com/reels/visible/",
                visible = true,
            ),
        )
        assertEquals(
            "https://www.instagram.com/reels/visible/",
            AccessibilityNodeSnapshotter.findVisibleBrowserUrl(mixedRoot),
        )

        // Xiaomi Mi Browser URL bar
        val miRoot = obtainNode(viewId = "com.mi.globalbrowser:id/root", visible = true)
        shadowOf(miRoot).addChild(
            obtainNode(
                viewId = "com.mi.globalbrowser:id/url",
                text = "https://m.youtube.com/shorts/mi1",
                visible = true,
            ),
        )
        assertEquals(
            "https://m.youtube.com/shorts/mi1",
            AccessibilityNodeSnapshotter.findVisibleBrowserUrl(miRoot),
        )
    }

    @Test
    fun inWindowEscapeHelpersClickExpectedNodesAndSkipInvalidOnes() {
        // Instagram Feed switcher ("フィード") clicks clickable ancestor
        val igRoot = obtainNode(viewId = "com.instagram.android:id/root", visible = true)
        val feedContainer = obtainNode(clickable = true, visible = true, enabled = true)
        val feedText = obtainNode(
            text = "フィード",
            className = "android.widget.TextView",
            visible = true,
            enabled = true,
            selected = false,
            clickable = false,
        )
        shadowOf(igRoot).addChild(feedContainer)
        shadowOf(feedContainer).addChild(feedText)
        assertTrue(AccessibilityNodeSnapshotter.tryClickInstagramFeedTab(igRoot))
        assertTrue(
            shadowOf(feedContainer).performedActions.contains(AccessibilityNodeInfo.ACTION_CLICK),
        )

        // Home tab ("ホーム") clicks matching tab
        val ytRoot = obtainNode(viewId = "com.google.android.youtube:id/root", visible = true)
        val homeTab = obtainNode(
            contentDescription = "ホーム",
            visible = true,
            enabled = true,
            selected = false,
            clickable = true,
        )
        shadowOf(ytRoot).addChild(homeTab)
        assertTrue(AccessibilityNodeSnapshotter.tryClickHomeTab(ytRoot))
        assertTrue(
            shadowOf(homeTab).performedActions.contains(AccessibilityNodeInfo.ACTION_CLICK),
        )

        // In-window back button skips caption/freeform and clicks real back button
        val backRoot = obtainNode(viewId = "com.google.android.youtube:id/root", visible = true)
        val captionNode = obtainNode(
            viewId = "android:id/caption_back_button",
            contentDescription = "戻る",
            visible = true,
            enabled = true,
            clickable = true,
        )
        val realBack = obtainNode(
            viewId = "com.google.android.youtube:id/reel_back_button",
            contentDescription = "戻る",
            visible = true,
            enabled = true,
            clickable = true,
        )
        shadowOf(backRoot).addChild(captionNode)
        shadowOf(backRoot).addChild(realBack)
        assertTrue(AccessibilityNodeSnapshotter.tryClickInWindowBackButton(backRoot))
        assertFalse(
            shadowOf(captionNode).performedActions.contains(AccessibilityNodeInfo.ACTION_CLICK),
        )
        assertTrue(
            shadowOf(realBack).performedActions.contains(AccessibilityNodeInfo.ACTION_CLICK),
        )
    }

    @Test
    fun accessibilityUtilsReportsStatusAndRoutesSettingsPerOem() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val application = context as Application

        // Disabled when not listed in ENABLED_ACCESSIBILITY_SERVICES
        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            "",
        )
        assertEquals(AccessibilityServiceStatus.DISABLED, AccessibilityUtils.getServiceStatus(context))

        // Listed while service is not live-connected -> CRASHED_OR_DISCONNECTED
        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            "${context.packageName}/${ShortsBlockerAccessibilityService::class.java.name}",
        )
        assertEquals(
            AccessibilityServiceStatus.CRASHED_OR_DISCONNECTED,
            AccessibilityUtils.getServiceStatus(context),
        )

        // openAccessibilitySettings launches ACTION_ACCESSIBILITY_SETTINGS
        AccessibilityUtils.openAccessibilitySettings(context)
        assertEquals(
            Settings.ACTION_ACCESSIBILITY_SETTINGS,
            shadowOf(application).nextStartedActivity?.action,
        )

        val originalManufacturer = Build.MANUFACTURER
        val originalBrand = Build.BRAND
        try {
            // Samsung -> ACTION_APPLICATION_DETAILS_SETTINGS
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", "samsung")
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", "samsung")
            AccessibilityUtils.openBatteryOptimizationSettings(context)
            assertEquals(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                shadowOf(application).nextStartedActivity?.action,
            )

            // Xiaomi -> ACTION_APPLICATION_DETAILS_SETTINGS
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", "Xiaomi")
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", "Redmi")
            AccessibilityUtils.openBatteryOptimizationSettings(context)
            assertEquals(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                shadowOf(application).nextStartedActivity?.action,
            )

            // Google Pixel -> ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", "Google")
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", "google")
            AccessibilityUtils.openBatteryOptimizationSettings(context)
            assertEquals(
                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                shadowOf(application).nextStartedActivity?.action,
            )
        } finally {
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", originalManufacturer)
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", originalBrand)
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun galaxyTabS7TabletContextRoutesSamsungPowerGuide() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val application = context as Application
        val originalManufacturer = Build.MANUFACTURER
        val originalBrand = Build.BRAND
        try {
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", "samsung")
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", "samsung")
            assertEquals(1280, context.resources.configuration.screenWidthDp)
            assertEquals(800, context.resources.configuration.screenHeightDp)

            val guide = DeviceCompatibility.getOemPowerGuide(Build.MANUFACTURER, Build.BRAND)
            assertEquals(OemFamily.SAMSUNG, guide.family)
            assertTrue(guide.preferAppDetailsIntent)

            AccessibilityUtils.openBatteryOptimizationSettings(context)
            assertEquals(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                shadowOf(application).nextStartedActivity?.action,
            )
        } finally {
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", originalManufacturer)
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", originalBrand)
        }
    }

    @Suppress("DEPRECATION")
    private fun obtainNode(
        viewId: String? = null,
        className: String? = "android.view.View",
        text: String? = null,
        contentDescription: String? = null,
        visible: Boolean = true,
        enabled: Boolean = true,
        selected: Boolean = false,
        clickable: Boolean = false,
        focused: Boolean = false,
    ): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        viewIdResourceName = viewId
        this.className = className
        this.text = text
        this.contentDescription = contentDescription
        isVisibleToUser = visible
        isEnabled = enabled
        isSelected = selected
        isClickable = clickable
        isFocused = focused
    }
}

@Implements(AccessibilityNodeInfo::class)
class TestAccessibilityNodeInfoShadow : ShadowAccessibilityNodeInfo() {

    @RealObject
    private lateinit var realNode: AccessibilityNodeInfo

    @Implementation
    fun findAccessibilityNodeInfosByViewId(viewId: String?): List<AccessibilityNodeInfo> {
        if (viewId.isNullOrEmpty()) return emptyList()
        val matches = ArrayList<AccessibilityNodeInfo>()
        collectByViewId(realNode, viewId, matches)
        return matches
    }

    @Suppress("DEPRECATION")
    private fun collectByViewId(
        node: AccessibilityNodeInfo,
        targetViewId: String,
        out: MutableList<AccessibilityNodeInfo>,
    ) {
        if (node.viewIdResourceName == targetViewId) {
            out.add(AccessibilityNodeInfo.obtain(node))
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectByViewId(child, targetViewId, out)
        }
    }
}
