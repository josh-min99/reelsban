# 릴스금지 (ReelsBan)

YouTube 쇼츠와 Instagram 릴스만 정밀 차단하고, **유튜브 일일 시청시간 제한**까지 제공하는 오픈소스 도구입니다.  
일반 YouTube 영상, Instagram 피드·DM·스토리는 그대로 사용할 수 있습니다.

## 바로 다운로드 & 설치 가이드

**[https://josh-min99.github.io/reelsban/](https://josh-min99.github.io/reelsban/)**

위 링크를 열면 접속한 기기(Android 폰·태블릿 / PC)에 맞춰 다운로드 버튼과 설치 방법을 안내합니다.  
*(iPhone/iOS 버전은 품질 보완을 위해 현재 공개 다운로드에서 제외되어 있습니다.)*

### 직접 다운로드 (v1.1.0)
| 플랫폼 | 파일 | 크기 | SHA-256 |
| --- | --- | --- | --- |
| **Android (8.0+ 폰·태블릿)** | [ReelsBan-v1.1.0-android.apk](https://github.com/josh-min99/reelsban/releases/download/v1.1.0/ReelsBan-v1.1.0-android.apk) | 1.13 MB | `21876181e968d602f55ea81de8fa66cc496ab5e7ef061e198a474246d36b9000` |
| **PC (Chrome/Edge)** | [ReelsBan-v1.1.0-pc-chrome.zip](https://github.com/josh-min99/reelsban/releases/download/v1.1.0/ReelsBan-v1.1.0-pc-chrome.zip) | 23.1 KB | `2852bdb13d760666ade5e0da7b2ab4b587fb3f4d19ecca4c4fd39fed86ca10bd` |

## 플랫폼별 구성
- **`app/` — Android 네이티브 앱 (Kotlin + Jetpack Compose + AccessibilityService)**
  - 팝업 뷰(창 열기)·분할 화면·삼성 DeX·모바일 브라우저 우회 차단
  - **YouTube 일일 시청시간 제한** (5~480분 설정, 5분 전 알림, 도달 시 자동 홈 복귀·오버레이, 자정 초기화)
  - 갤럭시 탭 S7 등 태블릿 가로/세로 반응형 너비 제한(`DashboardScreen`, `BlockedOverlayActivity`, `SystemBlockOverlayController`)
  - 삼성·샤오미/Redmi/POCO·OPPO/OnePlus/Realme·Vivo/iQOO·Huawei/Honor·Pixel 제조사별 백그라운드 유지 가이드
  - R8 경량화·정식 서명된 1.13 MB Release APK
- **`pc-extension/` — PC Chrome / Edge Manifest V3 확장 프로그램**
  - Zero-flicker UI 숨김 및 `/shorts/`, `/reels/`, `/reel/` 즉시 리다이렉트
  - **YouTube 일일 시청시간 제한** (멀티 탭 중복 집계 방지, 도달 시 영상 일시정지 + 오버레이)
- **`ios/` · `ios-free-kit/`**: 추후 품질 개선을 위한 실험 소스(공개 다운로드 제외)

## 개인정보 보호
- **100% 기기 내부 동작**: 외부 서버 전송, 계정 로그인, 광고, 추적 SDK가 전혀 없습니다.
- Android 접근성 서비스는 YouTube·Instagram·지원 브라우저의 숏폼 진입 여부와 YouTube 시청시간만 확인합니다.

## 테스트 실행
- Android 단위 + 멀티 기종 + 태블릿(Tab S7) + Robolectric(API 26/30/34): `./gradlew.bat testDebugUnitTest assembleRelease` (69 tests)
- PC 확장: `node --test pc-extension/tests/unit/*.test.mjs pc-extension/tests/system/*.test.mjs` (16 tests)
