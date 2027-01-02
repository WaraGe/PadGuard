// SPDX-License-Identifier: GPL-3.0-only
package dev.warage.padguard;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.ScrollView;

/**
 * Wraps the floating Liquid Glass tab bar and slides it out of the way while the page scrolls
 * down (v0.1.11 auto-hide + animation speed, read live from the shared "ui" preferences).
 *
 * <p>v0.2.3 (real-device feedback \"블러 빼고 선명한 반투명 유리\"): the v1.2.x frosted backdrop —
 * the RenderNode snapshot + {@code RenderEffect.createBlurEffect} blur layer that used to sit
 * behind the dock — was <b>removed</b>. The bar is now a crisp translucent crystal with a
 * specular rim and lens glint drawn by {@link LiquidGlassTabBar} itself (glass piece only, no
 * shader, no gradient, no blur). This wrapper now only owns the scroll auto-hide animation and
 * stays safe on every API level (no RenderEffect call remains).
 */
final class GlassDock {
  static View wrap(ScrollView page, View bar, int insetDp) {
    FrameLayout dock = new FrameLayout(page.getContext());
    // v1.0.2 (real-device report #17310): the floating bar's 4dp elevation shadow and its
    // 1.07× grabbed pill draw OUTSIDE the capsule bounds. A FrameLayout clips its children by
    // default, which cut the shadow and the magnified pill off; the dock and its parent frame
    // now let the bar draw past its bounds (parity with PayCal GlassDock.wrap).
    dock.setClipChildren(false);
    dock.setClipToPadding(false);
    dock.addView(bar, -1, -1);
    final Context context = page.getContext();
    page.setOnScrollChangeListener(
        new View.OnScrollChangeListener() {
          int travel;
          boolean hidden;

          public void onScrollChange(View v, int x, int y, int oldX, int oldY) {
            int delta = y - oldY;
            if (Integer.signum(delta) != Integer.signum(travel)) travel = 0;
            travel += delta;
            // v0.1.12: null-safe accessibility lookup (a device without an AccessibilityManager
            // must not crash the scroll listener; no service = no touch exploration = auto-hide
            // allowed).
            AccessibilityManager am =
                v.getContext().getSystemService(AccessibilityManager.class);
            boolean accessible = am != null && am.isTouchExplorationEnabled();
            // v0.1.11: the auto-hide switch and animation speed are read live from the shared
            // "ui" preferences, so changing them in Settings applies without restarting the
            // screen.
            Lang.Store store = uiStore(context);
            boolean autoHide = DockMotion.autoHideFromStore(store);
            int speed = DockMotion.speedFromStore(store);
            float d = v.getResources().getDisplayMetrics().density;
            boolean hide =
                DockMotion.shouldHide(
                    autoHide, accessible, y, d, v.canScrollVertically(1), travel, hidden);
            if (hide == hidden || dock.getHeight() == 0) return;
            hidden = hide;
            travel = 0;
            dock
                .animate()
                .translationY(hide ? dock.getHeight() + 32 * d : 0)
                .setDuration(
                    hide
                        ? DockMotion.hideDurationMs(speed)
                        : DockMotion.showDurationMs(speed))
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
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

  /**
   * v0.2.3: updates the dock glass transparency live. Walks the view tree and hands the percent
   * to the {@link LiquidGlassTabBar} (and any legacy {@code LiquidGlassDrawable} dock surface).
   * There is no blur backdrop to update any more.
   */
  static void setDockPercent(View root, int percent) {
    if (root instanceof ViewGroup) {
      ViewGroup group = (ViewGroup) root;
      for (int i = 0; i < group.getChildCount(); i++) {
        setDockPercent(group.getChildAt(i), percent);
      }
    }
    if (root instanceof LiquidGlassTabBar) {
      ((LiquidGlassTabBar) root).setDockPercent(percent);
    }
  }
}
