<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | 繁體中文 | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [變更記錄](CHANGELOG.md) · [v0.2.7 版本說明](docs/releases/v0.2.7.md)

用快速設定圖塊切換子程序限制，找出通知延遲的原因。加入要檢查的應用程式，查看電池與通知設定，並手動確認自動啟動及最近使用的應用程式鎖定狀態。在 Service Doctor 中篩選待處理項目，執行前請核對 ADB 指令。

**v0.2.7** · 貼上電腦 ADB 讀數填補保護分數 ? 項（`ScoreReading` · `protect_action_paste`：解析 `Buckets: pkg: 10` · `RUN_ANY_IN_BACKGROUND: allow`，不保存原文和識別碼）· 保護分數歷史趨勢（`ScoreHistory` · `protect_history_trend`：62 → 87 (+25)，每應用 6 筆、60 個應用）· 交叉補丁底部欄拖曳邊界震動（`TabBarMath.crossedBoundary` · `boundaryHapticDue` 45 ms，同格不震）· 數字輸入草稿（`NumberField.Draft` · `restoreDraft`）· 更新卡片摘要、大小和待安裝 APK 資訊（`update_notes_summary` · `update_apk_size` · `update_pending_meta` · `summarizeLine` · `formatBytes` · `PendingMeta`）· 更嚴格的網址校驗（`isAllowedCheckUrl` · `isAllowedTagLocation` · `isOfficialLink` · `hasUrlSafeChars` · `hasSafePath`） · 保護分數排序·篩選與逐項操作對話框（`ProtectionScore.lowScoreFirst` · `filterLowScore` · `actionPlan` · `protect_badge_desc`：低於 75 分篩選 · 分數由低到高 · 點分數徽章查看電池/app-op/待機分組/通知操作步驟）· 議題 #1 第 3 輪僅匯出/匯入所選應用清單（`TrackerBackup.exportSelectionJson` · `SelectionPreview` · `classify` · `selected_preview_added`：僅套件與名稱，預覽新加入 / 已追蹤 / 本機未安裝）· 底欄點擊邊界、多指取消、膠囊裁切與 NaN 防護（`TabBarMath.isTapWithin` · `scaleRectInside` · `ACTION_POINTER_UP` · `gestureCancelled`）· 更新資源網址載入時驗證、重新導向逐跳驗證與 200 內文標籤限定本儲存庫（`isAllowedDownloadUrl` · `openAllowedDownload` · `tagFromLatestPageBody`）· 測試 `v027Features` · `v027Audit` · **908 鍵** · 651,236 bytes（651.2 KB · 0.65 MB · SHA-256 `29183b9f1c006ba621a5fe84c71f4dcb2b079b4b4a49f734718a0783873710af`）· 65,878 項檢查（`sh tests/run-tests.sh`）。 保留既有功能：`UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit.

**v0.2.2** · 深入稽核通知比較與 Doze 結束確認，修正 32 KB 偏好項目邊界（`MAX_ENCODED_CHARS`）、損壞狀態解碼與時鐘回退；分享摘要（`AlertCompare.shareSummary`）也會遮蔽換行、Unicode 空格、大小寫與帶前綴的密鑰。ADB 卡片新增只複製的 **ColorOS 隱藏推送阻擋檢查** 區塊（`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`）：ColorOS 睡眠待機最佳化（`deepsleep_switch_state`）與解除已停止應用的 `cmd package unstop`。Doze 測試（`DozeTest`）的結束確認保留。測試：`AlertCompareTest`（`v022Audit` · `v022Features`），透過 `run-tests.sh` 執行。

> 尚未在 OPD2515 · ColorOS 17 實機驗證。 本次建置環境既沒有加速模擬器（KVM），也沒有連接的平板，因此即時 UI、磚顯示與真實的 `su`/ADB 切換都未實測。

## 安裝與使用

<div align="left">

1. 從 [最新發行](https://github.com/WaraGe/PadGuard/releases/latest) 下載 `PadGuard-0.2.7.apk` 並安裝（可用 `.sha256` 驗證）。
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

- 套件 `dev.warage.padguard` · `versionName 0.2.7` · `versionCode 37` · minSdk 28 · targetSdk 35 · 純 Java。
- 測試也涵蓋 v0.2.2 的 ColorOS 推送阻擋檢查區塊、稽核回歸與 Doze 結束確認（`AlertCompareTest` · `v022Features` · `v022Audit`）。

</div>

</details>

## 授權

GPL-3.0-only。見 [LICENSE](LICENSE) 與 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

[舊版說明](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.zh-TW.md)

</div>
