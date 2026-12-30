// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — narrow-window (multi-window / split-screen) layout rules. Pure Java (no Android
// imports) so LongLabelTest can verify the label budget at 360–480 dp on the desktop JVM.
package dev.warage.padguard;

/**
 * Layout decisions for narrow windows (v1.1.6).
 *
 * <p>On a tablet in full screen (≥ 600 dp wide) the 5-up launcher icon row and the single-line
 * readiness rows (label | pill | refresh hint) have plenty of room. In a multi-window or
 * split-screen window the same screen can be only 360–480 dp wide:
 *
 * <ul>
 *   <li>5 icon cells get ~58 dp each at 360 dp, less than the widest 12 sp icon label
 *       (Thai "ไทเทเนียม" ≈ 96 dp, Japanese "バーガンディ" ≈ 72 dp) — the single-line label is
 *       clipped. Below {@link #ICON_FIVE_MIN_DP} the grid uses {@link #ICON_THREE_COLUMNS}
 *       columns (3 + 2 with a spacer) so every label fits.
 *   <li>a right-hand state pill such as Russian "Нужно применить снова" takes ~200 dp, leaving
 *       the single-line label of a readiness row almost no width at 360 dp. Below the full-width
 *       tablet threshold ({@link #WIDE_MIN_DP}) the pill moves under the label instead.
 *   <li>the font-fact chips (format · axes · size, Korean/Latin) are wider than a 360–480 dp card
 *       in Russian/Thai, so their row flows onto extra lines ({@code Views.chipFlow}).
 * </ul>
 */
public final class NarrowLayout {
  private NarrowLayout() {}

  /** Full-width tablet layout threshold, the same 600 dp used by {@code Views.wide()}. */
  public static final int WIDE_MIN_DP = 600;

  /** Maximum readable content width (dp) — mirrors {@code Views.READABLE_WIDTH} (960). */
  public static final int READABLE_WIDTH_DP = 960;

  /**
   * v0.2.5 landscape/wide audit: left x (dp) where page content (and now the top bar) begins on a
   * centred, width-capped page. On a 1280 dp landscape tablet the page is capped at 960 dp and
   * centred (160 dp each side) + 24 dp side padding = 184 dp; at 800 dp it is 24 dp; at 360 dp
   * (narrow padding 16 dp) it is 16 dp.
   */
  public static float contentLeftDp(int screenWidthDp) {
    float pageWidth = Math.min(READABLE_WIDTH_DP, screenWidthDp);
    return (screenWidthDp - pageWidth) / 2f + pageSideDp(screenWidthDp);
  }

  /** Narrow (multi-window) range checked by the tests: 360 dp … 480 dp. */
  public static final int NARROW_MIN_DP = 360;
  public static final int NARROW_MAX_DP = 480;

  /**
   * From this screen width up the card content (screen − 2×16 side − 2×18 card padding) divided
   * by 5 still leaves ≥ 96 dp per icon cell, enough for the widest 12 sp icon label.
   */
  public static final int ICON_FIVE_MIN_DP = 560;

  public static final int ICON_FIVE_COLUMNS = 5;
  public static final int ICON_THREE_COLUMNS = 3;

  /**
   * Below the full-width tablet threshold the readiness state pill is placed under the label
   * instead of beside it: side by side, a ~200 dp pill leaves the single-line label only
   * ~90–140 dp at 360–480 dp, cutting even short labels mid-word.
   */
  public static final int STACK_PILL_BELOW_DP = WIDE_MIN_DP;

  /** 5 icon columns on full-width screens, 3 columns in narrow windows. */
  public static int iconColumns(int screenWidthDp) {
    return screenWidthDp >= ICON_FIVE_MIN_DP ? ICON_FIVE_COLUMNS : ICON_THREE_COLUMNS;
  }

  /**
   * v0.0.4: in the narrow 3-column grid the 12 sp icon label may wrap onto a second line instead
   * of being cut with an ellipsis. At 360 dp one cell is only ~97 dp wide (minus 2×4 dp cell
   * padding = ~89 dp of text), while Russian "Страж уведомлений" (~110 dp) and Thai
   * "การ์ดแจ้งเตือน" overflow a single line. On the wide 5-column grid every label stays on one
   * line.
   */
  public static boolean iconLabelWraps(int screenWidthDp) {
    return iconColumns(screenWidthDp) == ICON_THREE_COLUMNS;
  }

