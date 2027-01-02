// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.1.15 "Service Doctor" traffic-light checklist (Shizuku+ · DKMA Monster benchmark).
// No Android imports, so the verdict rules for every check, the honest "never green without a
// real reading" OEM row and the standby-bucket mapping are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

/**
 * Turns the live, honest readings PadGuard has (or could not read) into a traffic-light checklist
 * for the Guard tab: each row is {@code ✓ 확인됨} ({@link #STATE_OK}), {@code ! 수동 필요}
 * ({@link #STATE_MANUAL}) or {@code ? 미지원·미확인} ({@link #STATE_UNKNOWN}).
 *
 * <p>Checks, in order:
 *
 * <ol>
 *   <li>{@link #CHECK_PERMISSION} — {@code WRITE_SECURE_SETTINGS} granted (ADB) or not;
 *   <li>{@link #CHECK_MONITOR} — the global monitor switch {@code settings_enable_monitor_phantom_procs}
 *       (readable without any permission — every 0/1 value is a confirmed reading);
 *   <li>{@link #CHECK_SYNC} — {@code device_config} sync mode {@code sync_disabled_for_tests}; without
 *       {@code su} it is honestly unknown with the manual ADB command;
 *   <li>{@link #CHECK_ROOT} — {@code su} (temporary root) available / probed-negative / not yet probed;
 *   <li>{@link #CHECK_BATTERY} — battery-optimization exemption of PadGuard itself;
 *   <li>{@link #CHECK_OEM} — the maker's own background controls (auto-start, battery, recents
 *       lock): no Android API can read them, so this row is ALWAYS {@link #STATE_MANUAL} and
 *       never green, whatever the OEM;
 *   <li>{@link #CHECK_BG} — the app's background app-op ({@code RUN_ANY_IN_BACKGROUND}) and App
 *       Standby Bucket (DKMA Monster's per-step verification): green only for an active / frequent
 *       bucket and an allowed app-op.
 * </ol>
 */
public final class ServiceDoctor {
  private ServiceDoctor() {}

  /** ✓ a real reading confirmed this item. */
  public static final int STATE_OK = 1;
  /** ! Android cannot read it (or it is off) — the user has to turn it on by hand. */
  public static final int STATE_MANUAL = 2;
  /** ? unreadable / unsupported right now — never a guess. */
  public static final int STATE_UNKNOWN = 3;

  public static final String CHECK_PERMISSION = "permission";
  public static final String CHECK_MONITOR = "monitor";
  public static final String CHECK_SYNC = "sync";
  public static final String CHECK_ROOT = "root";
  public static final String CHECK_BATTERY = "battery";
  public static final String CHECK_OEM = "oem";
  public static final String CHECK_BG = "bg";

  /** Check order on the Service Doctor card. */
  public static final String[] CHECK_IDS = {
    CHECK_PERMISSION, CHECK_MONITOR, CHECK_SYNC, CHECK_ROOT, CHECK_BATTERY, CHECK_OEM, CHECK_BG
  };

  // -------------------- App Standby Bucket values (UsageStatsManager.STANDBY_BUCKET_*)

  public static final int BUCKET_UNKNOWN = -1;
  public static final int BUCKET_EXEMPTED = 5;
  public static final int BUCKET_ACTIVE = 10;
  public static final int BUCKET_WORKING_SET = 20;
  public static final int BUCKET_FREQUENT = 30;
  public static final int BUCKET_RARE = 40;
  /** API 30+: STANDBY_BUCKET_RESTRICTED. */
  public static final int BUCKET_RESTRICTED = 45;
  public static final int BUCKET_NEVER = 50;

  // -------------------- AppOpsManager.MODE_* for RUN_ANY_IN_BACKGROUND

  public static final int APPOP_UNKNOWN = -1;
  public static final int APPOP_ALLOWED = 0;
  public static final int APPOP_IGNORED = 1;
  public static final int APPOP_DEFAULT = 3;
  /** v0.1.16: {@code AppOpsManager.MODE_FOREGROUND} — allowed only while in the foreground. */
  public static final int APPOP_FOREGROUND = 4;

