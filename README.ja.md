<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | 日本語 | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [変更履歴](CHANGELOG.md) · [v0.3.12 リリースノート](docs/releases/v0.3.12.md)

クイック設定で子プロセス制限を切り替え、通知が遅れる原因を調べます。対象アプリを追加して電池と通知の設定を確認し、自動起動と履歴画面でのロックは手動で確認してください。Service Doctor で要対応の項目を絞り込み、実行前に ADB コマンドを確認できます。

**v0.3.12** · 確認・ダウンロード履歴の直近 10 件(`MAX_RECORDS` · `MAX_RAW_CHARS` 16,384 · 古い記録から破棄するガード)+ ダウンロード失敗分類 `HTTP 5xx` · `その他の失敗`(全失敗を 1:1 分類 `failureClassOf` · `FILTER_HTTP_5XX` · `FILTER_OTHER` · `effectiveFilter` パリティ)· 確認履歴フィルターを再起動後も保持(`update_history_filter` · `cleanCheckFilterPref` · `persistCheckFilter`)· `[履歴サマリー]` 成功率推移行(`update_dl_trend` · `update_check_trend` · `update_trend_up`/`down`/`same`)と確認・ダウンロード履歴の消去ショートカット(`update_summary_clear_checks` · `update_summary_clear_downloads`、確認ダイアログ付き)· `[診断を共有]` 見出しの分類別件数と推移(`categoryCountsLine` · `diagShareDownloadLine` · `update_diag_dl_classes` · `update_dl_no_failures`)· 深層監査の修正(`CHECK_HISTORY_LOCK` 確認消去の競合 · 16,384 文字のドロップオールデスト · 確認時刻は整数リテラルのみ · 10 件ウィンドウに統一 · 未知の結果コードをスキップ · 空履歴でフィルター保持)· テスト `v0312Features` · `v0312Audit` · `v0312ReleaseDocs` · `v0312Progress` · `v0312Live` · **1229 キー** · PadGuard-0.3.12.apk 774,116 bytes (774.12 KB · 0.77 MB · SHA-256 `8d421998ae2300e81bcf2ff914c06848bd34abd424a530188cd388ba5bcbdc64`) · 92,390 チェック(`sh tests/run-tests.sh`) · docs/releases/v0.3.12.md · versionName 0.3.12 · versionCode 53 · `LIVE_LOCATION_0312`。v0.3.11 維持: PadGuard-0.3.11.apk · docs/releases/v0.3.11.md · versionName 0.3.11 · versionCode 52.
**v0.3.11** · ダウンロード失敗分類のフィルタータグ `HTTP 403` · `タイムアウト` · `チェックサム` · `チェックサムファイル破損` · `保存容量不足`、最新の失敗だけに `[再ダウンロード]`（`DownloadHistory.failureClassOf` · `visibleFilters` · `effectiveFilter` · `filteredTitle` · `countsLine` · `isNewestFailure` · `Views.filterChip`） · フィルター選択の再起動後維持（`download_history_filter` · `sanitizeStoredFilter` · `cleanDownloadFilterPref`） · 直近 4 秒区間の残り時間（`UpdateProgress.EtaWindow` · `etaSeconds`） · 待機中 APK の署名キーキャッシュ（`SignerCache`）+ 成功詳細の署名キー行（`signerLine` · `update_dl_signer_line`） · 統合 [記録の概要] ダイアログ（`summaryDialogBody` · `showUpdateSummaryDialog`） · 深層監査（停止を考慮した ETA · 件数行 40 字上限 · SHA 先頭比較） · テスト `v0311Features` · `v0311Audit` · `v0311ReleaseDocs` · `v0311Progress` · `v0311Live` · **1213 キー** · PadGuard-0.3.11.apk 770,020 bytes (770.02 KB · 0.77 MB · SHA-256 `15c9fa3d17509432562b907d3cc08648c9e3bdea15de8780a2516486be564c7b`) · 90,898 チェック（`sh tests/run-tests.sh`） · docs/releases/v0.3.11.md · versionName 0.3.11 · versionCode 52 · `LIVE_LOCATION_0311`。v0.3.10 維持: PadGuard-0.3.10.apk · docs/releases/v0.3.10.md · versionName 0.3.10 · versionCode 51.
**v0.3.10** · 平均速度の残り時間 `45% · 630 KB / 1.39 MB · 残り約 2 秒` + chunked 十進の受信サイズ（`UpdateProgress.etaSeconds` · `progressBody` · `update_download_eta`） · `.sha256` ファイル破損原因の細分化 `チェックサムファイル破損 · 原因: 65桁の16進`（`AppUpdater.parseSha256Asset` · `sha-asset` · `update_reason_sha_asset`） · 待機 APK の要約行 + [ファイルを削除]（NOFOLLOW · ダウンロード中は拒否 · 確認ダイアログ）+ 成功詳細（`DownloadHistory.pendingSummary` · `deletePendingFile`） · ダウンロード履歴の全体·成功·失敗フィルタチップ + 履歴だけ [共有]（`chipLabel` · `shareBody`） · 深掘り監査（空の時刻 TalkBack · `at` 整数 · NOFOLLOW SHA-256 キャッシュ） · テスト `v0310Features` · `v0310Audit` · `v0310ReleaseDocs` · `v0310Progress` · `v0310Live` · **1184 キー** · PadGuard-0.3.10.apk 757,732 bytes (757.73 KB · 0.76 MB · SHA-256 `35d304f6384ef7fed97d85fae8539af4039925ae5f284091f25d94c96e1fcb9b`) · 88,659 チェック · docs/releases/v0.3.10.md · versionName 0.3.10 · versionCode 51 · `LIVE_LOCATION_0310`。v0.3.9 維持: PadGuard-0.3.9.apk · docs/releases/v0.3.9.md · versionName 0.3.9 · versionCode 50。
**v0.3.9** · 失敗詳細の [コピー] + 失敗行の長押しコピー + 長い理由の高さ制限 `ScrollView`（`Views.detailRow` 5 引数 · `Views.cappedScroll` · `DownloadHistory.detailRowA11y` · `copyDownloadDetail`、正直な成功/空/失敗トースト）· 更新カードの記録欄を圧縮——確認履歴とダウンロード履歴がどちらも 3 件以上なら 1 行 `確認 5 件(成功率 60%) · ダウンロード 3 件(成功率 33%)` + [記録を表示]/[記録を折りたたむ]（`UpdateHistory.recordsCompressible` · `recordsSummary` · `recordsToggleLabel` · `recordsToggleA11y` · `open.update_records` · `AccordionPrefs` `update_records`）· クロスパッチ（ダウンロード統計 1 行 `DownloadHistory.statsLine` · 診断 `ダウンロード統計:` · チェックサム失敗 `SHA 期待 01234567… · 実際 fedcba98…` 先頭 8 桁 · 失敗記録に 16 hex `shaWant`/`shaGot` · `UPDATE_CANCEL_LOCK` · 円形 ⓘ `op_ic_help` · アコーディオンヘッダー 48 dp · 実 GitHub 302 `Location` 通過——PadCTS v1.3.16 · PadFont v1.3.14 · PayCal v0.6.1）· 深い監査（最初の進行コールバックが 64 KB スロットルを素通り = v0.3.6 進行テストの時々失敗の原因を修正 · キャンセル–完了競合 · `space` 失敗タイトル · ScrollView 0 高さフォールバック）· テスト `v039Features` · `v039Audit` · `v039ReleaseDocs` · `v039Progress` · `v039Live` · **1145 キー** · PadGuard-0.3.9.apk 749,540 bytes (749.54 KB · 0.75 MB · SHA-256 `08a17368523b3d607db54aa1b015cba16dbf917b5863a37cf616ea40fa5777f0`) · 85,879 チェック（`sh tests/run-tests.sh`）· docs/releases/v0.3.9.md · versionName 0.3.9 · versionCode 50 · `LIVE_LOCATION_039`。v0.3.8 維持: PadGuard-0.3.8.apk · docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49.
**v0.3.8** · ダウンロード履歴の失敗行の詳細ダイアログ + [再ダウンロード] + 単調時計の所要 ms（`DownloadHistory.detailMessage` · `detailA11y` · `detailTitle` · `isFailure` · `retryable` · `nextAction` · `elapsedMs` · `update_dl_detail_title_fail` · `update_dl_retry_btn` · `update_dl_next_verify` · `update_dl_next_space`、失敗行 48 dp タッチ、最大 200 文字のトークン伏せ理由、成功記録も含む JSON `"ms"` と診断レポート）· TalkBack 進行ライブ通知（`ACCESSIBILITY_LIVE_REGION_POLITE` · `updateAnnounceBucket` · `downloadAnnounceBucket` · `UpdateProgress.announceBucket`、10% / 1 MB バケット、再試行・検証・キャンセルは強制読み上げ）· 再試行バー 0% リセット · クロスパッチ（`CANCEL_TOO_LATE` · `cancelOutcome` · `update_download_cancel_late` 遅延キャンセル案内、古いワーカーの `finally` 所有者スレッド保護、単一 `finishedAt`）· 深い監査 · テスト `v038Features` · `v038Audit` · `v038ReleaseDocs` · `v038Progress` · `v038Live` · **1127 キー** · PadGuard-0.3.8.apk 741,348 bytes（741.35 KB · 0.74 MB · SHA-256 `d3735613d13eea83903b4264ee434d04c0bb1b2a2f804424014f249bffc4b992`）· 84,509 チェック（`sh tests/run-tests.sh`）· docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49 · `LIVE_LOCATION_038`。v0.3.7 維持: PadGuard-0.3.7.apk · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48。
**v0.3.7** · インポートプレビューのアプリ別スコア変化 — 「元 62 → 新 87 (+25)」の 1 行（`AppMergePreview.scoreChangeLine` · `lastScore` · `mergedScore` · `deltaText` · `protect_history_import_app_score` · `protect_history_import_app_score_new`、新規アプリは「新 87（初回記録）」）· 折りたたんだ確認履歴の隠れた件数（`hiddenCount` · `hiddenCaption` — 「下に 4 件あります」、切替ボタンの読み上げ `update_history_hidden_more` · `update_history_toggle_a11y_hidden`）· クロスパッチ（単色の横方向プログレスバー `UpdateProgress.barState` · `BAR_INDETERMINATE` · `BAR_HIDDEN` · 単色 `Views.SolidBar`（`UPDATE_BAR_DP = 8`、0% グラデーション、キャンセル時に非表示）· 直近 3 件のダウンロード履歴 `DownloadHistory`（`update_download_history` · `recordDownloadOutcome` · `DOWNLOAD_HISTORY_LOCK` · `update_dl_history_title` · 専用の[履歴を消去]確認ダイアログで 20 個）· 診断レポートのブロック `DownloadHistory.reportLines` · `Authorization: Bearer ghp_…` の二重伏せを `Bearer ***` に正規化 — PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11）· 深い監査 · テスト `v037Features` · `v037Audit` · `v037ReleaseDocs` · `v037Progress` · `v037Live` · **1112 キー** · PadGuard-0.3.7.apk 737,252 bytes（737.25 KB · 0.74 MB · SHA-256 `36e370200879b84c1a6801957195bcec2f3944205c08375f15146e70fe58ff04`）· 83,257 チェック（`sh tests/run-tests.sh`）· docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48 · `LIVE_LOCATION_037`。v0.3.6 維持: PadGuard-0.3.6.apk · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47。
**v0.3.6** · 確認履歴の折りたたみ — 表示される記録が 3 件以上なら最新 1 件だけを表示し [すべて表示]/[折りたたむ]（`UpdateHistory.collapsible` · `visibleRecords` · `toggleLabel` · `toggleA11y`、状態 `open.update_history` · `AccordionPrefs` ホワイトリストと孤立キー整理、空の履歴画面でもフィルターを保持） · 読み込み前のアプリ別結合プレビュー（`previewMerge` · `AppMergePreview` · `protect_history_import_app_row` 既存 N 件 + 新規 K 件 → M 件、追跡リスト外のアプリは CheckBox のチェックを外し `mergeExcluding` で除外） · クロスパッチ（十進 `UpdateProgress` ダウンロード中 45% · 630 KB / 1.39 MB · `shouldNotifyProgress` 64 KB / 1% スロットル `PROGRESS_MIN_STEP_BYTES` · 不変 `DownloadProgress` スナップショット `updateProgressLine` · キャンセル優先 `update_download_progress`/`update_download_retry_prefix` · `AUTH_HEADER` `{1,}` · `isSymlink` fail-closed — PadCTS v1.3.13 · NextStop v0.1.32 · PadFont v1.3.10） · ユーザー即時指示（アコーディオンヘッダ行全体タップ `chevron.setClickable(false)` · `arrow.setClickable(false)`、はてなマークを丸い ⓘ `op_ic_help` = `op_ic_info` 情報ベクターへ） · 深層監査 · tests `v036Features` · `v036Audit` · `v036ReleaseDocs` · `v036Progress` · **1094キー** · PadGuard-0.3.6.apk 729,060 bytes (729.06 KB · 0.73 MB · SHA-256 `872a45c2170e02d0169ad93dea348cc0575d4365f397f511455306ed6e2adf0c`) · 81,756checks (`sh tests/run-tests.sh`) · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47 · `LIVE_LOCATION_036`. v0.3.5 유지: PadGuard-0.3.5.apk · docs/releases/v0.3.5.md · versionName 0.3.5 · versionCode 46. **v0.3.5** · 確認失敗行の詳細ダイアログ — 失敗した行だけを 48dp のタップ行（`Views.detailRow` · TalkBack `detailA11y`「タップしてエラー理由の詳細を表示」）にし、タップするとトークンを隠した原因の全文（最大 400 字 `MAX_DETAIL_CHARS` · `sanitizeDetail`）・所要 ms・分類（`detailTitle` · `update_detail_title_fail`）・次の行動（`detailMessage`）を 1 画面で表示して [コピー] できる不透明ガラスのダイアログ（19 個目のダイアログ、新規権限・レシーバー 0） · クロスパッチ（ダウンロード再試行 `다시 시도 1/2` 案内 `update_download_retry` + `[다운로드 취소]` `update_download_cancel_btn` — `Thread.interrupt()`、通常ファイル `.part` のみ削除、ワーカー `finally` で `Thread.interrupted()` を初期化、ワーカー開始前のキャンセルを記憶、キャンセル案内 `update_download_canceled` · 保存容量案内 `update_download_space` · `RetryListener` · `onRetry` · `isInterruptError` · `UpdateHistory.maskTokens` 冪等トークンマスク（整形→マスク→切り詰め、`MAX_RAW_CHARS = 8192`）·タイムアウト予算ラベル `update_reason_timeout_budget` · `[진단 공유]` 件名 `update_diag_subject`（PadGuard v0.3.5 診断）·先頭行 `update_diag_header` · `update_filter_state` テンプレート（`diagShareSubject` · `diagShareBody`）·共有先アプリが無いときのフォールバック「共有できるアプリが無いためコピーしました」 `share_no_app_copied` — PadCTS v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29 · PadFont v1.3.9）· 深層監査（トークン露出の遮断 · 8,192 字上限 · 割り込みフラグの実行器汚染 · 開始前キャンセルの喪失）· テスト `v035Features` · `v035Audit` · `v035ReleaseDocs` · `v035Live` · **1076 キー** · 720,868 bytes（720.87 KB · 0.72 MB · SHA-256 `a4593b1f7f37014b1969f16b7c801e02b838a296a0a78e28b49e288614883835`）· 79,486 チェック（`sh tests/run-tests.sh`）。v0.3.4 維持（PadGuard-0.3.4.apk · docs/releases/v0.3.4.md · versionName 0.3.4 · versionCode 45）：確認履歴の所要時間(ms) — 単調クロック（`UpdateHistory.elapsedSince` · `elapsedText` · `update_hist_elapsed`、`UpdateHistory.MAX_ELAPSED_MS = 60000`）で `성공 · 12-29 17:40 · 1,200 ms` のように表示（JSON 整数のみ受け付け、`1.9` は拒否）+ `[진단 복사]`/`[진단 공유]` に `확인 요약:` 行（`historySummary` · `update_diag_summary`）と記録ごとの所要 ms · クロスパッチ（ダウンロード再試行 最大 3 回 `DOWNLOAD_MAX_TRIES = 3` · `downloadRetryPauseMs` 800/1,600 ms · `DOWNLOAD_TOTAL_MS = 180_000` 3 分予算 · `.part` 安全な整理（通常ファイルのみ） · `isSpaceFailure` ENOSPC で即停止 · `short read` 再試行 · 宣言 `Content-Length` 64 MB 事前拒否 · `isRetryableDownloadError` · `openFollowingRedirects` ソケット漏れ修正 · `UpdateCheck` 時計引き算オーバーフロー防止 · `expired` ナノ秒単位の正確判定 — PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28） · 深層監査（Error(OOM) 後の `.part` 整理 · 通常ファイルのみ削除 · JSON 整数 ms 境界） · テスト `v034Features` · `v034Audit` · `v034ReleaseDocs` · **1049 キー** · 712,676 bytes (712.68 KB · 0.71 MB · SHA-256 `50c0e7f95bf02118528b73474250b1c59ca319d9e52101f822b190850fbbef68`) · 77,186 チェック（`sh tests/run-tests.sh`）。v0.3.3 維持（PadGuard-0.3.3.apk · docs/releases/v0.3.3.md · versionName 0.3.3 · versionCode 44）：確認履歴を最大 5 件（`UpdateHistory.MAX_RECORDS = 5`）に拡張し、フィルターチップに件数バッジ（`UpdateHistory.count` · `chipLabel` — 全体 5・成功 3・失敗 2、TalkBack も件数を読み上げ）+ 最近の成功率 1 行（`UpdateHistory.summaryLine` · `update_hist_summary` — 最近 5 件中成功 3 件（60%）） · クロスパッチ（16 秒確認予算 `UpdateCheck` · `TOTAL_MS = 16000` · ホップごとの残り予算 · `hopTimeout` オーバーフロー防止 · `reconcileSha` 不一致拒否 · 厳格な `.sha256` 後続行スキャン · `httpStatus` 単語境界 · HTTP 優先分類 · `isHostOnlyOffline` — SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29） · 深層監査（再読込時の過大な履歴 pref 破棄 · 実行拒否された確認を履歴に記録） · テスト `v033Features` · `v033Audit` · `v033ReleaseDocs` · **1042 キー** · 704,484 bytes (704.48 KB · 0.70 MB · SHA-256 `a7fc41a1cf5ec0c497a3a64a99cbca8b0e9dc9a0776181536f0b784dac9aa365`) · 76,359 チェック (`sh tests/run-tests.sh`). v0.3.2 유지: PadGuard-0.3.2.apk (700,388 bytes · SHA-256 5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23 · 75,544 · 1036) · docs/releases/v0.3.2.md · versionName 0.3.2 · versionCode 43 · アップデート確認履歴の `全体 · 成功 · 失敗` フィルターチップ（`update_hist_filter_all` · `update_hist_filter_success` · `update_hist_filter_failure` · `update_hist_empty_failure` · `UpdateHistory.filter` — 記録 0 件で非表示、消去で全体に戻る、回転で保持）+ 失敗理由ごとの次の手順コールアウト（`update_next_offline` · `update_next_http_403` · `update_next_timeout`）+ ワンタップ [再確認]（`update_hist_retry_btn` · `update_hist_retry_a11y`） · クロスパッチ（`sha256Digest` 厳格検証 · `MAX_JSON_DEPTH = 64` · `startCheck` prefs `RuntimeException` ガード · `canonicalReleaseTag` · `UPDATE_CHECK.complete()` 正規 v<バージョン> タグ） · 深い監査（失敗後に古い「最新です」を出さない、過大な履歴 pref を破棄、壊れたタグを無視） · テスト `v032Features` · `v032Audit` · `v032ReleaseDocs` · **1036 キー** · 700,388 bytes（700.39 KB · 0.70 MB · SHA-256 `5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23`） · 75,544 チェック（`sh tests/run-tests.sh`）。v0.3.1 維持: PadGuard-0.3.1.apk（696,292 bytes · SHA-256 d16197b405ae7c7bf618927413fef778fc539d1935599bbd8a94763661764fa4 · 73,938 チェック · 1016 キー） · docs/releases/v0.3.1.md · versionName 0.3.1 · versionCode 42 · `v031Features` · `v031Audit` · `v031ReleaseDocs` · `UpdateHistory` · `update_history_title` · `update_history_clear_btn` · `update_diag_copy_btn` · `update_diag_share_btn` · `update_reason_http_403` · `protect_history_range` · `maxScore` · `minScore` · `update_check_history` · `MAX_AT_MS` · `getAll()` · `recordUpdateCheckOutcome`. v0.3.0 維持: PadGuard-0.3.0.apk（684,004 bytes · SHA-256 e8cddef2772036f47eea6a8f3a51d9870a7befd9b5e41dfc1719a7aefa694d1a · 71,584 チェック · 986 キー）· docs/releases/v0.3.0.md · versionName 0.3.0 · versionCode 41 · `v030Features` · `v030Audit` · `ScoreHistory.withinDays` · `notify_trend_caption` · `notify_trend_7` · `ScoreSparklineView` · `HEIGHT_DP = 24` · `update_install_summary` · `update_signer_match` · `update_sha_ok_caption` · `update_sha_apk` · `update_notes_version` · `releaseDownloadPath` · `isAllowedReleasesApiPath` · `shortSha`. v0.2.9 維持: `ScoreHistory.importJson` · `ScoreHistory.merge` · `protect_history_import_btn` · `REQ_HISTORY_IMPORT` · `ScoreTrend` · `ScoreTrendView` · `protect_history_graph_desc` · `notify_reserved_installed_line` · `newlyInstalledReserved` · `DOWNLOAD_URL_MAX` · `v029Features` · `v029Audit` · 952。既存機能を維持: `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit · TrackerBackup.selectedPackages · notify_reserved_chip · ScoreHistory.exportJson · removeApp · protect_history_clear_app · notesCollapsible · notesFull · shortFingerprint · releasePageUrl · update_signer_fingerprint · downloadBytes · MAX_REDIRECT_HOPS · isAllowedReleasePageUrl · v028Features · v028Audit · 931.

**v0.2.2** · 通知の比較と Doze 終了確認を深く監査し、32 KB の設定値境界（`MAX_ENCODED_CHARS`）・破損状態のデコード・時計の巻き戻しを修正しました。共有要約（`AlertCompare.shareSummary`）は改行・Unicode 空白・大文字小文字・接頭辞付きの秘密キーも隠します。ADB カードにはコピーのみの **ColorOS の隠れたプッシュ遮断チェック** ブロック（`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`）を追加：ColorOS のスリープ待機の最適化（`deepsleep_switch_state`）と、停止したアプリの `cmd package unstop` です。Doze テスト（`DozeTest`）の終了確認はそのままです。テスト：`AlertCompareTest`（`v022Audit` · `v022Features`）を `run-tests.sh` で実行。

> OPD2515 · ColorOS 17 の実機検証はまだです。 今回のビルド環境にはアクセラレーション付きエミュレータ（KVM）も接続タブレットもなく、実 UI・タイル表示・実際の `su`/ADB 切替を確認できていません。

## インストールと使い方

<div align="left">

1. [最新リリース](https://github.com/WaraGe/PadGuard/releases/latest) から `PadGuard-0.3.5.apk` をダウンロードしてインストール（`.sha256` で検証可）。
2. アプリを開き **[ガード · タイル]** で方法を選びます。
   - **ADB 権限（root 不要・一度だけ）**
     ```bash
     adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS
     ```
     または一時 root（Shark-en v2.6.1 + KernelSU v3.3.1）が有効なら、KernelSU で PadGuard の `su` リクエストを許可します。
   - **ADB で直接切り替え**（アプリ権限不要）
     ```bash
     # 解除
     adb shell settings put global settings_enable_monitor_phantom_procs 0
     # 制限
     adb shell settings put global settings_enable_monitor_phantom_procs 1
     ```
     > ADB モードではこの値だけを変えます。dumpsys の max_phantom_processes=32 はそのままのことがあるので、`adb shell settings get global settings_enable_monitor_phantom_procs`（0=解除）で確認し、dumpsys は引用符付きの `adb shell "dumpsys activity settings | grep max_phantom_processes"`（Windows は `| findstr max_phantom_processes` も可）で確認してください。
3. **クイック設定タイル追加**：通知パネルを下ろし編集（鉛筆）→ **PadGuard 子プロセス制限** タイルを長押しして上へドラッグ。パネルから直接切り替えられます。
4. **[通知チェック]** でアプリを検索して追加し、**[バッテリー設定] · [自動起動] · [通知設定]** で各画面を開いて許可します。

</div>

> 一時 root は完全再起動で解除されます。PadGuard は `su` があるときだけ root 経路を使い、なければ ADB 権限経路または案内で動作します。

| タイル表示 | 意味 |
|---|---|
| **制限解除済み**（アクティブ） | `settings_enable_monitor_phantom_procs = 0` または `max_phantom_processes` が無制限 |
| **制限オン**（非アクティブ） | Android 既定値（1 アプリ 32 子プロセス）が有効 |
| **権限が必要**（利用不可） | PadGuard がまだ ADB 権限も Root も持っていない状態 |

## 権限（ちょうど 3 つ）

| 権限 | 用途 |
|---|---|
| `INTERNET` | アプリ内アップデートの確認・ダウンロード（公式 GitHub Releases のみ） |
| `REQUEST_INSTALL_PACKAGES` | ダウンロードした更新 APK のシステムインストール画面を開く |
| `WRITE_SECURE_SETTINGS` | ADB で一度許可（任意）。root なしで `settings_enable_monitor_phantom_procs` を変えるときだけ使用。許可しなくても一時 root（`su`）で動作 |

<div align="left">

- 他の権限なし：`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`、アクセシビリティ、ストレージ権限はありません。
- Android 11+ のパッケージ可視性により、アプリ一覧は**ランチャーアイコンがあるアプリ**と `<queries>` に列挙したパッケージのみ参照します：`com.kakao.talk`、`com.sampleapp`、`com.google.android.gm`、`dev.warage.padcts`、`dev.warage.nextstop`、`dev.warage.padlink`、`dev.idroid.panel`、および自動起動候補（`com.oplus.battery`、`com.oplus.safecenter`、`com.coloros.safecenter`、`com.oppo.safe`、`com.oneplus.security`、`com.coloros.oppoguardelf`）。

</div>

<details>
<summary>ビルドとテスト</summary>

<div align="left">

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)、Gradle なし
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# デスクトップ JVM テスト（Android 端末不要）
sh tests/run-tests.sh      # ALL TESTS PASSED
```

</div>

<div align="left">

- パッケージ `dev.warage.padguard` · `versionName 0.3.12` · `versionCode 53` · minSdk 28 · targetSdk 35 · 純 Java。
- テストには v0.2.2 の ColorOS プッシュ遮断チェック、監査の回帰、Doze 終了確認（`AlertCompareTest` · `v022Features` · `v022Audit`）も含まれます。

</div>

</details>

## ライセンス

GPL-3.0-only。[LICENSE](LICENSE) と [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) を参照してください。

[以前の README](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.ja.md)

</div>
