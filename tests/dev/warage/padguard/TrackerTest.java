// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for the notification guard's tracked-app model (TrackerApps) and
// the safe ColorOS settings-jump fallback catalogue (SettingsJumps).
package dev.warage.padguard;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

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
    jumpPlans();
    jumpComponents();
    sourceContracts();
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
    check(main.contains("addTrackedAppRow(card, ordered.get(i), i == 0)"),
        "list rows are built from the sorted package");
    check(main.contains("() -> removeTracked(pkg, label)"),
        "the remove button captures the row's package name");
    check(!main.contains("tracked.remove(") && !main.contains("ordered.remove("),
        "no index-based removal on the saved or sorted list");
    check(main.contains("tracked = TrackerApps.remove(tracked, pkg);"),
        "removal goes through TrackerApps.remove by package name");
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
    String json = TrackerBackup.exportJson(list);
    eq("{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"version\":1,\"packages\":"
            + "[\"com.kakao.talk\",\"com.google.android.gm\",\"dev.warage.padcts\"]}",
        json, "exportJson exact compact shape");
    TrackerBackup.Result rt = TrackerBackup.parse(json);
    check(rt.valid && rt.ignored == 0, "round-trip parse is valid with nothing ignored");
    eq(list, rt.packages, "round-trip keeps order and packages");
    eq("{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"version\":1,\"packages\":[]}",
        TrackerBackup.exportJson(Collections.emptyList()), "empty list exports an empty packages array");
    eq("{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"version\":1,\"packages\":[]}",
        TrackerBackup.exportJson(null), "null list exports an empty packages array");
    eq("{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"version\":1,\"packages\":[\"com.kakao.talk\"]}",
        TrackerBackup.exportJson(Arrays.asList("com.kakao.talk", "not a pkg", "com.kakao.talk")),
        "exportJson drops invalid entries and duplicates");

    // Tolerant import shapes
    TrackerBackup.Result pretty = TrackerBackup.parse(
        "{\n  \"app\": \"PadGuard\",\n  \"packages\": [\n    \"com.kakao.talk\",\n    \"com.sampleapp\"\n  ]\n}");
    check(pretty.valid, "pretty-printed JSON object parses");
    eq(Arrays.asList("com.kakao.talk", "com.sampleapp"), pretty.packages, "pretty JSON packages");
    TrackerBackup.Result arr = TrackerBackup.parse("[\"com.kakao.talk\", \"com.sampleapp\"]");
    check(arr.valid && arr.packages.size() == 2, "plain JSON string array imports");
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

    // Rejections
    check(!TrackerBackup.parse(null).valid, "null -> invalid");
    check(!TrackerBackup.parse("   ").valid, "blank -> invalid");
    check(!TrackerBackup.parse("not a package list").valid, "plain garbage -> invalid");
    check(!TrackerBackup.parse("{\"app\":\"PadGuard\"}").valid, "JSON object without packages -> invalid");
    check(!TrackerBackup.parse("{\"packages\": \"com.kakao.talk\"}").valid, "packages not an array -> invalid");
    check(!TrackerBackup.parse("[\"com.kakao.talk\"").valid, "unterminated array -> invalid");
    check(!TrackerBackup.parse("[\"com.kakao.talk]").valid, "unterminated string -> invalid");
    check(TrackerBackup.parse("{\"packages\":[\"com.a.b\"]} trailing").valid,
        "trailing bytes after a closed object are tolerated (only the array matters)");
    TrackerBackup.Result emptyArr = TrackerBackup.parse("[]");
    check(emptyArr.valid && emptyArr.packages.isEmpty(), "empty JSON array is valid but has nothing to restore");
    TrackerBackup.Result onlyBad = TrackerBackup.parse("bad, worse");
    check(!onlyBad.valid && onlyBad.ignored == 2, "plain list with no valid package -> invalid with ignored count");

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
    check(trackedCard.contains("buildBackupSection(card);"),
        "backup section lives inside the NOTIFICATION GUARD card");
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
            && click.contains("backup_invalid"),
        "restore parses the pasted text, rejects invalid input and asks before applying");
    String dialog = methodBody(main, "private void showRestoreConfirmDialog(final TrackerBackup.Result result)");
    check(dialog.contains("LiquidGlassDrawable.dialog(this)") && dialog.contains("backup_dialog_body")
            && dialog.contains("backup_merge_btn") && dialog.contains("backup_replace_btn"),
        "restore confirm dialog is opaque and offers merge / replace");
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
        "backup_merge_btn", "backup_replace_btn", "backup_restored_merge", "backup_restored_replace"}) {
      check(Lang.hasKey(key), "backup Lang key exists: " + key);
    }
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
      "TrackerApps.attentionFirst(tracked, attention)", "notify_summary_attention_label",
      "notify_summary_ok_label", "notify_summary_attention_pill", "notify_summary_ok_pill",
      "notify_sort_caption"
    }) {
      check(main.contains(needle), "MainActivity notify source has: " + needle);
    }
    int sortIdx = main.indexOf("TrackerApps.attentionFirst(tracked, attention)");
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