  /** Horizontal text budget of one icon cell label (cell width minus the 4 dp side padding). */
  public static float iconLabelBudgetDp(int screenWidthDp) {
    return iconCellWidthDp(screenWidthDp, iconColumns(screenWidthDp)) - 8f;
  }

  /** True when a readiness row should put its state pill under the label (narrow window). */
  public static boolean stackCheckPill(int screenWidthDp) {
    return screenWidthDp < STACK_PILL_BELOW_DP;
  }

  /** Horizontal padding of the page body for the given screen width (Views.page: 16 / 24 dp). */
  public static int pageSideDp(int screenWidthDp) {
    return screenWidthDp >= WIDE_MIN_DP ? UiTokens.SPACE_LARGE_DP : UiTokens.SPACE_MEDIUM_DP;
  }

  /** True when a top bar (or page) should use the wide 24 dp side padding (>= 600 dp). */
  public static boolean wideScreen(int screenWidthDp) {
    return screenWidthDp >= WIDE_MIN_DP;
  }

  /** Width of a borderless section's content area (page side padding only — v0.2.3 no card box). */
  public static float cardContentWidthDp(int screenWidthDp) {
    return screenWidthDp - 2f * pageSideDp(screenWidthDp); // v0.2.3 borderless section: page gutter only
  }

  /** Width of one icon cell in an N-column icon row at the given screen width. */
  public static float iconCellWidthDp(int screenWidthDp, int columns) {
    if (columns <= 0) return 0f;
    return cardContentWidthDp(screenWidthDp) / columns;
  }

  /**
   * v1.1.7: text width left for one label in a horizontal k-up button row. The design system's
   * button (Views.styledButton) is 15 sp with 18 dp left/right padding and an 8 dp right margin
   * between buttons in a horizontal row. At 360 dp the 3-up Liquid Glass row left only ~53 dp
   * per button (~93 dp at 480 dp), so Russian "✓ Прозрачный" (~113 dp) wrapped onto two lines.
   */
  public static float buttonTextBudgetDp(int screenWidthDp, int columns) {
    if (columns <= 0) return 0f;
    float button = (cardContentWidthDp(screenWidthDp) - 8f * columns) / columns;
    return button - 36f;
  }

  /** True when a k-up horizontal button row leaves room for {@code labelDp} on one line. */
  public static boolean buttonRowFits(int screenWidthDp, int columns, float labelDp) {
    return labelDp <= buttonTextBudgetDp(screenWidthDp, columns);
  }

  /**
   * Historical v1.1.7 constant: the width from which the old 3-up Liquid Glass preset button row
   * fit the widest label (Russian "✓ Прозрачный" ≈ 108 dp): 523 dp. v1.2 replaced that row with
   * the 0–100% SeekBar slider; kept for budget checks of other k-up rows.
   */
  public static final int THREE_UP_FITS_MIN_DP = 523;

  // ------------------------------------------------ v0.1.9 dialog height cap

  /** v0.1.9: a dialog box never grows past this share (%) of the screen height (PayCal v0.2.3 rule). */
  public static final int DIALOG_MAX_HEIGHT_PERCENT = 85;

  /**
   * v0.1.9: maximum height (px) of a dialog box — 85% of the screen height. Inside this cap the
   * title/body scroll in a weight=1 ScrollView and the bottom buttons sit in a pinned footer, so
   * the buttons stay on screen on a 360 dp phone, in landscape rotation and on a tablet.
   */
  public static int dialogMaxHeightPx(int screenHeightPx) {
    if (screenHeightPx <= 0) return 0;
    return (int) Math.round(screenHeightPx * (DIALOG_MAX_HEIGHT_PERCENT / 100.0));
  }

  /**
   * v0.1.9: height (px) left for the scrolling dialog content once the pinned footer takes its
   * share of the capped box. Always non-negative; a footer taller than the cap would leave 0.
   */
  public static int dialogScrollHeightPx(int screenHeightPx, int footerHeightPx) {
    int cap = dialogMaxHeightPx(screenHeightPx);
    return Math.max(0, cap - Math.max(0, footerHeightPx));
  }

  // ------------------------------------------------ v0.1.10 deterministic dialog budget

