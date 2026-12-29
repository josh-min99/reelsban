package com.reelsban.app.blocker

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventPowerFilterTest {

    @Test
    fun skipsAllEventsWhenScreenIsOff() {
        val filter = EventPowerFilter(contentThrottleMillis = 180L)
        assertFalse(
            filter.shouldScan(
                kind = EventKind.WINDOW_OR_STATE_CHANGE,
                eventPackageName = "com.instagram.android",
                isScreenInteractive = false,
                hasActiveTargetWindow = true,
                isTargetOrBrowserPackage = true,
                nowMillis = 1_000L,
            ),
        )
        assertFalse(
            filter.shouldScan(
                kind = EventKind.CONTENT_CHANGE,
                eventPackageName = "com.google.android.youtube",
                isScreenInteractive = false,
                hasActiveTargetWindow = true,
                isTargetOrBrowserPackage = true,
                nowMillis = 1_500L,
            ),
        )
    }

    @Test
    fun skipsUnrelatedAppContentChangesWhenIdle() {
        val filter = EventPowerFilter(contentThrottleMillis = 180L)
        assertFalse(
            filter.shouldScan(
                kind = EventKind.CONTENT_CHANGE,
                eventPackageName = "com.kakao.talk",
                isScreenInteractive = true,
                hasActiveTargetWindow = false,
                isTargetOrBrowserPackage = false,
                nowMillis = 1_000L,
            ),
        )
        assertFalse(
            filter.shouldScan(
                kind = EventKind.INTERACTION,
                eventPackageName = "com.kakao.talk",
                isScreenInteractive = true,
                hasActiveTargetWindow = false,
                isTargetOrBrowserPackage = false,
                nowMillis = 1_100L,
            ),
        )
    }

    @Test
    fun alwaysScansWindowAndStateChangesEvenFromUnrelatedApps() {
        val filter = EventPowerFilter(contentThrottleMillis = 180L)
        assertTrue(
            filter.shouldScan(
                kind = EventKind.WINDOW_OR_STATE_CHANGE,
                eventPackageName = "com.kakao.talk",
                isScreenInteractive = true,
                hasActiveTargetWindow = false,
                isTargetOrBrowserPackage = false,
                nowMillis = 1_000L,
            ),
        )
    }

    @Test
    fun throttlesContentChangesOnTargetOrActiveMultiWindow() {
        val filter = EventPowerFilter(contentThrottleMillis = 180L)
        assertTrue(
            filter.shouldScan(
                kind = EventKind.CONTENT_CHANGE,
                eventPackageName = "com.google.android.youtube",
                isScreenInteractive = true,
                hasActiveTargetWindow = false,
                isTargetOrBrowserPackage = true,
                nowMillis = 1_000L,
            ),
        )
        assertFalse(
            filter.shouldScan(
                kind = EventKind.CONTENT_CHANGE,
                eventPackageName = "com.google.android.youtube",
                isScreenInteractive = true,
                hasActiveTargetWindow = true,
                isTargetOrBrowserPackage = true,
                nowMillis = 1_100L,
            ),
        )
        assertTrue(
            filter.shouldScan(
                kind = EventKind.CONTENT_CHANGE,
                eventPackageName = "com.kakao.talk",
                isScreenInteractive = true,
                hasActiveTargetWindow = true,
                isTargetOrBrowserPackage = false,
                nowMillis = 1_250L,
            ),
        )
    }
}
