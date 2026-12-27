# PadGuard

한국어 | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[최신 배포 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [변경 이력](CHANGELOG.md) · [v0.2.0 릴리스 노트](docs/releases/v0.2.0.md)

> **`v0.2.0` 원클릭 전체 ADB 스크립트 · Service Doctor 전체/조치 필요 필터 · Doze 알림 테스트 · 교차 보안 감사** — Service Doctor 아래 [전체 ADB 스크립트 보기·복사]로 감지된 `! 수동 필요` 항목의 PC ADB 조치 명령과 설치된 트래커 앱의 유지 명령, 확인 명령을 한 장으로 모아 복사합니다(`AdbDoctor.fullScript` · `FullScript` · `showFullAdbScriptDialog` · `adb_full_btn`, CMD/PowerShell/Shell 칩). 7행 체크리스트에는 `전체 7` / `조치 필요 N` 칩을 추가하고(`ServiceDoctor.filterRows` · `attentionCount` · `doctor_filter_attention`), ADB 카드에는 깊은 Doze 알림 테스트(`dozeTestScript` · `dozeForceIdle`)를 넣었습니다. 교차 감사로 PascalCase 비밀 키(`CAMEL_SECRET_PAIR`), 혼합 유니코드 공백 검색어(`searchQuery`), su 없는 sync 안내(`syncConfirmed`), 큰 숫자 버전 비교(`compareDigitRuns`)를 고쳤습니다.

## v0.2.0 변경점

- **원클릭 전체 ADB 스크립트 (`AdbDoctor.fullScript` · `FullScript` · `showFullAdbScriptDialog` · `adb_full_btn`)**: Service Doctor 체크리스트 아래 [전체 ADB 스크립트 보기·복사] 버튼이 불투명 다이얼로그를 열어, 감지된 `! 수동 필요` 항목의 PC ADB 조치 명령(권한 grant · 배터리 `dumpsys deviceidle whitelist +…` · `cmd appops set … RUN_ANY_IN_BACKGROUND allow` · `am set-standby-bucket … active`), 설치된 트래커 앱마다 3줄 유지 명령(`BatteryWhitelist.keepAliveScript`), 마지막 4줄 읽기 전용 확인 명령(`AdbDoctor.checkScript`)을 한 장에 모아 [전체 복사]합니다. 확인된 행(감시 스위치 1 포함)은 토글을 더하지 않아 붙여넣기만으로 제한이 풀리지 않고, OEM처럼 ADB로 못 바꾸는 수동 항목은 개수만 안내합니다. CMD/PowerShell/Shell 칩은 파이프 줄만 `findstr`/`Select-String`/기기 `grep`으로 바꿉니다. 실행은 하지 않습니다.
- **Service Doctor `전체` / `조치 필요` 필터 칩 (`ServiceDoctor.filterRows` · `attentionCount` · `doctor_filter_attention` · `setDoctorFilter`)**: 범례 아래 `전체 7` / `조치 필요 N` 두 칩이 `! ✓ 확인됨`이 아닌 항목(수동 필요 + 미지원·미확인)만 같은 순서로 걸러 보여 주고, TalkBack `, 선택됨` 상태와 회전 시 보존을 유지합니다.
- **자체 발굴 — Doze 알림 테스트 (`dozeTestScript` · `dozeForceIdle` · `dozeDeepState` · `dozeUnforce`)**: `web_search` 1회 시도가 사용량 크레딧 소진으로 전송되지 못해 기존에 정리해 둔 Brevent·App Ops·DKMA Monster의 깊은 Doze 확인 절차에서 착안했습니다. ADB / ROOT 카드에 `force-idle` · `get deep` · `unforce` 3줄과 [Doze 진입 명령 복사]/[Doze 해제 명령 복사] 버튼을 둡니다(전체 스크립트에는 넣지 않습니다).
- **교차 보안·파서 감사 (4건)**: ① `Diagnostic.CAMEL_SECRET_PAIR`가 대문자로 시작하는 `AccessToken`·`ClientSecret` 같은 키도 가림 ② `TrackerApps.searchQuery`가 전각 공백이 섞인 검색어(`"kakao\u3000"`)를 접어 일치 판정과 인용 문장을 일치시킴 ③ `ServiceDoctor.actionHint`의 su 없는 sync 안내를 `syncConfirmed`로 `checks()`와 일치시킴 ④ `AppUpdater.compareVersions`가 `compareDigitRuns`로 임의 길이 숫자 파트를 정확히 비교(포화 제거)하고 `bad release tag` 오류를 한 줄로 접음.
- **검증**: `sh tests/run-tests.sh` ALL TESTS PASSED — 51,010체크 (문자열 683키 · `v020Features` · `v020Audit`). 릴리스 노트: [docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)

## v0.1.19 변경점

- **`먼저 할 일` 원탭 조치 안내 + 항목별 빠른 복사 (`ServiceDoctor.actionHint` · `hintActionable` · `doctor_hint_title` · `doctor_row_copy_btn` · `doctor_hint_copy_btn`)**: `먼저 할 일` 줄이나 점검 행을 누르면 그 항목의 정확한 ADB/OS 조치 방법(권한 grant·감시 스위치·동기화·배터리·OEM 3단계·백그라운드 앱옵/대기 버킷)을 불투명 다이얼로그로 보여 주고 `[조치 방법 복사]`를 붙입니다. 실행할 것이 있는 행에는 `조치 명령 복사` 링크가 한 번에 복사하며, PadGuard는 명령을 실행하지 않습니다.
- **진단 요약에 마지막 점검·먼저 할 일 (`ServiceDoctor.summaryReport`)**: `[진단 요약 복사]`에 `기기 환경`과 함께 카드와 같은 `마지막 점검 · 12-27 17:05`·`다시 확인 권장` 캡션·`먼저 할 일 · <제목>`이 들어가고, 비밀은 마스킹되며 원시 `adb shell` 명령은 넣지 않습니다.
- **기록 지우기 확인 창 (`hist_clear_body_count`)**: 상태 변화 기록을 지울 때 확인 창이 지울 개수를 함께 보여 줍니다.
- **자체 벤치마크 발굴 — 트래커 앱 유지 명령 (`BatteryWhitelist.keepAliveScript` · `buildKeepAliveSection`)**: Monik·DKMA Monster의 "Allow" 절차에서 착안해 Notify 탭에 설치된 트래커 앱마다 앱옵 allow·대기 버킷 active·Doze 화이트리스트 3줄을 복사 전용으로 만듭니다.
- **교차 보안·파서 감사 (5건)**: ① 밑줄·하이픈 접미 조각과 배열·camelCase 비밀 키 마스킹(`CAMEL_SECRET_PAIR`) ② `\s*`·`\s+`가 다음 줄을 삼키던 마스킹을 공백/탭만으로 제한 ③ 빈 정규화 버전(`"v"`·`"V"`) 거부(`normalizeVersion` → `bad release tag`) ④ `OemGuide.cleanRelease`가 12자로 자르기 전에 전체 토큰을 먼저 검증 ⑤ 유니코드 공백만 든 검색어를 빈 검색어로 처리(`TrackerApps.searchQuery`).
- **검증**: `sh tests/run-tests.sh` ALL TESTS PASSED — 51,010체크 (문자열 683키 · `v020Features` · `v020Audit`). 릴리스 노트: [docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)
## v0.1.18 변경점

- **기기 환경 한 줄 (`OemGuide.deviceLine` · `doctor_summary_device`)**: Service Doctor·OEM 가이드 카드와 진단 요약에 `OPPO · ColorOS · Android 15 (API 35)` 한 줄을 표시합니다. 일련번호·IMEI·계정·Android ID를 읽지 않고 OEM 이름·`Build.VERSION.RELEASE`·`Build.VERSION.SDK_INT`만 씁니다. 릴리스 값은 한 줄로 접어 짧은 버전 토큰(숫자 포함, 12자 상한)만 표시하고 값이 없으면 그 조각만 뺍니다.
- **마지막 [다시 확인] 시각·24시간 `다시 확인 권장` (`ServiceDoctor.lastCheckLine` · `recheckNotice` · `doctor_last_check` · `doctor_stale_after`)**: [다시 확인] 상태 읽기가 성공했을 때만 `doctor_last_check_ms`에 저장해 `마지막 점검 · 12-27 17:05`로 보여 주고, 손상된 미래 시각은 `BackupStamp.MAX_AT_MS`로 클램프합니다. 아직 확인 전이거나 24시간 이상 지났으면 회색 보조 캡션 `다시 확인 권장`만 띄웁니다(경고 팝업 없음).
- **자체 벤치마크 발굴 — '먼저 할 일' (`ServiceDoctor.nextStep` · `doctor_next_step`)**: Shizuku+·DKMA Monster의 안내 마법사에서 착안해 체크리스트 순서로 첫 `! 수동 필요`(없으면 첫 `? 미지원·미확인`) 행을 `먼저 할 일 · <제목>` 한 줄로 짚어 줍니다.
- **교차 감사 수정 (4건)**: ① `AppUpdater` JSON 타입 엄격화 — 문자열이 아닌 `tag_name`·`name`·`body`·`html_url`·자산 필드와 `"true"`·`1` 같은 비불리언 `prerelease`·`draft`, 비배열 `assets` 거부(`strictBoolean`) ② `1e999` 같은 무한대 숫자를 `number out of range`로 거절 ③ 검색어의 줄바꿈·제어 문자·U+2028·고아 서로게이트가 0건 안내를 깨던 문제 → `TrackerApps.quoteQuery`로 접어서 인용 ④ 손상된 `boot_count`(-5)가 `GuardHistory.knownOf` → `decodeKnown` 왕복에서 null로 떨어져 변화 감지를 초기화하던 문제.
- **검증**: `sh tests/run-tests.sh` ALL TESTS PASSED — 51,010체크 (문자열 683키 · `v020Features` · `v020Audit`). 릴리스 노트: [docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)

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
- **섹션 분리**: 탭마다 카드가 한 가지 일만 맡고, 카드마다 고유 섹션 머리글(예: `PHANTOM PROCESS`, `ONE-TAP`, `ADB / ROOT`, `QUICK SETTINGS`, `NOTIFICATION GUARD`, `ADD APP`, `COLOROS TIPS`, `THEME`, `LIQUID GLASS · DOCK / CARD`, `LANGUAGE`, `APP ICON`, `UPDATE`, `GUIDE`)이 붙습니다. 버튼은 38dp 컴팩트 알약(34~40dp), 행 터치 영역은 48dp 이상입니다.

## 설치하고 쓰는 방법

1. [최신 릴리스](https://github.com/WaraGe/PadGuard/releases/latest)에서 `PadGuard-0.2.0.apk`를 받아 설치합니다. `.sha256`으로 무결성을 확인할 수 있습니다.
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
     > ADB 모드에서는 이 값만 바꿔요. dumpsys의 max_phantom_processes=32는 그대로일 수 있으니 `adb shell settings get global settings_enable_monitor_phantom_procs`(0=해제)로 확인하고, dumpsys는 따옴표로 감싼 `adb shell "dumpsys activity settings | grep max_phantom_processes"`(Windows는 `| findstr max_phantom_processes`도 가능)로 확인하세요.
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
- `boot_count`가 ColorOS 17에서 재부팅마다 증가하는지, `device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests`의 실제 출력과 `set_sync_disabled_for_tests persistent`의 재부팅 유지, `adb shell "dumpsys activity settings | grep max_phantom_processes"`의 ColorOS 17 출력 형식, [전부 재점검] 스피너·`onResume` 동작, 타일 `onTileAdded`·더블탭 게이트, 자동 테마 전환 중 recreate 지연은 실기기 확인이 남아 있습니다.

- v0.0.5도 실기기에서는 아직 확인 전입니다: ColorOS 17이 `adb shell dumpsys deviceidle whitelist +<pkg>` 항목을 재부팅·앱 업데이트 후에도 유지하는지, 실제 DeviceConfig 재정의가 있을 때 ADB 전용/su 토글의 판정 검증, `CACHE_EPOCH`의 타일 프로브 vs 탭 경합, 360dp에서 새 배터리 화이트리스트 블록·상세 백업 사유 UI의 모양.
- v0.0.6도 실기기에서는 아직 확인 전입니다: 되돌리기(-) 명령이 ColorOS 17의 Doze 화이트리스트에서 실제로 항목을 빼는지, 큰 200 HTML 폴백·`readHtmlTag`가 실제 프록시 환경에서 동작하는지, 새 비텍스트 3:1 색이 실기기 디스플레이에서 구분되는지, 360dp에서 되돌리기 토글·캡션의 줄바꿈.
- v0.0.7도 실기기에서는 아직 확인 전입니다: 한글/일본어 IME 조합 중 검색 필터 갱신과 키보드 유지, 200개 목록 스크롤·타이핑 체감 성능, 제외 현황 배지의 360dp 줄바꿈, `presentDialog` 교체와 `onDestroy` 정리, 타일 해제 후 늦은 콜백·음성 root 프로브의 `setRootStateIfEpoch` 경합, Unicode 구분자(`U+3000`·`、` 등) 클립보드 복원.
- v0.0.9도 실기기에서는 아직 확인 전입니다: SAF 파일 선택 화면이 ColorOS 17에서 뜨는지와 제안 이름, 고른 문서 Uri 쓰기/읽기, 파일 선택 중 회전·복귀, 360dp에서 새 파일 버튼 두 개와 "방금 점검" 캡션 줄바꿈, 4 MB 상한 파일의 메모리 체감.
- v0.2.0도 실기기에서는 아직 확인 전입니다: OPD2515·ColorOS 17에서 전체 ADB 스크립트 다이얼로그(칩 전환 시 다시 열림·스크롤·가로모드·복사 버튼), 360dp `전체`/`조치 필요` 칩 줄바꿈과 필터, Doze 테스트 3줄의 실제 `get deep` 출력, 붙여넣은 전체 스크립트의 실행 결과는 실기기 확인이 필요합니다.
- v0.1.19도 실기기에서는 아직 확인 전입니다: OPD2515·ColorOS 17에서 `먼저 할 일` 줄·점검 행 탭으로 여는 조치 방법 다이얼로그(줄바꿈·복사 버튼·가로모드), 행의 `조치 명령 복사` 링크 위치, 진단 요약의 마지막 점검·먼저 할 일 줄, Notify 트래커 유지 명령 블록의 실제 ADB 결과, 기록 지우기 확인 창 개수 표시는 실기기 확인이 필요합니다.
- v0.1.18도 실기기에서는 아직 확인 전입니다: OPD2515·ColorOS 17에서 기기 환경 한 줄(`Build.VERSION.RELEASE` 값과 360dp 줄바꿈), [다시 확인] 뒤 `doctor_last_check_ms` 저장·재시작 유지와 24시간 뒤 `다시 확인 권장` 캡션, `먼저 할 일` 줄 갱신, 0건 원인 문장의 검색어 줄바꿈 처리, 엄격해진 업데이트 JSON 파서의 실제 GitHub 응답 처리는 실기기 확인이 필요합니다.
- v0.1.17도 실기기에서는 아직 확인 전입니다: OPD2515·ColorOS 17에서 트래커 필터·검색 0건 블록의 [필터·검색 초기화] 동작과 360dp 줄바꿈(러시아어·태국어), 복원 확인 창 Diff 줄바꿈과 실제 합치기·덮어쓰기 결과 일치, ADB 읽기 명령 출력과 정상값 기준 대조, Service Doctor 진단 요약의 단일 `v` 제목과 백그라운드 행 앱옵 문구.
- v0.1.16도 실기기에서는 아직 확인 전입니다: OPD2515·ColorOS 17에서 [진단 요약 복사] 클립보드 내용과 공유 보고서, CMD/PowerShell/Shell 칩별 `dumpsys deviceidle whitelist`·`am get-standby-bucket`·`cmd appops get` 출력, 복구 명령을 직접 실행했을 때의 결과, 360dp에서 러시아어·태국어 새 문구 줄바꿈과 태블릿 가로모드 420dp 동작 줄.
- v0.1.15도 실기기에서는 아직 확인 전입니다: OPD2515·ColorOS 17에서 Service Doctor 7개 행의 실제 값(`RUN_ANY_IN_BACKGROUND` 앱옵·앱 대기 버킷·배터리 최적화 제외), ColorOS 자동 실행/배터리/앱 정보 후보 화면이 실제로 열리는지와 앱 정보 폴백 토스트, 360dp에서 러시아어·태국어 doctor 행·OEM 본문 줄바꿈, `?` 용어 다이얼로그와 업데이트 직후 What's New 배지 1회 표시.
- v0.1.14도 실기기에서는 아직 확인 전입니다: OPD2515·ColorOS 17에서 재부팅·Play 서비스 동기화 뒤 감시 스위치가 실제로 1로 되돌아갈 때의 경고 배지·다시 적용·명령 복사, 다른 탭에서 `onResume` 시 감시 스위치 비교, 빠른 설정 타일 탭의 이력 기록, 360dp에서 러시아어·태국어 배지 말줄임과 이력 카드 줄바꿈, `CMD`/`PowerShell`/`Shell` 칩으로 복사한 명령이 실제 터미널에서 동작하는지.
- v0.1.13도 실기기에서는 아직 확인 전입니다: OPD2515·ColorOS 17에서 360dp 설정 5묶음 머리줄의 2줄 줄바꿈(러시아어·태국어), 420dp 가로 동작 줄, 앱이 열린 채 시스템 글자 크기를 바꿀 때의 실시간 재반영(`refitTextSizes`), 0.85~1.15배 상한의 실제 체감, 업데이트 팝업 화면별 요약 한도.
- v0.1.10도 실기기에서는 아직 확인 전입니다: OPPO Pad Mini(OPD2515) 가로모드에서 업데이트 팝업의 제목·버전 줄·릴리스 노트가 보이고 스크롤되는지, 연 채 가로↔세로 회전 시 폭(90%·최대 520dp)과 높이 예산이 다시 계산되는지, 나머지 4개 다이얼로그의 가로모드 표시.
- v0.1.9도 실기기에서는 아직 확인 전입니다: ADB 권한만 준 ADB 모드 OPD2515에서 [제한 해제하기] → `settings_enable_monitor_phantom_procs=0` 표시와 `guard_note_max32` 문구, Windows CMD에서 따옴표 dumpsys 명령 실행과 `findstr` 대안, 360dp 폰·가로 회전·태블릿에서 다섯 다이얼로그의 스크롤과 하단 버튼 표시(특히 업데이트 노트가 긴 경우), 열린 다이얼로그에서 회전 시 폭 재계산.
- v0.1.8도 실기기에서는 아직 확인 전입니다: TalkBack이 활성 필터/정렬 칩을 `…, 선택됨`으로 읽는지(실제 발화), `cache/updates`의 링크·하드 링크 교체 시 `apkFileIntact`/`UpdateFileProvider.openFile`/`downloadToFile`의 실제 Android 거부·정리, 태그 이름에 `=`·따옴표가 든 깨진 태그 뒤의 canonical 링크, 손상된 `backup_last_ms`의 2100-01-01 제한.
- v0.1.7도 실기기에서는 아직 확인 전입니다: 개수가 같은 바꿔치기 뒤 캡션이 `이후 변경됨 — 다시 백업하세요`로 바뀌는지, v0.1.6에서 올라온 기기의 지문 없는 스탬프가 개수 규칙으로 동작하는지, 타일로 "제한 켜기" 후 패널을 바로 닫았을 때 조용한 재읽기 한 번으로 `RESTRICTED`가 되는지, 실제 GitHub HTML의 숫자 문자 참조 속성 디코드.
- v0.1.6도 실기기에서는 아직 확인 전입니다: 백업 캡션 끝 `지금과 같음` / `이후 변경됨 — 다시 백업하세요`의 360dp 줄바꿈과 추적 앱 추가·삭제 직후 상태 변화, 읽기 도중 타일 탭·회전 중 토글에서의 epoch 자기치유 재읽기, 실제 GitHub 페이지의 속성 값 `<!--`·bogus 선언 뒤 canonical 링크.
- v0.1.5도 실기기에서는 아직 확인 전입니다: 백업 구역의 `마지막 JSON 백업` 캡션 360dp 줄바꿈과 재시작 유지, 빠른 설정 패널을 닫은 뒤 `onWindowFocusChanged`의 조용한 재읽기와 탭 전환 갱신, 실제 GitHub 페이지의 따옴표 섞인 속성 처리·`NOFOLLOW_LINKS` 거부, Android `su`에서의 인터럽트 복구.
- v0.1.4도 실기기에서는 아직 확인 전입니다: 알림 점검 탭의 원인별 요약 캡션이 360dp에서 접히는 모습, 회전 직후 Guard 상태 유지와 회전 중 백업 결과 1회 표시, 멈춘 저장소의 `backup_file_stalled` 토스트.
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

- 패키지 `dev.warage.padguard` · `versionName 0.2.0` · `versionCode 30` · minSdk 28 · targetSdk 35 · 순수 Java.
- 테스트 구성: `PhantomProcessTest`(상태 파싱·판정·명령 생성·타임아웃/거부 처리·타일 매핑·동기화 모드·부팅 스탬프/`boot_count`·SDK별 확인 명령·`partialLiftOnly`·타일 게이트·Athena 읽기 전용 파싱·`cacheFresh`·타일 재프로브·dumpsys 비숫자 건너뜀·토글 판정·`CACHE_EPOCH`) · `TrackerTest`(추적 앱 CRUD·직렬화·ColorOS 인텐트 후보 폴백·`attentionFirst` 정렬과 삭제 인덱스 매핑·점검 필요 규칙·`TrackerBackup` JSON 백업/복원(schema/exportedAt·BOM·사유), `BatteryWhitelist` ADB 일괄 명령) · `LangTest`(6개 언어 683키 무결성·자리표시자 일치·소스 키 존재) · `UiModelTest`(탭·섹션 분리·`DIALOG_PERCENT=0`·중성 배경·라이트/다크 대비·`dock_glass_pct 0/35/100` 및 `card_glass_pct 0/20/100` 대비·5종 아이콘 일관성·컴팩트 버튼 38dp·터치 행 48dp·10개 다이얼로그 불투명·7개 README 링크 일치·360/800dp 레이아웃 예산·`DeferredRecreate` 상태 기계) · `AppUpdaterTest`(403→302 폴백·SHA-256·매니페스트 권한 3개·손상 APK `InstallCheck.CORRUPT`·`upToDateVersion`·pending 왕복 순서·HTML 200 폴백 `tagFromHtml`·태그 검증) · `SliderTouchTest`(터치 상태 기계·6dp 트랙) · `RootRunnerTest`(실제 `sh` 타임아웃·손자 파이프·stdin 닫힘·20 MB stderr 폭주) — 합계 **51,010체크**.
- 서명: APK Signature Scheme **v3-only** 전용 키(`/workspace/padguard-keystore`, 비공개).

## 파일

- `docs/releases/v0.2.0.md` — 릴리스 노트 (크기·해시·서명 지문·검증 내역)
- `CHANGELOG.md` — 버전별 변경 이력
- `docs/icon.png` — 기본 아이콘 미리보기

## 라이선스

GPL-3.0-only. 자세한 내용은 [LICENSE](LICENSE) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)를 참고하세요.
