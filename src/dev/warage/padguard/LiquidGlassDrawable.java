// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.3 flat monochrome Liquid Glass drawable: 0% gradient, solid fills only.
// • cards: 0dp flat surface (24dp concentric radius) + 1dp hairline (no shadow layers)
// • dialog: fixed opaque solid glass (DIALOG_FIXED_PERCENT = 0), 28dp radius
// • dock capsule / indicator: solid fill + hairline (the floating tab bar draws its own crystal
//   rim/lens highlights in LiquidGlassTabBar; these factories stay for compatibility)
// • dock surfaces and card surfaces follow two separate transparency preferences (GlassLevel)
// No gradient, no RuntimeShader, no blur. onDraw() allocates nothing.
package dev.warage.padguard;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * One Drawable for every flat Liquid Glass surface (v0.2.3): cards, dialogs and the legacy dock
 * capsule/indicator. Every surface is a <b>solid single-colour fill</b> + 1dp hairline — all
 * gradients, gloss shaders and layered drop shadows from v1.2.x were removed (reels 1·2: shadow
 * only 0dp / 4dp, 0% gradient).
 *
 * <p>Dock kinds read {@link GlassLevel#DOCK_KEY} (migrating the legacy {@code glass} value),
 * card/dialog kinds read {@link GlassLevel#CARD_KEY}, so moving one slider never changes the
 * other. {@link #setTransparencyPercent(int)} updates only this drawable's own kind live while
 * dragging. Dialogs are excluded from both sliders and stay opaque ({@code DIALOG_PERCENT = 0}).
 */
public final class LiquidGlassDrawable extends Drawable {
  private static final int LIGHT_HAIRLINE = 0xFFE8EAED;
  private static final int DARK_HAIRLINE = 0xFF262626;
  private static final int LIGHT_SURFACE = 0xFFF5F6F8;
  private static final int DARK_SURFACE = 0xFF141414;

  private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint hairlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF rect = new RectF();
  private final Path outerPath = new Path();

  private final float density;
  private final float radius;
  private final int kind;
  private final int tintColor;
  private final int hairlineColor;
  private int percent;
  private int tintAlpha;
  /** v0.2.5: Drawable-level alpha (255 = as drawn); scales the translucent tint, never replaces it. */
  private int drawableAlpha = 255;

  private LiquidGlassDrawable(Context c, int kind, int tintColor, int percent, float radiusPx) {
    Context app = c.getApplicationContext() == null ? c : c.getApplicationContext();
    this.density = app.getResources().getDisplayMetrics().density;
    this.kind = kind;
    this.tintColor = tintColor;
    this.percent = GlassLevel.clamp(percent);
    this.tintAlpha = GlassLevel.alphaFor(kind, this.percent);
    this.radius = radiusPx;
    fillPaint.setStyle(Paint.Style.FILL);
    hairlinePaint.setStyle(Paint.Style.STROKE);
    hairlinePaint.setStrokeWidth(Math.max(1f, density));
    boolean darkTint = luminance(tintColor) < 0.5f;
    this.hairlineColor = darkTint ? DARK_HAIRLINE : LIGHT_HAIRLINE;
    hairlinePaint.setColor(hairlineColor);
  }

  /** Floating capsule navigation bar (legacy factory): dock scope, solid fill + hairline. */
  public static LiquidGlassDrawable capsule(Context c) {
    return create(c, GlassLevel.KIND_DOCK, 28f * c.getResources().getDisplayMetrics().density);
  }

  /** Sliding selection pill inside the capsule bar (legacy factory): dock scope. */
  public static LiquidGlassDrawable indicator(Context c) {
    return create(
        c, GlassLevel.KIND_INDICATOR, 24f * c.getResources().getDisplayMetrics().density);
  }

  /**
   * Update popup / dialog surface: FIXED opaque glass (v1.2.1 — dialogs are excluded from both
   * transparency sliders, so a popup over a dimmed screen always stays crisp and readable).
   */
  public static LiquidGlassDrawable dialog(Context c) {
    Context app = c.getApplicationContext() == null ? c : c.getApplicationContext();
    int base = c.getColor(R.color.op_surface);
    return new LiquidGlassDrawable(
        c,
        GlassLevel.KIND_DIALOG,
        base,
        GlassLevel.DIALOG_FIXED_PERCENT,
        28f * c.getResources().getDisplayMetrics().density);
  }

  /** Card surface: card scope, flat 24dp radius solid glass (mirrors Views.card). */
  public static LiquidGlassDrawable card(Context c) {
    return create(c, GlassLevel.KIND_CARD, 24f * c.getResources().getDisplayMetrics().density);
  }

  private static LiquidGlassDrawable create(Context c, int kind, float radiusPx) {
    int base =
        c.getColor(
            kind == GlassLevel.KIND_INDICATOR ? R.color.op_primary : R.color.op_surface);
    return new LiquidGlassDrawable(c, kind, base, readPercent(c, kind), radiusPx);
  }

  /** Reads the transparency percent for this kind's own preference (dock vs card). */
  private static int readPercent(Context c, int kind) {
    try {
      SharedPreferences p = c.getSharedPreferences(GlassLevel.PREFS, Context.MODE_PRIVATE);
      if (GlassLevel.isDockKind(kind)) {
        return GlassLevel.dockPercent(
            SafePrefs.text(p, GlassLevel.DOCK_KEY, null),
            SafePrefs.text(p, GlassLevel.KEY, null));
      }
      return GlassLevel.cardPercent(SafePrefs.text(p, GlassLevel.CARD_KEY, null));
    } catch (RuntimeException e) {
      return GlassLevel.isDockKind(kind)
          ? GlassLevel.DEFAULT_DOCK_PERCENT
          : GlassLevel.DEFAULT_CARD_PERCENT;
    }
  }

  /** True for dock surfaces (capsule + indicator); false for cards and dialogs. */
  public boolean isDockSurface() {
    return GlassLevel.isDockKind(kind);
  }

  /**
   * True for surfaces that follow a transparency slider (dock kinds and cards). Dialogs/popups
   * are excluded and stay fixed opaque regardless of either slider.
   */
  public boolean followsTransparencySlider() {
    return kind != GlassLevel.KIND_DIALOG;
  }

  /** Current transparency percent (tests / diagnostics). */
  public int transparencyPercent() {
    return percent;
  }

  /**
   * v1.2.1: live-updates this surface's tint for a 0–100% transparency percent (0% opaque,
   * 100% clear). Called by the Settings sliders while dragging; each slider only touches the
   * surfaces of its own scope.
   */
  public void setTransparencyPercent(int percent) {
    if (kind == GlassLevel.KIND_DIALOG) return; // dialogs/popups are fixed opaque
    int p = GlassLevel.clamp(percent);
    if (p == this.percent) return;
    this.percent = p;
    int alpha = GlassLevel.alphaFor(kind, p);
    if (alpha == tintAlpha) return;
    tintAlpha = alpha;
    invalidateSelf();
  }

  @Override
  protected void onBoundsChange(Rect bounds) {
    int w = bounds.width();
    int h = bounds.height();
    if (w <= 0 || h <= 0) return;
    rect.set(bounds);
    float r = Math.min(radius, Math.min(rect.width(), rect.height()) * 0.5f);
    outerPath.reset();
    outerPath.addRoundRect(rect, r, r, Path.Direction.CW);
  }

  @Override
  public void draw(Canvas canvas) {
    if (rect.width() <= 0 || rect.height() <= 0) return;
    float r = Math.min(radius, Math.min(rect.width(), rect.height()) * 0.5f);

    // 1) Solid single-colour fill (0% gradient): alpha follows the slider, 100% = clear glass.
    // v0.2.5: a Drawable alpha scales that per-percent alpha instead of overwriting it (the old
    // setAlpha wrote Paint.setAlpha(255) on the fill, turning translucent glass opaque).
    int fillAlpha = UiTokens.scaleAlpha(tintAlpha, drawableAlpha);
    if (fillAlpha > 0) {
      fillPaint.setColor((fillAlpha << 24) | (tintColor & 0x00FFFFFF));
      canvas.drawRoundRect(rect, r, r, fillPaint);
    }

    // 2) 1dp hairline — the only border, always visible even at 100% clear glass.
    hairlinePaint.setColor(
        (UiTokens.scaleAlpha(0xFF, drawableAlpha) << 24) | (hairlineColor & 0x00FFFFFF));
    float half = hairlinePaint.getStrokeWidth() * 0.5f;
    rect.inset(half, half);
    // clipOutPath is no longer used: there is no drop shadow to clip (0dp flat card).
    canvas.drawRoundRect(rect, Math.max(0f, r - half), Math.max(0f, r - half), hairlinePaint);
    rect.inset(-half, -half);
  }

  @Override
  public void setAlpha(int alpha) {
    // v0.2.5: store the factor; draw() multiplies the translucent tint & hairline alpha by it.
    int a = Math.max(0, Math.min(255, alpha));
    if (a == drawableAlpha) return;
    drawableAlpha = a;
    invalidateSelf();
  }

  @Override
  public int getAlpha() {
    return drawableAlpha;
  }

  @Override
  public void setColorFilter(ColorFilter cf) {
    fillPaint.setColorFilter(cf);
    invalidateSelf();
  }

  @Override
  public int getOpacity() {
    return PixelFormat.TRANSLUCENT;
  }

  /** Current glass tint alpha 0..255 (tests / diagnostics). */
  int tintAlpha() {
    return tintAlpha;
  }

  /** Current Drawable-level alpha factor 0..255 (tests / diagnostics). */
  int drawableAlpha() {
    return drawableAlpha;
  }

  private static float luminance(int color) {
    return (0.2126f * ((color >> 16) & 0xFF)
            + 0.7152f * ((color >> 8) & 0xFF)
            + 0.0722f * (color & 0xFF))
        / 255f;
  }
}
