import SwiftUI

enum SetupGuideKind: Identifiable {
    case safariExtension
    case shortcutsAutomation

    var id: String {
        switch self {
        case .safariExtension: return "safari"
        case .shortcutsAutomation: return "shortcuts"
        }
    }
}

struct SetupGuideSheet: View {
    let kind: SetupGuideKind
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    switch kind {
                    case .safariExtension:
                        guideStep(1, "아이폰 [설정] → [앱] → [Safari] → [확장 프로그램]으로 이동합니다.")
                        guideStep(2, "[릴스금지 Safari 차단] 확장을 켭니다.")
                        guideStep(3, "youtube.com 과 instagram.com 권한을 [항상 허용]으로 변경합니다.")
                        guideStep(4, "DM(/direct/)과 스토리(/stories/)는 그대로 유지되며, 쇼츠·릴스 진입 시 즉시 홈으로 되돌아갑니다.")
                    case .shortcutsAutomation:
                        guideStep(1, "기본 [단축어] 앱 → [자동화] 탭 → 우측 상단 [+] 버튼을 누릅니다.")
                        guideStep(2, "[앱] 조건에서 YouTube 또는 Instagram을 선택하고 [열려 있을 때] + [즉시 실행]을 고릅니다.")
                        guideStep(3, "[URL 열기] 동작에 아래 주소를 넣으면 릴스금지가 방어 횟수를 기록하고 클린 Safari로 안내합니다.")
                        Text("YouTube: reelsban://intercept?app=youtube\nInstagram: reelsban://intercept?app=instagram")
                            .font(.footnote.monospaced())
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color.white.opacity(0.08))
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                        guideStep(4, "완전히 앱 열기를 막고 싶다면 [홈 화면으로 이동] 동작을 대신 선택하세요.")
                    }
                }
                .padding(20)
            }
            .navigationTitle(kind == .safariExtension ? "Safari 확장 설정" : "단축어 자동화 설정")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("닫기") { dismiss() }
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func guideStep(_ number: Int, _ text: String) -> some View {
        HStack(alignment: .top, spacing: 10) {
            Text("\(number)")
                .font(.caption.bold())
                .frame(width: 24, height: 24)
                .background(Color.green.opacity(0.2))
                .foregroundStyle(.green)
                .clipShape(RoundedRectangle(cornerRadius: 8))
            Text(text)
                .font(.body)
        }
    }
}
