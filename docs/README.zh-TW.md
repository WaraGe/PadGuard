<div align="center">

# PadGuard

[한국어](../README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | 繁體中文 | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

在 OPPO Pad Mini（OPD2515 · ColorOS 17）上，用快速設定磚開關**子程序限制**，並檢查通知來得慢的應用程式的電池、通知和自動啟動設定。

**[⬇ 下載 PadGuard-1.0.1.apk](https://github.com/WaraGe/PadGuard/releases/download/v1.0.1/PadGuard-1.0.1.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.1/PadGuard-1.0.1.apk.sha256) · [發布頁面](https://github.com/WaraGe/PadGuard/releases/latest)

</div>

## 主要功能

- **守護 · 磚** — 開關子程序限制（`settings_enable_monitor_phantom_procs`），並可直接從快速設定磚切換。
- **通知檢查** — 為每個追蹤應用程式讀取真實的電池最佳化與通知權限值，並開啟自動啟動、通知設定頁面。
- **Service Doctor** — 一覽核心檢查項目，複製 ColorOS 隱藏推送攔截檢查（`deepsleep_switch_state`、`cmd package unstop`）等電腦 ADB 命令。
- **通知到達對比** — 按 **未測量 · 到達 · 延遲 · 未到達** 記錄省電設定更改前後的實際通知到達情況，並分享摘要。
- **應用程式內更新** — 只從 GitHub Releases 下載官方 APK，並以 SHA-256 驗證。

## 支援環境

| 項目 | 內容 |
|---|---|
| 裝置 | OPPO Pad Mini（OPD2515 · ColorOS 17） |
| Android | 8.0（API 28）以上 · targetSdk 35 |
| 授權 | ADB 授權一次或暫存 root（`su`）二選一 |
| 版本 | v1.0.1（versionCode 60） · `dev.warage.padguard` |

## 安裝與使用

1. 下載上方 APK 並安裝。
2. 開啟應用程式，在 **[守護 · 磚]** 分頁中授權一次。
   - **ADB（免 root，一次）**：`adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - 或者已開啟暫存 root（Shark-en + KernelSU）時，在 KernelSU 中允許 PadGuard 的 `su` 要求。
3. 在快速設定編輯（鉛筆）中，把 **PadGuard 子程序限制** 磚拖到想要的位置，然後直接從面板開關。
4. 在 **[通知檢查]** 分頁中搜尋並加入應用程式，點選 **[電池設定] · [自動啟動] · [通知設定]** 開啟對應頁面並允許。

## 變更記錄

舊版本可在 [GitHub Releases](https://github.com/WaraGe/PadGuard/releases) 下載，各版本的變更記錄也列在該頁面。

<details>
<summary><b>權限 · 注意事項 · 磚狀態</b></summary>

### 磚狀態

| 磚顯示 | 意義 |
|---|---|
| **已解除限制**（已啟用） | 子程序限制已關閉 |
| **限制開啟**（未啟用） | Android 預設限制（每個應用程式 32 個子程序）已開啟 |
| **需要權限**（未啟用） | 還沒有 ADB 權限或 root |

### 權限（共 4 個）

| 權限 | 用途 |
|---|---|
| `INTERNET` | 應用程式內更新檢查與下載（僅 GitHub Releases） |
| `REQUEST_INSTALL_PACKAGES` | 開啟已下載更新 APK 的系統安裝頁面 |
| `WRITE_SECURE_SETTINGS` | （選用，ADB 授權一次）免 root 更改子程序限制值 |
| `moe.shizuku.manager.permission.API_V23` | （選用）僅在安裝 Shizuku 應用程式時：免 root 實際變更並驗證 `ActivityManager` 的 `max_phantom_processes` |

- 沒有其他權限（無 `POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、無障礙、儲存空間權限）。
- **各版本開發者選項選單（v1.0.1）** — 國內版（`OPD2515`）：**Disable permission monitoring**；國際版（`OPD2516` · ColorOS 17）：**Disable system optimization**（可能僅在英文介面顯示，將 `persist.sys.permission.enable` 由 true 改為 false）。不確定時應用程式會同時顯示兩個選單名稱。
- **免 root 控制 DeviceConfig（v1.0.1）** — 僅靠 `WRITE_SECURE_SETTINGS` 時 `ActivityManager` 實際的 `max_phantom_processes` 可能仍為 32，因此有 **Shizuku**（選用）或 root `su` 時，應用程式會執行 `device_config put activity_manager max_phantom_processes 2147483647` 並以 `dumpsys activity settings` 驗證。只有實際讀取到的值才顯示為成功，無法讀取時如實說明。未經同意不會自動開啟 DeviceConfig 同步阻斷。
- 暫存 root 重新開機後會失效。沒有 `su` 時使用 ADB 權限方式。
- 自動啟動與最近任務鎖定無法由應用程式更改，只會開啟對應設定頁面引導。
- 不同裝置的設定頁面和磚顯示可能不同。

</details>

<details>
<summary><b>疑難排解 · FAQ</b></summary>

- **確認權限（v1.0.1）**：`adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **查看實際的 `ActivityManager` 值（v1.0.1）**：`adb shell "dumpsys activity settings | grep max_phantom_processes"` · 還原 DeviceConfig `adb shell device_config delete activity_manager max_phantom_processes`

- **直接用 ADB 開關**（不需要 PadGuard 權限）

  ```bash
  # 解除
  adb shell settings put global settings_enable_monitor_phantom_procs 0
  # 限制
  adb shell settings put global settings_enable_monitor_phantom_procs 1
  ```

  ADB 模式只更改這個值。用 `adb shell settings get global settings_enable_monitor_phantom_procs`（0=解除）確認，dumpsys 的 `max_phantom_processes` 用 `adb shell "dumpsys activity settings | grep max_phantom_processes"`（Windows 可用 `| findstr max_phantom_processes`）確認。
- **用電腦 ADB 一次排除電池最佳化**：複製 [通知檢查] 列表下方的 **[複製 N 條 ADB 命令]** 並執行（Doze 白名單 `adb shell dumpsys deviceidle whitelist +<pkg>`）。
- **磚顯示「需要權限」時**：在 [守護 · 磚] 分頁的 [權限與命令] 卡片中執行一次 ADB 命令，或在 KernelSU 中允許 `su`。

</details>

<details>
<summary><b>開發 · 建置</b></summary>

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)，免 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # 桌面 JVM 測試
```

- 套件 `dev.warage.padguard` · 純 Java · minSdk 28 · targetSdk 35
- 發佈說明：`docs/releases/` · 詳細記錄：`CHANGELOG.md`

</details>

## 授權條款

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
