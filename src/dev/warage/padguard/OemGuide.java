// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.1.15 pure-Java OEM auto-detection + "three core settings" guide
// (DKMA Monster / DontKillMyApp benchmark). No Android imports, so the detection rules, the
// per-OEM intent plans, the safe App-info fallback and the 6-language keys are covered by the
// desktop JVM tests.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Detects the device maker (OPPO / ColorOS, OnePlus / OxygenOS, Samsung / One UI, Xiaomi /
 * HyperOS, vivo / Funtouch, or generic Android) and guides the user through the three settings
 * that fix almost every "my app dies in the background" case:
 *
 * <ol>
 *   <li>auto-start allowed,
 *   <li>battery restriction removed,
 *   <li>locked in recents / background permission allowed.
 * </ol>
 *
 * <p>The guide is honest: these vendor toggles have no public Android API, so PadGuard never
 * reads or writes them. Each step opens the vendor screen (or the closest public Settings screen)
 * with a small candidate list — each attempt is wrapped in try/catch by the caller and every plan
 * always ends on the public App info screen ({@link SettingsJumps#ACTION_APP_DETAILS}) so a ROM
 * without the preferred screen still lands somewhere useful. No plan ever uses the
 * permission-needing per-app battery dialog ({@link SettingsJumps#ACTION_REQUEST_IGNORE_BATTERY}).
 *
 * <p>The aggressiveness tier follows the public DontKillMyApp ranking (Xiaomi #2, OnePlus #3,
 * Samsung #4, OPPO #8, vivo #11; stock Android is the mildest).
 */
public final class OemGuide {
  private OemGuide() {}

  public static final String COLOROS = "coloros";
  public static final String OXYGENOS = "oxygenos";
  public static final String ONEUI = "oneui";
  public static final String HYPEROS = "hyperos";
  public static final String FUNTOUCH = "funtouch";
  public static final String GENERIC = "generic";

  public static final String[] IDS = {COLOROS, OXYGENOS, ONEUI, HYPEROS, FUNTOUCH, GENERIC};

  /** The three core settings, in step order. */
  public static final String STEP_AUTOSTART = "autostart";
  public static final String STEP_BATTERY = "battery";
  public static final String STEP_LOCK = "lock";
  public static final String[] STEPS = {STEP_AUTOSTART, STEP_BATTERY, STEP_LOCK};

  /** Background-kill aggressiveness tiers (dontkillmyapp.com ranking). */
  public static final int AGGR_LOW = 0;
  public static final int AGGR_MEDIUM = 1;
  public static final int AGGR_HIGH = 2;

  /** Longest candidate list kept for one step (the App info fallback is always the last entry). */
  public static final int MAX_JUMPS = 12;

  /** One concrete screen the caller tries, in order. */
  public static final class Jump {
    public final String action;
    /** Non-null for an explicit vendor activity ({@link #explicitComponent()}). */
    public final String pkg;
    public final String cls;
    /** Non-null for package-scoped public screens ({@code package:<pkg>}). */
    public final String dataUri;
    /** True for the final App info fallback of every plan. */
    public final boolean fallback;

    Jump(String action, String pkg, String cls, String dataUri, boolean fallback) {
      this.action = action;
      this.pkg = pkg;
      this.cls = cls;
      this.dataUri = dataUri;
      this.fallback = fallback;
    }

    public boolean explicitComponent() {
      return pkg != null && cls != null;
    }
  }

  private static Jump component(String pkg, String cls) {
    return new Jump(null, pkg, cls, null, false);
  }

  private static String lower(String s) {
    return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
  }

  private static boolean has(String haystack, String... needles) {
    if (haystack.isEmpty()) return false;
    for (String n : needles) {
      if (haystack.contains(n)) return true;
    }
    return false;
  }

  /**
   * Detects the OEM from {@code Build.MANUFACTURER}, {@code Build.BRAND} and the device's
   * build properties (a {@code key=value} text such as {@code ro.build.version.oplusrom=…}).
   * Any unknown or null input falls back to {@link #GENERIC}.
   *
   * <p>Manufacturer/brand win over properties: a OnePlus phone also carries OPlus ROM properties,
   * so OnePlus is checked before the ColorOS / OPlus property fallback.
   */
  public static String detect(String manufacturer, String brand, String props) {
    String m = lower(manufacturer);
    String b = lower(brand);
    String p = lower(props);
    if (has(m, "oneplus") || has(b, "oneplus")) return OXYGENOS;
    if (has(m, "oppo", "realme") || has(b, "oppo", "realme", "oplus")) return COLOROS;
    if (has(m, "samsung") || has(b, "samsung")) return ONEUI;
    if (has(m, "xiaomi", "redmi", "poco", "blackshark")
        || has(b, "xiaomi", "redmi", "poco", "blackshark")) return HYPEROS;
    if (has(m, "vivo", "iqoo") || has(b, "vivo", "iqoo")) return FUNTOUCH;
    if (has(p, "oxygenos", "oxygen_os", "oxygen os")) return OXYGENOS;
    if (has(p, "coloros", "oplusrom", "opporom")) return COLOROS;
    if (has(p, "hyperos", "miui", "mi.os")) return HYPEROS;
    if (has(p, "funtouch", "funtouchos", "originos", "origin_os", "origin os", "vivo.os")) return FUNTOUCH;
    if (has(p, "oneui", "one_ui", "one ui")) return ONEUI;
    return GENERIC;
  }

  /** Maps any unknown value to {@link #GENERIC}. */
  public static String normalize(String oem) {
    if (oem == null) return GENERIC;
    for (String id : IDS) {
      if (id.equals(oem)) return id;
    }
    return GENERIC;
  }

  /** Maps any unknown step to {@link #STEP_AUTOSTART}. */
  public static String normalizeStep(String step) {
    for (String s : STEPS) {
      if (s.equals(step)) return s;
    }
    return STEP_AUTOSTART;
  }

  /** Lang key of the detected OEM's display name (e.g. {@code oem_name_coloros}). */
  public static String nameKey(String oem) {
    return "oem_name_" + normalize(oem);
  }

  // ---------------------------------------------------------------- v0.1.18 device environment line

  /** v0.1.18: longest Android release text printed in the device environment line. */
  public static final int DEVICE_RELEASE_CHARS = 12;

  /** v0.1.18: highest API level printed (real Android levels are 2-3 digits). */
  public static final int MAX_API_LEVEL = 999;

  /**
   * v0.1.18: one clean line describing the maker, OS family and Android version —
   * {@code OPPO · ColorOS · Android 15 (API 35)} — for the Service Doctor / OEM guide cards and
   * the copyable diagnostic summary. It never reads or includes a serial number, IMEI, account or
   * Android ID: only the already-detected OEM name, {@code Build.VERSION.RELEASE} and
   * {@code Build.VERSION.SDK_INT}.
   *
   * <p>The release text is untrusted (a custom ROM property can carry anything), so it is folded
   * to one line, stripped of a leading "Android " and only printed when it is a short version
   * token (letters/digits/./-/_/+ with at least one digit). A missing or unusable release drops
   * that piece; a missing API level (<= 0 or above {@link #MAX_API_LEVEL}) drops the API piece;
   * when both are missing the line simply reads "Android".
   */
  public static String deviceLine(String oem, String androidRelease, int sdkInt) {
    String head = Lang.t(nameKey(oem));
    String rel = cleanRelease(androidRelease);
    boolean api = sdkInt > 0 && sdkInt <= MAX_API_LEVEL;
    String tail;
    if (!rel.isEmpty() && api) {
      tail = Lang.f("device_env_android", rel, sdkInt);
    } else if (!rel.isEmpty()) {
      tail = Lang.f("device_env_android_release", rel);
    } else if (api) {
      tail = Lang.f("device_env_android_api", sdkInt);
    } else {
      tail = Lang.t("device_env_android_only");
    }
    return head + " · " + tail;
  }

  /**
   * v0.1.18: folds the release text to one bounded line and returns it only when it looks like a
   * version token ("15", "15.0.0", "14-V"); otherwise "". A leading "Android " is removed first.
   */
  static String cleanRelease(String androidRelease) {
    if (androidRelease == null) return "";
    String raw = androidRelease.trim();
    if (raw.length() >= 8 && raw.substring(0, 8).equalsIgnoreCase("Android ")) {
      raw = raw.substring(8).trim();
    }
    if (raw.isEmpty()) return "";
    // v0.1.19 audit: validate the folded token BEFORE trimming it to DEVICE_RELEASE_CHARS. The
    // old code cut to 12 chars first and checked those chars, so "15.0.0.12345@evil" (an invalid
    // '@' just past the 12-char bound) was silently accepted as the clean version "15.0.0.12345".
    // The fold cap (64) is well above the longest token inspected; a trailing ellipsis means a
    // cut happened and is removed before the character check.
    final int foldCap = DEVICE_RELEASE_CHARS + 52;
    String line = Diagnostic.oneLine(raw, foldCap);
    if (line.isEmpty() || "unknown".equals(line)) return "";
    if (raw.length() > foldCap && line.length() == foldCap && line.endsWith("\u2026")) {
      line = line.substring(0, foldCap - 1);
    }
    boolean digit = false;
    for (int i = 0; i < line.length(); i++) {
      char c = line.charAt(i);
      boolean ok =
          (c >= '0' && c <= '9')
              || (c >= 'A' && c <= 'Z')
              || (c >= 'a' && c <= 'z')
              || c == '.'
              || c == '-'
              || c == '_'
              || c == '+';
      if (!ok) return "";
      if (c >= '0' && c <= '9') digit = true;
    }
    if (!digit) return "";
    return line.length() > DEVICE_RELEASE_CHARS ? line.substring(0, DEVICE_RELEASE_CHARS) : line;
  }

  /** Lang key of the per-OEM, per-step guidance body. */
  public static String bodyKey(String oem, String step) {
    return "oem_body_" + normalize(oem) + "_" + normalizeStep(step);
  }

  /** Lang key of a step title (common to every OEM). */
  public static String stepTitleKey(String step) {
    return "oem_step_" + normalizeStep(step) + "_title";
  }

  /** Lang key of a step's action button label. */
  public static String stepButtonKey(String step) {
    return "oem_btn_" + normalizeStep(step);
  }

  /** DontKillMyApp-style aggressiveness tier of the OEM's background manager. */
  public static int aggression(String oem) {
    switch (normalize(oem)) {
      case HYPEROS:
      case OXYGENOS:
      case ONEUI:
        return AGGR_HIGH;
      case COLOROS:
      case FUNTOUCH:
        return AGGR_MEDIUM;
      default:
        return AGGR_LOW;
    }
  }

  /** Lang key of the aggressiveness tier label. */
  public static String aggressionKey(String oem) {
    return aggressionLabelKey(aggression(oem));
  }

  public static String aggressionLabelKey(int tier) {
    if (tier >= AGGR_HIGH) return "oem_level_high";
    if (tier == AGGR_MEDIUM) return "oem_level_medium";
    return "oem_level_low";
  }

  /**
   * Ordered intent plan for one OEM + step. The last entry is always the public App info screen
   * (fallback = true); explicit vendor activities come first when known for the OEM; the battery
   * step also offers Android's public battery-optimization list before the fallback.
   */
  public static List<Jump> plan(String oem, String step) {
    String o = normalize(oem);
    String s = normalizeStep(step);
    List<Jump> out = new ArrayList<>();
    if (STEP_AUTOSTART.equals(s)) {
      if (COLOROS.equals(o) || OXYGENOS.equals(o)) {
        for (String[] pair : SettingsJumps.autostartCandidates()) {
          out.add(component(pair[0], pair[1]));
        }
      } else if (HYPEROS.equals(o)) {
        out.add(
            component(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"));
      } else if (FUNTOUCH.equals(o)) {
        out.add(
            component(
                "com.vivo.permissionmanager",
                "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"));
      }
    } else if (STEP_BATTERY.equals(s)) {
      if (COLOROS.equals(o) || OXYGENOS.equals(o)) {
        out.add(
            component(
                "com.coloros.oppoguardelf",
                "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"));
      } else if (ONEUI.equals(o)) {
        out.add(
            component(
                "com.samsung.android.lool",
                "com.samsung.android.sm.battery.ui.BatteryActivity"));
      }
      out.add(new Jump(SettingsJumps.ACTION_BATTERY_OPTIMIZATION, null, null, null, false));
    }
    // STEP_LOCK: there is no public or vendor screen contract for recents lock, so the plan is
    // just the App info fallback below (the body text explains where the toggle lives).
    out.add(
        new Jump(
            SettingsJumps.ACTION_APP_DETAILS,
            null,
            null,
            SettingsJumps.packageUri(PhantomProcess.PKG),
            true));
    if (out.size() > MAX_JUMPS) {
      List<Jump> clipped = new ArrayList<>(out.subList(0, MAX_JUMPS - 1));
      clipped.add(out.get(out.size() - 1));
      out = clipped;
    }
    return Collections.unmodifiableList(out);
  }

  /** True when a plan ends with the App info fallback (invariant used by the tests). */
  public static boolean endsWithAppInfoFallback(List<Jump> plan) {
    if (plan == null || plan.isEmpty()) return false;
    Jump last = plan.get(plan.size() - 1);
    return last.fallback
        && SettingsJumps.ACTION_APP_DETAILS.equals(last.action)
        && last.dataUri != null;
  }
}
