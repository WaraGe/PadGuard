// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java model of the three theme choices (auto / light / dark).
// No Android imports so the stored-preference parsing and the "auto follows the system
// night-mode bit" rule are unit-testable on a desktop JVM; ThemePreference is the thin
// Android/SharedPreferences facade over this class.
package dev.warage.padguard;

/**
 * Theme preference values stored in {@code SharedPreferences("ui").getString("theme")}.
 *
 * <ul>
 *   <li>{@code "dark"} — always dark (the default, and the value used by v1.1 and older).
 *   <li>{@code "light"} — always light.
 *   <li>{@code "auto"} — follow the device's system night mode ({@code Configuration.uiMode}
 *       {@code UI_MODE_NIGHT_MASK}); {@code "system"} is accepted as an alias.
 * </ul>
 *
 * Missing, blank or unknown stored values fall back to {@link #DEFAULT} (dark) so an existing
 * install keeps the exact appearance it had before the auto option was added.
 */
public final class ThemeMode {
  public static final String PREFS = "ui";
  public static final String KEY = "theme";

  public static final String AUTO = "auto";
  public static final String LIGHT = "light";
  public static final String DARK = "dark";

  /** Default when nothing (or something unknown) is stored: dark, exactly as before v1.1.1. */
  public static final String DEFAULT = DARK;

  /** Values of {@code Configuration.uiMode & Configuration.UI_MODE_NIGHT_MASK}. */
  public static final int NIGHT_MASK = 0x30;
  public static final int NIGHT_NO = 0x10;
  public static final int NIGHT_YES = 0x20;
  public static final int NIGHT_UNDEFINED = 0x00;

  private ThemeMode() {}

  /** Normalizes a stored value to {@link #AUTO}, {@link #LIGHT} or {@link #DARK}. */
  public static String normalize(String stored) {
    if (stored == null) return DEFAULT;
    String t = stored.trim().toLowerCase(java.util.Locale.ROOT);
    if (LIGHT.equals(t)) return LIGHT;
    if (DARK.equals(t)) return DARK;
    if (AUTO.equals(t) || "system".equals(t)) return AUTO;
    return DEFAULT;
  }

  /** True when {@code mode} follows the device's system night mode. */
  public static boolean followsSystem(String mode) {
    return AUTO.equals(normalize(mode));
  }

  /**
   * Resolves whether the app should draw dark right now. {@code nightBits} is
   * {@code configuration.uiMode & NIGHT_MASK}; it only matters in auto mode.
   */
  public static boolean isDark(String mode, int nightBits) {
    String m = normalize(mode);
    if (DARK.equals(m)) return true;
    if (LIGHT.equals(m)) return false;
    return (nightBits & NIGHT_MASK) == NIGHT_YES;
  }

  /**
   * Returns {@code uiMode} with its night bits replaced for an explicit choice; in auto mode
   * the base value (the system setting) is returned untouched.
   */
  public static int overrideNightBits(String mode, int uiMode) {
    String m = normalize(mode);
    if (AUTO.equals(m)) return uiMode;
    int night = DARK.equals(m) ? NIGHT_YES : NIGHT_NO;
    return (uiMode & ~NIGHT_MASK) | night;
  }

  /** Lang key of the option label in Settings. */
  public static String labelKey(String mode) {
    String m = normalize(mode);
    if (AUTO.equals(m)) return "theme_auto";
    if (LIGHT.equals(m)) return "theme_light";
    return "theme_dark";
  }

  /** Localized option label in the active UI language. */
  public static String labelFor(String mode) {
    return Lang.t(labelKey(mode));
  }

  /** All three option ids in Settings display order: auto, light, dark. */
  public static final String[] ALL = {AUTO, LIGHT, DARK};
}
