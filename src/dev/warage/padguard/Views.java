// SPDX-License-Identifier: GPL-3.0-only
// Adapted from wolfdate25/ember's core Views.java design system (GPL-3.0-only).
// See THIRD_PARTY_NOTICES.md.
package dev.warage.padguard;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Shared design system (same visual language as Ember): theme-aware colors from
 * res/values[-night]/colors.xml, a small type scale, and the components every card is built from.
 */
final class Views {
  private Views() {}

  /**
   * Type scale, in sp (v0.1.12 compact scale — see {@link UiMetrics}).
   * DISPLAY 22 · TITLE 17 · HEADING 15 · BODY 14 · CAPTION 12 · LABEL 11.
   */
  static final int DISPLAY = UiMetrics.DISPLAY_SP,
      TITLE = UiMetrics.TITLE_SP,
      HEADING = UiMetrics.HEADING_SP,
      BODY = UiMetrics.BODY_SP,
      CAPTION = UiMetrics.CAPTION_SP,
      LABEL = UiMetrics.LABEL_SP;

  private static final int READABLE_WIDTH = NarrowLayout.READABLE_WIDTH_DP;

  enum Tone {
    INFO,
    WARNING,
    DANGER,
    SUCCESS
  }

  static int dp(Context c, int n) {
    return Math.round(c.getResources().getDisplayMetrics().density * n);
  }

  static int color(Context c, int res) {
    return c.getColor(res);
  }

  static Typeface medium() {
    return Typeface.create("sans-serif-medium", Typeface.NORMAL);
  }

  static boolean wide(Context c) {
    return c.getResources().getConfiguration().screenWidthDp >= 600;
  }

