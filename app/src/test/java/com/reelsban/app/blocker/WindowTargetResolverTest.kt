package com.reelsban.app.blocker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowTargetResolverTest {

    @Test
    fun classifyWindowDetectsFullscreenPopupAndSplitScreen() {
        val fullscreen = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(0, 0, 1080, 2340),
            displayWidth = 1080,
            displayHeight = 2400,
            appWindowCount = 1,
        )
        assertEquals(WindowPresentation.FULLSCREEN, fullscreen)

        val freeformPopup = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(120, 200, 920, 1500),
            displayWidth = 1080,
            displayHeight = 2400,
            appWindowCount = 1,
        )
        assertEquals(WindowPresentation.MULTI_WINDOW_OR_POPUP, freeformPopup)

        val splitScreen = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(0, 0, 1080, 1200),
            displayWidth = 1080,
            displayHeight = 2400,
            appWindowCount = 2,
        )
        assertEquals(WindowPresentation.MULTI_WINDOW_OR_POPUP, splitScreen)
    }

    @Test
    fun chooseEscapePlanHandlesFullscreenAndMultiWindowStates() {
        assertEquals(
            EscapePlan.NONE,
            WindowTargetResolver.chooseEscapePlan(
                presentation = WindowPresentation.FULLSCREEN,
                isFocused = true,
                directive = BlockDirective.IGNORE,
            ),
        )
        assertEquals(
            EscapePlan.GLOBAL_BACK,
            WindowTargetResolver.chooseEscapePlan(
                presentation = WindowPresentation.FULLSCREEN,
                isFocused = true,
                directive = BlockDirective.PERFORM_BACK,
            ),
        )
        assertEquals(
            EscapePlan.IN_WINDOW_ESCAPE_THEN_OVERLAY_AND_HOME,
            WindowTargetResolver.chooseEscapePlan(
                presentation = WindowPresentation.FULLSCREEN,
                isFocused = true,
                directive = BlockDirective.PERFORM_FALLBACK_ESCAPE,
            ),
        )
        assertEquals(
            EscapePlan.IN_WINDOW_ESCAPE_THEN_BACK,
            WindowTargetResolver.chooseEscapePlan(
                presentation = WindowPresentation.MULTI_WINDOW_OR_POPUP,
                isFocused = true,
                directive = BlockDirective.PERFORM_BACK,
            ),
        )
        assertEquals(
            EscapePlan.IN_WINDOW_ESCAPE_THEN_OVERLAY_AND_HOME,
            WindowTargetResolver.chooseEscapePlan(
                presentation = WindowPresentation.MULTI_WINDOW_OR_POPUP,
                isFocused = true,
                directive = BlockDirective.PERFORM_FALLBACK_ESCAPE,
            ),
        )
        assertEquals(
            EscapePlan.IN_WINDOW_ESCAPE_THEN_OVERLAY_AND_HOME,
            WindowTargetResolver.chooseEscapePlan(
                presentation = WindowPresentation.MULTI_WINDOW_OR_POPUP,
                isFocused = false,
                directive = BlockDirective.PERFORM_BACK,
            ),
        )
    }

    @Test
    fun isSubstantialAppWindowFiltersSystemUiTinyHandlesAndNonApps() {
        val fullBounds = WindowBounds(0, 0, 1080, 2340)
        val tinyHandle = WindowBounds(0, 500, 50, 800)

        assertFalse(
            WindowTargetResolver.isSubstantialAppWindow(
                bounds = fullBounds,
                isApplicationType = true,
                packageName = "com.android.systemui",
            ),
        )
        assertFalse(
            WindowTargetResolver.isSubstantialAppWindow(
                bounds = tinyHandle,
                isApplicationType = true,
                packageName = "com.samsung.android.app.cocktailbarservice",
            ),
        )
        assertFalse(
            WindowTargetResolver.isSubstantialAppWindow(
                bounds = fullBounds,
                isApplicationType = false,
                packageName = "com.google.android.youtube",
            ),
        )
        assertTrue(
            WindowTargetResolver.isSubstantialAppWindow(
                bounds = fullBounds,
                isApplicationType = true,
                packageName = "com.google.android.youtube",
            ),
        )
    }
}
