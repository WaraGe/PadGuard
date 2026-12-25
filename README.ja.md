# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | 日本語 | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [変更履歴](CHANGELOG.md) · [v0.0.3 リリースノート](docs/releases/v0.0.3.md)

> **`v0.0.3` 精密監査（インデックス）** — Android 15/16・ColorOS 15–17 ベンチマークから選んだ**低リスクの改善 2 つ**と精密監査で見つけた**不具合修正**です。① 端末の Android バージョンに合わせた**現在値確認の ADB コマンド**（`get_sync_disabled_for_tests` と `is_sync_disabled_for_tests`、`dumpsys activity settings` で実際に適用中の値も確認）、② 通知チェックの **[すべて再確認]** ボタンとスピナー、不要な su プローブの削減。`boot_count` による起動判定、ADB 経路で残っていた DeviceConfig 同期ブロック、診断集計・共有フォールバック、`attentionFirst` の重複保持を直しました。

## v0.0.3 の変更点

- **Android バージョン対応の確認コマンド**: [ADB / ROOT] カードに、端末の SDK に合わせた確認コマンド 4 行（`settings get`、`device_config get`、Android 13+ は `get_sync_disabled_for_tests`／Android 12 は `is_sync_disabled_for_tests`、`dumpsys activity settings | grep max_phantom_processes`）のコピーボタンを追加しました。最後の `dumpsys` 行は `device_config` が `null` を返す ROM でも実際に適用中の `max_phantom_processes` を示します。su の同期読み取りも Android 12 では真偽値コマンドだけを使います。
- **通知チェック [すべて再確認] + スピナー**: 通知チェックタブのヘッダーボタンと進行スピナー（`確認中…`）。アプリカタログの更新はワーカースレッドで行い、戻ったあとに最新のバッテリー・通知状態で再描画します。`onResume` は通知チェックタブから su プローブを起動しません。
- **正直な部分解除の案内**: `settings_enable_monitor_phantom_procs = 1` のまま DeviceConfig の上限だけを上げた状態では、「32 個超えの制限だけが解除され、過剰な CPU 使用による終了チェックはバックグラウンドのアプリに対して有効のまま」という注記を表示します。
- **修正**: 起動直後の `0`／起動初期に記録した `elapsedRealtime` スタンプが再起動後も同じ起動と誤判定される問題 → `Settings.Global` の `boot_count` で判定（`0` スタンプは時計が 0 のときだけ信頼）、ADB 権限経路で制限を戻すときに PadGuard が遮断した DeviceConfig 同期（`persistent`）が残る問題 → `restoreOwnSyncIfNeeded` で一緒に `none` へ復元、同期固定コマンドが exit 0 でも検証失敗時に記録が残らない問題、診断レポートの追跡アプリ集計が未インストールアプリを含む問題（`Diagnostic.tally`）、共有ハンドラーがないときに空の選択画面が開く問題 → `resolveActivity` 確認後にクリップボードへコピー（`<queries>` に `ACTION_SEND` `text/plain` を追加、権限は 3 つのまま）、診断レポートのタイムゾーンオフセット除去、`parseDumpsysMax` の空白・コロン・部分文字列の精密化、`attentionFirst` の重複保持。
- **検証**: `sh tests/run-tests.sh` ALL TESTS PASSED — 10,356 チェック。リリースノート: [docs/releases/v0.0.3.md](docs/releases/v0.0.3.md)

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
| 最近アプリのロック・クイック凍結 | 読み取れない → **手動確認のヒント**のみ |

- **でっち上げません。** ColorOS の自動起動・最近アプリのロック・クイック凍結の状態は一般アプリから読めないため、「ショートカット / 手動確認」とだけ表示します。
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
- **明確なセクション分け**：タブごとに役割を分け、カードごとに固有のセクション見出し（`PHANTOM PROCESS`、`ONE-TAP`、`ADB / ROOT`、`QUICK SETTINGS`、`NOTIFICATION GUARD`、`ADD APP`、`COLOROS TIPS`、`THEME`、`LIQUID GLASS · DOCK / CARD`、`LANGUAGE`、`APP ICON`、`UPDATE`、`GUIDE`）。ボタンと行のタッチ領域は 48dp 以上。

## インストールと使い方

1. [最新リリース](https://github.com/WaraGe/PadGuard/releases/latest) から `PadGuard-0.0.3.apk` をダウンロードしてインストール（`.sha256` で検証可）。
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
- 自動起動・最近アプリのロック・クイック凍結の**状態は読み取れません**（ショートカット／手動確認のみ）。
- 通知状態は `post_notification` app-op で読み、読めないモードは「要確認」と表示します。
- `boot_count` が ColorOS 17 で再起動ごとに増えるか、`device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests` の実際の出力と `set_sync_disabled_for_tests persistent` の再起動後の維持、`dumpsys activity settings | grep max_phantom_processes` の ColorOS 17 での出力形式、[すべて再確認] のスピナーと `onResume` の挙動、タイル `onTileAdded`・ダブルタップゲート、自動テーマ切替中の recreate 遅延は実機確認が残っています。

## ビルドとテスト

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)、Gradle なし
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# デスクトップ JVM テスト（Android 端末不要）
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- パッケージ `dev.warage.padguard` · `versionName 0.0.3` · `versionCode 3` · minSdk 28 · targetSdk 35 · 純 Java。
- テスト：`PhantomProcessTest`（状態解析・判定・コマンド生成・タイムアウト/拒否処理・タイル対応・同期モード・起動スタンプ/`boot_count`・SDK 別確認コマンド・`partialLiftOnly`・タイルゲート）· `TrackerTest`（追跡アプリ CRUD・シリアライズ・ColorOS インテント候補フォールバック・`attentionFirst` の並びと削除インデックス対応）· `LangTest`（6 言語 306 キーの整合性・プレースホルダー一致・ソースキー存在）· `UiModelTest`（タブ・セクション分離・`DIALOG_PERCENT=0`・中性背景・ライト/ダークのコントラスト・`dock_glass_pct 0/35/100` と `card_glass_pct 0/20/100` のコントラスト・5 アイコン一致・48dp タッチ領域・4 ダイアログ不透明・7 README リンク一致）· `AppUpdaterTest`（403→302 フォールバック・SHA-256・マニフェスト権限 3 つ）· `SliderTouchTest`（タッチ状態機械・6dp トラック）· `RootRunnerTest`（実 `sh` タイムアウト・孫プロセスのパイプ・stdin クローズ）— 合計 **10,356 チェック**。
- 署名：APK Signature Scheme **v3-only** 専用キー（`/workspace/padguard-keystore`、非公開）。

## ファイル

- `docs/releases/v0.0.3.md` — リリースノート（サイズ・ハッシュ・証明書指紋・検証）
- `CHANGELOG.md` — バージョン履歴
- `docs/icon.png` — 既定アイコンのプレビュー

## ライセンス

GPL-3.0-only。[LICENSE](LICENSE) と [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) を参照してください。
