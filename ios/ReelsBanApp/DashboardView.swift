import SwiftUI

#if canImport(FamilyControls)
import FamilyControls
#endif

struct DashboardView: View {
    @ObservedObject var viewModel: DashboardViewModel

    @State private var showSafariGuide = false
    @State private var showShortcutsGuide = false
    @State private var showResetAlert = false

    private let bgColor = Color(red: 0.043, green: 0.067, blue: 0.125)
    private let cardColor = Color(red: 0.075, green: 0.110, blue: 0.192)
    private let cardBorder = Color(red: 0.141, green: 0.196, blue: 0.310)
    private let emerald = Color(red: 0.063, green: 0.725, blue: 0.506)
    private let ytRose = Color(red: 0.984, green: 0.443, blue: 0.522)
    private let igViolet = Color(red: 0.655, green: 0.545, blue: 0.980)
    private let amber = Color(red: 0.961, green: 0.620, blue: 0.043)

    private let savedMinuteOptions = [5, 10, 15, 20]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) {
                    safariStatusCard
                    heroStatsCard
                    platformTogglesCard
                    screenTimeCard
                    shortcutsCard
                    weeklyChartCard
                    preferencesCard
                    recentEventsCard
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
            .background(bgColor.ignoresSafeArea())
            .navigationTitle("릴스금지")
            .toolbarColorScheme(.dark, for: .navigationBar)
            .sheet(isPresented: $showSafariGuide) {
                SetupGuideSheet(kind: .safariExtension)
            }
            .sheet(isPresented: $showShortcutsGuide) {
                SetupGuideSheet(kind: .shortcutsAutomation)
            }
            #if canImport(FamilyControls)
            .familyActivityPicker(
                isPresented: $viewModel.showFamilyActivityPicker,
                selection: $viewModel.activitySelection
            )
            .onChange(of: viewModel.activitySelection) { _ in
                viewModel.applyNativeAppShield()
            }
            #endif
            .alert("통계를 초기화할까요?", isPresented: $showResetAlert) {
                Button("초기화", role: .destructive) {
                    viewModel.resetStats()
                }
                Button("취소", role: .cancel) {}
            } message: {
                Text("누적 차단 횟수, 7일 기록, 최근 차단 내역이 삭제됩니다. 설정은 유지됩니다.")
            }
            .alert(
                "알림",
                isPresented: Binding(
                    get: { viewModel.lastErrorMessage != nil },
                    set: { if !$0 { viewModel.lastErrorMessage = nil } }
                )
            ) {
                Button("확인", role: .cancel) {}
            } message: {
                Text(viewModel.lastErrorMessage ?? "")
            }
        }
    }

    private var safariStatusCard: some View {
        let isEnabled = viewModel.isSafariExtensionEnabled
        let accent = isEnabled ? emerald : amber
        return VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                Image(systemName: isEnabled ? "checkmark.shield.fill" : "exclamationmark.triangle.fill")
                    .font(.title2)
                    .foregroundStyle(accent)
                VStack(alignment: .leading, spacing: 2) {
                    Text(isEnabled ? "Safari 보호 활성화됨" : "Safari 확장 활성화 필요")
                        .font(.headline)
                    Text(viewModel.safariExtensionStatusMessage)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Toggle("", isOn: Binding(
                    get: { viewModel.settings.isMasterEnabled },
                    set: { viewModel.toggleMaster($0) }
                ))
                .labelsHidden()
                .tint(emerald)
            }

            if !isEnabled {
                Button {
                    showSafariGuide = true
                } label: {
                    Text("Safari 확장 켜는 방법 보기")
                        .font(.subheadline.bold())
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(amber)
                        .foregroundStyle(Color.black)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                }
            }
        }
        .padding(16)
        .background(accent.opacity(0.12))
        .overlay(
            RoundedRectangle(cornerRadius: 20)
                .stroke(accent.opacity(0.45), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private var heroStatsCard: some View {
        let stats = viewModel.stats
        return VStack(alignment: .leading, spacing: 14) {
            Text("오늘의 방어")
                .font(.caption.bold())
                .foregroundStyle(.secondary)

            HStack(alignment: .bottom) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("\(stats.todayTotalCount)회 방어")
                        .font(.system(size: 32, weight: .heavy))
                    Text("아낀 시간 약 \(StatsLogic.formatSavedDuration(minutes: stats.todaySavedMinutes))")
                        .font(.subheadline.bold())
                        .foregroundStyle(emerald)
                }
                Spacer()
                Image(systemName: "hand.raised.shield.fill")
                    .font(.system(size: 30))
                    .foregroundStyle(emerald)
                    .padding(12)
                    .background(emerald.opacity(0.14))
                    .clipShape(Circle())
            }

            HStack(spacing: 10) {
                platformPill(label: "YouTube 쇼츠", count: "\(stats.todayYouTubeCount)회", color: ytRose)
                platformPill(label: "Instagram 릴스", count: "\(stats.todayInstagramCount)회", color: igViolet)
            }

            Divider().overlay(cardBorder)

            HStack {
                summaryItem(label: "누적 차단", value: "\(stats.totalCount)회")
                Spacer()
                summaryItem(
                    label: "총 아낀 시간",
                    value: StatsLogic.formatSavedDuration(minutes: stats.totalSavedMinutes)
                )
                Spacer()
                summaryItem(label: "연속 방어", value: "\(stats.activeDaysStreak)일")
            }
        }
        .padding(18)
        .background(cardColor)
        .overlay(RoundedRectangle(cornerRadius: 22).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 22))
    }

    private var platformTogglesCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Safari 차단 대상")
                .font(.headline)

            Toggle(isOn: Binding(
                get: { viewModel.settings.blockYouTubeShorts },
                set: { viewModel.toggleYouTube($0) }
            )) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("YouTube 쇼츠").font(.subheadline.weight(.semibold))
                    Text("모바일·데스크톱 /shorts/ 차단").font(.caption).foregroundStyle(.secondary)
                }
            }
            .tint(ytRose)

            Divider().overlay(cardBorder)

            Toggle(isOn: Binding(
                get: { viewModel.settings.blockInstagramReels },
                set: { viewModel.toggleInstagram($0) }
            )) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Instagram 릴스").font(.subheadline.weight(.semibold))
                    Text("/reels/, /reel/ 차단 · DM/스토리 유지").font(.caption).foregroundStyle(.secondary)
                }
            }
            .tint(igViolet)

            Divider().overlay(cardBorder)

            Toggle(isOn: Binding(
                get: { viewModel.settings.hideFeedUi },
                set: { viewModel.toggleHideFeedUI($0) }
            )) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("피드·하단 탭 UI 숨기기").font(.subheadline.weight(.semibold))
                    Text("쇼츠 선반과 릴스 탭 버튼 숨김").font(.caption).foregroundStyle(.secondary)
                }
            }
            .tint(emerald)
        }
        .padding(16)
        .background(cardColor)
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private var screenTimeCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "hourglass.badge.plus")
                    .foregroundStyle(emerald)
                Text("기본 앱 차단 (Screen Time)")
                    .font(.headline)
            }
            Text("iOS는 다른 앱 내부 탭을 읽을 수 없어, 기본 YouTube·Instagram 앱은 Family Controls 쉴드로 보호합니다.")
                .font(.caption)
                .foregroundStyle(.secondary)

            if viewModel.screenTimeAuthState == .approved {
                HStack(spacing: 10) {
                    Button("보호할 앱 선택") {
                        viewModel.showFamilyActivityPicker = true
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(emerald)

                    if viewModel.isShieldActive {
                        Button("쉴드 해제", role: .destructive) {
                            viewModel.clearNativeAppShield()
                        }
                        .buttonStyle(.bordered)
                    }
                }
            } else {
                Button {
                    Task { await viewModel.requestScreenTimeAuthorization() }
                } label: {
                    Text("Screen Time 권한 연결")
                        .font(.subheadline.bold())
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(emerald.opacity(0.18))
                        .foregroundStyle(emerald)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                }
            }
        }
        .padding(16)
        .background(cardColor)
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private var shortcutsCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "arrow.triangle.branch")
                    .foregroundStyle(igViolet)
                Text("단축어 자동화 연동")
                    .font(.headline)
            }
            Text("기본 앱 실행 시 reelsban://intercept?app=instagram 또는 youtube 로 연결하면 방어 횟수를 합산하고 클린 Safari로 이동합니다.")
                .font(.caption)
                .foregroundStyle(.secondary)

            Button {
                showShortcutsGuide = true
            } label: {
                Text("단축어 자동화 설정 가이드")
                    .font(.subheadline.weight(.semibold))
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 9)
                    .background(cardBorder.opacity(0.55))
                    .clipShape(RoundedRectangle(cornerRadius: 12))
            }
        }
        .padding(16)
        .background(cardColor)
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private var weeklyChartCard: some View {
        let days = viewModel.stats.last7Days
        let maxTotal = max(days.map(\.totalCount).max() ?? 0, 1)

        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("최근 7일 차단 추이").font(.headline)
                Spacer()
                legendDot("쇼츠", color: ytRose)
                legendDot("릴스", color: igViolet)
            }

            HStack(alignment: .bottom, spacing: 8) {
                ForEach(days) { day in
                    let barHeight = day.totalCount == 0
                        ? CGFloat(6)
                        : max(CGFloat(12), CGFloat(day.totalCount) / CGFloat(maxTotal) * 90)
                    let ytHeight = day.totalCount == 0
                        ? CGFloat(0)
                        : barHeight * CGFloat(day.youtubeCount) / CGFloat(day.totalCount)
                    let igHeight = barHeight - ytHeight

                    VStack(spacing: 4) {
                        Text(day.totalCount > 0 ? "\(day.totalCount)" : "")
                            .font(.caption2.bold())
                            .foregroundStyle(.secondary)
                            .frame(height: 14)

                        VStack(spacing: 0) {
                            if day.totalCount == 0 {
                                RoundedRectangle(cornerRadius: 3)
                                    .fill(cardBorder)
                                    .frame(width: 22, height: 6)
                            } else {
                                if igHeight > 0 {
                                    Rectangle().fill(igViolet).frame(width: 22, height: igHeight)
                                }
                                if ytHeight > 0 {
                                    Rectangle().fill(ytRose).frame(width: 22, height: ytHeight)
                                }
                            }
                        }
                        .clipShape(RoundedRectangle(cornerRadius: 5))
                        .frame(height: 92, alignment: .bottom)

                        Text(shortDayLabel(day.dateIso))
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .padding(16)
        .background(cardColor)
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private var preferencesCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("설정").font(.headline)

            Toggle("차단 시 알림 토스트 표시", isOn: Binding(
                get: { viewModel.settings.showToastFeedback },
                set: { viewModel.toggleToastFeedback($0) }
            ))
            .tint(emerald)

            Divider().overlay(cardBorder)

            VStack(alignment: .leading, spacing: 8) {
                Text("1회 차단당 아낀 시간 기준")
                    .font(.subheadline.weight(.semibold))
                HStack(spacing: 8) {
                    ForEach(savedMinuteOptions, id: \.self) { minutes in
                        let selected = viewModel.settings.minutesSavedPerBlock == minutes
                        Button {
                            viewModel.selectMinutesSaved(minutes)
                        } label: {
                            Text("\(minutes)분")
                                .font(.caption.bold())
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .background(selected ? emerald.opacity(0.22) : bgColor)
                                .foregroundStyle(selected ? emerald : .secondary)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 10)
                                        .stroke(selected ? emerald : cardBorder, lineWidth: 1)
                                )
                                .clipShape(RoundedRectangle(cornerRadius: 10))
                        }
                    }
                }
            }

            Divider().overlay(cardBorder)

            Button(role: .destructive) {
                showResetAlert = true
            } label: {
                Label("통계 초기화", systemImage: "trash")
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
            }
            .buttonStyle(.bordered)
        }
        .padding(16)
        .background(cardColor)
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private var recentEventsCard: some View {
        let events = Array(viewModel.stats.recentEvents.prefix(10))
        return VStack(alignment: .leading, spacing: 10) {
            Text("최근 차단 기록").font(.headline)

            if events.isEmpty {
                Text("아직 차단 기록이 없습니다.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } else {
                ForEach(Array(events.enumerated()), id: \.element.id) { index, event in
                    let accent = event.platform == .youtubeShorts ? ytRose : igViolet
                    VStack(alignment: .leading, spacing: 4) {
                        HStack(spacing: 8) {
                            Text("\(event.platform.displayName) \(event.platform.featureName)")
                                .font(.caption2.bold())
                                .padding(.horizontal, 7)
                                .padding(.vertical, 3)
                                .background(accent.opacity(0.16))
                                .foregroundStyle(accent)
                                .clipShape(RoundedRectangle(cornerRadius: 6))
                            Text(formattedTimestamp(event.timestampMillis))
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                        }
                        Text(event.reason)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                    if index < events.count - 1 {
                        Divider().overlay(cardBorder)
                    }
                }
            }
        }
        .padding(16)
        .background(cardColor)
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private func platformPill(label: String, count: String, color: Color) -> some View {
        HStack {
            Circle().fill(color).frame(width: 8, height: 8)
            Text(label).font(.caption.weight(.semibold)).lineLimit(1)
            Spacer()
            Text(count).font(.caption.bold()).foregroundStyle(color)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 9)
        .background(color.opacity(0.12))
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }

    private func summaryItem(label: String, value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.subheadline.bold())
        }
    }

    private func legendDot(_ text: String, color: Color) -> some View {
        HStack(spacing: 4) {
            Circle().fill(color).frame(width: 7, height: 7)
            Text(text).font(.caption2).foregroundStyle(.secondary)
        }
    }

    private func shortDayLabel(_ dateIso: String) -> String {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        guard let date = formatter.date(from: dateIso) else { return "?" }
        let weekday = Calendar.current.component(.weekday, from: date)
        let labels = ["일", "월", "화", "수", "목", "금", "토"]
        return labels[max(0, min(6, weekday - 1))]
    }

    private func formattedTimestamp(_ millis: Int64) -> String {
        let formatter = DateFormatter()
        formatter.dateFormat = "MM/dd HH:mm"
        return formatter.string(from: Date(timeIntervalSince1970: Double(millis) / 1000.0))
    }
}
