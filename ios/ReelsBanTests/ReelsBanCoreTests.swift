import XCTest

final class ReelsBanCoreTests: XCTestCase {
    func testYouTubeShortsAndInstagramReelsURLMatching() {
        let settings = BlockSettings()

        let mobileShort = ShortFormURLMatcher.matchBlockedURL("https://m.youtube.com/shorts/abc123", settings: settings)
        XCTAssertEqual(mobileShort?.platform, .youtubeShorts)
        XCTAssertEqual(mobileShort?.redirectURL.absoluteString, "https://m.youtube.com/")

        let desktopShort = ShortFormURLMatcher.matchBlockedURL("https://www.youtube.com/shorts/xyz", settings: settings)
        XCTAssertEqual(desktopShort?.redirectURL.absoluteString, "https://www.youtube.com/")

        XCTAssertNil(ShortFormURLMatcher.matchBlockedURL("https://m.youtube.com/watch?v=12345", settings: settings))

        let reels = ShortFormURLMatcher.matchBlockedURL("https://www.instagram.com/reels/r1/", settings: settings)
        XCTAssertEqual(reels?.platform, .instagramReels)
        XCTAssertEqual(reels?.redirectURL.absoluteString, "https://www.instagram.com/")

        let singleReel = ShortFormURLMatcher.matchBlockedURL("https://instagram.com/reel/abc/", settings: settings)
        XCTAssertEqual(singleReel?.platform, .instagramReels)

        XCTAssertTrue(ShortFormURLMatcher.isInstagramSafeContext("https://www.instagram.com/direct/inbox/"))
        XCTAssertTrue(ShortFormURLMatcher.isInstagramSafeContext("https://www.instagram.com/stories/user/123/"))
        XCTAssertFalse(ShortFormURLMatcher.isInstagramSafeContext("https://www.instagram.com/reels/"))
        XCTAssertNil(ShortFormURLMatcher.matchBlockedURL("https://www.instagram.com/direct/t/123/", settings: settings))
    }

    func testShortcutsDeepLinkParsing() {
        XCTAssertEqual(
            ShortFormURLMatcher.parseInterceptDeepLink(URL(string: "reelsban://intercept?app=instagram")!),
            .instagramReels
        )
        XCTAssertEqual(
            ShortFormURLMatcher.parseInterceptDeepLink(URL(string: "reelsban://intercept?app=youtube")!),
            .youtubeShorts
        )
        XCTAssertNil(ShortFormURLMatcher.parseInterceptDeepLink(URL(string: "reelsban://other?app=youtube")!))
        XCTAssertNil(ShortFormURLMatcher.parseInterceptDeepLink(URL(string: "https://example.com/intercept?app=youtube")!))
    }

    func testStatsLogicRetentionStreakAndFormatting() {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 9 * 3600)!

        var state = StatsState.empty
        let day1 = calendar.date(from: DateComponents(year: 2026, month: 12, day: 28, hour: 12))!
        let day2 = calendar.date(from: DateComponents(year: 2026, month: 12, day: 29, hour: 12))!

        state = StatsLogic.recordBlock(
            state: state,
            platform: .youtubeShorts,
            reason: "shorts",
            nowMillis: Int64(day1.timeIntervalSince1970 * 1000),
            calendar: calendar
        ).state
        let second = StatsLogic.recordBlock(
            state: state,
            platform: .instagramReels,
            reason: "reels",
            nowMillis: Int64(day2.timeIntervalSince1970 * 1000),
            calendar: calendar
        )
        XCTAssertEqual(second.todayTotalCount, 1)

        let dashboard = StatsLogic.buildDashboardStats(
            state: second.state,
            settings: BlockSettings(minutesSavedPerBlock: 15),
            todayIso: "2026-12-29",
            calendar: calendar
        )
        XCTAssertEqual(dashboard.totalCount, 2)
        XCTAssertEqual(dashboard.activeDaysStreak, 2)
        XCTAssertEqual(dashboard.totalSavedMinutes, 30)
        XCTAssertEqual(dashboard.last7Days.count, 7)

        XCTAssertEqual(StatsLogic.formatSavedDuration(minutes: 45), "45분")
        XCTAssertEqual(StatsLogic.formatSavedDuration(minutes: 60), "1시간")
        XCTAssertEqual(StatsLogic.formatSavedDuration(minutes: 135), "2시간 15분")
    }

    func testSharedDefaultsDedupesRepeatedBlocks() {
        let suiteName = "com.reelsban.tests.\(UUID().uuidString)"
        let defaults = UserDefaults(suiteName: suiteName)!
        defer { defaults.removePersistentDomain(forName: suiteName) }

        let store = SharedDefaults(userDefaults: defaults)
        let first = store.recordBlockIfAllowed(platform: .youtubeShorts, reason: "t1", nowMillis: 10_000)
        let dup = store.recordBlockIfAllowed(platform: .youtubeShorts, reason: "t2", nowMillis: 11_000)
        let afterWindow = store.recordBlockIfAllowed(platform: .youtubeShorts, reason: "t3", nowMillis: 13_000)

        XCTAssertTrue(first.recorded)
        XCTAssertFalse(dup.recorded)
        XCTAssertTrue(afterWindow.recorded)
        XCTAssertEqual(store.loadStatsState().totalYouTubeCount, 2)

        store.resetStats()
        XCTAssertEqual(store.loadStatsState().totalYouTubeCount, 0)

        XCTAssertNil(store.lastExtensionHeartbeatMillis())
        store.recordExtensionHeartbeat(nowMillis: 50_000)
        XCTAssertEqual(store.lastExtensionHeartbeatMillis(), 50_000)
    }
}
