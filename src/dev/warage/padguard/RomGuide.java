// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v1.0.1 pure-Java domestic (China) vs global ROM guide for the ADB permission step.
// No Android imports so the detection and the menu names are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.Locale;

/**
 * Which ColorOS ROM the device runs decides the Developer-options menu that lets the ADB
 * {@code pm grant WRITE_SECURE_SETTINGS} pass without root:
 *
 * <ul>
 *   <li><b>내수롬 (China ROM, OPD2515)</b> — {@code Disable permission monitoring}
 *       (권한 모니터링 비활성화)
 *   <li><b>글로벌롬 (Global ROM, OPD2516 · ColorOS 17)</b> — {@code Disable system optimization}
 *       (시스템 최적화 비활성화; it can appear only in the English UI and flips
 *       {@code persist.sys.permission.enable} from {@code true} to {@code false})
 * </ul>
 *
 * <p>Detection uses the model name first, then the ROM build tag ({@code CN01} / {@code EX01} in
 * the display id or {@code ro.build.version.oplusrom}). When neither is conclusive the guide shows
 * <b>both</b> menu names instead of guessing.
 */
public final class RomGuide {
  private RomGuide() {}

  public static final int ROM_UNKNOWN = 0;
  public static final int ROM_CHINA = 1;
  public static final int ROM_GLOBAL = 2;

  public static final String MODEL_CHINA = "OPD2515";
  public static final String MODEL_GLOBAL = "OPD2516";

  /** The English Developer-options menu name on the China ROM. */
  public static final String MENU_CHINA = "Disable permission monitoring";
  /** The English Developer-options menu name on the Global ROM (ColorOS 17). */
  public static final String MENU_GLOBAL = "Disable system optimization";
  /** The system property the global menu flips (true → false). */
  public static final String PROP_PERMISSION_ENABLE = "persist.sys.permission.enable";

  private static String up(String s) {
    return s == null ? "" : s.toUpperCase(Locale.ROOT);
  }

  /**
   * Detects the ROM kind from the model name, the build display id and the OPlus ROM version
   * string (any may be null/blank). Model wins over the build tags; an unrecognised device is
   * {@link #ROM_UNKNOWN}.
   */
  public static int detect(String model, String buildDisplay, String oplusRom) {
    String m = up(model);
    String d = up(buildDisplay);
    String r = up(oplusRom);
    if (m.contains(MODEL_CHINA)) return ROM_CHINA;
    if (m.contains(MODEL_GLOBAL)) return ROM_GLOBAL;
    if (d.contains("CN01") || r.contains("CN01")) return ROM_CHINA;
    if (d.contains("EX01") || r.contains("EX01")) return ROM_GLOBAL;
    return ROM_UNKNOWN;
  }

  /**
   * The menu names to show: the one menu on a detected ROM, both on an uncertain device (never a
   * single guess).
   */
  public static String[] menuNames(int rom) {
    if (rom == ROM_CHINA) return new String[] {MENU_CHINA};
    if (rom == ROM_GLOBAL) return new String[] {MENU_GLOBAL};
    return new String[] {MENU_CHINA, MENU_GLOBAL};
  }

  /** Lang key of the ROM guide sentence for {@code rom}. */
  public static String guideKey(int rom) {
    if (rom == ROM_CHINA) return "perm_rom_china";
    if (rom == ROM_GLOBAL) return "perm_rom_global";
    return "perm_rom_unknown";
  }

  /** Short label of the detected ROM ({@code OPD2515 · 내수롬} etc. — the ROM kind, not a guess). */
  public static String romLabelKey(int rom) {
    if (rom == ROM_CHINA) return "perm_rom_label_china";
    if (rom == ROM_GLOBAL) return "perm_rom_label_global";
    return "perm_rom_label_unknown";
  }

  /** True when the guide shows both menu names (uncertain device). */
  public static boolean showsBothMenus(int rom) {
    return rom != ROM_CHINA && rom != ROM_GLOBAL;
  }
}
