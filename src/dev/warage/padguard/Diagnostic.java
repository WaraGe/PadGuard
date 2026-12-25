// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java one-tap diagnostic report (v0.0.2). No Android imports so the report format
// is covered by the desktop JVM tests.
package dev.warage.padguard;

/**
 * Builds the plain-text diagnostic summary the Guard tab can copy or share in one tap: verdict,
 * the raw values behind it, the DeviceConfig sync mode, which change methods are available, and
 * the notification guard's counts. Values that could not be read are printed as unknown — the
 * report never guesses — and it contains no personal data beyond the device model line.
 */
public final class Diagnostic {
  private Diagnostic() {}

  /** Notification states, the same numeric contract as {@code AppStatus}. */
  public static final int NOTIF_UNKNOWN = -1;
  public static final int NOTIF_BLOCKED = 0;
  public static final int NOTIF_ALLOWED = 1;

  /**
   * Live per-app checks the Android layer supplies (a test seam: the tally below stays pure Java).
   */
  public interface AppCheck {
    boolean installed(String pkg);

    boolean batteryExempt(String pkg);

    /** {@link #NOTIF_UNKNOWN}, {@link #NOTIF_BLOCKED} or {@link #NOTIF_ALLOWED}. */
    int notificationState(String pkg);
  }

  /**
   * Fills the report's tracked-app counters from the tracked list. v0.0.3: the total counts the
   * apps that are actually installed (the same apps the other three counters look at), so a
   * tracked package that was later uninstalled can no longer make the report read like
   * {@code total=8 battery_exempt=5} with an unexplained gap. v0.0.4: needs-attention uses the one
   * shared rule {@link TrackerApps#needsAttention(boolean, int)} (battery optimization still on,
   * notifications blocked, or notifications unreadable) — the same rule as the Notify tab summary,
   * the 완료 badge and the 점검 필요만 filter.
   */
  public static void tally(Report r, java.util.List<String> tracked, AppCheck check) {
    if (r == null || tracked == null || check == null) return;
    int total = 0;
    int exempt = 0;
    int allowed = 0;
    int attention = 0;
    for (String pkg : tracked) {
      if (pkg == null || !check.installed(pkg)) continue;
      total++;
      boolean isExempt = check.batteryExempt(pkg);
      int ns = check.notificationState(pkg);
      if (isExempt) exempt++;
      if (ns == NOTIF_ALLOWED) allowed++;
      if (TrackerApps.needsAttention(isExempt, ns)) attention++;
    }
    r.trackedTotal = total;
    r.trackedBatteryExempt = exempt;
    r.trackedNotifAllowed = allowed;
    r.trackedNeedsAttention = attention;
  }

  /** Everything the report prints. Defaults describe an unread state. */
  public static final class Report {
    public String appVersion = "";
    public String time = "";
    public String device = "";
    public String android = "";
    public int monitor = PhantomProcess.MONITOR_UNSET;
    public long maxPhantom = -1;
    public int verdict = PhantomProcess.VERDICT_UNKNOWN;
    public int source = PhantomProcess.SOURCE_NONE;
    public int sync = PhantomProcess.SYNC_UNKNOWN;
    public boolean adbGranted;
    public boolean rootCached;
    public int trackedTotal;
    public int trackedBatteryExempt;
    public int trackedNotifAllowed;
    public int trackedNeedsAttention;
  }

  public static String build(Report r) {
    Report x = r == null ? new Report() : r;
    StringBuilder sb = new StringBuilder();
    String ver = text(x.appVersion);
    sb.append("PadGuard");
    if (!ver.isEmpty() && !"unknown".equals(ver)) sb.append(' ').append(ver);
    sb.append(" diagnostic report\n");
    sb.append("time: ").append(text(x.time)).append('\n');
    sb.append("device: ").append(text(x.device)).append('\n');
    sb.append("android: ").append(text(x.android)).append('\n');
    sb.append("verdict: ").append(stateName(x.verdict)).append('\n');
    sb.append("source: ").append(sourceName(x.source)).append('\n');
    sb.append("settings_enable_monitor_phantom_procs: ").append(monitorName(x.monitor)).append('\n');
    sb.append("device_config max_phantom_processes: ").append(maxName(x.maxPhantom)).append('\n');
    sb.append("device_config sync_disabled_for_tests: ").append(syncName(x.sync)).append('\n');
    sb.append("WRITE_SECURE_SETTINGS: ").append(x.adbGranted ? "granted" : "not granted").append('\n');
    sb.append("su (cached root): ").append(x.rootCached ? "available" : "not available").append('\n');
    sb.append("tracked apps: total=")
        .append(Math.max(0, x.trackedTotal))
        .append(" battery_exempt=")
        .append(Math.max(0, x.trackedBatteryExempt))
        .append(" notifications_allowed=")
        .append(Math.max(0, x.trackedNotifAllowed))
        .append(" needs_attention=")
        .append(Math.max(0, x.trackedNeedsAttention))
        .append('\n');
    return sb.toString();
  }

  public static String stateName(int verdict) {
    if (verdict == PhantomProcess.VERDICT_LIFTED) return "LIFTED";
    if (verdict == PhantomProcess.VERDICT_RESTRICTED) return "RESTRICTED";
    return "UNKNOWN";
  }

  public static String sourceName(int source) {
    switch (source) {
      case PhantomProcess.SOURCE_SETTINGS:
        return "SETTINGS";
      case PhantomProcess.SOURCE_DEVICE_CONFIG:
        return "DEVICE_CONFIG";
      case PhantomProcess.SOURCE_BOTH:
        return "SETTINGS+DEVICE_CONFIG";
      default:
        return "NONE";
    }
  }

  public static String monitorName(int monitor) {
    if (monitor == 0) return "0 (off)";
    if (monitor == 1) return "1 (on)";
    return "unset/null";
  }

  public static String maxName(long max) {
    if (max < 0) return "unknown/unset";
    return String.valueOf(max);
  }

  public static String syncName(int sync) {
    switch (sync) {
      case PhantomProcess.SYNC_NONE:
        return "none";
      case PhantomProcess.SYNC_UNTIL_REBOOT:
        return "until_reboot";
      case PhantomProcess.SYNC_PERSISTENT:
        return "persistent";
      case PhantomProcess.SYNC_LEGACY_ON:
        return "disabled (Android 12 boolean, mode unknown)";
      default:
        return "unknown";
    }
  }

  private static String text(String s) {
    if (s == null) return "unknown";
    String t = s.trim();
    return t.isEmpty() ? "unknown" : t;
  }
}