  /** Live readings fed to {@link #checks(Inputs)} (plain fields so the Android layer stays thin). */
  public static final class Inputs {
    /** v0.1.16: running app version shown in the copyable summary header (blank = hidden). */
    public String appVersion = "";
    public boolean adbGranted;
    public int monitor = PhantomProcess.MONITOR_UNSET;
    public long maxPhantom = -1;
    public int sync = PhantomProcess.SYNC_UNKNOWN;
    public boolean rootCached;
    public boolean rootProbed;
    public boolean batteryIgnoring;
    /** {@code AppOpsManager.MODE_*} of {@code RUN_ANY_IN_BACKGROUND}, or {@link #APPOP_UNKNOWN}. */
    public int bgAppOp = APPOP_UNKNOWN;
    /** {@code UsageStatsManager.getAppStandbyBucket()}, or {@link #BUCKET_UNKNOWN}. */
    public int standbyBucket = BUCKET_UNKNOWN;
    public String oem = OemGuide.GENERIC;
    /** v0.1.18: {@code Build.VERSION.RELEASE} for the device environment line ("15"). */
    public String androidRelease = "";
    /** v0.1.18: {@code Build.VERSION.SDK_INT} for the device environment line (35). */
    public int sdkInt = 0;
    /** v0.1.19: the persisted last [다시 확인] time (0 = never) printed in the summary report. */
    public long lastCheckMs = 0L;
    /** v0.1.19: "now" for the stale notice inside the summary report; &lt;= 0 uses the clock. */
    public long nowMs = 0L;
    /** v0.1.19: PC terminal kind for the ADB hint commands ({@code PhantomProcess.SHELL_*}). */
    public int adbShellKind = PhantomProcess.SHELL_CMD;
    /**
     * v1.0.4: the read-only persist.sys.fflag.override.settings_enable_monitor_phantom_procs
     * property value ("" when empty/unread/never probed). When non-empty the monitor row adds an
     * honest note because FeatureFlagUtils falls back to this property when Settings.Global is
     * empty.
     */
    public String fflagOverride = "";
  }

  /** One checklist row: state, localized title key, localized detail line and glossary term. */
  public static final class Check {
    public final String id;
    public final int state;
    public final String titleKey;
    public final String detail;
    /** Glossary id for the row's compact {@code ?} button, or null. */
    public final String helpTerm;

    Check(String id, int state, String titleKey, String detail, String helpTerm) {
      this.id = id;
      this.state = state;
      this.titleKey = titleKey;
      this.detail = detail;
      this.helpTerm = helpTerm;
    }
  }

  /** v0.1.18: how long after the last check the card nudges the user to check again. */
  public static final long STALE_AFTER_MS = 24L * 60L * 60L * 1000L;

  /**
   * v0.1.18: the one-line device environment shown on the Service Doctor and OEM guide cards and
   * inside {@link #summaryReport(Inputs)} — {@code OPPO · ColorOS · Android 15 (API 35)}. Built
   * only from the OEM id, the Android release and the API level; no serial number, IMEI, account
   * or Android ID is ever read or printed.
   */
  public static String deviceLine(Inputs in) {
    Inputs x = in == null ? new Inputs() : in;
    return OemGuide.deviceLine(x.oem, x.androidRelease, x.sdkInt);
  }

  /**
   * v0.1.18: clamps a stored last-check time into {@code 0..BackupStamp.MAX_AT_MS} (2100-01-01
   * UTC). A hand-edited or corrupted pref (Long.MAX_VALUE or a negative value) can never render
   * an absurd far-future date or a negative one.
   */
  public static long clampCheckedAt(long ms) {
    return Math.min(BackupStamp.MAX_AT_MS, Math.max(0L, ms));
  }

  /**
   * v0.1.18: true when the Service Doctor should gently suggest checking again — never checked
   * (0, or a corrupt negative value) or the last check is at least {@link #STALE_AFTER_MS} (24 h)
   * old. A future / corrupt timestamp is clamped to {@link BackupStamp#MAX_AT_MS}, so it stays
   * "recent" and never produces a negative age; a clock set back also never looks stale.
   */
  public static boolean recheckRecommended(long lastCheckMs, long nowMs) {
    long last = clampCheckedAt(lastCheckMs);
    if (last <= 0) return true;
    long now = clampCheckedAt(nowMs);
    return now - last >= STALE_AFTER_MS;
  }

  /** v0.1.18: "마지막 점검 · 12-27 17:05" for the stored check time in the device time zone, or "". */
  public static String lastCheckLine(long lastCheckMs) {
    return lastCheckLine(lastCheckMs, TimeZone.getDefault());
  }

  /** v0.1.18: same line with an explicit time zone (desktop tests pin the clock). */
  public static String lastCheckLine(long lastCheckMs, TimeZone tz) {
    long last = clampCheckedAt(lastCheckMs);
    if (last <= 0) return "";
    String clock = CheckStamp.dateClock(last, tz);
    if (clock.isEmpty()) return "";
    return Lang.f("doctor_last_check", clock);
  }

  /**
   * v0.1.18: the light "다시 확인 권장" caption (never checked / 24 h passed), or "" when the last
   * check is recent. Plain secondary text — never a warning dialog or red banner.
   */
  public static String recheckNotice(long lastCheckMs, long nowMs) {
    if (!recheckRecommended(lastCheckMs, nowMs)) return "";
    long last = clampCheckedAt(lastCheckMs);
    return Lang.t(last <= 0 ? "doctor_stale_never" : "doctor_stale_after");
  }

