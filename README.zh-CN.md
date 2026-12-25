# PadGuard

[한국어](README.md) | [English](README.en.md) | 简体中文 | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [更新日志](CHANGELOG.md) · [v0.0.4 发布说明](docs/releases/v0.0.4.md)

> **`v0.0.4` 实用性打磨 · 审计** — ① 只读的 ColorOS **快速冻结（`com.oplus.athena`）状态标签**（仅在有 su 时读取 `pm list packages -d/-e` → **已启用 / 已停用 / 未确认**，绝不自动更改），② 追踪列表 **JSON 备份与恢复**（`TrackerBackup`，复制粘贴，合并 / 覆盖），③ 每个应用的 **“通知检查全部完成”徽章** 与 **全部 / 需要检查** 筛选，以及审计修复：损坏 APK 的 `InstallCheck.CORRUPT` 清理、`REQUEST_INSTALL_PACKAGES` 往返顺序、磁贴感知外部 ADB 更改（`refreshFromSuIfStale`）、360dp 图标名称换行、统一的“需要检查”规则与仅统计已安装应用的总数。

## v0.0.4 变更

- **只读的快速冻结（`com.oplus.athena`）状态标签**：`COLOROS TIPS` 卡片仅在有 su（临时 root）时读取 `pm list packages -d com.oplus.athena` / `pm list packages -e com.oplus.athena`，显示**已启用** / **已停用** / **未确认**。PadGuard 绝不自动启用或停用 Athena，关闭/恢复命令仍只提供复制按钮；没有 su 时显示**未确认**和说明。
- **追踪应用列表 JSON 备份与恢复（`TrackerBackup`）**：[复制列表备份] 复制 `{"app":"PadGuard","type":"tracked_apps","version":1,"packages":[...]}`；粘贴到输入框并点按 [恢复粘贴的列表]，在不透明确认对话框中选择 [合并] 或 [覆盖]。支持 JSON 数组、换行/逗号列表和 `pm list packages` 输出；无效项会被跳过并计数。
- **完成徽章 + 快速筛选**：同时满足电池优化豁免与通知允许的应用显示 `✓ 通知检查全部完成` 徽章；摘要标签下的 **[全部 N] / [需要检查 M]** 切换只显示仍需检查的应用。“需要检查”统一使用一条规则（`TrackerApps.needsAttention`：受限、被屏蔽或需确认），摘要总数只统计已安装的追踪应用。
- **修复**：Android 无法解析的 APK（`getPackageArchiveInfo == null`）以前被当作“未知”直接交给安装器 → 现在为 `InstallCheck.CORRUPT`（删除文件、清空 pending 槽位并弹出说明）；`onResume` 先协调更新状态再检查 pending 安装；“最新版本”文案改用已安装版本与最新标签中较高者（`AppUpdater.upToDateVersion`）；熄屏时用 ADB 修改 `device_config` 后磁贴仍显示旧缓存 → 打开面板且缓存过期时进行只读 su 重新探测（`PhantomTileService.refreshFromSuIfStale`）；360dp 下俄语/泰语图标名称被截断 → 在窄 3 列网格中换成两行（`NarrowLayout.iconLabelWraps`）。
- **验证**: `sh tests/run-tests.sh` ALL TESTS PASSED — 11,333 项检查。发布说明: [docs/releases/v0.0.4.md](docs/releases/v0.0.4.md)

## 功能

### 1) 子进程限制 — 快捷设置磁贴 + 一键切换

只在运行 iDroid 这类会派生数百个子进程的应用时解除 Android 的 32 个上限，平时再打开——直接从**快捷设置磁贴**切换。

| 磁贴显示 | 含义 |
|---|---|
| **限制已解除**（激活） | `settings_enable_monitor_phantom_procs = 0` 或 `max_phantom_processes` 无限制 |
| **限制已开启**（未激活） | Android 默认值（每个应用 32 个子进程）生效 |
| **需要权限**（不可用） | PadGuard 还没有 ADB 权限或 Root |

