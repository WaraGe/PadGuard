# Third-party notices

PadGuard is licensed under **GPL-3.0-only** (see `LICENSE`). It reuses and adapts work from the
projects below (same app frame as the WaraGe PadFont / PadCTS apps).

## wolfdate25/ember (GPL-3.0-only)

- Source: <https://github.com/wolfdate25/ember>
- License: GNU General Public License v3.0 only
- What PadGuard adapts (through PadFont/PadCTS):
  - `src/dev/warage/padguard/Views.java`, `ThemePreference.java`, `ThemeMode.java`,
    `res/values*/colors.xml`, `res/values*/styles.xml`, `res/drawable/op_dialog_background.xml`
    and the `op_ic_*` icon layout — PadGuard's UI follows Ember's design system (semantic `op_*`
    palette, dark/light/auto theme, rounded cards, status pills, callouts).
  - `src/dev/warage/padguard/RootRunner.java` — `su -c` command runner with timeout and
    captured stdout/stderr, as used by PadFont/PadCTS.
- PadGuard contains **no** Xposed, Vector, Zygisk or launcher hook code from Ember.

## Shizuku API 13.0.0 (MIT License)

- Source: <https://github.com/RikkaApps/Shizuku-API> · artifacts from Maven Central
  (`dev.rikka.shizuku:api|provider|aidl|shared:13.0.0`), unmodified `classes.jar` files in `libs/`
  (`libs/README.md` lists each file and its SHA-256; license text in `libs/SHIZUKU-LICENSE.txt`).
- License: MIT (Copyright (c) 2021 RikkaW)
- What PadGuard uses: the optional Shizuku client (`rikka.shizuku.Shizuku`, `ShizukuProvider`) to
  run `device_config` / `dumpsys activity settings` / `settings put` as the adb shell user (uid
  2000) on an unrooted device. Shizuku is not bundled — it is a separate app the user may install;
  when it is absent the app falls back to `WRITE_SECURE_SETTINGS` / `su`.

## Material Design icons (Apache License 2.0)

- Source: <https://fonts.google.com/icons>
- Icons used as vector drawables (`res/drawable/*.xml`): `refresh`, `light_mode`, `dark_mode`,
  `warning`, `check_circle`, `info`, `expand_more`, `shield` (outline), `notifications`, `close`,
  `add`, `settings` and `help_outline` (v0.1.15 `op_ic_help`).