  /**
   * v0.1.18 self-found (Shizuku+ / DKMA Monster guided wizard): the first row that still needs
   * the user — the first {@link #STATE_MANUAL} row in checklist order, otherwise the first
   * {@link #STATE_UNKNOWN} row, otherwise null (all confirmed).
   */
  public static Check nextStep(List<Check> rows) {
    if (rows == null) return null;
    Check unknown = null;
    for (Check c : rows) {
      if (c == null) continue;
      if (c.state == STATE_MANUAL) return c;
      if (c.state == STATE_UNKNOWN && unknown == null) unknown = c;
    }
    return unknown;
  }

  /** v0.1.18: the one-line "먼저 할 일 · <row title>" hint, or "" when every row is confirmed. */
  public static String nextStepLine(List<Check> rows) {
    Check c = nextStep(rows);
    if (c == null || c.titleKey == null) return "";
    return Lang.f("doctor_next_step", Lang.t(c.titleKey));
  }

  // ------------------------------------- v0.2.0 checklist filter (전체 / 조치 필요)

  /**
   * v0.2.0: the compact 전체 / 조치 필요 filter chips are offered once the checklist has at
   * least this many rows (the seven core checks), so a long list can be narrowed to the items
   * that still need the user.
   */
  public static final int FILTER_MIN_ROWS = 7;

  /**
   * v0.2.0: true when the row still needs attention — anything that is not confirmed, i.e.
   * `! 수동 필요` ({@link #STATE_MANUAL}) or `? 미지원·미확인` ({@link #STATE_UNKNOWN}).
   */
  public static boolean needsAttention(Check c) {
    return c != null && c.state != STATE_OK;
  }

  /** v0.2.0: number of rows that still need attention (the "조치 필요 N" chip count). */
  public static int attentionCount(List<Check> rows) {
    if (rows == null) return 0;
    int n = 0;
    for (Check c : rows) {
      if (needsAttention(c)) n++;
    }
    return n;
  }

  /**
   * v0.2.0: the rows the checklist draws for the chosen filter — 전체 ({@code onlyAttention ==
   * false}) keeps every row in order, 조치 필요 keeps only {@link #needsAttention(Check)} rows in
   * the same order. Null rows are skipped; the result is never null.
   */
  public static List<Check> filterRows(List<Check> rows, boolean onlyAttention) {
    List<Check> out = new ArrayList<>();
    if (rows == null) return out;
    for (Check c : rows) {
      if (c == null) continue;
      if (!onlyAttention || c.state != STATE_OK) out.add(c);
    }
    return out;
  }

  /** v0.2.0: localized 전체 chip label ({@code 전체 7}). */
  public static String filterAllLabel(int total) {
    return Lang.f("doctor_filter_all", total);
  }

  /** v0.2.0: localized 조치 필요 chip label ({@code 조치 필요 3}). */
  public static String filterAttentionLabel(int attention) {
    return Lang.f("doctor_filter_attention", attention);
  }

  /**
   * v0.1.19: the exact ADB / OS action hint for one checklist row — what to run on a PC over USB
   * or which setting screen to open. PadGuard only shows and copies these lines; it never runs
   * them. A row that is already confirmed reports {@link Lang#t(String) doctor_hint_ok} (or the
   * specific "nothing to change" text such as the monitoring switch already off).
   *
   * <p>v0.2.0 audit: the sync row is called "already confirmed" only when the row itself can be
   * confirmed — {@code rootCached} is required, exactly like {@link #checks(Inputs)}. A stale
   * {@code sync == SYNC_PERSISTENT} carried without su used to print "already confirmed — nothing
   * to change" (and hide the copy link) under a `? 미지원·미확인` row.
   */
  public static String actionHint(Check c, Inputs in) {
    if (c == null) return "";
    return actionHint(c.id, in);
  }

