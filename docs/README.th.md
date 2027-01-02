<div align="center">

# PadGuard

[한국어](../README.md) | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | ไทย

เปิด–ปิด**ขีดจำกัดโปรเซสลูก**บน OPPO Pad Mini (OPD2515 · ColorOS 17) จากไทล์การตั้งค่าด่วน และตรวจการตั้งค่าแบตเตอรี่ การแจ้งเตือน และการเริ่มอัตโนมัติของแอปที่การแจ้งเตือนมาช้า

**[⬇ ดาวน์โหลด PadGuard-1.0.2.apk](https://github.com/WaraGe/PadGuard/releases/download/v1.0.2/PadGuard-1.0.2.apk)** · [SHA-256](https://github.com/WaraGe/PadGuard/releases/download/v1.0.2/PadGuard-1.0.2.apk.sha256) · [หน้า Releases](https://github.com/WaraGe/PadGuard/releases/latest)

</div>

## ฟีเจอร์หลัก

- **การ์ด · ไทล์** — เปิด–ปิดขีดจำกัดโปรเซสลูก (`settings_enable_monitor_phantom_procs`) และสลับได้ทันทีจากไทล์การตั้งค่าด่วน
- **ตรวจการแจ้งเตือน** — อ่านค่าจริงของการปรับแบตเตอรี่และสิทธิ์การแจ้งเตือนของแต่ละแอปที่ติดตาม และเปิดหน้าตั้งค่าการเริ่มอัตโนมัติและการแจ้งเตือน
- **Service Doctor** — ดูรายการตรวจหลักในหน้าเดียว และคัดลอกคำสั่ง ADB บน PC เช่น การตรวจการบล็อกพุชที่ซ่อนอยู่ใน ColorOS (`deepsleep_switch_state`, `cmd package unstop`)
- **เปรียบเทียบการมาถึงของการแจ้งเตือน** — บันทึกว่าการแจ้งเตือนมาถึงจริงหรือไม่ก่อนและหลังเปลี่ยนการตั้งค่าประหยัดพลังงาน เป็น **ยังไม่วัด · มาถึง · ล่าช้า · ไม่มา** และแชร์สรุปได้
- **อัปเดตในแอป** — ดาวน์โหลดเฉพาะ APK ทางการจาก GitHub Releases และตรวจด้วย SHA-256

## ความต้องการของระบบ

| รายการ | รายละเอียด |
|---|---|
| อุปกรณ์ | OPPO Pad Mini (OPD2515 · ColorOS 17) |
| Android | 8.0 (API 28) ขึ้นไป · targetSdk 35 |
| การอนุญาต | อนุญาต ADB ครั้งเดียว หรือ root ชั่วคราว (`su`) อย่างใดอย่างหนึ่ง |
| เวอร์ชัน | v1.0.2 (versionCode 61) · `dev.warage.padguard` |

## การติดตั้งและใช้งาน

1. ดาวน์โหลด APK ด้านบนแล้วติดตั้ง
2. เปิดแอป แล้วอนุญาตสิทธิ์หนึ่งครั้งในแท็บ **[การ์ด · ไทล์]**
   - **ADB (ไม่ต้อง root ครั้งเดียว)**: รันบน PC `adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS`
   - หรือถ้าเปิด root ชั่วคราว (Shark-en + KernelSU) อยู่ ให้อนุญาตคำขอ `su` ของ PadGuard ใน KernelSU
3. ในหน้าจัดการการตั้งค่าด่วน (ดินสอ) ลากไทล์ **PadGuard ขีดจำกัดโปรเซสลูก** ไปยังตำแหน่งที่ต้องการ แล้วสลับได้จากแผงเลย
4. ในแท็บ **[ตรวจการแจ้งเตือน]** ค้นหาและเพิ่มแอป แล้วกด **[ตั้งค่าแบตเตอรี่] · [เริ่มอัตโนมัติ] · [ตั้งค่าการแจ้งเตือน]** เพื่อเปิดแต่ละหน้าและอนุญาต

## ประวัติการเปลี่ยนแปลง

เวอร์ชันก่อนหน้าดาวน์โหลดได้ที่ [GitHub Releases](https://github.com/WaraGe/PadGuard/releases) และประวัติการเปลี่ยนแปลงแต่ละเวอร์ชันก็อยู่ในหน้านั้น

<details>
<summary><b>สิทธิ์ · ข้อควรระวัง · สถานะไทล์</b></summary>

### สถานะไทล์

| ข้อความบนไทล์ | ความหมาย |
|---|---|
| **ยกเลิกขีดจำกัดแล้ว** (ใช้งาน) | ขีดจำกัดโปรเซสลูกถูกปิดอยู่ |
| **เปิดขีดจำกัด** (ไม่ใช้งาน) | ขีดจำกัดเริ่มต้นของ Android (โปรเซสลูก 32 ตัวต่อแอป) เปิดอยู่ |
| **ต้องมีสิทธิ์** (ไม่ใช้งาน) | ยังไม่มีสิทธิ์ ADB หรือ root |

### สิทธิ์ (มี 4 รายการ)

| สิทธิ์ | ใช้ทำอะไร |
|---|---|
| `INTERNET` | ตรวจและดาวน์โหลดอัปเดตในแอป (เฉพาะ GitHub Releases) |
| `REQUEST_INSTALL_PACKAGES` | เปิดหน้าติดตั้งของระบบสำหรับ APK อัปเดตที่ดาวน์โหลดไว้ |
| `WRITE_SECURE_SETTINGS` | (เลือกได้ อนุญาตผ่าน ADB ครั้งเดียว) เปลี่ยนค่าขีดจำกัดโปรเซสลูกโดยไม่ต้อง root |
| `moe.shizuku.manager.permission.API_V23` | (เลือกได้) เฉพาะเมื่อติดตั้งแอป Shizuku: เปลี่ยนและตรวจสอบ `max_phantom_processes` ของ `ActivityManager` โดยไม่ต้อง root |

- ไม่มีสิทธิ์อื่น (ไม่มี `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, การช่วยการเข้าถึง หรือพื้นที่จัดเก็บ)
- **เมนูตัวเลือกนักพัฒนาตาม ROM (v1.0.1)** — รุ่นจีน (`OPD2515`): **Disable permission monitoring**, รุ่นโกลบอล (`OPD2516` · ColorOS 17): **Disable system optimization** (อาจแสดงเฉพาะใน UI ภาษาอังกฤษ เปลี่ยน `persist.sys.permission.enable` จาก true เป็น false) หากตัดสินไม่ได้ แอปจะแสดงทั้งสองชื่อเมนู
- **ควบคุม DeviceConfig โดยไม่ต้อง root (v1.0.1)** — `WRITE_SECURE_SETTINGS` อย่างเดียวอาจทำให้ค่า `max_phantom_processes` จริงของ `ActivityManager` ยังเป็น 32 หากมี **Shizuku** (เลือกได้) หรือ root `su` แอปจะสั่ง `device_config put activity_manager max_phantom_processes 2147483647` และตรวจสอบด้วย `dumpsys activity settings` แสดงว่าสำเร็จเฉพาะค่าที่อ่านได้จริงเท่านั้น หากอ่านไม่ได้จะแจ้งตามจริง และจะไม่ปิดการซิงก์ DeviceConfig โดยไม่ได้รับความยินยอม
- root ชั่วคราวจะหายเมื่อรีบูต หากไม่มี `su` แอปจะใช้ทางสิทธิ์ ADB แทน
- การเริ่มอัตโนมัติและการล็อกแอปล่าสุดที่แอปเปลี่ยนเองไม่ได้ จะเพียงเปิดหน้าตั้งค่าที่เกี่ยวข้องให้
- หน้าตั้งค่าและข้อความบนไทล์อาจต่างกันตามอุปกรณ์

</details>

<details>
<summary><b>แก้ไขปัญหา · FAQ</b></summary>

- **ตรวจสอบสิทธิ์ (v1.0.1)**: `adb shell dumpsys package dev.warage.padguard | findstr /i "WRITE_SECURE_SETTINGS"` → `granted=true`
- **ตรวจสอบค่าจริงของ `ActivityManager` (v1.0.1)**: `adb shell "dumpsys activity settings | grep max_phantom_processes"` · คืนค่า DeviceConfig `adb shell device_config delete activity_manager max_phantom_processes`

- **เปิด–ปิดผ่าน ADB โดยตรง** (ไม่ต้องมีสิทธิ์ PadGuard)

  ```bash
  # ยกเลิก
  adb shell settings put global settings_enable_monitor_phantom_procs 0
  # จำกัด
  adb shell settings put global settings_enable_monitor_phantom_procs 1
  ```

  โหมด ADB เปลี่ยนเฉพาะค่านี้ ตรวจได้ด้วย `adb shell settings get global settings_enable_monitor_phantom_procs` (0=ยกเลิก) และดู `max_phantom_processes` ใน dumpsys ด้วย `adb shell "dumpsys activity settings | grep max_phantom_processes"` (Windows ใช้ `| findstr max_phantom_processes` ได้)
- **ยกเว้นการปรับแบตเตอรี่ผ่าน ADB บน PC ทีเดียว**: คัดลอกบล็อก **[คัดลอกคำสั่ง ADB N รายการ]** ใต้รายการ [ตรวจการแจ้งเตือน] แล้วรัน (ไวต์ลิสต์ Doze `adb shell dumpsys deviceidle whitelist +<pkg>`)
- **ไทล์แสดง "ต้องมีสิทธิ์"**: รันคำสั่ง ADB หนึ่งครั้งจากการ์ด [สิทธิ์และคำสั่ง] ในแท็บ [การ์ด · ไทล์] หรืออนุญาต `su` ใน KernelSU

</details>

<details>
<summary><b>พัฒนา · บิลด์</b></summary>

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0) ไม่ใช้ Gradle
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk
sh tests/run-tests.sh      # ทดสอบ JVM บนเดสก์ท็อป
```

- แพ็กเกจ `dev.warage.padguard` · Java ล้วน · minSdk 28 · targetSdk 35
- บันทึกรีลีส: `docs/releases/` · ประวัติเต็ม: `CHANGELOG.md`

</details>

## สัญญาอนุญาต

GPL-3.0-only · [LICENSE](../LICENSE) · [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)
