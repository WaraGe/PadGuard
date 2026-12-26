# PadGuard

[한국어](README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | ไทย

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[APK ล่าสุด](https://github.com/WaraGe/PadGuard/releases/latest) · [ประวัติการเปลี่ยนแปลง](CHANGELOG.md) · [บันทึกรีลีส v0.1.2](docs/releases/v0.1.2.md)

> **`v0.1.2` ป้ายตรวจสอบล่าสุด · ปิดคอมเมนต์ HTML5 `--!>` · ป้องกันลิงก์สัญลักษณ์/คำนำหน้า · ตรวจสอบสำรองและวินิจฉัย** — ① การ์ดสถานะ Guard แสดง **`ตรวจสอบล่าสุด · HH:mm`** (`guard_checked_at` บันทึกเมื่ออ่านสถานะได้ผลจริงและคงอยู่หลังหมุนจอ) ② `AppUpdater` ปิดคอมเมนต์ `--!>` ของ HTML5 ด้วย (`COMMENT_END_BANG`) จำกัดการล้างแคชเฉพาะ `.apk`·`.apk.part`·`.apk.idsig` ที่ขึ้นต้น `PadGuard-` และกัน symbolic link (`isSymlink`·`apkFileIntact`·`verifySha256`·`downloadToFile`·`pruneUpdateDownloads`·`UpdateFileProvider`·`InstallCheck.CORRUPT` ใน `beginInstall`) ③ ปฏิเสธสตรีมสำรองที่ค้าง (`BackupFile.STALLED`·`MAX_ZERO_READS` 64) ทน BOM ภายใน JSON ที่เสีย (`TrackerBackup`) ค่าวินิจฉัยคงอยู่บรรทัดเดียว (`Diagnostic.MAX_FIELD_CHARS` 80) และรีเฟรชป้าย/คำบรรยายไทล์เมื่อเปิดแผงใหม่หลัง su สลับ (`PhantomTileService.redrawAfterChange`)

## สิ่งที่เปลี่ยนใน v0.1.2

- **ป้ายตรวจสอบล่าสุดใน Guard (`guard_checked_at`, `lastGuardCheckMs`)**: ใต้ pill สถานะและคำอธิบายในการ์ดสถานะแท็บ [การ์ด · ไทล์] (เหนือป้ายตรวจเร็วและเส้นแบ่ง) แสดง **`ตรวจสอบล่าสุด · 12:34`** บันทึกเวลาเฉพาะเมื่อการอ่านสถานะได้ผลจริง (อ่านครั้งแรก ตรวจสอบอีกครั้ง ตรวจเงียบ อ่านใหม่หลังสลับ/ซิงก์) ถ้าอ่านล้มเหลวจะคงเวลาที่สำเร็จครั้งก่อน แล้วจัดรูปแบบด้วย `CheckStamp.clock` (HH:mm) ทั้ง 6 ภาษา และคงอยู่หลังหมุนจอผ่าน `guardCheckMs` ใน `onSaveInstanceState`
- **`AppUpdater` — ปิดคอมเมนต์ HTML5 `--!>` · จำกัดคำนำหน้า `PadGuard-` · ป้องกัน symbolic link (แก้ใน v0.1.2)**: เพิ่มสถานะ comment end bang ของ HTML5 (`COMMENT_END_BANG`) ใน `skipComment` เพื่อให้ `--!>` ปิดคอมเมนต์เหมือน `-->` และอ่านลิงก์ canonical/สำรองที่ตามมา `pruneUpdateDownloads` ลบเฉพาะ `.apk`·`.apk.part`·`.apk.idsig` ที่ขึ้นต้น `PadGuard-` (คง `notes.part` ไว้) และสำหรับลิงก์จะลบแค่ตัวลิงก์ `apkFileIntact` (ตรวจ ZIP header + EOCD) กับ `pendingState(…, fileIntact, …)` ลบลิงก์หรือ APK รอติดตั้งที่เสีย ส่วน `verifySha256`·`downloadToFile`·`UpdateFileProvider.resolveApk`·`beginInstall` (`InstallCheck.CORRUPT`) ปฏิเสธหรือลบลิงก์ `startUpdate` ตรวจชื่อ asset ของรีลีสด้วย `safeApkName`
- **`BackupFile` · `TrackerBackup` · `Diagnostic` — สตรีมค้าง · BOM ภายใน · วินิจฉัยบรรทัดเดียว (แก้ใน v0.1.2)**: `BackupFile.readBounded` ปฏิเสธสตรีมที่คืนค่า 0 ไบต์ต่อเนื่อง 64 ครั้ง (`MAX_ZERO_READS`) ด้วย `STALLED` (`backup stream stalled`) หยุดลูปไม่จบของคนงานนำเข้า `TrackerBackup` ถือ U+FEFF กลางเอกสารเป็นช่องว่าง JSON จึงกู้คืน `{"\uFEFF"packages":…}` BOM หลังจุลภาค และหน้า element ของอาร์เรย์ได้ (BOM ในชื่อแพ็กเกจยังถูกปฏิเสธ) `Diagnostic.MAX_FIELD_CHARS` (80) ยุบขึ้นบรรทัดใหม่และอักขระควบคุมในค่าเป็นช่องว่าง กันการปลอมบรรทัด `verdict:`/`source:`
- **ไทล์ (`PhantomTileService`) · `RootRunner` — รีเฟรชป้าย/คำบรรยายหลังสลับ · ความสอดคล้องของสถานะ**: ถ้าระหว่าง su สลับที่ช้าแล้วปิดเปิดแผงใหม่จนอินสแตนซ์ใหม่เป็น listening `redrawAfterChange` จะเรียก `PhantomGuard.refreshTile(app)` ให้อินสแตนซ์ปัจจุบันวาดใหม่ ไม่ให้ป้าย/คำบรรยายเก่าค้าง (ทั้งสำเร็จ ข้อผิดพลาด และเส้นทาง ADB ตรง) ความสอดคล้อง `tileState`/`tileSubtitleKey` 3×2 และหมดเวลา SIGKILL การระบายแบบมีขอบเขต และการปิด stdin ของ `RootRunner` ถูกตรึงด้วย `v012Audit`
- **ตรวจสอบ**: `sh tests/run-tests.sh` ALL TESTS PASSED — 17,620 การตรวจสอบ (392 คีย์ข้อความ) บันทึกรีลีส: [docs/releases/v0.1.2.md](docs/releases/v0.1.2.md)

## ทำอะไรได้บ้าง

### 1) การจำกัดโปรเซสลูก — ไทล์การตั้งค่าด่วน + สลับในแตะเดียว

ปลดเพดาน 32 โปรเซสของ Android เฉพาะตอนใช้แอปอย่าง iDroid ที่สร้างโปรเซสลูกหลายร้อยตัว แล้วเปิดกลับตามเดิม — สลับได้จาก**ไทล์การตั้งค่าด่วน**โดยตรง

| ข้อความบนไทล์ | ความหมาย |
|---|---|
| **ปลดการจำกัดแล้ว** (ทำงาน) | `settings_enable_monitor_phantom_procs = 0` หรือ `max_phantom_processes` ไม่จำกัด |
| **เปิดการจำกัดอยู่** (ไม่ทำงาน) | ค่าเริ่มต้น Android (จำกัด 32 โปรเซสลูกต่อแอป) ทำงานอยู่ |
| **ต้องมีสิทธิ์** (ใช้ไม่ได้) | PadGuard ยังไม่มีสิทธิ์ ADB หรือ Root |

- **ค่าที่อ่าน (ตามจริง)**
  - `Settings.Global` `settings_enable_monitor_phantom_procs` — คีย์เดียวกับที่สวิตช์ "ปิดการจำกัดโปรเซสลูก" ในตัวเลือกสำหรับนักพัฒนาของ Android 12L+ เขียน (`0` = ปลด, `1` หรือยังไม่ตั้ง = จำกัด)
  - `DeviceConfig` `activity_manager max_phantom_processes` — ค่าเริ่มต้น AOSP คือ 32, ไม่จำกัดคือ `2147483647` ColorOS จีนบางรุ่นปล่อยคีย์ด้านบนเป็น `null` และใช้เฉพาะค่านี้ การอ่าน/เขียนต้องใช้ shell (ADB) หรือ `su`
  - ถ้าปลดอย่างใดอย่างหนึ่งจะถือว่า "ปลดการจำกัดแล้ว" ค่าที่อ่านไม่ได้จะแสดง "ต้องตรวจสอบ" ไม่เดา
- **วิธีสลับ (3 ชั้น ไม่โกหก)**
  1. **มี `WRITE_SECURE_SETTINGS`** → เขียนผ่าน `Settings.Global.putInt()` แล้ว**อ่านซ้ำเพื่อยืนยัน** ไม่ต้อง root
  2. **ไม่มี แต่มี `su` (root ชั่วคราว)** → รัน `settings put global settings_enable_monitor_phantom_procs <0|1>` และ `device_config put/delete activity_manager max_phantom_processes` โดยหมดเวลา 8 วินาทีต่อคำสั่ง แล้วอ่านซ้ำยืนยัน การปฏิเสธ/หมดเวลา/รันไม่ได้ มีข้อความแยกกัน
  3. **ไม่มีทั้งสองอย่าง** → ไม่เปลี่ยนอะไร แสดง "ต้องมีสิทธิ์ (ADB หรือ Root)" และ**คำสั่ง ADB ให้คัดลอกในแตะเดียว** แตะไทล์จะเปิดคำแนะนำเดียวกันในแอป
- แท็บ **[การ์ด · ไทล์]** แสดงสถานะและสลับแบบเดียวกัน และหลังเปลี่ยนจะเรียก `TileService.requestListeningState()` ให้ไทล์อ่านใหม่ทันที
- `su` รันบนเธรดพื้นหลังเสมอ ไม่บล็อก UI

### 2) "การ์ดแจ้งเตือน" สำหรับ ROM จีน — ตรวจในคลิกเดียว

รวมเฉพาะแอปที่ต้องดูแล (แนะนำอัตโนมัติเมื่อติดตั้งไว้: KakaoTalk `com.kakao.talk`, Baemin `com.sampleapp`, Gmail `com.google.android.gm`, PadCTS `dev.warage.padcts`, NextStop `dev.warage.nextstop`, PadLink `dev.warage.padlink`, แผง iDroid `dev.idroid.panel`) และ**ค้นหาชื่อแอปหรือแพ็กเกจเพื่อเพิ่มแอปที่ติดตั้งแล้วได้ทุกตัว**

| รายการ | สิ่งที่ PadGuard ทำจริง |
|---|---|
| ยกเว้นการเพิ่มประสิทธิภาพแบตเตอรี่ | `PowerManager.isIgnoringBatteryOptimizations(pkg)` — **ค่าจริง** (ยกเว้นแล้ว / ถูกจำกัด) |
| สถานะการแจ้งเตือน | `AppOpsManager.checkOpNoThrow("android:post_notification")` — อนุญาต / บล็อก / **ต้องตรวจสอบ** (เมื่ออ่านไม่ได้) |
| ตั้งค่าแบตเตอรี่ | เปิดรายการ `IGNORE_BATTERY_OPTIMIZATION_SETTINGS` ถ้าไม่ได้ไปที่ข้อมูลแอป |
| เริ่มอัตโนมัติ | ลองหน้าจอภายใน ColorOS/OPlus 10 รายการ เริ่มจากแพ็กเกจใหม่สุด ถ้าไม่เปิดเลยไปที่ข้อมูลแอปพร้อมข้อความแจ้ง |
| ตั้งค่าการแจ้งเตือน | `APP_NOTIFICATION_SETTINGS` (แพ็กเกจ + UID extras) ถ้าไม่ได้ไปที่ข้อมูลแอป |
| ข้อมูลแอป | `APPLICATION_DETAILS_SETTINGS` (`package:` URI) |
| ล็อกในแอปล่าสุด | อ่านไม่ได้ → แสดงเป็น**คำแนะนำให้ตรวจเอง**เท่านั้น |
| หยุดแข็งเร็ว (`com.oplus.athena`) | อ่านอย่างเดียวผ่าน su: `pm list packages -d/-e` → **ทำงานอยู่ / ปิดใช้งานแล้ว / ยังไม่ยืนยัน** (คำสั่งยังคัดลอกเอง) |

- **ไม่แต่งค่าขึ้นเอง** สถานะเริ่มอัตโนมัติและล็อกในแอปล่าสุดของ ColorOS แอปทั่วไปอ่านไม่ได้ จึงแสดงเพียง "ทางลัด / ตรวจด้วยมือ" ส่วนหยุดแข็งเร็วจะแสดงว่าทำงานอยู่หรือปิดใช้งานแล้วเท่าที่อ่านรายการแพ็กเกจผ่าน su ได้
- **สถานะหยุดแข็งเร็ว (อ่านอย่างเดียว)**: การ์ด `COLOROS TIPS` อ่าน `pm list packages -d/-e com.oplus.athena` เฉพาะเมื่อมี su แล้วแสดง **ทำงานอยู่ / ปิดใช้งานแล้ว / ยังไม่ยืนยัน** ไม่เปลี่ยนสถานะเอง คำสั่งปิด/คืนค่ายังเป็นปุ่มคัดลอก
- มีขั้นตอน**ล็อกในแอปล่าสุด (แม่กุญแจ)** และคำสั่งปิด/คืนค่า**หยุดแข็งเร็ว (`com.oplus.athena`)** ให้คัดลอก PadGuard **ไม่รันคำสั่งเหล่านี้เอง**

### 3) โครงแอปเดียวกับ PadFont / PadCTS

- **พื้นหลัง**: สีล้วนนิวทรัลเท่านั้น — สว่าง `#F5F6F8`, มืด `#0E1014` (ไม่มีไล่สีหรือแสงออร์บ)
- **แถบล่าง**: แคปซูล Liquid Glass 3 แท็บ — **การ์ด · ไทล์** / **แจ้งเตือน** / **ตั้งค่า · คู่มือ**
- **สไลเดอร์ความโปร่งใส 2 ตัวแยกกัน**: แถบล่าง (`dock_glass_pct` ค่าเริ่มต้น 35%) และการ์ด (`card_glass_pct` ค่าเริ่มต้น 20%) ที่ 100% จะโปร่งใสจริง **กล่องโต้ตอบ/ป็อปอัปทุกตัวทึบตายตัว (`DIALOG_PERCENT = 0`)** ไม่ขึ้นกับสไลเดอร์
- **ธีม**: อัตโนมัติ (ระบบ) / สว่าง / มืด
- **ไอคอนแอป 5 แบบ** (สลับผ่าน `activity-alias` โลโก้ด้านบนในแอปเปลี่ยนตามทันที):
  1. **คลาสสิกการ์ด** — พื้นเข้ม + ขอบโล่ขาว + สายฟ้าสีน้ำเงิน
  2. **โมโนดาร์ก** — พื้นดำ + โล่ขาว + สวิตช์
  3. **มินิมอลไวต์** — พื้นอ่อน + ขอบโล่เข้ม + สวิตช์สีน้ำเงิน
  4. **ไทล์ด่วน** — พื้นน้ำเงิน + สวิตช์ขาว
  5. **การ์ดแจ้งเตือน** — พื้นอำพัน + กระดิ่งขาว + ตราโล่เล็ก
- **อัปเดตในแอป**: สวิตช์ป็อปอัปตอนเปิด, ตรวจอัตโนมัติทุกวัน, ตรวจด้วยมือ, ตรวจ SHA-256 ของ APK + `.sha256` จาก `WaraGe/PadGuard` GitHub Releases, ถ้า API จำกัด 403 จะถอยไปใช้การเปลี่ยนเส้นทาง 302 ที่ `github.com/…/releases/latest`, ตรวจลายเซ็นและเวอร์ชันก่อนติดตั้ง
- **6 ภาษา**: 한국어 · English · 中文 · 日本語 · Русский · ไทย (ภาษาอื่นใช้ภาษาอังกฤษ)
- **แบ่งส่วนชัดเจน**: แต่ละแท็บรับผิดชอบงานอย่างเดียว ทุกการ์ดมีหัวข้อส่วนของตัวเอง (`PHANTOM PROCESS`, `ONE-TAP`, `ADB / ROOT`, `QUICK SETTINGS`, `NOTIFICATION GUARD`, `ADD APP`, `COLOROS TIPS`, `THEME`, `LIQUID GLASS · DOCK / CARD`, `LANGUAGE`, `APP ICON`, `UPDATE`, `GUIDE`) ปุ่มและแถวมีพื้นที่แตะอย่างน้อย 48dp

## ติดตั้งและใช้งาน

1. ดาวน์โหลด `PadGuard-0.1.2.apk` จาก [รีลีสล่าสุด](https://github.com/WaraGe/PadGuard/releases/latest) แล้วติดตั้ง (ตรวจ `.sha256` ได้)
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
3. **เพิ่มไทล์การตั้งค่าด่วน**: ปัดแผงการแจ้งเตือนลง → แก้ไข (ดินสอ) → กดค้างไทล์ **PadGuard จำกัดโปรเซสลูก** แล้วลากขึ้นด้านบน ตอนนี้สลับได้จากแผงโดยตรง
4. ใน **[แจ้งเตือน]** ค้นหาและเพิ่มแอป แล้วใช้ปุ่ม **[ตั้งค่าแบตเตอรี่] · [เริ่มอัตโนมัติ] · [ตั้งค่าการแจ้งเตือน]** เปิดหน้าและอนุญาต

> root ชั่วคราวจะหลุดเมื่อรีบูตเต็ม PadGuard ใช้ `su` เฉพาะเมื่อมีเท่านั้น ถ้าไม่มีจะใช้สิทธิ์ ADB หรือแสดงคำแนะนำ

## สิทธิ์ (มี 3 รายการ)

| สิทธิ์ | ใช้ทำอะไร |
|---|---|
| `INTERNET` | ตรวจและดาวน์โหลดอัปเดตในแอป (เฉพาะ GitHub Releases ทางการ) |
| `REQUEST_INSTALL_PACKAGES` | เปิดหน้าติดตั้งระบบสำหรับ APK อัปเดตที่ดาวน์โหลด |
| `WRITE_SECURE_SETTINGS` | อนุญาตครั้งเดียวทาง ADB (ไม่บังคับ) ใช้เฉพาะเปลี่ยน `settings_enable_monitor_phantom_procs` โดยไม่ต้อง root ถ้าไม่อนุญาตก็ใช้ root ชั่วคราว (`su`) ได้ |

- ไม่มีสิทธิ์อื่น: ไม่มี `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, การช่วยการเข้าถึง หรือพื้นที่เก็บข้อมูล
- ตามการมองเห็นแพ็กเกจ Android 11+ รายการแอปเห็นเฉพาะ**แอปที่มีไอคอนใน Launcher** และแพ็กเกจใน `<queries>`: `com.kakao.talk`, `com.sampleapp`, `com.google.android.gm`, `dev.warage.padcts`, `dev.warage.nextstop`, `dev.warage.padlink`, `dev.idroid.panel` และแพ็กเกจตัวเลือกเริ่มอัตโนมัติ (`com.oplus.battery`, `com.oplus.safecenter`, `com.coloros.safecenter`, `com.oppo.safe`, `com.oneplus.security`, `com.coloros.oppoguardelf`)

## ข้อจำกัดตามจริง (ยังไม่ได้ตรวจสอบ)

- **ยังไม่ได้ตรวจบน OPD2515 · ColorOS 17 ตัวจริง** สภาพแวดล้อมสร้างรอบนี้ไม่มีทั้งอีมูเลเตอร์เร่งความเร็ว (KVM) และแท็บเล็ตที่เชื่อมต่อ จึงยังไม่ได้ตรวจ UI สด การแสดงไทล์ และการสลับ `su`/ADB จริง
- **การแสดงไทล์** ของ ColorOS 17 (ชื่อ/คำอธิบาย/สถานะ) และการสลับ `su` จากไทล์ยังต้องตรวจบนเครื่องจริง
- **ตัวเลือกหน้าเริ่มอัตโนมัติของ ColorOS** ใช้รูปแบบเดียวกับ PadCTS v1.2 ว่าตัวไหนเปิดได้จริงบน OPD2515 ต้องตรวจบนเครื่อง (ถ้าไม่เปิดจะไปที่ข้อมูลแอป)
- สถานะเริ่มอัตโนมัติและล็อกในแอปล่าสุด **อ่านไม่ได้** (แสดงเพียงทางลัด / ตรวจด้วยมือ) ส่วนหยุดแข็งเร็วอ่านผ่าน `pm list packages` เฉพาะเมื่อมี su
- สถานะการแจ้งเตือนอ่านจาก app-op `post_notification` โหมดที่อ่านไม่ได้จะแสดง "ต้องตรวจสอบ"
- ผลลัพธ์จริงของ `pm list packages -d/-e com.oplus.athena` บน ColorOS 17, การตรวจ su ใหม่ของไทล์เมื่อเปิดแผง (`refreshFromSuIfStale`), ชื่อไอคอนสองบรรทัดที่ 360dp กับ UI ตัวกรอง/สำรองใหม่ และการวนกลับ APK เสียกับ `REQUEST_INSTALL_PACKAGES` ยังต้องตรวจบนเครื่องจริง
- `boot_count` เพิ่มทุกครั้งที่รีบูตบน ColorOS 17 หรือไม่, ผลจริงของ `device_config get_sync_disabled_for_tests` / `is_sync_disabled_for_tests` และการคงอยู่ของ `set_sync_disabled_for_tests persistent`, รูปแบบ `dumpsys activity settings | grep max_phantom_processes` บน ColorOS 17, ตัวหมุน [ตรวจสอบทั้งหมด] และพฤติกรรม `onResume`, เกต `onTileAdded`/แตะสองครั้งของไทล์ และการเลื่อน recreate ตอนสลับธีม ยังต้องตรวจบนอุปกรณ์จริง

- v0.0.5 ยังไม่ได้ตรวจบนเครื่องจริงเช่นกัน: ColorOS 17 จะเก็บรายการ `adb shell dumpsys deviceidle whitelist +<pkg>` หลังรีบูตหรืออัปเดตแอปหรือไม่, การตรวจผลตัดสินของการสลับแบบ ADB/su เมื่อมี DeviceConfig override จริง, การแย่งกันระหว่างตรวจไทล์กับการแตะของ `CACHE_EPOCH`, และเลย์เอาต์บล็อกบัญชีอนุญาต/เหตุผลสำรองโดยละเอียดที่ 360dp
- v0.0.6 ยังไม่ได้ตรวจบนเครื่องจริงเช่นกัน: คำสั่งย้อนกลับ (-) นำรายการออกจากบัญชีอนุญาต Doze ของ ColorOS 17 จริงหรือไม่, ทางสำรอง HTML 200 ขนาดใหญ่ / `readHtmlTag` ทำงานผ่านพร็อกซีจริงหรือไม่, สี non-text 3:1 ใหม่แยกแยะได้บนจอจริงหรือไม่ และปุ่มสลับ/คำอธิบายย้อนกลับตัดบรรทัดอย่างไรที่ 360dp
- v0.0.7 ยังไม่ได้ตรวจบนเครื่องจริงเช่นกัน: การกรองระหว่างพิมพ์ด้วย IME เกาหลี/ญี่ปุ่นและการคงแป้นพิมพ์, การเลื่อนและพิมพ์ในรายการ 200 แอป, การตัดบรรทัดของป้ายที่ 360dp, การแทนที่ `presentDialog` และการล้างใน `onDestroy`, คอลแบ็กไทล์ที่มาถึงช้าหลังปลด และการแข่งกันของ `setRootStateIfEpoch` กับโพรบ root เชิงลบ, การกู้คืนรายการที่คั่นด้วย Unicode (`U+3000`, `、` ฯลฯ) จากคลิปบอร์ด
- v0.0.9 ยังไม่ได้ตรวจบนเครื่องจริงเช่นกัน: หน้าจอเลือกไฟล์ SAF บน ColorOS 17 และชื่อไฟล์ที่เสนอ, การเขียน/อ่าน Uri เอกสารที่เลือก, การหมุน/กลับมาระหว่างเปิดตัวเลือกไฟล์, การตัดบรรทัดของปุ่มไฟล์ใหม่สองปุ่มและคำบรรยาย "ตรวจสอบเมื่อสักครู่" ที่ 360dp, ความรู้สึกของไฟล์ 4 MB
- v0.1.0 ยังไม่ได้ตรวจบนเครื่องจริงเช่นกัน: การ์ดข้อมูล PadGuard ในแท็บตั้งค่า (pill เวอร์ชัน, ชิปสิทธิ์สามรายการที่ตัดบรรทัดที่ 360dp, pill Athena แบบอ่านอย่างเดียว), snack และคำบรรยาย "บันทึกไฟล์สำรองแล้ว · แอปที่ติดตาม N รายการ" หลังส่งออก (คงอยู่หลังสร้างหน้าจอใหม่), การเปลี่ยนสีพื้นหลัง/ข้อความ/ปุ่มของไดอะล็อกที่เปิดอยู่ทันทีเมื่อสลับโหมดสว่าง/มืด และการจัดการคอมเมนต์และเครื่องหมายคำพูดในหน้า HTML รีลีส GitHub จริง
- v0.1.2 ยังไม่ได้ตรวจบนเครื่องจริงเช่นกัน: การแสดงป้ายตรวจสอบล่าสุดใน Guard การคงอยู่หลังหมุนจอ การตัดบรรทัด 360dp ทั้ง 6 ภาษา, `redrawAfterChange` รีเฟรชป้ายของอินสแตนซ์ใหม่หรือไม่เมื่อปิดเปิดแผงระหว่าง su สลับ, สตรีมค้าง ไฟล์ BOM ภายใน และคอมเมนต์ `--!>` บนหน้า GitHub จริง
- v0.1.1 ยังไม่ได้ตรวจบนเครื่องจริงเช่นกัน: ป้ายตรวจเร็วบรรทัดเดียวใน Guard (ปุ่มสองปุ่มเปิดไดอะล็อกสิทธิ์ / ตรวจสอบอีกครั้ง และการตัดบรรทัดที่ 360dp ทั้งหกภาษา), การจัดการคอมเมนต์ว่าง/CDATA/subset ของ DOCTYPE บนหน้า GitHub Release จริง (200 HTML ผ่านพร็อกซี) และการเปิดแอปด้วยไฟล์ตั้งค่าที่มีค่าชนิดผิด

## สร้างและทดสอบ

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0) ไม่ใช้ Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# ทดสอบ JVM บนเดสก์ท็อป (ไม่ต้องใช้อุปกรณ์ Android)
sh tests/run-tests.sh      # ALL TESTS PASSED
```

- แพ็กเกจ `dev.warage.padguard` · `versionName 0.1.2` · `versionCode 12` · minSdk 28 · targetSdk 35 · Java ล้วน
- ชุดทดสอบ: `PhantomProcessTest` (แกะค่า/ตัดสิน/สร้างคำสั่ง/จัดการหมดเวลาและปฏิเสธ/แมปไทล์/โหมดซิงก์/ตราประทับการบูต `boot_count`/คำสั่งตรวจตาม SDK/`partialLiftOnly`/เกตไทล์/แกะ Athena แบบอ่านอย่างเดียว/`cacheFresh`/ตรวจไทล์ใหม่/ข้ามรายการไม่ใช่ตัวเลขใน dumpsys/ผลตัดสินการสลับ/`CACHE_EPOCH`) · `TrackerTest` (CRUD แอปที่ติดตาม/การ serialize/ทางถอยอินเทนต์ ColorOS/ลำดับ `attentionFirst` และการแมปอินเด็กซ์ลบ/กฎต้องตรวจสอบ/`TrackerBackup` สำรอง-กู้คืน JSON (schema/exportedAt, BOM, เหตุผล), `BatteryWhitelist` คำสั่ง ADB แบบชุด) · `LangTest` (ความครบถ้วน 392 คีย์ × 6 ภาษา/พอยต์เพลซโฮลเดอร์ตรงกัน/คีย์ในซอร์สมีจริง) · `UiModelTest` (แท็บ/แยกส่วน/`DIALOG_PERCENT=0`/พื้นหลังกลาง/คอนทราสต์สว่าง-มืด/คอนทราสต์ `dock_glass_pct 0/35/100` และ `card_glass_pct 0/20/100`/ไอคอน 5 แบบสอดคล้อง/พื้นที่แตะ 48dp/กล่องทึบ 5 กล่อง/ลิงก์ README 7 ไฟล์ตรงกัน/งบเลย์เอาต์ 360/800dp/สถานะ `DeferredRecreate`) · `AppUpdaterTest` (403→302/SHA-256/สิทธิ์ 3 อย่างในแมนิเฟสต์/APK เสีย `InstallCheck.CORRUPT`/`upToDateVersion`/ลำดับ pending/HTML ฟอลแบ็ก 200 `tagFromHtml`/ตรวจสอบแท็ก) · `SliderTouchTest` (สถานะการแตะ/แทร็ก 6dp) · `RootRunnerTest` (หมดเวลา `sh` จริง/ไปป์หลาน/ปิด stdin/stderr 20 MB) — รวม **17,620 การตรวจสอบ**
- ลายเซ็น: APK Signature Scheme **v3-only** คีย์เฉพาะ (`/workspace/padguard-keystore`, ไม่เปิดเผย)

## ไฟล์

- `docs/releases/v0.1.2.md` — บันทึกรีลีส (ขนาด, แฮช, ลายนิ้วมือใบรับรอง, การตรวจสอบ)
- `CHANGELOG.md` — ประวัติเวอร์ชัน
- `docs/icon.png` — ตัวอย่างไอคอนเริ่มต้น

## สัญญาอนุญาต

GPL-3.0-only ดู [LICENSE](LICENSE) และ [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
