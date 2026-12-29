<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | 日本語 | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [変更履歴](CHANGELOG.md) · [v0.2.7 リリースノート](docs/releases/v0.2.7.md)

クイック設定で子プロセス制限を切り替え、通知が遅れる原因を調べます。対象アプリを追加して電池と通知の設定を確認し、自動起動と履歴画面でのロックは手動で確認してください。Service Doctor で要対応の項目を絞り込み、実行前に ADB コマンドを確認できます。

**v0.2.7** · PC ADB の読み取り値を貼り付けて保護スコアの ? を埋める（`ScoreReading` · `protect_action_paste`: `Buckets: pkg: 10` · `RUN_ANY_IN_BACKGROUND: allow` を解析、原文・識別子は保存しない）· 保護スコア履歴の推移（`ScoreHistory` · `protect_history_trend`: 62 → 87 (+25)、アプリごと 6 件・60 アプリ）· クロスパッチの下部バードラッグ境界ハプティクス（`TabBarMath.crossedBoundary` · `boundaryHapticDue` 45 ms、同じ区画では鳴らさない）· 数値入力の下書き（`NumberField.Draft` · `restoreDraft`）· 更新カードの要約・サイズ・待機 APK 情報（`update_notes_summary` · `update_apk_size` · `update_pending_meta` · `summarizeLine` · `formatBytes` · `PendingMeta`）· URL 検証の強化（`isAllowedCheckUrl` · `isAllowedTagLocation` · `isOfficialLink` · `hasUrlSafeChars` · `hasSafePath`） · 保護スコアの並び替え・フィルターと要素別アクションダイアログ（`ProtectionScore.lowScoreFirst` · `filterLowScore` · `actionPlan` · `protect_badge_desc`: 75点未満フィルター · スコアの低い順 · バッジをタップしてバッテリー/app-op/待機バケット/通知の手順へ）· イシュー #1 第3弾 選択アプリ一覧のみのエクスポート/インポート（`TrackerBackup.exportSelectionJson` · `SelectionPreview` · `classify` · `selected_preview_added`: パッケージと名前のみ、新規追加 / 追跡済み / この端末に無い をプレビュー）· 下部バーのタップ境界・マルチタッチ矢印・ピルの切り取り・NaN 防御（`TabBarMath.isTapWithin` · `scaleRectInside` · `ACTION_POINTER_UP` · `gestureCancelled`）· 更新アセット URL の読み込み時検証・リダイレクトのホップ検証・200 本文タグのリポジトリ限定（`isAllowedDownloadUrl` · `openAllowedDownload` · `tagFromLatestPageBody`）· テスト `v027Features` · `v027Audit` · **908 キー** · 651,236 bytes（651.2 KB · 0.65 MB · SHA-256 `29183b9f1c006ba621a5fe84c71f4dcb2b079b4b4a49f734718a0783873710af`）· 65,878 チェック（`sh tests/run-tests.sh`）。 既存機能を維持: `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit.

**v0.2.2** · 通知の比較と Doze 終了確認を深く監査し、32 KB の設定値境界（`MAX_ENCODED_CHARS`）・破損状態のデコード・時計の巻き戻しを修正しました。共有要約（`AlertCompare.shareSummary`）は改行・Unicode 空白・大文字小文字・接頭辞付きの秘密キーも隠します。ADB カードにはコピーのみの **ColorOS の隠れたプッシュ遮断チェック** ブロック（`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`）を追加：ColorOS のスリープ待機の最適化（`deepsleep_switch_state`）と、停止したアプリの `cmd package unstop` です。Doze テスト（`DozeTest`）の終了確認はそのままです。テスト：`AlertCompareTest`（`v022Audit` · `v022Features`）を `run-tests.sh` で実行。

> OPD2515 · ColorOS 17 の実機検証はまだです。 今回のビルド環境にはアクセラレーション付きエミュレータ（KVM）も接続タブレットもなく、実 UI・タイル表示・実際の `su`/ADB 切替を確認できていません。

## インストールと使い方

<div align="left">

1. [最新リリース](https://github.com/WaraGe/PadGuard/releases/latest) から `PadGuard-0.2.7.apk` をダウンロードしてインストール（`.sha256` で検証可）。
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

- パッケージ `dev.warage.padguard` · `versionName 0.2.7` · `versionCode 37` · minSdk 28 · targetSdk 35 · 純 Java。
- テストには v0.2.2 の ColorOS プッシュ遮断チェック、監査の回帰、Doze 終了確認（`AlertCompareTest` · `v022Features` · `v022Audit`）も含まれます。

</div>

</details>

## ライセンス

GPL-3.0-only。[LICENSE](LICENSE) と [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) を参照してください。

[以前の README](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.ja.md)

</div>
