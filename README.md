<div align="center">

<img src="docs/icon.png" width="112" alt="PadGuard 앱 아이콘">

# PadGuard

한국어 | [English](docs/README.en.md) | [简体中文](docs/README.zh-CN.md) | [繁體中文](docs/README.zh-TW.md) | [日本語](docs/README.ja.md) | [Русский](docs/README.ru.md) | [ไทย](docs/README.th.md)

**OPPO Pad Mini(OPD2515 · ColorOS 17)**에서 자식 프로세스 제한을 빠른 설정 타일로 켜고 끄고,  
알림이 늦게 오는 앱의 배터리·알림·자동 시작 설정을 점검하는 앱입니다.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2028)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Version](https://img.shields.io/badge/version-v1.0.4%20(63)-1F6FEB?style=flat-square)
![License](https://img.shields.io/badge/license-GPL--3.0--only-555555?style=flat-square)

**[⬇ PadGuard-1.0.4.apk 내려받기](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk.sha256) · [릴리스 페이지](https://github.com/WaraGe/PadGuard/releases/latest)

<sub>PadGuard 앱 아이콘 · 자식 프로세스 제한과 알림 설정을 한곳에서 점검합니다</sub>

</div>

## 주요 기능

- **보호 · 타일** — 자식 프로세스 제한(`settings_enable_monitor_phantom_procs`)을 켜고 끄며, 빠른 설정 타일에서 바로 전환합니다. Global 스위치는 Android `FeatureFlagUtils`가 읽는 문자열 `false`(해제 · 개발자 옵션 스위치 ON) / `true`(제한 · 스위치 OFF)로 씁니다.
- **알림 점검** — 추적 앱마다 배터리 최적화·알림 권한을 실제 값으로 읽어 보여 주고, 자동 시작·알림 설정 화면으로 이동합니다.
- **Service Doctor** — 핵심 항목을 한눈에 보고, ColorOS 숨은 푸시 차단 점검(`deepsleep_switch_state`, `cmd package unstop`) 같은 PC ADB 명령을 모아 복사합니다. `persist.sys.fflag.override` 프로퍼티가 설정돼 있으면 정직하게 안내합니다.
- **알림 도착 비교** — 절전 설정 전·후 알림 도착을 **미측정 · 도착 · 지연 · 미도착**으로 기록하고 요약을 공유합니다.
- **앱 내 업데이트** — GitHub Releases의 공식 APK만 SHA-256으로 검증해 받습니다.

## 지원 환경

| 항목 | 내용 |
|---|---|
| 대상 기기 | OPPO Pad Mini (OPD2515 · ColorOS 17) |
| Android | 8.0 (API 28) 이상 · targetSdk 35 |
| 접근 방식 | ADB 한 번(`WRITE_SECURE_SETTINGS`) · Shizuku(선택) · 임시 루팅(`su`) |
| 버전 | v1.0.4 (versionCode 63) · `dev.warage.padguard` |

## 설치 및 사용법

1. 위 APK를 받아 설치합니다.
2. 앱을 열고 **[보호 · 타일]** 탭에서 권한을 한 번 허용합니다.
   - **ADB (루트 없음, 1회)**: PC에서 `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - **Shizuku (선택 · 루트 없음)**: Shizuku 앱을 ADB(무선 디버깅)로 시작하고 PadGuard에 권한을 허용하면 `device_config`로 실제 제한값까지 바꾸고 확인합니다.
   - **임시 루팅(Shark-en + KernelSU)**: KernelSU에서 PadGuard의 `su` 요청을 허용합니다.
3. 빠른 설정 편집(연필)에서 **PadGuard 자식 프로세스 제한** 타일을 원하는 자리에 끌어다 놓고, 패널에서 바로 켜고 끕니다.
4. **[알림 점검]** 탭에서 앱을 검색해 추가하고 **[배터리 설정] · [자동 시작] · [알림 설정]** 버튼으로 각 화면을 열어 허용합니다.

## 변경 이력

버전별 변경 내역은 [GitHub Releases](https://github.com/WaraGe/PadGuard/releases)와 [`docs/releases/`](docs/releases/)에 있습니다. 이전 버전도 같은 페이지에서 받을 수 있습니다.

<details>
<summary><b>권한 설정 · 주의사항 · 타일 상태</b></summary>

### 접근 방식 한눈에 보기

| 방식 | 준비 | 바꿀 수 있는 것 | 비고 |
|---|---|---|---|
| **ADB 1회 권한** | PC에서 `pm grant --user 0 … WRITE_SECURE_SETTINGS` | Global 스위치(`false`/`true`) | 가장 간단 · 루트 불필요 |
| **Shizuku (선택)** | Shizuku 앱을 ADB(무선 디버깅)로 시작 | Global 스위치 + `device_config max_phantom_processes` + 실제 값 검증 | 루트 불필요 · 앱을 다시 켤 때마다 Shizuku가 실행 중이어야 함 |
| **임시 루팅 `su`** | Shark-en + KernelSU | 위와 동일 | 재부팅하면 풀림 |
| **일반 설치만** | 없음 | 없음(안내만) | 타일이 '권한 필요'로 표시 |

### 글로벌롬 · 내수롬 개발자 옵션 메뉴

- **내수롬(`OPD2515`)**: 개발자 옵션에서 **Disable permission monitoring**(권한 모니터링 비활성화)을 켭니다.
- **글로벌롬(`OPD2516` · ColorOS 17)**: 개발자 옵션에서 **Disable system optimization**(시스템 최적화 비활성화)을 켭니다 — 영문 UI에만 보일 수 있고, 켜면 `persist.sys.permission.enable`이 `true` → `false`로 바뀝니다.
- 확실하지 않으면 앱이 두 메뉴명을 모두 보여 줍니다. 권한 부여가 끝나면 켰던 메뉴를 원래 상태(꺼짐)로 되돌려도 됩니다.

### 자식 프로세스 제한을 바꾸는 두 가지 값

- **Global 스위치** `settings_enable_monitor_phantom_procs` — 개발자 옵션의 **하위 프로세스 제한 사용 중지** 스위치가 읽는 값입니다. AOSP `FeatureFlagUtils`가 `Boolean.parseBoolean()`으로 읽으므로 **문자열 `false`(해제 · 스위치 켜짐) / `true`(제한 · 스위치 꺼짐)** 를 씁니다. 정수 `0`/`1`은 둘 다 `false`로 읽혀 스위치가 움직이지 않았습니다(v1.0.4에서 수정).
- **DeviceConfig** `activity_manager max_phantom_processes` — 기본 32. Shizuku 또는 `su`가 있으면 `2147483647`로 올려 32개 제한을 없애고, 다시 제한할 때는 이전 값(원래 `null`이면 `delete`)을 그대로 복원합니다. 실제 `ActivityManager` 값은 `dumpsys activity settings`로 다시 읽어 확인된 경우에만 성공으로 표시합니다.
- **참고 프로퍼티** `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` — PadGuard는 이 프로퍼티를 바꾸지 않습니다. AOSP `FeatureFlagUtils`는 `Settings.Global` 값이 비어 있을 때 이 프로퍼티를 대신 읽으며, 값이 설정돼 있으면 Service Doctor가 그 값을 그대로 보여 줍니다.
- `device_config set_sync_disabled_for_tests`는 토글의 부작용으로 바꾸지 않습니다. 동의한 명시적 동기화 버튼으로만 바꾸며, PadGuard가 직접 켠 경우 제한을 되돌릴 때 함께 복원합니다.

### 타일 상태

| 타일 표시 | 뜻 |
|---|---|
| **제한 해제됨** (활성) | 자식 프로세스 제한이 풀린 상태(실제 ActivityManager 값 확인, 또는 ADB 전용에서는 Global 스위치 `false`) |
| **감시 끔 · Global** (활성) | ADB 권한만 있을 때 Global 스위치가 `false`인 상태 — 실제 ActivityManager 값은 별도 확인 필요 |
| **제한 켜짐** (비활성) | Android 기본값(앱당 자식 프로세스 32개) 제한이 켜진 상태 |
| **확인 필요** / **권한 필요** (비활성) | 값이 없거나 아직 권한·루트·Shizuku가 없는 상태 — 눌러서 바로 전환하거나 안내를 엽니다 |

### 권한 (정확히 4개)

| 권한 | 쓰는 곳 |
|---|---|
| `INTERNET` | 앱 내 업데이트 확인·다운로드 (GitHub Releases만) |
| `REQUEST_INSTALL_PACKAGES` | 받은 업데이트 APK의 시스템 설치 화면 열기 |
| `WRITE_SECURE_SETTINGS` | (선택, ADB 1회) 루트 없이 자식 프로세스 제한 값을 바꿀 때 |
| `moe.shizuku.manager.permission.API_V23` | (선택) Shizuku 앱을 설치한 경우에만: 루트 없이 `ActivityManager` `max_phantom_processes`를 실제로 바꾸고 검증할 때 |

- 다른 권한은 없습니다(`POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, 접근성, 저장소 권한 없음).
- 패키지 이름은 `dev.warage.padguard`, 서명은 릴리스 키 하나로 고정되어 있습니다(앱 내 업데이트가 서명·SHA-256을 검증).
- 자동 시작과 최근 앱 잠금은 앱이 직접 바꿀 수 없어 해당 설정 화면으로 안내만 합니다.
- 기기에 따라 설정 화면과 타일 표시가 다를 수 있습니다.

</details>

<details>
<summary><b>문제 해결 · FAQ</b></summary>

- **권한 확인**: `adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **실제 `ActivityManager` 값 확인**: `adb shell "dumpsys activity settings | grep max_phantom_processes"` · DeviceConfig 되돌리기 `adb shell device_config delete activity_manager max_phantom_processes`
- **ADB로 직접 켜고 끄기** (PadGuard 권한 없이도 됩니다)

  ```bash
  # 해제 (개발자 옵션 '하위 프로세스 제한 사용 중지' ON)
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false
  # 제한 (스위치 OFF)
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true
  ```

  ADB 모드에서는 이 값만 바뀝니다. `adb shell settings get global settings_enable_monitor_phantom_procs`로 확인하고(`false` = 해제, `true` = 제한), dumpsys의 `max_phantom_processes`는 `adb shell "dumpsys activity settings | grep max_phantom_processes"`(Windows는 `| findstr max_phantom_processes`)로 확인하세요. 정수 `0`/`1`은 `Boolean.parseBoolean`에서 둘 다 `false`로 읽혀 개발자 옵션 스위치가 반응하지 않습니다.
- **개발자 옵션 스위치와 프로퍼티**: AOSP 개발자 옵션 스위치는 `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` 프로퍼티를 쓰고, `Settings.Global` 값이 비어 있지 않으면 그 값이 우선합니다. PadGuard가 스위치를 바꾼 뒤 개발자 옵션에서 직접 토글했는데 반응하지 않으면 Service Doctor의 안내와 `adb shell settings get global settings_enable_monitor_phantom_procs` 값을 확인하세요.
- **배터리 최적화 제외를 PC ADB로 한 번에**: [알림 점검] 목록 아래 **[N개 ADB 명령 복사]** 블록을 붙여넣어 실행합니다(Doze 화이트리스트 `adb shell dumpsys deviceidle whitelist +<pkg>`).
- **타일이 '권한 필요'로 표시될 때**: [보호 · 타일] 탭의 [권한과 명령] 카드에서 ADB 명령을 한 번 실행하거나 Shizuku를 연결하거나 KernelSU에서 `su`를 허용하세요.
- **타일이 앱을 열 때**: 값 쓰기가 실패한 경우에만 앱이 열립니다. [보호 · 타일] 탭에서 권한 상태를 확인하세요.

</details>

<details>
<summary><b>개발 · 빌드</b></summary>

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), Gradle 없음
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # 데스크톱 JVM 테스트
```

- 패키지 `dev.warage.padguard` · 순수 Java · minSdk 28 · targetSdk 35
- 릴리스 노트: `docs/releases/` · 상세 이력: `CHANGELOG.md`

</details>

## 라이선스

GPL-3.0-only · [LICENSE](LICENSE) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
