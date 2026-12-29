import Foundation

public struct URLMatchResult: Equatable, Sendable {
    public let platform: BlockedPlatform
    public let redirectURL: URL
    public let reason: String

    public init(platform: BlockedPlatform, redirectURL: URL, reason: String) {
        self.platform = platform
        self.redirectURL = redirectURL
        self.reason = reason
    }
}

public enum ShortFormURLMatcher {
    private static let youtubeHosts: Set<String> = [
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
    ]

    private static let instagramHosts: Set<String> = [
        "instagram.com",
        "www.instagram.com",
        "m.instagram.com",
    ]

    public static func parseTargetURL(_ rawURL: String) -> URLMatchResult? {
        let trimmed = rawURL.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty,
              let components = URLComponents(string: trimmed),
              let scheme = components.scheme?.lowercased(),
              scheme == "http" || scheme == "https",
              let host = components.host?.lowercased() else {
            return nil
        }

        let path = components.path.lowercased()

        if youtubeHosts.contains(host) {
            if path == "/shorts" || path.hasPrefix("/shorts/") {
                let redirect = URL(string: "\(scheme)://\(host)/") ?? BlockedPlatform.youtubeShorts.cleanSafariURL
                return URLMatchResult(
                    platform: .youtubeShorts,
                    redirectURL: redirect,
                    reason: "[Safari] YouTube 쇼츠 페이지 감지"
                )
            }
            return nil
        }

        if instagramHosts.contains(host) {
            if path == "/reels" || path.hasPrefix("/reels/") || path == "/reel" || path.hasPrefix("/reel/") {
                let redirect = URL(string: "\(scheme)://\(host)/") ?? BlockedPlatform.instagramReels.cleanSafariURL
                return URLMatchResult(
                    platform: .instagramReels,
                    redirectURL: redirect,
                    reason: "[Safari] Instagram 릴스 페이지 감지"
                )
            }
            return nil
        }

        return nil
    }

    public static func matchBlockedURL(_ rawURL: String, settings: BlockSettings) -> URLMatchResult? {
        guard settings.isMasterEnabled,
              let match = parseTargetURL(rawURL),
              settings.isBlockingEnabled(for: match.platform) else {
            return nil
        }
        return match
    }

    public static func isInstagramSafeContext(_ rawURL: String) -> Bool {
        guard let components = URLComponents(string: rawURL.trimmingCharacters(in: .whitespacesAndNewlines)),
              let host = components.host?.lowercased(),
              instagramHosts.contains(host) else {
            return false
        }
        let path = components.path.lowercased()
        return path == "/direct" || path.hasPrefix("/direct/") || path == "/stories" || path.hasPrefix("/stories/")
    }

    /// Parses `reelsban://intercept?app=instagram|youtube` invoked by iOS Shortcuts automations.
    public static func parseInterceptDeepLink(_ url: URL) -> BlockedPlatform? {
        guard url.scheme?.lowercased() == "reelsban",
              url.host?.lowercased() == "intercept",
              let components = URLComponents(url: url, resolvingAgainstBaseURL: false),
              let appValue = components.queryItems?.first(where: { $0.name.lowercased() == "app" })?.value?.lowercased() else {
            return nil
        }

        switch appValue {
        case "youtube", "yt", "shorts":
            return .youtubeShorts
        case "instagram", "ig", "reels":
            return .instagramReels
        default:
            return nil
        }
    }
}
