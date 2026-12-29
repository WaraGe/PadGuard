<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | Русский | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[Последний APK](https://github.com/WaraGe/PadGuard/releases/latest) · [История изменений](CHANGELOG.md) · [Заметки к v0.3.8](docs/releases/v0.3.8.md)

Переключайте ограничение дочерних процессов в быстрых настройках и проверяйте причины задержки уведомлений. Добавьте приложения, проверьте настройки батареи и уведомлений. Автозапуск и закрепление в недавних приложениях проверяются вручную. В Service Doctor выберите пункты, требующие внимания, и проверьте команды ADB перед запуском.

**v0.3.8** · Окно подробностей неудачной строки истории загрузок + [Скачать снова] + длительность по монотонным часам в мс (`DownloadHistory.detailMessage` · `detailA11y` · `detailTitle` · `isFailure` · `retryable` · `nextAction` · `elapsedMs` · `update_dl_detail_title_fail` · `update_dl_retry_btn` · `update_dl_next_verify` · `update_dl_next_space`, неудачные строки 48 dp, причина без токенов до 200 символов, JSON `"ms"` включая успешные загрузки, блок диагностики) · живой регион прогресса TalkBack (`ACCESSIBILITY_LIVE_REGION_POLITE` · `updateAnnounceBucket` · `downloadAnnounceBucket` · `UpdateProgress.announceBucket`, шаги 10% / 1 MB, принудительное озвучивание повтора · проверки · отмены) · сброс полосы повтора в 0% · кросс-патч (`CANCEL_TOO_LATE` · `cancelOutcome` · `update_download_cancel_late` уведомление о поздней отмене, защита владельца в `finally` старого потока, единая `finishedAt`) · глубокая проверка · тесты `v038Features` · `v038Audit` · `v038ReleaseDocs` · `v038Progress` · `v038Live` · **1127 ключей** · PadGuard-0.3.8.apk 741,348 bytes (741.35 KB · 0.74 MB · SHA-256 `d3735613d13eea83903b4264ee434d04c0bb1b2a2f804424014f249bffc4b992`) · 84,498 проверок (`sh tests/run-tests.sh`) · docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49 · `LIVE_LOCATION_038`. Сохранено v0.3.7: PadGuard-0.3.7.apk · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48.
**v0.3.7** · Сводка изменения балла по приложениям в предпросмотре импорта — строка «Было 62 → стало 87 (+25)» (`AppMergePreview.scoreChangeLine` · `lastScore` · `mergedScore` · `deltaText` · `protect_history_import_app_score` · `protect_history_import_app_score_new`, новое приложение — «Новое 87 (первая запись)») · Скрытые записи в свёрнутой истории проверок (`hiddenCount` · `hiddenCaption` — «Ниже ещё 4», озвучка кнопки `update_history_hidden_more` · `update_history_toggle_a11y_hidden`) · Кросс-патч (одноцветная горизонтальная полоса прогресса `UpdateProgress.barState` · `BAR_INDETERMINATE` · `BAR_HIDDEN` · одноцветная `Views.SolidBar` (`UPDATE_BAR_DP = 8`, 0% градиента, скрывается при отмене) · история загрузок из 3 записей `DownloadHistory` (`update_download_history` · `recordDownloadOutcome` · `DOWNLOAD_HISTORY_LOCK` · `update_dl_history_title` · своя подтверждающая диалоговая кнопка [Очистить историю] — всего 20 диалогов) · блок отчёта диагностики `DownloadHistory.reportLines` · двойное маскирование `Authorization: Bearer ghp_…` нормализовано в `Bearer ***` — PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11) · глубокая проверка · тесты `v037Features` · `v037Audit` · `v037ReleaseDocs` · `v037Progress` · `v037Live` · **1112 ключей** · PadGuard-0.3.7.apk 737,252 bytes (737.25 KB · 0.74 MB · SHA-256 `36e370200879b84c1a6801957195bcec2f3944205c08375f15146e70fe58ff04`) · 83,257 проверок (`sh tests/run-tests.sh`) · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48 · `LIVE_LOCATION_037`. Сохранено v0.3.6: PadGuard-0.3.6.apk · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47.
**v0.3.6** · Сворачиваемая история проверок — при 3 и более видимых записях остаётся только последняя с [Показать все]/[Свернуть] (`UpdateHistory.collapsible` · `visibleRecords` · `toggleLabel` · `toggleA11y`, состояние `open.update_history` · `AccordionPrefs` белый список и очистка осиротевших ключей, фильтр сохраняется на пустом экране) · предпросмотр слияния по приложениям перед импортом (`previewMerge` · `AppMergePreview` · `protect_history_import_app_row` было N + новых K → M, приложения вне списка отслеживания снимаются CheckBox и исключаются через `mergeExcluding`) · кросс-патч (десятичный `UpdateProgress` Загрузка 45% · 630 KB / 1.39 MB · `shouldNotifyProgress` шаг 64 KB / 1% `PROGRESS_MIN_STEP_BYTES` · неизменяемый снимок `DownloadProgress` `updateProgressLine` · отмена в приоритете `update_download_progress`/`update_download_retry_prefix` · `AUTH_HEADER` `{1,}` · `isSymlink` fail-closed — PadCTS v1.3.13 · NextStop v0.1.32 · PadFont v1.3.10) · указание пользователя (касание всей строки заголовка аккордеона `chevron.setClickable(false)` · `arrow.setClickable(false)`, вопросительный знак заменён круглой ⓘ `op_ic_help` = `op_ic_info` векторной иконкой информации) · глубокий аудит · tests `v036Features` · `v036Audit` · `v036ReleaseDocs` · `v036Progress` · **1094 ключей** · PadGuard-0.3.6.apk 729,060 bytes (729.06 KB · 0.73 MB · SHA-256 `872a45c2170e02d0169ad93dea348cc0575d4365f397f511455306ed6e2adf0c`) · 81,756checks (`sh tests/run-tests.sh`) · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47 · `LIVE_LOCATION_036`. v0.3.5 유지: PadGuard-0.3.5.apk · docs/releases/v0.3.5.md · versionName 0.3.5 · versionCode 46. **v0.3.5** · Диалог подробностей неудачной проверки — строки неудачных проверок стали кнопочными строками 48 dp (`Views.detailRow` · TalkBack `detailA11y` «нажмите, чтобы посмотреть причину ошибки») и открывают непрозрачный стеклянный диалог с полной причиной со скрытыми токенами (до 400 символов `MAX_DETAIL_CHARS` · `sanitizeDetail`), временем в ms, классификацией (`detailTitle` · `update_detail_title_fail`) и следующим шагом (`detailMessage`) на одном экране с [Копировать] (19-й диалог, новых разрешений и приёмников нет) · кросс-патч (уведомление о повторе `다시 시도 1/2` `update_download_retry` + `[다운로드 취소]` `update_download_cancel_btn` — `Thread.interrupt()`, удаление только обычного файла `.part`, сброс `Thread.interrupted()` в `finally` рабочего потока, отмена до запуска потока запоминается, уведомление об отмене `update_download_canceled` · уведомление о нехватке места `update_download_space` · `RetryListener` · `onRetry` · `isInterruptError` · `UpdateHistory.maskTokens` идемпотентное маскирование токенов (очистка → маскирование → обрезка, `MAX_RAW_CHARS = 8192`) · метка бюджета тайм-аута `update_reason_timeout_budget` · `[진단 공유]` тема `update_diag_subject` (PadGuard v0.3.5 диагностика) · шапка `update_diag_header` · `update_filter_state` шаблон (`diagShareSubject` · `diagShareBody`) · запасное сообщение «Приложение для отправки не найдено — скопировано» `share_no_app_copied` — PadCTS v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29 · PadFont v1.3.9) · глубокий аудит (утечка токенов закрыта · предел 8 192 символа · загрязнение флага прерывания в исполнителе · потеря отмены до старта) · тесты `v035Features` · `v035Audit` · `v035ReleaseDocs` · `v035Live` · **1076 ключей** · 720,868 bytes (720.87 KB · 0.72 MB · SHA-256 `a4593b1f7f37014b1969f16b7c801e02b838a296a0a78e28b49e288614883835`) · 79,486 проверок (`sh tests/run-tests.sh`). v0.3.4 сохранён (PadGuard-0.3.4.apk · docs/releases/v0.3.4.md · versionName 0.3.4 · versionCode 45): Время проверки в ms — по монотонным часам (`UpdateHistory.elapsedSince` · `elapsedText` · `update_hist_elapsed`, `UpdateHistory.MAX_ELAPSED_MS = 60000`) выводится как `성공 · 12-29 17:40 · 1,200 ms` (принимаются только JSON-целые, `1.9` отклоняется) + строка `확인 요약:` (`historySummary` · `update_diag_summary`) и время каждой записи в `[진단 복사]`/`[진단 공유]` · кросс-патч (повтор загрузки до 3 раз `DOWNLOAD_MAX_TRIES = 3` · `downloadRetryPauseMs` 800/1,600 ms · `DOWNLOAD_TOTAL_MS = 180_000` бюджет 3 минуты · безопасная чистка `.part` (только обычные файлы) · `isSpaceFailure` остановка при ENOSPC · повтор `short read` · предварительный отказ при `Content-Length` свыше 64 MB · `isRetryableDownloadError` · `openFollowingRedirects` без утечки сокетов · `UpdateCheck` защита от переполнения вычитания · `expired` с точностью до наносекунды — PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28) · глубокий аудит (чистка `.part` после Error/OOM · удаление только обычных файлов · границы JSON-целых ms) · тесты `v034Features` · `v034Audit` · `v034ReleaseDocs` · **1049 ключей** · 712,676 bytes (712.68 KB · 0.71 MB · SHA-256 `50c0e7f95bf02118528b73474250b1c59ca319d9e52101f822b190850fbbef68`) · 77,186 проверок (`sh tests/run-tests.sh`). Сохранено v0.3.3 (PadGuard-0.3.3.apk · docs/releases/v0.3.3.md · versionName 0.3.3 · versionCode 44): история проверок хранит до пяти записей (`UpdateHistory.MAX_RECORDS = 5`), счётчики на фильтрах (`UpdateHistory.count` · `chipLabel` — Все 5 · Успех 3 · Сбой 2, TalkBack читает число) и строка недавней доли успеха (`UpdateHistory.summaryLine` · `update_hist_summary` — За последние 5 проверок успешно 3 (60%)) · кросс-патч (16-секундный бюджет проверки `UpdateCheck` · `TOTAL_MS = 16000` · остаток бюджета на каждый переход · защита `hopTimeout` от переполнения · `reconcileSha` отклоняет расхождение · строгий скан последующих строк `.sha256` · граница слова в `httpStatus` · HTTP раньше остальных · `isHostOnlyOffline` — SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29) · аудит (слишком длинный pref истории отбрасывается при перечитывании · отклонённая исполнителем проверка попадает в историю) · тесты `v033Features` · `v033Audit` · `v033ReleaseDocs` · **1042 ключа** · 704,484 bytes (704.48 KB · 0.70 MB · SHA-256 `a7fc41a1cf5ec0c497a3a64a99cbca8b0e9dc9a0776181536f0b784dac9aa365`) · 76,359 проверок (`sh tests/run-tests.sh`). v0.3.2 유지: PadGuard-0.3.2.apk (700,388 bytes · SHA-256 5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23 · 75,544 · 1036) · docs/releases/v0.3.2.md · versionName 0.3.2 · versionCode 43 · фильтры истории проверок `Все · Успех · Сбой` (`update_hist_filter_all` · `update_hist_filter_success` · `update_hist_filter_failure` · `update_hist_empty_failure` · `UpdateHistory.filter` — скрыты без записей, сброс на Все при очистке, сохраняются при повороте) + подсказка следующего шага по причине сбоя (`update_next_offline` · `update_next_http_403` · `update_next_timeout`) + [Проверить снова] в одно касание (`update_hist_retry_btn` · `update_hist_retry_a11y`) · кросс-патч (строгий `sha256Digest`, `MAX_JSON_DEPTH = 64`, защита записи prefs `startCheck` от `RuntimeException`, правило тега `canonicalReleaseTag` · `UPDATE_CHECK.complete()` v<версия>) · глубокая проверка (без устаревшей строки «установлена последняя версия» после сбоя, огромная история отбрасывается, испорченный тег игнорируется) · тесты `v032Features` · `v032Audit` · `v032ReleaseDocs` · **1036 ключей** · 700,388 bytes (700.39 KB · 0.70 MB · SHA-256 `5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23`) · 75,544 проверок (`sh tests/run-tests.sh`). v0.3.1 сохранено: PadGuard-0.3.1.apk (696,292 bytes · SHA-256 d16197b405ae7c7bf618927413fef778fc539d1935599bbd8a94763661764fa4 · 73,938 проверок · 1016 ключей) · docs/releases/v0.3.1.md · versionName 0.3.1 · versionCode 42 · `v031Features` · `v031Audit` · `v031ReleaseDocs` · `UpdateHistory` · `update_history_title` · `update_history_clear_btn` · `update_diag_copy_btn` · `update_diag_share_btn` · `update_reason_http_403` · `protect_history_range` · `maxScore` · `minScore` · `update_check_history` · `MAX_AT_MS` · `getAll()` · `recordUpdateCheckOutcome`. v0.3.0 сохранено: PadGuard-0.3.0.apk (684,004 bytes · SHA-256 e8cddef2772036f47eea6a8f3a51d9870a7befd9b5e41dfc1719a7aefa694d1a · 71,584 проверок · 986 ключей) · docs/releases/v0.3.0.md · versionName 0.3.0 · versionCode 41 · `v030Features` · `v030Audit` · `ScoreHistory.withinDays` · `notify_trend_caption` · `notify_trend_7` · `ScoreSparklineView` · `HEIGHT_DP = 24` · `update_install_summary` · `update_signer_match` · `update_sha_ok_caption` · `update_sha_apk` · `update_notes_version` · `releaseDownloadPath` · `isAllowedReleasesApiPath` · `shortSha`. v0.2.9 сохранено: `ScoreHistory.importJson` · `ScoreHistory.merge` · `protect_history_import_btn` · `REQ_HISTORY_IMPORT` · `ScoreTrend` · `ScoreTrendView` · `protect_history_graph_desc` · `notify_reserved_installed_line` · `newlyInstalledReserved` · `DOWNLOAD_URL_MAX` · `v029Features` · `v029Audit` · 952. Прежние функции сохранены: `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit · TrackerBackup.selectedPackages · notify_reserved_chip · ScoreHistory.exportJson · removeApp · protect_history_clear_app · notesCollapsible · notesFull · shortFingerprint · releasePageUrl · update_signer_fingerprint · downloadBytes · MAX_REDIRECT_HOPS · isAllowedReleasePageUrl · v028Features · v028Audit · 931.

**v0.2.2** · Глубокая проверка сравнения уведомлений и подтверждения завершения Doze: исправлены граница 32 КБ (`MAX_ENCODED_CHARS`), декодирование повреждённого состояния и перевод часов назад; сводка (`AlertCompare.shareSummary`) теперь скрывает и переносы, пробелы Unicode, регистр и ключи с префиксом. В карточке ADB появился блок «скрытые блокировки пушей ColorOS» только для копирования (`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`): оптимизация спящего режима ColorOS (`deepsleep_switch_state`) и `cmd package unstop` для остановленных приложений. Подтверждение завершения теста Doze (`DozeTest`) сохранено. Тесты: `AlertCompareTest` (`v022Audit` · `v022Features`) через `run-tests.sh`.

> На реальном OPD2515 · ColorOS 17 не проверялось. В этой среде сборки не было ни ускоренного эмулятора (KVM), ни подключённого планшета, поэтому живой интерфейс, отображение плитки и реальное переключение через `su`/ADB не проверены.

## Установка и использование

<div align="left">

1. Скачайте `PadGuard-0.3.5.apk` со страницы [Последний релиз](https://github.com/WaraGe/PadGuard/releases/latest) и установите (можно сверить `.sha256`).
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

- Пакет `dev.warage.padguard` · `versionName 0.3.8` · `versionCode 49` · minSdk 28 · targetSdk 35 · чистый Java.
- Тесты также покрывают проверку блокировок пушей ColorOS, регрессии аудита и подтверждение завершения Doze из v0.2.2 (`AlertCompareTest` · `v022Features` · `v022Audit`).

</div>

</details>

## Лицензия

GPL-3.0-only. См. [LICENSE](LICENSE) и [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

[Предыдущий README](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.ru.md)

</div>
