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

  /** True for an http(s) URL; used before handing a URL to the system browser. */
  public static boolean isWebUrl(String url) {
    return url != null
        && (url.startsWith("https://") || url.startsWith("http://"))
        && url.length() > "https://".length()
        && !url.contains(" ")
        && !url.contains("\n");
  }
}
