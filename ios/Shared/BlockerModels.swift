import Foundation

public enum BlockedPlatform: String, Codable, CaseIterable, Identifiable, Sendable {
    case youtubeShorts = "YOUTUBE_SHORTS"
    case instagramReels = "INSTAGRAM_REELS"

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .youtubeShorts: return "YouTube"
        case .instagramReels: return "Instagram"
        }
    }

    public var featureName: String {
        switch self {
        case .youtubeShorts: return "쇼츠"
        case .instagramReels: return "릴스"
        }
    }

    public var cleanSafariURL: URL {
        switch self {
        case .youtubeShorts: return URL(string: "https://m.youtube.com/")!
        case .instagramReels: return URL(string: "https://www.instagram.com/")!
        }
    }
}

public struct BlockSettings: Codable, Equatable, Sendable {
    public var isMasterEnabled: Bool
    public var blockYouTubeShorts: Bool
    public var blockInstagramReels: Bool
    public var hideFeedUi: Bool
    public var showToastFeedback: Bool
    public var minutesSavedPerBlock: Int

    public init(
        isMasterEnabled: Bool = true,
        blockYouTubeShorts: Bool = true,
        blockInstagramReels: Bool = true,
        hideFeedUi: Bool = true,
        showToastFeedback: Bool = true,
        minutesSavedPerBlock: Int = 10
    ) {
        self.isMasterEnabled = isMasterEnabled
        self.blockYouTubeShorts = blockYouTubeShorts
        self.blockInstagramReels = blockInstagramReels
        self.hideFeedUi = hideFeedUi
        self.showToastFeedback = showToastFeedback
        self.minutesSavedPerBlock = min(60, max(1, minutesSavedPerBlock))
    }

    public func isBlockingEnabled(for platform: BlockedPlatform) -> Bool {
        guard isMasterEnabled else { return false }
        switch platform {
        case .youtubeShorts: return blockYouTubeShorts
        case .instagramReels: return blockInstagramReels
        }
    }

    public static let `default` = BlockSettings()
}

public struct DailyCounts: Codable, Equatable, Sendable {
    public var youtube: Int
    public var instagram: Int

    public init(youtube: Int = 0, instagram: Int = 0) {
        self.youtube = max(0, youtube)
        self.instagram = max(0, instagram)
    }

    public var total: Int { youtube + instagram }
}

public struct DailyBlockStat: Identifiable, Codable, Equatable, Sendable {
    public var id: String { dateIso }
    public let dateIso: String
    public let youtubeCount: Int
    public let instagramCount: Int

    public init(dateIso: String, youtubeCount: Int, instagramCount: Int) {
        self.dateIso = dateIso
        self.youtubeCount = max(0, youtubeCount)
        self.instagramCount = max(0, instagramCount)
    }

    public var totalCount: Int { youtubeCount + instagramCount }
}

public struct BlockEventRecord: Identifiable, Codable, Equatable, Sendable {
    public var id: String { "\(timestampMillis)-\(platform.rawValue)-\(reason)" }
    public let timestampMillis: Int64
    public let platform: BlockedPlatform
    public let reason: String

    public init(timestampMillis: Int64, platform: BlockedPlatform, reason: String) {
        self.timestampMillis = timestampMillis
        self.platform = platform
        self.reason = reason
    }
}

public struct StatsState: Codable, Equatable, Sendable {
    public var totalYouTubeCount: Int
    public var totalInstagramCount: Int
    public var dailyMap: [String: DailyCounts]
    public var recentEvents: [BlockEventRecord]

    public init(
        totalYouTubeCount: Int = 0,
        totalInstagramCount: Int = 0,
        dailyMap: [String: DailyCounts] = [:],
        recentEvents: [BlockEventRecord] = []
    ) {
        self.totalYouTubeCount = max(0, totalYouTubeCount)
        self.totalInstagramCount = max(0, totalInstagramCount)
        self.dailyMap = dailyMap
        self.recentEvents = recentEvents
    }

    public static let empty = StatsState()
}

public struct DashboardStats: Equatable, Sendable {
    public let todayYouTubeCount: Int
    public let todayInstagramCount: Int
    public let totalYouTubeCount: Int
    public let totalInstagramCount: Int
    public let minutesSavedPerBlock: Int
    public let activeDaysStreak: Int
    public let last7Days: [DailyBlockStat]
    public let recentEvents: [BlockEventRecord]

    public var todayTotalCount: Int { todayYouTubeCount + todayInstagramCount }
    public var totalCount: Int { totalYouTubeCount + totalInstagramCount }
    public var todaySavedMinutes: Int { todayTotalCount * minutesSavedPerBlock }
    public var totalSavedMinutes: Int { totalCount * minutesSavedPerBlock }

    public static let empty = DashboardStats(
        todayYouTubeCount: 0,
        todayInstagramCount: 0,
        totalYouTubeCount: 0,
        totalInstagramCount: 0,
        minutesSavedPerBlock: 10,
        activeDaysStreak: 0,
        last7Days: [],
        recentEvents: []
    )
}

