# PadGuard

[한국어](README.md) | English | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[Latest APK](https://github.com/WaraGe/PadGuard/releases/latest) · [Changelog](CHANGELOG.md) · [v0.2.0 release notes](docs/releases/v0.2.0.md)

> **`v0.2.0` One-sheet full ADB script · Service Doctor All / Needs action filter · Doze alert test · cross-app security audit** — under Service Doctor, [View · copy full ADB script] gathers the PC ADB fixes for detected `! needs you` items, keep-alive commands for the installed tracked apps and the read-only checks on one sheet (`AdbDoctor.fullScript` · `FullScript` · `showFullAdbScriptDialog` · `adb_full_btn`, CMD · PowerShell · Shell chips). The seven-row checklist gains `All 7` / `Needs action N` chips (`ServiceDoctor.filterRows` · `attentionCount` · `doctor_filter_attention`) and the ADB card adds a deep-Doze alert test (`dozeTestScript` · `dozeForceIdle`). The audit fixes PascalCase secret keys (`CAMEL_SECRET_PAIR`), mixed Unicode-space searches (`searchQuery`), the no-su sync hint (`syncConfirmed`) and huge numeric version parts (`compareDigitRuns`).

## What changed in v0.2.0

- **One-sheet full ADB script (`AdbDoctor.fullScript` · `FullScript` · `showFullAdbScriptDialog` · `adb_full_btn`)**: under the Service Doctor checklist, [View · copy full ADB script] opens an opaque dialog with the PC ADB fixes for the detected `! needs you` items (permission grant, battery `dumpsys deviceidle whitelist +…`, `cmd appops set … RUN_ANY_IN_BACKGROUND allow`, `am set-standby-bucket … active`), three keep-alive lines for every installed tracked app (`BatteryWhitelist.keepAliveScript`) and the last four read-only check lines (`AdbDoctor.checkScript`), with [Copy all]. Confirmed rows (including the monitor switch at 1) never add a toggle, so pasting cannot lift the restriction by accident; manual items ADB cannot change (OEM) are only counted. The CMD / PowerShell / Shell chips switch only the piped check line (`findstr` / `Select-String` / device `grep`). PadGuard never runs it.
- **Service Doctor `All` / `Needs action` filter chips (`ServiceDoctor.filterRows` · `attentionCount` · `doctor_filter_attention` · `setDoctorFilter`)**: under the legend, two chips narrow the seven rows to everything that is not `✓ confirmed` (`! needs you` + `? unknown`) in order, keeping the TalkBack `, selected` state and rotation persistence.
- **Self-found feature — Doze alert test (`dozeTestScript` · `dozeForceIdle` · `dozeDeepState` · `dozeUnforce`)**: the single `web_search` attempt was not sent because usage credits ran out, so this was drawn from the Brevent · App Ops · DKMA Monster deep-Doze check procedure already noted here. The ADB / ROOT card shows `force-idle` · `get deep` · `unforce` with [Copy Doze-enter command] / [Copy Doze-exit command] buttons (kept out of the full script).
- **Cross-app security & parser audit (4)**: ① `Diagnostic.CAMEL_SECRET_PAIR` now masks PascalCase-prefixed keys like `AccessToken` / `ClientSecret` ② `TrackerApps.searchQuery` folds a mixed query such as `"kakao\u3000"` so the match and the quoted cause use the same text ③ `ServiceDoctor.actionHint` no longer says 'already confirmed' for a carried persistent sync without su (`syncConfirmed`) ④ `AppUpdater.compareVersions` compares arbitrary-size numeric parts with `compareDigitRuns` (no saturation) and one-lines the `bad release tag` error.
- **Verified**: `sh tests/run-tests.sh` ALL TESTS PASSED — 51,010 checks (683 string keys · `v020Features` · `v020Audit`). Release notes: [docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)

## What changed in v0.1.19

- **'Next step' one-tap fix guide + per-row quick copy (`ServiceDoctor.actionHint` · `hintActionable` · `doctor_hint_title` · `doctor_row_copy_btn` · `doctor_hint_copy_btn`)**: tapping the 'Next step' line or any check row opens an opaque dialog with the exact ADB / OS fix for that row (permission grant, monitoring switch, sync, battery, the three OEM steps, background app-op / standby bucket) and a pinned [Copy fix] button. Rows with something to run show a one-tap 'Copy command' link inside the text column; PadGuard never runs these commands.
- **Summary carries last check & next step (`ServiceDoctor.summaryReport`)**: [Copy summary] now includes the same `Last check · 12-27 17:05`, light recheck caption and `Next step · <title>` lines as the card next to the device environment line; every line is folded and secret-masked, and no raw `adb shell` command is placed in the summary.
- **Clear-history count (`hist_clear_body_count`)**: the confirmation removes the stored entries and now names how many it will clear.
- **Self-found benchmark feature — keep-alive commands for tracked apps (`BatteryWhitelist.keepAliveScript` · `buildKeepAliveSection`)**: inspired by the Monik / DKMA Monster "Allow" procedure, the Notify tab builds a copy-only three-line block per installed tracked app: app-op allow, standby bucket active and Doze whitelist.
- **Cross-app security & parser audit (5)**: ① masks underscore/hyphen suffix segments and array / camelCase secret keys (`CAMEL_SECRET_PAIR`) ② masks no longer cross a line break (`\s*` / `\s+` limited to blanks/tabs) ③ empty normalized versions (`"v"` / `"V"`) are rejected (`normalizeVersion` → `bad release tag`) ④ `OemGuide.cleanRelease` validates the whole token before trimming to 12 chars ⑤ Unicode whitespace-only search text counts as blank (`TrackerApps.searchQuery`).
- **Verified**: `sh tests/run-tests.sh` ALL TESTS PASSED — 51,010 checks (683 string keys · `v020Features` · `v020Audit`). Release notes: [docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)
## What changed in v0.1.18

- **Device environment line (`OemGuide.deviceLine` · `doctor_summary_device`)**: the Service Doctor / OEM guide cards and the diagnostic summary show `OPPO · ColorOS · Android 15 (API 35)` on one line, built only from the OEM name, `Build.VERSION.RELEASE` and `Build.VERSION.SDK_INT` — no serial number, IMEI, account or Android ID. The release text is folded to one line and printed only as a short version token (with a digit, 12 chars max); missing pieces are dropped.
- **Last [Check again] time & 24-hour recheck nudge (`ServiceDoctor.lastCheckLine` · `recheckNotice` · `doctor_last_check` · `doctor_stale_after`)**: only a successful explicit [Check again] read saves `doctor_last_check_ms` and shows `Last check · 12-27 17:05`; a corrupt future time clamps to `BackupStamp.MAX_AT_MS`. Never checked or 24 h passed adds only a light grey `check again recommended` caption (no warning popup).
- **Self-found benchmark feature — 'Next step' (`ServiceDoctor.nextStep` · `doctor_next_step`)**: inspired by the Shizuku+ / DKMA Monster guided wizard, a one-line `Next step · <title>` names the first `! needs you` row (or the first `? unknown` row) in checklist order.
- **Cross-app audit fixes (4)**: ① stricter `AppUpdater` JSON types — non-string `tag_name` / `name` / `body` / `html_url` / asset fields, non-boolean `prerelease` / `draft` (`"true"`, `1`) and a non-array `assets` are rejected (`strictBoolean`) ② non-finite numbers such as `1e999` are rejected with `number out of range` ③ a newline / control char / U+2028 / lone surrogate in the search text used to split the 0-result caption → folded by `TrackerApps.quoteQuery` ④ a corrupt `boot_count` (-5) round-tripped to null through `GuardHistory.knownOf` → `decodeKnown`, resetting drift detection.
- **Verified**: `sh tests/run-tests.sh` ALL TESTS PASSED — 51,010 checks (683 string keys · `v020Features` · `v020Audit`). Release notes: [docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)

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
- **Clear sections**: each tab owns one kind of work, every card has its own section overline (`PHANTOM PROCESS`, `ONE-TAP`, `ADB / ROOT`, `QUICK SETTINGS`, `NOTIFICATION GUARD`, `ADD APP`, `COLOROS TIPS`, `THEME`, `LIQUID GLASS · DOCK / CARD`, `LANGUAGE`, `APP ICON`, `UPDATE`, `GUIDE`). Buttons are compact 38dp pills (34–40dp); rows keep a 48dp+ touch target.

## Install and use

1. Download `PadGuard-0.2.0.apk` from [Latest release](https://github.com/WaraGe/PadGuard/releases/latest) and install it (check the `.sha256` if you like).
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
- Whether `boot_count` really increments on every ColorOS 17 reboot, the real output of `device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests` and persistence of `set_sync_disabled_for_tests persistent`, the ColorOS 17 format of `adb shell "dumpsys activity settings | grep max_phantom_processes"`, the [Re-check all] spinner / `onResume` behaviour, the tile `onTileAdded`/double-tap gate and the deferred auto-theme recreate still need an on-device check.

- v0.0.5 is also unchecked on a device: whether ColorOS 17 keeps an `adb shell dumpsys deviceidle whitelist +<pkg>` entry after a reboot or app update, the ADB-only/su toggle verdict verification against a real DeviceConfig override, the `CACHE_EPOCH` tile probe-vs-tap race, and the new whitelist block / detailed backup-reason layout at 360 dp.
- v0.0.6 is also unchecked on a device: whether the restore (-) commands really remove an entry from the ColorOS 17 Doze allowlist, whether the large 200-HTML fallback / `readHtmlTag` works behind a real proxy, whether the new 3:1 non-text colours are distinguishable on the tablet display, and how the restore toggle/captions wrap at 360 dp.
- v0.0.7 is also unchecked on a device: search filtering and keyboard stability while composing Korean/Japanese with the IME, scrolling/typing feel on a 200-app list, the badge wrapping at 360 dp, `presentDialog` replacement and `onDestroy` cleanup, late tile callbacks after unbind and the `setRootStateIfEpoch` negative-probe race, and pasting lists separated by Unicode separators (`U+3000`, `、`, …).
- v0.0.9 is also unchecked on a device: the SAF file picker on ColorOS 17 and its suggested name, writing/reading the picked document Uri, rotation/return while the picker is open, the two new file buttons and the "Just checked" caption wrapping at 360 dp, and memory feel for a 4 MB file.
- v0.1.0 is also unchecked on a device: the SETTINGS tab's PadGuard info card (version pill, three permission chips wrapping at 360 dp, read-only Athena pill), the "Backup file saved · N tracked apps" snack and caption after a file export (kept across recreation), open-dialog background/text/button colours flipping live with day/night, and comment/quoted-attribute handling on the real GitHub release HTML.
- v0.2.0 is not verified on a real device yet: on OPD2515 · ColorOS 17 the full ADB script dialog (chip switch re-opening, scrolling, landscape, copy button), the 360 dp wrapping and filtering of the `All` / `Needs action` chips, the real `get deep` output of the Doze test, and the result of pasting the full script still need a real-device check.
- v0.1.19 is not verified on a real device yet: on OPD2515 · ColorOS 17 the fix dialog opened from the 'Next step' line / a check row (line wrapping, copy button, landscape), the row 'Copy command' link position, the last check / next step lines in the summary, the Notify keep-alive block's real ADB results and the clear-history count still need a real-device check.
- v0.1.18 is not verified on a real device yet: on OPD2515 · ColorOS 17 the device environment line (`Build.VERSION.RELEASE` value and 360 dp wrapping), `doctor_last_check_ms` persistence across restarts and the 24-hour check-again caption, the 'Next step' line updating after a toggle, a newline in the 0-result search text, and the stricter update JSON parser against a live GitHub response still need a real-device check.
- v0.1.17 is not verified on a real device yet: on OPD2515 · ColorOS 17 the [Reset filter & search] tap and the 360 dp wrapping (Russian / Thai) of the 0-row block, the restore diff wrapping and whether it matches what Merge / Replace actually write, the ADB read outputs against the good-output legend, and the Service Doctor summary title with a single v plus the app-op wording of the background row.
- v0.1.16 is not verified on a real device yet: on OPD2515 · ColorOS 17 the clipboard content of [Copy summary] and the shared report, the `dumpsys deviceidle whitelist` / `am get-standby-bucket` / `cmd appops get` output in each CMD/PowerShell/Shell chip, the effect of running the recovery commands by hand, 360 dp wrapping of the new Russian / Thai strings and the 420 dp tablet landscape action row.
- v0.1.15 is not verified on a real device yet: on OPD2515 · ColorOS 17 the real Service Doctor values (`RUN_ANY_IN_BACKGROUND` app-op, app standby bucket, battery exemption), whether the ColorOS auto-start / battery / app info candidates actually open (and the App info fallback toast), 360 dp wrapping of the Russian / Thai doctor rows and OEM bodies, the `?` glossary dialog and the one-time What's New badge after an update.
- v0.1.14 is not verified on a real device yet: on OPD2515 · ColorOS 17 the warning badge, re-apply and copy command when a reboot or Play services sync actually flips the monitor switch to 1, the monitor-switch comparison on `onResume` from another tab, Quick Settings tile taps in the history, Russian/Thai badge ellipsis and history row wrapping at 360 dp, and the copied `CMD`/`PowerShell`/`Shell` command in a real terminal.
- v0.1.13 is not verified on a real device yet: how the five SETTINGS group headers wrap onto 2 lines at 360 dp (Russian/Thai), the 420 dp wide action rows, the live `refitTextSizes` re-fit when the system font size changes while the app is open, the 0.85–1.15× cap feel, and the per-screen update-popup summary limit on OPD2515 · ColorOS 17.
- v0.1.10 is not verified on a real device yet: on an OPD2515 in landscape, the update popup's title, version line and release notes are visible and scroll, rotation with the dialog open re-computes width (90% · max 520 dp) and height budget, and the other four dialogs display correctly in landscape.
- v0.1.9 is not verified on a real device yet: on an OPD2515 with only the ADB permission, [Lift the limit] → `settings_enable_monitor_phantom_procs=0` and the `guard_note_max32` caption, the quoted dumpsys command and the `findstr` alternative in Windows CMD, scrolling and bottom-button visibility of all five dialogs on a 360 dp phone, in landscape and on a tablet (especially with long update notes), and the width re-apply when rotating with a dialog open.
- v0.1.8 is not verified on a real device yet: TalkBack announcing the active filter/sort chip as "…, selected" (actual speech), link / hard-link swaps in `cache/updates` refused and cleaned by `apkFileIntact` / `UpdateFileProvider.openFile` / `downloadToFile` on real Android, a canonical link after a malformed tag whose name holds `=` or a quote, and the 2100-01-01 clamp of a corrupted `backup_last_ms`.
- v0.1.7 is not verified on a real device yet: the caption flipping to "changed — back up again" after a same-count swap, a pre-v0.1.7 stamp without a fingerprint following the count rule, the quiet re-read restoring `RESTRICTED` after a tile "limit on" with the panel closed right away, and numeric references in real GitHub HTML attributes.
- v0.1.6 is not verified on a real device yet: 360 dp wrapping of the caption hint and its immediate flip after adding/removing a tracked app, the epoch self-heal quiet re-read when a tile is tapped during a read or a rotation lands mid-toggle, and `tagEnd` / bogus-declaration pages from real GitHub HTML.
- v0.1.5 is also unchecked on a device: the "Last JSON backup" caption wrapping at 360 dp and surviving a restart, the quiet re-read from `onWindowFocusChanged` after the Quick Settings panel closes and the tab-select refresh, `attrStep` on quote-mixed attributes of a real GitHub page, `NOFOLLOW_LINKS` refusal, and interrupt recovery on Android `su`.
- v0.1.4 is also unchecked on a device: the attention-cause caption wrapping at 360 dp, the Guard state being kept right after rotation while the su re-read runs, a backup result shown once across a rotation, and the `backup_file_stalled` toast for a stalled storage provider.
- v0.1.3 is also unchecked on a device: the copy button flipping to `✓ 복사됨` and back after 1.8 s, `copy_failed_toast` on a real clipboard failure, refusing download/install/cleanup when `cache/updates` is a symbolic link, real cleanup of an orphan `.part` older than six hours, and the overlap with the Android 13+ system clipboard overlay.
- v0.1.2 is also unchecked on a device: the Guard last-check caption (display, rotation, 360 dp wrapping in all six languages), whether `redrawAfterChange` refreshes a new instance's label/subtitle when the panel is closed and reopened during a su toggle, and a stalled stream / inner-BOM file / `--!>` comment on a real release page.
- v0.1.1 is also unchecked on a device: the Guard quick-check badge (its two buttons opening the permission dialog / re-running the check, wrapping at 360 dp in all six languages), empty-comment/CDATA/DOCTYPE-subset handling on the real GitHub release HTML behind a proxy, and a preferences file with mistyped values surviving launch.

## Build and tests

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), no Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# Desktop JVM tests (no Android device needed)
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- Package `dev.warage.padguard` · `versionName 0.2.0` · `versionCode 30` · minSdk 28 · targetSdk 35 · pure Java.
- Test suites: `PhantomProcessTest` (parsing, verdicts, command generation, timeout/denial handling, tile mapping, sync mode, boot stamp/`boot_count`, SDK check commands, `partialLiftOnly`, tile gate, read-only Athena parsing, `cacheFresh`, tile re-probe, dumpsys skip-null, toggle verdict, `CACHE_EPOCH`) · `TrackerTest` (tracked-app CRUD, serialization, ColorOS intent candidate fallback, `attentionFirst` order and delete-index mapping, needs-attention rule, `TrackerBackup` JSON backup/restore (schema/exportedAt, BOM, reasons), `BatteryWhitelist` ADB batch script) · `LangTest` (6-language 683-key integrity, placeholder parity, source keys exist) · `UiModelTest` (tabs, section separation, `DIALOG_PERCENT=0`, neutral background, light/dark contrast, `dock_glass_pct 0/35/100` and `card_glass_pct 0/20/100` contrast, five-icon consistency, 38dp compact buttons and 48dp rows, ten opaque dialogs, seven README links, 360/800 dp layout budgets, `DeferredRecreate` state machine) · `AppUpdaterTest` (403→302 fallback, SHA-256, manifest's 3 permissions, corrupt APK `InstallCheck.CORRUPT`, `upToDateVersion`, pending round-trip order, HTML 200 fallback `tagFromHtml`, tag validation) · `SliderTouchTest` (touch state machine, 6dp track) · `RootRunnerTest` (real `sh` timeout, grandchild pipe, closed stdin, 20 MB stderr flood) — **51,010 checks** total.
- Signing: APK Signature Scheme **v3-only** dedicated key (`/workspace/padguard-keystore`, private).

## Files

- `docs/releases/v0.2.0.md` — release notes (size, hash, certificate fingerprint, verification)
- `CHANGELOG.md` — version history
- `docs/icon.png` — default icon preview

## License

GPL-3.0-only. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
