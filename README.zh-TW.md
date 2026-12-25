# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | 繁體中文 | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [變更記錄](CHANGELOG.md) · [v0.0.6 版本說明](docs/releases/v0.0.6.md)

> **`v0.0.6` 搜尋 · 深度稽核** — ① 電池最佳化豁免**還原 (-) 指令切換與複製**（`BatteryWhitelist.exemptTracked`/`adbRestoreScript`），② 更完整的診斷報告（Athena 狀態、`boot_count`、`battery_exempt_needed`、`backup schema`），以及稽核修正：`CACHE_EPOCH` 原子比較寫入（`CACHE_LOCK`/`setCachedMaxIfEpoch`）、大型 200 HTML 回退（`readHtmlTag`）、嚴格 64 位元 SHA-256（`parseSha256File`）、SemVer 預發布比較（`compareVersions`）、備份損壞物件/控制字元處理、WCAG 非文字 3:1 對比度。

## v0.0.6 變更

- **電池最佳化豁免還原 (-) 指令（`BatteryWhitelist`）**：當有已豁免的追蹤 App 時，同一區塊出現 **[查看還原 (-) 指令]** 開關，逐行顯示並複製 `adb shell dumpsys deviceidle whitelist -<pkg>`（`exemptTracked`、`adbRestoreScript`）。和加入指令一樣**僅複製**、絕不執行，沿用相同的套件名稱驗證、去重與換行格式；Shell 中繼字元、空白與控制字元絕不會進入指令列（注入回歸測試）。
- **診斷報告強化（`Diagnostic`）**：[複製診斷] / [分享診斷] 文字新增 `athena fast freeze`（enabled/disabled/unknown）、`boot_count`（數值/unknown）、追蹤 App 列的 `battery_exempt_needed` 與 `backup schema: 2`；無法讀取的值仍寫 `unknown`。
- **修正**：`CACHE_EPOCH` 檢查與快取寫入之間的窄競態（檢查後切換剛寫入、舊探測又覆蓋）→ 在 `CACHE_LOCK` 內原子比較寫入（`setCachedMaxIfEpoch`）；超過 512 KB 的真實 GitHub 發行頁面使 200 HTML 回退失敗 → `readHtmlTag` 找到標籤即停止（2 MB 上限）；`parseSha256File` 將 65 位元以上十六進位截成前 64 位元誤認 SHA-256、以及 `sha512:` 摘要被當成 SHA-256 → 僅接受嚴格 64 位元、僅 `sha256:`；`compareVersions` 預發布排序（`beta.2 < beta.10`，忽略建置中繼資料）；`TrackerBackup` 把截斷的 `{` 報成 `no_packages` → `bad_json`，拒絕字串內控制字元、反斜線+換行、`exportedAt` 控制字元，`merge` 也驗證目前清單，跳過 `package: <pkg>` 的空 `package:` 詞元；`parseDumpsysMax` 支援帶引號的鍵（`"max_phantom_processes": 64`）；WCAG 1.4.11 非文字 3:1 對比度——調整滑桿軌道與輸入/圖示選項邊框顏色。
- **驗證**: `sh tests/run-tests.sh` ALL TESTS PASSED — 12,385 項檢查（354 個鍵）。版本說明: [docs/releases/v0.0.6.md](docs/releases/v0.0.6.md)

## 功能

### 1) 子行程限制 — 快速設定磚 + 一鍵切換

只在執行 iDroid 這類會產生數百個子行程的 App 時解除 Android 的 32 個上限，平常再打開——直接從**快速設定磚**切換。

| 磚顯示 | 意義 |
|---|---|
| **限制已解除**（啟用） | `settings_enable_monitor_phantom_procs = 0` 或 `max_phantom_processes` 無限制 |
| **限制已開啟**（停用） | Android 預設值（每個 App 32 個子行程）生效 |
| **需要權限**（不可用） | PadGuard 還沒有 ADB 權限或 Root |

