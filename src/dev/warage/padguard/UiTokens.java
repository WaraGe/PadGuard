// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.3 monochrome design tokens + reels 1·2 nine-formula rules (pure Java).
package dev.warage.padguard;

/**
 * PadGuard v0.2.3 — 순수 Java 디자인 토큰. 외부 라이브러리 0, Android 의존 0.
 *
 * <p>순수 {@code #FFFFFF} / {@code #000000} 캔버스 위에 <b>단색 표면 단차</b>만 쓴다. 그라데이션은
 * 0%다(어떤 셰이더 · 그라데이션 · 장식 오브도 그리지 않는다).
 *
 * <h3>릴스 1탄 4대 공식</h3>
 * <ol>
 *   <li><b>동심원 모서리</b>: 안쪽 = 바깥 − 패딩 ({@link #concentric(int, int)}). 탭 바 28 − 4 = 24,
 *       카드 24 − 12 = 12, 버튼 16 − 4 = 12, 세그먼트 20 − 4 = 16.
 *   <li><b>그림자 1~2단계</b>: 플랫 카드 0dp(헤어라인만) · 플로팅 탭 바 4dp 두 단계만.
 *   <li><b>강조색은 핵심 CTA 1곳만</b>: {@link #accentRoleAllowed(String)}가 허용하는 역할(TAB_PILL ·
 *       PRIMARY_CTA)만 {@code op_primary} 강조색을 쓰고 나머지는 무채색 텍스트 · 표면 · 헤어라인.
 *   <li><b>아이콘 1세트 통일</b>: 탭 · 헤더 · 카드 아이콘 모두 같은 16/20/22dp 선 아이콘 세트.
 * </ol>
 *
 * <h3>릴스 2탄 여백 5대 공식</h3>
 * <ol>
 *   <li><b>여백은 8 · 16 · 24dp만</b> ({@link #isSpacingDp(int)}).
 *   <li><b>같은 묶음 8dp · 묶음 사이 24dp</b> ({@link #ITEM_GAP_DP} · {@link #SECTION_GAP_DP}).
 *   <li><b>왼쪽 시작선 하나</b>: 화면 좌우 여백 16dp · 카드 내부 16dp로 모든 블록이 같은 시작선을 쓴다
 *       ({@link #PAGE_SIDE_DP} · {@link #CARD_PAD_DP}).
 *   <li><b>버튼 터치 영역 최소 48×48dp</b> ({@link #MIN_TOUCH_DP}).
 *   <li><b>인접 버튼 사이 최소 8dp</b> ({@link #MIN_BUTTON_GAP_DP}).
 * </ol>
 *
 * <p>유리 질감은 3단계 폴백({@link #glassTier(int, boolean, boolean)})이고 어느 단계에서도
 * 그라데이션 없이 <b>단색</b> 채움 + 1dp 헤어라인만 그린다.
 */
public final class UiTokens {
  private UiTokens() {}

  // ---------------------------------------------------------------- canvas / surface / hairline
  /** 순수 라이트 캔버스 — v0.2.3부터 #FFFFFF. */
  public static final int LIGHT_CANVAS = 0xFFFFFFFF;
  /** 순수 다크 캔버스 — v0.2.3부터 #000000. */
  public static final int DARK_CANVAS = 0xFF000000;
  /** 라이트 표면 단차 — 캔버스 위에 얹는 단색 카드 표면. */
  public static final int LIGHT_SURFACE = 0xFFF5F6F8;
  /** 다크 표면 단차. */
  public static final int DARK_SURFACE = 0xFF141414;
  /** 라이트 1dp 헤어라인. */
  public static final int LIGHT_HAIRLINE = 0xFFE8EAED;
  /** 다크 1dp 헤어라인. */
  public static final int DARK_HAIRLINE = 0xFF262626;

