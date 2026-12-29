// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.4 pure-Java per-app composite protection score (DontKillMyApp / Shizuku+
// style). No Android imports, so the weights, the honest "unknown is never green" rule and the
// one-line badge / factor line are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * One protected app's score out of 100 from the four readings PadGuard can honestly see:
 *
 * <ol>
 *   <li><b>Battery optimization exemption</b> — {@link #WEIGHT_BATTERY} points when exempt;
 *   <li><b>Background app-op</b> ({@code RUN_ANY_IN_BACKGROUND}) — {@link #WEIGHT_APP_OP} points
 *       when {@code allow} / {@code default};
 *   <li><b>App Standby bucket</b> — {@link #WEIGHT_BUCKET} points for an exempted / active /
 *       working-set / frequent bucket;
 *   <li><b>Alert</b> — {@link #WEIGHT_ALERT} points when notifications are allowed and, when the
 *       user has recorded an alert result ({@link AlertCompare}), that latest result is 도착
 *       (a recorded 지연 scores {@link #DELAYED_ALERT_POINTS}, 미도착 scores 0; a blocked
 *       notification permission always scores 0).
 * </ol>
 *
 * <p><b>Unknown is never green</b>: a reading Android could not return (unknown app-op, unknown
 * bucket, unreadable notification state) scores 0 and shows as {@code ?}, never as a pass. The
 * score can therefore only reach 100 when all four readings are real passes. The score is an
 * at-a-glance guide for the user's own device — it never turns a setting on, and an unmeasured
 * alert result is not counted as arrived.
 */
public final class ProtectionScore {
  private ProtectionScore() {}

  public static final int WEIGHT_BATTERY = 25;
  public static final int WEIGHT_APP_OP = 25;
  public static final int WEIGHT_BUCKET = 25;
  public static final int WEIGHT_ALERT = 25;
  public static final int MAX_SCORE =
      WEIGHT_BATTERY + WEIGHT_APP_OP + WEIGHT_BUCKET + WEIGHT_ALERT;
  /** A recorded "지연" alert keeps partial credit (about half of the alert weight). */
  public static final int DELAYED_ALERT_POINTS = 12;
  /**
   * v0.2.4: lowest score that can read 정상 (OK) — 3 of the 4 factors fully passed. Android's
   * public API cannot read another app's App Standby bucket (only the calling app's own), so
   * that factor stays honestly unknown ({@code ?}, 0 points) for other apps; a fully protected
   * app still reaches 75 and green, while the factor line keeps showing {@code ? 대기 버킷}.
   */
  public static final int OK_SCORE = 75;

  /** One evaluated score with its four factor results (each factor has ok / known). */
  public static final class Score {
    public final int score;
    public final boolean batteryOk;
    public final boolean appOpOk;
    public final boolean bucketOk;
    public final boolean alertOk;
    public final boolean batteryKnown;
    public final boolean appOpKnown;
    public final boolean bucketKnown;
    public final boolean alertKnown;
    public final Readiness.Level level;

    Score(
        int score,
        boolean batteryOk,
        boolean appOpOk,
        boolean bucketOk,
        boolean alertOk,
        boolean batteryKnown,
        boolean appOpKnown,
        boolean bucketKnown,
        boolean alertKnown,
        Readiness.Level level) {
      this.score = Math.min(MAX_SCORE, Math.max(0, score));
      this.batteryOk = batteryOk;
      this.appOpOk = appOpOk;
      this.bucketOk = bucketOk;
      this.alertOk = alertOk;
      this.batteryKnown = batteryKnown;
      this.appOpKnown = appOpKnown;
      this.bucketKnown = bucketKnown;
      this.alertKnown = alertKnown;
      this.level = level;
    }

    /** True when all four readings are real passes (100 points). */
    public boolean perfect() {
      return batteryOk && appOpOk && bucketOk && alertOk;
    }

    /** Number of factors that are a real pass (0..4). */
    public int okCount() {
      int n = 0;
      if (batteryOk) n++;
      if (appOpOk) n++;
      if (bucketOk) n++;
      if (alertOk) n++;
      return n;
    }

    /** Number of factors with a real reading (a pass or a definite fail), 0..4. */
    public int knownCount() {
      int n = 0;
      if (batteryKnown) n++;
      if (appOpKnown) n++;
      if (bucketKnown) n++;
      if (alertKnown) n++;
      return n;
    }

    @Override
    public boolean equals(Object other) {
      if (!(other instanceof Score)) return false;
      Score s = (Score) other;
      return score == s.score
          && batteryOk == s.batteryOk
          && appOpOk == s.appOpOk
          && bucketOk == s.bucketOk
          && alertOk == s.alertOk
          && batteryKnown == s.batteryKnown
          && appOpKnown == s.appOpKnown
          && bucketKnown == s.bucketKnown
          && alertKnown == s.alertKnown
          && level == s.level;
    }

    @Override
    public int hashCode() {
      int h = score;
      h = 31 * h + (batteryOk ? 1 : 0);
      h = 31 * h + (appOpOk ? 1 : 0);
      h = 31 * h + (bucketOk ? 1 : 0);
      h = 31 * h + (alertOk ? 1 : 0);
      h = 31 * h + (batteryKnown ? 1 : 0);
      h = 31 * h + (appOpKnown ? 1 : 0);
      h = 31 * h + (bucketKnown ? 1 : 0);
      h = 31 * h + (alertKnown ? 1 : 0);
      h = 31 * h + (level == null ? 0 : level.ordinal());
      return h;
    }
  }

  /**
   * Evaluates one app's score from its live readings and its latest recorded alert result
   * ({@code latestAlert} may be null / unmeasured — an unmeasured alert result is NOT counted as
   * arrived).
   */
  public static Score evaluate(
      boolean batteryExempt,
      int appOp,
      int standbyBucket,
      int notifState,
      AlertCompare.Record latestAlert) {
    boolean batteryOk = batteryExempt;
    boolean appOpKnown = ServiceDoctor.appOpKnown(appOp);
    boolean appOpOk = appOpKnown && ServiceDoctor.appOpGood(appOp);
    boolean bucketKnown = ServiceDoctor.knownBucket(standbyBucket);
    boolean bucketOk = bucketKnown && ServiceDoctor.bucketGood(standbyBucket);

    boolean notifBlocked = notifState == TrackerApps.NOTIF_BLOCKED;
    boolean notifAllowed = notifState == TrackerApps.NOTIF_ALLOWED;
    boolean notifKnown = notifBlocked || notifAllowed;
    boolean measured = latestAlert != null && latestAlert.measured();

    boolean alertOk;
    boolean alertKnown;
    int alertPoints;
    if (notifBlocked) {
      // A blocked notification permission is a definite fail whatever the old measurement said.
      alertOk = false;
      alertKnown = true;
      alertPoints = 0;
    } else if (measured) {
      alertKnown = true;
      if (latestAlert.state == AlertCompare.STATE_ARRIVED) {
        alertOk = true;
        alertPoints = WEIGHT_ALERT;
      } else if (latestAlert.state == AlertCompare.STATE_DELAYED) {
        alertOk = false;
        alertPoints = DELAYED_ALERT_POINTS;
      } else {
        alertOk = false;
        alertPoints = 0;
      }
    } else if (notifKnown) {
      alertKnown = true;
      alertOk = notifAllowed;
      alertPoints = notifAllowed ? WEIGHT_ALERT : 0;
    } else {
      alertKnown = false;
      alertOk = false;
      alertPoints = 0;
    }

    int score =
        (batteryOk ? WEIGHT_BATTERY : 0)
            + (appOpOk ? WEIGHT_APP_OP : 0)
            + (bucketOk ? WEIGHT_BUCKET : 0)
            + alertPoints;
    boolean anyKnownFail =
        !batteryOk
            || (appOpKnown && !appOpOk)
            || (bucketKnown && !bucketOk)
            || (alertKnown && !alertOk);
    Readiness.Level level;
    if (!anyKnownFail && batteryOk && alertOk && score >= OK_SCORE) {
      // Every readable factor passed and both always-readable essentials (battery, alert) pass.
      // An unreadable bucket / app-op stays a visible ? and costs its 25 points; it is never
      // counted as a pass.
      level = Readiness.Level.OK;
    } else if (anyKnownFail) {
      level = score <= WEIGHT_BATTERY ? Readiness.Level.FAIL : Readiness.Level.WARN;
    } else {
      // Nothing failed for sure, but an essential reading is unknown (e.g. alerts unreadable).
      level = Readiness.Level.INFO;
    }
    return new Score(
        score,
        batteryOk,
        appOpOk,
        bucketOk,
        alertOk,
        true,
        appOpKnown,
        bucketKnown,
        alertKnown,
        level);
  }

  /** Average score over the given scores (0 when none). */
  public static int average(List<Score> scores) {
    if (scores == null) return 0;
    int sum = 0;
    int n = 0;
    for (Score s : scores) {
      if (s == null) continue;
      sum += s.score;
      n++;
    }
    return n == 0 ? 0 : Math.round(sum / (float) n);
  }

  /** One-line badge text: "보호 75점". */
  public static String badge(Score s) {
    return Lang.f("protect_score_badge", s == null ? 0 : s.score);
  }

  /** Glyph for one factor: ✓ pass, ✕ known fail, ? unreadable. */
  public static String factorGlyph(boolean ok, boolean known) {
    if (ok) return "✓";
    return known ? "✕" : "?";
  }

  /** One-line factor breakdown: "✓ 배터리 · ✕ 백그라운드 · ? 대기 버킷 · ✓ 알림". */
  public static String factorLine(Score s) {
    if (s == null) return "";
    StringBuilder sb = new StringBuilder();
    appendFactor(sb, s.batteryOk, s.batteryKnown, "protect_factor_battery");
    appendFactor(sb, s.appOpOk, s.appOpKnown, "protect_factor_appop");
    appendFactor(sb, s.bucketOk, s.bucketKnown, "protect_factor_bucket");
    appendFactor(sb, s.alertOk, s.alertKnown, "protect_factor_alert");
    return sb.toString();
  }

  private static void appendFactor(
      StringBuilder sb, boolean ok, boolean known, String labelKey) {
    if (sb.length() > 0) sb.append(" · ");
    sb.append(factorGlyph(ok, known)).append(' ').append(Lang.t(labelKey));
  }

  // ------------------------------------- v0.2.6 sort · filter · factor action plan

  /** v0.2.6: "75점 미만만" filter threshold — the same lowest OK score ({@link #OK_SCORE}). */
  public static final int LOW_SCORE_THRESHOLD = OK_SCORE;

  /** True when a real score is below the OK threshold (0..74); a missing/null score is not low. */
  public static boolean isLowScore(Integer score) {
    return score != null && score >= 0 && score < LOW_SCORE_THRESHOLD;
  }

  /** True when this app's score is below the OK threshold (75). */
  public static boolean belowOk(Score s) {
    return s != null && isLowScore(s.score);
  }

  /** Number of apps among {@code pkgs} whose score is below 75 (missing scores don't count). */
  public static int countBelowOk(List<String> pkgs, Map<String, Integer> scores) {
    if (pkgs == null || scores == null) return 0;
    int n = 0;
    java.util.HashSet<String> seen = new java.util.HashSet<>();
    for (String p : pkgs) {
      if (p == null || !seen.add(p)) continue;
      if (isLowScore(scores.get(p))) n++;
    }
    return n;
  }

  /**
   * v0.2.6: "점수 낮은 순" display order — ascending score, with apps whose score could not be
   * read (null/absent, e.g. not installed) after every scored app. Ties break by display label
   * (case-insensitive), then package name, so the drawn order is deterministic. The saved list
   * order is never changed. Null entries are skipped.
   */
  public static List<String> lowScoreFirst(
      List<String> pkgs, Map<String, Integer> scores, Map<String, String> labels) {
    List<String> out = new ArrayList<>();
    if (pkgs == null) return out;
    for (String p : pkgs) {
      if (p != null) out.add(p);
    }
    Collections.sort(
        out,
        (a, b) -> {
          Integer sa = scores == null ? null : scores.get(a);
          Integer sb = scores == null ? null : scores.get(b);
          boolean ka = sa != null && sa >= 0;
          boolean kb = sb != null && sb >= 0;
          if (ka != kb) return ka ? -1 : 1;
          if (ka) {
            int c = Integer.compare(sa, sb);
            if (c != 0) return c;
          }
          String la = labelOrPkg(a, labels);
          String lb = labelOrPkg(b, labels);
          int c = String.CASE_INSENSITIVE_ORDER.compare(la, lb);
          if (c != 0) return c;
          c = la.compareTo(lb);
          if (c != 0) return c;
          return a.compareTo(b);
        });
    return out;
  }

  private static String labelOrPkg(String pkg, Map<String, String> labels) {
    String l = labels == null ? null : labels.get(pkg);
    if (l == null) return pkg;
    String t = l.trim();
    return t.isEmpty() ? pkg : t;
  }

  /**
   * v0.2.6: "75점 미만만" filter — when {@code onlyLow} is true only rows with a real score below
   * 75 stay; a row without a score (uninstalled app) or at 75+ is hidden. Null entries are skipped.
   */
  public static List<String> filterLowScore(
      List<String> ordered, Map<String, Integer> scores, boolean onlyLow) {
    List<String> out = new ArrayList<>();
    if (ordered == null) return out;
    for (String p : ordered) {
      if (p == null) continue;
      if (!onlyLow || isLowScore(scores == null ? null : scores.get(p))) out.add(p);
    }
    return out;
  }

  /** Action kinds of {@link Factor#actions}. */
  public static final String ACTION_JUMP_BATTERY = "jump_battery";

  public static final String ACTION_JUMP_NOTIF = "jump_notif";
  public static final String ACTION_COPY = "copy";

  /** One button of a factor row in the score action dialog. */
  public static final class FactorAction {
    public final String kind;
    public final String labelKey;
    /** Copy-only command for {@link #ACTION_COPY}; "" for a jump action or invalid package. */
    public final String command;

    FactorAction(String kind, String labelKey, String command) {
      this.kind = kind;
      this.labelKey = labelKey;
      this.command = command == null ? "" : command;
    }
  }

  /** One factor of the score with its state and the next steps toward fixing / reading it. */
  public static final class Factor {
    /** Lang key of the factor name ({@code protect_factor_*}). */
    public final String key;
    public final boolean ok;
    public final boolean known;
    /** Lang key of the state line ({@code protect_state_ok / _fail / _unknown}). */
    public final String stateKey;
    public final List<FactorAction> actions;

    Factor(String key, boolean ok, boolean known, List<FactorAction> actions) {
      this.key = key;
      this.ok = ok;
      this.known = known;
      this.stateKey = ok ? "protect_state_ok" : (known ? "protect_state_fail" : "protect_state_unknown");
      this.actions = Collections.unmodifiableList(actions);
    }

    public String glyph() {
      return factorGlyph(ok, known);
    }
  }

  /**
   * v0.2.6: the per-factor action plan behind the score badge dialog — battery, background
   * app-op, standby bucket and alert, in that order, each with an honest state glyph (✓ / ✕ / ?)
   * and the next step: opening the battery / notification settings screen, or copying the
   * read-only / allow ADB line for the factor Android does not let PadGuard change. Every command
   * is built by {@link AdbDoctor} / {@link BatteryWhitelist} from the validated package name, so
   * an invalid package yields no command; PadGuard never runs any of them.
   */
  public static List<Factor> actionPlan(Score s, String pkg) {
    List<Factor> out = new ArrayList<>();
    if (s == null) return out;
    boolean validPkg = TrackerApps.isValidPackage(pkg);

    List<FactorAction> battery = new ArrayList<>();
    if (!s.batteryOk) {
      battery.add(new FactorAction(ACTION_JUMP_BATTERY, "protect_action_battery", ""));
    }
    out.add(new Factor("protect_factor_battery", s.batteryOk, s.batteryKnown, battery));

    List<FactorAction> appOp = new ArrayList<>();
    if (!s.appOpOk) {
      if (!s.appOpKnown) {
        appOp.add(
            new FactorAction(
                ACTION_COPY,
                "protect_action_read",
                validPkg ? AdbDoctor.appOpRead(pkg) : ""));
      }
      appOp.add(
          new FactorAction(
              ACTION_COPY,
              "protect_action_allow",
              validPkg ? BatteryWhitelist.appOpAllowLine(pkg) : ""));
    }
    out.add(new Factor("protect_factor_appop", s.appOpOk, s.appOpKnown, appOp));

    List<FactorAction> bucket = new ArrayList<>();
    if (!s.bucketOk) {
      bucket.add(
          new FactorAction(
              ACTION_COPY,
              "protect_action_read",
              validPkg ? AdbDoctor.appStandbyRead(pkg) : ""));
      bucket.add(
          new FactorAction(
              ACTION_COPY,
              "protect_action_bucket",
              validPkg ? BatteryWhitelist.standbyBucketActiveLine(pkg) : ""));
    }
    out.add(new Factor("protect_factor_bucket", s.bucketOk, s.bucketKnown, bucket));

    List<FactorAction> alert = new ArrayList<>();
    if (!s.alertOk) {
      alert.add(new FactorAction(ACTION_JUMP_NOTIF, "protect_action_notif", ""));
    }
    out.add(new Factor("protect_factor_alert", s.alertOk, s.alertKnown, alert));
    return out;
  }
}
