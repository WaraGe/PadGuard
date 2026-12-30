// SPDX-License-Identifier: GPL-3.0-only
// PadGuard v0.3.7 → v0.3.8 — in-app update download progress formatting, the horizontal bar
// state, the cancel-outcome model, the monotonic elapsed ms and the TalkBack announcement
// bucket (pure Java, no Android imports). PadCTS v1.3.15 · PadFont v1.3.13 parity.
package dev.warage.padguard;

/**
 * Formats the update download progress the SETTINGS UPDATE card shows while the APK streams in.
 *
 * <ul>
 *   <li>{@link #format(long, long)} — when the response declared a {@code Content-Length}:
 *       {@code "45% · 621 KB / 1.39 MB"} (decimal KB/MB/GB/TB only — no binary units);</li>
 *   <li>{@link #size(long)} — the compact decimal size used for a response without
 *       {@code Content-Length}: bytes only, never an invented percentage;</li>
 *   <li>{@link #isDeterminate(long)} — false when the total is unknown (0 or negative).</li>
 * </ul>
 *
 * <p>v0.3.6 (PadCTS v1.3.13 · NextStop v0.1.31 · PayCal cross-patch parity): the percentage is
 * computed from the bytes already written to the {@code .part} and the declared Content-Length,
 * clamped to 0..100 and overflow-safe for very large byte counts. The screen never shows a
 * fraction larger than the whole (the received amount is clamped to the total) and every size
 * is decimal ({@code 1 KB = 1,000 B}, {@code 1 MB = 1,000,000 B}).
 */
public final class UpdateProgress {
  private UpdateProgress() {}

  /** Decimal unit thresholds — 1 KB = 1,000 B, 1 MB = 1,000,000 B (never 1,024-based units). */
  private static final long KB = 1_000L;
  private static final long MB = 1_000_000L;

  /** True when the total size is known (a positive Content-Length) and a real percentage exists. */
  public static boolean isDeterminate(long total) {
    return total > 0L;
  }

  /**
   * Percentage 0..100 of {@code done} out of {@code total}; -1 when the total is unknown (0 or
   * negative). A received amount past the total clamps to 100, a negative one to 0. Large values
   * use a floating-point ratio so {@code done * 100} can never overflow into a negative result.
   */
  public static int percent(long done, long total) {
    if (total <= 0L) return -1;
    long d = Math.max(0L, done);
    if (d >= total) return 100;
    long p =
        d <= Long.MAX_VALUE / 100L
            ? (d * 100L) / total
            : (long) ((double) d * 100.0 / (double) total);
    return (int) Math.max(0L, Math.min(99L, p));
  }

  /**
   * Compact decimal size: {@code 999 B}, {@code 621 KB}, {@code 1.39 MB}, {@code 1.50 GB},
   * {@code 2.00 TB}. KB is a whole number; MB and above keep two decimals through {@link
   * AppUpdater#formatBytes(long)}. A negative count (unknown) returns "".
   */
  public static String size(long bytes) {
    if (bytes < 0L) return "";
    if (bytes < KB) return bytes + " B";
    if (bytes < MB) {
      long kb = Math.round(bytes / 1000.0);
      // 999,500..999,999 B would print "1000 KB" — hand it to formatBytes, which keeps a decimal
      // KB value below 1 MB (999.60 KB) and promotes to "1.00 MB" from 999,995 B.
      if (kb < 1000L) return kb + " KB";
    }
    return AppUpdater.formatBytes(bytes);
  }

  /**
   * Progress text with a known total: {@code "45% · 621 KB / 1.39 MB"}. Returns "" when the total
   * is unknown — callers show {@link #size(long)} (bytes only) instead. The received amount is
   * clamped to the total so the text never shows more than the whole file.
   */
  public static String format(long done, long total) {
    if (!isDeterminate(total)) return "";
    long shown = Math.max(0L, Math.min(done, total));
    return percent(done, total) + "% \u00b7 " + size(shown) + " / " + size(total);
  }

  /** Whole total is already received (and a 100% update must always reach the screen). */
  public static boolean isFinal(long done, long total) {
    return total > 0L && done >= total;
  }

  // ---- v0.3.10: remaining time from the average speed (PayCal v0.6.2 · PadCTS v1.3.18 parity)

  /** v0.3.10: the average-speed estimate needs at least this long before it is shown. */
  public static final long ETA_MIN_ELAPSED_MS = 1_000L;
  /** v0.3.10: an estimate above one hour is omitted rather than shown as a huge number. */
  public static final long ETA_MAX_SECONDS = 3_600L;

