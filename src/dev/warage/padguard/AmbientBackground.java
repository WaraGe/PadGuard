// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.3 pure white/black flat page backdrop: a single clean solid fill behind the
// flat cards and the floating tab bar. Light = pure #FFFFFF, dark = pure #000000 (reels 1·2:
// 순수 화이트/블랙 단색 배경, 0% 그라데이션, 장식 오브 없음). onDraw() allocates nothing.
package dev.warage.padguard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

final class AmbientBackground extends View {
  /** Pure neutral page backgrounds — kept in sync with op_background in values/values-night. */
  static final int LIGHT_BG = 0xFFFFFFFF;
  static final int DARK_BG = 0xFF000000;

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

  AmbientBackground(Context c, boolean dark) {
    super(c);
    paint.setStyle(Paint.Style.FILL);
    paint.setColor(dark ? DARK_BG : LIGHT_BG);
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    setFocusable(false);
    setClickable(false);
  }

  @Override
  protected void onDraw(Canvas canvas) {
    int w = getWidth();
    int h = getHeight();
    if (w <= 0 || h <= 0) return;
    canvas.drawRect(0, 0, w, h, paint);
  }
}
