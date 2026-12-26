# PadGuard

[한국어](README.md) | English | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[Latest APK](https://github.com/WaraGe/PadGuard/releases/latest) · [Changelog](CHANGELOG.md) · [v0.1.1 release notes](docs/releases/v0.1.1.md)

> **`v0.1.1` Guard quick-check badge · HTML empty comments / CDATA fix · type-safe preferences** — (1) a **one-line quick-check badge** at the top of the Guard tab's status card (`QuickAction` — `Ready · ADB + su` / `Ready · ADB permission` / `Ready · su available`; without permission it reads `ADB permission needed · grant once` with a **[Permission guide]** button, and an unreadable state offers **[Check again]**), (2) `AppUpdater.readHtmlTag` now closes the HTML5 empty comments `<!-->` and `<!--->` at once, ends CDATA only at `]]>`, skips a DOCTYPE internal subset `[ … ]` as one declaration, and the first-link fallback also skips DOCTYPE / processing instructions / CDATA — one shared `skipComment` · `skipDeclaration` · `classifyConstruct` skipper with every chunk boundary and linear-time regression tests, (3) `SharedPreferences` values of another type no longer crash the launch path (`ClassCastException`) thanks to `MainActivity.prefBool` · `prefLong` · `prefStr` and the `Views.disclosure` guard.

## What changed in v0.1.1

- **Guard quick-check badge (`QuickAction`, `quickActionRow`)**: right under the status pill and description of the Guard tab's status card, one line says at a glance whether PadGuard can act right now — `Ready · ADB + su`, `Ready · ADB permission`, `Ready · su available`; with neither permission it shows the warning `ADB permission needed · grant once` and a **[Permission guide]** button (the dialog with the copyable ADB grant command); when PadGuard can act but the verdict could not be read it shows `State unknown · re-check needed` and **[Check again]**. Ready states add no extra button because the toggle card right below is the next step. Every label is checked against the 360 dp one-line budget in all six languages.
- **`AppUpdater.readHtmlTag` — HTML5 empty comments · CDATA · DOCTYPE subset (v0.1.1 fix)**: `<!-->` and `<!--->` used to stay open to the end of the document (hiding the canonical link after them and failing the update check); they now close at once as in the HTML5 tokenizer. CDATA ends only at `]]>`, so a `>` inside a section no longer exposes the rest of it, and a DOCTYPE internal subset `[ … ]` is skipped as one declaration. The first-link fallback (`scanHtmlTagBytes`) skips comments, DOCTYPE, processing instructions and CDATA too. Both scanners share `skipComment` · `skipDeclaration` · `classifyConstruct`; every chunk boundary and linear time (400k empty comments, 1.5 MB CDATA, 130k markers) are pinned by regression tests.
- **`SharedPreferences` type-mismatch guard (`ClassCastException`)**: when a stored value has another type (a hand-edited or restored preferences file, a key that once held a different type), `getBoolean`/`getLong`/`getString` throw `ClassCastException` — and on the launch path (`onCreate` → `loadUpdateState`) that killed the app before its first frame. Every update preference and the icon id are now read through `MainActivity.prefBool` · `prefLong` · `prefStr`, and `Views.disclosure` guards its stored open/closed flag with try/catch (`PhantomGuard`'s cache reads were already guarded).
- **Deep audit re-check**: the tile's single-flight gates (double tap), no-su-on-main-thread and reopened-panel `refreshTile`; every `PhantomGuard` cache write stamping `boot_count` with `CACHE_LOCK`/epoch; `RootRunner` timeout SIGKILL, grandchild pipe and closed stdin; `TrackerBackup` JSON limits (4 MB, depth 64, BOM) — re-pinned by `PhantomProcessTest.v011Audit` and `TrackerTest`.
- **Verification**: `sh tests/run-tests.sh` ALL TESTS PASSED — 17,398 checks (391 string keys). Release notes: [docs/releases/v0.1.1.md](docs/releases/v0.1.1.md)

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
| Recents lock | Cannot be read → **manual-check tips only** |
| Fast freeze (`com.oplus.athena`) | Read-only via su: `pm list packages -d/-e` → **Active / Disabled / Unconfirmed** (commands stay manual) |

- **Nothing is invented.** ColorOS auto-start and recents-lock states are not readable by normal apps, so PadGuard labels them "shortcut / manual check". Fast freeze is shown active/disabled only as far as the su package list allows.
- **Fast-freeze status (read-only)**: the `COLOROS TIPS` card reads `pm list packages -d/-e com.oplus.athena` through su only and shows **Active / Disabled / Unconfirmed**; it never changes the state on its own and keeps the disable/re-enable commands as a copy button.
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

1. Download `PadGuard-0.1.1.apk` from [Latest release](https://github.com/WaraGe/PadGuard/releases/latest) and install it (check the `.sha256` if you like).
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
- Auto-start and recents-lock **states cannot be read** (shown as shortcuts / manual checks only); fast freeze is read through `pm list packages` only while su is available.
- Notification state is read from the `post_notification` app-op; unreadable modes show "check needed".
- On ColorOS 17 the real output of `pm list packages -d/-e com.oplus.athena`, the tile's su re-probe when the panel opens (`refreshFromSuIfStale`), the 360 dp two-line icon labels and the new filter/backup UI, and the corrupt-APK / `REQUEST_INSTALL_PACKAGES` round-trip still need an on-device check.
- Whether `boot_count` really increments on every ColorOS 17 reboot, the real output of `device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests` and persistence of `set_sync_disabled_for_tests persistent`, the ColorOS 17 format of `dumpsys activity settings | grep max_phantom_processes`, the [Re-check all] spinner / `onResume` behaviour, the tile `onTileAdded`/double-tap gate and the deferred auto-theme recreate still need an on-device check.

- v0.0.5 is also unchecked on a device: whether ColorOS 17 keeps an `adb shell dumpsys deviceidle whitelist +<pkg>` entry after a reboot or app update, the ADB-only/su toggle verdict verification against a real DeviceConfig override, the `CACHE_EPOCH` tile probe-vs-tap race, and the new whitelist block / detailed backup-reason layout at 360 dp.
- v0.0.6 is also unchecked on a device: whether the restore (-) commands really remove an entry from the ColorOS 17 Doze allowlist, whether the large 200-HTML fallback / `readHtmlTag` works behind a real proxy, whether the new 3:1 non-text colours are distinguishable on the tablet display, and how the restore toggle/captions wrap at 360 dp.
- v0.0.7 is also unchecked on a device: search filtering and keyboard stability while composing Korean/Japanese with the IME, scrolling/typing feel on a 200-app list, the badge wrapping at 360 dp, `presentDialog` replacement and `onDestroy` cleanup, late tile callbacks after unbind and the `setRootStateIfEpoch` negative-probe race, and pasting lists separated by Unicode separators (`U+3000`, `、`, …).
- v0.0.9 is also unchecked on a device: the SAF file picker on ColorOS 17 and its suggested name, writing/reading the picked document Uri, rotation/return while the picker is open, the two new file buttons and the "Just checked" caption wrapping at 360 dp, and memory feel for a 4 MB file.
- v0.1.0 is also unchecked on a device: the SETTINGS tab's PadGuard info card (version pill, three permission chips wrapping at 360 dp, read-only Athena pill), the "Backup file saved · N tracked apps" snack and caption after a file export (kept across recreation), open-dialog background/text/button colours flipping live with day/night, and comment/quoted-attribute handling on the real GitHub release HTML.
- v0.1.1 is also unchecked on a device: the Guard quick-check badge (its two buttons opening the permission dialog / re-running the check, wrapping at 360 dp in all six languages), empty-comment/CDATA/DOCTYPE-subset handling on the real GitHub release HTML behind a proxy, and a preferences file with mistyped values surviving launch.

## Build and tests

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), no Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# Desktop JVM tests (no Android device needed)
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- Package `dev.warage.padguard` · `versionName 0.1.1` · `versionCode 11` · minSdk 28 · targetSdk 35 · pure Java.
- Test suites: `PhantomProcessTest` (parsing, verdicts, command generation, timeout/denial handling, tile mapping, sync mode, boot stamp/`boot_count`, SDK check commands, `partialLiftOnly`, tile gate, read-only Athena parsing, `cacheFresh`, tile re-probe, dumpsys skip-null, toggle verdict, `CACHE_EPOCH`) · `TrackerTest` (tracked-app CRUD, serialization, ColorOS intent candidate fallback, `attentionFirst` order and delete-index mapping, needs-attention rule, `TrackerBackup` JSON backup/restore (schema/exportedAt, BOM, reasons), `BatteryWhitelist` ADB batch script) · `LangTest` (6-language 391-key integrity, placeholder parity, source keys exist) · `UiModelTest` (tabs, section separation, `DIALOG_PERCENT=0`, neutral background, light/dark contrast, `dock_glass_pct 0/35/100` and `card_glass_pct 0/20/100` contrast, five-icon consistency, 48dp touch targets, five opaque dialogs, seven README links, 360/800 dp layout budgets, `DeferredRecreate` state machine) · `AppUpdaterTest` (403→302 fallback, SHA-256, manifest's 3 permissions, corrupt APK `InstallCheck.CORRUPT`, `upToDateVersion`, pending round-trip order, HTML 200 fallback `tagFromHtml`, tag validation) · `SliderTouchTest` (touch state machine, 6dp track) · `RootRunnerTest` (real `sh` timeout, grandchild pipe, closed stdin, 20 MB stderr flood) — **17,398 checks** total.
- Signing: APK Signature Scheme **v3-only** dedicated key (`/workspace/padguard-keystore`, private).

## Files

- `docs/releases/v0.1.1.md` — release notes (size, hash, certificate fingerprint, verification)
- `CHANGELOG.md` — version history
- `docs/icon.png` — default icon preview

## License

GPL-3.0-only. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
