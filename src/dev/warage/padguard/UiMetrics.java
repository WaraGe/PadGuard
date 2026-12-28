// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.1.12 compact sizing / typography budget (pure Java, no Android imports).
//
// The v0.1.11 UI used a 15 sp button label in a 50 dp pill with 18/12 dp padding and 20 sp card /
// dialog titles. On a tablet that read as an oversized wall of buttons and text, and the update
// popup's 20 sp title + 14 sp notes overflowed the short landscape scroll area. v0.1.12 moves every
// view onto one compact scale defined here so the sizes can be checked mathematically (dp/sp
// budgets for 360x640 dp phones and 960x540 / 800x480 dp landscape tablets) by the desktop tests:
//
//   • type scale:   DISPLAY 22 · TITLE 17 · HEADING 15 · BODY 14 · CAPTION 12 · LABEL 11 (sp)
//   • buttons:      38 dp tall pill, 13 sp label, 14 dp side / 8 dp vertical padding, 8 dp gaps
//   • dialogs:      17 sp title, 13 sp body, 13 sp buttons, 18 dp padding, 90% / 520 dp width
//   • font scale:   the system font size setting is clamped to 0.85x..1.15x so a "huge font"
//                   system setting can never blow a fixed-dp layout apart or hide popup text.
package dev.warage.padguard;

/** Compact type scale, button/dialog metrics and font-scale clamp shared by Views and MainActivity. */
public final class UiMetrics {
  private UiMetrics() {}

  // ---------------------------------------------------------------- type scale (sp)

  public static final int DISPLAY_SP = 22;
  public static final int TITLE_SP = 17;
  public static final int HEADING_SP = 15;
  public static final int BODY_SP = 14;
  public static final int CAPTION_SP = 12;
  public static final int LABEL_SP = 11;

  // ---------------------------------------------------------------- compact buttons (dp/sp)

  /** v0.2.3: action button height = minimum 48dp touch target (reels 2 ④). */
  public static final int BUTTON_HEIGHT_DP = UiTokens.MIN_TOUCH_DP;
  /** Smallest button width so a tiny label ("확인") still reads as a pill. */
  public static final int BUTTON_MIN_WIDTH_DP = 64;
  public static final int BUTTON_PAD_H_DP = 16;
  public static final int BUTTON_PAD_V_DP = 8;
  /** Gap between two neighbouring buttons (half goes on each side as a margin). */
  public static final int BUTTON_GAP_DP = UiTokens.MIN_BUTTON_GAP_DP;
  public static final int BUTTON_HALF_GAP_DP = BUTTON_GAP_DP / 2;
  /** Button label size — 13 sp, never the old 15 sp BODY. */
  public static final int BUTTON_TEXT_SP = 13;

  /** Header / inline tonal pill (icon + label): same 38 dp height as an action button. */
  public static final int TONAL_BUTTON_HEIGHT_DP = UiTokens.MIN_TOUCH_DP;
  public static final int TONAL_ICON_DP = 16;

  /** Top-bar refresh / theme square buttons and the tracked-app remove button. */
  public static final int ICON_BUTTON_DP = UiTokens.MIN_TOUCH_DP;

  /** Search fields (Notify list / add-app) and app search result row heights. */
  public static final int SEARCH_FIELD_HEIGHT_DP = UiTokens.MIN_TOUCH_DP;
  public static final int SEARCH_ROW_HEIGHT_DP = 52;
  /** Tappable readiness check row minimum height. */
  public static final int CHECK_ROW_HEIGHT_DP = 52;

  // ---------------------------------------------------------------- dialogs (dp/sp)

  public static final int DIALOG_TITLE_SP = TITLE_SP; // 17 sp
  public static final int DIALOG_BODY_SP = CAPTION_SP + 1; // 13 sp
  public static final int DIALOG_CAPTION_SP = CAPTION_SP; // 12 sp
  public static final int DIALOG_BUTTON_TEXT_SP = BUTTON_TEXT_SP; // 13 sp
  public static final int DIALOG_PAD_DP = 18;
  public static final int DIALOG_WIDTH_PERCENT = 90;
  public static final int DIALOG_WIDTH_MAX_DP = 520;
  public static final int DIALOG_FOOTER_PAD_TOP_DP = 4;
  public static final int DIALOG_FOOTER_PAD_BOTTOM_DP = 14;

