<div align="center">

# PadGuard

[한국어](../README.md) | English | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

Switch the child-process limit on your OPPO Pad Mini (OPD2515 · ColorOS 17) from a Quick Settings tile, and check the battery, notification and auto-start settings of apps whose notifications arrive late.

**[⬇ Download PadGuard-1.0.1.apk](https://github.com/WaraGe/PadGuard/releases/download/v1.0.1/PadGuard-1.0.1.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.1/PadGuard-1.0.1.apk.sha256) · [Releases](https://github.com/WaraGe/PadGuard/releases/latest)

</div>

## Features

- **Guard · Tile** — turn the child-process limit (`settings_enable_monitor_phantom_procs`) on or off, and toggle it right from a Quick Settings tile.
- **Alerts · Check** — for each tracked app, read the real battery-optimization and notification-permission values and open the auto-start and notification settings screens.
- **Service Doctor** — check the core items at a glance and copy PC ADB commands such as the ColorOS hidden push-blocker check (`deepsleep_switch_state`, `cmd package unstop`).
- **Alert arrival comparison** — record whether an alert really arrived before and after a battery-saving change as **not measured · arrived · delayed · missed**, and share the summary.
- **In-app updates** — download only official GitHub Releases APKs, verified with SHA-256.

## Requirements

| Item | Detail |
|---|---|
| Device | OPPO Pad Mini (OPD2515 · ColorOS 17) |
| Android | 8.0 (API 28) or later · targetSdk 35 |
| Access | one ADB grant or temporary root (`su`) |
| Version | v1.0.1 (versionCode 60) · `dev.warage.padguard` |

## Install and use

1. Download and install the APK above.
2. Open the app and grant access once on the **[Guard · Tile]** tab.
   - **ADB (no root, once)**: `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - Or, with temporary root (Shark-en + KernelSU) active, allow PadGuard's `su` request in KernelSU.
3. In Quick Settings edit (pencil), drag the **PadGuard Child-process limit** tile to where you want it and toggle it from the panel.
4. On **[Alerts · Check]**, search and add apps, then use **[Battery] · [Auto-start] · [Notifications]** to open each screen and allow them.

## Changelog

Earlier versions are on [GitHub Releases](https://github.com/WaraGe/PadGuard/releases), where the changes of every version are listed.

<details>
<summary><b>Permissions · notes · tile states</b></summary>

### Tile states

| Tile | Meaning |
|---|---|
| **Limit lifted** (active) | the child-process limit is off |
| **Limit on** (inactive) | Android's default limit (32 child processes per app) is on |
| **Permission needed** (inactive) | no ADB permission or root yet |

### Permissions (exactly four)

| Permission | Used for |
|---|---|
| `INTERNET` | in-app update check and download (GitHub Releases only) |
| `REQUEST_INSTALL_PACKAGES` | open the system installer for the downloaded update APK |
| `WRITE_SECURE_SETTINGS` | optional, granted once via ADB; changes the child-process limit without root |
| `moe.shizuku.manager.permission.API_V23` | optional, only when the Shizuku app is installed: change and verify the real `ActivityManager` `max_phantom_processes` without root |

- No other permissions (no `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, accessibility or storage).
- **Developer-options menu per ROM (v1.0.1)** — China ROM (`OPD2515`): **Disable permission monitoring**; Global ROM (`OPD2516` · ColorOS 17): **Disable system optimization** (may appear only in the English UI; flips `persist.sys.permission.enable` true → false). When unsure, the app shows both menu names.
- **DeviceConfig control without root (v1.0.1)** — `WRITE_SECURE_SETTINGS` alone may leave the real `ActivityManager` `max_phantom_processes` at 32, so with **Shizuku** (optional) or root `su` PadGuard also runs `device_config put activity_manager max_phantom_processes 2147483647` and verifies it with `dumpsys activity settings`. Only values actually read from the device count as success; when it cannot be read the app says so honestly. DeviceConfig sync blocking is never turned on without your consent.
- Temporary root is lost on reboot. Without `su`, PadGuard uses the ADB permission path.
- Auto-start and recent-app lock cannot be changed by the app, so it only opens the relevant settings screen.
- Settings screens and tile labels may differ by device.

</details>

<details>
<summary><b>Troubleshooting · FAQ</b></summary>

- **Verify the grant (v1.0.1)**: `adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **Read the real `ActivityManager` value (v1.0.1)**: `adb shell "dumpsys activity settings | grep max_phantom_processes"` · restore DeviceConfig `adb shell device_config delete activity_manager max_phantom_processes`

- **Toggle directly via ADB** (no PadGuard permission needed)

  ```bash
  # Lift
  adb shell settings put global settings_enable_monitor_phantom_procs 0
  # Limit
  adb shell settings put global settings_enable_monitor_phantom_procs 1
  ```

  ADB mode changes only this value. Confirm with `adb shell settings get global settings_enable_monitor_phantom_procs` (0 = lifted), and read dumpsys `max_phantom_processes` with `adb shell "dumpsys activity settings | grep max_phantom_processes"` (on Windows `| findstr max_phantom_processes`).
- **Exclude every tracked app from battery optimization over PC ADB**: paste and run the **[Copy N ADB commands]** block below the [Alerts · Check] list (Doze whitelist `adb shell dumpsys deviceidle whitelist +<pkg>`).
- **The tile shows "Permission needed"**: run the ADB command once from the [Permissions & commands] card on the [Guard · Tile] tab, or allow `su` in KernelSU.

</details>

<details>
<summary><b>Development · build</b></summary>

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), no Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # desktop JVM tests
```

- Package `dev.warage.padguard` · pure Java · minSdk 28 · targetSdk 35
- Release notes: `docs/releases/` · full history: `CHANGELOG.md`

</details>

## License

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