  /**
   * v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): seconds left at the average speed so far,
   * rounded up. Returns -1 (omit) when the total is unknown, nothing has been received yet, the
   * download is finished, the monotonic elapsed time is shorter than {@link
   * #ETA_MIN_ELAPSED_MS} (1 s) — a retry pause is not counted, the caller passes 0 while a retry
   * runs — or the estimate would exceed {@link #ETA_MAX_SECONDS} (1 hour). Uses a double ratio
   * so huge byte counts cannot overflow and rejects NaN / infinite results.
   */
  public static long etaSeconds(long done, long total, long elapsedMs) {
    if (total <= 0L || done <= 0L || done >= total) return -1L;
    if (elapsedMs < ETA_MIN_ELAPSED_MS) return -1L;
    long d = Math.min(done, total);
    double speed = (double) d / (double) elapsedMs; // bytes per ms
    if (!(speed > 0.0) || Double.isNaN(speed) || Double.isInfinite(speed)) return -1L;
    double remainMs = (double) (total - d) / speed;
    if (Double.isNaN(remainMs) || Double.isInfinite(remainMs) || remainMs <= 0.0) return -1L;
    double secs = Math.ceil(remainMs / 1000.0);
    if (secs > (double) ETA_MAX_SECONDS) return -1L;
    long out = (long) secs;
    return out <= 0L ? 1L : out;
  }

  /**
   * v0.3.10: localized remaining-time sentence — {@code 남은 시간 약 2초} (six languages) — or ""
   * when the estimate is omitted ({@link #etaSeconds(long, long, long)} returns -1).
   */
  public static String etaText(long done, long total, long elapsedMs) {
    long secs = etaSeconds(done, total, elapsedMs);
    if (secs <= 0L) return "";
    return Lang.f("update_download_eta", String.valueOf(secs));
  }

  /**
   * v0.3.10: the {@code update_download_progress} body: {@code 45% · 621 KB / 1.41 MB} with an
   * optional {@code  · 남은 시간 약 2초} when the total is known, the elapsed time is provided
   * (0 while a retry runs) and the estimate is within bounds. Without a total (chunked) the body
   * is the received decimal size only ({@link #size(long)}): {@code 0 B} · {@code 621 KB} ·
   * {@code 1.41 MB}.
   */
  public static String progressBody(long done, long total, long elapsedMs) {
    if (isDeterminate(total)) {
      String body = format(done, total);
      String eta = etaText(done, total, elapsedMs);
      return eta.isEmpty() ? body : body + " \u00b7 " + eta;
    }
    return size(Math.max(0L, done));
  }

  // ---- v0.3.11: remaining time from the recent window (3~5 s) rate — PadCTS v1.3.19 parity

  /** v0.3.11: the sliding window of recent progress samples used by {@link EtaWindow} (4 s). */
  public static final long ETA_WINDOW_MS = 4_000L;
  /** v0.3.11: most samples kept in the window (a sample arrives at most every 64 KB / 1 %). */
  public static final int ETA_WINDOW_MAX_SAMPLES = 32;

  /**
   * v0.3.11 (v0.3.10 next candidate 3): recent-window remaining time. The v0.3.10 estimate used
   * the average speed since the download started, so one stalled or bursty second at the start
   * distorted every later estimate. This window remembers the (elapsed ms, bytes) samples of the
   * last {@link #ETA_WINDOW_MS} (4 s, inside the 3~5 s target) and estimates from the bytes
   * received over that span: {@code rate = (doneNow - doneOld) / (elapsedNow - elapsedOld)}. The
   * span is always at least {@link #ETA_MIN_ELAPSED_MS} (1 s) — older samples are pulled in if
   * the samples inside the window are closer than 1 s — and an estimate above
   * {@link #ETA_MAX_SECONDS} (1 hour), a stall (no bytes over the span), an unknown total or a
   * finished download returns -1 (omit). Samples are synchronized: the download worker adds them
   * and the main thread reads the estimate. A negative or out-of-order sample is ignored and at
   * most {@link #ETA_WINDOW_MAX_SAMPLES} samples are kept.
   */
  public static final class EtaWindow {
    private final long[] elapsed = new long[ETA_WINDOW_MAX_SAMPLES];
    private final long[] done = new long[ETA_WINDOW_MAX_SAMPLES];
    private int count;

