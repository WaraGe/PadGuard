// SPDX-License-Identifier: GPL-3.0-only
package dev.warage.padguard;

import java.util.Collections;
import java.util.List;

/** Pure-Java list of the official links shown in the in-app guide card. */
public final class GuideLinks {
  private GuideLinks() {}

  public static final String REPO = "WaraGe/PadGuard";
  public static final String README = "https://github.com/" + REPO + "#readme";
  public static final String RELEASES = "https://github.com/" + REPO + "/releases/latest";
  public static final String PADCTS = "https://github.com/WaraGe/PadCTS/releases/latest";

  /** One quick-link button: translation key for its label plus the URL to open. */
  public static final class Link {
    public final String id;
    public final String labelKey;
    public final String url;

    Link(String id, String labelKey, String url) {
      this.id = id;
      this.labelKey = labelKey;
      this.url = url;
    }
  }

  private static final List<Link> LINKS =
      Collections.unmodifiableList(
          java.util.Arrays.asList(
              new Link("readme", "guide_link_readme", README),
              new Link("releases", "guide_link_releases", RELEASES),
              new Link("padcts", "guide_link_padcts", PADCTS)));

  public static List<Link> links() {
    return LINKS;
  }

  /**
   * v0.2.7: true only for one of the official quick links listed here (exact match). The update
   * URL check now accepts only this repository's own GitHub paths, so the cross-linked PadCTS
   * release page is opened through this official-link allowlist instead of widening that check.
   */
  public static boolean isOfficialLink(String url) {
    if (url == null) return false;
    for (Link l : LINKS) {
      if (l.url.equals(url)) return true;
    }
    return false;
  }

  /**
   * v0.2.5 audit: true for an https URL that can be handed to the system browser. Mirrors the
   * PadCTS v1.2.8 rule: no control characters, whitespace (ASCII or Unicode space), invisible
   * FORMAT characters (bidi overrides / zero-width joiners) and no backslash — browsers treat a
   * backslash as a slash, so {@code https://github.com\\@evil.example} could parse as another
   * host. No official link or GitHub release page contains one, so any one is rejected.
   */
  public static boolean isWebUrl(String url) {
    if (url == null || !url.startsWith("https://") || url.length() <= "https://".length()) {
      return false;
    }
    for (int i = 0; i < url.length(); i++) {
      char c = url.charAt(i);
      if (c <= 0x20 || c == 0x7f || Character.isWhitespace(c) || Character.isSpaceChar(c)) {
        return false;
      }
      if (c == '\\') return false;
      if (Character.getType(c) == Character.FORMAT) return false;
    }
    return true;
  }
}
