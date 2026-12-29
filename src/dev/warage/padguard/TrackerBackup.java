// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java JSON backup / restore of the tracked-app list (v0.0.4, extended v0.0.5).
// No Android imports so copy/paste round-trips, format tolerance, schema metadata and validation
// are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeSet;

/**
 * Backup and restore for the notification guard's tracked-app list, as a tiny JSON document the
 * user copies to the clipboard and pastes back after a reset or on another device:
 *
 * <pre>{"app":"PadGuard","type":"tracked_apps","schema":2,"exportedAt":"2026-12-26T04:30:00+09:00","packages":["com.kakao.talk", ...]}</pre>
 *
 * <p>v0.0.5: the document carries {@code schema} (format version 2) and {@code exportedAt} (local
 * ISO-8601 time) meta fields, a UTF-8 BOM in front of a pasted file is accepted, oversized pastes
 * are rejected before parsing, and a rejected input reports a concrete reason code
 * ({@link Result#reason}) so the screen can say what is wrong instead of one generic message.
 * Backups from v0.0.4 ({@code "version":1}, no {@code schema}/{@code exportedAt}) still restore.
 *
 * <p>Restore is deliberately tolerant: the export above, a plain JSON array of package names, a
 * newline/comma/semicolon separated list, and even {@code pm list packages} lines
 * ({@code package:com.kakao.talk}) all import. Every entry is validated with
 * {@link TrackerApps#isValidPackage(String)}; invalid or duplicate entries are skipped and counted
 * so the screen can be honest about what it will restore.
 */
public final class TrackerBackup {
  private TrackerBackup() {}

  public static final String APP = "PadGuard";
  public static final String TYPE = "tracked_apps";
  /** v0.2.6 (issue #1 round 3): hand-picked list of app package + name only, separate from the full backup. */
  public static final String TYPE_SELECTION = "selected_apps";
  /** v0.2.6: schema written into / accepted for a {@code selected_apps} document. */
  public static final int SELECTION_VERSION = 1;
  /** v0.2.6: key that starts the selection array ({@code [{"package":…,"name":…}]}). */
  public static final String APPS_KEY = "\"apps\"";
  /** v0.2.6: longest display name carried in a selection list (longer names are cut with …). */
  public static final int MAX_SELECTION_NAME_CHARS = 80;
  /** v0.0.5: schema version written into the {@code "schema"} meta field (was {@code "version":1}). */
  public static final int VERSION = 2;
  /** Largest pasted text accepted, in chars (about 1 MB); bigger pastes are rejected up front. */
  public static final int MAX_INPUT_CHARS = 1_000_000;
  /**
   * v0.0.9 audit: deepest nested JSON object/array accepted inside a backup document. A backup
   * only needs two levels (the document object and the packages array); anything deeper than
   * this is rejected up front with {@link #REASON_TOO_DEEP} instead of being scanned to the end.
   */
  public static final int MAX_JSON_DEPTH = 64;
  /** Key that starts the package array in {@link #exportJson(List)}. */
  public static final String PACKAGES_KEY = "\"packages\"";
  /** v0.0.5 meta fields of the JSON document. */
  public static final String SCHEMA_KEY = "\"schema\"";
  public static final String EXPORTED_AT_KEY = "\"exportedAt\"";

  // v0.0.5: concrete rejection reasons ({@link Result#reason}; "" when valid).
  public static final String REASON_OK = "";
  public static final String REASON_EMPTY = "empty";
  public static final String REASON_TOO_LARGE = "too_large";
  public static final String REASON_BAD_JSON = "bad_json";
  public static final String REASON_NO_PACKAGES = "no_packages";
  public static final String REASON_UNSUPPORTED_SCHEMA = "unsupported_schema";
  public static final String REASON_EMPTY_LIST = "empty_list";
  public static final String REASON_NO_VALID_PACKAGES = "no_valid_packages";
  /** v0.0.9 audit: JSON nested deeper than {@link #MAX_JSON_DEPTH} (an object, array or field value). */
  public static final String REASON_TOO_DEEP = "too_deep";
  /** v0.1.11: a backup field has the wrong JSON type (for example packages is not an array). */
  public static final String REASON_FIELD_TYPE = "field_type";
  /** v0.1.11: more than {@link #MAX_PACKAGES} entries would be restored. */
  public static final String REASON_TOO_MANY = "too_many";
  /** v0.1.11: largest number of packages one backup may restore. */
  public static final int MAX_PACKAGES = 10000;
  /** v0.2.6: a selected_apps document has no top-level apps array. */
  public static final String REASON_NO_APPS = "no_apps";

  // v0.0.9: internal results of the top-level field scanner (a non-negative value is a start index).
  private static final int FIELD_ABSENT = -1;
  private static final int FIELD_MALFORMED = -2;
  private static final int FIELD_TOO_DEEP = -3;

  /** Outcome of {@link #parse(String)}. */
  public static final class Result {
    /** True when the text had a recognisable backup shape with at least one valid package. */
    public final boolean valid;
    /** Valid, de-duplicated package names in the order they appeared. */
    public final List<String> packages;
    /**
     * v0.2.6: display names aligned with {@link #packages} for a {@code selected_apps} list (empty
     * string when the entry had no name); empty for a full backup or plain list.
     */
    public final List<String> names;
    /** v0.2.6: true when the text was a {@code selected_apps} selection list (package + name only). */
    public final boolean selection;
    /** Entries that looked like entries but failed package validation (or non-string JSON items). */
    public final int ignored;
    /** {@code ""} when valid, otherwise one of the {@code REASON_*} codes. */
    public final String reason;
    /** Value of the {@code exportedAt} meta field ("" when absent, legacy or invalid). */
    public final String exportedAt;
    /**
     * v0.1.11: the failing field/entry when {@link #reason} is a field rule ("packages",
     * "packages[3]", "schema", "app" …); "" otherwise. Shown in the rejection message so the
     * user knows exactly which part of the backup failed validation.
     */
    public final String field;

    Result(
        boolean valid,
        List<String> packages,
        int ignored,
        String reason,
        String exportedAt,
        String field) {
      this(valid, packages, null, false, ignored, reason, exportedAt, field);
    }

    Result(
        boolean valid,
        List<String> packages,
        List<String> names,
        boolean selection,
        int ignored,
        String reason,
        String exportedAt,
        String field) {
      this.valid = valid;
      this.packages = packages;
      this.names = names == null ? new ArrayList<String>() : names;
      this.selection = selection;
      this.ignored = ignored;
      this.reason = reason == null ? REASON_OK : reason;
      this.exportedAt = exportedAt == null ? "" : exportedAt;
      this.field = field == null ? "" : field;
    }

    /** v0.2.6: display name of the i-th valid entry ("" when none). */
    public String nameAt(int index) {
      return index >= 0 && index < names.size() ? names.get(index) : "";
    }

    static Result ok(List<String> packages, int ignored, String exportedAt) {
      return new Result(true, packages, ignored, REASON_OK, exportedAt, "");
    }

    static Result okSelection(List<String> packages, List<String> names, int ignored, String exportedAt) {
      return new Result(true, packages, names, true, ignored, REASON_OK, exportedAt, "");
    }

    static Result invalid(String reason, int ignored) {
      return invalid(reason, ignored, "");
    }

    static Result invalid(String reason, int ignored, String field) {
      return new Result(false, new ArrayList<String>(), ignored, reason, "", field);
    }
  }

  /** Lang key of the detailed "why was the backup rejected" message for a reason code. */
  public static String reasonKey(String reason) {
    if (REASON_EMPTY.equals(reason)) return "backup_invalid_empty";
    if (REASON_TOO_LARGE.equals(reason)) return "backup_invalid_too_large";
    if (REASON_BAD_JSON.equals(reason)) return "backup_invalid_bad_json";
    if (REASON_NO_PACKAGES.equals(reason)) return "backup_invalid_no_packages";
    if (REASON_NO_APPS.equals(reason)) return "backup_invalid_no_apps";
    if (REASON_UNSUPPORTED_SCHEMA.equals(reason)) return "backup_invalid_schema";
    if (REASON_EMPTY_LIST.equals(reason)) return "backup_invalid_empty_list";
    if (REASON_NO_VALID_PACKAGES.equals(reason)) return "backup_invalid_no_valid";
    if (REASON_TOO_DEEP.equals(reason)) return "backup_invalid_too_deep";
    if (REASON_FIELD_TYPE.equals(reason)) return "backup_invalid_field_type";
    if (REASON_TOO_MANY.equals(reason)) return "backup_invalid_too_many";
    return "backup_invalid";
  }

  /**
   * v0.1.11: the human-readable rejection message for a failed parse. Field-rule reasons name the
   * failing field/entry ({@code field}), the entry limit names {@link #MAX_PACKAGES}, and the
   * older reasons keep their skipped-entry count formatting.
   */
  public static String rejectionMessage(Result result) {
    if (result == null) return Lang.f("backup_invalid", 0);
    String key = reasonKey(result.reason);
    if (REASON_FIELD_TYPE.equals(result.reason)) {
      return Lang.f(key, result.field.isEmpty() ? "?" : result.field);
    }
    if (REASON_TOO_MANY.equals(result.reason)) {
      return Lang.f(key, String.valueOf(MAX_PACKAGES));
    }
    return Lang.f(key, result.ignored);
  }

