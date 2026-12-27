// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.1.14 pure-Java state-change detection + local change history for the
// child-process restriction. No Android imports, so the comparison rules, the bounded history
// codec and the ADB/root guidance keys are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.List;

/**
 * Watches the child-process restriction for changes PadGuard did not make.
 *
 * <p>Scenario (OPD2515, ColorOS 17): after a reboot or a Play services config sync the global
 * switch {@code settings_enable_monitor_phantom_procs} can flip from {@code 0} (lifted) back to
 * {@code 1} (limited) — or GMS resets {@code device_config max_phantom_processes} to 32 — while
 * PadGuard is not running. No boot broadcast is registered (the manifest keeps exactly three
 * permissions); instead the app stores the last state the user confirmed or set
 * ({@link Known}, "last known mode" + {@code lastChangedAt}) in its own prefs and compares every
 * fresh read against it:
 *
 * <ul>
 *   <li>first read ever → remember it, no alert;
 *   <li>same state ({@link #sameState}) → nothing;
 *   <li>different state → one {@link Entry} (method {@link #KIND_DETECTED}, before → after) goes
 *       into the bounded history (newest first, {@value #MAX_ENTRIES} entries) and a {@link Drift}
 *       keeps the alert banner on the Guard tab until the user applies the old state again,
 *       dismisses it, or PadGuard itself changes the state.
 * </ul>
 *
 * <p>PadGuard's own toggles and Quick Settings tile taps call {@link #entry(long, int,
 * PhantomProcess.State, PhantomProcess.State)} and become {@link Known} right away, so they are
 * recorded in the history as user actions and never re-reported as drift.
 *
 * <p>An entry holds numbers only (epoch ms, method kind, before/after verdict, monitor value,
 * max value and sync mode) — no package names, no paths, no free text — so the local log carries
 * no sensitive information and can be cleared at any time.
 */
public final class GuardHistory {
  private GuardHistory() {}

  /** Most entries kept in the local history (newest first). */
  public static final int MAX_ENTRIES = 16;

  /** Upper bound on the text read back from prefs (a hand-edited value can never do heavy work). */
  public static final int MAX_ENCODED_CHARS = 8192;

  /** Method kinds. */
  public static final int KIND_NONE = 0;
  public static final int KIND_ADB = 1;
  public static final int KIND_ROOT = 2;
  public static final int KIND_TILE = 3;
  public static final int KIND_SYNC = 4;
  public static final int KIND_DETECTED = 5;

  /** What happened across a recorded change (picks the one-line warning badge). */
  public static final int TRANSITION_REVERTED = 1;
  public static final int TRANSITION_LIFTED = 2;
  public static final int TRANSITION_MONITOR_ON = 3;
  public static final int TRANSITION_MONITOR_OFF = 4;
  public static final int TRANSITION_OTHER = 5;

  /** Same upper time bound as {@link BackupStamp#MAX_AT_MS}: anything later is a corrupt value. */
  public static final long MAX_AT_MS = BackupStamp.MAX_AT_MS;

  // ---------------------------------------------------------------- Entry

  /** One recorded change: when, how, and the state before → after. */
  public static final class Entry {
    public final long atMs;
    public final int kind;
    public final int fromVerdict;
    public final int toVerdict;
    public final int fromMonitor;
    public final int toMonitor;
    public final long fromMax;
    public final long toMax;
    public final int fromSync;
    public final int toSync;

    Entry(
        long atMs,
        int kind,
        int fromVerdict,
        int toVerdict,
        int fromMonitor,
        int toMonitor,
        long fromMax,
        long toMax,
        int fromSync,
        int toSync) {
      this.atMs = atMs;
      this.kind = kind;
      this.fromVerdict = fromVerdict;
      this.toVerdict = toVerdict;
      this.fromMonitor = fromMonitor;
      this.toMonitor = toMonitor;
      this.fromMax = fromMax;
      this.toMax = toMax;
      this.fromSync = fromSync;
      this.toSync = toSync;
    }

