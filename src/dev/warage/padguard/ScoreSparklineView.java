// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.3.0 24 dp row sparkline of one tracked app's score history (Canvas, pure Java
// coordinates from {@link ScoreTrend}). Flat solid single-colour polyline and one endpoint dot —
// 0% gradient, no shader, no blur, no fill wash, no guide line (순수 단색 미니 스파크라인).
package dev.warage.padguard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

final class ScoreSparklineView extends View {
  /** Height of the row sparkline in dp. */
  static final int HEIGHT_DP = 24;
  /** Width of the row sparkline in dp. */
  static final int WIDTH_DP = 56;

  private final List<ScoreHistory.Entry> entries;
  private final float density;
  private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

  ScoreSparklineView(Context c, List<ScoreHistory.Entry> entries, int lineColor) {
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
    linePaint.setStrokeWidth(1.5f * density);
    linePaint.setStrokeCap(Paint.Cap.ROUND);
    linePaint.setStrokeJoin(Paint.Join.ROUND);
    linePaint.setColor(lineColor);
    dotPaint.setStyle(Paint.Style.FILL);
    dotPaint.setColor(lineColor);
    setFocusable(false);
    setClickable(false);
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int wantW = (int) (WIDTH_DP * density);
    int wantH = (int) (HEIGHT_DP * density);
    setMeasuredDimension(resolveSize(wantW, widthSpec), resolveSize(wantH, heightSpec));
  }

  @Override
  protected void onDraw(Canvas canvas) {
    int w = getWidth();
    int h = getHeight();
    if (w <= 0 || h <= 0 || entries.size() < 2) return;
    float padX = 3f * density;
    float padY = 5f * density;
    float left = padX;
    float right = w - padX;
    float top = padY;
    float bottom = h - padY;
    if (right <= left || bottom <= top) return;
    float[] pts = ScoreTrend.polyline(entries, left, top, right, bottom);
    for (int i = 0; i + 3 < pts.length; i += 2) {
      canvas.drawLine(pts[i], pts[i + 1], pts[i + 2], pts[i + 3], linePaint);
    }
    if (pts.length >= 2) {
      // one endpoint dot marks the latest score — flat solid fill, no gradient
      canvas.drawCircle(pts[pts.length - 2], pts[pts.length - 1], 1.8f * density, dotPaint);
    }
  }
}
