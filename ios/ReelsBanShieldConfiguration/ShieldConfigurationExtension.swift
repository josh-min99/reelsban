import Foundation
import UIKit

#if canImport(ManagedSettings) && canImport(ManagedSettingsUI)
import ManagedSettings
import ManagedSettingsUI

public final class ShieldConfigurationExtension: ShieldConfigurationDataSource {
    private func buildConfiguration(title: String) -> ShieldConfiguration {
        ShieldConfiguration(
            backgroundBlurStyle: .systemUltraThinMaterialDark,
            backgroundColor: UIColor(red: 0.043, green: 0.067, blue: 0.125, alpha: 0.96),
            icon: UIImage(systemName: "shield.slash.fill"),
            title: ShieldConfiguration.Label(
                text: "\(title) 차단됨",
                color: .white
            ),
            subtitle: ShieldConfiguration.Label(
                text: "릴스금지가 숏폼 진입을 막았습니다. DM·일반 영상은 클린 Safari에서 이용하세요.",
                color: UIColor(white: 0.82, alpha: 1.0)
            ),
            primaryButtonLabel: ShieldConfiguration.Label(
                text: "닫기",
                color: .black
            ),
            primaryButtonBackgroundColor: UIColor(red: 0.063, green: 0.725, blue: 0.506, alpha: 1.0)
        )
    }

    public override func configuration(shielding application: Application) -> ShieldConfiguration {
        buildConfiguration(title: application.localizedDisplayName ?? "앱")
    }

    public override func configuration(
        shielding application: Application,
        in category: ActivityCategory
    ) -> ShieldConfiguration {
        buildConfiguration(title: application.localizedDisplayName ?? category.localizedDisplayName ?? "앱")
    }

    public override func configuration(shielding webDomain: WebDomain) -> ShieldConfiguration {
        buildConfiguration(title: webDomain.domain ?? "웹사이트")
    }

    public override func configuration(
        shielding webDomain: WebDomain,
        in category: ActivityCategory
    ) -> ShieldConfiguration {
        buildConfiguration(title: webDomain.domain ?? "웹사이트")
    }
}
#endif
