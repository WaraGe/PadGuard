// SPDX-License-Identifier: GPL-3.0-only
// PadGuard v0.3.6 — accordion open.*/help.* preference whitelist, pure Java.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * v0.3.6 (PadCTS v1.3.9/v1.3.11 · PadFont v1.3.7 AccordionPrefs parity): one whitelist for every
 * accordion state key and one type-safe read rule. Accordion open state lives under
 * {@code open.<section>} and the "?" help toggle under {@code help.<section>} in the shared "ui"
 * preferences. Older builds left keys for sections that no longer exist, and a damaged prefs file
 * can store a non-Boolean value under a real key. Pure Java so the JVM tests pin:
 *
 * <ul>
 *   <li>{@link #KEYS} lists exactly the sections {@link Views#disclosure} renders today
 *       (oem_guide_details · guard_hist_details · guard_perm_details · notify_tools_details ·
 *       coloros_tips_details) plus the update-card check-history collapse
 *       ({@code update_history}, v0.3.6) and the compressed record-area toggle
 *       ({@code update_records}, v0.3.9), and {@link #isKnownPref(String)} accepts only
 *       {@code open.<key>} / {@code help.<key>} for one of them;</li>
 *   <li>{@link #staleKeys(Map)} returns every stored key that starts with {@code open.} or
 *       {@code help.} but is not a known pref, plus any known pref whose stored value is not a
 *       Boolean (damaged type) — the orphan cleanup removes exactly these and never touches
 *       {@code lang}, theme, update or other preferences;</li>
 *   <li>{@link #bool(Map, String, boolean)} returns the stored Boolean or the fallback for a
 *       missing / wrong-typed value, never throwing.</li>
 * </ul>
 */
public final class AccordionPrefs {
  private AccordionPrefs() {}

  public static final String OPEN_PREFIX = "open.";
  public static final String HELP_PREFIX = "help.";

  /** Every accordion section key rendered by MainActivity today + update_history + update_records + update_dl_history. */
  public static final String[] KEYS = {
    "oem_guide_details",
    "guard_hist_details",
    "guard_perm_details",
    "notify_tools_details",
    "coloros_tips_details",
    "update_history",
    "update_records",
    "update_dl_history"
  };

  private static final List<String> KEY_LIST =
      Collections.unmodifiableList(java.util.Arrays.asList(KEYS));

  /** All known section keys (unmodifiable, 8 entries). */
  public static List<String> keys() {
    return KEY_LIST;
  }

  /** True for a section key in the whitelist (case-sensitive, exact). */
  public static boolean isKnownKey(String key) {
    return key != null && KEY_LIST.contains(key);
  }

  /** True for a preference name that belongs to the accordion state space (open.* / help.*). */
  public static boolean isAccordionPref(String pref) {
    return pref != null && (pref.startsWith(OPEN_PREFIX) || pref.startsWith(HELP_PREFIX));
  }

  /**
   * True only for {@code open.<known key>} or {@code help.<known key>} — no extra prefix, no
   * whitespace, no empty section name.
   */
  public static boolean isKnownPref(String pref) {
    if (!isAccordionPref(pref)) return false;
    String key =
        pref.startsWith(OPEN_PREFIX)
            ? pref.substring(OPEN_PREFIX.length())
            : pref.substring(HELP_PREFIX.length());
    return isKnownKey(key);
  }

  /**
   * Stored keys the cleanup should remove, in sorted order: every {@code open.*}/{@code help.*}
   * key that is not a known pref (orphan from a removed section or a typo) and every known pref
   * whose stored value is not a Boolean (damaged type). Other preferences are never listed.
   */
  public static List<String> staleKeys(Map<String, ?> all) {
    List<String> out = new ArrayList<>();
    if (all == null || all.isEmpty()) return out;
    for (Map.Entry<String, ?> e : all.entrySet()) {
      String k = e.getKey();
      if (!isAccordionPref(k)) continue;
      if (!isKnownPref(k) || !(e.getValue() instanceof Boolean)) out.add(k);
    }
    Collections.sort(out);
    return out;
  }

  /** Type-safe Boolean read: the stored Boolean, or {@code fallback} for missing/wrong-typed. */
  public static boolean bool(Map<String, ?> all, String pref, boolean fallback) {
    Object v = all == null ? null : all.get(pref);
    return v instanceof Boolean ? (Boolean) v : fallback;
  }
}
