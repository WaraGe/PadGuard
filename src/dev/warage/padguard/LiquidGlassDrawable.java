// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — Liquid Glass drawable (v1.2.1 clear-glass pass):
// • 0% = opaque, 100% = genuinely clear glass: tint, sheen, bounce and gloss all reach alpha 0,
//   leaving only a thin specular rim and an outside-only soft shadow;
// • the drop shadow is clipped OUT of the glass shape (Canvas.clipOutPath) so it can never tint
//   the glass interior grey;
// • dock surfaces (capsule + indicator) and card surfaces (cards + dialogs) follow two separate
//   transparency preferences (GlassLevel.DOCK_KEY / GlassLevel.CARD_KEY).
// Pure Android API, zero external dependencies. onDraw() allocates nothing.
package dev.warage.padguard;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;

/**
 * One Drawable for every Liquid Glass surface: the floating bottom capsule navigation bar, its
 * sliding selection indicator, cards and the update popup. API 28–30 use the clean translucent
 * gradient fallback; API 31+ may add hardware blur (GlassDock, scaled down to nothing at 100%);
 * API 33+ adds a subtle RuntimeShader gloss and falls back silently if the shader cannot be
 * created.
 *
 * <p>v1.2.1: dock kinds read {@link GlassLevel#DOCK_KEY} (migrating the v1.2 {@code glass} value),
 * card/dialog kinds read {@link GlassLevel#CARD_KEY}, so moving one slider never changes the
 * other. {@link #setTransparencyPercent(int)} updates only this drawable's own kind live while
 * dragging.
 */
public final class LiquidGlassDrawable extends Drawable {
  private static final String AGSL_GLOSS =
      "uniform float2 size;\n"
          + "uniform float strength;\n"
          + "half4 main(float2 p) {\n"
          + "  float y = clamp(p.y / max(size.y, 1.0), 0.0, 1.0);\n"
          + "  float sheen = smoothstep(0.0, 0.035, y) * (1.0 - smoothstep(0.035, 0.20, y));\n"
          + "  float bounce = smoothstep(0.88, 0.99, y);\n"
          + "  float a = (sheen * 0.11 + bounce * 0.045) * strength;\n"
          + "  return half4(a, a, a, a);\n"
          + "}\n";

  private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint bouncePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint glossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF rect = new RectF();
  private final RectF innerRect = new RectF();
  private final RectF shadowRect = new RectF();
  private final Path outerPath = new Path();

  private final float density;
  private final float radius;
  private final int kind;
  private final int tintColor;
  private final int shadowPad;
  private int percent;
  private int tintAlpha;
  private int sheenAlpha;
  private int bounceAlpha;
  private Shader glossShader;
  private boolean runtimeGloss;

  private LiquidGlassDrawable(Context c, int kind, int tintColor, int percent, float radiusPx) {
    Context app = c.getApplicationContext() == null ? c : c.getApplicationContext();
    this.density = app.getResources().getDisplayMetrics().density;
    this.kind = kind;
    this.tintColor = tintColor;
    this.percent = GlassLevel.clamp(percent);
    this.tintAlpha = GlassLevel.alphaFor(kind, this.percent);
    this.radius = radiusPx;
    // Deeper multi-layer shadow needs a little more room inside the view bounds.
    this.shadowPad = Math.max(2, Math.round(6f * density));
    fillPaint.setStyle(Paint.Style.FILL);
    highlightPaint.setStyle(Paint.Style.FILL);
    bouncePaint.setStyle(Paint.Style.FILL);
    borderPaint.setStyle(Paint.Style.STROKE);
    borderPaint.setStrokeWidth(Math.max(1f, density * 0.75f));
    edgePaint.setStyle(Paint.Style.STROKE);
    edgePaint.setStrokeWidth(Math.max(1f, density * 0.75f));
    shadowPaint.setStyle(Paint.Style.FILL);
    glossPaint.setStyle(Paint.Style.FILL);
    setupRuntimeShader();
  }

  /** Floating capsule navigation bar: dock scope, follows the dock transparency slider. */
  public static LiquidGlassDrawable capsule(Context c) {
    return create(c, GlassLevel.KIND_DOCK, 999f * c.getResources().getDisplayMetrics().density);
  }

