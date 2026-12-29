package com.reelsban.app.blocker

data class UiNode(
    val viewIdResourceName: String? = null,
    val className: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val isSelected: Boolean = false,
    val isVisibleToUser: Boolean = true,
    val isClickable: Boolean = false,
    val isFocused: Boolean = false,
    val children: List<UiNode> = emptyList(),
) {
    val shortId: String?
        get() = viewIdResourceName?.substringAfterLast(":id/", missingDelimiterValue = "")
            ?.takeIf { it.isNotEmpty() }
}

data class DetectionResult(
    val shouldBlock: Boolean,
    val platform: com.reelsban.app.model.BlockedPlatform? = null,
    val reason: String = "",
) {
    companion object {
        val NONE = DetectionResult(shouldBlock = false)
    }
}
