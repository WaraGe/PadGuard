<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | 日本語 | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [変更履歴](CHANGELOG.md) · [v0.2.1 リリースノート](docs/releases/v0.2.1.md)

クイック設定で子プロセス制限を切り替え、通知が遅れる原因を調べます。対象アプリを追加して電池と通知の設定を確認し、自動起動と履歴画面でのロックは手動で確認してください。Service Doctor で要対応の項目を絞り込み、実行前に ADB コマンドを確認できます。

**v0.2.1** · **省電力設定の前後で通知の到着を比較**カード（`AlertCompare` · `buildAlertCompareCard`）が、記録ダイアログ（`showAlertRecordDialog`、`alert_btn_before` · `alert_btn_after`）で追跡アプリごとに **未測定 · 到着 · 遅延 · 未着**（`alert_compare_counts`）を記録します。Service Doctor の設定判定とは分け（`alert_compare_separate`）、通知の内容は読まず、コマンドのコピーだけでは測定になりません。共有の要約（`AlertCompare.shareSummary` · `alert_share_note`）は端末の識別子を含めず伏せます。ADB カードの Doze テスト（`DozeTest`）は終了を確認するまで `종료 확인 필요`（`doze_end_check_needed`）と表示します。

> OPD2515 · ColorOS 17 の実機検証はまだです。 今回のビルド環境にはアクセラレーション付きエミュレータ（KVM）も接続タブレットもなく、実 UI・タイル表示・実際の `su`/ADB 切替を確認できていません。

## インストールと使い方

<div align="left">

1. [最新リリース](https://github.com/WaraGe/PadGuard/releases/latest) から `PadGuard-0.2.1.apk` をダウンロードしてインストール（`.sha256` で検証可）。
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

- パッケージ `dev.warage.padguard` · `versionName 0.2.1` · `versionCode 31` · minSdk 28 · targetSdk 35 · 純 Java。
- テストには v0.2.1 の省電力設定の前後で通知の到着を比較と Doze 終了確認（`AlertCompareTest` · `v021Features`）も含まれます。

</div>

</details>

## ライセンス

GPL-3.0-only。[LICENSE](LICENSE) と [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) を参照してください。

[以前の README](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.ja.md)

</div>