  // ---------------------------------------------------------------- system font scale clamp

  /** Smallest system font scale the app honours. */
  public static final float MIN_FONT_SCALE = 0.85f;
  /**
   * Largest system font scale the app honours. Labels are sized in sp, so an extreme ColorOS
   * "글자 크기" setting (1.3x–2.0x) used to turn 17 sp titles into 30+ sp and push the update
   * popup text out of its scroll area; clamping to 1.15x keeps every dp budget valid while still
   * honouring a moderately larger font.
   */
  public static final float MAX_FONT_SCALE = 1.15f;

  /** Clamps a system font scale into {@link #MIN_FONT_SCALE}..{@link #MAX_FONT_SCALE}. */
  public static float clampFontScale(float fontScale) {
    if (!(fontScale > 0f) || Float.isNaN(fontScale)) return 1f;
    return Math.max(MIN_FONT_SCALE, Math.min(MAX_FONT_SCALE, fontScale));
  }

  // ---------------------------------------------------------------- dialog budgets

  /** Height (dp) of one dialog button entry: the 38 dp pill plus its 8 dp vertical gap. */
  public static int dialogButtonBlockDp() {
    return BUTTON_HEIGHT_DP + BUTTON_GAP_DP;
  }

  /**
   * Height (dp) the pinned dialog footer takes out of the dialog budget. The footer is either a
   * single horizontal row (update dialog: later / update now) or a vertical stack of
   * {@code buttonCount} buttons (confirm dialogs), padded 4 dp top and 14 dp bottom.
   */
  public static int dialogFooterHeightDp(int buttonCount, boolean horizontalRow) {
    int rows = horizontalRow ? 1 : Math.max(1, buttonCount);
    return DIALOG_FOOTER_PAD_TOP_DP + DIALOG_FOOTER_PAD_BOTTOM_DP + rows * dialogButtonBlockDp();
  }

  /** Dialog window width (dp): 90% of the screen width, capped at 520 dp. */
  public static int dialogWidthDp(int screenWidthDp) {
    if (screenWidthDp <= 0) return 0;
    int ninety = (int) Math.round(screenWidthDp * (DIALOG_WIDTH_PERCENT / 100.0));
    return Math.min(ninety, DIALOG_WIDTH_MAX_DP);
  }

  /** Text width (dp) inside a dialog: window width minus the 18 dp padding on both sides. */
  public static int dialogContentWidthDp(int screenWidthDp) {
    return Math.max(0, dialogWidthDp(screenWidthDp) - 2 * DIALOG_PAD_DP);
  }

  /** Text width (dp) left for a dialog button label inside a full-width (vertical) dialog footer. */
  public static int dialogButtonTextWidthDp(int screenWidthDp) {
    return Math.max(0, dialogWidthDp(screenWidthDp) - 2 * DIALOG_PAD_DP - 2 * BUTTON_PAD_H_DP);
  }

  // ---------------------------------------------------------------- text measurement helpers

  /**
   * Approximate rendered width (dp) of {@code label} at {@code sp} with the clamped system font
   * scale. Glyph widths are a conservative estimate: CJK/Hangul full-width 1.0 em, Thai 0.62 em,
   * everything else 0.56 em (Latin averages ~0.52 em, medium weight a little more).
   */
  public static float textWidthDp(String label, int sp, float fontScale) {
    if (label == null || label.isEmpty()) return 0f;
    float em = 0f;
    for (int i = 0; i < label.length(); i++) {
      char c = label.charAt(i);
      // v0.1.13: a surrogate pair (emoji, supplementary CJK) is ONE full-width glyph, not two
      // half-width Latin letters — the old per-char loop counted it as 1.12 em.
      if (Character.isHighSurrogate(c)
          && i + 1 < label.length()
          && Character.isLowSurrogate(label.charAt(i + 1))) {
        em += 1.0f;
        i++;
        continue;
      }
      if ((c >= 0x1100 && c <= 0x11FF)
          || (c >= 0x2E80 && c <= 0x9FFF)
          || (c >= 0xAC00 && c <= 0xD7AF)
          || (c >= 0xF900 && c <= 0xFAFF)
          || (c >= 0xFF00 && c <= 0xFF60)) {
        em += 1.0f;
      } else if (c >= 0x0E00 && c <= 0x0E7F) {
        em += 0.62f;
      } else {
        em += 0.56f;
      }
    }
    return em * sp * clampFontScale(fontScale);
  }