- **读取的值（如实）**
  - `Settings.Global` `settings_enable_monitor_phantom_procs` — 与开发者选项“停用子进程限制”写入的键完全相同（Android 12L+）。`0` = 解除，`1` 或未设置 = 限制。
  - `DeviceConfig` `activity_manager max_phantom_processes` — AOSP 默认 32，无限制为 `2147483647`。部分中国 ROM 中上面的键为 `null`，只使用这个值。读写它需要 shell（ADB）或 `su`。
  - 任一机制解除即判定为“限制已解除”；读不到的值显示“需要确认”，绝不猜测。
- **切换方式（三层，绝不造假）**
  1. **有 `WRITE_SECURE_SETTINGS`** → 通过 `Settings.Global.putInt()` 写入并**重新读取验证**，无需 root。
  2. **没有但有 `su`（临时 root）** → 执行 `settings put global settings_enable_monitor_phantom_procs <0|1>` 以及 `device_config put/delete activity_manager max_phantom_processes`，每条命令 8 秒超时，再重新读取验证。拒绝、超时、启动失败各有不同提示。
  3. **两者都没有** → 什么都不改，显示“需要权限（ADB 或 Root）”并提供**一键复制 ADB 命令**；点击磁贴会打开应用内同一说明。
- **[守护 · 磁贴]** 标签页显示相同状态并可直接切换，切换后调用 `TileService.requestListeningState()` 立即刷新磁贴。
- `su` 始终在后台线程执行，不会卡住 UI 线程。

### 2) 中国版 ROM “通知守护”一键检查

只收集需要守护的应用（已安装时默认推荐：KakaoTalk `com.kakao.talk`、Baemin `com.sampleapp`、Gmail `com.google.android.gm`、PadCTS `dev.warage.padcts`、NextStop `dev.warage.nextstop`、PadLink `dev.warage.padlink`、iDroid 面板 `dev.idroid.panel`），并可按应用名或包名**搜索添加任意已安装应用**。

| 项目 | PadGuard 实际做的事 |
|---|---|
| 电池优化例外 | `PowerManager.isIgnoringBatteryOptimizations(pkg)` — 读取**真实值**（已豁免 / 有限制） |
| 通知状态 | `AppOpsManager.checkOpNoThrow("android:post_notification")` — 允许 / 已屏蔽 / **需要确认**（读不到时） |
| 电池设置 | 打开 `IGNORE_BATTERY_OPTIMIZATION_SETTINGS` 列表，失败则回退到应用信息 |
| 自动启动 | 从最新包开始尝试 10 个 ColorOS/OPlus 内部页面候选；都打不开则回退到应用信息并提示 |
| 通知设置 | `APP_NOTIFICATION_SETTINGS`（包名 + UID extras），失败则回退到应用信息 |
| 应用信息 | `APPLICATION_DETAILS_SETTINGS`（`package:` URI） |
| 最近任务锁定 | 无法读取 → 只作为**手动检查提示** |
| 快速冻结（`com.oplus.athena`） | 有 su 时只读 `pm list packages -d/-e` → **已启用 / 已停用 / 未确认**（命令仍手动复制） |

- **绝不编造。** ColorOS 的自动启动、最近任务锁定状态普通应用读不到，所以只标注“快捷入口 / 手动确认”。快速冻结仅在有 su 时读取软件包列表，显示已启用/已停用。
- **快速冻结状态（只读）**：`COLOROS TIPS` 卡片仅在有 su 时读取 `pm list packages -d/-e com.oplus.athena`，显示**已启用 / 已停用 / 未确认**；不会自动更改状态，关闭/恢复命令仍只提供复制按钮。
- 提供可复制的 ColorOS **最近任务锁定（锁）**步骤和**快速冻结（`com.oplus.athena`）**关闭/恢复命令。PadGuard **不会自动执行**这些命令。

