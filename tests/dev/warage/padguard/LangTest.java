// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for the six-language string table (Lang).
package dev.warage.padguard;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LangTest {
  private static int checks = 0;

  public static void main(String[] args) throws Exception {
    languages();
    resolution();
    tableIntegrity();
    formatting();
    keySpecifics();
    dynamicKeys();
    keysUsedInSourceExist();
    System.out.println("PASS: Lang JVM tests (" + checks + " checks)");
  }

  private static void languages() {
    check(Lang.CODES.length == 6, "six supported languages");
    check(Arrays.equals(Lang.CODES, new String[] {"ko", "en", "zh", "ja", "ru", "th"}),
        "language codes ko/en/zh/ja/ru/th in picker order");
    check(Arrays.equals(Lang.NATIVE_NAMES,
            new String[] {"한국어", "English", "中文", "日本語", "Русский", "ไทย"}),
        "native language names");
    check(Lang.PREFS.equals("ui") && Lang.KEY.equals("lang") && Lang.AUTO.equals("system"),
        "SharedPreferences file/key and auto value");
    check(Lang.keyCount() >= 250, "string table holds every UI key (got " + Lang.keyCount() + ")");
  }

  private static void resolution() {
    check("ko".equals(Lang.matchLocale("ko-KR")), "ko-KR -> ko");
    check("en".equals(Lang.matchLocale("en-GB")), "en-GB -> en");
    check("zh".equals(Lang.matchLocale("zh-CN")), "zh-CN -> zh");
    check("zh".equals(Lang.matchLocale("zh-TW")), "zh-TW -> zh");
    check("zh".equals(Lang.matchLocale("zh-Hant")), "zh-Hant -> zh");
    check("ja".equals(Lang.matchLocale("ja-JP")), "ja-JP -> ja");
    check("ru".equals(Lang.matchLocale("ru-RU")), "ru-RU -> ru");
    check("th".equals(Lang.matchLocale("th-TH")), "th-TH -> th");
    for (String tag : new String[] {"fr-FR", "de-DE", "es-ES", "vi-VN", "system", "und", "", "  ", null, "zz-ZZ"}) {
      check("en".equals(Lang.matchLocale(tag)), "unsupported locale '" + tag + "' -> en");
    }
    MapStore manualKo = new MapStore().put(Lang.KEY, "ko");
    check("ko".equals(Lang.resolveFrom(manualKo, "en-US")), "manual ko wins over en-US");
    check("ko".equals(Lang.resolveFrom(manualKo, "fr-FR")), "manual ko wins over unsupported");
    MapStore manualZhTw = new MapStore().put(Lang.KEY, "zh-TW");
    check("zh".equals(Lang.resolveFrom(manualZhTw, "en-US")), "stored zh-TW normalizes to zh");
    MapStore missing = new MapStore();
    check(Lang.AUTO.equals(Lang.selectedValue(missing)), "missing stored value -> system");
    check("ko".equals(Lang.resolveFrom(missing, "ko-KR")), "missing + ko-KR -> ko");
    check("en".equals(Lang.resolveFrom(missing, "fr-FR")), "missing + fr-FR -> en");
    check("en".equals(Lang.resolveFrom(missing, null)), "missing + null -> en");
    MapStore bogus = new MapStore().put(Lang.KEY, "bogus");
    check(Lang.AUTO.equals(Lang.selectedValue(bogus)), "unknown stored value -> system");
    check("th".equals(Lang.resolve(bogus.read(Lang.KEY, null), "th-TH")), "unknown stored + th-TH -> th");

    Lang.Store store = new MapStore();
    Lang.saveSelection(store, "ja");
    check("ja".equals(store.read(Lang.KEY, null)), "saveSelection stores the code");
    Lang.saveSelection(store, Lang.AUTO);
    check(Lang.AUTO.equals(store.read(Lang.KEY, null)), "saveSelection stores system");
    Lang.saveSelection(store, "bogus");
    check(Lang.AUTO.equals(store.read(Lang.KEY, null)), "saveSelection normalizes garbage to system");
    check("日本語".equals(Lang.nativeName("ja-JP")), "nativeName");
    check(Lang.nativeName("bogus") == null, "nativeName unknown -> null");
    check("this_key_does_not_exist".equals(Lang.t("ko", "this_key_does_not_exist")), "unknown key passes through");
  }

  private static void tableIntegrity() {
    String[] keys = Lang.allKeys();
    Set<String> seen = new HashSet<>();
    for (String key : keys) {
      check(seen.add(key), "unique key: " + key);
      Set<String> ph0 = null;
      Integer nl0 = null;
      for (String code : Lang.CODES) {
        String v = Lang.raw(code, key);
        String where = code + ":" + key;
        check(v != null && !v.trim().isEmpty(), "non-empty " + where);
        check(!v.equals(key), "translated " + where);
        check(!v.startsWith(" ") && !v.endsWith(" "), "no outer spaces " + where);
        Set<String> ph = placeholders(v);
        if (ph0 == null) ph0 = ph;
        check(ph0.equals(ph), "placeholder parity " + where + " " + ph0 + " vs " + ph);
        // v0.0.7: multi-line messages must keep the same number of line breaks in every language.
        int nl = newlines(v);
        if (nl0 == null) nl0 = nl;
        check(nl0 == nl, "newline parity " + where + " " + nl0 + " vs " + nl);
      }
    }
    check(Lang.hasKey("tab_guard") && Lang.hasKey("tab_notify") && Lang.hasKey("tab_settings"),
        "tab keys exist");
    check(Lang.keyCount() == keys.length, "keyCount matches allKeys");
  }

  private static void formatting() {
    eq("2147483647 · 무제한", Lang.format("ko", "guard_val_unlimited", "2147483647"), "ko guard_val_unlimited");
    check(Lang.format("en", "guard_val_unlimited", "2147483647").contains("2147483647"), "en guard_val_unlimited");
    eq("0 · 해제 (감시 끔)", Lang.format("ko", "guard_val_off"), "no-arg format (v0.1.9 names the monitoring switch)");
    String failed = Lang.format("ko", "guard_err_failed", "boom");
    check(failed.contains("boom") && !failed.contains("%1$s"), "guard_err_failed formats");
    String allCaps = Lang.format("ko", "notify_search_all_caption", 123);
    check(allCaps.contains("123") && !allCaps.contains("%1$d"), "integer placeholder formats");
    String direct = Lang.format("ko", "guard_cmd_direct_output", "CMD_LIFT", "CMD_LIMIT");
    check(direct.contains("CMD_LIFT") && direct.contains("CMD_LIMIT") && direct.contains("\n"),
        "direct ADB output has both lines");
    String athena = Lang.format("ko", "tip_athena_output", "DISABLE_CMD", "ENABLE_CMD");
    check(athena.contains("DISABLE_CMD") && athena.contains("ENABLE_CMD"), "athena output formats");
    String cur = Lang.format("ko", "update_current", "v0.0.1");
    check(cur.contains("v0.0.1"), "update_current formats");
    check(Lang.format("ko", "guard_err_failed").equals(Lang.t("ko", "guard_err_failed")),
        "missing args never throws");
    check(Lang.format("ko", "update_failed", 50).contains("50")
            || Lang.t("ko", "update_failed").contains("%1$s"),
        "bad placeholder type never throws");

    // ---- v0.1.4: single-pass substitution — an inserted argument is never scanned again ----
    eq("지금 v%2$s {2} → 새 버전 v0.1.4",
        Lang.format("ko", "update_dialog_versions", "%2$s {2}", "0.1.4"),
        "an argument containing %2$s / {2} stays literal (no second substitution)");
    eq("지금 v{2} → 새 버전 v{1}", Lang.format("ko", "update_dialog_versions", "{2}", "{1}"),
        "brace placeholders in arguments are plain text");
    eq("현재 버전: {2}", Lang.format("ko", "update_current", "{2}"), "{2} in an argument is kept literal");
    eq("업데이트 확인 실패: 50% {2} %1$s",
        Lang.format("ko", "update_failed", "50% {2} %1$s"),
        "percent signs and placeholder text inside an argument are kept literal");
    eq(Lang.t("ko", "update_dialog_versions"),
        Lang.format("ko", "update_dialog_versions", "ONLY_ONE"),
        "a missing argument index returns the pattern unchanged (honest fallback)");
    eq(Lang.t("ko", "guard_cmd_direct_output"),
        Lang.format("ko", "guard_cmd_direct_output", "ONE"),
        "an out-of-range positional argument never throws or half-formats");
    eq("35%", Lang.format("ko", "glass_value", 35), "%% still prints as a single percent");
    eq("전체 7", Lang.format("ko", "notify_filter_all", "7"), "%d prints the argument text");
    eq("diag_fallback", Lang.format("ko", "diag_fallback", (Object) null), "unknown key with args passes through");
    // Every table pattern formats identically to String.format for correct argument types,
    // so the single-pass rewrite changes no existing caption (396 keys × 6 languages).
    for (String key : Lang.allKeys()) {
      for (String code : Lang.CODES) {
        String pattern = Lang.raw(code, key);
        String want;
        try {
          want = String.format(java.util.Locale.ROOT, pattern, 11, 22, 33);
        } catch (RuntimeException e) {
          want = pattern;
        }
        eq(want, Lang.format(code, key, 11, 22, 33),
            code + " single-pass format matches String.format: " + key);
      }
    }
  }

  private static void keySpecifics() {
    Lang.setActive("ko");
    eq("보호 · 타일", Lang.t("tab_guard"), "ko guard tab label");
    eq("알림 점검", Lang.t("tab_notify"), "ko notify tab label");
    eq("설정 · 가이드", Lang.t("tab_settings"), "ko settings tab label");
    eq("제한 해제됨", Lang.t("guard_state_lifted"), "ko lifted label");
    eq("제한 켜짐", Lang.t("guard_state_restricted"), "ko restricted label");
    eq("확인 필요", Lang.t("guard_state_unknown"), "ko unknown label");
    eq("제한 해제하기", Lang.t("guard_btn_lift"), "ko lift button");
    eq("제한 켜기", Lang.t("guard_btn_restrict"), "ko restrict button");
    eq("클래식 가드", Lang.t("icon_classic"), "ko classic icon label");
    eq("모노 다크", Lang.t("icon_mono"), "ko mono icon label");
    eq("미니멀 화이트", Lang.t("icon_white"), "ko white icon label");
    eq("퀵 타일", Lang.t("icon_tile"), "ko tile icon label");
    eq("알림 가드", Lang.t("icon_bell"), "ko bell icon label");
    check(Lang.t("ko", "app_tagline").contains("자식 프로세스 제한"), "ko tagline mentions the tile feature");
    check(Lang.t("ko", "guide_perm_1").contains("INTERNET")
            && Lang.t("ko", "guide_perm_2").contains("REQUEST_INSTALL_PACKAGES")
            && Lang.t("ko", "guide_perm_3").contains("WRITE_SECURE_SETTINGS"),
        "guide documents all three permissions by name");
    check(Lang.t("ko", "guide_perm_title").contains("4"), "guide states exactly four permissions");
    check(Lang.t("ko", "guide_perm_4").contains("API_V23"), "guide documents the optional Shizuku permission");
    check(Lang.t("ko", "notify_honest_title").length() > 0, "honest note title");
    Lang.setActive("en");
    eq("Guard · Tile", Lang.t("tab_guard"), "en guard tab label");
    check(Lang.t("en", "tile_label").contains("Child-process"), "en tile label");
    Lang.setActive("ko");
  }

  private static void dynamicKeys() {
    List<String> list = new ArrayList<>(Arrays.asList(
        "tile_sub_lifted", "tile_sub_restricted", "tile_sub_lifted_need_perm",
        "tile_sub_restricted_need_perm", "tile_sub_need_perm", "tile_sub_unknown",
        "guard_state_lifted", "guard_state_restricted", "guard_state_unknown",
        "update_sig_mismatch_text", "update_sig_mismatch_status", "update_downgrade_text",
        "update_downgrade_status", "update_package_mismatch_text", "update_package_mismatch_status"));
    for (String k : new String[] {"glass_dock", "glass_card"}) {
      for (String suffix : new String[] {"_title", "_summary", "_scope", "_slider_desc", "_hint"}) {
        list.add(k + suffix);
      }
    }
    for (int i = 1; i <= 4; i++) {
      list.add("tile_step" + i);
      list.add("guide_step" + i + "_title");
      list.add("guide_step" + i + "_body");
    }
    for (IconChoice.Option o : IconChoice.OPTIONS) list.add(o.labelKey);
    for (Tabs.Tab t : Tabs.TABS) list.add(t.labelKey);
    for (String k : list) {
      check(Lang.hasKey(k), "dynamic key exists: " + k);
    }
  }

  /** Every literal Lang.t("…") / Lang.f("…") key in the app sources must exist in the table. */
  private static void keysUsedInSourceExist() throws IOException {
    File dir = new File("src/dev/warage/padguard");
    File[] files = dir.listFiles();
    check(files != null && files.length > 0, "app source directory readable");
    Pattern literal = Pattern.compile("Lang\\.[tf]\\(\"([a-z0-9_]+)\"\\s*[,)]");
    Set<String> found = new LinkedHashSet<>();
    for (File f : files) {
      if (!f.getName().endsWith(".java")) continue;
      String src = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
      Matcher m = literal.matcher(src);
      while (m.find()) found.add(m.group(1));
    }
    check(found.size() > 80, "found literal Lang keys in source (got " + found.size() + ")");
    for (String key : found) {
      check(Lang.hasKey(key), "source literal key exists in Lang table: " + key);
    }
    // The guard/notify/settings tab pages each build their own cards.
    String main = new String(Files.readAllBytes(new File(dir, "MainActivity.java").toPath()),
        StandardCharsets.UTF_8);
    for (String call : new String[] {
      "buildGuardStatusCard(page)", "buildGuardToggleCard(page)", "buildGuardPermissionCard(page)",
      "buildGuardTileCard(page)", "buildTrackedListCard(page)", "buildAddAppCard(page)",
      "buildColorOsTipsCard(page)", "buildGlassSliderCard(page, true)",
      "buildGlassSliderCard(page, false)", "buildLanguageCard(page)", "buildIconCard(page)",
      "buildUpdateCard(page)", "buildGuideCard(page)"
    }) {
      check(main.contains(call), "MainActivity page builder calls: " + call);
    }
  }

  private static int newlines(String text) {
    int n = 0;
    for (int i = 0; i < text.length(); i++) {
      if (text.charAt(i) == '\n') n++;
    }
    return n;
  }

  private static Set<String> placeholders(String text) {
    Set<String> out = new LinkedHashSet<>();
    Matcher m = Pattern.compile("%(\\d+)\\$[sd]").matcher(text);
    while (m.find()) out.add(m.group(0));
    return out;
  }

  private static void eq(Object want, Object got, String label) {
    check(want == null ? got == null : want.equals(got),
        label + " (want " + want + ", got " + got + ")");
  }

  private static void check(boolean ok, String label) {
    checks++;
    if (!ok) throw new AssertionError("FAILED: " + label);
  }

  private static final class MapStore implements Lang.Store {
    private final Map<String, String> data = new HashMap<>();

    MapStore put(String k, String v) {
      data.put(k, v);
      return this;
    }

    @Override
    public String read(String key, String fallback) {
      String v = data.get(key);
      return v == null ? fallback : v;
    }

    @Override
    public void write(String key, String value) {
      data.put(key, value);
    }
  }
}