  /** v0.1.19: same hint chosen by check id (unknown ids fall back to the background hint). */
  public static String actionHint(String checkId, Inputs in) {
    Inputs x = in == null ? new Inputs() : in;
    String id = checkId == null ? "" : checkId;
    if (CHECK_PERMISSION.equals(id)) {
      if (x.adbGranted) return Lang.t("doctor_hint_ok");
      return Lang.f("doctor_hint_permission", PhantomProcess.adbGrantCommand());
    }
    if (CHECK_MONITOR.equals(id)) {
      if (x.monitor == 0) return Lang.t("doctor_hint_monitor_off");
      if (x.monitor == 1) {
        return Lang.f("doctor_hint_monitor_on", PhantomProcess.adbToggleCommand(true));
      }
      return Lang.f("doctor_hint_monitor_unknown", PhantomProcess.adbSettingsReadCommand());
    }
    if (CHECK_SYNC.equals(id)) {
      if (syncConfirmed(x)) return Lang.t("doctor_hint_ok");
      return Lang.f("doctor_hint_sync", syncReadAdb(x), AdbDoctor.syncPersist());
    }
    if (CHECK_ROOT.equals(id)) {
      if (x.rootCached) return Lang.t("doctor_hint_root_ok");
      return Lang.f("doctor_hint_root", syncReadAdb(x));
    }
    if (CHECK_BATTERY.equals(id)) {
      if (x.batteryIgnoring) return Lang.t("doctor_hint_ok");
      return Lang.f("doctor_hint_battery", AdbDoctor.batteryWhitelistAdd());
    }
    if (CHECK_OEM.equals(id)) {
      String oem = OemGuide.normalize(x.oem);
      StringBuilder steps = new StringBuilder();
      for (String step : OemGuide.STEPS) {
        if (steps.length() > 0) steps.append('\n');
        steps
            .append(Lang.t(OemGuide.stepTitleKey(step)))
            .append(" — ")
            .append(Lang.t(OemGuide.bodyKey(oem, step)));
      }
      return Lang.f("doctor_hint_oem", steps.toString());
    }
    // CHECK_BG (and any unknown id)
    boolean bucketKnown = knownBucket(x.standbyBucket);
    boolean opKnown = appOpKnown(x.bgAppOp);
    boolean opBlocks = opKnown && !appOpGood(x.bgAppOp);
    boolean bucketBlocks = bucketKnown && !bucketGood(x.standbyBucket);
    if (opKnown && bucketKnown && !opBlocks && !bucketBlocks) {
      return Lang.t("doctor_hint_ok");
    }
    if (opBlocks || bucketBlocks) {
      return Lang.f("doctor_hint_bg_fix", AdbDoctor.bgAppOpAllow(), AdbDoctor.standbyBucketActive());
    }
    return Lang.f("doctor_hint_bg_read", AdbDoctor.bgAppOpRead(), AdbDoctor.standbyBucketRead());
  }

  /**
   * v1.0.1 (성욱님 피드백 #16976 · #16993 · #17011): the <b>pure executable commands only</b> for one
   * checklist row — no Korean/English guidance sentences, no labels. The row's "조치 명령 복사"
   * link and the hint dialog's "조치 방법 복사" button copy this text instead of
   * {@link #actionHint}, so a pasted command never carries prose. Lines are the PC ADB commands in
   * the hint, de-duplicated, in the same order; a row with nothing to run (already confirmed, or
   * the OEM row whose switches are set by hand) returns the empty string "".
   */
  public static String actionCommands(Check c, Inputs in) {
    if (c == null) return "";
    return actionCommands(c.id, in);
  }

  /** v1.0.1: pure commands for one check id (unknown ids follow the background rule). */
  public static String actionCommands(String checkId, Inputs in) {
    Inputs x = in == null ? new Inputs() : in;
    String id = checkId == null ? "" : checkId;
    if (CHECK_PERMISSION.equals(id)) {
      if (x.adbGranted) return "";
      return PhantomProcess.adbGrantCommand();
    }
    if (CHECK_MONITOR.equals(id)) {
      if (x.monitor == 0) return "";
      if (x.monitor == 1) return PhantomProcess.adbToggleCommand(true);
      return PhantomProcess.adbSettingsReadCommand();
    }
    if (CHECK_SYNC.equals(id)) {
      if (syncConfirmed(x)) return "";
      return syncReadAdb(x) + "\n" + AdbDoctor.syncPersist();
    }
    if (CHECK_ROOT.equals(id)) {
      if (x.rootCached) return "";
      return syncReadAdb(x);
    }
    if (CHECK_BATTERY.equals(id)) {
      if (x.batteryIgnoring) return "";
      return AdbDoctor.batteryWhitelistAdd();
    }
    if (CHECK_OEM.equals(id)) return "";
    boolean bucketKnown = knownBucket(x.standbyBucket);
    boolean opKnown = appOpKnown(x.bgAppOp);
    boolean opBlocks = opKnown && !appOpGood(x.bgAppOp);
    boolean bucketBlocks = bucketKnown && !bucketGood(x.standbyBucket);
    if (opKnown && bucketKnown && !opBlocks && !bucketBlocks) return "";
    if (opBlocks || bucketBlocks) {
      return AdbDoctor.bgAppOpAllow() + "\n" + AdbDoctor.standbyBucketActive();
    }
    return AdbDoctor.bgAppOpRead() + "\n" + AdbDoctor.standbyBucketRead();
  }

  /**
   * v0.1.19: true when this row still has something to run or look up (the row shows its compact
   * "조치 명령 복사" link only then). A confirmed row with nothing to change — or the monitoring
   * switch already off / su already available — is not actionable even though its hint explains why.
   * v1.0.1: the OEM row is no longer actionable — it has no command (its switches are set by hand
   * in the maker's settings), so the copy link is hidden and only the hint dialog explains it.
   */
  public static boolean hintActionable(Check c, Inputs in) {
    if (c == null) return false;
    return hintActionable(c.id, in);
  }

