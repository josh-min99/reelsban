import Foundation
import SafariServices

public final class SafariWebExtensionHandler: NSObject, NSExtensionRequestHandling {
    private let sharedDefaults: SharedDefaults

    public override init() {
        self.sharedDefaults = .shared
        super.init()
    }

    public init(sharedDefaults: SharedDefaults) {
        self.sharedDefaults = sharedDefaults
        super.init()
    }

    public func beginRequest(with context: NSExtensionContext) {
        let requestItem = context.inputItems.first as? NSExtensionItem
        let userInfo = requestItem?.userInfo
        let messageKey = SFExtensionMessageKey
        let payload = userInfo?[messageKey] as? [String: Any] ?? [:]
        let action = (payload["type"] as? String ?? "").uppercased()

        let responsePayload = handleMessage(action: action, payload: payload)
        let responseItem = NSExtensionItem()
        responseItem.userInfo = [messageKey: responsePayload]
        context.completeRequest(returningItems: [responseItem], completionHandler: nil)
    }

    private func handleMessage(action: String, payload: [String: Any]) -> [String: Any] {
        sharedDefaults.recordExtensionHeartbeat()
        switch action {
        case "GET_STATE":
            return buildStateResponse()

        case "RECORD_BLOCK":
            let rawPlatform = payload["platform"] as? String ?? ""
            guard let platform = BlockedPlatform(rawValue: rawPlatform) else {
                return ["ok": false, "error": "INVALID_PLATFORM"]
            }
            let reason = payload["reason"] as? String ?? "[Safari] 숏폼 차단"
            let result = sharedDefaults.recordBlockIfAllowed(platform: platform, reason: reason)
            var response = buildStateResponse()
            response["recorded"] = result.recorded
            response["todayTotalCount"] = result.todayTotalCount
            return response

        case "UPDATE_SETTINGS":
            var current = sharedDefaults.loadSettings()
            let patch = payload["settings"] as? [String: Any] ?? payload
            if let value = patch["isMasterEnabled"] as? Bool { current.isMasterEnabled = value }
            if let value = patch["blockYouTubeShorts"] as? Bool { current.blockYouTubeShorts = value }
            if let value = patch["blockInstagramReels"] as? Bool { current.blockInstagramReels = value }
            if let value = patch["hideFeedUi"] as? Bool { current.hideFeedUi = value }
            if let value = patch["showToastFeedback"] as? Bool { current.showToastFeedback = value }
            if let value = patch["minutesSavedPerBlock"] as? Int {
                current.minutesSavedPerBlock = min(60, max(1, value))
            }
            sharedDefaults.saveSettings(current)
            return buildStateResponse()

        case "RESET_STATS":
            sharedDefaults.resetStats()
            return buildStateResponse()

        default:
            return ["ok": false, "error": "UNKNOWN_ACTION"]
        }
    }

    private func buildStateResponse() -> [String: Any] {
        let settings = sharedDefaults.loadSettings()
        let stats = sharedDefaults.buildDashboardStats()
        return [
            "ok": true,
            "settings": [
                "isMasterEnabled": settings.isMasterEnabled,
                "blockYouTubeShorts": settings.blockYouTubeShorts,
                "blockInstagramReels": settings.blockInstagramReels,
                "hideFeedUi": settings.hideFeedUi,
                "showToastFeedback": settings.showToastFeedback,
                "minutesSavedPerBlock": settings.minutesSavedPerBlock,
            ],
            "stats": [
                "todayYouTubeCount": stats.todayYouTubeCount,
                "todayInstagramCount": stats.todayInstagramCount,
                "todayTotalCount": stats.todayTotalCount,
                "totalCount": stats.totalCount,
                "todaySavedMinutes": stats.todaySavedMinutes,
                "activeDaysStreak": stats.activeDaysStreak,
            ],
        ]
    }
}