### 3) 与 PadFont / PadCTS 相同的应用框架

- **背景**：只有纯中性纯色 — 浅色 `#F5F6F8`，深色 `#0E1014`（没有彩色渐变或光斑）。
- **底部胶囊**：3 个标签的 Liquid Glass 底栏 — **守护 · 磁贴** / **通知检查** / **设置 · 指南**。
- **两个独立透明度滑块**：底栏（`dock_glass_pct`，默认 35%）和卡片（`card_glass_pct`，默认 20%），100% 时真正通透。**所有弹窗/对话框与滑块无关，固定不透明（`DIALOG_PERCENT = 0`）**。
- **主题**：自动（跟随系统）/ 浅色 / 深色。
- **5 种应用图标**（`activity-alias` 切换，应用内顶部标志立即同步）：
  1. **经典守护** — 深色底 + 白色盾牌描边 + 蓝色闪电
  2. **纯黑** — 黑色底 + 白色盾牌 + 开关
  3. **极简白** — 浅色底 + 深色盾牌描边 + 蓝色开关
  4. **快捷磁贴** — 蓝色底 + 白色开关
  5. **通知守护** — 琥珀色底 + 白色铃铛 + 小盾牌徽章
- **应用内更新**：启动弹窗开关、每日自动检查、手动检查、`WaraGe/PadGuard` GitHub Releases APK + `.sha256` 的 SHA-256 校验、API 403 限流时回退到 `github.com/…/releases/latest` 302 跳转、安装前签名与版本兼容检查。
- **6 种语言**：한국어 · English · 中文 · 日本語 · Русский · ไทย（其他语言回退英文）。
- **清晰分区**：每个标签只负责一类工作，每张卡片都有自己的分区眉题（`PHANTOM PROCESS`、`ONE-TAP`、`ADB / ROOT`、`QUICK SETTINGS`、`NOTIFICATION GUARD`、`ADD APP`、`COLOROS TIPS`、`THEME`、`LIQUID GLASS · DOCK / CARD`、`LANGUAGE`、`APP ICON`、`UPDATE`、`GUIDE`）。按钮与行触摸区域 ≥ 48dp。

## 安装与使用

