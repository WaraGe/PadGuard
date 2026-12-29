<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | 繁體中文 | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [變更記錄](CHANGELOG.md) · [v0.2.10 版本說明](docs/releases/v0.2.10.md)

用快速設定圖塊切換子程序限制，找出通知延遲的原因。加入要檢查的應用程式，查看電池與通知設定，並手動確認自動啟動及最近使用的應用程式鎖定狀態。在 Service Doctor 中篩選待處理項目，執行前請核對 ADB 指令。

**v0.2.10** · 歷史查詢效能（通知檢查卡片每次渲染只用 `ScoreHistory.decode` 解碼一次存入 `scoreHistoryIndex`，逐列用 `ScoreHistory.entriesOf` 查詢，不再每列重新解碼 6,000 字元） · 分數記錄 JSON 匯入預覽確認視窗（`protect_history_import_confirm_body` · `keptNew`：合併前顯示「應用 · 記錄 · 新增 · 重複」，說明因上限省略或略過的項目，僅在點按[合併](`protect_history_import_confirm_ok`)後儲存） · 交叉修補（`AppUpdater.isValidAssetSize` · `cleanAssetSize` 拒絕 0 · 負數 · 過大的資源大小，`copyToClipboard` 先拒絕 null/空字串 + `copyWithToast` 依結果顯示提示，`pruneStaleUpdatePrefs` 清理 `update_notes_open` · `update_sha_open`，更新卡片[開啟發布頁面]獨占一列 + `update_copy_url_btn` · `update_share_btn` 第二列） · 深度稽核修復（拒絕分數記錄 JSON 後的多餘內容或第二個物件，修復旋轉時 SAF 儲存負載與匯入結果遺失，全部被上限捨棄的匯入以「新增 0」處理） · 測試 `v0210Features` · `v0210Audit` · **966 鍵** · 675,812 bytes（675.8 KB · 0.68 MB · SHA-256 `e34466423e909aece22e31d70cc2c239366718075951e8b21992a7543ddfcad0`） · 70,108 項檢查（`sh tests/run-tests.sh`）。v0.2.9 保留：`ScoreHistory.importJson` · `ScoreHistory.merge` · `protect_history_import_btn` · `REQ_HISTORY_IMPORT` · `ScoreTrend` · `ScoreTrendView` · `protect_history_graph_desc` · `notify_reserved_installed_line` · `newlyInstalledReserved` · `DOWNLOAD_URL_MAX` · `v029Features` · `v029Audit` · 952。保留既有功能： `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit · TrackerBackup.selectedPackages · notify_reserved_chip · ScoreHistory.exportJson · removeApp · protect_history_clear_app · notesCollapsible · notesFull · shortFingerprint · releasePageUrl · update_signer_fingerprint · downloadBytes · MAX_REDIRECT_HOPS · isAllowedReleasePageUrl · v028Features · v028Audit · 931.

**v0.2.2** · 深入稽核通知比較與 Doze 結束確認，修正 32 KB 偏好項目邊界（`MAX_ENCODED_CHARS`）、損壞狀態解碼與時鐘回退；分享摘要（`AlertCompare.shareSummary`）也會遮蔽換行、Unicode 空格、大小寫與帶前綴的密鑰。ADB 卡片新增只複製的 **ColorOS 隱藏推送阻擋檢查** 區塊（`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`）：ColorOS 睡眠待機最佳化（`deepsleep_switch_state`）與解除已停止應用的 `cmd package unstop`。Doze 測試（`DozeTest`）的結束確認保留。測試：`AlertCompareTest`（`v022Audit` · `v022Features`），透過 `run-tests.sh` 執行。

> 尚未在 OPD2515 · ColorOS 17 實機驗證。 本次建置環境既沒有加速模擬器（KVM），也沒有連接的平板，因此即時 UI、磚顯示與真實的 `su`/ADB 切換都未實測。

## 安裝與使用

<div align="left">

1. 從 [最新發行](https://github.com/WaraGe/PadGuard/releases/latest) 下載 `PadGuard-0.2.10.apk` 並安裝（可用 `.sha256` 驗證）。
2. 開啟 App → **[守護 · 磚]**，選擇一種方式：
   - **ADB 授權（不需 root，一次）**
     ```bash
     adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS
     ```
     或臨時 root（Shark-en v2.6.1 + KernelSU v3.3.1）已開啟時，在 KernelSU 中允許 PadGuard 的 `su` 請求。
   - **用 ADB 直接開關**（不需要 App 權限）
     ```bash
     # 解除
     adb shell settings put global settings_enable_monitor_phantom_procs 0
     # 限制
     adb shell settings put global settings_enable_monitor_phantom_procs 1
     ```
     > ADB 模式只改這個值。dumpsys 的 max_phantom_processes=32 可能不變，請用 `adb shell settings get global settings_enable_monitor_phantom_procs`（0=已解除）確認；dumpsys 請用加引號的 `adb shell "dumpsys activity settings | grep max_phantom_processes"` 查看（Windows 也可用 `| findstr max_phantom_processes`）。
3. **加入快速設定磚**：下拉通知欄 → 編輯（鉛筆）→ 長按 **PadGuard 子行程限制** 磚並拖到上方，即可在面板中直接開關。
4. 在 **[通知檢查]** 中搜尋加入 App，再用 **[電池設定] · [自動啟動] · [通知設定]** 開啟對應畫面並允許。

</div>

> 完整重新開機後臨時 root 會消失。PadGuard 只在 `su` 可用時走 root 路徑，否則使用 ADB 權限路徑或顯示說明。

| 磚顯示 | 意義 |
|---|---|
| **限制已解除**（啟用） | `settings_enable_monitor_phantom_procs = 0` 或 `max_phantom_processes` 無限制 |
| **限制已開啟**（停用） | Android 預設值（每個 App 32 個子行程）生效 |
| **需要權限**（不可用） | PadGuard 還沒有 ADB 權限或 Root |

## 權限（共 3 個）

| 權限 | 用途 |
|---|---|
| `INTERNET` | App 內更新檢查與下載（僅官方 GitHub Releases） |
| `REQUEST_INSTALL_PACKAGES` | 開啟已下載更新 APK 的系統安裝畫面 |
| `WRITE_SECURE_SETTINGS` | 透過 ADB 授予一次（選用）；僅用於不需 root 修改 `settings_enable_monitor_phantom_procs`。不授予時可用臨時 root（`su`） |

<div align="left">

- 沒有其他權限：`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`、無障礙、儲存空間權限都沒有。
- 依 Android 11+ 套件可見性，App 清單只查詢**有啟動器圖示的** App 以及 `<queries>` 中列出的套件：`com.kakao.talk`、`com.sampleapp`、`com.google.android.gm`、`dev.warage.padcts`、`dev.warage.nextstop`、`dev.warage.padlink`、`dev.idroid.panel`，以及自動啟動候選套件（`com.oplus.battery`、`com.oplus.safecenter`、`com.coloros.safecenter`、`com.oppo.safe`、`com.oneplus.security`、`com.coloros.oppoguardelf`）。

</div>

<details>
<summary>建置與測試</summary>

<div align="left">

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)，不使用 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# 桌面 JVM 測試（不需要 Android 裝置）
sh tests/run-tests.sh      # ALL TESTS PASSED
```

</div>

<div align="left">

- 套件 `dev.warage.padguard` · `versionName 0.2.10` · `versionCode 40` · minSdk 28 · targetSdk 35 · 純 Java。
- 測試也涵蓋 v0.2.2 的 ColorOS 推送阻擋檢查區塊、稽核回歸與 Doze 結束確認（`AlertCompareTest` · `v022Features` · `v022Audit`）。

</div>

</details>

## 授權

GPL-3.0-only。見 [LICENSE](LICENSE) 與 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

[舊版說明](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.zh-TW.md)

</div>
