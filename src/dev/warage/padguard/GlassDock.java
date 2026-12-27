// SPDX-License-Identifier: GPL-3.0-only
package dev.warage.padguard;

import android.content.Context;
import android.graphics.*;

import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ScrollView;

/**
 * v1.2.1: blurs only the strip behind the dock, and only while the dock is translucent. The
 * blur strength follows the dock transparency slider (the card slider never touches it); at 100%
 * clear transparency the backdrop layer draws nothing at all, so the page behind the dock shows
 * crisp and unblurred. Never captures the dock itself.
 */
final class GlassDock {
  static View wrap(ScrollView page, View bar, int insetDp) {
    FrameLayout dock = new FrameLayout(page.getContext());
    float d = page.getResources().getDisplayMetrics().density;
    if (Build.VERSION.SDK_INT >= 31) {
      dock.addView(new Backdrop(page, d * insetDp), -1, -1);
    }
    dock.addView(bar, -1, -1);
    final Context context = page.getContext();
    page.setOnScrollChangeListener(new View.OnScrollChangeListener() {
      int travel;
      boolean hidden;
      public void onScrollChange(View v, int x, int y, int oldX, int oldY) {
        if (!hidden) dock.getChildAt(0).invalidate();
        int delta = y - oldY;
        if (Integer.signum(delta) != Integer.signum(travel)) travel = 0;
        travel += delta;
        // v0.1.12: null-safe accessibility lookup (a device without an AccessibilityManager must
        // not crash the scroll listener; no service = no touch exploration = auto-hide allowed).
        android.view.accessibility.AccessibilityManager am =
            v.getContext().getSystemService(android.view.accessibility.AccessibilityManager.class);
        boolean accessible = am != null && am.isTouchExplorationEnabled();
        // v0.1.11: the auto-hide switch and animation speed are read live from the shared "ui"
        // preferences, so changing them in Settings applies without restarting the screen.
        Lang.Store store = uiStore(context);
        boolean autoHide = DockMotion.autoHideFromStore(store);
        int speed = DockMotion.speedFromStore(store);
        boolean hide = DockMotion.shouldHide(
            autoHide, accessible, y, d, v.canScrollVertically(1), travel, hidden);
        if (hide == hidden || dock.getHeight() == 0) return;
        hidden = hide;
        travel = 0;
        dock.getChildAt(0).invalidate();
        dock.animate().translationY(hide ? dock.getHeight()+32*d : 0)
            .setDuration(hide ? DockMotion.hideDurationMs(speed) : DockMotion.showDurationMs(speed))
            .setInterpolator(new android.view.animation.DecelerateInterpolator())
            .setUpdateListener(a -> dock.getChildAt(0).invalidate()).start();
      }
    });
    return dock;
  }

  /** v0.1.11: shared "ui" preferences exposed through the pure-Java DockMotion store seam. */
  private static Lang.Store uiStore(final Context c) {
    final android.content.SharedPreferences p =
        c.getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
    return new Lang.Store() {
      @Override
      public String read(String key, String fallback) {
        return SafePrefs.text(p, key, fallback);
      }

      @Override
      public void write(String key, String value) {
        p.edit().putString(key, value).apply();
      }
    };
  }

  /** Live-updates the dock backdrop blur while the dock transparency slider is dragged. */
  static void setDockPercent(View root, int percent) {
    if (root instanceof ViewGroup) {
      ViewGroup group = (ViewGroup) root;
      for (int i = 0; i < group.getChildCount(); i++) {
        setDockPercent(group.getChildAt(i), percent);
      }
      return;
    }
    if (root instanceof Backdrop) ((Backdrop) root).setPercent(percent);
  }

  private static final class Backdrop extends View {
    final ScrollView page;
    final float inset;
    final float baseBlur;
    final int[] src = new int[2], dst = new int[2];
    final Path mask = new Path();
    final RenderNode node = new RenderNode("Dock backdrop");
    int percent;
    float blurPx;

    Backdrop(ScrollView page, float inset) {
      super(page.getContext());
      this.page = page;
      this.inset = inset;
      this.baseBlur = 11 * getResources().getDisplayMetrics().density;
      this.percent = readDockPercent(getContext());
      applyPercent();
      setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private static int readDockPercent(Context c) {
      try {
        android.content.SharedPreferences p =
            c.getSharedPreferences(GlassLevel.PREFS, Context.MODE_PRIVATE);
        return GlassLevel.dockPercent(
            SafePrefs.text(p, GlassLevel.DOCK_KEY, null),
            SafePrefs.text(p, GlassLevel.KEY, null));
      } catch (RuntimeException e) {
        return GlassLevel.DEFAULT_DOCK_PERCENT;
      }
    }

    void setPercent(int percent) {
      int p = GlassLevel.clamp(percent);
      if (p == this.percent) return;
      this.percent = p;
      applyPercent();
      invalidate();
    }

    /** Blur fades out with opacity and is exactly off at 100% clear transparency. */
    private void applyPercent() {
      float op = (GlassLevel.MAX_PERCENT - percent) / 100f;
      blurPx = percent >= GlassLevel.MAX_PERCENT ? 0f : baseBlur * (float) Math.pow(op, 1.6f);
      if (blurPx < 0.6f) blurPx = 0f;
      if (Build.VERSION.SDK_INT >= 31) {
        node.setRenderEffect(
            blurPx > 0f
                ? RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                : null);
      }
    }

    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
      mask.reset();
      mask.addRoundRect(inset, inset, w-inset, h-inset, h/2f, h/2f, Path.Direction.CW);
      node.setPosition(0,0,w,h);
    }

    protected void onDraw(Canvas c) {
      // 100% clear (or near it): no blur, no backing layer — the page behind shows through.
      if (percent >= GlassLevel.MAX_PERCENT || blurPx <= 0f) return;
      if (!c.isHardwareAccelerated() || !page.isLaidOut()) return;
      page.getLocationInWindow(src);
      getLocationInWindow(dst);
      Canvas layer = node.beginRecording();
      try {
        layer.translate(src[0]-dst[0], src[1]-dst[1]-page.getScrollY());
        page.draw(layer);
      } finally {
        node.endRecording();
      }
      c.save();
      c.clipPath(mask);
      c.drawRenderNode(node);
      c.restore();
    }
  }
}
