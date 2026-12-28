// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.4 pure-Java per-app composite protection score (DontKillMyApp / Shizuku+
// style). No Android imports, so the weights, the honest "unknown is never green" rule and the
// one-line badge / factor line are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.List;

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
}