  /** Sliding selection pill inside the capsule bar: dock scope. */
  public static LiquidGlassDrawable indicator(Context c) {
    return create(
        c, GlassLevel.KIND_INDICATOR, 999f * c.getResources().getDisplayMetrics().density);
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

  /** Card surface: card scope, readable glass with a 22dp corner radius (mirrors Views.card). */
  public static LiquidGlassDrawable card(Context c) {
    return create(c, GlassLevel.KIND_CARD, 22f * c.getResources().getDisplayMetrics().density);
  }

  private static LiquidGlassDrawable create(Context c, int kind, float radiusPx) {
    int base =
        c.getColor(kind == GlassLevel.KIND_INDICATOR ? R.color.op_primary_container : R.color.op_surface);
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
    if (rect.width() > 0 && rect.height() > 0) buildShaders();
    invalidateSelf();
  }

  private void setupRuntimeShader() {
    runtimeGloss = false;
    glossShader = null;
    if (Build.VERSION.SDK_INT < 33) return;
    try {
      RuntimeShader shader = new RuntimeShader(AGSL_GLOSS);
      shader.setFloatUniform("strength", tintAlpha / 255f);
      glossPaint.setShader(shader);
      glossShader = shader;
      runtimeGloss = true;
    } catch (Throwable ignored) {
      runtimeGloss = false;
      glossShader = null;
      glossPaint.setShader(null);
    }
  }

  @Override
  protected void onBoundsChange(Rect bounds) {
    int w = bounds.width();
    int h = bounds.height();
    if (w <= 0 || h <= 0) return;
    // Leave a few dp inside the view bounds for the soft multi-layer outer shadow.
    float pad = shadowPad;
    rect.set(
        bounds.left + pad,
        bounds.top + pad * 0.55f,
        bounds.right - pad,
        bounds.bottom - pad);
    if (rect.width() <= 0 || rect.height() <= 0) {
      rect.set(bounds);
    }
    float r = Math.min(radius, Math.min(rect.width(), rect.height()) * 0.5f);
    outerPath.reset();
    outerPath.addRoundRect(rect, r, r, Path.Direction.CW);
    buildShaders();
  }

  /** Builds every gradient/shader from the current rect and tint alpha (never called from draw). */
  private void buildShaders() {
    boolean light = luminance(tintColor) > 0.62f;
    float op = tintAlpha / 255f;

    // Multi-stop glass tint: bright top, tint body, deeper bottom for more depth. Every stop
    // carries tintAlpha, so at 100% (alpha 0) the whole fill disappears.
    int top = withAlpha(mix(tintColor, Color.WHITE, light ? 0.10f : 0.055f), tintAlpha);
    int mid = withAlpha(tintColor, tintAlpha);
    // Depth comes from the darker colour stops, never from extra alpha: 0% stays fully opaque
    // (alpha 255) and 100% stays fully clear (alpha 0) at every stop.
    int low = withAlpha(mix(tintColor, Color.BLACK, light ? 0.05f : 0.17f), tintAlpha);
    int bottom = withAlpha(mix(tintColor, Color.BLACK, light ? 0.07f : 0.22f), tintAlpha);
    fillPaint.setShader(
        new LinearGradient(
            rect.left, rect.top, rect.left, rect.bottom,
            new int[] {top, mid, low, bottom},
            new float[] {0f, 0.42f, 0.82f, 1f}, Shader.TileMode.CLAMP));

    // Top sheen and bottom bounce fade out with the tint: no milky highlight at 100%.
    sheenAlpha = Math.round((light ? 0x5C : 0x16) * op);
    bounceAlpha = Math.round((light ? 0x2E : 0x1C) * op);
    highlightPaint.setShader(
        new LinearGradient(
            rect.left, rect.top, rect.left, rect.top + rect.height() * 0.20f,
            withAlpha(0xFFFFFFFF, sheenAlpha), 0x00FFFFFF, Shader.TileMode.CLAMP));
    bouncePaint.setShader(
        new LinearGradient(
            rect.left, rect.bottom, rect.left, rect.bottom - rect.height() * 0.18f,
            withAlpha(0xFFFFFFFF, bounceAlpha), 0x00FFFFFF, Shader.TileMode.CLAMP));

    // Thin specular rim: always visible, even at 100% clear glass.
    float rimW = Math.max(1f, density * 0.75f);
    borderPaint.setStrokeWidth(rimW);
    edgePaint.setStrokeWidth(rimW);
    innerRect.set(rect);
    float half = rimW * 0.5f;
    innerRect.inset(half, half);
    int specA = light ? 0xF2FFFFFF : 0xCCFFFFFF;
    int specB = light ? 0x8CFFFFFF : 0x55FFFFFF;
    int specC = light ? 0x2EFFFFFF : 0x26FFFFFF;
    borderPaint.setShader(
        new LinearGradient(
            innerRect.left, innerRect.top, innerRect.right, innerRect.bottom,
            new int[] {specA, specB, specC}, new float[] {0f, 0.52f, 1f},
            Shader.TileMode.CLAMP));
    // Edge shading gives the clear glass a contour on a light background (top-left stays
    // transparent so the white specular highlight reads as the lit edge). Dark mode uses a
    // faint white lower edge instead.
    int edgeA = light ? 0x0012202C : 0x00FFFFFF;
    int edgeB = light ? 0x0012202C : 0x14FFFFFF;
    int edgeC = light ? 0x4712202C : 0x40FFFFFF;
    edgePaint.setShader(
        new LinearGradient(
            innerRect.left, innerRect.top, innerRect.right, innerRect.bottom,
            new int[] {edgeA, edgeB, edgeC}, new float[] {0f, 0.55f, 1f},
            Shader.TileMode.CLAMP));

    shadowPaint.setColor(0xFF000000);

    if (runtimeGloss && glossShader != null) {
      try {
        ((RuntimeShader) glossShader).setFloatUniform("size", rect.width(), rect.height());
        ((RuntimeShader) glossShader).setFloatUniform("strength", op);
      } catch (Throwable ignored) {
        runtimeGloss = false;
        glossPaint.setShader(null);
      }
    }
  }

  @Override
  public void draw(Canvas canvas) {
    if (rect.width() <= 0 || rect.height() <= 0) return;
    float r = Math.min(radius, Math.min(rect.width(), rect.height()) * 0.5f);
    float d = density;

    // 1) Soft outer shadow: five cheap translucent layers for a deeper, smoother drop shadow.
    //    Clipped OUT of the glass shape so no shadow is ever painted under the glass (which
    //    used to tint the translucent interior grey). The path is preallocated in onBoundsChange.
    canvas.save();
    canvas.clipOutPath(outerPath);
    for (int i = 5; i >= 1; i--) {
      float grow = i * d * 0.62f;
      float drop = d * 1.1f + i * d * 0.48f;
      shadowRect.set(
          rect.left - grow * 0.32f,
          rect.top + drop,
          rect.right + grow * 0.32f,
          rect.bottom + drop + grow * 0.42f);
      shadowPaint.setAlpha(Math.max(3, 20 / i));
      canvas.drawRoundRect(shadowRect, r + grow, r + grow, shadowPaint);
    }
    // Contact shadow hugging the glass edge.
    shadowRect.set(rect.left, rect.top + d * 0.6f, rect.right, rect.bottom + d * 0.6f);
    shadowPaint.setAlpha(26);
    canvas.drawRoundRect(shadowRect, r, r, shadowPaint);
    canvas.restore();

    if (tintAlpha > 0) {
      // 2) Translucent multi-stop tint.
      canvas.drawRoundRect(rect, r, r, fillPaint);

      // 3) Top sheen + subtle bottom bounce specular highlights (scaled with the tint).
      if (sheenAlpha > 0) canvas.drawRoundRect(rect, r, r, highlightPaint);
      if (bounceAlpha > 0) canvas.drawRoundRect(rect, r, r, bouncePaint);

      // 4) API 33+ RuntimeShader gloss (safe fallback: skip when unavailable).
      if (runtimeGloss && glossPaint.getShader() != null) {
        try {
          canvas.drawRoundRect(rect, r, r, glossPaint);
        } catch (Throwable t) {
          runtimeGloss = false;
          glossPaint.setShader(null);
        }
      }
    }

    // 5) Sub-1dp gradient specular inner rim + edge contour (kept at 100% clear glass).
    float rimHalf = borderPaint.getStrokeWidth() * 0.5f;
    canvas.drawRoundRect(innerRect, Math.max(0f, r - rimHalf), Math.max(0f, r - rimHalf),
        borderPaint);
    canvas.drawRoundRect(innerRect, Math.max(0f, r - rimHalf), Math.max(0f, r - rimHalf),
        edgePaint);
  }

  @Override
  public void setAlpha(int alpha) {
    fillPaint.setAlpha(Math.max(0, Math.min(255, alpha)));
    invalidateSelf();
  }

  @Override
  public int getAlpha() {
    return fillPaint.getAlpha();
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

  /** Whether the API 33+ RuntimeShader gloss is active (tests / diagnostics). */
  public boolean hasRuntimeGloss() {
    return runtimeGloss;
  }

  /** Current glass tint alpha 0..255 (tests / diagnostics). */
  int tintAlpha() {
    return tintAlpha;
  }

  private static int withAlpha(int color, int alpha) {
    return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0x00FFFFFF);
  }

  private static int mix(int a, int b, float f) {
    float t = Math.max(0f, Math.min(1f, f));
    int ar = (a >> 16) & 0xFF;
    int ag = (a >> 8) & 0xFF;
    int ab = a & 0xFF;
    int br = (b >> 16) & 0xFF;
    int bg = (b >> 8) & 0xFF;
    int bb = b & 0xFF;
    int r = Math.round(ar + (br - ar) * t);
    int g = Math.round(ag + (bg - ag) * t);
    int bl = Math.round(ab + (bb - ab) * t);
    return 0xFF000000 | (r << 16) | (g << 8) | bl;
  }

  private static float luminance(int color) {
    return (0.2126f * ((color >> 16) & 0xFF)
            + 0.7152f * ((color >> 8) & 0xFF)
            + 0.0722f * (color & 0xFF))
        / 255f;
  }
}
