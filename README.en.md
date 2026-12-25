# PadGuard

[한국어](README.md) | English | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[Latest APK](https://github.com/WaraGe/PadGuard/releases/latest) · [Changelog](CHANGELOG.md) · [v0.0.2 release notes](docs/releases/v0.0.2.md)

> **`v0.0.2` benchmark & stabilization** — three low-risk improvements picked from a Termux / ColorOS app-and-docs benchmark plus stability fixes: (1) a `device_config sync_disabled_for_tests` status row with an explicit, confirmed pin/restore button, (2) one-tap **diagnostic copy/share**, (3) an alerts **"needs attention" summary** with attention-first order. Fixed the tile rapid-double-tap race, the post-reboot su cache, the auto-theme recreate during work, and su timeout cleanup.

## What changed in v0.0.2

- **DeviceConfig sync (`sync_disabled_for_tests`)**: su reads `device_config get_sync_disabled_for_tests` (Android 13+: `persistent` / `until_reboot` / `none`; Android 12 falls back to `is_sync_disabled_for_tests` `true`/`false`) and shows it honestly in the **[Guard · Tile]** status card, with a warning when a DeviceConfig value can be overwritten by GMS after a reboot. The **[Block sync permanently] / [Turn sync back on]** button only runs after an opaque confirm dialog and verifies the mode by re-reading. The dialog states that this global test switch can block automatic recovery (RescueParty, rollback) of other Android settings and should be turned back on before an OS update. Only a sync block PadGuard set itself is restored to `none` when the limit goes back on. The [ADB / ROOT] card also offers ADB copy buttons for the same commands.
- **One-tap diagnostic copy/share**: a plain-text report of the verdict, raw values, sync mode, permission/su state, notification-guard counts and device/Android version (unreadable values are `unknown`).
- **Alerts summary & order**: a `needs attention N / M` (or `all set`) row above the list; apps with battery limited or notifications blocked are drawn on top (the saved order is unchanged).
- **Fixes**: rapid double tap on the tile no longer starts two su toggles (`SingleFlight` gate), `onTileAdded` refreshes at once, the su cache is invalidated after a reboot (`sameBoot`), the tile's quick state uses a same-boot 24h DeviceConfig cache, auto-theme flips during work defer the recreate (`DeferredRecreate`), and su timeouts use SIGKILL (`destroyForcibly`), reap, a short bounded drain join and closed stdin (`RootRunner`).
- **Verification**: `sh tests/run-tests.sh` ALL TESTS PASSED — 9,946 checks. Release notes: [docs/releases/v0.0.2.md](docs/releases/v0.0.2.md)

## What it does

### 1) Child-process limit — Quick Settings tile + one-tap toggle

Lift Android's 32-process cap only while using apps like iDroid that spawn hundreds of child processes, then turn it back on — straight from a **Quick Settings tile**.

| Tile | Meaning |
|---|---|
| **Limit lifted** (active) | `settings_enable_monitor_phantom_procs = 0` or `max_phantom_processes` unlimited |
| **Limit on** (inactive) | Android default (32 child processes per app) is active |
| **Permission needed** (unavailable) | PadGuard has neither the ADB permission nor root yet |

- **What it reads (honestly)**
  - `Settings.Global` `settings_enable_monitor_phantom_procs` — the exact key written by Developer options → "Disable child process restrictions" (Android 12L+). `0` = lifted, `1` or unset = limited.
  - `DeviceConfig` `activity_manager max_phantom_processes` — AOSP default 32, unlimited `2147483647`. Some China ROMs leave the global key `null` and use only this value. Reading/writing it needs shell (ADB) or `su`.
  - Either mechanism lifted → "Limit lifted"; anything unreadable is shown as "Check needed", never guessed.
- **How it toggles (three layers, never lies)**
  1. **With `WRITE_SECURE_SETTINGS`** → writes via `Settings.Global.putInt()` and **re-reads to verify**. No root.
  2. **Otherwise, with `su` (temporary root)** → runs `settings put global settings_enable_monitor_phantom_procs <0|1>` plus `device_config put/delete activity_manager max_phantom_processes` with an 8-second timeout and verifies by re-reading. Denial, timeout and launch failure each get their own message.
  3. **With neither** → changes nothing, shows "Permission needed (ADB or root)" and a **one-tap copy ADB command**. Tapping the tile opens the same guide in the app.
- The **[Guard · Tile]** tab mirrors the same state and toggle; after a change it calls `TileService.requestListeningState()` so the tile refreshes immediately.
- `su` always runs on a background thread — the UI thread never blocks.

### 2) China-ROM "keep notifications alive" one-tap checker

Track only the apps you care about (installed suggestions: KakaoTalk `com.kakao.talk`, Baemin `com.sampleapp`, Gmail `com.google.android.gm`, PadCTS `dev.warage.padcts`, NextStop `dev.warage.nextstop`, PadLink `dev.warage.padlink`, iDroid panel `dev.idroid.panel`) and **search/add any installed app**.

| Item | What PadGuard really does |
|---|---|
| Battery optimization exemption | `PowerManager.isIgnoringBatteryOptimizations(pkg)` — a **real live check** ("exempt / limited") |
| Notification state | `AppOpsManager.checkOpNoThrow("android:post_notification")` — allowed / blocked / **check needed** when unreadable |
| Battery settings | Opens the `IGNORE_BATTERY_OPTIMIZATION_SETTINGS` list, falls back to App info |
| Auto-start | Tries 10 ColorOS/OPlus internal screen candidates, newest package first; if none opens, falls back to App info with a toast |
| Notification settings | `APP_NOTIFICATION_SETTINGS` (package + UID extras), falls back to App info |
| App info | `APPLICATION_DETAILS_SETTINGS` (`package:` URI) |
| Recents lock · fast freeze | Cannot be read → shown as **manual-check tips only** |

- **Nothing is invented.** ColorOS auto-start, recents-lock and fast-freeze states are not readable by normal apps, so PadGuard labels them "shortcut / manual check".
- Includes copyable ColorOS **recents lock (padlock)** steps and **fast freeze (`com.oplus.athena`)** disable/re-enable commands. PadGuard **never runs them automatically**.

### 3) Same app frame as PadFont / PadCTS

- **Background**: pure neutral solid only — light `#F5F6F8`, dark `#0E1014` (no colored gradients or orbs).
- **Bottom dock**: 3-tab Liquid Glass capsule — **Guard · Tile** / **Alerts · Check** / **Settings · Guide**.
- **Two independent transparency sliders**: dock (`dock_glass_pct`, default 35%) and card (`card_glass_pct`, default 20%), truly clear at 100%. **Every dialog/popup is fixed opaque (`DIALOG_PERCENT = 0`)** regardless of the sliders.
- **Theme**: Auto (system) / Light / Dark.
- **Five app icons** (`activity-alias` switch, synced instantly with the in-app header logo):
  1. **Classic Guard** — dark tile, white shield outline, blue bolt
  2. **Mono Dark** — black tile, white shield + toggle
  3. **Minimal White** — light tile, dark shield outline, blue toggle
  4. **Quick Tile** — blue tile, white toggle switch
  5. **Alert Guard** — amber tile, white bell + small shield badge
- **In-app update**: launch popup ON/OFF, daily auto check, manual check, SHA-256 verification against the `WaraGe/PadGuard` GitHub Releases APK + `.sha256`, 403 rate-limit fallback to the `github.com/…/releases/latest` 302 redirect, pre-install signer/version compatibility check.
- **Six languages**: 한국어 · English · 中文 · 日本語 · Русский · ไทย (other locales fall back to English).
- **Clear sections**: each tab owns one kind of work, every card has its own section overline (`PHANTOM PROCESS`, `ONE-TAP`, `ADB / ROOT`, `QUICK SETTINGS`, `NOTIFICATION GUARD`, `ADD APP`, `COLOROS TIPS`, `THEME`, `LIQUID GLASS · DOCK / CARD`, `LANGUAGE`, `APP ICON`, `UPDATE`, `GUIDE`). Buttons and rows are at least 48dp tall.

## Install and use

1. Download `PadGuard-0.0.2.apk` from [Latest release](https://github.com/WaraGe/PadGuard/releases/latest) and install it (check the `.sha256` if you like).
2. Open the app → **[Guard · Tile]** tab and pick one path:
   - **ADB permission (no root, once)**
     ```bash
     adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS
     ```
     Or, with temporary root active (Shark-en v2.6.1 + KernelSU v3.3.1), allow PadGuard's `su` request in KernelSU.
   - **Toggle directly via ADB** (no app permission needed)
     ```bash
     # Lift
     adb shell settings put global settings_enable_monitor_phantom_procs 0
     # Limit
     adb shell settings put global settings_enable_monitor_phantom_procs 1
     ```
3. **Add the Quick Settings tile**: pull down the notification shade → edit (pencil) → press and drag the **PadGuard Child-process limit** tile up. Toggle it right from the shade.
4. On **[Alerts · Check]**, search and add apps, then use **[Battery] · [Auto-start] · [Notifications]** to open each screen and allow them.

> Temporary root is lost on a full reboot. PadGuard uses `su` only when it is available; otherwise it uses the ADB permission path or shows the guide.

## Permissions (exactly three)

| Permission | Used for |
|---|---|
| `INTERNET` | In-app update check/download (official GitHub Releases only) |
| `REQUEST_INSTALL_PACKAGES` | Opens the system installer for the downloaded update APK |
| `WRITE_SECURE_SETTINGS` | Optional, granted once via ADB; used only to change `settings_enable_monitor_phantom_procs` without root. Without it, temporary root (`su`) still works |

- No other permissions: no `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, accessibility or storage.
- With Android 11+ package visibility, the app list only sees **launchable apps** and the packages named in `<queries>`: `com.kakao.talk`, `com.sampleapp`, `com.google.android.gm`, `dev.warage.padcts`, `dev.warage.nextstop`, `dev.warage.padlink`, `dev.idroid.panel`, plus the auto-start candidates (`com.oplus.battery`, `com.oplus.safecenter`, `com.coloros.safecenter`, `com.oppo.safe`, `com.oneplus.security`, `com.coloros.oppoguardelf`).

## Honest limits (not verified yet)

- **Not yet verified on a physical OPD2515 · ColorOS 17.** This build environment had neither an accelerated emulator (KVM) nor a connected tablet, so live UI, tile rendering and the real `su`/ADB toggle have not been checked.
- ColorOS 17 **Quick Settings tile rendering** (label/subtitle/active state) and the tile's `su` toggle remain to be verified on device.
- **ColorOS auto-start screen candidates** follow the same pattern as PadCTS v1.2; which candidate actually opens on OPD2515 needs an on-device check (falls back to App info when none opens).
- Auto-start, recents-lock and fast-freeze **states cannot be read** (shown as shortcuts / manual checks only).
- Notification state is read from the `post_notification` app-op; unreadable modes show "check needed".
- The real output of `device_config get_sync_disabled_for_tests` / `set_sync_disabled_for_tests persistent`, its persistence across a reboot, the tile `onTileAdded`/double-tap gate and the deferred auto-theme recreate still need an on-device check.

## Build and tests

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), no Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# Desktop JVM tests (no Android device needed)
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- Package `dev.warage.padguard` · `versionName 0.0.2` · `versionCode 2` · minSdk 28 · targetSdk 35 · pure Java.
- Test suites: `PhantomProcessTest` (parsing, verdicts, command generation, timeout/denial handling, tile mapping, sync mode, `sameBoot`, tile gate) · `TrackerTest` (tracked-app CRUD, serialization, ColorOS intent candidate fallback, `attentionFirst` order) · `LangTest` (6-language 300-key integrity, placeholder parity, source keys exist) · `UiModelTest` (tabs, section separation, `DIALOG_PERCENT=0`, neutral background, light/dark contrast, `dock_glass_pct 0/35/100` and `card_glass_pct 0/20/100` contrast, five-icon consistency, 48dp touch targets, four opaque dialogs, seven README links) · `AppUpdaterTest` (403→302 fallback, SHA-256, manifest's 3 permissions) · `SliderTouchTest` (touch state machine, 6dp track) · `RootRunnerTest` (real `sh` timeout, grandchild pipe, closed stdin) — **9,946 checks** total.
- Signing: APK Signature Scheme **v3-only** dedicated key (`/workspace/padguard-keystore`, private).

## Files

- `docs/releases/v0.0.2.md` — release notes (size, hash, certificate fingerprint, verification)
- `CHANGELOG.md` — version history
- `docs/icon.png` — default icon preview

## License

GPL-3.0-only. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
