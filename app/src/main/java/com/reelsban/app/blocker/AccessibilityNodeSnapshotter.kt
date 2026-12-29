package com.reelsban.app.blocker

import android.view.accessibility.AccessibilityNodeInfo

object AccessibilityNodeSnapshotter {

    private const val MAX_DEPTH = 30
    private const val MAX_NODES = 600

    private val browserUrlBarIds: List<String> = listOf(
        "com.sec.android.app.sbrowser:id/location_bar_edit_text",
        "com.sec.android.app.sbrowser:id/location_bar_text",
        "com.sec.android.app.sbrowser:id/url_bar_text",
        "com.sec.android.app.sbrowser:id/customtab_url",
        "com.sec.android.app.sbrowser.beta:id/location_bar_edit_text",
        "com.sec.android.app.sbrowser.beta:id/location_bar_text",
        "com.android.chrome:id/url_bar",
        "com.android.chrome:id/url_bar_lite",
        "com.chrome.beta:id/url_bar",
        "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
        "com.microsoft.emmx:id/url_bar",
        "com.naver.whale:id/url_bar",
        "com.brave.browser:id/url_bar",
        "com.opera.browser:id/url_field",
        "com.duckduckgo.mobile.android:id/omniboxTextInput",
        "com.mi.globalbrowser:id/url",
        "com.mi.globalbrowser:id/search_hint",
        "com.android.browser:id/url",
        "com.heytap.browser:id/url",
        "com.coloros.browser:id/url",
        "com.vivo.browser:id/url",
        "com.vivaldi.browser:id/url_bar",
        "com.kiwibrowser.browser:id/url_bar",
    )

    /**
     * Reads a non-focused URL bar from supported mobile browsers (including Samsung Internet,
     * Chrome Custom Tabs, and OEM browsers) without snapshotting the web page DOM or interrupting typing.
     * Prefers visible nodes, falling back to an auto-hidden toolbar node when scrolled down.
     * Never recycles the passed-in [root].
     */
    fun findVisibleBrowserUrl(root: AccessibilityNodeInfo?): String? {
        if (root == null) return null
        var hiddenFallbackUrl: String? = null
        for (urlBarId in browserUrlBarIds) {
            val matches = runCatching {
                root.findAccessibilityNodeInfosByViewId(urlBarId)
            }.getOrNull() ?: continue
            var foundVisibleUrl: String? = null
            try {
                for (node in matches) {
                    val isFocused = runCatching { node.isFocused }.getOrDefault(false)
                    if (isFocused) continue
                    val candidate = runCatching { node.text?.toString() }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: continue
                    val isVisible = runCatching { node.isVisibleToUser }.getOrDefault(false)
                    if (isVisible) {
                        if (foundVisibleUrl == null) {
                            foundVisibleUrl = candidate
                        }
                    } else if (hiddenFallbackUrl == null) {
                        hiddenFallbackUrl = candidate
                    }
                }
            } finally {
                for (node in matches) {
                    safeRecycle(node)
                }
            }
            if (foundVisibleUrl != null) return foundVisibleUrl
        }
        return hiddenFallbackUrl
    }

    /**
     * Direct native View ID lookup that bypasses deep/clipped tree snapshots.
     * Never recycles the passed-in [root].
     */
    fun findFirstVisibleViewId(
        root: AccessibilityNodeInfo?,
        fullViewIds: List<String>,
    ): String? {
        if (root == null) return null
        for (fullId in fullViewIds) {
            val matches = runCatching {
                root.findAccessibilityNodeInfosByViewId(fullId)
            }.getOrNull() ?: continue
            var foundShortId: String? = null
            try {
                for (node in matches) {
                    val isVisible = runCatching { node.isVisibleToUser }.getOrDefault(false)
                    if (foundShortId == null && isVisible) {
                        foundShortId = fullId.substringAfterLast(":id/", missingDelimiterValue = fullId)
                    }
                }
            } finally {
                for (node in matches) {
                    safeRecycle(node)
                }
            }
            if (foundShortId != null) return foundShortId
        }
        return null
    }

