// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java facts shown on the "PadGuard info" card (v0.1.0): the version label, the
// exactly-four declared permissions and the read-only Athena summary pill. No Android imports so
// the labels and the manifest contract are covered by the desktop JVM tests.
package dev.warage.padguard;

/**
 * Small, testable facts behind the SETTINGS tab's "PadGuard info" card (v0.1.0).
 *
 * <ul>
 *   <li>{@link #PERMISSIONS} — the four permissions the manifest declares, in manifest order (three
 *       Android permissions plus the optional Shizuku API permission, v1.0.1). The card lists them
 *       as chips and the tests pin them against {@code AndroidManifest.xml}, so an extra
 *       permission added by mistake shows up as a failing test;
 *   <li>{@link #shortPermission(String)} — the name without the {@code android.permission.}
 *       prefix ({@code Shizuku API} for the Shizuku permission), which is what the card chips and
 *       the README call them;
 *   <li>{@link #versionLabel(String)} — the {@code v0.1.0} label the card and footer show;
 *   <li>{@link #athenaPillKey(int)} — Lang key of the pill suffix describing the read-only
 *       {@code com.oplus.athena} state (enabled / disabled / unknown).
 * </ul>
 */
public final class AppFacts {
  private AppFacts() {}

  public static final String PERMISSION_PREFIX = "android.permission.";
  /** v1.0.1: the optional Shizuku API permission (custom permission of the Shizuku app). */
  public static final String SHIZUKU_PERMISSION = "moe.shizuku.manager.permission.API_V23";

  /** The exact four permissions declared in AndroidManifest.xml (manifest order). */
  public static final String[] PERMISSIONS = {
    "android.permission.INTERNET",
    "android.permission.REQUEST_INSTALL_PACKAGES",
    "android.permission.WRITE_SECURE_SETTINGS",
    "moe.shizuku.manager.permission.API_V23"
  };

  public static int permissionCount() {
    return PERMISSIONS.length;
  }

  /** Permission name without the {@code android.permission.} prefix (e.g. {@code INTERNET}). */
  public static String shortPermission(String permission) {
    if (permission == null) return "";
    String p = permission.trim();
    if (p.startsWith(PERMISSION_PREFIX)) return p.substring(PERMISSION_PREFIX.length());
    if (p.equals(SHIZUKU_PERMISSION)) return "Shizuku API";
    return p;
  }

  /** All three short permission names joined for captions and the diagnostic line. */
  public static String permissionSummary() {
    StringBuilder sb = new StringBuilder();
    for (String p : PERMISSIONS) {
      if (sb.length() > 0) sb.append(" · ");
      sb.append(shortPermission(p));
    }
    return sb.toString();
  }

  /** {@code v<version>} for a non-blank version name, "" otherwise. */
  public static String versionLabel(String versionName) {
    if (versionName == null) return "";
    String t = versionName.trim();
    if (t.isEmpty()) return "";
    return t.startsWith("v") || t.startsWith("V") ? "v" + t.substring(1) : "v" + t;
  }

  /**
   * Lang key of the read-only Athena summary suffix for a {@link PhantomProcess#ATHENA_*}
   * status. The card shows it as {@code Lang.f("app_info_athena_pill", Lang.t(key))}.
   */
  public static String athenaPillKey(int status) {
    return PhantomProcess.athenaLabelKey(status);
  }

  /** Lang key of the WRITE_SECURE_SETTINGS (ADB grant) state pill. */
  public static String adbStateKey(boolean granted) {
    return granted ? "app_info_perm_granted" : "app_info_perm_not_granted";
  }
}