  // ---------------------------------------------------------------- spacing (reels 2 metrics)
  /** 같은 묶음 안쪽 간격 8dp. */
  public static final int SPACE_SMALL_DP = 8;
  /** 한 단계 간격 16dp — 화면 좌우 여백 · 카드 내부 여백. */
  public static final int SPACE_MEDIUM_DP = 16;
  /** 묶음(카드 · 섹션) 사이 간격 24dp. */
  public static final int SPACE_LARGE_DP = 24;
  /** 허용되는 여백 값: 8 · 16 · 24dp만. 0은 여백 없음(허용). */
  public static final int[] SPACING_STEPS_DP = {8, 16, 24};
  /** 화면 좌우 여백. */
  public static final int PAGE_SIDE_DP = SPACE_MEDIUM_DP;
  /** 카드 안쪽 여백(위 · 아래 · 좌 · 우 모두 16dp — 왼쪽 시작선 통일). */
  public static final int CARD_PAD_DP = SPACE_MEDIUM_DP;
  /** 카드(묶음) 사이 간격 24dp. */
  public static final int SECTION_GAP_DP = SPACE_LARGE_DP;
  /** 같은 묶음 항목 사이 기본 간격 8dp. */
  public static final int ITEM_GAP_DP = SPACE_SMALL_DP;
  /** 인접 버튼 사이 최소 간격 8dp. */
  public static final int MIN_BUTTON_GAP_DP = SPACE_SMALL_DP;
  /** 버튼 · 아이콘 버튼의 최소 터치 영역 48×48dp. */
  public static final int MIN_TOUCH_DP = 48;

  // ---------------------------------------------------------------- concentric radii (dp)
  /** 카드 바깥 모서리 반지름 24dp. */
  public static final int CARD_RADIUS_DP = 24;
  /** 카드 안쪽 요소 동심원 인셋 12dp. */
  public static final int CARD_INSET_DP = 12;
  /** 카드 안쪽 요소 반지름 = 24 − 12 = 12. */
  public static final int CARD_INNER_RADIUS_DP = 12;
  /** 버튼 바깥 모서리 반지름 16dp. */
  public static final int BUTTON_RADIUS_DP = 16;
  /** 버튼 안쪽 리플 인셋 4dp. */
  public static final int BUTTON_INSET_DP = 4;
  /** 버튼 안쪽 반지름 = 16 − 4 = 12. */
  public static final int BUTTON_INNER_RADIUS_DP = 12;
  /** 입력칸 · 작은 칩 반지름 12dp. */
  public static final int FIELD_RADIUS_DP = 12;
  /** 플로팅 리퀴드 글래스 탭 바 바깥 반지름 28dp. */
  public static final int TAB_OUTER_RADIUS_DP = 28;
  /** 탭 바 안쪽 패딩 4dp. */
  public static final int TAB_PADDING_DP = 4;
  /** 탭 바 선택 알약 반지름 = 28 − 4 = 24 (동심원 공식). */
  public static final int TAB_PILL_RADIUS_DP = 24;
  /** 탭 바 높이 56dp (48dp 알약 + 위아래 4dp 패딩). */
  public static final int TAB_HEIGHT_DP = 56;
  /** 탭 바 좌우 여백 18dp. */
  public static final int TAB_MARGIN_H_DP = 18;
  /** 탭 바 아래 여백 14dp (시스템 내비게이션 인셋은 별도). */
  public static final int TAB_MARGIN_BOTTOM_DP = 14;
  /** 탭 바 아이콘 22dp. */
  public static final int TAB_ICON_DP = 22;
  /** 탭 바 아래 페이지 여유 104dp (탭 바 56 + 아래 여백 14 + 그림자 · 여유). */
  public static final int PAGE_BOTTOM_DP = 104;

  // ---------------------------------------------------------------- elevation (reels 1 metrics)
  /** 플랫 카드 · 리스트: 그림자 0dp + 1dp 헤어라인. */
  public static final int ELEVATION_FLAT_DP = 0;
  /** 플로팅 탭 바만 4dp. */
  public static final int ELEVATION_FLOATING_DP = 4;
  /** 허용되는 그림자 단계: 0dp · 4dp. */
  public static final int[] ELEVATION_STEPS_DP = {0, 4};