    /** {@code at|kind|fv|tv|fm|tm|fmax|tmax|fsync|tsync} — numbers only. */
    String encode() {
      return atMs
          + "|" + kind
          + "|" + fromVerdict
          + "|" + toVerdict
          + "|" + fromMonitor
          + "|" + toMonitor
          + "|" + fromMax
          + "|" + toMax
          + "|" + fromSync
          + "|" + toSync;
    }
  }

  /** Builds an entry from a before/after state pair; {@code before} may be null (unknown). */
  public static Entry entry(
      long atMs, int kind, PhantomProcess.State before, PhantomProcess.State after) {
    if (after == null) return null;
    int k = validKind(kind) ? kind : KIND_DETECTED;
    long at = clampTime(atMs);
    int fv = before == null ? PhantomProcess.VERDICT_UNKNOWN : before.verdict;
    int fm = before == null ? PhantomProcess.MONITOR_UNSET : before.monitor;
    long fmax = before == null ? -1 : clampMax(before.maxPhantom);
    int fs = before == null ? PhantomProcess.SYNC_UNKNOWN : before.sync;
    return new Entry(
        at,
        k,
        validVerdict(fv) ? fv : PhantomProcess.VERDICT_UNKNOWN,
        validVerdict(after.verdict) ? after.verdict : PhantomProcess.VERDICT_UNKNOWN,
        validMonitor(fm) ? fm : PhantomProcess.MONITOR_UNSET,
        validMonitor(after.monitor) ? after.monitor : PhantomProcess.MONITOR_UNSET,
        fmax,
        clampMax(after.maxPhantom),
        validSync(fs) ? fs : PhantomProcess.SYNC_UNKNOWN,
        validSync(after.sync) ? after.sync : PhantomProcess.SYNC_UNKNOWN);
  }

