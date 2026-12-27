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

## Material Design icons (Apache License 2.0)

- Source: <https://fonts.google.com/icons>
- Icons used as vector drawables (`res/drawable/*.xml`): `refresh`, `light_mode`, `dark_mode`,
  `warning`, `check_circle`, `info`, `expand_more`, `shield` (outline), `notifications`, `close`,
  `add`, `settings` and `help_outline` (v0.1.15 `op_ic_help`).
