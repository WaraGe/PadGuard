# libs — Shizuku API 13.0.0 (MIT)

Optional Shizuku client for **무루팅 DeviceConfig 제어** (`device_config put/delete
activity_manager max_phantom_processes`, `dumpsys activity settings`, `settings put`).

These are the official Maven Central artifacts (`dev.rikka.shizuku:api|provider|aidl|shared:13.0.0`,
<https://repo1.maven.org/maven2/dev/rikka/shizuku/>), each re-packed as its `classes.jar` so
`build.sh` can put them on the plain `javac` classpath and hand them to `d8`.

| file | artifact | sha256 |
|---|---|---|
| `shizuku-api-13.0.0.jar` | `dev.rikka.shizuku:api:13.0.0` | `1b200c6d0c359535459a97f1331693275b7a6a16e64934dccd49e24d58158e07` |
| `shizuku-provider-13.0.0.jar` | `dev.rikka.shizuku:provider:13.0.0` | `47383bada778c2f89f5c48499931606deafa25d55ca18c3231feb9bde14c4a22` |
| `shizuku-aidl-13.0.0.jar` | `dev.rikka.shizuku:aidl:13.0.0` | `b11163585889d8d7ed0b50e31b34223086228f080f041b6c847af33203c35bba` |
| `shizuku-shared-13.0.0.jar` | `dev.rikka.shizuku:shared:13.0.0` | `b810155b1ea535ec3f555304b1f81395193588d86430a4fea6a07a43727a44af` |

13.0.0 is the last release where `Shizuku.newProcess(String[], String[], String)` is public; PadGuard
runs each shell command (`sh -c …`) through it as the Shizuku shell identity (uid 2000). When Shizuku
is not installed or its permission was not granted, `Shizuku.pingBinder()` is false and PadGuard falls
back to `WRITE_SECURE_SETTINGS` / `su` exactly as before.

License: MIT (Copyright (c) 2021 RikkaW) — see `SHIZUKU-LICENSE.txt`.
