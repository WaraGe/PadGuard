// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.3 LiquidGlassTabBar pure geometry & motion math (no Android imports).
package dev.warage.padguard;

/**
 * Pure-Java geometry and motion math for {@link LiquidGlassTabBar}.
 *
 * <p>The floating capsule bar has outer radius 28dp, inner padding 4dp and a sliding selection
 * pill of radius 24dp ({@link UiTokens#concentric(int, int)}). While the finger drags across the
 * bar the pill follows the finger (<b>position in fractional tab slots</b>), grows by
 * {@link #GRAB_SCALE} (1.07, inside the 1.06~1.08 window from the user's real-device feedback),
 * neighbouring tabs react elastically ({@link #elasticScale(float, int)}), and releasing snaps to
 * {@link #nearestIndex(float, int)} with a spring ({@link #snapValue(float, float, float)}).
 */
public final class TabBarMath {
  private TabBarMath() {}

  /**
   * Scale of the sliding pill while grabbed — inside the 1.06~1.08 window.
   * (Real-device feedback: the selected pill should feel punchy and clearly lifted.)
   */
  public static final float GRAB_SCALE = 1.07f;
  public static final float GRAB_SCALE_MIN = 1.06f;
  public static final float GRAB_SCALE_MAX = 1.08f;
  /** Maximum extra scale of the tab directly under the pill while dragging. */
  public static final float NEIGHBOR_BOOST = 0.08f;
  /** Elastic influence reaches exactly one neighbouring slot. */
  public static final float ELASTIC_RANGE_SLOTS = 1.0f;
  /** Snap animation duration in milliseconds. */
  public static final long SNAP_MS = 260L;
  /** Grab grow/shrink animation duration in milliseconds. */
  public static final long GRAB_MS = 120L;

  /** Width (px) of one tab slot inside a bar {@code widthPx} wide with {@code paddingPx} ends. */
  public static float slotWidth(int widthPx, int count, int paddingPx) {
    if (count <= 0 || widthPx <= 0) return 0f;
    float usable = Math.max(0f, widthPx - 2f * Math.max(0, paddingPx));
    return usable / (float) count;
  }

  /** Centre x (px) of tab {@code index}. */
  public static float slotCenterX(int index, int widthPx, int count, int paddingPx) {
    float w = slotWidth(widthPx, count, paddingPx);
    return Math.max(0, paddingPx) + (index + 0.5f) * w;
  }

  /** Clamp a fractional pill position to {@code [0, count - 1]}. */
  public static float clampPos(float pos, int count) {
    if (count <= 0) return 0f;
    if (Float.isNaN(pos)) return 0f;
    if (pos < 0f) return 0f;
    float max = count - 1f;
    return pos > max ? max : pos;
  }

  /** Left edge (px) of the selection pill at fractional slot position {@code pos}. */
  public static float pillLeft(float pos, int widthPx, int count, int paddingPx) {
    float w = slotWidth(widthPx, count, paddingPx);
    return Math.max(0, paddingPx) + clampPos(pos, count) * w;
  }

  /** Right edge (px) of the pill: the pill spans one full slot. */
  public static float pillRight(float pos, int widthPx, int count, int paddingPx) {
    float w = slotWidth(widthPx, count, paddingPx);
    return pillLeft(pos, widthPx, count, paddingPx) + w;
  }

  /**
   * Fractional pill position for a finger at {@code x} (px): the pill centre follows the finger
   * and is clamped to the first/last tab (never runs off the bar).
   */
  public static float dragPosition(float x, int widthPx, int count, int paddingPx) {
    float w = slotWidth(widthPx, count, paddingPx);
    if (w <= 0f) return 0f;
    float raw = (x - Math.max(0, paddingPx)) / w - 0.5f;
    return clampPos(raw, count);
  }

  /** Nearest tab index for a fractional position (round, clamped). */
  public static int nearestIndex(float pos, int count) {
    if (count <= 0) return 0;
    int idx = Math.round(clampPos(pos, count));
    return Math.max(0, Math.min(count - 1, idx));
  }

