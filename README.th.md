<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | ไทย

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[APK ล่าสุด](https://github.com/WaraGe/PadGuard/releases/latest) · [ประวัติการเปลี่ยนแปลง](CHANGELOG.md) · [บันทึกรีลีส v0.3.8](docs/releases/v0.3.8.md)

เปิดหรือปิดขีดจำกัดโปรเซสลูกจากการตั้งค่าด่วนและตรวจสอบสาเหตุที่การแจ้งเตือนล่าช้า เพิ่มแอปที่ต้องการตรวจสอบ ดูการตั้งค่าแบตเตอรี่และการแจ้งเตือน แล้วตรวจการเริ่มอัตโนมัติและการล็อกแอปล่าสุดด้วยตนเอง ใช้ Service Doctor กรองรายการที่ต้องแก้ไขและตรวจคำสั่ง ADB ก่อนเรียกใช้

**v0.3.8** · กล่องรายละเอียดแถวดาวน์โหลดที่ล้มเหลว + [ดาวน์โหลดอีกครั้ง] + เวลาที่ใช้จากนาฬิกาโมโนโทนิกเป็น ms (`DownloadHistory.detailMessage` · `detailA11y` · `detailTitle` · `isFailure` · `retryable` · `nextAction` · `elapsedMs` · `update_dl_detail_title_fail` · `update_dl_retry_btn` · `update_dl_next_verify` · `update_dl_next_space`, แถวล้มเหลวแตะ 48 dp, สาเหตุที่ปิดบังโทเคนไม่เกิน 200 ตัวอักษร, JSON `"ms"` รวมรายการสำเร็จและรายงานวินิจฉัย) · TalkBack ประกาศความคืบหน้าแบบสด (`ACCESSIBILITY_LIVE_REGION_POLITE` · `updateAnnounceBucket` · `downloadAnnounceBucket` · `UpdateProgress.announceBucket`, ขั้น 10% / 1 MB, บังคับอ่านเมื่อลองใหม่·ตรวจสอบ·ยกเลิก) · รีเซ็ตแถบลองใหม่เป็น 0% · แพตช์ข้ามแอป (`CANCEL_TOO_LATE` · `cancelOutcome` · `update_download_cancel_late` ข้อความยกเลิกไม่ทัน, ป้องกันเธรดเจ้าของใน `finally` ของเธรดเก่า, `finishedAt` เดียว) · การตรวจสอบเชิงลึก · ชุดทดสอบ `v038Features` · `v038Audit` · `v038ReleaseDocs` · `v038Progress` · `v038Live` · **1127 คีย์** · PadGuard-0.3.8.apk 741,348 bytes (741.35 KB · 0.74 MB · SHA-256 `d3735613d13eea83903b4264ee434d04c0bb1b2a2f804424014f249bffc4b992`) · 84,498 รายการตรวจ (`sh tests/run-tests.sh`) · docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49 · `LIVE_LOCATION_038` คงไว้ v0.3.7: PadGuard-0.3.7.apk · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48.
**v0.3.7** · สรุปการเปลี่ยนแปลงคะแนนต่อแอปในตัวอย่างก่อนรวม — บรรทัด `เดิม 62 → ใหม่ 87 (+25)` (`AppMergePreview.scoreChangeLine` · `lastScore` · `mergedScore` · `deltaText` · `protect_history_import_app_score` · `protect_history_import_app_score_new`, แอปใหม่เป็น `ใหม่ 87 (บันทึกแรก)`) · จำนวนรายการที่ซ่อนอยู่ของประวัติการตรวจที่ยุบ (`hiddenCount` · `hiddenCaption` — `ด้านล่างมีอีก 4 รายการ`, คำอธิบายปุ่ม `update_history_hidden_more` · `update_history_toggle_a11y_hidden`) · แพตช์ข้ามแอป (แถบความคืบหน้าแนวนอนสีเดี่ยว `UpdateProgress.barState` · `BAR_INDETERMINATE` · `BAR_HIDDEN` · `Views.SolidBar` สีเดี่ยว (`UPDATE_BAR_DP = 8`, ไล่สี 0%, ซ่อนเมื่อยกเลิก) · ประวัติดาวน์โหลด 3 รายการ `DownloadHistory` (`update_download_history` · `recordDownloadOutcome` · `DOWNLOAD_HISTORY_LOCK` · `update_dl_history_title` · กล่องยืนยัน [ล้างประวัติ] ของตัวเอง ทำให้มี 20 กล่อง) · บล็อกรายงานวินิจฉัย `DownloadHistory.reportLines` · `Authorization: Bearer ghp_…` ที่ถูกปิดบังซ้ำปรับเป็น `Bearer ***` — PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11) · การตรวจสอบเชิงลึก · ชุดทดสอบ `v037Features` · `v037Audit` · `v037ReleaseDocs` · `v037Progress` · `v037Live` · **1112 คีย์** · PadGuard-0.3.7.apk 737,252 bytes (737.25 KB · 0.74 MB · SHA-256 `36e370200879b84c1a6801957195bcec2f3944205c08375f15146e70fe58ff04`) · 83,257 รายการตรวจ (`sh tests/run-tests.sh`) · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48 · `LIVE_LOCATION_037` คงไว้ v0.3.6: PadGuard-0.3.6.apk · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47
**v0.3.6** · ประวัติการตรวจแบบยุบ/ขยาย — เมื่อมีรายการที่มองเห็น 3 รายการขึ้นไปแสดงเฉพาะรายการล่าสุดพร้อม [แสดงทั้งหมด]/[ยุบ] (`UpdateHistory.collapsible` · `visibleRecords` · `toggleLabel` · `toggleA11y`, สถานะ `open.update_history` · `AccordionPrefs` รายการที่อนุญาตและการล้างคีย์กำพร้า, หน้าไม่มีประวัติยังคงตัวกรองที่เลือกไว้) · ตัวอย่างการรวมแยกตามแอปก่อนโหลด (`previewMerge` · `AppMergePreview` · `protect_history_import_app_row` เดิม N + ใหม่ K → M, แอปที่ไม่อยู่ในรายการติดตามยกเลิก CheckBox แล้วตัดออกด้วย `mergeExcluding`) · แพตช์ข้ามแอป (`UpdateProgress` ฐานสิบ กำลังดาวน์โหลด 45% · 630 KB / 1.39 MB · `shouldNotifyProgress` ขั้น 64 KB / 1% `PROGRESS_MIN_STEP_BYTES` · สแนปช็อต `DownloadProgress` แบบไม่เปลี่ยน `updateProgressLine` · ยกเลิกมาก่อน `update_download_progress`/`update_download_retry_prefix` · `AUTH_HEADER` `{1,}` · `isSymlink` fail-closed — PadCTS v1.3.13 · NextStop v0.1.32 · PadFont v1.3.10) · คำสั่งผู้ใช้ทันที (แตะทั้งแถวหัวข้อ accordion `chevron.setClickable(false)` · `arrow.setClickable(false)`, เปลี่ยนเครื่องหมายคำถามเป็น ⓘ กลม `op_ic_help` = `op_ic_info` เวกเตอร์ข้อมูล) · การตรวจเชิงลึก · tests `v036Features` · `v036Audit` · `v036ReleaseDocs` · `v036Progress` · **1094 คีย์** · PadGuard-0.3.6.apk 729,060 bytes (729.06 KB · 0.73 MB · SHA-256 `872a45c2170e02d0169ad93dea348cc0575d4365f397f511455306ed6e2adf0c`) · 81,756checks (`sh tests/run-tests.sh`) · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47 · `LIVE_LOCATION_036`. v0.3.5 유지: PadGuard-0.3.5.apk · docs/releases/v0.3.5.md · versionName 0.3.5 · versionCode 46. **v0.3.5** · กล่องรายละเอียดบรรทัดที่ตรวจล้มเหลว — เฉพาะบรรทัดที่ล้มเหลวเปลี่ยนเป็นแถวแตะสูง 48dp (`Views.detailRow` · TalkBack `detailA11y` "แตะเพื่อดูสาเหตุข้อผิดพลาดทั้งหมด") แตะแล้วเปิดกล่องกระจกทึบแสดงสาเหตุเต็มที่ปิดโทเคนแล้ว (ไม่เกิน 400 ตัวอักษร `MAX_DETAIL_CHARS` · `sanitizeDetail`) เวลา ms การจำแนก (`detailTitle` · `update_detail_title_fail`) และขั้นตอนถัดไป (`detailMessage`) ในหน้าเดียวพร้อม [คัดลอก] (กล่องที่ 19 ไม่มีสิทธิ์หรือรีซีเวอร์ใหม่) · แพตช์ข้ามแอป (ดาวน์โหลดลองใหม่ ข้อความ `다시 시도 1/2` `update_download_retry` + `[다운로드 취소]` `update_download_cancel_btn` — `Thread.interrupt()` ลบเฉพาะไฟล์ `.part` ปกติ เคลียร์ `Thread.interrupted()` ใน `finally` ของเธรดทำงาน จดจำการยกเลิกที่มาก่อนเธรดเริ่ม ข้อความยกเลิก `update_download_canceled` · ข้อความพื้นที่ไม่พอ `update_download_space` · `RetryListener` · `onRetry` · `isInterruptError` · `UpdateHistory.maskTokens` ปิดบังโทเคนแบบทำซ้ำได้ (ทำความสะอาด→ปิดบัง→ตัด, `MAX_RAW_CHARS = 8192`) · ป้ายงบเวลาหมดเวลา `update_reason_timeout_budget` · `[진단 공유]` หัวเรื่อง `update_diag_subject` (PadGuard v0.3.5 การวินิจฉัย) · บรรทัดหัว `update_diag_header` · แม่แบบ `update_filter_state` (`diagShareSubject` · `diagShareBody`) · ข้อความสำรองเมื่อไม่มีแอปให้แชร์ "ไม่มีแอปให้แชร์ จึงคัดลอกแล้ว" `share_no_app_copied` — PadCTS v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29 · PadFont v1.3.9) · ตรวจเชิงลึก (ปิดการรั่วโทเคน · ขีดจำกัด 8,192 ตัวอักษร · ธง interrupt ปนเปื้อนเธรดทำงาน · การยกเลิกก่อนเริ่มหาย) · ทดสอบ `v035Features` · `v035Audit` · `v035ReleaseDocs` · `v035Live` · **1076 คีย์** · 720,868 bytes (720.87 KB · 0.72 MB · SHA-256 `a4593b1f7f37014b1969f16b7c801e02b838a296a0a78e28b49e288614883835`) · 79,486 รายการ (`sh tests/run-tests.sh`). คงไว้ v0.3.4 (PadGuard-0.3.4.apk · docs/releases/v0.3.4.md · versionName 0.3.4 · versionCode 45): เวลาที่ใช้ตรวจสอบ (ms) — วัดด้วยนาฬิกาโมโนโทนิก (`UpdateHistory.elapsedSince` · `elapsedText` · `update_hist_elapsed`, `UpdateHistory.MAX_ELAPSED_MS = 60000`) แสดงเป็น `성공 · 12-29 17:40 · 1,200 ms` (รับเฉพาะจำนวนเต็ม JSON ปฏิเสธ `1.9`) + บรรทัด `확인 요약:` (`historySummary` · `update_diag_summary`) และเวลา ms ของแต่ละรายการใน `[진단 복사]`/`[진단 공유]` · แพตช์ข้ามแอป (ลองดาวน์โหลดใหม่สูงสุด 3 ครั้ง `DOWNLOAD_MAX_TRIES = 3` · `downloadRetryPauseMs` 800/1,600 ms · `DOWNLOAD_TOTAL_MS = 180_000` งบ 3 นาที · ล้าง `.part` อย่างปลอดภัย (เฉพาะไฟล์ปกติ) · `isSpaceFailure` หยุดทันทีเมื่อ ENOSPC · ลองใหม่เมื่อ `short read` · ปฏิเสธ `Content-Length` เกิน 64 MB ล่วงหน้า · `isRetryableDownloadError` · `openFollowingRedirects` แก้การรั่วซ็อกเก็ต · `UpdateCheck` ป้องกันการล้นของการลบเวลา · `expired` แม่นยำระดับนาโนวินาที — PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28) · ตรวจเชิงลึก (ล้าง `.part` หลัง Error/OOM · ลบเฉพาะไฟล์ปกติ · ขอบเขต ms แบบจำนวนเต็ม JSON) · ทดสอบ `v034Features` · `v034Audit` · `v034ReleaseDocs` · **1049 คีย์** · 712,676 bytes (712.68 KB · 0.71 MB · SHA-256 `50c0e7f95bf02118528b73474250b1c59ca319d9e52101f822b190850fbbef68`) · 77,186 รายการตรวจสอบ (`sh tests/run-tests.sh`) คงไว้ v0.3.3 (PadGuard-0.3.3.apk · docs/releases/v0.3.3.md · versionName 0.3.3 · versionCode 44): ประวัติการตรวจสอบเก็บได้ถึง 5 รายการ (`UpdateHistory.MAX_RECORDS = 5`) + ป้ายจำนวนบนปุ่มตัวกรอง (`UpdateHistory.count` · `chipLabel` — รวม 5 · ผ่าน 3 · พลาด 2 และ TalkBack อ่านจำนวน) + บรรทัดอัตราความสำเร็จล่าสุด (`UpdateHistory.summaryLine` · `update_hist_summary` — ล่าสุด 5 รายการ สำเร็จ 3 (60%)) · แพตช์ข้ามแอป (งบเวลาตรวจสอบ 16 วินาที `UpdateCheck` · `TOTAL_MS = 16000` · งบที่เหลือต่อ hop · กัน `hopTimeout` ล้น · `reconcileSha` ปฏิเสธเมื่อไม่ตรงกัน · สแกนบรรทัดถัดไปของ `.sha256` แบบเข้มงวด · ขอบคำของ `httpStatus` · จัดประเภท HTTP ก่อน · `isHostOnlyOffline` — SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29) · ตรวจลึก (ทิ้ง pref ประวัติที่ยาวเกินเมื่ออ่านใหม่ · บันทึกการตรวจที่ถูกปฏิเสธลงประวัติ) · เทสต์ `v033Features` · `v033Audit` · `v033ReleaseDocs` · **1042 คีย์** · 704,484 bytes (704.48 KB · 0.70 MB · SHA-256 `a7fc41a1cf5ec0c497a3a64a99cbca8b0e9dc9a0776181536f0b784dac9aa365`) · 76,359 รายการตรวจสอบ (`sh tests/run-tests.sh`). v0.3.2 유지: PadGuard-0.3.2.apk (700,388 bytes · SHA-256 5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23 · 75,544 · 1036) · docs/releases/v0.3.2.md · versionName 0.3.2 · versionCode 43 · ปุ่มตัวกรองประวัติการตรวจสอบ `ทั้งหมด · ผ่าน · พลาด` (`update_hist_filter_all` · `update_hist_filter_success` · `update_hist_filter_failure` · `update_hist_empty_failure` · `UpdateHistory.filter` — ซ่อนเมื่อไม่มีรายการ รีเซ็ตเป็นทั้งหมดเมื่อล้าง คงอยู่เมื่อหมุนจอ) + คำแนะนำขั้นตอนถัดไปตามสาเหตุที่ล้มเหลว (`update_next_offline` · `update_next_http_403` · `update_next_timeout`) + ปุ่ม [ตรวจสอบอีกครั้ง] แตะเดียว (`update_hist_retry_btn` · `update_hist_retry_a11y`) · แพตช์ข้ามแอป (`sha256Digest` เข้มงวด · `MAX_JSON_DEPTH = 64` · การ์ดเขียน prefs `startCheck` กัน `RuntimeException` · กฎแท็ก `canonicalReleaseTag` · `UPDATE_CHECK.complete()` v<เวอร์ชัน>) · ตรวจเชิงลึก (ไม่แสดง "เป็นเวอร์ชันล่าสุด" ค้างหลังล้มเหลว ทิ้งประวัติที่ใหญ่เกิน แท็กที่เสียหายถูกละเว้น) · เทสต์ `v032Features` · `v032Audit` · `v032ReleaseDocs` · **1036 คีย์** · 700,388 bytes (700.39 KB · 0.70 MB · SHA-256 `5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23`) · 75,544 รายการ (`sh tests/run-tests.sh`). v0.3.1 คงอยู่: PadGuard-0.3.1.apk (696,292 bytes · SHA-256 d16197b405ae7c7bf618927413fef778fc539d1935599bbd8a94763661764fa4 · 73,938 รายการ · 1016 คีย์) · docs/releases/v0.3.1.md · versionName 0.3.1 · versionCode 42 · `v031Features` · `v031Audit` · `v031ReleaseDocs` · `UpdateHistory` · `update_history_title` · `update_history_clear_btn` · `update_diag_copy_btn` · `update_diag_share_btn` · `update_reason_http_403` · `protect_history_range` · `maxScore` · `minScore` · `update_check_history` · `MAX_AT_MS` · `getAll()` · `recordUpdateCheckOutcome`. v0.3.0 คงอยู่: PadGuard-0.3.0.apk (684,004 bytes · SHA-256 e8cddef2772036f47eea6a8f3a51d9870a7befd9b5e41dfc1719a7aefa694d1a · 71,584 รายการ · 986 คีย์) · docs/releases/v0.3.0.md · versionName 0.3.0 · versionCode 41 · `v030Features` · `v030Audit` · `ScoreHistory.withinDays` · `notify_trend_caption` · `notify_trend_7` · `ScoreSparklineView` · `HEIGHT_DP = 24` · `update_install_summary` · `update_signer_match` · `update_sha_ok_caption` · `update_sha_apk` · `update_notes_version` · `releaseDownloadPath` · `isAllowedReleasesApiPath` · `shortSha`. v0.2.9: `ScoreHistory.importJson` · `ScoreHistory.merge` · `protect_history_import_btn` · `REQ_HISTORY_IMPORT` · `ScoreTrend` · `ScoreTrendView` · `protect_history_graph_desc` · `notify_reserved_installed_line` · `newlyInstalledReserved` · `DOWNLOAD_URL_MAX` · `v029Features` · `v029Audit` · 952. ฟีเจอร์เดิมคงอยู่: `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit · TrackerBackup.selectedPackages · notify_reserved_chip · ScoreHistory.exportJson · removeApp · protect_history_clear_app · notesCollapsible · notesFull · shortFingerprint · releasePageUrl · update_signer_fingerprint · downloadBytes · MAX_REDIRECT_HOPS · isAllowedReleasePageUrl · v028Features · v028Audit · 931.

**v0.2.2** · ตรวจลึกการเปรียบเทียบการแจ้งเตือนและการยืนยันจบ Doze แก้ขอบเขตค่า 32 KB (`MAX_ENCODED_CHARS`) การถอดสถานะเสีย และเวลาเดินถอยหลัง สรุปแชร์ (`AlertCompare.shareSummary`) ปิดบังการขึ้นบรรทัดใหม่ ช่องว่างยูนิโคด ตัวพิมพ์เล็ก/ใหญ่ และคีย์ลับที่มีคำนำหน้าแล้ว การ์ด ADB มีบล็อก **ตรวจตัวบล็อกการแจ้งเตือนที่ซ่อนใน ColorOS** แบบคัดลอกเท่านั้น (`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`) — การปรับสแตนด์บายของ ColorOS (`deepsleep_switch_state`) และ `cmd package unstop` สำหรับแอปที่ถูกหยุด การยืนยันจบการทดสอบ Doze (`DozeTest`) ยังคงอยู่ ทดสอบ: `AlertCompareTest` (`v022Audit` · `v022Features`) ผ่าน `run-tests.sh`

> ยังไม่ได้ตรวจบน OPD2515 · ColorOS 17 ตัวจริง สภาพแวดล้อมสร้างรอบนี้ไม่มีทั้งอีมูเลเตอร์เร่งความเร็ว (KVM) และแท็บเล็ตที่เชื่อมต่อ จึงยังไม่ได้ตรวจ UI สด การแสดงไทล์ และการสลับ `su`/ADB จริง

## ติดตั้งและใช้งาน

<div align="left">

1. ดาวน์โหลด `PadGuard-0.3.5.apk` จาก [รีลีสล่าสุด](https://github.com/WaraGe/PadGuard/releases/latest) แล้วติดตั้ง (ตรวจ `.sha256` ได้)
2. เปิดแอป → แท็บ **[การ์ด · ไทล์]** แล้วเลือกวิธีใดวิธีหนึ่ง:
   - **สิทธิ์ ADB (ไม่ต้อง root ครั้งเดียว)**
     ```bash
     adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS
     ```
     หรือถ้าเปิด root ชั่วคราว (Shark-en v2.6.1 + KernelSU v3.3.1) อยู่ ให้อนุญาตคำขอ `su` ของ PadGuard ใน KernelSU
   - **สลับโดยตรงด้วย ADB** (ไม่ต้องให้สิทธิ์แอป)
     ```bash
     # ปลด
     adb shell settings put global settings_enable_monitor_phantom_procs 0
     # จำกัด
     adb shell settings put global settings_enable_monitor_phantom_procs 1
     ```
     > โหมด ADB เปลี่ยนเฉพาะค่านี้ ค่า max_phantom_processes=32 ใน dumpsys อาจยังเหมือนเดิม จึงให้ตรวจด้วย `adb shell settings get global settings_enable_monitor_phantom_procs` (0=ปลดแล้ว) และอ่าน dumpsys ด้วย `adb shell "dumpsys activity settings | grep max_phantom_processes"` ที่ครอบเครื่องหมายคำพูด (Windows ใช้ `| findstr max_phantom_processes` ก็ได้)
3. **เพิ่มไทล์การตั้งค่าด่วน**: ปัดแผงการแจ้งเตือนลง → แก้ไข (ดินสอ) → กดค้างไทล์ **PadGuard จำกัดโปรเซสลูก** แล้วลากขึ้นด้านบน ตอนนี้สลับได้จากแผงโดยตรง
4. ใน **[แจ้งเตือน]** ค้นหาและเพิ่มแอป แล้วใช้ปุ่ม **[ตั้งค่าแบตเตอรี่] · [เริ่มอัตโนมัติ] · [ตั้งค่าการแจ้งเตือน]** เปิดหน้าและอนุญาต

</div>

> root ชั่วคราวจะหลุดเมื่อรีบูตเต็ม PadGuard ใช้ `su` เฉพาะเมื่อมีเท่านั้น ถ้าไม่มีจะใช้สิทธิ์ ADB หรือแสดงคำแนะนำ

| ข้อความบนไทล์ | ความหมาย |
|---|---|
| **ปลดการจำกัดแล้ว** (ทำงาน) | `settings_enable_monitor_phantom_procs = 0` หรือ `max_phantom_processes` ไม่จำกัด |
| **เปิดการจำกัดอยู่** (ไม่ทำงาน) | ค่าเริ่มต้น Android (จำกัด 32 โปรเซสลูกต่อแอป) ทำงานอยู่ |
| **ต้องมีสิทธิ์** (ใช้ไม่ได้) | PadGuard ยังไม่มีสิทธิ์ ADB หรือ Root |

## สิทธิ์ (มี 3 รายการ)

| สิทธิ์ | ใช้ทำอะไร |
|---|---|
| `INTERNET` | ตรวจและดาวน์โหลดอัปเดตในแอป (เฉพาะ GitHub Releases ทางการ) |
| `REQUEST_INSTALL_PACKAGES` | เปิดหน้าติดตั้งระบบสำหรับ APK อัปเดตที่ดาวน์โหลด |
| `WRITE_SECURE_SETTINGS` | อนุญาตครั้งเดียวทาง ADB (ไม่บังคับ) ใช้เฉพาะเปลี่ยน `settings_enable_monitor_phantom_procs` โดยไม่ต้อง root ถ้าไม่อนุญาตก็ใช้ root ชั่วคราว (`su`) ได้ |

<div align="left">

- ไม่มีสิทธิ์อื่น: ไม่มี `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, การช่วยการเข้าถึง หรือพื้นที่เก็บข้อมูล
- ตามการมองเห็นแพ็กเกจ Android 11+ รายการแอปเห็นเฉพาะ**แอปที่มีไอคอนใน Launcher** และแพ็กเกจใน `<queries>`: `com.kakao.talk`, `com.sampleapp`, `com.google.android.gm`, `dev.warage.padcts`, `dev.warage.nextstop`, `dev.warage.padlink`, `dev.idroid.panel` และแพ็กเกจตัวเลือกเริ่มอัตโนมัติ (`com.oplus.battery`, `com.oplus.safecenter`, `com.coloros.safecenter`, `com.oppo.safe`, `com.oneplus.security`, `com.coloros.oppoguardelf`)

</div>

<details>
<summary>การสร้างและทดสอบ</summary>

<div align="left">

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0) ไม่ใช้ Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# ทดสอบ JVM บนเดสก์ท็อป (ไม่ต้องใช้อุปกรณ์ Android)
sh tests/run-tests.sh      # ALL TESTS PASSED
```

</div>

<div align="left">

- แพ็กเกจ `dev.warage.padguard` · `versionName 0.3.8` · `versionCode 49` · minSdk 28 · targetSdk 35 · Java ล้วน
- การทดสอบยังครอบคลุมการตรวจตัวบล็อกการแจ้งเตือนของ ColorOS การทดสอบถดถอยจากการตรวจสอบ และการยืนยันจบ Doze ของ v0.2.2 (`AlertCompareTest` · `v022Features` · `v022Audit`)

</div>

</details>

## สัญญาอนุญาต

GPL-3.0-only ดู [LICENSE](LICENSE) และ [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)

[README ฉบับก่อนหน้า](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.th.md)

</div>
