import Foundation
import SafariServices
import UIKit

#if canImport(FamilyControls) && canImport(ManagedSettings)
import FamilyControls
import ManagedSettings
#endif

public enum ScreenTimeAuthState: String, Equatable {
    case notDetermined
    case approved
    case denied
    case unavailable
}

@MainActor
public final class DashboardViewModel: ObservableObject {
    public static let safariExtensionBundleId = "com.reelsban.ios.safari-extension"

    @Published public var settings: BlockSettings
    @Published public var stats: DashboardStats
    @Published public var isSafariExtensionEnabled: Bool = false
    @Published public var safariExtensionStatusMessage: String = "확인 중..."
    @Published public var screenTimeAuthState: ScreenTimeAuthState = .notDetermined
    @Published public var isShieldActive: Bool = false
    @Published public var showFamilyActivityPicker: Bool = false
    @Published public var interceptedPlatform: BlockedPlatform?
    @Published public var lastErrorMessage: String?

    private let sharedDefaults: SharedDefaults

    #if canImport(FamilyControls) && canImport(ManagedSettings)
    @Published public var activitySelection = FamilyActivitySelection()
    private let managedSettingsStore = ManagedSettingsStore()
    #endif

    public init(sharedDefaults: SharedDefaults = .shared) {
        self.sharedDefaults = sharedDefaults
        let loadedSettings = sharedDefaults.loadSettings()
        self.settings = loadedSettings
        self.stats = sharedDefaults.buildDashboardStats()
        refreshAll()
    }

    public func refreshAll() {
        settings = sharedDefaults.loadSettings()
        stats = sharedDefaults.buildDashboardStats()
        refreshSafariExtensionStatus()
        refreshScreenTimeStatus()
    }

    public func refreshSafariExtensionStatus() {
        SFSafariExtensionManager.getStateOfSafariExtension(withIdentifier: Self.safariExtensionBundleId) { [weak self] state, error in
            Task { @MainActor in
                guard let self else { return }
                if let error {
                    self.isSafariExtensionEnabled = false
                    self.safariExtensionStatusMessage = "설정 필요 (\(error.localizedDescription))"
                    return
                }
                let enabled = state?.isEnabled ?? false
                self.isSafariExtensionEnabled = enabled
                self.safariExtensionStatusMessage = enabled ? "활성화됨" : "Safari 확장 꺼짐"
            }
        }
    }

    public func refreshScreenTimeStatus() {
        #if canImport(FamilyControls) && canImport(ManagedSettings)
        switch AuthorizationCenter.shared.authorizationStatus {
        case .approved:
            screenTimeAuthState = .approved
        case .denied:
            screenTimeAuthState = .denied
        case .notDetermined:
            screenTimeAuthState = .notDetermined
        @unknown default:
            screenTimeAuthState = .unavailable
        }
        #else
        screenTimeAuthState = .unavailable
        #endif
    }

    public func requestScreenTimeAuthorization() async {
        #if canImport(FamilyControls) && canImport(ManagedSettings)
        do {
            try await AuthorizationCenter.shared.requestAuthorization(for: .individual)
            refreshScreenTimeStatus()
        } catch {
            lastErrorMessage = "스크린 타임 권한 요청 실패: \(error.localizedDescription)"
            refreshScreenTimeStatus()
        }
        #else
        screenTimeAuthState = .unavailable
        lastErrorMessage = "이 빌드 환경에서는 FamilyControls 프레임워크를 사용할 수 없습니다."
        #endif
    }

    public func applyNativeAppShield() {
        #if canImport(FamilyControls) && canImport(ManagedSettings)
        let tokens = activitySelection.applicationTokens
        let categoryTokens = activitySelection.categoryTokens
        managedSettingsStore.shield.applications = tokens.isEmpty ? nil : tokens
        managedSettingsStore.shield.applicationCategories = categoryTokens.isEmpty
            ? nil
            : ShieldSettings.ActivityCategoryPolicy.specific(categoryTokens)
        isShieldActive = !tokens.isEmpty || !categoryTokens.isEmpty
        #endif
    }

    public func clearNativeAppShield() {
        #if canImport(FamilyControls) && canImport(ManagedSettings)
        managedSettingsStore.shield.applications = nil
        managedSettingsStore.shield.applicationCategories = nil
        activitySelection = FamilyActivitySelection()
        isShieldActive = false
        #endif
    }

    public func updateSettings(_ transform: (inout BlockSettings) -> Void) {
        var updated = settings
        transform(&updated)
        settings = updated
        sharedDefaults.saveSettings(updated)
        stats = sharedDefaults.buildDashboardStats()
    }

    public func toggleMaster(_ enabled: Bool) {
        updateSettings { $0.isMasterEnabled = enabled }
    }

    public func toggleYouTube(_ enabled: Bool) {
        updateSettings { $0.blockYouTubeShorts = enabled }
    }

    public func toggleInstagram(_ enabled: Bool) {
        updateSettings { $0.blockInstagramReels = enabled }
    }

    public func toggleHideFeedUI(_ enabled: Bool) {
        updateSettings { $0.hideFeedUi = enabled }
    }

    public func toggleToastFeedback(_ enabled: Bool) {
        updateSettings { $0.showToastFeedback = enabled }
    }

    public func selectMinutesSaved(_ minutes: Int) {
        updateSettings { $0.minutesSavedPerBlock = min(60, max(1, minutes)) }
    }

    public func resetStats() {
        sharedDefaults.resetStats()
        stats = sharedDefaults.buildDashboardStats()
    }

    public func handleDeepLink(_ url: URL) {
        guard let platform = ShortFormURLMatcher.parseInterceptDeepLink(url) else { return }
        if settings.isBlockingEnabled(for: platform) {
            sharedDefaults.recordBlockIfAllowed(
                platform: platform,
                reason: "[단축어] 기본 \(platform.displayName) 앱 진입 차단"
            )
            stats = sharedDefaults.buildDashboardStats()
            interceptedPlatform = platform
        } else {
            openCleanSafari(for: platform)
        }
    }

    public func openCleanSafari(for platform: BlockedPlatform) {
        UIApplication.shared.open(platform.cleanSafariURL)
    }

    public func dismissIntercept() {
        interceptedPlatform = nil
    }
}
