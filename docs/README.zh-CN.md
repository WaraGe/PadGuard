<div align="center">

# PadGuard

[한국어](../README.md) | [English](README.en.md) | 简体中文 | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

在 OPPO Pad Mini（OPD2515 · ColorOS 17）上，用快捷设置磁贴开关**子进程限制**，并检查通知来得慢的应用的电池、通知和自启动设置。

**[⬇ 下载 PadGuard-1.0.3.apk](https://github.com/WaraGe/PadGuard/releases/download/v1.0.3/PadGuard-1.0.3.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.3/PadGuard-1.0.3.apk.sha256) · [发布页面](https://github.com/WaraGe/PadGuard/releases/latest)

</div>

## 主要功能

- **守护 · 磁贴** — 开关子进程限制（`settings_enable_monitor_phantom_procs`），并可直接从快捷设置磁贴切换。
- **通知检查** — 为每个追踪应用读取真实的电池优化与通知权限值，并打开自启动、通知设置页面。
- **Service Doctor** — 一览核心检查项，复制 ColorOS 隐藏推送拦截检查（`deepsleep_switch_state`、`cmd package unstop`）等电脑 ADB 命令。
- **通知到达对比** — 按 **未测量 · 到达 · 延迟 · 未到达** 记录省电设置更改前后的实际通知到达情况，并分享摘要。
- **应用内更新** — 只从 GitHub Releases 下载官方 APK，并用 SHA-256 校验。

## 支持环境

| 项目 | 内容 |
|---|---|
| 设备 | OPPO Pad Mini（OPD2515 · ColorOS 17） |
| Android | 8.0（API 28）以上 · targetSdk 35 |
| 授权 | ADB 授权一次或临时 root（`su`）二选一 |
| 版本 | v1.0.3（versionCode 62） · `dev.warage.padguard` |

## 安装与使用

1. 下载上方 APK 并安装。
2. 打开应用，在 **[守护 · 磁贴]** 标签中授权一次。
   - **ADB（无需 root，一次）**：`adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - 或者已开启临时 root（Shark-en + KernelSU）时，在 KernelSU 中允许 PadGuard 的 `su` 请求。
3. 在快捷设置编辑（铅笔）中，把 **PadGuard 子进程限制** 磁贴拖到想要的位置，然后直接从面板开关。
4. 在 **[通知检查]** 标签中搜索并添加应用，点击 **[电池设置] · [自启动] · [通知设置]** 打开对应页面并允许。

## 变更记录

旧版本可在 [GitHub Releases](https://github.com/WaraGe/PadGuard/releases) 下载，各版本的变更记录也列在该页面。

<details>
<summary><b>权限 · 注意事项 · 磁贴状态</b></summary>

### 磁贴状态

| 磁贴显示 | 含义 |
|---|---|
| **已解除限制**（已启用） | 子进程限制已关闭 |
| **限制开启**（未启用） | Android 默认限制（每个应用 32 个子进程）已开启 |
| **需要权限**（未启用） | 还没有 ADB 权限或 root |

### 权限（共 4 个）

| 权限 | 用途 |
|---|---|
| `INTERNET` | 应用内更新检查与下载（仅 GitHub Releases） |
| `REQUEST_INSTALL_PACKAGES` | 打开已下载更新 APK 的系统安装页面 |
| `WRITE_SECURE_SETTINGS` | （可选，ADB 授权一次）无需 root 更改子进程限制值 |
| `moe.shizuku.manager.permission.API_V23` | （可选）仅在安装 Shizuku 应用时：无需 root 实际修改并验证 `ActivityManager` 的 `max_phantom_processes` |

- 没有其他权限（无 `POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、无障碍、存储权限）。
- **各版本开发者选项菜单（v1.0.1）** — 国内版（`OPD2515`）：**Disable permission monitoring**；国际版（`OPD2516` · ColorOS 17）：**Disable system optimization**（可能仅在英文界面显示，将 `persist.sys.permission.enable` 由 true 改为 false）。不确定时应用会同时显示两个菜单名。
- **无 root 控制 DeviceConfig（v1.0.1）** — 仅靠 `WRITE_SECURE_SETTINGS` 时 `ActivityManager` 实际的 `max_phantom_processes` 可能仍为 32，因此有 **Shizuku**（可选）或 root `su` 时，应用会执行 `device_config put activity_manager max_phantom_processes 2147483647` 并用 `dumpsys activity settings` 验证。只有实际读取到的值才显示为成功，无法读取时如实说明。未经同意不会自动开启 DeviceConfig 同步阻断。
- 临时 root 重启后会失效。没有 `su` 时使用 ADB 权限方式。
- 自启动与最近任务锁定无法由应用更改，只会打开对应设置页面引导。
- 不同设备的设置页面和磁贴显示可能不同。

</details>

<details>
<summary><b>疑难解答 · FAQ</b></summary>

- **确认权限（v1.0.1）**：`adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **查看实际的 `ActivityManager` 值（v1.0.1）**：`adb shell "dumpsys activity settings | grep max_phantom_processes"` · 还原 DeviceConfig `adb shell device_config delete activity_manager max_phantom_processes`

- **直接用 ADB 开关**（不需要 PadGuard 权限）

  ```bash
  # 解除
  adb shell settings put global settings_enable_monitor_phantom_procs 0
  # 限制
  adb shell settings put global settings_enable_monitor_phantom_procs 1
  ```

  ADB 模式只更改这个值。用 `adb shell settings get global settings_enable_monitor_phantom_procs`（0=解除）确认，dumpsys 的 `max_phantom_processes` 用 `adb shell "dumpsys activity settings | grep max_phantom_processes"`（Windows 可用 `| findstr max_phantom_processes`）确认。
- **用电脑 ADB 一次排除电池优化**：复制 [通知检查] 列表下方的 **[复制 N 条 ADB 命令]** 并执行（Doze 白名单 `adb shell dumpsys deviceidle whitelist +<pkg>`）。
- **磁贴显示“需要权限”时**：在 [守护 · 磁贴] 标签的 [权限与命令] 卡片中执行一次 ADB 命令，或在 KernelSU 中允许 `su`。

</details>

<details>
<summary><b>开发 · 构建</b></summary>

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)，无需 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # 桌面 JVM 测试
```

- 包名 `dev.warage.padguard` · 纯 Java · minSdk 28 · targetSdk 35
- 发布说明：`docs/releases/` · 详细记录：`CHANGELOG.md`

</details>

## 许可证

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
