#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Generates src/dev/warage/padguard/Lang.java for PadGuard.

Shared UI strings (theme, liquid glass, language, icon, update) are carried over from PadFont's
six-language table so the family of apps speaks the same words; everything PadGuard-specific
(phantom-process protection, Quick Settings tile, ColorOS notification guard) is written here in
ko/en/zh/ja/ru/th.
"""
import ast
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PADFONT_LANG = Path("/workspace/padfont/src/dev/warage/padfont/Lang.java")

CARRY = """a11y_checking a11y_tap_recheck a11y_expanded a11y_collapsed cmd_launch_failed cmd_timeout
theme_to_light theme_to_dark status_overline status_title status_loading status_read_failed
done_title problem_title refresh refresh_desc btn_cancel btn_later icon_overline icon_title
icon_summary icon_selected_suffix icon_choose_suffix icon_label_suffix icon_selected_desc
icon_failed_title icon_launcher_delay icon_switched_toast lang_overline lang_title lang_summary
lang_auto settings_overline theme_title theme_summary theme_auto theme_auto_hint theme_dark
theme_light glass_dock_title glass_dock_summary glass_dock_scope glass_dock_slider_desc
glass_dock_hint glass_card_title glass_card_summary glass_card_scope glass_card_slider_desc
glass_card_hint glass_value glass_end_min glass_end_max update_overline update_title update_summary
update_launch_popup update_launch_popup_desc update_auto update_check_now update_checking
update_current update_last_checked update_never_checked update_up_to_date update_available_status
update_install_button update_close update_open_release_page update_blocked_title
update_sig_mismatch_text update_sig_mismatch_status update_downgrade_text update_downgrade_status
update_package_mismatch_text update_package_mismatch_status update_cache_missing update_no_installer
update_failed update_dialog_title update_dialog_versions update_dialog_notes_title
update_dialog_notes_empty update_now update_later update_downloading update_verifying
update_download_failed update_verify_failed update_no_asset update_need_install_permission
update_install_ready update_install_open_failed update_auto_off guide_link_copied""".split()

# key, ko, en, zh, ja, ru, th
NEW = [
    ("app_tagline",
     "자식 프로세스 제한 타일 · ColorOS 알림 점검. 임시 루팅(su) 또는 ADB 권한 한 번으로 동작해요.",
     "Child-process limit tile · ColorOS notification check. Works with temporary root (su) or a one-time ADB grant.",
     "子进程限制磁贴 · ColorOS 通知检查。临时 root（su）或一次 ADB 授权即可使用。",
     "子プロセス制限タイル · ColorOS 通知チェック。一時 root（su）または一度の ADB 許可で動作します。",
     "Плитка ограничения дочерних процессов · проверка уведомлений ColorOS. Работает с временным root (su) или после однократного разрешения ADB.",
     "ไทล์จำกัดโปรเซสลูก · ตรวจการแจ้งเตือน ColorOS ใช้ได้ด้วย root ชั่วคราว (su) หรืออนุญาต ADB ครั้งเดียว"),
    ("footer_credit",
     "GPL-3.0-only · UI 참고: wolfdate25/ember",
     "GPL-3.0-only · UI reference: wolfdate25/ember",
     "GPL-3.0-only · UI 参考：wolfdate25/ember",
     "GPL-3.0-only · UI 参考: wolfdate25/ember",
     "GPL-3.0-only · UI: wolfdate25/ember",
     "GPL-3.0-only · UI อ้างอิง: wolfdate25/ember"),

    # ---- tabs ----
    ("tab_guard", "보호 · 타일", "Guard · Tile", "守护 · 磁贴", "ガード · タイル", "Защита", "การ์ด · ไทล์"),
    ("tab_notify", "알림 점검", "Alerts · Check", "通知检查", "通知チェック", "Уведомления", "แจ้งเตือน"),
    ("tab_settings", "설정 · 가이드", "Settings · Guide", "设置 · 指南", "設定 · ガイド", "Настройки", "ตั้งค่า · คู่มือ"),

    ("page_guard_title", "자식 프로세스 제한", "Child-process limit", "子进程限制", "子プロセス制限", "Ограничение дочерних процессов", "การจำกัดโปรเซสลูก"),
    ("page_guard_summary",
     "iDroid 같은 앱을 켤 때만 제한을 풀고, 평소엔 다시 켜 둬요. 상단 빠른 설정 타일과 같은 상태를 보여줘요.",
     "Lift the limit only while using apps like iDroid, then turn it back on. This shows the same state as the Quick Settings tile.",
     "只在运行 iDroid 这类应用时解除限制，平时再打开。这里显示与快捷设置磁贴相同的状态。",
     "iDroid などのアプリを使うときだけ制限を解除し、普段は再びオンに戻します。クイック設定タイルと同じ状態を表示します。",
     "Снимайте ограничение только пока пользуетесь iDroid и подобными приложениями, а потом включайте обратно. Здесь то же состояние, что и на плитке быстрых настроек.",
     "ปลดการจำกัดเฉพาะตอนใช้แอปอย่าง iDroid แล้วเปิดกลับไว้ตามเดิม หน้านี้แสดงสถานะเดียวกับไทล์การตั้งค่าด่วน"),
    ("page_notify_title", "알림 점검", "Notification guard", "通知检查", "通知チェック", "Проверка уведомлений", "ตรวจการแจ้งเตือน"),
    ("page_notify_summary",
     "ColorOS 중국롬에서 알림이 끊기지 않게 지킬 앱만 모아서 점검해요. 읽을 수 있는 값은 실제로 확인하고, ColorOS 내부 설정은 바로가기로 안내해요.",
     "Keep only the apps whose alerts must not die on a China ColorOS ROM. Values Android lets us read are checked live; ColorOS-internal settings open through shortcuts.",
     "只收集不能断通知的应用来检查。Android 允许读取的值会实时确认，ColorOS 内部设置只会打开对应页面。",
     "中国版 ColorOS で通知を切らしたくないアプリだけを集めて確認します。Android が読める値は実際に確認し、ColorOS 内部の設定はショートカットで開きます。",
     "Собраны только приложения, чьи уведомления нельзя терять на китайской ColorOS. Доступные Android значения проверяются по-настоящему, а внутренние настройки ColorOS открываются по ярлыку.",
     "รวมเฉพาะแอปที่ห้ามพลาดการแจ้งเตือนบน ColorOS จีน ค่าที่ Android อ่านได้จะตรวจจริง ส่วนการตั้งค่าภายใน ColorOS จะเปิดผ่านทางลัด"),
    ("page_settings_title", "설정 · 가이드", "Settings · Guide", "设置 · 指南", "設定 · ガイド", "Настройки · руководство", "ตั้งค่า · คู่มือ"),
    ("page_settings_summary",
     "테마, 유리 투명도, 언어, 앱 아이콘, 업데이트와 사용 방법을 여기서 바꿔요.",
     "Change the theme, glass transparency, language, app icon, updates and read the guide here.",
     "在这里更改主题、玻璃透明度、语言、应用图标、更新并查看使用说明。",
     "テーマ・ガラスの透明度・言語・アプリアイコン・更新・使い方をここで変更できます。",
     "Здесь меняются тема, прозрачность стекла, язык, значок приложения и обновления, а также находится руководство.",
     "เปลี่ยนธีม ความโปร่งใสของแก้ว ภาษา ไอคอนแอป การอัปเดต และดูวิธีใช้ได้ที่นี่"),

    # ---- guard tab ----
    ("guard_overline", "PHANTOM PROCESS", "PHANTOM PROCESS", "PHANTOM PROCESS", "PHANTOM PROCESS", "PHANTOM PROCESS", "PHANTOM PROCESS"),
    ("guard_status_title", "지금 상태", "Current state", "当前状态", "現在の状態", "Текущее состояние", "สถานะตอนนี้"),
    ("guard_status_summary",
     "Android가 앱당 자식 프로세스를 몇 개까지 둘 수 있는지 보여줘요.",
     "Shows how many child processes Android lets each app keep.",
     "显示 Android 允许每个应用保留多少个子进程。",
     "Android が 1 つのアプリに許可している子プロセスの数を表示します。",
     "Показывает, сколько дочерних процессов Android разрешает держать каждому приложению.",
     "แสดงจำนวนโปรเซสลูกที่ Android อนุญาตให้แต่ละแอปเก็บไว้ได้"),
    ("guard_state_lifted", "제한 해제됨", "Limit lifted", "限制已解除", "制限解除済み", "Ограничение снято", "ปลดการจำกัดแล้ว"),
    ("guard_state_restricted", "제한 켜짐", "Limit on", "限制已开启", "制限オン", "Ограничение включено", "เปิดการจำกัดอยู่"),
    ("guard_state_unknown", "확인 필요", "Check needed", "需要确认", "要確認", "Нужна проверка", "ต้องตรวจสอบ"),
    ("guard_state_lifted_desc",
     "iDroid처럼 자식 프로세스가 많은 앱을 쓸 수 있어요. 다 쓰면 제한을 다시 켜 두면 배터리를 아껴요.",
     "Apps with many child processes, like iDroid, can run. Turn the limit back on when done to save battery.",
     "iDroid 这类需要大量子进程的应用可以运行。用完后重新开启限制更省电。",
     "iDroid のように子プロセスが多いアプリを使えます。使い終わったら制限を戻すと電池を節約できます。",
     "Приложения с большим числом дочерних процессов, например iDroid, могут работать. Включите ограничение обратно после использования, чтобы беречь батарею.",
     "ใช้แอปที่มีโปรเซสลูกมากอย่าง iDroid ได้ เมื่อใช้เสร็จแล้วเปิดการจำกัดกลับไว้จะประหยัดแบตเตอรี่"),
    ("guard_state_restricted_desc",
     "Android 기본값이에요. 앱당 자식 프로세스가 32개로 제한돼요.",
     "This is the Android default: each app is capped at 32 child processes.",
     "这是 Android 默认值：每个应用最多 32 个子进程。",
     "Android の既定値です。1 アプリあたり子プロセスは 32 個までに制限されます。",
     "Значение Android по умолчанию: каждое приложение ограничено 32 дочерними процессами.",
     "นี่คือค่าเริ่มต้นของ Android แต่ละแอปถูกจำกัดที่โปรเซสลูก 32 รายการ"),
    ("guard_state_unknown_desc",
     "설정 값을 읽지 못했어요. 아래 [권한과 명령]에서 ADB 또는 Root 권한을 확인해 주세요.",
     "The setting could not be read. Check ADB or root access under Permissions & commands below.",
     "无法读取该设置值。请在下方[权限与命令]中确认 ADB 或 Root 权限。",
     "設定値を読み取れませんでした。下の [権限とコマンド] で ADB または Root 権限を確認してください。",
     "Не удалось прочитать значение настройки. Проверьте права ADB или root в разделе «Права и команды» ниже.",
     "อ่านค่าตั้งค่าไม่ได้ กรุณาตรวจสอบสิทธิ์ ADB หรือ Root ในหัวข้อ [สิทธิ์และคำสั่ง] ด้านล่าง"),
    ("guard_detail_settings", "settings_enable_monitor_phantom_procs", "settings_enable_monitor_phantom_procs", "settings_enable_monitor_phantom_procs", "settings_enable_monitor_phantom_procs", "settings_enable_monitor_phantom_procs", "settings_enable_monitor_phantom_procs"),
    ("guard_detail_max", "device_config max_phantom_processes", "device_config max_phantom_processes", "device_config max_phantom_processes", "device_config max_phantom_processes", "device_config max_phantom_processes", "device_config max_phantom_processes"),
    ("guard_detail_method", "전환 방법", "Change method", "切换方式", "切り替え方法", "Способ переключения", "วิธีสลับ"),
    ("guard_val_off", "0 · 해제", "0 · lifted", "0 · 已解除", "0 · 解除", "0 · снято", "0 · ปลดแล้ว"),
    ("guard_val_on", "1 · 제한", "1 · limited", "1 · 限制", "1 · 制限", "1 · ограничено", "1 · จำกัด"),
    ("guard_val_unset", "미설정 (null)", "Not set (null)", "未设置（null）", "未設定（null）", "Не задано (null)", "ยังไม่ตั้งค่า (null)"),
    ("guard_val_unknown", "읽지 못함", "Not readable", "无法读取", "読み取り不可", "Не читается", "อ่านไม่ได้"),
    ("guard_val_unlimited", "%1$s · 무제한", "%1$s · unlimited", "%1$s · 无限制", "%1$s · 無制限", "%1$s · без лимита", "%1$s · ไม่จำกัด"),
    ("guard_val_limit", "%1$s · 제한", "%1$s · limited", "%1$s · 限制", "%1$s · 制限", "%1$s · ограничено", "%1$s · จำกัด"),
    ("guard_val_max_unset", "미설정 (기본 32)", "Not set (default 32)", "未设置（默认 32）", "未設定（既定 32）", "Не задано (по умолчанию 32)", "ยังไม่ตั้งค่า (ค่าเริ่มต้น 32)"),
    ("guard_val_max_unknown", "Root 필요 · 확인 불가", "Root needed · not readable", "需要 Root · 无法确认", "Root が必要 · 確認不可", "Нужен root · недоступно", "ต้องใช้ Root · ตรวจสอบไม่ได้"),
    ("guard_method_adb", "WRITE_SECURE_SETTINGS (ADB)", "WRITE_SECURE_SETTINGS (ADB)", "WRITE_SECURE_SETTINGS (ADB)", "WRITE_SECURE_SETTINGS (ADB)", "WRITE_SECURE_SETTINGS (ADB)", "WRITE_SECURE_SETTINGS (ADB)"),
    ("guard_method_root", "su (임시 루트)", "su (temporary root)", "su（临时 root）", "su（一時 root）", "su (временный root)", "su (root ชั่วคราว)"),
    ("guard_method_none", "권한 필요 (ADB 또는 Root)", "Permission needed (ADB or root)", "需要权限（ADB 或 Root）", "権限が必要（ADB または Root）", "Нужны права (ADB или root)", "ต้องมีสิทธิ์ (ADB หรือ Root)"),
    ("guard_toggle_overline", "ONE-TAP", "ONE-TAP", "ONE-TAP", "ONE-TAP", "ONE-TAP", "ONE-TAP"),
    ("guard_toggle_title", "빠른 전환", "Quick toggle", "快速切换", "クイック切替", "Быстрое переключение", "สลับเร็ว"),
    ("guard_toggle_summary",
     "버튼 한 번으로 자식 프로세스 제한을 켜거나 꺼요. 상단 빠른 설정 타일과 같은 값을 바꿔요.",
     "One tap turns the child-process limit on or off. It changes the same value as the Quick Settings tile.",
     "点一下即可开启或关闭子进程限制，修改的是与快捷设置磁贴相同的值。",
     "ボタン 1 回で子プロセス制限をオン／オフします。クイック設定タイルと同じ値を変更します。",
     "Одно нажатие включает или снимает ограничение дочерних процессов — это то же значение, что и на плитке быстрых настроек.",
     "แตะครั้งเดียวเพื่อเปิดหรือปิดการจำกัดโปรเซสลูก เป็นค่าเดียวกับไทล์การตั้งค่าด่วน"),
    ("guard_btn_lift", "제한 해제하기", "Lift the limit", "解除限制", "制限を解除", "Снять ограничение", "ปลดการจำกัด"),
    ("guard_btn_restrict", "제한 켜기", "Turn the limit on", "开启限制", "制限をオンに戻す", "Включить ограничение", "เปิดการจำกัด"),
    ("guard_btn_working", "적용 중…", "Applying…", "正在应用…", "適用中…", "Применение…", "กำลังใช้ค่า…"),
    ("guard_notice_lifted", "자식 프로세스 제한을 해제했어요.", "The child-process limit is lifted.", "已解除子进程限制。", "子プロセス制限を解除しました。", "Ограничение дочерних процессов снято.", "ปลดการจำกัดโปรเซสลูกแล้ว"),
    ("guard_notice_restricted", "자식 프로세스 제한을 다시 켰어요.", "The child-process limit is back on.", "已重新开启子进程限制。", "子プロセス制限をオンに戻しました。", "Ограничение дочерних процессов снова включено.", "เปิดการจำกัดโปรเซสลูกกลับแล้ว"),
    ("guard_toggle_tip",
     "iDroid를 켜기 전에 해제하고, 다 쓰고 나면 다시 켜 두면 배터리를 아껴요.",
     "Lift it before starting iDroid, then turn it back on when done to save battery.",
     "运行 iDroid 前解除，用完后重新开启可以省电。",
     "iDroid を起動する前に解除し、使い終わったら戻すと電池を節約できます。",
     "Снимите ограничение перед запуском iDroid и включите обратно после — так экономится батарея.",
     "ปลดก่อนเปิด iDroid แล้วเปิดกลับเมื่อใช้เสร็จ ช่วยประหยัดแบตเตอรี่"),
    ("guard_perm_overline", "ADB / ROOT", "ADB / ROOT", "ADB / ROOT", "ADB / ROOT", "ADB / ROOT", "ADB / ROOT"),
    ("guard_perm_title", "권한과 명령", "Permissions and commands", "权限与命令", "権限とコマンド", "Права и команды", "สิทธิ์และคำสั่ง"),
    ("guard_perm_summary",
     "ADB 권한을 한 번 허용해 두면 루트 없이 타일에서 바로 켜고 끌 수 있어요. 임시 루팅(su)이 있으면 권한 없이도 동작해요.",
     "Grant the ADB permission once and the tile toggles it without root. If temporary root (su) is available, it works without that permission too.",
     "一次性授予 ADB 权限后，无需 root 即可用磁贴直接开关。有临时 root（su）时无需该权限也能工作。",
     "ADB 権限を一度許可すれば、root なしでタイルから直接切り替えられます。一時 root（su）があれば権限なしでも動きます。",
     "Однократно выдайте разрешение ADB — и плитка будет переключать режим без root. При наличии временного root (su) это работает и без разрешения.",
     "อนุญาตสิทธิ์ ADB ครั้งเดียวก็สลับจากไทล์ได้โดยไม่ต้อง root ถ้ามี root ชั่วคราว (su) ก็ใช้ได้โดยไม่ต้องให้สิทธิ์นี้"),
    ("guard_perm_adb", "WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS"),
    ("guard_perm_root", "su (임시 루트)", "su (temporary root)", "su（临时 root）", "su（一時 root）", "su (временный root)", "su (root ชั่วคราว)"),
    ("pill_granted", "허용됨", "Granted", "已允许", "許可済み", "Разрешено", "อนุญาตแล้ว"),
    ("pill_needed", "필요", "Needed", "需要", "必要", "Нужно", "ต้องให้สิทธิ์"),
    ("pill_root_ok", "사용 가능", "Available", "可用", "利用可能", "Доступно", "ใช้ได้"),
    ("pill_root_no", "없음", "Unavailable", "不可用", "利用不可", "Недоступно", "ไม่มี"),
    ("pill_unknown", "확인 중…", "Checking…", "检查中…", "確認中…", "Проверка…", "กำลังตรวจสอบ…"),
    ("guard_cmd_grant_label", "ADB 권한 부여 명령", "ADB grant command", "ADB 授权命令", "ADB 許可コマンド", "Команда выдачи разрешения ADB", "คำสั่งอนุญาต ADB"),
    ("guard_cmd_copy", "복사", "Copy", "复制", "コピー", "Копировать", "คัดลอก"),
    ("guard_cmd_copied", "명령을 복사했어요.", "Command copied.", "已复制命令。", "コマンドをコピーしました。", "Команда скопирована.", "คัดลอกคำสั่งแล้ว"),
    ("guard_cmd_direct_title", "ADB로 직접 켜고 끄기", "Toggle directly with ADB", "用 ADB 直接开关", "ADB で直接切り替える", "Переключение напрямую через ADB", "เปิด-ปิดโดยตรงด้วย ADB"),
    ("guard_cmd_copy_lift", "해제 명령 복사", "Copy lift command", "复制解除命令", "解除コマンドをコピー", "Копировать команду снятия", "คัดลอกคำสั่งปลด"),
    ("guard_cmd_copy_restrict", "제한 명령 복사", "Copy limit command", "复制限制命令", "制限コマンドをコピー", "Копировать команду ограничения", "คัดลอกคำสั่งจำกัด"),
    ("guard_cmd_grant_copied", "권한 명령을 복사했어요.", "Grant command copied.", "已复制授权命令。", "許可コマンドをコピーしました。", "Команда разрешения скопирована.", "คัดลอกคำสั่งอนุญาตแล้ว"),
    ("guard_cmd_caption",
     "PC에 USB로 연결한 뒤 한 번만 실행하면 돼요. PadGuard는 ADB 명령을 대신 실행하지 않고, 복사만 도와줘요.",
     "Connect to a PC over USB and run it once. PadGuard never runs ADB commands for you — it only helps you copy them.",
     "用 USB 连接电脑后只需运行一次。PadGuard 不会代你执行 ADB 命令，只帮你复制。",
     "PC と USB で接続して一度だけ実行してください。PadGuard は ADB コマンドを代行せず、コピーだけを手伝います。",
     "Подключите к ПК по USB и выполните один раз. PadGuard не запускает команды ADB за вас — только помогает их скопировать.",
     "เชื่อมต่อกับ PC ทาง USB แล้วรันครั้งเดียว PadGuard ไม่รันคำสั่ง ADB แทนให้ แค่ช่วยคัดลอก"),
    ("guard_dialog_perm_title", "권한이 필요해요 (ADB 또는 Root)", "Permission needed (ADB or root)", "需要权限（ADB 或 Root）", "権限が必要です（ADB または Root）", "Нужны права (ADB или root)", "ต้องมีสิทธิ์ (ADB หรือ Root)"),
    ("guard_dialog_perm_intro",
     "아래 명령을 PC의 ADB에서 한 번 실행하면 PadGuard가 루트 없이 제한을 바꿀 수 있어요. 또는 임시 루팅(su)이 켜져 있으면 PadGuard의 su 요청을 허용해 주세요.",
     "Run the command below once in ADB on a PC and PadGuard can change the limit without root. Or, if temporary root (su) is active, allow PadGuard's su request.",
     "在电脑的 ADB 中运行一次下面的命令，PadGuard 就能无需 root 更改限制。或者，如果临时 root（su）已开启，请允许 PadGuard 的 su 请求。",
     "PC の ADB で下のコマンドを一度実行すると、PadGuard は root なしで制限を変更できます。または一時 root（su）が有効なら PadGuard の su リクエストを許可してください。",
     "Выполните команду ниже один раз через ADB на ПК — и PadGuard сможет менять ограничение без root. Либо, если активен временный root (su), разрешите запрос su для PadGuard.",
     "รันคำสั่งด้านล่างหนึ่งครั้งใน ADB บน PC แล้ว PadGuard จะเปลี่ยนการจำกัดได้โดยไม่ต้อง root หรือถ้าเปิด root ชั่วคราว (su) อยู่ กรุณาอนุญาตคำขอ su ของ PadGuard"),
    ("guard_val_max_custom", "%1$s · 사용자 값", "%1$s · custom value", "%1$s · 自定义值", "%1$s · ユーザー値", "%1$s · своё значение", "%1$s · ค่ากำหนดเอง"),
    ("guard_note_both",
     "Android 12L+는 위 설정 값을, 일부 중국롬은 아래 device_config 값을 사용해요. 둘 중 하나만 해제여도 제한이 풀려요.",
     "Android 12L+ uses the setting above; some China ROMs use the device_config value below. The limit is lifted when either one is lifted.",
     "Android 12L+ 使用上面的设置值，部分中国 ROM 使用下面的 device_config 值。两者中任意一个解除即可解除限制。",
     "Android 12L+ は上の設定値を、一部の中国 ROM は下の device_config 値を使います。どちらか一方でも解除されていれば制限は外れます。",
     "Android 12L+ использует настройку выше, некоторые китайские прошивки — значение device_config ниже. Ограничение снято, если снято хотя бы одно из них.",
     "Android 12L+ ใช้ค่าตั้งค่าด้านบน ส่วน ColorOS จีนบางรุ่นใช้ค่า device_config ด้านล่าง ถ้าปลอดอย่างใดอย่างหนึ่งการจำกัดก็ถูกปลด"),
    ("guard_perm_needed_short",
     "이 기기에서는 아직 권한이 없어요. 버튼을 누르면 ADB 명령을 복사할 수 있는 안내가 열려요.",
     "PadGuard has no permission on this device yet. Tapping the button opens a guide with the ADB command to copy.",
     "此设备上还没有权限。点按按钮会打开可复制 ADB 命令的说明。",
     "この端末ではまだ権限がありません。ボタンを押すと ADB コマンドをコピーできる案内が開きます。",
     "На этом устройстве прав пока нет. Нажатие откроет подсказку с ADB-командой для копирования.",
     "อุปกรณ์นี้ยังไม่มีสิทธิ์ เมื่อแตะปุ่มจะมีคำแนะพร้อมคำสั่ง ADB ให้คัดลอก"),
    ("guard_cmd_direct_output",
     "해제: %1$s\n제한: %2$s",
     "Lift: %1$s\nLimit: %2$s",
     "解除：%1$s\n限制：%2$s",
     "解除: %1$s\n制限: %2$s",
     "Снять: %1$s\nВключить: %2$s",
     "ปลด: %1$s\nจำกัด: %2$s"),
    ("tip_athena_output",
     "끄기: %1$s\n되돌리기: %2$s",
     "Disable: %1$s\nRe-enable: %2$s",
     "关闭：%1$s\n恢复：%2$s",
     "オフ: %1$s\n戻す: %2$s",
     "Выключить: %1$s\nВернуть: %2$s",
     "ปิด: %1$s\nคืนค่า: %2$s"),
    ("tip_athena_su_note",
     "su(임시 루팅)에서는 'adb shell'을 빼고 pm disable-user --user 0 com.oplus.athena 만 실행해요.",
     "With su (temporary root), leave out 'adb shell' and run only pm disable-user --user 0 com.oplus.athena.",
     "在 su（临时 root）中去掉 'adb shell'，只运行 pm disable-user --user 0 com.oplus.athena。",
     "su（一時 root）では 'adb shell' を除いて pm disable-user --user 0 com.oplus.athena だけを実行します。",
     "В su (временный root) уберите 'adb shell' и выполните только pm disable-user --user 0 com.oplus.athena.",
     "ใน su (root ชั่วคราว) ให้ตัด 'adb shell' ออก แล้วรันเฉพาะ pm disable-user --user 0 com.oplus.athena"),
    ("notify_honest_title", "솔직한 안내", "Honest note", "如实说明", "正直な案内", "Честно", "คำชี้แจงตามจริง"),
    ("theme_overline", "THEME", "THEME", "THEME", "THEME", "THEME", "THEME"),
    ("glass_dock_overline", "LIQUID GLASS · DOCK", "LIQUID GLASS · DOCK", "LIQUID GLASS · DOCK", "LIQUID GLASS · DOCK", "LIQUID GLASS · DOCK", "LIQUID GLASS · DOCK"),
    ("glass_card_overline", "LIQUID GLASS · CARD", "LIQUID GLASS · CARD", "LIQUID GLASS · CARD", "LIQUID GLASS · CARD", "LIQUID GLASS · CARD", "LIQUID GLASS · CARD"),
    ("guard_dialog_copy_grant", "ADB 권한 명령 복사", "Copy ADB grant command", "复制 ADB 授权命令", "ADB 許可コマンドをコピー", "Копировать команду ADB", "คัดลอกคำสั่งอนุญาต ADB"),
    ("guard_dialog_close", "닫기", "Close", "关闭", "閉じる", "Закрыть", "ปิด"),
    ("guard_err_denied", "su 권한이 거부됐어요. KernelSU에서 PadGuard를 허용해 주세요.", "su was denied. Allow PadGuard in KernelSU.", "su 权限被拒绝。请在 KernelSU 中允许 PadGuard。", "su 権限が拒否されました。KernelSU で PadGuard を許可してください。", "В su отказано. Разрешите PadGuard в KernelSU.", "คำขอ su ถูกปฏิเสธ กรุณาอนุญาต PadGuard ใน KernelSU"),
    ("guard_err_timeout", "su 응답이 없어서 중단했어요 (시간 초과). 다시 시도해 주세요.", "su did not answer, so it was stopped (timeout). Please try again.", "su 没有响应，已中止（超时）。请重试。", "su の応答がないため中断しました（タイムアウト）。もう一度お試しください。", "su не ответил, операция остановлена (тайм-аут). Повторите попытку.", "su ไม่ตอบสนองจึงหยุดไว้ (หมดเวลา) กรุณาลองใหม่"),
    ("guard_err_launch", "su를 실행할 수 없어요. 임시 루팅이 켜져 있는지 확인해 주세요.", "Could not run su. Check that temporary root is active.", "无法运行 su。请确认临时 root 已开启。", "su を実行できません。一時 root が有効か確認してください。", "Не удалось запустить su. Проверьте, что временный root активен.", "รัน su ไม่ได้ กรุณาตรวจสอบว่าเปิด root ชั่วคราวอยู่"),
    ("guard_err_failed", "제한을 바꾸지 못했어요: %1$s", "Could not change the limit: %1$s", "无法更改限制：%1$s", "制限を変更できませんでした: %1$s", "Не удалось изменить ограничение: %1$s", "เปลี่ยนการจำกัดไม่สำเร็จ: %1$s"),
    ("guard_err_verify", "명령은 실행됐지만 값이 바뀌지 않았어요. ADB 권한이나 임시 루팅 상태를 확인해 주세요.", "The command ran but the value did not change. Check the ADB permission or temporary root.", "命令已执行但值没有变化。请确认 ADB 权限或临时 root 状态。", "コマンドは実行されましたが値が変わりませんでした。ADB 権限または一時 root の状態を確認してください。", "Команда выполнилась, но значение не изменилось. Проверьте разрешение ADB или временный root.", "รันคำสั่งแล้วแต่ค่าไม่เปลี่ยน กรุณาตรวจสอบสิทธิ์ ADB หรือสถานะ root ชั่วคราว"),
    ("guard_copied_toast", "복사했어요.", "Copied.", "已复制。", "コピーしました。", "Скопировано.", "คัดลอกแล้ว"),

    # ---- v0.0.2: DeviceConfig sync_disabled_for_tests ----
    ("guard_detail_sync", "device_config sync_disabled_for_tests", "device_config sync_disabled_for_tests", "device_config sync_disabled_for_tests", "device_config sync_disabled_for_tests", "device_config sync_disabled_for_tests", "device_config sync_disabled_for_tests"),
    ("guard_val_sync_none", "켜짐 (기본 · none)", "On (default · none)", "开启（默认 · none）", "オン（既定 · none）", "Вкл. (по умолчанию · none)", "เปิด (ค่าเริ่มต้น · none)"),
    ("guard_val_sync_until_reboot", "재부팅까지 막힘", "Blocked until reboot", "屏蔽至重启", "再起動まで遮断", "Заблокировано до перезагрузки", "บล็อกจนกว่าจะรีบูต"),
    ("guard_val_sync_persistent", "영구 고정 (persistent)", "Permanently blocked (persistent)", "永久固定（persistent）", "永続固定（persistent）", "Постоянно заблокировано (persistent)", "บล็อกถาวร (persistent)"),
    ("guard_val_sync_legacy", "막힘 (지속 여부 확인 불가)", "Blocked (mode unknown)", "已屏蔽（无法区分时长）", "遮断済み（持続可否は不明）", "Заблокировано (режим неизвестен)", "บล็อกอยู่ (แยกโหมดไม่ได้)"),
    ("guard_val_sync_unknown", "확인 필요", "Check needed", "需要确认", "要確認", "Нужна проверка", "ต้องตรวจสอบ"),
    ("guard_sync_note",
     "재부팅 몇 분 뒤 GMS(Play 서비스)가 device_config 값을 처음 상태로 되돌릴 수 있어요. 동기화를 막으면(persistent) 이 값이 유지돼요.",
     "A few minutes after a reboot, GMS (Google Play services) can reset the device_config value. Blocking sync (persistent) keeps the value fixed.",
     "重启几分钟后，GMS（Google Play 服务）可能把 device_config 值恢复原状。屏蔽同步（persistent）后该值会保持固定。",
     "再起動の数分後に GMS（Google Play 開発者サービス）が device_config の値を初期状態へ戻すことがあります。同期を遮断（persistent）すると値が維持されます。",
     "Через несколько минут после перезагрузки GMS (Сервисы Google Play) может сбросить значение device_config. Блокировка синхронизации (persistent) закрепляет его.",
     "หลังรีบูตไม่กี่นาที GMS (Google Play Services) อาจรีเซ็ตค่า device_config กลับเป็นค่าเริ่มต้น การบล็อกการซิงก์ (persistent) จะทำให้ค่านี้อยู่คง"),
    ("guard_sync_btn_persist", "동기화 영구히 막기", "Block sync permanently", "永久屏蔽同步", "同期を永久に遮断", "Заблокировать синхронизацию навсегда", "บล็อกการซิงก์ถาวร"),
    ("guard_sync_btn_restore", "동기화 다시 켜기", "Turn sync back on", "重新开启同步", "同期を再びオンにする", "Снова включить синхронизацию", "เปิดการซิงก์กลับ"),
    ("guard_sync_need_root", "DeviceConfig 동기화는 su(임시 루팅) 또는 ADB로만 바꿀 수 있어요.", "DeviceConfig sync can only be changed with su (temporary root) or ADB.", "DeviceConfig 同步只能通过 su（临时 root）或 ADB 更改。", "DeviceConfig の同期は su（一時 root）または ADB でのみ変更できます。", "Синхронизацию DeviceConfig можно менять только через su (временный root) или ADB.", "การซิงก์ DeviceConfig เปลี่ยนได้ด้วย su (root ชั่วคราว) หรือ ADB เท่านั้น"),
    ("guard_sync_reset_title", "재부팅 후 값이 되돌아갈 수 있어요", "The value may reset after a reboot", "重启后该值可能被恢复", "再起動後に値が戻る可能性があります", "Значение может сброситься после перезагрузки", "ค่าอาจถูกรีเซ็ตหลังรีบูต"),
    ("guard_sync_reset_body",
     "동기화가 켜져 있으면 재부팅 몇 분 뒤 GMS가 max_phantom_processes를 초기화할 수 있어요. 아래 [동기화 영구히 막기]를 누르면 persistent로 고정해요.",
     "With sync on, GMS can reset max_phantom_processes a few minutes after a reboot. Tap [Block sync permanently] below to pin it with persistent.",
     "如果同步开启，GMS 可能在重启几分钟后重置 max_phantom_processes。点按下方[永久屏蔽同步]即可用 persistent 固定。",
     "同期がオンのままだと、再起動の数分後に GMS が max_phantom_processes を初期化することがあります。下の[同期を永久に遮断]を押すと persistent で固定できます。",
     "Пока синхронизация включена, GMS может сбросить max_phantom_processes через несколько минут после перезагрузки. Нажмите [Заблокировать синхронизацию навсегда] ниже, чтобы закрепить значение через persistent.",
     "ถ้าเปิดการซิงก์อยู่ GMS อาจรีเซ็ต max_phantom_processes หลังรีบูตไม่กี่นาที แตะ [บล็อกการซิงก์ถาวร] ด้านล่างเพื่อตรึงด้วย persistent"),
    ("guard_notice_sync_restored", "PadGuard가 막아 둔 DeviceConfig 동기화도 함께 되돌렸어요.", "The DeviceConfig sync block PadGuard applied was also restored.", "PadGuard 之前屏蔽的 DeviceConfig 同步也一并恢复了。", "PadGuard が遮断していた DeviceConfig 同期も一緒に戻しました。", "Блокировка синхронизации DeviceConfig, которую ставил PadGuard, тоже снята.", "คืนค่าการบล็อกการซิงก์ DeviceConfig ที่ PadGuard ตั้งไว้ให้ด้วยแล้ว"),
    ("guard_notice_sync_persisted", "DeviceConfig 동기화를 persistent로 고정했어요.", "DeviceConfig sync is now pinned with persistent.", "已用 persistent 固定 DeviceConfig 同步。", "DeviceConfig の同期を persistent で固定しました。", "Синхронизация DeviceConfig закреплена режимом persistent.", "ตรึงการซิงก์ DeviceConfig ด้วย persistent แล้ว"),
    ("guard_notice_sync_restored_now", "DeviceConfig 동기화를 다시 켰어요 (none).", "DeviceConfig sync is back on (none).", "已重新开启 DeviceConfig 同步（none）。", "DeviceConfig の同期を再びオンにしました（none）。", "Синхронизация DeviceConfig снова включена (none).", "เปิดการซิงก์ DeviceConfig กลับแล้ว (none)"),
    ("guard_cmd_sync_label", "DeviceConfig 동기화 (선택 · 재부팅 후 초기화 방지)", "DeviceConfig sync (optional · keeps the value after reboot)", "DeviceConfig 同步（可选 · 防止重启后被重置）", "DeviceConfig 同期（任意 · 再起動後の初期化を防止）", "Синхронизация DeviceConfig (необязательно · защита от сброса после перезагрузки)", "การซิงก์ DeviceConfig (ไม่บังคับ · กันรีเซ็ตหลังรีบูต)"),
    ("guard_cmd_sync_output",
     "막기: %1$s\n되돌리기: %2$s",
     "Block: %1$s\nRestore: %2$s",
     "屏蔽：%1$s\n恢复：%2$s",
     "遮断: %1$s\n戻す: %2$s",
     "Заблокировать: %1$s\nВернуть: %2$s",
     "บล็อก: %1$s\nคืนค่า: %2$s"),
    ("guard_cmd_copy_sync_persist", "동기화 막기 명령 복사", "Copy block-sync command", "复制屏蔽同步命令", "遮断コマンドをコピー", "Копировать команду блокировки", "คัดลอกคำสั่งบล็อกการซิงก์"),
    ("guard_cmd_copy_sync_restore", "동기화 되돌리기 명령 복사", "Copy restore-sync command", "复制恢复同步命令", "戻すコマンドをコピー", "Копировать команду возврата", "คัดลอกคำสั่งคืนค่าการซิงก์"),
    ("guard_cmd_sync_copied", "동기화 명령을 복사했어요.", "Copied the sync command.", "已复制同步命令。", "同期コマンドをコピーしました。", "Команда синхронизации скопирована.", "คัดลอกคำสั่งการซิงก์แล้ว"),
    ("sync_dialog_overline", "DEVICECONFIG SYNC", "DEVICECONFIG SYNC", "DEVICECONFIG SYNC", "DEVICECONFIG SYNC", "DEVICECONFIG SYNC", "DEVICECONFIG SYNC"),
    ("sync_dialog_persist_title", "DeviceConfig 동기화를 영구히 막을까요?", "Block DeviceConfig sync permanently?", "要永久屏蔽 DeviceConfig 同步吗？", "DeviceConfig の同期を永久に遮断しますか？", "Заблокировать синхронизацию DeviceConfig навсегда?", "บล็อกการซิงก์ DeviceConfig ถาวรหรือไม่?"),
    ("sync_dialog_persist_body",
     "테스트용 전역 스위치라 기기 전체의 DeviceConfig 동기화를 꺼요. 재부팅 후에도 max_phantom_processes 값이 GMS에 덮이지 않아요. 대신 다른 Android 설정의 자동 복구(RescueParty·롤백)가 막힐 수 있으니 OS 업데이트 전에는 [동기화 다시 켜기]로 되돌려 주세요.",
     "This is a device-wide test switch: it turns off DeviceConfig sync for the whole device, so max_phantom_processes is no longer overwritten by GMS after a reboot. In exchange, Android's automatic recovery (RescueParty, rollback) of other settings can be blocked, so turn it back on before an OS update.",
     "这是测试用全局开关，会关闭整台设备的 DeviceConfig 同步：重启后 max_phantom_processes 不再被 GMS 覆盖。但其他 Android 设置的自动恢复（RescueParty、回滚）可能被阻止，升级系统前请用[重新开启同步]恢复。",
     "テスト用の全体スイッチで、端末全体の DeviceConfig 同期をオフにします。再起動後も max_phantom_processes が GMS に上書きされなくなります。代わりに他の Android 設定の自動復旧（RescueParty・ロールバック）が止まることがあるため、OS 更新の前には[同期を再びオンにする]で戻してください。",
     "Это общесистемный тестовый переключатель: он отключает синхронизацию DeviceConfig для всего устройства, и после перезагрузки max_phantom_processes больше не перезаписывается GMS. Зато может остановиться автоматическое восстановление (RescueParty, откат) других настроек Android — перед обновлением ОС верните [Снова включить синхронизацию].",
     "นี่คือสวิตช์ทดสอบระดับอุปกรณ์ จะปิดการซิงก์ DeviceConfig ทั้งเครื่อง ทำให้ max_phantom_processes ไม่ถูก GMS เขียนทับหลังรีบูต แลกกับการที่ระบบกู้คืนอัตโนมัติ (RescueParty, rollback) ของการตั้งค่าอื่นอาจถูกบล็อก ก่อนอัปเดตระบบปฏิบัติการให้กด [เปิดการซิงก์กลับ] เพื่อคืนค่า"),
    ("sync_dialog_restore_title", "DeviceConfig 동기화를 다시 켤까요?", "Turn DeviceConfig sync back on?", "要重新开启 DeviceConfig 同步吗？", "DeviceConfig の同期を再びオンにしますか？", "Снова включить синхронизацию DeviceConfig?", "เปิดการซิงก์ DeviceConfig กลับหรือไม่?"),
    ("sync_dialog_restore_body",
     "동기화를 none으로 되돌려 기기 기본 상태로 돌려요. 그러면 재부팅 몇 분 뒤 GMS가 max_phantom_processes를 초기화할 수 있어요.",
     "This sets sync back to none, the device default. After a reboot, GMS may then reset max_phantom_processes a few minutes later.",
     "把同步恢复为 none 即设备默认状态。之后重启几分钟后，GMS 可能会把 max_phantom_processes 重置。",
     "同期を none（端末の既定）に戻します。その後は再起動の数分後に GMS が max_phantom_processes を初期化することがあります。",
     "Синхронизация вернётся к none — значению по умолчанию. После перезагрузки GMS снова сможет сбросить max_phantom_processes через несколько минут.",
     "ตั้งการซิงก์กลับเป็น none ซึ่งเป็นค่าเริ่มต้นของอุปกรณ์ หลังจากนั้น GMS อาจรีเซ็ต max_phantom_processes หลังรีบูตไม่กี่นาที"),
    ("sync_dialog_persist_ok", "고정하기", "Pin it", "固定", "固定する", "Закрепить", "ตรึงค่า"),
    ("sync_dialog_restore_ok", "되돌리기", "Restore", "恢复", "戻す", "Вернуть", "คืนค่า"),

    # ---- v0.0.2: 1-tap diagnostic report ----
    ("diag_btn_copy", "진단 복사", "Copy report", "复制诊断", "診断をコピー", "Копировать отчёт", "คัดลอกการวินิจฉัย"),
    ("diag_btn_share", "진단 공유", "Share report", "分享诊断", "診断を共有", "Поделиться отчётом", "แชร์การวินิจฉัย"),
    ("diag_copied", "진단 내용을 복사했어요.", "Diagnostic report copied.", "已复制诊断内容。", "診断内容をコピーしました。", "Диагностический отчёт скопирован.", "คัดลอกข้อมูลวินิจฉัยแล้ว"),
    ("diag_share_title", "PadGuard 진단 공유", "Share PadGuard diagnostic", "分享 PadGuard 诊断", "PadGuard の診断を共有", "Отправить отчёт PadGuard", "แชร์การวินิจฉัย PadGuard"),
    ("diag_caption", "상태·권한·동기화 값을 한 번에 복사해 문의나 디버깅에 써요.", "Copies the state, permissions and sync mode in one go for support or debugging.", "一次性复制状态、权限与同步模式，用于反馈或调试。", "状態・権限・同期モードをまとめてコピーし、問い合わせやデバッグに使えます。", "Копирует состояние, права и режим синхронизации одним текстом для обращения или отладки.", "คัดลอกสถานะ สิทธิ์ และโหมดซิงก์ไว้ในครั้งเดียว สำหรับสอบถามหรือแก้ไขข้อบกพร่อง"),

    # ---- v0.0.2: attention-first notify summary ----
    ("notify_summary_attention_label", "점검 필요", "Needs attention", "需要检查", "要確認", "Требуют внимания", "ต้องตรวจสอบ"),
    ("notify_summary_ok_label", "모두 준비됨", "All set", "全部就绪", "すべて準備完了", "Всё готово", "พร้อมทั้งหมด"),
    ("notify_summary_attention_pill", "%1$d / %2$d", "%1$d / %2$d", "%1$d / %2$d", "%1$d / %2$d", "%1$d / %2$d", "%1$d / %2$d"),
    ("notify_summary_ok_pill", "%1$d개", "%1$d apps", "%1$d 个", "%1$d 個", "%1$d прил.", "%1$d แอป"),
    ("notify_sort_caption", "점검이 필요한 앱(배터리 제한·알림 차단)을 위로 정렬했어요.", "Apps that need attention (battery limited or notifications blocked) are sorted to the top.", "需要检查的应用（电池受限或通知被屏蔽）已排到最上方。", "確認が必要なアプリ（バッテリー制限・通知ブロック）を上に並べました。", "Приложения, которым нужно внимание (ограничение батареи или заблокированные уведомления), подняты наверх.", "เรียงแอปที่ต้องตรวจสอบ (จำกัดแบตเตอรี่/บล็อกการแจ้งเตือน) ขึ้นบนสุดแล้ว"),

    # ---- tile guide ----
    ("tile_overline", "QUICK SETTINGS", "QUICK SETTINGS", "QUICK SETTINGS", "QUICK SETTINGS", "QUICK SETTINGS", "QUICK SETTINGS"),
    ("tile_guide_title", "빠른 설정 타일 추가", "Add the Quick Settings tile", "添加快捷设置磁贴", "クイック設定タイルを追加", "Добавьте плитку быстрых настроек", "เพิ่มไทล์การตั้งค่าด่วน"),
    ("tile_guide_summary",
     "상단 알림 패널을 내리면 있는 타일로 제한을 바로 껐다 켤 수 있어요.",
     "Toggle the limit right from the tile in the notification shade.",
     "在通知栏的磁贴上直接开关限制。",
     "通知パネルを下ろすと出るタイルから、制限をすぐ切り替えられます。",
     "Переключайте ограничение прямо с плитки в шторке уведомлений.",
     "สลับการจำกัดได้จากไทล์ในแผงการแจ้งเตือนโดยตรง"),
    ("tile_step1", "1. 화면 위에서 두 손가락으로 내려 빠른 설정 패널을 열어요.", "1. Swipe down with two fingers from the top to open Quick Settings.", "1. 从屏幕顶部用两根手指下滑打开快捷设置面板。", "1. 画面上部から 2 本指で下げてクイック設定パネルを開きます。", "1. Смахните двумя пальцами сверху вниз, чтобы открыть быстрые настройки.", "1. ปัดสองนิ้วจากด้านบนลงมาเพื่อเปิดแผงการตั้งค่าด่วน"),
    ("tile_step2", "2. 편집(연필) 아이콘을 누르고 타일 목록을 아래로 내려요.", "2. Tap the edit (pencil) icon and scroll the tile list down.", "2. 点按编辑（铅笔）图标并向下滚动磁贴列表。", "2. 編集（鉛筆）アイコンを押してタイル一覧を下へスクロールします。", "2. Нажмите значок редактирования (карандаш) и пролистайте список плиток вниз.", "2. แตะไอคอนแก้ไข (ดินสอ) แล้วเลื่อนรายการไทล์ลง"),
    ("tile_step3", "3. 'PadGuard 자식 프로세스 제한' 타일을 찾아 길게 눌러 위쪽으로 끌어다 놓아요.", "3. Find the 'PadGuard child-process limit' tile, then press and drag it up.", "3. 找到“PadGuard 子进程限制”磁贴，长按并拖到上方。", "3. 「PadGuard 子プロセス制限」タイルを見つけ、長押しして上へドラッグします。", "3. Найдите плитку «PadGuard: ограничение дочерних процессов» и перетащите её наверх.", "3. หาไทล์ 'PadGuard จำกัดโปรเซสลูก' แล้วกดค้างแล้วลากขึ้นด้านบน"),
    ("tile_step4", "4. 타일을 누르면 '제한 해제됨' / '제한 켜짐' / '권한 필요'가 바로 보여요.", "4. The tile shows 'Limit lifted' / 'Limit on' / 'Permission needed' at a glance.", "4. 磁贴上会直接显示“限制已解除”/“限制已开启”/“需要权限”。", "4. タイルには「制限解除済み」「制限オン」「権限が必要」がすぐ表示されます。", "4. На плитке сразу видно «Ограничение снято» / «Ограничение включено» / «Нужны права».", "4. บนไทล์จะเห็น 'ปลดการจำกัดแล้ว' / 'เปิดการจำกัดอยู่' / 'ต้องมีสิทธิ์' ทันที"),
    ("tile_note", "타일 상태는 패널을 열 때마다 새로 읽어요.", "The tile re-reads the live state every time the panel opens.", "每次打开面板时磁贴都会重新读取实时状态。", "タイルの状態はパネルを開くたびに読み直します。", "Плитка заново читает состояние при каждом открытии панели.", "ไทล์จะอ่านสถานะใหม่ทุกครั้งที่เปิดแผง"),
    ("tile_label", "자식 프로세스 제한", "Child-process limit", "子进程限制", "子プロセス制限", "Дочерние процессы", "จำกัดโปรเซสลูก"),
    ("tile_sub_lifted", "제한 해제됨", "Limit lifted", "限制已解除", "制限解除済み", "Ограничение снято", "ปลดการจำกัดแล้ว"),
    ("tile_sub_restricted", "제한 켜짐", "Limit on", "限制已开启", "制限オン", "Ограничение вкл.", "เปิดการจำกัดอยู่"),
    ("tile_sub_lifted_need_perm", "해제됨 · 권한 필요", "Lifted · permission needed", "已解除 · 需要权限", "解除済み · 権限が必要", "Снято · нужны права", "ปลดแล้ว · ต้องมีสิทธิ์"),
    ("tile_sub_restricted_need_perm", "제한 켜짐 · 권한 필요", "Limit on · permission needed", "限制已开启 · 需要权限", "制限オン · 権限が必要", "Вкл. · нужны права", "เปิดอยู่ · ต้องมีสิทธิ์"),
    ("tile_sub_need_perm", "권한 필요 (ADB/Root)", "Permission needed (ADB/root)", "需要权限（ADB/Root）", "権限が必要（ADB/Root）", "Нужны права (ADB/root)", "ต้องมีสิทธิ์ (ADB/Root)"),
    ("tile_sub_unknown", "확인 필요", "Check needed", "需要确认", "要確認", "Нужна проверка", "ต้องตรวจสอบ"),

    # ---- notify tab ----
    ("notify_overline", "NOTIFICATION GUARD", "NOTIFICATION GUARD", "NOTIFICATION GUARD", "NOTIFICATION GUARD", "NOTIFICATION GUARD", "NOTIFICATION GUARD"),
    ("notify_list_title", "지켜 볼 앱", "Apps to protect", "要守护的应用", "守るアプリ", "Защищаемые приложения", "แอปที่ต้องดูแล"),
    ("notify_list_summary",
     "알림이 끊기면 안 되는 앱만 모아 뒀어요. 배터리 최적화·알림 상태는 실제 값이고, 나머지는 바로가기로 열어요.",
     "Only the apps whose notifications must not drop. Battery and notification states are live values; the rest opens through shortcuts.",
     "只保留通知不能中断的应用。电池优化和通知状态是实际值，其余通过快捷入口打开。",
     "通知を切らしたくないアプリだけを並べています。バッテリー最適化・通知の状態は実際の値で、それ以外はショートカットで開きます。",
     "Только приложения, чьи уведомления нельзя терять. Состояние оптимизации батареи и уведомлений — настоящие значения, остальное открывается по ярлыкам.",
     "รวมเฉพาะแอปที่ห้ามพลาดการแจ้งเตือน สถานะแบตเตอรี่และสถานะการแจ้งเตือนเป็นค่าจริง ส่วนที่เหลือจะเปิดผ่านทางลัด"),
    ("notify_tracked_caption", "배터리 최적화 제외는 실제로 확인한 값이에요. 자동 시작은 ColorOS 내부 설정이라 화면만 열어 줘요.", "Battery-optimization exemption is a real live check. Auto-start is ColorOS-internal, so PadGuard only opens its screen.", "电池优化例外是实时检查值。自动启动是 ColorOS 内部设置，PadGuard 只为你打开对应页面。", "バッテリー最適化の除外は実際に確認した値です。自動起動は ColorOS 内部の設定なので、画面を開くだけです。", "Освобождение от оптимизации батареи проверяется по-настоящему. Автозапуск — внутренняя настройка ColorOS, поэтому открывается только её экран.", "การยกเว้นการเพิ่มประสิทธิภาพแบตเตอรี่ตรวจจากค่าจริง ส่วนการเริ่มอัตโนมัติเป็นการตั้งค่าภายใน ColorOS จึงเปิดหน้าให้เท่านั้น"),
    ("notify_empty_title", "아직 지켜 볼 앱이 없어요", "No apps to protect yet", "还没有要守护的应用", "守るアプリはまだありません", "Пока нет защищаемых приложений", "ยังไม่มีแอปที่ต้องดูแล"),
    ("notify_empty_text",
     "아래 [앱 추가]에서 앱을 검색해 더하거나, 기본 추천 앱을 불러와 주세요.",
     "Search and add apps under [Add app] below, or load the suggested apps.",
     "请在下方[添加应用]中搜索添加，或载入默认推荐应用。",
     "下の [アプリを追加] で検索して追加するか、おすすめのアプリを読み込んでください。",
     "Найдите и добавьте приложения в [Добавить приложение] ниже или загрузите рекомендуемые.",
     "ค้นหาและเพิ่มแอปใน [เพิ่มแอป] ด้านล่าง หรือโหลดแอปแนะนำ"),
    ("notify_btn_defaults", "기본 추천 앱 넣기", "Load suggested apps", "载入推荐应用", "おすすめアプリを読み込む", "Загрузить рекомендуемые", "โหลดแอปแนะนำ"),
    ("notify_added_toast", "%1$s 앱을 추가했어요.", "Added %1$s.", "已添加 %1$s。", "%1$s を追加しました。", "Добавлено: %1$s.", "เพิ่ม %1$s แล้ว"),
    ("notify_remove_desc", "%1$s 삭제", "Remove %1$s", "移除 %1$s", "%1$s を削除", "Убрать %1$s", "นำ %1$s ออก"),
    ("notify_remove_toast", "%1$s 앱을 목록에서 뺐어요.", "Removed %1$s from the list.", "已将 %1$s 从列表移除。", "%1$s をリストから外しました。", "%1$s убрано из списка.", "นำ %1$s ออกจากรายการแล้ว"),
    ("notify_not_installed", "설치 안 됨", "Not installed", "未安装", "未インストール", "Не установлено", "ยังไม่ได้ติดตั้ง"),
    ("notify_battery_exempt", "배터리 최적화 제외됨", "Battery optimization off", "已豁免电池优化", "バッテリー最適化 除外済み", "Без оптимизации батареи", "ยกเว้นการเพิ่มประสิทธิภาพแบตแล้ว"),
    ("notify_battery_limited", "배터리 최적화 제한 있음", "Battery optimization on", "电池优化限制中", "バッテリー最適化 制限あり", "Оптимизация батареи вкл.", "ถูกจำกัดโดยการเพิ่มประสิทธิภาพแบต"),
    ("notify_notif_allowed", "알림 허용됨", "Notifications allowed", "通知已允许", "通知 許可済み", "Уведомления разрешены", "อนุญาตการแจ้งเตือนแล้ว"),
    ("notify_notif_blocked", "알림 차단됨", "Notifications blocked", "通知已屏蔽", "通知 ブロック中", "Уведомления заблокированы", "การแจ้งเตือนถูกบล็อก"),
    ("notify_notif_unknown", "알림: 확인 필요", "Alerts: check needed", "通知：需要确认", "通知: 要確認", "Уведомления: нужна проверка", "การแจ้งเตือน: ต้องตรวจสอบ"),
    ("btn_battery", "배터리 설정", "Battery", "电池设置", "バッテリー設定", "Батарея", "ตั้งค่าแบตเตอรี่"),
    ("btn_autostart", "자동 시작", "Auto-start", "自动启动", "自動起動", "Автозапуск", "เริ่มอัตโนมัติ"),
    ("btn_notif", "알림 설정", "Notifications", "通知设置", "通知設定", "Уведомления", "ตั้งค่าการแจ้งเตือน"),
    ("btn_appinfo", "앱 정보", "App info", "应用信息", "アプリ情報", "О приложении", "ข้อมูลแอป"),
    ("notify_jump_fallback",
     "자동 시작 화면을 찾지 못해 앱 정보로 이동했어요. 거기서 [배터리]·[자동 시작]을 직접 찾아 주세요.",
     "The auto-start screen was not found, so App info opened instead. Look for [Battery] / [Auto-start] there.",
     "未找到自动启动页面，已打开应用信息。请在那里手动查找[电池]/[自动启动]。",
     "自動起動の画面が見つからなかったため、アプリ情報を開きました。そこで [バッテリー]・[自動起動] を探してください。",
     "Экран автозапуска не найден, поэтому открыто «О приложении». Найдите там [Батарея] / [Автозапуск].",
     "ไม่พบหน้าตั้งค่าการเริ่มอัตโนมัติ จึงเปิดข้อมูลแอปแทน กรุณาหา [แบตเตอรี่] / [เริ่มอัตโนมัติ] เองที่นั่น"),
    ("notify_jump_failed", "설정 화면을 열지 못했어요.", "Could not open the settings screen.", "无法打开设置页面。", "設定画面を開けませんでした。", "Не удалось открыть экран настроек.", "เปิดหน้าการตั้งค่าไม่สำเร็จ"),
    ("notify_footer_honest",
     "ColorOS의 자동 시작·최근 앱 잠금·빠른 동결 상태는 앱이 읽을 수 없어요. PadGuard는 값을 지어내지 않고 '바로가기 / 수동 확인'으로만 안내해요.",
     "ColorOS does not expose auto-start, recents-lock or fast-freeze state to apps. PadGuard never invents them and only offers shortcuts or manual checks.",
     "ColorOS 不会向应用公开自动启动、最近任务锁定、快速冻结的状态。PadGuard 不会编造数值，只会提供快捷入口或手动确认。",
     "ColorOS は自動起動・最近使ったアプリのロック・クイック凍結の状態をアプリに公開しません。PadGuard は値をでっち上げず、ショートカットか手動確認だけを案内します。",
     "ColorOS не раскрывает приложениям состояние автозапуска, блокировки в недавних и быстрой заморозки. PadGuard не выдумывает значения, а только даёт ярлыки или ручную проверку.",
     "ColorOS ไม่เปิดเผยสถานะเริ่มอัตโนมัติ ล็อกในแอปล่าสุด หรือการหยุดแข็งเร็วให้แอปเข้าถึง PadGuard จึงไม่แต่งค่าขึ้นเอง และให้เพียงทางลัดหรือการตรวจด้วยมือ"),
    ("notify_add_overline", "ADD APP", "ADD APP", "ADD APP", "ADD APP", "ADD APP", "ADD APP"),
    ("notify_add_title", "앱 추가", "Add an app", "添加应用", "アプリを追加", "Добавить приложение", "เพิ่มแอป"),
    ("notify_add_summary", "이 기기에 설치된 앱을 검색해서 지켜 볼 목록에 넣어요.", "Search the apps installed on this device and add them to the list.", "搜索本机已安装的应用并加入列表。", "この端末にインストールされたアプリを検索してリストに追加します。", "Найдите приложения, установленные на устройстве, и добавьте их в список.", "ค้นหาแอปที่ติดตั้งบนอุปกรณ์นี้แล้วเพิ่มเข้าสู่รายการ"),
    ("notify_search_hint", "앱 이름 또는 패키지 검색", "Search app name or package", "搜索应用名称或包名", "アプリ名またはパッケージを検索", "Поиск по названию или пакету", "ค้นหาชื่อแอปหรือแพ็กเกจ"),
    ("notify_search_empty", "앱 이름을 입력하면 바로 찾아요.", "Type an app name to find it right away.", "输入应用名称即可查找。", "アプリ名を入力するとすぐに見つかります。", "Введите название приложения, чтобы найти его.", "พิมพ์ชื่อแอปเพื่อค้นหาได้ทันที"),
    ("notify_search_none", "검색 결과가 없어요.", "No results.", "没有搜索结果。", "検索結果がありません。", "Ничего не найдено.", "ไม่พบผลการค้นหา"),
    ("notify_search_all_caption", "설치된 앱 %1$d개 중 일부만 보여요. 검색하면 더 정확히 찾을 수 있어요.", "Showing some of %1$d installed apps. Search to find one faster.", "仅显示已安装的 %1$d 个应用中的一部分。搜索可以更快找到。", "インストール済み %1$d 個のうち一部を表示しています。検索すると早く見つかります。", "Показана часть из %1$d установленных приложений. Поиск поможет найти быстрее.", "แสดงบางส่วนจาก %1$d แอปที่ติดตั้งไว้ ค้นหาเพื่อหเร็วขึ้น"),
    ("notify_add_btn", "추가", "Add", "添加", "追加", "Добавить", "เพิ่ม"),
    ("notify_already_added", "추가됨", "Added", "已添加", "追加済み", "Добавлено", "เพิ่มแล้ว"),
    ("notify_tips_overline", "COLOROS TIPS", "COLOROS TIPS", "COLOROS TIPS", "COLOROS TIPS", "COLOROS TIPS", "COLOROS TIPS"),
    ("notify_tips_title", "최근 앱 잠금 · 빠른 동결", "Recents lock · fast freeze", "最近任务锁定 · 快速冻结", "最近アプリのロック · クイック凍結", "Блокировка в недавних · быстрая заморозка", "ล็อกแอปล่าสุด · หยุดแข็งเร็ว"),
    ("notify_tips_summary", "ColorOS가 알림을 늦게 줄 때 챙겨 볼 세 가지예요. 화면에 보이는 값은 수동 확인이에요.", "Three things to check when ColorOS delays notifications. These are manual checks, not live readings.", "ColorOS 延迟通知时值得检查的三件事。这些需要手动确认，不是实时读数。", "ColorOS が通知を遅らせるときに確認したい 3 つです。画面の値は手動確認です。", "Три вещи, которые стоит проверить, если ColorOS задерживает уведомления. Это ручная проверка, а не живые данные.", "สามสิ่งที่ควรเช็กเมื่อ ColorOS ส่งการแจ้งเตือนช้า ค่าที่แสดงคือการตรวจด้วยมือ"),
    ("tip_lock_title", "최근 앱 잠금 (자물쇠)", "Lock in Recents (padlock)", "最近任务锁定（锁）", "最近アプリのロック（鍵）", "Блокировка в недавних (замок)", "ล็อกในแอปล่าสุด (แม่กุญแจ)"),
    ("tip_lock_body",
     "최근 앱 화면에서 앱 카드를 길게 누르고 [잠금]을 누르면 최근 앱 정리에서 지워지지 않아요. 카톡·메일·PadCTS·NextStop 같은 앱에 걸어 두세요. (수동 확인)",
     "In Recents, press and hold the app card and tap [Lock] so it survives clearing. Lock apps like KakaoTalk, Mail, PadCTS and NextStop. (Manual check)",
     "在最近任务界面长按应用卡片并点按[锁定]，清理时就不会被移除。给 KakaoTalk、邮件、PadCTS、NextStop 等应用加上锁定。（手动确认）",
     "最近使ったアプリでカードを長押しして [ロック] を押すと、一括消去でも残ります。カカオトーク・メール・PadCTS・NextStop などに掛けておきましょう。（手動確認）",
     "В недавних приложениях зажмите карточку и нажмите [Заблокировать], чтобы она не пропадала при очистке. Ставьте на KakaoTalk, почту, PadCTS и NextStop. (Ручная проверка)",
     "ในหน้าแอปล่าสุด กดค้างที่การ์ดแอปแล้วแตะ [ล็อก] แอปจะไม่หายเมื่อล้างรายการ ใช้กับ KakaoTalk เมล PadCTS และ NextStop (ตรวจด้วยมือ)"),
    ("tip_autostart_title", "자동 시작 허용", "Allow auto-start", "允许自动启动", "自動起動を許可", "Разрешить автозапуск", "อนุญาตเริ่มอัตโนมัติ"),
    ("tip_autostart_body",
     "위 앱 카드의 [자동 시작] 버튼으로 ColorOS 자동 시작 허용 목록에서 켜세요. (바로가기)",
     "Use the [Auto-start] button on each app card above to enable it in ColorOS's auto-start list. (Shortcut)",
     "使用上方应用卡片上的[自动启动]按钮，在 ColorOS 自动启动列表中开启。（快捷入口）",
     "上のアプリカードの [自動起動] ボタンで ColorOS の自動起動許可リストからオンにします。（ショートカット）",
     "Кнопка [Автозапуск] в карточке приложения выше открывает список автозапуска ColorOS. (Ярлык)",
     "ใช้ปุ่ม [เริ่มอัตโนมัติ] บนการ์ดแอปด้านบนเพื่อเปิดในรายการอนุญาตเริ่มอัตโนมัติของ ColorOS (ทางลัด)"),
    ("tip_athena_title", "빠른 동결 (com.oplus.athena)", "Fast freeze (com.oplus.athena)", "快速冻结（com.oplus.athena）", "クイック凍結（com.oplus.athena）", "Быстрая заморозка (com.oplus.athena)", "หยุดแข็งเร็ว (com.oplus.athena)"),
    ("tip_athena_body",
     "ColorOS의 Athena가 백그라운드 앱을 빠르게 동결하면 알림이 늦어질 수 있어요. 끄려면 아래 명령을 ADB 또는 su에서 직접 실행하세요. ColorOS의 빠른 동결 기능 전체가 꺼지니 필요할 때만 쓰세요.",
     "When ColorOS Athena fast-freezes background apps, notifications can arrive late. To turn it off, run the commands below yourself in ADB or su. This disables ColorOS fast-freeze altogether, so use it only if needed.",
     "ColorOS 的 Athena 快速冻结后台应用时，通知可能会延迟。要关闭，请在 ADB 或 su 中自行运行下面的命令。这会关闭 ColorOS 的整个快速冻结功能，请只在需要时使用。",
     "ColorOS の Athena がバックグラウンドアプリをクイック凍結すると通知が遅れることがあります。止めるには下のコマンドを ADB または su でご自身で実行してください。ColorOS のクイック凍結全体がオフになるので、必要なときだけ使ってください。",
     "Когда Athena в ColorOS быстро замораживает фоновые приложения, уведомления могут приходить с опозданием. Чтобы отключить, сами выполните команды ниже в ADB или su. Это отключает быструю заморозку ColorOS целиком, поэтому используйте только при необходимости.",
     "เมื่อ Athena ของ ColorOS หยุดแข็งแอปพื้นหลังเร็ว การแจ้งเตือนอาจมาช้า หากต้องการปิด ให้รันคำสั่งด้านล่างเองใน ADB หรือ su วิธีนี้ปิดการหยุดแข็งเร็วของ ColorOS ทั้งหมด ใช้เฉพาะเมื่อจำเป็น"),
    ("tip_athena_disable", "빠른 동결 끄기", "Disable fast freeze", "关闭快速冻结", "クイック凍結をオフ", "Отключить заморозку", "ปิดการหยุดแข็งเร็ว"),
    ("tip_athena_enable", "빠른 동결 되돌리기", "Re-enable fast freeze", "恢复快速冻结", "クイック凍結を戻す", "Вернуть заморозку", "คืนค่าการหยุดแข็งเร็ว"),
    ("tip_athena_copy", "빠른 동결 명령 복사", "Copy fast-freeze commands", "复制快速冻结命令", "クイック凍結コマンドをコピー", "Копировать команды заморозки", "คัดลอกคำสั่งหยุดแข็งเร็ว"),
    ("tip_athena_warn", "PadGuard는 이 명령을 자동으로 실행하지 않아요. 부작용을 확인한 뒤 직접 실행해 주세요.", "PadGuard never runs these commands automatically. Check the side effects and run them yourself.", "PadGuard 不会自动执行这些命令。请确认副作用后自行运行。", "PadGuard はこのコマンドを自動実行しません。影響を確認してからご自身で実行してください。", "PadGuard не запускает эти команды автоматически. Оцените последствия и выполните сами.", "PadGuard ไม่รันคำสั่งเหล่านี้เอง กรุณาตรวจผลข้างเคียงแล้วรันเอง"),
    ("tip_athena_copied", "빠른 동결 명령을 복사했어요.", "Fast-freeze commands copied.", "已复制快速冻结命令。", "クイック凍結コマンドをコピーしました。", "Команды заморозки скопированы.", "คัดลอกคำสั่งหยุดแข็งเร็วแล้ว"),

    # ---- guide ----
    ("guide_overline", "GUIDE", "GUIDE", "GUIDE", "GUIDE", "GUIDE", "GUIDE"),
    ("guide_title", "사용 방법과 한계", "How to use and limits", "使用方法与限制", "使い方と限界", "Как пользоваться и ограничения", "วิธีใช้และข้อจำกัด"),
    ("guide_summary", "처음 쓰는 분도 순서대로 따라 할 수 있게 정리했어요.", "Written so a first-time user can follow along step by step.", "整理成初次使用也能按顺序跟着做。", "初めての方でも順番に進められるようにまとめました。", "Расписано так, чтобы даже новичок всё сделал по шагам.", "เรียบเรียงให้ผู้ใช้ครั้งแรกทำตามได้ทีละขั้น"),
    ("guide_steps_title", "이렇게 써요", "How it works", "这样使用", "使い方", "Порядок действий", "วิธีใช้งาน"),
    ("guide_step1_title", "1. 자식 프로세스 제한 켜고 끄기", "1. Turn the child-process limit on and off", "1. 开关子进程限制", "1. 子プロセス制限をオン／オフ", "1. Включайте и снимайте ограничение", "1. เปิด-ปิดการจำกัดโปรเซสลูก"),
    ("guide_step1_body",
     "[보호 · 타일]에서 [제한 해제하기]를 누르면 끝이에요. 권한이 없으면 [권한과 명령] 카드의 ADB 명령을 PC에서 한 번 실행하거나, 임시 루팅(su)을 허용해 주세요.",
     "Tap [Lift the limit] on [Guard · Tile] and you're done. Without permission, run the ADB command from the Permissions card once on a PC or allow temporary root (su).",
     "在[守护 · 磁贴]中点按[解除限制]即可。没有权限时，请在电脑上运行一次[权限与命令]卡片中的 ADB 命令，或允许临时 root（su）。",
     "[ガード · タイル] で [制限を解除] を押せば完了です。権限がない場合は、[権限とコマンド] カードの ADB コマンドを PC で一度実行するか、一時 root（su）を許可してください。",
     "Нажмите [Снять ограничение] на вкладке [Защита] — готово. Без прав один раз выполните ADB-команду из карточки прав на ПК или разрешите временный root (su).",
     "แตะ [ปลดการจำกัด] ใน [การ์ด · ไทล์] ก็เสร็จ ถ้าไม่มีสิทธิ์ให้รันคำสั่ง ADB ในหัวข้อสิทธิ์บน PC หนึ่งครั้ง หรืออนุญาต root ชั่วคราว (su)"),
    ("guide_step2_title", "2. 빠른 설정 타일 달기", "2. Add the Quick Settings tile", "2. 添加快捷设置磁贴", "2. クイック設定タイルを追加", "2. Добавьте плитку быстрых настроек", "2. เพิ่มไทล์การตั้งค่าด่วน"),
    ("guide_step2_body",
     "알림 패널을 내려 편집(연필) → 'PadGuard 자식 프로세스 제한' 타일을 위로 끌어다 놓으세요. 이제 알림 패널에서 바로 껐다 켤 수 있어요.",
     "Open the notification shade → edit (pencil) → drag the 'PadGuard child-process limit' tile up. Now you can toggle it right from the shade.",
     "下拉通知栏 → 编辑（铅笔）→ 把“PadGuard 子进程限制”磁贴向上拖动。之后就能在通知栏直接开关。",
     "通知パネルを下ろして編集（鉛筆）→「PadGuard 子プロセス制限」タイルを上へドラッグします。これで通知パネルからすぐ切り替えられます。",
     "Откройте шторку → редактирование (карандаш) → перетащите плитку «PadGuard: ограничение дочерних процессов» наверх. Теперь её можно переключать прямо из шторки.",
     "เปิดแผงการแจ้งเตือน → แก้ไข (ดินสอ) → ลากไทล์ 'PadGuard จำกัดโปรเซสลูก' ขึ้นด้านบน ตอนนี้สลับได้จากแผงการแจ้งเตือนโดยตรง"),
    ("guide_step3_title", "3. 알림이 끊기는 앱 지키기", "3. Protect apps whose alerts drop", "3. 守护通知会断的应用", "3. 通知が途切れるアプリを守る", "3. Защитите приложения, у которых пропадают уведомления", "3. ดูแลแอปที่การแจ้งเตือนขาดหาย"),
    ("guide_step3_body",
     "[알림 점검]에서 앱을 검색해 추가하고, [배터리 설정]·[자동 시작]·[알림 설정] 버튼으로 해당 화면을 열어 허용해 주세요.",
     "On [Alerts · Check], search and add an app, then use [Battery], [Auto-start] and [Notifications] to open each screen and allow it.",
     "在[通知检查]中搜索并添加应用，再用[电池设置]、[自动启动]、[通知设置]按钮打开对应页面并允许。",
     "[通知チェック] でアプリを検索して追加し、[バッテリー設定]・[自動起動]・[通知設定] ボタンで各画面を開いて許可してください。",
     "На вкладке [Уведомления] найдите и добавьте приложение, затем кнопками [Батарея], [Автозапуск] и [Уведомления] откройте нужные экраны и разрешите.",
     "ใน [แจ้งเตือน] ค้นหาและเพิ่มแอป แล้วใช้ปุ่ม [ตั้งค่าแบตเตอรี่] [เริ่มอัตโนมัติ] [ตั้งค่าการแจ้งเตือน] เพื่อเปิดหน้าและอนุญาต"),
    ("guide_step4_title", "4. 테마·유리·아이콘 바꾸기", "4. Change theme, glass and icon", "4. 更改主题、玻璃与图标", "4. テーマ・ガラス・アイコンを変更", "4. Смените тему, стекло и значок", "4. เปลี่ยนธีม แก้ว และไอคอน"),
    ("guide_step4_body",
     "아래 설정에서 테마(자동/라이트/다크), 하단 바·카드 투명도, 언어, 앱 아이콘 5종을 바꿀 수 있어요. 아이콘은 앱 안 상단 로고도 바로 바뀌어요.",
     "Below you can change the theme (auto/light/dark), dock and card transparency, language and five app icons. The header logo inside the app switches instantly too.",
     "在下方设置中可以更改主题（自动/浅色/深色）、底栏与卡片透明度、语言和 5 种应用图标。应用内顶部标志也会立即切换。",
     "下の設定でテーマ（自動／ライト／ダーク）、下部バーとカードの透明度、言語、5 種類のアプリアイコンを変更できます。アイコンはアプリ内上部のロゴもすぐ切り替わります。",
     "Ниже можно сменить тему (авто/светлая/тёмная), прозрачность нижней панели и карточек, язык и один из пяти значков. Логотип в шапке приложения тоже меняется сразу.",
     "ด้านล่างเปลี่ยนธีม (อัตโนมัติ/สว่าง/มืด) ความโปร่งใสของแถบล่างและการ์ด ภาษา และไอคอนแอป 5 แบบได้ โลโก้ด้านบนในแอปจะเปลี่ยนตามทันที"),
    ("guide_perm_title", "권한 안내 (정확히 3개)", "Permissions (exactly three)", "权限说明（共 3 个）", "権限の説明（ちょうど 3 つ）", "Разрешения (ровно три)", "สิทธิ์ที่ใช้ (มี 3 รายการ)"),
    ("guide_perm_1", "INTERNET — 앱 내 업데이트 확인과 다운로드에만 사용해요.", "INTERNET — only for checking and downloading in-app updates.", "INTERNET — 仅用于检查并下载应用内更新。", "INTERNET — アプリ内アップデートの確認とダウンロードだけに使います。", "INTERNET — только для проверки и загрузки обновлений в приложении.", "INTERNET — ใช้เฉพาะตรวจและดาวน์โหลดอัปเดตในแอป"),
    ("guide_perm_2", "REQUEST_INSTALL_PACKAGES — 다운로드한 업데이트 APK의 설치 화면을 여는 데만 사용해요.", "REQUEST_INSTALL_PACKAGES — only to open the install screen for a downloaded update APK.", "REQUEST_INSTALL_PACKAGES — 仅用于打开已下载更新 APK 的安装界面。", "REQUEST_INSTALL_PACKAGES — ダウンロードした更新 APK のインストール画面を開くだけに使います。", "REQUEST_INSTALL_PACKAGES — только чтобы открыть экран установки скачанного APK обновления.", "REQUEST_INSTALL_PACKAGES — ใช้เฉพาะเปิดหน้าติดตั้ง APK อัปเดตที่ดาวน์โหลดมา"),
    ("guide_perm_3", "WRITE_SECURE_SETTINGS — ADB로 한 번 허용하면 루트 없이 자식 프로세스 제한을 바꿀 때만 사용해요. 허용하지 않아도 임시 루팅(su)으로 동작해요.", "WRITE_SECURE_SETTINGS — granted once via ADB; used only to change the child-process limit without root. Without it, temporary root (su) still works.", "WRITE_SECURE_SETTINGS — 通过 ADB 授予一次；仅用于无需 root 更改子进程限制。即使不授予，临时 root（su）也能工作。", "WRITE_SECURE_SETTINGS — ADB で一度許可すると、root なしで子プロセス制限を変えるときだけに使います。許可しなくても一時 root（su）で動きます。", "WRITE_SECURE_SETTINGS — выдаётся один раз через ADB и используется только для смены ограничения без root. Без него работает временный root (su).", "WRITE_SECURE_SETTINGS — อนุญาตครั้งเดียวทาง ADB ใช้เฉพาะเปลี่ยนการจำกัดโปรเซสลูกโดยไม่ต้อง root ถ้าไม่อนุญาตก็ใช้ root ชั่วคราว (su) ได้"),
    ("guide_perm_queries", "앱 목록은 런처가 있는 앱과 기본 추천 패키지만 조회해요(Android 11+ 패키지 가시성): com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel", "The app list only sees launchable apps plus the suggested packages (Android 11+ package visibility): com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel", "应用列表只查询带启动器的应用和默认推荐包（Android 11+ 包可见性）：com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel", "アプリ一覧はランチャーがあるアプリとおすすめパッケージだけを参照します（Android 11+ のパッケージ可視性）: com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel", "Список приложений видит только запускаемые приложения и рекомендованные пакеты (видимость пакетов Android 11+): com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel", "รายการแอปเห็นเฉพาะแอปที่มีไอคอนใน Launcher และแพ็กเกจแนะนำ (การมองเห็นแพ็กเกจ Android 11+): com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel"),
    ("guide_limit_title", "솔직한 한계", "Honest limits", "如实的限制", "正直な限界", "Честные ограничения", "ข้อจำกัดตามจริง"),
    ("guide_limit_body",
     "자동 시작·최근 앱 잠금·빠른 동결 상태는 ColorOS가 앱에 공개하지 않아 읽을 수 없어요(바로가기만 제공). OPD2515 ColorOS 17 실기기에서 타일 표시와 su/ADB 토글의 실동작은 아직 검증 전이에요.",
     "ColorOS does not expose auto-start, recents-lock or fast-freeze state, so PadGuard cannot read them (shortcuts only). On a physical OPD2515 running ColorOS 17 the tile rendering and the live su/ADB toggle have not been verified yet.",
     "ColorOS 不向应用公开自动启动、最近任务锁定、快速冻结的状态，因此无法读取（仅提供快捷入口）。在 OPD2515 ColorOS 17 真机上，磁贴显示和 su/ADB 实际切换尚未验证。",
     "自動起動・最近使ったアプリのロック・クイック凍結の状態は ColorOS がアプリに公開しないため読めません（ショートカットのみ）。OPD2515 ColorOS 17 の実機でのタイル表示と su/ADB の実動作はまだ未検証です。",
     "ColorOS не раскрывает приложениям состояние автозапуска, блокировки в недавних и быстрой заморозки, поэтому прочитать их нельзя (только ярлыки). На реальном OPD2515 с ColorOS 17 отображение плитки и переключение через su/ADB ещё не проверены.",
     "ColorOS ไม่เปิดเผยสถานะเริ่มอัตโนมัติ ล็อกในแอปล่าสุด หรือการหยุดแข็งเร็วให้แอป จึงอ่านไม่ได้ (ให้เฉพาะทางลัด) การแสดงไทล์และการสลับด้วย su/ADB บน OPD2515 ColorOS 17 จริงยังไม่ได้ตรวจสอบ"),
    ("guide_link_readme", "GitHub 저장소", "GitHub repository", "GitHub 仓库", "GitHub リポジトリ", "Репозиторий GitHub", "ที่เก็บ GitHub"),
    ("guide_link_releases", "최신 릴리스", "Latest release", "最新发布", "最新リリース", "Последний релиз", "รีลีสล่าสุด"),
    ("guide_link_padcts", "PadCTS 릴리스", "PadCTS release", "PadCTS 发布", "PadCTS リリース", "Релиз PadCTS", "รีลีส PadCTS"),

    # ---- five icon labels ----
    ("icon_classic", "클래식 가드", "Classic Guard", "经典守护", "クラシックガード", "Классика", "คลาสสิกการ์ด"),
    ("icon_mono", "모노 다크", "Mono Dark", "纯黑", "モノダーク", "Моно тёмный", "โมโนดาร์ก"),
    ("icon_white", "미니멀 화이트", "Minimal White", "极简白", "ミニマルホワイト", "Минимал белый", "มินิมอลไวต์"),
    ("icon_tile", "퀵 타일", "Quick Tile", "快捷磁贴", "クイックタイル", "Плитка", "ไทล์ด่วน"),
    ("icon_bell", "알림 가드", "Alert Guard", "通知守护", "通知ガード", "Страж уведомлений", "การ์ดแจ้งเตือน"),
]


OVERRIDE = {
    "update_sig_mismatch_text": (
        "update_sig_mismatch_text",
        "설치된 PadGuard와 내려받은 APK의 서명 키가 달라 안드로이드가 덮어쓰기 설치를 거부해요. 설정에서 기존 PadGuard를 삭제한 뒤 릴리스 페이지의 새 APK를 설치해 주세요. 다시 설치하면 앱 설정과 추적 중인 앱 목록이 초기화돼요.",
        "The installed PadGuard and the downloaded APK use different signing keys, so Android refuses to install over it. Uninstall the current PadGuard in Settings, then install the new APK from the release page. Reinstalling resets the app settings and tracked-app list.",
        "已安装的 PadGuard 与下载的 APK 签名密钥不同，Android 拒绝覆盖安装。请在设置中卸载现有 PadGuard，再从版本发布页安装新的 APK。重新安装后应用设置和跟踪的应用列表会重置。",
        "インストール済みの PadGuard とダウンロードした APK の署名キーが異なるため、Android が上書きインストールを拒否します。設定から現在の PadGuard をアンインストールし、リリースページの新しい APK をインストールしてください。再インストールするとアプリ設定と追跡中のアプリ一覧はリセットされます。",
        "Установленный PadGuard и скачанный APK подписаны разными ключами, поэтому Android отказывается устанавливать поверх. Удалите текущий PadGuard в настройках и установите новый APK со страницы релиза. После переустановки настройки приложения и список отслеживаемых приложений сбросятся.",
        "PadGuard ที่ติดตั้งอยู่กับ APK ที่ดาวน์โหลดมาใช้คีย์เซ็นชื่อคนละตัว Android จึงปฏิเสธการติดตั้งทับ กรุณาลบ PadGuard เดิมในการตั้งค่า แล้วติดตั้ง APK ใหม่จากหน้ารีลีส หลังติดตั้งซ้ำ การตั้งค่าแอปและรายการแอปที่ติดตามจะถูกรีเซ็ต",
    )
}


def load_padfont_rows():
    rows = {}
    for line in PADFONT_LANG.read_text(encoding="utf-8").splitlines():
        s = line.strip()
        if not (s.startswith('{"') and s.endswith("},")):
            continue
        try:
            vals = ast.literal_eval("[" + s[1:-2] + "]")
        except Exception:
            continue
        if len(vals) == 7:
            rows[vals[0]] = vals
    return rows


def esc(s):
    return s.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n")


def main():
    pf = load_padfont_rows()
    out = []
    missing = []
    seen = set()
    for k in CARRY:
        if k not in pf:
            missing.append(k)
            continue
        row = list(OVERRIDE[k]) if k in OVERRIDE else [r.replace("PadFont", "PadGuard") for r in pf[k]]
        out.append(row)
        seen.add(k)
    for row in NEW:
        if row[0] in seen:
            raise SystemExit("duplicate key: " + row[0])
        out.append(list(row))
        seen.add(row[0])
    if missing:
        raise SystemExit("missing carried keys: " + ", ".join(missing))

    for row in out:
        assert len(row) == 7, row[0]
        for v in row[1:]:
            assert v is not None and v.strip() != "", row[0]

    header = '''// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java localization for six UI languages (ko, en, zh, ja, ru, th).
// The theme / Liquid Glass / language / icon / update rows are shared with PadFont; the
// phantom-process protection, Quick Settings tile and ColorOS notification guard words are
// PadGuard's own.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Central string table for PadGuard's UI. No Android imports, so the whole lookup, locale matching
 * and stored-preference priority can be unit-tested on a desktop JVM.
 *
 * <p>Language rules:
 *
 * <ul>
 *   <li>A manual picker value stored in {@code SharedPreferences("ui").getString("lang")} always
 *       wins (one of {@code ko/en/zh/ja/ru/th}).
 *   <li>Missing, blank, {@code system} (auto) or unknown stored values follow the device locale.
 *   <li>Device locales map {@code ko}, {@code en}, {@code zh} (incl. zh-CN/zh-TW/zh-Hans/zh-Hant),
 *       {@code ja}, {@code ru} and {@code th} to their language; <b>every other locale falls back
 *       to English</b>.
 * </ul>
 */
public final class Lang {
  private Lang() {}

  public static final String KO = "ko";
  public static final String EN = "en";
  public static final String ZH = "zh";
  public static final String JA = "ja";
  public static final String RU = "ru";
  public static final String TH = "th";

  /** Picker value meaning "follow the device language". */
  public static final String AUTO = "system";

  /** SharedPreferences file and key holding the manual language selection. */
  public static final String PREFS = "ui";
  public static final String KEY = "lang";

  /** Supported language codes, in picker order. */
  public static final String[] CODES = {KO, EN, ZH, JA, RU, TH};

  /** Each language's own name, in the same order as {@link #CODES}. */
  public static final String[] NATIVE_NAMES = {"한국어", "English", "中文", "日本語", "Русский", "ไทย"};

  /** Fallback for unsupported device locales. */
  public static final String FALLBACK = EN;

  /** Active UI language. Defaults to Korean so desktop tests and pre-init calls stay Korean. */
  private static volatile String active = KO;

  /** Minimal SharedPreferences abstraction so the stored-selection priority is JVM-testable. */
  public interface Store {
    String read(String key, String fallback);

    void write(String key, String value);
  }

  /** key, ko, en, zh, ja, ru, th */
  private static final String[][] ROWS = {
'''
    body = []
    for row in out:
        cells = ", ".join('"' + esc(v) + '"' for v in row)
        body.append("      {" + cells + "},")
    footer = '''  };

  private static final Map<String, String[]> ROWS_BY_KEY;
  private static final Map<String, Map<String, String>> BY_LANG;
  private static final String[] ALL_KEYS;

  static {
    Map<String, String[]> byKey = new LinkedHashMap<>();
    Map<String, Map<String, String>> byLang = new LinkedHashMap<>();
    for (String code : CODES) byLang.put(code, new LinkedHashMap<String, String>());
    List<String> keys = new ArrayList<>();
    for (String[] row : ROWS) {
      String key = row[0];
      byKey.put(key, row);
      keys.add(key);
      for (int i = 0; i < CODES.length; i++) byLang.get(CODES[i]).put(key, row[i + 1]);
    }
    ROWS_BY_KEY = Collections.unmodifiableMap(byKey);
    Map<String, Map<String, String>> frozen = new LinkedHashMap<>();
    for (String code : CODES) frozen.put(code, Collections.unmodifiableMap(byLang.get(code)));
    BY_LANG = Collections.unmodifiableMap(frozen);
    ALL_KEYS = keys.toArray(new String[0]);
  }

  // ---------------------------------------------------------------- language selection

  public static String current() {
    return active;
  }

  /** Sets the active UI language; an unknown code falls back to English. */
  public static void setActive(String code) {
    String c = normalize(code);
    active = c == null ? FALLBACK : c;
  }

  /**
   * Normalizes a language code or locale tag to one of the six supported codes, or null when the
   * value is not one of them. {@code zh-CN}, {@code zh-TW}, {@code zh-Hans} etc. all map to
   * {@code zh}.
   */
  public static String normalize(String value) {
    if (value == null) return null;
    String t = value.trim().toLowerCase(Locale.ROOT).replace('_', '-');
    if (t.isEmpty()) return null;
    int sep = t.indexOf('-');
    String base = sep < 0 ? t : t.substring(0, sep);
    if ("ko".equals(base)) return KO;
    if ("en".equals(base)) return EN;
    if ("zh".equals(base)) return ZH;
    if ("ja".equals(base)) return JA;
    if ("ru".equals(base)) return RU;
    if ("th".equals(base)) return TH;
    return null;
  }

  /**
   * Maps a device locale tag to a supported language. Any locale outside the six supported ones
   * (including null or empty) always falls back to English.
   */
  public static String matchLocale(String deviceLocale) {
    String c = normalize(deviceLocale);
    return c == null ? FALLBACK : c;
  }

  /**
   * Resolves the UI language: a valid manual stored selection wins; missing, blank, {@code system}
   * or unknown values follow the device locale (which itself falls back to English).
   */
  public static String resolve(String storedPreference, String deviceLocale) {
    String manual = normalize(storedPreference);
    if (manual != null) return manual;
    return matchLocale(deviceLocale);
  }

  /** Picker value read from a store: one of the six codes, or {@link #AUTO}. */
  public static String selectedValue(Store store) {
    String raw = store == null ? null : store.read(KEY, AUTO);
    if (raw == null) return AUTO;
    String t = raw.trim();
    if (t.isEmpty() || AUTO.equalsIgnoreCase(t)) return AUTO;
    String code = normalize(t);
    return code == null ? AUTO : code;
  }

  /** Manual picker value wins; only {@code AUTO} (missing/blank/system/unknown) uses the device. */
  public static String resolveFrom(Store store, String deviceLocale) {
    if (store == null) return matchLocale(deviceLocale);
    String stored = selectedValue(store);
    if (AUTO.equals(stored)) return matchLocale(deviceLocale);
    return stored;
  }

  /** Stores a picker value: one of the six codes, or {@code system} for auto. */
  public static void saveSelection(Store store, String value) {
    if (store == null) return;
    String v = value == null ? "" : value.trim();
    if (AUTO.equalsIgnoreCase(v)) {
      store.write(KEY, AUTO);
      return;
    }
    String code = normalize(v);
    store.write(KEY, code == null ? AUTO : code);
  }

  /** The language name shown in the picker, in its own language; null for unknown codes. */
  public static String nativeName(String code) {
    String c = normalize(code);
    if (c == null) return null;
    for (int i = 0; i < CODES.length; i++) {
      if (CODES[i].equals(c)) return NATIVE_NAMES[i];
    }
    return null;
  }

  // ---------------------------------------------------------------- lookup

  /** Translated string in the active language. Unknown keys return the key itself. */
  public static String t(String key) {
    return t(active, key);
  }

  /** Translated string for an explicit language code (falls back to English, then the key). */
  public static String t(String lang, String key) {
    String c = normalize(lang);
    Map<String, String> m = BY_LANG.get(c == null ? FALLBACK : c);
    String v = m == null ? null : m.get(key);
    if (v == null) {
      Map<String, String> en = BY_LANG.get(FALLBACK);
      v = en == null ? null : en.get(key);
    }
    return v == null ? key : v;
  }

  /** Formats a translated pattern (indexed placeholders like {@code %1$s}) in the active language. */
  public static String f(String key, Object... args) {
    return format(active, key, args);
  }

  /** Formats a translated pattern for an explicit language. Never throws on bad placeholders. */
  public static String format(String lang, String key, Object... args) {
    String pattern = t(lang, key);
    if (args == null || args.length == 0) return pattern;
    try {
      return String.format(Locale.ROOT, pattern, args);
    } catch (RuntimeException e) {
      return pattern;
    }
  }

  /** Raw table value for a language (null when the key or language is unknown). Test helper. */
  public static String raw(String lang, String key) {
    String c = normalize(lang);
    Map<String, String> m = BY_LANG.get(c == null ? FALLBACK : c);
    return m == null ? null : m.get(key);
  }

  public static boolean hasKey(String key) {
    return key != null && ROWS_BY_KEY.containsKey(key);
  }

  public static int keyCount() {
    return ALL_KEYS.length;
  }

  public static String[] allKeys() {
    return ALL_KEYS.clone();
  }
}
'''
    dest = ROOT / "src/dev/warage/padguard/Lang.java"
    dest.write_text(header + "\n".join(body) + "\n" + footer, encoding="utf-8")
    print("wrote", dest, "keys:", len(out))


if __name__ == "__main__":
    main()