  /** Estimated line height (dp) of text at {@code sp} with a line spacing multiplier. */
  public static float lineHeightDp(int sp, float lineSpacingMultiplier, float fontScale) {
    return sp * clampFontScale(fontScale) * Math.max(1f, lineSpacingMultiplier);
  }

  /** How many lines a text of {@code textWidthDp} needs inside {@code lineWidthDp}. */
  public static int wrappedLines(float textWidthDp, float lineWidthDp) {
    if (textWidthDp <= 0f) return 0;
    if (lineWidthDp <= 0f) return 1;
    return (int) Math.ceil(textWidthDp / lineWidthDp);
  }

  // ---------------------------------------------------------------- button row budgets (dp)

  /** Text budget (dp) of one full-width compact button at {@code screenWidthDp}. */
  public static float fullButtonTextBudgetDp(int screenWidthDp) {
    return Math.max(0f, NarrowLayout.cardContentWidthDp(screenWidthDp) - 2f * BUTTON_PAD_H_DP);
  }

  /** Text budget (dp) of one button in a two-up row (equal weights, 8 dp gaps) at 360–480 dp. */
  public static float pairButtonTextBudgetDp(int screenWidthDp) {
    float cell = (NarrowLayout.cardContentWidthDp(screenWidthDp) - BUTTON_GAP_DP * 2f) / 2f;
    return Math.max(0f, cell - 2f * BUTTON_PAD_H_DP);
  }

  // ---------------------------------------------------------------- v0.1.13 update popup summary budget

  /**
   * v0.1.13: update popup notes summary limits (characters). Same shape as PayCal v0.2.9 /
   * NextStop v0.1.12: the summary is sized to the scroll area that is actually visible on the
   * current screen at the current font scale instead of a fixed count that overflows a 360 dp
   * phone or wastes half a tablet popup.
   */
  public static final int POPUP_SUMMARY_MIN = 160;
  /** Upper limit on a phone-width dialog (&lt; 600 dp). */
  public static final int POPUP_SUMMARY_PHONE_MAX = 320;
  /** Upper limit on a tablet-width dialog (≥ 600 dp: 800×480 / 960×540 landscape, 8–10" tablets). */
  public static final int POPUP_SUMMARY_TABLET_MAX = 480;
  /** Line spacing multiplier used by the update popup notes (notesView.setLineSpacing(0, 1.2f)). */
  public static final float POPUP_NOTES_LINE_MULT = 1.2f;
  /** Safety margin for wrapped lines, long words and paragraph breaks. */
  public static final float POPUP_SUMMARY_SAFETY = 0.85f;

  /**
   * v0.1.13: height (dp) of the fixed update-popup header above the notes inside the scroll box:
   * box padding (18 top + 4 bottom) + overline (11 sp) + title (17 sp) + version line (14 sp) +
   * the "changes" subheading (13 sp with 12 dp top padding) — each with its own bottom padding.
   * One line each, which holds for all six languages on a 360 dp phone (checked in UiModelTest).
   */
  public static float updatePopupHeaderDp(int screenWidthDp, float fontScale) {
    return DIALOG_PAD_DP + 4f // dialogBox padding: 18 dp top + 4 dp bottom = 22 dp
        + lineHeightDp(LABEL_SP, 1.2f, fontScale) + 4f
        + lineHeightDp(TITLE_SP, 1.2f, fontScale) + 4f
        + lineHeightDp(BODY_SP, 1.2f, fontScale) + 6f
        + 12f + lineHeightDp(HEADING_SP - 2, 1.2f, fontScale) + 2f;
  }

