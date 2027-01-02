<div align="center">

# PadGuard

한국어 | [English](docs/README.en.md) | [简体中文](docs/README.zh-CN.md) | [繁體中文](docs/README.zh-TW.md) | [日本語](docs/README.ja.md) | [Русский](docs/README.ru.md) | [ไทย](docs/README.th.md)

**OPPO Pad Mini(OPD2515 · ColorOS 17)**에서 자식 프로세스 제한을 빠른 설정 타일로 켜고 끄고, 알림이 늦게 오는 앱의 배터리·알림·자동 시작 설정을 점검하는 앱입니다.

**[⬇ PadGuard-1.0.2.apk 내려받기](https://github.com/WaraGe/PadGuard/releases/download/v1.0.2/PadGuard-1.0.2.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.2/PadGuard-1.0.2.apk.sha256) · [릴리스 페이지](https://github.com/WaraGe/PadGuard/releases/latest)

</div>

## 주요 기능

- **보호 · 타일** — 자식 프로세스 제한(`settings_enable_monitor_phantom_procs`)을 켜고 끄며, 빠른 설정 타일로 바로 전환합니다.
- **알림 점검** — 추적 앱마다 배터리 최적화·알림 권한을 실제 값으로 읽어 보여 주고, 자동 시작·알림 설정 화면으로 이동합니다.
- **Service Doctor** — 핵심 항목을 한눈에 보고, ColorOS 숨은 푸시 차단 점검(`deepsleep_switch_state`, `cmd package unstop`) 같은 PC ADB 명령을 모아 복사합니다.
- **알림 도착 비교** — 절전 설정 전·후 알림 도착을 **미측정 · 도착 · 지연 · 미도착**으로 기록하고 요약을 공유합니다.
- **앱 내 업데이트** — GitHub Releases의 공식 APK만 SHA-256으로 검증해 받습니다.

## 지원 환경

| 항목 | 내용 |
|---|---|
| 대상 기기 | OPPO Pad Mini (OPD2515 · ColorOS 17) |
| Android | 8.0 (API 28) 이상 · targetSdk 35 |
| 권한 부여 | ADB 한 번 또는 임시 루팅(`su`) 중 하나 |
| 버전 | v1.0.2 (versionCode 61) · `dev.warage.padguard` |

## 설치 및 사용법

1. 위 APK를 받아 설치합니다.
2. 앱을 열고 **[보호 · 타일]** 탭에서 권한을 한 번 허용합니다.
   - **ADB (루트 없음, 1회)**: PC에서 `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - 또는 임시 루팅(Shark-en + KernelSU)이 켜져 있으면 KernelSU에서 PadGuard의 `su` 요청을 허용합니다.
3. 빠른 설정 편집(연필)에서 **PadGuard 자식 프로세스 제한** 타일을 원하는 자리에 끌어다 놓고, 패널에서 바로 켜고 끕니다.
4. **[알림 점검]** 탭에서 앱을 검색해 추가하고 **[배터리 설정] · [자동 시작] · [알림 설정]** 버튼으로 각 화면을 열어 허용합니다.

## 변경 이력

이전 버전은 [GitHub Releases](https://github.com/WaraGe/PadGuard/releases)에서 받을 수 있으며, 버전별 변경 이력도 이 페이지에 있습니다.

<details>
<summary><b>권한 · 주의사항 · 타일 상태</b></summary>

### 타일 상태

| 타일 표시 | 뜻 |
|---|---|
| **제한 해제됨** (활성) | 자식 프로세스 제한이 풀린 상태 |
| **제한 켜짐** (비활성) | Android 기본값(앱당 자식 프로세스 32개) 제한이 켜진 상태 |
| **권한 필요** (비활성) | 아직 ADB 권한이나 루트가 없는 상태 |

### 권한 (정확히 4개)

| 권한 | 쓰는 곳 |
|---|---|
| `INTERNET` | 앱 내 업데이트 확인·다운로드 (GitHub Releases만) |
| `REQUEST_INSTALL_PACKAGES` | 받은 업데이트 APK의 시스템 설치 화면 열기 |
| `WRITE_SECURE_SETTINGS` | (선택, ADB 1회) 루트 없이 자식 프로세스 제한 값을 바꿀 때 |
| `moe.shizuku.manager.permission.API_V23` | (선택) Shizuku 앱을 설치한 경우에만: 루트 없이 `ActivityManager` `max_phantom_processes`를 실제로 바꾸고 검증할 때 |

- 다른 권한은 없습니다(`POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, 접근성, 저장소 권한 없음).
- **롬별 개발자 옵션 메뉴 (v1.0.1)** — 내수롬(`OPD2515`): **Disable permission monitoring**, 글로벌롬(`OPD2516` · ColorOS 17): **Disable system optimization**(영문 UI에만 보일 수 있음, `persist.sys.permission.enable=true` → `false`). 확실하지 않으면 두 메뉴명을 모두 보여 줍니다.
- **무루팅 DeviceConfig 제어 (v1.0.1)** — `WRITE_SECURE_SETTINGS`만으로는 `ActivityManager`의 실제 `max_phantom_processes`가 32로 남을 수 있어, **Shizuku**(선택)나 루트 `su`가 있으면 `device_config put activity_manager max_phantom_processes 2147483647`과 `dumpsys activity settings` 검증까지 합니다. 실제로 읽은 값만 성공으로 표시하고 확인할 수 없으면 정직하게 안내하며, DeviceConfig 동기화 차단은 동의 없이 켜지 않습니다.
- 임시 루팅은 재부팅하면 풀립니다. `su`가 없으면 ADB 권한 경로로 동작합니다.
- 자동 시작과 최근 앱 잠금은 앱이 직접 바꿀 수 없어 해당 설정 화면으로 안내만 합니다.
- 기기에 따라 설정 화면과 타일 표시가 다를 수 있습니다.

</details>

<details>
<summary><b>문제 해결 · FAQ</b></summary>

- **권한 확인 (v1.0.1)**: `adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **실제 `ActivityManager` 값 확인 (v1.0.1)**: `adb shell "dumpsys activity settings | grep max_phantom_processes"` · DeviceConfig 되돌리기 `adb shell device_config delete activity_manager max_phantom_processes`

- **ADB로 직접 켜고 끄기** (PadGuard 권한 없이도 됩니다)

  ```bash
  # 해제
  adb shell settings put global settings_enable_monitor_phantom_procs 0
  # 제한
  adb shell settings put global settings_enable_monitor_phantom_procs 1
  ```

  ADB 모드에서는 이 값만 바뀝니다. `adb shell settings get global settings_enable_monitor_phantom_procs`(0=해제)로 확인하고, dumpsys의 `max_phantom_processes`는 `adb shell "dumpsys activity settings | grep max_phantom_processes"`(Windows는 `| findstr max_phantom_processes`)로 확인하세요.
- **배터리 최적화 제외를 PC ADB로 한 번에**: [알림 점검] 목록 아래 **[N개 ADB 명령 복사]** 블록을 붙여넣어 실행합니다(Doze 화이트리스트 `adb shell dumpsys deviceidle whitelist +<pkg>`).
- **타일이 '권한 필요'로 표시될 때**: [보호 · 타일] 탭의 [권한과 명령] 카드에서 ADB 명령을 한 번 실행하거나 KernelSU에서 `su`를 허용하세요.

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