    /** Forgets every sample (new download, retry attempt, cancel). */
    public synchronized void reset() {
      count = 0;
    }

    /** Adds one progress sample; monotonic (elapsed not earlier, done not behind) or ignored. */
    public synchronized void add(long doneBytes, long elapsedMs) {
      if (doneBytes < 0L || elapsedMs < 0L) return;
      if (count > 0) {
        int last = count - 1;
        if (elapsedMs < elapsed[last] || doneBytes < done[last]) return;
        if (elapsedMs == elapsed[last] && doneBytes == done[last]) return;
      }
      if (count == ETA_WINDOW_MAX_SAMPLES) {
        System.arraycopy(elapsed, 1, elapsed, 0, count - 1);
        System.arraycopy(done, 1, done, 0, count - 1);
        count--;
      }
      elapsed[count] = elapsedMs;
      done[count] = doneBytes;
      count++;
    }

    /** Number of samples held right now (0..{@link #ETA_WINDOW_MAX_SAMPLES}). */
    public synchronized int size() {
      return count;
    }

    /**
     * Seconds left at the rate of the recent window, rounded up, or -1 to omit: no sample yet,
     * unknown or finished total, a span shorter than {@link #ETA_MIN_ELAPSED_MS}, no bytes over
     * the span (a stall — never an infinite estimate), or an estimate above
     * {@link #ETA_MAX_SECONDS}. A double ratio keeps huge byte counts overflow-safe. Time counts
     * up to the newest sample's own elapsed time; see {@link #etaSeconds(long, long)} for a
     * stalled transfer.
     */
    public synchronized long etaSeconds(long total) {
      return etaSeconds(total, count < 1 ? 0L : elapsed[count - 1]);
    }

    /**
     * v0.3.11: the same estimate with the attempt's current elapsed time ({@code nowElapsedMs}).
     * Time that passed without a new progress sample (a stall) counts against the rate, so the
     * estimate grows instead of staying frozen at the last sample's value; an earlier value than
     * the newest sample is ignored.
     */
    public synchronized long etaSeconds(long total, long nowElapsedMs) {
      if (count < 1 || total <= 0L) return -1L;
      int last = count - 1;
      long dNow = done[last];
      long eNow = Math.max(elapsed[last], nowElapsedMs);
      if (dNow <= 0L || dNow >= total) return -1L;
      int first = last;
      while (first > 0 && eNow - elapsed[first - 1] <= ETA_WINDOW_MS) first--;
      while (first > 0 && eNow - elapsed[first] < ETA_MIN_ELAPSED_MS) first--;
      long span = eNow - elapsed[first];
      long bytes = dNow - done[first];
      if (span < ETA_MIN_ELAPSED_MS || bytes <= 0L) return -1L;
      double rate = (double) bytes / (double) span; // bytes per ms
      if (!(rate > 0.0) || Double.isNaN(rate) || Double.isInfinite(rate)) return -1L;
      double remainMs = (double) (total - dNow) / rate;
      if (Double.isNaN(remainMs) || Double.isInfinite(remainMs) || remainMs <= 0.0) return -1L;
      double secs = Math.ceil(remainMs / 1000.0);
      if (secs > (double) ETA_MAX_SECONDS) return -1L;
      long out = (long) secs;
      return out <= 0L ? 1L : out;
    }

    /** Localized remaining-time sentence of the window ({@code 남은 시간 약 2초}) or "". */
    public synchronized String etaText(long total) {
      return etaText(total, count < 1 ? 0L : elapsed[count - 1]);
    }

    /** v0.3.11: localized sentence with the attempt's current elapsed time (stall-aware). */
    public synchronized String etaText(long total, long nowElapsedMs) {
      long secs = etaSeconds(total, nowElapsedMs);
      if (secs <= 0L) return "";
      return Lang.f("update_download_eta", String.valueOf(secs));
    }
  }

  /**
   * v0.3.11: the progress body using the recent-window estimate — {@code 45% · 630 KB / 1.39 MB
   * · 남은 시간 약 2초} while the total is known (the ETA omitted when the window has no estimate
   * yet), or the received decimal size alone for a chunked response.
   */
  public static String progressBody(long done, long total, EtaWindow window) {
    if (isDeterminate(total)) {
      String body = format(done, total);
      String eta = window == null ? "" : window.etaText(total);
      return eta.isEmpty() ? body : body + " \u00b7 " + eta;
    }
    return size(Math.max(0L, done));
  }