  /**
   * Serializes the tracked list as one compact JSON line with an {@code exportedAt} timestamp of
   * now. Only valid package names are written (validated and de-duplicated in order); an empty
   * list exports as {@code "packages":[]}.
   */
  public static String exportJson(List<String> packages) {
    return exportJson(packages, isoNow());
  }

  /**
   * Same as {@link #exportJson(List)} with an explicit {@code exportedAt} value (ISO-8601 local
   * time, e.g. {@code 2026-12-26T04:30:00+09:00}); blank or unsafe values omit the field.
   */
  public static String exportJson(List<String> packages, String exportedAt) {
    StringBuilder sb = new StringBuilder();
    sb.append("{\"app\":\"")
        .append(APP)
        .append("\",\"type\":\"")
        .append(TYPE)
        .append("\",")
        .append(SCHEMA_KEY)
        .append(':')
        .append(VERSION);
    String at = sanitizeTimestamp(exportedAt);
    if (!at.isEmpty()) {
      sb.append(',').append(EXPORTED_AT_KEY).append(":\"").append(at).append('"');
    }
    sb.append(',').append(PACKAGES_KEY).append(":[");
    if (packages != null) {
      Set<String> seen = new LinkedHashSet<>();
      for (String p : packages) {
        if (!TrackerApps.isValidPackage(p) || !seen.add(p)) continue;
        if (sb.charAt(sb.length() - 1) != '[') sb.append(',');
        sb.append('"').append(p).append('"');
      }
    }
    sb.append("]}");
    return sb.toString();
  }

  // ---------------------------------------------------------------- v0.2.6 selected app list (issue #1 round 3)

  /**
   * v0.2.6: a hand-picked "selected apps" list — package name plus display name only. No
   * settings, commands, measured results, device labels or diagnostic records travel in this
   * document; importing it never carries another device's protection state over.
   */
  public static final class SelectedApp {
    public final String pkg;
    public final String name;

    SelectedApp(String pkg, String name) {
      this.pkg = pkg;
      this.name = name == null ? "" : name;
    }
  }

  /**
   * v0.2.6: serializes the chosen packages as a compact {@code selected_apps} JSON document:
   * {@code {"app":"PadGuard","type":"selected_apps","schema":1,"exportedAt":"…","apps":[{"package":"…","name":"…"}]}}
   * Only valid, de-duplicated packages are written in order. Names are cleaned to one bounded
   * line (control/bidi characters removed, secret-looking tokens masked) and fall back to the
   * package name when empty. An empty list writes {@code "apps":[]}.
   */
  public static String exportSelectionJson(List<String> packages, Map<String, String> labels) {
    return exportSelectionJson(packages, labels, isoNow());
  }

  /** Same as {@link #exportSelectionJson(List, Map)} with an explicit {@code exportedAt} value. */
  public static String exportSelectionJson(
      List<String> packages, Map<String, String> labels, String exportedAt) {
    StringBuilder sb = new StringBuilder();
    sb.append("{\"app\":\"")
        .append(APP)
        .append("\",\"type\":\"")
        .append(TYPE_SELECTION)
        .append("\",")
        .append(SCHEMA_KEY)
        .append(':')
        .append(SELECTION_VERSION);
    String at = sanitizeTimestamp(exportedAt);
    if (!at.isEmpty()) {
      sb.append(',').append(EXPORTED_AT_KEY).append(":\"").append(at).append('"');
    }
    sb.append(',').append(APPS_KEY).append(":[");
    if (packages != null) {
      Set<String> seen = new LinkedHashSet<>();
      for (String p : packages) {
        if (!TrackerApps.isValidPackage(p) || !seen.add(p)) continue;
        if (sb.charAt(sb.length() - 1) != '[') sb.append(',');
        String name = cleanSelectionName(labels == null ? null : labels.get(p));
        if (name.isEmpty()) name = p;
        sb.append("{\"package\":\"").append(p).append("\",\"name\":\"");
        appendJsonString(sb, name);
        sb.append("\"}");
      }
    }
    sb.append("]}");
    return sb.toString();
  }

  /**
   * v0.2.6: one-line, bounded display name for a selection entry ("" when it has no usable text).
   * v0.2.6 audit: runs {@link Diagnostic#clean(String)} first so every C0/C1 control, ANSI
   * escape and Unicode FORMAT character (bidi overrides/isolates such as U+202E, zero-width
   * joiners) is removed, then {@link Diagnostic#oneLine(String, int)} to fold, mask secret-looking
   * tokens and cut on a surrogate-safe boundary. A name from another device can never reorder
   * the dialog text or hide characters.
   */
  public static String cleanSelectionName(String raw) {
    if (raw == null) return "";
    String cleaned = Diagnostic.clean(raw);
    if (cleaned.trim().isEmpty()) return "";
    String one = Diagnostic.oneLine(cleaned, MAX_SELECTION_NAME_CHARS);
    if (one == null) return "";
    String trimmed = one.trim();
    return "unknown".equals(trimmed) ? "" : trimmed;
  }

  /** v0.2.6: display names for the chosen packages, in order (package name when a label is missing). */
  public static List<String> selectionNames(List<String> packages, Map<String, String> labels) {
    List<String> out = new ArrayList<>();
    if (packages == null) return out;
    Set<String> seen = new LinkedHashSet<>();
    for (String p : packages) {
      if (!TrackerApps.isValidPackage(p) || !seen.add(p)) continue;
      String name = cleanSelectionName(labels == null ? null : labels.get(p));
      out.add(name.isEmpty() ? p : name);
    }
    return out;
  }

