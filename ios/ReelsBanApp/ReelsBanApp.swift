import SwiftUI

@main
struct ReelsBanApp: App {
    @StateObject private var viewModel = DashboardViewModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            DashboardView(viewModel: viewModel)
                .preferredColorScheme(.dark)
                .onOpenURL { url in
                    viewModel.handleDeepLink(url)
                }
                .onChange(of: scenePhase) { newPhase in
                    if newPhase == .active {
                        viewModel.refreshAll()
                    }
                }
                .fullScreenCover(item: $viewModel.interceptedPlatform) { platform in
                    InterceptOverlayView(
                        platform: platform,
                        todayCount: viewModel.stats.todayTotalCount,
                        onOpenCleanSafari: {
                            viewModel.openCleanSafari(for: platform)
                            viewModel.dismissIntercept()
                        },
                        onDismiss: {
                            viewModel.dismissIntercept()
                        }
                    )
                }
        }
    }
}
