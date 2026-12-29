import Foundation

#if canImport(DeviceActivity) && canImport(ManagedSettings)
import DeviceActivity
import ManagedSettings

public final class DeviceActivityMonitorExtension: DeviceActivityMonitor {
    private let store = ManagedSettingsStore()

    public override func intervalDidStart(for activity: DeviceActivityName) {
        super.intervalDidStart(for: activity)
        let settings = SharedDefaults.shared.loadSettings()
        if !settings.isMasterEnabled {
            store.shield.applications = nil
            store.shield.applicationCategories = nil
        }
    }

    public override func intervalDidEnd(for activity: DeviceActivityName) {
        super.intervalDidEnd(for: activity)
        store.shield.applications = nil
        store.shield.applicationCategories = nil
    }

    public override func eventDidReachThreshold(
        _ event: DeviceActivityEvent.Name,
        activity: DeviceActivityName
    ) {
        super.eventDidReachThreshold(event, activity: activity)
        SharedDefaults.shared.recordBlockIfAllowed(
            platform: .instagramReels,
            reason: "[Screen Time] 사용 시간 임계치 도달"
        )
    }
}
#endif
