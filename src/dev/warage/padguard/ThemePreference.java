// SPDX-License-Identifier: GPL-3.0-only
// Adapted from wolfdate25/ember ThemePreference.java (GPL-3.0-only).
package dev.warage.padguard;

import android.content.Context;
import android.content.res.Configuration;

/**
 * Thin SharedPreferences/Configuration facade over {@link ThemeMode}. The stored value is
 * {@code "dark"} (default), {@code "light"} or {@code "auto"} (follow the system night mode).
 */
final class ThemePreference {
  private static final String PREFS = ThemeMode.PREFS;
  private static final String KEY = ThemeMode.KEY;

  private ThemePreference() {}

  /** Stored, normalized mode: {@link ThemeMode#AUTO}, {@link ThemeMode#LIGHT} or {@link ThemeMode#DARK}. */
  static String mode(Context c) {
    String stored = "";
    try {
      stored = SafePrefs.text(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE), KEY, "");
    } catch (RuntimeException ignored) {
    }
    return ThemeMode.normalize(stored);
  }

  /** True in auto mode: the app should follow the device's light/dark setting. */
  static boolean followsSystem(Context c) {
    return ThemeMode.followsSystem(mode(c));
  }

  /** Resolved appearance right now (auto mode reads the system night bit). */
  static boolean dark(Context c) {
    return ThemeMode.isDark(mode(c), systemNightBits(c));
  }

  /** Current system night bits ({@code uiMode & UI_MODE_NIGHT_MASK}). */
  static int systemNightBits(Context c) {
    try {
      return c.getResources().getConfiguration().uiMode & ThemeMode.NIGHT_MASK;
    } catch (RuntimeException e) {
      return ThemeMode.NIGHT_UNDEFINED;
    }
  }

  static void setMode(Context c, String mode) {
    c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY, ThemeMode.normalize(mode))
        .apply();
  }

  /** Stores an explicit dark/light choice (used by the top-bar quick toggle). */
  static void setDark(Context c, boolean dark) {
    setMode(c, dark ? ThemeMode.DARK : ThemeMode.LIGHT);
  }

  /**
   * Override for Activity.applyOverrideConfiguration, so night resources follow an explicit
   * dark/light choice. In auto mode the base (system) uiMode is kept unchanged.
   *
   * <p>v0.1.12: the override also clamps the system font scale to
   * {@link UiMetrics#MIN_FONT_SCALE}..{@link UiMetrics#MAX_FONT_SCALE} (0.85x–1.15x). Every view
   * is sized in sp against fixed dp budgets (38 dp pills, 85% dialog height), so an extreme
   * ColorOS "글자 크기" setting (1.3x–2.0x) turned popup titles into 26–40 sp and pushed the update
   * notes out of their scroll area; the clamp keeps the text crisp and the budgets valid while
   * still honouring a moderately larger font.
   */
  static Configuration override(Context base) {
    Configuration override = new Configuration();
    Configuration src = base.getResources().getConfiguration();
    override.uiMode = ThemeMode.overrideNightBits(mode(base), src.uiMode);
    override.fontScale = UiMetrics.clampFontScale(src.fontScale);
    return override;
  }
}
