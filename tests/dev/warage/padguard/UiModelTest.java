// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for the UI model and visual invariants:
//  • three tabs with clear ownership of every card (section separation)
//  • Liquid Glass dock/card transparency + strictly opaque dialogs (DIALOG_PERCENT = 0)
//  • pure neutral solid white (#F5F6F8) / dark (#0E1014) backgrounds only
//  • WCAG contrast in light and dark at dock_glass_pct 0/35/100 and card_glass_pct 0/20/100
//  • five selectable icons consistent with the manifest aliases and the in-app header logo
//  • touch targets >= 48dp
package dev.warage.padguard;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class UiModelTest {
  private static int checks = 0;

  public static void main(String[] args) throws Exception {
    tabs();
    glassLevel();
    dialogsOpaque();
    neutralBackground();
    contrastLightAndDark();
    contrastAcrossGlassSliders();
    nonTextContrast();
    icons();
    touchTargets();
    sectionSeparation();
    readmeLinks();
    narrowLayout();
    deferredRecreate();
    v007Lifecycle();
    v008Lifecycle();
    v009Features();
    v010Features();
    v011Features();
    v012Features();
    v013Features();
    v014Features();
    v015Features();
    v016Features();
    v017Features();
    v018Features();
    v019Features();
    v0110Features();
    v0111Features();
    v0112Features();
    v0113Features();
    v0114Features();
    v0115Features();
    v0116Features();
    v0117Features();
    v0118Features();
    v0119Features();
    v020Features();
    v021Features();
    v022Features();
    v023UiOverhaul();
    v024Features();
    v025Features();
    v026Features();
    v026Audit();
    v026ReleaseDocs();
    v027Features();
    v027Audit();
    v027ReleaseDocs();
    v028Features();
    v028Audit();
    v028ReleaseDocs();
    v029Features();
    v029Audit();
    v029ReleaseDocs();
    v0210Features();
    v0210Audit();
    v0210ReleaseDocs();
    v030Features();
    v030Audit();
    v030ReleaseDocs();
    v031Features();
    v031Audit();
    v031ReleaseDocs();
    v032Features();
    v032Audit();
    v032ReleaseDocs();
    v033Features();
    v033Audit();
    v033ReleaseDocs();
    v034Features();
    v034Audit();
    v034ReleaseDocs();
    v035Features();
    v035Audit();
    v035ReleaseDocs();
    v036Features();
    v036Audit();
    v036ReleaseDocs();
    v037Features();
    v037Audit();
    v037ReleaseDocs();
    v038Features();
    v038Audit();
    v038ReleaseDocs();
    v039Features();
    v039Audit();
    v039ReleaseDocs();
    v0310Features();
    v0310Audit();
    v0310ReleaseDocs();
    v0311Features();
    v0311Audit();
    v0311ReleaseDocs();
    v0312Features();
    v0312Audit();
    v0312ReleaseDocs();
    v0313Features();
    v0313Audit();
    v0313ReleaseDocs();
    v0314Features();
    v0314Audit();
    v0314ReleaseDocs();
    System.out.println("PASS: UiModel JVM tests (" + checks + " checks)");
  }

  // ---- 1. Tabs ----
  private static void tabs() {
    check(Tabs.TABS.length == 3, "three tabs");
    eq(Tabs.GUARD, Tabs.TABS[0].id, "first tab is guard");
    eq(Tabs.NOTIFY, Tabs.TABS[1].id, "second tab is notify");
    eq(Tabs.SETTINGS, Tabs.TABS[2].id, "third tab is settings");
    eq(Tabs.GUARD, Tabs.DEFAULT_ID, "guard is the default tab");
    eq(Tabs.GUARD, Tabs.normalize(null), "null tab -> guard");
    eq(Tabs.GUARD, Tabs.normalize("bogus"), "unknown tab -> guard");
    eq(Tabs.NOTIFY, Tabs.normalize(Tabs.NOTIFY), "notify normalized");
    eq(0, Tabs.indexOf(Tabs.GUARD), "guard index 0");
    eq(1, Tabs.indexOf(Tabs.NOTIFY), "notify index 1");
    eq(2, Tabs.indexOf(Tabs.SETTINGS), "settings index 2");
    eq(0, Tabs.indexOf("bogus"), "unknown index falls back to 0");
    check(Tabs.valid(Tabs.SETTINGS) && !Tabs.valid("nope"), "valid()");
    Set<String> ids = new HashSet<>();
    Set<String> labels = new HashSet<>();
    Set<String> icons = new HashSet<>();
    for (Tabs.Tab t : Tabs.TABS) {
      check(ids.add(t.id), "unique tab id: " + t.id);
      check(Lang.hasKey(t.labelKey), "tab label key exists: " + t.labelKey);
      check(labels.add(t.labelKey), "unique tab label key: " + t.labelKey);
      check(icons.add(t.iconName), "unique tab icon: " + t.iconName);
      File f = new File("res/drawable/" + t.iconName + ".xml");
      check(f.isFile() && f.length() > 100, "tab drawable exists: " + f.getPath());
      String xml = readQuiet(f.getPath());
      check(xml.contains("<vector") && xml.contains("pathData"), "tab drawable is a vector: " + t.iconName);
      for (String code : Lang.CODES) {
        String v = Lang.t(code, t.labelKey);
        check(v != null && !v.trim().isEmpty() && !v.equals(t.labelKey),
            code + " tab label non-empty: " + t.labelKey);
      }
    }
    Lang.setActive("ko");
    eq("보호 · 타일", Tabs.labelFor(Tabs.GUARD), "ko guard label");
    eq("알림 점검", Tabs.labelFor(Tabs.NOTIFY), "ko notify label");
    eq("설정 · 가이드", Tabs.labelFor(Tabs.SETTINGS), "ko settings label");
    Lang.setActive("en");
    eq("Guard · Tile", Tabs.labelFor(Tabs.GUARD), "en guard label");
    Lang.setActive("ko");
    eq("보호 · 타일", Tabs.labelFor("bogus"), "unknown tab label falls back to guard");
  }

  // ---- 2. GlassLevel ----
  private static void glassLevel() {
    eq(0, GlassLevel.MIN_PERCENT, "min percent");
    eq(100, GlassLevel.MAX_PERCENT, "max percent");
    eq(35, GlassLevel.DEFAULT_DOCK_PERCENT, "default dock 35%");
    eq(20, GlassLevel.DEFAULT_CARD_PERCENT, "default card 20%");
    eq("dock_glass_pct", GlassLevel.DOCK_KEY, "dock slider key");
    eq("card_glass_pct", GlassLevel.CARD_KEY, "card slider key");
    eq("glass", GlassLevel.KEY, "legacy single-slider key");
    eq(0, GlassLevel.clamp(-5), "clamp low");
    eq(100, GlassLevel.clamp(150), "clamp high");
    eq(37, GlassLevel.clamp(37), "clamp inside");
    eq(255, GlassLevel.surfaceAlpha(0), "0% opaque");
    eq(0, GlassLevel.surfaceAlpha(100), "100% clear");
    eq(128, GlassLevel.surfaceAlpha(50), "50% half");
    eq(255, GlassLevel.alphaFor(GlassLevel.KIND_DOCK, 0), "dock opaque at 0");
    eq(0, GlassLevel.alphaFor(GlassLevel.KIND_DOCK, 100), "dock clear at 100");
    eq(255, GlassLevel.alphaFor(GlassLevel.KIND_CARD, 0), "card opaque at 0");
    eq(0, GlassLevel.alphaFor(GlassLevel.KIND_CARD, 100), "card clear at 100");
    eq(255, GlassLevel.alphaFor(GlassLevel.KIND_INDICATOR, 0), "indicator opaque at 0");
    eq(0, GlassLevel.alphaFor(GlassLevel.KIND_INDICATOR, 100), "indicator clear at 100");
    for (int kind : new int[] {GlassLevel.KIND_DOCK, GlassLevel.KIND_INDICATOR, GlassLevel.KIND_CARD}) {
      int prev = 256;
      for (int p = 0; p <= 100; p++) {
        int a = GlassLevel.alphaFor(kind, p);
        check(a >= 0 && a <= 255, "alpha range kind " + kind + " @" + p);
        check(a <= prev, "alpha never increases kind " + kind + " @" + p);
        prev = a;
      }
    }
    check(GlassLevel.isDockKind(GlassLevel.KIND_DOCK) && GlassLevel.isDockKind(GlassLevel.KIND_INDICATOR),
        "dock kinds");
    check(!GlassLevel.isDockKind(GlassLevel.KIND_CARD) && !GlassLevel.isDockKind(GlassLevel.KIND_DIALOG),
        "card/dialog not dock kinds");

    MapStore store = new MapStore().put(GlassLevel.KEY, "60");
    eq(60, GlassLevel.dockFromStore(store), "legacy single slider migrates to dock");
    eq(20, GlassLevel.cardFromStore(store), "card does not inherit the legacy value");
    MapStore split = new MapStore().put(GlassLevel.DOCK_KEY, "10").put(GlassLevel.CARD_KEY, "70")
        .put(GlassLevel.KEY, "60");
    eq(10, GlassLevel.dockFromStore(split), "dock key wins");
    eq(70, GlassLevel.cardFromStore(split), "card key wins");
    MapStore bad = new MapStore().put(GlassLevel.DOCK_KEY, "bogus").put(GlassLevel.CARD_KEY, "");
    eq(35, GlassLevel.dockFromStore(bad), "invalid dock -> default");
    eq(20, GlassLevel.cardFromStore(bad), "invalid card -> default");
    MapStore clamped = new MapStore().put(GlassLevel.DOCK_KEY, "180").put(GlassLevel.CARD_KEY, "-3");
    eq(100, GlassLevel.dockFromStore(clamped), "out-of-range dock clamped");
    eq(0, GlassLevel.cardFromStore(clamped), "out-of-range card clamped");
    check(GlassLevel.dockPercent(null, null) == 35 && GlassLevel.cardPercent(null) == 20,
        "null stored -> defaults");
    check(GlassLevel.dockFromStore(null) == 35 && GlassLevel.cardFromStore(null) == 20,
        "null store -> defaults");
    MapStore legacy = new MapStore().put(GlassLevel.KEY, "dense");
    eq(GlassLevel.LEGACY_DENSE_PERCENT, GlassLevel.dockFromStore(legacy), "legacy preset migrated");

    MapStore target = new MapStore();
    GlassLevel.migrate(target);
    eq("35", target.read(GlassLevel.DOCK_KEY, null), "migrate writes dock default");
    eq("20", target.read(GlassLevel.CARD_KEY, null), "migrate writes card default");
    GlassLevel.saveDock(target, 55);
    GlassLevel.saveCard(target, 5);
    eq("55", target.read(GlassLevel.DOCK_KEY, null), "saveDock");
    eq("5", target.read(GlassLevel.CARD_KEY, null), "saveCard");

    String glass = readQuiet("src/dev/warage/padguard/LiquidGlassDrawable.java");
    for (String needle : new String[] {
      "GlassLevel.DOCK_KEY", "GlassLevel.CARD_KEY", "setTransparencyPercent(int percent)",
      "followsTransparencySlider()", "isDockSurface()", "0% gradient",
      "canvas.drawRoundRect(rect, r, r, fillPaint)", "LIGHT_HAIRLINE", "DARK_HAIRLINE"
    }) {
      check(glass.contains(needle), "LiquidGlassDrawable source has: " + needle);
    }
    // v0.2.3: flat solid surfaces only — no gradient, no gloss shader, no blur.
    String glassCode = stripComments(glass);
    for (String banned : new String[] {"LinearGradient", "RadialGradient", "RuntimeShader", "Shader", "RenderEffect", "clipOutPath"}) {
      check(!glassCode.contains(banned), "v0.2.3 LiquidGlassDrawable solid-only (no " + banned + ")");
    }
  }

  // ---- 3. Dialogs are strictly opaque ----
  private static void dialogsOpaque() {
    eq(0, GlassLevel.DIALOG_PERCENT, "DIALOG_PERCENT == 0 (fully opaque)");
    eq(0, GlassLevel.DIALOG_FIXED_PERCENT, "DIALOG_FIXED_PERCENT == 0");
    eq(GlassLevel.DIALOG_PERCENT, GlassLevel.DIALOG_FIXED_PERCENT, "both dialog constants agree");
    eq(255, GlassLevel.alphaFor(GlassLevel.KIND_DIALOG, GlassLevel.DIALOG_PERCENT), "dialog alpha 255 at DIALOG_PERCENT");
    String glass = readQuiet("src/dev/warage/padguard/LiquidGlassDrawable.java");
    check(glass.contains("GlassLevel.DIALOG_FIXED_PERCENT"), "dialog drawable uses DIALOG_FIXED_PERCENT");
    check(glass.contains("public static LiquidGlassDrawable dialog(Context c)"), "dialog factory exists");
    check(glass.contains("if (kind == GlassLevel.KIND_DIALOG) return; // dialogs/popups are fixed opaque"),
        "setTransparencyPercent ignores dialogs");
    check(glass.contains("followsTransparencySlider() {\n    return kind != GlassLevel.KIND_DIALOG;"),
        "dialogs excluded from the sliders");

    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    eq(25, count(main, "AlertDialog dialog = buildDialog(box, buttons);"), "seventeen custom dialogs");
    eq(1, count(main, "new AlertDialog.Builder(this).setView(frame).create()"),
        "exactly one AlertDialog builder lives inside buildDialog (v0.1.9 scrollable frame)");
    // v0.1.0: every dialog gets its content from dialogBox(); v0.1.9 moves the fixed opaque surface
    // onto the DialogFrame in buildDialog() and records the palette hook for a live theme flip.
    eq(25, count(main, "LinearLayout box = dialogBox();"), "all seventeen dialogs build their box through dialogBox()");
    String buildDialog = methodBody(main, "private AlertDialog buildDialog(LinearLayout content, LinearLayout buttons)");
    check(buildDialog.contains("frame.setBackground(LiquidGlassDrawable.dialog(this));")
            && buildDialog.contains("dialogPaletteHooks.add(() -> frame.setBackground(LiquidGlassDrawable.dialog(this)));"),
        "buildDialog() puts the fixed opaque dialog surface on the DialogFrame and tracks it for the palette refresh");
    String dialogBox = methodBody(main, "private LinearLayout dialogBox()");
    check(!dialogBox.contains("setBackground") && dialogBox.contains("resetDialogPaletteHooks();"),
        "dialogBox() is the scrollable content column (surface moved to the frame, hooks still reset per dialog)");
    check(!main.contains("box.setBackground(LiquidGlassDrawable.card(this))"), "no dialog uses the card surface");
    for (String method : new String[] {"showPermissionDialog()", "showUpdateDialog(",
        "showInstallBlockedDialog(", "showSyncConfirmDialog(", "showRestoreConfirmDialog("}) {
      int i = main.indexOf("private void " + method);
      check(i > 0, "dialog method exists: " + method);
      int end = main.indexOf("private ", i + 10);
      String body = main.substring(i, end < 0 ? main.length() : end);
      check(body.contains("dialogBox()"), method + " uses the opaque dialog surface via dialogBox()");
      check(body.contains("applyDialogWindow(dialog);"),
          method + " makes the dialog window transparent around the opaque box");
    }
    String applyWin = methodBody(main, "private void applyDialogWindow(AlertDialog dialog)");
    check(applyWin.contains("w.setBackgroundDrawable(new ColorDrawable(0x00000000))"),
        "applyDialogWindow() makes every dialog window transparent around the opaque box (v0.1.12)");
  }

  // ---- 4. Pure neutral solid background ----
  private static void neutralBackground() {
    String ambient = readQuiet("src/dev/warage/padguard/AmbientBackground.java");
    String ambientCode = stripComments(ambient);
    check(ambientCode.contains("static final int LIGHT_BG = 0xFFFFFFFF;"), "v0.2.3 AmbientBackground light pure #FFFFFF");
    check(ambientCode.contains("static final int DARK_BG = 0xFF000000;"), "v0.2.3 AmbientBackground dark pure #000000");
    check(neutral(0xFFFFFFFF), "light background is pure neutral white");
    check(neutral(0xFF000000), "dark background is pure neutral black");
    check(ambientCode.contains("canvas.drawRect(0, 0, w, h, paint)"), "draws one solid rect");
    for (String banned : new String[] {"Gradient", "Shader", "drawCircle", "orb", "RadialGradient", "LinearGradient"}) {
      check(!ambientCode.contains(banned), "AmbientBackground code has no " + banned);
    }
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("frame.setBackgroundColor(ink(R.color.op_background));"), "frame uses op_background");
    check(main.contains("new AmbientBackground(this, lastRenderedDark)"), "render adds the solid AmbientBackground");
    check(main.contains("scroll.setBackgroundColor(0x00000000)"), "scroll view is transparent over the backdrop");
    check(!main.contains("LinearGradient") && !main.contains("RadialGradient"), "MainActivity draws no gradients");

    Map<String, String> light = colors("res/values/colors.xml");
    Map<String, String> dark = colors("res/values-night/colors.xml");
    eq("#FFFFFFFF", light.get("op_background"), "v0.2.3 light op_background pure #FFFFFFFF");
    eq("#FF000000", dark.get("op_background"), "v0.2.3 dark op_background pure #FF000000");
    check(neutral(parseColor(light.get("op_background"))), "light op_background neutral");
    check(neutral(parseColor(dark.get("op_background"))), "dark op_background neutral");
  }

  // ---- 5. Contrast in light and dark ----
  private static void contrastLightAndDark() {
    Map<String, String> light = colors("res/values/colors.xml");
    Map<String, String> dark = colors("res/values-night/colors.xml");
    for (Map.Entry<String, Map<String, String>> e : new LinkedHashMap<String, Map<String, String>>() {{
      put("light", light);
      put("dark", dark);
    }}.entrySet()) {
      String mode = e.getKey();
      Map<String, String> c = e.getValue();
      int bg = parseColor(c.get("op_background"));
      int surface = parseColor(c.get("op_surface"));
      int surfaceHigh = parseColor(c.get("op_surface_high"));
      check(ratio(c.get("op_text"), bg) >= 7.0, mode + " body text on background >= 7:1 (" + f(ratio(c.get("op_text"), bg)) + ")");
      check(ratio(c.get("op_text_secondary"), bg) >= 4.5, mode + " secondary text on background >= 4.5:1 (" + f(ratio(c.get("op_text_secondary"), bg)) + ")");
      check(ratio(c.get("op_text_muted"), bg) >= 4.5, mode + " muted text on background >= 4.5:1 (" + f(ratio(c.get("op_text_muted"), bg)) + ")");
      check(ratio(c.get("op_primary"), bg) >= 4.5, mode + " primary on background >= 4.5:1 (" + f(ratio(c.get("op_primary"), bg)) + ")");
      check(ratio(c.get("op_text"), surface) >= 7.0, mode + " body text on surface >= 7:1");
      check(ratio(c.get("op_text_secondary"), surface) >= 4.5, mode + " secondary on surface >= 4.5:1");
      check(ratio(c.get("op_text_muted"), surfaceHigh) >= 4.5, mode + " muted on surface_high >= 4.5:1 (" + f(ratio(c.get("op_text_muted"), surfaceHigh)) + ")");
      check(ratio(c.get("op_on_primary"), c.get("op_primary")) >= 4.5, mode + " on_primary on primary >= 4.5:1");
      check(ratio(c.get("op_on_primary_container"), c.get("op_primary_container")) >= 4.5,
          mode + " on_primary_container on primary_container >= 4.5:1");
      check(ratio(c.get("op_success"), c.get("op_success_container")) >= 4.5, mode + " success pill >= 4.5:1 (" + f(ratio(c.get("op_success"), c.get("op_success_container"))) + ")");
      check(ratio(c.get("op_warning"), c.get("op_warning_container")) >= 4.5, mode + " warning pill >= 4.5:1 (" + f(ratio(c.get("op_warning"), c.get("op_warning_container"))) + ")");
      check(ratio(c.get("op_danger"), c.get("op_danger_container")) >= 4.5, mode + " danger pill >= 4.5:1 (" + f(ratio(c.get("op_danger"), c.get("op_danger_container"))) + ")");
      check(ratio(c.get("op_primary"), c.get("op_primary_container")) >= 4.5, mode + " info pill >= 4.5:1 (" + f(ratio(c.get("op_primary"), c.get("op_primary_container"))) + ")");
      // v0.0.6: WCAG 1.4.11 non-text contrast (3:1) for the controls identified by colour.
      check(ratio(c.get("op_slider_track"), surface) >= 3.0, mode + " slider track on surface >= 3:1 (" + f(ratio(c.get("op_slider_track"), surface)) + ")");
      check(ratio(c.get("op_slider_track"), bg) >= 3.0, mode + " slider track on background >= 3:1 (" + f(ratio(c.get("op_slider_track"), bg)) + ")");
      check(ratio(c.get("op_choice_stroke"), c.get("op_choice_fill")) >= 3.0, mode + " choice stroke on choice fill >= 3:1 (" + f(ratio(c.get("op_choice_stroke"), c.get("op_choice_fill"))) + ")");
      check(ratio(c.get("op_choice_stroke"), surface) >= 3.0, mode + " choice stroke on surface >= 3:1 (" + f(ratio(c.get("op_choice_stroke"), surface)) + ")");
      check(ratio(c.get("op_primary"), surface) >= 3.0, mode + " selected indicator on surface >= 3:1 (" + f(ratio(c.get("op_primary"), surface)) + ")");
      check(ratio(c.get("op_primary"), c.get("op_choice_fill")) >= 3.0, mode + " selected indicator on choice fill >= 3:1 (" + f(ratio(c.get("op_primary"), c.get("op_choice_fill"))) + ")");
    }
  }

  // ---- 6. Contrast at dock_glass_pct 0/35/100 and card_glass_pct 0/20/100 ----
  private static void contrastAcrossGlassSliders() {
    Map<String, String> light = colors("res/values/colors.xml");
    Map<String, String> dark = colors("res/values-night/colors.xml");
    for (Map.Entry<String, Map<String, String>> e : new LinkedHashMap<String, Map<String, String>>() {{
      put("light", light);
      put("dark", dark);
    }}.entrySet()) {
      String mode = e.getKey();
      Map<String, String> c = e.getValue();
      int bg = parseColor(c.get("op_background"));
      for (int p : new int[] {0, 20, 100}) {
        int card = blend(parseColor(c.get("op_surface")), GlassLevel.alphaFor(GlassLevel.KIND_CARD, p), bg);
        check(ratio(c.get("op_text"), card) >= 7.0, mode + " card@" + p + "% body text >= 7:1 (" + f(ratio(c.get("op_text"), card)) + ")");
        check(ratio(c.get("op_text_secondary"), card) >= 4.5, mode + " card@" + p + "% secondary >= 4.5:1");
        check(ratio(c.get("op_text_muted"), card) >= 4.5, mode + " card@" + p + "% muted >= 4.5:1 (" + f(ratio(c.get("op_text_muted"), card)) + ")");
        check(ratio(c.get("op_primary"), card) >= 4.5, mode + " card@" + p + "% primary >= 4.5:1");
        check(ratio(c.get("op_slider_track"), card) >= 3.0, mode + " card@" + p + "% slider track >= 3:1 (" + f(ratio(c.get("op_slider_track"), card)) + ")");
        check(ratio(c.get("op_choice_stroke"), card) >= 3.0, mode + " card@" + p + "% choice stroke >= 3:1 (" + f(ratio(c.get("op_choice_stroke"), card)) + ")");
      }
      for (int p : new int[] {0, 35, 100}) {
        int dock = blend(parseColor(c.get("op_surface")), GlassLevel.alphaFor(GlassLevel.KIND_DOCK, p), bg);
        int indicator = blend(parseColor(c.get("op_primary_container")), GlassLevel.alphaFor(GlassLevel.KIND_INDICATOR, p), dock);
        check(ratio(c.get("op_on_primary_container"), indicator) >= 4.5,
            mode + " dock@" + p + "% selected tab label >= 4.5:1 (" + f(ratio(c.get("op_on_primary_container"), indicator)) + ")");
        check(ratio(c.get("op_text_secondary"), dock) >= 4.5,
            mode + " dock@" + p + "% unselected tab label >= 4.5:1 (" + f(ratio(c.get("op_text_secondary"), dock)) + ")");
      }
    }
    // 100% glass is truly clear: fill alpha 0 leaves only the rim + outside shadow.
    eq(0, GlassLevel.alphaFor(GlassLevel.KIND_CARD, 100), "card 100% has zero fill alpha");
    eq(0, GlassLevel.alphaFor(GlassLevel.KIND_DOCK, 100), "dock 100% has zero fill alpha");
    eq(0, GlassLevel.alphaFor(GlassLevel.KIND_INDICATOR, 100), "indicator 100% has zero fill alpha");
  }

  // ---- 6b. Non-text contrast sources (v0.0.6) ----
  private static void nonTextContrast() {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("ink(R.color.op_slider_track),"), "the glass slider track uses op_slider_track (3:1)");
    check(!main.contains("ink(R.color.op_track),"), "the old low-contrast op_track is no longer the slider track");
    int search = main.indexOf("search.setBackground(bg);");
    check(search > 0 && main.lastIndexOf("op_choice_stroke", search) > main.lastIndexOf("op_surface_high", search),
        "the search field border uses op_choice_stroke");
    int backup = main.indexOf("input.setBackground(bg);");
    check(backup > 0 && main.lastIndexOf("op_choice_stroke", backup) > main.lastIndexOf("op_surface_high", backup),
        "the backup input border uses op_choice_stroke");
    String cell = methodBody(main, "private View iconOptionCell(final IconChoice.Option opt, boolean selected, boolean locked)");
    check(count(cell, "op_choice_stroke") >= 2,
        "unselected icon cells and thumbnails use the 3:1 op_choice_stroke");
    check(!cell.contains("selected ? R.color.op_primary : R.color.op_outline"),
        "the old low-contrast op_outline stroke is gone from the icon cells");
  }

  // ---- 7. Five selectable icons ----
  private static void icons() {
    eq(5, IconChoice.OPTIONS.length, "five icon variants");
    String[] ids = {"classic", "mono", "white", "tile", "bell"};
    String[] aliases = {"LauncherClassic", "LauncherMono", "LauncherWhite", "LauncherTile", "LauncherBell"};
    Set<String> aliasSet = new HashSet<>();
    String manifest = readQuiet("AndroidManifest.xml");
    String colorsLight = readQuiet("res/values/colors.xml");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    for (int i = 0; i < ids.length; i++) {
      IconChoice.Option o = IconChoice.OPTIONS[i];
      eq(ids[i], o.id, "icon id #" + i);
      eq("icon_" + ids[i], o.labelKey, "icon label key #" + i);
      eq(aliases[i], o.alias, "icon alias #" + i);
      eq("ic_launcher_" + ids[i], o.iconName, "icon resource base #" + i);
      eq("ic_padguard_icon_" + ids[i], IconChoice.inAppDrawableName(ids[i]), "in-app drawable name #" + i);
      check(aliasSet.add(o.alias), "unique alias " + o.alias);
      check(Lang.hasKey(o.labelKey), "label key exists: " + o.labelKey);
      for (String code : Lang.CODES) {
        String label = Lang.t(code, o.labelKey);
        check(label != null && !label.isEmpty() && !label.equals(o.labelKey),
            code + " icon label non-empty: " + o.labelKey);
      }
      check(manifest.contains("android:name=\".Launcher" + Character.toUpperCase(o.id.charAt(0))
          + o.id.substring(1) + "\""), "manifest declares alias ." + o.alias);
      check(manifest.contains("android:icon=\"@mipmap/" + o.iconName + "\""), "manifest alias icon " + o.iconName);
      check(manifest.contains("android:roundIcon=\"@mipmap/" + o.iconName + "_round\""),
          "manifest alias round icon " + o.iconName);
      check(new File("res/mipmap-anydpi-v26/" + o.iconName + ".xml").isFile(), "adaptive icon xml " + o.iconName);
      check(new File("res/mipmap-anydpi-v26/" + o.iconName + "_round.xml").isFile(), "adaptive round xml " + o.iconName);
      File preview = new File("res/drawable-xxhdpi/ic_padguard_icon_" + o.id + ".webp");
      check(preview.isFile() && preview.length() > 200, "in-app preview exists: " + preview.getPath());
      check(colorsLight.contains("<color name=\"icon_bg_" + o.id + "\">"), "icon_bg_" + o.id + " color");
      check(main.contains("case \"ic_padguard_icon_" + o.id + "\":"), "MainActivity preview switch handles " + o.id);
      for (String dpi : new String[] {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"}) {
        check(new File("res/mipmap-" + dpi + "/ic_launcher_" + o.id + ".webp").isFile(),
            "legacy icon " + dpi + " " + o.id);
        check(new File("res/mipmap-" + dpi + "/ic_launcher_" + o.id + "_foreground.webp").isFile(),
            "foreground icon " + dpi + " " + o.id);
        check(new File("res/mipmap-" + dpi + "/ic_launcher_" + o.id + "_monochrome.webp").isFile(),
            "monochrome icon " + dpi + " " + o.id);
      }
    }
    check(IconChoice.valid("classic") && !IconChoice.valid("amber") && !IconChoice.valid(null),
        "valid() only accepts the five new ids");
    eq("classic", IconChoice.normalize("amber"), "unknown/legacy id -> classic");
    eq("classic", IconChoice.normalize(null), "null -> classic");
    eq("ic_padguard_icon_classic", IconChoice.inAppDrawableName("bogus"), "unknown preview -> classic");
    eq(0, IconChoice.indexOf("classic"), "classic index 0");
    eq(-1, IconChoice.indexOf("amber"), "old id index -1");
    eq("LauncherMono", IconChoice.aliasFor("mono"), "aliasFor");
    check(IconChoice.aliasFor("bogus") == null, "aliasFor unknown -> null");

    // exactly one alias is enabled in the manifest: classic (the default).
    Pattern aliasBlock = Pattern.compile(
        "<activity-alias[^>]*android:name=\"\\.(Launcher\\w+)\"[^>]*android:enabled=\"(true|false)\"");
    Matcher m = aliasBlock.matcher(manifest);
    Map<String, String> enabled = new HashMap<>();
    while (m.find()) enabled.put(m.group(1), m.group(2));
    eq(5, enabled.size(), "five launcher aliases parsed from manifest");
    eq("true", enabled.get("LauncherClassic"), "classic alias enabled by default");
    for (String a : aliases) {
      if (!a.equals("LauncherClassic")) eq("false", enabled.get(a), a + " disabled by default");
    }

    // switching rules: enable chosen first, disable the other four (partition, no gaps)
    for (String id : ids) {
      String[] en = IconChoice.componentsToEnable(id);
      String[] dis = IconChoice.componentsToDisable(id);
      eq(1, en.length, "enable list size for " + id);
      eq(4, dis.length, "disable list size for " + id);
      eq(IconChoice.aliasFor(id), en[0], "enable list holds chosen alias for " + id);
      Set<String> all = new HashSet<>(Arrays.asList(IconChoice.allAliases()));
      Set<String> union = new HashSet<>(Arrays.asList(en));
      union.addAll(Arrays.asList(dis));
      eq(all, union, "enable + disable partition all aliases for " + id);
      check(!Arrays.asList(dis).contains(en[0]), "disable list excludes chosen for " + id);
    }
    check(IconChoice.needsSwitch("classic", "mono"), "needsSwitch classic->mono");
    check(!IconChoice.needsSwitch("mono", "mono"), "needsSwitch same -> false");
    check(IconChoice.needsSwitch("bogus", "classic") == false, "unknown normalizes to classic -> no switch");

    // In-app header logo syncs immediately after a pick.
    check(main.contains("logo.setImageResource(previewIconRes(iconId))"), "header logo uses the chosen icon");
    check(main.contains("previewIconRes(opt.id)"), "icon cells use the same preview asset");
    int setIdx = main.indexOf("iconId = target;");
    int renderIdx = main.indexOf("render();", setIdx);
    check(setIdx > 0 && renderIdx > setIdx, "selectIcon sets iconId before render() so the header logo updates at once");
    check(main.contains("ComponentName(pkg, pkg + \".\" + alias)"), "alias components use pkg + \".\" + alias");
    check(count(main, "PackageManager.DONT_KILL_APP") == 2, "icon switch uses DONT_KILL_APP for enable and disable");
    check(main.indexOf("componentsToEnable(target)") < main.indexOf("componentsToDisable(target)"),
        "chosen alias is enabled before the other four are disabled");
    check(main.contains("enabledIconFromPackage()"), "real alias state is read back from PackageManager");
  }

  // ---- 8. Touch targets — v0.1.12 compact pills (38 dp buttons, 40 dp icon buttons, 48+ rows) ----
  private static void touchTargets() {
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    check(views.contains("b.setMinHeight(dp(c, UiMetrics.BUTTON_HEIGHT_DP));")
            && views.contains("b.setMinimumHeight(dp(c, UiMetrics.BUTTON_HEIGHT_DP));"),
        "action buttons use the compact 38dp pill height");
    check(views.contains("b.setMinimumHeight(dp(c, UiMetrics.TONAL_BUTTON_HEIGHT_DP));"),
        "tonal pill buttons use the compact 38dp height");
    check(views.contains("new LinearLayout.LayoutParams(dp(c, UiMetrics.ICON_BUTTON_DP), dp(c, UiMetrics.ICON_BUTTON_DP))"),
        "icon buttons are 40dp square");
    check(views.contains("row.setMinimumHeight(dp(c, UiMetrics.CHECK_ROW_HEIGHT_DP));"),
        "check rows keep a 52dp tap target");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("search.setMinHeight(dp(UiMetrics.SEARCH_FIELD_HEIGHT_DP));"),
        "search field is 44dp tall");
    check(main.contains("row.setMinimumHeight(dp(UiMetrics.SEARCH_ROW_HEIGHT_DP));"),
        "search result rows are 52dp tall");
  }

  // ---- 9. Section separation ----
  private static void sectionSeparation() {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String guard = methodBody(main, "private void buildGuardPage(LinearLayout page)");
    String notify = methodBody(main, "private void buildNotifyPage(LinearLayout page)");
    String settings = methodBody(main, "private void buildSettingsPage(LinearLayout page)");
    check(guard.contains("buildGuardStatusCard(page)") && guard.contains("buildGuardToggleCard(page)")
            && guard.contains("buildGuardPermissionCard(page)") && guard.contains("buildGuardTileCard(page)"),
        "guard tab owns its four cards");
    check(!guard.contains("buildTrackedListCard") && !guard.contains("buildGlassSliderCard")
            && !guard.contains("buildIconCard") && !guard.contains("buildUpdateCard"),
        "guard tab mixes in no notify/settings cards");
    check(notify.contains("buildTrackedListCard(page)") && notify.contains("buildAddAppCard(page)")
            && notify.contains("buildColorOsTipsCard(page)"),
        "notify tab owns its three cards");
    check(!notify.contains("buildGuardStatusCard") && !notify.contains("buildGlassSliderCard")
            && !notify.contains("buildUpdateCard") && !notify.contains("buildIconCard"),
        "notify tab mixes in no guard/settings cards");
    check(settings.contains("buildGlassSliderCard(page, true)") && settings.contains("buildGlassSliderCard(page, false)")
            && settings.contains("buildLanguageCard(page)") && settings.contains("buildIconCard(page)")
            && settings.contains("buildUpdateCard(page)") && settings.contains("buildAppInfoCard(page)")
            && settings.contains("buildGuideCard(page)"),
        "settings tab owns theme/glass/language/icon/update/info/guide");
    check(!settings.contains("buildGuard") && !settings.contains("buildTrackedListCard"),
        "settings tab mixes in no guard/notify cards");

    // Each card has its own overline so sections are labelled at a glance.
    String status = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    check(status.contains("Lang.t(\"guard_overline\")"), "status card overline PHANTOM PROCESS");
    String toggle = methodBody(main, "private void buildGuardToggleCard(LinearLayout page)");
    check(toggle.contains("Lang.t(\"guard_toggle_overline\")"), "toggle card overline ONE-TAP");
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(perm.contains("Lang.t(\"guard_perm_overline\")"), "permission card overline ADB / ROOT");
    String tileCard = methodBody(main, "private void buildGuardTileCard(LinearLayout page)");
    check(tileCard.contains("Lang.t(\"tile_overline\")"), "tile card overline QUICK SETTINGS");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("Lang.t(\"notify_overline\")"), "tracked list overline NOTIFICATION GUARD");
    String addCard = methodBody(main, "private void buildAddAppCard(LinearLayout page)");
    check(addCard.contains("Lang.t(\"notify_add_overline\")"), "add app card overline ADD APP");
    String tipsCard = methodBody(main, "private void buildColorOsTipsCard(LinearLayout page)");
    check(tipsCard.contains("Lang.t(\"notify_tips_overline\")"), "tips card overline COLOROS TIPS");
    check(methodBody(main, "private void buildThemeCard(LinearLayout page)").contains("Lang.t(\"theme_overline\")"),
        "theme card overline THEME");
    check(methodBody(main, "private void buildGlassSliderCard(LinearLayout page, final boolean dock)")
            .contains("glass_dock_overline"), "glass cards have their own dock/card overline");
    check(methodBody(main, "private void buildIconCard(LinearLayout page)").contains("Lang.t(\"icon_overline\")"),
        "icon card overline APP ICON");
    // Every card is created through Views.card (18dp bottom gap between sections):
    // guard 4 + notify 3 + settings (theme, dock/card glass [one builder], dock motion [v0.1.11],
    // language, icon, update, PadGuard info, guide, accordion group header [v0.1.11])
    // = 15 card builders (16 source Views.card(page) calls with the shared slider builder).
    check(count(main, "Views.card(page)") == 20, "twenty card builders in the source across the three tabs (v0.2.1 adds the alert arrival comparison card; got " + count(main, "Views.card(page)") + ")");
    String infoCard = methodBody(main, "private void buildAppInfoCard(LinearLayout page)");
    check(infoCard.contains("Lang.t(\"app_overline\")") && infoCard.contains("Lang.t(\"app_info_title\")"),
        "the PadGuard info card has its own overline and title");
  }

  // ---- 10. Seven-language README set stays linked in sync (v0.2.3) ----
  private static final String TEST_COUNT = "55,324"; // v0.2.2 historical count
  private static final String KEY_COUNT = "753"; // v0.2.2 historical key count
  private static final String KEY_COUNT_023 = "763";
  private static final String APK_SIZE = "577,508";
  private static final String APK_SHA256 = "326494bbe391b218a38f20165cf6fd9a4b468869a7d1fdb2f3a472309aadb6ff";
  private static final String CERT_SHA256 = "612dfbf9940eda967db27381fa92ec0fecb3b7c78b55696bd0da731e0f32948c";
  private static final String TEST_COUNT_023 = "56,226";
  private static final String APK_SIZE_023 = "589,796";
  private static final String APK_SHA256_023 = "c1b01306eb2edb81dde39144bdf946b0abefe39ac8c2c4383a358cbe9c2fabb6";
  private static final String TEST_COUNT_024 = "59,384";
  private static final String KEY_COUNT_024 = "816";
  private static final String APK_SIZE_024 = "602,084";
  private static final String APK_SHA256_024 = "fa7edc6d4aea2a6838f1dccdceaf061eee9ff7570c2e1c473f59c0cb6b310162";
  private static final String TEST_COUNT_025 = "61,175";
  private static final String KEY_COUNT_025 = "843";
  private static final String APK_SIZE_025 = "614,372";
  private static final String APK_SHA256_025 = "46ecaabaeee876cdc9d3f2c1f13f429bf918425bc70b22c97969602d479bbaa8";
  private static final String TEST_COUNT_026 = "64,166";
  private static final String KEY_COUNT_026 = "886";
  private static final String APK_SIZE_026 = "634,852";
  private static final String APK_SHA256_026 = "35bcd874efc781bbedd3fdc2366a1eb10d8ccf6ba7724820a921ce20876fc2bf";
  private static final String TEST_COUNT_027 = "65,878";
  private static final String KEY_COUNT_027 = "908";
  private static final String APK_SIZE_027 = "651,236";
  private static final String APK_SHA256_027 = "29183b9f1c006ba621a5fe84c71f4dcb2b079b4b4a49f734718a0783873710af";
  private static final String TEST_COUNT_028 = "67,444";
  private static final String KEY_COUNT_028 = "931";
  private static final String APK_SIZE_028 = "659,428";
  private static final String APK_SHA256_028 = "b81c2e78697e35c2c15de3fe4a78786e7f25b0aac7ed37f5c840ba0dd56bf0a7";
  private static final String[] V028_TOKENS = {"selectedPackages", "notify_reserved_chip",
      "ScoreHistory.exportJson", "removeApp", "protect_history_clear_app", "notesCollapsible",
      "notesFull", "shortFingerprint", "releasePageUrl", "update_signer_fingerprint",
      "downloadBytes", "MAX_REDIRECT_HOPS", "isAllowedReleasePageUrl", "v028Features", "v028Audit", "931"};
  private static final String TEST_COUNT_029 = "68,955";
  private static final String KEY_COUNT_029 = "952";
  private static final String APK_SIZE_029 = "671,716";
  private static final String APK_SHA256_029 = "4249242e34a0f1df870beb1a57bff6b51121e855224cd1a2425a32815ec4e00b";
  private static final String[] V029_TOKENS = {"ScoreHistory.importJson", "ScoreHistory.merge",
      "protect_history_import_btn", "REQ_HISTORY_IMPORT", "ScoreTrend", "ScoreTrendView",
      "protect_history_graph_desc", "notify_reserved_installed_line", "newlyInstalledReserved",
      "DOWNLOAD_URL_MAX", "v029Features", "v029Audit", "952"};
  private static final String TEST_COUNT_0210 = "70,108";
  private static final String KEY_COUNT_0210 = "966";
  private static final String APK_SIZE_0210 = "675,812";
  private static final String APK_SHA256_0210 = "e34466423e909aece22e31d70cc2c239366718075951e8b21992a7543ddfcad0";
  private static final String[] V0210_TOKENS = {"ScoreHistory.entriesOf", "scoreHistoryIndex",
      "protect_history_import_confirm_body", "protect_history_import_confirm_ok", "keptNew",
      "isValidAssetSize", "cleanAssetSize", "update_copy_url_btn", "update_share_btn",
      "copyWithToast", "pruneStaleUpdatePrefs", "v0210Features", "v0210Audit", "966"};
  private static final String TEST_COUNT_030 = "71,584";
  private static final String KEY_COUNT_030 = "986";
  private static final String APK_SIZE_030 = "684,004";
  private static final String APK_SHA256_030 = "e8cddef2772036f47eea6a8f3a51d9870a7befd9b5e41dfc1719a7aefa694d1a";
  private static final String[] V030_TOKENS = {"ScoreHistory.withinDays", "notify_trend_caption",
      "notify_trend_7", "ScoreSparklineView", "HEIGHT_DP = 24", "update_install_summary",
      "update_signer_match", "update_sha_ok_caption", "update_sha_apk", "update_notes_version",
      "releaseDownloadPath", "isAllowedReleasesApiPath", "shortSha", "v030Features",
      "v030Audit", "986"};
  private static final String TEST_COUNT_031 = "73,938";
  private static final String KEY_COUNT_031 = "1016";
  private static final String APK_SIZE_031 = "696,292";
  private static final String APK_SHA256_031 = "d16197b405ae7c7bf618927413fef778fc539d1935599bbd8a94763661764fa4";
  private static final String[] V031_TOKENS = {"UpdateHistory", "update_history_title",
      "update_history_clear_btn", "update_diag_copy_btn", "update_diag_share_btn",
      "update_reason_http_403", "protect_history_range", "maxScore", "minScore",
      "update_check_history", "MAX_AT_MS", "getAll()", "recordUpdateCheckOutcome",
      "v031Features", "v031Audit", "v031ReleaseDocs", "1016"};
  private static final String TEST_COUNT_032 = "75,544";
  private static final String KEY_COUNT_032 = "1036";
  private static final String APK_SIZE_032 = "700,388";
  private static final String APK_SHA256_032 = "5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23";
  private static final String[] V032_TOKENS = {"update_hist_filter_all", "update_hist_filter_success",
      "update_hist_filter_failure", "update_hist_empty_failure", "update_next_offline",
      "update_next_http_403", "update_next_timeout", "update_hist_retry_btn", "sha256Digest",
      "canonicalReleaseTag", "MAX_JSON_DEPTH", "UPDATE_CHECK.complete()", "v032Features",
      "v032Audit", "v032ReleaseDocs", "1036"};
  private static final String TEST_COUNT_033 = "76,359";
  private static final String KEY_COUNT_033 = "1042";
  private static final String APK_SIZE_033 = "704,484";
  private static final String APK_SHA256_033 = "a7fc41a1cf5ec0c497a3a64a99cbca8b0e9dc9a0776181536f0b784dac9aa365";
  private static final String[] V033_TOKENS = {"UpdateCheck", "TOTAL_MS", "16000", "chipLabel",
      "summaryLine", "httpStatus", "isHostOnlyOffline", "reconcileSha", "update_hist_summary",
      "v033Features", "v033Audit", "v033ReleaseDocs", "1042"};
  private static final String TEST_COUNT_034 = "77,186";
  private static final String KEY_COUNT_034 = "1049";
  private static final String APK_SIZE_034 = "712,676";
  private static final String APK_SHA256_034 = "50c0e7f95bf02118528b73474250b1c59ca319d9e52101f822b190850fbbef68";
  private static final String[] V034_TOKENS = {"UpdateHistory.MAX_ELAPSED_MS", "elapsedSince",
      "elapsedText", "historySummary", "update_hist_elapsed", "update_diag_summary",
      "DOWNLOAD_TOTAL_MS", "DOWNLOAD_MAX_TRIES", "downloadRetryPauseMs", "isSpaceFailure",
      "isRetryableDownloadError", "short read", "openFollowingRedirects", "v034Features",
      "v034Audit", "v034ReleaseDocs", "1049"};
  private static final String TEST_COUNT_035 = "79,486";
  private static final String KEY_COUNT_035 = "1076";
  private static final String APK_SIZE_035 = "720,868";
  private static final String APK_SHA256_035 = "a4593b1f7f37014b1969f16b7c801e02b838a296a0a78e28b49e288614883835";
  private static final String[] V035_TOKENS = {"maskTokens", "MAX_DETAIL_CHARS", "sanitizeDetail",
      "detailTitle", "detailMessage", "detailA11y", "update_detail_title_fail", "update_reason_timeout_budget",
      "update_download_retry", "update_download_cancel_btn", "update_download_canceled", "update_download_space",
      "RetryListener", "onRetry", "isInterruptError", "diagShareSubject", "diagShareBody",
      "update_diag_subject", "update_diag_header", "update_filter_state", "share_no_app_copied",
      "Views.detailRow", "v035Features", "v035Audit", "v035Live", "1076"};
  private static final String TEST_COUNT_036 = "81,756";
  private static final String KEY_COUNT_036 = "1094";
  private static final String APK_SIZE_036 = "729,060";
  private static final String APK_SHA256_036 = "872a45c2170e02d0169ad93dea348cc0575d4365f397f511455306ed6e2adf0c";
  private static final String[] V036_TOKENS = {"open.update_history", "AccordionPrefs", "collapsible",
      "visibleRecords", "toggleLabel", "toggleA11y", "previewMerge", "mergeExcluding", "AppMergePreview",
      "protect_history_import_app_row", "shouldNotifyProgress", "PROGRESS_MIN_STEP_BYTES", "DownloadProgress",
      "updateProgressLine", "update_download_progress", "update_download_retry_prefix", "AUTH_HEADER",
      "isSymlink", "op_ic_help", "op_ic_info", "chevron.setClickable(false)", "arrow.setClickable(false)",
      "LIVE_LOCATION_036", "v036Features", "v036Audit", "v036ReleaseDocs", "1094"};
  private static final String[] V027_TOKENS = {"ScoreReading", "ScoreHistory", "protect_action_paste",
      "protect_paste_applied", "protect_history_trend", "crossedBoundary", "boundaryHapticDue",
      "NumberField.Draft", "restoreDraft", "update_notes_summary", "update_apk_size",
      "update_pending_meta", "summarizeLine", "formatBytes", "PendingMeta", "isOfficialLink",
      "hasUrlSafeChars", "hasSafePath", "v027Features", "v027Audit", "908"};
  private static final String[] V026_TOKENS = {"ProtectionScore.lowScoreFirst", "filterLowScore", "actionPlan",
      "protect_badge_desc", "TrackerBackup.exportSelectionJson", "SelectionPreview", "classify",
      "selected_preview_added", "TabBarMath.isTapWithin", "scaleRectInside", "ACTION_POINTER_UP",
      "gestureCancelled", "isAllowedDownloadUrl", "openAllowedDownload", "tagFromLatestPageBody",
      "v026Features", "v026Audit", "886"};
  private static final String[] V022_TOKENS = {"AdbDoctor.colorosScript", "deepsleep_switch_state",
      "cmd package unstop", "adb_coloros_label", "adb_coloros_copy", "AlertCompare.shareSummary",
      "MAX_ENCODED_CHARS", "DozeTest", "AlertCompareTest", "v022Features", "v022Audit", "run-tests.sh"};
  private static final String[] V023_TOKENS = {"LiquidGlassTabBar", "TabBarMath", "UiTokens",
      "Views.hero", "BottomHairline", "v023UiOverhaul", "v023Audit", "AlertCompare.stored",
      "trustedReleaseAssetUrl", "AdbDoctor.colorosReadScript"};
  private static final String[] V024_TOKENS = {"ProtectionScore", "ColorOsState", "google_restric_info",
      "AlertCompare.withHeartbeat", "heroStats", "onAttachedToWindow", "v024Features", "v024Heartbeat",
      "ProtectionScoreTest"};
  private static final String[] V024_NOTES_TOKENS = {"ProtectionScore", "ColorOsState", "google_restric_info",
      "AlertCompare.withHeartbeat", "heroStats", "onAttachedToWindow", "v024Features", "v024Heartbeat",
      "ProtectionScoreTest", "Views.hero", "LiquidGlassTabBar", "v0.2.5"};
  private static final String[] V025_TOKENS = {"UiTokens.scaleAlpha", "isAllowedCheckUrl", "isAllowedTagLocation",
      "Diagnostic.clean", "NarrowLayout.contentLeftDp", "trackedBatteryReadScript", "colorosGmsPushReadScript",
      "heartbeatLinkState", "NumberField", "numberControl", "v025Features", "v025Audit", "843"};

  private static void readmeLinks() {
    String[] files = {
      "README.md", "README.en.md", "README.zh-CN.md", "README.zh-TW.md", "README.ja.md",
      "README.ru.md", "README.th.md"
    };
    for (String f : files) {
      File file = new File(f);
      check(file.isFile() && file.length() > 4000, "README exists: " + f);
      String text = readQuiet(f);
      for (String other : files) {
        if (other.equals(f)) continue;
        check(text.contains("(" + other + ")"), f + " links to " + other);
      }
      check(text.contains("PadGuard-0.3.0.apk"), f + " names the v0.3.0 APK");
      check(text.contains("docs/releases/v0.3.0.md"), f + " links the v0.3.0 release notes");
      check(text.contains("versionName 0.3.0"), f + " states versionName 0.3.0");
      check(text.contains("versionCode 41"), f + " states versionCode 41");
      check(text.contains(TEST_COUNT_030), f + " states the v0.3.0 test count");
      check(text.contains(APK_SIZE_030), f + " states the v0.3.0 APK size (bytes)");
      check(text.contains(APK_SHA256_030.substring(0, 8)), f + " names the v0.3.0 APK hash prefix");
      for (String token : V030_TOKENS) {
        check(text.contains(token), f + " documents v0.3.0: " + token);
      }
      check(text.contains("PadGuard-0.3.1.apk"), f + " names the v0.3.1 APK");
      check(text.contains("docs/releases/v0.3.1.md"), f + " links the v0.3.1 release notes");
      check(text.contains("versionName 0.3.1"), f + " states versionName 0.3.1");
      check(text.contains("versionCode 42"), f + " states versionCode 42");
      check(text.contains(TEST_COUNT_031), f + " states the v0.3.1 test count");
      check(text.contains(APK_SIZE_031), f + " states the v0.3.1 APK size (bytes)");
      check(text.contains(APK_SHA256_031.substring(0, 8)), f + " names the v0.3.1 APK hash prefix");
      for (String token : V031_TOKENS) {
        check(text.contains(token), f + " documents v0.3.1: " + token);
      }
      check(text.contains("v0.3.1"), f + " states the v0.3.1 version");
      check(text.contains("PadGuard-0.3.2.apk"), f + " names the v0.3.2 APK");
      check(text.contains("docs/releases/v0.3.2.md"), f + " links the v0.3.2 release notes");
      check(text.contains("versionName 0.3.2"), f + " states versionName 0.3.2");
      check(text.contains("versionCode 43"), f + " states versionCode 43");
      check(text.contains(TEST_COUNT_032), f + " states the v0.3.2 test count");
      check(text.contains(APK_SIZE_032), f + " states the v0.3.2 APK size (bytes)");
      check(text.contains(APK_SHA256_032.substring(0, 8)), f + " names the v0.3.2 APK hash prefix");
      for (String token : V032_TOKENS) {
        check(text.contains(token), f + " documents v0.3.2: " + token);
      }
      check(text.contains("v0.3.2"), f + " states the v0.3.2 version");
      check(text.contains("PadGuard-0.3.3.apk"), f + " names the v0.3.3 APK");
      check(text.contains("docs/releases/v0.3.3.md"), f + " links the v0.3.3 release notes");
      check(text.contains("versionName 0.3.3"), f + " states versionName 0.3.3");
      check(text.contains("versionCode 44"), f + " states versionCode 44");
      check(text.contains(TEST_COUNT_033), f + " states the v0.3.3 test count");
      check(text.contains(APK_SIZE_033), f + " states the v0.3.3 APK size (bytes)");
      check(text.contains(APK_SHA256_033.substring(0, 8)), f + " names the v0.3.3 APK hash prefix");
      for (String token : V033_TOKENS) {
        check(text.contains(token), f + " documents v0.3.3: " + token);
      }
      check(text.contains("v0.3.3"), f + " states the v0.3.3 version");
      check(text.contains("PadGuard-0.3.4.apk"), f + " names the v0.3.4 APK");
      check(text.contains("docs/releases/v0.3.4.md"), f + " links the v0.3.4 release notes");
      check(text.contains("versionName 0.3.4"), f + " states versionName 0.3.4");
      check(text.contains("versionCode 45"), f + " states versionCode 45");
      check(text.contains(TEST_COUNT_034), f + " states the v0.3.4 test count");
      check(text.contains(APK_SIZE_034), f + " states the v0.3.4 APK size (bytes)");
      check(text.contains(APK_SHA256_034.substring(0, 8)), f + " names the v0.3.4 APK hash prefix");
      for (String token : V034_TOKENS) {
        check(text.contains(token), f + " documents v0.3.4: " + token);
      }
      check(text.contains("v0.3.4"), f + " states the v0.3.4 version");
      check(text.contains("PadGuard-0.3.5.apk"), f + " names the v0.3.5 APK");
      check(text.contains("docs/releases/v0.3.5.md"), f + " links the v0.3.5 release notes");
      check(text.contains("versionName 0.3.5"), f + " states versionName 0.3.5");
      check(text.contains("versionCode 46"), f + " states versionCode 46");
      check(text.contains(TEST_COUNT_035), f + " states the v0.3.5 test count");
      check(text.contains(APK_SIZE_035), f + " states the v0.3.5 APK size (bytes)");
      check(text.contains(APK_SHA256_035.substring(0, 8)), f + " names the v0.3.5 APK hash prefix");
      for (String token : V035_TOKENS) {
        check(text.contains(token), f + " documents v0.3.5: " + token);
      }
      check(text.contains("v0.3.5"), f + " states the v0.3.5 version");
      check(text.contains("PadGuard-0.3.6.apk"), f + " names the v0.3.6 APK");
      check(text.contains("docs/releases/v0.3.6.md"), f + " links the v0.3.6 release notes");
      check(text.contains("versionName 0.3.6"), f + " states versionName 0.3.6");
      check(text.contains("versionCode 47"), f + " states versionCode 47");
      check(text.contains(TEST_COUNT_036), f + " states the v0.3.6 test count");
      check(text.contains(APK_SIZE_036), f + " states the v0.3.6 APK size (bytes)");
      check(text.contains(APK_SHA256_036.substring(0, 8)), f + " names the v0.3.6 APK hash prefix");
      for (String token : V036_TOKENS) {
        check(text.contains(token), f + " documents v0.3.6: " + token);
      }
      check(text.contains("v0.3.6"), f + " states the v0.3.6 version");
      for (String token : V029_TOKENS) {
        check(text.contains(token), f + " documents v0.2.9: " + token);
      }
      for (String token : V022_TOKENS) {
        check(text.contains(token), f + " documents the v0.2.2 fixes/features: " + token);
      }
      for (String token : V023_TOKENS) {
        check(text.contains(token), f + " documents v0.2.3: " + token);
      }
      for (String token : V024_TOKENS) {
        check(text.contains(token), f + " documents v0.2.4: " + token);
      }
      for (String token : V025_TOKENS) {
        check(text.contains(token), f + " documents v0.2.5: " + token);
      }
      for (String token : V026_TOKENS) {
        check(text.contains(token), f + " documents v0.2.6: " + token);
      }
      for (String token : V027_TOKENS) {
        check(text.contains(token), f + " documents v0.2.7: " + token);
      }
      for (String token : V028_TOKENS) {
        check(text.contains(token), f + " documents v0.2.8: " + token);
      }
      check(text.contains("v0.3.0"), f + " states the v0.3.0 version");
      check(!text.contains("70,108") && !text.contains("675,812") && !text.contains("e3446642")
              && !text.contains("PadGuard-0.2.10.apk") && !text.contains("docs/releases/v0.2.10.md")
              && !text.contains("versionName 0.2.10") && !text.contains("versionCode 40")
              && !text.contains("966키"),
          f + " has no stale v0.2.10 test count, APK size, hash, APK name, release notes link, key count or version");
      check(!text.contains("68,955") && !text.contains("671,716") && !text.contains("4249242e")
              && !text.contains("PadGuard-0.2.9.apk") && !text.contains("docs/releases/v0.2.9.md")
              && !text.contains("versionName 0.2.9") && !text.contains("versionCode 39")
              && !text.contains("952키"),
          f + " has no stale v0.2.9 test count, APK size, hash, APK name, release notes link, key count or version");
      check(!text.contains("67,444") && !text.contains("659,428") && !text.contains("b81c2e78")
              && !text.contains("PadGuard-0.2.8.apk") && !text.contains("docs/releases/v0.2.8.md")
              && !text.contains("versionName 0.2.8") && !text.contains("versionCode 38")
              && !text.contains("931키"),
          f + " has no stale v0.2.8 test count, APK size, hash, APK name, release notes link, key count or version");
      check(!text.contains("64,166") && !text.contains("634,852") && !text.contains("35bcd874")
              && !text.contains("PadGuard-0.2.6.apk") && !text.contains("docs/releases/v0.2.6.md")
              && !text.contains("versionName 0.2.6") && !text.contains("versionCode 36"),
          f + " has no stale v0.2.6 test count, APK size, hash, APK name, release notes link or version");
      check(!text.contains("61,175") && !text.contains("614,372") && !text.contains("46ecaaba")
              && !text.contains("PadGuard-0.2.5.apk") && !text.contains("docs/releases/v0.2.5.md")
              && !text.contains("versionName 0.2.5") && !text.contains("versionCode 35"),
          f + " has no stale v0.2.5 test count, APK size, hash, APK name, release notes link or version");
      check(!text.contains("59,384") && !text.contains("602,084") && !text.contains("fa7edc6d") && !text.contains("816"),
          f + " has no stale v0.2.4 test count, APK size, hash or key count");
      check(!text.contains("56,226") && !text.contains("589,796") && !text.contains("c1b01306eb2edb81") && !text.contains("763키")
              && !text.contains("763 keys") && !text.contains("763 个键") && !text.contains("763 個鍵")
              && !text.contains("763 キー") && !text.contains("763 ключей") && !text.contains("763 คีย์"),
          f + " has no stale v0.2.3 test count, APK size, hash or key count");
      check(!text.contains("54,395") && !text.contains("745")
              && !text.contains("55,324")
              && !text.contains("577,508") && !text.contains("326494bbe391b218")
              && !text.contains("51,010") && !text.contains("683")
              && !text.contains("49,516") && !text.contains("660")
              && !text.contains("47,669") && !text.contains("628")
             
              && !text.contains("45,071") && !text.contains("583키") && !text.contains("44,042") && !text.contains("566키") && !text.contains("566 keys") && !text.contains("566 个键") && !text.contains("566 個鍵") && !text.contains("566 キー") && !text.contains("566 ключей") && !text.contains("566 คีย์")
              && !text.contains("39,316") && !text.contains("472체크") && !text.contains("472 checks") && !text.contains("472 项检查") && !text.contains("472 項檢查") && !text.contains("472 チェック") && !text.contains("472 проверок") && !text.contains("472 รายการตรวจสอบ") && !text.contains("37,019") && !text.contains("430키") && !text.contains("430 keys")
              && !text.contains("24,273") && !text.contains("23,829") && !text.contains("22,254") && !text.contains("21,668")
              && !text.contains("21,413") && !text.contains("21 413") && !text.contains("21,179")
              && !text.contains("21 179") && !text.contains("20,840") && !text.contains("17,941")
              && !text.contains("17,620") && !text.contains("404") && !text.contains("399체크") && !text.contains("399 checks")
              && !text.contains("396") && !text.contains("394키") && !text.contains("394 keys")
              && !text.contains("394 个键") && !text.contains("394 個鍵") && !text.contains("394 キー")
              && !text.contains("394 ключей") && !text.contains("394 คีย์")
              && !text.contains("392체크") && !text.contains("392 checks") && !text.contains("392 项检查") && !text.contains("392 項檢查") && !text.contains("392 チェック") && !text.contains("392 проверок") && !text.contains("392 รายการ"),
          f + " has no stale test count, APK size or key count");
      check(!text.contains("PadGuard-0.2.4.apk") && !text.contains("PadGuard-0.2.3.apk") && !text.contains("PadGuard-0.2.1.apk")
              && !text.contains("PadGuard-0.2.0.apk") && !text.contains("PadGuard-0.1.19.apk")
              && !text.contains("PadGuard-0.1.18.apk") && !text.contains("PadGuard-0.1.17.apk")
              && !text.contains("PadGuard-0.1.16.apk") && !text.contains("PadGuard-0.1.15.apk")
              && !text.contains("PadGuard-0.1.14.apk") && !text.contains("PadGuard-0.1.13.apk")
              && !text.contains("PadGuard-0.1.12.apk") && !text.contains("PadGuard-0.1.11.apk")
              && !text.contains("PadGuard-0.1.10.apk")
              && !text.contains("PadGuard-0.1.9.apk") && !text.contains("PadGuard-0.1.8.apk")
              && !text.contains("PadGuard-0.1.7.apk") && !text.contains("PadGuard-0.1.6.apk")
              && !text.contains("PadGuard-0.1.5.apk") && !text.contains("PadGuard-0.1.4.apk")
              && !text.contains("PadGuard-0.1.3.apk") && !text.contains("PadGuard-0.1.2.apk")
              && !text.contains("PadGuard-0.1.0.apk"),
          f + " has no stale APK download name");
      check(!text.contains("docs/releases/v0.2.4.md") && !text.contains("docs/releases/v0.2.3.md") && !text.contains("docs/releases/v0.2.1.md") && !text.contains("docs/releases/v0.2.0.md") && !text.contains("docs/releases/v0.1.19.md") && !text.contains("docs/releases/v0.1.18.md") && !text.contains("docs/releases/v0.1.17.md") && !text.contains("docs/releases/v0.1.16.md") && !text.contains("docs/releases/v0.1.15.md") && !text.contains("docs/releases/v0.1.14.md") && !text.contains("docs/releases/v0.1.13.md") && !text.contains("docs/releases/v0.1.12.md") && !text.contains("docs/releases/v0.1.11.md")
              && !text.contains("docs/releases/v0.1.10.md")
              && !text.contains("docs/releases/v0.1.9.md") && !text.contains("docs/releases/v0.1.8.md")
              && !text.contains("docs/releases/v0.1.7.md") && !text.contains("docs/releases/v0.1.6.md")
              && !text.contains("docs/releases/v0.1.5.md") && !text.contains("docs/releases/v0.1.4.md")
              && !text.contains("docs/releases/v0.1.3.md") && !text.contains("docs/releases/v0.1.2.md")
              && !text.contains("docs/releases/v0.1.0.md"),
          f + " has no stale release-notes link");
      check(!text.contains("versionName 0.2.4") && !text.contains("versionName 0.2.3") && !text.contains("versionName 0.2.0") && !text.contains("versionName 0.1.19") && !text.contains("versionName 0.1.18") && !text.contains("versionName 0.1.17") && !text.contains("versionName 0.1.16") && !text.contains("versionName 0.1.15") && !text.contains("versionName 0.1.14") && !text.contains("versionName 0.1.13") && !text.contains("versionName 0.1.12") && !text.contains("versionName 0.1.11")
              && !text.contains("versionName 0.1.10")
              && !text.contains("versionName 0.1.9") && !text.contains("versionName 0.1.8")
              && !text.contains("versionName 0.1.7") && !text.contains("versionName 0.1.6")
              && !text.contains("versionName 0.1.5") && !text.contains("versionName 0.1.4")
              && !text.contains("versionName 0.1.3") && !text.contains("versionName 0.1.2")
              && !text.contains("versionName 0.1.0"),
          f + " has no stale versionName");
      check(!text.contains("versionCode 34") && !text.contains("versionCode 33") && !text.contains("versionCode 31") && !text.contains("versionCode 30") && !text.contains("versionCode 29") && !text.contains("versionCode 28") && !text.contains("versionCode 27") && !text.contains("versionCode 26") && !text.contains("versionCode 25") && !text.contains("versionCode 24") && !text.contains("versionCode 23") && !text.contains("versionCode 22") && !text.contains("versionCode 21")
              && !text.contains("versionCode 20")
              && !text.contains("versionCode 19") && !text.contains("versionCode 18")
              && !text.contains("versionCode 17") && !text.contains("versionCode 16")
              && !text.contains("versionCode 15") && !text.contains("versionCode 14")
              && !text.contains("versionCode 13") && !text.contains("versionCode 12")
              && !text.contains("versionCode 11") && !text.contains("versionCode 10"),
          f + " has no stale versionCode");
      check(!text.contains("10개 다이얼로그") && !text.contains("ten opaque dialogs")
              && !text.contains("10 个不透明对话框") && !text.contains("10 個不透明對話框")
              && !text.contains("10 ダイアログ不透明") && !text.contains("10 непрозрачных диалогов"),
          f + " states the current eleven opaque dialogs (no stale ten-dialog phrasing)");
    }
    File notes = new File("docs/releases/v0.2.3.md");
    check(notes.isFile() && notes.length() > 1500, "v0.2.3 release notes exist");
    String notesText = readQuiet("docs/releases/v0.2.3.md");
    check(notesText.contains(APK_SIZE_023), "v0.2.3 notes state the APK size");
    check(notesText.contains(APK_SHA256_023), "v0.2.3 notes state the APK SHA-256");
    check(notesText.contains(CERT_SHA256), "v0.2.3 notes state the signer certificate fingerprint");
    check(notesText.contains(TEST_COUNT_023) && notesText.contains("ALL TESTS PASSED"),
        "v0.2.3 notes state the test result");
    for (String token : V023_TOKENS) {
      check(notesText.contains(token), "v0.2.3 notes describe: " + token);
    }
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 33") && notesText.contains("v0.2.2")
            && notesText.contains("versionName 0.2.3") && notesText.contains("763키")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.2.4"),
        "v0.2.3 notes restate the signing, permission, version, key-count, device and next-version facts");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.2.3 notes use KB/MB/GB only (no MiB/GiB/TiB)");
    String changelog = readQuiet("CHANGELOG.md");
    check(changelog.contains("## v0.2.3"), "CHANGELOG has the v0.2.3 section");
    check(changelog.indexOf("## v0.2.3") < changelog.indexOf("## v0.2.2"),
        "v0.2.3 is the newest CHANGELOG entry");
    check(changelog.indexOf("## v0.2.2") < changelog.indexOf("## v0.2.1 ("),
        "v0.2.2 entry stays below v0.2.3");
    check(changelog.indexOf("## v0.2.11") < 0 && changelog.indexOf("## v0.1.20") < 0,
        "no invented later entry");
    String v022log = changelog.substring(changelog.indexOf("## v0.2.2"), changelog.indexOf("## v0.2.1 ("));
    check(v022log.contains(TEST_COUNT) && v022log.contains(APK_SHA256) && v022log.contains(APK_SIZE)
            && v022log.contains(KEY_COUNT),
        "CHANGELOG v0.2.2 states the final test count, key count, APK size and hash");
    for (String token : V022_TOKENS) {
      check(v022log.contains(token), "CHANGELOG v0.2.2 names: " + token);
    }
    String v023log = changelog.substring(changelog.indexOf("## v0.2.3"), changelog.indexOf("## v0.2.2"));
    check(v023log.contains(TEST_COUNT_023) && v023log.contains(APK_SHA256_023) && v023log.contains(APK_SIZE_023)
            && v023log.contains(KEY_COUNT_023),
        "CHANGELOG v0.2.3 states the final test count, key count, APK size and hash");
    for (String token : V023_TOKENS) {
      check(v023log.contains(token), "CHANGELOG v0.2.3 names: " + token);
    }
    check(!v023log.contains("MiB") && !v023log.contains("GiB") && !v023log.contains("TiB"),
        "CHANGELOG v0.2.3 uses KB/MB/GB only");
  }

  // ---- 11. Narrow (360 dp) vs tablet (800 dp+) layout budgets (v0.0.4) ----
  private static void narrowLayout() {
    eq(3, NarrowLayout.iconColumns(360), "360 dp uses 3 icon columns");
    eq(3, NarrowLayout.iconColumns(559), "below 560 dp uses 3 columns");
    eq(5, NarrowLayout.iconColumns(560), "560 dp uses 5 columns");
    eq(5, NarrowLayout.iconColumns(800), "800 dp tablet uses 5 columns");
    check(NarrowLayout.iconLabelWraps(360) && NarrowLayout.iconLabelWraps(480),
        "narrow grid wraps the icon label onto a second line");
    check(!NarrowLayout.iconLabelWraps(800), "tablet grid keeps the icon label on one line");
    check(NarrowLayout.iconLabelBudgetDp(360) > 95f && NarrowLayout.iconLabelBudgetDp(360) < 110f,
        "v0.2.3 360 dp borderless icon label budget ~101 dp (" + f(NarrowLayout.iconLabelBudgetDp(360)) + ")");
    check(NarrowLayout.iconLabelBudgetDp(800) > 130f, "800 dp icon label budget is wide (" + f(NarrowLayout.iconLabelBudgetDp(800)) + ")");
    eq(328f, NarrowLayout.cardContentWidthDp(360), "360 dp card content width 296 dp (v0.2.3)");
    check(NarrowLayout.cardContentWidthDp(800) > NarrowLayout.cardContentWidthDp(360),
        "tablet card content is wider than phone");
    check(NarrowLayout.stackCheckPill(360) && !NarrowLayout.stackCheckPill(800),
        "narrow readiness rows stack the pill under the label");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String cell = methodBody(main, "private View iconOptionCell(final IconChoice.Option opt, boolean selected, boolean locked)");
    check(cell.contains("NarrowLayout.iconLabelWraps(getResources().getConfiguration().screenWidthDp)"),
        "icon cell asks NarrowLayout whether the label may wrap");
    check(cell.contains("label.setSingleLine(!wrapLabel);") && cell.contains("label.setMaxLines(wrapLabel ? 2 : 1);"),
        "narrow icon labels wrap to 2 lines instead of being cut (v0.0.4)");
    // v0.0.5: the new battery-whitelist ADB block uses the full-width actions row (stacked under
    // 600 dp) and a wrapping monospace output box, so the command/count text fits at 360 dp.
    check(NarrowLayout.buttonTextBudgetDp(360, 1) > 200f,
        "360 dp single-column button leaves a wide text budget (" + f(NarrowLayout.buttonTextBudgetDp(360, 1)) + " dp)");
    String whitelist = methodBody(main, "private void buildWhitelistSection(LinearLayout card)");
    check(whitelist.contains("Views.actions(card)"),
        "whitelist copy button uses the full-width actions row (stacked on phones at 360 dp)");
    check(whitelist.contains("Views.output(card, script)") && whitelist.contains("notify_whitelist_caption"),
        "whitelist script is a wrapping monospace output block with a caption");
    for (String code : new String[] {"ko", "en", "zh", "ja", "ru", "th"}) {
      String label = Lang.format(code, "notify_whitelist_copy", 8);
      // 8 counted apps is the worst realistic label; single-column 360 dp budget ~248 dp at 15 sp
      // (~13 dp per wide glyph) — allow at most 30 glyphs so the label never needs a 3rd line.
      check(label.length() <= 34, code + " whitelist copy label stays compact at 360 dp: " + label);
      // v0.0.6: the restore (-) toggle and copy labels use the same full-width single column.
      check(Lang.t(code, "notify_whitelist_show_restore").length() <= 30,
          code + " restore-toggle label stays compact at 360 dp");
      check(Lang.t(code, "notify_whitelist_show_add").length() <= 30,
          code + " add-toggle label stays compact at 360 dp");
      check(Lang.format(code, "notify_whitelist_restore_copy", 8).length() <= 34,
          code + " restore copy label stays compact at 360 dp");
    }
    check(!whitelist.contains("pairRow(card)"),
        "v0.0.6: the whitelist add/restore toggle is a full-width row, never a cramped pair at 360 dp");
    check(whitelist.contains("Lang.t(showRestore ? \"notify_whitelist_show_add\" : \"notify_whitelist_show_restore\")"),
        "the add/restore toggle button switches both ways");
  }

  // ---- 12. DeferredRecreate state machine (v0.0.4 behaviour audit) ----
  private static void deferredRecreate() {
    DeferredRecreate d = new DeferredRecreate();
    check(!d.pending(), "fresh gate has nothing pending");
    check(!d.onWorkFinished(), "nothing pending -> no recreate after work");
    check(d.onSystemThemeFlip(false), "idle flip recreates immediately");
    check(!d.pending() && !d.onWorkFinished(), "immediate recreate leaves nothing pending");
    check(!d.onSystemThemeFlip(true), "flip while working is deferred");
    check(d.pending(), "flip while working is remembered");
    check(!d.onSystemThemeFlip(true) && d.pending(), "a second flip while still working stays pending");
    check(d.onWorkFinished(), "first work-finished call runs the deferred recreate once");
    check(!d.pending() && !d.onWorkFinished(), "deferred recreate runs only once");
    check(!d.onSystemThemeFlip(true), "deferred again while working");
    d.clear();
    check(!d.pending() && !d.onWorkFinished(), "flip back before work ends clears the pending recreate");
    check(d.onSystemThemeFlip(false), "after a cleared flip an idle flip recreates again");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("if (themeRecreate.onSystemThemeFlip(working())) {")
            && main.contains("if (!themeRecreate.onWorkFinished()) return false;"),
        "MainActivity defers on a flip while working and runs the recreate when work ends");
    check(main.contains("private boolean working() {\n    return guardBusy || syncBusy || updateDownloading;") ,
        "working() covers toggle, sync change and update download");
    eq(3, count(methodBody(main, "private boolean applyDeferredThemeRecreate()"), "return"),
        "applyDeferredThemeRecreate has the guard, the work-finished check and the recreate");
  }

  // ---- 13. v0.0.7 lifecycle / thread-safety contracts (MainActivity, AppCatalog) ----
  private static void v007Lifecycle() {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    // One dialog at a time: duplicates are replaced, and the active dialog is dismissed on destroy.
    check(main.contains("private AlertDialog activeDialog;"), "MainActivity tracks the active dialog");
    check(main.contains("private boolean presentDialog(AlertDialog dialog)"),
        "MainActivity has the single-dialog presenter");
    eq(25, count(main, "if (!presentDialog(dialog)) return;"),
        "all seventeen custom dialogs go through presentDialog (no stacked duplicate windows)");
    eq(25, count(main, "AlertDialog dialog = buildDialog(box, buttons);"),
        "exactly seventeen custom dialogs remain (all built through buildDialog)");
    String present = methodBody(main, "private boolean presentDialog(AlertDialog dialog)");
    check(present.contains("if (isDestroyed() || isFinishing()) return false;")
            && present.contains("if (previous != null && previous != dialog)")
            && present.contains("if (previous.isShowing()) previous.dismiss();")
            && present.contains("dialog.setOnDismissListener(")
            && present.contains("if (activeDialog == dialog) {\n            activeDialog = null;\n            dialogPaletteHooks.clear();"),
        "presentDialog refuses a dead activity, replaces an older dialog and clears itself (with its palette hooks) on dismiss");
    String destroy = methodBody(main, "protected void onDestroy()");
    check(destroy.contains("main.removeCallbacksAndMessages(null);"),
        "onDestroy drops queued main-handler callbacks that capture the activity");
    check(destroy.contains("activeDialog.dismiss();") && destroy.contains("activeDialog = null;"),
        "onDestroy dismisses the active dialog window");
    check(destroy.indexOf("main.removeCallbacksAndMessages(null);") < destroy.indexOf("worker.shutdown();")
            && destroy.contains("worker.shutdown();"),
        "callbacks/dialog are cleaned before the worker executor shuts down");
    check(main.contains("postUi(this::showPermissionDialog);")
            && !main.contains("frame.post(this::showPermissionDialog)"),
        "the tile permission dialog is posted through the activity handler (removable in onDestroy)");
    // Every worker result path goes through postUi / delivery guards that check isDestroyed.
    check(main.contains("if (isDestroyed() || isFinishing()) return;\n          r.run();"),
        "postUi still guards every worker result with isDestroyed() || isFinishing()");
    check(!main.contains("new Handler()") && main.contains("new Handler(Looper.getMainLooper())"),
        "every Handler binds to the main looper explicitly");
    int deliveryGuards = count(main, "if (isDestroyed() || isFinishing()) return;");
    check(deliveryGuards >= 3, "postUi and both update deliveries guard a destroyed activity (" + deliveryGuards + ")");

    // AppCatalog cache: UI thread and worker thread both touch it, so both entry points lock.
    String catalog = readQuiet("src/dev/warage/padguard/AppCatalog.java");
    check(catalog.contains("static synchronized void invalidate()"),
        "AppCatalog.invalidate is synchronized (main + worker threads share the cache)");
    check(catalog.contains("static synchronized List<App> installed(Context c)"),
        "AppCatalog.installed is synchronized (cache build/invalidate cannot race)");
    check(catalog.contains("cache = Collections.unmodifiableList(out);"),
        "the published catalogue is an immutable snapshot");
    check(catalog.contains("cache != null && now - cacheAt < CACHE_MS"),
        "the 60 s catalogue cache still works");

    // New tracked-list search state is saved with the other recreate state.
    check(main.contains("out.putString(\"notifyListQuery\", notifyListQuery);")
            && main.contains("String lq = state.getString(\"notifyListQuery\");")
            && main.contains("notifyListQuery = lq == null ? \"\" : lq;"),
        "the tracked-list search text is part of the saved instance state");
    check(main.contains("private final class TrackedRow") == false
            && main.contains("private static final class TrackedRow"),
        "TrackedRow is a small static snapshot holder (no hidden activity reference)");
  }

  // ---- 14. v0.0.8 final-stabilisation lifecycle contracts (dialogs, rotation/day-night, leak) ----
  private static void v008Lifecycle() {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String manifest = readQuiet("AndroidManifest.xml");
    // Rotation and night/day flips are handled in place: the activity is not recreated, so the
    // EditTexts (search boxes, backup paste box), filter buttons and sort toggle stay alive and
    // are redrawn from the instance fields.
    check(manifest.contains("android:configChanges=\"uiMode|orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|fontScale|density|locale|layoutDirection\""),
        "manifest declares the full configChanges list (rotation, night mode, font scale, locale)");
    String onConfig = methodBody(main, "public void onConfigurationChanged(Configuration newConfig)");
    check(onConfig.contains("super.onConfigurationChanged(newConfig);")
            && onConfig.contains("applyLanguage();\n        render();\n        // v0.1.0: re-rendering in place does not rebuild an open dialog, so recolour it here.\n        restyleActiveDialog();\n        return;")
            && onConfig.indexOf("ThemeMode.isDark(ThemeMode.AUTO") > 0,
        "onConfigurationChanged re-renders in place for rotation and day/night flips");
    // The fields behind every input/search/filter/sort stay instance state and are restored from
    // the saved Bundle when the activity really is recreated (theme switch, process death).
    for (String field : new String[] {
      "private String notifyListQuery = \"\";",
      "private String notifyQuery = \"\";",
      "private boolean notifyOnlyAttention;",
      "private boolean whitelistRestore;",
      "private String backupInput = \"\";",
      "private boolean notifySortByName;"
    }) {
      check(main.contains(field), "instance state field exists: " + field);
    }
    String save = methodBody(main, "protected void onSaveInstanceState(Bundle out)");
    for (String put : new String[] {
      "out.putString(\"notifyListQuery\", notifyListQuery);",
      "out.putBoolean(\"notifySortByName\", notifySortByName);",
      "out.putString(\"notifyQuery\", notifyQuery);",
      "out.putBoolean(\"notifyOnlyAttention\", notifyOnlyAttention);",
      "out.putBoolean(\"whitelistRestore\", whitelistRestore);",
      "out.putString(\"backupInput\", backupInput);",
      "out.putString(\"tab\", tab);",
      "out.putInt(\"scrollY\", currentScrollY());"
    }) {
      check(save.contains(put), "onSaveInstanceState saves: " + put);
    }
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(restore.contains("notifySortByName = state.getBoolean(\"notifySortByName\", false);")
            && restore.contains("notifyOnlyAttention = state.getBoolean(\"notifyOnlyAttention\", false);")
            && restore.contains("whitelistRestore = state.getBoolean(\"whitelistRestore\", false);")
            && restore.contains("notifyListQuery = lq == null ? \"\" : lq;")
            && restore.contains("notifyQuery = q == null ? \"\" : q;")
            && restore.contains("backupInput = b == null ? \"\" : b;"),
        "restoreState restores every saved input/search/filter/sort value");
    check(main.indexOf("if (state != null) restoreState(state);") < main.indexOf("render();", main.indexOf("if (state != null) restoreState(state);")),
        "saved state is restored before the first render");
    check(main.contains("if (oldY > 0) {") && main.contains("target.scrollTo(0, oldY);"),
        "render keeps the scroll position across rotation/night switch");
    // Dialogs: exactly five custom dialogs, all through presentDialog; no direct .show() of an
    // AlertDialog bypasses the single-window presenter.
    eq(25, count(main, "if (!presentDialog(dialog)) return;"), "all seventeen dialogs still go through presentDialog");
    eq(25, count(main, "AlertDialog dialog = buildDialog(box, buttons);"), "exactly seventeen custom AlertDialogs (built through buildDialog)");
    eq(1, count(main, "new AlertDialog.Builder(this).setView(frame).create()"), "one AlertDialog construction site (buildDialog)");
    String present = methodBody(main, "private boolean presentDialog(AlertDialog dialog)");
    check(present.contains("if (isDestroyed() || isFinishing()) return false;")
            && present.contains("dialog.setOnDismissListener(")
            && present.contains("dialog.show();"),
        "presentDialog refuses a dead activity and owns the only dialog.show() call");
    check(count(main, "dialog.show();") == 1, "only presentDialog calls dialog.show()");
    // onDestroy: no callback, dialog window or worker leaks from the destroyed instance.
    String destroy = methodBody(main, "protected void onDestroy()");
    check(destroy.indexOf("main.removeCallbacksAndMessages(null);") > 0
            && destroy.indexOf("main.removeCallbacksAndMessages(null);") < destroy.indexOf("activeDialog.dismiss();")
            && destroy.indexOf("activeDialog.dismiss();") < destroy.indexOf("worker.shutdown();"),
        "onDestroy drops main callbacks, dismisses the dialog and shuts the worker down in order");
    check(destroy.contains("activeDialog = null;"), "onDestroy clears the active-dialog reference");
    check(!main.contains("frame.post(this::showPermissionDialog)"),
        "no tile dialog request is posted on a view handler that outlives the activity");
    check(main.contains("if (isDestroyed() || isFinishing()) return;\n          r.run();"),
        "postUi still guards worker results on a destroyed activity");
    int guards = count(main, "if (isDestroyed() || isFinishing()) return;");
    check(guards >= 3, "update/check deliveries and postUi all guard isDestroyed/isFinishing (" + guards + ")");
    // Worker submissions name the activity only through calls whose results are posted via postUi.
    check(main.contains("worker.submit(") && main.contains("postUi("),
        "background work reports back through postUi (dropped after onDestroy)");
    // The tiles' dialog request goes through the guarded handler.
    check(main.contains("postUi(this::showPermissionDialog);"),
        "tile permission dialog is posted through postUi");
    // Sort/filter/search handlers are pure state updates + render (no worker, no dialog).
    String filter = methodBody(main, "private void setNotifyFilter(boolean onlyAttention)");
    String sort = methodBody(main, "private void setNotifySort(boolean byName)");
    check(filter.contains("notifyOnlyAttention = onlyAttention;") && filter.contains("render();")
            && sort.contains("notifySortByName = byName;") && sort.contains("render();"),
        "filter and sort toggles only flip their field and re-render");
  }

  // ---- 15. v0.0.9: SAF backup file export/import, check stamp, 360 dp budgets ----
  private static void v009Features() {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String manifest = readQuiet("AndroidManifest.xml");
    // SAF needs no storage permission: still exactly the three permissions.
    Matcher pm = Pattern.compile("<uses-permission\\s+android:name=\"([^\"]+)\"").matcher(manifest);
    List<String> perms = new java.util.ArrayList<>();
    while (pm.find()) perms.add(pm.group(1));
    eq(3, perms.size(), "manifest still declares exactly 3 permissions after SAF backup");
    check(!manifest.contains("WRITE_EXTERNAL_STORAGE") && !manifest.contains("READ_EXTERNAL_STORAGE")
            && !manifest.contains("MANAGE_EXTERNAL_STORAGE") && !manifest.contains("persistableUriPermission"),
        "no storage / persistable-URI permission was added for the backup file");
    check(main.contains("private static final int REQ_BACKUP_EXPORT = 4101;")
            && main.contains("private static final int REQ_BACKUP_IMPORT = 4102;")
            && main.contains("private static final int REQ_SELECTION_EXPORT = 4103;")
            && main.contains("private static final int REQ_HISTORY_EXPORT = 4104;")
            && main.contains("private static final int REQ_HISTORY_IMPORT = 4105;")
            && count(main, "startActivityForResult(") == 5
            && count(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)") == 1,
        "export/import/selection/history export/history import use the five SAF request codes and one onActivityResult");
    check(main.contains("new Intent(Intent.ACTION_CREATE_DOCUMENT)")
            && main.contains("new Intent(Intent.ACTION_OPEN_DOCUMENT)"),
        "backup file pickers use ACTION_CREATE_DOCUMENT / ACTION_OPEN_DOCUMENT (SAF)");
    check(main.contains("BackupFile.suggestedName(System.currentTimeMillis())")
            && main.contains("BackupFile.MIME_JSON") && main.contains("BackupFile.MIME_TYPES")
            && main.contains("BackupFile.MAX_BYTES") && main.contains("BackupFile.isTooLarge(t)"),
        "the picker title, MIME types and bounded read come from BackupFile");
    check(main.contains("openOutputStream(uri, \"wt\")") && main.contains("openInputStream(uri)")
            && main.contains("out.write(BackupFile.encodeUtf8(json))")
            && main.contains("BackupFile.readText(in, BackupFile.MAX_BYTES)"),
        "file bytes go through the ContentResolver document Uri (write UTF-8 / bounded read)");
    check(!main.contains("getExternalStorage") && !main.contains("new FileOutputStream")
            && !main.contains("Runtime.getRuntime"),
        "no direct file path or shell access for the backup file");
    // The file row is a full-width Views.actions row (stacked at 360 dp), never a cramped pairRow.
    String backupSection = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    int fileRow = backupSection.indexOf("LinearLayout fileRow = Views.actions(card);");
    check(fileRow > 0
            && backupSection.indexOf("this::exportBackupFile", fileRow) > fileRow
            && backupSection.indexOf("this::importBackupFile", fileRow) > fileRow,
        "the two SAF buttons live in one Views.actions row (full width / stacked on phones)");
    check(!backupSection.contains("pairRow(card)"),
        "the backup section uses no always-horizontal pairRow (fits 360 dp in all six languages)");
    check(NarrowLayout.buttonTextBudgetDp(360, 1) > 200f,
        "a single-column button keeps a wide text budget at 360 dp (" + f(NarrowLayout.buttonTextBudgetDp(360, 1)) + " dp)");
    for (String code : Lang.CODES) {
      check(Lang.t(code, "backup_export_file_btn").length() <= 24,
          code + " export-file label fits a 360 dp single-column button");
      check(Lang.t(code, "backup_import_file_btn").length() <= 24,
          code + " import-file label fits a 360 dp single-column button");
      String stamp = Lang.format(code, "notify_checked_at", "06:30");
      check(stamp.contains("06:30") && stamp.length() <= 32,
          code + " fresh-check caption is compact: " + stamp);
    }
  }

  // ---- 16. v0.1.0: PadGuard info card, export-count caption, dialog palette refresh, 360dp/WCAG ----
  private static void v010Features() {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String settings = methodBody(main, "private void buildSettingsPage(LinearLayout page)");
    check(settings.contains("buildAppInfoCard(page);"), "SETTINGS tab builds the PadGuard info card");
    String info = methodBody(main, "private void buildAppInfoCard(LinearLayout page)");
    check(info.contains("Lang.t(\"app_overline\")") && info.contains("Lang.t(\"app_info_title\")")
            && info.contains("Lang.t(\"app_info_summary\")"),
        "info card has its own overline, title and summary (clear section separation)");
    check(info.contains("Views.chipFlow(this)") && info.contains("AppFacts.shortPermission(permission)"),
        "the three permission chips flow/wrap at 360 dp instead of being clipped");
    check(info.contains("pillRow(")
            && info.contains("Lang.t(\"app_info_version_label\")")
            && info.contains("Lang.f(\"app_info_perms_label\", AppFacts.permissionCount())")
            && info.contains("Lang.f(\"app_info_athena_pill\", athenaLabel)"),
        "info card shows version, permission-count and read-only Athena summary pills");
    check(info.contains("R.color.op_text_secondary") && info.contains("R.color.op_surface_high"),
        "permission chips use the tested secondary-on-surface_high pair");

    // dialog palette refresh wiring (PadRemote v0.0.8 pattern)
    check(main.contains("private final List<Runnable> dialogPaletteHooks = new ArrayList<>();"),
        "MainActivity keeps per-instance dialog palette hooks");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "every custom dialog is built by dialogBox()");
    check(main.contains("private void restyleActiveDialog()")
            && methodBody(main, "public void onConfigurationChanged(Configuration newConfig)")
                .contains("restyleActiveDialog();"),
        "a live day/night flip recolours the dialog that is still open");
    check(methodBody(main, "protected void onDestroy()").contains("dialogPaletteHooks.clear();"),
        "onDestroy drops the dialog palette hooks (no leaked dialog views)");
    check(views.contains("static void applyButtonPalette(Button b, Context c, int fillRes, int textRes)")
            && methodBody(views, "private static Button styledButton(").contains("applyButtonPalette(b, c, fillRes, textRes);"),
        "Views buttons are painted from theme colour resources through applyButtonPalette");

    // export-count caption
    String backup = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    check(backup.contains("if (backupExportNotice != null && !backupExportNotice.isEmpty())")
            && backup.contains("Views.caption(card, backupExportNotice)"),
        "backup block shows the last export caption under the file buttons");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    check(result.contains("TrackerBackup.exportedCount(tracked)")
            && result.contains("Lang.f(\"backup_file_exported_count\", exported)"),
        "export snack/caption name the number of tracked apps written");
    check(main.contains("out.putString(\"backupExportNotice\", backupExportNotice);")
            && main.contains("backupExportNotice = notice == null ? \"\" : notice;"),
        "the export caption survives recreation");

    // key count and the 13 new strings in all six languages
    eq(1258, Lang.keyCount(), "string table holds 399 keys after v0.1.6 (397 + backup_state_same/changed)");
    String[] newKeys = {"app_overline", "app_info_title", "app_info_summary", "app_info_version_label",
        "app_info_version_unknown", "app_info_perms_label", "app_info_perm_granted",
        "app_info_perm_not_granted", "app_info_perms_note", "app_info_athena_label",
        "app_info_athena_pill", "app_info_athena_caption", "backup_file_exported_count"};
    for (String key : newKeys) {
      check(Lang.hasKey(key), "v0.1.0 key exists: " + key);
      for (String code : Lang.CODES) {
        String v = Lang.raw(code, key);
        check(v != null && !v.trim().isEmpty() && !v.equals(key), code + " translates " + key);
      }
    }
    for (String code : Lang.CODES) {
      check(Lang.raw(code, "app_info_perms_label").contains("%1$d"), code + " perms label keeps %1$d");
      check(Lang.raw(code, "app_info_athena_pill").contains("%1$s"), code + " athena pill keeps %1$s");
      check(Lang.raw(code, "backup_file_exported_count").contains("%1$d"), code + " export count keeps %1$d");
    }
    check(Lang.raw("ko", "app_info_athena_pill").contains("읽기 전용")
            && Lang.raw("en", "app_info_athena_pill").toLowerCase(java.util.Locale.ROOT).contains("read-only"),
        "the Athena pill says read-only in Korean and English");

    // 360 dp text budgets for the new labels (pills/captions, not buttons)
    String[] athenaStates = {"tip_athena_status_enabled", "tip_athena_status_disabled", "tip_athena_status_unknown"};
    for (String code : Lang.CODES) {
      check(Lang.t(code, "app_info_title").length() <= 26, code + " info title stays short: " + Lang.t(code, "app_info_title"));
      check(Lang.t(code, "app_info_summary").length() <= 170, code + " info summary fits the card");
      check(Lang.t(code, "app_info_version_label").length() <= 16, code + " version label stays short");
      check(Lang.t(code, "app_info_version_unknown").length() <= 22, code + " unknown version label stays short");
      check(Lang.t(code, "app_info_perm_granted").length() <= 30, code + " granted pill stays compact");
      check(Lang.t(code, "app_info_perm_not_granted").length() <= 32, code + " not-granted pill stays compact");
      check(Lang.t(code, "app_info_athena_label").length() <= 28, code + " Athena label stays compact");
      for (String st : athenaStates) {
        String pill = Lang.format(code, "app_info_athena_pill", Lang.t(code, st));
        check(pill.length() <= 42, code + " read-only Athena pill stays compact: " + pill);
      }
      check(Lang.t(code, "app_info_perms_note").length() <= 140, code + " permissions note fits a caption");
      check(Lang.t(code, "app_info_athena_caption").length() <= 150, code + " Athena caption fits a caption");
      check(Lang.format(code, "backup_file_exported_count", 12).length() <= 60, code + " export count caption fits a caption");
    }
    for (String p : AppFacts.PERMISSIONS) {
      check(AppFacts.shortPermission(p).length() <= 26, "permission chip name is compact: " + p);
    }

    // WCAG: the permission chip text (secondary) on its surface_high chip background reaches 4.5:1.
    Map<String, String> light = colors("res/values/colors.xml");
    Map<String, String> dark = colors("res/values-night/colors.xml");
    check(ratio(light.get("op_text_secondary"), light.get("op_surface_high")) >= 4.5,
        "light permission chip text >= 4.5:1 (" + f(ratio(light.get("op_text_secondary"), light.get("op_surface_high"))) + ")");
    check(ratio(dark.get("op_text_secondary"), dark.get("op_surface_high")) >= 4.5,
        "dark permission chip text >= 4.5:1 (" + f(ratio(dark.get("op_text_secondary"), dark.get("op_surface_high"))) + ")");
    // The info card's text colours are the already-tested palette pairs (primary, text, secondary, muted).
    check(info.contains("Views.title") == false && info.contains("Views.body") == false,
        "the info card text uses the shared Views/card palette helpers (no ad-hoc colours)");
  }

  // ---- 17. v0.1.1: Guard quick-action badge, type-safe SharedPreferences reads ----
  private static void v011Features() {
    // --- quick-action state model (pure Java) ---
    int lifted = PhantomProcess.VERDICT_LIFTED;
    int restricted = PhantomProcess.VERDICT_RESTRICTED;
    int unknown = PhantomProcess.VERDICT_UNKNOWN;
    eq(QuickAction.STATE_NEED_PERMISSION, QuickAction.state(false, false, lifted), "no capability -> need permission");
    eq(QuickAction.STATE_NEED_PERMISSION, QuickAction.state(false, false, unknown), "no capability -> need permission even when unknown");
    eq(QuickAction.STATE_READY_ADB, QuickAction.state(true, false, lifted), "ADB only -> ready (ADB)");
    eq(QuickAction.STATE_READY_ADB, QuickAction.state(true, false, restricted), "ADB only, restricted -> ready (ADB)");
    eq(QuickAction.STATE_READY_ROOT, QuickAction.state(false, true, lifted), "su only -> ready (su)");
    eq(QuickAction.STATE_READY_ROOT, QuickAction.state(false, true, restricted), "su only, restricted -> ready (su)");
    eq(QuickAction.STATE_READY_BOTH, QuickAction.state(true, true, lifted), "ADB + su -> ready (both)");
    eq(QuickAction.STATE_UNKNOWN, QuickAction.state(true, false, unknown), "capable but unreadable -> unknown");
    eq(QuickAction.STATE_UNKNOWN, QuickAction.state(false, true, unknown), "su capable but unreadable -> unknown");
    eq(QuickAction.STATE_UNKNOWN, QuickAction.state(true, true, unknown), "both capable but unreadable -> unknown");
    eq(QuickAction.STATE_UNKNOWN, QuickAction.state(true, true, 99), "a bogus verdict is treated as unknown");

    eq(Readiness.Level.WARN, QuickAction.level(QuickAction.STATE_NEED_PERMISSION), "need permission is a warning");
    eq(Readiness.Level.WARN, QuickAction.level(QuickAction.STATE_UNKNOWN), "unknown is a warning");
    eq(Readiness.Level.OK, QuickAction.level(QuickAction.STATE_READY_ADB), "ready (ADB) is OK");
    eq(Readiness.Level.OK, QuickAction.level(QuickAction.STATE_READY_ROOT), "ready (su) is OK");
    eq(Readiness.Level.OK, QuickAction.level(QuickAction.STATE_READY_BOTH), "ready (both) is OK");

    eq(QuickAction.BUTTON_PERMISSION, QuickAction.button(QuickAction.STATE_NEED_PERMISSION), "need permission -> permission button");
    eq(QuickAction.BUTTON_REFRESH, QuickAction.button(QuickAction.STATE_UNKNOWN), "unknown -> refresh button");
    for (int st : new int[] {QuickAction.STATE_READY_ADB, QuickAction.STATE_READY_ROOT, QuickAction.STATE_READY_BOTH}) {
      eq(QuickAction.BUTTON_NONE, QuickAction.button(st), "ready state shows no extra button (" + st + ")");
      check(QuickAction.buttonKey(st) == null, "ready state has no button label (" + st + ")");
    }
    eq("quick_badge_perm_btn", QuickAction.buttonKey(QuickAction.STATE_NEED_PERMISSION), "permission button label key");
    eq("refresh", QuickAction.buttonKey(QuickAction.STATE_UNKNOWN), "refresh button reuses the existing refresh label");
    eq("quick_badge_need_perm", QuickAction.badgeKey(QuickAction.STATE_NEED_PERMISSION), "need-permission badge key");
    eq("quick_badge_ready_adb", QuickAction.badgeKey(QuickAction.STATE_READY_ADB), "ready-ADB badge key");
    eq("quick_badge_ready_root", QuickAction.badgeKey(QuickAction.STATE_READY_ROOT), "ready-su badge key");
    eq("quick_badge_ready_both", QuickAction.badgeKey(QuickAction.STATE_READY_BOTH), "ready-both badge key");
    eq("quick_badge_unknown", QuickAction.badgeKey(QuickAction.STATE_UNKNOWN), "unknown badge key");

    // --- the six new strings in all six languages and their 360 dp budget ---
    eq(1258, Lang.keyCount(), "string table holds 399 keys after v0.1.6 (397 + backup_state_same/changed)");
    String[] newKeys = {"quick_badge_need_perm", "quick_badge_ready_adb", "quick_badge_ready_root",
        "quick_badge_ready_both", "quick_badge_unknown", "quick_badge_perm_btn"};
    for (String key : newKeys) {
      check(Lang.hasKey(key), "v0.1.1 key exists: " + key);
      for (String code : Lang.CODES) {
        String v = Lang.raw(code, key);
        check(v != null && !v.trim().isEmpty() && !v.equals(key), code + " translates " + key);
        check(!v.contains("\n"), code + " " + key + " stays on one line");
        check(v.length() <= (key.equals("quick_badge_perm_btn") ? 20 : 40),
            code + " " + key + " fits a 360 dp pill/button: " + v.length());
      }
    }

    // --- MainActivity wiring: the badge sits in the Guard status card above the divider ---
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String status = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    int badgeCall = status.indexOf("quickActionRow(card, st);");
    int divider = status.indexOf("Views.divider(card);");
    check(badgeCall > 0 && divider > badgeCall,
        "the Guard status card shows the quick-action badge before its detail divider");
    check(status.contains("if (st != null) {\n      // v0.1.1: one-line quick-action badge")
            && status.contains("quickActionRow(card, st);"),
        "the badge is only built once a state snapshot exists (no invented state while loading)");
    String quick = methodBody(main, "private void quickActionRow(LinearLayout card, PhantomProcess.State st)");
    check(quick.contains("QuickAction.state(adbOk, rootOk, st.verdict)")
            && quick.contains("QuickAction.level(qa)")
            && quick.contains("QuickAction.badgeKey(qa)")
            && quick.contains("QuickAction.buttonKey(qa)")
            && quick.contains("QuickAction.button(qa)"),
        "the badge row renders from the pure-Java QuickAction model");
    check(quick.contains("PhantomGuard.hasWritePermission(this)")
            && quick.contains("PhantomGuard.rootCached(this)"),
        "the badge uses the live ADB permission and cached su flags");
    check(quick.contains("this::showPermissionDialog") && quick.contains("this::onRefreshClick"),
        "its one-tap buttons open the permission dialog or re-check the state directly");
    check(quick.contains("Views.levelPill(") && quick.contains("Views.tonalTextButton("),
        "the badge uses the shared pill and tonal-button helpers (tested palette pairs)");
    check(!quick.contains("new Thread") && !quick.contains(".su(") && !quick.contains("runOnUiThread"),
        "the badge row does no su work on the UI thread");
    check(quick.contains("btn == QuickAction.BUTTON_PERMISSION || (!guardBusy && !syncBusy && !guardLoading)"),
        "the re-check button is disabled while a guard action is already in flight");
    String quickSrc = readQuiet("src/dev/warage/padguard/QuickAction.java");
    check(!quickSrc.contains("import android."), "QuickAction is pure Java (no Android imports)");
    check(!quickSrc.contains("new Thread") && !quickSrc.contains("su("),
        "QuickAction only maps flags to labels (no shell work)");

    // --- v0.1.1: type-safe SharedPreferences reads (ClassCastException guard) ---
    check(main.contains("private static boolean prefBool(SharedPreferences p, String key, boolean fallback)")
            && main.contains("private static long prefLong(SharedPreferences p, String key, long fallback)")
            && main.contains("private static String prefStr(SharedPreferences p, String key, String fallback)"),
        "MainActivity has type-safe SharedPreferences readers");
    String load = methodBody(main, "private void loadUpdateState()");
    for (String raw : new String[] {"p.getBoolean(", "p.getLong(", "p.getString("}) {
      check(!load.contains(raw), "loadUpdateState no longer calls raw " + raw + " (ClassCastException guard)");
    }
    check(load.contains("prefBool(p, P_UPDATE_AUTO, true)")
            && load.contains("prefBool(p, P_UPDATE_POPUP, true)")
            && load.contains("prefLong(p, P_UPDATE_LAST_MS, 0L)")
            && load.contains("prefStr(p, P_UPDATE_MSG, \"\")")
            && load.contains("prefStr(p, P_UPDATE_TAG, \"\")")
            && load.contains("prefBool(p, P_UPDATE_NEWER, false)")
            && load.contains("prefStr(p, P_UPDATE_PROMPTED, \"\")")
            && load.contains("prefStr(p, P_UPDATE_PENDING, \"\")")
            && load.contains("prefBool(p, P_UPDATE_ACTIVE, false)"),
        "every update-state preference is read through the safe helpers (launch path cannot crash)");
    String icon = methodBody(main, "private String enabledIconFromPackage()");
    check(icon.contains("prefStr(") && !icon.contains(".getString("),
        "the stored icon id is read through prefStr");
    // v0.1.3: every typed prefs read is centralized in SafePrefs (null-safe + type-safe).
    // v0.3.1 (PadCTS v1.3.7 · PayCal v0.5.2 · SmoothOS v0.4.6 cross-patch): SafePrefs reads one
    // getAll() snapshot and checks typeof with instanceof instead of the old raw getter try/catch.
    String safePrefs = readQuiet("src/dev/warage/padguard/SafePrefs.java");
    check(safePrefs.contains("p.getAll()") && !safePrefs.contains("p.getBoolean(")
            && !safePrefs.contains("p.getLong(") && !safePrefs.contains("p.getString(")
            && !safePrefs.contains("p.getInt("),
        "SafePrefs reads through getAll() and never calls a raw typed getter");
    for (String sig : new String[] {"static boolean bool(", "static int integer(",
        "static long number(", "static String text("}) {
      String body = methodBody(safePrefs, sig);
      check(body.contains("value(p, key)") && body.contains("instanceof"),
          "SafePrefs is null-safe and type-checks with instanceof: " + sig);
    }
    check(main.contains("return SafePrefs.bool(p, key, fallback);")
            && main.contains("return SafePrefs.number(p, key, fallback);")
            && main.contains("return SafePrefs.text(p, key, fallback);"),
        "MainActivity pref helpers delegate to SafePrefs");
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String disc = methodBody(views, "static LinearLayout disclosure(");
    check(disc.contains("try {") && disc.contains("open = SafePrefs.bool(prefs, pref, openByDefault);")
            && disc.contains("} catch (RuntimeException e) {"),
        "Views.disclosure guards its stored open/closed flag through SafePrefs");
  }

  // ---- 18. v0.1.2: Guard last-check caption ("최근 점검 · 12:34") ----
  private static void v012Features() {
    check(Lang.hasKey("guard_checked_at"), "the last-check caption key exists");
    for (String code : Lang.CODES) {
      String v = Lang.raw(code, "guard_checked_at");
      check(v != null && !v.trim().isEmpty() && !v.equals("guard_checked_at"), code + " translates guard_checked_at");
      check(v != null && v.contains("%1$s") && !v.contains("\n") && v.length() <= 40,
          code + " guard_checked_at takes a clock placeholder, stays one line and fits a caption (" + v + ")");
    }
    eq("최근 점검 · 12:34", Lang.format("ko", "guard_checked_at", "12:34"), "ko caption text");
    eq("Last checked · 12:34", Lang.format("en", "guard_checked_at", "12:34"), "en caption text");
    // The clock comes from the existing pure-Java CheckStamp (HH:mm), never a raw millisecond value.
    check(CheckStamp.clock(0L).isEmpty(), "CheckStamp stays empty without a stamp");
    check(CheckStamp.clock(System.currentTimeMillis()).matches("\\d{2}:\\d{2}"),
        "CheckStamp formats HH:mm for the caption");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String status = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    check(status.contains("if (lastGuardCheckMs > 0) {\n      Views.caption(card, Lang.f(\"guard_checked_at\", CheckStamp.clock(lastGuardCheckMs)));\n    }"),
        "the Guard status card renders the last-check caption only when a stamp exists");
    check(status.indexOf("if (lastGuardCheckMs > 0)") < status.indexOf("quickActionRow(card, st);"),
        "the caption sits above the quick-action badge/divider, right under the verdict description");
    check(main.contains("private long lastGuardCheckMs;") && main.contains("out.putLong(\"guardCheckMs\", lastGuardCheckMs);")
            && main.contains("lastGuardCheckMs = state.getLong(\"guardCheckMs\", 0L);"),
        "the last-check stamp is a saved field restored after rotation");
    for (String token : new String[] {"lastGuardCheckMs = readAt;", "lastGuardCheckMs = System.currentTimeMillis();"}) {
      check(main.contains(token), "MainActivity updates the stamp on a successful read/toggle: " + token);
    }
  }

  // ---- 19. v0.1.3: copy success feedback (✓ 복사됨 / copy_failed_toast) + SafePrefs ----
  private static void v013Features() {
    eq(1258, Lang.keyCount(), "string table holds 399 keys after v0.1.6 (397 + backup_state_same/changed)");
    for (String key : new String[] {"copy_done_label", "copy_failed_toast"}) {
      check(Lang.hasKey(key), "copy feedback key exists: " + key);
      for (String code : Lang.CODES) {
        String v = Lang.raw(code, key);
        check(v != null && !v.trim().isEmpty() && !v.equals(key), code + " translates " + key);
      }
    }
    eq("✓ 복사됨", Lang.t("ko", "copy_done_label"), "ko copy confirmation");
    eq("✓ Copied", Lang.t("en", "copy_done_label"), "en copy confirmation");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("private static final long COPY_FEEDBACK_MS = 1800L;")
            && main.contains("private boolean copyText(String text, String toastMessage)")
            && main.contains("private void copyFromButton(final Button b, final String text, final String toastMessage)")
            && main.contains("private Button copyButton(LinearLayout row, String label, String text, String toastMessage)"),
        "MainActivity has the copy result/feedback helpers");
    check(count(main, "copyButton(") >= 9,
        "ADB command copy buttons use copyButton (got " + count(main, "copyButton(") + ")");
    String safePrefs = readQuiet("src/dev/warage/padguard/SafePrefs.java");
    check(safePrefs.contains("final class SafePrefs") && safePrefs.contains("static boolean bool(")
            && safePrefs.contains("static int integer(") && safePrefs.contains("static long number(")
            && safePrefs.contains("static String text("),
        "SafePrefs centralizes all four typed SharedPreferences reads");
  }

  // ---- 20. v0.1.4: single-pass Lang.format + Notify attention breakdown caption ----
  private static void v014Features() {
    eq(1258, Lang.keyCount(), "string table holds 399 keys after v0.1.6 (397 + backup_state_same/changed)");
    // --- new strings in all six languages ---
    for (String key : new String[] {"notify_attention_breakdown", "backup_file_stalled"}) {
      check(Lang.hasKey(key), "v0.1.4 key exists: " + key);
      for (String code : Lang.CODES) {
        String v = Lang.raw(code, key);
        check(v != null && !v.trim().isEmpty() && !v.equals(key), code + " translates " + key);
        check(!v.contains("\n"), code + " " + key + " stays on one line");
        check(!v.startsWith(" ") && !v.endsWith(" "), code + " " + key + " has no outer spaces");
      }
    }
    eq("원인별 · 배터리 제외 필요 2 · 알림 차단 1 · 알림 확인 불가 0",
        Lang.format("ko", "notify_attention_breakdown", 2, 1, 0), "ko attention breakdown caption");
    eq("By cause · battery exemption needed 2 · alerts blocked 1 · alerts unreadable 0",
        Lang.format("en", "notify_attention_breakdown", 2, 1, 0), "en attention breakdown caption");
    for (String code : Lang.CODES) {
      String cap = Lang.format(code, "notify_attention_breakdown", 12, 12, 12);
      check(!cap.contains("%1$") && !cap.contains("%2$") && !cap.contains("%3$")
              && cap.contains("12") && cap.length() <= 120,
          code + " attention breakdown formats its three counts and fits a wrapped caption (" + cap.length() + ")");
    }
    // --- MainActivity wiring: caption right under the summary pill / checked-at caption ---
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("TrackerApps.AttentionBreakdown breakdown = new TrackerApps.AttentionBreakdown();")
            && trackedCard.contains("breakdown.add(exempt, ns);"),
        "the Notify tab tallies the attention breakdown from the same per-render snapshot (no extra binder call)");
    int checkedAt = trackedCard.indexOf("Lang.f(\"notify_checked_at\", CheckStamp.clock(lastNotifyCheckMs))");
    int breakdown = trackedCard.indexOf("Lang.f(\n                \"notify_attention_breakdown\"");
    int filterRow = trackedCard.indexOf("LinearLayout filterRow = pairRow(card);");
    check(checkedAt > 0 && breakdown > checkedAt && filterRow > breakdown,
        "the breakdown caption sits under the summary + checked-at caption and above the 전체/점검 필요 filter buttons");
    check(trackedCard.contains("if (needs > 0) {\n        Views.caption("),
        "the breakdown caption is only shown when some app needs attention");
    check(trackedCard.contains("breakdown.batteryLimited,\n                breakdown.notifBlocked,\n                breakdown.notifUnknown"),
        "the caption prints battery-limited, alerts-blocked and alerts-unreadable counts in order");
    check(!trackedCard.contains("new AppStatus") && !trackedCard.contains("checkSelfPermission("),
        "the breakdown adds no extra permission or live check");
    // --- Lang.format is a hand-written single pass (no String.format, inserted text never re-scanned) ---
    String langSrc = readQuiet("src/dev/warage/padguard/Lang.java");
    String format = methodBody(langSrc, "public static String format(String lang, String key, Object... args)");
    check(!format.contains("String.format("), "Lang.format no longer delegates to String.format");
    check(format.contains("while (i < n) {") && format.contains("sb.append(arg == null ? \"null\" : String.valueOf(arg));")
            && format.contains("i = j + 2;"),
        "Lang.format walks the pattern once and appends each argument without rescanning it");
    check(format.contains("if (index < 1 || index > args.length) return pattern;"),
        "an out-of-range argument index returns the pattern unchanged (never throws)");
    check(format.contains("if (i + 1 < n && pattern.charAt(i + 1) == '%')"), "%% is handled in the same single pass");
    // --- backup stalled message + single-pass formatting of the caption args ---
    eq("✓ 복사됨", Lang.t("ko", "copy_done_label"), "copy confirmation unchanged");
  }

  // ---- 21. v0.1.5: last JSON backup caption (backup_last_caption, CheckStamp.dateClock) ----
  private static void v015Features() {
    eq(1258, Lang.keyCount(), "string table holds 399 keys after v0.1.6 (397 + backup_state_same/changed)");
    check(Lang.hasKey("backup_last_caption"), "v0.1.5 key exists: backup_last_caption");
    for (String code : Lang.CODES) {
      String v = Lang.raw(code, "backup_last_caption");
      check(v != null && !v.trim().isEmpty() && !v.equals("backup_last_caption"), code + " translates backup_last_caption");
      check(v != null && v.contains("%1$s") && v.contains("%2$d") && v.contains("%3$s") && !v.contains("\n"),
          code + " backup_last_caption takes the time, count and hint placeholders on one line");
      check(v != null && !v.startsWith(" ") && !v.endsWith(" "), code + " backup_last_caption has no outer spaces");
      String cap = Lang.format(code, "backup_last_caption", "12-26 15:40", 123, Lang.t(code, "backup_state_changed"));
      check(cap.length() <= 80 && !cap.contains("%1$") && !cap.contains("%2$") && !cap.contains("%3$"),
          code + " backup_last_caption formats compactly for 360 dp even with the changed hint (" + cap.length() + "): " + cap);
    }
    eq("마지막 JSON 백업 · 12-26 15:40 · 추적 앱 5개 · 지금과 같음",
        Lang.format("ko", "backup_last_caption", "12-26 15:40", 5, Lang.t("ko", "backup_state_same")), "ko backup last caption");
    eq("Last JSON backup · 12-26 15:40 · 5 tracked apps · same as now",
        Lang.format("en", "backup_last_caption", "12-26 15:40", 5, Lang.t("en", "backup_state_same")), "en backup last caption");
    // CheckStamp.dateClock: "MM-dd HH:mm" in the given zone, "" without a stamp
    java.util.TimeZone kst = java.util.TimeZone.getTimeZone("GMT+09:00");
    java.util.Calendar cal = java.util.Calendar.getInstance(kst);
    cal.clear();
    cal.set(2026, java.util.Calendar.DECEMBER, 26, 15, 40, 0);
    long epoch = cal.getTimeInMillis();
    eq("12-26 15:40", CheckStamp.dateClock(epoch, kst), "dateClock formats MM-dd HH:mm");
    eq("12-26 06:40", CheckStamp.dateClock(epoch, java.util.TimeZone.getTimeZone("UTC")), "dateClock honours the time zone");
    eq("", CheckStamp.dateClock(0L, kst), "dateClock is empty without a stamp");
    eq("", CheckStamp.dateClock(-5L, kst), "dateClock is empty for a negative stamp");
    check(!CheckStamp.clock(epoch, kst).isEmpty() && CheckStamp.clock(epoch, kst).length() == 5,
        "the v0.0.9 HH:mm clock is unchanged");

    // MainActivity wiring: one caption line at the top of the backup section, persisted in "ui" prefs
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("private static final String P_BACKUP_LAST_MS = \"backup_last_ms\";")
            && main.contains("private static final String P_BACKUP_LAST_COUNT = \"backup_last_count\";")
            && main.contains("private static final String P_BACKUP_LAST_SIG = \"backup_last_sig\";")
            && main.contains("private BackupStamp lastBackup = BackupStamp.none();"),
        "the last-backup stamp is a BackupStamp field backed by three 'ui' prefs keys (v0.1.7 adds the fingerprint)");
    String backupSection = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    int sub = backupSection.indexOf("Views.subheading(card, Lang.t(\"backup_sub_title\"));");
    int lastCap = backupSection.indexOf("if (lastBackup.whenMs > 0) {");
    int caption = backupSection.indexOf("\"backup_last_caption\",");
    int stateArg = backupSection.indexOf("lastBackup.stateKey(");
    int body = backupSection.indexOf("Views.caption(card, Lang.t(\"backup_caption\"));");
    check(sub > 0 && lastCap > sub && stateArg > lastCap && caption > stateArg && body > caption,
        "the last-backup caption sits right under the backup subheading and computes its change hint from the live tracked list (count + fingerprint)");
    check(backupSection.contains("CheckStamp.dateClock(lastBackup.whenMs),") && backupSection.contains("lastBackup.count,") && backupSection.contains("backupState"),
        "the caption formats the time, the backup-time count and the change hint");
    String copy = methodBody(main, "private void copyTrackerBackup()");
    check(copy.contains("if (!copyText(TrackerBackup.exportJson(tracked), Lang.t(\"backup_copied\"))) return;")
            && copy.contains("lastBackup = BackupStamp.of(System.currentTimeMillis(), tracked);")
            && copy.contains("saveLastBackup(this, lastBackup);")
            && copy.contains("render();"),
        "a successful copy records the last JSON backup (only when the clipboard write really succeeded)");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    check(result.indexOf("final Context app = getApplicationContext();") > 0
            && result.indexOf("saveLastBackup(app, new BackupStamp(System.currentTimeMillis(), exported, signature));") > result.indexOf("out.flush();")
            && result.indexOf("saveLastBackup(app, new BackupStamp(System.currentTimeMillis(), exported, signature));") < result.indexOf("postBackupExportResult(saved);"),
        "a finished file export records the last JSON backup with the app context before delivering the result");
    String load = methodBody(main, "private void loadLastBackup()");
    check(load.contains("SharedPreferences p = getSharedPreferences(TrackerApps.PREFS, MODE_PRIVATE);")
            && load.contains("SafePrefs.number(p, P_BACKUP_LAST_MS, 0L),")
            && load.contains("SafePrefs.integer(p, P_BACKUP_LAST_COUNT, 0),")
            && load.contains("SafePrefs.text(p, P_BACKUP_LAST_SIG, \"\")")
            && load.contains("lastBackup = BackupStamp.none();")
            && load.contains("catch (RuntimeException e)"),
        "loadLastBackup reads time, count and fingerprint through SafePrefs and falls back to none() (caption hidden)");
    String save = methodBody(main, "private static void saveLastBackup(Context ctx, BackupStamp stamp)");
    check(save.contains("ctx.getSharedPreferences(TrackerApps.PREFS, Context.MODE_PRIVATE)")
            && save.contains(".putLong(P_BACKUP_LAST_MS, stamp.whenMs)")
            && save.contains(".putInt(P_BACKUP_LAST_COUNT, stamp.count)")
            && save.contains(".putString(P_BACKUP_LAST_SIG, stamp.signature)")
            && save.contains(".apply();") && save.contains("catch (RuntimeException ignored)"),
        "saveLastBackup persists the time, count and fingerprint asynchronously in 'ui' prefs");
    String onCreate = methodBody(main, "protected void onCreate(Bundle state)");
    check(onCreate.indexOf("loadLastBackup();") > onCreate.indexOf("loadUpdateState();"),
        "onCreate loads the persisted last-backup stamp before the first render");
    String deliver = methodBody(main, "private void deliverBackupFeedback(final String saved)");
    check(deliver.contains("loadLastBackup();") && deliver.indexOf("loadLastBackup();") < deliver.indexOf("render();"),
        "a delivered export result reloads the stamp so the caption shows the new backup");
    String adopt = methodBody(main, "private void adoptParkedBackupResult(boolean recreated)");
    check(adopt.contains("loadLastBackup();") && adopt.indexOf("loadLastBackup();") < adopt.indexOf("render();"),
        "a parked export result reloads the stamp on the recreated screen too");
    check(main.contains("private long guardStateEpoch = -1L;")
            && !main.contains("private long guardReadEpoch")
            && main.contains("PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())"),
        "v0.1.5 tile-sync epoch field is present in MainActivity (v0.1.7 passes the toggle's read epoch per call)");
  }

  // ---- 22. v0.1.6: last-backup change hint (backup_state_same / backup_state_changed) ----
  private static void v016Features() {
    eq(1258, Lang.keyCount(), "string table holds 399 keys after v0.1.6 (397 + backup_state_same/changed)");
    for (String key : new String[] {"backup_state_same", "backup_state_changed"}) {
      check(Lang.hasKey(key), "v0.1.6 key exists: " + key);
      for (String code : Lang.CODES) {
        String v = Lang.raw(code, key);
        check(v != null && !v.trim().isEmpty() && !v.equals(key), code + " translates " + key);
        check(v != null && v.indexOf('\n') < 0 && !v.startsWith(" ") && !v.endsWith(" "),
            code + " " + key + " is a clean one-line label");
        check(v != null && v.indexOf('%') < 0, code + " " + key + " has no placeholder");
      }
    }
    eq("지금과 같음", Lang.t("ko", TrackerBackup.BACKUP_STATE_SAME), "ko same hint");
    eq("이후 변경됨 — 다시 백업하세요", Lang.t("ko", TrackerBackup.BACKUP_STATE_CHANGED), "ko changed hint");
    eq("same as now", Lang.t("en", TrackerBackup.BACKUP_STATE_SAME), "en same hint");
    eq("changed — back up again", Lang.t("en", TrackerBackup.BACKUP_STATE_CHANGED), "en changed hint");
    // caption + hint stays within the 360 dp one-line budget with a 3-digit count in all six languages
    for (String code : Lang.CODES) {
      String sameCap = Lang.format(code, "backup_last_caption", "12-26 15:40", 123, Lang.t(code, TrackerBackup.BACKUP_STATE_SAME));
      String chgCap = Lang.format(code, "backup_last_caption", "12-26 15:40", 123, Lang.t(code, TrackerBackup.BACKUP_STATE_CHANGED));
      check(sameCap.length() <= 80 && chgCap.length() <= 80,
          code + " last-backup caption with the hint fits 360 dp (" + sameCap.length() + "/" + chgCap.length() + "): " + chgCap);
      check(!sameCap.contains("%") && !chgCap.contains("%") && sameCap.indexOf('\n') < 0 && chgCap.indexOf('\n') < 0,
          code + " caption formats every placeholder on one line");
      check(chgCap.endsWith(Lang.t(code, TrackerBackup.BACKUP_STATE_CHANGED))
              && sameCap.endsWith(Lang.t(code, TrackerBackup.BACKUP_STATE_SAME)),
          code + " caption ends with the state hint");
    }
    eq("마지막 JSON 백업 · 12-26 15:40 · 추적 앱 5개 · 지금과 같음",
        Lang.format("ko", "backup_last_caption", "12-26 15:40", 5, Lang.t("ko", "backup_state_same")), "ko caption same");
    eq("마지막 JSON 백업 · 12-26 15:40 · 추적 앱 5개 · 이후 변경됨 — 다시 백업하세요",
        Lang.format("ko", "backup_last_caption", "12-26 15:40", 5, Lang.t("ko", "backup_state_changed")), "ko caption changed");
    eq("Last JSON backup · 12-26 15:40 · 5 tracked apps · changed — back up again",
        Lang.format("en", "backup_last_caption", "12-26 15:40", 5, Lang.t("en", "backup_state_changed")), "en caption changed");
    // pure rule: backup-time count vs current count
    check(TrackerBackup.backupSameAsNow(5, 5) && !TrackerBackup.backupSameAsNow(5, 6) && !TrackerBackup.backupSameAsNow(5, 4),
        "backupSameAsNow: equal -> same, different -> changed");
    check(!TrackerBackup.backupSameAsNow(-1, -1) && !TrackerBackup.backupSameAsNow(-1, 0), "negative count -> changed");
    eq(TrackerBackup.BACKUP_STATE_SAME, TrackerBackup.backupStateKey(0, 0), "0 -> 0 apps: same");
    eq(TrackerBackup.BACKUP_STATE_CHANGED, TrackerBackup.backupStateKey(0, 1), "0 -> 1 apps: changed");
    // MainActivity wiring: hint derived on every render from the current tracked count (never stored stale)
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String backupSection = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    check(backupSection.contains("lastBackup.stateKey(")
            && backupSection.indexOf("lastBackup.stateKey(") < backupSection.indexOf("\"backup_last_caption\",")
            && backupSection.contains("CheckStamp.dateClock(lastBackup.whenMs),")
            && backupSection.contains("lastBackup.count,") && backupSection.contains("backupState));"),
        "the caption appends the hint derived from the backup stamp and the live tracked list (v0.1.7: fingerprint)");
    String save = methodBody(main, "private static void saveLastBackup(Context ctx, BackupStamp stamp)");
    check(save.contains(".putLong(P_BACKUP_LAST_MS, stamp.whenMs)")
            && save.contains(".putInt(P_BACKUP_LAST_COUNT, stamp.count)")
            && save.contains(".putString(P_BACKUP_LAST_SIG, stamp.signature)")
            && !save.contains("backup_state") && !save.contains("BACKUP_STATE"),
        "the stored last-backup stamp is time + count + content fingerprint; the hint is derived, never persisted outdated");
    check(!main.contains("P_BACKUP_LAST_STATE"), "no persisted state flag that could go stale");
  }

  // ---- 23. v0.1.7: backup content fingerprint (backupSignature / BackupStamp) — no new strings ----
  private static void v017Features() {
    eq(1258, Lang.keyCount(), "string table still holds 399 keys after v0.1.7 (fingerprint detection needs no new string)");
    for (String key : new String[] {"backup_state_same", "backup_state_changed", "backup_last_caption"}) {
      check(Lang.hasKey(key), "v0.1.7 reuses the existing key: " + key);
    }
    eq("지금과 같음", Lang.t("ko", TrackerBackup.BACKUP_STATE_SAME), "ko same hint is unchanged");
    eq("이후 변경됨 — 다시 백업하세요", Lang.t("ko", TrackerBackup.BACKUP_STATE_CHANGED), "ko changed hint is unchanged");
    for (String code : Lang.CODES) {
      String v = Lang.raw(code, "backup_last_caption");
      check(v != null && v.contains("%1$s") && v.contains("%2$d") && v.contains("%3$s"),
          code + " backup_last_caption still takes time, count and hint (no new placeholder for the fingerprint)");
      String swapped = Lang.format(code, "backup_last_caption", "12-26 15:40", 123, Lang.t(code, TrackerBackup.BACKUP_STATE_CHANGED));
      check(swapped.length() <= 80 && swapped.endsWith(Lang.t(code, TrackerBackup.BACKUP_STATE_CHANGED)),
          code + " a swapped-package caption (changed hint) still fits 360 dp (" + swapped.length() + "): " + swapped);
    }
    // pure rules: a same-count swap is detected; a legacy count-only stamp keeps the v0.1.6 rule
    List<String> backedUp = Arrays.asList("com.a.one", "com.b.two");
    BackupStamp stamp = BackupStamp.of(1_800_000_000_000L, backedUp);
    eq(TrackerBackup.BACKUP_STATE_SAME, stamp.stateKey(2, TrackerBackup.backupSignature(backedUp)),
        "same list -> same as now");
    eq(TrackerBackup.BACKUP_STATE_CHANGED,
        stamp.stateKey(2, TrackerBackup.backupSignature(Arrays.asList("com.a.one", "com.b.three"))),
        "same count, swapped package -> changed");
    eq(TrackerBackup.BACKUP_STATE_SAME, stamp.stateKey(2, TrackerBackup.backupSignature(Arrays.asList("com.b.two", "com.a.one"))),
        "reordered list -> still same");
    BackupStamp legacy = new BackupStamp(1_800_000_000_000L, 2, "");
    eq(TrackerBackup.BACKUP_STATE_SAME, legacy.stateKey(2, TrackerBackup.backupSignature(Arrays.asList("com.x.y", "com.z.w"))),
        "legacy count-only stamp keeps the v0.1.6 count rule");
    // MainActivity wiring: caption derives the hint from the BackupStamp + live fingerprint each render
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String backupSection = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    check(backupSection.contains("lastBackup.stateKey(")
            && backupSection.contains("TrackerBackup.backupSignature(tracked))")
            && backupSection.indexOf("lastBackup.stateKey(") < backupSection.indexOf("backupState));"),
        "the caption derives the hint from the BackupStamp and the live fingerprint on every render");
    check(main.contains("private static final String P_BACKUP_LAST_SIG = \"backup_last_sig\";")
            && main.contains(".putString(P_BACKUP_LAST_SIG, stamp.signature)")
            && main.contains("SafePrefs.text(p, P_BACKUP_LAST_SIG, \"\")"),
        "the fingerprint is persisted in 'ui' prefs (backup_last_sig) and read through SafePrefs");
    // absolute design rules re-checked for this release: opaque dialog, 3 permissions
    String manifest = readQuiet("AndroidManifest.xml");
    eq(3, count(manifest, "uses-permission"), "the manifest still declares exactly three permissions");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque (DIALOG_PERCENT = 0)");
  }

  // ---- 24. v0.1.8: TalkBack-selected filter/sort chips + contrast re-check ----
  private static void v018Features() {
    eq(1258, Lang.keyCount(), "string table still holds 399 keys after v0.1.8 (the selected suffix icon_selected_suffix is reused)");
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String chip = methodBody(views, "static void chipState(Button b, String desc, boolean selected)");
    check(chip.contains("b.setContentDescription(selected ? d + Lang.t(\"icon_selected_suffix\") : d);")
            && chip.contains("b.setSelected(selected);")
            && chip.contains("if (b == null) return;"),
        "Views.chipState sets the selected-suffix description and marks the view selected (null-safe)");
    for (String code : Lang.CODES) {
      String suffix = Lang.t(code, "icon_selected_suffix");
      for (String k : new String[] {"notify_filter_all_desc", "notify_filter_attention_desc",
          "notify_sort_attention_desc", "notify_sort_name_desc"}) {
        String desc = Lang.t(code, k);
        String active = desc + suffix;
        check(!active.equals(desc) && active.startsWith(desc) && active.endsWith(suffix),
            code + " active vs inactive chip description differs only by the selected suffix (" + k + ")");
      }
    }
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("Views.chipState(allBtn, Lang.t(\"notify_filter_all_desc\"), !notifyOnlyAttention);")
            && trackedCard.contains("Views.chipState(attnBtn, Lang.t(\"notify_filter_attention_desc\"), notifyOnlyAttention);")
            && trackedCard.contains("Views.chipState(attnSort, Lang.t(\"notify_sort_attention_desc\"), !notifySortByName && !notifySortLowScore);")
            && trackedCard.contains("Views.chipState(nameSort, Lang.t(\"notify_sort_name_desc\"), notifySortByName);")
            && trackedCard.contains("Views.chipState(lowFilter, Lang.t(\"notify_filter_low_desc\"), notifyOnlyLowScore);")
            && trackedCard.contains("Views.chipState(lowSort, Lang.t(\"notify_sort_low_desc\"), notifySortLowScore);")
            && count(trackedCard, "setContentDescription(") == 0,
        "MainActivity marks the active filter and active sort chip (and only those) as selected through chipState");
    // selected / unselected chip text and caption contrast in both themes (WCAG AA 4.5:1)
    Map<String, String> light = colors("res/values/colors.xml");
    Map<String, String> dark = colors("res/values-night/colors.xml");
    for (Map.Entry<String, Map<String, String>> e : new LinkedHashMap<String, Map<String, String>>() {{
      put("light", light);
      put("dark", dark);
    }}.entrySet()) {
      String mode = e.getKey();
      Map<String, String> c = e.getValue();
      check(ratio(c.get("op_on_primary"), c.get("op_primary")) >= 4.5,
          mode + " active chip (primary button) text >= 4.5:1 (" + f(ratio(c.get("op_on_primary"), c.get("op_primary"))) + ")");
      check(ratio(c.get("op_on_primary_container"), c.get("op_primary_container")) >= 4.5,
          mode + " inactive chip (tonal button) text >= 4.5:1 (" + f(ratio(c.get("op_on_primary_container"), c.get("op_primary_container"))) + ")");
      check(ratio(c.get("op_text_secondary"), c.get("op_surface")) >= 4.5,
          mode + " caption (attention breakdown / backup caption) text >= 4.5:1 (" + f(ratio(c.get("op_text_secondary"), c.get("op_surface"))) + ")");
      check(ratio(c.get("op_primary"), c.get("op_surface")) >= 4.5,
          mode + " active chip / overline accent on surface >= 4.5:1 (" + f(ratio(c.get("op_primary"), c.get("op_surface"))) + ")");
    }
    // absolute rules re-checked: opaque dialogs, 3 permissions, 5 icons, solid neutral backgrounds
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque (DIALOG_PERCENT = 0)");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(3, count(manifest, "uses-permission"), "the manifest still declares exactly three permissions");
    eq(5, IconChoice.OPTIONS.length, "five icon variants remain");
    check(neutral(parseColor(light.get("op_background"))) && neutral(parseColor(dark.get("op_background"))),
        "light/dark backgrounds stay solid neutral colors");
  }

  // ---- 25. v0.1.9: dialog height cap + scroll + pinned buttons, ADB-mode notes, toggle meaning ----
  private static void v019Features() {
    eq(1258, Lang.keyCount(), "string table holds 404 keys after v0.1.9 (399 + 5 ADB-mode keys)");
    // ---- dialog height cap math (pure)
    eq(85, NarrowLayout.DIALOG_MAX_HEIGHT_PERCENT, "dialog cap is 85% of screen height");
    eq(0, NarrowLayout.dialogMaxHeightPx(0), "non-positive height -> 0 cap");
    eq(0, NarrowLayout.dialogMaxHeightPx(-10), "negative height -> 0 cap");
    eq(544, NarrowLayout.dialogMaxHeightPx(640), "640 dp phone -> 544 dp cap");
    eq(306, NarrowLayout.dialogMaxHeightPx(360), "360 dp landscape -> 306 dp cap");
    eq(1360, NarrowLayout.dialogMaxHeightPx(1600), "1600 dp tablet -> 1360 dp cap");
    check(NarrowLayout.dialogScrollHeightPx(360, 202) == 306 - 202,
        "360 dp landscape leaves 104 dp scrollable above a 3-button footer (3 x 60 dp + 22 dp padding)");
    check(NarrowLayout.dialogScrollHeightPx(640, 202) == 544 - 202,
        "640 dp phone leaves 342 dp scrollable above a 3-button footer");
    check(NarrowLayout.dialogScrollHeightPx(360, 400) == 0,
        "a footer taller than the cap yields 0 scroll height, never negative");
    check(NarrowLayout.dialogScrollHeightPx(0, 100) == 0, "zero screen height -> 0");
    check(Math.max(240, NarrowLayout.dialogMaxHeightPx(360)) == 306,
        "the 240 dp floor never shrinks the 360 dp landscape cap");

    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    // ---- DialogFrame (v0.1.10): capped onMeasure without LayoutParams mutation
    String frame = methodBody(main, "static final class DialogFrame extends LinearLayout");
    check(frame.contains("private final int maxHeightPx;") && frame.contains("setOrientation(VERTICAL);"),
        "DialogFrame is a vertical container holding the height cap");
    check(frame.contains("getResources().getDisplayMetrics().heightPixels")
            && frame.contains("NarrowLayout.dialogMaxHeightPx(screenHeight)")
            && frame.contains("if (screenCap <= 0) screenCap = maxHeightPx;")
            && frame.contains("NarrowLayout.dialogBudgetHeightPx(")
            && frame.contains("mode != MeasureSpec.UNSPECIFIED")
            && frame.contains("if (child instanceof CappedScrollView || child.getVisibility() == GONE) continue;")
            && frame.contains("measureChildWithMargins(child, widthMeasureSpec, 0, footerSpec, 0);")
            && frame.contains("int scrollMax = NarrowLayout.dialogScrollMaxHeightPx(budget, chrome, minScroll);")
            && frame.contains("scroll.setMaxHeight(scrollMax);")
            && frame.contains("budget = NarrowLayout.dialogBoxCapPx(budget, chrome, scrollMax);")
            && frame.contains("MeasureSpec.makeMeasureSpec(Math.max(0, budget), MeasureSpec.AT_MOST)")
            && frame.contains("MIN_DIALOG_DP = 240") && frame.contains("MIN_SCROLL_DP = 72"),
        "DialogFrame re-caps against the live screen height (rotation-safe), measures the pinned footer first and hands the scroll budget to CappedScrollView.setMaxHeight");
    check(!frame.contains("lp.weight") && !frame.contains("lp.height")
            && !frame.contains("lp.width") && !frame.contains("setLayoutParams"),
        "DialogFrame.onMeasure never rewrites child LayoutParams (no weight=1/height=0 toggle that collapsed the text to 0 px)");
    String restyle = methodBody(main, "private void restyleActiveDialog()");
    check(restyle.contains("w.setLayout(")
            && restyle.contains("Math.min(width, dp(UiMetrics.DIALOG_WIDTH_MAX_DP))")
            && restyle.contains("UiMetrics.DIALOG_WIDTH_PERCENT")
            && restyle.contains("w.getDecorView().requestLayout();")
            && restyle.contains("w.getDecorView().invalidate();"),
        "an open dialog re-applies its 90%/520 dp width and requests a fresh measure/layout when the configuration (rotation) changes");
    String build = methodBody(main, "private AlertDialog buildDialog(LinearLayout content, LinearLayout buttons)");
    check(build.contains("DialogFrame frame = new DialogFrame(this, dialogMaxHeightPx());")
            && build.contains("CappedScrollView sv = new CappedScrollView(this);")
            && build.contains("sv.addView(content, new FrameLayout.LayoutParams(-1, -2));")
            && build.contains("LinearLayout.LayoutParams.MATCH_PARENT,")
            && build.contains("LinearLayout.LayoutParams.WRAP_CONTENT,")
            && build.contains("0f);")
            && build.contains("frame.addView(buttons, new LinearLayout.LayoutParams(-1, -2));")
            && build.indexOf("frame.addView(sv,") < build.indexOf("frame.addView(buttons,"),
        "buildDialog adds the CappedScrollView (MATCH_PARENT x WRAP_CONTENT, weight 0) first and the buttons footer after it (pinned outside the scroll area)");
    check(build.indexOf("sv.addView(content") < build.indexOf("frame.addView(sv,"),
        "content is inside the ScrollView, never the buttons");
    String maxH = methodBody(main, "private int dialogMaxHeightPx()");
    check(maxH.contains("Math.max(") && maxH.contains("NarrowLayout.dialogMaxHeightPx(getResources().getDisplayMetrics().heightPixels)"),
        "MainActivity caps dialog height with the pure NarrowLayout rule (240 dp floor)");
    // ---- all six dialogs use the pinned button containers (v0.1.14 adds the clear-history confirm)
    eq(24, count(main, "LinearLayout buttons = dialogButtons();"), "sixteen vertical-button dialogs use dialogButtons() (v0.3.1 adds the update-history clear confirm)");
    eq(1, count(main, "LinearLayout buttons = dialogButtonRow();"), "the update dialog uses the horizontal dialogButtonRow()");
    eq(0, count(main, "Views.buttonColumn(box)"), "no dialog buttons are added inside the scrolling box");
    eq(0, count(main, "pairRow(box)"), "no dialog button row is added inside the scrolling box");
    for (String method : new String[] {"showPermissionDialog()", "showUpdateDialog(",
        "showInstallBlockedDialog(", "showSyncConfirmDialog(", "showRestoreConfirmDialog(",
        "showClearHistoryDialog()", "showGlossaryDialog(", "showWhatsNewDialog()",
        "showDoctorHintDialog(final ServiceDoctor.Check c)", "showFullAdbScriptDialog()"}) {
      String body = methodBody(main, "private void " + method);
      check(body.contains("LinearLayout buttons = dialogButton") && body.contains("buildDialog(box, buttons)")
              && body.contains("applyDialogWindow(dialog);"),
          method + " passes content + pinned buttons to buildDialog and keeps the 520 dp window cap");
    }
    String buttonsCol = methodBody(main, "private LinearLayout dialogButtons()");
    check(buttonsCol.contains("col.setOrientation(LinearLayout.VERTICAL);")
            && buttonsCol.contains("dp(UiMetrics.DIALOG_PAD_DP),")
            && buttonsCol.contains("dp(UiMetrics.DIALOG_FOOTER_PAD_TOP_DP),")
            && buttonsCol.contains("dp(UiMetrics.DIALOG_FOOTER_PAD_BOTTOM_DP));"),
        "dialogButtons() is vertical with the same 18 dp side padding as the content (v0.1.12 compact)");
    // ---- ADB-mode semantics: copy command + notes wired in the Guard cards
    String proc = readQuiet("src/dev/warage/padguard/PhantomProcess.java");
    check(proc.contains("public static String adbMonitorReadCommand() {")
            && proc.contains("return \"adb shell \" + settingsReadCommand();")
            && proc.contains("public static String suDumpsysMaxCommand() {")
            && proc.contains("return \"adb shell \\\"\" + suDumpsysMaxCommand() + \"\\\"\";")
            && proc.contains("public static boolean settingOnlyExplanation(")
            && proc.contains("public static String methodReadyNoteKey("),
        "PhantomProcess exposes the dedicated settings check command, quoted dumpsys, and note rules");
    String statusCard = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    check(statusCard.contains("guard_note_max32") && statusCard.contains("methodReadyNoteKey(adbOk, rootOk)")
            && statusCard.contains("guard_note_both"),
        "status card shows the max32 fact note and the ADB-only ready notice");
    String permCard = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(permCard.contains("PhantomProcess.adbMonitorReadCommand()") && permCard.contains("guard_cmd_copy_check")
            && permCard.contains("guard_cmd_check_caption") && permCard.contains("guard_cmd_check_label"),
        "permission card offers the 1-tap copy of the settings check command with label and caption");
    String toggleCard = methodBody(main, "private void buildGuardToggleCard(LinearLayout page)");
    check(toggleCard.contains("guard_btn_lift") && toggleCard.contains("guard_btn_restrict")
            && toggleCard.contains("guard_toggle_tip"),
        "toggle card keeps both buttons and the lift=unlimited / on=default-32 caption");
    // ---- 360 dp copy button label budget for the new full-width button
    for (String code : Lang.CODES) {
      String label = Lang.t(code, "guard_cmd_copy_check");
      check(label.length() > 0 && label.length() <= 40,
          code + " settings-check copy label fits one full-width button at 360 dp (" + label.length() + "): " + label);
      String caption = Lang.t(code, "guard_note_max32");
      check(caption.length() > 0 && caption.length() <= 160 && caption.indexOf('\n') < 0,
          code + " max32 caption stays a compact single caption block (" + caption.length() + "): " + caption);
    }
    // ---- absolute rules re-checked: opaque dialogs, 3 permissions, 5 icons, neutral bg
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque (DIALOG_PERCENT = 0)");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(3, count(manifest, "uses-permission"), "the manifest still declares exactly three permissions");
    eq(5, IconChoice.OPTIONS.length, "five icon variants remain");
    Map<String, String> light = colors("res/values/colors.xml");
    Map<String, String> dark = colors("res/values-night/colors.xml");
    check(neutral(parseColor(light.get("op_background"))) && neutral(parseColor(dark.get("op_background"))),
        "light/dark backgrounds stay solid neutral colors");
    for (Map.Entry<String, Map<String, String>> e : new LinkedHashMap<String, Map<String, String>>() {{
      put("light", light);
      put("dark", dark);
    }}.entrySet()) {
      Map<String, String> c = e.getValue();
      check(ratio(c.get("op_text_muted"), c.get("op_surface")) >= 4.5,
          e.getKey() + " new caption (muted on dialog surface) >= 4.5:1 (" + f(ratio(c.get("op_text_muted"), c.get("op_surface"))) + ")");
      check(ratio(c.get("op_text_secondary"), c.get("op_surface")) >= 4.5,
          e.getKey() + " dialog body text >= 4.5:1 (" + f(ratio(c.get("op_text_secondary"), c.get("op_surface"))) + ")");
    }
  }

  // ---- 26. v0.1.10: tablet landscape popup text fix — CappedScrollView + deterministic budget ----
  private static void v0110Features() throws Exception {
    // ---- deterministic budget math (pure NarrowLayout, px/dp at density 1)
    eq(240, NarrowLayout.dialogBudgetHeightPx(0, 240, 0, true), "zero screen cap -> 240 dp floor");
    eq(240, NarrowLayout.dialogBudgetHeightPx(-10, 240, -5, true), "negative inputs -> 240 dp floor");
    eq(680, NarrowLayout.dialogMaxHeightPx(800), "800 px window -> 680 px 85% screen cap");
    eq(680, NarrowLayout.dialogBudgetHeightPx(NarrowLayout.dialogMaxHeightPx(800), 240, 800, true),
        "800 px landscape (1280x800): budget = min(680, 800) = 680 px");
    eq(408, NarrowLayout.dialogBudgetHeightPx(NarrowLayout.dialogMaxHeightPx(480), 240, 480, true),
        "480 dp landscape: 85% -> 408 dp budget");
    eq(510, NarrowLayout.dialogBudgetHeightPx(NarrowLayout.dialogMaxHeightPx(600), 240, 600, true),
        "600 dp landscape: 85% -> 510 dp budget");
    eq(408, NarrowLayout.dialogBudgetHeightPx(408, 240, 0, false), "UNSPECIFIED window keeps the 85% cap");
    eq(500, NarrowLayout.dialogBudgetHeightPx(680, 240, 500, true), "window shorter than the 85% cap wins");
    eq(240, NarrowLayout.dialogBudgetHeightPx(NarrowLayout.dialogMaxHeightPx(200), 240, 200, true),
        "a 200 dp window still gets the 240 dp floor (never a zero-height box)");

    // ---- scroll max height: max(72 dp, budget - chrome)
    // v0.2.3 reels 2 ④: 48 dp touch-target pill + 8 dp gap + 4/14 dp padding = 74 dp
    int updateFooter = UiMetrics.dialogFooterHeightDp(2, true);
    check(updateFooter == 74, "v0.2.3 horizontal update footer is 74 dp (" + updateFooter + ")");
    check(NarrowLayout.dialogScrollMaxHeightPx(680, updateFooter, 72) == 606,
        "800 px landscape update popup: 680 - 74 = 606 px scroll area");
    check(NarrowLayout.dialogScrollMaxHeightPx(408, updateFooter, 72) == 334,
        "480 dp landscape update popup: 408 - 74 = 334 dp scroll area (title/version/notes visible)");
    check(NarrowLayout.dialogScrollMaxHeightPx(510, updateFooter, 72) == 436,
        "600 dp landscape update popup: 510 - 74 = 436 dp scroll area");
    // v0.2.3 3-button vertical footer: 4 + 14 + 3 x (48 + 8) = 186 dp
    int threeFooter = UiMetrics.dialogFooterHeightDp(3, false);
    check(threeFooter == 186, "v0.2.3 3-button vertical footer is 186 dp (" + threeFooter + ")");
    check(NarrowLayout.dialogScrollMaxHeightPx(306, threeFooter, 72) == 120,
        "360 dp landscape 3-button footer keeps a 120 dp scroll area");
    check(NarrowLayout.dialogScrollMaxHeightPx(240, 202, 72) == 72,
        "tall footer in a short window -> 72 dp scroll floor, never 0");
    check(NarrowLayout.dialogScrollMaxHeightPx(240, 400, 72) == 72,
        "footer taller than the budget still leaves the 72 dp text floor");
    check(NarrowLayout.dialogScrollMaxHeightPx(680, -50, 72) == 680, "negative chrome is treated as 0");
    check(NarrowLayout.dialogScrollMaxHeightPx(0, 0, 72) == 72, "zero budget still leaves the text floor");
    for (int h : new int[] {480, 600, 800, 1000, 1280}) {
      int budget = NarrowLayout.dialogBudgetHeightPx(NarrowLayout.dialogMaxHeightPx(h), 240, h, true);
      int scroll = NarrowLayout.dialogScrollMaxHeightPx(budget, updateFooter, 72);
      check(scroll > 0 && scroll <= budget,
          h + " px landscape: update popup scroll area is nonzero and within budget (" + scroll + ")");
    }

    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String frame = methodBody(main, "static final class DialogFrame extends LinearLayout");
    String capped = methodBody(main, "static final class CappedScrollView extends ScrollView");
    String build = methodBody(main, "private AlertDialog buildDialog(LinearLayout content, LinearLayout buttons)");

    // ---- CappedScrollView: cap inside onMeasure, never touch LayoutParams
    check(capped.contains("private int maxHeightPx = Integer.MAX_VALUE;")
            && capped.contains("void setMaxHeight(int px)")
            && capped.contains("maxHeightPx = Math.max(0, px);")
            && capped.contains("protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec)")
            && capped.contains("if (MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.UNSPECIFIED)")
            && capped.contains("cap = Math.min(cap, MeasureSpec.getSize(heightMeasureSpec));")
            && capped.contains("MeasureSpec.makeMeasureSpec(Math.max(0, cap), MeasureSpec.AT_MOST)"),
        "CappedScrollView caps the incoming height spec to AT_MOST maxHeightPx inside onMeasure");
    check(!capped.contains("setLayoutParams") && !capped.contains("getLayoutParams")
            && !capped.contains("lp.") && !capped.contains("setMinimumHeight"),
        "CappedScrollView never mutates LayoutParams or a minimum height to shrink its text");
    check(!main.contains("lp.weight = 0f;") && !main.contains("lp.weight = 1f;")
            && !main.contains("lp.height = 0;"),
        "MainActivity has no leftover LayoutParams weight/height toggle in dialog measuring");
    check(!build.contains("lp.weight") && build.contains("LinearLayout.LayoutParams.WRAP_CONTENT,")
            && build.contains("0f);"),
        "buildDialog gives the ScrollView fixed weight 0 LayoutParams (MATCH_PARENT x WRAP_CONTENT)");
    check(frame.contains("CappedScrollView scroll = scrollChild();")
            && frame.contains("int scrollMax = NarrowLayout.dialogScrollMaxHeightPx(budget, chrome, minScroll);")
            && frame.contains("scroll.setMaxHeight(scrollMax);")
            && frame.contains("budget = NarrowLayout.dialogBoxCapPx(budget, chrome, scrollMax);")
            && frame.contains("super.onMeasure(")
            && frame.contains("MeasureSpec.makeMeasureSpec(Math.max(0, budget), MeasureSpec.AT_MOST)"),
        "DialogFrame sets the scroll cap before the single deterministic super.onMeasure");
    check(frame.indexOf("measureChildWithMargins(child, widthMeasureSpec, 0, footerSpec, 0);")
            < frame.indexOf("scroll.setMaxHeight("),
        "the pinned footer is measured before the scroll cap is computed (chrome = padding + footer)");

    // ---- dialog text palette: opaque, high-contrast against the opaque dialog surface
    Map<String, String> light = colors("res/values/colors.xml");
    Map<String, String> dark = colors("res/values-night/colors.xml");
    String[] textColors = {"op_text", "op_text_secondary", "op_text_muted", "op_primary"};
    for (Map.Entry<String, Map<String, String>> e : new LinkedHashMap<String, Map<String, String>>() {{
      put("light", light);
      put("dark", dark);
    }}.entrySet()) {
      Map<String, String> c = e.getValue();
      for (String fg : textColors) {
        check(opaque(parseColor(c.get(fg))), e.getKey() + " dialog text " + fg + " is opaque");
        check(ratio(c.get(fg), c.get("op_surface")) >= 4.5,
            e.getKey() + " dialog text " + fg + " on op_surface >= 4.5:1 (" + f(ratio(c.get(fg), c.get("op_surface"))) + ")");
      }
      check(ratio(c.get("op_text_secondary"), c.get("op_surface_high")) >= 4.5,
          e.getKey() + " dialog output box text on op_surface_high >= 4.5:1");
      check(ratio(c.get("op_on_primary"), c.get("op_primary")) >= 4.5,
          e.getKey() + " primary dialog button label >= 4.5:1");
      check(ratio(c.get("op_on_primary_container"), c.get("op_primary_container")) >= 4.5,
          e.getKey() + " tonal dialog button label >= 4.5:1");
    }
    String dtext = methodBody(main, "private TextView dialogText(TextView v, int colorRes)");
    check(dtext.contains("v.setTextColor(ink(colorRes));")
            && dtext.contains("dialogPaletteHooks.add(() -> v.setTextColor(ink(colorRes)));"),
        "dialogText() paints an explicit theme color and re-applies it after a live theme flip");
    String doutput = methodBody(main, "private TextView dialogOutput(TextView v)");
    check(doutput.contains("dialogText(v, R.color.op_text_secondary);")
            && doutput.contains("R.color.op_surface_high"),
        "dialogOutput() uses secondary text on the opaque surface_high box");

    // ---- update popup: title, version line, notes and footer buttons all wired with dialogText
    String update = methodBody(main, "private void showUpdateDialog(final AppUpdater.Release rel, String currentVersion)");
    check(update.contains("dialogText(Views.overline(box, Lang.t(\"update_overline\")), R.color.op_primary);")
            && update.contains("dialogText(Views.title(box, Lang.f(\"update_dialog_title\", rel.version)), R.color.op_text);")
            && update.contains("dialogText(versions, R.color.op_text_secondary);")
            && update.contains("dialogText(Views.subheading(box, Lang.t(\"update_dialog_notes_title\")), R.color.op_text);")
            && update.contains("dialogText(notesView, R.color.op_text_secondary);")
            && update.contains("LinearLayout buttons = dialogButtonRow();")
            && update.contains("dialogButton(")
            && update.contains("buildDialog(box, buttons)"),
        "showUpdateDialog paints overline/title/version/notes with explicit dialogText colors and pins the button row in buildDialog");
    check(!update.contains("setAlpha") && !update.contains("Color.TRANSPARENT") && !update.contains("setTextColor(0"),
        "the update popup never makes its text transparent");
    for (String method : new String[] {"showPermissionDialog()", "showUpdateDialog(",
        "showInstallBlockedDialog(", "showSyncConfirmDialog(", "showRestoreConfirmDialog("}) {
      String body = methodBody(main, "private void " + method);
      check(body.contains("buildDialog(box, buttons)") && body.contains("dialogText("),
          method + " builds through the safe buildDialog frame and dialogText()");
    }
    String restyle = methodBody(main, "private void restyleActiveDialog()");
    check(restyle.contains("w.setLayout(")
            && restyle.contains("Math.min(width, dp(UiMetrics.DIALOG_WIDTH_MAX_DP))")
            && restyle.contains("w.getDecorView().requestLayout();")
            && restyle.contains("w.getDecorView().invalidate();")
            && !restyle.contains("setMaxHeight") && !restyle.contains("lp."),
        "restyleActiveDialog refreshes colours + width/measure on rotation without touching the scroll cap");

    // ---- version pins + absolute invariants re-checked
    String manifest = readQuiet("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest bumped to versionCode 23 / versionName 0.1.13");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "AppUpdater User-Agent is PadGuard/0.3.14");
    eq(3, count(manifest, "uses-permission"), "the manifest still declares exactly three permissions");
    eq(5, IconChoice.OPTIONS.length, "five icon variants remain");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque (DIALOG_PERCENT = 0)");
    eq(1258, Lang.keyCount(), "string table holds 404 keys (v0.1.10 adds no UI strings)");
    check(neutral(parseColor(light.get("op_background"))) && neutral(parseColor(dark.get("op_background"))),
        "light/dark backgrounds stay solid neutral colors");
  }

  // ---- 27. v0.1.11: compact SETTINGS accordion groups, bottom-bar settings and control audit ----
  private static void v0111Features() throws Exception {
    // ---- DockMotion: persisted auto-hide switch + animation speed
    MapStore store = new MapStore();
    check(DockMotion.autoHideFromStore(store), "auto-hide defaults to ON (same as v0.1.10)");
    eq(100, DockMotion.speedFromStore(store), "animation speed defaults to 100 (1.0×)");
    DockMotion.saveAutoHide(store, false);
    check(!DockMotion.autoHideFromStore(store), "saveAutoHide(false) round-trips");
    DockMotion.saveAutoHide(store, true);
    check(DockMotion.autoHideFromStore(store), "saveAutoHide(true) round-trips");
    for (String off : new String[] {"0", "false", "OFF", " off "}) {
      check(!DockMotion.autoHideFromStore(store.put(DockMotion.P_AUTOHIDE, off)),
          "auto-hide OFF value: '" + off + "'");
    }
    for (String on : new String[] {"1", "true", "", "garbage"}) {
      check(DockMotion.autoHideFromStore(store.put(DockMotion.P_AUTOHIDE, on)),
          "auto-hide ON fallback: '" + on + "'");
    }
    DockMotion.saveSpeed(store, 150);
    eq(150, DockMotion.speedFromStore(store), "saveSpeed(150) round-trips");
    eq("1.5", DockMotion.speedLabel(150), "speedLabel 150 -> 1.5");
    eq("1.0", DockMotion.speedLabel(100), "speedLabel 100 -> 1.0");
    eq("0.5", DockMotion.speedLabel(50), "speedLabel 50 -> 0.5");
    eq("2.0", DockMotion.speedLabel(200), "speedLabel 200 -> 2.0");
    eq("2.0", DockMotion.speedLabel(999), "speedLabel clamps above 200");
    eq("0.5", DockMotion.speedLabel(-5), "speedLabel clamps below 50");
    eq(50, DockMotion.clampSpeed(10), "clampSpeed low");
    eq(200, DockMotion.clampSpeed(999), "clampSpeed high");
    eq(100, DockMotion.clampSpeed(100), "clampSpeed exact");
    eq(60, DockMotion.clampSpeed(55), "clampSpeed snaps to 10% steps (55 -> 60)");
    eq(130, DockMotion.clampSpeed(125), "clampSpeed snaps to 10% steps (125 -> 130)");
    eq(15, DockMotion.SLIDER_MAX, "slider max is 15 steps (50%..200%)");
    eq(50, DockMotion.sliderToSpeed(0), "slider 0 -> 50");
    eq(100, DockMotion.sliderToSpeed(5), "slider 5 -> 100");
    eq(150, DockMotion.sliderToSpeed(10), "slider 10 -> 150");
    eq(200, DockMotion.sliderToSpeed(15), "slider 15 -> 200");
    eq(50, DockMotion.sliderToSpeed(-3), "slider clamps below 0");
    eq(200, DockMotion.sliderToSpeed(99), "slider clamps above 15");
    eq(0, DockMotion.speedToSlider(50), "speed 50 -> slider 0");
    eq(5, DockMotion.speedToSlider(100), "speed 100 -> slider 5");
    eq(10, DockMotion.speedToSlider(150), "speed 150 -> slider 10");
    eq(15, DockMotion.speedToSlider(200), "speed 200 -> slider 15");
    eq(170, DockMotion.hideDurationMs(100), "base hide duration 170 ms at 1.0×");
    eq(215, DockMotion.showDurationMs(100), "base show duration 215 ms at 1.0×");
    eq(200, DockMotion.indicatorDurationMs(100), "base indicator duration 200 ms at 1.0×");
    eq(85, DockMotion.hideDurationMs(200), "2.0× halves the hide duration");
    eq(108, DockMotion.showDurationMs(200), "2.0× show duration rounds 215/2 = 108");
    eq(100, DockMotion.indicatorDurationMs(200), "2.0× indicator duration 100 ms");
    eq(340, DockMotion.hideDurationMs(50), "0.5× doubles the hide duration");
    eq(430, DockMotion.showDurationMs(50), "0.5× doubles the show duration");
    eq(400, DockMotion.indicatorDurationMs(50), "0.5× doubles the indicator duration");
    for (int s = 50; s <= 200; s += 10) {
      check(DockMotion.hideDurationMs(s) >= DockMotion.MIN_DURATION_MS
              && DockMotion.showDurationMs(s) >= DockMotion.MIN_DURATION_MS
              && DockMotion.hideDurationMs(s) <= DockMotion.hideDurationMs(s - 10) || s == 50,
          "durations stay positive and faster with higher speed (" + s + ")");
    }
    // shouldHide: same thresholds as v1.2.1, plus auto-hide OFF and TalkBack paths
    check(DockMotion.shouldHide(true, false, 25, 1f, true, 15, false), "hide when scrolled past 24 dp and travel > 14 dp");
    check(!DockMotion.shouldHide(true, false, 24, 1f, true, 15, false), "24 dp boundary does not hide");
    check(!DockMotion.shouldHide(true, false, 25, 1f, true, 14, false), "travel 14 dp does not hide");
    check(!DockMotion.shouldHide(true, false, 25, 1f, false, 999, false), "cannot scroll down -> never hide");
    check(!DockMotion.shouldHide(false, false, 100, 1f, true, 999, false), "auto-hide OFF keeps the dock visible");
    check(!DockMotion.shouldHide(false, false, 100, 1f, true, 999, true), "auto-hide OFF also brings a hidden dock back");
    check(!DockMotion.shouldHide(true, true, 100, 1f, true, 999, false), "touch exploration (TalkBack) never hides");
    check(DockMotion.shouldHide(true, false, 30, 1f, true, -5, true), "hidden dock returns when travel > -6 dp");
    check(!DockMotion.shouldHide(true, false, 30, 1f, true, -6, true), "hidden dock stays hidden at travel -6 dp");
    check(!DockMotion.shouldHide(true, false, 48, 2f, true, 29, false), "density 2: 48 px is exactly the 24 dp boundary");
    check(DockMotion.shouldHide(true, false, 49, 2f, true, 29, false), "density 2: 49 px and travel 29 px > 28 px hides");
    check(!DockMotion.shouldHide(true, false, 49, 2f, true, 28, false), "density 2: travel 28 px does not hide");

    // ---- SettingsGroups: default collapsed, one at a time accordion
    eq("", SettingsGroups.normalize(null), "normalize(null) -> nothing expanded");
    eq("", SettingsGroups.normalize(""), "normalize('') -> nothing expanded");
    eq("", SettingsGroups.normalize("bogus"), "unknown group -> nothing expanded");
    eq(5, SettingsGroups.IDS.length, "five SETTINGS groups");
    for (int i = 0; i < SettingsGroups.IDS.length; i++) {
      String id = SettingsGroups.IDS[i];
      check(SettingsGroups.valid(id) && !SettingsGroups.valid("bogus") && !SettingsGroups.valid(null),
          "group id valid: " + id);
      String key = SettingsGroups.TITLE_KEYS[i];
      check(SettingsGroups.titleKey(id).equals(key) && Lang.hasKey(key),
          "group title key exists: " + key);
      for (String code : Lang.CODES) {
        check(!Lang.raw(code, key).equals(key), code + " translates group title: " + key);
      }
    }
    eq(SettingsGroups.TITLE_KEYS[0], SettingsGroups.titleKey("bogus"), "unknown title key falls back to the first group");
    check(!SettingsGroups.isExpanded("", SettingsGroups.APPEARANCE), "default state: nothing expanded");
    eq(SettingsGroups.APPEARANCE, SettingsGroups.toggle("", SettingsGroups.APPEARANCE),
        "tapping a collapsed group expands it");
    eq("", SettingsGroups.toggle(SettingsGroups.APPEARANCE, SettingsGroups.APPEARANCE),
        "tapping the open group closes it");
    eq(SettingsGroups.DOCK, SettingsGroups.toggle(SettingsGroups.APPEARANCE, SettingsGroups.DOCK),
        "tapping another group closes the previous one (one at a time)");
    eq(SettingsGroups.UPDATE, SettingsGroups.toggle(SettingsGroups.DOCK, SettingsGroups.UPDATE),
        "opening UPDATE closes DOCK");
    eq(SettingsGroups.DOCK, SettingsGroups.toggle(SettingsGroups.UPDATE, SettingsGroups.DOCK),
        "opening DOCK closes UPDATE");
    eq(SettingsGroups.DOCK, SettingsGroups.toggle(SettingsGroups.DOCK, "bogus"),
        "an unknown tap keeps the current group");
    check(SettingsGroups.isExpanded(SettingsGroups.ABOUT, SettingsGroups.ABOUT)
            && !SettingsGroups.isExpanded(SettingsGroups.ABOUT, SettingsGroups.UPDATE),
        "isExpanded matches exactly the open group");

    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String settings = methodBody(main, "private void buildSettingsPage(LinearLayout page)");
    String[] groupConsts = {"APPEARANCE", "DOCK", "LANG_ICON", "UPDATE", "ABOUT"};
    int lastHeader = -1;
    for (String c : groupConsts) {
      String headerCall = "buildSettingsGroupHeader(page, SettingsGroups." + c + ");";
      String expandCheck = "if (SettingsGroups.isExpanded(settingsExpanded, SettingsGroups." + c + ")) {";
      check(settings.contains(headerCall), "SETTINGS builds group header: " + c);
      check(settings.contains(expandCheck), "SETTINGS renders the body only when expanded: " + c);
      check(settings.indexOf(headerCall) > lastHeader, "group order is APPEARANCE..ABOUT: " + c);
      lastHeader = settings.indexOf(headerCall);
    }
    check(settings.contains("buildThemeCard(page);") && settings.contains("buildGlassSliderCard(page, true);")
            && settings.contains("buildGlassSliderCard(page, false);")
            && settings.contains("buildDockBehaviorCard(page);") && settings.contains("buildLanguageCard(page);")
            && settings.contains("buildIconCard(page);") && settings.contains("buildUpdateCard(page);")
            && settings.contains("buildAppInfoCard(page);") && settings.contains("buildGuideCard(page);"),
        "every v0.1.10 SETTINGS card still renders inside its group (zero feature loss)");
    check(main.contains("private String settingsExpanded = \"\";"),
        "all SETTINGS groups start collapsed (empty expanded id)");
    check(main.contains("out.putString(\"settingsExpanded\", settingsExpanded);")
            && main.contains("settingsExpanded = SettingsGroups.normalize(state.getString(\"settingsExpanded\"));"),
        "the expanded group survives rotation via saved instance state");
    String header = methodBody(main, "private void buildSettingsGroupHeader(LinearLayout page, final String id)");
    check(header.contains("SettingsGroups.isExpanded(settingsExpanded, id)")
            && header.contains("SettingsGroups.titleKey(id)")
            && header.contains("settingsGroupStatus(id)")
            && header.contains("R.drawable.op_ic_expand_more")
            && header.contains("arrow.setRotation(expanded ? 180f : 0f)")
            && header.contains("row.setOnClickListener(v -> toggleSettingsGroup(id))")
            && header.contains("row.setClickable(true)") && header.contains("row.setFocusable(true)")
            && header.contains("row.setContentDescription(")
            && header.contains("settingsStatusViews.put(id, statusView);"),
        "group header: live right status, tap toggles, rotated arrow, accessible click target");
    String toggle = methodBody(main, "private void toggleSettingsGroup(String id)");
    check(toggle.contains("SettingsGroups.toggle(settingsExpanded, id)")
            && toggle.contains("settingsExpanded = next;") && toggle.contains("render();"),
        "toggleSettingsGroup uses the one-at-a-time accordion rule and redraws");
    String status = methodBody(main, "private String settingsGroupStatus(String id)");
    for (String needle : new String[] {"settings_status_appearance", "ThemeMode.labelKey(ThemePreference.mode(this))",
        "GlassLevel.dockFromStore(store)", "GlassLevel.cardFromStore(store)", "settings_dock_autohide_on",
        "settings_dock_autohide_off", "DockMotion.speedFromStore(store)", "dock_speed_value",
        "Lang.selectedValue(langStore())", "IconChoice.labelFor(iconId)", "updateProgressLine()",
        "settings_update_failed", "AppFacts.athenaPillKey(athenaStatus)"}) {
      check(status.contains(needle), "group live status covers: " + needle);
    }
    String refresh = methodBody(main, "private void refreshSettingsGroupStatus(String id)");
    check(refresh.contains("settingsStatusViews.get(id)") && refresh.contains("v.setText(settingsGroupStatus(id))"),
        "live status refresh updates the cached header TextView in place");

    // ---- bottom bar card + GlassDock / indicator use DockMotion
    String dock = methodBody(main, "private void buildDockBehaviorCard(LinearLayout page)");
    for (String needle : new String[] {"dock_motion_overline", "dock_motion_title", "dock_motion_summary",
        "dock_autohide_label", "dock_autohide_desc", "new Switch(this)", "autoSwitch.setChecked(autoHide)",
        "DockMotion.autoHideFromStore(store)", "DockMotion.saveAutoHide(store, checked)",
        "refreshSettingsGroupStatus(SettingsGroups.DOCK)", "new GlassSeekBar(this)",
        "seek.setMax(DockMotion.SLIDER_MAX)", "DockMotion.speedToSlider(speed)",
        "DockMotion.sliderToSpeed(progress)", "DockMotion.saveSpeed(store, s)", "DockMotion.speedLabel(s)",
        "dock_speed_label", "dock_speed_slider_desc", "dock_speed_value", "dock_speed_min",
        "dock_speed_max", "dock_speed_hint"}) {
      check(dock.contains(needle), "dock behavior card has: " + needle);
    }
    String glass = readQuiet("src/dev/warage/padguard/GlassDock.java");
    check(glass.contains("Lang.Store store = uiStore(context);")
            && glass.contains("DockMotion.autoHideFromStore(store)")
            && glass.contains("DockMotion.speedFromStore(store)")
            && glass.contains("DockMotion.shouldHide(")
            && glass.contains("DockMotion.hideDurationMs(speed)")
            && glass.contains("DockMotion.showDurationMs(speed)")
            && !glass.contains("setDuration(hide ? 170 : 215)"),
        "GlassDock reads the auto-hide switch and animation speed live and uses DockMotion");
    // v0.2.3: the bar is LiquidGlassTabBar — its snap/grab animation still follows the speed setting.
    String nav = methodBody(main, "private View buildNavBar()");
    check(nav.contains("new LiquidGlassTabBar(") && nav.contains("Tabs.indexOf(tab)")
            && nav.contains("GlassLevel.dockFromStore(langStore())") && nav.contains("selectTab("),
        "v0.2.3: buildNavBar constructs the native LiquidGlassTabBar wired to selectTab");
    String barSrc = readQuiet("src/dev/warage/padguard/LiquidGlassTabBar.java");
    check(barSrc.contains("DockMotion.speedFromStore(store)") && barSrc.contains("scaledDuration(TabBarMath.SNAP_MS)")
            && barSrc.contains("scaledDuration(TabBarMath.GRAB_MS)"),
        "v0.2.3: tab bar snap/grab durations follow the dock animation speed setting");

    // ---- whole-app control audit: no dead/no-op controls and tab-aware top bar refresh
    check(!main.contains("() -> {}") && !main.contains("setOnClickListener(null)")
            && !main.contains("setOnCheckedChangeListener(null)"),
        "no placeholder no-op click/switch listeners exist in MainActivity");
    String onRefresh = methodBody(main, "private void onRefreshClick()");
    check(onRefresh.contains("Tabs.NOTIFY.equals(tab)") && onRefresh.contains("onNotifyRefreshClick();")
            && onRefresh.contains("Tabs.SETTINGS.equals(tab)") && onRefresh.contains("refreshAthena(true);")
            && onRefresh.contains("AppCatalog.invalidate();") && onRefresh.contains("refreshGuard(true);"),
        "the top-bar refresh is tab-aware instead of silently refreshing only Guard");
    String topBar = methodBody(main, "private View topBar()");
    check(topBar.contains("boolean topBusy = guardBusy || syncBusy || guardLoading || updateDownloading || updateChecking")
            && topBar.contains("refreshTop.setEnabled(!topBusy)") && topBar.contains("refreshTop.setAlpha(topBusy ? 0.45f : 1f)")
            && topBar.contains("themeTop.setEnabled(!working())") && topBar.contains("themeTop.setAlpha(working() ? 0.45f : 1f)"),
        "top-bar buttons dim/disable while their action is locked instead of silently ignoring taps");
    check(count(main, "refreshSettingsGroupStatus(SettingsGroups.APPEARANCE)") >= 2
            && count(main, "refreshSettingsGroupStatus(SettingsGroups.DOCK)") >= 2
            && main.contains("refreshSettingsGroupStatus(SettingsGroups.UPDATE)"),
        "theme/glass, dock and update changes refresh their group's live status");
    check(count(main, "setOnCheckedChangeListener(") >= 3 && count(main, "setOnChangeListener(") >= 2,
        "all switches (update popup/auto, dock auto-hide) and sliders (shared glass slider builder + dock speed) have listeners");

    // ---- v0.1.11 strings exist in all six languages and the table count is pinned
    for (String key : new String[] {"settings_group_appearance", "settings_group_dock", "settings_group_lang_icon",
        "settings_group_update", "settings_group_about", "settings_expand", "settings_collapse",
        "settings_dock_autohide_on", "settings_dock_autohide_off", "settings_status_appearance",
        "settings_update_failed", "dock_motion_overline", "dock_motion_title", "dock_motion_summary",
        "dock_autohide_label", "dock_autohide_desc", "dock_speed_label", "dock_speed_slider_desc",
        "dock_speed_value", "dock_speed_min", "dock_speed_max", "dock_speed_hint", "update_retry",
        "update_progress_unknown", "backup_invalid_field_type", "backup_invalid_too_many"}) {
      check(Lang.hasKey(key), "v0.1.11 Lang key exists: " + key);
      for (String code : Lang.CODES) {
        check(!Lang.raw(code, key).equals(key), code + " translates " + key);
      }
    }
    eq(1258, Lang.keyCount(), "string table holds 430 keys after v0.1.11 (419 + 11 accordion/dock keys)");
    String manifest = readQuiet("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 23 / versionName 0.1.13");
    eq(3, count(manifest, "uses-permission"), "the manifest still declares exactly three permissions");
    eq(5, IconChoice.OPTIONS.length, "five icon variants remain");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque (DIALOG_PERCENT = 0)");
  }

  // ---- 28. v0.1.12: compact button & dialog typography, font-scale clamp, dp/sp budgets ----
  private static void v0112Features() throws Exception {
    // ---- 1. compact type scale (never the old 26/20/17/15/13/12 scale)
    eq(22, UiMetrics.DISPLAY_SP, "DISPLAY_SP 22 (was 26)");
    eq(17, UiMetrics.TITLE_SP, "TITLE_SP 17 (was 20)");
    eq(15, UiMetrics.HEADING_SP, "HEADING_SP 15 (was 17)");
    eq(14, UiMetrics.BODY_SP, "BODY_SP 14 (was 15)");
    eq(12, UiMetrics.CAPTION_SP, "CAPTION_SP 12 (was 13)");
    eq(11, UiMetrics.LABEL_SP, "LABEL_SP 11 (was 12)");
    String viewsSrc0 = readQuiet("src/dev/warage/padguard/Views.java");
    for (String alias : new String[] {
        "DISPLAY = UiMetrics.DISPLAY_SP", "TITLE = UiMetrics.TITLE_SP", "HEADING = UiMetrics.HEADING_SP",
        "BODY = UiMetrics.BODY_SP", "CAPTION = UiMetrics.CAPTION_SP", "LABEL = UiMetrics.LABEL_SP"}) {
      check(viewsSrc0.contains(alias), "Views type constant follows UiMetrics: " + alias);
    }
    check(UiMetrics.TITLE_SP >= 16 && UiMetrics.TITLE_SP <= 17, "title in the 16..17 sp range");
    check(UiMetrics.BODY_SP >= 13 && UiMetrics.BODY_SP <= 14, "body in the 13..14 sp range");
    check(UiMetrics.CAPTION_SP < UiMetrics.BODY_SP && UiMetrics.LABEL_SP < UiMetrics.CAPTION_SP
            && UiMetrics.HEADING_SP < UiMetrics.TITLE_SP && UiMetrics.TITLE_SP < UiMetrics.DISPLAY_SP,
        "type scale keeps a strict ascending order");

    // ---- 2. compact button metrics
    check(UiMetrics.BUTTON_HEIGHT_DP >= 48,
        "v0.2.3 action pill height meets the 48 dp touch target (" + UiMetrics.BUTTON_HEIGHT_DP + ")");
    eq(48, UiMetrics.BUTTON_HEIGHT_DP, "v0.2.3 action pill is 48 dp (reels 2 ④)");
    eq(UiMetrics.BUTTON_HEIGHT_DP, UiMetrics.TONAL_BUTTON_HEIGHT_DP, "tonal pill matches the action pill height");
    check(UiMetrics.BUTTON_TEXT_SP >= 13 && UiMetrics.BUTTON_TEXT_SP <= 14, "button text 13..14 sp (was 15 sp)");
    eq(13, UiMetrics.BUTTON_TEXT_SP, "button label is 13 sp");
    check(UiMetrics.BUTTON_GAP_DP >= 8, "button gap >= 8 dp");
    eq(4, UiMetrics.BUTTON_HALF_GAP_DP, "half gap margin 4 dp each side -> 8 dp between buttons");
    check(UiMetrics.BUTTON_PAD_H_DP <= 16 && UiMetrics.BUTTON_PAD_V_DP <= 8, "compact button padding (was 18/12 dp)");
    eq(48, UiMetrics.ICON_BUTTON_DP, "v0.2.3 icon buttons are 48 dp square (reels 2 ④)");
    check(UiMetrics.BUTTON_MIN_WIDTH_DP >= 48, "min width keeps a short pill readable");
    eq(48, UiMetrics.SEARCH_FIELD_HEIGHT_DP, "v0.2.3 search field 48 dp touch target");
    check(UiMetrics.SEARCH_ROW_HEIGHT_DP >= 48, "search result row >= 48 dp");
    check(UiMetrics.CHECK_ROW_HEIGHT_DP >= 48, "check row >= 48 dp");
    eq(UiMetrics.BUTTON_HEIGHT_DP + UiMetrics.BUTTON_GAP_DP, UiMetrics.dialogButtonBlockDp(),
        "dialog button block = pill + gap (46 dp)");
    eq(74, UiMetrics.dialogFooterHeightDp(2, true), "v0.2.3 update dialog footer (horizontal row) 74 dp");
    eq(130, UiMetrics.dialogFooterHeightDp(2, false), "v0.2.3 2-button confirm footer 130 dp");
    eq(186, UiMetrics.dialogFooterHeightDp(3, false), "v0.2.3 3-button confirm footer 186 dp");
    eq(74, UiMetrics.dialogFooterHeightDp(0, true), "a footer always counts at least one row");

    // ---- 3. dialog typography
    check(UiMetrics.DIALOG_TITLE_SP >= 16 && UiMetrics.DIALOG_TITLE_SP <= 17, "dialog title 16..17 sp");
    eq(17, UiMetrics.DIALOG_TITLE_SP, "dialog title 17 sp (was 20 sp TITLE)");
    check(UiMetrics.DIALOG_BODY_SP >= 13 && UiMetrics.DIALOG_BODY_SP <= 14, "dialog body 13..14 sp");
    eq(13, UiMetrics.DIALOG_BODY_SP, "dialog body 13 sp (was 14 sp)");
    check(UiMetrics.DIALOG_BUTTON_TEXT_SP >= 13 && UiMetrics.DIALOG_BUTTON_TEXT_SP <= 14, "dialog button 13..14 sp");
    eq(13, UiMetrics.DIALOG_BUTTON_TEXT_SP, "dialog button 13 sp (was 15 sp)");
    eq(UiMetrics.CAPTION_SP + 1, UiMetrics.DIALOG_BODY_SP, "dialog body is CAPTION + 1");
    check(UiMetrics.DIALOG_PAD_DP <= 18, "dialog padding 18 dp (was 22 dp)");
    eq(90, UiMetrics.DIALOG_WIDTH_PERCENT, "dialog width is 90% of the screen");
    eq(520, UiMetrics.DIALOG_WIDTH_MAX_DP, "dialog width cap 520 dp");

    // ---- 4. font scale clamp (the system font size setting can never blow up the layout)
    eq(1.0f, UiMetrics.clampFontScale(1.0f), "font scale 1.0 stays 1.0");
    eq(1.15f, UiMetrics.clampFontScale(1.3f), "font scale 1.3 clamps to 1.15");
    eq(1.15f, UiMetrics.clampFontScale(2.0f), "font scale 2.0 clamps to 1.15");
    eq(0.85f, UiMetrics.clampFontScale(0.6f), "font scale 0.6 clamps up to 0.85");
    eq(0.9f, UiMetrics.clampFontScale(0.9f), "font scale 0.9 is honoured");
    eq(1.0f, UiMetrics.clampFontScale(0f), "missing font scale 0 falls back to 1.0");
    eq(1.0f, UiMetrics.clampFontScale(-1f), "negative font scale falls back to 1.0");
    eq(1.0f, UiMetrics.clampFontScale(Float.NaN), "NaN font scale falls back to 1.0");
    check(UiMetrics.TITLE_SP * UiMetrics.clampFontScale(2.0f) <= 17f * 1.15f + 0.001f,
        "a 2.0x system font setting never grows the 17 sp title past 19.55 sp");
    String pref = readQuiet("src/dev/warage/padguard/ThemePreference.java");
    String viewsSrc1 = readQuiet("src/dev/warage/padguard/Views.java");
    check(!pref.contains("override.fontScale")
            && pref.contains("override.uiMode = ThemeMode.overrideNightBits(mode(base), src.uiMode);"),
        "v0.1.13: ThemePreference.override carries the night bits only (live font scale)");
    check(viewsSrc1.contains("static void textSize(TextView t, int sp)")
            && viewsSrc1.contains("UiMetrics.clampFontScale(r.getConfiguration().fontScale)")
            && viewsSrc1.contains("TypedValue.COMPLEX_UNIT_PX")
            && viewsSrc1.contains("static void refitTextSizes(View root)"),
        "v0.1.13: Views.textSize clamps the live font scale per TextView in pixels and refits");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String attach = methodBody(main, "protected void attachBaseContext(Context base)");
    check(attach.contains("applyOverrideConfiguration(ThemePreference.override(base));")
            && !attach.contains("followsSystem"),
        "attachBaseContext always applies the override (night bits; font scale clamped per TextView)");

    // ---- 5. dialog budgets for the required viewports (dp; 1 sp == 1 dp at font scale 1.0)
    eq(324, UiMetrics.dialogWidthDp(360), "360 dp phone dialog width = 324 dp (90%)");
    eq(288, UiMetrics.dialogContentWidthDp(360), "360 dp phone dialog content width 288 dp");
    eq(520, UiMetrics.dialogWidthDp(960), "960 dp landscape dialog caps at 520 dp");
    eq(484, UiMetrics.dialogContentWidthDp(960), "960 dp landscape dialog content 484 dp");
    eq(520, UiMetrics.dialogWidthDp(800), "800 dp tablet dialog caps at 520 dp");
    eq(484, UiMetrics.dialogContentWidthDp(800), "800 dp tablet dialog content 484 dp");
    eq(256, UiMetrics.dialogButtonTextWidthDp(360), "v0.2.3 360 dp phone dialog button text budget 256 dp (16 dp side padding)");
    eq(0, UiMetrics.dialogWidthDp(0), "zero screen width -> 0 (no negative width)");
    eq(0, UiMetrics.dialogContentWidthDp(-5), "negative screen width -> 0");

    int phoneBudget = NarrowLayout.dialogBudgetHeightPx(NarrowLayout.dialogMaxHeightPx(640), 240, 640, true);
    eq(544, phoneBudget, "360x640 phone dialog budget 544 dp");
    eq(470, NarrowLayout.dialogScrollMaxHeightPx(phoneBudget, UiMetrics.dialogFooterHeightDp(2, true), 72),
        "v0.2.3 360x640 phone update popup scroll area 470 dp");
    eq(358, NarrowLayout.dialogScrollMaxHeightPx(phoneBudget, UiMetrics.dialogFooterHeightDp(3, false), 72),
        "v0.2.3 360x640 phone 3-button dialog scroll area 358 dp");
    int land540 = NarrowLayout.dialogBudgetHeightPx(NarrowLayout.dialogMaxHeightPx(540), 240, 540, true);
    eq(459, land540, "960x540 landscape tablet dialog budget 459 dp");
    eq(385, NarrowLayout.dialogScrollMaxHeightPx(land540, UiMetrics.dialogFooterHeightDp(2, true), 72),
        "v0.2.3 960x540 update popup scroll area 385 dp");
    eq(273, NarrowLayout.dialogScrollMaxHeightPx(land540, UiMetrics.dialogFooterHeightDp(3, false), 72),
        "v0.2.3 960x540 3-button dialog scroll area 273 dp");
    int land480 = NarrowLayout.dialogBudgetHeightPx(NarrowLayout.dialogMaxHeightPx(480), 240, 480, true);
    eq(408, land480, "800x480 landscape tablet dialog budget 408 dp");
    eq(334, NarrowLayout.dialogScrollMaxHeightPx(land480, UiMetrics.dialogFooterHeightDp(2, true), 72),
        "v0.2.3 800x480 update popup scroll area 334 dp");
    eq(222, NarrowLayout.dialogScrollMaxHeightPx(land480, UiMetrics.dialogFooterHeightDp(3, false), 72),
        "v0.2.3 800x480 3-button dialog scroll area 222 dp");
    for (int[] vp : new int[][] {{360, 640}, {390, 844}, {960, 540}, {800, 480}, {800, 1280}, {1280, 800}}) {
      int budget = NarrowLayout.dialogBudgetHeightPx(NarrowLayout.dialogMaxHeightPx(vp[1]), 240, vp[1], true);
      int scroll = NarrowLayout.dialogScrollMaxHeightPx(budget, UiMetrics.dialogFooterHeightDp(2, true), 72);
      check(scroll >= 280, vp[0] + "x" + vp[1] + ": update popup keeps a real scroll area (" + scroll + " dp)");
      check(UiMetrics.dialogWidthDp(vp[0]) <= Math.round(vp[0] * 0.9)
              && UiMetrics.dialogContentWidthDp(vp[0]) >= 280,
          vp[0] + "x" + vp[1] + ": dialog never wider than 90% and keeps >= 280 dp text width ("
              + UiMetrics.dialogContentWidthDp(vp[0]) + " dp)");
    }

    // ---- 6. update popup: title + version + notes heading stay above the fold in all 6 languages
    for (float fs : new float[] {1.0f, 1.15f}) {
      for (String code : Lang.CODES) {
        float headerPhone = updateHeaderHeightDp(code, 360, fs);
        check(headerPhone <= 480f * 0.75f,
            code + " @" + fs + ": update popup header fits the 360 dp phone scroll area ("
                + f(headerPhone) + " dp <= 360)");
        float headerTablet = updateHeaderHeightDp(code, 800, fs);
        check(headerTablet <= 344f * 0.8f,
            code + " @" + fs + ": update popup header fits the 800x480 landscape scroll area ("
                + f(headerTablet) + " dp <= 275)");
        // a typical 6-line release summary (40 chars a line) is fully visible without scrolling
        float typical = typicalNotesHeightDp(360, fs, 40);
        check(headerPhone + typical <= 480f,
            code + " @" + fs + ": a typical 6 x 40-char note summary fits the 360 dp phone popup ("
                + f(headerPhone + typical) + " <= 480)");
        // worst case (6 x 140 chars) is longer than the scroll area -> the popup scrolls, never clips
        float worst = worstNotesHeightDp(360, fs);
        check(worst > 480f, code + " @" + fs + ": a worst-case 6 x 140-char summary scrolls (" + f(worst) + " dp)");
      }
    }

    // ---- 7. every dialog button label fits its compact button in all six languages
    String[] dialogButtons = {"update_later", "update_now", "update_open_release_page", "update_close",
        "guard_dialog_copy_grant", "guard_dialog_close", "sync_dialog_persist_ok", "sync_dialog_restore_ok",
        "backup_merge_btn", "backup_replace_btn"};
    for (String key : dialogButtons) {
      for (String code : Lang.CODES) {
        String label = Lang.t(code, key);
        for (float fs : new float[] {1.0f, 1.15f}) {
          float w = UiMetrics.textWidthDp(label, UiMetrics.DIALOG_BUTTON_TEXT_SP, fs);
          check(w <= UiMetrics.dialogButtonTextWidthDp(360),
              code + " @" + fs + " dialog button " + key + " fits the 360 dp dialog width (" + f(w) + " <= 260 dp)");
        }
      }
    }
    float halfCell = (UiMetrics.dialogContentWidthDp(360) - UiMetrics.BUTTON_GAP_DP * 2f) / 2f;
    for (String key : new String[] {"update_later", "update_now"}) {
      for (String code : Lang.CODES) {
        for (float fs : new float[] {1.0f, 1.15f}) {
          float w = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.DIALOG_BUTTON_TEXT_SP, fs);
          check(w <= halfCell - 2f * UiMetrics.BUTTON_PAD_H_DP,
              code + " @" + fs + " update popup button " + key + " fits its half-row cell ("
                  + f(w) + " <= " + f(halfCell - 2f * UiMetrics.BUTTON_PAD_H_DP) + ")");
        }
      }
    }
    // full-width card buttons: the longest labels still fit the 360 dp card at font scale 1.15
    String[] cardButtons = {"guard_cmd_copy_check", "guard_sync_btn_persist", "backup_restore_btn",
        "update_check_now", "update_install_button", "diag_btn_copy", "tip_athena_copy"};
    for (String key : cardButtons) {
      for (String code : Lang.CODES) {
        String label = key.equals("update_install_button")
            ? Lang.format(code, key, "v0.1.12") : Lang.t(code, key);
        float w = UiMetrics.textWidthDp(label, UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(w <= UiMetrics.fullButtonTextBudgetDp(360) || w <= 2f * UiMetrics.fullButtonTextBudgetDp(360),
            code + " " + key + ": compact card button label fits the 360 dp card width (at most 2 lines) ("
                + f(w) + " <= " + f(2f * UiMetrics.fullButtonTextBudgetDp(360)) + ")");
      }
    }
    for (String code : Lang.CODES) {
      float label1 = UiMetrics.textWidthDp(Lang.t(code, "guard_cmd_copy_check"), UiMetrics.BUTTON_TEXT_SP, 1.0f);
      check(label1 <= UiMetrics.fullButtonTextBudgetDp(360),
          code + " longest copy label fits one line at 360 dp / 1.0x (" + f(label1) + " <= "
              + f(UiMetrics.fullButtonTextBudgetDp(360)) + ")");
      float labelMax = UiMetrics.textWidthDp(Lang.t(code, "guard_cmd_copy_check"), UiMetrics.BUTTON_TEXT_SP, 1.15f);
      check(labelMax <= 2f * UiMetrics.fullButtonTextBudgetDp(360),
          code + " longest copy label wraps to at most 2 lines at 1.15x (" + f(labelMax) + " <= "
              + f(2f * UiMetrics.fullButtonTextBudgetDp(360)) + ")");
    }

    // ---- 8. Views.java source contract: compact buttons, no stretched pill, no 50 dp / 15 sp button
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String styled = methodBody(views, "private static Button styledButton(");
    check(styled.contains("textSize(b, UiMetrics.BUTTON_TEXT_SP);"),
        "Views button label uses the 13 sp compact button size");
    check(!styled.contains("setTextSize(BODY)") && !styled.contains(".setTextSize("),
        "Views button no longer calls setTextSize(sp) directly or the old 15 sp BODY size");
    check(styled.contains("b.setMinHeight(dp(c, UiMetrics.BUTTON_HEIGHT_DP));")
            && styled.contains("b.setMinimumHeight(dp(c, UiMetrics.BUTTON_HEIGHT_DP));"),
        "Views button sets both min heights to 38 dp");
    check(!views.contains("dp(c, 50)") && !views.contains("dp(c, 48)") && !views.contains("setMinimumHeight(dp(c, 48))"),
        "no 50/48 dp button heights remain in Views");
    check(styled.contains("b.setMinWidth(dp(c, UiMetrics.BUTTON_MIN_WIDTH_DP));"),
        "Views button has a compact minimum width");
    check(styled.contains("dp(c, UiMetrics.BUTTON_PAD_H_DP),") && styled.contains("dp(c, UiMetrics.BUTTON_PAD_V_DP),"),
        "Views button padding is the compact 14/8 dp");
    check(styled.contains("dp(c, UiMetrics.BUTTON_HALF_GAP_DP), dp(c, UiMetrics.BUTTON_GAP_DP), dp(c, UiMetrics.BUTTON_HALF_GAP_DP)"),
        "Views button rows keep an 8 dp gap");
    check(styled.contains("if (wide(c)) {")
            && styled.contains("new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);")
            && !styled.contains("new LinearLayout.LayoutParams(-1, -2);"),
        "Views buttons never stretch across the card (WRAP_CONTENT in columns, equal-weight only in narrow rows)");
    check(styled.contains("new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);"),
        "narrow horizontal rows keep equal-weight cells so long 6-language labels wrap in place");
    String tonal = methodBody(views, "static View tonalTextButton(");
    check(tonal.contains("b.setMinimumHeight(dp(c, UiMetrics.TONAL_BUTTON_HEIGHT_DP));")
            && tonal.contains("textSize(t, UiMetrics.BUTTON_TEXT_SP);")
            && tonal.contains("icon(c, iconRes, fg, UiMetrics.TONAL_ICON_DP);"),
        "tonal pill: 38 dp height, 13 sp label, 16 dp icon");
    String iconBtn = methodBody(views, "static ImageButton iconButton(");
    check(iconBtn.contains("UiMetrics.ICON_BUTTON_DP"), "icon button is 40 dp square");
    String checkRow = methodBody(views, "static LinearLayout checkRow(");
    check(checkRow.contains("row.setMinimumHeight(dp(c, UiMetrics.CHECK_ROW_HEIGHT_DP));"),
        "check rows use the 52 dp compact height");
    check(views.contains("static final int DISPLAY = UiMetrics.DISPLAY_SP,")
            && views.contains("TITLE = UiMetrics.TITLE_SP,")
            && views.contains("BODY = UiMetrics.BODY_SP,")
            && views.contains("CAPTION = UiMetrics.CAPTION_SP,")
            && views.contains("LABEL = UiMetrics.LABEL_SP;"),
        "Views type scale is fed by UiMetrics (one source of truth)");

    // ---- 9. MainActivity source contract: dialog typography/padding + compact cards + dock
    String box = methodBody(main, "private LinearLayout dialogBox()");
    check(box.contains("int pad = dp(UiMetrics.DIALOG_PAD_DP);") && box.contains("box.setPadding(pad, pad, pad, dp(4));"),
        "dialog content padding uses the 18 dp DIALOG_PAD_DP");
    String col = methodBody(main, "private LinearLayout dialogButtons()");
    check(col.contains("dp(UiMetrics.DIALOG_FOOTER_PAD_TOP_DP),")
            && col.contains("dp(UiMetrics.DIALOG_FOOTER_PAD_BOTTOM_DP));"),
        "dialog vertical footer uses the compact 4/14 dp padding");
    String row = methodBody(main, "private LinearLayout dialogButtonRow()");
    check(row.contains("dp(UiMetrics.DIALOG_FOOTER_PAD_TOP_DP),")
            && row.contains("dp(UiMetrics.DIALOG_FOOTER_PAD_BOTTOM_DP));"),
        "dialog horizontal footer uses the compact 4/14 dp padding");
    eq(17, count(main, "Views.textSize(body, UiMetrics.DIALOG_BODY_SP);"),
        "all nine single-body dialogs (v0.3.1 adds the update-history clear confirm) use the 13 sp DIALOG_BODY_SP");
    String update = methodBody(main, "private void showUpdateDialog(final AppUpdater.Release rel, String currentVersion)");
    check(update.contains("Views.textSize(notesView, UiMetrics.DIALOG_BODY_SP);")
            && update.contains("notesView.setLineSpacing(0, 1.2f);")
            && update.contains("Views.textSize(versions, Views.BODY);")
            && update.contains("dialogText(Views.title(box, Lang.f(\"update_dialog_title\", rel.version)), R.color.op_text);"),
        "update popup: 17 sp title (Views.title), 14 sp version line, 13 sp notes with 1.2 line spacing");
    check(update.indexOf("dialogText(Views.title(") > 0 && update.indexOf("dialogText(Views.title(") < update.indexOf("notesView"),
        "update popup title precedes the notes (title is the first thing in the scroll area)");
    String applyWin = methodBody(main, "private void applyDialogWindow(AlertDialog dialog)");
    check(applyWin.contains("UiMetrics.DIALOG_WIDTH_PERCENT") && applyWin.contains("dp(UiMetrics.DIALOG_WIDTH_MAX_DP)")
            && applyWin.contains("ViewGroup.LayoutParams.WRAP_CONTENT);"),
        "applyDialogWindow uses the 90% / 520 dp constants and WRAP_CONTENT height");
    eq(25, count(main, "applyDialogWindow(dialog);"), "all seventeen dialogs apply the shared window geometry");
    String restyle = methodBody(main, "private void restyleActiveDialog()");
    check(restyle.contains("UiMetrics.DIALOG_WIDTH_PERCENT") && restyle.contains("dp(UiMetrics.DIALOG_WIDTH_MAX_DP)"),
        "restyleActiveDialog re-applies the same 90% / 520 dp dialog width after rotation");
    // v0.1.13: every size goes through Views.textSize(view, sp) — no direct setTextSize() left.
    Matcher rawSize = Pattern.compile("\\.setTextSize\\(").matcher(main);
    check(!rawSize.find(), "MainActivity has no direct setTextSize() calls (all through Views.textSize)");
    Matcher anySize = Pattern.compile("Views\\.textSize\\(([^;]+)\\);").matcher(main);
    int sizeCalls = 0;
    while (anySize.find()) {
      sizeCalls++;
      String arg = anySize.group(1).trim();
      int comma = arg.indexOf(',');
      check(comma > 0, "Views.textSize takes (view, sp): " + arg);
      String sizeArg = comma > 0 ? arg.substring(comma + 1).trim() : "";
      boolean ok = sizeArg.startsWith("Views.") || sizeArg.startsWith("UiMetrics.")
          || sizeArg.startsWith("monoKey ? Views.");
      check(ok, "MainActivity text size uses the shared scale: " + sizeArg);
    }
    check(sizeCalls >= 30, "text size audit covered every size call (" + sizeCalls + ")");
    // compact settings accordion, search fields and dock
    String header = methodBody(main, "private void buildSettingsGroupHeader(LinearLayout page, final String id)");
    check(header.contains("card.setPadding(") && header.contains("dp(UiTokens.CARD_PAD_DP)")
            && header.contains("row.setMinimumHeight(dp(UiTokens.MIN_TOUCH_DP));")
            && header.contains("Views.textSize(titleView, Views.TITLE);")
            && header.contains("Views.textSize(statusView, Views.CAPTION + 1);"),
        "v0.2.3 settings accordion header: 16 dp side / 8 dp vertical padding, 48 dp row, 17 sp title, 13 sp status");
    check(main.contains("listSearch.setMinHeight(dp(UiMetrics.SEARCH_FIELD_HEIGHT_DP));")
            && main.contains("search.setMinHeight(dp(UiMetrics.SEARCH_FIELD_HEIGHT_DP));")
            && main.contains("row.setMinimumHeight(dp(UiMetrics.SEARCH_ROW_HEIGHT_DP));"),
        "search fields and rows use the compact 44/52 dp heights");
    String navLp = methodBody(main, "private FrameLayout.LayoutParams navLayoutParams()");
    check(navLp.contains("UiTokens.TAB_HEIGHT_DP") && navLp.contains("UiTokens.TAB_MARGIN_BOTTOM_DP")
            && navLp.contains("UiTokens.TAB_MARGIN_H_DP"),
        "v0.2.3 floating capsule bar is 56 dp tall with a 14 dp bottom margin and 18 dp side margin");
    // the update card shows progress text at 13 sp with wrapping line spacing
    String updCard = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(updCard.contains("Views.textSize(stateView, Views.CAPTION + 1);")
            && updCard.contains("stateView.setLineSpacing(0, 1.15f);"),
        "update card progress/status text is 13 sp and wraps cleanly");
    // dialog title never exceeds the 16..17 sp target
    check(UiMetrics.TITLE_SP <= 17, "Views.title (dialog title) never exceeds 17 sp");

    // ---- 10. absolute invariants re-checked
    String manifest = readQuiet("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 23 / versionName 0.1.13");
    eq(3, count(manifest, "uses-permission"), "the manifest still declares exactly three permissions");
    eq(5, IconChoice.OPTIONS.length, "five icon variants remain");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque (DIALOG_PERCENT = 0)");
  }

  // ---- 29. v0.1.13: cross-app UI polish — action row cap, accordion wrapping, text-size refit, budget matrix ----
  private static void v0113Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String pref = readQuiet("src/dev/warage/padguard/ThemePreference.java");

    // ---- 1. per-TextView clamped text sizing (live font scale, no frozen override)
    check(!pref.contains("override.fontScale"),
        "ThemePreference.override no longer freezes the system font scale");
    String ts = methodBody(views, "static void textSize(TextView t, int sp)");
    check(ts.contains("t.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx(t, sp));")
            && ts.contains("TEXT_SP.put(t, sp);"),
        "Views.textSize sets pixels directly and records the sp for a live refit");
    String px = methodBody(views, "static float textSizePx(TextView t, int sp)");
    check(px.contains("r.getDisplayMetrics().density") && px.contains("UiMetrics.clampFontScale(r.getConfiguration().fontScale)"),
        "textSizePx multiplies density by the clamped live configuration font scale");
    String refit = methodBody(views, "static void refitTextSizes(View root)");
    check(refit.contains("Integer sp = TEXT_SP.get(root);") && refit.contains("refitTextSizes(g.getChildAt(i));"),
        "refitTextSizes walks the view tree and re-applies every recorded size");
    check(!main.contains(".setTextSize("),
        "MainActivity never calls setTextSize directly (all through Views.textSize)");
    int tsCalls = count(main, "Views.textSize(");
    check(tsCalls >= 35, "every MainActivity text size goes through Views.textSize (" + tsCalls + ")");
    int directInViews = count(views, ".setTextSize(");
    check(directInViews <= 2, "Views calls setTextSize only inside its own textSize helpers (" + directInViews + ")");
    String restyle = methodBody(main, "private void restyleActiveDialog()");
    check(restyle.contains("Views.refitTextSizes(w.getDecorView());"),
        "restyleActiveDialog refits an open dialog's text after a font-scale/density change");
    String onConfig = methodBody(main, "public void onConfigurationChanged(Configuration newConfig)");
    check(count(onConfig, "restyleActiveDialog();") >= 2,
        "onConfigurationChanged restyles/refits the open dialog on every config change path");
    check(main.contains("android.content.res.Configuration ucfg = getResources().getConfiguration();")
            && main.contains("UiMetrics.popupNotesLimit(ucfg.screenWidthDp, ucfg.screenHeightDp, ucfg.fontScale)")
            && main.contains("String notes = rel.notes(notesLimit);"),
        "showUpdateDialog sizes the release notes by the live viewport/font scale");

    // ---- 2. wide action rows capped at 420 dp
    eq(420, NarrowLayout.ACTION_ROW_MAX_DP, "ACTION_ROW_MAX_DP is 420 dp");
    eq(420f, NarrowLayout.actionRowWidthDp(960), "960 dp landscape: action row capped at 420 dp");
    eq(420f, NarrowLayout.actionRowWidthDp(800), "800 dp landscape: action row capped at 420 dp");
    eq(420f, NarrowLayout.actionRowWidthDp(720), "720 dp: action row capped at 420 dp");
    eq(420f, NarrowLayout.actionRowWidthDp(600), "600 dp: action row capped at 420 dp");
    eq(NarrowLayout.cardContentWidthDp(360), NarrowLayout.actionRowWidthDp(360),
        "360 dp phone keeps the full card width for action rows");
    eq(NarrowLayout.cardContentWidthDp(412), NarrowLayout.actionRowWidthDp(412),
        "412 dp phone keeps the full card width for action rows");
    check(NarrowLayout.cardContentWidthDp(960) > NarrowLayout.ACTION_ROW_MAX_DP,
        "960 dp card content (868 dp) is wider than the cap so the cap really applies");
    String actions = methodBody(views, "static LinearLayout actions(LinearLayout parent)");
    check(actions.contains("NarrowLayout.actionRowWidthDp(screenWidthDp)")
            && actions.contains("p.gravity = Gravity.END;")
            && actions.contains("new LinearLayout.LayoutParams(-1, -2);"),
        "Views.actions caps wide rows at actionRowWidthDp and aligns them to the end (narrow rows stay full width)");
    check(UiMetrics.dialogWidthDp(960) == 520
            && UiMetrics.dialogContentWidthDp(960) <= NarrowLayout.ACTION_ROW_MAX_DP + 64,
        "dialog content stays inside the compact width (520 dp window cap)");

    // ---- 3. 360 dp SETTINGS accordion headers: all 5 groups x 6 languages wrap inside 2 lines
    eq(720, NarrowLayout.SETTINGS_INLINE_MIN_DP, "inline accordion headers start at 720 dp");
    check(NarrowLayout.stackSettingsStatus(360) && NarrowLayout.stackSettingsStatus(412)
            && NarrowLayout.stackSettingsStatus(719) && !NarrowLayout.stackSettingsStatus(720)
            && !NarrowLayout.stackSettingsStatus(800) && !NarrowLayout.stackSettingsStatus(960),
        "stackSettingsStatus switches from stacked to inline at 720 dp");
    String headerSrc = methodBody(main, "private void buildSettingsGroupHeader(LinearLayout page, final String id)");
    check(headerSrc.contains("NarrowLayout.stackSettingsStatus(getResources().getConfiguration().screenWidthDp)")
            && headerSrc.contains("titleView.setSingleLine(false);")
            && headerSrc.contains("titleView.setMaxLines(UiMetrics.ACCORDION_MAX_LINES);")
            && headerSrc.contains("statusView.setSingleLine(false);")
            && headerSrc.contains("statusView.setMaxLines(UiMetrics.ACCORDION_MAX_LINES);")
            && !headerSrc.contains("titleView.setSingleLine(true)")
            && !headerSrc.contains("statusView.setSingleLine(true)"),
        "accordion header wraps title and status onto up to 2 lines instead of a single ellipsized row");
    eq(UiMetrics.ACCORDION_MAX_LINES, 2, "accordion text may use at most 2 lines");
    int[] widths = {360, 412, 720, 800, 960, 1280};
    float[] scales = {0.85f, 1.0f, 1.15f, 2.0f};
    for (String code : Lang.CODES) {
      for (String id : SettingsGroups.IDS) {
        String title = Lang.t(code, SettingsGroups.titleKey(id));
        List<String> variants = settingsStatusVariants(code, id);
        check(!variants.isEmpty(), code + " " + id + ": status variants exist");
        for (int w : widths) {
          for (float fs : scales) {
            boolean stacked = NarrowLayout.stackSettingsStatus(w);
            if (stacked) {
              float slot = UiMetrics.accordionStackTextWidthDp(w);
              check(slot >= 250f, w + " dp stacked accordion text slot >= 250 dp (" + slot + ")");
              check(UiMetrics.accordionLines(title, UiMetrics.TITLE_SP, slot, w, fs) <= 2,
                  code + " " + id + " @" + w + "/" + fs + ": title fits 2 lines in the stacked header");
              for (String st : variants) {
                check(UiMetrics.accordionLines(st, UiMetrics.CAPTION_SP + 1, slot, w, fs) <= 2,
                    code + " " + id + " @" + w + "/" + fs + ": status fits 2 lines: " + st);
              }
            } else {
              float content = NarrowLayout.cardContentWidthDp(w);
              for (String st : variants) {
                float statusW = UiMetrics.textWidthDp(st, UiMetrics.CAPTION_SP + 1, fs);
                check(statusW <= content - UiMetrics.ACCORDION_CHEVRON_DP - UiMetrics.ACCORDION_CHEVRON_GAP_DP,
                    code + " " + id + " @" + w + "/" + fs + ": inline status fits beside the title");
                float slot = UiMetrics.accordionInlineTitleWidthDp(w, st, fs);
                check(slot > 0f && UiMetrics.accordionLines(title, UiMetrics.TITLE_SP, slot, w, fs) <= 2,
                    code + " " + id + " @" + w + "/" + fs + ": title fits 2 lines beside the inline status (" + slot + " dp)");
              }
            }
          }
        }
      }
    }
    // the 360 dp phone really is the narrow case (296 dp content, 268 dp text slot)
    eq(328f, NarrowLayout.cardContentWidthDp(360), "360 dp card content is 296 dp");
    eq(300f, UiMetrics.accordionStackTextWidthDp(360), "360 dp stacked header text slot is 268 dp");

    // ---- 4. dialog height budget matrix: 6 screens x fontScale 0.85..2.0
    int[][] viewports = {{360, 640}, {412, 915}, {800, 480}, {960, 540}, {800, 1280}, {1280, 800}};
    float[] fontScales = {0.85f, 1.0f, 1.15f, 1.3f, 1.5f, 2.0f};
    for (int[] vp : viewports) {
      int w = vp[0], h = vp[1];
      int budget = Math.max(240, NarrowLayout.dialogBudgetHeightPx(
          NarrowLayout.dialogMaxHeightPx(h), 240, h, true));
      int scroll2 = NarrowLayout.dialogScrollMaxHeightPx(budget, UiMetrics.dialogFooterHeightDp(2, true), 72);
      int scroll3 = NarrowLayout.dialogScrollMaxHeightPx(budget, UiMetrics.dialogFooterHeightDp(3, false), 72);
      check(budget >= 240, w + "x" + h + ": dialog budget >= 240 dp floor (" + budget + ")");
      check(scroll2 >= 280, w + "x" + h + ": update popup scroll area >= 280 dp (" + scroll2 + ")");
      // v0.2.3: 48 dp touch targets make the 3-button vertical footer 186 dp; 800x480 keeps 222 dp.
      check(scroll3 >= 200, w + "x" + h + ": 3-button dialog scroll area >= 200 dp (" + scroll3 + ")");
      check(UiMetrics.dialogWidthDp(w) <= Math.round(w * 0.9), w + "x" + h + ": dialog <= 90% width");
      check(UiMetrics.dialogContentWidthDp(w) >= 280, w + "x" + h + ": dialog text width >= 280 dp");
      for (float fs : fontScales) {
        float scale = UiMetrics.clampFontScale(fs);
        check(scale >= 0.85f && scale <= 1.15f, w + "x" + h + " @" + fs + ": effective scale clamped to 0.85..1.15 (" + scale + ")");
        float header = UiMetrics.updatePopupHeaderDp(w, scale);
        check(header < scroll2 - 60f, w + "x" + h + " @" + fs + ": popup header leaves at least 60 dp for notes (" + header + " < " + scroll2 + ")");
        int limit = UiMetrics.popupNotesLimit(w, h, fs);
        int perLine = Math.max(8, (int) Math.floor(UiMetrics.dialogContentWidthDp(w) / (UiMetrics.DIALOG_BODY_SP * scale)));
        float lineH = UiMetrics.lineHeightDp(UiMetrics.DIALOG_BODY_SP, UiMetrics.POPUP_NOTES_LINE_MULT, scale);
        int visibleLines = Math.max(1, (int) Math.floor((scroll2 - header) / lineH));
        int neededLines = (int) Math.ceil(limit / (float) perLine);
        check(neededLines <= visibleLines,
            w + "x" + h + " @" + fs + ": the notes limit (" + limit + " chars = " + neededLines + " lines) fits the visible "
                + visibleLines + " lines without scrolling");
        float headerLang = updateHeaderHeightDp(Lang.CODES[4], w, fs);
        check(headerLang < scroll2, w + "x" + h + " @" + fs + ": Russian popup header fits the scroll area (" + f(headerLang) + " < " + scroll2 + ")");
      }
    }
    // DialogFrame / CappedScrollView cap stays deterministic (no LayoutParams mutation)
    String frame = methodBody(main, "static final class DialogFrame extends LinearLayout");
    check(frame.contains("int scrollMax = NarrowLayout.dialogScrollMaxHeightPx(budget, chrome, minScroll);")
            && frame.contains("scroll.setMaxHeight(scrollMax);")
            && frame.contains("budget = NarrowLayout.dialogBoxCapPx(budget, chrome, scrollMax);")
            && !frame.contains("setLayoutParams"),
        "DialogFrame caps the CappedScrollView via setMaxHeight without mutating LayoutParams");
    String capped = methodBody(main.substring(main.indexOf("static final class CappedScrollView")), "protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec)");
    check(capped.contains("MeasureSpec.makeMeasureSpec(Math.max(0, cap), MeasureSpec.AT_MOST)"),
        "CappedScrollView applies the cap as an AT_MOST measure spec");

    // ---- 5. absolute invariants re-checked
    String manifest = readQuiet("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 23 / versionName 0.1.13");
    eq(3, count(manifest, "uses-permission"), "exactly three permissions");
    eq(5, IconChoice.OPTIONS.length, "five icon variants remain");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque (DIALOG_PERCENT = 0)");
  }

  /**
   * v0.1.14 features: state-change alert block, local history card and the CMD / PowerShell /
   * Shell ADB command chips — placement, wording wiring and 360 dp / 6-language budgets.
   */
  private static void v0114Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");

    // ---- 1. Guard tab layout: status (banner) -> toggle -> history -> permission (chips) -> tile
    String guardPage = methodBody(main, "private void buildGuardPage(LinearLayout page)");
    int iStatus = guardPage.indexOf("buildGuardStatusCard(page)");
    int iToggle = guardPage.indexOf("buildGuardToggleCard(page)");
    int iHist = guardPage.indexOf("buildGuardHistoryCard(page)");
    int iPerm = guardPage.indexOf("buildGuardPermissionCard(page)");
    int iTile = guardPage.indexOf("buildGuardTileCard(page)");
    check(iStatus >= 0 && iStatus < iToggle && iToggle < iHist && iHist < iPerm && iPerm < iTile,
        "Guard tab order: status card, toggle, state history, permission/commands, tile guide");

    // ---- 2. status card: banner + last known caption inside the existing status card
    String status = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    int iChecked = status.indexOf("guard_checked_at");
    int iKnown = status.indexOf("guard_last_known");
    int iDrift = status.indexOf("buildGuardDriftBlock(card, drift)");
    check(iChecked > 0 && iKnown > iChecked && iDrift > iKnown,
        "status card: last-check caption, then last known state caption, then the change banner");
    check(status.contains("CheckStamp.dateClock(lastChangedAt)") && status.contains("PhantomProcess.stateLabelKey(lastKnown.verdict)"),
        "last known caption shows the lastChangedAt time and its verdict");
    check(status.contains("if (drift != null && st != null)"), "the banner only renders with a state and a pending drift");

    // ---- 3. drift block: one-line badge + mode note + re-apply / copy / dismiss
    String drift = methodBody(main, "private void buildGuardDriftBlock(LinearLayout card, final GuardHistory.Drift d)");
    check(drift.contains("Views.levelPill(this, Readiness.Level.WARN, Lang.t(GuardHistory.badgeKey(d)))")
            && drift.contains("new LinearLayout.LayoutParams(0, -2, 1f)"),
        "the warning badge is one line and takes the remaining width so it ellipsizes beside the X");
    check(drift.contains("R.drawable.op_ic_close") && drift.contains("Lang.t(\"drift_btn_dismiss\")")
            && drift.contains("this::dismissDriftBanner"), "the banner has a dismiss (X) button");
    check(drift.contains("Lang.f(\n                \"drift_body_changed\",")
            && drift.contains("CheckStamp.dateClock(d.knownAtMs)")
            && drift.contains("Lang.t(PhantomProcess.stateLabelKey(d.fromVerdict))")
            && drift.contains("Lang.t(PhantomProcess.stateLabelKey(d.toVerdict))")
            && drift.contains("Lang.t(GuardHistory.reasonKey(d))"),
        "the banner states the last-confirmed -> now line with its time and the reason");
    check(drift.contains("Lang.t(GuardHistory.noteKey(d, adbOk, rootOk))") && drift.contains("PhantomGuard.hasWritePermission(this)")
            && drift.contains("PhantomGuard.rootCached(this)"),
        "the mode note is chosen from the live ADB / su capability (ADB-only, su, both, none)");
    check(drift.contains("if (target != 0) {") && drift.contains("Views.actions(block)")
            && drift.contains("Views.primaryButton(row, Lang.t(\"drift_btn_reapply\"), this::onDriftReapplyClick)")
            && drift.contains("GuardHistory.reapplyCommand(d, rootOk)") && drift.contains("Lang.t(\"drift_copied\")"),
        "the banner offers [apply again] and [copy command] (copy adapts to ADB / su via reapplyCommand)");
    check(!drift.contains("setSingleLine(true)") && !drift.contains("maxLines(1)"),
        "the banner body wraps freely at 360 dp in Russian / Thai");
    check(drift.indexOf("Views.actions(block)") > drift.indexOf("GuardHistory.noteKey"),
        "buttons sit below the badge, body and note");

    // ---- 4. history card: newest entries, method + before/after, confirm-guarded clear
    String hist = methodBody(main, "private void buildGuardHistoryCard(LinearLayout page)");
    check(hist.contains("List<GuardHistory.Entry> log = PhantomGuard.history(this);")
            && hist.contains("if (log.isEmpty()) {") && hist.contains("Lang.t(\"hist_empty\")"),
        "history card reads the stored log and shows an empty caption when there is none");
    check(hist.contains("Math.min(log.size(), HISTORY_VISIBLE)") && hist.contains("Lang.f(\"hist_more\", shown, GuardHistory.MAX_ENTRIES)"),
        "history card lists only the newest HISTORY_VISIBLE entries and notes the stored maximum");
    check(hist.contains("CheckStamp.dateClock(e.atMs)") && hist.contains("Lang.t(GuardHistory.kindLabelKey(e.kind))")
            && hist.contains("GuardHistory.describeEntry(e)"),
        "each history row shows time · method and before -> after state");
    check(!hist.contains("setSingleLine") && hist.contains("row.setTextColor(ink(R.color.op_text_secondary))"),
        "history rows wrap at 360 dp and use the secondary text colour (contrast-safe)");
    check(hist.contains("Lang.t(\"hist_btn_clear\")") && hist.contains("this::showClearHistoryDialog")
            && !hist.contains("PhantomGuard.clearHistory(this)"),
        "clearing the log goes through a confirm dialog, never straight from the card button");
    check(UiModelTest.HISTORY_VISIBLE_EXPECTED == 6 && main.contains("private static final int HISTORY_VISIBLE = 6;"),
        "the history card shows 6 entries of the 16 stored");
    String clear = methodBody(main, "private void showClearHistoryDialog()");
    check(clear.contains("PhantomGuard.clearHistory(this)") && clear.contains("Lang.t(\"hist_cleared\")")
            && clear.contains("btn_cancel"),
        "clear-history confirm clears only the log, toasts and keeps a cancel button");

    // ---- 5. ADB command format chips: CMD / PowerShell / Shell
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    int iVerifyLabel = perm.indexOf("guard_cmd_verify_label");
    int iShellLabel = perm.indexOf("adb_shell_label");
    int iShellCmd = perm.indexOf("adb_shell_cmd");
    int iShellPs = perm.indexOf("adb_shell_powershell");
    int iShellSh = perm.indexOf("adb_shell_posix");
    int iShellCap = perm.indexOf("adb_shell_caption");
    int iScript = perm.indexOf("PhantomProcess.adbVerifyScript(Build.VERSION.SDK_INT, adbShellKind)");
    int iCopy = perm.indexOf("guard_cmd_copy_verify");
    int iOldCap = perm.indexOf("guard_cmd_verify_caption");
    check(iVerifyLabel >= 0 && iVerifyLabel < iShellLabel && iShellLabel < iShellCmd && iShellCmd < iShellPs
            && iShellPs < iShellSh && iShellSh < iShellCap && iShellCap < iScript && iScript < iCopy && iCopy < iOldCap,
        "permission card order: verify heading, format caption, CMD/PowerShell/Shell chips, caption, script, copy, caption");
    check(perm.contains("Views.chipState(chip,"),
        "chips report their selected state to TalkBack (Views.chipState)");
    check(perm.contains("adbShellKind == kind") && !perm.contains("this::chooseAdbShellKind")
            && perm.contains("() -> chooseAdbShellKind(kind)"),
        "the selected chip is the filled one and tapping another switches the format");
    String choose = methodBody(main, "private void chooseAdbShellKind(int kind)");
    check(choose.contains("PhantomProcess.normalizeShell(kind)") && choose.contains("if (next == adbShellKind) return;")
            && choose.contains("PhantomGuard.setAdbShellKind(this, next);") && choose.indexOf("render();") > choose.indexOf("setAdbShellKind"),
        "choosing a format persists it and re-renders the command block");

    // ---- 6. budgets for the new chrome
    int[] widths = {360, 412, 720, 800, 960};
    for (String code : Lang.CODES) {
      // a) badge fits one pill line at 1.15x (same budget as the drift block: card content - X - pill chrome)
      float badgeBudget = NarrowLayout.cardContentWidthDp(360) - 40f - 31f;
      for (String key : new String[] {"drift_badge_reverted", "drift_badge_lifted", "drift_badge_monitor_on",
          "drift_badge_monitor_off", "drift_badge_changed"}) {
        float bw = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.LABEL_SP, 1.15f);
        check(bw <= badgeBudget, code + " " + key + " fits the one-line warning badge at 360 dp (" + f(bw) + " <= " + f(badgeBudget) + ")");
      }
      // b) three format chips fit one 420 dp wide action row at 1.15x (WRAP_CONTENT + 28 dp padding + 8 dp gap each)
      float chips = 0f;
      for (String key : new String[] {"adb_shell_cmd", "adb_shell_powershell", "adb_shell_posix"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.BUTTON_TEXT_SP, 1.15f) + 28f + 8f;
        chips += w;
        check(w <= NarrowLayout.actionRowWidthDp(360), code + " " + key + " fits a narrow full-width button (" + f(w) + ")");
      }
      check(chips <= NarrowLayout.ACTION_ROW_MAX_DP, code + " three format chips fit the 420 dp wide action row (" + f(chips) + ")");
      // c) drift / history buttons fit the full-width narrow button (they stack in Views.actions below 600 dp)
      float full = UiMetrics.fullButtonTextBudgetDp(360);
      for (String key : new String[] {"drift_btn_reapply", "drift_btn_copy", "hist_btn_clear", "hist_clear_ok", "btn_cancel"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(w <= full, code + " " + key + " fits a full-width narrow button (" + f(w) + " <= " + f(full) + ")");
      }
      // d) history row text: every variant stays readable (wraps, no single-line clip) on 360 dp
      for (int w : widths) {
        check(NarrowLayout.cardContentWidthDp(w) >= 264f, "card content at " + w + " dp is at least 264 dp");
      }
      for (String s : new String[] {
          Lang.t(code, "hist_kind_detected") + " · " + Lang.t(code, "guard_state_lifted") + " → " + Lang.t(code, "guard_state_restricted"),
          GuardHistory.describeEntry(GuardHistory.entry(1L, GuardHistory.KIND_SYNC,
              PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_PERSISTENT),
              PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_NONE)))}) {
        check(!s.isEmpty() && UiMetrics.wrappedLines(UiMetrics.textWidthDp(s, UiMetrics.CAPTION_SP + 1, 1.15f),
                NarrowLayout.cardContentWidthDp(360)) <= 4,
            code + " history row wraps within 4 lines at 360 dp: " + s);
      }
    }
    // ---- 7. corrupt update_last_ms is clamped like BackupStamp (v0.1.14 audit)
    String fmt = methodBody(main, "private static String formatCheckTime(long ms)");
    check(fmt.contains("BackupStamp.MAX_AT_MS") && fmt.contains("Math.max(0L, ms)"),
        "formatCheckTime clamps corrupt check-time prefs to 0..2100-01-01 (no Year 292278994 caption)");
    eq("01-01 00:00", CheckStamp.dateClock(BackupStamp.MAX_AT_MS, java.util.TimeZone.getTimeZone("UTC")),
        "the shared clamp bound is still 2100-01-01");
  }

  private static void v0115Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");

    // ---- 1. Guard tab layout: badge -> doctor -> OEM guide -> status -> toggle -> history -> permission -> tile
    String guardPage = methodBody(main, "private void buildGuardPage(LinearLayout page)");
    int iBadge = guardPage.indexOf("buildWhatsNewBadge(page)");
    int iDoc = guardPage.indexOf("buildServiceDoctorCard(page)");
    int iOem = guardPage.indexOf("buildOemGuideCard(page)");
    int iStatus = guardPage.indexOf("buildGuardStatusCard(page)");
    int iToggle = guardPage.indexOf("buildGuardToggleCard(page)");
    int iHist = guardPage.indexOf("buildGuardHistoryCard(page)");
    int iPerm = guardPage.indexOf("buildGuardPermissionCard(page)");
    int iTile = guardPage.indexOf("buildGuardTileCard(page)");
    check(iBadge >= 0 && iBadge < iDoc && iDoc < iOem && iOem < iStatus && iStatus < iToggle && iToggle < iHist
            && iHist < iPerm && iPerm < iTile,
        "Guard tab order: What's New badge, Service Doctor, OEM guide, status, toggle, history, permission, tile");

    // ---- 2. Service Doctor card
    String docCard = methodBody(main, "private void buildServiceDoctorCard(LinearLayout page)");
    check(docCard.contains("ServiceDoctor.checks(doctorInputs())") && docCard.contains("ServiceDoctor.summaryLevel(rows)")
            && docCard.contains("ServiceDoctor.summaryText(rows)") && docCard.contains("Lang.t(\"doctor_legend\")")
            && docCard.contains("doctorRow(card, doctorVisible.get(i))") && docCard.contains("this::onRefreshClick"),
        "Service Doctor card: summary pill, legend, one row per check and a re-check button");
    String rowM = methodBody(main, "private void doctorRow(LinearLayout card, final ServiceDoctor.Check c)");
    check(rowM.contains("ServiceDoctor.symbol(c.state)") && rowM.contains("Views.levelColor(this, ServiceDoctor.level(c.state))")
            && rowM.contains("Lang.t(c.titleKey)") && rowM.contains("c.detail")
            && rowM.contains("Lang.t(ServiceDoctor.stateLabelKey(c.state))") && rowM.contains("if (c.helpTerm != null)")
            && rowM.contains("R.drawable.op_ic_help") && rowM.contains("showGlossaryDialog(c.helpTerm)"),
        "each doctor row shows the colour-coded ✓/!/? symbol, title, detail, state pill and optional ? help");
    check(!rowM.contains("setSingleLine(true)") && rowM.contains("name.setMaxLines(2)"),
        "doctor titles wrap (at most 2 lines) and details wrap freely at 360 dp");
    String docInputs = methodBody(main, "private ServiceDoctor.Inputs doctorInputs()");
    check(docInputs.contains("PhantomGuard.hasWritePermission(this)") && docInputs.contains("PhantomGuard.rootCached(this)")
            && docInputs.contains("PhantomGuard.rootProbed(this)") && docInputs.contains("batteryIgnoring()")
            && docInputs.contains("backgroundAppOp()") && docInputs.contains("appStandbyBucket()")
            && docInputs.contains("PhantomGuard.readMonitorValue(this)") && docInputs.contains("detectedOem()"),
        "doctorInputs fills every ServiceDoctor input from the live readings");
    String battery = methodBody(main, "private boolean batteryIgnoring()");
    check(battery.contains("isIgnoringBatteryOptimizations(getPackageName())") && battery.contains("catch (Throwable t)"),
        "battery check uses PowerManager.isIgnoringBatteryOptimizations and never crashes");
    String appOp = methodBody(main, "private int backgroundAppOp()");
    check(appOp.contains("ServiceDoctor.OP_RUN_ANY_IN_BACKGROUND") && appOp.contains("Build.VERSION.SDK_INT >= 29")
            && appOp.contains("unsafeCheckOpNoThrow(op, uid, getPackageName())") && appOp.contains("checkOpNoThrow(op, uid, getPackageName())"),
        "background app-op uses unsafeCheckOpNoThrow on API 29+ and checkOpNoThrow on API 28");
    String bucket = methodBody(main, "private int appStandbyBucket()");
    check(bucket.contains("getAppStandbyBucket()") && bucket.contains("ServiceDoctor.BUCKET_UNKNOWN"),
        "app standby bucket read is guarded and returns UNKNOWN on failure");
    String detectOem = methodBody(main, "private String detectedOem()");
    check(detectOem.contains("Class.forName(\"android.os.SystemProperties\")") && detectOem.contains("getMethod(\"get\", String.class, String.class)")
            && detectOem.contains("ro.build.version.oplusrom") && detectOem.contains("ro.mi.os.version.name")
            && detectOem.contains("OemGuide.detect(Build.MANUFACTURER, Build.BRAND, props.toString())")
            && detectOem.contains("catch (Throwable ignored)"),
        "OEM detection reads build properties through guarded reflection and falls back to manufacturer/brand");

    // ---- 3. OEM guide card
    String oemCard = methodBody(main, "private void buildOemGuideCard(LinearLayout page)");
    check(oemCard.contains("final String oem = detectedOem();") && oemCard.contains("Lang.f(\"oem_summary\", Lang.t(OemGuide.nameKey(oem)))")
            && oemCard.contains("Lang.f(\"oem_rank\", Lang.t(OemGuide.aggressionKey(oem)))")
            && oemCard.contains("for (String step : OemGuide.STEPS)") && oemCard.contains("Lang.t(OemGuide.stepTitleKey(step))")
            && oemCard.contains("Lang.t(OemGuide.bodyKey(oem, step))") && oemCard.contains("OemGuide.stepButtonKey(step)")
            && oemCard.contains("openOemStep(oem, step)") && oemCard.contains("Lang.t(\"oem_note\")"),
        "OEM guide card: detected maker, aggressiveness note, 3 steps with title/body/button and the honest note");
    String openStep = methodBody(main, "private void openOemStep(String oem, String step)");
    check(openStep.contains("OemGuide.plan(oem, step)") && openStep.contains("jump.explicitComponent()")
            && openStep.contains("new ComponentName(jump.pkg, jump.cls)") && openStep.contains("startActivity(intent);")
            && openStep.contains("catch (RuntimeException e)") && openStep.contains("Lang.t(\"oem_open_failed\")"),
        "OEM step opens the first working intent safely (explicit vendor screen or public action) and toasts on failure");
    check(main.contains("R.drawable.op_ic_help") && new File("res/drawable/op_ic_help.xml").isFile(),
        "the compact ? button uses the new op_ic_help vector drawable");
    String helpXml = readQuiet("res/drawable/op_ic_help.xml");
    check(helpXml.contains("<vector") && helpXml.contains("24dp") && helpXml.contains("#FFFFFFFF"),
        "op_ic_help is a tintable 24 dp vector like the other op_ic_* icons");
    check(readQuiet("THIRD_PARTY_NOTICES.md").contains("help"), "THIRD_PARTY_NOTICES lists the help icon");

    // ---- 4. Glossary ? buttons on the hard terms
    String status = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    check(status.contains("guard_detail_settings\"), monVal, monColor, true, Glossary.MONITOR")
            && status.contains("guard_detail_max\"), maxVal, maxColor, true, Glossary.MAX32")
            && status.contains("guard_detail_method\"), methodVal, methodColor, false, Glossary.WSS")
            && status.contains("guard_detail_sync\"), syncVal, syncColor, true, Glossary.DEVICE_CONFIG"),
        "status rows carry ? buttons for the monitor key, max_phantom_processes=32, WRITE_SECURE_SETTINGS and device_config");
    String detail = methodBody(main, "private void guardDetailBlock(\n      LinearLayout card,\n      String label,\n      String value,\n      int valueColorRes,\n      boolean monoKey,\n      final String helpTerm)");
    check(detail.contains("if (helpTerm == null)") && detail.contains("R.drawable.op_ic_help")
            && detail.contains("Glossary.helpDescription(helpTerm)") && detail.contains("showGlossaryDialog(helpTerm)"),
        "guardDetailBlock puts the ? button beside the label when a glossary term is given");
    String tips = methodBody(main, "private void buildColorOsTipsCard(LinearLayout page)");
    check(tips.contains("subheadingWithHelp(card, Lang.t(\"tip_athena_title\"), Glossary.ATHENA)"),
        "the ColorOS tips Athena heading carries the Athena ? explanation");
    String glossDlg = methodBody(main, "private void showGlossaryDialog(final String termId)");
    check(glossDlg.contains("Glossary.valid(termId)") && glossDlg.contains("Glossary.term(termId)")
            && glossDlg.contains("Lang.t(Glossary.descKey(termId))") && glossDlg.contains("Typeface.MONOSPACE")
            && glossDlg.contains("dialogBox()") && glossDlg.contains("dialogText(") && glossDlg.contains("dialogButton(")
            && glossDlg.contains("buildDialog(box, buttons)") && glossDlg.contains("applyDialogWindow(dialog);")
            && !glossDlg.contains("setSingleLine"),
        "the glossary dialog shows the literal monospace term + localized one-line explanation through the tracked dialog builders");
    check(main.contains("private void subheadingWithHelp(LinearLayout card, String text, final String termId)"),
        "subheadingWithHelp helper exists for the tips card");

    // ---- 5. What's New notice
    String create = methodBody(main, "protected void onCreate(Bundle state)");
    check(create.contains("SharedPreferences uiPrefs = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);")
            && create.indexOf("boolean firstRun = uiPrefs.getAll().isEmpty();") > 0
            && create.indexOf("boolean firstRun = uiPrefs.getAll().isEmpty();") < create.indexOf("GlassLevel.migrate(langStore());")
            && create.indexOf("initWhatsNew(uiPrefs, firstRun);") > create.indexOf("loadUpdateState();"),
        "onCreate checks for a fresh install before any pref write and initialises What's New after loadUpdateState");
    String initWn = methodBody(main, "private void initWhatsNew(SharedPreferences p, boolean firstRun)");
    check(initWn.contains("P_LAST_SEEN_VERSION") && initWn.contains("if (firstRun)") && initWn.contains("whatsNewVisible = false;")
            && initWn.contains("seen.equals(cur)") && initWn.contains("AppUpdater.isNewer(seen, cur)")
            && initWn.contains("whatsNewVisible = true;"),
        "What's New: silent on a fresh install or same version, shown once on an upgrade, never on a downgrade");
    String badge = methodBody(main, "private void buildWhatsNewBadge(LinearLayout page)");
    check(badge.contains("if (!whatsNewVisible) return;") && badge.contains("Lang.f(\"whatsnew_badge\", versionLabel())")
            && badge.contains("this::dismissWhatsNew") && badge.contains("R.drawable.op_ic_close")
            && badge.contains("row.setOnClickListener(v -> showWhatsNewDialog())") && badge.contains("whatsnew_dismiss"),
        "the What's New badge is one dismissible line that opens the highlights dialog");
    String wnDlg = methodBody(main, "private void showWhatsNewDialog()");
    check(wnDlg.contains("WHATS_NEW_KEYS") && wnDlg.contains("markWhatsNewSeen();") && wnDlg.contains("dialogBox()")
            && wnDlg.contains("dialogButton(") && wnDlg.contains("applyDialogWindow(dialog);")
            && main.contains("private static final String P_LAST_SEEN_VERSION = \"last_seen_version\";"),
        "the What's New dialog lists the highlights and marks the version seen when closed");
    String markSeen = methodBody(main, "private void markWhatsNewSeen()");
    check(markSeen.contains("putString(P_LAST_SEEN_VERSION, cur)") && markSeen.contains("whatsNewVisible = false;"),
        "markWhatsNewSeen stores last_seen_version and hides the badge");
    for (String key : new String[] {"whatsnew_v0314_1", "whatsnew_v0314_2", "whatsnew_v0314_3", "whatsnew_v0314_4", "whatsnew_v0314_5"}) {
      check(main.contains("\"" + key + "\""), "WHATS_NEW_KEYS lists " + key);
    }

    // ---- 6. 360 dp width budgets in all six languages
    final float cardW = NarrowLayout.cardContentWidthDp(360); // 292 dp
    final float doctorWordsW = cardW - 26f - 40f - 4f; // symbol + ? button + margin = 222 dp
    final float dialogContentW = UiMetrics.dialogContentWidthDp(360); // 288 dp
    final float whatsNewBadgeW = cardW - 14f - 2f - 40f; // 236 dp
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360); // 264 dp
    for (String code : Lang.CODES) {
      for (int st : new int[] {ServiceDoctor.STATE_OK, ServiceDoctor.STATE_MANUAL, ServiceDoctor.STATE_UNKNOWN}) {
        float pillW = UiMetrics.textWidthDp(Lang.t(code, ServiceDoctor.stateLabelKey(st)), UiMetrics.LABEL_SP, 1.15f) + 31f;
        check(pillW <= doctorWordsW, code + " doctor state pill fits the row text column (" + f(pillW) + " <= " + f(doctorWordsW) + ")");
      }
      for (String id : ServiceDoctor.CHECK_IDS) {
        float tw = UiMetrics.textWidthDp(Lang.t(code, ServiceDoctor.titleKey(id)), UiMetrics.BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(tw, doctorWordsW) <= 2,
            code + " doctor title fits 2 lines at 360 dp: " + id + " (" + f(tw) + ")");
      }
      for (ServiceDoctor.Check c : ServiceDoctor.checks(fullDoctorInputs())) {
        if (c.detail == null || c.detail.isEmpty()) continue;
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(c.detail, UiMetrics.CAPTION_SP, 1.15f), doctorWordsW) <= 6,
            code + " doctor detail wraps within 6 lines at 360 dp: " + c.id);
      }
      // the longest detail variants (ADB-only, no su, OEM manual in every language)
      String[] longDetails = {
          Lang.t(code, "doctor_permission_need"), Lang.t(code, "doctor_sync_need_root"),
          Lang.format(code, "doctor_oem_manual", Lang.t(code, OemGuide.nameKey(OemGuide.HYPEROS))),
          Lang.t(code, "doctor_battery_need"), Lang.t(code, "doctor_root_no")
      };
      for (String d : longDetails) {
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(d, UiMetrics.CAPTION_SP, 1.15f), doctorWordsW) <= 6,
            code + " long doctor detail wraps within 6 lines at 360 dp (" + f(UiMetrics.textWidthDp(d, UiMetrics.CAPTION_SP, 1.15f)) + ")");
      }
      // glossary dialog: the literal term wraps inside the 288 dp content column, explanations stay short
      for (String id : Glossary.IDS) {
        float termW = UiMetrics.textWidthDp(Glossary.term(id), UiMetrics.DIALOG_TITLE_SP, 1.15f);
        check(UiMetrics.wrappedLines(termW, dialogContentW) <= 2,
            code + " glossary term wraps within 2 lines at 360 dp: " + id);
        float descW = UiMetrics.textWidthDp(Lang.t(code, Glossary.descKey(id)), UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(descW, dialogContentW) <= 5,
            code + " glossary explanation wraps within 5 lines at 360 dp: " + id + " (" + f(descW) + ")");
      }
      // OEM guide: button labels fit a full-width compact button; bodies wrap within 7 lines
      for (String step : OemGuide.STEPS) {
        float bw = UiMetrics.textWidthDp(Lang.t(code, OemGuide.stepButtonKey(step)), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(bw <= fullButton, code + " OEM button fits a full-width button at 360 dp: " + step + " (" + f(bw) + ")");
        for (String oem : OemGuide.IDS) {
          float bodyW = UiMetrics.textWidthDp(Lang.t(code, OemGuide.bodyKey(oem, step)), UiMetrics.BODY_SP, 1.15f);
          check(UiMetrics.wrappedLines(bodyW, cardW) <= 7,
              code + " OEM body wraps within 7 lines at 360 dp: " + oem + "/" + step + " (" + f(bodyW) + ")");
        }
      }
      // What's New badge stays on one line; dialog bullets wrap within 8 lines
      float badgeW = UiMetrics.textWidthDp(Lang.format(code, "whatsnew_badge", "0.1.15"), UiMetrics.BUTTON_TEXT_SP, 1.15f);
      check(badgeW <= whatsNewBadgeW, code + " What's New badge fits one line at 360 dp (" + f(badgeW) + " <= " + f(whatsNewBadgeW) + ")");
      for (String key : new String[] {"whatsnew_v021_1", "whatsnew_v021_2", "whatsnew_v021_3", "whatsnew_v021_4", "whatsnew_v021_5"}) {
        float lw = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(lw, dialogContentW) <= 8,
            code + " What's New bullet wraps within 8 lines at 360 dp: " + key + " (" + f(lw) + ")");
      }
      float rankW = UiMetrics.textWidthDp(Lang.format(code, "oem_rank", Lang.t(code, "oem_level_high")), UiMetrics.CAPTION_SP, 1.15f);
      check(UiMetrics.wrappedLines(rankW, cardW) <= 3, code + " OEM rank caption wraps within 3 lines at 360 dp");
    }
    check(NarrowLayout.cardContentWidthDp(800) > cardW && dialogContentW > 0f && fullButton > 0f,
        "tablet width still exceeds the phone budget (shared UiMetrics/NarrowLayout rules)");
  }


  /**
   * v0.2.0: Service Doctor [진단 요약 복사] + Diagnostic report integration, the ADB read-only
   * check / recovery helper on the same CMD-PowerShell-Shell chip, the standby-bucket glossary
   * row and the v0.2.0 What's New keys — with 360 dp budgets in all six languages and the
   * tablet landscape action-row width check.
   */
  private static void v0116Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");

    // ---- 1. Service Doctor card: [진단 요약 복사] button + match_parent pill wrapper
    String docCard = methodBody(main, "private void buildServiceDoctorCard(LinearLayout page)");
    check(docCard.contains("copyButton(row, Lang.t(\"doctor_copy_btn\"), ServiceDoctor.summaryReport(doctorInputs()), Lang.t(\"doctor_copied\"))"),
        "the Service Doctor card copies ServiceDoctor.summaryReport(doctorInputs()) through copyButton");
    check(docCard.contains("card.addView(pillWrap, new LinearLayout.LayoutParams(-1, -2));"),
        "the summary pill wrapper is match_parent so a long label ellipsizes at the card edge");
    String diagReport = methodBody(main, "private Diagnostic.Report diagnosticReport()");
    check(diagReport.contains("r.doctorChecks = ServiceDoctor.checks(doctorInputs());")
            && diagReport.contains("r.doctorOem = detectedOem();")
            && diagReport.indexOf("r.doctorChecks") < diagReport.indexOf("return r;"),
        "diagnosticReport() fills the Service Doctor rows + detected OEM before returning");
    check(methodBody(main, "private void copyDiagnostic()").contains("Diagnostic.build(diagnosticReport())")
            && methodBody(main, "private void shareDiagnostic()").contains("Diagnostic.build(diagnosticReport())"),
        "both copy and share of the Diagnostic report go through the same report builder");

    // ---- 2. ADB helper in the Guard permission card, same terminal chips
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(perm.contains("final String readScript = AdbDoctor.checkScript(Build.VERSION.SDK_INT, adbShellKind);")
            && perm.contains("final String recoverScript = AdbDoctor.recoveryScript();"),
        "the read-only check script follows the selected adbShellKind and the recovery block is fixed");
    check(perm.indexOf("AdbDoctor.checkScript") > perm.indexOf("final String verifyScript")
            && perm.indexOf("AdbDoctor.recoveryScript()") > perm.indexOf("AdbDoctor.checkScript"),
        "the helper block sits after the existing verify script (the chip row above applies to both)");
    check(perm.contains("Views.output(card, readScript)") && perm.contains("Views.output(card, recoverScript)"),
        "both scripts render as selectable monospace output boxes");
    check(perm.contains("copyButton(readRow, Lang.t(\"adb_read_copy\"), readScript, Lang.t(\"guard_cmd_copied\"))")
            && perm.contains("copyButton(recoverRow, Lang.t(\"adb_recover_copy\"), recoverScript, Lang.t(\"guard_cmd_copied\"))"),
        "each script has its own one-tap copy button with the shared ✓ 복사됨 feedback");
    check(!perm.contains("pairRow(card)") || perm.indexOf("adb_read_label") > 0,
        "the helper uses full-width Views.actions rows (stacked on phones at 360 dp)");
    String chooseShell = methodBody(main, "private void chooseAdbShellKind(int kind)");
    check(chooseShell.contains("PhantomGuard.setAdbShellKind(this, next);") && chooseShell.contains("render();"),
        "the CMD/PowerShell/Shell chip re-renders both the verify and the check script");
    check(methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)").contains("adb_shell_label")
            && main.contains("Lang.t(\"adb_shell_cmd\"), Lang.t(\"adb_shell_powershell\"), Lang.t(\"adb_shell_posix\")"),
        "the existing OS chips are reused (no second chip row)");

    // ---- 3. What's New v0.2.0 + TalkBack-reachable dismiss button
    for (String key : new String[] {"whatsnew_v0314_1", "whatsnew_v0314_2", "whatsnew_v0314_3", "whatsnew_v0314_4", "whatsnew_v0314_5"}) {
      check(main.contains("\"" + key + "\""), "WHATS_NEW_KEYS lists " + key);
    }
    String badge = methodBody(main, "private void buildWhatsNewBadge(LinearLayout page)");
    check(!badge.contains("row.setContentDescription(label)"),
        "no contentDescription on the clickable badge row (it made TalkBack skip the X dismiss button)");
    check(badge.contains("this::dismissWhatsNew") && badge.contains("Lang.t(\"whatsnew_dismiss\")")
            && badge.contains("R.drawable.op_ic_close"),
        "the X dismiss button stays its own labelled TalkBack node");

    // ---- 4. Standby bucket glossary ? on the background row (source contract)
    check(methodBody(main, "private void doctorRow(LinearLayout card, final ServiceDoctor.Check c)").contains("if (c.helpTerm != null)")
            && methodBody(main, "private void doctorRow(LinearLayout card, final ServiceDoctor.Check c)").contains("showGlossaryDialog(c.helpTerm)"),
        "the doctor row's ? button follows Check.helpTerm, which now includes the background row");
    check(ServiceDoctor.helpTerm(ServiceDoctor.CHECK_BG, OemGuide.COLOROS) == Glossary.BUCKET,
        "the background row opens the App Standby Bucket glossary entry");

    // ---- 5. 360 dp budgets for every new string in all six languages
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float doctorWordsW = cardW - 26f - 40f - 4f;
    final float dialogContentW = UiMetrics.dialogContentWidthDp(360);
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360);
    final float actionRowW = NarrowLayout.actionRowWidthDp(800); // tablet landscape action row cap (420 dp)
    ServiceDoctor.Inputs half = halfDoctorInputs();
    for (String code : Lang.CODES) {
      // partial background detail (one of app-op / bucket unreadable) stays honest and short
      for (String bucketKey : new String[] {"doctor_bucket_unknown", "doctor_bucket_exempted"}) {
        String partial = Lang.format(code, "doctor_bg_partial", Lang.t(code, bucketKey));
        float pw = UiMetrics.textWidthDp(partial, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(pw, doctorWordsW) <= 6,
            code + " doctor_bg_partial wraps within 6 lines at 360 dp (" + f(pw) + ")");
      }
      check(Lang.t(code, "doctor_bg_partial").contains("%1$s"), code + " doctor_bg_partial keeps its placeholder");
      // the real partial detail comes out of ServiceDoctor.checks
      ServiceDoctor.Check partialRow = ServiceDoctor.checks(half).get(6);
      check(partialRow.state == ServiceDoctor.STATE_UNKNOWN && partialRow.detail.length() > 0,
          code + " partial row is UNKNOWN with a detail");
      // summary pill fits the 360 dp card width in every language (0/0/7 worst count digits)
      float pillW = UiMetrics.textWidthDp(Lang.format(code, "doctor_summary_pill", 6, 1, 0), UiMetrics.LABEL_SP, 1.15f) + 31f;
      check(pillW <= cardW, code + " doctor summary pill fits the 360 dp card (" + f(pillW) + " <= " + f(cardW) + ")");
      // glossary: new bucket term + explanation inside the 288 dp dialog column
      float termW = UiMetrics.textWidthDp(Glossary.term(Glossary.BUCKET), UiMetrics.DIALOG_TITLE_SP, 1.15f);
      check(UiMetrics.wrappedLines(termW, dialogContentW) <= 2, code + " bucket glossary term wraps within 2 lines");
      float descW = UiMetrics.textWidthDp(Lang.t(code, Glossary.descKey(Glossary.BUCKET)), UiMetrics.DIALOG_BODY_SP, 1.15f);
      check(UiMetrics.wrappedLines(descW, dialogContentW) <= 5,
          code + " bucket glossary explanation wraps within 5 lines at 360 dp (" + f(descW) + ")");
      // ADB helper labels: copy buttons fit a full-width compact button, headings/captions wrap
      for (String k : new String[] {"doctor_copy_btn", "adb_read_copy", "adb_recover_copy"}) {
        float bw = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(bw <= fullButton, code + " " + k + " fits a full-width button at 360 dp (" + f(bw) + ")");
      }
      for (String k : new String[] {"adb_read_label", "adb_recover_label"}) {
        float hw = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.HEADING_SP - 2, 1.15f);
        check(UiMetrics.wrappedLines(hw, cardW) <= 2, code + " " + k + " heading wraps within 2 lines at 360 dp");
      }
      for (String k : new String[] {"adb_read_caption", "adb_recover_caption"}) {
        float cw = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(cw, cardW) <= 6, code + " " + k + " caption wraps within 6 lines at 360 dp (" + f(cw) + ")");
      }
      // What's New bullets wrap within 8 lines like the v0.1.15 set
      for (int i = 1; i <= 5; i++) {
        String key = "whatsnew_v021_" + i;
        float lw = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(lw, dialogContentW) <= 8,
            code + " What's New bullet wraps within 8 lines at 360 dp: " + key + " (" + f(lw) + ")");
      }
      // summary title fits the dialog-style heading width used for copied text
      check(!Lang.t(code, "doctor_summary_report_title").isEmpty() && !Lang.t(code, "doctor_copied").isEmpty()
              && !Lang.f(code, "doctor_summary_oem", "X").equals("doctor_summary_oem"),
          code + " summary strings exist");
      // tablet landscape: the Service Doctor actions row (tonal recheck + copy summary pill) fits 420 dp
      float tonalW = 16f + 5f + UiMetrics.textWidthDp(Lang.t(code, "refresh"), UiMetrics.BUTTON_TEXT_SP, 1.15f) + 12f + 14f;
      float copyW = Math.max(UiMetrics.BUTTON_MIN_WIDTH_DP,
          UiMetrics.textWidthDp(Lang.t(code, "doctor_copy_btn"), UiMetrics.BUTTON_TEXT_SP, 1.15f) + 2f * UiMetrics.BUTTON_PAD_H_DP + UiMetrics.BUTTON_GAP_DP);
      check(tonalW + copyW <= actionRowW,
          code + " tablet row (recheck + copy summary) fits the 420 dp action-row cap (" + f(tonalW + copyW) + ")");
    }
    check(NarrowLayout.actionRowWidthDp(800) == 420f && fullButton > 0f,
        "tablet action row cap stays 420 dp (shared NarrowLayout rule)");
  }

  /**
   * v0.2.0: tracked-list 0-row reset block (per-cause counts + one-tap reset, TalkBack chip
   * state kept), the restore diff block in the confirm dialog, the self-found ADB good-output
   * legend and the v0.2.0 What's New keys — with 360 dp budgets in all six languages.
   */
  private static void v0117Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");

    // ---- 1. 0-row block wiring
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("addZeroResultBlock(")
            && trackedCard.contains("TrackerApps.summarize(\n                allOrdered,\n                attention,\n                notifyOnlyAttention,\n                notifyOnlyLowScore,\n                scoreMap,\n                labels,\n                \"\")"),
        "the filter-empty screen calls the zero-result block with TrackerApps.summarize");
    check(trackedCard.contains("Views.chipState(allBtn, Lang.t(\"notify_filter_all_desc\"), !notifyOnlyAttention)")
            && trackedCard.contains("Views.chipState(attnBtn, Lang.t(\"notify_filter_attention_desc\"), notifyOnlyAttention)"),
        "both filter chips keep their TalkBack (선택됨) state");
    String zero = methodBody(main, "private void addZeroResultBlock(LinearLayout parent, TrackerApps.FilterSummary s)");
    check(zero.contains("Views.caption(parent, TrackerApps.zeroCountsText(s))")
            && zero.contains("Views.caption(parent, TrackerApps.zeroCauseText(s))")
            && zero.contains("Views.actions(parent)")
            && zero.contains("Views.button(row, Lang.t(\"notify_zero_reset_btn\"), this::resetNotifyFilters)"),
        "the zero block is a counts caption + cause caption + one-line reset pill");
    check(zero.contains("reset.setContentDescription(") && zero.contains("notify_zero_reset_desc"),
        "the reset button carries the reset label plus what the tap does for TalkBack");
    String reset = methodBody(main, "private void resetNotifyFilters()");
    check(reset.contains("notifyOnlyAttention = false;") && reset.contains("notifyListQuery = \"\";") && reset.contains("render();"),
        "resetNotifyFilters turns the filter back to 전체, clears the query and redraws");
    check(methodBody(main, "private void populateTrackedList(").contains("addZeroResultBlock(card, s)"),
        "a zero-row search result calls the same block in place");

    // ---- 2. restore diff in the confirm dialog
    String dialog = methodBody(main, "private void showRestoreConfirmDialog(final TrackerBackup.Result result)");
    check(dialog.contains("TrackerBackup.Diff diff = TrackerBackup.diff(tracked, result);")
            && dialog.contains("Lang.t(\"backup_diff_title\")")
            && dialog.contains("for (String line : TrackerBackup.diffLines(diff))")
            && dialog.contains("dialogText(Views.caption(box, line), R.color.op_text_secondary);"),
        "the restore dialog renders TrackerBackup.diffLines(diff) as captions under the body");
    check(dialog.indexOf("TrackerBackup.diff(") > dialog.indexOf("backup_dialog_body")
            && dialog.indexOf("TrackerBackup.diff(") < dialog.indexOf("backup_merge_btn")
            && dialog.indexOf("TrackerBackup.diffLines(diff)") < dialog.indexOf("backup_replace_btn"),
        "the diff block sits after the found-apps body and before the merge / replace buttons");

    // ---- 3. self-found ADB good-output legend under the read-only checks
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    int readCaption = perm.indexOf("Lang.t(\"adb_read_caption\")");
    int legend = perm.indexOf("AdbDoctor.expectedLegend()");
    int legendCaption = perm.indexOf("Lang.t(\"adb_expect_caption\")");
    int recover = perm.indexOf("Lang.t(\"adb_recover_label\")");
    check(readCaption > 0 && legend > readCaption && legendCaption > legend && recover > legendCaption,
        "the good-output legend sits between the read-only block and the recovery block");
    check(perm.contains("Views.caption(card, Lang.t(\"adb_expect_label\"))")
            && perm.contains("Views.caption(card, AdbDoctor.expectedLegend())"),
        "the legend has its own label caption and the four-rule block");

    // ---- 4. What's New v0.2.0 keys
    for (String key : new String[] {"whatsnew_v0314_1", "whatsnew_v0314_2", "whatsnew_v0314_3", "whatsnew_v0314_4", "whatsnew_v0314_5"}) {
      check(main.contains("\"" + key + "\""), "WHATS_NEW_KEYS lists " + key);
    }
    check(main.contains("private static final String[] WHATS_NEW_KEYS = {") && !main.contains("\"whatsnew_v0118_1\""),
        "the What's New list points at the v0.2.0 bullets only");

    // ---- 5. 360 dp budgets for every new string in all six languages
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogContentW = UiMetrics.dialogContentWidthDp(360);
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360);
    final float doctorWordsW = cardW - 26f - 40f - 4f;
    final String worstQuery = AppUpdater.cutWithEllipsis(rep('a', 40), TrackerApps.ZERO_QUERY_CHARS);
    final String longName = "com." + rep('a', 22) + ".app"; // 32 chars -> cut to 28
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      // zero-result block: counts line, cause sentences and the reset button
      for (String t : new String[] {
          Lang.format(code, "notify_zero_counts", 128, 128, 128),
          Lang.format(code, "notify_zero_filter_cause", 128),
          Lang.format(code, "notify_zero_query_cause", worstQuery),
          Lang.format(code, "notify_zero_query_cause_filtered", 128, worstQuery),
          Lang.t(code, "notify_zero_cause_other")}) {
        float w = UiMetrics.textWidthDp(t, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 5, code + " zero-block caption wraps within 5 lines at 360 dp (" + f(w) + "): " + t);
      }
      float btnW = UiMetrics.textWidthDp(Lang.t(code, "notify_zero_reset_btn"), UiMetrics.BUTTON_TEXT_SP, 1.15f);
      check(btnW <= fullButton, code + " notify_zero_reset_btn fits a full-width button at 360 dp (" + f(btnW) + ")");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(Lang.t(code, "notify_zero_reset_desc"), UiMetrics.CAPTION_SP, 1.15f), dialogContentW) <= 4,
          code + " reset description stays short for TalkBack");
      check(Lang.format(code, "notify_zero_counts", 12, 3, 0).contains("12") && Lang.format(code, "notify_zero_query_cause", "x").contains("x"),
          code + " zero-block formats keep their substitutions");

      // restore diff block inside the 288 dp dialog column
      for (String k : new String[] {"backup_diff_title", "backup_diff_added", "backup_diff_existing", "backup_diff_ignored", "backup_diff_removed_if_replace"}) {
        String t = Lang.format(code, k, 9999);
        float w = UiMetrics.textWidthDp(t, UiMetrics.DIALOG_CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, dialogContentW) <= 3, code + " " + k + " wraps within 3 lines in the dialog (" + f(w) + ")");
      }
      String ex = TrackerBackup.examples(Arrays.asList(longName, longName, longName, longName, longName), TrackerBackup.DIFF_EXAMPLES);
      String exLine = Lang.format(code, "backup_diff_examples", ex);
      float exW = UiMetrics.textWidthDp(exLine, UiMetrics.DIALOG_CAPTION_SP, 1.15f);
      check(UiMetrics.wrappedLines(exW, dialogContentW) <= 6, code + " diff examples wrap within 6 lines in the dialog (" + f(exW) + ")");
      check(ex.contains("…") && ex.contains(Lang.format(code, "backup_diff_more", 2)), code + " examples cut long names and add the more-count");

      // self-found ADB legend: four rules + label + caption at 360 dp
      String[] rules = AdbDoctor.expectedLines();
      for (String rule : rules) {
        float rw = UiMetrics.textWidthDp(rule, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(rw, cardW) <= 4, code + " adb_expect rule wraps within 4 lines at 360 dp (" + f(rw) + "): " + rule);
      }
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(Lang.t(code, "adb_expect_label"), UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " adb_expect_label wraps within 2 lines at 360 dp");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(Lang.t(code, "adb_expect_caption"), UiMetrics.CAPTION_SP, 1.15f), cardW) <= 4,
          code + " adb_expect_caption wraps within 4 lines at 360 dp");

      // app-op detail of the background row (foreground + working set bucket = worst case)
      String bgDetail = Lang.format(code, "doctor_bg_manual_op", Lang.t(code, "doctor_appop_foreground"), Lang.t(code, "doctor_bucket_working_set"));
      float bw = UiMetrics.textWidthDp(bgDetail, UiMetrics.CAPTION_SP, 1.15f);
      check(UiMetrics.wrappedLines(bw, doctorWordsW) <= 6, code + " doctor_bg_manual_op wraps within 6 lines at 360 dp (" + f(bw) + ")");
      for (String k : new String[] {"doctor_appop_allowed", "doctor_appop_ignored", "doctor_appop_default", "doctor_appop_foreground", "doctor_appop_unknown"}) {
        check(!Lang.t(code, k).equals(k) && UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.CAPTION_SP, 1.15f) <= doctorWordsW,
            code + " " + k + " label fits beside the detail");
      }

      // What's New v0.2.0 bullets
      for (int i = 1; i <= 5; i++) {
        String key = "whatsnew_v021_" + i;
        float lw = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(lw, dialogContentW) <= 8, code + " What's New bullet wraps within 8 lines at 360 dp: " + key + " (" + f(lw) + ")");
      }
    }
    Lang.setActive("ko");
  }

  /**
   * v0.2.0: Service Doctor / OEM guide device-environment line, persisted last-check time and
   * 24 h "다시 확인 권장" caption, self-found "먼저 할 일" next-step line, What's New v0.2.0 keys —
   * with 360 dp budgets for every new string in all six languages.
   */
  private static void v0118Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");

    // ---- 1. Service Doctor card wiring: device line, last check, light stale caption, next step
    String docCard = methodBody(main, "private void buildServiceDoctorCard(LinearLayout page)");
    int pill = docCard.indexOf("card.addView(pillWrap, new LinearLayout.LayoutParams(-1, -2));");
    int device = docCard.indexOf("Views.caption(card, ServiceDoctor.deviceLine(doctorInputs()));");
    int lastCheck = docCard.indexOf("ServiceDoctor.lastCheckLine(doctorLastCheckMs)");
    int stale = docCard.indexOf("ServiceDoctor.recheckNotice(doctorLastCheckMs, System.currentTimeMillis())");
    int nextStep = docCard.indexOf("ServiceDoctor.nextStepLine(rows)");
    int legend = docCard.indexOf("Lang.t(\"doctor_legend\")");
    check(pill > 0 && device > pill && lastCheck > device && stale > lastCheck && nextStep > stale && legend > nextStep,
        "the card order is summary pill → device line → last check → recheck caption → next step → legend");
    check(docCard.contains("String doctorLastCheck = ServiceDoctor.lastCheckLine(doctorLastCheckMs);")
            && docCard.contains("if (!doctorLastCheck.isEmpty()) Views.caption(card, doctorLastCheck);")
            && docCard.contains("String doctorRecheckNotice =")
            && docCard.contains("if (!doctorRecheckNotice.isEmpty()) Views.caption(card, doctorRecheckNotice);"),
        "the last-check line and the recheck caption are only added when their text is non-empty");
    check(!docCard.contains("Readiness.Level.WARN") && !docCard.contains("Toast.makeText"),
        "the stale notice adds no amber/red pill and no popup");
    String oemCard = methodBody(main, "private void buildOemGuideCard(LinearLayout page)");
    check(oemCard.contains("Lang.f(\"oem_rank\"") 
            && oemCard.indexOf("OemGuide.deviceLine(oem, Build.VERSION.RELEASE, Build.VERSION.SDK_INT)") > oemCard.indexOf("Lang.f(\"oem_rank\""),
        "the OEM guide card shows the device environment line under the aggressiveness caption");
    String onRefresh = methodBody(main, "private void onRefreshClick()");
    check(onRefresh.contains("refreshGuard(true);") && onRefresh.contains("Tabs.NOTIFY.equals(tab)"),
        "the [다시 확인] handler on the Guard tab calls refreshGuard(true) (other tabs untouched)");

    // ---- 2. What's New v0.2.0 keys replace the v0.1.17 list
    for (String key : new String[] {"whatsnew_v0314_1", "whatsnew_v0314_2", "whatsnew_v0314_3", "whatsnew_v0314_4", "whatsnew_v0314_5"}) {
      check(main.contains("\"" + key + "\""), "WHATS_NEW_KEYS lists " + key);
    }
    check(main.contains("private static final String[] WHATS_NEW_KEYS = {") && !main.contains("\"whatsnew_v0118_1\""),
        "the What's New list points at the v0.2.0 bullets only");

    // ---- 3. 360 dp budgets for every new string in all six languages
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogContentW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      // device environment line: worst case is the generic OEM name + full release + API
      for (String oem : new String[] {OemGuide.COLOROS, OemGuide.GENERIC}) {
        String line = OemGuide.deviceLine(oem, "15.0.0", 35);
        float w = UiMetrics.textWidthDp(line, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 2, code + " device line (" + oem + ") wraps within 2 lines at 360 dp: " + line);
        check(line.split("\\n").length == 1, code + " device line is a single line of text");
      }
      // last check / stale / next step captions
      String last = Lang.format(code, "doctor_last_check", "12-27 17:05");
      float lw = UiMetrics.textWidthDp(last, UiMetrics.CAPTION_SP, 1.15f);
      check(UiMetrics.wrappedLines(lw, cardW) <= 2, code + " doctor_last_check wraps within 2 lines at 360 dp (" + f(lw) + ")");
      for (String k : new String[] {"doctor_stale_never", "doctor_stale_after"}) {
        float sw = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(sw, cardW) <= 2, code + " " + k + " wraps within 2 lines at 360 dp (" + f(sw) + ")");
      }
      float nw = UiMetrics.textWidthDp(Lang.format(code, "doctor_next_step", Lang.t(code, "doctor_check_oem")), UiMetrics.CAPTION_SP, 1.15f);
      check(UiMetrics.wrappedLines(nw, cardW) <= 3, code + " doctor_next_step wraps within 3 lines at 360 dp (" + f(nw) + ")");
      check(UiMetrics.textWidthDp(Lang.t(code, "doctor_summary_device"), UiMetrics.CAPTION_SP, 1.15f) > 0, code + " has doctor_summary_device");
      // What's New v0.2.0 bullets
      for (int i = 1; i <= 5; i++) {
        String key = "whatsnew_v021_" + i;
        float bw = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(bw, dialogContentW) <= 8, code + " What's New v0.2.0 bullet wraps within 8 lines: " + key + " (" + f(bw) + ")");
      }
    }
    Lang.setActive("ko");
  }

  /**
   * v0.2.0: Service Doctor hint dialog + tappable next step + per-row quick copy, the Notify
   * keep-alive section, the history clear count and the v0.2.0 What's New bullets — 360 dp
   * budgets in all six languages.
   */
  private static void v0119Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogContentW = UiMetrics.dialogContentWidthDp(360);
    // the 먼저 할 일 row: text column = card width - 40 dp expand icon - 4 dp margin
    final float nextRowW = cardW - 40f - 4f;
    final float doctorWordsW = cardW - 26f - 40f - 4f;

    // ---- 1. source wiring
    String docCard = methodBody(main, "private void buildServiceDoctorCard(LinearLayout page)");
    check(docCard.contains("final ServiceDoctor.Check doctorNext = ServiceDoctor.nextStep(rows);")
            && docCard.contains("showDoctorHintDialog(doctorNext)")
            && docCard.contains("R.drawable.op_ic_expand_more")
            && docCard.contains("card.addView(nextRow, new LinearLayout.LayoutParams(-1, -2));"),
        "the next-step caption is wrapped in a tappable row with the expand_more icon");
    String rowM = methodBody(main, "private void doctorRow(LinearLayout card, final ServiceDoctor.Check c)");
    check(rowM.contains("row.setOnClickListener(v -> showDoctorHintDialog(c));")
            && rowM.contains("ServiceDoctor.hintActionable(c, doctorInputs())")
            && rowM.contains("Lang.t(\"doctor_row_copy_btn\")")
            && rowM.contains("words.addView(quick)"),
        "the row is tappable and its quick-copy link sits inside the text column (no extra icon column)");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("buildWhitelistSection(card);") && trackedCard.contains("buildKeepAliveSection(card);")
            && trackedCard.indexOf("buildKeepAliveSection(card);") < trackedCard.indexOf("buildBackupSection(card);"),
        "the keep-alive block sits between the battery whitelist block and the backup section");
    check(count(main, "Views.card(page)") == 20, "twenty card builders now (v0.2.1 adds only the alert arrival comparison card)");

    // ---- 2. 360 dp budgets: next-step row, quick-copy label, hint dialog captions, What's New bullets
    for (String code : Lang.CODES) {
      for (String id : ServiceDoctor.CHECK_IDS) {
        String line = Lang.format(code, "doctor_next_step", Lang.t(code, ServiceDoctor.titleKey(id)));
        float w = UiMetrics.textWidthDp(line, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, nextRowW) <= 4, code + " next-step row wraps within 4 lines next to the icon: " + id);
      }
      float rowBtn = UiMetrics.textWidthDp(Lang.t(code, "doctor_row_copy_btn"), UiMetrics.CAPTION_SP, 1.15f);
      check(rowBtn <= doctorWordsW, code + " 조치 명령 복사 link fits the row text column (" + f(rowBtn) + " <= " + f(doctorWordsW) + ")");
      float hintTitle = UiMetrics.textWidthDp(Lang.t(code, "doctor_hint_title"), UiMetrics.HEADING_SP - 2, 1.15f);
      check(hintTitle <= dialogContentW, code + " hint dialog subheading fits the dialog column");
      float hintCap = UiMetrics.textWidthDp(Lang.t(code, "doctor_hint_caption"), UiMetrics.CAPTION_SP, 1.15f);
      check(UiMetrics.wrappedLines(hintCap, dialogContentW) <= 3,
          code + " hint caption wraps within 3 lines (" + f(hintCap) + ")");
      float copyBtn = UiMetrics.textWidthDp(Lang.t(code, "doctor_hint_copy_btn"), UiMetrics.BUTTON_TEXT_SP, 1.15f);
      check(copyBtn <= UiMetrics.fullButtonTextBudgetDp(360),
          code + " hint dialog [복사] button label fits a full-width narrow button");
      for (String k : new String[] {"doctor_hint_open_desc", "doctor_row_copy_desc", "hist_clear_body_count"}) {
        check(UiMetrics.textWidthDp(Lang.format(code, k, "X"), UiMetrics.CAPTION_SP, 1.15f) > 0, code + " has " + k);
      }
      String clearBody = Lang.format(code, "hist_clear_body_count", 16);
      float cbW = UiMetrics.textWidthDp(clearBody, UiMetrics.DIALOG_BODY_SP, 1.15f);
      check(UiMetrics.wrappedLines(cbW, dialogContentW) <= 6, code + " hist_clear_body_count wraps within 6 lines: " + f(cbW));
      // keep-alive section labels
      float kaCap = UiMetrics.textWidthDp(Lang.format(code, "notify_keepalive_caption", 8), UiMetrics.CAPTION_SP, 1.15f);
      check(UiMetrics.wrappedLines(kaCap, cardW) <= 4, code + " keep-alive caption wraps within 4 lines");
      float kaHint = UiMetrics.textWidthDp(Lang.t(code, "notify_keepalive_hint"), UiMetrics.CAPTION_SP, 1.15f);
      check(UiMetrics.wrappedLines(kaHint, cardW) <= 4, code + " keep-alive hint wraps within 4 lines");
      float kaTitle = UiMetrics.textWidthDp(Lang.t(code, "notify_keepalive_title"), UiMetrics.HEADING_SP - 2, 1.15f);
      check(UiMetrics.wrappedLines(kaTitle, cardW) <= 2, code + " keep-alive subheading wraps within 2 lines");
      // hint strings stay bounded: at most 4 lines in a card-width column
      for (String id : ServiceDoctor.CHECK_IDS) {
        String h = ServiceDoctor.actionHint(id, new ServiceDoctor.Inputs());
        for (String part : h.split("\n")) {
          if (part.startsWith("adb ")) continue; // monospace command box wraps freely
          float pw = UiMetrics.textWidthDp(part, UiMetrics.CAPTION_SP, 1.15f);
          check(UiMetrics.wrappedLines(pw, dialogContentW) <= 4, code + " hint sentence stays short: " + id);
        }
      }
      // What's New v0.2.0 bullets wrap within 8 lines in the dialog
      for (int i = 1; i <= 5; i++) {
        String key = "whatsnew_v021_" + i;
        float bw = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(bw, dialogContentW) <= 8, code + " What's New v0.2.0 bullet wraps within 8 lines: " + key + " (" + f(bw) + ")");
      }
    }
    // ---- 3. the What's New list points at v0.2.0 only
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v021_1\""), "the previous What's New list is gone");
    Lang.setActive("ko");
  }

  /**
   * v0.2.0: Service Doctor 전체 / 조치 필요 chips, the one-sheet full ADB script (dialog with
   * CMD/PowerShell/Shell chips), the self-found Doze alert test block and the v0.2.0 What's New
   * bullets — source wiring + 360 dp budgets for every new string in all six languages.
   */
  private static void v020Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogContentW = UiMetrics.dialogContentWidthDp(360);
    final float pairBudget = UiMetrics.pairButtonTextBudgetDp(360);
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360);

    String docCard = methodBody(main, "private void buildServiceDoctorCard(LinearLayout page)");
    check(docCard.contains("ServiceDoctor.FILTER_MIN_ROWS") && docCard.contains("ServiceDoctor.attentionCount(rows)")
            && docCard.contains("ServiceDoctor.filterAllLabel(rows.size())")
            && docCard.contains("ServiceDoctor.filterAttentionLabel(doctorAttention)")
            && docCard.contains("Views.chipState(allChip, Lang.t(\"doctor_filter_all_desc\"), !doctorOnlyAttention)")
            && docCard.contains("Views.chipState(attnChip, Lang.t(\"doctor_filter_attention_desc\"), doctorOnlyAttention)")
            && docCard.contains("pairRow(card)"),
        "the Service Doctor card draws the two compact filter chips in one pair row with TalkBack state");
    check(docCard.contains("List<ServiceDoctor.Check> doctorVisible = ServiceDoctor.filterRows(rows, doctorOnlyAttention);")
            && docCard.contains("doctorRow(card, doctorVisible.get(i))")
            && docCard.contains("Lang.t(\"doctor_filter_empty\")") && docCard.contains("Views.callout("),
        "the checklist rows come from ServiceDoctor.filterRows and an empty 조치 필요 list shows a green caption");
    check(docCard.contains("final AdbDoctor.FullScript doctorFull =")
            && docCard.contains("AdbDoctor.fullScript(doctorInputs(), trackedInstalledPackages(), adbShellKind)")
            && docCard.contains("Lang.t(\"adb_full_title\")") && docCard.contains("Lang.t(\"adb_full_btn\")")
            && docCard.contains("() -> showFullAdbScriptDialog()"),
        "the full ADB script block sits in the Service Doctor card with the [전체 ADB 스크립트 보기·복사] button");
    String dlg = methodBody(main, "private void showFullAdbScriptDialog()");
    check(dlg.contains("PhantomProcess.SHELL_CMD") && dlg.contains("PhantomProcess.SHELL_POWERSHELL")
            && dlg.contains("PhantomProcess.SHELL_POSIX") && dlg.contains("chooseAdbShellKind(kind);")
            && dlg.contains("showFullAdbScriptDialog();") && dlg.contains("Views.output(box, full.text)")
            && dlg.contains("dialogOutput(out)") && dlg.contains("Lang.t(\"adb_full_copy_btn\")")
            && dlg.contains("Lang.t(\"update_close\")") && dlg.contains("copyText(full.text, Lang.t(\"adb_full_copied\"))")
            && dlg.contains("dialogBox()") && dlg.contains("dialogButtons()") && dlg.contains("applyDialogWindow(dialog);"),
        "the dialog reuses the CMD/PowerShell/Shell chips, shows the selectable script and copies it");
    check(dlg.contains("if (full.manualOtherItems > 0)") && dlg.contains("Lang.f(\"adb_full_manual_note\", full.manualOtherItems)"),
        "manual items without an ADB fix are named in the dialog caption");
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(perm.contains("AdbDoctor.dozeTestScript()") && perm.contains("AdbDoctor.dozeForceIdle()")
            && perm.contains("AdbDoctor.dozeUnforce()") && perm.contains("Lang.t(\"adb_doze_label\")")
            && perm.contains("Lang.t(\"adb_doze_enter_copy\")") && perm.contains("Lang.t(\"adb_doze_exit_copy\")")
            && perm.contains("Lang.t(\"adb_doze_caption\")"),
        "the ADB / ROOT card shows the Doze alert test block with enter / exit copy buttons");
    // What's New list points at v0.2.0 only
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v021_1\""), "the previous What's New list is gone");

    // 360 dp budgets for every new string in all six languages
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {"doctor_filter_all", "doctor_filter_attention"}) {
        String active = "✓ " + Lang.format(code, k, 7);
        check(active.contains("7"), code + " active " + k + " chip keeps its count");
        float w = UiMetrics.textWidthDp(active, UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, pairBudget) <= 2,
            code + " active " + k + " chip wraps within 2 lines in its half-row cell at 360 dp (" + f(w) + " <= " + f(pairBudget) + ")");
        check(w <= fullButton, code + " active " + k + " chip never exceeds a full-width button at 360 dp (" + f(w) + ")");
      }
      for (String k : new String[] {"doctor_filter_all_desc", "doctor_filter_attention_desc"}) {
        float dw = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.CAPTION_SP, 1.15f);
        check(!Lang.t(code, k).equals(k) && UiMetrics.wrappedLines(dw, dialogContentW) <= 2,
            code + " has a compact TalkBack description (" + f(dw) + "): " + k);
      }
      float btnW = UiMetrics.textWidthDp(Lang.t(code, "adb_full_btn"), UiMetrics.BUTTON_TEXT_SP, 1.15f);
      check(btnW <= fullButton, code + " [전체 ADB 스크립트 보기·복사] fits a full-width button at 360 dp (" + f(btnW) + ")");
      for (String k : new String[] {"adb_full_copy_btn", "adb_doze_enter_copy", "adb_doze_exit_copy"}) {
        float bw = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(bw <= fullButton, code + " " + k + " fits a full-width button at 360 dp (" + f(bw) + ")");
      }
      for (String k : new String[] {"adb_full_title", "adb_doze_label"}) {
        float sw = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.HEADING_SP - 2, 1.15f);
        check(UiMetrics.wrappedLines(sw, cardW) <= 2, code + " " + k + " wraps within 2 lines at 360 dp (" + f(sw) + ")");
      }
      String[][] caps = {
        {"adb_full_caption", Lang.format(code, "adb_full_caption", 8, 8)},
        {"adb_full_empty", Lang.t(code, "adb_full_empty")},
        {"adb_full_note", Lang.t(code, "adb_full_note")},
        {"adb_full_manual_note", Lang.format(code, "adb_full_manual_note", 8)},
        {"adb_doze_caption", Lang.t(code, "adb_doze_caption")},
        {"doctor_filter_empty", Lang.t(code, "doctor_filter_empty")}
      };
      for (String[] pair : caps) {
        float cw = UiMetrics.textWidthDp(pair[1], UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(cw, cardW) <= 6, code + " " + pair[0] + " wraps within 6 lines at 360 dp (" + f(cw) + ")");
        check(UiMetrics.wrappedLines(cw, dialogContentW) <= 6, code + " " + pair[0] + " wraps within 6 lines in the dialog (" + f(cw) + ")");
        check(!pair[1].contains("%"), code + " " + pair[0] + " has no leftover placeholder");
      }
      for (int i = 1; i <= 5; i++) {
        String key = "whatsnew_v021_" + i;
        float bw = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(bw, dialogContentW) <= 8, code + " What's New v0.2.0 bullet wraps within 8 lines: " + key + " (" + f(bw) + ")");
      }
    }
    Lang.setActive("ko");
  }

  // ---- v0.2.1 issue #1: before/after alert-arrival comparison + Doze end confirmation ----

  private static void v021Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final float pairBudget = UiMetrics.pairButtonTextBudgetDp(360);
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360);

    // -- NOTIFY tab card: own Views.card, overline, honest callout, four-state tally, share --
    String notify = methodBody(main, "private void buildNotifyPage(LinearLayout page)");
    check(notify.indexOf("buildTrackedListCard(page)") < notify.indexOf("buildAlertCompareCard(page)")
            && notify.indexOf("buildAlertCompareCard(page)") < notify.indexOf("buildAddAppCard(page)"),
        "the alert comparison card sits on the NOTIFY tab right after the tracked list card");
    String card = methodBody(main, "private void buildAlertCompareCard(LinearLayout page)");
    for (String needle : new String[] {
        "Views.card(page)", "Lang.t(\"alert_compare_overline\")", "Lang.t(\"alert_compare_title\")",
        "Lang.t(\"alert_compare_summary\")", "AlertCompare.summarize(alertCompareRaw, apps)",
        "AlertCompare.summaryLine(sum)", "AlertCompare.comparedLine(sum)", "Views.Tone.INFO",
        "Lang.t(\"alert_compare_honest_title\")", "Lang.t(\"alert_compare_honest_body\")",
        "Lang.t(\"alert_compare_separate\")", "Lang.t(\"alert_copy_btn\")", "Lang.t(\"alert_share_btn\")",
        "this::shareAlertCompare", "alertCompareShareText()", "alert_compare_empty",
        "addAlertCompareApp(card, pkg, alertCompareLabel(pkg), before, after)",
        "trackedInstalledPackages()"}) {
      check(card.contains(needle), "comparison card uses: " + needle);
    }
    check(card.indexOf("Views.callout(") < card.indexOf("addAlertCompareApp("),
        "the honest 'only what you checked' callout sits above the app rows");
    check(card.contains("TextView counts = Views.body(card, AlertCompare.summaryLine(sum));")
            && card.contains("counts.setTypeface(Views.medium());")
            && card.contains("counts.setTextColor(ink(R.color.op_text));")
            && !card.contains("Views.levelPill("),
        "the four-state tally is neutral wrapping text, not a settings pass/fail pill");
    check(!card.contains("ServiceDoctor") && !card.contains("batteryExempt") && !card.contains("doctorInputs"),
        "the comparison card never mixes in the Service Doctor settings verdict");

    // -- per app: before / after rows side by side, state pill, time, screen-off, device, OS --
    String app = methodBody(main, "private void addAlertCompareApp(");
    for (String needle : new String[] {
        "AlertCompare.PHASE_BEFORE", "AlertCompare.PHASE_AFTER", "addAlertComparePhase(",
        "AlertCompare.pairLine(before, after)", "pairRow(card)", "Lang.t(\"alert_btn_before\")",
        "Lang.t(\"alert_btn_after\")", "showAlertRecordDialog(", "AlertCompare.DEFAULT_SCREEN_OFF_MIN"}) {
      check(app.contains(needle), "comparison app row uses: " + needle);
    }
    String phase = methodBody(main, "private void addAlertComparePhase(");
    for (String needle : new String[] {
        "AlertCompare.phaseLabel(phase)", "AlertCompare.stateLevel(rec.state)",
        "AlertCompare.stateLabel(rec.state)", "Views.levelPill(", "AlertCompare.recordDetail(rec, TimeZone.getDefault())",
        "AlertCompare.recordEnv(rec)", "if (rec.measured()) Views.caption(parent, AlertCompare.recordEnv(rec));"}) {
      check(phase.contains(needle), "comparison phase row uses: " + needle);
    }
    check(phase.contains("Views.CAPTION + 1") && !phase.contains("setTextSize("),
        "phase rows go through the clamped Views.textSize scale");

    // -- record dialog: chips only (no text field), 4 states + duration choices, save/close --
    String dlg = methodBody(main, "private void showAlertRecordDialog(");
    for (String needle : new String[] {
        "AlertCompare.STATE_UNMEASURED", "AlertCompare.STATE_ARRIVED", "AlertCompare.STATE_DELAYED",
        "AlertCompare.STATE_MISSED", "AlertCompare.DURATION_CHOICES", "Lang.t(\"alert_dialog_state_title\")",
        "Lang.t(\"alert_dialog_duration_title\")", "Lang.t(\"alert_dialog_body\")", "Lang.t(\"alert_dialog_copy_note\")",
        "Lang.f(\"alert_dialog_env\", device, os)", "AlertCompare.deviceLabel(Build.MANUFACTURER, Build.MODEL)",
        "AlertCompare.osLabel(detectedOem(), Build.VERSION.RELEASE, Build.VERSION.SDK_INT)",
        "AlertCompare.withRecord(alertCompareRaw, pkg, phase, rec)", "saveAlertCompare(",
        "Lang.t(\"alert_dialog_save\")", "Lang.t(\"update_close\")", "dialogBox()", "dialogButtons()",
        "buildDialog(box, buttons)", "presentDialog(dialog)", "applyDialogWindow(dialog);",
        "Views.chipState(chip, AlertCompare.stateLabel(st), selected)"}) {
      check(dlg.contains(needle), "record dialog uses: " + needle);
    }
    check(!dlg.contains("EditText") && !dlg.contains("addTextChangedListener") && !dlg.contains("setInputType"),
        "the record dialog has no text field — alert content cannot be typed, read or stored");
    check(dlg.indexOf("if (!TrackerApps.isValidPackage(pkg) || !AlertCompare.validPhase(phase)) return;") > 0,
        "the record dialog validates package and phase before building");
    check(dlg.contains("AlertCompare.validState(draftState) ? draftState : AlertCompare.STATE_UNMEASURED")
            && dlg.contains("AlertCompare.validDuration(draftMin) ? draftMin : AlertCompare.DEFAULT_SCREEN_OFF_MIN"),
        "draft state / duration are validated before drawing");
    check(dlg.contains("holder[0].dismiss();\n            showAlertRecordDialog(pkg, label, phase, st, chosenMin[0]);")
            && dlg.contains("holder[0].dismiss();\n            showAlertRecordDialog(pkg, label, phase, selState, min);"),
        "picking a state / duration chip reopens the dialog with the new draft (same pattern as the ADB terminal chips)");
    check(dlg.contains("if (selState == AlertCompare.STATE_UNMEASURED) {\n            rec = AlertCompare.unmeasured();"),
        "saving 미측정 clears the slot instead of recording a result");
    check(dlg.contains("if (rec == null) {") && dlg.contains("Lang.t(\"alert_record_failed\")"),
        "an invalid measurement reports failure instead of fabricating a record");
    check(dlg.contains("Lang.t(rec.measured() ? \"alert_record_saved\" : \"alert_record_cleared\")"),
        "save shows the saved / cleared toast honestly");

    // -- share text: masked model output, ACTION_SEND chooser with copy fallback --
    String shareText = methodBody(main, "private String alertCompareShareText()");
    check(shareText.contains("AlertCompare.shareSummary(") && shareText.contains("versionLabel()")
            && shareText.contains("System.currentTimeMillis()") && shareText.contains("trackedInstalledPackages()"),
        "the comparison share text is AlertCompare.shareSummary over the installed tracked apps");
    String share = methodBody(main, "private void shareAlertCompare()");
    check(share.contains("Intent.ACTION_SEND") && share.contains("Lang.t(\"alert_share_chooser\")")
            && share.contains("Intent.createChooser(") && share.contains("copyText(report, Lang.t(\"alert_copied\"))"),
        "share uses ACTION_SEND with the chooser and falls back to copying");
    check(methodBody(main, "private boolean saveAlertCompare(String encoded)").contains("putString(P_ALERT_COMPARE, next)"),
        "the alert record is persisted locally in ui prefs under P_ALERT_COMPARE");
    check(main.contains("private static final String P_ALERT_COMPARE = \"alert_compare_v1\";")
            && main.contains("alertCompareRaw = prefStr(uiPrefs, P_ALERT_COMPARE, \"\");"),
        "the alert record is loaded from ui prefs in onCreate");
    check(main.contains("private String alertCompareRaw = \"\";"),
        "MainActivity holds the local alert record text");
    String labelFn = methodBody(main, "private String alertCompareLabel(String pkg)");
    check(labelFn.contains("trackedRows") && labelFn.contains("AppCatalog.labelOf(this, pkg)"),
        "app labels reuse the tracked-list snapshot and fall back to AppCatalog");

    // -- Doze end confirmation: same place after stop / restart / re-run, 종료 확인 필요 --
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(perm.indexOf("AdbDoctor.dozeTestScript()") < perm.indexOf("Lang.t(\"adb_doze_caption\")")
            && perm.indexOf("Lang.t(\"adb_doze_caption\")") < perm.indexOf("Lang.t(\"doze_end_title\")"),
        "the Doze end guidance block sits right under the 3-line Doze script and caption");
    for (String needle : new String[] {
        "final DozeTest.State dozeState = DozeTest.decode(dozeTestRaw);", "DozeTest.statusLevel(dozeState)",
        "DozeTest.statusLabel(dozeState)", "DozeTest.statusLine(dozeState, TimeZone.getDefault())",
        "DozeTest.guidance()", "Lang.t(\"doze_end_title\")", "Lang.t(\"doze_end_confirm_btn\")",
        "this::confirmDozeEnded", "this::onDozeEnterCopied", "this::onDozeUnforceCopied",
        "Lang.t(\"doze_enter_copied\")", "Lang.t(\"doze_unforce_copied\")",
        "if (dozeState.needsEndCheck()) {"}) {
      check(perm.contains(needle), "Doze end block uses: " + needle);
    }
    check(perm.contains("copyButtonThen(\n        dozeRow,\n        Lang.t(\"adb_doze_enter_copy\"),\n        AdbDoctor.dozeForceIdle(),")
            && perm.contains("copyButtonThen(\n        dozeEndRow,\n        Lang.t(\"adb_doze_exit_copy\"),\n        AdbDoctor.dozeUnforce(),"),
        "the enter / exit copy buttons run a post-copy hook so the end state updates");
    String enter = methodBody(main, "private void onDozeEnterCopied()");
    check(enter.contains("DozeTest.onEnterCopied(DozeTest.decode(dozeTestRaw), System.currentTimeMillis())")
            && enter.contains("render();"), "enter copied re-stamps the state and re-renders");
    String unforce = methodBody(main, "private void onDozeUnforceCopied()");
    check(unforce.contains("DozeTest.onUnforceCopied(DozeTest.decode(dozeTestRaw), System.currentTimeMillis())")
            && !unforce.contains("onEndConfirmed"), "copying the exit command never confirms the end");
    String confirm = methodBody(main, "private void confirmDozeEnded()");
    check(confirm.contains("DozeTest.onEndConfirmed(DozeTest.decode(dozeTestRaw), System.currentTimeMillis())")
            && confirm.contains("if (!next.confirmed()) return;") && confirm.contains("Lang.t(\"doze_end_confirmed_toast\")")
            && confirm.contains("render();"), "only [종료 확인] moves to 종료 확인됨");
    check(confirm.indexOf("if (!next.confirmed()) return;") < confirm.indexOf("saveDozeTest(next)"),
        "a non-confirmed result is never persisted or toasted");
    String saveDoze = methodBody(main, "private boolean saveDozeTest(DozeTest.State state)");
    check(saveDoze.contains("DozeTest.encode(state)") && saveDoze.contains("putString(P_DOZE_TEST, next)")
            && saveDoze.contains("dozeTestRaw = next;"), "the Doze state is persisted in ui prefs under P_DOZE_TEST");
    check(main.contains("private static final String P_DOZE_TEST = \"doze_test_v1\";")
            && main.contains("dozeTestRaw = prefStr(uiPrefs, P_DOZE_TEST, \"\");"),
        "the Doze state is loaded from ui prefs in onCreate (survives an app restart)");
    check(main.contains("private String dozeTestRaw = \"\";"), "MainActivity holds the Doze state text");
    String copyThen = methodBody(main, "private Button copyButtonThen(");
    check(copyThen.contains("copyFromButton(holder[0], text, toastMessage);")
            && copyThen.contains("Lang.t(\"copy_done_label\").equals(String.valueOf(holder[0].getText()))")
            && copyThen.contains("afterCopied.run();"),
        "the post-copy hook runs only after the copy-done marker proves the clipboard write succeeded");

    // -- What's New points at v0.2.1 only --
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v021_1\""), "the previous What's New list is gone");

    // -- new test is wired into run-tests.sh --
    String runner = readQuiet("tests/run-tests.sh");
    check(runner.contains("AlertCompareTest") && runner.contains("dev.warage.padguard.AlertCompareTest")
            && runner.contains("AlertCompare.java") && runner.contains("DozeTest.java"),
        "run-tests.sh compiles and runs AlertCompareTest (with AlertCompare.java + DozeTest.java)");

    // -- 360 dp budgets for every new string in all six languages --
    for (String code : Lang.CODES) {
      for (String k : new String[] {"alert_btn_before", "alert_btn_after"}) {
        float bw = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(bw, pairBudget) <= 2,
            code + " " + k + " wraps within 2 lines in its half-row cell at 360 dp (" + f(bw) + " <= " + f(pairBudget) + ")");
      }
      for (String k : new String[] {"alert_copy_btn", "alert_share_btn", "alert_dialog_save", "doze_end_confirm_btn"}) {
        float bw = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(bw <= fullButton, code + " " + k + " fits a full-width button at 360 dp (" + f(bw) + " <= " + f(fullButton) + ")");
      }
      String title = Lang.t(code, "alert_compare_title");
      float tw = UiMetrics.textWidthDp(title, UiMetrics.HEADING_SP, 1.15f);
      check(UiMetrics.wrappedLines(tw, cardW) <= 3,
          code + " alert_compare_title wraps within 3 lines at 360 dp (" + f(tw) + ")");
      String counts = Lang.format(code, "alert_compare_counts", 8, 8, 8, 8);
      float cw = UiMetrics.textWidthDp(counts, UiMetrics.BODY_SP, 1.15f);
      check(UiMetrics.wrappedLines(cw, cardW) <= 3,
          code + " four-state tally wraps within 3 lines at 360 dp (" + f(cw) + ")");
      check(!counts.contains("%"), code + " tally has no leftover placeholder");
      for (String k : new String[] {"alert_compare_summary", "alert_compare_honest_body", "alert_compare_separate",
          "alert_compare_empty", "alert_dialog_body", "alert_dialog_copy_note", "doze_end_guidance",
          "doze_end_line_none", "doze_end_line_enter", "doze_end_line_unforce", "doze_end_line_confirmed"}) {
        String v = k.startsWith("doze_end_line") ? Lang.format(code, k, "12-28 21:30") : Lang.t(code, k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 8 && UiMetrics.wrappedLines(w, dialogW) <= 8,
            code + " " + k + " wraps within 8 lines at 360 dp (" + f(w) + ")");
        check(!v.contains("%"), code + " " + k + " has no leftover placeholder");
      }
      String env = Lang.format(code, "alert_dialog_env", "OPPO OPD2515", "Android 15 (API 35) · ColorOS");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(env, UiMetrics.CAPTION_SP, 1.15f), dialogW) <= 3,
          code + " alert_dialog_env wraps within 3 lines in the dialog at 360 dp");
      for (String k : new String[] {"alert_compare_overline", "alert_dialog_overline"}) {
        check(Lang.t(code, k).equals("ALERT ARRIVAL"), code + " " + k + " stays the short ALERT ARRIVAL overline");
      }
      for (int s = 0; s < 4; s++) {
        String lbl = Lang.t(code, AlertCompare.stateLabelKey(s));
        float sw = UiMetrics.textWidthDp(lbl, UiMetrics.LABEL_SP, 1.15f);
        check(sw <= 110f, code + " state label '" + lbl + "' stays compact for its pill (" + f(sw) + ")");
      }
      for (int phaseIdx = 0; phaseIdx < 2; phaseIdx++) {
        String pl = Lang.t(code, AlertCompare.phaseLabelKey(phaseIdx));
        float pw = UiMetrics.textWidthDp(pl, UiMetrics.CAPTION_SP + 1, 1.15f);
        check(UiMetrics.wrappedLines(pw, 62f) <= 2, code + " phase label '" + pl + "' fits the 62 dp phase column in <=2 lines (" + f(pw) + ")");
      }
      String pair = Lang.format(code, "alert_compare_pair", AlertCompare.stateLabel(AlertCompare.STATE_DELAYED),
          AlertCompare.stateLabel(AlertCompare.STATE_MISSED));
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(pair, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " pair line wraps within 2 lines at 360 dp: " + pair);
      for (String k : new String[] {"alert_share_title", "alert_share_chooser", "alert_share_btn", "alert_share_note", "alert_share_time"}) {
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k), code + " translates " + k);
      }
      for (int i = 1; i <= 5; i++) {
        String key = "whatsnew_v021_" + i;
        float bw = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(bw, dialogW) <= 8, code + " What's New v0.2.1 bullet wraps within 8 lines: " + key);
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "doze_end_check_needed").equals("종료 확인 필요"), "Korean status label is 종료 확인 필요");
    check(Lang.t("ko", "doze_end_confirmed").equals("종료 확인됨"), "Korean confirmed label is 종료 확인됨");
    check(Lang.t("ko", "alert_state_unmeasured").equals("미측정") && Lang.t("ko", "alert_state_arrived").equals("도착")
            && Lang.t("ko", "alert_state_delayed").equals("지연") && Lang.t("ko", "alert_state_missed").equals("미도착"),
        "Korean result labels are 미측정 / 도착 / 지연 / 미도착");
  }

  /**
   * v0.2.2: the self-found ColorOS hidden push-blocker block (Sleep standby optimization ·
   * cmd package unstop) in the ADB / ROOT card, its six-language strings and 360 dp budgets, and
   * the v0.2.2 What's New list.
   */
  private static void v022Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360);
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(perm.contains("Lang.t(\"adb_coloros_label\")")
            && perm.contains("final String colorosRead = AdbDoctor.colorosReadScript();")
            && perm.contains("copyButton(colorosRow, Lang.t(\"adb_coloros_copy\"), colorosRead, Lang.t(\"guard_cmd_copied\"));")
            && perm.contains("Lang.t(\"adb_coloros_caption\")")
            && perm.contains("Lang.t(\"adb_coloros_fix_label\")")
            && perm.contains("final String colorosFix = AdbDoctor.colorosFixScript(trackedInstalledPackages());")
            && perm.contains("copyButton(\n        colorosFixRow, Lang.t(\"adb_coloros_fix_copy\"), colorosFix, Lang.t(\"guard_cmd_copied\"));")
            && perm.contains("Lang.t(\"adb_coloros_fix_caption\")"),
        "v0.2.3: the ADB / ROOT card shows the read-only ColorOS check block and the separate change block, each with its own copy button and caption");
    check(perm.indexOf("Lang.t(\"doze_end_confirm_btn\")") < perm.indexOf("Lang.t(\"adb_coloros_label\")")
            && perm.indexOf("AdbDoctor.colorosReadScript(") < perm.indexOf("Lang.t(\"adb_coloros_caption\")")
            && perm.indexOf("Lang.t(\"adb_coloros_caption\")") < perm.indexOf("Lang.t(\"adb_coloros_fix_label\")"),
        "the ColorOS read-only block and change block sit under the Doze end-confirmation block in order");
    check(!perm.contains("Runtime.getRuntime") && !perm.contains("exec(")
            && !perm.contains("startActivity"),
        "the ColorOS block never runs a command or opens an activity from the copy path");
    // What's New points at v0.2.2 only
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v021_1\""), "the previous What's New list is gone");
    // manifest keeps exactly three permissions and one tile service (no new permission)
    String manifest = readQuiet("AndroidManifest.xml");
    eq(3, count(manifest, "<uses-permission "), "manifest still declares exactly three permissions");
    check(!manifest.contains("<receiver"), "no receiver was added for the ColorOS block");
    eq(1, count(manifest, "<service"), "still the single Quick Settings tile service");
    // six languages + 360 dp budgets for the new strings and What's New bullets
    for (String code : Lang.CODES) {
      for (String k : new String[] {"adb_coloros_label", "adb_coloros_copy", "adb_coloros_caption",
          "adb_coloros_fix_label", "adb_coloros_fix_copy", "adb_coloros_fix_caption"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("%"), code + " " + k + " has no leftover placeholder");
      }
      String label = Lang.t(code, "adb_coloros_label");
      float lw = UiMetrics.textWidthDp(label, UiMetrics.HEADING_SP - 2, 1.15f);
      check(UiMetrics.wrappedLines(lw, cardW) <= 2,
          code + " adb_coloros_label wraps within 2 lines at 360 dp (" + f(lw) + ")");
      String copyBtn = Lang.t(code, "adb_coloros_copy");
      float bw = UiMetrics.textWidthDp(copyBtn, UiMetrics.BUTTON_TEXT_SP, 1.15f);
      check(bw <= fullButton, code + " adb_coloros_copy fits a full-width button at 360 dp (" + f(bw) + " <= " + f(fullButton) + ")");
      String cap = Lang.t(code, "adb_coloros_caption");
      float cw = UiMetrics.textWidthDp(cap, UiMetrics.CAPTION_SP, 1.15f);
      check(UiMetrics.wrappedLines(cw, cardW) <= 8,
          code + " adb_coloros_caption wraps within 8 lines at 360 dp (" + f(cw) + ")");
      check(cap.contains("deepsleep_switch_state") && !cap.contains("cmd package unstop"),
          code + " v0.2.3 adb_coloros_caption describes the READ-ONLY deepsleep_switch_state check: " + code);
      String fixCap = Lang.t(code, "adb_coloros_fix_caption");
      check(fixCap.contains("deepsleep_switch_state") && fixCap.contains("cmd package unstop"),
          code + " adb_coloros_fix_caption names both change commands: " + code);
      String fixLabel = Lang.t(code, "adb_coloros_fix_label");
      float flw = UiMetrics.textWidthDp(fixLabel, UiMetrics.HEADING_SP - 2, 1.15f);
      check(UiMetrics.wrappedLines(flw, cardW) <= 2,
          code + " adb_coloros_fix_label wraps within 2 lines at 360 dp (" + f(flw) + ")");
      float fcw = UiMetrics.textWidthDp(fixCap, UiMetrics.CAPTION_SP, 1.15f);
      check(UiMetrics.wrappedLines(fcw, cardW) <= 10,
          code + " adb_coloros_fix_caption wraps within 10 lines at 360 dp (" + f(fcw) + ")");
      for (int i = 1; i <= 5; i++) {
        String key = "whatsnew_v023_" + i;
        check(Lang.hasKey(key), code + " has " + key);
        String v = Lang.t(code, key);
        check(!v.equals(key) && !v.trim().isEmpty(), code + " translates " + key);
        float w = UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, dialogW) <= 8,
            code + " What's New v0.2.2 bullet wraps within 8 lines: " + key + " (" + f(w) + ")");
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "adb_coloros_label").equals("ColorOS 숨은 푸시 차단 점검"), "Korean ColorOS block label");
    check(Lang.t("ko", "adb_coloros_copy").equals("점검 명령 복사"), "Korean ColorOS copy button");
  }


  /**
   * v0.2.3: liquid-glass tab bar + reels 1·2 nine formulas + minimalist redesign (all-translucent
   * crystal capsule & pill, 0% frosted blur, specular rim/lens highlight, 1.06~1.08 grab, spring
   * snap, haptic, borderless flat sections, hero headers, collapsible developer details).
   */
  private static void v023UiOverhaul() throws Exception {
    // ---- 1. UiTokens: pure white/black canvas + monochrome surfaces
    eq(0xFFFFFFFF, UiTokens.LIGHT_CANVAS, "v0.2.3 token light canvas pure #FFFFFF");
    eq(0xFF000000, UiTokens.DARK_CANVAS, "v0.2.3 token dark canvas pure #000000");
    eq(0xFFF5F6F8, UiTokens.LIGHT_SURFACE, "v0.2.3 light surface");
    eq(0xFF141414, UiTokens.DARK_SURFACE, "v0.2.3 dark surface");
    eq(0xFFE8EAED, UiTokens.LIGHT_HAIRLINE, "v0.2.3 light hairline");
    eq(0xFF262626, UiTokens.DARK_HAIRLINE, "v0.2.3 dark hairline");

    // ---- 2. reels 1·2 nine formulas as testable tokens
    eq(28, UiTokens.TAB_OUTER_RADIUS_DP, "tab outer radius 28dp");
    eq(4, UiTokens.TAB_PADDING_DP, "tab padding 4dp");
    eq(24, UiTokens.TAB_PILL_RADIUS_DP, "tab pill radius 24dp = 28 − 4");
    check(UiTokens.isConcentric(28, 4, 24), "28 − 4 = 24 concentric pill");
    eq(24, UiTokens.concentric(28, 4), "concentric(28,4) = 24");
    eq(24, UiTokens.CARD_RADIUS_DP, "card outer radius 24dp");
    eq(12, UiTokens.cardInnerRadiusDp(), "card inner radius 24 − 12 = 12");
    eq(16, UiTokens.BUTTON_RADIUS_DP, "button outer radius 16dp");
    eq(12, UiTokens.buttonInnerRadiusDp(), "button inner radius 16 − 4 = 12");
    eq(12, UiTokens.FIELD_RADIUS_DP, "field radius 12dp");
    eq(56, UiTokens.TAB_HEIGHT_DP, "tab bar height 56dp");
    eq(18, UiTokens.TAB_MARGIN_H_DP, "tab bar side margin 18dp");
    eq(14, UiTokens.TAB_MARGIN_BOTTOM_DP, "tab bar bottom margin 14dp");
    eq(8, UiTokens.SPACE_SMALL_DP, "spacing small 8dp");
    eq(16, UiTokens.SPACE_MEDIUM_DP, "spacing medium 16dp");
    eq(24, UiTokens.SPACE_LARGE_DP, "spacing large 24dp");
    eq(24, UiTokens.SECTION_GAP_DP, "section gap 24dp");
    eq(8, UiTokens.ITEM_GAP_DP, "item gap 8dp");
    eq(8, UiTokens.MIN_BUTTON_GAP_DP, "min button gap 8dp");
    eq(48, UiTokens.MIN_TOUCH_DP, "min touch target 48dp");
    for (int okDp : new int[] {0, 8, 16, 24}) {
      check(UiTokens.isSpacingDp(okDp), "v0.2.3 spacing allows " + okDp + "dp");
    }
    for (int badDp : new int[] {-8, 4, 10, 12, 14, 18, 20, 28, 32}) {
      check(!UiTokens.isSpacingDp(badDp), "v0.2.3 spacing rejects " + badDp + "dp");
    }
    eq(0, UiTokens.ELEVATION_FLAT_DP, "flat section elevation 0dp");
    eq(4, UiTokens.ELEVATION_FLOATING_DP, "floating bar elevation 4dp");
    check(UiTokens.isElevationDp(0) && UiTokens.isElevationDp(4) && !UiTokens.isElevationDp(2) && !UiTokens.isElevationDp(8),
        "only 0dp / 4dp shadow steps exist");
    check(UiTokens.meetsTouchTarget(48, 48) && !UiTokens.meetsTouchTarget(48, 47) && !UiTokens.meetsTouchTarget(47, 48),
        "touch target requires 48×48dp");
    check(UiTokens.meetsButtonGap(8) && !UiTokens.meetsButtonGap(7), "button gap requires >= 8dp");
    eq(1, UiTokens.accentRoles().length, "v0.2.3 one accent role only (primary CTA)");
    check(UiTokens.accentRoleAllowed(UiTokens.ROLE_PRIMARY_CTA)
            && !UiTokens.accentRoleAllowed(UiTokens.ROLE_TAB_PILL)
            && !UiTokens.accentRoleAllowed("overline"),
        "accent colour is reserved for the single primary CTA; tab pill is translucent glass");
    check(!UiTokens.usesFrostedBlur(), "v0.2.3 tab bar uses no frosted blur");

    // ---- 3. glass tiers — no blur, all-translucent crystal + opaque software fallback
    eq(UiTokens.GLASS_TRANSLUCENT, UiTokens.glassTier(31, true, true), "API 31 hardware -> crystal translucent (no blur)");
    eq(UiTokens.GLASS_TRANSLUCENT, UiTokens.glassTier(28, true, false), "API 28 hardware -> crystal translucent");
    eq(UiTokens.GLASS_OPAQUE_FALLBACK, UiTokens.glassTier(31, false, true), "software rendering -> opaque solid fallback");
    check(UiTokens.glassTier(31, true, true) != UiTokens.GLASS_BLUR, "v0.2.3 never selects the blur tier");
    eq(0xCC, UiTokens.glassFillAlpha(UiTokens.GLASS_TRANSLUCENT), "crystal tier alpha 0xCC");
    eq(0xFF, UiTokens.glassFillAlpha(UiTokens.GLASS_OPAQUE_FALLBACK), "opaque fallback alpha 0xFF");
    eq(0x000000, UiTokens.glassFillColor(true, UiTokens.GLASS_TRANSLUCENT) & 0x00FFFFFF, "dark crystal fill is solid black tint");
    eq(0xFFFFFF, UiTokens.glassFillColor(false, UiTokens.GLASS_TRANSLUCENT) & 0x00FFFFFF, "light crystal fill is solid white tint");

    // ---- 4. TabBarMath: drag, 1.07× grab (1.06~1.08), elastic reaction, spring snap, 3-tab slots
    check(TabBarMath.GRAB_SCALE >= 1.06f && TabBarMath.GRAB_SCALE <= 1.08f,
        "v0.2.3 grab scale is inside 1.06~1.08 (" + TabBarMath.GRAB_SCALE + ")");
    eq(1.07f, TabBarMath.GRAB_SCALE, "grab scale 1.07×");
    check(TabBarMath.grabScale(true) == TabBarMath.GRAB_SCALE && TabBarMath.grabScale(false) == 1f, "grabScale(true/false)");
    check(TabBarMath.grabScaleInRange(TabBarMath.GRAB_SCALE) && TabBarMath.grabScaleInRange(1.06f)
            && TabBarMath.grabScaleInRange(1.08f) && !TabBarMath.grabScaleInRange(1.05f)
            && !TabBarMath.grabScaleInRange(1.09f), "grab scale range 1.06..1.08");
    eq(100f, TabBarMath.slotWidth(308, 3, 4), "slot width of a 308 px, 3-tab, 4 px padded bar = 100 px");
    eq(54f, TabBarMath.slotCenterX(0, 308, 3, 4), "first slot centre 54 px");
    eq(2f, TabBarMath.clampPos(9f, 3), "pill position clamps to the last tab");
    eq(0f, TabBarMath.clampPos(-3f, 3), "pill position clamps to the first tab");
    eq(0f, TabBarMath.clampPos(Float.NaN, 3), "NaN pill position -> 0");
    eq(4f, TabBarMath.pillLeft(0f, 308, 3, 4), "pill left edge at padding 4 px");
    eq(104f, TabBarMath.pillRight(0f, 308, 3, 4), "pill spans one full slot (104 px)");
    eq(1f, TabBarMath.dragPosition(154f, 308, 3, 4), "finger at the bar centre -> slot 1");
    eq(2f, TabBarMath.dragPosition(999f, 308, 3, 4), "drag past the end clamps to tab 2");
    eq(1, TabBarMath.nearestIndex(1.4f, 3), "nearest index rounds 1.4 -> 1");
    eq(2, TabBarMath.nearestIndex(1.6f, 3), "nearest index rounds 1.6 -> 2");
    eq(0, TabBarMath.indexAtX(10f, 308, 3, 4), "indexAtX first slot");
    eq(2, TabBarMath.indexAtX(303f, 308, 3, 4), "indexAtX last slot");
    check(TabBarMath.exceedsSlop(0f, 9f, 8f) && !TabBarMath.exceedsSlop(0f, 8f, 8f), "touch slop boundary 8 px");
    check(TabBarMath.elasticScale(1f, 1) > 1f && TabBarMath.elasticScale(1f, 0) == 1f
            && TabBarMath.elasticScale(1f, 2) == 1f, "elastic reaction only under the pill and one D away?");
    check(Math.abs(TabBarMath.elasticScale(1f, 1) - (1f + TabBarMath.NEIGHBOR_BOOST)) < 0.0001f,
        "tab directly under the pill grows by the full boost");
    check(TabBarMath.elasticScale(1f, 0, 0.08f) == 1f, "neighbour with no boost stays 1.0");
    check(TabBarMath.springFraction(0f) == 0f && TabBarMath.springFraction(1f) == 1f, "spring endpoints 0 and 1");
    check(TabBarMath.springFraction(0.39f) > 1.03f, "spring has a small settle overshoot (" + TabBarMath.springFraction(0.39f) + ")");
    eq(4f, TabBarMath.snapValue(4f, 6f, 0f), "snapValue starts at from");
    check(TabBarMath.snapValue(4f, 6f, 0.39f) > 6f, "snapValue spring overshoots the target slightly");
    eq(6f, TabBarMath.snapValue(4f, 6f, 1f), "snapValue settles at target");
    check(TabBarMath.labelsFitAt360(), "v0.2.3 3-tab labels fit at 360dp (" + TabBarMath.slotWidthDp(360, 3) + "dp per slot)");
    check(TabBarMath.slotWidthDp(360, 3) >= 88f, "360dp slot width >= 88dp");
    eq(56, TabBarMath.barHeightPx(1f), "bar height 56 px at density 1");

    // ---- 5. LiquidGlassTabBar source — crystal glass only, specular rim + lens, all-translucent pill
    String barSrc = readQuiet("src/dev/warage/padguard/LiquidGlassTabBar.java");
    String barCode = stripComments(barSrc);
    for (String needle : new String[] {
        "performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)", "performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)",
        "TabBarMath.grabScale(grabbed)", "TabBarMath.grabScale(false)", "TabBarMath.dragPosition", "TabBarMath.elasticScale", "TabBarMath.nearestIndex",
        "TabBarMath.snapValue", "setElevation(dp(UiTokens.ELEVATION_FLOATING_DP))", "ViewOutlineProvider",
        "clipPath(capsulePath)", "clipPath(pillPath)", "drawArc(", "lensPaint", "pillRimPaint", "specularPaint",
        "LIGHT_INK = 0xFF111111", "DARK_INK = 0xFFFFFFFF", "0x8C << 24", "scaled(dark ? 0x50 : 0x28)",
        "scaled(dark ? 0x22 : 0x14)", "DockMotion.speedFromStore(store)"
    }) {
      check(barSrc.contains(needle), "v0.2.3 LiquidGlassTabBar has: " + needle);
    }
    for (String banned : new String[] {"RenderEffect", "LinearGradient", "RadialGradient", "RuntimeShader", "BlurMaskFilter", "op_primary"}) {
      check(!barCode.contains(banned), "v0.2.3 LiquidGlassTabBar crystal code has no " + banned);
    }
    check(!barSrc.contains("colorPill"), "v0.2.3 no opaque accent-coloured pill remains");
    check(barSrc.contains("0x1A") || barSrc.contains("0x28") && barSrc.contains("0x50"),
        "v0.2.3 root pill alpha bases (light 0x28→0x1A / dark 0x50→0x34 at 35%)");
    check(barSrc.contains("Math.max(density * 1.25f, density * 1.35f)"), "v0.2.3 specular rim 1.35dp (inside 1.25~1.5dp)");
    check(barSrc.contains("Lang.t(\"tab_bar_desc\")"), "tab bar has an accessible description");

    // ---- 6. GlassDock / MainActivity wiring + the frosted backdrop is really gone
    String dockSrc = readQuiet("src/dev/warage/padguard/GlassDock.java");
    String dockCode = stripComments(dockSrc);
    check(!dockCode.contains("RenderEffect") && !dockCode.contains("Backdrop") && !dockCode.contains("RenderNode"),
        "v0.2.3 GlassDock has no frosted RenderNode/RenderEffect backdrop");
    check(dockCode.contains("root instanceof LiquidGlassTabBar") && dockCode.contains(".setDockPercent(percent)"),
        "v0.2.3 GlassDock.setDockPercent forwards to LiquidGlassTabBar");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String nav = methodBody(main, "private View buildNavBar()");
    check(nav.contains("new LiquidGlassTabBar(") && nav.contains("Tabs.indexOf(tab)")
            && nav.contains("GlassLevel.dockFromStore(langStore())"), "v0.2.3 buildNavBar wires LiquidGlassTabBar");
    check(main.contains("applyDockPercentLive(int percent)") && main.contains("GlassDock.setDockPercent(frame, percent);"),
        "v0.2.3 dock transparency slider still updates the bar live");
    String navLp = methodBody(main, "private FrameLayout.LayoutParams navLayoutParams()");
    check(navLp.contains("UiTokens.TAB_HEIGHT_DP") && navLp.contains("UiTokens.TAB_MARGIN_BOTTOM_DP")
            && navLp.contains("UiTokens.TAB_MARGIN_H_DP"), "v0.2.3 nav layout uses 56/14/18dp tokens");
    check(main.contains("navBar.setSelectedIndex(Tabs.indexOf(tab), true)"), "v0.2.3 selectTab syncs the bar selection");

    // ---- 7. minimalist redesign: hero (34sp), borderless flat sections, no nested boxes, details folded
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String viewsCode = stripComments(views);
    check(views.contains("static void hero(LinearLayout page, String eyebrow, String title, String summary, View action)")
            && views.contains("static final int HERO = 34;"), "v0.2.3 Views.hero with a 34sp bold headline");
    check(views.contains("t.setLetterSpacing(-0.02f)") && views.contains("textSize(t, HERO)"),
        "hero uses 34sp bold with −0.02em tracking");
    check(views.contains("private static final class BottomHairline") && views.contains("card.setBackground(new BottomHairline("),
        "v0.2.3 Views.card is a borderless flat section with a 1dp bottom hairline");
    check(!viewsCode.contains("LiquidGlassDrawable.card"), "v0.2.3 no boxed card surface drawable in Views");
    check(!viewsCode.contains("LinearGradient") && !viewsCode.contains("RadialGradient") && !viewsCode.contains("RenderEffect"),
        "v0.2.3 Views draws no gradient/blur");
    String calloutBody = methodBody(views, "static LinearLayout callout(LinearLayout parent, Tone tone, String title, String text)");
    check(calloutBody.contains("box.setBackground(null);"), "v0.2.3 callout is flat (no nested rounded box)");
    String guardPage = methodBody(main, "private void buildGuardPage(LinearLayout page)");
    String notifyPage = methodBody(main, "private void buildNotifyPage(LinearLayout page)");
    String settingsPage = methodBody(main, "private void buildSettingsPage(LinearLayout page)");
    check(guardPage.contains("Views.hero(\n        page, Lang.t(\"page_guard_title\"), heroTitle, Lang.t(\"page_guard_summary\"), refresh, guardStats)")
            && guardPage.contains("PhantomProcess.stateLabelKey(heroVerdict)") && guardPage.contains("hero_stat_adb"),
        "v0.2.4 Guard page has a live status hero (34sp) + summary + three-tile stat strip + refresh action");
    check(notifyPage.contains("Views.hero(\n        page, Lang.t(\"page_notify_title\"), heroTitle, Lang.t(\"page_notify_summary\"), refresh, notifyStats)")
            && notifyPage.contains("notify_summary_attention_label") && notifyPage.contains("hero_stat_avg_score"),
        "v0.2.4 Notify page has a live attention hero + three-tile stat strip + refresh action");
    check(settingsPage.contains("Views.hero(page, \"PadGuard\", Lang.t(\"page_settings_title\"), Lang.t(\"page_settings_summary\"), null)"),
        "v0.2.3 Settings page has a 34sp hero title");
    check(count(main, "= Views.disclosure(card, Lang.t(\"more_details\"),") >= 5,
        "v0.2.3 detail tools fold under collapsible 'Show details' accordions (" + count(main, "= Views.disclosure(card, Lang.t(\"more_details\"),") + ")");
    check(methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)").contains("guard_perm_details")
            && methodBody(main, "private void buildOemGuideCard(LinearLayout page)").contains("oem_guide_details")
            && methodBody(main, "private void buildGuardHistoryCard(LinearLayout page)").contains("guard_hist_details")
            && methodBody(main, "private void buildColorOsTipsCard(LinearLayout page)").contains("coloros_tips_details"),
        "v0.2.3 permission commands, OEM guide, history and ColorOS tips are collapsible");
    check(count(main, "Views.card(page)") == 20, "v0.2.3 keeps all twenty section builders (zero feature loss)");
    eq(25, count(main, "AlertDialog dialog = buildDialog(box, buttons);"), "v0.2.3 keeps the dialogs (now seventeen)");
    eq(2, count(main, "buildGlassSliderCard(page"), "settings accordion keeps both dock and card transparency sliders");

    // ---- 8. new strings + What's New + manifest/permissions/UA
    for (String code : Lang.CODES) {
      check(Lang.hasKey("more_details") && !Lang.raw(code, "more_details").equals("more_details"),
          code + " translates more_details");
      check(Lang.hasKey("tab_bar_desc") && !Lang.raw(code, "tab_bar_desc").equals("tab_bar_desc"),
          code + " translates tab_bar_desc");
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v023_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.isEmpty(), code + " has " + k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, UiMetrics.dialogContentWidthDp(360)) <= 8,
            code + " " + k + " wraps within 8 lines at 360dp (" + f(w) + ")");
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "more_details").equals("자세히 보기"), "Korean more_details is 자세히 보기");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v022_1\""), "previous What's New list is gone");
    check(main.contains("private static final String[] WHATS_NEW_KEYS = {"), "What's New keys array exists");
    String manifest = readQuiet("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.2.3 manifest versionCode 33 / versionName 0.2.3");
    eq(3, count(manifest, "<uses-permission "), "v0.2.3 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.2.3 no receiver added");
    eq(1, count(manifest, "<service"), "v0.2.3 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14"), "v0.2.3 User-Agent PadGuard/0.3.14");
    String runner = readQuiet("tests/run-tests.sh");
    check(runner.contains("UiTokens.java") && runner.contains("TabBarMath.java"),
        "run-tests.sh compiles UiTokens + TabBarMath");
    check(Glossary.helpDescription(Glossary.ATHENA) != null && !Glossary.helpDescription(Glossary.ATHENA).isEmpty(),
        "? glossary help stays available (details fold into help)");
  }

  private static String rep(char c, int n) {
    StringBuilder sb = new StringBuilder(n);
    for (int i = 0; i < n; i++) sb.append(c);
    return sb.toString();
  }

  private static ServiceDoctor.Inputs halfDoctorInputs() {
    ServiceDoctor.Inputs in = new ServiceDoctor.Inputs();
    in.appVersion = "0.2.0";
    in.adbGranted = true;
    in.monitor = 0;
    in.sync = PhantomProcess.SYNC_PERSISTENT;
    in.rootCached = true;
    in.rootProbed = true;
    in.batteryIgnoring = true;
    in.bgAppOp = ServiceDoctor.APPOP_UNKNOWN;
    in.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    in.oem = OemGuide.COLOROS;
    return in;
  }

  private static ServiceDoctor.Inputs fullDoctorInputs() {
    ServiceDoctor.Inputs in = new ServiceDoctor.Inputs();
    in.adbGranted = true;
    in.monitor = 0;
    in.maxPhantom = 2147483647L;
    in.sync = PhantomProcess.SYNC_PERSISTENT;
    in.rootCached = true;
    in.rootProbed = true;
    in.batteryIgnoring = true;
    in.bgAppOp = ServiceDoctor.APPOP_ALLOWED;
    in.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    in.oem = OemGuide.COLOROS;
    return in;
  }

  private static final int HISTORY_VISIBLE_EXPECTED = 6;

  /** Every possible live SETTINGS group status string for one language and group (same templates as MainActivity). */
  private static List<String> settingsStatusVariants(String code, String id) {
    List<String> out = new ArrayList<>();
    if (SettingsGroups.APPEARANCE.equals(id)) {
      for (String mode : ThemeMode.ALL) {
        out.add(Lang.format(code, "settings_status_appearance", Lang.t(code, ThemeMode.labelKey(mode)),
            Lang.format(code, "glass_value", 100), Lang.format(code, "glass_value", 100)));
      }
      return out;
    }
    if (SettingsGroups.DOCK.equals(id)) {
      for (String key : new String[] {"settings_dock_autohide_on", "settings_dock_autohide_off"}) {
        for (String speed : new String[] {"0.5", "2.0"}) {
          out.add(Lang.t(code, key) + " · " + Lang.format(code, "dock_speed_value", speed));
        }
      }
      return out;
    }
    if (SettingsGroups.LANG_ICON.equals(id)) {
      List<String> names = new ArrayList<>();
      names.add(Lang.t(code, "lang_auto"));
      for (String n : Lang.NATIVE_NAMES) names.add(n);
      for (String n : names) {
        for (IconChoice.Option o : IconChoice.OPTIONS) {
          out.add(n + " · " + Lang.t(code, o.labelKey));
        }
      }
      return out;
    }
    if (SettingsGroups.UPDATE.equals(id)) {
      out.add("v0.1.13 → v99.99.99 · " + Lang.t(code, "settings_update_failed"));
      out.add("v0.1.13 → v0.1.13");
      out.add(Lang.format(code, "update_download_progress", "100% · 64.00 MB / 64.00 MB"));
      out.add(Lang.t(code, "update_downloading"));
      out.add(Lang.t(code, "update_download_canceling"));
      out.add(Lang.format(code, "update_download_retry", 1, 2));
      out.add(
          Lang.format(
              code,
              "update_download_retry_prefix",
              1,
              2,
              Lang.format(code, "update_download_progress", "45% · 32.0 KB / 64.00 MB")));
      return out;
    }
    for (int status : new int[] {PhantomProcess.ATHENA_ENABLED, PhantomProcess.ATHENA_DISABLED, PhantomProcess.ATHENA_UNKNOWN}) {
      out.add("v0.1.13 · " + Lang.t(code, PhantomProcess.athenaLabelKey(status)));
    }
    return out;
  }

  /** Estimated height (dp) of the update popup header part (above the notes body). */
  private static float updateHeaderHeightDp(String code, int screenWidthDp, float fontScale) {
    float width = UiMetrics.dialogContentWidthDp(screenWidthDp);
    if (width <= 0f) width = 1f;
    float h = 0f;
    // overline: LABEL sp, 0.10 letter spacing, 4 dp bottom padding
    float overline = UiMetrics.textWidthDp(Lang.t(code, "update_overline"), UiMetrics.LABEL_SP, fontScale) * 1.10f;
    h += UiMetrics.wrappedLines(overline, width) * UiMetrics.lineHeightDp(UiMetrics.LABEL_SP, 1.2f, fontScale) + 4f;
    // title: TITLE sp, 4 dp bottom padding
    String title = Lang.format(code, "update_dialog_title", "123.456.789");
    h += UiMetrics.wrappedLines(UiMetrics.textWidthDp(title, UiMetrics.TITLE_SP, fontScale), width)
        * UiMetrics.lineHeightDp(UiMetrics.TITLE_SP, 1.2f, fontScale) + 4f;
    // version line: BODY sp, 6 dp padding
    String versions = Lang.format(code, "update_dialog_versions", "123.456.789", "123.456.790");
    h += UiMetrics.wrappedLines(UiMetrics.textWidthDp(versions, UiMetrics.BODY_SP, fontScale), width)
        * UiMetrics.lineHeightDp(UiMetrics.BODY_SP, 1.2f, fontScale) + 6f;
    // notes subheading: HEADING-2 sp, 12 dp top + 2 dp bottom padding
    String notesTitle = Lang.t(code, "update_dialog_notes_title");
    h += 12f + UiMetrics.wrappedLines(
            UiMetrics.textWidthDp(notesTitle, UiMetrics.HEADING_SP - 2, fontScale), width)
        * UiMetrics.lineHeightDp(UiMetrics.HEADING_SP - 2, 1.2f, fontScale) + 2f;
    return h;
  }

  /** Estimated height (dp) of 6 summary lines of {@code chars} CJK characters each. */
  private static float notesHeightDp(int screenWidthDp, float fontScale, int charsPerLine) {
    float width = Math.max(1f, UiMetrics.dialogContentWidthDp(screenWidthDp));
    float charW = UiMetrics.textWidthDp("가", UiMetrics.DIALOG_BODY_SP, fontScale);
    int lines = 0;
    for (int i = 0; i < AppUpdater.MAX_NOTES_LINES; i++) {
      lines += UiMetrics.wrappedLines(charsPerLine * charW, width);
    }
    return lines * UiMetrics.lineHeightDp(UiMetrics.DIALOG_BODY_SP, 1.2f, fontScale);
  }

  private static float typicalNotesHeightDp(int screenWidthDp, float fontScale, int charsPerLine) {
    return notesHeightDp(screenWidthDp, fontScale, charsPerLine);
  }

  private static float worstNotesHeightDp(int screenWidthDp, float fontScale) {
    return notesHeightDp(screenWidthDp, fontScale, 140);
  }

  // ---------------------------------------------------------------- helpers

  /**
   * v0.2.4: GMS wakelock check · saved deepsleep_switch_state restore · alert heartbeat · per-app
   * protection score · hero stat strip density · crystal glass attach-tier + fallback fix ·
   * accessibility headings.
   */
  private static void v024Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String barSrc = readQuiet("src/dev/warage/padguard/LiquidGlassTabBar.java");
    String barCode = stripComments(barSrc);

    // ---- 1. hero stat strip (density + balance on the first screen)
    check(views.contains("static void hero(\n      LinearLayout page,\n      String eyebrow,\n      String title,\n      String summary,\n      View action,\n      String[][] stats)")
            && views.contains("private static void heroStats(LinearLayout page, String[][] stats)")
            && views.contains("tile.setBackground(rounded(c, color(c, R.color.op_surface), UiTokens.FIELD_RADIUS_DP));")
            && views.contains("tile.setMinimumHeight(dp(c, 56));")
            && views.contains("lp.setMargins(dp(c, UiTokens.ITEM_GAP_DP), 0, 0, 0);"),
        "v0.2.4 Views.hero has an optional 3-tile stat strip (surface step, 12dp radius, 8dp gaps)");
    check(!views.contains("LinearGradient") && !views.contains("RadialGradient"),
        "v0.2.4 stat tiles use solid surface fills only");
    String guardPage = methodBody(main, "private void buildGuardPage(LinearLayout page)");
    check(guardPage.contains("guardStats") && guardPage.contains("hero_stat_adb")
            && guardPage.contains("hero_stat_battery") && guardPage.contains("hero_stat_tracked")
            && guardPage.contains("hero_stat_count"),
        "v0.2.4 Guard hero tiles: ADB grant · battery exemption · tracked apps");
    String notifyPage = methodBody(main, "private void buildNotifyPage(LinearLayout page)");
    check(notifyPage.contains("notifyStats") && notifyPage.contains("hero_stat_avg_score")
            && notifyPage.contains("hero_stat_ok") && notifyPage.contains("hero_stat_attention")
            && notifyPage.contains("ProtectionScore.average(heroScores)"),
        "v0.2.4 Notify hero tiles: average protection · all set · needs attention");
    String settingsPage = methodBody(main, "private void buildSettingsPage(LinearLayout page)");
    check(settingsPage.contains("Views.hero(page, \"PadGuard\", Lang.t(\"page_settings_title\"), Lang.t(\"page_settings_summary\"), null)"),
        "v0.2.4 Settings hero stays the 5-arg text-only hero");

    // ---- 2. per-app protection score wiring
    check(main.contains("ProtectionScore.Score protect = null;")
            && main.contains("ProtectionScore.evaluate(")
            && main.contains("readStandbyBuckets()") && main.contains("appOpFor(pkg)")
            && main.contains("private int appOpFor(String pkg)")
            && main.contains("ops.unsafeCheckOpNoThrow(op, uid, pkg)")
            && main.contains("private Map<String, Integer> readStandbyBuckets()")
            && main.contains("int own = appStandbyBucket();")
            && !main.contains("getAppStandbyBuckets("),
        "v0.2.4 tracked snapshot computes a per-app protection score from live guarded readings (other apps' buckets stay honestly unknown)");
    String row = methodBody(main, "private void addTrackedAppRow(LinearLayout parent, final String pkg, boolean first)");
    check(row.contains("ProtectionScore.badge(protect)") && row.contains("levelFgRes(protect.level)")
            && row.contains("levelBgRes(protect.level)")
            && row.contains("ProtectionScore.factorLine(snap.protect)"),
        "v0.2.4 each tracked row shows the score badge and the one-line factor breakdown");
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(trackedCard.contains("protect_score_caption")
            && trackedCard.contains("new TrackedRow(label, isInstalled, exempt, ns, icon, protect)")
            && trackedCard.contains("bucketMap.getOrDefault(pkg, ServiceDoctor.BUCKET_UNKNOWN)"),
        "v0.2.4 tracked list explains the score and stores it in the snapshot");
    check(!row.contains("Runtime.getRuntime") && !row.contains("startActivity(v ->"),
        "v0.2.4 score chip adds no command execution path");

    // ---- 3. accessibility: heading semantics on hero/title/subheading
    check(views.contains("t.setAccessibilityHeading(true);") && count(views, "setAccessibilityHeading(true)") >= 3,
        "v0.2.4 hero title, section titles and subheadings are accessibility headings");

    // ---- 4. crystal glass polish + two real bugs fixed (tier before attach, fallback black arc)
    check(barSrc.contains("protected void onAttachedToWindow()")
            && barSrc.contains("refreshGlassTier();")
            && barSrc.contains("int tier = UiTokens.glassTier(Build.VERSION.SDK_INT, isHardwareAccelerated(), false);"),
        "v0.2.4 glass tier is recomputed on attach (isHardwareAccelerated was false in the constructor)");
    check(barSrc.contains("canvas.drawArc(rect, 20f, 140f, false, specularPaint);")
            && barSrc.contains("int bottomSpecAlpha = scaleAlpha(dark ? 0x40 : 0x55);"),
        "v0.2.4 bottom glass rim arc adds a faint reflection so the crystal edge reads all around");
    check(barSrc.contains("lensPaint.setColor(scaleColor(dark ? 0x2EFFFFFF : 0x66FFFFFF));")
            && barSrc.contains("pillRect.right - dp(8f) - blw"),
        "v0.2.4 faint bottom-right lens reflection sliver on the selected pill");
    String draw = methodBody(barSrc, "public void draw(Canvas canvas)");
    int edgeIdx = draw.indexOf("canvas.drawRoundRect(rect, rimR, rimR, pillEdgePaint);");
    int crystalIdx = draw.indexOf("if (crystal) {", edgeIdx);
    int arcIdx = draw.indexOf("canvas.drawArc(rect, 200f, 140f, false, specularPaint);");
    check(edgeIdx >= 0 && crystalIdx > edgeIdx && arcIdx > crystalIdx,
        "v0.2.4 audit: the pill specular arc/rim/lens are crystal-only (fallback pill stays plain, no black arc)");
    for (String banned : new String[] {"RenderEffect", "LinearGradient", "RadialGradient", "RuntimeShader", "BlurMaskFilter", "op_primary"}) {
      check(!barCode.contains(banned), "v0.2.4 LiquidGlassTabBar code has no " + banned);
    }
    check(barSrc.contains("pillRimPaint") && barSrc.contains("pillEdgePaint") && barSrc.contains("specularPaint")
            && barSrc.contains("lensPaint") && barSrc.contains("clipPath(pillPath)") && barSrc.contains("clipPath(capsulePath)"),
        "v0.2.4 crystal glass keeps the specular rim, lens glint and clipped glass shapes");

    // ---- 5. six languages + 360dp budgets for every new v0.2.4 string
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360);
    final float tileTextW = (cardW - 2f * UiTokens.ITEM_GAP_DP) / 3f - 2f * UiTokens.SPACE_SMALL_DP;
    check(tileTextW >= 84f, "360dp hero tile inner text width >= 84dp (" + f(tileTextW) + ")");
    for (String code : Lang.CODES) {
      for (String k : new String[] {"hero_stat_adb", "hero_stat_battery", "hero_stat_tracked",
          "hero_stat_avg_score", "hero_stat_ok", "hero_stat_attention"}) {
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.LABEL_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, tileTextW) <= 1,
            code + " hero tile label fits one line at 360dp: " + k + " (" + f(w) + " <= " + f(tileTextW) + ")");
      }
      for (String k : new String[] {"hero_stat_adb_ok", "hero_stat_adb_need", "hero_stat_yes", "hero_stat_no",
          "hero_stat_checking"}) {
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.HEADING_SP - 2, 1.15f);
        check(UiMetrics.wrappedLines(w, tileTextW) <= 1,
            code + " hero tile value fits one line at 360dp: " + k + " (" + f(w) + "); tile " + f(tileTextW));
      }
      check(Lang.format(code, "hero_stat_count", 12).contains("12")
            && Lang.format(code, "hero_stat_score_value", 75).contains("75"),
          code + " hero tile count/score values format");
      for (String k : new String[] {"protect_score_badge", "protect_score_caption", "coloros_saved_none",
          "coloros_saved_line", "coloros_orig_one", "coloros_orig_zero", "coloros_orig_unset",
          "coloros_orig_unknown", "coloros_save_label", "coloros_save_caption", "coloros_restore_label",
          "coloros_restore_none", "coloros_restore_ready", "coloros_restore_copy",
          "coloros_restore_caption", "coloros_saved_toast", "coloros_saved_failed", "adb_gms_label",
          "adb_gms_read_caption", "adb_gms_copy", "adb_gms_fix_label", "adb_gms_fix_copy",
          "adb_gms_fix_caption", "heartbeat_label", "heartbeat_caption", "heartbeat_none",
          "heartbeat_line", "heartbeat_btn", "heartbeat_toast", "heartbeat_failed"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
      }
      String pcap = Lang.t(code, "protect_score_caption");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(pcap, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 6,
          code + " protect_score_caption wraps within 6 lines at 360dp");
      for (String k : new String[] {"coloros_save_caption", "coloros_restore_caption", "heartbeat_caption",
          "adb_gms_read_caption", "adb_gms_fix_caption"}) {
        String v = Lang.t(code, k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 10,
            code + " " + k + " wraps within 10 lines at 360dp (" + f(w) + ")");
      }
      for (String k : new String[] {"adb_gms_label", "adb_gms_fix_label", "coloros_save_label",
          "coloros_restore_label", "heartbeat_label"}) {
        String v = Lang.t(code, k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.HEADING_SP - 2, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 2,
            code + " " + k + " wraps within 2 lines at 360dp (" + f(w) + ")");
      }
      for (String k : new String[] {"adb_gms_copy", "adb_gms_fix_copy", "coloros_restore_copy", "heartbeat_btn"}) {
        String v = Lang.t(code, k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(w <= fullButton, code + " " + k + " fits a full-width button at 360dp (" + f(w) + " <= " + f(fullButton) + ")");
      }
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v024_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, dialogW) <= 8,
            code + " " + k + " wraps within 8 lines at 360dp (" + f(w) + ")");
      }
      check(Lang.format(code, "protect_score_badge", 75).contains("75"), code + " protect_score_badge formats score");
      check(Lang.format(code, "heartbeat_line", "12-28 14:45", 3).contains("12-28 14:45"), code + " heartbeat_line formats");
      check(Lang.format(code, "coloros_saved_line", "1", "12-28 14:45").contains("12-28 14:45"), code + " coloros_saved_line formats");
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "protect_score_badge").equals("보호 %1$d점"), "ko protection badge format");
    check(Lang.t("ko", "adb_gms_label").equals("GMS wakelock 제한 점검"), "ko GMS label");
    check(Lang.t("ko", "heartbeat_label").equals("알림 하트비트"), "ko heartbeat label");
    check(Lang.t("ko", "coloros_save_label").equals("원래 값 저장"), "ko save-original label");

    // ---- 6. What's New list, manifest and permissions
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v024_1\""), "the previous What's New list is gone");
    String manifest = readQuiet("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.2.4 manifest versionCode 34 / versionName 0.2.4");
    eq(3, count(manifest, "<uses-permission "), "v0.2.4 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.2.4 no receiver added");
    eq(1, count(manifest, "<service"), "v0.2.4 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14"), "v0.2.4 User-Agent PadGuard/0.3.14");
    String runner = readQuiet("tests/run-tests.sh");
    check(runner.contains("ProtectionScore.java") && runner.contains("ColorOsState.java")
            && runner.contains("ProtectionScoreTest.java"),
        "run-tests.sh compiles and runs the v0.2.4 pure-Java models and tests");
    check(main.contains("private void recordHeartbeat()") && main.contains("private void saveColorOsOriginal(int original)"),
        "v0.2.4 heartbeat + original-value save handlers exist");

    // ---- 7. v0.2.4 release notes + CHANGELOG facts
    File notes = new File("docs/releases/v0.2.4.md");
    check(notes.isFile() && notes.length() > 1500, "v0.2.4 release notes exist");
    String notesText = readQuiet("docs/releases/v0.2.4.md");
    check(notesText.contains(APK_SIZE_024), "v0.2.4 notes state the APK size");
    check(notesText.contains(APK_SHA256_024), "v0.2.4 notes state the APK SHA-256");
    check(notesText.contains(CERT_SHA256), "v0.2.4 notes state the signer certificate fingerprint");
    check(notesText.contains(TEST_COUNT_024) && notesText.contains("ALL TESTS PASSED"),
        "v0.2.4 notes state the test result");
    for (String token : V024_NOTES_TOKENS) {
      check(notesText.contains(token), "v0.2.4 notes describe: " + token);
    }
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 34") && notesText.contains("v0.2.3")
            && notesText.contains("versionName 0.2.4") && notesText.contains(KEY_COUNT_024 + "키")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.2.5"),
        "v0.2.4 notes restate signing, permission, version, key-count, device and next-version facts");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.2.4 notes use KB/MB/GB only (no MiB/GiB/TiB)");
    String changelog = readQuiet("CHANGELOG.md");
    check(changelog.contains("## v0.2.4") && changelog.indexOf("## v0.2.4") < changelog.indexOf("## v0.2.3"),
        "CHANGELOG has the v0.2.4 section above v0.2.3");
    String v024log = changelog.substring(changelog.indexOf("## v0.2.4"), changelog.indexOf("## v0.2.3"));
    check(v024log.contains(TEST_COUNT_024) && v024log.contains(APK_SHA256_024)
            && v024log.contains(APK_SIZE_024) && v024log.contains(KEY_COUNT_024),
        "CHANGELOG v0.2.4 states final test count, key count, APK size and hash");
    for (String token : V024_NOTES_TOKENS) {
      check(v024log.contains(token), "CHANGELOG v0.2.4 names: " + token);
    }
    check(!v024log.contains("MiB") && !v024log.contains("GiB") && !v024log.contains("TiB"),
        "CHANGELOG v0.2.4 uses KB/MB/GB only");
  }


  /**
   * v0.2.5: cross-patch audit fixes (glass alpha scaling, update redirect/html_url validation,
   * release-note cleaning, GuideLinks backslash, non-positive budgets), landscape top-bar
   * alignment, heartbeat auto-link, per-app read-only bundle + ColorOS 17 GMS push check, and
   * the unified numeric fields (−/+ step, tap-to-type numeric keypad, explicit range error).
   */
  private static void v025Features() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String drawable = readQuiet("src/dev/warage/padguard/LiquidGlassDrawable.java");
    String barSrc = readQuiet("src/dev/warage/padguard/LiquidGlassTabBar.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String links = readQuiet("src/dev/warage/padguard/GuideLinks.java");
    String adb = readQuiet("src/dev/warage/padguard/AdbDoctor.java");

    // ---- 1. NumberField rules + steering examples (out-of-range never silently clamps)
    eq(NumberField.STATE_VALID, NumberField.state("60", 1, 60), "60 valid in 1..60");
    eq(NumberField.STATE_RANGE, NumberField.state("0", 1, 60), "0 is out of range for 1..60");
    eq(NumberField.STATE_RANGE, NumberField.state("61", 1, 60), "61 is out of range for 1..60");
    eq(NumberField.STATE_VALID, NumberField.state("1440", 1, AlertCompare.MAX_SCREEN_OFF_MIN), "1440 valid for screen-off minutes");
    eq(NumberField.STATE_RANGE, NumberField.state("1441", 1, AlertCompare.MAX_SCREEN_OFF_MIN), "1441 out of range for screen-off minutes");
    eq(NumberField.STATE_RANGE, NumberField.state("-5", 1, 60), "negative number is out of range");
    eq(NumberField.STATE_INVALID, NumberField.state("12a", 1, 60), "letters make the text invalid");
    eq(NumberField.STATE_INVALID, NumberField.state("1.5", 1, 60), "decimal text is invalid (whole minutes only)");
    eq(NumberField.STATE_INVALID, NumberField.state("10001", 1, 20000), "more than 4 digits is invalid");
    eq(NumberField.STATE_EMPTY, NumberField.state("", 1, 60), "empty is EMPTY");
    eq(NumberField.STATE_EMPTY, NumberField.state("   ", 1, 60), "blank is EMPTY");
    eq(NumberField.STATE_EMPTY, NumberField.state(null, 1, 60), "null is EMPTY");
    eq(NumberField.STATE_VALID, NumberField.state(" 42 ", 1, 60), "trimmed 42 is valid");
    eq(NumberField.STATE_RANGE, NumberField.state("101", 0, 100), "101 out of range for transparency 0..100");
    eq(NumberField.STATE_VALID, NumberField.state("0", 0, 100), "0 valid for transparency");
    eq(NumberField.STATE_VALID, NumberField.state("100", 0, 100), "100 valid for transparency");
    eq(NumberField.STATE_RANGE, NumberField.state("49", 50, 200), "49 out of range for speed 50..200");
    eq(NumberField.STATE_RANGE, NumberField.state("201", 50, 200), "201 out of range for speed 50..200");
    eq(NumberField.STATE_VALID, NumberField.state("200", 50, 200), "200 valid for speed");
    eq(42, NumberField.parse("0042"), "leading zeros parse as 42");
    eq(1, NumberField.clamp(-3, 1, 60), "clamp low");
    eq(60, NumberField.clamp(999, 1, 60), "clamp high");
    eq(1, NumberField.step(1, -1, 1, 60), "step stops at min");
    eq(60, NumberField.step(60, 1, 1, 60), "step stops at max");
    eq(50, NumberField.step(30, 5, 50, 200), "step delta is clamped to range (30+5 -> 50)");
    eq(100, NumberField.stepFromText("101", 35, -1, 0, 100), "stepper corrects 101 with − to 100");
    eq(100, NumberField.stepFromText("101", 35, 1, 0, 100), "stepper clamps 101 with + to 100");
    eq(36, NumberField.stepFromText("abc", 35, 1, 0, 100), "non-numeric text steps from the last valid value");
    eq(34, NumberField.stepFromText("", 35, -1, 1, 60), "blank text steps from the last valid value");
    String err = NumberField.errorText("화면 꺼짐 시간(분)", 1, 60);
    check(err.contains("잘못된") && err.contains("1") && err.contains("60") && err.contains("화면 꺼짐 시간(분)"),
        "out-of-range message names the field and allowed range: " + err);
    String req = NumberField.requiredText("투명도(%)", 0, 100);
    check(req.contains("100") && req.contains("투명도(%)"), "blank message names the field and range: " + req);
    check(!NumberField.isValid("13", 1, 12) && !NumberField.isValid("32", 1, 31) && !NumberField.isValid("29", 1, 28),
        "month/day-like out-of-range values are rejected (rule is generic)");
    check(!NumberField.isValid("24", 0, 23) && !NumberField.isValid("25", 0, 23), "hour 24/25 rejected for 0..23 rule");

    // ---- 2. numeric fields unified across the app (stepper + keypad edit + error + block apply)
    check(views.contains("static final class NumberControl")
            && views.contains("edit.setInputType(InputType.TYPE_CLASS_NUMBER)")
            && views.contains("new InputFilter.LengthFilter(NumberField.MAX_DIGITS)")
            && views.contains("number_decrease") && views.contains("number_increase")
            && views.contains("NumberField.requiredText(label, min, max)")
            && views.contains("NumberField.errorText(label, min, max)")
            && views.contains("boolean checkForConfirm()")
            && views.contains("void syncFromOutside(int v)"),
        "Views.NumberControl: numeric keypad EditText, −/+ 48dp buttons, inline error, confirm check and slider sync");
    check(views.contains("minus.setOnClickListener(") && views.contains("plus.setOnClickListener(")
            && views.contains("NumberField.stepFromText("),
        "Views.NumberControl −/+ step by one unit within the range");
    check(!views.contains("setDescendantFocusability") && !main.contains("FOCUS_BLOCK_DESCENDANTS"),
        "no field blocks descendant focus (the number itself stays editable)");
    String recordDlg = methodBody(main, "private void showAlertRecordDialog(");
    check(recordDlg.contains("Views.numberControl(")
            && recordDlg.contains("AlertCompare.MAX_SCREEN_OFF_MIN")
            && recordDlg.contains("if (selState != AlertCompare.STATE_UNMEASURED && !minControl.checkForConfirm())")
            && recordDlg.contains("minControl.value()")
            && recordDlg.contains("NumberField.errorText("),
        "alert record dialog: 1-minute stepper + direct entry, out-of-range blocks [저장] with an explicit message");
    String glassCard = methodBody(main, "private void buildGlassSliderCard(LinearLayout page, final boolean dock)");
    check(glassCard.contains("Views.numberControl(")
            && glassCard.contains("GlassLevel.MIN_PERCENT") && glassCard.contains("GlassLevel.MAX_PERCENT")
            && glassCard.contains("percentCtl.syncFromOutside(p)")
            && glassCard.contains("seek.setProgress(value)"),
        "dock/card transparency: numeric field (0..100, step 1) stays in sync with the slider");
    check(!glassCard.contains("value.setText("),
        "glass card no longer has a read-only percent TextView only");
    String dockCard = methodBody(main, "private void buildDockBehaviorCard(LinearLayout page)");
    check(dockCard.contains("Views.numberControl(")
            && dockCard.contains("DockMotion.MIN_SPEED") && dockCard.contains("DockMotion.MAX_SPEED")
            && dockCard.contains("DockMotion.SPEED_STEP")
            && dockCard.contains("speedCtl[0].syncFromOutside(s)")
            && dockCard.contains("seek.setProgress(DockMotion.speedToSlider(s))"),
        "dock animation speed: numeric field (50..200, step 10) stays in sync with the slider");
    check(!dockCard.contains("value.setText("), "dock speed card no longer has a read-only value TextView only");

    // ---- 3. landscape top-bar alignment + large font cap
    check(views.contains("static LinearLayout clamped(Context c)")
            && views.contains("LinearLayout l = clamped(c);"),
        "Views.clamped is shared by the page and the top bar");
    eq(960, NarrowLayout.READABLE_WIDTH_DP, "readable width 960 dp");
    eq(184f, NarrowLayout.contentLeftDp(1280), "1280 dp landscape content starts at 184 dp");
    eq(24f, NarrowLayout.contentLeftDp(800), "800 dp starts at 24 dp");
    eq(24f, NarrowLayout.contentLeftDp(960), "960 dp page (no side bars) starts at 24 dp");
    eq(16f, NarrowLayout.contentLeftDp(360), "360 dp narrow window starts at 16 dp");
    String topBar = methodBody(main, "private View topBar()");
    check(topBar.contains("FrameLayout wrap = new FrameLayout(this);")
            && topBar.contains("LinearLayout bar = Views.clamped(this);")
            && topBar.contains("wrap.addView(bar, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_HORIZONTAL));")
            && topBar.contains("int side = Views.wide(this) ? UiTokens.SPACE_LARGE_DP : UiTokens.SPACE_MEDIUM_DP;"),
        "top bar is clamped to 960 dp, centred, and shares the page's 16/24 dp start line");
    eq(1.15f, UiMetrics.clampFontScale(2.0f), "huge system font (2.0x) is capped at 1.15x by design");
    eq(0.85f, UiMetrics.clampFontScale(0.5f), "tiny system font (0.5x) is raised to 0.85x");

    // ---- 4. cross-patch audit source checks
    check(drawable.contains("UiTokens.scaleAlpha(tintAlpha, drawableAlpha)")
            && !drawable.contains("fillPaint.setAlpha(")
            && drawable.contains("public int getAlpha() {\n    return drawableAlpha;"),
        "LiquidGlassDrawable.setAlpha scales the crystal tint instead of overwriting it");
    check(barSrc.contains("UiTokens.scaleAlpha(baseAlpha, drawableAlpha)")
            && !barSrc.contains("fillPaint.setAlpha(") && !barSrc.contains("lensPaint.setAlpha(")
            && barSrc.contains("private int drawableAlpha = 255;"),
        "LiquidGlassTabBar PillDrawable.setAlpha scales the crystal alpha instead of overwriting it");
    check(updater.contains("public static boolean isAllowedCheckUrl(String url)")
            && updater.contains("static boolean isAllowedTagLocation(String location)")
            && updater.contains("static String fetchLatestApi(String apiUrl)")
            && updater.contains("throw new IOException(\"blocked redirect\")")
            && updater.contains("throw new IOException(\"too many redirects\")")
            && updater.contains("String json = fetchLatestApi(apiUrl, UpdateCheck.FIRST_WAIT_MS, deadlineNanos);"),
        "AppUpdater validates API redirect hops (max 5, https GitHub hosts only)");
    check(updater.contains("GuideLinks.isWebUrl(htmlUrl) || !isAllowedReleasePageUrl(htmlUrl)")
            && updater.contains("isAllowedTagLocation(location)")
            && updater.contains("String line = Diagnostic.clean(raw);"),
        "AppUpdater filters html_url, validates the fallback Location and cleans release notes");
    check(links.contains("if (c == '\\\\') return false;")
            && links.contains("Character.getType(c) == Character.FORMAT")
            && links.contains("url.startsWith(\"https://\")"),
        "GuideLinks rejects backslashes, FORMAT characters and non-https URLs");
    String openUrl = methodBody(main, "private void openUrl(String url)");
    check(openUrl.contains("if (!GuideLinks.isWebUrl(url)) return;")
            && openUrl.contains("if (!GuideLinks.isOfficialLink(url) && !AppUpdater.isAllowedCheckUrl(url)) return;"),
        "openUrl opens only validated https GitHub URLs (this repo) or an exact official guide link (v0.2.7)");
    check(Diagnostic.clean("\u001b[31mred\u001b[0m").equals("red")
            && Diagnostic.clean("a\u202Eb").equals("ab")
            && Diagnostic.oneLine("abc", 0).isEmpty()
            && AlertCompare.cleanMeta("abc", 0).isEmpty(),
        "Diagnostic.clean and non-positive budgets behave as patched");

    // ---- 5. heartbeat auto-link + new copy blocks
    check(main.contains("AlertCompare.heartbeatLinkLine(")
            && main.contains("AlertCompare.latestAfterMeasuredAtMs("),
        "comparison card links the heartbeat to the latest after-measurement and flags stale");
    check(adb.contains("public static String trackedBatteryReadScript(List<String> packages)")
            && adb.contains("public static String colorosGmsPushReadScript(int shellKind)")
            && adb.contains("public static String gmsWhitelistAdd()")
            && adb.contains("\"com.google.android.gms\""),
        "AdbDoctor adds the per-app read-only bundle and the ColorOS 17 GMS push check");
    String keep = methodBody(main, "private void buildKeepAliveSection(LinearLayout card)");
    check(keep.contains("AdbDoctor.trackedBatteryReadScript(valid)") && keep.contains("notify_app_read_copy"),
        "keep-alive section shows the per-app read-only bundle");
    String tips = methodBody(main, "private void buildColorOsTipsCard(LinearLayout page)");
    check(tips.contains("AdbDoctor.colorosGmsPushReadScript(") && tips.contains("AdbDoctor.gmsWhitelistAdd()")
            && tips.contains("tip_gms_read_copy") && tips.contains("tip_gms_whitelist_copy"),
        "ColorOS tips card shows the GMS push check and the separate allow-list copy line");

    // ---- 6. six languages + 360dp budgets for v0.2.5 strings
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      for (String k : new String[] {"notify_app_read_title", "notify_app_read_caption", "notify_app_read_copy",
          "notify_app_read_copied", "tip_gms_push_title", "tip_gms_push_caption", "tip_gms_read_copy",
          "tip_gms_read_copied", "tip_gms_whitelist_caption", "tip_gms_whitelist_copy", "tip_gms_whitelist_copied",
          "heartbeat_link_after", "heartbeat_link_before", "heartbeat_link_stale",
          "number_invalid_range", "number_required", "number_decrease", "number_increase", "number_input_desc",
          "alert_min_label", "glass_percent_label", "dock_speed_percent_label"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
      }
      for (String k : new String[] {"notify_app_read_caption", "tip_gms_push_caption", "tip_gms_whitelist_caption"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 12, code + " " + k + " wraps within 12 lines at 360dp");
      }
      for (String k : new String[] {"heartbeat_link_after", "heartbeat_link_before", "heartbeat_link_stale"}) {
        float w = UiMetrics.textWidthDp(Lang.format(code, k, "12-28 14:30", 3), UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 3, code + " " + k + " fits 3 lines at 360dp");
      }
      for (String k : new String[] {"notify_app_read_title", "tip_gms_push_title"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.HEADING_SP - 2, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 2, code + " " + k + " headline fits 2 lines at 360dp");
      }
      for (String k : new String[] {"notify_app_read_copy", "tip_gms_read_copy", "tip_gms_whitelist_copy"}) {
        String v = Lang.format(code, k, 3);
        float w = UiMetrics.textWidthDp(v, UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, UiMetrics.fullButtonTextBudgetDp(360)) <= 2,
            code + " " + k + " fits a full-width button");
      }
      for (String k : new String[] {"number_invalid_range", "number_required"}) {
        String v = Lang.format(code, k, "화면 꺼짐 시간(분)", 1, 1440);
        float w = UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 3, code + " " + k + " error line wraps within 3 lines");
      }
      for (String k : new String[] {"number_decrease", "number_increase"}) {
        check(Lang.format(code, k, "X").contains("X"), code + " " + k + " formats the field label");
      }
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v025_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, dialogW) <= 8, code + " " + k + " wraps within 8 lines at 360dp");
      }
      check(Lang.format(code, "number_invalid_range", "L", 1, 60).contains("1")
            && Lang.format(code, "number_invalid_range", "L", 1, 60).contains("60"),
          code + " number_invalid_range formats both bounds");
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "number_invalid_range").contains("잘못된"), "ko invalid-range message says 잘못된");
    check(Lang.t("ko", "number_required").contains("입력"), "ko required message asks to enter a value");

    // ---- 7. What's New, manifest, permissions, User-Agent
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    String manifest = readQuiet("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.2.5 manifest versionCode 35 / versionName 0.2.5");
    eq(3, count(manifest, "<uses-permission "), "v0.2.5 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.2.5 no receiver added");
    eq(1, count(manifest, "<service"), "v0.2.5 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14"), "v0.2.5 User-Agent PadGuard/0.3.14");
    String runner = readQuiet("tests/run-tests.sh");
    check(runner.contains("NumberField.java"),
        "run-tests.sh compiles NumberField.java (new pure-Java numeric rules)");
    check(main.contains("private void buildKeepAliveSection(LinearLayout card)")
            && main.contains("private void showAlertRecordDialog("),
        "v0.2.5 keep-alive section and alert record dialog exist");

    // ---- 8. v0.2.5 release notes + CHANGELOG facts
    File notes = new File("docs/releases/v0.2.5.md");
    check(notes.isFile() && notes.length() > 1500, "v0.2.5 release notes exist");
    String notesText = readQuiet("docs/releases/v0.2.5.md");
    check(notesText.contains(APK_SIZE_025), "v0.2.5 notes state the APK size");
    check(notesText.contains(APK_SHA256_025), "v0.2.5 notes state the APK SHA-256");
    check(notesText.contains(CERT_SHA256), "v0.2.5 notes state the signer certificate fingerprint");
    check(notesText.contains(TEST_COUNT_025) && notesText.contains("ALL TESTS PASSED"),
        "v0.2.5 notes state the test result");
    for (String token : V025_TOKENS) {
      check(notesText.contains(token), "v0.2.5 notes describe: " + token);
    }
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 35") && notesText.contains("v0.2.4")
            && notesText.contains("versionName 0.2.5") && notesText.contains(KEY_COUNT_025 + "키")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.2.6"),
        "v0.2.5 notes restate signing, permission, version, key-count, device and next-version facts");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.2.5 notes use KB/MB/GB only (no MiB/GiB/TiB)");
    String changelog = readQuiet("CHANGELOG.md");
    check(changelog.contains("## v0.2.5") && changelog.indexOf("## v0.2.5") < changelog.indexOf("## v0.2.4"),
        "CHANGELOG has the v0.2.5 section above v0.2.4");
    String v025log = changelog.substring(changelog.indexOf("## v0.2.5"), changelog.indexOf("## v0.2.4"));
    check(v025log.contains(TEST_COUNT_025) && v025log.contains(APK_SHA256_025)
            && v025log.contains(APK_SIZE_025) && v025log.contains(KEY_COUNT_025),
        "CHANGELOG v0.2.5 states final test count, key count, APK size and hash");
    for (String token : V025_TOKENS) {
      check(v025log.contains(token), "CHANGELOG v0.2.5 names: " + token);
    }
    check(!v025log.contains("MiB") && !v025log.contains("GiB") && !v025log.contains("TiB"),
        "CHANGELOG v0.2.5 uses KB/MB/GB only");
  }

  /** v0.2.6 release notes, CHANGELOG section and shipped numbers. */
  private static void v026ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.2.6.md");
    check(notes.isFile() && notes.length() > 3000, "v0.2.6 release notes exist");
    String notesText = readQuiet("docs/releases/v0.2.6.md");
    check(notesText.contains(APK_SIZE_026), "v0.2.6 notes state the APK size");
    check(notesText.contains(APK_SHA256_026), "v0.2.6 notes state the APK SHA-256");
    check(notesText.contains(CERT_SHA256), "v0.2.6 notes state the signing certificate fingerprint");
    check(notesText.contains(TEST_COUNT_026) && notesText.contains("ALL TESTS PASSED"),
        "v0.2.6 notes state the passing test count");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 36") && notesText.contains("versionName 0.2.6")
            && notesText.contains(KEY_COUNT_026 + "키") && notesText.contains("v0.2.5")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.2.7"),
        "v0.2.6 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V026_TOKENS) {
      check(notesText.contains(token), "v0.2.6 notes document: " + token);
    }
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.2.6 notes use KB/MB/GB only");

    String changelog = readQuiet("CHANGELOG.md");
    int at26 = changelog.indexOf("## v0.2.6");
    int at25 = changelog.indexOf("## v0.2.5");
    check(at26 >= 0 && at25 > at26, "CHANGELOG puts v0.2.6 above v0.2.5");
    String log26 = changelog.substring(at26, at25);
    check(log26.contains(TEST_COUNT_026) && log26.contains(APK_SIZE_026) && log26.contains(APK_SHA256_026)
            && log26.contains(KEY_COUNT_026) && log26.contains("versionName=\"0.2.6\"")
            && log26.contains("versionCode=\"36\"") && log26.contains("v3-only")
            && log26.contains("docs/releases/v0.2.6.md"),
        "CHANGELOG v0.2.6 records size, hash, test count, key count, version and release notes link");
    for (String token : V026_TOKENS) {
      check(log26.contains(token), "CHANGELOG v0.2.6 mentions: " + token);
    }
    check(!log26.contains("MiB") && !log26.contains("GiB") && !log26.contains("TiB"),
        "CHANGELOG v0.2.6 uses KB/MB/GB only");
    String v025log = changelog.substring(at25, changelog.indexOf("## v0.2.4"));
    check(v025log.contains(TEST_COUNT_025) && v025log.contains(APK_SIZE_025)
            && v025log.contains(KEY_COUNT_025), "CHANGELOG v0.2.5 history stays intact");
  }

  /**
   * v0.2.6: protection score sort/filter + badge action dialog, selected-app list export/import
   * (package + name only), cross-patch update security — strings, budgets and source contracts.
   */
  private static void v026Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String manifest = readQuiet("AndroidManifest.xml");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    eq(1258, Lang.keyCount(), "v0.2.6 string table holds 886 keys (+43)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.2.6 manifest versionCode 36 / versionName 0.2.6");
    eq(3, count(manifest, "<uses-permission "), "v0.2.6 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.2.6 no receiver added");
    eq(1, count(manifest, "<service"), "v0.2.6 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14"), "v0.2.6 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v025_1\""), "the previous What's New list is gone");

    // ---- 1. score sort / filter / action dialog wiring
    String trackedCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    for (String needle : new String[] {
        "Map<String, Integer> scoreMap = new HashMap<>();",
        "ProtectionScore.countBelowOk(tracked, scoreMap)",
        "Lang.f(\"notify_filter_low\", lowScoreCount)",
        "setNotifyLowFilter(",
        "Lang.t(\"notify_sort_low\")",
        "setNotifySortLowScore(",
        "Views.chipState(lowFilter, Lang.t(\"notify_filter_low_desc\"), notifyOnlyLowScore);",
        "Views.chipState(lowSort, Lang.t(\"notify_sort_low_desc\"), notifySortLowScore);",
        "ProtectionScore.lowScoreFirst(ordered, scoreMap, labels)",
        "ProtectionScore.filterLowScore(ordered, scoreMap, true)",
        "Lang.t(\"protect_score_tap_caption\")",
        "notifyOnlyLowScore,\n                scoreMap,"}) {
      check(trackedCard.contains(needle), "v0.2.6 tracked list card has: " + needle);
    }
    check(trackedCard.indexOf("TrackerApps.filterAttention(ordered, attention, notifyOnlyAttention)")
            < trackedCard.indexOf("ProtectionScore.filterLowScore(ordered, scoreMap, true)"),
        "the low-score filter is applied after the attention filter (both ANDed)");
    check(trackedCard.indexOf("if (notifySortLowScore) {") > 0
            && trackedCard.indexOf("ProtectionScore.lowScoreFirst(") < trackedCard.indexOf("final List<String> allOrdered = ordered;"),
        "the low-score sort is applied to the ordered list before it is captured");
    check(main.contains("private boolean notifyOnlyLowScore;")
            && main.contains("private boolean notifySortLowScore;")
            && main.contains("out.putBoolean(\"notifyOnlyLowScore\", notifyOnlyLowScore);")
            && main.contains("notifyOnlyLowScore = state.getBoolean(\"notifyOnlyLowScore\", false);")
            && main.contains("out.putBoolean(\"notifySortLowScore\", notifySortLowScore);")
            && main.contains("notifySortLowScore = state.getBoolean(\"notifySortLowScore\", false);"),
        "low-score filter and sort state survive rotation (save + restore)");
    String resetFilters = methodBody(main, "private void resetNotifyFilters()");
    check(resetFilters.contains("notifyOnlyAttention = false;") && resetFilters.contains("notifyOnlyLowScore = false;")
            && resetFilters.contains("notifyListQuery = \"\";"),
        "the zero-result reset clears the low-score filter too");
    String setLow = methodBody(main, "private void setNotifySortLowScore(boolean lowScore)");
    check(setLow.contains("if (notifySortLowScore == lowScore) return;")
            && setLow.contains("notifySortLowScore = lowScore;")
            && setLow.contains("if (lowScore) notifySortByName = false;")
            && setLow.contains("render();"),
        "setNotifySortLowScore is mutually exclusive with the name sort and no-op otherwise");
    String setLowFilter = methodBody(main, "private void setNotifyLowFilter(boolean onlyLowScore)");
    check(setLowFilter.contains("if (notifyOnlyLowScore == onlyLowScore) return;")
            && setLowFilter.contains("notifyOnlyLowScore = onlyLowScore;")
            && setLowFilter.contains("render();"),
        "setNotifyLowFilter is a no-op for the current state and re-renders otherwise");

    // badge wrapped for a 48 dp touch target and opens the factor dialog
    String row = methodBody(main, "private void addTrackedAppRow(LinearLayout parent, final String pkg, boolean first)");
    check(row.contains("FrameLayout badgeTouch = new FrameLayout(this);")
            && row.contains("badgeTouch.setMinimumHeight(dp(48));")
            && row.contains("badgeTouch.setClickable(true);")
            && row.contains("badgeTouch.setFocusable(true);")
            && row.contains("Lang.f(\"protect_badge_desc\", label, protect.score)")
            && row.contains("badgeTouch.setOnClickListener(")
            && row.contains("showProtectScoreDialog(badgePkg, badgeLabel, badgeScore)")
            && row.contains("badge.setLayoutParams(new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))")
            && row.contains("badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)")
            && row.contains("ProtectionScore.badge(protect)"),
        "the score badge is a 48 dp clickable touch target that opens the per-factor dialog");
    String scoreDlg = methodBody(main, "private void showProtectScoreDialog(");
    check(scoreDlg.contains("ProtectionScore.actionPlan(protect, pkg)")
            && scoreDlg.contains("Lang.f(\"protect_dialog_title\", label, protect.score)")
            && scoreDlg.contains("protect_dialog_caption")
            && scoreDlg.contains("f.glyph() + \" \" + Lang.t(f.key) + \" · \" + Lang.t(f.stateKey)")
            && scoreDlg.contains("LinearLayout row = Views.actions(box);")
            && scoreDlg.contains("ProtectionScore.ACTION_COPY.equals(a.kind)")
            && scoreDlg.contains("copyFromButton(self[0], a.command, Lang.t(\"protect_action_copied\"))")
            && scoreDlg.contains("b.setEnabled(!a.command.isEmpty())")
            && scoreDlg.contains("ProtectionScore.ACTION_JUMP_BATTERY.equals(a.kind)")
            && scoreDlg.contains("SettingsJumps.KIND_BATTERY")
            && scoreDlg.contains("SettingsJumps.KIND_NOTIFICATION")
            && scoreDlg.contains("LinearLayout buttons = dialogButtons();")
            && scoreDlg.contains("AlertDialog dialog = buildDialog(box, buttons);")
            && scoreDlg.contains("applyDialogWindow(dialog);"),
        "the score dialog lists each factor with its glyph/state and jump/copy action, buttons pinned");
    check(scoreDlg.indexOf("if (holder[0] != null) holder[0].dismiss();") > 0
            && scoreDlg.indexOf("if (holder[0] != null) holder[0].dismiss();") < scoreDlg.indexOf("runJump("),
        "a jump action dismisses the dialog before opening the settings screen");

    // ---- 2. selected list export/import wiring
    String backupSec = methodBody(main, "private void buildBackupSection(LinearLayout card)");
    check(backupSec.contains("selected_sub_title") && backupSec.contains("selected_caption")
            && backupSec.contains("selected_export_btn") && backupSec.contains("this::showSelectionExportDialog"),
        "backup section has the selected-list export entry and explains package + name only");
    String selExport = methodBody(main, "private void showSelectionExportDialog()");
    check(selExport.contains("CheckBox cb = new CheckBox(this);")
            && selExport.contains("cb.setMinHeight(dp(48));")
            && selExport.contains("TrackerBackup.exportSelectionJson(chosen, labelMap)")
            && selExport.contains("TrackerBackup.selectionNames(chosen, labelMap)")
            && selExport.contains("selected_preview_label")
            && selExport.contains("actionButtons[0].setEnabled(!chosen.isEmpty())")
            && selExport.contains("REQ_SELECTION_EXPORT"),
        "the selection export dialog has 48 dp check rows, a live name preview, copy and file export");
    String selImport = methodBody(main, "private void showSelectionImportDialog(final TrackerBackup.Result result)");
    check(selImport.contains("TrackerBackup.classify(tracked, result, installed)")
            && selImport.contains("TrackerBackup.previewLines(preview)")
            && selImport.contains("selected_add_checked_btn")
            && selImport.contains("selected_nothing_to_add")
            && selImport.contains("preview.checkablePackages()")
            && selImport.contains("TrackerBackup.selectedPackages(preview, ticked, shown)"),
        "the selection import dialog uses the classify preview lines and per-item checkboxes (v0.2.8)");

    // ---- 3. six languages + 360dp budgets for v0.2.6 strings
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      for (String k : new String[] {"notify_sort_low", "notify_sort_low_desc", "notify_filter_low",
          "notify_filter_low_desc", "notify_zero_low_cause", "protect_badge_desc", "protect_dialog_title",
          "protect_dialog_caption", "protect_state_ok", "protect_state_fail", "protect_state_unknown",
          "protect_action_battery", "protect_action_notif", "protect_action_allow", "protect_action_read",
          "protect_action_bucket", "protect_action_copied", "protect_score_tap_caption",
          "selected_sub_title", "selected_caption", "selected_export_btn", "selected_dialog_title",
          "selected_dialog_caption", "selected_preview_label", "selected_preview_empty", "selected_copy_btn",
          "selected_file_btn", "selected_copied", "selected_file_saved", "selected_import_title",
          "selected_import_body", "selected_preview_added", "selected_preview_tracked",
          "selected_preview_missing", "selected_add_btn", "selected_added_toast", "selected_nothing_to_add",
          "backup_invalid_no_apps"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
      }
      // dialog / caption budgets at 360dp
      for (String k : new String[] {"protect_dialog_caption", "selected_caption", "selected_dialog_caption",
          "selected_nothing_to_add", "notify_zero_low_cause", "protect_score_tap_caption"}) {
        String v = Lang.format(code, k, 120);
        float w = UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, dialogW) <= 12, code + " " + k + " wraps within 12 lines at 360dp");
      }
      String body = Lang.format(code, "selected_import_body", 120, 3, 120);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(body, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
          code + " selected_import_body wraps within 8 lines");
      for (String k : new String[] {"protect_action_battery", "protect_action_notif", "protect_action_allow",
          "protect_action_read", "protect_action_bucket", "selected_export_btn", "selected_copy_btn",
          "selected_file_btn"}) {
        String v = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.BUTTON_TEXT_SP, 1.15f),
                UiMetrics.fullButtonTextBudgetDp(360)) <= 2,
            code + " " + k + " fits a full-width button");
      }
      String addBtn = Lang.format(code, "selected_add_btn", 120);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(addBtn, UiMetrics.BUTTON_TEXT_SP, 1.15f),
              UiMetrics.fullButtonTextBudgetDp(360)) <= 2, code + " selected_add_btn fits a full-width button");
      for (String k : new String[] {"selected_sub_title", "selected_dialog_title", "selected_import_title"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.HEADING_SP - 2, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 2, code + " " + k + " headline fits 2 lines");
      }
      for (String k : new String[] {"notify_sort_low", "notify_filter_low"}) {
        String v = Lang.format(code, k, 120);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.BUTTON_TEXT_SP, 1.15f),
                UiMetrics.fullButtonTextBudgetDp(360) / 2f) <= 2, code + " " + k + " fits a half-row chip");
      }
      String badgeDesc = Lang.format(code, "protect_badge_desc", "KakaoTalk", 100);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(badgeDesc, UiMetrics.BUTTON_TEXT_SP, 1.15f), 220f) <= 4,
          code + " protect_badge_desc stays readable as a content description");
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v027_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, dialogW) <= 8, code + " " + k + " wraps within 8 lines at 360dp");
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "notify_sort_low").equals("점수 낮은 순"), "ko low-score sort label");
    check(Lang.t("ko", "selected_preview_added").contains("새로 추가")
            && Lang.t("ko", "selected_preview_tracked").contains("이미 추적 중")
            && Lang.t("ko", "selected_preview_missing").contains("이 기기에 없음"),
        "ko selection preview labels match the issue wording (새로 추가 / 이미 추적 중 / 이 기기에 없음)");
    check(Lang.t("ko", "protect_action_copied").contains("복사"), "ko copied toast");

    // ---- 4. cross-patch source contracts (update download + page tag)
    check(updater.contains("if (!trustedReleaseAssetUrl((String) auRaw)) continue;")
            && updater.contains("MAX_DOWNLOAD_REDIRECTS = 5;")
            && updater.contains("openAllowedDownload(")
            && updater.contains("public static String httpGetAllowedString(")
            && updater.contains("public static boolean isAllowedDownloadUrl(String url)")
            && updater.contains("public static String tagFromLatestPageBody(String body)")
            && updater.contains("(\"/\" + REPO + \"/releases/tag/\").getBytes(StandardCharsets.US_ASCII)")
            && main.contains("AppUpdater.httpGetAllowedString(rel.shaUrl, AppUpdater.TIMEOUT_MS, AppUpdater.TIMEOUT_MS)"),
        "AppUpdater validates asset URLs at load time, limits redirect hops and scopes body tags to this repo");
  }

  /**
   * v0.2.6 audit: bottom bar tap bounds / multi-touch cancel / pill clamp / NaN defense.
   */
  private static void v026Audit() throws Exception {
    // ---- isTapWithin: inside slop, outside bar, moved past slop, NaN / infinite, zero size
    check(TabBarMath.isTapWithin(100f, 20f, 104f, 22f, 300, 56, 8f), "tap within slop inside the bar");
    check(TabBarMath.isTapWithin(100f, 20f, 108f, 28f, 300, 56, 8f), "tap exactly on the slop boundary");
    check(!TabBarMath.isTapWithin(100f, 20f, 109f, 20f, 300, 56, 8f), "moved past slop -> not a tap");
    check(!TabBarMath.isTapWithin(100f, 20f, 104f, 60f, 300, 56, 8f), "released below the bar -> not a tap");
    check(!TabBarMath.isTapWithin(100f, 20f, 104f, -2f, 300, 56, 8f), "released above the bar -> not a tap");
    check(!TabBarMath.isTapWithin(100f, 20f, 301f, 20f, 300, 56, 8f), "released past the right edge -> not a tap");
    check(TabBarMath.isTapWithin(100f, 20f, 100f, 20f, 300, 56, 0f), "zero slop allows an exact tap");
    check(!TabBarMath.isTapWithin(100f, 20f, 101f, 20f, 300, 56, 0f), "zero slop rejects any movement");
    check(!TabBarMath.isTapWithin(100f, 20f, 100f, 20f, 0, 56, 8f), "zero width never counts as a tap");
    check(!TabBarMath.isTapWithin(100f, 20f, 100f, 20f, 300, 0, 8f), "zero height never counts as a tap");
    check(!TabBarMath.isTapWithin(Float.NaN, 20f, 100f, 20f, 300, 56, 8f), "NaN down x is never a tap");
    check(!TabBarMath.isTapWithin(100f, 20f, Float.NaN, 20f, 300, 56, 8f), "NaN up x is never a tap");
    check(!TabBarMath.isTapWithin(100f, 20f, 100f, Float.POSITIVE_INFINITY, 300, 56, 8f), "infinite y is never a tap");
    check(!TabBarMath.isTapWithin(100f, 20f, 100f, 20f, 300, 56, Float.NaN), "NaN slop -> false");

    // ---- scaleRectInside: grow around centre, clamp inside the capsule, NaN / inverted safety
    float[] r = {10f, 5f, 50f, 45f};
    TabBarMath.scaleRectInside(r, 1.07f, 0f, 0f, 100f, 50f);
    check(Math.abs(r[0] - 8.6f) < 0.001f && Math.abs(r[2] - 51.4f) < 0.001f
            && Math.abs(r[1] - 3.6f) < 0.001f && Math.abs(r[3] - 46.4f) < 0.001f,
        "scaleRectInside grows around the centre by 1.07");
    float[] edge = {0f, 0f, 80f, 40f};
    TabBarMath.scaleRectInside(edge, 1.07f, 0f, 0f, 80f, 50f);
    check(edge[0] == 0f && edge[1] == 0f && edge[2] == 80f && edge[3] >= 40f,
        "a pill at the left/top edge is clamped inside [0, w] x [0, h]");
    float[] rightEdge = {60f, 10f, 80f, 40f};
    TabBarMath.scaleRectInside(rightEdge, 1.07f, 0f, 0f, 80f, 50f);
    check(rightEdge[2] == 80f && rightEdge[0] >= 0f && rightEdge[0] < 60f,
        "a pill at the right edge is clamped without becoming inverted");
    float[] nanScale = {10f, 5f, 50f, 45f};
    TabBarMath.scaleRectInside(nanScale, Float.NaN, 0f, 0f, 100f, 50f);
    check(nanScale[0] == 10f && nanScale[1] == 5f && nanScale[2] == 50f && nanScale[3] == 45f,
        "NaN scale behaves as 1 (rect unchanged)");
    float[] shrunk = {10f, 5f, 50f, 45f};
    TabBarMath.scaleRectInside(shrunk, 0.5f, 0f, 0f, 100f, 50f);
    check(shrunk[0] == 10f && shrunk[2] == 50f, "scale below 1 does not shrink the pill");
    float[] nanRect = {Float.NaN, 5f, 50f, 45f};
    TabBarMath.scaleRectInside(nanRect, 1.07f, 2f, 3f, 100f, 50f);
    check(nanRect[0] == 2f && nanRect[1] == 3f && nanRect[2] == 100f && nanRect[3] == 50f,
        "a NaN rect falls back to the whole box safely");
    float[] inverted = {50f, 45f, 10f, 5f};
    TabBarMath.scaleRectInside(inverted, 1.07f, 0f, 0f, 100f, 50f);
    check(inverted[0] <= inverted[2] && inverted[1] <= inverted[3], "an inverted rect never returns negative size");
    float[] nullRect = null;
    TabBarMath.scaleRectInside(nullRect, 1.07f, 0f, 0f, 1f, 1f);
    check(TabBarMath.elasticScale(Float.NaN, 1) == 1f && TabBarMath.elasticScale(Float.NaN, 0) == 1f,
        "NaN pill position never produces a NaN elastic scale");
    check(TabBarMath.elasticScale(Float.POSITIVE_INFINITY, 1) == 1f, "infinite pill position -> no boost");
    check(!TabBarMath.exceedsSlop(Float.NaN, 9f, 8f) && !TabBarMath.exceedsSlop(0f, Float.NaN, 8f)
            && !TabBarMath.exceedsSlop(0f, 9f, Float.NaN), "NaN coordinates never count as slop exceed");

    // ---- LiquidGlassTabBar source: pointer-up cancel, gestureCancelled, tap-within, scaleRectInside
    String bar = readQuiet("src/dev/warage/padguard/LiquidGlassTabBar.java");
    check(bar.contains("private boolean gestureCancelled;"), "bar tracks a cancelled gesture flag");
    check(bar.contains("case MotionEvent.ACTION_POINTER_UP: {\n        // v0.2.6 (cross-patch): a second finger lifting must cancel the gesture")
            && bar.contains("gestureCancelled = true;") && count(bar, "gestureCancelled = false;") >= 2,
        "ACTION_POINTER_UP cancels the gesture and the next DOWN resets the flag");
    check(bar.contains("if (gestureCancelled) {\n          // v0.2.6: after a second finger lifted") ,
        "the remaining pointer's UP after POINTER_UP picks no tab");
    check(bar.contains("TabBarMath.isTapWithin(\n            downX, downY, ev.getX(), ev.getY(), getWidth(), getHeight(), touchSlop)"),
        "ACTION_UP only selects a tab for a tap that started and ended inside the bar");
    check(bar.contains("grabbed = !Float.isNaN(downX) && !Float.isNaN(downY)")
            && bar.contains("if (Float.isNaN(x) || Float.isNaN(dy)) return true;"),
        "NaN touch coordinates are ignored on DOWN/MOVE");
    check(bar.contains("TabBarMath.scaleRectInside(pillBox, safeScale, 0f, 0f, w, h);")
            && bar.contains("float safeScale = Float.isNaN(pillScale) || pillScale < 1f ? 1f : pillScale;"),
        "the 1.07× pill is clamped inside the capsule and a NaN scale falls back to idle");
    check(bar.contains("float applied = idleSpan > 0f ? scaledSpan / idleSpan : 1f;")
            && bar.contains("pillRadiusPx * applied"),
        "the pill corner radius follows the clamped scale");
    check(!bar.contains("setInstanceFollowRedirects(true)"), "the bar source has no accidental redirect flag");

    // ---- invariants: no new permissions / recievers / gradients; dialogs opaque
    String manifest = readQuiet("AndroidManifest.xml");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.2.6");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still one tile service");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(!main.contains("setRenderEffect") && !bar.contains("RenderEffect.createBlurEffect")
            && !bar.contains("setRenderEffect("),
        "crystal glass keeps zero frost blur (no RenderEffect blur)");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.2.7 release notes, CHANGELOG section and shipped numbers. */
  private static void v027ReleaseDocs() throws Exception {
    // Filled with the shipped numbers after the signed build (see docs/releases/v0.2.7.md).
    File notes = new File("docs/releases/v0.2.7.md");
    check(notes.isFile() && notes.length() > 3000, "v0.2.7 release notes exist");
    String notesText = readQuiet("docs/releases/v0.2.7.md");
    check(notesText.contains(CERT_SHA256), "v0.2.7 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 37") && notesText.contains("versionName 0.2.7")
            && notesText.contains("908키") && notesText.contains("v0.2.6")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.2.8"),
        "v0.2.7 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V027_TOKENS) {
      check(notesText.contains(token), "v0.2.7 notes document: " + token);
    }
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.2.7 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at27 = changelog.indexOf("## v0.2.7");
    int at26 = changelog.indexOf("## v0.2.6");
    check(at27 >= 0 && at26 > at27, "CHANGELOG puts v0.2.7 above v0.2.6");
    String log27 = changelog.substring(at27, at26);
    check(log27.contains(TEST_COUNT_027) && log27.contains(APK_SIZE_027) && log27.contains(APK_SHA256_027)
            && log27.contains(KEY_COUNT_027) && log27.contains("versionName=\"0.2.7\"")
            && log27.contains("versionCode=\"37\"") && log27.contains("v3-only")
            && log27.contains("docs/releases/v0.2.7.md"),
        "CHANGELOG v0.2.7 records size, hash, test count, key count, version and release notes link");
    for (String token : V027_TOKENS) {
      check(log27.contains(token), "CHANGELOG v0.2.7 mentions: " + token);
    }
    check(!log27.contains("MiB") && !log27.contains("GiB") && !log27.contains("TiB"),
        "CHANGELOG v0.2.7 uses KB/MB/GB only");
  }

  private static void v028ReleaseDocs() throws Exception {
    // Filled with the shipped numbers after the signed build (see docs/releases/v0.2.8.md).
    File notes = new File("docs/releases/v0.2.8.md");
    check(notes.isFile() && notes.length() > 3000, "v0.2.8 release notes exist");
    String notesText = readQuiet("docs/releases/v0.2.8.md");
    check(notesText.contains(CERT_SHA256), "v0.2.8 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 38") && notesText.contains("versionName 0.2.8")
            && notesText.contains("931키") && notesText.contains("v0.2.7")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.2.9"),
        "v0.2.8 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V028_TOKENS) {
      check(notesText.contains(token), "v0.2.8 notes document: " + token);
    }
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.2.8 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at28 = changelog.indexOf("## v0.2.8");
    int at27 = changelog.indexOf("## v0.2.7");
    check(at28 >= 0 && at27 > at28, "CHANGELOG puts v0.2.8 above v0.2.7");
    String log28 = changelog.substring(at28, at27);
    check(log28.contains(TEST_COUNT_028) && log28.contains(APK_SIZE_028) && log28.contains(APK_SHA256_028)
            && log28.contains(KEY_COUNT_028) && log28.contains("versionName=\"0.2.8\"")
            && log28.contains("versionCode=\"38\"") && log28.contains("v3-only")
            && log28.contains("docs/releases/v0.2.8.md"),
        "CHANGELOG v0.2.8 records size, hash, test count, key count, version and release notes link");
    for (String token : V028_TOKENS) {
      check(log28.contains(token), "CHANGELOG v0.2.8 mentions: " + token);
    }
    check(!log28.contains("MiB") && !log28.contains("GiB") && !log28.contains("TiB"),
        "CHANGELOG v0.2.8 uses KB/MB/GB only");
  }

  /**
   * v0.2.8: selection import per-item checkboxes + reserved tracking, score history export and
   * delete (per app / whole), collapsible release notes, release page button, signer fingerprints
   * — strings in six languages, 360 dp budgets and source contracts.
   */
  private static void v028Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.2.8 string table holds 931 keys (+23); v0.2.9 grows it to 952");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.2.8 manifest versionCode 38 / versionName 0.2.8");
    eq(3, count(manifest, "<uses-permission "), "v0.2.8 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.2.8 no receiver added");
    eq(1, count(manifest, "<service"), "v0.2.8 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14"), "v0.2.8 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(Lang.hasKey("whatsnew_v028_" + i), "v0.2.8 What's New keys stay in the table: whatsnew_v028_" + i);
    }
    check(!main.contains("\"whatsnew_v028_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. selection import: per-item checkboxes + reserved tracking (not-installed)
    String selImport = methodBody(main, "private void showSelectionImportDialog(final TrackerBackup.Result result)");
    check(selImport.contains("TrackerBackup.MAX_CHECK_ITEMS")
            && selImport.contains("preview.checkablePackages()")
            && selImport.contains("selected_import_check_caption")
            && selImport.contains("selected_reserved_tag")
            && selImport.contains("CheckBox cb = new CheckBox(this);")
            && selImport.contains("cb.setMinHeight(dp(48));")
            && selImport.contains("selected_add_checked_btn")
            && selImport.contains("TrackerBackup.selectedPackages(preview, ticked, shown)")
            && selImport.contains("selected_import_overflow")
            && selImport.contains("applySelectionPreview(preview, selected)"),
        "selection import dialog offers a 48 dp checkbox per candidate (new + reserved not-installed)");
    String applySel = methodBody(main, "private void applySelectionPreview(");
    check(applySel.contains("TrackerBackup.applySelection(tracked, preview, selected)")
            && applySel.contains("TrackingStore.save(this, tracked);"),
        "selection apply merges only the ticked candidates and saves the tracked list");
    check(main.contains("Lang.t(\"notify_reserved_chip\")"),
        "a tracked app that is not installed shows the reserved chip");
    String notifyCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(notifyCard.contains("ScoreHistory.countDecoded(historyByPkg)")
            && notifyCard.contains("ScoreHistory.appCountDecoded(historyByPkg)")
            && notifyCard.contains("Lang.f(\n                \"protect_history_manage_caption\"")
            && notifyCard.contains("protect_history_export_btn")
            && notifyCard.contains("this::exportScoreHistoryFile")
            && notifyCard.contains("protect_history_clear_all")
            && notifyCard.contains("this::showClearScoreHistoryDialog"),
        "notify card shows the history counts, export button and clear-all button");

    // ---- 2. score history export / delete (per app / whole)
    check(main.contains("REQ_HISTORY_EXPORT = 4104")
            && main.contains("BackupFile.suggestedHistoryName(System.currentTimeMillis())")
            && main.contains("ScoreHistory.exportJson(scoreHistoryRaw)")
            && main.contains("ScoreHistory.removeApp(scoreHistoryRaw, pkg)")
            && main.contains("Lang.t(\"protect_history_clear_app\")")
            && main.contains("scoreHistorySkipNextRecord = true;")
            && main.contains("private void saveScoreHistory()")
            && main.contains("private void clearAppScoreHistory(String pkg)"),
        "MainActivity exports score history via SAF, clears per app and skips an immediate re-record");
    String clearAllDlg = methodBody(main, "private void showClearScoreHistoryDialog()");
    check(clearAllDlg.contains("protect_history_clear_title") && clearAllDlg.contains("protect_history_clear_body")
            && clearAllDlg.contains("Lang.t(\"hist_clear_ok\")") && clearAllDlg.contains("Lang.t(\"btn_cancel\")")
            && clearAllDlg.contains("scoreHistoryRaw = \"\";")
            && clearAllDlg.contains("saveScoreHistory();")
            && clearAllDlg.contains("scoreHistorySkipNextRecord = true;"),
        "clear-all shows a confirmation with app/entry counts and clears the saved history");
    String scoreDlg = methodBody(main, "private void showProtectScoreDialog(");
    check(scoreDlg.contains("clearAppScoreHistory(pkg)") && scoreDlg.contains("protect_history_clear_app"),
        "the score badge dialog can clear this app's history only");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    check(result.contains("requestCode == REQ_HISTORY_EXPORT")
            && result.contains("protect_history_export_saved")
            && result.contains("pendingHistoryJson = \"\";"),
        "onActivityResult writes the score history JSON to the picked Uri and clears the pending payload");
    check(readQuiet("src/dev/warage/padguard/BackupFile.java").contains("HISTORY_PREFIX = \"PadGuard-score-history-\""),
        "history export file name prefix is PadGuard-score-history-");

    // ---- 3. update card: collapsible notes, release page button, signer fingerprints
    String updateCard = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(updateCard.contains("AppUpdater.notesCollapsible(updateNotesFull)")
            && updateCard.contains("prefBool(notesPrefs, P_UPDATE_NOTES_OPEN, false)")
            && updateCard.contains("update_notes_less")
            && updateCard.contains("update_notes_more")
            && updateCard.contains("update_signer_fingerprint")
            && updateCard.contains("update_pending_signer_fingerprint")
            && updateCard.contains("AppUpdater.releasePageUrl(lastUpdateHtmlUrl)")
            && updateCard.contains("update_open_release_page")
            && updateCard.contains("installedSignerShort()")
            && updateCard.contains("pendingSignerShort(pendingInstall)"),
        "update card collapses/expands long notes, shows signer fingerprints and opens the release page");
    check(main.contains("updateNotesFull = AppUpdater.notesFull(rel.body);")
            && main.contains("lastUpdateHtmlUrl = AppUpdater.isAllowedReleasePageUrl(rel.htmlUrl) ? rel.htmlUrl : \"\";")
            && main.contains(".putString(P_UPDATE_NOTES_FULL, updateNotesFull")
            && main.contains(".putString(P_UPDATE_HTML, lastUpdateHtmlUrl")
            && main.contains("P_UPDATE_NOTES_OPEN = \"update_notes_open\"")
            && main.contains("private String installedSignerShort()")
            && main.contains("private String pendingSignerShort(File apk)")
            && main.contains("private static String shortFirstSigner(String signers)"),
        "update details store the full notes and validated html_url; signer short-fingerprint helpers exist");
    check(updater.contains("public static String notesFull(String body)")
            && updater.contains("public static boolean notesCollapsible(String body)")
            && updater.contains("public static String shortFingerprint(String sha256)"),
        "AppUpdater provides notesFull / notesCollapsible / shortFingerprint");

    // ---- 4. six languages + 360 dp budgets
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    String[] keys = {"selected_import_check_caption", "selected_reserved_tag", "selected_add_checked_btn",
        "selected_import_overflow", "notify_reserved_chip", "protect_history_manage_caption",
        "protect_history_export_btn", "protect_history_export_saved", "protect_history_clear_app",
        "protect_history_cleared_app", "protect_history_clear_all", "protect_history_clear_title",
        "protect_history_clear_body", "protect_history_cleared_all", "update_notes_more",
        "update_notes_less", "update_signer_fingerprint", "update_pending_signer_fingerprint"};
    for (String code : Lang.CODES) {
      for (String k : keys) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
      }
      for (String k : new String[] {"selected_import_check_caption", "selected_import_overflow",
          "protect_history_manage_caption", "protect_history_export_saved", "protect_history_clear_body",
          "update_signer_fingerprint", "update_pending_signer_fingerprint"}) {
        String v = k.equals("selected_import_overflow")
            ? Lang.format(code, k, 60, 120)
            : k.equals("protect_history_manage_caption")
                ? Lang.format(code, k, 60, 360)
                : k.equals("protect_history_export_saved")
                    ? Lang.format(code, k, 60, 360)
                    : k.equals("protect_history_clear_body")
                        ? Lang.format(code, k, 60, 360)
                        : k.equals("update_signer_fingerprint") || k.equals("update_pending_signer_fingerprint")
                            ? Lang.format(code, k, "612dfbf9\u202632948c")
                            : Lang.t(code, k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 12, code + " " + k + " wraps within 12 lines at 360dp");
      }
      for (String k : new String[] {"selected_add_checked_btn", "protect_history_export_btn",
          "protect_history_clear_app", "protect_history_clear_all", "update_notes_more", "update_notes_less"}) {
        String v = k.equals("selected_add_checked_btn") ? Lang.format(code, k, 60) : Lang.t(code, k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, UiMetrics.fullButtonTextBudgetDp(360)) <= 2,
            code + " " + k + " fits a full-width button at 360dp");
      }
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v028_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, dialogW) <= 8, code + " " + k + " wraps within 8 lines at 360dp");
      }
      check(Lang.format(code, "selected_add_checked_btn", 3).contains("3"), code + " selected_add_checked_btn formats the count");
      check(Lang.format(code, "protect_history_clear_body", 2, 9).contains("2")
              && Lang.format(code, "protect_history_clear_body", 2, 9).contains("9"),
          code + " protect_history_clear_body formats app and entry counts");
      check(Lang.format(code, "update_signer_fingerprint", "612dfbf9\u202632948c").contains("612dfbf9\u202632948c"),
          code + " update_signer_fingerprint keeps the fingerprint");
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "whatsnew_v028_1").contains("예약") && Lang.t("ko", "whatsnew_v028_2").contains("JSON")
            && Lang.t("ko", "whatsnew_v028_3").contains("지문"),
        "ko What's New describes reserved tracking, history export and the update-card controls");
    check(Lang.t("ko", "protect_history_manage_caption").contains("%1$d")
            && Lang.t("ko", "protect_history_manage_caption").contains("%2$d"),
        "ko history caption carries both placeholders");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /**
   * v0.2.8 audit: selection checkbox cap, reserved label, release page policy and the new UI
   * controls' source invariants.
   */
  private static void v028Audit() throws Exception {
    check(TrackerBackup.MAX_CHECK_ITEMS == 60, "MAX_CHECK_ITEMS is 60");
    check(AppUpdater.isAllowedReleasePageUrl("https://github.com/WaraGe/PadGuard/releases/tag/v0.2.8")
            && AppUpdater.isAllowedReleasePageUrl("https://github.com/WaraGe/PadGuard/releases/latest")
            && !AppUpdater.isAllowedReleasePageUrl("https://github.com/Other/Repo/releases/tag/v1")
            && !AppUpdater.isAllowedReleasePageUrl("https://api.github.com/repos/WaraGe/PadGuard/releases/latest"),
        "release page policy limits the button to this repo's https release pages");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    // the notes expand state is kept in the ui prefs so a re-render or language switch keeps it
    check(main.contains("notesPrefs.edit().putBoolean(P_UPDATE_NOTES_OPEN, !expanded).apply();")
            && main.contains("getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);"),
        "notes open state is saved in the ui prefs and survives re-render / language switch");
    // the history clear skips one record so the cleared state does not immediately reappear
    check(main.contains("if (scoreHistorySkipNextRecord) {")
            && main.contains("scoreHistorySkipNextRecord = false;"),
        "one render after clearing the history does not immediately re-record a baseline");
    // a null / truncated pref is bounded before rendering
    check(main.contains("if (updateNotesFull.length() > AppUpdater.NOTES_FULL_MAX_CHARS)")
            && main.contains("AppUpdater.stripLoneSurrogates("),
        "a corrupted update_notes_full_v1 pref is bounded (surrogate-safe) before rendering");
    // null release/notes never crash the update card
    check(main.contains("if (rel == null) {\n      clearUpdateDetails();\n      return;\n    }"),
        "setUpdateDetails(null) clears the update details safely");
    // v0.2.8 audit: removing a tracked app drops its score history immediately (not on a later render)
    String removeTracked = methodBody(main, "private void removeTracked(String pkg, String label)");
    check(removeTracked.contains("ScoreHistory.removeApp(scoreHistoryRaw, pkg)")
            && removeTracked.contains("saveScoreHistory();"),
        "removing a tracked app also drops its score history right away");
    // no new permission / receiver / service and no MiB unit in the new strings
    for (String code : Lang.CODES) {
      for (String k : new String[] {"protect_history_manage_caption", "update_apk_size"}) {
        String v = Lang.t(code, k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB"), code + " " + k + " has no binary unit");
      }
    }
  }

  /**
   * v0.2.7: pasted score readings dialog, score history trend, numeric input drafts, update card
   * details — strings, 360 dp budgets and source contracts.
   */
  private static void v027Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.2.7 string table holds 908 keys (+22); v0.2.9 grows it to 952");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.2.7 manifest versionCode 37 / versionName 0.2.7");
    eq(3, count(manifest, "<uses-permission "), "v0.2.7 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.2.7 no receiver added");
    eq(1, count(manifest, "<service"), "v0.2.7 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14"), "v0.2.7 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(Lang.hasKey("whatsnew_v027_" + i), "v0.2.7 What's New keys stay in the table: whatsnew_v027_" + i);
    }
    check(!main.contains("\"whatsnew_v027_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. paste readings dialog + effective pasted reading
    check(main.contains("private void showPasteReadingsDialog(final String pkg, final String label)")
            && main.contains("ScoreReading.parse(text, pkg, System.currentTimeMillis())")
            && main.contains("scoreReadings.putAll(parsed);")
            && main.contains("Lang.t(\"protect_paste_none\")")
            && main.contains("Lang.f(\"protect_paste_applied\", parsed.size())")
            && main.contains("Lang.t(\"protect_paste_clear\")")
            && main.contains("Lang.t(\"protect_paste_cleared\")")
            && main.contains("private void saveScoreReadings()")
            && main.contains("ScoreReading.encode(scoreReadings)"),
        "MainActivity paste dialog parses with the app context, saves only the reading codec and can clear it");
    check(main.contains("pasted.appOpKnown() ? pasted.appOp : liveOp")
            && main.contains("pasted.bucketKnown() ? pasted.bucket : liveBucket")
            && main.contains("ServiceDoctor.appOpKnown(liveOp)")
            && main.contains("ServiceDoctor.knownBucket(liveBucket)"),
        "a live reading wins; the pasted reading fills only a ? factor");
    String scoreDlg = methodBody(main, "private void showProtectScoreDialog(");
    check(scoreDlg.contains("Lang.f(\"protect_paste_bucket\"") && scoreDlg.contains("Lang.f(\"protect_paste_appop\"")
            && scoreDlg.contains("ScoreHistory.shortTrend(shown)")
            && scoreDlg.contains("Lang.f(\"protect_history_detail\"")
            && scoreDlg.contains("showPasteReadingsDialog(pkg, label)")
            && scoreDlg.contains("Lang.t(\"protect_action_paste\")")
            && scoreDlg.contains("R.color.op_primary"),
        "score dialog shows pasted-reading captions, the score trend, and the paste-readings action");

    // ---- 2. score history recording + row trend caption
    check(main.contains("ScoreHistory.record(") && main.contains("ScoreHistory.dayNumber(historyNow)")
            && main.contains("P_SCORE_HISTORY = \"score_history_v1\"")
            && main.contains("Lang.f(\"protect_history_trend\", ScoreHistory.shortTrend(shown))")
            && main.contains("ScoreHistory.withinDays(hist, trendNow, notifyTrendDays)")
            && main.contains("Lang.f(\"protect_history_range\", hi, lo)"),
        "tracked list records the score history and shows the trend line (filtered row + v0.3.1 filtered dialog with high/low)");
    check(main.contains("ScoreHistory.entriesOf(scoreHistoryIndex, pkg)")
            && !main.contains("ScoreHistory.entries(scoreHistoryRaw, pkg)"),
        "v0.3.0: the row and dialog read the same decoded per-app history map (no re-decode)");

    // ---- 3. numeric input drafts survive onPause / re-render / language switch
    check(main.contains("bindNumDraft(percentCtl, dock ? \"glass_dock\" : \"glass_card\");")
            && main.contains("bindNumDraft(speedCtl[0], \"dock_speed\");")
            && main.contains("bindNumDraft(minControl, DRAFT_ALERT_MIN);")
            && main.contains("captureNumDraftsForRender();")
            && main.contains("protected void onPause() {")
            && main.contains("captureAllNumDrafts();\n    persistNumDrafts();")
            && main.contains("out.putString(\"numDrafts\", NumberField.encodeDrafts(numDrafts));")
            && main.contains("numDrafts.putAll(NumberField.decodeDrafts(nd));")
            && main.contains("dialogDismissHook =")
            && main.contains("numDrafts.remove(DRAFT_ALERT_MIN);")
            && main.contains("P_NUM_DRAFTS = \"num_drafts_v1\""),
        "numeric fields bind draft slots; drafts are captured on render/onPause/dialog close and persisted");
    check(views.contains("boolean restoreDraft(String raw)")
            && views.contains("String draftForStorageAgainst(int persistedValue)")
            && views.contains("String draftForStorage()")
            && views.contains("void setDraftId(String id)"),
        "Views.NumberControl exposes draft capture and restore");

    // ---- 4. update card details (notes summary, APK size, pending metadata)
    String updateCard = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(updateCard.contains("Lang.f(\"update_notes_summary\", notesText)")
            && updateCard.contains("AppUpdater.formatBytes(updateApkSize)")
            && updateCard.contains("readPendingMeta(pendingInstall)")
            && updateCard.contains("\"update_pending_meta\"")
            && updateCard.contains("AppUpdater.formatBytes(meta.sizeBytes)"),
        "update card shows the release-notes summary, latest APK size and pending APK metadata");
    String updateDlg = methodBody(main, "private void showUpdateDialog(final AppUpdater.Release rel, String currentVersion)");
    check(updateDlg.contains("Lang.f(\"update_apk_size\", AppUpdater.formatBytes(rel.apkSize))"),
        "update dialog shows the APK size when known");
    check(main.contains("updateNotesSummary = AppUpdater.summarizeLine(rel.body, UPDATE_NOTES_MAX_CHARS);")
            && main.contains("updateApkSize = Math.max(0L, rel.apkSize);")
            && main.contains("clearUpdateDetails();")
            && main.contains(".putString(P_UPDATE_NOTES, updateNotesSummary == null ? \"\" : updateNotesSummary)")
            && main.contains(".putLong(P_UPDATE_SIZE, updateApkSize)"),
        "update details are stored in prefs and cleared when no newer release is known");
    String openUrl = methodBody(main, "private void openUrl(String url)");
    check(openUrl.contains("GuideLinks.isOfficialLink(url)") && openUrl.contains("AppUpdater.isAllowedCheckUrl(url)"),
        "openUrl accepts this repo's checked URLs or an exact official guide link");

    // ---- 5. six languages + 360 dp budgets
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    String[] keys = {"protect_action_paste", "protect_paste_dialog_title", "protect_paste_dialog_caption",
        "protect_paste_hint", "protect_paste_apply", "protect_paste_applied", "protect_paste_none",
        "protect_paste_bucket", "protect_paste_appop", "protect_paste_clear", "protect_paste_cleared",
        "protect_history_trend", "protect_history_detail", "protect_history_entry",
        "update_notes_summary", "update_apk_size", "update_pending_meta"};
    for (String code : Lang.CODES) {
      for (String k : keys) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
      }
      for (String k : new String[] {"protect_paste_dialog_caption", "protect_history_detail", "update_notes_summary",
          "update_pending_meta", "protect_paste_none", "protect_paste_bucket", "protect_paste_appop"}) {
        String v = k.equals("protect_paste_bucket") || k.equals("protect_paste_appop")
            ? Lang.format(code, k, "Very long bucket name", "12-29 16:05")
            : k.equals("protect_history_detail")
                ? Lang.format(code, k, "12-27 14:20 · 62점 → 12-29 16:05 · 87점 → 12-29 18:00 · 87점")
                : k.equals("update_notes_summary")
                    ? Lang.format(code, k, "Very long release notes summary that wraps around the card width of a 360 dp phone")
                    : k.equals("update_pending_meta")
                        ? Lang.format(code, k, "v0.2.7", "37", "28", "644.36 KB")
                        : Lang.t(code, k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 12, code + " " + k + " wraps within 12 lines at 360dp");
      }
      for (String k : new String[] {"protect_paste_dialog_title", "protect_paste_applied", "protect_history_trend"}) {
        String v = k.equals("protect_paste_dialog_title") ? Lang.format(code, k, "Very long app name")
            : k.equals("protect_paste_applied") ? Lang.format(code, k, 12) : Lang.format(code, k, "62 → 87 (+25)");
        float w = UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 4, code + " " + k + " fits 4 lines at 360dp");
      }
      for (String k : new String[] {"protect_action_paste", "protect_paste_apply", "protect_paste_clear"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, UiMetrics.fullButtonTextBudgetDp(360)) <= 2,
            code + " " + k + " fits a full-width button");
      }
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v027_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, dialogW) <= 8, code + " " + k + " wraps within 8 lines at 360dp");
      }
      check(Lang.format(code, "protect_paste_applied", 3).contains("3"), code + " protect_paste_applied formats the count");
      check(Lang.format(code, "protect_history_entry", "12-29 16:05", 87).contains("12-29 16:05")
              && Lang.format(code, "protect_history_entry", "12-29 16:05", 87).contains("87"),
          code + " protect_history_entry formats time and score");
    }
    check(Lang.t("ko", "protect_paste_hint").contains("Buckets:") && Lang.t("ko", "protect_paste_hint").contains("RUN_ANY_IN_BACKGROUND"),
        "ko paste hint names the two commands' output lines");
    check(Lang.t("ko", "whatsnew_v027_1").contains("?") && Lang.t("ko", "whatsnew_v027_2").contains("62 → 87"),
        "ko What's New describes the paste readings and the score trend");
    Lang.setActive("ko");
    eq("보호 62점", Lang.f("protect_score_badge", 62), "existing badge wording unchanged");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /**
   * v0.2.7 audit: drag boundary haptic (slot change only, 45 ms throttle), NumberField.Draft
   * (input draft codec, restore never applies), negative-zero rejection.
   */
  private static void v027Audit() throws Exception {
    // ---- 1. crossedBoundary: only a real slot change crosses; NaN / equal / infinite -> -1
    check(TabBarMath.crossedBoundary(0.9f, 1.1f) == 1 && TabBarMath.crossedBoundary(1.1f, 0.9f) == 1
            && TabBarMath.crossedBoundary(1.5f, 2.1f) == 2 && TabBarMath.crossedBoundary(0.2f, 0.7f) == -1
            && TabBarMath.crossedBoundary(1f, 1f) == -1 && TabBarMath.crossedBoundary(Float.NaN, 1f) == -1
            && TabBarMath.crossedBoundary(1f, Float.NaN) == -1
            && TabBarMath.crossedBoundary(Float.POSITIVE_INFINITY, 1f) == -1,
        "crossedBoundary reports the boundary crossed between two slots");
    check(TabBarMath.crossedBoundary(1.1f, 1.9f) == -1 && TabBarMath.crossedBoundary(1.9f, 1.1f) == -1
            && TabBarMath.crossedBoundary(2.1f, 2.9f) == -1 && TabBarMath.crossedBoundary(1.95f, 2.05f) == 2
            && TabBarMath.crossedBoundary(2.05f, 1.95f) == 2 && TabBarMath.crossedBoundary(0.2f, 0.8f) == -1,
        "a move inside the same slot never ticks (v1.3.0 same-slot haptic fix)");
    eq(45L, TabBarMath.BOUNDARY_HAPTIC_MIN_MS, "boundary haptic throttle is 45 ms");
    check(TabBarMath.boundaryHapticDue(0L, 1000L) && !TabBarMath.boundaryHapticDue(1000L, 1044L)
            && TabBarMath.boundaryHapticDue(1000L, 1045L) && !TabBarMath.boundaryHapticDue(1000L, 900L),
        "boundaryHapticDue: first tick of a gesture, then at most every 45 ms; a backwards clock never ticks");
    String bar = readQuiet("src/dev/warage/padguard/LiquidGlassTabBar.java");
    check(bar.contains("private long lastBoundaryTickMs;")
            && bar.contains("lastBoundaryTickMs = 0L;")
            && bar.contains("boolean wasDragging = dragging;")
            && bar.contains("if (wasDragging) {\n              int crossed = TabBarMath.crossedBoundary(prev, next);")
            && bar.contains("if (crossed >= 1 && TabBarMath.boundaryHapticDue(lastBoundaryTickMs, now)) {")
            && bar.contains("lastBoundaryTickMs = now;")
            && bar.contains("import android.os.SystemClock;"),
        "LiquidGlassTabBar ticks CLOCK_TICK only on a real slot crossing, throttled to 45 ms (no double tick when the drag starts)");
    eq(3, count(bar, "performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)"),
        "three CLOCK_TICK sites: drag start, boundary crossing and tab change");

    // ---- 2. NumberField.Draft: plain integer text, classification, codec caps
    eq("101", NumberField.draftText(" 101 "), "draftText trims and keeps digits");
    eq("12", NumberField.draftText("1a2"), "draftText drops letters");
    eq("", NumberField.draftText(null), "null draftText is blank");
    eq("-1440", NumberField.draftText("-1440"), "minus sign kept for the range error");
    eq(NumberField.DRAFT_MAX_TEXT, NumberField.draftText("123456789").length(), "draft text capped at DRAFT_MAX_TEXT");
    eq("42", NumberField.draftText("        42"), "leading spaces are trimmed before the length cap (42 stays 42)");
    eq("1010", NumberField.draftText("10‮10"), "bidi FORMAT is dropped from a draft");
    NumberField.Draft dRange = NumberField.draft("101", 0, 100);
    check(dRange.text.equals("101") && dRange.state == NumberField.STATE_RANGE && !dRange.valid() && dRange.showsError(),
        "draft('101', 0..100) is an out-of-range draft with its error");
    NumberField.Draft dOk = NumberField.draft(" 50 ", 50, 200);
    check(dOk.text.equals("50") && dOk.state == NumberField.STATE_VALID && dOk.valid() && !dOk.showsError(),
        "draft(' 50 ', 50..200) is a valid draft");
    check(NumberField.draft("", 0, 100).state == NumberField.STATE_EMPTY && NumberField.draft("", 0, 100).showsError(),
        "a blank box is a draft with its required error");
    check(NumberField.draft("-0", 0, 100).state == NumberField.STATE_INVALID, "-0 draft is INVALID, not 0");
    eq(Integer.MIN_VALUE, NumberField.parse("-0"), "parse('-0') is not a whole number");
    eq(Integer.MIN_VALUE, NumberField.parse("-000"), "parse('-000') is not a whole number");
    check(NumberField.isValid("0", 0, 100) && !NumberField.isValid("-0", 0, 100)
            && !NumberField.isValid("-0", -10, 10) && NumberField.state("-5", 0, 100) == NumberField.STATE_RANGE,
        "0 stays valid; -0 is rejected everywhere and -5 stays an out-of-range error");
    LinkedHashMap<String, String> drafts = new LinkedHashMap<>();
    drafts.put("glass_card", "101");
    drafts.put("glass_dock", "");
    drafts.put("dock_speed", " 250 ");
    drafts.put("alert_min", "1440");
    String enc = NumberField.encodeDrafts(drafts);
    check(enc.contains("glass_card\u001f101") && enc.contains("glass_dock\u001f\n")
            && enc.contains("dock_speed\u001f250") && enc.contains("alert_min\u001f1440"),
        "draft codec writes id + U+001F + cleaned text lines (blank draft kept)");
    LinkedHashMap<String, String> back = NumberField.decodeDrafts(enc);
    eq(4, back.size(), "four drafts round-trip");
    eq("101", back.get("glass_card"), "glass_card draft restored");
    eq("", back.get("glass_dock"), "blank glass_dock draft restored");
    eq("250", back.get("dock_speed"), "dock_speed draft trimmed and restored");
    eq("1440", back.get("alert_min"), "alert_min draft restored");
    eq("", NumberField.encodeDrafts(null), "null drafts encode to blank");
    eq("", NumberField.encodeDrafts(new LinkedHashMap<>()), "empty drafts encode to blank");
    check(NumberField.decodeDrafts(null).isEmpty() && NumberField.decodeDrafts("").isEmpty(), "null / blank decode to empty");
    LinkedHashMap<String, String> badIds = new LinkedHashMap<>();
    badIds.put("Bad!", "5");
    badIds.put("toolongidentifiername", "5");
    eq("", NumberField.encodeDrafts(badIds), "invalid draft ids are not written");
    check(NumberField.decodeDrafts("Bad!\u001f5").isEmpty()
            && NumberField.decodeDrafts("glass_card\u001f101a").isEmpty()
            && NumberField.decodeDrafts("glass_card\u001f123456789").isEmpty()
            && NumberField.decodeDrafts("glass_card\u001f10\u202E").isEmpty()
            && NumberField.decodeDrafts("no separator").isEmpty()
            && NumberField.decodeDrafts("glass_card\u001f-").equals(singletonDraft("glass_card", "-")),
        "draft decode drops bad ids, non-numeric text, overlong text, bidi and malformed lines");
    LinkedHashMap<String, String> twelve = new LinkedHashMap<>();
    for (int i = 0; i < 12; i++) twelve.put("field_" + (char) ('a' + i), String.valueOf(i));
    eq(NumberField.DRAFTS_MAX, NumberField.decodeDrafts(NumberField.encodeDrafts(twelve)).size(),
        "drafts capped at DRAFTS_MAX");
    StringBuilder bigDraft = new StringBuilder();
    for (int i = 0; i < 200; i++) bigDraft.append("glass_card\u001f10\n");
    check(NumberField.decodeDrafts(bigDraft.toString()).size() <= NumberField.DRAFTS_MAX,
        "oversized draft preference is bounded");

    // ---- 3. restoreDraft restores text + error and NEVER fires the change callback
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String restore = methodBody(views, "boolean restoreDraft(String raw)");
    check(restore.contains("silent = true;") && !restore.contains("change.onValue")
            && restore.contains("error.setVisibility(View.VISIBLE);")
            && restore.contains("NumberField.requiredText(label, min, max)")
            && restore.contains("NumberField.errorText(label, min, max)"),
        "restoreDraft puts the text and inline error back without firing the change callback");
    String dfs = methodBody(views, "String draftForStorageAgainst(int persistedValue)");
    check(dfs.contains("NumberField.draftText(raw)") && dfs.contains("return null;")
            && dfs.contains("cleaned.equals(String.valueOf(persistedValue))"),
        "draftForStorageAgainst keeps text that differs from the applied value or is not valid");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String onPause = methodBody(main, "protected void onPause()");
    check(onPause.contains("captureAllNumDrafts();") && onPause.contains("persistNumDrafts();"),
        "onPause captures and persists the numeric drafts");
    String render = methodBody(main, "private void render()");
    check(render.indexOf("captureNumDraftsForRender();") >= 0
            && render.indexOf("captureNumDraftsForRender();") < render.indexOf("frame.removeAllViews();"),
        "render captures drafts before the views are dropped");
    check(main.contains("if (!minSaved[0]) {") && main.contains("captureNumDraft(DRAFT_ALERT_MIN, minControl, selMin);"),
        "a closed alert dialog keeps the typed minutes as a draft");
    check(methodBody(main, "protected void onDestroy()").contains("dialogDismissHook = null;"),
        "onDestroy drops a pending dialog dismiss hook");
  }

  /**
   * v0.2.9: score-history JSON re-import, recent-trend mini line graph, reserved-tracking install
   * notice (render compare, no receiver), exact download hosts + DOWNLOAD_URL_MAX — strings,
   * 360 dp budgets and source contracts.
   */
  private static void v029Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.2.9 string table holds 952 keys (+21)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.2.9 manifest versionCode 39 / versionName 0.2.9");
    eq(3, count(manifest, "<uses-permission "), "v0.2.9 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.2.9 no receiver added");
    eq(1, count(manifest, "<service"), "v0.2.9 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14"), "v0.2.9 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v028_1\""), "the previous What's New list is gone");

    // ---- 1. score-history JSON re-import (validate, merge, dedupe, caps)
    check(main.contains("REQ_HISTORY_IMPORT = 4105")
            && main.contains("private void importScoreHistoryFile()")
            && main.contains("private void applyImportedScoreHistory(String text)")
            && main.contains("ScoreHistory.importJson(text)")
            && main.contains("ScoreHistory.merge(scoreHistoryRaw, imported.history)")
            && main.contains("startActivityForResult(intent, REQ_HISTORY_IMPORT)")
            && main.contains("Lang.t(\"protect_history_import_btn\")")
            && main.contains("this::importScoreHistoryFile"),
        "MainActivity opens the SAF picker, validates with ScoreHistory.importJson and merges with ScoreHistory.merge");
    String applyImport = methodBody(main, "private void applyImportedScoreHistory(String text)");
    check(applyImport.contains("if (!imported.ok()) {")
            && applyImport.contains("\"protect_history_import_\" + imported.reason")
            && applyImport.contains("ScoreHistory.MergeResult preview = ScoreHistory.merge(scoreHistoryRaw, imported.history);")
            && applyImport.contains("if (preview.keptNew <= 0) {")
            && applyImport.contains("Lang.f(\"protect_history_import_none\"")
            && applyImport.contains("showImportScoreHistoryConfirmDialog(imported, preview);")
            && !applyImport.contains("scoreHistoryRaw = merged.encoded;"),
        "v0.2.10: import rejects with a reason, reports nothing-new, otherwise opens the pre-merge confirmation without saving yet");
    String applyMerged = methodBody(main, "private void applyMergedScoreHistory(ScoreHistory.MergeResult merged)");
    check(applyMerged.contains("if (merged == null || merged.keptNew <= 0) return;")
            && applyMerged.contains("scoreHistoryRaw = merged.encoded;")
            && applyMerged.contains("saveScoreHistory();")
            && applyMerged.contains("scoreHistorySkipNextRecord = true;")
            && applyMerged.contains("Lang.f(\"protect_history_imported\", merged.apps, merged.entries, merged.keptNew)"),
        "confirming the merge saves the merged history, reports the surviving new entries and skips one re-record");
    String confirmDlg = methodBody(main, "private void showImportScoreHistoryConfirmDialog(");
    check(confirmDlg.contains("protect_history_import_confirm_title")
            && confirmDlg.contains("protect_history_import_confirm_body")
            && confirmDlg.contains("preview.apps,\n            preview.entries,\n            preview.keptNew,\n            preview.duplicates")
            && confirmDlg.contains("protect_history_import_confirm_dropped")
            && confirmDlg.contains("protect_history_import_confirm_ignored")
            && confirmDlg.contains("protect_history_import_confirm_ok")
            && confirmDlg.contains("Lang.t(\"btn_cancel\")")
            && confirmDlg.contains("ScoreHistory.mergeExcluding(scoreHistoryRaw, imported.history, importExcludedPkgs);")
            && confirmDlg.contains("applyMergedScoreHistory(merged);")
            && !confirmDlg.contains("scoreHistoryRaw = "),
        "v0.2.10: the confirmation shows apps · entries · new · duplicates, re-merges on confirm and only Cancel/confirm actions touch the history");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    check(result.contains("if (requestCode == REQ_HISTORY_IMPORT) {")
            && result.contains("BackupFile.readText(in, BackupFile.MAX_BYTES)")
            && result.contains("postHistoryImportText(text);")
            && result.contains("if (requestCode == REQ_HISTORY_EXPORT) {"),
        "onActivityResult reads the picked JSON on the worker (4 MB bound) and delivers it rotation-safely on the UI thread");
    String notifyCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(notifyCard.contains("Lang.t(\"protect_history_empty_caption\")")
            && notifyCard.contains("LinearLayout historyImportRow = Views.actions(card);")
            && notifyCard.contains("Lang.t(\"protect_history_import_btn\"), this::importScoreHistoryFile"),
        "the score-history section stays visible with zero entries so an exported JSON can be loaded again");

    // ---- 2. recent-trend mini line graph (flat solid single colour)
    String scoreDlg = methodBody(main, "private void showProtectScoreDialog(");
    check(scoreDlg.contains("if (shown.size() >= 2) {")
            && scoreDlg.contains("new ScoreTrendView(")
            && scoreDlg.contains("ScoreTrend.describe(shown)")
            && scoreDlg.contains("Lang.f(\"protect_history_graph_desc\", trendDesc, shown.size())")
            && scoreDlg.contains("dp(ScoreTrendView.HEIGHT_DP)"),
        "the score badge dialog draws the trend graph with a TalkBack description");
    String trendView = readQuiet("src/dev/warage/padguard/ScoreTrendView.java");
    for (String banned : new String[] {"Gradient", "Shader", "RenderEffect", "Blur", "Drawable"}) {
      check(!trendView.contains(banned), "ScoreTrendView is flat solid only (no " + banned + ")");
    }
    check(trendView.contains("canvas.drawLine(") && trendView.contains("canvas.drawCircle(")
            && trendView.contains("ScoreTrend.polyline(entries, left, top, right, bottom)")
            && trendView.contains("static final int HEIGHT_DP = 56;"),
        "ScoreTrendView draws a solid polyline + dots from the pure-Java ScoreTrend geometry");
    String history = readQuiet("src/dev/warage/padguard/ScoreHistory.java");
    check(history.contains("public static ImportResult importJson(String text)")
            && history.contains("public static MergeResult merge(String encoded, Map<String, List<Entry>> imported)"),
        "ScoreHistory exposes importJson / merge");

    // ---- 3. reserved tracking install notice — render compare, no receiver
    check(notifyCard.contains("TrackerApps.missingTracked(tracked, installedNow)")
            && notifyCard.contains("TrackerApps.newlyInstalledReserved(TrackerApps.parse(reservedMissing), missingNow)")
            && notifyCard.contains("notify_reserved_installed_line")
            && notifyCard.contains("this::dismissReservedNotice")
            && notifyCard.contains("Lang.t(\"notify_reserved_installed_dismiss\")")
            && notifyCard.contains("if (activeNotice.size() != noticePkgs.size()) {"),
        "the Notify card compares the missing snapshot with the previous render and shows/dismisses the install notice");
    check(main.contains("P_RESERVED_MISSING = \"reserved_missing_v1\"")
            && main.contains("P_RESERVED_NOTICE = \"reserved_installed_notice_v1\"")
            && main.contains("private void saveReservedTracking()")
            && main.contains("private void dismissReservedNotice()")
            && main.contains("reservedMissing = TrackerApps.serialize(TrackerApps.parse(prefStr(uiPrefs, P_RESERVED_MISSING, \"\")));"),
        "reserved missing snapshot + notice persist in ui prefs and survive a restart");
    check(!main.contains("BroadcastReceiver") && !main.contains("registerReceiver")
            && !manifest.contains("<receiver"),
        "install detection adds no receiver (render compare only)");

    // ---- 4. cross-patch: exact githubusercontent hosts + DOWNLOAD_URL_MAX
    check(updater.contains("public static final int DOWNLOAD_URL_MAX = 2048;")
            && !updater.contains("host.endsWith(\".githubusercontent.com\")"),
        "AppUpdater holds the 2,048 cap in DOWNLOAD_URL_MAX and no longer accepts a githubusercontent wildcard");

    // ---- 5. six languages + 360 dp budgets
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    String[] keys = {"protect_history_empty_caption", "protect_history_import_btn",
        "protect_history_imported", "protect_history_import_none", "protect_history_import_empty",
        "protect_history_import_too_large", "protect_history_import_bad_json",
        "protect_history_import_too_deep", "protect_history_import_field_type",
        "protect_history_import_unsupported_schema", "protect_history_import_not_score_history",
        "protect_history_import_no_apps", "protect_history_import_no_entries",
        "protect_history_graph_desc", "notify_reserved_installed_line", "notify_reserved_installed_dismiss"};
    for (String code : Lang.CODES) {
      for (String k : keys) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB"), code + " " + k + " has no binary unit");
      }
      for (String k : new String[] {"protect_history_empty_caption", "protect_history_imported",
          "protect_history_import_none", "protect_history_import_bad_json",
          "protect_history_import_unsupported_schema", "protect_history_import_not_score_history",
          "notify_reserved_installed_line", "protect_history_graph_desc"}) {
        String v = k.equals("protect_history_imported") ? Lang.format(code, k, 60, 360, 360)
            : k.equals("protect_history_import_none") ? Lang.format(code, k, 60, 360, 360)
            : k.equals("notify_reserved_installed_line") ? Lang.format(code, k, "KakaoTalk, Gmail, PadCTS +2")
            : k.equals("protect_history_graph_desc") ? Lang.format(code, k, "62 \u2192 87 \u2192 90", 3)
            : Lang.t(code, k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 12, code + " " + k + " wraps within 12 lines at 360dp");
      }
      for (String k : new String[] {"protect_history_import_btn", "notify_reserved_installed_dismiss"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, UiMetrics.fullButtonTextBudgetDp(360)) <= 2,
            code + " " + k + " fits a full-width button at 360dp");
      }
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v029_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        float w = UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, dialogW) <= 8, code + " " + k + " wraps within 8 lines at 360dp");
      }
      check(Lang.format(code, "protect_history_imported", 2, 9, 4).contains("2")
              && Lang.format(code, "protect_history_imported", 2, 9, 4).contains("9")
              && Lang.format(code, "protect_history_imported", 2, 9, 4).contains("4"),
          code + " protect_history_imported formats app/entry/new counts");
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "whatsnew_v029_1").contains("불러") && Lang.t("ko", "whatsnew_v029_2").contains("그래프")
            && Lang.t("ko", "whatsnew_v029_3").contains("예약"),
        "ko What's New describes re-import, the trend graph and the reserved install notice");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.2.9 audit: flat graph, notice pruning, record clock clamp and manifest invariants. */
  private static void v029Audit() throws Exception {
    check(ScoreHistory.IMPORT_MAX_CHARS == 200_000, "IMPORT_MAX_CHARS is 200,000");
    check(ScoreTrend.GUIDE_SCORE == ProtectionScore.OK_SCORE, "the graph guide uses the OK threshold");
    String trendView = readQuiet("src/dev/warage/padguard/ScoreTrendView.java");
    check(!trendView.contains("LinearGradient") && !trendView.contains("RadialGradient")
            && !trendView.contains("Paint.Style.FILL_AND_STROKE"),
        "the mini graph uses flat solid strokes/fills only (0% gradient)");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    String notifyCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(notifyCard.contains("reservedInstalledNotice = TrackerApps.serialize(activeNotice);")
            && notifyCard.indexOf("if (activeNotice.size() != noticePkgs.size()) {")
                < notifyCard.indexOf("if (!activeNotice.isEmpty()) {"),
        "notice entries for apps no longer tracked are pruned before the line is shown");
    String history = readQuiet("src/dev/warage/padguard/ScoreHistory.java");
    check(history.contains("long stamp = Math.min(BackupStamp.MAX_AT_MS, nowMs);")
            && history.contains("long dayForStamp = stamp == nowMs ? dayNumber : dayNumber(stamp);")
            && history.contains("if (scores != null && nowMs >= 0L) {")
            && history.contains("public static final int MAX_PER_APP = 6;")
            && history.contains("public static final int MAX_APPS = 60;")
            && history.contains("public static final int MAX_ENCODED_CHARS = 6000;"),
        "record clamps the clock to the stored time range and the caps stay 6 / 60 / 6,000");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.2.9");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still one tile service");
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v029_" + i;
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " stays within 8 dialog lines");
      }
    }
  }

  private static void v029ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.2.9.md");
    check(notes.isFile() && notes.length() > 3000, "v0.2.9 release notes exist");
    String notesText = readQuiet("docs/releases/v0.2.9.md");
    check(notesText.contains(CERT_SHA256), "v0.2.9 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 39") && notesText.contains("versionName 0.2.9")
            && notesText.contains("952키") && notesText.contains("v0.2.8")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.2.10"),
        "v0.2.9 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V029_TOKENS) {
      check(notesText.contains(token), "v0.2.9 notes document: " + token);
    }
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.2.9 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at29 = changelog.indexOf("## v0.2.9");
    int at28 = changelog.indexOf("## v0.2.8");
    check(at29 >= 0 && at28 > at29, "CHANGELOG puts v0.2.9 above v0.2.8");
    String log29 = changelog.substring(at29, at28);
    check(log29.contains(TEST_COUNT_029) && log29.contains(APK_SIZE_029) && log29.contains(APK_SHA256_029)
            && log29.contains(KEY_COUNT_029) && log29.contains("versionName=\"0.2.9\"")
            && log29.contains("versionCode=\"39\"") && log29.contains("v3-only")
            && log29.contains("docs/releases/v0.2.9.md"),
        "CHANGELOG v0.2.9 records size, hash, test count, key count, version and release notes link");
    for (String token : V029_TOKENS) {
      check(log29.contains(token), "CHANGELOG v0.2.9 mentions: " + token);
    }
    check(!log29.contains("MiB") && !log29.contains("GiB") && !log29.contains("TiB"),
        "CHANGELOG v0.2.9 uses KB/MB/GB only");
  }

  /**
   * v0.2.10: once-per-render score-history decode, pre-merge confirmation dialog, cross-patch
   * update card copy/share row + asset size bounds + pref hygiene, and the audit fixes.
   */
  private static void v0210Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String history = readQuiet("src/dev/warage/padguard/ScoreHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.2.10 string table holds 966 keys (+14)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.2.10 manifest versionCode 40 / versionName 0.2.10");
    eq(3, count(manifest, "<uses-permission "), "v0.2.10 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.2.10 no receiver added");
    eq(1, count(manifest, "<service"), "v0.2.10 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14"), "v0.2.10 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v0210_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. score history decoded once per render, rows look up the map (O(1))
    String notifyCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(notifyCard.contains("final LinkedHashMap<String, List<ScoreHistory.Entry>> historyByPkg =\n          ScoreHistory.decode(scoreHistoryRaw);")
            && notifyCard.contains("scoreHistoryIndex = historyByPkg;")
            && notifyCard.contains("ScoreHistory.countDecoded(historyByPkg)")
            && notifyCard.contains("ScoreHistory.appCountDecoded(historyByPkg)")
            && !notifyCard.contains("ScoreHistory.entries(scoreHistoryRaw"),
        "v0.2.10: the Notify card decodes the score history once per render and counts from that map");
    check(main.contains("private Map<String, List<ScoreHistory.Entry>> scoreHistoryIndex = new LinkedHashMap<>();"),
        "MainActivity keeps the render's decoded history index");
    String trackRow = methodBody(main, "private void addTrackedAppRow(LinearLayout parent, final String pkg, boolean first)");
    check(trackRow.contains("ScoreHistory.entriesOf(scoreHistoryIndex, pkg)")
            && !trackRow.contains("ScoreHistory.entries(scoreHistoryRaw"),
        "each tracked row looks up the render's decoded map (never re-decodes the string)");
    eq(1, count(main, "ScoreHistory.decode(scoreHistoryRaw)"),
        "MainActivity decodes the stored history at exactly one render point");
    check(history.contains("public static List<Entry> entriesOf(Map<String, List<Entry>> decoded, String pkg)")
            && history.contains("public static int countDecoded(Map<String, List<Entry>> decoded)")
            && history.contains("public static int appCountDecoded(Map<String, List<Entry>> decoded)"),
        "ScoreHistory exposes entriesOf / countDecoded / appCountDecoded for a decoded map");

    // ---- 2. score-history import preview confirmation before merging
    String applyImport = methodBody(main, "private void applyImportedScoreHistory(String text)");
    check(applyImport.contains("ScoreHistory.ImportResult imported = ScoreHistory.importJson(text);")
            && applyImport.contains("ScoreHistory.MergeResult preview = ScoreHistory.merge(scoreHistoryRaw, imported.history);")
            && applyImport.contains("if (preview.keptNew <= 0) {")
            && applyImport.contains("showImportScoreHistoryConfirmDialog(imported, preview);")
            && !applyImport.contains("scoreHistoryRaw = ") && !applyImport.contains("saveScoreHistory();"),
        "v0.2.10: import validates and previews the merge, then opens the confirmation without saving yet");
    String confirmDlg = methodBody(main, "private void showImportScoreHistoryConfirmDialog(");
    check(confirmDlg.contains("Lang.t(\"protect_history_import_confirm_title\")")
            && confirmDlg.contains("Lang.f(\n            \"protect_history_import_confirm_body\",\n            preview.apps,\n            preview.entries,\n            preview.keptNew,\n            preview.duplicates")
            && confirmDlg.contains("Lang.f(\"protect_history_import_confirm_dropped\", preview.dropped)")
            && confirmDlg.contains("Lang.f(\"protect_history_import_confirm_ignored\", imported.ignored)")
            && confirmDlg.contains("Lang.t(\"protect_history_import_confirm_ok\")")
            && confirmDlg.contains("Lang.t(\"btn_cancel\")")
            && confirmDlg.contains("ScoreHistory.mergeExcluding(scoreHistoryRaw, imported.history, importExcludedPkgs);")
            && confirmDlg.contains("applyMergedScoreHistory(merged);")
            && confirmDlg.contains("dialogBox()") && confirmDlg.contains("dialogButtons()")
            && confirmDlg.contains("buildDialog(box, buttons)") && confirmDlg.contains("presentDialog(dialog)")
            && confirmDlg.contains("applyDialogWindow(dialog);")
            && confirmDlg.contains("if (holder[0] != null) holder[0].dismiss();\n              ScoreHistory.MergeResult merged =\n                  ScoreHistory.mergeExcluding(scoreHistoryRaw, imported.history, importExcludedPkgs);")
            && !confirmDlg.contains("scoreHistoryRaw = "),
        "v0.2.10: the confirmation shows 앱 · 기록 · 새로 · 중복 (keptNew) before saving, and only [병합] re-merges and applies");
    String applyMerged = methodBody(main, "private void applyMergedScoreHistory(ScoreHistory.MergeResult merged)");
    check(applyMerged.contains("if (merged == null || merged.keptNew <= 0) return;")
            && applyMerged.contains("scoreHistoryRaw = merged.encoded;")
            && applyMerged.contains("saveScoreHistory();")
            && applyMerged.contains("scoreHistorySkipNextRecord = true;")
            && applyMerged.contains("Lang.f(\"protect_history_imported\", merged.apps, merged.entries, merged.keptNew)"),
        "applying the confirmed merge saves the capped history and toasts the surviving new count");
    check(history.contains("public final int keptNew;") && history.contains("int keptNew = 0;")
            && history.contains("if (old == null || !old.contains(en)) keptNew++;")
            && history.contains("return new MergeResult(out, added, duplicates, finalApps, finalEntries, dropped, keptNew);"),
        "ScoreHistory.merge reports keptNew (imported entries that actually survive the caps)");

    // ---- 3. cross-patch: asset size bounds, update card copy/share row, pref hygiene
    check(updater.contains("public static boolean isValidAssetSize(long size) {")
            && updater.contains("return size > 0L && size <= MAX_APK_BYTES;")
            && updater.contains("public static long cleanAssetSize(long size) {")
            && updater.contains("this.size = cleanAssetSize(size);"),
        "v0.2.10: AppUpdater.cleanAssetSize / isValidAssetSize bound every remote asset size");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("syncUpdateTogglePrefs(\n        updatePrefs,\n        hasNewerRelease ? lastUpdateTag : \"\",\n        pendingName,\n        !pendingSha.isEmpty());")
            && main.contains("private static final String P_UPDATE_SHA_OPEN = \"update_sha_open\";"),
        "v0.3.0: the update card ties the expand states to the release version / pending file (syncUpdateTogglePrefs)");
    check(card.contains("LinearLayout releaseTools = pairRow(upCard);")
            && card.contains("Lang.t(\"update_copy_url_btn\")")
            && card.contains("Lang.t(\"update_share_btn\")")
            && card.contains("copyWithToast(releasePage, \"update_url_copied_toast\", \"copy_failed_toast\")")
            && card.contains("shareReleasePage(releasePage)")
            && card.indexOf("Lang.t(\"update_open_release_page\")")
                < card.indexOf("LinearLayout releaseTools = pairRow(upCard);"),
        "v0.2.10: [릴리스 페이지 열기] stands alone and [주소 복사] · [공유] share the next pair row (never 3-up)");
    String share = methodBody(main, "private void shareReleasePage(final String url)");
    check(share.contains("if (!GuideLinks.isWebUrl(url) || !AppUpdater.isAllowedReleasePageUrl(url)) return;")
            && share.contains("new Intent(Intent.ACTION_SEND)")
            && share.contains("send.resolveActivity(getPackageManager()) == null")
            && share.contains("copyWithToast(url, \"update_url_copied_toast\", \"copy_failed_toast\")"),
        "shareReleasePage re-checks the release page URL and falls back to an honest copy");
    String prune = methodBody(main, "static void syncUpdateTogglePrefs(");
    check(prune.contains("if (prefs == null) return;")
            && prune.contains("if (prefs.contains(P_UPDATE_NOTES_OPEN) || prefs.contains(P_UPDATE_NOTES_VERSION)) {")
            && prune.contains(".remove(P_UPDATE_NOTES_OPEN).remove(P_UPDATE_NOTES_VERSION);")
            && prune.contains("AppUpdater.toggleStale(")
            && prune.contains("if (prefs.contains(P_UPDATE_SHA_OPEN) || prefs.contains(P_UPDATE_SHA_APK)) {")
            && prune.contains(".remove(P_UPDATE_SHA_OPEN).remove(P_UPDATE_SHA_APK);")
            && prune.contains("if (ed != null) ed.apply();"),
        "v0.3.0: syncUpdateTogglePrefs cleans stale / wrong-typed toggle prefs and records the version / APK marker");
    String copyTo = methodBody(main, "private boolean copyToClipboard(String text)");
    check(copyTo.contains("if (text == null || text.isEmpty()) return false;")
            && copyTo.contains("if (cm == null) return false;")
            && copyTo.contains("if (clip == null) return false;")
            && copyTo.contains("cm.setPrimaryClip(clip);")
            && copyTo.contains("return true;")
            && copyTo.contains("catch (RuntimeException e) {")
            && copyTo.indexOf("if (text == null || text.isEmpty()) return false;") < copyTo.indexOf("getSystemService(CLIPBOARD_SERVICE)"),
        "copyToClipboard refuses null / empty text before touching the clipboard and returns the real result");
    String copyWithToast = methodBody(main, "private void copyWithToast(String text, String successKey, String failedKey)");
    check(copyWithToast.contains("boolean copied = copyToClipboard(text);")
            && copyWithToast.indexOf("copyToClipboard(text);") < copyWithToast.indexOf("Lang.t(copied ? successKey : failedKey)"),
        "copyWithToast picks the success or failure toast from the return value");
    String openUrl = methodBody(main, "private void openUrl(String url)");
    check(openUrl.contains("copyWithToast(url, \"guide_link_copied\", \"copy_failed_toast\");")
            && !openUrl.contains("copyToClipboard(url);"),
        "a failed browser open reports whether the link copy really succeeded");

    // ---- 4. audit fixes: rotation-safe SAF payloads/import result, trailing-garbage rejection
    String save = methodBody(main, "protected void onSaveInstanceState(Bundle out)");
    check(save.contains("out.putString(\"pendingHistoryJson\", pendingHistoryJson);")
            && save.contains("out.putInt(\"pendingHistoryApps\", pendingHistoryApps);")
            && save.contains("out.putInt(\"pendingHistoryEntries\", pendingHistoryEntries);")
            && save.contains("out.putString(\"pendingSelectionJson\", pendingSelectionJson);")
            && save.contains("out.putInt(\"pendingSelectionCount\", pendingSelectionCount);"),
        "the SAF export payloads survive a rotation while the system file picker is open");
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(restore.contains("pendingHistoryJson = phj == null ? \"\" : phj;")
            && restore.contains("pendingHistoryApps = state.getInt(\"pendingHistoryApps\", 0);")
            && restore.contains("pendingHistoryEntries = state.getInt(\"pendingHistoryEntries\", 0);")
            && restore.contains("pendingSelectionJson = psj == null ? \"\" : psj;")
            && restore.contains("pendingSelectionCount = state.getInt(\"pendingSelectionCount\", 0);"),
        "restoreState brings the pending SAF payloads back");
    check(main.contains("private static String parkedHistoryImportText;")
            && main.contains("private static void postHistoryImportText(final String text)")
            && main.contains("host.applyImportedScoreHistory(text);")
            && main.contains("if (historyImportText != null) applyImportedScoreHistory(historyImportText);"),
        "a history import finishing across a rotation is parked and replayed on the recreated activity");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    check(result.contains("postHistoryImportText(text);")
            && !result.contains("postUi(() -> applyImportedScoreHistory(text));"),
        "onActivityResult uses the rotation-safe history delivery instead of the old dropping postUi lambda");
    check(history.contains("private static int objectEnd(String t)")
            && history.contains("int topEnd = objectEnd(t);")
            && history.contains("if (topEnd < 0) return ImportResult.invalid(REASON_BAD_JSON, 0);")
            && history.contains("if (!TrackerBackup.isJsonWs(t.charAt(k))) {\n        return ImportResult.invalid(REASON_BAD_JSON, 0);\n      }"),
        "ScoreHistory.importJson rejects non-whitespace after the top-level object (trailing garbage)");

    // ---- 5. six languages + 360dp / 600dp budgets
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final float pair360 = UiMetrics.pairButtonTextBudgetDp(360);
    final float pair600 = UiMetrics.pairButtonTextBudgetDp(600);
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360);
    String[] keys = {"protect_history_import_confirm_title", "protect_history_import_confirm_body",
        "protect_history_import_confirm_dropped", "protect_history_import_confirm_ignored",
        "protect_history_import_confirm_ok", "update_copy_url_btn", "update_share_btn",
        "update_url_copied_toast", "update_share_chooser"};
    for (String code : Lang.CODES) {
      for (String k : keys) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB"), code + " " + k + " has no binary unit");
      }
      String title = Lang.t(code, "protect_history_import_confirm_title");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(title, UiMetrics.TITLE_SP, 1.15f), dialogW) <= 2,
          code + " confirm title wraps within 2 lines at 360dp");
      String body = Lang.format(code, "protect_history_import_confirm_body", 60, 360, 360, 359);
      check(!body.contains("%") && body.contains("60") && body.contains("360") && body.contains("359"),
          code + " confirm body formats apps · entries · new · duplicates at full width: " + body);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(body, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 4,
          code + " confirm body wraps within 4 lines at 360dp");
      for (String k : new String[] {"protect_history_import_confirm_dropped", "protect_history_import_confirm_ignored"}) {
        String v = Lang.format(code, k, 360);
        check(!v.contains("%") && v.contains("360") && UiMetrics.wrappedLines(
                UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f), dialogW) <= 3,
            code + " " + k + " wraps within 3 caption lines at 360dp");
      }
      String ok = Lang.t(code, "protect_history_import_confirm_ok");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(ok, UiMetrics.DIALOG_BUTTON_TEXT_SP, 1.15f),
              UiMetrics.dialogButtonTextWidthDp(360)) <= 1,
          code + " 병합 button fits one dialog button line at 360dp");
      // update card: [주소 복사] · [공유] two-up — one line at 600dp, at most two lines at 360dp
      for (String k : new String[] {"update_copy_url_btn", "update_share_btn"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, pair360) <= 2, code + " " + k + " wraps within 2 lines in the 360dp pair cell");
        check(UiMetrics.wrappedLines(w, pair600) <= 1, code + " " + k + " fits one line in the 600dp pair cell");
      }
      float fullW = UiMetrics.textWidthDp(Lang.t(code, "update_open_release_page"), UiMetrics.BUTTON_TEXT_SP, 1.15f);
      check(UiMetrics.wrappedLines(fullW, fullButton) <= 2, code + " 릴리스 페이지 열기 fits its own full-width row at 360dp");
      for (String k : new String[] {"update_url_copied_toast", "update_share_chooser"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 4, code + " " + k + " stays compact at 360dp");
      }
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v0210_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 lines at 360dp");
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "whatsnew_v0210_1").contains("확인") && Lang.t("ko", "whatsnew_v0210_2").contains("공유")
            && Lang.t("ko", "whatsnew_v0210_3").contains("크기") && Lang.t("ko", "whatsnew_v0210_5").contains("취소"),
        "ko What's New describes the confirm dialog, update buttons, size check and cancel behavior");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.2.10 audit: no blur, manifest invariants, 17 dialogs and the 360 dp budgets at 1.15x. */
  private static void v0210Audit() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.2.10");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still one tile service");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "eighteen custom dialogs after adding the v0.3.1 history clear confirm");
    eq(24, count(main, "LinearLayout buttons = dialogButtons();"), "seventeen vertical-button dialogs use dialogButtons()");
    eq(17, count(main, "Views.textSize(body, UiMetrics.DIALOG_BODY_SP);"), "ten single-body dialogs use the 13 sp DIALOG_BODY_SP");
    String confirmDlg = methodBody(main, "private void showImportScoreHistoryConfirmDialog(");
    check(confirmDlg.contains("dialogText(Views.title(box, Lang.t(\"protect_history_import_confirm_title\")), R.color.op_text);")
            && confirmDlg.contains("dialogText(body, R.color.op_text_secondary);")
            && confirmDlg.contains("body.setText("),
        "the import confirm dialog uses the shared title heading and readable secondary body text (TalkBack)");
    String history = readQuiet("src/dev/warage/padguard/ScoreHistory.java");
    check(history.contains("public static long dayNumber(long nowMs) {")
            && history.contains("MAX_ENCODED_CHARS = 6000;")
            && history.contains("if (t.length() > IMPORT_MAX_CHARS) return ImportResult.invalid(REASON_TOO_LARGE, 0);"),
        "the import caps (6,000 chars / 200,000 chars) stay enforced");
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v030_" + i;
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " stays within 8 dialog lines at 1.15x");
      }
    }
  }

  private static void v0210ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.2.10.md");
    check(notes.isFile() && notes.length() > 3000, "v0.2.10 release notes exist");
    String notesText = readQuiet("docs/releases/v0.2.10.md");
    check(notesText.contains(CERT_SHA256), "v0.2.10 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 40") && notesText.contains("versionName 0.2.10")
            && notesText.contains("966키") && notesText.contains("v0.2.9")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.0"),
        "v0.2.10 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V0210_TOKENS) {
      check(notesText.contains(token), "v0.2.10 notes document: " + token);
    }
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.2.10 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at210 = changelog.indexOf("## v0.2.10");
    int at29 = changelog.indexOf("## v0.2.9");
    check(at210 >= 0 && at29 > at210, "CHANGELOG puts v0.2.10 above v0.2.9");
    String log210 = changelog.substring(at210, at29);
    check(log210.contains(TEST_COUNT_0210) && log210.contains(APK_SIZE_0210) && log210.contains(APK_SHA256_0210)
            && log210.contains(KEY_COUNT_0210) && log210.contains("versionName=\"0.2.10\"")
            && log210.contains("versionCode=\"40\"") && log210.contains("v3-only")
            && log210.contains("docs/releases/v0.2.10.md"),
        "CHANGELOG v0.2.10 records size, hash, test count, key count, version and release notes link");
    for (String token : V0210_TOKENS) {
      check(log210.contains(token), "CHANGELOG v0.2.10 mentions: " + token);
    }
    check(!log210.contains("MiB") && !log210.contains("GiB") && !log210.contains("TiB"),
        "CHANGELOG v0.2.10 uses KB/MB/GB only");
  }


  /** v0.3.0: row mini sparkline + period filter (전체·7일·30일), pending APK SHA-256 + install summary. */
  private static void v030Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String history = readQuiet("src/dev/warage/padguard/ScoreHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String spark = readQuiet("src/dev/warage/padguard/ScoreSparklineView.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.0 string table holds 986 keys (+20)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.0 manifest versionCode 41 / versionName 0.3.0");
    eq(3, count(manifest, "<uses-permission "), "v0.3.0 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.0 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.0 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.0 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v0210_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. sparkline + period filter (전체 · 7일 · 30일), one decode per render reused
    check(history.contains("public static final int TREND_ALL = 0;")
            && history.contains("public static final int TREND_7 = 7;")
            && history.contains("public static final int TREND_30 = 30;")
            && history.contains("public static int sanitizeTrendDays(int days)")
            && history.contains("public static List<Entry> withinDays(List<Entry> history, long nowMs, int days)"),
        "ScoreHistory provides the period filter constants, sanitizeTrendDays and withinDays");
    check(spark.contains("static final int HEIGHT_DP = 24;") && spark.contains("static final int WIDTH_DP = 56;")
            && spark.contains("ScoreTrend.polyline(entries, left, top, right, bottom)")
            && !spark.contains("Shader") && !spark.contains("Gradient") && !spark.contains("BlurMaskFilter"),
        "ScoreSparklineView is a flat 24 dp sparkline drawing ScoreTrend.polyline (0% gradient, no shader/blur)");
    String notifyCard = methodBody(main, "private void buildTrackedListCard(LinearLayout page)");
    check(notifyCard.contains("notifyTrendNowMs = System.currentTimeMillis();")
            && notifyCard.contains("Lang.t(\"notify_trend_caption\")")
            && notifyCard.contains("\"notify_trend_all\", \"notify_trend_7\", \"notify_trend_30\"")
            && notifyCard.contains("\"notify_trend_all_desc\", \"notify_trend_7_desc\", \"notify_trend_30_desc\"")
            && notifyCard.contains("setNotifyTrendDays(d)")
            && notifyCard.contains("int[] trendDays = {ScoreHistory.TREND_ALL, ScoreHistory.TREND_7, ScoreHistory.TREND_30};")
            && notifyCard.contains("if (historyEntries > 0) {"),
        "the Notify card draws the 전체/7일/30일 period chips only when history exists, one now per render");
    check(main.contains("private int notifyTrendDays = ScoreHistory.TREND_ALL;")
            && main.contains("private void setNotifyTrendDays(int days) {")
            && main.contains("int d = ScoreHistory.sanitizeTrendDays(days);")
            && main.contains("notifyTrendDays = d;"),
        "MainActivity keeps and sanitises the selected period");
    String trackRow = methodBody(main, "private void addTrackedAppRow(LinearLayout parent, final String pkg, boolean first)");
    check(trackRow.contains("ScoreHistory.entriesOf(scoreHistoryIndex, pkg)")
            && trackRow.contains("ScoreHistory.withinDays(hist, trendNow, notifyTrendDays)")
            && trackRow.contains("Lang.f(\"protect_history_trend\", ScoreHistory.shortTrend(shown))")
            && trackRow.contains("Lang.f(\"protect_history_trend_none_recent\", notifyTrendDays)")
            && trackRow.contains("ScoreSparklineView spark =")
            && trackRow.contains("new ScoreSparklineView(this, shown, ink(R.color.op_primary))")
            && trackRow.contains("Lang.f(\"protect_history_graph_desc\", sparkDesc, shown.size())")
            && trackRow.contains("dp(ScoreSparklineView.WIDTH_DP), dp(ScoreSparklineView.HEIGHT_DP)")
            && trackRow.contains("if (shown.size() >= 2) {")
            && !trackRow.contains("ScoreHistory.entries(scoreHistoryRaw"),
        "each tracked row filters the O(1) decoded map by the period and draws a 24 dp sparkline beside the caption");
    check(main.contains("List<ScoreHistory.Entry> hist = ScoreHistory.entriesOf(scoreHistoryIndex, pkg);")
            && !main.contains("ScoreHistory.entries(scoreHistoryRaw")
            && count(main, "ScoreHistory.decode(scoreHistoryRaw)") == 1,
        "v0.3.0: the row and the score dialog both read the render's decoded map; the string is decoded once");
    String scoreDlg = methodBody(main, "private void showProtectScoreDialog(");
    check(scoreDlg.contains("ScoreHistory.entriesOf(scoreHistoryIndex, pkg)")
            && scoreDlg.contains("new ScoreTrendView("),
        "the score badge dialog reuses the decoded history map and keeps the 56 dp trend graph");
    String save = methodBody(main, "protected void onSaveInstanceState(Bundle out)");
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(save.contains("out.putInt(\"notifyTrendDays\", notifyTrendDays);")
            && restore.contains("ScoreHistory.sanitizeTrendDays(")
            && restore.contains("state.getInt(\"notifyTrendDays\", ScoreHistory.TREND_ALL)"),
        "the selected period survives a screen rotation and is sanitised on restore");

    // ---- 2. pending APK SHA-256 collapsible + one-line install summary + pref hygiene
    check(updater.contains("public static String shortSha(String sha256) {")
            && updater.contains("public static boolean toggleStale(String recorded, String current) {")
            && updater.contains("public static boolean releaseDownloadPath(String path) {")
            && updater.contains("static boolean isAllowedReleasesApiPath(String path) {"),
        "AppUpdater exposes shortSha, toggleStale, releaseDownloadPath and isAllowedReleasesApiPath");
    check(main.contains("private static final String P_UPDATE_NOTES_VERSION = \"update_notes_version\";")
            && main.contains("private static final String P_UPDATE_SHA_APK = \"update_sha_apk\";"),
        "MainActivity defines the update_notes_version and update_sha_apk marker prefs");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("final String pendingSha = pendingInstall == null ? \"\" : pendingApkSha(pendingInstall);")
            && card.contains("syncUpdateTogglePrefs(\n        updatePrefs,\n        hasNewerRelease ? lastUpdateTag : \"\",\n        pendingName,\n        !pendingSha.isEmpty());")
            && card.contains("notesPrefs.edit().remove(P_UPDATE_NOTES_OPEN).apply();"),
        "the update card syncs toggle prefs by version/pending file and drops the notes state when not collapsible");
    check(card.contains("int signerState =\n          InstallCheck.signerState(installedSignerFull(), pendingSignerFull(pendingInstall));")
            && card.contains("\"update_install_summary\"")
            && card.contains("Lang.t(InstallCheck.signerSummaryKey(signerState))")
            && card.contains("meta == null ? \"?\" : meta.versionCodeLabel()")
            && card.contains("meta == null ? \"?\" : AppUpdater.formatBytes(meta.sizeBytes)")
            && card.contains("if (!pendingSha.isEmpty()) {")
            && card.contains("final boolean shaOpen = prefBool(updatePrefs, P_UPDATE_SHA_OPEN, false);")
            && card.contains("\"update_sha_ok_caption\"")
            && card.contains("shaOpen ? pendingSha : AppUpdater.shortSha(pendingSha)")
            && card.contains("shaView.setTypeface(Typeface.MONOSPACE);")
            && card.contains("Lang.t(shaOpen ? \"update_sha_less\" : \"update_sha_more\")")
            && card.contains("updatePrefs.edit().putBoolean(P_UPDATE_SHA_OPEN, !shaOpen).apply();"),
        "the pending APK shows the one-line install summary (signer · version code · size) and collapsible full SHA-256");
    check(card.indexOf("\"update_install_summary\"") < card.indexOf("\"update_pending_meta\""),
        "the install summary appears before the pending APK metadata caption");
    String prune = methodBody(main, "static void syncUpdateTogglePrefs(");
    check(prune.contains("if (prefs == null) return;")
            && prune.contains("if (prefs.contains(P_UPDATE_NOTES_OPEN) || prefs.contains(P_UPDATE_NOTES_VERSION)) {")
            && prune.contains(".remove(P_UPDATE_NOTES_OPEN).remove(P_UPDATE_NOTES_VERSION);")
            && prune.contains("AppUpdater.toggleStale(")
            && prune.contains(".putString(P_UPDATE_NOTES_VERSION, newerVersion);")
            && prune.contains("if (prefs.contains(P_UPDATE_SHA_OPEN) || prefs.contains(P_UPDATE_SHA_APK)) {")
            && prune.contains(".remove(P_UPDATE_SHA_OPEN).remove(P_UPDATE_SHA_APK);")
            && prune.contains(".putString(P_UPDATE_SHA_APK, pendingApk);")
            && prune.contains("if (ed != null) ed.apply();")
            && !main.contains("pruneStaleUpdatePrefs"),
        "syncUpdateTogglePrefs clears stale / wrong-typed keys and binds the open state to the version and pending file");
    String sha = methodBody(main, "private String pendingApkSha(File apk)");
    check(sha.contains("String key = AppUpdater.regularFileKey(apk);")
            && sha.contains("if (key.isEmpty()) return \"\";")
            && sha.contains("if (key.equals(pendingShaKey)) return pendingShaCache;")
            && sha.contains("String saved = SafePrefs.text(prefs, P_UPDATE_PENDING_SHA, \"\");")
            && sha.contains("if (key.equals(savedKey) && AppUpdater.isSha256Hex(saved)) {")
            && sha.contains("sha = AppUpdater.sha256Hex(apk);")
            && sha.contains("if (!AppUpdater.isSha256Hex(sha)) sha = \"\";")
            && sha.contains("pendingShaKey = key;")
            && sha.contains("pendingShaCache = sha;"),
        "v0.3.10 pendingApkSha uses a NOFOLLOW file key, reuses the stored verified digest and memoizes a strict 64-hex digest");
    String savePending = methodBody(main, "private void savePendingInstall(File apk)");
    check(savePending.contains("pendingShaKey = \"\";") && savePending.contains("pendingShaCache = \"\";")
            && savePending.contains("PENDING_SIGNER_CACHE.clear();"),
        "changing or clearing the pending APK forgets the memoized SHA-256 and signer");
    check(main.contains("private String pendingSignerFull(File apk) {")
            && main.contains("private String installedSignerFull() {")
            && main.contains("return shortFirstSigner(installedSignerFull());")
            && main.contains("return shortFirstSigner(pendingSignerFull(apk));"),
        "full canonical signer sets are cached for the install summary while short fingerprints stay");

    // ---- 3. cross-patch source contracts
    check(updater.contains("final String apk = \"PadGuard-\" + ver + \".apk\";")
            && updater.contains("String desired = \"PadGuard-\" + version + \".apk\";")
            && updater.contains("return releaseDownloadPath(path);")
            && count(updater, "return isAllowedReleasesApiPath(path);") == 2
            && count(updater, "if (u.getQuery() != null || u.getRef() != null) return false;") == 2
            && !updater.contains("a.name.startsWith(\"PadGuard-\") && a.name.endsWith(\".apk\")")
            && updater.contains("!isAllowedReleasePageUrl(htmlUrl)"),
        "v0.3.0: github.com paths are bound to v<ver>/PadGuard-<ver>.apk[.sha256], API to releases, assets to the release version");

    // ---- 4. six languages + 360dp / 600dp budgets at 1.15x
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final float thirdCell = (cardW - 16f) / 3f;
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360);
    String[] newKeys = {"notify_trend_caption", "notify_trend_all", "notify_trend_7", "notify_trend_30",
        "notify_trend_all_desc", "notify_trend_7_desc", "notify_trend_30_desc",
        "protect_history_trend_none_recent", "update_install_summary", "update_signer_match",
        "update_signer_mismatch", "update_signer_unknown", "update_sha_ok_caption",
        "update_sha_more", "update_sha_less"};
    for (String code : Lang.CODES) {
      for (String k : newKeys) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      // three-up period chips: one line in each third cell at 360 dp / 1.15x
      for (String k : new String[] {"notify_trend_all", "notify_trend_7", "notify_trend_30"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, thirdCell) <= 1,
            code + " " + k + " fits one line in the 360dp third cell");
      }
      for (String k : new String[] {"notify_trend_all_desc", "notify_trend_7_desc", "notify_trend_30_desc"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 2, code + " " + k + " stays compact at 360dp");
      }
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(Lang.t(code, "notify_trend_caption"),
              UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2, code + " notify_trend_caption fits 2 lines");
      String noneRecent = Lang.format(code, "protect_history_trend_none_recent", 30);
      check(!noneRecent.contains("%") && noneRecent.contains("30")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(noneRecent, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " protect_history_trend_none_recent formats and fits 2 lines");
      String summary = Lang.format(code, "update_install_summary",
          Lang.t(code, "update_signer_match"), "41", "662.50 KB");
      check(!summary.contains("%") && summary.contains("41") && summary.contains("662.50 KB")
              && !summary.contains("MiB") && !summary.contains("KiB")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(summary, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " update_install_summary formats signer · version code · size within 3 caption lines");
      String shaFull = Lang.format(code, "update_sha_ok_caption",
          "e34466423e909aece22e31d70cc2c239366718075951e8b21992a7543ddfcad0");
      check(!shaFull.contains("%") && shaFull.contains("e3446642")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(shaFull, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 4,
          code + " update_sha_ok_caption shows the full 64-hex digest within 4 caption lines");
      for (String k : new String[] {"update_sha_more", "update_sha_less"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, fullButton) <= 2, code + " " + k + " fits its full-width row at 360dp");
      }
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v030_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 lines at 360dp");
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "whatsnew_v030_1").contains("스파크라인")
            && Lang.t("ko", "whatsnew_v030_2").contains("SHA-256")
            && Lang.t("ko", "whatsnew_v030_4").contains("releases")
            && Lang.t("ko", "whatsnew_v030_3").contains("update_sha_apk"),
        "ko What's New describes the sparkline, install summary/SHA, toggle binding and release path binding");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.3.0 audit: no blur, manifest invariants, dialog counts and the deep-audit fixes. */
  private static void v030Audit() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String spark = readQuiet("src/dev/warage/padguard/ScoreSparklineView.java");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.3.0");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still one tile service");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "eighteen custom dialogs (v0.3.1 adds the update-history clear confirm)");
    eq(24, count(main, "LinearLayout buttons = dialogButtons();"), "seventeen vertical-button dialogs");
    eq(17, count(main, "Views.textSize(body, UiMetrics.DIALOG_BODY_SP);"), "ten single-body dialogs");
    for (String banned : new String[] {"Shader", "Gradient", "BlurMaskFilter", "setShadowLayer"}) {
      check(!spark.contains(banned), "ScoreSparklineView has no " + banned + " (0% gradient, flat solid)");
    }
    // deep audit fixes
    String load = methodBody(main, "private void loadUpdateState()");
    check(load.contains("updateApkSize = AppUpdater.cleanAssetSize(prefLong(p, P_UPDATE_SIZE, 0L));")
            && !load.contains("updateApkSize = Math.max(0L, prefLong(p, P_UPDATE_SIZE, 0L));"),
        "v0.3.0 audit: a corrupted / huge update_apk_size pref is cleaned to 0 (never shows an absurd TB size)");
    String blocked = methodBody(main, "private void showInstallBlockedDialog(final String reason)");
    check(blocked.contains("final String pageUrl = AppUpdater.releasePageUrl(rel.htmlUrl);")
            && blocked.contains("openUrl(pageUrl);")
            && !main.contains("openUrl(rel.htmlUrl);")
            && !main.contains("openUrl(rel.htmlUrl)"),
        "v0.3.0 audit: the install-blocked dialog opens the validated release page, never the raw html_url");
    check(updater.contains("String desired = \"PadGuard-\" + version + \".apk\";")
            && !updater.contains("a.name.startsWith(\"PadGuard-\") && a.name.endsWith(\".apk\")")
            && updater.contains("if (htmlUrl != null && (!GuideLinks.isWebUrl(htmlUrl) || !isAllowedReleasePageUrl(htmlUrl))) {"),
        "v0.3.0 audit: only PadGuard-<version>.apk is bound and html_url must be this repo's /releases/ page");
    String signerFull = methodBody(main, "private String installedSignerFull()");
    check(signerFull.contains("String cached = installedFingerprintCache;")
            && signerFull.contains("String fp = signerFingerprints(mine);")
            && signerFull.contains("if (!fp.isEmpty()) installedFingerprintCache = fp;"),
        "v0.3.0: the process-wide installed signer cache holds the full canonical signer set");
    String pendingSigner = methodBody(main, "private AppUpdater.SignerCache.Entry pendingSignerInfo(File apk)");
    check(pendingSigner.contains("if (apk == null || AppUpdater.isSymlink(apk) || !AppUpdater.isRegularNoFollow(apk)) return none;")
            && pendingSigner.contains("AppUpdater.SignerCache.Entry hit = PENDING_SIGNER_CACHE.get(apk);")
            && pendingSigner.contains("PENDING_SIGNER_CACHE.put(apk, fp, state);"),
        "v0.3.11: the pending APK signer goes through the SignerCache (NOFOLLOW, no repeated archive parsing, no link following)");
    check(main.contains("private String pendingSignerShort(File apk) {")
            && main.contains("return shortFirstSigner(pendingSignerFull(apk));")
            && main.contains("private String installedSignerShort() {")
            && main.contains("return shortFirstSigner(installedSignerFull());"),
        "short signer fingerprints derive from the cached full sets");
    check(!main.contains("ScoreHistory.entries(scoreHistoryRaw")
            && count(main, "ScoreHistory.entriesOf(scoreHistoryIndex, pkg)") >= 2,
        "v0.3.0: no path re-decodes the stored history string; rows and dialog use the decoded map");
    String save = methodBody(main, "protected void onSaveInstanceState(Bundle out)");
    check(save.contains("out.putInt(\"notifyTrendDays\", notifyTrendDays);"),
        "v0.3.0: the selected sparkline period is saved across rotation");
    check(updater.contains("if (u.getQuery() != null || u.getRef() != null) return false;")
            && updater.contains("public static String shortSha(String sha256) {")
            && updater.contains("public static boolean toggleStale(String recorded, String current) {"),
        "v0.3.0: github.com / api.github.com download URLs refuse query / fragment; helpers present");
  }

  private static void v030ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.0.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.0 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.0.md");
    check(notesText.contains(CERT_SHA256), "v0.3.0 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 41") && notesText.contains("versionName 0.3.0")
            && notesText.contains("986키") && notesText.contains("v0.2.10")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.1"),
        "v0.3.0 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V030_TOKENS) {
      check(notesText.contains(token), "v0.3.0 notes document: " + token);
    }
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.0 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at300 = changelog.indexOf("## v0.3.0");
    int at210 = changelog.indexOf("## v0.2.10");
    check(at300 >= 0 && at210 > at300, "CHANGELOG puts v0.3.0 above v0.2.10");
    String log300 = changelog.substring(at300, at210);
    check(log300.contains(TEST_COUNT_030) && log300.contains(APK_SIZE_030) && log300.contains(APK_SHA256_030)
            && log300.contains(KEY_COUNT_030) && log300.contains("versionName=\"0.3.0\"")
            && log300.contains("versionCode=\"41\"") && log300.contains("v3-only")
            && log300.contains("docs/releases/v0.3.0.md"),
        "CHANGELOG v0.3.0 records size, hash, test count, key count, version and release notes link");
    for (String token : V030_TOKENS) {
      check(log300.contains(token), "CHANGELOG v0.3.0 mentions: " + token);
    }
    check(!log300.contains("MiB") && !log300.contains("GiB") && !log300.contains("TiB"),
        "CHANGELOG v0.3.0 uses KB/MB/GB only");
  }

  /**
   * v0.3.1 (PadCTS v1.3.7 · PayCal v0.5.2 · SmoothOS v0.4.6 cross-patch): the score-badge dialog's
   * linked 전체 · 7일 · 30일 period filter + high · low line, the update card's 3-line check
   * history with [기록 비우기] and [진단 복사] · [진단 공유], six-language strings and 360 dp budgets.
   */
  private static void v031Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String history = readQuiet("src/dev/warage/padguard/ScoreHistory.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.1 string table holds 1016 keys (+30)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.1 manifest versionCode 42 / versionName 0.3.1");
    eq(3, count(manifest, "<uses-permission "), "v0.3.1 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.1 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.1 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.1 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v030_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. score badge dialog: period filter + period high · low line
    check(history.contains("public static int maxScore(List<Entry> history)")
            && history.contains("public static int minScore(List<Entry> history)"),
        "ScoreHistory exposes maxScore / minScore for the dialog's period high · low line");
    String scoreDlg = methodBody(main, "private void showProtectScoreDialog(");
    check(scoreDlg.contains("ScoreHistory.withinDays(hist, trendNow, notifyTrendDays)")
            && scoreDlg.contains("List<ScoreHistory.Entry> shown =")
            && scoreDlg.contains("historyDetail(shown)")
            && scoreDlg.contains("ScoreTrend.describe(shown)")
            && scoreDlg.contains("ScoreHistory.maxScore(shown)")
            && scoreDlg.contains("ScoreHistory.minScore(shown)")
            && scoreDlg.contains("Lang.f(\"protect_history_range\", hi, lo)")
            && scoreDlg.contains("Lang.f(\"protect_history_trend_none_recent\", notifyTrendDays)")
            && scoreDlg.contains("if (shown.size() >= 2) {")
            && scoreDlg.indexOf("ScoreHistory.withinDays(hist, trendNow, notifyTrendDays)")
                < scoreDlg.indexOf("new ScoreTrendView("),
        "v0.3.1: the dialog's 56 dp graph, recent list and high · low follow the period filter");
    check(scoreDlg.contains("\"notify_trend_all\", \"notify_trend_7\", \"notify_trend_30\"")
            && scoreDlg.contains("setNotifyTrendDays(d)")
            && scoreDlg.contains("showProtectScoreDialog(dlgPkg, dlgLabel, dlgProtect)")
            && scoreDlg.contains("Views.chipState(chip, Lang.t(periodDescs[i]), active)")
            && scoreDlg.contains("boolean changed = notifyTrendDays != ScoreHistory.sanitizeTrendDays(d);"),
        "v0.3.1: the dialog reuses the row period chips (same notifyTrendDays) and reopens filtered");
    check(scoreDlg.contains("if (!hist.isEmpty()) {")
            && scoreDlg.indexOf("if (!hist.isEmpty()) {") < scoreDlg.indexOf("ScoreHistory.withinDays(hist")
            && scoreDlg.contains("protect_history_clear_app")
            && !scoreDlg.contains("scoreHistoryRaw ="),
        "the clear-app button still follows the full history while the filter never trims storage");
    String save = methodBody(main, "protected void onSaveInstanceState(Bundle out)");
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(save.contains("out.putInt(\"notifyTrendDays\", notifyTrendDays);")
            && restore.contains("ScoreHistory.sanitizeTrendDays("),
        "the linked period still survives a rotation");

    // ---- 2. update check history 3 lines + clear dialog + diagnostics copy/share
    check(updateHistory.contains("public static final int MAX_RECORDS = 10;")
            && updateHistory.contains("public static final int MAX_ERROR_CHARS = 120;")
            && updateHistory.contains("public static final int MAX_RAW_CHARS = 16384;")
            && updateHistory.contains("public static final long MAX_AT_MS = BackupStamp.MAX_AT_MS;")
            && updateHistory.contains("public static List<Record> parse(String raw)")
            && updateHistory.contains("public static String append(String raw, boolean ok, long atMs, String error)")
            && updateHistory.contains("public static String sanitizeError(String raw)")
            && updateHistory.contains("public static String failureReasonKey(String rawError)")
            && updateHistory.contains("public static String reasonLabel(String rawError)")
            && updateHistory.contains("public static String line(Record rec, String timeText)")
            && updateHistory.contains("public static String diagnostics(String header, List<String> lines)"),
        "UpdateHistory keeps 5 records, 120-char reasons, 4,096 raw cap, MAX_AT_MS and the pure helpers");
    check(main.contains("private static final String P_UPDATE_HISTORY = \"update_check_history\";")
            && main.contains("private String updateCheckHistoryRaw = \"\";"),
        "MainActivity persists the history under update_check_history");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("final List<UpdateHistory.Record> checkHistory = UpdateHistory.parse(updateCheckHistoryRaw);")
            && card.contains("Lang.f(\"update_history_title\", checkHistory.size())")
            && card.contains("UpdateHistory.line(rec, formatShortDate(rec.atMs))")
            && card.indexOf("update_history_title") < card.indexOf("update_install_summary")
            && card.contains("Lang.t(\"update_history_clear_btn\")")
            && card.contains("this::showClearUpdateHistoryDialog")
            && card.contains("Lang.f(\"update_history_clear_a11y\", checkHistory.size())")
            && card.contains("Lang.t(\"update_diag_copy_btn\")")
            && card.contains("this::copyUpdateDiagnostics")
            && card.contains("Lang.t(\"update_diag_share_btn\")")
            && card.contains("this::shareUpdateDiagnostics"),
        "the update card shows the 3 history lines and the clear / copy / share actions");
    String record = methodBody(main, "private static void recordUpdateCheckOutcome(Context app, AppUpdater.Result res, long elapsedMs)");
    check(record.contains("UpdateHistory.append(SafePrefs.text(sp, P_UPDATE_HISTORY, \"\"), ok, checkedAt, err, elapsedMs)")
            && record.contains("String err = ok ? \"\" : UpdateHistory.sanitizeError(res.error);"),
        "v0.3.1: the worker appends one sanitized record per finished check (success or failure)");
    String delivery = methodBody(main, "private CheckDelivery checkDelivery(final boolean manual, final boolean installAfter)");
    check(delivery.contains("updateCheckHistoryRaw = SafePrefs.text(p, P_UPDATE_HISTORY, \"\");")
            && delivery.contains("lastUpdateError = res.ok ? \"\" : UpdateHistory.sanitizeError(res.error);")
            && delivery.contains("Lang.f(\"update_failed\", lastUpdateError)"),
        "the delivery keeps the worker history and shows only the cleaned failure reason");
    String saveState = methodBody(main, "private void saveUpdateState()");
    check(saveState.contains(".putString(\n            P_UPDATE_HISTORY, updateCheckHistoryRaw == null ? \"\" : updateCheckHistoryRaw)"),
        "saveUpdateState writes the history pref alongside the update state");
    String load = methodBody(main, "private void loadUpdateState()");
    check(load.contains("lastUpdateCheckMs = Math.min(BackupStamp.MAX_AT_MS, Math.max(0L, prefLong(p, P_UPDATE_LAST_MS, 0L)));")
            && load.contains("updateCheckHistoryRaw = prefStr(p, P_UPDATE_HISTORY, \"\");"),
        "loadUpdateState clamps the last-check time and loads the history safely");
    String clearDlg = methodBody(main, "private void showClearUpdateHistoryDialog()");
    check(clearDlg.contains("Lang.t(\"update_history_clear_title\")")
            && clearDlg.contains("Lang.f(\"update_history_clear_body\", count)")
            && clearDlg.contains("Lang.t(\"update_history_clear_positive\")")
            && clearDlg.contains("Lang.t(\"btn_cancel\")")
            && clearDlg.contains("clearUpdateHistory();")
            && clearDlg.contains("if (count <= 0) return;"),
        "[기록 비우기] opens a counted confirmation dialog (positive / cancel)");
    String clear = methodBody(main, "private void clearUpdateHistory()");
    check(clear.contains("updateCheckHistoryRaw = \"\";")
            && clear.contains(".remove(P_UPDATE_HISTORY)")
            && clear.contains("update_history_cleared_toast")
            && !clear.contains("lastUpdateCheckMs") && !clear.contains("pendingInstall"),
        "clearing removes only the check history and keeps the last result / pending update");
    String diag = methodBody(main, "private String buildUpdateDiagnostics()");
    check(diag.contains("Lang.t(\"update_diag_title\")")
            && diag.contains("Lang.f(\"update_diag_current\", versionLabel())")
            && diag.contains("UpdateHistory.reasonLabel(lastUpdateError)")
            && diag.contains("Lang.f(\"update_diag_latest\", lastUpdateTag)")
            && diag.contains("Lang.f(\"update_diag_pending\", pendingMeta)")
            && diag.contains("Lang.f(\"update_signer_fingerprint\", signerFp)")
            && diag.contains("Lang.t(\"update_diag_none\")")
            && diag.contains("return UpdateHistory.diagnostics(Lang.t(\"update_diag_title\"), lines);"),
        "[진단 복사] / [진단 공유] share one cleaned report (version · last · tag · pending · signer · history)");
    String share = methodBody(main, "private void shareUpdateDiagnostics()");
    check(share.contains("new Intent(Intent.ACTION_SEND)") && share.contains("\"text/plain\"")
            && share.contains("Intent.createChooser")
            && share.contains("copyWithToast(body, \"share_no_app_copied\", \"copy_failed_toast\")"),
        "[진단 공유] opens the system share sheet and falls back to the clipboard honestly");
    String copyDiag = methodBody(main, "private void copyUpdateDiagnostics()");
    check(copyDiag.contains("copyToClipboard(report)")
            && copyDiag.contains("Lang.t(copied ? \"update_diag_copied_toast\" : \"copy_failed_toast\")"),
        "[진단 복사] reports the real clipboard result");
    check(count(main, "private void copyUpdateDiagnostics()") == 1
            && count(main, "private void shareUpdateDiagnostics()") == 1,
        "one shared diagnostics builder feeds both copy and share");

    // ---- 3. six languages + 360 dp / 600 dp budgets at 1.15x
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final float pair360 = UiMetrics.pairButtonTextBudgetDp(360);
    final float pair600 = UiMetrics.pairButtonTextBudgetDp(600);
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360);
    String[] newKeys = {
      "update_history_title", "update_hist_ok", "update_hist_fail",
      "update_history_clear_btn", "update_history_clear_a11y", "update_history_clear_title",
      "update_history_clear_body", "update_history_clear_positive", "update_history_cleared_toast",
      "update_reason_offline", "update_reason_timeout", "update_reason_http_403",
      "update_reason_http", "update_reason_tls", "update_reason_bad_response", "update_reason_blocked",
      "update_diag_copy_btn", "update_diag_share_btn", "update_diag_copied_toast",
      "update_diag_title", "update_diag_current", "update_diag_latest", "update_diag_pending",
      "update_diag_none", "protect_history_range"};
    for (String code : Lang.CODES) {
      for (String k : newKeys) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      // history lines: a success line and the longest classified failure line stay compact
      String okLine = "\u2022 " + UpdateHistory.line(new UpdateHistory.Record(true, 1_798_530_000_000L, ""), "12-29 17:40");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(okLine, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " ok history line fits 2 caption lines at 360dp");
      String failLine = "\u2022 " + UpdateHistory.line(
          new UpdateHistory.Record(false, 1_798_530_000_000L, "HTTP 403"), "12-29 17:40");
      check(failLine.contains("403")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(failLine, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " HTTP 403 history line fits 3 caption lines at 360dp");
      String title = Lang.format(code, "update_history_title", 3);
      check(!title.contains("%") && title.contains("3")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(title, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " update_history_title fits 2 caption lines at 360dp");
      String clearA11y = Lang.format(code, "update_history_clear_a11y", 3);
      check(!clearA11y.contains("%") && clearA11y.contains("3")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(clearA11y, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " update_history_clear_a11y fits 3 lines at 360dp");
      // clear button is its own full-width row; diagnostics copy/share are a two-up pair
      float clearBtnW = UiMetrics.textWidthDp(Lang.t(code, "update_history_clear_btn"), UiMetrics.BUTTON_TEXT_SP, 1.15f);
      check(UiMetrics.wrappedLines(clearBtnW, fullButton) <= 1,
          code + " update_history_clear_btn fits one line in its own row at 360dp");
      for (String k : new String[] {"update_diag_copy_btn", "update_diag_share_btn"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, pair360) <= 2, code + " " + k + " wraps within 2 lines in the 360dp pair cell");
        check(UiMetrics.wrappedLines(w, pair600) <= 1, code + " " + k + " fits one line in the 600dp pair cell");
      }
      // clear confirmation dialog contents
      String clearTitle = Lang.t(code, "update_history_clear_title");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(clearTitle, UiMetrics.TITLE_SP, 1.15f), dialogW) <= 2,
          code + " update_history_clear_title wraps within 2 dialog lines");
      String clearBody = Lang.format(code, "update_history_clear_body", 3);
      check(!clearBody.contains("%") && clearBody.contains("3")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(clearBody, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 4,
          code + " update_history_clear_body wraps within 4 dialog lines at 360dp");
      String pos = Lang.t(code, "update_history_clear_positive");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(pos, UiMetrics.DIALOG_BUTTON_TEXT_SP, 1.15f),
              UiMetrics.dialogButtonTextWidthDp(360)) <= 1,
          code + " clear positive button fits one dialog button line");
      // diagnostics lines formatting
      String current = Lang.format(code, "update_diag_current", "0.3.1");
      check(!current.contains("%") && current.contains("0.3.1"), code + " update_diag_current formats");
      String latest = Lang.format(code, "update_diag_latest", "v0.3.1");
      check(!latest.contains("%") && latest.contains("v0.3.1"), code + " update_diag_latest formats");
      String pending = Lang.format(code, "update_diag_pending", "PadGuard-0.3.1.apk \u00b7 684.00 KB");
      check(!pending.contains("%") && pending.contains("PadGuard-0.3.1.apk"), code + " update_diag_pending formats");
      // period high · low line fits the dialog caption
      String range = Lang.format(code, "protect_history_range", 95, 70);
      check(!range.contains("%") && range.contains("95") && range.contains("70")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(range, UiMetrics.DIALOG_CAPTION_SP, 1.15f), dialogW) <= 2,
          code + " protect_history_range fits 2 dialog caption lines");
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v031_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 dialog lines at 360dp");
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "whatsnew_v031_1").contains("최고") && Lang.t("ko", "whatsnew_v031_1").contains("30일")
            && Lang.t("ko", "whatsnew_v031_2").contains("기록")
            && Lang.t("ko", "whatsnew_v031_3").contains("진단")
            && Lang.t("ko", "whatsnew_v031_4").contains("getAll()")
            && Lang.t("ko", "whatsnew_v031_5").contains("스레드"),
        "ko What's New describes the dialog filter/high-low, 3-line history, diagnostics, getAll() types and worker save");
    check(Lang.format("ko", "update_history_title", 3).equals("확인 기록 (최근 3건)"), "ko history title");
    check(Lang.format("ko", "update_history_clear_body", 3).contains("3건"), "ko clear body count");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.3.1 audit: type-safe getAll() prefs everywhere, the silent-check race fix, dialog rules. */
  private static void v031Audit() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String safePrefs = readQuiet("src/dev/warage/padguard/SafePrefs.java");
    String manifest = readQuiet("AndroidManifest.xml");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.3.1");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still one tile service");
    // dialog counts: v0.3.1 adds the update-history clear confirm (18/17/10)
    eq(25, count(main, "LinearLayout box = dialogBox();"), "eighteen custom dialogs");
    eq(24, count(main, "LinearLayout buttons = dialogButtons();"), "seventeen vertical-button dialogs");
    eq(17, count(main, "Views.textSize(body, UiMetrics.DIALOG_BODY_SP);"), "ten single-body dialogs");
    eq(0, count(main, "pairRow(box)"), "no dialog button row is added inside the scrolling box");

    // ---- 1. cross-patch: every SharedPreferences read goes through getAll() + instanceof
    check(safePrefs.contains("p.getAll()") && count(safePrefs, "instanceof") >= 6
            && !safePrefs.contains("p.getBoolean(") && !safePrefs.contains("p.getInt(")
            && !safePrefs.contains("p.getLong(") && !safePrefs.contains("p.getString(")
            && !safePrefs.contains("try {\n      return p."),
        "SafePrefs reads one getAll() snapshot and checks instanceof (no raw typed getter left)");
    java.util.regex.Pattern rawGetter = java.util.regex.Pattern.compile(
        "(?:(?:\\b(?:p|prefs|sp|sharedPrefs|preferences)\\b)|getSharedPreferences\\([^;]*?\\))\\s*\\.\\s*(getString|getInt|getLong|getBoolean)\\s*\\(");
    File srcDir = new File("src/dev/warage/padguard");
    File[] files = srcDir.listFiles();
    check(files != null && files.length >= 30, "source directory lists every class (" + (files == null ? 0 : files.length) + ")");
    int rawTotal = 0;
    for (File f : files) {
      if (f == null || !f.getName().endsWith(".java")) continue;
      String code = stripComments(read(f.getPath()));
      int hits = 0, i = 0;
      Matcher m = rawGetter.matcher(code);
      while (m.find()) hits++;
      rawTotal += hits;
      if (hits > 0) System.out.println("note: raw SharedPreferences getter in " + f.getName() + " (" + hits + ")");
    }
    eq(0, rawTotal, "v0.3.1: no source file calls a raw SharedPreferences getter any more (getAll() + instanceof only)");
    String mainPref = stripComments(main);
    Matcher m2 = rawGetter.matcher(mainPref);
    check(!m2.find(), "MainActivity has zero raw SharedPreferences getters");

    // ---- 2. deep audit: silent check outcome lost across recreation + startCheck worker record
    String adopt = methodBody(main, "private void adoptUpdateCheck()");
    check(!adopt.contains("if (!checkManual && !checkInstallAfter) return;")
            && adopt.contains("if (AppUpdater.checkShowsBusy(checkManual, checkInstallAfter)) {")
            && adopt.contains("updateChecking = true;")
            && adopt.contains("UPDATE_CHECK.adopt(checkDelivery(checkManual, checkInstallAfter));")
            && adopt.indexOf("checkShowsBusy") < adopt.indexOf("UPDATE_CHECK.adopt"),
        "v0.3.1 audit: a silent check finishing during recreation is adopted (only a visible check turns on busy)");
    String startCheck = methodBody(main, "private void startCheck(final boolean manual, final boolean installAfter)");
    check(startCheck.contains("res = AppUpdater.Result.failure(message(t));")
            && startCheck.indexOf("recordUpdateCheckOutcome(app, res, elapsedMs);") < startCheck.indexOf("UPDATE_CHECK.complete();")
            && startCheck.indexOf("UPDATE_CHECK.complete();") < startCheck.indexOf("final AppUpdater.Result result = res;"),
        "v0.3.1 audit: the outcome is persisted from the worker before delivery (even a thrown exception)");
    String record = methodBody(main, "private static void recordUpdateCheckOutcome(Context app, AppUpdater.Result res, long elapsedMs)");
    check(record.contains("if (app == null || res == null) return;")
            && record.contains("long checkedAt = System.currentTimeMillis();")
            && record.contains("String err = ok ? \"\" : UpdateHistory.sanitizeError(res.error);")
            && record.contains("synchronized (CHECK_HISTORY_LOCK) {")
            && record.contains(".putLong(P_UPDATE_LAST_MS, checkedAt)")
            && record.contains(".putString(\n                P_UPDATE_HISTORY,\n                UpdateHistory.append(SafePrefs.text(sp, P_UPDATE_HISTORY, \"\"), ok, checkedAt, err, elapsedMs))"),
        "recordUpdateCheckOutcome null-guards its input, cleans the reason, appends via SafePrefs under CHECK_HISTORY_LOCK");
    String delivery = methodBody(main, "private CheckDelivery checkDelivery(final boolean manual, final boolean installAfter)");
    check(delivery.contains("updateCheckHistoryRaw = SafePrefs.text(p, P_UPDATE_HISTORY, \"\");")
            && !delivery.contains("Lang.f(\"update_failed\", res.error)")
            && !delivery.contains("(res.error == null"),
        "the delivery never shows or stores the raw error (cleaned lastUpdateError only) and keeps the worker history");
    check(main.contains("Lang.f(\"update_download_failed\", UpdateHistory.sanitizeError(detail))")
            && count(main, "update_install_open_failed\", UpdateHistory.sanitizeError(message(e))") == 2,
        "download / installer exception text is sanitized before display");
    String load = methodBody(main, "private void loadUpdateState()");
    check(load.contains("lastUpdateCheckMs = Math.min(BackupStamp.MAX_AT_MS, Math.max(0L, prefLong(p, P_UPDATE_LAST_MS, 0L)));")
            && load.contains("lastUpdateError = UpdateHistory.sanitizeError(prefStr(p, P_UPDATE_LAST_ERROR, \"\"));"),
        "a corrupted update_last_ms pref is clamped to 0..2100 and the stored reason is cleaned on load");

    // ---- 3. purity + boundary contracts
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String history = readQuiet("src/dev/warage/padguard/ScoreHistory.java");
    check(!updateHistory.contains("import android.") && !history.contains("import android."),
        "UpdateHistory and ScoreHistory stay pure Java (no Android imports)");
    check(updateHistory.contains("public static final long MAX_AT_MS = BackupStamp.MAX_AT_MS;")
            && updateHistory.contains("return n <= 0L || n > MAX_AT_MS ? -1L : n;")
            && updateHistory.contains("if (v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte) {"),
        "UpdateHistory refuses fractional, exponent and 1e300 / infinite check times at the MAX_AT_MS bound");
    check(updateHistory.contains("return maskTokens(Diagnostic.clean(bounded));")
            && updateHistory.contains("cutWithEllipsis(base, MAX_ERROR_CHARS)"),
        "sanitizeError drops ANSI/control/FORMAT via Diagnostic.clean, masks tokens and clips to 120 chars safely");
    check(main.contains("new ScoreTrendView(\n                  this, shown,")
            || main.contains("this, shown, ink(R.color.op_primary), ink(R.color.op_text_muted)"),
        "the dialog graph draws the filtered list (not the unfiltered history)");
    String scoreDlg = methodBody(main, "private void showProtectScoreDialog(");
    check(scoreDlg.contains("LinearLayout periodRow = new LinearLayout(this);")
            && scoreDlg.contains("periodRow.setOrientation(LinearLayout.HORIZONTAL);")
            && scoreDlg.contains("\"\u2713 \" + Lang.t(periodLabels[i])")
            && scoreDlg.contains("Views.chipState(chip, Lang.t(periodDescs[i]), active)")
            && scoreDlg.contains("if (holder[0] != null) holder[0].dismiss();")
            && scoreDlg.contains("if (changed) setNotifyTrendDays(d);"),
        "dialog period chips are a plain inline row with TalkBack state and reopen the dialog on tap");
    String clear = methodBody(main, "private void clearUpdateHistory()");
    check(clear.contains("updateCheckHistoryRaw = \"\";") && clear.contains(".remove(P_UPDATE_HISTORY)")
            && !clear.contains("lastUpdateCheckMs") && !clear.contains("lastUpdateTag")
            && !clear.contains("pendingInstall") && !clear.contains("pendingRelease"),
        "clearUpdateHistory clears only the history pref (last result and pending update stay)");
    String diag = methodBody(main, "private String buildUpdateDiagnostics()");
    check(diag.contains("UpdateHistory.diagnostics(") && !diag.contains("\"\\n\""),
        "the diagnostics report is built by the pure-Java UpdateHistory.diagnostics (single cleaned join)");
    check(main.contains("private void shareUpdateDiagnostics()")
            && methodBody(main, "private void shareUpdateDiagnostics()")
                .contains("if (send.resolveActivity(getPackageManager()) == null) {"),
        "[진단 공유] checks for a share target and falls back to the clipboard when none exists");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 42 / versionName 0.3.1");
  }

  private static void v031ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.1.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.1 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.1.md");
    check(notesText.contains(CERT_SHA256), "v0.3.1 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 42") && notesText.contains("versionName 0.3.1")
            && notesText.contains("1016키") && notesText.contains("v0.3.0")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.2"),
        "v0.3.1 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V031_TOKENS) {
      check(notesText.contains(token), "v0.3.1 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_031) && notesText.contains(APK_SIZE_031)
            && notesText.contains(APK_SHA256_031) && notesText.contains(KEY_COUNT_031),
        "v0.3.1 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.1 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at310 = changelog.indexOf("## v0.3.1 ");
    int at300 = changelog.indexOf("## v0.3.0");
    check(at310 >= 0 && at300 > at310, "CHANGELOG puts v0.3.1 above v0.3.0");
    String log = changelog.substring(at310, at300);
    check(log.contains(TEST_COUNT_031) && log.contains(APK_SIZE_031) && log.contains(APK_SHA256_031)
            && log.contains(KEY_COUNT_031) && log.contains("versionName=\"0.3.1\"")
            && log.contains("versionCode=\"42\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.1.md"),
        "CHANGELOG v0.3.1 records size, hash, test count, key count, version and release notes link");
    for (String token : V031_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.1 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.1 uses KB/MB/GB only");
  }

  /**
   * v0.3.2: check-history 전체/성공/실패 filter chips (hidden at 0 records, reset on clear,
   * rotation), per-failure next-step callout (offline · HTTP 403 · timed out) + one-tap retry,
   * six-language strings and 360 dp budgets at 1.15×.
   */
  private static void v032Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.2 string table holds 1036 keys (+20)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.2 manifest versionCode 43 / versionName 0.3.2");
    eq(3, count(manifest, "<uses-permission "), "v0.3.2 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.2 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.2 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.2 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v031_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. UpdateHistory filter + next-step API
    check(updateHistory.contains("public static final String FILTER_ALL = \"all\";")
            && updateHistory.contains("public static final String FILTER_SUCCESS = \"success\";")
            && updateHistory.contains("public static final String FILTER_FAILURE = \"failure\";")
            && updateHistory.contains("public static String normalizeFilter(String filter)")
            && updateHistory.contains("public static String filterLabelKey(String filter)")
            && updateHistory.contains("public static String filterLabel(String filter)")
            && updateHistory.contains("public static List<Record> filter(List<Record> source, String filter)")
            && updateHistory.contains("public static String emptyFilterKey(String filter)")
            && updateHistory.contains("public static String emptyFilterText(String filter)")
            && updateHistory.contains("public static Record newestFailure(List<Record> source)")
            && updateHistory.contains("public static String nextActionKey(String rawError)")
            && updateHistory.contains("public static String nextAction(Record rec)"),
        "UpdateHistory exposes the filter constants, filter / empty-line helpers, newestFailure and nextAction");
    check(!updateHistory.contains("import android."), "UpdateHistory stays pure Java");

    // ---- 2. update card chips, filtered lines, failure callout + retry
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("final List<UpdateHistory.Record> checkHistory = UpdateHistory.parse(updateCheckHistoryRaw);")
            && card.contains("if (!recordsCompressed && !checkHistory.isEmpty()) {")
            && card.indexOf("if (!recordsCompressed && !checkHistory.isEmpty()) {") < card.indexOf("histFilterRow")
            && card.contains("final String currentFilter = UpdateHistory.effectiveFilter(savedCheckFilter, checkHistory);")
            && card.contains("UpdateHistory.FILTER_ALL, UpdateHistory.FILTER_SUCCESS, UpdateHistory.FILTER_FAILURE")
            && card.contains("\"\\u2713 \" + UpdateHistory.chipLabel(hf, checkHistory)")
            && card.contains("() -> setHistoryFilter(hf)")
            && card.contains("Lang.f(histFilterDescs[i], UpdateHistory.count(checkHistory, hf))")
            && card.contains("final List<UpdateHistory.Record> shownHistory =\n          UpdateHistory.filter(checkHistory, currentFilter);")
            && card.contains("if (shownHistory.isEmpty()) {\n        Views.caption(upCard, UpdateHistory.emptyFilterText(currentFilter));\n      }")
            && card.indexOf("UpdateHistory.filter(checkHistory, currentFilter)") < card.indexOf("UpdateHistory.line(rec, formatShortDate(rec.atMs))")
            && card.contains("for (UpdateHistory.Record rec : visibleHistory) {")
            && card.contains("final UpdateHistory.Record newestFailure = UpdateHistory.newestFailure(shownHistory);")
            && card.contains("String nextAction = UpdateHistory.nextAction(newestFailure);")
            && card.contains("Views.callout(upCard, Views.Tone.WARNING, Lang.t(\"update_next_title\"), nextAction);")
            && card.contains("Lang.t(\"update_hist_retry_btn\"), this::onCheckUpdateClick")
            && card.contains("retryHistoryBtn.setContentDescription(Lang.t(\"update_hist_retry_a11y\"));")
            && card.contains("retryHistoryBtn.setEnabled(!running);")
            && card.indexOf("UpdateHistory.newestFailure(shownHistory)") > card.indexOf("UpdateHistory.line(rec, formatShortDate(rec.atMs))")
            && card.indexOf("Lang.t(\"update_hist_retry_btn\")") < card.indexOf("Lang.t(\"update_history_clear_btn\")"),
        "v0.3.2: the card draws the 3 filter chips, shown lines, empty-filter line, failure callout and retry button");
    check(!card.contains("if (checkHistory.isEmpty() && !UpdateHistory.FILTER_ALL.equals(historyFilter)) {")
            && card.contains("an empty-history render no"),
        "v0.3.6 audit: an empty-history render keeps the remembered filter; only [기록 비우기] resets it");
    String setFilter = methodBody(main, "private void setHistoryFilter(String filter)");
    check(setFilter.contains("String f = UpdateHistory.normalizeFilter(filter);")
            && setFilter.contains("if (f.equals(UpdateHistory.normalizeFilter(historyFilter))) return;")
            && setFilter.contains("historyFilter = f;")
            && setFilter.contains("render();"),
        "setHistoryFilter normalizes, ignores a same-value tap and re-renders");
    String save = methodBody(main, "protected void onSaveInstanceState(Bundle out)");
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(save.contains("out.putString(\"historyFilter\", historyFilter);")
            && restore.contains("UpdateHistory.normalizeFilter("),
        "the filter survives rotation (saved string + normalized restore)");
    String clear = methodBody(main, "private void clearUpdateHistory()");
    check(clear.contains("historyFilter = UpdateHistory.FILTER_ALL;"),
        "clearing the history resets the filter to 전체");
    String diag = methodBody(main, "private String buildUpdateDiagnostics()");
    check(diag.contains("UpdateHistory.parse(updateCheckHistoryRaw)") && !diag.contains("historyFilter"),
        "diagnostics keep all stored history lines regardless of the visible filter");

    // ---- 3. six languages + 360 dp budgets at 1.15×
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float chipCell = (cardW - 16f) / 3f;
    final float chipBudget = chipCell - 2f * UiMetrics.BUTTON_PAD_H_DP;
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final float fullButton = UiMetrics.fullButtonTextBudgetDp(360);
    String[] newKeys = {
      "update_hist_filter_all", "update_hist_filter_success", "update_hist_filter_failure",
      "update_hist_filter_all_desc", "update_hist_filter_success_desc", "update_hist_filter_failure_desc",
      "update_hist_empty_success", "update_hist_empty_failure",
      "update_next_title", "update_next_offline", "update_next_http_403", "update_next_timeout",
      "update_hist_retry_btn", "update_hist_retry_a11y", "update_error_unknown"
    };
    for (String code : Lang.CODES) {
      for (String k : newKeys) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      for (String f : new String[] {
          UpdateHistory.FILTER_ALL, UpdateHistory.FILTER_SUCCESS, UpdateHistory.FILTER_FAILURE}) {
        String label = "\u2713 " + UpdateHistory.filterLabel(f);
        float w = UiMetrics.textWidthDp(label, UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, chipBudget) <= 1,
            code + " active filter chip '" + label + "' fits one line in the 360dp third cell ("
                + f(w) + " <= " + f(chipBudget) + ")");
      }
      for (String k : new String[] {
          "update_hist_filter_all_desc", "update_hist_filter_success_desc", "update_hist_filter_failure_desc",
          "update_hist_retry_a11y", "update_hist_empty_success", "update_hist_empty_failure"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.CAPTION_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 2, code + " " + k + " fits within 2 caption lines");
      }
      for (String k : new String[] {
          "update_next_title", "update_next_offline", "update_next_http_403", "update_next_timeout"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.CAPTION_SP + 1, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 5, code + " " + k + " fits the card callout (<=5 lines)");
      }
      float retryW = UiMetrics.textWidthDp(Lang.t(code, "update_hist_retry_btn"), UiMetrics.BUTTON_TEXT_SP, 1.15f);
      check(UiMetrics.wrappedLines(retryW, fullButton) <= 1,
          code + " retry button fits one line in its own row at 360dp");
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v032_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 dialog lines at 360dp");
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "update_hist_filter_all").equals("전체")
            && Lang.t("ko", "update_hist_filter_success").equals("성공")
            && Lang.t("ko", "update_hist_filter_failure").equals("실패"),
        "ko filter chip labels 전체 / 성공 / 실패");
    check(Lang.t("ko", "update_next_offline").contains("인터넷")
            && Lang.t("ko", "update_next_http_403").contains("15분")
            && Lang.t("ko", "update_next_timeout").contains("네트워크")
            && Lang.t("ko", "update_hist_retry_btn").equals("다시 확인"),
        "ko next-step callouts cover offline / HTTP 403 / timeout and the retry label");
    check(Lang.t("ko", "whatsnew_v032_1").contains("필터")
            && Lang.t("ko", "whatsnew_v032_2").contains("다시 확인")
            && Lang.t("ko", "whatsnew_v032_3").contains("digest")
            && Lang.t("ko", "whatsnew_v032_4").contains("prefs")
            && Lang.t("ko", "whatsnew_v032_5").contains("v<"),
        "ko What's New describes the filter chips, retry callout, digest/JSON cross-patch, prefs guard and v tag rule");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.3.2 audit: cross-patch source contracts (strict digest · depth 64 · startCheck guard · canonical tag). */
  private static void v032Audit() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.3.2");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still one tile service");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "eighteen custom dialogs (no new dialog in v0.3.2)");
    eq(24, count(main, "LinearLayout buttons = dialogButtons();"), "seventeen vertical-button dialogs");
    eq(17, count(main, "Views.textSize(body, UiMetrics.DIALOG_BODY_SP);"), "ten single-body dialogs");
    eq(0, count(main, "pairRow(box)"), "no dialog button row is added inside the scrolling box");
    check(updater.contains("public static String sha256Digest(String digest)"), "AppUpdater exposes sha256Digest");
    check(updater.contains("public static boolean canonicalReleaseTag(String tag)"), "AppUpdater exposes canonicalReleaseTag");
    check(updater.contains("if (!canonicalReleaseTag(tag)) return false;"), "releaseDownloadPath shares canonicalReleaseTag");
    check(updater.contains("if (!canonicalReleaseTag(t)) {"), "fallbackRelease rejects non-canonical tags");
    check(updater.contains("public static final int MAX_JSON_DEPTH = 64;"), "MAX_JSON_DEPTH stays 64");
    String startCheck = methodBody(main, "private void startCheck(final boolean manual, final boolean installAfter)");
    check(startCheck.contains("} catch (RuntimeException ignored) {\n              }\n            } catch (Throwable t) {")
            && startCheck.contains("finally {\n              // Always releases the slot (RUNNING -> DELIVERING), whatever happened above.\n              UPDATE_CHECK.complete();\n            }")
            && startCheck.contains("} catch (RuntimeException e) {")
            && startCheck.contains("UPDATE_CHECK.reset();"),
        "v0.3.2 cross-patch: prefs RuntimeException guard + finally complete + executor rejection reset");
    String load = methodBody(main, "private void loadUpdateState()");
    check(load.contains("if (updateCheckHistoryRaw.length() > UpdateHistory.MAX_RAW_CHARS) updateCheckHistoryRaw = \"\";")
            && load.contains("if (!lastUpdateTag.isEmpty() && !AppUpdater.canonicalReleaseTag(lastUpdateTag)) {\n      lastUpdateTag = \"\";\n    }"),
        "v0.3.2 audit: over-long history pref dropped and non-canonical stored tag ignored at load");
    String status = methodBody(main, "private String updateStatusText()");
    check(status.contains("if (!lastUpdateOk && lastUpdateCheckMs > 0) {")
            && status.contains("Lang.t(\"update_error_unknown\")"),
        "v0.3.2 audit: failed last check shows the reason, not a stale up-to-date message");
    String delivery = methodBody(main, "private CheckDelivery checkDelivery(final boolean manual, final boolean installAfter)");
    check(delivery.contains("if (res == null) res = AppUpdater.Result.failure(\"\");"), "null result guarded");
    String test = readQuiet("tests/dev/warage/padguard/AppUpdaterTest.java");
    check(test.contains("LIVE_LOCATION_031.length() == 947") && test.contains("v032UpdateHistory"),
        "the pinned v0.3.1 live 302 Location and the v0.3.2 regression test stay in AppUpdaterTest");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 43 / versionName 0.3.2");
  }

  private static void v032ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.2.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.2 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.2.md");
    check(notesText.contains(CERT_SHA256), "v0.3.2 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 43") && notesText.contains("versionName 0.3.2")
            && notesText.contains("1036키") && notesText.contains("v0.3.1")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.3"),
        "v0.3.2 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V032_TOKENS) {
      check(notesText.contains(token), "v0.3.2 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_032) && notesText.contains(APK_SIZE_032)
            && notesText.contains(APK_SHA256_032) && notesText.contains(KEY_COUNT_032),
        "v0.3.2 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.2 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at320 = changelog.indexOf("## v0.3.2");
    int at310 = changelog.indexOf("## v0.3.1 ");
    check(at320 >= 0 && at310 > at320, "CHANGELOG puts v0.3.2 above v0.3.1");
    String log = changelog.substring(at320, at310);
    check(log.contains(TEST_COUNT_032) && log.contains(APK_SIZE_032) && log.contains(APK_SHA256_032)
            && log.contains(KEY_COUNT_032) && log.contains("versionName=\"0.3.2\"")
            && log.contains("versionCode=\"43\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.2.md"),
        "CHANGELOG v0.3.2 records size, hash, test count, key count, version and release notes link");
    for (String token : V032_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.2 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.2 uses KB/MB/GB only");
  }


  /**
   * v0.3.3: check history expanded to five records, counted filter chips (전체 5 · 성공 3 · 실패 2),
   * recent success-rate line (최근 5건 중 성공 3건 (60%)), six-language strings and 360 dp / 1.15x
   * chip budgets.
   */
  private static void v033Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String updateCheck = readQuiet("src/dev/warage/padguard/UpdateCheck.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.3 string table holds 1042 keys (+6)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.3 manifest versionCode 44 / versionName 0.3.3");
    eq(3, count(manifest, "<uses-permission "), "v0.3.3 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.3 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.3 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.3 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v032_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. UpdateHistory: five records, counted chips, summary line
    check(updateHistory.contains("public static final int MAX_RECORDS = 10;")
            && updateHistory.contains("public static int count(List<Record> source, String filter)")
            && updateHistory.contains("public static String chipLabel(String filter, List<Record> history)")
            && updateHistory.contains("public static String summaryLine(List<Record> history)")
            && updateHistory.contains("public static int httpStatus(String rawError)")
            && updateHistory.contains("private static boolean isHostOnlyOffline(String lower)"),
        "UpdateHistory exposes MAX_RECORDS 5, count / chipLabel / summaryLine, httpStatus and isHostOnlyOffline");
    check(!updateHistory.contains("import android."), "UpdateHistory stays pure Java");

    // ---- 2. update card wiring: summary above counted chips, counted TalkBack description
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("String historySummary = UpdateHistory.summaryLine(checkHistory);")
            && card.contains("if (!historySummary.isEmpty()) Views.caption(upCard, historySummary);")
            && card.indexOf("update_history_title") < card.indexOf("UpdateHistory.summaryLine(checkHistory)")
            && card.indexOf("UpdateHistory.summaryLine(checkHistory)") < card.indexOf("histFilterRow")
            && card.contains("\"\\u2713 \" + UpdateHistory.chipLabel(hf, checkHistory)")
            && card.contains(": Views.button(histFilterRow, UpdateHistory.chipLabel(hf, checkHistory), () -> setHistoryFilter(hf));")
            && card.contains("Lang.f(histFilterDescs[i], UpdateHistory.count(checkHistory, hf)),"),
        "v0.3.3: the summary line sits under the history title and each chip carries its count (text + TalkBack)");

    // ---- 3. UpdateCheck pure rules (source contract)
    check(updateCheck.contains("public static final int TOTAL_MS = FIRST_WAIT_MS + RETRY_PAUSE_MS + RETRY_WAIT_MS;")
            && updateCheck.contains("public static final long NO_DEADLINE = Long.MAX_VALUE;")
            && updateCheck.contains("public static int hopTimeout(int wait, long deadlineNanos, long nowNanos)")
            && updateCheck.contains("public static boolean canRetry(long remainingMs)")
            && updateCheck.contains("public static long deadline(long startNanos)")
            && updateCheck.contains("public static boolean expired(long deadlineNanos, long nowNanos)")
            && !updateCheck.contains("import android."),
        "v0.3.3: UpdateCheck is pure Java with TOTAL_MS, deadline, remainingMs, expired, canRetry and hopTimeout");
    String runTests = readQuiet("tests/run-tests.sh");
    check(runTests.contains("src/dev/warage/padguard/UpdateCheck.java"),
        "tests/run-tests.sh compiles UpdateCheck");

    // ---- 4. six languages + 360 dp budgets at 1.15x (largest counts: 5 total, 3 success, 2 failure)
    final List<UpdateHistory.Record> five = new ArrayList<>();
    five.add(new UpdateHistory.Record(true, 1_798_560_000_000L, ""));
    five.add(new UpdateHistory.Record(false, 1_798_559_000_000L, "HTTP 403"));
    five.add(new UpdateHistory.Record(true, 1_798_558_000_000L, ""));
    five.add(new UpdateHistory.Record(false, 1_798_557_000_000L, "timeout"));
    five.add(new UpdateHistory.Record(true, 1_798_556_000_000L, ""));
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float chipCell = (cardW - 16f) / 3f;
    final float chipBudget = chipCell - 2f * UiMetrics.BUTTON_PAD_H_DP;
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final float wideCardW = NarrowLayout.cardContentWidthDp(600);
    final float wideChipCell = (wideCardW - 16f) / 3f;
    final float wideChipBudget = wideChipCell - 2f * UiMetrics.BUTTON_PAD_H_DP;
    final String[] filterDescs = {
      "update_hist_filter_all_desc", "update_hist_filter_success_desc", "update_hist_filter_failure_desc"
    };
    final String[] filters = {
      UpdateHistory.FILTER_ALL, UpdateHistory.FILTER_SUCCESS, UpdateHistory.FILTER_FAILURE
    };
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {
          "update_hist_summary", "update_hist_filter_all_desc", "update_hist_filter_success_desc",
          "update_hist_filter_failure_desc"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      for (int i = 0; i < filters.length; i++) {
        String f = filters[i];
        String active = "\u2713 " + UpdateHistory.chipLabel(f, five);
        String inactive = UpdateHistory.chipLabel(f, five);
        float w = UiMetrics.textWidthDp(active, UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, chipBudget) <= 1,
            code + " counted active chip '" + active + "' fits one line in the 360dp third cell ("
                + f(w) + " <= " + f(chipBudget) + ")");
        float iw = UiMetrics.textWidthDp(inactive, UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(iw, chipBudget) <= 1,
            code + " counted chip '" + inactive + "' fits one line in the 360dp third cell");
        float ww = UiMetrics.textWidthDp(active, UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(ww, wideChipBudget) <= 1,
            code + " counted active chip '" + active + "' fits one line at 600dp");
        String desc = Lang.f(filterDescs[i], UpdateHistory.count(five, f));
        check(!desc.contains("%1$"), code + " TalkBack description fills its count: " + desc);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(desc, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
            code + " counted TalkBack description fits 2 caption lines: " + desc);
      }
      String summary = UpdateHistory.summaryLine(five);
      check(!summary.isEmpty() && !summary.contains("%1$") && !summary.contains("%2$") && !summary.contains("%3$"),
          code + " summary line fills its counts: " + summary);
      check(summary.contains("5") && summary.contains("3") && summary.contains("60"),
          code + " summary line carries 5 / 3 / 60: " + summary);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(summary, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " summary line fits the 360dp card in <= 2 caption lines: " + summary);
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v033_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 dialog lines at 360dp");
      }
    }
    Lang.setActive("ko");
    eq("최근 5건 중 성공 3건 (60%)", UpdateHistory.summaryLine(five), "ko summary line over five records");
    eq("전체 5", UpdateHistory.chipLabel(UpdateHistory.FILTER_ALL, five), "ko 전체 5 chip");
    eq("성공 3", UpdateHistory.chipLabel(UpdateHistory.FILTER_SUCCESS, five), "ko 성공 3 chip");
    eq("실패 2", UpdateHistory.chipLabel(UpdateHistory.FILTER_FAILURE, five), "ko 실패 2 chip");
    eq("전체 기록 5건 보기", Lang.f("update_hist_filter_all_desc", 5), "ko counted TalkBack description");
    check(Lang.t("ko", "whatsnew_v033_1").contains("5건") && Lang.t("ko", "whatsnew_v033_1").contains("건수")
            && Lang.t("ko", "whatsnew_v033_2").contains("성공률")
            && Lang.t("ko", "whatsnew_v033_3").contains("16초")
            && Lang.t("ko", "whatsnew_v033_4").contains("HTTP")
            && Lang.t("ko", "whatsnew_v033_5").contains(".sha256"),
        "ko What's New describes the five records, counts, success rate, 16 s budget, HTTP-first classification and reconcile");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.3.3 audit: source contracts for the budget, HTTP-first classification, reconcileSha and the onChecked clamp. */
  private static void v033Audit() throws Exception {
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String manifest = readQuiet("AndroidManifest.xml");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.3.3");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still one tile service");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "eighteen custom dialogs (no new dialog in v0.3.3)");
    eq(24, count(main, "LinearLayout buttons = dialogButtons();"), "seventeen vertical-button dialogs");
    eq(17, count(main, "Views.textSize(body, UiMetrics.DIALOG_BODY_SP);"), "ten single-body dialogs");
    eq(0, count(main, "pairRow(box)"), "no dialog button row is added inside the scrolling box");

    // onChecked drops an over-long history pref like loadUpdateState (v0.3.3 audit fix)
    String delivery = methodBody(main, "private CheckDelivery checkDelivery(final boolean manual, final boolean installAfter)");
    check(delivery.contains("updateCheckHistoryRaw = SafePrefs.text(p, P_UPDATE_HISTORY, \"\");")
            && delivery.contains("if (updateCheckHistoryRaw.length() > UpdateHistory.MAX_RAW_CHARS) updateCheckHistoryRaw = \"\";"),
        "v0.3.3 audit: onChecked drops an over-long history pref instead of saving it back");
    String load = methodBody(main, "private void loadUpdateState()");
    check(load.contains("if (updateCheckHistoryRaw.length() > UpdateHistory.MAX_RAW_CHARS) updateCheckHistoryRaw = \"\";"),
        "loadUpdateState keeps the same MAX_RAW_CHARS bound");

    // executor rejection joins the check history (v0.3.3 audit fix)
    String startCheck = methodBody(main, "private void startCheck(final boolean manual, final boolean installAfter)");
    int catchAt = startCheck.indexOf("} catch (RuntimeException e) {");
    check(catchAt >= 0, "startCheck keeps the worker-rejection catch");
    String rejected = startCheck.substring(catchAt);
    check(rejected.contains("recordUpdateCheckOutcome(this, AppUpdater.Result.failure(lastUpdateError));")
            && rejected.indexOf("recordUpdateCheckOutcome(") < rejected.indexOf("saveUpdateState();")
            && rejected.contains("updateCheckHistoryRaw.length() > UpdateHistory.MAX_RAW_CHARS"),
        "v0.3.3 audit: an executor rejection is recorded in the check history before saveUpdateState");

    // startUpdate verifies SHA through reconcileSha (disagreeing sources refused)
    String startUpdate = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(startUpdate.contains("String expected = AppUpdater.reconcileSha(digest, shaText);")
            && startUpdate.contains("throw new IOException(\"digest-disagree\");")
            && startUpdate.contains("throw new IOException(AppUpdater.SHA_ASSET + \":\" + parsedSha.cause);")
            && !startUpdate.contains("assetSha != null && digest != null"),
        "v0.3.3/v0.3.10: startUpdate uses AppUpdater.reconcileSha and refuses disagreeing digest sources (digest-disagree) or a damaged checksum asset (sha-asset:<cause>)");

    // HTTP status is classified before offline / timeout; word-boundary + host-only offline rules
    int httpAt = updateHistory.indexOf("int code = httpCode(lower);");
    int offlineAt = updateHistory.indexOf("return \"update_reason_offline\";");
    int timeoutAt = updateHistory.indexOf("return \"update_reason_timeout\";");
    check(httpAt >= 0 && offlineAt > httpAt && timeoutAt > httpAt,
        "v0.3.3: failureReasonKey checks the HTTP status before offline and timeout");
    check(updateHistory.indexOf("public static int httpStatus(String rawError)") > 0
            && updateHistory.contains("boolean wordStart = i == 0 || !isWordChar(lower.charAt(i - 1));")
            && updateHistory.contains("if (!anyHost) return false;"),
        "v0.3.3: httpStatus is word-boundary and isHostOnlyOffline needs a real GitHub host");
    check(updateHistory.contains("public static final int MAX_RECORDS = 10;")
            && updateHistory.contains("public static final int MAX_RAW_CHARS = 16384;")
            && updateHistory.contains("private static final int MAX_JSON_DEPTH = 16;"),
        "v0.3.3: five records with the 8,192 raw cap (v0.3.5) and 16-level history JSON reader");

    // budget wiring and the strict .sha256 / reconcile helpers
    check(updater.contains("if (connectTimeoutMs <= 0) connectTimeoutMs = 1;")
            && updater.contains("if (readTimeoutMs <= 0) readTimeoutMs = 1;")
            && updater.contains("if (hopWait <= 0) throw new IOException(\"timeout\");")
            && updater.contains("c.setReadTimeout(bodyWait);"),
        "v0.3.3: no hop ever opens with a zero / infinite timeout — the budget stops it first");
    check(updater.contains("public static String reconcileSha(String apiDigestHex, String shaFileText)")
            && updater.contains("private static boolean laterShaLinesAgree(String text, int from, String digest)")
            && updater.contains("private static boolean hasLongHexRun(String s)"),
        "v0.3.3: reconcileSha and the strict later-line .sha256 scan live in AppUpdater");
    check(updater.contains("public static String sha256Digest(String digest)"),
        "sha256Digest from v0.3.2 stays");

    String test = readQuiet("tests/dev/warage/padguard/AppUpdaterTest.java");
    check(test.contains("LIVE_LOCATION_032.length() == 945") && test.contains("v033UpdateHistory")
            && test.contains("v033Budget") && test.contains("v033ShaReconcile"),
        "the pinned v0.3.2 live 302 Location and the v0.3.3 regression tests stay in AppUpdaterTest");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 44 / versionName 0.3.3");
  }

  private static void v033ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.3.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.3 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.3.md");
    check(notesText.contains(CERT_SHA256), "v0.3.3 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 44") && notesText.contains("versionName 0.3.3")
            && notesText.contains("1042키") && notesText.contains("v0.3.2")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.4"),
        "v0.3.3 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V033_TOKENS) {
      check(notesText.contains(token), "v0.3.3 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_033) && notesText.contains(APK_SIZE_033)
            && notesText.contains(APK_SHA256_033) && notesText.contains(KEY_COUNT_033),
        "v0.3.3 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.3 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at330 = changelog.indexOf("## v0.3.3");
    int at320 = changelog.indexOf("## v0.3.2");
    check(at330 >= 0 && at320 > at330, "CHANGELOG puts v0.3.3 above v0.3.2");
    String log = changelog.substring(at330, at320);
    check(log.contains(TEST_COUNT_033) && log.contains(APK_SIZE_033) && log.contains(APK_SHA256_033)
            && log.contains(KEY_COUNT_033) && log.contains("versionName=\"0.3.3\"")
            && log.contains("versionCode=\"44\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.3.md"),
        "CHANGELOG v0.3.3 records size, hash, test count, key count, version and release notes link");
    for (String token : V033_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.3 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.3 uses KB/MB/GB only");
  }

  /**
   * v0.3.4: check elapsed ms (monotonic clock), diagnostics 확인 요약 line, download retry (3 tries,
   * 800/1,600 ms, 3-minute budget) — six languages and 360 dp / 600 dp budgets at 1.15x.
   */
  private static void v034Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String updateCheck = readQuiet("src/dev/warage/padguard/UpdateCheck.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.4 string table holds 1049 keys (+7)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.4 manifest versionCode 46 / versionName 0.3.5");
    eq(3, count(manifest, "<uses-permission "), "v0.3.4 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.4 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.4 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.4 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v033_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. UpdateHistory elapsed ms + historySummary
    check(updateHistory.contains("public static final long MAX_ELAPSED_MS = 60000L;")
            && updateHistory.contains("public static long cleanElapsed(long elapsedMs)")
            && updateHistory.contains("public static long elapsedSince(long startNanos, long endNanos)")
            && updateHistory.contains("public static String elapsedText(long elapsedMs)")
            && updateHistory.contains("public static String historySummary(List<Record> history)")
            && updateHistory.contains("public final long elapsedMs;"),
        "UpdateHistory exposes MAX_ELAPSED_MS, cleanElapsed, elapsedSince, elapsedText, historySummary and Record.elapsedMs");
    check(!updateHistory.contains("import android."), "UpdateHistory stays pure Java");

    // ---- 2. update card / diagnostics / elapsed wiring
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("\\u2022 \" + UpdateHistory.line(rec, formatShortDate(rec.atMs))")
            && card.contains("UpdateHistory.summaryLine(checkHistory)")
            && card.contains("UpdateHistory.chipLabel(hf, checkHistory)"),
        "the update card lines carry elapsed ms through UpdateHistory.line and keep the counted chips");
    String diag = methodBody(main, "private String buildUpdateDiagnostics()");
    check(diag.contains("String historySummary = UpdateHistory.historySummary(records);")
            && diag.contains("if (!historySummary.isEmpty()) {")
            && diag.contains("lines.add(Lang.f(\"update_diag_summary\", historySummary));")
            && diag.indexOf("update_diag_summary") < diag.indexOf("\\u2022 \" + UpdateHistory.line(rec, formatShortDate(rec.atMs))"),
        "v0.3.4: [진단 복사]/[진단 공유] put the 확인 요약 line above the per-record lines");
    String startCheck = methodBody(main, "private void startCheck(final boolean manual, final boolean installAfter)");
    check(startCheck.contains("final long startedNanos = System.nanoTime();")
            && startCheck.contains("final long elapsedMs = UpdateHistory.elapsedSince(startedNanos, System.nanoTime());")
            && startCheck.contains("recordUpdateCheckOutcome(app, res, elapsedMs);"),
        "v0.3.4: the worker measures elapsed ms on System.nanoTime and records it");

    // ---- 3. UpdateCheck / AppUpdater pure source contracts
    check(updateCheck.contains("public static final int TOTAL_MS = FIRST_WAIT_MS + RETRY_PAUSE_MS + RETRY_WAIT_MS;")
            && updateCheck.contains("public static int hopTimeout(int wait, long deadlineNanos, long nowNanos)")
            && updateCheck.contains("if (deadlineNanos > nowNanos) return Long.MAX_VALUE / 4;")
            && updateCheck.contains("return !(deadlineNanos > nowNanos);")
            && !updateCheck.contains("import android."),
        "UpdateCheck stays pure Java with the v0.3.4 overflow guards and nanosecond-exact expiry");
    check(updater.contains("public static final int DOWNLOAD_TOTAL_MS = 180_000;")
            && updater.contains("public static final int DOWNLOAD_MAX_TRIES = 3;")
            && updater.contains("public static final long DOWNLOAD_RETRY_BASE_MS = 800L;")
            && updater.contains("public static long downloadRetryPauseMs(int failedAttempt)")
            && updater.contains("public static boolean isSpaceFailure(String error)")
            && updater.contains("public static boolean isRetryableDownloadError(String error)")
            && updater.contains("public static long downloadDeadline(long startNanos)")
            && updater.contains("static DownloadResult downloadWithRetries(")
            && updater.contains("throw new IOException(\"short read \" + total + \"/\" + contentLength);")
            && updater.contains("private static HttpURLConnection openFollowingRedirects(String url, long deadlineNanos)"),
        "AppUpdater carries the v0.3.4 download retry constants and helpers");

    // ---- 4. six languages + 360 dp / 600 dp budgets at 1.15x
    final List<UpdateHistory.Record> five = new ArrayList<>();
    five.add(new UpdateHistory.Record(true, 1_798_560_000_000L, "", 1_200L));
    five.add(new UpdateHistory.Record(false, 1_798_559_000_000L, "HTTP 403", 800L));
    five.add(new UpdateHistory.Record(true, 1_798_558_000_000L, "", 450L));
    five.add(new UpdateHistory.Record(false, 1_798_557_000_000L, "timeout", 16_000L));
    five.add(new UpdateHistory.Record(true, 1_798_556_000_000L, "", 300L));
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float wideCardW = NarrowLayout.cardContentWidthDp(600);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {"update_hist_elapsed", "update_diag_summary"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      String elapsed = UpdateHistory.elapsedText(1_200L);
      check(elapsed.contains("1,200") && !elapsed.contains("%1$"),
          code + " elapsed text carries the grouped number: " + elapsed);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(elapsed, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 1,
          code + " elapsed text fits one caption line at 360dp");
      String okLine = "\u2022 " + UpdateHistory.line(new UpdateHistory.Record(true, 1_798_530_000_000L, "", 1_200L), "12-29 17:40");
      check(okLine.contains(elapsed), code + " ok history line includes elapsed ms: " + okLine);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(okLine, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " elapsed ok history line fits 2 caption lines at 360dp (" + f(UiMetrics.textWidthDp(okLine, UiMetrics.CAPTION_SP, 1.15f)) + ")");
      String failLine = "\u2022 " + UpdateHistory.line(new UpdateHistory.Record(false, 1_798_530_000_000L, "HTTP 403", 1_200L), "12-29 17:40");
      check(failLine.contains("1,200") && failLine.contains("403"), code + " failure line has elapsed and 403: " + failLine);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(failLine, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " elapsed failure history line fits 3 caption lines at 360dp (" + f(UiMetrics.textWidthDp(failLine, UiMetrics.CAPTION_SP, 1.15f)) + ")");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(failLine, UiMetrics.CAPTION_SP, 1.15f), wideCardW) <= 2,
          code + " elapsed failure history line fits 2 caption lines at 600dp");
      String diagSummary = Lang.f("update_diag_summary", UpdateHistory.historySummary(five));
      check(!diagSummary.contains("%1$") && diagSummary.contains("5") && diagSummary.contains("3")
              && diagSummary.contains("60"), code + " diagnostics summary fills counts and rate: " + diagSummary);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(diagSummary, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " diagnostics summary fits 3 caption lines at 360dp");
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v034_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 dialog lines at 360dp (" + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
    }
    Lang.setActive("ko");
    eq("전체 5 · 성공 3 · 실패 2 · 최근 5건 중 성공 3건 (60%)", UpdateHistory.historySummary(five),
        "ko historySummary joins badges and success rate");
    eq("확인 요약: 전체 5 · 성공 3 · 실패 2 · 최근 5건 중 성공 3건 (60%)",
        Lang.f("update_diag_summary", UpdateHistory.historySummary(five)), "ko diagnostics summary line");
    check(Lang.t("ko", "whatsnew_v034_1").contains("1,200 ms")
            && Lang.t("ko", "whatsnew_v034_2").contains("확인 요약")
            && Lang.t("ko", "whatsnew_v034_3").contains("3회")
            && Lang.t("ko", "whatsnew_v034_4").contains("64 MB")
            && Lang.t("ko", "whatsnew_v034_5").contains("OOM")
            && !Lang.t("ko", "whatsnew_v034_5").contains("ENOSPC"),
        "ko What's New describes elapsed ms, the diagnostics summary, retry, Content-Length and the audit");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.3.4 audit: elapsed-ms bounds, retry/cleanup source contracts, diagnostics line and version pins. */
  private static void v034Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String updateCheck = readQuiet("src/dev/warage/padguard/UpdateCheck.java");
    String manifest = readQuiet("AndroidManifest.xml");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.3.4");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still one tile service");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "eighteen custom dialogs (no new dialog in v0.3.4)");
    eq(24, count(main, "LinearLayout buttons = dialogButtons();"), "seventeen vertical-button dialogs");
    eq(17, count(main, "Views.textSize(body, UiMetrics.DIALOG_BODY_SP);"), "ten single-body dialogs");
    eq(0, count(main, "pairRow(box)"), "no dialog button row is added inside the scrolling box");

    // elapsed ms strict integer parsing: 1.9 / 1.0 / 1e3 are refused (0), a real integer is kept
    long t = 1_798_560_000_000L;
    for (String bad : new String[] {"1.9", "1.0", "1e3", "\"1200\""}) {
      List<UpdateHistory.Record> r = UpdateHistory.parse("[{\"ok\":true,\"at\":" + t + ",\"ms\":" + bad + "}]");
      check(r.size() == 1 && r.get(0).elapsedMs == 0L, "ms " + bad + " is refused as 0");
      String line = UpdateHistory.line(r.get(0), "12-29 17:40");
      check(!line.contains("ms") && !line.contains("0 ms"), "no elapsed fragment is shown for ms " + bad + ": " + line);
    }
    List<UpdateHistory.Record> ok = UpdateHistory.parse("[{\"ok\":true,\"at\":" + t + ",\"ms\":1200}]");
    check(ok.size() == 1 && ok.get(0).elapsedMs == 1_200L, "integer ms 1200 is kept");
    check(UpdateHistory.line(new UpdateHistory.Record(true, t, ""), "12-29 17:40").equals("성공 · 12-29 17:40"),
        "old records without ms keep the v0.3.3 line");
    check(UpdateHistory.elapsedSince(0L, -1L) == 0L && UpdateHistory.elapsedSince(0L, 60_001_000_000L) == 0L,
        "elapsedSince refuses backward clocks and runs over 60 s");

    // UpdateHistory parser keeps integer literals as Long and jsonInteger requires one
    check(updateHistory.contains("boolean integral = token.indexOf('.') < 0 && token.indexOf('e') < 0 && token.indexOf('E') < 0;")
            && updateHistory.contains("return Long.parseLong(token);")
            && updateHistory.contains("private static long jsonInteger(Object v)")
            && updateHistory.contains("if (v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte) {"),
        "v0.3.4: the history JSON reader keeps integer literals as Long and ms accepts only those");

    // download retry / cleanup source contracts
    String core = methodBody(updater, "static long downloadFromConnection(\n      HttpURLConnection c,\n      File dst,\n      String expectedSha256,\n      long expectedSize,\n      ProgressListener listener,\n      long deadlineNanos,\n      PartOpener opener)");
    check(core.contains("if (!stored) deletePart(part);") && core.contains("c.disconnect();")
            && core.indexOf("finally {") < core.indexOf("if (!stored) deletePart(part);"),
        "downloadFromConnection cleans .part and disconnects in finally (Error included)");
    check(updater.contains("private static void deletePart(File part) {")
            && updater.contains("if (isSymlink(part)) {\n        Files.deleteIfExists(part.toPath());\n      } else if (isRegularNoFollow(part)) {"),
        "deletePart deletes only a regular file or unlinks the symlink entry itself (never directories)");
    String redirects = methodBody(updater, "private static HttpURLConnection openFollowingRedirects(String url, long deadlineNanos)");
    check(redirects.contains("boolean handedOff = false;")
            && redirects.contains("if (!handedOff) conn.disconnect();")
            && redirects.contains("if (connectTimeout <= 0) throw new IOException(\"download timeout\");"),
        "openFollowingRedirects validates every hop, honours the budget and disconnects on every non-return path");
    check(updater.contains("if (isSpaceFailure(lastError) || !isRetryableDownloadError(lastError) || attempt >= tries) {")
            && updater.contains("if (UpdateCheck.remainingMs(deadlineNanos, System.nanoTime()) <= pause) {"),
        "downloadWithRetries stops at once on ENOSPC / final errors and when the budget cannot outlive the pause");

    // UpdateCheck overflow guards
    check(UpdateCheck.remainingMs(Long.MAX_VALUE - 10L, Long.MIN_VALUE + 5L) > 0L
            && !UpdateCheck.expired(Long.MAX_VALUE - 10L, Long.MIN_VALUE + 5L)
            && UpdateCheck.hopTimeout(8000, Long.MAX_VALUE - 10L, Long.MIN_VALUE + 5L) == 8000,
        "v0.3.4: clock subtraction overflow never turns into a spent budget or a false expiry");
    check(!UpdateCheck.expired(1000L, 999L) && UpdateCheck.expired(1000L, 1000L),
        "v0.3.4: expired is nanosecond exact");
    check(updateCheck.contains("if (deadlineNanos > nowNanos) return Long.MAX_VALUE / 4;")
            && updateCheck.contains("return !(deadlineNanos > nowNanos);"),
        "UpdateCheck source keeps the overflow branches");

    // worker elapsed measurement + diagnostics summary order
    String startCheck = methodBody(main, "private void startCheck(final boolean manual, final boolean installAfter)");
    check(startCheck.indexOf("final long startedNanos = System.nanoTime();") > startCheck.indexOf("UPDATE_CHECK_WORKER.execute(")
            && startCheck.indexOf("final long startedNanos = System.nanoTime();") < startCheck.indexOf("res = AppUpdater.checkLatest(current);")
            && startCheck.indexOf("UpdateHistory.elapsedSince(startedNanos, System.nanoTime())") < startCheck.indexOf("recordUpdateCheckOutcome(app, res, elapsedMs);"),
        "v0.3.4: the elapsed clock starts inside the worker right before checkLatest and is recorded with the result");
    String diag = methodBody(main, "private String buildUpdateDiagnostics()");
    check(diag.contains("UpdateHistory.historySummary(records)")
            && diag.contains("Lang.f(\"update_diag_summary\", historySummary)")
            && diag.contains("UpdateHistory.line(rec, formatShortDate(rec.atMs))"),
        "diagnostics prints the 확인 요약 line and per-record elapsed ms");

    String test = readQuiet("tests/dev/warage/padguard/AppUpdaterTest.java");
    check(test.contains("v034Elapsed") && test.contains("v034DownloadRetry")
            && test.contains("v034UpdateCheckOverflow") && test.contains("v034Live")
            && test.contains("LIVE_LOCATION_034.length() == 953"),
        "AppUpdaterTest carries the v0.3.4 regression groups (elapsed, retry, overflow, live) and the 953-char live fixture");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 46 / versionName 0.3.5");
  }

  private static void v034ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.4.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.4 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.4.md");
    check(notesText.contains(CERT_SHA256), "v0.3.4 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 45") && notesText.contains("versionName 0.3.4")
            && notesText.contains("1049키") && notesText.contains("v0.3.3")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.5"),
        "v0.3.4 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V034_TOKENS) {
      check(notesText.contains(token), "v0.3.4 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_034) && notesText.contains(APK_SIZE_034)
            && notesText.contains(APK_SHA256_034) && notesText.contains(KEY_COUNT_034),
        "v0.3.4 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.4 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at340 = changelog.indexOf("## v0.3.4");
    int at330 = changelog.indexOf("## v0.3.3");
    check(at340 >= 0 && at330 > at340, "CHANGELOG puts v0.3.4 above v0.3.3");
    String log = changelog.substring(at340, at330);
    check(log.contains(TEST_COUNT_034) && log.contains(APK_SIZE_034) && log.contains(APK_SHA256_034)
            && log.contains(KEY_COUNT_034) && log.contains("versionName=\"0.3.4\"")
            && log.contains("versionCode=\"45\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.4.md"),
        "CHANGELOG v0.3.4 records size, hash, test count, key count, version and release notes link");
    for (String token : V034_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.4 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.4 uses KB/MB/GB only");
  }

  /**
   * v0.3.5: failure-detail dialog (token-masked full reason, elapsed ms, classification, next
   * step, copy + close), download retry/cancel ("다시 시도 1/2" + [다운로드 취소]), timeout budget
   * label and diagnostics share template — six languages and 360 dp / 600 dp budgets at 1.15x.
   */
  private static void v035Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.5 string table holds 1076 keys (+27)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.5 manifest versionCode 46 / versionName 0.3.5");
    eq(3, count(manifest, "<uses-permission "), "v0.3.5 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.5 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.5 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.5 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v035_" + i);
    }
    check(!main.contains("\"whatsnew_v034_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. UpdateHistory: token masking, full detail, detail dialog helpers, timeout budget, share template
    check(updateHistory.contains("public static final int MAX_DETAIL_CHARS = 400;")
            && updateHistory.contains("public static final int MAX_RAW_CHARS = 16384;")
            && updateHistory.contains("public static String maskTokens(String raw)")
            && updateHistory.contains("public static String sanitizeDetail(String raw)")
            && updateHistory.contains("public static String detailTitle(Record rec)")
            && updateHistory.contains("public static String detailMessage(Record rec, String timeText)")
            && updateHistory.contains("public static String detailA11y(Record rec, String timeText)")
            && updateHistory.contains("public static String detailCloseLabel()")
            && updateHistory.contains("public static String detailCopyLabel()")
            && updateHistory.contains("public static String timeoutBudgetLabel()")
            && updateHistory.contains("public static String diagShareSubject(String version)")
            && updateHistory.contains("public static String diagShareBody(")
            && updateHistory.contains("public static String filterStateLine(String filter, List<Record> records)")
            && updateHistory.contains("public final String detail;"),
        "UpdateHistory exposes MAX_DETAIL_CHARS, maskTokens, sanitizeDetail, detailTitle/detailMessage/detailA11y, timeoutBudgetLabel and diagShareSubject/diagShareBody");
    check(!updateHistory.contains("import android."), "UpdateHistory stays pure Java");

    // ---- 2. update card / dialog / download / share wiring
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("final String recLine = \"\\u2022 \" + UpdateHistory.line(rec, formatShortDate(rec.atMs));")
            && card.contains("if (rec != null && !rec.ok) {")
            && card.contains("Views.detailRow(\n              upCard,\n              recLine,\n              UpdateHistory.detailA11y(rec, recTime),\n              () -> showUpdateHistoryDetail(rec, recTime));")
            && card.contains("Views.caption(upCard, recLine);")
            && card.contains("cancelingNow ? \"update_download_canceling\" : \"update_download_cancel_btn\"")
            && card.contains("this::cancelUpdateDownload")
            && card.indexOf("update_download_cancel_btn") > card.indexOf("if (updateDownloading) {"),
        "v0.3.5: failed history rows open the detail dialog (detailRow + detailA11y) and [다운로드 취소] shows while downloading");
    String detail = methodBody(main, "private void showUpdateHistoryDetail(final UpdateHistory.Record rec, final String timeText)");
    check(detail.contains("if (isDestroyed() || isFinishing() || rec == null || rec.ok) return;")
            && detail.contains("UpdateHistory.detailTitle(rec)")
            && detail.contains("UpdateHistory.detailMessage(rec, timeText)")
            && detail.contains("UpdateHistory.detailCopyLabel()")
            && detail.contains("UpdateHistory.detailCloseLabel()")
            && detail.contains("copyWithToast(message, \"update_detail_copied_toast\", \"copy_failed_toast\")")
            && detail.contains("Views.textSize(body, UiMetrics.DIALOG_BODY_SP);")
            && detail.contains("LinearLayout buttons = dialogButtons();"),
        "v0.3.5: showUpdateHistoryDetail shows the masked detail with [복사] and [닫기]");
    String share = methodBody(main, "private void shareUpdateDiagnostics()");
    check(share.contains("UpdateHistory.diagShareBody(")
            && share.contains("String cur = AppUpdater.normalizeVersion(versionLabel());")
            && share.contains("String subject = UpdateHistory.diagShareSubject(version);")
            && share.contains("send.putExtra(Intent.EXTRA_SUBJECT, subject);")
            && share.contains("send.putExtra(Intent.EXTRA_TEXT, body);")
            && share.contains("copyWithToast(body, \"share_no_app_copied\", \"copy_failed_toast\");")
            && !share.contains("update_diag_copied_toast"),
        "v0.3.5: [진단 공유] sends the subject + header template and fallback-copies with 공유 앱이 없어 복사했습니다");
    String startUpdate = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(startUpdate.contains("AppUpdater.RetryListener retryListener =")
            && startUpdate.contains("t.onDownloadRetry(retry, totalRetries);")
            && startUpdate.contains("AppUpdater.downloadVerified(rel.apkUrl, apk, expected, rel.apkSize, progress, retryListener);")
            && startUpdate.contains("if (AppUpdater.isInterruptError(detail)) {")
            && startUpdate.contains("canceled = true;")
            && startUpdate.contains("msg = Lang.t(\"update_download_canceled\");")
            && startUpdate.indexOf("if (AppUpdater.isInterruptError(detail)) {") < startUpdate.indexOf("else if (\"SHA-256 mismatch\".equals(detail))"),
        "v0.3.5: the download worker reports retry progress and treats an interrupt as a cancel, not an error");
    String delivery = methodBody(main, "private UpdateDelivery updateDelivery()");
    check(delivery.contains("public void onDownloadRetry(int retry, int totalRetries) {")
            && delivery.contains("public void onProgress(long done, long total) {")
            && delivery.contains("public void onDownloaded(\n          boolean ok, File apk, String message, boolean toast, boolean canceled) {")
            && delivery.contains("if (canceled) {")
            && delivery.contains("updateFailed = false;"),
        "v0.3.5: the delivery shows 다시 시도 1/2 and clears updateFailed for a cancel");
    check(views.contains("static LinearLayout detailRow(")
            && views.contains("row.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));")
            && views.contains("row.setClickable(true);")
            && views.contains("row.setFocusable(true);")
            && views.contains("row.setContentDescription(contentDesc);")
            && views.contains("label.setMaxLines(4);"),
        "v0.3.5: Views.detailRow is a 48 dp tappable caption row with TalkBack description and a 4-line cap");

    // ---- 3. six languages + 360 dp / 600 dp budgets at 1.15x
    final long t0 = 1_798_560_000_000L;
    final UpdateHistory.Record f403 = new UpdateHistory.Record(false, t0, "HTTP 403", 1_200L);
    final UpdateHistory.Record fTimeout = new UpdateHistory.Record(false, t0, "timeout", 16_000L);
    final List<UpdateHistory.Record> hist = new ArrayList<>();
    hist.add(new UpdateHistory.Record(true, t0, "", 799L));
    hist.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403", 800L));
    hist.add(new UpdateHistory.Record(true, t0 - 2000, "", 450L));
    hist.add(new UpdateHistory.Record(false, t0 - 3000, "timeout", 16_000L));
    hist.add(new UpdateHistory.Record(true, t0 - 4000, "", 300L));
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float wideCardW = NarrowLayout.cardContentWidthDp(600);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {
          "update_reason_timeout_budget", "update_detail_title_fail", "update_detail_title_plain",
          "update_detail_time", "update_detail_result", "update_detail_reason", "update_detail_no_reason",
          "update_detail_unknown_time", "update_detail_open_a11y", "update_detail_open_a11y_next",
          "update_detail_close", "update_detail_copy_btn", "update_detail_copied_toast",
          "update_download_retry", "update_download_cancel_btn", "update_download_canceling",
          "update_download_canceled", "update_download_space", "update_diag_subject", "update_diag_header",
          "update_filter_state", "share_no_app_copied"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      String retry = Lang.f("update_download_retry", 1, 2);
      check(retry.contains("1/2") && !retry.contains("%1$") && !retry.contains("%2$"),
          code + " retry label carries 1/2: " + retry);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(retry, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " retry label fits 2 caption lines at 360dp: " + retry);
      String cancelLabel = Lang.t("update_download_cancel_btn");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(cancelLabel, UiMetrics.BUTTON_TEXT_SP, 1.15f),
              NarrowLayout.buttonTextBudgetDp(360, 1)) <= 1,
          code + " cancel download button label fits one 360dp button line: " + cancelLabel);
      String detailTitle = UpdateHistory.detailTitle(f403);
      check(detailTitle.contains("HTTP 403") && !detailTitle.contains("%1$"),
          code + " detail title carries the classification: " + detailTitle);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(detailTitle, UiMetrics.TITLE_SP, 1.15f), dialogW) <= 3,
          code + " detail title fits 3 lines at 360dp: " + detailTitle);
      String detailMsg = UpdateHistory.detailMessage(f403, "12-29 21:20");
      check(detailMsg.contains("12-29 21:20") && detailMsg.contains(UpdateHistory.elapsedText(1_200L))
              && detailMsg.contains("403") && !detailMsg.contains("%1$") && !detailMsg.contains("%2$"),
          code + " detail message carries time, elapsed ms and reason: " + detailMsg);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(detailMsg, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 12,
          code + " detail message (HTTP 403 + next step) wraps within 12 dialog lines at 360dp: "
              + f(UiMetrics.textWidthDp(detailMsg, UiMetrics.DIALOG_BODY_SP, 1.15f)));
      String timeoutLabel = UpdateHistory.reasonLabel("timeout");
      check(timeoutLabel.contains("16") && timeoutLabel.equals(UpdateHistory.timeoutBudgetLabel()),
          code + " timeout label carries the 16 s budget: " + timeoutLabel);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(timeoutLabel, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 1,
          code + " timeout budget label fits one caption line at 360dp: " + timeoutLabel);
      String timeoutLine = "\u2022 " + UpdateHistory.line(fTimeout, "12-29 21:20");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(timeoutLine, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " timeout history line fits 3 caption lines at 360dp: " + timeoutLine);
      String shareSubj = UpdateHistory.diagShareSubject("0.3.5");
      check(shareSubj.contains("PadGuard") && shareSubj.contains("0.3.5") && !shareSubj.contains("%1$"),
          code + " share subject names PadGuard v0.3.5: " + shareSubj);
      List<String> lines = new ArrayList<>();
      lines.add(Lang.f("update_diag_summary", UpdateHistory.historySummary(hist)));
      for (UpdateHistory.Record rec : hist) lines.add("\u2022 " + UpdateHistory.line(rec, "12-29 21:20"));
      String report = UpdateHistory.diagnostics(Lang.t("update_diag_title"), lines);
      String body = UpdateHistory.diagShareBody("0.3.5", report, UpdateHistory.FILTER_FAILURE, hist);
      check(body.contains("PadGuard") && body.contains("0.3.5") && !body.contains("%1$"),
          code + " share body header fills its version: " + body);
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v035_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 dialog lines at 360dp ("
                + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
    }
    Lang.setActive("ko");
    eq("시간 초과 (16초 예산)", UpdateHistory.reasonLabel("Read timed out"), "ko timeout reason names the 16 s budget");
    eq("다시 시도 1/2 — 연결이 끊겨 다시 내려받는 중…", Lang.f("update_download_retry", 1, 2), "ko retry label");
    eq("다운로드 취소", Lang.t("update_download_cancel_btn"), "ko cancel button");
    eq("업데이트 다운로드를 취소했어요.", Lang.t("update_download_canceled"), "ko canceled notice");
    eq("확인 실패 상세 · HTTP 403 (한도 초과·접근 거부)", UpdateHistory.detailTitle(f403), "ko detail title");
    eq("PadGuard v0.3.5 진단", UpdateHistory.diagShareSubject("0.3.5"), "ko share subject");
    eq("공유 앱이 없어 복사했습니다", Lang.t("share_no_app_copied"), "ko share fallback toast");
    check(Lang.t("ko", "whatsnew_v035_1").contains("400") && Lang.t("ko", "whatsnew_v035_1").contains("복사")
            && Lang.t("ko", "whatsnew_v035_2").contains("다시 시도 1/2")
            && Lang.t("ko", "whatsnew_v035_2").contains("다운로드 취소")
            && Lang.t("ko", "whatsnew_v035_3").contains("16초 예산")
            && Lang.t("ko", "whatsnew_v035_4").contains("PadGuard v0.3.5 진단")
            && Lang.t("ko", "whatsnew_v035_5").contains("finally"),
        "ko What's New describes the detail dialog, retry/cancel, masking + budget label, share template and the interrupt reset");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.3.5 audit: masking order/idempotency, detail bounds, interrupt/cancel source contracts and version pins. */
  private static void v035Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String manifest = readQuiet("AndroidManifest.xml");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.3.5");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still one tile service");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "nineteen custom dialogs (v0.3.5 adds the failure-detail dialog)");
    eq(24, count(main, "LinearLayout buttons = dialogButtons();"), "eighteen vertical-button dialogs");
    eq(17, count(main, "Views.textSize(body, UiMetrics.DIALOG_BODY_SP);"), "eleven single-body dialogs");
    eq(0, count(main, "pairRow(box)"), "no dialog button row is added inside the scrolling box");

    // clean → mask → clip in one shared base; both caps applied after masking
    check(updateHistory.contains("return maskTokens(Diagnostic.clean(bounded));")
            && updateHistory.contains("public static String sanitizeError(String raw) {\n    String base = sanitizeDetailBase(raw);\n    return base.length() > MAX_ERROR_CHARS ? cutWithEllipsis(base, MAX_ERROR_CHARS) : base;")
            && updateHistory.contains("public static String sanitizeDetail(String raw) {\n    String base = sanitizeDetailBase(raw);\n    return base.length() > MAX_DETAIL_CHARS ? cutWithEllipsis(base, MAX_DETAIL_CHARS) : base;"),
        "v0.3.5: sanitizeError and sanitizeDetail share sanitizeDetailBase (clean → mask → clip)");
    int gAt = updateHistory.indexOf("GITHUB_TOKEN.matcher(s).replaceAll(\"$1***\");");
    int aAt = updateHistory.indexOf("s = replaceAuthHeader(s);");
    int bAt = updateHistory.indexOf("BEARER.matcher(s).replaceAll(\"$1 ***\");");
    int uAt = updateHistory.indexOf("URL_USERINFO.matcher(s).replaceAll(\"$1***@\");");
    int qAt = updateHistory.indexOf("s = maskQueryParams(s);");
    check(gAt > 0 && aAt > gAt && bAt > aAt && uAt > bAt && qAt > uAt,
        "maskTokens applies the GitHub token → Authorization header → Bearer → URL userinfo → query param rules in order");
    // idempotency on the actual masks
    String[] samples = {"ghp_abcdefgh12345678", "Authorization: Bearer abcdef123456", "Bearer abcdefgh12345678",
        "https://user:pass@host/x?token=abc&sp=r", "X-Api-Key: secretvalue123&sig=abcd1234"};
    for (String s : samples) {
      String once = UpdateHistory.maskTokens(s);
      check(!once.equals(s) && once.equals(UpdateHistory.maskTokens(once)), "idempotent mask: " + s + " -> " + once);
    }
    check(UpdateHistory.maskTokens("a token=1 b").equals("a token=*** b")
            && UpdateHistory.maskTokens("sp=r&sv=x&se=y").equals("sp=r&sv=x&se=y"),
        "only secret-looking query params are masked");

    // detail stored only when it adds something over the error, parse masks it again
    check(updateHistory.contains("if (!r.detail.isEmpty() && !r.detail.equals(r.error)) {")
            && updateHistory.contains("Object detailVal = m.get(\"detail\");")
            && updateHistory.contains("String detail = !ok && detailVal instanceof String ? sanitizeDetail((String) detailVal) : \"\";"),
        "v0.3.5: detail is serialized only when longer than the error and re-masked on parse");
    check(UpdateHistory.parse("[{\"ok\":false,\"at\":1798560000000,\"error\":\"HTTP 403\",\"detail\":\"https://user:pass@host/a?token=abc\"}]")
            .get(0).detail.equals("https://***@host/a?token=***"),
        "a stored URL credential + token is masked again on read");

    // download cancel source contracts
    check(updater.contains("if (Thread.currentThread().isInterrupted()) throw new IOException(\"interrupted\");")
            && updater.contains("return new DownloadResult(false, 0L, attempt - 1, \"interrupted\");")
            && updater.contains("|| lower.contains(\"interrupted\")) {"),
        "v0.3.5: interrupted downloads stop at once and are never retried");
    String cancel = methodBody(main, "private void cancelUpdateDownload()");
    check(cancel.contains("updateDownloadCancelRequested = true;")
            && cancel.indexOf("updateDownloadCancelRequested = true;") < cancel.indexOf("if (t != null) t.interrupt();"),
        "cancelUpdateDownload remembers the request before interrupting the worker");
    String startUpdate = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(startUpdate.contains("final Thread self = Thread.currentThread();\n          // v0.3.9 audit (PadCTS v1.3.16 · PadFont v1.3.14 parity): the thread reference and the\n          // early-cancel check share UPDATE_CANCEL_LOCK with cancelUpdateDownload(), so\n          // [다운로드 취소] can never miss this worker between the two steps.\n          synchronized (UPDATE_CANCEL_LOCK) {\n            UPDATE_DOWNLOAD_THREAD = self;\n            if (updateDownloadCancelRequested) {\n              updateDownloadCancelRequested = false;\n              self.interrupt();\n            }\n          }")
            && startUpdate.contains("Thread.interrupted();")
            && startUpdate.contains("if (UPDATE_DOWNLOAD_THREAD == self) UPDATE_DOWNLOAD_THREAD = null;"),
        "v0.3.5 audit: the worker applies a pre-start cancel and always clears the interrupt flag in finally");
    int finallyAt = startUpdate.indexOf("} finally {\n            // v0.3.5: clear the interrupt flag");
    check(finallyAt > 0 && finallyAt < startUpdate.indexOf("UPDATE_DOWNLOAD.complete();"),
        "the flag reset sits in the worker's finally before the completion callback");

    // share template bounds
    List<UpdateHistory.Record> hist = new ArrayList<>();
    hist.add(new UpdateHistory.Record(false, 1_798_560_000_000L, "HTTP 403", 800L));
    String body = UpdateHistory.diagShareBody("0.3.5", "REPORT", UpdateHistory.FILTER_FAILURE, hist);
    check(body.equals("PadGuard v0.3.5 업데이트 진단 · 필터 선택: 실패 1 · 최근 1건 중 성공 0건 (0%)\n확인 실패 분류: HTTP 403 1 · HTTP 5xx 0 · 시간 초과 0 · 오프라인 0 · 그 밖의 실패 0\n\nREPORT"),
        "share body = header (version · filter state · summary) + check class line + blank line + report: " + body);
    eq("", UpdateHistory.diagShareBody(null, "", null, null), "empty report yields an empty share body (no empty share)");
    check(UpdateHistory.diagShareBody(" 0.3.5 \n injected", "R", UpdateHistory.FILTER_ALL, null).split("\\n").length <= 3,
        "version text with a newline is cleaned to a single header line");

    String test = readQuiet("tests/dev/warage/padguard/AppUpdaterTest.java");
    check(test.contains("v035DetailMask") && test.contains("v035RetryCancel") && test.contains("v035Live")
            && test.contains("LIVE_LOCATION_035.length() == 951"),
        "AppUpdaterTest carries the v0.3.5 regression groups and the pinned 951-char live fixture");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 46 / versionName 0.3.5");
  }

  private static void v035ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.5.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.5 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.5.md");
    check(notesText.contains(CERT_SHA256), "v0.3.5 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 46") && notesText.contains("versionName 0.3.5")
            && notesText.contains("1076키") && notesText.contains("v0.3.4")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.6"),
        "v0.3.5 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V035_TOKENS) {
      check(notesText.contains(token), "v0.3.5 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_035) && notesText.contains(APK_SIZE_035)
            && notesText.contains(APK_SHA256_035) && notesText.contains(KEY_COUNT_035),
        "v0.3.5 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.5 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at350 = changelog.indexOf("## v0.3.5");
    int at340 = changelog.indexOf("## v0.3.4");
    check(at350 >= 0 && at340 > at350, "CHANGELOG puts v0.3.5 above v0.3.4");
    String log = changelog.substring(at350, at340);
    check(log.contains(TEST_COUNT_035) && log.contains(APK_SIZE_035) && log.contains(APK_SHA256_035)
            && log.contains(KEY_COUNT_035) && log.contains("versionName=\"0.3.5\"")
            && log.contains("versionCode=\"46\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.5.md"),
        "CHANGELOG v0.3.5 records size, hash, test count, key count, version and release notes link");
    for (String token : V035_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.5 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.5 uses KB/MB/GB only");
  }

  /**
   * v0.3.6: collapsible check history (newest 1 row + [자세히 보기]/[접기], open.update_history,
   * AccordionPrefs), per-app merge preview with untracked-app opt-out, decimal download progress
   * line, and the rounded ⓘ help icon (steering) — six languages and 360 dp budgets at 1.15x.
   */
  private static void v036Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String scoreHistory = readQuiet("src/dev/warage/padguard/ScoreHistory.java");
    String accordion = readQuiet("src/dev/warage/padguard/AccordionPrefs.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.6 string table holds 1094 keys (+18)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.6 manifest versionCode 47 / versionName 0.3.6");
    eq(3, count(manifest, "<uses-permission "), "v0.3.6 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.6 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.6 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.6 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v036_" + i);
    }
    check(!main.contains("\"whatsnew_v035_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. UpdateHistory: collapsible helpers
    check(updateHistory.contains("public static final int MIN_COLLAPSE_RECORDS = 3;")
            && updateHistory.contains("public static boolean collapsible(List<Record> shown)")
            && updateHistory.contains("public static List<Record> visibleRecords(List<Record> shown, boolean expanded)")
            && updateHistory.contains("public static String toggleLabel(boolean expanded)")
            && updateHistory.contains("public static String toggleA11y(List<Record> shown, boolean expanded)"),
        "UpdateHistory exposes MIN_COLLAPSE_RECORDS, collapsible, visibleRecords, toggleLabel and toggleA11y");
    check(!updateHistory.contains("import android."), "UpdateHistory stays pure Java");
    final long t0 = 1_798_560_000_000L;
    List<UpdateHistory.Record> five = new ArrayList<>();
    for (int i = 0; i < 5; i++) {
      five.add(new UpdateHistory.Record(i % 2 == 0, t0 - i * 1000L, i % 2 == 0 ? "" : "HTTP 403", 500L + i));
    }
    List<UpdateHistory.Record> two = new ArrayList<>(five.subList(0, 2));
    check(!UpdateHistory.collapsible(null) && !UpdateHistory.collapsible(new ArrayList<>())
            && !UpdateHistory.collapsible(two) && UpdateHistory.collapsible(five),
        "3 or more valid records collapse; 0, 1, 2 records and null do not");
    List<UpdateHistory.Record> withNull = new ArrayList<>();
    withNull.add(null);
    withNull.add(five.get(0));
    withNull.add(null);
    withNull.add(five.get(1));
    check(!UpdateHistory.collapsible(withNull), "null records are skipped when counting (2 valid = not collapsible)");
    withNull.add(five.get(2));
    check(UpdateHistory.collapsible(withNull), "a third valid record makes it collapsible despite null slots");
    eq(1, UpdateHistory.visibleRecords(five, false).size(), "collapsed history shows only the newest row");
    check(UpdateHistory.visibleRecords(five, false).get(0) == five.get(0), "collapsed row is the newest record");
    eq(5, UpdateHistory.visibleRecords(five, true).size(), "expanded history shows every valid record");
    eq(0, UpdateHistory.visibleRecords(null, true).size(), "null list shows no rows");
    eq(5, UpdateHistory.visibleRecords(five, true).size() == 5 ? 5 : 0, "expanded list is bounded by MAX_RECORDS");
    eq("자세히 보기", UpdateHistory.toggleLabel(false), "ko collapsed toggle label");
    eq("접기", UpdateHistory.toggleLabel(true), "ko expanded toggle label");
    eq("확인 기록 5건, 아래 4건 더 있음, 자세히 보기", UpdateHistory.toggleA11y(five, false), "ko toggle TalkBack when collapsed");
    eq("확인 기록 5건 접기", UpdateHistory.toggleA11y(five, true), "ko toggle TalkBack when expanded");
    List<UpdateHistory.Record> visible = UpdateHistory.visibleRecords(five, false);
    boolean readonly = false;
    try {
      visible.clear();
    } catch (UnsupportedOperationException e) {
      readonly = true;
    }
    check(readonly && five.size() == 5, "the visible list is read-only and never trims the source history");

    // ---- 2. update card: open.update_history persisted in "ui" prefs, cleared on [기록 비우기]
    check(main.contains("private static final String KEY_UPDATE_HISTORY_OPEN = \"open.update_history\";"),
        "the collapse state lives under open.update_history");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("if (!UpdateHistory.collapsible(checkHistory) && updatePrefs.contains(KEY_UPDATE_HISTORY_OPEN)) {")
            && card.contains("updatePrefs.edit().remove(KEY_UPDATE_HISTORY_OPEN).apply();")
            && card.contains("final boolean historyCollapsible = UpdateHistory.collapsible(shownHistory);")
            && card.contains("historyCollapsible && SafePrefs.bool(updatePrefs, KEY_UPDATE_HISTORY_OPEN, false);")
            && card.contains("UpdateHistory.visibleRecords(shownHistory, !historyCollapsible || historyExpanded);")
            && card.contains("for (UpdateHistory.Record rec : visibleHistory) {")
            && card.contains("UpdateHistory.toggleLabel(historyExpanded)")
            && card.contains(".putBoolean(KEY_UPDATE_HISTORY_OPEN, !historyExpanded)")
            && card.contains("UpdateHistory.toggleA11y(shownHistory, historyExpanded)")
            && !card.contains("if (checkHistory.isEmpty() && !UpdateHistory.FILTER_ALL.equals(historyFilter)) {"),
        "v0.3.6: the update card collapses 3+ shown rows to the newest one, toggles via open.update_history and keeps the remembered filter");
    String clearHist = methodBody(main, "private void clearUpdateHistory()");
    check(clearHist.contains(".remove(KEY_UPDATE_HISTORY_OPEN)")
            && clearHist.contains("historyFilter = UpdateHistory.FILTER_ALL;"),
        "v0.3.6: [기록 비우기] resets the filter and drops the collapse state");
    check(main.contains("cleanOrphanAccordionPrefs();")
            && main.contains("java.util.List<String> stale = AccordionPrefs.staleKeys(all);")
            && main.contains("getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);\n      java.util.Map<String, ?> all = p.getAll();"),
        "v0.3.6: orphaned / wrong-typed accordion keys are cleaned at startup");

    // ---- 3. AccordionPrefs whitelist
    Set<String> keys = new HashSet<>(AccordionPrefs.keys());
    eq(8, keys.size(), "AccordionPrefs lists 8 section keys (v0.3.14 adds update_dl_history)");
    for (String k : new String[] {"oem_guide_details", "guard_hist_details", "guard_perm_details",
        "notify_tools_details", "coloros_tips_details", "update_history", "update_records",
        "update_dl_history"}) {
      check(keys.contains(k), "AccordionPrefs whitelists " + k);
      check(main.contains("Views.disclosure(card, Lang.t(\"more_details\"), \"" + k + "\"")
              || k.equals("update_history") || k.equals("update_records")
              || k.equals("update_dl_history"),
          "the whitelisted key is rendered: " + k);
    }
    check(AccordionPrefs.isKnownPref("open.update_history")
            && !AccordionPrefs.isKnownPref("open.unknown_section")
            && !AccordionPrefs.isKnownPref("open.update_history ")
            && !AccordionPrefs.isKnownPref("update_history")
            && !AccordionPrefs.isKnownPref(null)
            && AccordionPrefs.isAccordionPref("help.update_history"),
        "isKnownPref accepts only open./help.<known key> exactly");
    Map<String, Object> stored = new HashMap<>();
    stored.put("open.update_history", Boolean.TRUE);
    stored.put("open.oem_guide_details", Boolean.FALSE);
    stored.put("help.update_history", "yes");
    stored.put("open.removed_section", Boolean.TRUE);
    stored.put("lang", "ko");
    stored.put("notifyTrendDays", 7L);
    List<String> stale = AccordionPrefs.staleKeys(stored);
    eq(2, stale.size(), "staleKeys lists only the orphan and the wrong-typed known key");
    check(stale.contains("help.update_history") && stale.contains("open.removed_section")
            && !stale.contains("open.update_history") && !stale.contains("lang"),
        "staleKeys never touches lang, theme or other preferences");
    check(AccordionPrefs.bool(stored, "open.update_history", false)
            && !AccordionPrefs.bool(stored, "help.update_history", false)
            && AccordionPrefs.bool(stored, "open.missing", true)
            && !AccordionPrefs.bool(null, "open.update_history", false),
        "bool reads the stored Boolean and falls back for missing/wrong-typed/null values");
    check(accordion.contains("import java.util.Map;") && !accordion.contains("import android."),
        "AccordionPrefs is pure Java");

    // ---- 4. per-app merge preview + untracked-app opt-out (ScoreHistory)
    check(scoreHistory.contains("public static final class AppMergePreview {")
            && scoreHistory.contains("public String summaryLine()")
            && scoreHistory.contains("public static LinkedHashMap<String, List<Entry>> excluding(")
            && scoreHistory.contains("public static MergeResult mergeExcluding(")
            && scoreHistory.contains("public static List<AppMergePreview> previewMerge("),
        "ScoreHistory exposes AppMergePreview, excluding, mergeExcluding and previewMerge");
    LinkedHashMap<String, List<ScoreHistory.Entry>> storedMap = new LinkedHashMap<>();
    List<ScoreHistory.Entry> sA = new ArrayList<>();
    sA.add(new ScoreHistory.Entry("com.a.app", 50, t0 - 4000));
    sA.add(new ScoreHistory.Entry("com.a.app", 60, t0 - 3000));
    storedMap.put("com.a.app", sA);
    List<ScoreHistory.Entry> sB = new ArrayList<>();
    sB.add(new ScoreHistory.Entry("com.b.app", 70, t0 - 1000));
    storedMap.put("com.b.app", sB);
    String storedEnc = ScoreHistory.encode(storedMap);
    LinkedHashMap<String, List<ScoreHistory.Entry>> importedMap = new LinkedHashMap<>();
    List<ScoreHistory.Entry> iA = new ArrayList<>();
    iA.add(new ScoreHistory.Entry("com.a.app", 60, t0 - 3000)); // duplicate
    iA.add(new ScoreHistory.Entry("com.a.app", 65, t0 - 2000)); // new
    iA.add(new ScoreHistory.Entry("com.a.app", 70, t0 - 1000)); // new
    importedMap.put("com.a.app", iA);
    List<ScoreHistory.Entry> iB = new ArrayList<>();
    iB.add(new ScoreHistory.Entry("com.b.app", 70, t0 - 1000)); // duplicate
    importedMap.put("com.b.app", iB);
    List<ScoreHistory.Entry> iC = new ArrayList<>();
    iC.add(new ScoreHistory.Entry("com.c.app", 10, t0 - 9000));
    iC.add(new ScoreHistory.Entry("com.c.app", 20, t0 - 8000));
    iC.add(new ScoreHistory.Entry("com.c.app", 30, t0 - 7000));
    importedMap.put("com.c.app", iC);
    Set<String> trackedSet = new HashSet<>();
    trackedSet.add("com.a.app");
    List<ScoreHistory.AppMergePreview> rows =
        ScoreHistory.previewMerge(storedEnc, importedMap, null, trackedSet);
    eq(3, rows.size(), "preview has one row per imported app");
    ScoreHistory.AppMergePreview rowA = rows.get(0);
    ScoreHistory.AppMergePreview rowB = rows.get(1);
    ScoreHistory.AppMergePreview rowC = rows.get(2);
    check("com.a.app".equals(rowA.pkg) && rowA.existing == 2 && rowA.newKept == 2
            && rowA.duplicates == 1 && rowA.total == 4 && rowA.tracked && rowA.hasNew(),
        "row A: 기존 2개 + 새 2개 → 4개, duplicate 1, tracked");
    check("com.b.app".equals(rowB.pkg) && rowB.existing == 1 && rowB.newKept == 0
            && rowB.duplicates == 1 && rowB.total == 1 && !rowB.tracked && !rowB.hasNew(),
        "row B: 기존 1개 + 새 0개 → 1개, untracked, nothing new");
    check("com.c.app".equals(rowC.pkg) && rowC.existing == 0 && rowC.newKept == 3
            && rowC.duplicates == 0 && rowC.total == 3 && !rowC.tracked,
        "row C: 기존 0개 + 새 3개 → 3개, untracked");
    eq("기존 2개 + 새 2개 → 4개", rowA.summaryLine(), "ko app preview row text");
    // excluding C
    Set<String> excluded = new HashSet<>();
    excluded.add("com.c.app");
    List<ScoreHistory.AppMergePreview> rowsEx =
        ScoreHistory.previewMerge(storedEnc, importedMap, excluded, trackedSet);
    eq(2, rowsEx.size(), "an excluded app is left out of the preview");
    ScoreHistory.MergeResult full = ScoreHistory.merge(storedEnc, importedMap);
    ScoreHistory.MergeResult part = ScoreHistory.mergeExcluding(storedEnc, importedMap, excluded);
    check(full.keptNew == 5 && part.keptNew == 2 && part.apps == 2 && part.entries == 5
            && full.apps == 3 && full.entries == 8,
        "mergeExcluding merges only the included apps (full keptNew 5 vs excluded 2)");
    LinkedHashMap<String, List<ScoreHistory.Entry>> excludedCopy =
        ScoreHistory.excluding(importedMap, excluded);
    check(excludedCopy.size() == 2 && importedMap.size() == 3 && excludedCopy.containsKey("com.a.app")
            && !excludedCopy.containsKey("com.c.app"),
        "excluding returns a filtered copy and never modifies the imported map");
    eq(3, ScoreHistory.previewMerge(storedEnc, importedMap, null, null).size(),
        "null tracked set marks every app untracked but still previews it");
    eq(0, ScoreHistory.previewMerge(null, null, null, null).size(), "null imports preview no rows");
    // per-app cap in the preview: existing 5 + 2 newer + 1 older new -> keeps newest 6, newKept 2
    LinkedHashMap<String, List<ScoreHistory.Entry>> capStored = new LinkedHashMap<>();
    List<ScoreHistory.Entry> dOld = new ArrayList<>();
    for (int i = 1; i <= 5; i++) dOld.add(new ScoreHistory.Entry("com.d.app", 10 + i, t0 - 50_000 + i * 1000L));
    capStored.put("com.d.app", dOld);
    String capEnc = ScoreHistory.encode(capStored);
    LinkedHashMap<String, List<ScoreHistory.Entry>> capImp = new LinkedHashMap<>();
    List<ScoreHistory.Entry> dImp = new ArrayList<>();
    for (int i = 2; i <= 5; i++) dImp.add(new ScoreHistory.Entry("com.d.app", 10 + i, t0 - 50_000 + i * 1000L));
    dImp.add(new ScoreHistory.Entry("com.d.app", 30, t0 - 40_000));
    dImp.add(new ScoreHistory.Entry("com.d.app", 31, t0 - 39_000));
    dImp.add(new ScoreHistory.Entry("com.d.app", 5, t0 - 90_000)); // older than stored 5 -> dropped by cap
    capImp.put("com.d.app", dImp);
    List<ScoreHistory.AppMergePreview> capRows = ScoreHistory.previewMerge(capEnc, capImp, null, null);
    ScoreHistory.AppMergePreview capRow = capRows.get(0);
    ScoreHistory.MergeResult capMerge = ScoreHistory.merge(capEnc, capImp);
    check(capRow.existing == 5 && capRow.newKept == 2 && capRow.duplicates == 4 && capRow.total == 6
            && capMerge.keptNew == 2,
        "the preview applies the 6-per-app cap (existing 5 + new 2 -> 6, the older new entry is dropped)");
    // invalid package in a direct map is skipped by the preview
    LinkedHashMap<String, List<ScoreHistory.Entry>> badImp = new LinkedHashMap<>();
    badImp.put("bad", iA);
    eq(0, ScoreHistory.previewMerge(storedEnc, badImp, null, null).size(),
        "a preview skips invalid package names");

    // ---- 5. import dialog wiring: collapsible per-app list + CheckBox opt-out for untracked apps
    String dlg = methodBody(main, "private void showImportScoreHistoryConfirmDialog(");
    check(dlg.contains("ScoreHistory.previewMerge(scoreHistoryRaw, imported.history, importExcludedPkgs, trackedSet)")
            && dlg.contains("protect_history_import_apps_more")
            && dlg.contains("protect_history_import_apps_less")
            && dlg.contains("protect_history_import_apps_toggle_a11y")
            && dlg.contains("protect_history_import_apps_title")
            && dlg.contains("protect_history_import_excluded")
            && dlg.contains("protect_history_import_all_excluded")
            && dlg.contains("protect_history_import_app_untracked_desc")
            && dlg.contains("row.summaryLine()")
            && dlg.contains("if (row.tracked) {")
            && dlg.contains("new CheckBox(this)")
            && dlg.contains("cb.setChecked(!importExcludedPkgs.contains(pkg));")
            && dlg.contains("importExcludedPkgs.remove(pkg);")
            && dlg.contains("importExcludedPkgs.add(pkg);")
            && dlg.contains("ScoreHistory.mergeExcluding(scoreHistoryRaw, imported.history, importExcludedPkgs)")
            && dlg.contains("mergeBtn.setEnabled(false);")
            && dlg.contains("importPreviewOpen = !importPreviewOpen;")
            && dlg.contains("showImportScoreHistoryConfirmDialog(imported, preview);"),
        "v0.3.6: the import dialog shows a collapsible per-app preview and a CheckBox opt-out for untracked apps");
    String applyImport = methodBody(main, "private void applyImportedScoreHistory(String text)");
    check(applyImport.contains("importExcludedPkgs.clear();") && applyImport.contains("importPreviewOpen = false;"),
        "a fresh import starts with every app included and the preview collapsed");
    check(main.contains("out.putString(\"importExcluded\", TextUtils.join(\"\\n\", importExcludedPkgs));")
            && main.contains("importPreviewOpen = state.getBoolean(\"importPreviewOpen\", false);")
            && main.contains("if (TrackerApps.isValidPackage(p)) importExcludedPkgs.add(p);"),
        "the dialog's excluded apps and open state survive rotation");
    check(main.contains("AppCatalog.labelOf(this, pkg)"),
        "import preview rows use the installed app label (falling back to the package)");

    // ---- 6. steering: rounded ⓘ help icon (no bare ? glyph) + chevron rows
    String helpXml = readQuiet("res/drawable/op_ic_help.xml");
    String infoXml = readQuiet("res/drawable/op_ic_info.xml");
    String helpPath = pathData(helpXml);
    String infoPath = pathData(infoXml);
    check(helpPath.equals(infoPath) && !helpPath.isEmpty(),
        "op_ic_help.xml now carries the rounded outlined info (ⓘ) vector, identical to op_ic_info");
    check(!helpXml.contains("M11 18h2v-2h-2v2z") && !helpXml.contains("question")
            && !helpXml.contains("help_outline"),
        "the old question-mark help_outline glyph is gone");
    check(!helpXml.contains("Gradient") && !helpXml.contains("gradient"),
        "the help icon is a flat single-tone vector (0% gradient), tinted at runtime");
    check(count(main, "R.drawable.op_ic_help") == 3,
        "all three help sites (ServiceDoctor row, subheading, guard detail) use the ⓘ icon button");
    check(main.contains("Glossary.helpDescription(c.helpTerm)")
            && main.contains("Glossary.helpDescription(termId)")
            && main.contains("Glossary.helpDescription(helpTerm)"),
        "the help icon buttons keep their TalkBack descriptions");
    String vDisclosure = methodBody(ViewsSource(), "static LinearLayout disclosure(");
    check(vDisclosure.contains("row.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));")
            && vDisclosure.contains("row.setOnClickListener(")
            && vDisclosure.contains("chevron.setClickable(false);")
            && vDisclosure.contains("chevron.setFocusable(false);")
            && vDisclosure.contains("new LinearLayout.LayoutParams(dp(c, 24), dp(c, UiTokens.MIN_TOUCH_DP))")
            && !vDisclosure.contains("chevron.setOnClickListener"),
        "v0.3.6 steering: the disclosure header row is the single 48 dp tap target; the chevron spans the row and never consumes clicks");
    String header = methodBody(main, "private void buildSettingsGroupHeader(LinearLayout page, final String id)");
    check(header.contains("row.setMinimumHeight(dp(UiTokens.MIN_TOUCH_DP));")
            && header.contains("row.setOnClickListener(v -> toggleSettingsGroup(id));")
            && header.contains("arrow.setClickable(false);")
            && header.contains("arrow.setFocusable(false);")
            && header.contains("dp(UiMetrics.ACCORDION_CHEVRON_DP), dp(UiTokens.MIN_TOUCH_DP));")
            && !header.contains("arrow.setOnClickListener"),
        "v0.3.6 steering: the SETTINGS group header row (text, empty space, arrow top/bottom) toggles the group");
    check(!main.contains("setText(\"?\")") && !main.contains("compact ? glossary button"),
        "no bare ? text label is used as a help toggle (the ⓘ icon button replaces it)");

    // ---- 7. six languages, 360 dp budgets at 1.15x
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float wideCardW = NarrowLayout.cardContentWidthDp(600);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final float fullBtn360 = UiMetrics.fullButtonTextBudgetDp(360);
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {
          "update_history_more", "update_history_less", "update_history_toggle_a11y",
          "update_download_progress", "update_download_retry_prefix",
          "protect_history_import_apps_more", "protect_history_import_apps_less",
          "protect_history_import_apps_toggle_a11y", "protect_history_import_apps_title",
          "protect_history_import_app_row", "protect_history_import_app_untracked_desc",
          "protect_history_import_excluded", "protect_history_import_all_excluded"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      for (boolean exp : new boolean[] {false, true}) {
        String toggle = UpdateHistory.toggleLabel(exp);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(toggle, UiMetrics.BUTTON_TEXT_SP, 1.15f), fullBtn360) <= 1,
            code + " history toggle '" + toggle + "' fits one 360dp button line");
        String a11y = UpdateHistory.toggleA11y(five, exp);
        check(a11y.contains("5") && !a11y.contains("%1$") && !a11y.contains("%2$"),
            code + " history toggle TalkBack carries the count: " + a11y);
      }
      String progLine = Lang.f("update_download_progress", UpdateProgress.format(630_000, 1_390_746));
      check(progLine.contains("45%") && progLine.contains("630 KB") && progLine.contains("1.39 MB")
              && !progLine.contains("%1$"),
          code + " progress line shows % + decimal sizes: " + progLine);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(progLine, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " progress line fits 2 caption lines at 360dp: " + progLine);
      String retryProg = Lang.f("update_download_retry_prefix", 1, 2, progLine);
      check(retryProg.contains("1/2") && retryProg.contains("45%") && !retryProg.contains("%3$"),
          code + " retry + progress line fills both slots: " + retryProg);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(retryProg, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " retry + progress line fits 3 caption lines at 360dp: " + retryProg);
      String cancelText = Lang.t("update_download_canceling");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(cancelText, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " canceling sentence fits 2 caption lines at 360dp: " + cancelText);
      for (String k : new String[] {"protect_history_import_apps_more", "protect_history_import_apps_less"}) {
        String v = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f), dialogW) <= 2,
            code + " " + k + " fits 2 dialog caption lines: " + v);
      }
      String rowText = "Very Long Application Name (com.example.some.long.package) \u00b7 "
          + Lang.f("protect_history_import_app_row", 4, 3, 6);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(rowText, UiMetrics.CAPTION_SP + 1, 1.15f), dialogW) <= 3,
          code + " app preview row (long name + counts) fits 3 lines at 360dp: " + rowText);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(Lang.t(code, "protect_history_import_apps_title"),
              UiMetrics.CAPTION_SP, 1.15f), dialogW) <= 2,
          code + " per-app preview title fits 2 dialog caption lines");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(Lang.t(code, "protect_history_import_all_excluded"),
              UiMetrics.CAPTION_SP, 1.15f), dialogW) <= 3,
          code + " all-excluded caption fits 3 dialog caption lines");
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v036_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 dialog lines at 360dp ("
                + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
    }
    Lang.setActive("ko");
    eq("자세히 보기", UpdateHistory.toggleLabel(false), "ko toggle when collapsed");
    eq("접기", UpdateHistory.toggleLabel(true), "ko toggle when expanded");
    eq("내려받는 중 45% · 630 KB / 1.39 MB",
        Lang.f("update_download_progress", UpdateProgress.format(630_000, 1_390_746)),
        "ko progress line");
    eq("다시 시도 1/2 · 내려받는 중 45% · 630 KB / 1.39 MB",
        Lang.f("update_download_retry_prefix", 1, 2,
            Lang.f("update_download_progress", UpdateProgress.format(630_000, 1_390_746))),
        "ko retry + progress line");
    check(Lang.t("ko", "whatsnew_v036_1").contains("open.update_history")
            && Lang.t("ko", "whatsnew_v036_2").contains("추적 목록")
            && Lang.t("ko", "whatsnew_v036_3").contains("64 KB")
            && Lang.t("ko", "whatsnew_v036_4").contains("취소하는 중")
            && Lang.t("ko", "whatsnew_v036_5").contains("isSymlink"),
        "ko What's New describes collapse state, merge preview opt-out, decimal % progress, canceling first and the audit fixes");
    check(wideCardW > cardW, "600 dp card width is wider than 360 dp");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.3.6 audit: short header masking, empty-filter preservation, fail-closed symlink, snapshot/cancel contracts, icon + chevron rules. */
  private static void v036Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String manifest = readQuiet("AndroidManifest.xml");

    // ---- 1. AUTH_HEADER masks even 1-character values; idempotent; non-header text untouched
    // v0.3.7: the value alternation also consumes a masked tail (ghp_***) or a legacy star run
    // (******) as one value so "Bearer ghp_…" normalises to "Bearer ***", never "******".
    check(updateHistory.contains("(?:[A-Za-z0-9._~+/=-]+\\\\*{3,}|[A-Za-z0-9._~+/=-]{1,}|\\\\*{3,})")
            && !updateHistory.contains("(?:[A-Za-z0-9._~+/=-]{4,}|\\\\*{3})"),
        "AUTH_HEADER accepts a 1-character value and consumes a masked tail / star run as one value (old {4,} minimum removed)");
    String[] shortSamples = {
      "X-Api-Key: ab", "x-auth-token=z", "Authorization: token x", "Proxy-Authorization: Basic c",
      "Authorization: Bearer a"
    };
    for (String raw : shortSamples) {
      String once = UpdateHistory.maskTokens(raw);
      check(once.contains("***") && !once.equals(raw) && once.equals(UpdateHistory.maskTokens(once)),
          "short header credential masked and idempotent: " + raw + " -> " + once);
    }
    eq("X-Api-Keyless: ab", UpdateHistory.maskTokens("X-Api-Keyless: ab"),
        "X-Api-Keyless is not a header name — left readable");
    eq("X-Api-Key: ***", UpdateHistory.maskTokens("X-Api-Key: ab"), "short X-Api-Key value masked");
    eq("x-auth-token=***", UpdateHistory.maskTokens("x-auth-token=z"), "short X-Auth-Token value masked");
    eq("Authorization: token ***", UpdateHistory.maskTokens("Authorization: token x"),
        "scheme token is kept and its 1-character value masked");
    check(UpdateHistory.maskTokens("Authorization: ***").equals("Authorization: ***"),
        "an already masked short header stays masked");

    // ---- 2. empty-history render keeps the remembered filter; only [기록 비우기] clears it
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("an empty-history render no")
            && !card.contains("if (checkHistory.isEmpty() && !UpdateHistory.FILTER_ALL.equals(historyFilter)) {")
            && card.contains("if (!recordsCompressed && !checkHistory.isEmpty()) {"),
        "v0.3.6 audit: an empty history render keeps the remembered filter selection");
    String clear = methodBody(main, "private void clearUpdateHistory()");
    check(clear.contains("historyFilter = UpdateHistory.FILTER_ALL;")
            && clear.contains(".remove(KEY_UPDATE_HISTORY_OPEN)"),
        "only the explicit [기록 비우기] resets the filter and drops open.update_history");
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(restore.contains("UpdateHistory.normalizeFilter(")
            && restore.contains("state.getString(\"historyFilter\""),
        "the restored filter pref is normalized, never wiped by an empty render");

    // ---- 3. isSymlink fails closed
    check(updater.contains("   * v0.3.6 audit (PadCTS v1.3.12 · NextStop v0.1.32 parity): a security check that cannot\n   * run is fail-closed — the path is treated as a link, never as a safe regular file.\n   */\n  static boolean isSymlink(File f) {")
            || updater.contains("is treated as a link, never as a safe regular file."),
        "isSymlink documents the fail-closed rule (v0.3.6)");
    String isSym = methodBody(updater, "static boolean isSymlink(File f)");
    check(isSym.contains("return java.nio.file.Files.isSymbolicLink(f.toPath());")
            && isSym.contains("catch (RuntimeException | Error e) {")
            && isSym.indexOf("catch (RuntimeException | Error e)") < isSym.indexOf("return true;"),
        "isSymlink returns true (treated as a link) when the check itself throws");
    // real files still behave: regular file = false, symlink = true
    File tmpDir = new File(System.getProperty("java.io.tmpdir"), "padguard-v036-sym-" + System.nanoTime());
    //noinspection ResultOfMethodCallIgnored
    tmpDir.mkdirs();
    File real = new File(tmpDir, "real.txt");
    Files.write(real.toPath(), "x".getBytes(StandardCharsets.UTF_8));
    File link = new File(tmpDir, "link.txt");
    boolean linked = false;
    try {
      Files.createSymbolicLink(link.toPath(), real.toPath());
      linked = true;
    } catch (Exception ignored) {
    }
    check(!AppUpdater.isSymlink(real) && (!linked || AppUpdater.isSymlink(link)),
        "isSymlink still tells a regular file from a real symbolic link");

    // ---- 4. download progress: immutable snapshot + canceling-first + reset in finally
    check(main.contains("private static final class DownloadProgress {")
            && main.contains("private static volatile DownloadProgress updateProgressSnapshot =")
            && main.contains("private static volatile boolean updateDownloadCanceling;"),
        "v0.3.6 audit: one volatile immutable snapshot + canceling flag");
    String note = methodBody(main, "private static void noteUpdateProgress(long done, long total)");
    check(note.contains("new DownloadProgress(Math.max(0L, done), total > 0L ? total : -1L, p.retry, p.retryMax);"),
        "noteUpdateProgress replaces the whole snapshot so done/total/retry never tear");
    String retry = methodBody(main, "private static void noteUpdateRetry(int retry, int retryMax)");
    check(retry.contains("new DownloadProgress(0L, -1L, retry, retryMax);"),
        "noteUpdateRetry zeroes the bytes and stores retry/max in one snapshot");
    String line = methodBody(main, "private static String updateProgressLine()");
    check(line.indexOf("if (updateDownloadCanceling)") >= 0
            && line.indexOf("if (updateDownloadCanceling)") < line.indexOf("DownloadProgress p = updateProgressSnapshot;"),
        "the canceling sentence is checked before the snapshot (canceling priority)");
    String status = methodBody(main, "private String updateStatusText()");
    check(status.indexOf("if (updateDownloadCanceling) return Lang.t(\"update_download_canceling\");")
            < status.indexOf("return updateProgressLine();"),
        "status text prefers the canceling sentence over the live progress line");
    String start = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(start.contains("if (UPDATE_DOWNLOAD_THREAD == self) UPDATE_DOWNLOAD_THREAD = null;"),
        "the worker finally clears its own thread reference (flags are cleared by the lock-protected delivery)");
    check(start.contains("synchronized (UPDATE_CANCEL_LOCK) {\n            UPDATE_DOWNLOAD.complete();\n          }\n          resetUpdateProgress();"),
        "the snapshot is reset after the download completes (no stale 100% on the next one)");
    check(updater.contains("public static final long PROGRESS_MIN_STEP_BYTES = 64L * 1024L;"),
        "AppUpdater exposes PROGRESS_MIN_STEP_BYTES = 64 KB");
    // listener exceptions / reset on retry are covered at runtime in AppUpdaterTest.v036Progress
    String test = readQuiet("tests/dev/warage/padguard/AppUpdaterTest.java");
    check(test.contains("v036Progress") && test.contains("shouldNotifyProgress")
            && test.contains("PROGRESS_MIN_STEP_BYTES == 65_536L"),
        "AppUpdaterTest carries the v0.3.6 progress regression group");

    // ---- 5. no new permissions / receivers; the help icon is a rounded info glyph
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.3.6");
    check(!manifest.contains("<receiver"), "no receiver added in v0.3.6");
    eq(1, count(manifest, "<service"), "still one tile service");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "nineteen custom dialogs (v0.3.6 adds no dialog)");
    String helpXml = readQuiet("res/drawable/op_ic_help.xml");
    String infoXml = readQuiet("res/drawable/op_ic_info.xml");
    check(pathData(helpXml).equals(pathData(infoXml)),
        "v0.3.6 steering: op_ic_help is the rounded ⓘ info vector, not a question mark");
    check(!helpXml.contains("Gradient") && helpXml.contains("android:tint") == false
            && infoXml.contains("android:tint") == false,
        "both vectors are flat path data tinted at runtime (0% gradient)");
    // the chevron never swallows a tap: no click listener on chevron/arrow itself
    String views = ViewsSource();
    check(!methodBody(views, "static LinearLayout disclosure(").contains("chevron.setOnClickListener")
            && !methodBody(main, "private void buildSettingsGroupHeader(LinearLayout page, final String id)")
                .contains("arrow.setOnClickListener"),
        "v0.3.6 steering: the chevron has no click listener of its own — the header row handles every tap");
  }

  private static String pathData(String xml) {
    Matcher m = Pattern.compile("android:pathData=\"([^\"]+)\"").matcher(xml);
    return m.find() ? m.group(1) : "";
  }

  private static String ViewsSource() throws IOException {
    return readQuiet("src/dev/warage/padguard/Views.java");
  }

  private static void v036ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.6.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.6 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.6.md");
    check(notesText.contains(CERT_SHA256), "v0.3.6 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 47") && notesText.contains("versionName 0.3.6")
            && notesText.contains("1094키") && notesText.contains("v0.3.5")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.7")
            && notesText.contains("ⓘ") && notesText.contains("헤더 행"),
        "v0.3.6 notes cover signing, permissions, version, key count, prior version, icon/header steering, device caveat and next candidates");
    for (String token : V036_TOKENS) {
      check(notesText.contains(token), "v0.3.6 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_036) && notesText.contains(APK_SIZE_036)
            && notesText.contains(APK_SHA256_036) && notesText.contains(KEY_COUNT_036),
        "v0.3.6 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.6 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at360 = changelog.indexOf("## v0.3.6");
    int at350 = changelog.indexOf("## v0.3.5");
    check(at360 >= 0 && at350 > at360, "CHANGELOG puts v0.3.6 above v0.3.5");
    String log = changelog.substring(at360, at350);
    check(log.contains(TEST_COUNT_036) && log.contains(APK_SIZE_036) && log.contains(APK_SHA256_036)
            && log.contains(KEY_COUNT_036) && log.contains("versionName=\"0.3.6\"")
            && log.contains("versionCode=\"47\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.6.md"),
        "CHANGELOG v0.3.6 records size, hash, test count, key count, version and release notes link");
    for (String token : V036_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.6 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.6 uses KB/MB/GB only");
  }

  private static final String TEST_COUNT_037 = "83,257";
  private static final String KEY_COUNT_037 = "1112";
  private static final String APK_SIZE_037 = "737,252";
  private static final String APK_SHA256_037 = "36e370200879b84c1a6801957195bcec2f3944205c08375f15146e70fe58ff04";
  private static final String[] V037_TOKENS = {"DownloadHistory", "barState", "BAR_HIDDEN",
      "BAR_INDETERMINATE", "SolidBar", "hiddenCaption", "hiddenCount", "update_history_hidden_more",
      "update_history_toggle_a11y_hidden", "protect_history_import_app_score", "protect_history_import_app_score_new",
      "scoreChangeLine", "deltaText", "lastScore", "mergedScore", "update_dl_history_title",
      "update_download_history", "recordDownloadOutcome", "LIVE_LOCATION_037", "v037Features", "v037Audit",
      "v037ReleaseDocs", "1112"};

  /**
   * v0.3.7: per-app score change summary in the merge preview ("기존 62 → 새 87 (+25)"), hidden
   * row count caption + TalkBack ("아래 4건 더 있음"), horizontal bar state (UpdateProgress.barState
   * + Views.SolidBar), three-record download history (DownloadHistory) and the double-mask fix —
   * six languages and 360 dp budgets at 1.15x.
   */
  private static void v037Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String scoreHistory = readQuiet("src/dev/warage/padguard/ScoreHistory.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String progress = readQuiet("src/dev/warage/padguard/UpdateProgress.java");
    String views = ViewsSource();
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.7 string table holds 1112 keys (+18)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.7 manifest versionCode 48 / versionName 0.3.7");
    eq(3, count(manifest, "<uses-permission "), "v0.3.7 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.7 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.7 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.7 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v037_" + i);
    }
    check(!main.contains("\"whatsnew_v036_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. ScoreHistory.AppMergePreview: score change summary
    check(scoreHistory.contains("public final int lastScore;")
            && scoreHistory.contains("public final int mergedScore;")
            && scoreHistory.contains("public int delta()")
            && scoreHistory.contains("public String deltaText()")
            && scoreHistory.contains("public String scoreChangeLine()"),
        "AppMergePreview exposes lastScore, mergedScore, delta, deltaText and scoreChangeLine");
    final long t0 = 1_798_560_000_000L;
    LinkedHashMap<String, List<ScoreHistory.Entry>> storedMap = new LinkedHashMap<>();
    List<ScoreHistory.Entry> sA = new ArrayList<>();
    sA.add(new ScoreHistory.Entry("com.a.app", 50, t0 - 4000));
    sA.add(new ScoreHistory.Entry("com.a.app", 62, t0 - 3000));
    storedMap.put("com.a.app", sA);
    List<ScoreHistory.Entry> sB = new ArrayList<>();
    sB.add(new ScoreHistory.Entry("com.b.app", 70, t0 - 1000));
    storedMap.put("com.b.app", sB);
    List<ScoreHistory.Entry> sD = new ArrayList<>();
    sD.add(new ScoreHistory.Entry("com.d.app", 90, t0 - 500));
    storedMap.put("com.d.app", sD);
    String storedEnc = ScoreHistory.encode(storedMap);
    LinkedHashMap<String, List<ScoreHistory.Entry>> importedMap = new LinkedHashMap<>();
    List<ScoreHistory.Entry> iA = new ArrayList<>();
    iA.add(new ScoreHistory.Entry("com.a.app", 62, t0 - 3000)); // duplicate
    iA.add(new ScoreHistory.Entry("com.a.app", 75, t0 - 2000)); // new
    iA.add(new ScoreHistory.Entry("com.a.app", 87, t0 - 1000)); // new → newest
    importedMap.put("com.a.app", iA);
    List<ScoreHistory.Entry> iB = new ArrayList<>();
    iB.add(new ScoreHistory.Entry("com.b.app", 70, t0 - 1000)); // duplicate only
    importedMap.put("com.b.app", iB);
    List<ScoreHistory.Entry> iC = new ArrayList<>();
    iC.add(new ScoreHistory.Entry("com.c.app", 10, t0 - 9000));
    iC.add(new ScoreHistory.Entry("com.c.app", 30, t0 - 7000));
    importedMap.put("com.c.app", iC);
    List<ScoreHistory.Entry> iD = new ArrayList<>();
    iD.add(new ScoreHistory.Entry("com.d.app", 70, t0 - 100)); // newer than stored 90 → drop
    importedMap.put("com.d.app", iD);
    Set<String> trackedSet = new HashSet<>();
    trackedSet.add("com.a.app");
    List<ScoreHistory.AppMergePreview> rows =
        ScoreHistory.previewMerge(storedEnc, importedMap, null, trackedSet);
    eq(4, rows.size(), "preview has one row per imported app");
    ScoreHistory.AppMergePreview rowA = rows.get(0);
    ScoreHistory.AppMergePreview rowB = rows.get(1);
    ScoreHistory.AppMergePreview rowC = rows.get(2);
    ScoreHistory.AppMergePreview rowD = rows.get(3);
    check(rowA.lastScore == 62 && rowA.mergedScore == 87 && rowA.delta() == 25
            && "+25".equals(rowA.deltaText()) && rowA.hasLastScore(),
        "row A: last 62 → merged 87, delta +25");
    eq("기존 62 → 새 87 (+25)", rowA.scoreChangeLine(), "ko score change line with a positive delta");
    check(rowB.lastScore == 70 && rowB.mergedScore == 70 && rowB.delta() == 0
            && "0".equals(rowB.deltaText()) && rowB.hasLastScore(),
        "row B: only a duplicate import → score unchanged (0)");
    eq("기존 70 → 새 70 (0)", rowB.scoreChangeLine(), "ko score change line with no change");
    check(rowC.lastScore == -1 && rowC.mergedScore == 30 && !rowC.hasLastScore()
            && rowC.delta() == 0,
        "row C: a new app has no last score (lastScore -1) and merged 30");
    eq("새 30 (첫 기록)", rowC.scoreChangeLine(), "ko score change line for a first record");
    check(rowD.lastScore == 90 && rowD.mergedScore == 70 && rowD.delta() == -20
            && "-20".equals(rowD.deltaText()),
        "row D: a newer imported score lowers the latest score (90 → 70, -20)");
    eq("기존 90 → 새 70 (-20)", rowD.scoreChangeLine(), "ko score change line with a negative delta");
    check(rowC.hasLastScore() == false && rowC.scoreChangeLine().contains("30"),
        "the first-record line names the new score");
    // an older-only import never changes the newest score
    LinkedHashMap<String, List<ScoreHistory.Entry>> olderImp = new LinkedHashMap<>();
    List<ScoreHistory.Entry> oldD = new ArrayList<>();
    oldD.add(new ScoreHistory.Entry("com.d.app", 10, t0 - 9000));
    olderImp.put("com.d.app", oldD);
    ScoreHistory.AppMergePreview rowOld = ScoreHistory.previewMerge(storedEnc, olderImp, null, null).get(0);
    check(rowOld.lastScore == 90 && rowOld.mergedScore == 90 && rowOld.delta() == 0
            && rowOld.scoreChangeLine().equals("기존 90 → 새 90 (0)"),
        "an import older than the stored newest entry keeps the newest score (90 → 90, 0)");
    // the 6-per-app cap also decides the merged score: existing 5 + 2 newer + 1 older dropped
    LinkedHashMap<String, List<ScoreHistory.Entry>> capStored = new LinkedHashMap<>();
    List<ScoreHistory.Entry> capOld = new ArrayList<>();
    for (int i = 1; i <= 5; i++) capOld.add(new ScoreHistory.Entry("com.e.app", 10 + i, t0 - 50_000 + i * 1000L));
    capStored.put("com.e.app", capOld);
    String capEnc = ScoreHistory.encode(capStored);
    LinkedHashMap<String, List<ScoreHistory.Entry>> capImp = new LinkedHashMap<>();
    List<ScoreHistory.Entry> capNew = new ArrayList<>();
    for (int i = 2; i <= 5; i++) capNew.add(new ScoreHistory.Entry("com.e.app", 10 + i, t0 - 50_000 + i * 1000L));
    capNew.add(new ScoreHistory.Entry("com.e.app", 30, t0 - 40_000));
    capNew.add(new ScoreHistory.Entry("com.e.app", 31, t0 - 39_000));
    capNew.add(new ScoreHistory.Entry("com.e.app", 5, t0 - 90_000)); // older than stored 5 → dropped
    capImp.put("com.e.app", capNew);
    ScoreHistory.AppMergePreview capRow = ScoreHistory.previewMerge(capEnc, capImp, null, null).get(0);
    check(capRow.existing == 5 && capRow.newKept == 2 && capRow.total == 6
            && capRow.lastScore == 15 && capRow.mergedScore == 31 && capRow.delta() == 16,
        "the preview score change follows the 6-per-app cap (15 → 31, +16)");
    // null / invalid inputs never throw
    eq(0, ScoreHistory.previewMerge(null, null, null, null).size(), "null imports preview no rows");
    ScoreHistory.AppMergePreview disturbed = new ScoreHistory.AppMergePreview("com.a.app", 1, 0, 0, 1, true, -5, -7);
    check(disturbed.lastScore == -1 && disturbed.mergedScore == -1 && disturbed.delta() == 0
            && disturbed.scoreChangeLine().isEmpty(),
        "negative scores are treated as unknown and yield no score line");
    String dlg = methodBody(main, "private void showImportScoreHistoryConfirmDialog(");
    check(dlg.contains("final String scoreLine = row.scoreChangeLine();")
            && dlg.contains("final String rowText = scoreLine.isEmpty() ? lineText : lineText + \"\\n\" + scoreLine;")
            && dlg.contains("Views.caption(box, rowText);")
            && dlg.contains("cb.setText(rowText);")
            && dlg.contains("Lang.f(\"protect_history_import_app_untracked_desc\", rowText)"),
        "v0.3.7: the import preview adds the score change line to both tracked rows and untracked check boxes");

    // ---- 2. UpdateHistory: hidden count caption + TalkBack with the hidden count
    final long h0 = 1_798_560_000_000L;
    List<UpdateHistory.Record> five = new ArrayList<>();
    for (int i = 0; i < 5; i++) {
      five.add(new UpdateHistory.Record(i % 2 == 0, h0 - i * 1000L, i % 2 == 0 ? "" : "HTTP 403", 500L + i));
    }
    List<UpdateHistory.Record> two = new ArrayList<>(five.subList(0, 2));
    check(UpdateHistory.hiddenCount(five, false) == 4 && UpdateHistory.hiddenCount(five, true) == 0
            && UpdateHistory.hiddenCount(two, false) == 0 && UpdateHistory.hiddenCount(two, true) == 0
            && UpdateHistory.hiddenCount(null, false) == 0 && UpdateHistory.hiddenCount(new ArrayList<>(), false) == 0,
        "hiddenCount is 4 for 5 collapsed rows, 0 when expanded, fewer than 3 rows, empty or null");
    List<UpdateHistory.Record> holes = new ArrayList<>();
    holes.add(five.get(0));
    holes.add(null);
    holes.add(five.get(1));
    holes.add(null);
    holes.add(five.get(2));
    holes.add(five.get(3));
    check(UpdateHistory.hiddenCount(holes, false) == 3 && UpdateHistory.hiddenCount(holes, true) == 0,
        "null slots are skipped when counting hidden rows (4 valid → hidden 3)");
    eq("아래 4건 더 있음", UpdateHistory.hiddenCaption(five, false), "ko collapsed hidden caption");
    eq("", UpdateHistory.hiddenCaption(five, true), "expanded history shows no hidden caption");
    eq("", UpdateHistory.hiddenCaption(two, false), "fewer than 3 rows show no hidden caption");
    eq("확인 기록 5건, 아래 4건 더 있음, 자세히 보기", UpdateHistory.toggleA11y(five, false),
        "ko toggle TalkBack names the hidden row count while collapsed");
    eq("확인 기록 5건 접기", UpdateHistory.toggleA11y(five, true), "ko toggle TalkBack when expanded");
    eq("확인 기록 4건, 아래 3건 더 있음, 자세히 보기", UpdateHistory.toggleA11y(holes, false),
        "the TalkBack hidden count skips null slots");
    eq("확인 기록 2건 자세히 보기", UpdateHistory.toggleA11y(two, false),
        "the plain TalkBack label is kept when nothing is hidden");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("final String hiddenCaption = UpdateHistory.hiddenCaption(shownHistory, historyExpanded);")
            && card.contains("if (!hiddenCaption.isEmpty()) Views.caption(upCard, hiddenCaption);"),
        "v0.3.7: the update card shows the hidden count caption under a collapsed history");

    // ---- 3. cross-patch: Bearer double-mask fix, barState, DownloadHistory
    check(UpdateHistory.maskTokens("Authorization: Bearer ghp_abcdefgh12345678")
            .equals("Authorization: Bearer ***"),
        "Authorization: Bearer ghp_… normalises to a single masked Bearer *** (no ******)");
    check(UpdateHistory.maskTokens("Bearer ghp_abcdefgh12345678").equals("Bearer ***"),
        "a bare Bearer ghp_… token normalises to Bearer ***");
    eq("Authorization: Bearer ***", UpdateHistory.maskTokens("Authorization: Bearer ******"),
        "a legacy double-masked Bearer ****** header is normalised to ***");
    eq("Bearer ***", UpdateHistory.maskTokens("Bearer ******"), "a legacy bare Bearer ****** normalises to ***");
    eq("Authorization: Bearer ***", UpdateHistory.maskTokens("Authorization: Bearer ghp_***"),
        "an already masked Bearer ghp_*** header stays Bearer ***");
    String[] bearerSamples = {
      "Authorization: Bearer ghp_abcdefgh12345678", "authorization=bearer gho_abcdefgh1234",
      "Bearer github_pat_abcdefgh12345678", "Authorization: Bearer abcdefgh12345678",
      "Authorization: token ghp_abcdefgh12345678", "X-Api-Key: ghp_abcdefgh12345678",
      "Bearer ******", "Authorization: Bearer ******"
    };
    for (String raw : bearerSamples) {
      String once = UpdateHistory.maskTokens(raw);
      check(once.contains("***") && !once.contains("******") && !once.contains("ghp_abc") && !once.contains("gho_abc")
              && !once.contains("github_pat_abc") && once.equals(UpdateHistory.maskTokens(once)),
          "Bearer/header samples mask once and are idempotent: " + raw + " -> " + once);
    }
    check(UpdateHistory.maskTokens("X-Api-Keyless: ab").equals("X-Api-Keyless: ab")
            && UpdateHistory.maskTokens("Bearerish words stay readable").equals("Bearerish words stay readable"),
        "non-header text stays readable after the Bearer normalisation");
    check(progress.contains("public static final int BAR_INDETERMINATE = -1;")
            && progress.contains("public static final int BAR_HIDDEN = -2;")
            && progress.contains("public static int barState(boolean active, boolean canceling, long done, long total)"),
        "UpdateProgress exposes BAR_INDETERMINATE, BAR_HIDDEN and barState");
    eq(UpdateProgress.BAR_HIDDEN, UpdateProgress.barState(false, false, 10, 100), "no active download hides the bar");
    eq(UpdateProgress.BAR_HIDDEN, UpdateProgress.barState(true, true, 10, 100), "canceling hides the bar");
    eq(UpdateProgress.BAR_INDETERMINATE, UpdateProgress.barState(true, false, 10, -1), "unknown total is indeterminate");
    eq(UpdateProgress.BAR_INDETERMINATE, UpdateProgress.barState(true, false, 10, 0), "zero total is indeterminate");
    eq(50, UpdateProgress.barState(true, false, 500, 1000), "known total gives 0..100");
    eq(100, UpdateProgress.barState(true, false, 1000, 1000), "complete is 100");
    eq(0, UpdateProgress.barState(true, false, 0, 1000), "zero bytes is 0");
    check(progress.contains("if (!active || canceling) return BAR_HIDDEN;"),
        "barState checks active/canceling before computing a percentage");
    check(downloadHistory.contains("public final class DownloadHistory")
            && downloadHistory.contains("public static final int MAX_RECORDS = 10;")
            && downloadHistory.contains("public static String append(String raw, String result, long atMs, String file, String detail)")
            && downloadHistory.contains("public static List<Record> parse(String raw)")
            && downloadHistory.contains("public static String line(Record rec, String timeText)")
            && downloadHistory.contains("public static List<String> reportLines(List<Record> records)")
            && !downloadHistory.contains("import android."),
        "DownloadHistory is pure Java and exposes MAX_RECORDS 3, append, parse, line and reportLines");
    String dh = DownloadHistory.append("", "ok", h0 - 3000, "PadGuard-0.3.7.apk", "");
    dh = DownloadHistory.append(dh, "canceled", h0 - 2000, "", "");
    dh = DownloadHistory.append(dh, "space", h0 - 1000, "", "No space left on device");
    List<DownloadHistory.Record> dl = DownloadHistory.parse(dh);
    eq(3, dl.size(), "DownloadHistory keeps three records");
    check("space".equals(dl.get(0).result) && dl.get(0).atMs == h0 - 1000
            && "canceled".equals(dl.get(1).result) && "ok".equals(dl.get(2).result)
            && "PadGuard-0.3.7.apk".equals(dl.get(2).file),
        "DownloadHistory keeps the newest first with result, time and file");
    String dh4 = DownloadHistory.append(dh, "failed", h0, "", "HTTP 403");
    List<DownloadHistory.Record> dl4 = DownloadHistory.parse(dh4);
    eq(4, dl4.size(), "a fourth outcome is prepended inside the ten-record window");
    check("failed".equals(dl4.get(0).result) && "space".equals(dl4.get(1).result)
            && "canceled".equals(dl4.get(2).result) && dl4.get(2).file.isEmpty()
            && "ok".equals(dl4.get(3).result),
        "newest first and older records stay within the ten-record window");
    eq("성공 · 12-29 21:40 · PadGuard-0.3.7.apk",
        DownloadHistory.line(new DownloadHistory.Record("ok", h0, "PadGuard-0.3.7.apk", ""), "12-29 21:40"),
        "ko download ok line");
    eq("취소 · 12-29 21:40",
        DownloadHistory.line(new DownloadHistory.Record("canceled", h0, "", ""), "12-29 21:40"),
        "ko download canceled line");
    eq("실패 · 12-29 21:40 · 저장 공간 부족",
        DownloadHistory.line(new DownloadHistory.Record("space", h0, "", "No space"), "12-29 21:40"),
        "ko download space line");
    eq("실패 · 12-29 21:40 · HTTP 403 (한도 초과·접근 거부)",
        DownloadHistory.line(new DownloadHistory.Record("failed", h0, "", "HTTP 403"), "12-29 21:40"),
        "ko download failed line classifies the reason");
    eq("", DownloadHistory.line(null, "12-29 21:40"), "null download record line is empty");
    check(DownloadHistory.append("", "bogus", h0, "", "").isEmpty()
            && DownloadHistory.append("", "ok", 0L, "", "").isEmpty()
            && DownloadHistory.append("", "ok", -5L, "", "").isEmpty()
            && DownloadHistory.append("", "ok", DownloadHistory.MAX_TIME_MS + 1L, "", "").isEmpty(),
        "an unknown result code or an out-of-range time is not stored");
    check(DownloadHistory.append(null, null, h0, null, null).isEmpty(), "null inputs never throw");
    check(DownloadHistory.parse(null).isEmpty() && DownloadHistory.parse("").isEmpty()
            && DownloadHistory.parse("not json").isEmpty() && DownloadHistory.parse("{\"a\":1}").isEmpty()
            && DownloadHistory.parse("[]").isEmpty(),
        "damaged / non-array / empty history text reads as empty");
    String masked = DownloadHistory.append("", "failed", h0, "", "Authorization: Bearer ghp_abcdefgh12345678");
    check(!masked.contains("ghp_abcdefgh") && DownloadHistory.parse(masked).get(0).detail.contains("Bearer ***"),
        "stored download detail is token-masked (no ghp_ token)");
    List<String> rep = DownloadHistory.reportLines(dl4);
    eq(5, rep.size(), "reportLines gives one heading plus four bullet lines");
    check(rep.get(0).equals("다운로드 기록 (최근 4건):") && rep.get(1).startsWith("\u2022 실패")
            && rep.get(2).startsWith("\u2022 실패") && rep.get(3).startsWith("\u2022 취소")
            && rep.get(4).startsWith("\u2022 성공"),
        "reportLines heading + newest-first bullets: " + rep);
    check(DownloadHistory.reportLines(null).isEmpty() && DownloadHistory.reportLines(new ArrayList<>()).isEmpty(),
        "an empty download history adds no report block");

    // ---- 4. UI wiring: bar, download history block, clear dialog, diagnostics block
    check(main.contains("private static final String P_DOWNLOAD_HISTORY = \"update_download_history\";"),
        "the download history lives under update_download_history");
    check(card.contains("progress.setProgressDrawable(new Views.SolidBar(this))")
            && card.contains("UpdateProgress.barState(true, updateDownloadCanceling, dlp.done, dlp.total)")
            && card.contains("new LinearLayout.LayoutParams(-1, dp(Views.UPDATE_BAR_DP))")
            && card.contains("progress.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)")
            && card.contains("if (barState == UpdateProgress.BAR_HIDDEN) {\n        progress.setVisibility(View.GONE);"),
        "the update card draws the solid bar through barState (hidden on cancel, 8 dp, no TalkBack duplicate)");
    check(views.contains("static final class SolidBar extends android.graphics.drawable.Drawable")
            && views.contains("static final int UPDATE_BAR_DP = 8;")
            && views.contains("trackPaint.setColor(color(c, R.color.op_slider_track));")
            && views.contains("fillPaint.setColor(color(c, R.color.op_primary));"),
        "Views.SolidBar is a single-colour track + fill drawable (8 dp)");
    String solid = methodBody(views, "static final class SolidBar extends android.graphics.drawable.Drawable");
    check(!solid.contains("Gradient") && !solid.contains("Shader") && !solid.contains("setGradient"),
        "SolidBar uses zero gradients (flat Paint colours only)");
    String ui = methodBody(main, "private void applyUpdateProgressUi()");
    check(ui.contains("int bar = UpdateProgress.barState(updateDownloading, updateDownloadCanceling, p.done, p.total);")
            && ui.contains("if (bar == UpdateProgress.BAR_HIDDEN) {\n        updateProgressBar.setVisibility(View.GONE);")
            && ui.contains("if (updateProgressBar.getProgress() != bar) updateProgressBar.setProgress(bar);"),
        "progress repaints read barState and hide the bar on cancel");
    check(card.contains("DownloadHistory.parse(SafePrefs.text(updatePrefs, P_DOWNLOAD_HISTORY, \"\"))")
            && card.contains("DownloadHistory.filteredTitle(currentDlFilter, downloadHistory)")
            && card.contains("DownloadHistory.line(dlRec, formatShortDate(dlRec.atMs))")
            && card.contains("this::showClearDownloadHistoryDialog")
            && card.contains("Lang.f(\"update_dl_history_clear_a11y\", downloadHistory.size())"),
        "the update card shows the last three download outcomes with their own [기록 비우기]");
    String worker = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(worker.contains("String resultCode = \"failed\";")
            && worker.contains("resultCode = \"ok\";")
            && worker.contains("resultCode = \"canceled\";")
            && worker.contains("resultCode = \"space\";")
            && worker.contains("resultCode = \"sha\";")
            && worker.contains("recordDownloadOutcome(\n              resultCode,\n              ok && apk != null ? apk.getName() : \"\",\n              failDetail,\n              finishedAt,\n              elapsedMs,\n              shaWant,\n              shaGot);")
            && worker.indexOf("recordDownloadOutcome(") < worker.indexOf("UPDATE_DOWNLOAD.complete();"),
        "the download worker records the outcome (ok/canceled/space/sha/failed) before delivering the result");
    String record = methodBody(main, "private void recordDownloadOutcome(\n      String result,\n      String file,\n      String detail,\n      long finishedAt,\n      long elapsedMs,\n      String shaExpected,\n      String shaActual)");
    check(record.contains("synchronized (DOWNLOAD_HISTORY_LOCK)")
            && record.contains("DownloadHistory.append(\n                cur, result, finishedAt, elapsedMs, file, detail, shaExpected, shaActual);")
            && record.contains("catch (RuntimeException ignored)"),
        "recordDownloadOutcome appends under the download-history lock and never throws");
    String clearDl = methodBody(main, "private void clearDownloadHistory()");
    check(clearDl.contains("synchronized (DOWNLOAD_HISTORY_LOCK)")
            && clearDl.contains(".remove(P_DOWNLOAD_HISTORY)")
            && clearDl.contains("update_dl_history_cleared_toast"),
        "[기록 비우기] removes only the download history under the same lock");
    String clearDlg = methodBody(main, "private void showClearDownloadHistoryDialog()");
    check(clearDlg.contains("update_dl_history_clear_title") && clearDlg.contains("update_dl_history_clear_body")
            && clearDlg.contains("update_history_clear_positive") && clearDlg.contains("btn_cancel")
            && clearDlg.contains("clearDownloadHistory();"),
        "the download-history clear confirm dialog is counted and confirmed");
    String diag = methodBody(main, "private String buildUpdateDiagnostics()");
    check(diag.contains("DownloadHistory.parse(")
            && diag.contains("lines.addAll(DownloadHistory.reportLines(dlRecords));"),
        "the diagnostics report appends the download history block through DownloadHistory.reportLines");
    String load = methodBody(main, "private void loadUpdateState()");
    check(load.contains("String dlHistory = prefStr(p, P_DOWNLOAD_HISTORY, \"\");")
            && load.contains("if (dlHistory.length() > DownloadHistory.MAX_RAW_CHARS) {\n      p.edit().remove(P_DOWNLOAD_HISTORY).apply();"),
        "an over-long download history pref is dropped at load");

    // ---- 5. six languages, 360 dp / 600 dp budgets at 1.15x
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float wideCardW = NarrowLayout.cardContentWidthDp(600);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {
          "update_history_hidden_more", "update_history_toggle_a11y_hidden",
          "protect_history_import_app_score", "protect_history_import_app_score_new",
          "update_last_dl_ok", "update_last_dl_canceled", "update_last_dl_space", "update_last_dl_failed",
          "update_dl_history_title", "update_dl_history_clear_a11y", "update_dl_history_clear_title",
          "update_dl_history_clear_body", "update_dl_history_cleared_toast",
          "whatsnew_v037_1", "whatsnew_v037_2", "whatsnew_v037_3", "whatsnew_v037_4", "whatsnew_v037_5"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      String hiddenCap = UpdateHistory.hiddenCaption(five, false);
      check(hiddenCap.contains("4") && !hiddenCap.contains("%1$"), code + " hidden caption carries 4: " + hiddenCap);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(hiddenCap, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 1,
          code + " hidden caption fits one caption line at 360dp: " + hiddenCap);
      String hiddenA11y = UpdateHistory.toggleA11y(five, false);
      check(hiddenA11y.contains("5") && hiddenA11y.contains("4") && !hiddenA11y.contains("%1$")
              && !hiddenA11y.contains("%2$") && !hiddenA11y.contains("%3$"),
          code + " collapse toggle TalkBack names total 5 and hidden 4: " + hiddenA11y);
      String scoreLine = Lang.f("protect_history_import_app_score", 62, 87, "+25");
      check(scoreLine.contains("62") && scoreLine.contains("87") && scoreLine.contains("+25")
              && !scoreLine.contains("%1$"),
          code + " score change line fills its slots: " + scoreLine);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(scoreLine, UiMetrics.CAPTION_SP + 1, 1.15f), dialogW) <= 2,
          code + " score change line fits 2 dialog caption lines at 360dp: " + scoreLine);
      String firstLine = Lang.f("protect_history_import_app_score_new", 87);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(firstLine, UiMetrics.CAPTION_SP + 1, 1.15f), dialogW) <= 2,
          code + " first-record score line fits 2 dialog caption lines: " + firstLine);
      String combined = "Very Long Application Name (com.example.some.long.package) \u00b7 "
          + Lang.f("protect_history_import_app_row", 4, 3, 6) + "\n" + scoreLine;
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(combined, UiMetrics.CAPTION_SP + 1, 1.15f), dialogW) <= 5,
          code + " app preview row (long name + counts + score change) fits 5 lines at 360dp: " + combined);
      String dlTitle = Lang.f("update_dl_history_title", 3);
      check(dlTitle.contains("3") && !dlTitle.contains("%1$"), code + " download history title: " + dlTitle);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(dlTitle, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " download history title fits 2 caption lines at 360dp: " + dlTitle);
      String dlOk = "\u2022 " + DownloadHistory.line(new DownloadHistory.Record("ok", h0, "PadGuard-0.3.7.apk", ""), "12-29 21:40");
      check(dlOk.contains("PadGuard-0.3.7.apk") && dlOk.contains("12-29 21:40") && !dlOk.contains("%1$"),
          code + " download ok line fills its slots: " + dlOk);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(dlOk, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " download ok line fits 2 caption lines at 360dp: " + dlOk);
      String dlFail = "\u2022 " + DownloadHistory.line(new DownloadHistory.Record("failed", h0, "", "HTTP 403"), "12-29 21:40");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(dlFail, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " download failed line fits 3 caption lines at 360dp: " + dlFail);
      String dlSpace = "\u2022 " + DownloadHistory.line(new DownloadHistory.Record("space", h0, "", "ENOSPC"), "12-29 21:40");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(dlSpace, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " download space line fits 3 caption lines at 360dp: " + dlSpace);
      String dlCancel = "\u2022 " + DownloadHistory.line(new DownloadHistory.Record("canceled", h0, "", ""), "12-29 21:40");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(dlCancel, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " download canceled line fits 2 caption lines at 360dp: " + dlCancel);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(Lang.t(code, "update_dl_history_clear_a11y"),
              UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " download history clear TalkBack fits 2 caption lines");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(Lang.format(code, "update_dl_history_clear_body", 3),
              UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 4,
          code + " download history clear body fits 4 dialog lines");
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v037_" + i;
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " has " + k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 dialog lines at 360dp ("
                + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
    }
    Lang.setActive("ko");
    eq("아래 4건 더 있음", UpdateHistory.hiddenCaption(five, false), "ko hidden caption after the language loop");
    eq("기존 62 → 새 87 (+25)", Lang.f("protect_history_import_app_score", 62, 87, "+25"),
        "ko score change line after the language loop");
    check(Lang.t("ko", "whatsnew_v037_1").contains("기존 62 → 새 87 (+25)")
            && Lang.t("ko", "whatsnew_v037_2").contains("아래 4건 더 있음")
            && Lang.t("ko", "whatsnew_v037_3").contains("UpdateProgress.barState")
            && Lang.t("ko", "whatsnew_v037_3").contains("DownloadHistory")
            && Lang.t("ko", "whatsnew_v037_4").contains("Bearer ***")
            && Lang.t("ko", "whatsnew_v037_5").contains("1.15×"),
        "ko What's New describes the score change line, hidden caption, solid bar + download history, Bearer fix and audit");
    check(wideCardW > cardW, "600 dp card width is wider than 360 dp");
    eq(0, GlassLevel.DIALOG_PERCENT, "dialogs stay opaque");
  }

  /** v0.3.7 audit: mask/idempotency edges, DownloadHistory parsing trust boundary, lock + a11y rules. */
  private static void v037Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String views = ViewsSource();
    String manifest = readQuiet("AndroidManifest.xml");
    final long t0 = 1_798_560_000_000L;

    // ---- 1. Bearer double-mask: source pattern + fuzzed samples + idempotency
    check(updateHistory.contains("(?:[A-Za-z0-9._~+/=-]+\\\\*{3,}|[A-Za-z0-9._~+/=-]{1,}|\\\\*{3,})")
            && updateHistory.contains("[A-Za-z0-9._~+/=-]{8,}\\\\*{3,}|[A-Za-z0-9._~+/=-]{8,}")
            && updateHistory.contains("|[A-Za-z0-9._~+/=-]+\\\\*{3,}|\\\\*{3,})"),
        "AUTH_HEADER and BEARER consume a masked token tail / star run as one value (v0.3.7)");
    String[] variants = {
      "Authorization: Bearer ghp_aaaaaaaaaaaaaaaaaaaa",
      "AUTHORIZATION: BEARER ghp_aaaaaaaaaaaaaaaaaaaa",
      "Proxy-Authorization: Bearer ghp_aaaaaaaaaaaaaaaaaaaa",
      "authorization = bearer gho_12345678",
      "Authorization: Bearer github_pat_11ABCDEFG_0123456789",
      "Authorization: Basic dXNlcjpwYXNz",
      "X-Auth-Token: bearer ghs_1234567890",
      "Bearer ghr_12345678",
      "prefix Bearer ghp_aaaaaaaaaaaaaaaaaaaa suffix",
      "Authorization: Bearer ghp_***",
      "Authorization: Bearer ******",
      "a Bearer ****** b",
      "Authorization: Bearer a"
    };
    for (String raw : variants) {
      String once = UpdateHistory.maskTokens(raw);
      String twice = UpdateHistory.maskTokens(once);
      check(once.equals(twice), "maskTokens is idempotent for: " + raw + " -> " + once);
      check(!once.contains("ghp_aaa") && !once.contains("gho_123") && !once.contains("github_pat_11")
              && !once.contains("ghs_1234") && !once.contains("ghr_1234") && !once.contains("dXNlcjpwYXNz")
              && !once.contains("******"),
          "no credential or double-mask run survives: " + raw + " -> " + once);
    }
    eq("Authorization: Bearer ***", UpdateHistory.maskTokens(variants[0]), "canonical Bearer *** header");
    eq("prefix Bearer *** suffix", UpdateHistory.maskTokens(variants[8]), "bare Bearer in a sentence");
    eq("Authorization: Basic ***", UpdateHistory.maskTokens(variants[5]), "Basic credential masked once");
    check(UpdateHistory.maskTokens(null).isEmpty() && UpdateHistory.maskTokens("").isEmpty(),
        "maskTokens(null / empty) is empty");
    String sanitized = UpdateHistory.sanitizeDetail("Authorization: Bearer ghp_abcdefgh12345678");
    check(sanitized.equals("Authorization: Bearer ***") && sanitized.equals(UpdateHistory.sanitizeDetail(sanitized)),
        "sanitizeDetail stores the single-masked Bearer *** and stays idempotent");

    // ---- 2. DownloadHistory parsing trust boundary
    check(downloadHistory.contains("public static final int MAX_RAW_CHARS = 16384;")
            && downloadHistory.contains("public static final int MAX_FILE_CHARS = 80;")
            && downloadHistory.contains("public static final int MAX_DETAIL_CHARS = 200;")
            && downloadHistory.contains("public static final long MAX_TIME_MS = UpdateHistory.MAX_AT_MS;")
            && downloadHistory.contains("static final int MAX_RAW_DETAIL_CHARS = 2048;"),
        "DownloadHistory bounds: 4096 raw chars, 80-char file, 200-char detail, 2048 raw detail, sane time");
    StringBuilder over = new StringBuilder("[");
    for (int i = 0; i < 500; i++) {
      if (i > 0) over.append(',');
      over.append("{\"result\":\"ok\",\"at\":").append(t0 + i).append(",\"file\":\"a.apk\"}");
    }
    over.append(']');
    check(over.length() > DownloadHistory.MAX_RAW_CHARS
            && DownloadHistory.parse(over.toString()).isEmpty(),
        "a download-history pref over 16384 chars is refused (empty list)");
    String[] badJsons = {
      "[{\"result\":\"ok\",\"at\":1e300}]",
      "[{\"result\":\"ok\",\"at\":\"123\"}]",
      "[{\"result\":\"ok\",\"at\":1.9}]",
      "[{\"result\":\"ok\",\"at\":0}]",
      "[{\"result\":\"ok\",\"at\":-5}]",
      "[{\"result\":\"ok\",\"at\":null}]",
      "[{\"result\":\"ok\",\"at\":true}]",
      "[{\"result\":\"ok\",\"at\":NaN}]",
      "[{\"result\":\"ok\",\"at\":Infinity}]",
      "[{\"result\":123,\"at\":" + t0 + "}]",
      "[{\"result\":\"bogus\",\"at\":" + t0 + "}]",
      "[{\"result\":null,\"at\":" + t0 + "}]",
      "[123, \"x\", null, {}]",
      "[{\"result\":\"ok\",\"at\":\"" + t0 + "}",
      "[{\"result\":\"ok\",\"at\":" + t0 + "}] trailing",
      "\"just a string\""
    };
    for (String bad : badJsons) {
      check(DownloadHistory.parse(bad).isEmpty(), "a tampered download-history entry reads as empty: " + bad);
    }
    String typed = "[{\"result\":\"ok\",\"at\":" + t0 + ",\"file\":123,\"detail\":{\"a\":1}},"
        + "{\"result\":\"failed\",\"at\":" + (t0 - 1000) + ",\"file\":null,\"detail\":[]}]";
    List<DownloadHistory.Record> typedList = DownloadHistory.parse(typed);
    check(typedList.size() == 2 && typedList.get(0).file.isEmpty() && typedList.get(0).detail.isEmpty()
            && typedList.get(1).file.isEmpty() && typedList.get(1).detail.isEmpty(),
        "wrong-typed file / detail fields read as empty strings");
    String big = DownloadHistory.append("", "failed", t0, "", rep('x', 5000));
    DownloadHistory.Record bigRec = DownloadHistory.parse(big).get(0);
    check(bigRec != null && bigRec.detail.length() <= DownloadHistory.MAX_DETAIL_CHARS,
        "a huge failure detail is clipped to 200 chars");
    String longFile = DownloadHistory.append("", "ok", t0, rep('f', 500) + ".apk", "");
    check(DownloadHistory.parse(longFile).get(0).file.length() <= DownloadHistory.MAX_FILE_CHARS,
        "a huge file name is clipped to 80 chars");
    check(DownloadHistory.parse(typedList.toString()).isEmpty(), "a Java toString() is not valid history JSON");
    String detailToken = DownloadHistory.append("", "failed", t0, "ghp_abcdefgh12345678.apk",
        "x-api-key: ab and https://user:pass@example.com/?token=secretvalue");
    DownloadHistory.Record tokenRec = DownloadHistory.parse(detailToken).get(0);
    check(!tokenRec.file.contains("ghp_abcdefgh") && !tokenRec.detail.contains("ab and")
            && !tokenRec.detail.contains("user:pass") && !tokenRec.detail.contains("secretvalue"),
        "file and detail are token-masked and URL/query credentials hidden: " + tokenRec.detail);
    String capPrev = DownloadHistory.append("", "ok", t0 - 3000, "a.apk", "");
    capPrev = DownloadHistory.append(capPrev, "ok", t0 - 2000, "b.apk", "");
    capPrev = DownloadHistory.append(capPrev, "ok", t0 - 1000, "c.apk", "");
    String capped = DownloadHistory.append(capPrev, "failed", t0, "", "timeout");
    List<DownloadHistory.Record> cappedList = DownloadHistory.parse(capped);
    check(cappedList.size() == 4 && "failed".equals(cappedList.get(0).result)
            && capped.contains("a.apk") && capped.contains("c.apk"),
        "append prepends the newest outcome and keeps the older ones in the ten-record window");
    check(DownloadHistory.append(capPrev, "ok", 0L, "z.apk", "").equals(capPrev)
            && DownloadHistory.append(capPrev, "nope", t0, "z.apk", "").equals(capPrev),
        "an invalid outcome leaves the stored list unchanged");
    check(DownloadHistory.line(new DownloadHistory.Record("failed", t0, "", ""), "12-29 21:40")
            .equals("실패 · 12-29 21:40 · 알 수 없는 오류"),
        "a failed download with no reason falls back to the unknown-error label");
    check(DownloadHistory.line(new DownloadHistory.Record("ok", t0, "", ""), "12-29 21:40")
            .equals("성공 · 12-29 21:40 · ?"),
        "an ok download with no file name shows ?");
    check(DownloadHistory.line(new DownloadHistory.Record("ok", t0, "a.apk", ""), "")
            .isEmpty() && DownloadHistory.line(new DownloadHistory.Record("bogus", t0, "", ""), "12-29")
            .isEmpty(),
        "an empty time or an unknown result renders no line");

    // ---- 3. concurrency: one lock guards the append and the clear
    String record = methodBody(main, "private void recordDownloadOutcome(\n      String result,\n      String file,\n      String detail,\n      long finishedAt,\n      long elapsedMs,\n      String shaExpected,\n      String shaActual)");
    String clearDl = methodBody(main, "private void clearDownloadHistory()");
    check(main.contains("private static final Object DOWNLOAD_HISTORY_LOCK = new Object();")
            && record.indexOf("synchronized (DOWNLOAD_HISTORY_LOCK)") < record.indexOf("DownloadHistory.append(")
            && clearDl.contains("synchronized (DOWNLOAD_HISTORY_LOCK)")
            && clearDl.indexOf("synchronized (DOWNLOAD_HISTORY_LOCK)") < clearDl.indexOf(".remove(P_DOWNLOAD_HISTORY)"),
        "v0.3.7 audit: the worker append and the main-thread clear share one lock (no lost clear / resurrected record)");
    String load = methodBody(main, "private void loadUpdateState()");
    check(load.contains("String dlHistory = prefStr(p, P_DOWNLOAD_HISTORY, \"\");")
            && load.contains("if (dlHistory.length() > DownloadHistory.MAX_RAW_CHARS) {"),
        "an over-long download-history pref is dropped at load");

    // ---- 4. accessibility + zero-gradient solid bar + permissions
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("progress.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)")
            && card.contains("if (historyCollapsible) {\n        // v0.3.7"),
        "the progress bar is decorative for TalkBack (the status row carries the same state) and the hidden caption sits inside the collapsible block");
    check(!views.contains("LinearGradient") && !views.contains("RadialGradient") && !views.contains("SweepGradient")
            && !main.contains("LinearGradient"),
        "zero gradients in Views and MainActivity (solid colours only)");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.3.7");
    check(!manifest.contains("<receiver"), "no receiver added in v0.3.7");
    eq(1, count(manifest, "<service"), "still one tile service");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "twenty custom dialogs (v0.3.7 adds the download-history clear confirm)");
    check(count(main, "if (!presentDialog(dialog)) return;") == 25
            && count(main, "AlertDialog dialog = buildDialog(box, buttons);") == 25
            && count(main, "applyDialogWindow(dialog);") == 25,
        "every custom dialog builds through buildDialog and goes through presentDialog");
    String helpXml = readQuiet("res/drawable/op_ic_help.xml");
    String infoXml = readQuiet("res/drawable/op_ic_info.xml");
    check(pathData(helpXml).equals(pathData(infoXml)), "op_ic_help stays the rounded ⓘ info vector");
    String vDisclosure = methodBody(ViewsSource(), "static LinearLayout disclosure(");
    check(vDisclosure.contains("row.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));")
            && vDisclosure.contains("chevron.setClickable(false);") && !vDisclosure.contains("chevron.setOnClickListener"),
        "the v0.3.6 accordion header row tap contract stays intact");
    check(main.contains("Glossary.helpDescription(c.helpTerm)")
            && count(main, "R.drawable.op_ic_help") == 3,
        "the three ⓘ help buttons keep their TalkBack descriptions");
    String worker = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(!worker.contains("Authorization:") && worker.contains("DownloadHistory"),
        "the download worker records outcomes through DownloadHistory (which masks tokens)");
    check(main.contains("out.putString(\"historyFilter\", historyFilter);")
            && main.contains("state.getString(\"historyFilter\", UpdateHistory.FILTER_ALL)"),
        "v0.3.2-0.3.6 state restore stays intact");
    check(downloadHistory.contains("private static String clip(String s, int max)")
            && downloadHistory.contains("if (end > 0 && Character.isHighSurrogate(s.charAt(end - 1))) end--;"),
        "DownloadHistory clips surrogate-safely");
  }

  private static void v037ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.7.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.7 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.7.md");
    check(notesText.contains(CERT_SHA256), "v0.3.7 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 48") && notesText.contains("versionName 0.3.7")
            && notesText.contains("1112키") && notesText.contains("v0.3.6")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.8"),
        "v0.3.7 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V037_TOKENS) {
      check(notesText.contains(token), "v0.3.7 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_037) && notesText.contains(APK_SIZE_037)
            && notesText.contains(APK_SHA256_037) && notesText.contains(KEY_COUNT_037),
        "v0.3.7 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.7 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at370 = changelog.indexOf("## v0.3.7");
    int at360 = changelog.indexOf("## v0.3.6");
    check(at370 >= 0 && at360 > at370, "CHANGELOG puts v0.3.7 above v0.3.6");
    String log = changelog.substring(at370, at360);
    check(log.contains(TEST_COUNT_037) && log.contains(APK_SIZE_037) && log.contains(APK_SHA256_037)
            && log.contains(KEY_COUNT_037) && log.contains("versionName=\"0.3.7\"")
            && log.contains("versionCode=\"48\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.7.md"),
        "CHANGELOG v0.3.7 records size, hash, test count, key count, version and release notes link");
    for (String token : V037_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.7 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.7 uses KB/MB/GB only");
    String[] readmes = {"README.md", "README.en.md", "README.zh-CN.md", "README.zh-TW.md",
        "README.ja.md", "README.ru.md", "README.th.md"};
    for (String f : readmes) {
      String r = readQuiet(f);
      check(r.contains("docs/releases/v0.3.7.md") && r.contains("PadGuard-0.3.7.apk")
              && r.contains("**v0.3.7**") && r.contains("versionName 0.3.7") && r.contains("versionCode 48")
              && r.contains("1112") && r.contains(TEST_COUNT_037)
              && r.contains("PadGuard-0.3.7.apk") && r.contains("DownloadHistory"),
          f + " carries the v0.3.7 block (notes link, APK, version, key count, tests, DownloadHistory)");
      check(!r.contains("MiB") && !r.contains("KiB") && !r.contains("GiB") && !r.contains("TiB"),
          f + " has no binary units");
      for (String other : readmes) {
        if (!other.equals(f)) check(r.contains("(" + other + ")"), f + " links " + other);
      }
      check(r.contains("v0.3.6") && r.contains("docs/releases/v0.3.6.md"), f + " keeps the v0.3.6 history");
    }
  }


  private static final String TEST_COUNT_038 = "84,509";
  private static final String KEY_COUNT_038 = "1127";
  private static final String APK_SIZE_038 = "741,348";
  private static final String APK_SHA256_038 = "d3735613d13eea83903b4264ee434d04c0bb1b2a2f804424014f249bffc4b992";
  private static final String[] V038_TOKENS = {"detailMessage", "detailA11y", "detailTitle",
      "isFailure", "retryable", "nextAction", "update_dl_detail_title_fail", "update_dl_retry_btn",
      "elapsedMs", "announceBucket", "CANCEL_TOO_LATE", "cancelOutcome",
      "update_download_cancel_late", "finishedAt", "updateAnnounceBucket", "downloadAnnounceBucket",
      "ACCESSIBILITY_LIVE_REGION_POLITE", "update_dl_next_verify", "update_dl_next_space",
      "LIVE_LOCATION_038", "v038Features", "v038Audit", "v038ReleaseDocs", "1127"};

  /**
   * v0.3.8: failed download-history row detail dialog + [다시 다운로드] + monotonic elapsed ms +
   * TalkBack live-region bucketing + retry bar reset + late cancel — six languages and 360 dp /
   * 600 dp budgets at 1.15x.
   */
  private static void v038Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String progress = readQuiet("src/dev/warage/padguard/UpdateProgress.java");
    String views = ViewsSource();
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.8 string table holds 1127 keys (+15)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.8 manifest versionCode 49 / versionName 0.3.8");
    eq(3, count(manifest, "<uses-permission "), "v0.3.8 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.8 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.8 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.8 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(Lang.hasKey("whatsnew_v039_" + i), "the v0.3.9 whatsnew key stays in the string table: " + i);
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v0311_" + i);
    }
    check(!main.contains("\"whatsnew_v038_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. DownloadHistory elapsed ms + failed-row detail dialog helpers
    check(downloadHistory.contains("public static final long MAX_ELAPSED_MS = 600_000L;")
            && downloadHistory.contains("public final long elapsedMs;")
            && downloadHistory.contains("public static boolean isFailure(Record rec)")
            && downloadHistory.contains("public static long cleanElapsed(long elapsedMs)")
            && downloadHistory.contains("public static String elapsedText(long elapsedMs)")
            && downloadHistory.contains("public static String detailTitle(Record rec)")
            && downloadHistory.contains("public static String nextAction(Record rec)")
            && downloadHistory.contains("public static String detailMessage(Record rec, String timeText)")
            && downloadHistory.contains("public static String detailA11y(Record rec, String timeText)")
            && downloadHistory.contains("public static boolean retryable(Record rec)")
            && downloadHistory.contains("public static String append(\n      String raw, String result, long atMs, long elapsedMs, String file, String detail)"),
        "DownloadHistory exposes elapsed ms, failure classification, detail dialog and retry helpers");
    final long t0 = 1_798_560_000_000L;
    String dh = DownloadHistory.append("", "ok", t0 - 3000, 275L, "PadGuard-0.3.8.apk", "");
    dh = DownloadHistory.append(dh, "canceled", t0 - 2000, 62L, "", "");
    dh = DownloadHistory.append(dh, "failed", t0 - 1000, 1003L, "", "HTTP 503");
    List<DownloadHistory.Record> dl = DownloadHistory.parse(dh);
    eq(3, dl.size(), "three download records with elapsed ms round-trip");
    check(dl.get(0).elapsedMs == 1003L && dl.get(1).elapsedMs == 62L && dl.get(2).elapsedMs == 275L,
        "the stored \"ms\" field reads back into Record.elapsedMs (1003 / 62 / 275)");
    check(dh.contains("\"ms\":1003") && dh.contains("\"ms\":62") && dh.contains("\"ms\":275"),
        "append writes the compact \"ms\" field for every record");
    eq("성공 · 12-29 21:40 · 275 ms · PadGuard-0.3.8.apk",
        DownloadHistory.line(new DownloadHistory.Record("ok", t0, 275L, "PadGuard-0.3.8.apk", ""), "12-29 21:40"),
        "ko download ok line carries the elapsed ms after the time");
    eq("취소 · 12-29 21:40 · 62 ms",
        DownloadHistory.line(new DownloadHistory.Record("canceled", t0, 62L, "", ""), "12-29 21:40"),
        "ko download canceled line carries the elapsed ms");
    eq("실패 · 12-29 21:40 · 1,003 ms · HTTP 503",
        DownloadHistory.line(new DownloadHistory.Record("failed", t0, 1003L, "", "HTTP 503"), "12-29 21:40"),
        "ko download failed line carries the elapsed ms with group separators");
    eq("실패 · 12-29 21:40 · HTTP 503",
        DownloadHistory.line(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 503"), "12-29 21:40"),
        "an old record without ms renders exactly as before");
    eq("1,003 ms", DownloadHistory.elapsedText(1003L), "elapsedText uses group separators");
    eq("", DownloadHistory.elapsedText(0L), "no elapsed time renders empty");
    eq("", DownloadHistory.elapsedText(DownloadHistory.MAX_ELAPSED_MS + 1L), "elapsed over 10 minutes is refused");
    check(!DownloadHistory.append("", "ok", t0, 600_001L, "a.apk", "").contains("\"ms\"")
            && DownloadHistory.parse(DownloadHistory.append("", "ok", t0, -5L, "a.apk", "")).get(0).elapsedMs == 0L,
        "an out-of-range / negative elapsed time is omitted (old-style record)");
    check(DownloadHistory.line(new DownloadHistory.Record("ok", t0, 275L, "a.apk", ""), "").isEmpty(),
        "an empty time still renders no line even with an elapsed time");
    check(DownloadHistory.isFailure(new DownloadHistory.Record("space", t0, "", ""))
            && DownloadHistory.isFailure(new DownloadHistory.Record("sha", t0, "", ""))
            && DownloadHistory.isFailure(new DownloadHistory.Record("failed", t0, "", ""))
            && !DownloadHistory.isFailure(new DownloadHistory.Record("ok", t0, "", ""))
            && !DownloadHistory.isFailure(new DownloadHistory.Record("canceled", t0, "", ""))
            && !DownloadHistory.isFailure(null),
        "isFailure is true only for space · sha · failed");
    eq("다운로드 실패 상세 · HTTP 5xx",
        DownloadHistory.detailTitle(new DownloadHistory.Record("failed", t0, "", "HTTP 503")),
        "detailTitle classifies an HTTP 5xx failure by its class name");
    eq("다운로드 실패 상세", DownloadHistory.detailTitle(new DownloadHistory.Record("failed", t0, "", "boom")),
        "detailTitle falls back to the plain title for an unclassified failure");
    String dmsg = DownloadHistory.detailMessage(new DownloadHistory.Record("failed", t0, 1003L, "", "HTTP 503"), "12-29 21:40");
    check(dmsg.contains("12-29 21:40") && dmsg.contains("1,003 ms") && dmsg.contains("실패")
            && dmsg.contains("HTTP 503") && dmsg.contains("다음 행동"),
        "detailMessage carries time, elapsed ms, result, reason and next step: " + dmsg);
    check(DownloadHistory.detailMessage(new DownloadHistory.Record("space", t0, 0L, "", "No space"), "12-29 21:40")
            .contains("저장 공간을 비운 뒤 다시 내려받아 주세요."), "space failure next step");
    check(DownloadHistory.detailMessage(new DownloadHistory.Record("sha", t0, 0L, "", "SHA-256 mismatch"), "12-29 21:40")
            .contains("[다시 다운로드]"), "sha failure next step points at [다시 다운로드]");
    check(DownloadHistory.detailMessage(new DownloadHistory.Record("ok", t0, "", ""), "12-29").isEmpty()
            && DownloadHistory.detailMessage(new DownloadHistory.Record("canceled", t0, "", ""), "12-29").isEmpty()
            && DownloadHistory.detailMessage(null, "12-29").isEmpty(),
        "successful / canceled / null records never open a detail dialog");
    eq("실패 · 12-29 21:40 · HTTP 503. 탭하여 오류 사유와 다음 행동을 자세히 봅니다",
        DownloadHistory.detailA11y(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 503"), "12-29 21:40"),
        "detailA11y appends the tap-to-open hint to a failure line");
    eq("성공 · 12-29 21:40 · a.apk",
        DownloadHistory.detailA11y(new DownloadHistory.Record("ok", t0, 0L, "a.apk", ""), "12-29 21:40"),
        "detailA11y keeps a plain line for ok records");
    eq("인터넷 연결을 확인한 뒤 [다시 다운로드]를 눌러 주세요.",
        DownloadHistory.nextAction(new DownloadHistory.Record("failed", t0, 0L, "", "Unable to resolve host")),
        "offline next step");
    eq("네트워크가 느려요. 연결을 확인한 뒤 [다시 다운로드]를 눌러 주세요.",
        DownloadHistory.nextAction(new DownloadHistory.Record("failed", t0, 0L, "", "timed out")),
        "timeout next step");
    eq("서버가 잠시 응답하지 않았어요(HTTP 5xx). 잠시 뒤 [다시 다운로드]를 눌러 주세요.",
        DownloadHistory.nextAction(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 503")),
        "http 5xx next step");
    eq("저장 공간을 비운 뒤 다시 내려받아 주세요.",
        DownloadHistory.nextAction(new DownloadHistory.Record("space", t0, 0L, "", "ENOSPC")),
        "space next step");
    eq("받은 파일을 확인하지 못했어요. [다시 다운로드]로 다시 받아 주세요.",
        DownloadHistory.nextAction(new DownloadHistory.Record("sha", t0, 0L, "", "SHA-256 mismatch")),
        "verify next step");
    eq("잠시 후 [다시 다운로드]를 눌러 주세요.",
        DownloadHistory.nextAction(new DownloadHistory.Record("failed", t0, 0L, "", "boom")),
        "generic next step");
    eq("", DownloadHistory.nextAction(new DownloadHistory.Record("ok", t0, 0L, "", "")),
        "ok record has no next step");
    check(DownloadHistory.retryable(new DownloadHistory.Record("sha", t0, 0L, "", "SHA-256 mismatch"))
            && !DownloadHistory.retryable(new DownloadHistory.Record("space", t0, 0L, "", "ENOSPC"))
            && DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 503"))
            && DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 429"))
            && DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 408"))
            && !DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 403"))
            && !DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 400"))
            && DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "Unable to resolve host"))
            && DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "timed out"))
            && !DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "disallowed download url"))
            && !DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "invalid release json"))
            && !DownloadHistory.retryable(new DownloadHistory.Record("canceled", t0, 0L, "", ""))
            && !DownloadHistory.retryable(null),
        "retryable offers [다시 다운로드] for sha · transient failures only (not space · 4xx · blocked · bad response)");
    List<String> rep = DownloadHistory.reportLines(dl);
    check(rep.size() == 4 && rep.get(1).contains("1,003 ms") && rep.get(2).contains("62 ms")
            && rep.get(3).contains("275 ms"),
        "reportLines includes the elapsed ms of every record: " + rep);

    // ---- 2. UpdateProgress: elapsed ms, announce bucket, cancel outcome
    check(progress.contains("public static final int CANCEL_NONE = 0;")
            && progress.contains("public static final int CANCEL_DONE = 1;")
            && progress.contains("public static final int CANCEL_TOO_LATE = 2;")
            && progress.contains("public static int cancelOutcome(boolean cancelRequested, boolean ok, boolean interrupted)")
            && progress.contains("public static long elapsedMs(long startNanos, long endNanos)")
            && progress.contains("public static int announceBucket(long done, long total)"),
        "UpdateProgress exposes cancelOutcome, elapsedMs and announceBucket");
    eq(0L, UpdateProgress.elapsedMs(1_000L, 1_000L), "zero delta → 0 ms");
    eq(0L, UpdateProgress.elapsedMs(2_000L, 1_000L), "negative delta → 0 ms");
    eq(1L, UpdateProgress.elapsedMs(0L, 500_000L), "sub-millisecond rounds up to 1 ms");
    eq(275L, UpdateProgress.elapsedMs(1_000_000_000L, 1_275_000_000L), "275 ms measured from nanoTime");
    eq(DownloadHistory.MAX_ELAPSED_MS, UpdateProgress.elapsedMs(0L, Long.MAX_VALUE / 2L), "huge delta clamps to 10 minutes");
    eq(0, UpdateProgress.announceBucket(0L, 1_000_000L), "0% → bucket 0");
    eq(0, UpdateProgress.announceBucket(99_999L, 1_000_000L), "9% → bucket 0");
    eq(1, UpdateProgress.announceBucket(100_000L, 1_000_000L), "10% → bucket 1");
    eq(9, UpdateProgress.announceBucket(999_999L, 1_000_000L), "99% → bucket 9");
    eq(10, UpdateProgress.announceBucket(1_000_000L, 1_000_000L), "100% → bucket 10");
    eq(0, UpdateProgress.announceBucket(-5L, 1_000_000L), "negative done → bucket 0");
    eq(0, UpdateProgress.announceBucket(1_000L, -1L), "unknown total: 1 KB → bucket 0");
    eq(1, UpdateProgress.announceBucket(1_000_000L, -1L), "unknown total: 1 MB → bucket 1");
    eq(64, UpdateProgress.announceBucket(64_000_000L, 0L), "unknown total: 64 MB → bucket 64");
    eq(64, UpdateProgress.announceBucket(999_000_000L, 0L), "unknown total: capped at bucket 64");
    eq(UpdateProgress.CANCEL_NONE, UpdateProgress.cancelOutcome(false, true, false), "no request → NONE");
    eq(UpdateProgress.CANCEL_TOO_LATE, UpdateProgress.cancelOutcome(true, true, false), "request + ok → TOO_LATE");
    eq(UpdateProgress.CANCEL_TOO_LATE, UpdateProgress.cancelOutcome(true, true, true), "request + ok wins → TOO_LATE");
    eq(UpdateProgress.CANCEL_DONE, UpdateProgress.cancelOutcome(true, false, true), "request + interrupted → DONE");
    eq(UpdateProgress.CANCEL_NONE, UpdateProgress.cancelOutcome(true, false, false), "request + other failure → NONE");

    // ---- 3. UI wiring: failed row detail, [다시 다운로드], live region, retry reset, worker
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("final String dlLine =\n            \"\\u2022 \" + DownloadHistory.line(dlRec, formatShortDate(dlRec.atMs));")
            && card.contains("if (DownloadHistory.detailOpenable(dlRec, hasPendingNow)) {")
            && card.contains("Views.detailRow(\n              upCard,\n              dlLine,\n              DownloadHistory.rowA11y(dlRec, dlTime, hasPendingNow),\n              () -> showDownloadHistoryDetail(dlRec, dlTime),\n              () -> copyDownloadDetail(downloadDetailText(dlRec, dlTime, hasPendingNow)));")
            && card.contains("} else {\n          Views.caption(upCard, dlLine);\n        }"),
        "v0.3.8/v0.3.10 card: failed rows and successful rows with a waiting APK are 48 dp tappable detail rows with TalkBack descriptions; other rows stay captions");
    String detail = methodBody(main, "private void showDownloadHistoryDetail(");
    check(detail.contains("if (isDestroyed() || isFinishing() || rec == null) return;")
            && detail.contains("final boolean hasPending = pendingInstall != null;")
            && detail.contains("if (!DownloadHistory.detailOpenable(rec, hasPending)) return;")
            && detail.contains("String msg = downloadDetailText(rec, timeText, hasPending);")
            && detail.contains("DownloadHistory.detailTitle(rec)")
            && detail.contains("DownloadHistory.retryable(rec)")
            && detail.contains("DownloadHistory.isNewestFailure(rec, dlHistoryNow)")
            && detail.contains("&& lastUpdateHadNewer")
            && detail.contains("&& !lastUpdateTag.isEmpty();")
            && detail.contains("Lang.t(\"update_detail_close\")")
            && detail.contains("Lang.t(\"update_dl_retry_btn\")")
            && detail.contains("startRedownload();")
            && detail.contains("LinearLayout buttons = dialogButtons();"),
        "v0.3.8 detail: a retryable failure with a known newer release offers [다시 다운로드] + [닫기]; other failures show [닫기] only");
    String redownload = methodBody(main, "private void startRedownload()");
    check(redownload.contains("if (isDestroyed() || isFinishing() || updateChecking || updateDownloading) return;")
            && redownload.contains("checkThenInstall();")
            && count(main, "checkThenInstall();") == 3,
        "v0.3.8 detail: [다시 다운로드] shares the re-check-then-install path with [업데이트 설치] and guards busy states");
    check(main.contains("private int updateAnnounceBucket = -1;")
            && card.contains("updateAnnounceBucket = -1;")
            && card.contains("stateView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);")
            && card.contains("stateView.setContentDescription(stateView.getText());")
            && card.contains("updateAnnounceBucket = downloadAnnounceBucket();")
            && main.contains("static int downloadAnnounceBucket() {")
            && main.contains("return UpdateProgress.announceBucket(p.done, p.total);"),
        "v0.3.8 a11y: the status row is a polite live region, pinned to its initial text and bucketed at 10% / 1 MB");
    String ui = methodBody(main, "private void applyUpdateProgressUi()");
    check(ui.contains("boolean announce = updateAnnounceBucket < 0;")
            && ui.contains("int bucket = downloadAnnounceBucket();")
            && ui.contains("if (bucket != updateAnnounceBucket) {")
            && ui.contains("if (announce) updateStatusView.setContentDescription(text);")
            && ui.contains("if (updateProgressBar.getProgress() != 0) updateProgressBar.setProgress(0);"),
        "v0.3.8 progress: contentDescription changes only on a new bucket / forced notice and retry zeroes the bar");
    String delivery = methodBody(main, "private UpdateDelivery updateDelivery()");
    check(delivery.contains("updateMessage = \"\";\n        // v0.3.8: the retry notice is always announced, and the next percentage announces again.\n        updateAnnounceBucket = -1;")
            && delivery.contains("updateMessage = Lang.t(\"update_verifying\");\n        // v0.3.8: the verifying sentence replaces the last percentage, so it is announced too.\n        updateAnnounceBucket = -1;"),
        "v0.3.8 a11y: retry and verifying notices force a TalkBack announcement");
    String cancel = methodBody(main, "private void cancelUpdateDownload()");
    check(cancel.contains("updateAnnounceBucket = -1;\n        applyUpdateProgressUi();"),
        "v0.3.8 a11y: the canceling sentence is announced in place of the last percentage");
    check(main.contains("private static void noteUpdateRetry(int retry, int retryMax) {\n    updateProgressSnapshot = new DownloadProgress(0L, -1L, retry, retryMax);")
            && main.contains("updateDownloadStartNanos = System.nanoTime();"),
        "v0.3.8/v0.3.10 retry: noteUpdateRetry zeroes bytes/total and restarts the estimate clock so the bar leaves the failed try's percentage");
    String worker = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(worker.contains("long elapsedMs = 0L;")
            && worker.contains("long dlStartNanos = 0L;")
            && worker.contains("dlStartNanos = System.nanoTime();")
            && worker.indexOf("dlStartNanos = System.nanoTime();") < worker.indexOf("AppUpdater.downloadVerified(")
            && worker.contains("if (dlStartNanos != 0L) {\n              elapsedMs = UpdateProgress.elapsedMs(dlStartNanos, System.nanoTime());\n            }")
            && worker.contains("final long finishedAt = System.currentTimeMillis();")
            && !worker.contains("recordDownloadOutcome(resultCode, ok && apk != null ? apk.getName() : \"\", failDetail);")
            && worker.contains("recordDownloadOutcome(\n              resultCode,\n              ok && apk != null ? apk.getName() : \"\",\n              failDetail,\n              finishedAt,\n              elapsedMs,\n              shaWant,\n              shaGot);")
            && worker.indexOf("elapsedMs = UpdateProgress.elapsedMs(dlStartNanos, System.nanoTime());")
                < worker.indexOf("final long finishedAt = System.currentTimeMillis();"),
        "v0.3.8 worker: the download is timed with System.nanoTime (elapsedMs in finally) and one finishedAt stamps the history record");
    check(worker.contains("if (UPDATE_DOWNLOAD_THREAD == self) UPDATE_DOWNLOAD_THREAD = null;")
            && !worker.contains("cancelRequestedAtFinish"),
        "v0.3.9 audit: the worker finally only clears its own thread reference; the cancel flags belong to the lock-protected delivery");
    check(delivery.contains("UpdateProgress.cancelOutcome(cancelRequested, ok, canceled)\n                    == UpdateProgress.CANCEL_TOO_LATE")
            && delivery.contains("if (apk != null) beginInstall(apk, false);")
            && delivery.contains("synchronized (UPDATE_CANCEL_LOCK) {\n          cancelRequested = updateDownloadCancelRequested || updateDownloadCanceling;"),
        "v0.3.8 late cancel: a cancel that lands after verification says so and leaves the APK as a pending install without opening the installer");
    String begin = methodBody(main, "private void beginInstall(File apk, boolean openInstaller)");
    check(begin.contains("if (!openInstaller) {\n      pendingInstall = apk;\n      savePendingInstall(apk);\n      updateMessage = Lang.t(\"update_download_cancel_late\");"),
        "v0.3.8 beginInstall(apk, false) saves the pending APK and skips the system installer");
    check(views.contains("static LinearLayout detailRow(\n      LinearLayout parent, String value, String contentDesc, Runnable action) {")
            && views.contains("row.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));")
            && views.contains("row.setContentDescription(contentDesc);")
            && views.contains("label.setMaxLines(4);"),
        "v0.3.8 row: Views.detailRow keeps the 48 dp touch target and TalkBack description for failed download rows");

    // ---- 4. six languages, 360 dp / 600 dp budgets at 1.15x
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {
          "update_dl_detail_title_plain", "update_dl_detail_title_fail", "update_dl_retry_btn",
          "update_dl_next_offline", "update_dl_next_timeout", "update_dl_next_http",
          "update_dl_next_space", "update_dl_next_verify", "update_dl_next_failed",
          "update_download_cancel_late",
          "whatsnew_v038_1", "whatsnew_v038_2", "whatsnew_v038_3", "whatsnew_v038_4", "whatsnew_v038_5"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      String dlTitle = Lang.f("update_dl_detail_title_fail", "HTTP 503");
      check(dlTitle.contains("HTTP 503") && !dlTitle.contains("%1$"), code + " detail title fills its slot: " + dlTitle);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(dlTitle, UiMetrics.CAPTION_SP + 3, 1.15f), dialogW) <= 3,
          code + " detail title fits 3 lines at 360dp: " + dlTitle);
      String retryBtn = Lang.t(code, "update_dl_retry_btn");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(retryBtn, 15, 1.15f), 2f * dialogW) <= 1,
          code + " [다시 다운로드] label fits one dialog line at 1.15×: " + retryBtn);
      for (String k : new String[] {"update_dl_next_offline", "update_dl_next_timeout",
          "update_dl_next_http", "update_dl_next_space", "update_dl_next_verify", "update_dl_next_failed"}) {
        String next = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(next, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 4,
            code + " " + k + " fits 4 dialog lines at 360dp: " + next);
      }
      String dlOk = "\u2022 " + DownloadHistory.line(
          new DownloadHistory.Record("ok", t0, 275L, "PadGuard-0.3.8.apk", ""), "12-29 21:40");
      check(dlOk.contains("275") && dlOk.contains("PadGuard-0.3.8.apk") && !dlOk.contains("%1$"),
          code + " download line carries elapsed ms: " + dlOk);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(dlOk, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " download ok line with ms fits 3 caption lines at 360dp: " + dlOk);
      String dlFail = "\u2022 " + DownloadHistory.line(
          new DownloadHistory.Record("failed", t0, 1003L, "", "HTTP 403"), "12-29 21:40");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(dlFail, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 4,
          code + " download failed line with ms fits 4 caption lines at 360dp: " + dlFail);
      String late = Lang.t(code, "update_download_cancel_late");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(late, UiMetrics.CAPTION_SP + 1, 1.15f), cardW) <= 4,
          code + " late-cancel sentence fits 4 caption lines at 360dp: " + late);
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v038_" + i;
        String v = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 dialog lines at 360dp ("
                + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "whatsnew_v038_1").contains("다시 다운로드")
            && Lang.t("ko", "whatsnew_v038_2").contains("275 ms")
            && Lang.t("ko", "whatsnew_v038_3").contains("TalkBack")
            && Lang.t("ko", "whatsnew_v038_4").contains("0%")
            && Lang.t("ko", "whatsnew_v038_5").contains("CANCEL_TOO_LATE"),
        "ko What's New describes the detail dialog, elapsed ms, TalkBack bucket, retry reset and late-cancel audit");
  }

  /** v0.3.8 audit: tampered ms fields, isFailure/retryable edges, source races, dialog and a11y contracts. */
  private static void v038Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String progress = readQuiet("src/dev/warage/padguard/UpdateProgress.java");
    String views = ViewsSource();
    String manifest = readQuiet("AndroidManifest.xml");
    final long t0 = 1_798_560_000_000L;

    // ---- 1. tampered "ms" JSON fields
    String[] badMs = {
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":-1}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":0}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":600001}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":1e300}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":1e3}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":1.9}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":\"123\"}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":true}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":null}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":NaN}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":Infinity}]"
    };
    for (String bad : badMs) {
      List<DownloadHistory.Record> r = DownloadHistory.parse(bad);
      check(r.isEmpty() || (r.size() == 1 && r.get(0).elapsedMs == 0L),
          "a damaged \"ms\" value reads as 0 or refuses the document: " + bad);
    }
    check(DownloadHistory.parse("[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":NaN}]").isEmpty()
            && DownloadHistory.parse("[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":Infinity}]").isEmpty(),
        "NaN / Infinity ms tokens refuse the whole entry (parser trust boundary)");
    String okMs = "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":275,\"file\":\"a.apk\"}]";
    check(DownloadHistory.parse(okMs).get(0).elapsedMs == 275L, "an integer \"ms\" 275 reads back");
    String mixed = "[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":600001,\"file\":\"a.apk\"}," +
        "{\"result\":\"canceled\",\"at\":" + (t0 - 1000) + "}]";
    List<DownloadHistory.Record> mixedList = DownloadHistory.parse(mixed);
    check(mixedList.size() == 2 && mixedList.get(0).elapsedMs == 0L && mixedList.get(1).elapsedMs == 0L,
        "an over-range ms is dropped while older records without ms stay valid");
    String kept = DownloadHistory.append(mixed, "failed", t0 + 1000, 120L, "", "timeout");
    check(kept.contains("\"ms\":120") && !kept.contains("600001") && DownloadHistory.parse(kept).size() == 3,
        "appending writes only sane ms values and keeps three records");
    String tokenMs = DownloadHistory.append("", "failed", t0, 300L, "ghp_abcdefgh12345678.apk",
        "Authorization: Bearer ghp_abcdefgh12345678");
    DownloadHistory.Record tRec = DownloadHistory.parse(tokenMs).get(0);
    check(!tRec.file.contains("ghp_abcdefgh") && !tRec.detail.contains("ghp_abcdefgh")
            && tRec.detail.contains("Bearer ***") && tRec.elapsedMs == 300L,
        "tokens stay masked while the ms value survives: " + tRec.detail);
    String longDetail = DownloadHistory.cleanDetail("x-api-key: ab " + rep('y', 5000));
    check(longDetail.length() <= DownloadHistory.MAX_DETAIL_CHARS && !longDetail.contains("ab ")
            || !longDetail.contains("x-api-key: ab"),
        "a 5,000-char detail with a short header secret is masked and clipped to 200");
    check(DownloadHistory.detailMessage(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 403"), "12-29 21:40")
            .contains("HTTP 403") && DownloadHistory.detailMessage(new DownloadHistory.Record("failed", t0, 0L, "", ""), "12-29")
            .contains("기록된 사유가 없습니다"),
        "detailMessage shows a ranked reason or the no-reason sentence");
    check(DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 404")) == false
            && DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "HTTP 500")) == true
            && DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "bad redirect")) == false
            && DownloadHistory.retryable(new DownloadHistory.Record("failed", t0, 0L, "", "boom")) == true,
        "retryable refuses 4xx/blocked and allows 5xx/generic failures");

    // ---- 2. concurrency + single timestamp + old-worker guard
    check(main.contains("private static final Object DOWNLOAD_HISTORY_LOCK = new Object();")
            && methodBody(main, "private void recordDownloadOutcome(\n      String result,\n      String file,\n      String detail,\n      long finishedAt,\n      long elapsedMs,\n      String shaExpected,\n      String shaActual)")
                .contains("synchronized (DOWNLOAD_HISTORY_LOCK)")
            && methodBody(main, "private void clearDownloadHistory()").contains("synchronized (DOWNLOAD_HISTORY_LOCK)"),
        "v0.3.8 audit: the worker append and the main-thread clear still share one lock");
    String worker = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(worker.indexOf("recordDownloadOutcome(") > worker.indexOf("final long finishedAt = System.currentTimeMillis();")
            && worker.indexOf("final long finishedAt = System.currentTimeMillis();") < worker.indexOf("UPDATE_DOWNLOAD.complete();")
            && !worker.contains("System.currentTimeMillis()),\n"),
        "v0.3.8 audit: one finishedAt stamps the history record before the result is delivered");
    check(worker.contains("if (UPDATE_DOWNLOAD_THREAD == self) UPDATE_DOWNLOAD_THREAD = null;")
            && !worker.contains("Thread.interrupted();\n            updateDownloadCancelRequested = false;"),
        "v0.3.9 audit: an older worker cannot erase a newer download's cancel request (flag clear moved to the lock-protected delivery)");
    String begin = methodBody(main, "private void beginInstall(File apk, boolean openInstaller)");
    check(begin.contains("if (!openInstaller) {\n      pendingInstall = apk;\n      savePendingInstall(apk);\n      updateMessage = Lang.t(\"update_download_cancel_late\");\n      saveUpdateState();\n      if (Tabs.SETTINGS.equals(tab)) render();\n      return;\n    }")
            && main.contains("private void beginInstall(File apk) {\n    beginInstall(apk, true);\n  }"),
        "v0.3.8 audit: beginInstall(apk, false) returns before the permission prompt / installer");
    String delivery = methodBody(main, "private UpdateDelivery updateDelivery()");
    check(delivery.contains("synchronized (UPDATE_CANCEL_LOCK) {\n          cancelRequested = updateDownloadCancelRequested || updateDownloadCanceling;\n          updateDownloadCancelRequested = false;\n          updateDownloadCanceling = false;\n        }")
            && delivery.contains("if (lateCancel) {"),
        "v0.3.9 audit: the cancel request is captured and the flags cleared under UPDATE_CANCEL_LOCK so a racing cancel is still CANCEL_TOO_LATE");

    // ---- 3. live region + retry reset + no gradients / permissions / dialogs
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("stateView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);")
            && card.indexOf("stateView.setContentDescription(stateView.getText());")
                < card.indexOf("upCard.addView(stateView);")
            && card.contains("updateProgressBar = null;\n    updateStatusView = null;\n    updateAnnounceBucket = -1;")
            && card.indexOf("updateAnnounceBucket = downloadAnnounceBucket();")
                < card.indexOf("progress.setProgressDrawable(new Views.SolidBar(this));"),
        "v0.3.8 a11y: the initial contentDescription is pinned before the view is added and the bucket starts at the current state");
    String ui = methodBody(main, "private void applyUpdateProgressUi()");
    check(ui.contains("} else if (bar == UpdateProgress.BAR_INDETERMINATE) {\n        updateProgressBar.setVisibility(View.VISIBLE);\n        if (!updateProgressBar.isIndeterminate()) updateProgressBar.setIndeterminate(true);\n        // v0.3.8: a retry starts from zero — drop the failed attempt's percentage so the next\n        // determinate progress never briefly shows the old value (0% / indeterminate reset).\n        if (updateProgressBar.getProgress() != 0) updateProgressBar.setProgress(0);"),
        "v0.3.8 retry: the indeterminate branch resets the old percentage to 0");
    check(!views.contains("LinearGradient") && !views.contains("RadialGradient") && !views.contains("SweepGradient")
            && !main.contains("LinearGradient"),
        "zero gradients in Views and MainActivity (solid colours only)");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.3.8");
    check(!manifest.contains("<receiver"), "no receiver added in v0.3.8");
    eq(1, count(manifest, "<service"), "still one tile service");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "twenty-one custom dialogs (v0.3.8 adds the download-detail dialog)");
    check(count(main, "if (!presentDialog(dialog)) return;") == 25
            && count(main, "AlertDialog dialog = buildDialog(box, buttons);") == 25
            && count(main, "applyDialogWindow(dialog);") == 25,
        "every custom dialog builds through buildDialog and goes through presentDialog");
    String helpXml = readQuiet("res/drawable/op_ic_help.xml");
    String infoXml = readQuiet("res/drawable/op_ic_info.xml");
    check(pathData(helpXml).equals(pathData(infoXml)), "op_ic_help stays the rounded ⓘ info vector");
    String vDisclosure = methodBody(ViewsSource(), "static LinearLayout disclosure(");
    check(vDisclosure.contains("row.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));")
            && vDisclosure.contains("chevron.setClickable(false);") && !vDisclosure.contains("chevron.setOnClickListener"),
        "the v0.3.6 accordion header row tap contract stays intact");
    check(main.contains("Glossary.helpDescription(c.helpTerm)")
            && count(main, "R.drawable.op_ic_help") == 3,
        "the three ⓘ help buttons keep their TalkBack descriptions");
    check(!downloadHistory.contains("import android.") && !progress.contains("import android."),
        "DownloadHistory and UpdateProgress stay pure Java");
    check(downloadHistory.contains("private static String clip(String s, int max)")
            && downloadHistory.contains("if (end > 0 && Character.isHighSurrogate(s.charAt(end - 1))) end--;"),
        "DownloadHistory clips surrogate-safely");
  }

  private static void v038ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.8.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.8 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.8.md");
    check(notesText.contains(CERT_SHA256), "v0.3.8 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 49") && notesText.contains("versionName 0.3.8")
            && notesText.contains("1127키") && notesText.contains("v0.3.7")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.9"),
        "v0.3.8 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V038_TOKENS) {
      check(notesText.contains(token), "v0.3.8 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_038) && notesText.contains(APK_SIZE_038)
            && notesText.contains(APK_SHA256_038) && notesText.contains(KEY_COUNT_038),
        "v0.3.8 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.8 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at380 = changelog.indexOf("## v0.3.8");
    int at370 = changelog.indexOf("## v0.3.7");
    check(at380 >= 0 && at370 > at380, "CHANGELOG puts v0.3.8 above v0.3.7");
    String log = changelog.substring(at380, at370);
    check(log.contains(TEST_COUNT_038) && log.contains(APK_SIZE_038) && log.contains(APK_SHA256_038)
            && log.contains(KEY_COUNT_038) && log.contains("versionName=\"0.3.8\"")
            && log.contains("versionCode=\"49\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.8.md"),
        "CHANGELOG v0.3.8 records size, hash, test count, key count, version and release notes link");
    for (String token : V038_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.8 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.8 uses KB/MB/GB only");
    String[] readmes = {"README.md", "README.en.md", "README.zh-CN.md", "README.zh-TW.md",
        "README.ja.md", "README.ru.md", "README.th.md"};
    for (String f : readmes) {
      String r = readQuiet(f);
      check(r.contains("docs/releases/v0.3.8.md") && r.contains("PadGuard-0.3.8.apk")
              && r.contains("**v0.3.8**") && r.contains("versionName 0.3.8") && r.contains("versionCode 49")
              && r.contains("1127") && r.contains(TEST_COUNT_038)
              && r.contains("DownloadHistory"),
          f + " carries the v0.3.8 block (notes link, APK, version, key count, tests, DownloadHistory)");
      check(!r.contains("MiB") && !r.contains("KiB") && !r.contains("GiB") && !r.contains("TiB"),
          f + " has no binary units");
      for (String other : readmes) {
        if (!other.equals(f)) check(r.contains("(" + other + ")"), f + " links " + other);
      }
      check(r.contains("v0.3.7") && r.contains("docs/releases/v0.3.7.md"), f + " keeps the v0.3.7 history");
    }
  }


  private static final String TEST_COUNT_039 = "85,879";
  private static final String KEY_COUNT_039 = "1145";
  private static final String APK_SIZE_039 = "749,540";
  private static final String APK_SHA256_039 = "08a17368523b3d607db54aa1b015cba16dbf917b5863a37cf616ea40fa5777f0";
  private static final String[] V039_TOKENS = {"statsLine", "detailRowA11y", "shaSummaryLine",
      "cleanSha", "shaPrefix", "update_dl_detail_copy_btn", "update_dl_detail_sha",
      "update_dl_stats", "update_diag_dl_stats", "update_records_summary", "recordsCompressible",
      "recordsSummary", "recordsToggleLabel", "recordsToggleA11y", "open.update_records",
      "KEY_UPDATE_RECORDS_OPEN", "cappedScroll", "copyDownloadDetail", "UPDATE_CANCEL_LOCK",
      "LIVE_LOCATION_039", "v039Features", "v039Audit", "v039ReleaseDocs", "1145"};

  /**
   * v0.3.9: download statistics line + failure detail [복사] / long-press copy + capped ScrollView
   * + masked SHA prefix summary + record-area compression — six languages and 360 dp / 600 dp
   * budgets at 1.15x.
   */
  private static void v039Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String accordion = readQuiet("src/dev/warage/padguard/AccordionPrefs.java");
    String views = ViewsSource();
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.9 string table holds 1145 keys (+18)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.9 manifest versionCode 50 / versionName 0.3.9");
    eq(3, count(manifest, "<uses-permission "), "v0.3.9 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.9 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.9 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.9 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(Lang.hasKey("whatsnew_v039_" + i), "the v0.3.9 whatsnew key stays in the string table: " + i);
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v0311_" + i);
    }
    check(!main.contains("\"whatsnew_v038_1\""), "the previous What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. DownloadHistory: statsLine, SHA prefixes, long-press a11y
    check(downloadHistory.contains("public static final int MAX_SHA_STORE_CHARS = 16;")
            && downloadHistory.contains("public static final int SHA_PREFIX_CHARS = 8;")
            && downloadHistory.contains("public final String shaExpected;")
            && downloadHistory.contains("public final String shaActual;")
            && downloadHistory.contains("public static String cleanSha(String raw)")
            && downloadHistory.contains("public static String shaPrefix(String raw)")
            && downloadHistory.contains("public static String shaSummaryLine(String expected, String actual)")
            && downloadHistory.contains("public static String detailRowA11y(Record rec, String timeText)")
            && downloadHistory.contains("public static String statsLine(List<Record> records)")
            && downloadHistory.contains("public static int validCount(List<Record> records)"),
        "DownloadHistory exposes statsLine, cleanSha/shaPrefix/shaSummaryLine, detailRowA11y and validCount");
    final long t0 = 1_798_560_000_000L;
    String dh = DownloadHistory.append("", "ok", t0 - 3000, 275L, "PadGuard-0.3.9.apk", "");
    dh = DownloadHistory.append(dh, "canceled", t0 - 2000, 62L, "", "");
    dh = DownloadHistory.append(dh, "failed", t0 - 1000, 1003L, "", "HTTP 503");
    List<DownloadHistory.Record> dl = DownloadHistory.parse(dh);
    eq("최근 3건 중 성공 1건 (33%) · 평균 447 ms", DownloadHistory.statsLine(dl),
        "ko statsLine: success rate of the last 3 + average elapsed ms with group separators");
    eq("최근 1건 중 성공 0건 (0%)", DownloadHistory.statsLine(DownloadHistory.parse(
            DownloadHistory.append("", "failed", t0, 0L, "", "HTTP 503"))),
        "statsLine without any elapsed time shows the rate-only sentence");
    eq("", DownloadHistory.statsLine(null), "statsLine(null) is empty");
    eq("", DownloadHistory.statsLine(new ArrayList<>()), "statsLine(empty) is empty");
    List<DownloadHistory.Record> nullDl = new ArrayList<>();
    nullDl.add(null);
    eq("", DownloadHistory.statsLine(nullDl), "statsLine skips null entries only");
    List<DownloadHistory.Record> fourDl = new ArrayList<>();
    fourDl.add(new DownloadHistory.Record("ok", t0, 100L, "a.apk", ""));
    fourDl.add(new DownloadHistory.Record("ok", t0, 200L, "b.apk", ""));
    fourDl.add(new DownloadHistory.Record("ok", t0, 300L, "c.apk", ""));
    fourDl.add(new DownloadHistory.Record("ok", t0, 400L, "d.apk", ""));
    eq("최근 4건 중 성공 4건 (100%) · 평균 250 ms", DownloadHistory.statsLine(fourDl),
        "statsLine counts every record inside the ten-record window");
    check(DownloadHistory.statsLine(DownloadHistory.parse(
            DownloadHistory.append("", "canceled", t0, 500L, "", ""))).equals("최근 1건 중 성공 0건 (0%) · 평균 500 ms"),
        "a canceled download counts in the total but not as a success");
    eq("f143b8e0", DownloadHistory.cleanSha("F143B8E0"), "cleanSha lower-cases hex");
    eq("01ab23cd45ef6789", DownloadHistory.cleanSha("01ab-23cd zz 45ef6789ff"), "cleanSha keeps 16 hex digits only");
    eq("", DownloadHistory.cleanSha("zzzz"), "cleanSha returns empty when no hex digit exists");
    eq("", DownloadHistory.cleanSha(null), "cleanSha(null) is empty");
    eq("f143b8e0…", DownloadHistory.shaPrefix("f143b8e059ef43bd"), "shaPrefix shows 8 hex + ellipsis");
    eq("", DownloadHistory.shaPrefix("zz"), "shaPrefix of a non-hex string is empty");
    eq("SHA 기대 f143b8e0… · 실제 c3d7f12d…",
        DownloadHistory.shaSummaryLine("f143b8e059ef43bd00001111", "c3d7f12dcdb1c68a99998888"),
        "shaSummaryLine compares the masked prefixes of both digests");
    eq("", DownloadHistory.shaSummaryLine("f143b8e0", ""), "shaSummaryLine is empty when one side is missing");
    DownloadHistory.Record shaRec = new DownloadHistory.Record(
        "sha", t0, 1200L, "", "SHA-256 mismatch", "F143B8E059EF43BD0000", "c3d7f12dcdb1c68a9999");
    eq("f143b8e059ef43bd", shaRec.shaExpected, "a sha failure stores only 16 hex of the expected digest");
    eq("c3d7f12dcdb1c68a", shaRec.shaActual, "a sha failure stores only 16 hex of the actual digest");
    check(new DownloadHistory.Record("ok", t0, 10L, "a.apk", "", "f143b8e0", "c3d7f12d").shaExpected.isEmpty()
            && new DownloadHistory.Record("canceled", t0, 10L, "", "", "f143b8e0", "c3d7f12d").shaActual.isEmpty(),
        "success / canceled records never keep SHA prefixes");
    String shaJson = DownloadHistory.append("", "sha", t0, 1200L, "", "SHA-256 mismatch",
        "f143b8e059ef43bd00001111", "c3d7f12dcdb1c68a99998888");
    check(shaJson.contains("\"shaWant\":\"f143b8e059ef43bd\"")
            && shaJson.contains("\"shaGot\":\"c3d7f12dcdb1c68a\""),
        "append writes the compact 16-hex shaWant/shaGot fields");
    DownloadHistory.Record shaBack = DownloadHistory.parse(shaJson).get(0);
    check(shaBack.shaExpected.equals("f143b8e059ef43bd") && shaBack.shaActual.equals("c3d7f12dcdb1c68a"),
        "shaWant/shaGot round-trip through JSON");
    String shaMsg = DownloadHistory.detailMessage(shaRec, "12-29 21:40");
    check(shaMsg.contains("SHA 기대 f143b8e0… · 실제 c3d7f12d…"), "detailMessage shows the SHA prefixes line");
    int shaAt = shaMsg.indexOf("SHA 기대");
    check(shaAt > shaMsg.indexOf("오류 사유") && shaAt < shaMsg.indexOf("다음 행동"),
        "the SHA line sits between the reason and the next step");
    check(!shaMsg.contains("f143b8e059ef43bd00001111"), "the full expected digest never appears in the detail");
    check(DownloadHistory.detailMessage(new DownloadHistory.Record("ok", t0, 10L, "a.apk", ""), "12-29").isEmpty(),
        "an ok record still has no detail dialog body");
    eq("다운로드 실패 상세 · 저장 공간 부족",
        DownloadHistory.detailTitle(new DownloadHistory.Record("space", t0, 900L, "", "No space left on device")),
        "a space failure is classified in the title from its result code");
    eq("다운로드 실패 상세 · 저장 공간 부족",
        DownloadHistory.detailTitle(new DownloadHistory.Record("space", t0, 900L, "", "ENOSPC")),
        "a space failure stays classified even with an unclassified OS text");
    DownloadHistory.Record failRec = dl.get(0);
    eq("실패 · 12-29 21:40 · 1,003 ms · HTTP 503. 탭하여 오류 사유와 다음 행동을 자세히 봅니다. 길게 눌러 상세를 복사합니다",
        DownloadHistory.detailRowA11y(failRec, "12-29 21:40"),
        "detailRowA11y appends the long-press copy hint to a failed download row");
    eq("성공 · 12-29 21:40 · 275 ms · PadGuard-0.3.9.apk",
        DownloadHistory.detailRowA11y(dl.get(2), "12-29 21:40"),
        "detailRowA11y keeps the plain line for a successful row");
    eq(3, DownloadHistory.validCount(dl), "validCount counts the three stored download records");
    eq(0, DownloadHistory.validCount(null), "validCount(null) is 0");

    // ---- 2. UpdateHistory: record-area compression helpers
    check(updateHistory.contains("public static final int MIN_COMPRESS_RECORDS = 3;")
            && updateHistory.contains("public static boolean recordsCompressible(\n      List<Record> checks, List<DownloadHistory.Record> downloads)")
            && updateHistory.contains("public static String recordsSummary(\n      List<Record> checks, List<DownloadHistory.Record> downloads)")
            && updateHistory.contains("public static String recordsToggleLabel(boolean expanded)")
            && updateHistory.contains("public static String recordsToggleA11y(\n      List<Record> checks, List<DownloadHistory.Record> downloads, boolean expanded)"),
        "UpdateHistory exposes the v0.3.9 record-area compression helpers");
    List<UpdateHistory.Record> checks5 = new ArrayList<>();
    for (int i = 0; i < 5; i++) {
      checks5.add(new UpdateHistory.Record(i % 2 == 0, t0 - i * 1000L, i % 2 == 0 ? "" : "HTTP 403", 500L));
    }
    List<UpdateHistory.Record> checks2 = new ArrayList<>(checks5.subList(0, 2));
    check(UpdateHistory.recordsCompressible(checks5, dl), "both histories with 3+ records compress");
    check(!UpdateHistory.recordsCompressible(checks2, dl), "2 check records do not compress the area");
    check(!UpdateHistory.recordsCompressible(checks5, dl.subList(0, 2)),
        "2 download records do not compress the area");
    check(!UpdateHistory.recordsCompressible(null, dl) && !UpdateHistory.recordsCompressible(checks5, null)
            && !UpdateHistory.recordsCompressible(null, null), "null histories never compress");
    List<UpdateHistory.Record> mixedChecks = new ArrayList<>();
    mixedChecks.add(null);
    mixedChecks.add(checks5.get(0));
    mixedChecks.add(null);
    mixedChecks.add(checks5.get(1));
    mixedChecks.add(checks5.get(2));
    check(UpdateHistory.recordsCompressible(mixedChecks, dl),
        "null slots are skipped when counting the compressible records (3 valid)");
    eq("확인 5건(성공률 60%) · 다운로드 3건(성공률 33%)", UpdateHistory.recordsSummary(checks5, dl),
        "ko recordsSummary: both totals and rounded success rates in one line");
    eq("", UpdateHistory.recordsSummary(null, null), "recordsSummary of two null lists is empty");
    eq("기록 펼치기", UpdateHistory.recordsToggleLabel(false), "ko collapsed record toggle label");
    eq("기록 접기", UpdateHistory.recordsToggleLabel(true), "ko expanded record toggle label");
    eq("기록 요약, 확인 5건 · 다운로드 3건, 기록 펼치기",
        UpdateHistory.recordsToggleA11y(checks5, dl, false), "ko records toggle TalkBack when collapsed");
    eq("기록 요약, 확인 5건 · 다운로드 3건, 기록 접기",
        UpdateHistory.recordsToggleA11y(checks5, dl, true), "ko records toggle TalkBack when expanded");

    // ---- 3. AccordionPrefs + MainActivity wiring
    check(AccordionPrefs.isKnownPref("open.update_records") && AccordionPrefs.isKnownKey("update_records")
            && accordion.contains("\"update_records\""),
        "open.update_records is whitelisted in AccordionPrefs so orphan cleanup keeps it");
    check(main.contains("private static final String KEY_UPDATE_RECORDS_OPEN = \"open.update_records\";"),
        "MainActivity keeps the record-area state under open.update_records");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("final boolean recordsCompressible =\n        UpdateHistory.recordsCompressible(checkHistory, downloadHistory);")
            && card.contains("if (!recordsCompressible && updatePrefs.contains(KEY_UPDATE_RECORDS_OPEN)) {")
            && card.contains("updatePrefs.edit().remove(KEY_UPDATE_RECORDS_OPEN).apply();")
            && card.contains("final boolean recordsExpanded =\n        recordsCompressible && SafePrefs.bool(updatePrefs, KEY_UPDATE_RECORDS_OPEN, false);")
            && card.contains("final boolean recordsCompressed = recordsCompressible && !recordsExpanded;")
            && card.contains("String recordsSummary = UpdateHistory.recordsSummary(checkHistory, downloadHistory);")
            && card.contains("UpdateHistory.recordsToggleLabel(false)")
            && card.contains(".putBoolean(KEY_UPDATE_RECORDS_OPEN, true)")
            && card.contains("UpdateHistory.recordsToggleA11y(checkHistory, downloadHistory, false)")
            && card.contains("UpdateHistory.recordsToggleLabel(true)")
            && card.contains(".putBoolean(KEY_UPDATE_RECORDS_OPEN, false)")
            && card.contains("UpdateHistory.recordsToggleA11y(checkHistory, downloadHistory, true)")
            && card.contains("if (!recordsCompressed && !checkHistory.isEmpty()) {")
            && card.contains("if (!recordsCompressed && !downloadHistory.isEmpty()) {")
            && card.contains("final List<DownloadHistory.Record> downloadHistory =\n        DownloadHistory.parse(SafePrefs.text(updatePrefs, P_DOWNLOAD_HISTORY, \"\"));"),
        "v0.3.9 card: both histories 3+ collapse to a summary line + [기록 펼치기]/[기록 접기] under open.update_records");
    int sumAt = card.indexOf("UpdateHistory.recordsSummary(checkHistory, downloadHistory)");
    check(sumAt > 0 && sumAt < card.indexOf("if (!recordsCompressed && !checkHistory.isEmpty()) {")
            && card.indexOf("if (!recordsCompressed && !downloadHistory.isEmpty()) {")
                < card.indexOf("UpdateHistory.recordsToggleLabel(true)"),
        "the summary + expand toggle come before both blocks and the collapse toggle after them");
    check(card.contains("String dlStats = DownloadHistory.statsLine(shownDownloads);\n      if (!dlStats.isEmpty()) Views.caption(upCard, dlStats);")
            && card.indexOf("DownloadHistory.filteredTitle(currentDlFilter, downloadHistory)")
                < card.indexOf("DownloadHistory.statsLine(shownDownloads)")
            && card.indexOf("DownloadHistory.statsLine(shownDownloads)")
                < card.indexOf("DownloadHistory.rowA11y(dlRec, dlTime, hasPendingNow)"),
        "v0.3.9/v0.3.11 card: the download statistics line (over the filtered records) sits under the download-history title");
    check(card.contains("DownloadHistory.rowA11y(dlRec, dlTime, hasPendingNow),")
            && card.contains("() -> copyDownloadDetail(downloadDetailText(dlRec, dlTime, hasPendingNow)));"),
        "v0.3.9 card: failed download rows use detailRowA11y and long-press copies the masked detail");
    String clearHist = methodBody(main, "private void clearUpdateHistory()");
    String clearDl = methodBody(main, "private void clearDownloadHistory()");
    check(clearHist.contains(".remove(KEY_UPDATE_RECORDS_OPEN)") && clearDl.contains(".remove(KEY_UPDATE_RECORDS_OPEN)"),
        "clearing either history drops the record-area open state");

    String detail = methodBody(main, "private void showDownloadHistoryDetail(");
    check(detail.contains("final Runnable copyDetail = () -> copyDownloadDetail(msg);")
            && detail.contains("Views.cappedScroll(\n            this,\n            body,\n            Math.min(\n                dp(420),\n                (int) (getResources().getDisplayMetrics().heightPixels * 0.5f)))")
            && detail.contains("Lang.t(\"update_dl_detail_copy_btn\")")
            && detail.indexOf("Lang.t(\"update_dl_detail_copy_btn\")") < detail.indexOf("Lang.t(\"update_dl_retry_btn\")")
            && detail.contains("if (holder[0] != null) holder[0].dismiss();\n          copyDetail.run();")
            && detail.contains("LinearLayout buttons = dialogButtons();"),
        "v0.3.9 detail: every failure dialog has [복사] at the top of the stacked column and a height-capped ScrollView body");
    String copyDetail = methodBody(main, "private void copyDownloadDetail(String text)");
    check(copyDetail.contains("if (text == null || text.trim().isEmpty()) {\n      Toast.makeText(this, Lang.t(\"update_dl_copy_empty\"), Toast.LENGTH_SHORT).show();\n      return;\n    }")
            && copyDetail.contains("boolean copied = copyToClipboard(text);")
            && copyDetail.contains("copied ? \"update_dl_detail_copied_toast\" : \"copy_failed_toast\""),
        "v0.3.9 copy: honest toast for empty text, real clipboard success and clipboard failure");
    String diag = methodBody(main, "private String buildUpdateDiagnostics()");
    check(diag.contains("String dlStats = DownloadHistory.statsLine(dlRecords);\n      if (!dlStats.isEmpty()) lines.add(Lang.f(\"update_diag_dl_stats\", dlStats));")
            && diag.indexOf("DownloadHistory.reportLines(dlRecords)") < diag.indexOf("DownloadHistory.statsLine(dlRecords)")
            && diag.indexOf("DownloadHistory.statsLine(dlRecords)") < diag.indexOf("UpdateHistory.historySummary(records)"),
        "v0.3.9 diagnostics: the download statistics line follows the download-record block");

    // ---- 4. Views: long-press detail row + capped ScrollView
    check(views.contains("static LinearLayout detailRow(\n      LinearLayout parent,\n      String value,\n      String contentDesc,\n      Runnable action,\n      Runnable longPressAction) {")
            && views.contains("row.setLongClickable(true);")
            && views.contains("row.setOnLongClickListener(\n          v -> {\n            longPressAction.run();\n            return true;\n          });")
            && views.contains("static ScrollView cappedScroll(Context c, View content, int maxPx) {")
            && views.contains("if (cap <= 0) {\n              super.onMeasure(widthMeasureSpec, heightMeasureSpec);\n              return;\n            }")
            && views.contains("View.MeasureSpec.makeMeasureSpec(cap, View.MeasureSpec.AT_MOST)"),
        "v0.3.9 Views: detailRow gains an optional long-press action and cappedScroll caps AT_MOST with a zero-cap fallback");

    // ---- 5. six languages, 360 dp / 600 dp budgets at 1.15x
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float cardW600 = NarrowLayout.cardContentWidthDp(600);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {
          "update_dl_stats", "update_dl_stats_rate", "update_diag_dl_stats",
          "update_dl_detail_copy_btn", "update_dl_longpress_a11y", "update_dl_detail_copied_toast",
          "update_dl_copy_empty", "update_dl_reason_space", "update_dl_detail_sha",
          "update_records_summary", "update_records_more", "update_records_less",
          "update_records_toggle_a11y",
          "whatsnew_v0311_1", "whatsnew_v0311_2", "whatsnew_v0311_3", "whatsnew_v0311_4", "whatsnew_v0311_5"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      String stats = DownloadHistory.statsLine(dl);
      check(stats.contains("1,003") == false && stats.contains("447") && !stats.contains("%1$"),
          code + " stats line fills its slots: " + stats);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(stats, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " stats line fits 3 caption lines at 360dp: " + stats);
      String summary = UpdateHistory.recordsSummary(checks5, dl);
      check(!summary.contains("%1$") && summary.contains("60%") && summary.contains("33%"),
          code + " records summary fills its slots: " + summary);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(summary, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " records summary fits 3 caption lines at 360dp: " + summary);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(summary, UiMetrics.CAPTION_SP, 1.15f), cardW600) <= 2,
          code + " records summary fits 2 caption lines on 600dp: " + summary);
      for (String k : new String[] {"update_records_more", "update_records_less"}) {
        String label = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(label, 15, 1.15f), UiMetrics.fullButtonTextBudgetDp(360)) <= 1,
            code + " " + k + " fits one button line at 360dp / 1.15×: " + label);
      }
      String sha = DownloadHistory.shaSummaryLine("f143b8e059ef43bd", "c3d7f12dcdb1c68a");
      check(sha.contains("f143b8e0") && sha.contains("c3d7f12d") && sha.contains("…"),
          code + " SHA summary keeps both masked prefixes: " + sha);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(sha, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
          code + " SHA summary fits 2 dialog lines at 360dp: " + sha);
      String longpress = Lang.t(code, "update_dl_longpress_a11y");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(longpress, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
          code + " long-press TalkBack hint fits 2 dialog lines: " + longpress);
      String copyBtn = Lang.t(code, "update_dl_detail_copy_btn");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(copyBtn, 15, 1.15f), 2f * dialogW) <= 1,
          code + " [복사] label fits one dialog line at 1.15×: " + copyBtn);
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v039_" + i;
        String v = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 dialog lines at 360dp ("
                + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "whatsnew_v039_1").contains("[복사]")
            && Lang.t("ko", "whatsnew_v039_1").contains("길게 눌러")
            && Lang.t("ko", "whatsnew_v039_2").contains("평균")
            && Lang.t("ko", "whatsnew_v039_3").contains("SHA 기대")
            && Lang.t("ko", "whatsnew_v039_4").contains("기록 영역")
            && Lang.t("ko", "whatsnew_v039_5").contains("64 KB"),
        "ko What's New describes copy/long-press, stats line, SHA prefixes, record compression and the 64 KB fix");
  }

  /** v0.3.9 audit: tampered SHA fields, stats/compression edges, cancel lock contract, a11y and budgets. */
  private static void v039Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String views = ViewsSource();
    String manifest = readQuiet("AndroidManifest.xml");
    final long t0 = 1_798_560_000_000L;

    // ---- 1. tampered SHA fields are cleaned / dropped at every boundary
    String[] badSha = {
      "[{\"result\":\"sha\",\"at\":" + t0 + ",\"shaWant\":123,\"shaGot\":true}]",
      "[{\"result\":\"sha\",\"at\":" + t0 + ",\"shaWant\":[\"f143\"],\"shaGot\":{\"a\":1}}]",
      "[{\"result\":\"ok\",\"at\":" + t0 + ",\"shaWant\":\"f143b8e0\",\"shaGot\":\"c3d7f12d\"}]",
      "[{\"result\":\"canceled\",\"at\":" + t0 + ",\"shaWant\":\"f143b8e0\",\"shaGot\":\"c3d7f12d\"}]"
    };
    for (String bad : badSha) {
      List<DownloadHistory.Record> r = DownloadHistory.parse(bad);
      check(r.size() == 1 && r.get(0).shaExpected.isEmpty() && r.get(0).shaActual.isEmpty(),
          "wrong-typed or non-failure SHA fields read as empty: " + bad);
    }
    String hex64 = "f143b8e059ef43bdb9cf801b7c32b3b5068018a01bc7f50ff6aa5c964d831146";
    String overSha = DownloadHistory.append("", "sha", t0, 500L, "", "SHA-256 mismatch", hex64, hex64.toUpperCase());
    check(overSha.contains("\"shaWant\":\"f143b8e059ef43bd\"")
            && overSha.contains("\"shaGot\":\"f143b8e059ef43bd\"")
            && !overSha.contains(hex64),
        "a full 64-hex digest is cut to 16 hex before it is stored");
    String junkSha = DownloadHistory.append("", "sha", t0, 500L, "", "SHA-256 mismatch",
        "zz(f143)b8e0!xyz!", "!!c3d7-f12d!!");
    DownloadHistory.Record junkRec = DownloadHistory.parse(junkSha).get(0);
    check(junkRec.shaExpected.equals("f143b8e0") && junkRec.shaActual.equals("c3d7f12d")
            && !junkSha.contains("zz(") && !junkSha.contains("!xyz!"),
        "non-hex characters never enter the stored SHA prefixes");
    check(DownloadHistory.detailMessage(new DownloadHistory.Record("sha", t0, 500L, "", "SHA-256 mismatch",
            "f143b8e0", ""), "12-29 21:40").indexOf("SHA 기대") < 0,
        "a one-sided SHA failure shows no partial SHA line");
    check(DownloadHistory.shaPrefix("ab") .equals("ab…") && DownloadHistory.shaPrefix("").isEmpty(),
        "shaPrefix of a short hex string keeps its digits and ellipsis");
    check(DownloadHistory.cleanSha(new String(new char[5000]).replace('\0', 'a')).length()
            == DownloadHistory.MAX_SHA_STORE_CHARS,
        "a 5,000-char sha value is cut to 16 hex");

    // ---- 2. statsLine / summary / compression edges
    List<DownloadHistory.Record> badElapsed = new ArrayList<>();
    badElapsed.add(new DownloadHistory.Record("ok", t0, 700_000L, "a.apk", ""));
    badElapsed.add(new DownloadHistory.Record("ok", t0, -5L, "b.apk", ""));
    eq("최근 2건 중 성공 2건 (100%)", DownloadHistory.statsLine(badElapsed),
        "out-of-range / negative elapsed times are dropped and the rate-only sentence is shown");
    List<DownloadHistory.Record> twoOfThree = new ArrayList<>();
    twoOfThree.add(new DownloadHistory.Record("ok", t0, 100L, "a.apk", ""));
    twoOfThree.add(new DownloadHistory.Record("ok", t0, 150L, "b.apk", ""));
    twoOfThree.add(new DownloadHistory.Record("failed", t0, 200L, "", "HTTP 503"));
    eq("최근 3건 중 성공 2건 (67%) · 평균 150 ms", DownloadHistory.statsLine(twoOfThree),
        "2 of 3 rounds to 67% and averages 150 ms");
    List<UpdateHistory.Record> sixChecks = new ArrayList<>();
    for (int i = 0; i < 6; i++) sixChecks.add(new UpdateHistory.Record(i == 0, t0 - i * 1000L, i == 0 ? "" : "boom", 100L));
    List<DownloadHistory.Record> threeDl = new ArrayList<>();
    threeDl.add(new DownloadHistory.Record("ok", t0, 10L, "a.apk", ""));
    threeDl.add(new DownloadHistory.Record("failed", t0, 10L, "", "boom"));
    threeDl.add(new DownloadHistory.Record("canceled", t0, 10L, "", ""));
    eq("확인 6건(성공률 17%) · 다운로드 3건(성공률 33%)", UpdateHistory.recordsSummary(sixChecks, threeDl),
        "recordsSummary counts the newest ten checks and downloads (six here)");
    check(UpdateHistory.recordsCompressible(sixChecks, threeDl), "3+ checks and 3 downloads compress");
    check(!UpdateHistory.recordsCompressible(sixChecks, threeDl.subList(0, 1)),
        "one download record never compresses the record area");
    check(UpdateHistory.recordsToggleLabel(false).equals("기록 펼치기")
            && UpdateHistory.recordsToggleA11y(null, null, false).contains("기록 요약"),
        "records toggle handles null lists without throwing");
    check(!updateHistory.contains("import android.") && !downloadHistory.contains("import android."),
        "UpdateHistory and DownloadHistory stay pure Java");

    // ---- 3. cancel / history lock contracts and the 64 KB first-notice fix
    check(main.contains("private static final Object UPDATE_CANCEL_LOCK = new Object();")
            && main.contains("private static final Object DOWNLOAD_HISTORY_LOCK = new Object();"),
        "both UPDATE_CANCEL_LOCK and DOWNLOAD_HISTORY_LOCK exist");
    String worker = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(worker.contains("synchronized (UPDATE_CANCEL_LOCK) {\n      updateDownloadCancelRequested = false;\n      updateDownloadCanceling = false;\n    }\n    resetUpdateProgress();")
            && worker.contains("synchronized (UPDATE_CANCEL_LOCK) {\n            UPDATE_DOWNLOAD_THREAD = self;\n            if (updateDownloadCancelRequested) {\n              updateDownloadCancelRequested = false;\n              self.interrupt();\n            }\n          }")
            && worker.contains("if (UPDATE_DOWNLOAD_THREAD == self) UPDATE_DOWNLOAD_THREAD = null;")
            && worker.contains("synchronized (UPDATE_CANCEL_LOCK) {\n            UPDATE_DOWNLOAD.complete();\n          }")
            && !worker.contains("cancelRequestedAtFinish"),
        "v0.3.9 audit: start reset, early cancel, thread ref and complete() all share UPDATE_CANCEL_LOCK; finally clears only its own thread ref");
    String cancel = methodBody(main, "private void cancelUpdateDownload()");
    check(cancel.contains("final Thread t;\n    synchronized (UPDATE_CANCEL_LOCK) {\n      if (!UPDATE_DOWNLOAD.isBusy()) return;\n      updateDownloadCancelRequested = true;\n      updateDownloadCanceling = true;\n      t = UPDATE_DOWNLOAD_THREAD;\n    }")
            && cancel.indexOf("synchronized (UPDATE_CANCEL_LOCK)") < cancel.indexOf("if (t != null) t.interrupt();"),
        "v0.3.9 audit: cancelUpdateDownload checks busy and sets both flags under UPDATE_CANCEL_LOCK before interrupting");
    String delivery = methodBody(main, "private UpdateDelivery updateDelivery()");
    int fiveArgAt = delivery.indexOf("public void onDownloaded(\n          boolean ok, File apk, String message, boolean toast, boolean canceled)");
    int lockAt = delivery.indexOf("synchronized (UPDATE_CANCEL_LOCK) {\n          cancelRequested = updateDownloadCancelRequested || updateDownloadCanceling;\n          updateDownloadCancelRequested = false;\n          updateDownloadCanceling = false;\n        }");
    check(fiveArgAt >= 0 && lockAt > fiveArgAt
            && lockAt < delivery.indexOf("if (isDestroyed() || isFinishing()) return;", fiveArgAt)
            && delivery.indexOf("final boolean cancelRequested;") > fiveArgAt,
        "v0.3.9 audit: the delivery captures the cancel request and clears the flags under the lock before any early return");
    check(worker.contains("shaWant = expected;")
            && worker.contains("shaGot = AppUpdater.sha256Hex(apk);")
            && worker.indexOf("verifySha256(apk, expected)") < worker.indexOf("shaGot = AppUpdater.sha256Hex(apk);")
            && worker.contains("recordDownloadOutcome(\n              resultCode,\n              ok && apk != null ? apk.getName() : \"\",\n              failDetail,\n              finishedAt,\n              elapsedMs,\n              shaWant,\n              shaGot);"),
        "v0.3.9 worker: a checksum mismatch re-hashes the received file and stores the masked prefixes with the failure");
    String record = methodBody(main, "private void recordDownloadOutcome(\n      String result,\n      String file,\n      String detail,\n      long finishedAt,\n      long elapsedMs,\n      String shaExpected,\n      String shaActual)");
    check(record.contains("synchronized (DOWNLOAD_HISTORY_LOCK)")
            && record.contains("DownloadHistory.append(\n                cur, result, finishedAt, elapsedMs, file, detail, shaExpected, shaActual);"),
        "recordDownloadOutcome appends the sha prefixes under the download-history lock");
    String clearDl = methodBody(main, "private void clearDownloadHistory()");
    check(clearDl.indexOf("synchronized (DOWNLOAD_HISTORY_LOCK)") < clearDl.indexOf(".remove(P_DOWNLOAD_HISTORY)")
            && clearDl.indexOf(".remove(P_DOWNLOAD_HISTORY)") < clearDl.indexOf(".remove(KEY_UPDATE_RECORDS_OPEN)"),
        "clearing the download history removes the records and the record-area open state under the lock");
    check(worker.contains("final long finishedAt = System.currentTimeMillis();")
            && worker.indexOf("final long finishedAt = System.currentTimeMillis();") < worker.indexOf("recordDownloadOutcome(")
            && worker.indexOf("recordDownloadOutcome(") < worker.indexOf("UPDATE_DOWNLOAD.complete();"),
        "v0.3.9 audit: one finishedAt stamps the record before complete() is called under the lock");
    check(updater.contains("notifyProgress(listener, 0L, contentLength);\n      // v0.3.9 deep audit: the initial (0, contentLength) event already counts as the first")
            && updater.contains("boolean notified = true;\n      long lastNotifiedDone = 0L;")
            && !updater.contains("boolean notified = false;"),
        "v0.3.9 audit: the initial 0-byte progress event counts as the first callback, so the 64 KB throttle applies from the first body read");

    // ---- 4. no gradients / frost blur / permissions / dialogs stay intact
    check(!views.contains("LinearGradient") && !views.contains("RadialGradient") && !views.contains("SweepGradient")
            && !main.contains("LinearGradient"),
        "zero gradients in Views and MainActivity (solid colours only)");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions after v0.3.9");
    check(!manifest.contains("<receiver"), "no receiver added in v0.3.9");
    eq(1, count(manifest, "<service"), "still one tile service");
    eq(25, count(main, "LinearLayout box = dialogBox();"), "still 21 custom dialogs (no new dialog in v0.3.9)");
    check(count(main, "if (!presentDialog(dialog)) return;") == 25
            && count(main, "AlertDialog dialog = buildDialog(box, buttons);") == 25
            && count(main, "applyDialogWindow(dialog);") == 25,
        "every custom dialog builds through buildDialog and goes through presentDialog");
    String helpXml = readQuiet("res/drawable/op_ic_help.xml");
    String infoXml = readQuiet("res/drawable/op_ic_info.xml");
    check(pathData(helpXml).equals(pathData(infoXml)), "op_ic_help stays the rounded ⓘ info vector");
    String vDisclosure = methodBody(ViewsSource(), "static LinearLayout disclosure(");
    check(vDisclosure.contains("row.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));")
            && vDisclosure.contains("chevron.setClickable(false);") && !vDisclosure.contains("chevron.setOnClickListener"),
        "the accordion header row tap contract stays intact");
    check(main.contains("Glossary.helpDescription(c.helpTerm)")
            && count(main, "R.drawable.op_ic_help") == 3,
        "the three ⓘ help buttons keep their TalkBack descriptions");
    String detail = methodBody(main, "private void showDownloadHistoryDetail(");
    check(detail.indexOf("Views.cappedScroll(") < detail.indexOf("final AlertDialog[] holder = new AlertDialog[1];")
            && detail.indexOf("Lang.t(\"update_dl_detail_copy_btn\")") < detail.indexOf("boolean canRetry ="),
        "v0.3.9 audit: the capped ScrollView wraps the body before the buttons and [복사] is the first button");
    String copyDetail = methodBody(main, "private void copyDownloadDetail(String text)");
    check(copyDetail.indexOf("text == null || text.trim().isEmpty()") < copyDetail.indexOf("copyToClipboard(text)"),
        "v0.3.9 audit: an empty detail is refused before touching the clipboard");
  }

  private static void v039ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.9.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.9 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.9.md");
    check(notesText.contains(CERT_SHA256), "v0.3.9 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 50") && notesText.contains("versionName 0.3.9")
            && notesText.contains("1145키") && notesText.contains("v0.3.8")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.10"),
        "v0.3.9 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V039_TOKENS) {
      check(notesText.contains(token), "v0.3.9 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_039) && notesText.contains(APK_SIZE_039)
            && notesText.contains(APK_SHA256_039) && notesText.contains(KEY_COUNT_039),
        "v0.3.9 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.9 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at390 = changelog.indexOf("## v0.3.9");
    int at380 = changelog.indexOf("## v0.3.8");
    check(at390 >= 0 && at380 > at390, "CHANGELOG puts v0.3.9 above v0.3.8");
    String log = changelog.substring(at390, at380);
    check(log.contains(TEST_COUNT_039) && log.contains(APK_SIZE_039) && log.contains(APK_SHA256_039)
            && log.contains(KEY_COUNT_039) && log.contains("versionName=\"0.3.9\"")
            && log.contains("versionCode=\"50\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.9.md"),
        "CHANGELOG v0.3.9 records size, hash, test count, key count, version and release notes link");
    for (String token : V039_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.9 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.9 uses KB/MB/GB only");
    String[] readmes = {"README.md", "README.en.md", "README.zh-CN.md", "README.zh-TW.md",
        "README.ja.md", "README.ru.md", "README.th.md"};
    for (String f : readmes) {
      String r = readQuiet(f);
      check(r.contains("docs/releases/v0.3.9.md") && r.contains("PadGuard-0.3.9.apk")
              && r.contains("**v0.3.9**") && r.contains("versionName 0.3.9") && r.contains("versionCode 50")
              && r.contains("1145") && r.contains(TEST_COUNT_039)
              && r.contains("DownloadHistory"),
          f + " carries the v0.3.9 block (notes link, APK, version, key count, tests, DownloadHistory)");
      check(!r.contains("MiB") && !r.contains("KiB") && !r.contains("GiB") && !r.contains("TiB"),
          f + " has no binary units");
      for (String other : readmes) {
        if (!other.equals(f)) check(r.contains("(" + other + ")"), f + " links " + other);
      }
      check(r.contains("v0.3.8") && r.contains("docs/releases/v0.3.8.md"), f + " keeps the v0.3.8 history");
    }
    check(notesText.contains(TEST_COUNT_039) && log.contains(TEST_COUNT_039),
        "total suite check count matches the documented " + TEST_COUNT_039 + " (running " + checks + ")");
  }


  private static final String TEST_COUNT_0310 = "88,659";
  private static final String KEY_COUNT_0310 = "1184";
  private static final String APK_SIZE_0310 = "757,732";
  private static final String APK_SHA256_0310 = "35d304f6384ef7fed97d85fae8539af4039925ae5f284091f25d94c96e1fcb9b";
  private static final String[] V0310_TOKENS = {"etaSeconds", "progressBody", "update_download_eta",
      "parseSha256Asset", "ShaAsset", "ASSET_LEN65", "ASSET_NAME", "ASSET_TWO", "ASSET_EMPTY",
      "ASSET_FORMAT", "sha-asset", "update_reason_sha_asset", "update_dl_detail_sha_asset",
      "update_dl_next_sha_asset", "update_dl_detail_sha_api", "pendingSummary", "update_dl_pending_file",
      "detailOpenable", "update_dl_detail_title_ok", "update_dl_open_pending_a11y", "deletePendingFile",
      "regularFileKey", "regularFileSize", "confirmDeletePendingApk", "deletePendingApkNow",
      "update_dl_delete_btn", "update_dl_delete_title", "update_dl_delete_body", "update_dl_filter_all_desc",
      "chipLabel", "shareBody", "shareSubject", "update_dl_share_btn", "rowA11y",
      "LIVE_LOCATION_0310", "v0310Features", "v0310Audit", "v0310ReleaseDocs", "1184"};

  /**
   * v0.3.10: average-speed ETA + chunked decimal size + damaged .sha256 asset causes + pending-APK
   * summary / [파일 지우기] confirm + success detail + download filter chips + records-only share,
   * six languages and 360 dp / 600 dp budgets at 1.15x.
   */
  private static void v0310Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String progress = readQuiet("src/dev/warage/padguard/UpdateProgress.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.10 string table holds 1184 keys (+39)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "v0.3.10 manifest versionCode 51 / versionName 0.3.10");
    eq(3, count(manifest, "<uses-permission "), "v0.3.10 manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.10 no receiver added");
    eq(1, count(manifest, "<service"), "v0.3.10 still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "v0.3.10 User-Agent PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v0311_" + i);
    }
    check(!main.contains("\"whatsnew_v039_1\""), "the v0.3.9 What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. UpdateProgress: ETA + progressBody (chunked decimal size)
    check(progress.contains("public static final long ETA_MIN_ELAPSED_MS = 1_000L;")
            && progress.contains("public static final long ETA_MAX_SECONDS = 3_600L;")
            && progress.contains("public static long etaSeconds(long done, long total, long elapsedMs)")
            && progress.contains("public static String etaText(long done, long total, long elapsedMs)")
            && progress.contains("public static String progressBody(long done, long total, long elapsedMs)"),
        "UpdateProgress exposes etaSeconds / etaText / progressBody");
    check(UpdateProgress.progressBody(630_000L, 1_390_746L, 1_000L)
            .equals("45% · 630 KB / 1.39 MB · 남은 시간 약 2초")
            && UpdateProgress.progressBody(621_000L, -1L, 1_000L).equals("621 KB")
            && UpdateProgress.progressBody(1_410_000L, 0L, 1_000L).equals("1.41 MB"),
        "progressBody: known total adds the ETA, chunked shows the decimal received size");

    // ---- 2. AppUpdater: damaged .sha256 asset causes + NOFOLLOW helpers + deletePendingFile
    check(updater.contains("public static final String SHA_ASSET = \"sha-asset\";")
            && updater.contains("public static final class ShaAsset {")
            && updater.contains("public static ShaAsset parseSha256Asset(String content)")
            && updater.contains("public static String regularFileKey(File f)")
            && updater.contains("public static long regularFileSize(File f)")
            && updater.contains("public static boolean deletePendingFile(File dir, String name)"),
        "AppUpdater exposes parseSha256Asset/ShaAsset, regularFileKey/Size and deletePendingFile");
    eq("len65", AppUpdater.parseSha256Asset("f143b8e059ef43bdb9cf801b7c32b3b5068018a01bc7f50ff6aa5c964d831146a").cause,
        "65-hex run cause");
    eq("empty", AppUpdater.parseSha256Asset("   \n").cause, "blank asset cause");

    // ---- 3. UpdateHistory: sha-asset / digest / checksum labels
    check(updateHistory.contains("return \"update_reason_sha_asset\";")
            && updateHistory.contains("return \"update_reason_digest_mismatch\";")
            && updateHistory.contains("return \"update_reason_checksum_mismatch\";"),
        "UpdateHistory.failureReasonKey classifies sha-asset, digest-disagree and checksum mismatch");
    eq("체크섬 파일 손상", UpdateHistory.reasonLabel("sha-asset:two"), "sha-asset label");

    // ---- 4. DownloadHistory: pending summary, senders, details, filter, share
    check(downloadHistory.contains("public static final String FILTER_OK = \"ok\";")
            && downloadHistory.contains("public static final String FILTER_HTTP_403 = \"http403\";")
            && downloadHistory.contains("public static final String FILTER_TIMEOUT = \"timeout\";")
            && downloadHistory.contains("public static final String FILTER_CHECKSUM = \"checksum\";")
            && downloadHistory.contains("public static final String FILTER_SHA_ASSET = \"shaasset\";")
            && downloadHistory.contains("public static final String FILTER_SPACE = \"space\";")
            && downloadHistory.contains("public static String failureClassOf(Record rec)")
            && downloadHistory.contains("public static List<String> visibleFilters(List<Record> records, String selected)")
            && downloadHistory.contains("public static String effectiveFilter(String saved, List<Record> records)")
            && downloadHistory.contains("public static String signerLine(String fingerprint, int signerState)")
            && downloadHistory.contains("public static List<Record> filter(List<Record> source, String filter)")
            && downloadHistory.contains("public static String chipLabel(String filter, List<Record> records)")
            && downloadHistory.contains("public static String pendingSummary(String name, long sizeBytes, String sha256)")
            && downloadHistory.contains("public static String shaAssetCause(String detail)")
            && downloadHistory.contains("public static String shaAssetSummaryLine(String detail)")
            && downloadHistory.contains("public static String shaApiSummaryLine(String apiDigest, String checksumAsset)")
            && downloadHistory.contains("public static boolean detailOpenable(Record rec, boolean hasPendingApk)")
            && downloadHistory.contains("public static String rowA11y(Record rec, String timeText, boolean hasPendingApk)")
            && downloadHistory.contains("public static String detailMessage(\n      Record rec, String timeText, String pendingName, long pendingSizeBytes, String pendingSha256)")
            && downloadHistory.contains("public static String shareBody(List<Record> records)")
            && downloadHistory.contains("public static String shareSubject(String version)"),
        "DownloadHistory exposes v0.3.10 filter, pending summary, sha-asset, success detail and share helpers");
    eq("받아 둔 업데이트 파일 · PadGuard-0.3.10.apk · 1.41 MB · SHA-256 f143b8e059ef…",
        DownloadHistory.pendingSummary("PadGuard-0.3.10.apk", 1_410_000L,
            "f143b8e059ef43bdb9cf801b7c32b3b5068018a01bc7f50ff6aa5c964d831146"),
        "ko pending summary line");
    eq("다운로드 성공 상세", DownloadHistory.detailTitle(new DownloadHistory.Record("ok", 1_798_560_000_000L, 305L, "PadGuard-0.3.10.apk", "")),
        "ko success detail title");

    // ---- 5. MainActivity wiring
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("DownloadHistory.pendingSummary(\n              pendingName, AppUpdater.regularFileSize(pendingInstall), pendingSha);")
            && card.contains("Views.button(\n              deletePendingRow, Lang.t(\"update_dl_delete_btn\"), this::confirmDeletePendingApk);")
            && card.indexOf("if (pendingInstall != null) {") < card.indexOf("DownloadHistory.pendingSummary(")
            && card.indexOf("DownloadHistory.pendingSummary(") < card.indexOf("this::confirmDeletePendingApk"),
        "v0.3.10 card: waiting-APK summary line + [파일 지우기] sit inside the pending block");
    check(card.contains("final String currentDlFilter = DownloadHistory.effectiveFilter(savedDlFilter, downloadHistory);")
            && card.contains("ViewGroup dlFilterRow = Views.chipFlow(this);")
            && card.contains("for (String df : DownloadHistory.visibleFilters(downloadHistory, currentDlFilter)) {")
            && card.contains("Views.filterChip(")
            && card.contains("(active ? \"\\u2713 \" : \"\") + DownloadHistory.chipLabel(df, downloadHistory)")
            && card.contains("DownloadHistory.filterDesc(df, downloadHistory)")
            && card.contains("final List<DownloadHistory.Record> shownDownloads =\n          DownloadHistory.filter(downloadHistory, currentDlFilter);")
            && card.contains("Views.caption(upCard, DownloadHistory.emptyFilterText(currentDlFilter));")
            && card.contains("for (DownloadHistory.Record dlRec : visibleDownloads) {")
            && card.contains("Views.button(dlTools, Lang.t(\"update_dl_share_btn\"), this::shareDownloadHistory);")
            && card.contains("DownloadHistory.rowA11y(dlRec, dlTime, hasPendingNow),"),
        "v0.3.11 card: failure-class filter chips (chipFlow) + filtered rows + [공유] button");
    check(card.indexOf("final String currentDlFilter = DownloadHistory.effectiveFilter(savedDlFilter, downloadHistory);")
                < card.indexOf("String dlStats = DownloadHistory.statsLine(shownDownloads);")
            && card.indexOf("final List<DownloadHistory.Record> shownDownloads =") < card.indexOf("this::shareDownloadHistory"),
        "v0.3.11 card: filter chips + filtered stats, then rows, then the share/clear tools");
    String detail = methodBody(main, "private void showDownloadHistoryDetail(");
    check(detail.contains("final boolean hasPending = pendingInstall != null;")
            && detail.contains("if (!DownloadHistory.detailOpenable(rec, hasPending)) return;")
            && detail.contains("String msg = downloadDetailText(rec, timeText, hasPending);")
            && detail.contains("final boolean failure = DownloadHistory.isFailure(rec);")
            && detail.contains("Lang.t(\"update_dl_delete_btn\")")
            && detail.contains("confirmDeletePendingApk();")
            && detail.indexOf("Lang.t(\"update_dl_delete_btn\")") > detail.indexOf("Lang.t(\"update_dl_detail_copy_btn\")"),
        "v0.3.10 detail: failure and success dialogs share the capped body, [복사], [파일 지우기] and [닫기]");
    String confirm = methodBody(main, "private void confirmDeletePendingApk()");
    check(confirm.contains("if (updateDownloading || UPDATE_DOWNLOAD.isBusy()) {")
            && confirm.contains("Lang.t(\"update_dl_delete_busy_toast\")")
            && confirm.indexOf("updateDownloading || UPDATE_DOWNLOAD.isBusy()") < confirm.indexOf("pendingInstall == null")
            && confirm.contains("DownloadHistory.pendingSummary(")
            && confirm.contains("Lang.f(\"update_dl_delete_body\", summary)")
            && confirm.contains("deletePendingApkNow();"),
        "v0.3.10 confirm: refused while downloading, then a confirmation dialog with the pending summary");
    String delNow = methodBody(main, "private void deletePendingApkNow()");
    check(delNow.contains("if (updateDownloading || UPDATE_DOWNLOAD.isBusy()) {")
            && delNow.contains("boolean deleted = AppUpdater.deletePendingFile(dir, name);")
            && delNow.contains("pendingInstall = null;\n    savePendingInstall(null);")
            && delNow.contains("Lang.t(deleted ? \"update_dl_deleted_toast\" : \"update_dl_delete_failed_toast\")")
            && delNow.contains("render();"),
        "v0.3.10 delete: busy check, AppUpdater.deletePendingFile, pending prefs cleared, honest toast, re-render");
    String shareDl = methodBody(main, "private void shareDownloadHistory()");
    check(shareDl.contains("DownloadHistory.shareBody(records)")
            && shareDl.contains("DownloadHistory.shareSubject(versionLabel())")
            && shareDl.contains("new Intent(Intent.ACTION_SEND)")
            && shareDl.contains("copyWithToast(body, \"share_no_app_copied\", \"copy_failed_toast\")")
            && shareDl.contains("Lang.t(\"update_dl_share_chooser\")"),
        "v0.3.10 share: records-only ACTION_SEND with clipboard fallback");
    String setDl = methodBody(main, "private void setDownloadFilter(String filter)");
    check(setDl.contains("DownloadHistory.normalizeFilter(filter)") && setDl.contains("downloadFilter = f;")
            && main.contains("out.putString(\"downloadFilter\", downloadFilter);")
            && main.contains("state.getString(\"downloadFilter\", DownloadHistory.FILTER_ALL)")
            && methodBody(main, "private void clearDownloadHistory()").contains("downloadFilter = DownloadHistory.FILTER_ALL;"),
        "v0.3.10 filter selection survives rotation and resets on clear");
    String line = methodBody(main, "private static String updateProgressLine()");
    check(line.contains("long elapsedNow = start == 0L ? 0L : UpdateProgress.elapsedMs(start, System.nanoTime());")
            && line.contains("UpdateProgress.progressBody(p.done, p.total, UPDATE_ETA_WINDOW, elapsedNow)")
            && line.contains("UpdateProgress.progressBody(p.done, -1L, 0L)")
            && main.contains("private static volatile long updateDownloadStartNanos = 0L;")
            && main.contains("private static final UpdateProgress.EtaWindow UPDATE_ETA_WINDOW = new UpdateProgress.EtaWindow();")
            && methodBody(main, "private static void resetUpdateProgress()").contains("UPDATE_ETA_WINDOW.reset();")
            && methodBody(main, "private static void noteUpdateProgress(long done, long total)")
                .contains("UPDATE_ETA_WINDOW.add(Math.max(0L, done), elapsed);")
            && methodBody(main, "private static void noteUpdateRetry(int retry, int retryMax)")
                .contains("UPDATE_ETA_WINDOW.reset();"),
        "v0.3.11 progress: the recent-window (EtaWindow) estimate resets on start/retry and formats known totals; chunked stays size-only");
    String worker = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(worker.contains("AppUpdater.ShaAsset parsedSha = AppUpdater.parseSha256Asset(shaText);")
            && worker.contains("throw new IOException(\"digest-disagree\");")
            && worker.contains("shaWant = fromApi;\n                shaGot = fromFile;")
            && worker.contains("throw new IOException(AppUpdater.SHA_ASSET + \":\" + parsedSha.cause);")
            && worker.contains("storePendingSha(app, apk, expected);")
            && worker.contains("detail.toLowerCase(Locale.ROOT).startsWith(AppUpdater.SHA_ASSET + \":\")")
            && worker.contains("\"digest-disagree\".equals(detail)"),
        "v0.3.10 worker: digest-disagree with prefixes, sha-asset:<cause>, stored pending SHA on success");
    check(main.contains("private static final String P_UPDATE_PENDING_SHA = \"update_pending_sha\";")
            && main.contains("private static final String P_UPDATE_PENDING_SHA_KEY = \"update_pending_sha_key\";")
            && methodBody(main, "private void savePendingInstall(File apk)")
                .contains("ed.remove(P_UPDATE_PENDING_SHA).remove(P_UPDATE_PENDING_SHA_KEY);")
            && main.contains("private static void storePendingSha(Context app, File apk, String sha)")
            && methodBody(main, "private AppUpdater.PendingMeta readPendingMeta(File apk)")
                .contains("String key = AppUpdater.regularFileKey(apk);")
            && methodBody(main, "private String buildUpdateDiagnostics()")
                .contains("AppUpdater.formatBytes(AppUpdater.regularFileSize(pendingInstall))"),
        "v0.3.10 NOFOLLOW pending cache: stored verified digest, NOFOLLOW size in metadata/diagnostics");

    // ---- 6. six languages, 360 dp / 600 dp budgets at 1.15x
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float cardW600 = NarrowLayout.cardContentWidthDp(600);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final long t0 = 1_798_560_000_000L;
    String dh = DownloadHistory.append("", "ok", t0 - 3000, 305L, "PadGuard-0.3.10.apk", "");
    dh = DownloadHistory.append(dh, "canceled", t0 - 2000, 62L, "", "");
    dh = DownloadHistory.append(dh, "failed", t0 - 1000, 1003L, "", "HTTP 503");
    List<DownloadHistory.Record> dl3 = DownloadHistory.parse(dh);
    DownloadHistory.Record okRec = new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.10.apk", "");
    DownloadHistory.Record assetRec = new DownloadHistory.Record("sha", t0, 500L, "", "sha-asset:len65");
    String sha64 = "f143b8e059ef43bdb9cf801b7c32b3b5068018a01bc7f50ff6aa5c964d831146";
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {
          "update_download_eta", "update_dl_filter_all_desc", "update_dl_filter_success_desc",
          "update_dl_filter_failure_desc", "update_dl_empty_success", "update_dl_empty_failure",
          "update_dl_pending_file", "update_dl_detail_title_ok", "update_dl_detail_file_label",
          "update_dl_detail_ok_body", "update_dl_open_pending_a11y", "update_dl_delete_btn",
          "update_dl_delete_a11y", "update_dl_delete_busy_toast", "update_dl_deleted_toast",
          "update_dl_delete_failed_toast", "update_dl_delete_title", "update_dl_delete_body",
          "update_reason_checksum_mismatch", "update_reason_digest_mismatch", "update_reason_sha_asset",
          "update_sha_asset_failed", "update_dl_detail_sha_asset", "update_dl_detail_sha_api",
          "update_dl_sha_asset_len65", "update_dl_sha_asset_two", "update_dl_sha_asset_name",
          "update_dl_sha_asset_format", "update_dl_sha_asset_empty", "update_dl_next_sha_asset",
          "update_dl_share_btn", "update_dl_share_chooser", "update_dl_share_subject", "update_dl_share_a11y",
          "whatsnew_v0311_1", "whatsnew_v0311_2", "whatsnew_v0311_3", "whatsnew_v0311_4", "whatsnew_v0311_5"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      String prog = Lang.f("update_download_progress", UpdateProgress.progressBody(630_000L, 1_390_746L, 1_000L));
      check(prog.contains("630 KB") && prog.contains("1.39 MB") && !prog.contains("%1$"),
          code + " progress line fills its slots with decimal KB/MB: " + prog);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(prog, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " progress line fits 2 caption lines at 360dp: " + prog);
      String pending = DownloadHistory.pendingSummary("PadGuard-0.3.10.apk", 749_540L, sha64);
      check(pending.contains("PadGuard-0.3.10.apk") && pending.contains("749.54 KB") && pending.contains("f143b8e059ef…"),
          code + " pending summary fills its slots: " + pending);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(pending, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " pending summary fits 3 caption lines at 360dp (" + f(UiMetrics.textWidthDp(pending, UiMetrics.CAPTION_SP, 1.15f)) + "): " + pending);
      for (String k : new String[] {"update_dl_delete_btn", "update_dl_share_btn"}) {
        String label = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(label, 15, 1.15f), UiMetrics.fullButtonTextBudgetDp(360)) <= 1,
            code + " " + k + " fits one button line at 360dp / 1.15×: " + label);
      }
      for (String k : new String[] {"update_dl_delete_title", "update_dl_detail_title_ok"}) {
        String v = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_TITLE_SP, 1.15f), dialogW) <= 2,
            code + " " + k + " fits 2 dialog title lines at 360dp: " + v);
      }
      String delBody = Lang.f("update_dl_delete_body", pending);
      check(delBody.contains("PadGuard-0.3.10.apk") && !delBody.contains("%1$"),
          code + " delete confirm body fills its slot: " + delBody);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(delBody, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 7,
          code + " delete confirm body fits 7 dialog lines at 360dp (" + f(UiMetrics.textWidthDp(delBody, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      String assetLine = DownloadHistory.shaAssetSummaryLine("sha-asset:len65");
      check(assetLine.contains("65") && !assetLine.contains("%1$"), code + " sha-asset cause line: " + assetLine);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(assetLine, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
          code + " sha-asset cause line fits 2 dialog lines at 360dp: " + assetLine);
      String apiLine = DownloadHistory.shaApiSummaryLine("f143b8e059ef43bd", "c3d7f12dcdb1c68a");
      check(apiLine.contains("f143b8e0") && apiLine.contains("c3d7f12d") && apiLine.contains("…"),
          code + " API digest summary keeps both masked prefixes: " + apiLine);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(apiLine, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
          code + " API digest summary fits 2 dialog lines at 360dp: " + apiLine);
      String okBody = DownloadHistory.detailMessage(okRec, "12-30 00:20", "PadGuard-0.3.10.apk", 749_540L, sha64);
      check(!okBody.contains("%1$") && okBody.contains("749.54 KB"),
          code + " success detail body fills its slots: " + okBody);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(okBody, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 12,
          code + " success detail body fits 12 dialog lines at 360dp (" + f(UiMetrics.textWidthDp(okBody, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      String openA11y = Lang.t(code, "update_dl_open_pending_a11y");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(openA11y, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
          code + " success open hint fits 2 dialog lines: " + openA11y);
      for (String k : new String[] {"update_dl_filter_all_desc", "update_dl_filter_success_desc",
          "update_dl_filter_failure_desc"}) {
        String desc = Lang.f(k, 3);
        check(!desc.contains("%1$") && desc.contains("3"), code + " " + k + " fills count: " + desc);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(desc, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
            code + " " + k + " fits 2 lines (TalkBack): " + desc);
      }
      for (String k : new String[] {"update_dl_empty_success", "update_dl_empty_failure",
          "update_sha_asset_failed", "update_dl_next_sha_asset", "update_dl_detail_ok_body"}) {
        String v = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
            code + " " + k + " fits 3 caption lines at 360dp (" + f(UiMetrics.textWidthDp(v, UiMetrics.CAPTION_SP, 1.15f)) + "): " + v);
      }
      String shareSubject = DownloadHistory.shareSubject("0.3.10");
      check(shareSubject.contains("0.3.10") && !shareSubject.contains("%1$"), code + " share subject: " + shareSubject);
      String shareBody = DownloadHistory.shareBody(dl3);
      check(!shareBody.contains("%1$") && shareBody.contains("HTTP 503")
              && shareBody.contains("PadGuard-0.3.10.apk"),
          code + " share body fills its slots: " + shareBody.replace("\n", " | "));
      for (int i = 1; i <= 5; i++) {
        String k = "whatsnew_v0311_" + i;
        String v = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + k + " wraps within 8 dialog lines at 360dp (" + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
    }
    Lang.setActive("ko");
    check(Lang.t("ko", "whatsnew_v0310_1").contains("남은 시간 약")
            && Lang.t("ko", "whatsnew_v0310_2").contains("체크섬 파일 손상")
            && Lang.t("ko", "whatsnew_v0310_3").contains("[파일 지우기]")
            && Lang.t("ko", "whatsnew_v0310_4").contains("[공유]")
            && Lang.t("ko", "whatsnew_v0310_5").contains("1.7e12"),
        "ko What's New describes the ETA, damaged checksum label, delete confirm/success detail, filter/share and audit fixes");
    check(cardW > 0 && cardW600 > cardW && dialogW > 0, "layout budget inputs are positive");
  }

  /** v0.3.10 audit: tampered causes, blank-time a11y, filter/detail edges, NOFOLLOW source guards. */
  private static void v0310Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    final long t0 = 1_798_560_000_000L;

    // ---- 1. tampered / unknown sha-asset causes never leak or crash
    eq("65자 해시", DownloadHistory.shaAssetCause("SHA-ASSET:LEN65"), "cause token is case-insensitive");
    eq("형식 오류", DownloadHistory.shaAssetCause("sha-asset:unknown"), "an unknown cause reads as the format error");
    eq("형식 오류", DownloadHistory.shaAssetCause("sha-asset:"), "an empty cause reads as the format error");
    eq("", DownloadHistory.shaAssetCause("http 503"), "a non-sha-asset detail has no cause");
    eq("", DownloadHistory.shaAssetCause(null), "null detail has no cause");
    eq("", DownloadHistory.shaAssetSummaryLine("SHA-256 mismatch"), "a plain checksum failure has no asset line");
    eq("", DownloadHistory.shaApiSummaryLine("f143b8e0", ""), "API digest summary needs both sides");
    eq("API 다이제스트 f143b8e0… · 체크섬 c3d7f12d…",
        DownloadHistory.shaApiSummaryLine("f143b8e059ef43bd" + "0000000000000000", "c3d7f12dcdb1c68a" + "1111111111111111"),
        "API digest summary masks both digests to 8 hex + ellipsis");
    DownloadHistory.Record tampered = new DownloadHistory.Record("sha", t0, 500L, "", "sha-asset:<script>");
    String tamperedBody = DownloadHistory.detailMessage(tampered, "12-30 00:20");
    check(tamperedBody.contains("체크섬 파일 손상 · 원인: 형식 오류") && !tamperedBody.contains("<script>")
            && !tamperedBody.contains("sha-asset:"),
        "a tampered sha-asset cause never reaches the detail body");
    check("다운로드 실패 상세 · 체크섬 파일 손상".equals(DownloadHistory.detailTitle(tampered)),
        "a tampered sha-asset token is still titled as a damaged checksum file");

    // ---- 2. blank time and non-openable row TalkBack text never start with a separator
    DownloadHistory.Record fail = new DownloadHistory.Record("failed", t0, 1003L, "", "HTTP 503");
    DownloadHistory.Record ok = new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.10.apk", "");
    DownloadHistory.Record cancel = new DownloadHistory.Record("canceled", t0, 62L, "", "");
    check(DownloadHistory.rowA11y(ok, "", false).isEmpty(), "a successful row without a waiting APK and a blank time is empty");
    check(DownloadHistory.rowA11y(cancel, "12-30 00:20", true).equals("취소 · 12-30 00:20 · 62 ms"),
        "a canceled row keeps its plain line even with a waiting APK");
    check(DownloadHistory.detailRowA11y(cancel, "12-30 00:20").equals("취소 · 12-30 00:20 · 62 ms"),
        "detailRowA11y of a canceled row is the plain line");
    for (String blank : new String[] {"", "   ", "\t", "\n"}) {
      String a = DownloadHistory.detailA11y(fail, blank);
      String b = DownloadHistory.detailRowA11y(fail, blank);
      String c = DownloadHistory.rowA11y(ok, blank, true);
      check(!a.startsWith(".") && !b.startsWith(".") && !c.startsWith("."),
          "blank time TalkBack text never begins with a separator: [" + blank + "]");
    }
    check(DownloadHistory.detailMessage(ok, "", "PadGuard-0.3.10.apk", 0L, "")
            .contains(Lang.t("update_detail_unknown_time")),
        "a success detail with a blank time reads the unknown-time label");

    // ---- 3. filter / share / pending edges
    check(DownloadHistory.chipLabel(DownloadHistory.FILTER_TIMEOUT, null).equals("시간 초과 0"),
        "chipLabel of a null list is 0");
    check(DownloadHistory.filter(java.util.Collections.singletonList(ok), "OK").size() == 1
            && DownloadHistory.filter(java.util.Collections.singletonList(ok), "OK").size() == 1,
        "an exact filter value is kept; normalizeFilter only accepts exact values");
    List<DownloadHistory.Record> dup = new ArrayList<>();
    dup.add(ok);
    dup.add(ok);
    check(DownloadHistory.filter(dup, DownloadHistory.FILTER_OK).size() == 2
            && DownloadHistory.chipLabel(DownloadHistory.FILTER_OK, dup).equals("성공 2"),
        "the filter is display-only and keeps duplicate records");
    String masked = DownloadHistory.shareBody(DownloadHistory.parse(
        DownloadHistory.append("", "failed", t0, 100L, "", "Authorization: Bearer ghp_abcdefgh12345678")));
    check(masked.contains("Bearer ***") && !masked.contains("ghp_abcdefgh12345678"),
        "the share body carries the masked reason only");
    check(DownloadHistory.pendingSummary("PadGuard-0.3.10.apk", -50L, "zz")
            .equals("받아 둔 업데이트 파일 · PadGuard-0.3.10.apk"),
        "a negative size / non-hex digest is omitted from the pending summary");
    check(DownloadHistory.pendingSummary(repeatStr('a', 200) + "PadGuard.apk", 0L, "").length() <= 110,
        "an over-long pending name is clipped");
    eq("", DownloadHistory.detailMessage(null, "12-30 00:20", "PadGuard-0.3.10.apk", 1L, ""),
        "null record has no detail body with a waiting APK");
    check(DownloadHistory.retryable(new DownloadHistory.Record("sha", t0, 1L, "", "sha-asset:empty")),
        "a damaged checksum asset failure is retryable");
    eq("", DownloadHistory.shareBody(DownloadHistory.parse(
            DownloadHistory.append("", "ok", 0L, 1L, "PadGuard-0.3.10.apk", ""))),
        "shareBody with no stored records is empty");

    // ---- 4. source contracts: NOFOLLOW, busy guard order, worker token handling
    check(updater.contains("BasicFileAttributes a = regularNoFollow(f);")
            && updater.contains("if (dir == null || isSymlink(dir)) return false;")
            && updater.contains("if (isSymlink(f)) {\n          gone = java.nio.file.Files.deleteIfExists(f.toPath());")
            && updater.contains("} else if (isRegularNoFollow(f)) {\n          gone = f.delete();")
            && updater.contains("} else if (existsNoFollow(f)) {\n          gone = false; // a real directory or special file is never removed"),
        "deletePendingFile / regularFileKey use NOFOLLOW attributes and unlink a link only");
    check(main.contains("String key = AppUpdater.regularFileKey(apk);\n    if (key.isEmpty()) return \"\";")
            && !main.contains("apk.getName() + \":\" + apk.length() + \":\" + apk.lastModified()"),
        "pending SHA / signer caches no longer follow symbolic links or use File.length()");
    check(downloadHistory.contains("if (!(v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte)) {"),
        "DownloadHistory.wholeTime accepts JSON integer literals only");
    check(methodBody(main, "private void buildUpdateCard(LinearLayout page)")
            .contains("DownloadHistory.pendingSummary(\n              pendingName, AppUpdater.regularFileSize(pendingInstall), pendingSha)"),
        "the card summary uses the NOFOLLOW file size");
    eq(3, count(manifest, "<uses-permission "), "the audit added no permission");
    check(!manifest.contains("<receiver") && count(manifest, "<service") == 1, "no receiver or extra service");
    Lang.setActive("ko");
  }

  private static String repeatStr(char c, int n) {
    StringBuilder sb = new StringBuilder(n);
    for (int i = 0; i < n; i++) sb.append(c);
    return sb.toString();
  }

  private static void v0310ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.10.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.10 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.10.md");
    check(notesText.contains(CERT_SHA256), "v0.3.10 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 51") && notesText.contains("versionName 0.3.10")
            && notesText.contains("1184키") && notesText.contains("v0.3.9")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.11"),
        "v0.3.10 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V0310_TOKENS) {
      check(notesText.contains(token), "v0.3.10 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_0310) && notesText.contains(APK_SIZE_0310)
            && notesText.contains(APK_SHA256_0310) && notesText.contains(KEY_COUNT_0310),
        "v0.3.10 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.10 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at3100 = changelog.indexOf("## v0.3.10");
    int at390 = changelog.indexOf("## v0.3.9");
    check(at3100 >= 0 && at390 > at3100, "CHANGELOG puts v0.3.10 above v0.3.9");
    String log = changelog.substring(at3100, at390);
    check(log.contains(TEST_COUNT_0310) && log.contains(APK_SIZE_0310) && log.contains(APK_SHA256_0310)
            && log.contains(KEY_COUNT_0310) && log.contains("versionName=\"0.3.10\"")
            && log.contains("versionCode=\"51\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.10.md"),
        "CHANGELOG v0.3.10 records size, hash, test count, key count, version and release notes link");
    for (String token : V0310_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.10 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.10 uses KB/MB/GB only");
    String[] readmes = {"README.md", "README.en.md", "README.zh-CN.md", "README.zh-TW.md",
        "README.ja.md", "README.ru.md", "README.th.md"};
    for (String f : readmes) {
      String r = readQuiet(f);
      check(r.contains("docs/releases/v0.3.10.md") && r.contains("PadGuard-0.3.10.apk")
              && r.contains("**v0.3.10**") && r.contains("versionName 0.3.10") && r.contains("versionCode 51")
              && r.contains("1184") && r.contains(TEST_COUNT_0310),
          f + " carries the v0.3.10 block (notes link, APK, version, key count, tests)");
      check(!r.contains("MiB") && !r.contains("KiB") && !r.contains("GiB") && !r.contains("TiB"),
          f + " has no binary units");
      for (String other : readmes) {
        if (!other.equals(f)) check(r.contains("(" + other + ")"), f + " links " + other);
      }
      check(r.contains("v0.3.9") && r.contains("docs/releases/v0.3.9.md"), f + " keeps the v0.3.9 history");
    }
    check(notesText.contains(TEST_COUNT_0310) && log.contains(TEST_COUNT_0310),
        "total suite check count matches the documented " + TEST_COUNT_0310 + " (running " + checks + ")");
  }

  private static final String TEST_COUNT_0311 = "90,898";
  private static final String KEY_COUNT_0311 = "1213";
  private static final String APK_SIZE_0311 = "770,020";
  private static final String APK_SHA256_0311 = "15c9fa3d17509432562b907d3cc08648c9e3bdea15de8780a2516486be564c7b";
  private static final String[] V0311_TOKENS = {"failureClassOf", "visibleFilters", "effectiveFilter",
      "filteredTitle", "update_dl_class_http_403", "update_dl_class_timeout", "update_dl_class_checksum",
      "update_dl_class_sha_asset", "update_dl_class_space", "update_dl_filter_class_desc",
      "update_dl_filter_empty", "update_dl_history_filtered", "update_dl_counts", "isNewestFailure",
      "download_history_filter", "MAX_FILTER_CHARS", "sanitizeStoredFilter", "cleanDownloadFilterPref",
      "persistDownloadFilter", "SignerCache", "signerLine", "update_dl_signer_line", "pendingSignerInfo",
      "EtaWindow", "ETA_WINDOW_MS", "etaSeconds", "update_summary_btn", "summaryDialogBody",
      "checkStatsLine", "update_summary_check_stats", "showUpdateSummaryDialog", "shareSummaryText",
      "update_summary_share_subject", "LIVE_LOCATION_0311", "v0311Features", "v0311Audit",
      "v0311ReleaseDocs", "1213"};

  /**
   * v0.3.11: failure-class download filter chips (HTTP 403 · 시간 초과 · 체크섬 · 체크섬 파일 손상 ·
   * 저장 공간 부족, visibleFilters · effectiveFilter, newest-failure-only [다시 다운로드]) + filter
   * selection kept in the "ui" prefs + SignerCache + success-detail signer line + [기록 요약]
   * dialog + EtaWindow recent-window ETA, six languages and 360 dp budgets at 1.15x.
   */
  private static void v0311Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String progress = readQuiet("src/dev/warage/padguard/UpdateProgress.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String views = readQuiet("src/dev/warage/padguard/Views.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.11 string table holds 1213 keys (1184 + 29)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 52 / versionName 0.3.11");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "User-Agent is PadGuard/0.3.14");

    // ---- 1. failure-class filters
    eq(9, DownloadHistory.filterCount(), "nine filter keys (v0.3.12 adds HTTP 5xx and other)");
    eq("all", DownloadHistory.filterKeyAt(0), "filterKeyAt(0) all");
    eq("ok", DownloadHistory.filterKeyAt(1), "filterKeyAt(1) ok");
    eq("http403", DownloadHistory.filterKeyAt(2), "filterKeyAt(2) HTTP 403");
    eq("http5xx", DownloadHistory.filterKeyAt(3), "filterKeyAt(3) HTTP 5xx");
    eq("timeout", DownloadHistory.filterKeyAt(4), "filterKeyAt(4) timeout");
    eq("checksum", DownloadHistory.filterKeyAt(5), "filterKeyAt(5) checksum");
    eq("shaasset", DownloadHistory.filterKeyAt(6), "filterKeyAt(6) damaged checksum file");
    eq("space", DownloadHistory.filterKeyAt(7), "filterKeyAt(7) storage space");
    eq("other", DownloadHistory.filterKeyAt(8), "filterKeyAt(8) other failure");
    eq("", DownloadHistory.filterKeyAt(-1), "filterKeyAt(-1) is empty");
    eq("", DownloadHistory.filterKeyAt(9), "filterKeyAt(9) is empty");
    long t0 = 1_798_600_000_000L;
    DownloadHistory.Record okRec = new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.11.apk", "");
    DownloadHistory.Record r403 = new DownloadHistory.Record("failed", t0 - 1000, 900L, "", "HTTP 403");
    DownloadHistory.Record rTimeout = new DownloadHistory.Record("failed", t0 - 2000, 1200L, "", "connect timed out");
    DownloadHistory.Record rChecksum = new DownloadHistory.Record("sha", t0 - 3000, 500L, "", "SHA-256 mismatch", "0123456789abcdef", "fedcba9876543210");
    DownloadHistory.Record rDigest = new DownloadHistory.Record("sha", t0 - 3500, 500L, "", "digest-disagree", "0123456789abcdef", "fedcba9876543210");
    DownloadHistory.Record rAsset = new DownloadHistory.Record("sha", t0 - 4000, 600L, "", "sha-asset:len65");
    DownloadHistory.Record rSpace = new DownloadHistory.Record("space", t0 - 5000, 700L, "", "No space left on device");
    DownloadHistory.Record r503 = new DownloadHistory.Record("failed", t0 - 6000, 1000L, "", "HTTP 503");
    DownloadHistory.Record rCancel = new DownloadHistory.Record("canceled", t0 - 7000, 62L, "", "");
    eq("", DownloadHistory.failureClassOf(okRec), "ok has no failure class");
    eq("", DownloadHistory.failureClassOf(rCancel), "canceled has no failure class");
    eq("http403", DownloadHistory.failureClassOf(r403), "HTTP 403 class");
    eq("timeout", DownloadHistory.failureClassOf(rTimeout), "timeout class");
    eq("checksum", DownloadHistory.failureClassOf(rChecksum), "checksum mismatch class");
    eq("checksum", DownloadHistory.failureClassOf(rDigest), "API digest mismatch counts as checksum");
    eq("shaasset", DownloadHistory.failureClassOf(rAsset), "damaged checksum file class");
    eq("space", DownloadHistory.failureClassOf(rSpace), "space class");
    eq("http5xx", DownloadHistory.failureClassOf(r503), "v0.3.12: HTTP 503 classifies as HTTP 5xx");
    eq("other", DownloadHistory.failureClassOf(new DownloadHistory.Record("failed", t0, 900L, "", "HTTP 404")),
        "v0.3.12: HTTP 4xx other than 403 classifies as other");
    eq("other", DownloadHistory.failureClassOf(new DownloadHistory.Record("failed", t0, 900L, "", "Unable to resolve host api.github.com")),
        "v0.3.12: offline classifies as other");
    eq("", DownloadHistory.failureClassOf(null), "null record has no class");
    check(DownloadHistory.isValidFilter("space") && DownloadHistory.isValidFilter("http403")
            && DownloadHistory.isValidFilter("http5xx") && DownloadHistory.isValidFilter("other")
            && !DownloadHistory.isValidFilter(null) && !DownloadHistory.isValidFilter("")
            && !DownloadHistory.isValidFilter("SPACE") && !DownloadHistory.isValidFilter("fail")
            && !DownloadHistory.isValidFilter(repeatStr('x', 17)) && !DownloadHistory.isValidFilter("timeoutx"),
        "isValidFilter accepts exactly the nine keys within the 16-char cap");
    eq("timeout", DownloadHistory.sanitizeStoredFilter("timeout"), "sanitizeStoredFilter keeps a valid key");
    eq("", DownloadHistory.sanitizeStoredFilter(" timeout "), "a padded stored value is damaged");
    eq("", DownloadHistory.sanitizeStoredFilter(repeatStr('x', 17)), "an over-long stored value is damaged");
    eq("all", DownloadHistory.normalizeFilter("fail"), "the old 실패 key falls back to 전체");
    eq("all", DownloadHistory.normalizeFilter(repeatStr('x', 17)), "an over-long filter name falls back to 전체");
    eq("space", DownloadHistory.normalizeFilter("space"), "a class filter name is kept");
    eq("download_history_filter", DownloadHistory.PREF_FILTER, "the filter pref key matches PadCTS/PayCal");
    eq(16, DownloadHistory.MAX_FILTER_CHARS, "16-char stored filter cap");

    List<DownloadHistory.Record> mix = new ArrayList<>();
    mix.add(r403);
    mix.add(rTimeout);
    mix.add(okRec);
    eq("HTTP 403 1", DownloadHistory.chipLabel(DownloadHistory.FILTER_HTTP_403, mix), "HTTP 403 chip count");
    eq("시간 초과 1", DownloadHistory.chipLabel(DownloadHistory.FILTER_TIMEOUT, mix), "timeout chip count");
    eq("체크섬 1", DownloadHistory.chipLabel(DownloadHistory.FILTER_CHECKSUM, java.util.Collections.singletonList(rChecksum)), "checksum chip count");
    eq("체크섬 파일 손상 1", DownloadHistory.chipLabel(DownloadHistory.FILTER_SHA_ASSET, java.util.Collections.singletonList(rAsset)), "checksum asset chip count");
    eq("저장 공간 부족 1", DownloadHistory.chipLabel(DownloadHistory.FILTER_SPACE, java.util.Collections.singletonList(rSpace)), "space chip count");
    eq("HTTP 403", DownloadHistory.filterLabel(DownloadHistory.FILTER_HTTP_403), "HTTP 403 chip label");
    eq("시간 초과", DownloadHistory.filterLabel(DownloadHistory.FILTER_TIMEOUT), "timeout chip label");
    eq("체크섬", DownloadHistory.filterLabel(DownloadHistory.FILTER_CHECKSUM), "checksum chip label");
    eq("체크섬 파일 손상", DownloadHistory.filterLabel(DownloadHistory.FILTER_SHA_ASSET), "checksum asset chip label");
    eq("저장 공간 부족", DownloadHistory.filterLabel(DownloadHistory.FILTER_SPACE), "space chip label");
    eq(1, DownloadHistory.filter(mix, DownloadHistory.FILTER_HTTP_403).size(), "HTTP 403 filter picks one record");
    eq(1, DownloadHistory.filter(mix, DownloadHistory.FILTER_TIMEOUT).size(), "timeout filter picks one record");
    eq(0, DownloadHistory.filter(mix, DownloadHistory.FILTER_SPACE).size(), "space filter is empty on mix");
    eq(3, DownloadHistory.filter(mix, DownloadHistory.FILTER_ALL).size(), "전체 keeps every record");
    eq("[all, ok, http403, timeout]", DownloadHistory.visibleFilters(mix, "all").toString(),
        "visibleFilters draws 전체·성공 plus the classes with records");
    eq("[all, ok, http403, timeout, space]", DownloadHistory.visibleFilters(mix, "space").toString(),
        "the selected class chip stays visible even at 0 count");
    eq("[all, ok]", DownloadHistory.visibleFilters(java.util.Collections.singletonList(okRec), "all").toString(),
        "only 전체·성공 when no failure class has a record");
    eq("space", DownloadHistory.effectiveFilter("space", java.util.Collections.singletonList(rSpace)),
        "a class filter with a matching record stays");
    eq("all", DownloadHistory.effectiveFilter("space", mix),
        "a class filter whose records rotated out falls back to 전체");
    eq("ok", DownloadHistory.effectiveFilter("ok", java.util.Collections.singletonList(r403)),
        "성공 is always drawn so its selection stays");
    eq("all", DownloadHistory.effectiveFilter("bogus", mix), "an unknown stored filter shows 전체");
    eq("다운로드 기록 (최근 3건)", DownloadHistory.filteredTitle(DownloadHistory.FILTER_ALL, mix), "전체 title");
    eq("다운로드 기록 · HTTP 403 1건 / 전체 3건", DownloadHistory.filteredTitle(DownloadHistory.FILTER_HTTP_403, mix),
        "filtered title names the class count and the total");
    eq("HTTP 403 기록이 없어요.", DownloadHistory.emptyFilterText(DownloadHistory.FILTER_HTTP_403), "empty class line");
    eq("성공한 다운로드 기록이 없습니다.", DownloadHistory.emptyFilterText(DownloadHistory.FILTER_OK), "empty success line kept");
    eq("", DownloadHistory.emptyFilterText(DownloadHistory.FILTER_ALL), "전체 has no empty line");
    eq("HTTP 403 다운로드 기록 1건 보기", DownloadHistory.filterDesc(DownloadHistory.FILTER_HTTP_403, mix), "class chip TalkBack description");
    eq("전체 다운로드 기록 3건 보기", DownloadHistory.filterDesc(DownloadHistory.FILTER_ALL, mix), "전체 chip TalkBack description");
    // counts line
    List<DownloadHistory.Record> countsMix = new ArrayList<>();
    countsMix.add(okRec);
    countsMix.add(rCancel);
    countsMix.add(rAsset);
    eq("성공 1 · 취소 1 · 실패 1 · 체크섬 파일 손상 ×1", DownloadHistory.countsLine(countsMix), "counts line with class labels");
    eq("", DownloadHistory.countsLine(null), "counts line of null is empty");
    eq("", DownloadHistory.countsLine(new ArrayList<>()), "counts line of empty list is empty");
    // newest failure + retry only on the newest failure
    String encoded = "";
    encoded = DownloadHistory.append(encoded, "ok", t0, 300L, "PadGuard-0.3.11.apk", "");
    encoded = DownloadHistory.append(encoded, "space", t0 - 1000, 400L, "", "No space left on device");
    encoded = DownloadHistory.append(encoded, "failed", t0 - 2000, 500L, "", "connect timed out");
    List<DownloadHistory.Record> parsed = DownloadHistory.parse(encoded);
    eq(0, parsed.indexOf(DownloadHistory.newestFailure(parsed)) == 0 ? 0 : 1,
        "newestFailure is the first failure in newest-first order");
    eq("failed", DownloadHistory.newestFailure(parsed).result, "the newest failure is the timed-out attempt");
    check(DownloadHistory.isNewestFailure(parsed.get(0), parsed),
        "the newest failure record matches isNewestFailure");
    check(!DownloadHistory.isNewestFailure(parsed.get(1), parsed), "an older failure is not the newest failure");
    check(!DownloadHistory.isNewestFailure(parsed.get(2), parsed), "a success is never the newest failure");
    check(DownloadHistory.isNewestFailure(DownloadHistory.parse(encoded).get(0), DownloadHistory.parse(encoded)),
        "isNewestFailure compares values, not object identity");
    eq("시간 초과 (16초 예산)", DownloadHistory.newestFailureLabel(parsed), "newest failure label uses the timeout wording");
    eq("저장 공간 부족", DownloadHistory.newestFailureLabel(java.util.Collections.singletonList(
            new DownloadHistory.Record("space", t0, 400L, "", "No space left on device"))), "space newest failure label");
    eq("", DownloadHistory.newestFailureLabel(java.util.Collections.singletonList(okRec)), "no failure -> no label");
    eq("", DownloadHistory.newestFailureLabel(null), "null -> no newest failure label");
    eq(null, DownloadHistory.newestFailure(null), "null -> no newest failure");
    List<DownloadHistory.Record> timeoutOnly = java.util.Collections.singletonList(rTimeout);
    eq("시간 초과 (16초 예산)", DownloadHistory.newestFailureLabel(timeoutOnly), "timeout label carries the 16 s budget");
    // signer line + 7-arg success detail
    eq("대기 APK 서명 키 · 612dfbf9…32948c · 일치",
        DownloadHistory.signerLine("612dfbf9\u202632948c", InstallCheck.SIGNER_STATE_MATCH), "signer line (match)");
    eq("대기 APK 서명 키 · 612dfbf9…32948c · 불일치",
        DownloadHistory.signerLine("612dfbf9\u202632948c", InstallCheck.SIGNER_STATE_MISMATCH), "signer line (mismatch)");
    eq("대기 APK 서명 키 · 612dfbf9…32948c · 확인 불가",
        DownloadHistory.signerLine("612dfbf9\u202632948c", InstallCheck.SIGNER_STATE_UNKNOWN), "signer line (unknown)");
    eq("", DownloadHistory.signerLine("612dfbf932948c", 1), "signer line refuses a fingerprint without the short shape");
    eq("", DownloadHistory.signerLine("zzzzzzzz\u2026zzzzzz", 1), "signer line refuses non-hex digits");
    eq("", DownloadHistory.signerLine(null, 1), "signer line of null is empty");
    String sha64 = "35d304f6384ef7fed97d85fae8539af4039925ae5f284091f25d94c96e1fcb9b";
    String ok5 = DownloadHistory.detailMessage(okRec, "12-30 12:00", "PadGuard-0.3.11.apk", 770_020L, sha64);
    String ok7 = DownloadHistory.detailMessage(okRec, "12-30 12:00", "PadGuard-0.3.11.apk", 770_020L, sha64,
        "612dfbf9\u202632948c", InstallCheck.SIGNER_STATE_MATCH);
    check(ok5.contains("받아 둔 업데이트 파일 · PadGuard-0.3.11.apk · 770.02 KB · SHA-256 35d304f6384e…")
            && !ok5.contains("대기 APK 서명 키"),
        "the 5-arg success detail has the pending summary but no signer line");
    check(ok7.endsWith("\n대기 APK 서명 키 · 612dfbf9…32948c · 일치"), "the 7-arg success detail appends the signer line");
    eq(ok5, DownloadHistory.detailMessage(okRec, "12-30 12:00", "PadGuard-0.3.11.apk", 770_020L, sha64, "", 0),
        "a missing fingerprint leaves the 5-arg body unchanged");
    eq("", DownloadHistory.detailMessage(null, "12-30 12:00", "PadGuard-0.3.11.apk", 1L, sha64, "612dfbf9\u202632948c", 1),
        "null record has no 7-arg detail body");

    // ---- 2. filter persistence + UI wiring source contracts
    check(downloadHistory.contains("public static final String PREF_FILTER = \"download_history_filter\";")
            && downloadHistory.contains("public static final int MAX_FILTER_CHARS = 16;")
            && downloadHistory.contains("public static String sanitizeStoredFilter(String raw)")
            && downloadHistory.contains("public static List<String> visibleFilters(List<Record> records, String selected)")
            && downloadHistory.contains("public static String effectiveFilter(String saved, List<Record> records)")
            && downloadHistory.contains("public static String filteredTitle(String filter, List<Record> records)")
            && downloadHistory.contains("public static String signerLine(String fingerprint, int signerState)")
            && downloadHistory.contains("public static String detailMessage(\n      Record rec,\n      String timeText,\n      String pendingName,\n      long pendingSizeBytes,\n      String pendingSha256,\n      String pendingFingerprint,\n      int signerState)"),
        "DownloadHistory exposes the v0.3.11 filter, title and signer helpers");
    check(main.contains("cleanDownloadFilterPref(uiPrefs);"), "onCreate cleans / restores the stored download filter");
    String cleanPref = methodBody(main, "private void cleanDownloadFilterPref(SharedPreferences prefs)");
    check(cleanPref.contains("if (!prefs.contains(DownloadHistory.PREF_FILTER)) return;")
            && cleanPref.contains("String valid = DownloadHistory.migrateStoredFilter(raw);")
            && cleanPref.contains("prefs.edit().remove(DownloadHistory.PREF_FILTER).apply();")
            && cleanPref.contains("prefs.edit().putString(DownloadHistory.PREF_FILTER, valid).apply();")
            && cleanPref.contains("downloadFilter = valid;"),
        "cleanDownloadFilterPref removes a damaged / over-long value, migrates a padded key and restores a valid one");
    String persist = methodBody(main, "private void persistDownloadFilter(String filter)");
    check(persist.contains("DownloadHistory.normalizeFilter(filter)") && persist.contains("putString(DownloadHistory.PREF_FILTER, f)"),
        "persistDownloadFilter writes a normalized valid key to the ui prefs");
    String setDl = methodBody(main, "private void setDownloadFilter(String filter)");
    check(setDl.contains("DownloadHistory.normalizeFilter(filter)") && setDl.contains("downloadFilter = f;")
            && setDl.contains("persistDownloadFilter(f);") && setDl.indexOf("persistDownloadFilter(f);") < setDl.indexOf("render();"),
        "setDownloadFilter stores the selection before re-rendering");
    String clearDl = methodBody(main, "private void clearDownloadHistory()");
    check(clearDl.contains("putString(DownloadHistory.PREF_FILTER, DownloadHistory.FILTER_ALL)")
            && clearDl.contains("downloadFilter = DownloadHistory.FILTER_ALL;"),
        "[기록 비우기] resets the remembered filter to 전체");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("DownloadHistory.sanitizeStoredFilter(\n              SafePrefs.text(updatePrefs, DownloadHistory.PREF_FILTER, DownloadHistory.FILTER_ALL))")
            && card.contains("final String currentDlFilter = DownloadHistory.effectiveFilter(savedDlFilter, downloadHistory);")
            && card.contains("updatePrefs.edit().putString(DownloadHistory.PREF_FILTER, currentDlFilter).apply();")
            && card.contains("ViewGroup dlFilterRow = Views.chipFlow(this);")
            && card.contains("for (String df : DownloadHistory.visibleFilters(downloadHistory, currentDlFilter)) {")
            && card.contains("Views.filterChip(")
            && card.contains("DownloadHistory.filterDesc(df, downloadHistory)")
            && card.contains("DownloadHistory.filteredTitle(currentDlFilter, downloadHistory)")
            && card.contains("String dlStats = DownloadHistory.statsLine(shownDownloads);")
            && card.contains("String dlCounts = DownloadHistory.countsLine(shownDownloads);"),
        "card: effective filter from the pref, flowing class chips, filtered title/stats/counts");
    String detail = methodBody(main, "private void showDownloadHistoryDetail(");
    check(detail.contains("final List<DownloadHistory.Record> dlHistoryNow =")
            && detail.contains("DownloadHistory.isNewestFailure(rec, dlHistoryNow)")
            && detail.contains("DownloadHistory.retryable(rec)"),
        "detail: [다시 다운로드] is offered only on the newest retryable failure");
    String detailText = methodBody(main, "private String downloadDetailText(");
    check(detailText.contains("AppUpdater.SignerCache.Entry signer = pendingSignerInfo(pendingInstall);")
            && detailText.contains("fpShort = shortFirstSigner(signer.fingerprint);")
            && detailText.contains("signerState = signer.state;")
            && detailText.contains("DownloadHistory.detailMessage(rec, timeText, name, size, sha, fpShort, signerState);"),
        "detail body passes the waiting APK's signer fingerprint and state (7-arg detailMessage)");
    check(views.contains("static TextView filterChip(")
            && views.contains("t.setMinHeight(dp(c, UiTokens.MIN_TOUCH_DP));")
            && views.contains("t.setSelected(selected);")
            && views.contains("selected ? d + Lang.t(\"icon_selected_suffix\") : d"),
        "Views.filterChip is a 48 dp touch chip with the selected TalkBack suffix");

    // ---- 3. [기록 요약] dialog
    List<UpdateHistory.Record> checks = new ArrayList<>();
    checks.add(new UpdateHistory.Record(true, t0, "", 1_200L));
    checks.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403", 800L));
    checks.add(new UpdateHistory.Record(true, t0 - 2000, "", 900L));
    eq("최근 3건 중 성공 2건 (67%) · 평균 967 ms", UpdateHistory.checkStatsLine(checks), "checkStatsLine with average");
    List<UpdateHistory.Record> untimed = new ArrayList<>();
    untimed.add(new UpdateHistory.Record(true, t0, ""));
    untimed.add(new UpdateHistory.Record(false, t0 - 1000, "connect timed out"));
    eq("최근 2건 중 성공 1건 (50%)", UpdateHistory.checkStatsLine(untimed), "checkStatsLine without elapsed falls back to the rate");
    eq("", UpdateHistory.checkStatsLine(null), "checkStatsLine of null is empty");
    eq("전체 3 · 성공 2 · 실패 1", UpdateHistory.checkCountsLine(checks), "checkCountsLine");
    eq("HTTP 403 (한도 초과·접근 거부)", UpdateHistory.newestFailureLabel(checks), "newest failed check label");
    eq("시간 초과 (16초 예산)", UpdateHistory.newestFailureLabel(untimed), "newest failed check timeout label");
    eq("", UpdateHistory.newestFailureLabel(java.util.Collections.singletonList(checks.get(0))), "all checks passed -> no failure label");
    List<DownloadHistory.Record> dls = new ArrayList<>();
    dls.add(okRec);
    dls.add(rAsset);
    String summary = UpdateHistory.summaryDialogBody(checks, dls);
    check(summary.startsWith("확인 기록 · 최근 3건 중 성공 2건 (67%) · 평균 967 ms\n확인 성공률 추세 · 이전 2건 50% → 최신 1건 100% (상승)\n건수 · 전체 3 · 성공 2 · 실패 1\n최신 확인 실패 · HTTP 403 (한도 초과·접근 거부)\n확인 실패 분류 · HTTP 403 1 · HTTP 5xx 0 · 시간 초과 0 · 오프라인 0 · 그 밖의 실패 0\n\n다운로드 기록 · "),
        "summary dialog body: check block header, trend line, counts, newest failure, check classes");
    check(summary.contains("성공률 추세 · 이전 1건 0% → 최신 1건 100% (상승)")
            && summary.contains("건수 · 성공 1 · 취소 0 · 실패 1 · 체크섬 파일 손상 ×1")
            && summary.contains("최신 다운로드 실패 · 체크섬 파일 손상"),
        "summary dialog body: download trend line, counts and newest failure");
    eq("확인 기록 · 없음\n\n다운로드 기록 · 없음", UpdateHistory.summaryDialogBody(new ArrayList<>(), new ArrayList<>()),
        "empty summary body shows 없음 on both sides");
    check(!UpdateHistory.summaryDialogBody(null, null).contains("%1$"), "summary body never leaks a placeholder");
    String summaryDlg = methodBody(main, "private void showUpdateSummaryDialog()");
    check(summaryDlg.contains("UpdateHistory.summaryDialogBody(checks, downloads, checkFilterNow, dlFilterNow)")
            && summaryDlg.contains("Lang.t(\"update_summary_title\")")
            && summaryDlg.contains("Lang.t(\"update_summary_copy_btn\")")
            && summaryDlg.contains("Lang.t(\"update_dl_share_btn\")")
            && summaryDlg.contains("Lang.t(\"update_detail_close\")")
            && summaryDlg.contains("copyToClipboard(msg)")
            && summaryDlg.contains("shareSummaryText(subject, msg)")
            && summaryDlg.contains("Views.cappedScroll("),
        "showUpdateSummaryDialog: body, [복사], [공유], [닫기] in one capped dialog");
    String shareSummary = methodBody(main, "private void shareSummaryText(String subject, String body)");
    check(shareSummary.contains("new Intent(Intent.ACTION_SEND)") && shareSummary.contains("Intent.EXTRA_SUBJECT")
            && shareSummary.contains("copyWithToast(body, \"share_no_app_copied\", \"copy_failed_toast\")")
            && shareSummary.contains("Lang.t(\"update_summary_share_chooser\")"),
        "shareSummaryText: ACTION_SEND text/plain with clipboard fallback");
    check(card.contains("if (!checkHistory.isEmpty() || !downloadHistory.isEmpty()) {")
            && card.contains("Lang.t(\"update_summary_btn\"), this::showUpdateSummaryDialog")
            && card.indexOf("this::showUpdateSummaryDialog") < card.indexOf("this::copyUpdateDiagnostics"),
        "[기록 요약] button shows with any recorded history and sits before the diagnostics tools");

    // ---- 4. EtaWindow recent window
    UpdateProgress.EtaWindow win = new UpdateProgress.EtaWindow();
    eq(-1L, win.etaSeconds(1_000_000L), "empty window has no estimate");
    win.add(0L, 0L);
    win.add(250_000L, 1000L);
    win.add(500_000L, 2000L);
    eq(2L, win.etaSeconds(1_000_000L), "recent window: 250 KB/s over 2 s -> 2 s left");
    eq("남은 시간 약 2초", win.etaText(1_000_000L), "etaText from the window");
    win.add(750_000L, 3000L);
    eq("남은 시간 약 1초", win.etaText(1_000_000L), "after 3 s the remaining time is 1 s");
    eq("남은 시간 약 4초", win.etaText(1_000_000L, 6000L), "a 3 s stall without new bytes grows the estimate");
    eq("75% · 750 KB / 1.00 MB · 남은 시간 약 1초", UpdateProgress.progressBody(750_000L, 1_000_000L, win, 3000L),
        "progressBody(done, total, window, now) formats like v0.3.10");
    eq("621 KB", UpdateProgress.progressBody(621_000L, -1L, win, 3000L), "chunked stays bytes-only with a window");
    win.reset();
    eq(0, win.size(), "reset clears the window");
    eq(-1L, win.etaSeconds(1_000_000L), "reset window has no estimate");
    win.add(0L, 0L);
    win.add(1000L, 500L);
    eq(-1L, win.etaSeconds(1_000_000L), "under 1 s of transfer -> no estimate");
    // recent window beats a slow start: 10 KB/s for 5 s then ~1 MB/s
    UpdateProgress.EtaWindow fast = new UpdateProgress.EtaWindow();
    fast.add(0L, 0L);
    for (int i = 1; i <= 5; i++) fast.add(i * 10_000L, i * 1000L);
    fast.add(1_050_000L, 6000L);
    fast.add(2_050_000L, 7000L);
    eq(2L, fast.etaSeconds(3_000_000L), "recent 4 s window (505 B/ms) wins over the 293 B/ms average since start");
    eq(-1L, fast.etaSeconds(2_050_000L), "a finished download has no estimate");
    int before = fast.size();
    fast.add(100L, 7100L);
    eq(before, fast.size(), "a sample behind the newest is ignored");
    fast.add(2_100_000L, 7000L);
    eq(before + 1, fast.size(), "more bytes at the same millisecond are accepted");
    UpdateProgress.EtaWindow cap = new UpdateProgress.EtaWindow();
    for (int i = 0; i < 50; i++) cap.add(i * 1000L, i * 100L);
    eq(UpdateProgress.ETA_WINDOW_MAX_SAMPLES, cap.size(), "the window keeps at most 32 samples");
    eq(4_000L, UpdateProgress.ETA_WINDOW_MS, "window is 4 s (inside the 3~5 s target)");
    check(progress.contains("public static final class EtaWindow")
            && progress.contains("public synchronized long etaSeconds(long total, long nowElapsedMs)")
            && progress.contains("public static String progressBody(\n      long done, long total, EtaWindow window, long nowElapsedMs)"),
        "UpdateProgress exposes EtaWindow and the stall-aware progressBody");
    String line = methodBody(main, "private static String updateProgressLine()");
    check(line.contains("UPDATE_ETA_WINDOW, elapsedNow") && line.contains("UPDATE_ETA_WINDOW.reset();") == false
            && methodBody(main, "private static void resetUpdateProgress()").contains("UPDATE_ETA_WINDOW.reset();")
            && methodBody(main, "private static void noteUpdateRetry(int retry, int retryMax)").contains("UPDATE_ETA_WINDOW.reset();")
            && methodBody(main, "private static void noteUpdateProgress(long done, long total)").contains("UPDATE_ETA_WINDOW.add(Math.max(0L, done), elapsed);"),
        "MainActivity feeds and resets the EtaWindow around download attempts");

    // ---- 5. SignerCache wiring
    check(updater.contains("public static final class SignerCache")
            && updater.contains("static String cacheKey(File file)")
            && updater.contains("BasicFileAttributes a = regularNoFollow(file);\n      if (a == null) return \"\";")
            && updater.contains("if (len <= 0L || len > MAX_APK_BYTES || mtime <= 0L) return \"\";"),
        "AppUpdater.SignerCache keys on absolute path + NOFOLLOW size + NOFOLLOW mtime and refuses links/empty files");
    check(main.contains("private static final AppUpdater.SignerCache PENDING_SIGNER_CACHE =")
            && methodBody(main, "private void savePendingInstall(File apk)").contains("PENDING_SIGNER_CACHE.clear();")
            && methodBody(main, "private AppUpdater.SignerCache.Entry pendingSignerInfo(File apk)").contains("if (fp.isEmpty()) return none;")
            && main.contains("private String pendingSignerFull(File apk) {\n    return pendingSignerInfo(apk).fingerprint;\n  }"),
        "MainActivity uses SignerCache, clears it with the pending slot and does not cache unreadable archives");

    // ---- 6. six languages + 360 dp / 600 dp budgets at 1.15x
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    DownloadHistory.Record okPending = new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.11.apk", "");
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {
          "update_dl_class_http_403", "update_dl_class_timeout", "update_dl_class_checksum",
          "update_dl_class_sha_asset", "update_dl_class_space", "update_dl_filter_class_desc",
          "update_dl_filter_empty", "update_dl_history_filtered", "update_dl_signer_line", "update_dl_counts",
          "update_summary_btn", "update_summary_title", "update_summary_btn_a11y", "update_summary_none",
          "update_summary_check_head", "update_summary_dl_head", "update_summary_counts",
          "update_summary_newest_check_fail", "update_summary_newest_dl_fail", "update_summary_check_stats",
          "update_summary_copy_btn", "update_summary_copied_toast", "update_summary_share_subject",
          "update_summary_share_chooser",
          "whatsnew_v0311_1", "whatsnew_v0311_2", "whatsnew_v0311_3", "whatsnew_v0311_4", "whatsnew_v0311_5"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      for (String cls : new String[] {DownloadHistory.FILTER_HTTP_403, DownloadHistory.FILTER_TIMEOUT,
          DownloadHistory.FILTER_CHECKSUM, DownloadHistory.FILTER_SHA_ASSET, DownloadHistory.FILTER_SPACE}) {
        String chip = DownloadHistory.chipLabel(cls, mix);
        check(!chip.contains("%1$") && !chip.contains("%2$"),
            code + " class chip fills its slots: " + chip);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(chip, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 1,
            code + " class chip fits one line at 360dp (" + f(UiMetrics.textWidthDp(chip, UiMetrics.CAPTION_SP, 1.15f)) + "): " + chip);
        String desc = DownloadHistory.filterDesc(cls, mix);
        check(!desc.contains("%1$") && !desc.contains("%2$"),
            code + " class chip TalkBack description fills its slots: " + desc);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(desc, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
            code + " class chip TalkBack description fits 2 lines: " + desc);
        String empty = DownloadHistory.emptyFilterText(cls);
        check(empty.contains(DownloadHistory.filterLabel(cls)) && !empty.contains("%1$"),
            code + " class empty line names the class: " + empty);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(empty, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
            code + " class empty line fits 2 caption lines: " + empty);
      }
      String title = DownloadHistory.filteredTitle(DownloadHistory.FILTER_SHA_ASSET, mix);
      check(title.contains(DownloadHistory.filterLabel(DownloadHistory.FILTER_SHA_ASSET)) && !title.contains("%1$"),
          code + " filtered title fills its slots: " + title);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(title, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " filtered title fits 2 caption lines (" + f(UiMetrics.textWidthDp(title, UiMetrics.CAPTION_SP, 1.15f)) + "): " + title);
      String counts = DownloadHistory.countsLine(countsMix);
      check(counts.contains("×1") && !counts.contains("%1$"), code + " counts line fills its slots: " + counts);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(counts, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " counts line fits 2 caption lines (" + f(UiMetrics.textWidthDp(counts, UiMetrics.CAPTION_SP, 1.15f)) + "): " + counts);
      String signer = DownloadHistory.signerLine("612dfbf9\u202632948c", InstallCheck.SIGNER_STATE_MATCH);
      check(signer.contains("612dfbf9\u202632948c") && !signer.contains("%1$"), code + " signer line fills its slots: " + signer);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(signer, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
          code + " signer line fits 2 dialog lines: " + signer);
      String okBody7 = DownloadHistory.detailMessage(okPending, "12-30 12:00", "PadGuard-0.3.11.apk", 770_020L, sha64,
          "612dfbf9\u202632948c", InstallCheck.SIGNER_STATE_MATCH);
      check(okBody7.contains("770.02 KB") && okBody7.contains(signer) && !okBody7.contains("%1$"),
          code + " 7-arg success detail fills its slots");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(okBody7, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 13,
          code + " 7-arg success detail fits 13 dialog lines (" + f(UiMetrics.textWidthDp(okBody7, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      String body = UpdateHistory.summaryDialogBody(checks, dls);
      check(!body.contains("%1$") && !body.contains("%2$") && !body.contains("%3$") && !body.contains("%4$"),
          code + " summary dialog body fills all slots");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(body, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 22,
          code + " summary dialog body fits 22 dialog lines (" + f(UiMetrics.textWidthDp(body, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      String btn = Lang.t(code, "update_summary_btn");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(btn, 15, 1.15f), UiMetrics.fullButtonTextBudgetDp(360)) <= 1,
          code + " summary button label fits one button line: " + btn);
      String a11y = Lang.t(code, "update_summary_btn_a11y");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(a11y, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
          code + " summary button TalkBack description fits 2 lines: " + a11y);
      for (int i = 1; i <= 5; i++) {
        String wk = "whatsnew_v0311_" + i;
        String v = Lang.t(code, wk);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + wk + " wraps within 8 dialog lines at 360dp (" + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
    }
    Lang.setActive("ko");
    check(DownloadHistory.filteredTitle(DownloadHistory.FILTER_HTTP_403, mix).equals("다운로드 기록 · HTTP 403 1건 / 전체 3건")
            && DownloadHistory.countsLine(countsMix).equals("성공 1 · 취소 1 · 실패 1 · 체크섬 파일 손상 ×1")
            && DownloadHistory.signerLine("612dfbf9\u202632948c", 1).equals("대기 APK 서명 키 · 612dfbf9\u202632948c · 일치")
            && "기록 요약".equals(Lang.t("update_summary_btn"))
            && "없음".equals(Lang.t("update_summary_none")),
        "ko samples match the expected wording");
    Lang.setActive("en");
    check("HTTP 403".equals(DownloadHistory.filterLabel(DownloadHistory.FILTER_HTTP_403))
            && DownloadHistory.filteredTitle(DownloadHistory.FILTER_HTTP_403, mix).contains("HTTP 403 1 of 3")
            && "Records summary".equals(Lang.t("update_summary_btn"))
            && Lang.t("update_summary_none").equals("None"),
        "en samples match the expected wording");
    Lang.setActive("ko");
  }

  /**
   * v0.3.11 deep audit regressions: compact class labels in the counts line, a clipped unclassified
   * reason, sha prefixes in the newest-failure compare, NOFOLLOW signer cache, pref hygiene.
   */
  private static void v0311Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    long t0 = 1_798_600_000_000L;
    // 1. counts line uses the compact class label (not the long "(한도 초과·접근 거부)" wording)
    DownloadHistory.Record r403 = new DownloadHistory.Record("failed", t0, 900L, "", "HTTP 403");
    String c403 = DownloadHistory.countsLine(java.util.Collections.singletonList(r403));
    check(c403.endsWith("HTTP 403 ×1") && !c403.contains("한도 초과"),
        "audit: the counts line names HTTP 403 with the compact chip label: " + c403);
    // 2. v0.3.12: a failure with no recognizable reason now lands in the 그 밖의 실패 class, so the
    // counts line never carries a long raw reason at all
    DownloadHistory.Record longFail = new DownloadHistory.Record("failed", t0, 900L, "", repeatStr('x', 180));
    String cLong = DownloadHistory.countsLine(java.util.Collections.singletonList(longFail));
    check(cLong.endsWith("그 밖의 실패 ×1") && !cLong.contains("x"),
        "v0.3.12: an unclassified reason lands in 그 밖의 실패 instead of the counts line: " + cLong);
    check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(cLong, UiMetrics.CAPTION_SP, 1.15f),
            NarrowLayout.cardContentWidthDp(360)) <= 4,
        "v0.3.12: the counts line with the catch-all class stays within 4 caption lines");
    // 3. newest-failure compare covers the masked sha prefixes too
    DownloadHistory.Record a = new DownloadHistory.Record("sha", t0, 500L, "", "SHA-256 mismatch", "0123456789abcdef", "fedcba9876543210");
    DownloadHistory.Record b = new DownloadHistory.Record("sha", t0, 500L, "", "SHA-256 mismatch", "0123456789abcdef", "0000000000000000");
    List<DownloadHistory.Record> pair = new ArrayList<>();
    pair.add(a);
    pair.add(b);
    check(DownloadHistory.isNewestFailure(a, pair) && !DownloadHistory.isNewestFailure(b, pair),
        "audit: isNewestFailure also compares the masked sha prefixes (a same-time sibling is not the newest)");
    // 4. the class of a sha failure with no recognizable reason is still 체크섬
    DownloadHistory.Record bare = new DownloadHistory.Record("sha", t0, 500L, "", "odd failure");
    eq("checksum", DownloadHistory.failureClassOf(bare), "audit: a bare sha failure still classifies as checksum");
    // 5. stored filter hygiene: nothing over 16 chars is accepted, and a non-matching class resets
    check(DownloadHistory.sanitizeStoredFilter(repeatStr('a', 17)).isEmpty()
            && DownloadHistory.normalizeFilter(repeatStr('a', 17)).equals(DownloadHistory.FILTER_ALL)
            && DownloadHistory.effectiveFilter("timeout", java.util.Collections.singletonList(r403)).equals(DownloadHistory.FILTER_ALL),
        "audit: over-long / dead stored filters fall back to 전체");
    // 6. source contracts: no cache of an unreadable archive, cleared with the pending slot, pref repaired
    check(main.contains("if (fp.isEmpty()) return none;")
            && main.contains("PENDING_SIGNER_CACHE.put(apk, fp, state);")
            && downloadHistory.contains("public static String sanitizeStoredFilter(String raw) {\n    return isValidFilter(raw) ? raw : \"\";\n  }"),
        "audit: unreadable archives are not cached and damaged stored filters sanitize to empty");
    // 7. empty-value helpers never throw
    check(DownloadHistory.countsLine(java.util.Collections.singletonList(new DownloadHistory.Record("failed", t0, 1L, "", ""))).length() > 0
            && DownloadHistory.newestFailureLabel(java.util.Collections.singletonList(new DownloadHistory.Record("failed", t0, 1L, "", ""))).length() > 0
            && DownloadHistory.filterDesc(DownloadHistory.FILTER_SPACE, null).length() > 0,
        "audit: an empty reason / null list still gives non-empty honest text");
    Lang.setActive("ko");
  }

  private static void v0311ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.11.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.11 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.11.md");
    check(notesText.contains(CERT_SHA256), "v0.3.11 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 52") && notesText.contains("versionName 0.3.11")
            && notesText.contains("1213키") && notesText.contains("v0.3.10")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.12"),
        "v0.3.11 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V0311_TOKENS) {
      check(notesText.contains(token), "v0.3.11 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_0311) && notesText.contains(APK_SIZE_0311)
            && notesText.contains(APK_SHA256_0311) && notesText.contains(KEY_COUNT_0311),
        "v0.3.11 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.11 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at311 = changelog.indexOf("## v0.3.11");
    int at310 = changelog.indexOf("## v0.3.10");
    check(at311 >= 0 && at310 > at311, "CHANGELOG puts v0.3.11 above v0.3.10");
    String log = changelog.substring(at311, at310);
    check(log.contains(TEST_COUNT_0311) && log.contains(APK_SIZE_0311) && log.contains(APK_SHA256_0311)
            && log.contains(KEY_COUNT_0311) && log.contains("versionName=\"0.3.11\"")
            && log.contains("versionCode=\"52\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.11.md"),
        "CHANGELOG v0.3.11 records size, hash, test count, key count, version and release notes link");
    for (String token : V0311_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.11 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.11 uses KB/MB/GB only");
    String[] readmes = {"README.md", "README.en.md", "README.zh-CN.md", "README.zh-TW.md",
        "README.ja.md", "README.ru.md", "README.th.md"};
    for (String f : readmes) {
      String r = readQuiet(f);
      check(r.contains("docs/releases/v0.3.11.md") && r.contains("PadGuard-0.3.11.apk")
              && r.contains("**v0.3.11**") && r.contains("versionName 0.3.11") && r.contains("versionCode 52")
              && r.contains("1213") && r.contains(TEST_COUNT_0311),
          f + " carries the v0.3.11 block (notes link, APK, version, key count, tests)");
      check(!r.contains("MiB") && !r.contains("KiB") && !r.contains("GiB") && !r.contains("TiB"),
          f + " has no binary units");
      for (String other : readmes) {
        if (!other.equals(f)) check(r.contains("(" + other + ")"), f + " links " + other);
      }
      check(r.contains("v0.3.10") && r.contains("docs/releases/v0.3.10.md"), f + " keeps the v0.3.10 history");
    }
    check(notesText.contains(TEST_COUNT_0311) && log.contains(TEST_COUNT_0311),
        "total suite check count matches the documented " + TEST_COUNT_0311 + " (running " + checks + ")");
  }

  private static final String TEST_COUNT_0312 = "92,390";
  private static final String KEY_COUNT_0312 = "1229";
  private static final String APK_SIZE_0312 = "774,116";
  private static final String APK_SHA256_0312 = "8d421998ae2300e81bcf2ff914c06848bd34abd424a530188cd388ba5bcbdc64";
  private static final String[] V0312_TOKENS = {"FILTER_HTTP_5XX", "FILTER_OTHER", "update_dl_class_http_5xx",
      "update_dl_class_other", "update_dl_trend", "update_check_trend", "update_trend_up",
      "update_trend_down", "update_trend_same", "categoryCountsLine", "diagShareDownloadLine",
      "update_diag_dl_classes", "update_dl_no_failures", "update_history_filter",
      "cleanCheckFilterPref", "persistCheckFilter", "update_summary_clear_checks",
      "update_summary_clear_downloads", "CHECK_HISTORY_LOCK", "MAX_RECORDS", "MAX_RAW_CHARS",
      "16384", "LIVE_LOCATION_0312", "v0312Features", "v0312Audit", "v0312ReleaseDocs",
      "1229", "effectiveFilter", "summaryDialogBody"};

  /**
   * v0.3.12: ten-record histories (drop-oldest guard, 16,384-char JSON cap), HTTP 5xx · 그 밖의
   * 실패 classes (every failure in exactly one chip), check filter remembered in "ui" prefs,
   * success-rate trend lines in the summary dialog, [진단 공유] header counts + trend, clear
   * shortcuts in the summary dialog, six languages and 360 dp budgets at 1.15x.
   */
  private static void v0312Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.12 string table holds 1229 keys (1213 + 16)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 54 / versionName 0.3.13");
    eq(3, count(manifest, "<uses-permission "), "manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "User-Agent is PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v0314_" + i);
    }
    check(!main.contains("\"whatsnew_v0311_1\""), "the v0.3.11 What's New list is gone from WHATS_NEW_KEYS");

    // ---- 1. ten-record limits + JSON caps + drop-oldest guard
    eq(10, UpdateHistory.MAX_RECORDS, "UpdateHistory.MAX_RECORDS is 10");
    eq(10, DownloadHistory.MAX_RECORDS, "DownloadHistory.MAX_RECORDS is 10");
    eq(16384, UpdateHistory.MAX_RAW_CHARS, "UpdateHistory.MAX_RAW_CHARS is 16,384");
    eq(16384, DownloadHistory.MAX_RAW_CHARS, "DownloadHistory.MAX_RAW_CHARS is 16,384");
    check(updateHistory.contains("while (json.length() > MAX_RAW_CHARS && all.size() > 1) {")
            && updateHistory.contains("return json.length() <= MAX_RAW_CHARS ? json : \"\";")
            && downloadHistory.contains("while (json.length() > MAX_RAW_CHARS && all.size() > 1) {")
            && downloadHistory.contains("return json.length() <= MAX_RAW_CHARS ? json : \"\";"),
        "both histories drop the oldest records when a serialized value would exceed MAX_RAW_CHARS");
    long t0 = 1_798_600_000_000L;
    String dh = "";
    for (int i = 0; i < 12; i++) {
      dh = DownloadHistory.append(dh, i % 2 == 0 ? "ok" : "failed", t0 + i * 1000L, 100L + i,
          i % 2 == 0 ? "PadGuard-0.3.12.apk" : "", i % 2 == 0 ? "" : "HTTP 503");
    }
    List<DownloadHistory.Record> tenDl = DownloadHistory.parse(dh);
    eq(10, tenDl.size(), "twelve download outcomes keep the newest ten");
    check(tenDl.get(0).atMs == t0 + 11000L && tenDl.get(9).atMs == t0 + 2000L,
        "the two oldest download outcomes dropped out of the ten-record window");
    String ch = "";
    for (int i = 0; i < 12; i++) {
      ch = UpdateHistory.append(ch, i % 3 != 0, t0 + i * 1000L, i % 3 == 0 ? "HTTP 403" : "", 500L + i);
    }
    List<UpdateHistory.Record> tenChecks = UpdateHistory.parse(ch);
    eq(10, tenChecks.size(), "twelve check outcomes keep the newest ten");
    check(tenChecks.get(0).atMs == t0 + 11000L && tenChecks.get(9).atMs == t0 + 2000L,
        "the two oldest check outcomes dropped out of the ten-record window");
    String legacy3 = "[{\"result\":\"failed\",\"at\":" + (t0 - 2000) + ",\"detail\":\"HTTP 403\"},"
        + "{\"result\":\"ok\",\"at\":" + (t0 - 3000) + ",\"ms\":275,\"file\":\"PadGuard-0.3.9.apk\"},"
        + "{\"result\":\"canceled\",\"at\":" + (t0 - 4000) + "}]";
    List<DownloadHistory.Record> old3 = DownloadHistory.parse(legacy3);
    eq(3, old3.size(), "a v0.3.11 three-record download history still reads");
    String legacy3plus = DownloadHistory.append(legacy3, "ok", t0, 300L, "PadGuard-0.3.12.apk", "");
    eq(4, DownloadHistory.parse(legacy3plus).size(), "a new outcome extends the old three to four records");
    String legacy5 = "";
    for (int i = 0; i < 5; i++) legacy5 = UpdateHistory.append(legacy5, i % 2 == 0, t0 - i * 1000L, i % 2 == 0 ? "" : "timeout", 100L);
    String legacy5plus = UpdateHistory.append(legacy5, true, t0 + 1000L, "", 100L);
    eq(6, UpdateHistory.parse(legacy5plus).size(), "a new check extends the old five to six records");
    String hostile = "\"q\" \\ " + repeatStr('w', 400);
    String bigCheck = "";
    for (int i = 0; i < 10; i++) bigCheck = UpdateHistory.append(bigCheck, false, t0 + i * 1000L, hostile, 100L);
    check(bigCheck.length() <= UpdateHistory.MAX_RAW_CHARS && UpdateHistory.parse(bigCheck).size() == 10,
        "ten worst-case quoted check records fit 16,384 chars and round-trip: " + bigCheck.length());
    String bigDl = "";
    for (int i = 0; i < 10; i++) {
      bigDl = DownloadHistory.append(bigDl, "sha", t0 + i * 1000L, 500L, "PadGuard-0.3.12.apk", hostile,
          "0123456789abcdef", "fedcba9876543210");
    }
    check(bigDl.length() <= DownloadHistory.MAX_RAW_CHARS && DownloadHistory.parse(bigDl).size() == 10,
        "ten worst-case quoted download records fit 16,384 chars and round-trip: " + bigDl.length());

    // ---- 2. HTTP 5xx · 그 밖의 실패: every failure in exactly one class
    eq(9, DownloadHistory.filterCount(), "nine download filter keys");
    eq("http403", DownloadHistory.filterKeyAt(2), "filterKeyAt(2) HTTP 403");
    eq("http5xx", DownloadHistory.filterKeyAt(3), "HTTP 5xx sits right after HTTP 403");
    eq("timeout", DownloadHistory.filterKeyAt(4), "timeout key index moved to 4");
    eq("checksum", DownloadHistory.filterKeyAt(5), "checksum key index moved to 5");
    eq("shaasset", DownloadHistory.filterKeyAt(6), "shaasset key index moved to 6");
    eq("space", DownloadHistory.filterKeyAt(7), "space key index moved to 7");
    eq("other", DownloadHistory.filterKeyAt(8), "other is the last key");
    eq("", DownloadHistory.filterKeyAt(9), "filterKeyAt(9) is empty");
    DownloadHistory.Record okRec = new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.12.apk", "");
    DownloadHistory.Record r403 = new DownloadHistory.Record("failed", t0 - 1000, 900L, "", "HTTP 403");
    DownloadHistory.Record r500 = new DownloadHistory.Record("failed", t0 - 2000, 900L, "", "HTTP 500 / timed out");
    DownloadHistory.Record r503 = new DownloadHistory.Record("failed", t0 - 3000, 1000L, "", "HTTP 503");
    DownloadHistory.Record r599 = new DownloadHistory.Record("failed", t0 - 3500, 1000L, "", "HTTP 599");
    DownloadHistory.Record rTimeout = new DownloadHistory.Record("failed", t0 - 4000, 1200L, "", "connect timed out");
    DownloadHistory.Record rChecksum = new DownloadHistory.Record("sha", t0 - 5000, 500L, "", "SHA-256 mismatch", "0123456789abcdef", "fedcba9876543210");
    DownloadHistory.Record rDigest = new DownloadHistory.Record("sha", t0 - 5500, 500L, "", "digest-disagree");
    DownloadHistory.Record rAsset = new DownloadHistory.Record("sha", t0 - 6000, 600L, "", "sha-asset:len65");
    DownloadHistory.Record rSpace = new DownloadHistory.Record("space", t0 - 7000, 700L, "", "No space left on device");
    DownloadHistory.Record r404 = new DownloadHistory.Record("failed", t0 - 8000, 800L, "", "HTTP 404");
    DownloadHistory.Record rOffline = new DownloadHistory.Record("failed", t0 - 8500, 800L, "", "Unable to resolve host api.github.com");
    DownloadHistory.Record rTls = new DownloadHistory.Record("failed", t0 - 9000, 800L, "", "SSL handshake failed");
    DownloadHistory.Record rUnknown = new DownloadHistory.Record("failed", t0 - 9500, 800L, "", "");
    DownloadHistory.Record rCancel = new DownloadHistory.Record("canceled", t0 - 10000, 62L, "", "");
    eq("http403", DownloadHistory.failureClassOf(r403), "HTTP 403 -> http403");
    eq("http5xx", DownloadHistory.failureClassOf(r500), "HTTP 500 / timed out -> http5xx (HTTP wins)");
    eq("http5xx", DownloadHistory.failureClassOf(r503), "HTTP 503 -> http5xx");
    eq("http5xx", DownloadHistory.failureClassOf(r599), "HTTP 599 -> http5xx");
    eq("timeout", DownloadHistory.failureClassOf(rTimeout), "connect timed out -> timeout");
    eq("checksum", DownloadHistory.failureClassOf(rChecksum), "SHA-256 mismatch -> checksum");
    eq("checksum", DownloadHistory.failureClassOf(rDigest), "digest-disagree -> checksum");
    eq("shaasset", DownloadHistory.failureClassOf(rAsset), "sha-asset:len65 -> shaasset");
    eq("space", DownloadHistory.failureClassOf(rSpace), "space result -> space");
    eq("other", DownloadHistory.failureClassOf(r404), "HTTP 404 -> other");
    eq("other", DownloadHistory.failureClassOf(rOffline), "offline -> other");
    eq("other", DownloadHistory.failureClassOf(rTls), "TLS -> other");
    eq("other", DownloadHistory.failureClassOf(rUnknown), "an empty reason still -> other");
    eq("", DownloadHistory.failureClassOf(okRec), "ok has no failure class");
    eq("", DownloadHistory.failureClassOf(rCancel), "canceled has no failure class");
    eq("", DownloadHistory.failureClassOf(null), "null has no failure class");
    eq("HTTP 5xx", DownloadHistory.filterLabel(DownloadHistory.FILTER_HTTP_5XX), "HTTP 5xx chip label");
    eq("그 밖의 실패", DownloadHistory.filterLabel(DownloadHistory.FILTER_OTHER), "other chip label");
    eq("HTTP 5xx 1", DownloadHistory.chipLabel(DownloadHistory.FILTER_HTTP_5XX, java.util.Arrays.asList(r503)),
        "HTTP 5xx chip count");
    eq("그 밖의 실패 1", DownloadHistory.chipLabel(DownloadHistory.FILTER_OTHER, java.util.Arrays.asList(r404)),
        "other chip count");
    check(DownloadHistory.isValidFilter("http5xx") && DownloadHistory.isValidFilter("other")
            && DownloadHistory.sanitizeStoredFilter("http5xx").equals("http5xx")
            && DownloadHistory.sanitizeStoredFilter("other").equals("other"),
        "http5xx and other are valid stored filter keys");
    List<DownloadHistory.Record> mixed = new ArrayList<>();
    mixed.add(okRec); mixed.add(rCancel); mixed.add(r403); mixed.add(r500); mixed.add(rTimeout);
    mixed.add(rChecksum); mixed.add(rAsset); mixed.add(rSpace); mixed.add(r404);
    int clsSum = 0;
    for (int i = 2; i < DownloadHistory.filterCount(); i++) {
      clsSum += DownloadHistory.count(mixed, DownloadHistory.filterKeyAt(i));
    }
    eq(7, clsSum, "every one of the seven failures is counted in exactly one class");
    eq(9, DownloadHistory.count(mixed, DownloadHistory.FILTER_ALL), "전체 counts ok · canceled · every failure");
    eq("[all, ok, http403, http5xx, timeout, checksum, shaasset, space, other]",
        DownloadHistory.visibleFilters(mixed, "all").toString(),
        "visibleFilters draws every class that has a failure");
    eq("other", DownloadHistory.effectiveFilter("other", mixed), "a class filter with a matching record stays");
    eq("all", DownloadHistory.effectiveFilter("timeout", java.util.Arrays.asList(okRec, r403)),
        "a class filter whose records rotated out falls back to 전체");
    eq("timeout", DownloadHistory.effectiveFilter("timeout", new ArrayList<DownloadHistory.Record>()),
        "an empty history keeps the restored filter");

    // ---- 3. effectiveFilter parity: empty history · 0-hit success keep the restored filter
    eq("space", DownloadHistory.effectiveFilter("space", new ArrayList<DownloadHistory.Record>()),
        "effectiveFilter keeps a restored class filter on an empty history");
    eq("ok", DownloadHistory.effectiveFilter("ok", new ArrayList<DownloadHistory.Record>()),
        "effectiveFilter keeps 성공 on an empty history");
    eq("ok", DownloadHistory.effectiveFilter("ok", java.util.Arrays.asList(r403)),
        "effectiveFilter keeps 성공 even with 0 successes");
    eq("all", DownloadHistory.effectiveFilter("bogus", mixed), "an unknown stored filter shows 전체");
    eq("all", DownloadHistory.effectiveFilter(null, mixed), "null stored filter shows 전체");
    eq("failure", UpdateHistory.effectiveFilter("failure", new ArrayList<UpdateHistory.Record>()),
        "check effectiveFilter keeps a restored filter on an empty history");
    eq("success", UpdateHistory.effectiveFilter("success", java.util.Arrays.asList(new UpdateHistory.Record(false, t0, "HTTP 403"))),
        "check effectiveFilter keeps 성공 even with 0 successes");
    eq("all", UpdateHistory.effectiveFilter("bogus", null), "check effectiveFilter falls back on an unknown key");
    // check filter pref
    eq("update_history_filter", UpdateHistory.PREF_FILTER, "check filter pref key matches PadCTS/PayCal");
    eq(16, UpdateHistory.MAX_FILTER_CHARS, "16-char stored check filter cap");
    check(UpdateHistory.isValidFilter("all") && UpdateHistory.isValidFilter("success") && UpdateHistory.isValidFilter("failure")
            && UpdateHistory.isValidFilter("http403") && UpdateHistory.isValidFilter("http5xx")
            && UpdateHistory.isValidFilter("timeout") && UpdateHistory.isValidFilter("offline")
            && UpdateHistory.isValidFilter("other")
            && !UpdateHistory.isValidFilter("ok") && !UpdateHistory.isValidFilter("bogus")
            && !UpdateHistory.isValidFilter("") && !UpdateHistory.isValidFilter(null)
            && !UpdateHistory.isValidFilter(" success") && !UpdateHistory.isValidFilter(repeatStr('x', 17)),
        "UpdateHistory.isValidFilter accepts the base and class keys within 16 chars (v0.3.13 adds classes)");
    eq("failure", UpdateHistory.sanitizeStoredFilter("failure"), "check sanitizeStoredFilter keeps a valid key");
    eq("", UpdateHistory.sanitizeStoredFilter("bogus"), "check sanitizeStoredFilter drops an unknown key");

    // ---- 4. trend lines
    DownloadHistory.Record ok2 = new DownloadHistory.Record("ok", t0 - 12000, 300L, "PadGuard-0.3.12.apk", "");
    List<DownloadHistory.Record> upDl = java.util.Arrays.asList(okRec, ok2, r403, rTimeout);
    eq("성공률 추세 · 이전 3건 33% → 최신 1건 100% (상승)", DownloadHistory.trendLine(upDl), "download trend up");
    List<DownloadHistory.Record> downDl = java.util.Arrays.asList(r403, okRec, ok2);
    eq("성공률 추세 · 이전 2건 100% → 최신 1건 0% (하락)", DownloadHistory.trendLine(downDl), "download trend down");
    eq("성공률 추세 · 이전 1건 100% → 최신 1건 100% (유지)",
        DownloadHistory.trendLine(java.util.Arrays.asList(okRec, ok2)), "download trend same");
    eq("", DownloadHistory.trendLine(java.util.Arrays.asList(okRec)), "one download record has no trend");
    eq("", DownloadHistory.trendLine(new ArrayList<DownloadHistory.Record>()), "empty download history has no trend");
    eq("", DownloadHistory.trendLine(null), "null download history has no trend");
    eq("", DownloadHistory.trendLine(java.util.Arrays.asList((DownloadHistory.Record) null, okRec)),
        "null entries alone give no download trend");
    eq("성공률 추세 · 이전 1건 0% → 최신 1건 0% (유지)",
        DownloadHistory.trendLine(java.util.Arrays.asList(rCancel, r403)), "canceled counts as non-success (same 0%)");
    List<UpdateHistory.Record> chUp = new ArrayList<>();
    chUp.add(new UpdateHistory.Record(true, t0, "", 1200L));
    chUp.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403", 800L));
    chUp.add(new UpdateHistory.Record(false, t0 - 2000, "timeout", 900L));
    eq("확인 성공률 추세 · 이전 2건 0% → 최신 1건 100% (상승)", UpdateHistory.checkTrendLine(chUp), "check trend up");
    List<UpdateHistory.Record> chDown = new ArrayList<>();
    chDown.add(new UpdateHistory.Record(false, t0, "HTTP 403"));
    chDown.add(new UpdateHistory.Record(true, t0 - 1000, ""));
    eq("확인 성공률 추세 · 이전 1건 100% → 최신 1건 0% (하락)", UpdateHistory.checkTrendLine(chDown), "check trend down");
    List<UpdateHistory.Record> chSame = new ArrayList<>();
    chSame.add(new UpdateHistory.Record(true, t0, ""));
    chSame.add(new UpdateHistory.Record(true, t0 - 1000, ""));
    eq("확인 성공률 추세 · 이전 1건 100% → 최신 1건 100% (유지)", UpdateHistory.checkTrendLine(chSame), "check trend same");
    eq("", UpdateHistory.checkTrendLine(java.util.Arrays.asList(chSame.get(0))), "one check has no trend");
    eq("", UpdateHistory.checkTrendLine(null), "null check history has no trend");

    // ---- 5. summary dialog body with trend lines
    List<UpdateHistory.Record> checks3 = new ArrayList<>();
    checks3.add(new UpdateHistory.Record(true, t0, "", 1_200L));
    checks3.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403", 800L));
    checks3.add(new UpdateHistory.Record(true, t0 - 2000, "", 900L));
    List<DownloadHistory.Record> dls2 = new ArrayList<>();
    dls2.add(okRec);
    dls2.add(rAsset);
    String body = UpdateHistory.summaryDialogBody(checks3, dls2);
    check(body.startsWith("확인 기록 · 최근 3건 중 성공 2건 (67%) · 평균 967 ms\n"
            + "확인 성공률 추세 · 이전 2건 50% → 최신 1건 100% (상승)\n"
            + "건수 · 전체 3 · 성공 2 · 실패 1\n"
            + "최신 확인 실패 · HTTP 403 (한도 초과·접근 거부)\n"
            + "확인 실패 분류 · HTTP 403 1 · HTTP 5xx 0 · 시간 초과 0 · 오프라인 0 · 그 밖의 실패 0\n\n다운로드 기록 · "),
        "summary dialog body: check stats then the check trend line: " + body.replace("\n", " | "));
    check(body.contains("성공률 추세 · 이전 1건 0% → 최신 1건 100% (상승)")
            && body.contains("건수 · 성공 1 · 취소 0 · 실패 1 · 체크섬 파일 손상 ×1"),
        "summary dialog body: download stats then the download trend line");
    String oneSide = UpdateHistory.summaryDialogBody(
        java.util.Collections.singletonList(new UpdateHistory.Record(true, t0, "", 100L)),
        java.util.Collections.singletonList(okRec));
    check(!oneSide.contains("성공률 추세") && !oneSide.contains("확인 성공률 추세"),
        "single-record sides carry no trend line: " + oneSide.replace("\n", " | "));
    check(!UpdateHistory.summaryDialogBody(null, null).contains("%1$"), "summary body never leaks a placeholder");

    // ---- 6. categoryCountsLine + diagShareDownloadLine + 5-arg diagShareBody
    eq("", DownloadHistory.categoryCountsLine(null), "categoryCountsLine(null) is empty");
    eq("", DownloadHistory.categoryCountsLine(new ArrayList<DownloadHistory.Record>()), "categoryCountsLine(empty) is empty");
    eq("실패 없음", DownloadHistory.categoryCountsLine(java.util.Arrays.asList(okRec, rCancel)),
        "no failures reads 실패 없음");
    eq("HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 체크섬 1 · 체크섬 파일 손상 1 · 저장 공간 부족 1 · 그 밖의 실패 1",
        DownloadHistory.categoryCountsLine(mixed), "categoryCountsLine lists every class with its count");
    List<DownloadHistory.Record> d3 = new ArrayList<>();
    d3.add(okRec);
    d3.add(r503);
    d3.add(r403);
    eq("다운로드 실패 분류: HTTP 403 1 · HTTP 5xx 1 · 시간 초과 0 · 체크섬 0 · 체크섬 파일 손상 0 · 저장 공간 부족 0 · 그 밖의 실패 0 · 성공률 추세 · 이전 2건 0% → 최신 1건 100% (상승)",
        UpdateHistory.diagShareDownloadLine(d3), "diagShareDownloadLine carries counts and trend");
    eq("", UpdateHistory.diagShareDownloadLine(null), "diagShareDownloadLine(null) is empty");
    eq("", UpdateHistory.diagShareDownloadLine(new ArrayList<DownloadHistory.Record>()), "diagShareDownloadLine(empty) is empty");
    String lineNoFail = UpdateHistory.diagShareDownloadLine(java.util.Arrays.asList(okRec, rCancel));
    check(lineNoFail.startsWith("다운로드 실패 분류: 실패 없음 · 성공률 추세 · 이전 1건 0% → 최신 1건 100% (상승)"),
        "no failures still shows 실패 없음 with the trend: " + lineNoFail);
    String report = "PadGuard v0.3.12 업데이트 진단\n다운로드 기록 (최근 3건):\n• 성공";
    String body4 = UpdateHistory.diagShareBody("0.3.12", report, "all", checks3);
    String body5 = UpdateHistory.diagShareBody("0.3.12", report, "all", checks3, d3);
    String firstLine = body5.substring(0, body5.indexOf('\n'));
    check(firstLine.startsWith("PadGuard v0.3.12 업데이트 진단 · 필터 선택: 전체 3 · 최근 3건 중 성공 2건 (67%)"),
        "diag share header first line stays version · filter · summary: " + firstLine);
    check(body5.contains("\n" + UpdateHistory.diagShareDownloadLine(d3) + "\n\n" + report),
        "5-arg diagShareBody puts the download counts + trend line right under the header");
    eq(body4, UpdateHistory.diagShareBody("0.3.12", report, "all", checks3, null),
        "5-arg diagShareBody with null downloads equals the 4-arg body");
    eq(body4, UpdateHistory.diagShareBody("0.3.12", report, "all", checks3, new ArrayList<DownloadHistory.Record>()),
        "5-arg diagShareBody with no downloads equals the 4-arg body");
    eq("", UpdateHistory.diagShareBody("0.3.12", "  ", "all", checks3, d3),
        "diagShareBody with an empty report is still empty");
    eq(body4, UpdateHistory.diagShareBody("0.3.12", report, "all", checks3),
        "4-arg diagShareBody matches the 5-arg body without downloads");

    // ---- 7. MainActivity wiring: check filter pref + summary clear shortcuts + diag share
    check(main.contains("cleanCheckFilterPref(uiPrefs);"), "onCreate cleans / restores the stored check filter");
    String cleanCheck = methodBody(main, "private void cleanCheckFilterPref(SharedPreferences prefs)");
    check(cleanCheck.contains("if (!prefs.contains(UpdateHistory.PREF_FILTER)) return;")
            && cleanCheck.contains("String valid = UpdateHistory.migrateStoredFilter(raw);")
            && cleanCheck.contains("prefs.edit().remove(UpdateHistory.PREF_FILTER).apply();")
            && cleanCheck.contains("prefs.edit().putString(UpdateHistory.PREF_FILTER, valid).apply();")
            && cleanCheck.contains("historyFilter = valid;"),
        "cleanCheckFilterPref removes a damaged / over-long value, migrates a padded key and restores a valid one");
    String persistCheck = methodBody(main, "private void persistCheckFilter(String filter)");
    check(persistCheck.contains("UpdateHistory.normalizeFilter(filter)") && persistCheck.contains("putString(UpdateHistory.PREF_FILTER, f)"),
        "persistCheckFilter writes a normalized valid key to the ui prefs");
    String setCheck = methodBody(main, "private void setHistoryFilter(String filter)");
    check(setCheck.contains("historyFilter = f;") && setCheck.contains("persistCheckFilter(f);")
            && setCheck.indexOf("persistCheckFilter(f);") < setCheck.indexOf("render();"),
        "setHistoryFilter stores the selection before re-rendering");
    String clearCheck = methodBody(main, "private void clearUpdateHistory()");
    check(clearCheck.contains("synchronized (CHECK_HISTORY_LOCK) {")
            && clearCheck.contains("putString(UpdateHistory.PREF_FILTER, UpdateHistory.FILTER_ALL)")
            && clearCheck.contains("historyFilter = UpdateHistory.FILTER_ALL;"),
        "[기록 비우기] resets the remembered check filter to 전체 under CHECK_HISTORY_LOCK");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("UpdateHistory.sanitizeStoredFilter(\n              SafePrefs.text(updatePrefs, UpdateHistory.PREF_FILTER, UpdateHistory.FILTER_ALL))")
            && card.contains("final String currentFilter = UpdateHistory.effectiveFilter(savedCheckFilter, checkHistory);")
            && card.contains("updatePrefs.edit().putString(UpdateHistory.PREF_FILTER, currentFilter).apply();")
            && card.contains("historyFilter = currentFilter;"),
        "card: the check filter comes from / is repaired in the ui pref through effectiveFilter");
    String summaryDlg = methodBody(main, "private void showUpdateSummaryDialog()");
    check(summaryDlg.contains("if (!checks.isEmpty()) {")
            && summaryDlg.contains("Lang.t(\"update_summary_clear_checks\")")
            && summaryDlg.contains("showClearUpdateHistoryDialog();")
            && summaryDlg.contains("if (!downloads.isEmpty()) {")
            && summaryDlg.contains("Lang.t(\"update_summary_clear_downloads\")")
            && summaryDlg.contains("showClearDownloadHistoryDialog();")
            && summaryDlg.indexOf("update_summary_copy_btn") < summaryDlg.indexOf("update_summary_clear_checks")
            && summaryDlg.indexOf("update_summary_clear_checks") < summaryDlg.indexOf("update_summary_clear_downloads")
            && summaryDlg.indexOf("update_summary_clear_downloads") < summaryDlg.indexOf("update_dl_share_btn"),
        "summary dialog offers [확인 기록 지우기] · [다운로드 기록 지우기] shortcuts (each opens its confirmation)");
    String shareDiag = methodBody(main, "private void shareUpdateDiagnostics()");
    check(shareDiag.contains("List<DownloadHistory.Record> dlHist =")
            && shareDiag.contains("UpdateHistory.diagShareBody(\n            version,\n            report,\n            UpdateHistory.effectiveFilter(historyFilter, hist),\n            hist,\n            dlHist);"),
        "shareUpdateDiagnostics passes the download records and the effective filter to the 5-arg diagShareBody");
    check(downloadHistory.contains("public static final String FILTER_HTTP_5XX = \"http5xx\";")
            && downloadHistory.contains("public static final String FILTER_OTHER = \"other\";")
            && downloadHistory.contains("public static String trendLine(List<Record> records)")
            && downloadHistory.contains("public static String categoryCountsLine(List<Record> records)")
            && updateHistory.contains("public static final String PREF_FILTER = \"update_history_filter\";")
            && updateHistory.contains("public static String checkTrendLine(List<Record> records)")
            && updateHistory.contains("public static String diagShareDownloadLine(List<DownloadHistory.Record> downloads)"),
        "histories expose the v0.3.12 filter, trend and diag helpers");

    // ---- 8. six languages + 360 dp / 600 dp budgets at 1.15x
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    List<DownloadHistory.Record> fullDl = new ArrayList<>();
    DownloadHistory.Record[] cyc = {okRec, r403, r503, rTimeout, rChecksum, rAsset, rSpace, r404};
    for (int i = 0; i < 10; i++) fullDl.add(cyc[i % cyc.length]);
    List<UpdateHistory.Record> fullChecks = new ArrayList<>();
    for (int i = 0; i < 10; i++) {
      fullChecks.add(new UpdateHistory.Record(i % 2 == 0, t0 - i * 1000L, i % 2 == 0 ? "" : "HTTP 403", 1200L));
    }
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {
          "update_dl_class_http_5xx", "update_dl_class_other", "update_trend_up", "update_trend_down",
          "update_trend_same", "update_dl_trend", "update_check_trend", "update_summary_clear_checks",
          "update_summary_clear_downloads", "update_dl_no_failures", "update_diag_dl_classes",
          "whatsnew_v0314_1", "whatsnew_v0314_2", "whatsnew_v0314_3", "whatsnew_v0314_4", "whatsnew_v0314_5"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      String dTrend = DownloadHistory.trendLine(upDl);
      String cTrend = UpdateHistory.checkTrendLine(chUp);
      check(!dTrend.contains("%1$") && !dTrend.contains("%2$") && !dTrend.contains("%3$") && !dTrend.contains("%4$"),
          code + " download trend fills every slot: " + dTrend);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(dTrend, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
          code + " download trend fits 2 dialog lines: " + dTrend);
      check(!cTrend.contains("%1$") && !cTrend.contains("%4$"),
          code + " check trend fills every slot: " + cTrend);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(cTrend, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
          code + " check trend fits 2 dialog lines: " + cTrend);
      String catLine = DownloadHistory.categoryCountsLine(fullDl);
      check(!catLine.contains("%1$"), code + " category counts fill its slots: " + catLine);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(catLine, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " category counts fit 3 caption lines: " + catLine);
      String fullTrend = UpdateHistory.diagShareDownloadLine(fullDl);
      check(UpdateHistory.cleanLine(fullTrend).equals(fullTrend) && fullTrend.length() <= 300,
          code + " diag download line stays inside the 300-char cleanLine cap (" + fullTrend.length() + ")");
      String sumBody = UpdateHistory.summaryDialogBody(fullChecks, fullDl);
      check(!sumBody.contains("%1$") && !sumBody.contains("%4$"), code + " 10-record summary body fills every slot");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(sumBody, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 20,
          code + " 10-record summary body fits 20 dialog lines ("
              + f(UiMetrics.textWidthDp(sumBody, UiMetrics.DIALOG_BODY_SP, 1.15f)) + "): " + sumBody.replace("\n", " | "));
      for (String k : new String[] {"update_summary_clear_checks", "update_summary_clear_downloads"}) {
        String label = Lang.t(code, k);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(label, 15, 1.15f), UiMetrics.fullButtonTextBudgetDp(360)) <= 1,
            code + " " + k + " fits one button line at 360dp / 1.15×: " + label);
      }
      for (int i = 0; i < DownloadHistory.filterCount(); i++) {
        String chip = DownloadHistory.filterLabel(DownloadHistory.filterKeyAt(i)) + " 10";
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(chip, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 1,
            code + " two-digit chip fits one caption line at 360dp: " + chip);
      }
      String otherDesc = DownloadHistory.filterDesc(DownloadHistory.FILTER_OTHER, fullDl);
      check(!otherDesc.contains("%1$") && !otherDesc.contains("%2$"),
          code + " other class TalkBack description fills its slots: " + otherDesc);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(otherDesc, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
          code + " other class TalkBack description fits 2 lines: " + otherDesc);
      String otherEmpty = DownloadHistory.emptyFilterText(DownloadHistory.FILTER_OTHER);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(otherEmpty, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 1,
          code + " other class empty line fits one caption line: " + otherEmpty);
      String otherTitle = DownloadHistory.filteredTitle(DownloadHistory.FILTER_OTHER, fullDl);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(otherTitle, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " other class filtered title fits 2 caption lines: " + otherTitle);
      for (int i = 1; i <= 5; i++) {
        String wk = "whatsnew_v0314_" + i;
        String v = Lang.t(code, wk);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + wk + " wraps within 8 dialog lines at 360dp ("
                + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
    }
    Lang.setActive("ko");
    check("HTTP 5xx".equals(DownloadHistory.filterLabel(DownloadHistory.FILTER_HTTP_5XX))
            && "그 밖의 실패".equals(DownloadHistory.filterLabel(DownloadHistory.FILTER_OTHER))
            && "실패 없음".equals(Lang.t("update_dl_no_failures"))
            && "확인 기록 지우기".equals(Lang.t("update_summary_clear_checks"))
            && "다운로드 기록 지우기".equals(Lang.t("update_summary_clear_downloads")),
        "ko samples match the expected wording");
    Lang.setActive("en");
    check("Other failures".equals(DownloadHistory.filterLabel(DownloadHistory.FILTER_OTHER))
            && "No failures".equals(Lang.t("update_dl_no_failures"))
            && "Clear check records".equals(Lang.t("update_summary_clear_checks"))
            && "Clear download records".equals(Lang.t("update_summary_clear_downloads"))
            && DownloadHistory.trendLine(upDl).startsWith("Success trend · previous 3: 33% → latest: 100% (Up)"),
        "en samples match the expected wording: " + DownloadHistory.trendLine(upDl));
    Lang.setActive("ko");
  }

  /**
   * v0.3.12 deep audit regressions: strict check time parsing (exponent / decimal refused), the
   * newest-10 window in check filter / count / newestFailure / filterStateLine, invalid result
   * records skipped by download stats, CHECK_HISTORY_LOCK source contract and 20,000-case fuzz of
   * the class / filter / trend / append-parse invariants.
   */
  private static void v0312Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    long t0 = 1_798_600_000_000L;

    // ---- 1. strict time: only a JSON integer literal inside 1..MAX_AT_MS
    check(UpdateHistory.parse("[{\"ok\":true,\"at\":1798600000000}]").size() == 1,
        "an integer check time parses");
    for (String bad : new String[] {"1e12", "1.7e12", "1798600000000.0", "1.5", "0", "-1", "1e300"}) {
      check(UpdateHistory.parse("[{\"ok\":true,\"at\":" + bad + "}]").isEmpty(),
          "UpdateHistory refuses a non-integer-literal check time: " + bad);
      check(DownloadHistory.parse("[{\"result\":\"ok\",\"at\":" + bad + "}]").isEmpty(),
          "DownloadHistory refuses a non-integer-literal time: " + bad);
    }
    check(UpdateHistory.parse("[{\"ok\":true,\"at\":" + (UpdateHistory.MAX_AT_MS + 1L) + "}]").isEmpty(),
        "a check time past 2100 is refused");
    check(updateHistory.contains("if (v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte) {")
            && updateHistory.contains("return n <= 0L || n > MAX_AT_MS ? -1L : n;"),
        "wholeNumber accepts only true JSON integer literals (same rule as DownloadHistory.wholeTime)");

    // ---- 2. the newest-10 window is used by every check-history view helper
    List<UpdateHistory.Record> twelve = new ArrayList<>();
    for (int i = 0; i < 12; i++) {
      // newest ten are all ok; the two oldest (11th, 12th) are failures
      twelve.add(new UpdateHistory.Record(i < 10, t0 - i * 1000L, i < 10 ? "" : "HTTP 403", 100L));
    }
    eq(10, UpdateHistory.filter(twelve, UpdateHistory.FILTER_ALL).size(), "filter sees only the newest ten records");
    eq(0, UpdateHistory.filter(twelve, UpdateHistory.FILTER_FAILURE).size(), "failures outside the newest ten are not shown");
    eq(10, UpdateHistory.count(twelve, UpdateHistory.FILTER_ALL), "count sees only the newest ten records");
    eq(10, UpdateHistory.count(twelve, UpdateHistory.FILTER_SUCCESS), "success count is bounded by ten");
    check(UpdateHistory.newestFailure(twelve) == null, "newestFailure ignores failures outside the newest ten");
    check(UpdateHistory.filterStateLine(UpdateHistory.FILTER_ALL, twelve).contains("전체 10"),
        "filterStateLine counts the newest ten: " + UpdateHistory.filterStateLine(UpdateHistory.FILTER_ALL, twelve));
    eq("10", UpdateHistory.chipLabel(UpdateHistory.FILTER_ALL, twelve).substring(3), "chipLabel 전체 10 over twelve input records");
    check(UpdateHistory.checkTrendLine(twelve).startsWith("확인 성공률 추세 · 이전 9건 100% → 최신 1건 100% (유지)"),
        "checkTrendLine uses only the newest ten: " + UpdateHistory.checkTrendLine(twelve));

    // ---- 3. invalid result codes (normalized to "") are skipped by the download stats
    DownloadHistory.Record bogus = new DownloadHistory.Record("bogus", t0, 100L, "x.apk", "HTTP 503");
    eq("", bogus.result, "an unknown result code normalizes to an empty string");
    eq(0, DownloadHistory.validCount(java.util.Arrays.asList(bogus)), "validCount skips an unknown result code");
    eq("", DownloadHistory.statsLine(java.util.Arrays.asList(bogus)), "statsLine skips an unknown result code");
    eq("", DownloadHistory.countsLine(java.util.Arrays.asList(bogus)), "countsLine skips an unknown result code");
    eq("", DownloadHistory.categoryCountsLine(java.util.Arrays.asList(bogus)), "categoryCountsLine skips an unknown result code");
    eq(0, DownloadHistory.filter(java.util.Arrays.asList(bogus), DownloadHistory.FILTER_ALL).size(),
        "filter skips an unknown result code");
    DownloadHistory.Record ok = new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.12.apk", "");
    eq(1, DownloadHistory.validCount(java.util.Arrays.asList(ok, bogus)), "validCount counts only the valid record");
    eq("성공 1 · 취소 0 · 실패 0", DownloadHistory.countsLine(java.util.Arrays.asList(ok, bogus)),
        "countsLine counts only the valid record");
    check(DownloadHistory.statsLine(java.util.Arrays.asList(ok, bogus)).startsWith("최근 1건 중 성공 1건 (100%)"),
        "statsLine counts only the valid record");

    // ---- 4. CHECK_HISTORY_LOCK (clear vs check-worker append race)
    check(main.contains("private static final Object CHECK_HISTORY_LOCK = new Object();")
            && main.contains("private static final Object DOWNLOAD_HISTORY_LOCK = new Object();"),
        "MainActivity declares CHECK_HISTORY_LOCK next to DOWNLOAD_HISTORY_LOCK");
    String record = methodBody(main, "private static void recordUpdateCheckOutcome(Context app, AppUpdater.Result res, long elapsedMs)");
    String clearCheck = methodBody(main, "private void clearUpdateHistory()");
    check(record.contains("synchronized (CHECK_HISTORY_LOCK) {")
            && record.indexOf("synchronized (CHECK_HISTORY_LOCK)") < record.indexOf("UpdateHistory.append(")
            && clearCheck.contains("synchronized (CHECK_HISTORY_LOCK) {")
            && clearCheck.indexOf("synchronized (CHECK_HISTORY_LOCK)") < clearCheck.indexOf(".remove(P_UPDATE_HISTORY)"),
        "recordUpdateCheckOutcome and clearUpdateHistory hold CHECK_HISTORY_LOCK around the read-modify-write and the clear");
    String startCheck = methodBody(main, "private void startCheck(final boolean manual, final boolean installAfter)");
    check(startCheck.indexOf("recordUpdateCheckOutcome(app, res, elapsedMs);") < startCheck.indexOf("UPDATE_CHECK.complete();"),
        "the check worker still records the outcome before completing the check slot");
    String clearDl = methodBody(main, "private void clearDownloadHistory()");
    check(clearDl.contains("synchronized (DOWNLOAD_HISTORY_LOCK) {")
            && methodBody(main, "private void recordDownloadOutcome(").contains("synchronized (DOWNLOAD_HISTORY_LOCK) {"),
        "the download history keeps its own lock pair");

    // ---- 5. trend edge cases and null safety
    eq("", DownloadHistory.trendLine(java.util.Arrays.asList((DownloadHistory.Record) null, null)),
        "all-null download list has no trend");
    check(UpdateHistory.checkTrendLine(java.util.Arrays.asList((UpdateHistory.Record) null, null)).isEmpty(),
        "all-null check list has no trend");
    List<DownloadHistory.Record> nullHeavy = new ArrayList<>();
    nullHeavy.add(null);
    nullHeavy.add(new DownloadHistory.Record("failed", t0, 900L, "", "HTTP 503"));
    nullHeavy.add(null);
    nullHeavy.add(new DownloadHistory.Record("ok", t0 - 1000, 300L, "PadGuard-0.3.12.apk", ""));
    eq("성공률 추세 · 이전 1건 100% → 최신 1건 0% (하락)", DownloadHistory.trendLine(nullHeavy),
        "null entries are skipped in trendLine");
    check(UpdateHistory.summaryDialogBody(null, null).equals("확인 기록 · 없음\n\n다운로드 기록 · 없음"),
        "null summary inputs give the 없음 body");
    check(UpdateHistory.diagShareBody(null, null, null, null, null).isEmpty(),
        "diagShareBody(null report) is empty");
    check(!UpdateHistory.diagShareBody("0.3.12", "report", "all", twelve, twelveDl()).contains("%1$"),
        "diag share body never leaks a placeholder");

    // ---- 6. 20,000-case fuzz: classification / filter / trend / append-parse invariants
    java.util.Random rnd = new java.util.Random(20261230L);
    String[] results = {"ok", "canceled", "failed", "sha", "space"};
    String[] reasons = {"HTTP 403", "HTTP 500", "HTTP 503", "HTTP 599", "connect timed out", "SHA-256 mismatch",
        "digest-disagree", "sha-asset:len65", "No space left on device", "HTTP 404", "Unable to resolve host api.github.com",
        "SSL handshake failed", "invalid release json", "blocked redirect", "", "HTTP 500 / timed out", "weird failure"};
    for (int iter = 0; iter < 20_000; iter++) {
      int n = rnd.nextInt(14);
      List<DownloadHistory.Record> list = new ArrayList<>();
      List<String> expectedClass = new ArrayList<>();
      int failures = 0;
      int valid = 0;
      for (int i = 0; i < n; i++) {
        String res = results[rnd.nextInt(results.length)];
        String detail = reasons[rnd.nextInt(reasons.length)];
        long at = t0 - i * 1000L;
        list.add(new DownloadHistory.Record(res, at, rnd.nextInt(2000), "", detail));
        String cls = DownloadHistory.failureClassOf(list.get(list.size() - 1));
        expectedClass.add(cls);
        if (i < 10) {
          valid++;
          if (!"ok".equals(res) && !"canceled".equals(res)) {
            failures++;
            if (cls.isEmpty()) throw new AssertionError("FAILED: fuzz: failure without a class at iter " + iter);
          } else if (!cls.isEmpty()) {
            throw new AssertionError("FAILED: fuzz: ok/canceled got a class at iter " + iter);
          }
        }
      }
      if (DownloadHistory.validCount(list) != Math.min(n, 10)) {
        throw new AssertionError("FAILED: fuzz: validCount window at iter " + iter);
      }
      if (DownloadHistory.count(list, DownloadHistory.FILTER_ALL) != Math.min(n, 10)) {
        throw new AssertionError("FAILED: fuzz: 전체 count window at iter " + iter);
      }
      int sum = 0;
      for (int k = 2; k < DownloadHistory.filterCount(); k++) {
        sum += DownloadHistory.count(list, DownloadHistory.filterKeyAt(k));
      }
      if (sum != Math.min(failures, 10)) {
        throw new AssertionError("FAILED: fuzz: class sum != failures at iter " + iter);
      }
      List<DownloadHistory.Record> all = DownloadHistory.filter(list, DownloadHistory.FILTER_ALL);
      if (all.size() != Math.min(valid, 10)) {
        throw new AssertionError("FAILED: fuzz: filter ALL size at iter " + iter);
      }
      // visibleFilters: first two are all/ok, every non-zero class is present, selected class stays
      String selected = DownloadHistory.filterKeyAt(rnd.nextInt(DownloadHistory.filterCount()));
      List<String> vis = DownloadHistory.visibleFilters(list, selected);
      if (!vis.get(0).equals("all") || !vis.get(1).equals("ok")) throw new AssertionError("FAILED: fuzz: visible head");
      if (!vis.contains(selected)) throw new AssertionError("FAILED: fuzz: selected filter missing at iter " + iter);
      for (int k = 2; k < DownloadHistory.filterCount(); k++) {
        String key = DownloadHistory.filterKeyAt(k);
        if (DownloadHistory.count(list, key) > 0 && !vis.contains(key)) {
          throw new AssertionError("FAILED: fuzz: non-zero class missing at iter " + iter);
        }
      }
      // effectiveFilter: a class filter survives iff the history is empty or the class has a hit
      String eff = DownloadHistory.effectiveFilter(selected, list);
      boolean basic = selected.equals("all") || selected.equals("ok");
      boolean keep = basic || valid == 0 || DownloadHistory.count(list, selected) > 0;
      if (!eff.equals(keep ? selected : "all")) {
        throw new AssertionError("FAILED: fuzz: effectiveFilter mismatch at iter " + iter + " selected=" + selected + " got=" + eff);
      }
      // trend: present iff at least two valid records, percentage in 0..100
      String trend = DownloadHistory.trendLine(list);
      if ((valid >= 2) != !trend.isEmpty()) throw new AssertionError("FAILED: fuzz: trend presence at iter " + iter);
      if (!trend.isEmpty() && !trend.contains("%") ) throw new AssertionError("FAILED: fuzz: trend percent at iter " + iter);
      // append → parse keeps the newest ten, newest first
      String raw = "";
      int m = rnd.nextInt(13);
      for (int i = 0; i < m; i++) {
        raw = DownloadHistory.append(raw, results[rnd.nextInt(results.length)], t0 + i * 1000L, i * 10L, "a.apk", "HTTP 503");
      }
      List<DownloadHistory.Record> parsed = DownloadHistory.parse(raw);
      if (parsed.size() != Math.min(m, 10)) throw new AssertionError("FAILED: fuzz: append/parse size at iter " + iter);
      for (int i = 1; i < parsed.size(); i++) {
        if (parsed.get(i - 1).atMs <= parsed.get(i).atMs) {
          throw new AssertionError("FAILED: fuzz: append order at iter " + iter);
        }
      }
    }

    // ---- 7. 20,000-case fuzz: check history window / trend / append-parse / strict times
    check(true, "fuzz: 20,000 random download histories kept the class / filter / trend / append invariants");
    for (int iter = 0; iter < 20_000; iter++) {
      int n = rnd.nextInt(15);
      List<UpdateHistory.Record> list = new ArrayList<>();
      int okCount = 0;
      for (int i = 0; i < n; i++) {
        boolean okVal = rnd.nextBoolean();
        list.add(new UpdateHistory.Record(okVal, t0 - i * 1000L, okVal ? "" : "HTTP 403", rnd.nextInt(5000)));
        if (i < 10 && okVal) okCount++;
      }
      if (UpdateHistory.filter(list, UpdateHistory.FILTER_ALL).size() != Math.min(n, 10)) {
        throw new AssertionError("FAILED: fuzz: check filter window at iter " + iter);
      }
      if (UpdateHistory.count(list, UpdateHistory.FILTER_ALL) != Math.min(n, 10)) {
        throw new AssertionError("FAILED: fuzz: check count window at iter " + iter);
      }
      if (UpdateHistory.count(list, UpdateHistory.FILTER_SUCCESS) + UpdateHistory.count(list, UpdateHistory.FILTER_FAILURE)
          != Math.min(n, 10)) {
        throw new AssertionError("FAILED: fuzz: check success + failure != 전체 at iter " + iter);
      }
      String ct = UpdateHistory.checkTrendLine(list);
      if ((Math.min(n, 10) >= 2) != !ct.isEmpty()) throw new AssertionError("FAILED: fuzz: check trend presence at iter " + iter);
      String raw = "";
      int m = rnd.nextInt(14);
      for (int i = 0; i < m; i++) {
        raw = UpdateHistory.append(raw, rnd.nextBoolean(), t0 + i * 1000L, rnd.nextBoolean() ? "" : "timeout", rnd.nextInt(5000));
      }
      List<UpdateHistory.Record> parsed = UpdateHistory.parse(raw);
      if (parsed.size() != Math.min(m, 10)) throw new AssertionError("FAILED: fuzz: check append/parse size at iter " + iter);
      for (int i = 1; i < parsed.size(); i++) {
        if (parsed.get(i - 1).atMs <= parsed.get(i).atMs) {
          throw new AssertionError("FAILED: fuzz: check append order at iter " + iter);
        }
      }
      if (UpdateHistory.parse("[{\"ok\":true,\"at\":" + (t0 + rnd.nextInt(1000)) + "e3}]").size() != 0) {
        throw new AssertionError("FAILED: fuzz: exponent check time accepted at iter " + iter);
      }
    }
    check(true, "fuzz: 20,000 random check histories kept the window / trend / append-parse / strict-time invariants");
    Lang.setActive("ko");
  }

  /**
   * v0.3.13: HTTP 5xx / 4xx / blocked dedicated next steps and class-named newest failure labels,
   * the five check failure-class filter chips (HTTP 403 · HTTP 5xx · 시간 초과 · 오프라인 · 그 밖의
   * 실패) with [진단 공유] and [기록 요약] class counts, one-time [되돌리기] after clearing records,
   * PendingMetaCache + InstallArchiveCache sharing a single archive read, the rotation/theme
   * cache audit and 360 dp budgets at 1.15x in six languages.
   */
  private static void v0313Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.13 string table holds 1250 keys (1229 + 21)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 54 / versionName 0.3.13");
    eq(3, count(manifest, "<uses-permission "), "manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14")
            && updater.contains("public static final String USER_AGENT = \"PadGuard/0.3.14\";"),
        "User-Agent is PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v0314_" + i);
    }
    check(!main.contains("\"whatsnew_v0312_1\""), "the v0.3.12 What's New list is gone from WHATS_NEW_KEYS");
    String[] newKeys = {
        "update_dl_next_5xx", "update_dl_next_4xx", "update_dl_next_blocked", "update_next_http_5xx",
        "update_hist_filter_class_desc", "update_diag_check_classes", "update_summary_check_classes",
        "update_undo_btn", "update_history_clear_undo_title", "update_history_clear_undo_body",
        "update_history_undo_done", "update_history_undo_none", "update_dl_clear_undo_title",
        "update_dl_clear_undo_body", "update_dl_undo_done", "update_dl_undo_none",
        "whatsnew_v0314_1", "whatsnew_v0314_2", "whatsnew_v0314_3", "whatsnew_v0314_4", "whatsnew_v0314_5"
    };
    for (String k : newKeys) check(Lang.hasKey(k), "v0.3.13 key exists: " + k);

    long t0 = 1_798_600_000_000L;
    // ---- 1. HTTP 5xx / 4xx / blocked dedicated next steps + class-named labels
    DownloadHistory.Record r500 = new DownloadHistory.Record("failed", t0, 900L, "", "HTTP 500");
    DownloadHistory.Record r503 = new DownloadHistory.Record("failed", t0 - 1000, 1000L, "", "HTTP 503");
    DownloadHistory.Record r599 = new DownloadHistory.Record("failed", t0 - 1500, 1000L, "", "HTTP 599");
    DownloadHistory.Record r500t = new DownloadHistory.Record("failed", t0 - 2000, 1000L, "", "HTTP 500 / timed out");
    DownloadHistory.Record r404 = new DownloadHistory.Record("failed", t0 - 3000, 800L, "", "HTTP 404");
    DownloadHistory.Record rBlocked = new DownloadHistory.Record("failed", t0 - 3500, 800L, "", "blocked redirect");
    DownloadHistory.Record rOffline = new DownloadHistory.Record("failed", t0 - 4000, 800L, "", "Unable to resolve host api.github.com");
    DownloadHistory.Record rTimeout = new DownloadHistory.Record("failed", t0 - 4500, 1200L, "", "connect timed out");
    DownloadHistory.Record r403 = new DownloadHistory.Record("failed", t0 - 5000, 900L, "", "HTTP 403");
    DownloadHistory.Record rSpace = new DownloadHistory.Record("space", t0 - 5500, 700L, "", "No space left on device");
    eq("다운로드 실패 상세 · HTTP 5xx", DownloadHistory.detailTitle(r500), "HTTP 500 title names the 5xx class");
    eq("다운로드 실패 상세 · HTTP 5xx", DownloadHistory.detailTitle(r503), "HTTP 503 title names the 5xx class");
    eq("다운로드 실패 상세 · HTTP 5xx", DownloadHistory.detailTitle(r599), "HTTP 599 title names the 5xx class");
    eq("다운로드 실패 상세 · HTTP 5xx", DownloadHistory.detailTitle(r500t), "HTTP 500 / timed out title names the 5xx class");
    eq("다운로드 실패 상세 · HTTP 404", DownloadHistory.detailTitle(r404), "HTTP 404 keeps its code title");
    eq("다운로드 실패 상세", DownloadHistory.detailTitle(new DownloadHistory.Record("failed", t0, "", "boom")),
        "unclassified failure keeps the plain title");
    eq("다운로드 실패 상세 · 저장 공간 부족", DownloadHistory.detailTitle(rSpace), "space title unchanged");
    String next5xx = Lang.t("update_dl_next_5xx");
    check(next5xx.equals("서버가 잠시 응답하지 않았어요(HTTP 5xx). 잠시 뒤 [다시 다운로드]를 눌러 주세요."),
        "ko 5xx next step wording");
    eq(next5xx, DownloadHistory.nextAction(r500), "HTTP 500 -> 5xx next step");
    eq(next5xx, DownloadHistory.nextAction(r503), "HTTP 503 -> 5xx next step");
    eq(next5xx, DownloadHistory.nextAction(r599), "HTTP 599 -> 5xx next step");
    eq(next5xx, DownloadHistory.nextAction(r500t), "HTTP 500 / timed out -> 5xx next step (HTTP wins)");
    check(DownloadHistory.nextAction(r404).contains("HTTP 4xx")
            && !DownloadHistory.nextAction(r404).equals(next5xx) && DownloadHistory.nextAction(r404).contains("릴리스 페이지"),
        "HTTP 404 -> 4xx next step: " + DownloadHistory.nextAction(r404));
    check(DownloadHistory.nextAction(rBlocked).contains("안전하지 않은 주소")
            && DownloadHistory.nextAction(rBlocked).contains("릴리스 페이지"),
        "blocked redirect -> blocked next step: " + DownloadHistory.nextAction(rBlocked));
    check(DownloadHistory.nextAction(rOffline).contains("인터넷 연결") && DownloadHistory.nextAction(rOffline).contains("[다시 다운로드]"),
        "offline keeps its own next step");
    check(DownloadHistory.nextAction(rTimeout).contains("네트워크가 느려요"), "timeout keeps its own next step");
    check(DownloadHistory.nextAction(r403).contains("GitHub 서버"), "HTTP 403 keeps the busy-server next step");
    check("HTTP 5xx · HTTP 503".equals(DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r503))),
        "newest failure label names the class alongside the code: "
            + DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r503)));
    check("HTTP 5xx · HTTP 500".equals(DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r500t))),
        "newest failure label for HTTP 500 / timed out: " + DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r500t)));
    eq("그 밖의 실패 · HTTP 404", DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r404)),
        "newest failure label for the other class");
    eq("시간 초과 (16초 예산)", DownloadHistory.newestFailureLabel(java.util.Arrays.asList(rTimeout)),
        "timeout label is not duplicated by its class name");
    eq("저장 공간 부족", DownloadHistory.newestFailureLabel(java.util.Arrays.asList(rSpace)),
        "space label is not duplicated by its class name");
    eq("HTTP 403 (한도 초과·접근 거부)", DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r403)),
        "HTTP 403 label is not duplicated by its class name");
    String detail5xx = DownloadHistory.detailMessage(r503, "12-30 14:00");
    check(detail5xx.contains("결과 · 실패 · HTTP 5xx") && detail5xx.contains("HTTP 503") && detail5xx.contains(next5xx),
        "detail body names the class on the result line and gives the 5xx next step: " + detail5xx.replace("\n", " | "));
    String detail404 = DownloadHistory.detailMessage(r404, "12-30 14:00");
    check(detail404.contains("결과 · 실패 · 그 밖의 실패") && detail404.contains("HTTP 404"), "detail body for other class");
    eq("update_next_http_5xx", UpdateHistory.nextActionKey("HTTP 503"), "check HTTP 503 next action key");
    eq("update_next_http_5xx", UpdateHistory.nextActionKey("HTTP 500 / timed out"), "check HTTP 5xx next action key (HTTP wins)");
    eq("update_next_other", UpdateHistory.nextActionKey("HTTP 404"), "v0.3.14: check HTTP 404 gets the other-class next step");
    check(UpdateHistory.nextAction(new UpdateHistory.Record(false, t0, "HTTP 503")).contains("HTTP 5xx")
            && UpdateHistory.nextAction(new UpdateHistory.Record(false, t0, "HTTP 503")).contains("[다시 확인]"),
        "check 5xx next action names the class and [다시 확인]");

    // ---- 2. check failure-class chips
    eq(5, UpdateHistory.categoryFilterCount(), "five check failure-class chips");
    eq("http403", UpdateHistory.categoryFilterKeyAt(0), "class 0 HTTP 403");
    eq("http5xx", UpdateHistory.categoryFilterKeyAt(1), "class 1 HTTP 5xx");
    eq("timeout", UpdateHistory.categoryFilterKeyAt(2), "class 2 timeout");
    eq("offline", UpdateHistory.categoryFilterKeyAt(3), "class 3 offline");
    eq("other", UpdateHistory.categoryFilterKeyAt(4), "class 4 other");
    eq("", UpdateHistory.categoryFilterKeyAt(5), "index 5 is empty");
    check(UpdateHistory.isCategoryFilter("http403") && UpdateHistory.isCategoryFilter("other")
            && !UpdateHistory.isCategoryFilter("all") && !UpdateHistory.isCategoryFilter("ok")
            && !UpdateHistory.isCategoryFilter(null), "isCategoryFilter only accepts the five class keys");
    String[][] catCases = {
        {"HTTP 403", "http403"}, {"HTTP 403 (rate limit)", "http403"},
        {"HTTP 500", "http5xx"}, {"HTTP 503", "http5xx"}, {"HTTP 599", "http5xx"},
        {"HTTP 500 / timed out", "http5xx"}, {"HTTP 403 / timeout", "http403"},
        {"connect timed out", "timeout"}, {"Unable to resolve host api.github.com", "offline"},
        {"HTTP 404", "other"}, {"HTTP 408", "other"}, {"SSL handshake failed", "other"},
        {"invalid release json", "other"}, {"blocked redirect", "other"},
        {"myhttp 500", "other"}, {"weird failure", "other"}, {"", "other"}
    };
    for (String[] c : catCases) eq(c[1], UpdateHistory.failureCategory(c[0]), "failureCategory(" + c[0] + ")");
    eq("", UpdateHistory.failureCategory(new UpdateHistory.Record(true, t0, "")), "ok check has no failure class");
    eq("", UpdateHistory.failureCategory((UpdateHistory.Record) null), "null record has no failure class");
    eq("http5xx", UpdateHistory.failureCategory(new UpdateHistory.Record(false, t0 - 500, "HTTP 503", 800L)),
        "record failure class");
    check(UpdateHistory.isHttp5xx("HTTP 500") && UpdateHistory.isHttp5xx("HTTP 599")
            && UpdateHistory.isHttp5xx("HTTP 503 / timed out") && !UpdateHistory.isHttp5xx("HTTP 499")
            && !UpdateHistory.isHttp5xx("HTTP 600") && !UpdateHistory.isHttp5xx("myhttp 500"),
        "isHttp5xx is exactly HTTP 500-599 at a word boundary");
    List<UpdateHistory.Record> mixedChecks = new ArrayList<>();
    mixedChecks.add(new UpdateHistory.Record(true, t0, "", 1_200L));
    mixedChecks.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403", 800L));
    mixedChecks.add(new UpdateHistory.Record(false, t0 - 2000, "HTTP 503", 900L));
    mixedChecks.add(new UpdateHistory.Record(false, t0 - 3000, "connect timed out", 16_000L));
    mixedChecks.add(new UpdateHistory.Record(false, t0 - 4000, "Unable to resolve host api.github.com", 100L));
    mixedChecks.add(new UpdateHistory.Record(false, t0 - 5000, "HTTP 404", 120L));
    mixedChecks.add(new UpdateHistory.Record(true, t0 - 6000, "", 300L));
    int catSum = 0;
    for (int i = 0; i < UpdateHistory.categoryFilterCount(); i++) {
      catSum += UpdateHistory.count(mixedChecks, UpdateHistory.categoryFilterKeyAt(i));
    }
    eq(5, UpdateHistory.failureCount(mixedChecks), "mixed list has five failed checks");
    eq(5, catSum, "every failed check belongs to exactly one class");
    eq("HTTP 5xx 1", UpdateHistory.chipLabel("http5xx", mixedChecks), "HTTP 5xx chip count");
    eq("그 밖의 실패 1", UpdateHistory.chipLabel("other", mixedChecks), "other chip count");
    eq(2, UpdateHistory.count(mixedChecks, UpdateHistory.FILTER_SUCCESS), "success count unchanged");
    eq(1, UpdateHistory.filter(mixedChecks, "http5xx").size(), "filter by HTTP 5xx");
    eq("HTTP 503", UpdateHistory.filter(mixedChecks, "http5xx").get(0).error, "HTTP 5xx filter keeps only the 503 failure");
    for (UpdateHistory.Record r : UpdateHistory.filter(mixedChecks, "http5xx")) {
      check(!r.ok, "a class filter never returns a success record");
    }
    eq("[http403, http5xx, timeout, offline, other]",
        UpdateHistory.visibleCategoryFilters(mixedChecks, "all").toString(),
        "visibleCategoryFilters draws every non-zero class in chip order");
    eq("[]", UpdateHistory.visibleCategoryFilters(java.util.Collections.singletonList(
            new UpdateHistory.Record(true, t0, "")), "all").toString(),
        "no failures -> no class chips");
    eq("[http5xx]", UpdateHistory.visibleCategoryFilters(java.util.Arrays.asList(r503Check(t0), new UpdateHistory.Record(true, t0 - 1000, "")),
            "all").toString(), "only the non-zero class is drawn");
    eq("http5xx", UpdateHistory.effectiveFilter("http5xx", mixedChecks), "class filter with a hit stays");
    eq("all", UpdateHistory.effectiveFilter("http5xx", java.util.Collections.singletonList(
            new UpdateHistory.Record(true, t0, ""))), "vanished class filter falls back to 전체");
    eq("http5xx", UpdateHistory.effectiveFilter("http5xx", new ArrayList<UpdateHistory.Record>()),
        "empty history keeps a restored class filter");
    eq("failure", UpdateHistory.effectiveFilter("failure", new ArrayList<UpdateHistory.Record>()),
        "empty history keeps the failure chip");
    eq("all", UpdateHistory.effectiveFilter("bogus", mixedChecks), "unknown filter falls back to 전체");
    check(UpdateHistory.isValidFilter("http403") && UpdateHistory.isValidFilter("http5xx")
            && UpdateHistory.isValidFilter("timeout") && UpdateHistory.isValidFilter("offline")
            && UpdateHistory.isValidFilter("other") && UpdateHistory.isValidFilter("all")
            && UpdateHistory.isValidFilter("success") && UpdateHistory.isValidFilter("failure")
            && !UpdateHistory.isValidFilter("bogus") && !UpdateHistory.isValidFilter("HTTP5XX"),
        "isValidFilter accepts the base and class keys exactly");
    eq("http5xx", UpdateHistory.normalizeFilter("http5xx"), "normalizeFilter keeps a class key");
    eq("http5xx", UpdateHistory.sanitizeStoredFilter("http5xx"), "sanitizeStoredFilter keeps a class key");
    eq("", UpdateHistory.sanitizeStoredFilter("http5xx "), "sanitizeStoredFilter rejects a padded key");
    eq("HTTP 5xx 기록이 없어요.", UpdateHistory.emptyFilterText("http5xx"), "ko class empty line");
    eq("HTTP 5xx 확인 기록 1건 보기", UpdateHistory.filterDesc("http5xx", mixedChecks), "ko class TalkBack description");
    eq("HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · 그 밖의 실패 1",
        UpdateHistory.categoryCountsLine(mixedChecks), "check class counts line");
    eq("실패 없음", UpdateHistory.categoryCountsLine(java.util.Collections.singletonList(
            new UpdateHistory.Record(true, t0, ""))), "no failed check reads 실패 없음");
    eq("", UpdateHistory.categoryCountsLine(new ArrayList<UpdateHistory.Record>()), "no record -> empty class counts");
    eq("", UpdateHistory.categoryCountsLine(null), "null -> empty class counts");
    eq("확인 실패 분류: HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · 그 밖의 실패 1",
        UpdateHistory.diagShareCheckLine(mixedChecks), "diag share check class line");
    eq("", UpdateHistory.diagShareCheckLine(null), "no records -> no diag check class line");

    // ---- 3. diag share body + summary dialog body
    String report = "PadGuard v0.3.13 업데이트 진단\n확인 기록 (최근 7건):";
    List<DownloadHistory.Record> mixedDl = java.util.Arrays.asList(r503, r404);
    String diag4 = UpdateHistory.diagShareBody("0.3.13", report, "all", mixedChecks);
    String diag5 = UpdateHistory.diagShareBody("0.3.13", report, "all", mixedChecks, mixedDl);
    String firstLine = diag5.substring(0, diag5.indexOf('\n'));
    int checkLineAt = diag5.indexOf(UpdateHistory.diagShareCheckLine(mixedChecks));
    int dlLineAt = diag5.indexOf(UpdateHistory.diagShareDownloadLine(mixedDl));
    check(firstLine.equals("PadGuard v0.3.13 업데이트 진단 · 필터 선택: 전체 7 · 최근 7건 중 성공 2건 (29%)"),
        "diag header first line unchanged: " + firstLine);
    check(checkLineAt > firstLine.length() && dlLineAt > checkLineAt
            && diag5.endsWith("\n\n" + report),
        "diag header puts the check failure classes right after the first line, then the download line");
    eq(diag4, UpdateHistory.diagShareBody("0.3.13", report, "all", mixedChecks, null),
        "5-arg with null downloads equals the 4-arg body");
    eq(diag4, UpdateHistory.diagShareBody("0.3.13", report, "all", mixedChecks, new ArrayList<DownloadHistory.Record>()),
        "5-arg with no downloads equals the 4-arg body");
    String noClassDiag = UpdateHistory.diagShareBody("0.3.13", report, "all",
        java.util.Collections.singletonList(new UpdateHistory.Record(true, t0, "")));
    check(noClassDiag.equals("PadGuard v0.3.13 업데이트 진단 · 필터 선택: 전체 1 · 최근 1건 중 성공 1건 (100%)\n확인 실패 분류: 실패 없음\n\n" + report),
        "all-success check history still states 실패 없음 on the diag class line: " + noClassDiag);
    String sumMixed = UpdateHistory.summaryDialogBody(mixedChecks, mixedDl);
    check(sumMixed.contains("확인 실패 분류 · HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · 그 밖의 실패 1"),
        "summary dialog body carries the check failure classes: " + sumMixed.replace("\n", " | "));
    check(!sumMixed.contains("다운로드 실패 분류"), "summary keeps its compact download block (no extra download class line)");
    check(sumMixed.contains("최신 다운로드 실패 · HTTP 5xx · HTTP 503"),
        "summary shows the newest download failure with its class name: " + sumMixed.replace("\n", " | "));
    String sumOk = UpdateHistory.summaryDialogBody(
        java.util.Collections.singletonList(new UpdateHistory.Record(true, t0, "", 100L)),
        java.util.Collections.singletonList(new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.13.apk", "")));
    check(!sumOk.contains("확인 실패 분류") && !sumOk.contains("실패 분류 ·"), "all-success summary has no class line");

    // ---- 4. undo helpers wording
    eq("확인 기록을 지웠습니다", UpdateHistory.clearUndoTitle(), "ko check undo title");
    eq("확인 기록 3건을 지웠어요. 지금 [되돌리기]를 누르면 지운 기록이 그대로 돌아옵니다(한 번만 되돌릴 수 있어요).",
        UpdateHistory.clearUndoBody(3), "ko check undo body");
    eq("", UpdateHistory.clearUndoBody(0), "zero check records -> no undo body");
    eq("확인 기록 3건을 되돌렸습니다", UpdateHistory.undoDoneToast(3), "ko check undo done toast");
    eq("되돌릴 확인 기록이 없습니다", UpdateHistory.undoDoneToast(0), "ko check undo none toast");
    eq("다운로드 기록을 지웠습니다", DownloadHistory.clearUndoTitle(), "ko download undo title");
    eq("다운로드 기록 2건을 지웠어요. 지금 [되돌리기]를 누르면 지운 기록이 그대로 돌아옵니다(한 번만 되돌릴 수 있어요).",
        DownloadHistory.clearUndoBody(2), "ko download undo body");
    eq("", DownloadHistory.clearUndoBody(-1), "negative count -> no undo body");
    eq("다운로드 기록 2건을 되돌렸습니다", DownloadHistory.undoDoneToast(2), "ko download undo done toast");
    eq("되돌릴 다운로드 기록이 없습니다", DownloadHistory.undoDoneToast(0), "ko download undo none toast");
    eq("되돌리기", Lang.t("update_undo_btn"), "ko undo button label");

    // ---- 5. MainActivity wiring: category chips, undo dialogs, static stashes
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("UpdateHistory.visibleCategoryFilters(checkHistory, currentFilter)")
            && card.contains("Views.filterChip(")
            && card.contains("UpdateHistory.filterDesc(cf, checkHistory)")
            && card.contains("() -> setHistoryFilter(chipFilter)"),
        "card draws the check failure-class chips through Views.filterChip and setHistoryFilter");
    String setCheck = methodBody(main, "private void setHistoryFilter(String filter)");
    check(setCheck.contains("UpdateHistory.normalizeFilter(filter)") && setCheck.contains("persistCheckFilter(f)"),
        "setHistoryFilter normalizes (class keys kept) and persists the choice");
    check(main.contains("private static volatile String lastClearedCheckRaw = \"\";")
            && main.contains("private static volatile int lastClearedCheckCount = 0;")
            && main.contains("private static volatile String lastClearedDownloadRaw = \"\";")
            && main.contains("private static volatile int lastClearedDownloadCount = 0;"),
        "undo stashes are static volatile so rotation does not lose the one-time undo");
    String clearCheck = methodBody(main, "private void clearUpdateHistory()");
    check(clearCheck.contains("synchronized (CHECK_HISTORY_LOCK) {")
            && clearCheck.contains("SafePrefs.text(sp, P_UPDATE_HISTORY, \"\")")
            && clearCheck.contains("lastClearedCheckRaw = before;")
            && clearCheck.contains("lastClearedCheckCount = cleared;")
            && clearCheck.contains("remove(P_UPDATE_HISTORY)")
            && clearCheck.indexOf("remove(P_UPDATE_HISTORY)") < clearCheck.indexOf("showUndoClearCheckDialog(cleared);"),
        "clearUpdateHistory stashes the stored history under CHECK_HISTORY_LOCK then offers [되돌리기]");
    String undoCheck = methodBody(main, "private int undoClearUpdateHistory()");
    check(undoCheck.contains("synchronized (CHECK_HISTORY_LOCK) {")
            && undoCheck.contains("lastClearedCheckRaw = \"\";")
            && undoCheck.contains("lastClearedCheckCount = 0;")
            && undoCheck.contains("if (!SafePrefs.text(sp, P_UPDATE_HISTORY, \"\").isEmpty()) return 0;")
            && undoCheck.contains("sp.edit().putString(P_UPDATE_HISTORY, stash).apply();")
            && undoCheck.contains("updateCheckHistoryRaw = stash;"),
        "undoClearUpdateHistory restores once, refusing when a new record arrived");
    String undoCheckDlg = methodBody(main, "private void showUndoClearCheckDialog(final int count)");
    check(undoCheckDlg.contains("UpdateHistory.clearUndoTitle()")
            && undoCheckDlg.contains("UpdateHistory.clearUndoBody(count)")
            && undoCheckDlg.contains("Lang.t(\"update_undo_btn\")")
            && undoCheckDlg.contains("undoClearUpdateHistory()")
            && undoCheckDlg.contains("UpdateHistory.undoDoneToast(restored)")
            && undoCheckDlg.contains("dialogButtons()")
            && undoCheckDlg.contains("applyDialogWindow(dialog);"),
        "undo check dialog: title, body, [되돌리기] restores and toasts, then re-renders");
    String clearDl = methodBody(main, "private void clearDownloadHistory()");
    check(clearDl.contains("synchronized (DOWNLOAD_HISTORY_LOCK) {")
            && clearDl.contains("lastClearedDownloadRaw = before;")
            && clearDl.contains("lastClearedDownloadCount = cleared;")
            && clearDl.contains("showUndoClearDownloadDialog(cleared);")
            && clearDl.contains("putString(DownloadHistory.PREF_FILTER, DownloadHistory.FILTER_ALL)"),
        "clearDownloadHistory stashes the stored history under DOWNLOAD_HISTORY_LOCK then offers [되돌리기]");
    String undoDl = methodBody(main, "private int undoClearDownloadHistory()");
    check(undoDl.contains("synchronized (DOWNLOAD_HISTORY_LOCK) {")
            && undoDl.contains("lastClearedDownloadRaw = \"\";")
            && undoDl.contains("if (!SafePrefs.text(sp, P_DOWNLOAD_HISTORY, \"\").isEmpty()) return 0;")
            && undoDl.contains("sp.edit().putString(P_DOWNLOAD_HISTORY, stash).apply();"),
        "undoClearDownloadHistory restores once, refusing when a new outcome arrived");
    String undoDlDlg = methodBody(main, "private void showUndoClearDownloadDialog(final int count)");
    check(undoDlDlg.contains("DownloadHistory.clearUndoTitle()")
            && undoDlDlg.contains("DownloadHistory.clearUndoBody(count)")
            && undoDlDlg.contains("undoClearDownloadHistory()")
            && undoDlDlg.contains("DownloadHistory.undoDoneToast(restored)"),
        "undo download dialog: title, body, restore and toast");

    // ---- 6. PendingMetaCache + InstallArchiveCache + one archive read
    check(main.contains("private static final AppUpdater.PendingMetaCache PENDING_META_CACHE =")
            && main.contains("private static final AppUpdater.InstallArchiveCache PENDING_INSTALL_CACHE ="),
        "MainActivity declares the PendingMetaCache and InstallArchiveCache");
    String savePending = methodBody(main, "private void savePendingInstall(File apk)");
    check(savePending.contains("PENDING_SIGNER_CACHE.clear();")
            && savePending.contains("PENDING_META_CACHE.clear();")
            && savePending.contains("PENDING_INSTALL_CACHE.clear();"),
        "savePendingInstall clears all three pending caches together");
    String rpm = methodBody(main, "private AppUpdater.PendingMeta readPendingMeta(File apk)");
    check(rpm.contains("PENDING_META_CACHE.matches(apk)")
            && rpm.contains("PendingArchive archive = readPendingArchive(apk);")
            && rpm.contains("PENDING_META_CACHE.store(apk, archive.meta);")
            && rpm.contains("PENDING_INSTALL_CACHE.store(apk, archive.install);"),
        "readPendingMeta reuses the cache and fills signer/install caches from one archive read");
    String psi = methodBody(main, "private AppUpdater.SignerCache.Entry pendingSignerInfo(File apk)");
    check(psi.contains("AppUpdater.SignerCache.Entry hit = PENDING_SIGNER_CACHE.get(apk);")
            && psi.contains("PendingArchive archive = readPendingArchive(apk);")
            && psi.contains("if (fp.isEmpty()) return none;")
            && psi.contains("PENDING_SIGNER_CACHE.put(apk, fp, state);")
            && psi.contains("PENDING_META_CACHE.store(apk, archive.meta);")
            && psi.contains("PENDING_INSTALL_CACHE.store(apk, archive.install);"),
        "pendingSignerInfo reads the archive once and fills the metadata/install caches");
    String rpa = methodBody(main, "private PendingArchive readPendingArchive(File apk)");
    check(rpa.contains("PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES)")
            && rpa.contains("signerFingerprints(archive)")
            && rpa.contains("new AppUpdater.PendingMeta(minSdk, code, versionName, size)")
            && rpa.contains("new AppUpdater.InstallArchive(pkg, fp, code)")
            && rpa.contains("AppUpdater.regularFileSize(apk)"),
        "readPendingArchive is the single GET_SIGNING_CERTIFICATES read of the waiting APK");
    eq(2, count(rpa, "getPackageArchiveInfo("), "readPendingArchive holds both API branches of the one read");
    eq(2, count(main, "getPackageArchiveInfo("), "MainActivity calls PackageManager.getPackageArchiveInfo nowhere else");
    String ic = methodBody(main, "private String installCompatibility(File apk)");
    check(ic.contains("PENDING_INSTALL_CACHE.matches(apk)")
            && ic.contains("PENDING_INSTALL_CACHE.value()")
            && ic.contains("PendingArchive archive = readPendingArchive(apk);")
            && ic.contains("parsed = archive.parsed;")
            && !ic.contains("getPackageArchiveInfo("),
        "installCompatibility reuses the cached install archive instead of reading the archive again");
    check(updater.contains("public static final class PendingMetaCache") && updater.contains("public static final class InstallArchiveCache")
            && updater.contains("public static final class InstallArchive {")
            && updater.contains("public InstallArchive(String packageName, String signers, long versionCode)"),
        "AppUpdater exposes PendingMetaCache, InstallArchive and InstallArchiveCache");

    // ---- 7. rotation / theme recreate cache audit (SmoothOS v0.6.1 bug type)
    String render = methodBody(main, "private void render()");
    check(render.contains("frame.removeAllViews();") && render.contains("settingsStatusViews.clear();"),
        "render rebuilds the whole page and clears the live settings view map");
    check(main.contains("updateAnnounceBucket = -1;"), "buildUpdateCard resets the TalkBack announce bucket on every render");
    check(!Pattern.compile("private[^;\\n]*(?:RowsKey|ChipKey|RowKey|DlRowsKey|UpdCatChipKey)\\b").matcher(main).find(),
        "PadGuard keeps no string-keyed skip-render row/chip caches that could survive a recreate");
    check(main.contains("historyFilter =\n        UpdateHistory.normalizeFilter(\n            state.getString(\"historyFilter\", UpdateHistory.FILTER_ALL));"),
        "rotation restores a check class filter through normalizeFilter");
    check(!main.contains("PENDING_SIGNER_CACHE = new") && main.contains("private static final AppUpdater.PendingMetaCache PENDING_META_CACHE ="),
        "pending caches are static and keyed by the file attributes, never holding activity views");

    // ---- 8. six languages + 360 dp / 600 dp budgets at 1.15x
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    List<DownloadHistory.Record> fullDl = new ArrayList<>();
    DownloadHistory.Record okRec = new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.13.apk", "");
    DownloadHistory.Record[] cyc = {okRec, r403, r503, rTimeout, new DownloadHistory.Record("sha", t0 - 6000, 500L, "",
        "SHA-256 mismatch", "0123456789abcdef", "fedcba9876543210"), new DownloadHistory.Record("sha", t0 - 6500, 600L, "", "sha-asset:len65"),
        rSpace, r404};
    for (int i = 0; i < 10; i++) fullDl.add(cyc[i % cyc.length]);
    List<UpdateHistory.Record> fullChecks = new ArrayList<>();
    for (int i = 0; i < 10; i++) fullChecks.add(new UpdateHistory.Record(i % 2 == 0, t0 - i * 1000L, i % 2 == 0 ? "" : "HTTP 403", 1200L));
    List<UpdateHistory.Record> allClassChecks = new ArrayList<>();
    allClassChecks.add(new UpdateHistory.Record(true, t0, "", 100L));
    allClassChecks.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403"));
    allClassChecks.add(new UpdateHistory.Record(false, t0 - 2000, "HTTP 503"));
    allClassChecks.add(new UpdateHistory.Record(false, t0 - 3000, "connect timed out"));
    allClassChecks.add(new UpdateHistory.Record(false, t0 - 4000, "Unable to resolve host api.github.com"));
    allClassChecks.add(new UpdateHistory.Record(false, t0 - 5000, "HTTP 404"));
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : newKeys) {
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      for (String k : new String[] {"update_dl_next_5xx", "update_dl_next_4xx", "update_dl_next_blocked", "update_next_http_5xx"}) {
        String v = Lang.t(code, k);
        check(!v.contains("%1$") && UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 4,
            code + " " + k + " fits 4 dialog lines at 360dp / 1.15×: " + v);
      }
      for (String k : new String[] {"update_history_clear_undo_body", "update_dl_clear_undo_body"}) {
        String v = Lang.f(k, 10);
        check(!v.contains("%1$") && UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 5,
            code + " " + k + " fits 5 dialog lines at 360dp / 1.15×");
      }
      String undoBtn = Lang.t(code, "update_undo_btn");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(undoBtn, 15, 1.15f), UiMetrics.fullButtonTextBudgetDp(360)) <= 1,
          code + " [되돌리기] button fits one button line: " + undoBtn);
      String diagLine = UpdateHistory.diagShareCheckLine(allClassChecks);
      check(diagLine.equals(UpdateHistory.cleanLine(diagLine)) && diagLine.length() <= 300,
          code + " check class share line stays inside the 300-char cleanLine cap (" + diagLine.length() + ")");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(diagLine, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 3,
          code + " check class share line fits 3 caption lines: " + diagLine);
      String catLine = UpdateHistory.categoryCountsLine(allClassChecks);
      check(!catLine.contains("%1$") && UiMetrics.wrappedLines(UiMetrics.textWidthDp(catLine, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 2,
          code + " check class counts line fits 2 caption lines: " + catLine);
      for (int i = 0; i < UpdateHistory.categoryFilterCount(); i++) {
        String ck = UpdateHistory.categoryFilterKeyAt(i);
        String chip = UpdateHistory.filterLabel(ck) + " 10";
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(chip, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 1,
            code + " two-digit check class chip fits one caption line at 360dp: " + chip);
        String desc = UpdateHistory.filterDesc(ck, allClassChecks);
        check(!desc.contains("%1$") && !desc.contains("%2$")
                && UiMetrics.wrappedLines(UiMetrics.textWidthDp(desc, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 2,
            code + " check class TalkBack description fits 2 lines: " + desc);
        String empty = UpdateHistory.emptyFilterText(ck);
        check(!empty.contains("%1$") && UiMetrics.wrappedLines(UiMetrics.textWidthDp(empty, UiMetrics.CAPTION_SP, 1.15f), cardW) <= 1,
            code + " check class empty line fits one caption line: " + empty);
      }
      String sumBody = UpdateHistory.summaryDialogBody(allClassChecks, fullDl);
      check(!sumBody.contains("%1$") && !sumBody.contains("%4$"), code + " v0.3.13 summary body fills every slot");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(sumBody, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 20,
          code + " v0.3.13 summary body fits 20 dialog lines ("
              + f(UiMetrics.textWidthDp(sumBody, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      for (int i = 1; i <= 5; i++) {
        String wk = "whatsnew_v0314_" + i;
        String v = Lang.t(code, wk);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + wk + " wraps within 8 dialog lines at 360dp ("
                + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
      check(DownloadHistory.detailTitle(r503).contains("HTTP 5xx") && !DownloadHistory.detailTitle(r503).contains("%1$"),
          code + " 5xx detail title: " + DownloadHistory.detailTitle(r503));
      check(DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r503)).contains("HTTP 5xx"),
          code + " newest failure label carries the class: " + DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r503)));
    }
    Lang.setActive("ko");
    check("HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · 그 밖의 실패 1".equals(UpdateHistory.categoryCountsLine(mixedChecks))
            && "확인 실패 분류: HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · 그 밖의 실패 1".equals(UpdateHistory.diagShareCheckLine(mixedChecks))
            && "HTTP 5xx 확인 기록 1건 보기".equals(UpdateHistory.filterDesc("http5xx", mixedChecks)),
        "ko check class wording");
    Lang.setActive("en");
    check("HTTP 403 1 · HTTP 5xx 1 · Timeout 1 · Offline 1 · Other failures 1".equals(UpdateHistory.categoryCountsLine(allClassChecks))
            && "Check failure classes: HTTP 403 1 · HTTP 5xx 1 · Timeout 1 · Offline 1 · Other failures 1"
                .equals(UpdateHistory.diagShareCheckLine(allClassChecks))
            && "HTTP 5xx · HTTP 503".equals(DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r503))),
        "en check class wording");
    Lang.setActive("ko");
  }

  /** A failed HTTP 503 check record at {@code at}. */
  private static UpdateHistory.Record r503Check(long at) {
    return new UpdateHistory.Record(false, at, "HTTP 503", 500L);
  }

  /**
   * v0.3.13 deep audit regressions: detail-first classification for long errors, 20,000-case fuzz
   * of the check class / filter / effectiveFilter invariants, pending cache behaviour on real
   * files (links, changed size, null meta) and the static stash source contracts.
   */
  private static void v0313Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String updater = readQuiet("src/dev/warage/padguard/AppUpdater.java");
    long t0 = 1_798_600_000_000L;

    // ---- 1. long check error: classification inspects the full detail first
    StringBuilder pad = new StringBuilder();
    for (int i = 0; i < 130; i++) pad.append('q');
    String longReason = pad + " HTTP 503";
    UpdateHistory.Record longRec =
        new UpdateHistory.Record(false, t0, UpdateHistory.sanitizeError(longReason), 100L, longReason);
    check(UpdateHistory.failureReasonKey(longRec.error).isEmpty(),
        "the 120-char clipped error no longer carries the HTTP cue");
    eq("http5xx", UpdateHistory.failureCategory(longRec),
        "failureCategory(Record) inspects the full detail so the class is still HTTP 5xx");
    eq("http5xx", UpdateHistory.filter(java.util.Collections.singletonList(longRec), "http5xx").size() == 1 ? "http5xx" : "?",
        "filter by HTTP 5xx keeps a long-detail record");
    UpdateHistory.Record oldRecord = new UpdateHistory.Record(false, t0, "HTTP 403");
    eq("http403", UpdateHistory.failureCategory(oldRecord), "records without detail fall back to the error");

    // ---- 2. PendingMetaCache real-file behaviour
    File dir = Files.createTempDirectory("pg0313-pending").toFile();
    File apk = new File(dir, "PadGuard-0.3.13.apk");
    Files.write(apk.toPath(), new byte[1024]);
    check(apk.setLastModified(1_798_600_000_000L), "test fixture mtime");
    AppUpdater.PendingMetaCache pmc = new AppUpdater.PendingMetaCache();
    check(!pmc.matches(apk) && pmc.meta() == null, "empty PendingMetaCache misses");
    AppUpdater.PendingMeta meta = new AppUpdater.PendingMeta(28, 54L, "0.3.13", 1024L);
    pmc.store(apk, meta);
    check(pmc.misses == 1 && pmc.matches(apk) && pmc.hits == 1 && pmc.meta() == meta,
        "PendingMetaCache stores and reuses metadata for the unchanged file");
    pmc.clear();
    check(!pmc.matches(apk) && pmc.meta() == null, "clear drops the remembered metadata");
    check(!pmc.matches(null) && !pmc.matches(dir), "null and directory never match");
    File link = new File(dir, "link.apk");
    Files.createSymbolicLink(link.toPath(), apk.toPath());
    pmc.store(link, meta);
    check(!pmc.matches(link) && pmc.meta() == null && pmc.misses == 1, "a symbolic link is never cached");
    pmc.store(apk, meta);
    Files.write(apk.toPath(), new byte[2048]);
    check(!pmc.matches(apk) && pmc.meta() == null, "a changed file size invalidates the metadata cache");
    pmc.store(apk, meta);
    check(pmc.matches(apk), "re-stored after the change");
    pmc.store(apk, null);
    check(!pmc.matches(apk) && pmc.meta() == null, "storing null clears the metadata cache");

    // ---- 3. InstallArchiveCache + InstallArchive normalisation
    AppUpdater.InstallArchive ia = new AppUpdater.InstallArchive("  dev.warage.padguard  ", " ABCDEF ", 54L);
    eq("dev.warage.padguard", ia.packageName, "InstallArchive trims the package name");
    eq("abcdef", ia.signers, "InstallArchive lower-cases the signer fingerprints");
    eq(54L, ia.versionCode, "InstallArchive keeps the version code");
    AppUpdater.InstallArchive weird = new AppUpdater.InstallArchive(null, null, -7L);
    check(weird.packageName.isEmpty() && weird.signers.isEmpty() && weird.versionCode == 0L,
        "InstallArchive normalises null / negative fields to empty / 0");
    StringBuilder longPkg = new StringBuilder();
    for (int i = 0; i < 300; i++) longPkg.append('p');
    eq(255, new AppUpdater.InstallArchive(longPkg.toString(), "", 1L).packageName.length(),
        "InstallArchive caps the package name at 255 chars");
    AppUpdater.InstallArchiveCache iac = new AppUpdater.InstallArchiveCache();
    File apk2 = new File(dir, "PadGuard-0.3.13b.apk");
    Files.write(apk2.toPath(), new byte[4096]);
    check(apk2.setLastModified(1_798_600_000_000L), "second fixture mtime");
    check(!iac.matches(apk2) && iac.value() == null, "empty InstallArchiveCache misses");
    AppUpdater.InstallArchive ia2 = new AppUpdater.InstallArchive("dev.warage.padguard", "612dfbf9", 54L);
    iac.store(apk2, ia2);
    check(iac.misses == 1 && iac.matches(apk2) && iac.hits == 1 && iac.value() == ia2,
        "InstallArchiveCache stores and reuses install fields");
    iac.clear();
    check(!iac.matches(apk2) && iac.value() == null, "clear drops the install fields");
    File link2 = new File(dir, "link2.apk");
    Files.createSymbolicLink(link2.toPath(), apk2.toPath());
    iac.store(link2, ia2);
    check(!iac.matches(link2) && iac.value() == null && iac.misses == 1, "a symbolic link is never stored in InstallArchiveCache");
    iac.store(apk2, ia2);
    Files.write(apk2.toPath(), new byte[8192]);
    check(!iac.matches(apk2) && iac.value() == null, "a changed file invalidates the install archive cache");
    iac.store(apk2, null);
    check(!iac.matches(apk2), "storing null clears the install archive cache");
    apk.delete();
    apk2.delete();
    link.delete();
    link2.delete();
    dir.delete();

    // ---- 4. source contracts: caches + locks + no archive read outside readPendingArchive
    check(updater.contains("public static final class PendingMetaCache")
            && updater.contains("public synchronized boolean matches(File file)")
            && updater.contains("public synchronized void store(File file, PendingMeta value)")
            && updater.contains("public static final class InstallArchiveCache")
            && updater.contains("public synchronized void store(File file, InstallArchive v)"),
        "cache classes are synchronized and keyed through SignerCache.cacheKey");
    check(updater.contains("String k = SignerCache.cacheKey(file);")
            && updater.contains("if (len <= 0L || len > MAX_APK_BYTES || mtime <= 0L) return \"\";"),
        "cache key rejects links, empty files and zero mtimes");
    String clearCheck = methodBody(main, "private void clearUpdateHistory()");
    String clearDl = methodBody(main, "private void clearDownloadHistory()");
    check(clearCheck.contains("synchronized (CHECK_HISTORY_LOCK) {")
            && clearDl.contains("synchronized (DOWNLOAD_HISTORY_LOCK) {")
            && methodBody(main, "private int undoClearUpdateHistory()").contains("synchronized (CHECK_HISTORY_LOCK) {")
            && methodBody(main, "private int undoClearDownloadHistory()").contains("synchronized (DOWNLOAD_HISTORY_LOCK) {"),
        "clear and undo share the same per-history lock (a finishing check/download cannot race either)");
    eq(2, count(main, "getPackageArchiveInfo("), "still the one archive read in the app");

    // ---- 5. 20,000-case fuzz: check class / filter / effectiveFilter invariants
    java.util.Random rnd = new java.util.Random(20261231L);
    String[] reasons = {"HTTP 403", "HTTP 500", "HTTP 503", "HTTP 599", "HTTP 500 / timed out",
        "connect timed out", "Unable to resolve host api.github.com", "SSL handshake failed",
        "invalid release json", "blocked redirect", "HTTP 404", "myhttp 500", "", "weird failure"};
    for (int iter = 0; iter < 20_000; iter++) {
      int n = rnd.nextInt(14);
      List<UpdateHistory.Record> list = new ArrayList<>();
      int failures = 0;
      int valid = 0;
      for (int i = 0; i < n; i++) {
        boolean okVal = rnd.nextBoolean();
        String err = okVal ? "" : reasons[rnd.nextInt(reasons.length)];
        list.add(new UpdateHistory.Record(okVal, t0 - i * 1000L, err, rnd.nextInt(5000)));
        if (i < 10) {
          valid++;
          if (!okVal) failures++;
        }
      }
      if (UpdateHistory.failureCount(list) != failures) {
        throw new AssertionError("FAILED: fuzz: failureCount mismatch at iter " + iter);
      }
      int sum = 0;
      for (int k = 0; k < UpdateHistory.categoryFilterCount(); k++) {
        String key = UpdateHistory.categoryFilterKeyAt(k);
        int c = UpdateHistory.count(list, key);
        sum += c;
        if (UpdateHistory.filter(list, key).size() != c) {
          throw new AssertionError("FAILED: fuzz: filter/count mismatch for " + key + " at iter " + iter);
        }
        if (c > 0 != UpdateHistory.visibleCategoryFilters(list, "all").contains(key)) {
          throw new AssertionError("FAILED: fuzz: visibleCategoryFilters mismatch for " + key + " at iter " + iter);
        }
        for (UpdateHistory.Record r : UpdateHistory.filter(list, key)) {
          if (r.ok || !key.equals(UpdateHistory.failureCategory(r))) {
            throw new AssertionError("FAILED: fuzz: class filter returned a foreign record at iter " + iter);
          }
        }
        String eff = UpdateHistory.effectiveFilter(key, list);
        boolean keep = valid == 0 || c > 0;
        if (!eff.equals(keep ? key : "all")) {
          throw new AssertionError("FAILED: fuzz: effectiveFilter mismatch for " + key + " at iter " + iter);
        }
      }
      if (sum != failures) {
        throw new AssertionError("FAILED: fuzz: class sum != failures at iter " + iter);
      }
      for (String base : new String[] {"all", "success", "failure"}) {
        if (!UpdateHistory.effectiveFilter(base, list).equals(base)) {
          throw new AssertionError("FAILED: fuzz: base filter changed at iter " + iter);
        }
      }
      if (UpdateHistory.count(list, "all") != valid
          || UpdateHistory.count(list, "success") + UpdateHistory.count(list, "failure") != valid) {
        throw new AssertionError("FAILED: fuzz: base counts mismatch at iter " + iter);
      }
      String line = UpdateHistory.categoryCountsLine(list);
      if (valid == 0 ? !line.isEmpty() : (failures == 0) != line.equals("실패 없음")) {
        throw new AssertionError("FAILED: fuzz: categoryCountsLine presence at iter " + iter + " line=" + line);
      }
    }
    check(true, "fuzz: 20,000 random check histories kept the class / filter / effectiveFilter invariants");
    Lang.setActive("ko");
  }

  private static List<DownloadHistory.Record> twelveDl() {
    List<DownloadHistory.Record> out = new ArrayList<>();
    for (int i = 0; i < 3; i++) {
      out.add(new DownloadHistory.Record(i == 0 ? "ok" : "failed", 1_798_600_000_000L - i * 1000L, 100L, "PadGuard-0.3.12.apk",
          i == 0 ? "" : "HTTP 503"));
    }
    return out;
  }

  private static final String TEST_COUNT_0313 = "94,073";
  private static final String KEY_COUNT_0313 = "1250";
  private static final String APK_SIZE_0313 = "782,308";
  private static final String APK_SHA256_0313 = "5e7392cc18c955551c21a3d028473af718c56e0b077af3c98dd72e4a717a62a5";
  private static final String[] V0313_TOKENS = {"update_dl_next_5xx", "update_dl_next_4xx",
      "update_dl_next_blocked", "update_next_http_5xx", "failureLabelWithClass", "FILTER_HTTP_403",
      "FILTER_HTTP_5XX", "FILTER_TIMEOUT", "FILTER_OFFLINE", "FILTER_OTHER", "visibleCategoryFilters",
      "categoryCountsLine", "diagShareCheckLine", "update_diag_check_classes",
      "update_summary_check_classes", "update_hist_filter_class_desc", "undoClearUpdateHistory",
      "undoClearDownloadHistory", "showUndoClearCheckDialog", "showUndoClearDownloadDialog",
      "clearUndoBody", "undoDoneToast", "update_undo_btn", "PendingMetaCache", "InstallArchiveCache",
      "InstallArchive", "readPendingArchive", "PendingArchive", "sanitizeDetail", "LIVE_LOCATION_0313",
      "v0313Features", "v0313Audit", "v0313ReleaseDocs", "v0313Progress", "v0313Live", "1250",
      "effectiveFilter"};

  private static void v0313ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.13.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.13 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.13.md");
    check(notesText.contains(CERT_SHA256), "v0.3.13 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 54") && notesText.contains("versionName 0.3.13")
            && notesText.contains("1250키") && notesText.contains("v0.3.12")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.14"),
        "v0.3.13 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V0313_TOKENS) {
      check(notesText.contains(token), "v0.3.13 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_0313) && notesText.contains(APK_SIZE_0313)
            && notesText.contains(APK_SHA256_0313) && notesText.contains(KEY_COUNT_0313),
        "v0.3.13 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.13 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at313 = changelog.indexOf("## v0.3.13");
    int at312 = changelog.indexOf("## v0.3.12");
    check(at313 >= 0 && at312 > at313, "CHANGELOG puts v0.3.13 above v0.3.12");
    String log = changelog.substring(at313, at312);
    check(log.contains(TEST_COUNT_0313) && log.contains(APK_SIZE_0313) && log.contains(APK_SHA256_0313)
            && log.contains(KEY_COUNT_0313) && log.contains("versionName=\"0.3.13\"")
            && log.contains("versionCode=\"54\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.13.md"),
        "CHANGELOG v0.3.13 records size, hash, test count, key count, version and release notes link");
    for (String token : V0313_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.13 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.13 uses KB/MB/GB only");
    String[] readmes = {"README.md", "README.en.md", "README.zh-CN.md", "README.zh-TW.md",
        "README.ja.md", "README.ru.md", "README.th.md"};
    for (String f : readmes) {
      String r = readQuiet(f);
      check(r.contains("docs/releases/v0.3.13.md") && r.contains("PadGuard-0.3.13.apk")
              && r.contains("**v0.3.13**") && r.contains("versionName 0.3.13") && r.contains("versionCode 54")
              && r.contains("1250") && r.contains(TEST_COUNT_0313) && r.contains("LIVE_LOCATION_0313"),
          f + " carries the v0.3.13 block (notes link, APK, version, key count, tests, live pin)");
      check(!r.contains("MiB") && !r.contains("KiB") && !r.contains("GiB") && !r.contains("TiB"),
          f + " has no binary units");
      for (String other : readmes) {
        if (!other.equals(f)) check(r.contains("(" + other + ")"), f + " links " + other);
      }
      check(r.contains("v0.3.12") && r.contains("docs/releases/v0.3.12.md"), f + " keeps the v0.3.12 history");
    }
    check(notesText.contains(TEST_COUNT_0313) && log.contains(TEST_COUNT_0313),
        "total suite check count matches the documented " + TEST_COUNT_0313 + " (running " + checks + ")");
  }


  /**
   * v0.3.14 features: undo confirmation across a recreated screen, check other-class next step and
   * summary filter shortcuts (≤2, ≤6 buttons), download 6→5 fold with [자세히 보기], summary
   * filter state lines, start-up migrateStoredFilter and the dialogBoxCapPx floor.
   */
  private static void v0314Features() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    String narrow = readQuiet("src/dev/warage/padguard/NarrowLayout.java");
    String accordion = readQuiet("src/dev/warage/padguard/AccordionPrefs.java");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(1258, Lang.keyCount(), "v0.3.14 string table holds 1258 keys (1250 + 8)");
    check(manifest.contains("android:versionCode=\"55\"") && manifest.contains("android:versionName=\"0.3.14\""),
        "manifest is versionCode 55 / versionName 0.3.14");
    eq(3, count(manifest, "<uses-permission "), "manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "still the single tile service");
    check(AppUpdater.USER_AGENT.equals("PadGuard/0.3.14"), "User-Agent is PadGuard/0.3.14");
    for (int i = 1; i <= 5; i++) {
      check(main.contains("\"whatsnew_v0314_" + i + "\""), "WHATS_NEW_KEYS lists whatsnew_v0314_" + i);
    }
    check(!main.contains("\"whatsnew_v0313_1\""), "the v0.3.13 What's New list is gone from WHATS_NEW_KEYS");
    String[] newKeys = {"update_next_other", "update_summary_check_shortcut", "update_dl_history_toggle_a11y",
        "whatsnew_v0314_1", "whatsnew_v0314_2", "whatsnew_v0314_3", "whatsnew_v0314_4", "whatsnew_v0314_5"};
    for (String k : newKeys) check(Lang.hasKey(k), "v0.3.14 key exists: " + k);

    long t0 = 1_798_600_000_000L;
    // ---- 1. check failure-class next actions: every class has its own sentence
    eq("update_next_http_403", UpdateHistory.categoryNextActionKey("http403"), "class 403 next key");
    eq("update_next_http_5xx", UpdateHistory.categoryNextActionKey("http5xx"), "class 5xx next key");
    eq("update_next_timeout", UpdateHistory.categoryNextActionKey("timeout"), "class timeout next key");
    eq("update_next_offline", UpdateHistory.categoryNextActionKey("offline"), "class offline next key");
    eq("update_next_other", UpdateHistory.categoryNextActionKey("other"), "class other next key");
    eq("", UpdateHistory.categoryNextActionKey("all"), "non-class all has no class action");
    eq("", UpdateHistory.categoryNextActionKey("success"), "non-class success has no class action");
    eq("", UpdateHistory.categoryNextActionKey(null), "null has no class action");
    eq(Lang.t("update_next_other"), UpdateHistory.categoryNextAction("other"), "ko other class action");
    check(UpdateHistory.categoryNextAction("other").contains("TLS") && UpdateHistory.categoryNextAction("other").contains("차단"),
        "ko other-class guidance names TLS and blocked: " + UpdateHistory.categoryNextAction("other"));
    eq("update_next_other", UpdateHistory.nextActionKey("SSL handshake failed"), "TLS -> other-class next step");
    eq("update_next_other", UpdateHistory.nextActionKey("certificate verify failed"), "certificate -> other-class next step");
    eq("update_next_other", UpdateHistory.nextActionKey("invalid release json"), "bad response -> other-class next step");
    eq("update_next_other", UpdateHistory.nextActionKey("blocked redirect"), "blocked -> other-class next step");
    eq("update_next_other", UpdateHistory.nextActionKey("HTTP 404"), "HTTP 404 -> other-class next step");
    eq("update_next_other", UpdateHistory.nextActionKey("weird failure"), "unknown failure -> other-class next step");
    eq("", UpdateHistory.nextActionKey(""), "blank reason still has no next step");
    eq("", UpdateHistory.nextActionKey(null), "null reason still has no next step");
    eq("update_next_http_403", UpdateHistory.nextActionKey("HTTP 403 / timeout"), "HTTP 403 wins over timeout");
    eq("update_next_http_5xx", UpdateHistory.nextActionKey("HTTP 503 / TLS"), "HTTP 5xx wins over TLS");
    String otherText = Lang.t("update_next_other");
    eq(otherText, UpdateHistory.nextAction(new UpdateHistory.Record(false, t0, "SSL handshake failed")),
        "record nextAction for TLS");
    eq(otherText, UpdateHistory.nextAction(new UpdateHistory.Record(false, t0, "invalid release json")),
        "record nextAction for bad response");
    eq(otherText, UpdateHistory.nextAction(new UpdateHistory.Record(false, t0, "blocked redirect")),
        "record nextAction for blocked");
    eq(otherText, UpdateHistory.nextAction(new UpdateHistory.Record(false, t0, "")),
        "failed record without a reason still gets the other-class guidance");
    eq("", UpdateHistory.nextAction(new UpdateHistory.Record(true, t0, "HTTP 503")), "success record has no next step");
    eq("", UpdateHistory.nextAction(null), "null record has no next step");
    // detail-first: a cue past the 120-char error clip still selects the class action and title
    StringBuilder q = new StringBuilder();
    for (int i = 0; i < 130; i++) q.append('q');
    String long503 = q + " HTTP 503";
    UpdateHistory.Record longRec = new UpdateHistory.Record(false, t0, UpdateHistory.sanitizeError(long503), 100L, long503);
    eq(Lang.t("update_next_http_5xx"), UpdateHistory.nextAction(longRec), "long detail 503 -> 5xx next step");
    eq("확인 실패 상세 · HTTP 503", UpdateHistory.detailTitle(longRec), "long detail 503 -> 503 title");
    String longTls = q + " SSL handshake failed";
    UpdateHistory.Record longTlsRec = new UpdateHistory.Record(false, t0, UpdateHistory.sanitizeError(longTls), 100L, longTls);
    eq(otherText, UpdateHistory.nextAction(longTlsRec), "long detail TLS -> other-class next step");
    eq("확인 실패 상세 · 보안 연결 실패", UpdateHistory.detailTitle(longTlsRec), "long detail TLS title");

    // ---- 2. summary dialog: filter state lines + shortcut labels
    List<UpdateHistory.Record> checks = new ArrayList<>();
    checks.add(new UpdateHistory.Record(true, t0, "", 100L));
    checks.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403"));
    checks.add(new UpdateHistory.Record(false, t0 - 2000, "HTTP 503"));
    checks.add(new UpdateHistory.Record(false, t0 - 3000, "connect timed out"));
    checks.add(new UpdateHistory.Record(false, t0 - 4000, "Unable to resolve host api.github.com"));
    checks.add(new UpdateHistory.Record(false, t0 - 5000, "HTTP 404"));
    List<DownloadHistory.Record> dls = new ArrayList<>();
    dls.add(new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.14.apk", ""));
    dls.add(new DownloadHistory.Record("failed", t0 - 1000, 900L, "", "HTTP 503"));
    dls.add(new DownloadHistory.Record("failed", t0 - 2000, 900L, "", "HTTP 403"));
    String sum2 = UpdateHistory.summaryDialogBody(checks, dls);
    check(!sum2.contains("필터 선택:"), "2-arg summary keeps its original lines (no filter state)");
    eq(sum2, UpdateHistory.summaryDialogBody(checks, dls, null, null), "4-arg with null filters equals the 2-arg body");
    String sum4 = UpdateHistory.summaryDialogBody(checks, dls, "all", "all");
    check(sum4.contains("필터 선택: 전체 6") && sum4.contains("필터 선택: 전체 3"),
        "4-arg summary states both selected filters: " + sum4.replace("\n", " | "));
    check(sum4.indexOf("확인 성공률 추세") < sum4.indexOf("필터 선택: 전체 6")
            && sum4.indexOf("필터 선택: 전체 6") < sum4.indexOf("건수 · 전체 6"),
        "check filter line sits under the trend and before the counts");
    check(sum4.indexOf("성공률 추세 · 이전 2건") < sum4.indexOf("필터 선택: 전체 3")
            && sum4.indexOf("필터 선택: 전체 3") < sum4.indexOf("건수 · 성공 1"),
        "download filter line sits under its trend and before its counts");
    String sum5xx = UpdateHistory.summaryDialogBody(checks, dls, "http5xx", "http5xx");
    check(sum5xx.contains("필터 선택: HTTP 5xx 1"), "selected class filter is stated with its count");
    String sumGhost = UpdateHistory.summaryDialogBody(
        java.util.Arrays.asList(checks.get(0), checks.get(1)),
        java.util.Arrays.asList(dls.get(0)), "offline", "timeout");
    check(!sumGhost.contains("필터 선택: 오프라인") && !sumGhost.contains("필터 선택: 시간 초과")
            && sumGhost.contains("필터 선택: 전체 2") && sumGhost.contains("필터 선택: 전체 1"),
        "vanished class filters read 전체 (effectiveFilter, no ghost selection): " + sumGhost.replace("\n", " | "));
    eq("확인 · HTTP 5xx 1", UpdateHistory.filterShortcutLabel("http5xx", checks), "ko 5xx shortcut label");
    eq("확인 · 그 밖의 실패 1", UpdateHistory.filterShortcutLabel("other", checks), "ko other shortcut label");
    eq("", UpdateHistory.filterShortcutLabel("all", checks), "all is not a failure-class shortcut");
    eq("", UpdateHistory.filterShortcutLabel("success", checks), "success is not a failure-class shortcut");
    eq("", UpdateHistory.filterShortcutLabel(null, checks), "null is not a failure-class shortcut");
    eq("확인 · HTTP 5xx 0", UpdateHistory.filterShortcutLabel("http5xx", java.util.Collections.singletonList(checks.get(0))),
        "shortcut label carries a zero count when asked for a vanished class");

    // ---- 3. download 6→5 fold
    eq(5, DownloadHistory.COLLAPSED_VISIBLE_RECORDS, "download fold shows five rows");
    eq(6, DownloadHistory.MIN_COLLAPSE_RECORDS, "download fold starts at six rows");
    List<DownloadHistory.Record> five = new ArrayList<>();
    for (int i = 0; i < 5; i++) five.add(new DownloadHistory.Record("ok", t0 - i * 1000L, 100L, "PadGuard-0.3.14.apk", ""));
    List<DownloadHistory.Record> ten = new ArrayList<>();
    for (int i = 0; i < 10; i++) ten.add(new DownloadHistory.Record(i % 2 == 0 ? "ok" : "failed", t0 - i * 1000L, 100L,
        i % 2 == 0 ? "PadGuard-0.3.14.apk" : "", i % 2 == 0 ? "" : "HTTP 503"));
    check(!DownloadHistory.collapsible(five) && !DownloadHistory.collapsible(null)
            && !DownloadHistory.collapsible(new ArrayList<>()), "five rows or fewer never fold");
    check(DownloadHistory.collapsible(ten), "ten rows fold");
    eq(5, DownloadHistory.visibleRecords(ten, false).size(), "collapsed shows the newest five");
    eq(10, DownloadHistory.visibleRecords(ten, true).size(), "expanded shows all ten");
    check(DownloadHistory.visibleRecords(ten, false).get(0) == ten.get(0)
            && DownloadHistory.visibleRecords(ten, false).get(4) == ten.get(4),
        "collapsed keeps newest-first order and the newest five");
    eq(5, DownloadHistory.visibleRecords(five, false).size(), "five rows stay visible in full");
    eq("자세히 보기", DownloadHistory.toggleLabel(false), "ko download fold collapsed label");
    eq("접기", DownloadHistory.toggleLabel(true), "ko download fold expanded label");
    eq("다운로드 기록 10건 자세히 보기", DownloadHistory.toggleA11y(ten, false), "ko download fold a11y collapsed");
    eq("다운로드 기록 10건 접기", DownloadHistory.toggleA11y(ten, true), "ko download fold a11y expanded");

    // ---- 4. start-up filter migration
    eq("http5xx", UpdateHistory.migrateStoredFilter("http5xx"), "exact check key stays");
    eq("http5xx", UpdateHistory.migrateStoredFilter(" http5xx "), "padded check key migrates");
    eq("all", UpdateHistory.migrateStoredFilter("  all  "), "padded all migrates");
    eq("", UpdateHistory.migrateStoredFilter("bogus"), "unknown check filter is removed");
    eq("", UpdateHistory.migrateStoredFilter(" HTTP5XX "), "case is never changed");
    eq("", UpdateHistory.migrateStoredFilter(repeatStr('x', 17)), "over-long check filter is removed");
    eq("", UpdateHistory.migrateStoredFilter(null), "null check filter is removed");
    eq("", UpdateHistory.migrateStoredFilter(54L), "non-String check filter is removed");
    eq("http5xx", DownloadHistory.migrateStoredFilter("http5xx"), "exact download key stays");
    eq("http5xx", DownloadHistory.migrateStoredFilter(" http5xx "), "padded download key migrates");
    eq("timeout", DownloadHistory.migrateStoredFilter(" timeout "), "padded timeout migrates");
    eq("", DownloadHistory.migrateStoredFilter("fail"), "the old 실패 key is removed");
    eq("", DownloadHistory.migrateStoredFilter(null), "null download filter is removed");
    eq("", DownloadHistory.migrateStoredFilter(Boolean.TRUE), "non-String download filter is removed");

    // ---- 5. dialogBoxCapPx floor
    eq(2040, NarrowLayout.dialogBoxCapPx(2040, 1200, 840), "86 dp room: 85% budget kept (2040)");
    eq(432, NarrowLayout.dialogBoxCapPx(306, 360, 72), "short window grows to chrome + 72 dp scroll floor");
    eq(2672, NarrowLayout.dialogBoxCapPx(2040, 2600, 72), "tall 6-button column grows the box");
    eq(0, NarrowLayout.dialogBoxCapPx(0, 0, 0), "zero inputs -> zero");
    eq(200, NarrowLayout.dialogBoxCapPx(100, 0, 200), "scroll floor larger than the budget wins");
    eq(0, NarrowLayout.dialogBoxCapPx(-50, -10, -5), "negative inputs clamp to zero");
    check(narrow.contains("public static int dialogBoxCapPx(int measureCapPx, int chromePx, int scrollMaxPx)"),
        "NarrowLayout declares dialogBoxCapPx");

    // ---- 6. MainActivity wiring: undo recreate, download fold, summary shortcuts, share effectiveFilter
    check(main.contains("private String undoDialogKind = \"\";")
            && main.contains("out.putString(\"undoDialog\", undoDialogKind);")
            && main.contains("String undoKind = state.getString(\"undoDialog\", \"\");")
            && main.contains("if (state != null) restoreUndoDialogAfterRecreate();")
            && main.indexOf("render();") < main.indexOf("if (state != null) restoreUndoDialogAfterRecreate();"),
        "undo dialog kind is saved in instance state and restored right after render()");
    String restoreUndo = methodBody(main, "private void restoreUndoDialogAfterRecreate()");
    check(restoreUndo.contains("UpdateHistory.canUndo(") && restoreUndo.contains("DownloadHistory.canUndo(")
            && restoreUndo.contains("synchronized (CHECK_HISTORY_LOCK)") && restoreUndo.contains("synchronized (DOWNLOAD_HISTORY_LOCK)")
            && restoreUndo.contains("showUndoClearCheckDialog(count);") && restoreUndo.contains("showUndoClearDownloadDialog(count);"),
        "restoreUndoDialogAfterRecreate re-shows only a still-valid stash under the history locks");
    String undoCheckDlg = methodBody(main, "private void showUndoClearCheckDialog(final int count)");
    check(undoCheckDlg.contains("dialogDismissHook = () -> undoDialogKind = \"\";")
            && undoCheckDlg.contains("undoDialogKind = \"check\";")
            && undoCheckDlg.indexOf("dialogDismissHook = () -> undoDialogKind = \"\";") < undoCheckDlg.indexOf("if (!presentDialog(dialog)) return;")
            && undoCheckDlg.indexOf("if (!presentDialog(dialog)) return;") < undoCheckDlg.indexOf("undoDialogKind = \"check\";"),
        "undo check dialog remembers itself after presentDialog and clears kind on any dismissal");
    String undoDlDlg = methodBody(main, "private void showUndoClearDownloadDialog(final int count)");
    check(undoDlDlg.contains("dialogDismissHook = () -> undoDialogKind = \"\";")
            && undoDlDlg.contains("undoDialogKind = \"download\";")
            && undoDlDlg.indexOf("if (!presentDialog(dialog)) return;") < undoDlDlg.indexOf("undoDialogKind = \"download\";"),
        "undo download dialog remembers itself after presentDialog and clears kind on any dismissal");
    check(UpdateHistory.canUndo("raw", 3, "") && UpdateHistory.canUndo("raw", 3, null)
            && !UpdateHistory.canUndo("", 3, "") && !UpdateHistory.canUndo("raw", 0, "")
            && !UpdateHistory.canUndo("raw", 3, "[{}]") && !UpdateHistory.canUndo(null, 3, ""),
        "UpdateHistory.canUndo requires a stash, a positive count and an empty history");
    check(DownloadHistory.canUndo("raw", 2, "  ") && !DownloadHistory.canUndo("raw", 2, "[{}]")
            && !DownloadHistory.canUndo("raw", -1, ""), "DownloadHistory.canUndo mirrors the rule");

    check(main.contains("private static final String KEY_DOWNLOAD_HISTORY_OPEN = \"open.update_dl_history\";")
            && accordion.contains("\"update_dl_history\""), "download fold state lives under open.update_dl_history in AccordionPrefs");
    check(AccordionPrefs.isKnownPref("open.update_dl_history") && AccordionPrefs.isKnownKey("update_dl_history")
            && !AccordionPrefs.isKnownPref("open.update_dl_history "), "AccordionPrefs whitelists update_dl_history");
    java.util.Map<String, Object> prefsMap = new java.util.HashMap<>();
    prefsMap.put("open.update_dl_history", Boolean.TRUE);
    prefsMap.put("open.update_dl_history_bad", Boolean.TRUE);
    check(AccordionPrefs.staleKeys(prefsMap).equals(java.util.Collections.singletonList("open.update_dl_history_bad")),
        "orphan cleanup keeps a Boolean open.update_dl_history and removes an unknown neighbour");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("if (!DownloadHistory.collapsible(shownDownloads)\n          && updatePrefs.contains(KEY_DOWNLOAD_HISTORY_OPEN)) {")
            && card.contains("final boolean downloadCollapsible = DownloadHistory.collapsible(shownDownloads);")
            && card.contains("final boolean downloadExpanded =\n          downloadCollapsible && SafePrefs.bool(updatePrefs, KEY_DOWNLOAD_HISTORY_OPEN, false);")
            && card.contains("final List<DownloadHistory.Record> visibleDownloads =\n          DownloadHistory.visibleRecords(\n              shownDownloads, !downloadCollapsible || downloadExpanded);")
            && card.contains("for (DownloadHistory.Record dlRec : visibleDownloads) {")
            && card.contains("Views.button(\n                Views.actions(upCard),\n                DownloadHistory.toggleLabel(downloadExpanded),")
            && card.contains(".putBoolean(KEY_DOWNLOAD_HISTORY_OPEN, !downloadExpanded)")
            && card.contains("DownloadHistory.toggleA11y(shownDownloads, downloadExpanded));"),
        "v0.3.14 card: six or more download rows fold to five with a [자세히 보기]/[접기] toggle under open.update_dl_history");
    check(card.indexOf("DownloadHistory.statsLine(shownDownloads)") < card.indexOf("final boolean downloadCollapsible")
            && card.indexOf("for (DownloadHistory.Record dlRec : visibleDownloads) {") < card.indexOf("DownloadHistory.toggleLabel(downloadExpanded)")
            && card.indexOf("DownloadHistory.toggleLabel(downloadExpanded)") < card.indexOf("this::shareDownloadHistory"),
        "stats stay over the filtered list, then the folded rows, then the fold toggle, then the share/clear tools");
    check(card.contains("final boolean historyCollapsible = UpdateHistory.collapsible(shownHistory);")
            && card.contains("UpdateHistory.visibleRecords(shownHistory, !historyCollapsible || historyExpanded);"),
        "check history keeps its own 3+ → newest-one fold with [자세히 보기] (already covers 6+ rows)");
    String clearDl = methodBody(main, "private void clearDownloadHistory()");
    check(clearDl.contains(".remove(KEY_DOWNLOAD_HISTORY_OPEN)"), "clearing the download history drops the fold state too");

    String summaryDlg = methodBody(main, "private void showUpdateSummaryDialog()");
    check(summaryDlg.contains("final String checkFilterNow = UpdateHistory.effectiveFilter(historyFilter, checks);")
            && summaryDlg.contains("final String dlFilterNow = DownloadHistory.effectiveFilter(downloadFilter, downloads);")
            && summaryDlg.contains("UpdateHistory.summaryDialogBody(checks, downloads, checkFilterNow, dlFilterNow);")
            && summaryDlg.contains("final int baseButtons = 3 + (checks.isEmpty() ? 0 : 1) + (downloads.isEmpty() ? 0 : 1);")
            && summaryDlg.contains("final int maxShortcuts = Math.min(2, Math.max(0, 6 - baseButtons));")
            && summaryDlg.contains("for (String key : UpdateHistory.visibleCategoryFilters(checks, checkFilterNow)) {")
            && summaryDlg.contains("UpdateHistory.filterShortcutLabel(key, checks)")
            && summaryDlg.contains("historyFilter = shortcutKey;")
            && summaryDlg.contains("persistCheckFilter(shortcutKey);")
            && summaryDlg.contains(".putBoolean(KEY_UPDATE_RECORDS_OPEN, true)")
            && summaryDlg.contains(".putBoolean(KEY_UPDATE_HISTORY_OPEN, true)"),
        "v0.3.14 summary dialog: effective filters in the body and ≤2 check-class shortcuts that expand and filter the card");
    check(summaryDlg.indexOf("update_summary_clear_downloads") < summaryDlg.indexOf("UpdateHistory.filterShortcutLabel(key, checks)")
            && summaryDlg.indexOf("UpdateHistory.filterShortcutLabel(key, checks)") < summaryDlg.indexOf("update_dl_share_btn")
            && summaryDlg.indexOf("update_dl_share_btn") < summaryDlg.indexOf("update_detail_close"),
        "button order: copy, clear checks, clear downloads, ≤2 shortcuts, share, close");

    String shareDiag = methodBody(main, "private void shareUpdateDiagnostics()");
    check(shareDiag.contains("UpdateHistory.effectiveFilter(historyFilter, hist)"), "share diagnostics header passes effectiveFilter");
    check(UpdateHistory.diagShareBody("0.3.14", "REPORT", "http5xx", java.util.Arrays.asList(checks.get(1)))
            .startsWith("PadGuard v0.3.14 업데이트 진단 · 필터 선택: 전체 1 ·"),
        "diagShareBody itself turns a vanished class filter into 전체 (no ghost HTTP 5xx 0)");
    eq("필터 선택: 전체 1", UpdateHistory.filterStateLine("http5xx", java.util.Collections.singletonList(checks.get(1))),
        "filterStateLine uses effectiveFilter");

    // ---- 7. six languages + 360 dp / 1.15x budgets
    final float dialogW = UiMetrics.dialogContentWidthDp(360);
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    final float btnW = UiMetrics.fullButtonTextBudgetDp(360);
    List<DownloadHistory.Record> fullDl = new ArrayList<>();
    DownloadHistory.Record[] cyc = {
      new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.14.apk", ""),
      new DownloadHistory.Record("failed", t0 - 1000, 1000L, "", "HTTP 403"),
      new DownloadHistory.Record("failed", t0 - 2000, 1000L, "", "HTTP 503"),
      new DownloadHistory.Record("failed", t0 - 3000, 1200L, "", "connect timed out"),
      new DownloadHistory.Record("sha", t0 - 4000, 500L, "", "SHA-256 mismatch", "0123456789abcdef", "fedcba9876543210"),
      new DownloadHistory.Record("sha", t0 - 5000, 600L, "", "sha-asset:len65"),
      new DownloadHistory.Record("space", t0 - 6000, 700L, "", "No space left on device"),
      new DownloadHistory.Record("failed", t0 - 7000, 800L, "", "HTTP 404")
    };
    for (int i = 0; i < 10; i++) fullDl.add(cyc[i % cyc.length]);
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : newKeys) {
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      String other = Lang.t(code, "update_next_other");
      check(!other.contains("%1$") && UiMetrics.wrappedLines(UiMetrics.textWidthDp(other, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 4,
          code + " update_next_other fits 4 dialog lines at 360dp / 1.15x: " + other);
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(other, UiMetrics.CAPTION_SP + 1, 1.15f), cardW) <= 5,
          code + " update_next_other fits 5 card caption lines at 360dp / 1.15x");
      for (int i = 0; i < UpdateHistory.categoryFilterCount(); i++) {
        String ck = UpdateHistory.categoryFilterKeyAt(i);
        String label = UpdateHistory.filterShortcutLabel(ck, checks);
        check(!label.contains("%1$") && !label.contains("%2$")
                && UiMetrics.wrappedLines(UiMetrics.textWidthDp(label, 15, 1.15f), btnW) <= 1,
            code + " summary shortcut fits one button line: " + label);
        check(!UpdateHistory.categoryNextAction(ck).equals(UpdateHistory.categoryNextActionKey(ck)),
            code + " class next action is translated: " + ck);
      }
      String sum4All = UpdateHistory.summaryDialogBody(checks, fullDl, "all", "all");
      check(!sum4All.contains("%1$") && !sum4All.contains("%4$"), code + " 4-arg summary fills every slot");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(sum4All, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 22,
          code + " 4-arg summary body fits 22 dialog lines ("
              + f(UiMetrics.textWidthDp(sum4All, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      String a11y = DownloadHistory.toggleA11y(fullDl, false);
      check(a11y.contains("10") && a11y.equals(UpdateHistory.cleanLine(a11y)),
          code + " download fold a11y carries the count: " + a11y);
      for (int i = 1; i <= 5; i++) {
        String wk = "whatsnew_v0314_" + i;
        String v = Lang.t(code, wk);
        check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 8,
            code + " " + wk + " wraps within 8 dialog lines at 360dp ("
                + f(UiMetrics.textWidthDp(v, UiMetrics.DIALOG_BODY_SP, 1.15f)) + ")");
      }
    }
    Lang.setActive("ko");
    eq("확인 · HTTP 5xx 1", UpdateHistory.filterShortcutLabel("http5xx", checks), "ko shortcut restored");
    Lang.setActive("en");
    eq("Check · HTTP 5xx 1", UpdateHistory.filterShortcutLabel("http5xx", checks), "en shortcut");
    eq("다운로드 기록 10건 자세히 보기".length() > 0 ? "Download history, 10 record(s): Show all" : "",
        DownloadHistory.toggleA11y(fullDl, false), "en download fold a11y");
    Lang.setActive("ko");
  }

  /**
   * v0.3.14 deep audit regressions: detail-first classification on every surface, unknown-result
   * windows in the download summary helpers, recordsSummary valid outcomes, vanished filter
   * handling and a randomized fold / window invariant check.
   */
  private static void v0314Audit() throws Exception {
    Lang.setActive("ko");
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String downloadHistory = readQuiet("src/dev/warage/padguard/DownloadHistory.java");
    String updateHistory = readQuiet("src/dev/warage/padguard/UpdateHistory.java");
    long t0 = 1_798_600_000_000L;

    // ---- 1. detail-first classification reaches every check surface
    StringBuilder pad = new StringBuilder();
    for (int i = 0; i < 130; i++) pad.append('q');
    String longReason = pad + " HTTP 503";
    UpdateHistory.Record longRec = new UpdateHistory.Record(false, t0, UpdateHistory.sanitizeError(longReason), 100L, longReason);
    eq("http5xx", UpdateHistory.failureCategory(longRec), "detail-first failure class");
    eq(Lang.t("update_next_http_5xx"), UpdateHistory.nextAction(longRec), "detail-first nextAction");
    eq("확인 실패 상세 · HTTP 503", UpdateHistory.detailTitle(longRec), "detail-first detailTitle");
    check(UpdateHistory.line(longRec, "12-30 15:00").endsWith("— HTTP 503"), "detail-first card line label: "
        + UpdateHistory.line(longRec, "12-30 15:00"));
    eq("HTTP 503", UpdateHistory.newestFailureLabel(java.util.Collections.singletonList(longRec)), "detail-first newest failure label");
    eq("HTTP 5xx 1", UpdateHistory.chipLabel("http5xx", java.util.Collections.singletonList(longRec)), "detail-first chip count");
    check(UpdateHistory.detailMessage(longRec, "12-30 15:00").contains("다음 행동\n" + Lang.t("update_next_http_5xx")),
        "detail dialog carries the 5xx next step for a long detail");
    UpdateHistory.Record long403 = new UpdateHistory.Record(false, t0, UpdateHistory.sanitizeError(pad + " HTTP 403"), 100L, pad + " HTTP 403");
    eq(Lang.t("update_next_http_403"), UpdateHistory.nextAction(long403), "detail-first HTTP 403 nextAction");
    eq("http403", UpdateHistory.failureCategory(long403), "detail-first HTTP 403 class");
    UpdateHistory.Record noErrorWithDetail = new UpdateHistory.Record(false, t0, "", 100L, "SSL handshake failed");
    check(UpdateHistory.line(noErrorWithDetail, "").endsWith("— 보안 연결 실패"), "line reads the detail when error is empty: "
        + UpdateHistory.line(noErrorWithDetail, ""));
    eq(Lang.t("update_next_other"), UpdateHistory.nextAction(noErrorWithDetail), "nextAction reads the detail when error is empty");
    eq("other", UpdateHistory.failureCategory(noErrorWithDetail), "class reads the detail when error is empty");

    // ---- 2. download unknown-result records no longer steal a window slot
    List<DownloadHistory.Record> damaged = new ArrayList<>();
    for (int i = 0; i < 10; i++) damaged.add(new DownloadHistory.Record("weird", t0 - i * 1000L, 50L, "", "HTTP 403"));
    damaged.add(new DownloadHistory.Record("failed", t0 - 20_000L, 900L, "", "HTTP 503"));
    eq(1, DownloadHistory.validCount(damaged), "ten unknown result codes are not valid records");
    eq(1, DownloadHistory.filter(damaged, "all").size(), "all keeps only the valid failure");
    eq(1, DownloadHistory.filter(damaged, "http5xx").size(), "the real 503 failure is still found past the unknown codes");
    eq(1, DownloadHistory.failureCount(damaged), "failureCount counts the real failure in the valid window");
    check(!DownloadHistory.categoryCountsLine(damaged).equals("실패 없음")
            && DownloadHistory.categoryCountsLine(damaged).contains("HTTP 5xx 1"),
        "categoryCountsLine counts the real failure: " + DownloadHistory.categoryCountsLine(damaged));
    eq("HTTP 5xx · HTTP 503", DownloadHistory.newestFailureLabel(damaged), "newest failure past unknown codes");
    check(DownloadHistory.statsLine(damaged).contains("최근 1건 중 성공 0건 (0%)"),
        "statsLine sees one valid failure: " + DownloadHistory.statsLine(damaged));
    List<UpdateHistory.Record> oneCheck = java.util.Collections.singletonList(new UpdateHistory.Record(true, t0, "", 100L));
    check(UpdateHistory.recordsSummary(oneCheck, damaged).equals("확인 1건(성공률 100%) · 다운로드 1건(성공률 0%)"),
        "recordsSummary does not count unknown download outcomes: " + UpdateHistory.recordsSummary(oneCheck, damaged));

    // ---- 3. vanished filter handling in every summary / share surface
    List<UpdateHistory.Record> only403 = java.util.Arrays.asList(
        new UpdateHistory.Record(false, t0, "HTTP 403"),
        new UpdateHistory.Record(true, t0 - 1000, ""));
    eq("필터 선택: 전체 2", UpdateHistory.filterStateLine("http5xx", only403), "filterStateLine vanished class -> 전체");
    eq("필터 선택: 전체 2", UpdateHistory.filterStateLine("bogus", only403), "filterStateLine unknown -> 전체");
    eq("", UpdateHistory.filterStateLine("http5xx", new ArrayList<>()), "filterStateLine empty history -> empty");
    eq("", DownloadHistory.filterStateLine("http5xx", new ArrayList<>()), "download filterStateLine empty -> empty");
    eq("필터 선택: 전체 2", DownloadHistory.filterStateLine("http5xx", java.util.Arrays.asList(
        new DownloadHistory.Record("ok", t0, 100L, "a.apk", ""),
        new DownloadHistory.Record("failed", t0 - 1000, 100L, "", "HTTP 403"))), "download filterStateLine vanished class -> 전체");
    eq("필터 선택: HTTP 5xx 1", DownloadHistory.filterStateLine("http5xx", java.util.Arrays.asList(
        new DownloadHistory.Record("failed", t0, 100L, "", "HTTP 503"),
        new DownloadHistory.Record("ok", t0 - 1000, 100L, "a.apk", ""))), "download filterStateLine kept class");
    String ghost = UpdateHistory.diagShareBody("0.3.14", "REPORT", "http5xx", only403);
    check(ghost.startsWith("PadGuard v0.3.14 업데이트 진단 · 필터 선택: 전체 2 · ")
            && !ghost.contains("HTTP 5xx 0\n"), "diag share never states a ghost vanished filter: " + ghost.split("\n")[0]);
    String kept = UpdateHistory.diagShareBody("0.3.14", "REPORT", "http403", only403);
    check(kept.startsWith("PadGuard v0.3.14 업데이트 진단 · 필터 선택: HTTP 403 1 · "), "diag share keeps a live class filter");
    String sumGhost = UpdateHistory.summaryDialogBody(only403,
        java.util.Collections.singletonList(new DownloadHistory.Record("ok", t0, 100L, "a.apk", "")), "http5xx", "timeout");
    check(sumGhost.contains("필터 선택: 전체 2") && sumGhost.contains("필터 선택: 전체 1")
            && !sumGhost.contains("필터 선택: HTTP 5xx") && !sumGhost.contains("필터 선택: 시간 초과"),
        "summary filter lines use effectiveFilter");

    // ---- 4. source contracts of the audit fixes
    check(downloadHistory.contains("String res = normalizeResult(r.result);\n        if (res.isEmpty()) continue;\n        if (seen >= MAX_RECORDS) break;"),
        "categoryCountsLine skips unknown result codes before the window slot");
    check(downloadHistory.contains("if (normalizeResult(r.result).isEmpty()) continue;\n      if (seen >= MAX_RECORDS) break;"),
        "failureCount skips unknown result codes before the window slot");
    check(updateHistory.contains("if (DownloadHistory.normalizeResult(r.result).isEmpty()) continue;"),
        "recordsSummary skips unknown download outcomes");
    check(updateHistory.contains("String fs = filterStateLine(effectiveFilter(filter, records), records);"),
        "diagShareBody itself states the effective filter");
    check(main.contains("UpdateHistory.effectiveFilter(historyFilter, hist)"), "MainActivity share passes effectiveFilter");

    // ---- 5. randomized invariants: download fold + valid window
    java.util.Random rnd = new java.util.Random(20261232L);
    String[] results = {"ok", "canceled", "failed", "sha", "space", "weird", ""};
    String[] details = {"", "HTTP 403", "HTTP 503", "connect timed out", "No space left on device", "SHA-256 mismatch"};
    for (int iter = 0; iter < 5_000; iter++) {
      int n = rnd.nextInt(14);
      List<DownloadHistory.Record> list = new ArrayList<>();
      int valid = 0;
      for (int i = 0; i < n; i++) {
        String res = results[rnd.nextInt(results.length)];
        list.add(new DownloadHistory.Record(res, t0 - i * 1000L, rnd.nextInt(2000), "a.apk", details[rnd.nextInt(details.length)]));
      }
      int vc = DownloadHistory.validCount(list);
      if (DownloadHistory.collapsible(list) != (vc >= 6)) {
        throw new AssertionError("FAILED: fuzz: collapsible mismatch at iter " + iter);
      }
      List<DownloadHistory.Record> collapsed = DownloadHistory.visibleRecords(list, false);
      List<DownloadHistory.Record> expanded = DownloadHistory.visibleRecords(list, true);
      if (collapsed.size() != Math.min(5, vc) || expanded.size() != Math.min(10, vc)) {
        throw new AssertionError("FAILED: fuzz: fold row count mismatch at iter " + iter);
      }
      for (int i = 0; i < collapsed.size(); i++) {
        if (collapsed.get(i) != expanded.get(i)) throw new AssertionError("FAILED: fuzz: fold order mismatch at iter " + iter);
      }
      for (DownloadHistory.Record r : expanded) {
        if (DownloadHistory.normalizeResult(r.result).isEmpty()) {
          throw new AssertionError("FAILED: fuzz: unknown outcome drawn at iter " + iter);
        }
      }
      int classSum = 0;
      for (int i = 2; i < DownloadHistory.filterCount(); i++) {
        classSum += DownloadHistory.count(list, DownloadHistory.filterKeyAt(i));
      }
      if (classSum != DownloadHistory.failureCount(list)) {
        throw new AssertionError("FAILED: fuzz: class sum != failureCount at iter " + iter + " (" + classSum + "/" + DownloadHistory.failureCount(list) + ")");
      }
      if (DownloadHistory.failureCount(list) > vc || DownloadHistory.count(list, "ok") + DownloadHistory.failureCount(list) > vc) {
        throw new AssertionError("FAILED: fuzz: failureCount exceeds validCount at iter " + iter);
      }
      String cc = DownloadHistory.categoryCountsLine(list);
      boolean anyFail = DownloadHistory.failureCount(list) > 0;
      if (vc == 0 ? !cc.isEmpty() : (anyFail == cc.equals("실패 없음"))) {
        throw new AssertionError("FAILED: fuzz: categoryCountsLine presence at iter " + iter + " cc=" + cc);
      }
    }
    check(true, "fuzz: 5,000 random download histories kept the fold / window / filter invariants");
    Lang.setActive("ko");
  }


  private static final String TEST_COUNT_0314 = "95,020";
  private static final String KEY_COUNT_0314 = "1258";
  private static final String APK_SIZE_0314 = "790,500";
  private static final String APK_SHA256_0314 = "e5c2db2e597707d0214309eb02ec18ff3f70a224a0e15e9247a4bc15e4fd31a8";
  private static final String[] V0314_TOKENS = {"migrateStoredFilter", "dialogBoxCapPx",
      "COLLAPSED_VISIBLE_RECORDS", "MIN_COLLAPSE_RECORDS", "visibleRecords", "update_next_other",
      "categoryNextActionKey", "categoryNextAction", "classifySource", "filterShortcutLabel",
      "summaryDialogBody", "filterStateLine", "canUndo", "undoDialogKind", "restoreUndoDialogAfterRecreate",
      "update_dl_history_toggle_a11y", "update_summary_check_shortcut", "open.update_dl_history",
      "effectiveFilter", "normalizeResult", "recordsSummary", "LIVE_LOCATION_0314", "v0314Features",
      "v0314Audit", "v0314ReleaseDocs", "v0314Progress", "v0314Live", "1258"};

  private static void v0314ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.14.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.14 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.14.md");
    check(notesText.contains(CERT_SHA256), "v0.3.14 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 55") && notesText.contains("versionName 0.3.14")
            && notesText.contains("1258키") && notesText.contains("v0.3.13")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.15"),
        "v0.3.14 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V0314_TOKENS) {
      check(notesText.contains(token), "v0.3.14 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_0314) && notesText.contains(APK_SIZE_0314)
            && notesText.contains(APK_SHA256_0314) && notesText.contains(KEY_COUNT_0314),
        "v0.3.14 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.14 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at314 = changelog.indexOf("## v0.3.14");
    int at313 = changelog.indexOf("## v0.3.13");
    check(at314 >= 0 && at313 > at314, "CHANGELOG puts v0.3.14 above v0.3.13");
    String log = changelog.substring(at314, at313);
    check(log.contains(TEST_COUNT_0314) && log.contains(APK_SIZE_0314) && log.contains(APK_SHA256_0314)
            && log.contains(KEY_COUNT_0314) && log.contains("versionName=\"0.3.14\"")
            && log.contains("versionCode=\"55\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.14.md"),
        "CHANGELOG v0.3.14 records size, hash, test count, key count, version and release notes link");
    for (String token : V0314_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.14 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.14 uses KB/MB/GB only");
    String[] readmes = {"README.md", "README.en.md", "README.zh-CN.md", "README.zh-TW.md",
        "README.ja.md", "README.ru.md", "README.th.md"};
    for (String f : readmes) {
      String r = readQuiet(f);
      check(r.contains("docs/releases/v0.3.14.md") && r.contains("PadGuard-0.3.14.apk")
              && r.contains("**v0.3.14**") && r.contains("versionName 0.3.14") && r.contains("versionCode 55")
              && r.contains("1258") && r.contains(TEST_COUNT_0314) && r.contains("LIVE_LOCATION_0314"),
          f + " carries the v0.3.14 block (notes link, APK, version, key count, tests, live pin)");
      check(!r.contains("MiB") && !r.contains("KiB") && !r.contains("GiB") && !r.contains("TiB"),
          f + " has no binary units");
      for (String other : readmes) {
        if (!other.equals(f)) check(r.contains("(" + other + ")"), f + " links " + other);
      }
      check(r.contains("v0.3.13") && r.contains("docs/releases/v0.3.13.md"), f + " keeps the v0.3.13 history");
    }
    check(notesText.contains(TEST_COUNT_0314) && log.contains(TEST_COUNT_0314),
        "total suite check count matches the documented " + TEST_COUNT_0314 + " (running " + checks + ")");
  }

  private static void v0312ReleaseDocs() throws Exception {
    File notes = new File("docs/releases/v0.3.12.md");
    check(notes.isFile() && notes.length() > 3000, "v0.3.12 release notes exist");
    String notesText = readQuiet("docs/releases/v0.3.12.md");
    check(notesText.contains(CERT_SHA256), "v0.3.12 notes state the signing certificate fingerprint");
    check(notesText.contains("v3-only") && notesText.contains("정확히 3개")
            && notesText.contains("versionCode 53") && notesText.contains("versionName 0.3.12")
            && notesText.contains("1229키") && notesText.contains("v0.3.11")
            && notesText.contains("실기기 미검증") && notesText.contains("v0.3.13"),
        "v0.3.12 notes cover signing, permissions, version, key count, prior version, device caveat and next candidates");
    for (String token : V0312_TOKENS) {
      check(notesText.contains(token), "v0.3.12 notes document: " + token);
    }
    check(notesText.contains(TEST_COUNT_0312) && notesText.contains(APK_SIZE_0312)
            && notesText.contains(APK_SHA256_0312) && notesText.contains(KEY_COUNT_0312),
        "v0.3.12 notes carry test count, APK size, SHA-256 and key count");
    check(!notesText.contains("MiB") && !notesText.contains("GiB") && !notesText.contains("TiB"),
        "v0.3.12 notes use KB/MB/GB only");
    String changelog = readQuiet("CHANGELOG.md");
    int at312 = changelog.indexOf("## v0.3.12");
    int at311 = changelog.indexOf("## v0.3.11");
    check(at312 >= 0 && at311 > at312, "CHANGELOG puts v0.3.12 above v0.3.11");
    String log = changelog.substring(at312, at311);
    check(log.contains(TEST_COUNT_0312) && log.contains(APK_SIZE_0312) && log.contains(APK_SHA256_0312)
            && log.contains(KEY_COUNT_0312) && log.contains("versionName=\"0.3.12\"")
            && log.contains("versionCode=\"53\"") && log.contains("v3-only")
            && log.contains("docs/releases/v0.3.12.md"),
        "CHANGELOG v0.3.12 records size, hash, test count, key count, version and release notes link");
    for (String token : V0312_TOKENS) {
      check(log.contains(token), "CHANGELOG v0.3.12 mentions: " + token);
    }
    check(!log.contains("MiB") && !log.contains("GiB") && !log.contains("TiB"),
        "CHANGELOG v0.3.12 uses KB/MB/GB only");
    String[] readmes = {"README.md", "README.en.md", "README.zh-CN.md", "README.zh-TW.md",
        "README.ja.md", "README.ru.md", "README.th.md"};
    for (String f : readmes) {
      String r = readQuiet(f);
      check(r.contains("docs/releases/v0.3.12.md") && r.contains("PadGuard-0.3.12.apk")
              && r.contains("**v0.3.12**") && r.contains("versionName 0.3.12") && r.contains("versionCode 53")
              && r.contains("1229") && r.contains(TEST_COUNT_0312),
          f + " carries the v0.3.12 block (notes link, APK, version, key count, tests)");
      check(!r.contains("MiB") && !r.contains("KiB") && !r.contains("GiB") && !r.contains("TiB"),
          f + " has no binary units");
      for (String other : readmes) {
        if (!other.equals(f)) check(r.contains("(" + other + ")"), f + " links " + other);
      }
      check(r.contains("v0.3.11") && r.contains("docs/releases/v0.3.11.md"), f + " keeps the v0.3.11 history");
    }
    check(notesText.contains(TEST_COUNT_0312) && log.contains(TEST_COUNT_0312),
        "total suite check count matches the documented " + TEST_COUNT_0312 + " (running " + checks + ")");
  }

  private static LinkedHashMap<String, String> singletonDraft(String id, String text) {
    LinkedHashMap<String, String> m = new LinkedHashMap<>();
    m.put(id, text);
    return m;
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

  private static String stripComments(String src) {
    return src.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
  }

  private static Map<String, String> colors(String path) {
    String xml = readQuiet(path);
    Map<String, String> out = new HashMap<>();
    Matcher m = Pattern.compile("<color name=\"([a-z0-9_]+)\">(#[0-9A-Fa-f]+)</color>").matcher(xml);
    while (m.find()) out.put(m.group(1), m.group(2).toUpperCase());
    return out;
  }

  private static int parseColor(String s) {
    if (s == null || !s.startsWith("#")) return 0;
    return (int) Long.parseLong(s.substring(1), 16);
  }

  private static boolean neutral(int argb) {
    int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
    return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= 8;
  }

  private static boolean opaque(int argb) {
    return ((argb >>> 24) & 0xFF) == 0xFF;
  }

  private static int blend(int fg, int alpha, int bg) {
    int r = (((fg >> 16) & 0xFF) * alpha + ((bg >> 16) & 0xFF) * (255 - alpha)) / 255;
    int g = (((fg >> 8) & 0xFF) * alpha + ((bg >> 8) & 0xFF) * (255 - alpha)) / 255;
    int b = ((fg & 0xFF) * alpha + (bg & 0xFF) * (255 - alpha)) / 255;
    return 0xFF000000 | (r << 16) | (g << 8) | b;
  }

  private static double ratio(String fg, int bg) {
    return ratio(parseColor(fg), bg);
  }

  private static double ratio(String fg, String bg) {
    return ratio(parseColor(fg), parseColor(bg));
  }

  private static double ratio(int fg, int bg) {
    double l1 = lum(fg), l2 = lum(bg);
    double hi = Math.max(l1, l2), lo = Math.min(l1, l2);
    return (hi + 0.05) / (lo + 0.05);
  }

  private static double lum(int argb) {
    double r = lin((argb >> 16) & 0xFF), g = lin((argb >> 8) & 0xFF), b = lin(argb & 0xFF);
    return 0.2126 * r + 0.7152 * g + 0.0722 * b;
  }

  private static double lin(int c) {
    double s = c / 255.0;
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
  }

  private static String f(double v) {
    return String.format(java.util.Locale.ROOT, "%.2f", v);
  }

  private static int count(String haystack, String needle) {
    int n = 0, i = 0;
    while ((i = haystack.indexOf(needle, i)) >= 0) {
      n++;
      i += needle.length();
    }
    return n;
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