  /**
   * v0.1.13: characters of release notes the update popup should show at this viewport and font
   * scale. Pure arithmetic on {@link #dialogWidthDp}, {@link #dialogFooterHeightDp} and
   * {@link #updatePopupHeaderDp}:
   *
   * <ol>
   *   <li>font scale is clamped to {@link #MIN_FONT_SCALE}..{@link #MAX_FONT_SCALE};
   *   <li>dialog budget = max(240 dp, 85% of the screen height), scroll area = max(72 dp,
   *       budget − 64 dp horizontal footer);
   *   <li>visible lines = (scroll area − header) / line height of the 13 sp notes;
   *   <li>characters per line = dialog text width / 13 sp (full-width Hangul/CJK em);
   *   <li>result = floor(lines × perLine × 0.85) rounded down to 10, clamped to
   *       {@link #POPUP_SUMMARY_MIN}..(320 phone / 480 tablet).
   * </ol>
   *
   * <p>360×640 dp phone: 320 chars at 1.0×, 300 at 1.15×+; 800×480 dp landscape: 440; 960×540 dp
   * landscape and portrait tablets: 480.
   */
  public static int popupNotesLimit(int screenWidthDp, int screenHeightDp, float fontScale) {
    int w = Math.max(240, screenWidthDp);
    int h = Math.max(320, screenHeightDp);
    float scale = clampFontScale(fontScale);
    int budget = Math.max(240, (int) Math.round(h * (NarrowLayout.DIALOG_MAX_HEIGHT_PERCENT / 100.0)));
    int scroll = Math.max(72, budget - dialogFooterHeightDp(2, true));
    float header = updatePopupHeaderDp(w, scale);
    float lineHeight = lineHeightDp(DIALOG_BODY_SP, POPUP_NOTES_LINE_MULT, scale);
    int lines = Math.max(1, (int) Math.floor((scroll - header) / Math.max(1f, lineHeight)));
    int perLine = Math.max(8, (int) Math.floor(dialogContentWidthDp(w) / (DIALOG_BODY_SP * scale)));
    int estimate = (int) Math.floor(lines * (long) perLine * POPUP_SUMMARY_SAFETY);
    int rounded = (estimate / 10) * 10;
    int cap = w >= NarrowLayout.WIDE_MIN_DP ? POPUP_SUMMARY_TABLET_MAX : POPUP_SUMMARY_PHONE_MAX;
    return Math.max(POPUP_SUMMARY_MIN, Math.min(cap, rounded));
  }

  // ---------------------------------------------------------------- v0.1.13 SETTINGS accordion header budget

  /** Gap (dp) between an accordion title and its live status on the right (wide layout). */
  public static final int ACCORDION_GAP_DP = 10;
  /** Margin (dp) between the accordion text and the 20 dp chevron. */
  public static final int ACCORDION_CHEVRON_DP = 20;
  public static final int ACCORDION_CHEVRON_GAP_DP = 8;
  /** Most lines a group title / live status may wrap onto at a narrow 360 dp width. */
  public static final int ACCORDION_MAX_LINES = 2;

  /** Text width (dp) for an accordion title or status when the header stacks them (narrow layout). */
  public static float accordionStackTextWidthDp(int screenWidthDp) {
    return Math.max(
        0f,
        NarrowLayout.cardContentWidthDp(screenWidthDp) - ACCORDION_CHEVRON_DP - ACCORDION_CHEVRON_GAP_DP);
  }

  /** Text width (dp) for the title when title and status share one row (wide layout). */
  public static float accordionInlineTitleWidthDp(int screenWidthDp, String status, float fontScale) {
    float statusWidth = textWidthDp(status, CAPTION_SP + 1, fontScale);
    return Math.max(
        0f,
        NarrowLayout.cardContentWidthDp(screenWidthDp)
            - statusWidth
            - ACCORDION_GAP_DP
            - ACCORDION_CHEVRON_DP
            - ACCORDION_CHEVRON_GAP_DP);
  }

  /** How many lines (1..{@value #ACCORDION_MAX_LINES}, or 3 when it overflows) the text needs. */
  public static int accordionLines(String text, int sp, float textWidthDp, int screenWidthDp, float fontScale) {
    float slot = textWidthDp(text, sp, fontScale);
    if (slot <= 0f) return 1;
    if (textWidthDp <= 0f) return 3;
    int lines = (int) Math.ceil(slot / textWidthDp);
    return lines > 3 ? 3 : lines;
  }
}