  static GradientDrawable rounded(Context c, int fill, int radiusDp) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(fill);
    d.setCornerRadius(dp(c, radiusDp));
    return d;
  }

  // ---- Layout ----

  /**
   * v0.2.5: host container whose width is capped at {@link #READABLE_WIDTH} dp (960) so the top
   * bar lines up with the centred page on wide/landscape tablets (before, the page was clamped
   * and centred while the top bar stayed at the far left edge).
   */
  static LinearLayout clamped(Context c) {
    return new Clamped(c, dp(c, READABLE_WIDTH));
  }

  /** A page body whose width is capped for readable line lengths on large screens. */
  static LinearLayout page(Context c) {
    return page(c, 44);
  }

  /**
   * Page body with extra bottom padding so the floating Liquid Glass capsule navigation bar never
   * covers the last card or button.
   */
  static LinearLayout page(Context c, int bottomDp) {
    LinearLayout l = clamped(c);
    l.setOrientation(LinearLayout.VERTICAL);
    // v0.2.3 minimalist redesign (Apple Settings / 1Password / Nothing OS): one 16 dp page
    // gutter is the single left start line; borderless flat sections live directly on it.
    int side = wide(c) ? UiTokens.SPACE_LARGE_DP : UiTokens.SPACE_MEDIUM_DP;
    l.setPadding(dp(c, side), dp(c, UiTokens.SPACE_MEDIUM_DP), dp(c, side), dp(c, bottomDp));
    return l;
  }

  static View scroll(LinearLayout l) {
    ScrollView s = new ScrollView(l.getContext());
    s.setFillViewport(true);
    s.setClipToPadding(false);
    s.setVerticalScrollBarEnabled(false);
    s.addView(l, new android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_HORIZONTAL));
    return s;
  }

  /** Buttons side by side in one equal-width row on every screen width (v1.0.2). */
  static LinearLayout actions(LinearLayout parent) {
    Context c = parent.getContext();
    LinearLayout row = new LinearLayout(c);
    // v1.0.2 (real-device report #17310 / #17321 — "모든 펼치기 박스가 다 벌려져"): ONE button
    // row rule for every width. The row always starts on the card's single left start line (it
    // used to be pushed to the right edge on a wide tablet, so expanded-card buttons floated far
    // away from their text), is capped at ACTION_ROW_MAX_DP (420 dp) on wide screens so a button
    // never stretches across a 900 dp card, keeps full card width on phones, and every button in
    // the row shares the width equally (styledButton weight 1) with an 8 dp gap — one action,
    // a pair, the service-doctor 2×2 grid and the filter chips all line up in the same grid.
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    int screenWidthDp = c.getResources().getConfiguration().screenWidthDp;
    int widthDp = Math.max(0, (int) NarrowLayout.actionRowWidthDp(screenWidthDp));
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(c, widthDp), -2);
    p.setMargins(0, dp(c, UiTokens.ITEM_GAP_DP), 0, 0);
    parent.addView(row, p);
    return row;
  }

  /**
   * Always-vertical button column for dialog boxes (v1.1.7). A dialog is at most 520 dp wide, and
   * side by side the update-blocked dialog's "Открыть страницу релиза" (~206 dp at 15 sp) does
   * not fit its half-width cell in any language setting, so its buttons stack.
   */
  static LinearLayout buttonColumn(LinearLayout parent) {
    Context c = parent.getContext();
    LinearLayout col = new LinearLayout(c);
    col.setOrientation(LinearLayout.VERTICAL);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.setMargins(0, dp(c, 8), 0, 0);
    parent.addView(col, p);
    return col;
  }

  /**
   * v0.2.3 minimalist redesign: a <b>borderless flat list section</b> instead of a boxed card.
   * No fill, no rounded box, no nested box: the content sits directly on the pure #FFFFFF /
   * #000000 canvas, starts on the page's single left line, and ends with a 1dp bottom hairline.
   * Sections are separated by 24 dp ({@link UiTokens#SECTION_GAP_DP}).
   */
  static LinearLayout card(LinearLayout parent) {
    Context c = parent.getContext();
    LinearLayout card = new LinearLayout(c);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setBackground(new BottomHairline(color(c, R.color.op_outline), c));
    card.setPadding(0, 0, 0, dp(c, UiTokens.SPACE_MEDIUM_DP));
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.setMargins(0, 0, 0, dp(c, UiTokens.SECTION_GAP_DP));
    parent.addView(card, p);
    return card;
  }

  /** 1dp bottom-only hairline for the borderless flat section (no box fill, no radius). */
  private static final class BottomHairline extends android.graphics.drawable.Drawable {
    private final Paint paint = new Paint();
    private final int weight;

    BottomHairline(int lineColor, Context c) {
      paint.setColor(lineColor);
      paint.setStyle(Paint.Style.FILL);
      weight = Math.max(1, dp(c, 1));
    }

    @Override
    public void draw(Canvas canvas) {
      Rect b = getBounds();
      if (b.width() <= 0 || b.height() <= 0) return;
      canvas.drawRect(b.left, b.bottom - weight, b.right, b.bottom, paint);
    }

    @Override
    public void setAlpha(int alpha) {
      paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter cf) {
      paint.setColorFilter(cf);
    }

    @Override
    public int getOpacity() {
      return android.graphics.PixelFormat.TRANSLUCENT;
    }
  }

  // ---- v0.3.7 solid update progress bar

  /** v0.3.7: thickness of the solid horizontal update progress bar in dp (same 8 dp as the slider). */
  static final int UPDATE_BAR_DP = 8;

  /**
   * v0.3.7 (PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11 cross-patch): solid horizontal
   * progress bar drawable — a single-colour rounded track ({@code op_slider_track}) and a
   * single-colour rounded fill ({@code op_primary}) driven by the Drawable level 0..10000. Zero
   * gradients: each part is one flat colour, matching the pure solid palette.
   */
  static final class SolidBar extends android.graphics.drawable.Drawable {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int height;
    private int level;

    SolidBar(Context c) {
      height = Math.max(2, dp(c, UPDATE_BAR_DP));
      trackPaint.setColor(color(c, R.color.op_slider_track));
      fillPaint.setColor(color(c, R.color.op_primary));
      trackPaint.setStyle(Paint.Style.FILL);
      fillPaint.setStyle(Paint.Style.FILL);
    }

    @Override
    public int getIntrinsicHeight() {
      return height;
    }

    @Override
    public int getIntrinsicWidth() {
      return -1;
    }

    @Override
    protected boolean onLevelChange(int lv) {
      if (lv != level) {
        level = lv;
        invalidateSelf();
        return true;
      }
      return false;
    }

    @Override
    public void draw(Canvas canvas) {
      Rect b = getBounds();
      if (b.width() <= 0 || b.height() <= 0) return;
      float cy = (b.top + b.bottom) * 0.5f;
      float t = Math.min(height, b.height());
      float top = cy - t * 0.5f;
      float bottom = top + t;
      float r = t * 0.5f;
      canvas.drawRoundRect(b.left, top, b.right, bottom, r, r, trackPaint);
      int lv = Math.max(0, Math.min(10000, getLevel()));
      float right = b.left + (b.right - b.left) * lv / 10000f;
      if (right > b.left) {
        canvas.drawRoundRect(b.left, top, right, bottom, r, r, fillPaint);
      }
    }

    @Override
    public void setAlpha(int alpha) {
      trackPaint.setAlpha(alpha);
      fillPaint.setAlpha(alpha);
      invalidateSelf();
    }

    @Override
    public int getAlpha() {
      return fillPaint.getAlpha();
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter cf) {
      trackPaint.setColorFilter(cf);
      fillPaint.setColorFilter(cf);
      invalidateSelf();
    }

    @Override
    public int getOpacity() {
      return android.graphics.PixelFormat.TRANSLUCENT;
    }
  }

  static void divider(LinearLayout parent) {
    Context c = parent.getContext();
    View line = new View(c);
    line.setBackgroundColor(color(c, R.color.op_outline));
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, dp(c, 1)));
    p.setMargins(0, dp(c, UiTokens.ITEM_GAP_DP), 0, dp(c, UiTokens.ITEM_GAP_DP));
    parent.addView(line, p);
  }

  // ---- Text ----

  /**
   * v0.1.13: sp size last applied to each TextView through {@link #textSize(TextView, int)} (weak
   * keys, so a dismissed dialog's views are collected). {@link #refitTextSizes(View)} reads it to
   * re-apply the size when the system font scale or density changes while a view tree stays alive.
   */
  private static final java.util.Map<TextView, Integer> TEXT_SP =
      java.util.Collections.synchronizedMap(new java.util.WeakHashMap<TextView, Integer>());

  /**
   * v0.1.13: the one place every text size is set. Android's {@code setTextSize(sp)} multiplies
   * by the live {@code scaledDensity = density × fontScale}; a ColorOS "글자 크기" setting at
   * 1.3–2.0× turned a 17 sp dialog title into 22–34 sp and pushed the update notes out of the
   * dialog. This sets pixels directly with the font scale clamped to
   * {@link UiMetrics#MIN_FONT_SCALE}..{@link UiMetrics#MAX_FONT_SCALE} (0.85×–1.15×), so the
   * fixed dp budgets hold at any system setting while a moderately larger font is still honored.
   *
   * <p>v0.1.12 clamped the scale in {@code attachBaseContext} override configuration. With
   * {@code configChanges} including {@code fontScale} the activity is not recreated when the user
   * changes the font size, and the override stayed frozen for the whole session (NextStop v0.1.13
   * catch). Now the clamp is applied per TextView from the live configuration, and
   * {@link #refitTextSizes(View)} re-applies it to an open dialog after onConfigurationChanged.
   */
  static void textSize(TextView t, int sp) {
    if (t == null) return;
    t.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx(t, sp));
    TEXT_SP.put(t, sp);
  }

  /** Pixel size for {@code sp} text at the view's density with the system font scale clamped. */
  static float textSizePx(TextView t, int sp) {
    if (t == null) return 0f;
    android.content.res.Resources r = t.getResources();
    if (r == null) return sp;
    float density = r.getDisplayMetrics().density;
    if (!(density > 0f) || Float.isNaN(density)) density = 1f;
    float scale = UiMetrics.clampFontScale(r.getConfiguration().fontScale);
    return Math.max(0, sp) * density * scale;
  }

  /**
   * v0.1.13: re-applies the clamped text size to every TextView under {@code root} that was sized
   * through {@link #textSize(TextView, int)}. Called for the dialog that is still open when the
   * system font size / density changes (the page itself is rebuilt by render()).
   */
  static void refitTextSizes(View root) {
    if (root == null) return;
    if (root instanceof TextView) {
      Integer sp = TEXT_SP.get(root);
      if (sp != null) ((TextView) root).setTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx((TextView) root, sp));
      return;
    }
    if (root instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) root;
      for (int i = 0; i < g.getChildCount(); i++) refitTextSizes(g.getChildAt(i));
    }
  }

  private static TextView styled(
      LinearLayout parent, String value, int size, int colorRes, boolean emphasis) {
    Context c = parent.getContext();
    TextView t = new TextView(c);
    t.setText(value);
    textSize(t, size);
    t.setTextColor(color(c, colorRes));
    if (emphasis) t.setTypeface(medium());
    t.setLineSpacing(0, 1.2f);
    parent.addView(t);
    return t;
  }

  static TextView title(LinearLayout parent, String value) {
    TextView t = styled(parent, value, TITLE, R.color.op_text, true);
    t.setAccessibilityHeading(true);
    t.setPadding(0, 0, 0, dp(parent.getContext(), 4));
    return t;
  }

  static TextView heading(LinearLayout parent, String value) {
    TextView t = styled(parent, value, HEADING, R.color.op_text, true);
    t.setPadding(0, dp(parent.getContext(), 2), 0, dp(parent.getContext(), 4));
    return t;
  }

  /** Section title inside a card (GUIDE sections, step titles): body-sized, emphasized, top gap. */
  static TextView subheading(LinearLayout parent, String value) {
    Context c = parent.getContext();
    TextView t = styled(parent, value, HEADING - 2, R.color.op_text, true);
    t.setAccessibilityHeading(true);
    t.setPadding(0, dp(c, 12), 0, dp(c, 2));
    return t;
  }

  static TextView body(LinearLayout parent, String value) {
    TextView t = styled(parent, value, BODY, R.color.op_text_secondary, false);
    t.setLineSpacing(0, 1.22f);
    t.setPadding(0, dp(parent.getContext(), 2), 0, dp(parent.getContext(), 6));
    return t;
  }

  static TextView caption(LinearLayout parent, String value) {
    TextView t = styled(parent, value, CAPTION, R.color.op_text_muted, false);
    t.setLineSpacing(0, 1.16f);
    t.setPadding(0, dp(parent.getContext(), 2), 0, dp(parent.getContext(), 2));
    return t;
  }

  /** Small all-caps label above a heading. */
  static TextView overline(LinearLayout parent, String value) {
    // v0.2.3 reel 1 ③: the accent colour is kept for the tab pill and the single primary CTA;
    // the small section overline is neutral muted text instead of accent blue.
    TextView t = styled(parent, value, LABEL, R.color.op_text_muted, true);
    t.setLetterSpacing(0.10f);
    t.setPadding(0, 0, 0, dp(parent.getContext(), 4));
    return t;
  }

  /** Selectable monospace box for raw device output. */
  static TextView output(LinearLayout parent, String value) {
    Context c = parent.getContext();
    TextView t = new TextView(c);
    t.setText(value);
    textSize(t, CAPTION);
    t.setTypeface(Typeface.MONOSPACE);
    t.setTextColor(color(c, R.color.op_text_secondary));
    t.setTextIsSelectable(true);
    t.setBackground(rounded(c, color(c, R.color.op_surface_high), 12));
    t.setPadding(dp(c, UiTokens.SPACE_MEDIUM_DP), dp(c, UiTokens.SPACE_SMALL_DP), dp(c, UiTokens.SPACE_MEDIUM_DP), dp(c, UiTokens.SPACE_SMALL_DP));
    t.setLineSpacing(0, 1.15f);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.setMargins(0, dp(c, 6), 0, dp(c, 4));
    parent.addView(t, p);
    return t;
  }

  /**
   * v0.2.3 minimalist hero header (Apple Settings · 1Password · Nothing OS feel): small neutral
   * eyebrow, a big 34 sp bold status headline (32~36 sp window, −0.02em tracking), a one-line
   * summary and one primary action. Drawn directly on the pure #FFFFFF / #000000 canvas — no
   * card, no box, no gradient.
   */
  static void hero(LinearLayout page, String eyebrow, String title, String summary, View action) {
    hero(page, eyebrow, title, summary, action, null);
  }

  /**
   * v0.2.4 hero with an optional stat strip: 2~3 flat surface tiles (label + value) between the
   * summary and the action, so the first screen's hero carries live numbers instead of looking
   * empty. Each tile is a single solid surface step (no gradient, no nested box) with 8 dp gaps.
   */
  static void hero(
      LinearLayout page,
      String eyebrow,
      String title,
      String summary,
      View action,
      String[][] stats) {
    Context c = page.getContext();
    if (eyebrow != null && !eyebrow.isEmpty()) {
      TextView e = new TextView(c);
      e.setText(eyebrow);
      textSize(e, LABEL);
      e.setTypeface(medium());
      e.setLetterSpacing(0.10f);
      e.setTextColor(color(c, R.color.op_text_muted));
      e.setSingleLine(true);
      e.setEllipsize(TextUtils.TruncateAt.END);
      page.addView(e, new LinearLayout.LayoutParams(-1, -2));
    }
    TextView t = new TextView(c);
    t.setText(title == null ? "" : title);
    textSize(t, HERO);
    t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
    t.setTextColor(color(c, R.color.op_text));
    t.setLetterSpacing(-0.02f);
    t.setLineSpacing(0, 1.04f);
    t.setMaxLines(2);
    t.setEllipsize(TextUtils.TruncateAt.END);
    // v0.2.4 accessibility: TalkBack treats the headline as a heading so users can jump to it.
    t.setAccessibilityHeading(true);
    LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
    tp.setMargins(0, dp(c, UiTokens.ITEM_GAP_DP), 0, 0);
    page.addView(t, tp);
    if (summary != null && !summary.isEmpty()) {
      TextView s = new TextView(c);
      s.setText(summary);
      textSize(s, BODY);
      s.setTextColor(color(c, R.color.op_text_secondary));
      s.setLineSpacing(0, 1.22f);
      LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
      sp.setMargins(0, dp(c, UiTokens.ITEM_GAP_DP), 0, 0);
      page.addView(s, sp);
    }
    if (stats != null && stats.length > 0) heroStats(page, stats);
    if (action != null) {
      LinearLayout row = new LinearLayout(c);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.addView(action, new LinearLayout.LayoutParams(-2, -2));
      LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
      rp.setMargins(0, dp(c, UiTokens.SPACE_MEDIUM_DP), 0, dp(c, UiTokens.SECTION_GAP_DP));
      page.addView(row, rp);
    } else {
      page.addView(new View(c), new LinearLayout.LayoutParams(-1, dp(c, UiTokens.SECTION_GAP_DP)));
    }
  }

  /** v0.2.4: 2~3 flat surface stat tiles in one equal-height row (label 11sp muted, value 13sp). */
  private static void heroStats(LinearLayout page, String[][] stats) {
    Context c = page.getContext();
    LinearLayout row = new LinearLayout(c);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setBaselineAligned(false);
    for (int i = 0; i < stats.length; i++) {
      String label = stats[i] == null || stats[i].length < 2 || stats[i][0] == null ? "" : stats[i][0];
      String value = stats[i] == null || stats[i].length < 2 || stats[i][1] == null ? "" : stats[i][1];
      LinearLayout tile = new LinearLayout(c);
      tile.setOrientation(LinearLayout.VERTICAL);
      tile.setBackground(rounded(c, color(c, R.color.op_surface), UiTokens.FIELD_RADIUS_DP));
      tile.setPadding(
          dp(c, UiTokens.SPACE_SMALL_DP),
          dp(c, UiTokens.SPACE_SMALL_DP),
          dp(c, UiTokens.SPACE_SMALL_DP),
          dp(c, UiTokens.SPACE_SMALL_DP));
      tile.setMinimumHeight(dp(c, 56));
      TextView l = new TextView(c);
      l.setText(label);
      textSize(l, LABEL);
      l.setTypeface(medium());
      l.setTextColor(color(c, R.color.op_text_muted));
      l.setSingleLine(true);
      l.setEllipsize(TextUtils.TruncateAt.END);
      tile.addView(l, new LinearLayout.LayoutParams(-1, -2));
      TextView v = new TextView(c);
      v.setText(value);
      textSize(v, HEADING - 2);
      v.setTypeface(medium());
      v.setTextColor(color(c, R.color.op_text));
      v.setSingleLine(true);
      v.setEllipsize(TextUtils.TruncateAt.END);
      tile.addView(v, new LinearLayout.LayoutParams(-1, -2));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
      if (i > 0) lp.setMargins(dp(c, UiTokens.ITEM_GAP_DP), 0, 0, 0);
      row.addView(tile, lp);
    }
    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
    rp.setMargins(0, dp(c, UiTokens.SPACE_MEDIUM_DP), 0, 0);
    page.addView(row, rp);
  }

  /** Hero headline size (32~36 sp window). */
  static final int HERO = 34;

  /** Page title with a one-line summary and an optional trailing action (e.g. "다시 확인"). */
  static void header(LinearLayout page, String title, String summary, View trailing) {
    Context c = page.getContext();
    LinearLayout row = new LinearLayout(c);
    row.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout words = new LinearLayout(c);
    words.setOrientation(LinearLayout.VERTICAL);
    TextView t = styled(words, title, DISPLAY, R.color.op_text, false);
    t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
    if (summary != null) {
      TextView s = styled(words, summary, BODY, R.color.op_text_secondary, false);
      s.setLineSpacing(0, 1.22f);
      s.setPadding(0, dp(c, 4), 0, 0);
    }
    row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
    if (trailing != null) {
      LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
      tp.setMargins(dp(c, UiTokens.ITEM_GAP_DP), 0, 0, 0);
      row.addView(trailing, tp);
    }
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.setMargins(0, 0, 0, dp(c, 16));
    page.addView(row, p);
  }

  /**
   * Compact tonal pill with an icon and a text label ("다시 확인"). Kept as a TextView label so
   * screen readers and uiautomator see the text.
   */
  static View tonalTextButton(
      Context c, String label, int iconRes, String description, Runnable action) {
    int fg = color(c, R.color.op_on_primary_container);
    LinearLayout b = new LinearLayout(c);
    b.setOrientation(LinearLayout.HORIZONTAL);
    b.setGravity(Gravity.CENTER_VERTICAL);
    b.setClickable(true);
    b.setFocusable(true);
    b.setContentDescription(description == null ? label : description);
    b.setBackground(
        new RippleDrawable(
            ColorStateList.valueOf((fg & 0x00ffffff) | 0x33000000),
            rounded(c, color(c, R.color.op_primary_container), UiTokens.BUTTON_RADIUS_DP),
            null));
    b.setPadding(dp(c, UiTokens.SPACE_MEDIUM_DP), dp(c, UiTokens.SPACE_SMALL_DP), dp(c, UiTokens.SPACE_MEDIUM_DP), dp(c, UiTokens.SPACE_SMALL_DP));
    b.setMinimumHeight(dp(c, UiMetrics.TONAL_BUTTON_HEIGHT_DP));
    ImageView i = icon(c, iconRes, fg, UiMetrics.TONAL_ICON_DP);
    b.addView(i);
    TextView t = new TextView(c);
    t.setText(label);
    textSize(t, UiMetrics.BUTTON_TEXT_SP);
    t.setTypeface(medium());
    t.setTextColor(fg);
    t.setSingleLine(true);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
    lp.setMargins(dp(c, 5), 0, 0, 0);
    b.addView(t, lp);
    b.setOnClickListener(v -> action.run());
    return b;
  }

  /** Card heading trio used at the top of every card: overline, title, plain-language summary. */
  static void cardHeader(LinearLayout card, String overline, String title, String summary) {
    overline(card, overline);
    title(card, title);
    if (summary != null && !summary.isEmpty()) {
      TextView s = styled(card, summary, BODY, R.color.op_text_secondary, false);
      s.setLineSpacing(0, 1.22f);
      s.setPadding(0, 0, 0, dp(card.getContext(), 6));
    }
  }

  // ---- Buttons ----

  /** Tonal button for ordinary actions. */
  static Button button(LinearLayout l, String title, Runnable action) {
    return styledButton(
        l, title, action, R.color.op_primary_container, R.color.op_on_primary_container);
  }

  /** Filled button for the one recommended action in a section. */
  static Button primaryButton(LinearLayout l, String title, Runnable action) {
    return styledButton(l, title, action, R.color.op_primary, R.color.op_on_primary);
  }

  /**
   * v0.1.8: accessible state for the Notify tab's filter / sort chips. The active chip keeps its
   * short description and ends it with the existing ", 선택됨" suffix (Lang key
   * {@code icon_selected_suffix}, six languages, no new string) so TalkBack says which filter or
   * sort is in effect, and marks the view selected so the accessibility node reports it too.
   */
  static void chipState(Button b, String desc, boolean selected) {
    if (b == null) return;
    String d = desc == null ? "" : desc;
    b.setContentDescription(selected ? d + Lang.t("icon_selected_suffix") : d);
    b.setSelected(selected);
  }

  /**
   * v0.3.11 (PadCTS v1.3.19 parity): flowing filter chip for a {@link #chipFlow(Context)} row —
   * a 48 dp tall rounded pill whose selected state is filled with the primary container and
   * outlined in the primary colour (single colour, no gradient). The download-history filter
   * chips (전체 · 성공 · HTTP 403 · 시간 초과 · 체크섬 · 체크섬 파일 손상 · 저장 공간 부족) wrap onto
   * extra lines in a narrow window instead of squeezing into one row. The caller passes the full
   * TalkBack description (count included); the selected suffix is appended here.
   */
  static TextView filterChip(
      Context c, String label, String desc, boolean selected, Runnable onClick) {
    TextView t = new TextView(c);
    t.setText(label);
    textSize(t, CAPTION);
    t.setTypeface(medium());
    t.setTextColor(color(c, selected ? R.color.op_primary : R.color.op_text));
    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(dp(c, 999));
    if (selected) {
      bg.setColor(color(c, R.color.op_primary_container));
      bg.setStroke(dp(c, 2), color(c, R.color.op_primary));
    } else {
      bg.setColor(color(c, R.color.op_choice_fill));
      bg.setStroke(Math.max(1, dp(c, 1)), color(c, R.color.op_choice_stroke));
    }
    t.setBackground(
        new RippleDrawable(ColorStateList.valueOf(color(c, R.color.op_outline)), bg, null));
    t.setPadding(dp(c, 14), 0, dp(c, 14), 0);
    t.setMinHeight(dp(c, UiTokens.MIN_TOUCH_DP));
    t.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));
    t.setMinWidth(dp(c, UiTokens.MIN_TOUCH_DP));
    t.setGravity(Gravity.CENTER);
    t.setClickable(true);
    t.setFocusable(true);
    t.setSelected(selected);
    String d = desc == null ? "" : desc;
    t.setContentDescription(selected ? d + Lang.t("icon_selected_suffix") : d);
    t.setOnClickListener(v -> onClick.run());
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
    p.setMargins(0, dp(c, 4), dp(c, 8), 0);
    t.setLayoutParams(p);
    return t;
  }

  /** Button for removal, restore-to-stock and other actions that undo work. */
  static Button dangerButton(LinearLayout l, String title, Runnable action) {
    return styledButton(l, title, action, R.color.op_danger_container, R.color.op_danger);
  }

  /**
   * v0.1.0: paints a button's text colour, ripple and rounded fill from the current theme. The
   * dialog palette hooks call this again after a live light/dark flip so an open dialog's
   * buttons follow the theme; the card buttons go through the same method at creation.
   */
  static void applyButtonPalette(Button b, Context c, int fillRes, int textRes) {
    int fill = color(c, fillRes);
    int textColor = color(c, textRes);
    b.setTextColor(textColor);
    b.setBackground(
        new RippleDrawable(
            ColorStateList.valueOf((textColor & 0x00ffffff) | 0x33000000),
            rounded(c, fill, 16),
            null));
  }

  /**
   * v0.1.12 compact action pill: 38 dp tall (was 50 dp), 13 sp label (was 15 sp BODY), 14 dp side
   * and 8 dp vertical padding (was 18/12), 8 dp gaps between neighbouring buttons (was 10 dp).
   *
   * <p>Widths never stretch a button across a tablet card: in a vertical column the pill is
   * WRAP_CONTENT (hugging its label, at least {@link UiMetrics#BUTTON_MIN_WIDTH_DP}), and in a
   * horizontal row it stays WRAP_CONTENT on a wide screen (>= 600 dp) while a narrow 360–480 dp
   * window keeps the equal-weight share so long 6-language labels wrap inside their cell instead
   * of pushing the neighbour off the row.
   */
  private static Button styledButton(
      LinearLayout l, String title, Runnable action, int fillRes, int textRes) {
    Context c = l.getContext();
    Button b = new Button(c);
    b.setText(title);
    b.setAllCaps(false);
    textSize(b, UiMetrics.BUTTON_TEXT_SP);
    b.setTypeface(medium());
    b.setStateListAnimator(null);
    b.setBackgroundTintList(null);
    applyButtonPalette(b, c, fillRes, textRes);
    b.setMinHeight(dp(c, UiMetrics.BUTTON_HEIGHT_DP));
    b.setMinimumHeight(dp(c, UiMetrics.BUTTON_HEIGHT_DP));
    b.setMinWidth(dp(c, UiMetrics.BUTTON_MIN_WIDTH_DP));
    b.setPadding(
        dp(c, UiMetrics.BUTTON_PAD_H_DP),
        dp(c, UiMetrics.BUTTON_PAD_V_DP),
        dp(c, UiMetrics.BUTTON_PAD_H_DP),
        dp(c, UiMetrics.BUTTON_PAD_V_DP));
    b.setOnClickListener(v -> action.run());
    LinearLayout.LayoutParams p;
    if (l.getOrientation() == LinearLayout.HORIZONTAL) {
      // v1.0.2: every button in a horizontal row shares the row width equally on ALL screen
      // widths (the same rule as the Service Doctor 2 × 2 grid) — no more wrap-content pills
      // floating apart on a wide tablet or unequal pairs. 8 dp right gap, no vertical margin
      // (the row's own 8 dp top margin is the gap between rows).
      p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
      p.setMargins(0, 0, dp(c, UiMetrics.BUTTON_GAP_DP), 0);
    } else {
      // v1.0.2: a vertical column (dialog button stack) uses full-width equal buttons so the
      // boxes line up with the dialog/card start and end lines instead of hanging at the left.
      p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
      p.setMargins(0, dp(c, UiMetrics.BUTTON_HALF_GAP_DP), 0, dp(c, UiMetrics.BUTTON_HALF_GAP_DP));
    }
    l.addView(b, p);
    return b;
  }

  static ImageView icon(Context c, int res, int tint, int sizeDp) {
    ImageView i = new ImageView(c);
    i.setImageResource(res);
    i.setImageTintList(ColorStateList.valueOf(tint));
    i.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
    return i;
  }

  static ImageButton iconButton(Context c, int res, String description, Runnable action) {
    ImageButton b = new ImageButton(c);
    b.setImageResource(res);
    b.setImageTintList(ColorStateList.valueOf(color(c, R.color.op_text_secondary)));
    b.setBackground(
        new RippleDrawable(ColorStateList.valueOf(color(c, R.color.op_outline)), null, null));
    b.setContentDescription(description);
    b.setTooltipText(description);
    b.setOnClickListener(v -> action.run());
    b.setLayoutParams(
        new LinearLayout.LayoutParams(dp(c, UiMetrics.ICON_BUTTON_DP), dp(c, UiMetrics.ICON_BUTTON_DP)));
    return b;
  }

  // ---- Status / readiness checklist ----

  static int levelColor(Context c, Readiness.Level level) {
    if (level == null) return color(c, R.color.op_text_secondary);
    switch (level) {
      case OK:
        return color(c, R.color.op_success);
      case WARN:
        return color(c, R.color.op_warning);
      case FAIL:
        return color(c, R.color.op_danger);
      default:
        return color(c, R.color.op_text_secondary);
    }
  }

  private static int levelContainer(Context c, Readiness.Level level) {
    if (level == null) return color(c, R.color.op_surface_high);
    switch (level) {
      case OK:
        return color(c, R.color.op_success_container);
      case WARN:
        return color(c, R.color.op_warning_container);
      case FAIL:
        return color(c, R.color.op_danger_container);
      default:
        return color(c, R.color.op_surface_high);
    }
  }

  /** Colored, text-labeled state pill: green OK, amber WARN, red FAIL, gray otherwise. */
  static TextView levelPill(Context c, Readiness.Level level, String label) {
    int fg = levelColor(c, level);
    int bg = levelContainer(c, level);
    TextView t = new TextView(c);
    t.setText(label);
    textSize(t, LABEL);
    t.setTypeface(medium());
    t.setLetterSpacing(0.04f);
    t.setTextColor(fg);
    t.setSingleLine(true);
    t.setEllipsize(TextUtils.TruncateAt.END);
    t.setGravity(Gravity.CENTER_VERTICAL);
    t.setBackground(rounded(c, bg, 999));
    t.setPadding(dp(c, 9), dp(c, 3), dp(c, 10), dp(c, 3));
    GradientDrawable dot = new GradientDrawable();
    dot.setShape(GradientDrawable.OVAL);
    dot.setColor(fg);
    dot.setSize(dp(c, 7), dp(c, 7));
    t.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
    t.setCompoundDrawablePadding(dp(c, 5));
    return t;
  }

  /**
   * Tappable readiness checklist row: status dot + label + short helper line + state pill and a
   * refresh hint (or a small spinner while this row is being re-checked). The whole row is the
   * tap target with a clipped ripple, so tapping anywhere re-runs that one check.
   */
  static LinearLayout checkRow(
      LinearLayout parent,
      String item,
      Readiness.Check check,
      boolean checking,
      Runnable onTap) {
    Context c = parent.getContext();
    LinearLayout row = new LinearLayout(c);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(dp(c, UiMetrics.CHECK_ROW_HEIGHT_DP));
    row.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
    row.setClickable(true);
    row.setFocusable(true);
    row.setBackground(
        new RippleDrawable(
            ColorStateList.valueOf(color(c, R.color.op_outline)),
            null,
            rounded(c, 0xffffffff, UiTokens.FIELD_RADIUS_DP)));
    row.setContentDescription(
        check.label
            + ", "
            + check.pill
            + (checking ? Lang.t("a11y_checking") : Lang.t("a11y_tap_recheck")));
    row.setOnClickListener(v -> onTap.run());

    int dotColor = levelColor(c, check.level);
    View dot = new View(c);
    GradientDrawable dotBg = new GradientDrawable();
    dotBg.setShape(GradientDrawable.OVAL);
    dotBg.setColor(dotColor);
    dot.setBackground(dotBg);
    LinearLayout.LayoutParams dp =
        new LinearLayout.LayoutParams(dp(c, 9), dp(c, 9));
    dp.setMargins(dp(c, 2), 0, dp(c, 12), 0);
    row.addView(dot, dp);

    LinearLayout words = new LinearLayout(c);
    words.setOrientation(LinearLayout.VERTICAL);
    final boolean stacked =
        NarrowLayout.stackCheckPill(c.getResources().getConfiguration().screenWidthDp);
    TextView name = new TextView(c);
    name.setText(check.label);
    textSize(name, BODY);
    name.setTypeface(medium());
    name.setTextColor(color(c, R.color.op_text));
    if (stacked) {
      // The pill sits below the label, so the label has the whole row width: wrap a long
      // 6-language label onto at most two lines instead of cutting it to one.
      name.setSingleLine(false);
      name.setMaxLines(2);
    } else {
      name.setSingleLine(true);
    }
    name.setEllipsize(TextUtils.TruncateAt.END);
    words.addView(name);
    TextView detail = new TextView(c);
    detail.setText(check.detail);
    textSize(detail, CAPTION);
    detail.setTextColor(color(c, R.color.op_text_muted));
    detail.setLineSpacing(0, 1.12f);
    detail.setPadding(0, dp(c, 2), 0, 0);
    words.addView(detail);
    LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1);
    wp.setMargins(0, 0, dp(c, 10), 0);
    row.addView(words, wp);

    TextView pill = levelPill(c, check.level, check.pill);
    // v1.1.6: in a narrow window (multi-window / split-screen, 360–480 dp) a long pill such as
    // "Нужно применить снова" would squeeze the single-line label to a few characters, so the
    // pill moves under the label instead of staying at the right edge.
    if (stacked) {
      LinearLayout.LayoutParams inline = new LinearLayout.LayoutParams(-2, -2);
      inline.setMargins(0, dp(c, 4), 0, 0);
      words.addView(pill, inline);
    } else {
      row.addView(pill, new LinearLayout.LayoutParams(-2, -2));
    }

    if (checking) {
      ProgressBar pb = new ProgressBar(c, null, android.R.attr.progressBarStyleSmall);
      pb.setIndeterminateTintList(ColorStateList.valueOf(color(c, R.color.op_primary)));
      LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(c, 16), dp(c, 16));
      pp.setMargins(dp(c, 8), 0, 0, 0);
      row.addView(pb, pp);
    } else {
      ImageView hint = icon(c, R.drawable.op_ic_refresh, color(c, R.color.op_text_muted), 16);
      LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(c, 16), dp(c, 16));
      hp.setMargins(dp(c, 8), 0, 0, 0);
      row.addView(hint, hp);
    }
    parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    return row;
  }

  /** Neutral capsule chip for font facts (format, axes, size). */
  static TextView chip(Context c, String label, int fgRes, int bgRes) {
    TextView t = new TextView(c);
    t.setText(label);
    textSize(t, LABEL);
    t.setTypeface(medium());
    t.setTextColor(color(c, fgRes));
    t.setBackground(rounded(c, color(c, bgRes), 999));
    t.setPadding(dp(c, 10), dp(c, 4), dp(c, 10), dp(c, 4));
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
    p.setMargins(0, dp(c, 4), dp(c, 6), 0);
    t.setLayoutParams(p);
    return t;
  }

  /**
   * Row of chips that flows onto extra lines when it does not fit the card width (v1.1.6).
   * On a full-width tablet the chips stay on one line like before; in a 360–480 dp window the
   * Russian/Thai chip set (format · axes · size, Korean · Latin) wraps instead of being clipped
   * at the right card edge. Chips keep their own 6 dp right / 4 dp top margins as the gaps.
   */
  static ViewGroup chipFlow(Context c) {
    return new FlowLayout(c);
  }

  /** Minimal wrap layout for chips (rows of children broken at the available width). */
  private static final class FlowLayout extends ViewGroup {
    FlowLayout(Context c) {
      super(c);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
      int widthMode = MeasureSpec.getMode(widthMeasureSpec);
      int widthSize = MeasureSpec.getSize(widthMeasureSpec);
      int available =
          widthMode == MeasureSpec.UNSPECIFIED
              ? Integer.MAX_VALUE
              : Math.max(0, widthSize - getPaddingLeft() - getPaddingRight());
      int x = 0;
      int y = 0;
      int rowHeight = 0;
      int maxRow = 0;
      for (int i = 0; i < getChildCount(); i++) {
        View child = getChildAt(i);
        if (child.getVisibility() == GONE) continue;
        measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0);
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
        int cw = child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
        int ch = child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin;
        if (x > 0 && x + cw > available) {
          maxRow = Math.max(maxRow, x);
          x = 0;
          y += rowHeight;
          rowHeight = 0;
        }
        x += cw;
        rowHeight = Math.max(rowHeight, ch);
      }
      maxRow = Math.max(maxRow, x);
      int height = getPaddingTop() + y + rowHeight + getPaddingBottom();
      int measuredWidth =
          widthMode == MeasureSpec.EXACTLY
              ? widthSize
              : Math.min(maxRow + getPaddingLeft() + getPaddingRight(), widthSize);
      setMeasuredDimension(measuredWidth, resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
      int available = Math.max(0, getWidth() - getPaddingLeft() - getPaddingRight());
      int x = 0;
      int y = 0;
      int rowHeight = 0;
      for (int i = 0; i < getChildCount(); i++) {
        View child = getChildAt(i);
        if (child.getVisibility() == GONE) continue;
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
        int cw = child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
        int ch = child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin;
        if (x > 0 && x + cw > available) {
          x = 0;
          y += rowHeight;
          rowHeight = 0;
        }
        int left = getPaddingLeft() + x + lp.leftMargin;
        int top = getPaddingTop() + y + lp.topMargin;
        child.layout(left, top, left + child.getMeasuredWidth(), top + child.getMeasuredHeight());
        x += cw;
        rowHeight = Math.max(rowHeight, ch);
      }
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
      return new MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    public LayoutParams generateLayoutParams(android.util.AttributeSet attrs) {
      return new MarginLayoutParams(getContext(), attrs);
    }

    @Override
    protected LayoutParams generateLayoutParams(LayoutParams p) {
      return p instanceof MarginLayoutParams ? p : new MarginLayoutParams(p);
    }

    @Override
    protected boolean checkLayoutParams(LayoutParams p) {
      return p instanceof MarginLayoutParams;
    }
  }

  // ---- Explanations ----

  /**
   * v0.3.5 (PadCTS v1.3.11 parity): a full-width tappable caption row for a failed update-check
   * history line — opens the failure-detail dialog. 48 dp minimum touch target, focusable and
   * clickable with a ripple, wraps up to 4 lines at large fonts, no decorative icon. TalkBack
   * reads {@code contentDesc} (the visible line plus "tap to see the error reason"), set by the
   * caller.
   */
  static LinearLayout detailRow(
      LinearLayout parent, String value, String contentDesc, Runnable action) {
    return detailRow(parent, value, contentDesc, action, null);
  }

  /**
   * v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): the same 48 dp detail row with an optional
   * long-press action — a failed download row long-pressed copies its masked detail (TalkBack
   * exposes the long click as a standard action).
   */
  static LinearLayout detailRow(
      LinearLayout parent,
      String value,
      String contentDesc,
      Runnable action,
      Runnable longPressAction) {
    Context c = parent.getContext();
    LinearLayout row = new LinearLayout(c);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));
    row.setClickable(true);
    row.setFocusable(true);
    row.setBackground(
        new RippleDrawable(
            ColorStateList.valueOf(color(c, R.color.op_outline)),
            null,
            rounded(c, 0xffffffff, UiTokens.FIELD_RADIUS_DP)));
    row.setContentDescription(contentDesc);
    TextView label = new TextView(c);
    label.setText(value);
    textSize(label, CAPTION);
    label.setTextColor(color(c, R.color.op_text_muted));
    label.setLineSpacing(0, 1.16f);
    label.setSingleLine(false);
    label.setMaxLines(4);
    label.setEllipsize(TextUtils.TruncateAt.END);
    label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    row.addView(label, new LinearLayout.LayoutParams(-1, -2));
    row.setOnClickListener(v -> action.run());
    if (longPressAction != null) {
      row.setLongClickable(true);
      row.setOnLongClickListener(
          v -> {
            longPressAction.run();
            return true;
          });
    }
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.setMargins(0, 0, 0, dp(c, UiTokens.ITEM_GAP_DP / 2));
    parent.addView(row, p);
    return row;
  }

  /**
   * v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): a ScrollView that never grows taller than
   * {@code maxPx} — a long failure reason (200 chars at 1.15×) scrolls inside the download-detail
   * dialog instead of pushing its buttons off a 360 dp screen. Content shorter than the cap keeps
   * its natural height, and a missing screen height (cap 0) falls back to the normal measure so
   * the body never collapses to zero height.
   */
  static ScrollView cappedScroll(Context c, View content, int maxPx) {
    final int cap = Math.max(0, maxPx);
    ScrollView sv =
        new ScrollView(c) {
          @Override
          protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            if (cap <= 0) {
              super.onMeasure(widthMeasureSpec, heightMeasureSpec);
              return;
            }
            super.onMeasure(
                widthMeasureSpec,
                View.MeasureSpec.makeMeasureSpec(cap, View.MeasureSpec.AT_MOST));
          }
        };
    sv.setFillViewport(false);
    sv.setVerticalScrollBarEnabled(true);
    sv.addView(
        content,
        new android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    return sv;
  }

  /** Highlighted note with an icon: information, caution or a problem that needs attention. */
  static LinearLayout callout(LinearLayout parent, Tone tone, String title, String text) {
    Context c = parent.getContext();
    int fg, bg, glyph;
    switch (tone) {
      case WARNING:
        fg = R.color.op_warning;
        bg = R.color.op_warning_container;
        glyph = R.drawable.op_ic_warning;
        break;
      case DANGER:
        fg = R.color.op_danger;
        bg = R.color.op_danger_container;
        glyph = R.drawable.op_ic_warning;
        break;
      case SUCCESS:
        fg = R.color.op_success;
        bg = R.color.op_success_container;
        glyph = R.drawable.op_ic_check_circle;
        break;
      default:
        fg = R.color.op_primary;
        bg = R.color.op_primary_container;
        glyph = R.drawable.op_ic_info;
    }
    // v0.2.3: flat note — no rounded box inside the borderless section (no box-in-box). Only a
    // small coloured icon + text on the canvas.
    LinearLayout box = new LinearLayout(c);
    box.setBackground(null);
    box.setPadding(0, dp(c, UiTokens.ITEM_GAP_DP), 0, dp(c, UiTokens.ITEM_GAP_DP));
    ImageView i = icon(c, glyph, color(c, fg), 18);
    ((LinearLayout.LayoutParams) i.getLayoutParams()).setMargins(0, dp(c, 1), dp(c, 12), 0);
    box.addView(i);
    LinearLayout words = new LinearLayout(c);
    words.setOrientation(LinearLayout.VERTICAL);
    if (title != null) {
      TextView t = styled(words, title, BODY, fg, true);
      t.setPadding(0, 0, 0, dp(c, 2));
    }
    styled(words, text, CAPTION + 1, R.color.op_text, false);
    box.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.setMargins(0, 0, 0, 0);
    parent.addView(box, p);
    return box;
  }

  /** Collapsible section; its open/closed state is remembered under the given key. */
  static LinearLayout disclosure(
      LinearLayout parent, String title, String key, boolean openByDefault) {
    Context c = parent.getContext();
    android.content.SharedPreferences prefs =
        c.getSharedPreferences("ui", Context.MODE_PRIVATE);
    String pref = "open." + key;
    LinearLayout row = new LinearLayout(c);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setClickable(true);
    row.setFocusable(true);
    row.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));
    row.setBackground(
        new RippleDrawable(
            ColorStateList.valueOf(color(c, R.color.op_outline)),
            null,
            rounded(c, 0xffffffff, UiTokens.FIELD_RADIUS_DP)));
    TextView label = new TextView(c);
    label.setText(title);
    textSize(label, BODY);
    label.setTypeface(medium());
    label.setTextColor(color(c, R.color.op_text));
    row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
    ImageView chevron = icon(c, R.drawable.op_ic_expand_more, color(c, R.color.op_text_secondary), 24);
    // v0.3.6 steering: the chevron spans the whole 48 dp row height and never takes its own
    // click or focus — the header row itself is the single tap target, so the text, the empty
    // space and the chevron's top or bottom all expand/collapse the section the same way.
    chevron.setScaleType(ImageView.ScaleType.CENTER);
    chevron.setClickable(false);
    chevron.setFocusable(false);
    chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    row.addView(
        chevron,
        new LinearLayout.LayoutParams(dp(c, 24), dp(c, UiTokens.MIN_TOUCH_DP)));
    LinearLayout content = new LinearLayout(c);
    content.setOrientation(LinearLayout.VERTICAL);
    boolean open;
    try {
      // v0.1.1: a stored value of another type used to throw ClassCastException here.
      // v0.1.3: the read goes through the shared SafePrefs helper.
      open = SafePrefs.bool(prefs, pref, openByDefault);
    } catch (RuntimeException e) {
      open = openByDefault;
    }
    content.setVisibility(open ? View.VISIBLE : View.GONE);
    chevron.setRotation(open ? 180 : 0);
    row.setContentDescription(
        title + (open ? Lang.t("a11y_expanded") : Lang.t("a11y_collapsed")));
    row.setOnClickListener(
        v -> {
          boolean show = content.getVisibility() != View.VISIBLE;
          content.setVisibility(show ? View.VISIBLE : View.GONE);
          chevron.animate().rotation(show ? 180 : 0).setDuration(150).start();
          row.setContentDescription(
              title + (show ? Lang.t("a11y_expanded") : Lang.t("a11y_collapsed")));
          prefs.edit().putBoolean(pref, show).apply();
        });
    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
    rp.setMargins(0, dp(c, 8), 0, 0);
    parent.addView(row, rp);
    parent.addView(content, new LinearLayout.LayoutParams(-1, -2));
    return content;
  }

  // ---- v0.2.5 numeric field: tap-to-type + −/+ stepper + explicit range error

  /** Called when a numeric field becomes a valid value (typing or stepper). */
  interface NumberChange {
    void onValue(int value);
  }

  /**
   * v0.2.5 (steering: every numeric field needs picker + one-step up/down + direct keypad entry,
   * and an out-of-range entry must say so instead of silently clamping): a horizontal
   * [−] [number EditText] [+] row with a live inline error line. Typing the number opens the
   * numeric keypad ({@code TYPE_CLASS_NUMBER}), −/+ moves one step and clamps; out-of-range or
   * blank text shows {@link NumberField#errorText} / {@link NumberField#requiredText} and keeps
   * {@link #isValid()} false so the caller's confirm/apply is blocked until it is fixed.
   */
  static final class NumberControl {
    final LinearLayout root;
    final EditText edit;
    final TextView error;
    final int min;
    final int max;
    final int step;
    final String label;
    final NumberChange change;
    int value;
    boolean valid;
    private boolean silent;
    /** v0.2.7: draft slot id (alert_min, glass_card, glass_dock, dock_speed), "" when unbound. */
    private String draftId = "";

    NumberControl(
        Context c,
        int value,
        int min,
        int max,
        int step,
        String label,
        String desc,
        NumberChange change) {
      this.min = min;
      this.max = max;
      this.step = Math.max(1, step);
      this.label = label == null ? "" : label;
      this.change = change;
      this.value = NumberField.clamp(value, min, max);
      this.valid = true;

      root = new LinearLayout(c);
      root.setOrientation(LinearLayout.VERTICAL);
      LinearLayout row = new LinearLayout(c);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(Gravity.CENTER_VERTICAL);

      Button minus = stepButton(c, "−", Lang.f("number_decrease", this.label));
      row.addView(minus, new LinearLayout.LayoutParams(dp(c, UiTokens.MIN_TOUCH_DP), dp(c, UiTokens.MIN_TOUCH_DP)));

      edit = new EditText(c);
      edit.setInputType(InputType.TYPE_CLASS_NUMBER);
      edit.setFilters(new InputFilter[] {new InputFilter.LengthFilter(NumberField.MAX_DIGITS)});
      textSize(edit, TITLE);
      edit.setTypeface(medium());
      edit.setTextColor(color(c, R.color.op_text));
      edit.setGravity(Gravity.CENTER);
      edit.setSingleLine(true);
      edit.setSelectAllOnFocus(true);
      edit.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
      edit.setContentDescription(desc == null ? this.label : desc);
      edit.setTooltipText(desc == null ? this.label : desc);
      GradientDrawable bg = rounded(c, color(c, R.color.op_surface_high), 12);
      bg.setStroke(Math.max(1, dp(c, 1)), color(c, R.color.op_choice_stroke));
      edit.setBackground(bg);
      edit.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
      edit.setMinHeight(dp(c, UiTokens.MIN_TOUCH_DP));
      edit.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));
      edit.setText(String.valueOf(this.value));
      LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(dp(c, 76), dp(c, UiTokens.MIN_TOUCH_DP));
      elp.setMargins(dp(c, 8), 0, dp(c, 8), 0);
      row.addView(edit, elp);

      Button plus = stepButton(c, "+", Lang.f("number_increase", this.label));
      row.addView(plus, new LinearLayout.LayoutParams(dp(c, UiTokens.MIN_TOUCH_DP), dp(c, UiTokens.MIN_TOUCH_DP)));
      root.addView(row, new LinearLayout.LayoutParams(-1, -2));

      error = new TextView(c);
      textSize(error, CAPTION);
      error.setTextColor(color(c, R.color.op_danger));
      error.setLineSpacing(0, 1.15f);
      error.setPadding(0, dp(c, 4), 0, 0);
      error.setVisibility(View.GONE);
      root.addView(error, new LinearLayout.LayoutParams(-1, -2));

      minus.setOnClickListener(
          v -> stepBy(-this.step, c));
      plus.setOnClickListener(
          v -> stepBy(this.step, c));
      edit.addTextChangedListener(
          new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
              if (silent) return;
              validate(s == null ? "" : s.toString());
            }
          });
    }

    private Button stepButton(Context c, String glyph, String description) {
      Button b = new Button(c);
      b.setText(glyph);
      b.setAllCaps(false);
      textSize(b, HEADING);
      b.setTypeface(medium());
      b.setStateListAnimator(null);
      b.setBackgroundTintList(null);
      applyButtonPalette(b, c, R.color.op_surface_high, R.color.op_text);
      b.setMinWidth(dp(c, UiTokens.MIN_TOUCH_DP));
      b.setMinimumWidth(dp(c, UiTokens.MIN_TOUCH_DP));
      b.setMinHeight(dp(c, UiTokens.MIN_TOUCH_DP));
      b.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));
      b.setPadding(0, 0, 0, 0);
      b.setContentDescription(description);
      b.setTooltipText(description);
      return b;
    }

    private void stepBy(int delta, Context c) {
      int next =
          NumberField.stepFromText(
              edit.getText() == null ? "" : edit.getText().toString(), value, delta, min, max);
      silent = true;
      edit.setText(String.valueOf(next));
      silent = false;
      value = next;
      valid = true;
      error.setVisibility(View.GONE);
      edit.setSelection(edit.getText().length());
      if (change != null) change.onValue(next);
    }

    private void validate(String raw) {
      int st = NumberField.state(raw, min, max);
      if (st == NumberField.STATE_VALID) {
        int v = NumberField.parse(raw);
        value = v;
        valid = true;
        error.setVisibility(View.GONE);
        if (change != null) change.onValue(v);
      } else {
        valid = false;
        error.setText(
            st == NumberField.STATE_EMPTY
                ? NumberField.requiredText(label, min, max)
                : NumberField.errorText(label, min, max));
        error.setVisibility(View.VISIBLE);
      }
    }

    /** Current valid value (last valid entry when the field is currently invalid). */
    int value() {
      return value;
    }

    /** True only when the text currently shown is a whole number inside [min, max]. */
    boolean isValid() {
      return valid;
    }

    /**
     * Re-checks the current text and shows the inline error when it is not valid (used by a
     * confirm button so an out-of-range entry cannot be applied and says why).
     */
    boolean checkForConfirm() {
      String raw = edit.getText() == null ? "" : edit.getText().toString();
      validate(raw);
      return valid;
    }

    /** v0.2.7: binds this field to a draft slot id (saved across onPause / recreation / language). */
    void setDraftId(String id) {
      draftId = id == null ? "" : id;
    }

    String draftId() {
      return draftId;
    }

    /** v0.2.7: current text in the field. */
    String currentText() {
      return edit.getText() == null ? "" : edit.getText().toString();
    }

    /**
     * v0.2.7: the text to keep as a draft for the applied value this field shows, or null when
     * the field simply shows its applied value (nothing to keep). A blank field returns "" — a
     * blank box with its "enter a value" error is a draft too.
     */
    String draftForStorage() {
      return draftForStorageAgainst(this.value);
    }

    /** Draft text compared with an already-persisted value (the alert dialog's saved minutes). */
    String draftForStorageAgainst(int persistedValue) {
      String raw = currentText();
      String cleaned = NumberField.draftText(raw);
      int st = NumberField.state(cleaned, min, max);
      if (st == NumberField.STATE_VALID && cleaned.equals(String.valueOf(persistedValue))) {
        return null;
      }
      return cleaned;
    }

    /**
     * v0.2.7: restores a saved draft — puts the typed text back and shows the inline range error
     * when it is not valid. Never fires {@link #change}: a draft can never be applied by itself.
     */
    boolean restoreDraft(String raw) {
      if (raw == null) return false;
      String t = NumberField.draftText(raw);
      silent = true;
      edit.setText(t);
      edit.setSelection(edit.getText().length());
      silent = false;
      int st = NumberField.state(t, min, max);
      if (st == NumberField.STATE_VALID) {
        value = NumberField.parse(t);
        valid = true;
        error.setVisibility(View.GONE);
      } else {
        valid = false;
        error.setText(
            st == NumberField.STATE_EMPTY
                ? NumberField.requiredText(label, min, max)
                : NumberField.errorText(label, min, max));
        error.setVisibility(View.VISIBLE);
      }
      return true;
    }

    /** Updates from a slider drag without firing the change callback or an error. */
    void syncFromOutside(int v) {
      int cl = NumberField.clamp(v, min, max);
      value = cl;
      valid = true;
      silent = true;
      if (!String.valueOf(cl).equals(edit.getText() == null ? "" : edit.getText().toString())) {
        edit.setText(String.valueOf(cl));
      }
      silent = false;
      error.setVisibility(View.GONE);
    }
  }

  /** Adds a {@link NumberControl} to {@code parent} (full width) and returns it. */
  static NumberControl numberControl(
      LinearLayout parent, int value, int min, int max, int step, String label, NumberChange change) {
    Context c = parent.getContext();
    String desc = Lang.f("number_input_desc", label, min, max);
    NumberControl ctl = new NumberControl(c, value, min, max, step, label, desc, change);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.setMargins(0, dp(c, 8), 0, 0);
    parent.addView(ctl.root, lp);
    return ctl;
  }

  /** LinearLayout capped at a maximum width, centered by its parent. */
  private static final class Clamped extends LinearLayout {
    private final int max;

    Clamped(Context c, int max) {
      super(c);
      this.max = max;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
      int size = MeasureSpec.getSize(widthSpec);
      if (size > max) widthSpec = MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY);
      super.onMeasure(widthSpec, heightSpec);
    }
  }
}
