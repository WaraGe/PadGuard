# PadGuard

한국어 | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[최신 배포 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [변경 이력](CHANGELOG.md) · [v0.0.3 릴리스 노트](docs/releases/v0.0.3.md)

> **`v0.0.3` 정밀 감사(인덱스)** — Android 15/16·ColorOS 15–17 벤치마크에서 고른 **저위험 개선 2가지**와 정밀 감사에서 찾은 **버그 수정**입니다. ① 기기 Android 버전에 맞춘 **현재 값 확인 ADB 명령**(`get_sync_disabled_for_tests` vs `is_sync_disabled_for_tests`, `dumpsys activity settings`로 실제 적용 값 확인), ② 알림 점검 **[전부 재점검]** 버튼·스피너와 불필요한 su 프로브 제거. `boot_count` 기반 부팅 판정, ADB 경로에서 남던 DeviceConfig 동기화 블록, 진단 집계·공유 폴백, `attentionFirst` 중복 보존을 고쳤습니다.

## v0.0.3 변경점

- **Android 버전별 확인 명령**: [ADB / ROOT] 카드에 지금 기기의 SDK에 맞는 확인 명령 4줄(`settings get`, `device_config get`, `get_sync_disabled_for_tests`(Android 13+) 또는 `is_sync_disabled_for_tests`(Android 12), `dumpsys activity settings | grep max_phantom_processes`)의 복사 버튼을 추가했습니다. `dumpsys` 줄은 `device_config`가 `null`을 돌려주는 ROM에서도 실제로 적용 중인 `max_phantom_processes`를 보여 줍니다. su 프로브의 동기화 읽기도 Android 12에서는 boolean 명령만 사용합니다.
- **알림 점검 [전부 재점검] + 스피너**: 알림 점검 탭 헤더의 버튼과 진행 스피너(`점검 중…`). 앱 카탈로그 갱신은 워커 스레드에서 하고 상태 행은 돌아온 뒤 최신 배터리·알림 값으로 다시 그립니다. `onResume`은 알림 점검 탭에서 su 프로브를 띄우지 않습니다.
- **정직한 부분 해제 안내**: `settings_enable_monitor_phantom_procs = 1`인데 DeviceConfig 한도만 올라간 상태에는 "32개 초과 제한만 풀렸고 과도한 CPU 사용 종료 검사는 아직 켜져 있음" 캡션을 표시합니다.
- **수정**: 부팅 직후 `0`/부팅 초반에 찍힌 `elapsedRealtime` 스탬프를 재부팅 후에도 같은 부팅으로 오판하던 문제 → `Settings.Global`의 `boot_count`로 판정(`0` 스탬프는 시계가 0일 때만 신뢰), ADB 권한 경로로 제한을 다시 켤 때 PadGuard가 막아 둔 DeviceConfig 동기화(`persistent`)가 남던 문제 → `restoreOwnSyncIfNeeded`로 함께 `none` 복원, 동기화 고정 명령이 exit 0인데 검증 실패 시 기록이 빠지던 문제, 진단 리포트 추적 앱 집계가 미설치 앱을 포함하던 문제(`Diagnostic.tally`), 공유 핸들러가 없을 때 빈 선택창이 뜨던 문제 → `resolveActivity` 확인 후 클립보드 복사(`<queries>`에 `ACTION_SEND` `text/plain` 추가, 권한 3개 유지), 진단 리포트의 타임존 오프셋 제거, `parseDumpsysMax` 공백·콜론·부분 문자열 정밀화, `attentionFirst` 중복 항목 보존.
- **검증**: `sh tests/run-tests.sh` ALL TESTS PASSED — 10,356체크. 릴리스 노트: [docs/releases/v0.0.3.md](docs/releases/v0.0.3.md)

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

지켜 볼 앱만 모아 두고(설치된 기본 추천: 카카오톡 `com.kakao.talk`, 배달의민족 `com.sampleapp`, Gmail `com.google.android.gm`, PadCTS `dev.warage.padcts`, NextStop `dev.warage.nextstop`, PadLink `dev.warage.padlink`, iDroid 패널 `dev.idroid.panel`), **앱 이름·패키지로 검색해 아무 앱이나 추가**할 수 있습니다.

| 항목 | PadGuard가 하는 일 |
|---|---|
| 배터리 최적화 제외 | `PowerManager.isIgnoringBatteryOptimizations(pkg)` — **실제 값**을 읽어 "제외됨 / 제한 있음" 표시 |
| 알림 상태 | `AppOpsManager.checkOpNoThrow("android:post_notification")` — 허용 / 차단 / **확인 필요**(읽을 수 없을 때) |
| 배터리 설정 | `IGNORE_BATTERY_OPTIMIZATION_SETTINGS` 목록 열기 → 실패 시 앱 정보 |
| 자동 시작 | ColorOS/OPlus 내부 화면 후보 10개를 최신 패키지부터 시도 → 모두 실패하면 앱 정보로 이동(안내 토스트) |
| 알림 설정 | `APP_NOTIFICATION_SETTINGS` (패키지·UID extras) → 실패 시 앱 정보 |
| 앱 정보 | `APPLICATION_DETAILS_SETTINGS` (`package:` URI) |
| 최근 앱 잠금 · 빠른 동결 | 상태를 읽을 수 없으므로 **"수동 확인" 팁**으로만 안내 |

- **지어내지 않습니다.** ColorOS의 자동 시작·최근 앱 잠금·빠른 동결 상태는 일반 앱이 읽을 수 없어서 "바로가기 / 수동 확인"으로만 표시합니다.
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

1. [최신 릴리스](https://github.com/WaraGe/PadGuard/releases/latest)에서 `PadGuard-0.0.3.apk`를 받아 설치합니다. `.sha256`으로 무결성을 확인할 수 있습니다.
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
4. **[알림 점검]** 탭에서 앱을 검색해 추가하고 **[배터리 설정] · [자동 시작] · [알림 설정]** 버튼으로 해당 화면을 열어 허용합니다.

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
- 자동 시작·최근 앱 잠금·빠른 동결의 **상태는 읽지 못합니다**(읽을 수 있게 되기 전까지는 "바로가기 / 수동 확인"으로만 표시).
- 알림 상태는 `post_notification` 앱옵으로 읽고, 읽을 수 없는 모드는 "확인 필요"로 표시합니다.
- `boot_count`가 ColorOS 17에서 재부팅마다 증가하는지, `device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests`의 실제 출력과 `set_sync_disabled_for_tests persistent`의 재부팅 유지, `dumpsys activity settings | grep max_phantom_processes`의 ColorOS 17 출력 형식, [전부 재점검] 스피너·`onResume` 동작, 타일 `onTileAdded`·더블탭 게이트, 자동 테마 전환 중 recreate 지연은 실기기 확인이 남아 있습니다.

## 빌드와 테스트

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), Gradle 없음
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# 데스크톱 JVM 테스트 (Android 기기 불필요)
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- 패키지 `dev.warage.padguard` · `versionName 0.0.3` · `versionCode 3` · minSdk 28 · targetSdk 35 · 순수 Java.
- 테스트 구성: `PhantomProcessTest`(상태 파싱·판정·명령 생성·타임아웃/거부 처리·타일 매핑·동기화 모드·부팅 스탬프/`boot_count`·SDK별 확인 명령·`partialLiftOnly`·타일 게이트) · `TrackerTest`(추적 앱 CRUD·직렬화·ColorOS 인텐트 후보 폴백·`attentionFirst` 정렬과 삭제 인덱스 매핑) · `LangTest`(6개 언어 306키 무결성·자리표시자 일치·소스 키 존재) · `UiModelTest`(탭·섹션 분리·`DIALOG_PERCENT=0`·중성 배경·라이트/다크 대비·`dock_glass_pct 0/35/100` 및 `card_glass_pct 0/20/100` 대비·5종 아이콘 일관성·터치 영역 48dp·4개 다이얼로그 불투명·7개 README 링크 일치) · `AppUpdaterTest`(403→302 폴백·SHA-256·매니페스트 권한 3개) · `SliderTouchTest`(터치 상태 기계·6dp 트랙) · `RootRunnerTest`(실제 `sh` 타임아웃·손자 파이프·stdin 닫힘) — 합계 **10,356체크**.
- 서명: APK Signature Scheme **v3-only** 전용 키(`/workspace/padguard-keystore`, 비공개).

## 파일

- `docs/releases/v0.0.3.md` — 릴리스 노트 (크기·해시·서명 지문·검증 내역)
- `CHANGELOG.md` — 버전별 변경 이력
- `docs/icon.png` — 기본 아이콘 미리보기

## 라이선스

GPL-3.0-only. 자세한 내용은 [LICENSE](LICENSE) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)를 참고하세요.