    /**
     * Switches Instagram's Home switcher from "For you" Reels back to regular "Feed"/"Following".
     * Never recycles the passed-in [root].
     */
    fun tryClickInstagramFeedTab(root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val feedLabels = setOf(
            "feed",
            "피드",
            "following",
            "팔로잉",
            "フィード",
            "フォロー中",
            "siguiendo",
            "fil",
        )

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val createdNodes = ArrayList<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        try {
            while (queue.isNotEmpty() && visited < MAX_NODES) {
                val current = queue.removeFirst()
                visited++

                val className = runCatching { current.className?.toString()?.lowercase() }
                    .getOrNull()
                    .orEmpty()
                val label = runCatching {
                    (current.contentDescription?.toString() ?: current.text?.toString())
                        ?.trim()
                        ?.lowercase()
                }.getOrNull()

                val isFeedMatch = !className.contains("edittext") &&
                    label != null &&
                    label in feedLabels

                val canClick = isFeedMatch &&
                    runCatching {
                        current.isVisibleToUser && current.isEnabled && !current.isSelected
                    }.getOrDefault(false)

                if (canClick) {
                    val clickable = findClickableAncestor(current)
                    if (clickable != null) {
                        val clicked = runCatching {
                            clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        }.getOrDefault(false)
                        if (clickable !== current && clickable !== root) {
                            safeRecycle(clickable)
                        }
                        if (clicked) return true
                    }
                }

                val childCount = runCatching { current.childCount }.getOrDefault(0)
                for (i in 0 until childCount) {
                    val child = runCatching { current.getChild(i) }.getOrNull() ?: continue
                    createdNodes.add(child)
                    queue.add(child)
                }
            }
        } finally {
            for (node in createdNodes) {
                safeRecycle(node)
            }
        }
        return false
    }

    fun snapshot(root: AccessibilityNodeInfo?): UiNode? {
        if (root == null) return null
        val counter = IntArray(1)
        return copyNode(root, depth = 0, counter = counter)
    }

    private fun copyNode(
        node: AccessibilityNodeInfo,
        depth: Int,
        counter: IntArray,
    ): UiNode {
        counter[0] += 1
        val children = if (depth < MAX_DEPTH && counter[0] < MAX_NODES) {
            val childCount = runCatching { node.childCount }.getOrDefault(0)
            val list = ArrayList<UiNode>(childCount.coerceAtMost(16))
            for (i in 0 until childCount) {
                if (counter[0] >= MAX_NODES) break
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                try {
                    val isVisible = runCatching { child.isVisibleToUser }.getOrDefault(false)
                    if (isVisible) {
                        list.add(copyNode(child, depth + 1, counter))
                    }
                } finally {
                    safeRecycle(child)
                }
            }
            list
        } else {
            emptyList()
        }

        return UiNode(
            viewIdResourceName = runCatching { node.viewIdResourceName }.getOrNull(),
            className = runCatching { node.className?.toString() }.getOrNull(),
            text = runCatching { node.text?.toString() }.getOrNull(),
            contentDescription = runCatching { node.contentDescription?.toString() }.getOrNull(),
            isSelected = runCatching { node.isSelected }.getOrDefault(false),
            isVisibleToUser = runCatching { node.isVisibleToUser }.getOrDefault(false),
            isClickable = runCatching { node.isClickable }.getOrDefault(false),
            isFocused = runCatching { node.isFocused }.getOrDefault(false),
            children = children,
        )
    }

