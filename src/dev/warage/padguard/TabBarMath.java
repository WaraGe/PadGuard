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

  /** Tab index whose slot contains {@code x} (px); a non-finite x falls back to tab 0. */
  public static int indexAtX(float x, int widthPx, int count, int paddingPx) {
    float w = slotWidth(widthPx, count, paddingPx);
    if (w <= 0f || !Float.isFinite(x)) return 0;
    int idx = (int) Math.floor((x - Math.max(0, paddingPx)) / w);
    return Math.max(0, Math.min(count - 1, idx));
  }

  /** True when horizontal movement from {@code downX} exceeds the touch slop. */
  public static boolean exceedsSlop(float downX, float x, float touchSlopPx) {
    // v0.2.9: NaN or ±∞ coordinates (or a non-finite slop) never count as movement.
    if (!Float.isFinite(downX) || !Float.isFinite(x) || !Float.isFinite(touchSlopPx)) return false;
    return Math.abs(x - downX) > Math.max(0f, touchSlopPx);
  }

  /**
   * v0.2.6 (PayCal v0.4.4 / PadFont v1.2.9 cross-patch): a plain tap must start AND end inside the
   * bar and stay within the touch slop. Pressing the bar and dragging off it (up/down or past the
   * slop) used to still pick the tab under the release x — the old ACTION_UP path only looked at
   * ev.getX(). NaN / non-finite coordinates never count as a tap.
   */
  public static boolean isTapWithin(
      float downX, float downY, float upX, float upY, int widthPx, int heightPx, float touchSlopPx) {
    if (widthPx <= 0 || heightPx <= 0) return false;
    if (Float.isNaN(downX) || Float.isNaN(downY) || Float.isNaN(upX) || Float.isNaN(upY)) {
      return false;
    }
    if (Float.isInfinite(downX) || Float.isInfinite(downY)
        || Float.isInfinite(upX) || Float.isInfinite(upY)) {
      return false;
    }
    if (upX < 0f || upX > widthPx || upY < 0f || upY > heightPx) return false;
    float slop = Math.max(0f, touchSlopPx);
    return Math.abs(upX - downX) <= slop && Math.abs(upY - downY) <= slop;
  }

  /**
   * v0.2.6 (PayCal v0.4.4 / PadFont v1.2.9 cross-patch): grows the rect [left, top, right, bottom]
   * in {@code rect[0..3]} around its centre by {@code scale} and clamps it inside the capsule box
   * [minLeft, minTop, maxRight, maxBottom], in place with no allocation. Keeps the 1.07× grabbed
   * selection pill from spilling outside the glass capsule on wide screens. A NaN / &lt; 1 scale
   * behaves as 1 and an inverted / NaN rect never grows into garbage.
   */
  public static void scaleRectInside(
      float[] rect, float scale, float minLeft, float minTop, float maxRight, float maxBottom) {
    if (rect == null || rect.length < 4) return;
    float s = (!Float.isFinite(scale) || scale < 1f) ? 1f : scale;
    float l0 = rect[0];
    float t0 = rect[1];
    float r0 = rect[2];
    float b0 = rect[3];
    // v0.2.9: ±∞ behaves like NaN here (an infinite edge would otherwise produce a NaN rect).
    if (!Float.isFinite(l0) || !Float.isFinite(t0) || !Float.isFinite(r0) || !Float.isFinite(b0)) {
      rect[0] = minLeft;
      rect[1] = minTop;
      rect[2] = Math.max(minLeft, maxRight);
      rect[3] = Math.max(minTop, maxBottom);
      return;
    }
    float cx = (l0 + r0) / 2f;
    float cy = (t0 + b0) / 2f;
    float hw = Math.max(0f, r0 - l0) * s / 2f;
    float hh = Math.max(0f, b0 - t0) * s / 2f;
    float l = cx - hw;
    float r = cx + hw;
    float t = cy - hh;
    float b = cy + hh;
    if (l < minLeft) l = minLeft;
    if (r > maxRight) r = maxRight;
    if (t < minTop) t = minTop;
    if (b > maxBottom) b = maxBottom;
    rect[0] = l;
    rect[1] = t;
    rect[2] = Math.max(l, r);
    rect[3] = Math.max(t, b);
  }

  /**
   * Elastic reaction of tab {@code tabIndex} while the pill is at fractional {@code pillPos}:
   * 1.0 (no boost) at one slot away or farther, up to {@code 1 + boost} directly under the pill,
   * with a smoothstep falloff.
   */
  public static float elasticScale(float pillPos, int tabIndex, float boost) {
    if (!Float.isFinite(pillPos)) return 1f;
    float d = Math.abs(pillPos - tabIndex);
    if (!Float.isFinite(d) || d >= ELASTIC_RANGE_SLOTS) return 1f;
    float t = 1f - d / ELASTIC_RANGE_SLOTS;
    float eased = t * t * (3f - 2f * t);
    float b = Float.isFinite(boost) ? Math.max(0f, boost) : 0f;
    return 1f + b * eased;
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

  /**
   * v0.2.7 (PadFont v1.3.0 cross-patch): minimum gap between two drag boundary ticks (45 ms), so
   * a fast drag across several slots stays a subtle light tick instead of a buzz.
   */
  public static final long BOUNDARY_HAPTIC_MIN_MS = 45L;

  /**
   * v0.2.7 (PadFont v1.3.0 cross-patch): the slot boundary a dragged pill crossed from
   * {@code prevPos} to {@code nextPos}, or -1 when no boundary was crossed. Only an actual slot
   * change counts (floor(prevPos) != floor(nextPos)): before, a move inside the same slot k
   * (k >= 1) — e.g. 1.1 → 1.9 — returned k and fired a CLOCK_TICK haptic on every move, a 45 ms
   * misfire even though no tab boundary was crossed. NaN, equal or non-finite input returns -1.
   */
  public static int crossedBoundary(float prevPos, float nextPos) {
    if (Float.isNaN(prevPos) || Float.isNaN(nextPos) || prevPos == nextPos) return -1;
    if (Float.isInfinite(prevPos) || Float.isInfinite(nextPos)) return -1;
    int a = (int) Math.floor(prevPos);
    int b = (int) Math.floor(nextPos);
    if (a == b) return -1;
    int boundary = Math.max(a, b);
    return boundary >= 1 ? boundary : -1;
  }

  /**
   * v0.2.7: true when a boundary tick may fire now — the first tick of a gesture (lastMs 0) or at
   * least BOUNDARY_HAPTIC_MIN_MS after the previous one. A clock that moved backwards never
   * fires twice in a row (negative gap is not "due"). v0.2.9 audit: a backwards clock is checked
   * BEFORE subtracting — {@code nowMs - lastTickMs} wrapped to a huge positive number when the
   * clock jumped far back (e.g. {@code nowMs} near Long.MIN_VALUE), firing a spurious tick.
   */
  public static boolean boundaryHapticDue(long lastTickMs, long nowMs) {
    if (lastTickMs <= 0L) return true;
    if (nowMs < lastTickMs) return false;
    return nowMs - lastTickMs >= BOUNDARY_HAPTIC_MIN_MS;
  }

  /** Bar height in px (56dp). */
  public static int barHeightPx(float density) {
    return Math.round(UiTokens.TAB_HEIGHT_DP * Math.max(0f, density));
  }
}
