// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.9 pure-Java geometry for the recent-trend mini line graph of the score history.
// No Android imports: the polyline coordinates and the TalkBack summary are covered by the desktop
// JVM tests. The graph maps a score 0..100 onto a flat box (0 = bottom, 100 = top); 75 is the
// protection-score OK line the view draws as a flat solid guide.
package dev.warage.padguard;

import java.util.List;

public final class ScoreTrend {
  private ScoreTrend() {}

  public static final int MIN_SCORE = 0;
  public static final int MAX_SCORE = ProtectionScore.MAX_SCORE;
  /** Score mapped to the flat guide line (the protection-score OK threshold). */
  public static final int GUIDE_SCORE = ProtectionScore.OK_SCORE;

  /**
   * Polyline points {@code [x0, y0, x1, y1, …]} for the entries inside the box [left,right] ×
   * [top,bottom] — one point per entry, evenly spaced in time order, score mapped 0..100 from the
   * bottom up. Empty input, non-finite or inverted box gives an empty array. Never throws on a
   * null entry (drawn as score 0).
   */
  public static float[] polyline(
      List<ScoreHistory.Entry> entries, float left, float top, float right, float bottom) {
    if (entries == null || entries.isEmpty()) return new float[0];
    if (!Float.isFinite(left)
        || !Float.isFinite(top)
        || !Float.isFinite(right)
        || !Float.isFinite(bottom)) {
      return new float[0];
    }
    if (right <= left || bottom <= top) return new float[0];
    int n = entries.size();
    float[] out = new float[n * 2];
    for (int i = 0; i < n; i++) {
      ScoreHistory.Entry e = entries.get(i);
      out[i * 2] = xAt(i, n, left, right);
      out[i * 2 + 1] = yFor(e == null ? 0 : e.score, top, bottom);
    }
    return out;
  }

  /** X of point {@code index} of {@code count}: evenly spaced, a single point centred. */
  public static float xAt(int index, int count, float left, float right) {
    if (count <= 1) return left + (right - left) / 2f;
    float t = Math.max(0, Math.min(count - 1, index)) / (float) (count - 1);
    return left + (right - left) * t;
  }

  /** Y of a score: 100 at {@code top}, 0 at {@code bottom}; out-of-range scores are clamped. */
  public static float yFor(int score, float top, float bottom) {
    int s = Math.max(MIN_SCORE, Math.min(MAX_SCORE, score));
    return bottom - (bottom - top) * (s / (float) MAX_SCORE);
  }

  /**
   * TalkBack summary of the graph: the recorded scores in time order joined with an arrow
   * ({@code "62 → 87 → 90"}); "" when there is nothing to read.
   */
  public static String describe(List<ScoreHistory.Entry> entries) {
    if (entries == null || entries.isEmpty()) return "";
    StringBuilder sb = new StringBuilder();
    for (ScoreHistory.Entry e : entries) {
      if (e == null) continue;
      if (sb.length() > 0) sb.append(" \u2192 ");
      sb.append(e.score);
    }
    return sb.toString();
  }
}
