<div align="center">

<img src="icon.png" width="112" alt="Значок приложения PadGuard">

# PadGuard

[한국어](../README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | Русский | [ไทย](README.th.md)

Переключайте ограничение дочерних процессов на **OPPO Pad Mini (OPD2515 · ColorOS 17)** прямо из плитки быстрых настроек  
и проверяйте настройки батареи, уведомлений и автозапуска приложений, чьи уведомления приходят с задержкой.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2028)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Version](https://img.shields.io/badge/version-v1.0.4%20(63)-1F6FEB?style=flat-square)
![License](https://img.shields.io/badge/license-GPL--3.0--only-555555?style=flat-square)

**[⬇ Скачать PadGuard-1.0.4.apk](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk.sha256) · [Релизы](https://github.com/WaraGe/PadGuard/releases/latest)

<sub>Значок PadGuard · ограничение дочерних процессов и проверка уведомлений в одном месте</sub>

</div>

## Возможности

- **Защита · Плитка** — включает и выключает ограничение дочерних процессов (`settings_enable_monitor_phantom_procs`) и переключает его прямо из плитки быстрых настроек. Глобальный переключатель записывается строками `false` (снятие · переключатель разработчика ВКЛ) / `true` (ограничение · переключатель ВЫКЛ), которые разбирает Android `FeatureFlagUtils`.
- **Уведомления · Проверка** — для каждого отслеживаемого приложения читает реальные значения оптимизации батареи и разрешения уведомлений и открывает экраны автозапуска и уведомлений.
- **Service Doctor** — показывает ключевые пункты сразу и собирает команды PC ADB, например проверку скрытой блокировки push от ColorOS (`deepsleep_switch_state`, `cmd package unstop`). Если задано свойство `persist.sys.fflag.override`, честно сообщает об этом.
- **Сравнение доставки уведомлений** — записывает доставку уведомлений до и после настройки энергосбережения как **не измерено · доставлено · задержано · не доставлено** и делится сводкой.
- **Обновления в приложении** — скачивает только официальные APK из GitHub Releases с проверкой SHA-256.

## Требования

| Пункт | Детали |
|---|---|
| Устройство | OPPO Pad Mini (OPD2515 · ColorOS 17) |
| Android | 8.0 (API 28) и новее · targetSdk 35 |
| Доступ | одно разрешение ADB (`WRITE_SECURE_SETTINGS`) · Shizuku (опционально) · временный root (`su`) |
| Версия | v1.0.4 (versionCode 63) · `dev.warage.padguard` |

## Установка и использование

1. Скачайте и установите APK выше.
2. Откройте приложение и один раз предоставьте доступ на вкладке **[Защита · Плитка]**.
   - **ADB (без root, один раз)**: `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - **Shizuku (опционально · без root)**: запустите приложение Shizuku через ADB (беспроводная отладка) и разрешите PadGuard — тогда он меняет и проверяет реальный лимит через `device_config`.
   - **Временный root (Shark-en + KernelSU)**: разрешите запрос `su` для PadGuard в KernelSU.
3. В редактировании быстрых настроек (карандаш) перетащите плитку **PadGuard Ограничение дочерних процессов** куда нужно и переключайте её из панели.
4. На вкладке **[Уведомления · Проверка]** найдите и добавьте приложения, затем кнопками **[Батарея] · [Автозапуск] · [Уведомления]** откройте экраны и разрешите.

## Журнал изменений

Изменения по версиям — на [GitHub Releases](https://github.com/WaraGe/PadGuard/releases) и в [`docs/releases/`](docs/releases/). Предыдущие версии можно скачать на той же странице.

<details>
<summary><b>Настройка разрешений · примечания · состояния плитки</b></summary>

### Способы доступа

| Способ | Подготовка | Что можно изменить | Примечания |
|---|---|---|---|
| **Одно разрешение ADB** | На ПК: `pm grant --user 0 … WRITE_SECURE_SETTINGS` | Глобальный переключатель (`false`/`true`) | проще всего · root не нужен |
| **Shizuku (опционально)** | запустить Shizuku через ADB (беспроводная отладка) | Глобальный переключатель + `device_config max_phantom_processes` + проверка реального значения | без root · Shizuku должен быть запущен при открытии приложения |
| **Временный root `su`** | Shark-en + KernelSU | то же самое | теряется после перезагрузки |
| **Только обычная установка** | нет | ничего (только руководство) | плитка показывает «Нужно разрешение» |

### Меню разработчика для китайской и глобальной ROM

- **Китайская ROM (`OPD2515`)**: в меню разработчика включите **Disable permission monitoring**.
- **Глобальная ROM (`OPD2516` · ColorOS 17)**: в меню разработчика включите **Disable system optimization** — может быть видно только в английском интерфейсе; при включении `persist.sys.permission.enable` меняется с `true` на `false`.
- Если не уверены, приложение показывает оба названия. После выдачи разрешения включённый пункт можно вернуть в исходное состояние (выкл.).

### Два значения, меняющих ограничение дочерних процессов

- **Глобальный переключатель** `settings_enable_monitor_phantom_procs` — значение переключателя **Disable child process restrictions** в меню разработчика. AOSP `FeatureFlagUtils` читает его через `Boolean.parseBoolean()`, поэтому PadGuard пишет строки **`false`** (снятие · переключатель ВКЛ) / **`true`** (ограничение · переключатель ВЫКЛ). Старые целые `0`/`1` оба читались как `false`, и переключатель не двигался (исправлено в v1.0.4).
- **DeviceConfig** `activity_manager max_phantom_processes` — по умолчанию 32. С Shizuku или `su` PadGuard поднимает его до `2147483647` и при возврате ограничения восстанавливает прежнее значение (delete, если было `null`). Успехом считается только изменение, подтверждённое реальным значением `ActivityManager` из `dumpsys activity settings`.
- **Справочное свойство** `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` — PadGuard его не меняет. AOSP `FeatureFlagUtils` читает это свойство, когда значение `Settings.Global` пусто; если оно задано, Service Doctor честно показывает его значение.
- `device_config set_sync_disabled_for_tests` никогда не меняется как побочный эффект переключения — только явной кнопкой синхронизации с вашим подтверждением (и восстанавливается при возврате ограничения, если его включил сам PadGuard).

### Состояния плитки

| Плитка | Значение |
|---|---|
| **Ограничение снято** (активна) | ограничение дочерних процессов выключено (подтверждено реальное значение ActivityManager, либо в режиме только ADB глобальный переключатель `false`) |
| **Мониторинг выкл. · Global** (активна) | только разрешение ADB и глобальный переключатель `false` — реальное значение ActivityManager всё ещё нужно проверить отдельно |
| **Ограничение вкл.** (неактивна) | включено ограничение Android по умолчанию (32 дочерних процесса на приложение) |
| **Нужно проверить** / **Нужно разрешение** (неактивна) | значения ещё нет или нет разрешения/root/Shizuku — нажмите, чтобы переключить или открыть руководство |

### Разрешения (ровно четыре)

| Разрешение | Для чего |
|---|---|
| `INTERNET` | проверка и загрузка обновлений в приложении (только GitHub Releases) |
| `REQUEST_INSTALL_PACKAGES` | открыть системный установщик для скачанного APK обновления |
| `WRITE_SECURE_SETTINGS` | опционально, выдаётся один раз через ADB; меняет ограничение дочерних процессов без root |
| `moe.shizuku.manager.permission.API_V23` | опционально, только если установлено приложение Shizuku: изменение и проверка реального `ActivityManager` `max_phantom_processes` без root |

- Других разрешений нет (`POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, специальные возможности, хранилище отсутствуют).
- Пакет `dev.warage.padguard`, подпись одним фиксированным ключом релиза (обновление в приложении проверяет подпись и SHA-256).
- Автозапуск и блокировку в списке недавних приложение изменить не может — только открывает нужный экран настроек.
- Экраны настроек и надписи плитки могут отличаться на разных устройствах.

</details>

<details>
<summary><b>Решение проблем · FAQ</b></summary>

- **Проверка разрешения**: `adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **Просмотр реального значения `ActivityManager`**: `adb shell "dumpsys activity settings | grep max_phantom_processes"` · вернуть DeviceConfig `adb shell device_config delete activity_manager max_phantom_processes`
- **Переключение напрямую через ADB** (разрешение PadGuard не нужно)

  ```bash
  # Снятие (переключатель разработчика "Disable child process restrictions" ВКЛ)
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false
  # Ограничение (переключатель ВЫКЛ)
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true
  ```

  В режиме ADB меняется только это значение. Проверьте командой `adb shell settings get global settings_enable_monitor_phantom_procs` (`false` = снято, `true` = ограничение), а `max_phantom_processes` в dumpsys — командой `adb shell "dumpsys activity settings | grep max_phantom_processes"` (в Windows можно `| findstr max_phantom_processes`). Целые `0`/`1` в `Boolean.parseBoolean` оба читаются как `false`, поэтому переключатель разработчика не реагирует.
- **Переключатель разработчика и свойство**: переключатель в AOSP пишет свойство `persist.sys.fflag.override.settings_enable_monitor_phantom_procs`, а непустое значение `Settings.Global` имеет приоритет над ним. Если после изменения через PadGuard ручное переключение в меню разработчика не реагирует, проверьте подсказку Service Doctor и `adb shell settings get global settings_enable_monitor_phantom_procs`.
- **Исключить все отслеживаемые приложения из оптимизации батареи через PC ADB**: вставьте и выполните блок **[Скопировать N команд ADB]** под списком [Уведомления · Проверка] (белый список Doze `adb shell dumpsys deviceidle whitelist +<pkg>`).
- **Плитка показывает «Нужно разрешение»**: выполните команду ADB один раз из карточки [Разрешения и команды] на вкладке [Защита · Плитка], подключите Shizuku или разрешите `su` в KernelSU.
- **Плитка открывает приложение**: это происходит только при ошибке записи значения. Проверьте состояние разрешения на вкладке [Защита · Плитка].

</details>

<details>
<summary><b>Разработка · сборка</b></summary>

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), без Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # настольные JVM-тесты
```

- Пакет `dev.warage.padguard` · чистый Java · minSdk 28 · targetSdk 35
- Заметки о релизах: `docs/releases/` · полная история: `CHANGELOG.md`

</details>

## Лицензия

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
