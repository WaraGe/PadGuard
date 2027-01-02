<div align="center">

<img src="icon.png" width="112" alt="PadGuard 应用图标">

# PadGuard

[한국어](../README.md) | [English](README.en.md) | 简体中文 | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

在 **OPPO Pad Mini（OPD2515 · ColorOS 17）** 上用快捷设置磁贴开关子进程限制，  
并检查通知延迟的应用的电池、通知和自启动设置。

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2028)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Version](https://img.shields.io/badge/version-v1.0.4%20(63)-1F6FEB?style=flat-square)
![License](https://img.shields.io/badge/license-GPL--3.0--only-555555?style=flat-square)

**[⬇ 下载 PadGuard-1.0.4.apk](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk.sha256) · [版本发布页](https://github.com/WaraGe/PadGuard/releases/latest)

<sub>PadGuard 应用图标 · 子进程限制与通知检查一站式工具</sub>

</div>

## 主要功能

- **守护 · 磁贴** — 开关子进程限制（`settings_enable_monitor_phantom_procs`），并可从快捷设置磁贴直接切换。Global 开关写成 Android `FeatureFlagUtils` 读取的字符串 `false`（解除 · 开发者选项开关开启）/ `true`（限制 · 开关关闭）。
- **通知检查** — 对每个追踪的应用读取真实的电池优化、通知权限值，并打开自启动、通知设置界面。
- **Service Doctor** — 一眼查看核心项目，并复制 ColorOS 隐藏推送拦截检查（`deepsleep_switch_state`、`cmd package unstop`）等 PC ADB 命令；若设置了 `persist.sys.fflag.override` 属性，会如实提示。
- **通知到达比较** — 把省电设置前后的通知到达记录为 **未测量 · 到达 · 延迟 · 未到达** 并分享摘要。
- **应用内更新** — 只下载 GitHub Releases 的官方 APK，并用 SHA-256 验证。

## 支持环境

| 项目 | 内容 |
|---|---|
| 目标设备 | OPPO Pad Mini（OPD2515 · ColorOS 17） |
| Android | 8.0（API 28）以上 · targetSdk 35 |
| 访问方式 | 一次 ADB 授权（`WRITE_SECURE_SETTINGS`） · Shizuku（可选） · 临时 root（`su`） |
| 版本 | v1.0.4（versionCode 63） · `dev.warage.padguard` |

## 安装与使用

1. 下载并安装上面的 APK。
2. 打开应用，在 **[守护 · 磁贴]** 标签页授权一次。
   - **ADB（无需 root，一次）**：在电脑执行 `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - **Shizuku（可选 · 无需 root）**：用 ADB（无线调试）启动 Shizuku 应用并允许 PadGuard，即可通过 `device_config` 修改并确认实际限制值。
   - **临时 root（Shark-en + KernelSU）**：在 KernelSU 中允许 PadGuard 的 `su` 请求。
3. 在快捷设置编辑（铅笔）中，把 **PadGuard 子进程限制** 磁贴拖到想要的位置，在面板里直接开关。
4. 在 **[通知检查]** 标签页搜索并添加应用，用 **[电池设置] · [自启动] · [通知设置]** 按钮打开各界面并允许。

## 更新记录

各版本更新内容见 [GitHub Releases](https://github.com/WaraGe/PadGuard/releases) 与 [`docs/releases/`](docs/releases/)。旧版本也可在同一页面下载。

<details>
<summary><b>权限设置 · 注意事项 · 磁贴状态</b></summary>

### 访问方式一览

| 方式 | 准备 | 可修改内容 | 备注 |
|---|---|---|---|
| **一次 ADB 授权** | 电脑执行 `pm grant --user 0 … WRITE_SECURE_SETTINGS` | Global 开关（`false`/`true`） | 最简单 · 无需 root |
| **Shizuku（可选）** | 用 ADB（无线调试）启动 Shizuku 应用 | Global 开关 + `device_config max_phantom_processes` + 实际值验证 | 无需 root · 打开应用时 Shizuku 须在运行 |
| **临时 root `su`** | Shark-en + KernelSU | 同上 | 重启后失效 |
| **仅普通安装** | 无 | 无（仅引导） | 磁贴显示“需要权限” |

### 国行 / 国际版开发者选项菜单

- **国行（`OPD2515`）**：在开发者选项中开启 **Disable permission monitoring**（停用权限监控）。
- **国际版（`OPD2516` · ColorOS 17）**：在开发者选项中开启 **Disable system optimization**（停用系统优化）——可能只在英文界面显示，开启后 `persist.sys.permission.enable` 会从 `true` 变为 `false`。
- 不确定时应用会同时显示两个菜单名。授权完成后，可把开启过的菜单恢复为原状态（关闭）。

### 改变子进程限制的两个值

- **Global 开关** `settings_enable_monitor_phantom_procs` — 开发者选项 **停用子进程限制** 开关读取的值。AOSP `FeatureFlagUtils` 用 `Boolean.parseBoolean()` 读取，所以 PadGuard 写入字符串 **`false`**（解除 · 开关开启）/ **`true`**（限制 · 开关关闭）。旧的整数 `0`/`1` 都会读成 `false`，开关不会动（v1.0.4 已修复）。
- **DeviceConfig** `activity_manager max_phantom_processes` — 默认 32。有 Shizuku 或 `su` 时升到 `2147483647`，重新限制时恢复之前的值（原为 `null` 时 delete）。只有用 `dumpsys activity settings` 重读的实际 `ActivityManager` 值确认后，才显示成功。
- **参考属性** `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` — PadGuard 不会修改它。AOSP `FeatureFlagUtils` 在 `Settings.Global` 值为空时会改读该属性；设置了值的话 Service Doctor 会如实显示。
- 切换不会作为副作用修改 `device_config set_sync_disabled_for_tests` — 只有你确认的同步按钮才会改（PadGuard 自己开启时，重新限制会一并恢复）。

### 磁贴状态

| 磁贴显示 | 含义 |
|---|---|
| **限制已解除**（活动） | 子进程限制已解除（已确认实际 ActivityManager 值，或 ADB 专用模式下 Global 开关为 `false`） |
| **监控关闭 · Global**（活动） | 只有 ADB 权限且 Global 开关为 `false` — 实际 ActivityManager 值仍需另行确认 |
| **限制开启**（非活动） | Android 默认限制（每应用 32 个子进程）已开启 |
| **需要确认** / **需要权限**（非活动） | 尚无值，或尚无权限/root/Shizuku — 点击即可切换或打开引导 |

### 权限（恰好 4 个）

| 权限 | 用途 |
|---|---|
| `INTERNET` | 应用内更新检查与下载（仅 GitHub Releases） |
| `REQUEST_INSTALL_PACKAGES` | 打开已下载更新 APK 的系统安装界面 |
| `WRITE_SECURE_SETTINGS` | （可选，ADB 一次）无需 root 修改子进程限制值 |
| `moe.shizuku.manager.permission.API_V23` | （可选）仅在安装 Shizuku 应用时：无需 root 修改并验证实际的 `ActivityManager` `max_phantom_processes` |

- 没有其他权限（无 `POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、无障碍、存储权限）。
- 包名为 `dev.warage.padguard`，使用固定的一把发布密钥签名（应用内更新会验证签名与 SHA-256）。
- 自启动和最近任务锁定无法由应用直接修改，只会引导到相应设置界面。
- 不同设备的设置界面和磁贴显示可能略有差异。

</details>

<details>
<summary><b>疑难解答 · FAQ</b></summary>

- **确认权限**：`adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **查看实际 `ActivityManager` 值**：`adb shell "dumpsys activity settings | grep max_phantom_processes"` · 还原 DeviceConfig `adb shell device_config delete activity_manager max_phantom_processes`
- **用 ADB 直接开关**（无需 PadGuard 权限）

  ```bash
  # 解除（开发者选项“停用子进程限制”开启）
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false
  # 限制（开关关闭）
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true
  ```

  ADB 模式只改这个值。用 `adb shell settings get global settings_enable_monitor_phantom_procs` 确认（`false` = 解除，`true` = 限制），dumpsys 的 `max_phantom_processes` 用 `adb shell "dumpsys activity settings | grep max_phantom_processes"`（Windows 用 `| findstr max_phantom_processes`）确认。整数 `0`/`1` 在 `Boolean.parseBoolean` 中都会读成 `false`，开发者选项开关不会响应。
- **开发者选项开关与属性**：AOSP 开发者选项开关写入 `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` 属性，而 `Settings.Global` 值非空时优先使用它。PadGuard 改过之后，如果在开发者选项里手动切换没有反应，请查看 Service Doctor 的提示和 `adb shell settings get global settings_enable_monitor_phantom_procs`。
- **用 PC ADB 一次排除所有追踪应用的电池优化**：粘贴并运行 [通知检查] 列表下方的 **[复制 N 条 ADB 命令]** 区块（Doze 白名单 `adb shell dumpsys deviceidle whitelist +<pkg>`）。
- **磁贴显示“需要权限”**：在 [守护 · 磁贴] 标签页的 [权限与命令] 卡片执行一次 ADB 命令，连接 Shizuku，或在 KernelSU 中允许 `su`。
- **磁贴打开了应用**：只会在写入值失败时打开应用。请在 [守护 · 磁贴] 标签页查看权限状态。

</details>

<details>
<summary><b>开发 · 构建</b></summary>

```bash
# JDK 17 + Android SDK 35（build-tools 35.0.0），无 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # 桌面 JVM 测试
```

- 包名 `dev.warage.padguard` · 纯 Java · minSdk 28 · targetSdk 35
- 发布说明：`docs/releases/` · 详细历史：`CHANGELOG.md`

</details>

## 许可

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
