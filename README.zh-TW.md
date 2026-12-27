# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | 繁體中文 | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [變更記錄](CHANGELOG.md) · [v0.1.14 版本說明](docs/releases/v0.1.14.md)

> **`v0.1.14` 狀態變化偵測 — 重開機或 Play 服務同步後監控開關被還原時的警告徽章（`GuardHistory` · `buildGuardDriftBlock` · `reapplyCommand`）· 一鍵重新套用 / 複製指令 · 本機最近狀態變化記錄（`buildGuardHistoryCard`）· 依終端的 ADB 指令晶片（`CMD` / `PowerShell` / `Shell` · `adb_shell_powershell` · `findstr` / `Select-String` / `grep`）· 殘留稽核修正（`Diagnostic` JSON 引號密鑰與 PGP 區塊遮罩 · `TrackerBackup` ISO 文法與逗號驗證 · `formatCheckTime` 2100 年上限）** — 不新增權限：開啟 App 與 `onResume` 時將讀到的狀態與最後確認的狀態比較。

## v0.1.14 變更

- **狀態變化偵測與警告徽章（`GuardHistory.observe` · `buildGuardDriftBlock` · `PhantomGuard.onStateRead` · `monitorDrifted`）**：每次讀取狀態（開啟 App、`onResume`、切換分頁、關閉快捷設定面板）都與最後確認／設定的狀態（`lastKnown` · `lastChangedAt`）比較。不同時在狀態卡片顯示單行警告徽章（`drift_badge_reverted` · `drift_badge_lifted` · `drift_badge_monitor_on` / `_off`）、「最後確認 → 現在」時間與原因（重開機 · 監控開關 1/0），以及符合 ADB 模式、su 模式、兩者皆有或皆無的說明，並提供 [重新套用]（驗證切換）· [複製指令]（`reapplyCommand`，su/DeviceConfig 狀態會附帶 device_config 列）· 關閉(X)。在其他分頁 `onResume` 時只用 `Settings.Global` 比較監控開關（`monitorDrifted`，不跑 su），確實不同才執行完整靜默重讀。
- **本機最近狀態變化記錄（`GuardHistory` · `buildGuardHistoryCard`）**：App 切換、快捷設定磚（`KIND_TILE`）、同步變更（`KIND_SYNC`）與偵測到的變化（`KIND_DETECTED`）只以數字形式存在本機（時間 · 方式 · 之前 → 之後，最多 16 筆，最新在前）。新的守護分頁卡片列出最近 6 筆；[清除記錄] 先確認，只清記錄並保留最後確認狀態。
- **依終端的 ADB 指令（`adbDumpsysMaxCommand(shellKind)` · `adbVerifyScript(sdk, shellKind)` · `adb_shell_*`）**：權限卡片的 `CMD` / `PowerShell` / `Shell` 晶片切換確認指令碼的 dumpsys 列——CMD 用 Windows `findstr`，PowerShell 用 `Select-String`，Shell（macOS/Linux）在裝置內執行 `grep`（`adb shell "dumpsys activity settings | grep max_phantom_processes"`）。選擇存在 `guard_adb_shell`。
- **殘留稽核修正（`Diagnostic` · `TrackerBackup` · `MainActivity.formatCheckTime`）**：`Diagnostic.redactSensitive` 現在會遮蔽 JSON 引號密鑰（`{"password":"hunter2"}` · `{"token": "abc"}` · `'secret': …` · `session_id`）與 OpenPGP 私鑰區塊（`-----BEGIN PGP PRIVATE KEY BLOCK-----`）。`TrackerBackup.isIsoTimestamp` 拒絕無秒的小數（`04:30.5Z`）與超出 ±14:00 的位移（`+23:59`），嚴格物件備份把 `packages` 中缺少／開頭／重複／結尾逗號判為 `bad_json`（純字串陣列仍保持寬鬆）。`formatCheckTime` 把損毀的 `update_last_ms` 限制到 2100-01-01。`TrackerBackup.exportedAt`、`Diagnostic` 代理項/PEM 遮蔽與 `UpdateProgress` 維持有效。
- **驗證**：`sh tests/run-tests.sh` ALL TESTS PASSED — 39,316 項檢查（472 個字串鍵 · `v0114Features` · `v0114Audit`）。版本說明：[docs/releases/v0.1.14.md](docs/releases/v0.1.14.md)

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
- **清楚分區**：每個分頁只負責一類工作，每張卡片都有自己的分區眉標（`PHANTOM PROCESS`、`ONE-TAP`、`ADB / ROOT`、`QUICK SETTINGS`、`NOTIFICATION GUARD`、`ADD APP`、`COLOROS TIPS`、`THEME`、`LIQUID GLASS · DOCK / CARD`、`LANGUAGE`、`APP ICON`、`UPDATE`、`GUIDE`）。按鈕為 38dp 緊湊膠囊（34–40dp），列觸控區域 ≥ 48dp。