  // ---------------------------------------------------------------- accent roles (1 CTA only)
  /**
   * v0.2.3 실기기 피드백으로 선택 알약은 강조색이 아닌 반투명 유리 알약이 됐다 — 강조색
   * ({@code op_primary})은 홈 화면·묶음의 핵심 CTA 한 곳에만 쓴다.
   */
  public static final String ROLE_PRIMARY_CTA = "primary_cta";
  /** 이전 이름 — 이제 강조색 역할이 아니다(반투명 유리 알약). */
  public static final String ROLE_TAB_PILL = "tab_pill";
  /** 탭 바 드래그 알약의 잡기 확대 1.07× (1.06~1.08 창, 실기기 피드백 반영). */
  public static final float TAB_GRAB_SCALE = 1.07f;
  public static final float TAB_GRAB_SCALE_MIN = 1.06f;
  public static final float TAB_GRAB_SCALE_MAX = 1.08f;

  /**
   * 강조색({@code op_primary})을 쓸 수 있는 역할 — 핵심 CTA 한 곳만. 탭 바 선택 알약은
   * 반투명 유리 알약과 진한 잉크 텍스트로 구분하며(강조색 미사용), 나머지 텍스트 · 오버라인 ·
   * 캡션 · 값 표시도 무채색 토큰을 쓴다.
   */
  public static String[] accentRoles() {
    return new String[] {ROLE_PRIMARY_CTA};
  }

  public static boolean accentRoleAllowed(String role) {
    return ROLE_PRIMARY_CTA.equals(role);
  }

  // ---------------------------------------------------------------- concentric helpers
  /** 동심원 모서리 공식: 안쪽 반지름 = max(0, 바깥 반지름 − 패딩). */
  public static int concentric(int outerDp, int paddingDp) {
    if (outerDp <= 0) return 0;
    int pad = Math.max(0, paddingDp);
    return Math.max(0, outerDp - pad);
  }

  /** {@code innerDp}가 바깥 · 패딩과 동심원인지(outer − padding == inner). */
  public static boolean isConcentric(int outerDp, int paddingDp, int innerDp) {
    return outerDp >= 0 && paddingDp >= 0 && innerDp == concentric(outerDp, paddingDp);
  }

  /** 탭 바 선택 알약 반지름(동심원 28 − 4 = 24). */
  public static int tabPillRadiusDp() {
    return concentric(TAB_OUTER_RADIUS_DP, TAB_PADDING_DP);
  }

  /** 카드 안쪽 요소 반지름(동심원 24 − 12 = 12). */
  public static int cardInnerRadiusDp() {
    return concentric(CARD_RADIUS_DP, CARD_INSET_DP);
  }

  /** 버튼 리플 반지름(동심원 16 − 4 = 12). */
  public static int buttonInnerRadiusDp() {
    return concentric(BUTTON_RADIUS_DP, BUTTON_INSET_DP);
  }

  /** 허용된 여백 값(8 · 16 · 24dp)인지. 0은 여백 없음으로 허용한다. */
  public static boolean isSpacingDp(int dp) {
    if (dp < 0) return false;
    if (dp == 0) return true;
    return dp == SPACE_SMALL_DP || dp == SPACE_MEDIUM_DP || dp == SPACE_LARGE_DP;
  }

  /** 허용된 그림자 단계(0 · 4dp)인지. */
  public static boolean isElevationDp(int dp) {
    return dp == ELEVATION_FLAT_DP || dp == ELEVATION_FLOATING_DP;
  }

  /** 터치 영역이 최소 48×48dp를 만족하는지. */
  public static boolean meetsTouchTarget(int widthDp, int heightDp) {
    return widthDp >= MIN_TOUCH_DP && heightDp >= MIN_TOUCH_DP;
  }

  /** 인접 버튼 간격이 최소 8dp를 만족하는지. */
  public static boolean meetsButtonGap(int gapDp) {
    return gapDp >= MIN_BUTTON_GAP_DP;
  }

