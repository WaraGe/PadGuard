// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java model of the SETTINGS tab's collapsible groups (v0.1.11).
// No Android imports so the default-collapsed state, one-open-at-a-time accordion rule and group
// ids/labels are covered by the desktop JVM tests.
package dev.warage.padguard;

/**
 * The SETTINGS tab is split into compact collapsible groups so the whole tab fits without endless
 * vertical scrolling:
 *
 * <ul>
 *   <li>{@link #APPEARANCE} — theme and the two Liquid Glass transparency sliders;
 *   <li>{@link #DOCK} — bottom bar auto-hide switch and animation speed;
 *   <li>{@link #LANG_ICON} — language buttons and the five app icons;
 *   <li>{@link #UPDATE} — update check, download progress/retry and update toggles;
 *   <li>{@link #ABOUT} — PadGuard info (version · permissions · Athena) and the guide.
 * </ul>
 *
 * <p>Defaults: every group is collapsed ({@code ""}). Tapping a group header expands exactly that
 * group and closes any other opened before it; tapping the open group again closes it. Every
 * original card builder still renders unchanged inside its expanded group, so no feature is lost.
 */
public final class SettingsGroups {
  private SettingsGroups() {}

  public static final String APPEARANCE = "appearance";
  public static final String DOCK = "dock";
  public static final String LANG_ICON = "lang_icon";
  public static final String UPDATE = "update";
  public static final String ABOUT = "about";

  /** Display order of the SETTINGS groups. */
  public static final String[] IDS = {APPEARANCE, DOCK, LANG_ICON, UPDATE, ABOUT};

  /** Lang keys of each group's title, in {@link #IDS} order. */
  public static final String[] TITLE_KEYS = {
    "settings_group_appearance",
    "settings_group_dock",
    "settings_group_lang_icon",
    "settings_group_update",
    "settings_group_about"
  };

  /** True when {@code id} is one of the five group ids. */
  public static boolean valid(String id) {
    if (id == null) return false;
    for (String g : IDS) {
      if (g.equals(id)) return true;
    }
    return false;
  }

  /** Maps null/unknown to {@code ""} (nothing expanded = all collapsed). */
  public static String normalize(String id) {
    return valid(id) ? id : "";
  }

  /**
   * Accordion toggle: returns the group to keep expanded after tapping {@code tapped}. Tapping the
   * currently expanded group closes it ({@code ""}); tapping another group opens only that one.
   */
  public static String toggle(String current, String tapped) {
    String c = normalize(current);
    String t = normalize(tapped);
    if (t.isEmpty()) return c;
    return t.equals(c) ? "" : t;
  }

  /** True when the group {@code id} should show its body. */
  public static boolean isExpanded(String expanded, String id) {
    String e = normalize(expanded);
    return !e.isEmpty() && e.equals(id);
  }

  /** Lang key of the group title; an unknown id falls back to the first group title. */
  public static String titleKey(String id) {
    for (int i = 0; i < IDS.length; i++) {
      if (IDS[i].equals(id)) return TITLE_KEYS[i];
    }
    return TITLE_KEYS[0];
  }
}