  private static Entry decodeEntry(String line) {
    if (line == null) return null;
    String[] p = line.trim().split("\\|", -1);
    if (p.length != 10) return null;
    try {
      long at = Long.parseLong(p[0]);
      int kind = Integer.parseInt(p[1]);
      int fv = Integer.parseInt(p[2]);
      int tv = Integer.parseInt(p[3]);
      int fm = Integer.parseInt(p[4]);
      int tm = Integer.parseInt(p[5]);
      long fmax = Long.parseLong(p[6]);
      long tmax = Long.parseLong(p[7]);
      int fs = Integer.parseInt(p[8]);
      int ts = Integer.parseInt(p[9]);
      if (at < 0 || at > MAX_AT_MS) return null;
      if (!validKind(kind)) return null;
      if (!validVerdict(fv) || !validVerdict(tv)) return null;
      if (!validMonitor(fm) || !validMonitor(tm)) return null;
      if (!validMax(fmax) || !validMax(tmax)) return null;
      if (!validSync(fs) || !validSync(ts)) return null;
      return new Entry(at, kind, fv, tv, fm, tm, fmax, tmax, fs, ts);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  // ---------------------------------------------------------------- history codec

  /**
   * Decodes the stored history (newest first). Malformed lines are skipped, at most
   * {@link #MAX_ENTRIES} valid entries are returned, and input longer than
   * {@link #MAX_ENCODED_CHARS} is ignored beyond that bound.
   */
  public static List<Entry> entries(String encoded) {
    List<Entry> out = new ArrayList<>();
    if (encoded == null || encoded.isEmpty()) return out;
    String text = encoded;
    if (text.length() > MAX_ENCODED_CHARS) {
      // v0.1.15 audit: a blind substring(0, MAX_ENCODED_CHARS) could cut a valid-looking line in
      // the middle of its last number (e.g. "…|0|000…0" truncated to a run of zeros decodes as
      // a fabricated entry with toSync = 0). Cut back to the last complete line instead; a single
      // oversized line with no newline inside the bound contains nothing trustworthy.
      int nl = text.lastIndexOf('\n', MAX_ENCODED_CHARS - 1);
      if (nl < 0) return out;
      text = text.substring(0, nl);
    }
    String[] lines = text.split("\\r?\\n", -1);
    for (String line : lines) {
      if (out.size() >= MAX_ENTRIES) break;
      Entry e = decodeEntry(line);
      if (e != null) out.add(e);
    }
    return out;
  }

  /** Serializes entries newest first (at most {@link #MAX_ENTRIES}). */
  public static String encodeEntries(List<Entry> list) {
    StringBuilder sb = new StringBuilder();
    if (list == null) return "";
    int n = 0;
    for (Entry e : list) {
      if (e == null) continue;
      if (n >= MAX_ENTRIES) break;
      if (n > 0) sb.append('\n');
      sb.append(e.encode());
      n++;
    }
    return sb.toString();
  }

  /** Prepends {@code e} (newest first), keeps at most {@link #MAX_ENTRIES} entries. */
  public static String appendEntry(String encoded, Entry e) {
    if (e == null) return encoded == null ? "" : encoded;
    List<Entry> list = entries(encoded);
    List<Entry> next = new ArrayList<>(MAX_ENTRIES + 1);
    next.add(e);
    for (Entry old : list) {
      if (next.size() >= MAX_ENTRIES) break;
      next.add(old);
    }
    return encodeEntries(next);
  }

  // ---------------------------------------------------------------- Known state

  /** The last state the user confirmed or set ("last known mode" + lastChangedAt). */
  public static final class Known {
    public final int verdict;
    public final int monitor;
    public final long max;
    public final int source;
    public final int sync;
    /** Epoch ms when this state was confirmed/set (the lastChangedAt of the Guard card). */
    public final long atMs;
    /** Settings.Global boot_count at that moment, or -1 when unreadable. */
    public final int boot;
    /** Method kind that produced this state ({@link #KIND_NONE} when unknown). */
    public final int method;

    Known(
        int verdict,
        int monitor,
        long max,
        int source,
        int sync,
        long atMs,
        int boot,
        int method) {
      this.verdict = verdict;
      this.monitor = monitor;
      this.max = max;
      this.source = source;
      this.sync = sync;
      this.atMs = atMs;
      this.boot = boot;
      this.method = method;
    }

    String encode() {
      return verdict
          + "|" + monitor
          + "|" + max
          + "|" + source
          + "|" + sync
          + "|" + atMs
          + "|" + boot
          + "|" + method;
    }
  }

  /** Builds a Known snapshot from a read state. */
  public static Known knownOf(PhantomProcess.State s, int boot, long nowMs, int method) {
    if (s == null) return null;
    // v0.1.18 audit: encode/decode round-trip — decodeKnown() rejects boot < -1, so a corrupt
    // Settings.Global boot_count (for example -5) used to be written as "…|-5|…" and then
    // dropped as undecodable on the next read, resetting drift detection to "first read ever".
    // Anything below -1 is stored as -1 (unreadable), the same marker bootCount() uses.
    int b = Math.max(-1, boot);
    return new Known(
        validVerdict(s.verdict) ? s.verdict : PhantomProcess.VERDICT_UNKNOWN,
        validMonitor(s.monitor) ? s.monitor : PhantomProcess.MONITOR_UNSET,
        clampMax(s.maxPhantom),
        validSource(s.source) ? s.source : PhantomProcess.SOURCE_NONE,
        validSync(s.sync) ? s.sync : PhantomProcess.SYNC_UNKNOWN,
        clampTime(nowMs),
        b,
        validKind(method) ? method : KIND_NONE);
  }

  /** Decodes a stored Known snapshot; null when absent or corrupt. */
  public static Known decodeKnown(String encoded) {
    if (encoded == null || encoded.isEmpty() || encoded.length() > 200) return null;
    String[] p = encoded.trim().split("\\|", -1);
    if (p.length != 8) return null;
    try {
      int v = Integer.parseInt(p[0]);
      int m = Integer.parseInt(p[1]);
      long max = Long.parseLong(p[2]);
      int src = Integer.parseInt(p[3]);
      int sync = Integer.parseInt(p[4]);
      long at = Long.parseLong(p[5]);
      int boot = Integer.parseInt(p[6]);
      int method = Integer.parseInt(p[7]);
      if (!validVerdict(v) || !validMonitor(m) || !validMax(max) || !validSource(src)
          || !validSync(sync) || at < 0 || at > MAX_AT_MS || boot < -1) {
        return null;
      }
      if (method != KIND_NONE && !validKind(method)) method = KIND_NONE;
      return new Known(v, m, max, src, sync, at, boot, method);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  // ---------------------------------------------------------------- comparison

  /** Bucketed max_phantom_processes value: 0 unknown, 1 unlimited, 2 default 32, 3 anything else. */
  static int maxBucket(long max) {
    if (max < 0) return 0;
    if (max >= PhantomProcess.UNLIMITED_THRESHOLD) return 1;
    if (max == PhantomProcess.DEFAULT_MAX) return 2;
    return 3;
  }

  /**
   * True when {@code cur} is the same restriction state as the last known/confirmed one:
   * same verdict, same monitor switch, same carrying source and the same class of
   * max_phantom_processes (unknown / unlimited / default 32 / other). The sync mode alone does
   * not make a state different — it does not change what the limit is doing right now.
   */
  public static boolean sameState(Known k, PhantomProcess.State cur) {
    if (k == null || cur == null) return false;
    return k.verdict == cur.verdict
        && k.monitor == cur.monitor
        && k.source == cur.source
        && maxBucket(k.max) == maxBucket(cur.maxPhantom);
  }

  /** Outcome of comparing one fresh read against the stored Known state. */
  public static final class Obs {
    public final boolean first;
    public final boolean changed;
    public final Entry entry;
    public final Drift drift;

    Obs(boolean first, boolean changed, Entry entry, Drift drift) {
      this.first = first;
      this.changed = changed;
      this.entry = entry;
      this.drift = drift;
    }

    static Obs nothing() {
      return new Obs(false, false, null, null);
    }
  }

  /**
   * Compares a fresh read with the last known state.
   *
   * <ul>
   *   <li>{@code known} null (first read ever) → {@code first = true};
   *   <li>same state → nothing;
   *   <li>different → a {@link #KIND_DETECTED} entry (nowMs, known → cur) and a {@link Drift}
   *       carrying the time the old state was confirmed/set, the detection time, whether the boot
   *       counter changed since then, and the method that had produced the old state.
   * </ul>
   */
  public static Obs observe(Known known, PhantomProcess.State cur, int curBoot, long nowMs) {
    if (cur == null) return Obs.nothing();
    if (known == null) return new Obs(true, false, null, null);
    if (sameState(known, cur)) return Obs.nothing();
    long now = clampTime(nowMs);
    Entry e =
        new Entry(
            now,
            KIND_DETECTED,
            known.verdict,
            validVerdict(cur.verdict) ? cur.verdict : PhantomProcess.VERDICT_UNKNOWN,
            known.monitor,
            validMonitor(cur.monitor) ? cur.monitor : PhantomProcess.MONITOR_UNSET,
            known.max,
            clampMax(cur.maxPhantom),
            known.sync,
            validSync(cur.sync) ? cur.sync : PhantomProcess.SYNC_UNKNOWN);
    boolean afterReboot = known.boot >= 0 && curBoot >= 0 && known.boot != curBoot;
    Drift d =
        new Drift(
            known.atMs,
            now,
            afterReboot,
            known.verdict,
            e.toVerdict,
            known.monitor,
            e.toMonitor,
            known.source,
            validSource(cur.source) ? cur.source : PhantomProcess.SOURCE_NONE,
            known.sync,
            e.toSync,
            known.max,
            e.toMax,
            known.method);
    return new Obs(false, true, e, d);
  }

  // ---------------------------------------------------------------- Drift (alert banner)

  /** A detected difference between the last known state and the current one. */
  public static final class Drift {
    /** When the old (known) state was confirmed or set. */
    public final long knownAtMs;
    /** When the change was detected. */
    public final long detectedAtMs;
    /** True when the boot counter differs from the one stored with the old state. */
    public final boolean afterReboot;
    public final int fromVerdict;
    public final int toVerdict;
    public final int fromMonitor;
    public final int toMonitor;
    public final int fromSource;
    public final int toSource;
    public final int fromSync;
    public final int toSync;
    public final long fromMax;
    public final long toMax;
    /** Method that had produced the old state ({@link #KIND_NONE} when unknown). */
    public final int fromMethod;

    Drift(
        long knownAtMs,
        long detectedAtMs,
        boolean afterReboot,
        int fromVerdict,
        int toVerdict,
        int fromMonitor,
        int toMonitor,
        int fromSource,
        int toSource,
        int fromSync,
        int toSync,
        long fromMax,
        long toMax,
        int fromMethod) {
      this.knownAtMs = knownAtMs;
      this.detectedAtMs = detectedAtMs;
      this.afterReboot = afterReboot;
      this.fromVerdict = fromVerdict;
      this.toVerdict = toVerdict;
      this.fromMonitor = fromMonitor;
      this.toMonitor = toMonitor;
      this.fromSource = fromSource;
      this.toSource = toSource;
      this.fromSync = fromSync;
      this.toSync = toSync;
      this.fromMax = fromMax;
      this.toMax = toMax;
      this.fromMethod = fromMethod;
    }

    String encode() {
      return knownAtMs
          + "|" + detectedAtMs
          + "|" + (afterReboot ? 1 : 0)
          + "|" + fromVerdict
          + "|" + toVerdict
          + "|" + fromMonitor
          + "|" + toMonitor
          + "|" + fromSource
          + "|" + toSource
          + "|" + fromSync
          + "|" + toSync
          + "|" + fromMax
          + "|" + toMax
          + "|" + fromMethod;
    }

    /** True when {@code s} is (again) the state the user had before the change. */
    public boolean matchesFrom(PhantomProcess.State s) {
      if (s == null) return false;
      return s.verdict == fromVerdict
          && s.monitor == fromMonitor
          && s.source == fromSource
          && maxBucket(s.maxPhantom) == maxBucket(fromMax);
    }
  }

  /** Decodes a stored Drift; null when absent or corrupt. */
  public static Drift decodeDrift(String encoded) {
    if (encoded == null || encoded.isEmpty() || encoded.length() > 240) return null;
    String[] p = encoded.trim().split("\\|", -1);
    if (p.length != 14) return null;
    try {
      long knownAt = Long.parseLong(p[0]);
      long detectedAt = Long.parseLong(p[1]);
      int reboot = Integer.parseInt(p[2]);
      int fv = Integer.parseInt(p[3]);
      int tv = Integer.parseInt(p[4]);
      int fm = Integer.parseInt(p[5]);
      int tm = Integer.parseInt(p[6]);
      int fsrc = Integer.parseInt(p[7]);
      int tsrc = Integer.parseInt(p[8]);
      int fs = Integer.parseInt(p[9]);
      int ts = Integer.parseInt(p[10]);
      long fmax = Long.parseLong(p[11]);
      long tmax = Long.parseLong(p[12]);
      int fmethod = Integer.parseInt(p[13]);
      if (knownAt < 0 || knownAt > MAX_AT_MS || detectedAt < 0 || detectedAt > MAX_AT_MS) return null;
      if (reboot != 0 && reboot != 1) return null;
      if (!validVerdict(fv) || !validVerdict(tv)) return null;
      if (!validMonitor(fm) || !validMonitor(tm)) return null;
      if (!validSource(fsrc) || !validSource(tsrc)) return null;
      if (!validSync(fs) || !validSync(ts)) return null;
      if (!validMax(fmax) || !validMax(tmax)) return null;
      if (fmethod != KIND_NONE && !validKind(fmethod)) fmethod = KIND_NONE;
      return new Drift(
          knownAt,
          detectedAt,
          reboot == 1,
          fv,
          tv,
          fm,
          tm,
          fsrc,
          tsrc,
          fs,
          ts,
          fmax,
          tmax,
          fmethod);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /** One entry for an observed drift (method {@link #KIND_DETECTED}). */
  public static Entry driftEntry(Drift d) {
    if (d == null) return null;
    return new Entry(
        d.detectedAtMs,
        KIND_DETECTED,
        d.fromVerdict,
        d.toVerdict,
        d.fromMonitor,
        d.toMonitor,
        d.fromMax,
        d.toMax,
        d.fromSync,
        d.toSync);
  }

  // ---------------------------------------------------------------- guidance (pure)

  /** What kind of transition a drift is. */
  public static int transition(Drift d) {
    if (d == null) return TRANSITION_OTHER;
    if (d.fromVerdict == PhantomProcess.VERDICT_RESTRICTED
        && d.toVerdict == PhantomProcess.VERDICT_LIFTED) return TRANSITION_LIFTED;
    if (d.fromVerdict == PhantomProcess.VERDICT_LIFTED
        && d.toVerdict == PhantomProcess.VERDICT_RESTRICTED) return TRANSITION_REVERTED;
    if (d.fromVerdict == PhantomProcess.VERDICT_LIFTED
        && d.toVerdict == PhantomProcess.VERDICT_LIFTED) {
      if (d.fromMonitor == 0 && d.toMonitor == 1) return TRANSITION_MONITOR_ON;
      if (d.fromMonitor == 1 && d.toMonitor == 0) return TRANSITION_MONITOR_OFF;
    }
    return TRANSITION_OTHER;
  }

  /** Lang key of the one-line warning badge. */
  public static String badgeKey(Drift d) {
    switch (transition(d)) {
      case TRANSITION_REVERTED:
        return "drift_badge_reverted";
      case TRANSITION_LIFTED:
        return "drift_badge_lifted";
      case TRANSITION_MONITOR_ON:
        return "drift_badge_monitor_on";
      case TRANSITION_MONITOR_OFF:
        return "drift_badge_monitor_off";
      default:
        return "drift_badge_changed";
    }
  }

  /** Lang key of the one-line reason ("after a reboot" / "switched outside PadGuard" …). */
  public static String reasonKey(Drift d) {
    if (d == null) return "drift_reason_other";
    if (d.afterReboot) return "drift_reason_reboot";
    if (d.fromMonitor == 0 && d.toMonitor == 1) return "drift_reason_switched_on";
    if (d.fromMonitor == 1 && d.toMonitor == 0) return "drift_reason_switched_off";
    return "drift_reason_other";
  }

  /**
   * True when the previous (known) state was produced through su / DeviceConfig, so the restore
   * guidance must mention {@code max_phantom_processes} as well as the monitor switch — even
   * after a reboot dropped the cached su grant.
   */
  public static boolean rootStyle(Drift d) {
    if (d == null) return false;
    return d.fromMethod == KIND_ROOT
        || d.fromSource == PhantomProcess.SOURCE_BOTH
        || d.fromSource == PhantomProcess.SOURCE_DEVICE_CONFIG;
  }

  /**
   * Lang key of the mode note under the banner. It is accurate for what PadGuard can actually do
   * right now: ADB-only mode writes the monitor switch only (dumpsys max may stay 32), su mode
   * writes both, and without either permission the user gets the PC command instead.
   */
  public static String noteKey(Drift d, boolean adbOk, boolean rootOk) {
    if (adbOk && rootOk) return "drift_note_both";
    if (adbOk) {
      // A state that su / DeviceConfig had produced is restored with both lines (the raised
      // max_phantom_processes has to be reset too), so point at the su-style guidance even when
      // ADB is available. An ADB-made state needs the monitor switch only.
      return rootStyle(d) ? "drift_note_root_lost" : "drift_note_adb";
    }
    if (rootOk) return "drift_note_root";
    if (rootStyle(d)) return "drift_note_root_lost";
    return "drift_note_none";
  }

  /** +1 = lift again, -1 = limit again, 0 = the old verdict was unknown (nothing to re-apply). */
  public static int reapplyLift(Drift d) {
    if (d == null) return 0;
    if (d.fromVerdict == PhantomProcess.VERDICT_LIFTED) return 1;
    if (d.fromVerdict == PhantomProcess.VERDICT_RESTRICTED) return -1;
    return 0;
  }

  /**
   * True when the restore command has to include the DeviceConfig line too: when su is available
   * now (su mode keeps both values in step), or when the last known state came from su /
   * DeviceConfig and both values have to be put back the way they were.
   */
  public static boolean reapplyNeedsDeviceConfig(Drift d, boolean rootOk) {
    return rootOk || rootStyle(d);
  }

  /**
   * One copyable PC ADB block that restores the old state: the settings line always, plus the
   * DeviceConfig line when {@link #reapplyNeedsDeviceConfig} says so (ADB-only lift changes the
   * monitor switch only, matching the Guard card's ADB-mode note). Returns "" when there is no
   * verdict to restore. Neither line contains a pipe, so the block is the same for CMD,
   * PowerShell and POSIX shells.
   */
  public static String reapplyCommand(Drift d, boolean rootOk) {
    int target = reapplyLift(d);
    if (target == 0) return "";
    boolean lift = target == 1;
    String settings = PhantomProcess.adbToggleCommand(lift);
    if (!reapplyNeedsDeviceConfig(d, rootOk)) return settings;
    return settings + "\n" + PhantomProcess.adbDeviceConfigCommand(lift);
  }

  /** Lang key of the method label of a history entry. */
  public static String kindLabelKey(int kind) {
    switch (kind) {
      case KIND_ADB:
        return "hist_kind_adb";
      case KIND_ROOT:
        return "hist_kind_root";
      case KIND_TILE:
        return "hist_kind_tile";
      case KIND_SYNC:
        return "hist_kind_sync";
      default:
        return "hist_kind_detected";
    }
  }

  /** Lang label of a state verdict ({@code 제한 해제됨} / {@code 제한 켜짐} / {@code 확인 필요}). */
  public static String verdictLabel(int verdict) {
    return Lang.t(PhantomProcess.stateLabelKey(verdict));
  }

  private static String monitorText(int monitor) {
    if (monitor == 0) return "0";
    if (monitor == 1) return "1";
    return "?";
  }

  /**
   * One-line before → after text of an entry for the history card:
   *
   * <ul>
   *   <li>sync change → the two sync-mode labels ({@code 켜짐 (기본 · none) → 영구 고정 (persistent)});
   *   <li>same verdict but different monitor switch → verdict plus the switch values
   *       ({@code 제한 해제됨 → 제한 해제됨 (감시 0 → 1)});
   *   <li>otherwise → {@code 제한 해제됨 → 제한 켜짐}.
   * </ul>
   */
  public static String describeEntry(Entry e) {
    if (e == null) return "";
    if (e.kind == KIND_SYNC) {
      return Lang.f(
          "hist_state_arrow",
          Lang.t(PhantomProcess.syncLabelKey(e.fromSync)),
          Lang.t(PhantomProcess.syncLabelKey(e.toSync)));
    }
    if (e.fromVerdict == e.toVerdict && e.fromMonitor != e.toMonitor) {
      return Lang.f(
          "hist_monitor_arrow",
          verdictLabel(e.fromVerdict),
          verdictLabel(e.toVerdict),
          monitorText(e.fromMonitor),
          monitorText(e.toMonitor));
    }
    return Lang.f("hist_state_arrow", verdictLabel(e.fromVerdict), verdictLabel(e.toVerdict));
  }

  // ---------------------------------------------------------------- validation helpers

  private static boolean validKind(int kind) {
    return kind >= KIND_ADB && kind <= KIND_DETECTED;
  }

  private static boolean validVerdict(int v) {
    return v == PhantomProcess.VERDICT_UNKNOWN
        || v == PhantomProcess.VERDICT_LIFTED
        || v == PhantomProcess.VERDICT_RESTRICTED;
  }

  private static boolean validMonitor(int m) {
    return m == PhantomProcess.MONITOR_UNSET || m == 0 || m == 1;
  }

  private static boolean validMax(long max) {
    return max >= -1 && max <= (long) PhantomProcess.UNLIMITED_MAX;
  }

  private static boolean validSync(int sync) {
    return sync == PhantomProcess.SYNC_UNKNOWN
        || sync == PhantomProcess.SYNC_NONE
        || sync == PhantomProcess.SYNC_UNTIL_REBOOT
        || sync == PhantomProcess.SYNC_PERSISTENT
        || sync == PhantomProcess.SYNC_LEGACY_ON;
  }

  private static boolean validSource(int s) {
    return s == PhantomProcess.SOURCE_NONE
        || s == PhantomProcess.SOURCE_SETTINGS
        || s == PhantomProcess.SOURCE_DEVICE_CONFIG
        || s == PhantomProcess.SOURCE_BOTH;
  }

  private static long clampTime(long ms) {
    return Math.min(MAX_AT_MS, Math.max(0L, ms));
  }

  private static long clampMax(long max) {
    if (max < 0) return -1;
    return Math.min(max, (long) PhantomProcess.UNLIMITED_MAX);
  }
}
