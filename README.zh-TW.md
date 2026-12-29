<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | 繁體中文 | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [變更記錄](CHANGELOG.md) · [v0.2.8 版本說明](docs/releases/v0.2.8.md)

用快速設定圖塊切換子程序限制，找出通知延遲的原因。加入要檢查的應用程式，查看電池與通知設定，並手動確認自動啟動及最近使用的應用程式鎖定狀態。在 Service Doctor 中篩選待處理項目，執行前請核對 ADB 指令。

**v0.2.8** · 匯入所選清單時逐項勾選，並可為本機沒有的應用預約追蹤（`TrackerBackup.selectedPackages` · `notify_reserved_chip` · `selected_import_check_caption` · `selected_add_checked_btn`：新增項預設勾選，本機沒有的應用勾選後預約追蹤）· 保護分數記錄匯出與刪除（`ScoreHistory.exportJson` · `removeApp` · `count` · `appCount` · `protect_history_export_btn` · `protect_history_clear_app` · `protect_history_clear_all` · `REQ_HISTORY_EXPORT`：按應用/全部刪除，匯出為獨立的 JSON）· 交叉修補 更新卡片折疊/展開、發行頁面與簽章金鑰指紋（`AppUpdater.notesCollapsible` · `notesFull` · `shortFingerprint` · `releasePageUrl` · `isAllowedReleasePageUrl` · `update_notes_more` · `update_signer_fingerprint`：`612dfbf9…32948c`）· 下載網址與跳轉驗證更嚴格（`isAllowedDownloadUrl` 僅限本儲存庫路徑 · `hasSafePath` · 2,048 字元上限 · `*.githubusercontent.com` 字面路徑檢查 · `downloadBytes` · `MAX_REDIRECT_HOPS` 5 次跳轉 + 本機假 HTTP 伺服器跳轉攔截測試，真實 947 字元 GitHub 302 簽章 Location 通過）· 稽核修正（`ScoreReading.encode` 空值崩潰防護 · `ScoreHistory.record` 僅記錄追蹤應用 · 移除追蹤應用時立即刪除其記錄）· 測試 `v028Features` · `v028Audit` · **931 鍵** · 659,428 bytes（659.4 KB · 0.66 MB · SHA-256 `b81c2e78697e35c2c15de3fe4a78786e7f25b0aac7ed37f5c840ba0dd56bf0a7`）· 67,444 項檢查（`sh tests/run-tests.sh`）。 保留既有功能：`UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit.

**v0.2.2** · 深入稽核通知比較與 Doze 結束確認，修正 32 KB 偏好項目邊界（`MAX_ENCODED_CHARS`）、損壞狀態解碼與時鐘回退；分享摘要（`AlertCompare.shareSummary`）也會遮蔽換行、Unicode 空格、大小寫與帶前綴的密鑰。ADB 卡片新增只複製的 **ColorOS 隱藏推送阻擋檢查** 區塊（`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`）：ColorOS 睡眠待機最佳化（`deepsleep_switch_state`）與解除已停止應用的 `cmd package unstop`。Doze 測試（`DozeTest`）的結束確認保留。測試：`AlertCompareTest`（`v022Audit` · `v022Features`），透過 `run-tests.sh` 執行。

> 尚未在 OPD2515 · ColorOS 17 實機驗證。 本次建置環境既沒有加速模擬器（KVM），也沒有連接的平板，因此即時 UI、磚顯示與真實的 `su`/ADB 切換都未實測。

## 安裝與使用

<div align="left">

1. 從 [最新發行](https://github.com/WaraGe/PadGuard/releases/latest) 下載 `PadGuard-0.2.8.apk` 並安裝（可用 `.sha256` 驗證）。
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

- 套件 `dev.warage.padguard` · `versionName 0.2.8` · `versionCode 38` · minSdk 28 · targetSdk 35 · 純 Java。
- 測試也涵蓋 v0.2.2 的 ColorOS 推送阻擋檢查區塊、稽核回歸與 Doze 結束確認（`AlertCompareTest` · `v022Features` · `v022Audit`）。

</div>

</details>

## 授權

GPL-3.0-only。見 [LICENSE](LICENSE) 與 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

[舊版說明](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.zh-TW.md)

</div>
