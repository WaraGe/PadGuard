# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | 日本語 | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [変更履歴](CHANGELOG.md) · [v0.2.0 リリースノート](docs/releases/v0.2.0.md)

> **`v0.2.0` ワンシート全体 ADB スクリプト · Service Doctor すべて/対応が必要フィルター · Doze 通知テスト · クロスセキュリティ監査** — Service Doctor の下の [全体 ADB スクリプトを表示・コピー] が、検出された `! 手動が必要` 項目の PC ADB 対処コマンド・インストール済み追跡アプリの維持コマンド・読み取り専用の確認コマンドを 1 枚にまとめます（`AdbDoctor.fullScript` · `FullScript` · `showFullAdbScriptDialog` · `adb_full_btn`、CMD/PowerShell/Shell チップ）。7 行チェックには `すべて 7` / `対応が必要 N` チップ（`ServiceDoctor.filterRows` · `attentionCount` · `doctor_filter_attention`）、ADB カードにはディープ Doze 通知テスト（`dozeTestScript` · `dozeForceIdle`）を追加しました。監査では PascalCase 秘密キー（`CAMEL_SECRET_PAIR`）、全角空白が混ざった検索（`searchQuery`）、su なしの同期ヒント（`syncConfirmed`）、大きな数値のバージョン比較（`compareDigitRuns`）を直しました。

## v0.2.0 の変更点

- **ワンシート全体 ADB スクリプト（`AdbDoctor.fullScript` · `FullScript` · `showFullAdbScriptDialog` · `adb_full_btn`）**: Service Doctor チェックリストの下の [全体 ADB スクリプトを表示・コピー] ボタンが不透明ダイアログを開き、検出された `! 手動が必要` 項目の PC ADB 対処コマンド（権限 grant・バッテリー `dumpsys deviceidle whitelist +…`・`cmd appops set … RUN_ANY_IN_BACKGROUND allow`・`am set-standby-bucket … active`）、インストール済み追跡アプリごとの 3 行維持コマンド（`BatteryWhitelist.keepAliveScript`）、最後の 4 行の読み取り専用確認コマンド（`AdbDoctor.checkScript`）を 1 枚にまとめ [すべてコピー] します。確認済みの行（監視スイッチ 1 を含む）はトグルを足さないので、貼り付けるだけで制限が外れることはありません。OEM など ADB で変えられない手動項目は個数だけ案内します。CMD/PowerShell/Shell チップはパイプの行だけを `findstr`/`Select-String`/端末 `grep` に変えます。PadGuard は実行しません。
- **Service Doctor `すべて` / `対応が必要` フィルターチップ（`ServiceDoctor.filterRows` · `attentionCount` · `doctor_filter_attention` · `setDoctorFilter`）**: 凡例の下の 2 つのチップが `✓ 確認済み` 以外の項目（手動が必要 + 未確認）だけを同じ順で絞り込み、TalkBack の `, 選択済み` 状態と回転時の保持を保ちます。
- **独自発掘 — Doze 通知テスト（`dozeTestScript` · `dozeForceIdle` · `dozeDeepState` · `dozeUnforce`）**: `web_search` 1 回の試行は利用クレジット切れで送信されなかったため、既に整理しておいた Brevent・App Ops・DKMA Monster のディープ Doze 確認手順から着想しました。ADB / ROOT カードに `force-idle`・`get deep`・`unforce` の 3 行と [Doze 移行コマンドをコピー]/[Doze 解除コマンドをコピー] ボタンを置きます（全体スクリプトには入れません）。
- **クロスセキュリティ・パーサー監査（4 件）**: ① `Diagnostic.CAMEL_SECRET_PAIR` が `AccessToken`・`ClientSecret` のような大文字始まりのキーも隠す ② `TrackerApps.searchQuery` が全角空白の混ざった検索語（`"kakao\u3000"`）を折りたたみ、一致判定と引用文を同じに ③ `ServiceDoctor.actionHint` の su なし同步ヒントを `syncConfirmed` で `checks()` と一致 ④ `AppUpdater.compareVersions` が `compareDigitRuns` で任意長の数値パートを正確に比較（飽和を除去）し、`bad release tag` エラーを 1 行に折る。
- **検証**: `sh tests/run-tests.sh` ALL TESTS PASSED — 51,010 チェック（683 キー · `v020Features` · `v020Audit`）。リリースノート: [docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)

