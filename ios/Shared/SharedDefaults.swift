import Foundation

public final class SharedDefaults {
    public static let appGroupIdentifier = "group.com.reelsban.shared"
    public static let statDedupeWindowMillis: Int64 = 2_500

    private static let settingsKey = "reelsban_settings_v1"
    private static let statsKey = "reelsban_stats_v1"
    private static let lastBlockKeyPrefix = "reelsban_last_block_"
    private static let lastExtensionHeartbeatKey = "reelsban_safari_ext_heartbeat_v1"

    private let defaults: UserDefaults
    private let encoder = JSONEncoder()
    private let decoder = JSONDecoder()

    public static let shared = SharedDefaults()

    public init(userDefaults: UserDefaults? = nil) {
        if let userDefaults {
            self.defaults = userDefaults
        } else if let groupDefaults = UserDefaults(suiteName: Self.appGroupIdentifier) {
            self.defaults = groupDefaults
        } else {
            self.defaults = .standard
        }
    }

    public func loadSettings() -> BlockSettings {
        guard let data = defaults.data(forKey: Self.settingsKey),
              let decoded = try? decoder.decode(BlockSettings.self, from: data) else {
            return .default
        }
        return BlockSettings(
            isMasterEnabled: decoded.isMasterEnabled,
            blockYouTubeShorts: decoded.blockYouTubeShorts,
            blockInstagramReels: decoded.blockInstagramReels,
            hideFeedUi: decoded.hideFeedUi,
            showToastFeedback: decoded.showToastFeedback,
            minutesSavedPerBlock: decoded.minutesSavedPerBlock
        )
    }

    public func saveSettings(_ settings: BlockSettings) {
        if let data = try? encoder.encode(settings) {
            defaults.set(data, forKey: Self.settingsKey)
        }
    }

    public func loadStatsState() -> StatsState {
        guard let data = defaults.data(forKey: Self.statsKey),
              let decoded = try? decoder.decode(StatsState.self, from: data) else {
            return .empty
        }
        return decoded
    }

    public func saveStatsState(_ state: StatsState) {
        if let data = try? encoder.encode(state) {
            defaults.set(data, forKey: Self.statsKey)
        }
    }

    public func buildDashboardStats(todayIso: String = StatsLogic.toLocalDateIso()) -> DashboardStats {
        StatsLogic.buildDashboardStats(
            state: loadStatsState(),
            settings: loadSettings(),
            todayIso: todayIso
        )
    }

    @discardableResult
    public func recordBlockIfAllowed(
        platform: BlockedPlatform,
        reason: String,
        nowMillis: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) -> (recorded: Bool, todayTotalCount: Int) {
        let lastKey = "\(Self.lastBlockKeyPrefix)\(platform.rawValue)"
        let lastMillis = defaults.object(forKey: lastKey) as? Int64 ?? -1
        let currentState = loadStatsState()
        let todayIso = StatsLogic.toLocalDateIso(date: Date(timeIntervalSince1970: Double(nowMillis) / 1000.0))
        let existingTodayTotal = currentState.dailyMap[todayIso]?.total ?? 0

        if lastMillis >= 0 && (nowMillis - lastMillis) < Self.statDedupeWindowMillis {
            return (false, existingTodayTotal)
        }

        let updated = StatsLogic.recordBlock(
            state: currentState,
            platform: platform,
            reason: reason,
            nowMillis: nowMillis
        )
        defaults.set(nowMillis, forKey: lastKey)
        saveStatsState(updated.state)
        return (true, updated.todayTotalCount)
    }

    public func resetStats() {
        defaults.removeObject(forKey: Self.statsKey)
        for platform in BlockedPlatform.allCases {
            defaults.removeObject(forKey: "\(Self.lastBlockKeyPrefix)\(platform.rawValue)")
        }
    }

    public func recordExtensionHeartbeat(nowMillis: Int64 = Int64(Date().timeIntervalSince1970 * 1000)) {
        defaults.set(nowMillis, forKey: Self.lastExtensionHeartbeatKey)
    }

    public func lastExtensionHeartbeatMillis() -> Int64? {
        if let value = defaults.object(forKey: Self.lastExtensionHeartbeatKey) as? Int64, value > 0 {
            return value
        }
        if let number = defaults.object(forKey: Self.lastExtensionHeartbeatKey) as? NSNumber {
            let value = number.int64Value
            return value > 0 ? value : nil
        }
        return nil
    }
}
