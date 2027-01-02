<div align="center">

<img src="icon.png" width="112" alt="PadGuard アプリアイコン">

# PadGuard

[한국어](../README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | 日本語 | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini（OPD2515 · ColorOS 17）** で子プロセス制限をクイック設定タイルから切り替え、  
通知が遅れるアプリのバッテリー・通知・自動起動の設定を点検するアプリです。

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2028)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Version](https://img.shields.io/badge/version-v1.0.4%20(63)-1F6FEB?style=flat-square)
![License](https://img.shields.io/badge/license-GPL--3.0--only-555555?style=flat-square)

**[⬇ PadGuard-1.0.4.apk をダウンロード](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk.sha256) · [リリースページ](https://github.com/WaraGe/PadGuard/releases/latest)

<sub>PadGuard アプリアイコン · 子プロセス制限と通知チェックを一か所に</sub>

</div>

## 主な機能

- **ガード · タイル** — 子プロセス制限（`settings_enable_monitor_phantom_procs`）を切り替え、クイック設定タイルからすぐに操作できます。Global スイッチは Android の `FeatureFlagUtils` が読む文字列 `false`（解除 · 開発者オプションのスイッチ ON）／`true`（制限 · スイッチ OFF）で書き込みます。
- **通知チェック** — 追跡アプリごとにバッテリー最適化・通知権限の実際の値を読み取り、自動起動・通知設定の画面へ移動します。
- **Service Doctor** — 主要項目を一目で確認し、ColorOS の隠れたプッシュ遮断チェック（`deepsleep_switch_state`、`cmd package unstop`）などの PC ADB コマンドをまとめてコピーできます。`persist.sys.fflag.override` プロパティが設定されている場合は、その旨を正直に案内します。
- **通知到達比較** — 省電力設定の前後の通知到達を **未計測 · 到達 · 遅延 · 未到達** として記録し、要約を共有します。
- **アプリ内更新** — GitHub Releases の公式 APK だけを SHA-256 で検証して取得します。

## 対応環境

| 項目 | 内容 |
|---|---|
| 対象端末 | OPPO Pad Mini（OPD2515 · ColorOS 17） |
| Android | 8.0（API 28）以上 · targetSdk 35 |
| アクセス方法 | ADB 1 回の許可（`WRITE_SECURE_SETTINGS`） · Shizuku（任意） · 一時 root（`su`） |
| バージョン | v1.0.4（versionCode 63） · `dev.warage.padguard` |

## インストールと使い方

1. 上の APK をダウンロードしてインストールします。
2. アプリを開き、**[ガード · タイル]** タブで権限を 1 回許可します。
   - **ADB（root なし、1 回）**：PC で `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - **Shizuku（任意 · root なし）**：Shizuku アプリを ADB（ワイヤレスデバッグ）で起動し PadGuard を許可すると、`device_config` で実際の制限値まで変更・確認します。
   - **一時 root（Shark-en + KernelSU）**：KernelSU で PadGuard の `su` 要求を許可します。
3. クイック設定の編集（鉛筆）で **PadGuard 子プロセス制限** タイルを好きな位置にドラッグし、パネルから直接切り替えます。
4. **[通知チェック]** タブでアプリを検索して追加し、**[バッテリー設定] · [自動起動] · [通知設定]** ボタンで各画面を開いて許可します。

## 更新履歴

バージョンごとの変更内容は [GitHub Releases](https://github.com/WaraGe/PadGuard/releases) と [`docs/releases/`](docs/releases/) にあります。旧バージョンも同じページから取得できます。

<details>
<summary><b>権限設定 · 注意事項 · タイル状態</b></summary>

### アクセス方法の早見表

| 方法 | 準備 | 変更できるもの | 備考 |
|---|---|---|---|
| **ADB 1 回の許可** | PC で `pm grant --user 0 … WRITE_SECURE_SETTINGS` | Global スイッチ（`false`/`true`） | 最も簡単 · root 不要 |
| **Shizuku（任意）** | Shizuku アプリを ADB（ワイヤレスデバッグ）で起動 | Global スイッチ + `device_config max_phantom_processes` + 実際の値の検証 | root 不要 · アプリを開くとき Shizuku が動作中である必要あり |
| **一時 root `su`** | Shark-en + KernelSU | 上と同じ | 再起動で解除 |
| **通常インストールのみ** | なし | なし（案内のみ） | タイルは「権限が必要」と表示 |

### 中国版・グローバル版の開発者オプションメニュー

- **中国版（`OPD2515`）**：開発者オプションで **Disable permission monitoring**（権限モニタリングを無効化）をオンにします。
- **グローバル版（`OPD2516` · ColorOS 17）**：開発者オプションで **Disable system optimization**（システム最適化を無効化）をオンにします — 英語 UI にしか表示されない場合があり、オンにすると `persist.sys.permission.enable` が `true` → `false` に変わります。
- 判別できないときはアプリが両方のメニュー名を表示します。許可が終わったら、オンにしたメニューは元の状態（オフ）に戻して構いません。

### 子プロセス制限を変える 2 つの値

- **Global スイッチ** `settings_enable_monitor_phantom_procs` — 開発者オプションの **子プロセス制限を無効にする** スイッチが読む値です。AOSP `FeatureFlagUtils` が `Boolean.parseBoolean()` で読むため、**文字列 `false`**（解除 · スイッチ ON）／**`true`**（制限 · スイッチ OFF）を書き込みます。整数 `0`/`1` はどちらも `false` と読まれてスイッチが動きませんでした（v1.0.4 で修正）。
- **DeviceConfig** `activity_manager max_phantom_processes` — 既定は 32。Shizuku または `su` があると `2147483647` に上げ、再び制限するときは以前の値（元が `null` なら delete）を復元します。実際の `ActivityManager` の値は `dumpsys activity settings` で読み戻して確認できたときだけ成功と表示します。
- **参照プロパティ** `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` — PadGuard はこのプロパティを変更しません。AOSP `FeatureFlagUtils` は `Settings.Global` の値が空のときにこのプロパティを代わりに読み、値が設定されている場合は Service Doctor が正直に表示します。
- `device_config set_sync_disabled_for_tests` はトグルの副作用として変更しません — 同意した明示的な同期ボタンでのみ変更し、PadGuard 自身がオンにした場合は制限を戻すときに一緒に復元します。

### タイル状態

| タイル表示 | 意味 |
|---|---|
| **制限解除済み**（アクティブ） | 子プロセス制限が解除された状態（実際の ActivityManager 値を確認、または ADB 専用では Global スイッチ `false`） |
| **監視オフ · Global**（アクティブ） | ADB 権限のみで Global スイッチが `false` — 実際の ActivityManager 値は別途確認が必要 |
| **制限オン**（非アクティブ） | Android 既定の制限（アプリあたり 32 個の子プロセス）がオンの状態 |
| **要確認** / **権限が必要**（非アクティブ） | 値がない、または権限・root・Shizuku がない状態 — タップで切り替えまたは案内を表示 |

### 権限（ちょうど 4 個）

| 権限 | 使い道 |
|---|---|
| `INTERNET` | アプリ内更新の確認・ダウンロード（GitHub Releases のみ） |
| `REQUEST_INSTALL_PACKAGES` | ダウンロードした更新 APK のシステムインストーラーを開く |
| `WRITE_SECURE_SETTINGS` | （任意、ADB 1 回）root なしで子プロセス制限の値を変更するとき |
| `moe.shizuku.manager.permission.API_V23` | （任意）Shizuku アプリをインストールした場合のみ：root なしで `ActivityManager` `max_phantom_processes` を実際に変更・検証するとき |

- 他の権限はありません（`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、アクセシビリティ、ストレージ権限なし）。
- パッケージ `dev.warage.padguard`、固定の 1 本のリリースキーで署名（アプリ内更新は署名と SHA-256 を検証）。
- 自動起動と最近のアプリのロックはアプリから直接変更できないため、該当する設定画面へ案内するだけです。
- 端末によって設定画面やタイルの表示が異なる場合があります。

</details>

<details>
<summary><b>トラブルシューティング · FAQ</b></summary>

- **権限の確認**：`adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **実際の `ActivityManager` 値の確認**：`adb shell "dumpsys activity settings | grep max_phantom_processes"` · DeviceConfig の復元 `adb shell device_config delete activity_manager max_phantom_processes`
- **ADB で直接オン・オフ**（PadGuard の権限不要）

  ```bash
  # 解除（開発者オプション「子プロセス制限を無効にする」ON）
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false
  # 制限（スイッチ OFF）
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true
  ```

  ADB モードではこの値だけが変わります。`adb shell settings get global settings_enable_monitor_phantom_procs` で確認し（`false` = 解除、`true` = 制限）、dumpsys の `max_phantom_processes` は `adb shell "dumpsys activity settings | grep max_phantom_processes"`（Windows は `| findstr max_phantom_processes`）で確認してください。整数 `0`/`1` は `Boolean.parseBoolean` でどちらも `false` になるため、開発者オプションのスイッチは反応しません。
- **開発者オプションのスイッチとプロパティ**：AOSP の開発者オプションのスイッチは `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` プロパティを書き、`Settings.Global` の値が空でなければそちらが優先されます。PadGuard が変更したあと開発者オプションで手動操作しても反応しない場合は、Service Doctor の案内と `adb shell settings get global settings_enable_monitor_phantom_procs` の値を確認してください。
- **追跡アプリのバッテリー最適化を PC ADB でまとめて除外**：[通知チェック] 一覧の下の **[N 個の ADB コマンドをコピー]** ブロックを貼り付けて実行します（Doze ホワイトリスト `adb shell dumpsys deviceidle whitelist +<pkg>`）。
- **タイルが「権限が必要」と表示されるとき**：[ガード · タイル] タブの [権限とコマンド] カードで ADB コマンドを 1 回実行するか、Shizuku を接続するか、KernelSU で `su` を許可してください。
- **タイルがアプリを開くとき**：値の書き込みに失敗した場合だけアプリが開きます。[ガード · タイル] タブで権限状態を確認してください。

</details>

<details>
<summary><b>開発 · ビルド</b></summary>

```bash
# JDK 17 + Android SDK 35（build-tools 35.0.0）、Gradle なし
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # デスクトップ JVM テスト
```

- パッケージ `dev.warage.padguard` · 純粋な Java · minSdk 28 · targetSdk 35
- リリースノート：`docs/releases/` · 詳細な履歴：`CHANGELOG.md`

</details>

## ライセンス

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