## v0.1.19 の変更点

- **「まずやること」ワンタップ対処ガイド + 項目ごとのクイックコピー（`ServiceDoctor.actionHint` · `hintActionable` · `doctor_hint_title` · `doctor_row_copy_btn` · `doctor_hint_copy_btn`）**：「まずやること」行や点検行をタップすると、その項目の正確な ADB/OS 対処方法（権限付与・監視スイッチ・同期・バッテリー・メーカー 3 ステップ・バックグラウンドのアプリアップ/待機バケット）を不透明ダイアログに表示し、固定された[対処方法をコピー]ボタンを付けます。対処が必要な行にはテキスト列内に「コマンドをコピー」リンクが付き、PadGuard はコマンドを実行しません。
- **診断要約に最終確認とまずやること（`ServiceDoctor.summaryReport`）**：[診断要約をコピー]に端末環境に加えてカードと同じ`最終確認 · 12-27 17:05`・再確認の案内・`まずやること · <タイトル>`が入り、各行は折りたたみと秘密マスクを通し、生の `adb shell` コマンドは入れません。
- **記録消去の確認（`hist_clear_body_count`）**：状態変化の記録を消す確認画面に、消す件数も表示します。
- **独自ベンチマーク発掘 — 追跡アプリの維持コマンド（`BatteryWhitelist.keepAliveScript` · `buildKeepAliveSection`）**：Monik・DKMA Monster の「Allow」手順をヒントに、通知タブでインストール済みの追跡アプリごとにアプリアップ allow・待機バケット active・Doze ホワイトリストの 3 行をコピー専用で作ります。
- **クロスセキュリティ・パーサー監査（5 件）**：① 下線・ハイフンの後続断片や配列・camelCase の秘密キーをマスク（`CAMEL_SECRET_PAIR`）② マスクが改行をまたいで次の行を吸い込まないよう空白/タブのみに制限 ③ 空のバージョンタグ（`"v"`/`"V"`）を拒否（`normalizeVersion` → `bad release tag`）④ `OemGuide.cleanRelease` は 12 字に切る前にトークン全体を検証 ⑤ Unicode 空白だけの検索語は空の検索として扱う（`TrackerApps.searchQuery`）。
- **検証**：`sh tests/run-tests.sh` ALL TESTS PASSED — 51,010 チェック（683 キー · `v020Features` · `v020Audit`）。リリースノート: [docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)
## v0.1.18 の変更点

