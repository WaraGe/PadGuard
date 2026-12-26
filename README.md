# PadGuard

한국어 | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[최신 배포 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [변경 이력](CHANGELOG.md) · [v0.1.3 릴리스 노트](docs/releases/v0.1.3.md)

> **`v0.1.3` ADB 명령 복사 성공 안내 · SafePrefs 전수 정리 · 링크된 updates 디렉터리/고아 `.part` · HTML 경계 재검증** — ① ADB 명령 복사가 성공하면 버튼이 **`✓ 복사됨`**(`copy_done_label`)으로 바뀌고(`copyFromButton`, `COPY_FEEDBACK_MS` 1800 ms), 실패하면 `copy_failed_toast`로 솔직하게 안내합니다, ② 모든 `SharedPreferences` 타입 읽기를 **`SafePrefs`** 한 곳으로 모았고, ③ `AppUpdater`가 멈춘 응답 스트림(`MAX_ZERO_READS` 64, `response stalled`/`download stalled`), 심볼릭 링크된 `updates` 디렉터리(`updatesDirSafe`, `unsafe updates dir`, `UpdateFileProvider`), 6시간 경계의 고아 `.part`(`ORPHAN_PART_MAX_AGE_MS`, `pruneOrphanParts`, `isOrphanPartStale`)를 막고, ④ HTML5 `--!>`·빈 주석·CDATA·DOCTYPE 내부 서브셋 경계를 모든 청크 경계에서 재검증했으며, `RootRunner` 실행 예외 경계와 셸 출력 한 줄 정리(`oneLine`, `MAX_DETAIL_CHARS` 240)를 추가했습니다.

## v0.1.3 변경점

- **ADB 명령 복사 성공 안내 (`copy_done_label`, `copy_failed_toast`, `copyFromButton`, `copyButton`, `COPY_FEEDBACK_MS`)**: `copyText`가 클립보드 쓰기 성공 여부를 돌려주어 실제로 복사된 경우에만 성공 토스트를 보여 줍니다. 성공하면 버튼 글자가 **`✓ 복사됨`**으로 바뀌어 1800 ms 동안 유지된 뒤 원래 라벨로 돌아오고, 실패하면 버튼은 그대로 두고 `copy_failed_toast`("상자를 길게 눌러 직접 복사해요")로 안내합니다. [보호 · 타일] `ADB / ROOT` 카드의 복사 버튼 6개, 권한 안내 다이얼로그, `COLOROS TIPS`의 빠른 동결 명령, [알림 점검]의 배터리 최적화 제외/되돌리기 명령 복사에 적용했습니다.
- **`SafePrefs` 전수 점검**: 새 `SafePrefs`(`bool`·`integer`·`number`·`text`)가 null 안전 + 타입 불일치(`ClassCastException`) 기본값으로 모든 타입 읽기를 담당합니다. `MainActivity`·`PhantomGuard`·`TrackingStore`·`ThemePreference`·`GlassDock`·`LiquidGlassDrawable`·`Views.disclosure`의 직접 호출을 정리해 `SafePrefs.java` 밖의 `SharedPreferences.getString/getInt/getLong/getBoolean` 직접 호출은 **0건**입니다(`TrackerTest.v013Audit`이 소스 전수 스캔으로 고정).
- **`AppUpdater` — HTML 경계 재검증 · 멈춘 스트림 · 링크된 `updates` 디렉터리 · 고아 `.part` 6시간 경계**: `--!>`·빈 주석(`<!-->`·`<!--->`)·CDATA(`]]]>`)·DOCTYPE 내부 서브셋·HTML5 중첩 주석 오류 경로를 섞은 페이지를 모든 청크 경계에서 재검증했습니다. `MAX_ZERO_READS`(64) 넘게 0바이트를 돌려주는 스트림은 `response stalled`/`download stalled`로 거부하고, `updatesDirSafe`가 심볼릭 링크된 `cache/updates`를 `downloadToFile`(`unsafe updates dir`)·`pruneUpdateDownloads`·`pruneOrphanParts`·`UpdateFileProvider.resolveApk`·`MainActivity`(`loadUpdateState`, `startUpdate`, `beginInstall`의 `InstallCheck.CORRUPT`)에서 거부합니다. `ORPHAN_PART_MAX_AGE_MS`(6시간)를 **정확히 초과**한 `PadGuard-*.apk.part`만 `pruneOrphanParts`/`isOrphanPartStale`이 정리하며, 정확히 6시간·방금 쓴 파일·무관한 `*.part`·완성 APK·실제 하위 디렉터리는 보존합니다.
- **`RootRunner` · `PhantomProcess` · 타일 · 패키지명**: `RootRunner.exec`이 시작·stdin·드레인·`waitFor`·`exitValue`·`killHard`의 `RuntimeException`을 모두 `Result`로 보고하고, `PhantomProcess.oneLine`(`MAX_DETAIL_CHARS` 240)이 셸 출력의 제어문자·공백을 공백 하나로 접고 240자 초과 시 뒤쪽 239자를 `…`와 함께 남깁니다(`failureDetail`, `classify`의 거부 사유). `TrackerApps.MAX_PACKAGE_CHARS`(255)와 `SettingsJumps.MAX_COMPONENT_CHARS`(255)·제어문자 거부, 타일 3×2 부제/상태 매핑·`updateTile`·`onClick`·`redrawAfterChange` 계약을 `v013Audit`으로 재고정했습니다.
- **검증**: `sh tests/run-tests.sh` ALL TESTS PASSED — 17,941체크 (문자열 394키). 릴리스 노트: [docs/releases/v0.1.3.md](docs/releases/v0.1.3.md)

## 무엇을 해 주나요?

### 1) 자식 프로세스 제한 — 빠른 설정 타일 + 원탭 전환

iDroid처럼 자식 프로세스를 수백 개 띄우는 앱을 쓸 때만 Android의 32개 제한을 풀고, 평소엔 다시 켜 둘 수 있게 **상단 빠른 설정 패널의 타일**로 바로 껐다 켭니다.

| 타일 표시 | 뜻 |
|---|---|
| **제한 해제됨** (활성) | `settings_enable_monitor_phantom_procs = 0` 또는 `max_phantom_processes` 무제한 |
| **제한 켜짐** (비활성) | Android 기본값(앱당 자식 프로세스 32개 제한)이 켜져 있음 |
| **권한 필요** (비활성) | PadGuard가 아직 값을 바꿀 권한(ADB 또는 Root)을 못 받은 상태 |

- **읽는 값 (솔직하게)**
  - `Settings.Global` `settings_enable_monitor_phantom_procs` — Android 12L+ 개발자 옵션의 "자식 프로세스 제한 해제" 스위치가 쓰는 값 그대로입니다. (`0` = 해제, `1` 또는 미설정 = 제한)
  - `DeviceConfig` `activity_manager max_phantom_processes` — AOSP 기본 32, 무제한은 `2147483647`. 일부 중국롬은 위 설정 값이 `null`이고 이 값만 씁니다. 이 값 읽기/쓰기는 shell(ADB) 또는 `su`가 필요합니다.
  - 둘 중 하나라도 해제면 "제한 해제됨"으로 판정하고, 읽을 수 없는 값은 지어내지 않고 "확인 필요"로 표시합니다.
- **바꾸는 방법 (3단계, 거짓 없음)**
  1. **`WRITE_SECURE_SETTINGS`가 있으면** → `Settings.Global.putInt()`로 즉시 쓰고 **다시 읽어서 확인**합니다. 루트 불필요.
  2. **없고 `su`(임시 루팅)가 되면** → `settings put global settings_enable_monitor_phantom_procs <0|1>` + `device_config put/delete activity_manager max_phantom_processes`를 8초 타임아웃으로 실행하고 다시 읽어 확인합니다. 거부·타임아웃·실행 실패는 각각 다른 안내로 알려 줍니다.
  3. **둘 다 없으면** → 아무것도 바꾸지 않고 "권한 필요 (ADB 또는 Root)" 안내와 **1탭 복사 ADB 명령**을 보여 줍니다. 타일을 누르면 같은 안내를 여는 앱 화면이 열립니다.
- 같은 상태·같은 전환을 앱의 **[보호 · 타일]** 탭에서도 그대로 할 수 있고, 상태가 바뀌면 `TileService.requestListeningState()`로 타일을 즉시 새로 읽게 합니다.
- `su`는 항상 백그라운드 스레드에서 실행하며 UI 스레드를 붙잡지 않습니다.

### 2) 중국롬 "알림 안 죽게 지키기" 원탭 점검기

지켜 볼 앱만 모아 두고(설치된 기본 추천: 카카오톡 `com.kakao.talk`, 배달의민족 `com.sampleapp`, Gmail `com.google.android.gm`, PadCTS `dev.warage.padcts`, NextStop `dev.warage.nextstop`, PadLink `dev.warage.padlink`, iDroid 패널 `dev.idroid.panel`), **앱 이름·패키지로 검색해 아무 앱이나 추가**할 수 있습니다. 쌓인 목록도 카드 안 검색 입력(`notify_list_search_hint`)으로 이름·패키지명 부분 일치 필터링하고, 배터리 최적화 제외 블록의 **제외 필요 / 완료** 배지(`notify_whitelist_badge_pill`)로 남은 일을 바로 봅니다.

| 항목 | PadGuard가 하는 일 |
|---|---|
| 배터리 최적화 제외 | `PowerManager.isIgnoringBatteryOptimizations(pkg)` — **실제 값**을 읽어 "제외됨 / 제한 있음" 표시 |
| 배터리 최적화 제외 일괄 ADB | 제외가 필요한 설치된 추적 앱마다 `adb shell dumpsys deviceidle whitelist +<pkg>` 한 줄을 복사 블록으로 제공하고, 이미 제외된 앱은 (-) 되돌리기 명령으로 전환해 복사(`BatteryWhitelist`, 복사 전용 — 자동 실행 없음) |
| 알림 상태 | `AppOpsManager.checkOpNoThrow("android:post_notification")` — 허용 / 차단 / **확인 필요**(읽을 수 없을 때) |
| 배터리 설정 | `IGNORE_BATTERY_OPTIMIZATION_SETTINGS` 목록 열기 → 실패 시 앱 정보 |
| 자동 시작 | ColorOS/OPlus 내부 화면 후보 10개를 최신 패키지부터 시도 → 모두 실패하면 앱 정보로 이동(안내 토스트) |
| 알림 설정 | `APP_NOTIFICATION_SETTINGS` (패키지·UID extras) → 실패 시 앱 정보 |
| 앱 정보 | `APPLICATION_DETAILS_SETTINGS` (`package:` URI) |
| 최근 앱 잠금 | 상태를 읽을 수 없으므로 **"수동 확인" 팁**으로만 안내 |
| 빠른 동결 (`com.oplus.athena`) | su가 있을 때 `pm list packages -d/-e`만 읽어 **활성 / 비활성화됨 / 미확인** (명령은 수동 복사) |

- **지어내지 않습니다.** ColorOS의 자동 시작·최근 앱 잠금 상태는 일반 앱이 읽을 수 없어서 "바로가기 / 수동 확인"으로만 표시합니다. 빠른 동결(`com.oplus.athena`)은 su가 있을 때 패키지 목록만 읽어 비활성화 여부만 보여 줍니다.
- **빠른 동결 상태(읽기 전용)**: `COLOROS TIPS` 카드가 su가 있을 때 `pm list packages -d/-e com.oplus.athena`만 읽어 **활성 / 비활성화됨 / 미확인** pill을 보여줍니다. 상태를 자동으로 바꾸지 않으며, 끄기/되돌리기 명령은 복사 버튼으로만 제공합니다.
- ColorOS **최근 앱 잠금(자물쇠)** 방법과 **빠른 동결(`com.oplus.athena`)** 명령(끄기/되돌리기)을 복사용으로 제공합니다. PadGuard는 이 명령을 **자동으로 실행하지 않습니다**.

### 3) PadFont·PadCTS와 같은 앱 틀

- **배경**: 순수 뉴트럴 단색만 — 라이트 `#F5F6F8`, 다크 `#0E1014` (색깔 그라데이션·광원 오브 없음).
- **하단 도크**: 3탭 리퀴드 글래스 캡슐 — **보호 · 타일** / **알림 점검** / **설정 · 가이드**.
- **투명도 슬라이더 2개 분리**: 하단 바(`dock_glass_pct`, 기본 35%)와 카드(`card_glass_pct`, 기본 20%) — 100%에서 진짜 맑은 유리. **모든 다이얼로그/팝업은 슬라이더와 무관하게 불투명 고정(`DIALOG_PERCENT = 0`)**.
- **테마**: 자동(시스템) / 라이트 / 다크.
- **앱 아이콘 5종** (`activity-alias` 전환, 앱 안 상단 로고 즉시 연동):
  1. **클래식 가드** — 짙은 타일 + 흰 방패 테두리 + 파란 번개
  2. **모노 다크** — 검정 타일 + 흰 방패 + 토글
  3. **미니멀 화이트** — 밝은 타일 + 짙은 방패 테두리 + 파란 토글
  4. **퀵 타일** — 파란 타일 + 흰 토글 스위치
  5. **알림 가드** — 앰버 타일 + 흰 종 + 작은 방패 배지
- **앱 내 업데이트**: 실행 시 팝업 ON/OFF, 일일 자동 확인, 수동 확인, GitHub Releases(`WaraGe/PadGuard`)의 APK + `.sha256` SHA-256 검증, API 403 속도 제한 시 `github.com/…/releases/latest` 302 리다이렉트 폴백, 설치 전 서명키·버전 호환 검사.
- **언어 6개**: 한국어 · English · 中文 · 日本語 · Русский · ไทย (그 외 기기 언어는 English).
- **섹션 분리**: 탭마다 카드가 한 가지 일만 맡고, 카드마다 고유 섹션 머리글(예: `PHANTOM PROCESS`, `ONE-TAP`, `ADB / ROOT`, `QUICK SETTINGS`, `NOTIFICATION GUARD`, `ADD APP`, `COLOROS TIPS`, `THEME`, `LIQUID GLASS · DOCK / CARD`, `LANGUAGE`, `APP ICON`, `UPDATE`, `GUIDE`)이 붙습니다. 버튼·행 터치 영역은 48dp 이상입니다.

## 설치하고 쓰는 방법

1. [최신 릴리스](https://github.com/WaraGe/PadGuard/releases/latest)에서 `PadGuard-0.1.3.apk`를 받아 설치합니다. `.sha256`으로 무결성을 확인할 수 있습니다.
2. 앱을 열고 **[보호 · 타일]** 탭에서 원하는 방법 하나를 고릅니다.
   - **ADB 권한 (루트 불필요, 1회)**
     ```bash
     adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS
     ```
     또는 PC 없이 임시 루팅(Shark-en v2.6.1 + KernelSU v3.3.1)이 켜져 있으면 KernelSU에서 PadGuard의 `su` 요청을 허용합니다.
   - **ADB로 직접 켜고 끄기** (PadGuard 권한 없이도 됨)
     ```bash
     # 해제
     adb shell settings put global settings_enable_monitor_phantom_procs 0
     # 제한
     adb shell settings put global settings_enable_monitor_phantom_procs 1
     ```
3. **빠른 설정 타일 추가**: 알림 패널을 내려 편집(연필) → **PadGuard 자식 프로세스 제한** 타일을 길게 눌러 위로 끌어다 놓습니다. 이제 패널에서 바로 켜고 끕니다.
4. **[알림 점검]** 탭에서 앱을 검색해 추가하고 **[배터리 설정] · [자동 시작] · [알림 설정]** 버튼으로 해당 화면을 열어 허용합니다. PC ADB로 한 번에 배터리 최적화 제외를 걸려면 목록 아래 **[N개 ADB 명령 복사]** 블록을 붙여넣어 실행하세요(Doze 화이트리스트 — `adb shell dumpsys deviceidle whitelist +<pkg>`).

> 임시 루팅은 완전 재부팅하면 풀립니다. PadGuard는 `su`가 있을 때만 `su` 경로를 쓰고, 없으면 ADB 권한 경로나 안내로 동작합니다.

## 권한 (정확히 3개)

| 권한 | 쓰는 곳 |
|---|---|
| `INTERNET` | 앱 내 업데이트 확인·다운로드 (공식 GitHub Releases만) |
| `REQUEST_INSTALL_PACKAGES` | 다운로드한 업데이트 APK의 시스템 설치 화면 열기 |
| `WRITE_SECURE_SETTINGS` | (ADB로 한 번 허용, 선택) 루트 없이 `settings_enable_monitor_phantom_procs` 값을 바꿀 때만 사용. 허용하지 않으면 임시 루팅(`su`)으로 동작 |

- 추가 권한 없음: `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, 접근성, 저장소 권한 모두 없습니다.
- 앱 목록은 Android 11+ 패키지 가시성에 따라 **런처 아이콘이 있는 앱**과 아래 `<queries>`에 명시한 패키지만 조회합니다: `com.kakao.talk`, `com.sampleapp`, `com.google.android.gm`, `dev.warage.padcts`, `dev.warage.nextstop`, `dev.warage.padlink`, `dev.idroid.panel`, 그리고 자동 시작 화면 후보 패키지(`com.oplus.battery`, `com.oplus.safecenter`, `com.coloros.safecenter`, `com.oppo.safe`, `com.oneplus.security`, `com.coloros.oppoguardelf`).

## 솔직한 한계 (아직 검증하지 못한 것)

- **실기기(OPD2515 · ColorOS 17)에서의 실행 검증은 아직 전입니다.** 이번 빌드 환경에는 에뮬레이터 가속(KVM)도, 연결된 태블릿도 없어서 UI 실행·터치·타일 표시·`su`/ADB 토글의 실동작을 직접 확인하지 못했습니다.
- ColorOS 17의 **빠른 설정 타일 렌더링**(라벨/보조 제목/활성·비활성 상태)과 타일에서의 `su` 전환은 실기기 확인이 남아 있습니다.
- **ColorOS 자동 시작 화면 후보**는 PadCTS v1.2에서 쓰던 목록과 같은 패턴이며, OPD2515에서 어느 후보가 실제로 열리는지는 실기기 확인이 필요합니다(못 찾으면 앱 정보로 폴백).
- 자동 시작·최근 앱 잠금의 **상태는 읽지 못합니다**(읽을 수 있게 되기 전까지는 "바로가기 / 수동 확인"으로만 표시). 빠른 동결은 su가 있을 때만 `pm list packages`로 비활성화 여부를 읽습니다.
- 알림 상태는 `post_notification` 앱옵으로 읽고, 읽을 수 없는 모드는 "확인 필요"로 표시합니다.
- ColorOS 17에서 `pm list packages -d/-e com.oplus.athena`의 실제 출력, 패널을 열 때의 타일 su 재프로브(`refreshFromSuIfStale`), 360dp 좁은 창의 2줄 아이콘 이름·새 필터/백업 UI, 손상 APK·`REQUEST_INSTALL_PACKAGES` 왕복의 실기기 동작은 아직 확인 전입니다.
- `boot_count`가 ColorOS 17에서 재부팅마다 증가하는지, `device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests`의 실제 출력과 `set_sync_disabled_for_tests persistent`의 재부팅 유지, `dumpsys activity settings | grep max_phantom_processes`의 ColorOS 17 출력 형식, [전부 재점검] 스피너·`onResume` 동작, 타일 `onTileAdded`·더블탭 게이트, 자동 테마 전환 중 recreate 지연은 실기기 확인이 남아 있습니다.

- v0.0.5도 실기기에서는 아직 확인 전입니다: ColorOS 17이 `adb shell dumpsys deviceidle whitelist +<pkg>` 항목을 재부팅·앱 업데이트 후에도 유지하는지, 실제 DeviceConfig 재정의가 있을 때 ADB 전용/su 토글의 판정 검증, `CACHE_EPOCH`의 타일 프로브 vs 탭 경합, 360dp에서 새 배터리 화이트리스트 블록·상세 백업 사유 UI의 모양.
- v0.0.6도 실기기에서는 아직 확인 전입니다: 되돌리기(-) 명령이 ColorOS 17의 Doze 화이트리스트에서 실제로 항목을 빼는지, 큰 200 HTML 폴백·`readHtmlTag`가 실제 프록시 환경에서 동작하는지, 새 비텍스트 3:1 색이 실기기 디스플레이에서 구분되는지, 360dp에서 되돌리기 토글·캡션의 줄바꿈.
- v0.0.7도 실기기에서는 아직 확인 전입니다: 한글/일본어 IME 조합 중 검색 필터 갱신과 키보드 유지, 200개 목록 스크롤·타이핑 체감 성능, 제외 현황 배지의 360dp 줄바꿈, `presentDialog` 교체와 `onDestroy` 정리, 타일 해제 후 늦은 콜백·음성 root 프로브의 `setRootStateIfEpoch` 경합, Unicode 구분자(`U+3000`·`、` 등) 클립보드 복원.
- v0.0.9도 실기기에서는 아직 확인 전입니다: SAF 파일 선택 화면이 ColorOS 17에서 뜨는지와 제안 이름, 고른 문서 Uri 쓰기/읽기, 파일 선택 중 회전·복귀, 360dp에서 새 파일 버튼 두 개와 "방금 점검" 캡션 줄바꿈, 4 MB 상한 파일의 메모리 체감.
- v0.1.3도 실기기에서는 아직 확인 전입니다: 복사 버튼의 `✓ 복사됨` 전환·1.8초 뒤 라벨 복원·클립보드 실패 시 `copy_failed_toast`, 실제 `cache/updates`가 심볼릭 링크인 환경에서의 다운로드·설치·정리 거부, 6시간 넘은 고아 `.part`의 실제 정리, Android 13+ 시스템 클립보드 미리보기와의 표시 겹침.
- v0.1.2도 실기기에서는 아직 확인 전입니다: Guard 상태 카드의 최근 점검 캡션 표시·회전 보존·6개 언어 360dp 줄바꿈, su 전환 중 패널을 닫았다 여는 실제 동작에서 `redrawAfterChange`가 새 인스턴스의 라벨/부제를 갱신하는지, 멈춘 스트림·내부 BOM 파일 선택과 실제 GitHub 페이지의 `--!>` 주석.
- v0.1.1도 실기기에서는 아직 확인 전입니다: Guard 한 줄 빠른 점검 배지(두 버튼이 권한 다이얼로그 / 다시 확인을 여는지, 6개 언어 360dp 줄바꿈), 실제 GitHub 릴리스 페이지(프록시 200 HTML)에서의 빈 주석·CDATA·DOCTYPE 서브셋 처리, 타입이 어긋난 환경설정 파일에서도 실행이 살아남는지.

## 빌드와 테스트

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), Gradle 없음
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# 데스크톱 JVM 테스트 (Android 기기 불필요)
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- 패키지 `dev.warage.padguard` · `versionName 0.1.3` · `versionCode 13` · minSdk 28 · targetSdk 35 · 순수 Java.
- 테스트 구성: `PhantomProcessTest`(상태 파싱·판정·명령 생성·타임아웃/거부 처리·타일 매핑·동기화 모드·부팅 스탬프/`boot_count`·SDK별 확인 명령·`partialLiftOnly`·타일 게이트·Athena 읽기 전용 파싱·`cacheFresh`·타일 재프로브·dumpsys 비숫자 건너뜀·토글 판정·`CACHE_EPOCH`) · `TrackerTest`(추적 앱 CRUD·직렬화·ColorOS 인텐트 후보 폴백·`attentionFirst` 정렬과 삭제 인덱스 매핑·점검 필요 규칙·`TrackerBackup` JSON 백업/복원(schema/exportedAt·BOM·사유), `BatteryWhitelist` ADB 일괄 명령) · `LangTest`(6개 언어 394키 무결성·자리표시자 일치·소스 키 존재) · `UiModelTest`(탭·섹션 분리·`DIALOG_PERCENT=0`·중성 배경·라이트/다크 대비·`dock_glass_pct 0/35/100` 및 `card_glass_pct 0/20/100` 대비·5종 아이콘 일관성·터치 영역 48dp·5개 다이얼로그 불투명·7개 README 링크 일치·360/800dp 레이아웃 예산·`DeferredRecreate` 상태 기계) · `AppUpdaterTest`(403→302 폴백·SHA-256·매니페스트 권한 3개·손상 APK `InstallCheck.CORRUPT`·`upToDateVersion`·pending 왕복 순서·HTML 200 폴백 `tagFromHtml`·태그 검증) · `SliderTouchTest`(터치 상태 기계·6dp 트랙) · `RootRunnerTest`(실제 `sh` 타임아웃·손자 파이프·stdin 닫힘·20 MB stderr 폭주) — 합계 **17,941체크**.
- 서명: APK Signature Scheme **v3-only** 전용 키(`/workspace/padguard-keystore`, 비공개).

## 파일

- `docs/releases/v0.1.3.md` — 릴리스 노트 (크기·해시·서명 지문·검증 내역)
- `CHANGELOG.md` — 버전별 변경 이력
- `docs/icon.png` — 기본 아이콘 미리보기

## 라이선스

GPL-3.0-only. 자세한 내용은 [LICENSE](LICENSE) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)를 참고하세요.