  /** v0.1.19: same decision by check id (unknown ids follow the background rule). */
  public static boolean hintActionable(String checkId, Inputs in) {
    Inputs x = in == null ? new Inputs() : in;
    String id = checkId == null ? "" : checkId;
    if (CHECK_PERMISSION.equals(id)) return !x.adbGranted;
    if (CHECK_MONITOR.equals(id)) return x.monitor != 0;
    if (CHECK_SYNC.equals(id)) return !syncConfirmed(x);
    if (CHECK_ROOT.equals(id)) return !x.rootCached;
    if (CHECK_BATTERY.equals(id)) return !x.batteryIgnoring;
    if (CHECK_OEM.equals(id)) return false;
    boolean opKnown = appOpKnown(x.bgAppOp);
    boolean bucketKnown = knownBucket(x.standbyBucket);
    boolean opBlocks = opKnown && !appOpGood(x.bgAppOp);
    boolean bucketBlocks = bucketKnown && !bucketGood(x.standbyBucket);
    return !(opKnown && bucketKnown && !opBlocks && !bucketBlocks);
  }

  /**
   * v0.2.0: the sync row is confirmed only when su is available to read it AND the reading is
   * {@code persistent} — the same rule {@link #checks(Inputs)} uses for the row's state.
   */
  private static boolean syncConfirmed(Inputs x) {
    return x != null && x.rootCached && x.sync == PhantomProcess.SYNC_PERSISTENT;
  }

  /** v0.1.19: the PC ADB sync-mode read for the device's Android version (13+ default). */
  private static String syncReadAdb(Inputs x) {
    if (x != null && x.sdkInt > 0) return PhantomProcess.adbSyncReadCommand(x.sdkInt);
    return "adb shell " + PhantomProcess.syncReadCommand();
  }

  /** The traffic-light symbol for a state: {@code ✓} / {@code !} / {@code ?}. */
  public static String symbol(int state) {
    if (state == STATE_OK) return "✓";
    if (state == STATE_MANUAL) return "!";
    return "?";
  }

  /** Lang key of the state label ({@code 확인됨} / {@code 수동 필요} / {@code 미지원·미확인}). */
  public static String stateLabelKey(int state) {
    if (state == STATE_OK) return "doctor_state_ok";
    if (state == STATE_MANUAL) return "doctor_state_manual";
    return "doctor_state_unknown";
  }

  /** Pill level for a state: OK → green, MANUAL → amber warning, UNKNOWN → neutral info. */
  public static Readiness.Level level(int state) {
    if (state == STATE_OK) return Readiness.Level.OK;
    if (state == STATE_MANUAL) return Readiness.Level.WARN;
    return Readiness.Level.INFO;
  }

  /** Lang key of the title of one check. */
  public static String titleKey(String id) {
    if (CHECK_PERMISSION.equals(id)) return "doctor_check_permission";
    if (CHECK_MONITOR.equals(id)) return "doctor_check_monitor";
    if (CHECK_SYNC.equals(id)) return "doctor_check_sync";
    if (CHECK_ROOT.equals(id)) return "doctor_check_root";
    if (CHECK_BATTERY.equals(id)) return "doctor_check_battery";
    if (CHECK_OEM.equals(id)) return "doctor_check_oem";
    return "doctor_check_bg";
  }

  /** Glossary id shown beside a check's title ({@code ?} button), or null. */
  public static String helpTerm(String id, String oem) {
    if (CHECK_PERMISSION.equals(id)) return Glossary.WSS;
    if (CHECK_MONITOR.equals(id)) return Glossary.MONITOR;
    if (CHECK_SYNC.equals(id)) return Glossary.DEVICE_CONFIG;
    if (CHECK_OEM.equals(id)) {
      String o = OemGuide.normalize(oem);
      return OemGuide.COLOROS.equals(o) || OemGuide.OXYGENOS.equals(o) ? Glossary.ATHENA : null;
    }
    // v0.1.16 self-found: the standby-bucket / RUN_ANY_IN_BACKGROUND ? explanation.
    if (CHECK_BG.equals(id)) return Glossary.BUCKET;
    return null;
  }

  /** Lang key of a standby-bucket name. */
  public static String bucketKey(int bucket) {
    switch (bucket) {
      case BUCKET_EXEMPTED:
        return "doctor_bucket_exempted";
      case BUCKET_ACTIVE:
        return "doctor_bucket_active";
      case BUCKET_WORKING_SET:
        return "doctor_bucket_working_set";
      case BUCKET_FREQUENT:
        return "doctor_bucket_frequent";
      case BUCKET_RARE:
        return "doctor_bucket_rare";
      case BUCKET_RESTRICTED:
        return "doctor_bucket_restricted";
      case BUCKET_NEVER:
        return "doctor_bucket_never";
      default:
        return "doctor_bucket_unknown";
    }
  }

  /** Localized bucket name (unknown for -1 or any value outside the known buckets). */
  public static String bucketName(int bucket) {
    return Lang.t(bucketKey(knownBucket(bucket) ? bucket : BUCKET_UNKNOWN));
  }

