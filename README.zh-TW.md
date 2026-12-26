# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | 繁體中文 | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [變更記錄](CHANGELOG.md) · [v0.1.3 版本說明](docs/releases/v0.1.3.md)

> **`v0.1.3` ADB 指令複製成功提示 · SafePrefs 全面整理 · 符號連結的 `updates` 目錄/孤兒 `.part` · HTML 邊界複驗** — ① ADB 指令複製成功時按鈕變為 **`✓ 복사됨`**（`copy_done_label`，`copyFromButton`，`COPY_FEEDBACK_MS` 1800 ms），失敗時以 `copy_failed_toast` 如實提示，② 所有 `SharedPreferences` 型別讀取集中到 **`SafePrefs`**（其他檔案零直接呼叫），③ `AppUpdater` 拒絕停滯的回應串流（`MAX_ZERO_READS` 64，`response stalled`/`download stalled`）、符號連結的 `updates` 目錄（`updatesDirSafe`、`unsafe updates dir`、`UpdateFileProvider`），並在超過六小時邊界後清理孤兒 `.part`（`ORPHAN_PART_MAX_AGE_MS`、`pruneOrphanParts`、`isOrphanPartStale`），④ 在每個分塊邊界複驗 HTML5 `--!>`、空註解、CDATA、DOCTYPE 子集邊界，並加固 `RootRunner` 執行時例外邊界與單行 shell 輸出（`oneLine`、`MAX_DETAIL_CHARS` 240）。

## v0.1.3 變更

- **ADB 指令複製成功提示（`copy_done_label`, `copy_failed_toast`, `copyFromButton`, `copyButton`, `COPY_FEEDBACK_MS`）**: `copyText` 現在回傳剪貼簿寫入是否成功，只有真正複製成功時才顯示成功提示。成功時按鈕文字變為 **`✓ 복사됨`** 並保持 1800 ms 後恢復；失敗時按鈕不變，以 `copy_failed_toast`（「長按文字框手動複製」）提示。套用於 [保護 · 磚] `ADB / ROOT` 卡片的 6 個複製按鈕、權限說明對話框、`COLOROS TIPS` 的快速凍結指令、[通知檢查] 的電池最佳化豁免/還原指令。
- **`SafePrefs` 全面整理**: 新的 `SafePrefs`（`bool`、`integer`、`number`、`text`）允許 null 並在型別不符（`ClassCastException`）時回傳預設值。`MainActivity`、`PhantomGuard`、`TrackingStore`、`ThemePreference`、`GlassDock`、`LiquidGlassDrawable`、`Views.disclosure` 的直接讀取均已遷移，`SafePrefs.java` 之外直接呼叫 `SharedPreferences.getString/getInt/getLong/getBoolean` 的地方為 **0**（`TrackerTest.v013Audit` 全原始碼掃描固定）。
- **`AppUpdater` — HTML 邊界複驗 · 停滯串流 · 符號連結 `updates` 目錄 · 六小時孤兒 `.part`**: 混合 `--!>`、空註解（`<!-->`、`<!--->`）、CDATA（`]]]>`）、DOCTYPE 內部子集與 HTML5 巢狀註解錯誤路徑在所有分塊邊界上複驗。連續超過 `MAX_ZERO_READS`（64）次回傳 0 位元組的串流以 `response stalled`/`download stalled` 拒絕。`updatesDirSafe` 在 `downloadToFile`（`unsafe updates dir`）、`pruneUpdateDownloads`、`pruneOrphanParts`、`UpdateFileProvider.resolveApk` 和 `MainActivity`（`loadUpdateState`、`startUpdate`、`beginInstall` → `InstallCheck.CORRUPT`）中拒絕符號連結的 `cache/updates`。`ORPHAN_PART_MAX_AGE_MS`（6 小時）配合 `pruneOrphanParts`/`isOrphanPartStale` 只刪除**嚴格超過**六小時的 `PadGuard-*.apk.part`，保留恰好六小時、新檔案、無關 `*.part`、完成的 APK 與真實子目錄。
- **`RootRunner` · `PhantomProcess` · 磚 · 套件名稱**: `RootRunner.exec` 在啟動、stdin、排空、`waitFor`、`exitValue`、`killHard` 的 `RuntimeException` 均以 `Result` 回傳；`PhantomProcess.oneLine`（`MAX_DETAIL_CHARS` 240）把 shell 輸出的控制字元/空白折疊為一個空格，超過 240 字時保留末尾 239 字加 `…`（用於 `failureDetail` 與 `classify` 詳情）。`TrackerApps.MAX_PACKAGE_CHARS`（255）、`SettingsJumps.MAX_COMPONENT_CHARS`（255）及控制字元拒絕、磚 3×2 副標題/狀態對應、`updateTile`、`onClick`、`redrawAfterChange` 契約由 `v013Audit` 再次固定。
- **驗證**: `sh tests/run-tests.sh` ALL TESTS PASSED — 17,941 項檢查（394 個鍵）。版本說明: [docs/releases/v0.1.3.md](docs/releases/v0.1.3.md)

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