    /**
     * Tries to click the host app's Home tab (YouTube/Instagram) as a graceful escape
     * when BACK alone keeps the user on the Shorts/Reels tab.
     */
    fun tryClickHomeTab(root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val homeLabels = setOf(
            "홈",
            "home",
            "피드",
            "feed",
            "ホーム",
            "フィード",
            "inicio",
            "accueil",
            "startseite",
        )
        val homeIds = setOf("feed_tab", "tab_home", "home_tab")

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val createdNodes = ArrayList<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        try {
            while (queue.isNotEmpty() && visited < MAX_NODES) {
                val current = queue.removeFirst()
                visited++

                val id = runCatching {
                    current.viewIdResourceName
                        ?.substringAfterLast(":id/", missingDelimiterValue = "")
                        ?.lowercase()
                }.getOrNull()
                val label = runCatching {
                    (current.contentDescription?.toString() ?: current.text?.toString())
                        ?.trim()
                        ?.lowercase()
                }.getOrNull()

                val isHomeMatch = (id != null && id in homeIds) || (label != null && label in homeLabels)
                val canClick = isHomeMatch &&
                    runCatching { !current.isSelected && current.isVisibleToUser }.getOrDefault(false)
                if (canClick) {
                    val clickable = findClickableAncestor(current)
                    if (clickable != null) {
                        val clicked = runCatching {
                            clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        }.getOrDefault(false)
                        if (clickable !== current && clickable !== root) {
                            safeRecycle(clickable)
                        }
                        if (clicked) return true
                    }
                }

                val childCount = runCatching { current.childCount }.getOrDefault(0)
                for (i in 0 until childCount) {
                    val child = runCatching { current.getChild(i) }.getOrNull() ?: continue
                    createdNodes.add(child)
                    queue.add(child)
                }
            }
        } finally {
            for (node in createdNodes) {
                safeRecycle(node)
            }
        }
        return false
    }

    /**
     * Tries to click an in-app back / navigate-up button directly inside the target window
     * so unfocused pop-up or split-screen windows can be exited without relying on GLOBAL_ACTION_BACK.
     */
    fun tryClickInWindowBackButton(root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val backIds = setOf(
            "back_button",
            "action_bar_button_back",
            "reel_back_button",
            "clips_back_button",
            "navigate_up",
            "up_button",
        )
        val backLabels = setOf(
            "뒤로",
            "뒤로 이동",
            "위로 이동",
            "navigate up",
            "back",
            "戻る",
            "atrás",
            "retour",
            "zurück",
        )

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val createdNodes = ArrayList<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        try {
            while (queue.isNotEmpty() && visited < MAX_NODES) {
                val current = queue.removeFirst()
                visited++

                val id = runCatching {
                    current.viewIdResourceName
                        ?.substringAfterLast(":id/", missingDelimiterValue = "")
                        ?.lowercase()
                }.getOrNull()
                val label = runCatching {
                    (current.contentDescription?.toString() ?: current.text?.toString())
                        ?.trim()
                        ?.lowercase()
                }.getOrNull()
                val className = runCatching { current.className?.toString()?.lowercase() }
                    .getOrNull()
                    .orEmpty()

                val isSystemCaption = id != null && (id.contains("caption") || id.contains("freeform"))
                val isBackMatch = !isSystemCaption &&
                    !className.contains("edittext") &&
                    ((id != null && id in backIds) || (label != null && label in backLabels))

                val canClick = isBackMatch &&
                    runCatching { current.isVisibleToUser && current.isEnabled }.getOrDefault(false)
                if (canClick) {
                    val clickable = findClickableAncestor(current)
                    if (clickable != null) {
                        val clicked = runCatching {
                            clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        }.getOrDefault(false)
                        if (clickable !== current && clickable !== root) {
                            safeRecycle(clickable)
                        }
                        if (clicked) return true
                    }
                }

                val childCount = runCatching { current.childCount }.getOrDefault(0)
                for (i in 0 until childCount) {
                    val child = runCatching { current.getChild(i) }.getOrNull() ?: continue
                    createdNodes.add(child)
                    queue.add(child)
                }
            }
        } finally {
            for (node in createdNodes) {
                safeRecycle(node)
            }
        }
        return false
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (runCatching { node.isClickable }.getOrDefault(false)) return node
        var parent = runCatching { node.parent }.getOrNull()
        var hops = 0
        while (parent != null && hops < 4) {
            if (runCatching { parent.isClickable }.getOrDefault(false)) return parent
            val next = runCatching { parent.parent }.getOrNull()
            safeRecycle(parent)
            parent = next
            hops++
        }
        if (parent != null) {
            safeRecycle(parent)
        }
        return null
    }

    private fun safeRecycle(node: AccessibilityNodeInfo) {
        runCatching {
            @Suppress("DEPRECATION")
            node.recycle()
        }
    }
}