  /** True for the seven real bucket values Android reports. */
  public static boolean knownBucket(int bucket) {
    return bucket == BUCKET_EXEMPTED
        || bucket == BUCKET_ACTIVE
        || bucket == BUCKET_WORKING_SET
        || bucket == BUCKET_FREQUENT
        || bucket == BUCKET_RARE
        || bucket == BUCKET_RESTRICTED
        || bucket == BUCKET_NEVER;
  }

  /** Buckets in which Android still lets the app run normally in the background. */
  public static boolean bucketGood(int bucket) {
    return bucket == BUCKET_EXEMPTED
        || bucket == BUCKET_ACTIVE
        || bucket == BUCKET_WORKING_SET
        || bucket == BUCKET_FREQUENT;
  }

  /**
   * v0.1.16: true for every real {@code AppOpsManager.MODE_*} reading of the app-op. An unknown
   * op ({@code MODE_ERRORED}) or a failed read stays unknown; {@link #APPOP_FOREGROUND} is a real
   * reading that does NOT allow background execution.
   */
  public static boolean appOpKnown(int mode) {
    return mode == APPOP_ALLOWED || mode == APPOP_IGNORED || mode == APPOP_DEFAULT
        || mode == APPOP_FOREGROUND;
  }

  /** True for the app-op modes that mean "background execution allowed" (allowed / default). */
  public static boolean appOpGood(int mode) {
    return mode == APPOP_ALLOWED || mode == APPOP_DEFAULT;
  }

  /** v0.1.17: Lang key of a readable app-op mode label ({@code doctor_appop_*}). */
  public static String appOpKey(int mode) {
    if (mode == APPOP_ALLOWED) return "doctor_appop_allowed";
    if (mode == APPOP_IGNORED) return "doctor_appop_ignored";
    if (mode == APPOP_DEFAULT) return "doctor_appop_default";
    if (mode == APPOP_FOREGROUND) return "doctor_appop_foreground";
    return "doctor_appop_unknown";
  }

  /** v0.1.17: localized app-op mode name (unknown for any value outside the real modes). */
  public static String appOpName(int mode) {
    return Lang.t(appOpKey(appOpKnown(mode) ? mode : APPOP_UNKNOWN));
  }

  /**
   * v1.0.4: true when the fflag override property value is non-empty — the Service Doctor
   * monitor row then adds the honest note that AOSP FeatureFlagUtils falls back to this property
   * when Settings.Global is empty.
   */
  public static boolean fflagOverridePresent(String value) {
    return value != null && !value.trim().isEmpty();
  }

  /**
   * v1.0.4: the honest note for a non-empty fflag override property value (folded to one bounded
   * line), or "" when the property is empty/unread.
   */
  public static String fflagOverrideNote(String value) {
    if (!fflagOverridePresent(value)) return "";
    return Lang.f(
        "doctor_monitor_fflag_override",
        Diagnostic.oneLine(value.trim(), Diagnostic.MAX_DOCTOR_LINE_CHARS));
  }

