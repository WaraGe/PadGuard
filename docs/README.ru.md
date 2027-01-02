<div align="center">

# PadGuard

[한국어](../README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | Русский | [ไทย](README.th.md)

Переключайте ограничение дочерних процессов на OPPO Pad Mini (OPD2515 · ColorOS 17) плиткой быстрых настроек и проверяйте настройки батареи, уведомлений и автозапуска приложений, чьи уведомления приходят с задержкой.

**[⬇ Скачать PadGuard-1.0.3.apk](https://github.com/WaraGe/PadGuard/releases/download/v1.0.3/PadGuard-1.0.3.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.3/PadGuard-1.0.3.apk.sha256) · [Релизы](https://github.com/WaraGe/PadGuard/releases/latest)

</div>

## Возможности

- **Защита · Плитка** — включение и выключение ограничения дочерних процессов (`settings_enable_monitor_phantom_procs`) и быстрая плитка в шторке.
- **Проверка уведомлений** — для каждого отслеживаемого приложения показывает реальные значения оптимизации батареи и разрешения на уведомления, открывает экраны автозапуска и уведомлений.
- **Service Doctor** — ключевые проверки с первого взгляда и готовые команды ADB для ПК, например проверка скрытой блокировки пушей ColorOS (`deepsleep_switch_state`, `cmd package unstop`).
- **Сравнение доставки уведомлений** — фиксирует, пришло ли уведомление на самом деле до и после изменения энергосбережения: **не измерено · пришло · задержка · не пришло**, а сводку можно отправить.
- **Обновление в приложении** — скачивает только официальный APK из GitHub Releases и проверяет SHA-256.

## Требования

| Пункт | Описание |
|---|---|
| Устройство | OPPO Pad Mini (OPD2515 · ColorOS 17) |
| Android | 8.0 (API 28) и выше · targetSdk 35 |
| Доступ | одно разрешение ADB или временный root (`su`) |
| Версия | v1.0.3 (versionCode 62) · `dev.warage.padguard` |

## Установка и использование

1. Скачайте и установите APK выше.
2. Откройте приложение и один раз выдайте доступ на вкладке **[Защита · Плитка]**.
   - **ADB (без root, один раз)**: `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - Или при активном временном root (Shark-en + KernelSU) разрешите запрос `su` от PadGuard в KernelSU.
3. В редактировании быстрых настроек (карандаш) перетащите плитку **PadGuard Ограничение дочерних процессов** на нужное место и переключайте её прямо из шторки.
4. На вкладке **[Проверка уведомлений]** найдите и добавьте приложения, затем кнопками **[Батарея] · [Автозапуск] · [Уведомления]** откройте нужные экраны и разрешите.

## История изменений

Прежние версии доступны на [GitHub Releases](https://github.com/WaraGe/PadGuard/releases), там же перечислены изменения каждой версии.

<details>
<summary><b>Разрешения · примечания · состояния плитки</b></summary>

### Состояния плитки

| Плитка | Значение |
|---|---|
| **Ограничение снято** (активна) | ограничение дочерних процессов выключено |
| **Ограничение включено** (неактивна) | включено ограничение Android по умолчанию (32 дочерних процесса на приложение) |
| **Нужно разрешение** (неактивна) | ещё нет ни разрешения ADB, ни root |

### Разрешения (ровно четыре)

| Разрешение | Зачем |
|---|---|
| `INTERNET` | проверка и загрузка обновлений в приложении (только GitHub Releases) |
| `REQUEST_INSTALL_PACKAGES` | открыть системную установку для скачанного APK обновления |
| `WRITE_SECURE_SETTINGS` | необязательно, один раз через ADB; смена ограничения дочерних процессов без root |
| `moe.shizuku.manager.permission.API_V23` | необязательно, только при установленном приложении Shizuku: реально менять и проверять `max_phantom_processes` в `ActivityManager` без root |

- Других разрешений нет (нет `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, спец. возможностей и доступа к памяти).
- **Меню для разработчиков по ROM (v1.0.1)** — китайская (`OPD2515`): **Disable permission monitoring**; глобальная (`OPD2516` · ColorOS 17): **Disable system optimization** (может быть только в английском интерфейсе; переключает `persist.sys.permission.enable` true → false). Если не удалось определить, приложение показывает оба названия.
- **Управление DeviceConfig без root (v1.0.1)** — одного `WRITE_SECURE_SETTINGS` может не хватить: реальное значение `max_phantom_processes` в `ActivityManager` остаётся 32. При наличии **Shizuku** (необязательно) или root `su` приложение выполняет `device_config put activity_manager max_phantom_processes 2147483647` и проверяет его через `dumpsys activity settings`. Успехом считается только реально прочитанное значение с устройства; если прочитать нельзя, приложение честно об этом сообщает. Блокировка синхронизации DeviceConfig не включается без вашего согласия.
- Временный root сбрасывается после перезагрузки. Без `su` приложение работает через разрешение ADB.
- Автозапуск и закрепление в недавних приложениях приложение изменить не может и только открывает нужный экран.
- Экраны настроек и подписи плитки на разных устройствах могут отличаться.

</details>

<details>
<summary><b>Решение проблем · FAQ</b></summary>

- **Проверка разрешения (v1.0.1)**: `adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **Проверка реального значения `ActivityManager` (v1.0.1)**: `adb shell "dumpsys activity settings | grep max_phantom_processes"` · вернуть DeviceConfig `adb shell device_config delete activity_manager max_phantom_processes`

- **Переключение напрямую через ADB** (разрешение PadGuard не нужно)

  ```bash
  # Снять
  adb shell settings put global settings_enable_monitor_phantom_procs 0
  # Ограничить
  adb shell settings put global settings_enable_monitor_phantom_procs 1
  ```

  В режиме ADB меняется только это значение. Проверьте его командой `adb shell settings get global settings_enable_monitor_phantom_procs` (0 = снято), а `max_phantom_processes` в dumpsys — командой `adb shell "dumpsys activity settings | grep max_phantom_processes"` (в Windows можно `| findstr max_phantom_processes`).
- **Разом вывести приложения из оптимизации батареи через ADB на ПК**: вставьте и выполните блок **[Скопировать N команд ADB]** под списком [Проверка уведомлений] (белый список Doze `adb shell dumpsys deviceidle whitelist +<pkg>`).
- **Плитка показывает «Нужно разрешение»**: выполните команду ADB один раз из карточки [Права и команды] на вкладке [Защита · Плитка] или разрешите `su` в KernelSU.

</details>

<details>
<summary><b>Разработка · сборка</b></summary>

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), без Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # тесты JVM на компьютере
```

- Пакет `dev.warage.padguard` · чистый Java · minSdk 28 · targetSdk 35
- Заметки к релизам: `docs/releases/` · полная история: `CHANGELOG.md`

</details>

## Лицензия

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
