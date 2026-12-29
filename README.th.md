<div align="center">

# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | ไทย

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[APK ล่าสุด](https://github.com/WaraGe/PadGuard/releases/latest) · [ประวัติการเปลี่ยนแปลง](CHANGELOG.md) · [บันทึกรีลีส v0.2.8](docs/releases/v0.2.8.md)

เปิดหรือปิดขีดจำกัดโปรเซสลูกจากการตั้งค่าด่วนและตรวจสอบสาเหตุที่การแจ้งเตือนล่าช้า เพิ่มแอปที่ต้องการตรวจสอบ ดูการตั้งค่าแบตเตอรี่และการแจ้งเตือน แล้วตรวจการเริ่มอัตโนมัติและการล็อกแอปล่าสุดด้วยตนเอง ใช้ Service Doctor กรองรายการที่ต้องแก้ไขและตรวจคำสั่ง ADB ก่อนเรียกใช้

**v0.2.8** · ติ๊กรายการทีละแอปในการนำเข้ารายการที่เลือก และติดตามล่วงหน้าได้สำหรับแอปที่ไม่มีในเครื่องนี้ (`TrackerBackup.selectedPackages` · `notify_reserved_chip` · `selected_import_check_caption` · `selected_add_checked_btn`: แอปใหม่ติ๊กไว้ก่อน ส่วนแอปที่ไม่มีในเครื่องติ๊กเพื่อติดตามล่วงหน้า) · ส่งออกและล้างประวัติคะแนนการป้องกัน (`ScoreHistory.exportJson` · `removeApp` · `count` · `appCount` · `protect_history_export_btn` · `protect_history_clear_app` · `protect_history_clear_all` · `REQ_HISTORY_EXPORT`: ล้างทีละแอป/ทั้งหมด ส่งออกเป็น JSON แยก) · แพตช์ข้ามแอป การ์ดอัปเดตย่อ/ขยาย หน้ารีลีส และลายนิ้วมือคีย์ลงนาม (`AppUpdater.notesCollapsible` · `notesFull` · `shortFingerprint` · `releasePageUrl` · `isAllowedReleasePageUrl` · `update_notes_more` · `update_signer_fingerprint`: `612dfbf9…32948c`) · ตรวจสอบ URL ดาวน์โหลดและฮ็อปเข้มงวดขึ้น (`isAllowedDownloadUrl` เฉพาะพาธรีโปนี้ · `hasSafePath` · จำกัด 2,048 ตัวอักษร · ตรวจพาธ `*.githubusercontent.com` ตามจริง · `downloadBytes` · `MAX_REDIRECT_HOPS` 5 ฮ็อป + ทดสอบบล็อกฮ็อปด้วยเซิร์ฟเวอร์ HTTP ปลอมในเครื่อง Location ที่เซ็นแล้วของ GitHub 302 ยาว 947 ตัวอักษรผ่าน) · แก้ไขจากการตรวจสอบ (`ScoreReading.encode` กันค่าจาก null · `ScoreHistory.record` บันทึกเฉพาะแอปที่ติดตาม · ลบแอปที่ติดตามแล้วลบประวัติทันที) · ทดสอบ `v028Features` · `v028Audit` · **931 คีย์** · 659,428 bytes (659.4 KB · 0.66 MB · SHA-256 `b81c2e78697e35c2c15de3fe4a78786e7f25b0aac7ed37f5c840ba0dd56bf0a7`) · 67,444 เช็ก (`sh tests/run-tests.sh`) ฟีเจอร์เดิมคงอยู่: `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit.

**v0.2.2** · ตรวจลึกการเปรียบเทียบการแจ้งเตือนและการยืนยันจบ Doze แก้ขอบเขตค่า 32 KB (`MAX_ENCODED_CHARS`) การถอดสถานะเสีย และเวลาเดินถอยหลัง สรุปแชร์ (`AlertCompare.shareSummary`) ปิดบังการขึ้นบรรทัดใหม่ ช่องว่างยูนิโคด ตัวพิมพ์เล็ก/ใหญ่ และคีย์ลับที่มีคำนำหน้าแล้ว การ์ด ADB มีบล็อก **ตรวจตัวบล็อกการแจ้งเตือนที่ซ่อนใน ColorOS** แบบคัดลอกเท่านั้น (`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`) — การปรับสแตนด์บายของ ColorOS (`deepsleep_switch_state`) และ `cmd package unstop` สำหรับแอปที่ถูกหยุด การยืนยันจบการทดสอบ Doze (`DozeTest`) ยังคงอยู่ ทดสอบ: `AlertCompareTest` (`v022Audit` · `v022Features`) ผ่าน `run-tests.sh`

> ยังไม่ได้ตรวจบน OPD2515 · ColorOS 17 ตัวจริง สภาพแวดล้อมสร้างรอบนี้ไม่มีทั้งอีมูเลเตอร์เร่งความเร็ว (KVM) และแท็บเล็ตที่เชื่อมต่อ จึงยังไม่ได้ตรวจ UI สด การแสดงไทล์ และการสลับ `su`/ADB จริง

## ติดตั้งและใช้งาน

<div align="left">

1. ดาวน์โหลด `PadGuard-0.2.8.apk` จาก [รีลีสล่าสุด](https://github.com/WaraGe/PadGuard/releases/latest) แล้วติดตั้ง (ตรวจ `.sha256` ได้)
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

- แพ็กเกจ `dev.warage.padguard` · `versionName 0.2.8` · `versionCode 38` · minSdk 28 · targetSdk 35 · Java ล้วน
- การทดสอบยังครอบคลุมการตรวจตัวบล็อกการแจ้งเตือนของ ColorOS การทดสอบถดถอยจากการตรวจสอบ และการยืนยันจบ Doze ของ v0.2.2 (`AlertCompareTest` · `v022Features` · `v022Audit`)

</div>

</details>

## สัญญาอนุญาต

GPL-3.0-only ดู [LICENSE](LICENSE) และ [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)

[README ฉบับก่อนหน้า](https://github.com/WaraGe/PadGuard/blob/f8fe63c711b8e159887bb1397a06fc6b6be16084/README.th.md)

</div>
