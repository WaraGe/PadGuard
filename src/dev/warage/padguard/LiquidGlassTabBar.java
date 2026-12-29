// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.3 native Android Liquid Glass floating tab bar (pure Android Java, no new deps).
package dev.warage.padguard;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * PadGuard v0.2.3 — <b>native Android Liquid Glass floating tab bar</b> (orderly rewrite of the
 * {@code rn-liquid-glass-bottom-tabs} interaction in pure Android Java, zero new dependencies,
 * zero new permissions).
 *
 * <h3>Shape — concentric radius formula</h3>
 * <ul>
 *   <li>Floating capsule: {@code marginHorizontal 18dp}, {@code marginBottom 14dp(+ nav inset)},
 *       height {@code 56dp}, outer radius {@code 28dp}, inner padding {@code 4dp}.</li>
 *   <li>Sliding selection pill: radius {@code 24dp = 28 − 4} ({@link UiTokens#concentric}).</li>
 *   <li><b>All-translucent selection pill</b> (v0.2.3 real-device feedback: "전체 다 반투명으로
 *       가자"): no opaque white/black inverted pill. The selected pill is one step denser
 *       translucent crystal glass (light 0x1A~0x24 black · dark 0x30~0x42 white) with a white
 *       rim and a top lens highlight; the selected tab text/icon is solid (light #111111 ·
 *       dark #FFFFFF) and unselected ones sit at 55% alpha.</li>
 * </ul>
 *
 * <h3>Drag interaction ({@link #onTouchEvent})</h3>
 * <ul>
 *   <li>Pressing the bar scales the pill to {@link TabBarMath#GRAB_SCALE} (1.07, inside the
 *       1.06~1.08 window the user asked for) with a haptic tick.</li>
 *   <li>Dragging left/right moves the pill continuously with the finger
 *       ({@link TabBarMath#dragPosition}); tabs passing under the pill react elastically
 *       ({@link TabBarMath#elasticScale}).</li>
 *   <li>Releasing snaps to the nearest tab with a spring ({@link TabBarMath#snapValue}), ticks
 *       haptically and selects it; a plain tap switches immediately.</li>
 * </ul>
 *
 * <h3>Glass — crisp translucent crystal, 0% gradient, no blur</h3>
 * <p>v0.2.3 real-device feedback (user wording: \"블러 빼고 선명한 반투명 유리 + 쨍한 선택 알약 …
 * 아이폰 유리 특유의 반짝이는 테두리/렌즈 느낌\"): the frosted {@code RenderEffect} blur was
 * removed from the bottom bar. The bar is now a <b>sharp translucent solid-fill crystal glass</b>
 * with an iPhone-style <b>specular rim highlight</b> (a thin bright top arc, a crisp hairline
 * outline and a small lens glint) drawn <b>only inside the capsule / pill glass shapes</b> — the
 * app canvas, cards and dialogs stay pure solid {@code #FFFFFF}/{@code #000000} with 0% gradient.
 *
 * <ul>
 *   <li><b>Tier 1 — crystal translucent</b> (hardware accelerated): low-alpha translucent solid
 *       capsule fill + 1.35dp specular rim highlight + 1dp hairline + lens glint; the selected
 *       pill is a denser translucent glass of the same family. No shader, no gradient, no blur.</li>
 *   <li><b>Tier 0 — opaque fallback</b> (software rendering): opaque solid surface fill + 1dp
 *       hairline + a slightly darker solid pill (never a shader or gradient).</li>
 * </ul>
 */
public final class LiquidGlassTabBar extends LinearLayout {

  /** Called when the user selects a tab by tap or drag-release. */
  public interface OnTabSelectedListener {
    void onTabSelected(int index);
  }

  private final String[] tabIds;
  private final String[] labels;
  private final int[] icons;
  private final int count;
  private final boolean dark;
  private final float density;
  private final int padPx;
  private final int outerRadiusPx;
  private final int pillRadiusPx;

  private final PillDrawable barDrawable = new PillDrawable();
  private final LinearLayout[] cells;
  private final ImageView[] iconViews;
  private final TextView[] labelViews;

  private final int colorSelectedFg;
  private final int colorUnselected;
  private final int colorHairline;
  /** Solid ink used by the selected-pill text/icons (light #111111 · dark #FFFFFF). */
  private static final int LIGHT_INK = 0xFF111111;
  private static final int DARK_INK = 0xFFFFFFFF;

  private int dockPercent;
  private int glassTier;

  private OnTabSelectedListener listener;
  private int selectedIndex;
  private float pillPos;
  private float pillScale = 1f;
  private boolean grabbed;
  private boolean dragging;
  /** v0.2.6: a multi-touch / cancel gesture is dead until the next ACTION_DOWN. */
  private boolean gestureCancelled;
  /** v0.2.7: uptime of the last drag-boundary tick (0 = none yet this gesture), 45 ms throttle. */
  private long lastBoundaryTickMs;
  private float downX;
  private float downY;
  private final int touchSlop;
  private ValueAnimator snapAnim;
  private ValueAnimator scaleAnim;
  private final android.content.SharedPreferences prefs;

  public LiquidGlassTabBar(
      Context c,
      String[] tabIds,
      String[] labels,
      int[] icons,
      int initialIndex,
      int dockPercent,
      OnTabSelectedListener listener) {
    super(c);
    if (c == null) throw new IllegalArgumentException("context == null");
    this.tabIds = tabIds == null ? new String[0] : tabIds;
    this.labels = labels == null ? new String[0] : labels;
    this.icons = icons == null ? new int[0] : icons;
    int n = Math.min(this.labels.length, this.icons.length);
    if (this.tabIds.length > 0) n = Math.min(n, this.tabIds.length);
    this.count = Math.max(0, n);
    this.listener = listener;

    this.dark = ThemePreference.dark(c);
    this.density = c.getResources().getDisplayMetrics().density;
    this.padPx = dp(UiTokens.TAB_PADDING_DP);
    this.outerRadiusPx = dp(UiTokens.TAB_OUTER_RADIUS_DP);
    this.pillRadiusPx = dp(UiTokens.tabPillRadiusDp()); // 28 − 4 = 24dp concentric
    this.dockPercent = GlassLevel.clamp(dockPercent);
    this.glassTier = UiTokens.glassTier(Build.VERSION.SDK_INT, isHardwareAccelerated(), false);
    // v0.2.3 all-translucent feedback: selected = crisp solid ink, unselected = 55% alpha.
    this.colorSelectedFg = dark ? DARK_INK : LIGHT_INK;
    this.colorUnselected = (0x8C << 24) | ((dark ? 0xFFFFFF : 0x111111) & 0x00FFFFFF);
    this.colorHairline = UiTokens.hairline(dark);
    this.touchSlop = Math.max(1, android.view.ViewConfiguration.get(c).getScaledTouchSlop());
    this.prefs = c.getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);

    setOrientation(HORIZONTAL);
    setGravity(Gravity.CENTER_VERTICAL);
    setClipChildren(false);
    setClipToPadding(false);
    setWillNotDraw(false);
    setClickable(true);
    setFocusable(true);
    setFocusableInTouchMode(false);
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    setBackground(barDrawable);
    // Floating bar elevation: the only 4dp elevation in the app (cards stay 0dp + hairline).
    if (Build.VERSION.SDK_INT >= 21) {
      setElevation(dp(UiTokens.ELEVATION_FLOATING_DP));
      setOutlineProvider(
          new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
              int w = Math.max(0, view.getWidth());
              int h = Math.max(0, view.getHeight());
              if (w > 0 && h > 0) {
                outline.setRoundRect(0, 0, w, h, Math.min(outerRadiusPx, h / 2f));
              }
            }
          });
    }
    setContentDescription(Lang.t("tab_bar_desc"));

    setPadding(padPx, padPx, padPx, padPx);
    cells = new LinearLayout[count];
    iconViews = new ImageView[count];
    labelViews = new TextView[count];

    for (int i = 0; i < count; i++) {
      final int index = i;
      LinearLayout cell = new LinearLayout(c);
      cell.setOrientation(VERTICAL);
      cell.setGravity(Gravity.CENTER);
      cell.setClickable(true);
      cell.setFocusable(true);
      cell.setClipChildren(false);
      cell.setClipToPadding(false);

      ImageView icon = new ImageView(c);
      icon.setImageResource(icons[i]);
      icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
      LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(UiTokens.TAB_ICON_DP), dp(UiTokens.TAB_ICON_DP));
      cell.addView(icon, ilp);

      TextView label = new TextView(c);
      label.setText(labels[i]);
      Views.textSize(label, Views.LABEL);
      label.setTypeface(Views.medium());
      label.setSingleLine(true);
      label.setEllipsize(TextUtils.TruncateAt.END);
      label.setGravity(Gravity.CENTER);
      label.setIncludeFontPadding(false);
      LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
      tlp.setMargins(0, dp(2), 0, 0);
      cell.addView(label, tlp);

      // Accessibility click path (TalkBack): normal touch is handled by onTouchEvent below.
      cell.setOnClickListener(v -> selectFromUser(index));

      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -1, 1f);
      addView(cell, clp);
      cells[i] = cell;
      iconViews[i] = icon;
      labelViews[i] = label;
    }

    selectedIndex = count == 0 ? 0 : Math.max(0, Math.min(count - 1, initialIndex));
    pillPos = selectedIndex;
    updateColors();
    updateCellScales();
  }

  /** dp → px. */
  private int dp(float v) {
    return Math.round(v * density);
  }

  /** v0.2.3: the Settings dock animation speed (50%~200%) still scales snap / grab durations. */
  private long scaledDuration(long baseMs) {
    int speed = DockMotion.DEFAULT_SPEED;
    try {
      Lang.Store store =
          new Lang.Store() {
            @Override
            public String read(String key, String fallback) {
              return SafePrefs.text(prefs, key, fallback);
            }

            @Override
            public void write(String key, String value) {
              prefs.edit().putString(key, value).apply();
            }
          };
      speed = DockMotion.speedFromStore(store);
    } catch (RuntimeException ignored) {
    }
    return Math.max(1L, Math.round(baseMs * 100.0 / Math.max(1, speed)));
  }

  /** The currently selected tab index. */
  public int getSelectedIndex() {
    return selectedIndex;
  }

  /** Current fractional pill position (may be mid-drag or mid-snap). */
  public float pillPosition() {
    return pillPos;
  }

  /** Current pill scale (1.0 idle, 1.07 while grabbed). */
  public float pillScale() {
    return pillScale;
  }

  /** Current glass tier ({@link UiTokens#GLASS_TRANSLUCENT} or {@link UiTokens#GLASS_OPAQUE_FALLBACK}). */
  public int glassTier() {
    return glassTier;
  }

  /** Tab id at {@code index} or "" when out of range. */
  public String tabIdAt(int index) {
    return index >= 0 && index < tabIds.length ? tabIds[index] : "";
  }

  /**
   * v0.2.4 audit fix: {@code isHardwareAccelerated()} is false before the view is attached to a
   * window, so the constructor always picked the opaque fallback on a hardware-accelerated
   * device and the crystal glass only appeared after moving the transparency slider. Recompute
   * the tier when the bar is attached (and whenever visibility changes) so crystal glass is
   * drawn from the first frame.
   */
  private void refreshGlassTier() {
    int tier = UiTokens.glassTier(Build.VERSION.SDK_INT, isHardwareAccelerated(), false);
    if (tier != glassTier) {
      glassTier = tier;
      barDrawable.invalidateSelf();
    }
    invalidate();
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    refreshGlassTier();
  }

  @Override
  protected void onVisibilityChanged(View changedView, int visibility) {
    super.onVisibilityChanged(changedView, visibility);
    if (visibility == VISIBLE && isAttachedToWindow()) refreshGlassTier();
  }

  /**
   * Live dock transparency update from the Settings slider (0 = opaque, 100 = clear glass with
   * only the rim highlight). Recomputes the tier for the current rendering mode.
   */
  public void setDockPercent(int percent) {
    int p = GlassLevel.clamp(percent);
    int tier = UiTokens.glassTier(Build.VERSION.SDK_INT, isHardwareAccelerated(), false);
    if (p == dockPercent && tier == glassTier) return;
    dockPercent = p;
    glassTier = tier;
    barDrawable.invalidateSelf();
  }

  /**
   * External selection sync (called after a programmatic tab change / re-render). Does not invoke
   * the listener.
   */
  public void setSelectedIndex(int index, boolean animate) {
    if (count == 0) return;
    int target = Math.max(0, Math.min(count - 1, index));
    selectedIndex = target;
    updateColors();
    if (!animate) {
      cancelSnap();
      pillPos = target;
      updateCellScales();
      barDrawable.invalidateSelf();
    } else {
      animateSnapTo(target);
    }
  }

  private void selectFromUser(int index) {
    if (count == 0) return;
    int target = Math.max(0, Math.min(count - 1, index));
    boolean changed = target != selectedIndex;
    selectedIndex = target;
    updateColors();
    animateSnapTo(target);
    if (changed && listener != null) listener.onTabSelected(target);
  }

  // ---------------------------------------------------------------- touch / drag

  @Override
  public boolean onInterceptTouchEvent(MotionEvent ev) {
    // The bar owns all gestures on itself so a drag never turns into a child click.
    return true;
  }

  @Override
  public boolean onTouchEvent(MotionEvent ev) {
    if (count == 0) return super.onTouchEvent(ev);
    switch (ev.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        downX = ev.getX();
        downY = ev.getY();
        dragging = false;
        gestureCancelled = false;
        lastBoundaryTickMs = 0L;
        grabbed = !Float.isNaN(downX) && !Float.isNaN(downY)
            && !Float.isInfinite(downX) && !Float.isInfinite(downY);
        cancelSnap();
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        animatePillScale(TabBarMath.grabScale(grabbed));
        updateCellScales();
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        return true;
      case MotionEvent.ACTION_MOVE: {
        if (gestureCancelled) return true;
        float x = ev.getX();
        float dx = x - downX;
        float dy = ev.getY() - downY;
        if (Float.isNaN(x) || Float.isNaN(dy)) return true;
        boolean wasDragging = dragging;
        if (!dragging
            && TabBarMath.exceedsSlop(downX, x, touchSlop)
            && Math.abs(dx) >= Math.abs(dy)) {
          dragging = true;
          performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
        if (dragging) {
          float prev = pillPos;
          float next = TabBarMath.dragPosition(x, getWidth(), count, padPx);
          if (next != pillPos) {
            // v0.2.7 (PadFont v1.3.0 cross-patch): a light CLOCK_TICK only when the dragged
            // pill really crosses into another tab slot (floor change), throttled to 45 ms.
            // Moving inside the same slot no longer fires a tick on every move. The move that
            // starts the drag already ticked once, so the first jump to the finger never adds a
            // second CLOCK_TICK in the same frame (double-tick fix).
            if (wasDragging) {
              int crossed = TabBarMath.crossedBoundary(prev, next);
              long now = SystemClock.uptimeMillis();
              if (crossed >= 1 && TabBarMath.boundaryHapticDue(lastBoundaryTickMs, now)) {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                lastBoundaryTickMs = now;
              }
            }
            pillPos = next;
            updateCellScales();
            barDrawable.invalidateSelf();
          }
        }
        return true;
      }
      case MotionEvent.ACTION_UP: {
        grabbed = false;
        animatePillScale(TabBarMath.grabScale(false));
        int target;
        if (gestureCancelled) {
          // v0.2.6: after a second finger lifted (ACTION_POINTER_UP) the remaining pointer's UP
          // must not pick a tab: snap back to the current tab and change nothing.
          target = selectedIndex;
        } else if (dragging) {
          target = TabBarMath.nearestIndex(pillPos, count);
        } else if (TabBarMath.isTapWithin(
            downX, downY, ev.getX(), ev.getY(), getWidth(), getHeight(), touchSlop)) {
          // v0.2.6 (PayCal v0.4.4 / PadFont v1.2.9 cross-patch): only a press that started AND
          // ended inside the bar within the touch slop selects a tab; releasing outside cancels.
          target = TabBarMath.indexAtX(ev.getX(), getWidth(), count, padPx);
        } else {
          target = selectedIndex;
        }
        dragging = false;
        gestureCancelled = false;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        boolean changed = target != selectedIndex;
        selectedIndex = target;
        updateColors();
        animateSnapTo(target);
        if (changed) {
          performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
          if (listener != null) listener.onTabSelected(target);
        }
        performClick();
        return true;
      }
      case MotionEvent.ACTION_POINTER_UP: {
        // v0.2.6 (cross-patch): a second finger lifting must cancel the gesture instead of
        // feeding the remaining finger's coordinates into the tab choice.
        gestureCancelled = true;
        grabbed = false;
        dragging = false;
        animatePillScale(TabBarMath.grabScale(false));
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        animateSnapTo(selectedIndex);
        return true;
      }
      case MotionEvent.ACTION_CANCEL: {
        gestureCancelled = true;
        grabbed = false;
        dragging = false;
        animatePillScale(TabBarMath.grabScale(false));
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        animateSnapTo(selectedIndex);
        return true;
      }
      default:
        return true;
    }
  }

  @Override
  public boolean performClick() {
    super.performClick();
    return true;
  }

  // ---------------------------------------------------------------- animations

  private void cancelSnap() {
    if (snapAnim != null) {
      snapAnim.cancel();
      snapAnim = null;
    }
  }

  private void animateSnapTo(final int target) {
    cancelSnap();
    final float from = pillPos;
    final float to = target;
    if (Math.abs(from - to) < 0.001f) {
      pillPos = to;
      updateCellScales();
      barDrawable.invalidateSelf();
      return;
    }
    snapAnim = ValueAnimator.ofFloat(0f, 1f);
    snapAnim.setDuration(scaledDuration(TabBarMath.SNAP_MS));
    snapAnim.setInterpolator(new DecelerateInterpolator());
    snapAnim.addUpdateListener(
        new ValueAnimator.AnimatorUpdateListener() {
          @Override
          public void onAnimationUpdate(ValueAnimator a) {
            float t = ((Float) a.getAnimatedValue()).floatValue();
            pillPos = TabBarMath.snapValue(from, to, t);
            updateCellScales();
            barDrawable.invalidateSelf();
          }
        });
    snapAnim.start();
  }

  private void animatePillScale(final float target) {
    if (scaleAnim != null) {
      scaleAnim.cancel();
      scaleAnim = null;
    }
    final float from = pillScale;
    if (Math.abs(from - target) < 0.001f) {
      pillScale = target;
      barDrawable.invalidateSelf();
      return;
    }
    scaleAnim = ValueAnimator.ofFloat(from, target);
    scaleAnim.setDuration(scaledDuration(TabBarMath.GRAB_MS));
    scaleAnim.setInterpolator(new DecelerateInterpolator());
    scaleAnim.addUpdateListener(
        new ValueAnimator.AnimatorUpdateListener() {
          @Override
          public void onAnimationUpdate(ValueAnimator a) {
            pillScale = ((Float) a.getAnimatedValue()).floatValue();
            barDrawable.invalidateSelf();
          }
        });
    scaleAnim.start();
  }

  @Override
  protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    cancelSnap();
    if (scaleAnim != null) {
      scaleAnim.cancel();
      scaleAnim = null;
    }
  }

  // ---------------------------------------------------------------- state → views

  private void updateColors() {
    for (int i = 0; i < count; i++) {
      boolean selected = i == selectedIndex;
      int tint = selected ? colorSelectedFg : colorUnselected;
      iconViews[i].setImageTintList(ColorStateList.valueOf(tint));
      labelViews[i].setTextColor(tint);
      labelViews[i].setTypeface(Views.medium());
      cells[i].setContentDescription(
          labels[i] + (selected ? Lang.t("icon_selected_suffix") : ""));
      cells[i].setSelected(selected);
    }
    invalidate();
  }

  private void updateCellScales() {
    for (int i = 0; i < count; i++) {
      float s = dragging ? TabBarMath.elasticScale(pillPos, i) : 1f;
      cells[i].setScaleX(s);
      cells[i].setScaleY(s);
    }
  }

  // ---------------------------------------------------------------- glass + pill drawable

  /**
   * Single-pass drawable behind the tab cells: crisp translucent solid crystal capsule (0%
   * gradient, no blur) + 1dp hairline + iPhone-style specular rim arc and lens glint clipped to
   * the capsule + solid inverted sliding pill (concentric 24dp, crisp rim + inner lens glint,
   * scale 1.06~1.08 while grabbed).
   */
  private final class PillDrawable extends Drawable {
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hairlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillEdgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint specularPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lensPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF pillRect = new RectF();
    private final float[] pillBox = new float[4];
    private final RectF lensRect = new RectF();
    private final Path capsulePath = new Path();
    private final Path pillPath = new Path();
    private final int strokeWidth;
    // v0.2.5: base colours and a Drawable-level alpha factor. setAlpha() used to call
    // Paint.setAlpha(alpha) on every paint, replacing the translucent crystal alpha (0x14~0x34)
    // with the factor and turning the glass opaque whenever a Drawable alpha was applied.
    private final int hairlineBase;
    private final int pillRimBase;
    private final int pillEdgeBase;
    private int drawableAlpha = 255;

    PillDrawable() {
      fillPaint.setStyle(Paint.Style.FILL);
      hairlinePaint.setStyle(Paint.Style.STROKE);
      strokeWidth = Math.max(1, Math.round(density));
      hairlinePaint.setStrokeWidth(strokeWidth);
      hairlineBase = colorHairline;
      hairlinePaint.setColor(hairlineBase);
      pillPaint.setStyle(Paint.Style.FILL);
      pillRimPaint.setStyle(Paint.Style.STROKE);
      // 1.25~1.5dp specular rim highlight (steering: thin bright rim on the glass).
      float rimW = Math.max(density * 1.25f, density * 1.35f);
      pillRimPaint.setStrokeWidth(rimW);
      pillRimBase = dark ? 0xCCffffff : 0xE6ffffff;
      pillRimPaint.setColor(pillRimBase);
      pillEdgePaint.setStyle(Paint.Style.STROKE);
      pillEdgePaint.setStrokeWidth(Math.max(1f, density * 0.75f));
      pillEdgeBase = dark ? 0x55ffffff : 0x33000000;
      pillEdgePaint.setColor(pillEdgeBase);
      specularPaint.setStyle(Paint.Style.STROKE);
      specularPaint.setStrokeWidth(rimW);
      lensPaint.setStyle(Paint.Style.FILL);
    }

    /** v0.2.5: scales a base ARGB colour's own alpha by the current Drawable alpha. */
    private int scaleColor(int argb) {
      return (UiTokens.scaleAlpha((argb >>> 24) & 0xFF, drawableAlpha) << 24) | (argb & 0x00FFFFFF);
    }

    private int scaleAlpha(int baseAlpha) {
      return UiTokens.scaleAlpha(baseAlpha, drawableAlpha);
    }

    /** Low-alpha glass fill alpha scaled by the dock transparency slider (100% = clear). */
    private int scaled(int baseAlpha) {
      int op = Math.max(0, Math.min(100, 100 - dockPercent));
      return Math.round(baseAlpha * (op / 100f));
    }

    @Override
    public void draw(Canvas canvas) {
      Rect b = getBounds();
      float w = b.width();
      float h = b.height();
      if (w <= 0f || h <= 0f || count == 0) return;
      float r = Math.min(outerRadiusPx, h / 2f);
      boolean crystal = glassTier != UiTokens.GLASS_OPAQUE_FALLBACK;

      // 1) Outer capsule: crisp translucent crystal glass (0% gradient, no blur). Light = low
      //    alpha black tint, dark = low alpha white tint; software rendering falls back opaque.
      int capsuleAlpha = crystal ? scaled(dark ? 0x22 : 0x14) : 255;
      if (drawableAlpha < 255) capsuleAlpha = scaleAlpha(capsuleAlpha);
      int capsuleRgb = crystal ? (dark ? 0xFFFFFF : 0x000000) : (dark ? UiTokens.DARK_SURFACE : UiTokens.LIGHT_SURFACE);
      fillPaint.setColor((capsuleAlpha << 24) | (capsuleRgb & 0x00FFFFFF));
      rect.set(0f, 0f, w, h);
      capsulePath.reset();
      capsulePath.addRoundRect(rect, r, r, Path.Direction.CW);
      canvas.drawPath(capsulePath, fillPaint);

      // 2) 1dp crisp outline (single border — no double/triple nested boxes).
      hairlinePaint.setColor(scaleColor(hairlineBase));
      pillEdgePaint.setColor(scaleColor(pillEdgeBase));
      pillRimPaint.setColor(scaleColor(pillRimBase));
      float half = hairlinePaint.getStrokeWidth() / 2f;
      rect.set(half, half, w - half, h - half);
      float innerR = Math.max(0f, r - half);
      canvas.drawRoundRect(rect, innerR, innerR, hairlinePaint);

      // 3) Specular rim highlight + lens glint — clipped strictly INSIDE the capsule glass so
      //    the highlight stays on the glass piece itself (the page behind stays pure solid).
      if (crystal) {
        canvas.save();
        canvas.clipPath(capsulePath);
        // Bright top rim arc (1.35dp specular edge).
        int specAlpha = scaleAlpha(dark ? 0x99 : 0xB8);
        specularPaint.setColor((specAlpha << 24) | 0x00FFFFFF);
        rect.set(half * 2f, half * 2f, w - half * 2f, h - half * 2f);
        canvas.drawArc(rect, 196f, 148f, false, specularPaint);
        // v0.2.4 glass polish: a fainter bottom rim arc so the glass edge reads all the way
        // around (still one solid clipped stroke, no gradient).
        int bottomSpecAlpha = scaleAlpha(dark ? 0x40 : 0x55);
        specularPaint.setColor((bottomSpecAlpha << 24) | 0x00FFFFFF);
        canvas.drawArc(rect, 20f, 140f, false, specularPaint);
        // Small lens glint: a solid translucent white rounded sliver near the top-left.
        lensPaint.setColor((scaleAlpha(dark ? 0x2E : 0x80) << 24) | 0x00FFFFFF);
        float lw = Math.max(dp(18f), w * 0.10f);
        float lh = Math.max(dp(3f), h * 0.055f);
        lensRect.set(padPx + dp(6f), padPx + dp(2.5f), padPx + dp(6f) + lw, padPx + dp(2.5f) + lh);
        canvas.drawRoundRect(lensRect, lh / 2f, lh / 2f, lensPaint);
        canvas.restore();
      }

      // 4) Sliding selection pill — concentric 24dp, ALSO translucent crystal glass: one step
      //    denser than the capsule (light 0x1A~0x24 black · dark 0x30~0x42 white) with a white
      //    rim + top lens highlight. No opaque inverted accent pill.
      float left = TabBarMath.pillLeft(pillPos, (int) w, count, padPx);
      float right = TabBarMath.pillRight(pillPos, (int) w, count, padPx);
      float top = padPx;
      float bottom = h - padPx;
      if (right > left && bottom > top) {
        // v0.2.6 cross-patch (scaleRectInside): grow the grabbed pill around its centre but clamp
        // it inside the capsule [0, w] × [0, h] so the 1.07× pill never spills past the glass edge
        // on wide screens. NaN scale / rect falls back to the idle pill instead of drawing garbage.
        float safeScale = Float.isNaN(pillScale) || pillScale < 1f ? 1f : pillScale;
        pillBox[0] = left;
        pillBox[1] = top;
        pillBox[2] = right;
        pillBox[3] = bottom;
        TabBarMath.scaleRectInside(pillBox, safeScale, 0f, 0f, w, h);
        float scaledSpan = pillBox[2] - pillBox[0];
        float idleSpan = right - left;
        float applied = idleSpan > 0f ? scaledSpan / idleSpan : 1f;
        float halfW = (pillBox[2] - pillBox[0]) / 2f;
        float halfH = (pillBox[3] - pillBox[1]) / 2f;
        float cx = (pillBox[0] + pillBox[2]) / 2f;
        float cy = (pillBox[1] + pillBox[3]) / 2f;
        float pr = Math.min(pillRadiusPx * applied, Math.min(halfW, halfH));
        pillRect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH);
        pillPath.reset();
        pillPath.addRoundRect(pillRect, pr, pr, Path.Direction.CW);

        if (crystal) {
          // Denser translucent glass pill: light 0x24 black base → default 35% ≈ 0x1A;
          // dark 0x50 white base → default 35% ≈ 0x34 (inside the 0x30~0x42 window).
          int pillAlpha = scaled(dark ? 0x50 : 0x28);
          pillAlpha = Math.max(0, Math.min(255, pillAlpha));
          if (drawableAlpha < 255) pillAlpha = scaleAlpha(pillAlpha);
          pillPaint.setColor((pillAlpha << 24) | ((dark ? 0xFFFFFF : 0x000000) & 0x00FFFFFF));
        } else {
          pillPaint.setColor(dark ? 0xFF242628 : 0xFFE4E6EA);
        }
        canvas.drawPath(pillPath, pillPaint);

        // Pill crisp rim edge + inner lens highlight (clipped to the pill shape).
        canvas.save();
        canvas.clipPath(pillPath);
        float rimHalf = pillEdgePaint.getStrokeWidth() / 2f;
        rect.set(
            pillRect.left + rimHalf,
            pillRect.top + rimHalf,
            pillRect.right - rimHalf,
            pillRect.bottom - rimHalf);
        float rimR = Math.max(0f, pr - rimHalf);
        canvas.drawRoundRect(rect, rimR, rimR, pillEdgePaint);
        // v0.2.4 audit: the software fallback pill stays a plain solid surface — its white
        // rim/arc/lens highlights are crystal-only (previously an unset specularPaint drew an
        // opaque black arc over the fallback pill).
        if (crystal) {
          float rimH = pillRimPaint.getStrokeWidth() / 2f;
          rect.set(
              pillRect.left + rimH,
              pillRect.top + rimH,
              pillRect.right - rimH,
              pillRect.bottom - rimH);
          float rimR2 = Math.max(0f, pr - rimH);
          canvas.drawRoundRect(rect, rimR2, rimR2, pillRimPaint);
          // Top specular arc on the pill.
          float arcIn = pillRimPaint.getStrokeWidth() * 1.5f;
          rect.set(
              pillRect.left + arcIn,
              pillRect.top + arcIn,
              pillRect.right - arcIn,
              pillRect.bottom - arcIn);
          canvas.drawArc(rect, 200f, 140f, false, specularPaint);
          // Lens glint near the pill's top-left.
          lensPaint.setColor(scaleColor(dark ? 0x66FFFFFF : 0x99FFFFFF));
          float plw = Math.max(dp(14f), pillRect.width() * 0.30f);
          float plh = Math.max(dp(2.5f), pillRect.height() * 0.09f);
          lensRect.set(
              pillRect.left + dp(8f),
              pillRect.top + dp(3f),
              pillRect.left + dp(8f) + plw,
              pillRect.top + dp(3f) + plh);
          canvas.drawRoundRect(lensRect, plh / 2f, plh / 2f, lensPaint);
          // v0.2.4 glass polish: a faint solid reflection sliver along the bottom-right edge.
          lensPaint.setColor(scaleColor(dark ? 0x2EFFFFFF : 0x66FFFFFF));
          float blw = Math.max(dp(12f), pillRect.width() * 0.24f);
          float blh = Math.max(dp(2f), pillRect.height() * 0.07f);
          lensRect.set(
              pillRect.right - dp(8f) - blw,
              pillRect.bottom - dp(3f) - blh,
              pillRect.right - dp(8f),
              pillRect.bottom - dp(3f));
          canvas.drawRoundRect(lensRect, blh / 2f, blh / 2f, lensPaint);
        }
        canvas.restore();
      }
    }

    @Override
    public void setAlpha(int alpha) {
      // v0.2.5: store the factor and let draw() scale every translucent colour by it (no paint
      // alpha overwrite). setAlpha(255) restores the original translucent glass exactly.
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
      hairlinePaint.setColorFilter(cf);
      pillPaint.setColorFilter(cf);
      pillRimPaint.setColorFilter(cf);
      pillEdgePaint.setColorFilter(cf);
      specularPaint.setColorFilter(cf);
      lensPaint.setColorFilter(cf);
      invalidateSelf();
    }

    @Override
    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }
}
