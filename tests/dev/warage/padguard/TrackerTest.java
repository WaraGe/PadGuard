// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for the notification guard's tracked-app model (TrackerApps) and
// the safe ColorOS settings-jump fallback catalogue (SettingsJumps).
package dev.warage.padguard;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TrackerTest {
  private static int checks = 0;

  public static void main(String[] args) throws Exception {
    suggestions();
    packageValidation();
    parseAndSerialize();
    crud();
    defaults();
    attentionOrder();
    attentionRemoveMapping();
    notificationRules();
    backup();
    backupAudit();
    v0113Audit();
    batteryWhitelist();
    v007Audit();
    v008Audit();
    v009Audit();
    v010Audit();
    v012Audit();
    v013Audit();
    v014Audit();
    v015Audit();
    v016Audit();
    v017Audit();
    v018Audit();
    v019Audit();
    v0111Audit();
    v0114Audit();
    v0115Audit();
    v0116Audit();
    v0117Audit();
    v0118Audit();
    v0119Audit();
    v020Audit();
    jumpPlans();
    jumpComponents();
    sourceContracts();
    v026SelectionList();
    System.out.println("PASS: Tracker + SettingsJumps JVM tests (" + checks + " checks)");
  }

  private static void suggestions() {
    String[] want = {"com.kakao.talk", "com.sampleapp", "com.google.android.gm",
        "dev.warage.padcts", "dev.warage.nextstop", "dev.warage.padlink", "dev.idroid.panel"};
    eq(7, TrackerApps.SUGGESTIONS.length, "seven suggested packages");
    for (int i = 0; i < want.length; i++) {
      eq(want[i], TrackerApps.SUGGESTIONS[i], "suggestion #" + i);
      check(TrackerApps.isValidPackage(want[i]), "suggestion is a valid package: " + want[i]);
      check(TrackerApps.isSuggestion(want[i]), "isSuggestion: " + want[i]);
    }
    check(!TrackerApps.isSuggestion("com.example.other"), "unknown is not a suggestion");
    check(!TrackerApps.isSuggestion(null), "null is not a suggestion");
    eq("ui", TrackerApps.PREFS, "prefs file");
    eq("tracked_apps", TrackerApps.KEY, "prefs key");
    eq("\n", TrackerApps.SEPARATOR, "newline separator");
    check(Lang.hasKey("notify_not_installed"), "not installed label key exists");
  }

  private static void packageValidation() {
    check(TrackerApps.isValidPackage("com.kakao.talk"), "kakao");
    check(TrackerApps.isValidPackage("com.sampleapp"), "sampleapp");
    check(TrackerApps.isValidPackage("a.b"), "short two-segment package");
    check(TrackerApps.isValidPackage("com.foo_bar.baz2"), "underscore + digit segments");
    check(!TrackerApps.isValidPackage(null), "null");
    check(!TrackerApps.isValidPackage(""), "empty");
    check(!TrackerApps.isValidPackage("com"), "one segment");
    check(!TrackerApps.isValidPackage(".com.foo"), "leading dot");
    check(!TrackerApps.isValidPackage("com.foo."), "trailing dot");
    check(!TrackerApps.isValidPackage("com..foo"), "empty segment");
    check(!TrackerApps.isValidPackage("com.foo bar"), "space");
    check(!TrackerApps.isValidPackage("com.foo-bar"), "hyphen");
    check(!TrackerApps.isValidPackage("1com.foo"), "segment starting with digit");
    check(!TrackerApps.isValidPackage(" com.foo"), "leading space");
    check(!TrackerApps.isValidPackage("com.foo\n"), "trailing newline");
    check(!TrackerApps.isValidPackage("com/" + "foo"), "slash");
  }

  private static void parseAndSerialize() {
    check(TrackerApps.parse(null).isEmpty(), "parse null -> empty");
    check(TrackerApps.parse("").isEmpty(), "parse empty -> empty");
    List<String> p = TrackerApps.parse("com.kakao.talk\ncom.sampleapp");
    eq(2, p.size(), "two packages parsed");
    eq("com.kakao.talk", p.get(0), "order preserved 1");
    eq("com.sampleapp", p.get(1), "order preserved 2");

    p = TrackerApps.parse("  com.kakao.talk  \r\n\ncom.sampleapp\ncom.kakao.talk\nbad\ncom.sampleapp\n");
    eq(2, p.size(), "trims, drops blanks/invalid, dedupes");
    eq("com.kakao.talk", p.get(0), "first stays first");
    eq("com.sampleapp", p.get(1), "second stays second");

    eq("", TrackerApps.serialize(null), "serialize null -> empty");
    eq("", TrackerApps.serialize(Collections.<String>emptyList()), "serialize empty");
    eq("com.kakao.talk\ncom.sampleapp",
        TrackerApps.serialize(Arrays.asList("com.kakao.talk", "com.sampleapp", "com.kakao.talk", "bad")),
        "serialize dedupes and keeps order");
    List<String> round = TrackerApps.parse(TrackerApps.serialize(Arrays.asList("com.a.b", "com.c.d")));
    eq(Arrays.asList("com.a.b", "com.c.d"), round, "serialize/parse round trip");
  }

  private static void crud() {
    List<String> base = new ArrayList<>(Arrays.asList("com.kakao.talk"));
    List<String> added = TrackerApps.add(base, "com.sampleapp");
    eq(1, base.size(), "add does not mutate the original list");
    eq(2, added.size(), "add appends");
    eq("com.sampleapp", added.get(1), "appended package");

    List<String> dup = TrackerApps.add(added, "com.kakao.talk");
    eq(2, dup.size(), "add dedupes");
    List<String> invalid = TrackerApps.add(added, "not a package");
    eq(2, invalid.size(), "add ignores invalid");
    List<String> fromNull = TrackerApps.add(null, "com.a.b");
    eq(1, fromNull.size(), "add to null list");

    List<String> removed = TrackerApps.remove(added, "com.kakao.talk");
    eq(1, removed.size(), "remove drops the package");
    eq("com.sampleapp", removed.get(0), "remaining package");
    eq(2, added.size(), "remove does not mutate the original");
    eq(2, TrackerApps.remove(added, "com.not.there").size(), "remove missing is a no-op");
    eq(0, TrackerApps.remove(null, "com.a.b").size(), "remove from null list");

    check(TrackerApps.contains(added, "com.sampleapp"), "contains true");
    check(!TrackerApps.contains(added, "com.other.app"), "contains false");
    check(!TrackerApps.contains(null, "com.sampleapp"), "contains null list");
  }

  private static void defaults() {
    List<String> installed = Arrays.asList("com.sampleapp", "dev.warage.padcts", "com.example.other",
        "com.kakao.talk");
    List<String> defaults = TrackerApps.defaultsFor(installed);
    eq(3, defaults.size(), "only installed suggestions seeded");
    eq("com.kakao.talk", defaults.get(0), "suggestion order 1");
    eq("com.sampleapp", defaults.get(1), "suggestion order 2");
    eq("dev.warage.padcts", defaults.get(2), "suggestion order 3");
    check(TrackerApps.defaultsFor(null).isEmpty(), "null installed -> empty");
    check(TrackerApps.defaultsFor(Collections.<String>emptyList()).isEmpty(), "empty installed -> empty");

    List<String> merged = TrackerApps.mergeDefaults(Arrays.asList("com.kakao.talk"), installed);
    eq(3, merged.size(), "mergeDefaults adds missing installed suggestions once");
    eq("com.kakao.talk", merged.get(0), "existing tracked apps stay first");
    eq("com.sampleapp", merged.get(1), "missing suggestion appended");
    eq("dev.warage.padcts", merged.get(2), "next missing suggestion appended");
    List<String> mergedAgain = TrackerApps.mergeDefaults(merged, installed);
    eq(3, mergedAgain.size(), "mergeDefaults is idempotent");
    eq(3, TrackerApps.mergeDefaults(null, installed).size(), "mergeDefaults from null");
  }

  /** v0.0.2: apps needing attention are drawn first without changing the saved order. */
  private static void attentionOrder() {
    List<String> list =
        Arrays.asList("com.a.one", "com.b.two", "com.c.three", "com.d.four");
    eq(
        Arrays.asList("com.c.three", "com.a.one", "com.b.two", "com.d.four"),
        TrackerApps.attentionFirst(list, Arrays.asList("com.c.three")),
        "flagged app moves to the top, the rest keep their order");
    eq(
        Arrays.asList("com.b.two", "com.d.four", "com.a.one", "com.c.three"),
        TrackerApps.attentionFirst(list, Arrays.asList("com.d.four", "com.b.two")),
        "two flagged apps keep their relative order on top");
    eq(list, TrackerApps.attentionFirst(list, Collections.emptyList()), "nothing flagged -> original order");
    eq(list, TrackerApps.attentionFirst(list, null), "null attention set -> original order");
    eq(
        list,
        TrackerApps.attentionFirst(list, Arrays.asList("com.zzz.unknown")),
        "a flagged package that is not tracked is ignored");
    eq(list, TrackerApps.attentionFirst(list, list), "all flagged -> still the original order");
    eq(
        Collections.emptyList(),
        TrackerApps.attentionFirst(Collections.emptyList(), Arrays.asList("com.a.one")),
        "empty list stays empty");
    eq(Collections.emptyList(), TrackerApps.attentionFirst(null, Arrays.asList("com.a.one")), "null list -> empty");
    eq(
        Arrays.asList("com.a.one"),
        TrackerApps.attentionFirst(Arrays.asList("com.a.one"), Arrays.asList("com.a.one")),
        "single flagged app");
    List<String> reordered = TrackerApps.attentionFirst(list, Arrays.asList("com.d.four"));
    eq(list.size(), reordered.size(), "no entry added or dropped");
    check(reordered.containsAll(list), "every tracked entry survives the re-order");
    // The saved order itself is never rewritten by the display sort.
    eq(
        list,
        TrackerApps.parse(TrackerApps.serialize(list)),
        "saved order is untouched (sorting is display only)");
  }

  /**
   * v0.0.3 audit: the attention-first visual sort must never make the delete button remove the
   * wrong app. The list rows receive the sorted package itself and removal is by package name,
   * so each displayed row maps back to that exact saved entry. Also verifies attentionFirst is
   * a true permutation (duplicates kept, nothing dropped, size preserved).
   */
  private static void attentionRemoveMapping() {
    List<String> saved =
        Arrays.asList("com.a.one", "com.b.two", "com.c.three", "com.d.four");
    List<String> attention = Arrays.asList("com.d.four"); // last saved app needs attention
    List<String> ordered = TrackerApps.attentionFirst(saved, attention);
    eq(
        Arrays.asList("com.d.four", "com.a.one", "com.b.two", "com.c.three"),
        ordered,
        "visual order puts the flagged app first");
    eq(saved.size(), ordered.size(), "sort preserves the row count");
    // Every displayed row index resolves to the same package in the saved list.
    for (int i = 0; i < ordered.size(); i++) {
      check(saved.contains(ordered.get(i)), "row " + i + " maps to a saved package");
      eq(1, Collections.frequency(saved, ordered.get(i)), "row " + i + " maps to exactly one saved entry");
    }
    // Simulate tapping the delete button on visual row 0 (the flagged app at the top):
    // MainActivity builds the row from ordered.get(i) and calls removeTracked(pkg, label), so the
    // removed package is ordered.get(0) = com.d.four, not saved.get(0) = com.a.one.
    List<String> afterRow0 = TrackerApps.remove(saved, ordered.get(0));
    eq(Arrays.asList("com.a.one", "com.b.two", "com.c.three"), afterRow0,
        "deleting visual row 0 removes the flagged app, not the first saved app");
    check(!afterRow0.contains("com.d.four") && afterRow0.contains("com.a.one"),
        "the other apps stay in their saved order after deleting the top row");
    // Deleting visual row 2 (com.b.two) removes only that package.
    List<String> afterRow2 = TrackerApps.remove(saved, ordered.get(2));
    eq(Arrays.asList("com.a.one", "com.c.three", "com.d.four"), afterRow2,
        "deleting visual row 2 removes exactly the row's package");
    // Round trip through the store keeps the saved order minus the removed package.
    List<String> reparsed = TrackerApps.parse(TrackerApps.serialize(afterRow0));
    eq(afterRow0, reparsed, "removal after a sorted display serializes back in saved order");

    // Permutation property: duplicates are kept (never dropped or duplicated), nulls dropped.
    List<String> withDup = Arrays.asList("com.a.one", "com.b.two", "com.a.one");
    eq(
        Arrays.asList("com.b.two", "com.a.one", "com.a.one"),
        TrackerApps.attentionFirst(withDup, Arrays.asList("com.b.two")),
        "duplicate saved entries are not silently dropped by the sort (v0.0.3)");
    eq(withDup, TrackerApps.attentionFirst(withDup, Collections.emptyList()),
        "duplicates keep their relative order when nothing needs attention");
    eq(
        Arrays.asList("com.b.two", "com.a.one"),
        TrackerApps.attentionFirst(Arrays.asList("com.a.one", null, "com.b.two"), Arrays.asList("com.b.two")),
        "null entries are skipped without affecting the rest");
    // All-configured: every tracked app flagged -> original order, size kept.
    eq(saved, TrackerApps.attentionFirst(saved, saved), "all configured keeps the original order");
    // Unknown state: a flagged package that is not tracked is ignored.
    eq(saved, TrackerApps.attentionFirst(saved, Arrays.asList("com.ghost.app")),
        "unknown flagged package does not enter the list");

    // Source contract: rows are built with the sorted package (never a saved index) and the
    // remove button captures that package.
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("addTrackedAppRow(card, s.rows.get(i), i == 0)"),
        "list rows are built from the sorted package (v0.2.0: the matched rows of the filter summary)");
    check(main.contains("() -> removeTracked(pkg, label)"),
        "the remove button captures the row's package name");
    check(!main.contains("tracked.remove(") && !main.contains("ordered.remove("),
        "no index-based removal on the saved or sorted list");
    check(main.contains("tracked = TrackerApps.remove(tracked, pkg);"),
        "removal goes through TrackerApps.remove by package name");
  }

  /**
   * v0.1.11 audit: strict backup validation — field-type rejections naming the failing field,
   * package-count cap, size/depth guards, clear rejection messages, and zero partial import on
   * every rejection.
   */
  private static void v0111Audit() {
    eq(10000, TrackerBackup.MAX_PACKAGES, "MAX_PACKAGES is 10000");
    eq("field_type", TrackerBackup.REASON_FIELD_TYPE, "REASON_FIELD_TYPE code");
    eq("too_many", TrackerBackup.REASON_TOO_MANY, "REASON_TOO_MANY code");
    eq("backup_invalid_field_type", TrackerBackup.reasonKey(TrackerBackup.REASON_FIELD_TYPE),
        "field_type reason lang key");
    eq("backup_invalid_too_many", TrackerBackup.reasonKey(TrackerBackup.REASON_TOO_MANY),
        "too_many reason lang key");

    // ---- 1. strict field types: wrong JSON type names the failing field, zero packages returned
    String[][] wrongTypes = {
      {"{\"app\":123,\"packages\":[\"com.a.b\"]}", "app"},
      {"{\"app\":null,\"packages\":[\"com.a.b\"]}", "app"},
      {"{\"type\":[\"tracked_apps\"],\"packages\":[\"com.a.b\"]}", "type"},
      {"{\"exportedAt\":123,\"packages\":[\"com.a.b\"]}", "exportedAt"},
      {"{\"exportedAt\":{\"x\":1},\"packages\":[\"com.a.b\"]}", "exportedAt"},
      {"{\"schema\":null,\"packages\":[\"com.a.b\"]}", "schema"},
      {"{\"schema\":true,\"packages\":[\"com.a.b\"]}", "schema"},
      {"{\"schema\":{\"v\":2},\"packages\":[\"com.a.b\"]}", "schema"},
      {"{\"schema\":[2],\"packages\":[\"com.a.b\"]}", "schema"},
      {"{\"version\":false,\"packages\":[\"com.a.b\"]}", "version"},
      {"{\"version\":null,\"packages\":[\"com.a.b\"]}", "version"},
      {"{\"packages\":\"com.a.b\"}", "packages"},
      {"{\"packages\":{\"a\":\"com.a.b\"}}", "packages"},
      {"{\"packages\":[\"com.a.b\", 12]}", "packages[1]"},
      {"{\"packages\":[null, \"com.a.b\"]}", "packages[0]"},
      {"{\"packages\":[true]}", "packages[0]"}
    };
    for (String[] c : wrongTypes) {
      TrackerBackup.Result r = TrackerBackup.parse(c[0]);
      check(!r.valid && TrackerBackup.REASON_FIELD_TYPE.equals(r.reason) && c[1].equals(r.field)
              && r.packages.isEmpty(),
          "wrong JSON type rejected as field_type naming " + c[1] + ": " + c[0]);
      String msg = TrackerBackup.rejectionMessage(r);
      check(msg.contains(c[1]) && !msg.contains("backup_invalid"),
          "rejection message names the failing field " + c[1]);
    }
    // Strict type checks keep the real export and older accepted shapes working.
    check(TrackerBackup.parse(TrackerBackup.exportJson(Collections.singletonList("com.a.b"))).valid,
        "exportJson still round-trips under strict validation");
    check(TrackerBackup.parse("{\"schema\":\"2\",\"packages\":[\"com.a.b\"]}").valid,
        "quoted numeric schema stays accepted for older hand-edited backups");
    check(TrackerBackup.parse("{\"packages\":[\"com.a.b\",\"com.c.d\"]}").valid,
        "minimal object backup still restores");

    // ---- 2. package name validation: invalid entries skipped/counted, no partial import
    TrackerBackup.Result allBad = TrackerBackup.parse(
        "{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"schema\":2,"
            + "\"packages\":[\"bad pkg\",\"com..x\",\"a\",\"com.a b\"]}");
    check(!allBad.valid && TrackerBackup.REASON_NO_VALID_PACKAGES.equals(allBad.reason)
            && allBad.ignored == 4 && allBad.packages.isEmpty(),
        "an object backup whose entries all fail package validation returns no packages (zero partial import)");
    TrackerBackup.Result mixedBad = TrackerBackup.parse(
        "{\"app\":\"PadGuard\",\"schema\":2,\"packages\":[\"com.a.b\",\"bad pkg\",\"com.c.d\",\"com.a.b\"]}");
    check(mixedBad.valid && mixedBad.ignored == 1
            && mixedBad.packages.equals(Arrays.asList("com.a.b", "com.c.d")),
        "invalid entries are skipped and counted, duplicates collapse, valid packages restore");
    check(TrackerBackup.rejectionMessage(allBad).contains("4"),
        "no_valid rejection message keeps the skipped-entry count");

    // ---- 3. package-count cap (object and plain list), rejection message names the limit
    StringBuilder many = new StringBuilder("{\"app\":\"PadGuard\",\"schema\":2,\"packages\":[");
    StringBuilder plainMany = new StringBuilder();
    for (int i = 0; i <= TrackerBackup.MAX_PACKAGES; i++) {
      if (i > 0) {
        many.append(',');
        plainMany.append('\n');
      }
      many.append("\"com.a.p").append(i).append('"');
      plainMany.append("com.a.p").append(i);
    }
    many.append("]}");
    TrackerBackup.Result tooMany = TrackerBackup.parse(many.toString());
    check(!tooMany.valid && TrackerBackup.REASON_TOO_MANY.equals(tooMany.reason)
            && "packages".equals(tooMany.field) && tooMany.packages.isEmpty(),
        "10,001 packages in an object backup -> too_many naming packages, nothing imported");
    TrackerBackup.Result plainTooMany = TrackerBackup.parse(plainMany.toString());
    check(!plainTooMany.valid && TrackerBackup.REASON_TOO_MANY.equals(plainTooMany.reason)
            && plainTooMany.packages.isEmpty(),
        "10,001 packages in a plain list -> too_many, nothing imported");
    check(TrackerBackup.rejectionMessage(tooMany).contains(String.valueOf(TrackerBackup.MAX_PACKAGES)),
        "too_many rejection message states the 10000 limit");
    StringBuilder exactlyMax = new StringBuilder();
    for (int i = 0; i < TrackerBackup.MAX_PACKAGES; i++) {
      if (i > 0) exactlyMax.append('\n');
      exactlyMax.append("com.a.q").append(i);
    }
    TrackerBackup.Result okMax = TrackerBackup.parse(exactlyMax.toString());
    check(okMax.valid && okMax.packages.size() == TrackerBackup.MAX_PACKAGES,
        "exactly MAX_PACKAGES entries are still accepted");

    // ---- 4. size / depth guards and rejection-message wiring
    check(TrackerBackup.MAX_INPUT_CHARS == 1_000_000 && TrackerBackup.MAX_JSON_DEPTH == 64
            && BackupFile.MAX_BYTES == 4 * 1024 * 1024,
        "size (1M chars / 4 MB) and depth (64) guards stay in place");
    StringBuilder deep = new StringBuilder("{\"packages\":[");
    for (int i = 0; i < 65; i++) deep.append('[');
    for (int i = 0; i < 65; i++) deep.append(']');
    deep.append("]}");
    TrackerBackup.Result tooDeep = TrackerBackup.parse(deep.toString());
    check(!tooDeep.valid && TrackerBackup.REASON_TOO_DEEP.equals(tooDeep.reason)
            && tooDeep.packages.isEmpty(),
        "65-level nesting is rejected as too_deep with no packages");
    StringBuilder tooBig = new StringBuilder(TrackerBackup.MAX_INPUT_CHARS + 1);
    for (int i = 0; i <= TrackerBackup.MAX_INPUT_CHARS; i++) tooBig.append('x');
    TrackerBackup.Result tooLarge = TrackerBackup.parse(tooBig.toString());
    check(!tooLarge.valid && TrackerBackup.REASON_TOO_LARGE.equals(tooLarge.reason)
            && tooLarge.packages.isEmpty(),
        "over 1,000,000 chars is rejected as too_large with no packages");
    for (String reason : new String[] {TrackerBackup.REASON_FIELD_TYPE, TrackerBackup.REASON_TOO_MANY,
        TrackerBackup.REASON_TOO_DEEP, TrackerBackup.REASON_TOO_LARGE, TrackerBackup.REASON_NO_PACKAGES,
        TrackerBackup.REASON_UNSUPPORTED_SCHEMA, TrackerBackup.REASON_BAD_JSON,
        TrackerBackup.REASON_EMPTY_LIST, TrackerBackup.REASON_NO_VALID_PACKAGES}) {
      check(Lang.hasKey(TrackerBackup.reasonKey(reason)), "reason maps to a Lang key: " + reason);
    }
    check(TrackerBackup.rejectionMessage(null) != null, "rejectionMessage(null) is safe");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String click = methodBody(main, "private void onRestoreBackupClick(String text)");
    check(click.contains("if (!result.valid || result.packages.isEmpty())")
            && click.contains("TrackerBackup.rejectionMessage(result)")
            && click.indexOf("TrackerBackup.rejectionMessage(result)")
                < click.indexOf("showRestoreConfirmDialog(result)"),
        "onRestoreBackupClick rejects invalid input with the field-aware message before any confirm/restore");
    check(!click.contains("TrackingStore.save") && !click.contains("restoreBackup("),
        "the paste click path never writes tracked apps before validation succeeds");
    String restore = methodBody(main, "private void restoreBackup(List<String> packages, boolean replace)");
    check(restore.contains("TrackerBackup.merge(tracked, packages)")
            && restore.contains("TrackingStore.save(this, tracked)")
            && restore.indexOf("TrackerBackup.merge(tracked, packages)") < restore.indexOf("TrackingStore.save(this, tracked)"),
        "restore only merges validated packages through TrackerBackup.merge before saving");
  }

  private static void jumpPlans() {
    final String pkg = "com.kakao.talk";

    List<SettingsJumps.JumpSpec> info = SettingsJumps.plan(SettingsJumps.KIND_APP_INFO, pkg);
    eq(1, info.size(), "app info plan has one entry");
    check(info.get(0).fallback, "app info is the fallback entry");
    eq(SettingsJumps.ACTION_APP_DETAILS, info.get(0).action, "app details action");
    eq("package:" + pkg, info.get(0).dataUri, "app details data uri");

    List<SettingsJumps.JumpSpec> battery = SettingsJumps.plan(SettingsJumps.KIND_BATTERY, pkg);
    eq(2, battery.size(), "battery plan = list + fallback");
    eq(SettingsJumps.ACTION_BATTERY_OPTIMIZATION, battery.get(0).action, "battery list first");
    check(!battery.get(0).fallback, "battery list is not the fallback");
    check(battery.get(1).fallback && SettingsJumps.ACTION_APP_DETAILS.equals(battery.get(1).action),
        "battery plan ends on app info");
    check(SettingsJumps.endsWithAppInfoFallback(battery), "endsWithAppInfoFallback(battery)");

    List<SettingsJumps.JumpSpec> notif = SettingsJumps.plan(SettingsJumps.KIND_NOTIFICATION, pkg);
    eq(2, notif.size(), "notification plan = screen + fallback");
    eq(SettingsJumps.ACTION_APP_NOTIFICATION_SETTINGS, notif.get(0).action, "notification screen first");
    check(SettingsJumps.endsWithAppInfoFallback(notif), "endsWithAppInfoFallback(notification)");

    List<SettingsJumps.JumpSpec> auto = SettingsJumps.plan(SettingsJumps.KIND_AUTOSTART, pkg);
    eq(SettingsJumps.autostartCandidates().size() + 1, auto.size(),
        "autostart plan = every candidate + app info fallback");
    for (int i = 0; i < auto.size() - 1; i++) {
      SettingsJumps.JumpSpec s = auto.get(i);
      check(s.explicitComponent(), "autostart candidate #" + i + " is an explicit component");
      check(SettingsJumps.validComponent(s.componentPackage, s.componentClass),
          "autostart candidate #" + i + " is well-formed");
      check(!s.fallback, "candidate is not the fallback");
    }
    SettingsJumps.JumpSpec last = auto.get(auto.size() - 1);
    check(last.fallback && SettingsJumps.ACTION_APP_DETAILS.equals(last.action),
        "autostart plan falls back to app info");
    eq("package:" + pkg, last.dataUri, "autostart fallback keeps the package uri");
    check(SettingsJumps.endsWithAppInfoFallback(auto), "endsWithAppInfoFallback(autostart)");

    // No plan ever uses the permission-needing per-app battery dialog.
    for (String kind : new String[] {SettingsJumps.KIND_APP_INFO, SettingsJumps.KIND_BATTERY,
        SettingsJumps.KIND_NOTIFICATION, SettingsJumps.KIND_AUTOSTART, null, "bogus"}) {
      for (SettingsJumps.JumpSpec s : SettingsJumps.plan(kind, pkg)) {
        check(!SettingsJumps.needsBatteryDialogPermission(s.action),
            "plan never uses REQUEST_IGNORE_BATTERY_OPTIMIZATIONS: kind " + kind);
        if (!s.explicitComponent()) {
          check(s.action != null && !s.action.isEmpty(), "non-component spec has an action");
        }
      }
      check(SettingsJumps.endsWithAppInfoFallback(SettingsJumps.plan(kind, pkg)),
          "every plan ends on app info: kind " + kind);
    }
    check(SettingsJumps.plan(null, pkg).size() == 1, "null kind -> app info only");
    check(SettingsJumps.needsBatteryDialogPermission(SettingsJumps.ACTION_REQUEST_IGNORE_BATTERY),
        "REQUEST_IGNORE_BATTERY needs the permission");
    check(!SettingsJumps.needsBatteryDialogPermission(SettingsJumps.ACTION_BATTERY_OPTIMIZATION),
        "the battery optimization list is permission-free");
    eq(SettingsJumps.ACTION_BATTERY_OPTIMIZATION,
        "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS", "battery action constant");
    eq(SettingsJumps.ACTION_APP_NOTIFICATION_SETTINGS, "android.settings.APP_NOTIFICATION_SETTINGS",
        "notification action constant");
    eq(SettingsJumps.ACTION_APP_DETAILS, "android.settings.APPLICATION_DETAILS_SETTINGS",
        "app details action constant");
  }

  private static void jumpComponents() {
    List<String[]> candidates = SettingsJumps.autostartCandidates();
    eq(10, candidates.size(), "ten auto-start candidates");
    for (String[] pair : candidates) {
      check(SettingsJumps.validComponent(pair[0], pair[1]), "candidate valid: " + pair[0] + "/" + pair[1]);
    }
    List<String> pkgs = SettingsJumps.candidatePackages();
    check(pkgs.contains("com.oplus.battery") && pkgs.contains("com.oplus.safecenter")
            && pkgs.contains("com.coloros.safecenter") && pkgs.contains("com.oppo.safe"),
        "candidate packages include OPlus, OPlus safecenter, ColorOS safecenter and oppo.safe");
    eq("com.oplus.battery", pkgs.get(0), "newest OPlus package is tried first");
    check(pkgs.indexOf("com.oplus.safecenter") < pkgs.indexOf("com.coloros.safecenter"),
        "OPlus safecenter before older ColorOS safecenter");
    check(!SettingsJumps.validComponent("com.foo", ".Bar"), "leading-dot class invalid");
    check(!SettingsJumps.validComponent("com.foo bar", "com.foo.Bar"), "space invalid");
    check(!SettingsJumps.validComponent(null, "com.foo.Bar"), "null invalid");
    eq("package:com.kakao.talk", SettingsJumps.packageUri("com.kakao.talk"), "packageUri");
    eq("android.provider.extra.APP_PACKAGE", SettingsJumps.EXTRA_APP_PACKAGE, "APP_PACKAGE extra");
    eq("app_package", SettingsJumps.EXTRA_LEGACY_PACKAGE, "legacy package extra");
    eq("app_uid", SettingsJumps.EXTRA_LEGACY_UID, "legacy uid extra");

    String manifest = readQuiet("AndroidManifest.xml");
    for (String p : pkgs) {
      check(manifest.contains("<package android:name=\"" + p + "\"/>"),
          "manifest <queries> declares auto-start package: " + p);
    }
    for (String s : TrackerApps.SUGGESTIONS) {
      check(manifest.contains("<package android:name=\"" + s + "\"/>"),
          "manifest <queries> declares suggested package: " + s);
    }
  }

  /** v0.0.4: the one shared notification-check rule + the 전체 / 점검 필요만 filter. */
  private static void notificationRules() {
    eq(-1, TrackerApps.NOTIF_UNKNOWN, "notif unknown sentinel matches AppStatus");
    eq(0, TrackerApps.NOTIF_BLOCKED, "notif blocked sentinel");
    eq(1, TrackerApps.NOTIF_ALLOWED, "notif allowed sentinel");
    check(TrackerApps.allChecksPassed(true, TrackerApps.NOTIF_ALLOWED),
        "exempt + allowed -> all checks passed");
    check(!TrackerApps.allChecksPassed(false, TrackerApps.NOTIF_ALLOWED),
        "battery optimization on -> not complete");
    check(!TrackerApps.allChecksPassed(true, TrackerApps.NOTIF_BLOCKED),
        "notifications blocked -> not complete");
    check(!TrackerApps.allChecksPassed(true, TrackerApps.NOTIF_UNKNOWN),
        "notifications unreadable (확인 필요) -> not complete (v0.0.4; used to count as all set)");
    check(!TrackerApps.allChecksPassed(false, TrackerApps.NOTIF_UNKNOWN), "limited + unknown -> not complete");
    check(!TrackerApps.allChecksPassed(false, TrackerApps.NOTIF_BLOCKED), "limited + blocked -> not complete");
    check(TrackerApps.needsAttention(true, TrackerApps.NOTIF_UNKNOWN),
        "needsAttention is the exact negation: unknown counts as needing a check");
    check(TrackerApps.needsAttention(false, TrackerApps.NOTIF_ALLOWED), "limited needs attention");
    check(!TrackerApps.needsAttention(true, TrackerApps.NOTIF_ALLOWED), "complete app never needs attention");
    check(TrackerApps.needsAttention(true, 99), "bogus notification state counts as needing a check");

    List<String> ordered = Arrays.asList("com.a.one", "com.b.two", "com.c.three", "com.d.four");
    List<String> attention = Arrays.asList("com.b.two", "com.d.four");
    eq(ordered, TrackerApps.filterAttention(ordered, attention, false), "전체 filter keeps every row in order");
    eq(Arrays.asList("com.b.two", "com.d.four"), TrackerApps.filterAttention(ordered, attention, true),
        "점검 필요만 filter keeps only flagged rows in display order");
    eq(Collections.emptyList(), TrackerApps.filterAttention(ordered, Collections.emptyList(), true),
        "점검 필요만 with nothing flagged -> empty");
    eq(ordered, TrackerApps.filterAttention(ordered, null, false), "null attention set + 전체 -> all rows");
    eq(Collections.emptyList(), TrackerApps.filterAttention(null, attention, true), "null list -> empty");

    // Source contracts: summary, filter, badge and Diagnostic all share the one rule.
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("TrackerApps.needsAttention(exempt, ns)"),
        "summary/filter attention set uses the shared needsAttention rule");
    check(!trackedCard.contains("ns == AppStatus.NOTIF_BLOCKED"),
        "the old blocked-only rule is gone from the tracked list card");
    check(trackedCard.contains("int installedCount = 0;") && trackedCard.contains("installedCount++;"),
        "the summary counts installed apps (a tracked uninstalled app no longer inflates the total)");
    check(trackedCard.contains("Lang.f(\"notify_summary_attention_pill\", needs, installedCount)")
            && trackedCard.contains("Lang.f(\"notify_summary_ok_pill\", installedCount)"),
        "summary pills use the installed total");
    check(!trackedCard.contains("notify_summary_attention_pill\", needs, tracked.size())"),
        "the old tracked.size() total is gone (v0.0.4 bug fix)");
    check(trackedCard.contains("TrackerApps.filterAttention(ordered, attention, notifyOnlyAttention)"),
        "the drawn rows go through TrackerApps.filterAttention");
    check(trackedCard.contains("notify_filter_all") && trackedCard.contains("notify_filter_attention")
            && trackedCard.contains("notify_filter_empty") && trackedCard.contains("notify_filter_all_desc")
            && trackedCard.contains("notify_filter_attention_desc"),
        "전체 / 점검 필요만 filter toggle has labels, descriptions and an empty state");
    check(main.contains("private boolean notifyOnlyAttention;") && main.contains("private void setNotifyFilter(boolean onlyAttention)")
            && main.contains("out.putBoolean(\"notifyOnlyAttention\", notifyOnlyAttention);")
            && main.contains("notifyOnlyAttention = state.getBoolean(\"notifyOnlyAttention\", false);"),
        "filter state survives a recreate and a rebuild");
    String row = methodBody(main, "private void addTrackedAppRow(LinearLayout parent, final String pkg, boolean first)");
    check(row.contains("TrackerApps.allChecksPassed(exempt, ns)") && row.contains("notify_all_checks_done"),
        "per-app 완료 badge appears only when both readable checks pass");
    String diag = readQuiet("src/dev/warage/padguard/Diagnostic.java");
    check(diag.contains("TrackerApps.needsAttention(isExempt, ns)")
            && !diag.contains("ns == NOTIF_BLOCKED) attention++"),
        "Diagnostic.tally uses the same needsAttention rule");
    for (String key : new String[] {"notify_filter_all", "notify_filter_attention", "notify_filter_all_desc",
        "notify_filter_attention_desc", "notify_all_checks_done", "notify_filter_empty"}) {
      check(Lang.hasKey(key), "filter/badge Lang key exists: " + key);
    }
    eq("전체 8", Lang.format("ko", "notify_filter_all", 8), "ko 전체 filter label");
    eq("점검 필요 2", Lang.format("ko", "notify_filter_attention", 2), "ko 점검 필요 filter label");
    eq("전체 알림 체크 완료", Lang.t("ko", "notify_all_checks_done"), "ko all-checks badge text");
  }

  private static String order(List<String> list) {
    List<String> sorted = new ArrayList<>(list);
    Collections.sort(sorted);
    return sorted.toString();
  }


  /** v0.0.4: JSON backup / restore of the tracked-app list (TrackerBackup, pure Java). */
  private static void backup() {
    List<String> list = Arrays.asList("com.kakao.talk", "com.google.android.gm", "dev.warage.padcts");
    final String at = "2026-12-26T04:30:00+09:00";
    String json = TrackerBackup.exportJson(list, at);
    eq("{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"schema\":2,\"exportedAt\":\"2026-12-26T04:30:00+09:00\","
            + "\"packages\":[\"com.kakao.talk\",\"com.google.android.gm\",\"dev.warage.padcts\"]}",
        json, "exportJson exact compact shape with schema + exportedAt meta fields (v0.0.5)");
    eq(2, TrackerBackup.VERSION, "backup schema version 2");
    check(TrackerBackup.SCHEMA_KEY.equals("\"schema\"") && TrackerBackup.EXPORTED_AT_KEY.equals("\"exportedAt\""),
        "schema/exportedAt key constants");
    TrackerBackup.Result rt = TrackerBackup.parse(json);
    check(rt.valid && rt.ignored == 0 && TrackerBackup.REASON_OK.equals(rt.reason),
        "round-trip parse is valid with nothing ignored");
    eq(list, rt.packages, "round-trip keeps order and packages");
    eq(at, rt.exportedAt, "exportedAt meta field survives the round trip");
    String auto = TrackerBackup.exportJson(list);
    check(auto.contains("\"schema\":2") && auto.contains("\"exportedAt\":\""),
        "exportJson(list) stamps schema 2 and an exportedAt time");
    TrackerBackup.Result autoRt = TrackerBackup.parse(auto);
    check(autoRt.valid && list.equals(autoRt.packages) && autoRt.exportedAt.length() >= 20
            && autoRt.exportedAt.contains("T"),
        "auto-stamped export round-trips with an ISO-8601 exportedAt");
    // isoTime: UTC prints Z, a positive offset prints +HH:MM, negative prints -HH:MM.
    eq("1970-01-01T00:00:00Z", TrackerBackup.isoTime(0L, java.util.TimeZone.getTimeZone("UTC")),
        "isoTime UTC epoch 0 -> Z");
    eq("1970-01-01T09:00:00+09:00", TrackerBackup.isoTime(0L, java.util.TimeZone.getTimeZone("GMT+09:00")),
        "isoTime GMT+09:00 epoch 0 -> +09:00");
    eq("1969-12-31T19:00:00-05:00", TrackerBackup.isoTime(0L, java.util.TimeZone.getTimeZone("GMT-05:00")),
        "isoTime negative offset");
    check(TrackerBackup.isoTime(1798230000000L, java.util.TimeZone.getTimeZone("GMT+05:30")).endsWith("+05:30"),
        "isoTime half-hour offset prints +05:30");
    check(TrackerBackup.isoTime(0L, null).endsWith("Z"), "isoTime null zone falls back to UTC");
    eq("{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"schema\":2,\"exportedAt\":\"2026-12-26T04:30:00+09:00\",\"packages\":[]}",
        TrackerBackup.exportJson(Collections.emptyList(), at), "empty list exports an empty packages array");
    eq("{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"schema\":2,\"exportedAt\":\"2026-12-26T04:30:00+09:00\",\"packages\":[]}",
        TrackerBackup.exportJson(null, at), "null list exports an empty packages array");
    eq("{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"schema\":2,\"exportedAt\":\"2026-12-26T04:30:00+09:00\",\"packages\":[\"com.kakao.talk\"]}",
        TrackerBackup.exportJson(Arrays.asList("com.kakao.talk", "not a pkg", "com.kakao.talk"), at),
        "exportJson drops invalid entries and duplicates");
    check(!TrackerBackup.exportJson(list, "bad value\"x").contains("exportedAt"),
        "an unsafe exportedAt value is omitted instead of breaking the JSON");
    check(TrackerBackup.parse(TrackerBackup.exportJson(list, "")).valid,
        "blank exportedAt omits the field and still parses");

    // Tolerant import shapes
    TrackerBackup.Result pretty = TrackerBackup.parse(
        "{\n  \"app\": \"PadGuard\",\n  \"type\": \"tracked_apps\",\n  \"schema\": 2,\n"
            + "  \"exportedAt\": \"2026-12-26T04:30:00+09:00\",\n  \"packages\": [\n"
            + "    \"com.kakao.talk\",\n    \"com.sampleapp\"\n  ]\n}");
    check(pretty.valid, "pretty-printed JSON object parses");
    eq(Arrays.asList("com.kakao.talk", "com.sampleapp"), pretty.packages, "pretty JSON packages");
    eq("2026-12-26T04:30:00+09:00", pretty.exportedAt, "pretty JSON exportedAt");
    TrackerBackup.Result arr = TrackerBackup.parse("[\"com.kakao.talk\", \"com.sampleapp\"]");
    check(arr.valid && arr.packages.size() == 2 && arr.exportedAt.isEmpty(), "plain JSON string array imports");
    TrackerBackup.Result lines = TrackerBackup.parse("com.kakao.talk\ncom.sampleapp\r\n\ncom.kakao.talk\n");
    check(lines.valid && lines.ignored == 0, "newline list imports");
    eq(Arrays.asList("com.kakao.talk", "com.sampleapp"), lines.packages,
        "newline list de-duplicates in order");
    TrackerBackup.Result pm = TrackerBackup.parse("package:com.kakao.talk\npackage:com.sampleapp\n");
    check(pm.valid && pm.ignored == 0, "pm list packages output imports");
    eq(Arrays.asList("com.kakao.talk", "com.sampleapp"), pm.packages, "package: prefix stripped");
    TrackerBackup.Result commas = TrackerBackup.parse("com.kakao.talk, com.sampleapp; dev.warage.padcts");
    check(commas.valid && commas.packages.size() == 3, "comma/semicolon separated list imports");
    TrackerBackup.Result mixed = TrackerBackup.parse("[\"com.kakao.talk\", 12, \"bad pkg\", null, \"com.sampleapp\"]");
    check(mixed.valid, "array with non-string entries is still valid");
    eq(Arrays.asList("com.kakao.talk", "com.sampleapp"), mixed.packages, "valid entries survive mixed array");
    eq(3, mixed.ignored, "non-string items and invalid packages are counted as ignored");
    TrackerBackup.Result escaped = TrackerBackup.parse("[\"com.a.one\"]");
    check(escaped.valid && escaped.packages.equals(Collections.singletonList("com.a.one")), "single entry array");

    // v0.0.4 backups (no schema, "version":1) still restore; a duplicate array entry is de-duplicated.
    TrackerBackup.Result legacy = TrackerBackup.parse(
        "{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"version\":1,"
            + "\"packages\":[\"com.kakao.talk\",\"com.sampleapp\",\"com.kakao.talk\"]}");
    check(legacy.valid && legacy.ignored == 0 && legacy.exportedAt.isEmpty(),
        "legacy v0.0.4 backup (version 1, no schema) restores");
    eq(Arrays.asList("com.kakao.talk", "com.sampleapp"), legacy.packages,
        "duplicate entries in the array are removed in order");
    TrackerBackup.Result dupKey = TrackerBackup.parse(
        "{\"schema\":2,\"packages\":[\"com.a.one\"],\"packages\":[\"com.b.two\"]}");
    check(dupKey.valid && dupKey.packages.equals(Collections.singletonList("com.a.one")),
        "a duplicated packages key uses the first array");
    TrackerBackup.Result schema1 = TrackerBackup.parse("{\"schema\":1,\"packages\":[\"com.a.one\"]}");
    check(schema1.valid, "schema 1 is accepted as a compatible earlier schema");

    // v0.0.5: UTF-8 BOM (some editors add it) must not break the restore.
    TrackerBackup.Result bomJson = TrackerBackup.parse("\uFEFF" + json);
    check(bomJson.valid && list.equals(bomJson.packages) && at.equals(bomJson.exportedAt),
        "UTF-8 BOM before a JSON backup is ignored");
    TrackerBackup.Result bomArray = TrackerBackup.parse("\uFEFF  [\"com.kakao.talk\"]\r\n");
    check(bomArray.valid && bomArray.packages.equals(Collections.singletonList("com.kakao.talk")),
        "BOM + whitespace before a JSON array is ignored");
    TrackerBackup.Result bomPlain = TrackerBackup.parse("\uFEFFcom.kakao.talk\r\npackage:com.sampleapp");
    check(bomPlain.valid && bomPlain.packages.size() == 2, "BOM before a plain package list is ignored");
    TrackerBackup.Result bomOnly = TrackerBackup.parse("\uFEFF   ");
    check(!bomOnly.valid && TrackerBackup.REASON_EMPTY.equals(bomOnly.reason), "BOM-only text -> empty reason");

    // v0.0.5: oversized paste is rejected before parsing.
    StringBuilder huge = new StringBuilder(TrackerBackup.MAX_INPUT_CHARS + 1);
    for (int i = 0; i < TrackerBackup.MAX_INPUT_CHARS + 1; i++) huge.append('a');
    TrackerBackup.Result tooLarge = TrackerBackup.parse(huge.toString());
    check(!tooLarge.valid && TrackerBackup.REASON_TOO_LARGE.equals(tooLarge.reason),
        "a paste over 1,000,000 chars is rejected with reason too_large");
    eq("backup_invalid_too_large", TrackerBackup.reasonKey(tooLarge.reason), "too_large reason lang key");
    StringBuilder bigJson = new StringBuilder("[\"com.kakao.talk\"");
    while (bigJson.length() <= TrackerBackup.MAX_INPUT_CHARS) bigJson.append(",\"com.kakao.talk\"");
    bigJson.append("]");
    TrackerBackup.Result bigJsonRes = TrackerBackup.parse(bigJson.toString());
    check(!bigJsonRes.valid && TrackerBackup.REASON_TOO_LARGE.equals(bigJsonRes.reason),
        "an oversized JSON array is rejected too");

    // Rejections + concrete reasons (v0.0.5)
    TrackerBackup.Result rEmpty = TrackerBackup.parse(null);
    check(!rEmpty.valid && TrackerBackup.REASON_EMPTY.equals(rEmpty.reason) && "backup_invalid_empty".equals(TrackerBackup.reasonKey(rEmpty.reason)),
        "null -> invalid with reason empty");
    check(TrackerBackup.REASON_EMPTY.equals(TrackerBackup.parse("   ").reason), "blank -> empty reason");
    TrackerBackup.Result rGarbage = TrackerBackup.parse("not a package list");
    check(!rGarbage.valid && TrackerBackup.REASON_NO_VALID_PACKAGES.equals(rGarbage.reason) && rGarbage.ignored == 4,
        "plain garbage -> no_valid_packages with ignored count");
    TrackerBackup.Result rNoKey = TrackerBackup.parse("{\"app\":\"PadGuard\"}");
    check(!rNoKey.valid && TrackerBackup.REASON_NO_PACKAGES.equals(rNoKey.reason)
            && "backup_invalid_no_packages".equals(TrackerBackup.reasonKey(rNoKey.reason)),
        "JSON object without packages -> no_packages reason");
    TrackerBackup.Result rNotArray = TrackerBackup.parse("{\"packages\": \"com.kakao.talk\"}");
    check(!rNotArray.valid && TrackerBackup.REASON_FIELD_TYPE.equals(rNotArray.reason)
            && "packages".equals(rNotArray.field),
        "packages not an array -> field_type reason naming the packages field (v0.1.11)");
    TrackerBackup.Result rUnterminated = TrackerBackup.parse("[\"com.kakao.talk\"");
    check(!rUnterminated.valid && TrackerBackup.REASON_BAD_JSON.equals(rUnterminated.reason)
            && "backup_invalid_bad_json".equals(TrackerBackup.reasonKey(rUnterminated.reason)),
        "unterminated array -> bad_json reason");
    check(TrackerBackup.REASON_BAD_JSON.equals(TrackerBackup.parse("[\"com.kakao.talk]").reason),
        "unterminated string -> bad_json reason");
    check(TrackerBackup.REASON_BAD_JSON.equals(TrackerBackup.parse("{\"packages\":[\"com.a.b\",}").reason),
        "stray closing brace -> bad_json reason");
    check(TrackerBackup.REASON_BAD_JSON.equals(TrackerBackup.parse("{\"packages\":[").reason),
        "unterminated object -> bad_json reason");
    TrackerBackup.Result rTrailing = TrackerBackup.parse("{\"packages\":[\"com.a.b\"]} trailing");
    check(rTrailing.valid && rTrailing.packages.equals(Collections.singletonList("com.a.b")),
        "trailing bytes after a closed object are tolerated (only the array matters)");
    TrackerBackup.Result rEmptyArr = TrackerBackup.parse("[]");
    check(!rEmptyArr.valid && TrackerBackup.REASON_EMPTY_LIST.equals(rEmptyArr.reason)
            && "backup_invalid_empty_list".equals(TrackerBackup.reasonKey(rEmptyArr.reason)),
        "empty JSON array -> empty_list reason");
    TrackerBackup.Result rEmptyObj = TrackerBackup.parse("{\"schema\":2,\"packages\":[]}");
    check(!rEmptyObj.valid && TrackerBackup.REASON_EMPTY_LIST.equals(rEmptyObj.reason),
        "empty packages array -> empty_list reason");
    TrackerBackup.Result rOnlyBad = TrackerBackup.parse("bad, worse");
    check(!rOnlyBad.valid && rOnlyBad.ignored == 2 && TrackerBackup.REASON_NO_VALID_PACKAGES.equals(rOnlyBad.reason)
            && "backup_invalid_no_valid".equals(TrackerBackup.reasonKey(rOnlyBad.reason)),
        "plain list with no valid package -> no_valid_packages with ignored count");
    TrackerBackup.Result rBadElems = TrackerBackup.parse("[\"bad pkg\", 7]");
    check(!rBadElems.valid && rBadElems.ignored == 2 && TrackerBackup.REASON_NO_VALID_PACKAGES.equals(rBadElems.reason),
        "JSON array with only invalid items -> no_valid_packages");
    // Unsupported schema / foreign backups (v0.0.5)
    TrackerBackup.Result rFuture = TrackerBackup.parse("{\"schema\":3,\"packages\":[\"com.a.b\"]}");
    check(!rFuture.valid && TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(rFuture.reason)
            && "backup_invalid_schema".equals(TrackerBackup.reasonKey(rFuture.reason)),
        "future schema 3 -> unsupported_schema reason");
    check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(TrackerBackup.parse("{\"schema\":\"x\",\"packages\":[\"com.a.b\"]}").reason),
        "non-numeric schema -> unsupported_schema reason");
    check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(TrackerBackup.parse("{\"type\":\"other_list\",\"packages\":[\"com.a.b\"]}").reason),
        "different type -> unsupported_schema reason");
    check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(TrackerBackup.parse("{\"app\":\"OtherApp\",\"packages\":[\"com.a.b\"]}").reason),
        "foreign app backup -> unsupported_schema reason");
    check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(TrackerBackup.parse("{\"version\":2,\"packages\":[\"com.a.b\"]}").reason),
        "legacy version field above 1 -> unsupported_schema reason");
    check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(TrackerBackup.parse("{\"schema\":0,\"packages\":[\"com.a.b\"]}").reason),
        "schema 0 -> unsupported_schema reason");
    check("backup_invalid".equals(TrackerBackup.reasonKey("bogus")) && "backup_invalid".equals(TrackerBackup.reasonKey(null)),
        "unknown reason falls back to the generic message key");

    // Merge vs replace
    List<String> current = Arrays.asList("com.kakao.talk", "com.sampleapp");
    List<String> incoming = Arrays.asList("com.sampleapp", "com.google.android.gm");
    eq(Arrays.asList("com.kakao.talk", "com.sampleapp", "com.google.android.gm"),
        TrackerBackup.merge(current, incoming), "merge keeps current order and appends only new packages");
    eq(current, TrackerBackup.merge(current, Collections.emptyList()), "merge with nothing new is unchanged");
    eq(incoming, TrackerBackup.merge(null, incoming), "replace (merge with null) yields the restored list");
    eq(Collections.emptyList(), TrackerBackup.merge(null, null), "null + null -> empty");

    // Source contracts: the Notification Guard card wires the JSON backup/restore UI.
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("buildBackupSection(notifyTools);"),
        "backup section lives inside the NOTIFICATION GUARD card (v1.0.2: inside the notifyTools disclosure)");
    String section = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    for (String needle : new String[] {"backup_sub_title", "backup_caption", "backup_copy_btn", "backup_hint",
        "backup_restore_btn", "copyTrackerBackup", "onRestoreBackupClick(backupInput)", "TYPE_TEXT_FLAG_MULTI_LINE",
        "backupInput = s == null", "input.setText(backupInput)"}) {
      check(section.contains(needle), "backup section has: " + needle);
    }
    check(main.contains("copyText(TrackerBackup.exportJson(tracked), Lang.t(\"backup_copied\"))"),
        "backup copies TrackerBackup.exportJson(tracked) to the clipboard");
    String click = methodBody(main, "private void onRestoreBackupClick(String text)");
    check(click.indexOf("TrackerBackup.parse(text)") > 0 && click.contains("showRestoreConfirmDialog(result)")
            && click.contains("TrackerBackup.rejectionMessage(result)"),
        "restore parses the pasted text, rejects invalid input with the field-aware reason and asks before applying (v0.1.11)");
    check(!click.contains("Lang.t(\"backup_invalid\")"),
        "the generic backup_invalid toast is no longer used directly");
    String dialog = methodBody(main, "private void showRestoreConfirmDialog(final TrackerBackup.Result result)");
    check(dialog.contains("dialogBox()") && dialog.contains("backup_dialog_body")
            && dialog.contains("backup_merge_btn") && dialog.contains("backup_replace_btn"),
        "restore confirm dialog is opaque and offers merge / replace");
    check(dialog.contains("result.exportedAt") && dialog.contains("backup_dialog_exported"),
        "restore confirm dialog shows the backup's exportedAt meta time when present (v0.0.5)");
    check(dialog.indexOf("restoreBackup(result.packages, false)") > 0
            && dialog.indexOf("restoreBackup(result.packages, true)") > 0,
        "merge and replace both call restoreBackup with the parsed packages");
    String restore = methodBody(main, "private void restoreBackup(List<String> packages, boolean replace)");
    check(restore.contains("TrackerBackup.merge(tracked, packages)") && restore.contains("TrackerBackup.merge(null, packages)")
            && restore.contains("TrackingStore.save(this, tracked)") && restore.contains("backupInput = \"\";")
            && restore.indexOf("TrackingStore.save(this, tracked)") < restore.indexOf("render();"),
        "restore merges or replaces, saves through TrackingStore, clears the paste field and redraws");
    check(main.contains("out.putString(\"backupInput\", backupInput);")
            && main.contains("backupInput = b == null ? \"\" : b;"),
        "the pasted backup text survives a recreate");
    String backup = readQuiet("src/dev/warage/padguard/TrackerBackup.java");
    check(!backup.contains("import android."), "TrackerBackup is pure Java");
    for (String key : new String[] {"backup_sub_title", "backup_caption", "backup_copy_btn", "backup_copied",
        "backup_hint", "backup_restore_btn", "backup_invalid", "backup_dialog_title", "backup_dialog_body",
        "backup_merge_btn", "backup_replace_btn", "backup_restored_merge", "backup_restored_replace",
        "backup_dialog_exported", "backup_invalid_empty", "backup_invalid_too_large", "backup_invalid_bad_json",
        "backup_invalid_no_packages", "backup_invalid_schema", "backup_invalid_empty_list",
        "backup_invalid_no_valid"}) {
      check(Lang.hasKey(key), "backup Lang key exists: " + key);
    }
    for (String code : Lang.CODES) {
      check(!Lang.raw(code, "backup_invalid_schema").equals("backup_invalid_schema")
              && !Lang.raw(code, "backup_dialog_exported").equals("backup_dialog_exported")
              && !Lang.raw(code, "backup_invalid_no_valid").equals("backup_invalid_no_valid"),
          code + " translates the v0.0.5 backup reason/meta strings");
    }
    check(Lang.format("ko", "backup_invalid_no_valid", 3).contains("3"), "no_valid message includes the skipped count");
    check(Lang.format("ko", "backup_dialog_exported", at).contains(at), "exportedAt caption includes the time");
    eq("백업 시각: " + at, Lang.format("ko", "backup_dialog_exported", at), "ko backup exported caption");
  }

  /**
   * v0.0.5 benchmark: batch PC-ADB battery-optimization exemption commands for tracked apps that
   * are installed and still optimized (dumpsys deviceidle whitelist +<pkg>, DKMA/appalive/Monik).
   */
  private static void batteryWhitelist() {
    eq("adb shell dumpsys deviceidle whitelist +", BatteryWhitelist.ADB_ADD_PREFIX,
        "whitelist ADB prefix is the standard deviceidle command");
    List<String> tracked = Arrays.asList(
        "com.kakao.talk", "com.google.android.gm", "com.sampleapp", "com.gone.app", "bad pkg");
    List<String> installed = Arrays.asList("com.kakao.talk", "com.google.android.gm", "com.sampleapp");
    List<String> exempt = Arrays.asList("com.kakao.talk");
    List<String> need = BatteryWhitelist.needWhitelist(tracked, installed, exempt);
    eq(Arrays.asList("com.google.android.gm", "com.sampleapp"), need,
        "installed tracked apps that are not battery-exempt, in tracked order (uninstalled/invalid skipped)");
    eq("adb shell dumpsys deviceidle whitelist +com.google.android.gm\n"
            + "adb shell dumpsys deviceidle whitelist +com.sampleapp",
        BatteryWhitelist.adbScript(need), "batch script has one whitelist command per package");
    check(BatteryWhitelist.needWhitelist(tracked, installed, Arrays.asList(
            "com.kakao.talk", "com.google.android.gm", "com.sampleapp")).isEmpty(),
        "nothing to do when every installed tracked app is already exempt");
    check(BatteryWhitelist.needWhitelist(null, installed, exempt).isEmpty(), "null tracked -> empty");
    check(BatteryWhitelist.needWhitelist(tracked, null, null).isEmpty(), "null installed -> empty");
    check(BatteryWhitelist.needWhitelist(tracked, installed, null).size() == 3, "null exempt list -> none exempt");
    eq(Arrays.asList("com.a.one", "com.b.two"),
        BatteryWhitelist.needWhitelist(Arrays.asList("com.a.one", "com.a.one", "com.b.two"),
            Arrays.asList("com.a.one", "com.b.two"), Collections.emptyList()),
        "duplicate tracked entries are kept once");
    eq("", BatteryWhitelist.adbScript(Collections.emptyList()), "empty list -> empty script");
    eq("", BatteryWhitelist.adbScript(null), "null list -> empty script");
    eq("adb shell dumpsys deviceidle whitelist +com.a.one",
        BatteryWhitelist.adbScript(Arrays.asList("com.a.one", "com.a.one", "bad pkg")),
        "adbScript filters invalid and duplicate packages");
    check(!BatteryWhitelist.adbScript(need).contains(" -") && !BatteryWhitelist.adbScript(need).toLowerCase().contains("device_config"),
        "the batch script only adds the Doze allowlist entry (no removal, no device_config write)");

    // Source contracts: the tracked list card shows the batch ADB block as a copy-only manual block.
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("buildWhitelistSection(notifyTools);"),
        "the whitelist ADB block lives inside the NOTIFICATION GUARD card (v1.0.2: notifyTools disclosure)");
    check(trackedCard.indexOf("buildWhitelistSection(notifyTools);") > 0
            && trackedCard.indexOf("buildWhitelistSection(notifyTools);") < trackedCard.indexOf("buildBackupSection(notifyTools);"),
        "the whitelist block sits before the backup section in the same disclosure");
    check(trackedCard.contains("LinearLayout notifyTools =")
            && trackedCard.contains("notify_tools_details")
            && trackedCard.indexOf("notifyTools") < trackedCard.indexOf("buildWhitelistSection(notifyTools);")
            && trackedCard.indexOf("Views.callout(card, Views.Tone.INFO") > trackedCard.indexOf("buildBackupSection(notifyTools);"),
        "v1.0.2: the disclosure content is a separate notifyTools variable — card stays the visible outer card so the defaults button + callout are not hidden");
    String whitelist = methodBody(main, "private void buildWhitelistSection(LinearLayout card)");
    for (String needle : new String[] {"AppCatalog.isInstalled(this, pkg)", "AppStatus.batteryExempt(this, pkg)",
        "BatteryWhitelist.needWhitelist(tracked, installedPkgs, exemptPkgs)",
        "BatteryWhitelist.exemptTracked(tracked, installedPkgs, exemptPkgs)", "notify_whitelist_title",
        "notify_whitelist_none", "BatteryWhitelist.adbScript(need)",
        "BatteryWhitelist.adbRestoreScript(exemptTracked)", "notify_whitelist_caption",
        "notify_whitelist_restore_caption", "Views.output(card, script)",
        "\"notify_whitelist_copy\"", "\"notify_whitelist_restore_copy\"",
        "\"notify_whitelist_copied\"", "\"notify_whitelist_restore_copied\"",
        "notify_whitelist_hint", "notify_whitelist_restore_hint", "notify_whitelist_show_restore",
        "notify_whitelist_show_add", "setWhitelistRestore", "Views.actions(card)"}) {
      check(whitelist.contains(needle), "whitelist section has: " + needle);
    }
    check(whitelist.contains("copyButton(") && whitelist.contains("script,") && !whitelist.contains("startActivity")
            && !whitelist.contains(".su(") && !whitelist.contains("Runtime.getRuntime"),
        "whitelist commands (add and restore) are only copied to the clipboard — never launched or written by PadGuard");
    check(main.contains("private boolean whitelistRestore;")
            && main.contains("out.putBoolean(\"whitelistRestore\", whitelistRestore);")
            && main.contains("whitelistRestore = state.getBoolean(\"whitelistRestore\", false);")
            && main.contains("private void setWhitelistRestore(boolean restore)"),
        "whitelist add/restore toggle state survives a recreate");
    for (String key : new String[] {"notify_whitelist_title", "notify_whitelist_caption", "notify_whitelist_none",
        "notify_whitelist_copy", "notify_whitelist_copied", "notify_whitelist_hint",
        "notify_whitelist_show_restore", "notify_whitelist_show_add", "notify_whitelist_restore_caption",
        "notify_whitelist_restore_copy", "notify_whitelist_restore_copied", "notify_whitelist_restore_hint"}) {
      check(Lang.hasKey(key), "whitelist Lang key exists: " + key);
    }
    for (String code : Lang.CODES) {
      check(!Lang.raw(code, "notify_whitelist_title").equals("notify_whitelist_title")
              && !Lang.raw(code, "notify_whitelist_copy").equals("notify_whitelist_copy")
              && !Lang.raw(code, "notify_whitelist_show_restore").equals("notify_whitelist_show_restore")
              && !Lang.raw(code, "notify_whitelist_restore_caption").equals("notify_whitelist_restore_caption"),
          code + " translates the whitelist section strings (add + restore)");
    }
    eq("3개 ADB 명령 복사", Lang.format("ko", "notify_whitelist_copy", 3), "ko whitelist copy button");
    check(Lang.format("ko", "notify_whitelist_copied", 2).contains("2"), "ko copied toast includes the count");
    check(Lang.format("ko", "notify_whitelist_caption", 3).contains("3"), "ko caption includes the count");
    // v0.0.6: restore (-) commands + injection/count/copy-format audit.
    eq("adb shell dumpsys deviceidle whitelist -", BatteryWhitelist.ADB_REMOVE_PREFIX,
        "restore prefix is the standard removal command");
    eq(Arrays.asList("com.kakao.talk"),
        BatteryWhitelist.exemptTracked(tracked, installed, exempt),
        "exemptTracked lists installed tracked apps that are already battery-exempt");
    eq("adb shell dumpsys deviceidle whitelist -com.kakao.talk",
        BatteryWhitelist.adbRestoreScript(Arrays.asList("com.kakao.talk")),
        "restore script uses the - prefix for each exempt package");
    check(BatteryWhitelist.exemptTracked(null, installed, exempt).isEmpty()
            && BatteryWhitelist.exemptTracked(tracked, null, exempt).isEmpty()
            && BatteryWhitelist.exemptTracked(tracked, installed, null).isEmpty(),
        "exemptTracked treats null inputs as empty");
    eq(Arrays.asList("com.a.one", "com.b.two"),
        BatteryWhitelist.exemptTracked(
            Arrays.asList("com.a.one", "com.a.one", "com.b.two", "com.gone.app", "bad pkg"),
            Arrays.asList("com.a.one", "com.b.two"),
            Arrays.asList("com.a.one", "com.b.two")),
        "exemptTracked validates, filters uninstalled/invalid and de-duplicates in order");
    eq("", BatteryWhitelist.adbRestoreScript(null), "null list -> empty restore script");
    eq("", BatteryWhitelist.adbRestoreScript(Collections.emptyList()), "empty list -> empty restore script");
    eq("adb shell dumpsys deviceidle whitelist -com.a.one",
        BatteryWhitelist.adbRestoreScript(Arrays.asList("com.a.one", "com.a.one", "bad pkg", "com.a.one;rm")),
        "restore script filters invalid and duplicate packages");
    // Shell metacharacters, separators and control characters can never reach a command line.
    String[] hostile = {"com.kakao.talk; rm -rf /", "com.kakao.talk && id", "com.kakao.talk | id",
        "com.kakao.talk$(id)", "com.kakao.talk`id`", "com.kakao.talk\nadb shell ls",
        "com.kakao.talk\r\nid", "com.kakao.talk\tid", "com.kakao.talk com.other.app",
        "com.kakao.talk'", "com.kakao.talk\"", "com.kakao.talk>out", "com.kakao.talk<in",
        "com.kakao.talk\\x", "com.kakao.talk/id", "com.kakao.talk-id", "com.kakao.talk\u0000",
        "com.kakao.talk\u00A0", "com.kakao.talk$", "com.kakao.talk*", "com.kakao.talk?",
        "com.kakao.talk[0]", "com.kakao.talk~", "com.kakao.talk#", "com.kakao.talk%PATH%",
        "com.kakao.talk(unclosed", "com.kakao.talk,com.other.app", "com.kakao.talk:80"};
    for (String bad : hostile) {
      String shown = bad.replace("\n", "\\n").replace("\r", "\\r");
      check(!TrackerApps.isValidPackage(bad), "validator rejects hostile package: " + shown);
      check(BatteryWhitelist.needWhitelist(
              Arrays.asList(bad, "com.good.app"), Arrays.asList(bad, "com.good.app"), Collections.emptyList())
              .equals(Collections.singletonList("com.good.app")),
          "needWhitelist drops hostile entry: " + shown);
      check(BatteryWhitelist.exemptTracked(
              Arrays.asList(bad, "com.good.app"), Arrays.asList(bad, "com.good.app"),
              Arrays.asList(bad, "com.good.app"))
              .equals(Collections.singletonList("com.good.app")),
          "exemptTracked drops hostile entry: " + shown);
      check(BatteryWhitelist.adbScript(Collections.singletonList(bad)).isEmpty(),
          "adbScript builds no command from hostile entry: " + shown);
      check(BatteryWhitelist.adbRestoreScript(Collections.singletonList(bad)).isEmpty(),
          "adbRestoreScript builds no command from hostile entry: " + shown);
    }
    eq("adb shell dumpsys deviceidle whitelist +com.foo_bar.baz2",
        BatteryWhitelist.adbScript(Collections.singletonList("com.foo_bar.baz2")),
        "valid underscore/digit package still produces a command");
    // 0 / 1 / many packages + copy format.
    eq("", BatteryWhitelist.adbScript(Collections.emptyList()), "0 packages -> no lines");
    eq(1, BatteryWhitelist.adbScript(Collections.singletonList("com.a.one")).split("\n").length,
        "1 package -> 1 line");
    List<String> many = new ArrayList<>();
    for (int i = 0; i < 120; i++) many.add("com.example.app" + i);
    String manyScript = BatteryWhitelist.adbScript(many);
    String[] manyLines = manyScript.split("\n", -1);
    eq(120, manyLines.length, "120 packages -> 120 lines");
    eq("adb shell dumpsys deviceidle whitelist +com.example.app0", manyLines[0], "first line in order");
    eq("adb shell dumpsys deviceidle whitelist +com.example.app119", manyLines[119], "last line in order");
    check(!manyScript.contains("\r") && !manyScript.endsWith("\n") && !manyScript.contains("\n\n"),
        "copy format: LF separated, no CR, no trailing or blank line");
    boolean shapeOk = true;
    for (String line : manyLines) {
      if (!line.matches("adb shell dumpsys deviceidle whitelist \\+[A-Za-z0-9_.]+")) shapeOk = false;
    }
    check(shapeOk, "every add line is exactly adb shell dumpsys deviceidle whitelist +<pkg>");
    String manyRestore = BatteryWhitelist.adbRestoreScript(many);
    String[] manyRestoreLines = manyRestore.split("\n", -1);
    eq(120, manyRestoreLines.length, "120 restore lines");
    check(manyRestoreLines[0].equals("adb shell dumpsys deviceidle whitelist -com.example.app0")
            && manyRestoreLines[119].equals("adb shell dumpsys deviceidle whitelist -com.example.app119")
            && !manyRestore.contains(" +")
            && !manyRestore.contains("\r") && !manyRestore.endsWith("\n"),
        "restore lines only use the - removal prefix, in order, LF only");
    // Source: the builder is copy-only — nothing in it can execute a command.
    String whitelistSrc = readQuiet("src/dev/warage/padguard/BatteryWhitelist.java");
    check(!whitelistSrc.contains("Runtime") && !whitelistSrc.contains("ProcessBuilder")
            && !whitelistSrc.contains("startActivity") && !whitelistSrc.contains(".exec("),
        "BatteryWhitelist never executes anything");
    // 360 dp single-column labels stay compact in all six languages.
    for (String code : Lang.CODES) {
      check(Lang.t(code, "notify_whitelist_show_restore").length() <= 30,
          code + " show-restore toggle label compact: " + Lang.t(code, "notify_whitelist_show_restore"));
      check(Lang.t(code, "notify_whitelist_show_add").length() <= 30,
          code + " show-add toggle label compact: " + Lang.t(code, "notify_whitelist_show_add"));
      check(Lang.format(code, "notify_whitelist_restore_copy", 8).length() <= 34,
          code + " restore copy label compact: " + Lang.format(code, "notify_whitelist_restore_copy", 8));
    }
    eq("8개 되돌리기 명령 복사", Lang.format("ko", "notify_whitelist_restore_copy", 8),
        "ko restore copy button includes the count");
    check(Lang.format("ko", "notify_whitelist_restore_copied", 8).contains("8"),
        "ko restore copied toast includes the count");
    check(Lang.format("ko", "notify_whitelist_restore_caption", 2).contains("2"),
        "ko restore caption includes the count");
    check(Lang.t("ko", "notify_whitelist_restore_hint").contains("-"),
        "ko restore hint explains the - command");
  }

  /**
   * v0.0.6 audit: malformed-object reasons, control/Unicode characters, exportedAt bounds,
   * v1/v2 + future schema handling, duplicate packages and partial-list merge vs replace.
   */
  private static void backupAudit() {
    // Truncated / unbalanced JSON objects are bad_json, not "no packages".
    check(TrackerBackup.REASON_BAD_JSON.equals(TrackerBackup.parse("{").reason), "{ alone -> bad_json");
    check(TrackerBackup.REASON_BAD_JSON.equals(TrackerBackup.parse("{\"app\":\"PadGuard\"").reason),
        "unterminated backup object -> bad_json");
    check(TrackerBackup.REASON_BAD_JSON.equals(
            TrackerBackup.parse("{\"app\":\"PadGuard\",\"packages\":[\"com.a.b\"]").reason),
        "object missing its closing brace -> bad_json");
    check(TrackerBackup.REASON_NO_PACKAGES.equals(TrackerBackup.parse("{\"app\":\"PadGuard\"}").reason),
        "a closed backup object without packages still reports no_packages");
    check(TrackerBackup.parse("{\"packages\":[\"com.a.b\"]} trailing").valid,
        "trailing bytes after a closed object are still tolerated");
    check(TrackerBackup.parse("{\"note\":\"}\",\"packages\":[\"com.a.b\"]}").valid,
        "a closing brace inside a string does not count as the object end");

    // Raw line breaks / control characters can never smuggle a package into the list.
    check(TrackerBackup.REASON_BAD_JSON.equals(TrackerBackup.parse("[\"com.a.b\\\n\",\"com.c.d\"]").reason),
        "a backslash before a raw newline is malformed JSON (v0.0.6)");
    check(TrackerBackup.REASON_BAD_JSON.equals(TrackerBackup.parse("[\"com.a.b\r\n\"]").reason),
        "a raw CR/LF inside a JSON string is malformed JSON");
    TrackerBackup.Result ctrl = TrackerBackup.parse(
        "[\"com.a.b\\u0000\",\"com.a.b\\u0007\",\"com.a.b\\u001f\",\"com.c.d\"]");
    check(ctrl.valid && ctrl.ignored == 3 && ctrl.packages.equals(Collections.singletonList("com.c.d")),
        "control-character package entries are skipped and counted");
    TrackerBackup.Result badUtf = TrackerBackup.parse(
        "[\"com.a.b\uFFFD\",\"com.a.b\uD800\",\"com.a.b\u00A0\",\"com.c.d\"]");
    check(badUtf.valid && badUtf.ignored == 3 && badUtf.packages.equals(Collections.singletonList("com.c.d")),
        "replacement char, lone surrogate and NBSP entries are skipped and counted");
    TrackerBackup.Result plainCtrl = TrackerBackup.parse("com.a.b\u0000,com.c.d");
    check(plainCtrl.valid && plainCtrl.ignored == 1
            && plainCtrl.packages.equals(Collections.singletonList("com.c.d")),
        "plain list with a NUL-suffixed entry keeps the valid one");

    // exportedAt: a well-formed ISO-8601 value up to 40 chars kept; 41+ / unsafe / malformed dropped
    // (never break the JSON; v0.1.13 also rejects junk like "hello" or "2026-99-99").
    String at40 = "2026-12-26T04:30:00.12345678901234+09:00";
    eq(40, at40.length(), "test exportedAt is 40 chars");
    check(TrackerBackup.exportJson(Collections.singletonList("com.a.b"), at40)
            .contains("\"exportedAt\":\"" + at40 + "\""), "a 40-char exportedAt is kept");
    check(!TrackerBackup.exportJson(Collections.singletonList("com.a.b"), at40 + "0").contains("exportedAt"),
        "a 41-char exportedAt is omitted");
    for (String unsafe : new String[] {at40 + "\n", "abc\"def", "2026-12-26\u0000", "2026 12 26"}) {
      check(!TrackerBackup.exportJson(Collections.singletonList("com.a.b"), unsafe).contains("exportedAt"),
          "unsafe exportedAt omitted: " + unsafe.replace("\n", "\\n"));
    }
    for (String malformed : new String[] {"hello", "2026-99-99", "2026-02-30", "2026-12-26T25:00:00Z",
        "2026-12-26T04:60:00Z", "2026-12-26T04:30:00+9:00", "2026-12-26T04", "2026-12-26T04:30:00.Z"}) {
      check(!TrackerBackup.exportJson(Collections.singletonList("com.a.b"), malformed).contains("exportedAt"),
          "malformed exportedAt omitted on export: " + malformed);
      TrackerBackup.Result badAt = TrackerBackup.parse(
          "{\"schema\":2,\"exportedAt\":\"" + malformed + "\",\"packages\":[\"com.a.b\"]}");
      check(badAt.valid && badAt.exportedAt.isEmpty()
              && badAt.packages.equals(Collections.singletonList("com.a.b")),
          "malformed exportedAt dropped on parse, packages still restore: " + malformed);
    }
    for (String goodAt : new String[] {"2026-12-26", "2026-12-26T04:30", "2026-12-26T04:30:00",
        "2026-12-26T04:30:00Z", "2026-12-26T04:30:00+09:00", "2026-12-26T04:30:00-0530",
        "2026-12-26 04:30:00.5+09:00", "2024-02-29T00:00:00Z"}) {
      TrackerBackup.Result okAtGood = TrackerBackup.parse(
          "{\"schema\":2,\"exportedAt\":\"" + goodAt + "\",\"packages\":[\"com.a.b\"]}");
      check(okAtGood.valid && goodAt.equals(okAtGood.exportedAt),
          "well-formed ISO exportedAt kept: " + goodAt);
    }
    check(TrackerBackup.parse(
            "{\"schema\":2,\"exportedAt\":\"2025-02-29T00:00:00Z\",\"packages\":[\"com.a.b\"]}").exportedAt.isEmpty(),
        "Feb 29 in a non-leap year is malformed and dropped");
    TrackerBackup.Result longAt = TrackerBackup.parse(
        "{\"schema\":2,\"exportedAt\":\"" + at40 + "0\",\"packages\":[\"com.a.b\"]}");
    check(longAt.valid && longAt.exportedAt.isEmpty(),
        "a 41-char exportedAt in a pasted backup is dropped, packages still restore");
    TrackerBackup.Result escAt = TrackerBackup.parse(
        "{\"schema\":2,\"exportedAt\":\"2026-12-26T04:30:00+09:00\\u0000\",\"packages\":[\"com.a.b\"]}");
    check(escAt.valid && escAt.exportedAt.isEmpty(), "escaped control char in exportedAt -> dropped");
    TrackerBackup.Result okAt = TrackerBackup.parse(
        "{\"schema\":2,\"exportedAt\":\"" + at40 + "\",\"packages\":[\"com.a.b\"]}");
    eq(at40, okAt.exportedAt, "a 40-char exportedAt round-trips through parse");

    // v1 / v2 compatibility and future schema rejection.
    check(TrackerBackup.parse(
            "{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"version\":1,\"packages\":[\"com.a.b\"]}").valid,
        "legacy v1 backup (version:1) restores");
    check(TrackerBackup.parse(
            "{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"schema\":2,\"exportedAt\":\"2026-12-26T04:30:00+09:00\",\"packages\":[\"com.a.b\"]}").valid,
        "v2 backup restores");
    for (String s : new String[] {"0", "-1", "3", "99", "9999999", "\"x\"", "2.0"}) {
      check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(
              TrackerBackup.parse("{\"schema\":" + s + ",\"packages\":[\"com.a.b\"]}").reason),
          "schema " + s + " -> unsupported_schema");
    }
    // v0.2.0 audit: a bare non-JSON token (12abc) is no longer a schema value — the official
    // object grammar now rejects non-JSON scalars as bad_json.
    check(TrackerBackup.REASON_BAD_JSON.equals(
            TrackerBackup.parse("{\"schema\":12abc,\"packages\":[\"com.a.b\"]}").reason),
        "schema 12abc (bare word, not JSON) -> bad_json");
    for (String s : new String[] {"null", "true", "false"}) {
      TrackerBackup.Result wrongType = TrackerBackup.parse("{\"schema\":" + s + ",\"packages\":[\"com.a.b\"]}");
      check(TrackerBackup.REASON_FIELD_TYPE.equals(wrongType.reason) && "schema".equals(wrongType.field),
          "schema " + s + " -> field_type naming the schema field (v0.1.11)");
    }
    check(TrackerBackup.parse("{\"schema\":\"2\",\"packages\":[\"com.a.b\"]}").valid,
        "quoted schema \"2\" accepted");
    check(TrackerBackup.parse("{\"schema\":1,\"packages\":[\"com.a.b\"]}").valid, "schema 1 accepted");
    check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(
            TrackerBackup.parse("{\"version\":2,\"packages\":[\"com.a.b\"]}").reason),
        "legacy version 2 rejected");
    check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(
            TrackerBackup.parse("{\"app\":\"Other\",\"schema\":2,\"packages\":[\"com.a.b\"]}").reason),
        "foreign app rejected");
    check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(
            TrackerBackup.parse("{\"type\":\"other\",\"schema\":2,\"packages\":[\"com.a.b\"]}").reason),
        "foreign type rejected");

    // Duplicates across JSON / plain / merge.
    eq(Arrays.asList("com.a.b", "com.c.d", "Com.A.B"),
        TrackerBackup.parse("[\"com.a.b\",\"com.c.d\",\"com.a.b\",\" com.a.b \",\"Com.A.B\"]").packages,
        "JSON duplicates removed in order; case is kept as a distinct package name");
    check(TrackerBackup.parse("[\"com.a.b\",\"com.a.b\"]").ignored == 0,
        "a duplicate entry is not counted as ignored");
    eq(Arrays.asList("com.a.b", "com.c.d", "com.e.f"),
        TrackerBackup.merge(
            Arrays.asList("com.a.b", "bad pkg", "com.a.b", "com.c.d"),
            Arrays.asList("com.c.d", "com.e.f", "bad pkg")),
        "merge validates and de-duplicates both the current and the restored list");
    TrackerBackup.Result spacedPrefix = TrackerBackup.parse("package: com.a.b\npackage:com.c.d\npackage: com.a.b");
    check(spacedPrefix.valid && spacedPrefix.ignored == 0
            && spacedPrefix.packages.equals(Arrays.asList("com.a.b", "com.c.d")),
        "a bare 'package:' token from 'package: <pkg>' is not counted as an ignored entry (v0.0.6)");

    // Partial valid lists: merge adds only the valid new ones; replace drops the old list.
    TrackerBackup.Result partial = TrackerBackup.parse("[\"com.kakao.talk\",\"bad pkg\",\"com.new.app\",42]");
    check(partial.valid && partial.ignored == 2
            && partial.packages.equals(Arrays.asList("com.kakao.talk", "com.new.app")),
        "partially valid list reports the valid packages and the skipped count");
    List<String> current = Arrays.asList("com.kakao.talk", "com.sampleapp");
    eq(Arrays.asList("com.kakao.talk", "com.sampleapp", "com.new.app"),
        TrackerBackup.merge(current, partial.packages),
        "partial list merged keeps current order and adds new only");
    eq(Arrays.asList("com.kakao.talk", "com.new.app"), TrackerBackup.merge(null, partial.packages),
        "partial list replace drops the old list");
    eq(current, TrackerBackup.merge(current, TrackerBackup.parse("bad only").packages),
        "an invalid-only paste merges as a no-op");
  }

  private static int count(String haystack, String needle) {
    int n = 0, i = 0;
    while ((i = haystack.indexOf(needle, i)) >= 0) {
      n++;
      i += needle.length();
    }
    return n;
  }

  private static String methodBody(String src, String signature) {
    int i = src.indexOf(signature);
    check(i >= 0, "method found: " + signature);
    int depth = 0;
    int j = src.indexOf('{', i);
    for (int k = j; k < src.length(); k++) {
      char ch = src.charAt(k);
      if (ch == '{') depth++;
      else if (ch == '}') {
        depth--;
        if (depth == 0) return src.substring(j, k + 1);
      }
    }
    return src.substring(j);
  }

  /**
   * v0.0.7 audit: quick-search filter (TrackerApps.matchesQuery/filterQuery), lone-CR line breaks,
   * Unicode separators in plain restores, 0/1/200-package round trips and the UI source
   * contracts for the tracked-list search, the battery-exemption count badge and the per-render
   * snapshot.
   */
  private static void v007Audit() {
    // --- TrackerApps.matchesQuery / filterQuery ---
    List<String> ordered = Arrays.asList(
        "com.kakao.talk", "com.google.android.gm", "dev.warage.padcts", "com.gone.app", null);
    Map<String, String> labels = new HashMap<>();
    labels.put("com.kakao.talk", "카카오톡");
    labels.put("com.google.android.gm", "Gmail");
    labels.put("dev.warage.padcts", "PadCTS");
    eq(Arrays.asList("com.kakao.talk", "com.google.android.gm", "dev.warage.padcts", "com.gone.app"),
        TrackerApps.filterQuery(ordered, labels, ""), "blank query keeps every row in order (null skipped)");
    eq(Arrays.asList("com.kakao.talk"), TrackerApps.filterQuery(ordered, labels, "카카오"),
        "Korean app name substring matches");
    eq(Arrays.asList("com.kakao.talk"), TrackerApps.filterQuery(ordered, labels, "  KAKAO  "),
        "query is trimmed and case-insensitive");
    eq(Arrays.asList("com.google.android.gm"), TrackerApps.filterQuery(ordered, labels, "gmail"),
        "English label substring matches");
    eq(Arrays.asList("dev.warage.padcts"), TrackerApps.filterQuery(ordered, labels, "padcts"),
        "label substring matches case-insensitively");
    eq(Arrays.asList("com.google.android.gm"), TrackerApps.filterQuery(ordered, labels, "android.gm"),
        "package-name substring matches");
    eq(Arrays.asList("com.gone.app"), TrackerApps.filterQuery(ordered, labels, "gone"),
        "an uninstalled tracked row (label = package) is searchable by package");
    eq(Collections.emptyList(), TrackerApps.filterQuery(ordered, labels, "zzz-no-such"),
        "no match -> empty list");
    eq(Arrays.asList("com.kakao.talk", "com.google.android.gm", "dev.warage.padcts", "com.gone.app"),
        TrackerApps.filterQuery(ordered, null, ""),
        "null labels + blank query still keeps the order (null entry skipped)");
    eq(Arrays.asList("dev.warage.padcts"), TrackerApps.filterQuery(ordered, null, "padcts"),
        "null labels still searches the package name");
    eq(Collections.emptyList(), TrackerApps.filterQuery(null, labels, "x"), "null list -> empty");
    check(TrackerApps.matchesQuery("com.a.b", null, null)
            && TrackerApps.matchesQuery("com.a.b", null, "   "),
        "null/blank query matches everything");
    check(!TrackerApps.matchesQuery(null, null, "x"), "null pkg and label never match a real query");
    check(TrackerApps.matchesQuery("jp.co.paypay", "ペイペイ", "ペイ"), "Japanese label substring");
    check(TrackerApps.matchesQuery("com.a.b", "Café", "CAFÉ"), "Unicode case folding in labels");

    // --- line breaks: LF, CRLF and a lone CR (v0.0.7) ---
    eq(Arrays.asList("com.a.one", "com.b.two"), TrackerApps.parse("com.a.one\rcom.b.two"),
        "TrackerApps.parse splits a lone CR line break");
    eq(Arrays.asList("com.a.one", "com.b.two"), TrackerApps.parse("com.a.one\r\ncom.b.two"),
        "CRLF still parses");
    eq(Arrays.asList("com.a.one", "com.b.two"), TrackerApps.parse("\rcom.a.one\r\rcom.b.two\r"),
        "blank CR lines and outer CRs are ignored");

    // --- Unicode separators in plain restores (v0.0.7) ---
    for (String sep : new String[] {"\u3000", "\u00A0", "\uFF0C", "\uFF1B", "\u3001", "\u200B"}) {
      String name = "U+" + Integer.toHexString(sep.charAt(0)).toUpperCase(java.util.Locale.ROOT);
      TrackerBackup.Result r = TrackerBackup.parse("com.a.one" + sep + "com.b.two");
      check(r.valid && r.ignored == 0
              && r.packages.equals(Arrays.asList("com.a.one", "com.b.two")),
          "plain restore splits on Unicode separator " + name);
    }
    TrackerBackup.Result mixedUnicode = TrackerBackup.parse(
        "package: com.a.one\u3000com.b.two、com.c.three，com.d.four；com.e.five\u00A0com.f.six");
    check(mixedUnicode.valid && mixedUnicode.ignored == 0 && mixedUnicode.packages.size() == 6,
        "mixed package: prefix + CJK/Unicode separators restore all six entries");
    TrackerBackup.Result ctrlStillBad = TrackerBackup.parse("com.a.one\u0000,com.b.two");
    check(ctrlStillBad.valid && ctrlStillBad.ignored == 1
            && ctrlStillBad.packages.equals(Collections.singletonList("com.b.two")),
        "a NUL-suffixed token is still skipped and counted (separator rewrite keeps the v0.0.6 rule)");
    eq(0, TrackerBackup.parse("package: com.a.one").ignored,
        "package: bare prefix is still not counted");

    // --- 0 / 1 / 200 packages ---
    check(TrackerBackup.REASON_EMPTY_LIST.equals(
            TrackerBackup.parse(TrackerBackup.exportJson(Collections.<String>emptyList())).reason),
        "0 packages: empty export round-trips to empty_list");
    eq(Collections.singletonList("com.a.one"), TrackerBackup.parse("[\"com.a.one\"]").packages,
        "1 package: JSON array restores");
    eq("adb shell dumpsys deviceidle whitelist +com.a.one",
        BatteryWhitelist.adbScript(BatteryWhitelist.needWhitelist(
            Collections.singletonList("com.a.one"), Collections.singletonList("com.a.one"),
            Collections.<String>emptyList())),
        "1 package: one ADB line");
    check(BatteryWhitelist.needWhitelist(Collections.<String>emptyList(),
            Collections.<String>emptyList(), Collections.<String>emptyList()).isEmpty(),
        "0 packages: nothing to whitelist");

    List<String> big = new ArrayList<>();
    for (int i = 0; i < 200; i++) big.add("com.example.app" + i);
    TrackerBackup.Result bigRt = TrackerBackup.parse(TrackerBackup.exportJson(big));
    check(bigRt.valid && bigRt.ignored == 0 && bigRt.packages.equals(big),
        "200 packages: backup export/parse round-trips in order");
    check(TrackerApps.parse(TrackerApps.serialize(big)).equals(big),
        "200 packages: serialize/parse round-trips");
    Map<String, String> bigLabels = new HashMap<>();
    for (String p : big) bigLabels.put(p, "App " + p.substring(p.lastIndexOf('.') + 1));
    eq(111, TrackerApps.filterQuery(big, bigLabels, "app1").size(),
        "200 packages: search 'app1' matches app1, app10-19 and app100-199");
    eq(200, TrackerApps.filterQuery(big, bigLabels, "App ").size(),
        "200 packages: searching the label prefix matches every row");
    List<String> oneExempt = Collections.singletonList(big.get(0));
    List<String> need200 = BatteryWhitelist.needWhitelist(big, big, oneExempt);
    List<String> exempt200 = BatteryWhitelist.exemptTracked(big, big, oneExempt);
    eq(199, need200.size(), "200 tracked with 1 exempt -> 199 need an exemption");
    eq(1, exempt200.size(), "200 tracked with 1 exempt -> 1 already exempt");
    eq(199, BatteryWhitelist.adbScript(need200).split("\n", -1).length,
        "199 needed packages -> 199 lines, no trailing newline");
    eq("adb shell dumpsys deviceidle whitelist -com.example.app0",
        BatteryWhitelist.adbRestoreScript(exempt200), "the exempt one has a restore line");
    check(!BatteryWhitelist.adbScript(need200).contains("com.example.app0\n")
            && !BatteryWhitelist.adbScript(need200).endsWith("com.example.app0"),
        "the already-exempt package stays out of the add block");

    // --- MainActivity source contracts (v0.0.7) ---
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    for (String needle : new String[] {
      "Map<String, TrackedRow> rows = new LinkedHashMap<>()",
      "trackedRows = rows;",
      "notify_list_search_hint",
      "listSearch.setMinHeight(dp(UiMetrics.SEARCH_FIELD_HEIGHT_DP))",
      "listSearch.addTextChangedListener(",
      "populateTrackedList(\n            listBox,\n            listSearchInfo,\n            baseOrdered,\n            attention,\n            searchScores,\n            searchLabels,\n            notifyListQuery)"
    }) {
      check(trackedCard.contains(needle), "tracked list card v0.0.7 has: " + needle);
    }
    check(main.contains("private String notifyListQuery = \"\";")
            && main.contains("out.putString(\"notifyListQuery\", notifyListQuery);")
            && main.contains("notifyListQuery = lq == null ? \"\" : lq;")
            && main.contains("notifyListQuery = s == null ? \"\" : s.toString();"),
        "tracked-list search text survives a recreate and follows typing");
    String pop = methodBody(main, "private void populateTrackedList(");
    check(pop.contains("TrackerApps.summarize(\n            base, attention, notifyOnlyAttention, notifyOnlyLowScore, scores, labels, query);")
            && pop.contains("addTrackedAppRow(card, s.rows.get(i), i == 0)")
            && pop.contains("card.removeAllViews();")
            && pop.contains("notify_list_search_count")
            && pop.contains("addZeroResultBlock(card, s);"),
        "search filters in place from the snapshot and redraws rows by package (v0.2.0: zero rows draw the reset block)");
    String row = methodBody(main, "private void addTrackedAppRow(LinearLayout parent, final String pkg, boolean first)");
    check(row.contains("TrackedRow snap = trackedRows == null ? null : trackedRows.get(pkg);")
            && row.contains("snap.installed") && row.contains("snap.exempt")
            && row.contains("snap.notifState") && row.contains("snap.icon"),
        "rows reuse the per-render snapshot instead of repeating live checks");
    String whitelist = methodBody(main, "private void buildWhitelistSection(LinearLayout card)");
    check(whitelist.contains("notify_whitelist_badge_label")
            && whitelist.contains("notify_whitelist_badge_pill")
            && whitelist.contains("Lang.f(\"notify_whitelist_badge_pill\", need.size(), exemptTracked.size())")
            && whitelist.contains("pillRow(")
            && whitelist.contains("trackedRows.get(pkg)"),
        "battery-whitelist block shows the needed-vs-exempt badge and reuses the snapshot");
    String manifest = readQuiet("AndroidManifest.xml");
    check(manifest.contains("android:configChanges=\"uiMode|orientation|screenSize|"),
        "MainActivity handles rotation itself so input/search/dialog state is kept");
    for (String key : new String[] {"notify_list_search_hint", "notify_list_search_count",
        "notify_list_search_none", "notify_whitelist_badge_label", "notify_whitelist_badge_pill"}) {
      check(Lang.hasKey(key), "v0.0.7 Lang key exists: " + key);
    }
    check(Lang.format("ko", "notify_list_search_count", 3).contains("3"),
        "search count label formats the number");
    String badge = Lang.format("ko", "notify_whitelist_badge_pill", 2, 5);
    check(badge.contains("2") && badge.contains("5"), "badge pill formats needed and done counts");
    for (String code : Lang.CODES) {
      check(Lang.format(code, "notify_list_search_count", 3).contains("3")
              && Lang.format(code, "notify_whitelist_badge_pill", 2, 5).contains("2")
              && Lang.format(code, "notify_whitelist_badge_pill", 2, 5).contains("5"),
          code + " v0.0.7 labels keep their placeholders");
    }
  }

  /**
   * v0.0.8 audit: tracked-list sort toggle (attention first ↔ by name), 500-package bulk restore
   * and whitelist performance/duplicates, deep nested JSON without StackOverflowError, unpaired
   * surrogate handling (raw chars, backslash-u escapes and invalid UTF-8 bytes), and the saved/reapplied
   * input/search/filter/sort state for rotation and night/day switches.
   */
  private static void v008Audit() {
    // --- sort toggle: TrackerApps.nameOrder / sortedForDisplay ---
    List<String> pkgs = Arrays.asList("com.kakao.talk", "com.google.android.gm", "dev.warage.padcts", "com.gone.app", null);
    Map<String, String> labels = new HashMap<>();
    labels.put("com.kakao.talk", "카카오톡");
    labels.put("com.google.android.gm", "Gmail");
    labels.put("dev.warage.padcts", "PadCTS");
    eq(Arrays.asList("com.gone.app", "com.google.android.gm", "dev.warage.padcts", "com.kakao.talk"),
        TrackerApps.nameOrder(pkgs, labels),
        "nameOrder sorts by display label (com.gone.app < Gmail < PadCTS < 카카오톡), null skipped");
    eq(Collections.emptyList(), TrackerApps.nameOrder(null, labels), "nameOrder(null) -> empty");
    eq(Arrays.asList("com.gone.app", "com.google.android.gm", "com.kakao.talk", "dev.warage.padcts"),
        TrackerApps.nameOrder(pkgs, null),
        "null labels -> sorted by package name");
    Map<String, String> caseLabels = new HashMap<>();
    caseLabels.put("a.one", "apple");
    caseLabels.put("b.two", "Banana");
    caseLabels.put("c.three", "apple");
    caseLabels.put("d.four", "  ");
    eq(Arrays.asList("a.one", "c.three", "b.two", "d.four"),
        TrackerApps.nameOrder(Arrays.asList("d.four", "c.three", "b.two", "a.one"), caseLabels),
        "nameOrder is case-insensitive and ties fall back to the package name; blank label -> package");
    eq(Arrays.asList("a.one", "a.one", "c.three"),
        TrackerApps.nameOrder(Arrays.asList("a.one", "b.two", "c.three", "a.one"),
            new HashMap<String, String>() {{
              put("a.one", "apple");
              put("b.two", "Banana");
              put("c.three", "apple");
            }}).subList(0, 3),
        "nameOrder keeps duplicate entries (no silent drop) and is stable on exact ties");
    List<String> attention = Arrays.asList("com.kakao.talk");
    eq(Arrays.asList("com.kakao.talk", "com.google.android.gm", "dev.warage.padcts", "com.gone.app"),
        TrackerApps.sortedForDisplay(pkgs, attention, labels, false).subList(0, 4),
        "sortedForDisplay(byName=false) puts attention apps first");
    eq(Arrays.asList("com.gone.app", "com.google.android.gm", "dev.warage.padcts", "com.kakao.talk"),
        TrackerApps.sortedForDisplay(pkgs, attention, labels, true),
        "sortedForDisplay(byName=true) ignores attention and sorts by name");
    // name order combines with the attention-only filter and the quick search (AND).
    List<String> onlyName = TrackerApps.filterAttention(
        TrackerApps.sortedForDisplay(pkgs, attention, labels, true), attention, true);
    eq(Collections.singletonList("com.kakao.talk"), onlyName,
        "by-name order + 점검 필요만 filter keeps only the attention app");
    eq(Arrays.asList("com.gone.app", "com.google.android.gm", "dev.warage.padcts"),
        TrackerApps.filterQuery(
            TrackerApps.sortedForDisplay(pkgs, attention, labels, true), labels, "g"),
        "search results keep the by-name order (com.gone.app/Gmail/warage contain 'g')");
    eq(Arrays.asList("com.gone.app", "com.google.android.gm", "dev.warage.padcts", "com.kakao.talk"),
        TrackerApps.nameOrder(TrackerApps.attentionFirst(pkgs, attention), labels),
        "nameOrder(attentionFirst(...)) is deterministic regardless of input order");

    // --- 500 packages: backup, whitelist, duplicates, search ---
    List<String> big = new ArrayList<>();
    for (int i = 0; i < 500; i++) big.add("com.example.app" + i);
    List<String> bigDup = new ArrayList<>(big);
    bigDup.addAll(big.subList(0, 50));
    bigDup.add("bad pkg");
    long t0 = System.nanoTime();
    TrackerBackup.Result bigRt = TrackerBackup.parse(TrackerBackup.exportJson(big));
    check(bigRt.valid && bigRt.ignored == 0 && bigRt.packages.size() == 500 && bigRt.packages.equals(big),
        "500 packages: export/parse round-trips all 500 in order");
    String jsonDup = "[";
    for (int i = 0; i < bigDup.size(); i++) {
      if (i > 0) jsonDup += ",";
      jsonDup += "\"" + bigDup.get(i) + "\"";
    }
    jsonDup += "]";
    TrackerBackup.Result bigDedup = TrackerBackup.parse(jsonDup);
    check(bigDedup.valid && bigDedup.packages.size() == 500 && bigDedup.ignored == 1,
        "500+50 duplicate input: duplicates removed in order, the one invalid entry counted");
    List<String> bigNeed = BatteryWhitelist.needWhitelist(bigDup, big, Collections.<String>emptyList());
    eq(500, bigNeed.size(), "500 tracked (with duplicates in the input) -> 500 whitelist needs, no duplicates");
    String bigScript = BatteryWhitelist.adbScript(bigNeed);
    eq(500, bigScript.split("\n", -1).length, "500 packages -> 500 ADB lines, no trailing newline");
    eq(500, BatteryWhitelist.adbRestoreScript(big).split("\n", -1).length, "500 packages -> 500 restore lines");
    check(bigScript.startsWith("adb shell dumpsys deviceidle whitelist +com.example.app0\n")
            && bigScript.endsWith("whitelist +com.example.app499"),
        "500-package script stays in tracked order");
    Map<String, String> bigLabels = new HashMap<>();
    for (String p : big) bigLabels.put(p, "App " + p.substring(p.lastIndexOf('.') + 1));
    eq(500, TrackerApps.nameOrder(big, bigLabels).size(), "500 packages: nameOrder keeps all 500");
    long elapsedMs = (System.nanoTime() - t0) / 1_000_000L;
    check(elapsedMs < 5000L, "500-package backup/whitelist/sort work stays fast (" + elapsedMs + " ms)");

    // --- deep nested JSON: no StackOverflowError, bounded time, rejected honestly ---
    StringBuilder deep = new StringBuilder("{\"packages\":[");
    for (int i = 0; i < 100000; i++) deep.append('[');
    deep.append("\"com.a.b\"");
    for (int i = 0; i < 100000; i++) deep.append(']');
    deep.append("]}");
    try {
      TrackerBackup.Result deepRes = TrackerBackup.parse(deep.toString());
      // v0.0.9: a nested element deeper than TrackerBackup.MAX_JSON_DEPTH (64) is refused right
      // away with too_deep (v0.0.8 reported no_valid_packages after scanning all 100k levels).
      check(!deepRes.valid && TrackerBackup.REASON_TOO_DEEP.equals(deepRes.reason) && deepRes.ignored == 0,
          "100k-deep nested array inside packages is rejected as too_deep (no recursion, no StackOverflowError)");
    } catch (StackOverflowError e) {
      check(false, "deep nested JSON must not overflow the stack");
    }
    StringBuilder deepArr = new StringBuilder();
    for (int i = 0; i < 100000; i++) deepArr.append('[');
    deepArr.append("\"com.a.b\"");
    for (int i = 0; i < 100000; i++) deepArr.append(']');
    try {
      TrackerBackup.Result deepArrRes = TrackerBackup.parse(deepArr.toString());
      check(!deepArrRes.valid, "100k-deep top-level array is rejected without crashing");
    } catch (StackOverflowError e) {
      check(false, "deep top-level array must not overflow the stack");
    }
    StringBuilder deepObj = new StringBuilder("{\"packages\":[");
    for (int i = 0; i < 50000; i++) deepObj.append('{');
    for (int i = 0; i < 50000; i++) deepObj.append('}');
    deepObj.append("]}");
    try {
      TrackerBackup.Result deepObjRes = TrackerBackup.parse(deepObj.toString());
      check(!deepObjRes.valid, "50k-deep nested objects in the packages array are rejected without crashing");
    } catch (StackOverflowError e) {
      check(false, "deep nested objects must not overflow the stack");
    }
    // An oversized brace run stays a bounded rejection (MAX_INPUT_CHARS).
    StringBuilder huge = new StringBuilder();
    for (int i = 0; i < 100; i++) huge.append('{');
    String hugeStr = huge.toString();
    check(TrackerBackup.REASON_BAD_JSON.equals(TrackerBackup.parse(hugeStr).reason),
        "a truncated deep object paste is bad_json");

    // --- unpaired surrogates (raw UTF-16 chars, backslash-u escapes, invalid UTF-8 bytes) ---
    String loneHi = "\uD800";
    String loneLo = "\uDC00";
    TrackerBackup.Result sur1 = TrackerBackup.parse("[\"com.a.b" + loneHi + "\",\"com.c.d\"]");
    check(sur1.valid && sur1.ignored == 1 && sur1.packages.equals(Collections.singletonList("com.c.d")),
        "raw lone high surrogate in a JSON entry is skipped and counted");
    TrackerBackup.Result sur2 = TrackerBackup.parse("com.a.b" + loneLo + ",com.c.d");
    check(sur2.valid && sur2.ignored == 1 && sur2.packages.equals(Collections.singletonList("com.c.d")),
        "raw lone low surrogate in a plain list is skipped and counted");
    TrackerBackup.Result sur3 = TrackerBackup.parse("[\"com.a.b\\uD800\",\"com.c.d\"]");
    check(sur3.valid && sur3.ignored == 1 && sur3.packages.equals(Collections.singletonList("com.c.d")),
        "lone surrogate escape \\uD800 in a JSON entry is skipped");
    TrackerBackup.Result sur4 = TrackerBackup.parse("[\"com.a.b\\uD83D\\uDE00\",\"com.c.d\"]");
    check(sur4.valid && sur4.ignored == 1 && sur4.packages.equals(Collections.singletonList("com.c.d")),
        "a valid surrogate pair escape (emoji) in an entry is still not a package");
    TrackerBackup.Result sur5 = TrackerBackup.parse(
        "{\"schema\":2,\"exportedAt\":\"2026-12-26T" + loneHi + "\",\"packages\":[\"com.a.b\"]}");
    check(sur5.valid && sur5.exportedAt.isEmpty() && sur5.packages.equals(Collections.singletonList("com.a.b")),
        "lone surrogate in exportedAt is dropped while the list still restores");
    String exported = TrackerBackup.exportJson(Arrays.asList("com.a.b" + loneHi, "com.c.d", loneLo));
    check(exported.equals(TrackerBackup.exportJson(Collections.singletonList("com.c.d"))),
        "exportJson never writes a surrogate-carrying entry");
    byte[] invalidUtf8 = new byte[] {(byte) 0xED, (byte) 0xA0, (byte) 0x80}; // UTF-8 encoding of a lone surrogate
    String decoded = new String(invalidUtf8, StandardCharsets.UTF_8);
    TrackerBackup.Result sur6 = TrackerBackup.parse("com.a.b" + decoded + ",com.c.d");
    check(sur6.valid && sur6.ignored == 1 && sur6.packages.equals(Collections.singletonList("com.c.d")),
        "a lone-surrogate UTF-8 byte sequence decoded as U+FFFD yields a skipped entry, not an exception");
    check(TrackerApps.filterQuery(pkgs, labels, "\uD800").isEmpty(),
        "searching with a lone surrogate matches nothing and never throws");
    check(TrackerApps.parse("com.a.b" + loneHi + "com.c.d").isEmpty(),
        "TrackerApps.parse rejects a surrogate-joined token");

    // --- MainActivity: sort toggle + saved/restored input, search, filter and sort state ---
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    for (String needle : new String[] {
      "LinearLayout sortRow = pairRow(card);",
      "Lang.t(\"notify_sort_attention\")",
      "Lang.t(\"notify_sort_name\")",
      "() -> setNotifySort(false)",
      "() -> setNotifySort(true)",
      "Views.chipState(attnSort, Lang.t(\"notify_sort_attention_desc\"), !notifySortByName && !notifySortLowScore)",
      "Views.chipState(nameSort, Lang.t(\"notify_sort_name_desc\"), notifySortByName)",
      "TrackerApps.sortedForDisplay(tracked, attention, labels, notifySortByName)",
      "TrackerApps.filterAttention(ordered, attention, notifyOnlyAttention)"
    }) {
      check(trackedCard.contains(needle), "tracked list card v0.0.8 has: " + needle);
    }
    check(trackedCard.indexOf("TrackerApps.sortedForDisplay(tracked, attention, labels, notifySortByName)")
            < trackedCard.indexOf("TrackerApps.filterAttention(ordered, attention, notifyOnlyAttention)")
            && trackedCard.indexOf("LinearLayout filterRow = pairRow(card);")
                < trackedCard.indexOf("LinearLayout sortRow = pairRow(card);"),
        "sort row sits under the filter row and the order is applied before the attention filter");
    check(trackedCard.indexOf("if (tracked.size() > 1)") > 0
            && trackedCard.contains("Views.caption(card, Lang.t(\"notify_sort_caption\"))"),
        "sort toggle row is only shown for more than one tracked app and keeps the display-only caption");
    String setSort = methodBody(main, "private void setNotifySort(boolean byName)");
    check(setSort.contains("if (notifySortByName == byName && !notifySortLowScore) return;")
            && setSort.contains("notifySortByName = byName;")
            && setSort.contains("notifySortLowScore = false;")
            && setSort.contains("render();"),
        "setNotifySort is a no-op for the current mode and re-renders otherwise");
    check(main.contains("private boolean notifySortByName;"),
        "sort mode is an instance field (kept across onConfigurationChanged re-renders)");
    check(main.contains("out.putBoolean(\"notifySortByName\", notifySortByName);")
            && main.contains("notifySortByName = state.getBoolean(\"notifySortByName\", false);"),
        "sort mode survives onSaveInstanceState/restoreState (recreate, process death)");
    // Every editable/stateful value is saved, restored and re-applied to its widget.
    check(main.contains("out.putString(\"notifyListQuery\", notifyListQuery);")
            && main.contains("out.putString(\"notifyQuery\", notifyQuery);")
            && main.contains("out.putBoolean(\"notifyOnlyAttention\", notifyOnlyAttention);")
            && main.contains("out.putBoolean(\"whitelistRestore\", whitelistRestore);")
            && main.contains("out.putString(\"backupInput\", backupInput);"),
        "tracked-list search, add-app search, attention filter, whitelist toggle and backup text are all saved");
    check(trackedCard.contains("listSearch.setText(notifyListQuery);")
            && trackedCard.contains("if (!notifyListQuery.isEmpty()) listSearch.setSelection(notifyListQuery.length());"),
        "the tracked-list search box is refilled (cursor at end) after a re-render/rotation");
    String addCard = methodBody(main, "private void buildAddAppCard(LinearLayout page)");
    check(addCard.contains("search.setText(notifyQuery);")
            && addCard.contains("populateSearchResults(results, notifyQuery);"),
        "the add-app search box and its results are restored after a re-render");
    String backupSection = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    check(backupSection.contains("input.setText(backupInput);") && backupSection.contains("input.setSelection(backupInput.length());"),
        "the backup paste box is restored after a re-render");
    check(trackedCard.contains("notifyOnlyAttention\n              ? Views.button(")
            && trackedCard.contains("notifyOnlyAttention\n              ? Views.primaryButton("),
        "the 전체 / 점검 필요만 buttons are redrawn from the saved filter state");
    String manifestText = readQuiet("AndroidManifest.xml");
    for (String change : new String[] {"uiMode", "orientation", "screenSize", "screenLayout",
        "smallestScreenSize", "keyboardHidden", "fontScale", "density", "locale", "layoutDirection"}) {
      check(manifestText.contains(change), "MainActivity handles " + change + " itself (state stays in the instance)");
    }
    String onConfig = methodBody(main, "public void onConfigurationChanged(Configuration newConfig)");
    check(onConfig.contains("applyLanguage();\n        render();\n        // v0.1.0: re-rendering in place does not rebuild an open dialog, so recolour it here.\n        restyleActiveDialog();\n        return;")
            && onConfig.indexOf("if (themeRecreate.onSystemThemeFlip(working()))") < onConfig.indexOf("render();"),
        "night/day flips re-render from the saved state (or defer the recreate while work is in flight) and recolour an open dialog");
    for (String key : new String[] {"notify_sort_attention", "notify_sort_name", "notify_sort_attention_desc", "notify_sort_name_desc"}) {
      check(Lang.hasKey(key), "v0.0.8 Lang key exists: " + key);
    }
    for (String code : Lang.CODES) {
      check(!Lang.raw(code, "notify_sort_attention").equals("notify_sort_attention")
              && !Lang.raw(code, "notify_sort_name").equals("notify_sort_name")
              && !Lang.raw(code, "notify_sort_attention_desc").equals("notify_sort_attention_desc")
              && !Lang.raw(code, "notify_sort_name_desc").equals("notify_sort_name_desc")
              && !Lang.raw(code, "notify_sort_caption").equals("notify_sort_caption"),
          code + " translates the v0.0.8 sort toggle strings");
      check(Lang.raw(code, "notify_sort_attention").length() <= 22
              && Lang.raw(code, "notify_sort_name").length() <= 22,
          code + " sort button labels stay compact in a 360 dp pair row");
    }
  }

  /**
   * v0.0.9 audit: JSON backups read top-level fields only (nested keys ignored) with a 64-level
   * nesting limit (too_deep), the SAF backup file helpers (BackupFile), the fresh-check clock stamp
   * (CheckStamp), 1000-package bulk work, and the MainActivity source contracts for the SAF
   * export/import buttons and the "방금 점검 · HH:mm" caption.
   */
  private static void v009Audit() {
    // --- 1. top-level field lookup: nested keys never shadow the real fields (v0.0.9) ---
    TrackerBackup.Result nestedApp = TrackerBackup.parse(
        "{\"meta\":{\"app\":\"OtherApp\",\"type\":\"other\",\"schema\":99},"
            + "\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"schema\":2,"
            + "\"packages\":[\"com.a.b\"]}");
    check(nestedApp.valid && nestedApp.packages.equals(Collections.singletonList("com.a.b")),
        "a nested {\"app\":...}/{\"type\":...} inside meta does not reject a real PadGuard backup (v0.0.9)");
    TrackerBackup.Result nestedPackages = TrackerBackup.parse(
        "{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"schema\":2,"
            + "\"meta\":{\"packages\":[\"com.fake.one\"]},\"packages\":[\"com.real.two\"]}");
    check(nestedPackages.valid && nestedPackages.packages.equals(Collections.singletonList("com.real.two")),
        "a nested meta.packages list is ignored; the top-level packages array is restored (v0.0.9)");
    TrackerBackup.Result nestedAfter = TrackerBackup.parse(
        "{\"schema\":2,\"packages\":[\"com.a.b\"],\"meta\":{\"packages\":[\"com.fake.one\"]}}");
    check(nestedAfter.valid && nestedAfter.packages.equals(Collections.singletonList("com.a.b")),
        "a nested packages key after the top-level one changes nothing");
    TrackerBackup.Result escapedKey = TrackerBackup.parse(
        "{\"\\u0061pp\":\"PadGuard\",\"schema\":2,\"packages\":[\"com.a.b\"]}");
    check(escapedKey.valid, "an escaped top-level key (\\u0061pp) still reads as app");
    TrackerBackup.Result colonInString = TrackerBackup.parse(
        "{\"note\":\"a:b,}]\\\"x\",\"schema\":2,\"packages\":[\"com.a.b\"]}");
    check(colonInString.valid && colonInString.packages.equals(Collections.singletonList("com.a.b")),
        "colons/commas/braces inside an earlier string value do not confuse the field scan");
    TrackerBackup.Result missingColon = TrackerBackup.parse("{\"app\" \"PadGuard\",\"packages\":[\"com.a.b\"]}");
    check(!missingColon.valid && TrackerBackup.REASON_BAD_JSON.equals(missingColon.reason),
        "a member without ':' is bad_json (v0.0.9: was quietly skipped and misread)");
    TrackerBackup.Result nestedThenForeign = TrackerBackup.parse(
        "{\"packages\":[\"com.a.b\"],\"app\":\"OtherApp\"}");
    check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(nestedThenForeign.reason),
        "a real top-level foreign app is still rejected even when packages comes first");
    check(TrackerBackup.parse("{\"apps\":\"x\",\"packages\":[\"com.a.b\"]}").valid,
        "a different top-level key (apps) is not mistaken for app");

    // --- 2. JSON nesting limit 64 -> too_deep (v0.0.9) ---
    eq(64, TrackerBackup.MAX_JSON_DEPTH, "TrackerBackup.MAX_JSON_DEPTH is 64");
    eq("too_deep", TrackerBackup.REASON_TOO_DEEP, "REASON_TOO_DEEP code");
    eq("backup_invalid_too_deep", TrackerBackup.reasonKey(TrackerBackup.REASON_TOO_DEEP),
        "too_deep reason lang key");
    for (int depth : new int[] {1, 32, 63, 64}) {
      StringBuilder ok = new StringBuilder("{\"meta\":");
      for (int i = 0; i < depth; i++) ok.append('[');
      for (int i = 0; i < depth; i++) ok.append(']');
      ok.append(",\"packages\":[\"com.a.b\"]}");
      TrackerBackup.Result r = TrackerBackup.parse(ok.toString());
      check(r.valid && r.packages.equals(Collections.singletonList("com.a.b")),
          "a " + depth + "-level nested value in another field is accepted (<= 64)");
    }
    StringBuilder deep65 = new StringBuilder("{\"meta\":");
    for (int i = 0; i < 65; i++) deep65.append('[');
    for (int i = 0; i < 65; i++) deep65.append(']');
    deep65.append(",\"packages\":[\"com.a.b\"]}");
    TrackerBackup.Result r65 = TrackerBackup.parse(deep65.toString());
    check(!r65.valid && TrackerBackup.REASON_TOO_DEEP.equals(r65.reason),
        "a 65-level nested value is rejected with too_deep before the packages array is even read");
    // The packages array itself is nesting level 1 of that value, so an element nested 63 levels
    // deep is 64 levels in total (skipped as one ignored item) and 64 levels is 65 -> too_deep.
    StringBuilder inPackagesOk = new StringBuilder("{\"packages\":[");
    for (int i = 0; i < 63; i++) inPackagesOk.append('[');
    for (int i = 0; i < 63; i++) inPackagesOk.append(']');
    inPackagesOk.append(",\"com.a.b\"]}");
    TrackerBackup.Result pk63 = TrackerBackup.parse(inPackagesOk.toString());
    check(!pk63.valid && TrackerBackup.REASON_FIELD_TYPE.equals(pk63.reason)
            && "packages[0]".equals(pk63.field) && pk63.packages.isEmpty(),
        "a nested non-string element inside packages is a field_type rejection naming packages[0] and imports nothing (v0.1.11)");
    StringBuilder inPackages64 = new StringBuilder("{\"packages\":[");
    for (int i = 0; i < 64; i++) inPackages64.append('[');
    for (int i = 0; i < 64; i++) inPackages64.append(']');
    inPackages64.append(",\"com.a.b\"]}");
    TrackerBackup.Result pk64 = TrackerBackup.parse(inPackages64.toString());
    check(!pk64.valid && TrackerBackup.REASON_TOO_DEEP.equals(pk64.reason) && pk64.ignored == 0,
        "a 64-level nested array element inside packages (65 levels with the array) is too_deep");
    // 100k nesting outside packages is refused fast as well.
    StringBuilder deepMeta = new StringBuilder("{\"meta\":");
    for (int i = 0; i < 100000; i++) deepMeta.append('{');
    for (int i = 0; i < 100000; i++) deepMeta.append('}');
    deepMeta.append(",\"packages\":[\"com.a.b\"]}");
    long tDeep = System.nanoTime();
    TrackerBackup.Result deepMetaRes = TrackerBackup.parse(deepMeta.toString());
    long deepMs = (System.nanoTime() - tDeep) / 1_000_000L;
    check(!deepMetaRes.valid && TrackerBackup.REASON_TOO_DEEP.equals(deepMetaRes.reason),
        "100k-deep nested objects in another field are too_deep");
    check(deepMs < 2000L, "too_deep is detected early, not after scanning the whole document (" + deepMs + " ms)");

    // --- 3. BackupFile helpers (SAF file export/import, no storage permission) ---
    java.util.TimeZone kst = java.util.TimeZone.getTimeZone("GMT+09:00");
    eq("PadGuard-backup-20261226-0630.json",
        BackupFile.suggestedName(1798234200000L, kst), "suggested file name in KST");
    eq("PadGuard-backup-20261225-2130.json",
        BackupFile.suggestedName(1798234200000L, java.util.TimeZone.getTimeZone("UTC")),
        "suggested file name in UTC");
    eq("PadGuard-backup-19700101-0000.json",
        BackupFile.suggestedName(0L, java.util.TimeZone.getTimeZone("UTC")),
        "epoch 0 still gives a valid file name");
    String nameNow = BackupFile.suggestedName(System.currentTimeMillis());
    check(nameNow.startsWith(BackupFile.PREFIX) && nameNow.endsWith(BackupFile.SUFFIX)
            && nameNow.matches("PadGuard-backup-\\d{8}-\\d{4}\\.json"),
        "default suggestion has the PadGuard-backup-YYYYMMDD-HHmm.json shape: " + nameNow);
    check(!nameNow.contains("/") && !nameNow.contains("\\\\") && !nameNow.contains(":"),
        "suggested name has no path separators or ':' (safe for every DocumentsProvider)");
    eq(BackupFile.MIME_JSON, BackupFile.MIME_TYPES[0], "first offered MIME type is application/json");
    check(BackupFile.MIME_TYPES.length == 2 && "text/plain".equals(BackupFile.MIME_TYPES[1]),
        "plain text files are offered as the second MIME type");
    check(BackupFile.MAX_BYTES == 4 * 1024 * 1024, "picked backup file cap is 4 MB");
    check(BackupFile.MAX_BYTES > TrackerBackup.MAX_INPUT_CHARS * 3,
        "4 MB covers the 1,000,000-char paste limit even at 3 bytes per character");
    byte[] enc = BackupFile.encodeUtf8("{\"packages\":[\"com.a.b\"]}");
    eq("{\"packages\":[\"com.a.b\"]}", BackupFile.decodeUtf8(enc), "UTF-8 encode/decode round trip");
    check(enc.length == 24 && enc[0] == '{', "encodeUtf8 writes plain UTF-8 with no BOM");
    eq("", BackupFile.decodeUtf8(null), "decodeUtf8(null) -> empty");
    eq(new String(new byte[0], StandardCharsets.UTF_8), BackupFile.decodeUtf8(new byte[0]),
        "decodeUtf8(empty) -> empty");
    String decodedBad = BackupFile.decodeUtf8(new byte[] {(byte) 0xED, (byte) 0xA0, (byte) 0x80, 'a'});
    check(decodedBad.endsWith("a") && decodedBad.indexOf('\uFFFD') >= 0,
        "malformed UTF-8 bytes decode to U+FFFD instead of throwing");
    byte[] bodyBytes = "[\"com.a.b\"]".getBytes(StandardCharsets.UTF_8);
    byte[] bomFile = new byte[bodyBytes.length + 3];
    bomFile[0] = (byte) 0xEF;
    bomFile[1] = (byte) 0xBB;
    bomFile[2] = (byte) 0xBF;
    System.arraycopy(bodyBytes, 0, bomFile, 3, bodyBytes.length);
    String bomText = BackupFile.decodeUtf8(bomFile);
    check(bomText.charAt(0) == '\uFEFF', "a UTF-8 BOM file decodes to U+FEFF (handled by TrackerBackup.parse)");
    TrackerBackup.Result fromBom = TrackerBackup.parse(bomText);
    check(fromBom.valid && fromBom.packages.equals(Collections.singletonList("com.a.b")),
        "a BOM file body restores through TrackerBackup.parse");
    final byte[] tenBytes = "0123456789".getBytes(StandardCharsets.UTF_8);
    try {
      byte[] exact = BackupFile.readBounded(new java.io.ByteArrayInputStream(tenBytes), 10);
      eq(10, exact.length, "readBounded accepts a file of exactly maxBytes");
      check(BackupFile.isTooLarge(new java.io.IOException(BackupFile.TOO_LARGE)),
          "isTooLarge recognises the TOO_LARGE message");
      boolean threw = false;
      try {
        BackupFile.readBounded(new java.io.ByteArrayInputStream(tenBytes), 9);
      } catch (IOException e) {
        threw = BackupFile.isTooLarge(e);
      }
      check(threw, "readBounded refuses one byte over the limit with the TOO_LARGE message");
      boolean threwNull = false;
      try {
        BackupFile.readBounded(null, 10);
      } catch (IOException e) {
        threwNull = true;
      }
      check(threwNull, "readBounded(null stream) throws IOException");
      final byte[] bigChunk = new byte[200 * 1024];
      for (int i = 0; i < bigChunk.length; i++) bigChunk[i] = ' ';
      // 21 chunks * 200 KB > 4 MB: a stream over the cap is refused without being buffered whole.
      java.io.InputStream endless = new java.io.InputStream() {
        @Override public int read() { return ' '; }
        @Override public int read(byte[] b, int off, int len) {
          int n = Math.min(len, bigChunk.length);
          System.arraycopy(bigChunk, 0, b, off, n);
          return n;
        }
      };
      boolean threwBig = false;
      try {
        BackupFile.readBounded(endless, BackupFile.MAX_BYTES);
      } catch (IOException e) {
        threwBig = BackupFile.isTooLarge(e);
      }
      check(threwBig, "a stream larger than 4 MB is refused with TOO_LARGE");
    } catch (IOException e) {
      throw new AssertionError(e);
    }
    // Full file round trip: export -> UTF-8 bytes -> readText -> parse.
    List<String> fileList = Arrays.asList("com.kakao.talk", "com.google.android.gm", "dev.warage.padcts");
    String fileJson = TrackerBackup.exportJson(fileList, "2026-12-26T06:30:00+09:00");
    try {
      String readBack = BackupFile.readText(
          new java.io.ByteArrayInputStream(BackupFile.encodeUtf8(fileJson)), BackupFile.MAX_BYTES);
      TrackerBackup.Result rt = TrackerBackup.parse(readBack);
      check(rt.valid && rt.packages.equals(fileList) && rt.exportedAt.equals("2026-12-26T06:30:00+09:00"),
          "export -> file bytes -> readText -> parse round-trips the tracked list and exportedAt");
    } catch (IOException e) {
      throw new AssertionError(e);
    }

    // --- 4. CheckStamp: "방금 점검 · 06:30" clock label ---
    eq("06:30", CheckStamp.clock(1798234200000L, kst), "CheckStamp.clock KST 06:30");
    eq("21:30", CheckStamp.clock(1798234200000L, java.util.TimeZone.getTimeZone("UTC")),
        "CheckStamp.clock UTC 21:30");
    eq("06:30", CheckStamp.clock(1798234245000L, kst), "seconds are not printed (HH:mm only)");
    eq("", CheckStamp.clock(0L, kst), "epoch 0 -> no stamp");
    eq("", CheckStamp.clock(-5L, kst), "negative epoch -> no stamp");
    eq("21:30", CheckStamp.clock(1798234200000L, null), "null zone falls back to UTC");
    String stampKo = Lang.format("ko", "notify_checked_at", CheckStamp.clock(1798234200000L, kst));
    eq("방금 점검 · 06:30", stampKo, "ko fresh-check caption");
    for (String code : Lang.CODES) {
      String v = Lang.format(code, "notify_checked_at", "06:30");
      check(v.contains("06:30") && !v.contains("%"), code + " fresh-check caption formats the clock");
    }

    // --- 5. 1000-package bulk work stays fast and exact ---
    List<String> big = new ArrayList<>();
    for (int i = 0; i < 1000; i++) big.add("com.example.bulk" + i);
    List<String> bigDup = new ArrayList<>(big);
    bigDup.addAll(big.subList(0, 100));
    bigDup.add("bad pkg");
    long t0 = System.nanoTime();
    String bigJson = TrackerBackup.exportJson(bigDup);
    TrackerBackup.Result bigRt = null;
    try {
      bigRt = TrackerBackup.parse(BackupFile.readText(
          new java.io.ByteArrayInputStream(BackupFile.encodeUtf8(bigJson)), BackupFile.MAX_BYTES));
    } catch (IOException e) {
      throw new AssertionError(e);
    }
    List<String> need = BatteryWhitelist.needWhitelist(bigDup, big, Collections.<String>emptyList());
    Map<String, String> labels = new HashMap<>();
    for (String p : big) labels.put(p, "Bulk " + p.substring(p.lastIndexOf('.') + 1));
    List<String> sorted = TrackerApps.nameOrder(bigDup.subList(0, 1000), labels);
    String script = BatteryWhitelist.adbScript(need);
    long bulkMs = (System.nanoTime() - t0) / 1_000_000L;
    check(bigRt.valid && bigRt.packages.size() == 1000 && bigRt.packages.equals(big),
        "1000 packages (+100 duplicates, 1 invalid): export -> file -> parse keeps 1000 in order");
    eq(0, bigRt.ignored, "exportJson already dropped duplicates and the invalid entry before writing the file");
    StringBuilder rawDup = new StringBuilder("[");
    for (int i = 0; i < bigDup.size(); i++) {
      if (i > 0) rawDup.append(',');
      rawDup.append('"').append(bigDup.get(i)).append('"');
    }
    rawDup.append(']');
    TrackerBackup.Result rawRes = TrackerBackup.parse(rawDup.toString());
    check(rawRes.valid && rawRes.packages.size() == 1000 && rawRes.packages.equals(big) && rawRes.ignored == 1,
        "1100-entry JSON array with 100 duplicates + 1 invalid restores 1000 and counts the one invalid (duplicates are not)");
    check(rawRes.packages.size() == 1000 && TrackerBackup.merge(new ArrayList<String>(), rawRes.packages).size() == 1000,
        "merged restore keeps 1000 distinct packages");
    eq(1000, need.size(), "1000 packages -> 1000 whitelist needs without duplicates");
    eq(1000, script.split("\n", -1).length, "1000 packages -> 1000 ADB lines");
    eq(1000, sorted.size(), "nameOrder keeps all 1000");
    check(bulkMs < 5000L, "1000-package backup/file/whitelist/sort stays fast (" + bulkMs + " ms)");

    // --- 6. Lang keys for v0.0.9 exist in all six languages ---
    for (String key : new String[] {"backup_file_caption", "backup_export_file_btn", "backup_import_file_btn",
        "backup_file_exported", "backup_file_export_failed", "backup_file_read_failed",
        "backup_file_unavailable", "backup_invalid_too_deep", "notify_checked_at"}) {
      check(Lang.hasKey(key), "v0.0.9 Lang key exists: " + key);
      for (String code : Lang.CODES) {
        check(!Lang.raw(code, key).equals(key), code + " translates " + key);
      }
    }
    for (String code : Lang.CODES) {
      check(Lang.raw(code, "backup_export_file_btn").length() <= 24
              && Lang.raw(code, "backup_import_file_btn").length() <= 24,
          code + " backup file buttons stay compact in the full-width 360 dp row");
    }
    check(Lang.format("ko", "backup_file_export_failed", "disk full").contains("disk full"),
        "export failure toast includes the reason");
    check(Lang.format("ko", "backup_file_read_failed", "EACCES").contains("EACCES"),
        "read failure toast includes the reason");
    check(!Lang.raw("ko", "backup_file_unavailable").isEmpty(), "file picker unavailable toast exists");

    // --- 7. MainActivity SAF export/import + check-stamp source contracts ---
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String manifest = readQuiet("AndroidManifest.xml");
    check(manifest.contains("android:versionName=\"1.0.4\"") && manifest.contains("android:versionCode=\"63\""),
        "manifest bumped to versionCode 23 / versionName 0.1.13");
    check(!manifest.contains("WRITE_EXTERNAL_STORAGE") && !manifest.contains("READ_EXTERNAL_STORAGE")
            && !manifest.contains("MANAGE_EXTERNAL_STORAGE"),
        "SAF file backup adds no storage permission to the manifest");
    check(!main.contains("requestPermissions(") && !main.contains("checkSelfPermission(Manifest.permission"),
        "MainActivity asks for no runtime permission for the file backup");
    check(!main.contains("getExternalStorage") && !main.contains("Environment.getExternalStorageDirectory"),
        "file backup never touches external storage paths directly");
    check(!main.contains("new FileOutputStream") && !main.contains("new FileInputStream"),
        "file backup goes through the ContentResolver document Uri, not a file path");
    check(main.contains("private static final int REQ_BACKUP_EXPORT = 4101;")
            && main.contains("private static final int REQ_BACKUP_IMPORT = 4102;"),
        "backup picker request codes are distinct");
    String export = methodBody(main, "private void exportBackupFile()");
    check(export.contains("Intent.ACTION_CREATE_DOCUMENT")
            && export.contains("Intent.CATEGORY_OPENABLE")
            && export.contains("intent.setType(BackupFile.MIME_JSON)")
            && export.contains("Intent.EXTRA_TITLE, BackupFile.suggestedName(System.currentTimeMillis())")
            && export.contains("startActivityForResult(intent, REQ_BACKUP_EXPORT)")
            && export.contains("backup_file_unavailable"),
        "export opens ACTION_CREATE_DOCUMENT with a suggested .json name (SAF, no permission)");
    String imp = methodBody(main, "private void importBackupFile()");
    check(imp.contains("Intent.ACTION_OPEN_DOCUMENT")
            && imp.contains("Intent.CATEGORY_OPENABLE")
            && imp.contains("intent.setType(\"*/*\")")
            && imp.contains("Intent.EXTRA_MIME_TYPES, BackupFile.MIME_TYPES")
            && imp.contains("startActivityForResult(intent, REQ_BACKUP_IMPORT)"),
        "import opens ACTION_OPEN_DOCUMENT filtered to JSON/text MIME types");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    check(result.contains("&& requestCode != REQ_SELECTION_EXPORT")
            && result.contains("&& requestCode != REQ_HISTORY_EXPORT")
            && result.contains("&& requestCode != REQ_HISTORY_IMPORT) return;")
            && result.contains("if (resultCode != RESULT_OK || data == null || data.getData() == null) {"),
        "onActivityResult ignores other requests and treats a cancel as a quiet no-op");
    check(result.contains("getContentResolver().openOutputStream(uri, \"wt\")")
            && result.contains("out.write(BackupFile.encodeUtf8(json))")
            && result.contains("TrackerBackup.exportedCount(tracked)")
            && result.contains("Lang.f(\"backup_file_exported_count\", exported)")
            && result.contains("Lang.f(\"backup_file_export_failed\", detail)"),
        "export writes the UTF-8 JSON to the picked Uri on the worker and reports success (with the tracked-app count) / failure");
    check(result.contains("getContentResolver().openInputStream(uri)")
            && result.contains("BackupFile.readText(in, BackupFile.MAX_BYTES)")
            && result.contains("BackupFile.isTooLarge(t)")
            && result.contains("Lang.t(\"backup_invalid_too_large\")")
            && result.contains("postBackupImportText(text)"),
        "import reads the picked file bounded to 4 MB, refuses an oversized one and reuses the confirm flow");
    check(count(result, "catch (RejectedExecutionException ignored)") == 4 + 1,
        "a picker result arriving after onDestroy is dropped instead of crashing the shut-down worker (v0.2.9 adds the score-history import branch)");
    // v0.1.4: every file result goes through the process-wide backup delivery (shows on the
    // current activity, or parks for the recreated one across a rotation).
    check(result.contains("final String saved = Lang.f(\"backup_file_exported_count\", exported);")
            && result.contains("postBackupExportResult(saved)")
            && result.contains("postBackupToast(Lang.f(\"backup_file_export_failed\", detail), true)")
            && result.contains("postBackupToast(toastText, true)"),
        "every file result is delivered through the rotation-safe backup helpers");
    check(result.indexOf("worker.submit(") > 0,
        "file reads/writes run on the worker thread, never on the main thread");
    String backupSection = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    check(backupSection.contains("Views.caption(card, Lang.t(\"backup_file_caption\"))")
            && backupSection.contains("Views.button(fileRow, Lang.t(\"backup_export_file_btn\"), this::exportBackupFile)")
            && backupSection.contains("Views.button(fileRow, Lang.t(\"backup_import_file_btn\"), this::importBackupFile)")
            && backupSection.contains("LinearLayout fileRow = Views.actions(card);"),
        "backup section shows the SAF file row through Views.actions (stacked full-width on 360 dp)");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("lastNotifyCheckMs = System.currentTimeMillis();")
            && trackedCard.contains("Lang.f(\"notify_checked_at\", CheckStamp.clock(lastNotifyCheckMs))"),
        "tracked list card stamps the fresh check time and shows it as 방금 점검 · HH:mm");
    check(trackedCard.indexOf("lastNotifyCheckMs = System.currentTimeMillis();") < trackedCard.indexOf("Lang.f(\"notify_checked_at\""),
        "the stamp is taken when the live states are read, before it is displayed");
    check(trackedCard.indexOf("Lang.f(\"notify_checked_at\", CheckStamp.clock(lastNotifyCheckMs))")
            < trackedCard.indexOf("LinearLayout filterRow = pairRow(card);"),
        "the check stamp caption sits under the summary pill, above the filter buttons");

    // --- 8. TrackerBackup / BackupFile stay pure Java (desktop-testable) ---
    String backupSrc = readQuiet("src/dev/warage/padguard/TrackerBackup.java");
    String fileSrc = readQuiet("src/dev/warage/padguard/BackupFile.java");
    String stampSrc = readQuiet("src/dev/warage/padguard/CheckStamp.java");
    check(!backupSrc.contains("import android.") && !fileSrc.contains("import android.") && !stampSrc.contains("import android."),
        "TrackerBackup, BackupFile and CheckStamp are pure Java");
    check(backupSrc.contains("MAX_JSON_DEPTH = 64") && backupSrc.contains("topLevelValueStart(")
            && backupSrc.contains("skipValue(") && backupSrc.contains("REASON_TOO_DEEP"),
        "TrackerBackup v0.0.9 source has the top-level scanner and the 64-level limit");
  }

  /**
   * v0.1.0 audit: exportedCount, BackupFile 4 MB / BOM / surrogate / bad-UTF-8 limits, suggestedName
   * clock and DST cases, the SAF cancel/rotation contracts, AppFacts (manifest permissions matched
   * in order) and the PadGuard info card + export-count caption source contracts.
   */
  private static void v010Audit() throws Exception {
    // --- 1. TrackerBackup.exportedCount (v0.1.0 export snack / caption count) ---
    eq(0, TrackerBackup.exportedCount(null), "exportedCount(null) -> 0");
    eq(0, TrackerBackup.exportedCount(Collections.<String>emptyList()), "exportedCount(empty) -> 0");
    List<String> mixed = Arrays.asList("com.a.b", "com.a.b", "bad", "com.c.d", null, "com.a.b", "..x", "com.z_1");
    eq(3, TrackerBackup.exportedCount(mixed), "exportedCount counts valid unique packages only");
    String exportedJson = TrackerBackup.exportJson(mixed);
    TrackerBackup.Result parsed = TrackerBackup.parse(exportedJson);
    check(parsed.valid && parsed.packages.size() == TrackerBackup.exportedCount(mixed)
            && parsed.packages.size() == 3,
        "exportedCount equals the number of packages exportJson writes and parse reads back");
    List<String> bulk = new ArrayList<>();
    for (int i = 0; i < 300; i++) bulk.add("com.app" + (i % 120));
    bulk.add("not a package");
    eq(120, TrackerBackup.exportedCount(bulk), "exportedCount over 300 entries with duplicates -> 120");
    eq(TrackerBackup.exportedCount(bulk), TrackerBackup.parse(TrackerBackup.exportJson(bulk)).packages.size(),
        "bulk exportedCount matches the parsed export");
    for (String code : Lang.CODES) {
      String msg = Lang.format(code, "backup_file_exported_count", 7);
      check(msg.contains("7") && !msg.contains("%1$d") && msg.length() <= 60,
          code + " export-count snack is compact and formats the count: " + msg);
    }
    check(Lang.format("ko", "backup_file_exported_count", 3).equals("백업 파일 저장됨 · 추적 앱 3개"),
        "ko export-count snack reads '백업 파일 저장됨 · 추적 앱 3개'");

    // --- 2. BackupFile: 4 MB limit boundary, early stop, BOM, surrogates, malformed UTF-8 ---
    eq(4 * 1024 * 1024, BackupFile.MAX_BYTES, "BackupFile.MAX_BYTES is 4 MB");
    byte[] exact = new byte[BackupFile.MAX_BYTES];
    Arrays.fill(exact, (byte) 'a');
    eq(BackupFile.MAX_BYTES, BackupFile.readBounded(new ByteArrayInputStream(exact), BackupFile.MAX_BYTES).length,
        "a file of exactly 4 MB is accepted");
    byte[] oneMore = new byte[BackupFile.MAX_BYTES + 1];
    Arrays.fill(oneMore, (byte) 'a');
    boolean tooLarge = false;
    try {
      BackupFile.readBounded(new ByteArrayInputStream(oneMore), BackupFile.MAX_BYTES);
    } catch (IOException e) {
      tooLarge = BackupFile.TOO_LARGE.equals(e.getMessage()) && BackupFile.isTooLarge(e);
    }
    check(tooLarge, "4 MB + 1 byte is refused with BackupFile.TOO_LARGE");
    final int[] served = new int[] {0};
    InputStream endless = new InputStream() {
      @Override
      public int read() {
        served[0]++;
        return 'a';
      }

      @Override
      public int read(byte[] b, int off, int len) {
        int n = Math.min(16 * 1024, len);
        Arrays.fill(b, off, off + n, (byte) 'a');
        served[0] += n;
        return n;
      }
    };
    boolean earlyStop = false;
    try {
      BackupFile.readBounded(endless, 100_000);
    } catch (IOException e) {
      earlyStop = BackupFile.isTooLarge(e) && served[0] <= 100_000 + 16 * 1024;
    }
    check(earlyStop, "readBounded stops as soon as the limit is passed instead of reading the whole stream (" + served[0] + " bytes read)");
    check(BackupFile.readBounded(new ByteArrayInputStream(new byte[0]), 0).length == 0,
        "an empty stream is fine even with a 0 limit");
    check(BackupFile.isTooLarge(new IOException("wrap", new IOException(BackupFile.TOO_LARGE))),
        "isTooLarge looks through a cause chain");
    check(!BackupFile.isTooLarge(new IOException("other")), "isTooLarge false for another error");

    // BOM in front of a real export, read as text and parsed.
    byte[] bomJson = concat(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF}, BackupFile.encodeUtf8(exportedJson));
    String bomText = BackupFile.readText(new ByteArrayInputStream(bomJson), BackupFile.MAX_BYTES);
    check(bomText.startsWith("\uFEFF"), "decodeUtf8 keeps the BOM character for the parser to strip");
    TrackerBackup.Result bomParsed = TrackerBackup.parse(bomText);
    check(bomParsed.valid && bomParsed.packages.equals(parsed.packages),
        "a UTF-8 BOM file restores exactly like the plain export");
    // BOM bytes inside the body are not a BOM: the entry becomes invalid, not valid.
    byte[] midBom = concat(BackupFile.encodeUtf8("{\"app\":\"PadGuard\",\"schema\":2,\"packages\":[\"com.a."),
        concat(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF}, BackupFile.encodeUtf8("b\"]}")));
    TrackerBackup.Result midBomRes = TrackerBackup.parse(BackupFile.decodeUtf8(midBom));
    check(!midBomRes.valid && TrackerBackup.REASON_NO_VALID_PACKAGES.equals(midBomRes.reason) && midBomRes.ignored == 1,
        "a BOM inside a package name is not stripped: the entry is rejected (no_valid_packages)");
    // Lone surrogates (JSON \uD800 escape and raw CESU-8 bytes) never become a package.
    TrackerBackup.Result lone = TrackerBackup.parse(
        "{\"app\":\"PadGuard\",\"schema\":2,\"packages\":[\"\\uD800com.a.b\",\"com.real.two\",\"\\uDC00\"]}");
    check(lone.valid && lone.ignored == 2 && lone.packages.equals(Collections.singletonList("com.real.two")),
        "lone-surrogate JSON escapes are ignored while the valid package is restored");
    byte[] cesu = concat(BackupFile.encodeUtf8("{\"app\":\"PadGuard\",\"schema\":2,\"packages\":[\"com."),
        concat(new byte[] {(byte) 0xED, (byte) 0xA0, (byte) 0x80}, BackupFile.encodeUtf8(".x\",\"com.real.two\"]}")));
    String cesuText = BackupFile.decodeUtf8(cesu);
    check(cesuText.contains("\uFFFD"), "malformed UTF-8 (CESU-8 surrogate) decodes to U+FFFD, never throws");
    TrackerBackup.Result cesuRes = TrackerBackup.parse(cesuText);
    check(cesuRes.valid && cesuRes.packages.equals(Collections.singletonList("com.real.two")) && cesuRes.ignored == 1,
        "a package carrying malformed UTF-8 bytes is rejected; the valid one restores");
    check(BackupFile.decodeUtf8(null).isEmpty() && BackupFile.encodeUtf8(null).length == 0,
        "null-safe encode/decode");
    byte[] invalidOnly = concat(BackupFile.encodeUtf8("{\"app\":\"PadGuard\",\"schema\":2,\"packages\":[\""),
        concat(new byte[] {(byte) 0xFF, (byte) 0xFE}, BackupFile.encodeUtf8("\"]}")));
    TrackerBackup.Result invalidOnlyRes = TrackerBackup.parse(BackupFile.decodeUtf8(invalidOnly));
    check(!invalidOnlyRes.valid && TrackerBackup.REASON_NO_VALID_PACKAGES.equals(invalidOnlyRes.reason),
        "a file whose only entry is invalid UTF-8 is no_valid_packages, not a crash");

    // --- 3. suggestedName: clock, minute boundary, year boundary, DST time zones ---
    java.util.TimeZone kst = java.util.TimeZone.getTimeZone("GMT+09:00");
    java.util.TimeZone utc = java.util.TimeZone.getTimeZone("UTC");
    java.util.Calendar cal = java.util.Calendar.getInstance(kst, java.util.Locale.ROOT);
    cal.clear();
    cal.set(2026, java.util.Calendar.DECEMBER, 31, 23, 59, 30);
    long nyEveKst = cal.getTimeInMillis();
    eq("PadGuard-backup-20261231-2359.json", BackupFile.suggestedName(nyEveKst, kst),
        "KST year boundary 2026-12-31 23:59:30 -> 20261231-2359");
    eq("PadGuard-backup-20261231-1459.json", BackupFile.suggestedName(nyEveKst, utc),
        "the same instant in UTC is 14:59 (time zone aware)");
    eq(BackupFile.suggestedName(nyEveKst, kst), BackupFile.suggestedName(nyEveKst + 29_000L, kst),
        "seconds inside the same minute do not change the suggested name");
    check(!BackupFile.suggestedName(nyEveKst, kst).equals(BackupFile.suggestedName(nyEveKst + 30_000L, kst)),
        "the next minute changes the suggested name");
    java.util.TimeZone ny = java.util.TimeZone.getTimeZone("America/New_York");
    java.util.Calendar summer = java.util.Calendar.getInstance(utc, java.util.Locale.ROOT);
    summer.clear();
    summer.set(2026, java.util.Calendar.JULY, 1, 16, 0, 0); // 12:00 EDT (UTC-4)
    eq("PadGuard-backup-20260701-1200.json", BackupFile.suggestedName(summer.getTimeInMillis(), ny),
        "summer wall-clock time in America/New_York (EDT, UTC-4)");
    java.util.Calendar winter = java.util.Calendar.getInstance(utc, java.util.Locale.ROOT);
    winter.clear();
    winter.set(2026, java.util.Calendar.JANUARY, 1, 17, 0, 0); // 12:00 EST (UTC-5)
    eq("PadGuard-backup-20260101-1200.json", BackupFile.suggestedName(winter.getTimeInMillis(), ny),
        "winter wall-clock time in America/New_York (EST, UTC-5)");
    check(BackupFile.suggestedName(nyEveKst, null).startsWith("PadGuard-backup-20261231-1459"),
        "null time zone falls back to UTC");
    check(BackupFile.suggestedName(nyEveKst, kst).matches("PadGuard-backup-\\d{8}-\\d{4}\\.json"),
        "suggested name keeps the YYYYMMDD-HHmm shape");

    // --- 4. SAF cancel / rotation source contracts ---
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String manifest = readQuiet("AndroidManifest.xml");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    int cancelReturn = result.indexOf("if (resultCode != RESULT_OK || data == null || data.getData() == null) {");
    int firstSubmit = result.indexOf("worker.submit(");
    check(cancelReturn > 0 && firstSubmit > cancelReturn,
        "a canceled picker result (RESULT_CANCELED / null data) returns before any worker work is queued");
    check(result.indexOf("&& requestCode != REQ_SELECTION_EXPORT") > 0
            && result.contains("&& requestCode != REQ_HISTORY_EXPORT")
            && result.contains("&& requestCode != REQ_HISTORY_IMPORT) return;"),
        "only the SAF request codes are handled");
    check(!result.contains("takePersistableUriPermission") && !main.contains("takePersistableUriPermission"),
        "the picked document Uri is used once; no persistable URI permission is taken");
    int firstCatch = result.indexOf("catch (RejectedExecutionException ignored)");
    int secondSubmit = result.indexOf("worker.submit(", firstSubmit + 1);
    int secondCatch = result.indexOf("catch (RejectedExecutionException ignored)", firstCatch + 1);
    int thirdSubmit = result.indexOf("worker.submit(", secondSubmit + 1);
    int thirdCatch = result.indexOf("catch (RejectedExecutionException ignored)", secondCatch + 1);
    check(firstCatch > firstSubmit && secondSubmit > firstCatch && secondCatch > secondSubmit
            && thirdSubmit > secondCatch && thirdCatch > thirdSubmit,
        "all three export / selection / import worker submissions are guarded against a destroyed activity (RejectedExecutionException)");
    check(manifest.contains("uiMode|orientation|screenSize") && manifest.contains("keyboardHidden"),
        "rotation and night mode are handled in place, so a picker return reaches the same activity state");
    check(main.contains("out.putString(\"backupExportNotice\", backupExportNotice);")
            && main.contains("String notice = state.getString(\"backupExportNotice\");")
            && main.contains("backupExportNotice = notice == null ? \"\" : notice;"),
        "the export result caption survives a real recreate (theme switch / process death)");
    String backupSection = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    check(backupSection.contains("if (backupExportNotice != null && !backupExportNotice.isEmpty())")
            && backupSection.contains("Views.caption(card, backupExportNotice)"),
        "the backup block shows the last export caption (e.g. 백업 파일 저장됨 · 추적 앱 3개)");
    String restore = methodBody(main, "private void restoreBackup(List<String> packages, boolean replace)");
    check(restore.contains("backupExportNotice = \"\";"), "a restore clears the stale export caption");
    // v0.1.4: the counted snack + caption + redraw live in deliverBackupFeedback (reached through
    // postBackupExportResult, so a rotation still delivers the result exactly once).
    String deliverExport = methodBody(main, "private void deliverBackupFeedback(final String saved)");
    check(result.contains("String saved = Lang.f(\"backup_file_exported_count\", exported);")
            && deliverExport.contains("backupExportNotice = saved;")
            && deliverExport.contains("Toast.makeText(this, saved, Toast.LENGTH_SHORT).show();")
            && deliverExport.contains("if (Tabs.NOTIFY.equals(tab)) render();"),
        "a finished export shows the counted snack, stores the caption and redraws the notify tab");

    // --- 5. AppFacts matches the manifest and formats labels ---
    String facts = readQuiet("src/dev/warage/padguard/AppFacts.java");
    check(!facts.contains("import android."), "AppFacts is pure Java (desktop-testable)");
    eq(4, AppFacts.permissionCount(), "AppFacts knows exactly four permissions (3 Android + Shizuku API)");
    java.util.regex.Matcher pm = java.util.regex.Pattern.compile(
        "<uses-permission\\s+android:name=\"([^\"]+)\"").matcher(manifest);
    List<String> manifestPerms = new ArrayList<>();
    while (pm.find()) manifestPerms.add(pm.group(1));
    eq(Arrays.asList(AppFacts.PERMISSIONS), manifestPerms,
        "AppFacts.PERMISSIONS equals the manifest's permissions in order (4)");
    eq("INTERNET", AppFacts.shortPermission("android.permission.INTERNET"), "shortPermission strips the prefix");
    eq("CUSTOM", AppFacts.shortPermission("CUSTOM"), "shortPermission keeps an unprefixed name");
    eq("Shizuku API", AppFacts.shortPermission("moe.shizuku.manager.permission.API_V23"), "the Shizuku permission has a compact chip name");
    eq("", AppFacts.shortPermission(null), "shortPermission(null) is empty");
    eq("INTERNET · REQUEST_INSTALL_PACKAGES · WRITE_SECURE_SETTINGS · Shizuku API", AppFacts.permissionSummary(),
        "permissionSummary joins all four short names (v1.0.1 adds Shizuku API)");
    eq("v0.1.0", AppFacts.versionLabel("0.1.0"), "versionLabel adds v");
    eq("v0.1.0", AppFacts.versionLabel("v0.1.0"), "versionLabel does not double the v");
    eq("v0.1.0", AppFacts.versionLabel(" 0.1.0 "), "versionLabel trims");
    eq("", AppFacts.versionLabel(null), "versionLabel(null) is empty");
    eq("", AppFacts.versionLabel("   "), "versionLabel(blank) is empty");
    eq("app_info_perm_granted", AppFacts.adbStateKey(true), "adbStateKey granted");
    eq("app_info_perm_not_granted", AppFacts.adbStateKey(false), "adbStateKey not granted");
    eq("tip_athena_status_enabled", AppFacts.athenaPillKey(PhantomProcess.ATHENA_ENABLED), "athenaPillKey enabled");
    eq("tip_athena_status_disabled", AppFacts.athenaPillKey(PhantomProcess.ATHENA_DISABLED), "athenaPillKey disabled");
    eq("tip_athena_status_unknown", AppFacts.athenaPillKey(PhantomProcess.ATHENA_UNKNOWN), "athenaPillKey unknown");

    // --- 6. PadGuard info card + Athena refresh on the SETTINGS tab ---
    String settings = methodBody(main, "private void buildSettingsPage(LinearLayout page)");
    check(settings.contains("buildAppInfoCard(page);")
            && settings.indexOf("buildUpdateCard(page);") < settings.indexOf("buildAppInfoCard(page);")
            && settings.indexOf("buildAppInfoCard(page);") < settings.indexOf("buildGuideCard(page);"),
        "the PadGuard info card sits between the update card and the guide on the SETTINGS tab");
    String info = methodBody(main, "private void buildAppInfoCard(LinearLayout page)");
    for (String needle : new String[] {
      "Lang.t(\"app_overline\")", "Lang.t(\"app_info_title\")", "Lang.t(\"app_info_summary\")",
      "versionLabel()", "Lang.t(\"app_info_version_label\")", "Lang.t(\"app_info_version_unknown\")",
      "Lang.f(\"app_info_perms_label\", AppFacts.permissionCount())",
      "Lang.t(AppFacts.adbStateKey(adbOk))", "Views.chipFlow(this)",
      "for (String permission : AppFacts.PERMISSIONS)", "AppFacts.shortPermission(permission)",
      "Lang.t(\"app_info_perms_note\")", "Lang.t(\"app_info_athena_label\")",
      "Lang.f(\"app_info_athena_pill\", athenaLabel)", "AppFacts.athenaPillKey(athenaStatus)",
      "Lang.t(\"app_info_athena_caption\")"
    }) {
      check(info.contains(needle), "PadGuard info card contains: " + needle);
    }
    check(!info.contains("ATHENA_DISABLE_CMD") && !info.contains("ATHENA_ENABLE_CMD")
            && !info.contains("exec("),
        "the info card only displays the read-only Athena state (no commands, no shell)");
    String selectTab = methodBody(main, "private void selectTab(String id)");
    check(selectTab.contains("if (Tabs.NOTIFY.equals(tab) || Tabs.SETTINGS.equals(tab)) refreshAthena(false);"),
        "opening the SETTINGS tab refreshes the cached read-only Athena state");
    String athena = methodBody(main, "private void refreshAthena(boolean force)");
    check(athena.contains("if (Tabs.NOTIFY.equals(tab) || Tabs.SETTINGS.equals(tab)) render();"),
        "a finished Athena probe redraws the SETTINGS tab too");
    check(count(main, "if (Tabs.NOTIFY.equals(tab) || Tabs.SETTINGS.equals(tab)) refreshAthena(false);") >= 3,
        "onCreate / onNewIntent / selectTab all treat SETTINGS like NOTIFY for the Athena probe");

    // --- 7. the 13 new v0.1.0 strings exist in all six languages with placeholder parity ---
    String[] keys = {"app_overline", "app_info_title", "app_info_summary", "app_info_version_label",
        "app_info_version_unknown", "app_info_perms_label", "app_info_perm_granted",
        "app_info_perm_not_granted", "app_info_perms_note", "app_info_athena_label",
        "app_info_athena_pill", "app_info_athena_caption", "backup_file_exported_count"};
    for (String key : keys) {
      check(Lang.hasKey(key), "v0.1.0 Lang key exists: " + key);
      for (String code : Lang.CODES) {
        String v = Lang.raw(code, key);
        check(v != null && !v.trim().isEmpty() && !v.equals(key), code + " translates " + key);
      }
    }
    for (String code : Lang.CODES) {
      String perms = Lang.format(code, "app_info_perms_label", 3);
      check(perms.contains("3") && !perms.contains("%1$d"), code + " app_info_perms_label formats 3");
      String pill = Lang.format(code, "app_info_athena_pill", "X");
      check(pill.contains("X") && !pill.contains("%1$s"), code + " app_info_athena_pill formats the state");
    }
    check(Lang.format("ko", "app_info_athena_pill", "활성").equals("읽기 전용 · 활성"),
        "ko Athena pill reads '읽기 전용 · 활성'");
    check(Lang.format("ko", "app_info_perms_label", 3).equals("권한 (3개)"),
        "ko permissions label reads '권한 (3개)'");
  }

  /**
   * v0.1.2 audit: BackupFile refuses a stalled stream instead of spinning forever, TrackerBackup
   * tolerates a stray BOM inside a damaged document, and the Guard card's last-check caption is
   * wired to the successful state reads (kept across rotation).
   */
  private static void v012Audit() throws Exception {
    // --- 1. BackupFile: a stream that keeps answering 0 is refused, not looped on ---
    final int[] zeroCalls = new int[] {0};
    InputStream stalled = new InputStream() {
      @Override public int read() { zeroCalls[0]++; return 0; }
      @Override public int read(byte[] b, int off, int len) { zeroCalls[0]++; return 0; }
    };
    boolean stalledThrew = false;
    try {
      BackupFile.readBounded(stalled, 1024);
    } catch (IOException e) {
      stalledThrew = BackupFile.STALLED.equals(e.getMessage());
    }
    check(stalledThrew && zeroCalls[0] <= BackupFile.MAX_ZERO_READS + 1,
        "a stream returning 0 forever is refused with STALLED after at most MAX_ZERO_READS (" + zeroCalls[0] + ")");
    check(BackupFile.MAX_ZERO_READS == 64 && BackupFile.MAX_ZERO_READS > 1,
        "MAX_ZERO_READS is a small positive bound (64)");
    // Empty reads that are followed by real data do not trip the guard (a provider may return 0 once).
    InputStream hiccup = new InputStream() {
      private int stage = 0;
      @Override public int read() { return 'a'; }
      @Override public int read(byte[] b, int off, int len) {
        if (stage == 0) { stage = 1; return 0; }
        if (stage == 1) { stage = 2; return 0; }
        if (stage == 2) { stage = 3; b[off] = 'a'; b[off + 1] = 'b'; b[off + 2] = 'c'; return 3; }
        return -1;
      }
    };
    eq("abc", BackupFile.decodeUtf8(BackupFile.readBounded(hiccup, 16)),
        "two empty reads followed by data still read the file");
    // A file over the cap still reports TOO_LARGE (not STALLED).
    boolean stillTooLarge = false;
    try {
      BackupFile.readBounded(new ByteArrayInputStream(new byte[20]), 10);
    } catch (IOException e) {
      stillTooLarge = BackupFile.isTooLarge(e);
    }
    check(stillTooLarge, "the 4 MB / maxBytes refusal keeps its TOO_LARGE message");

    // --- 2. TrackerBackup: a stray U+FEFF inside a damaged JSON document is whitespace ---
    TrackerBackup.Result bomBeforeKey = TrackerBackup.parse("{\uFEFF\"packages\":[\"com.a.b\"]}");
    check(bomBeforeKey.valid && bomBeforeKey.packages.equals(Collections.singletonList("com.a.b")),
        "a BOM right after the opening brace no longer makes the document bad_json");
    TrackerBackup.Result bomAfterComma = TrackerBackup.parse(
        "{\"app\":\"PadGuard\",\uFEFF\"schema\":2,\"packages\":[\"com.a.b\"]}");
    check(bomAfterComma.valid && bomAfterComma.packages.size() == 1,
        "a BOM after a comma between members is ignored");
    TrackerBackup.Result bomInArray = TrackerBackup.parse(
        "{\"app\":\"PadGuard\",\"schema\":2,\"packages\":[\uFEFF\"com.a.b\", \"com.c.d\"]}");
    check(bomInArray.valid && bomInArray.ignored == 0 && bomInArray.packages.size() == 2,
        "a BOM before an array element does not make that entry invalid");
    TrackerBackup.Result bomEntry = TrackerBackup.parse(
        "{\"app\":\"PadGuard\",\"schema\":2,\"packages\":[\"\uFEFFcom.a.b\uFEFF\"]}");
    check(bomEntry.valid && bomEntry.packages.equals(Collections.singletonList("com.a.b")),
        "a BOM at the edge of an entry is trimmed, not kept in the package name");
    TrackerBackup.Result bomInside = TrackerBackup.parse(
        "{\"app\":\"PadGuard\",\"schema\":2,\"packages\":[\"com.a.\uFEFFb\"]}");
    check(!bomInside.valid && TrackerBackup.REASON_NO_VALID_PACKAGES.equals(bomInside.reason),
        "a BOM inside a package name is still rejected");
    TrackerBackup.Result doubleBom = TrackerBackup.parse(
        "\uFEFF\uFEFF{\"packages\":[\"com.a.b\"]}");
    check(doubleBom.valid && doubleBom.packages.size() == 1, "repeated leading BOMs still strip");
    // A document that is still genuinely corrupt stays bad_json.
    TrackerBackup.Result broken = TrackerBackup.parse("{\"packages\":[\"com.a.b\"");
    check(!broken.valid && TrackerBackup.REASON_BAD_JSON.equals(broken.reason),
        "a truncated JSON document is still bad_json");
    eq("", TrackerBackup.parse("{\"packages\":[\"com.a.b\"]}").reason, "a clean document is still valid");

    // --- 3. Guard last-check caption (v0.1.2 practical improvement) source contract ---
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String status = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    int afterDesc = status.indexOf("card.addView(d);");
    check(afterDesc > 0 && status.indexOf("if (lastGuardCheckMs > 0)", afterDesc) > afterDesc
            && status.contains("Views.caption(card, Lang.f(\"guard_checked_at\", CheckStamp.clock(lastGuardCheckMs)));"),
        "the Guard status card shows the last-check caption under the description when a stamp exists");
    String refreshGuard = methodBody(main, "private void refreshGuard(final boolean explicit)");
    check(refreshGuard.contains("final long readAt = System.currentTimeMillis();")
            && refreshGuard.indexOf("if (fs != null) {") > 0
            && refreshGuard.indexOf("lastGuardCheckMs = readAt;", refreshGuard.indexOf("if (fs != null) {"))
                < refreshGuard.indexOf("guardError = fe;"),
        "refreshGuard stamps the time only when the read returned a state (never on a failed read)");
    String quiet = methodBody(main, "private void refreshGuardQuiet()");
    check(quiet.contains("lastGuardCheckMs = readAt;") && quiet.contains("final long readAt = System.currentTimeMillis();"),
        "refreshGuardQuiet also updates the last-check stamp");
    check(methodBody(main, "private void finishToggle(")
            .contains("lastGuardCheckMs = System.currentTimeMillis();")
            && methodBody(main, "private void finishSyncToggle(")
                .contains("lastGuardCheckMs = System.currentTimeMillis();"),
        "toggle and sync completions refresh the stamp with the re-read state");
    check(main.contains("out.putLong(\"guardCheckMs\", lastGuardCheckMs);")
            && main.contains("lastGuardCheckMs = state.getLong(\"guardCheckMs\", 0L);"),
        "the last-check stamp survives rotation via the saved instance state");
    for (String code : Lang.CODES) {
      String cap = Lang.format(code, "guard_checked_at", "12:34");
      check(cap.contains("12:34") && !cap.contains("%1$s") && cap.length() <= 40,
          code + " last-check caption formats its clock and fits a caption line: " + cap);
    }
    check(Lang.format("ko", "guard_checked_at", "12:34").equals("최근 점검 · 12:34"),
        "ko last-check caption reads '최근 점검 · 12:34'");

    // --- 4. Restore/export without permissions: per-app checks never throw and file failures toast ---
    String appStatus = readQuiet("src/dev/warage/padguard/AppStatus.java");
    check(count(appStatus, "catch (Throwable") >= 2,
        "AppStatus battery/notification checks catch every Throwable (restore on a restricted device still renders)");
    String catalog = readQuiet("src/dev/warage/padguard/AppCatalog.java");
    check(methodBody(catalog, "static boolean isInstalled(Context c, String pkg)").contains("catch (Throwable t)")
            && methodBody(catalog, "static synchronized List<App> installed(Context c)").contains("catch (Throwable ignored)"),
        "AppCatalog catches Throwable for the installed check and the app list");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    check(result.contains("backup_file_export_failed") && result.contains("BackupFile.isTooLarge(t)")
            && result.contains("backup_file_read_failed") && count(result, "catch (Throwable t)") >= 2,
        "SAF export/import failures (no permission, revoked grant) become toasts instead of crashing");
  }

  /**
   * v0.1.3 audit: SafePrefs is the single place that reads typed SharedPreferences values (zero
   * raw getter calls left in the other source files), and the copy buttons report an honest
   * result — success flips the button to "✓ 복사됨" for COPY_FEEDBACK_MS, failure never claims a
   * copy and shows copy_failed_toast instead.
   */
  private static void v013Audit() throws Exception {
    // --- 1. SafePrefs 전수 점검: no raw SharedPreferences getter outside SafePrefs.java ---
    File srcDir = new File("src/dev/warage/padguard");
    File[] files = srcDir.listFiles();
    check(files != null && files.length >= 30, "source directory lists every class (" + (files == null ? 0 : files.length) + ")");
    java.util.regex.Pattern rawGetter = java.util.regex.Pattern.compile(
        "(?:(?:\\b(?:p|prefs|sp|sharedPrefs|preferences)\\b)|getSharedPreferences\\([^;]*?\\))\\s*\\.\\s*(getString|getInt|getLong|getBoolean)\\s*\\(");
    int rawOutside = 0;
    int rawInsideSafePrefs = 0;
    int safeUsages = 0;
    int scanned = 0;
    for (File f : files) {
      if (f == null || !f.getName().endsWith(".java")) continue;
      scanned++;
      String code = stripComments(read(f.getPath()));
      int hits = countMatches(rawGetter, code);
      if ("SafePrefs.java".equals(f.getName())) {
        rawInsideSafePrefs = hits;
      } else {
        rawOutside += hits;
        if (hits > 0) System.out.println("note: raw SharedPreferences getter in " + f.getName() + " (" + hits + ")");
      }
      safeUsages += count(code, "SafePrefs.");
    }
    eq(0, rawOutside, "no source file outside SafePrefs.java calls a raw SharedPreferences getter");
    // v0.3.1 (PadCTS v1.3.7 · PayCal v0.5.2 · SmoothOS v0.4.6 cross-patch): SafePrefs reads one
    // getAll() snapshot and checks instanceof — no raw typed getter exists anywhere any more.
    eq(0, rawInsideSafePrefs, "SafePrefs uses getAll() + instanceof instead of raw typed getters");
    check(safeUsages >= 20, "every typed prefs read goes through SafePrefs (" + safeUsages + " uses)");
    check(scanned >= 30, "scanned every source file (" + scanned + ")");
    String safePrefs = read("src/dev/warage/padguard/SafePrefs.java");
    check(safePrefs.contains("p.getAll()") && count(safePrefs, "instanceof") >= 6,
        "SafePrefs takes one getAll() snapshot and type-checks every value with instanceof");
    for (String sig : new String[] {"static boolean bool(SharedPreferences p, String key, boolean fallback)",
        "static int integer(SharedPreferences p, String key, int fallback)",
        "static long number(SharedPreferences p, String key, long fallback)",
        "static String text(SharedPreferences p, String key, String fallback)"}) {
      String body = methodBody(safePrefs, sig);
      check(body.contains("value(p, key)") && body.contains("instanceof"),
          "SafePrefs method is type-safe through getAll()/instanceof: " + sig);
    }
    String guardCode = stripComments(read("src/dev/warage/padguard/PhantomGuard.java"));
    check(!guardCode.contains("p.getBoolean(") && !guardCode.contains("p.getLong(")
            && !guardCode.contains("p.getInt(") && !guardCode.contains("prefs(c).getBoolean(")
            && !guardCode.contains("prefs(c).getInt("),
        "PhantomGuard reads every cached value through SafePrefs");
    for (String path : new String[] {"TrackingStore.java", "ThemePreference.java", "GlassDock.java",
        "LiquidGlassDrawable.java", "Views.java"}) {
      check(stripComments(read("src/dev/warage/padguard/" + path)).contains("SafePrefs."),
          path + " reads shared preferences through SafePrefs");
    }

    // --- 2. copy feedback: honest result + "✓ 복사됨" button flip ---
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("private static final long COPY_FEEDBACK_MS = 1800L;"), "COPY_FEEDBACK_MS is 1800 ms");
    String copyText = methodBody(main, "private boolean copyText(String text, String toastMessage)");
    check(copyText.contains("boolean copied = copyToClipboard(text);")
            && copyText.contains("if (copied) {")
            && copyText.indexOf("if (copied) {") < copyText.indexOf("Toast.makeText(this, toastMessage")
            && copyText.indexOf("} else {") > copyText.indexOf("if (copied) {")
            && copyText.indexOf("Lang.t(\"copy_failed_toast\")") > copyText.indexOf("} else {")
            && copyText.contains("return copied;"),
        "copyText returns whether the clipboard write succeeded and shows the success toast only then");
    String copyTo = methodBody(main, "private boolean copyToClipboard(String text)");
    check(copyTo.contains("if (text == null || text.isEmpty()) return false;")
            && copyTo.contains("if (cm == null) return false;")
            && copyTo.contains("if (clip == null) return false;")
            && copyTo.contains("cm.setPrimaryClip(clip);")
            && copyTo.contains("return true;")
            && copyTo.contains("catch (RuntimeException e) {") && copyTo.contains("return false;"),
        "v0.2.10: copyToClipboard refuses null/empty text before touching the clipboard and returns false on failure");
    check(!copyText.contains("catch (RuntimeException ignored) {\n    }\n    if (toastMessage != null)"),
        "the old unconditional success toast is gone");
    String fromButton = methodBody(main, "private void copyFromButton(final Button b, final String text, final String toastMessage)");
    check(fromButton.contains("final String original = String.valueOf(b.getText());")
            && fromButton.contains("if (!copyText(text, toastMessage)) return;")
            && fromButton.contains("b.setText(Lang.t(\"copy_done_label\"));")
            && fromButton.contains("b.setEnabled(false);")
            && fromButton.contains("main.postDelayed(")
            && fromButton.contains("COPY_FEEDBACK_MS);")
            && fromButton.indexOf("b.setEnabled(true);") < fromButton.indexOf("b.setText(original);"),
        "copyFromButton flips the button to ✓ 복사됨 on success and restores it after COPY_FEEDBACK_MS");
    String copyButton = methodBody(main, "private Button copyButton(LinearLayout row, String label, String text, String toastMessage)");
    check(copyButton.contains("Views.button(row, label, () -> copyFromButton(holder[0], text, toastMessage))")
            && copyButton.contains("holder[0] = b;"),
        "copyButton builds a shared Views.button wired to copyFromButton");
    String permCard = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    eq(14, count(permCard, "copyButton("), "fourteen ADB command copy buttons in the Guard permission card use the feedback button (v0.2.4 adds GMS read/fix and the saved-value restore copy)");
    eq(2, count(permCard, "copyButtonThen("), "the two Doze test copy buttons use the feedback button with a post-copy hook (v0.2.1)");
    check(!permCard.contains("copyText("), "the Guard permission card no longer copies without feedback");
    String permDialog = methodBody(main, "private void showPermissionDialog()");
    check(permDialog.contains("copyFromButton(") && permDialog.contains("copyGrantBtn[0]")
            && !permDialog.contains("copyText("), "the permission dialog's grant-copy button gives the same feedback");
    check(methodBody(main, "private void buildColorOsTipsCard(LinearLayout page)").contains("copyButton(")
            && methodBody(main, "private void buildWhitelistSection(LinearLayout card)").contains("copyButton("),
        "the Athena and battery-whitelist ADB copy buttons use the same feedback button");
    check(main.contains("copyText(Diagnostic.build(diagnosticReport()), Lang.t(\"diag_copied\"))")
            && main.contains("copyText(TrackerBackup.exportJson(tracked), Lang.t(\"backup_copied\"))"),
        "diagnostic and backup copy still use copyText's honest success/failure toast");
    for (String code : Lang.CODES) {
      String done = Lang.t(code, "copy_done_label");
      String failed = Lang.t(code, "copy_failed_toast");
      check(done.startsWith("✓ ") && done.length() <= 20 && !done.equals("copy_done_label"),
          code + " copy_done_label is a short ✓ confirmation: " + done);
      check(!failed.equals("copy_failed_toast") && failed.length() <= 130
              && failed.indexOf('\n') < 0 && !failed.contains("%"),
          code + " copy_failed_toast is one plain sentence: " + failed);
    }
    eq("✓ 복사됨", Lang.t("ko", "copy_done_label"), "ko copy confirmation text");
  }

  /**
   * v0.1.4 audit: Unicode line breaks (U+2028/U+2029/U+0085) cannot forge lines in a backup, the
   * 0-byte stream guard matches AppUpdater's semantics (64 tolerated, the 65th consecutive fails),
   * inner-BOM tolerance and the 64/65 nesting boundary hold, corrupted-backup messages are the
   * same for paste and file import, and the Notify attention breakdown follows the shared rule.
   */
  private static void v014Audit() throws Exception {
    // --- 1. BackupFile: 0-byte stream boundary ---
    eq(64, BackupFile.MAX_ZERO_READS, "MAX_ZERO_READS is 64");
    InputStream zeros64 = new InputStream() {
      private int zeros = 0;
      @Override public int read() { return 'x'; }
      @Override public int read(byte[] b, int off, int len) {
        if (zeros < 64) { zeros++; return 0; }
        if (zeros == 64) { zeros = 65; b[off] = 'o'; b[off + 1] = 'k'; return 2; }
        return -1;
      }
    };
    eq("ok", BackupFile.decodeUtf8(BackupFile.readBounded(zeros64, 16)),
        "64 consecutive 0-byte reads followed by data still succeed");
    InputStream zeros64eof = new InputStream() {
      private int zeros = 0;
      @Override public int read() { return -1; }
      @Override public int read(byte[] b, int off, int len) { return zeros++ < 64 ? 0 : -1; }
    };
    eq(0, BackupFile.readBounded(zeros64eof, 16).length, "64 consecutive 0-byte reads then EOF -> empty file");
    InputStream zeros65 = new InputStream() {
      private int zeros = 0;
      @Override public int read() { return 0; }
      @Override public int read(byte[] b, int off, int len) { return ++zeros <= 65 ? 0 : -1; }
    };
    boolean stalled65 = false;
    try {
      BackupFile.readBounded(zeros65, 16);
    } catch (IOException e) {
      stalled65 = BackupFile.STALLED.equals(e.getMessage()) && BackupFile.isStalled(e);
    }
    check(stalled65, "the 65th consecutive 0-byte read is refused with STALLED");
    InputStream reset = new InputStream() {
      private int zeros = 0;
      private int served = 0;
      @Override public int read() { return 'a'; }
      @Override public int read(byte[] b, int off, int len) {
        if (served >= 2) return -1;
        if (zeros < 60) { zeros++; return 0; }
        zeros = 0;
        b[off] = served == 0 ? (byte) 'a' : (byte) 'b';
        served++;
        return 1;
      }
    };
    eq("ab", BackupFile.decodeUtf8(BackupFile.readBounded(reset, 16)),
        "a data chunk resets the consecutive empty-read counter (60 zeros + a + 60 zeros + b)");
    check(BackupFile.isStalled(new IOException(BackupFile.STALLED))
            && BackupFile.isStalled(new IOException("wrap", new IOException(BackupFile.STALLED)))
            && !BackupFile.isStalled(new IOException(BackupFile.TOO_LARGE))
            && !BackupFile.isStalled(null),
        "isStalled recognises the STALLED refusal directly and as a cause, never TOO_LARGE");
    check(BackupFile.isTooLarge(new IOException(BackupFile.TOO_LARGE))
            && !BackupFile.isTooLarge(new IOException(BackupFile.STALLED)),
        "isTooLarge and isStalled never claim each other's refusal");

    // --- 2. TrackerBackup: Unicode line breaks cannot forge or glue lines ---
    for (String br : new String[] {"\u2028", "\u2029", "\u0085"}) {
      TrackerBackup.Result raw = TrackerBackup.parse("{\"packages\":[\"com.a.b" + br + "com.c.d\"]}");
      check(!raw.valid && TrackerBackup.REASON_BAD_JSON.equals(raw.reason),
          "a raw U+" + Integer.toHexString(br.charAt(0)) + " inside a JSON string is bad_json, not one glued line");
      TrackerBackup.Result escaped = TrackerBackup.parse(
          "{\"packages\":[\"com.a.b\\u" + String.format("%04x", (int) br.charAt(0)) + "com.c.d\"]}");
      check(!escaped.valid && TrackerBackup.REASON_NO_VALID_PACKAGES.equals(escaped.reason) && escaped.ignored == 1,
          "an escaped U+" + Integer.toHexString(br.charAt(0)) + " in an entry is ignored, never a package name");
      TrackerBackup.Result plain = TrackerBackup.parse("com.a.b" + br + "com.c.d");
      check(plain.valid && plain.packages.equals(Arrays.asList("com.a.b", "com.c.d")) && plain.ignored == 0,
          "U+" + Integer.toHexString(br.charAt(0)) + " separates entries in a plain list");
      TrackerBackup.Result ts = TrackerBackup.parse(
          "{\"exportedAt\":\"2026-12-26T04:30:00+09:00\\u" + String.format("%04x", (int) br.charAt(0))
              + "evil\",\"packages\":[\"com.a.b\"]}");
      check(ts.valid && ts.exportedAt.isEmpty(),
          "an exportedAt value carrying U+" + Integer.toHexString(br.charAt(0)) + " is dropped, not printed");
    }
    TrackerBackup.Result nelWs = TrackerBackup.parse("{\"app\":\"PadGuard\",\u0085\"packages\":[\"com.a.b\"]}");
    check(nelWs.valid && nelWs.packages.size() == 1, "U+0085 between members counts as JSON whitespace");
    TrackerBackup.Result innerBom = TrackerBackup.parse("{\"packages\":[\"com.a.b\",\uFEFF\"com.c.d\"]}");
    check(innerBom.valid && innerBom.ignored == 0 && innerBom.packages.size() == 2,
        "an inner BOM before an array element is still tolerated (v0.1.2 rule kept)");

    // --- 3. JSON nesting 64/65 boundary in skipped values and package-array elements ---
    StringBuilder open64 = new StringBuilder();
    StringBuilder close64 = new StringBuilder();
    for (int i = 0; i < 64; i++) { open64.append('['); close64.append(']'); }
    StringBuilder open65 = new StringBuilder(open64);
    StringBuilder close65 = new StringBuilder(close64);
    open65.append('[');
    close65.append(']');
    TrackerBackup.Result field64 = TrackerBackup.parse(
        "{\"note\":" + open64 + close64 + ",\"packages\":[\"com.a.b\"]}");
    check(field64.valid && field64.packages.equals(Collections.singletonList("com.a.b")),
        "64-level nesting in a skipped top-level field is accepted");
    TrackerBackup.Result field65 = TrackerBackup.parse(
        "{\"note\":" + open65 + close65 + ",\"packages\":[\"com.a.b\"]}");
    check(!field65.valid && TrackerBackup.REASON_TOO_DEEP.equals(field65.reason),
        "65-level nesting in a skipped top-level field is too_deep");
    // The packages array itself is level 1: a 63-level nested element is 64 levels in total.
    StringBuilder open63 = new StringBuilder();
    StringBuilder close63 = new StringBuilder();
    for (int i = 0; i < 63; i++) { open63.append('['); close63.append(']'); }
    TrackerBackup.Result elem63 = TrackerBackup.parse("{\"packages\":[" + open63 + close63 + "]}");
    check(!elem63.valid && TrackerBackup.REASON_FIELD_TYPE.equals(elem63.reason)
            && "packages[0]".equals(elem63.field) && elem63.packages.isEmpty(),
        "a 63-level nested non-string element in packages is field_type naming packages[0] (v0.1.11)");
    TrackerBackup.Result elem64 = TrackerBackup.parse("{\"packages\":[" + open64 + close64 + "]}");
    check(!elem64.valid && TrackerBackup.REASON_TOO_DEEP.equals(elem64.reason),
        "a 64-level nested element in packages (65 levels with the array) is too_deep");
    TrackerBackup.Result bracketsInString = TrackerBackup.parse(
        "{\"note\":\"" + open65 + "\",\"packages\":[\"com.a.b\"]}");
    check(bracketsInString.valid && bracketsInString.packages.size() == 1,
        "brackets inside a string are not nesting");

    // --- 4. AttentionBreakdown follows the one shared needs-attention rule ---
    TrackerApps.AttentionBreakdown all = new TrackerApps.AttentionBreakdown();
    eq(0, all.installed, "empty breakdown installed=0");
    eq(0, all.attention, "empty breakdown attention=0");
    int[][] matrix = {{1, 1}, {1, 0}, {1, -1}, {0, 1}, {0, 0}, {0, -1}};
    for (int[] c : matrix) {
      boolean exempt = c[0] == 1;
      int ns = c[1];
      TrackerApps.AttentionBreakdown one = new TrackerApps.AttentionBreakdown();
      one.add(exempt, ns);
      eq(1, one.installed, "one installed app counted");
      eq(TrackerApps.needsAttention(exempt, ns) ? 1 : 0, one.attention, "attention follows needsAttention");
      eq(exempt ? 0 : 1, one.batteryLimited, "batteryLimited counts only non-exempt apps");
      eq(ns == TrackerApps.NOTIF_BLOCKED ? 1 : 0, one.notifBlocked, "notifBlocked counts blocked alerts");
      eq(ns == TrackerApps.NOTIF_UNKNOWN ? 1 : 0, one.notifUnknown, "notifUnknown counts unreadable alerts");
      all.add(exempt, ns);
    }
    eq(6, all.installed, "6 matrix apps installed");
    eq(5, all.attention, "5 of the 6 combinations need attention");
    eq(3, all.batteryLimited, "3 apps still need a battery exemption");
    eq(2, all.notifBlocked, "2 apps have blocked alerts");
    eq(2, all.notifUnknown, "2 apps have unreadable alerts");
    check(all.attention <= all.batteryLimited + all.notifBlocked + all.notifUnknown,
        "every app needing attention is counted by at least one cause column");
    TrackerApps.AttentionBreakdown ok = new TrackerApps.AttentionBreakdown();
    ok.add(true, TrackerApps.NOTIF_ALLOWED);
    ok.add(true, TrackerApps.NOTIF_ALLOWED);
    eq(2, ok.installed, "two clean apps");
    eq(0, ok.attention, "clean apps need no attention");
    eq(0, ok.batteryLimited + ok.notifBlocked + ok.notifUnknown, "clean apps tally no cause");

    // --- 5. Corrupted-backup messages: paste and file import share the same path ---
    for (String reason : new String[] {TrackerBackup.REASON_EMPTY, TrackerBackup.REASON_TOO_LARGE,
        TrackerBackup.REASON_BAD_JSON, TrackerBackup.REASON_NO_PACKAGES,
        TrackerBackup.REASON_UNSUPPORTED_SCHEMA, TrackerBackup.REASON_EMPTY_LIST,
        TrackerBackup.REASON_NO_VALID_PACKAGES, TrackerBackup.REASON_TOO_DEEP}) {
      String key = TrackerBackup.reasonKey(reason);
      check(Lang.hasKey(key), "rejection reason has a Lang key: " + reason + " -> " + key);
    }
    check(Lang.hasKey("backup_file_stalled"), "stalled backup-file message key exists");
    for (String code : Lang.CODES) {
      String stalled = Lang.t(code, "backup_file_stalled");
      check(stalled != null && !stalled.isEmpty() && !stalled.equals("backup_file_stalled")
              && stalled.indexOf('\n') < 0 && !stalled.contains("%"),
          code + " backup_file_stalled is one plain localized sentence: " + stalled);
      String brk = Lang.raw(code, "notify_attention_breakdown");
      check(brk != null && brk.contains("%1$d") && brk.contains("%2$d") && brk.contains("%3$d")
              && brk.indexOf('\n') < 0 && brk.length() <= 120,
          code + " notify_attention_breakdown takes three counts on one caption line (" + (brk == null ? 0 : brk.length()) + ")");
    }
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    check(result.contains("BackupFile.isTooLarge(t)")
            && result.contains("Lang.t(\"backup_invalid_too_large\")")
            && result.contains("BackupFile.isStalled(t)")
            && result.contains("Lang.t(\"backup_file_stalled\")")
            && result.contains("Lang.f(\"backup_file_read_failed\", message(t))")
            && result.contains("postBackupImportText(text)"),
        "a picked file with a stalled/corrupt read reports the same localized reasons as a paste (no raw English stream text)");
    String postImport = methodBody(main, "private static void postBackupImportText(final String text)");
    check(postImport.contains("host.onRestoreBackupClick(text)"),
        "a read backup file enters the same parse + confirm flow as a pasted backup");
    String restoreClick = methodBody(main, "private void onRestoreBackupClick(String text)");
    check(restoreClick.contains("TrackerBackup.parse(text)")
            && restoreClick.contains("TrackerBackup.rejectionMessage(result)"),
        "paste and file import both reject through TrackerBackup.rejectionMessage (field-aware message per reason)");
  }

  /**
   * v0.1.5 audit: JSON hex escapes (backslash-u + 4 digits) must be four ASCII hex digits (full-width / Arabic-Indic digits
   * used to decode through Character.digit), schema/version scalars accept ASCII digits only, and
   * the AttentionBreakdown / QuickAction rotation + 360 dp contracts are re-checked.
   */
  private static void v015Audit() throws Exception {
    String base = "\"packages\":[\"com.a.b\"]";
    // --- 1. full-width / Arabic-Indic digits are never a schema or legacy version ---
    String[][] badSchemas = {
      {"\"２\"", "full-width 2"}, {"\"٢\"", "Arabic-Indic 2"}, {"\"２３\"", "full-width 23"},
      {"\"１２３４\"", "full-width 1234"},
      {"\"\uFF10\uFF10\uFF12\"", "full-width 002 (U+FF10..)"}, {"\"\u0660\u0661\"", "Arabic-Indic 01"},
      {"\"\u0032\u0032\u0032\u0032\u0032\u0032\u0032\"", "7 ASCII digits (over the 6-digit cap)"}
    };
    for (String[] b : badSchemas) {
      TrackerBackup.Result r = TrackerBackup.parse("{\"schema\":" + b[0] + "," + base + "}");
      check(!r.valid && TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(r.reason),
          "schema " + b[1] + " is rejected as unsupported_schema (got " + r.reason + ")");
    }
    // v0.2.0 audit: a bare non-ASCII digit (２, ٢) is not a JSON number at all — the strict
    // official object grammar now rejects it as bad_json instead of reading it as a version token.
    for (String[] b : new String[][] {{"２", "bare full-width 2"}, {"٢", "bare Arabic-Indic 2"}}) {
      TrackerBackup.Result r = TrackerBackup.parse("{\"schema\":" + b[0] + "," + base + "}");
      check(!r.valid && TrackerBackup.REASON_BAD_JSON.equals(r.reason),
          "schema " + b[1] + " is rejected as bad_json (not a JSON number; got " + r.reason + ")");
    }
    for (String bad : new String[] {"\"١\"", "\"１\""}) {
      TrackerBackup.Result r = TrackerBackup.parse("{\"version\":" + bad + "," + base + "}");
      check(!r.valid && TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(r.reason),
          "legacy version " + bad + " is rejected as unsupported_schema");
    }
    for (String bad : new String[] {"١", "１"}) {
      TrackerBackup.Result r = TrackerBackup.parse("{\"version\":" + bad + "," + base + "}");
      check(!r.valid && TrackerBackup.REASON_BAD_JSON.equals(r.reason),
          "legacy bare non-ASCII version " + bad + " is rejected as bad_json (v0.2.0)");
    }
    TrackerBackup.Result ok2 = TrackerBackup.parse("{\"schema\":2," + base + "}");
    check(ok2.valid && ok2.packages.equals(Collections.singletonList("com.a.b")), "plain schema 2 still restores");
    TrackerBackup.Result ok1 = TrackerBackup.parse("{\"version\":1," + base + "}");
    check(ok1.valid, "legacy version 1 still restores");
    TrackerBackup.Result tooNew = TrackerBackup.parse("{\"schema\":3," + base + "}");
    check(!tooNew.valid && TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(tooNew.reason), "schema 3 is still unsupported");

    // --- 2. backslash-u escapes: four ASCII hex digits only; non-ASCII digits never decode ---
    TrackerBackup.Result ascSchema =
        TrackerBackup.parse("{\"schema\":\"\\u0032\"," + base + "}");
    check(ascSchema.valid, "an ASCII \\u0032 escape still decodes to schema 2");
    TrackerBackup.Result ascPkg =
        TrackerBackup.parse("{\"packages\":[\"\\u0063om.a.b\"]}");
    check(ascPkg.valid && ascPkg.packages.equals(Collections.singletonList("com.a.b")),
        "an ASCII \\u0063 escape still decodes to package com.a.b");
    String[] badEscapes = {
      "\\u００６３", // full-width 0 0 6 3 -> used to decode to 'c'
      "\\u٠٠٦٣", // Arabic-Indic 0 0 6 3
      "\\u１２３４", // full-width 1 2 3 4
      "\\u٠٠٣٢", // Arabic-Indic 0 0 3 2 -> used to decode to '2'
      "\\u００３２"  // full-width 0 0 3 2
    };
    for (String esc : badEscapes) {
      TrackerBackup.Result pkg = TrackerBackup.parse("{\"packages\":[\"" + esc + "om.a.b\"]}");
      check(!pkg.valid && TrackerBackup.REASON_NO_VALID_PACKAGES.equals(pkg.reason) && pkg.ignored == 1,
          "non-ASCII \\u escape is not decoded into ASCII letters: " + esc);
      TrackerBackup.Result sc = TrackerBackup.parse("{\"schema\":\"" + esc + "\"," + base + "}");
      check(!sc.valid && TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(sc.reason),
          "non-ASCII \\u escape schema is rejected: " + esc);
    }
    // a short/truncated backslash-u sequence does not crash or swallow the rest
    TrackerBackup.Result shortEsc = TrackerBackup.parse("{\"packages\":[\"com.a.b\\u00\"]}");
    check(shortEsc.valid && shortEsc.packages.equals(Collections.singletonList("com.a.bu00")),
        "a truncated \\u00 escape keeps a literal 'u' (no crash, never decoded)");
    TrackerBackup.Result zzz = TrackerBackup.parse("{\"packages\":[\"com.a.b\\u00ZZ\"]}");
    check(zzz.valid && zzz.packages.equals(Collections.singletonList("com.a.bu00ZZ")),
        "a \\u00ZZ escape keeps literal text (never decoded)");
    // direct full-width letters/digits in a package name are rejected too
    check(!TrackerApps.isValidPackage("\uFF43om.a.b"), "full-width letters are not a package name");
    check(!TrackerApps.isValidPackage("com.a.b\uFF11"), "a full-width digit is not a package-name character");
    check(!TrackerApps.isValidPackage("com.a.b\u0661"), "an Arabic-Indic digit is not a package-name character");
    // full-width digits in exportedAt are dropped by the timestamp sanitizer
    TrackerBackup.Result ts = TrackerBackup.parse(
        "{\"exportedAt\":\"2026-12-26T04:30:0\uFF10+09:00\"," + base + "}");
    check(ts.valid && ts.exportedAt.isEmpty(), "a full-width digit in exportedAt drops the timestamp");
    // source contract: the ASCII-only hex helper exists and parseInt is reached only through it
    String backupSrc = read("src/dev/warage/padguard/TrackerBackup.java");
    check(backupSrc.contains("private static boolean isAsciiHex4(String s, int at)")
            && backupSrc.contains("if (i + 4 < s.length() && isAsciiHex4(s, i + 1)) {")
            && backupSrc.contains("if (c < '0' || c > '9') return -1;"),
        "TrackerBackup guards \\u escapes with isAsciiHex4 and schema digits with the ASCII range");

    // --- 3. AttentionBreakdown / QuickAction rotation preservation + 360 dp consistency ---
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String status = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    check(status.contains("PhantomProcess.State st = guardState;")
            && status.contains("quickActionRow(card, st);"),
        "the quick-action badge is built from the restored guardState (survives rotation)");
    String quick = methodBody(main, "private void quickActionRow(LinearLayout card, PhantomProcess.State st)");
    check(quick.contains("QuickAction.state(adbOk, rootOk, shizukuOk, st.verdict)"),
        "QuickAction derives from the restored verdict + live capability flags (ADB/su/Shizuku, no separate saved state to drift)");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("TrackerApps.AttentionBreakdown breakdown = new TrackerApps.AttentionBreakdown();")
            && trackedCard.contains("breakdown.add(exempt, ns);")
            && trackedCard.indexOf("breakdown.add(exempt, ns);") < trackedCard.indexOf("notify_attention_breakdown"),
        "the attention breakdown is re-tallied from the same live snapshot on every render (rotation reproduces it)");
    String save = methodBody(main, "protected void onSaveInstanceState(Bundle out)");
    check(!save.contains("breakdown") && save.contains("out.putBoolean(\"notifyOnlyAttention\", notifyOnlyAttention);")
            && save.contains("out.putBoolean(\"notifySortByName\", notifySortByName);")
            && save.contains("out.putBoolean(\"guardStateSaved\", true);"),
        "the filter, sort toggle and Guard state survive rotation; breakdown counts are never stored stale");
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(restore.contains("notifyOnlyAttention = state.getBoolean(\"notifyOnlyAttention\", false);")
            && restore.contains("notifySortByName = state.getBoolean(\"notifySortByName\", false);"),
        "filter and sort toggle are restored after rotation");
    // 360 dp budgets: the two new caption families stay within a wrapped caption at 360 dp
    float card360 = NarrowLayout.cardContentWidthDp(360);
    eq(328f, card360, "360 dp card content width is 296 dp (16 dp page side + 16 dp card padding, v0.2.3)");
    for (String code : Lang.CODES) {
      String brk3 = Lang.format(code, "notify_attention_breakdown", 123, 123, 123);
      check(brk3.indexOf('\n') < 0 && brk3.length() <= 120,
          code + " attention breakdown at 3-digit counts stays a wrapped caption (" + brk3.length() + ")");
      for (String k : new String[] {"quick_badge_need_perm", "quick_badge_ready_adb",
          "quick_badge_ready_root", "quick_badge_ready_both", "quick_badge_unknown"}) {
        String badge = Lang.t(code, k);
        check(badge.indexOf('\n') < 0 && badge.length() <= 40,
            code + " " + k + " stays within the 360 dp pill budget (" + badge.length() + ")");
      }
    }
    check(main.contains("out.putInt(\"guardMonitor\", guardState.monitor);")
            && restore.contains("new PhantomProcess.State("),
        "the Guard state snapshot (verdict, max, sync) is restored for the badge and status card");
  }

  /**
   * v0.1.6 audit: the last-JSON-backup change hint (backupSameAsNow / backupStateKey) compares the
   * tracked-app count recorded at backup time with the current count; re-checks the U+2028 / U+2029
   * line-break rules, the BackupFile 0-byte stream 64/65 boundary and the full-width / Arabic-Indic
   * digit rejection, and pins the caption wiring in MainActivity.
   */
  private static void v016Audit() throws Exception {
    // --- 1. backup change hint: backup-time count vs current count ---
    eq("backup_state_same", TrackerBackup.BACKUP_STATE_SAME, "same-state Lang key constant");
    eq("backup_state_changed", TrackerBackup.BACKUP_STATE_CHANGED, "changed-state Lang key constant");
    check(Lang.hasKey(TrackerBackup.BACKUP_STATE_SAME) && Lang.hasKey(TrackerBackup.BACKUP_STATE_CHANGED),
        "both change-hint strings exist in the string table");
    check(TrackerBackup.backupSameAsNow(5, 5), "5 -> 5 apps: same as now");
    check(!TrackerBackup.backupSameAsNow(5, 6), "one app added after the backup: changed");
    check(!TrackerBackup.backupSameAsNow(5, 4), "one app removed after the backup: changed");
    check(TrackerBackup.backupSameAsNow(0, 0), "an empty backup and an empty list: same");
    check(!TrackerBackup.backupSameAsNow(0, 1), "an empty backup and one tracked app: changed");
    check(TrackerBackup.backupSameAsNow(1, 0) == false, "one backed-up app and an empty list: changed");
    check(!TrackerBackup.backupSameAsNow(-1, -1), "a negative (never backed up) marker never matches");
    check(!TrackerBackup.backupSameAsNow(-1, 0), "negative backup count vs 0: changed");
    eq("backup_state_same", TrackerBackup.backupStateKey(3, 3), "state key same");
    eq("backup_state_changed", TrackerBackup.backupStateKey(3, 4), "state key changed");
    eq("backup_state_changed", TrackerBackup.backupStateKey(-1, 0), "never backed up -> changed");
    // the counts compared are the exported (valid, de-duplicated) counts
    List<String> backedUp = Arrays.asList("com.a.one", "com.a.one", "bad name", "com.b.two", "com.c.three");
    List<String> nowAdded = Arrays.asList("com.a.one", "com.b.two", "com.c.three", "com.d.four");
    List<String> nowSame = Arrays.asList("com.a.one", "com.b.two", "com.c.three");
    eq(3, TrackerBackup.exportedCount(backedUp), "exportedCount ignores duplicates and invalid entries");
    check(TrackerBackup.backupSameAsNow(
            TrackerBackup.exportedCount(backedUp), TrackerBackup.exportedCount(nowSame)),
        "same valid tracked-app count -> same hint");
    check(!TrackerBackup.backupSameAsNow(
            TrackerBackup.exportedCount(backedUp), TrackerBackup.exportedCount(nowAdded)),
        "a tracked app added after the backup -> changed hint");
    for (String code : Lang.CODES) {
      String same = Lang.t(code, TrackerBackup.BACKUP_STATE_SAME);
      String changed = Lang.t(code, TrackerBackup.BACKUP_STATE_CHANGED);
      check(same != null && !same.trim().isEmpty() && !same.equals(TrackerBackup.BACKUP_STATE_SAME),
          code + " translates backup_state_same");
      check(changed != null && !changed.trim().isEmpty() && !changed.equals(TrackerBackup.BACKUP_STATE_CHANGED),
          code + " translates backup_state_changed");
      check(same.indexOf('\n') < 0 && changed.indexOf('\n') < 0, code + " change hints stay on one line");
    }
    eq("지금과 같음", Lang.t("ko", "backup_state_same"), "ko same hint");
    eq("이후 변경됨 — 다시 백업하세요", Lang.t("ko", "backup_state_changed"), "ko changed hint");

    // --- 2. MainActivity caption wiring ---
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String backupSection = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    check(backupSection.contains("lastBackup.stateKey(")
            && backupSection.contains("\"backup_state_same\"") == false
            && backupSection.contains("CheckStamp.dateClock(lastBackup.whenMs)")
            && backupSection.contains("lastBackup.count,") && backupSection.contains("backupState")
            && backupSection.indexOf("lastBackup.stateKey(") < backupSection.indexOf("Views.caption("),
        "the backup caption appends the change hint computed from the backup stamp and the current tracked list (v0.1.7: fingerprint)");
    check(backupSection.indexOf("if (lastBackup.whenMs > 0) {") > 0
            && backupSection.indexOf("if (lastBackup.whenMs > 0) {") < backupSection.indexOf("Views.caption(card, Lang.t(\"backup_caption\"));"),
        "the hint is part of the last-backup caption shown only when a backup exists");

    // --- 3. regression: U+2028 / U+2029 line-break handling ---
    check(TrackerBackup.parse("{\"packages\":[\"com.a.b\u2028com.c.d\"]}").reason
            .equals(TrackerBackup.REASON_BAD_JSON),
        "a raw U+2028 inside a JSON string is still malformed (bad_json)");
    check(TrackerBackup.parse("{\"packages\":[\"com.a.b\u2029com.c.d\"]}").reason
            .equals(TrackerBackup.REASON_BAD_JSON),
        "a raw U+2029 inside a JSON string is still malformed (bad_json)");
    TrackerBackup.Result plainSep = TrackerBackup.parse("com.a.b\u2028com.c.d\u2029com.e.f");
    check(plainSep.valid && plainSep.packages.equals(Arrays.asList("com.a.b", "com.c.d", "com.e.f")),
        "U+2028 / U+2029 still separate a plain package list");
    check(TrackerBackup.parse("{\"exportedAt\":\"2026-12-26T04:30:00\u2028+09:00\",\"packages\":[\"com.a.b\"]}").reason
            .equals(TrackerBackup.REASON_BAD_JSON),
        "a raw U+2028 inside exportedAt is malformed (bad_json)");
    TrackerBackup.Result escAt = TrackerBackup.parse(
        "{\"exportedAt\":\"2026\\u2028-12-26T04:30:00Z\",\"packages\":[\"com.a.b\"]}");
    check(escAt.valid && escAt.exportedAt.isEmpty(),
        "an escaped \\u2028 inside exportedAt restores the packages but the timestamp is dropped");
    TrackerBackup.Result escPkg = TrackerBackup.parse("{\"packages\":[\"com.a\\u2028b\",\"com.c.d\"]}");
    check(escPkg.valid && escPkg.packages.equals(Collections.singletonList("com.c.d")) && escPkg.ignored == 1,
        "an escaped \\u2028 inside a package entry is skipped as a control character");
    TrackerBackup.Result clean = TrackerBackup.parse(
        "{\"exportedAt\":\"2026-12-26T04:30:00+09:00\",\"packages\":[\"com.a.b\"]}");
    check(clean.valid && "2026-12-26T04:30:00+09:00".equals(clean.exportedAt), "a clean exportedAt is kept");
    TrackerBackup.Result nel = TrackerBackup.parse("com.a.b\u0085com.c.d");
    check(nel.valid && nel.packages.size() == 2, "U+0085 still separates a plain package list");

    // --- 4. regression: BackupFile zero-byte stream 64/65 boundary ---
    byte[] ok64 = BackupFile.readBounded(new ZeroStream(64, "ok".getBytes(StandardCharsets.UTF_8)), 100);
    check(Arrays.equals("ok".getBytes(StandardCharsets.UTF_8), ok64), "64 consecutive 0-byte reads are tolerated");
    boolean stalled65 = false;
    try {
      BackupFile.readBounded(new ZeroStream(65, "ok".getBytes(StandardCharsets.UTF_8)), 100);
    } catch (IOException e) {
      stalled65 = BackupFile.STALLED.equals(e.getMessage()) && BackupFile.isStalled(e);
    }
    check(stalled65, "the 65th consecutive 0-byte read fails with STALLED");
    byte[] reset = BackupFile.readBounded(
        new ZeroStream(64, "a".getBytes(StandardCharsets.UTF_8), "b".getBytes(StandardCharsets.UTF_8)), 100);
    check("ab".equals(new String(reset, StandardCharsets.UTF_8)),
        "a non-zero read resets the empty-read counter (64 zeros, data, 64 zeros, data)");
    byte[] resetEdges = BackupFile.readBounded(
        new ZeroStream(new int[] {64, 64}, "a".getBytes(StandardCharsets.UTF_8), "b".getBytes(StandardCharsets.UTF_8)), 100);
    check("ab".equals(new String(resetEdges, StandardCharsets.UTF_8)), "64 zeros after data are still tolerated");
    boolean stalledReset = false;
    try {
      BackupFile.readBounded(
          new ZeroStream(new int[] {64, 65}, "a".getBytes(StandardCharsets.UTF_8), "b".getBytes(StandardCharsets.UTF_8)),
          100);
    } catch (IOException e) {
      stalledReset = BackupFile.isStalled(e);
    }
    check(stalledReset, "the counter resets after data, so 65 zeros after it fail again");
    eq(0, BackupFile.readBounded(new ByteArrayInputStream(new byte[0]), 10).length, "an empty stream reads as empty");

    // --- 5. regression: full-width / Arabic-Indic digits never pass as schema/version/escape ---
    check(TrackerBackup.parse("{\"schema\":\"２\",\"packages\":[\"com.a.b\"]}").reason
            .equals(TrackerBackup.REASON_UNSUPPORTED_SCHEMA),
        "full-width schema digit is still rejected");
    check(TrackerBackup.parse("{\"schema\":\"٢\",\"packages\":[\"com.a.b\"]}").reason
            .equals(TrackerBackup.REASON_UNSUPPORTED_SCHEMA),
        "Arabic-Indic schema digit is still rejected");
    TrackerBackup.Result fwEsc = TrackerBackup.parse("{\"packages\":[\"\\u００６３om.a.b\"]}");
    check(!fwEsc.valid && fwEsc.ignored == 1, "a full-width \\u escape still does not decode");
    TrackerBackup.Result okEsc = TrackerBackup.parse("{\"packages\":[\"\\u0063om.a.b\"]}");
    check(okEsc.valid && okEsc.packages.equals(Collections.singletonList("com.a.b")), "an ASCII \\u0063 escape still decodes");

    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest bumped to versionCode 23 / versionName 0.1.13");
  }

  /**
   * v0.1.7 audit: backup content fingerprint — TrackerBackup.backupSignature (SHA-256 of the
   * canonical tracked-app set) and BackupStamp (time + count + signature; same-count swap is
   * detected, legacy count-only stamps keep the v0.1.6 count rule, malformed pref values
   * normalize to ""), plus the MainActivity wiring (backup_last_sig pref, BackupStamp field,
   * copy/export stamping) and the unchanged JSON format / caption contract.
   */
  private static void v017Audit() throws Exception {
    // --- 1. backupSignature: canonical SHA-256 of the exported package set ---
    eq(64, BackupStamp.SIGNATURE_CHARS, "SIGNATURE_CHARS is the 64-char SHA-256 hex length");
    eq("padguard.tracked_apps.v1\n", TrackerBackup.SIGNATURE_DOMAIN, "signature domain prefix is versioned");
    eq("9db7f36bcb316685f64f39d8ece8451bb98939a05253f2f7df482e1617101e4d",
        TrackerBackup.backupSignature(Collections.<String>emptyList()), "empty list signature (domain prefix only)");
    eq("9db7f36bcb316685f64f39d8ece8451bb98939a05253f2f7df482e1617101e4d",
        TrackerBackup.backupSignature(null), "null list hashes like the empty list");
    eq("9db7f36bcb316685f64f39d8ece8451bb98939a05253f2f7df482e1617101e4d",
        TrackerBackup.backupSignature(Arrays.asList("bad name", "com.", "..", "com..x")),
        "a list with only invalid entries hashes like the empty list");
    String sigAB = TrackerBackup.backupSignature(Arrays.asList("com.a.one", "com.b.two"));
    eq("f2ec30e50310618c022cb87b50d8e9fb1a8f9ed8930f4e1dfa7631e5b519c8e0", sigAB,
        "known vector for [com.a.one, com.b.two] (sorted canonical form)");
    eq(sigAB, TrackerBackup.backupSignature(Arrays.asList("com.b.two", "com.a.one")),
        "the fingerprint is order-independent (same set, different order)");
    eq(sigAB, TrackerBackup.backupSignature(Arrays.asList("com.b.two", "com.a.one", "com.b.two", "bad name", "com.a.one")),
        "duplicates and invalid entries are dropped exactly like exportJson");
    String sigSwap = TrackerBackup.backupSignature(Arrays.asList("com.a.one", "com.b.three"));
    eq("c91c380d58289a6155f7c51c355ee2af56213ca281e316826efe1dcc9990d312", sigSwap,
        "known vector for the swapped list [com.a.one, com.b.three]");
    check(!sigAB.equals(sigSwap), "swapping one package for another changes the fingerprint even with the same count");
    check(!sigAB.equals(TrackerBackup.backupSignature(Arrays.asList("com.a.one"))), "removing an app changes the fingerprint");
    check(!sigAB.equals(TrackerBackup.backupSignature(Arrays.asList("com.a.one", "com.b.two", "com.c.three"))),
        "adding an app changes the fingerprint");
    for (String listLabel : new String[] {"empty", "ab", "swap"}) {
      String sig = listLabel.equals("empty")
          ? TrackerBackup.backupSignature(Collections.<String>emptyList())
          : listLabel.equals("ab")
              ? sigAB
              : sigSwap;
      check(BackupStamp.isWellFormedSignature(sig) && sig.length() == 64
              && sig.equals(sig.toLowerCase(java.util.Locale.ROOT)),
          "backupSignature returns 64 lower-case hex chars (" + listLabel + ")");
    }
    // the fingerprint covers the same entries the JSON backup writes
    List<String> messy = Arrays.asList("com.b.two", "com.a.one", "com.a.one", "bad name", "com.c.three");
    TrackerBackup.Result roundTrip = TrackerBackup.parse(TrackerBackup.exportJson(messy, "2026-12-26T16:00:00+09:00"));
    check(roundTrip.valid && TrackerBackup.backupSignature(roundTrip.packages).equals(TrackerBackup.backupSignature(messy)),
        "parsing the exported JSON back gives the same fingerprint (valid, de-duplicated entries)");
    check(!TrackerBackup.exportJson(messy, "2026-12-26T16:00:00+09:00").contains("signature")
            && !TrackerBackup.exportJson(messy, "2026-12-26T16:00:00+09:00").contains("sig"),
        "the JSON backup format itself is unchanged (schema 2, no new field; the fingerprint stays local)");

    // --- 2. BackupStamp: normalization + comparison rules ---
    BackupStamp none = BackupStamp.none();
    check(none.whenMs == 0L && none.count == 0 && none.signature.isEmpty() && !none.hasSignature() && !none.present(),
        "BackupStamp.none() is the hidden never-backed-up stamp");
    BackupStamp made = BackupStamp.of(1_800_000_000_000L, Arrays.asList("com.b.two", "com.a.one", "bad name"));
    check(made.present() && made.whenMs == 1_800_000_000_000L && made.count == 2 && sigAB.equals(made.signature)
            && made.hasSignature(),
        "BackupStamp.of snapshots the valid tracked count and the fingerprint");
    BackupStamp clamped = new BackupStamp(-5L, -3, null);
    check(clamped.whenMs == 0L && clamped.count == 0 && clamped.signature.isEmpty(), "constructor clamps negatives and null signature");
    BackupStamp upper = new BackupStamp(1L, 1, "  " + sigAB.toUpperCase(java.util.Locale.ROOT) + " ");
    check(sigAB.equals(upper.signature), "an upper-case signature with outer spaces normalizes to the lower-case digest");
    for (String badSig : new String[] {
      "", "abc", sigAB.substring(1), sigAB + "0", "g" + sigAB.substring(1), sigAB.replace('a', 'ａ'),
      "zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz", null
    }) {
      eq("", BackupStamp.normalizeSignature(badSig), "a malformed signature normalizes to \"\" (" + badSig + ")");
    }
    check(!BackupStamp.isWellFormedSignature(sigAB.toUpperCase(java.util.Locale.ROOT)),
        "isWellFormedSignature accepts lower-case hex only (normalizeSignature is the entry point)");

    // same signature as the live list
    check(made.sameAsNow(2, sigAB), "same fingerprint -> same as now");
    eq(TrackerBackup.BACKUP_STATE_SAME, made.stateKey(2, sigAB), "state key same");
    check(made.sameAsNow(2, TrackerBackup.backupSignature(Arrays.asList("com.a.one", "com.b.two"))),
        "a reordered list still hashes to the same fingerprint -> same as now");
    // the v0.1.7 fix: same count, swapped package -> changed
    check(!made.sameAsNow(2, sigSwap), "same count but a swapped package -> changed (v0.1.6 count rule missed this)");
    eq(TrackerBackup.BACKUP_STATE_CHANGED, made.stateKey(2, sigSwap), "state key changed on a same-count swap");
    check(!made.sameAsNow(2, TrackerBackup.backupSignature(Arrays.asList("com.a.one", "com.b.two", "com.c.three"))),
        "one app added -> changed");
    check(!made.sameAsNow(1, TrackerBackup.backupSignature(Collections.singletonList("com.a.one"))),
        "one app removed -> changed");
    check(!made.sameAsNow(2, ""), "a missing current fingerprint never matches a signature stamp");
    check(!made.sameAsNow(2, "not-a-digest"), "a malformed current fingerprint never matches a signature stamp");
    eq(TrackerBackup.BACKUP_STATE_CHANGED, made.stateKey(0, ""), "missing current fingerprint -> changed");
    // an empty backup vs an empty list: the empty-list digest matches
    BackupStamp emptyMade = BackupStamp.of(10L, Collections.<String>emptyList());
    check(emptyMade.sameAsNow(0, TrackerBackup.backupSignature(Collections.<String>emptyList())),
        "an empty backup matches an empty tracked list (same as v0.1.6 0 = 0)");
    check(!emptyMade.sameAsNow(0, sigAB), "an empty backup vs a non-empty list -> changed");
    // legacy stamps (v0.1.5/v0.1.6, no fingerprint): count rule only
    BackupStamp legacy = new BackupStamp(1_800_000_000_000L, 5, "");
    check(!legacy.hasSignature() && legacy.whenMs > 0, "a v0.1.5/v0.1.6 stamp has a time and count but no signature");
    check(legacy.sameAsNow(5, sigAB), "legacy stamp: 5 -> 5 apps is same (v0.1.6 count rule)");
    check(legacy.sameAsNow(5, sigSwap), "legacy stamp: count equal is same even when the list was swapped (documented limit)");
    check(!legacy.sameAsNow(6, sigAB) && !legacy.sameAsNow(4, sigAB), "legacy stamp: added/removed app -> changed");
    eq(TrackerBackup.BACKUP_STATE_SAME, legacy.stateKey(5, "whatever"), "legacy state key same");
    eq(TrackerBackup.BACKUP_STATE_CHANGED, legacy.stateKey(6, sigAB), "legacy state key changed");
    BackupStamp legacyEmpty = new BackupStamp(1L, 0, "");
    check(legacyEmpty.sameAsNow(0, ""), "legacy empty stamp vs empty list -> same");
    check(!legacyEmpty.sameAsNow(1, sigAB), "legacy empty stamp vs one app -> changed");
    // a corrupted stored signature falls back to the legacy count rule (never a bogus signature match)
    BackupStamp corrupted = new BackupStamp(1L, 3, "zzzz");
    check(!corrupted.hasSignature(), "a corrupted stored signature normalizes to \"\" (legacy fallback)");
    check(corrupted.sameAsNow(3, sigAB) && !corrupted.sameAsNow(4, sigAB),
        "corrupted signature falls back to the count rule honestly");

    // --- 3. MainActivity wiring ---
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("private static final String P_BACKUP_LAST_SIG = \"backup_last_sig\";")
            && main.contains("private BackupStamp lastBackup = BackupStamp.none();"),
        "the last-backup stamp is a BackupStamp with a backup_last_sig pref key");
    String backupSection = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    check(backupSection.contains("if (lastBackup.whenMs > 0) {")
            && backupSection.contains("lastBackup.stateKey(")
            && backupSection.contains("TrackerBackup.exportedCount(tracked), TrackerBackup.backupSignature(tracked)));")
            && backupSection.contains("CheckStamp.dateClock(lastBackup.whenMs),")
            && backupSection.contains("lastBackup.count,")
            && backupSection.indexOf("lastBackup.stateKey(") < backupSection.indexOf("backupState));")
            && backupSection.indexOf("if (lastBackup.whenMs > 0) {")
                < backupSection.indexOf("Views.caption(card, Lang.t(\"backup_caption\"));"),
        "the caption compares the stored stamp (count + fingerprint) with the live tracked list on every render");
    String copy = methodBody(main, "private void copyTrackerBackup()");
    check(copy.indexOf("if (!copyText(TrackerBackup.exportJson(tracked), Lang.t(\"backup_copied\"))) return;") > 0
            && copy.contains("lastBackup = BackupStamp.of(System.currentTimeMillis(), tracked);")
            && copy.contains("saveLastBackup(this, lastBackup);")
            && copy.indexOf("saveLastBackup(this, lastBackup);") < copy.indexOf("render();"),
        "a successful clipboard copy stores the stamp (time + count + fingerprint) and re-renders");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    int sigAt = result.indexOf("final String signature = TrackerBackup.backupSignature(tracked);");
    int flushAt = result.indexOf("out.flush();");
    int saveAt = result.indexOf("saveLastBackup(app, new BackupStamp(System.currentTimeMillis(), exported, signature));");
    int postAt = result.indexOf("postBackupExportResult(saved);");
    int backupExportStart = result.indexOf("if (requestCode == REQ_BACKUP_EXPORT) {");
    int exportSubmit = result.indexOf("worker.submit(", backupExportStart);
    check(backupExportStart > 0 && sigAt > backupExportStart && sigAt < exportSubmit
            && flushAt > 0 && saveAt > flushAt && saveAt < postAt,
        "file export captures the fingerprint on the UI thread and saves the stamp after the write, before delivering the result");
    String load = methodBody(main, "private void loadLastBackup()");
    check(load.contains("lastBackup =")
            && load.contains("new BackupStamp(")
            && load.contains("SafePrefs.number(p, P_BACKUP_LAST_MS, 0L),")
            && load.contains("SafePrefs.integer(p, P_BACKUP_LAST_COUNT, 0),")
            && load.contains("SafePrefs.text(p, P_BACKUP_LAST_SIG, \"\"));")
            && load.contains("lastBackup = BackupStamp.none();"),
        "loadLastBackup rebuilds the BackupStamp from the three 'ui' prefs through SafePrefs");
    String save = methodBody(main, "private static void saveLastBackup(Context ctx, BackupStamp stamp)");
    check(save.contains("if (ctx == null || stamp == null) return;")
            && save.contains(".putLong(P_BACKUP_LAST_MS, stamp.whenMs)")
            && save.contains(".putInt(P_BACKUP_LAST_COUNT, stamp.count)")
            && save.contains(".putString(P_BACKUP_LAST_SIG, stamp.signature)")
            && save.contains(".apply();"),
        "saveLastBackup persists the normalized stamp fields under one editor.apply()");
    check(!main.contains("P_BACKUP_LAST_STATE"), "the change hint itself is still never persisted as a state flag");
    // the v0.1.6 caption strings are unchanged (same keys, same 3 placeholders)
    for (String code : Lang.CODES) {
      String sameCap = Lang.format(code, "backup_last_caption", "12-26 15:40", 123, Lang.t(code, TrackerBackup.BACKUP_STATE_SAME));
      String chgCap = Lang.format(code, "backup_last_caption", "12-26 15:40", 123, Lang.t(code, TrackerBackup.BACKUP_STATE_CHANGED));
      check(sameCap.length() <= 80 && chgCap.length() <= 80 && sameCap.endsWith(Lang.t(code, TrackerBackup.BACKUP_STATE_SAME))
              && chgCap.endsWith(Lang.t(code, TrackerBackup.BACKUP_STATE_CHANGED)),
          code + " last-backup caption still fits 360 dp and ends with the change hint (same wording)");
    }
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest bumped to versionCode 23 / versionName 0.1.13");
  }

  /**
   * v0.1.8 audit: BackupStamp MAX_AT_MS upper bound (a corrupted backup_last_ms pref can no
   * longer render an absurd far-future date), the stateEpoch self-heal chain re-checked in
   * MainActivity / PhantomGuard, AttentionBreakdown + QuickAction + BackupStamp 360 dp budgets
   * at 3-digit counts, and the TalkBack-selected filter / sort chips (Views.chipState reusing
   * icon_selected_suffix — no new strings).
   */
  private static void v018Audit() throws Exception {
    // --- 1. BackupStamp: MAX_AT_MS time upper bound ---
    eq(4_102_444_800_000L, BackupStamp.MAX_AT_MS, "MAX_AT_MS is 2100-01-01T00:00:00Z in epoch ms");
    eq("01-01 00:00", CheckStamp.dateClock(BackupStamp.MAX_AT_MS, java.util.TimeZone.getTimeZone("UTC")),
        "MAX_AT_MS renders as 01-01 00:00 UTC (2100-01-01)");
    eq("01-01 09:00", CheckStamp.dateClock(BackupStamp.MAX_AT_MS, java.util.TimeZone.getTimeZone("Asia/Seoul")),
        "MAX_AT_MS in KST is 01-01 09:00 (2100-01-01)");
    check(BackupStamp.MAX_AT_MS > System.currentTimeMillis(), "MAX_AT_MS is far in the future for real clocks");
    String sigOne = TrackerBackup.backupSignature(Collections.singletonList("com.a.one"));
    BackupStamp huge = new BackupStamp(Long.MAX_VALUE, 2, sigOne);
    check(huge.whenMs == BackupStamp.MAX_AT_MS && huge.present() && huge.hasSignature(),
        "Long.MAX_VALUE backup_last_ms clamps to MAX_AT_MS (never an absurd year)");
    eq(BackupStamp.MAX_AT_MS, new BackupStamp(BackupStamp.MAX_AT_MS + 1L, 0, "").whenMs, "one ms above the bound clamps");
    eq(BackupStamp.MAX_AT_MS, new BackupStamp(BackupStamp.MAX_AT_MS, 0, "").whenMs, "exactly MAX_AT_MS stays");
    eq(0L, new BackupStamp(Long.MIN_VALUE, 0, "").whenMs, "Long.MIN_VALUE clamps to 0");
    eq(0L, new BackupStamp(-1L, 0, "").whenMs, "a negative time clamps to 0");
    eq(BackupStamp.MAX_AT_MS, BackupStamp.of(Long.MAX_VALUE, Collections.singletonList("com.a.one")).whenMs,
        "BackupStamp.of clamps through the same constructor");
    long tStart = System.currentTimeMillis();
    BackupStamp now = BackupStamp.of(tStart, Collections.singletonList("com.a.one"));
    check(now.whenMs == tStart && now.present(), "a real timestamp below the bound is preserved exactly");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String load = methodBody(main, "private void loadLastBackup()");
    check(load.contains("new BackupStamp(\n              SafePrefs.number(p, P_BACKUP_LAST_MS, 0L),"),
        "loadLastBackup feeds the pref through the BackupStamp constructor (the clamp point)");
    String stamp = read("src/dev/warage/padguard/BackupStamp.java");
    check(stamp.contains("public static final long MAX_AT_MS = 4_102_444_800_000L;")
            && stamp.contains("this.whenMs = Math.min(MAX_AT_MS, Math.max(0L, whenMs));"),
        "BackupStamp clamps whenMs into [0, MAX_AT_MS]");
    for (String code : Lang.CODES) {
      String cap = Lang.format(code, "backup_last_caption",
          CheckStamp.dateClock(huge.whenMs), huge.count, Lang.t(code, TrackerBackup.BACKUP_STATE_SAME));
      check(cap.length() <= 80 && cap.indexOf('\n') < 0,
          code + " a clamped MAX_AT_MS backup caption still fits 360 dp (" + cap.length() + "): " + cap);
    }

    // --- 2. stateEpoch self-heal re-check (MainActivity <-> PhantomGuard) ---
    check(count(main, "PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())") == 6,
        "six stale checks guard the Guard screen: focus gain, tab select, finishToggle, finishSyncToggle, refreshGuard, refreshGuardQuiet");
    String onFocus = methodBody(main, "public void onWindowFocusChanged(boolean hasFocus)");
    check(onFocus.contains("if (Tabs.GUARD.equals(tab)\n        && !guardBusy\n        && !guardLoading\n        && PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {")
            && onFocus.contains("refreshGuardQuiet();"),
        "onWindowFocusChanged quietly re-reads only on the Guard tab and only when the shown epoch is stale");
    String selectTab = methodBody(main, "private void selectTab(String id)");
    check(selectTab.contains("if (guardState == null) {\n        refreshGuard();\n      } else if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {")
            && selectTab.contains("refreshGuardQuiet();"),
        "selectTab re-reads quietly when the tile changed the state while another tab was showing");
    String finishToggle = methodBody(main, "private void finishToggle(");
    String finishSync = methodBody(main, "private void finishSyncToggle(");
    check(!finishToggle.contains("after != null && PhantomProcess.stateStale")
            && !finishSync.contains("after != null && PhantomProcess.stateStale")
            && finishToggle.contains("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {\n      refreshGuardQuiet();")
            && finishSync.contains("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {\n      refreshGuardQuiet();"),
        "finishToggle / finishSyncToggle self-heal even when the post-write re-read came back empty");
    String refreshGuard = methodBody(main, "private void refreshGuard(final boolean explicit)");
    String quiet = methodBody(main, "private void refreshGuardQuiet()");
    check(refreshGuard.indexOf("final long epochAtRead = PhantomProcess.stateEpoch();") > 0
            && refreshGuard.indexOf("final long epochAtRead = PhantomProcess.stateEpoch();") < refreshGuard.indexOf("PhantomGuard.readState(")
            && refreshGuard.contains("guardStateEpoch = epochAtRead;")
            && quiet.indexOf("final long epochAtRead = PhantomProcess.stateEpoch();") > 0
            && quiet.indexOf("final long epochAtRead = PhantomProcess.stateEpoch();") < quiet.indexOf("PhantomGuard.readState(")
            && quiet.contains("guardStateEpoch = epochAtRead;"),
        "both read paths capture the epoch before readState and store it with the verdict");
    check(main.contains("private long guardStateEpoch = -1L;") && quiet.contains("guardQuietRunning = false;"),
        "a recreated screen starts at epoch -1 and refreshGuardQuiet releases its flight flag before self-healing");
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    check(count(methodBody(guard, "static ToggleResult toggle(Context c, boolean lift)"), "PhantomProcess.bumpStateEpoch();") == 4
            && count(methodBody(guard, "static ToggleResult setSyncDisabled(Context c, boolean persist)"), "PhantomProcess.bumpStateEpoch();") == 1
            && methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)").contains("if (put) PhantomProcess.bumpStateEpoch();")
            && !methodBody(guard, "static PhantomProcess.State readState(Context c, boolean probeDeviceConfig)").contains("bumpStateEpoch"),
        "epoch bumps: su toggle 4, sync 1, ADB-direct putInt 1, read-only probes 0");
    long epochBefore = PhantomProcess.stateEpoch();
    PhantomProcess.bumpStateEpoch();
    long epochAfter = PhantomProcess.stateEpoch();
    check(epochAfter == epochBefore + 1L && PhantomProcess.stateStale(epochBefore, epochAfter)
            && !PhantomProcess.stateStale(epochAfter, epochAfter)
            && PhantomProcess.stateStale(-1L, epochAfter),
        "stateEpoch increments by one per write; stateStale is true only for a different epoch (a restored -1 is always stale)");

    // --- 3. AttentionBreakdown / QuickAction / BackupStamp 360 dp re-check at 3-digit counts ---
    TrackerApps.AttentionBreakdown bd = new TrackerApps.AttentionBreakdown();
    bd.add(true, TrackerApps.NOTIF_ALLOWED);
    bd.add(false, TrackerApps.NOTIF_BLOCKED);
    bd.add(false, TrackerApps.NOTIF_UNKNOWN);
    bd.add(true, TrackerApps.NOTIF_UNKNOWN);
    check(bd.installed == 4 && bd.attention == 3 && bd.batteryLimited == 2 && bd.notifBlocked == 1 && bd.notifUnknown == 2,
        "AttentionBreakdown: one app can sit in several causes; attention is the shared needsAttention count");
    check(bd.attention <= bd.installed && bd.batteryLimited <= bd.installed
            && bd.notifBlocked + bd.notifUnknown <= bd.installed
            && bd.attention <= bd.batteryLimited + bd.notifBlocked + bd.notifUnknown,
        "every attention app is counted by at least one cause and no cause exceeds installed");
    eq(328f, NarrowLayout.cardContentWidthDp(360), "360 dp card content width stays 296 dp (v0.2.3 16 dp page + 16 dp card)");
    for (String code : Lang.CODES) {
      String brk = Lang.format(code, "notify_attention_breakdown", 999, 999, 999);
      check(brk.indexOf('\n') < 0 && brk.length() <= 120,
          code + " attention breakdown at 3-digit counts (999) stays one wrapped caption (" + brk.length() + "): " + brk);
      for (String k : new String[] {"quick_badge_need_perm", "quick_badge_ready_adb",
          "quick_badge_ready_root", "quick_badge_ready_both", "quick_badge_unknown"}) {
        String badge = Lang.t(code, k);
        check(badge.indexOf('\n') < 0 && badge.length() <= 40,
            code + " " + k + " stays within the 360 dp pill budget (" + badge.length() + ")");
      }
      String caption = Lang.format(code, "backup_last_caption", "01-01 09:00", 999, Lang.t(code, TrackerBackup.BACKUP_STATE_CHANGED));
      check(caption.indexOf('\n') < 0 && caption.length() <= 80,
          code + " backup caption at 3-digit count + MAX_AT_MS date stays within 360 dp (" + caption.length() + "): " + caption);
    }

    // --- 4. TalkBack chip state: the active filter / sort ends with ", 선택됨" ---
    String views = read("src/dev/warage/padguard/Views.java");
    check(views.contains("static void chipState(Button b, String desc, boolean selected)")
            && views.contains("b.setContentDescription(selected ? d + Lang.t(\"icon_selected_suffix\") : d);")
            && views.contains("b.setSelected(selected);"),
        "Views.chipState appends the existing ', 선택됨' suffix to the active chip and marks it selected");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("Views.chipState(allBtn, Lang.t(\"notify_filter_all_desc\"), !notifyOnlyAttention);")
            && trackedCard.contains("Views.chipState(attnBtn, Lang.t(\"notify_filter_attention_desc\"), notifyOnlyAttention);")
            && trackedCard.contains("Views.chipState(attnSort, Lang.t(\"notify_sort_attention_desc\"), !notifySortByName && !notifySortLowScore);")
            && trackedCard.contains("Views.chipState(nameSort, Lang.t(\"notify_sort_name_desc\"), notifySortByName);"),
        "all four filter/sort chips report their selected state through chipState");
    check(count(trackedCard, "setContentDescription(") == 0,
        "the old description-only calls are gone (chipState sets the description)");
    eq(", 선택됨", Lang.t("ko", "icon_selected_suffix"), "the selected suffix is the existing ko string (no new key)");
    for (String code : Lang.CODES) {
      String suffix = Lang.t(code, "icon_selected_suffix");
      check(suffix.startsWith(",") && suffix.length() <= 20,
          code + " selected suffix stays a short comma clause (" + suffix + ")");
      for (String k : new String[] {"notify_filter_all_desc", "notify_filter_attention_desc",
          "notify_sort_attention_desc", "notify_sort_name_desc"}) {
        String desc = Lang.t(code, k);
        String active = desc + suffix;
        check(active.startsWith(desc) && active.endsWith(suffix) && active.length() > desc.length()
                && active.length() <= 80,
            code + " active chip description is the short description plus the selected suffix (" + active.length() + "): " + active);
      }
    }
    eq(1378, Lang.keyCount(), "string table grew from 399 to 404 with the v0.1.9 ADB-mode keys");
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest bumped to versionCode 23 / versionName 0.1.13");
  }

  /**
   * v0.1.9 audit: the five ADB-mode string keys (max32 fact note, ADB-only ready notice, settings
   * check label/caption/copy), the updated toggle/verify captions and their 360 dp budgets.
   */
  private static void v019Audit() throws Exception {
    eq(1378, Lang.keyCount(), "string table holds 404 keys after v0.1.9 (399 + 5 ADB-mode keys)");
    String[] added = {"guard_note_max32", "guard_note_adb_ready", "guard_cmd_check_label",
        "guard_cmd_check_caption", "guard_cmd_copy_check"};
    for (String key : added) {
      check(Lang.hasKey(key), "v0.1.9 key exists: " + key);
      for (String code : Lang.CODES) {
        String v = Lang.raw(code, key);
        check(v != null && !v.trim().isEmpty() && !v.equals(key),
            code + " v0.1.9 key is translated: " + key);
      }
    }
    for (String code : Lang.CODES) {
      String max32 = Lang.t(code, "guard_note_max32");
      check(max32.contains("settings_enable_monitor_phantom_procs")
              && max32.contains("max_phantom_processes") && max32.contains("32") && max32.contains("0"),
          code + " max32 note names both keys, 32 and 0");
      check(max32.length() <= 160 && max32.indexOf('\n') < 0,
          code + " max32 note fits a 360 dp caption block (" + max32.length() + ")");
      String ready = Lang.t(code, "guard_note_adb_ready");
      check(ready.contains("su") && ready.contains("Athena") && ready.indexOf('\n') < 0,
          code + " ADB-only ready notice names Athena and su");
      String checkCap = Lang.t(code, "guard_cmd_check_caption");
      check(checkCap.contains("0") && checkCap.contains("1") && checkCap.contains("max_phantom_processes"),
          code + " settings check caption explains 0/1 and that max may stay 32");
      String label = Lang.t(code, "guard_cmd_copy_check");
      check(label.length() <= 40,
          code + " settings check copy label fits a full-width 360 dp button (" + label.length() + ")");
      String tip = Lang.t(code, "guard_toggle_tip");
      check(tip.contains("iDroid") && tip.contains("Termux") && tip.contains("32"),
          code + " toggle tip spells out lift=unlimited(iDroid/Termux), on=default 32");
      String verifyCap = Lang.t(code, "guard_cmd_verify_caption");
      check(verifyCap.contains("findstr") && verifyCap.contains("\"") && verifyCap.indexOf('\n') < 0,
          code + " verify caption explains the quoted pipe and Windows findstr alternative");
      check(Lang.t(code, "guard_val_max_unknown").contains("su"),
          code + " max-unknown value says su (reference only)");
    }
    check(Lang.t("ko", "guard_val_off").equals("0 · 해제 (감시 끔)")
            && Lang.t("ko", "guard_val_on").equals("1 · 제한 (감시 켬)"),
        "ko monitor values name the monitoring switch (감시 끔/켬)");
    check(Lang.t("ko", "guard_note_adb_ready").startsWith("기본 사용 준비 완료"),
        "ko ADB-only note leads with '기본 사용 준비 완료'");
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest bumped to versionCode 23 / versionName 0.1.13");
  }

  /** A stream that answers 0 bytes {@code zeros[i]} times before handing out chunk i. */
  private static final class ZeroStream extends InputStream {
    private final byte[][] chunks;
    private final int[] zeros;
    private int index;
    private int zerosLeft;
    private int pos;

    ZeroStream(int zeroRun, byte[]... chunks) {
      this(chunks, fillZeros(chunks.length, zeroRun));
    }

    ZeroStream(int[] zerosPerChunk, byte[]... chunks) {
      this(chunks, zerosPerChunk);
    }

    private ZeroStream(byte[][] chunks, int[] zeros) {
      this.chunks = chunks;
      this.zeros = zeros;
      this.zerosLeft = chunks.length > 0 ? zeros[0] : 0;
    }

    private static int[] fillZeros(int n, int v) {
      int[] a = new int[n];
      Arrays.fill(a, v);
      return a;
    }

    @Override
    public int read() {
      throw new UnsupportedOperationException();
    }

    @Override
    public int read(byte[] b, int off, int len) {
      if (index >= chunks.length) return -1;
      if (zerosLeft > 0) {
        zerosLeft--;
        return 0;
      }
      byte[] c = chunks[index];
      int n = Math.min(len, c.length - pos);
      System.arraycopy(c, pos, b, off, n);
      pos += n;
      if (pos >= c.length) {
        index++;
        pos = 0;
        zerosLeft = index < chunks.length ? zeros[index] : 0;
      }
      return n;
    }
  }

  private static String stripComments(String src) {
    return src.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
  }

  private static int countMatches(java.util.regex.Pattern p, String haystack) {
    java.util.regex.Matcher m = p.matcher(haystack);
    int n = 0;
    while (m.find()) n++;
    return n;
  }

  private static byte[] concat(byte[] a, byte[] b) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(a.length + b.length);
    out.write(a, 0, a.length);
    out.write(b, 0, b.length);
    return out.toByteArray();
  }

  private static void sourceContracts() throws IOException {
    String main = read("src/dev/warage/padguard/MainActivity.java");
    for (String needle : new String[] {
      "List<SettingsJumps.JumpSpec> plan = SettingsJumps.plan(kind, pkg);",
      "if (spec.explicitComponent())",
      "intent.setComponent(new ComponentName(spec.componentPackage, spec.componentClass))",
      "SettingsJumps.ACTION_APP_NOTIFICATION_SETTINGS.equals(spec.action)",
      "intent.putExtra(SettingsJumps.EXTRA_APP_PACKAGE, pkg)",
      "intent.putExtra(SettingsJumps.EXTRA_LEGACY_PACKAGE, pkg)",
      "intent.putExtra(SettingsJumps.EXTRA_LEGACY_UID, uid)",
      "startActivity(intent);",
      "catch (RuntimeException e)",
      "notify_jump_fallback", "notify_jump_failed",
      "AppStatus.batteryExempt(this, pkg)", "AppStatus.notificationState(this, pkg)",
      "TrackerApps.remove(tracked, pkg)", "TrackerApps.add(tracked, pkg)",
      "TrackingStore.save(this, tracked)", "TrackingStore.load(this)",
      "TrackerApps.mergeDefaults(tracked, AppCatalog.installedPackages(this))",
      "AppCatalog.matches(a, q)", "notify_footer_honest", "buildTrackedListCard(page)",
      "buildAddAppCard(page)", "buildColorOsTipsCard(page)", "notify_search_hint",
      "TrackerApps.sortedForDisplay(tracked, attention, labels, notifySortByName)",
      "notify_summary_attention_label",
      "notify_summary_ok_label", "notify_summary_attention_pill", "notify_summary_ok_pill",
      "notify_sort_caption", "notify_sort_attention", "notify_sort_name", "setNotifySort"
    }) {
      check(main.contains(needle), "MainActivity notify source has: " + needle);
    }
    int sortIdx = main.indexOf("TrackerApps.sortedForDisplay(tracked, attention, labels, notifySortByName)");
    check(main.indexOf("pillRow(", main.indexOf("private void buildTrackedListCard")) > 0
            && main.indexOf("pillRow(", main.indexOf("private void buildTrackedListCard")) < sortIdx,
        "the summary row is shown above the attention-first list");
    check(main.indexOf("AppStatus.notificationState(this, pkg)", main.indexOf("private void buildTrackedListCard")) > 0,
        "attention is decided from the live battery/notification checks");
    int planIdx = main.indexOf("List<SettingsJumps.JumpSpec> plan = SettingsJumps.plan(kind, pkg);");
    int tryIdx = main.indexOf("startActivity(intent);", planIdx);
    int catchIdx = main.indexOf("catch (RuntimeException e)", tryIdx);
    check(planIdx > 0 && tryIdx > planIdx && catchIdx > tryIdx,
        "plan -> startActivity inside try -> catch continues to the next candidate");
    check(!main.contains("REQUEST_IGNORE_BATTERY_OPTIMIZATIONS\""),
        "MainActivity never requests the permission-needing battery dialog");

    String status = read("src/dev/warage/padguard/AppStatus.java");
    check(status.contains("isIgnoringBatteryOptimizations(pkg)"), "real battery-exemption check");
    check(status.contains("checkOpNoThrow(\"android:post_notification\", uid, pkg)"),
        "notification check via post_notification app-op");
    check(status.contains("MODE_ALLOWED") && status.contains("MODE_IGNORED")
            && status.contains("MODE_ERRORED"), "all app-op modes handled");
    check(status.contains("NOTIF_UNKNOWN"), "unknown state is explicit, not guessed");
    check(!status.toLowerCase().contains("autostart(") && !status.contains("athena"),
        "ColorOS-private flags are never read in AppStatus");

    String store = read("src/dev/warage/padguard/TrackingStore.java");
    check(store.contains("p.contains(TrackerApps.KEY)"), "first run is detected by the missing key");
    check(store.contains("TrackerApps.defaultsFor(AppCatalog.installedPackages(c))"),
        "first run seeds only installed suggestions");
    check(store.contains("TrackerApps.serialize(list)"), "saves through TrackerApps.serialize");

    String catalog = read("src/dev/warage/padguard/AppCatalog.java");
    check(catalog.contains("Intent.ACTION_MAIN") && catalog.contains("Intent.CATEGORY_LAUNCHER"),
        "app list is the launchable apps (no QUERY_ALL_PACKAGES)");
    check(catalog.contains("pkg.equals(self)"), "PadGuard excludes itself from the picker");
    check(catalog.contains("Collator.getInstance()"), "labels sorted by localized collation");
    check(catalog.contains("matches(App app, String query)"), "search matcher exists");
  }

  /**
   * v0.1.13 audit: packages-level failures name the field ("packages"), duplicate entries
   * collapse in order, non-array packages values are field_type rejections, and exportedAt must be
   * a real ISO-8601 date/time (checked directly through isIsoTimestamp).
   */
  private static void v0113Audit() {
    TrackerBackup.Result emptyList = TrackerBackup.parse("{\"schema\":2,\"packages\":[]}");
    check(emptyList.reason.equals(TrackerBackup.REASON_EMPTY_LIST) && "packages".equals(emptyList.field)
            && emptyList.packages.isEmpty(),
        "an empty packages array is rejected with field packages");
    TrackerBackup.Result noValid = TrackerBackup.parse("{\"schema\":2,\"packages\":[\"not a pkg\",\"\"]}");
    check(noValid.reason.equals(TrackerBackup.REASON_NO_VALID_PACKAGES) && "packages".equals(noValid.field)
            && noValid.ignored == 2,
        "no valid packages names the packages field and counts the skipped entries");
    TrackerBackup.Result dup =
        TrackerBackup.parse("{\"schema\":2,\"packages\":[\"com.a.b\",\"com.a.b\",\"com.c.d\",\"com.a.b\"]}");
    check(dup.valid && dup.ignored == 0
            && dup.packages.equals(Arrays.asList("com.a.b", "com.c.d")),
        "duplicate package entries collapse in order and are not counted as ignored");
    for (String nonArray : new String[] {"\"com.a.b\"", "123", "true", "null", "{\"a\":1}"}) {
      TrackerBackup.Result r =
          TrackerBackup.parse("{\"schema\":2,\"packages\":" + nonArray + "}");
      check(!r.valid && TrackerBackup.REASON_FIELD_TYPE.equals(r.reason) && "packages".equals(r.field)
              && r.packages.isEmpty(),
          "non-array packages value is rejected as field_type packages: " + nonArray);
    }
    check(TrackerBackup.isIsoTimestamp("2026-12-27T10:30:00+09:00")
            && TrackerBackup.isIsoTimestamp("2026-12-27")
            && TrackerBackup.isIsoTimestamp("2024-02-29T23:59:60Z")
            && !TrackerBackup.isIsoTimestamp("hello")
            && !TrackerBackup.isIsoTimestamp("2026-99-99")
            && !TrackerBackup.isIsoTimestamp("2026-02-30")
            && !TrackerBackup.isIsoTimestamp("2025-02-29")
            && !TrackerBackup.isIsoTimestamp("2026-12-27T24:00:00Z")
            && !TrackerBackup.isIsoTimestamp("2026-12-27T10:60:00Z")
            && !TrackerBackup.isIsoTimestamp("2026-12-27T10:30:00+0900:00"),
        "isIsoTimestamp accepts real ISO-8601 dates/times and rejects junk dates");
    String manifest = readQuiet("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest is versionCode 23 / versionName 0.1.13");
  }

  /**
   * v0.1.14 audit: GuardHistory (state-change detection, bounded numeric-only history codec,
   * ADB/root guidance keys and restore commands) and the two TrackerBackup audit fixes
   * (exportedAt fractional-minute / out-of-range offset hole, strict object-array commas).
   */
  private static void v0114Audit() throws Exception {
    Lang.setActive("ko");
    PhantomProcess.State lifted = PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_NONE);
    PhantomProcess.State liftedAdb = PhantomProcess.evaluate(0, -1, PhantomProcess.SYNC_UNKNOWN);
    PhantomProcess.State restricted = PhantomProcess.evaluate(1, 32, PhantomProcess.SYNC_NONE);
    PhantomProcess.State partial = PhantomProcess.evaluate(1, 2147483647L, PhantomProcess.SYNC_NONE);
    eq(PhantomProcess.VERDICT_LIFTED, lifted.verdict, "sanitiy: lifted verdict");
    eq(PhantomProcess.VERDICT_RESTRICTED, restricted.verdict, "sanity: restricted verdict");
    eq(PhantomProcess.VERDICT_LIFTED, partial.verdict, "sanity: partial lift is still LIFTED");

    // ---- 1. entry / history codec: numbers only, newest first, bounded to 16
    GuardHistory.Entry e = GuardHistory.entry(1000L, GuardHistory.KIND_ADB, lifted, restricted);
    String enc = GuardHistory.encodeEntries(Collections.singletonList(e));
    eq("1000|1|1|2|0|1|2147483647|32|0|0", enc, "entry encoding is numbers only (at|kind|before/after verdict etc.)");
    check(!enc.contains("com.") && !enc.contains("/") && !enc.contains(" "),
        "history text carries no package, path or free text");
    List<GuardHistory.Entry> back = GuardHistory.entries(enc);
    eq(1, back.size(), "one entry round-trips");
    eq(1000L, back.get(0).atMs, "atMs round-trips");
    eq(GuardHistory.KIND_ADB, back.get(0).kind, "kind round-trips");
    eq(lifted.verdict, back.get(0).fromVerdict, "fromVerdict round-trips");
    eq(restricted.verdict, back.get(0).toVerdict, "toVerdict round-trips");
    eq(0, back.get(0).fromMonitor, "fromMonitor round-trips");
    eq(1, back.get(0).toMonitor, "toMonitor round-trips");
    eq(2147483647L, back.get(0).fromMax, "fromMax round-trips");
    eq(32L, back.get(0).toMax, "toMax round-trips");
    eq(GuardHistory.KIND_ADB, back.get(0).fromSync == back.get(0).toSync ? 1 : 0, "sync fields round-trip");
    eq(16, GuardHistory.MAX_ENTRIES, "history keeps 16 entries (within the 10-20 request)");
    String hist = "";
    for (int i = 0; i < 25; i++) {
      hist = GuardHistory.appendEntry(hist, GuardHistory.entry(1000L + i, GuardHistory.KIND_TILE, lifted, restricted));
    }
    List<GuardHistory.Entry> capped = GuardHistory.entries(hist);
    eq(GuardHistory.MAX_ENTRIES, capped.size(), "history is capped at 16 entries");
    eq(1024L, capped.get(0).atMs, "the newest entry is first");
    eq(1009L, capped.get(15).atMs, "the oldest kept entry is 16th (the oldest 9 fell off)");
    eq(GuardHistory.MAX_ENTRIES, hist.split("\n").length, "encoded history has exactly 16 lines");
    List<GuardHistory.Entry> mixed = GuardHistory.entries(
        "garbage\n\n1|2|3\n" + enc + "\n1|9|1|2|0|1|-1|-1|0|0\n1|1|5|2|0|1|-1|-1|0|0\n"
            + "1|1|1|2|7|1|-1|-1|0|0\n1|1|1|2|0|1|-2|-1|0|0\n1|1|1|2|0|1|-1|-1|0|9\n"
            + "99999999999999|1|1|2|0|1|-1|-1|0|0");
    eq(1, mixed.size(), "malformed history lines are skipped and valid ones kept");
    eq(0, GuardHistory.entries(new String(new char[9000]).replace('\0', 'x')).size(),
        "an oversized stored value is bounded and ignored");
    eq(0L, GuardHistory.entry(-5L, GuardHistory.KIND_ADB, lifted, restricted).atMs, "negative time clamps to 0");
    eq(GuardHistory.MAX_AT_MS, GuardHistory.entry(Long.MAX_VALUE, GuardHistory.KIND_ADB, lifted, restricted).atMs,
        "far-future time clamps to MAX_AT_MS");
    eq(GuardHistory.KIND_DETECTED, GuardHistory.entry(1L, 77, lifted, restricted).kind, "unknown method kind normalizes to detected");
    check(GuardHistory.entry(1L, GuardHistory.KIND_ADB, lifted, null) == null, "no after-state -> no entry");
    GuardHistory.Entry fromNone = GuardHistory.entry(1L, GuardHistory.KIND_ADB, null, restricted);
    eq(PhantomProcess.VERDICT_UNKNOWN, fromNone.fromVerdict, "null before-state -> unknown verdict");
    eq(PhantomProcess.MONITOR_UNSET, fromNone.fromMonitor, "null before-state -> unset monitor");
    eq(-1L, fromNone.fromMax, "null before-state -> unknown max");
    check(GuardHistory.entries(null).isEmpty() && GuardHistory.entries("").isEmpty() && GuardHistory.encodeEntries(null).equals(""),
        "null / empty history is safe");
    eq("", GuardHistory.appendEntry("", null), "appending no entry leaves the history unchanged");

    // ---- 2. Known snapshot
    GuardHistory.Known k = GuardHistory.knownOf(lifted, 7, 5000L, GuardHistory.KIND_ADB);
    eq("1|0|2147483647|3|0|5000|7|1", k.encode(), "Known encoding carries verdict/monitor/max/source/sync/at/boot/method");
    GuardHistory.Known kd = GuardHistory.decodeKnown(k.encode());
    check(kd != null && kd.verdict == k.verdict && kd.monitor == k.monitor && kd.max == k.max
            && kd.source == k.source && kd.sync == k.sync && kd.atMs == k.atMs && kd.boot == k.boot
            && kd.method == k.method, "Known round-trips every field");
    for (String bad : new String[] {"", "1|2", "9|0|2147483647|3|0|1|1|1", "1|0|-2|3|0|1|1|1",
        "1|0|2147483647|9|0|1|1|1", "1|0|2147483647|3|0|99999999999999|1|1", "1|0|2147483647|3|0|1|1"}) {
      check(GuardHistory.decodeKnown(bad) == null, "corrupt Known rejected: " + bad);
    }
    GuardHistory.Known bogusMethod = GuardHistory.decodeKnown("1|0|2147483647|3|0|5000|7|77");
    check(bogusMethod != null && bogusMethod.method == GuardHistory.KIND_NONE, "unknown method in Known normalizes to none");

    // ---- 3. observe: first read / same / changed + drift
    check(GuardHistory.observe(null, lifted, 7, 6000L).first, "first read ever only remembers");
    GuardHistory.Obs same = GuardHistory.observe(k, lifted, 7, 6000L);
    check(!same.first && !same.changed && same.entry == null && same.drift == null, "same state -> nothing");
    check(!GuardHistory.observe(k, lifted, 6, 6000L).changed, "a boot change alone with the same state is not drift");
    check(!GuardHistory.observe(k, null, 7, 6000L).changed, "null read -> nothing");
    GuardHistory.Obs ch = GuardHistory.observe(k, restricted, 8, 6000L);
    check(ch.changed && !ch.first && ch.entry != null && ch.drift != null, "a different state is recorded as drift");
    eq(6000L, ch.entry.atMs, "observed entry carries the detection time");
    eq(GuardHistory.KIND_DETECTED, ch.entry.kind, "observed entry is KIND_DETECTED");
    eq(1, ch.entry.fromVerdict, "entry from = known verdict");
    eq(2, ch.entry.toVerdict, "entry to = current verdict");
    eq(0, ch.entry.fromMonitor, "entry fromMonitor");
    eq(1, ch.entry.toMonitor, "entry toMonitor");
    eq(2147483647L, ch.entry.fromMax, "entry fromMax");
    eq(32L, ch.entry.toMax, "entry toMax");
    check(ch.drift.afterReboot, "boot counter 7 -> 8 marks the drift as after-reboot");
    eq(5000L, ch.drift.knownAtMs, "drift remembers when the old state was confirmed");
    eq(6000L, ch.drift.detectedAtMs, "drift remembers when it was detected");
    eq(GuardHistory.KIND_ADB, ch.drift.fromMethod, "drift keeps the method that produced the old state");
    check(ch.drift.matchesFrom(lifted) && !ch.drift.matchesFrom(restricted), "drift.matchesFrom");
    check(ch.drift.matchesFrom(PhantomProcess.evaluate(0, 2100000000L, PhantomProcess.SYNC_NONE)),
        "matchesFrom compares the max by bucket (any unlimited value matches)");
    GuardHistory.Obs noReboot = GuardHistory.observe(k, restricted, 7, 6000L);
    check(!noReboot.drift.afterReboot, "same boot counter -> not afterReboot");
    GuardHistory.Obs bootUnknown =
        GuardHistory.observe(GuardHistory.knownOf(lifted, -1, 10L, GuardHistory.KIND_ADB), restricted, 8, 20L);
    check(!bootUnknown.drift.afterReboot, "an unreadable boot counter is not guessed as a reboot");

    // ---- 4. state signature: verdict + monitor + source + max bucket
    check(GuardHistory.sameState(k, lifted), "identical state is same");
    check(!GuardHistory.sameState(k, partial), "monitor 0 -> 1 with the same max is a change");
    check(!GuardHistory.sameState(GuardHistory.knownOf(liftedAdb, 1, 1L, 0), lifted),
        "ADB-only lift (SOURCE_SETTINGS) differs from a both-source lift");
    check(GuardHistory.sameState(
            GuardHistory.knownOf(PhantomProcess.evaluate(0, 200000L, PhantomProcess.SYNC_UNKNOWN), 1, 1L, 0), lifted),
        "two unlimited max values share one bucket");
    check(!GuardHistory.sameState(
            GuardHistory.knownOf(PhantomProcess.evaluate(1, 64, PhantomProcess.SYNC_UNKNOWN), 1, 1L, 0), restricted),
        "custom max 64 differs from default 32");
    check(GuardHistory.sameState(k,
            PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_PERSISTENT)),
        "a sync-mode-only change does not make the state different");

    // ---- 5. transition / badge / reason keys
    eq(GuardHistory.TRANSITION_REVERTED, GuardHistory.transition(ch.drift), "lifted -> restricted = reverted");
    eq("drift_badge_reverted", GuardHistory.badgeKey(ch.drift), "reverted badge key");
    eq("drift_reason_reboot", GuardHistory.reasonKey(ch.drift), "after reboot reason key");
    eq("drift_reason_switched_on", GuardHistory.reasonKey(noReboot.drift), "no reboot, monitor 0 -> 1 reason key");
    GuardHistory.Obs up = GuardHistory.observe(
        GuardHistory.knownOf(restricted, 7, 5000L, GuardHistory.KIND_ADB), lifted, 7, 6000L);
    eq(GuardHistory.TRANSITION_LIFTED, GuardHistory.transition(up.drift), "restricted -> lifted = lifted");
    eq("drift_badge_lifted", GuardHistory.badgeKey(up.drift), "lifted badge key");
    eq("drift_reason_switched_off", GuardHistory.reasonKey(up.drift), "no reboot, monitor 1 -> 0 reason key");
    GuardHistory.Obs monOn = GuardHistory.observe(k, partial, 7, 6000L);
    eq(GuardHistory.TRANSITION_MONITOR_ON, GuardHistory.transition(monOn.drift), "both LIFTED, monitor 0 -> 1 = monitor on");
    eq("drift_badge_monitor_on", GuardHistory.badgeKey(monOn.drift), "monitor-on badge key");
    eq("drift_reason_switched_on", GuardHistory.reasonKey(monOn.drift), "monitor-on reason key");
    GuardHistory.Obs monOff = GuardHistory.observe(
        GuardHistory.knownOf(partial, 7, 5000L, GuardHistory.KIND_ROOT), lifted, 7, 6000L);
    eq(GuardHistory.TRANSITION_MONITOR_OFF, GuardHistory.transition(monOff.drift), "both LIFTED, monitor 1 -> 0 = monitor off");
    eq("drift_badge_monitor_off", GuardHistory.badgeKey(monOff.drift), "monitor-off badge key");
    eq("drift_reason_switched_off", GuardHistory.reasonKey(monOff.drift), "monitor-off reason key");
    GuardHistory.Obs fromUnknown = GuardHistory.observe(
        GuardHistory.knownOf(PhantomProcess.evaluate(-1, -1), 1, 10L, 0), restricted, 1, 20L);
    eq(GuardHistory.TRANSITION_OTHER, GuardHistory.transition(fromUnknown.drift), "UNKNOWN -> restricted = other");
    eq("drift_badge_changed", GuardHistory.badgeKey(fromUnknown.drift), "other badge key");
    eq("drift_reason_other", GuardHistory.reasonKey(fromUnknown.drift), "other reason key");
    eq(0, GuardHistory.reapplyLift(fromUnknown.drift), "UNKNOWN before-state has nothing to re-apply");
    eq("", GuardHistory.reapplyCommand(fromUnknown.drift, true), "no command when there is nothing to restore");

    // ---- 6. mode-accurate notes and restore commands
    GuardHistory.Obs adbDrift = GuardHistory.observe(
        GuardHistory.knownOf(liftedAdb, 5, 1000L, GuardHistory.KIND_ADB), restricted, 6, 2000L);
    eq("drift_note_adb", GuardHistory.noteKey(adbDrift.drift, true, false), "ADB-only mode note");
    eq("drift_note_root", GuardHistory.noteKey(adbDrift.drift, false, true), "root mode note");
    eq("drift_note_both", GuardHistory.noteKey(adbDrift.drift, true, true), "both-available note");
    eq("drift_note_none", GuardHistory.noteKey(adbDrift.drift, false, false), "ADB-made state without any permission -> none note");
    eq(1, GuardHistory.reapplyLift(adbDrift.drift), "lifted before-state re-applies lift");
    eq("adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false",
        GuardHistory.reapplyCommand(adbDrift.drift, false), "v1.0.4 ADB-only lift re-apply is the one settings line (false)");
    eq(1, GuardHistory.reapplyCommand(adbDrift.drift, false).split("\n").length, "one-line ADB command");
    eq(2, GuardHistory.reapplyCommand(adbDrift.drift, true).split("\n").length, "root re-apply adds the device_config line");
    GuardHistory.Obs rootDrift = GuardHistory.observe(
        GuardHistory.knownOf(lifted, 5, 1000L, GuardHistory.KIND_ROOT), restricted, 6, 2000L);
    eq("drift_note_root_lost", GuardHistory.noteKey(rootDrift.drift, false, false), "root-made state with lost su -> root_lost note");
    String rootCmd = GuardHistory.reapplyCommand(rootDrift.drift, false);
    check(rootCmd.contains("adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false")
            && rootCmd.contains("adb shell device_config put activity_manager max_phantom_processes 2147483647")
            && rootCmd.split("\n").length == 2,
        "a root-made lift restores both the monitor switch and max_phantom_processes: " + rootCmd);
    check(!rootCmd.contains("|"), "the restore block has no pipe (same in CMD / PowerShell / Shell)");
    GuardHistory.Obs restrictDrift = GuardHistory.observe(
        GuardHistory.knownOf(restricted, 5, 1000L, GuardHistory.KIND_ROOT), liftedAdb, 5, 2000L);
    eq(-1, GuardHistory.reapplyLift(restrictDrift.drift), "restricted before-state re-applies restrict");
    eq("drift_note_root_lost", GuardHistory.noteKey(restrictDrift.drift, true, false),
        "ADB-only restricting a root-made state points at the two-line guidance");
    check(GuardHistory.reapplyCommand(restrictDrift.drift, false)
            .contains("adb shell device_config delete activity_manager max_phantom_processes"),
        "restricting a root-made state includes the device_config delete line");
    GuardHistory.Obs adbRestrictDrift = GuardHistory.observe(
        GuardHistory.knownOf(restricted, 5, 1000L, GuardHistory.KIND_ADB), liftedAdb, 5, 2000L);
    eq("drift_note_adb", GuardHistory.noteKey(adbRestrictDrift.drift, true, false), "ADB-only restricting an ADB-made state -> ADB note");
    eq("adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true",
        GuardHistory.reapplyCommand(adbRestrictDrift.drift, false), "v1.0.4 ADB-only restrict re-apply is the one settings line (true)");

    // ---- 7. drift codec
    GuardHistory.Drift d0 = rootDrift.drift;
    GuardHistory.Drift d1 = GuardHistory.decodeDrift(d0.encode());
    check(d1 != null && d1.knownAtMs == d0.knownAtMs && d1.detectedAtMs == d0.detectedAtMs
            && d1.afterReboot == d0.afterReboot && d1.fromVerdict == d0.fromVerdict
            && d1.toVerdict == d0.toVerdict && d1.fromMonitor == d0.fromMonitor
            && d1.toMonitor == d0.toMonitor && d1.fromSource == d0.fromSource
            && d1.toSource == d0.toSource && d1.fromSync == d0.fromSync && d1.toSync == d0.toSync
            && d1.fromMax == d0.fromMax && d1.toMax == d0.toMax && d1.fromMethod == d0.fromMethod,
        "Drift round-trips every field");
    for (String bad : new String[] {"", "1|2|3", "1000|2000|2|1|2|0|1|3|1|0|0|2147483647|32|2",
        "1000|2000|1|9|2|0|1|3|1|0|0|2147483647|32|1", d0.encode() + "|9",
        "-1|2000|1|1|2|0|1|3|1|0|0|2147483647|32|1"}) {
      check(GuardHistory.decodeDrift(bad) == null, "corrupt Drift rejected: " + bad);
    }
    GuardHistory.Entry de = GuardHistory.driftEntry(d0);
    check(de != null && de.kind == GuardHistory.KIND_DETECTED && de.atMs == d0.detectedAtMs
            && de.fromVerdict == d0.fromVerdict && de.toVerdict == d0.toVerdict,
        "driftEntry builds the KIND_DETECTED history row for a drift");
    check(GuardHistory.driftEntry(null) == null, "driftEntry(null) -> null");

    // ---- 8. labels + describeEntry in the ko table
    eq("hist_kind_adb", GuardHistory.kindLabelKey(GuardHistory.KIND_ADB), "kind label ADB");
    eq("hist_kind_root", GuardHistory.kindLabelKey(GuardHistory.KIND_ROOT), "kind label root");
    eq("hist_kind_tile", GuardHistory.kindLabelKey(GuardHistory.KIND_TILE), "kind label tile");
    eq("hist_kind_sync", GuardHistory.kindLabelKey(GuardHistory.KIND_SYNC), "kind label sync");
    eq("hist_kind_detected", GuardHistory.kindLabelKey(GuardHistory.KIND_DETECTED), "kind label detected");
    eq("hist_kind_detected", GuardHistory.kindLabelKey(0), "unknown kind label falls back to detected");
    eq("제한 해제됨 → 제한 켜짐", GuardHistory.describeEntry(e), "describeEntry: lifted -> restricted");
    eq("제한 해제됨 → 제한 해제됨 (감시 0 → 1)", GuardHistory.describeEntry(GuardHistory.entry(1L, GuardHistory.KIND_ROOT, lifted, partial)),
        "describeEntry: same verdict, monitor changed shows the switch values");
    eq("영구 고정 (persistent) → 켜짐 (기본 · none)",
        GuardHistory.describeEntry(GuardHistory.entry(1L, GuardHistory.KIND_SYNC,
            PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_PERSISTENT),
            PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_NONE))),
        "describeEntry: a sync change lists the two sync-mode labels");
    eq("", GuardHistory.describeEntry(null), "describeEntry(null) -> empty");
    for (String code : Lang.CODES) {
      for (String key : new String[] {"drift_badge_reverted", "drift_badge_lifted", "drift_badge_monitor_on",
          "drift_badge_monitor_off", "drift_badge_changed", "drift_body_changed", "drift_reason_reboot",
          "drift_reason_switched_on", "drift_reason_switched_off", "drift_reason_other", "drift_note_adb",
          "drift_note_root", "drift_note_both", "drift_note_none", "drift_note_root_lost", "drift_btn_reapply",
          "drift_btn_copy", "drift_btn_dismiss", "drift_copied", "guard_last_known", "hist_overline", "hist_title",
          "hist_summary", "hist_empty", "hist_btn_clear", "hist_clear_title", "hist_clear_body", "hist_clear_ok",
          "hist_cleared", "hist_kind_adb", "hist_kind_root", "hist_kind_tile", "hist_kind_sync",
          "hist_kind_detected", "hist_state_arrow", "hist_monitor_arrow", "hist_more", "adb_shell_label",
          "adb_shell_cmd", "adb_shell_powershell", "adb_shell_posix", "adb_shell_caption"}) {
        check(Lang.hasKey(key) && !Lang.t(code, key).equals(key), code + " translates " + key);
      }
      check(Lang.format(code, "drift_body_changed", "12-27 08:12", "A", "B").contains("12-27 08:12")
              && !Lang.format(code, "drift_body_changed", "12-27 08:12", "A", "B").contains("%1$s"),
          code + " drift_body_changed formats its three arguments");
      check(Lang.format(code, "hist_monitor_arrow", "A", "B", "0", "1").contains("0") ,
          code + " hist_monitor_arrow formats");
      check(Lang.format(code, "hist_more", 6, 16).contains("6") && Lang.format(code, "hist_more", 6, 16).contains("16"),
          code + " hist_more formats its counts");
    }

    // ---- 9. TrackerBackup audit fixes: exportedAt grammar
    check(!TrackerBackup.isIsoTimestamp("2026-12-26T04:30.5Z"), "fractional minutes without seconds are rejected");
    check(!TrackerBackup.isIsoTimestamp("2026-12-26T04:30.5"), "fractional minutes without seconds (no zone) rejected");
    check(TrackerBackup.isIsoTimestamp("2026-12-26T04:30:00.5Z") && TrackerBackup.isIsoTimestamp("2026-12-26T04:30:00.123+09:00")
            && TrackerBackup.isIsoTimestamp("2026-12-26 04:30:00.5+09:00"),
        "a fraction after seconds is still accepted");
    check(!TrackerBackup.isIsoTimestamp("2026-12-26T04:30:00+23:59") && !TrackerBackup.isIsoTimestamp("2026-12-26T04:30:00-15:00")
            && !TrackerBackup.isIsoTimestamp("2026-12-26T04:30:00+14:30") && !TrackerBackup.isIsoTimestamp("2026-12-26T04:30:00-9900"),
        "zone offsets beyond -12:00..+14:00 are rejected");
    check(TrackerBackup.isIsoTimestamp("2026-12-26T04:30:00+14:00") && TrackerBackup.isIsoTimestamp("2026-12-26T04:30:00-14:00")
            && TrackerBackup.isIsoTimestamp("2026-12-26T04:30:00+13:59") && TrackerBackup.isIsoTimestamp("2026-12-26T04:30:00-0530"),
        "real offsets up to 14:00 are still accepted");
    TrackerBackup.Result badFrac = TrackerBackup.parse(
        "{\"schema\":2,\"exportedAt\":\"2026-12-26T04:30.5Z\",\"packages\":[\"com.a.b\"]}");
    check(badFrac.valid && badFrac.exportedAt.isEmpty() && badFrac.packages.equals(Collections.singletonList("com.a.b")),
        "a malformed exportedAt is dropped while the packages still restore");
    check(!TrackerBackup.exportJson(Collections.singletonList("com.a.b"), "2026-12-26T04:30.5Z").contains("exportedAt"),
        "export omits the fractional-minute value");
    check(!TrackerBackup.exportJson(Collections.singletonList("com.a.b"), "2026-12-26T04:30:00+23:59").contains("exportedAt"),
        "export omits the out-of-range offset value");

    // ---- 10. TrackerBackup audit fixes: strict object backup needs real JSON commas
    for (String bad : new String[] {
        "{\"packages\":[\"com.a.b\" \"com.c.d\"]}",
        "{\"packages\":[,\"com.a.b\"]}",
        "{\"packages\":[\"com.a.b\",]}",
        "{\"packages\":[\"com.a.b\",,\"com.c.d\"]}",
        "{\"packages\":[\"com.a.b\" 123]}"}) {
      TrackerBackup.Result br = TrackerBackup.parse(bad);
      check(!br.valid && TrackerBackup.REASON_BAD_JSON.equals(br.reason),
          "invalid strict packages array is bad_json: " + bad + " -> " + br.reason);
    }
    TrackerBackup.Result goodComma = TrackerBackup.parse("{\"schema\":2,\"packages\":[\"com.a.b\",\"com.c.d\"]}");
    check(goodComma.valid && goodComma.packages.size() == 2, "well-formed object array still restores");
    TrackerBackup.Result legacyArr = TrackerBackup.parse("[\"com.a.b\" \"com.c.d\"]");
    check(legacyArr.valid && legacyArr.packages.size() == 2, "a bare JSON string array paste keeps the tolerant rule");
    TrackerBackup.Result legacyNum = TrackerBackup.parse("[\"com.a.b\", 123]");
    check(legacyNum.valid && legacyNum.packages.equals(Collections.singletonList("com.a.b")) && legacyNum.ignored == 1,
        "bare array still skips a non-string entry");
    String exported = TrackerBackup.exportJson(Arrays.asList("com.a.b", "com.c.d"), "2026-12-27T10:00:00+09:00");
    TrackerBackup.Result rt = TrackerBackup.parse(exported);
    check(rt.valid && rt.packages.equals(Arrays.asList("com.a.b", "com.c.d"))
            && rt.exportedAt.equals("2026-12-27T10:00:00+09:00"), "normal export/parse round trip unchanged");
  }

  /**
   * v0.1.15 audit: strict JSON object member grammar for the official backup format (missing /
   * trailing comma, missing colon) while keeping the documented tolerance for bytes after the
   * closed object and for duplicate keys; plus a nested-value too_deep check on any member.
   */
  private static void v0115Audit() throws Exception {
    Lang.setActive("ko");
    for (String bad : new String[] {
        "{\"schema\":2 \"packages\":[\"com.a.b\"]}",
        "{\"packages\":[\"com.a.b\"] \"schema\":9}",
        "{\"schema\":2,\"packages\":[\"com.a.b\"],}",
        "{\"schema\":2,\"packages\":[\"com.a.b\"], ,\"note\":\"x\"}",
        "{,}",
        "{\"packages\" [\"com.a.b\"]}",
        "{\"packages\":[\"com.a.b\"],\"schema\":2 ,}",
        "{schema:2,\"packages\":[\"com.a.b\"]}"}) {
      TrackerBackup.Result r = TrackerBackup.parse(bad);
      check(!r.valid && TrackerBackup.REASON_BAD_JSON.equals(r.reason),
          "strict object grammar rejects: " + bad + " -> " + r.reason);
    }
    TrackerBackup.Result pretty = TrackerBackup.parse(
        "{\n  \"app\": \"PadGuard\",\n  \"type\": \"tracked_apps\",\n  \"schema\": 2,\n  \"note\": \"a, b: {c}\",\n  \"meta\": {\"nested\": [1, 2, {\"x\": \"}\"}]},\n  \"packages\": [\n    \"com.a.b\",\n    \"com.c.d\"\n  ]\n}\n");
    check(pretty.valid && pretty.packages.equals(Arrays.asList("com.a.b", "com.c.d")) && pretty.ignored == 0,
        "pretty-printed object with unknown nested fields and commas inside strings still restores");
    TrackerBackup.Result bomInside = TrackerBackup.parse("{\uFEFF\"schema\":2,\uFEFF\"packages\":[\"com.a.b\"]}");
    check(bomInside.valid && bomInside.packages.equals(Collections.singletonList("com.a.b")),
        "a stray BOM between members is still JSON whitespace");
    TrackerBackup.Result trailing = TrackerBackup.parse("{\"packages\":[\"com.a.b\"]} trailing");
    check(trailing.valid && trailing.packages.equals(Collections.singletonList("com.a.b")),
        "bytes after the closed top-level object stay tolerated (existing rule)");
    TrackerBackup.Result dup = TrackerBackup.parse(
        "{\"schema\":2,\"packages\":[\"com.a.one\"],\"packages\":[\"com.b.two\"]}");
    check(dup.valid && dup.packages.equals(Collections.singletonList("com.a.one")),
        "duplicate top-level keys are still allowed (first wins)");
    StringBuilder deep = new StringBuilder("{\"meta\":");
    for (int i = 0; i < TrackerBackup.MAX_JSON_DEPTH + 5; i++) deep.append('[');
    for (int i = 0; i < TrackerBackup.MAX_JSON_DEPTH + 5; i++) deep.append(']');
    deep.append(",\"packages\":[\"com.a.b\"]}");
    TrackerBackup.Result deepRes = TrackerBackup.parse(deep.toString());
    check(!deepRes.valid && TrackerBackup.REASON_TOO_DEEP.equals(deepRes.reason),
        "a nested unknown member deeper than MAX_JSON_DEPTH is refused as too_deep");
    TrackerBackup.Result exported = TrackerBackup.parse(
        TrackerBackup.exportJson(Collections.singletonList("com.a.b"), "2026-12-27T18:00:00+09:00"));
    check(exported.valid && exported.exportedAt.equals("2026-12-27T18:00:00+09:00") && exported.packages.size() == 1,
        "exportJson output still satisfies the strict object grammar");
    // GuardHistory: a huge trailing line after a full history is dropped whole, the 16 stay intact
    PhantomProcess.State l = PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_NONE);
    PhantomProcess.State rr = PhantomProcess.evaluate(1, 32, PhantomProcess.SYNC_NONE);
    String hist = "";
    for (int i = 0; i < GuardHistory.MAX_ENTRIES; i++) {
      hist = GuardHistory.appendEntry(hist, GuardHistory.entry(5000L + i, GuardHistory.KIND_ADB, l, rr));
    }
    StringBuilder junk = new StringBuilder("1|1|1|2|0|1|2147483647|32|0|");
    for (int i = 0; i < GuardHistory.MAX_ENCODED_CHARS + 100; i++) junk.append('0');
    List<GuardHistory.Entry> kept = GuardHistory.entries(hist + "\n" + junk);
    eq(GuardHistory.MAX_ENTRIES, kept.size(), "a full history followed by an oversized line keeps all 16 real entries");
    eq(5015L, kept.get(0).atMs, "newest real entry still first after the boundary fix");
  }


  /**
   * v0.2.0 audit: the official object backup grammar only accepts real JSON values — a bare
   * non-JSON token (hello, True, NaN, 12abc) or a Java-float number (01, -01, 1., -.5, 1e) is
   * bad_json, while true / false / null and strict JSON numbers in extra fields stay valid.
   */
  private static void v0116Audit() throws Exception {
    String base = "\"packages\":[\"com.a.b\"]";
    for (String bad : new String[] {"hello", "True", "FALSE", "NaN", "Infinity", "01", "-01", "00", "1.",
        "-.5", ".5", "1.e2", "1e", "1e+", "12abc", "0x10", "--1", "-"}) {
      TrackerBackup.Result r = TrackerBackup.parse("{\"schema\":2,\"extra\":" + bad + "," + base + "}");
      check(!r.valid && TrackerBackup.REASON_BAD_JSON.equals(r.reason),
          "official backup rejects the non-JSON scalar " + bad + " (got " + r.reason + ")");
      TrackerBackup.Result r2 = TrackerBackup.parse("{\"schema\":" + bad + "," + base + "}");
      check(!r2.valid && TrackerBackup.REASON_BAD_JSON.equals(r2.reason),
          "schema " + bad + " is rejected as bad_json (got " + r2.reason + ")");
    }
    for (String ok : new String[] {"true", "false", "null", "0", "-0", "7", "-3", "0.5", "2.5e3", "1E-2", "2147483647"}) {
      TrackerBackup.Result r = TrackerBackup.parse("{\"schema\":2,\"extra\":" + ok + "," + base + "}");
      check(r.valid && r.packages.equals(java.util.Collections.singletonList("com.a.b")),
          "valid JSON scalar in an extra field is tolerated: " + ok);
    }
    check(TrackerBackup.parse("{\"schema\":2,\"note\":\"hello\",\"exportedAt\":\"2026-12-27T10:00:00+09:00\"," + base + "}").valid,
        "quoted string / ISO exportedAt still restore");
    TrackerBackup.Result arr = TrackerBackup.parse("[\"com.a.b\", 01, hello, null]");
    check(arr.valid && arr.packages.equals(java.util.Collections.singletonList("com.a.b")),
        "a bare JSON string array paste stays tolerant (good packages still restore)");
    check(TrackerBackup.parse("{\"schema\":2," + base + "} trailing junk").valid,
        "bytes after the closed top-level object are still ignored");
    check(TrackerBackup.parse("{\"schema\":2,\"meta\":{\"a\":\"b\"}," + base + "}").valid,
        "a nested object extra field is tolerated");
    TrackerBackup.Result typed = TrackerBackup.parse("{\"schema\":2,\"packages\":[\"com.a.b\", 12]}");
    check(!typed.valid && TrackerBackup.REASON_FIELD_TYPE.equals(typed.reason) && "packages[1]".equals(typed.field),
        "a non-string packages entry inside the official object is still field_type naming packages[1]");
  }

  /**
   * v0.2.0: tracked-list filter/search zero-result summary (per-cause counts + cause sentence +
   * one-tap reset) and the backup restore diff (new / already tracked / excluded counts with up
   * to three package examples and what Replace would drop).
   */
  private static void v0117Audit() {
    Lang.setActive("ko");

    // ---- 1. filter + search zero-result summary
    List<String> all =
        Arrays.asList("com.kakao.talk", "com.google.android.gm", "com.sampleapp");
    List<String> att = Collections.singletonList("com.kakao.talk");
    java.util.Map<String, String> labels = new java.util.HashMap<>();
    labels.put("com.kakao.talk", "KakaoTalk");
    labels.put("com.google.android.gm", "Gmail");
    labels.put("com.sampleapp", "Baemin");
    TrackerApps.FilterSummary s0 = TrackerApps.summarize(all, att, false, labels, "");
    check(!s0.zero() && s0.matched() == 3 && s0.total == 3 && s0.attention == 1 && s0.afterFilter == 3,
        "summarize reports total / attention / afterFilter / matched from one snapshot");
    check(!s0.filterOn && !s0.queryOn && s0.hiddenByFilter() == 0 && s0.hiddenByQuery() == 0 && !s0.resetAvailable(),
        "no filter and no query: nothing hidden, no reset needed");
    check(s0.rows.equals(all), "unfiltered rows keep the given order");
    // filter only (점검 필요만) with nothing needing attention -> filter cause
    TrackerApps.FilterSummary s1 = TrackerApps.summarize(all, Collections.emptyList(), true, labels, "");
    check(s1.zero() && s1.filterCause() && !s1.queryCause() && s1.afterFilter == 0
            && s1.hiddenByFilter() == 3 && s1.matched() == 0 && s1.resetAvailable(),
        "needs-check filter with zero attention: filter cause, 3 hidden");
    eq(Lang.format("ko", "notify_zero_filter_cause", 3), TrackerApps.zeroCauseText(s1),
        "filter cause sentence names the total");
    eq(Lang.format("ko", "notify_zero_counts", 3, 0, 0), TrackerApps.zeroCountsText(s1),
        "counts line: total / needs check / search matches");
    // search only -> query cause
    TrackerApps.FilterSummary s2 = TrackerApps.summarize(all, att, false, labels, "zzz");
    check(s2.zero() && s2.queryCause() && !s2.filterCause() && s2.hiddenByQuery() == 3 && s2.queryOn,
        "search with no match: query cause and 3 hidden by the query");
    eq(Lang.format("ko", "notify_zero_query_cause", "zzz"), TrackerApps.zeroCauseText(s2),
        "query cause sentence quotes the search text");
    eq(Lang.format("ko", "notify_zero_counts", 3, 1, 0), TrackerApps.zeroCountsText(s2),
        "counts line while searching: attention is still counted");
    // filter + search: filter passes one row, the query hides it
    TrackerApps.FilterSummary s3 = TrackerApps.summarize(all, att, true, labels, "zzz");
    check(s3.zero() && s3.queryCause() && !s3.filterCause() && s3.afterFilter == 1
            && s3.hiddenByFilter() == 2 && s3.hiddenByQuery() == 1,
        "filter passes 1 row, the query hides it: filtered query cause");
    eq(Lang.format("ko", "notify_zero_query_cause_filtered", 1, "zzz"), TrackerApps.zeroCauseText(s3),
        "filtered query cause names the passed count and the query");
    // label search matches and breaks the zero state
    TrackerApps.FilterSummary s4 = TrackerApps.summarize(all, att, false, labels, "kakao");
    check(!s4.zero() && s4.matched() == 1 && s4.rows.get(0).equals("com.kakao.talk"),
        "searching by app label keeps the matching row");
    check(TrackerApps.zeroCauseText(s4).isEmpty(), "no cause text when rows remain");
    // a very long query is cut with an ellipsis (never printed raw)
    String longQ = rep('q', 40);
    TrackerApps.FilterSummary s5 = TrackerApps.summarize(all, att, false, labels, longQ);
    String cause = TrackerApps.zeroCauseText(s5);
    check(cause.contains("…") && !cause.contains(longQ), "a long search text is cut with an ellipsis");
    eq(TrackerApps.ZERO_QUERY_CHARS, 24, "zero query bound is 24 chars");
    // zero without filter or query (empty list) -> fallback cause, no reset
    TrackerApps.FilterSummary s6 = TrackerApps.summarize(Collections.emptyList(), att, false, labels, "");
    check(s6.zero() && !s6.filterCause() && !s6.queryCause() && !s6.resetAvailable(),
        "empty list with no filter/query: no reset to offer");
    eq(Lang.t("notify_zero_cause_other"), TrackerApps.zeroCauseText(s6), "fallback cause sentence");
    check(TrackerApps.zeroCauseText(null).isEmpty() && TrackerApps.zeroCountsText(null).isEmpty(),
        "summarize helpers are null-safe");
    // summarize agrees with the filter functions the list draws with (no drift)
    for (boolean only : new boolean[] {false, true}) {
      for (String q : new String[] {"", "kakao", "zzz", "app"}) {
        List<String> expect = TrackerApps.filterQuery(TrackerApps.filterAttention(all, att, only), labels, q);
        TrackerApps.FilterSummary got = TrackerApps.summarize(all, att, only, labels, q);
        check(got.rows.equals(expect), "summarize rows == filterAttention+filterQuery for only=" + only + " q=" + q);
      }
    }
    // blank query is not a query
    TrackerApps.FilterSummary blank = TrackerApps.summarize(all, att, false, labels, "   ");
    check(!blank.queryOn && blank.matched() == 3, "a blank query does not switch on the query state");
    for (String code : Lang.CODES) {
      for (String k : new String[] {"notify_zero_counts", "notify_zero_filter_cause", "notify_zero_query_cause",
          "notify_zero_query_cause_filtered", "notify_zero_cause_other", "notify_zero_reset_btn",
          "notify_zero_reset_desc"}) {
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k), code + " translates " + k);
      }
      String counts = Lang.format(code, "notify_zero_counts", 3, 1, 0);
      check(counts.contains("3") && counts.contains("1") && counts.contains("0"), code + " counts keeps all three numbers");
    }

    // ---- 2. restore diff: new / already tracked / excluded + examples + replace drops
    List<String> current = Arrays.asList("com.kakao.talk", "com.sampleapp", "com.gone.app");
    String backup = "{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"schema\":2,\"packages\":"
        + "[\"com.kakao.talk\",\"com.sampleapp\",\"com.new.one\",\"com.new.two\",\"bad entry\"]}";
    TrackerBackup.Result r = TrackerBackup.parse(backup);
    check(r.valid && r.packages.size() == 4 && r.ignored == 1, "fixture backup parses with one skipped entry");
    TrackerBackup.Diff d = TrackerBackup.diff(current, r);
    eq(Arrays.asList("com.new.one", "com.new.two"), d.added, "added: restored packages not tracked yet");
    eq(Arrays.asList("com.kakao.talk", "com.sampleapp"), d.existing, "existing: restored packages already tracked");
    eq(Collections.singletonList("com.gone.app"), d.removedOnReplace, "replace drops the current-only package");
    eq(1, d.ignored, "ignored: excluded / invalid entries from the parse");
    eq(4, d.restoredTotal, "restoredTotal = added + existing");
    check(!d.mergeChangesNothing(), "merge changes the list");
    // the numbers match what merge actually writes
    List<String> merged = TrackerBackup.merge(current, r.packages);
    eq(current.size() + d.added.size(), merged.size(), "merge adds exactly the added count");
    eq(merged, TrackerBackup.merge(current, d.added), "merge(current, packages) == merge(current, added)");
    eq(Arrays.asList("com.new.one", "com.new.two"), TrackerBackup.merge(null, d.added),
        "replace result == the added set alone");
    // everything already tracked -> merge changes nothing, replace drops nothing
    TrackerBackup.Result same = TrackerBackup.parse(TrackerBackup.exportJson(current));
    TrackerBackup.Diff d2 = TrackerBackup.diff(current, same);
    check(d2.added.isEmpty() && d2.existing.size() == current.size() && d2.removedOnReplace.isEmpty()
            && d2.ignored == 0 && d2.mergeChangesNothing(), "same backup: nothing new, nothing dropped, nothing invalid");
    // null and invalid entries never enter the diff
    TrackerBackup.Diff dn = TrackerBackup.diff(null, null);
    check(dn.added.isEmpty() && dn.existing.isEmpty() && dn.removedOnReplace.isEmpty()
            && dn.restoredTotal == 0 && dn.ignored == 0 && dn.mergeChangesNothing(), "diff is null-safe");
    TrackerBackup.Diff dirty = TrackerBackup.diff(Arrays.asList("bad pkg", "com.kakao.talk", "com.kakao.talk"),
        TrackerBackup.parse("[\"com.kakao.talk\"]"));
    check(dirty.added.isEmpty() && dirty.existing.equals(Collections.singletonList("com.kakao.talk"))
            && dirty.removedOnReplace.isEmpty(), "invalid / duplicate current entries are ignored by the diff");

    // examples: up to 3 names, each cut to 28 chars, then " 외 N개"
    eq(3, TrackerBackup.DIFF_EXAMPLES, "at most three example package names");
    eq(28, TrackerBackup.DIFF_NAME_CHARS, "each example name is cut at 28 chars");
    List<String> names = Arrays.asList("com.one.app", "com.two.app", "com.three.app", "com.four.app", "com.five.app");
    eq("com.one.app, com.two.app, com.three.app " + Lang.format("ko", "backup_diff_more", 2),
        TrackerBackup.examples(names, 3), "three names plus the more-count");
    eq("com.one.app", TrackerBackup.examples(Collections.singletonList("com.one.app"), 3), "one name has no more-count");
    eq("", TrackerBackup.examples(Collections.emptyList(), 3), "empty list -> no examples");
    eq("", TrackerBackup.examples(names, 0), "max 0 -> no examples");
    String longName = "com." + rep('a', 50) + ".app";
    String ex = TrackerBackup.examples(Collections.singletonList(longName), 3);
    check(ex.endsWith("…") && !ex.contains(longName) && ex.length() == TrackerBackup.DIFF_NAME_CHARS,
        "a long package name is cut with an ellipsis to DIFF_NAME_CHARS");

    // diffLines: added (+examples), existing (+examples), ignored, replace warning (+examples)
    List<String> lines = TrackerBackup.diffLines(d);
    eq(7, lines.size(), "diffLines: added, examples, existing, examples, ignored, replace drop, examples");
    eq(Lang.f("backup_diff_added", 2), lines.get(0), "line 1: new count");
    eq(Lang.f("backup_diff_examples", "com.new.one, com.new.two"), lines.get(1), "line 2: new examples");
    eq(Lang.f("backup_diff_existing", 2), lines.get(2), "line 3: already tracked count");
    eq(Lang.f("backup_diff_examples", "com.kakao.talk, com.sampleapp"), lines.get(3), "line 4: existing examples");
    eq(Lang.f("backup_diff_ignored", 1), lines.get(4), "line 5: excluded / invalid count");
    eq(Lang.f("backup_diff_removed_if_replace", 1), lines.get(5), "line 6: replace drop warning");
    eq(Lang.f("backup_diff_examples", "com.gone.app"), lines.get(6), "line 7: replace drop examples");
    List<String> lines2 = TrackerBackup.diffLines(d2);
    eq(4, lines2.size(), "same backup: added 0 (no examples), existing (+examples), ignored 0, no replace warning");
    eq(Lang.f("backup_diff_added", 0), lines2.get(0), "same backup line 1: new 0");
    eq(Lang.f("backup_diff_existing", current.size()), lines2.get(1), "same backup line 2: existing count");
    check(TrackerBackup.diffLines(null).isEmpty(), "diffLines is null-safe");
    for (String code : Lang.CODES) {
      for (String k : new String[] {"backup_diff_title", "backup_diff_added", "backup_diff_existing",
          "backup_diff_ignored", "backup_diff_removed_if_replace", "backup_diff_examples", "backup_diff_more"}) {
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k), code + " translates " + k);
      }
      check(Lang.format(code, "backup_diff_added", 3).contains("3")
              && Lang.format(code, "backup_diff_removed_if_replace", 2).contains("2")
              && Lang.format(code, "backup_diff_more", 4).contains("4"),
          code + " diff formats keep their numbers");
    }

    // ---- 3. MainActivity wiring: zero block + reset + restore diff
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("TrackerApps.summarize(\n                allOrdered,\n                attention,\n                notifyOnlyAttention,\n                notifyOnlyLowScore,\n                scoreMap,\n                labels,\n                \"\")")
            && trackedCard.indexOf("addZeroResultBlock(") > trackedCard.indexOf("notify_filter_empty"),
        "the filter-empty screen adds the zero-result block after the all-set callout");
    check(trackedCard.contains("Views.chipState(allBtn, Lang.t(\"notify_filter_all_desc\"), !notifyOnlyAttention)")
            && trackedCard.contains("Views.chipState(attnBtn, Lang.t(\"notify_filter_attention_desc\"), notifyOnlyAttention)"),
        "TalkBack (선택됨) chip state is kept for both filter chips");
    String pop2 = methodBody(main, "private void populateTrackedList(");
    check(pop2.contains("TrackerApps.summarize(\n            base, attention, notifyOnlyAttention, notifyOnlyLowScore, scores, labels, query);")
            && pop2.contains("if (s.zero()) {\n      addZeroResultBlock(card, s);\n      return;\n    }"),
        "a zero-row search draws the same zero-result block in place (no full re-render)");
    String zero = methodBody(main, "private void addZeroResultBlock(LinearLayout parent, TrackerApps.FilterSummary s)");
    check(zero.contains("TrackerApps.zeroCountsText(s)") && zero.contains("TrackerApps.zeroCauseText(s)")
            && zero.contains("Lang.t(\"notify_zero_reset_btn\")") && zero.contains("this::resetNotifyFilters")
            && zero.contains("reset.setContentDescription(") && zero.contains("notify_zero_reset_desc"),
        "the zero block shows counts, the cause sentence and a labelled one-tap reset button");
    String reset = methodBody(main, "private void resetNotifyFilters()");
    check(reset.contains("notifyOnlyAttention = false;") && reset.contains("notifyListQuery = \"\";")
            && reset.contains("render();"),
        "resetNotifyFilters clears both the filter and the search text and redraws");
    check(main.contains("private String notifyListQuery = \"\";")
            && main.contains("out.putString(\"notifyListQuery\", notifyListQuery);"),
        "search text still survives a recreate after the reset change");
    String dialog = methodBody(main, "private void showRestoreConfirmDialog(final TrackerBackup.Result result)");
    check(dialog.contains("TrackerBackup.Diff diff = TrackerBackup.diff(tracked, result);")
            && dialog.contains("Lang.t(\"backup_diff_title\")")
            && dialog.contains("for (String line : TrackerBackup.diffLines(diff))")
            && dialog.indexOf("TrackerBackup.diffLines(diff)") < dialog.indexOf("backup_merge_btn"),
        "the restore confirm dialog shows the diff before the merge / replace buttons");
    check(dialog.indexOf("TrackerBackup.diff(") > dialog.indexOf("backup_dialog_body"),
        "the diff sits under the existing found-apps body");
  }

  /**
   * v0.2.0 audit: the 0-row cause sentence folds a pasted line break / control character / lone
   * surrogate in the search text to one line before cutting it (TrackerApps.quoteQuery), so the
   * caption can never split into several lines or forge a second line.
   */
  private static void v0118Audit() {
    Lang.setActive("ko");
    List<String> all = Arrays.asList("com.kakao.talk", "com.google.android.gm");
    // plain query stays as before
    eq("zzz", TrackerApps.quoteQuery("zzz"), "a plain query is kept");
    eq("", TrackerApps.quoteQuery(null), "null query -> empty");
    eq("", TrackerApps.quoteQuery("   "), "blank query -> empty");
    // line breaks / tabs / U+2028 / NUL fold into one space and never survive as a break
    for (String raw : new String[] {"ab\ncd", "ab\r\ncd", "ab\tcd", "ab\u2028cd", "ab\u2029cd", "ab\u0085cd",
        "ab\u0000cd", "  ab  \n  cd  "}) {
      String q = TrackerApps.quoteQuery(raw);
      check(!q.contains("\n") && !q.contains("\r") && !q.contains("\t") && !q.contains("\u2028")
              && !q.contains("\u2029") && !q.contains("\u0000") && !q.contains("\u0085"),
          "quoteQuery folds every line break / control char: [" + raw.replace("\n", "\\n") + "] -> [" + q + "]");
    }
    eq("ab cd", TrackerApps.quoteQuery("ab\ncd"), "a newline becomes one space (no concatenation)");
    eq("ab cd", TrackerApps.quoteQuery("ab\r\n\t cd"), "runs of whitespace collapse to one space");
    // a lone surrogate (half an emoji) is dropped before the cut
    String lone = TrackerApps.quoteQuery("ab\uD83Dcd");
    check(!lone.contains("\uD83D") && lone.startsWith("ab"), "a lone high surrogate is dropped: " + lone);
    // long text still cuts with the ellipsis at ZERO_QUERY_CHARS
    String longQ = TrackerApps.quoteQuery(rep('q', 40));
    check(longQ.endsWith("…") && longQ.length() == TrackerApps.ZERO_QUERY_CHARS,
        "a long query is still cut at 24 chars with an ellipsis");
    // the real 0-row cause sentence is one line in every language, even with a newline in the query
    java.util.Map<String, String> labels = new java.util.HashMap<>();
    labels.put("com.kakao.talk", "KakaoTalk");
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      TrackerApps.FilterSummary q1 = TrackerApps.summarize(all, Collections.emptyList(), false, labels, "zz\nzz");
      String cause = TrackerApps.zeroCauseText(q1);
      check(cause.indexOf('\n') < 0 && cause.indexOf('\r') < 0 && cause.indexOf('\u2028') < 0
              && cause.contains("zz zz"),
          code + " 0-row query cause stays one line and keeps the folded query: " + cause);
      TrackerApps.FilterSummary q2 = TrackerApps.summarize(all, Collections.emptyList(), true, labels, "zz\nzz");
      String fcause = TrackerApps.zeroCauseText(q2);
      check(fcause.indexOf('\n') < 0, code + " filtered 0-row cause stays one line too");
      // a forged-looking second line in the query never appears as its own line
      TrackerApps.FilterSummary q3 = TrackerApps.summarize(all, Collections.emptyList(), false, labels, "x\n✓ OK");
      String c3 = TrackerApps.zeroCauseText(q3);
      check(c3.indexOf('\n') < 0, code + " a query cannot forge a second line: " + c3);
    }
    Lang.setActive("ko");
  }

  /**
   * v0.2.0: a search text made only of Unicode whitespace / control characters is blank (the
   * 0-row cause sentence no longer quotes an empty search, and the list is not hidden), a lone
   * surrogate stays an honest non-matching search with the fallback sentence, and the tracked-app
   * keep-alive command builder (BatteryWhitelist.keepAliveScript) emits three validated lines per app.
   */
  private static void v0119Audit() {
    Lang.setActive("ko");
    List<String> all = Arrays.asList("com.kakao.talk", "com.google.android.gm");
    java.util.Map<String, String> labels = new java.util.HashMap<>();
    labels.put("com.kakao.talk", "KakaoTalk");
    labels.put("com.google.android.gm", "Gmail");
    for (String ws : new String[] {"\u3000", "\u2028", "\u0085", "\u3000\u2028 ", "\u0000\u3000", "\u0009\u3000"}) {
      TrackerApps.FilterSummary s = TrackerApps.summarize(all, Collections.emptyList(), false, labels, ws);
      check(!s.queryOn && !s.zero() && s.matched() == 2 && s.rows.equals(all),
          "Unicode whitespace-only query is blank (no rows hidden): " + ws.length());
      check(TrackerApps.zeroCauseText(s).isEmpty(), "a blank Unicode query has no zero-cause sentence");
      check(TrackerApps.filterQuery(all, labels, ws).equals(all), "filterQuery leaves every row for a blank Unicode query");
      eq("", TrackerApps.searchQuery(ws), "searchQuery treats Unicode whitespace/control text as blank");
      TrackerApps.FilterSummary f = TrackerApps.summarize(all, Collections.singletonList("com.kakao.talk"), true, labels, ws);
      check(!f.queryOn && !f.zero() && f.afterFilter == 1 && f.matched() == 1
              && "com.kakao.talk".equals(f.rows.get(0)),
          "with the 점검 필요만 filter, a blank Unicode query leaves the filter state untouched");
    }
    // a lone surrogate is a real (non-matching) search: no empty quote, honest fallback sentence
    TrackerApps.FilterSummary lone = TrackerApps.summarize(all, Collections.emptyList(), false, labels, "\uD800");
    check(lone.queryOn && lone.zero() && lone.matched() == 0, "a lone surrogate query still matches nothing");
    String loneCause = TrackerApps.zeroCauseText(lone);
    eq(Lang.t("notify_zero_cause_other"), loneCause, "a lone surrogate query falls back instead of quoting an empty search");
    check(!loneCause.contains("''") && !loneCause.contains("‘’") && !loneCause.contains(" \"\""),
        "the fallback sentence never quotes an empty search text");
    check(TrackerApps.searchQuery("\uD800").equals("\uD800"), "a lone surrogate is not treated as blank");
    // ordinary searches keep their exact behaviour
    TrackerApps.FilterSummary zzz = TrackerApps.summarize(all, Collections.emptyList(), false, labels, "zzz");
    check(zzz.queryOn && zzz.zero() && TrackerApps.zeroCauseText(zzz).contains("zzz"), "a normal no-match query still quotes zzz");
    TrackerApps.FilterSummary none = TrackerApps.summarize(all, Collections.emptyList(), false, labels, "kakao");
    check(!none.zero() && none.matched() == 1 && "com.kakao.talk".equals(none.rows.get(0)), "a matching query still finds the row");
    eq("", TrackerApps.searchQuery(null), "searchQuery(null) is blank");
    eq("", TrackerApps.searchQuery("   "), "searchQuery plain blanks is blank");
    eq("abc", TrackerApps.searchQuery("  abc  "), "searchQuery trims a real query");

    // ---- BatteryWhitelist.keepAliveScript: 3 validated lines per unique valid package
    eq(3, BatteryWhitelist.KEEPALIVE_LINES_PER_APP, "three keep-alive lines per app");
    String script = BatteryWhitelist.keepAliveScript(
        Arrays.asList("com.kakao.talk", "bad;pkg", "com.kakao.talk", null, "com.google.android.gm", "a b"));
    String[] lines = script.split("\n");
    eq(6, lines.length, "keep-alive script = 3 lines x 2 valid unique packages (invalid / duplicate skipped)");
    eq("adb shell cmd appops set com.kakao.talk RUN_ANY_IN_BACKGROUND allow", lines[0], "app-op allow line");
    eq("adb shell am set-standby-bucket com.kakao.talk active", lines[1], "standby bucket active line");
    eq("adb shell dumpsys deviceidle whitelist +com.kakao.talk", lines[2], "Doze whitelist add line");
    eq("adb shell cmd appops set com.google.android.gm RUN_ANY_IN_BACKGROUND allow", lines[3], "second app app-op line");
    eq("adb shell am set-standby-bucket com.google.android.gm active", lines[4], "second app bucket line");
    eq("adb shell dumpsys deviceidle whitelist +com.google.android.gm", lines[5], "second app whitelist line");
    for (String line : lines) {
      check(line.startsWith("adb shell ") && !line.contains(";") && !line.contains("|") && !line.contains("&") && !line.contains("`")
              && !line.contains("$") && !line.contains("(") && !line.contains(">"),
          "keep-alive line carries no shell metacharacter: " + line);
    }
    eq("", BatteryWhitelist.keepAliveScript(null), "null list -> empty script");
    eq("", BatteryWhitelist.keepAliveScript(Collections.emptyList()), "empty list -> empty script");
    eq("", BatteryWhitelist.keepAliveScript(Arrays.asList("bad;pkg", "a b", "", "com.kakao.talk&x")),
        "only invalid packages -> empty script");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String sec = methodBody(main, "private void buildKeepAliveSection(LinearLayout card)")
        + methodBody(main, "private List<String> trackedInstalledPackages()");
    check(sec.contains("BatteryWhitelist.keepAliveScript(valid)") && sec.contains("BatteryWhitelist.validPackages(installed)")
            && sec.contains("AppCatalog.isInstalled(this, pkg)") && sec.contains("Lang.t(\"notify_keepalive_title\")") && sec.contains("Views.output(card, script)")
            && sec.contains("notify_keepalive_copy") && sec.contains("notify_keepalive_hint")
            && sec.contains("notify_keepalive_none") && sec.contains("copyButton("),
        "the Notify keep-alive section builds, shows and copies the validated script (copy only, never runs it)");
    check(!sec.contains("exec(") && !sec.contains("ProcessBuilder") && !sec.contains("Runtime"),
        "the keep-alive section never executes a command");
    for (String code : Lang.CODES) {
      String label = Lang.format(code, "notify_keepalive_copy", 8);
      check(label.length() <= 34, code + " keep-alive copy label stays compact at 360 dp: " + label);
    }
    Lang.setActive("ko");
  }

  /**
   * v0.2.0 audit: TrackerApps.searchQuery folds a mixed query the same way quoteQuery quotes it
   * (so "kakao\u3000" matches and the cause sentence never quotes a different word), and
   * BatteryWhitelist.validPackages is the single validation / de-duplication rule the scripts use.
   */
  private static void v020Audit() {
    Lang.setActive("ko");
    List<String> all = Arrays.asList("com.kakao.talk", "com.google.android.gm");
    java.util.Map<String, String> labels = new java.util.HashMap<>();
    labels.put("com.kakao.talk", "KakaoTalk");
    labels.put("com.google.android.gm", "Gmail");
    // mixed queries with a full-width space / line separator / next-line fold to the plain word
    for (String q : new String[] {"kakao\u3000", "\u3000kakao", " kakao \u3000", "kakao \u3000", "com.kakao\u3000",
        "kakao\u2028", "kakao\u0085", "KAKAO\u3000"}) {
      TrackerApps.FilterSummary s = TrackerApps.summarize(all, Collections.emptyList(), false, labels, q);
      check(s.queryOn && !s.zero() && s.matched() == 1 && "com.kakao.talk".equals(s.rows.get(0)),
          "a mixed fold-character query matches like the plain word: " + q.length());
      eq("", TrackerApps.zeroCauseText(s), "a matching folded query has no zero-cause sentence");
      eq(all.get(0), TrackerApps.filterQuery(all, labels, q).get(0), "filterQuery agrees with summarize: " + q.length());
      check(TrackerApps.matchesQuery("com.kakao.talk", "KakaoTalk", q), "matchesQuery folds the query too: " + q.length());
    }
    // the 0-row sentence quotes the same folded text it matched with
    TrackerApps.FilterSummary none = TrackerApps.summarize(all, Collections.emptyList(), false, labels, "zzz\u3000");
    check(none.queryOn && none.zero(), "a folded non-matching query stays a real search");
    String cause = TrackerApps.zeroCauseText(none);
    check(cause.contains("zzz") && !cause.contains("\u3000"), "the zero cause quotes the folded word, not the fold character");
    // fold runs collapse to one space and both ends are trimmed; lone surrogates stay a real search
    eq("kakao", TrackerApps.searchQuery("kakao\u3000"), "searchQuery folds a trailing full-width space");
    eq("kakao talk", TrackerApps.searchQuery("\u3000kakao\u2028\u0085 talk\u3000"), "searchQuery folds a run and trims both ends");
    eq("a b", TrackerApps.searchQuery("a\t\t b"), "searchQuery collapses whitespace runs to one space");
    eq("\uD800", TrackerApps.searchQuery("\uD800"), "a lone surrogate stays a real search text");
    eq("", TrackerApps.searchQuery(" \u3000\u2028\u0085 "), "whitespace-only text is still blank");
    eq("", TrackerApps.searchQuery(null), "null is blank");
    // existing behavior: blank Unicode query leaves the list; lone surrogate still falls back
    check(TrackerApps.filterQuery(all, labels, "\u3000\u2028").equals(all), "whitespace-only query still leaves every row");
    TrackerApps.FilterSummary lone = TrackerApps.summarize(all, Collections.emptyList(), false, labels, "\uD800");
    check(lone.queryOn && lone.zero() && TrackerApps.zeroCauseText(lone).equals(Lang.t("notify_zero_cause_other")),
        "a lone surrogate query still falls back instead of quoting an empty search");
    // a real multi-word search keeps the single space
    TrackerApps.FilterSummary twoWords = TrackerApps.summarize(all, Collections.emptyList(), false, labels, "kakao\u3000talk");
    check(twoWords.queryOn && twoWords.zero() && TrackerApps.zeroCauseText(twoWords).contains("kakao talk"),
        "two words separated by a fold character fold to one space (" + TrackerApps.zeroCauseText(twoWords) + ")");

    // ---- BatteryWhitelist.validPackages: one validation / dedupe rule for every script
    eq(Collections.emptyList(), BatteryWhitelist.validPackages(null), "validPackages(null) -> empty");
    eq(Collections.emptyList(), BatteryWhitelist.validPackages(Collections.emptyList()), "validPackages(empty) -> empty");
    eq(Arrays.asList("com.kakao.talk", "com.ok.app"),
        BatteryWhitelist.validPackages(Arrays.asList("com.kakao.talk", "bad;pkg", "com.kakao.talk", "com.ok.app", null,
            " com.x", "com.y\nz", "1bad.x")),
        "validPackages keeps valid unique names in order and drops everything else");
    for (String pkg : BatteryWhitelist.validPackages(Arrays.asList("com.a;id", "com.b|id", "com.c&id", "com.d`id`",
        "com.e$(id)", "com.f'q'", "com.g\"q\"", "com.h\ni", "com.j\ti", "com.k\u3000"))) {
      check(false, "an invalid package reached validPackages: " + pkg);
    }
    // the keep-alive script built from the same list has exactly 3 lines per valid package
    String keep = BatteryWhitelist.keepAliveScript(Arrays.asList("com.kakao.talk", "com.kakao.talk", "x;y"));
    eq(3, keep.split("\n").length, "keepAliveScript = 3 lines for the one valid package");
    Lang.setActive("ko");
  }

  /**
   * v0.2.6 (issue #1 round 3): selected-app list — package + name only export/import, the
   * 새로 추가 / 이미 추적 중 / 이 기기에 없음 preview, idempotent apply and full-backup compatibility.
   */
  private static void v026SelectionList() throws Exception {
    Lang.setActive("ko");
    List<String> tracked = Arrays.asList("com.a.one", "com.b.two");
    Map<String, String> labels = new HashMap<>();
    labels.put("com.a.one", "A 앱");
    labels.put("com.b.two", "B 앱");
    labels.put("com.c.three", "C 앱");
    labels.put("com.d.four", "D 앱");

    // ---- export: package + name only, selected_apps document, no settings/results
    String json = TrackerBackup.exportSelectionJson(
        Arrays.asList("com.b.two", "com.c.three", "com.b.two", "bad;id", null),
        labels, "2026-12-29T15:30:00+09:00");
    check(json.startsWith("{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"schema\":1,"),
        "selection export type/schema: " + json);
    check(!json.contains("\\\"settings\\\"") && !json.contains("\\\"exports\\\""),
        "selection export has no settings/exports fields");
    check(json.contains("\"exportedAt\":\"2026-12-29T15:30:00+09:00\""), "exportedAt written");
    check(json.contains("{\"package\":\"com.b.two\",\"name\":\"B 앱\"}")
            && json.contains("{\"package\":\"com.c.three\",\"name\":\"C 앱\"}"),
        "selection export carries package + name: " + json);
    check(!json.contains("bad;id") && json.indexOf("com.b.two") == json.lastIndexOf("com.b.two"),
        "invalid and duplicate packages are dropped from the selection export");
    for (String forbidden : new String[] {"battery", "alert", "result", "command", "device", "os\"",
        "tracked_apps", "packages"}) {
      check(!json.contains(forbidden), "selection export has no settings/result field: " + forbidden);
    }

    // ---- parse round-trip
    TrackerBackup.Result rt = TrackerBackup.parse(json);
    check(rt.valid && rt.selection && rt.ignored == 0, "selection JSON parses as a selection list");
    eq(Arrays.asList("com.b.two", "com.c.three"), rt.packages, "round-trip packages");
    eq(Arrays.asList("B 앱", "C 앱"), rt.names, "round-trip names");
    eq("2026-12-29T15:30:00+09:00", rt.exportedAt, "round-trip exportedAt");
    eq("B 앱", rt.nameAt(0), "nameAt(0)");
    eq("", rt.nameAt(99), "nameAt out of range -> empty");
    eq("", rt.nameAt(-1), "nameAt negative -> empty");

    // ---- names: fallback, quote/backslash escaping, control/bidi stripping, length cap, seed masking
    Map<String, String> odd = new HashMap<>();
    odd.put("com.q.one", "Quo\"te\\Back");
    odd.put("com.r.two", "line1\nline2\r\u0007\u202Eevil");
    odd.put("com.s.three", "access_token=abc123");
    odd.put("com.t.four", rep('가', 200));
    String oddJson = TrackerBackup.exportSelectionJson(
        Arrays.asList("com.q.one", "com.r.two", "com.s.three", "com.t.four", "com.u.five"), odd,
        "2026-12-29T15:30:00+09:00");
    check(!oddJson.contains("line1\nline2") && !oddJson.contains("\u202E") && !oddJson.contains("\u0007"),
        "names never keep raw line breaks / bidi / control characters");
    check(!oddJson.contains("abc123"), "secret-looking name value is masked in the export");
    TrackerBackup.Result oddRt = TrackerBackup.parse(oddJson);
    check(oddRt.valid && oddRt.selection && oddRt.packages.size() == 5, "odd names still parse");
    check(oddRt.names.get(0).contains("\"") && oddRt.names.get(0).contains("\\"),
        "quote and backslash survive the JSON round trip: " + oddRt.names.get(0));
    check(!oddRt.names.get(1).contains("\n") && !oddRt.names.get(1).contains("\u202E"),
        "parsed name is one clean line: " + oddRt.names.get(1));
    check(oddRt.names.get(2).contains("[redacted]") && !oddRt.names.get(2).contains("abc123"),
        "masked name stays masked: " + oddRt.names.get(2));
    check(oddRt.names.get(3).length() <= TrackerBackup.MAX_SELECTION_NAME_CHARS + 1,
        "long name capped (" + oddRt.names.get(3).length() + ")");
    eq("com.u.five", oddRt.names.get(4), "missing label falls back to the package name");
    eq("", TrackerBackup.cleanSelectionName(null), "cleanSelectionName null -> empty");
    eq("", TrackerBackup.cleanSelectionName("  \n\t "), "cleanSelectionName blank -> empty");
    List<String> selNames = TrackerBackup.selectionNames(
        Arrays.asList("com.c.three", "com.x.none", "com.c.three"), Collections.singletonMap("com.c.three", "C 앱"));
    eq(Arrays.asList("C 앱", "com.x.none"), selNames, "selectionNames dedupes and falls back to package");

    // ---- tolerance: invalid / wrong-typed entries skipped, extra fields ignored
    String mixed = "{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"schema\":1,\"apps\":["
        + "{\"package\":\"com.c.three\",\"name\":\"C 앱\",\"battery\":true,\"command\":\"rm -rf\"},"
        + "{\"package\":123,\"name\":\"bad\"},"
        + "{\"name\":\"no pkg\"},"
        + "{\"package\":\"bad;id\"},"
        + "{\"package\":\"com.e.five\"}]}";
    TrackerBackup.Result mixedRt = TrackerBackup.parse(mixed);
    check(mixedRt.valid && mixedRt.selection && mixedRt.ignored == 3,
        "selection parser skips wrong-typed / missing / invalid entries and counts them (" + mixedRt.ignored + ")");
    eq(Arrays.asList("com.c.three", "com.e.five"), mixedRt.packages, "valid entries kept in order");
    eq(Arrays.asList("C 앱", ""), mixedRt.names, "only package and name are read (extra fields ignored)");
    check(!mixedRt.names.toString().contains("rm -rf") && !mixedRt.names.toString().contains("true"),
        "extra fields never reach the parsed result");

    // structural / schema rejections
    check(!TrackerBackup.parse("{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"schema\":2,\"apps\":[{\"package\":\"com.a.one\"}]}").valid,
        "selection schema 2 is rejected as unsupported");
    check(TrackerBackup.REASON_UNSUPPORTED_SCHEMA.equals(TrackerBackup.parse(
            "{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"schema\":2,\"apps\":[{\"package\":\"com.a.one\"}]}").reason),
        "selection schema reason is unsupported_schema");
    TrackerBackup.Result noApps = TrackerBackup.parse("{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"schema\":1}");
    check(!noApps.valid && TrackerBackup.REASON_NO_APPS.equals(noApps.reason) && "apps".equals(noApps.field),
        "selection document without apps is no_apps on field apps");
    check(TrackerBackup.REASON_EMPTY_LIST.equals(TrackerBackup.parse(
            "{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"apps\":[]}").reason),
        "empty apps array is empty_list");
    check(TrackerBackup.REASON_NO_VALID_PACKAGES.equals(TrackerBackup.parse(
            "{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"apps\":[{\"package\":\"bad;id\"}]}").reason),
        "all-invalid apps array is no_valid_packages");
    TrackerBackup.Result wrongType = TrackerBackup.parse(
        "{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"apps\":[\"com.a.one\"]}");
    check(!wrongType.valid && TrackerBackup.REASON_FIELD_TYPE.equals(wrongType.reason)
            && "apps[0]".equals(wrongType.field),
        "a non-object apps entry is a field_type rejection naming apps[0]");
    check(!TrackerBackup.parse("{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"apps\":[{\"package\":\"com.a.one\"} {\"package\":\"com.b.two\"}]}").valid,
        "missing comma in apps array is bad_json");
    check(!TrackerBackup.parse("{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"apps\":[{\"package\":\"com.a.one\"}]}").packages.isEmpty(),
            "valid single-entry document parses");
    TrackerBackup.Result bare = TrackerBackup.parse("[{\"package\":\"com.a.one\",\"name\":\"A\"}]");
    check(bare.valid && bare.selection && bare.packages.equals(Collections.singletonList("com.a.one")),
        "bare array of package objects is accepted as a selection list");
    check(TrackerBackup.reasonKey(TrackerBackup.REASON_NO_APPS).equals("backup_invalid_no_apps")
            && Lang.hasKey("backup_invalid_no_apps"), "no_apps has its own rejection message key");
    StringBuilder hugeNames = new StringBuilder("{\"app\":\"PadGuard\",\"type\":\"selected_apps\",\"apps\":[");
    for (int i = 0; i <= TrackerBackup.MAX_PACKAGES; i++) {
      if (i > 0) hugeNames.append(',');
      hugeNames.append("{\"package\":\"com.ex.a" + i + "\"}");
    }
    hugeNames.append("]}");
    check(TrackerBackup.REASON_TOO_MANY.equals(TrackerBackup.parse(hugeNames.toString()).reason),
        "selection list over MAX_PACKAGES is rejected as too_many");

    // ---- full backup compatibility (existing files still open as before)
    String full = TrackerBackup.exportJson(tracked, "2026-12-29T15:30:00+09:00");
    TrackerBackup.Result fullRt = TrackerBackup.parse(full);
    check(fullRt.valid && !fullRt.selection && fullRt.names.isEmpty() && fullRt.packages.equals(tracked),
        "full tracked_apps backup still parses as a full backup (selection false)");
    check(TrackerBackup.parse("{\"app\":\"PadGuard\",\"version\":1,\"packages\":[\"com.a.one\"]}").valid
            && !TrackerBackup.parse("com.a.one\ncom.b.two").selection,
        "legacy v1 backup and plain list stay full-list imports");

    // ---- classify preview: scenario A·B tracked, importing B·C·uninstalled D -> only C is new
    String list = TrackerBackup.exportSelectionJson(Arrays.asList("com.b.two", "com.c.three", "com.d.four"), labels);
    TrackerBackup.Result imported = TrackerBackup.parse(list);
    List<String> installed = Arrays.asList("com.a.one", "com.b.two", "com.c.three");
    TrackerBackup.SelectionPreview p = TrackerBackup.classify(tracked, imported, installed);
    eq(Collections.singletonList("com.c.three"), p.newlyAdded, "scenario: only C is newly added");
    eq(Collections.singletonList("com.b.two"), p.alreadyTracked, "scenario: B is already tracked");
    eq(Collections.singletonList("com.d.four"), p.notInstalled, "scenario: D is not on this device");
    eq(3, p.total, "preview total counts all valid entries");
    check(p.changesList() && p.defaultAdditions().equals(Collections.singletonList("com.c.three")),
        "default addition candidates are the newly added apps only");
    List<String> applied = TrackerBackup.applySelection(tracked, p);
    eq(Arrays.asList("com.a.one", "com.b.two", "com.c.three"), applied,
        "applying adds only C to the current list");
    TrackerBackup.SelectionPreview again = TrackerBackup.classify(applied, imported, installed);
    check(!again.changesList() && again.newlyAdded.isEmpty() && again.alreadyTracked.size() == 2,
        "applying the same list twice adds nothing (no duplicate)");
    eq(applied, TrackerBackup.applySelection(applied, again), "second apply keeps the list identical");
    // cancel: nothing was applied -> tracked unchanged
    eq(Arrays.asList("com.a.one", "com.b.two"), tracked, "cancelling leaves the tracked list untouched");
    // tracked-but-uninstalled is already tracked, not missing
    TrackerBackup.SelectionPreview trackedMissing = TrackerBackup.classify(
        Arrays.asList("com.b.two"), imported, Collections.<String>emptyList());
    eq(Collections.singletonList("com.b.two"), trackedMissing.alreadyTracked, "tracked app stays already tracked even if uninstalled");
    check(trackedMissing.newlyAdded.isEmpty() && trackedMissing.notInstalled.size() == 2,
        "with nothing installed untracked entries are not-installed");
    // null installed list -> untracked are missing, never auto-added
    TrackerBackup.SelectionPreview nullInstalled = TrackerBackup.classify(tracked, imported, null);
    check(nullInstalled.newlyAdded.isEmpty() && nullInstalled.notInstalled.size() == 2,
        "null installed list never marks apps as newly added");
    check(!nullInstalled.changesList(), "nothing to change when nothing is installed");
    // ignored count rides along
    TrackerBackup.Result mixedPreview = TrackerBackup.parse(mixed);
    eq(3, TrackerBackup.classify(tracked, mixedPreview, installed).ignored, "preview carries the skipped count");

    // ---- preview lines (localized, 6 languages, counts + examples + ignored)
    List<String> lines = TrackerBackup.previewLines(p);
    check(lines.size() >= 6 && lines.get(0).contains("1") && lines.get(2).contains("1") && lines.get(4).contains("1"),
        "preview lines give 새로 추가 / 이미 추적 중 / 이 기기에 없음 counts: " + lines);
    check(TrackerBackup.previewLines(null).isEmpty(), "previewLines null-safe");
    TrackerBackup.SelectionPreview withIgnored = TrackerBackup.classify(tracked, mixedPreview, installed);
    check(TrackerBackup.previewLines(withIgnored).contains(Lang.f("backup_diff_ignored", 3)),
        "invalid entries add the excluded count line");
    for (String code : Lang.CODES) {
      for (String k : new String[] {"selected_sub_title", "selected_caption", "selected_export_btn",
          "selected_dialog_title", "selected_dialog_caption", "selected_preview_label", "selected_preview_empty",
          "selected_copy_btn", "selected_file_btn", "selected_copied", "selected_file_saved",
          "selected_import_title", "selected_import_body", "selected_preview_added", "selected_preview_tracked",
          "selected_preview_missing", "selected_add_btn", "selected_added_toast", "selected_nothing_to_add",
          "backup_invalid_no_apps"}) {
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k) && !Lang.t(code, k).trim().isEmpty(),
            code + " translates " + k);
      }
      check(Lang.format(code, "selected_preview_added", 2).contains("2"), code + " added line formats");
      check(Lang.format(code, "selected_add_btn", 2).contains("2"), code + " add button formats");
      check(Lang.format(code, "selected_copied", 3).contains("3"), code + " copied toast formats");
    }
    Lang.setActive("ko");

    // ---- BackupFile selection suggested name
    java.util.TimeZone kst = java.util.TimeZone.getTimeZone("GMT+09:00");
    java.util.Calendar cal = java.util.Calendar.getInstance(kst, java.util.Locale.ROOT);
    cal.clear();
    cal.set(2026, java.util.Calendar.DECEMBER, 31, 23, 59, 30);
    eq("PadGuard-selection-20261231-2359.json",
        BackupFile.suggestedSelectionName(cal.getTimeInMillis(), kst), "selection suggested name shape");
    check(BackupFile.suggestedSelectionName(cal.getTimeInMillis()).matches("PadGuard-selection-\\d{8}-\\d{4}\\.json"),
        "selection suggested name uses the same timestamp rule");
    check(!BackupFile.suggestedSelectionName(0L, kst).contains("/"), "selection name has no path separators");

    // ---- MainActivity wiring: export dialog, preview on import, selection branch, 48dp rows
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String backupSec = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    check(backupSec.contains("selected_sub_title") && backupSec.contains("selected_caption")
            && backupSec.contains("selected_export_btn") && backupSec.contains("this::showSelectionExportDialog"),
        "backup section wires the selection export button and caption");
    String exportDlg = methodBody(main, "private void showSelectionExportDialog()");
    check(exportDlg.contains("TrackerBackup.exportSelectionJson(chosen, labelMap)")
            && exportDlg.contains("TrackerBackup.selectionNames(chosen, labelMap)")
            && exportDlg.contains("selected_preview_label") && exportDlg.contains("selected_preview_empty")
            && exportDlg.contains("selected_copy_btn") && exportDlg.contains("selected_file_btn")
            && exportDlg.contains("CheckBox") && exportDlg.contains("setMinHeight(dp(48))")
            && exportDlg.contains("REQ_SELECTION_EXPORT")
            && exportDlg.contains("BackupFile.suggestedSelectionName(System.currentTimeMillis())"),
        "export dialog checks apps, previews included names, copies or saves the selection JSON");
    check(exportDlg.contains("cb.setChecked(checked[i])") && exportDlg.contains("refresh.run();")
            && exportDlg.contains("checked[idx] = isChecked;"),
        "export dialog pre-checks tracked apps and refreshes the preview on every check");
    String importDlg = methodBody(main, "private void showSelectionImportDialog(final TrackerBackup.Result result)");
    check(importDlg.contains("TrackerBackup.classify(tracked, result, installed)")
            && importDlg.contains("TrackerBackup.previewLines(preview)")
            && importDlg.contains("selected_import_title") && importDlg.contains("selected_import_body")
            && importDlg.contains("preview.checkablePackages()") && importDlg.contains("selected_import_check_caption")
            && importDlg.contains("selected_reserved_tag") && importDlg.contains("selected_add_checked_btn")
            && importDlg.contains("TrackerBackup.selectedPackages(preview, ticked, shown)")
            && importDlg.contains("selected_nothing_to_add") && importDlg.contains("applySelectionPreview(preview, selected)"),
        "import dialog previews the three groups and offers per-item checkboxes (new + reserved not-installed)");
    String confirmDlg = methodBody(main, "private void showRestoreConfirmDialog(final TrackerBackup.Result result)");
    check(confirmDlg.contains("if (result.selection) {\n      showSelectionImportDialog(result);\n      return;\n    }"),
        "selection lists take the selection preview branch before the full backup dialog");
    String apply = methodBody(main, "private void applySelectionPreview(\n      TrackerBackup.SelectionPreview preview, List<String> selected)");
    check(apply.contains("TrackerBackup.applySelection(tracked, preview, selected)")
            && apply.contains("TrackingStore.save(this, tracked);")
            && apply.contains("selected_added_toast"),
        "apply merges the ticked candidates, saves the tracked list and reports the added count");
    String resultHandler = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    check(resultHandler.indexOf("requestCode == REQ_SELECTION_EXPORT") > 0
            && resultHandler.contains("postBackupExportResult(Lang.f(\"selected_file_saved\", selectionCount))")
            && resultHandler.contains("pendingSelectionJson = \"\";"),
        "SAF selection file export writes the captured selection JSON and clears the pending payload");
    check(count(main, "REQ_SELECTION_EXPORT") >= 4, "selection request code is declared and handled");
    eq(4, count(readQuiet("AndroidManifest.xml"), "<uses-permission "),
        "selection export/import adds no permission (SAF only)");
  }

  private static String rep(char c, int n) {
    StringBuilder sb = new StringBuilder(n);
    for (int i = 0; i < n; i++) sb.append(c);
    return sb.toString();
  }

  private static String readQuiet(String path) {
    try {
      return read(path);
    } catch (IOException e) {
      throw new AssertionError("cannot read " + path);
    }
  }

  private static String read(String path) throws IOException {
    return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
  }

  private static void eq(Object want, Object got, String label) {
    check(want == null ? got == null : want.equals(got),
        label + " (want " + want + ", got " + got + ")");
  }

  private static void check(boolean ok, String label) {
    checks++;
    if (!ok) throw new AssertionError("FAILED: " + label);
  }
}