- **讀取的值（誠實）**
  - `Settings.Global` `settings_enable_monitor_phantom_procs` — 與開發者選項「停用子行程限制」寫入的鍵完全相同（Android 12L+）。`0` = 解除，`1` 或未設定 = 限制。
  - `DeviceConfig` `activity_manager max_phantom_processes` — AOSP 預設 32，無限制為 `2147483647`。部分中國 ROM 中上面的鍵為 `null`，只使用這個值。讀寫它需要 shell（ADB）或 `su`。
  - 任一機制解除即判定為「限制已解除」；讀不到的值顯示「需要確認」，絕不猜測。
- **切換方式（三層，絕不造假）**
  1. **有 `WRITE_SECURE_SETTINGS`** → 以 `Settings.Global.putInt()` 寫入並**重新讀取驗證**，不需 root。
  2. **沒有但有 `su`（臨時 root）** → 執行 `settings put global settings_enable_monitor_phantom_procs <0|1>` 與 `device_config put/delete activity_manager max_phantom_processes`，每條命令 8 秒逾時，再重新讀取驗證。拒絕、逾時、啟動失敗各有不同提示。
  3. **兩者都沒有** → 什麼都不改，顯示「需要權限（ADB 或 Root）」並提供**一鍵複製 ADB 命令**；點磚會開啟 App 內的同一說明。
- **[守護 · 磚]** 分頁顯示相同狀態並可直接切換，切換後呼叫 `TileService.requestListeningState()` 立即重新整理磚。
- `su` 一律在背景執行緒執行，不會卡住 UI 執行緒。

### 2) 中國版 ROM「通知守護」一鍵檢查

只收集需要守護的 App（安裝時預設建議：KakaoTalk `com.kakao.talk`、Baemin `com.sampleapp`、Gmail `com.google.android.gm`、PadCTS `dev.warage.padcts`、NextStop `dev.warage.nextstop`、PadLink `dev.warage.padlink`、iDroid 面板 `dev.idroid.panel`），並可用 App 名稱或套件名稱**搜尋加入任何已安裝 App**。

| 項目 | PadGuard 實際做的事 |
|---|---|
| 電池最佳化例外 | `PowerManager.isIgnoringBatteryOptimizations(pkg)` — 讀取**真實值**（已豁免 / 有 限制） |
| 通知狀態 | `AppOpsManager.checkOpNoThrow("android:post_notification")` — 允許 / 已封鎖 / **需要確認**（讀不到時） |
| 電池設定 | 開啟 `IGNORE_BATTERY_OPTIMIZATION_SETTINGS` 清單，失敗則退回 App 資訊 |
| 自動啟動 | 從最新套件開始嘗試 10 個 ColorOS/OPlus 內部畫面候選；都打不開則退回 App 資訊並提示 |
| 通知設定 | `APP_NOTIFICATION_SETTINGS`（套件 + UID extras），失敗則退回 App 資訊 |
| App 資訊 | `APPLICATION_DETAILS_SETTINGS`（`package:` URI） |
| 最近使用 App 鎖定 | 無法讀取 → 只作為**手動檢查提示** |
| 快速凍結（`com.oplus.athena`） | 有 su 時唯讀 `pm list packages -d/-e` → **已啟用 / 已停用 / 未確認**（命令仍手動複製） |

- **絕不編造。** ColorOS 的自動啟動、最近使用 App 鎖定狀態一般 App 讀不到，所以只標示「捷徑 / 手動確認」。快速凍結僅在有 su 時讀取套件清單，顯示已啟用/已停用。
- **快速凍結狀態（唯讀）**：`COLOROS TIPS` 卡片僅在有 su 時讀取 `pm list packages -d/-e com.oplus.athena`，顯示**已啟用 / 已停用 / 未確認**；不會自動更改狀態，關閉/還原命令仍只提供複製按鈕。
- 提供可複製的 ColorOS **最近使用 App 鎖定（鎖頭）**步驟與**快速凍結（`com.oplus.athena`）**關閉/還原命令。PadGuard **不會自動執行**這些命令。

### 3) 與 PadFont / PadCTS 相同的 App 框架