  // ------------------------------------------- v0.2.3 glass: crisp crystal, NO frosted blur
  /**
   * Legacy constant kept only so old tests can name the removed tier. Since v0.2.3 the bottom tab
   * bar does <b>not</b> use the frosted {@code RenderEffect} blur (real-device feedback: "블러
   * 빼고 선명한 반투명 유리 … 아이폰 유리 특유의 반짝이는 테두리/렌즈 느낌").
   */
  public static final int GLASS_BLUR = 2;
  /** 선명한 반투명 크리스탈 유리 레이어(단색 채움 + 스페큘러 림 · 렌즈 글린트, 블러 없음). */
  public static final int GLASS_TRANSLUCENT = 1;
  /** 하드웨어 가속이 없을 때의 불투명 단색 폴백. */
  public static final int GLASS_OPAQUE_FALLBACK = 0;

  /** 탭 바가 서리(블러)를 쓰는지 — v0.2.3부터 항상 false(사용자 실기기 피드백). */
  public static boolean usesFrostedBlur() {
    return false;
  }

  /** API 31+에서 RenderEffect API 자체를 쓸 수 있는지(정보용 — 탭 바는 쓰지 않는다). */
  public static boolean supportsRenderEffectBlur(int sdkInt) {
    return sdkInt >= 31;
  }

  /**
   * 유리 2단계 폴백 선택 (v0.2.3: 서리 블러 단계 제거).
   * <ul>
   *   <li>{@link #GLASS_TRANSLUCENT}: 하드웨어 가속 → 선명한 반투명 크리스탈 단색 채움 +
   *       스페큘러 림 · 렌즈 글린트(유리 조각 자체에만 한정)</li>
   *   <li>{@link #GLASS_OPAQUE_FALLBACK}: 소프트웨어 렌더링 → 표면색 불투명 단색 + 헤어라인</li>
   * </ul>
   * 어느 단계도 그라데이션이나 셰이더, 블러를 쓰지 않는다.
   */
  public static int glassTier(int sdkInt, boolean hardwareAccelerated, boolean backdropAvailable) {
    if (hardwareAccelerated) return GLASS_TRANSLUCENT;
    return GLASS_OPAQUE_FALLBACK;
  }

  /** 유리 캡슐 단색 채움 알파(0..255) — 크리스탈 단계는 반투명, 폴백은 불투명. */
  public static int glassFillAlpha(int tier) {
    switch (tier) {
      case GLASS_TRANSLUCENT:
        return 0xCC;
      default:
        return 0xFF;
    }
  }

  /** 유리 캡슐 채움색(단색, 그라데이션 없음) — 라이트/다크. */
  public static int glassFillColor(boolean dark, int tier) {
    int rgb =
        dark
            ? (tier == GLASS_OPAQUE_FALLBACK ? DARK_SURFACE : 0x000000)
            : (tier == GLASS_OPAQUE_FALLBACK ? LIGHT_SURFACE : 0xFFFFFF);
    return (glassFillAlpha(tier) << 24) | (rgb & 0x00FFFFFF);
  }

  /** 유리 캡슐 1dp 헤어라인 색. */
  public static int hairline(boolean dark) {
    return dark ? DARK_HAIRLINE : LIGHT_HAIRLINE;
  }

  /** 표면 단차 색(카드 · 시트). */
  public static int surface(boolean dark) {
    return dark ? DARK_SURFACE : LIGHT_SURFACE;
  }

  /** 캔버스 색. */
  public static int canvas(boolean dark) {
    return dark ? DARK_CANVAS : LIGHT_CANVAS;
  }

