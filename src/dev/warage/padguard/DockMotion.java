// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java preferences and timing rules for the bottom navigation bar's auto-hide and
// animation speed (v0.1.11). No Android imports so the persisted choice, clamping, slider mapping
// and hide rule are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.Locale;

/**
 * Bottom navigation bar behaviour (the Liquid Glass capsule dock):
 *
 * <ul>
 *   <li>{@link #autoHideFromStore(Lang.Store)} / {@link #saveAutoHide(Lang.Store, boolean)} — the
 *       "auto-hide while scrolling" switch, stored in the shared "ui" preferences (default ON,
 *       preserving the v0.1.10 behaviour);
 *   <li>{@link #speedFromStore(Lang.Store)} / {@link #saveSpeed(Lang.Store, int)} — animation speed
 *       as a percentage of the baseline speed (50..200, default 100 = 1.0×);
 *   <li>{@link #hideDurationMs(int)} / {@link #showDurationMs(int)} /
 *       {@link #indicatorDurationMs(int)} — animation durations scaled from the baseline 170 / 215
 *       / 200 ms (2.0× is half the duration, 0.5× is double);
 *   <li>{@link #shouldHide(boolean, boolean, int, float, boolean, int, boolean)} — the scroll
 *       rule moved from {@code GlassDock} so the auto-hide OFF and touch-exploration paths are
 *       unit-tested.
 * </ul>
 */
public final class DockMotion {
  private DockMotion() {}

  /** Key in the shared "ui" preferences: "1" = auto-hide ON, "0" = always show. */
  public static final String P_AUTOHIDE = "dock_autohide";
  /** Key in the shared "ui" preferences: speed percentage (50..200). */
  public static final String P_SPEED = "dock_speed";

  public static final int MIN_SPEED = 50;
  public static final int MAX_SPEED = 200;
  public static final int DEFAULT_SPEED = 100;
  public static final int SPEED_STEP = 10;
  /** Slider max value: 15 steps of 10% from 50% to 200%. */
  public static final int SLIDER_MAX = (MAX_SPEED - MIN_SPEED) / SPEED_STEP;

  public static final int HIDE_BASE_MS = 170;
  public static final int SHOW_BASE_MS = 215;
  public static final int INDICATOR_BASE_MS = 200;
  /** Shortest duration produced by the fastest setting. */
  public static final int MIN_DURATION_MS = 40;

  /** True when the "auto-hide while scrolling" switch is ON; a missing/corrupt value is ON. */
  public static boolean autoHideFromStore(Lang.Store store) {
    String v = store == null ? null : store.read(P_AUTOHIDE, "1");
    if (v == null) return true;
    String t = v.trim().toLowerCase(Locale.ROOT);
    if ("0".equals(t) || "false".equals(t) || "off".equals(t)) return false;
    return true;
  }

  public static void saveAutoHide(Lang.Store store, boolean on) {
    if (store != null) store.write(P_AUTOHIDE, on ? "1" : "0");
  }

  /** Clamps a speed percentage to 50..200 and snaps it to the 10% slider step. */
  public static int clampSpeed(int speed) {
    int c = Math.max(MIN_SPEED, Math.min(MAX_SPEED, speed));
    int snapped = MIN_SPEED + Math.round((c - MIN_SPEED) / (float) SPEED_STEP) * SPEED_STEP;
    return Math.max(MIN_SPEED, Math.min(MAX_SPEED, snapped));
  }

  /** Stored speed percentage; a missing/corrupt value falls back to 100 (1.0×). */
  public static int speedFromStore(Lang.Store store) {
    String v = store == null ? null : store.read(P_SPEED, String.valueOf(DEFAULT_SPEED));
    if (v == null) return DEFAULT_SPEED;
    try {
      return clampSpeed(Integer.parseInt(v.trim()));
    } catch (RuntimeException e) {
      return DEFAULT_SPEED;
    }
  }

  public static void saveSpeed(Lang.Store store, int speed) {
    if (store != null) store.write(P_SPEED, String.valueOf(clampSpeed(speed)));
  }

  /** Slider progress 0..{@link #SLIDER_MAX} -> speed percentage 50..200. */
  public static int sliderToSpeed(int progress) {
    int p = Math.max(0, Math.min(SLIDER_MAX, progress));
    return MIN_SPEED + p * SPEED_STEP;
  }

  /** Speed percentage -> the closest slider progress 0..{@link #SLIDER_MAX}. */
  public static int speedToSlider(int speed) {
    int c = clampSpeed(speed);
    return Math.max(0, Math.min(SLIDER_MAX, (c - MIN_SPEED) / SPEED_STEP));
  }

  /** Display multiplier without the × sign, e.g. 100 -> "1.0", 150 -> "1.5". */
  public static String speedLabel(int speed) {
    return String.format(Locale.ROOT, "%.1f", clampSpeed(speed) / 100.0);
  }

  public static int hideDurationMs(int speed) {
    return scale(HIDE_BASE_MS, speed);
  }

  public static int showDurationMs(int speed) {
    return scale(SHOW_BASE_MS, speed);
  }

  public static int indicatorDurationMs(int speed) {
    return scale(INDICATOR_BASE_MS, speed);
  }

  private static int scale(int baseMs, int speed) {
    int s = clampSpeed(speed);
    long ms = Math.round(baseMs * 100.0 / s);
    return (int) Math.max(MIN_DURATION_MS, ms);
  }

  /**
   * The scroll-triggered hide decision of {@code GlassDock.wrap} (same thresholds as v1.2.1):
   * the dock hides only when auto-hide is ON, touch exploration (TalkBack) is OFF, the page has
   * scrolled past 24 dp and can still scroll down, and the accumulated scroll travel passes the
   * threshold (14 dp when shown, -6 dp to come back when hidden). When auto-hide is OFF the dock
   * always stays shown.
   */
  public static boolean shouldHide(
      boolean autoHide,
      boolean touchExploration,
      int scrollY,
      float density,
      boolean canScrollDown,
      int travel,
      boolean hidden) {
    if (!autoHide || touchExploration) return false;
    if (scrollY <= 24 * density) return false;
    if (!canScrollDown) return false;
    float threshold = (hidden ? -6f : 14f) * density;
    return travel > threshold;
  }
}
