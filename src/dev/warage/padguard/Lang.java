// SPDX-License-Identifier: GPL-3.0-only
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
      {"a11y_checking", ", 확인하는 중", ", checking", ", 检查中", ", 確認中", ", проверка", ", กำลังตรวจสอบ"},
      {"a11y_tap_recheck", ", 눌러서 다시 확인", ", tap to check again", ", 点按重新检查", ", タップして再確認", ", нажмите, чтобы проверить снова", ", แตะเพื่อตรวจสอบอีกครั้ง"},
      {"a11y_expanded", ", 펼쳐짐", ", expanded", ", 已展开", ", 展開済み", ", развёрнуто", ", ขยายแล้ว"},
      {"a11y_collapsed", ", 접힘", ", collapsed", ", 已折叠", ", 折りたたみ", ", свёрнуто", ", ย่อแล้ว"},
      {"cmd_launch_failed", "명령을 실행할 수 없어요.", "Could not run the command.", "无法执行命令。", "コマンドを実行できません。", "Не удалось выполнить команду.", "ไม่สามารถรันคำสั่งได้"},
      {"cmd_timeout", "명령이 응답하지 않아 시간 초과로 중단했어요.", "The command did not respond and was stopped after a timeout.", "命令无响应，已超时中止。", "コマンドが応答しないためタイムアウトで中断しました。", "Команда не отвечает, выполнение прервано по тайм-ауту.", "คำสั่งไม่ตอบสนอง จึงหยุดเพราะหมดเวลา"},
      {"theme_to_light", "라이트 테마로 전환", "Switch to light theme", "切换到浅色主题", "ライトテーマに切り替え", "Переключить на светлую тему", "เปลี่ยนเป็นธีมสว่าง"},
      {"theme_to_dark", "다크 테마로 전환", "Switch to dark theme", "切换到深色主题", "ダークテーマに切り替え", "Переключить на тёмную тему", "เปลี่ยนเป็นธีมมืด"},
      {"status_overline", "STATUS", "STATUS", "状态", "ステータス", "СТАТУС", "สถานะ"},
      {"status_title", "지금 상태", "Current status", "当前状态", "現在の状態", "Текущее состояние", "สถานะตอนนี้"},
      {"status_loading", "상태를 확인하는 중…", "Checking status…", "正在检查状态…", "状態を確認中…", "Проверка состояния…", "กำลังตรวจสอบสถานะ…"},
      {"status_read_failed", "상태 확인 실패", "Status check failed", "状态检查失败", "状態確認に失敗", "Не удалось проверить состояние", "ตรวจสอบสถานะไม่สำเร็จ"},
      {"done_title", "완료", "Done", "完成", "完了", "Готово", "เสร็จสิ้น"},
      {"problem_title", "문제가 생겼어요", "Something went wrong", "出现问题", "問題が発生しました", "Возникла проблема", "เกิดปัญหา"},
      {"refresh", "다시 확인", "Check again", "重新检查", "再確認", "Проверить снова", "ตรวจสอบอีกครั้ง"},
      {"refresh_desc", "전체 상태 다시 확인", "Re-check all status", "重新检查全部状态", "全体の状態を再確認", "Повторно проверить всё состояние", "ตรวจสอบสถานะทั้งหมดอีกครั้ง"},
      {"btn_cancel", "취소", "Cancel", "取消", "キャンセル", "Отмена", "ยกเลิก"},
      {"btn_later", "나중에", "Later", "稍后", "後で", "Позже", "ไว้ทีหลัง"},
      {"icon_overline", "ICON", "ICON", "图标", "アイコン", "ИКОНКА", "ไอคอน"},
      {"icon_title", "앱 아이콘", "App icon", "应用图标", "アプリアイコン", "Значок приложения", "ไอคอนแอป"},
      {"icon_summary", "런처와 앱 안 로고(상단 헤더)에 표시할 아이콘을 골라요. 누르면 바로 바뀝니다.", "Pick the icon shown in the launcher and inside the app (top header). Tap one to switch right away.", "选择显示在启动器和应用内（顶部标题栏）的图标。点按后立即更换。", "ランチャーとアプリ内（上部ヘッダー）に表示するアイコンを選びます。タップするとすぐに切り替わります。", "Выберите значок для лаунчера и внутри приложения (верхний заголовок). Нажатие сразу переключает его.", "เลือกไอคอนที่จะแสดงในตัวเรียกแอปและในแอป (ส่วนหัวด้านบน) แตะแล้วเปลี่ยนทันที"},
      {"icon_selected_suffix", ", 선택됨", ", selected", ", 已选择", ", 選択済み", ", выбрано", ", เลือกแล้ว"},
      {"icon_choose_suffix", ", 아이콘으로 선택", ", choose as icon", ", 选为图标", ", アイコンとして選択", ", выбрать как значок", ", เลือกเป็นไอคอน"},
      {"icon_label_suffix", "%1$s 아이콘", "%1$s icon", "%1$s 图标", "%1$s アイコン", "Значок %1$s", "ไอคอน %1$s"},
      {"icon_selected_desc", "선택됨", "Selected", "已选择", "選択済み", "Выбрано", "เลือกแล้ว"},
      {"icon_failed_title", "아이콘을 바꾸지 못했어요", "Could not change the icon", "无法更换图标", "アイコンを変更できませんでした", "Не удалось сменить значок", "เปลี่ยนไอคอนไม่ได้"},
      {"icon_launcher_delay", "일부 런처는 아이콘 반영까지 몇 초 걸릴 수 있어요.", "Some launchers may take a few seconds to show the new icon.", "部分启动器可能需要几秒钟才能显示新图标。", "一部のランチャーではアイコンの反映に数秒かかることがあります。", "Некоторые лаунчеры могут показывать новый значок с задержкой в несколько секунд.", "ตัวเรียกแอปบางตัวอาจใช้เวลาสองสามวินาทีกว่าจะแสดงไอคอนใหม่"},
      {"icon_switched_toast", "%1$s 아이콘으로 바꿨어요. 일부 런처는 반영까지 몇 초 걸릴 수 있어요.", "Switched to the %1$s icon. Some launchers may take a few seconds to update.", "已更换为%1$s图标。部分启动器可能需要几秒钟才能更新。", "%1$s アイコンに切り替えました。一部のランチャーは反映まで数秒かかることがあります。", "Значок изменён на «%1$s». Некоторые лаунчеры обновляются несколько секунд.", "เปลี่ยนเป็นไอคอน %1$s แล้ว ตัวเรียกแอปบางตัวอาจใช้เวลาสองสามวินาทีในการอัปเดต"},
      {"lang_overline", "LANGUAGE", "LANGUAGE", "语言", "言語", "ЯЗЫК", "ภาษา"},
      {"lang_title", "언어", "Language", "语言", "言語", "Язык", "ภาษา"},
      {"lang_summary", "앱에 표시할 언어를 골라요. 기기 언어를 따르거나 직접 고를 수 있어요.", "Choose the language for the app. Follow the device language or pick one yourself.", "选择应用显示语言。可跟随设备语言或自行选择。", "アプリの表示言語を選びます。端末の言語に従うか、自分で選べます。", "Выберите язык приложения. Можно следовать языку устройства или выбрать вручную.", "เลือกภาษาที่จะแสดงในแอป ใช้ตามภาษาของอุปกรณ์หรือเลือกเองก็ได้"},
      {"lang_auto", "자동 (기기 언어)", "Auto (device language)", "自动（设备语言）", "自動（端末の言語）", "Авто (язык устройства)", "อัตโนมัติ (ภาษาของอุปกรณ์)"},
      {"settings_overline", "SETTINGS", "SETTINGS", "设置", "設定", "НАСТРОЙКИ", "ตั้งค่า"},
      {"theme_title", "테마", "Theme", "主题", "テーマ", "Тема", "ธีม"},
      {"theme_summary", "다크 모드가 기본이에요. 라이트·다크를 직접 고르거나, 기기의 다크 모드 설정을 따라가는 자동을 선택할 수 있어요.", "Dark is the default. Pick light or dark yourself, or choose Auto to follow the device's dark-mode setting.", "默认为深色模式。可以手动选择浅色或深色，也可以选择跟随设备深色模式设置的自动。", "ダークモードが既定です。ライト・ダークを自分で選ぶか、端末のダークモード設定に従う自動を選べます。", "По умолчанию включена тёмная тема. Выберите светлую или тёмную сами либо «Авто», чтобы следовать настройке тёмной темы устройства.", "ค่าเริ่มต้นคือโหมดมืด เลือกสว่างหรือมืดเองได้ หรือเลือกอัตโนมัติเพื่อตามการตั้งค่าโหมดมืดของอุปกรณ์"},
      {"theme_auto", "자동 (시스템)", "Auto (system)", "自动（系统）", "自動（システム）", "Авто (система)", "อัตโนมัติ (ระบบ)"},
      {"theme_auto_hint", "자동은 기기의 다크 모드 설정을 따라가고, 시스템이 바뀌면 화면·유리 효과·하단 메뉴·상태바 아이콘 색도 함께 바뀌어요.", "Auto follows the device's dark-mode setting; when the system flips, the screen, glass effect, bottom dock and status-bar icons switch with it.", "自动跟随设备的深色模式设置；系统切换时，界面、玻璃效果、底部菜单和状态栏图标会一起切换。", "自動は端末のダークモード設定に従い、システムが切り替わると画面・ガラス効果・下部メニュー・ステータスバーの色も一緒に変わります。", "«Авто» следует настройке тёмной темы устройства: при смене системного режима меняются экран, эффект стекла, нижняя панель и значки строки состояния.", "อัตโนมัติจะตามการตั้งค่าโหมดมืดของอุปกรณ์ เมื่อระบบเปลี่ยน หน้าจอ เอฟเฟกต์กระจก เมนูล่าง และแถบสถานะจะเปลี่ยนตามด้วย"},
      {"theme_dark", "다크", "Dark", "深色", "ダーク", "Тёмная", "มืด"},
      {"theme_light", "라이트", "Light", "浅色", "ライト", "Светлая", "สว่าง"},
      {"glass_dock_title", "하단 바 투명도", "Dock transparency", "底部栏透明度", "下部バーの透明度", "Прозрачность нижней панели", "ความโปร่งใสของแถบล่าง"},
      {"glass_dock_summary", "하단 플로팅 캡슐 바와 선택 표시에만 적용돼요. 카드는 이 값과 따로 움직여요.", "Applies only to the floating bottom capsule bar and its selection indicator. Cards change independently.", "仅应用于底部悬浮胶囊栏和选择指示器，卡片独立变化。", "下部のフローティングカプセルバーと選択インジケーターだけに適用されます。カードは別々に変わります。", "Применяется только к нижней плавающей капсульной панели и индикатору выбора. Карточки меняются отдельно.", "ใช้กับแถบแคปซูลลอยด้านล่างและตัวบอกการเลือกเท่านั้น การ์ดจะเปลี่ยนแยกกัน"},
      {"glass_dock_scope", "하단 바 (캡슐 + 선택 표시)", "Bottom bar (capsule + indicator)", "底部栏（胶囊 + 指示器）", "下部バー（カプセル＋インジケーター）", "Нижняя панель (капсула + индикатор)", "แถบล่าง (แคปซูล + ตัวบอก)"},
      {"glass_dock_slider_desc", "하단 바 투명도 슬라이더, 0% 불투명, 100% 완전 투명", "Dock transparency slider, 0% = opaque, 100% = fully clear", "底部栏透明度滑块，0% 不透明，100% 完全透明", "下部バーの透明度スライダー、0% 不透明、100% 完全に透明", "Ползунок прозрачности нижней панели: 0% непрозрачно, 100% полностью прозрачно", "แถบเลื่อนความโปร่งใสของแถบล่าง 0% ทึบ 100% โปร่งใสเต็มที่"},
      {"glass_dock_hint", "0%는 불투명, 100%는 완전히 맑은 유리예요(뒤 배경이 그대로 비쳐요). 드래그하면 바로 반영·저장돼요.", "0% = opaque, 100% = completely clear glass (the content behind shows through). Dragging applies and saves immediately.", "0% 不透明，100% 为完全清透的玻璃（后方内容直接透出）。拖动时立即生效并保存。", "0% は不透明、100% は完全に澄んだガラスです（後ろがそのまま透けます）。ドラッグすると即座に反映・保存されます。", "0% — непрозрачно, 100% — полностью прозрачное стекло (содержимое позади видно насквозь). Перетаскивание сразу применяет и сохраняет значение.", "0% ทึบ 100% กระจกใสสนิท (มองเห็นเนื้อหาด้านหลังทะลุ) ลากแล้วมีผลและบันทึกทันที"},
      {"glass_card_title", "카드 투명도", "Card transparency", "卡片透明度", "カードの透明度", "Прозрачность карточек", "ความโปร่งใสของการ์ด"},
      {"glass_card_summary", "카드 표면에만 적용돼요. 하단 바는 이 값과 따로 움직여요.", "Applies only to card surfaces. The bottom bar changes independently.", "仅应用于卡片表面，底部栏独立变化。", "カードの表面だけに適用されます。下部バーは別々に変わります。", "Применяется только к поверхности карточек. Нижняя панель меняется отдельно.", "ใช้กับพื้นผิวการ์ดเท่านั้น แถบล่างจะเปลี่ยนแยกกัน"},
      {"glass_card_scope", "카드 표면", "Card surface", "卡片表面", "カード表面", "Поверхность карточек", "พื้นผิวการ์ด"},
      {"glass_card_slider_desc", "카드 투명도 슬라이더, 0% 불투명, 100% 완전 투명", "Card transparency slider, 0% = opaque, 100% = fully clear", "卡片透明度滑块，0% 不透明，100% 完全透明", "カードの透明度スライダー、0% 不透明、100% 完全に透明", "Ползунок прозрачности карточек: 0% непрозрачно, 100% полностью прозрачно", "แถบเลื่อนความโปร่งใสของการ์ด 0% ทึบ 100% โปร่งใสเต็มที่"},
      {"glass_card_hint", "0%는 선명한 불투명 카드, 100%는 완전히 맑은 유리예요. 기본값은 읽기 편한 20%예요.", "0% = crisp opaque card, 100% = completely clear glass. The default is a readable 20%.", "0% 为清晰不透明的卡片，100% 为完全清透的玻璃。默认值为易读的 20%。", "0% は鮮明で不透明なカード、100% は完全に澄んだガラスです。既定値は読みやすい 20% です。", "0% — чёткая непрозрачная карточка, 100% — полностью прозрачное стекло. По умолчанию — удобные для чтения 20%.", "0% การ์ดทึบคมชัด 100% กระจกใสสนิท ค่าเริ่มต้นคือ 20% ที่อ่านง่าย"},
      {"glass_value", "%1$d%%", "%1$d%%", "%1$d%%", "%1$d%%", "%1$d%%", "%1$d%%"},
      {"glass_end_min", "0% · 불투명", "0% · opaque", "0% · 不透明", "0% · 不透明", "0% · непрозрачно", "0% · ทึบ"},
      {"glass_end_max", "100% · 완전 투명", "100% · fully clear", "100% · 完全透明", "100% · 完全に透明", "100% · полностью прозрачно", "100% · โปร่งใสเต็มที่"},
      {"update_overline", "UPDATE", "UPDATE", "更新", "アップデート", "ОБНОВЛЕНИЕ", "อัปเดต"},
      {"update_title", "업데이트", "Updates", "更新", "アップデート", "Обновления", "การอัปเดต"},
      {"update_summary", "GitHub 정식 릴리스의 새 버전을 확인하고, SHA-256 검증을 거쳐 앱 안에서 바로 설치할 수 있어요.", "Check GitHub's official latest release and install a new version right in the app after SHA-256 verification.", "检查 GitHub 正式版本的新版本，经过 SHA-256 校验后可直接在应用内安装。", "GitHub 公式リリースの新しいバージョンを確認し、SHA-256 検証を経てアプリ内からそのままインストールできます。", "Проверяйте новые версии официальных релизов GitHub и устанавливайте их прямо в приложении после проверки SHA-256.", "ตรวจสอบเวอร์ชันใหม่จากรีลีสทางการบน GitHub แล้วติดตั้งในแอปได้ทันทีหลังตรวจสอบ SHA-256"},
      {"update_launch_popup", "실행 시 업데이트 알림 팝업", "Update popup on launch", "启动时弹出更新通知", "起動時にアップデート通知をポップアップ", "Показывать окно обновления при запуске", "แสดงป๊อปอัปแจ้งอัปเดตเมื่อเปิดแอป"},
      {"update_launch_popup_desc", "켜면 앱을 열 때마다 새 버전을 확인하고, 있으면 바로 팝업으로 알려줘요. 끄면 자동 팝업 없이 [지금 업데이트 확인]으로만 확인해요.", "When on, the app checks every time it opens and pops up right away if a new version exists. When off, there is no automatic popup; use [Check for updates now].", "开启后每次打开应用都会检查新版本，有新版本时立即弹窗通知。关闭后不会自动弹窗，只能用 [立即检查更新] 手动检查。", "オンにするとアプリを開くたびに新しいバージョンを確認し、あればすぐにポップアップで知らせます。オフにすると自動ポップアップはなく [今すぐアップデートを確認] でのみ確認します。", "Если включено, при каждом открытии приложения проверяется новая версия и сразу показывается окно обновления. Если выключено, автоматического окна нет — проверяйте кнопкой [Проверить обновления сейчас].", "เมื่อเปิด แอปจะตรวจสอบเวอร์ชันใหม่ทุกครั้งที่เปิด และแสดงป๊อปอัปทันทีหากมีเวอร์ชันใหม่ เมื่อปิดจะไม่มีการแสดงป๊อปอัปอัตโนมัติ ใช้ [ตรวจสอบอัปเดตตอนนี้] เพื่อตรวจสอบเอง"},
      {"update_auto", "앱을 열 때 하루 한 번 자동으로 확인", "Check automatically once a day when the app opens", "应用打开时每天自动检查一次", "アプリを開いたときに 1 日 1 回自動確認", "Проверять автоматически раз в день при открытии приложения", "ตรวจสอบอัตโนมัติวันละครั้งเมื่อเปิดแอป"},
      {"update_check_now", "지금 업데이트 확인", "Check for updates now", "立即检查更新", "今すぐアップデートを確認", "Проверить обновления сейчас", "ตรวจสอบอัปเดตตอนนี้"},
      {"update_checking", "업데이트를 확인하는 중…", "Checking for updates…", "正在检查更新…", "アップデートを確認中…", "Проверка обновлений…", "กำลังตรวจสอบอัปเดต…"},
      {"update_current", "현재 버전: %1$s", "Current version: %1$s", "当前版本：%1$s", "現在のバージョン: %1$s", "Текущая версия: %1$s", "เวอร์ชันปัจจุบัน: %1$s"},
      {"update_last_checked", "마지막 확인: %1$s", "Last checked: %1$s", "上次检查：%1$s", "最終確認: %1$s", "Последняя проверка: %1$s", "ตรวจสอบล่าสุด: %1$s"},
      {"update_never_checked", "아직 업데이트를 확인하지 않았어요.", "No update check has run yet.", "尚未检查更新。", "まだアップデートを確認していません。", "Обновления ещё не проверялись.", "ยังไม่ได้ตรวจสอบอัปเดต"},
      {"update_up_to_date", "최신 버전(v%1$s)을 쓰고 있어요.", "You are on the latest version (v%1$s).", "正在使用最新版本（v%1$s）。", "最新バージョン（v%1$s）を使っています。", "У вас последняя версия (v%1$s).", "คุณใช้เวอร์ชันล่าสุด (v%1$s) อยู่"},
      {"update_available_status", "새 버전 v%1$s이 있어요. 아래 설치 버튼이나 [업데이트]를 눌러 설치하세요.", "A new version v%1$s is available. Use the install button below or tap [Update] to install it.", "有新版本 v%1$s。请使用下方的安装按钮或点按 [更新] 安装。", "新しいバージョン v%1$s があります。下のインストールボタンか [アップデート] を押してインストールしてください。", "Доступна новая версия v%1$s. Нажмите кнопку установки ниже или [Обновить].", "มีเวอร์ชันใหม่ v%1$s ใช้ปุ่มติดตั้งด้านล่างหรือแตะ [อัปเดต] เพื่อติดตั้ง"},
      {"update_install_button", "%1$s 업데이트 설치", "Install update %1$s", "安装更新 %1$s", "%1$s アップデートをインストール", "Установить обновление %1$s", "ติดตั้งอัปเดต %1$s"},
      {"update_close", "닫기", "Close", "关闭", "閉じる", "Закрыть", "ปิด"},
      {"update_open_release_page", "릴리스 페이지 열기", "Open release page", "打开版本发布页", "リリースページを開く", "Открыть страницу релиза", "เปิดหน้ารีลีส"},
      {"update_blocked_title", "업데이트를 설치할 수 없어요", "Can't install this update", "无法安装此更新", "このアップデートをインストールできません", "Не удаётся установить обновление", "ติดตั้งอัปเดตนี้ไม่ได้"},
      {"update_sig_mismatch_text", "설치된 PadGuard와 내려받은 APK의 서명 키가 달라 안드로이드가 덮어쓰기 설치를 거부해요. 설정에서 기존 PadGuard를 삭제한 뒤 릴리스 페이지의 새 APK를 설치해 주세요. 다시 설치하면 앱 설정과 추적 중인 앱 목록이 초기화돼요.", "The installed PadGuard and the downloaded APK use different signing keys, so Android refuses to install over it. Uninstall the current PadGuard in Settings, then install the new APK from the release page. Reinstalling resets the app settings and tracked-app list.", "已安装的 PadGuard 与下载的 APK 签名密钥不同，Android 拒绝覆盖安装。请在设置中卸载现有 PadGuard，再从版本发布页安装新的 APK。重新安装后应用设置和跟踪的应用列表会重置。", "インストール済みの PadGuard とダウンロードした APK の署名キーが異なるため、Android が上書きインストールを拒否します。設定から現在の PadGuard をアンインストールし、リリースページの新しい APK をインストールしてください。再インストールするとアプリ設定と追跡中のアプリ一覧はリセットされます。", "Установленный PadGuard и скачанный APK подписаны разными ключами, поэтому Android отказывается устанавливать поверх. Удалите текущий PadGuard в настройках и установите новый APK со страницы релиза. После переустановки настройки приложения и список отслеживаемых приложений сбросятся.", "PadGuard ที่ติดตั้งอยู่กับ APK ที่ดาวน์โหลดมาใช้คีย์เซ็นชื่อคนละตัว Android จึงปฏิเสธการติดตั้งทับ กรุณาลบ PadGuard เดิมในการตั้งค่า แล้วติดตั้ง APK ใหม่จากหน้ารีลีส หลังติดตั้งซ้ำ การตั้งค่าแอปและรายการแอปที่ติดตามจะถูกรีเซ็ต"},
      {"update_sig_mismatch_status", "서명 키가 달라 덮어쓰기 설치가 거부돼요. 안내를 확인해 주세요.", "Signing key mismatch — the update cannot be installed over this app. See the dialog.", "签名密钥不一致，无法覆盖安装。请查看提示。", "署名キーが異なるため上書きインストールが拒否されます。案内を確認してください。", "Ключи подписи не совпадают — обновление нельзя установить поверх приложения. Смотрите подсказку.", "คีย์เซ็นชื่อไม่ตรงกัน จึงติดตั้งทับไม่ได้ กรุณาดูคำแนะนำ"},
      {"update_downgrade_text", "내려받은 APK의 버전 코드가 지금 설치된 PadGuard보다 낮아 안드로이드가 다운그레이드 설치를 거부해요. 릴리스 페이지에서 최신 APK를 다시 받아 주세요.", "The downloaded APK has a lower version code than the installed PadGuard, so Android refuses a downgrade. Download the latest APK again from the release page.", "下载的 APK 版本代码低于已安装的 PadGuard，Android 会拒绝降级安装。请从版本发布页重新下载最新的 APK。", "ダウンロードした APK のバージョンコードがインストール済みの PadGuard より低く、Android がダウングレードを拒否します。リリースページから最新の APK をもう一度ダウンロードしてください。", "Версия (versionCode) скачанного APK ниже установленного PadGuard, поэтому Android не разрешает понижение. Скачайте последний APK заново со страницы релиза.", "รหัสเวอร์ชันของ APK ที่ดาวน์โหลดต่ำกว่า PadGuard ที่ติดตั้งอยู่ Android จึงปฏิเสธการติดตั้งแบบลดเวอร์ชัน กรุณาดาวน์โหลด APK ล่าสุดจากหน้ารีลีสอีกครั้ง"},
      {"update_downgrade_status", "내려받은 APK가 설치된 버전보다 낮아 설치할 수 없어요.", "The downloaded APK is older than the installed version, so it cannot be installed.", "下载的 APK 比已安装的版本旧，无法安装。", "ダウンロードした APK がインストール済みのバージョンより古いためインストールできません。", "Скачанный APK старше установленной версии, установка невозможна.", "APK ที่ดาวน์โหลดเก่ากว่าเวอร์ชันที่ติดตั้งอยู่ จึงติดตั้งไม่ได้"},
      {"update_package_mismatch_text", "내려받은 APK의 패키지 이름이 PadGuard와 달라 설치할 수 없어요. 릴리스 페이지에서 PadGuard의 정식 APK를 받아 주세요.", "The downloaded APK belongs to a different package, so it cannot be installed. Get the official PadGuard APK from the release page.", "下载的 APK 属于其他软件包，无法安装。请从版本发布页获取 PadGuard 的正式 APK。", "ダウンロードした APK のパッケージ名が PadGuard と異なるためインストールできません。リリースページから PadGuard の公式 APK を入手してください。", "Скачанный APK относится к другому пакету, поэтому его нельзя установить. Скачайте официальный APK PadGuard со страницы релиза.", "APK ที่ดาวน์โหลดเป็นแพ็กเกจอื่น จึงติดตั้งไม่ได้ กรุณารับ APK ทางการของ PadGuard จากหน้ารีลีส"},
      {"update_package_mismatch_status", "패키지 이름이 달라 이 앱 위에 설치할 수 없어요.", "Package name mismatch — this APK cannot be installed over PadGuard.", "软件包名称不一致，无法覆盖安装此应用。", "パッケージ名が異なるため、このアプリの上にインストールできません。", "Имя пакета не совпадает — этот APK нельзя установить поверх PadGuard.", "ชื่อแพ็กเกจไม่ตรงกัน จึงติดตั้งทับแอปนี้ไม่ได้"},
      {"update_cache_missing", "내려받은 업데이트 파일이 감지되지 않았어요. 다시 내려받아 주세요.", "The downloaded update file is missing. Please download it again.", "找不到已下载的更新文件。请重新下载。", "ダウンロードしたアップデートファイルが見つかりません。もう一度ダウンロードしてください。", "Скачанный файл обновления не найден. Скачайте его заново.", "ไม่พบไฟล์อัปเดตที่ดาวน์โหลดไว้ กรุณาดาวน์โหลดอีกครั้ง"},
      {"update_no_installer", "이 기기에서 APK 설치 화면을 열 수 있는 앱을 찾지 못했어요. 릴리스 페이지에서 APK를 직접 받아 주세요.", "No app on this device can open the APK installer screen. Please download the APK directly from the release page.", "此设备上找不到可打开 APK 安装界面的应用。请从版本发布页直接下载 APK。", "この端末には APK インストール画面を開けるアプリが見つかりませんでした。リリースページから APK を直接ダウンロードしてください。", "На этом устройстве не нашлось приложения, открывающего экран установки APK. Скачайте APK напрямую со страницы релиза.", "ไม่พบแอปในอุปกรณ์ที่เปิดหน้าติดตั้ง APK ได้ กรุณาดาวน์โหลด APK โดยตรงจากหน้ารีลีส"},
      {"update_failed", "업데이트 확인 실패: %1$s", "Update check failed: %1$s", "检查更新失败：%1$s", "アップデート確認に失敗: %1$s", "Не удалось проверить обновления: %1$s", "ตรวจสอบอัปเดตไม่สำเร็จ: %1$s"},
      {"update_dialog_title", "새 버전 v%1$s", "New version v%1$s", "新版本 v%1$s", "新バージョン v%1$s", "Новая версия v%1$s", "เวอร์ชันใหม่ v%1$s"},
      {"update_dialog_versions", "지금 v%1$s → 새 버전 v%2$s", "Now v%1$s → new version v%2$s", "当前 v%1$s → 新版本 v%2$s", "現在 v%1$s → 新バージョン v%2$s", "Сейчас v%1$s → новая версия v%2$s", "ตอนนี้ v%1$s → เวอร์ชันใหม่ v%2$s"},
      {"update_dialog_notes_title", "변경점", "What's new", "更新内容", "変更点", "Что нового", "สิ่งที่เปลี่ยนแปลง"},
      {"update_dialog_notes_empty", "변경점 정보가 없어요.", "No changelog details were provided.", "没有更新说明。", "変更点の情報がありません。", "Описание изменений отсутствует.", "ไม่มีรายละเอียดการเปลี่ยนแปลง"},
      {"update_now", "업데이트", "Update", "更新", "アップデート", "Обновить", "อัปเดต"},
      {"update_later", "나중에", "Later", "稍后", "後で", "Позже", "ภายหลัง"},
      {"update_downloading", "업데이트를 내려받는 중…", "Downloading the update…", "正在下载更新…", "アップデートをダウンロード中…", "Загрузка обновления…", "กำลังดาวน์โหลดอัปเดต…"},
      {"update_verifying", "SHA-256을 검증하는 중…", "Verifying SHA-256…", "正在校验 SHA-256…", "SHA-256 を検証中…", "Проверка SHA-256…", "กำลังตรวจสอบ SHA-256…"},
      {"update_download_failed", "업데이트 다운로드 실패: %1$s", "Update download failed: %1$s", "下载更新失败：%1$s", "アップデートのダウンロード失敗: %1$s", "Не удалось скачать обновление: %1$s", "ดาวน์โหลดอัปเดตไม่สำเร็จ: %1$s"},
      {"update_verify_failed", "SHA-256 검증에 실패해 받은 파일을 삭제했어요. 다시 시도해 주세요.", "SHA-256 verification failed, so the downloaded file was deleted. Please try again.", "SHA-256 校验失败，已删除下载的文件。请重试。", "SHA-256 の検証に失敗したため、ダウンロードしたファイルを削除しました。もう一度お試しください。", "Проверка SHA-256 не прошла, скачанный файл удалён. Повторите попытку.", "ตรวจสอบ SHA-256 ไม่ผ่าน จึงลบไฟล์ที่ดาวน์โหลดแล้ว กรุณาลองใหม่"},
      {"update_no_asset", "이 릴리스에는 설치할 APK나 SHA-256 정보가 없어요.", "This release has no APK or SHA-256 information to install.", "此版本没有可安装的 APK 或 SHA-256 信息。", "このリリースにはインストールできる APK や SHA-256 情報がありません。", "В этом релизе нет APK или данных SHA-256 для установки.", "รีลีสนี้ไม่มี APK หรือข้อมูล SHA-256 สำหรับติดตั้ง"},
      {"update_need_install_permission", "설치 권한이 필요해요. 열린 설정 화면에서 PadGuard의 '알 수 없는 앱 설치'를 허용한 뒤 다시 돌아와 주세요.", "Install permission is needed. Allow 'Install unknown apps' for PadGuard on the screen that opened, then come back.", "需要安装权限。请在打开的设置中允许 PadGuard“安装未知应用”，然后返回。", "インストール権限が必要です。開いた設定画面で PadGuard の「提供元不明のアプリをインストール」を許可してから戻ってください。", "Нужно разрешение на установку. Разрешите PadGuard «Установка неизвестных приложений» в открывшихся настройках и вернитесь.", "ต้องมีสิทธิ์ติดตั้ง กรุณาอนุญาต 'ติดตั้งแอปที่ไม่รู้จัก' ให้ PadGuard ในหน้าตั้งค่าที่เปิดขึ้น แล้วกลับมา"},
      {"update_install_ready", "다운로드와 검증을 마쳤어요. 설치 화면에서 업데이트를 눌러 주세요.", "Download and verification finished. Tap Update on the install screen.", "下载和校验已完成。请在安装界面点按更新。", "ダウンロードと検証が完了しました。インストール画面でアップデートを押してください。", "Загрузка и проверка завершены. Нажмите «Обновить» на экране установки.", "ดาวน์โหลดและตรวจสอบเสร็จแล้ว แตะอัปเดตในหน้าติดตั้ง"},
      {"update_install_open_failed", "설치 화면을 열지 못했어요: %1$s", "Could not open the install screen: %1$s", "无法打开安装界面：%1$s", "インストール画面を開けませんでした: %1$s", "Не удалось открыть экран установки: %1$s", "เปิดหน้าติดตั้งไม่ได้: %1$s"},
      {"update_auto_off", "자동 확인이 꺼져 있어요.", "Automatic checking is off.", "自动检查已关闭。", "自動確認はオフです。", "Автопроверка отключена.", "ปิดการตรวจสอบอัตโนมัติอยู่"},
      {"guide_link_copied", "브라우저를 열 수 없어서 링크를 복사했어요. 브라우저에 붙여넣어 여세요.", "Could not open a browser, so the link was copied. Paste it into your browser to open it.", "无法打开浏览器，已复制链接。请粘贴到浏览器中打开。", "ブラウザを開けなかったため、リンクをコピーしました。ブラウザに貼り付けて開いてください。", "Не удалось открыть браузер, поэтому ссылка скопирована. Вставьте её в браузер, чтобы открыть.", "เปิดเบราว์เซอร์ไม่ได้ จึงคัดลอกลิงก์ไว้แล้ว วางในเบราว์เซอร์เพื่อเปิด"},
      {"app_tagline", "자식 프로세스 제한 타일 · ColorOS 알림 점검. 임시 루팅(su) 또는 ADB 권한 한 번으로 동작해요.", "Child-process limit tile · ColorOS notification check. Works with temporary root (su) or a one-time ADB grant.", "子进程限制磁贴 · ColorOS 通知检查。临时 root（su）或一次 ADB 授权即可使用。", "子プロセス制限タイル · ColorOS 通知チェック。一時 root（su）または一度の ADB 許可で動作します。", "Плитка ограничения дочерних процессов · проверка уведомлений ColorOS. Работает с временным root (su) или после однократного разрешения ADB.", "ไทล์จำกัดโปรเซสลูก · ตรวจการแจ้งเตือน ColorOS ใช้ได้ด้วย root ชั่วคราว (su) หรืออนุญาต ADB ครั้งเดียว"},
      {"footer_credit", "GPL-3.0-only · UI 참고: wolfdate25/ember", "GPL-3.0-only · UI reference: wolfdate25/ember", "GPL-3.0-only · UI 参考：wolfdate25/ember", "GPL-3.0-only · UI 参考: wolfdate25/ember", "GPL-3.0-only · UI: wolfdate25/ember", "GPL-3.0-only · UI อ้างอิง: wolfdate25/ember"},
      {"tab_guard", "보호 · 타일", "Guard · Tile", "守护 · 磁贴", "ガード · タイル", "Защита", "การ์ด · ไทล์"},
      {"tab_notify", "알림 점검", "Alerts · Check", "通知检查", "通知チェック", "Уведомления", "แจ้งเตือน"},
      {"tab_settings", "설정 · 가이드", "Settings · Guide", "设置 · 指南", "設定 · ガイド", "Настройки", "ตั้งค่า · คู่มือ"},
      {"page_guard_title", "자식 프로세스 제한", "Child-process limit", "子进程限制", "子プロセス制限", "Ограничение дочерних процессов", "การจำกัดโปรเซสลูก"},
      {"page_guard_summary", "iDroid 같은 앱을 켤 때만 제한을 풀고, 평소엔 다시 켜 둬요. 상단 빠른 설정 타일과 같은 상태를 보여줘요.", "Lift the limit only while using apps like iDroid, then turn it back on. This shows the same state as the Quick Settings tile.", "只在运行 iDroid 这类应用时解除限制，平时再打开。这里显示与快捷设置磁贴相同的状态。", "iDroid などのアプリを使うときだけ制限を解除し、普段は再びオンに戻します。クイック設定タイルと同じ状態を表示します。", "Снимайте ограничение только пока пользуетесь iDroid и подобными приложениями, а потом включайте обратно. Здесь то же состояние, что и на плитке быстрых настроек.", "ปลดการจำกัดเฉพาะตอนใช้แอปอย่าง iDroid แล้วเปิดกลับไว้ตามเดิม หน้านี้แสดงสถานะเดียวกับไทล์การตั้งค่าด่วน"},
      {"page_notify_title", "알림 점검", "Notification guard", "通知检查", "通知チェック", "Проверка уведомлений", "ตรวจการแจ้งเตือน"},
      {"page_notify_summary", "ColorOS 중국롬에서 알림이 끊기지 않게 지킬 앱만 모아서 점검해요. 읽을 수 있는 값은 실제로 확인하고, ColorOS 내부 설정은 바로가기로 안내해요.", "Keep only the apps whose alerts must not die on a China ColorOS ROM. Values Android lets us read are checked live; ColorOS-internal settings open through shortcuts.", "只收集不能断通知的应用来检查。Android 允许读取的值会实时确认，ColorOS 内部设置只会打开对应页面。", "中国版 ColorOS で通知を切らしたくないアプリだけを集めて確認します。Android が読める値は実際に確認し、ColorOS 内部の設定はショートカットで開きます。", "Собраны только приложения, чьи уведомления нельзя терять на китайской ColorOS. Доступные Android значения проверяются по-настоящему, а внутренние настройки ColorOS открываются по ярлыку.", "รวมเฉพาะแอปที่ห้ามพลาดการแจ้งเตือนบน ColorOS จีน ค่าที่ Android อ่านได้จะตรวจจริง ส่วนการตั้งค่าภายใน ColorOS จะเปิดผ่านทางลัด"},
      {"page_settings_title", "설정 · 가이드", "Settings · Guide", "设置 · 指南", "設定 · ガイド", "Настройки · руководство", "ตั้งค่า · คู่มือ"},
      {"page_settings_summary", "테마, 유리 투명도, 언어, 앱 아이콘, 업데이트와 사용 방법을 여기서 바꿔요.", "Change the theme, glass transparency, language, app icon, updates and read the guide here.", "在这里更改主题、玻璃透明度、语言、应用图标、更新并查看使用说明。", "テーマ・ガラスの透明度・言語・アプリアイコン・更新・使い方をここで変更できます。", "Здесь меняются тема, прозрачность стекла, язык, значок приложения и обновления, а также находится руководство.", "เปลี่ยนธีม ความโปร่งใสของแก้ว ภาษา ไอคอนแอป การอัปเดต และดูวิธีใช้ได้ที่นี่"},
      {"guard_overline", "PHANTOM PROCESS", "PHANTOM PROCESS", "PHANTOM PROCESS", "PHANTOM PROCESS", "PHANTOM PROCESS", "PHANTOM PROCESS"},
      {"guard_status_title", "지금 상태", "Current state", "当前状态", "現在の状態", "Текущее состояние", "สถานะตอนนี้"},
      {"guard_status_summary", "Android가 앱당 자식 프로세스를 몇 개까지 둘 수 있는지 보여줘요.", "Shows how many child processes Android lets each app keep.", "显示 Android 允许每个应用保留多少个子进程。", "Android が 1 つのアプリに許可している子プロセスの数を表示します。", "Показывает, сколько дочерних процессов Android разрешает держать каждому приложению.", "แสดงจำนวนโปรเซสลูกที่ Android อนุญาตให้แต่ละแอปเก็บไว้ได้"},
      {"guard_state_lifted", "제한 해제됨", "Limit lifted", "限制已解除", "制限解除済み", "Ограничение снято", "ปลดการจำกัดแล้ว"},
      {"guard_state_restricted", "제한 켜짐", "Limit on", "限制已开启", "制限オン", "Ограничение включено", "เปิดการจำกัดอยู่"},
      {"guard_state_unknown", "확인 필요", "Check needed", "需要确认", "要確認", "Нужна проверка", "ต้องตรวจสอบ"},
      {"guard_state_lifted_desc", "iDroid처럼 자식 프로세스가 많은 앱을 쓸 수 있어요. 다 쓰면 제한을 다시 켜 두면 배터리를 아껴요.", "Apps with many child processes, like iDroid, can run. Turn the limit back on when done to save battery.", "iDroid 这类需要大量子进程的应用可以运行。用完后重新开启限制更省电。", "iDroid のように子プロセスが多いアプリを使えます。使い終わったら制限を戻すと電池を節約できます。", "Приложения с большим числом дочерних процессов, например iDroid, могут работать. Включите ограничение обратно после использования, чтобы беречь батарею.", "ใช้แอปที่มีโปรเซสลูกมากอย่าง iDroid ได้ เมื่อใช้เสร็จแล้วเปิดการจำกัดกลับไว้จะประหยัดแบตเตอรี่"},
      {"guard_state_restricted_desc", "Android 기본값이에요. 앱당 자식 프로세스가 32개로 제한돼요.", "This is the Android default: each app is capped at 32 child processes.", "这是 Android 默认值：每个应用最多 32 个子进程。", "Android の既定値です。1 アプリあたり子プロセスは 32 個までに制限されます。", "Значение Android по умолчанию: каждое приложение ограничено 32 дочерними процессами.", "นี่คือค่าเริ่มต้นของ Android แต่ละแอปถูกจำกัดที่โปรเซสลูก 32 รายการ"},
      {"guard_state_unknown_desc", "설정 값을 읽지 못했어요. 아래 [권한과 명령]에서 ADB 또는 Root 권한을 확인해 주세요.", "The setting could not be read. Check ADB or root access under Permissions & commands below.", "无法读取该设置值。请在下方[权限与命令]中确认 ADB 或 Root 权限。", "設定値を読み取れませんでした。下の [権限とコマンド] で ADB または Root 権限を確認してください。", "Не удалось прочитать значение настройки. Проверьте права ADB или root в разделе «Права и команды» ниже.", "อ่านค่าตั้งค่าไม่ได้ กรุณาตรวจสอบสิทธิ์ ADB หรือ Root ในหัวข้อ [สิทธิ์และคำสั่ง] ด้านล่าง"},
      {"guard_detail_settings", "settings_enable_monitor_phantom_procs", "settings_enable_monitor_phantom_procs", "settings_enable_monitor_phantom_procs", "settings_enable_monitor_phantom_procs", "settings_enable_monitor_phantom_procs", "settings_enable_monitor_phantom_procs"},
      {"guard_detail_max", "device_config max_phantom_processes", "device_config max_phantom_processes", "device_config max_phantom_processes", "device_config max_phantom_processes", "device_config max_phantom_processes", "device_config max_phantom_processes"},
      {"guard_detail_method", "전환 방법", "Change method", "切换方式", "切り替え方法", "Способ переключения", "วิธีสลับ"},
      {"guard_val_off", "0 · 해제 (감시 끔)", "0 · lifted (monitor off)", "0 · 已解除（监控关）", "0 · 解除（監視オフ）", "0 · снято (монитор выкл.)", "0 · ปลดแล้ว (ปิดการเฝ้าดู)"},
      {"guard_val_on", "1 · 제한 (감시 켬)", "1 · limited (monitor on)", "1 · 限制（监控开）", "1 · 制限（監視オン）", "1 · ограничено (монитор вкл.)", "1 · จำกัด (เปิดการเฝ้าดู)"},
      {"guard_val_unset", "미설정 (null)", "Not set (null)", "未设置（null）", "未設定（null）", "Не задано (null)", "ยังไม่ตั้งค่า (null)"},
      {"guard_val_unknown", "읽지 못함", "Not readable", "无法读取", "読み取り不可", "Не читается", "อ่านไม่ได้"},
      {"guard_val_unlimited", "%1$s · 무제한", "%1$s · unlimited", "%1$s · 无限制", "%1$s · 無制限", "%1$s · без лимита", "%1$s · ไม่จำกัด"},
      {"guard_val_limit", "%1$s · 제한", "%1$s · limited", "%1$s · 限制", "%1$s · 制限", "%1$s · ограничено", "%1$s · จำกัด"},
      {"guard_val_max_unset", "미설정 (기본 32)", "Not set (default 32)", "未设置（默认 32）", "未設定（既定 32）", "Не задано (по умолчанию 32)", "ยังไม่ตั้งค่า (ค่าเริ่มต้น 32)"},
      {"guard_val_max_unknown", "su(임시 루트) 필요 · 참고 값", "su (temporary root) needed · reference only", "需要 su（临时 root）· 仅供参考", "su（一時 root）が必要 · 参考値", "нужен su (временный root) · справочно", "ต้องใช้ su (root ชั่วคราว) · ค่าอ้างอิง"},
      {"guard_method_adb", "WRITE_SECURE_SETTINGS (ADB)", "WRITE_SECURE_SETTINGS (ADB)", "WRITE_SECURE_SETTINGS (ADB)", "WRITE_SECURE_SETTINGS (ADB)", "WRITE_SECURE_SETTINGS (ADB)", "WRITE_SECURE_SETTINGS (ADB)"},
      {"guard_method_root", "su (임시 루트)", "su (temporary root)", "su（临时 root）", "su（一時 root）", "su (временный root)", "su (root ชั่วคราว)"},
      {"guard_method_none", "권한 필요 (ADB 또는 Root)", "Permission needed (ADB or root)", "需要权限（ADB 或 Root）", "権限が必要（ADB または Root）", "Нужны права (ADB или root)", "ต้องมีสิทธิ์ (ADB หรือ Root)"},
      {"guard_toggle_overline", "ONE-TAP", "ONE-TAP", "ONE-TAP", "ONE-TAP", "ONE-TAP", "ONE-TAP"},
      {"guard_toggle_title", "빠른 전환", "Quick toggle", "快速切换", "クイック切替", "Быстрое переключение", "สลับเร็ว"},
      {"guard_toggle_summary", "버튼 한 번으로 자식 프로세스 제한을 켜거나 꺼요. 상단 빠른 설정 타일과 같은 값을 바꿔요.", "One tap turns the child-process limit on or off. It changes the same value as the Quick Settings tile.", "点一下即可开启或关闭子进程限制，修改的是与快捷设置磁贴相同的值。", "ボタン 1 回で子プロセス制限をオン／オフします。クイック設定タイルと同じ値を変更します。", "Одно нажатие включает или снимает ограничение дочерних процессов — это то же значение, что и на плитке быстрых настроек.", "แตะครั้งเดียวเพื่อเปิดหรือปิดการจำกัดโปรเซสลูก เป็นค่าเดียวกับไทล์การตั้งค่าด่วน"},
      {"guard_btn_lift", "제한 해제하기", "Lift the limit", "解除限制", "制限を解除", "Снять ограничение", "ปลดการจำกัด"},
      {"guard_btn_restrict", "제한 켜기", "Turn the limit on", "开启限制", "制限をオンに戻す", "Включить ограничение", "เปิดการจำกัด"},
      {"guard_btn_working", "적용 중…", "Applying…", "正在应用…", "適用中…", "Применение…", "กำลังใช้ค่า…"},
      {"guard_notice_lifted", "자식 프로세스 제한을 해제했어요.", "The child-process limit is lifted.", "已解除子进程限制。", "子プロセス制限を解除しました。", "Ограничение дочерних процессов снято.", "ปลดการจำกัดโปรเซสลูกแล้ว"},
      {"guard_notice_restricted", "자식 프로세스 제한을 다시 켰어요.", "The child-process limit is back on.", "已重新开启子进程限制。", "子プロセス制限をオンに戻しました。", "Ограничение дочерних процессов снова включено.", "เปิดการจำกัดโปรเซสลูกกลับแล้ว"},
      {"guard_toggle_tip", "해제 = 무제한 (iDroid·Termux용) · 켜기 = Android 기본값 (32개 제한). 다 쓰면 다시 켜 두면 배터리를 아껴요.", "Lift = unlimited (for iDroid/Termux) · On = Android default (32-process cap). Turn it back on when done to save battery.", "解除 = 无限制（iDroid、Termux 用）· 开启 = Android 默认（32 个限制）。用完后重新开启更省电。", "解除 = 無制限（iDroid・Termux 用）· オン = Android の既定（32 個制限）。使い終わったら戻すと電池の節約になります。", "Снять = без ограничения (для iDroid/Termux) · Включить = значение Android по умолчанию (лимит 32). После использования включите обратно, чтобы беречь батарею.", "ปลด = ไม่จำกัด (สำหรับ iDroid/Termux) · เปิด = ค่าเริ่มต้น Android (จำกัด 32) เมื่อใช้เสร็จแล้วเปิดกลับจะประหยัดแบตเตอรี่"},
      {"guard_perm_overline", "ADB / ROOT", "ADB / ROOT", "ADB / ROOT", "ADB / ROOT", "ADB / ROOT", "ADB / ROOT"},
      {"guard_perm_title", "권한과 명령", "Permissions and commands", "权限与命令", "権限とコマンド", "Права и команды", "สิทธิ์และคำสั่ง"},
      {"guard_perm_summary", "ADB 권한을 한 번 허용해 두면 루트 없이 타일에서 바로 켜고 끌 수 있어요. 임시 루팅(su)이 있으면 권한 없이도 동작해요.", "Grant the ADB permission once and the tile toggles it without root. If temporary root (su) is available, it works without that permission too.", "一次性授予 ADB 权限后，无需 root 即可用磁贴直接开关。有临时 root（su）时无需该权限也能工作。", "ADB 権限を一度許可すれば、root なしでタイルから直接切り替えられます。一時 root（su）があれば権限なしでも動きます。", "Однократно выдайте разрешение ADB — и плитка будет переключать режим без root. При наличии временного root (su) это работает и без разрешения.", "อนุญาตสิทธิ์ ADB ครั้งเดียวก็สลับจากไทล์ได้โดยไม่ต้อง root ถ้ามี root ชั่วคราว (su) ก็ใช้ได้โดยไม่ต้องให้สิทธิ์นี้"},
      {"guard_perm_adb", "WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS"},
      {"guard_perm_root", "su (임시 루트)", "su (temporary root)", "su（临时 root）", "su（一時 root）", "su (временный root)", "su (root ชั่วคราว)"},
      {"pill_granted", "허용됨", "Granted", "已允许", "許可済み", "Разрешено", "อนุญาตแล้ว"},
      {"pill_needed", "필요", "Needed", "需要", "必要", "Нужно", "ต้องให้สิทธิ์"},
      {"pill_root_ok", "사용 가능", "Available", "可用", "利用可能", "Доступно", "ใช้ได้"},
      {"pill_root_no", "없음", "Unavailable", "不可用", "利用不可", "Недоступно", "ไม่มี"},
      {"pill_unknown", "확인 중…", "Checking…", "检查中…", "確認中…", "Проверка…", "กำลังตรวจสอบ…"},
      {"guard_cmd_grant_label", "ADB 권한 부여 명령", "ADB grant command", "ADB 授权命令", "ADB 許可コマンド", "Команда выдачи разрешения ADB", "คำสั่งอนุญาต ADB"},
      {"guard_cmd_copy", "복사", "Copy", "复制", "コピー", "Копировать", "คัดลอก"},
      {"guard_cmd_copied", "명령을 복사했어요.", "Command copied.", "已复制命令。", "コマンドをコピーしました。", "Команда скопирована.", "คัดลอกคำสั่งแล้ว"},
      {"guard_cmd_direct_title", "ADB로 직접 켜고 끄기", "Toggle directly with ADB", "用 ADB 直接开关", "ADB で直接切り替える", "Переключение напрямую через ADB", "เปิด-ปิดโดยตรงด้วย ADB"},
      {"guard_cmd_copy_lift", "해제 명령 복사", "Copy lift command", "复制解除命令", "解除コマンドをコピー", "Копировать команду снятия", "คัดลอกคำสั่งปลด"},
      {"guard_cmd_copy_restrict", "제한 명령 복사", "Copy limit command", "复制限制命令", "制限コマンドをコピー", "Копировать команду ограничения", "คัดลอกคำสั่งจำกัด"},
      {"guard_cmd_grant_copied", "권한 명령을 복사했어요.", "Grant command copied.", "已复制授权命令。", "許可コマンドをコピーしました。", "Команда разрешения скопирована.", "คัดลอกคำสั่งอนุญาตแล้ว"},
      {"guard_cmd_caption", "PC에 USB로 연결한 뒤 한 번만 실행하면 돼요. PadGuard는 ADB 명령을 대신 실행하지 않고, 복사만 도와줘요.", "Connect to a PC over USB and run it once. PadGuard never runs ADB commands for you — it only helps you copy them.", "用 USB 连接电脑后只需运行一次。PadGuard 不会代你执行 ADB 命令，只帮你复制。", "PC と USB で接続して一度だけ実行してください。PadGuard は ADB コマンドを代行せず、コピーだけを手伝います。", "Подключите к ПК по USB и выполните один раз. PadGuard не запускает команды ADB за вас — только помогает их скопировать.", "เชื่อมต่อกับ PC ทาง USB แล้วรันครั้งเดียว PadGuard ไม่รันคำสั่ง ADB แทนให้ แค่ช่วยคัดลอก"},
      {"guard_dialog_perm_title", "권한이 필요해요 (ADB 또는 Root)", "Permission needed (ADB or root)", "需要权限（ADB 或 Root）", "権限が必要です（ADB または Root）", "Нужны права (ADB или root)", "ต้องมีสิทธิ์ (ADB หรือ Root)"},
      {"guard_dialog_perm_intro", "아래 명령을 PC의 ADB에서 한 번 실행하면 PadGuard가 루트 없이 제한을 바꿀 수 있어요. 또는 임시 루팅(su)이 켜져 있으면 PadGuard의 su 요청을 허용해 주세요.", "Run the command below once in ADB on a PC and PadGuard can change the limit without root. Or, if temporary root (su) is active, allow PadGuard's su request.", "在电脑的 ADB 中运行一次下面的命令，PadGuard 就能无需 root 更改限制。或者，如果临时 root（su）已开启，请允许 PadGuard 的 su 请求。", "PC の ADB で下のコマンドを一度実行すると、PadGuard は root なしで制限を変更できます。または一時 root（su）が有効なら PadGuard の su リクエストを許可してください。", "Выполните команду ниже один раз через ADB на ПК — и PadGuard сможет менять ограничение без root. Либо, если активен временный root (su), разрешите запрос su для PadGuard.", "รันคำสั่งด้านล่างหนึ่งครั้งใน ADB บน PC แล้ว PadGuard จะเปลี่ยนการจำกัดได้โดยไม่ต้อง root หรือถ้าเปิด root ชั่วคราว (su) อยู่ กรุณาอนุญาตคำขอ su ของ PadGuard"},
      {"guard_val_max_custom", "%1$s · 사용자 값", "%1$s · custom value", "%1$s · 自定义值", "%1$s · ユーザー値", "%1$s · своё значение", "%1$s · ค่ากำหนดเอง"},
      {"guard_note_both", "Android 12L+는 위 설정 값을, 일부 중국롬은 아래 device_config 값을 사용해요. 둘 중 하나만 해제여도 제한이 풀려요.", "Android 12L+ uses the setting above; some China ROMs use the device_config value below. The limit is lifted when either one is lifted.", "Android 12L+ 使用上面的设置值，部分中国 ROM 使用下面的 device_config 值。两者中任意一个解除即可解除限制。", "Android 12L+ は上の設定値を、一部の中国 ROM は下の device_config 値を使います。どちらか一方でも解除されていれば制限は外れます。", "Android 12L+ использует настройку выше, некоторые китайские прошивки — значение device_config ниже. Ограничение снято, если снято хотя бы одно из них.", "Android 12L+ ใช้ค่าตั้งค่าด้านบน ส่วน ColorOS จีนบางรุ่นใช้ค่า device_config ด้านล่าง ถ้าปลอดอย่างใดอย่างหนึ่งการจำกัดก็ถูกปลด"},
      {"guard_perm_needed_short", "이 기기에서는 아직 권한이 없어요. 버튼을 누르면 ADB 명령을 복사할 수 있는 안내가 열려요.", "PadGuard has no permission on this device yet. Tapping the button opens a guide with the ADB command to copy.", "此设备上还没有权限。点按按钮会打开可复制 ADB 命令的说明。", "この端末ではまだ権限がありません。ボタンを押すと ADB コマンドをコピーできる案内が開きます。", "На этом устройстве прав пока нет. Нажатие откроет подсказку с ADB-командой для копирования.", "อุปกรณ์นี้ยังไม่มีสิทธิ์ เมื่อแตะปุ่มจะมีคำแนะพร้อมคำสั่ง ADB ให้คัดลอก"},
      {"guard_cmd_direct_output", "해제: %1$s\n제한: %2$s", "Lift: %1$s\nLimit: %2$s", "解除：%1$s\n限制：%2$s", "解除: %1$s\n制限: %2$s", "Снять: %1$s\nВключить: %2$s", "ปลด: %1$s\nจำกัด: %2$s"},
      {"tip_athena_output", "끄기: %1$s\n되돌리기: %2$s", "Disable: %1$s\nRe-enable: %2$s", "关闭：%1$s\n恢复：%2$s", "オフ: %1$s\n戻す: %2$s", "Выключить: %1$s\nВернуть: %2$s", "ปิด: %1$s\nคืนค่า: %2$s"},
      {"tip_athena_su_note", "su(임시 루팅)에서는 'adb shell'을 빼고 pm disable-user --user 0 com.oplus.athena 만 실행해요.", "With su (temporary root), leave out 'adb shell' and run only pm disable-user --user 0 com.oplus.athena.", "在 su（临时 root）中去掉 'adb shell'，只运行 pm disable-user --user 0 com.oplus.athena。", "su（一時 root）では 'adb shell' を除いて pm disable-user --user 0 com.oplus.athena だけを実行します。", "В su (временный root) уберите 'adb shell' и выполните только pm disable-user --user 0 com.oplus.athena.", "ใน su (root ชั่วคราว) ให้ตัด 'adb shell' ออก แล้วรันเฉพาะ pm disable-user --user 0 com.oplus.athena"},
      {"notify_honest_title", "솔직한 안내", "Honest note", "如实说明", "正直な案内", "Честно", "คำชี้แจงตามจริง"},
      {"theme_overline", "THEME", "THEME", "THEME", "THEME", "THEME", "THEME"},
      {"glass_dock_overline", "LIQUID GLASS · DOCK", "LIQUID GLASS · DOCK", "LIQUID GLASS · DOCK", "LIQUID GLASS · DOCK", "LIQUID GLASS · DOCK", "LIQUID GLASS · DOCK"},
      {"glass_card_overline", "LIQUID GLASS · CARD", "LIQUID GLASS · CARD", "LIQUID GLASS · CARD", "LIQUID GLASS · CARD", "LIQUID GLASS · CARD", "LIQUID GLASS · CARD"},
      {"guard_dialog_copy_grant", "ADB 권한 명령 복사", "Copy ADB grant command", "复制 ADB 授权命令", "ADB 許可コマンドをコピー", "Копировать команду ADB", "คัดลอกคำสั่งอนุญาต ADB"},
      {"guard_dialog_close", "닫기", "Close", "关闭", "閉じる", "Закрыть", "ปิด"},
      {"guard_err_denied", "su 권한이 거부됐어요. KernelSU에서 PadGuard를 허용해 주세요.", "su was denied. Allow PadGuard in KernelSU.", "su 权限被拒绝。请在 KernelSU 中允许 PadGuard。", "su 権限が拒否されました。KernelSU で PadGuard を許可してください。", "В su отказано. Разрешите PadGuard в KernelSU.", "คำขอ su ถูกปฏิเสธ กรุณาอนุญาต PadGuard ใน KernelSU"},
      {"guard_err_timeout", "su 응답이 없어서 중단했어요 (시간 초과). 다시 시도해 주세요.", "su did not answer, so it was stopped (timeout). Please try again.", "su 没有响应，已中止（超时）。请重试。", "su の応答がないため中断しました（タイムアウト）。もう一度お試しください。", "su не ответил, операция остановлена (тайм-аут). Повторите попытку.", "su ไม่ตอบสนองจึงหยุดไว้ (หมดเวลา) กรุณาลองใหม่"},
      {"guard_err_launch", "su를 실행할 수 없어요. 임시 루팅이 켜져 있는지 확인해 주세요.", "Could not run su. Check that temporary root is active.", "无法运行 su。请确认临时 root 已开启。", "su を実行できません。一時 root が有効か確認してください。", "Не удалось запустить su. Проверьте, что временный root активен.", "รัน su ไม่ได้ กรุณาตรวจสอบว่าเปิด root ชั่วคราวอยู่"},
      {"guard_err_failed", "제한을 바꾸지 못했어요: %1$s", "Could not change the limit: %1$s", "无法更改限制：%1$s", "制限を変更できませんでした: %1$s", "Не удалось изменить ограничение: %1$s", "เปลี่ยนการจำกัดไม่สำเร็จ: %1$s"},
      {"guard_err_verify", "명령은 실행됐지만 값이 바뀌지 않았어요. ADB 권한이나 임시 루팅 상태를 확인해 주세요.", "The command ran but the value did not change. Check the ADB permission or temporary root.", "命令已执行但值没有变化。请确认 ADB 权限或临时 root 状态。", "コマンドは実行されましたが値が変わりませんでした。ADB 権限または一時 root の状態を確認してください。", "Команда выполнилась, но значение не изменилось. Проверьте разрешение ADB или временный root.", "รันคำสั่งแล้วแต่ค่าไม่เปลี่ยน กรุณาตรวจสอบสิทธิ์ ADB หรือสถานะ root ชั่วคราว"},
      {"guard_copied_toast", "복사했어요.", "Copied.", "已复制。", "コピーしました。", "Скопировано.", "คัดลอกแล้ว"},
      {"copy_done_label", "✓ 복사됨", "✓ Copied", "✓ 已复制", "✓ コピーしました", "✓ Скопировано", "✓ คัดลอกแล้ว"},
      {"copy_failed_toast", "클립보드에 복사하지 못했어요. 상자를 길게 눌러 직접 복사해요.", "Could not copy to the clipboard. Long-press the box to copy it manually.", "无法复制到剪贴板。请长按文本框手动复制。", "クリップボードにコピーできませんでした。ボックスを長押しして手動でコピーしてください。", "Не удалось скопировать в буфер обмена. Нажмите и удерживайте поле, чтобы скопировать вручную.", "คัดลอกไปยังคลิปบอร์ดไม่ได้ กดค้างที่ช่องเพื่อคัดลอกเอง"},
      {"guard_detail_sync", "device_config sync_disabled_for_tests", "device_config sync_disabled_for_tests", "device_config sync_disabled_for_tests", "device_config sync_disabled_for_tests", "device_config sync_disabled_for_tests", "device_config sync_disabled_for_tests"},
      {"guard_val_sync_none", "켜짐 (기본 · none)", "On (default · none)", "开启（默认 · none）", "オン（既定 · none）", "Вкл. (по умолчанию · none)", "เปิด (ค่าเริ่มต้น · none)"},
      {"guard_val_sync_until_reboot", "재부팅까지 막힘", "Blocked until reboot", "屏蔽至重启", "再起動まで遮断", "Заблокировано до перезагрузки", "บล็อกจนกว่าจะรีบูต"},
      {"guard_val_sync_persistent", "영구 고정 (persistent)", "Permanently blocked (persistent)", "永久固定（persistent）", "永続固定（persistent）", "Постоянно заблокировано (persistent)", "บล็อกถาวร (persistent)"},
      {"guard_val_sync_legacy", "막힘 (지속 여부 확인 불가)", "Blocked (mode unknown)", "已屏蔽（无法区分时长）", "遮断済み（持続可否は不明）", "Заблокировано (режим неизвестен)", "บล็อกอยู่ (แยกโหมดไม่ได้)"},
      {"guard_val_sync_unknown", "확인 필요", "Check needed", "需要确认", "要確認", "Нужна проверка", "ต้องตรวจสอบ"},
      {"guard_sync_note", "재부팅 몇 분 뒤 GMS(Play 서비스)가 device_config 값을 처음 상태로 되돌릴 수 있어요. 동기화를 막으면(persistent) 이 값이 유지돼요.", "A few minutes after a reboot, GMS (Google Play services) can reset the device_config value. Blocking sync (persistent) keeps the value fixed.", "重启几分钟后，GMS（Google Play 服务）可能把 device_config 值恢复原状。屏蔽同步（persistent）后该值会保持固定。", "再起動の数分後に GMS（Google Play 開発者サービス）が device_config の値を初期状態へ戻すことがあります。同期を遮断（persistent）すると値が維持されます。", "Через несколько минут после перезагрузки GMS (Сервисы Google Play) может сбросить значение device_config. Блокировка синхронизации (persistent) закрепляет его.", "หลังรีบูตไม่กี่นาที GMS (Google Play Services) อาจรีเซ็ตค่า device_config กลับเป็นค่าเริ่มต้น การบล็อกการซิงก์ (persistent) จะทำให้ค่านี้อยู่คง"},
      {"guard_sync_btn_persist", "동기화 영구히 막기", "Block sync permanently", "永久屏蔽同步", "同期を永久に遮断", "Заблокировать синхронизацию навсегда", "บล็อกการซิงก์ถาวร"},
      {"guard_sync_btn_restore", "동기화 다시 켜기", "Turn sync back on", "重新开启同步", "同期を再びオンにする", "Снова включить синхронизацию", "เปิดการซิงก์กลับ"},
      {"guard_sync_need_root", "DeviceConfig 동기화는 su(임시 루팅) 또는 ADB로만 바꿀 수 있어요.", "DeviceConfig sync can only be changed with su (temporary root) or ADB.", "DeviceConfig 同步只能通过 su（临时 root）或 ADB 更改。", "DeviceConfig の同期は su（一時 root）または ADB でのみ変更できます。", "Синхронизацию DeviceConfig можно менять только через su (временный root) или ADB.", "การซิงก์ DeviceConfig เปลี่ยนได้ด้วย su (root ชั่วคราว) หรือ ADB เท่านั้น"},
      {"guard_sync_reset_title", "재부팅 후 값이 되돌아갈 수 있어요", "The value may reset after a reboot", "重启后该值可能被恢复", "再起動後に値が戻る可能性があります", "Значение может сброситься после перезагрузки", "ค่าอาจถูกรีเซ็ตหลังรีบูต"},
      {"guard_sync_reset_body", "동기화가 켜져 있으면 재부팅 몇 분 뒤 GMS가 max_phantom_processes를 초기화할 수 있어요. 아래 [동기화 영구히 막기]를 누르면 persistent로 고정해요.", "With sync on, GMS can reset max_phantom_processes a few minutes after a reboot. Tap [Block sync permanently] below to pin it with persistent.", "如果同步开启，GMS 可能在重启几分钟后重置 max_phantom_processes。点按下方[永久屏蔽同步]即可用 persistent 固定。", "同期がオンのままだと、再起動の数分後に GMS が max_phantom_processes を初期化することがあります。下の[同期を永久に遮断]を押すと persistent で固定できます。", "Пока синхронизация включена, GMS может сбросить max_phantom_processes через несколько минут после перезагрузки. Нажмите [Заблокировать синхронизацию навсегда] ниже, чтобы закрепить значение через persistent.", "ถ้าเปิดการซิงก์อยู่ GMS อาจรีเซ็ต max_phantom_processes หลังรีบูตไม่กี่นาที แตะ [บล็อกการซิงก์ถาวร] ด้านล่างเพื่อตรึงด้วย persistent"},
      {"guard_notice_sync_restored", "PadGuard가 막아 둔 DeviceConfig 동기화도 함께 되돌렸어요.", "The DeviceConfig sync block PadGuard applied was also restored.", "PadGuard 之前屏蔽的 DeviceConfig 同步也一并恢复了。", "PadGuard が遮断していた DeviceConfig 同期も一緒に戻しました。", "Блокировка синхронизации DeviceConfig, которую ставил PadGuard, тоже снята.", "คืนค่าการบล็อกการซิงก์ DeviceConfig ที่ PadGuard ตั้งไว้ให้ด้วยแล้ว"},
      {"guard_notice_sync_persisted", "DeviceConfig 동기화를 persistent로 고정했어요.", "DeviceConfig sync is now pinned with persistent.", "已用 persistent 固定 DeviceConfig 同步。", "DeviceConfig の同期を persistent で固定しました。", "Синхронизация DeviceConfig закреплена режимом persistent.", "ตรึงการซิงก์ DeviceConfig ด้วย persistent แล้ว"},
      {"guard_notice_sync_restored_now", "DeviceConfig 동기화를 다시 켰어요 (none).", "DeviceConfig sync is back on (none).", "已重新开启 DeviceConfig 同步（none）。", "DeviceConfig の同期を再びオンにしました（none）。", "Синхронизация DeviceConfig снова включена (none).", "เปิดการซิงก์ DeviceConfig กลับแล้ว (none)"},
      {"guard_cmd_sync_label", "DeviceConfig 동기화 (선택 · 재부팅 후 초기화 방지)", "DeviceConfig sync (optional · keeps the value after reboot)", "DeviceConfig 同步（可选 · 防止重启后被重置）", "DeviceConfig 同期（任意 · 再起動後の初期化を防止）", "Синхронизация DeviceConfig (необязательно · защита от сброса после перезагрузки)", "การซิงก์ DeviceConfig (ไม่บังคับ · กันรีเซ็ตหลังรีบูต)"},
      {"guard_cmd_sync_output", "막기: %1$s\n되돌리기: %2$s", "Block: %1$s\nRestore: %2$s", "屏蔽：%1$s\n恢复：%2$s", "遮断: %1$s\n戻す: %2$s", "Заблокировать: %1$s\nВернуть: %2$s", "บล็อก: %1$s\nคืนค่า: %2$s"},
      {"guard_cmd_copy_sync_persist", "동기화 막기 명령 복사", "Copy block-sync command", "复制屏蔽同步命令", "遮断コマンドをコピー", "Копировать команду блокировки", "คัดลอกคำสั่งบล็อกการซิงก์"},
      {"guard_cmd_copy_sync_restore", "동기화 되돌리기 명령 복사", "Copy restore-sync command", "复制恢复同步命令", "戻すコマンドをコピー", "Копировать команду возврата", "คัดลอกคำสั่งคืนค่าการซิงก์"},
      {"guard_cmd_sync_copied", "동기화 명령을 복사했어요.", "Copied the sync command.", "已复制同步命令。", "同期コマンドをコピーしました。", "Команда синхронизации скопирована.", "คัดลอกคำสั่งการซิงก์แล้ว"},
      {"sync_dialog_overline", "DEVICECONFIG SYNC", "DEVICECONFIG SYNC", "DEVICECONFIG SYNC", "DEVICECONFIG SYNC", "DEVICECONFIG SYNC", "DEVICECONFIG SYNC"},
      {"sync_dialog_persist_title", "DeviceConfig 동기화를 영구히 막을까요?", "Block DeviceConfig sync permanently?", "要永久屏蔽 DeviceConfig 同步吗？", "DeviceConfig の同期を永久に遮断しますか？", "Заблокировать синхронизацию DeviceConfig навсегда?", "บล็อกการซิงก์ DeviceConfig ถาวรหรือไม่?"},
      {"sync_dialog_persist_body", "테스트용 전역 스위치라 기기 전체의 DeviceConfig 동기화를 꺼요. 재부팅 후에도 max_phantom_processes 값이 GMS에 덮이지 않아요. 대신 다른 Android 설정의 자동 복구(RescueParty·롤백)가 막힐 수 있으니 OS 업데이트 전에는 [동기화 다시 켜기]로 되돌려 주세요.", "This is a device-wide test switch: it turns off DeviceConfig sync for the whole device, so max_phantom_processes is no longer overwritten by GMS after a reboot. In exchange, Android's automatic recovery (RescueParty, rollback) of other settings can be blocked, so turn it back on before an OS update.", "这是测试用全局开关，会关闭整台设备的 DeviceConfig 同步：重启后 max_phantom_processes 不再被 GMS 覆盖。但其他 Android 设置的自动恢复（RescueParty、回滚）可能被阻止，升级系统前请用[重新开启同步]恢复。", "テスト用の全体スイッチで、端末全体の DeviceConfig 同期をオフにします。再起動後も max_phantom_processes が GMS に上書きされなくなります。代わりに他の Android 設定の自動復旧（RescueParty・ロールバック）が止まることがあるため、OS 更新の前には[同期を再びオンにする]で戻してください。", "Это общесистемный тестовый переключатель: он отключает синхронизацию DeviceConfig для всего устройства, и после перезагрузки max_phantom_processes больше не перезаписывается GMS. Зато может остановиться автоматическое восстановление (RescueParty, откат) других настроек Android — перед обновлением ОС верните [Снова включить синхронизацию].", "นี่คือสวิตช์ทดสอบระดับอุปกรณ์ จะปิดการซิงก์ DeviceConfig ทั้งเครื่อง ทำให้ max_phantom_processes ไม่ถูก GMS เขียนทับหลังรีบูต แลกกับการที่ระบบกู้คืนอัตโนมัติ (RescueParty, rollback) ของการตั้งค่าอื่นอาจถูกบล็อก ก่อนอัปเดตระบบปฏิบัติการให้กด [เปิดการซิงก์กลับ] เพื่อคืนค่า"},
      {"sync_dialog_restore_title", "DeviceConfig 동기화를 다시 켤까요?", "Turn DeviceConfig sync back on?", "要重新开启 DeviceConfig 同步吗？", "DeviceConfig の同期を再びオンにしますか？", "Снова включить синхронизацию DeviceConfig?", "เปิดการซิงก์ DeviceConfig กลับหรือไม่?"},
      {"sync_dialog_restore_body", "동기화를 none으로 되돌려 기기 기본 상태로 돌려요. 그러면 재부팅 몇 분 뒤 GMS가 max_phantom_processes를 초기화할 수 있어요.", "This sets sync back to none, the device default. After a reboot, GMS may then reset max_phantom_processes a few minutes later.", "把同步恢复为 none 即设备默认状态。之后重启几分钟后，GMS 可能会把 max_phantom_processes 重置。", "同期を none（端末の既定）に戻します。その後は再起動の数分後に GMS が max_phantom_processes を初期化することがあります。", "Синхронизация вернётся к none — значению по умолчанию. После перезагрузки GMS снова сможет сбросить max_phantom_processes через несколько минут.", "ตั้งการซิงก์กลับเป็น none ซึ่งเป็นค่าเริ่มต้นของอุปกรณ์ หลังจากนั้น GMS อาจรีเซ็ต max_phantom_processes หลังรีบูตไม่กี่นาที"},
      {"sync_dialog_persist_ok", "고정하기", "Pin it", "固定", "固定する", "Закрепить", "ตรึงค่า"},
      {"sync_dialog_restore_ok", "되돌리기", "Restore", "恢复", "戻す", "Вернуть", "คืนค่า"},
      {"diag_btn_copy", "진단 로그 복사", "Copy log", "复制诊断日志", "診断ログをコピー", "Копировать лог", "คัดลอกบันทึกการวินิจฉัย"},
      {"diag_btn_share", "진단 공유", "Share report", "分享诊断", "診断を共有", "Поделиться отчётом", "แชร์การวินิจฉัย"},
      {"diag_copied", "진단 내용을 복사했어요.", "Diagnostic report copied.", "已复制诊断内容。", "診断内容をコピーしました。", "Диагностический отчёт скопирован.", "คัดลอกข้อมูลวินิจฉัยแล้ว"},
      {"diag_share_title", "PadGuard 진단 공유", "Share PadGuard diagnostic", "分享 PadGuard 诊断", "PadGuard の診断を共有", "Отправить отчёт PadGuard", "แชร์การวินิจฉัย PadGuard"},
      {"diag_caption", "상태·권한·동기화 값을 한 번에 복사해 문의나 디버깅에 써요. 토큰·파일 경로·셸 자격 증명은 자동으로 가려요.", "Copies the state, permissions and sync mode in one go for support or debugging. Tokens, file paths and shell credentials are masked automatically.", "一次性复制状态、权限与同步模式，用于反馈或调试。令牌、文件路径和 shell 凭据会自动遮盖。", "状態・権限・同期モードをまとめてコピーし、問い合わせやデバッグに使えます。トークン・ファイルパス・シェルの資格情報は自動で伏せます。", "Копирует состояние, права и режим синхронизации одним текстом для обращения или отладки. Токены, пути к файлам и учётные данные shell скрываются автоматически.", "คัดลอกสถานะ สิทธิ์ และโหมดซิงก์ไว้ในครั้งเดียว สำหรับสอบถามหรือแก้ไขข้อบกพร่อง โทเค็น เส้นทางไฟล์ และข้อมูลรับรองของเชลล์จะถูกปิดบังอัตโนมัติ"},
      {"notify_summary_attention_label", "점검 필요", "Needs attention", "需要检查", "要確認", "Требуют внимания", "ต้องตรวจสอบ"},
      {"notify_summary_ok_label", "모두 준비됨", "All set", "全部就绪", "すべて準備完了", "Всё готово", "พร้อมทั้งหมด"},
      {"notify_summary_attention_pill", "%1$d / %2$d", "%1$d / %2$d", "%1$d / %2$d", "%1$d / %2$d", "%1$d / %2$d", "%1$d / %2$d"},
      {"notify_summary_ok_pill", "%1$d개", "%1$d apps", "%1$d 个", "%1$d 個", "%1$d прил.", "%1$d แอป"},
      {"notify_sort_caption", "정렬은 화면에만 적용돼요. 저장된 순서는 그대로예요.", "Sorting only changes how the list is drawn; the saved order stays the same.", "排序只影响显示顺序，保存的顺序保持不变。", "並び替えは表示にだけ適用され、保存された順序はそのままです。", "Сортировка меняет только отображение — сохранённый порядок остаётся прежним.", "การเรียงมีผลเฉพาะการแสดงผล ลำดับที่บันทึกไว้ยังเหมือนเดิม"},
      {"tile_overline", "QUICK SETTINGS", "QUICK SETTINGS", "QUICK SETTINGS", "QUICK SETTINGS", "QUICK SETTINGS", "QUICK SETTINGS"},
      {"tile_guide_title", "빠른 설정 타일 추가", "Add the Quick Settings tile", "添加快捷设置磁贴", "クイック設定タイルを追加", "Добавьте плитку быстрых настроек", "เพิ่มไทล์การตั้งค่าด่วน"},
      {"tile_guide_summary", "상단 알림 패널을 내리면 있는 타일로 제한을 바로 껐다 켤 수 있어요.", "Toggle the limit right from the tile in the notification shade.", "在通知栏的磁贴上直接开关限制。", "通知パネルを下ろすと出るタイルから、制限をすぐ切り替えられます。", "Переключайте ограничение прямо с плитки в шторке уведомлений.", "สลับการจำกัดได้จากไทล์ในแผงการแจ้งเตือนโดยตรง"},
      {"tile_step1", "1. 화면 위에서 두 손가락으로 내려 빠른 설정 패널을 열어요.", "1. Swipe down with two fingers from the top to open Quick Settings.", "1. 从屏幕顶部用两根手指下滑打开快捷设置面板。", "1. 画面上部から 2 本指で下げてクイック設定パネルを開きます。", "1. Смахните двумя пальцами сверху вниз, чтобы открыть быстрые настройки.", "1. ปัดสองนิ้วจากด้านบนลงมาเพื่อเปิดแผงการตั้งค่าด่วน"},
      {"tile_step2", "2. 편집(연필) 아이콘을 누르고 타일 목록을 아래로 내려요.", "2. Tap the edit (pencil) icon and scroll the tile list down.", "2. 点按编辑（铅笔）图标并向下滚动磁贴列表。", "2. 編集（鉛筆）アイコンを押してタイル一覧を下へスクロールします。", "2. Нажмите значок редактирования (карандаш) и пролистайте список плиток вниз.", "2. แตะไอคอนแก้ไข (ดินสอ) แล้วเลื่อนรายการไทล์ลง"},
      {"tile_step3", "3. 'PadGuard 자식 프로세스 제한' 타일을 찾아 길게 눌러 위쪽으로 끌어다 놓아요.", "3. Find the 'PadGuard child-process limit' tile, then press and drag it up.", "3. 找到“PadGuard 子进程限制”磁贴，长按并拖到上方。", "3. 「PadGuard 子プロセス制限」タイルを見つけ、長押しして上へドラッグします。", "3. Найдите плитку «PadGuard: ограничение дочерних процессов» и перетащите её наверх.", "3. หาไทล์ 'PadGuard จำกัดโปรเซสลูก' แล้วกดค้างแล้วลากขึ้นด้านบน"},
      {"tile_step4", "4. 타일을 누르면 '제한 해제됨' / '제한 켜짐' / '권한 필요'가 바로 보여요.", "4. The tile shows 'Limit lifted' / 'Limit on' / 'Permission needed' at a glance.", "4. 磁贴上会直接显示“限制已解除”/“限制已开启”/“需要权限”。", "4. タイルには「制限解除済み」「制限オン」「権限が必要」がすぐ表示されます。", "4. На плитке сразу видно «Ограничение снято» / «Ограничение включено» / «Нужны права».", "4. บนไทล์จะเห็น 'ปลดการจำกัดแล้ว' / 'เปิดการจำกัดอยู่' / 'ต้องมีสิทธิ์' ทันที"},
      {"tile_note", "타일 상태는 패널을 열 때마다 새로 읽어요.", "The tile re-reads the live state every time the panel opens.", "每次打开面板时磁贴都会重新读取实时状态。", "タイルの状態はパネルを開くたびに読み直します。", "Плитка заново читает состояние при каждом открытии панели.", "ไทล์จะอ่านสถานะใหม่ทุกครั้งที่เปิดแผง"},
      {"tile_label", "자식 프로세스 제한", "Child-process limit", "子进程限制", "子プロセス制限", "Дочерние процессы", "จำกัดโปรเซสลูก"},
      {"tile_sub_lifted", "제한 해제됨", "Limit lifted", "限制已解除", "制限解除済み", "Ограничение снято", "ปลดการจำกัดแล้ว"},
      {"tile_sub_restricted", "제한 켜짐", "Limit on", "限制已开启", "制限オン", "Ограничение вкл.", "เปิดการจำกัดอยู่"},
      {"tile_sub_lifted_need_perm", "해제됨 · 권한 필요", "Lifted · permission needed", "已解除 · 需要权限", "解除済み · 権限が必要", "Снято · нужны права", "ปลดแล้ว · ต้องมีสิทธิ์"},
      {"tile_sub_restricted_need_perm", "제한 켜짐 · 권한 필요", "Limit on · permission needed", "限制已开启 · 需要权限", "制限オン · 権限が必要", "Вкл. · нужны права", "เปิดอยู่ · ต้องมีสิทธิ์"},
      {"tile_sub_need_perm", "권한 필요 (ADB/Root)", "Permission needed (ADB/root)", "需要权限（ADB/Root）", "権限が必要（ADB/Root）", "Нужны права (ADB/root)", "ต้องมีสิทธิ์ (ADB/Root)"},
      {"tile_sub_unknown", "확인 필요", "Check needed", "需要确认", "要確認", "Нужна проверка", "ต้องตรวจสอบ"},
      {"notify_overline", "NOTIFICATION GUARD", "NOTIFICATION GUARD", "NOTIFICATION GUARD", "NOTIFICATION GUARD", "NOTIFICATION GUARD", "NOTIFICATION GUARD"},
      {"notify_list_title", "지켜 볼 앱", "Apps to protect", "要守护的应用", "守るアプリ", "Защищаемые приложения", "แอปที่ต้องดูแล"},
      {"notify_list_summary", "알림이 끊기면 안 되는 앱만 모아 뒀어요. 배터리 최적화·알림 상태는 실제 값이고, 나머지는 바로가기로 열어요.", "Only the apps whose notifications must not drop. Battery and notification states are live values; the rest opens through shortcuts.", "只保留通知不能中断的应用。电池优化和通知状态是实际值，其余通过快捷入口打开。", "通知を切らしたくないアプリだけを並べています。バッテリー最適化・通知の状態は実際の値で、それ以外はショートカットで開きます。", "Только приложения, чьи уведомления нельзя терять. Состояние оптимизации батареи и уведомлений — настоящие значения, остальное открывается по ярлыкам.", "รวมเฉพาะแอปที่ห้ามพลาดการแจ้งเตือน สถานะแบตเตอรี่และสถานะการแจ้งเตือนเป็นค่าจริง ส่วนที่เหลือจะเปิดผ่านทางลัด"},
      {"notify_tracked_caption", "배터리 최적화 제외는 실제로 확인한 값이에요. 자동 시작은 ColorOS 내부 설정이라 화면만 열어 줘요.", "Battery-optimization exemption is a real live check. Auto-start is ColorOS-internal, so PadGuard only opens its screen.", "电池优化例外是实时检查值。自动启动是 ColorOS 内部设置，PadGuard 只为你打开对应页面。", "バッテリー最適化の除外は実際に確認した値です。自動起動は ColorOS 内部の設定なので、画面を開くだけです。", "Освобождение от оптимизации батареи проверяется по-настоящему. Автозапуск — внутренняя настройка ColorOS, поэтому открывается только её экран.", "การยกเว้นการเพิ่มประสิทธิภาพแบตเตอรี่ตรวจจากค่าจริง ส่วนการเริ่มอัตโนมัติเป็นการตั้งค่าภายใน ColorOS จึงเปิดหน้าให้เท่านั้น"},
      {"notify_empty_title", "아직 지켜 볼 앱이 없어요", "No apps to protect yet", "还没有要守护的应用", "守るアプリはまだありません", "Пока нет защищаемых приложений", "ยังไม่มีแอปที่ต้องดูแล"},
      {"notify_empty_text", "아래 [앱 추가]에서 앱을 검색해 더하거나, 기본 추천 앱을 불러와 주세요.", "Search and add apps under [Add app] below, or load the suggested apps.", "请在下方[添加应用]中搜索添加，或载入默认推荐应用。", "下の [アプリを追加] で検索して追加するか、おすすめのアプリを読み込んでください。", "Найдите и добавьте приложения в [Добавить приложение] ниже или загрузите рекомендуемые.", "ค้นหาและเพิ่มแอปใน [เพิ่มแอป] ด้านล่าง หรือโหลดแอปแนะนำ"},
      {"notify_btn_defaults", "기본 추천 앱 넣기", "Load suggested apps", "载入推荐应用", "おすすめアプリを読み込む", "Загрузить рекомендуемые", "โหลดแอปแนะนำ"},
      {"notify_added_toast", "%1$s 앱을 추가했어요.", "Added %1$s.", "已添加 %1$s。", "%1$s を追加しました。", "Добавлено: %1$s.", "เพิ่ม %1$s แล้ว"},
      {"notify_remove_desc", "%1$s 삭제", "Remove %1$s", "移除 %1$s", "%1$s を削除", "Убрать %1$s", "นำ %1$s ออก"},
      {"notify_remove_toast", "%1$s 앱을 목록에서 뺐어요.", "Removed %1$s from the list.", "已将 %1$s 从列表移除。", "%1$s をリストから外しました。", "%1$s убрано из списка.", "นำ %1$s ออกจากรายการแล้ว"},
      {"notify_not_installed", "설치 안 됨", "Not installed", "未安装", "未インストール", "Не установлено", "ยังไม่ได้ติดตั้ง"},
      {"notify_battery_exempt", "배터리 최적화 제외됨", "Battery optimization off", "已豁免电池优化", "バッテリー最適化 除外済み", "Без оптимизации батареи", "ยกเว้นการเพิ่มประสิทธิภาพแบตแล้ว"},
      {"notify_battery_limited", "배터리 최적화 제한 있음", "Battery optimization on", "电池优化限制中", "バッテリー最適化 制限あり", "Оптимизация батареи вкл.", "ถูกจำกัดโดยการเพิ่มประสิทธิภาพแบต"},
      {"notify_notif_allowed", "알림 허용됨", "Notifications allowed", "通知已允许", "通知 許可済み", "Уведомления разрешены", "อนุญาตการแจ้งเตือนแล้ว"},
      {"notify_notif_blocked", "알림 차단됨", "Notifications blocked", "通知已屏蔽", "通知 ブロック中", "Уведомления заблокированы", "การแจ้งเตือนถูกบล็อก"},
      {"notify_notif_unknown", "알림: 확인 필요", "Alerts: check needed", "通知：需要确认", "通知: 要確認", "Уведомления: нужна проверка", "การแจ้งเตือน: ต้องตรวจสอบ"},
      {"btn_battery", "배터리 설정", "Battery", "电池设置", "バッテリー設定", "Батарея", "ตั้งค่าแบตเตอรี่"},
      {"btn_autostart", "자동 시작", "Auto-start", "自动启动", "自動起動", "Автозапуск", "เริ่มอัตโนมัติ"},
      {"btn_notif", "알림 설정", "Notifications", "通知设置", "通知設定", "Уведомления", "ตั้งค่าการแจ้งเตือน"},
      {"btn_appinfo", "앱 정보", "App info", "应用信息", "アプリ情報", "О приложении", "ข้อมูลแอป"},
      {"notify_jump_fallback", "자동 시작 화면을 찾지 못해 앱 정보로 이동했어요. 거기서 [배터리]·[자동 시작]을 직접 찾아 주세요.", "The auto-start screen was not found, so App info opened instead. Look for [Battery] / [Auto-start] there.", "未找到自动启动页面，已打开应用信息。请在那里手动查找[电池]/[自动启动]。", "自動起動の画面が見つからなかったため、アプリ情報を開きました。そこで [バッテリー]・[自動起動] を探してください。", "Экран автозапуска не найден, поэтому открыто «О приложении». Найдите там [Батарея] / [Автозапуск].", "ไม่พบหน้าตั้งค่าการเริ่มอัตโนมัติ จึงเปิดข้อมูลแอปแทน กรุณาหา [แบตเตอรี่] / [เริ่มอัตโนมัติ] เองที่นั่น"},
      {"notify_jump_failed", "설정 화면을 열지 못했어요.", "Could not open the settings screen.", "无法打开设置页面。", "設定画面を開けませんでした。", "Не удалось открыть экран настроек.", "เปิดหน้าการตั้งค่าไม่สำเร็จ"},
      {"notify_footer_honest", "ColorOS의 자동 시작·최근 앱 잠금 상태는 앱이 읽을 수 없어요. 빠른 동결(com.oplus.athena)은 su가 있을 때 비활성화 여부만 읽고, PadGuard는 값을 지어내지 않아요.", "ColorOS does not expose auto-start or recents-lock state to apps. Fast freeze (com.oplus.athena) is read only as far as su allows (disabled or not), and PadGuard never invents values.", "ColorOS 不会向应用公开自动启动和最近任务锁定状态。快速冻结（com.oplus.athena）仅在 su 可用时读取是否停用，PadGuard 不会编造数值。", "ColorOS は自動起動・最近使ったアプリのロックの状態をアプリに公開しません。クイック凍結（com.oplus.athena）は su があるとき無効かどうかだけを読み、PadGuard は値をでっち上げません。", "ColorOS не раскрывает приложениям состояние автозапуска и блокировки в недавних. Быстрая заморозка (com.oplus.athena) читается только через su (отключена или нет); PadGuard не выдумывает значения.", "ColorOS ไม่เปิดเผยสถานะเริ่มอัตโนมัติและล็อกในแอปล่าสุดให้แอป การหยุดแข็งเร็ว (com.oplus.athena) อ่านได้เพียงว่าปิดใช้งานหรือไม่เมื่อมี su และ PadGuard ไม่แต่งค่าขึ้นเอง"},
      {"notify_add_overline", "ADD APP", "ADD APP", "ADD APP", "ADD APP", "ADD APP", "ADD APP"},
      {"notify_add_title", "앱 추가", "Add an app", "添加应用", "アプリを追加", "Добавить приложение", "เพิ่มแอป"},
      {"notify_add_summary", "이 기기에 설치된 앱을 검색해서 지켜 볼 목록에 넣어요.", "Search the apps installed on this device and add them to the list.", "搜索本机已安装的应用并加入列表。", "この端末にインストールされたアプリを検索してリストに追加します。", "Найдите приложения, установленные на устройстве, и добавьте их в список.", "ค้นหาแอปที่ติดตั้งบนอุปกรณ์นี้แล้วเพิ่มเข้าสู่รายการ"},
      {"notify_search_hint", "앱 이름 또는 패키지 검색", "Search app name or package", "搜索应用名称或包名", "アプリ名またはパッケージを検索", "Поиск по названию или пакету", "ค้นหาชื่อแอปหรือแพ็กเกจ"},
      {"notify_search_empty", "앱 이름을 입력하면 바로 찾아요.", "Type an app name to find it right away.", "输入应用名称即可查找。", "アプリ名を入力するとすぐに見つかります。", "Введите название приложения, чтобы найти его.", "พิมพ์ชื่อแอปเพื่อค้นหาได้ทันที"},
      {"notify_search_none", "검색 결과가 없어요.", "No results.", "没有搜索结果。", "検索結果がありません。", "Ничего не найдено.", "ไม่พบผลการค้นหา"},
      {"notify_search_all_caption", "설치된 앱 %1$d개 중 일부만 보여요. 검색하면 더 정확히 찾을 수 있어요.", "Showing some of %1$d installed apps. Search to find one faster.", "仅显示已安装的 %1$d 个应用中的一部分。搜索可以更快找到。", "インストール済み %1$d 個のうち一部を表示しています。検索すると早く見つかります。", "Показана часть из %1$d установленных приложений. Поиск поможет найти быстрее.", "แสดงบางส่วนจาก %1$d แอปที่ติดตั้งไว้ ค้นหาเพื่อหเร็วขึ้น"},
      {"notify_add_btn", "추가", "Add", "添加", "追加", "Добавить", "เพิ่ม"},
      {"notify_already_added", "추가됨", "Added", "已添加", "追加済み", "Добавлено", "เพิ่มแล้ว"},
      {"notify_tips_overline", "COLOROS TIPS", "COLOROS TIPS", "COLOROS TIPS", "COLOROS TIPS", "COLOROS TIPS", "COLOROS TIPS"},
      {"notify_tips_title", "최근 앱 잠금 · 빠른 동결", "Recents lock · fast freeze", "最近任务锁定 · 快速冻结", "最近アプリのロック · クイック凍結", "Блокировка в недавних · быстрая заморозка", "ล็อกแอปล่าสุด · หยุดแข็งเร็ว"},
      {"notify_tips_summary", "ColorOS가 알림을 늦게 줄 때 챙겨 볼 세 가지예요. 빠른 동결 상태는 su가 있을 때만 읽고, 나머지는 수동 확인이에요.", "Three things to check when ColorOS delays notifications. Fast-freeze status is read only when su is available; the rest are manual checks.", "ColorOS 延迟通知时值得检查的三件事。快速冻结状态仅在 su 可用时读取，其余需要手动确认。", "ColorOS が通知を遅らせるときに確認したい 3 つです。クイック凍結の状態は su があるときだけ読み、残りは手動確認です。", "Три вещи, которые стоит проверить, если ColorOS задерживает уведомления. Состояние быстрой заморозки читается только при наличии su, остальное — вручную.", "สามสิ่งที่ควรเช็กเมื่อ ColorOS ส่งการแจ้งเตือนช้า สถานะหยุดแข็งเร็วจะอ่านเฉพาะเมื่อมี su ส่วนที่เหลือตรวจด้วยมือ"},
      {"tip_lock_title", "최근 앱 잠금 (자물쇠)", "Lock in Recents (padlock)", "最近任务锁定（锁）", "最近アプリのロック（鍵）", "Блокировка в недавних (замок)", "ล็อกในแอปล่าสุด (แม่กุญแจ)"},
      {"tip_lock_body", "최근 앱 화면에서 앱 카드를 길게 누르고 [잠금]을 누르면 최근 앱 정리에서 지워지지 않아요. 카톡·메일·PadCTS·NextStop 같은 앱에 걸어 두세요. (수동 확인)", "In Recents, press and hold the app card and tap [Lock] so it survives clearing. Lock apps like KakaoTalk, Mail, PadCTS and NextStop. (Manual check)", "在最近任务界面长按应用卡片并点按[锁定]，清理时就不会被移除。给 KakaoTalk、邮件、PadCTS、NextStop 等应用加上锁定。（手动确认）", "最近使ったアプリでカードを長押しして [ロック] を押すと、一括消去でも残ります。カカオトーク・メール・PadCTS・NextStop などに掛けておきましょう。（手動確認）", "В недавних приложениях зажмите карточку и нажмите [Заблокировать], чтобы она не пропадала при очистке. Ставьте на KakaoTalk, почту, PadCTS и NextStop. (Ручная проверка)", "ในหน้าแอปล่าสุด กดค้างที่การ์ดแอปแล้วแตะ [ล็อก] แอปจะไม่หายเมื่อล้างรายการ ใช้กับ KakaoTalk เมล PadCTS และ NextStop (ตรวจด้วยมือ)"},
      {"tip_autostart_title", "자동 시작 허용", "Allow auto-start", "允许自动启动", "自動起動を許可", "Разрешить автозапуск", "อนุญาตเริ่มอัตโนมัติ"},
      {"tip_autostart_body", "위 앱 카드의 [자동 시작] 버튼으로 ColorOS 자동 시작 허용 목록에서 켜세요. (바로가기)", "Use the [Auto-start] button on each app card above to enable it in ColorOS's auto-start list. (Shortcut)", "使用上方应用卡片上的[自动启动]按钮，在 ColorOS 自动启动列表中开启。（快捷入口）", "上のアプリカードの [自動起動] ボタンで ColorOS の自動起動許可リストからオンにします。（ショートカット）", "Кнопка [Автозапуск] в карточке приложения выше открывает список автозапуска ColorOS. (Ярлык)", "ใช้ปุ่ม [เริ่มอัตโนมัติ] บนการ์ดแอปด้านบนเพื่อเปิดในรายการอนุญาตเริ่มอัตโนมัติของ ColorOS (ทางลัด)"},
      {"tip_athena_title", "빠른 동결 (com.oplus.athena)", "Fast freeze (com.oplus.athena)", "快速冻结（com.oplus.athena）", "クイック凍結（com.oplus.athena）", "Быстрая заморозка (com.oplus.athena)", "หยุดแข็งเร็ว (com.oplus.athena)"},
      {"tip_athena_body", "ColorOS의 Athena가 백그라운드 앱을 빠르게 동결하면 알림이 늦어질 수 있어요. 끄려면 아래 명령을 ADB 또는 su에서 직접 실행하세요. ColorOS의 빠른 동결 기능 전체가 꺼지니 필요할 때만 쓰세요.", "When ColorOS Athena fast-freezes background apps, notifications can arrive late. To turn it off, run the commands below yourself in ADB or su. This disables ColorOS fast-freeze altogether, so use it only if needed.", "ColorOS 的 Athena 快速冻结后台应用时，通知可能会延迟。要关闭，请在 ADB 或 su 中自行运行下面的命令。这会关闭 ColorOS 的整个快速冻结功能，请只在需要时使用。", "ColorOS の Athena がバックグラウンドアプリをクイック凍結すると通知が遅れることがあります。止めるには下のコマンドを ADB または su でご自身で実行してください。ColorOS のクイック凍結全体がオフになるので、必要なときだけ使ってください。", "Когда Athena в ColorOS быстро замораживает фоновые приложения, уведомления могут приходить с опозданием. Чтобы отключить, сами выполните команды ниже в ADB или su. Это отключает быструю заморозку ColorOS целиком, поэтому используйте только при необходимости.", "เมื่อ Athena ของ ColorOS หยุดแข็งแอปพื้นหลังเร็ว การแจ้งเตือนอาจมาช้า หากต้องการปิด ให้รันคำสั่งด้านล่างเองใน ADB หรือ su วิธีนี้ปิดการหยุดแข็งเร็วของ ColorOS ทั้งหมด ใช้เฉพาะเมื่อจำเป็น"},
      {"tip_athena_disable", "빠른 동결 끄기", "Disable fast freeze", "关闭快速冻结", "クイック凍結をオフ", "Отключить заморозку", "ปิดการหยุดแข็งเร็ว"},
      {"tip_athena_enable", "빠른 동결 되돌리기", "Re-enable fast freeze", "恢复快速冻结", "クイック凍結を戻す", "Вернуть заморозку", "คืนค่าการหยุดแข็งเร็ว"},
      {"tip_athena_copy", "빠른 동결 명령 복사", "Copy fast-freeze commands", "复制快速冻结命令", "クイック凍結コマンドをコピー", "Копировать команды заморозки", "คัดลอกคำสั่งหยุดแข็งเร็ว"},
      {"tip_athena_warn", "PadGuard는 이 명령을 자동으로 실행하지 않아요. 부작용을 확인한 뒤 직접 실행해 주세요.", "PadGuard never runs these commands automatically. Check the side effects and run them yourself.", "PadGuard 不会自动执行这些命令。请确认副作用后自行运行。", "PadGuard はこのコマンドを自動実行しません。影響を確認してからご自身で実行してください。", "PadGuard не запускает эти команды автоматически. Оцените последствия и выполните сами.", "PadGuard ไม่รันคำสั่งเหล่านี้เอง กรุณาตรวจผลข้างเคียงแล้วรันเอง"},
      {"tip_athena_copied", "빠른 동결 명령을 복사했어요.", "Fast-freeze commands copied.", "已复制快速冻结命令。", "クイック凍結コマンドをコピーしました。", "Команды заморозки скопированы.", "คัดลอกคำสั่งหยุดแข็งเร็วแล้ว"},
      {"guide_overline", "GUIDE", "GUIDE", "GUIDE", "GUIDE", "GUIDE", "GUIDE"},
      {"guide_title", "사용 방법과 한계", "How to use and limits", "使用方法与限制", "使い方と限界", "Как пользоваться и ограничения", "วิธีใช้และข้อจำกัด"},
      {"guide_summary", "처음 쓰는 분도 순서대로 따라 할 수 있게 정리했어요.", "Written so a first-time user can follow along step by step.", "整理成初次使用也能按顺序跟着做。", "初めての方でも順番に進められるようにまとめました。", "Расписано так, чтобы даже новичок всё сделал по шагам.", "เรียบเรียงให้ผู้ใช้ครั้งแรกทำตามได้ทีละขั้น"},
      {"guide_steps_title", "이렇게 써요", "How it works", "这样使用", "使い方", "Порядок действий", "วิธีใช้งาน"},
      {"guide_step1_title", "1. 자식 프로세스 제한 켜고 끄기", "1. Turn the child-process limit on and off", "1. 开关子进程限制", "1. 子プロセス制限をオン／オフ", "1. Включайте и снимайте ограничение", "1. เปิด-ปิดการจำกัดโปรเซสลูก"},
      {"guide_step1_body", "[보호 · 타일]에서 [제한 해제하기]를 누르면 끝이에요. 권한이 없으면 [권한과 명령] 카드의 ADB 명령을 PC에서 한 번 실행하거나, 임시 루팅(su)을 허용해 주세요.", "Tap [Lift the limit] on [Guard · Tile] and you're done. Without permission, run the ADB command from the Permissions card once on a PC or allow temporary root (su).", "在[守护 · 磁贴]中点按[解除限制]即可。没有权限时，请在电脑上运行一次[权限与命令]卡片中的 ADB 命令，或允许临时 root（su）。", "[ガード · タイル] で [制限を解除] を押せば完了です。権限がない場合は、[権限とコマンド] カードの ADB コマンドを PC で一度実行するか、一時 root（su）を許可してください。", "Нажмите [Снять ограничение] на вкладке [Защита] — готово. Без прав один раз выполните ADB-команду из карточки прав на ПК или разрешите временный root (su).", "แตะ [ปลดการจำกัด] ใน [การ์ด · ไทล์] ก็เสร็จ ถ้าไม่มีสิทธิ์ให้รันคำสั่ง ADB ในหัวข้อสิทธิ์บน PC หนึ่งครั้ง หรืออนุญาต root ชั่วคราว (su)"},
      {"guide_step2_title", "2. 빠른 설정 타일 달기", "2. Add the Quick Settings tile", "2. 添加快捷设置磁贴", "2. クイック設定タイルを追加", "2. Добавьте плитку быстрых настроек", "2. เพิ่มไทล์การตั้งค่าด่วน"},
      {"guide_step2_body", "알림 패널을 내려 편집(연필) → 'PadGuard 자식 프로세스 제한' 타일을 위로 끌어다 놓으세요. 이제 알림 패널에서 바로 껐다 켤 수 있어요.", "Open the notification shade → edit (pencil) → drag the 'PadGuard child-process limit' tile up. Now you can toggle it right from the shade.", "下拉通知栏 → 编辑（铅笔）→ 把“PadGuard 子进程限制”磁贴向上拖动。之后就能在通知栏直接开关。", "通知パネルを下ろして編集（鉛筆）→「PadGuard 子プロセス制限」タイルを上へドラッグします。これで通知パネルからすぐ切り替えられます。", "Откройте шторку → редактирование (карандаш) → перетащите плитку «PadGuard: ограничение дочерних процессов» наверх. Теперь её можно переключать прямо из шторки.", "เปิดแผงการแจ้งเตือน → แก้ไข (ดินสอ) → ลากไทล์ 'PadGuard จำกัดโปรเซสลูก' ขึ้นด้านบน ตอนนี้สลับได้จากแผงการแจ้งเตือนโดยตรง"},
      {"guide_step3_title", "3. 알림이 끊기는 앱 지키기", "3. Protect apps whose alerts drop", "3. 守护通知会断的应用", "3. 通知が途切れるアプリを守る", "3. Защитите приложения, у которых пропадают уведомления", "3. ดูแลแอปที่การแจ้งเตือนขาดหาย"},
      {"guide_step3_body", "[알림 점검]에서 앱을 검색해 추가하고, [배터리 설정]·[자동 시작]·[알림 설정] 버튼으로 해당 화면을 열어 허용해 주세요.", "On [Alerts · Check], search and add an app, then use [Battery], [Auto-start] and [Notifications] to open each screen and allow it.", "在[通知检查]中搜索并添加应用，再用[电池设置]、[自动启动]、[通知设置]按钮打开对应页面并允许。", "[通知チェック] でアプリを検索して追加し、[バッテリー設定]・[自動起動]・[通知設定] ボタンで各画面を開いて許可してください。", "На вкладке [Уведомления] найдите и добавьте приложение, затем кнопками [Батарея], [Автозапуск] и [Уведомления] откройте нужные экраны и разрешите.", "ใน [แจ้งเตือน] ค้นหาและเพิ่มแอป แล้วใช้ปุ่ม [ตั้งค่าแบตเตอรี่] [เริ่มอัตโนมัติ] [ตั้งค่าการแจ้งเตือน] เพื่อเปิดหน้าและอนุญาต"},
      {"guide_step4_title", "4. 테마·유리·아이콘 바꾸기", "4. Change theme, glass and icon", "4. 更改主题、玻璃与图标", "4. テーマ・ガラス・アイコンを変更", "4. Смените тему, стекло и значок", "4. เปลี่ยนธีม แก้ว และไอคอน"},
      {"guide_step4_body", "아래 설정에서 테마(자동/라이트/다크), 하단 바·카드 투명도, 언어, 앱 아이콘 5종을 바꿀 수 있어요. 아이콘은 앱 안 상단 로고도 바로 바뀌어요.", "Below you can change the theme (auto/light/dark), dock and card transparency, language and five app icons. The header logo inside the app switches instantly too.", "在下方设置中可以更改主题（自动/浅色/深色）、底栏与卡片透明度、语言和 5 种应用图标。应用内顶部标志也会立即切换。", "下の設定でテーマ（自動／ライト／ダーク）、下部バーとカードの透明度、言語、5 種類のアプリアイコンを変更できます。アイコンはアプリ内上部のロゴもすぐ切り替わります。", "Ниже можно сменить тему (авто/светлая/тёмная), прозрачность нижней панели и карточек, язык и один из пяти значков. Логотип в шапке приложения тоже меняется сразу.", "ด้านล่างเปลี่ยนธีม (อัตโนมัติ/สว่าง/มืด) ความโปร่งใสของแถบล่างและการ์ด ภาษา และไอคอนแอป 5 แบบได้ โลโก้ด้านบนในแอปจะเปลี่ยนตามทันที"},
      {"guide_perm_title", "권한 안내 (정확히 3개)", "Permissions (exactly three)", "权限说明（共 3 个）", "権限の説明（ちょうど 3 つ）", "Разрешения (ровно три)", "สิทธิ์ที่ใช้ (มี 3 รายการ)"},
      {"guide_perm_1", "INTERNET — 앱 내 업데이트 확인과 다운로드에만 사용해요.", "INTERNET — only for checking and downloading in-app updates.", "INTERNET — 仅用于检查并下载应用内更新。", "INTERNET — アプリ内アップデートの確認とダウンロードだけに使います。", "INTERNET — только для проверки и загрузки обновлений в приложении.", "INTERNET — ใช้เฉพาะตรวจและดาวน์โหลดอัปเดตในแอป"},
      {"guide_perm_2", "REQUEST_INSTALL_PACKAGES — 다운로드한 업데이트 APK의 설치 화면을 여는 데만 사용해요.", "REQUEST_INSTALL_PACKAGES — only to open the install screen for a downloaded update APK.", "REQUEST_INSTALL_PACKAGES — 仅用于打开已下载更新 APK 的安装界面。", "REQUEST_INSTALL_PACKAGES — ダウンロードした更新 APK のインストール画面を開くだけに使います。", "REQUEST_INSTALL_PACKAGES — только чтобы открыть экран установки скачанного APK обновления.", "REQUEST_INSTALL_PACKAGES — ใช้เฉพาะเปิดหน้าติดตั้ง APK อัปเดตที่ดาวน์โหลดมา"},
      {"guide_perm_3", "WRITE_SECURE_SETTINGS — ADB로 한 번 허용하면 루트 없이 자식 프로세스 제한을 바꿀 때만 사용해요. 허용하지 않아도 임시 루팅(su)으로 동작해요.", "WRITE_SECURE_SETTINGS — granted once via ADB; used only to change the child-process limit without root. Without it, temporary root (su) still works.", "WRITE_SECURE_SETTINGS — 通过 ADB 授予一次；仅用于无需 root 更改子进程限制。即使不授予，临时 root（su）也能工作。", "WRITE_SECURE_SETTINGS — ADB で一度許可すると、root なしで子プロセス制限を変えるときだけに使います。許可しなくても一時 root（su）で動きます。", "WRITE_SECURE_SETTINGS — выдаётся один раз через ADB и используется только для смены ограничения без root. Без него работает временный root (su).", "WRITE_SECURE_SETTINGS — อนุญาตครั้งเดียวทาง ADB ใช้เฉพาะเปลี่ยนการจำกัดโปรเซสลูกโดยไม่ต้อง root ถ้าไม่อนุญาตก็ใช้ root ชั่วคราว (su) ได้"},
      {"guide_perm_queries", "앱 목록은 런처가 있는 앱과 기본 추천 패키지만 조회해요(Android 11+ 패키지 가시성): com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel", "The app list only sees launchable apps plus the suggested packages (Android 11+ package visibility): com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel", "应用列表只查询带启动器的应用和默认推荐包（Android 11+ 包可见性）：com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel", "アプリ一覧はランチャーがあるアプリとおすすめパッケージだけを参照します（Android 11+ のパッケージ可視性）: com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel", "Список приложений видит только запускаемые приложения и рекомендованные пакеты (видимость пакетов Android 11+): com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel", "รายการแอปเห็นเฉพาะแอปที่มีไอคอนใน Launcher และแพ็กเกจแนะนำ (การมองเห็นแพ็กเกจ Android 11+): com.kakao.talk · com.sampleapp · com.google.android.gm · dev.warage.padcts · dev.warage.nextstop · dev.warage.padlink · dev.idroid.panel"},
      {"guide_limit_title", "솔직한 한계", "Honest limits", "如实的限制", "正直な限界", "Честные ограничения", "ข้อจำกัดตามจริง"},
      {"guide_limit_body", "자동 시작·최근 앱 잠금 상태는 ColorOS가 앱에 공개하지 않아 읽을 수 없어요(바로가기만 제공). 빠른 동결(com.oplus.athena)은 su가 있을 때만 패키지 목록을 읽어 활성/비활성화됨을 보여줘요. OPD2515 ColorOS 17 실기기에서 타일 표시와 su/ADB 토글의 실동작은 아직 검증 전이에요.", "ColorOS does not expose auto-start or recents-lock state, so PadGuard cannot read them (shortcuts only). Fast freeze (com.oplus.athena) is shown active/disabled by reading the package list only when su is available. On a physical OPD2515 running ColorOS 17 the tile rendering and the live su/ADB toggle have not been verified yet.", "ColorOS 不向应用公开自动启动和最近任务锁定状态，因此无法读取（仅提供快捷入口）。快速冻结（com.oplus.athena）仅在 su 可用时读取软件包列表，显示已启用/已停用。在 OPD2515 ColorOS 17 真机上，磁贴显示和 su/ADB 实际切换尚未验证。", "自動起動・最近使ったアプリのロックの状態は ColorOS がアプリに公開しないため読めません（ショートカットのみ）。クイック凍結（com.oplus.athena）は su があるときだけパッケージ一覧を読み、有効／無効を表示します。OPD2515 ColorOS 17 の実機でのタイル表示と su/ADB の実動作はまだ未検証です。", "ColorOS не раскрывает приложениям состояние автозапуска и блокировки в недавних, поэтому прочитать их нельзя (только ярлыки). Быстрая заморозка (com.oplus.athena) показывается как «Активно»/«Отключено»: список пакетов читается только при наличии su. На реальном OPD2515 с ColorOS 17 отображение плитки и переключение через su/ADB ещё не проверены.", "ColorOS ไม่เปิดเผยสถานะเริ่มอัตโนมัติและล็อกในแอปล่าสุดให้แอป จึงอ่านไม่ได้ (ให้เฉพาะทางลัด) การหยุดแข็งเร็ว (com.oplus.athena) จะแสดงว่าทำงานอยู่หรือปิดใช้งานแล้ว โดยอ่านรายการแพ็กเกจเฉพาะเมื่อมี su การแสดงไทล์และการสลับด้วย su/ADB บน OPD2515 ColorOS 17 จริงยังไม่ได้ตรวจสอบ"},
      {"guide_link_readme", "GitHub 저장소", "GitHub repository", "GitHub 仓库", "GitHub リポジトリ", "Репозиторий GitHub", "ที่เก็บ GitHub"},
      {"guide_link_releases", "최신 릴리스", "Latest release", "最新发布", "最新リリース", "Последний релиз", "รีลีสล่าสุด"},
      {"guide_link_padcts", "PadCTS 릴리스", "PadCTS release", "PadCTS 发布", "PadCTS リリース", "Релиз PadCTS", "รีลีส PadCTS"},
      {"icon_classic", "클래식 가드", "Classic Guard", "经典守护", "クラシックガード", "Классика", "คลาสสิกการ์ด"},
      {"icon_mono", "모노 다크", "Mono Dark", "纯黑", "モノダーク", "Моно тёмный", "โมโนดาร์ก"},
      {"icon_white", "미니멀 화이트", "Minimal White", "极简白", "ミニマルホワイト", "Минимал белый", "มินิมอลไวต์"},
      {"icon_tile", "퀵 타일", "Quick Tile", "快捷磁贴", "クイックタイル", "Плитка", "ไทล์ด่วน"},
      {"icon_bell", "알림 가드", "Alert Guard", "通知守护", "通知ガード", "Страж уведомлений", "การ์ดแจ้งเตือน"},
      {"notify_recheck", "전부 재점검", "Re-check all", "全部重新检查", "すべて再確認", "Проверить всё", "ตรวจสอบทั้งหมด"},
      {"notify_rechecking", "점검 중…", "Checking…", "检查中…", "確認中…", "Проверка…", "กำลังตรวจสอบ…"},
      {"guard_cmd_verify_label", "현재 값 확인 명령 (Android 버전에 맞춤)", "Read current values (matched to your Android version)", "读取当前值（按你的 Android 版本）", "現在値を確認するコマンド（Android バージョン対応）", "Команды чтения текущих значений (под вашу версию Android)", "คำสั่งอ่านค่าปัจจุบัน (เหมาะกับเวอร์ชัน Android ของคุณ)"},
      {"guard_cmd_copy_verify", "확인 명령 복사", "Copy check commands", "复制检查命令", "確認コマンドをコピー", "Копировать команды проверки", "คัดลอกคำสั่งตรวจสอบ"},
      {"guard_cmd_verify_caption", "Android 12는 is_sync_disabled_for_tests(true/false), Android 13+는 get_sync_disabled_for_tests(persistent/until_reboot/none)를 써요. 파이프(|) 명령은 adb shell \"...\"처럼 따옴표로 감싸 Windows CMD에서도 그대로 돼요(findstr도 가능). 마지막 dumpsys 줄은 device_config가 null이어도 실제로 적용 중인 max_phantom_processes를 보여줘요.", "Android 12 uses is_sync_disabled_for_tests (true/false); Android 13+ uses get_sync_disabled_for_tests (persistent/until_reboot/none). Pipe (|) commands are quoted as adb shell \"...\" so they also work in Windows CMD (findstr works too). The last dumpsys line shows the max_phantom_processes actually enforced even when device_config answers null.", "Android 12 使用 is_sync_disabled_for_tests（true/false），Android 13+ 使用 get_sync_disabled_for_tests（persistent/until_reboot/none）。含管道（|）的命令像 adb shell \"...\" 一样加引号即可在 Windows CMD 中运行（findstr 也可）。最后一行 dumpsys 即使 device_config 为 null 也会显示实际生效的 max_phantom_processes。", "Android 12 は is_sync_disabled_for_tests（true/false）、Android 13+ は get_sync_disabled_for_tests（persistent/until_reboot/none）を使います。パイプ（|）を含むコマンドは adb shell \"...\" のように引用符で囲めば Windows CMD でもそのまま動きます（findstr も可）。最後の dumpsys 行は device_config が null でも実際に適用中の max_phantom_processes を表示します。", "Android 12 использует is_sync_disabled_for_tests (true/false), Android 13+ — get_sync_disabled_for_tests (persistent/until_reboot/none). Команды с конвейером (|) заключены в кавычки как adb shell \"...\" и работают даже в Windows CMD (findstr тоже подойдёт). Последняя строка dumpsys показывает реально действующее значение max_phantom_processes, даже когда device_config отвечает null.", "Android 12 ใช้ is_sync_disabled_for_tests (true/false) ส่วน Android 13+ ใช้ get_sync_disabled_for_tests (persistent/until_reboot/none) คำสั่งที่มีไพป์ (|) ครอบด้วยเครื่องหมายคำพูดเป็น adb shell \"...\" จึงรันได้ใน Windows CMD ด้วย (ใช้ findstr ก็ได้) บรรทัด dumpsys สุดท้ายจะแสดง max_phantom_processes ที่ใช้จริงแม้ device_config จะตอบ null"},
      {"guard_note_partial", "32개 초과 제한만 풀려 있어요. 과도한 CPU 사용 종료 검사는 아직 켜져 있어요(백그라운드에서만). 둘 다 끄려면 설정 값도 0으로 낮추세요.", "Only the 32-process cap is lifted. Android's excessive-CPU kill check is still on (for backgrounded apps). To turn that off too, also set the global switch to 0.", "仅解除了超过 32 个的限制。过度 CPU 使用终止检查仍在运行（仅限后台应用）。要一并关闭，请把设置值也改为 0。", "32 個超えの制限だけが解除されています。過剰な CPU 使用による終了チェックはまだ有効です（バックグラウンドのアプリのみ）。両方オフにするには設定値も 0 にしてください。", "Снят только лимит в 32 процесса. Проверка на чрезмерное использование CPU всё ещё включена (для фоновых приложений). Чтобы отключить и её, установите значение настройки в 0.", "ปลดได้เฉพาะขีดจำกัดเกิน 32 โปรเซส การตรวจและปิดแอปที่ใช้ CPU มากยังทำงานอยู่ (เฉพาะแอปเบื้องหลัง) ถ้าจะปิดด้วย ให้ตั้งค่าตัวตั้งเป็น 0 ด้วย"},
      {"tip_athena_status_label", "빠른 동결 상태 (su 읽기 전용)", "Fast-freeze status (read-only via su)", "快速冻结状态（su 只读）", "クイック凍結の状態（su 読み取り専用）", "Состояние быстрой заморозки (только чтение через su)", "สถานะหยุดแข็งเร็ว (อ่านอย่างเดียวผ่าน su)"},
      {"tip_athena_status_enabled", "활성", "Active", "已启用", "有効", "Активно", "ทำงานอยู่"},
      {"tip_athena_status_disabled", "비활성화됨", "Disabled", "已停用", "無効", "Отключено", "ปิดใช้งานแล้ว"},
      {"tip_athena_status_unknown", "미확인", "Unconfirmed", "未确认", "未確認", "Не подтверждено", "ยังไม่ยืนยัน"},
      {"tip_athena_status_checking", "확인 중…", "Checking…", "检查中…", "確認中…", "Проверка…", "กำลังตรวจสอบ…"},
      {"tip_athena_status_caption", "su로 패키지 목록만 읽어요. 상태를 자동으로 바꾸지 않아요.", "Reads only the package list through su. PadGuard never changes the state on its own.", "仅通过 su 读取软件包列表，不会自动更改状态。", "su でパッケージ一覧だけを読みます。状態は自動で変更しません。", "Через su читается только список пакетов. Состояние не меняется автоматически.", "อ่านเฉพาะรายการแพ็กเกจผ่าน su ไม่เปลี่ยนสถานะให้เอง"},
      {"tip_athena_need_root", "su(임시 루트)가 있을 때만 읽을 수 있어요. 지금은 미확인으로 표시해요.", "It can be read only while su (temporary root) is available, so it is shown as unconfirmed.", "仅有 su（临时 root）时可读取，现在显示为未确认。", "su（一時 root）があるときだけ読み取れるため、いまは未確認と表示しています。", "Прочитать можно только при наличии su (временный root), поэтому показано «Не подтверждено».", "อ่านได้เฉพาะเมื่อมี su (root ชั่วคราว) ตอนนี้จึงแสดงว่ายังไม่ยืนยัน"},
      {"backup_sub_title", "목록 백업 · 복원 (JSON)", "Back up · restore the list (JSON)", "列表备份 · 恢复（JSON）", "一覧のバックアップ · 復元（JSON）", "Резервная копия · восстановление (JSON)", "สำรอง · กู้คืนรายการ (JSON)"},
      {"backup_caption", "지금 지켜 볼 앱 목록을 JSON으로 복사해 두었다가 초기화·기기 변경 후 붙여넣어 되살려요.", "Copy the current tracked-app list as JSON and paste it back after a reset or on another device.", "把当前跟踪的应用列表复制为 JSON，重置或换设备后粘贴恢复。", "いま追跡しているアプリ一覧を JSON でコピーしておき、初期化や機種変更のあとに貼り付けて復元します。", "Скопируйте текущий список приложений в JSON и вставьте его после сброса или на другом устройстве.", "คัดลอกรายการแอปที่ติดตามตอนนี้เป็น JSON แล้ววางกลับหลังรีเซ็ตหรือเปลี่ยนเครื่อง"},
      {"backup_copy_btn", "목록 백업 복사", "Copy list backup", "复制列表备份", "一覧のバックアップをコピー", "Копировать копию списка", "คัดลอกสำรองรายการ"},
      {"backup_copied", "추적 앱 목록 JSON을 복사했어요.", "Tracked-app list JSON copied.", "已复制跟踪应用列表 JSON。", "追跡アプリ一覧の JSON をコピーしました。", "JSON списка отслеживаемых приложений скопирован.", "คัดลอก JSON รายการแอปที่ติดตามแล้ว"},
      {"backup_hint", "여기에 백업 JSON을 붙여넣으세요", "Paste the backup JSON here", "在此粘贴备份 JSON", "ここにバックアップ JSON を貼り付け", "Вставьте сюда JSON резервной копии", "วาง JSON สำรองที่นี่"},
      {"backup_restore_btn", "붙여넣은 목록 복원", "Restore the pasted list", "恢复粘贴的列表", "貼り付けた一覧を復元", "Восстановить вставленный список", "กู้คืนรายการที่วางไว้"},
      {"backup_invalid", "백업 형식이 아니거나 복원할 앱이 없어요.", "That is not a backup, or it has no apps to restore.", "不是备份格式，或没有可恢复的应用。", "バックアップ形式ではないか、復元できるアプリがありません。", "Это не резервная копия или в ней нет приложений для восстановления.", "ไม่ใช่รูปแบบสำรอง หรือไม่มีแอปให้กู้คืน"},
      {"backup_dialog_title", "추적 앱 목록 복원", "Restore the tracked-app list", "恢复跟踪应用列表", "追跡アプリ一覧を復元", "Восстановить список отслеживаемых приложений", "กู้คืนรายการแอปที่ติดตาม"},
      {"backup_dialog_body", "유효한 앱 %1$d개를 찾았어요(건너뜀 %2$d개). 지금 목록(%3$d개)에 합칠지, 덮어쓸지 고르세요.", "Found %1$d valid apps (%2$d skipped). Merge them into the current list (%3$d apps) or replace it?", "找到 %1$d 个有效应用（跳过 %2$d 个）。要合并到当前列表（%3$d 个）还是覆盖？", "有効なアプリを %1$d 件見つけました（%2$d 件スキップ）。現在の一覧（%3$d 件）に追加するか、上書きするかを選んでください。", "Найдено %1$d подходящих приложений (пропущено %2$d). Добавить их к текущему списку (%3$d) или заменить его?", "พบแอปที่ใช้ได้ %1$d แอป (ข้าม %2$d) เลือกว่าจะรวมกับรายการปัจจุบัน (%3$d แอป) หรือเขียนทับ"},
      {"backup_merge_btn", "합치기", "Merge", "合并", "追加する", "Добавить", "รวม"},
      {"backup_replace_btn", "덮어쓰기", "Replace", "覆盖", "上書き", "Заменить", "เขียนทับ"},
      {"backup_restored_merge", "추적 앱 목록에 %1$d개를 더했어요.", "Added %1$d apps to the tracked list.", "已向跟踪列表添加 %1$d 个应用。", "追跡アプリ一覧に %1$d 件追加しました。", "В список отслеживаемых добавлено %1$d прил.", "เพิ่ม %1$d แอปในรายการที่ติดตามแล้ว"},
      {"backup_restored_replace", "추적 앱 목록을 %1$d개로 교체했어요.", "Replaced the tracked list with %1$d apps.", "已将跟踪列表替换为 %1$d 个应用。", "追跡アプリ一覧を %1$d 件で置き換えました。", "Список отслеживаемых заменён на %1$d прил.", "แทนที่รายการที่ติดตามด้วย %1$d แอปแล้ว"},
      {"notify_filter_all", "전체 %1$d", "All %1$d", "全部 %1$d", "すべて %1$d", "Все %1$d", "ทั้งหมด %1$d"},
      {"notify_filter_attention", "점검 필요 %1$d", "Needs check %1$d", "需要检查 %1$d", "要確認 %1$d", "Нужна проверка %1$d", "ต้องตรวจสอบ %1$d"},
      {"notify_filter_all_desc", "전체 앱 보기", "Show all apps", "显示全部应用", "すべてのアプリを表示", "Показать все приложения", "แสดงแอปทั้งหมด"},
      {"notify_filter_attention_desc", "점검 필요한 앱만 보기", "Show only apps that need a check", "仅显示需要检查的应用", "要確認のアプリだけ表示", "Показать только приложения, которым нужна проверка", "แสดงเฉพาะแอปที่ต้องตรวจสอบ"},
      {"notify_all_checks_done", "전체 알림 체크 완료", "All checks passed", "通知检查全部完成", "通知チェックすべて完了", "Все проверки пройдены", "ตรวจการแจ้งเตือนครบแล้ว"},
      {"notify_filter_empty", "점검 필요한 앱이 없어요. 모두 체크를 마쳤어요.", "No app needs a check — every tracked app is all set.", "没有需要检查的应用，全部已完成。", "確認が必要なアプリはありません。すべて完了しています。", "Приложений, которым нужна проверка, нет — всё готово.", "ไม่มีแอปที่ต้องตรวจสอบ ตรวจครบทุกแอปแล้ว"},
      {"notify_whitelist_title", "배터리 최적화 제외 일괄 ADB 명령", "Batch ADB commands for battery exemption", "批量免除电池优化的 ADB 命令", "バッテリー最適化除外の一括 ADB コマンド", "Пакетные команды ADB для исключения из оптимизации батареи", "คำสั่ง ADB แบบชุดสำหรับยกเว้นการปรับแต่งแบตเตอรี่"},
      {"notify_whitelist_caption", "PC에서 ADB로 실행하면 배터리 최적화 제외가 필요한 추적 앱 %1$d개를 Doze 화이트리스트(설정의 '제한 없음')에 추가해요.", "Run these with ADB on a PC to add the %1$d tracked apps that still need it to the Doze allowlist (the 'Unrestricted' battery setting).", "在电脑上通过 ADB 运行，即可把仍需设置的 %1$d 个跟踪应用加入 Doze 白名单（设置中的“不受限制”）。", "PC の ADB で実行すると、バッテリー最適化の除外が必要な追跡アプリ %1$d 件を Doze ホワイトリスト（設定の「制限なし」）に追加します。", "Выполните это через ADB на ПК, чтобы добавить %1$d отслеживаемых приложений, которым нужно исключение, в белый список Doze (настройка «Без ограничений»).", "รันผ่าน ADB บนพีซีเพื่อเพิ่มแอปที่ติดตาม %1$d แอปที่ยังต้องตั้งค่าเข้าบัญชีอนุญาต Doze (การตั้งค่า 'ไม่จำกัด')"},
      {"notify_whitelist_none", "배터리 최적화 제외가 필요한 추적 앱이 없어요.", "No tracked app needs a battery-optimization exemption.", "没有需要免除电池优化的跟踪应用。", "バッテリー最適化の除外が必要な追跡アプリはありません。", "Нет отслеживаемых приложений, которым нужно исключение из оптимизации батареи.", "ไม่มีแอปที่ติดตามที่ต้องยกเว้นการปรับแต่งแบตเตอรี่"},
      {"notify_whitelist_copy", "%1$d개 ADB 명령 복사", "Copy %1$d ADB commands", "复制 %1$d 条 ADB 命令", "%1$d 件の ADB コマンドをコピー", "Копировать команды ADB (%1$d)", "คัดลอกคำสั่ง ADB %1$d รายการ"},
      {"notify_whitelist_copied", "배터리 최적화 제외 ADB 명령 %1$d개를 복사했어요.", "Copied %1$d battery-exemption ADB commands.", "已复制 %1$d 条免除电池优化的 ADB 命令。", "バッテリー最適化除外の ADB コマンド %1$d 件をコピーしました。", "Скопировано команд ADB для исключения из оптимизации: %1$d.", "คัดลอกคำสั่ง ADB ยกเว้นการปรับแต่งแบตเตอรี่ %1$d รายการแล้ว"},
      {"notify_whitelist_hint", "PC에서 한 번 실행하면 돼요. ColorOS는 재부팅·앱 업데이트 후 되돌릴 수 있으니 [다시 확인]으로 상태를 다시 봐 주세요. 빼려면 +를 -로 바꿔 실행하세요.", "Run them once on a PC. ColorOS may undo the exemption after a reboot or app update, so check again with [Check again]. To remove it, change + to - in the same command.", "在电脑上运行一次即可。ColorOS 可能在重启或应用更新后恢复设置，请用[重新检查]再次确认。要移除时把 + 改成 - 运行。", "PC で一度実行すれば十分です。ColorOS は再起動・アプリ更新後に元に戻すことがあるため、[再確認]で状態をもう一度確認してください。外すときは + を - に変えて実行します。", "Достаточно выполнить один раз на ПК. ColorOS может сбросить исключение после перезагрузки или обновления приложения — проверьте снова через [Проверить снова]. Чтобы убрать исключение, замените + на - в той же команде.", "รันครั้งเดียวบนพีซี ColorOS อาจคืนค่าหลังรีบูตหรืออัปเดตแอป จึงควรตรวจสอบอีกครั้งด้วย [ตรวจสอบอีกครั้ง] หากต้องการยกเลิก ให้เปลี่ยน + เป็น - แล้วรัน"},
      {"backup_dialog_exported", "백업 시각: %1$s", "Exported at: %1$s", "备份时间：%1$s", "バックアップ日時: %1$s", "Создано: %1$s", "ส่งออกเมื่อ: %1$s"},
      {"backup_invalid_empty", "붙여넣은 내용이 비어 있어요.", "The pasted text is empty.", "粘贴的内容为空。", "貼り付けた内容が空です。", "Вставленный текст пуст.", "ข้อความที่วางว่างเปล่า"},
      {"backup_invalid_too_large", "붙여넣은 내용이 너무 커서 복원할 수 없어요 (최대 약 1 MB).", "The pasted text is too large to restore (about 1 MB max).", "粘贴的内容过大，无法恢复（最多约 1 MB）。", "貼り付けた内容が大きすぎて復元できません（最大約 1 MB）。", "Вставленный текст слишком большой для восстановления (максимум около 1 МБ).", "ข้อความที่วางมีขนาดใหญ่เกินกว่าจะกู้คืนได้ (สูงสุดประมาณ 1 MB)"},
      {"backup_invalid_bad_json", "JSON 형식이 손상돼 읽을 수 없어요. 닫는 괄호와 따옴표를 확인해 주세요.", "The JSON is malformed and cannot be read. Check the closing brackets and quotes.", "JSON 格式已损坏，无法读取。请检查括号和引号是否闭合。", "JSON の形式が壊れていて読み取れません。閉じ括弧と引用符を確認してください。", "JSON повреждён и не читается. Проверьте закрывающие скобки и кавычки.", "รูปแบบ JSON เสียหายจนอ่านไม่ได้ โปรดตรวจสอบวงเล็บปิดและเครื่องหมายคำพูด"},
      {"backup_invalid_no_packages", "PadGuard 백업 형식이지만 packages 목록이 없어요.", "This looks like a PadGuard backup but has no packages list.", "这是 PadGuard 备份格式，但缺少 packages 列表。", "PadGuard のバックアップ形式ですが packages リストがありません。", "Это похоже на копию PadGuard, но в ней нет списка packages.", "ดูเหมือนไฟล์สำรองของ PadGuard แต่ไม่มีรายการ packages"},
      {"backup_invalid_schema", "이 백업의 형식(schema)이나 버전은 이 PadGuard가 지원하지 않아요.", "This backup's schema or version is not supported by this PadGuard.", "此备份的格式（schema）或版本不受此 PadGuard 支持。", "このバックアップの形式（schema）またはバージョンは、この PadGuard では対応していません。", "Формат (schema) или версия этой копии не поддерживаются этой версией PadGuard.", "รูปแบบ (schema) หรือเวอร์ชันของไฟล์สำรองนี้ไม่รองรับโดย PadGuard นี้"},
      {"backup_invalid_empty_list", "백업에 복원할 앱이 들어 있지 않아요.", "The backup contains no apps to restore.", "备份中没有可恢复的应用。", "バックアップに復元できるアプリが入っていません。", "В резервной копии нет приложений для восстановления.", "ไฟล์สำรองไม่มีแอปสำหรับกู้คืน"},
      {"backup_invalid_no_valid", "유효한 앱 패키지가 없어요 (%1$d개 항목을 건너뛰었어요).", "No valid app packages were found (%1$d entries skipped).", "没有有效的应用包名（已跳过 %1$d 项）。", "有効なアプリのパッケージがありません（%1$d 件をスキップ）。", "Действительных имён пакетов не найдено (пропущено записей: %1$d).", "ไม่พบชื่อแพ็กเกจแอปที่ถูกต้อง (ข้ามไป %1$d รายการ)"},
      {"update_corrupt_text", "내려받은 APK가 손상돼 안드로이드가 읽지 못해요. 손상된 파일은 삭제했으니 릴리스 페이지에서 다시 받아 주세요.", "The downloaded APK is corrupt and Android cannot read it. The bad file was deleted; download it again from the release page.", "下载的 APK 已损坏，Android 无法读取。已删除损坏的文件，请从版本发布页重新下载。", "ダウンロードした APK が破損していて Android が読み取れません。壊れたファイルは削除したので、リリースページからもう一度ダウンロードしてください。", "Скачанный APK повреждён, и Android не может его прочитать. Испорченный файл удалён — скачайте заново со страницы релиза.", "APK ที่ดาวน์โหลดเสียหาย Android จึงอ่านไม่ได้ ลบไฟล์ที่เสียแล้ว กรุณาดาวน์โหลดใหม่จากหน้ารีลีส"},
      {"update_corrupt_status", "내려받은 APK가 손상돼 설치할 수 없어요. 다시 내려받아 주세요.", "The downloaded APK is corrupt and cannot be installed. Please download it again.", "下载的 APK 已损坏，无法安装。请重新下载。", "ダウンロードした APK が破損しているためインストールできません。もう一度ダウンロードしてください。", "Скачанный APK повреждён и не может быть установлен. Скачайте заново.", "APK ที่ดาวน์โหลดเสียหาย จึงติดตั้งไม่ได้ กรุณาดาวน์โหลดอีกครั้ง"},
      {"notify_whitelist_show_restore", "배터리 제외 되돌리기 명령 (-) 보기", "Show restore (-) commands", "查看撤销 (-) 命令", "元に戻す (-) コマンドを表示", "Показать отмену (-)", "ดูคำสั่งย้อนกลับ (-)"},
      {"notify_whitelist_show_add", "배터리 제외 명령 (+) 보기", "Show exemption (+) commands", "查看免除 (+) 命令", "除外 (+) コマンドを表示", "Показать команды (+)", "ดูคำสั่งยกเว้น (+)"},
      {"notify_whitelist_restore_caption", "PC에서 ADB로 실행하면 이미 배터리 최적화에서 제외된 추적 앱 %1$d개를 Doze 화이트리스트에서 빼요(설정의 '제한 없음' 해제).", "Run these with ADB on a PC to remove the %1$d exempt tracked apps from the Doze allowlist (turning off the 'Unrestricted' battery setting).", "在电脑上通过 ADB 运行，即可把已免除电池优化的 %1$d 个跟踪应用从 Doze 白名单中移除（关闭设置中的“不受限制”）。", "PC の ADB で実行すると、すでにバッテリー最適化を除外した追跡アプリ %1$d 件を Doze ホワイトリストから外します（設定の「制限なし」を解除）。", "Выполните это через ADB на ПК, чтобы убрать %1$d отслеживаемых приложений, уже исключённых из оптимизации, из белого списка Doze (снять «Без ограничений»).", "รันผ่าน ADB บนพีซีเพื่อนำแอปที่ติดตาม %1$d แอปที่ยกเว้นการปรับแต่งแบตเตอรี่แล้วออกจากบัญชีอนุญาต Doze (ปิด 'ไม่จำกัด')"},
      {"notify_whitelist_restore_copy", "%1$d개 되돌리기 명령 복사", "Copy %1$d restore commands", "复制 %1$d 条撤销命令", "%1$d 件の戻すコマンドをコピー", "Копировать отмену (%1$d)", "คัดลอกคำสั่งย้อนกลับ %1$d รายการ"},
      {"notify_whitelist_restore_copied", "배터리 최적화 제외 되돌리기 ADB 명령 %1$d개를 복사했어요.", "Copied %1$d ADB commands to undo the battery exemption.", "已复制 %1$d 条撤销免除电池优化的 ADB 命令。", "バッテリー最適化除外を元に戻す ADB コマンド %1$d 件をコピーしました。", "Скопировано команд ADB для отмены исключения из оптимизации: %1$d.", "คัดลอกคำสั่ง ADB เพื่อยกเลิกการยกเว้นการปรับแต่งแบตเตอรี่ %1$d รายการแล้ว"},
      {"notify_whitelist_restore_hint", "PC에서 한 번 실행하면 Doze 화이트리스트에서 빠져 다시 배터리 최적화 대상이 돼요. 다시 넣으려면 -를 +로 바꿔 실행하세요.", "Run them once on a PC to take the apps off the Doze allowlist so battery optimization applies again. To add them back, change - to +.", "在电脑上运行一次即可将这些应用移出 Doze 白名单，重新受电池优化限制。要加回时把 - 改成 + 运行。", "PC で一度実行すると Doze ホワイトリストから外れ、再びバッテリー最適化の対象になります。戻すときは - を + に変えて実行します。", "Выполните один раз на ПК, чтобы убрать приложения из белого списка Doze — оптимизация батареи снова начнёт действовать. Чтобы вернуть, замените - на +.", "รันครั้งเดียวบนพีซีเพื่อนำแอปออกจากบัญชีอนุญาต Doze แล้วการปรับแต่งแบตเตอรี่จะมีผลอีกครั้ง หากต้องการเพิ่มกลับ ให้เปลี่ยน - เป็น + แล้วรัน"},
      // ---- v0.0.7: tracked-list quick search + battery-exemption count badge ----
      {"notify_list_search_hint", "목록에서 앱 이름·패키지 검색", "Search name or package in the list", "在列表中搜索应用名或包名", "一覧からアプリ名・パッケージを検索", "Поиск по названию или пакету в списке", "ค้นหาชื่อแอปหรือแพ็กเกจในรายการ"},
      {"notify_list_search_count", "%1$d개 표시", "Showing %1$d", "显示 %1$d 个", "%1$d 件表示", "Показано: %1$d", "แสดง %1$d รายการ"},
      {"notify_list_search_none", "검색 결과가 없어요. 다른 이름이나 패키지명으로 찾아보세요.", "No matches. Try another name or package.", "没有匹配的应用。请换一个名称或包名试试。", "該当するアプリがありません。別の名前やパッケージ名で試してください。", "Ничего не найдено. Попробуйте другое название или имя пакета.", "ไม่พบรายการที่ตรงกัน ลองค้นด้วยชื่อหรือแพ็กเกจอื่น"},
      {"notify_whitelist_badge_label", "배터리 제외 현황", "Exemption status", "豁免状态", "除外の状況", "Исключения", "สถานะยกเว้น"},
      {"notify_whitelist_badge_pill", "필요 %1$d · 완료 %2$d", "%1$d needed · %2$d done", "需 %1$d · 已完成 %2$d", "必要 %1$d · 完了 %2$d", "нужно %1$d · готово %2$d", "ต้อง %1$d · เสร็จ %2$d"},
      // ---- v0.0.8: tracked-list sort toggle (attention first ↔ by name) ----
      {"notify_sort_attention", "점검 필요 우선", "Attention first", "需要检查优先", "要確認優先", "Сначала важные", "ต้องตรวจก่อน"},
      {"notify_sort_name", "이름순", "By name", "按名称", "名前順", "По имени", "ตามชื่อ"},
      {"notify_sort_attention_desc", "점검이 필요한 앱을 위로 정렬", "Sort apps that need attention to the top", "将需要检查的应用排到最上方", "確認が必要なアプリを上に並べる", "Сортировать приложения, которым нужно внимание, наверх", "เรียงแอปที่ต้องตรวจสอบไว้บนสุด"},
      {"notify_sort_name_desc", "앱 이름 순으로 정렬", "Sort by app name", "按应用名称排序", "アプリ名順に並べる", "Сортировать по названию приложения", "เรียงตามชื่อแอป"},
      // ---- v0.0.9: SAF backup file export/import + fresh-check stamp + too-deep JSON reason ----
      {"backup_file_caption", "JSON을 파일(.json)로 저장해 두었다가 나중에 그 파일에서 다시 불러올 수 있어요. 추가 권한은 필요 없어요.", "Save the JSON to a file (.json) and load it back later. No extra permission is needed.", "可将 JSON 保存为文件（.json），之后从该文件重新载入。无需额外权限。", "JSON をファイル（.json）に保存し、あとでそのファイルから読み込めます。追加の権限は必要ありません。", "Сохраните JSON в файл (.json) и позже загрузите его оттуда. Дополнительные разрешения не нужны.", "บันทึก JSON เป็นไฟล์ (.json) แล้วโหลดกลับจากไฟล์นั้นได้ภายหลัง ไม่ต้องใช้สิทธิ์เพิ่ม"},
      {"backup_export_file_btn", "파일로 내보내기", "Export to file", "导出到文件", "ファイルに書き出す", "Сохранить в файл", "ส่งออกเป็นไฟล์"},
      {"backup_import_file_btn", "파일에서 불러오기", "Load from file", "从文件载入", "ファイルから読み込む", "Загрузить из файла", "โหลดจากไฟล์"},
      {"backup_file_exported", "백업 파일을 저장했어요.", "Backup file saved.", "已保存备份文件。", "バックアップファイルを保存しました。", "Файл резервной копии сохранён.", "บันทึกไฟล์สำรองแล้ว"},
      {"backup_file_export_failed", "백업 파일을 저장하지 못했어요: %1$s", "Could not save the backup file: %1$s", "无法保存备份文件：%1$s", "バックアップファイルを保存できませんでした: %1$s", "Не удалось сохранить файл резервной копии: %1$s", "บันทึกไฟล์สำรองไม่สำเร็จ: %1$s"},
      {"backup_file_read_failed", "파일을 읽지 못했어요: %1$s", "Could not read the file: %1$s", "无法读取文件：%1$s", "ファイルを読み取れませんでした: %1$s", "Не удалось прочитать файл: %1$s", "อ่านไฟล์ไม่สำเร็จ: %1$s"},
      {"backup_file_unavailable", "이 기기에는 파일 선택 화면이 없어요. 복사·붙여넣기를 대신 쓸 수 있어요.", "No file picker is available on this device. You can copy and paste instead.", "此设备没有文件选择界面。可以改用复制粘贴。", "この端末にはファイル選択画面がありません。コピー＆貼り付けを代わりに使えます。", "На этом устройстве нет выбора файлов. Вместо этого можно копировать и вставлять.", "อุปกรณ์นี้ไม่มีหน้าจอเลือกไฟล์ ใช้คัดลอกและวางแทนได้"},
      {"backup_invalid_too_deep", "JSON 중첩이 너무 깊어(최대 64단계) 읽을 수 없어요.", "The JSON is nested too deeply to read (64 levels max).", "JSON 嵌套过深（最多 64 层），无法读取。", "JSON の入れ子が深すぎて（最大 64 段）読み取れません。", "Слишком глубокая вложенность JSON (максимум 64 уровня).", "JSON ซ้อนกันลึกเกินไป (สูงสุด 64 ระดับ) จึงอ่านไม่ได้"},
      {"notify_checked_at", "방금 점검 · %1$s", "Just checked · %1$s", "刚刚检查 · %1$s", "たった今確認 · %1$s", "Только что проверено · %1$s", "ตรวจสอบเมื่อสักครู่ · %1$s"},
      {"guard_checked_at", "최근 점검 · %1$s", "Last checked · %1$s", "最近检查 · %1$s", "最終確認 · %1$s", "Последняя проверка · %1$s", "ตรวจสอบล่าสุด · %1$s"},

      {"app_overline", "APP INFO", "APP INFO", "应用信息", "アプリ情報", "О ПРИЛОЖЕНИИ", "ข้อมูลแอป"},
      {"app_info_title", "PadGuard 정보", "About PadGuard", "关于 PadGuard", "PadGuard について", "О PadGuard", "เกี่ยวกับ PadGuard"},
      {"app_info_summary", "버전과 선언된 권한 3개, Athena 빠른 동결의 읽기 전용 상태를 한눈에 정리했어요.", "The version, the three declared permissions and the read-only Athena fast-freeze state at a glance.", "一览版本、声明的 3 个权限以及 Athena 快速冻结的只读状态。", "バージョン、宣言された 3 つの権限、Athena クイックフリーズの読み取り専用状態をまとめました。", "Версия, три объявленных разрешения и состояние быстрой заморозки Athena только для чтения — всё на одном экране.", "สรุปเวอร์ชัน สิทธิ์ที่ประกาศไว้ 3 รายการ และสถานะอ่านอย่างเดียวของการแช่แข็งด่วน Athena ไว้ในที่เดียว"},
      {"app_info_version_label", "버전", "Version", "版本", "バージョン", "Версия", "เวอร์ชัน"},
      {"app_info_version_unknown", "확인할 수 없음", "Unknown", "无法确认", "確認できません", "Не удалось определить", "ไม่ทราบ"},
      {"app_info_perms_label", "권한 (%1$d개)", "Permissions (%1$d)", "权限（%1$d 个）", "権限（%1$d 個）", "Разрешения (%1$d)", "สิทธิ์ (%1$d รายการ)"},
      {"app_info_perm_granted", "ADB 권한 허용됨", "ADB permission granted", "已授予 ADB 权限", "ADB 権限あり", "Разрешение ADB выдано", "ได้รับสิทธิ์ ADB แล้ว"},
      {"app_info_perm_not_granted", "ADB 권한 없음 (선택)", "No ADB permission", "未授予 ADB 权限（可选）", "ADB 権限なし（任意）", "Разрешения ADB нет", "ไม่มีสิทธิ์ ADB"},
      {"app_info_perms_note", "저장소·알림 등 다른 권한은 요청하지 않아요. INTERNET은 공식 GitHub Releases 확인에만 써요.", "No storage, notification or other extra permissions are requested. INTERNET is used only for the official GitHub Releases check.", "不请求存储、通知等其他权限。INTERNET 仅用于检查官方 GitHub Releases。", "ストレージや通知などの追加権限は要求しません。INTERNET は公式 GitHub Releases の確認にだけ使います。", "Других разрешений (хранилище, уведомления и т. п.) нет. INTERNET — только для проверки официальных GitHub Releases.", "ไม่ขอสิทธิ์อื่นเช่นที่จัดเก็บหรือการแจ้งเตือน ใช้ INTERNET เฉพาะการตรวจสอบ GitHub Releases ทางการเท่านั้น"},
      {"app_info_athena_label", "Athena 빠른 동결", "Athena fast freeze", "Athena 快速冻结", "Athena クイックフリーズ", "Быстрая заморозка Athena", "การแช่แข็งด่วน Athena"},
      {"app_info_athena_pill", "읽기 전용 · %1$s", "Read-only · %1$s", "只读 · %1$s", "読み取り専用 · %1$s", "Только чтение · %1$s", "อ่านอย่างเดียว · %1$s"},
      {"app_info_athena_caption", "PadGuard는 su(임시 루트)가 있을 때만 com.oplus.athena 상태를 읽어요. 끄기·되돌리기 명령은 복사용으로만 제공해요.", "PadGuard reads the com.oplus.athena state only while su (temporary root) is available. The disable and restore commands are provided for copying only.", "PadGuard 仅在 su（临时 root）可用时读取 com.oplus.athena 状态。关闭和恢复命令仅供复制。", "PadGuard は su（一時 root）があるときだけ com.oplus.athena の状態を読みます。オフ・戻すコマンドはコピー用にのみ提供します。", "PadGuard читает состояние com.oplus.athena только при наличии su (временный root). Команды отключения и возврата даны только для копирования.", "PadGuard อ่านสถานะ com.oplus.athena เฉพาะเมื่อมี su (root ชั่วคราว) คำสั่งปิดและคืนค่าให้เพื่อคัดลอกเท่านั้น"},
      {"backup_file_exported_count", "백업 파일 저장됨 · 추적 앱 %1$d개", "Backup file saved · %1$d tracked apps", "已保存备份文件 · 追踪应用 %1$d 个", "バックアップを保存 · 追跡アプリ %1$d 件", "Файл резервной копии сохранён · приложений: %1$d", "บันทึกไฟล์สำรองแล้ว · แอปที่ติดตาม %1$d รายการ"},
      {"quick_badge_need_perm", "ADB 권한 필요 · 한 번 허용하면 조치", "ADB permission needed · grant once", "需要 ADB 权限 · 授权一次即可", "ADB 権限が必要 · 一度許可で操作可", "Нужно разрешение ADB · выдайте", "ต้องมีสิทธิ์ ADB · อนุญาตครั้งเดียว"},
      {"quick_badge_ready_adb", "바로 조치 가능 · ADB 권한", "Ready · ADB permission", "可操作 · 已有 ADB 权限", "操作可能 · ADB 権限あり", "Готово · разрешение ADB", "พร้อมจัดการ · มีสิทธิ์ ADB"},
      {"quick_badge_ready_root", "바로 조치 가능 · su 사용 가능", "Ready · su available", "可操作 · su 可用", "操作可能 · su 使用可", "Готово · su доступен", "พร้อมจัดการ · ใช้ su ได้"},
      {"quick_badge_ready_both", "바로 조치 가능 · ADB + su", "Ready · ADB + su", "可操作 · ADB + su", "操作可能 · ADB + su", "Готово · ADB + su", "พร้อมจัดการ · ADB + su"},
      {"quick_badge_unknown", "상태 미확인 · 다시 점검 필요", "State unknown · re-check needed", "状态未确认 · 需要重新检查", "状態未確認 · 再確認が必要", "Состояние неизвестно · проверьте", "ไม่ทราบสถานะ · ต้องตรวจสอบอีกครั้ง"},
      {"quick_badge_perm_btn", "권한 안내 보기", "Permission guide", "查看权限指南", "権限ガイドを見る", "Как выдать доступ", "ดูวิธีอนุญาต"},
      // ---- v0.1.4: attention-cause breakdown caption + stalled backup-file message ----
      {"notify_attention_breakdown", "원인별 · 배터리 제외 필요 %1$d · 알림 차단 %2$d · 알림 확인 불가 %3$d", "By cause · battery exemption needed %1$d · alerts blocked %2$d · alerts unreadable %3$d", "按原因 · 需要免除电池优化 %1$d · 通知被屏蔽 %2$d · 通知无法确认 %3$d", "原因別 · バッテリー除外が必要 %1$d · 通知ブロック %2$d · 通知確認不可 %3$d", "По причине · нужно исключение батареи %1$d · уведомления заблокированы %2$d · уведомления не читаются %3$d", "ตามสาเหตุ · ต้องยกเว้นแบตเตอรี่ %1$d · การแจ้งเตือนถูกบล็อก %2$d · อ่านสถานะการแจ้งเตือนไม่ได้ %3$d"},
      {"backup_file_stalled", "파일을 끝까지 읽지 못했어요(저장소 응답 없음). 파일을 다시 골라 주세요.", "The file could not be read to the end (the storage provider stopped responding). Pick the file again.", "无法读完文件（存储提供程序无响应）。请重新选择文件。", "ファイルを最後まで読み取れませんでした（ストレージの応答なし）。ファイルをもう一度選んでください。", "Не удалось дочитать файл до конца (хранилище не отвечает). Выберите файл заново.", "อ่านไฟล์จนจบไม่ได้ (ที่จัดเก็บไม่ตอบสนอง) กรุณาเลือกไฟล์อีกครั้ง"},
      // ---- v0.1.5: last JSON backup caption (time · tracked-app count); v0.1.6 adds the state token ----
      {"backup_last_caption", "마지막 JSON 백업 · %1$s · 추적 앱 %2$d개 · %3$s", "Last JSON backup · %1$s · %2$d tracked apps · %3$s", "上次 JSON 备份 · %1$s · 追踪应用 %2$d 个 · %3$s", "最後の JSON バックアップ · %1$s · 追跡アプリ %2$d 件 · %3$s", "Последняя копия JSON · %1$s · приложений: %2$d · %3$s", "สำรอง JSON ล่าสุด · %1$s · ติดตาม %2$d แอป · %3$s"},
      // ---- v0.1.6: last-backup change hint (backup-time count vs current tracked-app count) ----
      {"backup_state_same", "지금과 같음", "same as now", "与现在相同", "今と同じ", "как сейчас", "เหมือนตอนนี้"},
      {"backup_state_changed", "이후 변경됨 — 다시 백업하세요", "changed — back up again", "有变更 — 请重新备份", "変更あり — 再バックアップ", "изменилось — новая копия", "เปลี่ยนแล้ว — สำรองอีกครั้ง"},
      // ---- v0.1.9: ADB mode setting-only note, ready notice, settings check copy, toggle meaning ----
      {"guard_note_max32", "ADB 모드에서는 settings_enable_monitor_phantom_procs만 바꿔요. dumpsys의 max_phantom_processes=32는 그대로여도 이 값이 0이면 해제예요.", "ADB mode changes only settings_enable_monitor_phantom_procs. Even if dumpsys still shows max_phantom_processes=32, 0 here means lifted.", "ADB 模式只改 settings_enable_monitor_phantom_procs。dumpsys 的 max_phantom_processes=32 即使不变，该值为 0 就是已解除。", "ADB モードでは settings_enable_monitor_phantom_procs だけを変更します。dumpsys の max_phantom_processes=32 が残っていても、この値が 0 なら解除です。", "В режиме ADB меняется только settings_enable_monitor_phantom_procs. Даже если dumpsys показывает max_phantom_processes=32, 0 здесь означает «снято».", "โหมด ADB เปลี่ยนเฉพาะ settings_enable_monitor_phantom_procs แม้ dumpsys จะยังเป็น max_phantom_processes=32 แต่ค่าเป็น 0 แปลว่าปลดแล้ว"},
      {"guard_note_adb_ready", "기본 사용 준비 완료 · Athena·device_config의 '미확인'은 su 없이 못 읽는 참고 값이에요.", "Ready to use · Athena/device_config 'unconfirmed' are reference-only values that need su to read.", "准备就绪 · Athena/device_config 的“未确认”只是需要 su 才能读取的参考值。", "基本準備完了 · Athena・device_config の「未確認」は su がないと読めない参考値です。", "Готово к работе · «Не подтверждено» у Athena/device_config — справочные значения, которые читаются только через su.", "พร้อมใช้งานพื้นฐาน · ค่า 'ยังไม่ยืนยัน' ของ Athena/device_config เป็นค่าอ้างอิงที่อ่านได้ด้วย su เท่านั้น"},
      {"guard_cmd_check_label", "실제 적용 확인 (settings 값)", "Confirm it took effect (settings value)", "确认实际生效（settings 值）", "実際の適用確認（settings 値）", "Проверка применения (значение settings)", "ตรวจสอบผลจริง (ค่า settings)"},
      {"guard_cmd_check_caption", "0이면 해제, 1이면 제한이에요. ADB 모드에서는 이 값만 바꾸고 dumpsys의 max_phantom_processes는 32로 남을 수 있어요.", "0 = lifted, 1 = limited. ADB mode changes only this value, so max_phantom_processes in dumpsys can stay 32.", "0 为已解除，1 为限制。ADB 模式只改这个值，dumpsys 中的 max_phantom_processes 可能仍为 32。", "0 なら解除、1 なら制限です。ADB モードではこの値だけを変えるため、dumpsys の max_phantom_processes は 32 のままでかまいません。", "0 — снято, 1 — ограничение. Режим ADB меняет только это значение, поэтому max_phantom_processes в dumpsys может остаться 32.", "0 = ปลดแล้ว, 1 = จำกัด โหมด ADB เปลี่ยนเฉพาะค่านี้ ค่า max_phantom_processes ใน dumpsys จึงอาจยังเป็น 32"},
      {"guard_cmd_copy_check", "설정값 확인 명령 복사", "Copy settings check command", "复制设置值检查命令", "設定値確認コマンドをコピー", "Копировать команду проверки значения", "คัดลอกคำสั่งตรวจค่าตั้งค่า"},

      {"backup_invalid_field_type", "백업의 '%1$s' 항목 형식이 올바르지 않아 복원하지 않았어요.", "The '%1$s' field in the backup has the wrong type, so nothing was restored.", "备份中的“%1$s”字段类型不正确，未恢复任何内容。", "バックアップの「%1$s」項目の型が正しくないため、復元しませんでした。", "Поле «%1$s» в резервной копии имеет неверный тип — ничего не восстановлено.", "ฟิลด์ '%1$s' ในไฟล์สำรองมีชนิดข้อมูลไม่ถูกต้อง จึงไม่ได้กู้คืน"},
      {"backup_invalid_too_many", "복원할 앱이 너무 많아요 (최대 %1$s개).", "Too many apps to restore (max %1$s).", "要恢复的应用过多（最多 %1$s 个）。", "復元するアプリが多すぎます（最大 %1$s 件）。", "Слишком много приложений для восстановления (максимум %1$s).", "มีแอปให้กู้คืนมากเกินไป (สูงสุด %1$s รายการ)"},
      {"update_retry", "다시 시도", "Try again", "重试", "再試行", "Повторить", "ลองอีกครั้ง"},
      {"update_progress_unknown", "%1$s MB · 크기 확인 중…", "%1$s MB · checking size…", "%1$s MB · 正在确认大小…", "%1$s MB · サイズを確認中…", "%1$s МБ · проверка размера…", "%1$s MB · กำลังตรวจขนาด…"},
      {"dock_motion_overline", "NAVIGATION BAR", "NAVIGATION BAR", "底部导航栏", "ナビゲーションバー", "ПАНЕЛЬ НАВИГАЦИИ", "แถบนำทาง"},
      {"dock_motion_title", "하단 바 자동 숨김 · 애니메이션", "Bottom bar auto-hide · animation", "底部栏自动隐藏 · 动画", "ボトムバーの自動非表示・アニメーション", "Автоскрытие нижней панели · анимация", "ซ่อนแถบล่างอัตโนมัติ · แอนิเมชัน"},
      {"dock_motion_summary", "스크롤할 때 하단 내비게이션 바를 자동으로 숨길지 고르고, 숨김·표시와 탭 표시 이동 애니메이션의 속도를 조절해요.", "Choose whether the bottom navigation bar hides while scrolling, and adjust the speed of the hide/show and tab-indicator animations.", "选择滚动时是否自动隐藏底部导航栏，并调整隐藏、显示和标签指示器移动动画的速度。", "スクロール時に下のナビゲーションバーを自動で隠すかを選び、非表示・表示とタブ表示の移動アニメーションの速さを調整します。", "Выберите, скрывать ли нижнюю панель навигации при прокрутке, и настройте скорость анимации скрытия/показа и перемещения индикатора вкладок.", "เลือกว่าจะซ่อนแถบนำทางด้านล่างเมื่อเลื่อนหรือไม่ และปรับความเร็วแอนิเมชันการซ่อน/แสดงและตัวบอกแท็บ"},
      {"dock_autohide_label", "스크롤할 때 하단 바 자동 숨김", "Auto-hide bottom bar while scrolling", "滚动时自动隐藏底部栏", "スクロール時にボトムバーを自動で隠す", "Автоскрытие нижней панели при прокрутке", "ซ่อนแถบล่างอัตโนมัติเมื่อเลื่อน"},
      {"dock_autohide_desc", "켜면 아래로 스크롤할 때 하단 바가 숨고 위로 스크롤하면 다시 나타나요. 끄면 항상 표시해요. 접근성 탐색(TalkBack) 사용 중에는 자동으로 숨기지 않아요.", "When on, the bottom bar hides as you scroll down and returns when you scroll up. When off, it stays visible. It never auto-hides while touch exploration (TalkBack) is on.", "开启后向下滚动时底部栏会隐藏，向上滚动时重新出现。关闭后始终显示。开启无障碍触摸浏览（TalkBack）时不会自动隐藏。", "オンにすると下にスクロールしたときにボトムバーが隠れ、上にスクロールすると再び表示されます。オフにすると常に表示します。アクセシビリティのタッチ探索（TalkBack）中は自動で隠しません。", "Если включено, нижняя панель скрывается при прокрутке вниз и возвращается при прокрутке вверх. Если выключено, она всегда видна. При сенсорном обзоре (TalkBack) панель не скрывается автоматически.", "เมื่อเปิด แถบล่างจะซ่อนเมื่อเลื่อนลงและกลับมาเมื่อเลื่อนขึ้น เมื่อปิดจะแสดงตลอด จะไม่ซ่อนอัตโนมัติขณะใช้การสำรวจแบบแตะ (TalkBack)"},
      {"dock_speed_label", "애니메이션 속도", "Animation speed", "动画速度", "アニメーション速度", "Скорость анимации", "ความเร็วแอนิเมชัน"},
      {"dock_speed_slider_desc", "하단 바 애니메이션 속도 조절", "Adjust bottom bar animation speed", "调节底部栏动画速度", "ボトムバーのアニメーション速度を調整", "Настройка скорости анимации нижней панели", "ปรับความเร็วแอนิเมชันของแถบล่าง"},
      {"dock_speed_value", "%1$s×", "%1$s×", "%1$s×", "%1$s×", "%1$s×", "%1$s×"},
      {"dock_speed_min", "0.5×", "0.5×", "0.5×", "0.5×", "0,5×", "0.5×"},
      {"dock_speed_max", "2.0×", "2.0×", "2.0×", "2.0×", "2,0×", "2.0×"},
      {"dock_speed_hint", "0.5×(느리게)부터 2.0×(빠르게)까지 조절할 수 있어요. 기본값은 1.0×예요.", "Adjust from 0.5× (slower) to 2.0× (faster). The default is 1.0×.", "可在 0.5×（较慢）到 2.0×（较快）之间调节。默认为 1.0×。", "0.5×（遅め）から 2.0×（速め）まで調整できます。既定値は 1.0×です。", "Можно настроить от 0,5× (медленнее) до 2,0× (быстрее). По умолчанию 1,0×.", "ปรับได้ตั้งแต่ 0.5× (ช้าลง) ถึง 2.0× (เร็วขึ้น) ค่าเริ่มต้นคือ 1.0×"},

      {"settings_group_appearance", "화면 · 유리", "Appearance · Glass", "外观 · 玻璃", "画面・ガラス", "Экран · Стекло", "หน้าจอ · กระจก"},
      {"settings_group_dock", "하단 바", "Bottom bar", "底部栏", "ボトムバー", "Нижняя панель", "แถบล่าง"},
      {"settings_group_lang_icon", "언어 · 아이콘", "Language · Icon", "语言 · 图标", "言語・アイコン", "Язык · Значок", "ภาษา · ไอคอน"},
      {"settings_group_update", "업데이트", "Updates", "更新", "アップデート", "Обновления", "การอัปเดต"},
      {"settings_group_about", "앱 정보 · 가이드", "About · Guide", "应用信息 · 指南", "アプリ情報・ガイド", "О приложении · руководство", "เกี่ยวกับแอป · คู่มือ"},
      {"settings_expand", "펼치기", "Expand", "展开", "開く", "Развернуть", "ขยาย"},
      {"settings_collapse", "접기", "Collapse", "收起", "閉じる", "Свернуть", "ย่อ"},
      {"settings_dock_autohide_on", "자동 숨김", "Auto-hide", "自动隐藏", "自動非表示", "Автоскрытие", "ซ่อนอัตโนมัติ"},
      {"settings_dock_autohide_off", "항상 표시", "Always shown", "始终显示", "常に表示", "Всегда видна", "แสดงตลอด"},
      {"settings_status_appearance", "%1$s · 유리 %2$s / %3$s", "%1$s · glass %2$s / %3$s", "%1$s · 玻璃 %2$s / %3$s", "%1$s · ガラス %2$s / %3$s", "%1$s · стекло %2$s / %3$s", "%1$s · กระจก %2$s / %3$s"},
      {"settings_update_failed", "실패", "Failed", "失败", "失敗", "Ошибка", "ล้มเหลว"},

      // ---- v0.1.14: state-change alert banner, local change history, PC terminal ADB formats
      {"drift_badge_reverted", "경고 · 제한이 다시 켜짐", "Warning · limit is back on", "警告 · 限制又开启了", "警告 · 制限がまたオン", "Внимание · снова ограничено", "คำเตือน · กลับมาถูกจำกัด"},
      {"drift_badge_lifted", "경고 · 제한이 밖에서 풀림", "Warning · lifted outside", "警告 · 限制被外部解除", "警告 · 外部で解除された", "Внимание · снято извне", "คำเตือน · ถูกปลดจากภายนอก"},
      {"drift_badge_monitor_on", "경고 · 감시 스위치 다시 켜짐", "Warning · monitor back on", "警告 · 监控开关又开了", "警告 · 監視スイッチ再開", "Монитор снова включён", "คำเตือน · เฝ้าดูเปิดอีก"},
      {"drift_badge_monitor_off", "경고 · 감시 스위치 꺼짐", "Warning · monitor turned off", "警告 · 监控开关被关闭", "警告 · 監視スイッチがオフ", "Внимание · монитор выкл.", "คำเตือน · เฝ้าดูปิดแล้ว"},
      {"drift_badge_changed", "경고 · 상태가 바뀜", "Warning · state changed", "警告 · 状态已改变", "警告 · 状態が変わりました", "Состояние изменилось", "คำเตือน · สถานะเปลี่ยน"},
      {"drift_body_changed", "%1$s에 마지막으로 확인·설정한 상태: %2$s → 지금: %3$s", "Last confirmed/set at %1$s: %2$s → now: %3$s", "%1$s 最后确认／设置的状态：%2$s → 现在：%3$s", "%1$s に最後に確認・設定した状態: %2$s → 現在: %3$s", "Последнее подтверждённое/заданное состояние (%1$s): %2$s → сейчас: %3$s", "สถานะที่ยืนยัน/ตั้งไว้ล่าสุดเมื่อ %1$s: %2$s → ตอนนี้: %3$s"},
      {"drift_reason_reboot", "재부팅 뒤에 값이 되돌아갔어요. Android는 재부팅 때 감시 스위치를 기본값(1 · 제한)으로 되돌릴 수 있어요.", "The value reverted after a reboot. Android can reset the monitor switch to its default (1 · limited) on boot.", "重启后值被恢复了。Android 可能在重启时把监控开关恢复为默认值（1 · 限制）。", "再起動後に値が戻りました。Android は再起動時に監視スイッチを既定値（1 · 制限）へ戻すことがあります。", "После перезагрузки значение вернулось. Android может сбросить переключатель мониторинга к значению по умолчанию (1 · ограничено).", "ค่ากลับไปเป็นเดิมหลังรีบูต Android อาจรีเซ็ตสวิตช์เฝ้าดูเป็นค่าเริ่มต้น (1 · จำกัด) ตอนรีบูต"},
      {"drift_reason_switched_on", "앱 밖(다른 설정·ADB·Play 서비스 동기화)에서 감시 스위치가 1(제한)로 바뀌었어요.", "Something outside PadGuard (another setting, ADB or Play services sync) set the monitor switch to 1 (limited).", "PadGuard 之外（其他设置、ADB 或 Play 服务同步）把监控开关改成了 1（限制）。", "PadGuard の外（別の設定・ADB・Play 開発者サービス同期）で監視スイッチが 1（制限）に変わりました。", "Вне PadGuard (другая настройка, ADB или синхронизация сервисов Play) переключатель мониторинга стал 1 (ограничено).", "มีบางอย่างนอก PadGuard (การตั้งค่าอื่น ADB หรือการซิงก์ Play Services) เปลี่ยนสวิตช์เฝ้าดูเป็น 1 (จำกัด)"},
      {"drift_reason_switched_off", "앱 밖(다른 설정·ADB)에서 감시 스위치가 0(해제)로 바뀌었어요.", "Something outside PadGuard (another setting or ADB) set the monitor switch to 0 (lifted).", "PadGuard 之外（其他设置或 ADB）把监控开关改成了 0（已解除）。", "PadGuard の外（別の設定・ADB）で監視スイッチが 0（解除）に変わりました。", "Вне PadGuard (другая настройка или ADB) переключатель мониторинга стал 0 (снято).", "มีบางอย่างนอก PadGuard (การตั้งค่าอื่นหรือ ADB) เปลี่ยนสวิตช์เฝ้าดูเป็น 0 (ปลดแล้ว)"},
      {"drift_reason_other", "다른 설정이나 재부팅·Play 서비스 동기화 때문에 값이 바뀌었을 수 있어요.", "Another setting, a reboot or Play services sync may have changed the value.", "可能是其他设置、重启或 Play 服务同步改变了该值。", "別の設定や再起動・Play 開発者サービス同期で値が変わった可能性があります。", "Значение могло измениться из-за другой настройки, перезагрузки или синхронизации сервисов Play.", "การตั้งค่าอื่น การรีบูต หรือการซิงก์ Play Services อาจทำให้ค่าเปลี่ยนไป"},
      {"drift_note_adb", "ADB 모드에서는 settings_enable_monitor_phantom_procs 하나만 바꿔요. 이 값이 0이면 해제, 1이면 제한이고 dumpsys의 max_phantom_processes는 32 그대로일 수 있어요.", "ADB mode changes only settings_enable_monitor_phantom_procs: 0 = lifted, 1 = limited. max_phantom_processes in dumpsys can stay 32.", "ADB 模式只改 settings_enable_monitor_phantom_procs：0 为已解除，1 为限制，dumpsys 中的 max_phantom_processes 可能仍为 32。", "ADB モードでは settings_enable_monitor_phantom_procs だけを変えます。0 なら解除、1 なら制限で、dumpsys の max_phantom_processes は 32 のままのことがあります。", "Режим ADB меняет только settings_enable_monitor_phantom_procs: 0 — снято, 1 — ограничено; max_phantom_processes в dumpsys может остаться 32.", "โหมด ADB เปลี่ยนเฉพาะ settings_enable_monitor_phantom_procs: 0 = ปลดแล้ว, 1 = จำกัด และ max_phantom_processes ใน dumpsys อาจยังเป็น 32"},
      {"drift_note_root", "su 모드에서는 감시 스위치와 device_config의 max_phantom_processes를 함께 바꿔요. 재부팅 몇 분 뒤 Play 서비스(GMS)가 이 값을 32로 되돌리면 다시 적용이 필요해요.", "su mode changes the monitor switch and device_config max_phantom_processes together. If Play services (GMS) reset it to 32 a few minutes after a reboot, apply it again.", "su 模式会一起更改监控开关和 device_config 的 max_phantom_processes。重启几分钟后若 Play 服务（GMS）把它恢复为 32，需要重新应用。", "su モードでは監視スイッチと device_config の max_phantom_processes を一緒に変えます。再起動の数分後に Play 開発者サービス（GMS）が 32 に戻したら、再適用が必要です。", "Режим su меняет и переключатель мониторинга, и max_phantom_processes в device_config. Если через несколько минут после перезагрузки сервисы Play (GMS) вернут 32, примените снова.", "โหมด su เปลี่ยนทั้งสวิตช์เฝ้าดูและ max_phantom_processes ใน device_config หากหลังรีบูตไม่กี่นาที Play Services (GMS) รีเซ็ตเป็น 32 ต้องใช้ซ้ำ"},
      {"drift_note_both", "ADB 권한과 su가 모두 있어요. 다시 적용하면 감시 스위치와 필요한 max_phantom_processes를 함께 맞춰요.", "Both the ADB permission and su are available. Applying again sets the monitor switch and, when needed, max_phantom_processes too.", "ADB 权限和 su 都可用。重新应用会同时调整监控开关和所需的 max_phantom_processes。", "ADB 権限と su の両方が使えます。再適用すると監視スイッチと必要な max_phantom_processes をまとめて合わせます。", "Есть и разрешение ADB, и su. Повторное применение настроит переключатель мониторинга и, при необходимости, max_phantom_processes.", "มีทั้งสิทธิ์ ADB และ su การใช้ซ้ำจะตั้งทั้งสวิตช์เฝ้าดูและ max_phantom_processes ที่จำเป็น"},
      {"drift_note_none", "지금은 다시 적용할 권한(ADB 또는 su)이 없어요. [명령 복사]로 PC의 ADB에서 실행하거나 권한을 다시 허용해 주세요.", "PadGuard has no permission (ADB or su) to apply it again right now. Copy the command and run it in ADB on a PC, or grant the permission again.", "现在没有可重新应用的权限（ADB 或 su）。请复制命令在电脑的 ADB 中运行，或重新授予权限。", "今は再適用できる権限（ADB または su）がありません。[コマンドをコピー] で PC の ADB から実行するか、権限を再度許可してください。", "Сейчас нет прав (ADB или su), чтобы применить снова. Скопируйте команду и выполните её в ADB на ПК или снова выдайте разрешение.", "ตอนนี้ไม่มีสิทธิ์ (ADB หรือ su) ให้ใช้ซ้ำ คัดลอกคำสั่งไปรันใน ADB บน PC หรืออนุญาตสิทธิ์อีกครั้ง"},
      {"drift_note_root_lost", "이 상태는 su 모드에서 바꿨던 값이에요. 재부팅으로 임시 루팅이 풀렸다면 su를 다시 켜거나, [명령 복사]로 PC의 ADB에서 두 줄을 모두 실행해 주세요.", "This state was set in su mode. If a reboot dropped temporary root, enable su again or run both copied lines in ADB on a PC.", "该状态是在 su 模式下设置的。如果重启后临时 root 失效，请重新开启 su，或在电脑的 ADB 中运行复制出的两行命令。", "この状態は su モードで設定した値です。再起動で一時 root が切れた場合は su を再度有効にするか、[コマンドをコピー] した 2 行を PC の ADB で実行してください。", "Это состояние задано в режиме su. Если после перезагрузки временный root исчез, снова включите su или выполните обе скопированные строки в ADB на ПК.", "สถานะนี้ตั้งไว้ในโหมด su หากรีบูตแล้ว root ชั่วคราวหายไป ให้เปิด su อีกครั้งหรือรันทั้งสองบรรทัดที่คัดลอกใน ADB บน PC"},
      {"drift_btn_reapply", "다시 적용", "Apply again", "重新应用", "再適用", "Применить снова", "ใช้ซ้ำ"},
      {"drift_btn_copy", "명령 복사", "Copy command", "复制命令", "コマンドをコピー", "Копировать команду", "คัดลอกคำสั่ง"},
      {"drift_btn_dismiss", "상태 변화 알림 닫기", "Dismiss state-change alert", "关闭状态变化提示", "状態変化の通知を閉じる", "Скрыть уведомление об изменении состояния", "ปิดการแจ้งเตือนการเปลี่ยนแปลงสถานะ"},
      {"drift_copied", "되돌리는 명령을 복사했어요.", "Command to restore the state copied.", "已复制恢复状态的命令。", "元に戻すコマンドをコピーしました。", "Команда для возврата состояния скопирована.", "คัดลอกคำสั่งย้อนสถานะแล้ว"},
      {"guard_last_known", "마지막 확인·설정 · %1$s · %2$s", "Last confirmed/set · %1$s · %2$s", "最后确认／设置 · %1$s · %2$s", "最後の確認・設定 · %1$s · %2$s", "Последнее подтверждение/настройка · %1$s · %2$s", "ยืนยัน/ตั้งค่าล่าสุด · %1$s · %2$s"},
      {"hist_overline", "STATE HISTORY", "STATE HISTORY", "STATE HISTORY", "STATE HISTORY", "STATE HISTORY", "STATE HISTORY"},
      {"hist_title", "최근 상태 변화", "Recent state changes", "最近的状态变化", "最近の状態変化", "Последние изменения состояния", "การเปลี่ยนแปลงสถานะล่าสุด"},
      {"hist_summary", "직접 바꾼 기록과 앱이 감지한 변화를 최근 16건까지 이 기기에만 저장해요.", "Keeps your own changes and changes PadGuard detected (up to 16) on this device only.", "只在本机保存你亲自更改的记录和 PadGuard 检测到的变化（最多 16 条）。", "自分で変えた記録とアプリが検知した変化を、この端末にだけ最大 16 件保存します。", "Хранит на этом устройстве только ваши изменения и обнаруженные PadGuard изменения (до 16 записей).", "เก็บบันทึกการเปลี่ยนที่คุณทำเองและการเปลี่ยนแปลงที่ PadGuard ตรวจพบ (สูงสุด 16 รายการ) ไว้ในเครื่องนี้เท่านั้น"},
      {"hist_empty", "아직 기록이 없어요.", "No history yet.", "还没有记录。", "まだ記録がありません。", "Записей пока нет.", "ยังไม่มีบันทึก"},
      {"hist_btn_clear", "기록 지우기", "Clear history", "清除记录", "記録を消去", "Очистить историю", "ล้างบันทึก"},
      {"hist_clear_title", "상태 변화 기록을 지울까요?", "Clear the state change history?", "清除状态变化记录吗？", "状態変化の記録を消しますか？", "Очистить историю изменений состояния?", "ล้างบันทึกการเปลี่ยนแปลงสถานะหรือไม่?"},
      {"hist_clear_body", "이 기기에 저장된 최근 기록만 지워요. 마지막으로 확인한 상태는 그대로라서 상태 변화 감지는 계속 동작해요.", "Only the recent log stored on this device is removed. The last confirmed state stays, so change detection keeps working.", "只删除本机保存的最近记录。最后确认的状态会保留，状态变化检测继续工作。", "この端末に保存された最近の記録だけを消します。最後に確認した状態は残るので、変化の検知は引き続き動きます。", "Удаляется только недавний журнал на этом устройстве. Последнее подтверждённое состояние остаётся, поэтому отслеживание изменений продолжает работать.", "ล้างเฉพาะบันทึกล่าสุดในเครื่องนี้ สถานะที่ยืนยันล่าสุดยังอยู่ การตรวจการเปลี่ยนแปลงจึงยังทำงานต่อ"},
      {"hist_clear_ok", "지우기", "Clear", "清除", "消去", "Очистить", "ล้าง"},
      {"hist_cleared", "상태 변화 기록을 지웠어요.", "State change history cleared.", "已清除状态变化记录。", "状態変化の記録を消去しました。", "История изменений состояния очищена.", "ล้างบันทึกการเปลี่ยนแปลงสถานะแล้ว"},
      {"hist_kind_adb", "직접 · ADB", "Manual · ADB", "手动 · ADB", "手動 · ADB", "Вручную · ADB", "เอง · ADB"},
      {"hist_kind_root", "직접 · su", "Manual · su", "手动 · su", "手動 · su", "Вручную · su", "เอง · su"},
      {"hist_kind_tile", "빠른 설정 타일", "Quick Settings tile", "快捷设置磁贴", "クイック設定タイル", "Плитка быстрых настроек", "ไทล์การตั้งค่าด่วน"},
      {"hist_kind_sync", "동기화 변경", "Sync change", "同步更改", "同期の変更", "Изменение синхронизации", "เปลี่ยนการซิงก์"},
      {"hist_kind_detected", "자동 감지", "Detected", "自动检测", "自動検知", "Обнаружено", "ตรวจพบอัตโนมัติ"},
      {"hist_state_arrow", "%1$s → %2$s", "%1$s → %2$s", "%1$s → %2$s", "%1$s → %2$s", "%1$s → %2$s", "%1$s → %2$s"},
      {"hist_monitor_arrow", "%1$s → %2$s (감시 %3$s → %4$s)", "%1$s → %2$s (monitor %3$s → %4$s)", "%1$s → %2$s（监控 %3$s → %4$s）", "%1$s → %2$s（監視 %3$s → %4$s）", "%1$s → %2$s (монитор %3$s → %4$s)", "%1$s → %2$s (เฝ้าดู %3$s → %4$s)"},
      {"hist_more", "최근 %1$d건만 표시해요 · 최대 %2$d건까지 기기에 저장", "Showing the latest %1$d · up to %2$d kept on this device", "只显示最近 %1$d 条 · 最多在本机保存 %2$d 条", "最新 %1$d 件だけ表示 · 最大 %2$d 件を端末に保存", "Показаны последние %1$d · на устройстве хранится до %2$d", "แสดงล่าสุด %1$d รายการ · เก็บในเครื่องสูงสุด %2$d รายการ"},
      {"adb_shell_label", "명령 형식 (PC 터미널)", "Command format (PC terminal)", "命令格式（电脑终端）", "コマンド形式（PC ターミナル）", "Формат команд (терминал ПК)", "รูปแบบคำสั่ง (เทอร์มินัล PC)"},
      {"adb_shell_cmd", "CMD", "CMD", "CMD", "CMD", "CMD", "CMD"},
      {"adb_shell_powershell", "PowerShell", "PowerShell", "PowerShell", "PowerShell", "PowerShell", "PowerShell"},
      {"adb_shell_posix", "Shell", "Shell", "Shell", "Shell", "Shell", "Shell"},
      {"adb_shell_caption", "CMD는 Windows findstr, PowerShell은 Select-String으로 PC에서 거르고, Shell(macOS·Linux)은 기기 안의 grep으로 걸러요. 고른 형식에 맞춰 아래 확인 명령이 바뀌어요.", "CMD filters on the PC with Windows findstr, PowerShell with Select-String, and Shell (macOS/Linux) with grep on the device. The read command below follows your choice.", "CMD 在电脑上用 Windows findstr 过滤，PowerShell 用 Select-String，Shell（macOS/Linux）在设备内用 grep 过滤。下方的确认命令会随选择变化。", "CMD は PC 側の Windows findstr、PowerShell は Select-String、Shell（macOS・Linux）は端末内の grep で絞り込みます。下の確認コマンドは選んだ形式に合わせて変わります。", "CMD фильтрует на ПК через Windows findstr, PowerShell — через Select-String, Shell (macOS/Linux) — через grep на устройстве. Команда проверки ниже меняется под выбранный формат.", "CMD กรองบน PC ด้วย Windows findstr, PowerShell ใช้ Select-String, Shell (macOS/Linux) ใช้ grep ในอุปกรณ์ คำสั่งตรวจสอบด้านล่างจะเปลี่ยนตามรูปแบบที่เลือก"},

      {"doctor_overline", "SERVICE DOCTOR", "SERVICE DOCTOR", "服务体检", "サービス診断", "ДИАГНОСТИКА", "ตรวจสุขภาพระบบ"},
      {"doctor_title", "핵심 항목 점검", "Core checks at a glance", "核心项目检查", "重要項目の点検", "Ключевые проверки", "ตรวจรายการสำคัญ"},
      {"doctor_summary", "지금 기기의 준비 상태를 ✓ 확인됨 · ! 수동 필요 · ? 미지원·미확인으로 한눈에 보여 줘요. 읽을 수 없는 값은 절대 초록불로 표시하지 않아요.", "Shows how ready this device is with ✓ confirmed · ! needs you · ? unsupported/unknown. Values Android cannot read are never shown green.", "用 ✓ 已确认 · ! 需手动 · ? 不支持/未知 一眼查看这台设备的状态。Android 读不到的值绝不会显示为绿色。", "この端末の準備状態を ✓ 確認済み・! 手動が必要・? 未対応・未確認 でひと目で表示します。読み取れない値は絶対に緑にしません。", "Показывает готовность устройства: ✓ подтверждено · ! нужно вручную · ? не поддерживается/неизвестно. Значения, которые Android не может прочитать, никогда не помечаются зелёным.", "แสดงความพร้อมของอุปกรณ์ด้วย ✓ ยืนยันแล้ว · ! ต้องตั้งเอง · ? ไม่รองรับ/ไม่ทราบ ค่าที่ Android อ่านไม่ได้จะไม่ขึ้นสีเขียวเด็ดขาด"},
      {"doctor_summary_pill", "%1$d 확인 · %2$d 수동 필요 · %3$d 미확인", "%1$d confirmed · %2$d manual · %3$d unknown", "%1$d 已确认 · %2$d 需手动 · %3$d 未知", "%1$d 確認済み · %2$d 手動 · %3$d 未確認", "%1$d подтв. · %2$d вручную · %3$d неизв.", "%1$d ยืนยัน · %2$d ตั้งเอง · %3$d ไม่ทราบ"},
      {"doctor_legend", "✓ 확인됨 · ! 수동 필요 · ? 미지원·미확인", "✓ confirmed · ! manual action needed · ? unsupported/unknown", "✓ 已确认 · ! 需手动 · ? 不支持/未知", "✓ 確認済み · ! 手動が必要 · ? 未対応・未確認", "✓ подтверждено · ! нужно вручную · ? нет данных", "✓ ยืนยันแล้ว · ! ต้องตั้งเอง · ? ไม่รองรับ/ไม่ทราบ"},
      {"doctor_state_ok", "확인됨", "Confirmed", "已确认", "確認済み", "Подтверждено", "ยืนยันแล้ว"},
      {"doctor_state_manual", "수동 필요", "Needs you", "需手动", "手動が必要", "Нужно вручную", "ต้องตั้งเอง"},
      {"doctor_state_unknown", "미지원·미확인", "Unknown", "不支持/未知", "未対応・未確認", "Нет данных", "ไม่รองรับ/ไม่ทราบ"},
      {"doctor_check_permission", "WRITE_SECURE_SETTINGS 권한", "WRITE_SECURE_SETTINGS permission", "WRITE_SECURE_SETTINGS 权限", "WRITE_SECURE_SETTINGS 権限", "Разрешение WRITE_SECURE_SETTINGS", "สิทธิ์ WRITE_SECURE_SETTINGS"},
      {"doctor_check_monitor", "감시 스위치", "Monitor switch", "监控开关", "監視スイッチ", "Переключатель мониторинга", "สวิตช์เฝ้าดู"},
      {"doctor_check_sync", "DeviceConfig 동기화", "DeviceConfig sync", "DeviceConfig 同步", "DeviceConfig 同期", "Синхронизация DeviceConfig", "การซิงก์ DeviceConfig"},
      {"doctor_check_root", "Root (su)", "Root (su)", "Root（su）", "Root（su）", "Root (su)", "Root (su)"},
      {"doctor_check_battery", "배터리 최적화 제외", "Battery unrestricted", "电池优化豁免", "バッテリー最適化の除外", "Исключение из оптимизации батареи", "ยกเว้นการปรับแบตเตอรี่ให้เหมาะสม"},
      {"doctor_check_oem", "제조사 백그라운드 관리", "OEM background manager", "厂商后台管理", "メーカー独自のバックグラウンド管理", "Фоновая работа у производителя", "การจัดการพื้นหลังของผู้ผลิต"},
      {"doctor_check_bg", "백그라운드 실행 한도", "Background execution", "后台运行限制", "バックグラウンド実行", "Фоновая работа приложения", "การทำงานพื้นหลังของแอป"},
      {"doctor_permission_ok", "ADB로 한 번 허용해 둔 권한이 있어요.", "Granted once via ADB.", "已通过 ADB 授权一次。", "ADB で一度許可済みです。", "Разрешение уже выдано через ADB.", "อนุญาตผ่าน ADB ไว้แล้วครั้งหนึ่ง"},
      {"doctor_permission_need", "ADB로 한 번 허용해 주세요 — 아래 권한 카드의 명령을 복사하면 돼요.", "Grant it once via ADB — copy the command in the permission card below.", "请通过 ADB 授权一次——复制下方权限卡片里的命令即可。", "ADB で一度許可してください — 下の権限カードのコマンドをコピーします。", "Выдайте разрешение один раз через ADB — скопируйте команду в карточке разрешений ниже.", "อนุญาตผ่าน ADB ครั้งเดียว — คัดลอกคำสั่งในการ์ดสิทธิ์ด้านล่างได้เลย"},
      {"doctor_monitor_detail", "%1$s · Settings.Global에서 읽었어요.", "%1$s · read from Settings.Global.", "%1$s · 已从 Settings.Global 读取。", "%1$s · Settings.Global から読み取りました。", "%1$s · прочитано из Settings.Global.", "%1$s · อ่านจาก Settings.Global แล้ว"},
      {"doctor_monitor_unknown", "감시 스위치 값을 읽지 못했어요 (미설정/null).", "Could not read the monitor switch (unset/null).", "未能读取监控开关（未设置/null）。", "監視スイッチを読み取れません（未設定/null）。", "Не удалось прочитать переключатель (не задан/null).", "อ่านค่าสวิตช์เฝ้าดูไม่ได้ (ยังไม่ตั้งค่า/null)"},
      {"doctor_sync_ok", "%1$s — 동기화 모드를 읽었어요.", "%1$s — sync mode read.", "%1$s — 已读取同步模式。", "%1$s — 同期モードを読み取りました。", "%1$s — режим синхронизации прочитан.", "%1$s — อ่านโหมดการซิงก์แล้ว"},
      {"doctor_sync_need_root", "su 없이는 못 읽어요 · ADB로 수동 확인: device_config get_sync_disabled_for_tests", "Needs su to read · check by hand with ADB: device_config get_sync_disabled_for_tests", "没有 su 无法读取 · 用 ADB 手动确认：device_config get_sync_disabled_for_tests", "su がないと読めません · ADB で手動確認: device_config get_sync_disabled_for_tests", "Без su не прочитать · проверьте вручную через ADB: device_config get_sync_disabled_for_tests", "ไม่มี su จึงอ่านไม่ได้ · ตรวจเองด้วย ADB: device_config get_sync_disabled_for_tests"},
      {"doctor_sync_unknown", "동기화 모드를 읽지 못했어요.", "Could not read the sync mode.", "未能读取同步模式。", "同期モードを読み取れませんでした。", "Не удалось прочитать режим синхронизации.", "อ่านโหมดการซิงก์ไม่ได้"},
      {"doctor_root_ok", "su를 쓸 수 있어요 (임시 루팅).", "su is available (temporary root).", "可以使用 su（临时 root）。", "su が使えます（一時 root）。", "su доступен (временный root).", "ใช้ su ได้ (root ชั่วคราว)"},
      {"doctor_root_no", "su가 없어요 — ADB 권한만으로도 감시 스위치는 바꿀 수 있어요.", "No su — ADB permission alone can still change the monitor switch.", "没有 su——仅靠 ADB 权限也能更改监控开关。", "su がありません — ADB 権限だけでも監視スイッチは変えられます。", "su нет — с одним разрешением ADB переключатель мониторинга тоже меняется.", "ไม่มี su — ใช้สิทธิ์ ADB อย่างเดียวก็เปลี่ยนสวิตช์เฝ้าดูได้"},
      {"doctor_root_unprobed", "아직 확인 전이에요.", "Not checked yet.", "尚未检查。", "まだ確認していません。", "Ещё не проверялось.", "ยังไม่ได้ตรวจสอบ"},
      {"doctor_battery_ok", "배터리 최적화에서 제외되어 있어요.", "Exempt from battery optimization.", "已豁免电池优化。", "バッテリー最適化から除外されています。", "Приложение исключено из оптимизации батареи.", "ยกเว้นจากการปรับแบตเตอรี่ให้เหมาะสมแล้ว"},
      {"doctor_battery_need", "배터리 최적화 제외가 필요해요 — 아래 제조사 가이드의 [배터리] 버튼으로 '제한 없음'을 골라 주세요.", "Battery optimization exemption is needed — use the [Battery] button in the OEM guide below and pick 'Unrestricted'.", "需要豁免电池优化——请用下方厂商指南的[电池]按钮选择“无限制”。", "バッテリー最適化の除外が必要です — 下のメーカーガイドの [バッテリー] ボタンから「制限なし」を選んでください。", "Нужно исключение из оптимизации батареи — нажмите [Батарея] в руководстве производителя ниже и выберите «Без ограничений».", "ต้องยกเว้นการปรับแบตเตอรี่ให้เหมาะสม — กดปุ่ม [แบตเตอรี่] ในคู่มือผู้ผลิตด้านล่าง แล้วเลือก 'ไม่มีขีดจำกัด'"},
      {"doctor_oem_manual", "%1$s의 백그라운드 관리(자동 실행·배터리·최근 앱 잠금)는 Android API로 읽을 수 없어요 — 아래 제조사 가이드에서 직접 켜 주세요.", "%1$s's background controls (auto-start, battery, recents lock) cannot be read by an Android API — turn them on by hand in the OEM guide below.", "%1$s 的后台管理（自启动、电池、最近任务锁定）无法通过 Android API 读取——请在下方厂商指南中手动开启。", "%1$s のバックグラウンド管理（自動起動・バッテリー・最近のアプリのロック）は Android API では読めません — 下のメーカーガイドで手動でオンにしてください。", "Фоновые ограничения %1$s (автозапуск, батарея, блокировка в недавних) нельзя прочитать через Android API — включите их вручную в руководстве ниже.", "การจัดการพื้นหลังของ %1$s (เริ่มอัตโนมัติ แบตเตอรี่ ล็อกแอปล่าสุด) อ่านผ่าน Android API ไม่ได้ — เปิดเองในคู่มือผู้ผลิตด้านล่าง"},
      {"doctor_bg_ok", "백그라운드 실행 허용 · 앱 대기 버킷: %1$s", "Background execution allowed · app standby bucket: %1$s", "允许后台运行 · 应用待机分组：%1$s", "バックグラウンド実行: 許可 · アプリのスタンバイ バケット: %1$s", "Фоновая работа разрешена · бакет ожидания приложения: %1$s", "อนุญาตให้ทำงานพื้นหลัง · บักเก็ตสแตนด์บายของแอป: %1$s"},
      {"doctor_bg_manual", "백그라운드 실행이 제한될 수 있어요 · 앱 대기 버킷: %1$s", "Background execution may be limited · app standby bucket: %1$s", "后台运行可能受限 · 应用待机分组：%1$s", "バックグラウンド実行が制限される可能性があります · アプリのスタンバイ バケット: %1$s", "Фоновая работа может ограничиваться · бакет ожидания приложения: %1$s", "การทำงานพื้นหลังอาจถูกจำกัด · บักเก็ตสแตนด์บายของแอป: %1$s"},
      {"doctor_bg_unknown", "앱 대기 버킷과 백그라운드 실행 값을 읽지 못했어요.", "Could not read the app standby bucket or background app-op.", "未能读取应用待机分组和后台运行值。", "アプリのスタンバイ バケットとバックグラウンド実行の値を読み取れませんでした。", "Не удалось прочитать бакет ожидания и режим фонового запуска.", "อ่านบักเก็ตสแตนด์บายและค่า app-op พื้นหลังไม่ได้"},
      {"doctor_bucket_exempted", "예외", "Exempted", "豁免", "除外", "Исключено", "ยกเว้น"},
      {"doctor_bucket_active", "활성", "Active", "活跃", "アクティブ", "Активно", "ใช้งานอยู่"},
      {"doctor_bucket_working_set", "작업 세트", "Working set", "工作集", "ワーキング セット", "Рабочий набор", "ชุดทำงาน"},
      {"doctor_bucket_frequent", "자주 사용", "Frequent", "常用", "頻繁", "Часто", "ใช้บ่อย"},
      {"doctor_bucket_rare", "드묾", "Rare", "很少", "まれ", "Редко", "นาน ๆ ครั้ง"},
      {"doctor_bucket_restricted", "제한됨", "Restricted", "受限", "制限あり", "Ограничено", "ถูกจำกัด"},
      {"doctor_bucket_never", "사용 안 함", "Never", "从未使用", "未使用", "Никогда", "ไม่เคยใช้"},
      {"doctor_bucket_unknown", "알 수 없음", "Unknown", "未知", "不明", "Неизвестно", "ไม่ทราบ"},
      {"oem_overline", "OEM GUIDE", "OEM GUIDE", "厂商指南", "メーカーガイド", "ГИД ПРОИЗВОДИТЕЛЯ", "คู่มือผู้ผลิต"},
      {"oem_title", "제조사별 핵심 설정 3가지", "Three key settings for your maker", "厂商的三项关键设置", "メーカー別の重要設定 3 つ", "Три ключевых настройки для вашего производителя", "3 การตั้งค่าสำคัญของผู้ผลิต"},
      {"oem_summary", "%1$s 기기로 감지됐어요. 백그라운드에서 덜 죽도록 아래 3가지를 직접 켜 주세요.", "Detected %1$s. Turn on the three settings below by hand so apps survive in the background.", "检测到 %1$s。请手动开启下面三项，让应用在后台不那么容易被杀。", "%1$s の端末として検出しました。バックグラウンドで強制終了されにくくするため、下の 3 つを手動でオンにしてください。", "Определён производитель: %1$s. Включите вручную три пункта ниже, чтобы приложения реже убивались в фоне.", "ตรวจพบอุปกรณ์ %1$s เปิดการตั้งค่า 3 ข้อด้านล่างเองเพื่อให้แอปไม่ถูกปิดในพื้นหลังง่ายเกินไป"},
      {"oem_rank", "백그라운드 종료 성향: %1$s · dontkillmyapp.com 순위 참고", "Background-kill aggressiveness: %1$s · ranked by dontkillmyapp.com", "后台杀进程倾向：%1$s · 参考 dontkillmyapp.com 排名", "バックグラウンド終了の強さ: %1$s · dontkillmyapp.com の順位を参照", "Агрессивность фонового убийства: %1$s · по рейтингу dontkillmyapp.com", "แนวโน้มฆ่าแอปพื้นหลัง: %1$s · อ้างอิงอันดับ dontkillmyapp.com"},
      {"oem_level_high", "매우 강함", "Very aggressive", "很强", "とても強い", "Очень агрессивно", "รุนแรงมาก"},
      {"oem_level_medium", "강함", "Aggressive", "较强", "強い", "Агрессивно", "รุนแรง"},
      {"oem_level_low", "보통", "Mild", "一般", "ふつう", "Умеренно", "ปานกลาง"},
      {"oem_name_coloros", "OPPO · ColorOS", "OPPO · ColorOS", "OPPO · ColorOS", "OPPO · ColorOS", "OPPO · ColorOS", "OPPO · ColorOS"},
      {"oem_name_oxygenos", "OnePlus · OxygenOS", "OnePlus · OxygenOS", "OnePlus · OxygenOS", "OnePlus · OxygenOS", "OnePlus · OxygenOS", "OnePlus · OxygenOS"},
      {"oem_name_oneui", "Samsung · One UI", "Samsung · One UI", "Samsung · One UI", "Samsung · One UI", "Samsung · One UI", "Samsung · One UI"},
      {"oem_name_hyperos", "Xiaomi · HyperOS", "Xiaomi · HyperOS", "Xiaomi · HyperOS", "Xiaomi · HyperOS", "Xiaomi · HyperOS", "Xiaomi · HyperOS"},
      {"oem_name_funtouch", "vivo · Funtouch/OriginOS", "vivo · Funtouch/OriginOS", "vivo · Funtouch/OriginOS", "vivo · Funtouch/OriginOS", "vivo · Funtouch/OriginOS", "vivo · Funtouch/OriginOS"},
      {"oem_name_generic", "일반 Android", "Stock Android", "通用 Android", "標準 Android", "Обычный Android", "Android ทั่วไป"},
      {"oem_step_autostart_title", "① 자동 실행 허용", "1. Allow auto-start", "1. 允许自启动", "1. 自動起動を許可", "1. Разрешить автозапуск", "1. อนุญาตเริ่มอัตโนมัติ"},
      {"oem_step_battery_title", "② 배터리 제한 없음", "2. Battery: unrestricted", "2. 电池：无限制", "2. バッテリー: 制限なし", "2. Батарея: без ограничений", "2. แบตเตอรี่: ไม่จำกัด"},
      {"oem_step_lock_title", "③ 최근 앱 잠금 · 권한 모니터링", "3. Lock in recents · permission monitoring", "3. 最近任务锁定 · 权限监控", "3. 最近のアプリのロック・権限モニタリング", "3. Блокировка в недавних · контроль разрешений", "3. ล็อกในแอปล่าสุด · การเฝ้าดูสิทธิ์"},
      {"oem_btn_autostart", "자동 실행 설정 열기", "Open auto-start settings", "打开自启动设置", "自動起動の設定を開く", "Открыть настройки автозапуска", "เปิดการตั้งค่าเริ่มอัตโนมัติ"},
      {"oem_btn_battery", "배터리 설정 열기", "Open battery settings", "打开电池设置", "バッテリー設定を開く", "Открыть настройки батареи", "เปิดการตั้งค่าแบตเตอรี่"},
      {"oem_btn_lock", "앱 정보 열기", "Open app info", "打开应用信息", "アプリ情報を開く", "Открыть сведения о приложении", "เปิดข้อมูลแอป"},
      {"oem_note", "제조사·ROM 버전에 따라 화면 이름이 달라요. 후보 화면이 열리지 않으면 앱 정보 화면이 대신 열려요.", "Screen names differ by maker and ROM version. If none of the candidate screens opens, the app info screen opens instead.", "画面名称因厂商和 ROM 版本而异。候选画面打不开时会改为打开应用信息画面。", "画面名はメーカーや ROM のバージョンで変わります。候補の画面が開けない場合はアプリ情報が開きます。", "Названия экранов зависят от производителя и версии ROM. Если ни один вариант не открылся, откроется экран сведений о приложении.", "ชื่อหน้าจอต่างกันตามผู้ผลิตและเวอร์ชัน ROM ถ้าเปิดหน้าจอตัวเลือกไม่ได้จะเปิดหน้าข้อมูลแอปแทน"},
      {"oem_open_failed", "이 기기에서는 그 설정 화면을 열지 못했어요. 앱 정보 화면에서 직접 찾아 주세요.", "Could not open that settings screen on this device. Look for it from the app info screen.", "在这台设备上打不开该设置画面。请从应用信息画面中手动查找。", "この端末ではその設定画面を開けませんでした。アプリ情報画面から探してください。", "Не удалось открыть этот экран настроек на устройстве. Найдите его вручную через сведения о приложении.", "เปิดหน้าจอการตั้งค่านั้นบนอุปกรณ์นี้ไม่ได้ กรุณาหาเองจากหน้าข้อมูลแอป"},
      {"oem_body_coloros_autostart", "설정 → 배터리 → 앱 배터리 사용량 → 자동 실행 허용에서 PadGuard를 켜요. [자동 실행 설정 열기]가 해당 화면으로 보내 줘요.", "Settings → Battery → App battery usage → Allow auto-launch, and turn PadGuard on. [Open auto-start settings] takes you there.", "设置 → 电池 → 应用耗电管理 → 允许自动启动，然后开启 PadGuard。[打开自启动设置] 会带你到该页面。", "設定 → バッテリー → アプリのバッテリー使用量 → 自動起動を許可 で PadGuard をオンにします。[自動起動の設定を開く] でその画面へ移動します。", "Настройки → Батарея → Расход батареи приложениями → Разрешить автозапуск — включите PadGuard. Кнопка [Открыть настройки автозапуска] откроет нужный экран.", "การตั้งค่า → แบตเตอรี่ → การใช้แบตเตอรี่ของแอป → อนุญาตเริ่มอัตโนมัติ แล้วเปิด PadGuard ปุ่ม [เปิดการตั้งค่าเริ่มอัตโนมัติ] จะพาไปหน้าที่นั่น"},
      {"oem_body_coloros_battery", "설정 → 배터리 → 앱 배터리 사용량 → PadGuard → '제한 없음'을 골라 주세요.", "Settings → Battery → App battery usage → PadGuard → pick 'Unrestricted'.", "设置 → 电池 → 应用耗电管理 → PadGuard → 选择“无限制”。", "設定 → バッテリー → アプリのバッテリー使用量 → PadGuard → 「制限なし」を選びます。", "Настройки → Батарея → Расход батареи приложениями → PadGuard → выберите «Без ограничений».", "การตั้งค่า → แบตเตอรี่ → การใช้แบตเตอรี่ของแอป → PadGuard → เลือก 'ไม่มีขีดจำกัด'"},
      {"oem_body_coloros_lock", "최근 앱 화면에서 PadGuard 카드를 길게 눌러 '잠금'을 켜요. 설정 → 배터리 → 앱 배터리 사용량의 '백그라운드에서 실행 허용'도 함께 확인해요.", "In the recents screen, long-press the PadGuard card and choose 'Lock'. Also check 'Allow background activity' under Settings → Battery → App battery usage.", "在最近任务画面长按 PadGuard 卡片并选择“锁定”。同时确认 设置 → 电池 → 应用耗电管理 中的“允许后台活动”。", "最近のアプリ画面で PadGuard のカードを長押しして「ロック」を選びます。設定 → バッテリー → アプリのバッテリー使用量 の「バックグラウンドでの実行を許可」も確認します。", "В списке недавних приложений нажмите и удерживайте карточку PadGuard и выберите «Заблокировать». Также проверьте «Разрешить фоновую активность» в Настройки → Батарея → Расход батареи приложениями.", "ในหน้าจอแอปล่าสุด แตะค้างที่การ์ด PadGuard แล้วเลือก 'ล็อก' และตรวจ 'อนุญาตกิจกรรมพื้นหลัง' ในการตั้งค่า → แบตเตอรี่ → การใช้แบตเตอรี่ของแอป ด้วย"},
      {"oem_body_oxygenos_autostart", "설정 → 앱 → 앱 관리 → 자동 실행(또는 '백그라운드에서 자동 실행')에서 PadGuard를 켜요.", "Settings → Apps → App management → Auto-launch (or 'Allow auto-launch in background') and turn PadGuard on.", "设置 → 应用 → 应用管理 → 自启动（或“允许后台自动启动”）中开启 PadGuard。", "設定 → アプリ → アプリ管理 → 自動起動（または「バックグラウンドで自動起動を許可」）で PadGuard をオンにします。", "Настройки → Приложения → Управление приложениями → Автозапуск (или «Разрешить автозапуск в фоне») — включите PadGuard.", "การตั้งค่า → แอป → จัดการแอป → เริ่มอัตโนมัติ (หรือ 'อนุญาตเริ่มอัตโนมัติในพื้นหลัง') แล้วเปิด PadGuard"},
      {"oem_body_oxygenos_battery", "설정 → 배터리 → 배터리 최적화 → PadGuard → '제한 없음'을 골라 주세요.", "Settings → Battery → Battery optimization → PadGuard → pick 'Unrestricted'.", "设置 → 电池 → 电池优化 → PadGuard → 选择“无限制”。", "設定 → バッテリー → バッテリー最適化 → PadGuard → 「制限なし」を選びます。", "Настройки → Батарея → Оптимизация батареи → PadGuard → выберите «Без ограничений».", "การตั้งค่า → แบตเตอรี่ → การปรับแบตเตอรี่ให้เหมาะสม → PadGuard → เลือก 'ไม่มีขีดจำกัด'"},
      {"oem_body_oxygenos_lock", "최근 앱 화면에서 PadGuard 카드를 길게 눌러 '잠금'을 켜고, 설정 → 앱 → PadGuard → 배터리에서 '백그라운드 활동 허용'도 켜요.", "Long-press the PadGuard card in recents and pick 'Lock', then also enable 'Allow background activity' in Settings → Apps → PadGuard → Battery.", "在最近任务画面长按 PadGuard 卡片选择“锁定”，并在 设置 → 应用 → PadGuard → 电池 中开启“允许后台活动”。", "最近のアプリ画面で PadGuard のカードを長押しして「ロック」を選び、設定 → アプリ → PadGuard → バッテリー の「バックグラウンド アクティビティを許可」もオンにします。", "Нажмите и удерживайте карточку PadGuard в недавних → «Заблокировать», затем включите «Разрешить фоновую активность» в Настройки → Приложения → PadGuard → Батарея.", "แตะค้างที่การ์ด PadGuard ในแอปล่าสุดแล้วเลือก 'ล็อก' จากนั้นเปิด 'อนุญาตกิจกรรมพื้นหลัง' ในการตั้งค่า → แอป → PadGuard → แบตเตอรี่"},
      {"oem_body_oneui_autostart", "설정 → 배터리 및 디바이스 케어 → 배터리 → 백그라운드 사용 제한 → '절대 잠들지 않는 앱'에 PadGuard를 추가해요.", "Settings → Battery and device care → Battery → Background usage limits → add PadGuard to 'Never sleeping apps'.", "设置 → 电池和设备维护 → 电池 → 后台使用限制 → 将 PadGuard 加入“永不休眠的应用”。", "設定 → バッテリーとデバイスケア → バッテリー → バックグラウンド使用の制限 → 「スリープしないアプリ」に PadGuard を追加します。", "Настройки → Уход за устройством → Батарея → Ограничения фоновой активности → добавьте PadGuard в «Приложения, которые никогда не спят».", "การตั้งค่า → แบตเตอรี่และการดูแลอุปกรณ์ → แบตเตอรี่ → ขีดจำกัดการใช้งานพื้นหลัง → เพิ่ม PadGuard ใน 'แอปที่ไม่หลับตลอดเวลา'"},
      {"oem_body_oneui_battery", "설정 → 배터리 및 디바이스 케어 → 배터리 → 백그라운드 사용 제한에서 PadGuard를 '제한 없음'으로 바꿔요.", "Settings → Battery and device care → Battery → Background usage limits and set PadGuard to 'Unrestricted'.", "设置 → 电池和设备维护 → 电池 → 后台使用限制，将 PadGuard 设为“无限制”。", "設定 → バッテリーとデバイスケア → バッテリー → バックグラウンド使用の制限 で PadGuard を「制限なし」にします。", "Настройки → Уход за устройством → Батарея → Ограничения фоновой активности — переведите PadGuard в «Без ограничений».", "การตั้งค่า → แบตเตอรี่และการดูแลอุปกรณ์ → แบตเตอรี่ → ขีดจำกัดการใช้งานพื้นหลัง แล้วตั้ง PadGuard เป็น 'ไม่มีขีดจำกัด'"},
      {"oem_body_oneui_lock", "앱 정보 → 배터리에서 백그라운드 제한이 꺼져 있는지 확인하고, 설정 → 앱 → PadGuard → 권한에서 사용하지 않는 앱 권한 제거가 꺼져 있는지 봐요.", "Check App info → Battery that background limits are off, and in Settings → Apps → PadGuard → Permissions make sure unused-app permission removal is off.", "在 应用信息 → 电池 确认后台限制已关闭，并在 设置 → 应用 → PadGuard → 权限 中确认未使用应用的权限移除已关闭。", "アプリ情報 → バッテリー でバックグラウンド制限がオフか確認し、設定 → アプリ → PadGuard → 権限 で未使用アプリの権限削除がオフか見ます。", "Проверьте в Сведения о приложении → Батарея, что фоновые ограничения выключены, и в Настройки → Приложения → PadGuard → Разрешения — что удаление разрешений неиспользуемых приложений выключено.", "ตรวจในข้อมูลแอป → แบตเตอรี่ ว่าปิดขีดจำกัดพื้นหลังแล้ว และในการตั้งค่า → แอป → PadGuard → สิทธิ์ ว่าปิดการลบสิทธิ์แอปที่ไม่ได้ใช้นานแล้ว"},
      {"oem_body_hyperos_autostart", "설정 → 앱 → 권한 → 자동 시작에서 PadGuard를 켜요. [자동 실행 설정 열기]가 해당 화면으로 보내 줘요.", "Settings → Apps → Permissions → Autostart and turn PadGuard on. [Open auto-start settings] takes you there.", "设置 → 应用 → 权限 → 自启动，开启 PadGuard。[打开自启动设置] 会带你去该页面。", "設定 → アプリ → 権限 → 自動起動 で PadGuard をオンにします。[自動起動の設定を開く] でその画面へ移動します。", "Настройки → Приложения → Разрешения → Автозапуск — включите PadGuard. Кнопка [Открыть настройки автозапуска] откроет нужный экран.", "การตั้งค่า → แอป → สิทธิ์ → เริ่มอัตโนมัติ แล้วเปิด PadGuard ปุ่ม [เปิดการตั้งค่าเริ่มอัตโนมัติ] จะพาไปหน้านั้น"},
      {"oem_body_hyperos_battery", "설정 → 앱 → PadGuard → 배터리 절약에서 '제한 없음'을 고르고, 앱 정보 → 배터리 → 배터리 절약도 '제한 없음'으로 바꿔요.", "Settings → Apps → PadGuard → Battery saver → 'No restrictions', and in App info → Battery set battery saver to 'No restrictions'.", "设置 → 应用 → PadGuard → 省电策略 → 选择“无限制”，并在 应用信息 → 电池 中将省电策略设为“无限制”。", "設定 → アプリ → PadGuard → バッテリー節約 → 「制限なし」を選び、アプリ情報 → バッテリー の節約設定も「制限なし」にします。", "Настройки → Приложения → PadGuard → Экономия батареи → «Без ограничений», и в Сведения о приложении → Батарея тоже выберите «Без ограничений».", "การตั้งค่า → แอป → PadGuard → ประหยัดแบตเตอรี่ → เลือก 'ไม่มีขีดจำกัด' และในข้อมูลแอป → แบตเตอรี่ ตั้งการประหยัดแบตเตอรี่เป็น 'ไม่มีขีดจำกัด'"},
      {"oem_body_hyperos_lock", "최근 앱 화면에서 PadGuard 카드를 아래로 당겨 잠그고, 앱 정보 → 권한에서 '기타 권한'의 '백그라운드에서 실행'을 허용해요.", "In recents, pull the PadGuard card down to lock it, and in App info → Permissions allow 'Run in background' under Other permissions.", "在最近任务画面下拉 PadGuard 卡片将其锁定，并在 应用信息 → 权限 的“其他权限”中允许“后台运行”。", "最近のアプリ画面で PadGuard のカードを下に引いてロックし、アプリ情報 → 権限 の「その他の権限」で「バックグラウンドでの実行」を許可します。", "В недавних приложениях потяните карточку PadGuard вниз, чтобы закрепить её, и в Сведения о приложении → Разрешения → Другие разрешения разрешите «Работа в фоне».", "ในแอปล่าสุด ลากการ์ด PadGuard ลงเพื่อล็อก และในข้อมูลแอป → สิทธิ์ ที่ 'สิทธิ์อื่น' อนุญาต 'ทำงานในพื้นหลัง'"},
      {"oem_body_funtouch_autostart", "설정 → 앱 및 권한 → 권한 관리 → 자동 시작에서 PadGuard를 켜요. iManager의 백그라운드 전원 관리에서도 허용해요.", "Settings → Apps & permissions → Permission manager → Autostart and turn PadGuard on. Also allow it in iManager's background power management.", "设置 → 应用与权限 → 权限管理 → 自启动 中开启 PadGuard，并在 iManager 的后台电源管理中允许它。", "設定 → アプリと権限 → 権限管理 → 自動起動 で PadGuard をオンにします。iManager のバックグラウンド電源管理でも許可します。", "Настройки → Приложения и разрешения → Управление разрешениями → Автозапуск — включите PadGuard. Также разрешите его в фоновом управлении питанием iManager.", "การตั้งค่า → แอปและสิทธิ์ → จัดการสิทธิ์ → เริ่มอัตโนมัติ แล้วเปิด PadGuard และอนุญาตใน مدیریتพลังงานพื้นหลังของ iManager ด้วย"},
      {"oem_body_funtouch_battery", "설정 → 배터리 → 백그라운드 전원 관리 → PadGuard → '제한 없음'을 골라 주세요.", "Settings → Battery → Background power management → PadGuard → pick 'Unrestricted'.", "设置 → 电池 → 后台电源管理 → PadGuard → 选择“无限制”。", "設定 → バッテリー → バックグラウンド電源管理 → PadGuard → 「制限なし」を選びます。", "Настройки → Батарея → Фоновое управление питанием → PadGuard → выберите «Без ограничений».", "การตั้งค่า → แบตเตอรี่ → การจัดการพลังงานพื้นหลัง → PadGuard → เลือก 'ไม่มีขีดจำกัด'"},
      {"oem_body_funtouch_lock", "최근 앱 화면에서 PadGuard 카드를 길게 눌러 '잠금'을 켜고, iManager → 앱 관리에서 백그라운드 실행을 허용해요.", "Long-press the PadGuard card in recents and pick 'Lock', and in iManager → App manager allow it to run in the background.", "在最近任务画面长按 PadGuard 卡片选择“锁定”，并在 iManager → 应用管理 中允许后台运行。", "最近のアプリ画面で PadGuard のカードを長押しして「ロック」を選び、iManager → アプリ管理 でバックグラウンドでの実行を許可します。", "Нажмите и удерживайте карточку PadGuard в недавних → «Заблокировать», и в iManager → Управление приложениями разрешите работу в фоне.", "แตะค้างที่การ์ด PadGuard ในแอปล่าสุดแล้วเลือก 'ล็อก' และใน iManager → จัดการแอป อนุญาตให้ทำงานในพื้นหลัง"},
      {"oem_body_generic_autostart", "Android 설정에는 자동 실행 항목이 따로 없어요. 대신 앱 정보 → 배터리에서 '제한 없음'을 골라 주세요.", "Stock Android has no separate auto-start toggle. Choose 'Unrestricted' in App info → Battery instead.", "原生 Android 没有单独的自启动选项。请在 应用信息 → 电池 中选择“无限制”。", "標準の Android には自動起動の項目がありません。代わりにアプリ情報 → バッテリー で「制限なし」を選びます。", "В чистом Android нет отдельного пункта автозапуска. Выберите «Без ограничений» в Сведения о приложении → Батарея.", "Android ทั่วไปไม่มีหัวข้อเริ่มอัตโนมัติแยก ให้เลือก 'ไม่มีขีดจำกัด' ในข้อมูลแอป → แบตเตอรี่ แทน"},
      {"oem_body_generic_battery", "설정 → 배터리 → 배터리 최적화에서 PadGuard를 찾아 '제한하지 않음'을 골라 주세요.", "Settings → Battery → Battery optimization, find PadGuard and pick 'Don't optimize'.", "设置 → 电池 → 电池优化 中找到 PadGuard 并选择“不优化”。", "設定 → バッテリー → バッテリー最適化 で PadGuard を選んで「最適化しない」にします。", "Настройки → Батарея → Оптимизация батареи — найдите PadGuard и выберите «Не оптимизировать».", "การตั้งค่า → แบตเตอรี่ → การปรับแบตเตอรี่ให้เหมาะสม หา PadGuard แล้วเลือก 'ไม่ปรับให้เหมาะสม'"},
      {"oem_body_generic_lock", "최근 앱 화면에서 PadGuard를 고정해 두고, 앱 정보 → 배터리에서 '백그라운드 활동 허용'이 켜져 있는지 확인해요.", "Pin PadGuard in the recents screen and check that 'Allow background activity' is on in App info → Battery.", "在最近任务画面固定 PadGuard，并在 应用信息 → 电池 中确认“允许后台活动”已开启。", "最近のアプリ画面で PadGuard を固定し、アプリ情報 → バッテリー の「バックグラウンド アクティビティを許可」がオンか確認します。", "Закрепите PadGuard в списке недавних приложений и проверьте, что «Разрешить фоновую активность» включено в Сведения о приложении → Батарея.", "ปักหมุด PadGuard ในแอปล่าสุด และตรวจในข้อมูลแอป → แบตเตอรี่ ว่าเปิด 'อนุญาตกิจกรรมพื้นหลัง' ไว้แล้ว"},
      {"gloss_overline", "GLOSSARY", "GLOSSARY", "术语说明", "用語解説", "ГЛОССАРИЙ", "อธิบายคำศัพท์"},
      {"gloss_btn_desc", "쉽게 설명 보기", "Explain this", "查看简单说明", "やさしい説明を見る", "Простое объяснение", "ดูคำอธิบายง่าย ๆ"},
      {"gloss_monitor_desc", "Android가 백그라운드 앱의 자식 프로세스를 감시하는 스위치예요. 0이면 감시를 꺼서 32개 제한과 과도한 CPU 사용 시 종료를 모두 풀어요.", "The switch Android uses to watch child processes of background apps. 0 turns monitoring off, lifting the 32-process cap and the excessive-CPU kill together.", "Android 用来监视后台应用子进程的开关。设为 0 会关闭监控，同时解除 32 个上限和 CPU 占用过高时的结束。", "Android がバックグラウンド アプリの子プロセスを監視するスイッチです。0 にすると監視がオフになり、32 個の制限と CPU 過使用時の終了が両方とも解かれます。", "Переключатель, которым Android следит за дочерними процессами фоновых приложений. 0 выключает мониторинг и снимает и лимит 32, и убийство за чрезмерную нагрузку CPU.", "สวิตช์ที่ Android ใช้เฝ้าดูโปรเซสลูกของแอปพื้นหลัง ค่า 0 จะปิดการเฝ้าดู ปลดทั้งขีดจำกัด 32 โปรเซสและการปิดเมื่อใช้ CPU มากเกินไป"},
      {"gloss_max32_desc", "기기가 동시에 돌릴 수 있는 자식 프로세스 개수의 기본 상한(32개)이에요. device_config 값이라 ADB 모드에서는 32로 그대로 보일 수 있어요.", "The default cap (32) on child processes running at once. It lives in device_config, so in ADB mode it can still read 32.", "设备同时可运行的子进程数量默认上限（32 个）。它属于 device_config，在 ADB 模式下可能仍显示 32。", "端末が同時に動かせる子プロセスの既定の上限（32 個）です。device_config の値なので、ADB モードでは 32 のままのことがあります。", "Стандартный потолок (32) одновременно работающих дочерних процессов. Это значение device_config, поэтому в режиме ADB оно может оставаться 32.", "ขีดจำกัดพื้นฐาน (32) ของโปรเซสลูกที่ทำงานพร้อมกัน เป็นค่าใน device_config ดังนั้นในโหมด ADB จึงอาจยังเห็นเป็น 32"},
      {"gloss_device_config_desc", "Android의 기기별 설정 저장소예요. max_phantom_processes 같은 값이 여기 있고, GMS 동기화가 이 값을 덮어쓸 수 있어요.", "Android's per-device configuration store. Values like max_phantom_processes live here, and GMS sync can overwrite them.", "Android 的设备级配置存储。max_phantom_processes 等值存放在这里，GMS 同步可能会覆盖它。", "Android の端末ごとの設定ストアです。max_phantom_processes などの値がここにあり、GMS 同期が上書きすることがあります。", "Хранилище настроек устройства в Android. Здесь лежат значения вроде max_phantom_processes, и синхронизация GMS может их перезаписать.", "ที่เก็บการตั้งค่าระดับอุปกรณ์ของ Android ค่าอย่าง max_phantom_processes อยู่ที่นี่ และการซิงก์ GMS อาจเขียนทับได้"},
      {"gloss_athena_desc", "ColorOS가 앱을 미리 얼려 백그라운드 동작을 줄이는 절전 기능이에요. PadGuard는 상태만 읽고 끄거나 켜지 않아요.", "A ColorOS power-saving feature that pre-freezes apps to cut background work. PadGuard only reads its status and never enables or disables it.", "ColorOS 预先冻结应用以减少后台活动的省电功能。PadGuard 只读取状态，不会开启或关闭它。", "ColorOS がアプリを先に凍結してバックグラウンド動作を減らす省電力機能です。PadGuard は状態を読むだけで、オン・オフしません。", "Энергосберегающая функция ColorOS: заранее замораживает приложения, чтобы сократить фоновую работу. PadGuard только читает её состояние и не включает и не выключает её.", "ฟีเจอร์ประหยัดพลังงานของ ColorOS ที่แช่แข็งแอปไว้ล่วงหน้าเพื่อลดการทำงานพื้นหลัง PadGuard อ่านแค่สถานะและไม่เปิดหรือปิดให้"},
      {"gloss_wss_desc", "ADB로 한 번 허용하면 앱이 시스템 설정을 직접 바꿀 수 있게 되는 권한이에요. PadGuard는 감시 스위치를 바꿀 때만 써요.", "A permission that, once granted via ADB, lets the app change system settings directly. PadGuard uses it only to change the monitor switch.", "通过 ADB 授权一次后，应用即可直接更改系统设置的权限。PadGuard 只用它来更改监控开关。", "ADB で一度許可すると、アプリがシステム設定を直接変えられるようになる権限です。PadGuard は監視スイッチを変えるときだけ使います。", "Разрешение, которое после выдачи через ADB позволяет приложению напрямую менять системные настройки. PadGuard использует его только для переключателя мониторинга.", "สิทธิ์ที่เมื่ออนุญาตผ่าน ADB ครั้งเดียวแล้ว แอปจะเปลี่ยนการตั้งค่าระบบได้โดยตรง PadGuard ใช้เฉพาะตอนเปลี่ยนสวิตช์เฝ้าดู"},
      {"whatsnew_badge", "v%1$s 새 기능 보기", "See what's new in v%1$s", "查看 v%1$s 新功能", "v%1$s の新機能を見る", "Что нового в v%1$s", "ดูฟีเจอร์ใหม่ใน v%1$s"},
      {"whatsnew_overline", "WHAT'S NEW", "WHAT'S NEW", "新功能", "新機能", "ЧТО НОВОГО", "มีอะไรใหม่"},
      {"whatsnew_title", "v%1$s 새 기능", "New in v%1$s", "v%1$s 新功能", "v%1$s の新機能", "Новое в v%1$s", "ฟีเจอร์ใหม่ใน v%1$s"},
      {"whatsnew_dismiss", "새 기능 안내 닫기", "Dismiss what's new", "关闭新功能提示", "新機能のお知らせを閉じる", "Скрыть уведомление о новом", "ปิดประกาศฟีเจอร์ใหม่"},
      {"whatsnew_v0115_1", "Service Doctor: 7가지 핵심 항목을 ✓ 확인됨 · ! 수동 필요 · ? 미지원·미확인으로 한눈에 보여 줘요.", "Service Doctor: seven core checks at a glance with ✓ confirmed · ! needs you · ? unknown.", "Service Doctor：一眼查看七项核心检查：✓ 已确认 · ! 需手动 · ? 未知。", "Service Doctor：7 つの重要項目を ✓ 確認済み・! 手動が必要・? 未確認 でひと目で表示。", "Service Doctor: семь ключевых проверок на одном экране: ✓ подтверждено · ! нужно вручную · ? нет данных.", "Service Doctor: ตรวจ 7 รายการสำคัญในหน้าเดียว ✓ ยืนยันแล้ว · ! ต้องตั้งเอง · ? ไม่ทราบ"},
      {"whatsnew_v0115_2", "제조사 자동 감지(OPPO·OnePlus·Samsung·Xiaomi·vivo): 자동 실행 · 배터리 제한 없음 · 최근 앱 잠금 설정으로 바로 이동.", "Automatic OEM detection (OPPO · OnePlus · Samsung · Xiaomi · vivo): jump straight to auto-start, unrestricted battery and recents lock.", "自动识别厂商（OPPO · OnePlus · Samsung · Xiaomi · vivo）：直达自启动、电池无限制和最近任务锁定设置。", "メーカー自動検出（OPPO · OnePlus · Samsung · Xiaomi · vivo）：自動起動・バッテリー制限なし・最近のアプリのロックへ直行。", "Автоопределение производителя (OPPO · OnePlus · Samsung · Xiaomi · vivo): переход прямо к автозапуску, батарее без ограничений и блокировке в недавних.", "ตรวจผู้ผลิตอัตโนมัติ (OPPO · OnePlus · Samsung · Xiaomi · vivo): ไปที่เริ่มอัตโนมัติ · แบตเตอรี่ไม่จำกัด · ล็อกแอปล่าสุด ได้ทันที"},
      {"whatsnew_v0115_3", "어려운 용어 옆 ? 버튼을 누르면 쉬운 한 줄 설명이 열려요 (settings_enable_monitor_phantom_procs · max_phantom_processes=32 · device_config · Athena · WRITE_SECURE_SETTINGS).", "Tap the ? button beside hard terms for a plain one-line explanation (settings_enable_monitor_phantom_procs · max_phantom_processes=32 · device_config · Athena · WRITE_SECURE_SETTINGS).", "点按难懂术语旁的 ? 按钮即可查看通俗的一句话说明（settings_enable_monitor_phantom_procs · max_phantom_processes=32 · device_config · Athena · WRITE_SECURE_SETTINGS）。", "難しい用語の横の ? ボタンを押すと、やさしい一行説明が開きます（settings_enable_monitor_phantom_procs · max_phantom_processes=32 · device_config · Athena · WRITE_SECURE_SETTINGS）。", "Нажмите ? рядом со сложным термином — появится простое объяснение в одну строку (settings_enable_monitor_phantom_procs · max_phantom_processes=32 · device_config · Athena · WRITE_SECURE_SETTINGS).", "แตะปุ่ม ? ข้างคำศัพท์ยากเพื่อดูคำอธิบายสั้น ๆ ที่เข้าใจง่าย (settings_enable_monitor_phantom_procs · max_phantom_processes=32 · device_config · Athena · WRITE_SECURE_SETTINGS)"},
      {"whatsnew_v0115_4", "업데이트 직후 새 기능 안내를 한 번 보여 주고, 닫으면 다시 뜨지 않아요. 재설치·초기 실행 때는 조용해요.", "Shows a one-line what's-new notice once after an update; dismiss it and it stays gone. Silent on a fresh install.", "更新后只显示一次新功能提示，关闭后不再出现；全新安装时不会弹出。", "更新直後に新機能のお知らせを一度だけ表示し、閉じると二度と出ません。新規インストール時は何も出ません。", "После обновления один раз показывает уведомление о новом; закройте — и оно больше не появится. При чистой установке молчит.", "แสดงประกาศฟีเจอร์ใหม่ครั้งเดียวหลังอัปเดต ปิดแล้วจะไม่ขึ้นอีก และจะไม่รบกวนตอนติดตั้งใหม่"},
      {"whatsnew_v0115_5", "버그·보안 감사: 진단 로그의 access_token·client_secret 같은 접두사 붙은 비밀 누출, 백업 JSON 문법 검증, 이력 경계 잘림, 버전 비교의 전각 숫자를 고쳤어요.", "Bug and security audit: fixed secret leaks with prefixed keys like access_token / client_secret in diagnostic logs, strict backup JSON grammar, history boundary truncation and full-width digits in version comparison.", "缺陷与安全审计：修复诊断日志中 access_token、client_secret 等带前缀密钥的泄露，以及备份 JSON 语法校验、历史边界截断和版本比较中的全角数字。", "バグ・セキュリティ監査：診断ログで access_token・client_secret など接頭辞付きの秘密が漏れる問題、バックアップ JSON の文法検証、履歴の境界切り詰め、バージョン比較の全角数字を修正しました。", "Аудит ошибок и безопасности: устранена утечка секретов с префиксом вроде access_token / client_secret в журнале диагностики, строгая проверка грамматики JSON резервной копии, обрезание истории на границе и полноширинные цифры при сравнении версий.", "ตรวจบั๊กและความปลอดภัย: แก้การรั่วของความลับที่มีคำนำหน้าอย่าง access_token · client_secret ในบันทึกวินิจฉัย ตรวจไวยากรณ์ JSON ของแบ็กอัป การตัดประวัติที่ขอบ และตัวเลขเต็มความกว้างในการเทียบเวอร์ชัน"},
      {"doctor_copy_btn", "진단 요약 복사", "Copy summary", "复制诊断摘要", "診断要約をコピー", "Копировать сводку", "คัดลอกสรุป"},
      {"doctor_copied", "진단 요약을 복사했어요", "Diagnostic summary copied", "已复制诊断摘要", "診断要約をコピーしました", "Сводка диагностики скопирована", "คัดลอกสรุปการวินิจฉัยแล้ว"},
      {"doctor_summary_report_title", "Service Doctor 진단 요약", "Service Doctor diagnostic summary", "Service Doctor 诊断摘要", "Service Doctor 診断要約", "Сводка диагностики Service Doctor", "สรุปการวินิจฉัย Service Doctor"},
      {"doctor_summary_oem", "제조사: %1$s", "OEM: %1$s", "厂商：%1$s", "メーカー: %1$s", "Производитель: %1$s", "ผู้ผลิต: %1$s"},
      {"doctor_bg_partial", "값 일부를 읽지 못했어요 · 앱 대기 버킷: %1$s", "Some values could not be read · app standby bucket: %1$s", "部分数值无法读取 · 应用待机分组：%1$s", "一部の値を読み取れません · アプリのスタンバイ バケット: %1$s", "Часть значений не прочитать · бакет ожидания приложения: %1$s", "อ่านค่าบางส่วนไม่ได้ · บักเก็ตสแตนด์บายของแอป: %1$s"},
      {"gloss_bucket_desc", "Android가 최근 사용 빈도로 앱을 나눠 백그라운드 실행을 제한하는 단계예요. RUN_ANY_IN_BACKGROUND 앱옵과 함께 판정해요.", "Stages Android uses to limit background work by how recently an app was used. Checked together with the RUN_ANY_IN_BACKGROUND app-op.", "Android 按最近使用频率把应用分组以限制后台运行的档位。与 RUN_ANY_IN_BACKGROUND app-op 一起判定。", "最近の使用頻度でアプリを分け、バックグラウンド実行を制限する Android の段階です。RUN_ANY_IN_BACKGROUND app-op と一緒に判定します。", "Ступени, по которым Android ограничивает фоновую работу в зависимости от недавнего использования. Проверяются вместе с app-op RUN_ANY_IN_BACKGROUND.", "ระดับที่ Android ใช้แบ่งแอปตามความถี่ใช้งานล่าสุดเพื่อจำกัดการทำงานพื้นหลัง ตรวจร่วมกับ app-op RUN_ANY_IN_BACKGROUND"},
      {"adb_read_label", "추가 점검 명령 (읽기 전용)", "More checks (read-only)", "更多检查命令（只读）", "追加の確認コマンド（読み取り専用）", "Доп. проверки (только чтение)", "คำสั่งตรวจเพิ่มเติม (อ่านอย่างเดียว)"},
      {"adb_read_caption", "배터리 화이트리스트·앱 대기 버킷·RUN_ANY_IN_BACKGROUND·sync_disabled_for_tests를 읽기만 해요. 위 칩의 터미널 문법을 따르며, PadGuard는 자동 실행·강제 수정을 하지 않아요.", "Only reads the battery allow-list, app standby bucket, RUN_ANY_IN_BACKGROUND and sync_disabled_for_tests — written for the terminal chip above; PadGuard never runs a command or forces a change.", "只读取电池白名单、应用待机分组、RUN_ANY_IN_BACKGROUND 与 sync_disabled_for_tests — 按上方芯片的终端语法生成；PadGuard 不会自动执行或强制修改。", "バッテリー ホワイトリスト・アプリのスタンバイ バケット・RUN_ANY_IN_BACKGROUND・sync_disabled_for_tests を読むだけです。上のチップの端末構文に従い、PadGuard は自動実行や強制変更をしません。", "Только читает белый список батареи, бакет ожидания приложения, RUN_ANY_IN_BACKGROUND и sync_disabled_for_tests — под выбранный выше терминал; PadGuard никогда не запускает команды и не меняет значения принудительно.", "อ่านอย่างเดียว: รายการแบตเตอรี่ บักเก็ตสแตนด์บายของแอป RUN_ANY_IN_BACKGROUND และ sync_disabled_for_tests ตามไวยากรณ์เทอร์มินัลของชิปด้านบน PadGuard ไม่รันหรือบังคับแก้ไขเอง"},
      {"adb_read_copy", "점검 명령 복사", "Copy check commands", "复制检查命令", "確認コマンドをコピー", "Копировать команды", "คัดลอกคำสั่งตรวจ"},
      {"adb_recover_label", "복구 명령 (직접 실행할 때만)", "Recovery commands (run by hand only)", "恢复命令（仅手动执行）", "復旧コマンド（手動で実行するときのみ）", "Команды восстановления (только вручную)", "คำสั่งกู้คืน (รันเองเท่านั้น)"},
      {"adb_recover_caption", "값이 막혀 있을 때 되돌리는 명령이에요. 복사해서 필요할 때만 직접 실행해 주세요 — PadGuard는 대신 실행하지 않아요.", "Commands that undo a restriction if one is blocking the app. Copy them and run only when you choose — PadGuard never runs them for you.", "解除限制时用来恢复的命令。复制后仅在需要时手动执行——PadGuard 不会替你运行。", "制限がかかっているときに元へ戻すコマンドです。コピーして必要なときだけ手動で実行してください — PadGuard が代わりに実行することはありません。", "Команды, снимающие ограничение, если оно мешает приложению. Скопируйте и запускайте только по своему решению — PadGuard не запускает их сам.", "คำสั่งที่ใช้คืนค่าหากมีการจำกัดอยู่ คัดลอกแล้วรันเองเมื่อต้องการ — PadGuard จะไม่รันให้"},
      {"adb_recover_copy", "복구 명령 복사", "Copy recovery commands", "复制恢复命令", "復旧コマンドをコピー", "Копировать восстановление", "คัดลอกคำสั่งกู้คืน"},
      {"whatsnew_v0116_1", "Service Doctor에 [진단 요약 복사] 버튼 — 7행 판정과 제조사 이름을 민감정보 없이 한 번에 복사하고, 공유 진단 보고서에도 포함해요.", "Service Doctor gets a [Copy summary] button — copies the seven verdicts and the detected OEM name in one tap with no personal data, and adds them to the shared diagnostic report.", "Service Doctor 新增 [复制诊断摘要] 按钮 — 一键复制七项判定和厂商名称，不含敏感信息，并加入共享诊断报告。", "Service Doctor に [診断要約をコピー] ボタン — 7 項目の判定とメーカー名を個人情報なしで一括コピーし、共有診断レポートにも含めます。", "В Service Doctor появилась кнопка [Копировать сводку] — копирует семь вердиктов и имя производителя без личных данных и добавляет их в общий отчёт диагностики.", "Service Doctor มีปุ่ม [คัดลอกสรุป] — คัดลอกผลตัดสิน 7 ข้อและชื่อผู้ผลิตในครั้งเดียวโดยไม่มีข้อมูลส่วนตัว และใส่ในรายงานวินิจฉัยที่แชร์"},
      {"whatsnew_v0116_2", "ADB 도우미 확장 — CMD/PowerShell/Shell 칩에 맞춰 배터리 화이트리스트·대기 버킷·RUN_ANY_IN_BACKGROUND·sync_disabled_for_tests 읽기 명령과 복구 명령을 복사해요.", "ADB helper expanded — read-only checks for the battery allow-list, standby bucket, RUN_ANY_IN_BACKGROUND and sync_disabled_for_tests plus recovery commands, in the CMD/PowerShell/Shell chip's syntax.", "ADB 助手扩展 — 按 CMD/PowerShell/Shell 芯片语法提供电池白名单、待机分组、RUN_ANY_IN_BACKGROUND、sync_disabled_for_tests 只读检查命令与恢复命令。", "ADB ヘルパー拡張 — CMD/PowerShell/Shell チップに合わせてバッテリー ホワイトリスト・スタンバイ バケット・RUN_ANY_IN_BACKGROUND・sync_disabled_for_tests の読み取りコマンドと復旧コマンドをコピー。", "Расширен помощник ADB — команды только для чтения (белый список батареи, бакет ожидания, RUN_ANY_IN_BACKGROUND, sync_disabled_for_tests) и команды восстановления под CMD/PowerShell/Shell.", "ขยายตัวช่วย ADB — คำสั่งอ่านอย่างเดียวสำหรับรายการแบตเตอรี่ บักเก็ตสแตนด์บาย RUN_ANY_IN_BACKGROUND และ sync_disabled_for_tests พร้อมคำสั่งกู้คืน ตามชิป CMD/PowerShell/Shell"},
      {"whatsnew_v0116_3", "Service Doctor 가짜 초록불 수정 — 백그라운드 앱옵·대기 버킷 중 한쪽을 못 읽으면 ✓ 대신 ? 미지원·미확인으로 표시해요.", "Service Doctor stops showing a false green — if either the background app-op or the standby bucket cannot be read, the row shows ? unknown instead of ✓.", "修复 Service Doctor 的虚假绿灯 — 后台 app-op 或待机分组任一项读不到时显示 ? 未知，而不是 ✓。", "Service Doctor の偽の緑を修正 — バックグラウンド app-op またはスタンバイ バケットのどちらかが読めない場合は ✓ ではなく ? 未確認を表示します。", "Исправлен ложный зелёный в Service Doctor — если не прочитать app-op фона или бакет ожидания, строка показывает ? нет данных вместо ✓.", "แก้ไฟเขียวหลอกใน Service Doctor — ถ้าอ่าน app-op พื้นหลังหรือบักเก็ตสแตนด์บายไม่ได้ จะแสดง ? ไม่ทราบ แทน ✓"},
      {"whatsnew_v0116_4", "버그·보안 감사 — JSON 숫자 문법(RFC 8259), 공식 백업의 비JSON 값 거부, What's New 닫기 버튼 접근성, 대기 버킷 ? 설명을 고치고 넣었어요.", "Bug and security audit — strict RFC 8259 JSON numbers, official backup rejects non-JSON values, the What's New close button is reachable by TalkBack, and a new ? explanation for the standby bucket.", "缺陷与安全审计 — 严格按 RFC 8259 解析 JSON 数字、官方备份拒绝非 JSON 值、What's New 关闭按钮可被 TalkBack 操作，并新增待机分组 ? 说明。", "バグ・セキュリティ監査 — JSON 数値の RFC 8259 厳密化、公式バックアップで非 JSON 値を拒否、What's New の閉じるボタンのアクセシビリティ、スタンバイ バケットの ? 説明を追加。", "Аудит ошибок и безопасности — строгие числа JSON по RFC 8259, резервная копия отклоняет не-JSON значения, кнопка закрытия «что нового» доступна в TalkBack, добавлено объяснение ? для бакета ожидания.", "ตรวจบั๊กและความปลอดภัย — ตรวจตัวเลข JSON ตาม RFC 8259 เข้มงวด, แบ็กอัปทางการปฏิเสธค่าที่ไม่ใช่ JSON, ปุ่มปิด What's New เข้าถึงได้ด้วย TalkBack และเพิ่มคำอธิบาย ? ของบักเก็ตสแตนด์บาย"},
      {"whatsnew_v0116_5", "ADB 복구 명령은 직접 실행할 때만 쓰고, PadGuard는 어떤 값도 자동으로 바꾸지 않아요.", "The ADB recovery commands are only for you to run by hand — PadGuard never changes any value automatically.", "ADB 恢复命令仅限你手动执行 — PadGuard 不会自动更改任何值。", "ADB 復旧コマンドは手動で実行するときだけ使い、PadGuard はどんな値も自動で変えません。", "Команды восстановления ADB — только для ручного запуска: PadGuard ничего не меняет автоматически.", "คำสั่งกู้คืน ADB ใช้เมื่อคุณรันเองเท่านั้น PadGuard จะไม่เปลี่ยนค่าใด ๆ อัตโนมัติ"},
  };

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

  /**
   * Formats a translated pattern for an explicit language. Never throws on bad placeholders.
   *
   * <p>v0.1.4: the substitution is a <b>single pass</b> over the pattern. Only this table's own
   * positional tokens ({@code %N$s} / {@code %N$d}, 1-based) and {@code %%} are recognised, and
   * each argument is appended verbatim the moment its token is read — the appended text is never
   * scanned again, so an argument that itself looks like a placeholder ({@code %2$s}, {@code {2}})
   * stays literal instead of being substituted a second time. No {@link String#format}
   * format-specifier exception can escape: a token whose argument index is out of range returns
   * the pattern unchanged (the honest fallback the UI already relied on), and any other '%' is
   * kept as plain text.
   */
  public static String format(String lang, String key, Object... args) {
    String pattern = t(lang, key);
    if (args == null || args.length == 0) return pattern;
    StringBuilder sb = new StringBuilder(pattern.length() + 16);
    int n = pattern.length();
    int i = 0;
    while (i < n) {
      char c = pattern.charAt(i);
      if (c != '%') {
        sb.append(c);
        i++;
        continue;
      }
      if (i + 1 < n && pattern.charAt(i + 1) == '%') {
        sb.append('%');
        i += 2;
        continue;
      }
      int j = i + 1;
      int index = 0;
      int digits = 0;
      while (j < n && pattern.charAt(j) >= '0' && pattern.charAt(j) <= '9') {
        if (digits < 6) index = index * 10 + (pattern.charAt(j) - '0');
        digits++;
        j++;
      }
      char spec = j < n ? pattern.charAt(j) : '\0';
      boolean token =
          digits > 0 && digits <= 6 && spec == '$' && j + 1 < n
              && (pattern.charAt(j + 1) == 's' || pattern.charAt(j + 1) == 'd');
      if (!token) {
        // Not one of this table's tokens (a stray '%' in a caption): keep it verbatim.
        sb.append('%');
        i++;
        continue;
      }
      if (index < 1 || index > args.length) return pattern;
      Object arg = args[index - 1];
      sb.append(arg == null ? "null" : String.valueOf(arg));
      i = j + 2;
    }
    return sb.toString();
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