  /**
   * v0.1.10: whole-dialog height budget (px) — {@code max(240 dp floor, min(85% screen cap,
   * window height if the window bounds the measure))}.
   *
   * <p>The v0.1.9 dialog tried to fit short content by flipping the ScrollView's LayoutParams
   * ({@code height=0, weight=1} ↔ {@code WRAP_CONTENT, weight=0}) between two measure passes.
   * On a tablet in landscape (short window height) that fragile toggle could leave the
   * ScrollView measured at 0 px, so the update popup showed its footer buttons but no text.
   * v0.1.10 computes the cap once, deterministically, from the live display height and the
   * window height the system hands to the dialog, with a 240 dp floor so the box never
   * collapses in a short landscape window.
   *
   * @param screenCapPx 85% of the current display height in px ({@link #dialogMaxHeightPx})
   * @param minHeightPx 240 dp floor in px
   * @param windowHeightPx height size the window passes to the dialog (ignored when unbounded)
   * @param windowBounded true when the window height measure is EXACTLY or AT_MOST
   */
  public static int dialogBudgetHeightPx(
      int screenCapPx, int minHeightPx, int windowHeightPx, boolean windowBounded) {
    int capped =
        windowBounded
            ? Math.min(Math.max(0, screenCapPx), Math.max(0, windowHeightPx))
            : Math.max(0, screenCapPx);
    return Math.max(Math.max(0, minHeightPx), capped);
  }

  /**
   * v0.1.13: maximum width (dp) of a horizontal action-button row on a wide screen. On a landscape
   * tablet (960×540 / 800×480 dp) a card is 868 / 708 dp wide, and a button row that fills it
   * stretched the two buttons over the whole screen. A wide row is now capped at 420 dp and
   * aligned to the end of the card (PayCal v0.2.9 rule); narrow screens keep the full card width.
   */
  public static final int ACTION_ROW_MAX_DP = 420;

  /** v0.1.13: width (dp) of a horizontal action row: 420 dp on wide screens, card width otherwise. */
  public static float actionRowWidthDp(int screenWidthDp) {
    if (screenWidthDp >= WIDE_MIN_DP) return ACTION_ROW_MAX_DP;
    return Math.max(0f, cardContentWidthDp(screenWidthDp));
  }

  /**
   * v0.1.13: from this width up a SETTINGS accordion header can put its 17 sp title and its
   * 13 sp live status on one row (title wraps to at most 2 lines). Below it the status sits on
   * its own line under the title: at 360–720 dp the card content (292–588 dp) minus the longest
   * Russian title (about 508 dp at 17 sp × 1.15 in the conservative width estimate) and a status
   * line (about 265 dp) would leave the title less than two lines.
   */
  public static final int SETTINGS_INLINE_MIN_DP = 720;

  /** True when the SETTINGS accordion header stacks its status under the title. */
  public static boolean stackSettingsStatus(int screenWidthDp) {
    return screenWidthDp < SETTINGS_INLINE_MIN_DP;
  }

  /**
   * v0.1.10: maximum height (px) of the scrolling dialog content —
   * {@code max(72 dp floor, budget - chrome)}, where chrome is the frame padding plus the pinned
   * footer buttons. The 72 dp floor keeps the title, version line and notes scrollable even when
   * an unusually tall footer eats the whole budget (a 360 dp landscape window still shows the
   * 3-button footer and a 104 dp scroll area).
   */
  public static int dialogScrollMaxHeightPx(int budgetPx, int chromePx, int minScrollPx) {
    return Math.max(Math.max(0, minScrollPx), budgetPx - Math.max(0, chromePx));
  }

  /**
   * v0.3.14 (PadCTS v1.3.23 · PadFont v1.3.20 parity): the dialog box height cap — the 85 %
   * budget, except when the fixed chrome plus the minimum scroll floor is taller (a short window
   * with a long vertical button column): then only as tall as chrome + scroll, so the bottom
   * buttons are never pushed off screen while the body still scrolls.
   */
  public static int dialogBoxCapPx(int measureCapPx, int chromePx, int scrollMaxPx) {
    int cap = Math.max(0, measureCapPx);
    int needed = Math.max(0, chromePx) + Math.max(0, scrollMaxPx);
    return Math.max(cap, needed);
  }
}