1. 从 [最新发布](https://github.com/WaraGe/PadGuard/releases/latest) 下载 `PadGuard-0.0.4.apk` 并安装（可用 `.sha256` 校验）。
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
3. **添加快捷设置磁贴**：下拉通知栏 → 编辑（铅笔）→ 长按 **PadGuard 子进程限制** 磁贴并拖到上方，即可在面板中直接开关。
4. 在 **[通知检查]** 中搜索添加应用，然后用 **[电池设置] · [自动启动] · [通知设置]** 打开对应页面并允许。

> 完全重启后临时 root 会消失。PadGuard 只在 `su` 可用时走 root 路径，否则使用 ADB 权限路径或显示说明。

## 权限（共 3 个）

| 权限 | 用途 |
|---|---|
| `INTERNET` | 应用内更新检查与下载（仅官方 GitHub Releases） |
| `REQUEST_INSTALL_PACKAGES` | 打开已下载更新 APK 的系统安装界面 |
| `WRITE_SECURE_SETTINGS` | 通过 ADB 授予一次（可选）；仅用于无需 root 修改 `settings_enable_monitor_phantom_procs`。不授予时可用临时 root（`su`） |

- 没有其他权限：`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`READ_LOGS`、`QUERY_ALL_PACKAGES`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`、无障碍、存储权限都没有。
- 按 Android 11+ 包可见性，应用列表只查询**带启动器图标的**应用以及 `<queries>` 中列出的包：`com.kakao.talk`、`com.sampleapp`、`com.google.android.gm`、`dev.warage.padcts`、`dev.warage.nextstop`、`dev.warage.padlink`、`dev.idroid.panel`，以及自动启动候选包（`com.oplus.battery`、`com.oplus.safecenter`、`com.coloros.safecenter`、`com.oppo.safe`、`com.oneplus.security`、`com.coloros.oppoguardelf`）。

## 如实的限制（尚未验证）

- **尚未在 OPD2515 · ColorOS 17 真机上验证。** 本次构建环境既没有加速模拟器（KVM），也没有连接的平板，所以实时 UI、磁贴显示和真实的 `su`/ADB 切换都未实测。
- ColorOS 17 的**快捷设置磁贴渲染**（标题/副标题/激活状态）以及磁贴内的 `su` 切换仍需真机确认。
- **ColorOS 自动启动页面候选**沿用 PadCTS v1.2 的同一模式；OPD2515 上哪个候选能实际打开需真机确认（都打不开则回退到应用信息）。
- 自动启动、最近任务锁定的**状态无法读取**（仅显示“快捷入口 / 手动确认”）；快速冻结仅在有 su 时通过 `pm list packages` 读取。
- 通知状态通过 `post_notification` app-op 读取，读不到的模式显示“需要确认”。
- ColorOS 17 上 `pm list packages -d/-e com.oplus.athena` 的实际输出、打开面板时磁贴的 su 重新探测（`refreshFromSuIfStale`）、360dp 两行图标名称与新的筛选/备份界面、损坏 APK 与 `REQUEST_INSTALL_PACKAGES` 往返仍待真机确认。
- `boot_count` 在 ColorOS 17 上是否每次重启递增、`device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests` 的实际输出与 `set_sync_disabled_for_tests persistent` 重启后是否保持、`dumpsys activity settings | grep max_phantom_processes` 在 ColorOS 17 的输出格式、[全部重新检查] 进度与 `onResume` 行为、磁贴 `onTileAdded`·双击闸门、自动主题切换中的 recreate 延后仍需实机确认。

## 构建与测试

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)，不使用 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# 桌面 JVM 测试（不需要 Android 设备）
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- 包名 `dev.warage.padguard` · `versionName 0.0.4` · `versionCode 4` · minSdk 28 · targetSdk 35 · 纯 Java。
- 测试：`PhantomProcessTest`（解析、判定、命令生成、超时/拒绝处理、磁贴映射、同步模式、开机时间戳/`boot_count`、按 SDK 的检查命令、`partialLiftOnly`、磁贴闸门、Athena 只读解析、`cacheFresh`、磁贴重新探测）· `TrackerTest`（追踪应用 CRUD、序列化、ColorOS 意图候选回退、`attentionFirst` 排序与删除索引映射、需要检查规则、`TrackerBackup` JSON 备份/恢复）· `LangTest`（6 种语言 334 键完整性、占位符一致、源键存在）· `UiModelTest`（标签、分区、`DIALOG_PERCENT=0`、中性背景、明暗对比、`dock_glass_pct 0/35/100` 与 `card_glass_pct 0/20/100` 对比、5 种图标一致、48dp 触控区域、5 个不透明对话框、7 个 README 链接一致、360/800dp 布局预算、`DeferredRecreate` 状态机）· `AppUpdaterTest`（403→302 回退、SHA-256、清单 3 个权限、损坏 APK `InstallCheck.CORRUPT`、`upToDateVersion`、pending 往返顺序）· `SliderTouchTest`（触控状态机、6dp 轨道）· `RootRunnerTest`（真实 `sh` 超时、孙进程管道、stdin 关闭）— 合计 **11,333 项检查**。
- 签名：APK Signature Scheme **v3-only** 专用密钥（`/workspace/padguard-keystore`，非公开）。

## 文件

- `docs/releases/v0.0.4.md` — 发布说明（大小、哈希、证书指纹、验证）
- `CHANGELOG.md` — 版本变更历史
- `docs/icon.png` — 默认图标预览

## 许可证

GPL-3.0-only。见 [LICENSE](LICENSE) 与 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
