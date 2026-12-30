// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — in-app update core: GitHub latest-release check, semver comparison, minimal JSON
// parsing, SHA-256 verification and APK download. Pure Java (java.net / java.security only, no
// Android imports) so every rule is desktop-testable on the JVM.
package dev.warage.padguard;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Update checker for PadGuard. It asks the public GitHub Releases API for the latest release of
 * {@link #REPO} (8-second connect/read timeout, {@code User-Agent: PadGuard/0.3.14}), compares the
 * tag with the installed version, extracts the {@code PadGuard-*.apk} and its {@code .sha256}
 * asset (or the API {@code digest}) and verifies the downloaded APK before it is handed to the
 * system installer. If the API is rate-limited (403) it falls back to the github.com
 * {@code /releases/latest} redirect and the {@code PadGuard-<version>.apk} naming rule.
 *
 * <p>v0.3.3 (SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29 cross-patch):
 * one check ({@link #checkLatest(String)}) runs inside a single monotonic budget
 * ({@link UpdateCheck#TOTAL_MS} = 16 s). Every redirect hop, the body read and the HTML tag
 * scan wait only for the time left ({@link UpdateCheck#hopTimeout}) and a spent budget stops
 * before opening another connection (never {@code setConnectTimeout(0)}).
 *
 * <p>v0.3.4 (PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28 cross-patch): the APK download
 * retries up to {@link #DOWNLOAD_MAX_TRIES} (3) times with an 800 ms → 1,600 ms pause inside a
 * {@link #DOWNLOAD_TOTAL_MS} (3 min) budget, stops at once on ENOSPC, retries a short read and
 * refuses a declared Content-Length over 64 MB before reading a byte.
 *
 * <p>v0.3.5 (PadCTS v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29 cross-patch): retry progress
 * ({@link RetryListener} → "다시 시도 1/2") and a user cancel: the download worker is interrupted
 * ([다운로드 취소]), every loop notices {@link Thread#isInterrupted()}, an interrupted try is never
 * retried, the .part stays regular-file-only cleanup and a cancel that arrives before the worker
 * starts is remembered by the caller and applied at its start.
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
  public static final String USER_AGENT = "PadGuard/0.3.14";
  public static final int TIMEOUT_MS = 8000;
  /**
   * v0.3.4 (PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28 cross-patch): the whole time
   * budget of one update APK download (up to 3 tries and their pauses) — 3 minutes. Before, only
   * the per-hop read timeout (20/30 s) bounded a download, so a slowly dripping response could
   * keep the progress row stuck for a very long time.
   */
  public static final int DOWNLOAD_TOTAL_MS = 180_000;
  /** v0.3.4: tries one update APK download may make (first try + two retries). */
  public static final int DOWNLOAD_MAX_TRIES = 3;
  /** v0.3.4: pause after a failed try — 1st failure 800 ms, 2nd failure 1,600 ms. */
  public static final long DOWNLOAD_RETRY_BASE_MS = 800L;
  /**
   * v0.2.8 (PadCTS v1.3.2 / SmoothOS v0.4.2 cross-patch): maximum redirect hops followed by the
   * release API check, a download or an in-memory read. Every hop — the first URL included — is
   * re-validated before a connection to it is opened.
   */
  public static final int MAX_REDIRECT_HOPS = 5;
  /**
   * v0.2.9 (PadCTS v1.3.3 / PadFont v1.3.2 cross-patch): the one character cap for every URL the
   * updater accepts — check API, release page, tag Location and download URL (2,048 chars). The
   * real signed GitHub 302 asset Location is ~947 chars, comfortably inside it.
   */
  public static final int DOWNLOAD_URL_MAX = 2048;
  /** v0.2.8: largest body {@link #downloadBytes(String)} buffers in memory (4 MB). */
  public static final int MAX_DOWNLOAD_BYTES = 4 * 1024 * 1024;
  public static final int DOWNLOAD_READ_TIMEOUT_MS = 30000;
  public static final long MAX_APK_BYTES = 64L * 1024L * 1024L;
  /**
   * v0.3.6 (PadCTS v1.3.13 · NextStop v0.1.32 cross-patch): the minimum new bytes between two
   * progress callbacks. The body is read in 64 KB chunks; a progress post needs at least this
   * many new bytes AND a whole-percent change (or the final byte), so a fast connection posts a
   * handful of times instead of once per chunk.
   */
  public static final long PROGRESS_MIN_STEP_BYTES = 64L * 1024L;

  /**
   * v0.2.10 (PadCTS v1.3.5 · SmoothOS v0.4.4 · PayCal v0.4.9 cross-patch): true for a plausible
   * APK asset size — strictly positive and within {@link #MAX_APK_BYTES}. 0 (unknown / API-less
   * fallback), negative values and huge or overflowing numbers from remote release JSON are all
   * rejected instead of being printed as a bogus "TB" size on the update card.
   */
  public static boolean isValidAssetSize(long size) {
    return size > 0L && size <= MAX_APK_BYTES;
  }

  /** v0.2.10: returns {@code size} when {@link #isValidAssetSize(long)} accepts it, else 0 (unknown). */
  public static long cleanAssetSize(long size) {
    return isValidAssetSize(size) ? size : 0L;
  }
  /**
   * v0.0.6: largest 200-response HTML page scanned for a release tag. The old fallback read the
   * whole page into memory and rejected anything over 512 KB, which failed on real GitHub release
   * pages; the scan now stops as soon as the tag is found, so the cap only bounds a page without
   * one.
   */
  public static final int MAX_HTML_BYTES = 2 * 1024 * 1024;
  public static final int MAX_NOTES_LINES = 6;
  /**
   * v0.0.9 audit: deepest JSON object/array nesting the release parser accepts, the top-level
   * object included. A real GitHub release answer nests at most 5 levels; without a limit a
   * corrupt or hostile response of 20k nested arrays ended in a StackOverflowError instead of a
   * clean IOException. Deeper documents are rejected with {@code "JSON nesting too deep"}.
   */
  public static final int MAX_JSON_DEPTH = 64; // v0.3.2 cross-patch keeps the 64-level cap (StackOverflowError guard)
  /**
   * v0.1.3 audit: how many consecutive 0-byte reads from a response stream are tolerated before the
   * read is refused as stalled. A blocking {@code InputStream} contractually returns -1 at EOF or
   * a positive count, but a broken proxy/cache stream that keeps answering 0 used to spin the
   * update check / download loop forever (the same rule {@link BackupFile#MAX_ZERO_READS} set for
   * the backup picker in v0.1.2). With 64, an occasional empty read is harmless and a dead stream
   * fails cleanly with {@code "response stalled"} / {@code "download stalled"}.
   */
  public static final int MAX_ZERO_READS = 64;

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
      // v0.2.10: remote release JSON is untrusted — 0, negative, overflowing or over-cap sizes
      // are refused and stored as 0 (unknown).
      this.size = cleanAssetSize(size);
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

    /**
     * v0.1.13: 업데이트 팝업에 넣을 요약 — 줄 수({@link #MAX_NOTES_LINES})에 더해 화면 크기·글꼴 배율로
     * 계산한 글자 한도({@link UiMetrics#popupNotesLimit(int, int, float)}) 안에서만 보여 줍니다.
     * 0이면 글자 한도 없이 줄 수만 적용합니다.
     */
    public String notes(int maxChars) {
      return summarizeNotes(body, MAX_NOTES_LINES, maxChars);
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

  // ---------------------------------------------------------------- v0.2.8 update-card helpers

  /**
   * v0.2.8 (PadCTS v1.3.2 cross-patch): short signing-certificate fingerprint for the update card
   * — the first 8 hex characters, an ellipsis and the last 6 hex characters of a SHA-256, e.g.
   * "612dfbf9…32948c". Anything that is not a 64-hex digest returns "".
   */
  public static String shortFingerprint(String sha256) {
    if (!isSha256Hex(sha256)) return "";
    String s = sha256.toLowerCase(Locale.ROOT);
    return s.substring(0, 8) + "\u2026" + s.substring(s.length() - 6);
  }

  /**
   * v0.3.0 (PadCTS v1.3.6 · SmoothOS v0.4.4 cross-patch): short form of a SHA-256 digest for the
   * update card — the first 12 lower-case hex characters and an ellipsis ("e34466423e90…"). Any
   * value that is not a 64-hex digest returns "" instead of a made-up prefix.
   */
  public static String shortSha(String sha256) {
    if (!isSha256Hex(sha256)) return "";
    return sha256.toLowerCase(Locale.ROOT).substring(0, 12) + "\u2026";
  }

  /**
   * v0.3.0 (PayCal v0.5.1 · PadCTS v1.3.6 cross-patch): true when a saved expand-state marker
   * (update_notes_version / update_sha_apk) does not belong to the current release version or
   * pending APK file — a missing / empty current value or a different recorded value. The caller
   * drops the old open state and records the new marker so a new version or file starts collapsed.
   */
  public static boolean toggleStale(String recorded, String current) {
    if (current == null || current.isEmpty()) return true;
    return recorded == null || !current.equals(recorded);
  }

  /** True when {@code s} is exactly 64 hexadecimal characters (a SHA-256 digest). */
  public static boolean isSha256Hex(String s) {
    if (s == null || s.length() != 64) return false;
    for (int i = 0; i < 64; i++) {
      char c = s.charAt(i);
      boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
      if (!hex) return false;
    }
    return true;
  }

  /**
   * v0.2.8 (PadCTS v1.3.1 cross-patch): the release page the update card opens. The checked
   * release's {@code html_url} is used only when it passes the repo-scoped release page policy
   * ({@link #isAllowedReleasePageUrl(String)}); otherwise the fixed https latest-releases page of
   * this repository. Never returns a non-https or off-GitHub URL.
   */
  public static String releasePageUrl(String checkedHtmlUrl) {
    if (checkedHtmlUrl != null
        && GuideLinks.isWebUrl(checkedHtmlUrl)
        && isAllowedReleasePageUrl(checkedHtmlUrl)) {
      return checkedHtmlUrl;
    }
    return RELEASES_LATEST_WEB;
  }

  /**
   * v0.2.8: the release page opened from the update card must be an https github.com page of
   * THIS repository's releases ({@code /WaraGe/PadGuard/releases/...}) — not an API URL, another
   * repository or a path with dot segments.
   */
  public static boolean isAllowedReleasePageUrl(String url) {
    if (url == null) return false;
    String u = url.trim();
    if (u.isEmpty() || u.length() > DOWNLOAD_URL_MAX || !u.equals(url)) return false;
    if (!hasUrlSafeChars(u)) return false;
    if (!u.startsWith("https://github.com/" + REPO + "/releases/")) return false;
    return isAllowedCheckUrl(u);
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

  /**
   * Test seam for {@link #checkLatest(String)}: the API URL and web redirect URL are injectable.
   * v0.3.3 (SmoothOS v0.4.9 · PadCTS v1.3.10 cross-patch): one monotonic deadline
   * ({@link UpdateCheck#TOTAL_MS}) bounds the whole check — the API attempt, the pause and the
   * web fallback.
   */
  static Result checkLatestFromUrls(
      String currentVersion, String apiUrl, String webLatestUrl) {
    return checkLatestFromUrls(
        currentVersion, apiUrl, webLatestUrl, UpdateCheck.deadline(System.nanoTime()));
  }

  /** v0.3.3: the same check under an explicit deadline (tests pass a tiny budget to prove the cap). */
  static Result checkLatestFromUrls(
      String currentVersion, String apiUrl, String webLatestUrl, long deadlineNanos) {
    String apiError;
    try {
      // v0.2.5 audit (cross-patch with PadCTS v1.2.8): fetch the API answer with a manual, at
      // most 5-hop redirect loop that only follows https GitHub hosts. HttpURLConnection's
      // built-in follower (the old httpGetString path) would silently chase a tampered Location
      // to any server or scheme.
      // v0.3.3: every hop waits only for the budget left in the whole check.
      String json = fetchLatestApi(apiUrl, UpdateCheck.FIRST_WAIT_MS, deadlineNanos);
      Release rel = parseLatestRelease(json);
      // v0.0.8 audit: a draft or pre-release is never offered as an update. The API here is the
      // published "latest" release, so such a document means the answer cannot be trusted —
      // fall through to the web /releases/latest path instead of offering an unpublished build.
      if (rel.draft) throw new IOException("release is a draft");
      if (rel.prerelease) throw new IOException("release is a prerelease");
      return isNewer(currentVersion, rel.tagName)
          ? Result.available(rel)
          : Result.upToDate(rel);
    } catch (Throwable t) {
      apiError = t.getMessage() == null ? t.toString() : t.getMessage();
    }
    // v0.3.3: a spent budget (or one that cannot outlive the retry pause) stops here — no
    // further connection is opened, so a black-holed network cannot stretch the check past 16 s.
    if (!UpdateCheck.canRetry(UpdateCheck.remainingMs(deadlineNanos, System.nanoTime()))) {
      return Result.failure(apiError + " / timeout");
    }
    try {
      Thread.sleep(UpdateCheck.RETRY_PAUSE_MS);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      return Result.failure(apiError + " / timeout");
    }
    try {
      String tag = fetchLatestTag(webLatestUrl, UpdateCheck.RETRY_WAIT_MS, deadlineNanos);
      Release rel = fallbackRelease(tag);
      return isNewer(currentVersion, rel.tagName)
          ? Result.available(rel)
          : Result.upToDate(rel);
    } catch (Throwable t) {
      String fallbackError = t.getMessage() == null ? t.toString() : t.getMessage();
      return Result.failure(apiError + " / " + fallbackError);
    }
  }

  /** Maximum redirect hops followed when fetching the release API answer (v0.2.5). */
  public static final int MAX_API_REDIRECTS = 5;

  /**
   * v0.2.5 audit: GETs the release API JSON following redirects manually (at most
   * {@link #MAX_API_REDIRECTS} hops) and requiring every redirect target to pass
   * {@link #isAllowedCheckUrl}. The initial URL is the app constant (or a test seam) and is not
   * re-validated; every Location hop is. An off-host / http / user-info hop throws
   * {@code "blocked redirect"} so the caller falls back to the web latest path.
   */
  static String fetchLatestApi(String apiUrl) throws IOException {
    return fetchLatestApi(apiUrl, TIMEOUT_MS, UpdateCheck.NO_DEADLINE);
  }

  /**
   * v0.3.3: the same API read under the whole-check deadline — the wait of each redirect hop
   * shrinks to the budget left ({@link UpdateCheck#hopTimeout}), a spent budget stops before
   * opening a connection (never {@code setConnectTimeout(0)}), and the body read re-fits its
   * read timeout to the time left and checks the deadline between reads.
   */
  static String fetchLatestApi(String apiUrl, int waitMs, long deadlineNanos) throws IOException {
    String target = apiUrl;
    for (int hop = 0; hop < MAX_API_REDIRECTS; hop++) {
      final int hopWait = UpdateCheck.hopTimeout(waitMs, deadlineNanos, System.nanoTime());
      if (hopWait <= 0) throw new IOException("timeout");
      HttpURLConnection c = open(target, hopWait, hopWait);
      c.setInstanceFollowRedirects(false);
      try {
        int code = c.getResponseCode();
        if (isRedirect(code)) {
          String loc = c.getHeaderField("Location");
          if (loc == null) loc = c.getHeaderField("location");
          if (loc == null || loc.trim().isEmpty()) throw new IOException("redirect HTTP " + code);
          // v0.2.7 (PadFont v1.3.0 / PadRemote v0.1.20 cross-patch): the raw Location must be
          // plain URL characters (no whitespace/control/bidi/backslash) before it is resolved,
          // and the resolved hop must still be an https api.github.com / github.com URL of
          // THIS repository. A protocol-relative "//evil.example/..." Location resolves to
          // another host and is refused; a backslash form is refused by the character rule.
          String rawLoc = loc.trim();
          if (!hasUrlSafeChars(rawLoc)) throw new IOException("blocked redirect");
          String next;
          try {
            next = new URL(new URL(target), rawLoc).toString();
          } catch (Exception e) {
            throw new IOException("bad redirect location");
          }
          if (!isAllowedCheckUrl(next)) throw new IOException("blocked redirect");
          target = next;
          continue;
        }
        if (code != 200) throw new IOException("HTTP " + code);
        final int bodyWait = UpdateCheck.hopTimeout(waitMs, deadlineNanos, System.nanoTime());
        if (bodyWait <= 0) throw new IOException("timeout");
        c.setReadTimeout(bodyWait);
        try (InputStream in = c.getInputStream()) {
          return readUtf8(in, 1024 * 1024, deadlineNanos);
        }
      } finally {
        c.disconnect();
      }
    }
    throw new IOException("too many redirects");
  }

  private static boolean isRedirect(int code) {
    return code == 301 || code == 302 || code == 303 || code == 307 || code == 308;
  }

  /**
   * v0.2.5 audit, v0.2.7 hardened (PadFont v1.3.0 / PadCTS v1.3.0 / PadRemote v0.1.20
   * cross-patch): release metadata and API redirects may only use https on GitHub's two API/web
   * hosts and only on THIS repository's own paths — {@code api.github.com/repos/WaraGe/PadGuard/…}
   * and {@code github.com/WaraGe/PadGuard/…}. No user-info, unusual port, whitespace, control or
   * bidi FORMAT character, backslash, dot segment ({@code /../}) or non-ASCII path character is
   * accepted. Before, any path on those two hosts passed (for example another repository's API
   * path {@code /repos/Other/Repo/releases/latest}).
   */
  public static boolean isAllowedCheckUrl(String url) {
    if (url == null) return false;
    String u = url.trim();
    if (u.isEmpty() || u.length() > DOWNLOAD_URL_MAX || !u.equals(url)) return false;
    if (!hasUrlSafeChars(u)) return false;
    try {
      URL parsed = new URL(u);
      if (!"https".equalsIgnoreCase(parsed.getProtocol())) return false;
      if (parsed.getUserInfo() != null) return false;
      int port = parsed.getPort();
      if (port != -1 && port != 443) return false;
      String host = parsed.getHost();
      if (host == null || host.isEmpty()) return false;
      host = host.toLowerCase(Locale.ROOT);
      String path = parsed.getPath();
      if (!hasSafePath(path)) return false;
      if (host.equals("api.github.com")) {
        // v0.3.0 (SmoothOS v0.4.6 · PadRemote v0.1.24 cross-patch): the API host is limited to
        // this repository's releases endpoints (releases, releases/latest, releases/tags/<tag>,
        // releases/assets/<id>) — issues / pulls / the bare repository are not update paths.
        return isAllowedReleasesApiPath(path);
      }
      if (host.equals("github.com")) {
        return path.equals("/" + REPO) || path.startsWith("/" + REPO + "/");
      }
      return false;
    } catch (Exception e) {
      return false;
    }
  }

  /**
   * v0.3.0 (SmoothOS v0.4.6 · PadRemote v0.1.24 cross-patch): true only for this repository's
   * GitHub REST releases paths — {@code /repos/WaraGe/PadGuard/releases} and its sub-paths. The
   * callback checks and downloads never touch issues, pulls, contents or the bare repository.
   */
  static boolean isAllowedReleasesApiPath(String path) {
    if (path == null) return false;
    String base = "/repos/" + REPO + "/releases";
    return path.equals(base) || path.startsWith(base + "/");
  }

  /**
   * v0.3.0 (SmoothOS v0.4.5 · PayCal v0.5.1 cross-patch): binds github.com release download paths
   * to exactly two segments — {@code /WaraGe/PadGuard/releases/download/<tag>/<asset>}, where the
   * tag is {@code v<version>} and the asset is the same version's {@code PadGuard-<version>.apk}
   * or {@code PadGuard-<version>.apk.sha256}.
   *
   * <p>Before this rule only the {@code /WaraGe/PadGuard/releases/download/} prefix was checked,
   * so any other tag, asset name, nested path, upper-case {@code V} or dot segment was a valid
   * download target. All of those are refused now.
   */
  public static boolean releaseDownloadPath(String path) {
    final String prefix = "/" + REPO + "/releases/download/";
    if (path == null || !path.startsWith(prefix)) return false;
    final String rest = path.substring(prefix.length());
    final int slash = rest.indexOf('/');
    if (slash <= 0 || slash == rest.length() - 1 || rest.indexOf('/', slash + 1) >= 0) return false;
    final String tag = rest.substring(0, slash);
    final String asset = rest.substring(slash + 1);
    // v0.3.2 (PadCTS v1.3.8 cross-patch): the same canonical lower-case v<version> tag rule
    // fallbackRelease() uses, so every fallback asset URL passes this check.
    if (!canonicalReleaseTag(tag)) return false;
    final String ver = normalizeVersion(tag);
    final String apk = "PadGuard-" + ver + ".apk";
    return asset.equals(apk) || asset.equals(apk + ".sha256");
  }

  /**
   * v0.3.2 (PadCTS v1.3.8 · PayCal v0.5.3 · NextStop v0.1.28 cross-patch): true only for a
   * canonical release tag — lower-case {@code v} followed by the exact normalized version
   * ({@code "v" + normalizeVersion(tag) == tag}) that {@link #isVersionLike(String)} accepts.
   * A bare {@code 1.3.8}, upper-case {@code V1.3.8}, a doubled {@code vv1.3.8}, surrounding
   * spaces or a trailing separator are refused: fallbackRelease() used to build
   * {@code .../releases/download/<tag>/PadGuard-<ver>.apk} from them, so the check
   * "succeeded" while the download failed with {@code disallowed download url}.
   * {@link #fallbackRelease(String)} and {@link #releaseDownloadPath(String)} share this rule.
   */
  public static boolean canonicalReleaseTag(String tag) {
    if (tag == null || !tag.startsWith("v")) return false;
    String version = normalizeVersion(tag);
    if (version.startsWith("v") || version.startsWith("V")) return false;
    if (!isVersionLike(version)) return false;
    return ("v" + version).equals(tag);
  }

  /**
   * v0.2.7: plain URL characters only — no C0/C1 control, space, DEL, backslash or invisible
   * FORMAT character (bidi overrides, zero-width joiners). Browsers treat a backslash as a slash,
   * so {@code https://github.com\\@evil.example} could parse as another host.
   */
  static boolean hasUrlSafeChars(String s) {
    if (s == null) return false;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c <= 0x20 || c == 0x7F || c == '\\' || (c >= 0x80 && c <= 0x9F)
          || Character.getType(c) == Character.FORMAT) {
        return false;
      }
    }
    return true;
  }

  /**
   * v0.2.7: path segments must stay literal — no "." or ".." dot segment (a path like
   * {@code /repos/WaraGe/PadGuard/../../Other/Repo} would escape the allowed prefix once the
   * server normalises it), and only plain URL path characters (letters, digits, '-', '_', '.',
   * '~', '/').
   */
  static boolean hasSafePath(String path) {
    if (path == null || path.isEmpty() || !path.startsWith("/")) return false;
    for (int i = 0; i < path.length(); i++) {
      char ch = path.charAt(i);
      boolean ok =
          (ch >= 'a' && ch <= 'z')
              || (ch >= 'A' && ch <= 'Z')
              || (ch >= '0' && ch <= '9')
              || ch == '/'
              || ch == '-'
              || ch == '_'
              || ch == '.'
              || ch == '~';
      if (!ok) return false;
    }
    for (String seg : path.split("/", -1)) {
      if (seg.equals(".") || seg.equals("..")) return false;
    }
    return true;
  }

  /**
   * v0.2.5 audit: true for a root-relative Location or an https GitHub release/tag Location.
   * The old fallback accepted a release tag from any host/scheme that merely contained
   * {@code /releases/tag/} (e.g. {@code https://evil.example/x/releases/tag/v1.2.8}).
   * v0.2.6 (PadFont v1.2.9 cross-patch): the path must also belong to THIS repository —
   * {@code /WaraGe/PadGuard/releases/tag/} — not another GitHub repository's tag.
   * v0.2.7 (PadFont v1.3.0 / PadRemote v0.1.20 cross-patch): a root-relative path must really be
   * one path segment away from the repo root — a protocol-relative {@code //evil.example/...}
   * Location is refused outright, query/fragment are cut before the check, and the path must be
   * literal ({@link #hasSafePath}) and carry a tag ({@link #tagFromReleaseLocation}).
   */
  static boolean isAllowedTagLocation(String location) {
    if (location == null) return false;
    String l = location.trim();
    if (l.isEmpty() || l.length() > DOWNLOAD_URL_MAX || !l.equals(location)) return false;
    if (!hasUrlSafeChars(l)) return false;
    String repoPath = "/" + REPO + "/releases/tag/";
    if (l.startsWith("/")) {
      if (l.startsWith("//")) return false;
      String path = l;
      int cut = path.length();
      for (char stop : new char[] {'?', '#'}) {
        int k = path.indexOf(stop);
        if (k >= 0 && k < cut) cut = k;
      }
      path = path.substring(0, cut);
      return hasSafePath(path) && path.startsWith(repoPath) && tagFromReleaseLocation(path) != null;
    }
    if (!isAllowedCheckUrl(l)) return false;
    try {
      URL u = new URL(l);
      String path = u.getPath();
      return path != null && hasSafePath(path) && path.startsWith(repoPath)
          && tagFromReleaseLocation(path) != null;
    } catch (Exception e) {
      return false;
    }
  }

  /**
   * Reads the latest release tag from the {@code /releases/latest} redirect without following
   * it. GitHub answers 302 with {@code Location: https://github.com/WaraGe/PadGuard/releases/tag/v1.1}.
   */
  static String fetchLatestTag(String webLatestUrl) throws IOException {
    return fetchLatestTag(webLatestUrl, TIMEOUT_MS, UpdateCheck.NO_DEADLINE);
  }

  /**
   * v0.3.3: the same web fallback under the check deadline — its connect/read timeouts and the
   * HTML tag scan are all capped by the time left ({@link UpdateCheck#hopTimeout}).
   */
  static String fetchLatestTag(String webLatestUrl, int waitMs, long deadlineNanos) throws IOException {
    final int hopWait = UpdateCheck.hopTimeout(waitMs, deadlineNanos, System.nanoTime());
    if (hopWait <= 0) throw new IOException("timeout");
    HttpURLConnection c = open(webLatestUrl, hopWait, hopWait);
    c.setInstanceFollowRedirects(false);
    try {
      int code = c.getResponseCode();
      String location = c.getHeaderField("Location");
      if (location == null) location = c.getHeaderField("location");
      // v0.2.5 audit: a redirect to another host/scheme is not a GitHub release tag location.
      String tag =
          location != null && isAllowedTagLocation(location)
              ? tagFromReleaseLocation(location)
              : null;
      // v0.3.2: only a canonical v<version> tag is accepted from the redirect too.
      if (tag != null
          && canonicalReleaseTag(tag)
          && (code == 301 || code == 302 || code == 303 || code == 307 || code == 308)) {
        return tag;
      }
      if (code == 200) {
        // Some networks/proxies already resolve the redirect: look for /releases/tag/<tag> in the
        // body. v0.0.5: an HTML href is followed by a quote or '>', so the tag ends at the first
        // delimiter (the old code rejected every real HTML page as "invalid character").
        // v0.0.6: read incrementally and stop at the first tag — a real release page can be larger
        // than the old 512 KB whole-body cap even though the canonical link is in <head>.
        // v0.2.6 (PadFont v1.2.9 cross-patch): the scanner only accepts THIS repository's
        // /WaraGe/PadGuard/releases/tag/ path and checks the tag is version-like before using it,
        // so a page linking another repository's release or a bogus tag can never be taken.
        final int bodyWait = UpdateCheck.hopTimeout(waitMs, deadlineNanos, System.nanoTime());
        if (bodyWait <= 0) throw new IOException("timeout");
        c.setReadTimeout(bodyWait);
        try (InputStream in = c.getInputStream()) {
          String t = readHtmlTag(in, MAX_HTML_BYTES, deadlineNanos);
          if (t != null && canonicalReleaseTag(t)) return t;
        }
        throw new IOException("latest release tag not found in page");
      }
      throw new IOException("redirect HTTP " + code);
    } finally {
      c.disconnect();
    }
  }

  private static final byte[] RELEASE_TAG_MARKER =
      ("/" + REPO + "/releases/tag/").getBytes(StandardCharsets.US_ASCII);

  /**
   * v0.0.8: the longest HTML element header ({@code <link …>} / {@code <meta …>}) whose attributes
   * are inspected for the canonical release URL. An element without a closing {@code '>'} after
   * this many bytes is not a link/meta header and is skipped.
   */
  private static final int MAX_ELEMENT_BYTES = 4096;

  /**
   * v0.1.0 audit: longest {@code /releases/tag/<tag>} character run the byte scanner accepts. Git
   * limits a ref name to 255 bytes and a release tag is a handful of characters; treating a run
   * longer than this as "not a tag" lets the scanner skip it in one step instead of re-scanning a
   * megabyte-long run from its start on every 16 KB chunk (quadratic time on a hostile page).
   */
  private static final int MAX_TAG_BYTES = 256;

  /**
   * v0.0.6: reads a 200-response HTML body in chunks and returns the release tag found. A page
   * larger than {@code cap} whose body has no tag at all throws.
   *
   * <p>v0.0.7 audit: the scan is byte-level and incremental (the marker and tag characters are
   * ASCII, which never occur inside a multi-byte UTF-8 sequence). A tag whose character run
   * reaches the end of the data read so far is not accepted yet — the run may continue in the
   * next chunk — so a read boundary inside {@code /releases/tag/v0.0.7} can no longer return a
   * truncated tag such as {@code v0.0}. Each byte is scanned a bounded number of times instead
   * of re-decoding and re-scanning the whole buffer on every chunk.
   *
   * <p>v0.0.8 audit — canonical priority: a GitHub release page also links other releases
   * (navigation, related releases), so the first {@code /releases/tag/} link in the HTML is not
   * necessarily this page's release. When the page declares its canonical release URL
   * ({@code <link rel="canonical" href="…/releases/tag/TAG">} or
   * {@code <meta property="og:url" content="…/releases/tag/TAG">}) that tag is returned even when
   * another release link appears earlier in the page. Only a page without a canonical element
   * falls back to the first delimiter-terminated {@code /releases/tag/} link. The canonical
   * element scan is chunk-safe too: an element split across reads waits for its closing {@code '>'}.
   *
   * <p>v0.1.1 audit: both scanners share one HTML construct skipper. The HTML5 empty comments
   * {@code <!-->} and {@code <!--->} close immediately instead of swallowing the rest of the page
   * (v0.1.0 waited for a {@code -->} that never came and missed every later link), CDATA sections
   * end at {@code ]]>} (a {@code >} inside one no longer exposes the rest of the section), a
   * DOCTYPE internal subset {@code [ … ]} is skipped as one declaration, and the fallback scan now
   * also skips declarations, processing instructions and CDATA instead of only comments.
   *
   * <p>v0.1.2 audit: the HTML5 "incorrectly closed comment" ending {@code --!>} closes a comment
   * too (comment end bang state), exactly like {@code -->}. v0.1.1 only recognised {@code -->},
   * so a page whose comment ends with {@code --!>} swallowed every later canonical link.
   */
  static String readHtmlTag(InputStream in, int cap) throws IOException {
    return readHtmlTag(in, cap, UpdateCheck.NO_DEADLINE);
  }

  /**
   * v0.3.3: the same HTML scan with the whole-check deadline — checked before every read so a
   * slow drip of page bytes cannot stretch the fallback past the 16 s budget (IOException "timeout").
   */
  static String readHtmlTag(InputStream in, int cap, long deadlineNanos) throws IOException {
    byte[] data = new byte[16 * 1024];
    int len = 0;
    byte[] buf = new byte[16 * 1024];
    int both = 0;
    int zeroReads = 0;
    // {resume index, mode (0 text / 1 comment / 2 declaration), sub-state, declaration kind flag}
    int[] tagResume = new int[] {0, 0, 0, 0};
    int[] elemResume = new int[] {0, 0, 0, 0};
    String first = null;
    while (true) {
      if (UpdateCheck.expired(deadlineNanos, System.nanoTime())) throw new IOException("timeout");
      int n = in.read(buf);
      boolean eof = n < 0;
      if (!eof && n == 0) {
        // v0.1.3 audit: a stream that keeps answering 0 is stalled, not slow — refuse it instead
        // of spinning here forever.
        if (++zeroReads > MAX_ZERO_READS) throw new IOException("response stalled");
        continue;
      }
      zeroReads = 0;
      int take = 0;
      boolean overCap = false;
      if (!eof) {
        take = Math.min(n, cap - both);
        if (take < n) overCap = true;
      }
      if (take > 0) {
        both += take;
        if (len + take > data.length) {
          int size = data.length;
          while (size < len + take) size = Math.min(size * 2, cap);
          if (size < len + take) size = len + take;
          data = java.util.Arrays.copyOf(data, size);
        }
        System.arraycopy(buf, 0, data, len, take);
        len += take;
      }
      String canonical = scanCanonicalTagBytes(data, len, elemResume, eof);
      if (canonical != null) return canonical;
      if (first == null) first = scanHtmlTagBytes(data, len, tagResume, eof);
      if (eof) return first;
      if (overCap) {
        if (first != null) return first;
        throw new IOException("response too large");
      }
    }
  }

  // ---- v0.1.1: HTML construct skipping shared by both byte scanners ---------------------------

  /** Scanner modes kept in {@code st[1]}. */
  private static final int MODE_TEXT = 0;
  private static final int MODE_COMMENT = 1;
  private static final int MODE_DECL = 2;

  /**
   * Comment sub-states kept in {@code st[2]}. HTML5 closes {@code <!-->} (no content) and
   * {@code <!--->} (one leading dash) immediately; a later {@code -->} closes a normal comment,
   * and {@code --!>} (comment end bang state, v0.1.2) closes it as well.
   */
  private static final int COMMENT_START = 0;
  private static final int COMMENT_START_DASH = 1;
  private static final int COMMENT_BODY = 2;
  private static final int COMMENT_DASH = 3;
  private static final int COMMENT_DASH_DASH = 4;
  private static final int COMMENT_END_BANG = 5;

  /** Declaration sub-states kept in {@code st[2]}; {@code st[3]} marks a DOCTYPE (internal subset). */
  private static final int DECL_PLAIN = 0;
  private static final int DECL_DQ = 1;
  private static final int DECL_SQ = 2;
  private static final int DECL_SUBSET = 3;
  private static final int DECL_CDATA = 4;
  private static final int DECL_CDATA_1 = 5;
  private static final int DECL_CDATA_2 = 6;
  private static final int DECL_SUBSET_DQ = 7;
  private static final int DECL_SUBSET_SQ = 8;
  /**
   * v0.1.6: HTML5 bogus comment ({@code <?…>}, {@code <!-x …>}, {@code <![…} that is not CDATA,
   * any other {@code <!…>} and an end tag that does not start with an ASCII letter). It ends at
   * the FIRST {@code '>'} with no quote handling — unlike a DOCTYPE or CDATA, a quote inside a
   * bogus comment is plain text.
   */
  private static final int DECL_BOGUS = 9;

  private static final byte[] CDATA_OPEN = "<![CDATA[".getBytes(StandardCharsets.US_ASCII);
  private static final byte[] DOCTYPE_OPEN = "<!DOCTYPE".getBytes(StandardCharsets.US_ASCII);

  /** {@link #classifyConstruct}: more bytes are needed before the construct can be told apart. */
  private static final int CONSTRUCT_WAIT = -1;
  /** {@link #classifyConstruct}: the {@code '<'} does not open a comment or declaration. */
  private static final int CONSTRUCT_NONE = -2;

  /**
   * v0.1.1: advances through an HTML comment body starting at byte index {@code from}, keeping
   * the sub-state in {@code cs[0]}. Returns the index right after the closing {@code >}, or -1
   * while the comment is still open at the end of data[..len). The empty comments {@code <!-->}
   * and {@code <!--->} close right away as the HTML5 tokenizer does; v0.1.0 waited for a
   * {@code -->} that never came, so it swallowed the rest of the page and missed the canonical
   * link that followed. Every byte is visited once per call, so the skip stays linear.
   *
   * <p>v0.1.2: the HTML5 comment end bang state is implemented too — after two dashes a {@code !}
   * waits one byte, and a following {@code >} closes the comment ({@code --!>}). A {@code -} after
   * the bang falls back to the one-dash state and anything else back into the body, exactly as
   * the HTML5 tokenizer does; {@code <!--!>} is still an ordinary unclosed comment.
   */
  private static int skipComment(byte[] data, int from, int len, int[] cs) {
    int state = cs[0];
    for (int i = Math.max(0, from); i < len; i++) {
      int c = data[i] & 0xff;
      switch (state) {
        case COMMENT_START: // just after "<!--": '>' is the empty comment <!-->
          if (c == '>') {
            cs[0] = COMMENT_START;
            return i + 1;
          }
          state = c == '-' ? COMMENT_START_DASH : COMMENT_BODY;
          break;
        case COMMENT_START_DASH: // just after "<!--" + one '-': <!---> also closes at once
          if (c == '>') {
            cs[0] = COMMENT_START;
            return i + 1;
          }
          state = c == '-' ? COMMENT_DASH_DASH : COMMENT_BODY;
          break;
        case COMMENT_BODY:
          state = c == '-' ? COMMENT_DASH : COMMENT_BODY;
          break;
        case COMMENT_DASH:
          state = c == '-' ? COMMENT_DASH_DASH : COMMENT_BODY;
          break;
        case COMMENT_END_BANG: // just after "--!": '>' closes, '-' goes back to one dash
          if (c == '>') {
            cs[0] = COMMENT_START;
            return i + 1;
          }
          state = c == '-' ? COMMENT_DASH : COMMENT_BODY;
          break;
        default: // COMMENT_DASH_DASH: "-->" and "--!>" close; further dashes stay here
          if (c == '>') {
            cs[0] = COMMENT_START;
            return i + 1;
          }
          if (c == '!') {
            state = COMMENT_END_BANG;
            break;
          }
          state = c == '-' ? COMMENT_DASH_DASH : COMMENT_BODY;
          break;
      }
    }
    cs[0] = state;
    return -1;
  }

  /**
   * v0.1.1: advances through a declaration ({@code <!DOCTYPE …>}), a processing instruction
   * ({@code <?…?>}) or a CDATA section ({@code <![CDATA[ … ]]>}), keeping the sub-state in
   * {@code ds[0]} and whether it is a DOCTYPE ({@code ds[1]} != 0, which may carry an internal
   * subset {@code [ … ]}). Quotes are honoured so a {@code >} inside a quoted value does not end
   * it, and CDATA closes only at {@code ]]>} — a {@code >} inside a CDATA section no longer ends
   * the skip early and exposes a commented-out link to the scanner. Returns the index right after
   * the closing {@code >} / {@code ]]>}, or -1 while unfinished.
   */
  private static int skipDeclaration(byte[] data, int from, int len, int[] ds) {
    int state = ds[0];
    boolean doctype = ds[1] != 0;
    for (int i = Math.max(0, from); i < len; i++) {
      int c = data[i] & 0xff;
      switch (state) {
        case DECL_PLAIN:
          if (c == '"') state = DECL_DQ;
          else if (c == '\'') state = DECL_SQ;
          else if (c == '[' && doctype) state = DECL_SUBSET;
          else if (c == '>') {
            ds[0] = DECL_PLAIN;
            return i + 1;
          }
          break;
        case DECL_DQ:
          if (c == '"') state = DECL_PLAIN;
          break;
        case DECL_SQ:
          if (c == '\'') state = DECL_PLAIN;
          break;
        case DECL_SUBSET:
          if (c == '"') state = DECL_SUBSET_DQ;
          else if (c == '\'') state = DECL_SUBSET_SQ;
          else if (c == ']') state = DECL_PLAIN;
          break;
        case DECL_SUBSET_DQ:
          if (c == '"') state = DECL_SUBSET;
          break;
        case DECL_SUBSET_SQ:
          if (c == '\'') state = DECL_SUBSET;
          break;
        case DECL_CDATA:
          if (c == ']') state = DECL_CDATA_1;
          break;
        case DECL_CDATA_1:
          state = c == ']' ? DECL_CDATA_2 : DECL_CDATA;
          break;
        case DECL_BOGUS: // v0.1.6: bogus comment — the first '>' closes it, quotes are data
          if (c == '>') {
            ds[0] = DECL_PLAIN;
            return i + 1;
          }
          break;
        default: // DECL_CDATA_2: "]]>" closes; further ']' stay in this state
          if (c == '>') {
            ds[0] = DECL_PLAIN;
            return i + 1;
          }
          state = c == ']' ? DECL_CDATA_2 : DECL_CDATA;
          break;
      }
    }
    ds[0] = state;
    return -1;
  }

  /**
   * v0.1.1: inspects the {@code '<'} at data[lt] and decides whether it opens an HTML comment
   * ({@code <!--}), a declaration / processing instruction ({@code <!…>}, {@code <?…?>}) or a
   * CDATA section ({@code <![CDATA[…]]>}). On success fills {@code out} = {mode, sub-state,
   * declaration kind flag} and returns the index where the construct's body starts. Returns
   * {@link #CONSTRUCT_WAIT} when more bytes are needed (not at EOF) and {@link #CONSTRUCT_NONE}
   * when the {@code '<'} starts an element, a closing tag or plain text.
   */
  private static int classifyConstruct(byte[] data, int len, int lt, boolean eof, int[] out) {
    int avail = len - lt;
    if (avail < 2) return eof ? CONSTRUCT_NONE : CONSTRUCT_WAIT;
    int b1 = data[lt + 1] & 0xff;
    if (b1 == '?') {
      // v0.1.6: HTML5 parses <?… as a bogus comment ending at the first '>' (no quotes).
      out[0] = MODE_DECL;
      out[1] = DECL_BOGUS;
      out[2] = 0;
      return lt + 2;
    }
    if (b1 == '/') {
      // v0.1.6: HTML5 end tag open state. '</' + ASCII letter opens an end tag (skipped whole by
      // tagEnd); '</' + anything else is a bogus comment up to the first '>'.
      if (avail < 3) return eof ? CONSTRUCT_NONE : CONSTRUCT_WAIT;
      int e1 = data[lt + 2] & 0xff;
      if ((e1 >= 'a' && e1 <= 'z') || (e1 >= 'A' && e1 <= 'Z')) return CONSTRUCT_NONE;
      out[0] = MODE_DECL;
      out[1] = DECL_BOGUS;
      out[2] = 0;
      return lt + 2;
    }
    if (b1 != '!') return CONSTRUCT_NONE;
    if (avail < 3) return eof ? CONSTRUCT_NONE : CONSTRUCT_WAIT;
    int b2 = data[lt + 2] & 0xff;
    if (b2 == '-') {
      if (avail < 4) return eof ? CONSTRUCT_NONE : CONSTRUCT_WAIT;
      if (data[lt + 3] == '-') {
        out[0] = MODE_COMMENT;
        out[1] = COMMENT_START;
        out[2] = 0;
        return lt + 4;
      }
      out[0] = MODE_DECL; // "<!-x": a bogus comment that ends at the first '>' (no quotes)
      out[1] = DECL_BOGUS;
      out[2] = 0;
      return lt + 2;
    }
    if (b2 == '[') {
      if (avail < CDATA_OPEN.length) {
        if (!eof) return CONSTRUCT_WAIT;
        if (matchesAt(data, len, lt, CDATA_OPEN)) {
          out[0] = MODE_DECL;
          out[1] = DECL_CDATA;
          out[2] = 0;
          return lt + CDATA_OPEN.length;
        }
        out[0] = MODE_DECL; // "<![…" that is not CDATA: a bogus comment up to the first '>'
        out[1] = DECL_BOGUS;
        out[2] = 0;
        return lt + 2;
      }
      if (matchesAt(data, len, lt, CDATA_OPEN)) {
        out[0] = MODE_DECL;
        out[1] = DECL_CDATA;
        out[2] = 0;
        return lt + CDATA_OPEN.length;
      }
      out[0] = MODE_DECL;
      out[1] = DECL_BOGUS;
      out[2] = 0;
      return lt + 2;
    }
    // a DOCTYPE (internal subset aware) or a bogus comment (<!…> that ends at the first '>')
    if (!eof && avail < DOCTYPE_OPEN.length) return CONSTRUCT_WAIT;
    out[0] = MODE_DECL;
    if (matchesAt(data, len, lt, DOCTYPE_OPEN)) {
      out[1] = DECL_PLAIN;
      out[2] = 1;
    } else {
      out[1] = DECL_BOGUS;
      out[2] = 0;
    }
    return lt + 2;
  }

  /** True when data[at..at+pattern.length) is fully available and equals the ASCII pattern. */
  private static boolean matchesAt(byte[] data, int len, int at, byte[] pattern) {
    if (at < 0 || at + pattern.length > len) return false;
    for (int i = 0; i < pattern.length; i++) {
      int c = data[at + i];
      if (c >= 'a' && c <= 'z') c -= 32;
      if (c != pattern[i]) return false;
    }
    return true;
  }

  /** Index of the next {@code '<'} in data[from..len), or -1. */
  private static int indexOfLt(byte[] data, int len, int from) {
    for (int i = Math.max(0, from); i < len; i++) {
      if (data[i] == '<') return i;
    }
    return -1;
  }

  /** Advances the shared comment/declaration state for both scanners; returns true when it did. */
  private static boolean resumeConstruct(
      byte[] data, int len, int[] st, int[] cs, int[] ds, boolean[] moved) {
    moved[0] = false;
    int mode = st[1];
    if (mode == MODE_COMMENT) {
      int end = skipComment(data, st[0], len, cs);
      if (end < 0) {
        st[0] = len;
        st[1] = MODE_COMMENT;
        st[2] = cs[0];
        return true;
      }
      st[0] = end;
      st[1] = MODE_TEXT;
      moved[0] = true;
      return true;
    }
    if (mode == MODE_DECL) {
      int end = skipDeclaration(data, st[0], len, ds);
      if (end < 0) {
        st[0] = len;
        st[1] = MODE_DECL;
        st[2] = ds[0];
        st[3] = ds[1];
        return true;
      }
      st[0] = end;
      st[1] = MODE_TEXT;
      moved[0] = true;
      return true;
    }
    return false;
  }

  /**
   * v0.0.8: scans buffered bytes for a canonical release element — {@code <link rel="canonical"
   * href="…">} (attribute order and quote style free) or {@code <meta property="og:url"
   * content="…">} / {@code twitter:url} — and returns the tag of its {@code /releases/tag/} URL.
   * Elements are read up to their closing {@code '>'} only; an element whose end has not arrived
   * yet waits for the next chunk through {@code st[0]}. Returns null when no complete canonical
   * element with a valid release tag has been seen so far.
   *
   * <p>v0.1.0 audit: HTML comments ({@code <!-- … -->}), declarations ({@code <!DOCTYPE …>}) and
   * processing instructions ({@code <?…?>}) are not elements — a commented-out
   * {@code <link rel="canonical" …>} or a DOCTYPE no longer wins over the page's real canonical
   * link. The closing {@code '>'} of an element is looked for outside quoted attribute values, so
   * {@code title="a>b"} no longer cuts the element short. {@code st[1]} keeps the scanner mode
   * (0 normal, 1 comment, 2 declaration/instruction) so skipping stays linear across chunks.
   *
   * <p>v0.1.1: the comment/declaration skip is the shared chunk-safe {@link #skipComment} /
   * {@link #skipDeclaration} pair (empty comments {@code <!-->}/{@code <!--->}, CDATA ending at
   * {@code ]]>}, DOCTYPE internal subsets), entered through {@link #classifyConstruct}.
   */
  private static String scanCanonicalTagBytes(byte[] data, int len, int[] st, boolean eof) {
    int[] cs = {st[2]};
    int[] ds = {st[2], st[3]};
    int[] out = new int[3];
    boolean[] moved = new boolean[1];
    while (true) {
      if (resumeConstruct(data, len, st, cs, ds, moved)) {
        if (!moved[0]) return null;
        continue;
      }
      int from = st[0];
      if (from >= len) {
        st[0] = len;
        st[1] = MODE_TEXT;
        return null;
      }
      int lt = indexOfLt(data, len, from);
      if (lt < 0) {
        st[0] = len;
        st[1] = MODE_TEXT;
        return null;
      }
      int ctl = classifyConstruct(data, len, lt, eof, out);
      if (ctl == CONSTRUCT_WAIT) {
        st[0] = lt;
        st[1] = MODE_TEXT;
        return null;
      }
      if (ctl >= 0) {
        cs[0] = out[1];
        ds[0] = out[1];
        ds[1] = out[2];
        st[0] = ctl;
        st[1] = out[0];
        st[2] = out[1];
        st[3] = out[2];
        continue;
      }
      int kind = elementKind(data, len, lt, eof);
      if (kind < 0) {
        // Not enough bytes after '<' to tell whether this is a <link>/<meta> header yet.
        st[0] = lt;
        st[1] = MODE_TEXT;
        return null;
      }
      if (kind == 0) {
        // v0.1.6: an ordinary element tag is skipped whole with the HTML5 attribute state
        // machine (tagEnd), so a '<' inside a quoted attribute value (title="<!--",
        // data-x="<![CDATA[", title="<?php") is attribute data, not the start of a comment /
        // CDATA / declaration that would swallow the real canonical link after the element.
        int gt0 = tagEnd(data, len, lt, eof);
        if (gt0 == TAG_END_NEED_MORE) {
          st[0] = lt;
          st[1] = MODE_TEXT;
          return null;
        }
        if (gt0 == TAG_END_OVERSIZE) {
          st[0] = Math.min(len, lt + MAX_ELEMENT_BYTES);
        } else if (gt0 >= 0) {
          st[0] = gt0 + 1;
        } else {
          st[0] = lt + 1;
        }
        st[1] = MODE_TEXT;
        continue;
      }
      int limit = Math.min(len, lt + MAX_ELEMENT_BYTES);
      int gt = -1;
      // v0.1.5: the closing '>' is found with the same HTML5 attribute state machine (attrStep)
      // that reads the attributes. The old scanner treated every quote byte as a quote opener,
      // so a quote inside an unquoted value (HTML5: a literal value character) flipped it into a
      // quoted state and a later '>' no longer ended the element — the canonical link was lost.
      // v0.1.8: the tag name itself is scanned with the HTML5 tag-name state (tagNameStep), where
      // '=', '"', '\'' and '<' are tag-name characters — only whitespace, '/' and '>' end it.
      int attrState = ATTR_TAG_NAME;
      for (int i = lt + 1; i < limit; i++) {
        int c = data[i] & 0xff;
        int next = attrState == ATTR_TAG_NAME ? tagNameStep(c) : attrStep(attrState, c);
        if (next == ATTR_TAG_END) {
          gt = i;
          break;
        }
        attrState = next;
      }
      if (gt < 0) {
        if (!eof && len - lt < MAX_ELEMENT_BYTES) {
          st[0] = lt;
          st[1] = MODE_TEXT;
          return null;
        }
        // v0.1.6: an element header that never closes within MAX_ELEMENT_BYTES is skipped in one
        // step (the same rule as tagEnd's TAG_END_OVERSIZE) so a page of repeated "<link "
        // headers without a '>' stays linear instead of rescanning 4 KB per '<'.
        st[0] = len - lt >= MAX_ELEMENT_BYTES ? Math.min(len, lt + MAX_ELEMENT_BYTES) : lt + 1;
        st[1] = MODE_TEXT;
        continue;
      }
      String tag =
          kind == 1 ? canonicalFromLink(data, lt + 1, gt) : canonicalFromMeta(data, lt + 1, gt);
      st[0] = gt + 1;
      st[1] = MODE_TEXT;
      if (tag != null) return tag;
    }
  }

  /** v0.1.6: {@link #tagEnd} results. */
  private static final int TAG_END_NEED_MORE = -1;
  private static final int TAG_END_NOT_TAG = -2;
  private static final int TAG_END_OVERSIZE = -3;

  /**
   * v0.1.6: index of the {@code '>'} that closes the start tag / end tag whose {@code '<'} is at
   * data[lt], found with the same HTML5 attribute state machine ({@link #attrStep}) that reads
   * the attributes. A {@code '<'} only opens a tag when the next byte is an ASCII letter (or
   * {@code '/'} followed by one) as in the HTML5 data state; a quote in a quoted attribute value
   * is data until its closing quote and a {@code '<'} inside it is data too, so a page like
   * {@code <div title="<!--">} can never turn the attribute text into a comment / CDATA /
   * declaration that swallows the canonical link after the element.
   *
   * <p>Returns the index of {@code '>'}, {@link #TAG_END_NEED_MORE} when the tag is not complete
   * in this chunk yet (not at EOF), {@link #TAG_END_NOT_TAG} when the {@code '<'} does not open a
   * tag, and {@link #TAG_END_OVERSIZE} when a tag opener has no {@code '>'} within
   * {@link #MAX_ELEMENT_BYTES} (the caller skips that window in one step, so a page of unclosed
   * {@code <a } tags stays linear).
   */
  private static int tagEnd(byte[] data, int len, int lt, boolean eof) {
    int avail = len - lt;
    if (avail < 2) return eof ? TAG_END_NOT_TAG : TAG_END_NEED_MORE;
    int b1 = data[lt + 1] & 0xff;
    int nameAt = lt + 1;
    if (b1 == '/') {
      if (avail < 3) return eof ? TAG_END_NOT_TAG : TAG_END_NEED_MORE;
      nameAt = lt + 2;
    }
    int first = data[nameAt] & 0xff;
    if (!((first >= 'a' && first <= 'z') || (first >= 'A' && first <= 'Z'))) {
      return TAG_END_NOT_TAG;
    }
    int limit = Math.min(len, lt + MAX_ELEMENT_BYTES);
    // v0.1.8: the element (or end-tag) name runs in the HTML5 tag-name state. The attribute
    // state machine must not be used from the first letter on: there '=' after the name starts a
    // value and a quote opens a quoted value, but in HTML5 `=`, `"`, `\'` and `<` are tag-name
    // characters. So `<a="x><link rel="canonical" …>` is a complete `<a="x` tag ended by the
    // first '>' (the real <link> after it is read) instead of one quoted value that swallowed
    // the canonical link.
    int state = ATTR_TAG_NAME;
    for (int i = nameAt; i < limit; i++) {
      int c = data[i] & 0xff;
      int next = state == ATTR_TAG_NAME ? tagNameStep(c) : attrStep(state, c);
      if (next == ATTR_TAG_END) return i;
      state = next;
    }
    if (!eof && len - lt < MAX_ELEMENT_BYTES) return TAG_END_NEED_MORE;
    return TAG_END_OVERSIZE;
  }

  /** 1 = {@code <link …>}, 2 = {@code <meta …>}, 0 = another element, -1 = need more bytes. */
  private static int elementKind(byte[] data, int len, int lt, boolean eof) {
    int avail = len - lt;
    if (avail < 6 && !eof) return -1;
    if (avail >= 6 && matchesElementName(data, lt + 1, len, "link")) return 1;
    if (avail >= 6 && matchesElementName(data, lt + 1, len, "meta")) return 2;
    return 0;
  }

  /** True when data[at..] starts with {@code name} (ASCII, case-insensitive) + blank or '>' or '/'. */
  private static boolean matchesElementName(byte[] data, int at, int len, String name) {
    int n = name.length();
    if (at + n > len) return false;
    for (int i = 0; i < n; i++) {
      int c = data[at + i] & 0xff;
      if (c >= 'A' && c <= 'Z') c += 32;
      if (c != name.charAt(i)) return false;
    }
    if (at + n == len) return true;
    int after = data[at + n] & 0xff;
    return isAsciiSpace(after) || after == '>' || after == '/';
  }

  /** Tag from a {@code <link …>} header when its rel includes canonical and its href is a release URL. */
  private static String canonicalFromLink(byte[] data, int start, int end) {
    String rel = elementAttr(data, start, end, "rel");
    if (rel == null || !hasRelToken(rel, "canonical")) return null;
    String href = elementAttr(data, start, end, "href");
    if (href == null) return null;
    return tagFromReleaseLocation(href);
  }

  /** Tag from a {@code <meta property="og:url" content="…">} (or twitter:url) header. */
  private static String canonicalFromMeta(byte[] data, int start, int end) {
    String prop = elementAttr(data, start, end, "property");
    if (prop == null) prop = elementAttr(data, start, end, "name");
    if (prop == null) return null;
    String p = prop.trim();
    // v0.1.6: ASCII-only comparison (equalsIgnoreCase folded dotless ı / İ into i and matched
    // "tw\u0131tter:url").
    if (!asciiEqualsIgnoreCase(p, 0, p.length(), "og:url")
        && !asciiEqualsIgnoreCase(p, 0, p.length(), "twitter:url")) return null;
    String content = elementAttr(data, start, end, "content");
    if (content == null) return null;
    return tagFromReleaseLocation(content);
  }

  /**
   * v0.1.6: true when {@code rel} holds {@code want} as one of its space-separated tokens.
   * Tokens are split on HTML ASCII whitespace (TAB, LF, FF, CR, SPACE) only and compared with an
   * ASCII-only case fold: {@code String.equalsIgnoreCase} would also accept non-ASCII lookalikes
   * such as dotless ı (U+0131), İ (U+0130) or the Kelvin sign, and the regex {@code \s} treated
   * the vertical tab (U+000B) as a separator although HTML5 does not. A token such as
   * {@code canon\uFFFDcal} (a malformed byte decoded to U+FFFD) never matches.
   */
  private static boolean hasRelToken(String rel, String want) {
    int n = rel.length();
    int i = 0;
    while (i < n) {
      while (i < n && isHtmlSpace(rel.charAt(i))) i++;
      int start = i;
      while (i < n && !isHtmlSpace(rel.charAt(i))) i++;
      if (i > start && asciiEqualsIgnoreCase(rel, start, i, want)) return true;
    }
    return false;
  }

  /** HTML5 ASCII whitespace: TAB, LF, FF, CR, SPACE (U+000B is NOT whitespace in HTML5). */
  private static boolean isHtmlSpace(char c) {
    return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\f';
  }

  /** v0.1.6: ASCII-only case-insensitive equality of a CharSequence region (no Unicode folding). */
  private static boolean asciiEqualsIgnoreCase(CharSequence s, int from, int to, String name) {
    if (to - from != name.length()) return false;
    for (int i = 0; i < name.length(); i++) {
      char c = s.charAt(from + i);
      if (c >= 'A' && c <= 'Z') c = (char) (c + 32);
      if (c != name.charAt(i)) return false;
    }
    return true;
  }

  /** HTML5 attribute tokenizer states (v0.1.5); kept in the local {@code state} of the scanner. */
  private static final int ATTR_BEFORE_NAME = 0;
  private static final int ATTR_NAME = 1;
  private static final int ATTR_AFTER_NAME = 2;
  private static final int ATTR_BEFORE_VALUE = 3;
  private static final int ATTR_VALUE_DQ = 4;
  private static final int ATTR_VALUE_SQ = 5;
  private static final int ATTR_VALUE_UNQUOTED = 6;
  private static final int ATTR_AFTER_VALUE = 7;
  private static final int ATTR_SELF_CLOSING = 8;
  /** {@link #attrStep} result: this byte closed the start tag ('>' outside a quoted value). */
  private static final int ATTR_TAG_END = 9;
  /**
   * v0.1.8: HTML5 tag name state (element name and end-tag name). '=', '"', '\'' and '<' are
   * ordinary tag-name characters here (parse errors in HTML5, still name bytes); only ASCII
   * whitespace, '/' and '>' leave the state.
   */
  private static final int ATTR_TAG_NAME = 10;

  /** v0.1.8: one byte of the HTML5 tag-name state, starting at the first name letter. */
  private static int tagNameStep(int c) {
    if (isAsciiSpace(c)) return ATTR_BEFORE_NAME;
    if (c == '/') return ATTR_SELF_CLOSING;
    if (c == '>') return ATTR_TAG_END;
    return ATTR_TAG_NAME;
  }

  /**
   * v0.1.5: one byte of the HTML5 attribute tokenizer (before attribute name / attribute name /
   * after attribute name / before attribute value / double-quoted value / single-quoted value /
   * unquoted value / after attribute value (quoted) / self-closing start tag). Returns the next
   * state, or {@link #ATTR_TAG_END} when the byte closes the start tag.
   *
   * <p>Rule by rule, the HTML5 tokenizer behavior this encodes:
   *
   * <ul>
   *   <li>a quote only opens a quoted value right after {@code =} (whitespace allowed between);
   *   <li>a closed quote moves to the after-value state, so the next quote is ordinary data and
   *       a new attribute may start right there ({@code rel="canonical"href="…"});
   *   <li>an unquoted value ends at ASCII whitespace or {@code >} and a quote inside it is a
   *       literal character (parse error, but data) — it never opens a quoted state;
   *   <li>{@code >} in any non-quoted state closes the start tag; {@code >} inside a quoted value
   *       stays data;
   *   <li>{@code /} in a name/value boundary goes to the self-closing state, where a following
   *       {@code >} closes the tag and anything else reconsumes in before-attribute-name.
   * </ul>
   */
  private static int attrStep(int state, int c) {
    boolean ws = isAsciiSpace(c);
    switch (state) {
      case ATTR_BEFORE_NAME:
        if (ws) return ATTR_BEFORE_NAME;
        if (c == '/') return ATTR_SELF_CLOSING;
        if (c == '>') return ATTR_TAG_END;
        return ATTR_NAME;
      case ATTR_NAME:
        if (ws) return ATTR_AFTER_NAME;
        if (c == '/') return ATTR_SELF_CLOSING;
        if (c == '=') return ATTR_BEFORE_VALUE;
        if (c == '>') return ATTR_TAG_END;
        return ATTR_NAME;
      case ATTR_AFTER_NAME:
        if (ws) return ATTR_AFTER_NAME;
        if (c == '/') return ATTR_SELF_CLOSING;
        if (c == '=') return ATTR_BEFORE_VALUE;
        if (c == '>') return ATTR_TAG_END;
        return ATTR_NAME; // reconsume in before-attribute-name: a new attribute starts here
      case ATTR_BEFORE_VALUE:
        if (ws) return ATTR_BEFORE_VALUE;
        if (c == '"') return ATTR_VALUE_DQ;
        if (c == '\'') return ATTR_VALUE_SQ;
        if (c == '>') return ATTR_TAG_END;
        return ATTR_VALUE_UNQUOTED;
      case ATTR_VALUE_DQ:
        return c == '"' ? ATTR_AFTER_VALUE : ATTR_VALUE_DQ;
      case ATTR_VALUE_SQ:
        return c == '\'' ? ATTR_AFTER_VALUE : ATTR_VALUE_SQ;
      case ATTR_VALUE_UNQUOTED:
        if (ws) return ATTR_BEFORE_NAME;
        if (c == '>') return ATTR_TAG_END;
        return ATTR_VALUE_UNQUOTED;
      case ATTR_AFTER_VALUE:
        if (ws) return ATTR_BEFORE_NAME;
        if (c == '/') return ATTR_SELF_CLOSING;
        if (c == '>') return ATTR_TAG_END;
        // after attribute value (quoted): reconsume in before-attribute-name
        return ATTR_NAME;
      default: // ATTR_SELF_CLOSING: '>' closes, anything else reconsumes in before-name
        if (c == '>') return ATTR_TAG_END;
        return attrStep(ATTR_BEFORE_NAME, c);
    }
  }

  /**
   * v0.0.8: value of attribute {@code name} in the element bytes [start, end) (inside the
   * {@code < … >} brackets), or null when the attribute is absent. Attribute names are matched
   * ASCII case-insensitively; quoted (single or double) and unquoted values are supported. The
   * value is decoded as UTF-8 (malformed bytes become U+FFFD, never an exception).
   *
   * <p>v0.1.5: names and values are tokenized with the same HTML5 attribute state machine
   * ({@link #attrStep}) that finds the element's closing {@code '>'}. Whitespace around {@code =}
   * and a quote right after {@code =} are allowed; a single-quoted {@code rel='canonical'} is read
   * like the double-quoted form; a closed quote leaves the after-value state, so
   * {@code <link rel="canonical"href="…">} (no space between them) still reads both attributes
   * and a quote after a closed quote never re-opens a value; a quote inside an unquoted value is
   * a literal value character; an attribute without {@code =} has the empty-string value and a
   * duplicate attribute keeps its first occurrence (later duplicates are dropped, as in HTML5).
   */
  private static String elementAttr(byte[] data, int start, int end, String name) {
    int i = start;
    // v0.1.8: the element's tag name is not an attribute. The HTML5 tag-name state keeps '=',
    // '"', '\'' and '<' inside the name, so consume it up to whitespace, '/' or '>' before
    // reading attributes (previously "link" was parsed as a bogus attribute whose trailing
    // whitespace went to the after-attribute-name state, where '=' means a value).
    while (i < end) {
      int c = data[i] & 0xff;
      if (isAsciiSpace(c) || c == '/' || c == '>') break;
      i++;
    }
    while (i < end) {
      int c = data[i] & 0xff;
      // before attribute name: whitespace and self-closing slashes separate attributes
      while (i < end && (isAsciiSpace(c) || c == '/')) {
        i++;
        c = i < end ? data[i] & 0xff : 0;
      }
      if (i >= end || c == '>') return null;
      int nameStart = i;
      int state;
      if (c == '=') {
        // HTML5: '=' in before-attribute-name starts an attribute name containing '='; such a
        // name can never equal rel/href/… — keep it inside the name so it is not split.
        state = ATTR_NAME;
        i++;
      } else {
        state = attrStep(ATTR_BEFORE_NAME, c); // ATTR_NAME
      }
      int next = state;
      while (i < end) {
        c = data[i] & 0xff;
        next = attrStep(state, c);
        if (next != ATTR_NAME) break;
        i++;
        state = ATTR_NAME;
      }
      int nameEnd = i;
      boolean matches =
          nameEnd - nameStart == name.length() && equalsAsciiIgnoreCase(data, nameStart, nameEnd, name);
      if (i >= end) return matches ? "" : null;
      if (next == ATTR_TAG_END) return matches ? "" : null;
      if (next == ATTR_SELF_CLOSING) {
        // value-less attribute followed by '/': HTML5 empty-string value
        if (matches) return "";
        i++;
        continue;
      }
      if (next == ATTR_AFTER_NAME) {
        while (i < end && isAsciiSpace(data[i] & 0xff)) i++;
        if (i >= end) return matches ? "" : null;
        if (data[i] != '=') {
          // attribute without '=': HTML5 gives it the empty string value
          if (matches) return "";
          continue;
        }
      }
      // ATTR_BEFORE_VALUE: data[i] is '='
      i++;
      while (i < end && isAsciiSpace(data[i] & 0xff)) i++;
      if (i >= end) return matches ? "" : null;
      c = data[i] & 0xff;
      if (c == '>') return matches ? "" : null;
      int valStart;
      int valEnd;
      if (c == '"' || c == '\'') {
        int qState = c == '"' ? ATTR_VALUE_DQ : ATTR_VALUE_SQ;
        int j = i + 1;
        while (j < end && attrStep(qState, data[j] & 0xff) == qState) j++;
        valStart = i + 1;
        valEnd = j;
        i = j < end ? j + 1 : end;
      } else {
        int j = i;
        while (j < end && attrStep(ATTR_VALUE_UNQUOTED, data[j] & 0xff) == ATTR_VALUE_UNQUOTED) j++;
        valStart = i;
        valEnd = j;
        i = j;
      }
      if (matches) {
        // v0.1.7: HTML5 attribute values decode numeric character references (&#47; & etc.).
        return valEnd <= valStart
            ? ""
            : decodeNumericRefs(new String(data, valStart, valEnd - valStart, StandardCharsets.UTF_8));
      }
    }
    return null;
  }

  /**
   * v0.1.7: decodes HTML5 numeric character references in an attribute value — {@code &#65;} /
   * {@code &#x41;} (decimal or hex, upper- or lower-case {@code x}, trailing {@code ;} optional)
   * — with the HTML5 numeric character reference end state:
   *
   * <ul>
   *   <li>{@code &#0;}, a surrogate ({@code 0xD800–0xDFFF}) and anything above {@code 0x10FFFF}
   *       become U+FFFD (never a NUL or a lone surrogate that could sneak past a comparison);
   *   <li>the C1 controls {@code 0x80–0x9F} map through the windows-1252 table HTML5 mandates
   *       ({@code &#128;} → € U+20AC, {@code &#x99;} → ™, …; the five unmapped codes 0x81, 0x8D,
   *       0x8F, 0x90, 0x9D stay as they are);
   *   <li>in an attribute value the historical rule applies: a reference WITHOUT the trailing
   *       {@code ;} that is followed by {@code =} or an ASCII alphanumeric is NOT decoded (so
   *       {@code href="/releases/tag/v1&#65=2"} stays literal), while one followed by a quote, a
   *       space or the end of the value is;
   *   <li>{@code &#} / {@code &#x} with no digits, a full-width digit ({@code &#４７;}) and a
   *       non-ASCII letter stay literal — only ASCII digits are read.
   * </ul>
   *
   * <p>Named references ({@code &amp;}, {@code &sol;}, …) are deliberately left as written: the
   * scanner only needs the numeric forms to stay spec-correct on attribute values, and the tag /
   * rel checks after decoding accept only plain ASCII anyway. A reference that decodes to U+FFFD
   * or a lookalike can never match a release tag or {@code canonical}. Every character is
   * visited once (linear), and the digit run is saturated at 0x110000 so a 1 MB run of digits
   * cannot overflow the accumulator.
   */
  static String decodeNumericRefs(String raw) {
    if (raw == null || raw.indexOf('&') < 0) return raw == null ? "" : raw;
    StringBuilder sb = new StringBuilder(raw.length());
    int n = raw.length();
    for (int i = 0; i < n; i++) {
      char c = raw.charAt(i);
      if (c != '&' || i + 2 >= n || raw.charAt(i + 1) != '#') {
        sb.append(c);
        continue;
      }
      int j = i + 2;
      boolean hex = raw.charAt(j) == 'x' || raw.charAt(j) == 'X';
      if (hex) j++;
      int digitsStart = j;
      int base = hex ? 16 : 10;
      int value = 0;
      while (j < n) {
        int d = refDigit(raw.charAt(j), hex);
        if (d < 0) break;
        if (value <= 0x10FFFF) {
          value = value * base + d;
          if (value > 0x10FFFF) value = 0x110000;
        }
        j++;
      }
      if (j == digitsStart) {
        // "&#" / "&#x" with no ASCII digit is not a character reference: literal text.
        sb.append(c);
        continue;
      }
      boolean semicolon = j < n && raw.charAt(j) == ';';
      char next = j < n ? raw.charAt(j) : 0;
      if (!semicolon && (next == '=' || isAsciiAlnum(next))) {
        // HTML5 historical attribute rule: an unterminated reference before '=' or a letter/digit
        // stays literal.
        sb.append(c);
        continue;
      }
      sb.appendCodePoint(numericRefCodePoint(value));
      i = semicolon ? j : j - 1;
    }
    return sb.toString();
  }

  /** One ASCII digit of {@code &#…} (decimal) or {@code &#x…} (hex), or -1. */
  private static int refDigit(char c, boolean hex) {
    if (c >= '0' && c <= '9') return c - '0';
    if (hex) {
      if (c >= 'a' && c <= 'f') return c - 'a' + 10;
      if (c >= 'A' && c <= 'F') return c - 'A' + 10;
    }
    return -1;
  }

  private static boolean isAsciiAlnum(char c) {
    return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
  }

  /** HTML5 numeric character reference end state → code point. */
  private static int numericRefCodePoint(int value) {
    if (value == 0 || value > 0x10FFFF || (value >= 0xD800 && value <= 0xDFFF)) return 0xFFFD;
    if (value >= 0x80 && value <= 0x9F) {
      switch (value) {
        case 0x80: return 0x20AC;
        case 0x82: return 0x201A;
        case 0x83: return 0x0192;
        case 0x84: return 0x201E;
        case 0x85: return 0x2026;
        case 0x86: return 0x2020;
        case 0x87: return 0x2021;
        case 0x88: return 0x02C6;
        case 0x89: return 0x2030;
        case 0x8A: return 0x0160;
        case 0x8B: return 0x2039;
        case 0x8C: return 0x0152;
        case 0x8E: return 0x017D;
        case 0x91: return 0x2018;
        case 0x92: return 0x2019;
        case 0x93: return 0x201C;
        case 0x94: return 0x201D;
        case 0x95: return 0x2022;
        case 0x96: return 0x2013;
        case 0x97: return 0x2014;
        case 0x98: return 0x02DC;
        case 0x99: return 0x2122;
        case 0x9A: return 0x0161;
        case 0x9B: return 0x203A;
        case 0x9C: return 0x0153;
        case 0x9E: return 0x017E;
        case 0x9F: return 0x0178;
        default: return value; // 0x81, 0x8D, 0x8F, 0x90, 0x9D are not mapped by windows-1252
      }
    }
    return value;
  }

  private static boolean equalsAsciiIgnoreCase(byte[] data, int from, int to, String name) {
    if (to - from != name.length()) return false;
    for (int i = 0; i < name.length(); i++) {
      int c = data[from + i] & 0xff;
      if (c >= 'A' && c <= 'Z') c += 32;
      if (c != name.charAt(i)) return false;
    }
    return true;
  }

  /** HTML5 ASCII whitespace: TAB, LF, FF, CR, SPACE (v0.1.6: the vertical tab U+000B removed). */
  private static boolean isAsciiSpace(int c) {
    return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\f';
  }

  /**
   * v0.0.7: scans buffered bytes for a complete {@code /releases/tag/<tag>} candidate. Returns the
   * tag only when its character run ends with a real delimiter (or end of stream); a run that
   * touches the end of a partial buffer waits for the next chunk via {@code st[0]}.
   *
   * <p>v0.1.0 audit: HTML comments ({@code <!-- … -->}) are skipped here too, so a commented-out
   * link ({@code <!-- <a href="/releases/tag/v0.0.1">…</a> -->}) no longer becomes the fallback
   * tag when the page has no canonical element. {@code st[1]} holds the mode (0 normal, 1 in
   * comment) so the skip stays linear across chunks, and a character run longer than
   * {@link #MAX_TAG_BYTES} is skipped in one step instead of being re-read on every chunk.
   *
   * <p>v0.1.1: the fallback scan now uses the same construct skipper as the canonical scan, so
   * links inside {@code <!DOCTYPE …>}, processing instructions and CDATA sections are skipped
   * too, and the empty comments {@code <!-->} / {@code <!--->} no longer hide the links after
   * them. The next {@code '<'} is cached for the buffer, so a page with many markers and no tags
   * still scans each byte once (linear time).
   *
   * <p>v0.1.6: an element start/end tag is skipped whole with {@link #tagEnd} (the HTML5 attribute
   * state machine). The {@code /releases/tag/} marker is still searched inside the tag's own
   * bytes ({@code href="/releases/tag/…"}) exactly like the old text scan, but a {@code '<'}
   * inside a quoted attribute value (e.g. {@code title="<!--"}) is no longer tried as a comment,
   * CDATA section or declaration that swallowed the links after the tag.
   */
  private static String scanHtmlTagBytes(byte[] data, int len, int[] st, boolean eof) {
    final int markerLen = RELEASE_TAG_MARKER.length;
    int[] cs = {st[2]};
    int[] ds = {st[2], st[3]};
    int[] out = new int[3];
    boolean[] moved = new boolean[1];
    boolean[] waiting = new boolean[1];
    int ltCache = -2; // index of the next '<' from ltCacheFrom, or -1 for "none in this buffer"
    int ltCacheFrom = -1;
    while (true) {
      if (resumeConstruct(data, len, st, cs, ds, moved)) {
        if (!moved[0]) return null;
        continue;
      }
      int from = st[0];
      if (from < 0) from = 0;
      int lt;
      if (ltCache == -1) {
        lt = -1;
      } else if (ltCache >= from) {
        lt = ltCache;
      } else {
        lt = indexOfLt(data, len, from);
        ltCache = lt;
        ltCacheFrom = from;
      }
      int limit = lt < 0 ? len : lt;
      String hit = markerInSpan(data, len, from, limit, eof, st, waiting);
      if (hit != null) return hit;
      if (waiting[0]) return null;
      if (lt < 0) {
        // Keep the tail that could be the start of a marker split across two chunks (a split
        // "<!" / "<!--" is shorter and is caught by CONSTRUCT_WAIT at its '<' instead).
        st[0] = Math.max(from, len - (markerLen - 1));
        st[1] = MODE_TEXT;
        return null;
      }
      int ctl = classifyConstruct(data, len, lt, eof, out);
      if (ctl == CONSTRUCT_WAIT) {
        st[0] = lt;
        st[1] = MODE_TEXT;
        return null;
      }
      if (ctl >= 0) {
        cs[0] = out[1];
        ds[0] = out[1];
        ds[1] = out[2];
        st[0] = ctl;
        st[1] = out[0];
        st[2] = out[1];
        st[3] = out[2];
        continue;
      }
      // v0.1.6: an element start/end tag is skipped whole (see the class comment).
      int tagEndAt = tagEnd(data, len, lt, eof);
      if (tagEndAt == TAG_END_NEED_MORE) {
        // The tag header is not complete yet. The bytes seen so far can still hold a complete
        // candidate (an href whose closing quote already arrived — e.g. a scan budget ending
        // right after it); look inside the partial tag before waiting for the next chunk.
        waiting[0] = false;
        String partial = markerInSpan(data, len, lt + 1, len, eof, st, waiting);
        if (partial != null) return partial;
        if (waiting[0]) return null;
        st[0] = lt;
        st[1] = MODE_TEXT;
        return null;
      }
      if (tagEndAt >= 0 || tagEndAt == TAG_END_OVERSIZE) {
        int spanEnd = tagEndAt >= 0 ? tagEndAt : Math.min(len, lt + MAX_ELEMENT_BYTES);
        waiting[0] = false;
        String inner = markerInSpan(data, len, lt + 1, spanEnd, eof, st, waiting);
        if (inner != null) return inner;
        if (waiting[0]) return null;
        st[0] = tagEndAt >= 0 ? tagEndAt + 1 : spanEnd;
        st[1] = MODE_TEXT;
        continue;
      }
      st[0] = lt + 1;
      st[1] = MODE_TEXT;
    }
  }

  /**
   * v0.1.6: scans data[from..spanEnd) for the first complete, delimiter-terminated
   * {@code /releases/tag/<tag>} candidate (the fallback rule that used to sit inline in
   * {@link #scanHtmlTagBytes}). Returns the tag, or null; sets {@code waiting[0]} (and
   * {@code st[0]} to the candidate start) when the run touches the end of a partial buffer and
   * more bytes are needed, and advances {@code st[0]} past an absurdly long run the same way the
   * inline scan did.
   */
  private static String markerInSpan(
      byte[] data, int len, int from, int spanEnd, boolean eof, int[] st, boolean[] waiting) {
    final int markerLen = RELEASE_TAG_MARKER.length;
    waiting[0] = false;
    int pos = Math.max(0, from);
    while (true) {
      int at = indexOfMarker(data, len, pos, spanEnd);
      if (at < 0) return null;
      int start = at + markerLen;
      int p = start;
      while (p < len && isTagByte(data[p])) p++;
      if (p - start > MAX_TAG_BYTES) {
        // v0.1.0 audit: an absurdly long character run is not a release tag. Skip it in one
        // step (no marker can start inside it — '/' is not a tag byte) so a hostile page
        // cannot make the scan quadratic by re-reading the run on every chunk.
        pos = p < len ? p : Math.max(start, len - (markerLen - 1));
        continue;
      }
      if (p == len && !eof) {
        // The run reaches the end of what has been read: the tag may continue in the next chunk.
        st[0] = at;
        st[1] = MODE_TEXT;
        waiting[0] = true;
        return null;
      }
      if (p > start) {
        boolean delimiter = p == len || isTagDelimiter(data[p]);
        if (delimiter) {
          st[0] = at;
          st[1] = MODE_TEXT;
          return new String(data, start, p - start, StandardCharsets.US_ASCII);
        }
      }
      pos = start;
    }
  }

  /**
   * Index of the next {@code /releases/tag/} marker that starts before {@code limit} (the whole
   * marker must end by {@code limit}), or -1.
   */
  private static int indexOfMarker(byte[] data, int len, int from, int limit) {
    int m = RELEASE_TAG_MARKER.length;
    int end = Math.min(len, limit);
    int last = end - m;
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
   * v0.2.6 (PadFont v1.2.9 cross-patch): finds the latest tag inside a 200 {@code /releases/latest}
   * HTML body. Only links of THIS repository's {@code /WaraGe/PadGuard/releases/tag/<tag>} path
   * are accepted; the tag ends at the first non-tag character (a closing quote, '>', '?', '#',
   * '/', whitespace …) and must be version-like. A link to another repository's release or a bogus
   * tag is skipped; null when nothing valid is found.
   */
  public static String tagFromLatestPageBody(String body) {
    if (body == null) return null;
    final String marker = "/" + REPO + "/releases/tag/";
    int from = 0;
    while (true) {
      int i = body.indexOf(marker, from);
      if (i < 0) return null;
      int start = i + marker.length();
      int end = start;
      while (end < body.length() && isTagChar(body.charAt(end))) end++;
      if (end > start) {
        // v0.2.6 audit: a tag must end at a real delimiter — an opaque segment such as
        // v0.2%206 or v0.2.6.foo%20bad is skipped as a whole instead of yielding its prefix.
        char next = end < body.length() ? body.charAt(end) : '\0';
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
          String t = body.substring(start, end);
          if (!t.isEmpty() && isVersionLike(normalizeVersion(t))) return t;
        }
      }
      // advance past this marker only (a later valid link may still follow)
      from = start;
    }
  }

  /**
   * v0.0.5: finds the latest release tag inside an HTML page (the 200-response fallback path used
   * when a proxy already resolved {@code /releases/latest}). A real href ends at a delimiter
   * (quote, angle bracket, '?', '#', '/', whitespace…); an opaque path such as
   * {@code /releases/tag/v1%20bad} is skipped and the scan continues to the next link.
   * v0.2.6: only this repository's /WaraGe/PadGuard/releases/tag/ path counts.
   */
  public static String tagFromHtml(String body) {
    if (body == null) return null;
    final String marker = "/" + REPO + "/releases/tag/";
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
    // v0.3.2 (PadCTS v1.3.8 cross-patch): only the canonical lower-case v<version> tag builds a
    // release — the download URLs must pass releaseDownloadPath() / isAllowedDownloadUrl().
    if (!canonicalReleaseTag(t)) {
      throw new IOException("bad release tag " + PhantomProcess.oneLine(t, 80));
    }
    String version = normalizeVersion(t);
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

  /**
   * v0.2.6 (PadFont v1.2.9 cross-patch): GETs a small text resource (the .sha256 asset) from a
   * GitHub release download URL with every redirect hop validated by
   * {@link #isAllowedDownloadUrl(String)} — https GitHub hosts only, at most
   * {@link #MAX_DOWNLOAD_REDIRECTS} hops. Used by the in-app update flow.
   */
  public static String httpGetAllowedString(String url, int connectTimeoutMs, int readTimeoutMs)
      throws IOException {
    HttpURLConnection c = openAllowedDownload(url, connectTimeoutMs, readTimeoutMs);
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

  /** Maximum redirect hops followed by an update download / .sha256 read (v0.2.6). */
  public static final int MAX_DOWNLOAD_REDIRECTS = 5;

  /**
   * v0.2.6 (PadFont v1.2.8/v1.2.9 cross-patch), hardened in v0.2.8 (PadCTS v1.3.2 / SmoothOS
   * v0.4.2 cross-patch): update downloads and every redirect hop must be https on GitHub's
   * release hosts only — the asset URL comes from GitHub's API JSON / the release naming rule,
   * and GitHub redirects release downloads to {@code release-assets.githubusercontent.com}.
   *
   * <p>v0.2.8: the URL is also held to the same literal-path and character rules as the check
   * API — {@link #hasUrlSafeChars}, the 2,048-character cap and {@link #hasSafePath} on the path
   * (no dot segments, no percent/backslash/space escapes) — and the github.com / api.github.com
   * paths must belong to THIS repository ({@code /WaraGe/PadGuard/releases/download/...},
   * {@code /repos/WaraGe/PadGuard/...}). The signed githubusercontent asset URL keeps its query
   * string (not part of the path, so the ~947-char signed Location passes) and its literal path
   * is checked too ({@code /github-production-release-asset/...}). A tampered redirect (other
   * scheme, host, {@code user@host} or non-standard port) is refused before any byte is written.
   * The http loopback branch stays as the desktop test-server seam only: parse-time
   * {@link #trustedReleaseAssetUrl(String)} accepts only this repo's https github.com URLs, and
   * a GitHub redirect never points at loopback.
   */
  public static boolean isAllowedDownloadUrl(String url) {
    if (url == null) return false;
    String raw = url.trim();
    if (raw.isEmpty() || raw.length() > DOWNLOAD_URL_MAX || !raw.equals(url)) return false;
    if (!hasUrlSafeChars(raw)) return false;
    try {
      URL u = new URL(url);
      if (u.getUserInfo() != null) return false;
      String host = u.getHost();
      if (host == null || host.isEmpty()) return false;
      host = host.toLowerCase(Locale.ROOT);
      String path = u.getPath();
      if (!hasSafePath(path)) return false;
      // Loopback HTTP is only the local test server seam (see the method note above).
      boolean loopback = host.equals("127.0.0.1") || host.equals("localhost") || host.equals("[::1]");
      if (loopback) return "http".equalsIgnoreCase(u.getProtocol()) || "https".equalsIgnoreCase(u.getProtocol());
      int port = u.getPort();
      if (port != -1 && port != 443) return false;
      if (!"https".equalsIgnoreCase(u.getProtocol())) return false;
      if (host.equals("github.com")) {
        // v0.3.0 (SmoothOS v0.4.5 · PayCal v0.5.1 cross-patch): the prefix-only check admitted
        // any asset/tag/nested path under this repo's releases; bind it to exactly
        // v<version>/PadGuard-<version>.apk[.sha256]. The typed github.com / api.github.com
        // release endpoints are built without a query or fragment, so those are refused here
        // (only the signed githubusercontent redirect keeps its query string).
        if (u.getQuery() != null || u.getRef() != null) return false;
        return releaseDownloadPath(path);
      }
      if (host.equals("api.github.com")) {
        // v0.3.0 (SmoothOS v0.4.6 · PadRemote v0.1.24 cross-patch): releases endpoints only.
        if (u.getQuery() != null || u.getRef() != null) return false;
        return isAllowedReleasesApiPath(path);
      }
      // v0.2.9 (PadCTS v1.3.3 / PadFont v1.3.2 cross-patch): exact hosts only — GitHub redirects
      // release assets to release-assets.githubusercontent.com, and objects.githubusercontent.com
      // is the other documented asset host; signed query strings (expiry, signature, jwt) are not
      // part of the path. The old *.githubusercontent.com suffix also admitted raw / user-images /
      // gist hosts, which a release asset never comes from.
      return host.equals("objects.githubusercontent.com")
          || host.equals("release-assets.githubusercontent.com");
    } catch (Exception e) {
      return false;
    }
  }

  /**
   * v0.2.8 (PadCTS v1.3.2 cross-patch): downloads a small resource into memory (manual redirects
   * up to {@link #MAX_REDIRECT_HOPS}, 8 s connect / 30 s read timeout, {@link #MAX_DOWNLOAD_BYTES}
   * cap), validating the first URL and every redirect hop with {@link #isAllowedDownloadUrl}.
   * Never throws — returns null on any refusal, redirect-policy block, HTTP error or stall.
   */
  public static byte[] downloadBytes(String url) {
    return downloadBytes(
        url,
        new java.util.function.Predicate<String>() {
          @Override
          public boolean test(String target) {
            return isAllowedDownloadUrl(target);
          }
        });
  }

  /**
   * v0.2.8 test seam: {@link #downloadBytes(String)} with an injectable hop policy (the desktop
   * tests run a local HTTP server and permit only their own 127.0.0.1 URLs, so every blocked hop
   * can be observed). The policy is checked for the first URL and for every resolved Location
   * before any connection to that hop is opened; at most {@link #MAX_REDIRECT_HOPS} requests are
   * made (a redirect loop stops after the fifth, with no sixth request).
   */
  static byte[] downloadBytes(String url, java.util.function.Predicate<String> allowed) {
    HttpURLConnection conn = null;
    try {
      String target = url;
      for (int hop = 0; hop < MAX_REDIRECT_HOPS; hop++) {
        if (allowed == null || target == null || !allowed.test(target)) return null;
        URL u = new URL(target);
        conn = (HttpURLConnection) u.openConnection();
        conn.setConnectTimeout(TIMEOUT_MS);
        conn.setReadTimeout(DOWNLOAD_READ_TIMEOUT_MS);
        conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        int code = conn.getResponseCode();
        if (isRedirect(code)) {
          String loc = conn.getHeaderField("Location");
          if (loc == null) loc = conn.getHeaderField("location");
          conn.disconnect();
          conn = null;
          if (loc == null || loc.trim().isEmpty()) return null;
          String rawLoc = loc.trim();
          if (!hasUrlSafeChars(rawLoc)) return null;
          target = new URL(u, rawLoc).toString();
          continue;
        }
        if (code != 200) return null;
        try (InputStream in = conn.getInputStream()) {
          ByteArrayOutputStream out = new ByteArrayOutputStream();
          byte[] buf = new byte[16 * 1024];
          int n;
          int zeroReads = 0;
          while ((n = in.read(buf)) != -1) {
            if (n == 0) {
              if (++zeroReads > MAX_ZERO_READS) return null;
              continue;
            }
            zeroReads = 0;
            if (out.size() + n > MAX_DOWNLOAD_BYTES) return null;
            out.write(buf, 0, n);
          }
          return out.toByteArray();
        }
      }
      return null;
    } catch (Exception e) {
      return null;
    } finally {
      if (conn != null) conn.disconnect();
    }
  }

  /**
   * v0.2.6: opens a connection to a validated GitHub release download URL, following redirects
   * manually (never the JDK's built-in follower) and re-validating every hop with
   * {@link #isAllowedDownloadUrl(String)}. Returns the final 200 connection (redirects already
   * consumed); the caller must disconnect it.
   */
  private static HttpURLConnection openAllowedDownload(
      String url, int connectTimeoutMs, int readTimeoutMs) throws IOException {
    String target = url;
    for (int hop = 0; hop <= MAX_DOWNLOAD_REDIRECTS; hop++) {
      if (!isAllowedDownloadUrl(target)) throw new IOException("disallowed download url");
      HttpURLConnection c = (HttpURLConnection) new URL(target).openConnection();
      // v0.3.4 audit: disconnect in every non-return path (an exception thrown while reading
      // the status/headers included) so a retry never leaks one socket per hop.
      boolean handedOff = false;
      try {
        c.setConnectTimeout(connectTimeoutMs <= 0 ? 1 : connectTimeoutMs);
        c.setReadTimeout(readTimeoutMs <= 0 ? 1 : readTimeoutMs);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("User-Agent", USER_AGENT);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        int code = c.getResponseCode();
        if (isRedirect(code)) {
          String loc = c.getHeaderField("Location");
          if (loc == null) loc = c.getHeaderField("location");
          if (loc == null || loc.trim().isEmpty()) throw new IOException("HTTP " + code + " redirect rejected");
          String next;
          try {
            next = new URL(new URL(target), loc.trim()).toString();
          } catch (Exception e) {
            throw new IOException("bad redirect location");
          }
          if (!isAllowedDownloadUrl(next)) throw new IOException("blocked redirect");
          target = next;
          continue;
        }
        if (code != 200) throw new IOException("HTTP " + code);
        handedOff = true;
        return c;
      } finally {
        if (!handedOff) c.disconnect();
      }
    }
    throw new IOException("too many redirects");
  }

  private static HttpURLConnection open(String url, int connectTimeoutMs, int readTimeoutMs)
      throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    // v0.3.3: setConnectTimeout(0) / setReadTimeout(0) mean an infinite wait in Java — a spent
    // check budget must stop the check, never turn the last hop into an endless block.
    if (connectTimeoutMs <= 0) connectTimeoutMs = 1;
    if (readTimeoutMs <= 0) readTimeoutMs = 1;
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
   *
   * <p>v0.1.2 audit: a symbolic link planted at the {@code .part} path or at {@code dst} is unlinked
   * before the write. FileOutputStream follows a link and would truncate the file it points at
   * outside cache/updates; the rename below replaces the link itself, never its target.
   *
   * <p>v0.1.3 audit: a symbolic link at the parent ({@code updates}) directory itself is refused
   * before anything is created or written ({@code "unsafe updates dir"}), and a response stream
   * that keeps answering 0 is refused with {@code "download stalled"} after
   * {@link #MAX_ZERO_READS} consecutive empty reads instead of spinning the worker forever.
   */
  public static long downloadToFile(String url, File dst) throws IOException {
    return downloadToFile(open(url, TIMEOUT_MS, DOWNLOAD_READ_TIMEOUT_MS), dst);
  }

  /** v0.1.11: progress callback for the in-app update download (called on the worker thread). */
  public interface ProgressListener {
    /** Bytes received so far; {@code totalBytes} is -1 when Content-Length was not sent. */
    void onProgress(long bytesRead, long totalBytes);

    /** Called after the body is read and size-checked, just before the SHA-256 check runs. */
    default void onVerifying() {}
  }

  /**
   * v0.1.11: downloads an APK to {@code dst} through the verified {@code .part} path — the body
   * is size-checked (Content-Length / expected asset size) and SHA-256-checked BEFORE the
   * {@code .part} file atomically replaces any existing APK at {@code dst}. A failed download or
   * a failed size/SHA-256 check deletes only {@code .part} and leaves the previously verified
   * APK at {@code dst} untouched, so a retry can simply run again.
   * v0.3.4: up to {@link #DOWNLOAD_MAX_TRIES} tries with an 800 ms / 1,600 ms pause through
   * {@link #downloadWithRetries}; ENOSPC and non-retryable failures stop at once.
   */
  public static long downloadVerified(
      String url, File dst, String expectedSha256, long expectedSize, ProgressListener listener)
      throws IOException {
    return downloadVerified(url, dst, expectedSha256, expectedSize, listener, null);
  }

  /**
   * v0.3.5 (PadCTS v1.3.12 parity): the same verified download that also reports retry progress
   * through {@code retryListener} ("다시 시도 1/2") before each retry pause. A null listener keeps
   * the v0.3.4 behaviour.
   */
  public static long downloadVerified(
      String url, File dst, String expectedSha256, long expectedSize, ProgressListener listener,
      RetryListener retryListener) throws IOException {
    // v0.3.4 cross-patch (PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28): up to three tries
    // with an 800 ms / 1,600 ms pause through downloadWithRetries, inside one 3-minute budget.
    // Every redirect hop is re-validated with isAllowedDownloadUrl before any byte is written.
    DownloadResult r =
        downloadWithRetries(
            url, dst, expectedSha256, expectedSize, listener, retryListener,
            DOWNLOAD_MAX_TRIES, THREAD_SLEEPER, CREATENEW_PART_OPENER, downloadDeadline(System.nanoTime()));
    if (r.ok) return r.bytes;
    throw new IOException(r.error);
  }

  // ---------------------------------------------------------------- v0.3.4 download retry core

  /** v0.3.4: one update APK download result (up to {@link #DOWNLOAD_MAX_TRIES} tries). */
  public static final class DownloadResult {
    public final boolean ok;
    public final long bytes;
    public final int attempts;
    public final String error;

    DownloadResult(boolean ok, long bytes, int attempts, String error) {
      this.ok = ok;
      this.bytes = bytes;
      this.attempts = attempts;
      this.error = error == null ? "" : error;
    }

    /** True when the failure was a full cache volume (ENOSPC / "No space left on device"). */
    public boolean isSpace() {
      return !ok && isSpaceFailure(error);
    }

    /** v0.3.5: true when the user cancelled the download (thread interrupt) — not a network failure. */
    public boolean isCancelled() {
      return !ok && isInterruptError(error);
    }
  }

  /**
   * v0.3.5: retry progress — called before each retry pause with the retry number (1..totalRetries)
   * and the number of retries ({@link #DOWNLOAD_MAX_TRIES} - 1 = 2), so the card can show
   * "다시 시도 1/2". Listener exceptions are ignored and never affect the download.
   */
  interface RetryListener {
    void onRetry(int retry, int totalRetries);
  }

  /** v0.3.4: the pause between download tries (tests record the pauses). */
  interface Sleeper {
    void sleep(long ms) throws InterruptedException;
  }

  /** v0.3.4: opens the .part file exclusively (tests inject an ENOSPC / Error failure). */
  interface PartOpener {
    FileChannel open(File part) throws IOException;
  }

  private static final Sleeper THREAD_SLEEPER =
      new Sleeper() {
        @Override
        public void sleep(long ms) throws InterruptedException {
          Thread.sleep(ms);
        }
      };

  /** v0.3.4: the production .part opener — CREATE_NEW (exclusive) so a planted link is never followed. */
  private static final PartOpener CREATENEW_PART_OPENER =
      new PartOpener() {
        @Override
        public FileChannel open(File part) throws IOException {
          return FileChannel.open(
              part.toPath(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        }
      };

  /** v0.3.4: pause after failed try 1 → 800 ms, after failed try 2 → 1,600 ms (clamped at 60 s). */
  public static long downloadRetryPauseMs(int failedAttempt) {
    if (failedAttempt < 1) return 0L;
    long pause = DOWNLOAD_RETRY_BASE_MS * failedAttempt;
    return pause > 60_000L ? 60_000L : pause;
  }

  /** v0.3.5: true when a download failure is an interrupted (user-cancelled) download. */
  public static boolean isInterruptError(String error) {
    if (error == null) return false;
    return error.toLowerCase(Locale.ROOT).contains("interrupted");
  }

  /** v0.3.4: true for a full cache volume (ENOSPC / "No space left on device"). */
  public static boolean isSpaceFailure(String error) {
    if (error == null) return false;
    String lower = error.toLowerCase(Locale.ROOT);
    return lower.contains("enospc")
        || lower.contains("no space left")
        || lower.equals("space")
        || lower.startsWith("space:");
  }

  /**
   * v0.3.4: whether a failed download try is worth repeating. A full volume (ENOSPC), a refused
   * URL or redirect, an oversized asset, a size/SHA-256 mismatch, an APK integrity failure, a
   * local cache/rename failure and a 4xx response other than 408/429 are final; network errors,
   * HTTP 5xx / 408 / 429, short reads, stalled streams and timeouts are retried after the pause.
   */
  public static boolean isRetryableDownloadError(String error) {
    if (error == null || error.isEmpty()) return false;
    if (isSpaceFailure(error)) return false;
    String lower = error.toLowerCase(Locale.ROOT);
    if (lower.contains("disallowed")
        || lower.contains("redirect")
        || lower.contains("too many redirects")
        || lower.contains("64 mb")
        || lower.contains("unsafe")
        || lower.contains("cache dir")
        || lower.contains("mkdirs failed")
        || lower.contains("no usable sha")
        || lower.contains("sha-256 mismatch")
        || lower.contains("size mismatch")
        || lower.contains("integrity")
        || lower.contains("rename failed")
        || lower.contains("old file")
        || lower.contains("no url")
        || lower.contains("interrupted")) {
      return false;
    }
    if (lower.startsWith("http ")) {
      if (lower.startsWith("http 408") || lower.startsWith("http 429")) return true;
      return !lower.startsWith("http 4") && !lower.startsWith("http 3");
    }
    return lower.contains("timed out")
        || lower.contains("timeout")
        || lower.contains("connect")
        || lower.contains("reset")
        || lower.contains("broken pipe")
        || lower.contains("short read")
        || lower.contains("socket")
        || lower.contains("stream")
        || lower.contains("unexpected end")
        || lower.contains("eof")
        || lower.contains("network")
        || lower.contains("unreachable")
        || lower.contains("unknownhost")
        || lower.contains("host")
        || lower.contains("incomplete")
        || lower.contains("stalled")
        || lower.contains("refused");
  }

  /** v0.3.4: the whole-download deadline (3 minutes) from a nanoTime start — overflow clamps to Long.MAX_VALUE. */
  public static long downloadDeadline(long startNanos) {
    final long add = DOWNLOAD_TOTAL_MS * 1_000_000L;
    return startNanos > Long.MAX_VALUE - add ? Long.MAX_VALUE : startNanos + add;
  }

  /**
   * v0.3.4: the pure-Java download retry core. Each try calls {@link #downloadAttempt} on a fresh
   * {@code .part}; a failed try's {@code .part} is removed before the retry, and the loop stops at
   * once on ENOSPC or a non-retryable failure. Package-private test seam: the sleeper, the .part
   * opener and the overall deadline are injectable (null opener = the production CREATE_NEW opener).
   */
  static DownloadResult downloadWithRetries(
      String url, File dst, String expectedSha256, long expectedSize,
      ProgressListener listener, int maxTries, Sleeper sleeper, PartOpener opener, long deadlineNanos) {
    return downloadWithRetries(url, dst, expectedSha256, expectedSize, listener, null, maxTries,
        sleeper, opener, deadlineNanos);
  }

  /**
   * v0.3.5 (PadCTS v1.3.12 parity): the same retry core that also reports retry progress
   * ("다시 시도 1/2") through {@code retryListener} before each retry pause and stops at once on a
   * user cancel (thread interrupt) — an interrupted try is never repeated.
   */
  static DownloadResult downloadWithRetries(
      String url, File dst, String expectedSha256, long expectedSize,
      ProgressListener listener, RetryListener retryListener, int maxTries, Sleeper sleeper,
      PartOpener opener, long deadlineNanos) {
    final int tries = Math.max(1, maxTries);
    final int totalRetries = Math.max(0, tries - 1);
    String lastError = "";
    for (int attempt = 1; attempt <= tries; attempt++) {
      // v0.3.5: a user cancel stops before another try starts (no retry on interrupt).
      if (Thread.currentThread().isInterrupted()) {
        return new DownloadResult(false, 0L, attempt - 1, "interrupted");
      }
      // v0.3.4: a retry starts from zero — the progress row must not keep the previous try's bytes.
      if (attempt > 1) notifyProgress(listener, 0L, -1L);
      try {
        long bytes =
            downloadAttempt(url, dst, expectedSha256, expectedSize, listener, opener, deadlineNanos);
        return new DownloadResult(true, bytes, attempt, "");
      } catch (IOException e) {
        lastError = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
      } catch (RuntimeException e) {
        lastError = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
      }
      if (isSpaceFailure(lastError) || !isRetryableDownloadError(lastError) || attempt >= tries) {
        return new DownloadResult(false, 0L, attempt, lastError);
      }
      long pause = downloadRetryPauseMs(attempt);
      // v0.3.4: the 3-minute budget must outlive the pause, otherwise no next try is started.
      if (UpdateCheck.remainingMs(deadlineNanos, System.nanoTime()) <= pause) {
        return new DownloadResult(false, 0L, attempt, lastError.isEmpty() ? "download timeout" : lastError);
      }
      // v0.3.5: tell the UI which retry is about to run ("다시 시도 1/2") before the pause.
      if (retryListener != null) {
        try {
          retryListener.onRetry(attempt, totalRetries);
        } catch (RuntimeException ignored) {
        }
      }
      try {
        if (sleeper != null) sleeper.sleep(pause);
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt();
        return new DownloadResult(false, 0L, attempt, "interrupted");
      }
      // v0.3.5: a cancel that arrived during the pause stops here as well.
      if (Thread.currentThread().isInterrupted()) {
        return new DownloadResult(false, 0L, attempt, "interrupted");
      }
      if (UpdateCheck.expired(deadlineNanos, System.nanoTime())) {
        return new DownloadResult(false, 0L, attempt, lastError.isEmpty() ? "download timeout" : lastError);
      }
    }
    return new DownloadResult(false, 0L, tries, lastError);
  }

  /**
   * v0.3.4: one download try — validates the arguments, opens the asset URL through the
   * redirect policy ({@link #openFollowingRedirects}), writes {@code <dst>.part}, refuses a
   * declared Content-Length over {@link #MAX_APK_BYTES} before reading a byte, streams the body
   * (stopping at the overall deadline), fails a body cut short of its declared length with
   * {@code short read N/M}, confirms size / SHA-256 and renames over {@code dst} only after all
   * pass. On any failure — including an unchecked Error — the partial file is removed in
   * {@code finally} and the existing pending APK is left untouched.
   */
  static long downloadAttempt(
      String url, File dst, String expectedSha256, long expectedSize,
      ProgressListener listener, PartOpener opener, long deadlineNanos) throws IOException {
    if (url == null || url.trim().isEmpty()) throw new IOException("no url");
    // v0.3.5: a user cancel (thread interrupt) stops before opening a connection.
    if (Thread.currentThread().isInterrupted()) throw new IOException("interrupted");
    if (dst == null || !isSafeApkName(dst.getName())) throw new IOException("unsafe update file name");
    File dir = dst.getParentFile();
    if (dir == null) throw new IOException("unsafe updates dir");
    if (isSymlink(dir)) throw new IOException("unsafe updates dir");
    if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cache dir");
    if (isSymlink(dir)) throw new IOException("unsafe updates dir");
    HttpURLConnection conn = openFollowingRedirects(url, deadlineNanos);
    return downloadFromConnection(conn, dst, expectedSha256, expectedSize, listener, deadlineNanos, opener);
  }

  /** v0.3.4: plain {@code PadGuard-<version>.apk} file names only (no path parts, <= 96 chars). */
  public static boolean isSafeApkName(String name) {
    if (name == null || name.isEmpty() || name.length() > 96) return false;
    if (!name.startsWith(APK_PREFIX) || !name.endsWith(APK_SUFFIX)) return false;
    if (name.contains("/") || name.contains("\\") || name.contains("..")) return false;
    for (int i = APK_PREFIX.length(); i < name.length() - APK_SUFFIX.length(); i++) {
      char ch = name.charAt(i);
      boolean ok =
          (ch >= 'a' && ch <= 'z')
              || (ch >= 'A' && ch <= 'Z')
              || (ch >= '0' && ch <= '9')
              || ch == '.'
              || ch == '_'
              || ch == '-';
      if (!ok) return false;
    }
    return name.length() > APK_PREFIX.length() + APK_SUFFIX.length();
  }

  /**
   * v0.3.4 (NextStop v0.1.30 cross-patch): follows redirects (301/302/303/307/308) up to
   * {@link #MAX_DOWNLOAD_REDIRECTS} hops and returns the 200 connection. The first URL and every
   * hop are validated with {@link #isAllowedDownloadUrl}, each hop's timeouts shrink to the time
   * left in the download budget, and every non-return path — including an exception thrown while
   * reading the status or headers — disconnects the connection so a retry never leaks a socket.
   */
  private static HttpURLConnection openFollowingRedirects(String url, long deadlineNanos)
      throws IOException {
    String target = url;
    for (int hop = 0; hop < MAX_DOWNLOAD_REDIRECTS; hop++) {
      // v0.3.5: a user cancel (thread interrupt) stops the hop loop before another request.
      if (Thread.currentThread().isInterrupted()) throw new IOException("interrupted");
      if (!isAllowedDownloadUrl(target)) throw new IOException("disallowed download url");
      int connectTimeout = UpdateCheck.hopTimeout(TIMEOUT_MS, deadlineNanos, System.nanoTime());
      if (connectTimeout <= 0) throw new IOException("download timeout");
      int readTimeout = UpdateCheck.hopTimeout(DOWNLOAD_READ_TIMEOUT_MS, deadlineNanos, System.nanoTime());
      if (readTimeout <= 0) throw new IOException("download timeout");
      HttpURLConnection conn = (HttpURLConnection) new URL(target).openConnection();
      boolean handedOff = false;
      try {
        conn.setConnectTimeout(connectTimeout);
        conn.setReadTimeout(readTimeout);
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Cache-Control", "no-cache");
        conn.setUseCaches(false);
        conn.setInstanceFollowRedirects(false);
        int code = conn.getResponseCode();
        if (isRedirect(code)) {
          String loc = conn.getHeaderField("Location");
          if (loc == null) loc = conn.getHeaderField("location");
          if (loc == null || loc.trim().isEmpty()) {
            throw new IOException("HTTP " + code + " redirect rejected");
          }
          String rawLoc = loc.trim();
          if (!hasUrlSafeChars(rawLoc)) throw new IOException("blocked redirect");
          String next;
          try {
            next = new URL(new URL(target), rawLoc).toString();
          } catch (Exception e) {
            throw new IOException("bad redirect location");
          }
          if (!isAllowedDownloadUrl(next)) throw new IOException("blocked redirect");
          target = next;
          continue;
        }
        if (code != 200) throw new IOException("HTTP " + code);
        handedOff = true;
        return conn;
      } finally {
        if (!handedOff) conn.disconnect();
      }
    }
    throw new IOException("too many redirects");
  }

  /**
   * Parses an HTTP {@code Content-Length} header: -1 when missing/blank/invalid/negative, else the
   * byte count (0 is a valid empty body). Only ASCII digits are accepted.
   */
  public static long parseContentLength(String header) {
    if (header == null) return -1L;
    String s = header.trim();
    if (s.isEmpty() || s.length() > 18) return -1L;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < '0' || c > '9') return -1L;
    }
    try {
      return Long.parseLong(s);
    } catch (NumberFormatException e) {
      return -1L;
    }
  }

  /**
   * v0.1.3 audit: the {@code cache/updates} directory itself must be a real directory, never a
   * symbolic link. Every earlier guard looked at the files inside it ({@code dst}, {@code .part}),
   * but a link planted at {@code cache/updates} pointing elsewhere let {@code mkdirs}/{@code isDirectory}
   * pass and every write, hash and delete land in the target directory instead.
   */
  public static boolean updatesDirSafe(File dir) {
    return dir != null && dir.isDirectory() && !isSymlink(dir);
  }

  /** Same as {@link #downloadToFile(String, File)} with a caller-supplied connection (test seam). */
  static long downloadToFile(HttpURLConnection c, File dst) throws IOException {
    return downloadToFile(c, dst, null, 0L, null);
  }

  /**
   * v0.1.11: the core download with optional progress, expected size and SHA-256 verification
   * (test seam: one connection, no deadline). v0.3.4: delegates to {@link #downloadFromConnection}.
   * Everything is written to {@code dst.part}; {@code dst} is replaced atomically only after the
   * body is complete, matches the expected size (when known) and matches the expected SHA-256
   * (when given). Any failure deletes only the {@code .part} file, preserving the previous APK.
   */
  static long downloadToFile(
      HttpURLConnection c,
      File dst,
      String expectedSha256,
      long expectedSize,
      ProgressListener listener)
      throws IOException {
    return downloadFromConnection(
        c, dst, expectedSha256, expectedSize, listener, UpdateCheck.NO_DEADLINE, null);
  }

  /**
   * v0.3.4: the one-try download core shared by {@link #downloadAttempt} (URL + retry) and the
   * connection test seam. Everything is written to {@code dst.part}; {@code dst} is replaced
   * atomically only after the body is complete, not cut short of its declared Content-Length
   * ({@code short read N/M}), matches the expected size and SHA-256. A body is also cut when the
   * overall download deadline passes, and {@code finally} deletes any leftover {@code .part}
   * (regular file or link entry only) even after an unchecked Error (OOM).
   */
  static long downloadFromConnection(
      HttpURLConnection c,
      File dst,
      String expectedSha256,
      long expectedSize,
      ProgressListener listener,
      long deadlineNanos,
      PartOpener opener)
      throws IOException {
    File parent = dst.getParentFile();
    File part = new File(dst.getAbsolutePath() + ".part");
    long total = 0;
    int zeroReads = 0;
    boolean stored = false;
    try {
      if (parent != null) {
        // v0.1.3: refuse a symbolic link at the updates directory itself before anything is written.
        if (isSymlink(parent)) throw new IOException("unsafe updates dir");
        if (!parent.isDirectory() && !parent.mkdirs()) {
          throw new IOException("mkdirs failed: " + parent);
        }
        if (isSymlink(parent)) throw new IOException("unsafe updates dir");
      }
      if (expectedSize > MAX_APK_BYTES) throw new IOException("APK is larger than 64 MB");
      // v0.3.5: a user cancel (thread interrupt) that arrived while the connection was being
      // opened stops here, before any body byte is read.
      if (Thread.currentThread().isInterrupted()) throw new IOException("interrupted");
      int code = c.getResponseCode();
      if (code != 200) throw new IOException("HTTP " + code);
      // v0.1.11: Content-Length (when the server sends it) is the progress total and the size
      // bound; a missing/invalid header is -1 (indeterminate progress) and is never invented.
      // v0.3.4: a declared Content-Length beyond the 64 MB cap is refused before reading a byte.
      long contentLength = parseContentLength(c.getHeaderField("Content-Length"));
      if (contentLength > MAX_APK_BYTES) throw new IOException("APK is larger than 64 MB");
      if (expectedSize > 0 && contentLength > 0 && contentLength != expectedSize) {
        throw new IOException("APK size mismatch");
      }
      // v0.1.2: never open/write through a symbolic link (see the method note above).
      // v0.1.8: a HARD link planted at the .part path is not a symbolic link — NOFOLLOW_LINKS
      // does not stop it and opening it with TRUNCATE_EXISTING would wipe the file it points
      // at. Delete ANY existing entry at .part first (unlinking a link never touches its
      // target), re-check that it is gone, and create the new file with CREATE_NEW below so an
      // entry that reappears in between fails the open instead of being written through.
      if (existsNoFollow(part)) {
        if (!part.delete() && existsNoFollow(part)) {
          throw new IOException("unsafe part file");
        }
      }
      if (existsNoFollow(part)) {
        throw new IOException("unsafe part file");
      }
      if (isSymlink(dst) && !dst.delete() && isSymlink(dst)) {
        throw new IOException("unsafe dest file");
      }
      notifyProgress(listener, 0L, contentLength);
      // v0.3.9 deep audit: the initial (0, contentLength) event already counts as the first
      // callback, so the throttle applies from the very first body read. Before, hasLast=false
      // made the FIRST read notify regardless of its size — on a loopback/local socket a read
      // shorter than 64 KB fired a second callback at e.g. 32 KB (breaking the "64 KB + whole
      // percent" contract and flaking the v0.3.6 progress test depending on chunk sizes).
      boolean notified = true;
      long lastNotifiedDone = 0L;
      final int bodyWait =
          UpdateCheck.hopTimeout(DOWNLOAD_READ_TIMEOUT_MS, deadlineNanos, System.nanoTime());
      if (bodyWait <= 0) throw new IOException("download timeout");
      c.setReadTimeout(bodyWait);
      // v0.1.5: the .part file is opened with LinkOption.NOFOLLOW_LINKS — the kernel refuses a
      // symbolic link at open(2) time, closing the check-then-open TOCTOU window the isSymlink()
      // delete above leaves (a link planted after that check fails the open, never redirects).
      FileChannel partChannel;
      try {
        partChannel = opener != null ? opener.open(part) : openWriteNoFollow(part);
      } catch (java.nio.file.FileAlreadyExistsException exists) {
        throw new IOException("unsafe part file");
      }
      if (isSymlink(part) || !isRegularNoFollow(part)) {
        try {
          partChannel.close();
        } catch (IOException ignored) {
        }
        throw new IOException("unsafe part file");
      }
      try (InputStream in = c.getInputStream();
          OutputStream out = Channels.newOutputStream(partChannel)) {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) != -1) {
          // v0.3.5: a user cancel ([다운로드 취소] → Thread.interrupt) stops at the next read.
          if (Thread.currentThread().isInterrupted()) throw new IOException("interrupted");
          // v0.3.4: a slowly dripping response is cut once the whole download budget passes.
          if (UpdateCheck.expired(deadlineNanos, System.nanoTime())) {
            throw new IOException("download timeout");
          }
          // v0.1.3 audit: a stream that keeps answering 0 would otherwise spin this loop forever.
          if (n == 0) {
            if (++zeroReads > MAX_ZERO_READS) throw new IOException("download stalled");
            continue;
          }
          zeroReads = 0;
          total += n;
          if (total > MAX_APK_BYTES) throw new IOException("APK is larger than 64 MB");
          out.write(buf, 0, n);
          // v0.3.6: throttled progress — first 0 bytes (posted above), whole percent changes of
          // at least PROGRESS_MIN_STEP_BYTES, and the final byte. A slow listener cannot stall
          // the transfer — exceptions are swallowed by notifyProgress.
          if (shouldNotifyProgress(notified, lastNotifiedDone, total, contentLength)) {
            lastNotifiedDone = total;
            notified = true;
            notifyProgress(listener, total, contentLength);
          }
        }
        // v0.3.6 audit: with an unknown total (or a file shorter than one step) the last bytes
        // may be below the step, so the stream's end is reported once more — the row ends on
        // the final byte count instead of stopping at the last throttled step.
        if (lastNotifiedDone != total) {
          notifyProgress(listener, total, contentLength);
        }
      }
      // v0.1.11: the body must be complete and match the expected size before the .part file may
      // replace the existing APK; a truncated body is a failure, not a partial install file.
      // v0.3.4: a body cut short of its declared Content-Length is reported as short read N/M
      // so the retry core can try again.
      if (contentLength >= 0 && total != contentLength) {
        throw new IOException("short read " + total + "/" + contentLength);
      }
      if (expectedSize > 0 && total != expectedSize) {
        throw new IOException("APK size mismatch");
      }
      if (expectedSha256 != null) {
        notifyVerifying(listener);
        String want = expectedSha256.trim().toLowerCase(Locale.ROOT);
        String got = sha256Hex(part);
        if (want.isEmpty() || !want.equals(got)) {
          throw new IOException("SHA-256 mismatch");
        }
      }
      if (!part.renameTo(dst)) {
        // rename(2) replaces the destination atomically on Android; fall back only if refused.
        // At this point the download and verification already succeeded, so the fallback only
        // touches the old file when the atomic replace is unavailable.
        if (dst.exists() && !dst.delete()) throw new IOException("old file");
        if (!part.renameTo(dst)) throw new IOException("rename failed: " + dst.getName());
      }
      if (isSymlink(dst) || !isRegularNoFollow(dst)) {
        try {
          Files.deleteIfExists(dst.toPath());
        } catch (IOException | RuntimeException ignored) {
        }
        throw new IOException("rename failed: " + dst.getName());
      }
      stored = true;
      return total;
    } catch (Throwable t) {
      if (t instanceof IOException) throw (IOException) t;
      if (t instanceof RuntimeException) throw (RuntimeException) t;
      if (t instanceof Error) throw (Error) t;
      throw new IOException(t);
    } finally {
      c.disconnect();
      // v0.3.4 audit: also cleans a partial file left by an Error (e.g. OOM) — before, only the
      // catch block removed it — and never touches a directory or special file: only a regular
      // file is deleted, or the symbolic-link entry itself (never its target).
      if (!stored) deletePart(part);
    }
  }

  /** v0.3.4: deletes only a regular, non-symlink .part; a link entry is unlinked without following it. */
  private static void deletePart(File part) {
    if (part == null) return;
    try {
      if (isSymlink(part)) {
        Files.deleteIfExists(part.toPath());
      } else if (isRegularNoFollow(part)) {
        //noinspection ResultOfMethodCallIgnored
        part.delete();
      }
    } catch (IOException | RuntimeException ignored) {
    }
  }

  /**
   * v0.3.6 (PadCTS v1.3.13 parity): true when the download progress callback should fire —
   * the first call always; after that only when the whole total is reached, or at least
   * {@link #PROGRESS_MIN_STEP_BYTES} more bytes arrived AND (for a known total) the whole
   * percent changed. Without a known total only the byte step decides.
   */
  static boolean shouldNotifyProgress(boolean hasLast, long lastDone, long done, long total) {
    if (!hasLast) return true;
    long d = Math.max(0L, done);
    long prev = Math.max(0L, lastDone);
    if (total > 0L && d >= total) return true;
    if (d - prev < PROGRESS_MIN_STEP_BYTES) return false;
    if (total > 0L) return UpdateProgress.percent(d, total) != UpdateProgress.percent(prev, total);
    return true;
  }

  private static void notifyProgress(ProgressListener listener, long done, long total) {
    if (listener == null) return;
    try {
      listener.onProgress(done, total);
    } catch (RuntimeException ignored) {
    }
  }

  private static void notifyVerifying(ProgressListener listener) {
    if (listener == null) return;
    try {
      listener.onVerifying();
    } catch (RuntimeException ignored) {
    }
  }

  private static String readUtf8(InputStream in, int cap) throws IOException {
    return readUtf8(in, cap, UpdateCheck.NO_DEADLINE);
  }

  /** v0.3.3: the same bounded read with the whole-check deadline checked between reads. */
  private static String readUtf8(InputStream in, int cap, long deadlineNanos) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[16 * 1024];
    int n;
    int total = 0;
    int zeroReads = 0;
    while ((n = in.read(buf)) != -1) {
      if (UpdateCheck.expired(deadlineNanos, System.nanoTime())) throw new IOException("timeout");
      // v0.1.3 audit: a stream that keeps answering 0 is refused instead of spinning forever.
      if (n == 0) {
        if (++zeroReads > MAX_ZERO_READS) throw new IOException("response stalled");
        continue;
      }
      zeroReads = 0;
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
    // v0.1.18 audit (cross-app strict JSON types): tag_name, name, body and html_url must be real
    // JSON strings (or absent/null for the optional ones), prerelease/draft must be real JSON
    // booleans (or absent -> false), and assets must be an array. The old str()/bool() helpers
    // ran String.valueOf()/Boolean.parseBoolean(String.valueOf(v)) on anything, so tag_name:1
    // became the version "1", prerelease:"true" read as true, and draft:1 read as false — a
    // draft or malformed API document could then be offered as an update.
    Object rawTag = map.get("tag_name");
    if (rawTag == null) throw new IOException("release has no tag_name");
    if (!(rawTag instanceof String)) throw new IOException("release tag_name is not a string");
    String tag = ((String) rawTag).trim();
    if (tag.isEmpty()) throw new IOException("release has no tag_name");
    String version = normalizeVersion(tag);
    // v0.1.19 audit: a tag whose normalized version is empty or not version-like ("v", "V",
    // "vv", "v-", "v.") used to be accepted with version "v"/"vv" and could pair with the first
    // PadGuard-*.apk asset. It is rejected like fallbackRelease() already rejects it; the web
    // /releases/latest fallback gets a chance instead.
    if (version.isEmpty() || !isVersionLike(version)) {
      // v0.2.0 audit: the error text is folded to one bounded line — the tag came straight from
      // the API JSON / HTML, so a newline or control character in it could split the update
      // failure caption / toast into forged lines.
      throw new IOException("bad release tag " + PhantomProcess.oneLine(tag, 80));
    }
    String name = optionalString(map, "name");
    String body = optionalString(map, "body");
    String htmlUrl = optionalString(map, "html_url");
    // v0.2.5 audit, v0.3.0 hardened: the release page URL comes from remote JSON and is handed to
    // the system browser by the update-blocked dialog, so it must pass the release-page rule
    // ({@link #isAllowedReleasePageUrl}) — this repository's https /releases/ page only, never an
    // issues/pulls/wiki page of the repo or another host.
    if (htmlUrl != null && (!GuideLinks.isWebUrl(htmlUrl) || !isAllowedReleasePageUrl(htmlUrl))) {
      htmlUrl = "";
    }
    boolean prerelease = strictBoolean(map, "prerelease");
    boolean draft = strictBoolean(map, "draft");

    List<Asset> assets = new ArrayList<>();
    Object rawAssets = map.get("assets");
    if (rawAssets != null && !(rawAssets instanceof List)) {
      throw new IOException("release assets is not an array");
    }
    if (rawAssets instanceof List) {
      for (Object item : (List<?>) rawAssets) {
        if (!(item instanceof Map)) continue;
        @SuppressWarnings("unchecked")
        Map<String, Object> am = (Map<String, Object>) item;
        // v0.1.18 audit: asset fields keep their JSON types. name and browser_download_url must
        // be strings, digest must be a string (or null/absent) and size must be a finite JSON
        // number (or null/absent). An asset carrying any other type is discarded whole — a
        // number coerced to text can never become the APK name or download URL.
        Object anRaw = am.get("name");
        Object auRaw = am.get("browser_download_url");
        Object dgRaw = am.get("digest");
        Object szRaw = am.get("size");
        if (!(anRaw instanceof String) || !(auRaw instanceof String)) continue;
        if (dgRaw != null && !(dgRaw instanceof String)) continue;
        // v0.3.2 (PayCal v0.5.3 · NextStop v0.1.28 · PadFont v1.3.6 · PadCTS v1.3.8 cross-patch): the
        // API digest is parsed strictly at load time — only "sha256:<64 hex>" or a bare 64-hex is
        // kept (lower-cased); "sha512:…", "md5:…" or a sha256sum-style "<64 hex> <filename>" text
        // becomes "" so the asset's .sha256 file is the only digest source.
        String dgSha = sha256Digest((String) dgRaw);
        // v0.2.6 (PadFont v1.2.9 cross-patch — load-time asset URL check): the asset URL comes
        // from remote JSON and is handed to the downloader verbatim. Only THIS repository's own
        // https release-download origin is accepted; any other host, scheme, repo or whitespace
        // discards the asset here so a tampered document can never carry an untrusted URL forward.
        if (!trustedReleaseAssetUrl((String) auRaw)) continue;
        long sz = 0L;
        if (szRaw != null) {
          if (!(szRaw instanceof Number)) continue;
          double d = ((Number) szRaw).doubleValue();
          // v0.2.10 (PadCTS v1.3.5 · SmoothOS v0.4.4 cross-patch): a finite but negative or huge
          // size no longer discards the whole asset (which would hide a real update) — it is
          // clamped and then cleaned to 0 (unknown) by Asset / cleanAssetSize. A non-finite
          // number is already rejected by the strict JSON number parser.
          if (!isFiniteNonNegative(d)) {
            sz = -1L;
          } else if (d > (double) Long.MAX_VALUE) {
            sz = Long.MAX_VALUE;
          } else {
            sz = (long) d;
          }
        }
        assets.add(new Asset((String) anRaw, (String) auRaw, dgSha == null ? "" : dgSha, sz));
      }
    }

    // v0.3.0 (SmoothOS v0.4.5 · PayCal v0.5.1 cross-patch): the update asset is bound to THIS
    // release's version — only PadGuard-<version>.apk (and its .apk.sha256) is accepted. Before,
    // any PadGuard-*.apk asset was taken when the exact name was missing, so a release carrying
    // only an older version's APK could still be offered as this update.
    Asset apk = null;
    String desired = "PadGuard-" + version + ".apk";
    for (Asset a : assets) {
      if (a.name.equals(desired)) {
        apk = a;
        break;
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
    if (apk != null && apk.digest != null && !apk.digest.isEmpty()) {
      digestSha = sha256Digest(apk.digest);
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
   * v0.3.2 (PayCal v0.5.3 · NextStop v0.1.28 · PadFont v1.3.6 · PadCTS v1.3.8 cross-patch):
   * strict SHA-256 parsing for the GitHub API asset {@code digest} field. Only
   * {@code sha256:<64 hex>} (ASCII case-insensitive prefix) or a bare 64-hex value — surrounding
   * spaces allowed — is accepted and returned as lower-case hex. Another algorithm
   * ({@code sha512:…}, {@code md5:…}), a wrong length, an embedded newline or a sha256sum-style
   * {@code <64 hex> <filename>} text returns null. Before, the field went through
   * {@link #parseSha256File(String)} (the sha256sum file format), which also accepted
   * "<64 hex> <filename>" and a digest followed by U+2028 — and the raw digest string stayed on
   * the asset.
   */
  public static String sha256Digest(String digest) {
    if (digest == null) return null;
    String d = digest.trim();
    if (d.isEmpty() || d.length() > 71) return null;
    int colon = d.indexOf(':');
    if (colon >= 0) {
      String algo = d.substring(0, colon).trim();
      if (!asciiEqualsIgnoreCase(algo, 0, algo.length(), "sha256")) return null;
      d = d.substring(colon + 1).trim();
    }
    return isSha256Hex(d) ? d.toLowerCase(Locale.ROOT) : null;
  }

  /**
   * Extracts a SHA-256 hex digest from a ".sha256" file body, lower-cased. v0.0.6: the hex run
   * must be exactly 64 characters — a 65+ character run (for example a SHA-512 digest) is no
   * longer truncated to its first 64 characters and mistaken for a SHA-256 value.
   *
   * <p>v0.0.8 audit — strict sha256sum format: only the first line is read and the digest must be
   * its first token, so a hash that merely appears somewhere in the text (after a label, inside a
   * URL, in a filename, on a second line, or in an HTML error page) is no longer accepted:
   *
   * <ul>
   *   <li>{@code <64 hex>} alone (surrounding blanks ignored);
   *   <li>{@code <64 hex><blanks><filename>} or {@code <64 hex><blanks>*<filename>}, exactly what
   *       {@code sha256sum} / {@code sha256sum -b} write (the filename must be non-blank and must
   *       not contain control characters);
   *   <li>{@code sha256:<64 hex>} alone — the GitHub API asset digest form (whole input only).
   * </ul>
   *
   * A leading UTF-8 BOM is ignored. Anything else returns null.
   *
   * <p>v0.1.4 audit: a line ends at LF, CR (lone CR too) and the Unicode line separators
   * U+2028 / U+2029, so a copy of {@code sha256sum} output that went through a chat app or a
   * JSON string (which may show U+2028 between lines) still yields its first-line digest. Only
   * ASCII space (U+0020) and tab are blank for this format: a full-width space (U+3000) or NUL
   * before, after or instead of a blank is rejected, and a filename carrying invisible or
   * line-breaking characters (C0/DEL controls, NUL, U+0085, U+2028, U+2029, U+3000, U+FEFF) is
   * rejected instead of being read as a clean name.
   *
   * <p>v0.1.5 audit: any number of leading UTF-8 BOMs is tolerated (duplicate/repeated BOMs and
   * BOMs mixed with leading blanks still yield the digest), while every control character inside
   * the first line — C0 (U+0000–U+001F), DEL (U+007F) and the C1 range U+0080–U+009F — is
   * rejected wherever it sits (before the digest, as separator, or in the filename). U+2028 and
   * U+2029 are line breaks and never accepted as in-line blanks: a leading one leaves an empty
   * first line (null), and after a clean first line they simply end it.
   */
  public static String parseSha256File(String content) {
    return parseSha256Asset(content).digest;
  }

  /**
   * v0.3.10 (SmoothOS v0.5.7 · PadCTS v1.3.18 parity): failure token of a published .sha256 asset
   * whose own content is damaged — distinct from a downloaded file that does not match (SHA-256
   * mismatch) and from the API digest disagreeing with the checksum asset (digest-disagree).
   */
  public static final String SHA_ASSET = "sha-asset";
  /** v0.3.10: the cause code of a 65+-character hex run (e.g. a SHA-512 digest) in the asset. */
  public static final String ASSET_LEN65 = "len65";
  /** v0.3.10: the cause code of a digest inside a file name or elsewhere in a line. */
  public static final String ASSET_NAME = "name";
  /** v0.3.10: the cause code of two different valid digests on separate lines. */
  public static final String ASSET_TWO = "two";
  /** v0.3.10: the cause code of an empty / blank checksum file. */
  public static final String ASSET_EMPTY = "empty";
  /** v0.3.10: the cause code of any other malformed checksum line. */
  public static final String ASSET_FORMAT = "format";

  /**
   * v0.3.10 (SmoothOS v0.5.7 · PadCTS v1.3.18 parity): what {@link #parseSha256Asset(String)}
   * found — the strict lower-case 64-hex digest when the file is valid (otherwise null) and an
   * empty cause on success or one of {@link #ASSET_LEN65}·{@link #ASSET_NAME}·{@link #ASSET_TWO}·
   * {@link #ASSET_EMPTY}·{@link #ASSET_FORMAT} when the published checksum file itself is damaged.
   */
  public static final class ShaAsset {
    public final String digest;
    public final String cause;

    ShaAsset(String digest, String cause) {
      this.digest = digest == null || digest.isEmpty() ? null : digest;
      this.cause = cause == null ? "" : cause;
    }

    public boolean ok() {
      return digest != null && cause.isEmpty();
    }
  }

  /**
   * v0.3.10: the same strict parser as {@link #parseSha256File(String)} plus the reason a damage
   * was refused. A valid file returns its digest with an empty cause. A damaged one returns null
   * with the cause chosen in a fixed order: a 65+-hex run (len65), a digest inside a file name
   * or elsewhere in a line (name), two different valid digests (two), a blank file (empty),
   * otherwise another bad line (format). The acceptance itself is unchanged — the digest still
   * comes from the strict first-line parser, so every earlier boundary keeps its behaviour.
   */
  public static ShaAsset parseSha256Asset(String content) {
    String digest = parseSha256FileStrict(content);
    if (digest != null) return new ShaAsset(digest, "");
    return new ShaAsset(null, shaAssetCause(content));
  }

  /** v0.3.10: classifies why an invalid checksum asset was refused (never returns ""). */
  private static String shaAssetCause(String content) {
    if (content == null) return ASSET_EMPTY;
    String body = content.replace("\uFEFF", "");
    boolean any = false;
    for (int i = 0; i < body.length(); i++) {
      char c = body.charAt(i);
      if (c != ' ' && c != '\t' && !isShaLineBreak(c)) {
        any = true;
        break;
      }
    }
    if (!any) return ASSET_EMPTY;
    boolean len65 = false;
    boolean name = false;
    boolean format = false;
    java.util.LinkedHashSet<String> digests = new java.util.LinkedHashSet<>();
    int i = 0;
    final int n = body.length();
    while (i < n) {
      int start = i;
      while (i < n && !isShaLineBreak(body.charAt(i))) i++;
      String raw = body.substring(start, i);
      if (i < n) i++;
      int a = 0;
      int b = raw.length();
      while (a < b && (raw.charAt(a) == ' ' || raw.charAt(a) == '\t')) a++;
      while (b > a && (raw.charAt(b - 1) == ' ' || raw.charAt(b - 1) == '\t')) b--;
      String line = raw.substring(a, b);
      if (line.isEmpty()) continue;
      if (hasHexRun(line, 65)) {
        len65 = true;
        continue;
      }
      boolean starts64 = line.length() >= 64 && isHexRun(line, 0);
      if (starts64) {
        if (line.length() == 64) {
          digests.add(line.toLowerCase(Locale.ROOT));
          continue;
        }
        char sep = line.charAt(64);
        if (sep != ' ' && sep != '\t') {
          format = true;
          continue;
        }
        int f = 64;
        while (f < line.length() && (line.charAt(f) == ' ' || line.charAt(f) == '\t')) f++;
        if (f < line.length() && line.charAt(f) == '*') f++;
        if (f >= line.length()) {
          format = true;
          continue;
        }
        boolean cleanName = true;
        for (int k = f; k < line.length(); k++) {
          char ch = line.charAt(k);
          if (ch <= 0x1F || (ch >= 0x7F && ch <= 0x9F)) cleanName = false;
          if (ch == '\u2028' || ch == '\u2029' || ch == '\u3000' || ch == '\uFEFF') cleanName = false;
        }
        if (!cleanName) format = true;
        else digests.add(line.substring(0, 64).toLowerCase(Locale.ROOT));
        continue;
      }
      if (line.length() >= 7 && line.substring(0, 7).equalsIgnoreCase("sha256:")) {
        String rest = line.substring(7);
        if (rest.length() == 64 && isHexRun(rest, 0)) {
          digests.add(rest.toLowerCase(Locale.ROOT));
        } else if (hasHexRun(rest, 65)) {
          len65 = true;
        } else if (hasHexRun(rest, 64)) {
          // "sha256:<64 hex> extra" is this form's own format error; a digest elsewhere in the
          // line (after a label, inside a name) is the "name" cause.
          if (rest.length() >= 64 && isHexRun(rest, 0)) format = true;
          else name = true;
        } else {
          format = true;
        }
        continue;
      }
      if (hasHexRun(line, 64)) {
        name = true;
      } else {
        format = true;
      }
    }
    if (len65) return ASSET_LEN65;
    if (name) return ASSET_NAME;
    if (digests.size() >= 2) return ASSET_TWO;
    return ASSET_FORMAT;
  }

  /** True when a run of at least {@code min} consecutive hex digits appears in {@code s}. */
  private static boolean hasHexRun(String s, int min) {
    if (s == null || s.length() < min) return false;
    int run = 0;
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      boolean hex =
          (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F');
      if (hex) {
        if (++run >= min) return true;
      } else {
        run = 0;
      }
    }
    return false;
  }

  /** The strict first-line checksum parser (v0.0.6 → v0.3.3 boundary preserved verbatim). */
  private static String parseSha256FileStrict(String content) {
    if (content == null) return null;
    String t = content;
    int s = 0;
    while (s < t.length() && (t.charAt(s) == '\uFEFF' || t.charAt(s) == ' ' || t.charAt(s) == '\t')) {
      s++;
    }
    // Only the first line counts (sha256sum writes one line per file).
    int e = s;
    while (e < t.length() && !isShaLineBreak(t.charAt(e))) e++;
    String line = t.substring(s, e);
    // Trailing blanks on the line are ignored (a trailing newline leaves none, spaces may remain).
    int le = line.length();
    while (le > 0 && (line.charAt(le - 1) == ' ' || line.charAt(le - 1) == '\t')) le--;
    line = line.substring(0, le);
    if (line.isEmpty()) return null;
    String digest;
    if (line.length() >= 7 && line.substring(0, 7).equalsIgnoreCase("sha256:")) {
      String rest = line.substring(7);
      digest = rest.length() == 64 && isHexRun(rest, 0) ? rest.toLowerCase(Locale.ROOT) : null;
    } else if (line.length() < 64 || !isHexRun(line, 0)) {
      return null;
    } else if (line.length() == 64) {
      digest = line.toLowerCase(Locale.ROOT);
    } else {
      char sep = line.charAt(64);
      if (sep != ' ' && sep != '\t') return null;
      int f = 64;
      while (f < line.length() && (line.charAt(f) == ' ' || line.charAt(f) == '\t')) f++;
      if (f < line.length() && line.charAt(f) == '*') f++;
      if (f >= line.length()) return null;
      for (int i = f; i < line.length(); i++) {
        char ch = line.charAt(i);
        // v0.1.5: C0, DEL and the C1 controls (U+0080–U+009F, U+0085 NEL included) are never part
        // of a clean file name; U+3000 / U+FEFF stay invisible-character rejections too.
        if (ch <= 0x1F || (ch >= 0x7F && ch <= 0x9F)) return null;
        if (ch == '\u2028' || ch == '\u2029' || ch == '\u3000' || ch == '\uFEFF') {
          return null;
        }
      }
      digest = line.substring(0, 64).toLowerCase(Locale.ROOT);
    }
    if (digest == null) return null;
    // v0.3.3 (PadCTS v1.3.10 · NextStop v0.1.29 cross-patch): strict line scan of the rest of
    // the file. A later line without any 64+ hex run is ignored as before, but a line that
    // carries a long hex run must be a well-formed hash line with the SAME digest — a
    // conflicting digest, an embedded hex run or a malformed 65+ hex line rejects the whole
    // file instead of silently trusting only the first line.
    if (!laterShaLinesAgree(t, e, digest)) return null;
    return digest;
  }

  /** v0.3.3: true when every later line carrying a 64+ hex run is a valid hash line for {@code digest}. */
  private static boolean laterShaLinesAgree(String text, int from, String digest) {
    int i = from;
    final int n = text.length();
    while (i < n) {
      if (isShaLineBreak(text.charAt(i))) {
        i++;
        continue;
      }
      int start = i;
      while (i < n && !isShaLineBreak(text.charAt(i))) i++;
      String raw = text.substring(start, i);
      int a = 0;
      while (a < raw.length() && (raw.charAt(a) == '\uFEFF' || raw.charAt(a) == ' ' || raw.charAt(a) == '\t')) a++;
      int b = raw.length();
      while (b > a && (raw.charAt(b - 1) == ' ' || raw.charAt(b - 1) == '\t')) b--;
      String l = raw.substring(a, b);
      if (l.isEmpty() || !hasLongHexRun(l)) continue;
      String d = null;
      if (l.length() >= 7 && l.substring(0, 7).equalsIgnoreCase("sha256:")) {
        String rest = l.substring(7);
        if (rest.length() >= 64 && isHexRun(rest, 0) && afterDigestOk(rest, 64)) {
          d = rest.substring(0, 64).toLowerCase(Locale.ROOT);
        }
      } else if (l.length() >= 64 && isHexRun(l, 0) && afterDigestOk(l, 64)) {
        d = l.substring(0, 64).toLowerCase(Locale.ROOT);
      }
      if (d == null || !d.equals(digest)) return false;
    }
    return true;
  }

  /** v0.3.3: after a 64-hex token the line must end or continue with a blank / '*' and no further hex run. */
  private static boolean afterDigestOk(String s, int at) {
    if (s.length() == at) return true;
    char sep = s.charAt(at);
    if (sep != ' ' && sep != '\t' && sep != '*') return false;
    int f = at + 1;
    while (f < s.length() && (s.charAt(f) == ' ' || s.charAt(f) == '\t')) f++;
    if (f < s.length() && s.charAt(f) == '*') f++;
    return !hasLongHexRun(s.substring(f));
  }

  /** v0.3.3: true when the text contains a run of 64 or more consecutive hex digits. */
  private static boolean hasLongHexRun(String s) {
    int run = 0;
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      boolean hex =
          (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F');
      if (hex) {
        if (++run >= 64) return true;
      } else {
        run = 0;
      }
    }
    return false;
  }

  /**
   * v0.3.3 (SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29 cross-patch):
   * reconciles the two independent SHA-256 sources — the API asset {@code digest} (64-hex or
   * null) and the text of the release's {@code .sha256} asset. Returns the digest to verify
   * against, or null when neither source has a usable digest OR when both are present and
   * disagree (a swapped asset must never pass).
   */
  public static String reconcileSha(String apiDigestHex, String shaFileText) {
    String fromApi = sha256Digest(apiDigestHex);
    String fromFile = parseSha256File(shaFileText);
    if (fromApi != null && fromFile != null) {
      return fromApi.equals(fromFile) ? fromApi : null;
    }
    return fromApi != null ? fromApi : fromFile;
  }

  /**
   * v0.2.3 audit: update assets must come from this repository's own HTTPS release download
   * origin. The GitHub API JSON supplies {@code browser_download_url} / {@code sha256} asset
   * URLs verbatim; nothing used to stop a tampered or malformed document from pointing
   * {@code startUpdate()} at a plain HTTP host or another repository (both the APK
   * and its .sha256 digest would then come from the same untrusted place). Only
   * {@code https://github.com/WaraGe/PadGuard/releases/download/…} URLs with no whitespace or
   * control characters are accepted; the web fallback builds exactly this prefix.
   */
  public static final String TRUSTED_DOWNLOAD_PREFIX =
      "https://github.com/" + REPO + "/releases/download/";

  public static boolean trustedReleaseAssetUrl(String url) {
    if (url == null) return false;
    if (!url.startsWith(TRUSTED_DOWNLOAD_PREFIX)) return false;
    if (url.length() > 512) return false;
    // v0.2.6 audit: the path after the prefix must be a plain relative asset path — no empty
    // segment ("/"), no "//" and no ".." traversal segment.
    String rest = url.substring(TRUSTED_DOWNLOAD_PREFIX.length());
    if (rest.isEmpty() || rest.startsWith("/") || rest.contains("//") || rest.contains("..")) {
      return false;
    }
    for (int i = 0; i < url.length(); i++) {
      char c = url.charAt(i);
      if (c <= 0x20 || c == 0x7F || c == '\\' || c == '?' || c == '#') return false;
    }
    return true;
  }

  /** v0.1.4: line separators accepted in a .sha256 text (LF, CR, U+2028, U+2029). */
  private static boolean isShaLineBreak(char c) {
    return c == '\n' || c == '\r' || c == '\u2028' || c == '\u2029';
  }

  /** True when the 64 chars at {@code at} are all hexadecimal ([0-9a-fA-F]). */
  private static boolean isHexRun(String s, int at) {
    for (int i = 0; i < 64; i++) {
      char ch = s.charAt(at + i);
      boolean hex =
          (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F');
      if (!hex) return false;
    }
    return true;
  }

  /**
   * Summarises a release body for the popup: at most {@code maxLines} non-empty lines, with
   * markdown heading markers, table rules, horizontal rules and code fences stripped and very
   * long lines shortened. No overall character cap — see {@link #summarizeNotes(String, int, int)}.
   */
  public static String summarizeNotes(String body, int maxLines) {
    return summarizeNotes(body, maxLines, 0);
  }

  /**
   * v0.1.13: popup summary with an optional overall character cap.
   *
   * <p>The popup never gets more than {@code maxLines} lines (each at most
   * {@link #MAX_NOTES_LINE_CHARS} characters). v0.1.13 adds:
   *
   * <ul>
   *   <li>markdown table separator rows ({@code |---|---|}, {@code | :-- | --: |}) and horizontal
   *       rules ({@code ---}, {@code ***}, {@code ___}, {@code - - -}) are dropped instead of
   *       being shown as literal text in the update popup;
   *   <li>a table row {@code | a | b |} is folded into {@code a · b};
   *   <li>unpaired surrogates (a lone {@code \uD83D} left by a broken escape) are removed and
   *       every cut steps back before a surrogate pair, so the popup never shows a broken emoji;
   *   <li>when {@code maxChars > 0} the whole summary is shortened to at most {@code maxChars}
   *       characters (the viewport/font-scale limit from {@link UiMetrics#popupNotesLimit}).
   * </ul>
   */
  public static String summarizeNotes(String body, int maxLines, int maxChars) {
    return summarizeNotesCapped(body, maxLines, maxChars, MAX_NOTES_LINE_CHARS);
  }

  /**
   * v0.2.8: shared cleaner behind {@link #summarizeNotes(String, int, int)} (each line cut to
   * {@link #MAX_NOTES_LINE_CHARS}) and {@link #notesFull(String)} (no per-line cut — the line cap
   * is the overall {@link #NOTES_FULL_MAX_CHARS}).
   */
  private static String summarizeNotesCapped(String body, int maxLines, int maxChars, int lineCap) {
    if (body == null || maxLines <= 0) return "";
    String[] lines = body.replace("\r\n", "\n").replace('\r', '\n').split("\n");
    StringBuilder sb = new StringBuilder();
    int used = 0;
    boolean inCode = false;
    for (String raw : lines) {
      // v0.2.5 audit (cross-patch with PadCTS v1.2.8): release notes are remote text shown in
      // the update dialog. Clean every line with the same Diagnostic rule as device output
      // (ANSI/VT escapes, C0/C1 controls, bidi/zero-width FORMAT, Unicode line separators)
      // before markdown stripping.
      String line = Diagnostic.clean(raw);
      if (line.startsWith("```")) {
        inCode = !inCode;
        continue;
      }
      if (inCode) continue;
      if (line.isEmpty() || line.startsWith("<!--")) continue;
      // v0.1.13: '---', '***', '___' and table separator rows like |---|---| are markdown
      // formatting, not release notes text — v0.1.12 only skipped the exact line "---".
      if (isMarkdownRule(line)) continue;
      while (line.startsWith("#")) line = line.substring(1).trim();
      if (line.isEmpty() || isMarkdownRule(line)) continue;
      // v0.1.12: strip inline markdown so the popup shows clean text instead of "**bold**" and
      // backticks around code names. Only the two emphasis/code markers are removed; package
      // names, underscores and parentheses stay untouched.
      line = stripInlineMarkdown(line);
      if (line.isEmpty()) continue;
      // v0.1.13: a table row | a | b | becomes "a · b" — the pipes and column padding broke
      // lines into punctuation soup in the popup.
      if (line.length() >= 3 && line.startsWith("|") && line.indexOf('|', 1) > 0) {
        line = tableRow(line);
        if (line.isEmpty()) continue;
      }
      String clean = stripLoneSurrogates(line);
      if (lineCap > 0 && clean.length() > lineCap) clean = cutWithEllipsis(clean, lineCap);
      line = clean;
      if (line.isEmpty()) continue;
      if (sb.length() > 0) sb.append('\n');
      sb.append(line);
      used++;
      if (maxChars > 0 && sb.length() >= maxChars) break;
      if (used >= maxLines) break;
    }
    String out = stripLoneSurrogates(sb.toString());
    // v0.2.3 audit: a summary whose length is exactly maxChars fits the cap and must not be
    // cut to maxChars-1 + "…" (the old ">=" dropped the last character of an exact fit).
    if (maxChars > 0 && out.length() > maxChars) {
      String cut = cutWithEllipsis(out, maxChars);
      // a trailing newline / blank before the ellipsis would look like a broken line
      int e = cut.length() - 1;
      while (e > 0 && Character.isWhitespace(cut.charAt(e - 1))) e--;
      out = e < cut.length() - 1 ? cut.substring(0, e) + "…" : cut;
    }
    return out;
  }

  /**
   * v0.2.7 (PadCTS v1.3.0 cross-patch): compact one-line form of {@link #summarizeNotes} for the
   * update card — the cleaned lines are joined with " · " and the whole result is capped at
   * {@code maxChars} (surrogate-safe, never a doubled ellipsis). Empty input returns "".
   */
  public static String summarizeLine(String body, int maxChars) {
    if (body == null || body.isEmpty()) return "";
    String s = summarizeNotes(body, MAX_NOTES_LINES, maxChars > 0 ? maxChars : 0);
    if (s.isEmpty()) return "";
    StringBuilder sb = new StringBuilder();
    for (String raw : s.split("\n")) {
      String line = raw.trim();
      if (line.isEmpty()) continue;
      if (sb.length() > 0) sb.append(" \u00b7 ");
      sb.append(line);
    }
    String out = stripLoneSurrogates(sb.toString());
    if (maxChars > 0 && out.length() > maxChars) {
      int end = Math.max(0, maxChars - 1);
      if (end > 0 && Character.isHighSurrogate(out.charAt(end - 1))) end--;
      out = out.substring(0, end).trim();
      if (!out.endsWith("\u2026")) out = out + "\u2026";
    }
    return out;
  }

  /**
   * v0.2.8 (PadCTS v1.3.2 cross-patch): collapsed one-line release-note summary length on the
   * update card.
   */
  public static final int NOTES_SUMMARY_CHARS = 220;
  /** v0.2.8: safety cap of the expanded release notes shown on the update card. */
  public static final int NOTES_FULL_MAX_CHARS = 4000;
  /** v0.2.8: most lines of expanded release notes shown on the update card. */
  public static final int NOTES_FULL_MAX_LINES = 200;

  /**
   * v0.2.8 (PadCTS v1.3.2 cross-patch): true when the cleaned release notes are longer than the
   * collapsed one-line summary, so the update card offers the 접기/펼치기 control. Short notes
   * never show a toggle.
   */
  public static boolean notesCollapsible(String body) {
    String full = notesFull(body);
    return !full.isEmpty() && full.length() > NOTES_SUMMARY_CHARS;
  }

  /**
   * v0.2.8 (PadCTS v1.3.2 cross-patch): the expanded release notes for the update card — the
   * same cleaned, markdown-stripped multi-line text as the dialog, capped at
   * {@link #NOTES_FULL_MAX_CHARS} (surrogate-safe) and at most {@link #NOTES_FULL_MAX_LINES}
   * lines.
   */
  public static String notesFull(String body) {
    if (body == null) return "";
    return summarizeNotesCapped(
        body, NOTES_FULL_MAX_LINES, NOTES_FULL_MAX_CHARS, NOTES_FULL_MAX_CHARS);
  }

  /**
   * v0.2.7: decimal size label using only KB/MB/GB/TB (1,000 B = 1 KB, 1,000,000 B = 1 MB).
   * Negative input returns "". Never emits binary units (KiB/MiB/GiB). A value that rounds to
   * 1000.00 in its unit is promoted (999,999 B → "1.00 MB", not "1000.00 KB").
   */
  public static String formatBytes(long bytes) {
    if (bytes < 0L) return "";
    if (bytes < 1000L) return bytes + " B";
    double v = bytes / 1000.0;
    String[] units = {"KB", "MB", "GB", "TB"};
    int u = 0;
    while (u < units.length - 1 && Math.round(v * 100.0) >= 100000L) {
      v /= 1000.0;
      u++;
    }
    return String.format(Locale.ROOT, "%.2f %s", v, units[u]);
  }

  /**
   * v0.2.7: metadata read from a verified pending APK file (no network, no install) — the
   * version name, version code, minSdk and byte size. The Android part fills it from
   * {@code PackageManager.getPackageArchiveInfo}; any field the platform could not parse stays
   * 0 / "" and is shown as "?" rather than guessed.
   */
  public static final class PendingMeta {
    public final int minSdk;
    public final long versionCode;
    public final String versionName;
    public final long sizeBytes;

    public PendingMeta(int minSdk, long versionCode, String versionName, long sizeBytes) {
      this.minSdk = Math.max(0, minSdk);
      this.versionCode = Math.max(0L, versionCode);
      String vn = versionName == null ? "" : versionName.trim();
      this.versionName = vn.length() > 32 ? vn.substring(0, 32) : vn;
      this.sizeBytes = Math.max(0L, sizeBytes);
    }

    /** "v0.2.7" when parsed, else "?". */
    public String versionLabel() {
      return versionName.isEmpty() ? "?" : "v" + versionName;
    }

    public String versionCodeLabel() {
      return versionCode > 0L ? String.valueOf(versionCode) : "?";
    }

    public String minSdkLabel() {
      return minSdk > 0 ? String.valueOf(minSdk) : "?";
    }
  }

  /** v0.1.13: longest single notes line kept in the update popup summary. */
  public static final int MAX_NOTES_LINE_CHARS = 140;

  /**
   * v0.1.13: true when the line is only markdown formatting — a horizontal rule ({@code ---},
   * {@code ***}, {@code ___}, {@code - - -}) or a table separator row ({@code |---|---|},
   * {@code | :-- | --: |}). A line with any other character (letters, digits, emoji) is content.
   */
  static boolean isMarkdownRule(String line) {
    if (line == null) return false;
    String s = line.trim();
    if (s.length() < 3) return false;
    int ruleChars = 0;
    boolean pipe = false;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '-' || c == '*' || c == '_') ruleChars++;
      else if (c == '|' || c == ':') pipe = true;
      else if (c == ' ' || c == '\t') continue;
      else return false;
    }
    return ruleChars >= 3 || (pipe && ruleChars >= 1);
  }

  /** v0.1.13: folds one markdown table row {@code | a | b |} into {@code a · b}. */
  static String tableRow(String line) {
    if (line == null) return "";
    String s = line.trim();
    if (s.startsWith("|")) s = s.substring(1);
    if (s.endsWith("|")) s = s.substring(0, s.length() - 1);
    String[] cells = s.split("\\|", -1);
    StringBuilder out = new StringBuilder();
    for (String cell : cells) {
      String v = cell.trim();
      if (v.isEmpty()) continue;
      if (out.length() > 0) out.append(" · ");
      out.append(v);
    }
    return out.toString().trim();
  }

  /**
   * v0.1.13: shortens {@code s} to at most {@code maxChars} UTF-16 units with a trailing ellipsis
   * when it does not fit in fewer than {@code maxChars} units. If the cut would land between a
   * high and a low surrogate (an emoji or another supplementary character), the high surrogate is
   * dropped so the result never ends with half a character.
   */
  public static String cutWithEllipsis(String s, int maxChars) {
    if (s == null) return "";
    if (maxChars <= 0) return "";
    if (s.length() < maxChars) return s;
    if (maxChars == 1) return "…";
    int cut = maxChars - 1;
    if (Character.isHighSurrogate(s.charAt(cut - 1))) cut--;
    if (cut <= 0) return "…";
    return s.substring(0, cut) + "…";
  }

  /**
   * v0.1.13: drops unpaired surrogate code units (a lone high surrogate cut from an emoji, a stray
   * low surrogate left by a broken {@code \\uXXXX} escape) while keeping every valid surrogate pair.
   */
  public static String stripLoneSurrogates(String s) {
    if (s == null) return "";
    StringBuilder sb = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (Character.isHighSurrogate(c)) {
        if (i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) {
          sb.append(c).append(s.charAt(++i));
        }
      } else if (!Character.isLowSurrogate(c)) {
        sb.append(c);
      }
    }
    return sb.toString();
  }

  /** v0.1.12: removes inline markdown markers ({@code **} bold, backticks) from one notes line. */
  private static String stripInlineMarkdown(String line) {
    if (line == null || line.isEmpty()) return "";
    StringBuilder sb = new StringBuilder(line.length());
    for (int i = 0; i < line.length(); i++) {
      char c = line.charAt(i);
      if (c == '*' && i + 1 < line.length() && line.charAt(i + 1) == '*') {
        i++;
        continue;
      }
      if (c == '`') continue;
      sb.append(c);
    }
    return sb.toString().trim();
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

  /**
   * Removes surrounding whitespace and a single leading "v"/"V".
   * v0.1.19 audit: a lone "v" / "V" normalizes to "" (the empty version) instead of "v", so a
   * release tag that is only the prefix is rejected as "no version" everywhere — the copied
   * summary no longer prints "· vv" and compareVersions("v", …) treats it as no version.
   */
  public static String normalizeVersion(String value) {
    if (value == null) return "";
    String t = value.trim();
    if (t.equals("v") || t.equals("V")) return "";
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
      // v0.2.0 audit: numeric parts are compared as arbitrary-size digit runs. parseLongOrZero
      // saturated any overflow to Long.MAX_VALUE, so two different huge parts
      // ("1.99999999999999999999" vs "1.99999999999999999998", 9223372036854775808 vs …807)
      // compared equal and isNewer() refused the update.
      String an = i < as.length ? leadingDigits(as[i]) : "";
      String bn = i < bs.length ? leadingDigits(bs[i]) : "";
      int c = compareDigitRuns(an, bn);
      if (c != 0) return c < 0 ? -1 : 1;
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

  /** v0.2.0 audit: the leading ASCII digits of a version part ("12abc" -> "12"; none -> ""). */
  private static String leadingDigits(String s) {
    if (s == null) return "";
    int i = 0;
    // v0.1.15 audit: only ASCII 0-9 count, so a full-width part like "0.1.１５" never reads as 15.
    while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') i++;
    return i == 0 ? "" : s.substring(0, i);
  }

  /**
   * v0.2.0 audit: compares two ASCII digit runs as unsigned numbers of any length — leading
   * zeros are ignored (an empty run counts as 0), then the longer run is larger, and equal-length
   * runs compare lexicographically. No value ever saturates.
   */
  private static int compareDigitRuns(String a, String b) {
    String x = stripLeadingZeros(a == null || a.isEmpty() ? "0" : a);
    String y = stripLeadingZeros(b == null || b.isEmpty() ? "0" : b);
    if (x.length() != y.length()) return x.length() < y.length() ? -1 : 1;
    return x.compareTo(y);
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

  // ---------------------------------------------------------------- pending-install slot (v0.0.8)

  /** No pending APK name was recorded — nothing to restore and nothing to forget. */
  public static final int PENDING_NONE = 0;
  /** The recorded APK name is safe, the file exists and it is still newer: keep offering it. */
  public static final int PENDING_USE = 1;
  /** A pending name is recorded but cannot be used — forget it and its file. */
  public static final int PENDING_CLEAR = 2;

  /**
   * Version inside a release APK file name ({@code PadGuard-0.0.8.apk} → {@code 0.0.8}), or ""
   * when the name does not follow the release naming rule. Pure string work: a stored preference
   * value never becomes a path by itself.
   */
  public static String versionFromApkName(String name) {
    if (name == null) return "";
    String n = name.trim();
    if (!n.equals(name) || !n.startsWith(APK_PREFIX) || !n.endsWith(APK_SUFFIX)) return "";
    String v = n.substring(APK_PREFIX.length(), n.length() - APK_SUFFIX.length());
    return isVersionLike(v) ? v : "";
  }

  /**
   * True when a pending downloaded APK is still newer than the installed version. Once the user
   * has installed it (same or older), the cached file is stale and must not reopen the installer.
   */
  public static boolean pendingStillUseful(String pendingFileName, String currentVersion) {
    String pendingVersion = versionFromApkName(pendingFileName);
    if (pendingVersion.isEmpty()) return false;
    return isNewer(currentVersion, pendingVersion);
  }

  /**
   * v0.0.8 audit — pending-install slot decision, pure Java so the race-prone cases are tested:
   * the {@code update_pending_apk} preference holds a plain file name from an earlier session,
   * which may have been tampered with, may point to a file the OS already cleared from
   * {@code cache/updates}, or may be an APK the user has since installed by hand. The caller
   * (MainActivity.loadUpdateState) passes the name, whether it is a safe plain {@code *.apk} name
   * (no path separators), whether the file exists, and the running app version.
   *
   * <ul>
   *   <li>no name → {@link #PENDING_NONE};
   *   <li>unsafe name (path parts, not {@code PadGuard-<version>.apk}), missing file, or a version
   *       that is no longer newer than the installed app → {@link #PENDING_CLEAR};
   *   <li>otherwise → {@link #PENDING_USE}.
   * </ul>
   */
  public static int pendingState(
      String pendingFileName, boolean validName, boolean fileExists, String currentVersion) {
    return pendingState(pendingFileName, validName, fileExists, true, currentVersion);
  }

  /**
   * v0.1.2 audit: same decision with a separate "file is intact" flag. A recorded pending APK
   * whose file is present but is a symbolic link or a damaged archive (0 bytes, not a ZIP,
   * truncated before the end-of-central-directory record) is forgotten and deleted just like a
   * missing one, instead of being offered to the system installer where it fails with a cryptic
   * parse error — or, for a link, makes the installer follow it outside cache/updates.
   */
  public static int pendingState(
      String pendingFileName,
      boolean validName,
      boolean fileExists,
      boolean fileIntact,
      String currentVersion) {
    if (pendingFileName == null || pendingFileName.isEmpty()) return PENDING_NONE;
    if (!validName || !fileExists || !fileIntact) return PENDING_CLEAR;
    if (!pendingStillUseful(pendingFileName, currentVersion)) return PENDING_CLEAR;
    return PENDING_USE;
  }

  /**
   * v0.1.5: read-only open that never follows a symbolic link. LinkOption.NOFOLLOW_LINKS is
   * honoured inside open(2), so a link planted at the path between the earlier
   * {@link #isSymlink(File)} check and this open (the check-then-use TOCTOU window the v0.1.2
   * guards left open) makes the open fail with an IOException instead of redirecting the read to
   * another file. minSdk 28 ships java.nio.file (API 26).
   */
  private static FileChannel openReadNoFollow(File file) throws IOException {
    return FileChannel.open(file.toPath(), StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
  }

  /** v0.1.5: create-new write open that never follows a symbolic link (same TOCTOU rule). */
  private static FileChannel openWriteNoFollow(File file) throws IOException {
    // v0.1.8: CREATE_NEW (O_CREAT|O_EXCL) instead of TRUNCATE_EXISTING — the .part path is
    // deleted and re-checked beforehand, and if anything (regular file, hard link, symbolic
    // link) reappears between that check and this open, the open fails instead of truncating
    // or writing through it.
    return FileChannel.open(
        file.toPath(),
        StandardOpenOption.CREATE_NEW,
        StandardOpenOption.WRITE,
        LinkOption.NOFOLLOW_LINKS);
  }

  /** v0.1.5: fills {@code dst} from {@code pos} on a channel (positional reads), false at EOF early. */
  private static boolean readFullyAt(FileChannel ch, byte[] dst, long pos) throws IOException {
    ByteBuffer bb = ByteBuffer.wrap(dst);
    long p = pos;
    while (bb.hasRemaining()) {
      int n = ch.read(bb, p);
      if (n < 0) return false;
      p += n;
    }
    return true;
  }

  /**
   * v0.1.8: true when {@code f} matches an existing directory entry without following a link
   * (a dangling symbolic link still counts as present). Used before deleting/re-checking the
   * {@code .part} path so a hard link or regular file planted there is unlinked too.
   */
  private static boolean existsNoFollow(File f) {
    if (f == null) return true;
    try {
      return Files.exists(f.toPath(), LinkOption.NOFOLLOW_LINKS);
    } catch (RuntimeException | Error e) {
      return true; // cannot tell -> treat as present and refuse instead of assuming it is free
    }
  }

  /**
   * v0.1.8: NOFOLLOW attributes of {@code f} when the path itself is a regular file, else null.
   * {@code File.isFile()} follows a symbolic link and {@code isSymlink() + isFile()} are two
   * separate lookups; one {@code readAttributes(..., NOFOLLOW_LINKS)} both refuses links and
   * rejects directories, FIFOs and devices (opening a FIFO for reading would block).
   */
  private static BasicFileAttributes regularNoFollow(File f) {
    if (f == null) return null;
    try {
      BasicFileAttributes a =
          Files.readAttributes(f.toPath(), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
      return a.isRegularFile() ? a : null;
    } catch (IOException | RuntimeException | Error e) {
      return null;
    }
  }

  /** v0.1.8: true when {@code f} itself is a regular file and not a symbolic link. */
  static boolean isRegularNoFollow(File f) {
    return regularNoFollow(f) != null;
  }

  /**
   * v0.1.2: true when {@code f} itself is a symbolic link (checked without following it).
   * {@link java.nio.file.Files#isSymbolicLink} exists from Android API 26 (minSdk 28). A link is
   * never a verified update file: File.isFile()/length()/FileOutputStream all follow it, so a link
   * planted at cache/updates/PadGuard-&lt;v&gt;.apk (or its .part) could otherwise make PadGuard
   * read, hash, overwrite or hand to the installer whatever file it points at.
   */
  static boolean isSymlink(File f) {
    if (f == null) return false;
    try {
      return java.nio.file.Files.isSymbolicLink(f.toPath());
    } catch (RuntimeException | Error e) {
      // v0.3.6 audit (PadCTS v1.3.12 · NextStop v0.1.32 parity): a security check that cannot
      // run is fail-closed — the path is treated as a link, never as a safe regular file.
      return true;
    }
  }

  /**
   * v0.1.2: cheap structural check of a cached APK file on disk (no full read): it must not be a
   * symbolic link, and its size, ZIP local-header signature and end-of-central-directory record
   * (in the last 22 + 65,535 bytes) must be consistent. Returns false for missing files,
   * directories, links, empty files and truncated/corrupt archives.
   */
  public static boolean apkFileIntact(File file) {
    // v0.1.8: a single NOFOLLOW_LINKS FileChannel open is the only open, bracketed by a
    // regular-file check BEFORE and AFTER the open (regularNoFollow). File.isFile() follows a
    // link, and a non-regular entry (FIFO, device) could be opened and block; the attribute
    // snapshots (fileKey = device + inode on Linux) also confirm the path still names the same
    // regular file after the open, so a swap between check and open is refused.
    BasicFileAttributes before = regularNoFollow(file);
    if (before == null) return false;
    try (FileChannel ch = openReadNoFollow(file)) {
      BasicFileAttributes after = regularNoFollow(file);
      if (after == null) return false;
      if (before.fileKey() != null
          && after.fileKey() != null
          && !before.fileKey().equals(after.fileKey())) return false;
      long length = ch.size();
      if (length < 22L) return false;
      byte[] head = new byte[4];
      if (!readFullyAt(ch, head, 0)) return false;
      boolean startZip =
          head[0] == 'P'
              && head[1] == 'K'
              && ((head[2] == 3 && head[3] == 4) || (head[2] == 5 && head[3] == 6));
      if (!startZip) return false;
      int tailLen = (int) Math.min(length, 22L + 0xFFFFL);
      byte[] tail = new byte[tailLen];
      if (!readFullyAt(ch, tail, length - tailLen)) return false;
      long base = length - tailLen;
      for (int i = tailLen - 22; i >= 0; i--) {
        if (tail[i] == 'P' && tail[i + 1] == 'K' && tail[i + 2] == 5 && tail[i + 3] == 6) {
          if (validEocdAt(tail, i, base, length)) return true;
        }
      }
      return false;
    } catch (IOException | RuntimeException e) {
      return false;
    }
  }

  /** EOCD check for a window starting at absolute offset {@code base} of a {@code total}-byte file. */
  private static boolean validEocdAt(byte[] b, int pos, long base, long total) {
    if (pos < 0 || pos + 22 > b.length) return false;
    int disk = le16(b, pos + 4);
    int cdDisk = le16(b, pos + 6);
    int entriesDisk = le16(b, pos + 8);
    int entries = le16(b, pos + 10);
    long cdSize = le32(b, pos + 12);
    long cdOffset = le32(b, pos + 16);
    int commentLen = le16(b, pos + 20);
    if (disk != 0 || cdDisk != 0) return false;
    if (entriesDisk != entries) return false;
    long absPos = base + pos;
    if (absPos + 22L + commentLen != total) return false;
    if (cdOffset + cdSize > absPos) return false;
    return true;
  }

  private static int le16(byte[] b, int pos) {
    return (b[pos] & 0xff) | ((b[pos + 1] & 0xff) << 8);
  }

  private static long le32(byte[] b, int pos) {
    return (b[pos] & 0xffL)
        | ((b[pos + 1] & 0xffL) << 8)
        | ((b[pos + 2] & 0xffL) << 16)
        | ((b[pos + 3] & 0xffL) << 24);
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
    // v0.1.8: refuse anything that is not a regular file (directory, FIFO, device, link) before
    // the NOFOLLOW open — opening a FIFO for reading would block, and a link must never hash.
    if (!isRegularNoFollow(file)) throw new IOException("not a regular file");
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      // v0.1.5: NOFOLLOW_LINKS open — a link swapped in after isSymlink() fails the open instead
      // of making the hash come from the link's target.
      try (FileChannel ch = openReadNoFollow(file)) {
        ByteBuffer buf = ByteBuffer.allocate(64 * 1024);
        int n;
        while ((n = ch.read(buf)) != -1) {
          if (n > 0) md.update(buf.array(), 0, n);
          buf.clear();
        }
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

  /**
   * v0.3.10 (PayCal v0.6.2 · SmoothOS v0.5.7 parity): a cache key for a regular file read WITHOUT
   * following a symbolic link — {@code name:size:lastModified} from NOFOLLOW attributes, or ""
   * for a missing file, a directory, a special file or a symbolic link. The pending-APK SHA-256
   * and signer caches are keyed on this string, so a planted link is never hashed or parsed.
   */
  public static String regularFileKey(File f) {
    BasicFileAttributes a = regularNoFollow(f);
    if (a == null) return "";
    return f.getName() + ":" + a.size() + ":" + a.lastModifiedTime().toMillis();
  }

  /**
   * v0.3.10: the byte size of a regular file read WITHOUT following a symbolic link (0 for a
   * missing file, directory, special file or link). Card captions and the diagnostics report use
   * it instead of {@link File#length()}, which would report a link target's size.
   */
  public static long regularFileSize(File f) {
    BasicFileAttributes a = regularNoFollow(f);
    return a == null ? 0L : Math.max(0L, a.size());
  }

  /**
   * v0.3.11 (PayCal v0.6.4 · PadCTS v1.3.19 parity): a one-entry cache for the waiting APK's
   * signing-key lookup — the short fingerprint text and its relation to the installed app's
   * signer ({@link InstallCheck#signerState(String, String)}). The key is the path, the NOFOLLOW
   * size and the NOFOLLOW modification time; a symbolic link, a special file, an empty file, a
   * file larger than {@link #MAX_APK_BYTES} or a missing time stamp is never cached or returned.
   * {@link #hits} counts renders answered without a PackageManager archive lookup and
   * {@link #misses} new lookups stored. A new pending file, [파일 지우기] or a cleared slot calls
   * {@link #clear()}.
   */
  public static final class SignerCache {
    /** One remembered lookup: the archive's canonical signer fingerprint text and the state code. */
    public static final class Entry {
      public final String fingerprint;
      public final int state;

      public Entry(String fingerprint, int state) {
        this.fingerprint = fingerprint == null ? "" : fingerprint;
        this.state = state;
      }
    }

    private String key = "";
    private String fingerprint = "";
    private int state;
    private boolean has;
    /** Renders answered from the cache (no PackageManager archive lookup). */
    public int hits;
    /** New lookups stored in the cache. */
    public int misses;

    /** The remembered entry when the file key is unchanged, or null (the caller looks it up and puts it). */
    public synchronized Entry get(File file) {
      String k = cacheKey(file);
      if (k.isEmpty() || !has || !k.equals(key)) return null;
      hits++;
      return new Entry(fingerprint, state);
    }

    /** Remembers one lookup result under the file key. Links and irregular / empty files are ignored. */
    public synchronized void put(File file, String fingerprint, int state) {
      String k = cacheKey(file);
      if (k.isEmpty()) return;
      key = k;
      this.fingerprint = fingerprint == null ? "" : fingerprint;
      this.state = state;
      has = true;
      misses++;
    }

    /** Drops the remembered entry (new pending APK, cleared slot, [파일 지우기], SHA mismatch). */
    public synchronized void clear() {
      key = "";
      fingerprint = "";
      state = 0;
      has = false;
    }

    /**
     * Cache key — absolute path · NOFOLLOW size · NOFOLLOW modification time. "" for a missing
     * file, a symbolic link, a directory or special file, an empty file, a file over the 64 MB
     * cap, or a zero / negative time stamp (never cached).
     */
    static String cacheKey(File file) {
      if (file == null) return "";
      BasicFileAttributes a = regularNoFollow(file);
      if (a == null) return "";
      long len = a.size();
      long mtime = a.lastModifiedTime().toMillis();
      if (len <= 0L || len > MAX_APK_BYTES || mtime <= 0L) return "";
      return file.getAbsolutePath() + "|" + len + "|" + mtime;
    }
  }

  /**
   * v0.3.13 (PayCal v0.6.6 · PadFont v1.3.19 · PadCTS v1.3.21 parity): one-entry cache for the
   * waiting APK's manifest metadata ({@link PendingMeta}) keyed by the same
   * {@link SignerCache#cacheKey(File)} (absolute path · NOFOLLOW size · NOFOLLOW mtime) so a card
   * re-render never calls {@code PackageManager.getPackageArchiveInfo} again for the same file.
   * Links, special files, empty files and missing time stamps are never cached; a changed file
   * misses at once and a false {@code matches} clears {#meta()}.
   */
  public static final class PendingMetaCache {
    private String key = "";
    private PendingMeta meta;
    /** How many times the remembered metadata was reused without reading the archive. */
    public int hits;
    /** How many times freshly read metadata was stored. */
    public int misses;

    /** True when the remembered metadata still describes this file (else clears it and returns false). */
    public synchronized boolean matches(File file) {
      String k = SignerCache.cacheKey(file);
      if (k.isEmpty()) {
        key = "";
        meta = null;
        return false;
      }
      if (k.equals(key)) {
        hits++;
        return true;
      }
      key = "";
      meta = null;
      return false;
    }

    /** The remembered metadata — null when none matches the current file. */
    public synchronized PendingMeta meta() {
      return meta;
    }

    /** Stores freshly read metadata for {@code file}; a null value or invalid file clears the cache. */
    public synchronized void store(File file, PendingMeta value) {
      String k = SignerCache.cacheKey(file);
      if (k.isEmpty() || value == null) {
        key = "";
        meta = null;
        return;
      }
      misses++;
      key = k;
      meta = value;
    }

    /** Drops the remembered metadata (no waiting APK, after [파일 지우기], a new download or install). */
    public synchronized void clear() {
      key = "";
      meta = null;
    }
  }

  /**
   * v0.3.13 (PadFont v1.3.19 · PayCal v0.6.6 parity): install-compatibility fields read from the
   * waiting APK archive in the same single {@code PackageManager.getPackageArchiveInfo} call that
   * yields the signing key and the manifest metadata — package name, canonical signing-certificate
   * fingerprints (signing history included) and version code. Fields the platform could not parse
   * stay "" / 0 and never block the install ({@link InstallCheck}); installCompatibility no
   * longer reads the archive again.
   */
  public static final class InstallArchive {
    public final String packageName;
    public final String signers;
    public final long versionCode;

    public InstallArchive(String packageName, String signers, long versionCode) {
      String p = packageName == null ? "" : packageName.trim();
      this.packageName = p.length() > 255 ? p.substring(0, 255) : p;
      this.signers = signers == null ? "" : signers.trim().toLowerCase(Locale.ROOT);
      this.versionCode = Math.max(0L, versionCode);
    }
  }

  /**
   * v0.3.13 (PadFont v1.3.19 parity): caches the waiting APK's install-compatibility fields
   * ({@link InstallArchive}) keyed by path · NOFOLLOW byte size · NOFOLLOW mtime so the pre-install
   * check reuses the archive read the card already did instead of calling
   * {@code getPackageArchiveInfo} again. Links, special files, empty files and missing time
   * stamps are never cached (and clear the entry); a changed file misses at once.
   */
  public static final class InstallArchiveCache {
    private String key = "";
    private InstallArchive value;
    /** How many times the remembered install fields were reused without reading the archive. */
    public int hits;
    /** How many times freshly read install fields were stored. */
    public int misses;

    /** True when the remembered install fields still describe this file (else clears and returns false). */
    public synchronized boolean matches(File file) {
      String k = SignerCache.cacheKey(file);
      if (k.isEmpty()) {
        key = "";
        value = null;
        return false;
      }
      if (k.equals(key)) {
        hits++;
        return true;
      }
      key = "";
      value = null;
      return false;
    }

    /** The remembered install fields — null when none matches the current file. */
    public synchronized InstallArchive value() {
      return value;
    }

    /** Stores freshly read install fields for {@code file}; a null value or invalid file clears the cache. */
    public synchronized void store(File file, InstallArchive v) {
      String k = SignerCache.cacheKey(file);
      if (k.isEmpty() || v == null) {
        key = "";
        value = null;
        return;
      }
      misses++;
      key = k;
      value = v;
    }

    /** Drops the remembered install fields (no waiting APK, after [파일 지우기], a new download or install). */
    public synchronized void clear() {
      key = "";
      value = null;
    }
  }

  /**
   * v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): [파일 지우기] — deletes the verified pending
   * APK file in {@code dir} named {@code name} and nothing else. A symbolic link is unlinked as
   * the link only (its target is never touched), a real directory or special file is preserved
   * (returns false), a missing file or an unsafe name counts as already gone (true), and a
   * symbolic link at {@code dir} itself is refused (false) so nothing is deleted through it.
   */
  public static boolean deletePendingFile(File dir, String name) {
    if (dir == null || isSymlink(dir)) return false;
    boolean gone = true;
    if (name != null && isSafeApkName(name)) {
      File f = new File(dir, name);
      try {
        if (isSymlink(f)) {
          gone = java.nio.file.Files.deleteIfExists(f.toPath());
        } else if (isRegularNoFollow(f)) {
          gone = f.delete();
        } else if (existsNoFollow(f)) {
          gone = false; // a real directory or special file is never removed
        }
      } catch (IOException | RuntimeException e) {
        gone = false;
      }
    }
    return gone;
  }

  /** True only when the file is a regular (not symbolic-link) file and its SHA-256 equals {@code expectedHex}. */
  public static boolean verifySha256(File file, String expectedHex) {
    if (file == null || !isRegularNoFollow(file) || expectedHex == null) return false;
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
      if (isBlankColumn(col)) continue;
      out[n++] = col;
    }
    if (n == 0) return defaults;
    return n == out.length ? out : java.util.Arrays.copyOf(out, n);
  }

  /**
   * v0.1.13: true when a projection column name is null or made only of invisible characters.
   * {@code String.trim()} only strips characters up to U+0020, so a column name made of a
   * no-break space (U+00A0), an ideographic space (U+3000), a BOM (U+FEFF) or a zero-width
   * space/joiner (U+200B–U+200D, U+2060) slipped through v0.1.12's sanitizeProjection, and
   * MatrixCursor was built with an invisible column name that callers then failed to match.
   * Real column names ({@code _display_name}, {@code _size}, {@code _data}) are kept untouched.
   */
  public static boolean isBlankColumn(String col) {
    if (col == null) return true;
    for (int i = 0; i < col.length(); i++) {
      char c = col.charAt(i);
      if (c == ' ' || c == '\t' || c == '\n' || c == '\r') continue;
      if (Character.isWhitespace(c) || Character.isSpaceChar(c)) continue;
      if (c == '\uFEFF' || c == '\u200B' || c == '\u200C' || c == '\u200D' || c == '\u2060'
          || c == '\u00AD') continue;
      return false;
    }
    return true;
  }

  /**
   * Deletes stale update files from {@code dir}, keeping {@code keepName} (the verified APK that is
   * being installed now; pass null to clear the whole download cache once the update is installed).
   * Returns how many files were removed. v1.1.5: PadGuard never pruned cache/updates, so every
   * in-app update left the previous ~0.5 MB APK behind for good (PadCTS already cleaned up on
   * commit).
   *
   * <p>v0.1.2 audit: only PadGuard's own files are touched — {@code PadGuard-*.apk}, a leftover
   * partial download {@code PadGuard-*.apk.part} and an orphan {@code PadGuard-*.apk.idsig}. The
   * old rule deleted any {@code *.part} in the directory (including another file's
   * {@code notes.part}), so a {@code PadGuard-} prefix now guards every pattern. A symbolic link
   * is judged by its own name and only the link is unlinked (File.delete() never follows it),
   * including a dangling link that isFile() reports as false; a real subdirectory is never
   * touched. v0.1.3: a symbolic link at {@code dir} itself is refused (returns 0) — listing and
   * deleting through it would touch the directory it points at. Orphaned partial downloads older
   * than {@link #ORPHAN_PART_MAX_AGE_MS} are cleaned by {@link #pruneOrphanParts}.
   */
  public static int pruneUpdateDownloads(File dir, String keepName) {
    // v0.1.3: a symbolic link at the updates directory is never listed or deleted through — the
    // files behind it belong to another directory.
    if (dir == null || isSymlink(dir) || !dir.isDirectory()) return 0;
    File[] files = dir.listFiles();
    if (files == null) return 0;
    int deleted = 0;
    for (File f : files) {
      if (f == null) continue;
      String n = f.getName();
      boolean link = isSymlink(f);
      if (!link && !f.isFile()) continue;
      boolean prefixed = n.startsWith(APK_PREFIX);
      boolean apk = prefixed && n.endsWith(APK_SUFFIX);
      boolean part = prefixed && n.endsWith(APK_SUFFIX + ".part");
      boolean idsig = prefixed && n.endsWith(APK_SUFFIX + ".idsig");
      if (!apk && !part && !idsig) continue;
      if (keepName != null && (n.equals(keepName) || n.equals(keepName + ".idsig"))) continue;
      if (f.delete()) deleted++;
    }
    return deleted;
  }

  /**
   * v0.1.3 audit: an unfinished download ({@code PadGuard-*.apk.part}) older than six hours is an
   * orphan. A download that failed with the app process killed mid-write left its {@code .part}
   * behind with no later prune to remove it (pruning only runs after a finished download or when a
   * pending install is cleared), so the cache could keep stale partial files for good. The six
   * hour threshold keeps a short-lived {@code .part} of a download that is still being written.
   */
  public static final long ORPHAN_PART_MAX_AGE_MS = 6L * 60L * 60L * 1000L;

  /** True when an unfinished PadGuard download is older than {@code maxAgeMs} (strictly). */
  public static boolean isOrphanPartStale(long lastModifiedMs, long nowMs, long maxAgeMs) {
    if (lastModifiedMs <= 0 || maxAgeMs < 0) return false;
    long age = nowMs - lastModifiedMs;
    return age > maxAgeMs;
  }

  /**
   * v0.1.3: deletes orphaned partial downloads in {@code dir}: a {@code PadGuard-*.apk.part} file
   * whose last-modified time is more than {@code maxAgeMs} before {@code nowMs}. A symbolic link
   * with that name is unlinked at once (never followed); unrelated {@code *.part} files and real
   * subdirectories are left alone, like {@link #pruneUpdateDownloads}. Returns how many entries
   * were removed. A symbolic link at {@code dir} itself is refused (nothing is listed through it).
   */
  public static int pruneOrphanParts(File dir, long nowMs, long maxAgeMs) {
    if (dir == null || isSymlink(dir) || !dir.isDirectory() || maxAgeMs < 0) return 0;
    File[] files = dir.listFiles();
    if (files == null) return 0;
    int deleted = 0;
    for (File f : files) {
      if (f == null) continue;
      String n = f.getName();
      if (!n.startsWith(APK_PREFIX) || !n.endsWith(APK_SUFFIX + ".part")) continue;
      if (isSymlink(f)) {
        if (f.delete()) deleted++;
        continue;
      }
      if (!f.isFile()) continue;
      if (isOrphanPartStale(f.lastModified(), nowMs, maxAgeMs) && f.delete()) deleted++;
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

  /**
   * v0.1.18: an optional JSON string field — absent/null stays null, a standard string is
   * returned as is, and any other JSON type (number, boolean, array, object) rejects the
   * document instead of being coerced with {@code String.valueOf}.
   */
  private static String optionalString(Map<String, Object> m, String key) throws IOException {
    Object v = m.get(key);
    if (v == null) return null;
    if (!(v instanceof String)) throw new IOException("release " + key + " is not a string");
    return (String) v;
  }

  /**
   * v0.1.18: a JSON boolean field — absent stays false, a real boolean is returned, and anything
   * else (the string "true", the number 1, null) rejects the document. The old
   * {@code Boolean.parseBoolean(String.valueOf(v))} read "true" as true and 1 as false.
   */
  private static boolean strictBoolean(Map<String, Object> m, String key) throws IOException {
    if (!m.containsKey(key)) return false;
    Object v = m.get(key);
    if (v instanceof Boolean) return (Boolean) v;
    throw new IOException("release " + key + " is not a boolean");
  }

  /** v0.1.18: true for a finite, non-negative number (Infinity / NaN / negatives fail). */
  private static boolean isFiniteNonNegative(double d) {
    return !Double.isNaN(d) && !Double.isInfinite(d) && d >= 0d;
  }

  /** v0.1.12: true when {@code h} is exactly four ASCII hexadecimal digits ([0-9a-fA-F]). */
  private static boolean isAsciiHex4(String h) {
    if (h == null || h.length() != 4) return false;
    for (int i = 0; i < 4; i++) {
      char c = h.charAt(i);
      boolean ok =
          (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
      if (!ok) return false;
    }
    return true;
  }

  private static final class Parser {
    private final String s;
    private int pos;
    private int depth;

    Parser(String s) {
      this.s = s;
    }

    /** Enters one container level; more than {@link #MAX_JSON_DEPTH} levels is an IOException. */
    private void enter() throws IOException {
      if (depth >= MAX_JSON_DEPTH) throw new IOException("JSON nesting too deep");
      depth++;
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
      enter();
      try {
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
      } finally {
        depth--;
      }
    }

    private List<Object> array() throws IOException {
      enter();
      try {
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
      } finally {
        depth--;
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
              // v0.1.12 audit: a JSON unicode escape is exactly four ASCII hex digits (RFC 8259).
              // Integer.parseInt(hex, 16) also accepts a sign and any Unicode digit, so an escape
              // written with a plus sign or full-width digits used to decode to 'A' — a non-JSON
              // escape slipping through the release parser. Anything else is a malformed document.
              if (pos + 4 > s.length()) throw new IOException("bad unicode escape");
              String hex = s.substring(pos, pos + 4);
              if (!isAsciiHex4(hex)) throw new IOException("bad unicode escape \\u" + hex);
              sb.append((char) Integer.parseInt(hex, 16));
              pos += 4;
              break;
            default:
              throw new IOException("bad escape \\" + e);
          }
        } else if (c < 0x20) {
          // v0.1.12 audit: RFC 8259 forbids unescaped control characters (U+0000–U+001F) inside
          // a JSON string; a raw NUL/TAB/newline is a malformed document, never part of a value.
          throw new IOException("control character in JSON string at " + (pos - 1));
        } else {
          sb.append(c);
        }
      }
      throw new IOException("unterminated string");
    }

    /**
     * RFC 8259 JSON number: {@code [minus] int [frac] [exp]} where {@code int} is a single 0 or
     * 1-9 followed by digits, {@code frac} is '.' plus at least one digit and {@code exp} is
     * e/E, an optional sign and at least one digit.
     *
     * <p>v0.1.16 audit: the old scanner accepted every character in {@code 0-9 . e E + -} and
     * left the check to {@link Double#valueOf(String)}, which is Java float syntax rather than
     * JSON — so {@code 01}, {@code -01}, {@code 1.}, {@code -.5}, {@code 1.e2} and {@code 00}
     * were read as numbers even though RFC 8259 forbids them. Each production is now checked in
     * place and the number must stop at a delimiter; anything else is a malformed document.
     */
    private Double number() throws IOException {
      int start = pos;
      if (!eof() && s.charAt(pos) == '-') pos++;
      if (eof()) throw new IOException("bad number at " + start);
      char first = s.charAt(pos);
      if (first == '0') {
        pos++;
        if (!eof() && isAsciiDigit(s.charAt(pos))) throw new IOException("leading zero in number at " + start);
      } else if (first >= '1' && first <= '9') {
        while (!eof() && isAsciiDigit(s.charAt(pos))) pos++;
      } else {
        throw new IOException("bad number at " + start);
      }
      if (!eof() && s.charAt(pos) == '.') {
        pos++;
        if (eof() || !isAsciiDigit(s.charAt(pos))) throw new IOException("bad fraction at " + start);
        while (!eof() && isAsciiDigit(s.charAt(pos))) pos++;
      }
      if (!eof() && (s.charAt(pos) == 'e' || s.charAt(pos) == 'E')) {
        pos++;
        if (!eof() && (s.charAt(pos) == '+' || s.charAt(pos) == '-')) pos++;
        if (eof() || !isAsciiDigit(s.charAt(pos))) throw new IOException("bad exponent at " + start);
        while (!eof() && isAsciiDigit(s.charAt(pos))) pos++;
      }
      if (!eof()) {
        char next = s.charAt(pos);
        if (isAsciiDigit(next) || next == '.' || next == 'e' || next == 'E' || next == '+' || next == '-') {
          throw new IOException("bad number at " + start);
        }
      }
      try {
        double d = Double.valueOf(s.substring(start, pos));
        // v0.1.18 audit: 1e999 (and -1e999) is valid RFC 8259 grammar but overflows to
        // Infinity — Double.valueOf never throws for it, so an asset size of 1e999 used to pass
        // the parser and cast to Long.MAX_VALUE, and any other 1e999 field was accepted.
        // NaN cannot come out of the grammar, but the same guard keeps every non-finite number
        // out of the release model.
        if (Double.isNaN(d) || Double.isInfinite(d)) {
          throw new IOException("number out of range at " + start);
        }
        return d;
      } catch (NumberFormatException e) {
        throw new IOException("bad number at " + start);
      }
    }

    private static boolean isAsciiDigit(char c) {
      return c >= '0' && c <= '9';
    }

    private void expect(String word) throws IOException {
      if (!s.startsWith(word, pos)) throw new IOException("expected " + word + " at " + pos);
      pos += word.length();
    }
  }
}
