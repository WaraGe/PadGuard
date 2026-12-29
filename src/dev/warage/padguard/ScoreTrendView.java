// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.9 recent-trend mini line graph of one app's score history (Canvas, pure Java
// coordinates from {@link ScoreTrend}). Flat solid single-colour line and dots plus one thin flat
// guide at 75 — 0% gradient, no shader, no blur, no fill wash (순수 단색 미니 그래프).
package dev.warage.padguard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

final class ScoreTrendView extends View {
  /** Height of the graph in dp (compact row inside the score dialog). */
  static final int HEIGHT_DP = 56;

  private final List<ScoreHistory.Entry> entries;
  private final float density;
  private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

  ScoreTrendView(Context c, List<ScoreHistory.Entry> entries, int lineColor, int guideColor) {
    super(c);
    List<ScoreHistory.Entry> copy = new ArrayList<>();
    if (entries != null) {
      for (ScoreHistory.Entry e : entries) {
        if (e != null) copy.add(e);
      }
    }
    this.entries = copy;
    density = Math.max(0.5f, getResources().getDisplayMetrics().density);
    linePaint.setStyle(Paint.Style.STROKE);
    linePaint.setStrokeWidth(2f * density);
    linePaint.setStrokeCap(Paint.Cap.ROUND);
    linePaint.setStrokeJoin(Paint.Join.ROUND);
    linePaint.setColor(lineColor);
    dotPaint.setStyle(Paint.Style.FILL);
    dotPaint.setColor(lineColor);
    guidePaint.setStyle(Paint.Style.STROKE);
    guidePaint.setStrokeWidth(Math.max(1f, density));
    guidePaint.setColor(guideColor);
    setFocusable(false);
    setClickable(false);
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int wantW = (int) (160f * density);
    int wantH = (int) (HEIGHT_DP * density);
    setMeasuredDimension(resolveSize(wantW, widthSpec), resolveSize(wantH, heightSpec));
  }

  @Override
  protected void onDraw(Canvas canvas) {
    int w = getWidth();
    int h = getHeight();
    if (w <= 0 || h <= 0 || entries.isEmpty()) return;
    float pad = 8f * density;
    float left = pad;
    float right = w - pad;
    float top = pad;
    float bottom = h - pad;
    if (right <= left || bottom <= top) return;
    // flat solid guide at the OK score (75) — a single solid hairline, never a gradient
    float gy = ScoreTrend.yFor(ScoreTrend.GUIDE_SCORE, top, bottom);
    canvas.drawLine(left, gy, right, gy, guidePaint);
    float[] pts = ScoreTrend.polyline(entries, left, top, right, bottom);
    for (int i = 0; i + 3 < pts.length; i += 2) {
      canvas.drawLine(pts[i], pts[i + 1], pts[i + 2], pts[i + 3], linePaint);
    }
    for (int i = 0; i + 1 < pts.length; i += 2) {
      canvas.drawCircle(pts[i], pts[i + 1], 2.5f * density, dotPaint);
    }
  }
}