public enum StatsLogic {
    public static let maxDailyDays = 30
    public static let maxRecentEvents = 20

    public static func toLocalDateIso(date: Date = Date(), calendar: Calendar = .current) -> String {
        let components = calendar.dateComponents([.year, .month, .day], from: date)
        let year = components.year ?? 1970
        let month = components.month ?? 1
        let day = components.day ?? 1
        return String(format: "%04d-%02d-%02d", year, month, day)
    }

    public static func shiftDateIso(_ dateIso: String, byDays deltaDays: Int, calendar: Calendar = .current) -> String {
        let parts = dateIso.split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3 else { return dateIso }
        var components = DateComponents()
        components.year = parts[0]
        components.month = parts[1]
        components.day = parts[2]
        guard let base = calendar.date(from: components),
              let shifted = calendar.date(byAdding: .day, value: deltaDays, to: base) else {
            return dateIso
        }
        return toLocalDateIso(date: shifted, calendar: calendar)
    }

    public static func trimDailyMap(_ map: [String: DailyCounts], maxDays: Int = maxDailyDays) -> [String: DailyCounts] {
        guard maxDays > 0 else { return [:] }
        let keptKeys = map.keys.sorted(by: >).prefix(maxDays)
        var trimmed: [String: DailyCounts] = [:]
        for key in keptKeys {
            if let value = map[key] {
                trimmed[key] = value
            }
        }
        return trimmed
    }

    public static func recordBlock(
        state: StatsState,
        platform: BlockedPlatform,
        reason: String,
        nowMillis: Int64 = Int64(Date().timeIntervalSince1970 * 1000),
        calendar: Calendar = .current
    ) -> (state: StatsState, todayTotalCount: Int) {
        let nowDate = Date(timeIntervalSince1970: Double(nowMillis) / 1000.0)
        let dateIso = toLocalDateIso(date: nowDate, calendar: calendar)
        var currentDay = state.dailyMap[dateIso] ?? DailyCounts()

        var totalYT = state.totalYouTubeCount
        var totalIG = state.totalInstagramCount
        switch platform {
        case .youtubeShorts:
            currentDay.youtube += 1
            totalYT += 1
        case .instagramReels:
            currentDay.instagram += 1
            totalIG += 1
        }

        var nextMap = state.dailyMap
        nextMap[dateIso] = currentDay
        nextMap = trimDailyMap(nextMap, maxDays: maxDailyDays)

        let event = BlockEventRecord(
            timestampMillis: nowMillis,
            platform: platform,
            reason: reason.trimmingCharacters(in: .whitespacesAndNewlines)
        )
        let nextRecent = Array(([event] + state.recentEvents).prefix(maxRecentEvents))
        let nextState = StatsState(
            totalYouTubeCount: totalYT,
            totalInstagramCount: totalIG,
            dailyMap: nextMap,
            recentEvents: nextRecent
        )
        return (nextState, currentDay.total)
    }

    public static func computeStreak(
        todayIso: String,
        dailyMap: [String: DailyCounts],
        calendar: Calendar = .current
    ) -> Int {
        let todayTotal = dailyMap[todayIso]?.total ?? 0
        var cursor = todayTotal > 0 ? todayIso : shiftDateIso(todayIso, byDays: -1, calendar: calendar)
        var streak = 0

        while (dailyMap[cursor]?.total ?? 0) > 0 {
            streak += 1
            cursor = shiftDateIso(cursor, byDays: -1, calendar: calendar)
        }
        return streak
    }

    public static func buildDashboardStats(
        state: StatsState,
        settings: BlockSettings,
        todayIso: String = toLocalDateIso(),
        calendar: Calendar = .current
    ) -> DashboardStats {
        let safeMinutes = min(60, max(1, settings.minutesSavedPerBlock))
        let todayEntry = state.dailyMap[todayIso] ?? DailyCounts()
        let last7Days: [DailyBlockStat] = (0...6).reversed().map { offset in
            let dateIso = shiftDateIso(todayIso, byDays: -offset, calendar: calendar)
            let entry = state.dailyMap[dateIso] ?? DailyCounts()
            return DailyBlockStat(
                dateIso: dateIso,
                youtubeCount: entry.youtube,
                instagramCount: entry.instagram
            )
        }

        return DashboardStats(
            todayYouTubeCount: todayEntry.youtube,
            todayInstagramCount: todayEntry.instagram,
            totalYouTubeCount: state.totalYouTubeCount,
            totalInstagramCount: state.totalInstagramCount,
            minutesSavedPerBlock: safeMinutes,
            activeDaysStreak: computeStreak(todayIso: todayIso, dailyMap: state.dailyMap, calendar: calendar),
            last7Days: last7Days,
            recentEvents: state.recentEvents
        )
    }

    public static func formatSavedDuration(minutes: Int) -> String {
        let safe = max(0, minutes)
        if safe < 60 { return "\(safe)분" }
        let hours = safe / 60
        let remain = safe % 60
        return remain == 0 ? "\(hours)시간" : "\(hours)시간 \(remain)분"
    }
}
