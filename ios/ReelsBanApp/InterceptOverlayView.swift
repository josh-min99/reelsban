import SwiftUI

struct InterceptOverlayView: View {
    let platform: BlockedPlatform
    let todayCount: Int
    let onOpenCleanSafari: () -> Void
    let onDismiss: () -> Void

    private let bgColor = Color(red: 0.043, green: 0.067, blue: 0.125)
    private let emerald = Color(red: 0.063, green: 0.725, blue: 0.506)

    var body: some View {
        ZStack {
            bgColor.ignoresSafeArea()
            VStack(spacing: 20) {
                Spacer()
                Image(systemName: "shield.slash.fill")
                    .font(.system(size: 56))
                    .foregroundStyle(emerald)

                Text("\(platform.displayName) \(platform.featureName) 차단됨")
                    .font(.title.bold())
                    .multilineTextAlignment(.center)

                Text("오늘 \(todayCount)번째 방어 성공!\n피드·DM·일반 영상만 보려면 클린 Safari로 여세요.")
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 24)

                VStack(spacing: 12) {
                    Button {
                        onOpenCleanSafari()
                    } label: {
                        Text("클린 Safari로 열기")
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(emerald)
                            .foregroundStyle(Color.black)
                            .clipShape(RoundedRectangle(cornerRadius: 14))
                    }

                    Button {
                        onDismiss()
                    } label: {
                        Text("닫기")
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(Color.white.opacity(0.08))
                            .foregroundStyle(.white)
                            .clipShape(RoundedRectangle(cornerRadius: 14))
                    }
                }
                .padding(.horizontal, 24)

                Spacer()
            }
        }
    }
}
