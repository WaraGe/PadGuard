<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | 繁體中文 | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [變更記錄](CHANGELOG.md) · [v0.3.12 版本說明](docs/releases/v0.3.12.md)

用快速設定圖塊切換子程序限制，找出通知延遲的原因。加入要檢查的應用程式，查看電池與通知設定，並手動確認自動啟動及最近使用的應用程式鎖定狀態。在 Service Doctor 中篩選待處理項目，執行前請核對 ADB 指令。

**v0.3.12** · 檢查與下載記錄保留最近 10 筆(`MAX_RECORDS` · `MAX_RAW_CHARS` 16,384 · 丟棄最舊保護)+ 下載失敗分類新增 `HTTP 5xx` · `其他失敗`(所有失敗 1:1 分類 `failureClassOf` · `FILTER_HTTP_5XX` · `FILTER_OTHER` · `effectiveFilter` 一致)· 檢查記錄篩選重啟後保留(`update_history_filter` · `cleanCheckFilterPref` · `persistCheckFilter`)· `[記錄摘要]` 成功率趨勢行(`update_dl_trend` · `update_check_trend` · `update_trend_up`/`down`/`same`)與檢查/下載記錄清除捷徑(`update_summary_clear_checks` · `update_summary_clear_downloads`，含確認視窗)· `[分享診斷]` 開頭分類統計與趨勢(`categoryCountsLine` · `diagShareDownloadLine` · `update_diag_dl_classes` · `update_dl_no_failures`)· 深度稽核修正(`CHECK_HISTORY_LOCK` 清除與檢查完成競爭 · 16,384 字元丟棄最舊 · 檢查時間僅整數 · 全部統計統一 10 筆視窗 · 略過未知結果代碼 · 空記錄保留篩選)· 測試 `v0312Features` · `v0312Audit` · `v0312ReleaseDocs` · `v0312Progress` · `v0312Live` · **1229 鍵** · PadGuard-0.3.12.apk 774,116 bytes (774.12 KB · 0.77 MB · SHA-256 `8d421998ae2300e81bcf2ff914c06848bd34abd424a530188cd388ba5bcbdc64`) · 92,390 項檢查(`sh tests/run-tests.sh`) · docs/releases/v0.3.12.md · versionName 0.3.12 · versionCode 53 · `LIVE_LOCATION_0312`。保留 v0.3.11：PadGuard-0.3.11.apk · docs/releases/v0.3.11.md · versionName 0.3.11 · versionCode 52.
**v0.3.11** · 下載失敗分類篩選標籤 `HTTP 403` · `逾時` · `校驗和` · `校驗檔案損壞` · `儲存空間不足`，僅最新失敗顯示 `[重新下載]`（`DownloadHistory.failureClassOf` · `visibleFilters` · `effectiveFilter` · `filteredTitle` · `countsLine` · `isNewestFailure` · `Views.filterChip`） · 篩選選擇重啟後保留（`download_history_filter` · `sanitizeStoredFilter` · `cleanDownloadFilterPref`） · 最近 4 秒區間剩餘時間（`UpdateProgress.EtaWindow` · `etaSeconds`） · 待安裝 APK 簽章金鑰快取（`SignerCache`）+ 成功詳情簽章金鑰行（`signerLine` · `update_dl_signer_line`） · 統一[記錄摘要]對話框（`summaryDialogBody` · `showUpdateSummaryDialog`） · 深度稽核（停頓感知 ETA · 數量列 40 字上限 · SHA 前綴比較） · 測試 `v0311Features` · `v0311Audit` · `v0311ReleaseDocs` · `v0311Progress` · `v0311Live` · **1213 鍵** · PadGuard-0.3.11.apk 770,020 bytes (770.02 KB · 0.77 MB · SHA-256 `15c9fa3d17509432562b907d3cc08648c9e3bdea15de8780a2516486be564c7b`) · 90,898 項檢查（`sh tests/run-tests.sh`） · docs/releases/v0.3.11.md · versionName 0.3.11 · versionCode 52 · `LIVE_LOCATION_0311`。保留 v0.3.10：PadGuard-0.3.10.apk · docs/releases/v0.3.10.md · versionName 0.3.10 · versionCode 51.
**v0.3.10** · 平均速度剩餘時間 `45% · 630 KB / 1.39 MB · 剩餘約 2 秒` + 分塊十進位接收大小（`UpdateProgress.etaSeconds` · `progressBody` · `update_download_eta`） · `.sha256` 檔案損壞原因細分 `校驗檔案損壞 · 原因：65 位十六進位`（`AppUpdater.parseSha256Asset` · `sha-asset` · `update_reason_sha_asset`） · 待安裝 APK 摘要列 + [刪除檔案]（NOFOLLOW · 下載中拒絕 · 確認視窗）+ 成功詳情（`DownloadHistory.pendingSummary` · `deletePendingFile`） · 下載記錄全部·成功·失敗篩選標籤 + 僅記錄 [分享]（`chipLabel` · `shareBody`） · 深度審計（空白時間 TalkBack · `at` 整數 · NOFOLLOW SHA-256 快取） · 測試 `v0310Features` · `v0310Audit` · `v0310ReleaseDocs` · `v0310Progress` · `v0310Live` · **1184 鍵** · PadGuard-0.3.10.apk 757,732 bytes (757.73 KB · 0.76 MB · SHA-256 `35d304f6384ef7fed97d85fae8539af4039925ae5f284091f25d94c96e1fcb9b`) · 88,659 項檢查 · docs/releases/v0.3.10.md · versionName 0.3.10 · versionCode 51 · `LIVE_LOCATION_0310`。保留 v0.3.9：PadGuard-0.3.9.apk · docs/releases/v0.3.9.md · versionName 0.3.9 · versionCode 50。
**v0.3.9** · 失敗詳情[複製] + 長按失敗列複製 + 長原因高度受限 `ScrollView`（`Views.detailRow` 5 參數 · `Views.cappedScroll` · `DownloadHistory.detailRowA11y` · `copyDownloadDetail`，誠實的成功/空白/失敗提示）· 更新卡片記錄區域壓縮——檢查記錄與下載記錄都達到 3 筆以上時折疊為一行 `檢查 5 筆(成功率 60%) · 下載 3 筆(成功率 33%)` + [展開記錄]/[收起記錄]（`UpdateHistory.recordsCompressible` · `recordsSummary` · `recordsToggleLabel` · `recordsToggleA11y` · `open.update_records` · `AccordionPrefs` `update_records`）· 交叉補丁（下載統計一行 `DownloadHistory.statsLine` · 診斷 `下載統計:` · 校驗失敗 `SHA 期望 01234567… · 實際 fedcba98…` 前 8 位 · 失敗記錄 16 hex `shaWant`/`shaGot` · `UPDATE_CANCEL_LOCK` · 圓形 ⓘ `op_ic_help` · 手風琴標題 48 dp · 真實 GitHub 302 `Location` 通過——PadCTS v1.3.16 · PadFont v1.3.14 · PayCal v0.6.1）· 深度稽核（首個進度回呼繞過 64 KB 節流 = v0.3.6 進度測試偶發失敗的原因 · 取消–完成競爭 · `space` 失敗標題 · ScrollView 零高度回退）· 測試 `v039Features` · `v039Audit` · `v039ReleaseDocs` · `v039Progress` · `v039Live` · **1145 鍵** · PadGuard-0.3.9.apk 749,540 bytes (749.54 KB · 0.75 MB · SHA-256 `08a17368523b3d607db54aa1b015cba16dbf917b5863a37cf616ea40fa5777f0`) · 85,879 項檢查（`sh tests/run-tests.sh`）· docs/releases/v0.3.9.md · versionName 0.3.9 · versionCode 50 · `LIVE_LOCATION_039`。保留 v0.3.8：PadGuard-0.3.8.apk · docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49.
**v0.3.8** · 下載記錄失敗列詳情對話框 + [重新下載] + 單調時鐘耗時 ms（`DownloadHistory.detailMessage` · `detailA11y` · `detailTitle` · `isFailure` · `retryable` · `nextAction` · `elapsedMs` · `update_dl_detail_title_fail` · `update_dl_retry_btn` · `update_dl_next_verify` · `update_dl_next_space`，失敗列 48 dp 觸控，最多 200 字遮蔽權杖的原因，含成功記錄的 JSON `"ms"` 與診斷報告）· TalkBack 進度即時播報（`ACCESSIBILITY_LIVE_REGION_POLITE` · `updateAnnounceBucket` · `downloadAnnounceBucket` · `UpdateProgress.announceBucket`，10% / 1 MB 桶，重試·驗證·取消強制播報）· 重試進度條 0% 重置 · 交叉補丁（`CANCEL_TOO_LATE` · `cancelOutcome` · `update_download_cancel_late` 延遲取消提示，舊工作執行緒 `finally` 所屬執行緒保護，單一 `finishedAt`）· 深度稽核 · 測試 `v038Features` · `v038Audit` · `v038ReleaseDocs` · `v038Progress` · `v038Live` · **1127 鍵** · PadGuard-0.3.8.apk 741,348 bytes（741.35 KB · 0.74 MB · SHA-256 `d3735613d13eea83903b4264ee434d04c0bb1b2a2f804424014f249bffc4b992`）· 84,509 項檢查（`sh tests/run-tests.sh`）· docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49 · `LIVE_LOCATION_038`。保留 v0.3.7：PadGuard-0.3.7.apk · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48。
**v0.3.7** · 匯入預覽按應用顯示分數變化 — 一行「原 62 → 新 87 (+25)」（`AppMergePreview.scoreChangeLine` · `lastScore` · `mergedScore` · `deltaText` · `protect_history_import_app_score` · `protect_history_import_app_score_new`，新應用為「新 87（首次記錄）」）· 摺疊的檢查記錄顯示隱藏筆數（`hiddenCount` · `hiddenCaption` — 「下方還有 4 筆」，切換按鈕朗讀 `update_history_hidden_more` · `update_history_toggle_a11y_hidden`）· 交叉補丁（純色橫向進度條 `UpdateProgress.barState` · `BAR_INDETERMINATE` · `BAR_HIDDEN` · 純色 `Views.SolidBar`（`UPDATE_BAR_DP = 8`，0% 漸層，取消時隱藏）· 最近 3 次下載記錄 `DownloadHistory`（`update_download_history` · `recordDownloadOutcome` · `DOWNLOAD_HISTORY_LOCK` · `update_dl_history_title` · 自有[清空記錄]確認對話框，共 20 個對話框）· 診斷報告區塊 `DownloadHistory.reportLines` · `Authorization: Bearer ghp_…` 重複遮蔽正規化為 `Bearer ***` — PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11）· 深度稽核 · 測試 `v037Features` · `v037Audit` · `v037ReleaseDocs` · `v037Progress` · `v037Live` · **1112 鍵** · PadGuard-0.3.7.apk 737,252 bytes（737.25 KB · 0.74 MB · SHA-256 `36e370200879b84c1a6801957195bcec2f3944205c08375f15146e70fe58ff04`）· 83,257 項檢查（`sh tests/run-tests.sh`）· docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48 · `LIVE_LOCATION_037`。保留 v0.3.6：PadGuard-0.3.6.apk · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47。
**v0.3.6** · 可摺疊檢查記錄 — 可見記錄達 3 筆以上時只顯示最新 1 筆並提供[查看全部]/[收起]（`UpdateHistory.collapsible` · `visibleRecords` · `toggleLabel` · `toggleA11y`，狀態 `open.update_history` · `AccordionPrefs` 白名單與孤立鍵清理，空記錄畫面保留篩選） · 載入前依應用合併預覽（`previewMerge` · `AppMergePreview` · `protect_history_import_app_row` 已有 N 筆 + 新增 K 筆 → M 筆，追蹤清單外的應用用 CheckBox 取消勾選並以 `mergeExcluding` 排除） · 交叉修補（十進位 `UpdateProgress` 正在下載 45% · 630 KB / 1.39 MB · `shouldNotifyProgress` 64 KB / 1% 節流 `PROGRESS_MIN_STEP_BYTES` · 不可變 `DownloadProgress` 快照 `updateProgressLine` · 取消優先 `update_download_progress`/`update_download_retry_prefix` · `AUTH_HEADER` `{1,}` · `isSymlink` fail-closed — PadCTS v1.3.13 · NextStop v0.1.32 · PadFont v1.3.10） · 使用者即時指示（整個摺疊標題列可點 `chevron.setClickable(false)` · `arrow.setClickable(false)`，問號改為圓形 ⓘ `op_ic_help` = `op_ic_info` 資訊向量） · 深度稽核 · tests `v036Features` · `v036Audit` · `v036ReleaseDocs` · `v036Progress` · **1094 鍵** · PadGuard-0.3.6.apk 729,060 bytes (729.06 KB · 0.73 MB · SHA-256 `872a45c2170e02d0169ad93dea348cc0575d4365f397f511455306ed6e2adf0c`) · 81,756checks (`sh tests/run-tests.sh`) · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47 · `LIVE_LOCATION_036`. v0.3.5 유지: PadGuard-0.3.5.apk · docs/releases/v0.3.5.md · versionName 0.3.5 · versionCode 46. **v0.3.5** · 檢查失敗列詳情對話框 — 僅失敗列改為 48dp 可點按列（`Views.detailRow` · TalkBack `detailA11y`「點按查看完整錯誤原因」），點按後在同一畫面顯示遮罩權杖後的完整原因（最多 400 字 `MAX_DETAIL_CHARS` · `sanitizeDetail`）、耗時 ms、分類（`detailTitle` · `update_detail_title_fail`）與下一步（`detailMessage`），並可[複製]（第 19 個不透明對話框，無新權限、無接收器） · 交叉修補（下載重試 `다시 시도 1/2` 提示 `update_download_retry` + `[다운로드 취소]` `update_download_cancel_btn` — `Thread.interrupt()`、只刪除一般檔案 `.part`、工作執行緒 `finally` 中清除 `Thread.interrupted()`、記住工作執行緒啟動前的取消、取消提示 `update_download_canceled` · 儲存空間提示 `update_download_space` · `RetryListener` · `onRetry` · `isInterruptError` · `UpdateHistory.maskTokens` 冪等權杖遮罩（清理→遮罩→截斷，`MAX_RAW_CHARS = 8192`）·逾時預算標籤 `update_reason_timeout_budget` · `[진단 공유]` 標題 `update_diag_subject`（PadGuard v0.3.5 診斷）·首行 `update_diag_header` · `update_filter_state` 模板（`diagShareSubject` · `diagShareBody`）·無分享應用時回退「沒有可分享的應用，已複製」 `share_no_app_copied` — PadCTS v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29 · PadFont v1.3.9）· 深度稽核（阻止權杖外洩 · 8,192 字上限 · 中斷旗標污染執行程式 · 啟動前取消遺失）· 測試 `v035Features` · `v035Audit` · `v035ReleaseDocs` · `v035Live` · **1076 個鍵** · 720,868 bytes（720.87 KB · 0.72 MB · SHA-256 `a4593b1f7f37014b1969f16b7c801e02b838a296a0a78e28b49e288614883835`）· 79,486 項檢查（`sh tests/run-tests.sh`）。保留 v0.3.4（PadGuard-0.3.4.apk · docs/releases/v0.3.4.md · versionName 0.3.4 · versionCode 45）：檢查耗時 ms — 以單調時鐘（`UpdateHistory.elapsedSince` · `elapsedText` · `update_hist_elapsed`，`UpdateHistory.MAX_ELAPSED_MS = 60000`）顯示為 `성공 · 12-29 17:40 · 1,200 ms`（僅接受 JSON 整數，拒絕 `1.9`）+ `[진단 복사]`/`[진단 공유]` 增加 `확인 요약:` 行（`historySummary` · `update_diag_summary`）與每筆記錄耗時 ms · 交叉修補（下載重試最多 3 次 `DOWNLOAD_MAX_TRIES = 3` · `downloadRetryPauseMs` 800/1,600 ms · `DOWNLOAD_TOTAL_MS = 180_000` 3 分鐘預算 · `.part` 安全清理（僅一般檔案） · `isSpaceFailure` ENOSPC 立即停止 · `short read` 重試 · 宣告 `Content-Length` 超過 64 MB 預先拒絕 · `isRetryableDownloadError` · `openFollowingRedirects` 修復通訊端洩漏 · `UpdateCheck` 減法溢位防護 · `expired` 奈秒精確判定 — PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28） · 深度稽核（Error(OOM) 後清理 `.part` · 只刪除一般檔案 · JSON 整數 ms 邊界） · 測試 `v034Features` · `v034Audit` · `v034ReleaseDocs` · **1049 鍵** · 712,676 bytes (712.68 KB · 0.71 MB · SHA-256 `50c0e7f95bf02118528b73474250b1c59ca319d9e52101f822b190850fbbef68`) · 77,186 項檢查（`sh tests/run-tests.sh`）。保留 v0.3.3（PadGuard-0.3.3.apk · docs/releases/v0.3.3.md · versionName 0.3.3 · versionCode 44）：更新檢查記錄最多保留 5 條（`UpdateHistory.MAX_RECORDS = 5`）+ 篩選晶片數量徽章（`UpdateHistory.count` · `chipLabel` — 全部 5 · 成功 3 · 失敗 2，TalkBack 讀出數量）+ 最近成功率一行（`UpdateHistory.summaryLine` · `update_hist_summary` — 最近 5 次中成功 3 次（60%）） · 交叉補丁（16 秒檢查預算 `UpdateCheck` · `TOTAL_MS = 16000` · 每跳剩餘預算 · `hopTimeout` 溢位防護 · `reconcileSha` 不一致拒絕 · 嚴格 `.sha256` 後續行掃描 · `httpStatus` 詞邊界 · HTTP 優先分類 · `isHostOnlyOffline` — SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29） · 深度審計（重新讀取時丟棄過長的歷史 pref · 執行被拒的檢查也記入歷史） · 測試 `v033Features` · `v033Audit` · `v033ReleaseDocs` · **1042 個鍵** · 704,484 bytes (704.48 KB · 0.70 MB · SHA-256 `a7fc41a1cf5ec0c497a3a64a99cbca8b0e9dc9a0776181536f0b784dac9aa365`) · 76,359 項檢查 (`sh tests/run-tests.sh`). v0.3.2 유지: PadGuard-0.3.2.apk (700,388 bytes · SHA-256 5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23 · 75,544 · 1036) · docs/releases/v0.3.2.md · versionName 0.3.2 · versionCode 43 · 更新檢查記錄 `全部 · 成功 · 失敗` 篩選晶片（`update_hist_filter_all` · `update_hist_filter_success` · `update_hist_filter_failure` · `update_hist_empty_failure` · `UpdateHistory.filter` — 0 筆記錄時隱藏，清除後重置為全部，旋轉保持）+ 依失敗原因的下一步提示（`update_next_offline` · `update_next_http_403` · `update_next_timeout`）+ 一鍵[重試檢查]（`update_hist_retry_btn` · `update_hist_retry_a11y`） · 交叉補丁（`sha256Digest` 嚴格驗證 · `MAX_JSON_DEPTH = 64` · `startCheck` prefs `RuntimeException` 防護 · `canonicalReleaseTag` · `UPDATE_CHECK.complete()` 正規 v<版本> 標籤） · 深度稽核（失敗後不再顯示過時的「已是最新版本」，丟棄超大舊記錄，忽略損壞標籤） · 測試 `v032Features` · `v032Audit` · `v032ReleaseDocs` · **1036 個鍵** · 700,388 bytes（700.39 KB · 0.70 MB · SHA-256 `5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23`） · 75,544 項檢查（`sh tests/run-tests.sh`）。v0.3.1 保留：PadGuard-0.3.1.apk（696,292 bytes · SHA-256 d16197b405ae7c7bf618927413fef778fc539d1935599bbd8a94763661764fa4 · 73,938 項檢查 · 1016 個鍵） · docs/releases/v0.3.1.md · versionName 0.3.1 · versionCode 42 · `v031Features` · `v031Audit` · `v031ReleaseDocs` · `UpdateHistory` · `update_history_title` · `update_history_clear_btn` · `update_diag_copy_btn` · `update_diag_share_btn` · `update_reason_http_403` · `protect_history_range` · `maxScore` · `minScore` · `update_check_history` · `MAX_AT_MS` · `getAll()` · `recordUpdateCheckOutcome`. v0.3.0 保留：PadGuard-0.3.0.apk（684,004 bytes · SHA-256 e8cddef2772036f47eea6a8f3a51d9870a7befd9b5e41dfc1719a7aefa694d1a · 71,584 项检查 · 986 个键）· docs/releases/v0.3.0.md · versionName 0.3.0 · versionCode 41 · `v030Features` · `v030Audit` · `ScoreHistory.withinDays` · `notify_trend_caption` · `notify_trend_7` · `ScoreSparklineView` · `HEIGHT_DP = 24` · `update_install_summary` · `update_signer_match` · `update_sha_ok_caption` · `update_sha_apk` · `update_notes_version` · `releaseDownloadPath` · `isAllowedReleasesApiPath` · `shortSha`. v0.2.9 保留：`ScoreHistory.importJson` · `ScoreHistory.merge` · `protect_history_import_btn` · `REQ_HISTORY_IMPORT` · `ScoreTrend` · `ScoreTrendView` · `protect_history_graph_desc` · `notify_reserved_installed_line` · `newlyInstalledReserved` · `DOWNLOAD_URL_MAX` · `v029Features` · `v029Audit` · 952。保留既有功能： `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit · TrackerBackup.selectedPackages · notify_reserved_chip · ScoreHistory.exportJson · removeApp · protect_history_clear_app · notesCollapsible · notesFull · shortFingerprint · releasePageUrl · update_signer_fingerprint · downloadBytes · MAX_REDIRECT_HOPS · isAllowedReleasePageUrl · v028Features · v028Audit · 931.

**v0.2.2** · 深入稽核通知比較與 Doze 結束確認，修正 32 KB 偏好項目邊界（`MAX_ENCODED_CHARS`）、損壞狀態解碼與時鐘回退；分享摘要（`AlertCompare.shareSummary`）也會遮蔽換行、Unicode 空格、大小寫與帶前綴的密鑰。ADB 卡片新增只複製的 **ColorOS 隱藏推送阻擋檢查** 區塊（`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`）：ColorOS 睡眠待機最佳化（`deepsleep_switch_state`）與解除已停止應用的 `cmd package unstop`。Doze 測試（`DozeTest`）的結束確認保留。測試：`AlertCompareTest`（`v022Audit` · `v022Features`），透過 `run-tests.sh` 執行。

> 尚未在 OPD2515 · ColorOS 17 實機驗證。 本次建置環境既沒有加速模擬器（KVM），也沒有連接的平板，因此即時 UI、磚顯示與真實的 `su`/ADB 切換都未實測。

## 安裝與使用

<div align="left">

1. 從 [最新發行](https://github.com/WaraGe/PadGuard/releases/latest) 下載 `PadGuard-0.3.5.apk` 並安裝（可用 `.sha256` 驗證）。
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

- 套件 `dev.warage.padguard` · `versionName 0.3.12` · `versionCode 53` · minSdk 28 · targetSdk 35 · 純 Java。
- 測試也涵蓋 v0.2.2 的 ColorOS 推送阻擋檢查區塊、稽核回歸與 Doze 結束確認（`AlertCompareTest` · `v022Features` · `v022Audit`）。

</div>

</details>

## 授權

GPL-3.0-only。見 [LICENSE](LICENSE) 與 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

[舊版說明](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.zh-TW.md)

</div>