- **端末環境の一行表示（`OemGuide.deviceLine` · `doctor_summary_device`）**：Service Doctor・メーカーガイドのカードと診断要約に `OPPO · ColorOS · Android 15 (API 35)` を 1 行で表示します。OEM 名・`Build.VERSION.RELEASE`・`Build.VERSION.SDK_INT` だけを使い、シリアル番号・IMEI・アカウント・Android ID は読みません。リリース値は一行に畳み、数字を含む短いバージョン表記（12 文字まで）だけを表示し、欠けた部分は省きます。
- **最後の [再確認] 時刻・24 時間で「再確認をおすすめ」（`ServiceDoctor.lastCheckLine` · `recheckNotice` · `doctor_last_check` · `doctor_stale_after`）**：[再確認] の読み取りが成功したときだけ `doctor_last_check_ms` に保存し `最終確認 · 12-27 17:05` と表示、壊れた未来時刻は `BackupStamp.MAX_AT_MS` にクランプします。未確認または 24 時間経過時は灰色の補助キャプション「再確認をおすすめします」だけを添えます（警告ポップアップなし）。
- **独自ベンチマーク発掘 — 「まずやること」（`ServiceDoctor.nextStep` · `doctor_next_step`）**：Shizuku+・DKMA Monster の案内ウィザードをヒントに、チェックリスト順で最初の `! 手動が必要`（なければ最初の `? 未確認`）の行を `まずやること · <タイトル>` 1 行で示します。
- **クロス監査の修正（4 件）**：① `AppUpdater` JSON の型を厳格化 — 文字列でない `tag_name`・`name`・`body`・`html_url`・アセット項目、真偽値でない `prerelease`・`draft`（`"true"`・`1`）、配列でない `assets` を拒否（`strictBoolean`）② `1e999` などの非有限数は `number out of range` で拒否 ③ 検索語の改行・制御文字・U+2028・孤立サロゲートで 0 件のお知らせが崩れる問題 → `TrackerApps.quoteQuery` で畳んで引用 ④ 壊れた `boot_count`（-5）が `GuardHistory.knownOf` → `decodeKnown` の往復で null になり変化検出が初期化される問題。
- **検証**：`sh tests/run-tests.sh` ALL TESTS PASSED — 51,010 チェック（683 キー · `v020Features` · `v020Audit`）。リリースノート: [docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)

## できること

### 1) 子プロセス制限 — クイック設定タイル＋ワンタップ切替

iDroid のように数百の子プロセスを生むアプリを使うときだけ Android の 32 個上限を解除し、普段はまた戻す——**クイック設定タイル**からそのまま切り替えます。

| タイル表示 | 意味 |
|---|---|
| **制限解除済み**（アクティブ） | `settings_enable_monitor_phantom_procs = 0` または `max_phantom_processes` が無制限 |
| **制限オン**（非アクティブ） | Android 既定値（1 アプリ 32 子プロセス）が有効 |
| **権限が必要**（利用不可） | PadGuard がまだ ADB 権限も Root も持っていない状態 |

- **読み取る値（正直に）**
  - `Settings.Global` `settings_enable_monitor_phantom_procs` — 開発者オプション「子プロセスの制限を無効にする」が書くキーそのもの（Android 12L+）。`0` = 解除、`1` または未設定 = 制限。
  - `DeviceConfig` `activity_manager max_phantom_processes` — AOSP 既定 32、無制限は `2147483647`。一部の中国 ROM では上の設定が `null` で、この値だけを使います。読み書きには shell（ADB）または `su` が必要です。
  - どちらかが解除なら「制限解除済み」。読めない値は推測せず「要確認」と表示します。
- **切り替え方法（3 段階・嘘なし）**
  1. **`WRITE_SECURE_SETTINGS` がある場合** → `Settings.Global.putInt()` で書き込み、**読み直して検証**。root 不要。
  2. **なくて `su`（一時 root）が使える場合** → `settings put global settings_enable_monitor_phantom_procs <0|1>` と `device_config put/delete activity_manager max_phantom_processes` を 8 秒タイムアウトで実行し、読み直して検証。拒否・タイムアウト・起動失敗をそれぞれ別の案内にします。
  3. **どちらもない場合** → 何も変えず「権限が必要（ADB または Root）」と**ワンタップコピーの ADB コマンド**を表示。タイルを押すとアプリ内の同じ案内が開きます。
- **[ガード · タイル]** タブでも同じ状態・同じ切替ができ、変更後は `TileService.requestListeningState()` でタイルをすぐ再読込します。
- `su` は常にバックグラウンドスレッドで実行し、UI スレッドを止めません。

### 2) 中国版 ROM「通知を切らさない」ワンタップ点検

守りたいアプリだけを集め（インストール済みの既定おすすめ：KakaoTalk `com.kakao.talk`、Baemin `com.sampleapp`、Gmail `com.google.android.gm`、PadCTS `dev.warage.padcts`、NextStop `dev.warage.nextstop`、PadLink `dev.warage.padlink`、iDroid パネル `dev.idroid.panel`）、アプリ名・パッケージで**検索して任意のインストール済みアプリを追加**できます。

