package com.reelsban.app.blocker

import org.junit.Assert.assertEquals
import org.junit.Test

class AccessibilityStatusTest {

    @Test
    fun returnsRunningWhenServiceIsLiveConnected() {
        assertEquals(
            AccessibilityServiceStatus.RUNNING,
            AccessibilityUtils.resolveServiceStatus(
                isServiceConnected = true,
                isListedInSecureSettings = true,
                isAccessibilityGloballyEnabled = true,
            ),
        )
        assertEquals(
            AccessibilityServiceStatus.RUNNING,
            AccessibilityUtils.resolveServiceStatus(
                isServiceConnected = true,
                isListedInSecureSettings = false,
                isAccessibilityGloballyEnabled = false,
            ),
        )
    }

    @Test
    fun returnsCrashedOrDisconnectedWhenListedButNotBound() {
        assertEquals(
            AccessibilityServiceStatus.CRASHED_OR_DISCONNECTED,
            AccessibilityUtils.resolveServiceStatus(
                isServiceConnected = false,
                isListedInSecureSettings = true,
                isAccessibilityGloballyEnabled = false,
            ),
        )
        assertEquals(
            AccessibilityServiceStatus.CRASHED_OR_DISCONNECTED,
            AccessibilityUtils.resolveServiceStatus(
                isServiceConnected = false,
                isListedInSecureSettings = true,
                isAccessibilityGloballyEnabled = true,
            ),
        )
    }

    @Test
    fun returnsDisabledWhenNotConnectedAndNotListed() {
        assertEquals(
            AccessibilityServiceStatus.DISABLED,
            AccessibilityUtils.resolveServiceStatus(
                isServiceConnected = false,
                isListedInSecureSettings = false,
                isAccessibilityGloballyEnabled = false,
            ),
        )
    }
}
