<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | Русский | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[Последний APK](https://github.com/WaraGe/PadGuard/releases/latest) · [История изменений](CHANGELOG.md) · [Заметки к v0.2.10](docs/releases/v0.2.10.md)

Переключайте ограничение дочерних процессов в быстрых настройках и проверяйте причины задержки уведомлений. Добавьте приложения, проверьте настройки батареи и уведомлений. Автозапуск и закрепление в недавних приложениях проверяются вручную. В Service Doctor выберите пункты, требующие внимания, и проверьте команды ADB перед запуском.

**v0.2.10** · ускорение чтения истории (карточка проверки уведомлений декодирует историю через `ScoreHistory.decode` один раз за render в `scoreHistoryIndex`, а строки ищутся через `ScoreHistory.entriesOf`, без повторного декодирования 6 000 символов на строку) · подтверждение перед слиянием истории оценки (`protect_history_import_confirm_body` · `keptNew`: перед слиянием показывает «приложения · записи · новые · дубликаты», сообщает об отброшенных лимитами и пропущенных записях, сохраняет только после [Объединить](`protect_history_import_confirm_ok`)) · кросс-патч (`AppUpdater.isValidAssetSize` · `cleanAssetSize` отклоняют 0 · отрицательные · огромные размеры ассетов, `copyToClipboard` заранее отклоняет null/пустую строку + `copyWithToast` выбирает тост по результату, `pruneStaleUpdatePrefs` очищает `update_notes_open` · `update_sha_open`, карточка обновления: [Открыть страницу релиза] отдельной строкой + `update_copy_url_btn` · `update_share_btn` во второй строке) · исправления глубокого аудита (отклонение мусора или второго объекта после JSON истории, сохранение SAF-данных и результата импорта при повороте, импорт, полностью отброшенный лимитами, считается «новых 0») · тесты `v0210Features` · `v0210Audit` · **966 ключей** · 675,812 bytes (675.8 KB · 0.68 MB · SHA-256 `e34466423e909aece22e31d70cc2c239366718075951e8b21992a7543ddfcad0`) · 70,108 проверок (`sh tests/run-tests.sh`). v0.2.9 сохранено: `ScoreHistory.importJson` · `ScoreHistory.merge` · `protect_history_import_btn` · `REQ_HISTORY_IMPORT` · `ScoreTrend` · `ScoreTrendView` · `protect_history_graph_desc` · `notify_reserved_installed_line` · `newlyInstalledReserved` · `DOWNLOAD_URL_MAX` · `v029Features` · `v029Audit` · 952. Прежние функции сохранены: `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit · TrackerBackup.selectedPackages · notify_reserved_chip · ScoreHistory.exportJson · removeApp · protect_history_clear_app · notesCollapsible · notesFull · shortFingerprint · releasePageUrl · update_signer_fingerprint · downloadBytes · MAX_REDIRECT_HOPS · isAllowedReleasePageUrl · v028Features · v028Audit · 931.

**v0.2.2** · Глубокая проверка сравнения уведомлений и подтверждения завершения Doze: исправлены граница 32 КБ (`MAX_ENCODED_CHARS`), декодирование повреждённого состояния и перевод часов назад; сводка (`AlertCompare.shareSummary`) теперь скрывает и переносы, пробелы Unicode, регистр и ключи с префиксом. В карточке ADB появился блок «скрытые блокировки пушей ColorOS» только для копирования (`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`): оптимизация спящего режима ColorOS (`deepsleep_switch_state`) и `cmd package unstop` для остановленных приложений. Подтверждение завершения теста Doze (`DozeTest`) сохранено. Тесты: `AlertCompareTest` (`v022Audit` · `v022Features`) через `run-tests.sh`.

> На реальном OPD2515 · ColorOS 17 не проверялось. В этой среде сборки не было ни ускоренного эмулятора (KVM), ни подключённого планшета, поэтому живой интерфейс, отображение плитки и реальное переключение через `su`/ADB не проверены.

## Установка и использование

<div align="left">

1. Скачайте `PadGuard-0.2.10.apk` со страницы [Последний релиз](https://github.com/WaraGe/PadGuard/releases/latest) и установите (можно сверить `.sha256`).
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

- Пакет `dev.warage.padguard` · `versionName 0.2.10` · `versionCode 40` · minSdk 28 · targetSdk 35 · чистый Java.
- Тесты также покрывают проверку блокировок пушей ColorOS, регрессии аудита и подтверждение завершения Doze из v0.2.2 (`AlertCompareTest` · `v022Features` · `v022Audit`).

</div>

</details>

## Лицензия

GPL-3.0-only. См. [LICENSE](LICENSE) и [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

[Предыдущий README](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.ru.md)

</div>
