<div align="center">

# PadGuard

[한국어](README.md) | English | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[Latest APK](https://github.com/WaraGe/PadGuard/releases/latest) · [Changelog](CHANGELOG.md) · [v0.3.8 release notes](docs/releases/v0.3.8.md)

Switch the child-process limit on or off from Quick Settings and check why notifications are delayed. Add apps to the tracker, review battery and notification settings, then check auto-start and recent-app locks manually. In Service Doctor, filter items that need attention and review the ADB commands before running them.

**v0.3.8** · Failed download-row detail dialog + [Download again] + monotonic elapsed ms (`DownloadHistory.detailMessage` · `detailA11y` · `detailTitle` · `isFailure` · `retryable` · `nextAction` · `elapsedMs` · `update_dl_detail_title_fail` · `update_dl_retry_btn` · `update_dl_next_verify` · `update_dl_next_space`, 48 dp failed rows, up to 200-char token-masked reason, JSON `"ms"` including successful downloads, diagnostics block) · TalkBack progress live region (`ACCESSIBILITY_LIVE_REGION_POLITE` · `updateAnnounceBucket` · `downloadAnnounceBucket` · `UpdateProgress.announceBucket`, 10% / 1 MB buckets, forced retry / verify / canceling announcements) · retry bar 0% reset · cross-patch (`CANCEL_TOO_LATE` · `cancelOutcome` · `update_download_cancel_late` late-cancel notice, old-worker `finally` owner guard, single `finishedAt`) · deep audit · tests `v038Features` · `v038Audit` · `v038ReleaseDocs` · `v038Progress` · `v038Live` · **1127 keys** · PadGuard-0.3.8.apk 741,348 bytes (741.35 KB · 0.74 MB · SHA-256 `d3735613d13eea83903b4264ee434d04c0bb1b2a2f804424014f249bffc4b992`) · 84,498 checks (`sh tests/run-tests.sh`) · docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49 · `LIVE_LOCATION_038`. v0.3.7 kept: PadGuard-0.3.7.apk · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48.
**v0.3.7** · Per-app score change summary in the import preview — one line `Old 62 → new 87 (+25)` (`AppMergePreview.scoreChangeLine` · `lastScore` · `mergedScore` · `deltaText` · `protect_history_import_app_score` · `protect_history_import_app_score_new`, a new app reads `New 87 (first record)`) · Hidden-row count for the collapsed check history (`hiddenCount` · `hiddenCaption` — `4 more below`, toggle TalkBack `update_history_hidden_more` · `update_history_toggle_a11y_hidden`) · Cross-patch (solid horizontal progress bar `UpdateProgress.barState` · `BAR_INDETERMINATE` · `BAR_HIDDEN` · solid `Views.SolidBar` (`UPDATE_BAR_DP = 8`, 0% gradient, hidden on cancel) · three-record download history `DownloadHistory` (`update_download_history` · `recordDownloadOutcome` · `DOWNLOAD_HISTORY_LOCK` · `update_dl_history_title` · own [Clear history] confirm dialog making 20 dialogs) · diagnostics block `DownloadHistory.reportLines` · `Authorization: Bearer ghp_…` double-mask normalised to `Bearer ***` — PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11) · deep audit · tests `v037Features` · `v037Audit` · `v037ReleaseDocs` · `v037Progress` · `v037Live` · **1112 keys** · PadGuard-0.3.7.apk 737,252 bytes (737.25 KB · 0.74 MB · SHA-256 `36e370200879b84c1a6801957195bcec2f3944205c08375f15146e70fe58ff04`) · 83,257 checks (`sh tests/run-tests.sh`) · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48 · `LIVE_LOCATION_037`. v0.3.6 kept: PadGuard-0.3.6.apk · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47.
**v0.3.6** · Collapsible check history — three or more visible rows collapse to the newest one with [Show all]/[Collapse] (`UpdateHistory.collapsible` · `visibleRecords` · `toggleLabel` · `toggleA11y`, state `open.update_history` · `AccordionPrefs` whitelist and orphan cleanup, empty-history render keeps the filter) · per-app merge preview before importing (`previewMerge` · `AppMergePreview` · `protect_history_import_app_row` existing N + new K → M, untracked apps unticked with a CheckBox and left out via `mergeExcluding`) · cross-patch (decimal `UpdateProgress` Downloading 45% · 630 KB / 1.39 MB · `shouldNotifyProgress` 64 KB / 1% throttle `PROGRESS_MIN_STEP_BYTES` · immutable `DownloadProgress` snapshot `updateProgressLine` · canceling first `update_download_progress`/`update_download_retry_prefix` · `AUTH_HEADER` `{1,}` · `isSymlink` fail-closed — PadCTS v1.3.13 · NextStop v0.1.32 · PadFont v1.3.10) · immediate user steering (whole accordion header row tap `chevron.setClickable(false)` · `arrow.setClickable(false)`, question mark replaced by the rounded ⓘ `op_ic_help` = `op_ic_info` info vector) · deep audit · tests `v036Features` · `v036Audit` · `v036ReleaseDocs` · `v036Progress` · **1094 keys** · PadGuard-0.3.6.apk 729,060 bytes (729.06 KB · 0.73 MB · SHA-256 `872a45c2170e02d0169ad93dea348cc0575d4365f397f511455306ed6e2adf0c`) · 81,756checks (`sh tests/run-tests.sh`) · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47 · `LIVE_LOCATION_036`. v0.3.5 유지: PadGuard-0.3.5.apk · docs/releases/v0.3.5.md · versionName 0.3.5 · versionCode 46. **v0.3.5** · Failure-line detail dialog — failed check-history rows become 48 dp tap rows (`Views.detailRow` · TalkBack `detailA11y` "tap to see the full error reason") that open an opaque glass dialog showing the token-masked full reason (up to 400 chars `MAX_DETAIL_CHARS` · `sanitizeDetail`), elapsed ms, classification (`detailTitle` · `update_detail_title_fail`) and next step (`detailMessage`) on one screen with [Copy] (the 19th dialog, zero new permissions or receivers) · cross-patch (download retry `다시 시도 1/2` notice `update_download_retry` + `[다운로드 취소]` `update_download_cancel_btn` — `Thread.interrupt()`, regular-file-only `.part` delete, `Thread.interrupted()` reset in the worker `finally`, a cancel before the worker starts is remembered, cancel notice `update_download_canceled` · storage notice `update_download_space` · `RetryListener` · `onRetry` · `isInterruptError` · `UpdateHistory.maskTokens` idempotent token masking (clean → mask → clip, `MAX_RAW_CHARS = 8192`) · `시간 초과 (16초 예산)` `update_reason_timeout_budget` · `[진단 공유]` subject `update_diag_subject` (PadGuard v0.3.5 diagnostics) · header `update_diag_header` · `update_filter_state` template (`diagShareSubject` · `diagShareBody`) · fallback No app to share with, copied instead `share_no_app_copied` — PadCTS v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29 · PadFont v1.3.9) · deep audit (token leak blocked · 8,192-char cap · interrupt-flag executor pollution · pre-start cancel loss) · tests `v035Features` · `v035Audit` · `v035ReleaseDocs` · `v035Live` · **1076 keys** · 720,868 bytes (720.87 KB · 0.72 MB · SHA-256 `a4593b1f7f37014b1969f16b7c801e02b838a296a0a78e28b49e288614883835`) · 79,486 checks (`sh tests/run-tests.sh`). v0.3.4 kept (PadGuard-0.3.4.apk · docs/releases/v0.3.4.md · versionName 0.3.4 · versionCode 45): Check elapsed time in ms — measured on the monotonic clock (`UpdateHistory.elapsedSince` · `elapsedText` · `update_hist_elapsed`, `UpdateHistory.MAX_ELAPSED_MS = 60000`) and shown as `성공 · 12-29 17:40 · 1,200 ms` (JSON integers only, `1.9` refused) + a `확인 요약:` line (`historySummary` · `update_diag_summary`) and per-record elapsed ms in `[진단 복사]`/`[진단 공유]` · cross-patch (download retry up to 3 tries `DOWNLOAD_MAX_TRIES = 3` · `downloadRetryPauseMs` 800/1,600 ms · `DOWNLOAD_TOTAL_MS = 180_000` 3-minute budget · safe `.part` cleanup (regular files only) · `isSpaceFailure` stops at once on ENOSPC · `short read` retry · declared `Content-Length` 64 MB pre-rejection · `isRetryableDownloadError` · `openFollowingRedirects` socket-leak fix · `UpdateCheck` clock-subtraction overflow guard · `expired` nanosecond-exact — PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28) · deep audit (.part cleanup after an Error/OOM · regular-file-only delete · JSON integer ms bounds) · tests `v034Features` · `v034Audit` · `v034ReleaseDocs` · **1049 keys** · 712,676 bytes (712.68 KB · 0.71 MB · SHA-256 `50c0e7f95bf02118528b73474250b1c59ca319d9e52101f822b190850fbbef68`) · 77,186 checks (`sh tests/run-tests.sh`). v0.3.3 kept (PadGuard-0.3.3.apk · docs/releases/v0.3.3.md · versionName 0.3.3 · versionCode 44): check history keeps up to five records (`UpdateHistory.MAX_RECORDS = 5`), counted filter chips (`UpdateHistory.count` · `chipLabel` — All 5 · Pass 3 · Fail 2, with counts in TalkBack) and a one-line recent success rate (`UpdateHistory.summaryLine` · `update_hist_summary` — Last 5 checks: 3 succeeded (60%)) · cross-patch (16 s check budget `UpdateCheck` · `TOTAL_MS = 16000` · per-hop remaining budget · `hopTimeout` overflow guard · `reconcileSha` refuses disagreements · strict `.sha256` later-line scan · `httpStatus` word boundary · HTTP-first classification · `isHostOnlyOffline` — SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29) · deep audit (over-long history pref dropped on reload · executor-rejected check recorded in history) · tests `v033Features` · `v033Audit` · `v033ReleaseDocs` · **1042 keys** · 704,484 bytes (704.48 KB · 0.70 MB · SHA-256 `a7fc41a1cf5ec0c497a3a64a99cbca8b0e9dc9a0776181536f0b784dac9aa365`) · 76,359 checks (`sh tests/run-tests.sh`). v0.3.2 유지: PadGuard-0.3.2.apk (700,388 bytes · SHA-256 5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23 · 75,544 · 1036) · docs/releases/v0.3.2.md · versionName 0.3.2 · versionCode 43 · update check history `All · Pass · Fail` filter chips (`update_hist_filter_all` · `update_hist_filter_success` · `update_hist_filter_failure` · `update_hist_empty_failure` · `UpdateHistory.filter` — hidden at 0 records, reset to All on clear, kept across rotation) + per-failure next-step callout (`update_next_offline` · `update_next_http_403` · `update_next_timeout`) + one-tap [Retry check] (`update_hist_retry_btn` · `update_hist_retry_a11y`) · cross-patch (strict `sha256Digest`, `MAX_JSON_DEPTH = 64`, `startCheck` prefs `RuntimeException` guard, `canonicalReleaseTag` · `UPDATE_CHECK.complete()` v<version> tag rule) · deep audit (no stale "up to date" after a failed check, oversized history pref dropped, damaged tag ignored) · tests `v032Features` · `v032Audit` · `v032ReleaseDocs` · **1036 keys** · 700,388 bytes (700.39 KB · 0.70 MB · SHA-256 `5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23`) · 75,544 checks (`sh tests/run-tests.sh`). v0.3.1 kept: PadGuard-0.3.1.apk (696,292 bytes · SHA-256 d16197b405ae7c7bf618927413fef778fc539d1935599bbd8a94763661764fa4 · 73,938 checks · 1016 keys) · docs/releases/v0.3.1.md · versionName 0.3.1 · versionCode 42 · `v031Features` · `v031Audit` · `v031ReleaseDocs` · `UpdateHistory` · `update_history_title` · `update_history_clear_btn` · `update_diag_copy_btn` · `update_diag_share_btn` · `update_reason_http_403` · `protect_history_range` · `maxScore` · `minScore` · `update_check_history` · `MAX_AT_MS` · `getAll()` · `recordUpdateCheckOutcome`. v0.3.0 kept: PadGuard-0.3.0.apk (684,004 bytes · SHA-256 e8cddef2772036f47eea6a8f3a51d9870a7befd9b5e41dfc1719a7aefa694d1a · 71,584 checks · 986 keys) · docs/releases/v0.3.0.md · versionName 0.3.0 · versionCode 41 · `v030Features` · `v030Audit` · `ScoreHistory.withinDays` · `notify_trend_caption` · `notify_trend_7` · `ScoreSparklineView` · `HEIGHT_DP = 24` · `update_install_summary` · `update_signer_match` · `update_sha_ok_caption` · `update_sha_apk` · `update_notes_version` · `releaseDownloadPath` · `isAllowedReleasesApiPath` · `shortSha`. v0.2.9 kept: `ScoreHistory.importJson` · `ScoreHistory.merge` · `protect_history_import_btn` · `REQ_HISTORY_IMPORT` · `ScoreTrend` · `ScoreTrendView` · `protect_history_graph_desc` · `notify_reserved_installed_line` · `newlyInstalledReserved` · `DOWNLOAD_URL_MAX` · `v029Features` · `v029Audit` · 952. Previous features kept: `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit · TrackerBackup.selectedPackages · notify_reserved_chip · ScoreHistory.exportJson · removeApp · protect_history_clear_app · notesCollapsible · notesFull · shortFingerprint · releasePageUrl · update_signer_fingerprint · downloadBytes · MAX_REDIRECT_HOPS · isAllowedReleasePageUrl · v028Features · v028Audit · 931.

**v0.2.2** · A deep audit of the alert comparison and Doze end confirmation fixes the 32 KB pref bound (`MAX_ENCODED_CHARS`), corrupt-state decoding and clock rollback, and the share summary (`AlertCompare.shareSummary`) now masks line breaks, Unicode spaces, letter case and prefixed secret keys. The ADB card adds a copy-only **ColorOS hidden push blockers** block (`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`): ColorOS Sleep standby optimization (`deepsleep_switch_state`) and `cmd package unstop` for apps stuck in the stopped state. The Doze test (`DozeTest`) end confirmation stays. Tests: `AlertCompareTest` (`v022Audit` · `v022Features`) via `run-tests.sh`.

> Not yet verified on a physical OPD2515 · ColorOS 17. This build environment had neither an accelerated emulator (KVM) nor a connected tablet, so live UI, tile rendering and the real `su`/ADB toggle have not been checked.

## Install and use

<div align="left">

1. Download `PadGuard-0.3.5.apk` from [Latest release](https://github.com/WaraGe/PadGuard/releases/latest) and install it (check the `.sha256` if you like).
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

- Package `dev.warage.padguard` · `versionName 0.3.8` · `versionCode 49` · minSdk 28 · targetSdk 35 · pure Java.
- Tests also cover the v0.2.2 ColorOS push-blocker block, the audit regressions and Doze end confirmation (`AlertCompareTest` · `v022Features` · `v022Audit`).

</div>

</details>

## License

GPL-3.0-only. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

[Previous README](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.en.md)

</div>