  /**
   * v0.3.11: the same body with the attempt's current elapsed time ({@code nowElapsedMs}) so a
   * stalled transfer shows an honest, growing estimate (or none once it would exceed an hour).
   */
  public static String progressBody(
      long done, long total, EtaWindow window, long nowElapsedMs) {
    if (isDeterminate(total)) {
      String body = format(done, total);
      String eta = window == null ? "" : window.etaText(total, nowElapsedMs);
      return eta.isEmpty() ? body : body + " \u00b7 " + eta;
    }
    return size(Math.max(0L, done));
  }

  // ---- v0.3.7: horizontal progress bar state (PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11)

  /** v0.3.7: bar state while the total is unknown — the bar flows indeterminately (no fake %). */
  public static final int BAR_INDETERMINATE = -1;
  /** v0.3.7: bar state when there is no active download or it is being cancelled (bar hidden). */
  public static final int BAR_HIDDEN = -2;

  /**
   * v0.3.7: state of the solid horizontal bar under the UPDATE card's progress row — {@code
   * 0..100} ({@link #percent(long, long)}) when a download is active and the response declared a
   * {@code Content-Length}, {@link #BAR_INDETERMINATE} (-1) while the total is unknown, and
   * {@link #BAR_HIDDEN} (-2) once there is no active download or the user asked to cancel — so the
   * bar disappears on cancel, completion and failure instead of staying at a stale percentage.
   */
  public static int barState(boolean active, boolean canceling, long done, long total) {
    if (!active || canceling) return BAR_HIDDEN;
    if (!isDeterminate(total)) return BAR_INDETERMINATE;
    return percent(done, total);
  }

  // ---- v0.3.8: cancel outcome, monotonic download elapsed ms + TalkBack announcement bucket
  // (PadCTS v1.3.15 · PadFont v1.3.13 parity)

  /** v0.3.8: the user did not ask to cancel this download. */
  public static final int CANCEL_NONE = 0;
  /** v0.3.8: a cancel request stopped the download (interrupted before verification). */
  public static final int CANCEL_DONE = 1;
  /** v0.3.8: a cancel request arrived after the worker had already verified the APK. */
  public static final int CANCEL_TOO_LATE = 2;

  /**
   * v0.3.8: what became of a [다운로드 취소] request when the worker finished. No request →
   * {@link #CANCEL_NONE}; a request whose result is {@code ok} → {@link #CANCEL_TOO_LATE} (the
   * worker had already verified the APK — the installer must not open behind the user's back);
   * otherwise interrupted → {@link #CANCEL_DONE}. A request followed by a failure for another
   * reason (e.g. out of space) is not counted as a user cancel.
   */
  public static int cancelOutcome(boolean cancelRequested, boolean ok, boolean interrupted) {
    if (!cancelRequested) return CANCEL_NONE;
    if (ok) return CANCEL_TOO_LATE;
    return interrupted ? CANCEL_DONE : CANCEL_NONE;
  }

  /**
   * v0.3.8: download elapsed time in ms from two {@link System#nanoTime()} readings (monotonic,
   * so a wall-clock change cannot make the duration negative or huge). A zero/non-positive delta
   * returns 0, a sub-millisecond delta rounds up to 1 ms, and the result is clamped to
   * {@link DownloadHistory#MAX_ELAPSED_MS}. The subtraction stays correct across a nanoTime
   * wrap-around.
   */
  public static long elapsedMs(long startNanos, long endNanos) {
    long delta = endNanos - startNanos;
    if (delta <= 0L) return 0L;
    long ms = delta / 1_000_000L;
    if (ms <= 0L) ms = 1L;
    return Math.min(ms, DownloadHistory.MAX_ELAPSED_MS);
  }

  /**
   * v0.3.8: TalkBack announcement bucket for the streaming progress row, so the screen does not
   * read out every 64 KB step. With a known total a new bucket starts every 10% (0..10, 100% =
   * 10); without a total the bucket advances once per decimal megabyte (0..64, the APK cap). A
   * negative count counts as 0. The UI announces only when this value changes (or when a retry /
   * verify / canceling notice forces an announcement).
   */
  public static int announceBucket(long done, long total) {
    long d = Math.max(0L, done);
    if (isDeterminate(total)) {
      int p = percent(d, total);
      if (p < 0) p = 0;
      return Math.min(10, p / 10);
    }
    long mb = d / 1_000_000L;
    return (int) Math.max(0L, Math.min(64L, mb));
  }
}
