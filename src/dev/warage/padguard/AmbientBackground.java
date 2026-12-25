// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v1.2.2 flat neutral page backdrop: a single clean solid fill behind the transparent
// cards and the dock. It replaces v1.2.1's gradient + coloured light orbs, which looked loud and
// garish in light mode. Light = soft off-white (#F5F6F8), dark = deep neutral dark (#0E1014):
// no colour gradient, no coloured orbs. onDraw() allocates nothing.
package dev.warage.padguard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

final class AmbientBackground extends View {
  /** Clean neutral page backgrounds — kept in sync with op_background in values/values-night. */
  static final int LIGHT_BG = 0xFFF5F6F8;
  static final int DARK_BG = 0xFF0E1014;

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