- **背景**：只有純中性純色 — 淺色 `#F5F6F8`，深色 `#0E1014`（沒有彩色漸層或光斑）。
- **底部膠囊**：3 個分頁的 Liquid Glass 底欄 — **守護 · 磚** / **通知檢查** / **設定 · 指南**。
- **兩個獨立透明度滑桿**：底欄（`dock_glass_pct`，預設 35%）與卡片（`card_glass_pct`，預設 20%），100% 時真正通透。**所有對話框/彈窗與滑桿無關，固定不透明（`DIALOG_PERCENT = 0`）**。
- **主題**：自動（跟隨系統）/ 淺色 / 深色。
- **5 種 App 圖示**（`activity-alias` 切換，App 內標誌立即同步）：
  1. **經典守護** — 深色底 + 白色盾牌描邊 + 藍色閃電
  2. **純黑** — 黑色底 + 白色盾牌 + 開關
  3. **極簡白** — 淺色底 + 深色盾牌描邊 + 藍色開關
  4. **快捷磚** — 藍色底 + 白色開關
  5. **通知守護** — 琥珀色底 + 白色鈴鐺 + 小盾牌徽章
- **App 內更新**：啟動彈窗開關、每日自動檢查、手動檢查、`WaraGe/PadGuard` GitHub Releases APK + `.sha256` 的 SHA-256 驗證、API 403 限流時退回 `github.com/…/releases/latest` 302 跳轉、安裝前簽章與版本相容檢查。
- **6 種語言**：한국어 · English · 中文 · 日本語 · Русский · ไทย（其他語言退回英文）。
- **清楚分區**：每個分頁只負責一類工作，每張卡片都有自己的分區眉標（`PHANTOM PROCESS`、`ONE-TAP`、`ADB / ROOT`、`QUICK SETTINGS`、`NOTIFICATION GUARD`、`ADD APP`、`COLOROS TIPS`、`THEME`、`LIQUID GLASS · DOCK / CARD`、`LANGUAGE`、`APP ICON`、`UPDATE`、`GUIDE`）。按鈕與列觸控區域 ≥ 48dp。

## 安裝與使用

