# Keep manifest entry points and accessibility service
-keep class com.reelsban.app.ReelsBanApp { *; }
-keep class com.reelsban.app.MainActivity { *; }
-keep class com.reelsban.app.ui.BlockedOverlayActivity { *; }
-keep class com.reelsban.app.blocker.ShortsBlockerAccessibilityService { *; }

# Keep model classes intact
-keep class com.reelsban.app.model.** { *; }