| 項目 | PadGuard が実際にすること |
|---|---|
| バッテリー最適化の除外 | `PowerManager.isIgnoringBatteryOptimizations(pkg)` — **実際の値**（除外済み / 制限あり） |
| 通知状態 | `AppOpsManager.checkOpNoThrow("android:post_notification")` — 許可 / ブロック / **要確認**（読めないとき） |
| バッテリー設定 | `IGNORE_BATTERY_OPTIMIZATION_SETTINGS` の一覧を開く。失敗時はアプリ情報 |
| 自動起動 | ColorOS/OPlus の内部画面候補 10 個を新しいパッケージから順に試す。全滅時はトースト付きでアプリ情報へ |
| 通知設定 | `APP_NOTIFICATION_SETTINGS`（パッケージ・UID extras）。失敗時はアプリ情報 |
| アプリ情報 | `APPLICATION_DETAILS_SETTINGS`（`package:` URI） |
| 最近アプリのロック | 読み取れない → **手動確認のヒント**のみ |
| クイック凍結（`com.oplus.athena`） | su があるとき `pm list packages -d/-e` を読み取り専用で確認 → **有効 / 無効 / 未確認**（コマンドは手動コピー） |

- **でっち上げません。** ColorOS の自動起動・最近アプリのロックの状態は一般アプリから読めないため、「ショートカット / 手動確認」とだけ表示します。クイック凍結は su があるときパッケージ一覧を読める範囲だけ有効／無効を表示します。
- **クイック凍結の状態（読み取り専用）**: `COLOROS TIPS` カードが su があるときだけ `pm list packages -d/-e com.oplus.athena` を読み、**有効 / 無効 / 未確認** を表示します。状態を自動で変えることはなく、オフ／戻しコマンドはコピーボタンのままです。
- ColorOS の**最近アプリのロック（鍵）**手順と**クイック凍結（`com.oplus.athena`）**のオフ／戻しコマンドをコピー用に用意しています。PadGuard はこれらのコマンドを**自動で実行しません**。

### 3) PadFont / PadCTS と同じアプリ枠

- **背景**：純粋なニュートラル単色のみ — ライト `#F5F6F8`、ダーク `#0E1014`（色付きグラデーション・光のオーブなし）。
- **下部ドック**：3 タブの Liquid Glass カプセル — **ガード · タイル** / **通知チェック** / **設定 · ガイド**。
- **透明度スライダー 2 本を分離**：下部バー（`dock_glass_pct`、既定 35%）とカード（`card_glass_pct`、既定 20%）、100% で本当にクリアなガラス。**すべてのダイアログ／ポップアップはスライダーに関係なく不透明固定（`DIALOG_PERCENT = 0`）**。
- **テーマ**：自動（システム） / ライト / ダーク。
- **アプリアイコン 5 種類**（`activity-alias` 切替、アプリ内上部ロゴも即反映）：
  1. **クラシックガード** — 濃色タイル＋白い盾の輪郭＋青い稲妻
  2. **モノダーク** — 黒タイル＋白い盾＋トグル
  3. **ミニマルホワイト** — 明るいタイル＋濃い盾の輪郭＋青いトグル
  4. **クイックタイル** — 青タイル＋白いトグルスイッチ
  5. **通知ガード** — アンバータイル＋白いベル＋小さな盾バッジ
- **アプリ内アップデート**：起動時ポップアップ ON/OFF、毎日自動確認、手動確認、`WaraGe/PadGuard` GitHub Releases の APK + `.sha256` の SHA-256 検証、API 403 レート制限時は `github.com/…/releases/latest` の 302 リダイレクトへフォールバック、インストール前の署名・バージョン互換チェック。
- **6 言語**：한국어 · English · 中文 · 日本語 · Русский · ไทย（その他は英語）。
- **明確なセクション分け**：タブごとに役割を分け、カードごとに固有のセクション見出し（`PHANTOM PROCESS`、`ONE-TAP`、`ADB / ROOT`、`QUICK SETTINGS`、`NOTIFICATION GUARD`、`ADD APP`、`COLOROS TIPS`、`THEME`、`LIQUID GLASS · DOCK / CARD`、`LANGUAGE`、`APP ICON`、`UPDATE`、`GUIDE`）。ボタンは 38dp のコンパクトなピル（34〜40dp）、行のタッチ領域は 48dp 以上。

