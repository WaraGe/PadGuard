<div align="center">

# PadGuard

[한국어](README.md) | English | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[Latest APK](https://github.com/WaraGe/PadGuard/releases/latest) · [Changelog](CHANGELOG.md) · [v0.2.8 release notes](docs/releases/v0.2.8.md)

Switch the child-process limit on or off from Quick Settings and check why notifications are delayed. Add apps to the tracker, review battery and notification settings, then check auto-start and recent-app locks manually. In Service Doctor, filter items that need attention and review the ADB commands before running them.

**v0.2.8** · per-item checkboxes in the selection import with reserved tracking for apps not on this device (`TrackerBackup.selectedPackages` · `notify_reserved_chip` · `selected_import_check_caption` · `selected_add_checked_btn`: new apps start ticked, a not-installed app can be ticked as reserved) · score history export and delete (`ScoreHistory.exportJson` · `removeApp` · `count` · `appCount` · `protect_history_export_btn` · `protect_history_clear_app` · `protect_history_clear_all` · `REQ_HISTORY_EXPORT`: per-app / whole clear, standalone JSON export) · cross-patch update card collapse/expand, release page and signing-key fingerprint (`AppUpdater.notesCollapsible` · `notesFull` · `shortFingerprint` · `releasePageUrl` · `isAllowedReleasePageUrl` · `update_notes_more` · `update_signer_fingerprint`: `612dfbf9…32948c`) · stricter download URL and hop validation (`isAllowedDownloadUrl` repo paths only · `hasSafePath` · 2,048-char cap · `*.githubusercontent.com` literal path check · `downloadBytes` · `MAX_REDIRECT_HOPS` 5 hops + local fake HTTP server hop-block tests, the real 947-char signed GitHub 302 Location passes) · audit fixes (`ScoreReading.encode` null-value crash guard · `ScoreHistory.record` tracks only tracked apps · removing a tracked app deletes its history immediately) · tests `v028Features` · `v028Audit` · **931 keys** · 659,428 bytes (659.4 KB · 0.66 MB · SHA-256 `b81c2e78697e35c2c15de3fe4a78786e7f25b0aac7ed37f5c840ba0dd56bf0a7`) · 67,444 checks (`sh tests/run-tests.sh`). Previous features kept: `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit.

**v0.2.2** · A deep audit of the alert comparison and Doze end confirmation fixes the 32 KB pref bound (`MAX_ENCODED_CHARS`), corrupt-state decoding and clock rollback, and the share summary (`AlertCompare.shareSummary`) now masks line breaks, Unicode spaces, letter case and prefixed secret keys. The ADB card adds a copy-only **ColorOS hidden push blockers** block (`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`): ColorOS Sleep standby optimization (`deepsleep_switch_state`) and `cmd package unstop` for apps stuck in the stopped state. The Doze test (`DozeTest`) end confirmation stays. Tests: `AlertCompareTest` (`v022Audit` · `v022Features`) via `run-tests.sh`.

> Not yet verified on a physical OPD2515 · ColorOS 17. This build environment had neither an accelerated emulator (KVM) nor a connected tablet, so live UI, tile rendering and the real `su`/ADB toggle have not been checked.

## Install and use

<div align="left">

1. Download `PadGuard-0.2.8.apk` from [Latest release](https://github.com/WaraGe/PadGuard/releases/latest) and install it (check the `.sha256` if you like).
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
     > ADB mode changes only this value. The dumpsys max_phantom_processes=32 can stay, so confirm with `adb shell settings get global settings_enable_monitor_phantom_procs` (0 = lifted) and read dumpsys with the quoted `adb shell "dumpsys activity settings | grep max_phantom_processes"` (on Windows `| findstr max_phantom_processes` works too).
3. **Add the Quick Settings tile**: pull down the notification shade → edit (pencil) → press and drag the **PadGuard Child-process limit** tile up. Toggle it right from the shade.
4. On **[Alerts · Check]**, search and add apps, then use **[Battery] · [Auto-start] · [Notifications]** to open each screen and allow them.

</div>

> Temporary root is lost on a full reboot. PadGuard uses `su` only when it is available; otherwise it uses the ADB permission path or shows the guide.

| Tile | Meaning |
|---|---|
| **Limit lifted** (active) | `settings_enable_monitor_phantom_procs = 0` or `max_phantom_processes` unlimited |
| **Limit on** (inactive) | Android default (32 child processes per app) is active |
| **Permission needed** (unavailable) | PadGuard has neither the ADB permission nor root yet |

## Permissions (exactly three)

| Permission | Used for |
|---|---|
| `INTERNET` | In-app update check/download (official GitHub Releases only) |
| `REQUEST_INSTALL_PACKAGES` | Opens the system installer for the downloaded update APK |
| `WRITE_SECURE_SETTINGS` | Optional, granted once via ADB; used only to change `settings_enable_monitor_phantom_procs` without root. Without it, temporary root (`su`) still works |

<div align="left">

- No other permissions: no `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, accessibility or storage.
- With Android 11+ package visibility, the app list only sees **launchable apps** and the packages named in `<queries>`: `com.kakao.talk`, `com.sampleapp`, `com.google.android.gm`, `dev.warage.padcts`, `dev.warage.nextstop`, `dev.warage.padlink`, `dev.idroid.panel`, plus the auto-start candidates (`com.oplus.battery`, `com.oplus.safecenter`, `com.coloros.safecenter`, `com.oppo.safe`, `com.oneplus.security`, `com.coloros.oppoguardelf`).

</div>

<details>
<summary>Build and tests</summary>

<div align="left">

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), no Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# Desktop JVM tests (no Android device needed)
sh tests/run-tests.sh      # ALL TESTS PASSED
```

</div>

<div align="left">

- Package `dev.warage.padguard` · `versionName 0.2.8` · `versionCode 38` · minSdk 28 · targetSdk 35 · pure Java.
- Tests also cover the v0.2.2 ColorOS push-blocker block, the audit regressions and Doze end confirmation (`AlertCompareTest` · `v022Features` · `v022Audit`).

</div>

</details>

## License

GPL-3.0-only. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

[Previous README](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.en.md)

</div>