## 安裝與使用

1. 從 [最新發行](https://github.com/WaraGe/PadGuard/releases/latest) 下載 `PadGuard-0.1.14.apk` 並安裝（可用 `.sha256` 驗證）。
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
- `boot_count` 在 ColorOS 17 上是否每次重開機遞增、`device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests` 的實際輸出與 `set_sync_disabled_for_tests persistent` 重開機後是否保持、`adb shell "dumpsys activity settings | grep max_phantom_processes"` 在 ColorOS 17 的輸出格式、[全部重新檢查] 進度與 `onResume` 行為、磚 `onTileAdded`·雙擊閘門、自動主題切換中的 recreate 延後仍需實機確認。

- v0.0.5 同樣尚未在真機驗證：ColorOS 17 在 `adb shell dumpsys deviceidle whitelist +<pkg>` 後重開機或更新是否重置、存在真實 DeviceConfig 覆寫時僅 ADB/su 切換的判定驗證、`CACHE_EPOCH` 的磚探測與點擊競態，以及 360dp 下新白名單區塊與詳細備份原因版面。
- v0.0.6 同樣尚未在真機驗證：還原 (-) 指令在 ColorOS 17 上是否真的從 Doze 白名單移除項目、大型 200 HTML 回退 / `readHtmlTag` 在真實代理下是否運作、新的 3:1 非文字顏色在真機螢幕上是否清晰可辨、以及 360dp 下還原開關與說明文字的換行。
- v0.0.7 同樣尚未在真機驗證：韓文/日文輸入法組字時的搜尋篩選與鍵盤維持、200 個 App 的捲動與輸入體驗、360dp 下徽章換行、`presentDialog` 替換與 `onDestroy` 清理、磚解除繫結後延遲的回呼與負向 root 探測的 `setRootStateIfEpoch` 競態、Unicode 分隔符（`U+3000`、`、` 等）的剪貼簿還原。
- v0.0.9 同樣尚未在真機驗證：ColorOS 17 上的 SAF 檔案選擇介面與建議檔名、所選文件 Uri 的寫入/讀取、檔案選擇中旋轉與返回、360dp 下兩個新檔案按鈕和「剛剛檢查」說明的換行、讀取 4 MB 檔案的體感。
- v0.1.0 同樣尚未在真機驗證：設定頁 PadGuard 資訊卡片的版本 pill、三個權限標籤（360dp 換行）與 Athena 唯讀 pill，備份檔案匯出後的「已儲存備份 · 追蹤應用 N 個」提示條與說明（重建後保留），日夜切換時已開啟對話框背景/文字/按鈕顏色的即時變化，以及真實 GitHub 發布 HTML 上的註解與引號屬性處理。
- v0.1.14 也尚未在實機驗證：OPD2515 · ColorOS 17 上重開機或 Play 服務同步真的把監控開關還原為 1 時的警告徽章、重新套用與複製指令，其他分頁 `onResume` 時的監控開關比較，快捷設定磚的歷史記錄，360dp 下俄語/泰語徽章省略與歷史卡片換行，以及 `CMD`/`PowerShell`/`Shell` 晶片複製的指令在真實終端中執行。
- v0.1.13 也尚未在實機驗證：OPD2515 · ColorOS 17 上 360dp 設定 5 組標題的兩行換行（俄語/泰語）、420dp 寬螢幕操作列、App 開啟時更改系統字型的即時重新套用（`refitTextSizes`）、0.85–1.15× 上限的實際體感，以及更新彈窗依螢幕的摘要上限。
- v0.1.10 也尚未在實機驗證：OPD2515 橫向時更新對話框的標題、版本列與版本說明可見且可捲動，開啟對話框旋轉時寬度（90%·最大 520dp）與高度預算重新計算，以及其餘四個對話框的橫向顯示。
- v0.1.9 也尚未在實機驗證：在只有 ADB 權限的 OPD2515 上點[解除限制]後的 `settings_enable_monitor_phantom_procs=0` 顯示與 `guard_note_max32` 文案、Windows CMD 中加引號的 dumpsys 命令與 `findstr` 替代、360dp 手機·橫向·平板上五個對話框的捲動與底部按鈕可見性（尤其更新說明較長時）、已開啟的對話框旋轉後寬度重算。
- v0.1.8 也尚未在實機驗證：TalkBack 將啟用的篩選/排序晶片讀作「……，已選擇」（實際朗讀）、`cache/updates` 中連結/硬連結被 `apkFileIntact`/`UpdateFileProvider.openFile`/`downloadToFile` 拒絕並清理、標籤名含 `=` 或引號的畸形標籤之後的 canonical 連結、損壞的 `backup_last_ms` 被限制為 2100-01-01。
- v0.1.7 也尚未在實機驗證：數量相同的換包後標題變為「有變更 — 請重新備份」、從 v0.1.6 升級後的無指紋印章依數量規則運作、磚「限制開啟」後立即關閉面板時靜默重讀一次即恢復 `RESTRICTED`，以及真實 GitHub HTML 中數字字元參照屬性的解碼。
- v0.1.6 尚未在實機驗證：「與現在相同」/「有變更 — 請重新備份」提示在 360 dp 的換行與增減追蹤應用後立即變化、讀取途中點磚或旋轉中切換時的 epoch 自癒重讀、真實 GitHub 頁面屬性值中的 `<!--` 與 bogus 宣告後的 canonical 連結。
- v0.1.5 同樣尚未在真機驗證：備份區「上次 JSON 備份」說明在 360dp 下的換行與重啟後保留、關閉快捷設定面板後 `onWindowFocusChanged` 的安靜重讀與切換分頁刷新、真實 GitHub 頁面中含引號屬性的 `attrStep` 處理與 `NOFOLLOW_LINKS` 拒絕、Android `su` 上的中斷恢復。
- v0.1.4 同樣尚未在真機驗證：按原因彙總說明在 360dp 下的換行、旋轉後 Guard 狀態保持與旋轉中備份結果只顯示一次、儲存停住時的 `backup_file_stalled` 提示。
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

- 套件 `dev.warage.padguard` · `versionName 0.1.14` · `versionCode 24` · minSdk 28 · targetSdk 35 · 純 Java。
- 測試：`PhantomProcessTest`（解析、判定、指令產生、逾時/拒絕處理、磚對應、同步模式、開機時間戳/`boot_count`、依 SDK 的檢查指令、`partialLiftOnly`、磚閘門、Athena 唯讀解析、`cacheFresh`、磚重新探測、dumpsys 略過非數字、切換判定、`CACHE_EPOCH`）· `TrackerTest`（追蹤 App CRUD、序列化、ColorOS 意圖候選回退、`attentionFirst` 排序與刪除索引對應、需要檢查規則、`TrackerBackup` JSON 備份/還原（schema/exportedAt、BOM、原因）、`BatteryWhitelist` ADB 批次指令）· `LangTest`（6 種語言 472 鍵完整性、佔位符一致、來源鍵存在）· `UiModelTest`（分頁、分區、`DIALOG_PERCENT=0`、中性背景、明暗對比、`dock_glass_pct 0/35/100` 與 `card_glass_pct 0/20/100` 對比、5 種圖示一致、38dp 緊湊按鈕與 48dp 列、6 個不透明對話框、7 個 README 連結一致、360/800dp 版面預算、`DeferredRecreate` 狀態機）· `AppUpdaterTest`（403→302 回退、SHA-256、清單 3 個權限、損壞 APK `InstallCheck.CORRUPT`、`upToDateVersion`、pending 往返順序、HTML 200 回退 `tagFromHtml`、標籤驗證）· `SliderTouchTest`（觸控狀態機、6dp 軌道）· `RootRunnerTest`（真實 `sh` 逾時、孫行程管線、stdin 關閉、20 MB stderr 洪流）— 合計 **39,316 項檢查**。
- 簽章：APK Signature Scheme **v3-only** 專用金鑰（`/workspace/padguard-keystore`，非公開）。

## 檔案

- `docs/releases/v0.1.14.md` — 版本說明（大小、雜湊、憑證指紋、驗證）
- `CHANGELOG.md` — 版本變更歷史
- `docs/icon.png` — 預設圖示預覽

## 授權

GPL-3.0-only。見 [LICENSE](LICENSE) 與 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
