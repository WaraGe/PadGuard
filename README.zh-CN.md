<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | 简体中文 | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [更新日志](CHANGELOG.md) · [v0.3.12 发布说明](docs/releases/v0.3.12.md)

用快捷设置磁贴切换子进程限制，排查通知延迟。添加要检查的应用，查看电池和通知设置，并手动确认自启动和最近任务锁定状态。在 Service Doctor 中筛选待处理项，执行前请核对 ADB 命令。

**v0.3.12** · 检查与下载记录保留最近 10 条(`MAX_RECORDS` · `MAX_RAW_CHARS` 16,384 · 丢弃最旧记录保护)+ 下载失败分类新增 `HTTP 5xx` · `其他失败`(所有失败 1:1 分类 `failureClassOf` · `FILTER_HTTP_5XX` · `FILTER_OTHER` · `effectiveFilter` 一致)· 检查记录筛选重启后保留(`update_history_filter` · `cleanCheckFilterPref` · `persistCheckFilter`)· `[记录摘要]` 成功率趋势行(`update_dl_trend` · `update_check_trend` · `update_trend_up`/`down`/`same`)与检查/下载记录清空快捷入口(`update_summary_clear_checks` · `update_summary_clear_downloads`，含确认框)· `[分享诊断]` 开头按分类统计与趋势(`categoryCountsLine` · `diagShareDownloadLine` · `update_diag_dl_classes` · `update_dl_no_failures`)· 深度审计修复(`CHECK_HISTORY_LOCK` 清空与检查完成竞争 · 16,384 字符丢弃最旧 · 检查时间仅整数 · 全部统计统一 10 条窗口 · 跳过未知结果代码 · 空记录保留筛选)· 测试 `v0312Features` · `v0312Audit` · `v0312ReleaseDocs` · `v0312Progress` · `v0312Live` · **1229 键** · PadGuard-0.3.12.apk 774,116 bytes (774.12 KB · 0.77 MB · SHA-256 `8d421998ae2300e81bcf2ff914c06848bd34abd424a530188cd388ba5bcbdc64`) · 92,390 项检查(`sh tests/run-tests.sh`) · docs/releases/v0.3.12.md · versionName 0.3.12 · versionCode 53 · `LIVE_LOCATION_0312`。保留 v0.3.11：PadGuard-0.3.11.apk · docs/releases/v0.3.11.md · versionName 0.3.11 · versionCode 52.
**v0.3.11** · 下载失败分类筛选标签 `HTTP 403` · `超时` · `校验和` · `校验文件损坏` · `存储空间不足`，仅最新失败显示 `[重新下载]`（`DownloadHistory.failureClassOf` · `visibleFilters` · `effectiveFilter` · `filteredTitle` · `countsLine` · `isNewestFailure` · `Views.filterChip`） · 筛选选择重启后保留（`download_history_filter` · `sanitizeStoredFilter` · `cleanDownloadFilterPref`） · 最近 4 秒区间剩余时间（`UpdateProgress.EtaWindow` · `etaSeconds`） · 待安装 APK 签名密钥缓存（`SignerCache`）+ 成功详情签名密钥行（`signerLine` · `update_dl_signer_line`） · 统一[记录摘要]对话框（`summaryDialogBody` · `showUpdateSummaryDialog`） · 深度审计（停顿感知 ETA · 数量行 40 字上限 · SHA 前缀比较） · 测试 `v0311Features` · `v0311Audit` · `v0311ReleaseDocs` · `v0311Progress` · `v0311Live` · **1213 键** · PadGuard-0.3.11.apk 770,020 bytes (770.02 KB · 0.77 MB · SHA-256 `15c9fa3d17509432562b907d3cc08648c9e3bdea15de8780a2516486be564c7b`) · 90,898 项检查（`sh tests/run-tests.sh`） · docs/releases/v0.3.11.md · versionName 0.3.11 · versionCode 52 · `LIVE_LOCATION_0311`。保留 v0.3.10：PadGuard-0.3.10.apk · docs/releases/v0.3.10.md · versionName 0.3.10 · versionCode 51.
**v0.3.10** · 平均速度剩余时间 `45% · 630 KB / 1.39 MB · 剩余约 2 秒` + 分块十进制接收大小（`UpdateProgress.etaSeconds` · `progressBody` · `update_download_eta`） · `.sha256` 文件损坏原因细分 `校验文件损坏 · 原因：65 位十六进制`（`AppUpdater.parseSha256Asset` · `sha-asset` · `update_reason_sha_asset`） · 待安装 APK 摘要行 + [删除文件]（NOFOLLOW · 下载中拒绝 · 确认窗口）+ 成功详情（`DownloadHistory.pendingSummary` · `deletePendingFile`） · 下载记录全部·成功·失败筛选标签 + 仅记录 [分享]（`chipLabel` · `shareBody`） · 深度审计（空时间 TalkBack · `at` 整数 · NOFOLLOW SHA-256 缓存） · 测试 `v0310Features` · `v0310Audit` · `v0310ReleaseDocs` · `v0310Progress` · `v0310Live` · **1184 键** · PadGuard-0.3.10.apk 757,732 bytes (757.73 KB · 0.76 MB · SHA-256 `35d304f6384ef7fed97d85fae8539af4039925ae5f284091f25d94c96e1fcb9b`) · 88,659 项检查 · docs/releases/v0.3.10.md · versionName 0.3.10 · versionCode 51 · `LIVE_LOCATION_0310`。保留 v0.3.9：PadGuard-0.3.9.apk · docs/releases/v0.3.9.md · versionName 0.3.9 · versionCode 50。
**v0.3.9** · 失败详情[复制] + 长按失败行复制 + 长原因高度受限 `ScrollView`（`Views.detailRow` 5 参数 · `Views.cappedScroll` · `DownloadHistory.detailRowA11y` · `copyDownloadDetail`，诚实的成功/空/失败提示）· 更新卡片记录区域压缩——检查记录与下载记录都达到 3 条以上时折叠为一行 `检查 5 条(成功率 60%) · 下载 3 条(成功率 33%)` + [展开记录]/[收起记录]（`UpdateHistory.recordsCompressible` · `recordsSummary` · `recordsToggleLabel` · `recordsToggleA11y` · `open.update_records` · `AccordionPrefs` `update_records`）· 交叉补丁（下载统计一行 `DownloadHistory.statsLine` · 诊断 `下载统计:` · 校验失败 `SHA 期望 01234567… · 实际 fedcba98…` 前 8 位 · 失败记录 16 hex `shaWant`/`shaGot` · `UPDATE_CANCEL_LOCK` · 圆形 ⓘ `op_ic_help` · 手风琴标题 48 dp · 真实 GitHub 302 `Location` 通过——PadCTS v1.3.16 · PadFont v1.3.14 · PayCal v0.6.1）· 深度审计（首个进度回调绕过 64 KB 节流 = v0.3.6 进度测试偶发失败的原因 · 取消–完成竞争 · `space` 失败标题 · ScrollView 零高度回退）· 测试 `v039Features` · `v039Audit` · `v039ReleaseDocs` · `v039Progress` · `v039Live` · **1145 键** · PadGuard-0.3.9.apk 749,540 bytes (749.54 KB · 0.75 MB · SHA-256 `08a17368523b3d607db54aa1b015cba16dbf917b5863a37cf616ea40fa5777f0`) · 85,879 项检查（`sh tests/run-tests.sh`）· docs/releases/v0.3.9.md · versionName 0.3.9 · versionCode 50 · `LIVE_LOCATION_039`。保留 v0.3.8：PadGuard-0.3.8.apk · docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49.
**v0.3.8** · 下载记录失败行详情对话框 + [重新下载] + 单调时钟耗时 ms（`DownloadHistory.detailMessage` · `detailA11y` · `detailTitle` · `isFailure` · `retryable` · `nextAction` · `elapsedMs` · `update_dl_detail_title_fail` · `update_dl_retry_btn` · `update_dl_next_verify` · `update_dl_next_space`，失败行 48 dp 触控，最多 200 字遮蔽令牌的原因，含成功记录的 JSON `"ms"` 与诊断报告）· TalkBack 进度实时播报（`ACCESSIBILITY_LIVE_REGION_POLITE` · `updateAnnounceBucket` · `downloadAnnounceBucket` · `UpdateProgress.announceBucket`，10% / 1 MB 桶，重试·验证·取消强制播报）· 重试进度条 0% 重置 · 交叉补丁（`CANCEL_TOO_LATE` · `cancelOutcome` · `update_download_cancel_late` 延迟取消提示，旧工作线程 `finally` 所属线程保护，单一 `finishedAt`）· 深度审计 · 测试 `v038Features` · `v038Audit` · `v038ReleaseDocs` · `v038Progress` · `v038Live` · **1127 键** · PadGuard-0.3.8.apk 741,348 bytes（741.35 KB · 0.74 MB · SHA-256 `d3735613d13eea83903b4264ee434d04c0bb1b2a2f804424014f249bffc4b992`）· 84,509 项检查（`sh tests/run-tests.sh`）· docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49 · `LIVE_LOCATION_038`。保留 v0.3.7：PadGuard-0.3.7.apk · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48。
**v0.3.7** · 导入预览按应用显示分数变化 — 一行「原 62 → 新 87 (+25)」（`AppMergePreview.scoreChangeLine` · `lastScore` · `mergedScore` · `deltaText` · `protect_history_import_app_score` · `protect_history_import_app_score_new`，新应用为「新 87（首次记录）」）· 折叠的检查记录显示隐藏条数（`hiddenCount` · `hiddenCaption` — 「下方还有 4 条」，切换按钮朗读 `update_history_hidden_more` · `update_history_toggle_a11y_hidden`）· 交叉补丁（纯色横向进度条 `UpdateProgress.barState` · `BAR_INDETERMINATE` · `BAR_HIDDEN` · 纯色 `Views.SolidBar`（`UPDATE_BAR_DP = 8`，0% 渐变，取消时隐藏）· 最近 3 次下载记录 `DownloadHistory`（`update_download_history` · `recordDownloadOutcome` · `DOWNLOAD_HISTORY_LOCK` · `update_dl_history_title` · 自有[清空记录]确认对话框，共 20 个对话框）· 诊断报告块 `DownloadHistory.reportLines` · `Authorization: Bearer ghp_…` 重复遮蔽规范为 `Bearer ***` — PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11）· 深度审计 · 测试 `v037Features` · `v037Audit` · `v037ReleaseDocs` · `v037Progress` · `v037Live` · **1112 键** · PadGuard-0.3.7.apk 737,252 bytes（737.25 KB · 0.74 MB · SHA-256 `36e370200879b84c1a6801957195bcec2f3944205c08375f15146e70fe58ff04`）· 83,257 项检查（`sh tests/run-tests.sh`）· docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48 · `LIVE_LOCATION_037`。保留 v0.3.6：PadGuard-0.3.6.apk · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47。
**v0.3.6** · 可折叠检查记录 — 可见记录达到 3 条以上时只显示最新 1 条并提供[查看全部]/[收起]（`UpdateHistory.collapsible` · `visibleRecords` · `toggleLabel` · `toggleA11y`，状态 `open.update_history` · `AccordionPrefs` 白名单与孤立键清理，空记录画面保留筛选） · 载入前按应用合并预览（`previewMerge` · `AppMergePreview` · `protect_history_import_app_row` 已有 N 条 + 新增 K 条 → M 条，追踪列表外的应用用 CheckBox 取消勾选并通过 `mergeExcluding` 排除） · 交叉补丁（十进制 `UpdateProgress` 正在下载 45% · 630 KB / 1.39 MB · `shouldNotifyProgress` 64 KB / 1% 节流 `PROGRESS_MIN_STEP_BYTES` · 不可变 `DownloadProgress` 快照 `updateProgressLine` · 取消优先 `update_download_progress`/`update_download_retry_prefix` · `AUTH_HEADER` `{1,}` · `isSymlink` fail-closed — PadCTS v1.3.13 · NextStop v0.1.32 · PadFont v1.3.10） · 用户即时指示（整个折叠标题行可点 `chevron.setClickable(false)` · `arrow.setClickable(false)`，问号改为圆形 ⓘ `op_ic_help` = `op_ic_info` 信息矢量） · 深度审计 · tests `v036Features` · `v036Audit` · `v036ReleaseDocs` · `v036Progress` · **1094 键** · PadGuard-0.3.6.apk 729,060 bytes (729.06 KB · 0.73 MB · SHA-256 `872a45c2170e02d0169ad93dea348cc0575d4365f397f511455306ed6e2adf0c`) · 81,756checks (`sh tests/run-tests.sh`) · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47 · `LIVE_LOCATION_036`. v0.3.5 유지: PadGuard-0.3.5.apk · docs/releases/v0.3.5.md · versionName 0.3.5 · versionCode 46. **v0.3.5** · 检查失败行详情对话框 — 仅失败行改为 48dp 可点按行（`Views.detailRow` · TalkBack `detailA11y`“点按查看完整错误原因”），点按后在同一画面显示遮罩令牌后的完整原因（最多 400 字 `MAX_DETAIL_CHARS` · `sanitizeDetail`）、耗时 ms、分类（`detailTitle` · `update_detail_title_fail`）和下一步（`detailMessage`），并可[复制]（第 19 个不透明对话框，无新权限、无接收器） · 交叉补丁（下载重试 `다시 시도 1/2` 提示 `update_download_retry` + `[다운로드 취소]` `update_download_cancel_btn` — `Thread.interrupt()`、只删除普通文件 `.part`、工作线程 `finally` 中清除 `Thread.interrupted()`、记住工作线程启动前的取消、取消提示 `update_download_canceled` · 存储空间提示 `update_download_space` · `RetryListener` · `onRetry` · `isInterruptError` · `UpdateHistory.maskTokens` 幂等令牌遮盖（清理→遮盖→截断，`MAX_RAW_CHARS = 8192`）·“时间超时”预算标签 `update_reason_timeout_budget` · `[진단 공유]` 标题 `update_diag_subject`（PadGuard v0.3.5 诊断）·首行 `update_diag_header` · `update_filter_state` 模板（`diagShareSubject` · `diagShareBody`）·无分享应用时回退“没有可分享的应用，已复制” `share_no_app_copied` — PadCTS v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29 · PadFont v1.3.9）· 深度审计（阻止令牌泄露 · 8,192 字上限 · 中断标志污染执行器 · 启动前取消丢失）· 测试 `v035Features` · `v035Audit` · `v035ReleaseDocs` · `v035Live` · **1076 个键** · 720,868 bytes（720.87 KB · 0.72 MB · SHA-256 `a4593b1f7f37014b1969f16b7c801e02b838a296a0a78e28b49e288614883835`）· 79,486 项检查（`sh tests/run-tests.sh`）。保留 v0.3.4（PadGuard-0.3.4.apk · docs/releases/v0.3.4.md · versionName 0.3.4 · versionCode 45）：检查耗时 ms — 用单调时钟（`UpdateHistory.elapsedSince` · `elapsedText` · `update_hist_elapsed`，`UpdateHistory.MAX_ELAPSED_MS = 60000`）显示为 `성공 · 12-29 17:40 · 1,200 ms`（只接受 JSON 整数，拒绝 `1.9`）+ `[진단 복사]`/`[진단 공유]` 增加 `확인 요약:` 行（`historySummary` · `update_diag_summary`）和每条记录耗时 ms · 交叉补丁（下载重试最多 3 次 `DOWNLOAD_MAX_TRIES = 3` · `downloadRetryPauseMs` 800/1,600 ms · `DOWNLOAD_TOTAL_MS = 180_000` 3 分钟预算 · `.part` 安全清理（仅普通文件） · `isSpaceFailure` ENOSPC 立即停止 · `short read` 重试 · 声明 `Content-Length` 超过 64 MB 预先拒绝 · `isRetryableDownloadError` · `openFollowingRedirects` 修复套接字泄漏 · `UpdateCheck` 减法溢出防护 · `expired` 纳秒精确判定 — PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28） · 深度审计（Error(OOM) 后清理 `.part` · 只删除普通文件 · JSON 整数 ms 边界） · 测试 `v034Features` · `v034Audit` · `v034ReleaseDocs` · **1049 键** · 712,676 bytes (712.68 KB · 0.71 MB · SHA-256 `50c0e7f95bf02118528b73474250b1c59ca319d9e52101f822b190850fbbef68`) · 77,186 项检查（`sh tests/run-tests.sh`）。保留 v0.3.3（PadGuard-0.3.3.apk · docs/releases/v0.3.3.md · versionName 0.3.3 · versionCode 44）：检查记录最多保留 5 条（`UpdateHistory.MAX_RECORDS = 5`）+ 筛选标签数量徽章（`UpdateHistory.count` · `chipLabel` — 全部 5 · 成功 3 · 失败 2，TalkBack 读出数量）+ 最近成功率一行（`UpdateHistory.summaryLine` · `update_hist_summary` — 最近 5 次中成功 3 次（60%）） · 交叉补丁（16 秒检查预算 `UpdateCheck` · `TOTAL_MS = 16000` · 每跳剩余预算 · `hopTimeout` 溢出防护 · `reconcileSha` 不一致拒绝 · 严格 `.sha256` 后续行扫描 · `httpStatus` 词边界 · HTTP 优先分类 · `isHostOnlyOffline` — SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29） · 深度审计（重新读取时丢弃过长的历史 pref · 执行被拒的检查也记入历史） · 测试 `v033Features` · `v033Audit` · `v033ReleaseDocs` · **1042 个键** · 704,484 bytes (704.48 KB · 0.70 MB · SHA-256 `a7fc41a1cf5ec0c497a3a64a99cbca8b0e9dc9a0776181536f0b784dac9aa365`) · 76,359 项检查 (`sh tests/run-tests.sh`). v0.3.2 유지: PadGuard-0.3.2.apk (700,388 bytes · SHA-256 5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23 · 75,544 · 1036) · docs/releases/v0.3.2.md · versionName 0.3.2 · versionCode 43 · 更新检查记录 `全部 · 成功 · 失败` 筛选标签（`update_hist_filter_all` · `update_hist_filter_success` · `update_hist_filter_failure` · `update_hist_empty_failure` · `UpdateHistory.filter` — 0 条记录时隐藏，清除后重置为全部，旋转保持）+ 按失败原因的下一步提示（`update_next_offline` · `update_next_http_403` · `update_next_timeout`）+ 一键[重试检查]（`update_hist_retry_btn` · `update_hist_retry_a11y`） · 交叉补丁（`sha256Digest` 严格校验 · `MAX_JSON_DEPTH = 64` · `startCheck` prefs `RuntimeException` 防护 · `canonicalReleaseTag` · `UPDATE_CHECK.complete()` 规范 v<版本> 标签） · 深度审计（失败后不再显示过时的“已是最新版本”，丢弃超大旧记录，忽略损坏标签） · 测试 `v032Features` · `v032Audit` · `v032ReleaseDocs` · **1036 个键** · 700,388 bytes（700.39 KB · 0.70 MB · SHA-256 `5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23`） · 75,544 项检查（`sh tests/run-tests.sh`）。v0.3.1 保留：PadGuard-0.3.1.apk（696,292 bytes · SHA-256 d16197b405ae7c7bf618927413fef778fc539d1935599bbd8a94763661764fa4 · 73,938 项检查 · 1016 个键） · docs/releases/v0.3.1.md · versionName 0.3.1 · versionCode 42 · `v031Features` · `v031Audit` · `v031ReleaseDocs` · `UpdateHistory` · `update_history_title` · `update_history_clear_btn` · `update_diag_copy_btn` · `update_diag_share_btn` · `update_reason_http_403` · `protect_history_range` · `maxScore` · `minScore` · `update_check_history` · `MAX_AT_MS` · `getAll()` · `recordUpdateCheckOutcome`. v0.3.0 保留：PadGuard-0.3.0.apk（684,004 bytes · SHA-256 e8cddef2772036f47eea6a8f3a51d9870a7befd9b5e41dfc1719a7aefa694d1a · 71,584 项检查 · 986 个键）· docs/releases/v0.3.0.md · versionName 0.3.0 · versionCode 41 · `v030Features` · `v030Audit` · `ScoreHistory.withinDays` · `notify_trend_caption` · `notify_trend_7` · `ScoreSparklineView` · `HEIGHT_DP = 24` · `update_install_summary` · `update_signer_match` · `update_sha_ok_caption` · `update_sha_apk` · `update_notes_version` · `releaseDownloadPath` · `isAllowedReleasesApiPath` · `shortSha`. v0.2.9 保留：`ScoreHistory.importJson` · `ScoreHistory.merge` · `protect_history_import_btn` · `REQ_HISTORY_IMPORT` · `ScoreTrend` · `ScoreTrendView` · `protect_history_graph_desc` · `notify_reserved_installed_line` · `newlyInstalledReserved` · `DOWNLOAD_URL_MAX` · `v029Features` · `v029Audit` · 952。保留既有功能： `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit · TrackerBackup.selectedPackages · notify_reserved_chip · ScoreHistory.exportJson · removeApp · protect_history_clear_app · notesCollapsible · notesFull · shortFingerprint · releasePageUrl · update_signer_fingerprint · downloadBytes · MAX_REDIRECT_HOPS · isAllowedReleasePageUrl · v028Features · v028Audit · 931.

**v0.2.2** · 对通知对比与 Doze 结束确认的深入审计修复了 32 KB 偏好项边界（`MAX_ENCODED_CHARS`）、损坏状态解码和时钟回退；分享摘要（`AlertCompare.shareSummary`）现在也会遮蔽换行、Unicode 空格、大小写和带前缀的密钥。ADB 卡片新增只复制的 **ColorOS 隐藏推送拦截检查** 区块（`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`）：ColorOS 睡眠待机优化（`deepsleep_switch_state`）与解除已停止应用的 `cmd package unstop`。Doze 测试（`DozeTest`）的结束确认保留。测试：`AlertCompareTest`（`v022Audit` · `v022Features`），通过 `run-tests.sh` 运行。

> 尚未在 OPD2515 · ColorOS 17 真机上验证。 本次构建环境既没有加速模拟器（KVM），也没有连接的平板，所以实时 UI、磁贴显示和真实的 `su`/ADB 切换都未实测。

## 安装与使用

<div align="left">

1. 从 [最新发布](https://github.com/WaraGe/PadGuard/releases/latest) 下载 `PadGuard-0.3.5.apk` 并安装（可用 `.sha256` 校验）。
2. 打开应用 → **[守护 · 磁贴]**，选择一种方式：
   - **ADB 授权（无需 root，一次）**
     ```bash
     adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS
     ```
     或者临时 root（Shark-en v2.6.1 + KernelSU v3.3.1）已开启时，在 KernelSU 中允许 PadGuard 的 `su` 请求。
   - **用 ADB 直接开关**（不需要应用权限）
     ```bash
     # 解除
     adb shell settings put global settings_enable_monitor_phantom_procs 0
     # 限制
     adb shell settings put global settings_enable_monitor_phantom_procs 1
     ```
     > ADB 模式只改这个值。dumpsys 的 max_phantom_processes=32 可能不变，请用 `adb shell settings get global settings_enable_monitor_phantom_procs`（0=已解除）确认；dumpsys 请用加引号的 `adb shell "dumpsys activity settings | grep max_phantom_processes"` 查看（Windows 也可用 `| findstr max_phantom_processes`）。
3. **添加快捷设置磁贴**：下拉通知栏 → 编辑（铅笔）→ 长按 **PadGuard 子进程限制** 磁贴并拖到上方，即可在面板中直接开关。
4. 在 **[通知检查]** 中搜索添加应用，然后用 **[电池设置] · [自动启动] · [通知设置]** 打开对应页面并允许。

</div>

> 完全重启后临时 root 会消失。PadGuard 只在 `su` 可用时走 root 路径，否则使用 ADB 权限路径或显示说明。

| 磁贴显示 | 含义 |
|---|---|
| **限制已解除**（激活） | `settings_enable_monitor_phantom_procs = 0` 或 `max_phantom_processes` 无限制 |
| **限制已开启**（未激活） | Android 默认值（每个应用 32 个子进程）生效 |
| **需要权限**（不可用） | PadGuard 还没有 ADB 权限或 Root |

## 权限（共 3 个）

| 权限 | 用途 |
|---|---|
| `INTERNET` | 应用内更新检查与下载（仅官方 GitHub Releases） |
| `REQUEST_INSTALL_PACKAGES` | 打开已下载更新 APK 的系统安装界面 |
| `WRITE_SECURE_SETTINGS` | 通过 ADB 授予一次（可选）；仅用于无需 root 修改 `settings_enable_monitor_phantom_procs`。不授予时可用临时 root（`su`） |

<div align="left">

- 没有其他权限：`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`、无障碍、存储权限都没有。
- 按 Android 11+ 包可见性，应用列表只查询**带启动器图标的**应用以及 `<queries>` 中列出的包：`com.kakao.talk`、`com.sampleapp`、`com.google.android.gm`、`dev.warage.padcts`、`dev.warage.nextstop`、`dev.warage.padlink`、`dev.idroid.panel`，以及自动启动候选包（`com.oplus.battery`、`com.oplus.safecenter`、`com.coloros.safecenter`、`com.oppo.safe`、`com.oneplus.security`、`com.coloros.oppoguardelf`）。

</div>

<details>
<summary>构建与测试</summary>

<div align="left">

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)，不使用 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# 桌面 JVM 测试（不需要 Android 设备）
sh tests/run-tests.sh      # ALL TESTS PASSED
```

</div>

<div align="left">

- 包名 `dev.warage.padguard` · `versionName 0.3.12` · `versionCode 53` · minSdk 28 · targetSdk 35 · 纯 Java。
- 测试还覆盖 v0.2.2 的 ColorOS 推送拦截检查区块、审计回归和 Doze 结束确认（`AlertCompareTest` · `v022Features` · `v022Audit`）。

</div>

</details>

## 许可证

GPL-3.0-only。见 [LICENSE](LICENSE) 与 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

[旧版说明](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.zh-CN.md)

</div>
