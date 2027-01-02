<div align="center">

<img src="icon.png" width="112" alt="PadGuard app icon">

# PadGuard

[한국어](../README.md) | English | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

Switch the child-process limit on your **OPPO Pad Mini (OPD2515 · ColorOS 17)** from a Quick Settings tile,  
and check the battery, notification and auto-start settings of apps whose notifications arrive late.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2028)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Version](https://img.shields.io/badge/version-v1.0.4%20(63)-1F6FEB?style=flat-square)
![License](https://img.shields.io/badge/license-GPL--3.0--only-555555?style=flat-square)

**[⬇ Download PadGuard-1.0.4.apk](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk.sha256) · [Releases](https://github.com/WaraGe/PadGuard/releases/latest)

<sub>PadGuard app icon · child-process limit and notification checks in one place</sub>

</div>

## Features

- **Guard · Tile** — turn the child-process limit (`settings_enable_monitor_phantom_procs`) on or off and toggle it right from a Quick Settings tile. The Global switch is written as the strings `false` (lift · Developer options switch ON) / `true` (limit · switch OFF) that Android `FeatureFlagUtils` parses.
- **Alerts · Check** — for each tracked app, read the real battery-optimization and notification-permission values and open the auto-start and notification settings screens.
- **Service Doctor** — check the core items at a glance and copy PC ADB commands such as the ColorOS hidden push-blocker check (`deepsleep_switch_state`, `cmd package unstop`). When the `persist.sys.fflag.override` property is set, it says so honestly.
- **Alert arrival comparison** — record whether an alert really arrived before and after a battery-saving change as **not measured · arrived · delayed · missed**, and share the summary.
- **In-app updates** — download only official GitHub Releases APKs, verified with SHA-256.

## Requirements

| Item | Detail |
|---|---|
| Device | OPPO Pad Mini (OPD2515 · ColorOS 17) |
| Android | 8.0 (API 28) or later · targetSdk 35 |
| Access | one ADB grant (`WRITE_SECURE_SETTINGS`) · Shizuku (optional) · temporary root (`su`) |
| Version | v1.0.4 (versionCode 63) · `dev.warage.padguard` |

## Install and use

1. Download and install the APK above.
2. Open the app and grant access once on the **[Guard · Tile]** tab.
   - **ADB (no root, once)**: `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - **Shizuku (optional · no root)**: start the Shizuku app with ADB (wireless debugging) and allow PadGuard — it then changes and verifies the real limit through `device_config`.
   - **Temporary root (Shark-en + KernelSU)**: allow PadGuard's `su` request in KernelSU.
3. In Quick Settings edit (pencil), drag the **PadGuard Child-process limit** tile where you want it and toggle it from the panel.
4. On **[Alerts · Check]**, search and add apps, then use **[Battery] · [Auto-start] · [Notifications]** to open each screen and allow them.

## Changelog

Version-by-version changes live on [GitHub Releases](https://github.com/WaraGe/PadGuard/releases) and in [`docs/releases/`](docs/releases/). Earlier versions are on the same page.

<details>
<summary><b>Permission setup · notes · tile states</b></summary>

### Access methods at a glance

| Method | Setup | What it can change | Notes |
|---|---|---|---|
| **One-time ADB grant** | On a PC: `pm grant --user 0 … WRITE_SECURE_SETTINGS` | Global switch (`false`/`true`) | simplest · no root |
| **Shizuku (optional)** | start the Shizuku app with ADB (wireless debugging) | Global switch + `device_config max_phantom_processes` + real-value verification | no root · Shizuku must be running when the app opens |
| **Temporary root `su`** | Shark-en + KernelSU | same as above | lost on reboot |
| **Plain install only** | none | nothing (guide only) | the tile shows "Permission needed" |

### Developer-options menu per ROM

- **China ROM (`OPD2515`)**: in Developer options, turn on **Disable permission monitoring**.
- **Global ROM (`OPD2516` · ColorOS 17)**: in Developer options, turn on **Disable system optimization** — it may appear only in the English UI, and it flips `persist.sys.permission.enable` from `true` to `false`.
- When unsure, the app shows both menu names. After the grant, you can turn the menu back to its original state (off).

### Two values that change the child-process limit

- **Global switch** `settings_enable_monitor_phantom_procs` — the value behind the Developer options **Disable child process restrictions** switch. AOSP `FeatureFlagUtils` reads it with `Boolean.parseBoolean()`, so PadGuard writes the strings **`false`** (lift · switch ON) / **`true`** (limit · switch OFF). The old integers `0`/`1` both read as `false` and never moved the switch (fixed in v1.0.4).
- **DeviceConfig** `activity_manager max_phantom_processes` — default 32. With Shizuku or `su`, PadGuard raises it to `2147483647` and restores the previous value (delete when it was `null`) when limiting again. A change is called success only after the real `ActivityManager` value read from `dumpsys activity settings` confirms it.
- **Reference property** `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` — PadGuard never changes it. AOSP `FeatureFlagUtils` falls back to this property when the `Settings.Global` value is empty, and the Service Doctor shows the value honestly when it is set.
- `device_config set_sync_disabled_for_tests` is never changed as a side effect of a toggle — only by the explicit sync button you confirm (and restored on "limit on" when PadGuard itself set it).

### Tile states

| Tile | Meaning |
|---|---|
| **Limit lifted** (active) | the child-process limit is off (real ActivityManager value verified, or the Global switch `false` in ADB-only mode) |
| **Monitoring off · Global** (active) | ADB permission only and the Global switch is `false` — the real ActivityManager value still needs a separate check |
| **Limit on** (inactive) | Android's default limit (32 child processes per app) is on |
| **Check needed** / **Permission needed** (inactive) | no value yet, or no permission/root/Shizuku yet — tap to toggle or open the guide |

### Permissions (exactly four)

| Permission | Used for |
|---|---|
| `INTERNET` | in-app update check and download (GitHub Releases only) |
| `REQUEST_INSTALL_PACKAGES` | open the system installer for the downloaded update APK |
| `WRITE_SECURE_SETTINGS` | optional, granted once via ADB; changes the child-process limit without root |
| `moe.shizuku.manager.permission.API_V23` | optional, only when the Shizuku app is installed: change and verify the real `ActivityManager` `max_phantom_processes` without root |

- No other permissions (no `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, accessibility or storage).
- Package `dev.warage.padguard`, signed with one fixed release key (in-app updates verify the signer and SHA-256).
- Auto-start and recent-app lock cannot be changed by the app, so it only opens the relevant settings screen.
- Settings screens and tile labels may differ by device.

</details>

<details>
<summary><b>Troubleshooting · FAQ</b></summary>

- **Verify the grant**: `adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **Read the real `ActivityManager` value**: `adb shell "dumpsys activity settings | grep max_phantom_processes"` · restore DeviceConfig `adb shell device_config delete activity_manager max_phantom_processes`
- **Toggle directly via ADB** (no PadGuard permission needed)

  ```bash
  # Lift (Developer options "Disable child process restrictions" ON)
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false
  # Limit (switch OFF)
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true
  ```

  ADB mode changes only this value. Confirm with `adb shell settings get global settings_enable_monitor_phantom_procs` (`false` = lifted, `true` = limit), and read dumpsys `max_phantom_processes` with `adb shell "dumpsys activity settings | grep max_phantom_processes"` (on Windows `| findstr max_phantom_processes`). The integers `0`/`1` both parse as `false` in `Boolean.parseBoolean`, so the Developer options switch does not react.
- **Developer options switch and the property**: the AOSP Developer options switch writes the `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` property, and a non-empty `Settings.Global` value takes priority over it. If toggling the Developer options switch by hand does not respond after PadGuard changed it, check the Service Doctor note and `adb shell settings get global settings_enable_monitor_phantom_procs`.
- **Exclude every tracked app from battery optimization over PC ADB**: paste and run the **[Copy N ADB commands]** block below the [Alerts · Check] list (Doze whitelist `adb shell dumpsys deviceidle whitelist +<pkg>`).
- **The tile shows "Permission needed"**: run the ADB command once from the [Permissions & commands] card on the [Guard · Tile] tab, connect Shizuku, or allow `su` in KernelSU.
- **The tile opens the app**: that happens only when writing the value failed. Check the permission state on the [Guard · Tile] tab.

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