1. 從 [最新發行](https://github.com/WaraGe/PadGuard/releases/latest) 下載 `PadGuard-0.0.6.apk` 並安裝（可用 `.sha256` 驗證）。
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
3. **加入快速設定磚**：下拉通知欄 → 編輯（鉛筆）→ 長按 **PadGuard 子行程限制** 磚並拖到上方，即可在面板中直接開關。
4. 在 **[通知檢查]** 中搜尋加入 App，再用 **[電池設定] · [自動啟動] · [通知設定]** 開啟對應畫面並允許。

> 完整重新開機後臨時 root 會消失。PadGuard 只在 `su` 可用時走 root 路徑，否則使用 ADB 權限路徑或顯示說明。

## 權限（共 3 個）

| 權限 | 用途 |
|---|---|
| `INTERNET` | App 內更新檢查與下載（僅官方 GitHub Releases） |
| `REQUEST_INSTALL_PACKAGES` | 開啟已下載更新 APK 的系統安裝畫面 |
| `WRITE_SECURE_SETTINGS` | 透過 ADB 授予一次（選用）；僅用於不需 root 修改 `settings_enable_monitor_phantom_procs`。不授予時可用臨時 root（`su`） |

- 沒有其他權限：`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`、無障礙、儲存空間權限都沒有。
- 依 Android 11+ 套件可見性，App 清單只查詢**有啟動器圖示的** App 以及 `<queries>` 中列出的套件：`com.kakao.talk`、`com.sampleapp`、`com.google.android.gm`、`dev.warage.padcts`、`dev.warage.nextstop`、`dev.warage.padlink`、`dev.idroid.panel`，以及自動啟動候選套件（`com.oplus.battery`、`com.oplus.safecenter`、`com.coloros.safecenter`、`com.oppo.safe`、`com.oneplus.security`、`com.coloros.oppoguardelf`）。

## 誠實的限制（尚未驗證）

- **尚未在 OPD2515 · ColorOS 17 實機驗證。** 本次建置環境既沒有加速模擬器（KVM），也沒有連接的平板，因此即時 UI、磚顯示與真實的 `su`/ADB 切換都未實測。
- ColorOS 17 的**快速設定磚繪製**（標題/副標題/啟用狀態）與磚內的 `su` 切換仍需實機確認。
- **ColorOS 自動啟動畫面候選**沿用 PadCTS v1.2 的同一模式；OPD2515 上哪個候選能實際開啟需實機確認（都打不開則退回 App 資訊）。
- 自動啟動、最近使用 App 鎖定的**狀態無法讀取**（僅顯示「捷徑 / 手動確認」）；快速凍結僅在有 su 時透過 `pm list packages` 讀取。
- 通知狀態透過 `post_notification` app-op 讀取，讀不到的模式顯示「需要確認」。
- ColorOS 17 上 `pm list packages -d/-e com.oplus.athena` 的實際輸出、開啟面板時磚的 su 重新探測（`refreshFromSuIfStale`）、360dp 兩行圖示名稱與新的篩選/備份介面、損壞 APK 與 `REQUEST_INSTALL_PACKAGES` 往返仍待實機確認。
- `boot_count` 在 ColorOS 17 上是否每次重開機遞增、`device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests` 的實際輸出與 `set_sync_disabled_for_tests persistent` 重開機後是否保持、`dumpsys activity settings | grep max_phantom_processes` 在 ColorOS 17 的輸出格式、[全部重新檢查] 進度與 `onResume` 行為、磚 `onTileAdded`·雙擊閘門、自動主題切換中的 recreate 延後仍需實機確認。

- v0.0.5 同樣尚未在真機驗證：ColorOS 17 在 `adb shell dumpsys deviceidle whitelist +<pkg>` 後重開機或更新是否重置、存在真實 DeviceConfig 覆寫時僅 ADB/su 切換的判定驗證、`CACHE_EPOCH` 的磚探測與點擊競態，以及 360dp 下新白名單區塊與詳細備份原因版面。
- v0.0.6 同樣尚未在真機驗證：還原 (-) 指令在 ColorOS 17 上是否真的從 Doze 白名單移除項目、大型 200 HTML 回退 / `readHtmlTag` 在真實代理下是否運作、新的 3:1 非文字顏色在真機螢幕上是否清晰可辨、以及 360dp 下還原開關與說明文字的換行。

## 建置與測試

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)，不使用 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# 桌面 JVM 測試（不需要 Android 裝置）
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- 套件 `dev.warage.padguard` · `versionName 0.0.6` · `versionCode 6` · minSdk 28 · targetSdk 35 · 純 Java。
- 測試：`PhantomProcessTest`（解析、判定、指令產生、逾時/拒絕處理、磚對應、同步模式、開機時間戳/`boot_count`、依 SDK 的檢查指令、`partialLiftOnly`、磚閘門、Athena 唯讀解析、`cacheFresh`、磚重新探測、dumpsys 略過非數字、切換判定、`CACHE_EPOCH`）· `TrackerTest`（追蹤 App CRUD、序列化、ColorOS 意圖候選回退、`attentionFirst` 排序與刪除索引對應、需要檢查規則、`TrackerBackup` JSON 備份/還原（schema/exportedAt、BOM、原因）、`BatteryWhitelist` ADB 批次指令）· `LangTest`（6 種語言 354 鍵完整性、佔位符一致、來源鍵存在）· `UiModelTest`（分頁、分區、`DIALOG_PERCENT=0`、中性背景、明暗對比、`dock_glass_pct 0/35/100` 與 `card_glass_pct 0/20/100` 對比、5 種圖示一致、48dp 觸控區域、5 個不透明對話框、7 個 README 連結一致、360/800dp 版面預算、`DeferredRecreate` 狀態機）· `AppUpdaterTest`（403→302 回退、SHA-256、清單 3 個權限、損壞 APK `InstallCheck.CORRUPT`、`upToDateVersion`、pending 往返順序、HTML 200 回退 `tagFromHtml`、標籤驗證）· `SliderTouchTest`（觸控狀態機、6dp 軌道）· `RootRunnerTest`（真實 `sh` 逾時、孫行程管線、stdin 關閉、20 MB stderr 洪流）— 合計 **12,385 項檢查**。
- 簽章：APK Signature Scheme **v3-only** 專用金鑰（`/workspace/padguard-keystore`，非公開）。

## 檔案

- `docs/releases/v0.0.6.md` — 版本說明（大小、雜湊、憑證指紋、驗證）
- `CHANGELOG.md` — 版本變更歷史
- `docs/icon.png` — 預設圖示預覽

## 授權

GPL-3.0-only。見 [LICENSE](LICENSE) 與 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
