// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java clock label for the NOTIFICATION GUARD card's "방금 점검 · 06:30" line
// (v0.0.9). No Android imports so the HH:mm formatting is covered by the desktop JVM tests.
package dev.warage.padguard;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Small clock formatter for the tracked-list fresh-check stamp (v0.0.9). */
public final class CheckStamp {
  private CheckStamp() {}

  /**
   * Local 24-hour clock "HH:mm" of {@code epochMs} in {@code tz}, or "" when no check has run yet
   * (0 or negative). The caption is {@code Lang.f("notify_checked_at", clock)}.
   */
  public static String clock(long epochMs, TimeZone tz) {
    if (epochMs <= 0) return "";
    TimeZone zone = tz == null ? TimeZone.getTimeZone("UTC") : tz;
    SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.ROOT);
    fmt.setTimeZone(zone);
    return fmt.format(new Date(epochMs));
  }

  /** Same as {@link #clock(long, TimeZone)} in the device time zone. */
  public static String clock(long epochMs) {
    return clock(epochMs, TimeZone.getDefault());
  }

  /**
   * v0.1.5: local date + clock "MM-dd HH:mm" of {@code epochMs} in {@code tz}, or "" when no stamp
   * exists (0 or negative). Used by the Notify tab's backup section caption
   * ({@code Lang.f("backup_last_caption", dateClock(ms), count)}) so the last JSON backup and its
   * app count stay visible after the app restarts. Pure java.text so the JVM tests fix the text.
   */
  public static String dateClock(long epochMs, TimeZone tz) {
    if (epochMs <= 0) return "";
    TimeZone zone = tz == null ? TimeZone.getTimeZone("UTC") : tz;
    SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.ROOT);
    fmt.setTimeZone(zone);
    return fmt.format(new Date(epochMs));
  }

  /** Same as {@link #dateClock(long, TimeZone)} in the device time zone. */
  public static String dateClock(long epochMs) {
    return dateClock(epochMs, TimeZone.getDefault());
  }
}