  /** Tab index whose slot contains {@code x} (px). */
  public static int indexAtX(float x, int widthPx, int count, int paddingPx) {
    float w = slotWidth(widthPx, count, paddingPx);
    if (w <= 0f) return 0;
    int idx = (int) Math.floor((x - Math.max(0, paddingPx)) / w);
    return Math.max(0, Math.min(count - 1, idx));
  }

  /** True when horizontal movement from {@code downX} exceeds the touch slop. */
  public static boolean exceedsSlop(float downX, float x, float touchSlopPx) {
    return Math.abs(x - downX) > Math.max(0f, touchSlopPx);
  }

  /**
   * Elastic reaction of tab {@code tabIndex} while the pill is at fractional {@code pillPos}:
   * 1.0 (no boost) at one slot away or farther, up to {@code 1 + boost} directly under the pill,
   * with a smoothstep falloff.
   */
  public static float elasticScale(float pillPos, int tabIndex, float boost) {
    float d = Math.abs(pillPos - tabIndex);
    if (d >= ELASTIC_RANGE_SLOTS) return 1f;
    float t = 1f - d / ELASTIC_RANGE_SLOTS;
    float eased = t * t * (3f - 2f * t);
    return 1f + Math.max(0f, boost) * eased;
  }

  /** Elastic reaction with the default {@link #NEIGHBOR_BOOST}. */
  public static float elasticScale(float pillPos, int tabIndex) {
    return elasticScale(pillPos, tabIndex, NEIGHBOR_BOOST);
  }

  /** Pill scale: 1.0 idle, {@link #GRAB_SCALE} (1.07) while the finger holds the bar. */
  public static float grabScale(boolean grabbed) {
    return grabbed ? GRAB_SCALE : 1f;
  }

  /** True when {@code scale} is inside the user's 1.06~1.08 grab window. */
  public static boolean grabScaleInRange(float scale) {
    return scale >= GRAB_SCALE_MIN && scale <= GRAB_SCALE_MAX;
  }

  /** Ease-out cubic 0..1 for simple deceleration. */
  public static float snapFraction(float t) {
    float c = t <= 0f ? 0f : (t >= 1f ? 1f : t);
    float inv = 1f - c;
    return 1f - inv * inv * inv;
  }

  /**
   * Critically-damped spring with a tiny settle overshoot: 0 → 0, 1 → 1, peaks at about 1.06
   * around t = 0.39 and settles to 1.
   */
  public static float springFraction(float t) {
    float c = t <= 0f ? 0f : (t >= 1f ? 1f : t);
    if (c == 0f) return 0f;
    if (c == 1f) return 1f;
    return (float) (1.0 - Math.exp(-7.0 * c) * Math.cos(8.0 * c));
  }

  /** Pill position during the release snap from {@code from} to {@code to}. */
  public static float snapValue(float from, float to, float t) {
    return from + (to - from) * springFraction(t);
  }

  /** Bar width in dp on a phone of {@code screenWidthDp} (screen minus left/right margin). */
  public static int barWidthDp(int screenWidthDp) {
    return Math.max(0, screenWidthDp - 2 * UiTokens.TAB_MARGIN_H_DP);
  }

  /** Slot width in dp for {@code count} tabs at {@code screenWidthDp}. */
  public static float slotWidthDp(int screenWidthDp, int count) {
    if (count <= 0) return 0f;
    return (barWidthDp(screenWidthDp) - 2f * UiTokens.TAB_PADDING_DP) / (float) count;
  }

  /** 360dp 폰에서 3탭 라벨(\"설정 · 가이드\" 포함)이 한 줄에 넉넉히 들어가는지(슬롯 ≥ 88dp). */
  public static boolean labelsFitAt360() {
    return slotWidthDp(360, 3) >= 88f;
  }

  /** Bar height in px (56dp). */
  public static int barHeightPx(float density) {
    return Math.round(UiTokens.TAB_HEIGHT_DP * Math.max(0f, density));
  }
}
