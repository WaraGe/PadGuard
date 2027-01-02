<div align="center">

# PadGuard

[한국어](../README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | 日本語 | [Русский](README.ru.md) | [ไทย](README.th.md)

OPPO Pad Mini（OPD2515 · ColorOS 17）で、**子プロセス制限**をクイック設定タイルから切り替え、通知が遅れて届くアプリのバッテリー・通知・自動起動の設定を確認するアプリです。

**[⬇ PadGuard-1.0.0.apk をダウンロード](https://github.com/WaraGe/PadGuard/releases/download/v1.0.0/PadGuard-1.0.0.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.0/PadGuard-1.0.0.apk.sha256) · [リリースページ](https://github.com/WaraGe/PadGuard/releases/latest)

</div>

## 主な機能

- **ガード · タイル** — 子プロセス制限（`settings_enable_monitor_phantom_procs`）を切り替え、クイック設定タイルからすぐに切り替えられます。
- **通知チェック** — 追跡アプリごとにバッテリー最適化と通知権限の実際の値を表示し、自動起動・通知設定の画面を開きます。
- **Service Doctor** — 重要な項目をひと目で確認し、ColorOS の隠れたプッシュ抑制チェック（`deepsleep_switch_state`、`cmd package unstop`）などの PC ADB コマンドをまとめてコピーできます。
- **通知到達の比較** — 省電力設定を変更する前後の通知到達を **未測定 · 到達 · 遅延 · 未到達** で記録し、要約を共有します。
- **アプリ内アップデート** — GitHub Releases の公式 APK だけを SHA-256 で検証して入手します。

## 動作環境

| 項目 | 内容 |
|---|---|
| 対象端末 | OPPO Pad Mini（OPD2515 · ColorOS 17） |
| Android | 8.0（API 28）以上 · targetSdk 35 |
| 権限の付与 | ADB を一度許可、または一時 root（`su`）のどちらか |
| バージョン | v1.0.0（versionCode 59） · `dev.warage.padguard` |

## インストールと使い方

1. 上の APK をダウンロードしてインストールします。
2. アプリを開き、**[ガード · タイル]** タブで一度だけ権限を許可します。
   - **ADB（root 不要・1 回）**: PC で `adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - または一時 root（Shark-en + KernelSU）が有効なら、KernelSU で PadGuard の `su` 要求を許可します。
3. クイック設定の編集（鉛筆）で **PadGuard 子プロセス制限** タイルを好きな位置へドラッグし、パネルから直接切り替えます。
4. **[通知チェック]** タブでアプリを検索して追加し、**[バッテリー設定] · [自動起動] · [通知設定]** ボタンから各画面を開いて許可します。

## 変更履歴

以前のバージョンは [GitHub Releases](https://github.com/WaraGe/PadGuard/releases) から入手でき、バージョンごとの変更履歴も同じページにあります。

<details>
<summary><b>権限 · 注意事項 · タイルの状態</b></summary>

### タイルの状態

| タイル表示 | 意味 |
|---|---|
| **制限解除**（有効） | 子プロセス制限が解除されている |
| **制限オン**（無効） | Android 既定の制限（アプリごとに子プロセス 32 個）がオン |
| **権限が必要**（無効） | ADB 権限も root もまだない |

### 権限（3 個だけ）

| 権限 | 用途 |
|---|---|
| `INTERNET` | アプリ内アップデートの確認・ダウンロード（GitHub Releases のみ） |
| `REQUEST_INSTALL_PACKAGES` | ダウンロードした更新 APK のシステムインストール画面を開く |
| `WRITE_SECURE_SETTINGS` | （任意・ADB で 1 回）root なしで子プロセス制限の値を変更するとき |

- ほかの権限はありません（`POST_NOTIFICATIONS`・`FOREGROUND_SERVICE`・`READ_LOGS`・`QUERY_ALL_PACKAGES`・ユーザー補助・ストレージなし）。
- 一時 root は再起動すると解除されます。`su` がなければ ADB 権限の経路で動作します。
- 自動起動と最近のアプリのロックはアプリから変更できないため、該当する設定画面へ案内するだけです。
- 端末によって設定画面やタイルの表示が異なる場合があります。

</details>

<details>
<summary><b>トラブルシューティング · FAQ</b></summary>

- **ADB で直接切り替える**（PadGuard の権限は不要）

  ```bash
  # 解除
  adb shell settings put global settings_enable_monitor_phantom_procs 0
  # 制限
  adb shell settings put global settings_enable_monitor_phantom_procs 1
  ```

  ADB モードではこの値だけが変わります。`adb shell settings get global settings_enable_monitor_phantom_procs`（0=解除）で確認し、dumpsys の `max_phantom_processes` は `adb shell "dumpsys activity settings | grep max_phantom_processes"`（Windows は `| findstr max_phantom_processes`）で確認してください。
- **PC の ADB でまとめてバッテリー最適化の対象外にする**: [通知チェック] 一覧の下の **[N 個の ADB コマンドをコピー]** を貼り付けて実行します（Doze ホワイトリスト `adb shell dumpsys deviceidle whitelist +<pkg>`）。
- **タイルが「権限が必要」と出るとき**: [ガード · タイル] タブの [権限とコマンド] カードで ADB コマンドを一度実行するか、KernelSU で `su` を許可してください。

</details>

<details>
<summary><b>開発 · ビルド</b></summary>

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)、Gradle 不要
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # デスクトップ JVM テスト
```

- パッケージ `dev.warage.padguard` · 純粋な Java · minSdk 28 · targetSdk 35
- リリースノート: `docs/releases/` · 詳細履歴: `CHANGELOG.md`

</details>

## ライセンス

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