  /**
   * Builds the seven checklist rows from the live readings.
   *
   * <p>Honesty rules: a value that could not be read is {@link #STATE_UNKNOWN} (never OK); the
   * OEM row is always {@link #STATE_MANUAL}; the sync row needs {@code su} (without it the
   * detail line carries the manual ADB command); the background row is OK only when the app-op
   * allows it AND the standby bucket is good.
   */
  public static List<Check> checks(Inputs in) {
    Inputs x = in == null ? new Inputs() : in;
    List<Check> out = new ArrayList<>(CHECK_IDS.length);
    String oem = OemGuide.normalize(x.oem);

    // 1) WRITE_SECURE_SETTINGS (ADB)
    out.add(
        new Check(
            CHECK_PERMISSION,
            x.adbGranted ? STATE_OK : STATE_MANUAL,
            titleKey(CHECK_PERMISSION),
            Lang.t(x.adbGranted ? "doctor_permission_ok" : "doctor_permission_need"),
            helpTerm(CHECK_PERMISSION, oem)));

    // 2) settings_enable_monitor_phantom_procs — Settings.Global is readable without permission
    int monitorState = (x.monitor == 0 || x.monitor == 1) ? STATE_OK : STATE_UNKNOWN;
    String monitorDetail =
        x.monitor == 0
            ? Lang.f("doctor_monitor_detail", Lang.t("guard_val_off"))
            : x.monitor == 1
                ? Lang.f("doctor_monitor_detail", Lang.t("guard_val_on"))
                : Lang.t("doctor_monitor_unknown");
    // v1.0.4: if the fflag override property is set, say honestly that FeatureFlagUtils falls
    // back to it when Settings.Global is empty (the value is a live getprop reading).
    String fflagNote = fflagOverrideNote(x.fflagOverride);
    if (!fflagNote.isEmpty()) monitorDetail = monitorDetail + "\n" + fflagNote;
    out.add(
        new Check(
            CHECK_MONITOR, monitorState, titleKey(CHECK_MONITOR), monitorDetail, helpTerm(CHECK_MONITOR, oem)));

    // 3) device_config sync mode — only su can read it; without su: honest unknown + ADB hint
    int syncState;
    String syncDetail;
    if (!x.rootCached) {
      syncState = STATE_UNKNOWN;
      syncDetail = Lang.t("doctor_sync_need_root");
    } else if (x.sync == PhantomProcess.SYNC_UNKNOWN) {
      syncState = STATE_UNKNOWN;
      syncDetail = Lang.t("doctor_sync_unknown");
    } else {
      syncState = STATE_OK;
      syncDetail = Lang.f("doctor_sync_ok", Lang.t(PhantomProcess.syncLabelKey(x.sync)));
    }
    out.add(new Check(CHECK_SYNC, syncState, titleKey(CHECK_SYNC), syncDetail, helpTerm(CHECK_SYNC, oem)));

    // 4) su (temporary root)
    int rootState;
    String rootDetail;
    if (x.rootCached) {
      rootState = STATE_OK;
      rootDetail = Lang.t("doctor_root_ok");
    } else if (x.rootProbed) {
      rootState = STATE_MANUAL;
      rootDetail = Lang.t("doctor_root_no");
    } else {
      rootState = STATE_UNKNOWN;
      rootDetail = Lang.t("doctor_root_unprobed");
    }
    out.add(new Check(CHECK_ROOT, rootState, titleKey(CHECK_ROOT), rootDetail, null));

    // 5) battery optimization exemption (PowerManager.isIgnoringBatteryOptimizations)
    out.add(
        new Check(
            CHECK_BATTERY,
            x.batteryIgnoring ? STATE_OK : STATE_MANUAL,
            titleKey(CHECK_BATTERY),
            Lang.t(x.batteryIgnoring ? "doctor_battery_ok" : "doctor_battery_need"),
            null));

    // 6) OEM background management — NEVER green: no Android API can read these toggles
    out.add(
        new Check(
            CHECK_OEM,
            STATE_MANUAL,
            titleKey(CHECK_OEM),
            Lang.f("doctor_oem_manual", Lang.t(OemGuide.nameKey(oem))),
            helpTerm(CHECK_OEM, oem)));

    // 7) background app-op + App Standby Bucket (DKMA Monster per-step verification)
    boolean bucketKnown = knownBucket(x.standbyBucket);
    boolean appOpKnown = appOpKnown(x.bgAppOp);
    String bucketText = Lang.t(bucketKey(bucketKnown ? x.standbyBucket : BUCKET_UNKNOWN));
    int bgState;
    String bgDetail;
    boolean opBlocks = appOpKnown && !appOpGood(x.bgAppOp);
    boolean bucketBlocks = bucketKnown && !bucketGood(x.standbyBucket);
    if (!bucketKnown && !appOpKnown) {
      bgState = STATE_UNKNOWN;
      bgDetail = Lang.t("doctor_bg_unknown");
    } else if (opBlocks) {
      // v0.1.17 audit: when the app-op is the blocking reading, name the actual app-op value
      // (foreground only / ignored). The old detail printed only the standby bucket name, so a
      // good bucket such as "Active" read as if the bucket were the problem.
      bgState = STATE_MANUAL;
      bgDetail = Lang.f("doctor_bg_manual_op", appOpName(x.bgAppOp), bucketText);
    } else if (bucketBlocks) {
      bgState = STATE_MANUAL;
      bgDetail = Lang.f("doctor_bg_manual", bucketText);
    } else if (!bucketKnown || !appOpKnown) {
      // v0.1.16 audit: a green ✓ needs BOTH readings. When only one of the app-op / bucket
      // could be read (for example the app-op is MODE_ERRORED on a ROM that does not know the
      // op), the row is honestly unknown — never a guess that looks confirmed.
      bgState = STATE_UNKNOWN;
      bgDetail = Lang.f("doctor_bg_partial", bucketText);
    } else {
      bgState = STATE_OK;
      bgDetail = Lang.f("doctor_bg_ok", bucketText);
    }
    out.add(new Check(CHECK_BG, bgState, titleKey(CHECK_BG), bgDetail, helpTerm(CHECK_BG, oem)));

    return Collections.unmodifiableList(out);
  }

  /** v0.1.16: stable ASCII state code for the shared diagnostic report / copyable summary. */
  public static String stateCode(int state) {
    if (state == STATE_OK) return "OK";
    if (state == STATE_MANUAL) return "MANUAL";
    return "UNKNOWN";
  }