  // ------------------------------------------- v1.0.2 crystal glass palette (PayCal v0.4.2 ·
  // PadCTS v1.2.6 · PadFont v1.2.7) — crisp translucent crystal, NO frost blur; the rim/lens
  // highlights are alpha gradients confined to the tab bar glass paint.
  /** 바깥 캡슐 스펙큘러 림 두께 1.5dp. */
  public static final float SPECULAR_RIM_DP = 1.5f;
  /** 선택 알꽔 스펙큘러 림 두께 1.25dp. */
  public static final float PILL_RIM_DP = 1.25f;
  /** 라이트 바깥 캡슐 흰빛 유리 알파(0..255): 0.22~0.35. */
  public static final int CAPSULE_LIGHT_ALPHA_MIN = 56;
  public static final int CAPSULE_LIGHT_ALPHA_MAX = 89;
  /** 다크 바깥 캡슐 흰빛 유리 알파: 0.08~0.14. */
  public static final int CAPSULE_DARK_ALPHA_MIN = 20;
  public static final int CAPSULE_DARK_ALPHA_MAX = 36;
  /** 라이트 선택 알약 검은빛 유리 알파: 0.09~0.14. */
  public static final int PILL_LIGHT_ALPHA_MIN = 23;
  public static final int PILL_LIGHT_ALPHA_MAX = 36;
  /** 다크 선택 알약 흰빛 유리 알파: 0.18~0.26. */
  public static final int PILL_DARK_ALPHA_MIN = 46;
  public static final int PILL_DARK_ALPHA_MAX = 66;

  /**
   * v1.0.2 바깥 캡슐 반섬광 유리(흰빛 유리) 알파(0..255). 투명도 0%에서 최대, 100%에서 최소.
   * 라이트 = 흰빛 0.22~0.35, 다크 = 흰빛 0.08~0.14. 고정 흰빛이라 라이트·다크 모두 흰 유리토
   * 번짐이 살아있고, 어두운 배경에서는 흰 테두리·렌즈가 형태를 만든다.
   */
  public static int crystalCapsuleAlpha(boolean dark, int percent) {
    int p = Math.max(0, Math.min(100, percent));
    int max = dark ? CAPSULE_DARK_ALPHA_MAX : CAPSULE_LIGHT_ALPHA_MAX;
    int min = dark ? CAPSULE_DARK_ALPHA_MIN : CAPSULE_LIGHT_ALPHA_MIN;
    return min + (int) Math.round((max - min) * (1.0 - p / 100.0));
  }

  /**
   * v1.0.2 선택 알약 반섬광 유리 알파(0..255). 불투명 반전 알약이 아니라 캡슐보다 한 단계
   * 진하거나 밝은 유리 알약이다. 라이트 = 검은빛 0.09~0.14, 다크 = 흰빛 0.18~0.26.
   */
  public static int crystalPillAlpha(boolean dark, int percent) {
    int p = Math.max(0, Math.min(100, percent));
    int max = dark ? PILL_DARK_ALPHA_MAX : PILL_LIGHT_ALPHA_MAX;
    int min = dark ? PILL_DARK_ALPHA_MIN : PILL_LIGHT_ALPHA_MIN;
    return min + (int) Math.round((max - min) * (1.0 - p / 100.0));
  }

  /** 바깥 캡슐 유리 색 — 양 테마 모두 흰빛 유리 틴트(알파로 농도 조절). */
  public static int crystalCapsuleRgb(boolean dark) {
    return 0x00FFFFFF;
  }

  /** 선택 알약 유리 색 — 라이트 검은빛 / 다크 흰빛. */
  public static int crystalPillRgb(boolean dark) {
    return dark ? 0x00FFFFFF : 0x00000000;
  }

  /**
   * v0.2.5: multiplies an 8-bit alpha by an 8-bit drawable-alpha factor (rounded), clamped to
   * 0..255. Used by {@code LiquidGlassDrawable.setAlpha} and the tab-bar drawable so a
   * view-level alpha scales the translucent crystal glass tint / pill instead of overwriting its
   * per-percent alpha (which turned the translucent glass opaque).
   */
  public static int scaleAlpha(int baseAlpha, int drawableAlpha) {
    int a = Math.max(0, Math.min(255, baseAlpha));
    int f = Math.max(0, Math.min(255, drawableAlpha));
    return (a * f + 127) / 255;
  }
}