1. 從 [最新發行](https://github.com/WaraGe/PadGuard/releases/latest) 下載 `PadGuard-0.1.3.apk` 並安裝（可用 `.sha256` 驗證）。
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
- v0.0.7 同樣尚未在真機驗證：韓文/日文輸入法組字時的搜尋篩選與鍵盤維持、200 個 App 的捲動與輸入體驗、360dp 下徽章換行、`presentDialog` 替換與 `onDestroy` 清理、磚解除繫結後延遲的回呼與負向 root 探測的 `setRootStateIfEpoch` 競態、Unicode 分隔符（`U+3000`、`、` 等）的剪貼簿還原。
- v0.0.9 同樣尚未在真機驗證：ColorOS 17 上的 SAF 檔案選擇介面與建議檔名、所選文件 Uri 的寫入/讀取、檔案選擇中旋轉與返回、360dp 下兩個新檔案按鈕和「剛剛檢查」說明的換行、讀取 4 MB 檔案的體感。
- v0.1.0 同樣尚未在真機驗證：設定頁 PadGuard 資訊卡片的版本 pill、三個權限標籤（360dp 換行）與 Athena 唯讀 pill，備份檔案匯出後的「已儲存備份 · 追蹤應用 N 個」提示條與說明（重建後保留），日夜切換時已開啟對話框背景/文字/按鈕顏色的即時變化，以及真實 GitHub 發布 HTML 上的註解與引號屬性處理。
- v0.1.3 同樣尚未在真機驗證：複製按鈕變為 `✓ 복사됨` 並在 1.8 秒後恢復、剪貼簿真正失敗時的 `copy_failed_toast`、`cache/updates` 為符號連結時拒絕下載/安裝/清理、超過六小時的孤兒 `.part` 的實際清理，以及與 Android 13+ 系統剪貼簿提示的疊顯。
- v0.1.2 同樣尚未在真機驗證：Guard 狀態卡片的最近檢查說明（顯示、旋轉保留、六種語言 360dp 換行）、su 切換期間關閉再開啟面板時 `redrawAfterChange` 是否刷新新實例的標籤/副標題，以及停住的串流、內部 BOM 檔案與真實 GitHub 頁面上的 `--!>` 註解。
- v0.1.1 同樣尚未在真機驗證：Guard 單行快速檢查徽章（兩個按鈕分別開啟權限對話框 / 重新檢查、六種語言在 360dp 的換行）、真實 GitHub 發布頁（代理 200 HTML）上的空註解/CDATA/DOCTYPE 子集處理，以及含有錯誤型別值的偏好檔案在啟動時不再崩潰。

## 建置與測試

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)，不使用 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# 桌面 JVM 測試（不需要 Android 裝置）
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- 套件 `dev.warage.padguard` · `versionName 0.1.3` · `versionCode 13` · minSdk 28 · targetSdk 35 · 純 Java。
- 測試：`PhantomProcessTest`（解析、判定、指令產生、逾時/拒絕處理、磚對應、同步模式、開機時間戳/`boot_count`、依 SDK 的檢查指令、`partialLiftOnly`、磚閘門、Athena 唯讀解析、`cacheFresh`、磚重新探測、dumpsys 略過非數字、切換判定、`CACHE_EPOCH`）· `TrackerTest`（追蹤 App CRUD、序列化、ColorOS 意圖候選回退、`attentionFirst` 排序與刪除索引對應、需要檢查規則、`TrackerBackup` JSON 備份/還原（schema/exportedAt、BOM、原因）、`BatteryWhitelist` ADB 批次指令）· `LangTest`（6 種語言 394 鍵完整性、佔位符一致、來源鍵存在）· `UiModelTest`（分頁、分區、`DIALOG_PERCENT=0`、中性背景、明暗對比、`dock_glass_pct 0/35/100` 與 `card_glass_pct 0/20/100` 對比、5 種圖示一致、48dp 觸控區域、5 個不透明對話框、7 個 README 連結一致、360/800dp 版面預算、`DeferredRecreate` 狀態機）· `AppUpdaterTest`（403→302 回退、SHA-256、清單 3 個權限、損壞 APK `InstallCheck.CORRUPT`、`upToDateVersion`、pending 往返順序、HTML 200 回退 `tagFromHtml`、標籤驗證）· `SliderTouchTest`（觸控狀態機、6dp 軌道）· `RootRunnerTest`（真實 `sh` 逾時、孫行程管線、stdin 關閉、20 MB stderr 洪流）— 合計 **17,941 項檢查**。
- 簽章：APK Signature Scheme **v3-only** 專用金鑰（`/workspace/padguard-keystore`，非公開）。

## 檔案

- `docs/releases/v0.1.3.md` — 版本說明（大小、雜湊、憑證指紋、驗證）
- `CHANGELOG.md` — 版本變更歷史
- `docs/icon.png` — 預設圖示預覽

## 授權

GPL-3.0-only。見 [LICENSE](LICENSE) 與 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