  /** JSON string body escaping: quote, backslash and every C0 control (RFC 8259). */
  static void appendJsonString(StringBuilder sb, String value) {
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      switch (c) {
        case '"':
          sb.append("\\\"");
          break;
        case '\\':
          sb.append("\\\\");
          break;
        case '\n':
          sb.append("\\n");
          break;
        case '\r':
          sb.append("\\r");
          break;
        case '\t':
          sb.append("\\t");
          break;
        case '\b':
          sb.append("\\b");
          break;
        case '\f':
          sb.append("\\f");
          break;
        default:
          if (c < 0x20) {
            sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
          } else {
            sb.append(c);
          }
      }
    }
  }

  /**
   * v0.2.6: how an imported list splits against this device (issue #1 round 3 preview):
   *
   * <ul>
   *   <li>{@link #newlyAdded} — not tracked yet AND installed here: the only default add
   *       candidates (scenario: tracking A·B, importing B·C·uninstalled D → only C);
   *   <li>{@link #alreadyTracked} — already in the tracked list (no duplicate is added);
   *   <li>{@link #notInstalled} — not tracked and not installed on this device (shown, not added).
   * </ul>
   */
  /**
   * v0.2.8: most per-item checkboxes the selection-import dialog shows (one row each). Import
   * candidates past this many keep their default: a newly added (installed) app is still added,
   * an unticked not-installed app is still not added.
   */
  public static final int MAX_CHECK_ITEMS = 60;

  public static final class SelectionPreview {
    public final List<String> newlyAdded;
    public final List<String> alreadyTracked;
    public final List<String> notInstalled;
    public final List<String> names;
    /** v0.2.8: every unique valid imported package, in imported order. */
    public final List<String> packages;
    /** v0.2.8: cleaned display name per imported package (falls back to the package name). */
    public final Map<String, String> labels;
    public final int ignored;
    public final int total;

    SelectionPreview(
        List<String> newlyAdded,
        List<String> alreadyTracked,
        List<String> notInstalled,
        List<String> names,
        List<String> packages,
        Map<String, String> labels,
        int ignored) {
      this.newlyAdded = Collections.unmodifiableList(newlyAdded);
      this.alreadyTracked = Collections.unmodifiableList(alreadyTracked);
      this.notInstalled = Collections.unmodifiableList(notInstalled);
      this.names = Collections.unmodifiableList(names);
      this.packages = Collections.unmodifiableList(packages == null ? new ArrayList<>() : packages);
      this.labels =
          Collections.unmodifiableMap(labels == null ? new LinkedHashMap<>() : labels);
      this.ignored = Math.max(0, ignored);
      this.total = newlyAdded.size() + alreadyTracked.size() + notInstalled.size();
    }

    /** Add candidates: the newly added apps only (already tracked / not installed stay out). */
    public List<String> defaultAdditions() {
      return newlyAdded;
    }

    /** True when applying would change the tracked list. */
    public boolean changesList() {
      return !newlyAdded.isEmpty();
    }

    /** v0.2.8: display name of an imported package (cleaned; the package name when unknown). */
    public String labelOf(String pkg) {
      if (pkg == null) return "";
      String n = labels.get(pkg);
      return n == null || n.isEmpty() ? pkg : n;
    }

    /**
     * v0.2.8: the packages offered as per-item checkboxes — newly added (installed, not tracked)
     * first, then the not-installed ones (reserved tracking), each in imported order.
     */
    public List<String> checkablePackages() {
      List<String> out = new ArrayList<>(newlyAdded);
      out.addAll(notInstalled);
      return out;
    }
  }

  /**
   * v0.2.6: classifies the valid entries of an imported selection list (or full backup) against
   * the current tracked list and the packages installed on this device. {@code installed} may be
   * null (then nothing untracked counts as installed). Order follows the imported list.
   */
  public static SelectionPreview classify(
      List<String> tracked, Result restored, java.util.Collection<String> installed) {
    Set<String> trackedSet = new LinkedHashSet<>();
    if (tracked != null) {
      for (String p : tracked) {
        if (TrackerApps.isValidPackage(p)) trackedSet.add(p);
      }
    }
    Set<String> installedSet = new java.util.HashSet<>();
    if (installed != null) {
      for (String p : installed) {
        if (TrackerApps.isValidPackage(p)) installedSet.add(p);
      }
    }
    List<String> added = new ArrayList<>();
    List<String> trackedOut = new ArrayList<>();
    List<String> missing = new ArrayList<>();
    List<String> names = new ArrayList<>();
    List<String> packages = new ArrayList<>();
    Map<String, String> labels = new LinkedHashMap<>();
    Set<String> seen = new LinkedHashSet<>();
    int ignored = 0;
    if (restored != null) {
      ignored = Math.max(0, restored.ignored);
      if (restored.packages != null) {
        for (int i = 0; i < restored.packages.size(); i++) {
          String p = restored.packages.get(i);
          if (!TrackerApps.isValidPackage(p) || !seen.add(p)) continue;
          String name = cleanSelectionName(restored.nameAt(i));
          String label = name.isEmpty() ? p : name;
          names.add(label);
          packages.add(p);
          labels.put(p, label);
          if (trackedSet.contains(p)) trackedOut.add(p);
          else if (installedSet.contains(p)) added.add(p);
          else missing.add(p);
        }
      }
    }
    return new SelectionPreview(added, trackedOut, missing, names, packages, labels, ignored);
  }

  /**
   * v0.2.6: localized preview lines for the selection-import dialog — 새로 추가 / 이미 추적 중 /
   * 이 기기에 없음 counts with up to {@link #DIFF_EXAMPLES} name examples each, then the excluded
   * count when any entry was invalid.
   */
  public static List<String> previewLines(SelectionPreview p) {
    List<String> out = new ArrayList<>();
    if (p == null) return out;
    out.add(Lang.f("selected_preview_added", p.newlyAdded.size()));
    if (!p.newlyAdded.isEmpty()) {
      out.add(Lang.f("backup_diff_examples", examples(p.newlyAdded, DIFF_EXAMPLES)));
    }
    out.add(Lang.f("selected_preview_tracked", p.alreadyTracked.size()));
    if (!p.alreadyTracked.isEmpty()) {
      out.add(Lang.f("backup_diff_examples", examples(p.alreadyTracked, DIFF_EXAMPLES)));
    }
    out.add(Lang.f("selected_preview_missing", p.notInstalled.size()));
    if (!p.notInstalled.isEmpty()) {
      out.add(Lang.f("backup_diff_examples", examples(p.notInstalled, DIFF_EXAMPLES)));
    }
    if (p.ignored > 0) out.add(Lang.f("backup_diff_ignored", p.ignored));
    return out;
  }

  /**
   * v0.2.6: applies a selection preview — appends only {@link SelectionPreview#defaultAdditions()}
   * (newly added, installed, not tracked) to the current list. Idempotent: applying the same list
   * twice adds nothing the second time. Returns the merged list.
   */
  public static List<String> applySelection(List<String> current, SelectionPreview preview) {
    if (preview == null) return merge(current, null);
    return merge(current, preview.defaultAdditions());
  }

  /**
   * v0.2.8: the packages an import adds for the user's per-item ticks. The dialog shows the first
   * {@code shownCount} entries of {@link SelectionPreview#checkablePackages()} as checkboxes; a
   * ticked candidate (newly added OR not installed → reserved tracking) is added, an unticked one
   * is not. Candidates past {@code shownCount} keep the v0.2.7 default: newly added items are
   * added, unticked not-installed items are not. Anything not in the candidate list is ignored.
   */
  public static List<String> selectedPackages(
      SelectionPreview preview, java.util.Collection<String> ticked, int shownCount) {
    List<String> out = new ArrayList<>();
    if (preview == null) return out;
    List<String> candidates = preview.checkablePackages();
    Set<String> tickedSet = new LinkedHashSet<>();
    if (ticked != null) {
      for (String p : ticked) if (p != null) tickedSet.add(p);
    }
    Set<String> addedSet = new LinkedHashSet<>(preview.newlyAdded);
    int shown = Math.max(0, shownCount);
    for (int i = 0; i < candidates.size(); i++) {
      String p = candidates.get(i);
      if (i < shown ? tickedSet.contains(p) : addedSet.contains(p)) out.add(p);
    }
    return out;
  }

  /**
   * v0.2.8: applies the per-item selection — merges the chosen candidates (newly added and/or
   * reserved not-installed apps) into the tracked list. Idempotent and validated: only valid
   * candidates of {@code preview} are added, in order.
   */
  public static List<String> applySelection(
      List<String> current, SelectionPreview preview, java.util.Collection<String> chosen) {
    List<String> pick = new ArrayList<>();
    if (preview != null && chosen != null) {
      Set<String> cand = new LinkedHashSet<>(preview.checkablePackages());
      for (String p : chosen) if (p != null && cand.contains(p)) pick.add(p);
    }
    return merge(current, pick);
  }

  /** v0.1.6: Lang keys of the last-backup change hint shown in the backup caption. */
  public static final String BACKUP_STATE_SAME = "backup_state_same";
  public static final String BACKUP_STATE_CHANGED = "backup_state_changed";

  /**
   * v0.1.6: true when the tracked list still matches the last JSON backup — the tracked-app count
   * recorded when the backup was made ({@code backupCount}) equals the current count
   * ({@code currentCount}). A negative backup count (the "never backed up" marker) never
   * matches. The count is the number of exported tracked apps ({@link #exportedCount(List)}), so
   * invalid or duplicate entries never make the two numbers disagree.
   *
   * <p>v0.1.7: the screen now compares through {@link BackupStamp#sameAsNow(int, String)} with the
   * content fingerprint ({@link #backupSignature(List)}), which also catches a same-count swap;
   * this count rule stays as the legacy fallback for stamps saved before the fingerprint existed.
   */
  public static boolean backupSameAsNow(int backupCount, int currentCount) {
    return backupCount >= 0 && backupCount == currentCount;
  }

  /** v0.1.6: Lang key of the last-backup change hint (count-only legacy rule; see BackupStamp). */
  public static String backupStateKey(int backupCount, int currentCount) {
    return backupSameAsNow(backupCount, currentCount)
        ? BACKUP_STATE_SAME
        : BACKUP_STATE_CHANGED;
  }

  /**
   * v0.1.7: domain prefix mixed into {@link #backupSignature(List)} so the fingerprint is
   * specific to the tracked-app list format (and to this encoding).
   */
  public static final String SIGNATURE_DOMAIN = "padguard.tracked_apps.v1\n";

  /**
   * v0.1.7: SHA-256 content fingerprint of the tracked-app package list — 64 lower-case hex
   * characters.
   *
   * <p>The canonical form is the domain prefix {@link #SIGNATURE_DOMAIN} followed by every valid,
   * de-duplicated package name in ascending order ({@link TreeSet}, which for the ASCII package
   * alphabet is byte order), one per line. It therefore hashes the SAME set of entries
   * {@link #exportJson(List)} writes — invalid entries are dropped and duplicates collapse — but
   * is independent of list order: reordering the same apps still matches the backup, while adding,
   * removing or <b>swapping</b> a package changes it even when the count stays the same.
   *
   * <p>An empty (or all-invalid / null) list still hashes the domain prefix, so an empty backup and
   * an empty tracked list compare equal the same way the v0.1.6 count rule treated 0 = 0. The
   * signature is always a well-formed digest; {@link BackupStamp} compares it with the stamp of
   * the last backup.
   */
  public static String backupSignature(List<String> packages) {
    TreeSet<String> sorted = new TreeSet<>();
    if (packages != null) {
      for (String p : packages) {
        if (TrackerApps.isValidPackage(p)) sorted.add(p);
      }
    }
    StringBuilder text = new StringBuilder(SIGNATURE_DOMAIN);
    for (String p : sorted) text.append(p).append('\n');
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256")
              .digest(text.toString().getBytes(StandardCharsets.UTF_8));
      StringBuilder hex = new StringBuilder(digest.length * 2);
      for (byte b : digest) {
        hex.append(Character.forDigit((b >> 4) & 0xF, 16));
        hex.append(Character.forDigit(b & 0xF, 16));
      }
      return hex.toString();
    } catch (NoSuchAlgorithmException e) {
      // Every Java/Android runtime ships SHA-256 (required by the spec).
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }

  /**
   * v0.1.0: how many packages {@link #exportJson(List)} writes — valid, de-duplicated, in order.
   * The backup-file export shows this count in its saved snack/caption ("백업 파일 저장됨 · 추적 앱
   * N개"), so the number on screen is always the number of entries actually in the file.
   */
  public static int exportedCount(List<String> packages) {
    if (packages == null) return 0;
    Set<String> seen = new LinkedHashSet<>();
    for (String p : packages) {
      if (TrackerApps.isValidPackage(p)) seen.add(p);
    }
    return seen.size();
  }

  /** Current local time as ISO-8601 with its UTC offset, e.g. {@code 2026-12-26T04:30:00+09:00}. */
  public static String isoNow() {
    return isoTime(System.currentTimeMillis(), TimeZone.getDefault());
  }

  /** Formats {@code epochMs} in {@code tz} as ISO-8601 (UTC offset {@code Z} when zero). */
  public static String isoTime(long epochMs, TimeZone tz) {
    TimeZone zone = tz == null ? TimeZone.getTimeZone("UTC") : tz;
    SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
    fmt.setTimeZone(zone);
    int offsetMin = zone.getOffset(epochMs) / 60000;
    String suffix;
    if (offsetMin == 0) {
      suffix = "Z";
    } else {
      char sign = offsetMin > 0 ? '+' : '-';
      int abs = Math.abs(offsetMin);
      suffix = String.format(Locale.ROOT, "%c%02d:%02d", sign, abs / 60, abs % 60);
    }
    return fmt.format(new Date(epochMs)) + suffix;
  }

  /**
   * Parses pasted backup text. JSON objects ({@code packages} array), JSON string arrays and plain
   * package lists (newline / comma / semicolon / blank separated, optionally with the
   * {@code package:} prefix of {@code pm list packages}) are accepted; a leading UTF-8 BOM is
   * ignored. Duplicates are removed in order; entries that fail package validation are skipped and
   * counted in {@link Result#ignored}. Rejected text keeps a concrete {@link Result#reason}.
   */
  public static Result parse(String text) {
    if (text == null) return Result.invalid(REASON_EMPTY, 0);
    if (text.length() > MAX_INPUT_CHARS) return Result.invalid(REASON_TOO_LARGE, 0);
    String t = stripBomAndSpace(text);
    if (t.isEmpty()) return Result.invalid(REASON_EMPTY, 0);
    if (t.startsWith("{") || t.startsWith("[")) return parseJson(t);
    return parsePlain(t);
  }

  /** Trims surrounding whitespace and any UTF-8 BOM (U+FEFF) some editors put in front. */
  private static String stripBomAndSpace(String text) {
    int start = 0;
    int end = text.length();
    while (start < end
        && (text.charAt(start) == '\uFEFF' || Character.isWhitespace(text.charAt(start)))) {
      start++;
    }
    while (end > start
        && (text.charAt(end - 1) == '\uFEFF' || Character.isWhitespace(text.charAt(end - 1)))) {
      end--;
    }
    return text.substring(start, end);
  }

  /**
   * Current list followed by every restored package that is not already tracked. v0.0.6: every
   * entry of both lists goes through {@link TrackerApps#isValidPackage(String)} and duplicates are
   * removed in order, so a corrupt/stale entry in the saved list can never ride along into the
   * merged result.
   */
  public static List<String> merge(List<String> current, List<String> restored) {
    List<String> out = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    if (current != null) {
      for (String p : current) {
        if (!TrackerApps.isValidPackage(p) || !seen.add(p)) continue;
        out.add(p);
      }
    }
    if (restored != null) {
      for (String p : restored) {
        if (TrackerApps.isValidPackage(p) && seen.add(p)) out.add(p);
      }
    }
    return out;
  }

  // ---------------------------------------------------------------- v0.1.17 restore diff

  /** Most package names listed as an example in the restore diff (the rest is "+N more"). */
  public static final int DIFF_EXAMPLES = 3;
  /** Longest single package name printed in a diff example (longer names are cut with …). */
  public static final int DIFF_NAME_CHARS = 28;

  /**
   * v0.1.17: what restoring a parsed backup would change, computed BEFORE the confirm dialog
   * so the user sees the difference instead of fearing a blind overwrite:
   *
   * <ul>
   *   <li>{@link #added} — valid restored packages not tracked yet (merge adds exactly these);
   *   <li>{@link #existing} — valid restored packages already in the current list;
   *   <li>{@link #removedOnReplace} — current tracked packages the backup does not contain
   *       (Replace would drop exactly these);
   *   <li>{@link #ignored} — entries the parser skipped as invalid / excluded.
   * </ul>
   */
  public static final class Diff {
    public final List<String> added;
    public final List<String> existing;
    public final List<String> removedOnReplace;
    /** Entries the parse skipped as invalid (non-string items in a tolerant array included). */
    public final int ignored;
    /** Valid restored packages ({@link #added} + {@link #existing}). */
    public final int restoredTotal;

    Diff(
        List<String> added,
        List<String> existing,
        List<String> removedOnReplace,
        int ignored,
        int restoredTotal) {
      this.added = Collections.unmodifiableList(added);
      this.existing = Collections.unmodifiableList(existing);
      this.removedOnReplace = Collections.unmodifiableList(removedOnReplace);
      this.ignored = ignored;
      this.restoredTotal = restoredTotal;
    }

    /** True when merge would change nothing: every restored app is already tracked and none invalid. */
    public boolean mergeChangesNothing() {
      return added.isEmpty();
    }
  }

  /**
   * v0.1.17: compares the parsed backup with the current tracked list. Both sides are validated
   * and de-duplicated in order exactly like {@link #merge(List, List)} / {@link #exportJson}, so
   * the numbers always agree with what merge and replace would actually write.
   */
  public static Diff diff(List<String> current, Result restored) {
    LinkedHashSet<String> currentSet = new LinkedHashSet<>();
    if (current != null) {
      for (String p : current) {
        if (TrackerApps.isValidPackage(p)) currentSet.add(p);
      }
    }
    LinkedHashSet<String> restoredSet = new LinkedHashSet<>();
    int ignored = 0;
    if (restored != null) {
      ignored = Math.max(0, restored.ignored);
      if (restored.packages != null) {
        for (String p : restored.packages) {
          if (TrackerApps.isValidPackage(p)) restoredSet.add(p);
        }
      }
    }
    List<String> added = new ArrayList<>();
    List<String> existing = new ArrayList<>();
    for (String p : restoredSet) {
      if (currentSet.contains(p)) existing.add(p);
      else added.add(p);
    }
    List<String> removedOnReplace = new ArrayList<>();
    for (String p : currentSet) {
      if (!restoredSet.contains(p)) removedOnReplace.add(p);
    }
    return new Diff(added, existing, removedOnReplace, ignored, restoredSet.size());
  }

  /**
   * v0.1.17: up to {@code max} package names joined with ", " — each cut to
   * {@link #DIFF_NAME_CHARS} with an ellipsis, and a trailing {@code 외 N개} when more remain.
   * Returns "" for an empty list.
   */
  public static String examples(List<String> names, int max) {
    if (names == null || names.isEmpty() || max <= 0) return "";
    StringBuilder sb = new StringBuilder();
    int shown = Math.min(max, names.size());
    for (int i = 0; i < shown; i++) {
      if (i > 0) sb.append(", ");
      sb.append(AppUpdater.cutWithEllipsis(names.get(i), DIFF_NAME_CHARS));
    }
    int more = names.size() - shown;
    if (more > 0) sb.append(' ').append(Lang.f("backup_diff_more", more));
    return sb.toString();
  }

  /**
   * v0.1.17: the localized lines of the restore diff block, in order: new count (+ up to three
   * package examples), already-tracked count (+ examples), excluded/invalid count, and — only
   * when Replace would actually drop something — the replace warning (+ examples).
   */
  public static List<String> diffLines(Diff d) {
    List<String> out = new ArrayList<>();
    if (d == null) return out;
    out.add(Lang.f("backup_diff_added", d.added.size()));
    String ex = examples(d.added, DIFF_EXAMPLES);
    if (!ex.isEmpty()) out.add(Lang.f("backup_diff_examples", ex));
    out.add(Lang.f("backup_diff_existing", d.existing.size()));
    ex = examples(d.existing, DIFF_EXAMPLES);
    if (!ex.isEmpty()) out.add(Lang.f("backup_diff_examples", ex));
    out.add(Lang.f("backup_diff_ignored", d.ignored));
    if (!d.removedOnReplace.isEmpty()) {
      out.add(Lang.f("backup_diff_removed_if_replace", d.removedOnReplace.size()));
      ex = examples(d.removedOnReplace, DIFF_EXAMPLES);
      if (!ex.isEmpty()) out.add(Lang.f("backup_diff_examples", ex));
    }
    return out;
  }

  // ---------------------------------------------------------------- JSON

  private static Result parseJson(String t) {
    boolean isArray = t.charAt(0) == '[';
    // v0.1.11: an object document is the official PadGuard backup format, so its fields and
    // package entries are validated strictly; a bare JSON string array stays tolerant like the
    // plain-text list (old pastes with a stray bad entry still restore the good ones).
    boolean strict = !isArray;
    int open;
    String exportedAt = "";
    if (isArray) {
      // v0.2.6: a bare array whose first element is an object is a selected_apps list without the
      // document wrapper ([{"package":…,"name":…}]); a string array stays the legacy format.
      int p = 1;
      while (p < t.length() && isJsonWs(t.charAt(p))) p++;
      if (p < t.length() && t.charAt(p) == '{') return parseSelectionArray(t, 0, "");
      open = 0;
    } else {
      // v0.0.6 audit: a cut-off or unbalanced JSON object (for example "{" or a truncated paste
      // before the packages key) is malformed JSON, not a backup that merely lacks packages —
      // report bad_json instead of the misleading no_packages reason.
      if (!objectClosed(t)) return Result.invalid(REASON_BAD_JSON, 0);
      // v0.1.15 audit: objectClosed() only finds the matching '}' and the member scanner skipped
      // commas loosely — so a missing comma between members ({"packages":[…" "schema":9}) or a
      // trailing comma before '}' were accepted. The official object format is now checked against
      // the strict JSON object member grammar. Bytes after the closed top-level object stay
      // tolerated (the long-standing v0.0.x rule: only the object matters).
      int struct = strictObjectStructure(t);
      if (struct == FIELD_TOO_DEEP) return Result.invalid(REASON_TOO_DEEP, 0);
      if (struct != 0) return Result.invalid(REASON_BAD_JSON, 0);
      // v0.0.5: check the meta fields when present (legacy v0.0.4 backups have none of schema or
      // version, only "version":1; both are accepted when they describe a compatible format).
      // v0.0.9 audit: fields are read from the TOP LEVEL of the document only — a key that merely
      // appears inside a nested object/string ({"meta":{"app":"X"},"app":"PadGuard"}) is ignored,
      // and a nested value deeper than MAX_JSON_DEPTH is rejected as too_deep.
      // v0.1.11: field types are checked strictly — app/type/exportedAt must be strings and
      // schema/version a number (a numeric string stays accepted for older hand-edited backups),
      // and a wrong JSON type names the failing field instead of a vague unsupported_schema.
      String[] out = new String[1];
      int vApp = topLevelValueStart(t, "app");
      if (vApp == FIELD_TOO_DEEP) return Result.invalid(REASON_TOO_DEEP, 0, "app");
      if (vApp == FIELD_MALFORMED) return Result.invalid(REASON_BAD_JSON, 0, "app");
      if (vApp != FIELD_ABSENT) {
        if (t.charAt(vApp) != '"') return Result.invalid(REASON_FIELD_TYPE, 0, "app");
        if (!APP.equals(stringFieldAt(t, vApp))) {
          return Result.invalid(REASON_UNSUPPORTED_SCHEMA, 0, "app");
        }
      }
      int vType = topLevelValueStart(t, "type");
      if (vType == FIELD_TOO_DEEP) return Result.invalid(REASON_TOO_DEEP, 0, "type");
      if (vType == FIELD_MALFORMED) return Result.invalid(REASON_BAD_JSON, 0, "type");
      boolean selection = false;
      if (vType != FIELD_ABSENT) {
        if (t.charAt(vType) != '"') return Result.invalid(REASON_FIELD_TYPE, 0, "type");
        String typeVal = stringFieldAt(t, vType);
        if (TYPE.equals(typeVal)) {
          selection = false;
        } else if (TYPE_SELECTION.equals(typeVal)) {
          selection = true;
        } else {
          return Result.invalid(REASON_UNSUPPORTED_SCHEMA, 0, "type");
        }
      }
      String scan = scanVersionField(t, "schema", out);
      if (REASON_FIELD_TYPE.equals(scan)) return Result.invalid(scan, 0, "schema");
      if (!REASON_OK.equals(scan)) return Result.invalid(scan, 0, "schema");
      String schemaTok = out[0];
      if (schemaTok != null) {
        int ver = parseSchemaVersion(schemaTok);
        int maxVer = selection ? SELECTION_VERSION : VERSION;
        if (ver < 1 || ver > maxVer) return Result.invalid(REASON_UNSUPPORTED_SCHEMA, 0, "schema");
      } else {
        scan = scanVersionField(t, "version", out);
        if (REASON_FIELD_TYPE.equals(scan)) return Result.invalid(scan, 0, "version");
        if (!REASON_OK.equals(scan)) return Result.invalid(scan, 0, "version");
        String legacyTok = out[0];
        if (legacyTok != null) {
          int ver = parseSchemaVersion(legacyTok);
          if (ver != 1) return Result.invalid(REASON_UNSUPPORTED_SCHEMA, 0, "version");
        }
      }
      int vAt = topLevelValueStart(t, "exportedAt");
      if (vAt == FIELD_TOO_DEEP) return Result.invalid(REASON_TOO_DEEP, 0, "exportedAt");
      if (vAt == FIELD_MALFORMED) return Result.invalid(REASON_BAD_JSON, 0, "exportedAt");
      if (vAt != FIELD_ABSENT) {
        if (t.charAt(vAt) != '"') return Result.invalid(REASON_FIELD_TYPE, 0, "exportedAt");
        exportedAt = sanitizeTimestamp(stringFieldAt(t, vAt));
      }
      if (selection) {
        int a = topLevelValueStart(t, "apps");
        if (a == FIELD_TOO_DEEP) return Result.invalid(REASON_TOO_DEEP, 0, "apps");
        if (a == FIELD_MALFORMED) return Result.invalid(REASON_BAD_JSON, 0, "apps");
        if (a == FIELD_ABSENT) return Result.invalid(REASON_NO_APPS, 0, "apps");
        if (t.charAt(a) != '[') return Result.invalid(REASON_FIELD_TYPE, 0, "apps");
        return parseSelectionArray(t, a, exportedAt);
      }
      int i = topLevelValueStart(t, "packages");
      if (i == FIELD_TOO_DEEP) return Result.invalid(REASON_TOO_DEEP, 0, "packages");
      if (i == FIELD_MALFORMED) return Result.invalid(REASON_BAD_JSON, 0, "packages");
      if (i == FIELD_ABSENT) return Result.invalid(REASON_NO_PACKAGES, 0, "packages");
      if (t.charAt(i) != '[') return Result.invalid(REASON_FIELD_TYPE, 0, "packages");
      open = i;
    }
    List<String> raw = new ArrayList<>();
    int ignored = 0;
    int itemIndex = 0;
    boolean closed = false;
    // v0.1.14: in the strict object backup format the packages array must be real JSON: commas
    // are required between entries and there is no leading / duplicate / trailing comma. The
    // old scanner just skipped every ',' so a corrupt paste such as ["com.a.b" "com.c.d"] (no
    // comma) or [, "com.a.b"] was accepted and restored silently. A bare JSON string array
    // (legacy paste, strict == false) keeps the old tolerant rule.
    boolean needValue = true;
    int i = open + 1;
    while (i < t.length()) {
      char c = t.charAt(i);
      if (isJsonWs(c)) {
        i++;
        continue;
      }
      if (c == ']') {
        if (strict && needValue && itemIndex > 0) {
          return Result.invalid(REASON_BAD_JSON, ignored, "packages");
        }
        closed = true;
        break;
      }
      if (c == ',') {
        if (strict && needValue) {
          return Result.invalid(REASON_BAD_JSON, ignored, "packages");
        }
        i++;
        needValue = true;
        continue;
      }
      if (strict && !needValue) {
        return Result.invalid(REASON_BAD_JSON, ignored, "packages");
      }
      if (c == '"') {
        int end = stringEnd(t, i);
        if (end < 0) return Result.invalid(REASON_BAD_JSON, ignored, "packages[" + itemIndex + "]");
        String entry = unescape(t.substring(i + 1, end));
        // v0.1.11: invalid package names keep the tolerant rule (skipped and counted in
        // Result.ignored, valid entries still listed); the validation is the stricter
        // TrackerApps.isValidPackage() rule applied below and the whole result stays empty when
        // nothing valid remains, so a rejected restore never overwrites anything partially.
        raw.add(entry);
        itemIndex++;
        needValue = false;
        i = end + 1;
        continue;
      }
      // A non-string element (number, object, array, true/false/null): scan it to the next
      // separator at this level. v0.0.9 audit: a nested element deeper than MAX_JSON_DEPTH (for
      // example 100k nested arrays) is refused as too_deep right away. v0.1.11: in a strict
      // object backup a non-string entry is a field-type rejection naming the entry index.
      int depth = 0;
      int start = i;
      while (i < t.length()) {
        char ch = t.charAt(i);
        if (ch == '[' || ch == '{') {
          depth++;
          if (depth > MAX_JSON_DEPTH) return Result.invalid(REASON_TOO_DEEP, ignored, "packages[" + itemIndex + "]");
        } else if (ch == ']' || ch == '}') {
          if (depth == 0) break;
          depth--;
        } else if (ch == ',' && depth == 0) {
          break;
        } else if (ch == '"') {
          int end = stringEnd(t, i);
          if (end < 0) return Result.invalid(REASON_BAD_JSON, ignored, "packages[" + itemIndex + "]");
          i = end;
        }
        i++;
      }
      if (i == start) return Result.invalid(REASON_BAD_JSON, ignored, "packages[" + itemIndex + "]"); // stuck on an unexpected '}' etc.
      if (strict) {
        return Result.invalid(REASON_FIELD_TYPE, ignored, "packages[" + itemIndex + "]");
      }
      ignored++;
      itemIndex++;
      needValue = false;
    }
    if (!closed) return Result.invalid(REASON_BAD_JSON, ignored, "packages");
    if (raw.isEmpty() && ignored == 0) return Result.invalid(REASON_EMPTY_LIST, 0, "packages");
    List<String> out = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    for (String s : raw) {
      // v0.0.6 audit: a control character inside an entry (for example "com.a.b\u0000") is a
      // corrupt paste — reject it instead of letting trim() silently repair it into a valid name.
      if (hasControlChar(s)) {
        ignored++;
        continue;
      }
      String p = trimEntry(s);
      if (p.startsWith("package:")) p = p.substring("package:".length()).trim();
      if (!TrackerApps.isValidPackage(p)) {
        ignored++;
        continue;
      }
      if (seen.add(p)) {
        out.add(p);
        if (out.size() > MAX_PACKAGES) return Result.invalid(REASON_TOO_MANY, ignored, "packages");
      }
    }
    if (out.isEmpty()) {
      return Result.invalid(
          ignored > 0 ? REASON_NO_VALID_PACKAGES : REASON_EMPTY_LIST, ignored, "packages");
    }
    return Result.ok(out, ignored, exportedAt);
  }

  /**
   * v0.2.6: strict parser for a {@code selected_apps} array — each element must be a JSON object
   * whose {@code package} is a string passing {@link TrackerApps#isValidPackage(String)} and whose
   * optional {@code name} is a string (cleaned to one bounded line). Invalid entries (bad package,
   * wrong field type, non-object element) are skipped and counted in {@code ignored}; structural
   * JSON errors reject the whole document with the failing {@code apps} field. Duplicates collapse
   * in order. No field other than package and name is read, so settings or results cannot ride in.
   */
  private static Result parseSelectionArray(String t, int open, String exportedAt) {
    List<String> packages = new ArrayList<>();
    List<String> names = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    int ignored = 0;
    int itemIndex = 0;
    boolean needValue = true;
    boolean closed = false;
    int i = open + 1;
    int n = t.length();
    while (i < n) {
      char c = t.charAt(i);
      if (isJsonWs(c)) {
        i++;
        continue;
      }
      if (c == ']') {
        if (needValue && itemIndex > 0) return Result.invalid(REASON_BAD_JSON, ignored, "apps");
        closed = true;
        break;
      }
      if (c == ',') {
        if (needValue) return Result.invalid(REASON_BAD_JSON, ignored, "apps");
        i++;
        needValue = true;
        continue;
      }
      if (!needValue) return Result.invalid(REASON_BAD_JSON, ignored, "apps");
      if (c != '{') {
        // v0.2.6: a selection entry must be an object; anything else is a wrong entry type.
        return Result.invalid(REASON_FIELD_TYPE, ignored, "apps[" + itemIndex + "]");
      }
      int end = skipValue(t, i, MAX_JSON_DEPTH);
      if (end == FIELD_TOO_DEEP) {
        return Result.invalid(REASON_TOO_DEEP, ignored, "apps[" + itemIndex + "]");
      }
      if (end < 0) return Result.invalid(REASON_BAD_JSON, ignored, "apps[" + itemIndex + "]");
      String obj = t.substring(i, end);
      if (strictObjectStructure(obj) != 0) {
        return Result.invalid(REASON_BAD_JSON, ignored, "apps[" + itemIndex + "]");
      }
      String pkgRaw = "";
      boolean pkgIsString = false;
      int vp = topLevelValueStart(obj, "package");
      if (vp >= 0) {
        if (obj.charAt(vp) != '"') {
          ignored++;
          itemIndex++;
          needValue = false;
          i = end;
          continue;
        }
        pkgIsString = true;
        pkgRaw = stringFieldAt(obj, vp);
      }
      String nameRaw = "";
      int vn = topLevelValueStart(obj, "name");
      if (vn >= 0 && obj.charAt(vn) == '"') nameRaw = stringFieldAt(obj, vn);
      itemIndex++;
      needValue = false;
      i = end;
      if (!pkgIsString || hasControlChar(pkgRaw)) {
        ignored++;
        continue;
      }
      String p = trimEntry(pkgRaw);
      if (!TrackerApps.isValidPackage(p)) {
        ignored++;
        continue;
      }
      if (seen.add(p)) {
        packages.add(p);
        names.add(cleanSelectionName(nameRaw));
        if (packages.size() > MAX_PACKAGES) {
          return Result.invalid(REASON_TOO_MANY, ignored, "apps");
        }
      }
    }
    if (!closed) return Result.invalid(REASON_BAD_JSON, ignored, "apps");
    if (packages.isEmpty()) {
      return Result.invalid(
          ignored > 0 ? REASON_NO_VALID_PACKAGES : REASON_EMPTY_LIST, ignored, "apps");
    }
    return Result.okSelection(packages, names, ignored, exportedAt);
  }

  /**
   * v0.1.11: reads a schema/version field strictly. Returns {@link #REASON_FIELD_TYPE} when the
   * value is a JSON boolean/null/object/array (a wrong type); a quoted or bare token is returned
   * in {@code out[0]} for {@link #parseSchemaVersion(String)} so non-numeric strings stay an
   * unsupported-schema rejection like before.
   */
  private static String scanVersionField(String t, String name, String[] out) {
    int v = topLevelValueStart(t, name);
    if (v == FIELD_MALFORMED) return REASON_BAD_JSON;
    if (v == FIELD_TOO_DEEP) return REASON_TOO_DEEP;
    if (v == FIELD_ABSENT) {
      out[0] = null;
      return REASON_OK;
    }
    char c = t.charAt(v);
    if (c == '{' || c == '[') {
      out[0] = null;
      return REASON_FIELD_TYPE;
    }
    if (c == '"') {
      out[0] = stringFieldAt(t, v);
      return REASON_OK;
    }
    int p = v;
    while (p < t.length()) {
      char ch = t.charAt(p);
      if (ch == ',' || ch == '}' || ch == ']' || isJsonWs(ch)) break;
      p++;
    }
    String tok = t.substring(v, p).trim();
    if ("true".equals(tok) || "false".equals(tok) || "null".equals(tok)) {
      out[0] = null;
      return REASON_FIELD_TYPE;
    }
    out[0] = tok;
    return REASON_OK;
  }

  /**
   * Parses a schema/legacy version scalar: plain ASCII digits only (quoted or bare), else -1.
   * v0.1.5 audit: the ASCII range check rejects full-width (U+FF10–U+FF19) and Arabic-Indic
   * (U+0660–U+0669) digits that {@code Character.isDigit} / {@code Integer.parseInt} would accept.
   */
  private static int parseSchemaVersion(String token) {
    if (token == null) return -1;
    String s = token.trim();
    if (s.isEmpty() || s.length() > 6) return -1;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < '0' || c > '9') return -1;
    }
    try {
      return Integer.parseInt(s);
    } catch (NumberFormatException e) {
      return -1;
    }
  }

  /**
   * v0.0.9 audit: index of the value of the FIRST top-level member named {@code name} in the JSON
   * object {@code t}, skipping nested objects/arrays and strings — a key that merely appears
   * inside a nested object (for example {@code {"meta":{"app":"X"},"app":"PadGuard"}}) is never
   * read. Returns a non-negative start index, {@link #FIELD_ABSENT} when the object has no such
   * top-level member, {@link #FIELD_MALFORMED} when a member is malformed (unterminated string,
   * missing ':' or missing value) and {@link #FIELD_TOO_DEEP} when a skipped value nests deeper
   * than {@link #MAX_JSON_DEPTH}. A duplicated key resolves to its first occurrence.
   */
  private static int topLevelValueStart(String t, String name) {
    int n = t.length();
    if (n == 0 || t.charAt(0) != '{') return FIELD_MALFORMED;
    int i = 1;
    while (i < n) {
      while (i < n && (isJsonWs(t.charAt(i)) || t.charAt(i) == ',')) i++;
      if (i >= n) return FIELD_MALFORMED; // unterminated object
      char c = t.charAt(i);
      if (c == '}') return FIELD_ABSENT;
      if (c != '"') return FIELD_MALFORMED;
      int keyEnd = stringEnd(t, i);
      if (keyEnd < 0) return FIELD_MALFORMED;
      String key = unescape(t.substring(i + 1, keyEnd));
      i = keyEnd + 1;
      while (i < n && isJsonWs(t.charAt(i))) i++;
      if (i >= n || t.charAt(i) != ':') return FIELD_MALFORMED;
      i++;
      while (i < n && isJsonWs(t.charAt(i))) i++;
      if (i >= n) return FIELD_MALFORMED;
      if (name.equals(key)) return i;
      int next = skipValue(t, i, MAX_JSON_DEPTH);
      if (next == FIELD_TOO_DEEP) return FIELD_TOO_DEEP;
      if (next < 0) return FIELD_MALFORMED;
      i = next;
    }
    return FIELD_MALFORMED;
  }

  /**
   * Index just past the JSON value starting at {@code i}; {@link #FIELD_MALFORMED} when it is not
   * a closed value, {@link #FIELD_TOO_DEEP} when nested containers exceed {@code maxDepth}.
   */
  private static int skipValue(String t, int i, int maxDepth) {
    int n = t.length();
    if (i >= n) return FIELD_MALFORMED;
    char c = t.charAt(i);
    if (c == '"') {
      int end = stringEnd(t, i);
      return end < 0 ? FIELD_MALFORMED : end + 1;
    }
    if (c == '{' || c == '[') {
      int depth = 0;
      int p = i;
      while (p < n) {
        char ch = t.charAt(p);
        if (ch == '"') {
          int end = stringEnd(t, p);
          if (end < 0) return FIELD_MALFORMED;
          p = end + 1;
          continue;
        }
        if (ch == '{' || ch == '[') {
          depth++;
          if (depth > maxDepth) return FIELD_TOO_DEEP;
        } else if (ch == '}' || ch == ']') {
          depth--;
          if (depth == 0) return p + 1;
          if (depth < 0) return FIELD_MALFORMED;
        }
        p++;
      }
      return FIELD_MALFORMED;
    }
    int p = i;
    while (p < n) {
      char ch = t.charAt(p);
      if (ch == ',' || ch == '}' || ch == ']' || isJsonWs(ch)) break;
      p++;
    }
    if (p == i) return FIELD_MALFORMED;
    // v0.1.16 audit: a bare scalar value in the official object backup must be real JSON — a
    // string (handled above), true / false / null, or a strict RFC 8259 number. The old scanner
    // accepted any bare token ({"packages":[], "x": hello}, NaN, True) and Java-float numbers
    // such as 01, -01, 1. or -.5, so a non-JSON paste could still pass the strict member grammar.
    if (!isJsonScalar(t, i, p)) return FIELD_MALFORMED;
    return p;
  }

  /** True for a bare JSON literal (true / false / null) or a strict RFC 8259 number token. */
  private static boolean isJsonScalar(String t, int from, int to) {
    int len = to - from;
    if (len == 4 && t.regionMatches(from, "true", 0, 4)) return true;
    if (len == 5 && t.regionMatches(from, "false", 0, 5)) return true;
    if (len == 4 && t.regionMatches(from, "null", 0, 4)) return true;
    return isJsonNumber(t, from, to);
  }

  /** RFC 8259 number grammar ({@code [minus] int [frac] [exp]}) over {@code t[from, to)}. */
  private static boolean isJsonNumber(String t, int from, int to) {
    int i = from;
    if (i < to && t.charAt(i) == '-') i++;
    if (i >= to) return false;
    char first = t.charAt(i);
    if (first == '0') {
      i++;
    } else if (first >= '1' && first <= '9') {
      i++;
      while (i < to && t.charAt(i) >= '0' && t.charAt(i) <= '9') i++;
    } else {
      return false;
    }
    if (i < to && t.charAt(i) == '.') {
      i++;
      if (i >= to || t.charAt(i) < '0' || t.charAt(i) > '9') return false;
      while (i < to && t.charAt(i) >= '0' && t.charAt(i) <= '9') i++;
    }
    if (i < to && (t.charAt(i) == 'e' || t.charAt(i) == 'E')) {
      i++;
      if (i < to && (t.charAt(i) == '+' || t.charAt(i) == '-')) i++;
      if (i >= to || t.charAt(i) < '0' || t.charAt(i) > '9') return false;
      while (i < to && t.charAt(i) >= '0' && t.charAt(i) <= '9') i++;
    }
    return i == to;
  }

  /** String value at a value start (from {@link #topLevelValueStart}); "" when not a closed string. */
  private static String stringFieldAt(String t, int v) {
    if (t.charAt(v) != '"') return "";
    int end = stringEnd(t, v);
    if (end < 0) return "";
    return unescape(t.substring(v + 1, end));
  }

  /**
   * Reads one top-level string field into {@code out[0]} (null when absent). Returns
   * {@link #REASON_OK}, {@link #REASON_BAD_JSON} or {@link #REASON_TOO_DEEP}.
   */
  private static String scanStringField(String t, String name, String[] out) {
    int v = topLevelValueStart(t, name);
    if (v == FIELD_MALFORMED) return REASON_BAD_JSON;
    if (v == FIELD_TOO_DEEP) return REASON_TOO_DEEP;
    out[0] = v == FIELD_ABSENT ? null : stringFieldAt(t, v);
    return REASON_OK;
  }

  /**
   * Reads one top-level bare-or-quoted scalar field into {@code out[0]} (null when absent).
   * Returns {@link #REASON_OK}, {@link #REASON_BAD_JSON} or {@link #REASON_TOO_DEEP}.
   */
  private static String scanScalarField(String t, String name, String[] out) {
    int v = topLevelValueStart(t, name);
    if (v == FIELD_MALFORMED) return REASON_BAD_JSON;
    if (v == FIELD_TOO_DEEP) return REASON_TOO_DEEP;
    if (v == FIELD_ABSENT) {
      out[0] = null;
      return REASON_OK;
    }
    if (t.charAt(v) == '"') {
      out[0] = stringFieldAt(t, v);
      return REASON_OK;
    }
    int p = v;
    while (p < t.length()) {
      char ch = t.charAt(p);
      if (ch == ',' || ch == '}' || ch == ']' || isJsonWs(ch)) break;
      p++;
    }
    out[0] = t.substring(v, p);
    return REASON_OK;
  }

  /**
   * Keeps the exportedAt meta value only when it is a well-formed ISO-8601 date/time, bounded to
   * 40 chars. v0.0.6: a control character (even a trailing newline) rejects the whole value
   * instead of being trimmed away into something that looks clean.
   *
   * <p>v0.1.13: the character check alone accepted any run of letters, digits and {@code +-:.} —
   * a pasted backup with {@code "exportedAt":"hello"} or {@code "2026-99-99"} showed that junk as
   * the backup time in the restore dialog. Now the value must parse as {@code YYYY-MM-DD} with an
   * optional {@code THH:MM[:SS[.fff]]} time and {@code Z} / {@code ±HH:MM} offset, with real
   * calendar ranges (month 1–12, a day that exists in that month incl. leap years, hour 0–23…).
   * A malformed value is dropped (packages still restore) exactly like an unsafe one.
   */
  static String sanitizeTimestamp(String value) {
    if (value == null) return "";
    if (hasControlChar(value)) return "";
    String t = value.trim();
    if (t.isEmpty() || t.length() > 40) return "";
    if (!isIsoTimestamp(t)) return "";
    return t;
  }

  /**
   * v0.1.13: true when {@code t} is a well-formed ISO-8601 date/time (date only, or date + time +
   * optional fraction and zone offset). Pure ASCII digits/separators; ranges are validated.
   */
  static boolean isIsoTimestamp(String t) {
    if (t == null) return false;
    int n = t.length();
    if (n < 10) return false;
    int year = digits(t, 0, 4);
    if (year < 0 || t.charAt(4) != '-') return false;
    int month = digits(t, 5, 2);
    if (month < 0 || t.charAt(7) != '-') return false;
    int day = digits(t, 8, 2);
    if (day < 0 || month < 1 || month > 12 || day < 1 || day > daysInMonth(year, month)) {
      return false;
    }
    if (n == 10) return true;
    char sep = t.charAt(10);
    if (sep != 'T' && sep != 't' && sep != ' ') return false;
    if (n < 16) return false;
    int hour = digits(t, 11, 2);
    if (hour < 0 || hour > 23 || t.charAt(13) != ':') return false;
    int minute = digits(t, 14, 2);
    if (minute < 0 || minute > 59) return false;
    int p = 16;
    // v0.1.14: a fractional part is only valid after seconds (the documented
    // THH:MM[:SS[.fff]] grammar). The old code accepted "2026-12-26T04:30.5Z" (fraction on
    // minutes, no seconds), which is not a valid RFC 3339 / ISO exportedAt value.
    boolean hasSeconds = false;
    if (p < n && t.charAt(p) == ':') {
      if (p + 3 > n) return false;
      int second = digits(t, p + 1, 2);
      if (second < 0 || second > 60) return false;
      p += 3;
      hasSeconds = true;
    }
    if (hasSeconds && p < n && t.charAt(p) == '.') {
      int q = p + 1;
      while (q < n && t.charAt(q) >= '0' && t.charAt(q) <= '9') q++;
      if (q == p + 1) return false;
      p = q;
    }
    if (p == n) return true;
    char z = t.charAt(p);
    if (z == 'Z' || z == 'z') return p + 1 == n;
    if (z != '+' && z != '-') return false;
    // v0.1.14: real UTC offsets span -12:00 .. +14:00 (ISO 8601 / IANA zones). The old check
    // accepted any hour up to 23, so junk like "+23:59" was shown as the backup time.
    if (p + 6 <= n && t.charAt(p + 3) == ':') {
      int oh = digits(t, p + 1, 2);
      int om = digits(t, p + 4, 2);
      return validOffset(oh, om) && p + 6 == n;
    }
    if (p + 5 <= n) {
      int oh = digits(t, p + 1, 2);
      int om = digits(t, p + 3, 2);
      return validOffset(oh, om) && p + 5 == n;
    }
    return false;
  }

  /** v0.1.14: true for a real numeric zone offset: 00:00 .. 13:59, or exactly 14:00. */
  private static boolean validOffset(int oh, int om) {
    if (oh < 0 || om < 0 || om > 59) return false;
    return oh < 14 || (oh == 14 && om == 0);
  }

  /** v0.1.13: value of {@code count} ASCII digits at {@code at}, or -1 when any char is not one. */
  private static int digits(String t, int at, int count) {
    if (at < 0 || at + count > t.length()) return -1;
    int v = 0;
    for (int i = 0; i < count; i++) {
      char c = t.charAt(at + i);
      if (c < '0' || c > '9') return -1;
      v = v * 10 + (c - '0');
    }
    return v;
  }

  /** v0.1.13: days in a Gregorian month (leap years included for February). */
  private static int daysInMonth(int year, int month) {
    switch (month) {
      case 1:
      case 3:
      case 5:
      case 7:
      case 8:
      case 10:
      case 12:
        return 31;
      case 4:
      case 6:
      case 9:
      case 11:
        return 30;
      case 2:
        return ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) ? 29 : 28;
      default:
        return 0;
    }
  }

  /**
   * v0.1.15 audit: strict JSON object member grammar for the official backup format. Returns 0
   * when {@code t} is one well-formed object (comma-separated members, no trailing comma) —
   * bytes after its closing brace are ignored as before; {@link #FIELD_TOO_DEEP} when a nested
   * value exceeds {@link #MAX_JSON_DEPTH}; {@link #FIELD_MALFORMED} otherwise. Duplicate keys
   * are allowed (the field readers use the first one).
   */
  private static int strictObjectStructure(String t) {
    int n = t.length();
    if (n < 2 || t.charAt(0) != '{') return FIELD_MALFORMED;
    int i = 1;
    while (i < n && isJsonWs(t.charAt(i))) i++;
    if (i < n && t.charAt(i) == '}') return 0;
    while (i < n) {
      if (t.charAt(i) != '"') return FIELD_MALFORMED;
      int keyEnd = stringEnd(t, i);
      if (keyEnd < 0) return FIELD_MALFORMED;
      i = keyEnd + 1;
      while (i < n && isJsonWs(t.charAt(i))) i++;
      if (i >= n || t.charAt(i) != ':') return FIELD_MALFORMED;
      i++;
      while (i < n && isJsonWs(t.charAt(i))) i++;
      if (i >= n) return FIELD_MALFORMED;
      int next = skipValue(t, i, MAX_JSON_DEPTH);
      if (next == FIELD_TOO_DEEP) return FIELD_TOO_DEEP;
      if (next < 0) return FIELD_MALFORMED;
      i = next;
      while (i < n && isJsonWs(t.charAt(i))) i++;
      if (i >= n) return FIELD_MALFORMED;
      char c = t.charAt(i);
      if (c == ',') {
        i++;
        while (i < n && isJsonWs(t.charAt(i))) i++;
        // trailing comma (or a comma before the end of the input) is not valid JSON
        if (i >= n || t.charAt(i) == '}') return FIELD_MALFORMED;
        continue;
      }
      if (c == '}') return 0;
      return FIELD_MALFORMED; // missing comma between members
    }
    return FIELD_MALFORMED;
  }

  /**
   * True when the JSON object starting at {@code t.charAt(0) == '{'} has its matching closing
   * brace (braces inside strings and escaped characters are ignored). v0.0.6.
   */
  private static boolean objectClosed(String t) {
    int depth = 0;
    boolean inString = false;
    for (int i = 0; i < t.length(); i++) {
      char c = t.charAt(i);
      if (inString) {
        if (c == '\\') {
          i++;
          continue;
        }
        if (c == '"') inString = false;
        continue;
      }
      if (c == '"') {
        inString = true;
      } else if (c == '{') {
        depth++;
      } else if (c == '}') {
        depth--;
        if (depth == 0) return true;
        if (depth < 0) return false;
      }
    }
    return false;
  }

  /** Index of the closing quote of the JSON string starting at {@code quote}, or -1. */
  private static int stringEnd(String t, int quote) {
    int i = quote + 1;
    while (i < t.length()) {
      char c = t.charAt(i);
      if (c == '\\') {
        // v0.0.6 audit: JSON has no raw line continuation — a backslash immediately before a
        // newline makes the string (and the document) malformed instead of swallowing the line.
        if (i + 1 >= t.length()) return -1;
        char e = t.charAt(i + 1);
        if (isLineBreak(e)) return -1;
        i += 2;
        continue;
      }
      if (c == '"') return i;
      // v0.1.4: a raw line break inside a string (LF, CR, U+2028, U+2029, U+0085) is malformed —
      // a document that uses a Unicode separator to fake its line structure is rejected, never
      // silently read as one long line.
      if (isLineBreak(c)) return -1;
      i++;
    }
    return -1;
  }

  private static String unescape(String s) {
    if (s.indexOf('\\') < 0) return s;
    StringBuilder sb = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '\\' && i + 1 < s.length()) {
        char e = s.charAt(++i);
        switch (e) {
          case 'n':
            sb.append('\n');
            break;
          case 'r':
            sb.append('\r');
            break;
          case 't':
            sb.append('\t');
            break;
          case 'u':
            // v0.1.5 audit: a \\u escape is exactly four ASCII hex digits. Integer.parseInt(…, 16)
            // accepts any Unicode digit through Character.digit — full-width '０'–'９' and
            // Arabic-Indic '٠'–'٩' included — so "\\u００６３" or "\\u٠٠٣٢" used to decode to 'c'
            // / '2' and slip a non-JSON escape past the package/schema checks. Anything but four
            // ASCII hex digits is left as a literal 'u' (the following chars stay in place, so a
            // package or schema value containing it fails validation instead of being repaired).
            if (i + 4 < s.length() && isAsciiHex4(s, i + 1)) {
              sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
              i += 4;
            } else {
              sb.append(e);
            }
            break;
          default:
            sb.append(e);
        }
      } else {
        sb.append(c);
      }
    }
    return sb.toString();
  }

  /** v0.1.5: true when {@code s[at..at+4)} are four ASCII hex digits ([0-9a-fA-F]). */
  private static boolean isAsciiHex4(String s, int at) {
    for (int i = 0; i < 4; i++) {
      char c = s.charAt(at + i);
      boolean hex =
          (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
      if (!hex) return false;
    }
    return true;
  }

  /** True when the text contains an ASCII control character (U+0000–U+001F or U+007F). v0.0.6. */
  private static boolean hasControlChar(String s) {
    if (s == null) return false;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < 0x20 || c == 0x7F) return true;
      // v0.1.4: Unicode line breaks are folded/rejected like CR/LF so no entry or timestamp can
      // carry a line break that a viewer or chat app would draw as a new line.
      if (c == '\u0085' || c == '\u2028' || c == '\u2029') return true;
    }
    return false;
  }

  /** v0.1.4: a line break character in pasted JSON text (CR, LF, U+0085, U+2028, U+2029). */
  private static boolean isLineBreak(char c) {
    return c == '\n' || c == '\r' || c == '\u0085' || c == '\u2028' || c == '\u2029';
  }

  // ---------------------------------------------------------------- plain text

  private static Result parsePlain(String t) {
    List<String> out = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    int ignored = 0;
    StringBuilder token = new StringBuilder();
    int n = t.length();
    for (int i = 0; i <= n; i++) {
      char c = i < n ? t.charAt(i) : '\0';
      if (i < n && !isPlainSeparator(c)) {
        token.append(c);
        continue;
      }
      if (token.length() == 0) continue;
      String raw = token.toString();
      token.setLength(0);
      String p = trimEntry(raw);
      // v0.0.6 audit: "package: com.foo" (a space after the prefix) splits into a bare
      // "package:" token plus the name — the bare prefix is not a bad entry and must not be
      // counted as ignored.
      if (p.isEmpty() || "package:".equals(p)) continue;
      if (hasControlChar(raw)) {
        ignored++;
        continue;
      }
      if (p.startsWith("package:")) p = p.substring("package:".length()).trim();
      if (!TrackerApps.isValidPackage(p)) {
        ignored++;
        continue;
      }
      if (seen.add(p)) {
        out.add(p);
        if (out.size() > MAX_PACKAGES) return Result.invalid(REASON_TOO_MANY, ignored, "packages");
      }
    }
    if (out.isEmpty()) {
      return Result.invalid(ignored > 0 ? REASON_NO_VALID_PACKAGES : REASON_EMPTY, ignored);
    }
    return Result.ok(out, ignored, "");
  }

  /**
   * v0.1.2 audit: whitespace in the JSON scanners also includes a stray U+FEFF byte-order mark.
   * A file that went through an editor or a concatenation tool can carry a BOM inside the
   * document ({@code {\uFEFF"packages":…}} or after a comma); v0.1.0 rejected that as bad_json
   * even though a BOM at the start or end of the text was already ignored.
   */
  private static boolean isJsonWs(char c) {
    return Character.isWhitespace(c) || c == '\uFEFF' || c == '\u0085';
  }

  /** Trims whitespace and stray U+FEFF around an entry (v0.1.2). */
  private static String trimEntry(String s) {
    if (s == null) return "";
    int a = 0;
    int b = s.length();
    while (a < b && isJsonWs(s.charAt(a))) a++;
    while (b > a && isJsonWs(s.charAt(b - 1))) b--;
    return s.substring(a, b);
  }

  /**
   * v0.0.7 audit (Unicode): plain package lists pasted from Korean/Chinese/Japanese pages or
   * chat apps can be separated by Unicode whitespace (ideographic space U+3000, NBSP) or CJK
   * list separators (、 U+3001, ， U+FF0C, ； U+FF1B) and carry zero-width spaces (U+200B).
   * All of them count as separators instead of gluing two package names into one invalid token.
   */
  private static boolean isPlainSeparator(char c) {
    return Character.isWhitespace(c)
        || c == ','
        || c == ';'
        || c == '\u0085'
        || c == '\u2028'
        || c == '\u2029'
        || c == '\u00A0'
        || c == '\uFEFF'
        || c == '\u200B'
        || c == '\uFF0C'
        || c == '\uFF1B'
        || c == '\u3001';
  }
}
