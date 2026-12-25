// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java model of the three bottom-navigation tabs (no Android imports).
package dev.warage.padguard;

/**
 * The three tabs of PadGuard's Liquid Glass bottom capsule navigation bar:
 *
 * <ul>
 *   <li>{@link #GUARD} — the child-process ("phantom process") limit card and Quick Settings tile
 *       guide.
 *   <li>{@link #NOTIFY} — the ColorOS notification guard (tracked apps, live checks, one-tap
 *       settings shortcuts and ColorOS tips).
 *   <li>{@link #SETTINGS} — theme, Liquid Glass transparency, language, app icon, updates and the
 *       in-app guide.
 * </ul>
 *
 * <p>Kept pure Java so the JVM tests can verify the tab set, label keys and drawable names
 * without an Android device.
 */
public final class Tabs {
  public static final String GUARD = "guard";
  public static final String NOTIFY = "notify";
  public static final String SETTINGS = "settings";

  /** Tab shown first and after an unknown saved value. */
  public static final String DEFAULT_ID = GUARD;

  /** One bottom-navigation tab. */
  public static final class Tab {
    /** Stable id stored in the saved instance state and used in code. */
    public final String id;
    /** Lang key of the short label under the tab icon. */
    public final String labelKey;
    /** Base name of the vector drawable resource (res/drawable/{iconName}.xml). */
    public final String iconName;

    Tab(String id, String labelKey, String iconName) {
      this.id = id;
      this.labelKey = labelKey;
      this.iconName = iconName;
    }
  }

  /** Display order of the three tabs. */
  public static final Tab[] TABS = {
    new Tab(GUARD, "tab_guard", "op_ic_tab_guard"),
    new Tab(NOTIFY, "tab_notify", "op_ic_tab_notify"),
    new Tab(SETTINGS, "tab_settings", "op_ic_tab_settings"),
  };

  private Tabs() {}

  public static Tab find(String id) {
    if (id == null) return null;
    for (Tab t : TABS) {
      if (t.id.equals(id)) return t;
    }
    return null;
  }

  public static boolean valid(String id) {
    return find(id) != null;
  }

  /** Maps a null/unknown saved id to the default tab so the screen always has a selection. */
  public static String normalize(String id) {
    return valid(id) ? id : DEFAULT_ID;
  }

  public static int indexOf(String id) {
    for (int i = 0; i < TABS.length; i++) {
      if (TABS[i].id.equals(normalize(id))) return i;
    }
    return 0;
  }

  /** Localized label for a tab id in the active UI language. */
  public static String labelFor(String id) {
    Tab t = find(normalize(id));
    return t == null ? "" : Lang.t(t.labelKey);
  }
}
