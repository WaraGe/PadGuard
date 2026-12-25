// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — in-app update core: GitHub latest-release check, semver comparison, minimal JSON
// parsing, SHA-256 verification and APK download. Pure Java (java.net / java.security only, no
// Android imports) so every rule is desktop-testable on the JVM.
package dev.warage.padguard;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Update checker for PadGuard. It asks the public GitHub Releases API for the latest release of
 * {@link #REPO} (8-second connect/read timeout, {@code User-Agent: PadGuard/0.0.7}), compares the
 * tag with the installed version, extracts the {@code PadGuard-*.apk} and its {@code .sha256}
 * asset (or the API {@code digest}) and verifies the downloaded APK before it is handed to the
 * system installer. If the API is rate-limited (403) it falls back to the github.com
 * {@code /releases/latest} redirect and the {@code PadGuard-<version>.apk} naming rule.
 */
public final class AppUpdater {
  private AppUpdater() {}

  public static final String REPO = "WaraGe/PadGuard";
  public static final String RELEASES_LATEST_API =
      "https://api.github.com/repos/" + REPO + "/releases/latest";
  /**
   * Web page that 302-redirects to the latest release tag. Used as a fallback when the REST API
   * is unavailable (for example HTTP 403 rate-limit on a shared mobile carrier IP: the
   * unauthenticated API allows only 60 requests per hour per IP).
   */
  public static final String RELEASES_LATEST_WEB = "https://github.com/" + REPO + "/releases/latest";
  public static final String RELEASES_TAG_BASE = "https://github.com/" + REPO + "/releases/tag/";
  public static final String RELEASES_DOWNLOAD_BASE =
      "https://github.com/" + REPO + "/releases/download/";
  public static final String USER_AGENT = "PadGuard/0.0.7";
  public static final int TIMEOUT_MS = 8000;
  public static final int DOWNLOAD_READ_TIMEOUT_MS = 30000;
  public static final long MAX_APK_BYTES = 64L * 1024L * 1024L;
  /**
   * v0.0.6: largest 200-response HTML page scanned for a release tag. The old fallback read the
   * whole page into memory and rejected anything over 512 KB, which failed on real GitHub release
   * pages; the scan now stops as soon as the tag is found, so the cap only bounds a page without
   * one.
   */
  public static final int MAX_HTML_BYTES = 2 * 1024 * 1024;
  public static final int MAX_NOTES_LINES = 6;

  /** One release asset from the GitHub API. */
  public static final class Asset {
    public final String name;
    public final String url;
    public final String digest;
    public final long size;

    Asset(String name, String url, String digest, long size) {
      this.name = name;
      this.url = url;
      this.digest = digest;
      this.size = size;
    }
  }

  /** A parsed GitHub release, reduced to what the in-app update needs. */
  public static final class Release {
    public final String tagName;
    /** Version without a leading "v", e.g. "1.0.1". */
    public final String version;
    public final String name;
    public final String body;
    public final String htmlUrl;
    public final boolean prerelease;
    public final boolean draft;
    public final String apkName;
    public final String apkUrl;
    public final long apkSize;
    public final String shaName;
    public final String shaUrl;
    /** SHA-256 hex from the API asset {@code digest} field ("sha256:<hex>") when present. */
    public final String digestSha256;

    Release(
        String tagName,
        String version,
        String name,
        String body,
        String htmlUrl,
        boolean prerelease,
        boolean draft,
        String apkName,
        String apkUrl,
        long apkSize,
        String shaName,
        String shaUrl,
        String digestSha256) {
      this.tagName = tagName;
      this.version = version;
      this.name = name;
      this.body = body;
      this.htmlUrl = htmlUrl;
      this.prerelease = prerelease;
      this.draft = draft;
      this.apkName = apkName;
      this.apkUrl = apkUrl;
      this.apkSize = apkSize;
      this.shaName = shaName;
      this.shaUrl = shaUrl;
      this.digestSha256 = digestSha256;
    }

    /** Changelog summary shown in the update popup (at most {@link #MAX_NOTES_LINES} lines). */
    public String notes() {
      return summarizeNotes(body, MAX_NOTES_LINES);
    }

    /** Display tag, always prefixed with "v" (e.g. "v1.0.1"). */
    public String displayTag() {
      return "v" + version;
    }
  }

  /** Result of one update check. */
  public static final class Result {
    public final boolean ok;
    public final boolean updateAvailable;
    public final Release release;
    public final String error;

    private Result(boolean ok, boolean updateAvailable, Release release, String error) {
      this.ok = ok;
      this.updateAvailable = updateAvailable;
      this.release = release;
      this.error = error;
    }

    public static Result upToDate(Release latest) {
      return new Result(true, false, latest, null);
    }

    public static Result available(Release latest) {
      return new Result(true, true, latest, null);
    }

    public static Result failure(String error) {
      return new Result(false, false, null, error == null ? "" : error);
    }
  }

  // ---------------------------------------------------------------- network

  /**
   * v1.1.9: whether a release check shows the busy state (the "checking for updates…" line and
   * the disabled update buttons). Only the manual [check now] and check-then-install show it;
   * the silent daily auto check ({@code manual} false, {@code installAfter} false) runs without
   * touching the UI state (PadCTS {@code checkQuiet} parity), so a screen recreated while it is
   * in flight does not suddenly show "checking for updates…" and grey out the update buttons.
   */
  public static boolean checkShowsBusy(boolean manual, boolean installAfter) {
    return manual || installAfter;
  }

  /**
   * v1.2: whether a launch should run the automatic release check. With the launch popup toggle
   * ON, every app launch checks (no 24-hour gate) so a new version pops up right away. With the
   * toggle OFF the old daily behaviour stays: only when the daily auto check is enabled and either
   * no check has run yet, 24 hours have passed, or the clock moved backwards.
   */
  public static boolean shouldCheckOnLaunch(
      boolean launchPopup, boolean autoUpdate, long lastCheckMs, long now, long intervalMs) {
    if (launchPopup) return true;
    if (!autoUpdate) return false;
    if (lastCheckMs <= 0) return true;
    if (now < lastCheckMs) return true;
    return now - lastCheckMs >= intervalMs;
  }

  /**
   * v1.2: whether a finished check should open the update popup dialog. A manual [check now]
   * always opens it for an available update. Automatic checks open it only when the launch popup
   * toggle is ON and this version has not been shown already — the persisted "Later" snooze
   * (promptedVersion) stops the same version from popping up again on every launch or screen
   * recreation, while a newer release pops up again.
   */
  public static boolean shouldShowUpdateDialog(
      boolean updateAvailable,
      String latestVersion,
      String promptedVersion,
      boolean launchPopup,
      boolean manual) {
    if (!updateAvailable) return false;
    if (manual) return true;
    if (!launchPopup) return false;
    String v = latestVersion == null ? "" : latestVersion.trim();
    if (v.isEmpty()) return false;
    String p = promptedVersion == null ? "" : promptedVersion.trim();
    return !v.equals(p);
  }

  /**
   * v1.2: a failed check is ignored silently (no error status, no message change) when it was an
   * automatic check (launch popup check or daily auto check) — 403 rate limits and offline phones
   * must not bother the user on launch. Manual checks and check-then-install still report the error.
   */
  public static boolean silentCheckFailure(boolean manual, boolean installAfter) {
    return !manual && !installAfter;
  }

  /**
   * Fetches the latest release and compares it with {@code currentVersion}. Never throws: a
   * network error, HTTP 403/404, timeout or malformed JSON comes back as {@link Result#failure}.
   *
   * <p>When the REST API call fails (rate-limited 403 on a shared carrier IP, 5xx, timeout), it
   * falls back to the plain github.com {@code /releases/latest} redirect to read the tag and
   * builds the download URLs from the repository's {@code PadGuard-<version>.apk} naming rule.
   */
  public static Result checkLatest(String currentVersion) {
    return checkLatestFromUrls(currentVersion, RELEASES_LATEST_API, RELEASES_LATEST_WEB);
  }

  /** Test seam for {@link #checkLatest(String)}: the API URL and web redirect URL are injectable. */
  static Result checkLatestFromUrls(
      String currentVersion, String apiUrl, String webLatestUrl) {
    String apiError;
    try {
      String json = httpGetString(apiUrl, TIMEOUT_MS, TIMEOUT_MS);
      Release rel = parseLatestRelease(json);
      return isNewer(currentVersion, rel.tagName)
          ? Result.available(rel)
          : Result.upToDate(rel);
    } catch (Throwable t) {
      apiError = t.getMessage() == null ? t.toString() : t.getMessage();
    }
    try {
      String tag = fetchLatestTag(webLatestUrl);
      Release rel = fallbackRelease(tag);
      return isNewer(currentVersion, rel.tagName)
          ? Result.available(rel)
          : Result.upToDate(rel);
    } catch (Throwable t) {
      String fallbackError = t.getMessage() == null ? t.toString() : t.getMessage();
      return Result.failure(apiError + " / " + fallbackError);
    }
  }

  /**
   * Reads the latest release tag from the {@code /releases/latest} redirect without following
   * it. GitHub answers 302 with {@code Location: https://github.com/WaraGe/PadGuard/releases/tag/v1.1}.
   */
  static String fetchLatestTag(String webLatestUrl) throws IOException {
    HttpURLConnection c = open(webLatestUrl, TIMEOUT_MS, TIMEOUT_MS);
    c.setInstanceFollowRedirects(false);
    try {
      int code = c.getResponseCode();
      String location = c.getHeaderField("Location");
      if (location == null) location = c.getHeaderField("location");
      String tag = tagFromReleaseLocation(location);
      if (tag != null && (code == 301 || code == 302 || code == 303 || code == 307 || code == 308)) {
        return tag;
      }
      if (code == 200) {
        // Some networks/proxies already resolve the redirect: look for /releases/tag/<tag> in the
        // body. v0.0.5: an HTML href is followed by a quote or '>', so the tag ends at the first
        // delimiter (the old code rejected every real HTML page as "invalid character").
        // v0.0.6: read incrementally and stop at the first tag — a real release page can be larger
        // than the old 512 KB whole-body cap even though the canonical link is in <head>.
        try (InputStream in = c.getInputStream()) {
          String t = readHtmlTag(in, MAX_HTML_BYTES);
          if (t != null) return t;
        }
        throw new IOException("latest release tag not found in page");
      }
      throw new IOException("redirect HTTP " + code);
    } finally {
      c.disconnect();
    }
  }

  private static final byte[] RELEASE_TAG_MARKER =
      "/releases/tag/".getBytes(StandardCharsets.US_ASCII);

  /**
   * v0.0.6: reads a 200-response HTML body in chunks and returns the first release tag found, so
   * a large page does not have to be buffered completely. Throws when the body exceeds {@code cap}
   * without containing a tag.
   *
   * <p>v0.0.7 audit: the scan is byte-level and incremental (the marker and tag characters are
   * ASCII, which never occur inside a multi-byte UTF-8 sequence). A tag whose character run
   * reaches the end of the data read so far is not accepted yet — the run may continue in the
   * next chunk — so a read boundary inside {@code /releases/tag/v0.0.7} can no longer return a
   * truncated tag such as {@code v0.0}. Each byte is scanned a bounded number of times instead
   * of re-decoding and re-scanning the whole buffer on every chunk.
   */
  static String readHtmlTag(InputStream in, int cap) throws IOException {
    byte[] data = new byte[16 * 1024];
    int len = 0;
    byte[] buf = new byte[16 * 1024];
    int both = 0;
    int[] resume = new int[] {0};
    while (true) {
      int n = in.read(buf);
      if (n < 0) {
        return scanHtmlTagBytes(data, len, resume, true);
      }
      if (n == 0) continue;
      both += n;
      if (both > cap) throw new IOException("response too large");
      if (len + n > data.length) {
        int size = data.length;
        while (size < len + n) size = Math.min(size * 2, cap);
        if (size < len + n) size = len + n;
        data = java.util.Arrays.copyOf(data, size);
      }
      System.arraycopy(buf, 0, data, len, n);
      len += n;
      String tag = scanHtmlTagBytes(data, len, resume, false);
      if (tag != null) return tag;
    }
  }

  /**
   * v0.0.7: scans buffered bytes for a complete {@code /releases/tag/<tag>} candidate. Returns the
   * tag only when its character run ends with a real delimiter (or end of stream); a run that
   * touches the end of a partial buffer waits for the next chunk via {@code resume[0]}.
   */
  private static String scanHtmlTagBytes(byte[] data, int len, int[] resume, boolean eof) {
    final int markerLen = RELEASE_TAG_MARKER.length;
    int from = resume[0];
    while (true) {
      int at = indexOfMarker(data, len, from);
      if (at < 0) {
        // Keep the tail that could be the start of a marker split across two chunks.
        resume[0] = Math.max(from, len - (markerLen - 1));
        return null;
      }
      int start = at + markerLen;
      int p = start;
      while (p < len && isTagByte(data[p])) p++;
      if (p == len && !eof) {
        // The run reaches the end of what has been read: the tag may continue in the next chunk.
        resume[0] = at;
        return null;
      }
      if (p > start) {
        boolean delimiter = p == len || isTagDelimiter(data[p]);
        if (delimiter) {
          return new String(data, start, p - start, StandardCharsets.US_ASCII);
        }
      }
      from = start;
    }
  }

  private static int indexOfMarker(byte[] data, int len, int from) {
    int m = RELEASE_TAG_MARKER.length;
    int last = len - m;
    for (int i = Math.max(0, from); i <= last; i++) {
      int k = 0;
      while (k < m && data[i + k] == RELEASE_TAG_MARKER[k]) k++;
      if (k == m) return i;
    }
    return -1;
  }

  private static boolean isTagByte(byte b) {
    int c = b & 0xff;
    return (c >= 'a' && c <= 'z')
        || (c >= 'A' && c <= 'Z')
        || (c >= '0' && c <= '9')
        || c == '.'
        || c == '_'
        || c == '-'
        || c == '+';
  }

  private static boolean isTagDelimiter(byte b) {
    int c = b & 0xff;
    return c == '"'
        || c == '\''
        || c == '<'
        || c == '>'
        || c == ')'
        || c == '?'
        || c == '#'
        || c == '/'
        || c == '&'
        || c == ' '
        || c == '\t'
        || c == '\n'
        || c == '\r'
        || c == '\f'
        || c == 0x0B;
  }

  /**
   * Extracts the tag (e.g. "v1.1") from a github.com {@code /releases/tag/<tag>} location. Returns
   * null when the location is not a release-tag URL. Query, fragment and extra path parts are
   * ignored.
   */
  public static String tagFromReleaseLocation(String location) {
    if (location == null) return null;
    String l = location.trim();
    int i = l.indexOf("/releases/tag/");
    if (i < 0) return null;
    String t = l.substring(i + "/releases/tag/".length());
    int cut = t.length();
    for (char stop : new char[] {'?', '#', '/'}) {
      int k = t.indexOf(stop);
      if (k >= 0 && k < cut) cut = k;
    }
    t = t.substring(0, cut).trim();
    if (t.isEmpty()) return null;
    for (int k = 0; k < t.length(); k++) {
      char ch = t.charAt(k);
      boolean ok =
          (ch >= 'a' && ch <= 'z')
              || (ch >= 'A' && ch <= 'Z')
              || (ch >= '0' && ch <= '9')
              || ch == '.'
              || ch == '_'
              || ch == '-'
              || ch == '+';
      if (!ok) return null;
    }
    return t;
  }

  /**
   * v0.0.5: finds the latest release tag inside an HTML page (the 200-response fallback path used
   * when a proxy already resolved {@code /releases/latest}). A real href ends at a delimiter
   * (quote, angle bracket, '?', '#', '/', whitespace…); an opaque path such as
   * {@code /releases/tag/v1%20bad} is skipped and the scan continues to the next link.
   */
  public static String tagFromHtml(String body) {
    if (body == null) return null;
    final String marker = "/releases/tag/";
    int from = 0;
    while (true) {
      int i = body.indexOf(marker, from);
      if (i < 0) return null;
      int start = i + marker.length();
      int p = start;
      while (p < body.length() && isTagChar(body.charAt(p))) p++;
      if (p > start) {
        char next = p < body.length() ? body.charAt(p) : '\0';
        boolean delimiter =
            next == '\0'
                || next == '"'
                || next == '\''
                || next == '<'
                || next == '>'
                || next == ')'
                || next == '?'
                || next == '#'
                || next == '/'
                || next == '&'
                || Character.isWhitespace(next);
        if (delimiter) {
          String tag = tagFromReleaseLocation("https://github.com" + body.substring(i, p));
          if (tag != null) return tag;
        }
      }
      from = start;
    }
  }

  private static boolean isTagChar(char ch) {
    return (ch >= 'a' && ch <= 'z')
        || (ch >= 'A' && ch <= 'Z')
        || (ch >= '0' && ch <= '9')
        || ch == '.'
        || ch == '_'
        || ch == '-'
        || ch == '+';
  }

  /**
   * Builds a {@link Release} from just a tag using the repository's asset naming rule:
   * {@code https://github.com/WaraGe/PadGuard/releases/download/<tag>/PadGuard-<version>.apk} plus
   * {@code .sha256}. Release notes and the API digest are unavailable on this path (empty / null);
   * the .sha256 asset is still downloaded and checked before installing.
   */
  public static Release fallbackRelease(String tag) throws IOException {
    if (tag == null || tag.trim().isEmpty()) throw new IOException("no release tag");
    String t = tag.trim();
    String version = normalizeVersion(t);
    // v0.0.5: only a version-like tag (digit first, version characters) yields an asset name.
    if (version.isEmpty() || !isVersionLike(version)) {
      throw new IOException("bad release tag " + t);
    }
    String apkName = "PadGuard-" + version + ".apk";
    String base = RELEASES_DOWNLOAD_BASE + t + "/";
    return new Release(
        t,
        version,
        "PadGuard " + t,
        "",
        RELEASES_TAG_BASE + t,
        false,
        false,
        apkName,
        base + apkName,
        0,
        apkName + ".sha256",
        base + apkName + ".sha256",
        null);
  }

  /** GETs a small text resource (8s timeouts by default) with the PadGuard User-Agent. */
  public static String httpGetString(String url, int connectTimeoutMs, int readTimeoutMs)
      throws IOException {
    HttpURLConnection c = open(url, connectTimeoutMs, readTimeoutMs);
    try {
      int code = c.getResponseCode();
      if (code != 200) throw new IOException("HTTP " + code);
      try (InputStream in = c.getInputStream()) {
        return readUtf8(in, 1024 * 1024);
      }
    } finally {
      c.disconnect();
    }
  }

  private static HttpURLConnection open(String url, int connectTimeoutMs, int readTimeoutMs)
      throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setConnectTimeout(connectTimeoutMs);
    c.setReadTimeout(readTimeoutMs);
    c.setInstanceFollowRedirects(true);
    c.setRequestProperty("User-Agent", USER_AGENT);
    c.setRequestProperty("Accept", "application/vnd.github+json");
    c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
    return c;
  }

  /**
   * Downloads an APK to {@code dst} atomically (writes {@code dst.part} first, then renames) and
   * returns the number of bytes written. Refuses files larger than {@link #MAX_APK_BYTES}.
   *
   * <p>v1.1.5: the partial file is removed on any failure, not only IOException — a
   * RuntimeException/Error (for example OutOfMemoryError while buffering) used to leave a
   * {@code .part} file in cache/updates for good. The rename now goes straight over an existing
   * destination (rename(2) replaces it atomically); the old APK is deleted first only when the
   * platform refuses that rename, so a crash mid-replace cannot lose the previously verified
   * download.
   */
  public static long downloadToFile(String url, File dst) throws IOException {
    return downloadToFile(open(url, TIMEOUT_MS, DOWNLOAD_READ_TIMEOUT_MS), dst);
  }

  /** Same as {@link #downloadToFile(String, File)} with a caller-supplied connection (test seam). */
  static long downloadToFile(HttpURLConnection c, File dst) throws IOException {
    File parent = dst.getParentFile();
    if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
      c.disconnect();
      throw new IOException("mkdirs failed: " + parent);
    }
    File part = new File(dst.getAbsolutePath() + ".part");
    long total = 0;
    try {
      int code = c.getResponseCode();
      if (code != 200) throw new IOException("HTTP " + code);
      try (InputStream in = c.getInputStream();
          FileOutputStream out = new FileOutputStream(part)) {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) != -1) {
          total += n;
          if (total > MAX_APK_BYTES) throw new IOException("APK is larger than 64 MB");
          out.write(buf, 0, n);
        }
      }
    } catch (Throwable t) {
      //noinspection ResultOfMethodCallIgnored
      part.delete();
      if (t instanceof IOException) throw (IOException) t;
      if (t instanceof RuntimeException) throw (RuntimeException) t;
      if (t instanceof Error) throw (Error) t;
      throw new IOException(t);
    } finally {
      c.disconnect();
    }
    if (!part.renameTo(dst)) {
      // rename(2) replaces the destination atomically on Android; fall back only if refused.
      if (dst.exists()) {
        //noinspection ResultOfMethodCallIgnored
        dst.delete();
      }
      if (!part.renameTo(dst)) {
        //noinspection ResultOfMethodCallIgnored
        part.delete();
        throw new IOException("rename failed: " + dst.getName());
      }
    }
    return total;
  }

  private static String readUtf8(InputStream in, int cap) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[16 * 1024];
    int n;
    int total = 0;
    while ((n = in.read(buf)) != -1) {
      total += n;
      if (total > cap) throw new IOException("response too large");
      out.write(buf, 0, n);
    }
    return new String(out.toByteArray(), StandardCharsets.UTF_8);
  }

  // ---------------------------------------------------------------- parsing

  /** Parses the JSON body of {@code GET /repos/WaraGe/PadGuard/releases/latest}. */
  public static Release parseLatestRelease(String json) throws IOException {
    Object root = parseJson(json);
    if (!(root instanceof Map)) throw new IOException("release JSON is not an object");
    @SuppressWarnings("unchecked")
    Map<String, Object> map = (Map<String, Object>) root;
    String tag = str(map, "tag_name");
    if (tag == null || tag.trim().isEmpty()) throw new IOException("release has no tag_name");
    tag = tag.trim();
    String version = normalizeVersion(tag);
    String name = str(map, "name");
    String body = str(map, "body");
    String htmlUrl = str(map, "html_url");
    boolean prerelease = bool(map, "prerelease");
    boolean draft = bool(map, "draft");

    List<Asset> assets = new ArrayList<>();
    Object rawAssets = map.get("assets");
    if (rawAssets instanceof List) {
      for (Object item : (List<?>) rawAssets) {
        if (!(item instanceof Map)) continue;
        @SuppressWarnings("unchecked")
        Map<String, Object> am = (Map<String, Object>) item;
        String an = str(am, "name");
        String au = str(am, "browser_download_url");
        if (an == null || au == null) continue;
        assets.add(new Asset(an, au, str(am, "digest"), (long) num(am, "size", 0)));
      }
    }

    // Prefer PadGuard-<version>.apk; otherwise the first PadGuard-*.apk asset.
    Asset apk = null;
    String desired = "PadGuard-" + version + ".apk";
    for (Asset a : assets) {
      if (a.name.equals(desired)) {
        apk = a;
        break;
      }
    }
    if (apk == null) {
      for (Asset a : assets) {
        if (a.name.startsWith("PadGuard-") && a.name.endsWith(".apk")) {
          apk = a;
          break;
        }
      }
    }
    Asset sha = null;
    if (apk != null) {
      for (Asset a : assets) {
        if (a.name.equals(apk.name + ".sha256")) {
          sha = a;
          break;
        }
      }
    }
    String digestSha = null;
    if (apk != null && apk.digest != null) {
      String d = apk.digest.trim();
      int colon = d.indexOf(':');
      // v0.0.6 audit: only a SHA-256 digest can be verified here. Another algorithm (for example
      // "sha512:…") used to have its first 64 hex characters taken as a SHA-256 value, which
      // made verification fail against a perfectly good APK instead of falling back to the
      // .sha256 asset.
      String algo = colon >= 0 ? d.substring(0, colon).trim().toLowerCase(Locale.ROOT) : "sha256";
      if ("sha256".equals(algo)) {
        digestSha = parseSha256File(colon >= 0 ? d.substring(colon + 1) : d);
      }
    }
    return new Release(
        tag,
        version,
        name == null ? tag : name,
        body == null ? "" : body,
        htmlUrl == null ? "" : htmlUrl,
        prerelease,
        draft,
        apk == null ? null : apk.name,
        apk == null ? null : apk.url,
        apk == null ? 0 : apk.size,
        sha == null ? null : sha.name,
        sha == null ? null : sha.url,
        digestSha);
  }

  /**
   * Extracts a SHA-256 hex digest from a ".sha256" file body, lower-cased. v0.0.6: the hex run
   * must be exactly 64 characters — a 65+ character run (for example a SHA-512 digest) is no
   * longer truncated to its first 64 characters and mistaken for a SHA-256 value.
   */
  public static String parseSha256File(String content) {
    if (content == null) return null;
    String t = content.trim();
    int start = -1;
    int run = 0;
    for (int i = 0; i <= t.length(); i++) {
      char ch = i < t.length() ? t.charAt(i) : '\0';
      boolean hex =
          (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F');
      if (hex) {
        if (run == 0) start = i;
        run++;
      } else {
        if (run == 64) return t.substring(start, start + 64).toLowerCase(Locale.ROOT);
        run = 0;
      }
    }
    return null;
  }

  /**
   * Summarises a release body for the popup: at most {@code maxLines} non-empty lines, with
   * markdown heading markers and code fences stripped and very long lines shortened.
   */
  public static String summarizeNotes(String body, int maxLines) {
    if (body == null || maxLines <= 0) return "";
    String[] lines = body.replace("\r\n", "\n").replace('\r', '\n').split("\n");
    StringBuilder sb = new StringBuilder();
    int used = 0;
    boolean inCode = false;
    for (String raw : lines) {
      String line = raw == null ? "" : raw.trim();
      if (line.startsWith("```")) {
        inCode = !inCode;
        continue;
      }
      if (inCode) continue;
      if (line.isEmpty() || line.equals("---") || line.startsWith("<!--")) continue;
      while (line.startsWith("#")) line = line.substring(1).trim();
      if (line.isEmpty()) continue;
      if (line.length() > 140) line = line.substring(0, 139) + "…";
      if (sb.length() > 0) sb.append('\n');
      sb.append(line);
      used++;
      if (used >= maxLines) break;
    }
    return sb.toString();
  }

  // ---------------------------------------------------------------- versions

  /** True when a normalized version starts with a digit and uses only version characters. */
  public static boolean isVersionLike(String version) {
    if (version == null || version.isEmpty()) return false;
    if (!Character.isDigit(version.charAt(0))) return false;
    for (int i = 0; i < version.length(); i++) {
      char ch = version.charAt(i);
      boolean ok =
          (ch >= '0' && ch <= '9')
              || (ch >= 'a' && ch <= 'z')
              || (ch >= 'A' && ch <= 'Z')
              || ch == '.'
              || ch == '-'
              || ch == '+';
      if (!ok) return false;
    }
    return true;
  }

  /** Removes surrounding whitespace and a single leading "v"/"V". */
  public static String normalizeVersion(String value) {
    if (value == null) return "";
    String t = value.trim();
    if ((t.startsWith("v") || t.startsWith("V")) && t.length() > 1
        && Character.isDigit(t.charAt(1))) {
      t = t.substring(1);
    }
    return t;
  }

  /**
   * Compares two version strings ("v1.0.0", "1.0.1", "1.0.0-beta.1"). Returns a negative number
   * when {@code a} is older, 0 when equal and a positive number when {@code a} is newer.
   * Missing numeric parts count as 0; a pre-release suffix sorts before the plain release.
   * v0.0.6: build metadata ({@code +…}) is ignored and pre-release identifiers are compared the
   * SemVer way — dot-separated, numeric identifiers (beta.2 < beta.10) numerically and numeric
   * before alphanumeric — instead of one case-insensitive string comparison.
   */
  public static int compareVersions(String a, String b) {
    String na = stripBuildMetadata(normalizeVersion(a));
    String nb = stripBuildMetadata(normalizeVersion(b));
    String acore = na;
    String apre = "";
    int ad = na.indexOf('-');
    if (ad >= 0) {
      acore = na.substring(0, ad);
      apre = na.substring(ad + 1);
    }
    String bcore = nb;
    String bpre = "";
    int bd = nb.indexOf('-');
    if (bd >= 0) {
      bcore = nb.substring(0, bd);
      bpre = nb.substring(bd + 1);
    }
    String[] as = acore.split("\\.");
    String[] bs = bcore.split("\\.");
    int len = Math.max(as.length, bs.length);
    for (int i = 0; i < len; i++) {
      long an = i < as.length ? parseLongOrZero(as[i]) : 0;
      long bn = i < bs.length ? parseLongOrZero(bs[i]) : 0;
      if (an != bn) return an < bn ? -1 : 1;
    }
    boolean aPre = !apre.isEmpty();
    boolean bPre = !bpre.isEmpty();
    if (aPre != bPre) return aPre ? -1 : 1;
    if (!aPre) return 0;
    return comparePrerelease(apre, bpre);
  }

  /** Drops the {@code +build} metadata part of a version (SemVer ignores it for ordering). */
  private static String stripBuildMetadata(String version) {
    int plus = version.indexOf('+');
    return plus >= 0 ? version.substring(0, plus) : version;
  }

  /**
   * v0.0.6: SemVer pre-release comparison over dot-separated identifiers: numeric identifiers are
   * compared as numbers (leading zeros ignored), a numeric identifier is lower than an
   * alphanumeric one, and when every shared identifier matches the shorter list is lower.
   */
  private static int comparePrerelease(String a, String b) {
    String[] ai = a.split("\\.", -1);
    String[] bi = b.split("\\.", -1);
    int n = Math.max(ai.length, bi.length);
    for (int i = 0; i < n; i++) {
      if (i >= ai.length) return -1;
      if (i >= bi.length) return 1;
      String x = ai[i];
      String y = bi[i];
      boolean xn = isDigits(x);
      boolean yn = isDigits(y);
      int c;
      if (xn && yn) {
        String xz = stripLeadingZeros(x);
        String yz = stripLeadingZeros(y);
        if (xz.length() != yz.length()) return xz.length() < yz.length() ? -1 : 1;
        c = xz.compareTo(yz);
      } else if (xn != yn) {
        return xn ? -1 : 1;
      } else {
        c = x.compareToIgnoreCase(y);
      }
      if (c != 0) return c < 0 ? -1 : 1;
    }
    return 0;
  }

  private static boolean isDigits(String s) {
    if (s == null || s.isEmpty()) return false;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < '0' || c > '9') return false;
    }
    return true;
  }

  private static String stripLeadingZeros(String s) {
    int i = 0;
    while (i < s.length() - 1 && s.charAt(i) == '0') i++;
    return s.substring(i);
  }

  private static long parseLongOrZero(String s) {
    if (s == null) return 0;
    int i = 0;
    while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
    if (i == 0) return 0;
    try {
      return Long.parseLong(s.substring(0, i));
    } catch (NumberFormatException e) {
      return Long.MAX_VALUE;
    }
  }

  /** True when {@code latestTag} (e.g. "v1.0.1") is newer than {@code currentVersion} ("1.0.0"). */
  public static boolean isNewer(String currentVersion, String latestTag) {
    return compareVersions(latestTag, currentVersion) > 0;
  }

  /**
   * v0.0.4: the version to name in an "up to date" message. Normally the latest release tag, but
   * when the installed app is already newer than GitHub's latest release (a release was pulled
   * back, or a newer build was sideloaded) naming the older tag as "the latest version you use"
   * would be wrong — the installed version is named instead.
   */
  public static String upToDateVersion(String currentVersion, String latestTag) {
    String cur = normalizeVersion(currentVersion);
    String latest = normalizeVersion(latestTag);
    if (latest.isEmpty()) return cur;
    if (cur.isEmpty()) return latest;
    return compareVersions(cur, latest) > 0 ? cur : latest;
  }

  // ---------------------------------------------------------------- SHA-256

  public static String sha256Hex(byte[] data) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] d = md.digest(data);
      StringBuilder sb = new StringBuilder(d.length * 2);
      for (byte x : d) sb.append(String.format(Locale.ROOT, "%02x", x & 0xff));
      return sb.toString();
    } catch (Exception e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }

  public static String sha256Hex(File file) throws IOException {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      try (InputStream in = new FileInputStream(file)) {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) != -1) md.update(buf, 0, n);
      }
      byte[] d = md.digest();
      StringBuilder sb = new StringBuilder(d.length * 2);
      for (byte x : d) sb.append(String.format(Locale.ROOT, "%02x", x & 0xff));
      return sb.toString();
    } catch (IOException e) {
      throw e;
    } catch (Exception e) {
      throw new IOException("SHA-256 unavailable", e);
    }
  }

  /** True only when the file exists and its SHA-256 equals {@code expectedHex}. */
  public static boolean verifySha256(File file, String expectedHex) {
    if (file == null || !file.isFile() || expectedHex == null) return false;
    String want = parseSha256File(expectedHex);
    if (want == null) return false;
    try {
      return want.equals(sha256Hex(file));
    } catch (IOException e) {
      return false;
    }
  }

  // ---------------------------------------------------------------- update cache hygiene

  public static final String APK_PREFIX = "PadGuard-";
  public static final String APK_SUFFIX = ".apk";

  /** Column names of {@link android.provider.OpenableColumns} used by UpdateFileProvider.query(). */
  public static final String COLUMN_DISPLAY_NAME = "_display_name";

  public static final String COLUMN_SIZE = "_size";

  /**
   * Sanitizes the projection a ContentResolver caller passed to UpdateFileProvider.query()
   * (v1.1.5). Unknown columns (for example {@code _data}) are kept so the caller sees the column
   * with a null value, but a null or blank column name is dropped: MatrixCursor would otherwise
   * be built with a null column name, which crashes callers that scan the cursor with
   * columnName.equals(...). A null projection or one with no usable name falls back to
   * [_display_name, _size], the two columns AndroidX FileProvider reports. Always a fresh copy.
   */
  public static String[] sanitizeProjection(String[] projection) {
    String[] defaults = {COLUMN_DISPLAY_NAME, COLUMN_SIZE};
    if (projection == null) return defaults;
    String[] out = new String[projection.length];
    int n = 0;
    for (String col : projection) {
      if (col == null || col.trim().isEmpty()) continue;
      out[n++] = col;
    }
    if (n == 0) return defaults;
    return n == out.length ? out : java.util.Arrays.copyOf(out, n);
  }

  /**
   * Deletes older downloaded update APKs ({@code PadGuard-*.apk}) and stale {@code *.part} files
   * from {@code dir}, keeping {@code keepName} (the verified APK that is being installed now; pass
   * null to clear the whole download cache once the update is installed). Returns how many files
   * were removed. v1.1.5: PadGuard never pruned cache/updates, so every in-app update left the
   * previous ~0.5 MB APK behind for good (PadCTS already cleaned up on commit).
   */
  public static int pruneUpdateDownloads(File dir, String keepName) {
    if (dir == null || !dir.isDirectory()) return 0;
    File[] files = dir.listFiles();
    if (files == null) return 0;
    int deleted = 0;
    for (File f : files) {
      if (f == null || !f.isFile()) continue;
      String n = f.getName();
      if (keepName != null && n.equals(keepName)) continue;
      boolean oldApk = n.startsWith(APK_PREFIX) && n.endsWith(APK_SUFFIX);
      boolean part = n.endsWith(".part");
      if ((oldApk || part) && f.delete()) deleted++;
    }
    return deleted;
  }

  // ---------------------------------------------------------------- minimal JSON

  private static Object parseJson(String json) throws IOException {
    if (json == null) throw new IOException("empty JSON");
    Parser p = new Parser(json);
    Object v = p.value();
    p.ws();
    if (!p.eof()) throw new IOException("trailing data in JSON at " + p.pos);
    return v;
  }

  private static String str(Map<String, Object> m, String key) {
    Object v = m.get(key);
    return v == null ? null : String.valueOf(v);
  }

  private static boolean bool(Map<String, Object> m, String key) {
    Object v = m.get(key);
    return v instanceof Boolean ? (Boolean) v : Boolean.parseBoolean(String.valueOf(v));
  }

  private static double num(Map<String, Object> m, String key, double fallback) {
    Object v = m.get(key);
    if (v instanceof Number) return ((Number) v).doubleValue();
    try {
      return v == null ? fallback : Double.parseDouble(String.valueOf(v));
    } catch (NumberFormatException e) {
      return fallback;
    }
  }

  private static final class Parser {
    private final String s;
    private int pos;

    Parser(String s) {
      this.s = s;
    }

    boolean eof() {
      return pos >= s.length();
    }

    void ws() {
      while (pos < s.length()) {
        char c = s.charAt(pos);
        if (c == ' ' || c == '\n' || c == '\r' || c == '\t') pos++;
        else break;
      }
    }

    Object value() throws IOException {
      ws();
      if (eof()) throw new IOException("unexpected end of JSON");
      char c = s.charAt(pos);
      switch (c) {
        case '{':
          return object();
        case '[':
          return array();
        case '"':
          return string();
        case 't':
          expect("true");
          return Boolean.TRUE;
        case 'f':
          expect("false");
          return Boolean.FALSE;
        case 'n':
          expect("null");
          return null;
        default:
          if (c == '-' || (c >= '0' && c <= '9')) return number();
          throw new IOException("unexpected character '" + c + "' at " + pos);
      }
    }

    private Map<String, Object> object() throws IOException {
      Map<String, Object> m = new LinkedHashMap<>();
      pos++; // {
      ws();
      if (!eof() && s.charAt(pos) == '}') {
        pos++;
        return m;
      }
      while (true) {
        ws();
        if (eof() || s.charAt(pos) != '"') throw new IOException("object key expected at " + pos);
        String k = string();
        ws();
        if (eof() || s.charAt(pos) != ':') throw new IOException("':' expected at " + pos);
        pos++;
        m.put(k, value());
        ws();
        if (eof()) throw new IOException("unterminated object");
        char c = s.charAt(pos);
        if (c == ',') {
          pos++;
          continue;
        }
        if (c == '}') {
          pos++;
          return m;
        }
        throw new IOException("',' or '}' expected at " + pos);
      }
    }

    private List<Object> array() throws IOException {
      List<Object> l = new ArrayList<>();
      pos++; // [
      ws();
      if (!eof() && s.charAt(pos) == ']') {
        pos++;
        return l;
      }
      while (true) {
        l.add(value());
        ws();
        if (eof()) throw new IOException("unterminated array");
        char c = s.charAt(pos);
        if (c == ',') {
          pos++;
          continue;
        }
        if (c == ']') {
          pos++;
          return l;
        }
        throw new IOException("',' or ']' expected at " + pos);
      }
    }

    private String string() throws IOException {
      pos++; // opening quote
      StringBuilder sb = new StringBuilder();
      while (pos < s.length()) {
        char c = s.charAt(pos++);
        if (c == '"') return sb.toString();
        if (c == '\\') {
          if (eof()) throw new IOException("unterminated escape");
          char e = s.charAt(pos++);
          switch (e) {
            case '"':
            case '\\':
            case '/':
              sb.append(e);
              break;
            case 'b':
              sb.append('\b');
              break;
            case 'f':
              sb.append('\f');
              break;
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
              if (pos + 4 > s.length()) throw new IOException("bad unicode escape");
              String hex = s.substring(pos, pos + 4);
              try {
                sb.append((char) Integer.parseInt(hex, 16));
              } catch (NumberFormatException ex) {
                throw new IOException("bad unicode escape \\u" + hex);
              }
              pos += 4;
              break;
            default:
              throw new IOException("bad escape \\" + e);
          }
        } else {
          sb.append(c);
        }
      }
      throw new IOException("unterminated string");
    }

    private Double number() throws IOException {
      int start = pos;
      if (!eof() && s.charAt(pos) == '-') pos++;
      while (!eof()) {
        char c = s.charAt(pos);
        if ((c >= '0' && c <= '9') || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') {
          pos++;
        } else {
          break;
        }
      }
      try {
        return Double.valueOf(s.substring(start, pos));
      } catch (NumberFormatException e) {
        throw new IOException("bad number at " + start);
      }
    }

    private void expect(String word) throws IOException {
      if (!s.startsWith(word, pos)) throw new IOException("expected " + word + " at " + pos);
      pos += word.length();
    }
  }
}
