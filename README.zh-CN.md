# PadGuard

[한국어](README.md) | [English](README.en.md) | 简体中文 | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[最新 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [更新日志](CHANGELOG.md) · [v0.2.0 发布说明](docs/releases/v0.2.0.md)

> **`v0.2.0` 一键完整 ADB 脚本 · Service Doctor 全部/需处理筛选 · Doze 通知测试 · 交叉安全审计** — Service Doctor 下方的[查看并复制完整 ADB 脚本]把检测到的 `! 需手动` 项处理命令、已安装追踪应用的保持命令和检查命令汇成一页（`AdbDoctor.fullScript` · `FullScript` · `showFullAdbScriptDialog` · `adb_full_btn`，CMD/PowerShell/Shell 芯片）。七行检查新增 `全部 7` / `需处理 N` 芯片（`ServiceDoctor.filterRows` · `attentionCount` · `doctor_filter_attention`），ADB 卡片新增深度 Doze 通知测试（`dozeTestScript` · `dozeForceIdle`）。审计修复了大写开头的密钥（`CAMEL_SECRET_PAIR`）、含全角空格的搜索（`searchQuery`）、无 su 的同步提示（`syncConfirmed`）和大数字版本比较（`compareDigitRuns`）。

## v0.2.0 变更

- **一键完整 ADB 脚本（`AdbDoctor.fullScript` · `FullScript` · `showFullAdbScriptDialog` · `adb_full_btn`）**：Service Doctor 检查清单下方的[查看并复制完整 ADB 脚本]打开不透明对话框，把检测到的 `! 需手动` 项的电脑 ADB 处理命令（权限授予、电池 `dumpsys deviceidle whitelist +…`、`cmd appops set … RUN_ANY_IN_BACKGROUND allow`、`am set-standby-bucket … active`）、每个已安装追踪应用的三行保持命令（`BatteryWhitelist.keepAliveScript`）和最后四行只读检查命令（`AdbDoctor.checkScript`）汇成一页并可[全部复制]。已确认的行（包括监控开关为 1）不会添加切换命令，粘贴不会意外解除限制；ADB 无法更改的手动项（厂商管理）只显示数量。CMD/PowerShell/Shell 芯片只切换管道检查行（`findstr`/`Select-String`/设备 `grep`）。PadGuard 不会执行。
- **Service Doctor `全部` / `需处理` 筛选芯片（`ServiceDoctor.filterRows` · `attentionCount` · `doctor_filter_attention` · `setDoctorFilter`）**：图例下方的两个芯片按顺序只显示非 `✓ 已确认` 的项（`! 需手动` + `? 未知`），保留 TalkBack `, 已选择` 状态并在旋转后保持。
- **自行发掘 — Doze 通知测试（`dozeTestScript` · `dozeForceIdle` · `dozeDeepState` · `dozeUnforce`）**：一次 `web_search` 因使用额度耗尽未发送，改从已整理的 Brevent·App Ops·DKMA Monster 深度 Doze 检查流程中借鉴。ADB / ROOT 卡片显示 `force-idle` · `get deep` · `unforce` 三行和[复制进入 Doze 命令]/[复制退出 Doze 命令]按钮（不放入完整脚本）。
- **交叉安全·解析审计（4 项）**：① `Diagnostic.CAMEL_SECRET_PAIR` 也遮盖 `AccessToken`·`ClientSecret` 等大写开头密钥 ② `TrackerApps.searchQuery` 折叠含全角空格的混合搜索词（`"kakao\u3000"`），使匹配与引用一致 ③ `ServiceDoctor.actionHint` 用 `syncConfirmed` 修正无 su 时同步项的“已确认”提示 ④ `AppUpdater.compareVersions` 用 `compareDigitRuns` 精确比较任意长度数字段（去除饱和），并将 `bad release tag` 错误折为一行。
- **验证**：`sh tests/run-tests.sh` ALL TESTS PASSED — 51,010 项检查（683 个字符串键 · `v020Features` · `v020Audit`）。发布说明：[docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)

## v0.1.19 变更

- **“先做这一步”一键处理方法 + 逐项快速复制（`ServiceDoctor.actionHint` · `hintActionable` · `doctor_hint_title` · `doctor_row_copy_btn` · `doctor_hint_copy_btn`）**：点按“先做这一步”或检查行会打开不透明对话框，显示该项确切的 ADB/系统处理方法（权限授予、监控开关、同步、电池、厂商三步骤、后台应用操作/待机桶）和固定的[复制处理方法]按钮；需要处理的项在文本列内有“复制命令”链接，PadGuard 不会执行这些命令。
- **诊断摘要加入上次检查与先做这一步（`ServiceDoctor.summaryReport`）**：[复制诊断摘要]在设备环境之外还加入与卡片相同的`上次检查 · 12-27 17:05`、重新检查提示和`先做这一步 · <标题>`，每行都会折叠并遮盖密钥，且不放入原始 `adb shell` 命令。
- **清除记录确认（`hist_clear_body_count`）**：清除状态变化记录时，确认窗口显示将删除的条数。
- **自行发掘基准功能 — 追踪应用保持命令（`BatteryWhitelist.keepAliveScript` · `buildKeepAliveSection`）**：借鉴 Monik·DKMA Monster 的“Allow”流程，通知标签为每个已安装的追踪应用生成三行只复制的命令：应用操作 allow、待机桶 active、Doze 白名单。
- **交叉安全与解析审计（5 项）**：① 遮盖下划线/连字符后缀片段及数组、camelCase 密钥（`CAMEL_SECRET_PAIR`）② 遮盖不再跨越换行（`\s*`/`\s+` 仅限空格/制表符）③ 拒绝空版本标签（`normalizeVersion` → `bad release tag`）④ `OemGuide.cleanRelease` 先验证整个标记再截为 12 字 ⑤ 仅含 Unicode 空白的搜索词视为空白（`TrackerApps.searchQuery`）。
- **验证**：`sh tests/run-tests.sh` ALL TESTS PASSED — 51,010 项检查（683 个字符串键 · `v020Features` · `v020Audit`）。发布说明：[docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)
## v0.1.18 变更

- **设备环境一行（`OemGuide.deviceLine` · `doctor_summary_device`）**：Service Doctor·厂商指南卡片和诊断摘要显示 `OPPO · ColorOS · Android 15 (API 35)` 一行，仅使用 OEM 名称、`Build.VERSION.RELEASE` 与 `Build.VERSION.SDK_INT`，不读取序列号·IMEI·账号·Android ID。版本值折叠为一行，只显示含数字的短版本标记（最多 12 字），缺失部分自动省略。
- **上次 [重新检查] 时间·24 小时“建议重新检查”（`ServiceDoctor.lastCheckLine` · `recheckNotice` · `doctor_last_check` · `doctor_stale_after`）**：[重新检查] 读取成功后保存 `doctor_last_check_ms` 并显示 `上次检查 · 12-27 17:05`，损坏的未来时间会夹到 `BackupStamp.MAX_AT_MS`。尚未检查或超过 24 小时时只加一行灰色“建议重新检查”提示（无警告弹窗）。
- **自行发掘基准功能 — “先做这一步”（`ServiceDoctor.nextStep` · `doctor_next_step`）**：借鉴 Shizuku+·DKMA Monster 的引导向导，按检查顺序用一行 `先做这一步 · <标题>` 指出第一个 `! 需手动`（否则第一个 `? 未知`）项。
- **交叉审计修正（4 项）**：① `AppUpdater` JSON 类型严格化 — 拒绝非字符串 `tag_name`·`name`·`body`·`html_url`·资源字段、非布尔 `prerelease`·`draft`（`"true"`·`1`）与非数组 `assets`（`strictBoolean`）② `1e999` 等无穷大数字以 `number out of range` 拒绝 ③ 搜索词中的换行·控制字符·U+2028·孤立代理导致 0 结果提示断行 → `TrackerApps.quoteQuery` 折叠后引用 ④ 损坏的 `boot_count`（-5）经 `GuardHistory.knownOf` → `decodeKnown` 往返变 null 导致变化检测重置。
- **验证**：`sh tests/run-tests.sh` ALL TESTS PASSED — 51,010 项检查（683 个字符串键 · `v020Features` · `v020Audit`）。发布说明：[docs/releases/v0.2.0.md](docs/releases/v0.2.0.md)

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
- **清晰分区**：每个标签只负责一类工作，每张卡片都有自己的分区眉题（`PHANTOM PROCESS`、`ONE-TAP`、`ADB / ROOT`、`QUICK SETTINGS`、`NOTIFICATION GUARD`、`ADD APP`、`COLOROS TIPS`、`THEME`、`LIQUID GLASS · DOCK / CARD`、`LANGUAGE`、`APP ICON`、`UPDATE`、`GUIDE`）。按钮为 38dp 紧凑胶囊（34–40dp），行触摸区域 ≥ 48dp。

## 安装与使用

1. 从 [最新发布](https://github.com/WaraGe/PadGuard/releases/latest) 下载 `PadGuard-0.2.0.apk` 并安装（可用 `.sha256` 校验）。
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
- `boot_count` 在 ColorOS 17 上是否每次重启递增、`device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests` 的实际输出与 `set_sync_disabled_for_tests persistent` 重启后是否保持、`adb shell "dumpsys activity settings | grep max_phantom_processes"` 在 ColorOS 17 的输出格式、[全部重新检查] 进度与 `onResume` 行为、磁贴 `onTileAdded`·双击闸门、自动主题切换中的 recreate 延后仍需实机确认。

- v0.0.5 同样尚未在真机验证：ColorOS 17 在 `adb shell dumpsys deviceidle whitelist +<pkg>` 后重启或更新是否重置、存在真实 DeviceConfig 覆盖时仅 ADB/su 切换的判定验证、`CACHE_EPOCH` 的磁贴探测与点击竞态，以及 360dp 下新白名单区块与详细备份原因布局。
- v0.0.6 同样尚未在真机验证：撤销 (-) 命令在 ColorOS 17 上是否真的从 Doze 白名单中移除条目、大型 200 HTML 回退 / `readHtmlTag` 在真实代理下是否工作、新的 3:1 非文本颜色在真机屏幕上是否清晰可辨、以及 360dp 下撤销开关与说明文字的换行。
- v0.0.7 同样尚未在真机验证：韩文/日文输入法组合输入时的搜索过滤与键盘保持、200 个应用的滚动与输入体验、360dp 下徽章换行、`presentDialog` 替换与 `onDestroy` 清理、磁贴解绑后的迟到回调与负向 root 探测的 `setRootStateIfEpoch` 竞态、Unicode 分隔符（`U+3000`、`、` 等）的剪贴板恢复。
- v0.0.9 同样尚未在真机验证：ColorOS 17 上的 SAF 文件选择界面与建议文件名、所选文档 Uri 的写入/读取、文件选择中旋转与返回、360dp 下两个新文件按钮和“刚刚检查”说明的换行、读取 4 MB 文件的体感。
- v0.1.0 同样尚未在真机验证：设置页 PadGuard 信息卡片的版本 pill、三个权限标签（360dp 换行）与 Athena 只读 pill，备份文件导出后的“已保存备份 · 追踪应用 N 个”提示条与说明（重建后保留），日夜切换时已打开对话框背景/文字/按钮颜色的即时变化，以及真实 GitHub 发布 HTML 上的注释与引号属性处理。
- v0.2.0 也尚未在实机验证：OPD2515 · ColorOS 17 上完整 ADB 脚本对话框（切换芯片后重新打开、滚动、横屏、复制按钮）、360dp 下 `全部`/`需处理` 芯片换行与筛选、Doze 测试的实际 `get deep` 输出以及粘贴完整脚本后的执行结果仍需实机确认。
- v0.1.19 也尚未在实机验证：OPD2515 · ColorOS 17 上从“先做这一步”/检查行打开的对话框（换行、复制按钮、横屏）、行内“复制命令”链接位置、摘要中的上次检查/先做这一步行、通知标签保持命令块的真实 ADB 结果、清除记录确认的条数显示仍需真机确认。
- v0.1.18 也尚未在实机验证：OPD2515 · ColorOS 17 上设备环境一行的实际显示（`Build.VERSION.RELEASE` 值与 360dp 换行）、[重新检查] 后 `doctor_last_check_ms` 保存与重启保持及 24 小时后的“建议重新检查”提示、“先做这一步”行的更新、0 结果原因句中的搜索词换行处理，以及严格化后的更新 JSON 解析器对真实 GitHub 响应的处理仍需实机确认。
- v0.1.17 也尚未在实机验证：OPD2515 · ColorOS 17 上 0 结果块的 [重置筛选和搜索] 操作与 360dp 换行（俄语·泰语）、恢复确认窗口 Diff 换行及是否与实际合并/覆盖结果一致、ADB 只读输出对照正常值标准，以及 Service Doctor 摘要标题的单个 v 和后台行 app-op 文案。
- v0.1.16 也尚未在实机上验证：OPD2515 · ColorOS 17 上 [复制诊断摘要] 的剪贴板内容与共享报告、各 CMD/PowerShell/Shell 芯片的 `dumpsys deviceidle whitelist` / `am get-standby-bucket` / `cmd appops get` 输出、手动执行恢复命令的结果、360dp 下俄语/泰语新文案换行与平板横屏 420dp 操作行。
- v0.1.15 也尚未在实机上验证：OPD2515 · ColorOS 17 上 Service Doctor 七项的真实数值（`RUN_ANY_IN_BACKGROUND` app-op、应用待机分组、电池优化豁免）、ColorOS 自启动/电池/应用信息候选画面能否真正打开与回退提示、360dp 下俄语/泰语 doctor 行与 OEM 正文换行、`?` 术语弹窗和更新后一次性新功能提示。
- v0.1.14 也尚未在实机上验证：OPD2515 · ColorOS 17 上重启或 Play 服务同步真的把监控开关恢复为 1 时的警告徽章、重新应用与复制命令，其他标签 `onResume` 时的监控开关比较，快捷设置磁贴的历史记录，360dp 下俄语/泰语徽章省略与历史卡片换行，以及 `CMD`/`PowerShell`/`Shell` 芯片复制的命令在真实终端中运行。
- v0.1.13 也尚未在实机上验证：OPD2515 · ColorOS 17 上 360dp 设置 5 组标题的两行换行（俄语/泰语）、420dp 宽屏操作行、应用打开时更改系统字体大小的实时重新适配（`refitTextSizes`）、0.85–1.15× 上限的实际体感，以及更新弹窗的按屏幕摘要上限。
- v0.1.10 也尚未在实机上验证：OPD2515 横屏时更新弹窗的标题、版本行和发布说明可见且可滚动，打开弹窗旋转时宽度（90%·最大 520dp）与高度预算重新计算，以及其余四个对话框的横屏显示。
- v0.1.9 也尚未在实机上验证：在只有 ADB 权限的 OPD2515 上点[解除限制]后的 `settings_enable_monitor_phantom_procs=0` 显示与 `guard_note_max32` 文案、Windows CMD 中带引号的 dumpsys 命令与 `findstr` 替代、360dp 手机·横屏·平板上五个对话框的滚动与底部按钮可见性（尤其更新说明较长时）、已打开的对话框旋转后宽度重算。
- v0.1.8 也尚未在实机上验证：TalkBack 将启用的筛选/排序芯片读作“……，已选择”（实际朗读）、`cache/updates` 中链接/硬链接被 `apkFileIntact`/`UpdateFileProvider.openFile`/`downloadToFile` 拒绝并清理、标签名含 `=` 或引号的畸形标签之后的 canonical 链接、损坏的 `backup_last_ms` 被限制为 2100-01-01。
- v0.1.7 也尚未在实机上验证：数量相同的换包后标题变为“有变更 — 请重新备份”、从 v0.1.6 升级后的无指纹印章按数量规则工作、磁贴“限制开启”后立即关闭面板时静默重读一次即恢复 `RESTRICTED`，以及真实 GitHub HTML 中数字字符引用属性的解码。
- v0.1.6 尚未在实机验证：“与现在相同”/“有变更 — 请重新备份”提示在 360 dp 的换行与增删追踪应用后立刻变化、读取途中点磁贴或旋转中切换时的 epoch 自愈重读、真实 GitHub 页面属性值中的 `<!--` 与 bogus 声明后的 canonical 链接。
- v0.1.5 同样尚未在真机验证：备份区“上次 JSON 备份”说明在 360dp 下的换行与重启后保留、关闭快捷设置面板后 `onWindowFocusChanged` 的安静重读与切换标签刷新、真实 GitHub 页面中含引号属性的 `attrStep` 处理与 `NOFOLLOW_LINKS` 拒绝、Android `su` 上的中断恢复。
- v0.1.4 同样尚未在真机验证：按原因汇总说明在 360dp 下的换行、旋转后 Guard 状态保持与旋转中备份结果只显示一次、存储停住时的 `backup_file_stalled` 提示。
- v0.1.3 同样尚未在真机验证：复制按钮变为 `✓ 복사됨` 并在 1.8 秒后恢复、剪贴板真实失败时的 `copy_failed_toast`、`cache/updates` 为符号链接时拒绝下载/安装/清理、超过六小时的孤儿 `.part` 的实际清理，以及与 Android 13+ 系统剪贴板提示的叠显。
- v0.1.2 同样尚未在真机验证：Guard 状态卡片的最近检查说明（显示、旋转保留、六种语言 360dp 换行）、su 切换期间关闭再打开面板时 `redrawAfterChange` 是否刷新新实例的标签/副标题，以及停住的流、内部 BOM 文件和真实 GitHub 页面上的 `--!>` 注释。
- v0.1.1 同样尚未在真机验证：Guard 一行快速检查徽章（两个按钮分别打开权限对话框 / 重新检查、六种语言在 360dp 的换行）、真实 GitHub 发布页（代理 200 HTML）上的空注释/CDATA/DOCTYPE 子集处理，以及含有错误类型值的偏好文件在启动时不再崩溃。

## 构建与测试

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0)，不使用 Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# 桌面 JVM 测试（不需要 Android 设备）
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- 包名 `dev.warage.padguard` · `versionName 0.2.0` · `versionCode 30` · minSdk 28 · targetSdk 35 · 纯 Java。
- 测试：`PhantomProcessTest`（解析、判定、命令生成、超时/拒绝处理、磁贴映射、同步模式、开机时间戳/`boot_count`、按 SDK 的检查命令、`partialLiftOnly`、磁贴闸门、Athena 只读解析、`cacheFresh`、磁贴重新探测、dumpsys 跳过非数字、切换判定、`CACHE_EPOCH`）· `TrackerTest`（追踪应用 CRUD、序列化、ColorOS 意图候选回退、`attentionFirst` 排序与删除索引映射、需要检查规则、`TrackerBackup` JSON 备份/恢复（schema/exportedAt、BOM、原因）、`BatteryWhitelist` ADB 批量命令）· `LangTest`（6 种语言 683 键完整性、占位符一致、源键存在）· `UiModelTest`（标签、分区、`DIALOG_PERCENT=0`、中性背景、明暗对比、`dock_glass_pct 0/35/100` 与 `card_glass_pct 0/20/100` 对比、5 种图标一致、38dp 紧凑按钮与 48dp 行、10 个不透明对话框、7 个 README 链接一致、360/800dp 布局预算、`DeferredRecreate` 状态机）· `AppUpdaterTest`（403→302 回退、SHA-256、清单 3 个权限、损坏 APK `InstallCheck.CORRUPT`、`upToDateVersion`、pending 往返顺序、HTML 200 回退 `tagFromHtml`、标签校验）· `SliderTouchTest`（触控状态机、6dp 轨道）· `RootRunnerTest`（真实 `sh` 超时、孙进程管道、stdin 关闭、20 MB stderr 洪流）— 合计 **51,010 项检查**。
- 签名：APK Signature Scheme **v3-only** 专用密钥（`/workspace/padguard-keystore`，非公开）。

## 文件

- `docs/releases/v0.2.0.md` — 发布说明（大小、哈希、证书指纹、验证）
- `CHANGELOG.md` — 版本变更历史
- `docs/icon.png` — 默认图标预览

## 许可证

GPL-3.0-only。见 [LICENSE](LICENSE) 与 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
