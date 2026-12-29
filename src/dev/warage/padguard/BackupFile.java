// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java helpers for the tracked-list backup FILE (v0.0.9).
// The screen picks a file through the Storage Access Framework (ACTION_CREATE_DOCUMENT /
// ACTION_OPEN_DOCUMENT): the system picker grants access to exactly that one document, so no
// storage permission is added to the manifest. This class holds the parts that are easy to get
// wrong — the default file name, the UTF-8 encoding of the written document and the bounded read
// of a picked file — with no Android imports so the desktop JVM tests cover them.
package dev.warage.padguard;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * File helpers for the JSON backup export/import (v0.0.9).
 *
 * <ul>
 *   <li>{@link #suggestedName(long, TimeZone)} — the default document name offered in the save
 *       picker: {@code PadGuard-backup-YYYYMMDD-HHmm.json} (local time; no path separators or
 *       characters a DocumentsProvider could refuse);
 *   <li>{@link #encodeUtf8(String)} / {@link #decodeUtf8(byte[])} — the file body is plain UTF-8
 *       (no BOM) exactly like the clipboard text; malformed bytes decode to U+FFFD instead of
 *       throwing;
 *   <li>{@link #readBounded(InputStream, int)} — a picked file is read into memory up to
 *       {@link #MAX_BYTES}; anything larger is refused with the {@link #TOO_LARGE} message
 *       before it can exhaust the app heap (the same paste limit is then applied by
 *       {@link TrackerBackup#parse(String)}).
 * </ul>
 */
public final class BackupFile {
  private BackupFile() {}

  public static final String MIME_JSON = "application/json";
  /** MIME types offered to the open-document picker (JSON files, plus plain text exports). */
  public static final String[] MIME_TYPES = {MIME_JSON, "text/plain"};
  public static final String PREFIX = "PadGuard-backup-";
  /** v0.2.6: default name prefix of a saved selected-app list (package + name only). */
  public static final String SELECTION_PREFIX = "PadGuard-selection-";
  /** v0.2.8: default name prefix of an exported protection-score history document. */
  public static final String HISTORY_PREFIX = "PadGuard-score-history-";
  public static final String SUFFIX = ".json";
  /** Largest backup file read from a picked document, in bytes (4 MB). */
  public static final int MAX_BYTES = 4 * 1024 * 1024;
  /** Message of the IOException thrown when a picked file is larger than {@link #MAX_BYTES}. */
  public static final String TOO_LARGE = "backup file too large";
  /**
   * v0.1.2: message of the IOException thrown when a picked document stream keeps returning 0
   * bytes instead of blocking or ending (a broken DocumentsProvider). Without the guard the
   * import worker looped on that stream forever.
   */
  public static final String STALLED = "backup stream stalled";
  /** Consecutive empty reads tolerated before a stream is treated as stalled. */
  public static final int MAX_ZERO_READS = 64;
  /** Default save-picker name for {@code epochMs} in {@code tz}: PadGuard-backup-20261226-0630.json. */
  public static String suggestedName(long epochMs, TimeZone tz) {
    TimeZone zone = tz == null ? TimeZone.getTimeZone("UTC") : tz;
    SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT);
    fmt.setTimeZone(zone);
    return PREFIX + fmt.format(new Date(epochMs)) + SUFFIX;
  }

  /** Same as {@link #suggestedName(long, TimeZone)} in the device time zone. */
  public static String suggestedName(long epochMs) {
    return suggestedName(epochMs, TimeZone.getDefault());
  }

  /**
   * v0.2.6: default save-picker name for a selected-app list:
   * {@code PadGuard-selection-20261229-1530.json} (same timestamp rule, no path separators).
   */
  public static String suggestedSelectionName(long epochMs, TimeZone tz) {
    TimeZone zone = tz == null ? TimeZone.getTimeZone("UTC") : tz;
    SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT);
    fmt.setTimeZone(zone);
    return SELECTION_PREFIX + fmt.format(new Date(epochMs)) + SUFFIX;
  }

  /** Same as {@link #suggestedSelectionName(long, TimeZone)} in the device time zone. */
  public static String suggestedSelectionName(long epochMs) {
    return suggestedSelectionName(epochMs, TimeZone.getDefault());
  }

  /**
   * v0.2.8: default save-picker name for a protection-score history export:
   * {@code PadGuard-score-history-20261229-1615.json} (same timestamp rule, no path separators).
   */
  public static String suggestedHistoryName(long epochMs, TimeZone tz) {
    TimeZone zone = tz == null ? TimeZone.getTimeZone("UTC") : tz;
    SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT);
    fmt.setTimeZone(zone);
    return HISTORY_PREFIX + fmt.format(new Date(epochMs)) + SUFFIX;
  }

  /** Same as {@link #suggestedHistoryName(long, TimeZone)} in the device time zone. */
  public static String suggestedHistoryName(long epochMs) {
    return suggestedHistoryName(epochMs, TimeZone.getDefault());
  }

  /** UTF-8 bytes of the backup JSON ("" for null); no BOM is written. */
  public static byte[] encodeUtf8(String text) {
    return (text == null ? "" : text).getBytes(StandardCharsets.UTF_8);
  }

  /** Decodes a backup file body as UTF-8; malformed byte sequences become U+FFFD (no exception). */
  public static String decodeUtf8(byte[] bytes) {
    if (bytes == null) return "";
    return new String(bytes, StandardCharsets.UTF_8);
  }

  /**
   * Reads the whole stream up to {@code maxBytes}. More than {@code maxBytes} throws
   * {@link IOException} with the {@link #TOO_LARGE} message; the stream is left to the caller
   * (try-with-resources) to close. v0.1.2: a stream that answers 0 for
   * {@link #MAX_ZERO_READS} reads in a row is refused with {@link #STALLED} instead of spinning
   * forever. v0.1.4: the bound has the same meaning as {@code AppUpdater.MAX_ZERO_READS} — up to
   * 64 consecutive 0-byte reads are tolerated and the 65th in a row fails (a non-zero read
   * resets the count).
   */
  public static byte[] readBounded(InputStream in, int maxBytes) throws IOException {
    if (in == null) throw new IOException("no input stream");
    if (maxBytes < 0) throw new IOException("bad limit");
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[16 * 1024];
    int total = 0;
    int emptyReads = 0;
    int n;
    while ((n = in.read(buf)) != -1) {
      if (n == 0) {
        if (++emptyReads > MAX_ZERO_READS) throw new IOException(STALLED);
        continue;
      }
      emptyReads = 0;
      total += n;
      if (total > maxBytes) throw new IOException(TOO_LARGE);
      out.write(buf, 0, n);
    }
    return out.toByteArray();
  }

  /** {@link #readBounded(InputStream, int)} decoded as UTF-8. */
  public static String readText(InputStream in, int maxBytes) throws IOException {
    return decodeUtf8(readBounded(in, maxBytes));
  }

  /** True when {@code t} is the {@link #TOO_LARGE} read refusal (directly or as its cause). */
  public static boolean isTooLarge(Throwable t) {
    Throwable cur = t;
    for (int i = 0; cur != null && i < 4; i++) {
      if (TOO_LARGE.equals(cur.getMessage())) return true;
      cur = cur.getCause();
    }
    return false;
  }

  /** v0.1.4: true when {@code t} is the {@link #STALLED} read refusal (directly or as its cause). */
  public static boolean isStalled(Throwable t) {
    Throwable cur = t;
    for (int i = 0; cur != null && i < 4; i++) {
      if (STALLED.equals(cur.getMessage())) return true;
      cur = cur.getCause();
    }
    return false;
  }
}
