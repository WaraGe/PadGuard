<div align="center">

<img src="icon.png" width="112" alt="PadGuard 應用程式圖示">

# PadGuard

[한국어](../README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | 繁體中文 | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

在 **OPPO Pad Mini（OPD2515 · ColorOS 17）** 上用快速設定磚開關子程序限制，  
並檢查通知延遲的應用程式的電池、通知與自動啟動設定。

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2028)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Version](https://img.shields.io/badge/version-v1.0.4%20(63)-1F6FEB?style=flat-square)
![License](https://img.shields.io/badge/license-GPL--3.0--only-555555?style=flat-square)

**[⬇ 下載 PadGuard-1.0.4.apk](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk.sha256) · [版本發佈頁](https://github.com/WaraGe/PadGuard/releases/latest)

<sub>PadGuard 應用程式圖示 · 子程序限制與通知檢查一站式工具</sub>

</div>

## 主要功能

- **守護 · 磚** — 開關子程序限制（`settings_enable_monitor_phantom_procs`），並可直接從快速設定磚切換。Global 開關會寫成 Android `FeatureFlagUtils` 讀取的字串 `false`（解除 · 開發人員選項開關開啟）/ `true`（限制 · 開關關閉）。
- **通知檢查** — 針對每個追蹤的應用程式讀取實際的電池最佳化、通知權限值，並開啟自動啟動、通知設定畫面。
- **Service Doctor** — 一眼查看核心項目，並可複製 ColorOS 隱藏推送攔截檢查（`deepsleep_switch_state`、`cmd package unstop`）等 PC ADB 命令；若設定了 `persist.sys.fflag.override` 屬性，會如實提示。
- **通知到達比較** — 把省電設定前後的通知到達記錄為 **未測量 · 到達 · 延遲 · 未到達** 並分享摘要。
- **應用程式內更新** — 只下載 GitHub Releases 的官方 APK，並以 SHA-256 驗證。

## 支援環境

| 項目 | 內容 |
|---|---|
| 目標裝置 | OPPO Pad Mini（OPD2515 · ColorOS 17） |
| Android | 8.0（API 28）以上 · targetSdk 35 |
| 存取方式 | 一次 ADB 授權（`WRITE_SECURE_SETTINGS`） · Shizuku（選用） · 臨時 root（`su`） |
| 版本 | v1.0.4（versionCode 63） · `dev.warage.padguard` |

## 安裝與使用

1. 下載並安裝上面的 APK。
2. 開啟應用程式，在 **[守護 · 磚]** 分頁授權一次。
   - **ADB（不需 root，一次）**：在電腦執行 `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - **Shizuku（選用 · 不需 root）**：用 ADB（無線偵錯）啟動 Shizuku 應用程式並允許 PadGuard，即可透過 `device_config` 修改並確認實際限制值。
   - **臨時 root（Shark-en + KernelSU）**：在 KernelSU 中允許 PadGuard 的 `su` 要求。
3. 在快速設定編輯（鉛筆）中，把 **PadGuard 子程序限制** 磚拖到想要的位置，在面板中直接開關。
4. 在 **[通知檢查]** 分頁搜尋並加入應用程式，用 **[電池設定] · [自動啟動] · [通知設定]** 按鈕開啟各畫面並允許。

## 更新記錄

各版本更新內容見 [GitHub Releases](https://github.com/WaraGe/PadGuard/releases) 與 [`docs/releases/`](docs/releases/)。舊版本也可在同一頁面下載。

<details>
<summary><b>權限設定 · 注意事項 · 磚狀態</b></summary>

### 存取方式一覽

| 方式 | 準備 | 可修改內容 | 備註 |
|---|---|---|---|
| **一次 ADB 授權** | 電腦執行 `pm grant --user 0 … WRITE_SECURE_SETTINGS` | Global 開關（`false`/`true`） | 最簡單 · 不需 root |
| **Shizuku（選用）** | 用 ADB（無線偵錯）啟動 Shizuku 應用程式 | Global 開關 + `device_config max_phantom_processes` + 實際值驗證 | 不需 root · 開啟應用程式時 Shizuku 須在執行 |
| **臨時 root `su`** | Shark-en + KernelSU | 同上 | 重新開機後失效 |
| **僅一般安裝** | 無 | 無（僅引導） | 磚顯示「需要權限」 |

### 中國版 / 國際版開發人員選項選單

- **中國版（`OPD2515`）**：在開發人員選項開啟 **Disable permission monitoring**（停用權限監控）。
- **國際版（`OPD2516` · ColorOS 17）**：在開發人員選項開啟 **Disable system optimization**（停用系統最佳化）——可能只在英文介面顯示，開啟後 `persist.sys.permission.enable` 會從 `true` 變成 `false`。
- 不確定時應用程式會同時顯示兩個選單名稱。授權完成後，可把開啟過的選單恢復為原狀態（關閉）。

### 改變子程序限制的兩個值

- **Global 開關** `settings_enable_monitor_phantom_procs` — 開發人員選項 **停用子程序限制** 開關讀取的值。AOSP `FeatureFlagUtils` 以 `Boolean.parseBoolean()` 讀取，所以 PadGuard 寫入字串 **`false`**（解除 · 開關開啟）/ **`true`**（限制 · 開關關閉）。舊的整數 `0`/`1` 都會讀成 `false`，開關不會動（v1.0.4 已修正）。
- **DeviceConfig** `activity_manager max_phantom_processes` — 預設 32。有 Shizuku 或 `su` 時升到 `2147483647`，重新限制時恢復先前的值（原為 `null` 時 delete）。只有用 `dumpsys activity settings` 重讀的實際 `ActivityManager` 值確認後，才顯示成功。
- **參考屬性** `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` — PadGuard 不會修改它。AOSP `FeatureFlagUtils` 在 `Settings.Global` 值為空時會改讀該屬性；設定了值的話 Service Doctor 會如實顯示。
- 切換不會作為副作用修改 `device_config set_sync_disabled_for_tests` — 只有你確認的同步按鈕才會改（PadGuard 自己開啟時，重新限制會一併恢復）。

### 磚狀態

| 磚顯示 | 意義 |
|---|---|
| **限制已解除**（作用中） | 子程序限制已解除（已確認實際 ActivityManager 值，或 ADB 專用模式下 Global 開關為 `false`） |
| **監控關閉 · Global**（作用中） | 只有 ADB 權限且 Global 開關為 `false` — 實際 ActivityManager 值仍需另行確認 |
| **限制開啟**（未作用） | Android 預設限制（每應用程式 32 個子程序）已開啟 |
| **需要確認** / **需要權限**（未作用） | 尚無值，或尚無權限/root/Shizuku — 點一下即可切換或開啟引導 |

### 權限（恰好 4 個）

| 權限 | 用途 |
|---|---|
| `INTERNET` | 應用程式內更新檢查與下載（僅 GitHub Releases） |
| `REQUEST_INSTALL_PACKAGES` | 開啟已下載更新 APK 的系統安裝畫面 |
| `WRITE_SECURE_SETTINGS` | （選用，ADB 一次）不需 root 修改子程序限制值 |
| `moe.shizuku.manager.permission.API_V23` | （選用）僅在安裝 Shizuku 應用程式時：不需 root 修改並驗證實際的 `ActivityManager` `max_phantom_processes` |

- 沒有其他權限（無 `POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、無障礙、儲存空間權限）。
- 套件名稱 `dev.warage.padguard`，使用固定的一把發佈金鑰簽署（應用程式內更新會驗證簽章與 SHA-256）。
- 自動啟動與最近任務鎖定無法由應用程式直接修改，只會引導到對應設定畫面。
- 不同裝置的設定畫面與磚顯示可能略有差異。

</details>

<details>
<summary><b>疑難排解 · FAQ</b></summary>

- **確認權限**：`adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **查看實際 `ActivityManager` 值**：`adb shell "dumpsys activity settings | grep max_phantom_processes"` · 還原 DeviceConfig `adb shell device_config delete activity_manager max_phantom_processes`
- **用 ADB 直接開關**（不需 PadGuard 權限）

  ```bash
  # 解除（開發人員選項「停用子程序限制」開啟）
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false
  # 限制（開關關閉）
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true
  ```

  ADB 模式只改這個值。用 `adb shell settings get global settings_enable_monitor_phantom_procs` 確認（`false` = 解除，`true` = 限制），dumpsys 的 `max_phantom_processes` 用 `adb shell "dumpsys activity settings | grep max_phantom_processes"`（Windows 用 `| findstr max_phantom_processes`）確認。整數 `0`/`1` 在 `Boolean.parseBoolean` 中都會讀成 `false`，開發人員選項開關不會有反應。
- **開發人員選項開關與屬性**：AOSP 開發人員選項開關寫入 `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` 屬性，而 `Settings.Global` 值非空時優先使用它。PadGuard 改過之後，若在開發人員選項手動切換沒有反應，請查看 Service Doctor 的提示與 `adb shell settings get global settings_enable_monitor_phantom_procs`。
- **用 PC ADB 一次排除所有追蹤應用程式的電池最佳化**：貼上並執行 [通知檢查] 清單下方的 **[複製 N 條 ADB 命令]** 區塊（Doze 白名單 `adb shell dumpsys deviceidle whitelist +<pkg>`）。
- **磚顯示「需要權限」**：在 [守護 · 磚] 分頁的 [權限與命令] 卡片執行一次 ADB 命令，連接 Shizuku，或在 KernelSU 中允許 `su`。
- **磚開啟了應用程式**：只會在寫入值失敗時開啟應用程式。請在 [守護 · 磚] 分頁查看權限狀態。

</details>

<details>
<summary><b>開發 · 建置</b></summary>

```bash
# JDK 17 + Android SDK 35（build-tools 35.0.0），無 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # 桌面 JVM 測試
```

- 套件 `dev.warage.padguard` · 純 Java · minSdk 28 · targetSdk 35
- 發佈說明：`docs/releases/` · 詳細歷史：`CHANGELOG.md`

</details>

## 授權

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
