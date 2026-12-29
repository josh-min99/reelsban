# 릴스금지 (ReelsBan) — Native iOS Project (XcodeGen)

Apple 정책상 iOS에서는 다른 앱의 내부 탭(YouTube 쇼츠 탭, Instagram 릴스 탭)을 읽는 접근성 서비스가 허용되지 않습니다.  
이 프로젝트는 iOS에서 허용되는 가장 강력한 3중 구조를 통합한 SwiftUI 앱입니다.

1. **Safari Web Extension (`ReelsBanSafariExtension`)**  
   모바일·데스크톱 Safari에서 쇼츠·릴스 UI를 숨기고 URL/SPA 이동 시 즉시 홈으로 되돌립니다. DM(`/direct/`), 스토리(`/stories/`), 일반 영상은 보존합니다.
2. **Screen Time / Family Controls (`ReelsBanShieldConfiguration`, `ReelsBanDeviceActivityMonitor`)**  
   네이티브 YouTube·Instagram 앱 자체에 쉴드(잠금 오버레이)를 적용하거나 일정 시간 제한을 관리합니다.  
   *(주의: `com.apple.developer.family-controls` 권한은 Apple 개발자 포털에서 별도 승인/프로비저닝이 필요합니다.)*
3. **단축어(Shortcuts) 딥링크 연동 (`reelsban://intercept?app=youtube|instagram`)**  
   사용자가 기본 앱을 열 때 `릴스금지`가 열리며 방어 횟수를 기록하고 "클린 Safari로 열기" 옵션을 제공합니다.

## 타겟 구성
- `ReelsBan` (`com.reelsban.ios`): 메인 SwiftUI 대시보드 앱
- `ReelsBanSafariExtension` (`com.reelsban.ios.safari-extension`): Safari 웹 확장 (App Group 동기화)
- `ReelsBanShieldConfiguration` (`com.reelsban.ios.shield-config`): Screen Time 쉴드 화면 커스터마이즈
- `ReelsBanDeviceActivityMonitor` (`com.reelsban.ios.device-activity`): Screen Time 활동 모니터 확장
- `ReelsBanTests` (`com.reelsban.ios.tests`): `ShortFormURLMatcher`·`StatsLogic`·`SharedDefaults` 단위 테스트

## macOS에서 빌드 & 테스트하는 방법
```bash
brew install xcodegen
cd ios
xcodegen generate
open ReelsBan.xcodeproj
```
또는 시뮬레이터 명령줄 테스트:
```bash
xcodebuild test \
  -project ReelsBan.xcodeproj \
  -scheme ReelsBan \
  -destination 'platform=iOS Simulator,name=iPhone 16' \
  CODE_SIGNING_ALLOWED=NO
```

## GitHub Actions CI
저장소 루트의 [ios-build.yml](../.github/workflows/ios-build.yml)가 `macos-15` 러너에서 XcodeGen 프로젝트 생성 및 `xcodebuild test`를 자동 실행합니다.

## 유료 계정 없이 바로 공유하려면?
macOS / Apple Developer($99/년) / TestFlight 없이 지인에게 무료로 공유하려면 루트의 **`ios-free-kit/`** (`dist/릴스금지-iOS-Safari.user.js`, `dist/아이폰-설치가이드.html`)를 사용하세요.