## インストールと使い方

1. [最新リリース](https://github.com/WaraGe/PadGuard/releases/latest) から `PadGuard-0.2.0.apk` をダウンロードしてインストール（`.sha256` で検証可）。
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

> 一時 root は完全再起動で解除されます。PadGuard は `su` があるときだけ root 経路を使い、なければ ADB 権限経路または案内で動作します。

## 権限（ちょうど 3 つ）

| 権限 | 用途 |
|---|---|
| `INTERNET` | アプリ内アップデートの確認・ダウンロード（公式 GitHub Releases のみ） |
| `REQUEST_INSTALL_PACKAGES` | ダウンロードした更新 APK のシステムインストール画面を開く |
| `WRITE_SECURE_SETTINGS` | ADB で一度許可（任意）。root なしで `settings_enable_monitor_phantom_procs` を変えるときだけ使用。許可しなくても一時 root（`su`）で動作 |

- 他の権限なし：`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`、アクセシビリティ、ストレージ権限はありません。
- Android 11+ のパッケージ可視性により、アプリ一覧は**ランチャーアイコンがあるアプリ**と `<queries>` に列挙したパッケージのみ参照します：`com.kakao.talk`、`com.sampleapp`、`com.google.android.gm`、`dev.warage.padcts`、`dev.warage.nextstop`、`dev.warage.padlink`、`dev.idroid.panel`、および自動起動候補（`com.oplus.battery`、`com.oplus.safecenter`、`com.coloros.safecenter`、`com.oppo.safe`、`com.oneplus.security`、`com.coloros.oppoguardelf`）。

## 正直な限界（未検証）

- **OPD2515 · ColorOS 17 の実機検証はまだです。** 今回のビルド環境にはアクセラレーション付きエミュレータ（KVM）も接続タブレットもなく、実 UI・タイル表示・実際の `su`/ADB 切替を確認できていません。
- ColorOS 17 の**クイック設定タイル描画**（ラベル／サブタイトル／アクティブ状態）とタイルからの `su` 切替は実機確認が残ります。
- **ColorOS 自動起動画面の候補**は PadCTS v1.2 と同じパターンです。OPD2515 で実際に開く候補は実機確認が必要です（開けなければアプリ情報へフォールバック）。
- 自動起動・最近アプリのロックの**状態は読み取れません**（ショートカット／手動確認のみ）。クイック凍結は su があるときだけ `pm list packages` で無効かどうかを読みます。
- 通知状態は `post_notification` app-op で読み、読めないモードは「要確認」と表示します。
- ColorOS 17 での `pm list packages -d/-e com.oplus.athena` の実際の出力、パネルを開いたときのタイルの su 再プローブ（`refreshFromSuIfStale`）、360dp 狭いウィンドウの 2 行アイコン名・新しいフィルター／バックアップ UI、壊れた APK と `REQUEST_INSTALL_PACKAGES` 往復の実機動作はまだ確認前です。
- `boot_count` が ColorOS 17 で再起動ごとに増えるか、`device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests` の実際の出力と `set_sync_disabled_for_tests persistent` の再起動後の維持、`adb shell "dumpsys activity settings | grep max_phantom_processes"` の ColorOS 17 での出力形式、[すべて再確認] のスピナーと `onResume` の挙動、タイル `onTileAdded`・ダブルタップゲート、自動テーマ切替中の recreate 遅延は実機確認が残っています。

- v0.0.5 も実機では未検証です：ColorOS 17 が `adb shell dumpsys deviceidle whitelist +<pkg>` の項目を再起動・アプリ更新後に保つか、実際の DeviceConfig 上書きに対する ADB 専用/su トグルの判定検証、`CACHE_EPOCH` のタイルプローブ対タップ競合、360dp での新しいホワイトリスト欄・詳細バックアップ理由の表示。
- v0.0.6 も実機では未検証です：元に戻す (-) コマンドが ColorOS 17 の Doze ホワイトリストから実際に項目を外すか、大きな 200 HTML フォールバック / `readHtmlTag` が実際のプロキシで動くか、新しい 3:1 の非テキスト色が実機ディスプレイで見分けられるか、360 dp での切替ボタンと説明文の折り返し。
- v0.0.7 も実機では未検証です：韓国語/日本語 IME の変換中の検索フィルター更新とキーボード維持、200 件リストのスクロール・入力の体感、360dp でのバッジの折り返し、`presentDialog` の置き換えと `onDestroy` の後始末、タイル解除後に遅れて届くコールバックと負の root プローブの `setRootStateIfEpoch` 競合、Unicode 区切り文字（`U+3000`・`、` など）のクリップボード復元。
- v0.0.9 も実機では未検証です：ColorOS 17 での SAF ファイル選択画面と既定ファイル名、選んだドキュメント Uri の書き込み・読み込み、ファイル選択中の回転・復帰、360dp での新しいファイルボタン 2 つと「たった今確認」キャプションの折り返し、4 MB 上限ファイルの体感。
- v0.1.0 も実機では未検証です：設定タブの PadGuard 情報カード（バージョン pill・権限チップ 3 つと 360dp の折り返し・Athena 読み取り専用 pill）、バックアップファイル書き出し後の「バックアップを保存 · 追跡アプリ N 件」スナックとキャプション（再生成後も保持）、昼夜切り替え中の開いたダイアログの背景・文字・ボタン色の即時変更、実際の GitHub リリース HTML でのコメント・引用符属性の処理。
- v0.2.0 も実機では未確認です：OPD2515・ColorOS 17 で全体 ADB スクリプトのダイアログ（チップ切替時の再表示・スクロール・横向き・コピーボタン）、360dp の `すべて`/`対応が必要` チップの折り返しと絞り込み、Doze テスト 3 行の実際の `get deep` 出力、貼り付けた全体スクリプトの実行結果は実機での確認が必要です。
- v0.1.19 も実機では未確認です：OPD2515・ColorOS 17 で「まずやること」行・点検行から開く対処方法ダイアログ（折り返し・コピーボタン・横画面）、行の「コマンドをコピー」リンク位置、診断要約の最終確認・まずやること行、通知タブ維持コマンドブロックの実際の ADB 結果、記録消去確認の件数表示は実機確認が必要です。
- v0.1.18 も実機では未確認です：OPD2515・ColorOS 17 での端末環境 1 行の表示（`Build.VERSION.RELEASE` の値と 360dp 折り返し）、[再確認] 後の `doctor_last_check_ms` 保存と再起動後の保持・24 時間後の「再確認をおすすめします」表示、「まずやること」行の更新、0 件原因文での検索語の改行処理、厳格化した更新 JSON パーサの実際の GitHub 応答の扱いは実機確認が必要です。
- v0.1.17 も実機では未確認です：OPD2515・ColorOS 17 での 0 件ブロックの [フィルター・検索をリセット] 動作と 360dp 折り返し（ロシア語・タイ語）、復元確認ダイアログの差分折り返しと実際の追加・上書き結果との一致、ADB 読み取り出力と正常値基準の照合、Service Doctor 診断要約の単一 v タイトルとバックグラウンド行の app-op 文言。
- v0.1.16 も実機では未確認です：OPD2515・ColorOS 17 での [診断要約をコピー] のクリップボード内容と共有レポート、CMD/PowerShell/Shell チップごとの `dumpsys deviceidle whitelist`・`am get-standby-bucket`・`cmd appops get` 出力、復旧コマンドを手動実行した結果、360dp でのロシア語・タイ語の新文の折り返しとタブレット横画面 420dp の動作行。
- v0.1.15 も実機では未確認です：OPD2515・ColorOS 17 での Service Doctor 7 項目の実際の値（`RUN_ANY_IN_BACKGROUND` app-op・アプリのスタンバイ バケット・バッテリー最適化の除外）、ColorOS の自動起動・バッテリー・アプリ情報の候補画面が実際に開くかとアプリ情報フォールバックのトースト、360dp でのロシア語・タイ語の doctor 行と OEM 本文の折り返し、`?` 用語ダイアログと更新直後の一度だけの新機能バッジ。
- v0.1.14 も実機では未確認です：OPD2515・ColorOS 17 で再起動や Play 開発者サービス同期が実際に監視スイッチを 1 に戻したときの警告バッジ・再適用・コマンドコピー、他のタブからの `onResume` 時の監視スイッチ比較、クイック設定タイルの履歴記録、360dp でのロシア語・タイ語バッジの省略と履歴カードの折り返し、`CMD`/`PowerShell`/`Shell` チップでコピーしたコマンドが実際のターミナルで動くか。
- v0.1.13 も実機では未確認です：OPD2515・ColorOS 17 での 360dp 設定 5 グループ見出しの 2 行折り返し（ロシア語・タイ語）、420dp の横並び操作行、アプリを開いたままシステム文字サイズを変更したときの即時再適用（`refitTextSizes`）、0.85–1.15× 上限の実際の感覚、更新ポップアップの画面別要約上限。
- v0.1.10 も実機では未確認です：OPD2515 の横画面で更新ポップアップのタイトル・バージョン行・リリースノートが表示されスクロールできるか、ポップアップを開いたまま回転したときの幅（90%・最大 520dp）と高さ予算の再計算、残り 4 つのダイアログの横画面表示。
- v0.1.9 も実機では未確認です：ADB 権限だけの OPD2515 で [制限を解除] 後の `settings_enable_monitor_phantom_procs=0` 表示と `guard_note_max32` の文言、Windows CMD での引用符付き dumpsys コマンドと `findstr` 代替、360dp 端末・横向き・タブレットでの 5 ダイアログのスクロールと下部ボタン表示（特に更新ノートが長い場合）、ダイアログを開いたまま回転したときの幅再計算。
- v0.1.8 も実機では未確認です：TalkBack が有効なフィルター/並び替えチップを「…、選択済み」と読むか（実際の発話）、`cache/updates` のリンク/ハードリンクの入れ替えを `apkFileIntact`/`UpdateFileProvider.openFile`/`downloadToFile` が拒否・整理するか、タグ名に `=` や引用符を含む壊れたタグの後の canonical リンク、壊れた `backup_last_ms` の 2100-01-01 制限。
- v0.1.7 も実機では未確認です：件数が同じすり替えの後にキャプションが「変更あり — 再バックアップ」に変わるか、v0.1.6 から上げた端末の指紋なしスタンプが件数ルールで動くか、タイルの「制限オン」直後にパネルを閉じても静かな再読み取り1回で `RESTRICTED` になるか、実際の GitHub HTML での数値文字参照属性のデコード。
- v0.1.6 も実機では未確認です: バックアップ表示末尾の「今と同じ」/「変更あり — 再バックアップ」の 360dp 折り返しと追跡アプリ追加・削除直後の切り替わり、読み込み中のタイルタップや回転中のトグルでの epoch 自己修復の再読み込み、実際の GitHub ページの属性値 `<!--`・bogus 宣言後の canonical リンク。
- v0.1.5 も実機では未検証です：バックアップ欄の「最後の JSON バックアップ」表示の 360dp 折り返しと再起動後の保持、クイック設定パネルを閉じた後の `onWindowFocusChanged` による静かな再読み込みとタブ切替時の更新、実際の GitHub ページで引用符の混じった属性の `attrStep` 処理と `NOFOLLOW_LINKS` の拒否、Android の `su` での割り込み復旧。
- v0.1.4 も実機では未検証です：原因別要約キャプションの 360dp での折り返し、回転直後の Guard 状態保持と回転中のバックアップ結果 1 回表示、ストレージが止まったときの `backup_file_stalled` トースト。
- v0.1.3 も実機では未検証です：コピーボタンが `✓ 복사됨` に変わり 1.8 秒後に戻る動き、実際のクリップボード失敗時の `copy_failed_toast`、`cache/updates` がシンボリックリンクのときのダウンロード・インストール・整理の拒否、6 時間を超えた孤立 `.part` の実整理、Android 13+ のシステムクリップボード表示との重なり。
- v0.1.2 も実機では未検証です：Guard 状態カードの最終確認キャプション（表示・回転保持・6 言語 360dp 折り返し）、su 切り替え中にパネルを閉じて開き直したとき `redrawAfterChange` が新しいインスタンスのラベル/サブタイトルを更新するか、止まったストリーム・内部 BOM ファイル・実際の GitHub ページの `--!>` コメント。
- v0.1.1 も実機では未検証です：Guard のワンライン点検バッジ（2 つのボタンが権限ダイアログ / 再確認を開くこと、6 言語すべての 360dp 折り返し）、実 GitHub リリースページ（プロキシ 200 HTML）での空コメント/CDATA/DOCTYPE サブセット処理、型の食い違った設定ファイルでも起動が落ちないこと。

## ビルドとテスト

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)、Gradle なし
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# デスクトップ JVM テスト（Android 端末不要）
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- パッケージ `dev.warage.padguard` · `versionName 0.2.0` · `versionCode 30` · minSdk 28 · targetSdk 35 · 純 Java。
- テスト：`PhantomProcessTest`（状態解析・判定・コマンド生成・タイムアウト/拒否処理・タイル対応・同期モード・起動スタンプ/`boot_count`・SDK 別確認コマンド・`partialLiftOnly`・タイルゲート・Athena 読み取り専用解析・`cacheFresh`・タイル再プローブ・dumpsys 非数値スキップ・トグル判定・`CACHE_EPOCH`）· `TrackerTest`（追跡アプリ CRUD・シリアライズ・ColorOS インテント候補フォールバック・`attentionFirst` の並びと削除インデックス対応・要確認ルール・`TrackerBackup` JSON バックアップ/復元（schema/exportedAt・BOM・理由）、`BatteryWhitelist` ADB 一括コマンド）· `LangTest`（6 言語 683 キーの整合性・プレースホルダー一致・ソースキー存在）· `UiModelTest`（タブ・セクション分離・`DIALOG_PERCENT=0`・中性背景・ライト/ダークのコントラスト・`dock_glass_pct 0/35/100` と `card_glass_pct 0/20/100` のコントラスト・5 アイコン一致・38dp コンパクトボタンと 48dp の行・10 ダイアログ不透明・7 README リンク一致・360/800dp レイアウト予算・`DeferredRecreate` 状態機械）· `AppUpdaterTest`（403→302 フォールバック・SHA-256・マニフェスト権限 3 つ・壊れた APK `InstallCheck.CORRUPT`・`upToDateVersion`・pending 往復順序・HTML 200 フォールバック `tagFromHtml`・タグ検証）· `SliderTouchTest`（タッチ状態機械・6dp トラック）· `RootRunnerTest`（実 `sh` タイムアウト・孫プロセスのパイプ・stdin クローズ・20 MB stderr 氾濫）— 合計 **51,010 チェック**。
- 署名：APK Signature Scheme **v3-only** 専用キー（`/workspace/padguard-keystore`、非公開）。

## ファイル

- `docs/releases/v0.2.0.md` — リリースノート（サイズ・ハッシュ・証明書指紋・検証）
- `CHANGELOG.md` — バージョン履歴
- `docs/icon.png` — 既定アイコンのプレビュー

## ライセンス

GPL-3.0-only。[LICENSE](LICENSE) と [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) を参照してください。
