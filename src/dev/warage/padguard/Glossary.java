// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.1.15 plain-language glossary for the hard terms on the Guard tab (Shizuku+ UX).
// No Android imports, so the term list, the literal code labels and the explanation keys are
// covered by the desktop JVM tests.
package dev.warage.padguard;

/**
 * The hard terms PadGuard shows — {@code settings_enable_monitor_phantom_procs},
 * {@code max_phantom_processes=32}, {@code device_config}, {@code Athena},
 * {@code WRITE_SECURE_SETTINGS} and (v0.1.16) {@code App Standby Bucket} — each with a compact
 * {@code ?} button that opens a one-line plain-language explanation in all six languages.
 *
 * <p>The term itself is kept exactly as it appears in Android and in the on-screen rows (never
 * translated); only the explanation is localized ({@code gloss_<id>_desc}).
 */
public final class Glossary {
  private Glossary() {}

  public static final String MONITOR = "monitor";
  public static final String MAX32 = "max32";
  public static final String DEVICE_CONFIG = "device_config";
  public static final String ATHENA = "athena";
  public static final String WSS = "wss";
  /** v0.1.16: app standby bucket + RUN_ANY_IN_BACKGROUND explanation on the background row. */
  public static final String BUCKET = "bucket";

  /** Display / picker order of the glossary entries. */
  public static final String[] IDS = {MONITOR, MAX32, DEVICE_CONFIG, ATHENA, WSS, BUCKET};

  /** True when {@code id} is one of the six glossary entries. */
  public static boolean valid(String id) {
    if (id == null) return false;
    for (String known : IDS) {
      if (known.equals(id)) return true;
    }
    return false;
  }

  /**
   * The literal term shown as the explanation dialog's title: the exact key or value the user
   * sees on screen. Unknown ids return {@code ""}.
   */
  public static String term(String id) {
    if (MONITOR.equals(id)) return PhantomProcess.KEY_MONITOR;
    if (MAX32.equals(id)) return PhantomProcess.KEY_MAX + "=" + PhantomProcess.DEFAULT_MAX;
    if (DEVICE_CONFIG.equals(id)) return "device_config";
    if (ATHENA.equals(id)) return "Athena";
    if (WSS.equals(id)) return "WRITE_SECURE_SETTINGS";
    if (BUCKET.equals(id)) return "App Standby Bucket";
    return "";
  }

  /** Lang key of the one-line plain-language explanation, or null for an unknown id. */
  public static String descKey(String id) {
    return valid(id) ? "gloss_" + id + "_desc" : null;
  }

  /** TalkBack / tooltip description of the {@code ?} button for one term. */
  public static String helpDescription(String id) {
    String t = term(id);
    String base = Lang.t("gloss_btn_desc");
    return t.isEmpty() ? base : base + ": " + t;
  }
}
