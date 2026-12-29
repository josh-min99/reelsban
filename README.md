# 릴스금지 (ReelsBan)

YouTube 쇼츠와 Instagram 릴스만 정밀 차단하는 오픈소스 도구입니다.  
일반 YouTube 영상, Instagram 피드·DM·스토리는 그대로 사용할 수 있습니다.

## 바로 다운로드 & 설치 가이드

**[https://josh-min99.github.io/reelsban/](https://josh-min99.github.io/reelsban/)**

위 링크를 열면 접속한 기기(Android / iPhone / PC)를 자동으로 감지해 맞는 다운로드 버튼과 설치 방법을 안내합니다.

### 직접 다운로드 (v1.0.0)
| 플랫폼 | 파일 | 크기 | SHA-256 |
| --- | --- | --- | --- |
| **Android (8.0+)** | [ReelsBan-v1.0.0-android.apk](https://github.com/josh-min99/reelsban/releases/download/v1.0.0/ReelsBan-v1.0.0-android.apk) | 1.11 MB | `b017db282d3108cdf2b524d7db141bfc4c47bf4222f2bfbb3a3506bc44ffc37a` |
| **iPhone (Safari)** | [reelsban-ios-safari.user.js](https://github.com/josh-min99/reelsban/releases/download/v1.0.0/reelsban-ios-safari.user.js) | 16.1 KB | `8e5cd9ca49baefcf40ffdd427def9bb5f1af6f5a6fd21c7efa85b65963fb989f` |
| **PC (Chrome/Edge)** | [ReelsBan-v1.0.0-pc-chrome.zip](https://github.com/josh-min99/reelsban/releases/download/v1.0.0/ReelsBan-v1.0.0-pc-chrome.zip) | 20.7 KB | `eb7a9f7b9e20697534143a82bdbeddae53e61f2ed4b69b048b4e6a0dc4c78654` |

## 플랫폼별 구성
- **`app/` — Android 네이티브 앱 (Kotlin + Jetpack Compose + AccessibilityService)**
  - 팝업 뷰(창 열기)·분할 화면·모바일 브라우저 우회 차단
  - 삼성·샤오미/Redmi/POCO·OPPO/OnePlus/Realme·Vivo/iQOO·Huawei/Honor·Pixel 제조사별 백그라운드 유지 가이드
  - R8 경량화·정식 서명된 1.11 MB Release APK
- **`ios-free-kit/` — iPhone 무료 공유용 Safari 스크립트 & 단축어 안내**
  - App Store·유료 개발자 계정 없이 무료 `Userscripts` 앱과 단축어 자동화로 사용
  - 모바일/데스크톱 YouTube·Instagram SPA 이동 감지 및 `/direct/`(DM)·`/stories/`(스토리) 보호
- **`ios/` — iPhone 네이티브 XcodeGen 프로젝트 (SwiftUI + Safari Web Extension + Screen Time)**
  - Apple 정책상 iOS는 타 앱 내부 탭 감지가 불가능해 Safari 확장 + Family Controls 쉴드 + `reelsban://` 단축어 딥링크 구조로 구성
  - macOS 또는 `.github/workflows/ios-build.yml`에서 XcodeGen으로 빌드
- **`pc-extension/` — PC Chrome / Edge Manifest V3 확장 프로그램**
  - Zero-flicker UI 숨김 및 `/shorts/`, `/reels/`, `/reel/` 즉시 리다이렉트

## 개인정보 보호
- **100% 기기 내부 동작**: 외부 서버 전송, 계정 로그인, 광고, 추적 SDK가 전혀 없습니다.
- Android 접근성 서비스는 YouTube·Instagram·지원 브라우저의 숏폼 진입 여부만 확인합니다.

## 테스트 실행
- Android 단위 + 멀티 기종 + Robolectric(API 26/30/34): `./gradlew.bat testDebugUnitTest assembleRelease` (59 tests)
- iOS 무료 스크립트 & Safari 확장: `node --test ios-free-kit/tests/ios-safari-blocker.test.mjs` (4 tests)
- PC 확장: `node --test pc-extension/tests/unit/*.test.mjs pc-extension/tests/system/*.test.mjs` (14 tests)
