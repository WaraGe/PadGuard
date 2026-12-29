<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | 简体中文 | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [更新日志](CHANGELOG.md) · [v0.2.5 发布说明](docs/releases/v0.2.5.md)

用快捷设置磁贴切换子进程限制，排查通知延迟。添加要检查的应用，查看电池和通知设置，并手动确认自启动和最近任务锁定状态。在 Service Doctor 中筛选待处理项，执行前请核对 ADB 命令。

**v0.2.5** · 水晶玻璃透明度缩放（`UiTokens.scaleAlpha` · `setAlpha` 倍率）· 更新校验（`isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · 手动 API 重定向）· 横屏顶部栏对齐（`NarrowLayout.contentLeftDp`）· 每应用待机分组·app-op 读取命令（`trackedBatteryReadScript`）· ColorOS 17 GMS 推送检查（`colorosGmsPushReadScript`）· 心跳自动关联（`heartbeatLinkState`）· 数字输入统一（`NumberField` · `numberControl`：点按数字键盘输入 + −/+ 步进 + 范围错误）· 测试 `v025Features` · `v025Audit` · **843 键** · 614,372 bytes（600.0 KB · 0.59 MB）（`sh tests/run-tests.sh`）。保留既有功能：`UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit`.

**v0.2.2** · 对通知对比与 Doze 结束确认的深入审计修复了 32 KB 偏好项边界（`MAX_ENCODED_CHARS`）、损坏状态解码和时钟回退；分享摘要（`AlertCompare.shareSummary`）现在也会遮蔽换行、Unicode 空格、大小写和带前缀的密钥。ADB 卡片新增只复制的 **ColorOS 隐藏推送拦截检查** 区块（`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`）：ColorOS 睡眠待机优化（`deepsleep_switch_state`）与解除已停止应用的 `cmd package unstop`。Doze 测试（`DozeTest`）的结束确认保留。测试：`AlertCompareTest`（`v022Audit` · `v022Features`），通过 `run-tests.sh` 运行。

> 尚未在 OPD2515 · ColorOS 17 真机上验证。 本次构建环境既没有加速模拟器（KVM），也没有连接的平板，所以实时 UI、磁贴显示和真实的 `su`/ADB 切换都未实测。

## 安装与使用

<div align="left">

1. 从 [最新发布](https://github.com/WaraGe/PadGuard/releases/latest) 下载 `PadGuard-0.2.5.apk` 并安装（可用 `.sha256` 校验）。
2. 打开应用 → **[守护 · 磁贴]**，选择一种方式：
   - **ADB 授权（无需 root，一次）**
     ```bash
     adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS
     ```
     或者临时 root（Shark-en v2.6.1 + KernelSU v3.3.1）已开启时，在 KernelSU 中允许 PadGuard 的 `su` 请求。
   - **用 ADB 直接开关**（不需要应用权限）
     ```bash
     # 解除
     adb shell settings put global settings_enable_monitor_phantom_procs 0
     # 限制
     adb shell settings put global settings_enable_monitor_phantom_procs 1
     ```
     > ADB 模式只改这个值。dumpsys 的 max_phantom_processes=32 可能不变，请用 `adb shell settings get global settings_enable_monitor_phantom_procs`（0=已解除）确认；dumpsys 请用加引号的 `adb shell "dumpsys activity settings | grep max_phantom_processes"` 查看（Windows 也可用 `| findstr max_phantom_processes`）。
3. **添加快捷设置磁贴**：下拉通知栏 → 编辑（铅笔）→ 长按 **PadGuard 子进程限制** 磁贴并拖到上方，即可在面板中直接开关。
4. 在 **[通知检查]** 中搜索添加应用，然后用 **[电池设置] · [自动启动] · [通知设置]** 打开对应页面并允许。

</div>

> 完全重启后临时 root 会消失。PadGuard 只在 `su` 可用时走 root 路径，否则使用 ADB 权限路径或显示说明。

| 磁贴显示 | 含义 |
|---|---|
| **限制已解除**（激活） | `settings_enable_monitor_phantom_procs = 0` 或 `max_phantom_processes` 无限制 |
| **限制已开启**（未激活） | Android 默认值（每个应用 32 个子进程）生效 |
| **需要权限**（不可用） | PadGuard 还没有 ADB 权限或 Root |

## 权限（共 3 个）

| 权限 | 用途 |
|---|---|
| `INTERNET` | 应用内更新检查与下载（仅官方 GitHub Releases） |
| `REQUEST_INSTALL_PACKAGES` | 打开已下载更新 APK 的系统安装界面 |
| `WRITE_SECURE_SETTINGS` | 通过 ADB 授予一次（可选）；仅用于无需 root 修改 `settings_enable_monitor_phantom_procs`。不授予时可用临时 root（`su`） |

<div align="left">

- 没有其他权限：`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`、无障碍、存储权限都没有。
- 按 Android 11+ 包可见性，应用列表只查询**带启动器图标的**应用以及 `<queries>` 中列出的包：`com.kakao.talk`、`com.sampleapp`、`com.google.android.gm`、`dev.warage.padcts`、`dev.warage.nextstop`、`dev.warage.padlink`、`dev.idroid.panel`，以及自动启动候选包（`com.oplus.battery`、`com.oplus.safecenter`、`com.coloros.safecenter`、`com.oppo.safe`、`com.oneplus.security`、`com.coloros.oppoguardelf`）。

</div>

<details>
<summary>构建与测试</summary>

<div align="left">

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)，不使用 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# 桌面 JVM 测试（不需要 Android 设备）
sh tests/run-tests.sh      # ALL TESTS PASSED
```

</div>

<div align="left">

- 包名 `dev.warage.padguard` · `versionName 0.2.5` · `versionCode 35` · minSdk 28 · targetSdk 35 · 纯 Java。
- 测试还覆盖 v0.2.2 的 ColorOS 推送拦截检查区块、审计回归和 Doze 结束确认（`AlertCompareTest` · `v022Features` · `v022Audit`）。

</div>

</details>

## 许可证

GPL-3.0-only。见 [LICENSE](LICENSE) 与 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

[旧版说明](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.zh-CN.md)

</div>
