<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | Русский | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[Последний APK](https://github.com/WaraGe/PadGuard/releases/latest) · [История изменений](CHANGELOG.md) · [Заметки к v0.2.7](docs/releases/v0.2.7.md)

Переключайте ограничение дочерних процессов в быстрых настройках и проверяйте причины задержки уведомлений. Добавьте приложения, проверьте настройки батареи и уведомлений. Автозапуск и закрепление в недавних приложениях проверяются вручную. В Service Doctor выберите пункты, требующие внимания, и проверьте команды ADB перед запуском.

**v0.2.7** · заполнение ? в оценке защиты вставленными показаниями PC ADB (`ScoreReading` · `protect_action_paste`: разбирает `Buckets: pkg: 10` · `RUN_ANY_IN_BACKGROUND: allow`, исходный текст и идентификаторы не сохраняются) · история оценки (`ScoreHistory` · `protect_history_trend`: 62 → 87 (+25), 6 записей на приложение, 60 приложений) · кросс-патч виброотклика границы перетаскивания нижней панели (`TabBarMath.crossedBoundary` · `boundaryHapticDue` 45 мс, внутри одной ячейки без вибрации) · черновики числового ввода (`NumberField.Draft` · `restoreDraft`) · сводка, размер и данные ожидающего APK в карточке обновления (`update_notes_summary` · `update_apk_size` · `update_pending_meta` · `summarizeLine` · `formatBytes` · `PendingMeta`) · более строгая проверка URL (`isAllowedCheckUrl` · `isAllowedTagLocation` · `isOfficialLink` · `hasUrlSafeChars` · `hasSafePath`) · сортировка/фильтр оценки защиты и диалог действий по факторам (`ProtectionScore.lowScoreFirst` · `filterLowScore` · `actionPlan` · `protect_badge_desc`: фильтр «ниже 75» · сначала низкая оценка · нажмите значок для шагов батареи/app-op/корзины/уведомлений) · ишью #1 раунд 3 — экспорт/импорт только списка выбранных приложений (`TrackerBackup.exportSelectionJson` · `SelectionPreview` · `classify` · `selected_preview_added`: только пакет и имя, предпросмотр «новые / уже отслеживаются / нет на устройстве») · границы нажатия нижней панели, отмена мультитача, обрезка пилюли и защита от NaN (`TabBarMath.isTapWithin` · `scaleRectInside` · `ACTION_POINTER_UP` · `gestureCancelled`) · проверка URL ассетов при загрузке, пошаговая проверка редиректов и тег из тела 200 только этого репозитория (`isAllowedDownloadUrl` · `openAllowedDownload` · `tagFromLatestPageBody`) · тесты `v027Features` · `v027Audit` · **908 ключа** · 651,236 bytes (651.2 KB · 0.65 MB · SHA-256 `29183b9f1c006ba621a5fe84c71f4dcb2b079b4b4a49f734718a0783873710af`) · 65,878 проверок (`sh tests/run-tests.sh`). Прежние функции сохранены: `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit.

**v0.2.2** · Глубокая проверка сравнения уведомлений и подтверждения завершения Doze: исправлены граница 32 КБ (`MAX_ENCODED_CHARS`), декодирование повреждённого состояния и перевод часов назад; сводка (`AlertCompare.shareSummary`) теперь скрывает и переносы, пробелы Unicode, регистр и ключи с префиксом. В карточке ADB появился блок «скрытые блокировки пушей ColorOS» только для копирования (`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`): оптимизация спящего режима ColorOS (`deepsleep_switch_state`) и `cmd package unstop` для остановленных приложений. Подтверждение завершения теста Doze (`DozeTest`) сохранено. Тесты: `AlertCompareTest` (`v022Audit` · `v022Features`) через `run-tests.sh`.

> На реальном OPD2515 · ColorOS 17 не проверялось. В этой среде сборки не было ни ускоренного эмулятора (KVM), ни подключённого планшета, поэтому живой интерфейс, отображение плитки и реальное переключение через `su`/ADB не проверены.

## Установка и использование

<div align="left">

1. Скачайте `PadGuard-0.2.7.apk` со страницы [Последний релиз](https://github.com/WaraGe/PadGuard/releases/latest) и установите (можно сверить `.sha256`).
2. Откройте приложение → вкладка **[Защита]** и выберите путь:
   - **Разрешение ADB (без root, один раз)**
     ```bash
     adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS
     ```
     Либо при активном временном root (Shark-en v2.6.1 + KernelSU v3.3.1) разрешите запрос `su` для PadGuard в KernelSU.
   - **Переключение напрямую через ADB** (разрешение приложению не нужно)
     ```bash
     # Снять
     adb shell settings put global settings_enable_monitor_phantom_procs 0
     # Включить
     adb shell settings put global settings_enable_monitor_phantom_procs 1
     ```
     > В режиме ADB меняется только это значение. max_phantom_processes=32 в dumpsys может остаться, поэтому проверяйте `adb shell settings get global settings_enable_monitor_phantom_procs` (0 — снято), а dumpsys читайте командой в кавычках `adb shell "dumpsys activity settings | grep max_phantom_processes"` (в Windows подойдёт и `| findstr max_phantom_processes`).
3. **Добавьте плитку**: откройте шторку → редактирование (карандаш) → зажмите плитку **PadGuard: Дочерние процессы** и перетащите вверх. Теперь переключение доступно прямо из шторки.
4. Во вкладке **[Уведомления]** найдите и добавьте приложения, затем кнопками **[Батарея] · [Автозапуск] · [Уведомления]** откройте экраны и разрешите.

</div>

> Временный root теряется после полной перезагрузки. PadGuard использует `su` только когда он доступен; иначе работает путь с разрешением ADB или показывает подсказку.

| Плитка | Значение |
|---|---|
| **Ограничение снято** (активна) | `settings_enable_monitor_phantom_procs = 0` или `max_phantom_processes` без лимита |
| **Ограничение вкл.** (неактивна) | Активно значение Android по умолчанию (32 дочерних процесса на приложение) |
| **Нужны права** (недоступна) | У PadGuard пока нет ни разрешения ADB, ни root |

## Разрешения (ровно три)

| Разрешение | Для чего |
|---|---|
| `INTERNET` | Проверка и загрузка обновлений внутри приложения (только официальные GitHub Releases) |
| `REQUEST_INSTALL_PACKAGES` | Открытие системного установщика для скачанного APK обновления |
| `WRITE_SECURE_SETTINGS` | По желанию, выдаётся один раз через ADB; только для смены `settings_enable_monitor_phantom_procs` без root. Без него работает временный root (`su`) |

<div align="left">

- Других разрешений нет: `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, доступность и хранилище не запрашиваются.
- С учётом видимости пакетов Android 11+ список приложений видит только **запускаемые приложения** и пакеты из `<queries>`: `com.kakao.talk`, `com.sampleapp`, `com.google.android.gm`, `dev.warage.padcts`, `dev.warage.nextstop`, `dev.warage.padlink`, `dev.idroid.panel`, а также кандидаты автозапуска (`com.oplus.battery`, `com.oplus.safecenter`, `com.coloros.safecenter`, `com.oppo.safe`, `com.oneplus.security`, `com.coloros.oppoguardelf`).

</div>

<details>
<summary>Сборка и тесты</summary>

<div align="left">

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), без Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# Настольные JVM-тесты (устройство Android не нужно)
sh tests/run-tests.sh      # ALL TESTS PASSED
```

</div>

<div align="left">

- Пакет `dev.warage.padguard` · `versionName 0.2.7` · `versionCode 37` · minSdk 28 · targetSdk 35 · чистый Java.
- Тесты также покрывают проверку блокировок пушей ColorOS, регрессии аудита и подтверждение завершения Doze из v0.2.2 (`AlertCompareTest` · `v022Features` · `v022Audit`).

</div>

</details>

## Лицензия

GPL-3.0-only. См. [LICENSE](LICENSE) и [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

[Предыдущий README](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.ru.md)

</div>
