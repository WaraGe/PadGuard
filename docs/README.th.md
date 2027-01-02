<div align="center">

<img src="icon.png" width="112" alt="ไอคอนแอป PadGuard">

# PadGuard

[한국어](../README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | ไทย

สลับขีดจำกัดโปรเซสลูกบน **OPPO Pad Mini (OPD2515 · ColorOS 17)** ได้จากไทล์การตั้งค่าด่วน  
และตรวจสอบการตั้งค่าแบตเตอรี่ การแจ้งเตือน และการเริ่มอัตโนมัติของแอปที่การแจ้งเตือนมาช้า

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2028)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Version](https://img.shields.io/badge/version-v1.0.4%20(63)-1F6FEB?style=flat-square)
![License](https://img.shields.io/badge/license-GPL--3.0--only-555555?style=flat-square)

**[⬇ ดาวน์โหลด PadGuard-1.0.4.apk](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.4/PadGuard-1.0.4.apk.sha256) · [หน้ารุ่น](https://github.com/WaraGe/PadGuard/releases/latest)

<sub>ไอคอนแอป PadGuard · ขีดจำกัดโปรเซสลูกและการตรวจการแจ้งเตือนในที่เดียว</sub>

</div>

## ฟีเจอร์หลัก

- **การ์ด · ไทล์** — เปิด–ปิดขีดจำกัดโปรเซสลูก (`settings_enable_monitor_phantom_procs`) และสลับได้ทันทีจากไทล์การตั้งค่าด่วน สวิตช์ Global เขียนเป็นสตริง `false` (ปลดลิมิต · สวิตช์ตัวเลือกนักพัฒนาเปิด) / `true` (จำกัด · สวิตช์ปิด) ที่ Android `FeatureFlagUtils` อ่าน
- **การแจ้งเตือน · ตรวจสอบ** — อ่านค่าการยกเว้นแบตเตอรี่และสิทธิ์การแจ้งเตือนจริงของแต่ละแอปที่ติดตาม แล้วเปิดหน้าตั้งค่าการเริ่มอัตโนมัติและการแจ้งเตือน
- **Service Doctor** — ดูรายการสำคัญในพริบตา และคัดลอกคำสั่ง PC ADB เช่น การตรวจการบล็อกพุชซ่อนของ ColorOS (`deepsleep_switch_state`, `cmd package unstop`) หากมีการตั้งค่าพร็อพเพอร์ตี้ `persist.sys.fflag.override` จะแจ้งอย่างตรงไปตรงมา
- **เปรียบเทียบการมาถึงของการแจ้งเตือน** — บันทึกการมาถึงก่อน–หลังตั้งค่าประหยัดพลังงานเป็น **ยังไม่วัด · มาถึง · ล่าช้า · ไม่มาถึง** และแชร์สรุป
- **อัปเดตในแอป** — ดาวน์โหลดเฉพาะ APK ทางการจาก GitHub Releases พร้อมตรวจสอบ SHA-256

## ความต้องการของระบบ

| รายการ | รายละเอียด |
|---|---|
| อุปกรณ์ | OPPO Pad Mini (OPD2515 · ColorOS 17) |
| Android | 8.0 (API 28) ขึ้นไป · targetSdk 35 |
| การเข้าถึง | ให้สิทธิ์ ADB หนึ่งครั้ง (`WRITE_SECURE_SETTINGS`) · Shizuku (ตัวเลือกเสริม) · root ชั่วคราว (`su`) |
| เวอร์ชัน | v1.0.4 (versionCode 63) · `dev.warage.padguard` |

## การติดตั้งและการใช้งาน

1. ดาวน์โหลดและติดตั้ง APK ด้านบน
2. เปิดแอปแล้วอนุญาตครั้งเดียวที่แท็บ **[การ์ด · ไทล์]**
   - **ADB (ไม่ต้อง root ครั้งเดียว)**: บน PC รัน `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - **Shizuku (ตัวเลือกเสริม · ไม่ต้อง root)**: เริ่มแอป Shizuku ผ่าน ADB (การดีบักไร้สาย) แล้วอนุญาต PadGuard ก็จะเปลี่ยนและยืนยันค่าลิมิตจริงผ่าน `device_config`
   - **root ชั่วคราว (Shark-en + KernelSU)**: อนุญาตคำขอ `su` ของ PadGuard ใน KernelSU
3. ในหน้าแก้ไขการตั้งค่าด่วน (ดินสอ) ลากไทล์ **PadGuard ขีดจำกัดโปรเซสลูก** ไปไว้ตำแหน่งที่ต้องการ แล้วสลับจากแผงได้ทันที
4. ที่แท็บ **[การแจ้งเตือน · ตรวจสอบ]** ค้นหาและเพิ่มแอป แล้วกดปุ่ม **[แบตเตอรี่] · [เริ่มอัตโนมัติ] · [การแจ้งเตือน]** เพื่อเปิดแต่ละหน้าและอนุญาต

## บันทึกการเปลี่ยนแปลง

การเปลี่ยนแปลงแต่ละรุ่นดูได้ที่ [GitHub Releases](https://github.com/WaraGe/PadGuard/releases) และ [`docs/releases/`](docs/releases/) รุ่นก่อนหน้าก็ดาวน์โหลดได้จากหน้าเดียวกัน

<details>
<summary><b>การตั้งค่าสิทธิ์ · ข้อควรระวัง · สถานะไทล์</b></summary>

### วิธีเข้าถึงโดยสรุป

| วิธี | การเตรียม | เปลี่ยนอะไรได้ | หมายเหตุ |
|---|---|---|---|
| **ให้สิทธิ์ ADB ครั้งเดียว** | บน PC: `pm grant --user 0 … WRITE_SECURE_SETTINGS` | สวิตช์ Global (`false`/`true`) | ง่ายที่สุด · ไม่ต้อง root |
| **Shizuku (ตัวเลือกเสริม)** | เริ่มแอป Shizuku ผ่าน ADB (การดีบักไร้สาย) | สวิตช์ Global + `device_config max_phantom_processes` + ตรวจยืนยันค่าจริง | ไม่ต้อง root · ต้องให้ Shizuku ทำงานขณะเปิดแอป |
| **root ชั่วคราว `su`** | Shark-en + KernelSU | เหมือนด้านบน | หายเมื่อรีบูต |
| **ติดตั้งตามปกติเท่านั้น** | ไม่มี | ไม่มี (แค่แนะนำ) | ไทล์แสดง "ต้องมีสิทธิ์" |

### เมนูตัวเลือกนักพัฒนาของ ROM จีน · ROM โกลบอล

- **ROM จีน (`OPD2515`)**: ในตัวเลือกนักพัฒนา เปิด **Disable permission monitoring**
- **ROM โกลบอล (`OPD2516` · ColorOS 17)**: ในตัวเลือกนักพัฒนา เปิด **Disable system optimization** — อาจเห็นเฉพาะ UI ภาษาอังกฤษ และเมื่อเปิด `persist.sys.permission.enable` จะเปลี่ยนจาก `true` เป็น `false`
- หากไม่แน่ใจ แอปจะแสดงชื่อเมนูทั้งสอง หลังให้สิทธิ์เสร็จแล้ว กลับเมนูที่เปิดไว้เป็นสถานะเดิม (ปิด) ได้

### สองค่าที่เปลี่ยนขีดจำกัดโปรเซสลูก

- **สวิตช์ Global** `settings_enable_monitor_phantom_procs` — ค่าที่สวิตช์ **ปิดข้อจำกัดโปรเซสลูก** ในตัวเลือกนักพัฒนาอ่าน AOSP `FeatureFlagUtils` อ่านด้วย `Boolean.parseBoolean()` แอปจึงเขียนสตริง **`false`** (ปลดลิมิต · สวิตช์เปิด) / **`true`** (จำกัด · สวิตช์ปิด) จำนวนเต็ม `0`/`1` เดิมทั้งคู่อ่านเป็น `false` สวิตช์จึงไม่ขยับ (แก้ใน v1.0.4)
- **DeviceConfig** `activity_manager max_phantom_processes` — ค่าเริ่มต้น 32 หากมี Shizuku หรือ `su` จะเพิ่มเป็น `2147483647` และเมื่อกลับมาจำกัดจะคืนค่าเดิม (ถ้าเดิมเป็น `null` จะ delete) จะถือว่าสำเร็จเมื่อค่าจริงของ `ActivityManager` ที่อ่านกลับจาก `dumpsys activity settings` ยืนยันแล้วเท่านั้น
- **พร็อพเพอร์ตี้อ้างอิง** `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` — PadGuard ไม่แก้พร็อพเพอร์ตี้นี้ AOSP `FeatureFlagUtils` จะอ่านพร็อพเพอร์ตี้นี้แทนเมื่อค่า `Settings.Global` ว่าง และหากมีการตั้งค่า Service Doctor จะแสดงค่าอย่างตรงไปตรงมา
- `device_config set_sync_disabled_for_tests` ไม่ถูกเปลี่ยนเป็นผลข้างเคียงของการสลับ — เปลี่ยนเฉพาะปุ่มซิงก์ที่ผู้ใช้ยืนยันเท่านั้น (และคืนค่าเมื่อกลับมาจำกัดหาก PadGuard เป็นคนเปิดเอง)

### สถานะไทล์

| ไทล์ | ความหมาย |
|---|---|
| **ปลดลิมิตแล้ว** (ใช้งานอยู่) | ปิดขีดจำกัดโปรเซสลูกแล้ว (ยืนยันค่าจริงของ ActivityManager หรือโหมด ADB อย่างเดียวที่สวิตช์ Global เป็น `false`) |
| **ปิดการเฝ้าดู · Global** (ใช้งานอยู่) | มีแค่สิทธิ์ ADB และสวิตช์ Global เป็น `false` — ค่าจริงของ ActivityManager ยังต้องตรวจแยก |
| **จำกัดเปิดอยู่** (ไม่ใช้งาน) | ขีดจำกัดเริ่มต้นของ Android (32 โปรเซสลูกต่อแอป) เปิดอยู่ |
| **ต้องตรวจสอบ** / **ต้องมีสิทธิ์** (ไม่ใช้งาน) | ยังไม่มีค่าหรือยังไม่มีสิทธิ์/root/Shizuku — แตะเพื่อสลับหรือเปิดคำแนะนำ |

### สิทธิ์ (มีสี่อย่างพอดี)

| สิทธิ์ | ใช้ทำอะไร |
|---|---|
| `INTERNET` | ตรวจและดาวน์โหลดอัปเดตในแอป (เฉพาะ GitHub Releases) |
| `REQUEST_INSTALL_PACKAGES` | เปิดหน้าติดตั้งของระบบสำหรับ APK อัปเดตที่ดาวน์โหลด |
| `WRITE_SECURE_SETTINGS` | (ตัวเลือกเสริม ให้ครั้งเดียวผ่าน ADB) เปลี่ยนขีดจำกัดโปรเซสลูกโดยไม่ต้อง root |
| `moe.shizuku.manager.permission.API_V23` | (ตัวเลือกเสริม) เฉพาะเมื่อติดตั้งแอป Shizuku: เปลี่ยนและยืนยัน `ActivityManager` `max_phantom_processes` จริงโดยไม่ต้อง root |

- ไม่มีสิทธิ์อื่น (`POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, การช่วยการเข้าถึง หรือพื้นที่จัดเก็บไม่มี)
- แพ็กเกจ `dev.warage.padguard` ลงนามด้วยคีย์รีลีสคีย์เดียวที่คงที่ (การอัปเดตในแอปตรวจลายเซ็นและ SHA-256)
- การเริ่มอัตโนมัติและการล็อกแอปล่าสุดแอปเปลี่ยนเองไม่ได้ จึงเปิดหน้าตั้งค่าที่เกี่ยวข้องให้เท่านั้น
- หน้าตั้งค่าและการแสดงผลไทล์อาจต่างกันตามอุปกรณ์

</details>

<details>
<summary><b>การแก้ปัญหา · FAQ</b></summary>

- **ตรวจสิทธิ์**: `adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **ดูค่าจริงของ `ActivityManager`**: `adb shell "dumpsys activity settings | grep max_phantom_processes"` · คืน DeviceConfig `adb shell device_config delete activity_manager max_phantom_processes`
- **สลับโดยตรงผ่าน ADB** (ไม่ต้องมีสิทธิ์ PadGuard)

  ```bash
  # ปลดลิมิต (สวิตช์ตัวเลือกนักพัฒนา "Disable child process restrictions" เปิด)
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false
  # จำกัด (สวิตช์ปิด)
  adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true
  ```

  โหมด ADB เปลี่ยนเฉพาะค่านี้ ตรวจด้วย `adb shell settings get global settings_enable_monitor_phantom_procs` (`false` = ปลดลิมิต, `true` = จำกัด) และดู `max_phantom_processes` ใน dumpsys ด้วย `adb shell "dumpsys activity settings | grep max_phantom_processes"` (Windows ใช้ `| findstr max_phantom_processes`) จำนวนเต็ม `0`/`1` ใน `Boolean.parseBoolean` อ่านเป็น `false` ทั้งคู่ สวิตช์ตัวเลือกนักพัฒนาจึงไม่ตอบสนอง
- **สวิตช์ตัวเลือกนักพัฒนากับพร็อพเพอร์ตี้**: สวิตช์ของ AOSP เขียนพร็อพเพอร์ตี้ `persist.sys.fflag.override.settings_enable_monitor_phantom_procs` และค่า `Settings.Global` ที่ไม่ว่างจะมีลำดับความสำคัญเหนือกว่า หากหลัง PadGuard เปลี่ยนค่าแล้วสลับในตัวเลือกนักพัฒนาด้วยมือไม่ตอบสนอง ให้ตรวจข้อความใน Service Doctor และ `adb shell settings get global settings_enable_monitor_phantom_procs`
- **ยกเว้นการเพิ่มประสิทธิภาพแบตเตอรี่ของทุกแอปที่ติดตามผ่าน PC ADB**: วางและรันบล็อก **[คัดลอกคำสั่ง ADB N รายการ]** ใต้รายการ [การแจ้งเตือน · ตรวจสอบ] (รายการขาว Doze `adb shell dumpsys deviceidle whitelist +<pkg>`)
- **ไทล์แสดง "ต้องมีสิทธิ์"**: รันคำสั่ง ADB หนึ่งครั้งจาก การ์ด [สิทธิ์และคำสั่ง] ในแท็บ [การ์ด · ไทล์] เชื่อมต่อ Shizuku หรืออนุญาต `su` ใน KernelSU
- **ไทล์เปิดแอป**: เปิดแอปเฉพาะเมื่อเขียนค่าไม่สำเร็จ ให้ตรวจสถานะสิทธิ์ในแท็บ [การ์ด · ไทล์]

</details>

<details>
<summary><b>การพัฒนา · บิลด์</b></summary>

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0) ไม่ใช้ Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # ทดสอบ JVM บนเดสก์ท็อป
```

- แพ็กเกจ `dev.warage.padguard` · Java ล้วน · minSdk 28 · targetSdk 35
- บันทึกรุ่น: `docs/releases/` · ประวัติละเอียด: `CHANGELOG.md`

</details>

## สัญญาอนุญาต

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