  /**
   * v0.1.16: the one-tap localized "진단 요약" copied from the Service Doctor card. It carries
   * only the detected OEM name, the running app version and the seven verdict lines — no device
   * model, account, package list, path or other personal data — and every line still goes
   * through {@link Diagnostic#redactSensitive(String)} so no accidental secret can ride along.
   * v0.1.17: the version and every detail are folded to one bounded line
   * ({@link Diagnostic#oneLine(String, int)}) and one leading v is stripped ({@link #summaryVersion}).
   */
  /** v0.1.17: longest version text the summary title prints (one line, cut with an ellipsis). */
  public static final int SUMMARY_VERSION_CHARS = 24;

  public static String summaryReport(Inputs in) {
    Inputs x = in == null ? new Inputs() : in;
    List<Check> rows = checks(x);
    StringBuilder sb = new StringBuilder();
    sb.append(Lang.t("doctor_summary_report_title"));
    // v0.1.17 audit: MainActivity passes versionLabel() ("v0.1.17"), so the old code's blind
    // " · v" prefix produced "· vv0.1.17" in every copied summary. Strip one leading v/V through
    // AppUpdater.normalizeVersion AND fold the value through the shared one-line sanitizer, so a
    // version carrying a line break or a secret can never forge an extra summary line.
    String ver = summaryVersion(x.appVersion);
    if (!ver.isEmpty()) sb.append(" · v").append(ver);
    sb.append('\n').append(summaryText(rows)).append('\n');
    sb.append(Lang.f("doctor_summary_oem", Lang.t(OemGuide.nameKey(x.oem)))).append('\n');
    // v0.1.18: the one-line device environment (maker · OS family · Android version/API) so a
    // copied summary shows what the verdicts apply to — no serial, IMEI, account or Android ID.
    sb.append(Lang.f("doctor_summary_device", Diagnostic.oneLine(deviceLine(x), Diagnostic.MAX_DOCTOR_LINE_CHARS)))
        .append('\n');
    // v0.1.19: the card's last check line, light "다시 확인 권장" caption and "먼저 할 일" line are
    // part of the copyable summary too — the same strings, folded and secret-masked like the rest.
    String lastLine = lastCheckLine(x.lastCheckMs);
    if (!lastLine.isEmpty()) {
      sb.append(Diagnostic.oneLine(lastLine, Diagnostic.MAX_DOCTOR_LINE_CHARS)).append('\n');
    }
    long now = x.nowMs > 0 ? x.nowMs : System.currentTimeMillis();
    String stale = recheckNotice(x.lastCheckMs, now);
    if (!stale.isEmpty()) {
      sb.append(Diagnostic.oneLine(stale, Diagnostic.MAX_DOCTOR_LINE_CHARS)).append('\n');
    }
    String next = nextStepLine(rows);
    if (!next.isEmpty()) {
      sb.append(Diagnostic.oneLine(next, Diagnostic.MAX_DOCTOR_LINE_CHARS)).append('\n');
    }
    for (Check c : rows) {
      sb.append(symbol(c.state))
          .append(' ')
          .append(Lang.t(stateLabelKey(c.state)))
          .append(" · ")
          .append(Lang.t(c.titleKey))
          .append(": ")
          .append(Diagnostic.oneLine(c.detail, Diagnostic.MAX_DOCTOR_LINE_CHARS))
          .append('\n');
    }
    return Diagnostic.redactSensitive(sb.toString().trim());
  }

  /**
   * v0.1.17: the title version without a leading v/V, folded to one line of at most
   * {@link #SUMMARY_VERSION_CHARS} chars ("" when blank or nothing printable is left).
   */
  public static String summaryVersion(String appVersion) {
    if (appVersion == null) return "";
    String norm = AppUpdater.normalizeVersion(appVersion);
    if (norm.isEmpty()) return "";
    String line = Diagnostic.oneLine(norm, SUMMARY_VERSION_CHARS);
    return "unknown".equals(line) ? "" : line;
  }

  /** Number of rows in {@code state}. */
  public static int count(List<Check> list, int state) {
    if (list == null) return 0;
    int n = 0;
    for (Check c : list) {
      if (c != null && c.state == state) n++;
    }
    return n;
  }

  /** One-line count pill text: {@code N 확인 · M 수동 필요 · K 미확인}. */
  public static String summaryText(List<Check> list) {
    return Lang.f(
        "doctor_summary_pill",
        count(list, STATE_OK),
        count(list, STATE_MANUAL),
        count(list, STATE_UNKNOWN));
  }

  /** Overall pill level: amber when anything needs the user, neutral when only unknown, green when all OK. */
  public static Readiness.Level summaryLevel(List<Check> list) {
    if (count(list, STATE_MANUAL) > 0) return Readiness.Level.WARN;
    if (count(list, STATE_UNKNOWN) > 0) return Readiness.Level.INFO;
    return Readiness.Level.OK;
  }

  /** {@code AppOpsManager} string for "run in background" ({@code OPSTR_RUN_ANY_IN_BACKGROUND}). */
  public static final String OP_RUN_ANY_IN_BACKGROUND = "android:run_any_in_background";
}
