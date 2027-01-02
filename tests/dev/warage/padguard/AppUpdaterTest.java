// SPDX-License-Identifier: GPL-3.0-only
package dev.warage.padguard;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Desktop JVM tests for PadGuard v1.1.1's updater core (AppUpdater), pre-install compatibility
 * rules (InstallCheck) and the manifest permission contract: semver comparison, GitHub
 * latest-release JSON parsing (fixture), the 403 rate-limit fallback to the github.com release
 * redirect, SHA-256 parsing and verification, 6-line release-note summary, signing-key
 * mismatch/downgrade detection, and the "exactly two permissions" rule.
 */
public final class AppUpdaterTest {
  private static int checks = 0;

  public static void main(String[] args) throws Exception {
    // ---- 1. API constants ----
    check("WaraGe/PadGuard".equals(AppUpdater.REPO), "repo is WaraGe/PadGuard");
    check(
        "https://api.github.com/repos/WaraGe/PadGuard/releases/latest"
            .equals(AppUpdater.RELEASES_LATEST_API),
        "latest release API URL");
    check("PadGuard/1.0.1".equals(AppUpdater.USER_AGENT), "User-Agent is PadGuard/1.0.1");
    // v1.1.9: only a manual check / check-then-install shows the busy state (busy line +
    // disabled update buttons); the silent daily auto check must not touch the UI state.
    check(!AppUpdater.checkShowsBusy(false, false),
        "silent daily auto check (manual=false, installAfter=false) does not show the busy state");
    check(AppUpdater.checkShowsBusy(true, false), "manual [check now] shows the busy state");
    check(AppUpdater.checkShowsBusy(true, true), "check-then-install shows the busy state");
    check(AppUpdater.checkShowsBusy(false, true), "install-after shows the busy state");
    // v1.2: launch popup toggle + same-version snooze + silent automatic failure rules.
    final long dayMs = 24L * 60L * 60L * 1000L;
    final long t0 = 1_800_000_000_000L;
    check(AppUpdater.shouldCheckOnLaunch(true, false, t0 - 1000L, t0, dayMs),
        "launch popup ON checks on every launch (no 24h gate)");
    check(AppUpdater.shouldCheckOnLaunch(true, true, t0, t0, dayMs),
        "launch popup ON ignores the daily interval");
    check(!AppUpdater.shouldCheckOnLaunch(false, false, 0L, t0, dayMs),
        "launch popup OFF and daily auto OFF never checks");
    check(!AppUpdater.shouldCheckOnLaunch(false, true, t0 - 1000L, t0, dayMs)
            && AppUpdater.shouldCheckOnLaunch(false, true, t0 - dayMs, t0, dayMs)
            && AppUpdater.shouldCheckOnLaunch(false, true, 0L, t0, dayMs)
            && AppUpdater.shouldCheckOnLaunch(false, true, t0 + 1L, t0, dayMs),
        "launch popup OFF keeps the daily auto check (first run / 24h / clock rollback)");
    check(AppUpdater.shouldShowUpdateDialog(true, "1.2", "", true, false)
            && !AppUpdater.shouldShowUpdateDialog(true, "1.2", "1.2", true, false)
            && AppUpdater.shouldShowUpdateDialog(true, "1.2", "1.1.9", true, false),
        "launch popup ON: unseen version pops, same-version 'Later' snooze suppresses repeats, a newer release pops again");
    check(!AppUpdater.shouldShowUpdateDialog(true, "1.2", "", false, false)
            && !AppUpdater.shouldShowUpdateDialog(false, "1.2", "", true, false),
        "launch popup OFF or no update available -> no automatic popup");
    check(AppUpdater.shouldShowUpdateDialog(true, "1.2", "1.2", false, true)
            && AppUpdater.shouldShowUpdateDialog(true, "1.2", "", false, true),
        "manual check always reopens the dialog for an available update");
    check(!AppUpdater.shouldShowUpdateDialog(true, " ", "", true, false)
            && !AppUpdater.shouldShowUpdateDialog(true, null, "", true, false),
        "blank latest version never pops automatically");
    check(AppUpdater.silentCheckFailure(false, false)
            && !AppUpdater.silentCheckFailure(true, false)
            && !AppUpdater.silentCheckFailure(true, true)
            && !AppUpdater.silentCheckFailure(false, true),
        "only automatic checks ignore a failure silently (403/offline)");
    check(
        "https://github.com/WaraGe/PadGuard/releases/latest".equals(AppUpdater.RELEASES_LATEST_WEB),
        "web latest-release fallback URL");
    check(
        "https://github.com/WaraGe/PadGuard/releases/download/".equals(AppUpdater.RELEASES_DOWNLOAD_BASE),
        "download base URL");
    check(
        "v1.1.1".equals(AppUpdater.tagFromReleaseLocation("https://github.com/WaraGe/PadGuard/releases/tag/v1.1.1")),
        "tag from absolute release location");
    check(
        "v1.1.1".equals(AppUpdater.tagFromReleaseLocation("/WaraGe/PadGuard/releases/tag/v1.1.1?x=1#top")),
        "tag from relative location ignores query and fragment");
    check(
        "v2.0.0-beta.1".equals(
            AppUpdater.tagFromReleaseLocation("https://github.com/WaraGe/PadGuard/releases/tag/v2.0.0-beta.1/")),
        "tag allows +/dot/hyphen and trailing slash");
    check(AppUpdater.tagFromReleaseLocation("https://github.com/WaraGe/PadGuard") == null,
        "non-tag location -> null");
    check(AppUpdater.tagFromReleaseLocation("https://github.com/WaraGe/PadGuard/releases/tag/") == null,
        "empty tag -> null");
    check(AppUpdater.tagFromReleaseLocation("https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/WaraGe/PadGuard/releases/tag/v1%20bad") == null,
        "invalid characters rejected");
    check(AppUpdater.tagFromReleaseLocation(null) == null, "null location -> null");
    // v0.0.5: the 200-response HTML fallback (proxy already resolved the redirect)
    check("v0.0.5".equals(AppUpdater.tagFromHtml(
            "<a href=\"/WaraGe/PadGuard/releases/tag/v0.0.5\">PadGuard v0.0.5</a>")),
        "tagFromHtml reads a quoted href tag");
    check("v0.0.5".equals(AppUpdater.tagFromHtml(
            "<link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.0.5\">")),
        "tagFromHtml reads an absolute double-quoted href");
    check("v0.0.5".equals(AppUpdater.tagFromHtml(
            "<a href='/WaraGe/PadGuard/releases/tag/v0.0.5?x=1#top'>x</a>")),
        "tagFromHtml accepts a quoted href with query/fragment");
    check("v2.0.0-beta.1".equals(AppUpdater.tagFromHtml(
            "href=\"/WaraGe/PadGuard/releases/tag/v2.0.0-beta.1/\"")),
        "tagFromHtml keeps version characters and a trailing slash");
    check("v0.0.5".equals(AppUpdater.tagFromHtml(
            "<a href=\"/WaraGe/PadGuard/releases/tag/v1%20bad\">bad</a><a href=\"/WaraGe/PadGuard/releases/tag/v0.0.5\">good</a>")),
        "tagFromHtml skips an opaque percent-encoded path and finds the next tag");
    check(AppUpdater.tagFromHtml("<html><body>no release here</body></html>") == null,
        "tagFromHtml without a release link -> null");
    check(AppUpdater.tagFromHtml("href=\"/WaraGe/PadGuard/releases/tag/v1%20bad\"") == null,
        "tagFromHtml rejects an opaque tag path when nothing else matches");
    check(AppUpdater.tagFromHtml(null) == null, "tagFromHtml null -> null");
    check(AppUpdater.TIMEOUT_MS == 8000, "check timeout is 8 seconds");
    check(AppUpdater.MAX_NOTES_LINES == 6, "popup shows at most 6 changelog lines");
    check(AppUpdater.RELEASES_LATEST_API.startsWith("https://"), "API URL is https");

    // ---- 2. Version normalization + semver comparison ----
    check("1.0.0".equals(AppUpdater.normalizeVersion("v1.0.0")), "strip lowercase v");
    check("1.0.0".equals(AppUpdater.normalizeVersion("V1.0.0")), "strip uppercase V");
    check("1.0.0".equals(AppUpdater.normalizeVersion(" 1.0.0 ")), "trim version");
    check(("v" + AppUpdater.normalizeVersion("v1.0.0")).equals("v1.0.0"),
        "normalized version formats with v");
    check(AppUpdater.compareVersions("v1.0.0", "1.0.0") == 0, "v1.0.0 == 1.0.0");
    check(AppUpdater.compareVersions("v1.0.1", "1.0.0") > 0, "1.0.1 > 1.0.0");
    check(AppUpdater.compareVersions("1.0.0", "v1.0.1") < 0, "1.0.0 < 1.0.1");
    check(AppUpdater.compareVersions("v0.2.10", "v0.2.9") > 0, "numeric compare: 0.2.10 > 0.2.9");
    check(AppUpdater.compareVersions("v1.0.0", "v0.9.9") > 0, "1.0.0 > 0.9.9");
    check(AppUpdater.compareVersions("v2.0", "v1.9.9") > 0, "2.0 > 1.9.9");
    check(AppUpdater.compareVersions("v1.0.0", "v1.0") == 0, "missing part counts as 0");
    check(AppUpdater.compareVersions("v1.1", "v1.0") > 0, "1.1 > 1.0");
    check(AppUpdater.compareVersions("v1.1", "v1.0.0") > 0, "1.1 > 1.0.0");
    check(AppUpdater.compareVersions("v1.1", "1.1") == 0, "v1.1 == 1.1");
    check(!AppUpdater.isNewer("1.1", "v1.1"), "v1.1 is not newer than installed 1.1");
    check(!AppUpdater.isNewer("1.1", "v1.0"), "installed 1.1 does not offer older v1.0");
    check(AppUpdater.isNewer("1.1", "v1.2"), "v1.2 is newer than installed 1.1");
    check(AppUpdater.compareVersions("v1.0.0-beta.1", "v1.0.0") < 0, "prerelease < release");
    check(AppUpdater.compareVersions("v1.0.0", "v1.0.0-beta.1") > 0, "release > prerelease");
    check(AppUpdater.compareVersions("v1.0.0-beta.2", "v1.0.0-beta.1") > 0, "beta.2 > beta.1");
    // v0.0.6 audit: SemVer pre-release ordering — numeric identifiers compare as numbers.
    check(AppUpdater.compareVersions("1.0.0-beta.2", "1.0.0-beta.10") < 0,
        "beta.2 < beta.10 (numeric pre-release identifiers, old string compare got this wrong)");
    check(AppUpdater.compareVersions("1.0.0-beta.10", "1.0.0-beta.2") > 0, "beta.10 > beta.2");
    check(AppUpdater.compareVersions("1.0.0-rc.9", "1.0.0-rc.10") < 0, "rc.9 < rc.10");
    check(AppUpdater.compareVersions("1.0.0-alpha", "1.0.0-alpha.1") < 0,
        "shorter pre-release list sorts before a longer one with the same prefix");
    check(AppUpdater.compareVersions("1.0.0-alpha.1", "1.0.0-alpha") > 0, "alpha.1 > alpha");
    check(AppUpdater.compareVersions("1.0.0-1", "1.0.0-alpha") < 0,
        "numeric pre-release identifier sorts before an alphanumeric one");
    check(AppUpdater.compareVersions("1.0.0-001", "1.0.0-1") == 0,
        "numeric pre-release identifiers ignore leading zeros");
    check(AppUpdater.compareVersions("1.0.0-beta.2", "1.0.0-beta.2") == 0, "equal pre-release");
    check(AppUpdater.compareVersions("1.0.0+build.1", "1.0.0+build.2") == 0,
        "build metadata is ignored for ordering");
    check(AppUpdater.compareVersions("1.0.0-beta.2+20130313", "1.0.0-beta.2+exp.sha.5114f85") == 0,
        "build metadata after a pre-release is ignored");
    check(AppUpdater.compareVersions("v0.0.6", "v0.0.5") > 0, "0.0.6 > 0.0.5");
    check(AppUpdater.compareVersions(null, "1.0.0") < 0, "null version is oldest");
    check(AppUpdater.compareVersions("1.0.0", null) > 0, "anything > null version");
    check(AppUpdater.isNewer("v1.0.0", "v1.0.1"), "isNewer(1.0.0, v1.0.1)");
    check(!AppUpdater.isNewer("v1.0.0", "v1.0.0"), "not newer when equal");
    check(!AppUpdater.isNewer("1.0.0", "v1.0.0"), "not newer with/without v");
    check(!AppUpdater.isNewer("v1.0.0", "v0.9.9"), "not newer when older");

    // ---- 3. SHA-256 parsing + verification ----
    String abcSha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    check(abcSha.equals(AppUpdater.sha256Hex("abc".getBytes(StandardCharsets.UTF_8))),
        "sha256Hex(abc) known vector");
    check(
        abcSha.equals(AppUpdater.parseSha256File(abcSha + "  PadGuard-1.0.0.apk\n")),
        "parseSha256File: hash + two spaces + filename");
    check(
        abcSha.equals(AppUpdater.parseSha256File(abcSha.toUpperCase() + "\n")),
        "parseSha256File lower-cases hex");
    check(AppUpdater.parseSha256File("sha256:" + abcSha) != null, "digest prefix ignored");
    check(AppUpdater.parseSha256File("not a hash") == null, "garbage -> null");
    check(AppUpdater.parseSha256File(abcSha.substring(0, 63)) == null, "63 hex chars -> null");
    check(AppUpdater.parseSha256File(null) == null, "null -> null");
    check(AppUpdater.parseSha256File("") == null, "empty -> null");
    // v0.0.6 audit: a longer hex run is not truncated to its first 64 characters.
    check(AppUpdater.parseSha256File(abcSha + "a") == null, "65 hex chars -> null (no 64-char prefix truncation)");
    check(AppUpdater.parseSha256File(abcSha + abcSha) == null, "128 hex chars (SHA-512 length) -> null");
    check(abcSha.equals(AppUpdater.parseSha256File("sha256:" + abcSha + "\n")),
        "sha256: prefix + 64 hex still parses");
    check(abcSha.equals(AppUpdater.parseSha256File("  " + abcSha + "  PadGuard-0.0.6.apk\n")),
        "64 hex + filename parses");
    // v0.0.8 audit: strict sha256sum format — the digest must be the first token of the first line.
    check(AppUpdater.parseSha256File("garbage " + abcSha) == null,
        "a hash that is not the first token is rejected (label before hash)");
    check(AppUpdater.parseSha256File("zz" + abcSha + "  PadGuard-0.0.8.apk") == null,
        "a hash glued to a prefix is rejected");
    check(AppUpdater.parseSha256File("PadGuard-0.0.8.apk " + abcSha) == null,
        "filename before hash is not sha256sum format");
    check(AppUpdater.parseSha256File(abcSha + "PadGuard-0.0.8.apk") == null,
        "hash followed by a filename without a blank separator is rejected");
    check(abcSha.equals(AppUpdater.parseSha256File(abcSha + " *PadGuard-0.0.8.apk\r\n")),
        "sha256sum -b binary marker (*filename) is accepted with CRLF");
    check(abcSha.equals(AppUpdater.parseSha256File(abcSha + "\tPadGuard-0.0.8.apk")),
        "tab separator is accepted");
    check(AppUpdater.parseSha256File("not a hash\n" + abcSha + "  PadGuard-0.0.8.apk") == null,
        "only the first line counts: a later line with a valid hash is not used");
    check(abcSha.equals(AppUpdater.parseSha256File(abcSha + "\n" + abcSha)),
        "first line of a multi-line sha256sum file is used");
    check(AppUpdater.parseSha256File("<html>" + abcSha + "</html>") == null,
        "a hash inside an HTML error page is rejected");
    String shortHash = abcSha.substring(0, 63);
    check(AppUpdater.parseSha256File(shortHash + "  PadGuard-0.0.8.apk") == null,
        "a 63-hex first token makes the whole line invalid");
    check(AppUpdater.parseSha256File(shortHash + "  " + repeat('a', 64) + ".apk") == null,
        "a 64-hex filename does not become the digest when the digest is short (old scanner bug)");
    check(AppUpdater.parseSha256File(abcSha + "  \u0000PadGuard.apk") == null,
        "control character in the filename is rejected");
    check(AppUpdater.parseSha256File("\uFEFF" + abcSha + "  PadGuard-0.0.8.apk\n") != null,
        "UTF-8 BOM before the hash is ignored");
    check(AppUpdater.parseSha256File("sha256:" + abcSha + "  PadGuard-0.0.8.apk") == null,
        "digest prefix is only accepted alone, not as a sha256sum line");
    check(AppUpdater.parseSha256File("sha256:" + abcSha.toUpperCase()) != null,
        "whole-input sha256:<hex> digest stays accepted (API digest form)");

    File tmp = File.createTempFile("padguard-updater-test", ".apk");
    try {
      try (FileOutputStream out = new FileOutputStream(tmp)) {
        out.write("abc".getBytes(StandardCharsets.UTF_8));
      }
      check(AppUpdater.verifySha256(tmp, abcSha), "verifySha256 accepts matching file");
      check(
          AppUpdater.verifySha256(tmp, abcSha.toUpperCase() + "  PadGuard-1.0.0.apk"),
          "verifySha256 accepts uppercase hash + filename");
      check(
          !AppUpdater.verifySha256(
              tmp, "0000000000000000000000000000000000000000000000000000000000000000"),
          "verifySha256 rejects mismatching hash");
      check(!AppUpdater.verifySha256(tmp, "short"), "verifySha256 rejects malformed hash");
      check(!AppUpdater.verifySha256(tmp, null), "verifySha256 rejects null hash");
      check(
          !AppUpdater.verifySha256(new File(tmp.getAbsolutePath() + ".missing"), abcSha),
          "verifySha256 rejects missing file");
    } finally {
      //noinspection ResultOfMethodCallIgnored
      tmp.delete();
    }

    // ---- 4. Changelog summary ----
    String body =
        "# Title\n\n## Fixes\n- One fix\n\n```\ncode fence\n```\n\n"
            + "- Two fix " + repeat('x', 200) + "\n- Three\n- Four\n- Five\n- Six\n- Seven\n";
    String notes = AppUpdater.summarizeNotes(body, 6);
    String[] lines = notes.split("\n");
    check(lines.length == 6, "summary limited to 6 lines (got " + lines.length + ")");
    check(!notes.contains("#"), "heading markers stripped");
    check(!notes.contains("```"), "code fences skipped");
    check(!notes.contains("code fence"), "code block content skipped");
    check(lines[0].equals("Title") && lines[1].equals("Fixes"), "headings kept without # markers");
    check(lines[2].contains("One fix"), "first changelog bullet kept");
    check(lines[3].endsWith("…"), "very long line shortened with ellipsis");
    check(!notes.contains("Seven"), "7th line is cut off");
    check(AppUpdater.summarizeNotes(null, 6).isEmpty(), "null body -> empty summary");
    check(AppUpdater.summarizeNotes("x", 0).isEmpty(), "maxLines 0 -> empty summary");

    // ---- 5. GitHub latest-release JSON parsing (fixture) ----
    String json =
        new String(
            Files.readAllBytes(
                new File("tests/fixtures/github/padguard-v1.0.0-latest.json").toPath()),
            StandardCharsets.UTF_8);
    AppUpdater.Release rel = AppUpdater.parseLatestRelease(json);
    check("v1.0.1".equals(rel.tagName), "fixture tag v1.0.1");
    check("1.0.1".equals(rel.version), "fixture version 1.0.1");
    check("v1.0.1".equals(rel.displayTag()), "displayTag prefixes v");
    check("PadGuard v1.0.1 — Liquid Glass patch".equals(rel.name), "unicode in name parsed");
    check("https://github.com/WaraGe/PadGuard/releases/tag/v1.0.1".equals(rel.htmlUrl), "html_url");
    check(!rel.prerelease && !rel.draft, "stable release flags");
    check("PadGuard-1.0.1.apk".equals(rel.apkName), "apk asset picked");
    check(
        "https://github.com/WaraGe/PadGuard/releases/download/v1.0.1/PadGuard-1.0.1.apk"
            .equals(rel.apkUrl),
        "apk download URL");
    check(rel.apkSize == 479000L, "apk size parsed from numeric field");
    check("PadGuard-1.0.1.apk.sha256".equals(rel.shaName), "sha256 asset picked");
    check(rel.shaUrl != null && rel.shaUrl.endsWith("PadGuard-1.0.1.apk.sha256"), "sha256 URL");
    check(
        "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa".equals(rel.digestSha256),
        "API asset digest sha256:<hex> parsed");
    String rn = rel.notes();
    check(rn.split("\n").length <= 6 && rn.contains("Fix a small update dialog"), "release notes");
    check(!rn.contains("not part of the summary"), "fenced code skipped in release notes");

    // Escapes, compact whitespace and asset selection when the version match is missing.
    String compact =
        "{\"tag_name\":\"v2.0.0\",\"name\":\"N\",\"body\":\"line1\\nline2\\u0021\","
            + "\"draft\":false,\"prerelease\":true,\"assets\":["
            + "{\"name\":\"PadGuard-9.9.9.apk.sha256\",\"size\":84,\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/y.sha256\"},"
            + "{\"name\":\"PadGuard-9.9.9.apk\",\"size\":100,\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/y.apk\",\"digest\":\"sha256:" + abcSha + "\"}"
            + "]}";
    AppUpdater.Release c = AppUpdater.parseLatestRelease(compact);
    check("2.0.0".equals(c.version), "compact JSON version");
    check("line1\nline2!".equals(c.body), "escaped newline and \\u unicode parsed");
    check(c.prerelease, "prerelease flag parsed");
    // v0.3.0 asset binding: a v2.0.0 release carrying only PadGuard-9.9.9.apk assets is not an
    // update asset for this version — no fallback to any PadGuard-*.apk, and no orphan digest.
    check(c.apkName == null && c.apkUrl == null && c.digestSha256 == null,
        "v0.3.0: only PadGuard-<version>.apk is bound; another version's asset is not taken");
    // v0.0.6: only a SHA-256 digest is kept; another algorithm is not cut down to 64 hex chars.
    String sha512Json = "{\"tag_name\":\"v2.1.0\",\"assets\":[{\"name\":\"PadGuard-2.1.0.apk\","
        + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"digest\":\"sha512:" + abcSha + abcSha + "\"},"
        + "{\"name\":\"PadGuard-2.1.0.apk.sha256\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.sha256\"}]}";
    AppUpdater.Release s512 = AppUpdater.parseLatestRelease(sha512Json);
    check(s512.digestSha256 == null, "sha512 digest is ignored instead of being cut to 64 hex chars");
    check(s512.shaUrl != null && "PadGuard-2.1.0.apk.sha256".equals(s512.shaName),
        "the .sha256 asset stays available when the API digest uses another algorithm");
    String bareDigestJson = "{\"tag_name\":\"v2.1.1\",\"assets\":[{\"name\":\"PadGuard-2.1.1.apk\","
        + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/b.apk\",\"digest\":\"" + abcSha + "\"}]}";
    check(abcSha.equals(AppUpdater.parseLatestRelease(bareDigestJson).digestSha256),
        "a bare 64-hex digest (no algorithm prefix) is still accepted as SHA-256");
    // v0.3.0: a digest on a non-matching asset name is never adopted
    String wrongNameDigest = "{\"tag_name\":\"v2.1.3\",\"assets\":[{\"name\":\"PadGuard-2.1.2.apk\","
        + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v2.1.2/PadGuard-2.1.2.apk\",\"digest\":\"sha256:" + abcSha + "\"}]}";
    check(AppUpdater.parseLatestRelease(wrongNameDigest).apkName == null,
        "v0.3.0: another version's asset (with digest) is not picked for v2.1.3");
    String badDigestJson = "{\"tag_name\":\"v2.1.2\",\"assets\":[{\"name\":\"PadGuard-2.1.2.apk\","
        + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/c.apk\",\"digest\":\"sha256:" + abcSha + "ff\"}]}";
    check(AppUpdater.parseLatestRelease(badDigestJson).digestSha256 == null,
        "a malformed sha256 digest (66 hex chars) is rejected");
    check(c.shaName == null && c.shaUrl == null,
        "v0.3.0: no checksum asset is attached without the matching PadGuard-<version>.apk");

    String noAssets = "{\"tag_name\":\"v3.0.0\",\"assets\":[]}";
    AppUpdater.Release na = AppUpdater.parseLatestRelease(noAssets);
    check(na.apkName == null && na.apkUrl == null, "release without APK asset tolerated");
    check(na.notes().isEmpty(), "missing body -> empty notes");

    boolean threw = false;
    try {
      AppUpdater.parseLatestRelease("not json");
    } catch (IOException expected) {
      threw = true;
    }
    check(threw, "malformed JSON throws IOException");
    threw = false;
    try {
      AppUpdater.parseLatestRelease("{\"assets\":[]}");
    } catch (IOException expected) {
      threw = true;
    }
    check(threw, "missing tag_name throws IOException");
    threw = false;
    try {
      AppUpdater.parseLatestRelease("[1,2,3]");
    } catch (IOException expected) {
      threw = true;
    }
    check(threw, "non-object JSON throws IOException");

    // Result factories
    AppUpdater.Result ok = AppUpdater.Result.available(rel);
    check(ok.ok && ok.updateAvailable && ok.release == rel && ok.error == null, "Result.available");
    AppUpdater.Result latest = AppUpdater.Result.upToDate(rel);
    check(latest.ok && !latest.updateAvailable && latest.release == rel, "Result.upToDate");
    AppUpdater.Result fail = AppUpdater.Result.failure("HTTP 403");
    check(!fail.ok && !fail.updateAvailable && "HTTP 403".equals(fail.error), "Result.failure");
    check("".equals(AppUpdater.Result.failure(null).error), "failure(null) sanitized");

    // ---- 6. Static source checks: timeouts, User-Agent, no cleartext ----
    String updaterSrc = read("src/dev/warage/padguard/AppUpdater.java");
    for (String needle : new String[] {
      "https://api.github.com/repos/", "PadGuard/1.0.1", "setConnectTimeout(connectTimeoutMs)",
      "setReadTimeout(readTimeoutMs)", "MessageDigest.getInstance(\"SHA-256\")",
      "setRequestProperty(\"User-Agent\", USER_AGENT)", "MAX_NOTES_LINES = 6", "TIMEOUT_MS = 8000",
      "MAX_JSON_DEPTH = 64", "private void enter() throws IOException", "JSON nesting too deep"
    }) {
      check(updaterSrc.contains(needle), "AppUpdater source has: " + needle);
    }
    check(!updaterSrc.contains("http://"), "AppUpdater has no cleartext http:// URL");
    for (String needle : new String[] {
      "RELEASES_LATEST_WEB",
      "fetchLatestTag(",
      "fallbackRelease(",
      "tagFromReleaseLocation(",
      "checkLatestFromUrls(",
      "setInstanceFollowRedirects(false)",
      "getHeaderField(\"Location\")"
    }) {
      check(updaterSrc.contains(needle), "AppUpdater fallback source has: " + needle);
    }

    // ---- 6a. Fallback release built from just a tag (asset naming rule) ----
    AppUpdater.Release fb = AppUpdater.fallbackRelease("v1.2.0");
    check("v1.2.0".equals(fb.tagName) && "1.2.0".equals(fb.version), "fallback tag/version");
    check("PadGuard-1.2.0.apk".equals(fb.apkName), "fallback apk asset name");
    check(
        "https://github.com/WaraGe/PadGuard/releases/download/v1.2.0/PadGuard-1.2.0.apk".equals(fb.apkUrl),
        "fallback apk download URL");
    check("PadGuard-1.2.0.apk.sha256".equals(fb.shaName) && fb.shaUrl != null, "fallback sha asset");
    check(
        "https://github.com/WaraGe/PadGuard/releases/tag/v1.2.0".equals(fb.htmlUrl),
        "fallback html_url");
    check(fb.digestSha256 == null && fb.notes().isEmpty(), "fallback has no digest/notes");
    boolean fbThrew = false;
    try {
      AppUpdater.fallbackRelease("  ");
    } catch (IOException expected) {
      fbThrew = true;
    }
    check(fbThrew, "fallbackRelease rejects blank tag");
    check(AppUpdater.isVersionLike("1.2.0") && AppUpdater.isVersionLike("0.0.5-beta.1")
            && AppUpdater.isVersionLike("1.2+3"), "isVersionLike accepts numeric versions");
    check(!AppUpdater.isVersionLike(null) && !AppUpdater.isVersionLike("")
            && !AppUpdater.isVersionLike("release-1.0") && !AppUpdater.isVersionLike("v1.2")
            && !AppUpdater.isVersionLike("1.2/../../x"), "isVersionLike rejects non-version tags");
    boolean badTag = false;
    try {
      AppUpdater.fallbackRelease("release-1.0");
    } catch (IOException expected) {
      badTag = true;
    }
    check(badTag, "fallbackRelease rejects a tag that is not a version");
    check("1.2.0-beta.1".equals(AppUpdater.fallbackRelease("v1.2.0-beta.1").version),
        "fallbackRelease keeps a pre-release version");

    // ---- 6c. API failure (403 rate limit) -> github.com redirect fallback (local HTTP server) ----
    try (ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      final String base = "http://127.0.0.1:" + port;
      Thread server = new Thread(() -> {
        for (int i = 0; i < 40; i++) {
          try (Socket sock = ss.accept()) {
            InputStream in = sock.getInputStream();
            byte[] buf = new byte[1024];
            int n;
            StringBuilder req = new StringBuilder();
            while ((n = in.read(buf)) != -1) {
              req.append(new String(buf, 0, n, StandardCharsets.ISO_8859_1));
              if (req.indexOf("\r\n\r\n") >= 0) break;
            }
            OutputStream out = sock.getOutputStream();
            String r = req.toString();
            if (r.startsWith("GET /api403 ")) {
              out.write("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                  .getBytes(StandardCharsets.ISO_8859_1));
            } else if (r.startsWith("GET /page200 ")) {
              String html = "<!doctype html><html><head><link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v1.3.0\"></head><body><a href=\"/WaraGe/PadGuard/releases/tag/v1.3.0\">latest</a></body></html>";
              byte[] hb = html.getBytes(StandardCharsets.UTF_8);
              out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: "
                  + hb.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
              out.write(hb);
            } else if (r.startsWith("GET /big200 ")) {
              // v0.0.6: a real GitHub release page can exceed 512 KB while the canonical tag link
              // sits in <head>. The old whole-body 512 KB cap failed on this; the incremental
              // scan must find the tag near the top without reading the whole page.
              StringBuilder big = new StringBuilder();
              big.append("<!doctype html><html><head><link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v1.4.0\"></head><body>");
              String filler = repeat('x', 1000);
              for (int k = 0; k < 700; k++) big.append("<p>").append(filler).append("</p>\n");
              big.append("</body></html>");
              byte[] hb = big.toString().getBytes(StandardCharsets.UTF_8);
              out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: "
                  + hb.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
              out.write(hb);
            } else if (r.startsWith("GET /apipre ")) {
              // v0.0.8: an API document flagged prerelease:true must never be offered.
              String preJson = "{\"tag_name\":\"v9.0.0\",\"name\":\"Pre\",\"draft\":false,\"prerelease\":true,"
                  + "\"assets\":[{\"name\":\"PadGuard-9.0.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/pre.apk\"}]}";
              byte[] jb = preJson.getBytes(StandardCharsets.UTF_8);
              out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                  + jb.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
              out.write(jb);
            } else if (r.startsWith("GET /apidraft ")) {
              String draftJson = "{\"tag_name\":\"v9.1.0\",\"name\":\"Draft\",\"draft\":true,\"prerelease\":false,"
                  + "\"assets\":[{\"name\":\"PadGuard-9.1.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/draft.apk\"}]}";
              byte[] jb = draftJson.getBytes(StandardCharsets.UTF_8);
              out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                  + jb.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
              out.write(jb);
            } else if (r.startsWith("GET /apideep ")) {
              // v0.0.9: a hostile/corrupt API body nested 20k deep used to end in StackOverflowError.
              StringBuilder dj = new StringBuilder("{\"tag_name\":\"v9.2.0\",\"assets\":");
              for (int k = 0; k < 20000; k++) dj.append('[');
              for (int k = 0; k < 20000; k++) dj.append(']');
              dj.append('}');
              byte[] jb = dj.toString().getBytes(StandardCharsets.UTF_8);
              out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                  + jb.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
              out.write(jb);
            } else if (r.startsWith("GET /pagecanon ")) {
              // v0.0.8: an earlier link points at an old release; the canonical link wins.
              String html = "<!doctype html><html><body><nav><a href=\"/WaraGe/PadGuard/releases/tag/v0.0.1\">old</a></nav>"
                  + "<a href=\"/WaraGe/PadGuard/releases/tag/v0.0.2\">older</a>"
                  + "<link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v1.5.0\">"
                  + "<a href=\"/WaraGe/PadGuard/releases/tag/v0.0.3\">oldest</a></body></html>";
              byte[] hb = html.getBytes(StandardCharsets.UTF_8);
              out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: "
                  + hb.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
              out.write(hb);
            } else if (r.startsWith("GET /redirect ")) {
              out.write(("HTTP/1.1 302 Found\r\nLocation: https://github.com/WaraGe/PadGuard/releases/tag/v1.2.0\r\n"
                  + "Content-Length: 0\r\nConnection: close\r\n\r\n")
                  .getBytes(StandardCharsets.ISO_8859_1));
            } else if (r.startsWith("GET /noredirect ")) {
              out.write("HTTP/1.1 500 Oops\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                  .getBytes(StandardCharsets.ISO_8859_1));
            } else {
              out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                  .getBytes(StandardCharsets.ISO_8859_1));
            }
            out.flush();
          } catch (IOException ignored) {
          }
        }
      });
      server.setDaemon(true);
      server.start();
      AppUpdater.Result res =
          AppUpdater.checkLatestFromUrls("v1.1.1", base + "/api403", base + "/redirect");
      check(res.ok && res.updateAvailable, "403 on the API falls back to the latest-tag redirect");
      check("v1.2.0".equals(res.release.tagName), "fallback reports the redirected tag");
      check("PadGuard-1.2.0.apk".equals(res.release.apkName), "fallback builds the asset name");
      AppUpdater.Result same =
          AppUpdater.checkLatestFromUrls("1.2.0", base + "/api403", base + "/redirect");
      check(same.ok && !same.updateAvailable, "fallback also decides up-to-date");
      AppUpdater.Result bothFail =
          AppUpdater.checkLatestFromUrls("v1.1.1", base + "/api403", base + "/noredirect");
      check(!bothFail.ok && bothFail.error.contains("403") && bothFail.error.contains("500"),
          "failure reports both the API and the fallback error");
      // v0.0.5: the web fallback answered 200 HTML (proxy already resolved the redirect) — the
      // quoted href / canonical link tag must be read instead of failing on the quote character.
      AppUpdater.Result page = AppUpdater.checkLatestFromUrls("v1.1.1", base + "/api403", base + "/page200");
      check(page.ok && page.updateAvailable && "v1.3.0".equals(page.release.tagName),
          "403 + 200 HTML fallback page reads the quoted release tag");
      AppUpdater.Result pageSame = AppUpdater.checkLatestFromUrls("1.3.0", base + "/api403", base + "/page200");
      check(pageSame.ok && !pageSame.updateAvailable && "1.3.0".equals(pageSame.release.version),
          "200 HTML fallback also decides up-to-date");
      // v0.0.6 audit: a 700 KB 200 HTML page (> the old 512 KB whole-body cap) still yields the tag.
      AppUpdater.Result bigPage = AppUpdater.checkLatestFromUrls("v1.1.1", base + "/api403", base + "/big200");
      check(bigPage.ok && bigPage.updateAvailable && "v1.4.0".equals(bigPage.release.tagName),
          "403 + large (>512 KB) 200 HTML page finds the tag in <head> (v0.0.6 fix)");
      // v0.0.8 audit: draft / prerelease API documents are rejected and the web latest is used.
      AppUpdater.Result pre = AppUpdater.checkLatestFromUrls("v1.1.1", base + "/apipre", base + "/redirect");
      check(pre.ok && pre.updateAvailable && "v1.2.0".equals(pre.release.tagName),
          "prerelease:true API answer is rejected and falls back to the web latest release");
      AppUpdater.Result draft = AppUpdater.checkLatestFromUrls("v1.1.1", base + "/apidraft", base + "/redirect");
      check(draft.ok && draft.updateAvailable && "v1.2.0".equals(draft.release.tagName),
          "draft:true API answer is rejected and falls back to the web latest release");
      AppUpdater.Result preOnly = AppUpdater.checkLatestFromUrls("v1.1.1", base + "/apipre", base + "/noredirect");
      check(!preOnly.ok && preOnly.error.contains("prerelease") && preOnly.error.contains("500"),
          "the prerelease rejection reason is reported when the fallback also fails");
      AppUpdater.Result draftOnly = AppUpdater.checkLatestFromUrls("v1.1.1", base + "/apidraft", base + "/noredirect");
      check(!draftOnly.ok && draftOnly.error.contains("draft"),
          "the draft rejection reason is reported when the fallback also fails");
      AppUpdater.Result canonPage = AppUpdater.checkLatestFromUrls("v1.1.1", base + "/api403", base + "/pagecanon");
      check(canonPage.ok && canonPage.updateAvailable && "v1.5.0".equals(canonPage.release.tagName),
          "200 HTML fallback prefers the canonical release link over earlier release links (v0.0.8)");
      // v0.0.9 audit: a deeply nested API answer is refused cleanly and the web latest is used.
      AppUpdater.Result deepApi = AppUpdater.checkLatestFromUrls("v1.1.1", base + "/apideep", base + "/redirect");
      check(deepApi.ok && deepApi.updateAvailable && "v1.2.0".equals(deepApi.release.tagName),
          "a 20k-deep API JSON is rejected with IOException and falls back to the web latest release (v0.0.9)");
      AppUpdater.Result deepApiOnly = AppUpdater.checkLatestFromUrls("v1.1.1", base + "/apideep", base + "/noredirect");
      check(!deepApiOnly.ok && deepApiOnly.error.contains("nesting too deep") && deepApiOnly.error.contains("500"),
          "the JSON nesting rejection reason is reported when the fallback also fails (v0.0.9)");
    }
    // v0.0.9 audit: the release JSON parser has a 64-level nesting limit (was a StackOverflowError
    // when a corrupt or hostile response nested arrays/objects ~20k deep).
    check(AppUpdater.MAX_JSON_DEPTH == 64, "AppUpdater.MAX_JSON_DEPTH is 64");
    StringBuilder okDeep = new StringBuilder("{\"tag_name\":\"v4.0.0\",\"x\":");
    for (int k = 0; k < 63; k++) okDeep.append('[');
    okDeep.append('1');
    for (int k = 0; k < 63; k++) okDeep.append(']');
    okDeep.append('}');
    check("4.0.0".equals(AppUpdater.parseLatestRelease(okDeep.toString()).version),
        "63 nested arrays in a field (64 levels with the root object) still parse");
    String[] tooDeepDocs = new String[2];
    StringBuilder tdArr = new StringBuilder("{\"tag_name\":\"v4.0.0\",\"assets\":");
    for (int k = 0; k < 64; k++) tdArr.append('[');
    for (int k = 0; k < 64; k++) tdArr.append(']');
    tdArr.append('}');
    tooDeepDocs[0] = tdArr.toString();
    StringBuilder tdObj = new StringBuilder("{\"tag_name\":\"v4.0.0\",\"x\":");
    for (int k = 0; k < 64; k++) tdObj.append("{\"a\":");
    tdObj.append("1");
    for (int k = 0; k < 64; k++) tdObj.append('}');
    tdObj.append('}');
    tooDeepDocs[1] = tdObj.toString();
    for (int iDoc = 0; iDoc < tooDeepDocs.length; iDoc++) {
      boolean deepThrew = false;
      try {
        AppUpdater.parseLatestRelease(tooDeepDocs[iDoc]);
      } catch (IOException e) {
        deepThrew = e.getMessage() != null && e.getMessage().contains("nesting too deep");
      }
      check(deepThrew, "64 nested containers in a field (65 levels with the root) throws IOException nesting too deep (#" + iDoc + ")");
    }
    StringBuilder hugeArr = new StringBuilder("{\"tag_name\":\"v4.0.0\",\"assets\":");
    for (int k = 0; k < 20000; k++) hugeArr.append('[');
    for (int k = 0; k < 20000; k++) hugeArr.append(']');
    hugeArr.append('}');
    boolean soeFreeArr = false;
    try {
      AppUpdater.parseLatestRelease(hugeArr.toString());
    } catch (IOException e) {
      soeFreeArr = e.getMessage() != null && e.getMessage().contains("nesting too deep");
    } catch (Throwable t) {
      soeFreeArr = false;
    }
    check(soeFreeArr, "20000 nested arrays throw IOException, not StackOverflowError (v0.0.9)");
    StringBuilder hugeObjDoc = new StringBuilder("{\"tag_name\":\"v4.0.0\",\"x\":");
    for (int k = 0; k < 20000; k++) hugeObjDoc.append("{\"a\":");
    hugeObjDoc.append("1");
    for (int k = 0; k < 20000; k++) hugeObjDoc.append('}');
    hugeObjDoc.append('}');
    boolean soeFreeObj = false;
    try {
      AppUpdater.parseLatestRelease(hugeObjDoc.toString());
    } catch (IOException e) {
      soeFreeObj = e.getMessage() != null && e.getMessage().contains("nesting too deep");
    } catch (Throwable t) {
      soeFreeObj = false;
    }
    check(soeFreeObj, "20000 nested objects throw IOException, not StackOverflowError (v0.0.9)");
    // A normal real-shaped answer is far below the limit and unaffected (fixture parsed above).
    check(rel.apkName != null && AppUpdater.MAX_JSON_DEPTH > 16, "the limit leaves normal release JSON untouched");

    // v0.0.6: readHtmlTag stops at the first tag; a tagless body over the cap is still bounded.
    {
      StringBuilder htmlBody = new StringBuilder();
      htmlBody.append("<html><head><link href=\"/WaraGe/PadGuard/releases/tag/v2.0.0\"></head><body>");
      for (int k = 0; k < 400; k++) htmlBody.append(repeat('y', 1000));
      String tag = AppUpdater.readHtmlTag(
          new ByteArrayInputStream(htmlBody.toString().getBytes(StandardCharsets.UTF_8)), 1024 * 1024);
      check("v2.0.0".equals(tag), "readHtmlTag returns the first tag in a large body");
      boolean tooLarge = false;
      try {
        byte[] noTag = repeat('z', 4096).getBytes(StandardCharsets.UTF_8);
        AppUpdater.readHtmlTag(new ByteArrayInputStream(noTag), 1024);
      } catch (IOException e) {
        tooLarge = e.getMessage() != null && e.getMessage().contains("too large");
      }
      check(tooLarge, "readHtmlTag throws when a tagless body exceeds the cap");
      check(AppUpdater.readHtmlTag(
              new ByteArrayInputStream("<html>no tag</html>".getBytes(StandardCharsets.UTF_8)), 1024) == null,
          "readHtmlTag returns null when the body has no tag");
      check(AppUpdater.MAX_HTML_BYTES >= 1024 * 1024, "MAX_HTML_BYTES is at least 1 MB");
    }
    // v0.0.7 audit: a read boundary inside a tag must never yield a truncated tag. The byte-level
    // scanner waits for the delimiter — try every chunk size of a realistic page (cut=1 is a
    // one-byte-per-read stream).
    {
      String page =
          "<html><head><link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.0.7\">"
              + "<body>" + repeat('a', 200) + "</body></html>";
      final byte[] pageBytes = page.getBytes(StandardCharsets.UTF_8);
      int badCuts = 0;
      for (int cut = 1; cut < pageBytes.length; cut++) {
        final int chunk = cut;
        InputStream chunked =
            new InputStream() {
              int pos = 0;

              @Override
              public int read() {
                return pos < pageBytes.length ? pageBytes[pos++] & 0xff : -1;
              }

              @Override
              public int read(byte[] b, int off, int len) {
                if (pos >= pageBytes.length) return -1;
                int n = Math.min(Math.min(chunk, len), pageBytes.length - pos);
                System.arraycopy(pageBytes, pos, b, off, n);
                pos += n;
                return n;
              }
            };
        String got = AppUpdater.readHtmlTag(chunked, 65536);
        if (!"v0.0.7".equals(got)) badCuts++;
      }
      check(badCuts == 0, "readHtmlTag returns the full tag for every chunk boundary (bad=" + badCuts + ")");
      // A marker split across chunks is also reassembled.
      byte[] dripBytes = "xx/WaraGe/PadGuard/releases/tag/v0.0.7>".getBytes(StandardCharsets.UTF_8);
      InputStream drip =
          new InputStream() {
            int pos = 0;

            @Override
            public int read() {
              return pos < dripBytes.length ? dripBytes[pos++] & 0xff : -1;
            }

            @Override
            public int read(byte[] b, int off, int len) {
              if (pos >= dripBytes.length) return -1;
              b[off] = dripBytes[pos++];
              return 1;
            }
          };
      check("v0.0.7".equals(AppUpdater.readHtmlTag(drip, 4096)),
          "a marker and tag split into one-byte reads are reassembled");
      // Delimiters and end-of-stream follow the String parser's rules.
      check("v0.0.7".equals(AppUpdater.readHtmlTag(
              new ByteArrayInputStream("/WaraGe/PadGuard/releases/tag/v0.0.7>".getBytes(StandardCharsets.UTF_8)), 4096)),
          "unquoted href ends at '>'");
      check("v0.0.7".equals(AppUpdater.readHtmlTag(
              new ByteArrayInputStream("x /WaraGe/PadGuard/releases/tag/v0.0.7".getBytes(StandardCharsets.UTF_8)), 4096)),
          "a tag that ends exactly at end of stream is accepted at EOF");
      check("v0.0.7".equals(AppUpdater.readHtmlTag(
              new ByteArrayInputStream("/WaraGe/PadGuard/releases/tag/v0.0.7 ".getBytes(StandardCharsets.UTF_8)), 4096)),
          "whitespace ends a tag");
      check(AppUpdater.readHtmlTag(
              new ByteArrayInputStream("/WaraGe/PadGuard/releases/tag/v0.0.7%20bad".getBytes(StandardCharsets.UTF_8)), 4096)
          == null,
          "a non-delimiter after the run (opaque path) is not a tag");
      check("v0.0.7".equals(AppUpdater.readHtmlTag(
              new ByteArrayInputStream(
                  "/WaraGe/PadGuard/releases/tag/v1%20bad\"></a><a href=\"/WaraGe/PadGuard/releases/tag/v0.0.7\">"
                      .getBytes(StandardCharsets.UTF_8)), 4096)),
          "the scan continues past an invalid candidate to the next real tag");
      // The String helper keeps the same answers.
      check("v0.0.7".equals(AppUpdater.tagFromHtml(page)), "tagFromHtml still finds the tag");
    }

    // v0.0.8 audit: readHtmlTag prefers the page's canonical release link over an earlier
    // /WaraGe/PadGuard/releases/tag/ link (navigation / related releases), and stays chunk-safe.
    {
      String earlier =
          "<html><body><nav><a href=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.0.1\">old</a></nav>"
              + "<a href=\"/WaraGe/PadGuard/releases/tag/v0.0.2\">older</a>";
      String canonical = "<link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.0.8\">";
      String later = "<a href=\"/WaraGe/PadGuard/releases/tag/v0.0.3\">oldest</a></body></html>";
      String canonAfter = earlier + canonical + later;
      check("v0.0.8".equals(rt(canonAfter)),
          "canonical link after an earlier release link wins (v0.0.8 canonical priority)");
      check("v0.0.8".equals(rt(canonical + earlier)),
          "canonical link before earlier links is unchanged");
      check("v0.0.8".equals(rt("<link rel='canonical' href='https://github.com/WaraGe/PadGuard/releases/tag/v0.0.8'>" + earlier)),
          "single-quoted canonical attributes are recognised");
      check("v0.0.8".equals(rt("<link href=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.0.8\" rel=\"canonical\">" + earlier)),
          "href before rel in the canonical element is recognised");
      check("v0.0.8".equals(rt("<link REL=\"Canonical\" HREF=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.0.8\">" + earlier)),
          "attribute names and the rel token are case-insensitive");
      check("v0.0.8".equals(rt("<LINK rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.0.8\">" + earlier)),
          "uppercase element name and relative href are recognised");
      check("v0.0.8".equals(rt("<meta property=\"og:url\" content=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.0.8\">" + earlier)),
          "meta og:url counts as a canonical release URL");
      check("v0.0.8".equals(rt("<meta name=\"twitter:url\" content=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.0.8\">" + earlier)),
          "meta twitter:url counts as a canonical release URL");
      check("v0.0.1".equals(rt(earlier + later)),
          "without a canonical element the first release link is still the fallback");
      check("v0.0.1".equals(rt("<link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v1%20bad\">" + earlier)),
          "a canonical element with an invalid tag path falls back to the first valid link");
      check("v0.0.1".equals(rt(earlier + "<link rel=\"alternate\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v9.9.9\">")),
          "a non-canonical link rel does not take priority over the first release link");
      check("v0.0.1".equals(rt("<link rel=\"canonical\" href=\"https://example.com/other\">" + earlier)),
          "a canonical element without a release URL does not take priority");
      // Every chunk boundary of the canonical-after-earlier page, including one byte per read.
      final byte[] canonBytes = canonAfter.getBytes(StandardCharsets.UTF_8);
      int badCanonCuts = 0;
      for (int cut = 1; cut < canonBytes.length; cut += 1) {
        final int chunk = cut;
        InputStream chunked =
            new InputStream() {
              int pos = 0;

              @Override
              public int read() {
                return pos < canonBytes.length ? canonBytes[pos++] & 0xff : -1;
              }

              @Override
              public int read(byte[] b, int off, int len) {
                if (pos >= canonBytes.length) return -1;
                int n = Math.min(Math.min(chunk, len), canonBytes.length - pos);
                System.arraycopy(canonBytes, pos, b, off, n);
                pos += n;
                return n;
              }
            };
        String got = AppUpdater.readHtmlTag(chunked, 65536);
        if (!"v0.0.8".equals(got)) badCanonCuts++;
      }
      check(badCanonCuts == 0,
          "canonical priority holds for every chunk boundary, 1 byte per read included (bad=" + badCanonCuts + ")");
      // A canonical element never closed is ignored; the first-tag fallback still answers.
      check("v0.0.1".equals(rt("<link rel=\"canonical\" href=\"\" " + earlier + ">")),
          "a canonical element without a release URL does not swallow the later answer");
      // Without a cap overflow the full body is read: canonical in the middle of a large page works.
      StringBuilder bigCanon = new StringBuilder();
      bigCanon.append("<html><body>");
      for (int k = 0; k < 300; k++) bigCanon.append("<p>").append(repeat('x', 1000)).append("</p>");
      bigCanon.append("<a href=\"/WaraGe/PadGuard/releases/tag/v0.0.1\">old</a>");
      bigCanon.append("<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v1.6.0\">");
      check("v1.6.0".equals(rt(bigCanon.toString())),
          "a large page finds the canonical link even when it is not near the top");
      check(rt("<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/\">") == null,
          "an empty canonical tag is not returned");
      // A lone-surrogate byte sequence in the HTML must not break attribute decoding.
      byte[] lone = {0x3C, 'l', 'i', 'n', 'k', ' ', 'r', 'e', 'l', '=', '\"', 'c', 'a', 'n', 'o', 'n', 'i', 'c', 'a', 'l', '\"', ' ',
          'h', 'r', 'e', 'f', '=', '\"', '/', 'r', 'e', 'l', 'e', 'a', 's', 'e', 's', '/', 't', 'a', 'g', '/',
          (byte) 0xED, (byte) 0xA0, (byte) 0x80, 'v', '1', '.', '0', '\"', '>' , '>' };
      check(rtBytes(lone) == null, "invalid UTF-8 bytes in a canonical element are tolerated (no exception)");
    }

    // v0.0.8 audit: pending-install slot decision (pendingState) — path parts, vanished files and
    // already-installed APKs must be cleared instead of reopening the installer.
    {
      check("0.0.8".equals(AppUpdater.versionFromApkName("PadGuard-0.0.8.apk")), "version from release APK name");
      check("0.0.8-beta.1".equals(AppUpdater.versionFromApkName("PadGuard-0.0.8-beta.1.apk")),
          "pre-release version from release APK name");
      check("".equals(AppUpdater.versionFromApkName(null)) && "".equals(AppUpdater.versionFromApkName("")),
          "null/empty APK name -> no version");
      for (String bad : new String[] {"../PadGuard-0.0.8.apk", "PadGuard-0.0.8.apk.part", "evil.apk",
          "PadGuard-x.apk", "PadGuard-.apk", " PadGuard-0.0.8.apk", "PadGuard-0.0.8.apk ",
          "PadGuard-0.0.8.apk/../../x", "Other-0.0.8.apk", "PadGuard-0.0.8"}) {
        check("".equals(AppUpdater.versionFromApkName(bad)), "not a release APK name: " + bad);
      }
      check(AppUpdater.pendingStillUseful("PadGuard-0.0.8.apk", "v0.0.7"),
          "pending 0.0.8 APK is still useful on v0.0.7");
      check(!AppUpdater.pendingStillUseful("PadGuard-0.0.8.apk", "v0.0.8"),
          "pending 0.0.8 APK is stale once v0.0.8 is installed (no repeat installer)");
      check(!AppUpdater.pendingStillUseful("PadGuard-0.0.7.apk", "v0.0.8"),
          "pending older APK is stale on a newer install");
      check(!AppUpdater.pendingStillUseful("not-named.apk", "v0.0.7"),
          "unnamed pending APK is never useful");
      eq(AppUpdater.PENDING_NONE, AppUpdater.pendingState("", true, true, "v0.0.7"), "empty pending name -> NONE");
      eq(AppUpdater.PENDING_NONE, AppUpdater.pendingState(null, true, true, "v0.0.7"), "null pending name -> NONE");
      eq(AppUpdater.PENDING_USE, AppUpdater.pendingState("PadGuard-0.0.8.apk", true, true, "v0.0.7"),
          "safe, present, newer pending APK -> USE");
      eq(AppUpdater.PENDING_CLEAR, AppUpdater.pendingState("../PadGuard-0.0.8.apk", false, true, "v0.0.7"),
          "unsafe pending name -> CLEAR even if the path existed");
      eq(AppUpdater.PENDING_CLEAR, AppUpdater.pendingState("PadGuard-0.0.8.apk", true, false, "v0.0.7"),
          "missing pending file -> CLEAR");
      eq(AppUpdater.PENDING_CLEAR, AppUpdater.pendingState("PadGuard-0.0.8.apk", true, true, "v0.0.8"),
          "already-installed pending APK -> CLEAR");
      eq(AppUpdater.PENDING_CLEAR, AppUpdater.pendingState("PadGuard-0.0.8.apk", true, true, "v0.0.9"),
          "older pending APK on a newer install -> CLEAR");
      check(AppUpdater.PENDING_NONE != AppUpdater.PENDING_USE && AppUpdater.PENDING_USE != AppUpdater.PENDING_CLEAR,
          "pending state codes are distinct");
      // Pending-state race: two threads deciding on the same name never disagree (pure function).
      java.util.concurrent.atomic.AtomicInteger disagreements = new java.util.concurrent.atomic.AtomicInteger();
      Thread[] tt = new Thread[8];
      for (int t = 0; t < tt.length; t++) {
        tt[t] = new Thread(() -> {
          for (int k = 0; k < 500; k++) {
            int a = AppUpdater.pendingState("PadGuard-0.0.8.apk", true, true, "v0.0.7");
            int b = AppUpdater.pendingState("PadGuard-0.0.8.apk", true, true, "v0.0.7");
            if (a != b || a != AppUpdater.PENDING_USE) disagreements.incrementAndGet();
          }
        });
        tt[t].start();
      }
      for (Thread t : tt) t.join(3000);
      eq(0, disagreements.get(), "concurrent pendingState decisions agree (8 threads x 500)");
      String mainSrc = read("src/dev/warage/padguard/MainActivity.java");
      String load = methodBody(mainSrc, "private void loadUpdateState()");
      check(load.indexOf("boolean safeName = UpdateFileProvider.safeApkName(pendingName);") > 0
              && load.indexOf("boolean safeName = UpdateFileProvider.safeApkName(pendingName);")
                  < load.indexOf("new File(updatesDir, pendingName)")
              && load.contains("boolean updatesDirSafe = !AppUpdater.isSymlink(updatesDir);")
              && load.indexOf("AppUpdater.pendingState(pendingName, safeName, exists, intact, versionLabel())") > 0,
          "the pending name is validated before it becomes a file path in cache/updates (and a symlinked updates dir is refused)");
      check(!load.contains("new File(new File(getCacheDir(), \"updates\"), pendingName);\n      if (f.isFile())"),
          "the unvalidated v0.0.4 pending-file branch is gone");
      String updaterSrc2 = read("src/dev/warage/padguard/AppUpdater.java");
      for (String needle : new String[] {"scanCanonicalTagBytes", "canonicalFromLink", "canonicalFromMeta",
          "\"canonical\"", "og:url", "throw new IOException(\"release is a draft\")",
          "throw new IOException(\"release is a prerelease\")", "isHexRun", "PENDING_NONE", "PENDING_USE",
          "PENDING_CLEAR", "versionFromApkName", "pendingStillUseful", "public static int pendingState("}) {
        check(updaterSrc2.contains(needle), "AppUpdater v0.0.8 source has: " + needle);
      }
    }

    // ---- 6d. Pre-install compatibility rules (InstallCheck) ----
    check("1.1.1".equals(AppUpdater.normalizeVersion("v1.1.1")), "1.1.1 version format");
    check(AppUpdater.isNewer("1.1.1", "v1.2") && !AppUpdater.isNewer("1.1.1", "v1.1.1"),
        "1.1.1 compares correctly with newer and equal tags");
    String fpA = abcSha;
    String fpB = "ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff";
    check(InstallCheck.OK.equals(InstallCheck.check("dev.warage.padguard", "dev.warage.padguard", fpA, fpA, 24, 25)),
        "same key + higher code -> OK");
    check(InstallCheck.SIGNER_MISMATCH.equals(
            InstallCheck.check("dev.warage.padguard", "dev.warage.padguard", fpA, fpB, 24, 25)),
        "different key -> SIGNER_MISMATCH (mis-signed v1.0 case)");
    check(InstallCheck.DOWNGRADE.equals(
            InstallCheck.check("dev.warage.padguard", "dev.warage.padguard", fpA, fpA, 25, 24)),
        "lower versionCode -> DOWNGRADE");
    check(InstallCheck.PACKAGE_MISMATCH.equals(
            InstallCheck.check("dev.warage.padguard", "dev.warage.other", fpA, fpA, 24, 25)),
        "other package -> PACKAGE_MISMATCH");
    check(InstallCheck.OK.equals(InstallCheck.check("dev.warage.padguard", null, fpA, "", 24, 0)),
        "unknown archive info never blocks");
    check(InstallCheck.OK.equals(InstallCheck.check("dev.warage.padguard", "dev.warage.padguard", "", "", 0, 0)),
        "missing fingerprints never block");
    check(!InstallCheck.sameSigners(null, fpA) && !InstallCheck.sameSigners("", fpA),
        "blank fingerprints are not equal");
    check(InstallCheck.sameSigners(fpA.toUpperCase(), fpA), "fingerprint compare ignores case");
    String multi = InstallCheck.normalizeFingerprints(new String[] {fpB, " " + fpA + " ", fpA});
    check((fpA + "," + fpB).equals(multi), "normalizeFingerprints sorts and de-duplicates");
    check(InstallCheck.sameSigners(multi, fpA + "," + fpB), "signer set order does not matter");
    // v1.1.3: signing-key rotation — the archive's signing history still names the key that
    // signed the installed app, so the installed fingerprints are a subset of the archive's.
    check(InstallCheck.signersCoverInstalled(fpA, fpA + "," + fpB),
        "rotated archive (new key + previous key in its history) covers the installed signer");
    check(InstallCheck.signersCoverInstalled(fpA.toUpperCase(), fpA + ", " + fpB),
        "coverage ignores case and surrounding blanks");
    check(InstallCheck.signersCoverInstalled(fpA, fpA)
            && InstallCheck.signersCoverInstalled(fpA + "," + fpB, fpA + "," + fpB),
        "identical signer sets also count as covered");
    check(!InstallCheck.signersCoverInstalled(fpB, fpA),
        "an unrelated key is not covered (mis-signed v1.0 case stays blocked)");
    check(!InstallCheck.signersCoverInstalled(fpA + "," + fpB, fpA),
        "installed signers missing from the archive are not covered");
    check(!InstallCheck.signersCoverInstalled(fpA, "") && !InstallCheck.signersCoverInstalled(null, fpA)
            && !InstallCheck.signersCoverInstalled(", ,", fpA) && !InstallCheck.signersCoverInstalled(fpA, ","),
        "blank fingerprints are never covered");
    check(InstallCheck.OK.equals(
            InstallCheck.check("dev.warage.padguard", "dev.warage.padguard", fpA, fpA + "," + fpB, 26, 27)),
        "rotated archive + higher code -> OK instead of a false SIGNER_MISMATCH");
    check(InstallCheck.SIGNER_MISMATCH.equals(
            InstallCheck.check("dev.warage.padguard", "dev.warage.padguard", fpA, fpB, 26, 27)),
        "unrelated key is still SIGNER_MISMATCH after the rotation fix");
    check("update_sig_mismatch_text".equals(InstallCheck.messageKey(InstallCheck.SIGNER_MISMATCH))
            && "update_sig_mismatch_status".equals(InstallCheck.statusKey(InstallCheck.SIGNER_MISMATCH)),
        "signer mismatch has a dialog + status string");
    check("update_downgrade_text".equals(InstallCheck.messageKey(InstallCheck.DOWNGRADE))
            && "update_package_mismatch_text".equals(InstallCheck.messageKey(InstallCheck.PACKAGE_MISMATCH)),
        "downgrade / package mismatch strings");
    check("".equals(InstallCheck.messageKey(InstallCheck.OK)), "OK has no blocking message");
    for (String reason :
        new String[] {InstallCheck.SIGNER_MISMATCH, InstallCheck.DOWNGRADE, InstallCheck.PACKAGE_MISMATCH}) {
      check(Lang.hasKey(InstallCheck.messageKey(reason)) && Lang.hasKey(InstallCheck.statusKey(reason)),
          "Lang has keys for " + reason);
    }

    // ---- 6b. Real HTTP GET + downloadToFile + SHA-256 verification against a local server ----
    File dl = new File(System.getProperty("java.io.tmpdir"), "padguard-dl-test-" + System.nanoTime() + ".apk");
    try (ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      Thread server = new Thread(() -> {
        for (int i = 0; i < 3; i++) {
          try (Socket sock = ss.accept()) {
            InputStream in = sock.getInputStream();
            byte[] buf = new byte[1024];
            int n;
            StringBuilder req = new StringBuilder();
            while ((n = in.read(buf)) != -1) {
              req.append(new String(buf, 0, n, StandardCharsets.ISO_8859_1));
              if (req.indexOf("\r\n\r\n") >= 0) break;
            }
            OutputStream out = sock.getOutputStream();
            if (req.toString().startsWith("GET /missing ")) {
              out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                  .getBytes(StandardCharsets.ISO_8859_1));
            } else if (req.toString().startsWith("GET /apk ")) {
              out.write(("HTTP/1.1 200 OK\r\nContent-Length: 3\r\nConnection: close\r\n\r\n")
                  .getBytes(StandardCharsets.ISO_8859_1));
              out.write("abc".getBytes(StandardCharsets.UTF_8));
            } else {
              out.write(("HTTP/1.1 200 OK\r\nContent-Length: 3\r\nConnection: close\r\n\r\n")
                  .getBytes(StandardCharsets.ISO_8859_1));
              out.write("abc".getBytes(StandardCharsets.UTF_8));
            }
            out.flush();
          } catch (IOException ignored) {
          }
        }
      });
      server.setDaemon(true);
      server.start();
      String httpBody = AppUpdater.httpGetString("http://127.0.0.1:" + port + "/hello", 3000, 3000);
      check("abc".equals(httpBody), "httpGetString reads an HTTP 200 body");
      long bytes = AppUpdater.downloadToFile("http://127.0.0.1:" + port + "/apk", dl);
      check(bytes == 3 && dl.isFile() && dl.length() == 3, "downloadToFile writes the APK atomically");
      check(AppUpdater.verifySha256(dl, abcSha), "downloaded file passes SHA-256 verification");
      check(!dl.getName().endsWith(".part") && !new File(dl.getAbsolutePath() + ".part").exists(),
          "download leaves no .part file behind");
      boolean http404 = false;
      try {
        AppUpdater.httpGetString("http://127.0.0.1:" + port + "/missing", 3000, 3000);
      } catch (IOException e) {
        http404 = e.getMessage() != null && e.getMessage().contains("404");
      }
      check(http404, "httpGetString throws on HTTP 404");
    } finally {
      //noinspection ResultOfMethodCallIgnored
      dl.delete();
      //noinspection ResultOfMethodCallIgnored
      new File(dl.getAbsolutePath() + ".part").delete();
    }
    // ---- 6c. v1.1.5: download cleanup on RuntimeException, atomic replace, cache pruning ----
    File cacheDir = new File(System.getProperty("java.io.tmpdir"), "padguard-cache-test-" + System.nanoTime());
    check(cacheDir.mkdirs() || cacheDir.isDirectory(), "temp cache dir");
    File keep = new File(cacheDir, "PadGuard-1.1.5.apk");
    File prev = new File(cacheDir, "PadGuard-1.1.4.apk");
    File older = new File(cacheDir, "PadGuard-1.1.3.apk");
    File stalePart = new File(cacheDir, "PadGuard-1.1.2.apk.part");
    File unrelated = new File(cacheDir, "notes.txt");
    writeText(keep, "NEW-VERIFIED");
    writeText(prev, "PREV-VERIFIED");
    writeText(older, "OLDER");
    writeText(stalePart, "PART");
    writeText(unrelated, "KEEP-ME");
    int pruned = AppUpdater.pruneUpdateDownloads(cacheDir, keep.getName());
    check(pruned == 3 && keep.isFile() && !prev.exists() && !older.exists() && !stalePart.exists()
            && unrelated.isFile(),
        "pruneUpdateDownloads keeps the verified APK and unrelated files, drops older PadGuard-*.apk/.part");
    check(AppUpdater.pruneUpdateDownloads(cacheDir, null) == 1 && !keep.isFile() && unrelated.isFile(),
        "pruneUpdateDownloads(dir, null) clears the whole download cache after the update is installed");
    check(AppUpdater.pruneUpdateDownloads(null, null) == 0
            && AppUpdater.pruneUpdateDownloads(new File(cacheDir, "missing"), null) == 0,
        "pruneUpdateDownloads tolerates null/missing dir");

    // Existing verified APK in place: a download failure (even a RuntimeException) must keep it
    // and leave no .part; a success replaces it atomically via rename.
    File dst = new File(cacheDir, "PadGuard-1.1.5.apk");
    File dstPart = new File(dst.getAbsolutePath() + ".part");
    writeText(dst, "OLD-VERIFIED");
    InputStream exploding = new InputStream() {
      boolean first = true;
      @Override public int read() throws IOException {
        if (first) {
          first = false;
          return 'a';
        }
        throw new RuntimeException("simulated RuntimeException mid-download");
      }
    };
    boolean rte = false;
    try {
      AppUpdater.downloadToFile(new FakeHttp(200, exploding), dst);
    } catch (RuntimeException e) {
      rte = true;
    }
    check(rte, "downloadToFile rethrows a RuntimeException from the stream");
    check("OLD-VERIFIED".equals(readText(dst)) && !dstPart.exists(),
        "a RuntimeException leaves no .part file and keeps the previously verified APK (v1.1.5)");
    boolean httpFailed = false;
    try {
      AppUpdater.downloadToFile(new FakeHttp(500, null), dst);
    } catch (IOException e) {
      httpFailed = e.getMessage() != null && e.getMessage().contains("500");
    }
    check(httpFailed && "OLD-VERIFIED".equals(readText(dst)) && !dstPart.exists(),
        "an HTTP error keeps the existing APK and leaves no .part file");
    long replaced = AppUpdater.downloadToFile(
        new FakeHttp(200, new ByteArrayInputStream("NEW-APK".getBytes(StandardCharsets.UTF_8))), dst);
    check(replaced == 7 && "NEW-APK".equals(readText(dst)) && !dstPart.exists(),
        "a successful download replaces the existing APK in one rename and leaves no .part file");
    File oversized = new File(cacheDir, "PadGuard-2.0.0.apk");
    boolean tooBig = false;
    try {
      AppUpdater.downloadToFile(new FakeHttp(200, new InputStream() {
        @Override public int read() {
          return 'x';
        }
        @Override public int read(byte[] b, int off, int len) {
          java.util.Arrays.fill(b, off, off + len, (byte) 'x');
          return len;
        }
      }), oversized);
    } catch (IOException e) {
      tooBig = e.getMessage() != null && e.getMessage().contains("64 MB");
    }
    check(tooBig && !oversized.exists() && !new File(oversized.getAbsolutePath() + ".part").exists(),
        "the 64 MB limit aborts the download and removes the .part file");

    // v1.1.5: UpdateFileProvider projection sanitizing + source contract.
    String[] defaults = {AppUpdater.COLUMN_DISPLAY_NAME, AppUpdater.COLUMN_SIZE};
    check(Arrays.equals(defaults, AppUpdater.sanitizeProjection(null))
            && "_display_name".equals(AppUpdater.COLUMN_DISPLAY_NAME)
            && "_size".equals(AppUpdater.COLUMN_SIZE),
        "sanitizeProjection defaults to OpenableColumns _display_name + _size");
    check(Arrays.equals(new String[] {"_display_name", "_data", "custom"},
            AppUpdater.sanitizeProjection(new String[] {"_display_name", "_data", "custom"})),
        "sanitizeProjection keeps unknown columns so they read back as null");
    check(Arrays.equals(new String[] {"_size"},
            AppUpdater.sanitizeProjection(new String[] {null, "", "  ", "_size"})),
        "sanitizeProjection drops null/blank column names (no null MatrixCursor column)");
    check(Arrays.equals(defaults, AppUpdater.sanitizeProjection(new String[] {null, ""})),
        "sanitizeProjection falls back to defaults when nothing usable remains");
    for (File f : new File[] {dst, cacheDir}) {
      if (f != null) {
        File[] kids = f.isDirectory() ? f.listFiles() : null;
        if (kids != null) for (File k : kids) k.delete();
        f.delete();
      }
    }

    // ---- 7. AndroidManifest.xml: exactly three permissions (INTERNET, install, WRITE_SECURE_SETTINGS) ----
    String manifest = read("AndroidManifest.xml").replaceAll("(?s)<!--.*?-->", "");
    List<String> perms = new ArrayList<>();
    Matcher pm = Pattern.compile("<uses-permission\\s+android:name=\"([^\"]+)\"").matcher(manifest);
    while (pm.find()) perms.add(pm.group(1));
    check(perms.size() == 4, "manifest declares exactly 4 permissions (got " + perms + ")");
    Set<String> permSet = new LinkedHashSet<>(perms);
    check(
        permSet.equals(
            new HashSet<>(
                Arrays.asList(
                    "android.permission.INTERNET",
                    "android.permission.REQUEST_INSTALL_PACKAGES",
                    "android.permission.WRITE_SECURE_SETTINGS",
                    "moe.shizuku.manager.permission.API_V23"))),
        "permissions are exactly INTERNET + REQUEST_INSTALL_PACKAGES + WRITE_SECURE_SETTINGS + the Shizuku API permission");
    check(!manifest.contains("WRITE_EXTERNAL_STORAGE") && !manifest.contains("READ_EXTERNAL_STORAGE"),
        "no storage permissions");
    check(!manifest.contains("POST_NOTIFICATIONS") && !manifest.contains("FOREGROUND_SERVICE"),
        "no notification/foreground-service permissions");
    check(!manifest.contains("QUERY_ALL_PACKAGES"), "no QUERY_ALL_PACKAGES (narrow <queries> only)");
    check(!manifest.contains("REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"),
        "no REQUEST_IGNORE_BATTERY_OPTIMIZATIONS permission");
    check(!manifest.contains("READ_LOGS") && !manifest.contains("BIND_ACCESSIBILITY_SERVICE"),
        "no log or accessibility permissions");
    check(manifest.contains("android:versionName=\"1.0.1\""), "manifest versionName 0.1.11");
    check(manifest.contains("android:versionCode=\"60\""), "manifest versionCode 21");
    check(manifest.contains("android:name=\".UpdateFileProvider\""), "UpdateFileProvider declared");
    check(manifest.contains("android:authorities=\"dev.warage.padguard.updates\""),
        "UpdateFileProvider authority");
    check(manifest.contains("android:exported=\"false\""), "UpdateFileProvider not exported");
    check(manifest.contains("android:grantUriPermissions=\"true\""),
        "UpdateFileProvider grants temporary read URI permission");

    // ---- 8. UpdateFileProvider safety rules in source ----
    String providerSrc = read("src/dev/warage/padguard/UpdateFileProvider.java");
    for (String needle : new String[] {
      "extends ContentProvider", "dev.warage.padguard.updates", "\"updates\"", "safeApkName",
      "endsWith(\".apk\")", "getCanonicalPath()", "O_NOFOLLOW", "read-only provider",
      "application/vnd.android.package-archive", "getCacheDir()"
    }) {
      check(providerSrc.contains(needle), "UpdateFileProvider source has: " + needle);
    }
    check(providerSrc.contains("uri.getLastPathSegment()"), "provider takes only the last path segment");
    check(!providerSrc.contains("getExternal"), "provider never exposes external storage");
    // v1.1.5: query() answers DISPLAY_NAME/SIZE with a sanitized MatrixCursor instead of null.
    for (String needle : new String[] {
      "String[] cols = AppUpdater.sanitizeProjection(projection);",
      "MatrixCursor cursor = new MatrixCursor(cols, 1);",
      "OpenableColumns.DISPLAY_NAME.equals(col)",
      "OpenableColumns.SIZE.equals(col)",
      "else row[i] = null;",
      "if (file == null) return null;"
    }) {
      check(providerSrc.contains(needle), "UpdateFileProvider query source has: " + needle);
    }
    String mainSrc = read("src/dev/warage/padguard/MainActivity.java");
    check(mainSrc.contains("AppUpdater.pruneUpdateDownloads(dir, apk.getName());")
            && mainSrc.contains("AppUpdater.pruneUpdateDownloads(new File(getCacheDir(), \"updates\"), null);")
            && mainSrc.indexOf("AppUpdater.verifySha256(apk, expected)")
                < mainSrc.indexOf("AppUpdater.pruneUpdateDownloads(dir, apk.getName());")
            && mainSrc.indexOf("AppUpdater.pruneUpdateDownloads(dir, apk.getName());")
                < mainSrc.indexOf("beginInstall(apk, true);", mainSrc.indexOf("AppUpdater.verifySha256(apk, expected)")),
        "MainActivity prunes older downloads only after the new APK verified and on install completion");

    // ---- 6e. v0.0.4 audit: up-to-date version naming, corrupt archive, pending-install order ----
    check("0.0.4".equals(AppUpdater.upToDateVersion("v0.0.4", "v0.0.4")),
        "upToDateVersion names the equal latest release");
    check("0.0.5".equals(AppUpdater.upToDateVersion("v0.0.4", "v0.0.5")),
        "upToDateVersion names the newer latest release");
    check("0.0.4".equals(AppUpdater.upToDateVersion("v0.0.4", "v0.0.3")),
        "installed app newer than GitHub latest (pulled release) names the installed version");
    check("1.2".equals(AppUpdater.upToDateVersion("1.2", "")), "blank latest tag falls back to current");
    check("1.2".equals(AppUpdater.upToDateVersion("", "v1.2")), "blank current falls back to latest");
    check(InstallCheck.CORRUPT.equals(
            InstallCheck.checkParsed(false, "dev.warage.padguard", null, fpA, "", 4, 0)),
        "unparseable archive -> CORRUPT (truncated / corrupt APK)");
    check(InstallCheck.OK.equals(
            InstallCheck.checkParsed(true, "dev.warage.padguard", "dev.warage.padguard", fpA, fpA, 4, 5)),
        "parsed archive falls through to the normal compatibility check");
    check(InstallCheck.SIGNER_MISMATCH.equals(
            InstallCheck.checkParsed(true, "dev.warage.padguard", "dev.warage.padguard", fpA, fpB, 4, 5)),
        "parsed archive with another signer is still SIGNER_MISMATCH");
    check("update_corrupt_text".equals(InstallCheck.messageKey(InstallCheck.CORRUPT))
            && "update_corrupt_status".equals(InstallCheck.statusKey(InstallCheck.CORRUPT)),
        "corrupt archive has a dialog + status string");
    check(Lang.hasKey("update_corrupt_text") && Lang.hasKey("update_corrupt_status"),
        "Lang has the corrupt-archive keys");
    for (String code : Lang.CODES) {
      check(!Lang.raw(code, "update_corrupt_text").equals("update_corrupt_text")
              && !Lang.raw(code, "update_corrupt_status").equals("update_corrupt_status"),
          code + " translates the corrupt-archive strings");
    }
    check(mainSrc.contains("InstallCheck.checkParsed(") && mainSrc.contains("boolean parsed = false;"),
        "MainActivity reports an unparseable archive through InstallCheck.checkParsed");
    int blocked = mainSrc.indexOf("if (!InstallCheck.OK.equals(reason))");
    int delete = mainSrc.indexOf("apk.delete();", blocked);
    int blockedDialog = mainSrc.indexOf("showInstallBlockedDialog(reason);", blocked);
    check(blocked > 0 && delete > blocked && blockedDialog > delete,
        "a blocked/corrupt APK is deleted from cache before the blocked dialog is shown (v0.0.4)");
    check(mainSrc.contains("pendingInstall = null;\n      savePendingInstall(null);\n      updateMessage = Lang.t(InstallCheck.statusKey(reason));"),
        "a blocked APK also clears the pending-install slot");
    check(mainSrc.indexOf("AppUpdater.upToDateVersion(current, res.release.displayTag())") > 0,
        "update status messages name the right version when installed is newer than GitHub latest");
    check(mainSrc.contains("AppUpdater.upToDateVersion(versionLabel(), lastUpdateTag)"),
        "reconcileUpdateState also uses upToDateVersion");
    check(mainSrc.contains("AppUpdater.pendingState(pendingName, safeName, exists, intact, versionLabel())")
            && mainSrc.contains("boolean safeName = UpdateFileProvider.safeApkName(pendingName);")
            && mainSrc.contains("if (pending == AppUpdater.PENDING_USE) {")
            && mainSrc.contains("else if (pending == AppUpdater.PENDING_CLEAR) {")
            && mainSrc.contains("savePendingInstall(null); // v0.0.8: unsafe name, vanished file or already-installed APK"),
        "loadUpdateState decides the pending-install slot through AppUpdater.pendingState with a safe-name check (v0.0.8)");
    int loadPendingUse = mainSrc.indexOf("pendingInstall = pendingFile;");
    int loadPendingClear = mainSrc.indexOf("else if (pending == AppUpdater.PENDING_CLEAR) {");
    check(loadPendingUse > 0 && loadPendingClear > loadPendingUse
            && mainSrc.indexOf("pendingFile.delete();", loadPendingClear) > loadPendingClear
            && mainSrc.indexOf("savePendingInstall(null); // v0.0.8", loadPendingClear) > mainSrc.indexOf("pendingFile.delete();", loadPendingClear),
        "a stale pending APK is deleted from cache and its preference cleared on load");
    String onResume = methodBody(mainSrc, "protected void onResume()");
    int reconcile = onResume.indexOf("reconcileUpdateState();");
    int pending = onResume.indexOf("if (pendingInstall != null");
    check(reconcile > 0 && pending > reconcile,
        "onResume reconciles the update state before the pending-install round-trip (v0.0.4)");
    check(onResume.contains("pendingInstall = null;\n      savePendingInstall(null);\n      if (apk.isFile()) {"),
        "onResume clears the pending slot before launching the installer (no repeat installer loop)");
    check(mainSrc.contains("pendingInstall = apk;\n      savePendingInstall(apk);"),
        "missing REQUEST_INSTALL_PACKAGES permission parks the APK in the pending slot");
    check(mainSrc.contains("private void clearPendingInstall()")
            && count(mainSrc, "clearPendingInstall();") >= 2,
        "up-to-date check results clear a stale pending download");
    check(mainSrc.contains("private void refreshAthena(boolean force)")
            && mainSrc.contains("PhantomGuard.probeAthena(MainActivity.this)"),
        "MainActivity drives the read-only Athena probe");

    v010Audit();
    v011Audit();
    v012Audit();
    v013Audit();
    v014Audit();
    v015Audit();
    v016Audit();
    v017Audit();
    v018Audit();
    v019Audit();
    v0110Audit();
    v0111Audit();
    v0112Audit();
    v0113Audit();
    v0114Audit();
    v0115Audit();
    v0116Audit();
    v0117Audit();
    v0118Audit();
    v0119Audit();
    v020Audit();
    v025Audit();
    v026Audit();
    v027Audit();
    v028Audit();
    v029Audit();
    v0210Audit();
    v030Audit();
    v031UpdateHistory();
    v032UpdateHistory();
    v032Live();
    v033UpdateHistory();
    v033Budget();
    v033ShaReconcile();
    v033Live();
    v034Elapsed();
    v034DownloadRetry();
    v034UpdateCheckOverflow();
    v034Live();
    v035DetailMask();
    v035RetryCancel();
    v035Live();
    v036Progress();
    v036Live();
    v037Progress();
    v037Live();
    v038Progress();
    v038Live();
    v039Progress();
    v039Live();
    v0310Progress();
    v0310Live();
    v0311Progress();
    v0311Live();
    v0312Progress();
    v0312Live();
    v0313Progress();
    v0313Live();
    v0314Progress();
    v0314Live();
    v0315Progress();
    v0315Live();
    v0316Progress();
    v0316Live();
    v0317Progress();
    v0317Live();
    v100Progress();
    v100Live();
    System.out.println("PASS: AppUpdater + manifest JVM tests (" + checks + " checks)");
  }

  /**
   * v0.1.14 audit: the release feed recognises v0.1.14 as newer than the installed 0.1.13, the
   * APK + .sha256 asset names match, and the shipped docs/releases/v0.1.14.md summarises cleanly.
   */
  private static void v0114Audit() throws Exception {
    check(AppUpdater.isNewer("0.1.13", "v0.1.14") && AppUpdater.isNewer("0.1.13", "0.1.14")
            && !AppUpdater.isNewer("v0.1.14", "v0.1.14") && !AppUpdater.isNewer("v0.1.15", "0.1.14"),
        "semver: 0.1.14 is newer than 0.1.13 and equal to its own tag");
    String manifest = readText("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is versionCode 24 / versionName 0.1.14");
    eq("PadGuard/1.0.1", AppUpdater.USER_AGENT, "User-Agent is PadGuard/1.0.1");
    String notes = readText("docs/releases/v0.1.14.md");
    String json = "{\"tag_name\":\"v0.1.14\",\"name\":\"PadGuard v0.1.14\",\"body\":\""
        + notes.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        + "\",\"assets\":[{\"name\":\"PadGuard-0.1.14.apk.sha256\",\"size\":84,\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/PadGuard-0.1.14.apk.sha256\"},"
        + "{\"name\":\"PadGuard-0.1.14.apk\",\"size\":487323,\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/PadGuard-0.1.14.apk\"}]}";
    AppUpdater.Release rel = AppUpdater.parseLatestRelease(json);
    eq("0.1.14", rel.version, "parses version 0.1.14");
    eq("PadGuard-0.1.14.apk", rel.apkName, "picks PadGuard-0.1.14.apk as the APK asset");
    eq("PadGuard-0.1.14.apk.sha256", rel.shaName, "picks PadGuard-0.1.14.apk.sha256 as the checksum asset");
    eq(487323L, rel.apkSize, "reads the APK asset size (487,323 bytes)");
    check(AppUpdater.isNewer("0.1.13", rel.tagName) && !AppUpdater.isNewer("0.1.14", rel.tagName),
        "the parsed v0.1.14 release is offered to 0.1.13 and hidden from 0.1.14");
    String summary = rel.notes(320);
    check(!summary.isEmpty() && summary.length() <= 321 && !summary.contains("|---|---")
            && !summary.contains("```") && !summary.contains("\uFFFD"),
        "v0.1.14 release notes summarise without markdown tables or broken characters: " + summary);
    check(notes.contains("487,323") && notes.contains("versionCode 24") && notes.contains("v0.1.14"),
        "docs/releases/v0.1.14.md carries the final size and version");
  }

  /**
   * v0.1.15 audit: the release feed recognises v0.1.15 as newer than the installed 0.1.14, the
   * APK + .sha256 asset names match, the shipped docs/releases/v0.1.15.md is present and
   * summarises cleanly, and full-width digits never compare as an ASCII version part.
   */
  private static void v0115Audit() throws Exception {
    check(AppUpdater.isNewer("0.1.14", "v0.1.15") && AppUpdater.isNewer("0.1.14", "0.1.15")
            && !AppUpdater.isNewer("v0.1.15", "v0.1.15") && !AppUpdater.isNewer("0.2.0", "0.1.15")
            && !AppUpdater.isNewer("0.1.15", "0.1.14"),
        "semver: 0.1.15 is newer than 0.1.14 and equal to its own tag");
    String manifest = readText("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is versionCode 25 / versionName 0.1.15");
    eq("PadGuard/1.0.1", AppUpdater.USER_AGENT, "User-Agent is PadGuard/1.0.1");
    String updater = readText("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("User-Agent: PadGuard/1.0.1"), "AppUpdater javadoc names PadGuard/1.0.1");
    String notes = readText("docs/releases/v0.1.15.md");
    String json = "{\"tag_name\":\"v0.1.15\",\"name\":\"PadGuard v0.1.15\",\"body\":\""
        + notes.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        + "\",\"assets\":[{\"name\":\"PadGuard-0.1.15.apk.sha256\",\"size\":86,\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/PadGuard-0.1.15.apk.sha256\"},"
        + "{\"name\":\"PadGuard-0.1.15.apk\",\"size\":511972,\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/PadGuard-0.1.15.apk\"}]}";
    AppUpdater.Release rel = AppUpdater.parseLatestRelease(json);
    eq("0.1.15", rel.version, "parses version 0.1.15");
    eq("PadGuard-0.1.15.apk", rel.apkName, "picks PadGuard-0.1.15.apk as the APK asset");
    eq("PadGuard-0.1.15.apk.sha256", rel.shaName, "picks PadGuard-0.1.15.apk.sha256 as the checksum asset");
    eq(511972L, rel.apkSize, "reads the APK asset size (511,972 bytes)");
    check(AppUpdater.isNewer("0.1.14", rel.tagName) && !AppUpdater.isNewer("0.1.15", rel.tagName),
        "the parsed v0.1.15 release is offered to 0.1.14 and hidden from 0.1.15");
    String summary = rel.notes(320);
    check(!summary.isEmpty() && summary.length() <= 321 && !summary.contains("|---|---")
            && !summary.contains("```") && !summary.contains("\uFFFD"),
        "v0.1.15 release notes summarise without markdown tables or broken characters: " + summary);
    check(notes.contains("511,972") && notes.contains("versionCode 25") && notes.contains("v0.1.15"),
        "docs/releases/v0.1.15.md carries the final size and version");
    check(notes.contains("ServiceDoctor") && notes.contains("OemGuide") && notes.contains("Glossary")
            && notes.contains("access_token"), "v0.1.15 notes name the new features and fixes");
    // full-width digits never parse as an ASCII version component
    check(AppUpdater.compareVersions("0.1.１５", "0.1.15") < 0 && AppUpdater.compareVersions("０.1.15", "0.1.15") <= 0,
        "full-width digit version parts sort below the ASCII number");
    check(AppUpdater.isNewer("0.1.14", "v0.1.15") && AppUpdater.upToDateVersion("0.1.15", "v0.1.14").equals("0.1.15"),
        "ASCII comparison + upToDateVersion unchanged");
  }


  /**
   * v0.2.0 audit: the release JSON parser enforces the RFC 8259 number grammar — leading zeros
   * (01, -01, 00), a trailing dot (1.), a bare fraction (-.5), a dangling exponent (1e, 1e+) and
   * signs are malformed documents — while every valid JSON number form still parses.
   */
  private static void v0116Audit() throws Exception {
    String head = "{\"tag_name\":\"v0.2.0\",\"assets\":[{\"name\":\"PadGuard-0.2.0.apk\",\"size\":";
    String tail = ",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/PadGuard-0.2.0.apk\"}]}";
    String[] badNumbers = {"01", "-01", "00", "1.", "-.5", ".5", "1.e2", "1e", "1e+", "1e-", "+1",
        "--1", "-", "1.2.3", "1-2", "0x10", "1_000", "NaN", "Infinity"};
    for (String n : badNumbers) {
      boolean threw = false;
      try {
        AppUpdater.parseLatestRelease(head + n + tail);
      } catch (IOException expected) {
        threw = true;
      }
      check(threw, "RFC 8259 rejects the number literal: " + n);
    }
    String[][] okNumbers = {{"0", "0"}, {"-0", "0"}, {"0.5", "0"}, {"10", "10"}, {"1e2", "100"},
        {"1E+2", "100"}, {"1e-2", "0"}, {"511972", "511972"}};
    for (String[] n : okNumbers) {
      AppUpdater.Release rr = AppUpdater.parseLatestRelease(head + n[0] + tail);
      check(rr.apkSize == Long.parseLong(n[1]), "valid JSON number is accepted: " + n[0] + " -> " + rr.apkSize);
      check("0.2.0".equals(rr.version) && "PadGuard-0.2.0.apk".equals(rr.apkName), "the release still parses: " + n[0]);
    }
    // a bad number in any member of the document (not only size) is malformed JSON
    for (String doc : new String[] {
        "{\"tag_name\":\"v0.2.0\",\"id\":01}",
        "{\"tag_name\":\"v0.2.0\",\"extra\":1.}",
        "{\"tag_name\":\"v0.2.0\",\"extra\":-01}",
        "{\"tag_name\":\"v0.2.0\",\"extra\":+.5}",
        "{\"tag_name\":\"v0.2.0\",\"extra\":1e}"}) {
      boolean threw = false;
      try {
        AppUpdater.parseLatestRelease(doc);
      } catch (IOException expected) {
        threw = true;
      }
      check(threw, "a non-JSON number anywhere in the document throws: " + doc);
    }
    boolean arrThrew = false;
    try {
      AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\",\"assets\":[{\"name\":\"PadGuard-0.2.0.apk\",\"size\":01,\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a\"}]}");
    } catch (IOException expected) {
      arrThrew = true;
    }
    check(arrThrew, "an asset size 01 inside the array is rejected");
    AppUpdater.Release edge = AppUpdater.parseLatestRelease(
        "{\"tag_name\":\"v0.2.0\",\"assets\":[{\"name\":\"PadGuard-0.2.0.apk\",\"size\":0,\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a\"}]}");
    check(edge.apkSize == 0 && "PadGuard-0.2.0.apk".equals(edge.apkName), "size 0 is a valid JSON number");
  }
  /**
   * v0.1.1 audit: readHtmlTag handles the HTML5 empty comments {@code <!-->} / {@code <!--->} (they
   * used to swallow the rest of the page and hide the canonical link), ends CDATA only at
   * {@code ]]>} (a '>' inside one exposed the rest of the section), skips DOCTYPE internal
   * subsets {@code [ … ]} as one declaration, and the fallback scan also skips declarations,
   * processing instructions and CDATA instead of only comments. Every rule is checked at every
   * chunk boundary and on a 2 MB hostile page for linear time.
   */
  private static void v011Audit() throws Exception {
    String real = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.1\">";
    String fake = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">";
    String linkReal = "<a href=\"/WaraGe/PadGuard/releases/tag/v0.1.1\">x</a>";
    String linkFake = "<a href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">x</a>";

    // --- 1. HTML5 empty comments: <!--> and <!---> close at once (v0.1.1 bug fix) ---
    eq("v0.1.1", rt("<!-->" + real), "<!--> closes at once so the canonical link after it is read");
    eq("v0.1.1", rt("<!--->" + real), "<!---> closes at once so the canonical link after it is read");
    eq("v0.1.1", rt("<!-->" + linkReal), "<!--> no longer hides the fallback link after it");
    eq("v0.1.1", rt("<!--->" + linkReal), "<!---> no longer hides the fallback link after it");
    eq("v0.1.1", rt("x<!-->y" + real), "<!--> in the middle of text closes immediately");
    eq("v0.1.1", rt("<!--->-->" + real), "the --> after a closed <!---> is plain text");
    eq("v0.1.1", rt("<!-->-->" + real), "the --> after a closed <!--> is plain text");
    eq("v0.1.1", rt("<!-- -> -->" + real), "a dash then space is not an abrupt empty comment; --> closes it");
    eq(null, rt("<!-- ->" + real), "<!-- -> is still an unclosed comment (no -->)");
    eq("v0.1.1", rt("<!--x-->" + real), "a normal short comment still closes at -->");
    eq("v0.1.1", rt("<!---->" + real), "a normal empty comment <!----> still closes at -->");
    eq("v0.1.1", rt("<!----->" + real), "extra dashes before > still close the comment");
    eq(null, rt("<!-- >" + real), "<!-- > (space) stays open: no tag is invented after it");
    eq(null, rt("<!--x" + real), "an ordinary unclosed comment still swallows the rest");
    // Every chunk boundary of the empty-comment pages (canonical and fallback).
    int badEmptyCuts = 0;
    for (String page : new String[] {"<!-->" + real, "<!--->" + real + linkFake, "x<!-->y<!--->" + real}) {
      final byte[] pb = page.getBytes(StandardCharsets.UTF_8);
      for (int cut = 1; cut < pb.length; cut++) {
        if (!"v0.1.1".equals(AppUpdater.readHtmlTag(chunkedStream(pb, cut), 65536))) badEmptyCuts++;
      }
    }
    check(badEmptyCuts == 0, "empty comments hold for every chunk boundary (bad=" + badEmptyCuts + ")");

    // --- 2. CDATA ends only at "]]>" (a '>' inside no longer exposes the rest) ---
    eq("v0.1.1", rt("<![CDATA[ " + fake + " ]]>" + real),
        "a canonical link inside CDATA is skipped");
    eq("v0.1.1", rt("<![CDATA[ a > b " + fake + " ]]>" + real),
        "a '>' inside CDATA does not end the section early (v0.1.1 fix)");
    eq("v0.1.1", rt("<![CDATA[ /WaraGe/PadGuard/releases/tag/v9.9.9 ]]>" + linkReal),
        "a fallback link inside CDATA is skipped");
    eq("v0.1.1", rt("<![CDATA[ x ]]]>" + real), "']]]>' closes CDATA at the first ']]>'");
    eq("v0.1.1", rt("<![CDATA[ a ] b ]]>" + real), "a single ']' inside CDATA is not the end");
    eq(null, rt("<![CDATA[ " + real), "an unclosed CDATA swallows the rest (no tag is invented)");
    final byte[] cdataPage = ("<![CDATA[ a > b " + fake + " ]]>" + real).getBytes(StandardCharsets.UTF_8);
    int badCdataCuts = 0;
    for (int cut = 1; cut < cdataPage.length; cut++) {
      if (!"v0.1.1".equals(AppUpdater.readHtmlTag(chunkedStream(cdataPage, cut), 65536))) badCdataCuts++;
    }
    check(badCdataCuts == 0, "CDATA skipping holds for every chunk boundary (bad=" + badCdataCuts + ")");

    // --- 3. DOCTYPE internal subsets and the fallback scan skipping declarations/PI/CDATA ---
    eq("v0.1.1", rt("<!DOCTYPE html SYSTEM \"/WaraGe/PadGuard/releases/tag/v9.9.9\">" + linkReal),
        "the fallback scan skips a DOCTYPE instead of reading the link inside it (v0.1.1 fix)");
    eq("v0.1.1", rt("<?php /WaraGe/PadGuard/releases/tag/v9.9.9 ?>" + linkReal),
        "the fallback scan skips a processing instruction");
    eq("v0.1.1", rt("<?x " + fake + " ?>" + real),
        "a canonical element inside a processing instruction is skipped");
    eq("v0.1.1", rt("<!DOCTYPE html [ <!ENTITY gt \"a\">" + fake + " ]>" + real),
        "a DOCTYPE internal subset is skipped as one declaration (link inside ]> ignored)");
    eq("v0.1.1", rt("<!DOCTYPE html [ <!ENTITY x \"a>b\"> ]>" + real),
        "a '>' inside a quoted value of the internal subset does not end the DOCTYPE");
    eq("v0.1.1", rt("<!DOCTYPE html [ <!ENTITY x \">\"> ]>" + linkReal),
        "a '>' inside an entity value does not expose the fallback scan to the subset");
    eq("v0.1.1", rt("<!x " + fake + " " + real),
        "a bogus <! declaration ends at its first '>' and then the real canonical is read");
    eq(null, rt("<!DOCTYPE html [ " + real), "an unclosed DOCTYPE subset swallows the rest");
    final byte[] doctypePage = ("<!DOCTYPE html [ <!ENTITY gt \"a\">" + fake + " ]>" + real).getBytes(StandardCharsets.UTF_8);
    int badDoctypeCuts = 0;
    for (int cut = 1; cut < doctypePage.length; cut++) {
      if (!"v0.1.1".equals(AppUpdater.readHtmlTag(chunkedStream(doctypePage, cut), 65536))) badDoctypeCuts++;
    }
    check(badDoctypeCuts == 0, "DOCTYPE skipping holds for every chunk boundary (bad=" + badDoctypeCuts + ")");

    // --- 4. linear time on hostile pages built from the new constructs ---
    StringBuilder empties = new StringBuilder(2_000_100);
    for (int i = 0; i < 400_000; i++) empties.append("<!-->");
    empties.append(real);
    byte[] emptiesBytes = empties.toString().getBytes(StandardCharsets.US_ASCII);
    long t0 = System.nanoTime();
    String emptiesGot = AppUpdater.readHtmlTag(new ByteArrayInputStream(emptiesBytes), 2 * 1024 * 1024);
    long emptiesMs = (System.nanoTime() - t0) / 1_000_000L;
    check("v0.1.1".equals(emptiesGot) && emptiesMs < 2000L,
        "400k empty comments (1.6 MB) are skipped in linear time and the link after them is read ("
            + emptiesMs + " ms)");
    StringBuilder bigCdata = new StringBuilder(2_000_100);
    bigCdata.append("<![CDATA[ ").append(repeat('c', 1_500_000)).append(" ]]>").append(real);
    byte[] bigCdataBytes = bigCdata.toString().getBytes(StandardCharsets.US_ASCII);
    long t1 = System.nanoTime();
    String bigCdataGot = AppUpdater.readHtmlTag(new ByteArrayInputStream(bigCdataBytes), 2 * 1024 * 1024);
    long bigCdataMs = (System.nanoTime() - t1) / 1_000_000L;
    check("v0.1.1".equals(bigCdataGot) && bigCdataMs < 2000L,
        "a 1.5 MB CDATA section is skipped in linear time (" + bigCdataMs + " ms)");
    StringBuilder markersNoTag = new StringBuilder(2_000_100);
    for (int i = 0; i < 60_000; i++) markersNoTag.append("x/WaraGe/PadGuard/releases/tag/");
    markersNoTag.append(real);
    byte[] markersBytes = markersNoTag.toString().getBytes(StandardCharsets.US_ASCII);
    long t2 = System.nanoTime();
    String markersGot = AppUpdater.readHtmlTag(new ByteArrayInputStream(markersBytes), 2 * 1024 * 1024);
    long markersMs = (System.nanoTime() - t2) / 1_000_000L;
    check("v0.1.1".equals(markersGot) && markersMs < 2000L,
        "60k empty tag markers without any '<' stay linear before the canonical link ("
            + markersMs + " ms)");

    // --- 5. source contract of the shared construct skipper ---
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    for (String needle : new String[] {
      "private static int skipComment(", "private static int skipDeclaration(",
      "private static int classifyConstruct(", "COMMENT_START_DASH",
      "private static final byte[] CDATA_OPEN", "private static final byte[] DOCTYPE_OPEN",
      "DECL_CDATA_2", "DECL_SUBSET", "int[] cs = {st[2]};"
    }) {
      check(updater.contains(needle), "AppUpdater v0.1.1 HTML skipper has: " + needle);
    }
  }

  /**
   * v0.1.2 audit: HTML5 {@code --!>} comment ending, prefix-scoped .part/.idsig cleanup, symbolic
   * links (apkFileIntact / verifySha256 / pruneUpdateDownloads / downloadToFile / UpdateFileProvider),
   * and the pending-install slot refusing links and damaged archives.
   */
  private static void v012Audit() throws Exception {
    String real = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.2\">";
    String fake = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">";
    String linkReal = "<a href=\"/WaraGe/PadGuard/releases/tag/v0.1.2\">x</a>";

    // --- 1. HTML5 comment end bang state: a comment ending with "--!>" closes (v0.1.2 fix) ---
    eq("v0.1.2", rt("<!-- a --!>" + real), "--!> closes the comment so the canonical after it is read");
    eq("v0.1.2", rt("<!-- a --!>" + linkReal), "--!> closes the comment for the fallback link scan too");
    eq("v0.1.2", rt("x<!-- y --!>z" + real), "--!> in the middle of the page closes the comment");
    eq("v0.1.2", rt("<!-- --!x -->" + real), "--! followed by another character stays in the comment until -->");
    eq("v0.1.2", rt("<!-- --!-->" + real), "--!- then --> still closes the comment");
    eq("v0.1.2", rt("<!-- a --!--!>" + real), "a second --!> closes the comment");
    eq(null, rt("<!--!>" + real), "<!--!> is not an empty comment (HTML5): the comment stays open");
    eq(null, rt("<!-- --!->" + real), "--!-> (dash after the bang) does not close the comment");
    eq(null, rt("<!-- --!" + real), "--! at the end of an unclosed comment swallows the rest");
    eq(null, rt("<!-- --! x" + real), "--! then text without --> stays open");
    // Every chunk boundary of the --!> pages (canonical and fallback).
    int badCuts = 0;
    for (String page : new String[] {"<!-- a --!>" + real, "x<!-- y --!>z" + linkReal,
        "<!-- --!-->" + real + fake, "<!-- --!>-->" + real}) {
      final byte[] pb = page.getBytes(StandardCharsets.UTF_8);
      for (int cut = 1; cut < pb.length; cut++) {
        String got = AppUpdater.readHtmlTag(chunkedStream(pb, cut), 65536);
        if (got == null || !got.startsWith("v0.1.")) badCuts++;
      }
    }
    check(badCuts == 0, "--!> comment ending holds for every chunk boundary (bad=" + badCuts + ")");
    // A page with many --!> comments stays linear.
    StringBuilder bangs = new StringBuilder(2_000_100);
    for (int i = 0; i < 200_000; i++) bangs.append("<!--a--!>");
    bangs.append(real);
    long tBang = System.nanoTime();
    String bangGot = AppUpdater.readHtmlTag(
        new ByteArrayInputStream(bangs.toString().getBytes(StandardCharsets.US_ASCII)), 2 * 1024 * 1024);
    long bangMs = (System.nanoTime() - tBang) / 1_000_000L;
    check("v0.1.2".equals(bangGot) && bangMs < 2000L,
        "200k --!> comments (1.8 MB) are skipped in linear time (" + bangMs + " ms)");

    // --- 2. pendingState with the intact flag ---
    eq(AppUpdater.PENDING_USE,
        AppUpdater.pendingState("PadGuard-0.1.3.apk", true, true, true, "0.1.2"),
        "valid + exists + intact + newer -> PENDING_USE");
    eq(AppUpdater.PENDING_CLEAR,
        AppUpdater.pendingState("PadGuard-0.1.3.apk", true, true, false, "0.1.2"),
        "a present but damaged pending APK -> PENDING_CLEAR");
    eq(AppUpdater.PENDING_CLEAR,
        AppUpdater.pendingState("PadGuard-0.1.3.apk", true, true, false, "0.1.0"),
        "a symlink/damaged file is cleared even when its version is newer");
    eq(AppUpdater.PENDING_NONE,
        AppUpdater.pendingState("", true, false, false, "0.1.2"),
        "no pending name stays PENDING_NONE whatever the flags say");

    // --- 3. apkFileIntact: a real ZIP is intact; empty/text/truncated/dir/link are not ---
    File root = new File(System.getProperty("java.io.tmpdir"), "padguard-v012-" + System.nanoTime());
    check(root.mkdirs() || root.isDirectory(), "scratch dir");
    File goodZip = new File(root, "PadGuard-0.1.2.apk");
    try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new FileOutputStream(goodZip))) {
      z.putNextEntry(new java.util.zip.ZipEntry("classes.dex"));
      z.write("dex-bytes".getBytes(StandardCharsets.US_ASCII));
      z.closeEntry();
    }
    check(AppUpdater.apkFileIntact(goodZip), "a real ZIP archive is intact");
    File emptyFile = new File(root, "empty.apk");
    writeText(emptyFile, "");
    check(!AppUpdater.apkFileIntact(emptyFile), "an empty file is not intact");
    File textFile = new File(root, "text.apk");
    writeText(textFile, repeat('x', 100));
    check(!AppUpdater.apkFileIntact(textFile), "a non-ZIP file is not intact");
    byte[] zipBytes = Files.readAllBytes(goodZip.toPath());
    File cutZip = new File(root, "cut.apk");
    Files.write(cutZip.toPath(), Arrays.copyOf(zipBytes, zipBytes.length / 2));
    check(!AppUpdater.apkFileIntact(cutZip), "a truncated ZIP (no EOCD) is not intact (" + zipBytes.length + " bytes)");
    check(!AppUpdater.apkFileIntact(root), "a directory is not intact");
    check(!AppUpdater.apkFileIntact(new File(root, "missing.apk")), "a missing file is not intact");
    check(!AppUpdater.apkFileIntact(null), "null is not intact");
    boolean linksWork = true;
    try {
      File linkToZip = new File(root, "link.apk");
      Files.createSymbolicLink(linkToZip.toPath(), goodZip.toPath());
      check(AppUpdater.isSymlink(linkToZip) && !AppUpdater.isSymlink(goodZip), "isSymlink tells a link from a real file");
      check(!AppUpdater.apkFileIntact(linkToZip), "a symbolic link to a real ZIP is not an intact update APK");
      // verifySha256 refuses a link even when the linked content matches the hash.
      String zipSha = AppUpdater.sha256Hex(zipBytes);
      check(AppUpdater.verifySha256(goodZip, zipSha), "the real ZIP passes verifySha256");
      check(!AppUpdater.verifySha256(linkToZip, zipSha), "a symbolic link is refused by verifySha256");

      // --- 4. pruneUpdateDownloads: PadGuard- prefix scope + links unlinked, targets untouched ---
      File dir = new File(root, "updates");
      check(dir.mkdirs() || dir.isDirectory(), "updates dir");
      File outside = new File(root, "outside.txt");
      writeText(outside, "KEEP-OUTSIDE");
      File keepApk = new File(dir, "PadGuard-0.1.2.apk");
      writeText(keepApk, "KEEP-APK");
      File oldApk = new File(dir, "PadGuard-0.1.0.apk");
      writeText(oldApk, "OLD-APK");
      File stalePart = new File(dir, "PadGuard-0.1.1.apk.part");
      writeText(stalePart, "OLD-PART");
      File otherPart = new File(dir, "notes.part");
      writeText(otherPart, "NOT-OURS-PART");
      File otherApkPart = new File(dir, "Other.apk.part");
      writeText(otherApkPart, "NOT-OURS-APK-PART");
      File orphanIdsig = new File(dir, "PadGuard-0.1.1.apk.idsig");
      writeText(orphanIdsig, "IDSIG");
      File otherIdsig = new File(dir, "Other.apk.idsig");
      writeText(otherIdsig, "OTHER-IDSIG");
      File linkApk = new File(dir, "PadGuard-0.0.9.apk");
      Files.createSymbolicLink(linkApk.toPath(), outside.toPath());
      File dangling = new File(dir, "PadGuard-0.0.8.apk.part");
      Files.createSymbolicLink(dangling.toPath(), new File(root, "does-not-exist").toPath());
      File subDir = new File(dir, "PadGuard-folder.apk");
      check(subDir.mkdirs() || subDir.isDirectory(), "a real directory named like an APK");
      int removed = AppUpdater.pruneUpdateDownloads(dir, "PadGuard-0.1.2.apk");
      check(removed == 5, "prune removes old apk + stale part + idsig + 2 links only (got " + removed + ")");
      check(keepApk.isFile() && "KEEP-APK".equals(readText(keepApk)), "the kept verified APK stays");
      check(!oldApk.exists() && !stalePart.exists() && !orphanIdsig.exists(), "PadGuard-* old apk/part/idsig removed");
      check(otherPart.isFile() && otherApkPart.isFile() && otherIdsig.isFile(),
          "files without the PadGuard- prefix are never deleted (notes.part, Other.apk.part, Other.apk.idsig)");
      check(!linkApk.exists() && outside.isFile() && "KEEP-OUTSIDE".equals(readText(outside)),
          "a PadGuard- link is unlinked and its target outside the cache is untouched");
      check(!dangling.exists(), "a dangling PadGuard- link is unlinked too");
      check(subDir.isDirectory(), "a real subdirectory is never touched");
      eq(1, AppUpdater.pruneUpdateDownloads(dir, null), "prune(dir, null) removes only the remaining PadGuard- APK");
      check(otherPart.isFile() && otherApkPart.isFile() && otherIdsig.isFile() && subDir.isDirectory(),
          "prune(dir, null) still leaves unrelated files and directories alone");
      eq(0, AppUpdater.pruneUpdateDownloads(null, null), "prune null dir -> 0");

      // --- 5. downloadToFile / verify: a link at .part or at dst is unlinked, never written through ---
      File outsideTarget = new File(root, "outside-target.bin");
      writeText(outsideTarget, "ORIGINAL-TARGET");
      File dst = new File(dir, "PadGuard-0.1.3.apk");
      File partLink = new File(dst.getAbsolutePath() + ".part");
      Files.createSymbolicLink(partLink.toPath(), outsideTarget.toPath());
      long n1 = AppUpdater.downloadToFile(
          new FakeHttp(200, new ByteArrayInputStream("NEW-APK".getBytes(StandardCharsets.UTF_8))), dst);
      check(n1 == 7 && dst.isFile() && !AppUpdater.isSymlink(dst) && "NEW-APK".equals(readText(dst)),
          "a symlink at the .part path is unlinked and replaced by the real download");
      check("ORIGINAL-TARGET".equals(readText(outsideTarget)),
          "the file behind the .part symlink is never truncated or written");
      check(!partLink.exists(), "no .part link is left behind after the rename");
      File dstLink = new File(dir, "PadGuard-0.1.4.apk");
      Files.createSymbolicLink(dstLink.toPath(), outsideTarget.toPath());
      long n2 = AppUpdater.downloadToFile(
          new FakeHttp(200, new ByteArrayInputStream("NEW-APK-2".getBytes(StandardCharsets.UTF_8))), dstLink);
      check(n2 == 9 && dstLink.isFile() && !AppUpdater.isSymlink(dstLink)
              && "NEW-APK-2".equals(readText(dstLink)),
          "a symlink at the destination is replaced by the verified download file");
      check("ORIGINAL-TARGET".equals(readText(outsideTarget)),
          "the destination link's target is never overwritten");
    } catch (UnsupportedOperationException | IOException e) {
      linksWork = false;
      System.out.println("note: symlink tests skipped (" + e + ")");
    }
    check(linksWork, "the filesystem supports symbolic links for the v0.1.2 audit");

    // --- 6. source contracts of the new guards ---
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    for (String needle : new String[] {
      "COMMENT_END_BANG", "static boolean isSymlink(File f)",
      "public static boolean apkFileIntact(File file)", "validEocdAt(",
      "private static int le16(", "private static long le32(",
      "boolean prefixed = n.startsWith(APK_PREFIX);", "APK_SUFFIX + \".part\"",
      "APK_SUFFIX + \".idsig\"", "if (file == null || !isRegularNoFollow(file) || expectedHex == null)",
      "if (existsNoFollow(part)) {",
      "if (isSymlink(dst) && !dst.delete() && isSymlink(dst))",
      "BasicFileAttributes before = regularNoFollow(file);"
    }) {
      check(updater.contains(needle), "AppUpdater v0.1.2 guard has: " + needle);
    }
    String provider = read("src/dev/warage/padguard/UpdateFileProvider.java");
    check(provider.contains("if (AppUpdater.isSymlink(file)) return null;"),
        "UpdateFileProvider refuses a symbolic link inside cache/updates");
    String mainSrc = read("src/dev/warage/padguard/MainActivity.java");
    check(mainSrc.contains("boolean intact = pendingFile != null && AppUpdater.apkFileIntact(pendingFile);")
            && mainSrc.contains("AppUpdater.pendingState(pendingName, safeName, exists, intact, versionLabel())")
            && mainSrc.contains("if (!AppUpdater.apkFileIntact(apk)) {")
            && mainSrc.contains("!UpdateFileProvider.safeApkName(rel.apkName)")
            && mainSrc.contains("pendingFile.delete();"),
        "MainActivity checks intact on pending load/install, validates the release asset name and clears damaged pending files");
  }

  /**
   * v0.1.3 audit: HTML5 comment/CDATA/DOCTYPE boundaries re-verified as a mixed matrix at every
   * chunk boundary, stalled response streams (0-byte reads) refused in readHtmlTag and
   * downloadToFile, a symbolic link at the updates directory itself refused by
   * downloadToFile / pruneUpdateDownloads / pruneOrphanParts / UpdateFileProvider / MainActivity,
   * and orphaned partial downloads cleaned only past the six-hour boundary.
   */
  private static void v013Audit() throws Exception {
    String real = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.3\">";
    String fake = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">";
    String linkReal = "<a href=\"/WaraGe/PadGuard/releases/tag/v0.1.3\">x</a>";

    // --- 1. HTML5 construct boundaries re-verified as a mixed matrix at every chunk boundary ---
    assertEqualsHtml("v0.1.3", "<!-- a --!>" + real, "--!> closes the comment before the link");
    assertEqualsHtml("v0.1.3",
        "<!--><!---><!-- x --!><![CDATA[ a > " + fake + " ]]><!doctype html [ <!ENTITY x \"a]>\"> "
            + fake + " ]>" + real,
        "empty comments + --!> + CDATA + lowercase DOCTYPE subset all skip to the real canonical link");
    assertEqualsHtml("v0.1.3", "<!-- a --!><![CDATA[ " + fake + " ]]]>" + real,
        "--!> followed by a CDATA section ending ]]]> still finds the real link");
    assertEqualsHtml("v0.1.3", "<!doctype html [ <!ENTITY x \"] >\"> " + fake + " ]>" + real,
        "a ] and > inside a quoted DOCTYPE subset value do not end the subset");
    assertEqualsHtml("v0.1.3", "<!-- <!--> -->" + real,
        "a nested-looking <!--> closes the comment (HTML5 nested-comment error path)");
    assertEqualsHtml("v0.1.3", "<!-- <!-- -->" + real,
        "a nested-looking <!-- ... --> closes at the first -->");
    assertEqualsHtml("v0.1.3",
        "<!--><!---><!-- x --!><![CDATA[ /WaraGe/PadGuard/releases/tag/v9.9.9 ]]><!DOCTYPE html [ <!ENTITY x \"a>b\"> /WaraGe/PadGuard/releases/tag/v9.9.9 ]>"
            + linkReal,
        "the fallback scan skips the whole construct mix before the real link");
    assertEqualsHtml(null, "<!-- x --!->" + real, "--!-> stays open (HTML5) and hides the link");
    assertEqualsHtml(null, "<!--!>" + real, "<!--!> stays open (HTML5) and hides the link");
    assertEqualsHtml(null, "<![CDATA[ " + real, "an unclosed CDATA hides the link");
    assertEqualsHtml(null, "<!DOCTYPE html [ " + real, "an unclosed DOCTYPE subset hides the link");
    String[] matrix = {
      "<!--><!---><!-- x --!><![CDATA[ a > " + fake + " ]]><!doctype html [ <!ENTITY x \"a]>\"> "
          + fake + " ]>" + real,
      "<!-- a --!><![CDATA[ " + fake + " ]]]>" + real,
      "<!doctype html [ <!ENTITY x \"] >\"> " + fake + " ]>" + real,
      "<!-- <!-- -->" + real,
      "<!--><!---><![CDATA[ /WaraGe/PadGuard/releases/tag/v9.9.9 ]]>" + linkReal
    };
    int badMatrixCuts = 0;
    for (String page : matrix) {
      final byte[] pb = page.getBytes(StandardCharsets.UTF_8);
      for (int cut = 1; cut < pb.length; cut++) {
        if (!"v0.1.3".equals(AppUpdater.readHtmlTag(chunkedStream(pb, cut), 65536))) badMatrixCuts++;
      }
    }
    check(badMatrixCuts == 0, "the mixed construct matrix holds for every chunk boundary (bad=" + badMatrixCuts + ")");
    String[] swallow = {"<!-- x --!->" + real, "<!--!>" + real, "<![CDATA[ " + real, "<!DOCTYPE html [ " + real};
    int badSwallowCuts = 0;
    for (String page : swallow) {
      final byte[] pb = page.getBytes(StandardCharsets.UTF_8);
      for (int cut = 1; cut < pb.length; cut++) {
        if (AppUpdater.readHtmlTag(chunkedStream(pb, cut), 65536) != null) badSwallowCuts++;
      }
    }
    check(badSwallowCuts == 0, "unclosed constructs still swallow the link at every chunk boundary (bad=" + badSwallowCuts + ")");

    // --- 2. stalled response streams: consecutive 0-byte reads are refused, not looped on ---
    eq(64, AppUpdater.MAX_ZERO_READS, "MAX_ZERO_READS is 64");
    final byte[] realBytes = real.getBytes(StandardCharsets.UTF_8);
    final int[] zeros = new int[] {0};
    InputStream stalledPage = new InputStream() {
      @Override public int read() { zeros[0]++; return zeros[0] > 500 ? -1 : 0; }
      @Override public int read(byte[] b, int off, int len) { zeros[0]++; return zeros[0] > 500 ? -1 : 0; }
    };
    boolean pageStalled = false;
    try {
      AppUpdater.readHtmlTag(stalledPage, 65536);
    } catch (IOException e) {
      pageStalled = "response stalled".equals(e.getMessage());
    }
    check(pageStalled && zeros[0] <= AppUpdater.MAX_ZERO_READS + 1,
        "readHtmlTag refuses a stream that keeps answering 0 with response stalled (" + zeros[0] + " reads)");
    final int[] hiccupStage = new int[] {0};
    InputStream hiccupPage = new InputStream() {
      @Override public int read() { return -1; }
      @Override public int read(byte[] b, int off, int len) {
        if (hiccupStage[0] < 2) { hiccupStage[0]++; return 0; }
        if (hiccupStage[0] == 2) {
          hiccupStage[0] = 3;
          int n = Math.min(len, realBytes.length);
          System.arraycopy(realBytes, 0, b, off, n);
          return n;
        }
        return -1;
      }
    };
    check("v0.1.3".equals(AppUpdater.readHtmlTag(hiccupPage, 65536)),
        "two empty reads followed by the page still read the tag");

    File root = new File(System.getProperty("java.io.tmpdir"), "padguard-v013-" + System.nanoTime());
    check(root.mkdirs() || root.isDirectory(), "scratch dir");
    File dir = new File(root, "updates");
    check(dir.mkdirs() || dir.isDirectory(), "updates dir");
    final int[] dlZeros = new int[] {0};
    InputStream stalledBody = new InputStream() {
      @Override public int read() { dlZeros[0]++; return dlZeros[0] > 500 ? -1 : 0; }
      @Override public int read(byte[] b, int off, int len) { dlZeros[0]++; return dlZeros[0] > 500 ? -1 : 0; }
    };
    File stalledDst = new File(dir, "PadGuard-0.1.3.apk");
    boolean dlStalled = false;
    try {
      AppUpdater.downloadToFile(new FakeHttp(200, stalledBody), stalledDst);
    } catch (IOException e) {
      dlStalled = "download stalled".equals(e.getMessage());
    }
    check(dlStalled && dlZeros[0] <= AppUpdater.MAX_ZERO_READS + 1,
        "downloadToFile refuses a stream that keeps answering 0 with download stalled (" + dlZeros[0] + " reads)");
    check(!stalledDst.exists() && !new File(stalledDst.getAbsolutePath() + ".part").exists(),
        "a stalled download leaves neither the APK nor a .part file behind");

    // --- 3. symlink at the updates directory itself refuses writes, listing and deletion ---
    check(AppUpdater.updatesDirSafe(dir) && !AppUpdater.updatesDirSafe(null), "updatesDirSafe: real dir true, null false");
    File plainFile = new File(root, "plain.txt");
    writeText(plainFile, "x");
    check(!AppUpdater.updatesDirSafe(plainFile), "updatesDirSafe: a plain file is not an updates dir");
    boolean linksWork = true;
    try {
      File outsideDir = new File(root, "outside-dir");
      check(outsideDir.mkdirs() || outsideDir.isDirectory(), "outside dir");
      File outsidePart = new File(outsideDir, "PadGuard-0.1.2.apk.part");
      writeText(outsidePart, "TARGET-PART");
      check(outsidePart.setLastModified(1000L), "old mtime on the outside part");
      File dirLink = new File(root, "updates-link");
      Files.createSymbolicLink(dirLink.toPath(), outsideDir.toPath());
      check(AppUpdater.isSymlink(dirLink) && !AppUpdater.updatesDirSafe(dirLink),
          "updatesDirSafe refuses a symbolic link at the updates directory");
      File linkedDst = new File(dirLink, "PadGuard-0.1.3.apk");
      boolean unsafeDir = false;
      try {
        AppUpdater.downloadToFile(
            new FakeHttp(200, new ByteArrayInputStream("NEW-APK".getBytes(StandardCharsets.UTF_8))), linkedDst);
      } catch (IOException e) {
        unsafeDir = "unsafe updates dir".equals(e.getMessage());
      }
      String[] afterDl = outsideDir.list();
      check(unsafeDir && afterDl != null && afterDl.length == 1 && "TARGET-PART".equals(readText(outsidePart)),
          "downloadToFile refuses a symlinked updates dir and leaves the target directory untouched");
      eq(0, AppUpdater.pruneUpdateDownloads(dirLink, null),
          "pruneUpdateDownloads never lists or deletes through a symlinked updates dir");
      eq(0, AppUpdater.pruneOrphanParts(dirLink, 10000L, 1L),
          "pruneOrphanParts never lists or deletes through a symlinked updates dir");
      check(outsidePart.isFile() && "TARGET-PART".equals(readText(outsidePart)),
          "the files behind the symlinked updates dir stay untouched");
    } catch (UnsupportedOperationException | IOException e) {
      linksWork = false;
      System.out.println("note: symlink dir tests skipped (" + e + ")");
    }
    check(linksWork, "the filesystem supports symbolic links for the v0.1.3 audit");

    // --- 4. orphaned .part cleanup: only PadGuard-*.apk.part older than six hours ---
    eq(6L * 60L * 60L * 1000L, AppUpdater.ORPHAN_PART_MAX_AGE_MS, "orphan threshold is six hours");
    long now = 10_000_000_000L;
    long max = AppUpdater.ORPHAN_PART_MAX_AGE_MS;
    check(!AppUpdater.isOrphanPartStale(now - max, now, max), "exactly six hours old is kept (boundary)");
    check(AppUpdater.isOrphanPartStale(now - max - 1L, now, max), "six hours + 1 ms is stale");
    check(!AppUpdater.isOrphanPartStale(now, now, max), "a fresh part is kept");
    check(!AppUpdater.isOrphanPartStale(now + 60_000L, now, max), "a future mtime is kept");
    check(!AppUpdater.isOrphanPartStale(0L, now, max), "an unknown mtime is not deleted");
    check(!AppUpdater.isOrphanPartStale(now - max - 1L, now, -1L), "a negative max age disables the cleanup");
    File orphanDir = new File(root, "orphans");
    check(orphanDir.mkdirs() || orphanDir.isDirectory(), "orphan dir");
    File boundary = new File(orphanDir, "PadGuard-0.1.2.apk.part");
    writeText(boundary, "BOUNDARY");
    check(boundary.setLastModified(now - max), "set boundary mtime");
    File stale = new File(orphanDir, "PadGuard-0.1.1.apk.part");
    writeText(stale, "STALE");
    check(stale.setLastModified(now - max - 1000L), "set stale mtime");
    File fresh = new File(orphanDir, "PadGuard-0.1.3.apk.part");
    writeText(fresh, "FRESH");
    check(fresh.setLastModified(now - 60_000L), "set fresh mtime");
    File future = new File(orphanDir, "PadGuard-0.1.4.apk.part");
    writeText(future, "FUTURE");
    check(future.setLastModified(now + 60_000L), "set future mtime");
    File notesPart = new File(orphanDir, "notes.part");
    writeText(notesPart, "NOT-OURS");
    check(notesPart.setLastModified(now - max - 5000L), "set notes.part mtime");
    File otherApkPart = new File(orphanDir, "Other.apk.part");
    writeText(otherApkPart, "OTHER");
    check(otherApkPart.setLastModified(now - max - 5000L), "set Other.apk.part mtime");
    File completeApk = new File(orphanDir, "PadGuard-0.1.0.apk");
    writeText(completeApk, "COMPLETE");
    check(completeApk.setLastModified(now - max - 5000L), "set complete apk mtime");
    File orphanSub = new File(orphanDir, "PadGuard-folder.apk.part");
    check(orphanSub.mkdirs() || orphanSub.isDirectory(), "real directory with a .part-like name");
    boolean linkPartUnlinked = true;
    File outsideTarget = new File(root, "outside-target.bin");
    writeText(outsideTarget, "KEEP-TARGET");
    try {
      Files.createSymbolicLink(new File(orphanDir, "PadGuard-0.0.9.apk.part").toPath(), outsideTarget.toPath());
    } catch (UnsupportedOperationException | IOException e) {
      linkPartUnlinked = false;
    }
    eq(linksWork && linkPartUnlinked ? 2 : 1, AppUpdater.pruneOrphanParts(orphanDir, now, max),
        "pruneOrphanParts removes the stale part (and a PadGuard- .part link) only");
    check(!stale.exists() && !new File(orphanDir, "PadGuard-0.0.9.apk.part").exists(), "stale part and part link removed");
    check(boundary.isFile() && fresh.isFile() && future.isFile() && completeApk.isFile(),
        "boundary, fresh, future and complete PadGuard files are kept");
    check(notesPart.isFile() && otherApkPart.isFile() && orphanSub.isDirectory(),
        "unrelated .part files and real directories are never touched");
    check(outsideTarget.isFile() && "KEEP-TARGET".equals(readText(outsideTarget)),
        "the target behind a PadGuard- .part link is untouched");
    eq(0, AppUpdater.pruneOrphanParts(orphanDir, now, max), "a second orphan prune removes nothing");
    eq(0, AppUpdater.pruneOrphanParts(null, now, max), "pruneOrphanParts(null) -> 0");
    eq(0, AppUpdater.pruneOrphanParts(new File(root, "missing-dir"), now, max), "pruneOrphanParts(missing) -> 0");

    // --- 5. source contracts of the v0.1.3 guards ---
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    for (String needle : new String[] {
      "public static final int MAX_ZERO_READS = 64;", "throw new IOException(\"response stalled\")",
      "throw new IOException(\"download stalled\")", "throw new IOException(\"unsafe updates dir\")",
      "public static boolean updatesDirSafe(File dir)",
      "public static int pruneOrphanParts(File dir, long nowMs, long maxAgeMs)",
      "public static boolean isOrphanPartStale(long lastModifiedMs, long nowMs, long maxAgeMs)",
      "public static final long ORPHAN_PART_MAX_AGE_MS = 6L * 60L * 60L * 1000L;",
      "if (dir == null || isSymlink(dir) || !dir.isDirectory()) return 0;",
      "if (dir == null || isSymlink(dir) || !dir.isDirectory() || maxAgeMs < 0) return 0;"
    }) {
      check(updater.contains(needle), "AppUpdater v0.1.3 guard has: " + needle);
    }
    String provider = read("src/dev/warage/padguard/UpdateFileProvider.java");
    int dirLine = provider.indexOf("if (AppUpdater.isSymlink(dir)) return null;");
    check(dirLine > provider.indexOf("File dir = new File(c.getCacheDir(), DIR);")
            && dirLine < provider.indexOf("String dirPath = dir.getCanonicalPath()"),
        "UpdateFileProvider refuses a symlinked cache/updates dir before the canonical check");
    String mainSrc = read("src/dev/warage/padguard/MainActivity.java");
    for (String needle : new String[] {
      "boolean updatesDirSafe = !AppUpdater.isSymlink(updatesDir);",
      "AppUpdater.pruneOrphanParts(\n          updatesDir, System.currentTimeMillis(), AppUpdater.ORPHAN_PART_MAX_AGE_MS);",
      "if (AppUpdater.isSymlink(dir)) {\n              throw new IOException(\"unsafe updates dir\");",
      "if (AppUpdater.isSymlink(apk.getParentFile())) {"
    }) {
      check(mainSrc.contains(needle), "MainActivity v0.1.3 updates-dir guard has: " + needle);
    }
  }

  /**
   * v0.1.4 audit: the strict sha256 text parser splits CR / U+2028 / U+2029 lines and rejects
   * full-width spaces, NUL and invisible filename characters; the HTML5 comment/CDATA/DOCTYPE
   * boundary matrix is re-run at every chunk boundary; the User-Agent carries 0.1.4.
   */
  private static void v014Audit() throws Exception {
    String h = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    // --- 1. line separators: LF, CR, CRLF, U+2028 (LINE SEPARATOR), U+2029 (PARAGRAPH SEPARATOR) ---
    eq(h, AppUpdater.parseSha256File(h + "\rsecond"), "lone CR ends the first line");
    eq(h, AppUpdater.parseSha256File(h + "\r\nsecond"), "CRLF ends the first line");
    eq(h, AppUpdater.parseSha256File(h + "\n" + h), "second line ignored as before");
    eq(h, AppUpdater.parseSha256File(h + "\u2028second"), "U+2028 ends the first line");
    eq(h, AppUpdater.parseSha256File(h + "\u2029second"), "U+2029 ends the first line");
    eq(h, AppUpdater.parseSha256File(h + "  PadGuard-0.1.4.apk\u2028second line"),
        "a filename after two spaces followed by U+2028 is still a clean first line");
    eq(h, AppUpdater.parseSha256File(h + " *PadGuard-0.1.4.apk\u2029x"), "binary-mode star filename + U+2029 line end");
    eq(h, AppUpdater.parseSha256File("sha256:" + h + "\u2028extra"), "sha256: digest followed by U+2028");
    eq(h, AppUpdater.parseSha256File(h + "  \u2028filename"), "trailing blanks before U+2028 are trimmed");
    check(AppUpdater.parseSha256File("\u2028" + h) == null, "a leading U+2028 leaves an empty first line (rejected)");
    check(AppUpdater.parseSha256File("\u2029" + h) == null, "a leading U+2029 leaves an empty first line (rejected)");
    check(AppUpdater.parseSha256File("\r" + h) == null, "a leading CR leaves an empty first line (rejected)");

    // --- 2. full-width space (U+3000), NBSP and NUL are never blank for this format ---
    check(AppUpdater.parseSha256File("\u3000" + h) == null, "full-width space before the hash is rejected");
    check(AppUpdater.parseSha256File(h + "\u3000") == null, "full-width space after the hash is rejected");
    check(AppUpdater.parseSha256File(h + "\u3000PadGuard.apk") == null, "full-width space as separator is rejected");
    check(AppUpdater.parseSha256File(h + " \u3000PadGuard.apk") == null, "full-width space in the filename is rejected");
    check(AppUpdater.parseSha256File(h + "\u00A0  PadGuard.apk") == null, "NBSP as separator is rejected");
    check(AppUpdater.parseSha256File("\u0000" + h) == null, "NUL before the hash is rejected");
    check(AppUpdater.parseSha256File(h + "\u0000") == null, "NUL right after the hash is rejected");
    check(AppUpdater.parseSha256File(h + "\u0000 PadGuard.apk") == null, "NUL as separator is rejected");
    check(AppUpdater.parseSha256File(h + "  PadGuard\u0000.apk") == null, "NUL inside the filename is rejected");

    // --- 3. invisible filename characters are rejected (U+2028/U+2029 end the line before the name) ---
    for (char bad : new char[] {'\u0085', '\u3000', '\uFEFF'}) {
      check(AppUpdater.parseSha256File(h + "  PadGuard" + bad + ".apk") == null,
          "filename with invisible char U+" + Integer.toHexString(bad) + " is rejected");
    }
    eq(h, AppUpdater.parseSha256File(h + "  PadGuard-0.1.4.apk\u2028.apk"),
        "U+2028 ends the line first, so the clean name before it is kept");
    check(AppUpdater.parseSha256File(h + "  PadGuard\t.apk") == null, "a tab inside the filename is a control character and rejected");
    eq(h, AppUpdater.parseSha256File("\uFEFF" + h + "  PadGuard-0.1.4.apk"), "leading BOM is still ignored");

    // --- 4. HTML5 boundary matrix re-checked at every chunk boundary (v0.1.4) ---
    String real = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.4\">";
    String fake = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">";
    String linkReal = "<a href=\"/WaraGe/PadGuard/releases/tag/v0.1.4\">x</a>";
    String[] pages = {
      "<!-- c1 --!><!--><!--->" + real,
      "<!--><!---><!-- x --!><![CDATA[ a > " + fake + " ]]]><!DOCTYPE html [ <!ENTITY e \"a]>\"> " + fake + " ]>" + real,
      "<!doctype HTML [ <!ELEMENT x (#PCDATA) > " + fake + " ]>" + real,
      "<!-- <!--> -->" + real,
      "<!-- <!-- -->" + real,
      "<!--><!---><![CDATA[ /WaraGe/PadGuard/releases/tag/v9.9.9 ]]>" + linkReal
    };
    int badCuts = 0;
    for (String page : pages) {
      final byte[] pb = page.getBytes(StandardCharsets.UTF_8);
      for (int cut = 1; cut < pb.length; cut++) {
        if (!"v0.1.4".equals(AppUpdater.readHtmlTag(chunkedStream(pb, cut), 65536))) badCuts++;
      }
    }
    check(badCuts == 0, "HTML5 --!>/empty-comment/CDATA/DOCTYPE matrix holds at every chunk boundary (bad=" + badCuts + ")");
    String[] swallow = {"<!--!>" + real, "<!-- x --!->" + real, "<![CDATA[ " + real, "<!DOCTYPE html [ " + real};
    int badSwallow = 0;
    for (String page : swallow) {
      final byte[] pb = page.getBytes(StandardCharsets.UTF_8);
      for (int cut = 1; cut < pb.length; cut++) {
        if (AppUpdater.readHtmlTag(chunkedStream(pb, cut), 65536) != null) badSwallow++;
      }
    }
    check(badSwallow == 0, "unclosed constructs still swallow the link at every chunk boundary (bad=" + badSwallow + ")");
    assertEqualsHtml("v0.1.4", "<!DOCTYPE html [ <!ENTITY x \"a]>b\"> " + fake + " ]>" + real,
        "a quoted > inside a DOCTYPE subset stays inside the subset");
    assertEqualsHtml(null, "<![CDATA[ " + real + " ]]", "CDATA needs the full ]]> to end (a lone ]] hides the link)");

    // --- 5. source contracts ---
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("public static final String USER_AGENT = \"PadGuard/1.0.1\";"), "User-Agent is PadGuard/1.0.1");
    check(updater.contains("private static boolean isShaLineBreak(char c)")
            && updater.contains("c == '\\n' || c == '\\r' || c == '\\u2028' || c == '\\u2029'")
            && updater.contains("if (ch <= 0x1F || (ch >= 0x7F && ch <= 0x9F)) return null;")
            && updater.contains("if (ch == '\\u2028' || ch == '\\u2029' || ch == '\\u3000' || ch == '\\uFEFF') {"),
        "parseSha256File uses the shared line-break helper and rejects control/invisible filename characters (v0.1.5 widened to C1)");
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is bumped to versionCode 23 / versionName 0.1.13");
  }

  /**
   * v0.1.5 audit: the HTML5 attribute state machine (attrStep) reads quoted / unquoted / value-less
   * attributes without a stray quote desynchronising the element scan, parseSha256File tolerates
   * repeated BOMs but rejects every control character inside the first line, and the cached update
   * files are opened with LinkOption.NOFOLLOW_LINKS (TOCTOU-safe). Re-checks isSymlink,
   * updatesDirSafe and the six-hour orphan .part boundary.
   */
  private static void v015Audit() throws Exception {
    // --- 1. HTML5 attribute state machine (attrStep) ---
    String h = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    assertEqualsHtml("v0.1.5",
        "<link rel=canonical data-x=a\"b href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "a quote inside an unquoted value is data, not a quote opener (the element still ends at its '>')");
    assertEqualsHtml("v0.1.5",
        "<link rel=alternate data-x=a\"b href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\"><meta property=\"og:url\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "the same stray quote cannot hide a later canonical element either");
    assertEqualsHtml("v0.1.5", "<link rel='canonical' href='/WaraGe/PadGuard/releases/tag/v0.1.5'>",
        "single-quoted rel and href are read as attributes");
    assertEqualsHtml("v0.1.5", "<link rel = \"canonical\" href = \"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "whitespace around '=' and a quote right after '=' still open the quoted value");
    assertEqualsHtml("v0.1.5", "<link rel= 'canonical' href= '/WaraGe/PadGuard/releases/tag/v0.1.5'>",
        "single-quoted value after '=' + whitespace");
    assertEqualsHtml("v0.1.5", "<link rel=\"canonical\"href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "a closed quote ends the value; the next attribute starts immediately (no space needed)");
    assertEqualsHtml("v0.1.5", "<link rel=\"canonical\"\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "a quote after a closed quote never re-opens a value");
    assertEqualsHtml("v0.1.5", "<link rel=\"canonical\" title=\"a>b\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "'>' inside a quoted value still stays inside it");
    assertEqualsHtml("v0.1.5", "<link rel=canonical href=/WaraGe/PadGuard/releases/tag/v0.1.5>",
        "unquoted values run to whitespace / '>'");
    assertEqualsHtml("v0.1.5", "<link data-x rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "a value-less attribute before rel is skipped cleanly");
    assertEqualsHtml("v0.1.5",
        "<link rel href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\"><link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "a value-less rel (empty string, HTML5) is not canonical; the next element's rel is");
    assertEqualsHtml("v0.1.5",
        "<link rel=\"nofollow\" rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\"><meta property=\"og:url\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "a duplicate rel keeps its first occurrence (HTML5 drops later duplicates), so og:url wins");
    assertEqualsHtml("v0.1.5",
        "<link =rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\"><meta property=\"og:url\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "an attribute name starting with '=' (HTML5 parse error) never equals rel");
    assertEqualsHtml("v0.1.5", "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\"/>",
        "a self-closing slash before '>' does not break the element");
    assertEqualsHtml("v0.1.5", "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\" />",
        "a spaced self-closing slash before '>' does not break the element");
    assertEqualsHtml("v0.1.5", "<meta property = 'og:url' content = '/WaraGe/PadGuard/releases/tag/v0.1.5'>",
        "meta og:url with single quotes and spaced '='");
    assertEqualsHtml("v0.1.5",
        "<link rel=\"canonical\" title=\"href='/WaraGe/PadGuard/releases/tag/v9.9.9'\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
        "a release-tag URL inside another attribute's value is not this element's href");
    assertEqualsHtml("v0.1.5", "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\"",
        "an element without its closing '>' never becomes the canonical element (the fallback link scan answers)");
    assertEqualsHtml("v9.9.9",
        "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\"><a href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">x</a>",
        "a complete canonical element still takes priority over a later fallback link");

    // every chunk boundary of the tricky attribute pages
    String[] attrPages = {
      "<link rel=canonical data-x=a\"b href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
      "<link rel=\"canonical\"href=\"/WaraGe/PadGuard/releases/tag/v0.1.5\">",
      "<link rel = 'canonical' href = '/WaraGe/PadGuard/releases/tag/v0.1.5'>",
      "<link rel=canonical title='a\"b' href=/WaraGe/PadGuard/releases/tag/v0.1.5>"
    };
    int badAttrCuts = 0;
    for (String page : attrPages) {
      final byte[] pb = page.getBytes(StandardCharsets.UTF_8);
      for (int cut = 1; cut < pb.length; cut++) {
        if (!"v0.1.5".equals(AppUpdater.readHtmlTag(chunkedStream(pb, cut), 65536))) badAttrCuts++;
      }
    }
    check(badAttrCuts == 0, "the attribute state machine holds at every chunk boundary (bad=" + badAttrCuts + ")");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("private static int attrStep(int state, int c)")
            && updater.contains("private static final int ATTR_TAG_END = 9;")
            && updater.contains("private static final int ATTR_TAG_NAME = 10;")
            && updater.contains("int attrState = ATTR_TAG_NAME;")
            && updater.contains("int next = attrState == ATTR_TAG_NAME ? tagNameStep(c) : attrStep(attrState, c);")
            && updater.contains("state = attrStep(ATTR_BEFORE_NAME, c); // ATTR_NAME")
            && updater.contains("attrStep(ATTR_VALUE_UNQUOTED, data[j] & 0xff) == ATTR_VALUE_UNQUOTED")
            && updater.contains("return c == '\"' ? ATTR_AFTER_VALUE : ATTR_VALUE_DQ;")
            && updater.contains("if (c == '\"') return ATTR_VALUE_DQ;"),
        "element end + attribute values both use the shared attrStep HTML5 state machine (v0.1.8 adds the tag-name state)");
    check(!updater.contains("int quote = 0;\n      for (int i = lt + 1; i < limit; i++)"),
        "the old naive quote scanner is gone from the canonical element scan");

    // --- 2. parseSha256File: repeated BOMs tolerated, in-line controls rejected ---
    eq(h, AppUpdater.parseSha256File("\uFEFF\uFEFF" + h), "two leading BOMs are tolerated");
    eq(h, AppUpdater.parseSha256File("\uFEFF\uFEFF\uFEFF" + h + "  PadGuard-0.1.5.apk"),
        "three BOMs + filename still yield the digest");
    eq(h, AppUpdater.parseSha256File("\uFEFF \uFEFF\t" + h), "BOMs mixed with leading blanks are tolerated");
    eq(h, AppUpdater.parseSha256File("\uFEFF\uFEFFsha256:" + h), "repeated BOMs before sha256: digest");
    check(AppUpdater.parseSha256File(h + "\uFEFF") == null, "a BOM after the hash is not a separator");
    check(AppUpdater.parseSha256File(h + " \uFEFFPadGuard.apk") == null, "a BOM inside the filename is rejected");
    for (char bad : new char[] {'\u0001', '\u0007', '\u000B', '\u001F', '\u007F', '\u0080', '\u0085', '\u009F'}) {
      check(AppUpdater.parseSha256File(h + "  Pad" + bad + "Guard.apk") == null,
          "in-line control U+" + Integer.toHexString(bad) + " in the filename is rejected");
      check(AppUpdater.parseSha256File(h + bad + " PadGuard.apk") == null,
          "in-line control U+" + Integer.toHexString(bad) + " as separator is rejected");
      check(AppUpdater.parseSha256File(bad + h) == null,
          "leading control U+" + Integer.toHexString(bad) + " is not skipped as blank");
    }
    check(AppUpdater.parseSha256File("sha256:" + h + "\u0085x") == null,
        "C1 control after a sha256: digest is not a clean line end (not a line break)");
    eq(h, AppUpdater.parseSha256File(h + "  Pad\u2028Guard.apk"),
        "U+2028 ends the first line before the rest (clean name kept)");
    eq(h, AppUpdater.parseSha256File(h + "\u2029 PadGuard.apk"),
        "U+2029 ends the first line right after the digest");
    eq(h, AppUpdater.parseSha256File(h + "\tPadGuard.apk\u2029"),
        "tab separator + U+2029 line end");
    check(AppUpdater.parseSha256File("\uFEFF\u2028" + h) == null,
        "BOM then U+2028 leaves an empty first line (rejected)");
    check(AppUpdater.parseSha256File(h + "  PadGuard.apk\u3000") == null,
        "full-width space in the filename is still rejected");

    // --- 3. NOFOLLOW_LINKS opens (TOCTOU defense) ---
    File root = new File(System.getProperty("java.io.tmpdir"), "padguard-v015-" + System.nanoTime());
    check(root.mkdirs() || root.isDirectory(), "scratch dir");
    File real = new File(root, "real.bin");
    writeText(real, "v015-content");
    String realSha = AppUpdater.sha256Hex(real);
    boolean linksWork = true;
    File link = new File(root, "link.apk");
    try {
      Files.createSymbolicLink(link.toPath(), real.toPath());
    } catch (UnsupportedOperationException | IOException e) {
      linksWork = false;
    }
    check(linksWork, "the filesystem supports symbolic links for the v0.1.5 audit");
    if (linksWork) {
      boolean refusedByOpen = false;
      try {
        AppUpdater.sha256Hex(link);
      } catch (IOException e) {
        refusedByOpen = true;
      }
      check(refusedByOpen, "sha256Hex opens with NOFOLLOW_LINKS: a symlink fails the open itself (no hash of the target)");
      check(realSha.equals(AppUpdater.sha256Hex(real)), "a regular file still hashes normally");
      check(!AppUpdater.verifySha256(link, realSha), "verifySha256 never accepts a symlink");
      check(!AppUpdater.apkFileIntact(link), "apkFileIntact never accepts a symlink");
      File dirLink = new File(root, "updates-link");
      try {
        Files.createSymbolicLink(dirLink.toPath(), root.toPath());
      } catch (UnsupportedOperationException | IOException ignored) {
      }
      check(!AppUpdater.updatesDirSafe(dirLink), "updatesDirSafe still refuses a symlinked updates directory");
      // downloadToFile replaces a symlink planted at dst/.part (the link itself, never its target)
      File dstLink = new File(root, "PadGuard-0.1.5.apk");
      try {
        Files.createSymbolicLink(dstLink.toPath(), real.toPath());
      } catch (UnsupportedOperationException | IOException ignored) {
      }
      File partLink = new File(root, "PadGuard-0.1.5.apk.part");
      try {
        Files.createSymbolicLink(partLink.toPath(), real.toPath());
      } catch (UnsupportedOperationException | IOException ignored) {
      }
      AppUpdater.downloadToFile(
          new FakeHttp(200, new ByteArrayInputStream("NEW-APK".getBytes(StandardCharsets.UTF_8))), dstLink);
      check(!AppUpdater.isSymlink(dstLink) && "NEW-APK".equals(readText(dstLink)),
          "downloadToFile unlinks a symlink at dst and writes the real file");
      check("v015-content".equals(readText(real)),
          "the link targets are untouched by the download (NOFOLLOW write open)");
    }
    check(updater.contains("private static FileChannel openReadNoFollow(File file) throws IOException {")
            && updater.contains("private static FileChannel openWriteNoFollow(File file) throws IOException {")
            && updater.contains("return FileChannel.open(file.toPath(), StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);")
            && updater.contains("LinkOption.NOFOLLOW_LINKS);")
            && updater.contains("try (FileChannel ch = openReadNoFollow(file)) {")
            && updater.contains("partChannel = opener != null ? opener.open(part) : openWriteNoFollow(part);")
            && updater.contains("OutputStream out = Channels.newOutputStream(partChannel)) {")
            && updater.contains("private static boolean readFullyAt(FileChannel ch, byte[] dst, long pos) throws IOException {")
            && !updater.contains("new FileInputStream(")
            && !updater.contains("new FileOutputStream(")
            && !updater.contains("new RandomAccessFile("),
        "every local file open goes through the NOFOLLOW_LINKS helpers (no FileInputStream/FileOutputStream/RandomAccessFile left)");

    // --- 4. isSymlink / updatesDirSafe / orphan .part six-hour boundary re-check ---
    check(!AppUpdater.updatesDirSafe(null), "updatesDirSafe(null) false");
    File plain = new File(root, "plain.txt");
    writeText(plain, "x");
    check(!AppUpdater.updatesDirSafe(plain), "updatesDirSafe refuses a plain file");
    check(AppUpdater.updatesDirSafe(root), "updatesDirSafe accepts a real directory");
    eq(6L * 60L * 60L * 1000L, AppUpdater.ORPHAN_PART_MAX_AGE_MS, "orphan threshold is still six hours");
    long now = 20_000_000_000L;
    long max = AppUpdater.ORPHAN_PART_MAX_AGE_MS;
    check(!AppUpdater.isOrphanPartStale(now - max, now, max), "exactly six hours is kept");
    check(AppUpdater.isOrphanPartStale(now - max - 1L, now, max), "six hours + 1 ms is stale");
    check(!AppUpdater.isOrphanPartStale(now, now, 0L), "maxAge 0: age 0 is kept");
    check(AppUpdater.isOrphanPartStale(now - 1L, now, 0L), "maxAge 0: 1 ms old is stale");
    check(!AppUpdater.isOrphanPartStale(0L, now, max), "mtime 0 (unknown) is kept");
    check(!AppUpdater.isOrphanPartStale(now - 1L, now, -5L), "negative maxAge disables pruning");
    check(!AppUpdater.isOrphanPartStale(now - max - 1L, -1L, max), "negative now gives a negative age (kept)");
    check(!AppUpdater.isOrphanPartStale(now + 1L, now, max), "future mtime is kept");

    // manifest / User-Agent pins for v0.1.5
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is bumped to versionCode 23 / versionName 0.1.13");
    check(updater.contains("public static final String USER_AGENT = \"PadGuard/1.0.1\";"), "User-Agent is PadGuard/1.0.1");
  }

  /**
   * v0.1.6 audit: a HTML construct marker inside an attribute value of an ORDINARY element
   * ({@code <div title="<!--">}, {@code data-x="<![CDATA["}, {@code title="<?php"}, unquoted
   * {@code title=<!--}) is attribute data — the whole tag is skipped with the HTML5 attribute state
   * machine (tagEnd) by both the canonical and the fallback scanner, so it can no longer open a
   * comment / CDATA / declaration that swallowed the canonical link. Also re-checks the HTML5
   * bogus-comment boundaries ({@code <!>}, {@code <!-x "a>}, {@code <?…}, {@code </ …}) and the
   * rel/meta ASCII-only token matching (HTML5 whitespace, U+FFFD, dotless ı / İ lookalikes).
   */
  private static void v016Audit() throws Exception {
    String real = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">";
    String fake = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">";
    String linkReal = "<a href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">x</a>";
    String linkFake = "<a href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">x</a>";
    String earlier = "<a href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">x</a>";

    // --- 1. constructs inside attribute values are data (v0.1.6 fix) ---
    assertEqualsHtml("v0.1.6", "<div title=\"<!--\">" + real,
        "an attribute value containing <!-- no longer opens a comment that swallows the canonical link");
    assertEqualsHtml("v0.1.6", "<div title='<!-- <link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">'>" + real,
        "a commented-out canonical inside a single-quoted attribute value is data; the real canonical after it is read");
    assertEqualsHtml("v0.1.6", "<div data-x=\"<![CDATA[\">" + real,
        "an attribute value containing <![CDATA[ no longer opens a CDATA section that swallows the link");
    assertEqualsHtml("v0.1.6", "<div data-x=\"<![CDATA[ <link rel='canonical' href='/WaraGe/PadGuard/releases/tag/v9.9.9'>\">" + real,
        "CDATA-like text (no ]]>) inside an attribute value is data; the real canonical after the element is read");
    assertEqualsHtml("v0.1.6", "<div title=\"<?php\">" + real,
        "an attribute value containing <? no longer opens a bogus declaration that swallows the link");
    assertEqualsHtml("v0.1.6", "<div title=\"<!--\" data-y=\"<![CDATA[\">" + real,
        "two construct-like quoted values on one element are both data");
    assertEqualsHtml("v0.1.6", "<img alt='<!--'>" + real, "single-quoted attribute value with <!--");
    assertEqualsHtml("v0.1.6", "<div title=<!-->" + real,
        "an unquoted attribute value containing <!-- ends at the element's own '>'; the link after is read");
    assertEqualsHtml("v0.1.6", "<div title=<!-- data-y=\"<![CDATA[\">" + real,
        "an unquoted <!-- value followed by a quoted CDATA value stays inside the element header");
    assertEqualsHtml("v0.1.6", "<div title=\"a> <!--\">" + real,
        "a quoted '>' before a <!-- in the same attribute keeps both inside the quoted value");
    assertEqualsHtml("v0.1.6", earlier + "<div title=\"<!--\">" + real,
        "the canonical link after an element with <!-- in an attribute still wins over an earlier link");
    assertEqualsHtml("v0.1.6", "<div title=\"<!--\"><link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\"></div>" + earlier,
        "the canonical link after an element with a construct-like attribute is read even with its end tag");
    assertEqualsHtml("v0.1.6", "</div title=\"<!--\">" + real,
        "an end tag with an attribute containing <!-- is skipped whole");
    assertEqualsHtml("v0.1.6", "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\" title=\"<!--\">" + earlier,
        "a canonical element's own quoted <!-- value stays inside the element");
    assertEqualsHtml("v0.1.6", "<div title=\"<!--\">" + linkReal,
        "the fallback link after an element with <!-- in an attribute is read");
    assertEqualsHtml("v0.1.6", "<div data-x=\"<![CDATA[\">" + linkReal,
        "the fallback link after an element with <![CDATA[ in an attribute is read");
    assertEqualsHtml("v0.1.6", "<div title=\"<?php\">" + linkReal,
        "the fallback link after an element with <? in an attribute is read");
    assertEqualsHtml("v0.1.6", "<p data-t=<!-->" + linkReal,
        "the fallback link after an unquoted <!-- attribute value is read");
    assertEqualsHtml("v0.1.6", "<div title=\"<!--\"><a href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">x</a></div>",
        "a fallback link nested between an element with <!-- in an attribute and its end tag is read");
    assertEqualsHtml("v0.1.6", "<div data-u=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">",
        "a release marker inside an ordinary element's attribute is still visible to the fallback scan");
    assertEqualsHtml("v9.9.9", "<div title=\"<!--\">" + earlier,
        "a page whose only release link follows a construct-like attribute still answers with that link");

    // --- 2. HTML5 bogus-comment boundaries (v0.1.6 fix for quotes inside bogus constructs) ---
    eq("v0.1.6", rt("<!>" + real), "<!> is an empty bogus comment that closes at its own '>'");
    eq("v0.1.6", rt("<!>" + linkReal), "<!> before a fallback link closes at once");
    eq("v0.1.6", rt("<!-x \"a>" + real),
        "a bogus <!-x declaration ends at its FIRST '>' — the quote is data, so the canonical after it is read");
    eq("v0.1.6", rt("<!x \"a>" + linkReal), "a bogus <!x declaration with an unbalanced quote ends at the first '>'");
    eq("v0.1.6", rt("<?x \"a>" + real),
        "a <? processing-instruction bogus comment ends at its first '>' (quotes are data)");
    eq("v0.1.6", rt("<![if IE] \"a>" + real), "a downlevel <![if IE]> bogus comment ends at the first '>'");
    eq("v0.1.6", rt("<!ENTITY x \"a>" + real + "\">"),
        "a <!ENTITY bogus comment ends at the first '>' and the canonical element after it is read");
    eq("v0.1.6", rt("</ \"a>" + real), "'</' followed by a non-letter is a bogus comment ending at the first '>'");
    eq("v0.1.6", rt("</>" + real), "></> closes at its own '>' and the canonical after it is read");
    eq("v0.1.6", rt("</1>" + real), "'</1>' is a bogus end tag comment ending at '>'");
    eq(null, rt("<!-x \"" + real), "an unclosed bogus comment (no '>' before the link) still swallows the link");
    eq(null, rt("<?x \"" + real), "an unclosed <? bogus comment swallow the link after it");
    eq(null, rt("</ " + real), "an unclosed '</' bogus comment swallows the link after it");
    eq("v0.1.6", rt("<!DOCTYPE html SYSTEM \"a><link rel='canonical' href='/WaraGe/PadGuard/releases/tag/v9.9.9'>b\">" + real),
        "DOCTYPE quotes are still honoured: a '>' and link inside the quoted system id are skipped");
    eq("v0.1.6", rt("<?php /WaraGe/PadGuard/releases/tag/v9.9.9 ?>" + linkReal), "a <?php bogus comment before a fallback link ends at '?>'");
    eq("v0.1.6", rt("<?x " + fake + " ?>" + real), "a canonical element inside a <? bogus comment is skipped");
    eq("v0.1.6", rt("<!x " + fake + " " + real), "a bogus <! declaration before the real canonical is skipped");

    // --- 3. rel tokens: HTML5 whitespace only, ASCII-only case fold, U+FFFD never matches ---
    String[] relMatch = {
      "canonical alternate", "alternate canonical", "canonical\talternate",
      "canonical\nalternate", "canonical\falternate", "canonical\ralternate",
      "  canonical  ", "alternate   canonical", "CANONICAL", "Canonical Alternate"
    };
    for (String rel : relMatch) {
      assertEqualsHtml("v0.1.6",
          earlier + "<link rel=\"" + rel + "\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">",
          "rel multi-token list with canonical wins: " + rel.replace("\t", "<TAB>").replace("\n", "<LF>").replace("\f", "<FF>").replace("\r", "<CR>"));
    }
    assertEqualsHtml("v0.1.6",
        earlier + "<link href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\" rel=\"alternate canonical\">",
        "href before rel with a multi-token rel is read");
    String[] relNoMatch = {
      "canonical\u00A0alternate", "canonical\u000Balt", "canonical,alternate",
      "canon\u0131cal", "canon\u0130cal", "canon\uFFFDcal", "canonical\u3000alternate",
      "canonical\u0085alternate", "canon\u00ADical"
    };
    for (String rel : relNoMatch) {
      String label = rel.replace("\u00A0", "<NBSP>").replace("\u000B", "<VT>").replace("\u0131", "<dotless-i>")
          .replace("\u0130", "<dotted-I>").replace("\uFFFD", "<FFFD>").replace("\u3000", "<ideographic-space>")
          .replace("\u0085", "<NEL>").replace("\u00AD", "<soft-hyphen>");
      assertEqualsHtml("v9.9.9",
          earlier + "<link rel=\"" + rel + "\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">",
          "rel token does not match canonical (HTML5 whitespace + ASCII fold only): " + label);
    }
    assertEqualsHtml("v0.1.6", earlier + "<meta property=\"og:url\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">", "meta og:url");
    assertEqualsHtml("v0.1.6", earlier + "<meta property=\"OG:URL\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">",
        "meta property og:url is ASCII case-insensitive");
    assertEqualsHtml("v0.1.6", earlier + "<meta name=\"twitter:url\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">", "meta twitter:url");
    assertEqualsHtml("v9.9.9", earlier + "<meta property=\"tw\u0131tter:url\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">",
        "a dotless-ı lookalike in twitter:url is not accepted as the meta property (ASCII-only fold)");
    assertEqualsHtml("v9.9.9", earlier + "<meta property=\"og:ur\u0131\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">",
        "a dotless-ı lookalike in og:url is not accepted");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\uFFFD\">",
        "a U+FFFD in the href tag is not a release tag (falls back to the earlier valid link)");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1\u212A\">",
        "a Kelvin sign lookalike in the tag is not an ASCII tag character");
    // Invalid UTF-8 bytes decode to U+FFFD: neither rel nor href may match after that.
    byte[] relHead = (earlier + "<link rel=\"canon").getBytes(StandardCharsets.UTF_8);
    byte[] relTail = "ical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">".getBytes(StandardCharsets.UTF_8);
    byte[] badRel = new byte[relHead.length + 1 + relTail.length];
    System.arraycopy(relHead, 0, badRel, 0, relHead.length);
    badRel[relHead.length] = (byte) 0xFF;
    System.arraycopy(relTail, 0, badRel, relHead.length + 1, relTail.length);
    eq("v9.9.9", rtBytes(badRel), "an invalid UTF-8 byte in rel (decoded U+FFFD) is not canonical");
    byte[] hrefHead = (earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6").getBytes(StandardCharsets.UTF_8);
    byte[] hrefTail = "\">".getBytes(StandardCharsets.UTF_8);
    byte[] badHref = new byte[hrefHead.length + 1 + hrefTail.length];
    System.arraycopy(hrefHead, 0, badHref, 0, hrefHead.length);
    badHref[hrefHead.length] = (byte) 0xFF;
    System.arraycopy(hrefTail, 0, badHref, hrefHead.length + 1, hrefTail.length);
    eq("v9.9.9", rtBytes(badHref), "an invalid UTF-8 byte inside the release tag (U+FFFD) is rejected");

    // --- 4. every rule holds at every chunk boundary ---
    String[][] pages = {
      {"<div title=\"<!--\">" + real, "v0.1.6"},
      {"<div title='<!-- <link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">'>" + real, "v0.1.6"},
      {"<div data-x=\"<![CDATA[ <link rel='canonical' href='/WaraGe/PadGuard/releases/tag/v9.9.9'>\">" + real, "v0.1.6"},
      {"<div title=\"<?php\">" + real, "v0.1.6"},
      {"<div title=<!-->" + real, "v0.1.6"},
      {"<div title=\"a> <!--\">" + real, "v0.1.6"},
      {"</div title=\"<!--\">" + real, "v0.1.6"},
      {"<!-x \"a>" + real, "v0.1.6"},
      {"<?x \"a>" + real, "v0.1.6"},
      {"</ \"a>" + real, "v0.1.6"},
      {"<!>" + linkReal, "v0.1.6"},
      {earlier + "<link rel=\"canonical\u000Balt\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">", "v9.9.9"},
      {earlier + "<link rel=\"canonical\u00A0alternate\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">", "v9.9.9"},
      {earlier + "<link rel=\"canon\u0131cal\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">", "v9.9.9"},
      {earlier + "<link rel=\"alternate canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.6\">", "v0.1.6"}
    };
    int badCuts = 0;
    for (String[] entry : pages) {
      final byte[] pb = entry[0].getBytes(StandardCharsets.UTF_8);
      for (int cut = 1; cut < pb.length; cut++) {
        String got = AppUpdater.readHtmlTag(chunkedStream(pb, cut), 65536);
        if (got == null || !got.equals(entry[1])) badCuts++;
      }
    }
    check(badCuts == 0, "v0.1.6 attribute-construct / bogus / rel pages hold at every chunk boundary (bad=" + badCuts + ")");

    // --- 5. hostile pages built from ordinary element tags stay linear ---
    StringBuilder unclosedAnchors = new StringBuilder(1_500_010);
    for (int i = 0; i < 500_000; i++) unclosedAnchors.append("<a ");
    unclosedAnchors.append(real);
    long t0 = System.nanoTime();
    String anchorsGot = AppUpdater.readHtmlTag(
        new ByteArrayInputStream(unclosedAnchors.toString().getBytes(StandardCharsets.US_ASCII)), 2 * 1024 * 1024);
    long anchorsMs = (System.nanoTime() - t0) / 1_000_000L;
    check("v0.1.6".equals(anchorsGot) && anchorsMs < 2000L,
        "500k unclosed <a tags (1.5 MB) are skipped in linear time and the canonical link after them is read ("
            + anchorsMs + " ms)");
    StringBuilder divComments = new StringBuilder(1_800_010);
    for (int i = 0; i < 100_000; i++) divComments.append("<div title=\"<!--\">");
    divComments.append(real);
    long t1 = System.nanoTime();
    String divGot = AppUpdater.readHtmlTag(
        new ByteArrayInputStream(divComments.toString().getBytes(StandardCharsets.US_ASCII)), 2 * 1024 * 1024);
    long divMs = (System.nanoTime() - t1) / 1_000_000L;
    check("v0.1.6".equals(divGot) && divMs < 2000L,
        "100k <div title=\"<!--\"> elements (1.8 MB) are skipped in linear time and the canonical link is read ("
            + divMs + " ms)");
    StringBuilder unclosedLinks = new StringBuilder(1_200_010);
    for (int i = 0; i < 200_000; i++) unclosedLinks.append("<link ");
    unclosedLinks.append(real);
    long t2 = System.nanoTime();
    String linksGot = AppUpdater.readHtmlTag(
        new ByteArrayInputStream(unclosedLinks.toString().getBytes(StandardCharsets.US_ASCII)), 2 * 1024 * 1024);
    long linksMs = (System.nanoTime() - t2) / 1_000_000L;
    check("v0.1.6".equals(linksGot) && linksMs < 2000L,
        "200k unclosed <link headers (1.2 MB) are skipped in linear time (" + linksMs + " ms)");

    // --- 6. source contracts ---
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("private static int tagEnd(byte[] data, int len, int lt, boolean eof)")
            && updater.contains("private static final int TAG_END_OVERSIZE = -3;")
            && updater.contains("int gt0 = tagEnd(data, len, lt, eof);")
            && updater.contains("int tagEndAt = tagEnd(data, len, lt, eof);"),
        "both scanners skip ordinary element tags through the shared tagEnd (HTML5 attribute state machine)");
    check(updater.contains("private static final int DECL_BOGUS = 9;")
            && updater.contains("case DECL_BOGUS:")
            && count(updater, "out[1] = DECL_BOGUS;") >= 4,
        "bogus declarations use the quote-unaware DECL_BOGUS state (first '>' closes)");
    check(updater.contains("private static String markerInSpan(")
            && updater.contains("String hit = markerInSpan(data, len, from, limit, eof, st, waiting);")
            && updater.contains("String inner = markerInSpan(data, len, lt + 1, spanEnd, eof, st, waiting);"),
        "the fallback marker scan is shared by the text span and the inside-of-tag span");
    check(updater.contains("private static boolean isHtmlSpace(char c)")
            && updater.contains("private static boolean asciiEqualsIgnoreCase(CharSequence s, int from, int to, String name)")
            && updater.contains("return c == ' ' || c == '\\t' || c == '\\n' || c == '\\r' || c == '\\f';")
            && !updater.contains("equalsIgnoreCase(part)")
            && !updater.contains("\"og:url\".equalsIgnoreCase")
            && !updater.contains("c == '\\f' || c == 0x0B"),
        "rel tokens / meta property use HTML5 whitespace and an ASCII-only case fold (no VT, no dotless-ı / İ / Kelvin folding)");

    // manifest / User-Agent pins for v0.1.6
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is bumped to versionCode 23 / versionName 0.1.13");
    check(updater.contains("public static final String USER_AGENT = \"PadGuard/1.0.1\";"), "User-Agent is PadGuard/1.0.1");
  }

  /**
   * v0.1.7 audit: HTML5 numeric character references in attribute values (decodeNumericRefs) —
   * &#0; / surrogates / above U+10FFFF → U+FFFD, C1 0x80–0x9F → windows-1252, the HTML5 attribute
   * "no ; before = or alphanumeric stays literal" rule, single-pass (no re-decoding), decimal /
   * hex / leading zeros / missing semicolon, rel / href / meta property+content decoding, every
   * chunk boundary, linear time on huge digit runs; plus boundary re-checks of tagEnd, DECL_BOGUS,
   * asciiEqualsIgnoreCase, hasRelToken and NOFOLLOW_LINKS.
   */
  private static void v017Audit() throws Exception {
    // --- 1. pure numeric reference decoding matrix ---
    eq("/", AppUpdater.decodeNumericRefs("&#47;"), "decimal reference &#47; -> '/'");
    eq("/", AppUpdater.decodeNumericRefs("&#x2F;"), "hex reference &#x2F; -> '/'");
    eq("/", AppUpdater.decodeNumericRefs("&#X2f;"), "upper-case X and lower-case hex digits");
    eq("/", AppUpdater.decodeNumericRefs("&#000000000000000047;"), "leading zeros do not change the code point");
    eq("/", AppUpdater.decodeNumericRefs("&#47"), "a missing ';' at the end of the value still decodes");
    eq("/ x", AppUpdater.decodeNumericRefs("&#47 x"), "a missing ';' before a space still decodes");
    eq("&#47x", AppUpdater.decodeNumericRefs("&#47x"), "attribute rule: no ';' before an ASCII letter stays literal");
    eq("&#47=", AppUpdater.decodeNumericRefs("&#47="), "attribute rule: no ';' before '=' stays literal");
    eq("/x", AppUpdater.decodeNumericRefs("&#47;x"), "a terminated reference followed by a letter decodes");
    eq("&#;", AppUpdater.decodeNumericRefs("&#;"), "&# with no digits is literal text");
    eq("&#x;", AppUpdater.decodeNumericRefs("&#x;"), "&#x with no hex digits is literal text");
    eq("&#xZ;", AppUpdater.decodeNumericRefs("&#xZ;"), "&#x before a non-hex letter is literal text");
    eq("&#４７;", AppUpdater.decodeNumericRefs("&#４７;"), "full-width digits are not ASCII digits (literal)");
    eq("&amp;", AppUpdater.decodeNumericRefs("&amp;"), "named references are left as written");
    eq("AB", AppUpdater.decodeNumericRefs("&#65;&#66;"), "adjacent references decode in order");
    eq("AB", AppUpdater.decodeNumericRefs("&#65&#66;"), "unterminated references decode when not followed by =/alnum");
    eq("&#65;", AppUpdater.decodeNumericRefs("&#38;#65;"), "decoded output is never re-scanned (single pass)");
    eq("\t", AppUpdater.decodeNumericRefs("&#9;"), "&#9; -> TAB");
    eq(" ", AppUpdater.decodeNumericRefs("&#32;"), "&#32; -> SPACE");
    eq("€", AppUpdater.decodeNumericRefs("&#128;"), "C1 0x80 -> windows-1252 € (U+20AC)");
    eq("€", AppUpdater.decodeNumericRefs("&#x80;"), "C1 0x80 hex -> €");
    eq("™", AppUpdater.decodeNumericRefs("&#x99;"), "C1 0x99 -> windows-1252 ™ (U+2122)");
    eq("Ÿ", AppUpdater.decodeNumericRefs("&#159;"), "C1 0x9F -> windows-1252 Ÿ (U+0178)");
    eq("–", AppUpdater.decodeNumericRefs("&#150;"), "C1 0x96 -> en dash");
    eq("\u0081", AppUpdater.decodeNumericRefs("&#x81;"), "unmapped C1 0x81 stays U+0081");
    eq("\u008D", AppUpdater.decodeNumericRefs("&#x8D;"), "unmapped C1 0x8D stays U+008D");
    eq("\u008F", AppUpdater.decodeNumericRefs("&#x8F;"), "unmapped C1 0x8F stays U+008F");
    eq("\u0090", AppUpdater.decodeNumericRefs("&#x90;"), "unmapped C1 0x90 stays U+0090");
    eq("\u009D", AppUpdater.decodeNumericRefs("&#x9D;"), "unmapped C1 0x9D stays U+009D");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#0;"), "&#0; -> U+FFFD (never NUL)");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#x0;"), "&#x0; -> U+FFFD");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#55296;"), "a decimal surrogate (0xD800) -> U+FFFD");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#xD800;"), "high surrogate -> U+FFFD");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#xDFFF;"), "low surrogate -> U+FFFD");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#x110000;"), "above U+10FFFF -> U+FFFD");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#1114112;"), "decimal 0x110000 -> U+FFFD");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#999999999999999999999999;"), "a huge number saturates to U+FFFD (no overflow)");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#xFFFFFFFFFFFFFFFFFF;"), "a huge hex number saturates to U+FFFD");
    String maxCp = AppUpdater.decodeNumericRefs("&#x10FFFF;");
    check(maxCp.length() == 2 && maxCp.codePointAt(0) == 0x10FFFF, "U+10FFFF itself is valid (surrogate pair, not FFFD)");
    String supplementary = AppUpdater.decodeNumericRefs("&#128512;");
    check(supplementary.length() == 2 && supplementary.codePointAt(0) == 0x1F600, "a supplementary code point becomes a surrogate pair");
    check(AppUpdater.decodeNumericRefs(null).isEmpty(), "null -> empty");
    eq("plain", AppUpdater.decodeNumericRefs("plain"), "text without '&' is returned unchanged");
    eq("\uFFFD\uFFFD\uFFFD", AppUpdater.decodeNumericRefs("&#x110000;&#0;&#xD800;"), "every invalid reference maps to U+FFFD");

    // --- 2. readHtmlTag decodes rel / href / meta property+content ---
    String real = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">";
    String earlier = "<a href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">x</a>";
    assertEqualsHtml("v0.1.7", earlier + "<link rel=\"canon&#105;cal\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "a decimal reference inside rel decodes before the token check (rel=canon&#105;cal -> canonical)");
    assertEqualsHtml("v0.1.7", earlier + "<link rel=\"&#99;anonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "a reference at the start of rel decodes too");
    assertEqualsHtml("v0.1.7", earlier + "<link rel=\"canonical\" href=\"&#47;WaraGe&#47;PadGuard&#47;releases&#47;tag&#47;v0.1.7\">",
        "decimal &#47; references build the /WaraGe/PadGuard/releases/tag/ href");
    assertEqualsHtml("v0.1.7", earlier + "<link rel=\"canonical\" href=\"&#x2F;WaraGe&#x2F;PadGuard&#x2F;releases&#x2f;tag&#x2f;v0.1.7\">",
        "hex &#x2F; references build the href");
    assertEqualsHtml("v0.1.7", earlier + "<link rel=canonical href=&#47;WaraGe&#47;PadGuard&#47;releases/tag/v0.1.7>",
        "an unquoted attribute value with a numeric reference decodes too");
    assertEqualsHtml("v0.1.7", earlier + "<meta property=\"og&#58;url\" content=\"&#47;WaraGe&#47;PadGuard&#47;releases/tag/v0.1.7\">",
        "meta og:url with &#58; (colon) and an encoded content URL is canonical");
    assertEqualsHtml("v0.1.7", earlier + "<meta name=\"twitter&#58;url\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "meta twitter:url with an encoded colon is canonical");
    assertEqualsHtml("v0.1.7", earlier + "<link rel=\"canonical&#32;alternate\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "&#32; decodes to an HTML5 space and separates rel tokens");
    assertEqualsHtml("v0.1.7", earlier + "<link rel=\"canonical&#32\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "a missing ';' before the closing quote still decodes (quote is not = or alnum)");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical&#32x\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "attribute rule: &#32 before a letter without ';' stays literal, so the token is not canonical");
    assertEqualsHtml("v0.1.7", earlier + "<link rel=\"alternate&#9;canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "&#9; (TAB) is an HTML5 space between rel tokens");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"alternate&#11;canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "&#11; (vertical tab) is NOT an HTML5 space, so the token list is not canonical");
    assertEqualsHtml("v0.1.7", earlier + "<link rel=\"CANON&#73;CAL\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "decoded rel still folds ASCII case only (CANONICAL)");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canon&#305;cal\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "&#305; decodes to dotless ı which is not i (no Unicode fold)");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canon&#x130;cal\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "&#x130; decodes to İ which is not I");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical&#128;\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "&#128; decodes to the windows-1252 € so the token is not canonical");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical&#x2028;alternate\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">",
        "&#x2028; (line separator) is not an HTML5 rel-token space");
    assertEqualsHtml("v0.1.7", earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1&#46;7\">",
        "&#46; decodes to '.' inside the tag");
    assertEqualsHtml("v0.1.7", earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7&#63;x=1\">",
        "&#63; decodes to '?' so the query is cut from the tag");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7&#0;\">",
        "&#0; -> U+FFFD inside the tag is rejected (canonical falls back to the earlier valid link)");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7&#x110000;\">",
        "&#x110000; -> U+FFFD inside the tag is rejected");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7&#xD800;\">",
        "a surrogate reference inside the tag is rejected");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7&#128;\">",
        "€ (windows-1252 from &#128;) inside the tag is rejected");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7&#x212A;\">",
        "Kelvin sign from &#x212A; inside the tag is rejected (ASCII tag only)");
    assertEqualsHtml("v0.1.7A", earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7&#65\">",
        "&#65 without ';' before the closing quote decodes to 'A' (the URL really has that letter)");
    assertEqualsHtml("v0.1.7", "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7&#0;\">",
        "with no earlier link, the invalid canonical falls through to the raw fallback marker (documented fallback)");
    // invalid UTF-8 next to a numeric reference: the replacement char stays, no match
    byte[] badHead = (earlier + "<link rel=\"canon").getBytes(StandardCharsets.UTF_8);
    byte[] badTail = "&#105;cal\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">".getBytes(StandardCharsets.UTF_8);
    byte[] badMixed = new byte[badHead.length + 1 + badTail.length];
    System.arraycopy(badHead, 0, badMixed, 0, badHead.length);
    badMixed[badHead.length] = (byte) 0xFF;
    System.arraycopy(badTail, 0, badMixed, badHead.length + 1, badTail.length);
    eq("v9.9.9", rtBytes(badMixed), "invalid UTF-8 byte + numeric reference in rel: U+FFFD stays and the token is not canonical");

    // --- 3. boundaries re-check: entities do not change tokenizing ---
    assertEqualsHtml("v0.1.7",
        "<div title=\"&#34;><link rel='canonical' href='/WaraGe/PadGuard/releases/tag/v9.9.9'>&#34;\">" + real,
        "a quote written as &#34; is not attribute syntax: the element ends at the raw quote and the real canonical is read");
    assertEqualsHtml("v0.1.7", "<div title=\"&#62;\">" + real,
        "a '>' written as &#62; inside a quoted value stays attribute data");
    assertEqualsHtml("v0.1.7", "<!-x &#34;>" + real,
        "a bogus declaration still ends at the first raw '>' even when an entity looks like a quote");
    assertEqualsHtml("v0.1.7", "<?xml &#62;?>" + real, "a <? bogus comment ends at its raw '>' and the canonical after it is read");
    assertEqualsHtml("v0.1.7", "<div data-x=\"<![CDATA[\">" + real, "tagEnd still treats <![CDATA[ in a quoted value as data");
    assertEqualsHtml("v0.1.7", earlier + "<a href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">" + real,
        "the fallback link is still found before a canonical element");

    // --- 4. every rule holds at every chunk boundary ---
    String[][] pages = {
      {earlier + "<link rel=\"canon&#105;cal\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">", "v0.1.7"},
      {earlier + "<link rel=\"canonical\" href=\"&#47;WaraGe&#47;PadGuard&#47;releases&#x2F;tag&#47;v0.1.7\">", "v0.1.7"},
      {earlier + "<link rel=\"canonical&#32;alternate\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">", "v0.1.7"},
      {earlier + "<link rel=\"canonical&#32x\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">", "v9.9.9"},
      {earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7&#0;\">", "v9.9.9"},
      {earlier + "<meta property=\"og&#58;url\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.7\">", "v0.1.7"},
      {earlier + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1&#46;7&#63;q=1\">", "v0.1.7"},
      {"<div title=\"&#34;><link rel='canonical' href='/WaraGe/PadGuard/releases/tag/v9.9.9'>&#34;\">" + real, "v0.1.7"}
    };
    int badCuts = 0;
    for (String[] entry : pages) {
      final byte[] pb = entry[0].getBytes(StandardCharsets.UTF_8);
      for (int cut = 1; cut < pb.length; cut++) {
        String got = AppUpdater.readHtmlTag(chunkedStream(pb, cut), 65536);
        if (got == null || !got.equals(entry[1])) badCuts++;
      }
    }
    check(badCuts == 0, "v0.1.7 numeric-reference pages hold at every chunk boundary (bad=" + badCuts + ")");

    // --- 5. huge digit runs stay linear and saturate ---
    String digits = repeat('9', 500_000);
    long t0 = System.nanoTime();
    String hugeRef = AppUpdater.decodeNumericRefs("&#" + digits + ";");
    long hugeRefMs = (System.nanoTime() - t0) / 1_000_000L;
    check("\uFFFD".equals(hugeRef) && hugeRefMs < 500L,
        "500k-digit reference saturates to U+FFFD in linear time (" + hugeRefMs + " ms)");
    StringBuilder manyRefs = new StringBuilder(1_700_000);
    String refLead = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.7&#";
    String refTail = ";\">";
    int refPad = 3800;
    while (manyRefs.length() + refLead.length() + refPad + refTail.length() + real.length() < 1_700_000) {
      manyRefs.append(refLead).append(repeat('9', refPad)).append(refTail);
    }
    manyRefs.append(real);
    long t1 = System.nanoTime();
    String manyGot = AppUpdater.readHtmlTag(
        new ByteArrayInputStream(manyRefs.toString().getBytes(StandardCharsets.US_ASCII)), AppUpdater.MAX_HTML_BYTES);
    long manyMs = (System.nanoTime() - t1) / 1_000_000L;
    check("v0.1.7".equals(manyGot) && manyMs < 2000L,
        "~1.7 MB of 3,800-digit references in <link> elements is decoded in linear time and the real canonical after them is read ("
            + manyMs + " ms)");

    // --- 6. source contracts + boundary re-checks ---
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("static String decodeNumericRefs(String raw)")
            && updater.contains("decodeNumericRefs(new String(data, valStart, valEnd - valStart, StandardCharsets.UTF_8))")
            && updater.contains("private static int refDigit(char c, boolean hex)")
            && updater.contains("private static int numericRefCodePoint(int value)")
            && updater.contains("value == 0 || value > 0x10FFFF || (value >= 0xD800 && value <= 0xDFFF)) return 0xFFFD;")
            && updater.contains("case 0x80: return 0x20AC;")
            && updater.contains("case 0x9F: return 0x0178;")
            && updater.contains("if (!semicolon && (next == '=' || isAsciiAlnum(next))) {"),
        "attribute values decode numeric references (U+FFFD mapping + windows-1252 table + HTML5 attribute rule)");
    check(updater.contains("private static int tagEnd(byte[] data, int len, int lt, boolean eof)")
            && updater.contains("private static final int DECL_BOGUS = 9;")
            && updater.contains("private static boolean asciiEqualsIgnoreCase(CharSequence s, int from, int to, String name)")
            && updater.contains("private static boolean hasRelToken(String rel, String want)")
            && updater.contains("private static final int TAG_END_OVERSIZE = -3;")
            && updater.contains("private static final int ATTR_TAG_END = 9;"),
        "v0.1.6 boundaries are intact: tagEnd, DECL_BOGUS, asciiEqualsIgnoreCase, hasRelToken");
    check(updater.contains("private static FileChannel openReadNoFollow(File file) throws IOException")
            && updater.contains("private static FileChannel openWriteNoFollow(File file) throws IOException")
            && updater.contains("LinkOption.NOFOLLOW_LINKS")
            && !updater.contains("new FileInputStream(")
            && !updater.contains("new FileOutputStream(")
            && !updater.contains("new RandomAccessFile("),
        "NOFOLLOW_LINKS file opens are unchanged (TOCTOU defense)");
    // runtime re-check: a symbolic link still fails the NOFOLLOW open
    File root = new File(System.getProperty("java.io.tmpdir"), "padguard-v017-" + System.nanoTime());
    check(root.mkdirs() || root.isDirectory(), "scratch dir");
    File realFile = new File(root, "real.bin");
    writeText(realFile, "v017-content");
    boolean linksWork = true;
    File linkFile = new File(root, "link.apk");
    try {
      Files.createSymbolicLink(linkFile.toPath(), realFile.toPath());
    } catch (UnsupportedOperationException | IOException e) {
      linksWork = false;
    }
    if (linksWork) {
      boolean refused = false;
      try {
        AppUpdater.sha256Hex(linkFile);
      } catch (IOException e) {
        refused = true;
      }
      check(refused && !AppUpdater.verifySha256(linkFile, AppUpdater.sha256Hex(realFile))
              && !AppUpdater.apkFileIntact(linkFile),
          "sha256Hex / verifySha256 / apkFileIntact still refuse a symbolic link through NOFOLLOW_LINKS");
    }
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is bumped to versionCode 23 / versionName 0.1.13");
    check(updater.contains("public static final String USER_AGENT = \"PadGuard/1.0.1\";"), "User-Agent is PadGuard/1.0.1");
  }

  /**
   * v0.1.8 audit: HTML5 tag-name state (the tag name keeps '=', '"', '\'' and '<', so
   * {@code <a="x><link rel="canonical" ...>} ends at the first '>' and exposes the canonical
   * link while {@code <link<link ...>} stays one non-link tag name), {@code <3 <link ...>} text,
   * apkFileIntact's single NOFOLLOW_LINKS open bracketed by regularNoFollow checks,
   * downloadToFile's hard-link .part pre-delete + CREATE_NEW re-check, and UpdateFileProvider's
   * Os.open + fstat S_ISREG + ParcelFileDescriptor.dup.
   */
  private static void v018Audit() throws Exception {
    String real = "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">";
    String earlier = "<a href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\">x</a>";

    // --- 1. HTML5 tag-name state: '=', '"', '\'' and '<' are tag-name characters ---
    assertEqualsHtml("v0.1.8", earlier + "<a=\"x>" + real,
        "<a=\"x> ends at the first '>' (HTML5 tag-name state), so the canonical link after it is read");
    assertEqualsHtml("v0.1.8", earlier + "<a='x>" + real, "a single quote in the tag name is a name character too");
    assertEqualsHtml("v0.1.8", earlier + "<a = \"x>" + real,
        "after the tag name whitespace goes to before-attribute-name: '=' starts an attribute name, not a value");
    assertEqualsHtml("v0.1.8", earlier + "</a=\"x>" + real, "an end-tag name keeps the quote and ends at the first '>'");
    assertEqualsHtml("v0.1.8", earlier + "<a=<x>" + real, "'<' inside a tag name is a name character");
    assertEqualsHtml("v0.1.8", earlier + "<a==x>" + real, "'==' inside a tag name still ends at '>'");
    assertEqualsHtml("v0.1.8", earlier + "<a\"x>" + real, "a bare quote inside a tag name ends at '>'");
    assertEqualsHtml("v9.9.9", earlier + "<a title=\"x>" + real,
        "a quote after title= still opens a quoted attribute value: the <link> text inside it is not an element");
    assertEqualsHtml("v0.1.8", earlier + "<3 " + real,
        "<3 is plain text (not a tag opener) and the canonical link after it is read");
    assertEqualsHtml("v0.1.8", "<3 " + earlier + real, "the fallback also skips the '<3 ' text");
    assertEqualsHtml("v9.9.9", earlier + "<link<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">",
        "<link<link ...> is one tag named link<link (not a <link> element) — HTML5 full tag-name range");
    assertEqualsHtml("v9.9.9", earlier + "<linked rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">",
        "<linked ...> is not a <link> element");
    assertEqualsHtml("v9.9.9", earlier + "<link= rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">",
        "<link= ...> is a tag named link= (not a <link> element)");
    assertEqualsHtml("v0.1.8", earlier + "<link\trel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">",
        "TAB is HTML5 whitespace after the tag name");
    assertEqualsHtml("v0.1.8", earlier + "<link/rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">",
        "'/' after the tag name self-closes the start tag and its attributes still parse");
    assertEqualsHtml("v0.1.8", earlier + "<LINK REL=\"CANONICAL\" HREF=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">",
        "tag and attribute names still fold ASCII case only");
    assertEqualsHtml("v0.1.8", earlier + "<link = rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">",
        "elementAttr skips the tag name with the tag-name state: '=' starts an attribute name, rel still parses");
    // every rule holds at every chunk boundary
    String[][] pages = {
      {earlier + "<a=\"x>" + real, "v0.1.8"},
      {earlier + "<a = \"x>" + real, "v0.1.8"},
      {earlier + "</a=\"x>" + real, "v0.1.8"},
      {earlier + "<a title=\"x>" + real, "v9.9.9"},
      {earlier + "<3 " + real, "v0.1.8"},
      {earlier + "<link<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">", "v9.9.9"},
      {earlier + "<link = rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">", "v0.1.8"},
      {earlier + "<a=<x>" + real, "v0.1.8"}
    };
    int badCuts = 0;
    for (String[] entry : pages) {
      final byte[] pb = entry[0].getBytes(StandardCharsets.UTF_8);
      for (int cut = 1; cut < pb.length; cut++) {
        String got = AppUpdater.readHtmlTag(chunkedStream(pb, cut), 65536);
        if (got == null || !got.equals(entry[1])) badCuts++;
      }
    }
    check(badCuts == 0, "v0.1.8 tag-name pages hold at every chunk boundary (bad=" + badCuts + ")");
    StringBuilder tagNameHostile = new StringBuilder(620_000);
    for (int i = 0; i < 100_000; i++) tagNameHostile.append("<a=\"x");
    tagNameHostile.append('>').append(real);
    long t7 = System.nanoTime();
    String tagHostileGot = AppUpdater.readHtmlTag(
        new ByteArrayInputStream(tagNameHostile.toString().getBytes(StandardCharsets.US_ASCII)),
        AppUpdater.MAX_HTML_BYTES);
    long tagHostileMs = (System.nanoTime() - t7) / 1_000_000L;
    check("v0.1.8".equals(tagHostileGot) && tagHostileMs < 2000L,
        "100k unclosed <a=\"x tag names (~600 KB) are skipped in linear time and the link after them is read (" + tagHostileMs + " ms)");

    // --- 2. decodeNumericRefs / asciiEqualsIgnoreCase / rel canonical / tagEnd / DECL_BOGUS re-check ---
    eq("/WaraGe/PadGuard/releases/tag/v0.1.8", AppUpdater.decodeNumericRefs("&#47;WaraGe&#47;PadGuard&#47;releases&#x2F;tag&#47;v0.1.8"),
        "decimal/hex numeric references still decode");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#x110000;"), "above U+10FFFF still maps to U+FFFD");
    eq("\uFFFD", AppUpdater.decodeNumericRefs("&#0;"), "&#0; still maps to U+FFFD");
    eq("€", AppUpdater.decodeNumericRefs("&#128;"), "C1 still maps through windows-1252 (&#128; -> €)");
    eq("&#65x", AppUpdater.decodeNumericRefs("&#65x"), "an unterminated reference before a letter stays literal");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canon\u0131cal\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">",
        "dotless ı still never folds to i in rel");
    assertEqualsHtml("v0.1.8", earlier + "<link rel=\"\tcanonical\n\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">",
        "HTML5 whitespace (TAB/LF) splits rel tokens into canonical");
    assertEqualsHtml("v9.9.9", earlier + "<link rel=\"canonical\u000B\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.8\">",
        "vertical tab is not HTML5 whitespace, so the token is not canonical");
    assertEqualsHtml("v0.1.8", earlier + "<!-x \"a>" + real,
        "a bogus declaration ends at the first raw '>' with quotes ignored");
    assertEqualsHtml("v0.1.8", earlier + "<![notcdata \"a>" + real,
        "<![... that is not CDATA is a bogus comment ending at the first '>'");
    assertEqualsHtml("v0.1.8", earlier + "<?php \"a>" + real,
        "a <? bogus comment ends at the first '>'");
    assertEqualsHtml("v0.1.8", earlier + "</ x \"a>" + real,
        "an end tag that does not start with an ASCII letter is a bogus comment to the first '>'");

    // --- 3. apkFileIntact: one NOFOLLOW_LINKS open, regularNoFollow before and after ---
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("static boolean isRegularNoFollow(File f)")
            && updater.contains("private static BasicFileAttributes regularNoFollow(File f)")
            && updater.contains("Files.readAttributes(f.toPath(), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS)")
            && updater.contains("BasicFileAttributes before = regularNoFollow(file);")
            && updater.contains("BasicFileAttributes after = regularNoFollow(file);")
            && updater.contains("!before.fileKey().equals(after.fileKey())")
            && updater.contains("if (!isRegularNoFollow(file)) throw new IOException(\"not a regular file\");")
            && updater.contains("private static int tagNameStep(int c)")
            && updater.contains("private static final int ATTR_TAG_NAME = 10;"),
        "regularNoFollow (NOFOLLOW basic attributes) gates apkFileIntact / sha256Hex / verifySha256 and the tag-name state exists");
    String intactBody = methodBody(updater, "public static boolean apkFileIntact(File file)");
    check(count(intactBody, "openReadNoFollow(file)") == 1
            && !intactBody.contains("isSymlink(file)")
            && !intactBody.contains("file.isFile()")
            && !intactBody.contains("FileChannel.open(")
            && intactBody.indexOf("regularNoFollow(file)") < intactBody.indexOf("openReadNoFollow(file)")
            && intactBody.lastIndexOf("regularNoFollow(file)") > intactBody.indexOf("openReadNoFollow(file)"),
        "apkFileIntact does a single NOFOLLOW_LINKS open with regularNoFollow checked before and after it");
    check(updater.contains("StandardOpenOption.CREATE_NEW,")
            && !updater.contains("StandardOpenOption.TRUNCATE_EXISTING")
            && count(methodBody(updater, "static long downloadFromConnection(\n      HttpURLConnection c,\n      File dst,\n      String expectedSha256,\n      long expectedSize,\n      ProgressListener listener,\n      long deadlineNanos,\n      PartOpener opener)"), "existsNoFollow(part)") >= 3,
        "downloadToFile pre-deletes any .part entry, re-checks it and opens with CREATE_NEW (no TRUNCATE_EXISTING)");

    File root = new File(System.getProperty("java.io.tmpdir"), "padguard-v018-" + System.nanoTime());
    check(root.mkdirs() || root.isDirectory(), "scratch dir");
    File goodZip = new File(root, "PadGuard-0.1.8.apk");
    try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new FileOutputStream(goodZip))) {
      z.putNextEntry(new java.util.zip.ZipEntry("classes.dex"));
      z.write("dex-bytes".getBytes(StandardCharsets.US_ASCII));
      z.closeEntry();
    }
    check(AppUpdater.isRegularNoFollow(goodZip) && AppUpdater.apkFileIntact(goodZip),
        "a real ZIP is a regular file and intact");
    check(!AppUpdater.isRegularNoFollow(root) && !AppUpdater.apkFileIntact(root),
        "a directory is not a regular file (regularNoFollow / apkFileIntact refuse it)");
    boolean dirHashRefused = false;
    try {
      AppUpdater.sha256Hex(root);
    } catch (IOException e) {
      dirHashRefused = e.getMessage() != null && e.getMessage().contains("not a regular file");
    }
    check(dirHashRefused, "sha256Hex refuses a directory before opening it");
    String zipSha = AppUpdater.sha256Hex(goodZip);
    check(!AppUpdater.verifySha256(root, zipSha), "verifySha256 refuses a directory");
    check(AppUpdater.verifySha256(goodZip, zipSha), "verifySha256 still accepts the regular file");
    check(!AppUpdater.isRegularNoFollow(null) && !AppUpdater.apkFileIntact(null), "null is never a regular file");

    // --- 4. downloadToFile: hard-linked .part pre-deleted, target untouched, fresh file created ---
    File dir = new File(root, "updates");
    check(dir.mkdirs() || dir.isDirectory(), "updates dir");
    File victim = new File(root, "victim.txt");
    writeText(victim, "VICTIM-CONTENT");
    File dst = new File(dir, "PadGuard-0.1.8.apk");
    File part = new File(dir, "PadGuard-0.1.8.apk.part");
    boolean hardLinksWork = true;
    try {
      Files.createLink(part.toPath(), victim.toPath());
    } catch (UnsupportedOperationException | IOException e) {
      hardLinksWork = false;
    }
    check(hardLinksWork, "the filesystem supports hard links for the v0.1.8 audit");
    check(Files.isSameFile(part.toPath(), victim.toPath()), "fixture: .part is a hard link to the victim file");
    long n1 = AppUpdater.downloadToFile(
        new FakeHttp(200, new ByteArrayInputStream("NEW-APK".getBytes(StandardCharsets.UTF_8))), dst);
    check(n1 == 7 && dst.isFile() && !AppUpdater.isSymlink(dst) && "NEW-APK".equals(readText(dst)),
        "downloadToFile replaces a hard-linked .part with the fresh download");
    check("VICTIM-CONTENT".equals(readText(victim)),
        "the victim behind the hard-linked .part is never truncated or overwritten");
    check(!part.exists(), "no .part entry is left behind after the rename");
    try {
      long nlink = ((Number) Files.getAttribute(dst.toPath(), "unix:nlink")).longValue();
      check(nlink == 1L, "the downloaded APK is a fresh, singly-linked file (nlink=1, got " + nlink + ")");
    } catch (UnsupportedOperationException | IllegalArgumentException | IOException ignored) {
      // unix:nlink is not available on this platform — the victim check above already proves it
    }
    writeText(part, "STALE-PART");
    long n2 = AppUpdater.downloadToFile(
        new FakeHttp(200, new ByteArrayInputStream("NEW-APK-2".getBytes(StandardCharsets.UTF_8))), dst);
    check(n2 == 9 && "NEW-APK-2".equals(readText(dst)) && !part.exists(),
        "a regular pre-existing .part is deleted and the new one created fresh (CREATE_NEW)");
    try {
      File symPart = new File(dir, "PadGuard-0.1.8.apk.part");
      Files.createSymbolicLink(symPart.toPath(), victim.toPath());
      long n3 = AppUpdater.downloadToFile(
          new FakeHttp(200, new ByteArrayInputStream("NEW-APK-3".getBytes(StandardCharsets.UTF_8))), dst);
      check(n3 == 9 && "NEW-APK-3".equals(readText(dst)) && "VICTIM-CONTENT".equals(readText(victim)),
          "a symbolic-link .part is still unlinked and never followed (victim untouched)");
    } catch (UnsupportedOperationException | IOException e) {
      check(false, "symlink .part fixture could not be created: " + e);
    }

    // --- 5. UpdateFileProvider.openFile: Os.open O_NOFOLLOW + fstat S_ISREG + dup ---
    String provider = read("src/dev/warage/padguard/UpdateFileProvider.java");
    String openFile = methodBody(provider, "public ParcelFileDescriptor openFile(Uri uri, String mode)");
    check(openFile.contains("Os.open(")
            && openFile.contains("OsConstants.O_RDONLY | OsConstants.O_NOFOLLOW | OsConstants.O_CLOEXEC")
            && openFile.contains("StructStat st = Os.fstat(fd);")
            && openFile.contains("if (!OsConstants.S_ISREG(st.st_mode))")
            && openFile.contains("return ParcelFileDescriptor.dup(fd);")
            && openFile.contains("Os.close(fd);")
            && !provider.contains("ParcelFileDescriptor.open("),
        "UpdateFileProvider.openFile opens O_RDONLY|O_NOFOLLOW|O_CLOEXEC, checks fstat S_ISREG, dups the fd and closes the original");
    check(openFile.indexOf("Os.open(") < openFile.indexOf("Os.fstat(fd)")
            && openFile.indexOf("Os.fstat(fd)") < openFile.indexOf("ParcelFileDescriptor.dup(fd)")
            && openFile.indexOf("ParcelFileDescriptor.dup(fd)") < openFile.indexOf("Os.close(fd)")
            && openFile.indexOf("if (file == null) throw new FileNotFoundException(") < openFile.indexOf("Os.open("),
        "open -> fstat -> dup -> close order, after resolveApk refused missing/outside updates");

    // --- 6. version pins ---
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is bumped to versionCode 23 / versionName 0.1.13");
    check(updater.contains("public static final String USER_AGENT = \"PadGuard/1.0.1\";"), "User-Agent is PadGuard/1.0.1");
  }

  /**
   * v0.1.9 audit: AppUpdater recognises the v0.1.9 release (API JSON + web fallback naming),
   * treats it as newer than v0.1.8, and the USER_AGENT / manifest version pins match.
   */
  private static void v019Audit() throws Exception {
    StringBuilder digest = new StringBuilder();
    for (int i = 0; i < 64; i++) digest.append('b');
    String json =
        "{\"tag_name\":\"v0.1.9\",\"name\":\"PadGuard v0.1.9\",\"draft\":false,\"prerelease\":false,"
            + "\"html_url\":\"https://github.com/WaraGe/PadGuard/releases/tag/v0.1.9\","
            + "\"body\":\"# PadGuard v0.1.9\\n\\n- ADB mode max32 note\\n\\n- Dialog scroll cap\\n\","
            + "\"assets\":["
            + "{\"name\":\"PadGuard-0.1.9.apk\",\"size\":452000,"
            + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.1.9/PadGuard-0.1.9.apk\","
            + "\"digest\":\"sha256:" + digest + "\"},"
            + "{\"name\":\"PadGuard-0.1.9.apk.sha256\",\"size\":84,"
            + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.1.9/PadGuard-0.1.9.apk.sha256\"}"
            + "]}";
    AppUpdater.Release rel = AppUpdater.parseLatestRelease(json);
    eq("v0.1.9", rel.tagName, "parses the v0.1.9 tag");
    eq("0.1.9", rel.version, "parses version 0.1.9");
    eq("v0.1.9", rel.displayTag(), "displayTag v0.1.9");
    eq("PadGuard-0.1.9.apk", rel.apkName, "picks the v0.1.9 APK asset");
    eq("PadGuard-0.1.9.apk.sha256", rel.shaName, "picks the v0.1.9 .sha256 asset");
    eq(digest.toString(), rel.digestSha256, "reads the API digest for v0.1.9");
    check(rel.apkUrl.endsWith("/releases/download/v0.1.9/PadGuard-0.1.9.apk"),
        "v0.1.9 download URL points at the v0.1.9 tag");
    check(rel.notes().contains("ADB mode max32 note"), "v0.1.9 release notes are summarized for the dialog");
    check(AppUpdater.isNewer("0.1.8", rel.tagName), "v0.1.9 is newer than v0.1.8 (offered to v0.1.8 users)");
    check(!AppUpdater.isNewer("0.1.9", rel.tagName), "v0.1.9 is not newer than itself");
    check(!AppUpdater.isNewer("0.1.10", rel.tagName) && AppUpdater.compareVersions("v0.1.10", "v0.1.9") > 0,
        "v0.1.10 is newer than v0.1.9 (no downgrade offer to a newer build)");
    check(AppUpdater.isNewer("0.1.8", "v0.1.9"), "isNewer(0.1.8, v0.1.9)");
    eq("0.1.9", AppUpdater.upToDateVersion("0.1.9", "v0.1.9"), "upToDateVersion names 0.1.9");
    AppUpdater.Release fb = AppUpdater.fallbackRelease("v0.1.9");
    eq("PadGuard-0.1.9.apk", fb.apkName, "web fallback names PadGuard-0.1.9.apk");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.1.9/PadGuard-0.1.9.apk",
        fb.apkUrl, "web fallback download URL points at the v0.1.9 tag");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "User-Agent is PadGuard/1.0.1");
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is versionCode 23 / versionName 0.1.13");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("public static final String USER_AGENT = \"PadGuard/1.0.1\";"),
        "USER_AGENT constant is PadGuard/1.0.1");
    check(updater.contains("User-Agent: PadGuard/1.0.1"), "AppUpdater javadoc names PadGuard/1.0.1");
  }

  /**
   * v0.1.10 audit: AppUpdater recognises the v0.1.10 release (API JSON + web fallback naming),
   * treats it as newer than v0.1.9 (the landscape popup fix release), and the USER_AGENT /
   * manifest version pins match.
   */
  private static void v0110Audit() throws Exception {
    StringBuilder digest = new StringBuilder();
    for (int i = 0; i < 64; i++) digest.append('c');
    String json =
        "{\"tag_name\":\"v0.1.10\",\"name\":\"PadGuard v0.1.10\",\"draft\":false,\"prerelease\":false,"
            + "\"html_url\":\"https://github.com/WaraGe/PadGuard/releases/tag/v0.1.10\","
            + "\"body\":\"# PadGuard v0.1.10\\n\\n- Landscape popup text fix\\n\\n- CappedScrollView\\n\","
            + "\"assets\":["
            + "{\"name\":\"PadGuard-0.1.10.apk\",\"size\":448000,"
            + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.1.10/PadGuard-0.1.10.apk\","
            + "\"digest\":\"sha256:" + digest + "\"},"
            + "{\"name\":\"PadGuard-0.1.10.apk.sha256\",\"size\":85,"
            + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.1.10/PadGuard-0.1.10.apk.sha256\"}"
            + "]}";
    AppUpdater.Release rel = AppUpdater.parseLatestRelease(json);
    eq("v0.1.10", rel.tagName, "parses the v0.1.10 tag");
    eq("0.1.10", rel.version, "parses version 0.1.10");
    eq("v0.1.10", rel.displayTag(), "displayTag v0.1.10");
    eq("PadGuard-0.1.10.apk", rel.apkName, "picks the v0.1.10 APK asset");
    eq("PadGuard-0.1.10.apk.sha256", rel.shaName, "picks the v0.1.10 .sha256 asset");
    eq(digest.toString(), rel.digestSha256, "reads the API digest for v0.1.10");
    check(rel.apkUrl.endsWith("/releases/download/v0.1.10/PadGuard-0.1.10.apk"),
        "v0.1.10 download URL points at the v0.1.10 tag");
    check(rel.notes().contains("Landscape popup text fix"),
        "v0.1.10 release notes are summarized for the dialog");
    check(AppUpdater.isNewer("0.1.9", rel.tagName), "v0.1.10 is newer than v0.1.9 (offered to v0.1.9 users)");
    check(!AppUpdater.isNewer("0.1.10", rel.tagName), "v0.1.10 is not newer than itself");
    check(!AppUpdater.isNewer("0.1.11", rel.tagName) && AppUpdater.compareVersions("v0.1.11", "v0.1.10") > 0,
        "v0.1.11 is newer than v0.1.10 (no downgrade offer to a newer build)");
    check(AppUpdater.isNewer("0.1.9", "v0.1.10"), "isNewer(0.1.9, v0.1.10)");
    eq("0.1.10", AppUpdater.upToDateVersion("0.1.10", "v0.1.10"), "upToDateVersion names 0.1.10");
    AppUpdater.Release fb = AppUpdater.fallbackRelease("v0.1.10");
    eq("PadGuard-0.1.10.apk", fb.apkName, "web fallback names PadGuard-0.1.10.apk");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.1.10/PadGuard-0.1.10.apk",
        fb.apkUrl, "web fallback download URL points at the v0.1.10 tag");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "User-Agent is PadGuard/1.0.1");
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is versionCode 23 / versionName 0.1.13");
    check(eq3(manifest, 4), "manifest still declares exactly three permissions");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("public static final String USER_AGENT = \"PadGuard/1.0.1\";"),
        "USER_AGENT constant is PadGuard/1.0.1");
    check(updater.contains("User-Agent: PadGuard/1.0.1"), "AppUpdater javadoc names PadGuard/1.0.1");
  }

  private static boolean eq3(String manifest, int want) {
    int n = 0, i = 0;
    while ((i = manifest.indexOf("uses-permission", i)) >= 0) {
      n++;
      i += 1;
    }
    return n == want;
  }

  private static void assertEqualsHtml(String want, String page, String label) throws IOException {
    String got = rt(page);
    check(want == null ? got == null : want.equals(got), label + " (want " + want + ", got " + got + ")");
  }

  /**
   * v0.1.0 audit: readHtmlTag never returns a tag fragment cut off by the scan budget (the NextStop
   * v0.0.9 lesson), skips HTML comments / declarations / processing instructions for both the
   * canonical element and the first-link fallback, respects quoted '>' in attributes, and stays
   * linear on hostile pages (MAX_TAG_BYTES, comment cache); plus re-checks of the strict sha256sum
   * parser, the 64-level release JSON limit and the pending-install slot / cache pruning rules.
   */
  /**
   * v0.1.11 audit: progress formatting (known vs unknown Content-Length), .part size + SHA-256
   * verification before the atomic replace, preserving the previous verified APK on every
   * failure, and the one-tap retry UI wiring.
   */
  private static void v0111Audit() throws Exception {
    // ---- 1. UpdateProgress formatting
    check(!UpdateProgress.isDeterminate(0) && !UpdateProgress.isDeterminate(-1)
            && UpdateProgress.isDeterminate(1) && UpdateProgress.isDeterminate(5_000_000),
        "isDeterminate: only a positive total is known");
    eq(-1, UpdateProgress.percent(50, 0), "unknown total -> -1 percent");
    eq(-1, UpdateProgress.percent(50, -5), "negative total -> -1 percent");
    eq(0, UpdateProgress.percent(0, 100), "0/100 -> 0%");
    eq(50, UpdateProgress.percent(50, 100), "50/100 -> 50%");
    eq(100, UpdateProgress.percent(100, 100), "100/100 -> 100%");
    eq(100, UpdateProgress.percent(150, 100), "over total clamps to 100%");
    eq(0, UpdateProgress.percent(-5, 100), "negative done clamps to 0%");
    eq("0 B", UpdateProgress.size(0), "0 bytes -> 0 B");
    eq("1.57 MB", UpdateProgress.size(1_572_864), "1,572,864 bytes -> 1.57 MB (decimal)");
    eq("", UpdateProgress.size(-9), "negative bytes -> empty size");
    eq("0% · 0 B / 1.05 MB", UpdateProgress.format(0, 1_048_576), "0% progress format (decimal)");
    eq("50% · 524 KB / 1.05 MB", UpdateProgress.format(524_288, 1_048_576), "50% progress format (decimal KB/MB)");
    eq("100% · 1.05 MB / 1.05 MB", UpdateProgress.format(1_048_576, 1_048_576), "100% progress format");
    eq("", UpdateProgress.format(10, 0), "unknown total -> empty known-format string");
    eq("", UpdateProgress.format(10, -1), "unknown Content-Length -> empty known-format string");
    check(UpdateProgress.format(1_048_576, 1_048_576).matches("\\d{1,3}% · .+ / .+"),
        "progress format matches 'XX% · <size> / <size>' in decimal units");

    // ---- 2. Content-Length parsing
    eq(123L, AppUpdater.parseContentLength("123"), "parse Content-Length 123");
    eq(42L, AppUpdater.parseContentLength(" 42 "), "trimmed Content-Length");
    eq(0L, AppUpdater.parseContentLength("0"), "zero Content-Length is valid");
    for (String bad : new String[] {null, "", "  ", "abc", "-5", "12,3", "12 3", "999999999999999999999"}) {
      eq(-1L, AppUpdater.parseContentLength(bad), "invalid Content-Length -> -1: " + bad);
    }

    File root = new File(System.getProperty("java.io.tmpdir"), "padguard-v0111-" + System.nanoTime());
    check(root.mkdirs() || root.isDirectory(), "scratch dir");
    final byte[] newBytes = "NEW-APK".getBytes(StandardCharsets.UTF_8);
    final String newSha = AppUpdater.sha256Hex(newBytes);
    final String otherSha = AppUpdater.sha256Hex("OTHER".getBytes(StandardCharsets.UTF_8));

    // ---- 3. public downloadVerified against a real local HTTP server (known Content-Length)
    File dst = new File(root, "PadGuard-0.1.11.apk");
    File part = new File(dst.getAbsolutePath() + ".part");
    writeText(dst, "OLD-VERIFIED");
    final List<long[]> events = new ArrayList<>();
    final boolean[] verifying = {false};
    AppUpdater.ProgressListener l =
        new AppUpdater.ProgressListener() {
          @Override public void onProgress(long done, long total) { events.add(new long[] {done, total}); }
          @Override public void onVerifying() { verifying[0] = true; }
        };
    try (ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      Thread server = new Thread(() -> {
        try (Socket sock = ss.accept()) {
          InputStream in = sock.getInputStream();
          byte[] buf = new byte[1024];
          StringBuilder req = new StringBuilder();
          int n;
          while ((n = in.read(buf)) != -1) {
            req.append(new String(buf, 0, n, StandardCharsets.ISO_8859_1));
            if (req.indexOf("\r\n\r\n") >= 0) break;
          }
          OutputStream out = sock.getOutputStream();
          out.write("HTTP/1.1 200 OK\r\nContent-Length: 7\r\nConnection: close\r\n\r\n"
              .getBytes(StandardCharsets.ISO_8859_1));
          out.write(newBytes);
          out.flush();
        } catch (IOException ignored) {
        }
      });
      server.setDaemon(true);
      server.start();
      long got = AppUpdater.downloadVerified(
          "http://127.0.0.1:" + port + "/apk", dst, newSha, newBytes.length, l);
      check(got == 7 && "NEW-APK".equals(readText(dst)),
          "downloadVerified verifies and atomically replaces the existing APK");
      check(!part.exists(), "no .part file is left after a verified replace");
      check(verifying[0], "onVerifying is called before the SHA-256 check");
      check(!events.isEmpty() && events.get(0)[1] == 7 && events.get(events.size() - 1)[0] == 7
              && events.get(events.size() - 1)[1] == 7,
          "known Content-Length reports progress with total 7 and final 7/7");
      check("100% · 7 B / 7 B".equals(UpdateProgress.format(7, 7)),
          "final known progress formats as 100% · <size> / <size> (decimal)");
    }

    // ---- 4. every failure keeps the previous verified APK and leaves no .part
    final class H extends HttpURLConnection {
      final int code;
      final InputStream body;
      final String contentLength;
      H(int code, InputStream body, String contentLength) throws IOException {
        super(new URL("http://127.0.0.1/fake"));
        this.code = code;
        this.body = body;
        this.contentLength = contentLength;
      }
      @Override public String getHeaderField(String name) {
        return "Content-Length".equalsIgnoreCase(name) ? contentLength : null;
      }
      @Override public void disconnect() {}
      @Override public boolean usingProxy() { return false; }
      @Override public void connect() {}
      @Override public int getResponseCode() { return code; }
      @Override public InputStream getInputStream() { return body; }
    }

    // SHA-256 mismatch: .part deleted, old APK untouched, verifying notified
    writeText(dst, "OLD-VERIFIED");
    final boolean[] v2 = {false};
    final List<long[]> e2 = new ArrayList<>();
    AppUpdater.ProgressListener l2 =
        new AppUpdater.ProgressListener() {
          @Override public void onProgress(long done, long total) { e2.add(new long[] {done, total}); }
          @Override public void onVerifying() { v2[0] = true; }
        };
    boolean shaMismatch = false;
    try {
      AppUpdater.downloadToFile(
          new H(200, new ByteArrayInputStream(newBytes), "7"), dst, otherSha, 7, l2);
    } catch (IOException e) {
      shaMismatch = e.getMessage() != null && e.getMessage().contains("SHA-256 mismatch");
    }
    check(shaMismatch && "OLD-VERIFIED".equals(readText(dst)) && !part.exists(),
        "SHA-256 mismatch deletes only .part and preserves the previous verified APK");
    check(v2[0], "verifying callback fired before the SHA-256 mismatch rejection");

    // size mismatch (expected asset size): rejected before SHA, old APK kept
    final boolean[] v3 = {false};
    AppUpdater.ProgressListener l3 =
        new AppUpdater.ProgressListener() {
          @Override public void onProgress(long done, long total) {}
          @Override public void onVerifying() { v3[0] = true; }
        };
    boolean sizeMismatch = false;
    try {
      AppUpdater.downloadToFile(
          new H(200, new ByteArrayInputStream(newBytes), "7"), dst, newSha, 99, l3);
    } catch (IOException e) {
      sizeMismatch = e.getMessage() != null && e.getMessage().contains("APK size mismatch");
    }
    check(sizeMismatch && "OLD-VERIFIED".equals(readText(dst)) && !part.exists() && !v3[0],
        "expected-size mismatch aborts before hashing and preserves the old APK");

    // Content-Length says 10 but body ends at 7 -> incomplete download, old APK kept
    boolean incomplete = false;
    try {
      AppUpdater.downloadToFile(
          new H(200, new ByteArrayInputStream(newBytes), "10"), dst, null, 0, null);
    } catch (IOException e) {
      incomplete = e.getMessage() != null && e.getMessage().contains("short read");
    }
    check(incomplete && "OLD-VERIFIED".equals(readText(dst)) && !part.exists(),
        "a body shorter than Content-Length is rejected as incomplete and keeps the old APK");

    // Content-Length over 64 MB is refused before writing anything
    boolean oversized = false;
    try {
      AppUpdater.downloadToFile(
          new H(200, new ByteArrayInputStream(newBytes), String.valueOf(AppUpdater.MAX_APK_BYTES + 1)),
          dst, null, 0, null);
    } catch (IOException e) {
      oversized = e.getMessage() != null && e.getMessage().contains("64 MB");
    }
    check(oversized && "OLD-VERIFIED".equals(readText(dst)) && !part.exists(),
        "an oversized Content-Length is refused before writing and keeps the old APK");

    // unknown Content-Length: indeterminate progress (total -1), still size+hash verified
    File dstUnknown = new File(root, "PadGuard-unknown.apk");
    final List<long[]> eUnknown = new ArrayList<>();
    AppUpdater.ProgressListener lUnknown =
        new AppUpdater.ProgressListener() {
          @Override public void onProgress(long done, long total) { eUnknown.add(new long[] {done, total}); }
        };
    long unknownBytes = AppUpdater.downloadToFile(
        new H(200, new ByteArrayInputStream(newBytes), null), dstUnknown, newSha, 7, lUnknown);
    check(unknownBytes == 7 && "NEW-APK".equals(readText(dstUnknown)),
        "unknown Content-Length still verifies and writes the APK");
    check(!eUnknown.isEmpty() && eUnknown.get(eUnknown.size() - 1)[1] == -1
            && !UpdateProgress.isDeterminate(eUnknown.get(0)[1])
            && "".equals(UpdateProgress.format(eUnknown.get(0)[0], eUnknown.get(0)[1])),
        "unknown Content-Length reports total -1 so the UI uses the indeterminate fallback");

    // ---- 5. retry: failure keeps OLD, next attempt with the right hash replaces it
    writeText(dst, "OLD-VERIFIED");
    boolean firstFailed = false;
    try {
      AppUpdater.downloadToFile(
          new H(200, new ByteArrayInputStream(newBytes), "7"), dst, otherSha, 7, null);
    } catch (IOException e) {
      firstFailed = true;
    }
    check(firstFailed && "OLD-VERIFIED".equals(readText(dst)), "retry fixture: first attempt fails, old APK kept");
    long retried = AppUpdater.downloadToFile(
        new H(200, new ByteArrayInputStream(newBytes), "7"), dst, newSha, 7, null);
    check(retried == 7 && "NEW-APK".equals(readText(dst)) && !part.exists(),
        "retrying the same destination with the correct hash replaces the old APK atomically");

    // a failed download with no previous APK leaves neither dst nor .part
    File fresh = new File(root, "PadGuard-fresh.apk");
    boolean freshFailed = false;
    try {
      AppUpdater.downloadToFile(
          new H(200, new ByteArrayInputStream(newBytes), "7"), fresh, otherSha, 7, null);
    } catch (IOException e) {
      freshFailed = true;
    }
    check(freshFailed && !fresh.exists() && !new File(fresh.getAbsolutePath() + ".part").exists(),
        "a failed first download leaves neither the APK nor a .part file");

    // ---- 6. MainActivity wiring: progress UI, throttling, retry button and persisted failure
    String mainSrc = read("src/dev/warage/padguard/MainActivity.java");
    String updaterSrc = read("src/dev/warage/padguard/AppUpdater.java");
    check(updaterSrc.contains("public static long downloadVerified(")
            && updaterSrc.indexOf("sha256Hex(part)") > 0
            && updaterSrc.indexOf("sha256Hex(part)") < updaterSrc.lastIndexOf("part.renameTo(dst)")
            && updaterSrc.contains("short read ") && updaterSrc.contains("APK size mismatch"),
        "downloadVerified checks size and SHA-256 of .part before the atomic rename");
    String startUpdate = methodBody(mainSrc, "private void startUpdate(final AppUpdater.Release rel)");
    check(startUpdate.contains("AppUpdater.downloadVerified(rel.apkUrl, apk, expected, rel.apkSize, progress, retryListener)")
            && startUpdate.contains("noteUpdateProgress(done, total);")
            && startUpdate.indexOf("AppUpdater.verifySha256(apk, expected)")
                < startUpdate.indexOf("AppUpdater.pruneUpdateDownloads(dir, apk.getName());"),
        "startUpdate downloads through downloadVerified with throttled progress, verifies, then prunes");
    String delivery = methodBody(mainSrc, "private UpdateDelivery updateDelivery()");
    check(delivery.contains("public void onProgress(long done, long total)")
            && delivery.contains("applyUpdateProgressUi();")
            && delivery.contains("updateFailed = !ok;"),
        "updateDelivery repaints the snapshot progress and records failure");
    String card = methodBody(mainSrc, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("progress.setIndeterminate(false)")
            && card.contains("progress.setIndeterminate(true)")
            && card.contains("UpdateProgress.barState(true, updateDownloadCanceling, dlp.done, dlp.total)")
            && card.contains("progress.setProgressDrawable(new Views.SolidBar(this))")
            && card.contains("Views.primaryButton(retryRow, Lang.t(\"update_retry\"), this::onRetryUpdateClick)"),
        "the update card shows determinate/indeterminate progress (v0.3.7 barState + SolidBar) and the one-tap retry button");
    String retry = methodBody(mainSrc, "private void onRetryUpdateClick()");
    check(retry.contains("startUpdate(rel);") && retry.contains("checkThenInstall();"),
        "retry restarts the known release download or check-then-install");
    check(mainSrc.contains("private static final String P_UPDATE_FAILED = \"update_failed\";")
            && mainSrc.contains("updateFailed = prefBool(p, P_UPDATE_FAILED, false);")
            && mainSrc.contains(".putBoolean(P_UPDATE_FAILED, updateFailed)")
            && mainSrc.contains("updateFailed = true;"),
        "failure state is persisted so the retry button survives rotation/restart");
    String ui = methodBody(mainSrc, "private void applyUpdateProgressUi()");
    check(ui.contains("UpdateProgress.barState(updateDownloading, updateDownloadCanceling, p.done, p.total)")
            && ui.contains("updateProgressBar.setProgress(bar)")
            && ui.contains("updateProgressBar.setIndeterminate(true)")
            && ui.contains("updateStatusView.setText(updateStatusText())"),
        "progress updates repaint the bar (v0.3.7 barState) and status text in place");

    // ---- 7. AppUpdater recognises the v0.1.12 release (API JSON + web fallback naming)
    String apkSha = "a7e86aeccb12becda5b7208cf8a345367b98bd401c81bf28d8f07ca53778ac33";
    String api =
        "{\"tag_name\":\"v0.1.12\",\"name\":\"PadGuard v0.1.12\",\"draft\":false,\"prerelease\":false,"
            + "\"html_url\":\"https://github.com/WaraGe/PadGuard/releases/tag/v0.1.12\","
            + "\"body\":\"# PadGuard v0.1.12\\n\\n- **Compact 38 dp buttons**\\n\\n- Update popup typography\\n\","
            + "\"assets\":[{\"name\":\"PadGuard-0.1.12.apk\",\"size\":466843,"
            + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.1.12/PadGuard-0.1.12.apk\","
            + "\"digest\":\"sha256:" + apkSha + "\"},"
            + "{\"name\":\"PadGuard-0.1.12.apk.sha256\",\"size\":86,"
            + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.1.12/PadGuard-0.1.12.apk.sha256\"}]}";
    AppUpdater.Release rel12 = AppUpdater.parseLatestRelease(api);
    eq("v0.1.12", rel12.tagName, "parses the v0.1.12 tag");
    eq("0.1.12", rel12.version, "parses version 0.1.12");
    eq("PadGuard-0.1.12.apk", rel12.apkName, "picks the v0.1.12 APK asset");
    eq("PadGuard-0.1.12.apk.sha256", rel12.shaName, "picks the v0.1.12 .sha256 asset");
    eq(apkSha, rel12.digestSha256, "reads the API digest for v0.1.12");
    check(rel12.apkSize == 466843L, "reads the v0.1.12 APK size");
    check(rel12.apkUrl.endsWith("/releases/download/v0.1.12/PadGuard-0.1.12.apk"),
        "v0.1.12 download URL points at the v0.1.12 tag");
    check(rel12.notes().contains("Compact 38 dp buttons") && !rel12.notes().contains("**"),
        "v0.1.12 release notes are summarized cleanly for the dialog");
    check(AppUpdater.isNewer("0.1.11", rel12.tagName), "v0.1.12 is newer than v0.1.11 (offered to v0.1.11 users)");
    check(!AppUpdater.isNewer("0.1.12", rel12.tagName), "v0.1.12 is not newer than itself");
    eq("0.1.12", AppUpdater.upToDateVersion("0.1.12", "v0.1.12"), "upToDateVersion names 0.1.12");
    AppUpdater.Release fb12 = AppUpdater.fallbackRelease("v0.1.12");
    eq("PadGuard-0.1.12.apk", fb12.apkName, "web fallback names PadGuard-0.1.12.apk");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.1.12/PadGuard-0.1.12.apk",
        fb12.apkUrl, "web fallback download URL points at the v0.1.12 tag");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "User-Agent is PadGuard/1.0.1");
  }

  /**
   * v0.1.12 audit: strict JSON unicode escapes (exactly four ASCII hex digits — no sign, no
   * full-width/Arabic-Indic digits), raw control characters rejected inside JSON strings, inline
   * markdown stripped from the update popup notes, and the v0.1.12 release recognised by name.
   */
  private static void v0112Audit() throws Exception {
    // ---- 1. unicode escapes: exactly four ASCII hex digits
    AppUpdater.Release ok =
        AppUpdater.parseLatestRelease(
            "{\"tag_name\":\"v2.2.0\",\"body\":\"A\\u0042C \\u00e9 \\uFF21\"}");
    eq("ABC é Ａ", ok.body, "valid unicode escapes decode (ASCII, Latin-1, full-width BMP)");
    for (String bad : new String[] {
      "\\u+041", "\\u-041", "\\u 041", "\\u００４１", "\\u٠٠٤١", "\\u04", "\\uGHIJ", "\\u12G4"
    }) {
      boolean threw = false;
      try {
        AppUpdater.parseLatestRelease("{\"tag_name\":\"v2.2.0\",\"body\":\"" + bad + "\"}");
      } catch (IOException expected) {
        threw = true;
      }
      check(threw, "non-JSON unicode escape rejected: " + bad);
    }
    // a surrogate pair written as two valid escapes still decodes (raw chars built at runtime)
    String emoji = new String(Character.toChars(0x1F600));
    String pairEsc = "\\u" + "D83D\\u" + "DE00";
    eq(emoji,
        AppUpdater.parseLatestRelease("{\"tag_name\":\"v2.2.0\",\"body\":\"" + pairEsc + "\"}").body,
        "surrogate pair written as two valid escapes still decodes");

    // ---- 2. raw control characters inside a JSON string are malformed (RFC 8259)
    for (char ctrl : new char[] {0x00, 0x01, 0x09, 0x0A, 0x0D, 0x1F}) {
      boolean threw = false;
      try {
        AppUpdater.parseLatestRelease("{\"tag_name\":\"v2.2.0\",\"body\":\"a" + ctrl + "b\"}");
      } catch (IOException expected) {
        threw = true;
      }
      check(threw, "raw control character U+" + Integer.toHexString(ctrl) + " in a JSON string is rejected");
    }
    eq("a\tb\nc\\d",
        AppUpdater.parseLatestRelease("{\"tag_name\":\"v2.2.0\",\"body\":\"a\\tb\\nc\\\\d\"}").body,
        "escaped \\t, \\n and \\\\ still decode");
    check(AppUpdater.parseLatestRelease("{\"tag_name\":\"v2.2.0\",\"body\":\"ok\"}").body.equals("ok"),
        "ordinary strings parse unchanged");
    // a valid release with notes containing markdown is still parsed
    AppUpdater.Release md =
        AppUpdater.parseLatestRelease(
            "{\"tag_name\":\"v2.3.0\",\"body\":\"# PadGuard v0.1.12\\n\\n- **굵게** `code` 그대로\\n- plain line\\n\"}");
    String notes = md.notes();
    check(notes.contains("굵게 code 그대로") && !notes.contains("*") && !notes.contains("`"),
        "summarizeNotes strips ** bold and backticks: " + notes);
    check(notes.contains("- plain line"), "plain bullet lines are kept as written");
    eq("", AppUpdater.summarizeNotes("**Only bold**", 0), "maxLines 0 still returns empty");
    eq("**", "**", "sanity");

    // ---- 3. manifest + User-Agent + version pins
    String manifest = readText("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is versionCode 23 / versionName 0.1.13");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "User-Agent is PadGuard/1.0.1");
  }

  /**
   * v0.1.13 audit — cross-app catches from PadRemote v0.1.11, PayCal v0.2.8–9 and NextStop
   * v0.1.12–13: update-popup summary rules (table separators, horizontal rules, | a | b | → a · b,
   * viewport/font-scale character limit, surrogate-safe cuts), progress clamping / percent
   * overflow / final-callback throttle, projection sanitisation (invisible-only columns),
   * Diagnostic emoji cut, SettingsGroups isNewer status and version bumps.
   */
  private static void v0113Audit() throws Exception {
    String emoji = new String(Character.toChars(0x1F600));
    String loneHi = "\uD83D";
    String loneLo = "\uDE00";

    // ---- 1. summarizeNotes: table separators, horizontal rules, table rows
    String body =
        "# PadGuard v0.1.13\n\n"
            + "|---|:--:|---:|\n"
            + "| 항목 | 이전 | 지금 |\n"
            + "| 버튼 | 50 dp | 38 dp |\n"
            + "---\n***\n___\n- - -\n"
            + "- **굵게** `코드` 일반\n";
    String s1 = AppUpdater.summarizeNotes(body, 6);
    check(!s1.contains("|---") && !s1.contains(":--") && !s1.contains("\n---") && !s1.contains("***")
            && !s1.contains("___") && !s1.contains("- - -"),
        "table separator rows and horizontal rules are dropped from the popup summary: " + s1);
    check(s1.contains("항목 · 이전 · 지금") && s1.contains("버튼 · 50 dp · 38 dp"),
        "a table row folds into 'a · b': " + s1);
    check(s1.contains("- 굵게 코드 일반"), "bold and backticks are still stripped after the table fold: " + s1);
    check(AppUpdater.isMarkdownRule("|---|---|") && AppUpdater.isMarkdownRule("| :--- | ---: |")
            && AppUpdater.isMarkdownRule("---") && AppUpdater.isMarkdownRule("***")
            && AppUpdater.isMarkdownRule("___") && AppUpdater.isMarkdownRule("- - -")
            && !AppUpdater.isMarkdownRule("- 평범한 목록") && !AppUpdater.isMarkdownRule("| a | b |")
            && !AppUpdater.isMarkdownRule("--- 제목 아님"),
        "isMarkdownRule distinguishes formatting rules from content");
    eq("a · b", AppUpdater.tableRow("| a | b |"), "tableRow keeps non-empty cells in order");
    eq("a · c", AppUpdater.tableRow("| a |  | c |"), "tableRow skips empty cells");
    eq("", AppUpdater.tableRow("|  |  |"), "tableRow of only blanks is empty");

    // ---- 2. unpaired surrogates and surrogate-safe cuts
    eq("서면  제목", AppUpdater.stripLoneSurrogates("서면 " + loneHi + " 제목"),
        "stripLoneSurrogates drops a lone high surrogate");
    eq("서면  제목", AppUpdater.stripLoneSurrogates("서면 " + loneLo + " 제목"),
        "stripLoneSurrogates drops a lone low surrogate");
    eq("A" + emoji + "B", AppUpdater.stripLoneSurrogates("A" + emoji + "B"),
        "stripLoneSurrogates keeps a valid surrogate pair");
    check(!AppUpdater.stripLoneSurrogates("\uD83D").contains("\uD83D"), "lone high only -> empty");
    // v0.2.5: summarizeNotes cleans each line with Diagnostic.clean, which drops the lone
    // surrogate and collapses the double space into one.
    check(AppUpdater.summarizeNotes("ok " + loneHi + " line", 6).equals("ok line"),
        "summarizeNotes removes a lone surrogate left by a broken escape");
    String a138 = repeat('A', 138);
    String cutLine = AppUpdater.cutWithEllipsis(a138 + emoji + "BBBB", 140);
    check(cutLine.equals(a138 + "…") && !hasLoneSurrogate(cutLine) && cutLine.length() <= 140,
        "cutWithEllipsis steps back before a split surrogate pair (" + cutLine.length() + ")");
    String cutLine2 = AppUpdater.cutWithEllipsis(a138 + "C" + emoji + "BB", 140);
    check(!hasLoneSurrogate(cutLine2) && cutLine2.length() <= 140 && cutLine2.endsWith("…"),
        "cutWithEllipsis with the pair fully before the boundary keeps it whole");
    check(AppUpdater.cutWithEllipsis("short", 10).equals("short"), "cutWithEllipsis keeps short text untouched");
    eq("…", AppUpdater.cutWithEllipsis("longer text", 1), "cutWithEllipsis with max 1 is a bare ellipsis");
    String noteCut = AppUpdater.summarizeNotes(a138 + emoji + "BBBBBBBBBB", 6);
    check(!hasLoneSurrogate(noteCut) && noteCut.endsWith("…") && noteCut.length() <= 140,
        "a 140-unit notes line is cut without leaving half an emoji (" + noteCut.length() + ")");

    // ---- 3. viewport / font-scale character limit
    StringBuilder longBody = new StringBuilder();
    for (int i = 0; i < 40; i++) {
      longBody.append("- 항목 ").append(i).append(" 내용이 아주 길게 이어지는 릴리스 노트 줄입니다 — 경계 검사용 문장 ")
          .append(repeat('가', 40)).append(emoji).append("\n");
    }
    for (int limit : new int[] {160, 210, 300, 320, 400, 480}) {
      String limited = AppUpdater.summarizeNotes(longBody.toString(), 6, limit);
      check(limited.length() <= limit && limited.endsWith("…") && !hasLoneSurrogate(limited),
          "summarizeNotes(maxChars=" + limit + ") stays inside the limit with an ellipsis ("
              + limited.length() + ")");
    }
    // cut boundary landing on an emoji: 18 chars + emoji + more, limit 20
    String emojiBoundary = "123456789012345678" + emoji + "abcdef";
    String bound = AppUpdater.summarizeNotes(emojiBoundary, 6, 20);
    check(!hasLoneSurrogate(bound) && bound.length() <= 20 && bound.endsWith("…"),
        "the overall maxChars cut never leaves half an emoji (" + bound + ")");
    // a trailing newline before the ellipsis is trimmed
    String twoLines = "123456789012345678\nsecond line that is much longer";
    String trimmed = AppUpdater.summarizeNotes(twoLines, 6, 20);
    check(trimmed.equals("123456789012345678…"), "a newline right before the ellipsis is trimmed: " + trimmed);
    eq("x", AppUpdater.summarizeNotes("x", 6, -5), "a negative char limit means no overall cap");
    eq(AppUpdater.summarizeNotes("line one\nline two", 6), AppUpdater.summarizeNotes("line one\nline two", 6, 0),
        "maxChars 0 means no overall character cap");
    AppUpdater.Release rel = AppUpdater.fallbackRelease("v0.1.13");
    check(rel.notes(50).length() <= 50 || rel.notes(50).isEmpty(), "Release.notes(maxChars) exists");
    StringBuilder bigBody = new StringBuilder();
    for (int i = 0; i < 20; i++) {
      bigBody.append("- 항목 설명이 아주 아주 길게 이어지는 릴리스 노트의 한 줄입니다\\n");
    }
    AppUpdater.Release big =
        AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.1.13\",\"body\":\"" + bigBody + "\"}");
    String capped = big.notes(160);
    check(big.notes().length() > 160 && capped.length() <= 160 && capped.endsWith("…"),
        "Release.notes(maxChars) caps the summary to the viewport limit (" + capped.length() + ")");

    // where the limit sits on the 6 viewports x 6 font scales (clamped to 0.85..1.15)
    int[][] vp = {{360, 640}, {412, 915}, {800, 480}, {960, 540}, {800, 1280}, {1280, 800}};
    for (int[] v : vp) {
      int prev = -1;
      for (float fs : new float[] {0.85f, 1.0f, 1.15f, 1.3f, 1.5f, 2.0f}) {
        int lim = UiMetrics.popupNotesLimit(v[0], v[1], fs);
        check(lim >= UiMetrics.POPUP_SUMMARY_MIN && lim <= UiMetrics.POPUP_SUMMARY_TABLET_MAX
                && lim % 10 == 0,
            v[0] + "x" + v[1] + " @" + fs + ": popup notes limit inside 160..480 in tens (" + lim + ")");
        if (v[0] < NarrowLayout.WIDE_MIN_DP) {
          check(lim <= UiMetrics.POPUP_SUMMARY_PHONE_MAX, v[0] + " dp phone limit <= 320 (" + lim + ")");
        }
        if (prev >= 0) check(lim <= prev, v[0] + "x" + v[1] + ": a larger font never grows the limit");
        prev = lim;
      }
    }
    eq(320, UiMetrics.popupNotesLimit(360, 640, 1.0f), "360x640 @1.0x -> 320 chars (clamped to min 160 / cap 320)");
    eq(300, UiMetrics.popupNotesLimit(360, 640, 1.15f), "360x640 @1.15x -> 300 chars");
    eq(300, UiMetrics.popupNotesLimit(360, 640, 2.0f), "360x640 @2.0x clamps to 1.15x -> 300 chars");
    eq(400, UiMetrics.popupNotesLimit(800, 480, 1.0f), "v0.2.3 800x480 landscape @1.0x -> 400 chars (48 dp buttons: 74 dp footer / 186 dp 3-button footer)");
    eq(480, UiMetrics.popupNotesLimit(960, 540, 1.0f), "960x540 landscape @1.0x -> 480 chars");
    eq(480, UiMetrics.popupNotesLimit(800, 1280, 1.0f), "800x1280 portrait tablet -> 480 chars");

    // ---- 4. UpdateProgress: clamp, overflow, final callback
    eq("100% · 1.05 MB / 1.05 MB", UpdateProgress.format(1_048_576 + 100_000, 1_048_576),
        "received > total clamps the shown byte count (never more than the whole)");
    eq("100% · 2.20 MB / 2.20 MB", UpdateProgress.format(2_200_000, 2_200_000), "exact total -> 100% · X.XX MB / X.XX MB");
    eq(99, UpdateProgress.percent(Long.MAX_VALUE - 1, Long.MAX_VALUE),
        "percent does not overflow to 0 for huge values (NextStop v0.1.13 catch)");
    eq(100, UpdateProgress.percent(Long.MAX_VALUE, Long.MAX_VALUE), "done == total is 100 at Long.MAX_VALUE");
    long bigDone = Long.MAX_VALUE / 100L + 1L;
    eq(99, UpdateProgress.percent(bigDone, bigDone + 1L),
        "a huge ratio below the total stays 99, never 100 or 0");
    eq(50, UpdateProgress.percent(bigDone, bigDone * 2L), "a huge ratio computes the real 50% via double");
    check(UpdateProgress.isFinal(10, 10) && UpdateProgress.isFinal(11, 10)
            && !UpdateProgress.isFinal(9, 10) && !UpdateProgress.isFinal(10, -1)
            && !UpdateProgress.isFinal(0, 0),
        "isFinal is true only for a known total that is fully received");
    String mainSrc = read("src/dev/warage/padguard/MainActivity.java");
    String updaterSrc = read("src/dev/warage/padguard/AppUpdater.java");
    check(updaterSrc.contains("if (shouldNotifyProgress(notified, lastNotifiedDone, total, contentLength)) {")
            && updaterSrc.contains("if (lastNotifiedDone != total) {")
            && mainSrc.contains("noteUpdateProgress(done, total);"),
        "the download progress throttle never drops the final done >= total callback");

    // ---- 5. projection sanitisation (invisible-only columns)
    String[] allBlank =
        AppUpdater.sanitizeProjection(
            new String[] {null, "", "  ", "\u00A0", "\u3000", "\uFEFF", "\u200B", "\u200C", "\u200D", "\u2060"});
    check(allBlank.length == 2 && "_display_name".equals(allBlank[0]) && "_size".equals(allBlank[1]),
        "invisible-only projection columns fall back to _display_name + _size");
    String[] mixed = AppUpdater.sanitizeProjection(new String[] {"_display_name", "\u00A0", "_data", " _size "});
    check(mixed.length == 3 && "_display_name".equals(mixed[0]) && "_data".equals(mixed[1])
            && " _size ".equals(mixed[2]),
        "invisible-only columns are dropped while real column names stay untouched");
    check(AppUpdater.isBlankColumn(null) && AppUpdater.isBlankColumn("\t \n")
            && AppUpdater.isBlankColumn("\u3000\uFEFF\u200B") && !AppUpdater.isBlankColumn("_size")
            && !AppUpdater.isBlankColumn(" _data "),
        "isBlankColumn recognises only invisible characters");
    String providerSrc = read("src/dev/warage/padguard/UpdateFileProvider.java");
    String query = methodBody(providerSrc, "public Cursor query(");
    check(query.contains("AppUpdater.sanitizeProjection(projection)")
            && query.contains("new MatrixCursor(cols, 1)"),
        "UpdateFileProvider.query builds its MatrixCursor from the sanitized projection");

    // ---- 6. Diagnostic emoji cut (80-unit field cap)
    Diagnostic.Report rep1 = new Diagnostic.Report();
    rep1.device = repeat('A', 79) + emoji + "tail";
    String line1 = deviceLine(Diagnostic.build(rep1));
    check(line1.endsWith("…") && !hasLoneSurrogate(line1)
            && line1.length() <= "device: ".length() + Diagnostic.MAX_FIELD_CHARS,
        "Diagnostic cut with an emoji right at the boundary leaves no half character (" + line1.length() + ")");
    Diagnostic.Report rep2 = new Diagnostic.Report();
    rep2.device = repeat('A', 78) + emoji + "tail";
    String line2 = deviceLine(Diagnostic.build(rep2));
    check(line2.endsWith("…") && !hasLoneSurrogate(line2)
            && line2.length() <= "device: ".length() + Diagnostic.MAX_FIELD_CHARS,
        "Diagnostic cut steps back before a split surrogate pair (" + line2.length() + ")");
    Diagnostic.Report rep3 = new Diagnostic.Report();
    rep3.device = "Pad " + loneHi + " Phone";
    String line3 = deviceLine(Diagnostic.build(rep3));
    check(line3.equals("device: Pad Phone"), "a lone surrogate in a field value is dropped: " + line3);

    // ---- 7. SettingsGroups UPDATE status uses AppUpdater.isNewer, not a stale flag
    String status = methodBody(mainSrc, "private String settingsGroupStatus(String id)");
    check(status.contains("if (!lastUpdateTag.isEmpty() && AppUpdater.isNewer(versionLabel(), lastUpdateTag)) {")
            && !status.contains("if (lastUpdateHadNewer && !lastUpdateTag.isEmpty())"),
        "UPDATE group status compares the installed version with AppUpdater.isNewer (no stale boolean)");
    String updCard = methodBody(mainSrc, "private void buildUpdateCard(LinearLayout page)");
    check(updCard.contains("if (!lastUpdateTag.isEmpty() && AppUpdater.isNewer(versionLabel(), lastUpdateTag)) {"),
        "the install-update button is offered only when the tag is actually newer (isNewer)");
    check(AppUpdater.isNewer("v0.1.12", "v0.1.13") && !AppUpdater.isNewer("v0.1.13", "v0.1.13")
            && !AppUpdater.isNewer("v0.2.0", "v0.1.13"),
        "isNewer is a semver comparison (v0.1.12 -> v0.1.13 newer; same/older not)");

    // ---- 8. v0.1.13 release recognition + version pins
    String apkSha = "0000000000000000000000000000000000000000000000000000000000000013";
    String api =
        "{\"tag_name\":\"v0.1.13\",\"name\":\"PadGuard v0.1.13\",\"draft\":false,\"prerelease\":false,"
            + "\"body\":\"# PadGuard v0.1.13\\n\\n|---|---|\\n| a | b |\\n\\n- **Cross check**\\n\","
            + "\"assets\":[{\"name\":\"PadGuard-0.1.13.apk\",\"size\":470000,"
            + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.1.13/PadGuard-0.1.13.apk\","
            + "\"digest\":\"sha256:" + apkSha + "\"}]}";
    AppUpdater.Release rel13 = AppUpdater.parseLatestRelease(api);
    eq("0.1.13", rel13.version, "parses version 0.1.13");
    eq("PadGuard-0.1.13.apk", rel13.apkName, "picks the v0.1.13 APK asset");
    check(rel13.notes().contains("a · b") && !rel13.notes().contains("|---") && rel13.notes().contains("Cross check"),
        "v0.1.13 release notes summarize a markdown table cleanly: " + rel13.notes());
    check(AppUpdater.isNewer("0.1.12", rel13.tagName) && !AppUpdater.isNewer("0.1.13", rel13.tagName),
        "v0.1.13 is newer than v0.1.12 and not newer than itself");
    String manifest = readText("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"60\"") && manifest.contains("android:versionName=\"1.0.1\""),
        "manifest is versionCode 23 / versionName 0.1.13");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "User-Agent is PadGuard/1.0.1");
    eq(4, count(manifest, "uses-permission"), "the manifest still declares exactly three permissions");
  }

  private static String readText(String path) throws IOException {
    return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
  }

  /** True when the string contains a high surrogate without a low after it or a lone low surrogate. */
  private static boolean hasLoneSurrogate(String s) {
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (Character.isHighSurrogate(c)) {
        if (i + 1 >= s.length() || !Character.isLowSurrogate(s.charAt(i + 1))) return true;
        i++;
      } else if (Character.isLowSurrogate(c)) {
        return true;
      }
    }
    return false;
  }

  private static String deviceLine(String report) {
    for (String line : report.split("\n")) {
      if (line.startsWith("device: ")) return line;
    }
    return "";
  }


  private static void v010Audit() throws Exception {
    // --- 1. a budget that stops inside a tag never yields a truncated tag (NextStop v0.0.9 bug) ---
    String page = "<html><body><a href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">x</a></body></html>";
    final byte[] pb = page.getBytes(StandardCharsets.UTF_8);
    final int tagStart = page.indexOf("v0.1.0");
    final int delim = tagStart + "v0.1.0".length();
    int cutsThrew = 0;
    int leaked = 0;
    for (int cut = tagStart; cut <= delim; cut++) {
      try {
        String got = AppUpdater.readHtmlTag(new ByteArrayInputStream(pb), cut);
        if (got != null) leaked++;
      } catch (IOException e) {
        if (e.getMessage() != null && e.getMessage().contains("too large")) cutsThrew++;
      }
    }
    check(cutsThrew == delim - tagStart + 1 && leaked == 0,
        "every scan budget ending inside the tag throws 'too large' and never returns a fragment (cut "
            + tagStart + ".." + delim + ", threw " + cutsThrew + ", leaked " + leaked + ")");
    int fullOk = 0;
    for (int cut = delim + 1; cut <= pb.length; cut++) {
      String got = AppUpdater.readHtmlTag(new ByteArrayInputStream(pb), cut);
      if ("v0.1.0".equals(got)) fullOk++;
    }
    check(fullOk == pb.length - delim, "a budget including the closing delimiter returns the full tag (" + fullOk + " cuts)");
    // Same with a one-byte / small-chunk stream: a chunk boundary must not sneak a fragment out.
    int chunkLeaks = 0;
    for (int chunk : new int[] {1, 2, 3, 7, 16, 1024}) {
      for (int cut = tagStart; cut <= delim; cut++) {
        final int cap = cut;
        InputStream in = chunkedStream(pb, chunk);
        try {
          String got = AppUpdater.readHtmlTag(in, cap);
          if (got != null) chunkLeaks++;
        } catch (IOException e) {
          if (e.getMessage() == null || !e.getMessage().contains("too large")) chunkLeaks++;
        }
      }
    }
    check(chunkLeaks == 0, "no chunk size leaks a cut-off tag at any budget cut (leaks=" + chunkLeaks + ")");
    // A canonical element cut by the budget behaves the same way.
    String canonPage =
        "<html><head><link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.1.0\"></head>"
            + "<body>" + repeat('x', 400) + "</body></html>";
    byte[] cb = canonPage.getBytes(StandardCharsets.UTF_8);
    int cStart = canonPage.indexOf("v0.1.0");
    int cDelim = cStart + "v0.1.0".length();
    boolean canonFragment = false;
    for (int cut = cStart; cut <= cDelim; cut++) {
      try {
        if (AppUpdater.readHtmlTag(new ByteArrayInputStream(cb), cut) != null) canonFragment = true;
      } catch (IOException ignored) {
      }
    }
    check(!canonFragment, "a budget ending inside the canonical href never returns a truncated tag");
    // The production 2 MB budget cutting a tag in its middle: still an error, never a fragment.
    StringBuilder twoMb = new StringBuilder(AppUpdater.MAX_HTML_BYTES + 64);
    int pad = AppUpdater.MAX_HTML_BYTES - "/WaraGe/PadGuard/releases/tag/".length() - 4;
    for (int i = 0; i < pad; i++) twoMb.append('a');
    twoMb.append("/WaraGe/PadGuard/releases/tag/v0.1.0\"><a href=\"/WaraGe/PadGuard/releases/tag/v0.2.0\">");
    byte[] twoMbBytes = twoMb.toString().getBytes(StandardCharsets.US_ASCII);
    check(twoMbBytes.length > AppUpdater.MAX_HTML_BYTES, "2 MB fixture exceeds the budget");
    boolean twoMbThrew = false;
    boolean twoMbFragment = false;
    try {
      String got = AppUpdater.readHtmlTag(new ByteArrayInputStream(twoMbBytes), AppUpdater.MAX_HTML_BYTES);
      twoMbFragment = got != null;
    } catch (IOException e) {
      twoMbThrew = e.getMessage() != null && e.getMessage().contains("too large");
    }
    check(twoMbThrew && !twoMbFragment,
        "the production 2 MB budget ending mid-tag throws 'too large' instead of returning the 'v0.1' fragment");

    // --- 2. canonical priority vs comments / declarations / processing instructions ---
    String earlier = "<a href=\"/WaraGe/PadGuard/releases/tag/v0.0.1\">old</a>";
    check("v0.1.0".equals(rt("<!-- <link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\"> -->"
            + "<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">" + earlier)),
        "a commented-out canonical link no longer beats the page's real canonical link (v0.1.0)");
    check("v0.1.0".equals(rt("<!DOCTYPE html><link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">" + earlier)),
        "a DOCTYPE before the canonical element is skipped, not parsed as an element");
    check("v0.1.0".equals(rt("<?xml version=\"1.0\"?><link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">" + earlier)),
        "a processing instruction before the canonical element is skipped");
    check("v0.1.0".equals(rt("<!-- a > b <link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9\"> -->"
            + "<meta property=\"og:url\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">" + earlier)),
        "'>' inside a comment does not end the comment early");
    check("v0.0.1".equals(rt("<!-- <link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9.9.9\"> -->" + earlier)),
        "a commented-out canonical link is not canonical; the fallback link (also skipping comments) answers");
    check(rt("<!-- <link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v9\"> <link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">") == null,
        "an unclosed comment swallows the rest of the document (no tag is invented)");
    check("v0.1.0".equals(rt("<!--x--><link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">")),
        "a short comment closes at its first -->");
    check("v0.1.0".equals(rt("<!----><link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">")),
        "an empty comment is skipped");
    check("v0.1.0".equals(rt("<!DOCTYPE html SYSTEM \"a>b\"><link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">")),
        "a declaration with '>' inside quotes is skipped as one declaration");
    // Every chunk boundary of a commented page still finds the real canonical link.
    final byte[] commentPage = ("<!-- " + repeat('z', 20)
            + " --><link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">" + earlier)
        .getBytes(StandardCharsets.UTF_8);
    int badCommentCuts = 0;
    for (int cut = 1; cut < commentPage.length; cut++) {
      String got = AppUpdater.readHtmlTag(chunkedStream(commentPage, cut), 65536);
      if (!"v0.1.0".equals(got)) badCommentCuts++;
    }
    check(badCommentCuts == 0, "comment skipping holds for every chunk boundary (bad=" + badCommentCuts + ")");

    // --- 3. quoted '>' inside an attribute does not end the element early (v0.1.0) ---
    check("v0.1.0".equals(rt("<link rel=\"canonical\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\" title=\"a>b\">" + earlier)),
        "'>' inside a later quoted attribute does not cut the canonical element short");
    check("v0.1.0".equals(rt("<link rel=\"canonical\" title=\"a>b\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">" + earlier)),
        "'>' inside an earlier quoted attribute does not cut the canonical element short");
    check("v0.1.0".equals(rt("<link rel='canonical' data-x='a>b' href='/WaraGe/PadGuard/releases/tag/v0.1.0'>" + earlier)),
        "single-quoted attributes with '>' are handled the same way");
    check("v0.1.0".equals(rt("<meta property=\"og:url\" content=\"/WaraGe/PadGuard/releases/tag/v0.1.0\" data-x=\"a>b\">" + earlier)),
        "meta og:url after a quoted '>' still counts as the canonical URL");
    final byte[] quotedPage = ("<link rel=\"canonical\" title=\"a>b\" href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">" + earlier)
        .getBytes(StandardCharsets.UTF_8);
    int badQuotedCuts = 0;
    for (int cut = 1; cut < quotedPage.length; cut++) {
      String got = AppUpdater.readHtmlTag(chunkedStream(quotedPage, cut), 65536);
      if (!"v0.1.0".equals(got)) badQuotedCuts++;
    }
    check(badQuotedCuts == 0, "quoted '>' handling holds for every chunk boundary (bad=" + badQuotedCuts + ")");

    // --- 4. absurd tag runs are skipped (MAX_TAG_BYTES) and hostile pages stay linear ---
    String tag256 = repeat('a', 256);
    check(tag256.equals(AppUpdater.readHtmlTag(
            new ByteArrayInputStream(("/WaraGe/PadGuard/releases/tag/" + tag256 + "\"").getBytes(StandardCharsets.US_ASCII)), 4096)),
        "a 256-byte tag run is still accepted");
    check(AppUpdater.readHtmlTag(
            new ByteArrayInputStream(("/WaraGe/PadGuard/releases/tag/" + repeat('a', 257) + "\"").getBytes(StandardCharsets.US_ASCII)), 4096)
        == null,
        "a 257-byte tag run is not a release tag (MAX_TAG_BYTES 256)");
    check("v0.1.0".equals(AppUpdater.readHtmlTag(
            new ByteArrayInputStream(("/WaraGe/PadGuard/releases/tag/" + repeat('a', 300) + "\"><a href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">")
                .getBytes(StandardCharsets.US_ASCII)), 4096)),
        "an oversized run is skipped in one step and the next real tag is found");
    StringBuilder huge = new StringBuilder(1_600_000);
    huge.append("<html>/WaraGe/PadGuard/releases/tag/").append(repeat('v', 1_500_000))
        .append("\"><a href=\"/WaraGe/PadGuard/releases/tag/v0.1.0\">");
    byte[] hugeBytes = huge.toString().getBytes(StandardCharsets.US_ASCII);
    long t0 = System.nanoTime();
    String hugeGot = AppUpdater.readHtmlTag(new ByteArrayInputStream(hugeBytes), 2 * 1024 * 1024);
    long hugeMs = (System.nanoTime() - t0) / 1_000_000L;
    check("v0.1.0".equals(hugeGot) && hugeMs < 2000L,
        "a 1.5 MB tag run is skipped quickly and the next tag is found (" + hugeMs + " ms)");
    StringBuilder manyComments = new StringBuilder(2_100_000);
    for (int i = 0; i < 290_000; i++) manyComments.append("<!---->");
    manyComments.append("/WaraGe/PadGuard/releases/tag/v0.1.0\"");
    byte[] commentsBytes = manyComments.toString().getBytes(StandardCharsets.US_ASCII);
    long tc = System.nanoTime();
    String commentsGot = AppUpdater.readHtmlTag(new ByteArrayInputStream(commentsBytes), 2 * 1024 * 1024);
    long commentsMs = (System.nanoTime() - tc) / 1_000_000L;
    check("v0.1.0".equals(commentsGot) && commentsMs < 2000L,
        "290k comments (2 MB) are skipped in linear time (" + commentsMs + " ms)");
    StringBuilder manyTags = new StringBuilder(2_000_000);
    for (int i = 0; i < 60_000; i++) manyTags.append("/WaraGe/PadGuard/releases/tag/");
    byte[] manyTagsBytes = manyTags.toString().getBytes(StandardCharsets.US_ASCII);
    long tt = System.nanoTime();
    String manyTagsGot = AppUpdater.readHtmlTag(new ByteArrayInputStream(manyTagsBytes), 2 * 1024 * 1024);
    long manyTagsMs = (System.nanoTime() - tt) / 1_000_000L;
    check(manyTagsGot == null && manyTagsMs < 2000L,
        "60k empty tag markers stay linear (" + manyTagsMs + " ms)");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("private static final int MAX_TAG_BYTES = 256;"), "MAX_TAG_BYTES is 256");
    check(updater.contains("private static int skipComment(") && updater.contains("private static int skipDeclaration(")
            && updater.contains("int[] elemResume = new int[] {0, 0, 0, 0};"),
        "the byte scanners keep a per-scan mode word (comments, declarations, instructions)");

    // --- 5. strict sha256sum parser re-check ---
    String h = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    String upper = h.toUpperCase(java.util.Locale.ROOT);
    eq(h, AppUpdater.parseSha256File(upper), "uppercase hex is accepted and lower-cased");
    eq(h, AppUpdater.parseSha256File("\uFEFFsha256:" + h), "BOM + sha256: digest");
    eq(h, AppUpdater.parseSha256File(h + "  PadGuard-0.1.0.apk\r\nsecond line ignored\n"),
        "first line '<hex>  <file>' wins; later lines are ignored");
    eq(h, AppUpdater.parseSha256File(h + " *PadGuard-0.1.0.apk"), "binary-mode star filename is accepted");
    eq(h, AppUpdater.parseSha256File(h + "  -\r\n"), "sha256sum stdin name '-' is accepted");
    check(AppUpdater.parseSha256File("sha256:" + h + " extra") == null, "sha256: form with trailing text is rejected");
    check(AppUpdater.parseSha256File(h + "  fi\u0007le") == null, "control character in a filename is rejected");
    check(AppUpdater.parseSha256File(h.substring(1) + "  file") == null, "63 hex chars is rejected");
    check(AppUpdater.parseSha256File("\n" + h) == null, "an empty first line is rejected (second-line hash ignored)");

    // --- 6. release JSON depth limit at the boundary ---
    StringBuilder dOk = new StringBuilder("{\"tag_name\":\"v0.1.0\",\"x\":");
    for (int i = 0; i < 63; i++) dOk.append('[');
    for (int i = 0; i < 63; i++) dOk.append(']');
    dOk.append('}');
    check("v0.1.0".equals(AppUpdater.parseLatestRelease(dOk.toString()).tagName),
        "63 nested levels in another field (64 with the document) still parses");
    StringBuilder dBad = new StringBuilder("{\"tag_name\":\"v0.1.0\",\"x\":");
    for (int i = 0; i < 64; i++) dBad.append('[');
    for (int i = 0; i < 64; i++) dBad.append(']');
    dBad.append('}');
    boolean deepRejected = false;
    try {
      AppUpdater.parseLatestRelease(dBad.toString());
    } catch (IOException e) {
      deepRejected = e.getMessage() != null && e.getMessage().contains("nesting too deep");
    }
    check(deepRejected, "64 nested levels in another field (65 with the document) is rejected as too deep");

    // --- 7. pending slot + cache pruning edge cases ---
    eq(AppUpdater.PENDING_USE, AppUpdater.pendingState("PadGuard-0.1.0.apk", true, true, "v0.0.9"),
        "pending 0.1.0 APK is usable on v0.0.9");
    eq(AppUpdater.PENDING_CLEAR, AppUpdater.pendingState("PadGuard-0.1.0.apk", true, true, "v0.1.0"),
        "pending 0.1.0 APK is stale once v0.1.0 is installed");
    eq(AppUpdater.PENDING_USE, AppUpdater.pendingState("PadGuard-0.1.0.apk", true, true, "v0.1.0-beta.1"),
        "a pre-release install still sees release 0.1.0 as newer (SemVer: beta.1 < release)");
    eq(0, AppUpdater.pruneUpdateDownloads(null, null), "pruneUpdateDownloads(null) -> 0");
    File missingDir = new File(System.getProperty("java.io.tmpdir"), "padguard-missing-" + System.nanoTime());
    eq(0, AppUpdater.pruneUpdateDownloads(missingDir, null), "pruneUpdateDownloads on a missing dir -> 0");
  }

  /** An InputStream that hands out at most {@code chunk} bytes per read call (chunk-boundary tests). */
  private static InputStream chunkedStream(final byte[] bytes, final int chunk) {
    return new InputStream() {
      int pos = 0;

      @Override
      public int read() {
        return pos < bytes.length ? bytes[pos++] & 0xff : -1;
      }

      @Override
      public int read(byte[] b, int off, int len) {
        if (pos >= bytes.length) return -1;
        int n = Math.min(Math.min(chunk, len), bytes.length - pos);
        System.arraycopy(bytes, pos, b, off, n);
        pos += n;
        return n;
      }
    };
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

  /** Reads HTML bytes through readHtmlTag with a generous cap (test shorthand). */
  private static String rt(String html) throws IOException {
    return rtBytes(html.getBytes(StandardCharsets.UTF_8));
  }

  private static String rtBytes(byte[] bytes) throws IOException {
    return AppUpdater.readHtmlTag(new ByteArrayInputStream(bytes), 1024 * 1024);
  }

  private static int count(String haystack, String needle) {
    int n = 0, i = 0;
    while ((i = haystack.indexOf(needle, i)) >= 0) {
      n++;
      i += needle.length();
    }
    return n;
  }

  private static String repeat(char ch, int n) {
    StringBuilder sb = new StringBuilder(n);
    for (int i = 0; i < n; i++) sb.append(ch);
    return sb.toString();
  }

  private static void writeText(File f, String text) throws IOException {
    try (FileOutputStream out = new FileOutputStream(f)) {
      out.write(text.getBytes(StandardCharsets.UTF_8));
    }
  }

  private static String readText(File f) throws IOException {
    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
  }

  /** Minimal HttpURLConnection stand-in for download failure / replace tests (JVM only). */
  /** v0.3.4: a fake connection with a declared Content-Length header for download edge tests. */
  private static final class LengthHttp extends HttpURLConnection {
    private final int code;
    private final InputStream body;
    private final String contentLength;

    LengthHttp(int code, InputStream body, String contentLength) throws IOException {
      super(new URL("http://127.0.0.1/fake"));
      this.code = code;
      this.body = body;
      this.contentLength = contentLength;
    }

    @Override public String getHeaderField(String name) {
      return "Content-Length".equalsIgnoreCase(name) ? contentLength : null;
    }

    @Override public void disconnect() {}

    @Override public boolean usingProxy() {
      return false;
    }

    @Override public void connect() {}

    @Override public int getResponseCode() {
      return code;
    }

    @Override public InputStream getInputStream() {
      return body;
    }
  }

  private static final class FakeHttp extends HttpURLConnection {
    private final int code;
    private final InputStream body;

    FakeHttp(int code, InputStream body) throws IOException {
      super(new URL("http://127.0.0.1/fake"));
      this.code = code;
      this.body = body;
    }

    @Override public void disconnect() {}

    @Override public boolean usingProxy() {
      return false;
    }

    @Override public void connect() throws IOException {}

    @Override public int getResponseCode() throws IOException {
      return code;
    }

    @Override public InputStream getInputStream() throws IOException {
      return body;
    }
  }

  /**
   * v0.2.0 cross-app audit: the release JSON parser must reject anything after the top-level
   * object ("{...} x"), and SemVer pre-release numeric identifiers compare as numbers
   * (beta.2 &lt; beta.10). Both were bugs found in sibling apps; PadGuard already had the stricter
   * behaviour, so this locks it with regression tests (no behaviour change was needed).
   */
  private static void v0117Audit() throws Exception {
    String obj = "{\"tag_name\":\"v0.2.0\",\"name\":\"PadGuard v0.2.0\",\"draft\":false,"
        + "\"prerelease\":false,\"assets\":[{\"name\":\"PadGuard-0.2.0.apk\","
        + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/PadGuard-0.2.0.apk\",\"size\":10}]}";
    AppUpdater.Release ok = AppUpdater.parseLatestRelease(obj);
    check("v0.2.0".equals(ok.tagName) && "0.2.0".equals(ok.version) && "PadGuard-0.2.0.apk".equals(ok.apkName),
        "the clean release JSON still parses");
    // trailing garbage after the closed object is rejected (never silently ignored)
    for (String tail : new String[] {" x", "x", " {}", "{}", ",", "]", "\u0000", "\uFEFF", " \u00A0", " // c", "\"", "1"}) {
      boolean rejected = false;
      try {
        AppUpdater.parseLatestRelease(obj + tail);
      } catch (IOException e) {
        rejected = true;
      }
      check(rejected, "trailing garbage after the release object is rejected: [" + tail + "]");
    }
    // trailing JSON whitespace is still fine (the API response ends with a newline)
    for (String ws : new String[] {" ", "\n", "\r\n", "\t", " \r\n\t "}) {
      AppUpdater.Release r = AppUpdater.parseLatestRelease(obj + ws);
      check("v0.2.0".equals(r.tagName), "trailing JSON whitespace stays allowed: [" + ws + "]");
    }
    // two concatenated objects are trailing data too
    boolean doubled = false;
    try {
      AppUpdater.parseLatestRelease(obj + obj);
    } catch (IOException e) {
      doubled = true;
    }
    check(doubled, "two concatenated release objects are rejected as trailing data");
    // a leading BOM is not JSON either — rejected, never partially parsed
    boolean bom = false;
    try {
      AppUpdater.parseLatestRelease("\uFEFF" + obj);
    } catch (IOException e) {
      bom = true;
    }
    check(bom, "a leading BOM before the release object is rejected");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("if (!p.eof()) throw new IOException(\"trailing data in JSON at \" + p.pos);"),
        "parseJson keeps the explicit trailing-data check");

    // SemVer pre-release numeric identifiers: beta.2 < beta.10 (numeric, not string order)
    check(AppUpdater.compareVersions("1.0.0-beta.2", "1.0.0-beta.10") < 0, "beta.2 < beta.10");
    check(AppUpdater.compareVersions("1.0.0-beta.10", "1.0.0-beta.2") > 0, "beta.10 > beta.2");
    check(AppUpdater.compareVersions("v1.0.0-beta.2", "v1.0.0-beta.10") < 0, "v-prefixed beta.2 < beta.10");
    check(AppUpdater.compareVersions("1.0.0-beta.9", "1.0.0-beta.10") < 0, "beta.9 < beta.10");
    check(AppUpdater.compareVersions("1.0.0-beta.2", "1.0.0-beta.2") == 0, "beta.2 equals beta.2");
    check(AppUpdater.compareVersions("1.0.0-beta.02", "1.0.0-beta.2") == 0, "leading zeros compare numerically");
    check(AppUpdater.compareVersions("1.0.0-beta.2", "1.0.0-beta.2.1") < 0, "a shorter identifier list sorts lower");
    check(AppUpdater.compareVersions("1.0.0-alpha.10", "1.0.0-beta.2") < 0, "alpha.10 < beta.2");
    check(AppUpdater.compareVersions("1.0.0-beta.2", "1.0.0-beta.alpha") < 0, "numeric identifier < alphanumeric");
    check(AppUpdater.compareVersions("1.0.0-beta.2+build.9", "1.0.0-beta.10+other") < 0, "build metadata is ignored");
    check(AppUpdater.compareVersions("1.0.0-beta.10", "1.0.0") < 0, "any pre-release is older than the release");
    check(AppUpdater.isNewer("0.1.16", "v0.2.0") && !AppUpdater.isNewer("0.2.0", "v0.2.0")
            && AppUpdater.isNewer("0.1.16", "v0.2.0-beta.2") && AppUpdater.isNewer("0.1.16-beta.2", "v0.1.16-beta.10"),
        "isNewer follows the same numeric pre-release ordering");
  }

  /**
   * v0.2.0 cross-app audit: the release JSON keeps strict JSON types — non-string tag_name /
   * name / body / html_url, non-boolean prerelease / draft, a non-array assets field, non-string
   * or non-number asset fields, and non-finite numbers such as 1e999 are rejected instead of being
   * coerced with String.valueOf / Boolean.parseBoolean / Double.valueOf.
   */
  private static void v0118Audit() throws Exception {
    String ok = "{\"tag_name\":\"v0.2.0\",\"name\":\"PadGuard v0.2.0\",\"draft\":false,"
        + "\"prerelease\":false,\"assets\":[{\"name\":\"PadGuard-0.2.0.apk\","
        + "\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/PadGuard-0.2.0.apk\",\"size\":10,"
        + "\"digest\":\"sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\"}]}";
    AppUpdater.Release r = AppUpdater.parseLatestRelease(ok);
    check("v0.2.0".equals(r.tagName) && "0.2.0".equals(r.version) && "PadGuard-0.2.0.apk".equals(r.apkName)
            && r.apkSize == 10L && !r.prerelease && !r.draft,
        "the clean strict release JSON still parses");

    // ---- 1. tag_name must be a JSON string (the old str() ran String.valueOf on anything)
    for (String bad : new String[] {
        "{\"tag_name\":1}", "{\"tag_name\":1.5}", "{\"tag_name\":true}", "{\"tag_name\":false}",
        "{\"tag_name\":[\"v0.2.0\"]}", "{\"tag_name\":{\"v\":\"0.2.0\"}}", "{\"tag_name\":null}",
        "{\"tag_name\":\"\"}", "{\"tag_name\":\"   \"}", "{}"}) {
      boolean threw = false;
      try {
        AppUpdater.parseLatestRelease(bad);
      } catch (IOException e) {
        threw = true;
      }
      check(threw, "non-string / blank / missing tag_name is rejected: " + bad);
    }
    // ---- 2. optional string fields reject non-string JSON types (absent / null still OK)
    for (String field : new String[] {"name", "body", "html_url"}) {
      for (String val : new String[] {"1", "true", "[]", "{}"}) {
        boolean threw = false;
        try {
          AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\",\"" + field + "\":" + val + "}");
        } catch (IOException e) {
          threw = true;
        }
        check(threw, field + " must be a string, rejected: " + val);
      }
      AppUpdater.Release n = AppUpdater.parseLatestRelease(
          "{\"tag_name\":\"v0.2.0\",\"" + field + "\":null}");
      check("v0.2.0".equals(n.tagName), field + " null is treated as absent");
    }
    AppUpdater.Release bare = AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\"}");
    check("v0.2.0".equals(bare.name) && "".equals(bare.body) && "".equals(bare.htmlUrl)
            && !bare.prerelease && !bare.draft && bare.apkName == null,
        "absent optional fields keep their defaults (name=tag, body/html empty, flags false)");

    // ---- 3. prerelease / draft must be real JSON booleans ("true" / 1 / null used to slip in)
    for (String field : new String[] {"prerelease", "draft"}) {
      for (String val : new String[] {"\"true\"", "\"false\"", "1", "0", "null", "[]", "{}"}) {
        boolean threw = false;
        try {
          AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\",\"" + field + "\":" + val + "}");
        } catch (IOException e) {
          threw = true;
        }
        check(threw, field + " must be a boolean, rejected: " + val);
      }
      AppUpdater.Release t = AppUpdater.parseLatestRelease(
          "{\"tag_name\":\"v0.2.0\",\"" + field + "\":true}");
      AppUpdater.Release f = AppUpdater.parseLatestRelease(
          "{\"tag_name\":\"v0.2.0\",\"" + field + "\":false}");
      boolean tv = "prerelease".equals(field) ? t.prerelease : t.draft;
      boolean fv = "prerelease".equals(field) ? f.prerelease : f.draft;
      check(tv && !fv, field + " true / false booleans still parse");
    }
    // ": true" before the string "true" was the dangerous mix-up: a string "true" was read as
    // a draft/prerelease and a number 1 was read as false (a draft release looked publishable).
    boolean strTrueRejected = false;
    try {
      AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\",\"prerelease\":\"true\"}");
    } catch (IOException e) {
      strTrueRejected = e.getMessage() != null && e.getMessage().contains("prerelease");
    }
    check(strTrueRejected, "prerelease:\"true\" is rejected with the field name");
    boolean draftOneRejected = false;
    try {
      AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\",\"draft\":1}");
    } catch (IOException e) {
      draftOneRejected = e.getMessage() != null && e.getMessage().contains("draft");
    }
    check(draftOneRejected, "draft:1 is rejected with the field name");

    // ---- 4. assets must be an array when present
    for (String bad : new String[] {"\"assets\":{}", "\"assets\":\"x\"", "\"assets\":1", "\"assets\":true"}) {
      boolean threw = false;
      try {
        AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\"," + bad + "}");
      } catch (IOException e) {
        threw = true;
      }
      check(threw, "a non-array assets field is rejected: " + bad);
    }
    AppUpdater.Release noAssets = AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\",\"assets\":null}");
    check(noAssets.apkName == null, "assets:null is treated as absent");

    // ---- 5. asset fields keep their JSON types; a wrong type discards the whole asset
    String apkTail = ",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\"}]}";
    String okAsset = "{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"size\":123}";
    AppUpdater.Release base = AppUpdater.parseLatestRelease(
        "{\"tag_name\":\"v0.2.0\",\"assets\":[" + okAsset + "]}");
    check("PadGuard-0.2.0.apk".equals(base.apkName) && base.apkSize == 123L, "a clean asset still parses");
    String[] badAssets = {
      "{\"name\":1" + apkTail, "{\"name\":[\"PadGuard-0.2.0.apk\"]" + apkTail,
      "{\"name\":true" + apkTail, "{\"name\":null" + apkTail,
      "{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":1}",
      "{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":[\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\"]}",
      "{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":null}",
      "{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"digest\":123}",
      "{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"digest\":[\"sha256:x\"]}",
      "{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"size\":\"123\"}",
      "{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"size\":true}",
      "{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"size\":1e999}"}; 
    for (String asset : badAssets) {
      boolean threw = false;
      AppUpdater.Release rr = null;
      try {
        rr = AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\",\"assets\":[" + asset + "]}");
      } catch (IOException e) {
        threw = true;
      }
      check(threw || (rr != null && rr.apkName == null),
          "a wrongly typed asset field is rejected (threw or discarded the asset): " + asset);
    }
    // 1e999 is not JSON-representable as a finite double -> the document itself is rejected
    boolean infThrew = false;
    try {
      AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\",\"assets\":[{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"size\":1e999}]}");
    } catch (IOException e) {
      infThrew = true;
    }
    check(infThrew, "size 1e999 (Infinity) rejects the document instead of casting to Long.MAX_VALUE");
    // a wrong-typed extra asset does not take the good asset down with it
    AppUpdater.Release mixed = AppUpdater.parseLatestRelease(
        "{\"tag_name\":\"v0.2.0\",\"assets\":[{\"name\":7,\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/bad.apk\"}," + okAsset + "]}");
    check("PadGuard-0.2.0.apk".equals(mixed.apkName), "a bad sibling asset is discarded while the good asset stays");
    // digest null / size null are allowed (GitHub can omit them)
    AppUpdater.Release nulls = AppUpdater.parseLatestRelease(
        "{\"tag_name\":\"v0.2.0\",\"assets\":[{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"digest\":null,\"size\":null}]}");
    check("PadGuard-0.2.0.apk".equals(nulls.apkName) && nulls.apkSize == 0L && nulls.digestSha256 == null,
        "nullable digest / size stay allowed");

    // ---- 6. RFC 8259 number grammar is finite: 1e999 / -1e999 / 1e999999 are rejected anywhere
    for (String n : new String[] {"1e999", "-1e999", "1E999", "1e999999999", "-1E400"}) {
      boolean threw = false;
      try {
        AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\",\"id\":" + n + "}");
      } catch (IOException e) {
        threw = true;
      }
      check(threw, "non-finite JSON number is rejected anywhere in the document: " + n);
    }
    AppUpdater.Release big = AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\",\"id\":1e308}");
    check("v0.2.0".equals(big.tagName), "a large but finite number (1e308) is still valid JSON");
    AppUpdater.Release frac = AppUpdater.parseLatestRelease(
        "{\"tag_name\":\"v0.2.0\",\"assets\":[{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"size\":1.5e2}]}");
    check(frac.apkSize == 150L, "finite exponent size parses (1.5e2 -> 150)");

    // ---- 7. source contract: no String.valueOf / Boolean.parseBoolean coercion left
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(!updater.contains("return v instanceof Boolean ? (Boolean) v : Boolean.parseBoolean(String.valueOf(v));"),
        "the old Boolean.parseBoolean(String.valueOf(v)) coercion is gone");
    check(!updater.contains("return v == null ? null : String.valueOf(v);"),
        "the old String.valueOf JSON field coercion is gone");
    check(updater.contains("private static boolean strictBoolean(Map<String, Object> m, String key) throws IOException")
            && updater.contains("private static String optionalString(Map<String, Object> m, String key) throws IOException")
            && updater.contains("throw new IOException(\"release tag_name is not a string\");")
            && updater.contains("throw new IOException(\"release \" + key + \" is not a boolean\");")
            && updater.contains("throw new IOException(\"release \" + key + \" is not a string\");")
            && updater.contains("number out of range at "),
        "parseLatestRelease uses the strict helpers and finite-number guard");
    check(updater.contains("if (!(rawTag instanceof String)) throw new IOException(\"release tag_name is not a string\");")
            && updater.contains("if (rawAssets != null && !(rawAssets instanceof List)) {\n      throw new IOException(\"release assets is not an array\");"),
        "tag_name and assets are type-checked before use");
  }

  /**
   * v0.2.0 audit: empty normalized versions ("v", "V") are rejected — normalizeVersion returns
   * "" for a lone prefix, parseLatestRelease / fallbackRelease throw "bad release tag" for a tag
   * with no numeric version, and ServiceDoctor.summaryVersion never prints a doubled v.
   */
  private static void v0119Audit() throws Exception {
    eq("", AppUpdater.normalizeVersion("v"), "a lone v normalizes to the empty version");
    eq("", AppUpdater.normalizeVersion("V"), "a lone V normalizes to the empty version");
    eq("", AppUpdater.normalizeVersion(" v "), "blank-padded lone v normalizes to empty too");
    eq("0.2.0", AppUpdater.normalizeVersion("v0.2.0"), "a real v-prefixed version still strips one v");
    eq("1.0.0", AppUpdater.normalizeVersion("V1.0.0"), "upper-case V before a digit still strips");
    eq("0", AppUpdater.normalizeVersion("v0"), "v + digits is still a real version");
    for (String bad : new String[] {"v", "V", " v ", "vv", "v-", "v.", "V.", "release-1.0", "nightly"}) {
      boolean threw = false;
      try {
        AppUpdater.parseLatestRelease("{\"tag_name\":\"" + bad + "\",\"assets\":[{\"name\":\"PadGuard-0.2.0.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.0/a.apk\",\"size\":1}]}");
      } catch (IOException e) {
        threw = e.getMessage() != null && e.getMessage().contains("bad release tag");
      }
      check(threw, "parseLatestRelease rejects a tag with no version: " + bad);
    }
    check("0.2.0".equals(AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\"}").version)
            && "1.0.0".equals(AppUpdater.parseLatestRelease("{\"tag_name\":\"V1.0.0\"}").version)
            && "0.2.0-beta.1".equals(AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0-beta.1\"}").version)
            && "0.2.0".equals(AppUpdater.parseLatestRelease("{\"tag_name\":\"0.2.0\"}").version),
        "valid tags still parse (lower/upper v, pre-release, plain)");
    for (String bad : new String[] {"v", "V"}) {
      boolean threw = false;
      try {
        AppUpdater.fallbackRelease(bad);
      } catch (IOException e) {
        threw = true;
      }
      check(threw, "fallbackRelease rejects " + bad);
    }
    check(!AppUpdater.isNewer("0.2.0", "v") && !AppUpdater.isNewer("0.2.0", "V"),
        "a lone-v latest tag is never newer than the installed version");
    eq("0.2.0", AppUpdater.upToDateVersion("0.2.0", "v"), "upToDateVersion ignores the empty v version");
    eq("", ServiceDoctor.summaryVersion("v"), "summaryVersion('v') is empty");
    eq("", ServiceDoctor.summaryVersion("V"), "summaryVersion('V') is empty");
    ServiceDoctor.Inputs in = new ServiceDoctor.Inputs();
    in.appVersion = "v";
    check(!ServiceDoctor.summaryReport(in).contains("vv"), "a lone-v version never prints 'vv' in the summary");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("if (version.isEmpty() || !isVersionLike(version)) {")
            && updater.contains("throw new IOException(\"bad release tag \" + PhantomProcess.oneLine(tag, 80));")
            && updater.contains("if (t.equals(\"v\") || t.equals(\"V\")) return \"\";"),
        "parseLatestRelease validates the normalized version with isVersionLike (one-lined tag in the error) and normalizeVersion empties a lone v");
  }

  /**
   * v0.2.0 audit: numeric version parts are compared as arbitrary-size digit runs (no
   * Long.MAX_VALUE saturation), and a bad-tag error text is folded to one bounded line.
   */
  private static void v020Audit() throws Exception {
    check(AppUpdater.compareVersions("1.99999999999999999999", "1.99999999999999999998") > 0,
        "huge numeric part: …999 > …998 (no saturation)");
    check(AppUpdater.compareVersions("1.99999999999999999998", "1.99999999999999999999") < 0,
        "huge numeric part: …998 < …999");
    check(AppUpdater.compareVersions("1.9223372036854775808", "1.9223372036854775807") > 0,
        "Long.MAX_VALUE + 1 > Long.MAX_VALUE");
    check(AppUpdater.compareVersions("1.18446744073709551616", "1.18446744073709551615") > 0,
        "arbitrary-size numeric parts still order");
    check(AppUpdater.isNewer("1.99999999999999999998", "v1.99999999999999999999"),
        "isNewer sees an update between two huge version parts");
    check(AppUpdater.isNewer("0.1.19", "v0.2.0"), "normal versions still compare (0.2.0 > 0.1.19)");
    check(AppUpdater.compareVersions("0.2.10", "0.2.9") > 0
            && AppUpdater.compareVersions("1.00000000000000000000002", "1.2") == 0,
        "leading zeros are ignored (…002 == 2) and small numeric parts still compare");
    check(AppUpdater.compareVersions("0.1.１５", "0.1.15") < 0 && AppUpdater.compareVersions("０.1.15", "0.1.15") <= 0,
        "non-ASCII digits still do not count as digits");
    check(AppUpdater.compareVersions("1.0.0-beta.10", "1.0.0-beta.2") > 0
            && AppUpdater.compareVersions("0.2.0", "0.2.0") == 0, "pre-release ordering is unchanged");
    check(AppUpdater.compareVersions("1.99999999999999999999", "1.99999999999999999999") == 0,
        "equal huge numeric parts compare 0");

    // bad-tag error message is folded to one bounded line
    boolean threw = false;
    try {
      AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.0\\nfake line\"}");
    } catch (IOException e) {
      threw = e.getMessage() != null && e.getMessage().startsWith("bad release tag") && !e.getMessage().contains("\n");
    }
    check(threw, "parseLatestRelease folds a newline in a bad tag into one error line");
    threw = false;
    try {
      AppUpdater.fallbackRelease("v0.2.0\r\nfake");
    } catch (IOException e) {
      threw = e.getMessage() != null && !e.getMessage().contains("\n") && !e.getMessage().contains("\r");
    }
    check(threw, "fallbackRelease folds control characters in a bad tag into one error line");
    boolean longTagThrew = false;
    StringBuilder big = new StringBuilder("v0.2.0!");
    for (int i = 0; i < 200; i++) big.append('a');
    try {
      AppUpdater.parseLatestRelease("{\"tag_name\":\"" + big + "\"}");
    } catch (IOException e) {
      longTagThrew = e.getMessage() != null && e.getMessage().length() <= "bad release tag ".length() + 80;
    }
    check(longTagThrew, "a very long bad tag is cut to the 80-char one-line bound in the error");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("private static String leadingDigits(String s)")
            && updater.contains("private static int compareDigitRuns(String a, String b)")
            && !updater.contains("private static long parseLongOrZero("),
        "AppUpdater compares numeric parts as digit runs (parseLongOrZero saturation removed)");
    check(updater.contains("PhantomProcess.oneLine(tag, 80)") && updater.contains("PhantomProcess.oneLine(t, 80)"),
        "both bad-tag errors one-line the tag with an 80-char bound");
  }


  /**
   * v0.2.5 audit (cross-patch with PadCTS v1.2.8): crystal glass alpha scaling helper, GuideLinks
   * backslash/FORMAT rejection, update check URL / tag Location validation, html_url filtering,
   * release-note cleaning, non-positive budget handling and the manual API redirect guard.
   */
  private static void v025Audit() throws Exception {
    // ---- 1. UiTokens.scaleAlpha
    eq(255, UiTokens.scaleAlpha(255, 255), "scaleAlpha identity");
    eq(0, UiTokens.scaleAlpha(0, 255), "scaleAlpha zero base");
    eq(0, UiTokens.scaleAlpha(255, 0), "scaleAlpha zero factor");
    eq(128, UiTokens.scaleAlpha(128, 255), "scaleAlpha factor 255 keeps base");
    eq(0x14, UiTokens.scaleAlpha(0x14, 255), "scaleAlpha keeps the 0x14 translucent base");
    eq(10, UiTokens.scaleAlpha(0x14, 128), "scaleAlpha scales 20 by 128/255 to 10");
    eq(0, UiTokens.scaleAlpha(-5, 255), "scaleAlpha clamps negative base to 0");
    eq(255, UiTokens.scaleAlpha(999, 255), "scaleAlpha clamps a base over 255");
    eq(255, UiTokens.scaleAlpha(255, 999), "scaleAlpha clamps a factor over 255");

    // ---- 2. GuideLinks.isWebUrl hardening
    for (GuideLinks.Link l : GuideLinks.links()) {
      check(GuideLinks.isWebUrl(l.url), "official guide link passes isWebUrl: " + l.url);
    }
    check(GuideLinks.isWebUrl("https://github.com/WaraGe/PadGuard/releases/tag/v0.2.5"), "https GitHub URL passes");
    check(!GuideLinks.isWebUrl("http://github.com/WaraGe/PadGuard"), "http rejected (https only)");
    check(!GuideLinks.isWebUrl("javascript:alert(1)"), "javascript rejected");
    check(!GuideLinks.isWebUrl("https://github.com\\@evil.example/x"), "backslash rejected");
    check(!GuideLinks.isWebUrl("https://github.com/a b"), "space rejected");
    check(!GuideLinks.isWebUrl("https://github.com/a\u200Bb"), "zero-width space rejected");
    check(!GuideLinks.isWebUrl("https://github.com/a\u202Eb"), "bidi FORMAT rejected");
    check(!GuideLinks.isWebUrl("https://github.com/a\nb"), "newline rejected");
    check(!GuideLinks.isWebUrl("https://"), "empty host rejected");
    check(!GuideLinks.isWebUrl(null), "null rejected");

    // ---- 3. check URL / tag Location validation
    check(AppUpdater.isAllowedCheckUrl("https://api.github.com/repos/WaraGe/PadGuard/releases/latest"), "api.github.com allowed");
    check(AppUpdater.isAllowedCheckUrl("https://github.com/WaraGe/PadGuard/releases/tag/v0.2.5"), "github.com allowed");
    check(AppUpdater.isAllowedCheckUrl("https://api.github.com:443/repos/WaraGe/PadGuard/releases/latest"), "explicit 443 allowed for this repository's API path");
    for (String bad : new String[] {"http://api.github.com/x", "https://evil.example/x", "https://api.github.com:8443/x",
        "https://user@api.github.com/x", "https://github.com.evil.example/x", "file:///etc/passwd",
        "javascript:alert(1)", "", null}) {
      check(!AppUpdater.isAllowedCheckUrl(bad), "check URL rejected: " + bad);
    }
    check(AppUpdater.isAllowedTagLocation("/WaraGe/PadGuard/releases/tag/v0.2.5"), "root-relative tag location allowed");
    check(AppUpdater.isAllowedTagLocation("https://github.com/WaraGe/PadGuard/releases/tag/v0.2.5"), "https GitHub tag location allowed");
    check(!AppUpdater.isAllowedTagLocation("https://evil.example/WaraGe/PadGuard/releases/tag/v0.2.5"), "off-host tag Location rejected");
    check(!AppUpdater.isAllowedTagLocation("http://github.com/WaraGe/PadGuard/releases/tag/v0.2.5"), "http tag Location rejected");
    check(!AppUpdater.isAllowedTagLocation("https://github.com/WaraGe/PadGuard/releases"), "GitHub URL without the tag marker rejected");
    check(!AppUpdater.isAllowedTagLocation(null), "null Location rejected");
    eq(5, AppUpdater.MAX_API_REDIRECTS, "max API redirect hops is 5");

    // ---- 4. html_url validation on parse
    String goodHtml = "https://github.com/WaraGe/PadGuard/releases/tag/v0.2.5";
    AppUpdater.Release okRel = AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.5\",\"html_url\":\"" + goodHtml + "\"}");
    eq(goodHtml, okRel.htmlUrl, "valid GitHub html_url is kept");
    for (String bad : new String[] {"javascript:alert(1)", "http://github.com/WaraGe/PadGuard",
        "https://evil.example/release", "https://github.com\\@evil.example/x", "https://github.com/a b"}) {
      String escaped = bad.replace("\\", "\\\\").replace("\"", "\\\"");
      AppUpdater.Release r = AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.2.5\",\"html_url\":\"" + escaped + "\"}");
      eq("", r.htmlUrl, "invalid html_url is cleared: " + bad);
    }

    // ---- 5. Diagnostic.clean + summarizeNotes
    eq("red", Diagnostic.clean("\u001b[31mred\u001b[0m"), "clean strips ANSI CSI");
    eq("ok", Diagnostic.clean("\u001b]0;title\u0007ok"), "clean strips OSC");
    eq("ab", Diagnostic.clean("a\u202Eb"), "clean drops bidi override");
    eq("ab", Diagnostic.clean("a\u200Bb"), "clean drops zero-width space");
    eq("a b", Diagnostic.clean("a\u2028b"), "clean folds U+2028 to a space");
    eq("", Diagnostic.clean(null), "clean null -> empty");
    eq("", Diagnostic.clean("   \u200B "), "clean blank + zero-width -> empty");
    eq("x y", Diagnostic.clean("x\u001b\u001b[31m y"), "clean strips nested escapes at a fixed point");
    String notesClean = AppUpdater.summarizeNotes("**\u202Eevil** \u001b[31mred\u001b[0m\nsecond\u200B line", 6);
    check(!notesClean.contains("\u202E") && !notesClean.contains("\u200B") && !notesClean.contains("\u001b"),
        "summarizeNotes cleans bidi / zero-width / ESC from release notes");
    check(notesClean.contains("evil") && notesClean.contains("red") && notesClean.contains("second line"),
        "summarizeNotes keeps the readable text: " + notesClean);

    // ---- 6. non-positive budget is empty (never a 1-char guess)
    eq("", Diagnostic.oneLine("secret value", 0), "Diagnostic.oneLine max 0 -> empty");
    eq("", Diagnostic.oneLine("secret value", -3), "Diagnostic.oneLine negative max -> empty");
    eq("", AlertCompare.cleanMeta("device", 0), "AlertCompare.cleanMeta max 0 -> empty");
    eq("", AlertCompare.cleanMeta("device", -1), "AlertCompare.cleanMeta negative max -> empty");
    eq("", PhantomProcess.oneLine("abc", 0), "PhantomProcess.oneLine max 0 -> empty (unchanged)");

    // ---- 7. source contract: alpha scaling, manual redirect loop, openUrl guard
    String drawable = read("src/dev/warage/padguard/LiquidGlassDrawable.java");
    check(drawable.contains("UiTokens.scaleAlpha(tintAlpha, drawableAlpha)")
            && drawable.contains("drawableAlpha = a;")
            && !drawable.contains("fillPaint.setAlpha(")
            && !drawable.contains("hairlinePaint.setAlpha("),
        "LiquidGlassDrawable.setAlpha scales instead of overwriting paint alpha");
    check(drawable.contains("public int getAlpha() {\n    return drawableAlpha;"),
        "LiquidGlassDrawable.getAlpha returns the factor");
    String bar = read("src/dev/warage/padguard/LiquidGlassTabBar.java");
    check(bar.contains("UiTokens.scaleAlpha(baseAlpha, drawableAlpha)")
            && !bar.contains("fillPaint.setAlpha(")
            && !bar.contains("lensPaint.setAlpha(")
            && !bar.contains("pillRimPaint.setAlpha("),
        "PillDrawable.setAlpha scales instead of overwriting paint alpha");
    check(bar.contains("if (drawableAlpha < 255) pillAlpha = scaleAlpha(pillAlpha);"),
        "PillDrawable scales the translucent pill alpha by the drawable factor");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("static String fetchLatestApi(String apiUrl)")
            && updater.contains("setInstanceFollowRedirects(false)")
            && updater.contains("throw new IOException(\"blocked redirect\")")
            && updater.contains("throw new IOException(\"too many redirects\")")
            && updater.contains("String json = fetchLatestApi(apiUrl, UpdateCheck.FIRST_WAIT_MS, deadlineNanos);"),
        "AppUpdater follows API redirects manually and blocks off-host hops");
    check(updater.contains("isAllowedTagLocation(location)")
            && updater.contains("GuideLinks.isWebUrl(htmlUrl) || !isAllowedReleasePageUrl(htmlUrl)")
            && updater.contains("String line = Diagnostic.clean(raw);"),
        "AppUpdater validates the tag Location and html_url and cleans release notes");
    String links = read("src/dev/warage/padguard/GuideLinks.java");
    check(links.contains("if (c == '\\\\') return false;")
            && links.contains("Character.getType(c) == Character.FORMAT")
            && links.contains("url.startsWith(\"https://\")"),
        "GuideLinks rejects backslash, FORMAT characters and non-https URLs");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("if (!GuideLinks.isWebUrl(url)) return;")
            && main.contains("if (!GuideLinks.isOfficialLink(url) && !AppUpdater.isAllowedCheckUrl(url)) return;"),
        "openUrl only opens validated https GitHub URLs or an exact official guide link (v0.2.7)");

    // ---- 8. local server: off-host API redirect is blocked
    try (ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      Thread server = new Thread(() -> {
        for (int i = 0; i < 6; i++) {
          try (Socket sock = ss.accept()) {
            InputStream in = sock.getInputStream();
            byte[] buf = new byte[1024];
            StringBuilder req = new StringBuilder();
            int n;
            while ((n = in.read(buf)) != -1) {
              req.append(new String(buf, 0, n, StandardCharsets.ISO_8859_1));
              if (req.indexOf("\r\n\r\n") >= 0) break;
            }
            OutputStream out = sock.getOutputStream();
            out.write(("HTTP/1.1 302 Found\r\nLocation: https://evil.example/api\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                .getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
          } catch (IOException ignored) {
          }
        }
      });
      server.setDaemon(true);
      server.start();
      AppUpdater.Result blocked = AppUpdater.checkLatestFromUrls("v0.2.4", "http://127.0.0.1:" + port + "/api", "http://127.0.0.1:" + port + "/web");
      check(!blocked.ok && blocked.error.contains("blocked redirect"),
          "API redirect to another host is blocked: " + blocked.error);
    }
  }

  /**
   * v0.2.6 cross-patch audit (PadFont v1.2.9 / PayCal v0.4.5): load-time asset URL validation,
   * redirect-hop validation for downloads and .sha256 reads, repo-scoped 200-body tag parsing.
   */
  private static void v026Audit() throws Exception {
    // ---- 1. isAllowedDownloadUrl
    String good = "https://github.com/WaraGe/PadGuard/releases/download/v0.2.6/PadGuard-0.2.6.apk";
    String[] allowed = {good,
        "https://objects.githubusercontent.com/github-production-release-asset-2e65be/1/x",
        "https://release-assets.githubusercontent.com/github-production-release-asset/1/x",
        "https://api.github.com/repos/WaraGe/PadGuard/releases/assets/1",
        "http://127.0.0.1:43210/apk", "https://localhost:8443/x"};
    for (String u : allowed) check(AppUpdater.isAllowedDownloadUrl(u), "isAllowedDownloadUrl allows " + u);
    String[] denied = {null, "", "http://github.com/WaraGe/PadGuard/releases/download/v0.2.6/PadGuard-0.2.6.apk",
        "https://evil.example/WaraGe/PadGuard/releases/download/v0.2.6/PadGuard-0.2.6.apk",
        "https://github.com@evil.example/a", "https://user:pw@github.com/a",
        "https://github.com:8443/a", "https://evil.githubusercontent.com.evil.example/a",
        "https://notgithubusercontent.com/a", "file:///tmp/a", "javascript:alert(1)",
        // v0.2.9 (PadCTS v1.3.3 cross-patch): the *.githubusercontent.com wildcard is gone —
        // raw / user-images / gist hosts are no longer download hosts.
        "https://raw.githubusercontent.com/WaraGe/PadGuard/main/README.md",
        "https://user-images.githubusercontent.com/1/x",
        "https://gist.githubusercontent.com/1/x",
        "https://evil.objects.githubusercontent.com/x",
        "https://github.com\\@evil.example/a", "https://github.com./a"};
    for (String u : denied) check(!AppUpdater.isAllowedDownloadUrl(u), "isAllowedDownloadUrl refuses " + u);

    // ---- 2. parse-time asset URL validation (load time): untrusted URL discards the asset
    String okAsset = "{\"name\":\"PadGuard-0.2.6.apk\",\"browser_download_url\":\"" + good + "\",\"size\":10}";
    String okSha = "{\"name\":\"PadGuard-0.2.6.apk.sha256\",\"browser_download_url\":\"" + good + ".sha256\",\"size\":4}";
    AppUpdater.Release okRel = AppUpdater.parseLatestRelease(
        "{\"tag_name\":\"v0.2.6\",\"assets\":[" + okAsset + "," + okSha + "]}");
    check(good.equals(okRel.apkUrl) && (good + ".sha256").equals(okRel.shaUrl),
        "trusted release assets still parse");
    String[] badUrls = {"https://evil.example/PadGuard-0.2.6.apk",
        "http://github.com/WaraGe/PadGuard/releases/download/v0.2.6/PadGuard-0.2.6.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v0.2.6/PadGuard-0.2.6.apk?x=1",
        "https://github.com/WaraGe/PadGuard/releases/download/v0.2.6/PadGuard-0.2.6.apk#frag",
        "https://github.com/Other/PadGuard/releases/download/v0.2.6/PadGuard-0.2.6.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v0.2.6/../evil.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v0.2.6/PadGuard-0.2.6.apk\\x",
        " https://github.com/WaraGe/PadGuard/releases/download/v0.2.6/PadGuard-0.2.6.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v0.2.6/PadGuard-0.2.6.apk ",
        "https://objects.githubusercontent.com/x/PadGuard-0.2.6.apk"};
    for (String bad : badUrls) {
      String doc = "{\"tag_name\":\"v0.2.6\",\"assets\":[{\"name\":\"PadGuard-0.2.6.apk\",\"browser_download_url\":\""
          + bad.replace("\\", "\\\\") + "\"}]}";
      AppUpdater.Release r = AppUpdater.parseLatestRelease(doc);
      check(r.apkName == null && r.apkUrl == null,
          "untrusted asset URL is discarded at parse time: " + bad);
    }
    // a bad .sha256 URL is dropped while the trusted APK stays
    String mixedSha = "{\"tag_name\":\"v0.2.6\",\"assets\":[" + okAsset
        + ",{\"name\":\"PadGuard-0.2.6.apk.sha256\",\"browser_download_url\":\"https://evil.example/sha\"}]}";
    AppUpdater.Release mixedRel = AppUpdater.parseLatestRelease(mixedSha);
    check(good.equals(mixedRel.apkUrl) && mixedRel.shaName == null && mixedRel.shaUrl == null,
        "a bad checksum asset URL is dropped while the trusted APK asset remains");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("if (!trustedReleaseAssetUrl((String) auRaw)) continue;"),
        "parseLatestRelease applies trustedReleaseAssetUrl while loading assets");

    // ---- 3. 200-body tag parsing: repo path + version-like tag + quote termination
    eq("v0.2.6", AppUpdater.tagFromLatestPageBody(
            "<link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.2.6\">page"),
        "quoted repo release tag ends at the closing quote");
    eq("v0.2.6", AppUpdater.tagFromLatestPageBody(
            "<a href=\"/WaraGe/PadGuard/releases/tag/v0.2.6\">x</a>"),
        "root-relative repo tag is read");
    eq("v0.3.0", AppUpdater.tagFromLatestPageBody(
            "<a href=\"/OtherUser/PadGuard/releases/tag/v9.9.9\">other</a>"
                + "<a href=\"/WaraGe/PadGuard/releases/tag/v0.3.0\">ours</a>"),
        "another repository's tag is skipped and this repository's tag is used");
    check(AppUpdater.tagFromLatestPageBody(
            "<a href=\"https://github.com/OtherUser/Fork/releases/tag/v1.0.0\">o</a>") == null,
        "only another repository's tag -> null");
    check(AppUpdater.tagFromLatestPageBody(
            "<a href=\"/WaraGe/PadGuard/releases/tag/latest\">bad</a>") == null,
        "non-version-like tag in the page -> null");
    check(AppUpdater.tagFromLatestPageBody(
            "<a href=\"/WaraGe/PadGuard/releases/tag/v0.2%206\">bad</a>") == null,
        "percent-encoded tag is skipped");
    check(AppUpdater.tagFromLatestPageBody(null) == null, "null body -> null");
    check(AppUpdater.tagFromHtml("<a href=\"/Other/releases/tag/v1.0.0\">other repo</a>") == null,
        "tagFromHtml also requires this repository's path");
    try (java.io.InputStream in = new ByteArrayInputStream(
        "<a href=\"/OtherRepo/Other/releases/tag/v9.9.9\">o</a>".getBytes(StandardCharsets.UTF_8))) {
      check(AppUpdater.readHtmlTag(in, 4096) == null, "readHtmlTag ignores another repository's tag link");
    }

    // ---- 4. fetchLatestTag over real local HTTP: 200 body / other-repo / bogus / Location
    final String[] responses = new String[4];
    responses[0] = "HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nConnection: close\r\n\r\n"
        + "<html><head><link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.2.6\"></head></html>";
    responses[1] = "HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nConnection: close\r\n\r\n"
        + "<html><a href=\"/OtherUser/Fork/releases/tag/v9.9.9\">other</a></html>";
    responses[2] = "HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nConnection: close\r\n\r\n"
        + "<html><a href=\"/WaraGe/PadGuard/releases/tag/latest\">bad</a></html>";
    responses[3] = "HTTP/1.1 302 Found\r\nLocation: https://github.com/SomeoneElse/PadGuard/releases/tag/v9.9.9\r\nConnection: close\r\n\r\n";
    try (ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      Thread server = new Thread(() -> {
        for (int i = 0; i < responses.length; i++) {
          try (Socket sock = ss.accept()) {
            InputStream in = sock.getInputStream();
            byte[] buf = new byte[1024];
            StringBuilder req = new StringBuilder();
            int n;
            while ((n = in.read(buf)) != -1) {
              req.append(new String(buf, 0, n, StandardCharsets.ISO_8859_1));
              if (req.indexOf("\r\n\r\n") >= 0) break;
            }
            OutputStream out = sock.getOutputStream();
            out.write(responses[i].getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
          } catch (IOException ignored) {
          }
        }
      });
      server.setDaemon(true);
      server.start();
      String base = "http://127.0.0.1:" + port + "/latest";
      eq("v0.2.6", AppUpdater.fetchLatestTag(base), "fetchLatestTag reads a repo tag from a 200 page");
      for (int i = 1; i <= 3; i++) {
        boolean threw = false;
        try {
          AppUpdater.fetchLatestTag(base);
        } catch (IOException e) {
          threw = true;
        }
        check(threw, i == 1 ? "200 page with only another repo's tag throws"
            : i == 2 ? "200 page with a bogus tag throws"
            : "302 Location to another repo's tag is rejected");
      }
    }

    // ---- 5. downloadVerified / httpGetAllowedString: off-host redirect blocked before writing
    File dir = new File(System.getProperty("java.io.tmpdir"), "padguard-v026-audit-" + System.nanoTime());
    check(dir.mkdirs() || dir.isDirectory(), "temp audit dir");
    File dst = new File(dir, "PadGuard-0.2.6.apk");
    try (ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      Thread server = new Thread(() -> {
        try (Socket sock = ss.accept()) {
          InputStream in = sock.getInputStream();
          byte[] buf = new byte[1024];
          StringBuilder req = new StringBuilder();
          int n;
          while ((n = in.read(buf)) != -1) {
            req.append(new String(buf, 0, n, StandardCharsets.ISO_8859_1));
            if (req.indexOf("\r\n\r\n") >= 0) break;
          }
          OutputStream out = sock.getOutputStream();
          out.write(("HTTP/1.1 302 Found\r\nLocation: https://evil.example/PadGuard-0.2.6.apk\r\nConnection: close\r\n\r\n")
              .getBytes(StandardCharsets.ISO_8859_1));
          out.flush();
        } catch (IOException ignored) {
        }
      });
      server.setDaemon(true);
      server.start();
      boolean blocked = false;
      try {
        AppUpdater.downloadVerified("http://127.0.0.1:" + port + "/apk", dst, null, 0, null);
      } catch (IOException e) {
        blocked = e.getMessage() != null && e.getMessage().contains("blocked redirect");
      }
      check(blocked, "downloadVerified rejects a redirect to an untrusted host (blocked redirect)");
      check(!dst.exists() && !new File(dst.getAbsolutePath() + ".part").exists(),
          "a blocked redirect writes nothing (no APK, no .part)");
    }
    boolean preBlocked = false;
    try {
      AppUpdater.httpGetAllowedString("http://evil.example/PadGuard-0.2.6.apk.sha256", 500, 500);
    } catch (IOException e) {
      preBlocked = e.getMessage() != null && e.getMessage().contains("disallowed download url");
    }
    check(preBlocked, "httpGetAllowedString refuses a non-GitHub URL before connecting");
    boolean dlBlocked = false;
    try {
      AppUpdater.downloadVerified("https://evil.example/a.apk", dst, null, 0, null);
    } catch (IOException e) {
      dlBlocked = e.getMessage() != null && e.getMessage().contains("disallowed download url");
    }
    check(dlBlocked, "downloadVerified refuses a non-GitHub asset URL before connecting");
    writeText(dst, "X");
    check(dst.delete() && dir.delete(), "temp audit files cleaned");

    // ---- 6. source contracts
    check(updater.contains("MAX_DOWNLOAD_REDIRECTS = 5;")
            && updater.contains("private static HttpURLConnection openAllowedDownload(")
            && updater.contains("if (!isAllowedDownloadUrl(next)) throw new IOException(\"blocked redirect\");")
            && updater.contains("openFollowingRedirects(url, deadlineNanos)")
            && updater.contains("openAllowedDownload(")
            && updater.contains("public static String httpGetAllowedString(")
            && updater.contains("public static String tagFromLatestPageBody(String body)"),
        "AppUpdater implements hop-validated downloads, .sha256 fetch and the repo-scoped page tag parser");
    String mainSrc = read("src/dev/warage/padguard/MainActivity.java");
    check(mainSrc.contains("AppUpdater.httpGetAllowedString(rel.shaUrl, AppUpdater.TIMEOUT_MS, AppUpdater.TIMEOUT_MS)"),
        "MainActivity reads the .sha256 asset through the hop-validated fetch");
    check(AppUpdater.isAllowedTagLocation("/WaraGe/PadGuard/releases/tag/v0.2.6")
            && !AppUpdater.isAllowedTagLocation("https://github.com/SomeoneElse/Fork/releases/tag/v9.9.9")
            && !AppUpdater.isAllowedTagLocation("/SomeoneElse/PadGuard/releases/tag/v9.9.9"),
        "isAllowedTagLocation restricts Location tags to this repository's path");
  }

  /**
   * v0.2.7 audit (cross-patch with PadFont v1.3.0 / PadCTS v1.3.0 / PadRemote v0.1.20):
   * repository-scoped check URL policy (paths, dot segments, FORMAT/control/backslash characters),
   * protocol-relative and traversal tag Locations, download URL character rule, one-line release
   * notes summary, decimal KB/MB/GB size labels and pending APK metadata labels.
   */
  private static void v027Audit() throws Exception {
    // ---- 1. check URL policy is limited to THIS repository's own paths
    for (String good : new String[] {
        "https://api.github.com/repos/WaraGe/PadGuard/releases/latest",
        "https://api.github.com/repos/WaraGe/PadGuard/releases/tags/v0.2.7",
        "https://api.github.com:443/repos/WaraGe/PadGuard/releases/latest",
        "https://github.com/WaraGe/PadGuard",
        "https://github.com/WaraGe/PadGuard/releases/latest",
        "https://github.com/WaraGe/PadGuard/releases/tag/v0.2.7"}) {
      check(AppUpdater.isAllowedCheckUrl(good), "allowed check URL: " + good);
    }
    for (String bad : new String[] {
        // v0.3.0: the API host is limited to this repository's releases endpoints
        "https://api.github.com/repos/WaraGe/PadGuard",
        "https://api.github.com/repos/WaraGe/PadGuard/issues/1",
        "https://api.github.com/repos/WaraGe/PadGuard/pulls",
        "https://api.github.com/repos/Other/Repo/releases/latest",
        "https://api.github.com/repos/WaraGe/PadGuard-fork/releases/latest",
        "https://api.github.com/x",
        "https://api.github.com/",
        "https://github.com/Other/Repo/releases/tag/v0.2.7",
        "https://github.com/WaraGe/PadGuard-evil/releases/tag/v0.2.7",
        "https://github.com/WaraGe",
        "https://api.github.com/repos/WaraGe/PadGuard/../../Other/Repo",
        "https://api.github.com/repos/WaraGe/PadGuard/./releases/latest",
        "https://github.com/WaraGe/PadGuard/releases/tag/v1%2e2",
        "https://api.github.com/repos/WaraGe/PadGuard/releases/latest\u202E",
        "https://api.github.com/repos/WaraGe/PadGuard/releases/latest\u200B",
        "https://api.github.com/repos/WaraGe/PadGuard/releases/latest\n",
        " https://api.github.com/repos/WaraGe/PadGuard/releases/latest",
        "https://api.github.com/repos/WaraGe/PadGuard/releases/latest ",
        "https://api.github.com/repos/WaraGe/PadGuard/a b",
        "https://api.github.com/repos/WaraGe/PadGuard/a\\b",
        "https://api.github.com:8443/repos/WaraGe/PadGuard/releases/latest",
        "https://user@api.github.com/repos/WaraGe/PadGuard/releases/latest",
        "http://api.github.com/repos/WaraGe/PadGuard/releases/latest",
        "https://api.github.com.evil.example/repos/WaraGe/PadGuard/releases/latest"}) {
      check(!AppUpdater.isAllowedCheckUrl(bad), "rejected check URL: " + bad);
    }
    check(AppUpdater.hasSafePath("/a/b/c") && !AppUpdater.hasSafePath("/a/../b") && !AppUpdater.hasSafePath("/a/./b")
            && !AppUpdater.hasSafePath("a/b") && !AppUpdater.hasSafePath("/a b") && !AppUpdater.hasSafePath("/a%20b")
            && !AppUpdater.hasSafePath("/a\\b") && !AppUpdater.hasSafePath(null) && !AppUpdater.hasSafePath(""),
        "hasSafePath: literal segments only, plain URL path characters");
    check(!AppUpdater.hasUrlSafeChars("a b") && !AppUpdater.hasUrlSafeChars("a\u202Eb") && !AppUpdater.hasUrlSafeChars("a\\b")
            && !AppUpdater.hasUrlSafeChars("a\nb") && AppUpdater.hasUrlSafeChars("https://github.com/a/b?c=1"),
        "hasUrlSafeChars rejects space, bidi, backslash and newline");

    // ---- 2. tag Location: protocol-relative //evil, traversal and other repos are refused
    check(AppUpdater.isAllowedTagLocation("/WaraGe/PadGuard/releases/tag/v0.2.7")
            && AppUpdater.isAllowedTagLocation("https://github.com/WaraGe/PadGuard/releases/tag/v0.2.7")
            && AppUpdater.isAllowedTagLocation("https://github.com:443/WaraGe/PadGuard/releases/tag/v0.2.7#frag")
            && AppUpdater.isAllowedTagLocation("/WaraGe/PadGuard/releases/tag/v0.2.7?x=1"),
        "this repository's tag Location (root-relative or https github.com) is allowed");
    for (String bad : new String[] {
        "//evil.example/WaraGe/PadGuard/releases/tag/v9.9.9",
        "//github.com/WaraGe/PadGuard/releases/tag/v9.9.9",
        "/WaraGe/PadGuard/releases/tag/../../Other/x",
        "https://github.com/WaraGe/PadGuard/releases/tag/../x",
        "/WaraGe/PadGuard/releases/tag/",
        "/WaraGe/PadGuard/releases/tag/v1.0.0\u202E",
        " /WaraGe/PadGuard/releases/tag/v1.0.0",
        "/WaraGe/PadGuard/releases/tag/v1.0.0 ",
        "/WaraGe/PadGuard/releases/tag/v1%20bad",
        "https://evil.example/WaraGe/PadGuard/releases/tag/v9.9.9",
        "http://github.com/WaraGe/PadGuard/releases/tag/v9.9.9",
        "/Other/PadGuard/releases/tag/v9.9.9",
        "/WaraGe/PadGuard/releases/",
        ""}) {
      check(!AppUpdater.isAllowedTagLocation(bad), "rejected tag Location: " + bad);
    }

    // ---- 3. download URL: plain URL characters only (loopback test seam still allowed)
    check(AppUpdater.isAllowedDownloadUrl("https://github.com/WaraGe/PadGuard/releases/download/v0.2.7/PadGuard-0.2.7.apk.sha256")
            && AppUpdater.isAllowedDownloadUrl("http://127.0.0.1:8080/a.apk"),
        "download URL policy keeps GitHub release hosts and the loopback test seam");
    for (String bad : new String[] {
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a.apk\n",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a\u202Eb.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a\\b.apk",
        " https://github.com/WaraGe/PadGuard/releases/download/v1/a.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a.apk "}) {
      check(!AppUpdater.isAllowedDownloadUrl(bad), "rejected download URL: " + bad);
    }

    // ---- 4. live fetchLatestTag: protocol-relative Location / traversal are not trusted
    final String[] responses = new String[3];
    responses[0] = "HTTP/1.1 302 Found\r\nLocation: //evil.example/WaraGe/PadGuard/releases/tag/v9.9.9\r\nConnection: close\r\n\r\n";
    responses[1] = "HTTP/1.1 302 Found\r\nLocation: /WaraGe/PadGuard/releases/tag/../../Other/x\r\nConnection: close\r\n\r\n";
    responses[2] = "HTTP/1.1 302 Found\r\nLocation: /WaraGe/PadGuard/releases/tag/v0.2.7?x=1\r\nConnection: close\r\n\r\n";
    try (ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      Thread server = new Thread(() -> {
        for (int i = 0; i < responses.length; i++) {
          try (Socket sock = ss.accept()) {
            InputStream in = sock.getInputStream();
            byte[] buf = new byte[1024];
            StringBuilder req = new StringBuilder();
            int n;
            while ((n = in.read(buf)) != -1) {
              req.append(new String(buf, 0, n, StandardCharsets.ISO_8859_1));
              if (req.indexOf("\r\n\r\n") >= 0) break;
            }
            OutputStream out = sock.getOutputStream();
            out.write(responses[i].getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
          } catch (IOException ignored) {
          }
        }
      });
      server.setDaemon(true);
      server.start();
      String base = "http://127.0.0.1:" + port + "/latest";
      for (int i = 0; i < 2; i++) {
        boolean threw = false;
        try {
          String t = AppUpdater.fetchLatestTag(base);
          threw = t != null && !t.isEmpty();
        } catch (IOException e) {
          threw = true;
        }
        check(threw, i == 0 ? "302 Location //evil.example/... is refused" : "302 Location with .. traversal is refused");
      }
      eq("v0.2.7", AppUpdater.fetchLatestTag(base), "valid root-relative tag Location with a query is read");
    }

    // ---- 5. decimal size labels (KB/MB/GB/TB only)
    eq("0 B", AppUpdater.formatBytes(0), "0 bytes");
    eq("999 B", AppUpdater.formatBytes(999), "999 bytes stays in B");
    eq("1.00 KB", AppUpdater.formatBytes(1000), "1,000 B = 1.00 KB");
    eq("634.85 KB", AppUpdater.formatBytes(634852), "634,852 B in decimal KB");
    eq("644.36 KB", AppUpdater.formatBytes(644357), "644,357 B in decimal KB");
    eq("1.00 MB", AppUpdater.formatBytes(1_000_000), "1,000,000 B = 1.00 MB");
    eq("1.00 MB", AppUpdater.formatBytes(999_999), "999,999 B promotes to 1.00 MB instead of 1000.00 KB");
    eq("1.00 GB", AppUpdater.formatBytes(999_999_999L), "999,999,999 B promotes to 1.00 GB");
    eq("1.50 TB", AppUpdater.formatBytes(1_500_000_000_000L), "terabytes");
    eq("", AppUpdater.formatBytes(-1), "negative size is blank");
    for (long b : new long[] {0, 999, 1000, 634852, 999_999, 1_000_000, 999_999_999L, 1_500_000_000_000L}) {
      String label = AppUpdater.formatBytes(b);
      check(!label.contains("iB") && !label.contains("KiB") && !label.contains("MiB") && !label.contains("GiB"),
          "no binary units: " + label);
    }

    // ---- 6. one-line release-notes summary for the update card
    String line = AppUpdater.summarizeLine("## PadGuard v0.2.7\n\n- **Paste readings** for ? factors\n- `score` trend", 220);
    check(line.contains("PadGuard v0.2.7") && line.contains("Paste readings") && line.contains(" · ")
            && !line.contains("#") && !line.contains("**") && !line.contains("`"),
        "summarizeLine joins cleaned lines with ·: " + line);
    check(AppUpdater.summarizeLine(null, 220).isEmpty() && AppUpdater.summarizeLine("", 220).isEmpty(),
        "null / empty notes summary is blank");
    String shortLine = AppUpdater.summarizeLine("first line\nsecond line\nthird line", 12);
    check(shortLine.length() <= 12 && shortLine.endsWith("\u2026"), "summary respects maxChars: " + shortLine);
    String dirty = AppUpdater.summarizeLine("a\u202Eb\u001b[31mred\u001b[0m", 100);
    check(!dirty.contains("\u202E") && !dirty.contains("\u001b"), "summary cleans bidi and ANSI escapes");

    // ---- 7. pending APK metadata labels (unparsed fields are "?", never guessed)
    AppUpdater.PendingMeta meta = new AppUpdater.PendingMeta(28, 37L, " 0.2.7 ", 644357L);
    eq("v0.2.7", meta.versionLabel(), "pending version label");
    eq("37", meta.versionCodeLabel(), "pending version code label");
    eq("28", meta.minSdkLabel(), "pending minSdk label");
    eq("644.36 KB", AppUpdater.formatBytes(meta.sizeBytes), "pending APK size in KB");
    AppUpdater.PendingMeta emptyMeta = new AppUpdater.PendingMeta(-1, -2L, null, -5L);
    eq("?", emptyMeta.versionLabel(), "missing version -> ?");
    eq("?", emptyMeta.versionCodeLabel(), "missing version code -> ?");
    eq("?", emptyMeta.minSdkLabel(), "missing minSdk -> ?");
    eq(0L, emptyMeta.sizeBytes, "negative size clamps to 0");
    eq(32, new AppUpdater.PendingMeta(28, 37L, "1234567890123456789012345678901234567890", 1L).versionName.length(),
        "overlong versionName is clipped to 32 chars");

    // ---- 8. source contracts + six-language strings
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("static boolean hasUrlSafeChars(String s)")
            && updater.contains("static boolean hasSafePath(String path)")
            && updater.contains("if (!hasUrlSafeChars(rawLoc)) throw new IOException(\"blocked redirect\");")
            && updater.contains("if (!hasUrlSafeChars(u)) return false;")
            && updater.contains("if (l.startsWith(\"//\")) return false;")
            && updater.contains("public static String summarizeLine(String body, int maxChars)")
            && updater.contains("public static String formatBytes(long bytes)")
            && updater.contains("public static final class PendingMeta"),
        "AppUpdater implements the v0.2.7 URL hardening and update-card helpers");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("AppUpdater.summarizeLine(rel.body, UPDATE_NOTES_MAX_CHARS)")
            && main.contains("AppUpdater.formatBytes(rel.apkSize)")
            && main.contains("AppUpdater.formatBytes(meta.sizeBytes)")
            && main.contains("private AppUpdater.PendingMeta readPendingMeta(File apk)")
            && main.contains("readPendingMeta(pendingInstall)")
            && main.contains("setUpdateDetails(res.release)")
            && main.contains("clearUpdateDetails()")
            && main.contains("Lang.f(\"update_notes_summary\"")
            && main.contains("Lang.f(\"update_apk_size\"")
            && main.contains("\"update_pending_meta\""),
        "MainActivity update card shows the notes summary, APK size and pending APK metadata");
    for (String code : Lang.CODES) {
      check(Lang.hasKey("update_notes_summary") && Lang.hasKey("update_apk_size") && Lang.hasKey("update_pending_meta"),
          code + " update card strings exist");
      String sizeText = Lang.format(code, "update_apk_size", AppUpdater.formatBytes(644357));
      check(sizeText.contains("644.36 KB"), code + " update_apk_size formats the decimal size");
      String metaText = Lang.format(code, "update_pending_meta", "v0.2.7", "37", "28", "644.36 KB");
      check(metaText.contains("v0.2.7") && metaText.contains("37") && metaText.contains("28") && metaText.contains("644.36 KB"),
          code + " update_pending_meta formats version, code, minSdk and size");
      String notesText = Lang.format(code, "update_notes_summary", "요약");
      check(notesText.contains("요약"), code + " update_notes_summary formats the summary");
    }
  }

  /**
   * v0.2.8 audit (PadCTS v1.3.2 / SmoothOS v0.4.2 cross-patch): repo-scoped literal-path download
   * URL policy (the real ~947-char signed GitHub 302 Location passes), downloadBytes(url, allowed)
   * with MAX_REDIRECT_HOPS over a local fake HTTP server (allowed hops, blocked hops never
   * requested, loop stops at 5), shortFingerprint, notesCollapsible / notesFull and the release
   * page URL policy.
   */
  private static void v028Audit() throws Exception {
    // ---- 1. signed GitHub release-asset Location captured live (v0.2.7 probe, 947 chars)
    final String liveLocation = "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/a92d1419-cbee-4983-a603-25a327aaa961?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T08%3A20%3A46Z&rscd=attachment%3B+filename%3DPadGuard-0.2.7.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T07%3A20%3A05Z&ske=2026-12-29T08%3A20%3A46Z&sks=b&skv=2018-11-09&sig=AgQWpybvKxGuBDzBUcULbyF9Xi7KxfG7NEOdxQw93%2Bc%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODUyOTkwMywibmJmIjoxNzk4NTI5NjAzLCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ._ne34wvqGeZ5-dlRGbXMvN00DUBcb7-_Tgds6ofWeOQ&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.2.7.apk&response-content-type=application%2Fvnd.android.package-archive";
    eq(947, liveLocation.length(), "live GitHub 302 Location is 947 chars (inside the 2,048 cap)");
    check(AppUpdater.isAllowedDownloadUrl(liveLocation),
        "the real signed release-assets.githubusercontent.com Location passes the hardened policy");
    check(AppUpdater.isAllowedDownloadUrl(
            "https://github.com/WaraGe/PadGuard/releases/download/v0.2.8/PadGuard-0.2.8.apk")
            && AppUpdater.isAllowedDownloadUrl(
                "https://github.com/WaraGe/PadGuard/releases/download/v0.2.8/PadGuard-0.2.8.apk.sha256")
            && AppUpdater.isAllowedDownloadUrl(
                "https://api.github.com/repos/WaraGe/PadGuard/releases/assets/1")
            && AppUpdater.isAllowedDownloadUrl(
                "https://objects.githubusercontent.com/github-production-release-asset-2e65be/1/x"),
        "this repository's release download, .sha256, asset API and objects.githubusercontent paths are allowed");
    for (String bad : new String[] {
        "https://github.com/Other/Repo/releases/download/v1/a.apk",
        "https://github.com/WaraGe/PadGuard-fork/releases/download/v1/a.apk",
        "https://github.com/WaraGe/PadGuard/releases/tag/v0.2.8",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/../evil.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/./v1/a.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a%20b.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a.apk\\x",
        "https://api.github.com/repos/Other/Repo/releases/assets/1",
        "https://api.github.com/repos/WaraGe/PadGuard/../../Other/Repo",
        "https://release-assets.githubusercontent.com/github-production-release-asset/../x",
        "https://release-assets.githubusercontent.com/github-production-release-asset/%2e%2e/x",
        "https://release-assets.githubusercontent.com/a b",
        "https://release-assets.githubusercontent.com/a\\b",
        "https://release-assets.githubusercontent.com/a\u202Eb",
        "https://release-assets.githubusercontent.com/" + rep('a', 2048),
        "https://evil.githubusercontent.com.evil.example/a",
        "https://notgithubusercontent.com/a",
        "http://github.com/WaraGe/PadGuard/releases/download/v1/a.apk",
        "https://github.com:8443/WaraGe/PadGuard/releases/download/v1/a.apk",
        "https://user@github.com/WaraGe/PadGuard/releases/download/v1/a.apk"}) {
      check(!AppUpdater.isAllowedDownloadUrl(bad), "hardened download URL policy refuses: " + bad);
    }
    check(AppUpdater.isAllowedDownloadUrl("http://127.0.0.1:8080/a.apk"),
        "the loopback test-server seam is kept (parse-time trustedReleaseAssetUrl only takes github.com)");
    eq(5, AppUpdater.MAX_REDIRECT_HOPS, "MAX_REDIRECT_HOPS is 5");
    eq(5, AppUpdater.MAX_DOWNLOAD_REDIRECTS, "MAX_DOWNLOAD_REDIRECTS stays 5");

    // ---- 2. downloadBytes(url, allowed): local fake HTTP server hop tests
    final int[] loopHits = new int[1];
    final java.util.concurrent.atomic.AtomicInteger requests = new java.util.concurrent.atomic.AtomicInteger();
    try (ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      final String base = "http://127.0.0.1:" + port;
      Thread server = new Thread(() -> {
        while (!ss.isClosed()) {
          try (Socket sock = ss.accept()) {
            requests.incrementAndGet();
            InputStream in = sock.getInputStream();
            byte[] buf = new byte[1024];
            StringBuilder req = new StringBuilder();
            int n;
            while ((n = in.read(buf)) != -1) {
              req.append(new String(buf, 0, n, StandardCharsets.ISO_8859_1));
              if (req.indexOf("\r\n\r\n") >= 0) break;
            }
            String first = req.toString().split(" ").length > 1 ? req.toString().split(" ")[1] : "";
            String resp;
            if (first.equals("/ok")) {
              resp = "HTTP/1.1 200 OK\r\nContent-Length: 9\r\nConnection: close\r\n\r\nAPK-BYTES";
            } else if (first.equals("/sha")) {
              resp = "HTTP/1.1 200 OK\r\nContent-Length: 3\r\nConnection: close\r\n\r\nsha";
            } else if (first.equals("/hop1")) {
              resp = "HTTP/1.1 302 Found\r\nLocation: /ok\r\nConnection: close\r\n\r\n";
            } else if (first.equals("/hop2")) {
              resp = "HTTP/1.1 302 Found\r\nLocation: " + base + "/hop1\r\nConnection: close\r\n\r\n";
            } else if (first.equals("/to-blocked")) {
              resp = "HTTP/1.1 302 Found\r\nLocation: http://evil.example/x\r\nConnection: close\r\n\r\n";
            } else if (first.equals("/dir/to-rel")) {
              resp = "HTTP/1.1 302 Found\r\nLocation: ../to-blocked\r\nConnection: close\r\n\r\n";
            } else if (first.equals("/to-file")) {
              resp = "HTTP/1.1 302 Found\r\nLocation: file:///etc/passwd\r\nConnection: close\r\n\r\n";
            } else if (first.equals("/loop")) {
              loopHits[0]++;
              resp = "HTTP/1.1 302 Found\r\nLocation: /loop\r\nConnection: close\r\n\r\n";
            } else if (first.equals("/space")) {
              resp = "HTTP/1.1 302 Found\r\nLocation: /o k\r\nConnection: close\r\n\r\n";
            } else {
              resp = "HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n";
            }
            OutputStream out = sock.getOutputStream();
            out.write(resp.getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
          } catch (IOException ignored) {
          }
        }
      });
      server.setDaemon(true);
      server.start();
      java.util.function.Predicate<String> allowLocal = t -> t.startsWith(base);
      byte[] ok = AppUpdater.downloadBytes(base + "/ok", allowLocal);
      check(ok != null && "APK-BYTES".equals(new String(ok, StandardCharsets.UTF_8)),
          "downloadBytes reads a 200 body");
      byte[] sha = AppUpdater.downloadBytes(base + "/sha", allowLocal);
      check(sha != null && "sha".equals(new String(sha, StandardCharsets.UTF_8)),
          "downloadBytes reads a short .sha256 style body");
      byte[] hop = AppUpdater.downloadBytes(base + "/hop1", allowLocal);
      check(hop != null && "APK-BYTES".equals(new String(hop, StandardCharsets.UTF_8)),
          "a relative Location hop is resolved and followed");
      byte[] hop2 = AppUpdater.downloadBytes(base + "/hop2", allowLocal);
      check(hop2 != null && "APK-BYTES".equals(new String(hop2, StandardCharsets.UTF_8)),
          "an absolute Location hop is followed");
      int before = requests.get();
      check(AppUpdater.downloadBytes(base + "/to-blocked", allowLocal) == null,
          "a redirect to a host outside the policy returns null");
      check(AppUpdater.downloadBytes(base + "/dir/to-rel", allowLocal) == null,
          "a relative redirect that lands on a blocked hop returns null");
      check(AppUpdater.downloadBytes(base + "/to-file", allowLocal) == null,
          "a redirect to file:// is refused");
      check(AppUpdater.downloadBytes(base + "/space", allowLocal) == null,
          "a Location with a raw space is refused before resolving");
      int after = requests.get();
      // /to-blocked: 1 local request (the evil host is never contacted); /dir/to-rel: 2 (dir +
      // resolved local /to-blocked); /to-file: 1; /space: 1 -> 5 local requests in total.
      eq(5, after - before, "blocked hops are never requested (only the local redirectors were hit)");
      check(AppUpdater.downloadBytes(base + "/loop", allowLocal) == null,
          "a redirect loop returns null");
      eq(AppUpdater.MAX_REDIRECT_HOPS, loopHits[0],
          "the redirect loop stops after MAX_REDIRECT_HOPS (5) requests, no sixth");
      check(AppUpdater.downloadBytes(base + "/missing", allowLocal) == null,
          "a 404 returns null");
      check(AppUpdater.downloadBytes(base + "/ok", null) == null, "a null policy refuses");
      check(AppUpdater.downloadBytes("http://evil.example/a.apk") == null,
          "the default policy refuses a plain-http non-GitHub URL before connecting");
      check(AppUpdater.downloadBytes("file:///etc/passwd") == null,
          "the default policy refuses file://");
      try {
        ss.close();
      } catch (IOException ignored) {
      }
    }

    // ---- 3. shortFingerprint
    eq("612dfbf9\u202632948c",
        AppUpdater.shortFingerprint("612dfbf9940eda967db27381fa92ec0fecb3b7c78b55696bd0da731e0f32948c"),
        "shortFingerprint is first 8 + ellipsis + last 6 hex");
    eq("612dfbf9\u202632948c",
        AppUpdater.shortFingerprint("612DFBF9940EDA967DB27381FA92EC0FECB3B7C78B55696BD0DA731E0F32948C"),
        "upper-case hex is lower-cased");
    check("".equals(AppUpdater.shortFingerprint("not-a-digest"))
            && "".equals(AppUpdater.shortFingerprint(""))
            && "".equals(AppUpdater.shortFingerprint(null))
            && "".equals(AppUpdater.shortFingerprint("612dfbf9"))
            && "".equals(AppUpdater.shortFingerprint(rep('z', 64)))
            && "".equals(AppUpdater.shortFingerprint(rep('a', 65))),
        "shortFingerprint rejects anything that is not a 64-hex digest");
    check(AppUpdater.isSha256Hex(rep('a', 64)) && !AppUpdater.isSha256Hex(rep('a', 63))
            && !AppUpdater.isSha256Hex(rep('g', 64)) && !AppUpdater.isSha256Hex(null),
        "isSha256Hex requires exactly 64 hex characters");

    // ---- 4. notesCollapsible / notesFull
    final String longNotes = "## PadGuard v0.2.8\n\n- **Feature one** " + rep('x', 120)
        + "\n- `Feature two` " + rep('y', 150) + "\n\u202Ehidden\u001b[31mred\u001b[0m";
    String full = AppUpdater.notesFull(longNotes);
    check(AppUpdater.notesCollapsible(longNotes), "long release notes are collapsible");
    check(full.length() > AppUpdater.NOTES_SUMMARY_CHARS && full.length() <= AppUpdater.NOTES_FULL_MAX_CHARS,
        "notesFull is longer than the collapsed summary and within NOTES_FULL_MAX_CHARS");
    check(full.contains(rep('x', 120)) && full.contains(rep('y', 150)),
        "notesFull keeps long paragraphs whole (no 140-char per-line cut)");
    check(!full.contains("#") && !full.contains("**") && !full.contains("`")
            && !full.contains("\u202E") && !full.contains("\u001b"),
        "notesFull strips markdown, bidi and ANSI escapes");
    check(AppUpdater.summarizeLine(longNotes, AppUpdater.NOTES_SUMMARY_CHARS).length() <= AppUpdater.NOTES_SUMMARY_CHARS,
        "the collapsed summary stays within NOTES_SUMMARY_CHARS (220)");
    check(!AppUpdater.notesCollapsible("short note")
            && !AppUpdater.notesCollapsible("") && !AppUpdater.notesCollapsible(null),
        "short / empty / null notes never show a collapse toggle");
    String huge = AppUpdater.notesFull(rep('z', 6000));
    check(huge.length() <= AppUpdater.NOTES_FULL_MAX_CHARS && huge.length() > 0,
        "notesFull caps the expanded text at NOTES_FULL_MAX_CHARS (4000)");
    eq("", AppUpdater.notesFull(null), "notesFull(null) is blank");
    check(AppUpdater.NOTES_SUMMARY_CHARS == 220 && AppUpdater.NOTES_FULL_MAX_CHARS == 4000,
        "notes limits are 220 collapsed / 4000 expanded");

    // ---- 5. releasePageUrl / isAllowedReleasePageUrl
    check(AppUpdater.isAllowedReleasePageUrl("https://github.com/WaraGe/PadGuard/releases/tag/v0.2.8")
            && AppUpdater.isAllowedReleasePageUrl("https://github.com/WaraGe/PadGuard/releases/latest")
            && !AppUpdater.isAllowedReleasePageUrl("https://github.com/WaraGe/PadGuard/releases"),
        "this repository's https release pages (tag / latest) are allowed");
    for (String bad : new String[] {
        "https://github.com/Other/Repo/releases/tag/v1",
        "https://api.github.com/repos/WaraGe/PadGuard/releases/latest",
        "https://github.com/WaraGe/PadGuard/releases/../x",
        "http://github.com/WaraGe/PadGuard/releases/tag/v1",
        "https://github.com/WaraGe/PadGuard/releases/tag/v1\u202E",
        "https://evil.example/WaraGe/PadGuard/releases/tag/v1",
        null, ""}) {
      check(!AppUpdater.isAllowedReleasePageUrl(bad), "release page policy refuses: " + bad);
    }
    eq("https://github.com/WaraGe/PadGuard/releases/tag/v0.2.8",
        AppUpdater.releasePageUrl("https://github.com/WaraGe/PadGuard/releases/tag/v0.2.8"),
        "releasePageUrl keeps a validated html_url");
    eq(AppUpdater.RELEASES_LATEST_WEB,
        AppUpdater.releasePageUrl("https://evil.example/x"),
        "releasePageUrl falls back to this repo's latest releases page for a bad html_url");
    eq(AppUpdater.RELEASES_LATEST_WEB, AppUpdater.releasePageUrl(null),
        "releasePageUrl falls back for null");

    // ---- 6. source contracts + wiring
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("public static final int MAX_REDIRECT_HOPS = 5;")
            && updater.contains("static byte[] downloadBytes(String url, java.util.function.Predicate<String> allowed)")
            && updater.contains("public static byte[] downloadBytes(String url)")
            && updater.contains("public static String shortFingerprint(String sha256)")
            && updater.contains("public static boolean isSha256Hex(String s)")
            && updater.contains("public static boolean notesCollapsible(String body)")
            && updater.contains("public static String notesFull(String body)")
            && updater.contains("public static String releasePageUrl(String checkedHtmlUrl)")
            && updater.contains("public static boolean isAllowedReleasePageUrl(String url)")
            && updater.contains("public static boolean releaseDownloadPath(String path)")
            && updater.contains("return releaseDownloadPath(path);")
            && updater.contains("for (int hop = 0; hop < MAX_REDIRECT_HOPS; hop++)"),
        "AppUpdater implements the v0.2.8 download, notes, fingerprint and release page policy");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("AppUpdater.notesCollapsible(updateNotesFull)")
            && main.contains("Lang.t(expanded ? \"update_notes_less\" : \"update_notes_more\")")
            && main.contains("P_UPDATE_NOTES_OPEN = \"update_notes_open\"")
            && main.contains("Lang.f(\"update_signer_fingerprint\", signerFp)")
            && main.contains("Lang.f(\"update_pending_signer_fingerprint\", pendingFp)")
            && main.contains("AppUpdater.releasePageUrl(lastUpdateHtmlUrl)")
            && main.contains("Lang.t(\"update_open_release_page\")")
            && main.contains("AppUpdater.shortFingerprint(")
            && main.contains("P_UPDATE_NOTES_FULL = \"update_notes_full_v1\"")
            && main.contains("P_UPDATE_HTML = \"update_html_url\""),
        "MainActivity wires the collapsible notes, signer fingerprints and release page button");
    check(main.contains("switch (rel.draft)") || main.contains("clearUpdateDetails();"),
        "update details are cleared when no newer release is known");
  }

  /**
   * v0.2.9 cross-patch audit (PadCTS v1.3.3 / PadFont v1.3.2 / SmoothOS v0.4.3): exact
   * githubusercontent download hosts + DOWNLOAD_URL_MAX, the real signed 302 Location still
   * passing, boundaryHapticDue backwards-clock overflow, non-finite drag coordinates, failed
   * update-check outcome recording and process-cached installed signer fingerprint.
   */
  private static void v029Audit() throws Exception {
    // ---- 1. exact asset-host allowlist + 2,048 cap
    eq(2048, AppUpdater.DOWNLOAD_URL_MAX, "DOWNLOAD_URL_MAX is 2048");
    check(AppUpdater.isAllowedDownloadUrl(
                "https://objects.githubusercontent.com/github-production-release-asset-2e65be/1/x")
            && AppUpdater.isAllowedDownloadUrl(
                "https://release-assets.githubusercontent.com/github-production-release-asset/1/x")
            && AppUpdater.isAllowedDownloadUrl(
                "https://RELEASE-ASSETS.githubusercontent.com/github-production-release-asset/1/x"),
        "objects / release-assets githubusercontent hosts are allowed (host case-insensitive)");
    for (String bad : new String[] {
        "https://raw.githubusercontent.com/WaraGe/PadGuard/main/README.md",
        "https://user-images.githubusercontent.com/1/x",
        "https://gist.githubusercontent.com/1/x",
        "https://camo.githubusercontent.com/1/x",
        "https://evil.objects.githubusercontent.com/1/x",
        "https://objects.githubusercontent.com.evil.example/1/x",
        "https://release-assets.githubusercontent.com.evil.example/1/x",
        "https://objects.githubusercontent.com/" + rep('a', 2048),
        "https://release-assets.githubusercontent.com/" + rep('a', 2048 - "https://release-assets.githubusercontent.com/".length()) + "b"}) {
      check(!AppUpdater.isAllowedDownloadUrl(bad), "exact-host download policy refuses: " + bad);
    }
    String hostBase = "https://release-assets.githubusercontent.com/";
    String exact2048 = hostBase + rep('a', AppUpdater.DOWNLOAD_URL_MAX - hostBase.length());
    eq(AppUpdater.DOWNLOAD_URL_MAX, exact2048.length(), "boundary URL is exactly 2,048 chars");
    check(AppUpdater.isAllowedDownloadUrl(exact2048), "a 2,048-char signed-host URL is allowed");
    check(!AppUpdater.isAllowedDownloadUrl(exact2048 + "b"), "a 2,049-char URL is refused");
    for (String bad : new String[] {
        "https://github.com/WaraGe/PadGuard/releases/download/v1/" + rep('a', 2048),
        "https://api.github.com/repos/WaraGe/PadGuard/releases/" + rep('a', 2048)}) {
      check(!AppUpdater.isAllowedDownloadUrl(bad), "the 2,048 cap also holds for github.com / api.github.com: " + bad.length());
    }
    // real signed GitHub 302 Location captured from the live v0.2.9 probe (953 chars)
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_029),
        "the live signed release-assets Location passes the exact-host policy");
    check(LIVE_LOCATION_029.length() > 900 && LIVE_LOCATION_029.length() <= AppUpdater.DOWNLOAD_URL_MAX,
        "the live signed Location is ~947 chars (inside the 2,048 cap)");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("public static final int DOWNLOAD_URL_MAX = 2048;")
            && !updater.contains("endsWith(\".githubusercontent.com\")")
            && updater.contains("return host.equals(\"objects.githubusercontent.com\")\n          || host.equals(\"release-assets.githubusercontent.com\");"),
        "AppUpdater declares DOWNLOAD_URL_MAX and the exact-host allowlist (no wildcard suffix)");
    eq(4, count(updater, "> DOWNLOAD_URL_MAX"), "all four URL validators use the 2,048 cap constant");
    // single-pass Lang.format stays single pass
    String lang = read("src/dev/warage/padguard/Lang.java");
    check(lang.contains("the substitution is a <b>single pass</b> over the pattern")
            && !lang.contains("String.format(\"%")
            && Lang.format("ko", "update_dialog_versions", "%2$s {2}", "0.2.9").contains("%2$s {2}"),
        "Lang.format substitutes in one pass and never re-scans an inserted argument");

    // ---- 2. TabBarMath: backwards-clock overflow + non-finite coordinates
    check(!TabBarMath.boundaryHapticDue(Long.MAX_VALUE, Long.MIN_VALUE)
            && !TabBarMath.boundaryHapticDue(1000L, Long.MIN_VALUE)
            && !TabBarMath.boundaryHapticDue(1000L, -1L)
            && TabBarMath.boundaryHapticDue(0L, Long.MIN_VALUE)
            && TabBarMath.boundaryHapticDue(-5L, 0L),
        "boundaryHapticDue checks now < last BEFORE subtracting (a far-backwards clock never overflows into a tick)");
    check(TabBarMath.boundaryHapticDue(1000L, 1045L) && !TabBarMath.boundaryHapticDue(1000L, 1044L)
            && !TabBarMath.boundaryHapticDue(1000L, 1000L),
        "the 45 ms throttle is unchanged");
    check(!TabBarMath.exceedsSlop(0f, Float.POSITIVE_INFINITY, 10f)
            && !TabBarMath.exceedsSlop(Float.NEGATIVE_INFINITY, 0f, 10f)
            && !TabBarMath.exceedsSlop(Float.NaN, 0f, 10f)
            && !TabBarMath.exceedsSlop(0f, Float.POSITIVE_INFINITY, Float.NaN)
            && TabBarMath.exceedsSlop(0f, 20f, 10f),
        "exceedsSlop refuses NaN and ±∞ coordinates / slop");
    float[] infRect = {Float.POSITIVE_INFINITY, 0f, 10f, 10f};
    TabBarMath.scaleRectInside(infRect, 1.07f, 0f, 0f, 100f, 100f);
    check(Float.isFinite(infRect[0]) && Float.isFinite(infRect[1]) && Float.isFinite(infRect[2])
            && Float.isFinite(infRect[3]) && infRect[0] == 0f && infRect[1] == 0f
            && infRect[2] == 100f && infRect[3] == 100f,
        "scaleRectInside resets an infinite edge to the full capsule box (no NaN rect)");
    float[] infScale = {10f, 10f, 30f, 30f};
    TabBarMath.scaleRectInside(infScale, Float.POSITIVE_INFINITY, 0f, 0f, 100f, 100f);
    check(infScale[0] == 10f && infScale[1] == 10f && infScale[2] == 30f && infScale[3] == 30f,
        "an infinite scale behaves as 1 (rect unchanged)");
    float[] nanRect = {Float.NaN, 0f, 10f, 10f};
    TabBarMath.scaleRectInside(nanRect, Float.NaN, 0f, 0f, 100f, 100f);
    check(nanRect[0] == 0f && nanRect[2] == 100f, "NaN rect and NaN scale are still guarded");
    check(TabBarMath.elasticScale(Float.NaN, 0) == 1f
            && TabBarMath.elasticScale(Float.POSITIVE_INFINITY, 0) == 1f
            && TabBarMath.elasticScale(Float.NEGATIVE_INFINITY, 0) == 1f
            && TabBarMath.elasticScale(0.5f, 0, Float.NaN) == 1f
            && TabBarMath.elasticScale(0.5f, 0, Float.POSITIVE_INFINITY) == 1f,
        "elasticScale refuses NaN / ±∞ position or boost");
    check(TabBarMath.indexAtX(Float.NaN, 300, 3, 10) == 0
            && TabBarMath.indexAtX(Float.POSITIVE_INFINITY, 300, 3, 10) == 0
            && TabBarMath.indexAtX(Float.NEGATIVE_INFINITY, 300, 3, 10) == 0,
        "indexAtX falls back to tab 0 for a non-finite x");
    String math = read("src/dev/warage/padguard/TabBarMath.java");
    check(math.contains("if (nowMs < lastTickMs) return false;")
            && math.contains("if (!Float.isFinite(downX) || !Float.isFinite(x) || !Float.isFinite(touchSlopPx)) return false;"),
        "TabBarMath source carries the backwards-clock precheck and finite-coordinate guards");

    // ---- 3. MainActivity: update outcome recorded on every finished check + fingerprint cache
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("private static final String P_UPDATE_LAST_OK = \"update_last_ok\";")
            && main.contains("private static final String P_UPDATE_LAST_ERROR = \"update_last_error\";")
            && main.contains(".putBoolean(P_UPDATE_LAST_OK, lastUpdateOk)")
            && main.contains(".putString(P_UPDATE_LAST_ERROR, lastUpdateError == null ? \"\" : lastUpdateError)")
            && main.contains("lastUpdateOk = prefBool(p, P_UPDATE_LAST_OK, true);")
            && main.contains("lastUpdateError = UpdateHistory.sanitizeError(prefStr(p, P_UPDATE_LAST_ERROR, \"\"));"),
        "the update check outcome (ok flag + reason) is persisted with the check time");
    String delivery = methodBody(main, "private CheckDelivery checkDelivery(final boolean manual, final boolean installAfter)");
    check(delivery.contains("lastUpdateCheckMs = System.currentTimeMillis();")
            && delivery.contains("lastUpdateOk = res.ok;")
            && delivery.contains("lastUpdateError = res.ok ? \"\" : UpdateHistory.sanitizeError(res.error);")
            && delivery.indexOf("lastUpdateOk = res.ok;") < delivery.indexOf("if (!res.ok && AppUpdater.silentCheckFailure(manual, installAfter))")
            && delivery.contains("if (!res.ok && AppUpdater.silentCheckFailure(manual, installAfter)) {\n          saveUpdateState();\n          return;\n        }"),
        "a silent failure or thrown exception still records the failed time, last_ok=false and reason");
    String startCheck = methodBody(main, "private void startCheck(final boolean manual, final boolean installAfter)");
    check(startCheck.contains("res = AppUpdater.Result.failure(message(t));")
            && startCheck.contains("UPDATE_CHECK.complete();"),
        "startCheck turns a runtime exception into Result.failure so the outcome is always delivered");
    String signer = methodBody(main, "private String installedSignerFull()");
    check(main.contains("private static volatile String installedFingerprintCache = \"\";")
            && signer.contains("String cached = installedFingerprintCache;")
            && signer.contains("if (!cached.isEmpty()) return cached;")
            && signer.contains("if (!fp.isEmpty()) installedFingerprintCache = fp;")
            && signer.contains("return fp;\n    } catch (PackageManager.NameNotFoundException | RuntimeException e) {\n      return \"\";")
            && methodBody(main, "private String installedSignerShort()")
                .contains("return shortFirstSigner(installedSignerFull());"),
        "a successful installed-signer fingerprint (full canonical set) is cached for the process lifetime; failures are not cached");
  }

  /**
   * v0.2.10 cross-patch (PadCTS v1.3.5 · SmoothOS v0.4.4 · PayCal v0.4.9): asset size sanity
   * (0 · negative · huge -> unknown 0), update card [주소 복사] · [공유] second row, stale update
   * toggle pref hygiene and the honest clipboard toast.
   */
  private static void v0210Audit() throws Exception {
    // ---- 1. isValidAssetSize / cleanAssetSize
    check(!AppUpdater.isValidAssetSize(0L) && !AppUpdater.isValidAssetSize(-1L)
            && !AppUpdater.isValidAssetSize(Long.MIN_VALUE)
            && !AppUpdater.isValidAssetSize(Long.MAX_VALUE),
        "isValidAssetSize refuses 0, negative and overflowing sizes");
    check(AppUpdater.isValidAssetSize(1L)
            && AppUpdater.isValidAssetSize(AppUpdater.MAX_APK_BYTES)
            && !AppUpdater.isValidAssetSize(AppUpdater.MAX_APK_BYTES + 1L),
        "isValidAssetSize accepts 1..MAX_APK_BYTES");
    eq(0L, AppUpdater.cleanAssetSize(0L), "cleanAssetSize(0) is unknown 0");
    eq(0L, AppUpdater.cleanAssetSize(-500L), "cleanAssetSize(negative) is 0");
    eq(0L, AppUpdater.cleanAssetSize(2_147_483_647L), "cleanAssetSize(2 GB) is 0 (over the 64 MB cap)");
    eq(671_716L, AppUpdater.cleanAssetSize(671_716L), "cleanAssetSize keeps a real APK size");
    // parseLatestRelease: a bogus size no longer discards a real asset; it becomes 0 (unknown)
    String head =
        "{\"tag_name\":\"v0.2.10\",\"assets\":[{\"name\":\"PadGuard-0.2.10.apk\",\"browser_download_url\":\"https://github.com/WaraGe/PadGuard/releases/download/v0.2.10/PadGuard-0.2.10.apk\",\"size\":";
    String tail = "}]}";
    for (String bad : new String[] {"0", "-1", "2147483647", "1e308", "999999999999999999999"}) {
      AppUpdater.Release rel = AppUpdater.parseLatestRelease(head + bad + tail);
      check("PadGuard-0.2.10.apk".equals(rel.apkName) && rel.apkSize == 0L,
          "a bogus asset size (" + bad + ") becomes unknown 0 and the asset stays: " + rel.apkSize);
    }
    AppUpdater.Release good = AppUpdater.parseLatestRelease(head + "671716" + tail);
    check(good.apkSize == 671_716L, "a plausible size is kept");
    eq("671.72 KB", AppUpdater.formatBytes(good.apkSize), "decimal KB display for the real APK size");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("public static boolean isValidAssetSize(long size) {")
            && updater.contains("public static long cleanAssetSize(long size) {")
            && updater.contains("this.size = cleanAssetSize(size);")
            && updater.contains("return size > 0L && size <= MAX_APK_BYTES;"),
        "Asset stores cleanAssetSize(size) and the bounds are 1..MAX_APK_BYTES");

    // ---- 2. update card: copy/share second row, stale pref hygiene, honest clipboard toast
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("syncUpdateTogglePrefs(")
            && card.contains("hasNewerRelease ? lastUpdateTag : \"\",\n        pendingName,\n        !pendingSha.isEmpty());"),
        "v0.3.0: the update card syncs version / pending-APK bound toggle prefs on every render");
    check(card.contains("LinearLayout releaseTools = pairRow(upCard);")
            && card.contains("Lang.t(\"update_copy_url_btn\")")
            && card.contains("Lang.t(\"update_share_btn\")")
            && card.contains("copyWithToast(releasePage, \"update_url_copied_toast\", \"copy_failed_toast\")")
            && card.contains("shareReleasePage(releasePage)")
            && card.indexOf("Lang.t(\"update_open_release_page\")")
                < card.indexOf("LinearLayout releaseTools = pairRow(upCard);"),
        "v0.2.10: [릴리스 페이지 열기] stands alone and [주소 복사] · [공유] sit in the next pair row (never 3-up)");
    String share = methodBody(main, "private void shareReleasePage(final String url)");
    check(share.contains("if (!GuideLinks.isWebUrl(url) || !AppUpdater.isAllowedReleasePageUrl(url)) return;")
            && share.contains("new Intent(Intent.ACTION_SEND)")
            && share.contains("send.resolveActivity(getPackageManager()) == null")
            && share.contains("copyWithToast(url, \"update_url_copied_toast\", \"copy_failed_toast\")"),
        "shareReleasePage validates the release page, shares via the chooser and falls back to an honest copy");
    check(AppUpdater.isAllowedReleasePageUrl(AppUpdater.releasePageUrl(null)),
        "the fixed fallback release page passes the copy/share guard");
    String prune = methodBody(main, "static void syncUpdateTogglePrefs(");
    check(prune.contains("if (prefs == null) return;")
            && prune.contains("if (prefs.contains(P_UPDATE_NOTES_OPEN) || prefs.contains(P_UPDATE_NOTES_VERSION)) {")
            && prune.contains(".remove(P_UPDATE_NOTES_OPEN).remove(P_UPDATE_NOTES_VERSION);")
            && prune.contains("AppUpdater.toggleStale(")
            && prune.contains("if (prefs.contains(P_UPDATE_SHA_OPEN) || prefs.contains(P_UPDATE_SHA_APK)) {")
            && prune.contains(".remove(P_UPDATE_SHA_OPEN).remove(P_UPDATE_SHA_APK);")
            && main.contains("P_UPDATE_SHA_OPEN = \"update_sha_open\";")
            && main.contains("P_UPDATE_NOTES_VERSION = \"update_notes_version\";")
            && main.contains("P_UPDATE_SHA_APK = \"update_sha_apk\";"),
        "v0.3.0: syncUpdateTogglePrefs removes stale / wrong-typed prefs and binds open state to the version and pending APK");
    String openUrl = methodBody(main, "private void openUrl(String url)");
    check(openUrl.contains("copyWithToast(url, \"guide_link_copied\", \"copy_failed_toast\");")
            && !openUrl.contains("copyToClipboard(url);\n      Toast.makeText(this, Lang.t(\"guide_link_copied\")"),
        "a failed browser open picks the copied / copy-failed toast from the real copy result");
    String copyWithToast = methodBody(main, "private void copyWithToast(String text, String successKey, String failedKey)");
    check(copyWithToast.contains("boolean copied = copyToClipboard(text);")
            && copyWithToast.indexOf("copyToClipboard(text);")
                < copyWithToast.indexOf("Lang.t(copied ? successKey : failedKey)"),
        "copyWithToast picks the success or failure toast from the return value");
    String copyTo = methodBody(main, "private boolean copyToClipboard(String text)");
    check(copyTo.contains("if (text == null || text.isEmpty()) return false;")
            && copyTo.indexOf("if (text == null || text.isEmpty()) return false;") < copyTo.indexOf("getSystemService(CLIPBOARD_SERVICE)"),
        "copyToClipboard refuses null / empty text before touching the clipboard");

    // ---- 3. the live 953-char signed 302 Location fixture (v0.2.9) and the live 949-char
    // v0.2.10 302 Location both pass the download policy
    check(LIVE_LOCATION_029.length() > 900 && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_029),
        "the 953-char signed release-assets 302 Location still passes isAllowedDownloadUrl");
    check(LIVE_LOCATION_0210.length() == 949 && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0210)
            && LIVE_LOCATION_0210.contains("PadGuard-0.2.10.apk"),
        "the live v0.2.10 signed 302 Location (949 chars) passes isAllowedDownloadUrl");
  }


  /**
   * v0.3.0 cross-patch (SmoothOS v0.4.5 · PadRemote v0.1.24 · PadCTS v1.3.6 · PayCal v0.5.1):
   * github.com release download path asset binding (v<ver>/PadGuard-<ver>.apk[.apk.sha256] only),
   * api.github.com releases-only paths, exact PadGuard-<version>.apk release asset binding,
   * release-page-only html_url, shortSha, toggleStale and the install-summary signer states.
   */
  private static void v030Audit() throws Exception {
    final String base = "https://github.com/WaraGe/PadGuard/releases/download/";
    // ---- 1. releaseDownloadPath: exactly /WaraGe/PadGuard/releases/download/v<ver>/<asset>
    check(AppUpdater.releaseDownloadPath("/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk")
            && AppUpdater.releaseDownloadPath(
                "/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk.sha256")
            && AppUpdater.releaseDownloadPath(
                "/WaraGe/PadGuard/releases/download/v1.2.3-beta.1/PadGuard-1.2.3-beta.1.apk"),
        "v0.3.0: releaseDownloadPath accepts v<version>/PadGuard-<version>.apk and its .apk.sha256");
    String[] badPaths = {
      "/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.2.10.apk",
      "/WaraGe/PadGuard/releases/download/v0.2.10/PadGuard-0.3.0.apk",
      "/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.sha256",
      "/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk.part",
      "/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk.sha256.sig",
      "/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk.sha256.asc",
      "/WaraGe/PadGuard/releases/download/v0.3.0/extra/PadGuard-0.3.0.apk",
      "/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk/",
      "/WaraGe/PadGuard/releases/download/v0.3.0/",
      "/WaraGe/PadGuard/releases/download/v0.3.0",
      "/WaraGe/PadGuard/releases/download//PadGuard-0.3.0.apk",
      "/WaraGe/PadGuard/releases/download/V0.3.0/PadGuard-0.3.0.apk",
      "/WaraGe/PadGuard/releases/download/0.3.0/PadGuard-0.3.0.apk",
      "/WaraGe/PadGuard/releases/download/v/PadGuard-0.3.0.apk",
      "/WaraGe/PadGuard/releases/download/v0.3.0/../PadGuard-0.3.0.apk",
      "/WaraGe/PadGuard/releases/download/v0.3.0/./PadGuard-0.3.0.apk",
      "/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk..",
      "/Other/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk",
      "/WaraGe/PadGuard-fork/releases/download/v0.3.0/PadGuard-0.3.0.apk",
      "/WaraGe/PadGuard/releases/tag/v0.3.0",
      "WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk",
      "",
      null
    };
    for (String bad : badPaths) {
      check(!AppUpdater.releaseDownloadPath(bad), "releaseDownloadPath refuses: " + bad);
      check(!AppUpdater.isAllowedDownloadUrl(base + (bad == null ? "" : bad.replace("/WaraGe/PadGuard/releases/download/", "").replace("/WaraGe/PadGuard/", "WaraGe/PadGuard/"))),
          "isAllowedDownloadUrl refuses the unbound path: " + bad);
    }
    check(AppUpdater.isAllowedDownloadUrl(base + "v0.3.0/PadGuard-0.3.0.apk")
            && AppUpdater.isAllowedDownloadUrl(base + "v0.3.0/PadGuard-0.3.0.apk.sha256"),
        "isAllowedDownloadUrl allows the bound v0.3.0 APK and checksum paths");
    check(AppUpdater.isAllowedDownloadUrl(base + "v0.2.10/PadGuard-0.2.10.apk"),
        "an older release's own bound asset path is still structurally valid");
    for (String bad : new String[] {
      base + "v0.3.0/PadGuard-0.2.10.apk",
      base + "v0.3.0/PadGuard-0.3.0.apk?x=1",
      base + "v0.3.0/PadGuard-0.3.0.apk#frag",
      "https://github.com/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk/../x",
      "https://github.com/WaraGe/PadGuard/releases/download/V0.3.0/PadGuard-0.3.0.apk",
      "https://github.com/WaraGe/PadGuard/releases/download/v0.3.0/other.apk",
      "https://github.com/WaraGe/PadGuard/releases/download/v0.3.0/PadGuard-0.3.0.apk.part"}) {
      check(!AppUpdater.isAllowedDownloadUrl(bad), "isAllowedDownloadUrl refuses: " + bad);
    }

    // ---- 2. api.github.com is limited to this repository's releases endpoints
    check(AppUpdater.isAllowedReleasesApiPath("/repos/WaraGe/PadGuard/releases")
            && AppUpdater.isAllowedReleasesApiPath("/repos/WaraGe/PadGuard/releases/latest")
            && AppUpdater.isAllowedReleasesApiPath("/repos/WaraGe/PadGuard/releases/tags/v0.3.0")
            && AppUpdater.isAllowedReleasesApiPath("/repos/WaraGe/PadGuard/releases/assets/123")
            && !AppUpdater.isAllowedReleasesApiPath("/repos/WaraGe/PadGuard")
            && !AppUpdater.isAllowedReleasesApiPath("/repos/WaraGe/PadGuard/issues/1")
            && !AppUpdater.isAllowedReleasesApiPath("/repos/WaraGe/PadGuard/releasesx")
            && !AppUpdater.isAllowedReleasesApiPath("/repos/WaraGe/PadGuard-fork/releases/latest")
            && !AppUpdater.isAllowedReleasesApiPath("/repos/Other/Repo/releases/latest")
            && !AppUpdater.isAllowedReleasesApiPath(null),
        "isAllowedReleasesApiPath: releases only, this repo only");
    String[] apiAllowed = {
      "https://api.github.com/repos/WaraGe/PadGuard/releases",
      "https://api.github.com/repos/WaraGe/PadGuard/releases/latest",
      "https://api.github.com/repos/WaraGe/PadGuard/releases/tags/v0.3.0",
      "https://api.github.com/repos/WaraGe/PadGuard/releases/assets/123"
    };
    for (String u : apiAllowed) {
      check(AppUpdater.isAllowedCheckUrl(u) && AppUpdater.isAllowedDownloadUrl(u),
          "api releases path is allowed for check and download: " + u);
    }
    String[] apiDenied = {
      "https://api.github.com/repos/WaraGe/PadGuard",
      "https://api.github.com/repos/WaraGe/PadGuard/issues/1",
      "https://api.github.com/repos/WaraGe/PadGuard/pulls",
      "https://api.github.com/repos/WaraGe/PadGuard/contents/README.md",
      "https://api.github.com/repos/WaraGe/PadGuard/git/refs/heads/main",
      "https://api.github.com/repos/WaraGe/PadGuard/releasesx",
      "https://api.github.com/repos/WaraGe/PadGuard-fork/releases/latest",
      "https://api.github.com/repos/Other/Repo/releases/latest"
    };
    for (String u : apiDenied) {
      check(!AppUpdater.isAllowedCheckUrl(u), "check URL refuses non-releases API path: " + u);
      check(!AppUpdater.isAllowedDownloadUrl(u), "download URL refuses non-releases API path: " + u);
    }

    // ---- 3. release asset binding: only PadGuard-<version>.apk (+ its .apk.sha256)
    String exact = "{\"tag_name\":\"v0.3.0\",\"assets\":["
        + "{\"name\":\"PadGuard-0.2.10.apk\",\"size\":675812,\"browser_download_url\":\"" + base
        + "v0.2.10/PadGuard-0.2.10.apk\"},"
        + "{\"name\":\"PadGuard-0.3.0.apk.sha256\",\"size\":85,\"browser_download_url\":\"" + base
        + "v0.3.0/PadGuard-0.3.0.apk.sha256\"},"
        + "{\"name\":\"PadGuard-0.3.0.apk\",\"size\":680000,\"browser_download_url\":\"" + base
        + "v0.3.0/PadGuard-0.3.0.apk\"}]}";
    AppUpdater.Release r = AppUpdater.parseLatestRelease(exact);
    eq("PadGuard-0.3.0.apk", r.apkName, "v0.3.0: picks this release's own PadGuard-0.3.0.apk");
    eq(base + "v0.3.0/PadGuard-0.3.0.apk", r.apkUrl, "v0.3.0: apkUrl bound to v0.3.0 asset");
    eq("PadGuard-0.3.0.apk.sha256", r.shaName, "v0.3.0: checksum asset matches the version");
    eq(680000L, r.apkSize, "v0.3.0: size comes from the bound asset");
    check(AppUpdater.isAllowedDownloadUrl(r.apkUrl) && AppUpdater.isAllowedDownloadUrl(r.shaUrl),
        "v0.3.0: the parsed asset URLs pass the bound download policy");
    String olderOnly = "{\"tag_name\":\"v0.3.0\",\"assets\":[{\"name\":\"PadGuard-0.2.10.apk\","
        + "\"size\":675812,\"browser_download_url\":\"" + base + "v0.2.10/PadGuard-0.2.10.apk\"},"
        + "{\"name\":\"PadGuard-0.2.10.apk.sha256\",\"size\":85,\"browser_download_url\":\"" + base
        + "v0.2.10/PadGuard-0.2.10.apk.sha256\"}]}";
    AppUpdater.Release none = AppUpdater.parseLatestRelease(olderOnly);
    check(none.apkName == null && none.apkUrl == null && none.shaName == null && none.shaUrl == null,
        "v0.3.0: a release carrying only an older version's APK/sha is not offered as an update");
    String shaOnly = "{\"tag_name\":\"v0.3.0\",\"assets\":[{\"name\":\"PadGuard-0.3.0.apk.sha256\","
        + "\"browser_download_url\":\"" + base + "v0.3.0/PadGuard-0.3.0.apk.sha256\"}]}";
    AppUpdater.Release noApk = AppUpdater.parseLatestRelease(shaOnly);
    check(noApk.apkName == null && noApk.shaName == null,
        "v0.3.0: a checksum asset alone is never attached without the matching APK");
    String digestOnly = "{\"tag_name\":\"v0.3.0\",\"assets\":[{\"name\":\"PadGuard-0.3.0.apk\","
        + "\"browser_download_url\":\"" + base + "v0.3.0/PadGuard-0.3.0.apk\",\"digest\":\"sha256:"
        + "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\"}]}";
    AppUpdater.Release dg = AppUpdater.parseLatestRelease(digestOnly);
    check("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa".equals(dg.digestSha256)
            && "PadGuard-0.3.0.apk".equals(dg.apkName) && dg.shaName == null,
        "v0.3.0: a matching APK with an API digest still parses (no .sha256 asset needed)");

    // ---- 4. html_url is a /releases/ page of this repo only
    String okPage = "https://github.com/WaraGe/PadGuard/releases/tag/v0.3.0";
    eq(okPage, AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.3.0\",\"html_url\":\"" + okPage + "\"}").htmlUrl,
        "v0.3.0: a release tag page html_url is kept");
    for (String bad : new String[] {
      "https://github.com/WaraGe/PadGuard/issues/1",
      "https://github.com/WaraGe/PadGuard/pulls/2",
      "https://github.com/WaraGe/PadGuard",
      "https://github.com/WaraGe/PadGuard/releases/../../Other/Repo",
      "https://github.com/Other/Repo/releases/tag/v0.3.0",
      "https://evil.example/WaraGe/PadGuard/releases/tag/v0.3.0"}) {
      eq("", AppUpdater.parseLatestRelease("{\"tag_name\":\"v0.3.0\",\"html_url\":\"" + bad + "\"}").htmlUrl,
          "v0.3.0: non-release html_url is cleared: " + bad);
    }

    // ---- 5. shortSha / toggleStale pure helpers
    String full = "e34466423e909aece22e31d70cc2c239366718075951e8b21992a7543ddfcad0";
    eq("e34466423e90\u2026", AppUpdater.shortSha(full), "shortSha shows the first 12 hex + ellipsis");
    eq("E34466423e90\u2026".toLowerCase(java.util.Locale.ROOT), AppUpdater.shortSha(full.toUpperCase(java.util.Locale.ROOT)),
        "shortSha lower-cases an upper-case digest");
    for (String bad : new String[] {null, "", "abc", full + "0", full.substring(0, 63),
        "z" + full.substring(1), "e34466423e9g"}) {
      eq("", AppUpdater.shortSha(bad), "shortSha refuses a non-64-hex digest: " + bad);
    }
    check(!AppUpdater.toggleStale("v0.3.0", "v0.3.0"), "toggleStale: same marker stays");
    check(AppUpdater.toggleStale("v0.2.10", "v0.3.0"), "toggleStale: different version resets");
    check(AppUpdater.toggleStale("", "v0.3.0"), "toggleStale: no recorded marker resets");
    check(AppUpdater.toggleStale(null, "v0.3.0"), "toggleStale: null recorded marker resets");
    check(AppUpdater.toggleStale("v0.3.0", ""), "toggleStale: empty current resets");
    check(AppUpdater.toggleStale("v0.3.0", null), "toggleStale: null current resets");
    check(AppUpdater.toggleStale("PadGuard-0.2.10.apk", "PadGuard-0.3.0.apk"),
        "toggleStale: a different pending APK resets");
    check(!AppUpdater.toggleStale("PadGuard-0.3.0.apk", "PadGuard-0.3.0.apk"),
        "toggleStale: the same pending APK stays");

    // ---- 6. install-summary signer states (InstallCheck.signerState / signerSummaryKey)
    String fpA = "612dfbf9940eda967db27381fa92ec0fecb3b7c78b55696bd0da731e0f32948c";
    String fpB = "f6f996bc940eda967db27381fa92ec0fecb3b7c78b55696bd0da731e0f9d19d2";
    eq(InstallCheck.SIGNER_STATE_MATCH, InstallCheck.signerState(fpA, fpA),
        "signerState: identical signer sets match");
    eq(InstallCheck.SIGNER_STATE_MATCH, InstallCheck.signerState("  " + fpA.toUpperCase(java.util.Locale.ROOT) + " ", fpA),
        "signerState: case and surrounding spaces are normalised");
    eq(InstallCheck.SIGNER_STATE_MISMATCH, InstallCheck.signerState(fpA, fpB),
        "signerState: different keys mismatch");
    eq(InstallCheck.SIGNER_STATE_MISMATCH, InstallCheck.signerState(fpA, fpA + "," + fpB),
        "signerState: an extra signer in the archive is a mismatch");
    eq(InstallCheck.SIGNER_STATE_UNKNOWN, InstallCheck.signerState("", fpA),
        "signerState: empty installed signer is unknown");
    eq(InstallCheck.SIGNER_STATE_UNKNOWN, InstallCheck.signerState(fpA, null),
        "signerState: null pending signer is unknown");
    eq(InstallCheck.SIGNER_STATE_UNKNOWN, InstallCheck.signerState(null, null),
        "signerState: both null is unknown");
    eq("update_signer_match", InstallCheck.signerSummaryKey(InstallCheck.SIGNER_STATE_MATCH),
        "signerSummaryKey match");
    eq("update_signer_mismatch", InstallCheck.signerSummaryKey(InstallCheck.SIGNER_STATE_MISMATCH),
        "signerSummaryKey mismatch");
    eq("update_signer_unknown", InstallCheck.signerSummaryKey(InstallCheck.SIGNER_STATE_UNKNOWN),
        "signerSummaryKey unknown");
    eq("update_signer_unknown", InstallCheck.signerSummaryKey(42), "signerSummaryKey unknown state");
    for (int i = 0; i < 3; i++) {
      String key = InstallCheck.signerSummaryKey(i);
      for (String code : Lang.CODES) {
        check(!Lang.t(code, key).equals(key),
            "signerSummaryKey returns a Lang key that resolves (" + code + " " + key + ")");
      }
    }

    // ---- 7. source contracts
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("public static boolean releaseDownloadPath(String path)")
            && updater.contains("static boolean isAllowedReleasesApiPath(String path)")
            && updater.contains("public static String shortSha(String sha256)")
            && updater.contains("public static boolean toggleStale(String recorded, String current)")
            && updater.contains("String apk = \"PadGuard-\" + ver + \".apk\";")
            && updater.contains("return releaseDownloadPath(path);")
            && updater.contains("return isAllowedReleasesApiPath(path);")
            && !updater.contains("startsWith(\"/\" + REPO + \"/releases/download/\");")
            && !updater.contains("startsWith(\"PadGuard-\") && a.name.endsWith(\".apk\")"),
        "AppUpdater implements the v0.3.0 asset binding, releases-only API, shortSha and toggleStale");
    // ---- 8. the live signed 302 Locations captured from v0.2.9 / v0.2.10 / v0.3.0 pass
    check(LIVE_LOCATION_030.length() == 947 && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_030)
            && LIVE_LOCATION_030.contains("PadGuard-0.3.0.apk"),
        "v0.3.0: the live signed 302 Location (947 chars) passes isAllowedDownloadUrl");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_029)
            && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0210),
        "v0.3.0: the real signed release-assets Locations from v0.2.9 / v0.2.10 still pass");
  }

  /** v0.3.0: the live signed GitHub 302 Location captured from the v0.3.0 probe (see release report). */
  /** v0.3.1: the live signed GitHub 302 Location captured from the v0.3.1 probe (947 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_031 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/16775bd3-c01f-49ea-8a0a-0ff424280295?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T11%3A24%3A12Z&rscd=attachment%3B+filename%3DPadGuard-0.3.1.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T10%3A24%3A10Z&ske=2026-12-29T11%3A24%3A12Z&sks=b&skv=2018-11-09&sig=MS0oDqmF1twmbqR72JoETgN1GNGJ0ms%2B90WrU9JYwRU%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODU0MDIwNSwibmJmIjoxNzk4NTM5OTA1LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.fu5riKXMxuE0fLGAzNaGt9752PfftLlepYPAyDW68j4&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.1.apk&response-content-type=application%2Fvnd.android.package-archive";

  /** v0.3.2: the live signed GitHub 302 Location captured from the v0.3.2 probe (945 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_032 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/f733c8c3-3117-458a-ba1d-5d82575b920f?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T11%3A56%3A25Z&rscd=attachment%3B+filename%3DPadGuard-0.3.2.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T10%3A55%3A41Z&ske=2026-12-29T11%3A56%3A25Z&sks=b&skv=2018-11-09&sig=qKpJHNBfxlpWfxGtsQAMU5PpNAevnJy3OFmLY4RBddw%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODU0MjQxNCwibmJmIjoxNzk4NTQyMTE0LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.NyRpjGJY8yIUAQGt65X62gj8Xdc1FaIdBjSf7JzHwWM&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.2.apk&response-content-type=application%2Fvnd.android.package-archive";
  /** v0.3.11: the live signed GitHub 302 Location captured from the v0.3.11 probe (949 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_0311 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/940101d0-d018-47d3-a774-d4cac3af8ccb?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-30T04%3A06%3A16Z&rscd=attachment%3B+filename%3DPadGuard-0.3.11.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-30T03%3A05%3A39Z&ske=2026-12-30T04%3A06%3A16Z&sks=b&skv=2018-11-09&sig=TFmA56HWW4QpYOCYNp3MiiU6nlGSwI68VdMgHncYa%2BY%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODYwMTQ4OCwibmJmIjoxNzk4NjAxMTg4LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.wEg5c_IaIbtmoMDBjG4Z766rNu-FteARcbVLhVVsmBA&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.11.apk&response-content-type=application%2Fvnd.android.package-archive";
  private static final int LIVE_LOCATION_0311_LEN = 949;
  /** v0.3.12: the live signed GitHub 302 Location captured from the v0.3.12 probe (release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_0312 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/5df92190-0747-4b28-8703-eecf3713ca48?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-30T05%3A15%3A39Z&rscd=attachment%3B+filename%3DPadGuard-0.3.12.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-30T04%3A14%3A49Z&ske=2026-12-30T05%3A15%3A39Z&sks=b&skv=2018-11-09&sig=EGn%2FZ2YNfU7JbhrOuXrLLLIbAVDW%2Fk%2BQTQDmn%2FMUODY%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODYwNTUwOSwibmJmIjoxNzk4NjA1MjA5LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.ig9lWWSkDNLWzdohHhrPwSavqI5xZyj4Qzns2UfrEzU&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.12.apk&response-content-type=application%2Fvnd.android.package-archive";
  private static final int LIVE_LOCATION_0312_LEN = 955;
  /** v0.3.13: the live signed GitHub 302 Location captured from the v0.3.13 probe (951 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_0313 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/c7e83640-3071-4ace-94ee-c8e127ce6275?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-30T06%3A27%3A41Z&rscd=attachment%3B+filename%3DPadGuard-0.3.13.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-30T05%3A27%3A35Z&ske=2026-12-30T06%3A27%3A41Z&sks=b&skv=2018-11-09&sig=XN0nzUQMsuSi%2BSfywtRmvFBJbKITZyvG%2BWU2P4odhsw%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODYwOTc3OCwibmJmIjoxNzk4NjA5NDc4LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.Bn09uOy-gYuoQ8eSpzlXIHQeZe5juwnjNeip6Tgd_ok&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.13.apk&response-content-type=application%2Fvnd.android.package-archive";
  private static final int LIVE_LOCATION_0313_LEN = 951;
  /** v0.3.14: the live signed GitHub 302 Location captured from the v0.3.14 probe (947 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_0314 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/e5d9be21-29ed-4603-9145-4584d8828e70?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-30T07%3A30%3A26Z&rscd=attachment%3B+filename%3DPadGuard-0.3.14.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-30T06%3A30%3A13Z&ske=2026-12-30T07%3A30%3A26Z&sks=b&skv=2018-11-09&sig=kyzXJhuOeMoREinQDq6tgCDhCJLqtqOCUlnSW6BudV0%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODYxMzY3NSwibmJmIjoxNzk4NjEzMzc1LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.JFbADBzgTFOzDUpTOETxUvisIdbmv1s8g7ugoy_4nJI&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.14.apk&response-content-type=application%2Fvnd.android.package-archive";
  private static final int LIVE_LOCATION_0314_LEN = 947;
  /** v0.3.15: the live signed GitHub 302 Location captured from the v0.3.15 probe (release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_0315 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/abed68b6-fa40-43e6-b400-471e2340018f?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-30T08%3A47%3A44Z&rscd=attachment%3B+filename%3DPadGuard-0.3.15.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-30T07%3A47%3A19Z&ske=2026-12-30T08%3A47%3A44Z&sks=b&skv=2018-11-09&sig=vOFbYsaejhuWBWatxPT31HL63aQlfrUnN12Q%2BI0Ha7s%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODYxODQ1OCwibmJmIjoxNzk4NjE4MTU4LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.wkqg6d_bf329kS195k2Y0Pwqa7s4476t3WgAELrFICU&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.15.apk&response-content-type=application%2Fvnd.android.package-archive";
  private static final int LIVE_LOCATION_0315_LEN = 949;
  /** v0.3.16: the live signed GitHub 302 Location captured from the v0.3.16 probe (release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_0316 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/6c2dc6bf-b071-4838-814f-b9027a7d62e2?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-30T09%3A57%3A39Z&rscd=attachment%3B+filename%3DPadGuard-0.3.16.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-30T08%3A57%3A17Z&ske=2026-12-30T09%3A57%3A39Z&sks=b&skv=2018-11-09&sig=aKjyJJFxIn9F36kR1mF8rsD48r43GuM45O0Jdi7H%2BEk%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODYyMjE3MywibmJmIjoxNzk4NjIxODczLCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.pq8hbna6DFCWHaHqHomP7mbNl1TZkiuOb6-IDu98IEI&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.16.apk&response-content-type=application%2Fvnd.android.package-archive";
  private static final int LIVE_LOCATION_0316_LEN = 949;

  /** v0.3.17: the live signed GitHub 302 Location captured from the v0.3.17 probe (949 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_0317 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/be799911-4f67-42b0-ad2a-fcae4d040ea3?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-30T11%3A06%3A51Z&rscd=attachment%3B+filename%3DPadGuard-0.3.17.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-30T10%3A06%3A21Z&ske=2026-12-30T11%3A06%3A51Z&sks=b&skv=2018-11-09&sig=rormSS%2BZmBRyXwoDVLWSNCYcZBQzyjY2bOPHTzO83uQ%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODYyNjc2NiwibmJmIjoxNzk4NjI2NDY2LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.6vXAGWfZOd0bhDmmWu2_F_DnTX9RBrMbzZt4lwYOKbs&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.17.apk&response-content-type=application%2Fvnd.android.package-archive";
  private static final int LIVE_LOCATION_0317_LEN = 949;

  /** v1.0.0: the live signed GitHub 302 Location captured from the v1.0.0 probe. */
  /** v1.0.0: the live signed GitHub 302 Location captured from the v1.0.0 probe (945 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_100 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/60f2796e-9584-4fd7-a411-878bb2054a35?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-31T03%3A43%3A57Z&rscd=attachment%3B+filename%3DPadGuard-1.0.0.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-31T02%3A43%3A33Z&ske=2026-12-31T03%3A43%3A57Z&sks=b&skv=2018-11-09&sig=CzYz5chQHDfA3C7FIj3ROQ4Wn094wmyy7wTSmsYWe4c%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODY4NjQ4NiwibmJmIjoxNzk4Njg2MTg2LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.u5OgcWfLTexWR3GTiFRAhQC7OXknEbYYfUNGOXlpvf4&response-content-disposition=attachment%3B%20filename%3DPadGuard-1.0.0.apk&response-content-type=application%2Fvnd.android.package-archive";
  private static final int LIVE_LOCATION_100_LEN = 945;

  /** v0.3.10: the live signed GitHub 302 Location captured from the v0.3.10 probe (949 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_0310 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/0281e6c1-5543-42d9-bd11-74c76081efad?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-30T03%3A05%3A41Z&rscd=attachment%3B+filename%3DPadGuard-0.3.10.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-30T02%3A05%3A03Z&ske=2026-12-30T03%3A05%3A41Z&sks=b&skv=2018-11-09&sig=ONSvgQLkdGIcSr973U8BTVIZPqW1RZ%2F5J8aFDQu1xP4%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODU5ODA0OCwibmJmIjoxNzk4NTk3NzQ4LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.-EaAv8Mqf5WrlGmLtVlD3_zG2xOTkNUlctHr0ZKFwQM&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.10.apk&response-content-type=application%2Fvnd.android.package-archive";

  /** v0.3.9: the live signed GitHub 302 Location captured from the v0.3.9 probe (947 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_039 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/d5e8d48b-ed0a-464c-935e-f2985dd8d50f?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T16%3A09%3A41Z&rscd=attachment%3B+filename%3DPadGuard-0.3.9.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T15%3A09%3A05Z&ske=2026-12-29T16%3A09%3A41Z&sks=b&skv=2018-11-09&sig=krYuT1g5crJA7IusmOxHasQCt86MjO%2Fg3qaeUHXirB8%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODU1NzUyMCwibmJmIjoxNzk4NTU3MjIwLCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.IfH9aorSZw-DTrnq47cApJZ3h9fHs2eR7RNyW_2grDc&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.9.apk&response-content-type=application%2Fvnd.android.package-archive";

  /** v0.3.8: the live signed GitHub 302 Location captured from the v0.3.8 probe (947 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_038 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/aaabd46a-a26f-4482-a526-6dbb4a7b89c4?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T15%3A27%3A15Z&rscd=attachment%3B+filename%3DPadGuard-0.3.8.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T14%3A26%3A38Z&ske=2026-12-29T15%3A27%3A15Z&sks=b&skv=2018-11-09&sig=WlfkIoDg7UjiXVpJbXeIen%2BoDOHeVvSrSD6ZrNoNmK8%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODU1NTI1MSwibmJmIjoxNzk4NTU0OTUxLCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.0DzRcnJvZHFLvArr8G5qvroaQtZ4sheeZgdrwmgH4G0&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.8.apk&response-content-type=application%2Fvnd.android.package-archive";
  /** v0.3.7: the live signed GitHub 302 Location captured from the v0.3.7 probe (949 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_037 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/8cf66851-cb2b-45a1-ae69-ca162f8a24e4?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T14%3A44%3A45Z&rscd=attachment%3B+filename%3DPadGuard-0.3.7.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T13%3A44%3A21Z&ske=2026-12-29T14%3A44%3A45Z&sks=b&skv=2018-11-09&sig=FDfol8WzyBqAVSELqpSivXH%2BCyfZeJsum8%2FIzaKRFSA%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODU1MzA4NywibmJmIjoxNzk4NTUyNzg3LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.AEAOTbUgmZ2bTHHJofkR7z4El6buOApfIvDIblkwxPs&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.7.apk&response-content-type=application%2Fvnd.android.package-archive";
  /** v0.3.6: the live signed GitHub 302 Location captured from the v0.3.6 probe (951 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_036 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/94315e3f-cd9c-4bc1-92bc-0a1382c25f82?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T14%3A21%3A20Z&rscd=attachment%3B+filename%3DPadGuard-0.3.6.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T13%3A20%3A24Z&ske=2026-12-29T14%3A21%3A20Z&sks=b&skv=2018-11-09&sig=1hEQ%2FXlb7zXsJ%2Fi3NWI5AMDCxCRnoKwvwpo5R%2B2nrpU%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODU1MTQ3NSwibmJmIjoxNzk4NTUxMTc1LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.1zPTx0AnaOaDj9qKOGd6micjso0no4JR4iS8CnfKXmE&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.6.apk&response-content-type=application%2Fvnd.android.package-archive";
  /** v0.3.5: the live signed GitHub 302 Location captured from the v0.3.5 probe (951 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_035 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/2688ab90-b07a-4e55-97dc-8f23fb10fa25?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T13%3A52%3A34Z&rscd=attachment%3B+filename%3DPadGuard-0.3.5.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T12%3A51%3A57Z&ske=2026-12-29T13%3A52%3A34Z&sks=b&skv=2018-11-09&sig=6A%2BbqUWoPnk%2B2qfrzHnEBsDULrUDPsjSq3oBd%2BUy7J4%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODU0OTA5MiwibmJmIjoxNzk4NTQ4NzkyLCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.meXGoy4g12XQClk6XBC6c_UKuOJnIBy71qzHspXRKQk&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.5.apk&response-content-type=application%2Fvnd.android.package-archive";
  /** v0.3.4: the live signed GitHub 302 Location captured from the v0.3.4 probe (953 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_034 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/3e55db9a-d095-4f68-b999-63c20a65d3fb?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T13%3A07%3A03Z&rscd=attachment%3B+filename%3DPadGuard-0.3.4.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T12%3A06%3A37Z&ske=2026-12-29T13%3A07%3A03Z&sks=b&skv=2018-11-09&sig=1Bz%2BISvP9KJMi7g%2F4WnSMrN9G%2F%2BsHVwBU9DmtNHJbGg%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODU0Njg3NCwibmJmIjoxNzk4NTQ2NTc0LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.8t_M2uh3YRQXJlBlUuBziaqFwkxkwW7Cwxuw_V4DCWw&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.4.apk&response-content-type=application%2Fvnd.android.package-archive";

  /** v0.3.3: the live signed GitHub 302 Location captured from the v0.3.3 probe (945 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_033 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/beeda4e6-ec69-48aa-9e58-cb62195b13e8?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T12%3A29%3A25Z&rscd=attachment%3B+filename%3DPadGuard-0.3.3.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T11%3A28%3A37Z&ske=2026-12-29T12%3A29%3A25Z&sks=b&skv=2018-11-09&sig=aKVPiIeBQXphXgWOhxsiifjvDEar6IWATAFsT0wVTMA%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODU0NDk0MSwibmJmIjoxNzk4NTQ0NjQxLCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.dDxCI7_DNsHIrvWySrsQMqWzWb4soNN_DEYWs6sk_0s&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.3.apk&response-content-type=application%2Fvnd.android.package-archive";

  /** Real signed GitHub 302 Location captured from the live v0.3.0 probe (947 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_030 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/3ddafada-f517-436d-8797-2ae58a6706ce?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T10%3A34%3A01Z&rscd=attachment%3B+filename%3DPadGuard-0.3.0.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T09%3A33%3A55Z&ske=2026-12-29T10%3A34%3A01Z&sks=b&skv=2018-11-09&sig=%2Flhg1Pap4US2BnHD29SfVgJnRzIajg0xIiAzKsxjRCE%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODUzNzk5NywibmJmIjoxNzk4NTM3Njk3LCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.ZQZZrpSv00DSCpGQNwXw-QGxmhQTwBG0E59rtPeYBbw&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.3.0.apk&response-content-type=application%2Fvnd.android.package-archive";

  /** Real signed GitHub 302 Location captured from the live v0.2.10 probe (949 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_0210 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/003177cc-a077-4777-baae-42b2c3310d8d?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T10%3A04%3A01Z&rscd=attachment%3B+filename%3DPadGuard-0.2.10.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T09%3A03%3A45Z&ske=2026-12-29T10%3A04%3A01Z&sks=b&skv=2018-11-09&sig=FteEs8Sbk6SHLoh%2BHNrg6mGhBsVxEnaoIyKvJTUvmHk%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODUzNTQxMSwibmJmIjoxNzk4NTM1MTExLCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.f7VoacfSP49XtL3IqXfmHHbwp3WkO6Mok-9Avo77U70&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.2.10.apk&response-content-type=application%2Fvnd.android.package-archive";

  /** Real signed GitHub 302 Location captured from the live v0.2.9 probe (see release report). */
  /** Real signed GitHub 302 Location captured from the live v0.2.9 probe (953 chars, release-assets.githubusercontent.com). */
  private static final String LIVE_LOCATION_029 =
      "https://release-assets.githubusercontent.com/github-production-release-asset/1511534806/f1f7288f-8253-4e2a-a928-3f450cc2bd92?sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-29T09%3A08%3A59Z&rscd=attachment%3B+filename%3DPadGuard-0.2.9.apk&rsct=application%2Fvnd.android.package-archive&skoid=96c2d410-5711-43a1-aedd-ab1947aa7ab0&sktid=398a6654-997b-47e9-b12b-9515b896b4de&skt=2026-12-29T08%3A08%3A50Z&ske=2026-12-29T09%3A08%3A59Z&sks=b&skv=2018-11-09&sig=RJARvM99rhi%2FQEaZ%2FmYngdu8%2BltRDyiZ%2F8I35bDmnSA%3D&jwt=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJnaXRodWIuY29tIiwiYXVkIjoicmVsZWFzZS1hc3NldHMuZ2l0aHVidXNlcmNvbnRlbnQuY29tIiwia2V5Ijoia2V5MSIsImV4cCI6MTc5ODUzMzI5MywibmJmIjoxNzk4NTMyOTkzLCJwYXRoIjoicmVsZWFzZWFzc2V0cHJvZHVjdGlvbi5ibG9iLmNvcmUud2luZG93cy5uZXQifQ.EE1OiohZCFsWx5OLeaZ0DUrOnWPNl5_qfHvZS65CyFA&response-content-disposition=attachment%3B%20filename%3DPadGuard-0.2.9.apk&response-content-type=application%2Fvnd.android.package-archive";

  /**
   * v0.3.1 (PadCTS v1.3.7 · PayCal v0.5.2 · SmoothOS v0.4.6 cross-patch): the 3-line update
   * check history (UpdateHistory) — newest first, 2100 time bound (1e300 refused), error text
   * cleaning (ANSI / control / FORMAT / 120 chars, surrogate safe), reason classification in six
   * languages, the diagnostics report and the worker-side recording / silent-check adoption fix.
   */
  private static void v031UpdateHistory() throws Exception {
    Lang.setActive("ko");
    eq(10, UpdateHistory.MAX_RECORDS, "MAX_RECORDS is 5 (v0.3.3 expanded from 3)");
    eq(120, UpdateHistory.MAX_ERROR_CHARS, "MAX_ERROR_CHARS is 120");
    eq(16384, UpdateHistory.MAX_RAW_CHARS, "MAX_RAW_CHARS is 8,192 (v0.3.5 raised from 4,096 for 400-char detail)");
    eq(BackupStamp.MAX_AT_MS, UpdateHistory.MAX_AT_MS,
        "MAX_AT_MS shares the BackupStamp 2100-01-01 bound (same as every stored timestamp)");

    // ---- 1. append: newest first, at most 3 kept, sane time only
    final long t0 = 1_798_530_000_000L;
    String h = UpdateHistory.append("", true, t0, "");
    eq(1, UpdateHistory.parse(h).size(), "first append stores one record");
    UpdateHistory.Record r0 = UpdateHistory.parse(h).get(0);
    check(r0.ok && r0.atMs == t0 && r0.error.isEmpty() && !r0.hasError(),
        "a successful check keeps ok=true and no reason");
    h = UpdateHistory.append(h, false, t0 + 1000, "HTTP 403");
    h = UpdateHistory.append(h, false, t0 + 2000, "timed out");
    h = UpdateHistory.append(h, true, t0 + 3000, "");
    h = UpdateHistory.append(h, true, t0 + 4000, "");
    h = UpdateHistory.append(h, false, t0 + 5000, "HTTP 503");
    List<UpdateHistory.Record> list = UpdateHistory.parse(h);
    eq(6, list.size(), "all six records are kept inside the ten-record window");
    check(list.get(0).atMs == t0 + 5000 && !list.get(0).ok && "HTTP 503".equals(list.get(0).error),
        "newest record is first");
    check(list.get(1).atMs == t0 + 4000 && list.get(1).ok, "second newest is the success at +4000");
    check(list.get(2).atMs == t0 + 3000 && list.get(2).ok, "third newest is the success at +3000");
    check(list.get(3).atMs == t0 + 2000 && !list.get(3).ok && "timed out".equals(list.get(3).error),
        "fourth newest is the timed-out failure");
    check(list.get(4).atMs == t0 + 1000 && "HTTP 403".equals(list.get(4).error),
        "oldest kept is the HTTP 403 failure");
    eq("", UpdateHistory.append("", true, 0L, ""), "atMs 0 is not stored");
    eq("", UpdateHistory.append("", true, -5L, ""), "negative atMs is not stored");
    eq("", UpdateHistory.append("", true, UpdateHistory.MAX_AT_MS + 1L, ""),
        "atMs past 2100 is not stored");
    eq("", UpdateHistory.append("", true, Long.MAX_VALUE, ""), "atMs Long.MAX_VALUE is not stored");
    String keep = UpdateHistory.append(h, true, 0L, "");
    eq(6, UpdateHistory.parse(keep).size(),
        "an invalid new time keeps the previous history instead of dropping it");
    eq(1, UpdateHistory.parse(UpdateHistory.append("", true, UpdateHistory.MAX_AT_MS, "")).size(),
        "exactly MAX_AT_MS is accepted");
    String fromGarbage = UpdateHistory.append("not json", true, t0, "");
    check(UpdateHistory.parse(fromGarbage).size() == 1,
        "a damaged previous value starts a fresh one-record history");
    check(UpdateHistory.append("garbage", true, 0L, "").isEmpty(),
        "garbage with an invalid time yields an empty history (never garbage out)");

    // ---- 2. parse refuses wrong shapes / times / 1e300 / trailing data / overlong / deep
    for (String bad : new String[] {
        null, "", "   ", "not json", "{}", "123", "\"str\"", "[]",
        "[{\"ok\":\"true\",\"at\":1}]", "[{\"ok\":1,\"at\":1}]", "[{\"ok\":true,\"at\":\"1\"}]",
        "[{\"ok\":true,\"at\":1.5}]", "[{\"ok\":true,\"at\":-1}]",
        "[{\"ok\":true,\"at\":0}]", "[{\"ok\":true,\"at\":1e300}]",
        "[{\"ok\":true,\"at\":1e999}]",
        "[{\"ok\":true,\"at\":" + (UpdateHistory.MAX_AT_MS + 1L) + "}]",
        "[{\"ok\":true,\"at\":1}] trailing",
        "[{\"ok\":true,\"at\":1}",
        "[{\"ok\":true,\"at\":1,\"error\":\"a\"]",
        "[{\"ok\":true,\"at\":1}] [{\"ok\":true,\"at\":2}]",
        "[[{\"ok\":true,\"at\":1}]]",
        "[{\"ok\":true,\"at\":01}]"}) {
      check(UpdateHistory.parse(bad).isEmpty(), "parse refuses damaged history: " + bad);
    }
    String deep = "[{\"ok\":true,\"at\":1,\"x\":" + rep('[', 20) + rep(']', 20) + "}]";
    check(UpdateHistory.parse(deep).isEmpty(), "parse refuses nesting deeper than the cap");
    String overlong = "[{\"ok\":true,\"at\":" + t0 + ",\"error\":\"" + rep('a', UpdateHistory.MAX_RAW_CHARS) + "\"}]";
    check(overlong.length() > UpdateHistory.MAX_RAW_CHARS && UpdateHistory.parse(overlong).isEmpty(),
        "parse refuses a stored value longer than MAX_RAW_CHARS (8,192)");
    // an invalid entry is skipped while the valid ones survive; wrong-typed error becomes ""
    List<UpdateHistory.Record> mixed = UpdateHistory.parse(
        "[{\"ok\":\"x\",\"at\":5},{\"ok\":true,\"at\":7,\"error\":\"ignored\"},"
        + "{\"ok\":false,\"at\":8,\"error\":123},{\"ok\":false,\"at\":9,\"error\":\"timeout\"}]");
    eq(3, mixed.size(), "bad entries are skipped and the valid ones remain");
    check(mixed.get(0).ok && mixed.get(0).atMs == 7 && mixed.get(0).error.isEmpty(),
        "ok=true ignores a stored error string");
    check(!mixed.get(1).ok && mixed.get(1).atMs == 8 && mixed.get(1).error.isEmpty(),
        "a non-string error is dropped, the entry stays as failed without a reason");
    check(!mixed.get(2).ok && "timeout".equals(mixed.get(2).error), "the third valid entry is kept");
    String five = "[";
    for (int i = 1; i <= 5; i++) {
      if (i > 1) five += ",";
      five += "{\"ok\":true,\"at\":" + (t0 + i) + "}";
    }
    five += "]";
    eq(5, UpdateHistory.parse(five).size(), "parse keeps up to five records");

    // ---- 3. sanitizeError: ANSI / control / FORMAT removed, 120-char surrogate-safe cap
    eq("", UpdateHistory.sanitizeError(null), "sanitizeError(null) is empty");
    eq("", UpdateHistory.sanitizeError("   \n\t "), "blank text cleans to empty");
    eq("boom", UpdateHistory.sanitizeError("\u001B[31mboom\u001B[0m"), "ANSI colour escapes are removed");
    check(!UpdateHistory.sanitizeError("a\u0000b\u0007c").matches("(?s).*[\\u0000-\\u001F\\u007F].*"),
        "C0 control characters are removed");
    eq("evil", UpdateHistory.sanitizeError("\u202Eevil\u200B"), "bidi FORMAT + zero-width are removed");
    check(UpdateHistory.sanitizeError("boom\nnext\tline").contains("boom next line"),
        "newlines / tabs fold to single spaces (one-line reason)");
    String c120 = UpdateHistory.sanitizeError(rep('a', 200));
    check(c120.length() == 120 && c120.endsWith("\u2026") && rep('a', 119).equals(c120.substring(0, 119)),
        "a long reason is clipped to 120 chars with an ellipsis");
    String withEmoji = rep('a', 119) + "\uD83D\uDE00" + rep('b', 20);
    String cutEmoji = UpdateHistory.sanitizeError(withEmoji);
    boolean lone = false;
    for (int i = 0; i < cutEmoji.length(); i++) {
      char c = cutEmoji.charAt(i);
      if (Character.isHighSurrogate(c)) {
        if (i + 1 >= cutEmoji.length() || !Character.isLowSurrogate(cutEmoji.charAt(i + 1))) lone = true;
        else i++;
      } else if (Character.isLowSurrogate(c)) {
        lone = true;
      }
    }
    check(!lone && cutEmoji.length() <= 120 && cutEmoji.endsWith("\u2026"),
        "the 120-char clip never splits a surrogate pair");
    String huge = UpdateHistory.sanitizeError(rep('z', 500_000));
    check(huge.length() == 120 && huge.endsWith("\u2026"),
        "a 500,000-char exception text is capped and clipped safely");

    // ---- 4. reason classification (six languages) + line format
    eq("update_reason_offline", UpdateHistory.failureReasonKey(
            "java.net.UnknownHostException: Unable to resolve host \"api.github.com\""),
        "offline: unable to resolve host");
    eq("update_reason_offline", UpdateHistory.failureReasonKey("network is unreachable"),
        "offline: network unreachable");
    eq("update_reason_timeout", UpdateHistory.failureReasonKey("Read timed out"),
        "timeout: read timed out");
    eq("update_reason_http_403", UpdateHistory.failureReasonKey("HTTP 403"),
        "HTTP 403 is classified separately (rate limit / denied)");
    eq("update_reason_http", UpdateHistory.failureReasonKey("HTTP 503"),
        "another HTTP status uses the generic HTTP reason");
    eq("HTTP 503", UpdateHistory.reasonLabel("HTTP 503"), "reasonLabel formats the HTTP code");
    eq("HTTP 403 (한도 초과·접근 거부)", UpdateHistory.reasonLabel("HTTP 403"),
        "ko HTTP 403 reason text");
    eq("update_reason_http", UpdateHistory.failureReasonKey("HTTP 429"), "HTTP 429 is a generic HTTP code");
    eq("", UpdateHistory.failureReasonKey("HTTP 200"), "a non-error HTTP code is not a failure reason");
    eq("", UpdateHistory.failureReasonKey("HTTP 4030"), "a 4-digit number after HTTP is not a status code");
    eq("update_reason_tls", UpdateHistory.failureReasonKey("SSL handshake failed"), "TLS failure");
    eq("update_reason_bad_response", UpdateHistory.failureReasonKey("invalid release json"),
        "bad response: invalid release json");
    eq("update_reason_bad_response", UpdateHistory.failureReasonKey("release is a draft"),
        "bad response: draft release");
    eq("update_reason_bad_response", UpdateHistory.failureReasonKey("trailing data in JSON at 3"),
        "bad response: malformed JSON");
    eq("update_reason_blocked", UpdateHistory.failureReasonKey("blocked redirect"),
        "blocked redirect");
    eq("update_reason_blocked", UpdateHistory.failureReasonKey("disallowed download url"),
        "blocked: disallowed download url");
    eq("update_reason_blocked", UpdateHistory.failureReasonKey("too many redirects"),
        "blocked: too many redirects");
    eq("", UpdateHistory.failureReasonKey("weird custom failure"), "unknown text has no classification");
    eq("weird custom failure", UpdateHistory.reasonLabel("weird custom failure"),
        "unknown reason falls back to the cleaned text");
    eq("", UpdateHistory.reasonLabel(null), "null reason is empty");
    eq("boom", UpdateHistory.failureReasonKey("\u001B[31mboom\u001B[0m").isEmpty()
            ? UpdateHistory.reasonLabel("\u001B[31mboom\u001B[0m") : "",
        "a cleaned unknown reason never carries ANSI escapes");

    UpdateHistory.Record okRec = new UpdateHistory.Record(true, t0, "");
    UpdateHistory.Record fail403 = new UpdateHistory.Record(false, t0, "HTTP 403");
    eq("성공 · 12-29 17:40", UpdateHistory.line(okRec, "12-29 17:40"), "ko ok line");
    eq("실패 · 12-29 17:40 — HTTP 403 (한도 초과·접근 거부)",
        UpdateHistory.line(fail403, "12-29 17:40"), "ko HTTP 403 failure line");
    eq("성공", UpdateHistory.line(okRec, ""), "empty time omits the separator");
    eq("실패 — HTTP 503", UpdateHistory.line(new UpdateHistory.Record(false, t0, "HTTP 503"), ""),
        "HTTP 503 failure line without a time");
    eq("", UpdateHistory.line(null, "12-29 17:40"), "null record gives an empty line");
    eq("성공 · 12-29 17:40",
        UpdateHistory.line(new UpdateHistory.Record(true, t0, "HTTP 500"), "12-29 17:40"),
        "a successful record never shows a stored error string");
    check(!UpdateHistory.line(new UpdateHistory.Record(false, t0, "\u001B[31mboom\nnext"), "x")
            .contains("\u001B"),
        "an unknown raw reason is cleaned before it reaches the card line");
    Lang.setActive("en");
    eq("Success · 12-29 17:40", UpdateHistory.line(okRec, "12-29 17:40"), "en ok line");
    eq("Failed · 12-29 17:40 — HTTP 403 (rate limit / denied)",
        UpdateHistory.line(fail403, "12-29 17:40"), "en HTTP 403 failure line");
    Lang.setActive("ko");
    for (String code : Lang.CODES) {
      for (String k : new String[] {
          "update_history_title", "update_hist_ok", "update_hist_fail",
          "update_history_clear_btn", "update_history_clear_a11y", "update_history_clear_title",
          "update_history_clear_body", "update_history_clear_positive", "update_history_cleared_toast",
          "update_reason_offline", "update_reason_timeout", "update_reason_http_403",
          "update_reason_http", "update_reason_tls", "update_reason_bad_response", "update_reason_blocked",
          "update_diag_copy_btn", "update_diag_share_btn", "update_diag_copied_toast",
          "update_diag_title", "update_diag_current", "update_diag_latest", "update_diag_pending",
          "update_diag_none"}) {
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k) && !Lang.t(code, k).trim().isEmpty(),
            code + " translates " + k);
      }
    }

    // ---- 5. diagnostics report: cleaned, blank lines dropped, capped at 4,000 chars
    String report = UpdateHistory.diagnostics(
        "PadGuard 업데이트 진단",
        java.util.Arrays.asList(
            "현재 버전: 0.3.1", "", null, "• 성공 · 12-29 17:40", "\u001B[31m색\u001B[0m"));
    eq("PadGuard 업데이트 진단\n현재 버전: 0.3.1\n• 성공 · 12-29 17:40\n색", report,
        "diagnostics joins cleaned non-blank lines");
    check(UpdateHistory.diagnostics(null, null).isEmpty(), "diagnostics(null, null) is empty");
    String longDiagLine = UpdateHistory.diagnostics("h", java.util.Arrays.asList(rep('a', 500)));
    check(longDiagLine.length() <= 1 + 1 + UpdateHistory.MAX_DIAG_LINE_CHARS
            && longDiagLine.contains("\u2026"),
        "a single diagnostics line is clipped to 300 chars");
    List<String> many = new ArrayList<>();
    for (int i = 0; i < 40; i++) many.add(rep('q', 300));
    String capped = UpdateHistory.diagnostics("head", many);
    check(capped.length() <= UpdateHistory.MAX_DIAGNOSTICS_CHARS && capped.endsWith("\u2026"),
        "the whole diagnostics report is capped at 4,000 chars (surrogate safe)");

    // ---- 6. source contracts: worker-side recording, delivery pickup, adoption fix, sanitizing
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("private static final String P_UPDATE_HISTORY = \"update_check_history\";")
            && main.contains("private String updateCheckHistoryRaw = \"\";"),
        "MainActivity defines P_UPDATE_HISTORY and the in-memory history field");
    String startCheck = methodBody(main, "private void startCheck(final boolean manual, final boolean installAfter)");
    check(startCheck.contains("recordUpdateCheckOutcome(app, res, elapsedMs);")
            && startCheck.indexOf("recordUpdateCheckOutcome(app, res, elapsedMs);")
                < startCheck.indexOf("UPDATE_CHECK.complete();")
            && startCheck.contains("final Context app = getApplicationContext();"),
        "v0.3.1: the check outcome + history are recorded on the worker before completion");
    String record = methodBody(main, "private static void recordUpdateCheckOutcome(Context app, AppUpdater.Result res, long elapsedMs)");
    check(record.contains("long checkedAt = System.currentTimeMillis();")
            && record.contains("String err = ok ? \"\" : UpdateHistory.sanitizeError(res.error);")
            && record.contains(".putLong(P_UPDATE_LAST_MS, checkedAt)")
            && record.contains(".putBoolean(P_UPDATE_LAST_OK, ok)")
            && record.contains(".putString(P_UPDATE_LAST_ERROR, err)")
            && record.contains("UpdateHistory.append(SafePrefs.text(sp, P_UPDATE_HISTORY, \"\"), ok, checkedAt, err, elapsedMs)"),
        "recordUpdateCheckOutcome cleans the reason and appends the newest three results safely");
    String delivery = methodBody(main, "private CheckDelivery checkDelivery(final boolean manual, final boolean installAfter)");
    check(delivery.contains("updateCheckHistoryRaw = SafePrefs.text(p, P_UPDATE_HISTORY, \"\");")
            && delivery.indexOf("updateCheckHistoryRaw = SafePrefs.text(p, P_UPDATE_HISTORY, \"\");")
                < delivery.indexOf("if (!res.ok && AppUpdater.silentCheckFailure(manual, installAfter))")
            && delivery.contains("lastUpdateError = res.ok ? \"\" : UpdateHistory.sanitizeError(res.error);")
            && delivery.contains("Lang.f(\"update_failed\", lastUpdateError)")
            && !delivery.contains("Lang.f(\"update_failed\", res.error)"),
        "the delivery picks up the worker's history before saving and shows only the cleaned reason");
    String adopt = methodBody(main, "private void adoptUpdateCheck()");
    check(!adopt.contains("if (!checkManual && !checkInstallAfter) return;")
            && adopt.contains("if (AppUpdater.checkShowsBusy(checkManual, checkInstallAfter)) {")
            && adopt.contains("UPDATE_CHECK.adopt(checkDelivery(checkManual, checkInstallAfter));"),
        "v0.3.1 audit: a silent check finishing during recreation is adopted (outcome no longer lost)");
    String load = methodBody(main, "private void loadUpdateState()");
    check(load.contains("lastUpdateCheckMs = Math.min(BackupStamp.MAX_AT_MS, Math.max(0L, prefLong(p, P_UPDATE_LAST_MS, 0L)));")
            && load.contains("lastUpdateError = UpdateHistory.sanitizeError(prefStr(p, P_UPDATE_LAST_ERROR, \"\"));")
            && load.contains("updateCheckHistoryRaw = prefStr(p, P_UPDATE_HISTORY, \"\");"),
        "loadUpdateState clamps a corrupted last-check time, cleans the stored reason and loads the history");
    String save = methodBody(main, "private void saveUpdateState()");
    check(save.contains(".putString(\n            P_UPDATE_HISTORY, updateCheckHistoryRaw == null ? \"\" : updateCheckHistoryRaw)"),
        "saveUpdateState persists the history with the rest of the update state");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("final List<UpdateHistory.Record> checkHistory = UpdateHistory.parse(updateCheckHistoryRaw);")
            && card.contains("Lang.f(\"update_history_title\", checkHistory.size())")
            && card.contains("UpdateHistory.line(rec, formatShortDate(rec.atMs))")
            && card.contains("Lang.t(\"update_history_clear_btn\")")
            && card.contains("this::showClearUpdateHistoryDialog")
            && card.contains("Lang.t(\"update_diag_copy_btn\")")
            && card.contains("this::copyUpdateDiagnostics")
            && card.contains("Lang.t(\"update_diag_share_btn\")")
            && card.contains("this::shareUpdateDiagnostics"),
        "the update card shows the 3 history lines, [기록 비우기], [진단 복사] and [진단 공유]");
    String clearDlg = methodBody(main, "private void showClearUpdateHistoryDialog()");
    check(clearDlg.contains("final int count = checkHistory.size();")
            && clearDlg.contains("if (count <= 0) return;")
            && clearDlg.contains("Lang.f(\"update_history_clear_body\", count)")
            && clearDlg.contains("Lang.t(\"update_history_clear_positive\")")
            && clearDlg.contains("Lang.t(\"btn_cancel\")")
            && clearDlg.contains("clearUpdateHistory();"),
        "[기록 비우기] confirms with the record count and clears only on the positive button");
    String clear = methodBody(main, "private void clearUpdateHistory()");
    check(clear.contains("updateCheckHistoryRaw = \"\";")
            && clear.contains(".remove(P_UPDATE_HISTORY)")
            && !clear.contains("lastUpdateCheckMs") && !clear.contains("lastUpdateTag")
            && !clear.contains("pendingInstall") && clear.contains("update_history_cleared_toast"),
        "clearing the history leaves the last check result and pending update untouched");
    String diag = methodBody(main, "private String buildUpdateDiagnostics()");
    check(diag.contains("Lang.f(\"update_diag_current\", versionLabel())")
            && diag.contains("UpdateHistory.reasonLabel(lastUpdateError)")
            && diag.contains("Lang.f(\"update_diag_latest\", lastUpdateTag)")
            && diag.contains("Lang.f(\"update_diag_pending\", pendingMeta)")
            && diag.contains("Lang.t(\"update_diag_none\")")
            && diag.contains("return UpdateHistory.diagnosticsWithRecords(\n        Lang.t(\"update_diag_title\"), lines, dlBullets, dlStatsLine, checkSummary, checkBullets);"),
        "the update diagnostics report covers version, last result, tag, pending APK and the history");
    String share = methodBody(main, "private void shareUpdateDiagnostics()");
    check(share.contains("new Intent(Intent.ACTION_SEND)") && share.contains("\"text/plain\"")
            && share.contains("Intent.createChooser") && share.contains("share_no_app_copied"),
        "[진단 공유] uses ACTION_SEND text/plain with a clipboard fallback and no new permission");
    String copy = methodBody(main, "private void copyUpdateDiagnostics()");
    check(copy.contains("copyToClipboard(report)")
            && copy.contains("update_diag_copied_toast") && copy.contains("copy_failed_toast"),
        "[진단 복사] shows an honest success/failure toast from the real clipboard result");
    check(main.contains("Lang.f(\"update_download_failed\", UpdateHistory.sanitizeError(detail))")
            && count(main, "Lang.f(\"update_install_open_failed\", UpdateHistory.sanitizeError(message(e)))") == 2,
        "download / installer error text is cleaned before it reaches the card");
    String manifest = read("AndroidManifest.xml");
    eq(4, count(manifest, "<uses-permission "), "v0.3.1 keeps exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.1 adds no receiver for the history");
    check(main.contains("private void showClearUpdateHistoryDialog()")
            && main.contains("private void copyUpdateDiagnostics()")
            && main.contains("private void shareUpdateDiagnostics()"),
        "the new history actions exist in MainActivity");
    // ---- 7. live signed 302 Location captured from the v0.3.1 probe passes the download policy
    check(LIVE_LOCATION_031.length() == 947 && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_031)
            && LIVE_LOCATION_031.contains("PadGuard-0.3.1.apk"),
        "v0.3.1: the live signed 302 Location (947 chars) passes isAllowedDownloadUrl");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_030) && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_029)
            && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0210),
        "v0.3.1 keeps the real signed Locations from v0.3.0 / v0.2.10 / v0.2.9 passing");
  }

  /**
   * v0.3.2: check-history filter chips · newest-failure next step (UpdateHistory), strict digest
   * parsing (sha256: / bare 64-hex only; sha512 · md5 refused), the 64-level JSON depth cap on
   * deep input, canonical v<version> fallback tags, and the audit fixes in startCheck /
   * loadUpdateState / updateStatusText.
   */
  private static void v032UpdateHistory() throws Exception {
    Lang.setActive("ko");
    final long t0 = 1_798_530_000_000L;
    String raw = UpdateHistory.append("", true, t0, "");
    raw = UpdateHistory.append(raw, false, t0 + 1000, "HTTP 403");
    raw = UpdateHistory.append(raw, false, t0 + 2000, "Unable to resolve host \"api.github.com\"");
    List<UpdateHistory.Record> all = UpdateHistory.parse(raw);
    eq(3, all.size(), "three stored records");
    check(!all.get(0).ok && !all.get(1).ok && all.get(2).ok, "newest first (fail, fail, ok)");

    // ---- 1. filter chips: 전체 / 성공 / 실패
    eq("all", UpdateHistory.FILTER_ALL, "FILTER_ALL value");
    eq("success", UpdateHistory.FILTER_SUCCESS, "FILTER_SUCCESS value");
    eq("failure", UpdateHistory.FILTER_FAILURE, "FILTER_FAILURE value");
    eq(UpdateHistory.FILTER_ALL, UpdateHistory.normalizeFilter(null), "null filter -> all");
    eq(UpdateHistory.FILTER_ALL, UpdateHistory.normalizeFilter(""), "blank filter -> all");
    eq(UpdateHistory.FILTER_ALL, UpdateHistory.normalizeFilter("SUCCESS"), "wrong-case filter -> all");
    eq(UpdateHistory.FILTER_ALL, UpdateHistory.normalizeFilter("bogus"), "unknown filter -> all");
    eq(UpdateHistory.FILTER_SUCCESS, UpdateHistory.normalizeFilter("success"), "success filter kept");
    eq(UpdateHistory.FILTER_FAILURE, UpdateHistory.normalizeFilter("failure"), "failure filter kept");
    List<UpdateHistory.Record> succ = UpdateHistory.filter(all, UpdateHistory.FILTER_SUCCESS);
    List<UpdateHistory.Record> fail = UpdateHistory.filter(all, UpdateHistory.FILTER_FAILURE);
    eq(1, succ.size(), "success filter returns the one ok record");
    check(succ.get(0).ok, "success filter returns ok=true only");
    eq(2, fail.size(), "failure filter returns the two failed records");
    check(!fail.get(0).ok && !fail.get(1).ok && fail.get(0).atMs == t0 + 2000 && fail.get(1).atMs == t0 + 1000,
        "failure filter keeps newest-first order");
    eq(3, UpdateHistory.filter(all, "bogus").size(), "unknown filter behaves as 전체");
    eq(3, UpdateHistory.filter(all, null).size(), "null filter behaves as 전체");
    eq(0, UpdateHistory.filter(null, UpdateHistory.FILTER_ALL).size(), "null source -> empty list");
    List<UpdateHistory.Record> withNull = new ArrayList<>();
    withNull.add(null);
    withNull.add(new UpdateHistory.Record(true, t0, ""));
    withNull.add(null);
    eq(1, UpdateHistory.filter(withNull, UpdateHistory.FILTER_ALL).size(), "null records skipped");
    boolean unmodifiable = false;
    try {
      UpdateHistory.filter(all, UpdateHistory.FILTER_ALL).add(new UpdateHistory.Record(true, t0, ""));
    } catch (UnsupportedOperationException e) {
      unmodifiable = true;
    }
    check(unmodifiable, "filter returns a read-only list (source untouched)");
    eq(3, all.size(), "filtering never trims the source list");
    eq("", UpdateHistory.emptyFilterKey(UpdateHistory.FILTER_ALL), "전체 has no empty-filter line");
    eq("", UpdateHistory.emptyFilterText(UpdateHistory.FILTER_ALL), "emptyFilterText(전체) is blank");
    eq("update_hist_empty_success", UpdateHistory.emptyFilterKey(UpdateHistory.FILTER_SUCCESS), "success empty key");
    eq("update_hist_empty_failure", UpdateHistory.emptyFilterKey(UpdateHistory.FILTER_FAILURE), "failure empty key");
    for (String code : Lang.CODES) {
      for (String f : new String[] {
          UpdateHistory.FILTER_ALL, UpdateHistory.FILTER_SUCCESS, UpdateHistory.FILTER_FAILURE}) {
        String k = UpdateHistory.filterLabelKey(f);
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k) && !Lang.t(code, k).trim().isEmpty(),
            code + " filter label for " + f);
      }
      for (String f : new String[] {UpdateHistory.FILTER_SUCCESS, UpdateHistory.FILTER_FAILURE}) {
        String k = UpdateHistory.emptyFilterKey(f);
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k) && !Lang.t(code, k).trim().isEmpty(),
            code + " empty-filter line for " + f);
      }
    }
    Lang.setActive("ko");
    eq("전체", UpdateHistory.filterLabel(UpdateHistory.FILTER_ALL), "ko 전체 chip label");
    eq("성공", UpdateHistory.filterLabel(UpdateHistory.FILTER_SUCCESS), "ko 성공 chip label");
    eq("실패", UpdateHistory.filterLabel(UpdateHistory.FILTER_FAILURE), "ko 실패 chip label");
    eq("성공 기록이 없습니다.", UpdateHistory.emptyFilterText(UpdateHistory.FILTER_SUCCESS), "ko success empty line");
    eq("실패 기록이 없습니다.", UpdateHistory.emptyFilterText(UpdateHistory.FILTER_FAILURE), "ko failure empty line");

    // ---- 2. newest failure + next step for offline / HTTP 403 / timed out
    UpdateHistory.Record nf = UpdateHistory.newestFailure(all);
    check(nf != null && nf.error.contains("Unable to resolve host"),
        "newestFailure picks the newest failed record");
    check(UpdateHistory.newestFailure(succ) == null, "no failure -> null");
    check(UpdateHistory.newestFailure(null) == null && UpdateHistory.newestFailure(new ArrayList<>()) == null,
        "null / empty list -> null");
    List<UpdateHistory.Record> nullOnly = new ArrayList<>();
    nullOnly.add(null);
    check(UpdateHistory.newestFailure(nullOnly) == null, "only null records -> null");
    eq("update_next_offline", UpdateHistory.nextActionKey("Unable to resolve host \"api.github.com\""),
        "offline mapping");
    eq("update_next_http_403", UpdateHistory.nextActionKey("HTTP 403"), "HTTP 403 mapping");
    eq("update_next_http_403", UpdateHistory.nextActionKey("HTTP 403 (rate limit)"), "HTTP 403 with text mapping");
    eq("update_next_timeout", UpdateHistory.nextActionKey("connect timed out"), "timeout mapping");
    eq("update_next_timeout", UpdateHistory.nextActionKey("java.net.SocketTimeoutException: Read timed out"),
        "read timeout mapping");
    eq("update_next_http_5xx", UpdateHistory.nextActionKey("HTTP 503"), "HTTP 5xx -> dedicated retry-shortly step (v0.3.13)");
    eq("update_next_tls", UpdateHistory.nextActionKey("SSL handshake failed"),
        "v0.3.15: TLS is its own class -> dedicated TLS next step");
    eq("update_next_other", UpdateHistory.nextActionKey("invalid release json"),
        "v0.3.14: unexpected response -> other-class next step");
    eq("update_next_other", UpdateHistory.nextActionKey("blocked redirect"),
        "v0.3.14: blocked address -> other-class next step");
    eq("", UpdateHistory.nextActionKey(""), "blank -> no guess");
    eq("", UpdateHistory.nextActionKey(null), "null -> no guess");
    eq("", UpdateHistory.nextAction(new UpdateHistory.Record(true, t0, "")), "success record -> no next step");
    eq("", UpdateHistory.nextAction(null), "null record -> no next step");
    check(UpdateHistory.nextAction(new UpdateHistory.Record(false, t0, "HTTP 403")).contains("15"),
        "ko 403 next step mentions the 15-minute wait");
    check(UpdateHistory.nextAction(new UpdateHistory.Record(false, t0, "timed out")).contains("다시 확인"),
        "ko timeout next step points at [다시 확인]");
    for (String code : Lang.CODES) {
      for (String reason : new String[] {"HTTP 403", "connect timed out", "Unable to resolve host"}) {
        String key = UpdateHistory.nextActionKey(reason);
        String s = Lang.t(code, key);
        check(Lang.hasKey(key) && !s.trim().isEmpty() && !s.equals(key), code + " next step for " + reason);
      }
    }
    final float cardW = NarrowLayout.cardContentWidthDp(360);
    for (String code : Lang.CODES) {
      for (String k : new String[] {"update_next_offline", "update_next_http_403", "update_next_timeout"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, k), UiMetrics.CAPTION_SP + 1, 1.15f);
        check(UiMetrics.wrappedLines(w, cardW) <= 5,
            code + " " + k + " wraps within 5 card caption lines at 360dp");
      }
    }

    // ---- 3. strict digest parsing: sha256: or bare 64-hex only
    String hex = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    eq(64, hex.length(), "test digest is 64 hex chars");
    eq(hex, AppUpdater.sha256Digest("sha256:" + hex), "sha256:<64 hex> accepted, lower-cased");
    eq(hex, AppUpdater.sha256Digest("SHA256:" + hex), "SHA256: prefix accepted (ASCII case-insensitive)");
    eq(hex, AppUpdater.sha256Digest("  sha256:" + hex + "  "), "surrounding spaces trimmed");
    eq(hex, AppUpdater.sha256Digest(hex), "bare 64-hex accepted");
    eq(hex, AppUpdater.sha256Digest("sha256:" + hex.toUpperCase()), "upper-case hex lower-cased");
    check(AppUpdater.sha256Digest("sha512:" + hex + hex) == null, "sha512 rejected");
    check(AppUpdater.sha256Digest("md5:" + hex.substring(0, 32)) == null, "md5 rejected");
    check(AppUpdater.sha256Digest("sha256:" + hex + "ff") == null, "66-hex rejected");
    check(AppUpdater.sha256Digest("sha256:" + hex.substring(0, 63)) == null, "63-hex rejected");
    check(AppUpdater.sha256Digest("sha256:" + hex + " file.apk") == null,
        "sha256sum-style '<hex> filename' rejected");
    check(AppUpdater.sha256Digest("sha256:" + hex + "\u2028extra") == null,
        "digest followed by U+2028 rejected");
    check(AppUpdater.sha256Digest("sha256:" + hex + "\nmore") == null,
        "digest followed by a newline rejected");
    check(AppUpdater.sha256Digest("sha256:") == null && AppUpdater.sha256Digest("") == null
            && AppUpdater.sha256Digest(null) == null, "empty / null digest rejected");
    check(AppUpdater.sha256Digest("sh\u0430256:" + hex) == null, "non-ASCII lookalike algorithm name rejected");

    // parseLatestRelease: only a valid SHA-256 digest is kept on the release
    String apkUrl =
        "https://github.com/WaraGe/PadGuard/releases/download/v2.2.0/PadGuard-2.2.0.apk";
    String jOk =
        "{\"tag_name\":\"v2.2.0\",\"assets\":[{\"name\":\"PadGuard-2.2.0.apk\","
            + "\"browser_download_url\":\"" + apkUrl + "\",\"digest\":\"sha256:" + hex
            + "\",\"size\":10}]}";
    eq(hex, AppUpdater.parseLatestRelease(jOk).digestSha256,
        "parseLatestRelease keeps a sha256:<hex> digest");
    String jMd5 = jOk.replace("sha256:" + hex, "md5:" + hex.substring(0, 32));
    check(AppUpdater.parseLatestRelease(jMd5).digestSha256 == null,
        "md5 digest is refused at parse time");
    String j512 = jOk.replace("sha256:" + hex, "sha512:" + hex + hex);
    check(AppUpdater.parseLatestRelease(j512).digestSha256 == null,
        "sha512 digest is refused at parse time");
    String jFile = jOk.replace("sha256:" + hex, "sha256:" + hex + " PadGuard-2.2.0.apk");
    check(AppUpdater.parseLatestRelease(jFile).digestSha256 == null,
        "digest with a trailing file name is refused");

    // ---- 4. JSON nesting depth cap (64) — 5000 nested arrays never StackOverflowError
    StringBuilder deep = new StringBuilder();
    for (int i = 0; i < 5000; i++) deep.append('[');
    for (int i = 0; i < 5000; i++) deep.append(']');
    boolean deepRejected = false;
    try {
      AppUpdater.parseLatestRelease("{\"tag_name\":\"v2.2.0\",\"body\":" + deep + "}");
    } catch (IOException e) {
      deepRejected = e.getMessage() != null && e.getMessage().contains("nesting too deep");
    } catch (StackOverflowError e) {
      deepRejected = false;
    }
    check(deepRejected, "5000-deep release JSON is refused with 'nesting too deep' (no StackOverflowError)");
    eq(64, AppUpdater.MAX_JSON_DEPTH, "MAX_JSON_DEPTH is 64");
    check(UpdateHistory.parse("[{\"ok\":true,\"at\":1,\"error\":" + deep + "}]").isEmpty(),
        "UpdateHistory.parse with 5000-deep nesting returns an empty list without StackOverflowError");
    check(!UpdateHistory.append("[" + deep + "]", true, t0, "").isEmpty(),
        "append on a deeply nested damaged value still stores the new record");

    // ---- 5. canonical v<version> fallback tag shared by fallbackRelease / releaseDownloadPath
    check(AppUpdater.canonicalReleaseTag("v1.2.0") && AppUpdater.canonicalReleaseTag("v0.3.2")
            && AppUpdater.canonicalReleaseTag("v1.2.0-beta.1") && AppUpdater.canonicalReleaseTag("v1.2.0+build")
            && AppUpdater.canonicalReleaseTag("v2.2.0"),
        "canonicalReleaseTag accepts v<version> tags");
    for (String bad : new String[] {
        null, "", "1.2.0", "V1.2.0", "vv1.2.0", " v1.2.0", "v1.2.0 ", "v", "v-", "v.", "v1.2.0/..",
        "v1.2.0\n", "release-1.0"}) {
      check(!AppUpdater.canonicalReleaseTag(bad), "canonicalReleaseTag rejects: " + bad);
    }
    AppUpdater.Release fb = AppUpdater.fallbackRelease("v2.2.0");
    check(AppUpdater.isAllowedDownloadUrl(fb.apkUrl) && AppUpdater.isAllowedDownloadUrl(fb.shaUrl),
        "fallbackRelease URLs pass isAllowedDownloadUrl");
    check(AppUpdater.releaseDownloadPath("/WaraGe/PadGuard/releases/download/v2.2.0/PadGuard-2.2.0.apk")
            && AppUpdater.releaseDownloadPath("/WaraGe/PadGuard/releases/download/v2.2.0/PadGuard-2.2.0.apk.sha256")
            && !AppUpdater.releaseDownloadPath("/WaraGe/PadGuard/releases/download/2.2.0/PadGuard-2.2.0.apk")
            && !AppUpdater.releaseDownloadPath("/WaraGe/PadGuard/releases/download/V2.2.0/PadGuard-2.2.0.apk")
            && !AppUpdater.releaseDownloadPath("/WaraGe/PadGuard/releases/download/vv2.2.0/PadGuard-2.2.0.apk"),
        "releaseDownloadPath uses the same canonical tag rule");
    for (String bad : new String[] {"2.2.0", "V2.2.0", "vv2.2.0", "v2.2.0/extra", "v-", "release-1.0"}) {
      boolean threw = false;
      try {
        AppUpdater.fallbackRelease(bad);
      } catch (IOException e) {
        threw = true;
      }
      check(threw, "fallbackRelease rejects non-canonical tag: " + bad);
    }

    // ---- 6. audit fixes in MainActivity
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String startCheck = methodBody(main, "private void startCheck(final boolean manual, final boolean installAfter)");
    check(startCheck.contains("recordUpdateCheckOutcome(app, res, elapsedMs);\n              } catch (RuntimeException ignored) {\n              }")
            && startCheck.contains("finally {\n              // Always releases the slot (RUNNING -> DELIVERING), whatever happened above.\n              UPDATE_CHECK.complete();\n            }")
            && startCheck.indexOf("finally {") < startCheck.indexOf("UPDATE_CHECK_MAIN.post(")
            && startCheck.indexOf("} catch (RuntimeException e) {") > startCheck.indexOf("UPDATE_CHECK_WORKER.execute(")
            && startCheck.contains("UPDATE_CHECK.reset();"),
        "v0.3.2: a prefs RuntimeException never skips UPDATE_CHECK.complete(); a rejected task releases the slot");
    String delivery = methodBody(main, "private CheckDelivery checkDelivery(final boolean manual, final boolean installAfter)");
    check(delivery.contains("if (res == null) res = AppUpdater.Result.failure(\"\");"),
        "checkDelivery null-guards the worker result");
    String status = methodBody(main, "private String updateStatusText()");
    check(status.contains("if (!lastUpdateOk && lastUpdateCheckMs > 0) {")
            && status.contains("Lang.f(\"update_failed\", why)")
            && status.contains("lastUpdateError.isEmpty() ? Lang.t(\"update_error_unknown\") : lastUpdateError")
            && status.indexOf("if (!lastUpdateOk && lastUpdateCheckMs > 0) {")
                < status.indexOf("} else if (!updateMessage.isEmpty()) {"),
        "v0.3.2 audit: a failed last check shows the reason instead of a stale 'up to date' message");
    String load = methodBody(main, "private void loadUpdateState()");
    check(load.contains("updateCheckHistoryRaw = prefStr(p, P_UPDATE_HISTORY, \"\");")
            && load.contains("if (updateCheckHistoryRaw.length() > UpdateHistory.MAX_RAW_CHARS) updateCheckHistoryRaw = \"\";")
            && load.contains("if (!lastUpdateTag.isEmpty() && !AppUpdater.canonicalReleaseTag(lastUpdateTag)) {")
            && load.contains("lastUpdateTag = \"\";"),
        "v0.3.2 audit: an over-long history pref is dropped at load and a non-canonical stored tag is ignored");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("UpdateHistory.FILTER_ALL, UpdateHistory.FILTER_SUCCESS, UpdateHistory.FILTER_FAILURE")
            && card.contains("setHistoryFilter(hf)")
            && card.contains("Lang.f(histFilterDescs[i], UpdateHistory.count(checkHistory, hf))")
            && card.contains("UpdateHistory.filter(checkHistory, currentFilter)")
            && card.contains("UpdateHistory.emptyFilterText(currentFilter)")
            && card.contains("UpdateHistory.newestFailure(shownHistory)")
            && card.contains("Views.callout(upCard, Views.Tone.WARNING, Lang.t(\"update_next_title\"), nextAction)")
            && card.contains("Lang.t(\"update_hist_retry_btn\"), this::onCheckUpdateClick")
            && !card.contains("if (checkHistory.isEmpty() && !UpdateHistory.FILTER_ALL.equals(historyFilter)) {")
            && card.contains("an empty-history render no"),
        "v0.3.2: filter chips, filtered lines, failure callout and one-tap retry are wired in the update card");
    String clear = methodBody(main, "private void clearUpdateHistory()");
    check(clear.contains("historyFilter = UpdateHistory.FILTER_ALL;"),
        "clearing the history resets the filter to 전체");
    String save = methodBody(main, "protected void onSaveInstanceState(Bundle out)");
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(save.contains("out.putString(\"historyFilter\", historyFilter);")
            && restore.contains("UpdateHistory.normalizeFilter("),
        "the history filter survives rotation and is normalized on restore");
    String manifest = read("AndroidManifest.xml");
    eq(4, count(manifest, "<uses-permission "), "v0.3.2 keeps exactly three permissions");
    check(!manifest.contains("<receiver"), "v0.3.2 adds no receiver");
  }

  /**
   * v0.3.2 live verification (2026-12-29, real GitHub responses): 0.3.1 -> v0.3.2, 0.3.2 up to
   * date, the real signed 302 Location (945 chars) passing the download policy, APK/sha256/API
   * digest agreement (700,388 bytes) and the filter/next-step helpers on live-shaped results.
   */
  private static void v032Live() throws Exception {
    Lang.setActive("ko");
    check(LIVE_LOCATION_032.length() == 945, "v0.3.2 live 302 Location is 945 chars");
    check(LIVE_LOCATION_032.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_032.contains("PadGuard-0.3.2.apk")
            && LIVE_LOCATION_032.contains("response-content-disposition=attachment"),
        "v0.3.2 live Location points at the signed release-assets host for PadGuard-0.3.2.apk");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_032),
        "v0.3.2: the live signed 302 Location passes isAllowedDownloadUrl");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_031)
            && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_030)
            && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0210)
            && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_029),
        "the real signed Locations from v0.3.1 / v0.3.0 / v0.2.10 / v0.2.9 still pass");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.3.2/PadGuard-0.3.2.apk",
        AppUpdater.fallbackRelease("v0.3.2").apkUrl,
        "fallbackRelease(v0.3.2) builds the canonical download URL");
    check(read("docs/releases/v0.3.2.md").contains("945자")
            && read("docs/releases/v0.3.2.md").contains("LIVE_LOCATION_032"),
        "v0.3.2 release notes record the measured 945-char live Location and its fixture");
    long now = 1_798_540_000_000L;
    String h = UpdateHistory.append("", true, now - 60000, "");
    h = UpdateHistory.append(h, false, now - 30000, "HTTP 403");
    List<UpdateHistory.Record> all = UpdateHistory.parse(h);
    eq(2, all.size(), "live-shaped history has two records");
    eq(1, UpdateHistory.filter(all, UpdateHistory.FILTER_SUCCESS).size(), "one success record");
    eq(1, UpdateHistory.filter(all, UpdateHistory.FILTER_FAILURE).size(), "one failure record");
    eq("update_next_http_403", UpdateHistory.nextActionKey(UpdateHistory.newestFailure(all).error),
        "newest failure maps to the HTTP 403 next step");
    check(UpdateHistory.nextAction(UpdateHistory.newestFailure(all)).contains("15"),
        "ko next step mentions the 15-minute GitHub wait");
    eq("전체/성공/실패", UpdateHistory.filterLabel(UpdateHistory.FILTER_ALL) + "/"
            + UpdateHistory.filterLabel(UpdateHistory.FILTER_SUCCESS) + "/"
            + UpdateHistory.filterLabel(UpdateHistory.FILTER_FAILURE),
        "ko filter labels 전체/성공/실패");
  }


  /**
   * v0.3.3: check history expanded to five records, counted filter chips, recent success-rate
   * line, word-boundary HTTP status, HTTP-first classification and host-only offline detection.
   */
  private static void v033UpdateHistory() throws Exception {
    Lang.setActive("ko");
    eq(10, UpdateHistory.MAX_RECORDS, "v0.3.3: MAX_RECORDS is 5");
    final long t0 = 1_798_560_000_000L;
    // five records: 3 successes, 2 failures, newest first
    String h = UpdateHistory.append("", false, t0 + 5000, "HTTP 403");
    h = UpdateHistory.append(h, true, t0 + 4000, "");
    h = UpdateHistory.append(h, false, t0 + 3000, "timeout");
    h = UpdateHistory.append(h, true, t0 + 2000, "");
    h = UpdateHistory.append(h, true, t0 + 1000, "");
    List<UpdateHistory.Record> five = UpdateHistory.parse(h);
    eq(5, five.size(), "five records survive append/parse");
    eq(5, UpdateHistory.count(five, UpdateHistory.FILTER_ALL), "count(all) = 5");
    eq(3, UpdateHistory.count(five, UpdateHistory.FILTER_SUCCESS), "count(success) = 3");
    eq(2, UpdateHistory.count(five, UpdateHistory.FILTER_FAILURE), "count(failure) = 2");
    eq("전체 5", UpdateHistory.chipLabel(UpdateHistory.FILTER_ALL, five), "ko chip label 전체 5");
    eq("성공 3", UpdateHistory.chipLabel(UpdateHistory.FILTER_SUCCESS, five), "ko chip label 성공 3");
    eq("실패 2", UpdateHistory.chipLabel(UpdateHistory.FILTER_FAILURE, five), "ko chip label 실패 2");
    eq("전체 0", UpdateHistory.chipLabel(UpdateHistory.FILTER_ALL, null), "null history -> count 0");
    eq(0, UpdateHistory.count(null, UpdateHistory.FILTER_SUCCESS), "count(null list) = 0");
    eq("전체 0", UpdateHistory.chipLabel("bogus", new ArrayList<UpdateHistory.Record>()),
        "unknown filter counts like 전체 (전체 label)");
    // null records are skipped by count / summaryLine, like filter
    List<UpdateHistory.Record> withNull = new ArrayList<>();
    withNull.add(null);
    withNull.add(new UpdateHistory.Record(true, t0, ""));
    withNull.add(null);
    withNull.add(new UpdateHistory.Record(false, t0 - 1, "HTTP 403"));
    eq(2, UpdateHistory.count(withNull, UpdateHistory.FILTER_ALL), "null records are not counted");
    eq(1, UpdateHistory.count(withNull, UpdateHistory.FILTER_SUCCESS), "null records skipped for success count");
    eq("최근 2건 중 성공 1건 (50%)", UpdateHistory.summaryLine(withNull), "summary skips null records");
    eq("최근 5건 중 성공 3건 (60%)", UpdateHistory.summaryLine(five), "ko summary line over 5 records");
    eq("", UpdateHistory.summaryLine(null), "summary of null is empty");
    eq("", UpdateHistory.summaryLine(new ArrayList<UpdateHistory.Record>()), "summary of empty history is empty");
    // rounding: 1/3 -> 33%, 2/3 -> 67%
    List<UpdateHistory.Record> three = new ArrayList<>();
    three.add(new UpdateHistory.Record(true, t0, ""));
    three.add(new UpdateHistory.Record(false, t0 - 1, "HTTP 403"));
    three.add(new UpdateHistory.Record(false, t0 - 2, "timeout"));
    eq("최근 3건 중 성공 1건 (33%)", UpdateHistory.summaryLine(three), "1/3 rounds to 33%");
    List<UpdateHistory.Record> threeOk = new ArrayList<>();
    threeOk.add(new UpdateHistory.Record(true, t0, ""));
    threeOk.add(new UpdateHistory.Record(true, t0 - 1, ""));
    threeOk.add(new UpdateHistory.Record(false, t0 - 2, "timeout"));
    eq("최근 3건 중 성공 2건 (67%)", UpdateHistory.summaryLine(threeOk), "2/3 rounds to 67%");
    List<UpdateHistory.Record> allOk = new ArrayList<>();
    allOk.add(new UpdateHistory.Record(true, t0, ""));
    allOk.add(new UpdateHistory.Record(true, t0 - 1, ""));
    eq("최근 2건 중 성공 2건 (100%)", UpdateHistory.summaryLine(allOk), "2/2 -> 100%");
    Lang.setActive("en");
    eq("Last 5 checks: 3 succeeded (60%)", UpdateHistory.summaryLine(five), "en summary line");
    eq("All 5", UpdateHistory.chipLabel(UpdateHistory.FILTER_ALL, five), "en chip label All 5");
    Lang.setActive("ko");

    // ---- word-boundary httpStatus + HTTP-first classification
    eq(403, UpdateHistory.httpStatus("HTTP 403"), "httpStatus reads HTTP 403");
    eq(0, UpdateHistory.httpStatus("myhttp 500"), "myhttp 500 is not an HTTP status");
    eq(0, UpdateHistory.httpStatus("http_403"), "http_403 is not an HTTP status");
    eq(0, UpdateHistory.httpStatus("xxHTTP 500"), "a status inside a longer word is refused");
    eq(404, UpdateHistory.httpStatus("redirect HTTP 404"), "word boundary after a space still reads the code");
    eq(404, UpdateHistory.httpStatus("redirect HTTP 404"), "redirect HTTP 404");
    eq("", UpdateHistory.failureReasonKey("myhttp 500"), "myhttp 500 is not classified as HTTP 500");
    eq("update_reason_timeout", UpdateHistory.failureReasonKey("myhttp 500 timeout"),
        "without a real HTTP code the timeout rule still applies");
    eq("update_reason_http_403", UpdateHistory.failureReasonKey("HTTP 403 / timeout"),
        "HTTP 403 / timeout classifies as HTTP 403 (HTTP before timeout)");
    eq("update_reason_http_403", UpdateHistory.failureReasonKey("HTTP 403 / timed out"),
        "HTTP 403 / timed out classifies as HTTP 403");
    eq("update_reason_http", UpdateHistory.failureReasonKey("HTTP 503 / timed out"),
        "HTTP 503 / timed out keeps its status");
    eq("HTTP 503", UpdateHistory.reasonLabel("HTTP 503 / timeout"), "reasonLabel formats the first HTTP status");
    eq("update_reason_timeout", UpdateHistory.failureReasonKey("Read timed out"), "plain timeout stays timeout");
    eq("update_reason_offline", UpdateHistory.failureReasonKey("unable to resolve host api.github.com"),
        "Android DNS text stays offline");
    eq("update_reason_offline", UpdateHistory.failureReasonKey("api.github.com"),
        "a bare GitHub host (desktop UnknownHostException) is offline");
    eq("update_reason_offline", UpdateHistory.failureReasonKey("github.com / api.github.com"),
        "GitHub hosts joined by separators are offline");
    eq("", UpdateHistory.failureReasonKey("/ , "), "separator-only text is not offline");
    eq("", UpdateHistory.failureReasonKey(" , / "), "separator-only text with spaces is not offline");
    eq("", UpdateHistory.failureReasonKey("api.github.com is not a host"), "a host name inside a sentence is not offline");
    // nextAction still maps HTTP 403 / timeout
    eq("update_next_http_403", UpdateHistory.nextActionKey("HTTP 403 / timeout"),
        "HTTP 403 / timeout gets the 403 next step, not the timeout one");
  }

  /**
   * v0.3.3 cross-patch (SmoothOS v0.4.9 · PadCTS v1.3.10): 16 s whole-check budget — UpdateCheck
   * pure rules, the AppUpdater deadline wiring, and a real local server proving a spent budget
   * opens no connection, a slow API is cut at the deadline without a fallback and a short budget
   * skips the 1 s pause.
   */
  private static void v033Budget() throws Exception {
    Lang.setActive("ko");
    eq(5000, UpdateCheck.FIRST_WAIT_MS, "FIRST_WAIT_MS is 5 s");
    eq(1000, UpdateCheck.RETRY_PAUSE_MS, "RETRY_PAUSE_MS is 1 s");
    eq(10000, UpdateCheck.RETRY_WAIT_MS, "RETRY_WAIT_MS is 10 s");
    eq(16000, UpdateCheck.TOTAL_MS, "TOTAL_MS is 16 s");
    eq(Long.MAX_VALUE, UpdateCheck.NO_DEADLINE, "NO_DEADLINE is Long.MAX_VALUE");
    long start = 1_000_000_000L;
    long dl = UpdateCheck.deadline(start);
    eq(start + 16_000_000_000L, dl, "deadline adds 16 s in nanos");
    eq(16_000L, UpdateCheck.remainingMs(dl, start), "16,000 ms remain at the start");
    eq(8000L, UpdateCheck.remainingMs(dl, start + 8_000_000_000L), "8 s remain after 8 s");
    eq(0L, UpdateCheck.remainingMs(dl, dl), "0 ms remain at the deadline");
    eq(0L, UpdateCheck.remainingMs(dl, dl + 5), "never negative after the deadline");
    eq(Long.MAX_VALUE, UpdateCheck.deadline(Long.MAX_VALUE - 5L), "deadline clamps overflow to Long.MAX_VALUE");
    eq(16000L, UpdateCheck.remainingMs(UpdateCheck.NO_DEADLINE, start), "NO_DEADLINE reports the full budget");
    check(UpdateCheck.canRetry(1001L) && !UpdateCheck.canRetry(1000L) && !UpdateCheck.canRetry(0L)
            && !UpdateCheck.canRetry(-5L), "canRetry only with more than the 1 s pause left");
    long now = 5_000_000_000L;
    long d2 = now + 3_000_000_000L;
    eq(3000, UpdateCheck.hopTimeout(8000, d2, now), "hopTimeout shrinks a longer wait to the budget left");
    eq(1500, UpdateCheck.hopTimeout(1500, d2, now), "hopTimeout keeps a shorter wait");
    eq(0, UpdateCheck.hopTimeout(8000, now, now), "spent budget -> 0");
    eq(0, UpdateCheck.hopTimeout(8000, now - 1L, now), "past deadline -> 0");
    eq(1, UpdateCheck.hopTimeout(8000, now + 999_999L, now), "a sub-millisecond remainder rounds up to 1 ms");
    eq(1, UpdateCheck.hopTimeout(8000, now + 1L, now), "1 ns left still rounds up to 1 ms");
    eq(8000, UpdateCheck.hopTimeout(8000, UpdateCheck.NO_DEADLINE, now), "NO_DEADLINE keeps the wait");
    eq(0, UpdateCheck.hopTimeout(0, d2, now), "a non-positive wait stays 0");
    eq(8000, UpdateCheck.hopTimeout(8000, Long.MAX_VALUE - 10L, 0L),
        "overflow-safe ceiling: a huge deadline still returns the wait, not 1 ms");
    check(!UpdateCheck.expired(d2, now) && UpdateCheck.expired(d2, d2)
            && UpdateCheck.expired(d2, d2 + 1L) && !UpdateCheck.expired(UpdateCheck.NO_DEADLINE, d2),
        "expired boundary");
    check(!UpdateCheck.expired(d2, d2 - 1L), "1 ns before the deadline is not expired");

    // ---- source wiring
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("UpdateCheck.deadline(System.nanoTime())")
            && updater.contains("fetchLatestApi(apiUrl, UpdateCheck.FIRST_WAIT_MS, deadlineNanos)")
            && updater.contains("if (!UpdateCheck.canRetry(UpdateCheck.remainingMs(deadlineNanos, System.nanoTime()))) {")
            && updater.contains("Thread.sleep(UpdateCheck.RETRY_PAUSE_MS);")
            && updater.contains("fetchLatestTag(webLatestUrl, UpdateCheck.RETRY_WAIT_MS, deadlineNanos)"),
        "checkLatestFromUrls runs inside one UpdateCheck deadline (API, pause, fallback)");
    check(updater.contains("if (connectTimeoutMs <= 0) connectTimeoutMs = 1;")
            && updater.contains("if (readTimeoutMs <= 0) readTimeoutMs = 1;"),
        "open() clamps a non-positive timeout so setConnectTimeout(0) can never mean an infinite wait");
    check(updater.contains("final int hopWait = UpdateCheck.hopTimeout(waitMs, deadlineNanos, System.nanoTime());")
            && updater.contains("if (hopWait <= 0) throw new IOException(\"timeout\");")
            && updater.contains("final int bodyWait = UpdateCheck.hopTimeout(waitMs, deadlineNanos, System.nanoTime());")
            && updater.contains("c.setReadTimeout(bodyWait);")
            && updater.contains("return readUtf8(in, 1024 * 1024, deadlineNanos);")
            && updater.contains("String t = readHtmlTag(in, MAX_HTML_BYTES, deadlineNanos);"),
        "each API hop / body read / HTML scan waits only for the budget left");
    check(updater.contains("static String readUtf8(InputStream in, int cap, long deadlineNanos) throws IOException {")
            && updater.contains("static String readHtmlTag(InputStream in, int cap, long deadlineNanos) throws IOException {")
            && updater.contains("if (UpdateCheck.expired(deadlineNanos, System.nanoTime())) throw new IOException(\"timeout\");"),
        "readUtf8 / readHtmlTag check the deadline between reads");
    check(!updater.contains("import android."), "AppUpdater stays pure Java");

    // ---- readHtmlTag deadline enforcement
    byte[] page = ("<html><head><link rel=\"canonical\" href=\"https://github.com/WaraGe/PadGuard/releases/tag/v0.3.3\">"
            + "</head></html>").getBytes(StandardCharsets.UTF_8);
    boolean threw = false;
    try {
      AppUpdater.readHtmlTag(new ByteArrayInputStream(page), 65536, System.nanoTime() - 1L);
    } catch (IOException e) {
      threw = "timeout".equals(e.getMessage());
    }
    check(threw, "readHtmlTag throws IOException(\"timeout\") once the deadline has passed");
    check("v0.3.3".equals(AppUpdater.readHtmlTag(new ByteArrayInputStream(page), 65536)),
        "readHtmlTag without a deadline still reads the canonical tag");

    // ---- real local HTTP server
    final int[] hits = new int[2]; // 0 api, 1 web
    try (final ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      final String base = "http://127.0.0.1:" + port;
      Thread server = new Thread(new Runnable() {
        @Override
        public void run() {
          while (!ss.isClosed()) {
            try (java.net.Socket s = ss.accept()) {
              s.setSoTimeout(2000);
              java.io.BufferedReader br = new java.io.BufferedReader(
                  new java.io.InputStreamReader(s.getInputStream(), StandardCharsets.ISO_8859_1));
              String r = br.readLine();
              if (r == null) continue;
              java.io.OutputStream out = s.getOutputStream();
              if (r.startsWith("GET /slowapi ")) {
                synchronized (hits) { hits[0]++; }
                try { Thread.sleep(2500); } catch (InterruptedException ignored) { }
                out.write(("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.ISO_8859_1));
              } else if (r.startsWith("GET /api403 ")) {
                synchronized (hits) { hits[0]++; }
                out.write(("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.ISO_8859_1));
              } else if (r.startsWith("GET /redirect ")) {
                synchronized (hits) { hits[1]++; }
                out.write(("HTTP/1.1 302 Found\r\nLocation: https://github.com/WaraGe/PadGuard/releases/tag/v9.9.0\r\n"
                    + "Content-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
              } else {
                out.write(("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.ISO_8859_1));
              }
              out.flush();
            } catch (IOException ignored) {
            }
          }
        }
      });
      server.setDaemon(true);
      server.start();

      // (1) already-spent deadline: no request reaches the server at all
      long t0 = System.nanoTime();
      AppUpdater.Result spent = AppUpdater.checkLatestFromUrls(
          "0.3.2", base + "/api403", base + "/redirect", System.nanoTime() - 1L);
      long spentMs = (System.nanoTime() - t0) / 1_000_000L;
      check(!spent.ok && spent.error != null && spent.error.contains("timeout"),
          "spent budget fails with timeout: " + spent.error);
      check(hits[0] == 0 && hits[1] == 0, "spent budget opens no connection (0 API, 0 web)");
      check(spentMs < 1000L, "spent budget returns at once (" + spentMs + " ms)");
      boolean tagTimeout = false;
      try {
        AppUpdater.fetchLatestTag(base + "/redirect", 100, System.nanoTime() - 1L);
      } catch (IOException e) {
        tagTimeout = "timeout".equals(e.getMessage());
      }
      check(tagTimeout && hits[1] == 0, "fetchLatestTag with a spent budget throws timeout before connecting");

      // (2) budget shorter than the 1 s pause: fast API 403 -> no fallback; HTTP-first classification
      AppUpdater.Result noWeb = AppUpdater.checkLatestFromUrls(
          "0.3.2", base + "/api403", base + "/redirect", System.nanoTime() + 900_000_000L);
      check(!noWeb.ok && hits[0] == 1 && hits[1] == 0,
          "a budget shorter than the 1 s pause skips the web fallback: " + noWeb.error);
      check(noWeb.error != null && noWeb.error.contains("HTTP 403") && noWeb.error.contains("timeout"),
          "API 403 + skipped fallback joins the reason with / timeout: " + noWeb.error);
      eq("update_reason_http_403", UpdateHistory.failureReasonKey(noWeb.error),
          "HTTP 403 / timeout is classified as HTTP 403 (not timeout)");

      // (3) slow API under a 500 ms deadline: cut at the deadline, no fallback
      long t1 = System.nanoTime();
      AppUpdater.Result slow = AppUpdater.checkLatestFromUrls(
          "0.3.2", base + "/slowapi", base + "/redirect", System.nanoTime() + 500_000_000L);
      long slowMs = (System.nanoTime() - t1) / 1_000_000L;
      check(!slow.ok && slowMs < 2500L && hits[1] == 0 && slow.error != null && slow.error.contains("timeout"),
          "slow API is cut at the deadline and no fallback runs (" + slowMs + " ms): " + slow.error);

      // (4) full 16 s default budget: API 403 -> pause -> web fallback works as before
      AppUpdater.Result ok = AppUpdater.checkLatestFromUrls("0.3.2", base + "/api403", base + "/redirect");
      check(ok.ok && ok.updateAvailable && "v9.9.0".equals(ok.release.tagName),
          "the default 16 s budget still falls back to the web tag after an API 403");
      check(hits[1] == 1, "the fallback requested the web latest page once");
    }
  }

  /**
   * v0.3.3 cross-patch: strict .sha256 line scan (a later conflicting / malformed hash line
   * rejects the file) and reconcileSha refusing disagreeing API digest / .sha256 sources.
   */
  private static void v033ShaReconcile() throws Exception {
    final String h = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    final String k = "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210";
    // strict later-line scan
    eq(h, AppUpdater.parseSha256File(h + "\n" + h + "  PadGuard-0.3.3.apk"),
        "a later line with the same digest is accepted");
    eq(h, AppUpdater.parseSha256File(h + "\n" + h.toUpperCase() + " *PadGuard-0.3.3.apk"),
        "a later same-digest binary-mode line (upper case) is accepted");
    eq(h, AppUpdater.parseSha256File(h + "\nsecond line without a hash"),
        "a later plain text line without a hash run is ignored as before");
    check(AppUpdater.parseSha256File(h + "\n" + k + "  PadGuard-0.3.3.apk") == null,
        "a later line with a conflicting digest rejects the whole .sha256 file");
    check(AppUpdater.parseSha256File(h + "\n" + k) == null,
        "a bare conflicting digest on a later line is rejected");
    check(AppUpdater.parseSha256File(h + "\n" + h + "a") == null,
        "a 65-hex run on a later line is malformed and rejected");
    check(AppUpdater.parseSha256File(h + "\ntext " + k + "  PadGuard-0.3.3.apk") == null,
        "a later line embedding a hex run is rejected");
    check(AppUpdater.parseSha256File(h + "\nsha256:" + k) == null,
        "a later sha256: line with another digest is rejected");
    eq(h, AppUpdater.parseSha256File(h + "\nsha256:" + h), "a later sha256: line with the same digest is accepted");
    eq(h, AppUpdater.parseSha256File(h + "  PadGuard-0.3.3.apk\n" + h + "  PadGuard-0.3.3.apk"),
        "two identical sha256sum lines are accepted");

    // reconcileSha
    eq(h, AppUpdater.reconcileSha(h, null), "API digest only");
    eq(h, AppUpdater.reconcileSha(null, h + "  PadGuard-0.3.3.apk"), ".sha256 text only");
    eq(h, AppUpdater.reconcileSha(h, h + "  PadGuard-0.3.3.apk"), "agreeing sources return the digest");
    eq(h, AppUpdater.reconcileSha("sha256:" + h, h.toUpperCase()),
        "prefixed API digest and upper-case .sha256 agree");
    check(AppUpdater.reconcileSha(h, k + "  PadGuard-0.3.3.apk") == null,
        "disagreeing API digest and .sha256 file -> null (download refused)");
    check(AppUpdater.reconcileSha(null, null) == null && AppUpdater.reconcileSha("", "garbage") == null,
        "no usable digest -> null");
    eq(h, AppUpdater.reconcileSha(h, "not a hash"), "an unusable .sha256 text falls back to the API digest");
    eq(h, AppUpdater.reconcileSha("md5:" + h, h), "a non-sha256 API digest is ignored and the file wins");
    check(AppUpdater.reconcileSha("sha512:" + h, null) == null, "sha512 only -> null");

    String main = read("src/dev/warage/padguard/MainActivity.java");
    String startUpdate = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(startUpdate.contains("String expected = AppUpdater.reconcileSha(digest, shaText);")
            && startUpdate.contains("throw new IOException(\"digest-disagree\");")
            && startUpdate.contains("throw new IOException(AppUpdater.SHA_ASSET + \":\" + parsedSha.cause);")
            && !startUpdate.contains("assetSha != null && digest != null"),
        "v0.3.3/v0.3.10: startUpdate verifies through reconcileSha and refuses disagreeing sources (digest-disagree) or a damaged checksum asset");
  }

  /**
   * v0.3.4 (PayCal v0.5.6 cross-patch): check elapsed ms measured on the monotonic clock —
   * UpdateHistory.Record.elapsedMs, cleanElapsed / elapsedSince / elapsedText, line() placement,
   * strict JSON integer "ms" (1.9 / 1.0 / 1e3 refused), historySummary and diagnostics.
   */
  private static void v034Elapsed() throws Exception {
    Lang.setActive("ko");
    long t0 = 1_798_560_000_000L;
    eq(60_000L, UpdateHistory.MAX_ELAPSED_MS, "MAX_ELAPSED_MS is 60 s");
    eq(0L, UpdateHistory.cleanElapsed(0L), "0 ms -> unknown");
    eq(0L, UpdateHistory.cleanElapsed(-5L), "negative ms -> unknown");
    eq(0L, UpdateHistory.cleanElapsed(60_001L), "over 60 s -> unknown");
    eq(0L, UpdateHistory.cleanElapsed(Long.MAX_VALUE), "Long.MAX_VALUE -> unknown");
    eq(1L, UpdateHistory.cleanElapsed(1L), "1 ms kept");
    eq(60_000L, UpdateHistory.cleanElapsed(60_000L), "60,000 ms kept");
    eq(1_200L, UpdateHistory.elapsedSince(1_000_000_000L, 1_000_000_000L + 1_200_000_000L),
        "elapsedSince computes 1,200 ms from two nanoTime readings");
    eq(0L, UpdateHistory.elapsedSince(1_000_000_000L, 1_000_000_000L), "same nanoTime -> 0");
    eq(0L, UpdateHistory.elapsedSince(2_000_000_000L, 1_000_000_000L), "clock going backwards -> 0");
    eq(0L, UpdateHistory.elapsedSince(0L, 60_001_000_000L), "elapsed over 60 s -> 0");
    eq(0L, UpdateHistory.elapsedSince(0L, 999_999L), "sub-millisecond elapsed -> 0");
    eq("1,200 ms", UpdateHistory.elapsedText(1_200L), "ko elapsed text has group separators");
    eq("", UpdateHistory.elapsedText(0L), "no elapsed -> empty text");
    eq("", UpdateHistory.elapsedText(60_001L), "over-cap elapsed -> empty text");
    Lang.setActive("en");
    eq("1,200 ms", UpdateHistory.elapsedText(1_200L), "en elapsed text");
    Lang.setActive("zh");
    eq("1,200 毫秒", UpdateHistory.elapsedText(1_200L), "zh elapsed text");
    Lang.setActive("ru");
    eq("1,200 мс", UpdateHistory.elapsedText(1_200L), "ru elapsed text");
    Lang.setActive("ko");

    // line() placement: success · time · elapsed ms; failure puts the reason after the elapsed
    eq("성공 · 12-29 17:40 · 1,200 ms",
        UpdateHistory.line(new UpdateHistory.Record(true, t0, "", 1_200L), "12-29 17:40"),
        "ko success line carries elapsed ms after the time");
    eq("실패 · 12-29 17:40 · 1,200 ms — HTTP 403 (한도 초과·접근 거부)",
        UpdateHistory.line(new UpdateHistory.Record(false, t0, "HTTP 403", 1_200L), "12-29 17:40"),
        "ko failure line puts elapsed ms between the time and the reason");
    eq("성공 · 12-29 17:40",
        UpdateHistory.line(new UpdateHistory.Record(true, t0, ""), "12-29 17:40"),
        "old record without elapsed keeps the v0.3.3 line");
    eq("성공 · 1,200 ms",
        UpdateHistory.line(new UpdateHistory.Record(true, t0, "", 1_200L), ""),
        "empty time still shows the elapsed ms");
    eq(0L, new UpdateHistory.Record(true, t0, "", 99_999L).elapsedMs, "Record clamps over-cap elapsed to 0");

    // append / parse round trip with "ms" — only a JSON integer literal is accepted
    String h = UpdateHistory.append("", true, t0, "", 1_200L);
    check(h.contains("\"ms\":1200"), "append stores ms as a JSON integer: " + h);
    List<UpdateHistory.Record> parsed = UpdateHistory.parse(h);
    eq(1, parsed.size(), "one record round-trips");
    eq(1_200L, parsed.get(0).elapsedMs, "elapsed ms survives parse");
    h = UpdateHistory.append(h, false, t0 + 1000, "timeout", 0L);
    parsed = UpdateHistory.parse(h);
    eq(2, parsed.size(), "second record appended");
    eq(0L, parsed.get(0).elapsedMs, "no ms when elapsed is 0");
    eq(1_200L, parsed.get(1).elapsedMs, "previous record keeps its elapsed ms");
    check(!UpdateHistory.append("", true, t0, "", 99_999L).contains("\"ms\""),
        "over-cap elapsed is not stored");
    for (String badMs : new String[] {"1.9", "1.0", "1e3", "\"1200\"", "-5", "0", "60001", "true", "null"}) {
      List<UpdateHistory.Record> r = UpdateHistory.parse(
          "[{\"ok\":true,\"at\":" + t0 + ",\"ms\":" + badMs + "}]");
      eq(1, r.size(), "record with bad ms still parses: " + badMs);
      eq(0L, r.get(0).elapsedMs, "bad ms is refused (0): " + badMs);
    }
    List<UpdateHistory.Record> okMs = UpdateHistory.parse(
        "[{\"ok\":false,\"at\":" + t0 + ",\"ms\":1200,\"error\":\"HTTP 403\"}]");
    eq(1, okMs.size(), "integer ms record parses");
    eq(1_200L, okMs.get(0).elapsedMs, "integer ms 1200 accepted");
    // five records with elapsed round-trip newest first, oldest dropped
    String fiveRaw = "";
    for (int i = 0; i < 6; i++) {
      fiveRaw = UpdateHistory.append(fiveRaw, i % 2 == 0, t0 + i * 1000L, i % 2 == 0 ? "" : "timeout", 100L + i);
    }
    List<UpdateHistory.Record> five = UpdateHistory.parse(fiveRaw);
    eq(6, five.size(), "six appends stay inside the ten-record window");
    eq(105L, five.get(0).elapsedMs, "newest record keeps its ms");
    eq(101L, five.get(4).elapsedMs, "older kept record keeps its ms");
    eq(100L, five.get(5).elapsedMs, "oldest kept record keeps its ms");

    // diagnostics check summary line
    List<UpdateHistory.Record> mix = new ArrayList<>();
    mix.add(new UpdateHistory.Record(true, t0, "", 1_200L));
    mix.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403", 800L));
    mix.add(new UpdateHistory.Record(true, t0 - 2000, "", 450L));
    mix.add(new UpdateHistory.Record(false, t0 - 3000, "timeout", 16_000L));
    mix.add(new UpdateHistory.Record(true, t0 - 4000, "", 300L));
    eq("전체 5 · 성공 3 · 실패 2 · 최근 5건 중 성공 3건 (60%)", UpdateHistory.historySummary(mix),
        "historySummary joins count badges and recent success rate");
    eq("", UpdateHistory.historySummary(null), "null history -> empty summary");
    eq("", UpdateHistory.historySummary(new ArrayList<UpdateHistory.Record>()), "empty history -> empty summary");
    List<UpdateHistory.Record> withNull = new ArrayList<>();
    withNull.add(null);
    withNull.add(new UpdateHistory.Record(true, t0, "", 100L));
    withNull.add(null);
    eq("전체 1 · 성공 1 · 실패 0 · 최근 1건 중 성공 1건 (100%)", UpdateHistory.historySummary(withNull),
        "null records are skipped in historySummary");
    List<UpdateHistory.Record> six = new ArrayList<>(mix);
    six.add(new UpdateHistory.Record(true, t0 - 5000, "", 100L));
    check(UpdateHistory.historySummary(six).contains("전체 6") && !UpdateHistory.historySummary(six).contains("전체 7"),
        "historySummary counts every record inside the ten-record window");
    List<String> lines = new ArrayList<>();
    lines.add(Lang.f("update_diag_summary", UpdateHistory.historySummary(mix)));
    for (UpdateHistory.Record rec : mix) {
      lines.add("\u2022 " + UpdateHistory.line(rec, "12-29 17:40"));
    }
    String report = UpdateHistory.diagnostics(Lang.t("update_diag_title"), lines);
    check(report.contains("확인 요약: 전체 5 · 성공 3 · 실패 2 · 최근 5건 중 성공 3건 (60%)"),
        "diagnostics body carries the 확인 요약 line: " + report);
    check(report.contains("1,200 ms") && report.contains("800 ms") && report.contains("16,000 ms"),
        "diagnostics body carries each record's elapsed ms");
    check(report.contains("• 성공 · 12-29 17:40 · 1,200 ms") && report.contains("• 실패 · 12-29 17:40 · 16,000 ms — 시간 초과"),
        "diagnostics lines include elapsed ms and the classified reason");

    // source wiring: monotonic clock inside the worker + diagnostics summary + ms field
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String startCheck = methodBody(main, "private void startCheck(final boolean manual, final boolean installAfter)");
    check(startCheck.contains("final long startedNanos = System.nanoTime();")
            && startCheck.indexOf("final long startedNanos = System.nanoTime();") < startCheck.indexOf("res = AppUpdater.checkLatest(current);")
            && startCheck.contains("final long elapsedMs = UpdateHistory.elapsedSince(startedNanos, System.nanoTime());")
            && startCheck.contains("recordUpdateCheckOutcome(app, res, elapsedMs);"),
        "v0.3.4: the worker measures the check with System.nanoTime and stores the elapsed ms");
    String diag = methodBody(main, "private String buildUpdateDiagnostics()");
    check(diag.contains("String historySummary = UpdateHistory.historySummary(records);")
            && diag.contains("checkSummary.add(Lang.f(\"update_diag_summary\", historySummary));")
            && diag.contains("\\u2022 \" + UpdateHistory.line(rec, formatShortDate(rec.atMs))"),
        "v0.3.4: diagnostics adds the 확인 요약 line and per-record elapsed ms");
    String updateHistory = read("src/dev/warage/padguard/UpdateHistory.java");
    check(updateHistory.contains("public static long elapsedSince(long startNanos, long endNanos)")
            && updateHistory.contains("return Long.parseLong(token);")
            && updateHistory.contains("public static String historySummary(List<Record> history)")
            && updateHistory.contains("private static long jsonInteger(Object v)"),
        "v0.3.4: UpdateHistory exposes elapsedSince / historySummary and keeps JSON integer literals as Long");
  }

  /**
   * v0.3.4 cross-patch (PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28): download retry up
   * to 3 tries (800 / 1,600 ms), .part safe cleanup, 3-minute budget, ENOSPC stop, short read
   * retry, declared Content-Length pre-rejection, Error .part cleanup and redirect socket safety.
   */
  private static void v034DownloadRetry() throws Exception {
    Lang.setActive("ko");
    eq(180_000, AppUpdater.DOWNLOAD_TOTAL_MS, "DOWNLOAD_TOTAL_MS is 3 minutes");
    eq(3, AppUpdater.DOWNLOAD_MAX_TRIES, "DOWNLOAD_MAX_TRIES is 3");
    eq(800L, AppUpdater.DOWNLOAD_RETRY_BASE_MS, "DOWNLOAD_RETRY_BASE_MS is 800 ms");
    eq(0L, AppUpdater.downloadRetryPauseMs(0), "attempt 0 -> no pause");
    eq(800L, AppUpdater.downloadRetryPauseMs(1), "after failed try 1 -> 800 ms");
    eq(1_600L, AppUpdater.downloadRetryPauseMs(2), "after failed try 2 -> 1,600 ms");
    eq(2_400L, AppUpdater.downloadRetryPauseMs(3), "after failed try 3 -> 2,400 ms");
    eq(60_000L, AppUpdater.downloadRetryPauseMs(100), "pause clamps at 60 s");
    check(AppUpdater.isSpaceFailure("ENOSPC") && AppUpdater.isSpaceFailure("write failed: No space left on device")
            && AppUpdater.isSpaceFailure("space: full") && AppUpdater.isSpaceFailure("space")
            && !AppUpdater.isSpaceFailure("timeout") && !AppUpdater.isSpaceFailure(null),
        "isSpaceFailure recognises ENOSPC / No space left on device only");
    check(AppUpdater.isRetryableDownloadError("short read 7/10")
            && AppUpdater.isRetryableDownloadError("Read timed out")
            && AppUpdater.isRetryableDownloadError("download stalled")
            && AppUpdater.isRetryableDownloadError("Connection reset")
            && AppUpdater.isRetryableDownloadError("HTTP 503")
            && AppUpdater.isRetryableDownloadError("HTTP 408")
            && AppUpdater.isRetryableDownloadError("HTTP 429"),
        "network errors, 5xx/408/429, short reads, stalled streams and timeouts are retried");
    check(!AppUpdater.isRetryableDownloadError("HTTP 404") && !AppUpdater.isRetryableDownloadError("HTTP 403")
            && !AppUpdater.isRetryableDownloadError("SHA-256 mismatch")
            && !AppUpdater.isRetryableDownloadError("APK size mismatch")
            && !AppUpdater.isRetryableDownloadError("blocked redirect")
            && !AppUpdater.isRetryableDownloadError("disallowed download url")
            && !AppUpdater.isRetryableDownloadError("APK is larger than 64 MB")
            && !AppUpdater.isRetryableDownloadError("No space left on device")
            && !AppUpdater.isRetryableDownloadError("unsafe part file")
            && !AppUpdater.isRetryableDownloadError("") && !AppUpdater.isRetryableDownloadError(null),
        "4xx (not 408/429), digest/size mismatches, policy refusals and ENOSPC are final");
    long start = 1_000_000_000L;
    eq(start + 180_000_000_000L, AppUpdater.downloadDeadline(start), "downloadDeadline adds 3 min in nanos");
    eq(Long.MAX_VALUE, AppUpdater.downloadDeadline(Long.MAX_VALUE - 5L), "downloadDeadline clamps overflow");
    check(AppUpdater.isSafeApkName("PadGuard-0.3.4.apk") && AppUpdater.isSafeApkName("PadGuard-unknown.apk")
            && !AppUpdater.isSafeApkName("PadGuard-.apk") && !AppUpdater.isSafeApkName("Other-0.3.4.apk")
            && !AppUpdater.isSafeApkName("PadGuard-../x.apk") && !AppUpdater.isSafeApkName("PadGuard-x/y.apk")
            && !AppUpdater.isSafeApkName(null),
        "isSafeApkName accepts only plain PadGuard-*.apk names");

    final byte[] newBytes = "NEW-APK".getBytes(StandardCharsets.UTF_8);
    final String newSha = AppUpdater.sha256Hex(newBytes);
    final String otherSha = AppUpdater.sha256Hex("OTHER".getBytes(StandardCharsets.UTF_8));
    File root = new File(System.getProperty("java.io.tmpdir"), "padguard-v034-retry-" + System.nanoTime());
    check(root.mkdirs() || root.isDirectory(), "v0.3.4 retry scratch dir");

    // ---- short read detection on one attempt (declared Content-Length > body)
    File dstShort = new File(root, "PadGuard-0.3.4.apk");
    writeText(dstShort, "OLD-VERIFIED");
    boolean shortRead = false;
    try {
      AppUpdater.downloadToFile(
          new LengthHttp(200, new ByteArrayInputStream(newBytes), "10"), dstShort, null, 0, null);
    } catch (IOException e) {
      shortRead = e.getMessage() != null && e.getMessage().equals("short read 7/10");
    }
    check(shortRead && "OLD-VERIFIED".equals(readText(dstShort))
            && !new File(dstShort.getAbsolutePath() + ".part").exists(),
        "a body cut short of Content-Length fails with short read N/M, removes .part and keeps the old APK");

    // ---- declared Content-Length over 64 MB is refused before reading a byte
    boolean hugeCl = false;
    try {
      AppUpdater.downloadToFile(
          new LengthHttp(200, new ByteArrayInputStream(newBytes), String.valueOf(AppUpdater.MAX_APK_BYTES + 1)),
          dstShort, null, 0, null);
    } catch (IOException e) {
      hugeCl = e.getMessage() != null && e.getMessage().contains("64 MB");
    }
    check(hugeCl && "OLD-VERIFIED".equals(readText(dstShort)),
        "a declared Content-Length over 64 MB is refused before writing anything");

    // ---- Error (OOM) while reading: finally still removes the .part and keeps the old APK
    writeText(dstShort, "OLD-VERIFIED");
    InputStream boom =
        new InputStream() {
          int n = 0;
          @Override public int read() {
            if (n++ < 2) return 'A';
            throw new OutOfMemoryError("boom");
          }
          @Override public int read(byte[] b, int off, int len) {
            if (n == 0) {
              n = 2;
              b[off] = 'A';
              b[off + 1] = 'B';
              return 2;
            }
            throw new OutOfMemoryError("boom");
          }
        };
    boolean oom = false;
    try {
      AppUpdater.downloadToFile(new LengthHttp(200, boom, "7"), dstShort, null, 0, null);
    } catch (OutOfMemoryError e) {
      oom = true;
    }
    check(oom && "OLD-VERIFIED".equals(readText(dstShort))
            && !new File(dstShort.getAbsolutePath() + ".part").exists(),
        "v0.3.4: an Error (OOM) after a partial write still removes .part and keeps the old APK");

    // ---- a planted non-empty directory at .part is refused and never deleted (regular files only)
    File dstDir = new File(root, "PadGuard-0.3.4-dir.apk");
    File partDir = new File(dstDir.getAbsolutePath() + ".part");
    check(partDir.mkdirs() && new File(partDir, "keep.txt").createNewFile(), "fixture: non-empty .part directory");
    boolean unsafeDir = false;
    try {
      AppUpdater.downloadToFile(
          new LengthHttp(200, new ByteArrayInputStream(newBytes), "7"), dstDir, newSha, 7, null);
    } catch (IOException e) {
      unsafeDir = e.getMessage() != null && e.getMessage().contains("unsafe part file");
    }
    check(unsafeDir && partDir.isDirectory() && new File(partDir, "keep.txt").isFile() && !dstDir.exists(),
        "deletePart touches only regular files: a planted non-empty directory at .part is refused and kept");

    // ---- real local HTTP server: 503 x2 then 200 (retry), 404 (final), huge (pre-reject), ok
    final Map<String, Integer> hits = new HashMap<>();
    try (final ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      final String base = "http://127.0.0.1:" + port;
      Thread server = new Thread(new Runnable() {
        @Override
        public void run() {
          while (!ss.isClosed()) {
            try (java.net.Socket s = ss.accept()) {
              s.setSoTimeout(2000);
              java.io.BufferedReader br = new java.io.BufferedReader(
                  new java.io.InputStreamReader(s.getInputStream(), StandardCharsets.ISO_8859_1));
              String r = br.readLine();
              if (r == null) continue;
              String path = r.split(" ")[1];
              int hit;
              synchronized (hits) {
                Integer prev = hits.get(path);
                hit = prev == null ? 1 : prev + 1;
                hits.put(path, hit);
              }
              OutputStream out = s.getOutputStream();
              if (path.equals("/flaky")) {
                if (hit <= 2) {
                  out.write("HTTP/1.1 503 Service Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                      .getBytes(StandardCharsets.ISO_8859_1));
                } else {
                  out.write("HTTP/1.1 200 OK\r\nContent-Length: 7\r\nConnection: close\r\n\r\n"
                      .getBytes(StandardCharsets.ISO_8859_1));
                  out.write(newBytes);
                }
              } else if (path.equals("/ok")) {
                out.write("HTTP/1.1 200 OK\r\nContent-Length: 7\r\nConnection: close\r\n\r\n"
                    .getBytes(StandardCharsets.ISO_8859_1));
                out.write(newBytes);
              } else if (path.equals("/huge")) {
                out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + (AppUpdater.MAX_APK_BYTES + 1)
                    + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
              } else {
                out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    .getBytes(StandardCharsets.ISO_8859_1));
              }
              out.flush();
            } catch (IOException ignored) {
            }
          }
        }
      });
      server.setDaemon(true);
      server.start();

      // (1) 503, 503, 200 -> succeeds on attempt 3 with pauses 800 then 1,600 ms
      final List<Long> pauses = new ArrayList<>();
      AppUpdater.Sleeper sleeper =
          new AppUpdater.Sleeper() {
            @Override public void sleep(long ms) { pauses.add(ms); }
          };
      final List<String> events = new ArrayList<>();
      AppUpdater.ProgressListener pl =
          new AppUpdater.ProgressListener() {
            @Override public void onProgress(long done, long total) { events.add(done + "/" + total); }
          };
      File dst = new File(root, "PadGuard-0.3.4-flaky.apk");
      writeText(dst, "OLD-VERIFIED");
      AppUpdater.DownloadResult flaky =
          AppUpdater.downloadWithRetries(base + "/flaky", dst, newSha, 7, pl, 3, sleeper, null,
              AppUpdater.downloadDeadline(System.nanoTime()));
      check(flaky.ok && flaky.bytes == 7 && flaky.attempts == 3,
          "503 twice then 200 succeeds on attempt 3: " + flaky.error);
      eq(Arrays.asList(800L, 1_600L), pauses, "pauses are 800 ms then 1,600 ms");
      check("NEW-APK".equals(readText(dst)) && !new File(dst.getAbsolutePath() + ".part").exists(),
          "the verified retry replaces the old APK and leaves no .part");
      check(events.size() >= 4 && events.get(0).equals("0/-1") && events.get(1).equals("0/-1")
              && events.get(events.size() - 1).equals("7/7"),
          "each retry resets progress to 0/-1 and the last event is 7/7: " + events);

      // (2) 404 is final: one attempt, no pause, error HTTP 404, no .part
      final List<Long> pauses404 = new ArrayList<>();
      AppUpdater.Sleeper sleeper404 =
          new AppUpdater.Sleeper() {
            @Override public void sleep(long ms) { pauses404.add(ms); }
          };
      File dst404 = new File(root, "PadGuard-0.3.4-404.apk");
      AppUpdater.DownloadResult r404 =
          AppUpdater.downloadWithRetries(base + "/missing", dst404, newSha, 7, null, 3, sleeper404, null,
              AppUpdater.downloadDeadline(System.nanoTime()));
      check(!r404.ok && r404.attempts == 1 && "HTTP 404".equals(r404.error) && pauses404.isEmpty()
              && !dst404.exists() && !new File(dst404.getAbsolutePath() + ".part").exists(),
          "HTTP 404 stops after the first try with no pause: " + r404.error);

      // (3) ENOSPC from the .part opener stops at once (attempt 1, no retry, no pause)
      synchronized (hits) { hits.remove("/ok"); }
      final List<Long> pausesSpace = new ArrayList<>();
      AppUpdater.Sleeper sleeperSpace =
          new AppUpdater.Sleeper() {
            @Override public void sleep(long ms) { pausesSpace.add(ms); }
          };
      AppUpdater.PartOpener enospcOpener =
          new AppUpdater.PartOpener() {
            @Override public java.nio.channels.FileChannel open(File part) throws IOException {
              throw new IOException("write failed: No space left on device (ENOSPC)");
            }
          };
      File dstSpace = new File(root, "PadGuard-0.3.4-space.apk");
      AppUpdater.DownloadResult space =
          AppUpdater.downloadWithRetries(base + "/ok", dstSpace, newSha, 7, null, 3, sleeperSpace,
              enospcOpener, AppUpdater.downloadDeadline(System.nanoTime()));
      check(!space.ok && space.isSpace() && space.attempts == 1 && pausesSpace.isEmpty()
              && space.error.contains("ENOSPC") && !dstSpace.exists()
              && !new File(dstSpace.getAbsolutePath() + ".part").exists(),
          "ENOSPC stops immediately without a retry and leaves no .part: " + space.error);
      // the download server was contacted once for the failed ENOSPC try
      eq(1, hits.get("/ok"), "ENOSPC try was not repeated (one request)");

      // (4) declared Content-Length over 64 MB from the server is refused, not retried
      final List<Long> pausesHuge = new ArrayList<>();
      AppUpdater.Sleeper sleeperHuge =
          new AppUpdater.Sleeper() {
            @Override public void sleep(long ms) { pausesHuge.add(ms); }
          };
      File dstHuge = new File(root, "PadGuard-0.3.4-huge.apk");
      AppUpdater.DownloadResult huge =
          AppUpdater.downloadWithRetries(base + "/huge", dstHuge, newSha, 7, null, 3, sleeperHuge, null,
              AppUpdater.downloadDeadline(System.nanoTime()));
      check(!huge.ok && huge.attempts == 1 && pausesHuge.isEmpty() && huge.error.contains("64 MB")
              && !dstHuge.exists(), "a declared Content-Length over 64 MB is refused once: " + huge.error);
      eq(1, hits.get("/huge"), "the oversized response was requested once");

      // (5) a spent download budget opens no connection at all
      synchronized (hits) { hits.remove("/ok"); }
      File dstSpent = new File(root, "PadGuard-0.3.4-spent.apk");
      AppUpdater.DownloadResult spent =
          AppUpdater.downloadWithRetries(base + "/ok", dstSpent, newSha, 7, null, 3, null, null,
              System.nanoTime() - 1_000_000L);
      check(!spent.ok && spent.attempts == 1 && spent.error.contains("timeout")
              && hits.get("/ok") == null && !dstSpent.exists(),
          "a spent 3-minute budget fails with timeout and opens no connection: " + spent.error);

      // (6) public downloadVerified through the retry core (fast /ok route)
      File dstPub = new File(root, "PadGuard-0.3.4-pub.apk");
      writeText(dstPub, "OLD-VERIFIED");
      long got = AppUpdater.downloadVerified(base + "/ok", dstPub, newSha, 7, null);
      check(got == 7 && "NEW-APK".equals(readText(dstPub))
              && !new File(dstPub.getAbsolutePath() + ".part").exists(),
          "downloadVerified downloads through the retry core and verifies the SHA-256");
    }

    // ---- source contracts
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("public static final int DOWNLOAD_TOTAL_MS = 180_000;")
            && updater.contains("public static final int DOWNLOAD_MAX_TRIES = 3;")
            && updater.contains("public static final long DOWNLOAD_RETRY_BASE_MS = 800L;")
            && updater.contains("static DownloadResult downloadWithRetries(")
            && updater.contains("if (isSpaceFailure(lastError) || !isRetryableDownloadError(lastError) || attempt >= tries) {")
            && updater.contains("if (UpdateCheck.remainingMs(deadlineNanos, System.nanoTime()) <= pause) {")
            && updater.contains("private static void deletePart(File part)")
            && updater.contains("if (!stored) deletePart(part);"),
        "AppUpdater has the 3-minute / 3-try retry core, ENOSPC stop, deadline pause guard and safe .part cleanup");
    check(updater.contains("private static HttpURLConnection openFollowingRedirects(String url, long deadlineNanos)")
            && updater.contains("boolean handedOff = false;")
            && updater.contains("if (!handedOff) conn.disconnect();")
            && updater.contains("if (!stored) deletePart(part);"),
        "v0.3.4: openFollowingRedirects and openAllowedDownload disconnect on every non-return path");
    String downloadCore = methodBody(updater, "static long downloadFromConnection(\n      HttpURLConnection c,\n      File dst,\n      String expectedSha256,\n      long expectedSize,\n      ProgressListener listener,\n      long deadlineNanos,\n      PartOpener opener)");
    check(downloadCore.contains("if (expectedSize > MAX_APK_BYTES) throw new IOException(\"APK is larger than 64 MB\");")
            && downloadCore.indexOf("if (contentLength > MAX_APK_BYTES) throw new IOException(\"APK is larger than 64 MB\");")
                < downloadCore.indexOf("c.getInputStream()")
            && downloadCore.contains("throw new IOException(\"short read \" + total + \"/\" + contentLength);")
            && downloadCore.contains("if (UpdateCheck.expired(deadlineNanos, System.nanoTime())) {")
            && downloadCore.contains("finally {")
            && downloadCore.indexOf("finally {") < downloadCore.indexOf("if (!stored) deletePart(part);"),
        "downloadFromConnection pre-rejects an oversized Content-Length, reports short read, checks the deadline and cleans .part in finally");
    check(updater.contains("public static long downloadVerified("),
        "downloadVerified stays the public entry point");
    File dstClean = new File(root, "PadGuard-0.3.4-clean.apk");
    writeText(dstClean, "X");
    check(dstClean.delete() && !dstClean.exists(), "scratch file cleaned");
  }

  /** v0.3.4: UpdateCheck clock-subtraction overflow guards and nanosecond-exact expiry. */
  private static void v034UpdateCheckOverflow() throws Exception {
    final long hugeDeadline = Long.MAX_VALUE - 10L;
    final long negativeNow = Long.MIN_VALUE + 5L;
    // deadline > now, but deadline - now overflows to a negative long
    check(UpdateCheck.remainingMs(hugeDeadline, negativeNow) > 1_000_000L,
        "remainingMs treats a subtraction overflow (deadline > now) as plenty of budget");
    check(UpdateCheck.remainingMs(hugeDeadline, negativeNow) == Long.MAX_VALUE / 4,
        "remainingMs overflow fallback is Long.MAX_VALUE / 4");
    check(!UpdateCheck.expired(hugeDeadline, negativeNow),
        "expired does not report a subtraction overflow as expired");
    eq(8000, UpdateCheck.hopTimeout(8000, hugeDeadline, negativeNow),
        "hopTimeout keeps the full wait on a subtraction overflow");
    eq(8000, UpdateCheck.hopTimeout(8000, Long.MAX_VALUE, Long.MIN_VALUE),
        "hopTimeout with Long.MAX_VALUE deadline and Long.MIN_VALUE now is overflow-safe");
    check(UpdateCheck.expired(hugeDeadline, hugeDeadline - 1L) == false,
        "1 ns before the deadline is not expired (nanosecond exact)");
    check(UpdateCheck.expired(hugeDeadline, hugeDeadline), "exactly at the deadline is expired");
    check(UpdateCheck.expired(hugeDeadline, hugeDeadline + 1L), "1 ns after the deadline is expired");
    long d = 5_000_000_000L;
    eq(0L, UpdateCheck.remainingMs(d, d), "remainingMs is 0 at the deadline");
    eq(0L, UpdateCheck.remainingMs(d, d + 1L), "remainingMs never goes negative");
    eq(16_000L, UpdateCheck.remainingMs(UpdateCheck.NO_DEADLINE, negativeNow),
        "NO_DEADLINE still reports the full check budget");
    eq(0, UpdateCheck.hopTimeout(0, hugeDeadline, negativeNow), "non-positive wait stays 0");
    eq(1, UpdateCheck.hopTimeout(8000, d + 1L, d), "1 ns left rounds up to 1 ms");
    eq(0, UpdateCheck.hopTimeout(8000, d, d), "spent deadline -> 0");
    eq(0, UpdateCheck.hopTimeout(8000, d, d + 1L), "past deadline -> 0");
    eq(Integer.MAX_VALUE, UpdateCheck.hopTimeout(Integer.MAX_VALUE, Long.MAX_VALUE, Long.MIN_VALUE),
        "hopTimeout clamps a huge remaining budget to Integer.MAX_VALUE");
    String updateCheck = read("src/dev/warage/padguard/UpdateCheck.java");
    check(updateCheck.contains("if (deadlineNanos > nowNanos) return Long.MAX_VALUE / 4;")
            && updateCheck.contains("return !(deadlineNanos > nowNanos);")
            && updateCheck.contains("if (deadlineNanos > nowNanos) {\n        leftMs = Long.MAX_VALUE / 1_000_000L;")
            && updateCheck.contains("public static int hopTimeout(int wait, long deadlineNanos, long nowNanos)"),
        "UpdateCheck source carries the v0.3.4 overflow guards for remainingMs / hopTimeout / expired");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(!main.contains("setRenderEffect") && !main.contains("RenderEffect.createBlurEffect"),
        "zero frost blur stays intact after v0.3.4");
    eq(4, count(read("AndroidManifest.xml"), "<uses-permission "), "manifest still exactly three permissions");
    check(!read("AndroidManifest.xml").contains("<receiver"), "no receiver added in v0.3.4");
  }

  /**
   * v0.3.4 live verification (2026-12-29, real GitHub responses): 0.3.3 -> v0.3.4 (790 ms inside
   * the 16 s check budget), 0.3.4 up to date, the real signed 302 Location (953 chars) passing
   * the download policy, the retry-core downloadVerified following that 302 (712,676 bytes in
   * 349 ms, SHA-256 / .sha256 / API digest agreement), the elapsed-ms history lines and the
   * diagnostics 확인 요약 line on live-shaped records.
   */
  private static void v034Live() throws Exception {
    Lang.setActive("ko");
    check(LIVE_LOCATION_034.length() == 953, "v0.3.4 live 302 Location is 953 chars");
    check(LIVE_LOCATION_034.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_034.contains("PadGuard-0.3.4.apk")
            && LIVE_LOCATION_034.contains("response-content-disposition=attachment"),
        "v0.3.4 live Location points at the signed release-assets host for PadGuard-0.3.4.apk");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_034),
        "v0.3.4: the live signed 302 Location passes isAllowedDownloadUrl");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_033),
        "the real signed v0.3.3 Location (945 chars) still passes");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.3.4/PadGuard-0.3.4.apk",
        AppUpdater.fallbackRelease("v0.3.4").apkUrl,
        "fallbackRelease(v0.3.4) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.4.md");
    check(notes.contains("953자") && notes.contains("LIVE_LOCATION_034")
            && notes.contains("712,676") && notes.contains("790 ms") && notes.contains("349 ms")
            && notes.contains("50c0e7f95bf02118528b73474250b1c59ca319d9e52101f822b190850fbbef68"),
        "v0.3.4 release notes record the measured 953-char live Location, fixture, size, elapsed ms and digest");
    check(AppUpdater.DOWNLOAD_TOTAL_MS == 180_000 && AppUpdater.DOWNLOAD_MAX_TRIES == 3
            && AppUpdater.downloadRetryPauseMs(1) == 800L && AppUpdater.downloadRetryPauseMs(2) == 1_600L
            && AppUpdater.isRetryableDownloadError("short read 7/10")
            && !AppUpdater.isSpaceFailure("") && AppUpdater.isSpaceFailure("No space left on device (ENOSPC)"),
        "the live download ran through the 3-try / 3-minute retry core (712,676 bytes in 349 ms measured)");
    long now = 1_798_545_000_000L;
    String h = UpdateHistory.append("", false, now - 3000, "timeout", 16_000L);
    h = UpdateHistory.append(h, true, now - 2000, "", 790L);
    h = UpdateHistory.append(h, false, now - 1000, "HTTP 403 / timeout", 16_000L);
    h = UpdateHistory.append(h, true, now, "", 799L);
    List<UpdateHistory.Record> live = UpdateHistory.parse(h);
    eq(4, live.size(), "live-shaped history keeps four records with ms");
    eq("전체 4 · 성공 2 · 실패 2 · 최근 4건 중 성공 2건 (50%)", UpdateHistory.historySummary(live),
        "live historySummary joins badges and success rate");
    eq("성공 · 12-29 21:20 · 799 ms", UpdateHistory.line(live.get(0), "12-29 21:20"),
        "live success line carries elapsed ms");
    eq("실패 · 12-29 21:20 · 16,000 ms — HTTP 403 (한도 초과·접근 거부)",
        UpdateHistory.line(live.get(1), "12-29 21:20"),
        "live HTTP 403 / timeout line carries elapsed ms and the HTTP 403 reason");
    List<String> lines = new ArrayList<>();
    lines.add(Lang.f("update_diag_summary", UpdateHistory.historySummary(live)));
    for (UpdateHistory.Record rec : live) lines.add("\u2022 " + UpdateHistory.line(rec, "12-29 21:20"));
    String report = UpdateHistory.diagnostics(Lang.t("update_diag_title"), lines);
    check(report.contains("확인 요약: 전체 4 · 성공 2 · 실패 2 · 최근 4건 중 성공 2건 (50%)")
            && report.contains("799 ms") && report.contains("16,000 ms"),
        "live diagnostics body carries 확인 요약 and per-record elapsed ms");
    eq(0L, UpdateHistory.parse("[{\"ok\":true,\"at\":" + now + ",\"ms\":1.9}]").get(0).elapsedMs,
        "live ms 1.9 is refused");
    eq(1_200L, UpdateHistory.parse("[{\"ok\":true,\"at\":" + now + ",\"ms\":1200}]").get(0).elapsedMs,
        "live ms 1200 is accepted");
    check(UpdateCheck.TOTAL_MS == 16000
            && UpdateCheck.remainingMs(Long.MAX_VALUE - 10L, Long.MIN_VALUE + 5L) > 0L
            && !UpdateCheck.expired(Long.MAX_VALUE - 10L, Long.MIN_VALUE + 5L)
            && !UpdateCheck.expired(1000L, 999L) && UpdateCheck.expired(1000L, 1000L),
        "UpdateCheck stays overflow-safe and nanosecond exact (live check ran in 790 ms)");
  }

  /**
   * v0.3.3 live verification (2026-12-29, real GitHub responses): 0.3.2 -> v0.3.3 (799 ms inside
   * the 16 s budget), 0.3.3 up to date, the real signed 302 Location (945 chars) passing the
   * download policy, APK / .sha256 / API digest agreement (704,484 bytes) through reconcileSha
   * and the five-record chip / summary helpers on live-shaped results.
   */
  private static void v033Live() throws Exception {
    Lang.setActive("ko");
    check(LIVE_LOCATION_033.length() == 945, "v0.3.3 live 302 Location is 945 chars");
    check(LIVE_LOCATION_033.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_033.contains("PadGuard-0.3.3.apk")
            && LIVE_LOCATION_033.contains("response-content-disposition=attachment"),
        "v0.3.3 live Location points at the signed release-assets host for PadGuard-0.3.3.apk");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_033),
        "v0.3.3: the live signed 302 Location passes isAllowedDownloadUrl");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_032),
        "the real signed v0.3.2 Location (945 chars) still passes");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.3.3/PadGuard-0.3.3.apk",
        AppUpdater.fallbackRelease("v0.3.3").apkUrl,
        "fallbackRelease(v0.3.3) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.3.md");
    check(notes.contains("945자") && notes.contains("LIVE_LOCATION_033")
            && notes.contains("704,484") && notes.contains("799 ms")
            && notes.contains("a7fc41a1cf5ec0c497a3a64a99cbca8b0e9dc9a0776181536f0b784dac9aa365"),
        "v0.3.3 release notes record the measured 945-char live Location, fixture, size, elapsed ms and digest");
    long now = 1_798_545_000_000L;
    String h = UpdateHistory.append("", false, now - 40000, "HTTP 403 / timeout");
    h = UpdateHistory.append(h, true, now - 30000, "");
    h = UpdateHistory.append(h, false, now - 20000, "timeout");
    h = UpdateHistory.append(h, true, now - 10000, "");
    h = UpdateHistory.append(h, true, now, "");
    List<UpdateHistory.Record> live = UpdateHistory.parse(h);
    eq(5, live.size(), "live-shaped history keeps all five records");
    eq("전체 5", UpdateHistory.chipLabel(UpdateHistory.FILTER_ALL, live), "live chip 전체 5");
    eq("성공 3", UpdateHistory.chipLabel(UpdateHistory.FILTER_SUCCESS, live), "live chip 성공 3");
    eq("실패 2", UpdateHistory.chipLabel(UpdateHistory.FILTER_FAILURE, live), "live chip 실패 2");
    eq("최근 5건 중 성공 3건 (60%)", UpdateHistory.summaryLine(live), "live summary 최근 5건 중 성공 3건 (60%)");
    eq("update_reason_http_403", UpdateHistory.failureReasonKey("HTTP 403 / timeout"),
        "the live budget-cut error HTTP 403 / timeout classifies as HTTP 403");
    eq("update_next_http_403", UpdateHistory.nextActionKey("HTTP 403 / timeout"),
        "the live HTTP 403 / timeout error maps to the HTTP 403 next step");
    eq("update_next_timeout", UpdateHistory.nextActionKey(UpdateHistory.newestFailure(live).error),
        "the newest failed live record (timeout) maps to the timeout next step");
    check(UpdateCheck.TOTAL_MS == 16000, "the live check ran inside the 16 s budget (799 ms measured)");
  }

  /**
   * v0.3.5 (PadCTS v1.3.11/v1.3.12 · NextStop v0.1.31 cross-patch): token masking (idempotent,
   * clean → mask → clip), full failure detail (JSON "detail", 400 chars, 8,192 raw cap), the
   * failure-detail dialog helpers, the timeout budget label and the diagnostics share template.
   */
  private static void v035DetailMask() throws Exception {
    Lang.setActive("ko");
    long t0 = 1_798_560_000_000L;
    eq(400, UpdateHistory.MAX_DETAIL_CHARS, "MAX_DETAIL_CHARS is 400");
    eq(16384, UpdateHistory.MAX_RAW_CHARS, "MAX_RAW_CHARS is 8,192 (five worst-case detail records)");

    // GitHub tokens / auth headers / bearer / URL userinfo / secret query params are masked
    eq("token ghp_*** leaked", UpdateHistory.maskTokens("token ghp_abcdefgh12345678 leaked"), "ghp_ token masked");
    check(UpdateHistory.maskTokens("github_pat_11ABCDEFG0123456789").equals("github_pat_***")
            && UpdateHistory.maskTokens("gho_abc12345678").equals("gho_***")
            && UpdateHistory.maskTokens("ghs_abc12345678").equals("ghs_***"),
        "github_pat_ / gho_ / ghs_ prefixes masked");
    check(UpdateHistory.maskTokens("Authorization: Bearer abcdef123456").equals("Authorization: Bearer ***")
            && UpdateHistory.maskTokens("authorization=token abcdef123456").equals("authorization=*** ***")
            && UpdateHistory.maskTokens("X-Api-Key: secretvalue123").equals("X-Api-Key: ***")
            && UpdateHistory.maskTokens("proxy-authorization: Basic dXNlcjpwYXNz").equals("proxy-authorization: Basic ***"),
        "Authorization / X-Api-Key / proxy-authorization header values masked");
    eq("Bearer ***", UpdateHistory.maskTokens("Bearer abcdefgh12345678"), "bare Bearer token masked");
    eq("https://***@host/x", UpdateHistory.maskTokens("https://user:pass@host/x"), "URL user:pass masked");
    eq("GET https://host/a?token=***&sp=r&sv=2018-11-09&sig=***&se=2026",
        UpdateHistory.maskTokens("GET https://host/a?token=abc&sp=r&sv=2018-11-09&sig=abcdef&se=2026"),
        "secret query params masked, non-secret sp/sv/se stay readable");
    check(UpdateHistory.maskTokens("X-Amz-Signature=abcd&X-Amz-Credential=xyz&key=123&api_key=456&password=pw")
            .equals("X-Amz-Signature=***&X-Amz-Credential=***&key=***&api_key=***&password=***"),
        "X-Amz / key / api_key / password params masked");
    check(UpdateHistory.maskTokens(null).equals("") && UpdateHistory.maskTokens("").equals(""),
        "null/empty mask stays empty");
    // idempotent: masking twice changes nothing more
    String[] samples = {
      "ghp_abcdefgh12345678", "Authorization: Bearer abcdef123456", "Bearer abcdefgh12345678",
      "https://user:pass@host/x?token=abc&sp=r", "X-Api-Key: secretvalue123&sig=abcd1234",
      "plain error HTTP 403 (한도 초과·접근 거부)", "ghp_***"
    };
    for (String s : samples) {
      String once = UpdateHistory.maskTokens(s);
      eq(once, UpdateHistory.maskTokens(once), "maskTokens is idempotent: " + s);
    }
    // clean → mask → clip: sanitizeError clips to 120 after masking, sanitizeDetail to 400
    eq(120, UpdateHistory.sanitizeError(rep('a', 500)).length(), "sanitizeError clips 500 chars to 120");
    eq(400, UpdateHistory.sanitizeDetail(rep('a', 500)).length(), "sanitizeDetail clips 500 chars to 400");
    check(UpdateHistory.sanitizeError("\u001B[31mghp_abcdefgh12345678\u001B[0m").equals("ghp_***"),
        "ANSI + token: cleaned then masked");
    String clipped = UpdateHistory.sanitizeDetail("prefix " + "ghp_" + rep('y', 500));
    check(clipped.contains("ghp_***") && !clipped.contains("yyyyyyyy") && clipped.length() <= 400,
        "masking happens before the 400 clip (a long token can never leak a raw half)");

    // Record detail round-trips as JSON "detail" (only when it adds something over the error)
    String raw = UpdateHistory.append("", false, t0, "HTTP 403", 800L);
    check(raw.contains("\"error\":\"HTTP 403\"") && !raw.contains("\"detail\""),
        "detail equal to the error is not stored twice: " + raw);
    String longErr = rep('e', 200);
    String raw2 = UpdateHistory.append("", false, t0, longErr, 1_500L);
    check(raw2.contains("\"detail\":\""), "full detail is stored when longer than the 120-char error");
    List<UpdateHistory.Record> recs = UpdateHistory.parse(raw2);
    eq(1, recs.size(), "detail record parses");
    eq(120, recs.get(0).error.length(), "card error stays clipped to 120");
    eq(200, recs.get(0).detail.length(), "detail keeps 200 chars");
    eq(1_500L, recs.get(0).elapsedMs, "elapsed ms survives with detail");
    List<UpdateHistory.Record> old = UpdateHistory.parse("[{\"ok\":false,\"at\":" + t0 + ",\"error\":\"timeout\"}]");
    eq("timeout", old.get(0).detail, "old record detail falls back to the error");
    List<UpdateHistory.Record> tampered = UpdateHistory.parse(
        "[{\"ok\":false,\"at\":" + t0 + ",\"error\":\"HTTP 403\",\"detail\":\"ghp_abcdefgh12345678 " + rep('z', 600) + "\"}]");
    eq(1, tampered.size(), "tampered detail record still parses");
    check(!tampered.get(0).detail.contains("abcdefgh") && tampered.get(0).detail.contains("ghp_***")
            && tampered.get(0).detail.length() <= 400,
        "stored detail is masked and clipped to 400 on read");
    List<UpdateHistory.Record> okRec = UpdateHistory.parse(
        "[{\"ok\":true,\"at\":" + t0 + ",\"error\":\"\",\"detail\":\"ghp_abcdefgh12345678\"}]");
    check(okRec.get(0).detail.isEmpty(), "success records carry no detail");

    // six worst-case records still round-trip under MAX_RAW_CHARS (16,384)
    String big = "";
    String hostile = "error \"q\" \\ " + rep('w', 380);
    for (int i = 0; i < 6; i++) big = UpdateHistory.append(big, false, t0 + i * 1000L, hostile, 100L + i);
    check(big.length() <= UpdateHistory.MAX_RAW_CHARS,
        "six worst-case quoted records stay under 16,384 chars: " + big.length());
    eq(6, UpdateHistory.parse(big).size(), "six worst-case records parse back");

    // failure-detail dialog helpers
    UpdateHistory.Record f403 = new UpdateHistory.Record(false, t0, "HTTP 403", 1_200L);
    eq("확인 실패 상세 · HTTP 403 (한도 초과·접근 거부)", UpdateHistory.detailTitle(f403),
        "detailTitle names the classification");
    eq("확인 실패 상세", UpdateHistory.detailTitle(new UpdateHistory.Record(false, t0, "weird custom failure", 0L)),
        "detailTitle plain for unclassified");
    eq("확인 실패 상세", UpdateHistory.detailTitle(null), "detailTitle null -> plain");
    eq("확인 실패 상세", UpdateHistory.detailTitle(new UpdateHistory.Record(true, t0, "")), "detailTitle success -> plain");
    String msg = UpdateHistory.detailMessage(f403, "12-29 21:20");
    check(msg.contains("시각 · 12-29 21:20 · 1,200 ms") && msg.contains("결과 · 실패")
            && msg.contains("오류 사유\nHTTP 403")
            && msg.contains("다음 행동") && msg.contains("GitHub 요청 한도일 수 있어요"),
        "detailMessage shows time · elapsed ms, result, reason and next step: " + msg);
    String classifiedMsg = UpdateHistory.detailMessage(
        new UpdateHistory.Record(false, t0, "HTTP 403", 1_200L, "HTTP 403 (한도 초과·접근 거부) full detail"), "12-29 21:20");
    check(classifiedMsg.contains("오류 사유\nHTTP 403 (한도 초과·접근 거부) full detail"),
        "detailMessage shows the full stored detail when present: " + classifiedMsg);
    UpdateHistory.Record fOffline =
        new UpdateHistory.Record(false, t0, "UnknownHostException: unable to resolve host", 0L);
    String offlineMsg = UpdateHistory.detailMessage(fOffline, "12-29 21:20");
    check(offlineMsg.contains("시각 · 12-29 21:20\n") && !offlineMsg.contains(" ms") && offlineMsg.contains("다음 행동")
            && offlineMsg.contains("인터넷 연결"),
        "detailMessage without elapsed ms shows time only and the offline next step: " + offlineMsg);
    String noReasonMsg = UpdateHistory.detailMessage(new UpdateHistory.Record(false, t0, ""), "");
    check(noReasonMsg.contains("알 수 없음") && noReasonMsg.contains("기록된 사유가 없습니다")
            && noReasonMsg.contains("다음 행동") && noReasonMsg.contains(Lang.t("update_next_other")),
        "detailMessage handles a missing time and empty reason with the other-class next step: " + noReasonMsg);
    eq("", UpdateHistory.detailMessage(null, "12-29 21:20"), "detailMessage null -> empty");
    check(UpdateHistory.detailA11y(f403, "12-29 21:20").contains("탭하여 오류 사유와 다음 행동을 자세히 봅니다")
            && UpdateHistory.detailA11y(new UpdateHistory.Record(false, t0, "weird custom failure"), "12-29 21:20")
                .contains("탭하여 오류 사유와 다음 행동을 자세히 봅니다")
            && UpdateHistory.detailA11y(new UpdateHistory.Record(true, t0, ""), "12-29 21:20")
                .equals("성공 · 12-29 21:20")
            && UpdateHistory.detailA11y(null, "12-29 21:20").isEmpty(),
        "detailA11y adds the TalkBack hint to failed rows only");
    eq("닫기", UpdateHistory.detailCloseLabel(), "ko detail close label");
    eq("복사", UpdateHistory.detailCopyLabel(), "ko detail copy label");
    UpdateHistory.Record secret = new UpdateHistory.Record(false, t0,
        "HTTP 403 token ghp_abcdefgh12345678 Authorization: Bearer abcdef123456", 10L);
    String secretMsg = UpdateHistory.detailMessage(secret, "12-29 21:20");
    check(!secretMsg.contains("abcdefgh") && !secretMsg.contains("abcdef123") && secretMsg.contains("ghp_***")
            && secretMsg.contains("Bearer ***"),
        "detailMessage never shows a raw token: " + secretMsg);

    // timeout budget label (6 languages)
    eq("시간 초과 (16초 예산)", UpdateHistory.reasonLabel("Read timed out"),
        "ko timeout reason names the 16 s budget");
    eq(Lang.f("update_reason_timeout_budget", UpdateCheck.TOTAL_MS / 1000), UpdateHistory.timeoutBudgetLabel(),
        "timeoutBudgetLabel formats TOTAL_MS / 1000");
    eq("실패 · 12-29 21:20 · 16,000 ms — 시간 초과 (16초 예산)",
        UpdateHistory.line(new UpdateHistory.Record(false, t0, "timeout", 16_000L), "12-29 21:20"),
        "timeout history line carries the budget label");
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      check(UpdateHistory.timeoutBudgetLabel().contains("16") && !UpdateHistory.timeoutBudgetLabel().contains("%1$"),
          code + " timeout budget label carries 16: " + UpdateHistory.timeoutBudgetLabel());
      for (String k : new String[] {
          "update_reason_timeout_budget", "update_detail_title_fail", "update_detail_title_plain",
          "update_detail_time", "update_detail_result", "update_detail_reason", "update_detail_no_reason",
          "update_detail_unknown_time", "update_detail_open_a11y", "update_detail_open_a11y_next",
          "update_detail_close", "update_detail_copy_btn", "update_detail_copied_toast",
          "update_download_retry", "update_download_cancel_btn", "update_download_canceling",
          "update_download_canceled", "update_download_space", "update_diag_subject", "update_diag_header",
          "update_filter_state", "share_no_app_copied"}) {
        String v = Lang.t(code, k);
        check(Lang.hasKey(k) && !v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      String retry = Lang.f("update_download_retry", 1, 2);
      check(retry.contains("1/2") && !retry.contains("%1$") && !retry.contains("%2$"),
          code + " retry label carries 1/2: " + retry);
      String subj = UpdateHistory.diagShareSubject("0.3.5");
      check(subj.contains("PadGuard") && subj.contains("0.3.5") && !subj.contains("%1$"),
          code + " share subject carries PadGuard v0.3.5: " + subj);
    }
    Lang.setActive("ko");

    // diagnostics share template: subject, header, filter state line
    List<UpdateHistory.Record> hist = new ArrayList<>();
    hist.add(new UpdateHistory.Record(true, t0, "", 799L));
    hist.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403", 800L));
    hist.add(new UpdateHistory.Record(true, t0 - 2000, "", 450L));
    hist.add(new UpdateHistory.Record(false, t0 - 3000, "timeout", 16_000L));
    hist.add(new UpdateHistory.Record(true, t0 - 4000, "", 300L));
    eq("PadGuard v0.3.5 진단", UpdateHistory.diagShareSubject("0.3.5"), "ko share subject");
    eq("PadGuard v0.3.5 진단", UpdateHistory.diagShareSubject("v0.3.5"), "a leading v is dropped (no vv0.3.5)");
    eq("PadGuard v? 진단", UpdateHistory.diagShareSubject(""), "empty version becomes ?");
    eq("PadGuard v? 진단", UpdateHistory.diagShareSubject(null), "null version becomes ?");
    eq("PadGuard v123456789012345678901234 진단", UpdateHistory.diagShareSubject("123456789012345678901234"),
        "24-char version kept");
    check(UpdateHistory.diagShareSubject("123456789012345678901234567890").equals(
            UpdateHistory.diagShareSubject("12345678901234567890123")),
        "version is bounded (30 chars clip to 23 + ellipsis)");
    eq("필터 선택: 성공 3", UpdateHistory.filterStateLine(UpdateHistory.FILTER_SUCCESS, hist),
        "filter state line carries the selected chip count");
    eq("필터 선택: 전체 5", UpdateHistory.filterStateLine("bogus", hist), "unknown filter falls back to 전체");
    eq("", UpdateHistory.filterStateLine(UpdateHistory.FILTER_ALL, new ArrayList<UpdateHistory.Record>()),
        "empty history -> no filter state line");
    eq("", UpdateHistory.filterStateLine(UpdateHistory.FILTER_ALL, null), "null history -> no filter state line");
    List<String> dlines = new ArrayList<>();
    dlines.add(Lang.f("update_diag_summary", UpdateHistory.historySummary(hist)));
    for (UpdateHistory.Record rec : hist) dlines.add("\u2022 " + UpdateHistory.line(rec, "12-29 21:20"));
    String report = UpdateHistory.diagnostics(Lang.t("update_diag_title"), dlines);
    String body = UpdateHistory.diagShareBody("0.3.5", report, UpdateHistory.FILTER_FAILURE, hist);
    check(body.startsWith("PadGuard v0.3.5 업데이트 진단 · 필터 선택: 실패 2 · 최근 5건 중 성공 3건 (60%)\n확인 실패 분류: HTTP 403 1 · HTTP 5xx 0 · 시간 초과 1 · 오프라인 0 · TLS 0 · 그 밖의 실패 0\n\n")
            && body.contains("PadGuard 업데이트 진단")
            && body.contains("• 실패 · 12-29 21:20 · 16,000 ms — 시간 초과 (16초 예산)"),
        "share body header carries version, selected filter and success rate above the report: " + body);
    eq("", UpdateHistory.diagShareBody("0.3.5", "", UpdateHistory.FILTER_ALL, hist),
        "empty report -> empty share body");
    eq("", UpdateHistory.diagShareBody("0.3.5", null, UpdateHistory.FILTER_ALL, hist),
        "null report -> empty share body");
    String bodyNoHist =
        UpdateHistory.diagShareBody("0.3.5", report, UpdateHistory.FILTER_ALL, new ArrayList<UpdateHistory.Record>());
    check(bodyNoHist.startsWith("PadGuard v0.3.5 업데이트 진단\n\n"),
        "share body without records has just the header: " + bodyNoHist);
  }

  /**
   * v0.3.5 cross-patch (PadCTS v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29): download retry
   * progress ("다시 시도 1/2") and a user cancel — the worker is interrupted, an interrupted try
   * is never repeated, a cancel before the worker starts is honoured, and the .part cleanup
   * still deletes only a regular file.
   */
  private static void v035RetryCancel() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.isInterruptError("interrupted") && AppUpdater.isInterruptError("java.io.IOException: Interrupted")
            && !AppUpdater.isInterruptError("timeout") && !AppUpdater.isInterruptError(null)
            && !AppUpdater.isRetryableDownloadError("interrupted")
            && !AppUpdater.isRetryableDownloadError("interrupted by user"),
        "isInterruptError recognises a cancel and an interrupted try is never retried");
    final byte[] newBytes = "NEW-APK".getBytes(StandardCharsets.UTF_8);
    final String newSha = AppUpdater.sha256Hex(newBytes);
    File root = new File(System.getProperty("java.io.tmpdir"), "padguard-v035-cancel-" + System.nanoTime());
    check(root.mkdirs() || root.isDirectory(), "v0.3.5 cancel scratch dir");

    // local HTTP server: /flaky 503, 503, 200; /ok 200
    final Map<String, Integer> hits = new HashMap<>();
    try (final ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      final String base = "http://127.0.0.1:" + port;
      Thread server = new Thread(new Runnable() {
        @Override
        public void run() {
          while (!ss.isClosed()) {
            try (java.net.Socket s = ss.accept()) {
              s.setSoTimeout(2000);
              java.io.BufferedReader br = new java.io.BufferedReader(
                  new java.io.InputStreamReader(s.getInputStream(), StandardCharsets.ISO_8859_1));
              String r = br.readLine();
              if (r == null) continue;
              String path = r.split(" ")[1];
              int hit;
              synchronized (hits) {
                Integer prev = hits.get(path);
                hit = prev == null ? 1 : prev + 1;
                hits.put(path, hit);
              }
              OutputStream out = s.getOutputStream();
              if (path.equals("/flaky") && hit <= 2) {
                out.write("HTTP/1.1 503 Service Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    .getBytes(StandardCharsets.ISO_8859_1));
              } else {
                out.write("HTTP/1.1 200 OK\r\nContent-Length: 7\r\nConnection: close\r\n\r\n"
                    .getBytes(StandardCharsets.ISO_8859_1));
                out.write(newBytes);
              }
              out.flush();
            } catch (IOException ignored) {
            }
          }
        }
      });
      server.setDaemon(true);
      server.start();

      // (1) retry listener receives (1,2) then (2,2) before each pause, download succeeds on try 3
      final List<String> retries = new ArrayList<>();
      final List<Long> pauses = new ArrayList<>();
      AppUpdater.RetryListener rl = new AppUpdater.RetryListener() {
        @Override public void onRetry(int retry, int totalRetries) {
          retries.add(retry + "/" + totalRetries);
        }
      };
      AppUpdater.Sleeper sleeper = new AppUpdater.Sleeper() {
        @Override public void sleep(long ms) { pauses.add(ms); }
      };
      File dst = new File(root, "PadGuard-0.3.5-flaky.apk");
      writeText(dst, "OLD-VERIFIED");
      AppUpdater.DownloadResult flaky =
          AppUpdater.downloadWithRetries(base + "/flaky", dst, newSha, 7, null, rl, 3, sleeper, null,
              AppUpdater.downloadDeadline(System.nanoTime()));
      check(flaky.ok && flaky.attempts == 3 && !flaky.isCancelled(), "503 twice then 200 succeeds on try 3");
      eq(Arrays.asList("1/2", "2/2"), retries, "retry listener gets 다시 시도 1/2 then 2/2");
      eq(Arrays.asList(800L, 1_600L), pauses, "retry pauses stay 800 then 1,600 ms");
      eq("다시 시도 1/2 — 연결이 끊겨 다시 내려받는 중…", Lang.f("update_download_retry", 1, 2),
          "ko retry label reads 다시 시도 1/2");
      // a throwing listener never affects the download
      AppUpdater.RetryListener angry = new AppUpdater.RetryListener() {
        @Override public void onRetry(int retry, int totalRetries) { throw new RuntimeException("boom"); }
      };
      synchronized (hits) { hits.remove("/flaky"); }
      File dst2 = new File(root, "PadGuard-0.3.5-flaky2.apk");
      AppUpdater.DownloadResult flaky2 =
          AppUpdater.downloadWithRetries(base + "/flaky", dst2, newSha, 7, null, angry, 3, sleeper, null,
              AppUpdater.downloadDeadline(System.nanoTime()));
      check(flaky2.ok && flaky2.attempts == 3, "a listener that throws never breaks the retry download");

      // (2) [다운로드 취소] during the retry pause: InterruptedException -> interrupted, not retried
      synchronized (hits) { hits.remove("/flaky"); }
      final List<Long> pausesCancel = new ArrayList<>();
      AppUpdater.Sleeper cancellingSleeper = new AppUpdater.Sleeper() {
        @Override public void sleep(long ms) throws InterruptedException {
          pausesCancel.add(ms);
          throw new InterruptedException("cancel");
        }
      };
      File dst3 = new File(root, "PadGuard-0.3.5-cancel.apk");
      writeText(dst3, "OLD-VERIFIED");
      AppUpdater.DownloadResult canceled =
          AppUpdater.downloadWithRetries(base + "/flaky", dst3, newSha, 7, null, null, 3, cancellingSleeper, null,
              AppUpdater.downloadDeadline(System.nanoTime()));
      check(!canceled.ok && canceled.isCancelled() && "interrupted".equals(canceled.error) && canceled.attempts == 1
              && !canceled.isSpace(),
          "a cancel during the pause ends as interrupted after one try: " + canceled.error);
      eq(1, pausesCancel.size(), "only the first pause was entered before the cancel");
      eq(1, hits.get("/flaky"), "the cancelled download made no second request");
      check("OLD-VERIFIED".equals(readText(dst3)) && !new File(dst3.getAbsolutePath() + ".part").exists(),
          "a cancelled download keeps the old APK and leaves no .part");
      check(Thread.interrupted(), "the worker's interrupt flag was still set after the cancel (cleared here)");

      // (3) a cancel that arrives before the worker starts (flag already set): no request at all
      synchronized (hits) { hits.remove("/flaky"); }
      File dst4 = new File(root, "PadGuard-0.3.5-precancel.apk");
      Thread.currentThread().interrupt();
      AppUpdater.DownloadResult preCanceled =
          AppUpdater.downloadWithRetries(base + "/flaky", dst4, newSha, 7, null, null, 3, sleeper, null,
              AppUpdater.downloadDeadline(System.nanoTime()));
      Thread.interrupted();
      check(!preCanceled.ok && preCanceled.isCancelled() && preCanceled.attempts == 0
              && hits.get("/flaky") == null && !dst4.exists(),
          "a cancel before the worker starts opens no connection: " + preCanceled.error);

      // (4) a cancel during the body read stops at the next read, removes .part and keeps the old APK
      File dst5 = new File(root, "PadGuard-0.3.5-readcancel.apk");
      writeText(dst5, "OLD-VERIFIED");
      final InputStream interrupting = new InputStream() {
        boolean done = false;
        @Override public int read() { return -1; }
        @Override public int read(byte[] b, int off, int len) {
          if (done) return -1;
          done = true;
          b[off] = 'N'; b[off + 1] = 'E'; b[off + 2] = 'W';
          Thread.currentThread().interrupt();
          return 3;
        }
      };
      boolean readCanceled = false;
      try {
        AppUpdater.downloadToFile(new LengthHttp(200, interrupting, "7"), dst5, newSha, 7, null);
      } catch (IOException e) {
        readCanceled = e.getMessage() != null && e.getMessage().equals("interrupted");
      }
      boolean flagWasSet = Thread.interrupted();
      check(readCanceled && flagWasSet && "OLD-VERIFIED".equals(readText(dst5))
              && !new File(dst5.getAbsolutePath() + ".part").exists(),
          "a cancel during the body read stops the loop, removes .part and keeps the old APK");

      // (5) downloadVerified with a retry listener still works through the public entry point
      synchronized (hits) { hits.remove("/flaky"); }
      final List<String> pubRetries = new ArrayList<>();
      File dst6 = new File(root, "PadGuard-0.3.5-pub.apk");
      long got = AppUpdater.downloadVerified(base + "/flaky", dst6, newSha, 7, null,
          new AppUpdater.RetryListener() {
            @Override public void onRetry(int retry, int totalRetries) { pubRetries.add(retry + "/" + totalRetries); }
          });
      check(got == 7 && "NEW-APK".equals(readText(dst6)) && pubRetries.equals(Arrays.asList("1/2", "2/2")),
          "public downloadVerified reports retry progress and verifies the SHA-256");
    }

    // ---- source contracts: interrupt checks, retry listener, cancel memory, worker finally reset
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("interface RetryListener {") && updater.contains("default void onRetry") == false
            && updater.contains("public static boolean isInterruptError(String error)")
            && updater.contains("public boolean isCancelled() {")
            && updater.contains("retryListener.onRetry(attempt, totalRetries);")
            && updater.contains("if (Thread.currentThread().isInterrupted()) {\n        return new DownloadResult(false, 0L, attempt - 1, \"interrupted\");")
            && updater.contains("return new DownloadResult(false, 0L, attempt, \"interrupted\");"),
        "AppUpdater exposes RetryListener, isInterruptError, isCancelled and the interrupt stops in the retry core");
    String attempt = methodBody(updater, "static long downloadAttempt(\n      String url, File dst, String expectedSha256, long expectedSize,\n      ProgressListener listener, PartOpener opener, long deadlineNanos)");
    check(attempt.contains("if (Thread.currentThread().isInterrupted()) throw new IOException(\"interrupted\");"),
        "downloadAttempt refuses to open a connection when the worker is already cancelled");
    check(updater.contains("if (Thread.currentThread().isInterrupted()) throw new IOException(\"interrupted\");\n      if (!isAllowedDownloadUrl(target))"),
        "openFollowingRedirects stops the hop loop when cancelled");
    check(updater.contains("if (Thread.currentThread().isInterrupted()) throw new IOException(\"interrupted\");\n          // v0.3.4: a slowly dripping response"),
        "the body read loop stops at the next read when cancelled and still deletes .part in finally");
    check(updater.contains("if (!stored) deletePart(part);") && updater.contains("else if (isRegularNoFollow(part)) {"),
        ".part cleanup stays regular-file only on a cancel too");

    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("private static volatile Thread UPDATE_DOWNLOAD_THREAD;")
            && main.contains("private static volatile boolean updateDownloadCancelRequested;")
            && main.contains("Thread.interrupted();")
            && main.contains("if (UPDATE_DOWNLOAD_THREAD == self) UPDATE_DOWNLOAD_THREAD = null;"),
        "MainActivity keeps the download worker thread reference and resets the interrupt flag in its finally");
    String startUpdate = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    int beforeWorker = startUpdate.substring(0, startUpdate.indexOf("UPDATE_DOWNLOAD_WORKER.execute(")).lastIndexOf("updateDownloadCancelRequested = false;");
    check(beforeWorker >= 0, "startUpdate clears a stale cancel request before the worker starts");
    check(startUpdate.contains("synchronized (UPDATE_CANCEL_LOCK) {\n            UPDATE_DOWNLOAD_THREAD = self;\n            if (updateDownloadCancelRequested) {\n              updateDownloadCancelRequested = false;\n              self.interrupt();\n            }\n          }")
            && startUpdate.indexOf("if (updateDownloadCancelRequested) {") < startUpdate.indexOf("AppUpdater.downloadVerified(")
            && startUpdate.contains("AppUpdater.downloadVerified(rel.apkUrl, apk, expected, rel.apkSize, progress, retryListener);"),
        "the worker honours a cancel that arrived before it started and reports retry progress");
    String cancel = methodBody(main, "private void cancelUpdateDownload()");
    check(cancel.contains("if (!UPDATE_DOWNLOAD.isBusy()) return;")
            && cancel.contains("updateDownloadCancelRequested = true;")
            && cancel.contains("if (t != null) t.interrupt();"),
        "cancelUpdateDownload remembers the cancel and interrupts the download worker");
  }

  /**
   * v0.3.5 live verification (2026-12-29, real GitHub responses): 0.3.4 -> v0.3.5 (494 ms inside
   * the 16 s budget), 0.3.5 up to date, the real signed 302 Location (951 chars curl / 949 chars
   * Java) passing the download policy, APK / .sha256 / API digest agreement (720,868 bytes, 295 ms)
   * through downloadVerified with the retry listener, a pre-start cancel with zero attempts, token
   * masking, the timeout budget label, the detail-dialog helpers and the share template.
   */
  private static void v035Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.5 User-Agent");
    check(LIVE_LOCATION_035.length() == 951, "v0.3.5 live 302 Location is 951 chars");
    check(LIVE_LOCATION_035.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_035.contains("PadGuard-0.3.5.apk")
            && LIVE_LOCATION_035.contains("response-content-disposition=attachment"),
        "v0.3.5 live Location points at the signed release-assets host for PadGuard-0.3.5.apk");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_035),
        "v0.3.5: the live signed 302 Location passes isAllowedDownloadUrl");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_034),
        "the real signed v0.3.4 Location (953 chars) still passes");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.3.5/PadGuard-0.3.5.apk",
        AppUpdater.fallbackRelease("v0.3.5").apkUrl,
        "fallbackRelease(v0.3.5) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.5.md");
    check(notes.contains("951자") && notes.contains("LIVE_LOCATION_035") && notes.contains("720,868")
            && notes.contains("494 ms") && notes.contains("295 ms")
            && notes.contains("a4593b1f7f37014b1969f16b7c801e02b838a296a0a78e28b49e288614883835"),
        "v0.3.5 release notes record the measured 951-char live Location, fixture, size, elapsed ms and digest");
    check(AppUpdater.isInterruptError("interrupted") && !AppUpdater.isRetryableDownloadError("interrupted")
            && !AppUpdater.isSpaceFailure("") && AppUpdater.isSpaceFailure("No space left on device (ENOSPC)"),
        "the live download ran through the cancel-aware retry core (720,868 bytes in 295 ms, 0 retries)");
    eq("시간 초과 (16초 예산)", UpdateHistory.timeoutBudgetLabel(), "live timeout label");
    eq("확인 실패 상세 · 시간 초과 (16초 예산)",
        UpdateHistory.detailTitle(new UpdateHistory.Record(false, 1_798_560_000_000L, "timeout", 16_000L)),
        "live detail title");
    long now = 1_798_560_000_000L;
    String h = UpdateHistory.append("", false, now - 3000, "timeout", 16_000L);
    h = UpdateHistory.append(h, true, now - 2000, "", 494L);
    h = UpdateHistory.append(h, false, now - 1000,
        "HTTP 403 / token ghp_abcdefgh12345678 Authorization: Bearer secret123456", 16_000L);
    h = UpdateHistory.append(h, true, now, "", 799L);
    List<UpdateHistory.Record> live = UpdateHistory.parse(h);
    eq(4, live.size(), "live-shaped history keeps four records with the masked detail");
    check(live.get(1).detail.contains("ghp_***") && live.get(1).detail.contains("Bearer ***")
            && !live.get(1).detail.contains("abcdefgh") && !live.get(1).detail.contains("secret123456"),
        "live failure detail is token-masked: " + live.get(1).detail);
    eq("실패 · 12-29 21:55 · 16,000 ms — 시간 초과 (16초 예산)",
        UpdateHistory.line(live.get(3), "12-29 21:55"),
        "live timeout line carries the 16 s budget label");
    String subject = UpdateHistory.diagShareSubject("0.3.5");
    eq("PadGuard v0.3.5 진단", subject, "live share subject");
    eq(subject, UpdateHistory.diagShareSubject("v0.3.5"), "leading v is dropped in the live share subject");
    List<String> lines = new ArrayList<>();
    lines.add(Lang.f("update_diag_summary", UpdateHistory.historySummary(live)));
    for (UpdateHistory.Record rec : live) lines.add("\u2022 " + UpdateHistory.line(rec, "12-29 21:55"));
    String report = UpdateHistory.diagnostics(Lang.t("update_diag_title"), lines);
    String body = UpdateHistory.diagShareBody("0.3.5", report, UpdateHistory.FILTER_FAILURE, live);
    check(body.startsWith("PadGuard v0.3.5 업데이트 진단 · 필터 선택: 실패 2 · 최근 4건 중 성공 2건 (50%)\n확인 실패 분류: HTTP 403 1 · HTTP 5xx 0 · 시간 초과 1 · 오프라인 0 · TLS 0 · 그 밖의 실패 0\n\n")
            && body.contains("확인 요약: 전체 4 · 성공 2 · 실패 2 · 최근 4건 중 성공 2건 (50%)"),
        "live share body header carries the filter state and success rate above the report");
    String masked = UpdateHistory.maskTokens(
        "Authorization: Bearer abcdef123456 token ghp_abcdefgh12345678 https://x/a?sig=SIGN&sp=r&sv=2018-11-09");
    check(masked.equals(UpdateHistory.maskTokens(masked)) && masked.contains("sp=r&sv=2018-11-09")
            && !masked.contains("abcdefgh") && !masked.contains("SIGN"),
        "live maskTokens is idempotent and keeps sp/sv: " + masked);
    check(UpdateCheck.TOTAL_MS == 16000 && UpdateHistory.MAX_RAW_CHARS == 16384,
        "live checks ran inside the 16 s budget and the 8,192-char history cap");
  }

  /**
   * v0.3.6: decimal download progress (KB/MB only), the 64 KB + whole-percent throttle
   * (shouldNotifyProgress), the unchanged-total / retry-reset / throwing-listener contracts and
   * the immutable snapshot + canceling-first source contracts in MainActivity.
   */
  private static void v036Progress() throws Exception {
    Lang.setActive("ko");
    // ---- 1. UpdateProgress: decimal units only (1 KB = 1,000 B, 1 MB = 1,000,000 B)
    String up = read("src/dev/warage/padguard/UpdateProgress.java");
    check(up.contains("private static final long KB = 1_000L;")
            && up.contains("private static final long MB = 1_000_000L;")
            && !up.contains("1024L * 1024L") && !up.contains("megabytes"),
        "UpdateProgress uses decimal KB/MB thresholds only (no 1,024-based units)");
    eq("0 B", UpdateProgress.size(0), "0 bytes -> 0 B");
    eq("999 B", UpdateProgress.size(999), "999 bytes -> 999 B");
    eq("1 KB", UpdateProgress.size(1_000), "1,000 bytes -> 1 KB");
    eq("2 KB", UpdateProgress.size(1_500), "1,500 bytes -> 2 KB (rounded whole KB)");
    eq("999 KB", UpdateProgress.size(999_499), "999,499 bytes -> 999 KB");
    eq("999.50 KB", UpdateProgress.size(999_500), "999,500 bytes stays 999.50 KB (never 1000 KB)");
    eq("1.00 MB", UpdateProgress.size(999_999), "999,999 bytes promotes to 1.00 MB instead of 1000 KB");
    eq("1.00 MB", UpdateProgress.size(1_000_000), "1,000,000 bytes -> 1.00 MB (decimal)");
    eq("1.39 MB", UpdateProgress.size(1_390_746), "1,390,746 bytes -> 1.39 MB");
    eq("", UpdateProgress.size(-1), "negative bytes -> empty size");
    eq("45% · 630 KB / 1.39 MB", UpdateProgress.format(630_000, 1_390_746),
        "known total formats as XX% · <decimal size> / <decimal size>");
    eq("100% · 1.39 MB / 1.39 MB", UpdateProgress.format(1_390_746 + 9, 1_390_746),
        "received > total clamps to the whole (never shows more than the total)");
    eq("", UpdateProgress.format(5, -1), "unknown total yields an empty format string");
    String sample = UpdateProgress.format(630_000, 1_390_746);
    check(!sample.contains("MiB") && !sample.contains("KiB") && !sample.contains("GiB")
            && !sample.contains("TiB"), "progress text never uses binary units: " + sample);
    eq(0, UpdateProgress.percent(0, 1_390_746), "0 bytes is 0%");
    eq(100, UpdateProgress.percent(1_390_746, 1_390_746), "total is 100%");

    // ---- 2. 64 KB + whole-percent throttle rule
    check(AppUpdater.PROGRESS_MIN_STEP_BYTES == 65_536L, "PROGRESS_MIN_STEP_BYTES is 64 KB");
    check(AppUpdater.shouldNotifyProgress(false, 0L, 0L, 1_000_000L),
        "the first progress callback always fires");
    check(!AppUpdater.shouldNotifyProgress(true, 0L, 1000L, 1_000_000L),
        "a step below 64 KB is not reported");
    check(AppUpdater.shouldNotifyProgress(true, 0L, 65_536L, 1_390_746L),
        "64 KB with a whole-percent change is reported");
    check(!AppUpdater.shouldNotifyProgress(true, 620_000L, 640_000L, 1_390_746L),
        "20 KB more with the same percent is not reported");
    check(!AppUpdater.shouldNotifyProgress(true, 0L, 65_536L, 100_000_000L),
        "64 KB on a 100 MB file stays below one whole percent (not reported)");
    check(AppUpdater.shouldNotifyProgress(true, 0L, 65_536L, -1L),
        "without a known total the 64 KB step alone decides");
    check(!AppUpdater.shouldNotifyProgress(true, 0L, 1000L, -1L),
        "without a known total a step below 64 KB is not reported");
    check(AppUpdater.shouldNotifyProgress(true, 0L, 1_390_746L, 1_390_746L),
        "reaching the total is always reported (final 100%)");
    check(AppUpdater.shouldNotifyProgress(true, 1_390_746L, 2_000_000L, 1_390_746L),
        "any callback past the total is always reported");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("if (shouldNotifyProgress(notified, lastNotifiedDone, total, contentLength)) {")
            && updater.contains("if (lastNotifiedDone != total) {\n          notifyProgress(listener, total, contentLength);\n        }")
            && updater.contains("if (attempt > 1) notifyProgress(listener, 0L, -1L);"),
        "the body loop throttles progress and posts the final byte count; a retry resets progress to (0,-1)");

    // ---- 3. runtime progress events against a local loopback HTTP server
    final int bigLen = 400_000;
    final byte[] bigBytes = new byte[bigLen];
    for (int i = 0; i < bigLen; i++) bigBytes[i] = (byte) ((i * 31 + 7) & 0xff);
    final String bigSha = AppUpdater.sha256Hex(bigBytes);
    File progBase = new File(System.getProperty("java.io.tmpdir"), "padguard-v036-prog-" + System.nanoTime());
    check(progBase.mkdirs() || progBase.isDirectory(), "v0.3.6 progress scratch dir");
    final Map<String, Integer> hits = new HashMap<>();
    try (final ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      final String base = "http://127.0.0.1:" + port;
      Thread server = new Thread(new Runnable() {
        @Override public void run() {
          while (!ss.isClosed()) {
            try (java.net.Socket sock = ss.accept()) {
              sock.setSoTimeout(2000);
              java.io.BufferedReader br = new java.io.BufferedReader(
                  new java.io.InputStreamReader(sock.getInputStream(), StandardCharsets.ISO_8859_1));
              String line = br.readLine();
              if (line == null) continue;
              String path = line.split(" ")[1];
              int hit;
              synchronized (hits) {
                Integer prev = hits.get(path);
                hit = prev == null ? 1 : prev + 1;
                hits.put(path, hit);
              }
              OutputStream out = sock.getOutputStream();
              if (path.equals("/flaky") && hit == 1) {
                out.write("HTTP/1.1 503 Service Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    .getBytes(StandardCharsets.ISO_8859_1));
              } else {
                String head = path.equals("/nolen")
                    ? "HTTP/1.1 200 OK\r\nConnection: close\r\n\r\n"
                    : "HTTP/1.1 200 OK\r\nContent-Length: " + bigLen + "\r\nConnection: close\r\n\r\n";
                out.write(head.getBytes(StandardCharsets.ISO_8859_1));
                out.write(bigBytes);
              }
              out.flush();
            } catch (IOException ignored) {
            }
          }
        }
      });
      server.setDaemon(true);
      server.start();
      AppUpdater.Sleeper noSleep = new AppUpdater.Sleeper() {
        @Override public void sleep(long ms) {}
      };
      try {
        // (1) declared Content-Length: first (0,total), throttled steps (>=64 KB + percent), final
        File dst1 = new File(progBase, "PadGuard-0.3.6-big.apk");
        final List<String> p1 = new ArrayList<>();
        AppUpdater.ProgressListener l1 = new AppUpdater.ProgressListener() {
          @Override public void onProgress(long done, long total) { p1.add(done + "/" + total); }
        };
        AppUpdater.DownloadResult r1 = AppUpdater.downloadWithRetries(
            base + "/big", dst1, bigSha, bigLen, l1, null, 3, noSleep, null,
            AppUpdater.downloadDeadline(System.nanoTime()));
        boolean shape = r1.ok && p1.size() >= 2;
        if (shape) {
          shape = p1.get(0).equals("0/" + bigLen) && p1.get(p1.size() - 1).equals(bigLen + "/" + bigLen);
          long prevDone = -1L;
          int prevPct = -1;
          for (int i = 0; shape && i < p1.size(); i++) {
            String[] dt = p1.get(i).split("/");
            long d = Long.parseLong(dt[0]);
            long t = Long.parseLong(dt[1]);
            int pct = UpdateProgress.percent(d, t);
            if (t != bigLen || d < prevDone) shape = false;
            if (i > 0 && i < p1.size() - 1) {
              if (d - prevDone < AppUpdater.PROGRESS_MIN_STEP_BYTES) shape = false;
              if (pct == prevPct) shape = false;
            }
            if (i > 0 && i < p1.size() - 1 && pct < prevPct) shape = false;
            prevDone = d;
            prevPct = pct;
          }
          if (p1.size() > bigLen / AppUpdater.PROGRESS_MIN_STEP_BYTES + 3) shape = false;
        }
        check(shape, "v0.3.6 progress runtime: declared Content-Length posts (0,total) … >=64 KB percent steps … (total,total) (" + p1.size() + " events)");
        check(r1.ok && dst1.isFile() && dst1.length() == bigLen, "the 400,000 B download verified and was renamed");

        // (2) no Content-Length: total stays -1 and only the bytes received are reported
        File dst2 = new File(progBase, "PadGuard-0.3.6-nolen.apk");
        final List<String> p2 = new ArrayList<>();
        AppUpdater.ProgressListener l2 = new AppUpdater.ProgressListener() {
          @Override public void onProgress(long done, long total) { p2.add(done + "/" + total); }
        };
        AppUpdater.DownloadResult r2 = AppUpdater.downloadWithRetries(
            base + "/nolen", dst2, bigSha, bigLen, l2, null, 3, noSleep, null,
            AppUpdater.downloadDeadline(System.nanoTime()));
        boolean shape2 = r2.ok && p2.size() >= 2
            && p2.get(0).equals("0/-1") && p2.get(p2.size() - 1).equals(bigLen + "/-1");
        long prev2 = -1L;
        for (int i = 0; shape2 && i < p2.size(); i++) {
          String[] dt = p2.get(i).split("/");
          long d = Long.parseLong(dt[0]);
          long t = Long.parseLong(dt[1]);
          if (t != -1L || d < prev2) shape2 = false;
          if (i > 0 && i < p2.size() - 1 && d - prev2 < AppUpdater.PROGRESS_MIN_STEP_BYTES) shape2 = false;
          prev2 = d;
        }
        check(shape2, "v0.3.6 progress runtime: without Content-Length every event has total -1 (bytes only; " + p2.size() + " events)");

        // (3) retry fires the retry listener then resets progress to (0, -1) before the new try
        File dst3 = new File(progBase, "PadGuard-0.3.6-flaky.apk");
        final List<String> seq = new ArrayList<>();
        AppUpdater.RetryListener rl = new AppUpdater.RetryListener() {
          @Override public void onRetry(int retry, int totalRetries) { seq.add("R" + retry + "/" + totalRetries); }
        };
        AppUpdater.ProgressListener lp = new AppUpdater.ProgressListener() {
          @Override public void onProgress(long done, long total) { seq.add("P:" + done + "/" + total); }
        };
        AppUpdater.DownloadResult r3 = AppUpdater.downloadWithRetries(
            base + "/flaky", dst3, bigSha, bigLen, lp, rl, 3, noSleep, null,
            AppUpdater.downloadDeadline(System.nanoTime()));
        String joined = seq.toString();
        check(r3.ok && r3.attempts == 2 && seq.size() >= 4
                && "R1/2".equals(seq.get(0)) && "P:0/-1".equals(seq.get(1))
                && seq.get(2).equals("P:0/" + bigLen)
                && seq.get(seq.size() - 1).equals("P:" + bigLen + "/" + bigLen),
            "v0.3.6 progress runtime: a retry reports 다시 시도 then resets to (0,-1) before the new try: " + joined);

        // (4) a throwing listener must never fail the download
        File dst4 = new File(progBase, "PadGuard-0.3.6-throw.apk");
        AppUpdater.ProgressListener boom = new AppUpdater.ProgressListener() {
          @Override public void onProgress(long done, long total) { throw new IllegalStateException("listener boom"); }
        };
        AppUpdater.DownloadResult r4 = AppUpdater.downloadWithRetries(
            base + "/big", dst4, bigSha, bigLen, boom, null, 3, noSleep, null,
            AppUpdater.downloadDeadline(System.nanoTime()));
        check(r4.ok && r4.bytes == bigLen && dst4.length() == bigLen,
            "v0.3.6 progress runtime: a RuntimeException from the progress listener is swallowed");
      } finally {
        try { ss.close(); } catch (IOException ignored) {}
      }
    }

    // ---- 4. snapshot + canceling-first source contracts in MainActivity
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("private static final class DownloadProgress {")
            && main.contains("final long done;\n    final long total;\n    final int retry;\n    final int retryMax;")
            && main.contains("private static volatile DownloadProgress updateProgressSnapshot =")
            && main.contains("private static volatile boolean updateDownloadCanceling;")
            && main.contains("updateProgressSnapshot =\n        new DownloadProgress(Math.max(0L, done), total > 0L ? total : -1L, p.retry, p.retryMax);")
            && main.contains("updateProgressSnapshot = new DownloadProgress(0L, -1L, retry, retryMax);"),
        "v0.3.6: download progress is one immutable snapshot reference (done/total/retry change together)");
    check(!main.contains("updateProgressDone") && !main.contains("updateProgressTotal"),
        "v0.3.6: the old separate done/total fields are gone (no mixed state)");
    String line = methodBody(main, "private static String updateProgressLine()");
    check(line.indexOf("if (updateDownloadCanceling) return Lang.t(\"update_download_canceling\");")
            < line.indexOf("DownloadProgress p = updateProgressSnapshot;")
            && line.contains("UpdateProgress.progressBody(p.done, p.total, UPDATE_ETA_WINDOW, elapsedNow)")
            && line.contains("UpdateProgress.progressBody(p.done, -1L, 0L)")
            && line.contains("Lang.f(\"update_download_retry_prefix\", p.retry, p.retryMax, body)"),
        "v0.3.6/v0.3.11: the progress line reports canceling first, then % · decimal sizes (with the recent-window ETA) or bytes-only, with a retry prefix");
    String status = methodBody(main, "private String updateStatusText()");
    check(status.contains("if (updateDownloading) {\n      // v0.3.6: canceling wins over everything")
            && status.indexOf("if (updateDownloadCanceling) return Lang.t(\"update_download_canceling\");")
                < status.indexOf("return updateProgressLine();"),
        "v0.3.6: the status line shows 다운로드를 취소하는 중… before the live percentage while downloading");
    String cancel = methodBody(main, "private void cancelUpdateDownload()");
    check(cancel.contains("updateDownloadCanceling = true;")
            && cancel.indexOf("updateDownloadCanceling = true;") < cancel.indexOf("if (t != null) t.interrupt();"),
        "v0.3.6: cancelUpdateDownload sets the canceling flag before interrupting the worker");
    String card = methodBody(main, "private void buildUpdateCard(LinearLayout page)");
    check(card.contains("final boolean cancelingNow = updateDownloadCanceling;")
            && card.contains("Lang.t(cancelingNow ? \"update_download_canceling\" : \"update_download_cancel_btn\")")
            && card.contains("cancelBtn.setEnabled(!cancelingNow);")
            && card.contains("final DownloadProgress dlp = updateProgressSnapshot;"),
        "v0.3.6: the cancel button reads 취소하는 중… and is disabled after the tap; the bar reads the snapshot");
    String start = methodBody(main, "private void startUpdate(final AppUpdater.Release rel)");
    check(start.contains("synchronized (UPDATE_CANCEL_LOCK) {\n      updateDownloadCancelRequested = false;\n      updateDownloadCanceling = false;\n    }\n    resetUpdateProgress();\n    updateDownloading = true;")
            && start.contains("updateMessage = \"\";")
            && start.contains("noteUpdateProgress(done, total);")
            && start.contains("noteUpdateRetry(retry, totalRetries);")
            && start.contains("resetUpdateProgress();"),
        "v0.3.6: a new download resets the snapshot/canceling state and the worker records snapshot updates");
    String delivery = methodBody(main, "private UpdateDelivery updateDelivery()");
    check(delivery.contains("if (updateDownloadCancelRequested) return;\n        updateMessage = \"\";")
            && delivery.contains("updateMessage = Lang.t(\"update_verifying\");\n        // v0.3.8: the verifying sentence replaces the last percentage, so it is announced too.\n        updateAnnounceBucket = -1;\n        if (Tabs.SETTINGS.equals(tab)) applyUpdateProgressUi();")
            && delivery.contains("updateDownloadCanceling = false;"),
        "v0.3.6: late progress/retry events never overwrite the canceling state; verifying updates the row in place");
  }

  /**
   * v0.3.6 live verification (2026-12-29, real GitHub responses): 0.3.5 -> v0.3.6 in 864 ms
   * inside the 16 s budget, 0.3.6 up to date, the real signed 302 Location (951 chars Java,
   * 947 chars curl) passing the download policy, APK / .sha256 / API digest agreement
   * (729,060 bytes in 366 ms, 13 throttled progress events, 0 retries) and the v0.3.6 shapes.
   */
  private static void v036Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.6 User-Agent");
    check(LIVE_LOCATION_036.length() == 951, "v0.3.6 live 302 Location is 951 chars");
    check(LIVE_LOCATION_036.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_036.contains("PadGuard-0.3.6.apk")
            && LIVE_LOCATION_036.contains("response-content-disposition=attachment"),
        "v0.3.6 live Location points at the signed release-assets host for PadGuard-0.3.6.apk");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_036),
        "v0.3.6: the live signed 302 Location passes isAllowedDownloadUrl");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_035)
            && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_034),
        "the real signed v0.3.5 / v0.3.4 Locations still pass");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.3.6/PadGuard-0.3.6.apk",
        AppUpdater.fallbackRelease("v0.3.6").apkUrl,
        "fallbackRelease(v0.3.6) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.6.md");
    check(notes.contains("951자") && notes.contains("947자") && notes.contains("LIVE_LOCATION_036")
            && notes.contains("729,060") && notes.contains("864 ms") && notes.contains("366 ms")
            && notes.contains("13회") && notes.contains("872a45c2170e02d0169ad93dea348cc0575d4365f397f511455306ed6e2adf0c"),
        "v0.3.6 release notes record the measured 951/947-char live Location, fixture, size, elapsed ms, progress events and digest");
    check(UpdateProgress.format(630_000, 1_390_746).equals("45% · 630 KB / 1.39 MB")
            && UpdateProgress.size(729_060).equals("729 KB")
            && UpdateProgress.percent(729_060, 729_060) == 100,
        "live-sized progress formats as 45% · 630 KB / 1.39 MB and 729,060 B as 729 KB");
    check(UpdateHistory.maskTokens("X-Api-Key: ab & X-Auth-Token=z & Authorization: token x")
            .equals("X-Api-Key: *** & X-Auth-Token=*** & Authorization: token ***"),
        "live short header credentials are masked from 1 character");
    long now = 1_798_560_000_000L;
    String h = UpdateHistory.append("", true, now - 4000, "", 400L);
    h = UpdateHistory.append(h, false, now - 3000, "HTTP 403", 800L);
    h = UpdateHistory.append(h, true, now - 2000, "", 864L);
    h = UpdateHistory.append(h, false, now - 1000, "timeout", 16_000L);
    h = UpdateHistory.append(h, true, now, "", 300L);
    List<UpdateHistory.Record> live = UpdateHistory.parse(h);
    eq(5, live.size(), "live-shaped history keeps five records");
    check(UpdateHistory.collapsible(live)
            && UpdateHistory.visibleRecords(live, false).size() == 1
            && UpdateHistory.visibleRecords(live, true).size() == 5
            && UpdateHistory.toggleLabel(false).equals("자세히 보기")
            && UpdateHistory.toggleLabel(true).equals("접기")
            && UpdateHistory.toggleA11y(live, false).equals("확인 기록 5건, 아래 4건 더 있음, 자세히 보기"),
        "live 5-record history collapses to 1 and expands to 5 with 자세히 보기/접기");
    LinkedHashMap<String, List<ScoreHistory.Entry>> imp = new LinkedHashMap<>();
    List<ScoreHistory.Entry> list = new ArrayList<>();
    list.add(new ScoreHistory.Entry("dev.warage.padcts", 80, now - 60_000));
    list.add(new ScoreHistory.Entry("dev.warage.padcts", 90, now - 30_000));
    imp.put("dev.warage.padcts", list);
    java.util.Set<String> tracked = new java.util.HashSet<>();
    tracked.add("dev.warage.padcts");
    List<ScoreHistory.AppMergePreview> rows = ScoreHistory.previewMerge("", imp, null, tracked);
    check(rows.size() == 1 && rows.get(0).tracked && rows.get(0).existing == 0
            && rows.get(0).newKept == 2 && rows.get(0).total == 2
            && rows.get(0).summaryLine().equals("기존 0개 + 새 2개 → 2개"),
        "live merge preview row shows 기존 0개 + 새 2개 → 2개 (tracked)");
    check(AppUpdater.PROGRESS_MIN_STEP_BYTES == 65_536L && UpdateCheck.TOTAL_MS == 16000
            && UpdateHistory.MAX_RAW_CHARS == 16384,
        "live checks ran inside the 16 s budget with the 64 KB progress step and 8,192-char history cap");
  }

  /**
   * v0.3.7: UpdateProgress.barState (hidden on cancel / no download, indeterminate without a
   * total, 0..100 determinate) and the three-record DownloadHistory runtime contract (append
   * order, cap, token masking, code mapping of the worker's ok/canceled/space/sha/failed
   * outcomes, report block).
   */
  private static void v037Progress() throws Exception {
    Lang.setActive("ko");
    check(UpdateProgress.BAR_HIDDEN == -2 && UpdateProgress.BAR_INDETERMINATE == -1,
        "bar state constants: BAR_HIDDEN -2, BAR_INDETERMINATE -1");
    eq(UpdateProgress.BAR_HIDDEN, UpdateProgress.barState(false, false, 40, 100), "inactive → hidden");
    eq(UpdateProgress.BAR_HIDDEN, UpdateProgress.barState(false, true, 40, 100), "inactive + cancel → hidden");
    eq(UpdateProgress.BAR_HIDDEN, UpdateProgress.barState(true, true, 40, 100), "canceling → hidden");
    eq(UpdateProgress.BAR_INDETERMINATE, UpdateProgress.barState(true, false, 40, -1), "unknown total → indeterminate");
    eq(UpdateProgress.BAR_INDETERMINATE, UpdateProgress.barState(true, false, 40, 0), "zero total → indeterminate");
    eq(0, UpdateProgress.barState(true, false, 0, 1_000_000), "0 B → 0");
    eq(31, UpdateProgress.barState(true, false, 310_000, 1_000_000), "310 KB / 1 MB → 31");
    eq(100, UpdateProgress.barState(true, false, 1_000_000, 1_000_000), "total → 100");
    eq(100, UpdateProgress.barState(true, false, 1_000_001, 1_000_000), "past total clamps to 100");
    eq(0, UpdateProgress.barState(true, false, -50, 1_000_000), "negative bytes clamp to 0");
    eq(UpdateProgress.barState(true, false, 310_000, 1_000_000),
        UpdateProgress.percent(310_000, 1_000_000), "determinate barState equals percent()");
    // a live-shaped sequence: start (0,-1), progress 45%, cancel hides the bar at once
    int bar = UpdateProgress.barState(true, false, 0L, -1L);
    eq(UpdateProgress.BAR_INDETERMINATE, bar, "live start: indeterminate before Content-Length is known");
    bar = UpdateProgress.barState(true, false, 630_000, 1_390_746);
    eq(45, bar, "live progress: 45% · 630 KB / 1.39 MB → bar 45");
    bar = UpdateProgress.barState(true, true, 630_000, 1_390_746);
    eq(UpdateProgress.BAR_HIDDEN, bar, "live cancel: bar disappears while the worker stops");
    bar = UpdateProgress.barState(false, false, 1_390_746, 1_390_746);
    eq(UpdateProgress.BAR_HIDDEN, bar, "live completion: bar disappears (no stale 100%)");

    final long t0 = 1_798_560_000_000L;
    String h = "";
    // the five codes the download worker stores
    h = DownloadHistory.append(h, "canceled", t0 - 5000, "", "");
    h = DownloadHistory.append(h, "space", t0 - 4000, "", "No space left on device");
    h = DownloadHistory.append(h, "sha", t0 - 3000, "", "SHA-256 mismatch");
    h = DownloadHistory.append(h, "failed", t0 - 2000, "", "HTTP 503");
    h = DownloadHistory.append(h, "ok", t0 - 1000, "PadGuard-0.3.7.apk", "");
    List<DownloadHistory.Record> list = DownloadHistory.parse(h);
    check(list.size() == 5 && list.get(0).result.equals("ok") && list.get(0).atMs == t0 - 1000
            && list.get(1).result.equals("failed") && list.get(2).result.equals("sha")
            && list.get(3).result.equals("space") && list.get(4).result.equals("canceled")
            && list.get(0).file.equals("PadGuard-0.3.7.apk"),
        "five worker outcomes are all kept inside the ten-record window with result, time and file");
    List<String> lines = DownloadHistory.reportLines(list);
    check(lines.size() == 6 && lines.get(0).equals("다운로드 기록 (최근 5건):")
            && lines.get(1).contains("성공") && lines.get(1).contains("PadGuard-0.3.7.apk")
            && lines.get(2).contains("실패") && lines.get(3).contains("실패"),
        "report block: heading + 5 newest-first outcome lines: " + lines);
    check(lines.get(2).contains("HTTP 503") && lines.get(3).contains("체크섬 불일치"),
        "failed / sha lines classify their reason (v0.3.10 localizes the checksum mismatch label): " + lines.subList(1, 4));
    // the report block goes through UpdateHistory.diagnostics with every line bounded
    List<String> reportLines = new ArrayList<>();
    reportLines.add(Lang.f("update_diag_current", "0.3.7"));
    reportLines.addAll(lines);
    String report = UpdateHistory.diagnostics(Lang.t("update_diag_title"), reportLines);
    check(report.contains("다운로드 기록 (최근 5건):") && report.contains("\u2022 성공")
            && report.length() <= UpdateHistory.MAX_DIAGNOSTICS_CHARS
            && !report.contains("MiB"),
        "diagnostics carries the download history block inside the 4,000-char cap");
    // token masking through the append → parse → line round trip
    String masked = DownloadHistory.append(h, "failed", t0, "",
        "Authorization: Bearer ghp_abcdefgh12345678 failed");
    DownloadHistory.Record top = DownloadHistory.parse(masked).get(0);
    check(top.detail.equals("Authorization: Bearer *** failed") && !DownloadHistory.line(top, "12-29 21:40").contains("ghp_"),
        "the worker's Bearer ghp_… failure is stored single-masked and rendered clean");
    // huge timeout-like detail clips with an ellipsis and round-trips inside 4096 chars
    String clipped = DownloadHistory.append("", "failed", t0, "", rep('x', 5000));
    check(clipped.length() <= DownloadHistory.MAX_RAW_CHARS
            && DownloadHistory.parse(clipped).get(0).detail.endsWith("\u2026")
            && DownloadHistory.parse(clipped).get(0).detail.length() == DownloadHistory.MAX_DETAIL_CHARS,
        "a 5,000-char failure detail becomes a 200-char clipped string that still round-trips");
    // appending to garbage raw text starts a fresh list
    String fresh = DownloadHistory.append("{{{not json", "ok", t0, "PadGuard-0.3.7.apk", "");
    check(DownloadHistory.parse(fresh).size() == 1 && DownloadHistory.parse(fresh).get(0).result.equals("ok"),
        "a damaged previous value is replaced by the new single record");
  }

  private static void v037Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.7 User-Agent");
    check(LIVE_LOCATION_037.length() == 949, "v0.3.7 live 302 Location is 949 chars");
    check(LIVE_LOCATION_037.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_037.contains("PadGuard-0.3.7.apk")
            && LIVE_LOCATION_037.contains("response-content-disposition=attachment"),
        "v0.3.7 live Location points at the signed release-assets host for PadGuard-0.3.7.apk");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_037) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_037),
        "v0.3.7: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_036)
            && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_035),
        "the real signed v0.3.6 / v0.3.5 Locations still pass");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.3.7/PadGuard-0.3.7.apk",
        AppUpdater.fallbackRelease("v0.3.7").apkUrl,
        "fallbackRelease(v0.3.7) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.7.md");
    check(notes.contains("949자") && notes.contains("945자") && notes.contains("LIVE_LOCATION_037")
            && notes.contains("737,252") && notes.contains("751 ms") && notes.contains("378 ms")
            && notes.contains("13회")
            && notes.contains("36e370200879b84c1a6801957195bcec2f3944205c08375f15146e70fe58ff04"),
        "v0.3.7 release notes record the measured 949/945-char live Location, fixture, size, elapsed ms, progress events and digest");
    check(UpdateProgress.barState(true, false, 630_000, 1_390_746) == 45
            && UpdateProgress.barState(true, true, 630_000, 1_390_746) == UpdateProgress.BAR_HIDDEN
            && UpdateProgress.barState(false, false, 737_252, 737_252) == UpdateProgress.BAR_HIDDEN
            && UpdateProgress.barState(true, false, 0L, -1L) == UpdateProgress.BAR_INDETERMINATE
            && UpdateProgress.format(630_000, 1_390_746).equals("45% · 630 KB / 1.39 MB"),
        "live bar shapes: bar 45, BAR_HIDDEN on cancel / completion, BAR_INDETERMINATE without a total");
    long now = 1_798_560_000_000L;
    String dl = DownloadHistory.append("", "ok", now - 3000, "PadGuard-0.3.7.apk", "");
    dl = DownloadHistory.append(dl, "failed", now - 2000, "", "HTTP 503");
    dl = DownloadHistory.append(dl, "canceled", now - 1000, "", "");
    dl = DownloadHistory.append(dl, "ok", now, "PadGuard-0.3.7.apk", "");
    List<DownloadHistory.Record> live = DownloadHistory.parse(dl);
    List<String> dlLines = DownloadHistory.reportLines(live);
    check(live.size() == 4 && live.get(0).result.equals("ok") && live.get(2).result.equals("failed")
            && dlLines.size() == 5 && dlLines.get(0).equals("다운로드 기록 (최근 4건):")
            && dlLines.get(1).contains("성공") && dlLines.get(1).contains("PadGuard-0.3.7.apk")
            && dlLines.get(2).contains("취소")
            && dlLines.get(3).contains("실패") && dlLines.get(3).contains("HTTP 503"),
        "live-shaped download history keeps all four records and builds the diagnostics block: " + dlLines);
    check(UpdateHistory.maskTokens("Authorization: Bearer ghp_abcdefgh12345678")
            .equals("Authorization: Bearer ***")
            && UpdateHistory.maskTokens("Bearer ******").equals("Bearer ***")
            && UpdateHistory.maskTokens(UpdateHistory.maskTokens("Authorization: Bearer ghp_abcdefgh12345678"))
                .equals("Authorization: Bearer ***"),
        "live Bearer ghp_… header normalises to one Bearer *** (idempotent)");
    long h = 1_798_560_000_000L;
    String hist = UpdateHistory.append("", true, h - 4000, "", 400L);
    hist = UpdateHistory.append(hist, false, h - 3000, "HTTP 403", 800L);
    hist = UpdateHistory.append(hist, true, h - 2000, "", 751L);
    hist = UpdateHistory.append(hist, false, h - 1000, "timeout", 16_000L);
    hist = UpdateHistory.append(hist, true, h, "", 300L);
    List<UpdateHistory.Record> five = UpdateHistory.parse(hist);
    check(UpdateHistory.collapsible(five) && UpdateHistory.hiddenCount(five, false) == 4
            && UpdateHistory.hiddenCaption(five, false).equals("아래 4건 더 있음")
            && UpdateHistory.toggleA11y(five, false).equals("확인 기록 5건, 아래 4건 더 있음, 자세히 보기")
            && UpdateHistory.toggleA11y(five, true).equals("확인 기록 5건 접기"),
        "live 5-record history hides 4 with the caption and TalkBack count");
    LinkedHashMap<String, List<ScoreHistory.Entry>> stored = new LinkedHashMap<>();
    List<ScoreHistory.Entry> s = new ArrayList<>();
    s.add(new ScoreHistory.Entry("com.kakao.talk", 62, h - 60_000));
    stored.put("com.kakao.talk", s);
    LinkedHashMap<String, List<ScoreHistory.Entry>> imp = new LinkedHashMap<>();
    List<ScoreHistory.Entry> i = new ArrayList<>();
    i.add(new ScoreHistory.Entry("com.kakao.talk", 62, h - 60_000));
    i.add(new ScoreHistory.Entry("com.kakao.talk", 87, h - 30_000));
    imp.put("com.kakao.talk", i);
    java.util.Set<String> tracked = new java.util.HashSet<>();
    tracked.add("com.kakao.talk");
    List<ScoreHistory.AppMergePreview> rows =
        ScoreHistory.previewMerge(ScoreHistory.encode(stored), imp, null, tracked);
    check(rows.size() == 1 && rows.get(0).lastScore == 62 && rows.get(0).mergedScore == 87
            && rows.get(0).deltaText().equals("+25")
            && rows.get(0).scoreChangeLine().equals("기존 62 → 새 87 (+25)"),
        "live merge preview score change: 기존 62 → 새 87 (+25)");
    check(UpdateCheck.TOTAL_MS == 16000 && AppUpdater.PROGRESS_MIN_STEP_BYTES == 65_536L
            && DownloadHistory.MAX_RECORDS == 10 && DownloadHistory.MAX_RAW_CHARS == 16384
            && UpdateHistory.MAX_RAW_CHARS == 16384,
        "live checks ran inside the 16 s budget with the 64 KB step, 3 download records and history caps");
  }


  /**
   * v0.3.8 runtime: monotonic download elapsed ms, TalkBack announcement buckets, the cancel
   * outcome model and the DownloadHistory ms / detail / [다시 다운로드] rules.
   */
  private static void v038Progress() throws Exception {
    Lang.setActive("ko");
    check(UpdateProgress.CANCEL_NONE == 0 && UpdateProgress.CANCEL_DONE == 1
            && UpdateProgress.CANCEL_TOO_LATE == 2,
        "cancel outcome constants: NONE 0, DONE 1, TOO_LATE 2");
    eq(0L, UpdateProgress.elapsedMs(5_000L, 5_000L), "zero delta is 0 ms");
    eq(0L, UpdateProgress.elapsedMs(5_000L, 4_000L), "negative delta is 0 ms");
    eq(1L, UpdateProgress.elapsedMs(0L, 1L), "1 ns delta rounds up to 1 ms");
    eq(1L, UpdateProgress.elapsedMs(0L, 999_999L), "sub-millisecond delta rounds up to 1 ms");
    eq(275L, UpdateProgress.elapsedMs(10_000_000L, 285_000_000L), "275 ms from nanoTime readings");
    eq(378L, UpdateProgress.elapsedMs(0L, 378_000_000L), "the live 378 ms download measures as 378 ms");
    eq(DownloadHistory.MAX_ELAPSED_MS, UpdateProgress.elapsedMs(0L, 900_000_000_000L),
        "a 15-minute delta clamps to MAX_ELAPSED_MS (600,000 ms)");
    // nanoTime wrap-around: a two's-complement difference stays the real span
    long nearMax = Long.MAX_VALUE - 500_000_000L;
    long wrapped = nearMax + 1_000_000_000L; // overflows to negative
    eq(1_000L, UpdateProgress.elapsedMs(nearMax, wrapped), "elapsed ms survives a nanoTime wrap-around");

    // TalkBack buckets: 10% with a total, 1 MB without one
    long[] dts = {1_000_000L, 1_390_746L};
    int[] wantPct = {0, 0};
    eq(0, UpdateProgress.announceBucket(0L, 1_390_746L), "0 B → bucket 0");
    eq(0, UpdateProgress.announceBucket(138_000L, 1_390_746L), "9% → bucket 0");
    eq(1, UpdateProgress.announceBucket(139_075L, 1_390_746L), "10% → bucket 1");
    eq(5, UpdateProgress.announceBucket(695_373L, 1_390_746L), "50% → bucket 5");
    eq(9, UpdateProgress.announceBucket(1_390_000L, 1_390_746L), "99% → bucket 9");
    eq(10, UpdateProgress.announceBucket(1_390_746L, 1_390_746L), "100% → bucket 10");
    eq(0, UpdateProgress.announceBucket(-1L, 1_000_000L), "negative done → bucket 0");
    eq(0, UpdateProgress.announceBucket(999_999L, -1L), "unknown total: 999,999 B → bucket 0");
    eq(1, UpdateProgress.announceBucket(1_000_000L, -1L), "unknown total: 1 MB → bucket 1");
    eq(1, UpdateProgress.announceBucket(1_999_999L, 0L), "unknown total: 1.99 MB → bucket 1");
    eq(64, UpdateProgress.announceBucket(64_000_000L, -1L), "unknown total: 64 MB → bucket 64");
    eq(64, UpdateProgress.announceBucket(100_000_000L, -1L), "unknown total: capped at 64 buckets");
    // a live-shaped 13-event sequence announces far fewer buckets than 64 KB events
    int[] seq = {0, 2, 11, 20, 28, 37, 46, 55, 64, 73, 82, 91, 100};
    int changes = 0;
    int prevBucket = -1;
    for (int pct : seq) {
      int b = UpdateProgress.announceBucket(pct * 737_252L / 100L, 737_252L);
      if (b != prevBucket) {
        changes++;
        prevBucket = b;
      }
    }
    check(changes <= 11 && changes >= 8,
        "a 13-event live download changes the TalkBack bucket " + changes + " times (at most 11)");

    // cancel outcome matrix
    eq(UpdateProgress.CANCEL_NONE, UpdateProgress.cancelOutcome(false, false, false), "no request → NONE");
    eq(UpdateProgress.CANCEL_NONE, UpdateProgress.cancelOutcome(false, true, false), "no request + ok → NONE");
    eq(UpdateProgress.CANCEL_TOO_LATE, UpdateProgress.cancelOutcome(true, true, false), "request + ok → TOO_LATE");
    eq(UpdateProgress.CANCEL_TOO_LATE, UpdateProgress.cancelOutcome(true, true, true), "request + ok beats interrupted → TOO_LATE");
    eq(UpdateProgress.CANCEL_DONE, UpdateProgress.cancelOutcome(true, false, true), "request + interrupted → DONE");
    eq(UpdateProgress.CANCEL_NONE, UpdateProgress.cancelOutcome(true, false, false), "request + non-interrupt failure → NONE");

    final long t0 = 1_798_560_000_000L;
    // elapsed ms rides in the JSON "ms" field for every outcome (including ok)
    String h = "";
    h = DownloadHistory.append(h, "ok", t0 - 4000, 275L, "PadGuard-0.3.8.apk", "");
    h = DownloadHistory.append(h, "canceled", t0 - 3000, 62L, "", "");
    h = DownloadHistory.append(h, "space", t0 - 2000, 902L, "", "No space left on device");
    h = DownloadHistory.append(h, "failed", t0 - 1000, 1003L, "", "HTTP 503");
    List<DownloadHistory.Record> list = DownloadHistory.parse(h);
    check(list.size() == 4 && list.get(0).elapsedMs == 1003L && list.get(1).elapsedMs == 902L
            && list.get(2).elapsedMs == 62L && list.get(3).elapsedMs == 275L,
        "four recent outcomes keep their elapsed ms (1003 / 902 / 62 / 275)");
    check(h.contains("\"ms\":1003") && h.contains("\"ms\":902") && h.contains("\"ms\":62")
            && h.contains("PadGuard-0.3.8.apk"),
        "ms is stored as a JSON integer and the ok record stays in the ten-record window");
    DownloadHistory.Record okRec = new DownloadHistory.Record("ok", t0, 275L, "PadGuard-0.3.8.apk", "");
    eq("성공 · 12-29 21:40 · 275 ms · PadGuard-0.3.8.apk", DownloadHistory.line(okRec, "12-29 21:40"),
        "ok line with elapsed ms");
    DownloadHistory.Record failRec = list.get(0);
    eq("실패 · 12-29 21:40 · 1,003 ms · HTTP 503", DownloadHistory.line(failRec, "12-29 21:40"),
        "failed line with elapsed ms and classified reason");
    check(DownloadHistory.isFailure(failRec) && !DownloadHistory.isFailure(okRec)
            && !DownloadHistory.isFailure(list.get(2)),
        "failed record is a dialog target; canceled and ok are not");
    eq("다운로드 실패 상세 · HTTP 5xx", DownloadHistory.detailTitle(failRec), "failed detail title");
    String msg = DownloadHistory.detailMessage(failRec, "12-29 21:40");
    check(msg.contains("시각 · 12-29 21:40 · 1,003 ms") && msg.contains("결과 · 실패 · HTTP 5xx")
            && msg.contains("HTTP 503") && msg.contains("다음 행동")
            && msg.contains("서버가 잠시 응답하지 않았어요(HTTP 5xx)"),
        "failed detail body: " + msg.replace("\n", " | "));
    check(DownloadHistory.retryable(failRec), "HTTP 503 failure offers [다시 다운로드]");
    check(DownloadHistory.retryable(new DownloadHistory.Record("sha", t0, 0L, "", "SHA-256 mismatch")),
        "sha failure offers [다시 다운로드]");
    check(!DownloadHistory.retryable(new DownloadHistory.Record("space", t0, 0L, "", "No space left on device")),
        "space failure does not offer [다시 다운로드]");
    eq("실패 · 12-29 21:40 · 1,003 ms · HTTP 503. 탭하여 오류 사유와 다음 행동을 자세히 봅니다",
        DownloadHistory.detailA11y(failRec, "12-29 21:40"), "failed row TalkBack text");
    eq("", DownloadHistory.detailMessage(okRec, "12-29 21:40"), "ok record has no detail dialog body");
    eq("", DownloadHistory.detailMessage(list.get(2), "12-29 21:40"), "canceled record has no detail dialog body");
    List<String> rep = DownloadHistory.reportLines(list);
    check(rep.size() == 5 && rep.get(1).contains("1,003 ms") && rep.get(2).contains("902 ms")
            && rep.get(3).contains("62 ms") && rep.get(4).contains("275 ms"),
        "diagnostics download block carries the elapsed ms: " + rep);
    String report = UpdateHistory.diagnostics(Lang.t("update_diag_title"), rep);
    check(report.contains("1,003 ms") && report.length() <= UpdateHistory.MAX_DIAGNOSTICS_CHARS
            && !report.contains("MiB") && !report.contains("KiB"),
        "diagnostics keeps the ms lines inside the 4,000-char cap with decimal units only");
    // old v0.3.7 records (no ms) still parse and render without an elapsed fragment
    String legacy = "[{\"result\":\"ok\",\"at\":" + t0 + ",\"file\":\"PadGuard-0.3.7.apk\"},"
        + "{\"result\":\"failed\",\"at\":" + (t0 - 1000) + ",\"detail\":\"HTTP 403\"}]";
    List<DownloadHistory.Record> old = DownloadHistory.parse(legacy);
    check(old.size() == 2 && old.get(0).elapsedMs == 0L && old.get(1).elapsedMs == 0L
            && DownloadHistory.line(old.get(0), "12-29 21:40").equals("성공 · 12-29 21:40 · PadGuard-0.3.7.apk"),
        "v0.3.7 records without ms keep their old line shape");
  }


  private static void v038Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.8 User-Agent");
    check(LIVE_LOCATION_038.length() == 947, "v0.3.8 live 302 Location is 947 chars");
    check(LIVE_LOCATION_038.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_038.contains("PadGuard-0.3.8.apk")
            && LIVE_LOCATION_038.contains("response-content-disposition=attachment"),
        "v0.3.8 live Location points at the signed release-assets host for PadGuard-0.3.8.apk");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_038) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_038),
        "v0.3.8: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_037)
            && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_036),
        "the real signed v0.3.7 / v0.3.6 Locations still pass");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.3.8/PadGuard-0.3.8.apk",
        AppUpdater.fallbackRelease("v0.3.8").apkUrl,
        "fallbackRelease(v0.3.8) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.8.md");
    check(notes.contains("947자") && notes.contains("949자") && notes.contains("LIVE_LOCATION_038")
            && notes.contains("741,348") && notes.contains("732 ms") && notes.contains("548 ms")
            && notes.contains("14회") && notes.contains("11") && notes.contains("TalkBack")
            && notes.contains("d3735613d13eea83903b4264ee434d04c0bb1b2a2f804424014f249bffc4b992"),
        "v0.3.8 release notes record the measured live Location, size, elapsed ms, progress events, TalkBack buckets and digest");
    check(UpdateProgress.elapsedMs(0L, 275_000_000L) == 275L
            && UpdateProgress.announceBucket(139_075L, 1_390_746L) == 1
            && UpdateProgress.announceBucket(1_390_746L, 1_390_746L) == 10
            && UpdateProgress.cancelOutcome(true, true, false) == UpdateProgress.CANCEL_TOO_LATE
            && UpdateProgress.cancelOutcome(true, false, true) == UpdateProgress.CANCEL_DONE
            && UpdateProgress.barState(true, false, 0L, -1L) == UpdateProgress.BAR_INDETERMINATE,
        "live shapes: elapsedMs 275, buckets 1 / 10, TOO_LATE / DONE, retry bar indeterminate");
    long now = 1_798_560_000_000L;
    String dl = DownloadHistory.append("", "ok", now - 3000, 275L, "PadGuard-0.3.8.apk", "");
    dl = DownloadHistory.append(dl, "canceled", now - 2000, 62L, "", "");
    dl = DownloadHistory.append(dl, "failed", now - 1000, 1003L, "", "HTTP 503");
    List<DownloadHistory.Record> live = DownloadHistory.parse(dl);
    List<String> dlLines = DownloadHistory.reportLines(live);
    check(live.size() == 3 && live.get(0).elapsedMs == 1003L && dlLines.size() == 4
            && dlLines.get(1).contains("1,003 ms") && dlLines.get(2).contains("62 ms")
            && dlLines.get(3).contains("275 ms") && dlLines.get(3).contains("PadGuard-0.3.8.apk"),
        "live-shaped download history carries the elapsed ms lines: " + dlLines);
    DownloadHistory.Record fr = live.get(0);
    check(DownloadHistory.detailTitle(fr).equals("다운로드 실패 상세 · HTTP 5xx")
            && DownloadHistory.detailMessage(fr, "12-29 23:34").contains("1,003 ms")
            && DownloadHistory.detailMessage(fr, "12-29 23:34").contains("서버가 잠시 응답하지 않았어요(HTTP 5xx)")
            && DownloadHistory.retryable(fr)
            && !DownloadHistory.retryable(new DownloadHistory.Record("failed", now, 0L, "", "HTTP 403"))
            && !DownloadHistory.retryable(new DownloadHistory.Record("space", now, 0L, "", "ENOSPC")),
        "live download failure detail title, body and [다시 다운로드] eligibility");
    check(Lang.t("update_download_cancel_late").contains("[업데이트 설치]")
            && DownloadHistory.MAX_ELAPSED_MS == 600_000L
            && UpdateCheck.TOTAL_MS == 16000,
        "live late-cancel sentence and caps are present");
  }


  /**
   * v0.3.9 runtime: download statistics line, masked SHA prefix summary, long-press a11y,
   * record-area compression helpers, and the deterministic (fragmented socket) first-notice
   * throttle that fixes the v0.3.6 progress flake.
   */
  private static void v039Progress() throws Exception {
    Lang.setActive("ko");
    final long t0 = 1_798_560_000_000L;
    String h = "";
    h = DownloadHistory.append(h, "ok", t0 - 3000, 275L, "PadGuard-0.3.9.apk", "");
    h = DownloadHistory.append(h, "canceled", t0 - 2000, 62L, "", "");
    h = DownloadHistory.append(h, "failed", t0 - 1000, 1003L, "", "HTTP 503");
    List<DownloadHistory.Record> dl = DownloadHistory.parse(h);
    eq("최근 3건 중 성공 1건 (33%) · 평균 447 ms", DownloadHistory.statsLine(dl),
        "v0.3.9 statsLine: 1 of 3 ok, avg (275+62+1003)/3 = 447 ms");
    String rateOnly = DownloadHistory.statsLine(DownloadHistory.parse(
        DownloadHistory.append("", "space", t0, 0L, "", "No space left on device")));
    eq("최근 1건 중 성공 0건 (0%)", rateOnly, "statsLine without elapsed time shows only the rate");
    String statsEn = Lang.t("en", "update_dl_stats");
    check(statsEn.contains("%1$d") && statsEn.contains("%4$s"), "the stats template keeps its slots");
    Lang.setActive("en");
    check(DownloadHistory.statsLine(dl).contains("447 ms") && DownloadHistory.statsLine(dl).contains("33%"),
        "en statsLine fills the slots: " + DownloadHistory.statsLine(dl));
    Lang.setActive("ko");

    eq("f143b8e0", DownloadHistory.cleanSha("F143-B8E0-zz"), "cleanSha strips non-hex and lower-cases");
    eq("f143b8e0…", DownloadHistory.shaPrefix("f143b8e0"), "shaPrefix keeps 8 hex + ellipsis");
    eq("SHA 기대 f143b8e0… · 실제 c3d7f12d…",
        DownloadHistory.shaSummaryLine("f143b8e059ef43bd", "c3d7f12dcdb1c68a"),
        "shaSummaryLine in ko");
    DownloadHistory.Record shaRec = new DownloadHistory.Record(
        "sha", t0, 1200L, "", "SHA-256 mismatch", "f143b8e059ef43bd0000", "c3d7f12dcdb1c68a0000");
    String shaJson = DownloadHistory.append("", "sha", t0, 1200L, "", "SHA-256 mismatch",
        shaRec.shaExpected, shaRec.shaActual);
    DownloadHistory.Record shaBack = DownloadHistory.parse(shaJson).get(0);
    check(shaBack.shaExpected.equals("f143b8e059ef43bd") && shaBack.shaActual.equals("c3d7f12dcdb1c68a")
            && shaJson.contains("\"shaWant\":\"f143b8e059ef43bd\"")
            && shaJson.contains("\"shaGot\":\"c3d7f12dcdb1c68a\""),
        "v0.3.9: sha failure keeps exactly 16 hex per side and round-trips");
    String shaBody = DownloadHistory.detailMessage(shaRec, "12-29 21:40");
    check(shaBody.contains("SHA 기대 f143b8e0… · 실제 c3d7f12d…")
            && shaBody.indexOf("SHA 기대") > shaBody.indexOf("오류 사유")
            && shaBody.indexOf("SHA 기대") < shaBody.indexOf("다음 행동")
            && !shaBody.contains("f143b8e059ef43bd0000"),
        "v0.3.9: the masked SHA line sits between the reason and the next step (never the full digest)");
    check(new DownloadHistory.Record("ok", t0, 1L, "a.apk", "", "f143b8e0", "c3d7f12d").shaExpected.isEmpty(),
        "v0.3.9 audit: success records never store SHA prefixes");
    eq("다운로드 실패 상세 · 저장 공간 부족",
        DownloadHistory.detailTitle(new DownloadHistory.Record("space", t0, 10L, "", "No space left on device")),
        "v0.3.9 audit: a space failure is named in the detail title");
    eq("실패 · 12-29 21:40 · 1,003 ms · HTTP 503. 탭하여 오류 사유와 다음 행동을 자세히 봅니다. 길게 눌러 상세를 복사합니다",
        DownloadHistory.detailRowA11y(dl.get(0), "12-29 21:40"),
        "v0.3.9 detailRowA11y adds the long-press hint to failed download rows");

    List<UpdateHistory.Record> checks = new ArrayList<>();
    for (int i = 0; i < 4; i++) checks.add(new UpdateHistory.Record(i == 0, t0 - i * 1000L, i == 0 ? "" : "boom", 10L));
    check(UpdateHistory.recordsCompressible(checks, dl), "both histories 3+ are compressible");
    check(!UpdateHistory.recordsCompressible(checks.subList(0, 2), dl), "2 checks are not compressible");
    check(!UpdateHistory.recordsCompressible(checks, dl.subList(0, 2)), "2 downloads are not compressible");
    eq("확인 4건(성공률 25%) · 다운로드 3건(성공률 33%)", UpdateHistory.recordsSummary(checks, dl),
        "v0.3.9 recordsSummary: 1/4 checks and 1/3 downloads in one line");
    eq("기록 펼치기", UpdateHistory.recordsToggleLabel(false), "collapsed records toggle label");
    eq("기록 접기", UpdateHistory.recordsToggleLabel(true), "expanded records toggle label");
    eq("기록 요약, 확인 4건 · 다운로드 3건, 기록 펼치기",
        UpdateHistory.recordsToggleA11y(checks, dl, false), "records toggle TalkBack");

    // ---- progress throttle regression: the first body read below 64 KB must NOT notify
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("boolean notified = true;") && !updater.contains("boolean notified = false;"),
        "v0.3.9 audit: the initial (0, contentLength) event counts as the first callback");
    check(!AppUpdater.shouldNotifyProgress(true, 0L, 32_768L, 400_000L),
        "32 KB as the first body read is below 64 KB and stays silent");
    check(AppUpdater.shouldNotifyProgress(true, 0L, 65_536L, 400_000L),
        "64 KB with a whole-percent change notifies");
    // fragmented loopback server: 20 KB first, then the rest — the old code notified at 20 KB
    final int len = 200_000;
    final byte[] bytes = new byte[len];
    for (int i = 0; i < len; i++) bytes[i] = (byte) ((i * 17 + 3) & 0xff);
    final String sha = AppUpdater.sha256Hex(bytes);
    File base = new File(System.getProperty("java.io.tmpdir"), "padguard-v039-frag-" + System.nanoTime());
    check(base.mkdirs() || base.isDirectory(), "v0.3.9 fragmented progress scratch dir");
    try (final ServerSocket ss = new ServerSocket(0)) {
      final int port = ss.getLocalPort();
      Thread server = new Thread(new Runnable() {
        @Override public void run() {
          try (java.net.Socket sock = ss.accept()) {
            java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(sock.getInputStream(), StandardCharsets.ISO_8859_1));
            if (br.readLine() == null) return;
            OutputStream out = sock.getOutputStream();
            out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + len + "\r\nConnection: close\r\n\r\n")
                .getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
            Thread.sleep(40);
            for (int off = 0; off < len; off += 20_000) {
              out.write(bytes, off, Math.min(20_000, len - off));
              out.flush();
              Thread.sleep(3);
            }
          } catch (Exception ignored) {
          }
        }
      });
      server.setDaemon(true);
      server.start();
      File dst = new File(base, "PadGuard-0.3.9-frag.apk");
      final List<String> events = new ArrayList<>();
      AppUpdater.ProgressListener listener = new AppUpdater.ProgressListener() {
        @Override public void onProgress(long done, long total) { events.add(done + "/" + total); }
      };
      AppUpdater.DownloadResult r = AppUpdater.downloadWithRetries(
          "http://127.0.0.1:" + port + "/frag", dst, sha, len, listener, null, 3,
          new AppUpdater.Sleeper() { @Override public void sleep(long ms) {} }, null,
          AppUpdater.downloadDeadline(System.nanoTime()));
      boolean shape = r.ok && events.size() >= 3
          && events.get(0).equals("0/" + len) && events.get(events.size() - 1).equals(len + "/" + len);
      long prev = -1L;
      for (int i = 0; shape && i < events.size(); i++) {
        String[] dt = events.get(i).split("/");
        long d = Long.parseLong(dt[0]);
        long tot = Long.parseLong(dt[1]);
        if (tot != len || d < prev) shape = false;
        if (i > 0 && i < events.size() - 1 && d - prev < AppUpdater.PROGRESS_MIN_STEP_BYTES) shape = false;
        prev = d;
      }
      check(shape, "v0.3.9 progress regression: with a 20 KB first chunk the first notice waits for >= 64 KB: " + events);
      check(dst.isFile() && dst.length() == len, "the fragmented 200,000 B download verified");
      try { ss.close(); } catch (IOException ignored) {}
    }
  }

  /**
   * v0.3.9 live verification (2026-12-30, real GitHub responses): 0.3.8 -> v0.3.9 in 918 ms
   * inside the 16 s budget, 0.3.9 up to date, the real signed 302 Location (947 chars Java,
   * 947 chars curl) passing the download policy, 749,540 bytes in 700 ms via the real 302 with
   * 13 throttled progress events and 11 TalkBack buckets, 0 retries, and the v0.3.9 shapes
   * (stats line, SHA prefix summary, long-press copy hint, record-area compression).
   */
  private static void v039Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.9 User-Agent");
    check(LIVE_LOCATION_039.length() == 947, "v0.3.9 live 302 Location is 947 chars");
    check(LIVE_LOCATION_039.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_039.contains("PadGuard-0.3.9.apk")
            && LIVE_LOCATION_039.contains("response-content-disposition=attachment"),
        "v0.3.9 live Location points at the signed release-assets host for PadGuard-0.3.9.apk");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_039) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_039),
        "v0.3.9: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_038) && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_037),
        "the real signed v0.3.8 / v0.3.7 Locations still pass");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.3.9/PadGuard-0.3.9.apk",
        AppUpdater.fallbackRelease("v0.3.9").apkUrl,
        "fallbackRelease(v0.3.9) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.9.md");
    check(notes.contains("947자") && notes.contains("918 ms") && notes.contains("700 ms")
            && notes.contains("13회") && notes.contains("11회") && notes.contains("TalkBack")
            && notes.contains("749,540") && notes.contains("LIVE_LOCATION_039")
            && notes.contains("08a17368523b3d60") && notes.contains("c3d7f12dcdb1c68a")
            && notes.contains("최근 3건 중 성공 1건 (33%) · 평균 449 ms")
            && notes.contains("SHA 기대 08a17368… · 실제 c3d7f12d…")
            && notes.contains("확인 5건(성공률 60%) · 다운로드 3건(성공률 33%)")
            && notes.contains("137자"),
        "v0.3.9 release notes record the measured live Location, size, elapsed ms, progress events, stats line, SHA summary and compression shapes");
    // live-shaped v0.3.9 records: stats line, SHA prefixes, long-press hint, compression summary
    long now = 1_798_560_000_000L;
    String dl = DownloadHistory.append("", "ok", now - 3000, 305L, "PadGuard-0.3.9.apk", "");
    dl = DownloadHistory.append(dl, "space", now - 2000, 40L, "", "No space left on device");
    dl = DownloadHistory.append(dl, "failed", now - 1000, 1003L, "", "HTTP 503");
    List<DownloadHistory.Record> live = DownloadHistory.parse(dl);
    check(live.size() == 3 && "최근 3건 중 성공 1건 (33%) · 평균 449 ms".equals(DownloadHistory.statsLine(live)),
        "live-shaped download history stats line: " + DownloadHistory.statsLine(live));
    DownloadHistory.Record fr = live.get(0);
    check("다운로드 실패 상세 · HTTP 5xx".equals(DownloadHistory.detailTitle(fr))
            && "다운로드 실패 상세 · 저장 공간 부족".equals(DownloadHistory.detailTitle(live.get(1)))
            && DownloadHistory.detailRowA11y(fr, "12-30 00:20")
                .endsWith("길게 눌러 상세를 복사합니다")
            && DownloadHistory.retryable(fr),
        "live download failure titles (HTTP 503 · space), long-press copy TalkBack and retry eligibility");
    String shaLive = DownloadHistory.append("", "sha", now - 500, 810L, "", "SHA-256 mismatch",
        "08a17368523b3d60", "c3d7f12dcdb1c68a");
    DownloadHistory.Record shaRec = DownloadHistory.parse(shaLive).get(0);
    String shaBody = DownloadHistory.detailMessage(shaRec, "12-30 00:20");
    check(shaLive.contains("\"shaWant\":\"08a17368523b3d60\"")
            && shaLive.contains("\"shaGot\":\"c3d7f12dcdb1c68a\"")
            && shaBody.contains("SHA 기대 08a17368… · 실제 c3d7f12d…")
            && shaBody.length() == 134 && !shaBody.contains("08a17368523b3d607db54aa1b015cba1"),
        "live-shaped SHA failure keeps 16 hex per side and shows the body with the localized checksum-mismatch reason and masked prefixes (v0.3.13: 134 chars with the class name on the result line, was 128): " + shaBody.length());
    List<UpdateHistory.Record> checks5 = new ArrayList<>();
    for (int i = 0; i < 5; i++) checks5.add(new UpdateHistory.Record(i % 2 == 0, now - i * 1000L, i % 2 == 0 ? "" : "HTTP 403", 120L));
    check(UpdateHistory.recordsCompressible(checks5, live)
            && "확인 5건(성공률 60%) · 다운로드 3건(성공률 33%)".equals(UpdateHistory.recordsSummary(checks5, live))
            && "기록 펼치기".equals(UpdateHistory.recordsToggleLabel(false))
            && "기록 접기".equals(UpdateHistory.recordsToggleLabel(true))
            && "기록 요약, 확인 5건 · 다운로드 3건, 기록 펼치기".equals(UpdateHistory.recordsToggleA11y(checks5, live, false)),
        "live-shaped record area compression: summary line + toggle labels + TalkBack");
  }


  /**
   * v0.3.10: average-speed ETA + chunked decimal size (UpdateProgress), damaged .sha256 asset causes
   * (parseSha256Asset), checksum / digest / damaged-asset labels, pending summary + [파일 지우기] +
   * deletePendingFile (symlink link-only, directory preserved), success detail, download filter
   * chips, records-only share body and the strict integer-literal `at` boundary.
   */
  private static void v0310Progress() throws Exception {
    Lang.setActive("ko");
    final long t0 = 1_798_560_000_000L;
    final String h = "f143b8e059ef43bdb9cf801b7c32b3b5068018a01bc7f50ff6aa5c964d831146";

    // ---- 1. ETA + chunked decimal size
    check(UpdateProgress.ETA_MIN_ELAPSED_MS == 1_000L && UpdateProgress.ETA_MAX_SECONDS == 3_600L,
        "v0.3.10 ETA bounds (1 s minimum elapsed, 1 h cap)");
    eq(-1L, UpdateProgress.etaSeconds(0L, 1_000L, 2_000L), "eta: nothing received yet -> omitted");
    eq(-1L, UpdateProgress.etaSeconds(500L, 0L, 2_000L), "eta: unknown total (0) -> omitted");
    eq(-1L, UpdateProgress.etaSeconds(500L, -1L, 2_000L), "eta: unknown total (-1) -> omitted");
    eq(-1L, UpdateProgress.etaSeconds(1_000L, 1_000L, 2_000L), "eta: finished -> omitted");
    eq(-1L, UpdateProgress.etaSeconds(1_500L, 1_000L, 2_000L), "eta: done past total -> omitted");
    eq(-1L, UpdateProgress.etaSeconds(500L, 1_000L, 999L), "eta: less than 1 s elapsed -> omitted");
    eq(-1L, UpdateProgress.etaSeconds(500L, 1_000L, -5L), "eta: negative elapsed -> omitted");
    eq(1L, UpdateProgress.etaSeconds(500_000L, 1_000_000L, 1_000L), "eta: 500 KB in 1 s -> 1 s left");
    eq(3L, UpdateProgress.etaSeconds(300_000L, 1_000_000L, 1_000L), "eta: 700 KB left at 300 KB/s -> ceil 3 s");
    eq(63L, UpdateProgress.etaSeconds(10_000L, 640_000L, 1_000L), "eta: 10 KB/s of 640 KB -> 63 s");
    eq(-1L, UpdateProgress.etaSeconds(1L, 10_000_000L, 1_000L), "eta: above 1 h -> omitted");
    eq(1L, UpdateProgress.etaSeconds(5_000_000_000L, 10_000_000_000L, 1_000L),
        "eta: multi-GB byte counts cannot overflow");
    eq("남은 시간 약 3초", UpdateProgress.etaText(300_000L, 1_000_000L, 1_000L), "ko ETA sentence");
    eq("", UpdateProgress.etaText(300_000L, 1_000_000L, 500L), "etaText of an omitted estimate is empty");
    Lang.setActive("en");
    check(UpdateProgress.etaText(300_000L, 1_000_000L, 1_000L).contains("3 s"), "en ETA sentence");
    Lang.setActive("ru");
    check(UpdateProgress.etaText(300_000L, 1_000_000L, 1_000L).contains("3"), "ru ETA sentence");
    Lang.setActive("ko");
    eq("45% · 630 KB / 1.39 MB", UpdateProgress.progressBody(630_000L, 1_390_746L, 500L),
        "progressBody before 1 s: no ETA, existing format unchanged");
    eq("45% · 630 KB / 1.39 MB · 남은 시간 약 2초",
        UpdateProgress.progressBody(630_000L, 1_390_746L, 1_000L),
        "progressBody with a known total adds the average-speed ETA");
    eq("45% · 630 KB / 1.39 MB", UpdateProgress.progressBody(630_000L, 1_390_746L, 0L),
        "progressBody with elapsed 0 (retry attempt) omits the ETA");
    eq("621 KB", UpdateProgress.progressBody(621_000L, -1L, 1_000L), "chunked body: decimal received size");
    eq("1.41 MB", UpdateProgress.progressBody(1_410_000L, 0L, 1_000L), "chunked body: decimal MB at 1 MB+");
    eq("0 B", UpdateProgress.progressBody(0L, -1L, 0L), "chunked body at 0 bytes: 0 B");
    eq("999.60 KB", UpdateProgress.size(999_600L), "size never prints 1000 KB — formatBytes keeps 999.60 KB");
    eq("1.00 MB", UpdateProgress.size(999_996L), "size promotes 999,996 B to 1.00 MB");
    eq("999 KB", UpdateProgress.size(999_499L), "size stays 999 KB just below the promotion point");

    // ---- 2. damaged .sha256 asset causes
    AppUpdater.ShaAsset good = AppUpdater.parseSha256Asset(h + "  PadGuard-0.3.10.apk\n");
    check(good.ok() && h.equals(good.digest) && good.cause.isEmpty(),
        "a valid checksum line returns the digest with an empty cause");
    check(h.equals(AppUpdater.parseSha256File(h + "  PadGuard-0.3.10.apk\n")),
        "parseSha256File still returns the same digest through parseSha256Asset");
    eq("len65", AppUpdater.parseSha256Asset(h + "a").cause, "65-hex run -> len65");
    eq("len65", AppUpdater.parseSha256Asset("sha256:" + h + "a").cause, "sha256: + 65 hex -> len65");
    eq("len65", AppUpdater.parseSha256Asset(h + "\n" + rep('a', 65)).cause, "a later 65-hex line -> len65");
    eq("name", AppUpdater.parseSha256Asset("PadGuard-0.3.10.apk " + h).cause, "digest after a label -> name");
    eq("name", AppUpdater.parseSha256Asset("zz" + h + "  PadGuard-0.3.10.apk").cause, "digest inside a token -> name");
    eq("name", AppUpdater.parseSha256Asset(h + "\nPadGuard " + h).cause, "digest embedded on a later line -> name");
    eq("two", AppUpdater.parseSha256Asset(h + "\n" + rep('a', 64)).cause, "two different valid digests -> two");
    eq("empty", AppUpdater.parseSha256Asset("").cause, "empty text -> empty");
    eq("empty", AppUpdater.parseSha256Asset(null).cause, "null text -> empty");
    eq("empty", AppUpdater.parseSha256Asset("  \n\t\n\uFEFF").cause, "blank-only file -> empty");
    eq("format", AppUpdater.parseSha256Asset("not a hash").cause, "garbage -> format");
    eq("format", AppUpdater.parseSha256Asset(h.substring(0, 63)).cause, "63 hex -> format");
    eq("format", AppUpdater.parseSha256Asset(h + "PadGuard-0.3.10.apk").cause, "no separator -> format");
    eq("format", AppUpdater.parseSha256Asset("sha256:" + h + " extra").cause, "sha256: digest + trailing text -> format");
    eq("format", AppUpdater.parseSha256Asset(h + "  bad\u0000name").cause, "control character in the name -> format");
    check(AppUpdater.parseSha256Asset(h + "\n" + h).ok()
            && AppUpdater.parseSha256File("\n" + h) == null,
        "the same digest twice is valid; an empty first line stays rejected as before");

    // ---- 3. labels: checksum mismatch / API digest mismatch / damaged checksum file
    eq("update_reason_sha_asset", UpdateHistory.failureReasonKey("sha-asset:len65"), "sha-asset token classification");
    eq("체크섬 파일 손상", UpdateHistory.reasonLabel("sha-asset:name"), "sha-asset label");
    eq("update_reason_digest_mismatch", UpdateHistory.failureReasonKey("digest-disagree"), "digest-disagree classification");
    eq("API 다이제스트 불일치", UpdateHistory.reasonLabel("SHA-256 asset and API digest disagree"),
        "old digest-disagree sentence classification");
    eq("update_reason_checksum_mismatch", UpdateHistory.failureReasonKey("SHA-256 mismatch"), "checksum mismatch classification");
    eq("체크섬 불일치", UpdateHistory.reasonLabel("SHA-256 mismatch"), "checksum mismatch label");
    String[] causes = {"len65", "name", "two", "empty", "format"};
    String[] causeLabels = {"65자 해시", "파일명 속 해시", "서로 다른 해시 2개", "빈 파일", "형식 오류"};
    for (int i = 0; i < causes.length; i++) {
      DownloadHistory.Record rec = new DownloadHistory.Record("sha", t0, 500L, "", "sha-asset:" + causes[i]);
      eq("다운로드 실패 상세 · 체크섬 파일 손상", DownloadHistory.detailTitle(rec),
          "damaged asset detail title (" + causes[i] + ")");
      check(DownloadHistory.detailMessage(rec, "12-30 00:20").contains("체크섬 파일 손상 · 원인: " + causeLabels[i])
              && DownloadHistory.detailMessage(rec, "12-30 00:20").contains(Lang.t("update_sha_asset_failed"))
              && !DownloadHistory.detailMessage(rec, "12-30 00:20").contains("sha-asset:"),
          "damaged asset detail shows the localized sentence and cause (" + causes[i] + ")");
      eq(Lang.t("update_dl_next_sha_asset"), DownloadHistory.nextAction(rec),
          "damaged asset next step (" + causes[i] + ")");
      check(DownloadHistory.retryable(rec), "a damaged asset failure offers [다시 다운로드] (" + causes[i] + ")");
    }
    DownloadHistory.Record digestRec = new DownloadHistory.Record(
        "sha", t0, 400L, "", "digest-disagree", "f143b8e059ef43bd", "c3d7f12dcdb1c68a");
    eq("다운로드 실패 상세 · API 다이제스트 불일치", DownloadHistory.detailTitle(digestRec),
        "digest-disagree uses its own title");
    String digestBody = DownloadHistory.detailMessage(digestRec, "12-30 00:20");
    check(digestBody.contains("API 다이제스트 불일치") && digestBody.contains("API 다이제스트 f143b8e0… · 체크섬 c3d7f12d…")
            && !digestBody.contains("SHA 기대"),
        "digest-disagree detail uses the API digest / checksum wording");
    DownloadHistory.Record shaRec = new DownloadHistory.Record(
        "sha", t0, 400L, "", "SHA-256 mismatch", "f143b8e059ef43bd", "c3d7f12dcdb1c68a");
    check("다운로드 실패 상세 · 체크섬 불일치".equals(DownloadHistory.detailTitle(shaRec))
            && DownloadHistory.detailMessage(shaRec, "12-30 00:20").contains("체크섬 불일치")
            && DownloadHistory.detailMessage(shaRec, "12-30 00:20").contains("SHA 기대 f143b8e0… · 실제 c3d7f12d…"),
        "a file hash mismatch keeps the SHA 기대 / 실제 wording and the checksum mismatch title");

    // ---- 4. pending summary + success detail + [파일 지우기]
    eq("받아 둔 업데이트 파일 · PadGuard-0.3.10.apk · 1.41 MB · SHA-256 f143b8e059ef…",
        DownloadHistory.pendingSummary("PadGuard-0.3.10.apk", 1_410_000L, h),
        "pending summary: name · decimal size · 12-hex SHA-256");
    eq("받아 둔 업데이트 파일 · PadGuard-0.3.10.apk",
        DownloadHistory.pendingSummary("PadGuard-0.3.10.apk", 0L, ""),
        "pending summary omits unknown size and digest");
    eq("", DownloadHistory.pendingSummary("", 100L, h), "pending summary of an empty name is empty");
    eq("", DownloadHistory.pendingSummary(null, 0L, null), "pending summary of null is empty");
    check(DownloadHistory.pendingSummary("ghp_abcdefgh12345678PadGuard.apk", 0L, "")
            .contains("ghp_***") && !DownloadHistory.pendingSummary("ghp_abcdefgh12345678PadGuard.apk", 0L, "")
            .contains("ghp_abcdefgh12345678"),
        "pending summary masks tokens in the file name");
    DownloadHistory.Record okRec = new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.10.apk", "");
    DownloadHistory.Record failRec = new DownloadHistory.Record("failed", t0, 1003L, "", "HTTP 503");
    DownloadHistory.Record cancelRec = new DownloadHistory.Record("canceled", t0, 62L, "", "");
    check(DownloadHistory.detailOpenable(failRec, false) && DownloadHistory.detailOpenable(failRec, true)
            && DownloadHistory.detailOpenable(okRec, true) && !DownloadHistory.detailOpenable(okRec, false)
            && !DownloadHistory.detailOpenable(cancelRec, true) && !DownloadHistory.detailOpenable(null, true),
        "detailOpenable: failures always, success only with a waiting APK, canceled never");
    eq("다운로드 성공 상세", DownloadHistory.detailTitle(okRec), "success detail title");
    eq("", DownloadHistory.detailMessage(okRec, "12-30 00:20"), "2-arg detailMessage stays failure-only");
    String okBody = DownloadHistory.detailMessage(okRec, "12-30 00:20", "PadGuard-0.3.10.apk", 749_540L, h);
    check(okBody.contains("결과 · 성공") && okBody.contains("파일 · PadGuard-0.3.10.apk")
            && okBody.contains("SHA-256 검증까지 끝난 업데이트 파일이에요.")
            && okBody.contains("받아 둔 업데이트 파일 · PadGuard-0.3.10.apk · 749.54 KB · SHA-256 f143b8e059ef…"),
        "success detail body lists time/result/file/note and the waiting-file summary block");
    String failPendingBody =
        DownloadHistory.detailMessage(failRec, "12-30 00:20", "PadGuard-0.3.10.apk", 749_540L, h);
    check(failPendingBody.contains("HTTP 503")
            && failPendingBody.contains("받아 둔 업데이트 파일 · PadGuard-0.3.10.apk · 749.54 KB · SHA-256 f143b8e059ef…")
            && failPendingBody.indexOf("받아 둔 업데이트 파일") > failPendingBody.indexOf("다음 행동"),
        "a failure detail appends the waiting-file block after the next step");
    eq("", DownloadHistory.detailMessage(cancelRec, "12-30 00:20", "PadGuard-0.3.10.apk", 10L, h),
        "a canceled record has no detail body even with a waiting APK");
    eq("성공 · 12-30 00:20 · 305 ms · PadGuard-0.3.10.apk", DownloadHistory.rowA11y(okRec, "12-30 00:20", false),
        "rowA11y without a waiting APK keeps the plain line");
    eq("성공 · 12-30 00:20 · 305 ms · PadGuard-0.3.10.apk. 탭하여 받아 둔 업데이트 파일을 자세히 봅니다. 길게 눌러 상세를 복사합니다",
        DownloadHistory.rowA11y(okRec, "12-30 00:20", true),
        "rowA11y of a successful row with a waiting APK adds the open + long-press hints");
    eq("탭하여 받아 둔 업데이트 파일을 자세히 봅니다. 길게 눌러 상세를 복사합니다",
        DownloadHistory.rowA11y(okRec, "", true), "rowA11y with a blank time never starts with \". \"");
    eq("탭하여 오류 사유와 다음 행동을 자세히 봅니다",
        DownloadHistory.detailA11y(failRec, ""), "detailA11y with a blank time keeps only the hint");
    eq("탭하여 오류 사유와 다음 행동을 자세히 봅니다. 길게 눌러 상세를 복사합니다",
        DownloadHistory.detailRowA11y(failRec, "  "), "detailRowA11y with a blank time keeps only the hints");
    check(!DownloadHistory.rowA11y(failRec, "", true).startsWith("."),
        "no TalkBack text ever starts with a separator");

    // ---- 5. download history filter chips (v0.3.11: failure-class chips)
    String dh = "";
    dh = DownloadHistory.append(dh, "ok", t0 - 3000, 305L, "PadGuard-0.3.10.apk", "");
    dh = DownloadHistory.append(dh, "canceled", t0 - 2000, 62L, "", "");
    dh = DownloadHistory.append(dh, "failed", t0 - 1000, 1003L, "", "HTTP 503");
    List<DownloadHistory.Record> dl3 = DownloadHistory.parse(dh);
    eq(3, DownloadHistory.filter(dl3, DownloadHistory.FILTER_ALL).size(), "filter 전체 keeps all 3");
    eq(1, DownloadHistory.filter(dl3, DownloadHistory.FILTER_OK).size(), "filter 성공 keeps only ok");
    eq("ok", DownloadHistory.filter(dl3, DownloadHistory.FILTER_OK).get(0).result, "filter 성공 record");
    eq(0, DownloadHistory.filter(dl3, DownloadHistory.FILTER_TIMEOUT).size(), "no timeout record in dl3");
    eq("", DownloadHistory.failureClassOf(dl3.get(2)), "HTTP 503 is unclassified (전체 only)");
    check(DownloadHistory.filter(dl3, "garbage").size() == 3
            && "all".equals(DownloadHistory.normalizeFilter(null))
            && "all".equals(DownloadHistory.normalizeFilter("bogus"))
            && "ok".equals(DownloadHistory.normalizeFilter("ok"))
            && "all".equals(DownloadHistory.normalizeFilter("fail")),
        "unknown download filter values fall back to 전체");
    eq("전체 3", DownloadHistory.chipLabel(DownloadHistory.FILTER_ALL, dl3), "전체 chip count");
    eq("성공 1", DownloadHistory.chipLabel(DownloadHistory.FILTER_OK, dl3), "성공 chip count");
    eq("전체", DownloadHistory.filterLabel(DownloadHistory.FILTER_ALL), "filter label overall");
    eq("성공", DownloadHistory.filterLabel(DownloadHistory.FILTER_OK), "filter label success");
    check(DownloadHistory.emptyFilterText(DownloadHistory.FILTER_ALL).isEmpty()
            && !DownloadHistory.emptyFilterText(DownloadHistory.FILTER_OK).isEmpty()
            && !DownloadHistory.emptyFilterText(DownloadHistory.FILTER_TIMEOUT).isEmpty(),
        "empty-filter line exists for 성공 and every failure class, not 전체");
    check(DownloadHistory.filter(null, DownloadHistory.FILTER_OK).isEmpty()
            && DownloadHistory.count(null, DownloadHistory.FILTER_ALL) == 0,
        "filter of null is empty");
    List<DownloadHistory.Record> withNull = new ArrayList<>();
    withNull.add(null);
    withNull.add(dl3.get(2));
    check(DownloadHistory.filter(withNull, DownloadHistory.FILTER_ALL).size() == 1
            && DownloadHistory.filter(withNull, DownloadHistory.FILTER_OK).size() == 1
            && dl3.size() == 3,
        "null entries are skipped and the source list is untouched");
    List<DownloadHistory.Record> spaceFail = DownloadHistory.parse(
        DownloadHistory.append("", "space", t0, 40L, "", "No space left on device"));
    eq(1, DownloadHistory.filter(spaceFail, DownloadHistory.FILTER_SPACE).size(),
        "a space failure is included in the 저장 공간 부족 filter");
    eq(0, DownloadHistory.filter(spaceFail, DownloadHistory.FILTER_OK).size(),
        "a space failure is excluded from the 성공 filter");

    // ---- 6. records-only share body
    String shareBody = DownloadHistory.shareBody(dl3);
    check(shareBody.startsWith("다운로드 기록 (최근 3건):\n")
            && shareBody.contains("\u2022 실패 · ")
            && shareBody.contains("\u2022 성공 · ")
            && shareBody.contains(" · 305 ms · PadGuard-0.3.10.apk")
            && shareBody.endsWith(DownloadHistory.statsLine(dl3))
            && !shareBody.contains("확인 기록"),
        "shareBody sends only the heading, masked download lines and the stats line");
    eq("", DownloadHistory.shareBody(null), "shareBody(null) is empty");
    eq("", DownloadHistory.shareBody(new ArrayList<DownloadHistory.Record>()), "shareBody(empty) is empty");
    eq("PadGuard v0.3.10 다운로드 기록", DownloadHistory.shareSubject("0.3.10"), "share subject");
    eq("PadGuard v0.3.10 다운로드 기록", DownloadHistory.shareSubject("v0.3.10"), "share subject strips a leading v");
    eq("PadGuard v? 다운로드 기록", DownloadHistory.shareSubject(""), "share subject of a blank version is ?");

    // ---- 7. strict integer literal `at`
    check(DownloadHistory.parse("[{\"result\":\"ok\",\"at\":1.7e12}]").isEmpty(),
        "an exponent `at` (1.7e12) is refused instead of rounded into a time");
    check(DownloadHistory.parse("[{\"result\":\"ok\",\"at\":1.9}]").isEmpty(),
        "a fractional `at` is refused");
    check(DownloadHistory.parse("[{\"result\":\"ok\",\"at\":" + t0 + "}]").size() == 1,
        "a true integer literal `at` still reads back");
    check(DownloadHistory.parse("[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":1e3}]").get(0).elapsedMs == 0L
            && DownloadHistory.parse("[{\"result\":\"ok\",\"at\":" + t0 + ",\"ms\":275}]").get(0).elapsedMs == 275L,
        "wholeElapsed still accepts only integer literal ms values");

    // ---- 8. deletePendingFile + NOFOLLOW file key/size
    File base = new File(System.getProperty("java.io.tmpdir"), "padguard-v0310-del-" + System.nanoTime());
    check(base.mkdirs() || base.isDirectory(), "v0.3.10 delete scratch dir");
    File dir = new File(base, "updates");
    check(dir.mkdirs() || dir.isDirectory(), "updates dir");
    File apk = new File(dir, "PadGuard-0.3.10.apk");
    writeText(apk, repeat('a', 120));
    String key = AppUpdater.regularFileKey(apk);
    check(!key.isEmpty() && key.startsWith("PadGuard-0.3.10.apk:120:") && AppUpdater.regularFileSize(apk) == 120L,
        "regularFileKey/Size report a real file without following links: " + key);
    check(AppUpdater.deletePendingFile(dir, "PadGuard-0.3.10.apk") && !apk.exists(),
        "deletePendingFile removes the verified pending file");
    check(AppUpdater.deletePendingFile(dir, "PadGuard-0.3.10.apk"),
        "deleting a missing pending file counts as already gone");
    File asDir = new File(dir, "PadGuard-9.9.9.apk");
    check(asDir.mkdirs() || asDir.isDirectory(), "a directory planted at a pending name");
    check(!AppUpdater.deletePendingFile(dir, "PadGuard-9.9.9.apk") && asDir.isDirectory(),
        "a real directory at the pending name is never removed");
    File keep = new File(dir, "PadGuard-1.2.3.apk");
    writeText(keep, "keep");
    check(AppUpdater.deletePendingFile(dir, "../PadGuard-1.2.3.apk") && keep.isFile(),
        "an unsafe name never deletes anything");
    check(!AppUpdater.deletePendingFile(null, "PadGuard-0.3.10.apk"),
        "deletePendingFile(null dir) refuses");
    boolean linksOk = true;
    try {
      File outside = new File(base, "outside-target.bin");
      writeText(outside, repeat('z', 64));
      File link = new File(dir, "PadGuard-8.8.8.apk");
      Files.createSymbolicLink(link.toPath(), outside.toPath());
      check(AppUpdater.regularFileKey(link).isEmpty() && AppUpdater.regularFileSize(link) == 0L,
          "regularFileKey/Size are empty for a symbolic link (never the target's size)");
      check(AppUpdater.deletePendingFile(dir, "PadGuard-8.8.8.apk")
              && !Files.exists(link.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)
              && outside.isFile() && outside.length() == 64L,
          "deletePendingFile unlinks only the symbolic link, never its target");
      File linkedDir = new File(base, "updates-link");
      Files.createSymbolicLink(linkedDir.toPath(), dir.toPath());
      File inside = new File(dir, "PadGuard-7.7.7.apk");
      writeText(inside, "x");
      check(!AppUpdater.deletePendingFile(linkedDir, "PadGuard-7.7.7.apk") && inside.isFile(),
          "a symbolic link at the updates dir itself is refused");
    } catch (UnsupportedOperationException | IOException e) {
      linksOk = false;
    }
    check(linksOk, "v0.3.10 symlink deletion tests ran on this filesystem");
  }


  /**
   * v0.3.10 live: the real GitHub release v0.3.10 shapes recorded in docs/releases/v0.3.10.md and
   * the captured 302 Location (949 chars) pinned as LIVE_LOCATION_0310.
   */
  private static void v0310Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.10 live User-Agent");
    check(LIVE_LOCATION_0310.length() == 949, "v0.3.10 live 302 Location is 949 chars");
    check(LIVE_LOCATION_0310.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_0310.contains("PadGuard-0.3.10.apk")
            && LIVE_LOCATION_0310.contains("response-content-disposition=attachment"),
        "v0.3.10 live Location points at the signed release-assets host for PadGuard-0.3.10.apk");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0310) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_0310),
        "v0.3.10: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_039) && AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_038),
        "the real signed v0.3.9 / v0.3.8 Locations still pass");
    eq("https://github.com/WaraGe/PadGuard/releases/download/v0.3.10/PadGuard-0.3.10.apk",
        AppUpdater.fallbackRelease("v0.3.10").apkUrl,
        "fallbackRelease(v0.3.10) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.10.md");
    check(notes.contains("949자") && notes.contains("559 ms") && notes.contains("406 ms")
            && notes.contains("13회") && notes.contains("11회") && notes.contains("TalkBack")
            && notes.contains("757,732") && notes.contains("LIVE_LOCATION_0310")
            && notes.contains("35d304f6384e…") && notes.contains("c3d7f12d…")
            && notes.contains("남은 시간 약 1초") && notes.contains("45% · 630 KB / 1.39 MB · 남은 시간 약 2초")
            && notes.contains("받아 둔 업데이트 파일 · PadGuard-0.3.10.apk · 757.73 KB · SHA-256 35d304f6384e…")
            && notes.contains("다운로드 성공 상세") && notes.contains("체크섬 파일 손상 · 원인: 65자 해시")
            && notes.contains("API 다이제스트 35d304f6… · 체크섬 c3d7f12d…")
            && notes.contains("전체 3 / 성공 1 / 실패 1")
            && notes.contains("최근 3건 중 성공 1건 (33%) · 평균 457 ms")
            && notes.contains("다운로드 기록 (최근 3건):") && notes.contains("18,047자"),
        "v0.3.10 release notes record the measured live Location, size, elapsed ms, progress events, ETA, pending summary, filter chips and checksum labels");
    // live-shaped v0.3.10 records
    long now = 1_798_560_000_000L;
    String uploadedSha = "35d304f6384ef7fed97d85fae8539af4039925ae5f284091f25d94c96e1fcb9b";
    String pending = DownloadHistory.pendingSummary("PadGuard-0.3.10.apk", 757_732L, uploadedSha);
    eq("받아 둔 업데이트 파일 · PadGuard-0.3.10.apk · 757.73 KB · SHA-256 35d304f6384e…", pending,
        "live pending summary line");
    DownloadHistory.Record okRec = new DownloadHistory.Record("ok", now - 3000, 305L, "PadGuard-0.3.10.apk", "");
    String okBody = DownloadHistory.detailMessage(okRec, "12-30 11:30", "PadGuard-0.3.10.apk", 757_732L, uploadedSha);
    check("다운로드 성공 상세".equals(DownloadHistory.detailTitle(okRec))
            && okBody.contains("결과 · 성공") && okBody.contains("SHA-256 검증까지 끝난 업데이트 파일이에요.")
            && okBody.contains(pending)
            && "성공 · 12-30 11:30 · 305 ms · PadGuard-0.3.10.apk. 탭하여 받아 둔 업데이트 파일을 자세히 봅니다. 길게 눌러 상세를 복사합니다"
                .equals(DownloadHistory.rowA11y(okRec, "12-30 11:30", true))
            && "탭하여 받아 둔 업데이트 파일을 자세히 봅니다. 길게 눌러 상세를 복사합니다"
                .equals(DownloadHistory.rowA11y(okRec, "", true))
            && DownloadHistory.detailOpenable(okRec, true) && !DownloadHistory.detailOpenable(okRec, false),
        "live success detail: title, body with pending summary, TalkBack row hints, detailOpenable");
    String dlh = DownloadHistory.append("", "ok", now - 3000, 305L, "PadGuard-0.3.10.apk", "");
    dlh = DownloadHistory.append(dlh, "canceled", now - 2000, 62L, "", "");
    dlh = DownloadHistory.append(dlh, "failed", now - 1000, 1003L, "", "HTTP 503");
    List<DownloadHistory.Record> live = DownloadHistory.parse(dlh);
    check(DownloadHistory.filter(live, DownloadHistory.FILTER_ALL).size() == 3
            && DownloadHistory.filter(live, DownloadHistory.FILTER_OK).size() == 1
            && "전체 3".equals(DownloadHistory.chipLabel(DownloadHistory.FILTER_ALL, live))
            && "성공 1".equals(DownloadHistory.chipLabel(DownloadHistory.FILTER_OK, live))
            && "성공한 다운로드 기록이 없습니다.".equals(DownloadHistory.emptyFilterText(DownloadHistory.FILTER_OK)),
        "live filter chips: 전체 3 / 성공 1 and the empty-success line");
    String shareBody = DownloadHistory.shareBody(live);
    check("PadGuard v0.3.10 다운로드 기록".equals(DownloadHistory.shareSubject("0.3.10"))
            && shareBody.startsWith("다운로드 기록 (최근 3건):\n")
            && shareBody.contains("\u2022 실패 · ") && shareBody.contains(" · HTTP 503")
            && shareBody.contains("\u2022 취소 · ") && shareBody.contains("\u2022 성공 · ")
            && shareBody.contains(" · 305 ms · PadGuard-0.3.10.apk")
            && shareBody.endsWith("최근 3건 중 성공 1건 (33%) · 평균 457 ms")
            && !shareBody.contains("확인 기록"),
        "live share: subject + heading + 3 masked lines + stats line only");
    DownloadHistory.Record assetRec = new DownloadHistory.Record("sha", now - 500, 500L, "", "sha-asset:len65");
    String assetBody = DownloadHistory.detailMessage(assetRec, "12-30 11:30");
    check("다운로드 실패 상세 · 체크섬 파일 손상".equals(DownloadHistory.detailTitle(assetRec))
            && assetBody.contains("체크섬 파일 손상 · 원인: 65자 해시")
            && assetBody.contains(Lang.t("update_sha_asset_failed"))
            && "게시된 체크섬 파일이 손상되었습니다. 잠시 뒤 다시 받아 보세요.".equals(DownloadHistory.nextAction(assetRec))
            && "65자 해시".equals(DownloadHistory.shaAssetCause("sha-asset:len65")),
        "live damaged .sha256 asset detail: title, cause line, next action");
    DownloadHistory.Record digestRec = new DownloadHistory.Record("sha", now - 400, 400L, "", "digest-disagree",
        uploadedSha.substring(0, 16), "c3d7f12dcdb1c68a1111222233334444");
    String digestBody = DownloadHistory.detailMessage(digestRec, "12-30 11:30");
    check("다운로드 실패 상세 · API 다이제스트 불일치".equals(DownloadHistory.detailTitle(digestRec))
            && digestBody.contains("API 다이제스트 35d304f6… · 체크섬 c3d7f12d…")
            && !digestBody.contains(uploadedSha),
        "live digest-disagree detail keeps both 8-hex prefixes and hides the full digest");
    DownloadHistory.Record mismatchRec = new DownloadHistory.Record("sha", now - 300, 400L, "", "SHA-256 mismatch",
        uploadedSha.substring(0, 16), "c3d7f12dcdb1c68a1111222233334444");
    check("다운로드 실패 상세 · 체크섬 불일치".equals(DownloadHistory.detailTitle(mismatchRec))
            && "체크섬 불일치".equals(UpdateHistory.reasonLabel("SHA-256 mismatch"))
            && "API 다이제스트 불일치".equals(UpdateHistory.reasonLabel("digest-disagree"))
            && "체크섬 파일 손상".equals(UpdateHistory.reasonLabel("sha-asset:name")),
        "live checksum / digest / damaged-asset labels");
    check("남은 시간 약 1초".equals(UpdateProgress.etaText(378_866L, 757_732L, 1_000L))
            && "".equals(UpdateProgress.etaText(378_866L, 757_732L, 500L))
            && "45% · 630 KB / 1.39 MB · 남은 시간 약 2초".equals(UpdateProgress.progressBody(630_000L, 1_390_746L, 1_000L))
            && "621 KB".equals(UpdateProgress.progressBody(621_000L, -1L, 1_000L))
            && "1.41 MB".equals(UpdateProgress.progressBody(1_410_000L, 0L, 1_000L)),
        "live ETA fixture: hidden under 1 s, 남은 시간 약 1초 at 1 s, chunked decimal sizes");
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      check(!Lang.f("update_download_eta", "2").contains("%1$")
              && !Lang.t(code, "update_dl_delete_btn").equals("update_dl_delete_btn")
              && !Lang.t(code, "update_dl_share_btn").equals("update_dl_share_btn")
              && !Lang.t(code, "update_reason_sha_asset").equals("update_reason_sha_asset"),
          code + " live samples fill all new slots");
    }
    Lang.setActive("ko");
    check("남은 시간 약 2초".equals(Lang.f("update_download_eta", "2"))
            && "파일 지우기".equals(Lang.t("update_dl_delete_btn"))
            && "공유".equals(Lang.t("update_dl_share_btn"))
            && "체크섬 파일 손상".equals(Lang.t("update_reason_sha_asset")),
        "ko live samples match the recorded output");
  }

  /**
   * v0.3.11: SignerCache (NOFOLLOW key, hits/misses, clear, link / empty / oversized refusal),
   * EtaWindow edge cases and the cloud-free filter persistence helpers.
   */
  private static void v0311Progress() throws Exception {
    Lang.setActive("ko");
    // ---- SignerCache
    File base = new File(System.getProperty("java.io.tmpdir"), "padguard-v0311-signer-" + System.nanoTime());
    check(base.mkdirs() || base.isDirectory(), "v0.3.11 signer scratch dir");
    File apk = new File(base, "PadGuard-0.3.11.apk");
    writeText(apk, repeat('a', 2048));
    AppUpdater.SignerCache cache = new AppUpdater.SignerCache();
    check(cache.get(apk) == null && cache.hits == 0 && cache.misses == 0,
        "an empty SignerCache misses without counting a hit");
    cache.put(apk, "612dfbf9\u202632948c", InstallCheck.SIGNER_STATE_MATCH);
    check(cache.misses == 1, "put counts one miss");
    AppUpdater.SignerCache.Entry e1 = cache.get(apk);
    check(e1 != null && "612dfbf9\u202632948c".equals(e1.fingerprint) && e1.state == InstallCheck.SIGNER_STATE_MATCH
            && cache.hits == 1 && cache.misses == 1,
        "get returns the cached fingerprint and state and counts a hit");
    // content length change -> new key -> miss
    writeText(apk, repeat('a', 4096));
    check(cache.get(apk) == null, "a changed size (new file key) misses the cache");
    cache.put(apk, "612dfbf9\u202632948c", InstallCheck.SIGNER_STATE_MISMATCH);
    check(cache.get(apk) != null && cache.get(apk).state == InstallCheck.SIGNER_STATE_MISMATCH && cache.misses == 2,
        "the second put replaces the entry");
    cache.clear();
    check(cache.get(apk) == null, "clear() forgets the entry");
    // empty file and missing file are never cached
    File empty = new File(base, "PadGuard-0.0.0.apk");
    writeText(empty, "");
    cache.put(empty, "612dfbf9\u202632948c", 1);
    check(cache.misses == 2 && cache.get(empty) == null, "an empty file is never cached");
    cache.put(new File(base, "missing.apk"), "612dfbf9\u202632948c", 1);
    check(cache.misses == 2, "a missing file is never cached");
    // symlink to the real apk is refused
    boolean linksOk = true;
    try {
      File link = new File(base, "PadGuard-link.apk");
      Files.createSymbolicLink(link.toPath(), apk.toPath());
      AppUpdater.SignerCache.Entry none = null;
      cache.put(link, "612dfbf9\u202632948c", InstallCheck.SIGNER_STATE_MATCH);
      none = cache.get(link);
      check(none == null && !AppUpdater.SignerCache.cacheKey(link).startsWith(link.getAbsolutePath()),
          "a symbolic link is never cached or hit (NOFOLLOW)");
    } catch (UnsupportedOperationException | IOException ex) {
      linksOk = false;
    }
    check(linksOk, "v0.3.11 signer symlink test ran on this filesystem");
    // ---- EtaWindow edge cases
    UpdateProgress.EtaWindow w = new UpdateProgress.EtaWindow();
    w.add(-5L, 100L);
    w.add(100L, -1L);
    check(w.size() == 0, "negative samples are ignored");
    w.add(500_000L, 1000L);
    eq(-1L, w.etaSeconds(0L), "unknown total has no estimate");
    eq(-1L, w.etaSeconds(500_000L), "a finished total has no estimate");
    w.reset();
    w.add(0L, 0L);
    w.add(100L, 1000L);
    w.add(100L, 2000L);
    w.add(100L, 3000L);
    w.add(100L, 5000L);
    // 100 B over 5 s -> 0.02 B/ms -> 900 KB / 0.02 ~ 45,000 s > 1 h -> omitted
    eq(-1L, w.etaSeconds(1_000_000L), "an estimate above one hour is omitted even from the window");
    // huge byte counts never overflow (double ratio)
    w.reset();
    w.add(0L, 0L);
    w.add(3_000_000_000L, 2000L);
    // 1.5 GB/s -> 1e12 remaining / 1.5e6 B/s... remaining 9e12 B at 1.5 B/us -> 6e12 ms > 1 h -> omitted
    eq(-1L, w.etaSeconds(9_000_000_000_000L), "huge byte counts do not overflow the window ETA");
    check(!UpdateProgress.progressBody(0L, 1_000_000L, w, 2000L).contains("남은 시간"),
        "0 B progress body has no remaining-time text");
    // ---- filter helpers are cloud-free and strict
    DownloadHistory.Record r = new DownloadHistory.Record("failed", 1_798_600_000_000L, 900L, "", "HTTP 403");
    String j = DownloadHistory.append("", "failed", 1_798_600_000_000L, 900L, "", "HTTP 403");
    List<DownloadHistory.Record> one = DownloadHistory.parse(j);
    check(DownloadHistory.filter(one, DownloadHistory.FILTER_HTTP_403).size() == 1
            && DownloadHistory.visibleFilters(one, DownloadHistory.FILTER_ALL).toString().equals("[all, ok, http403]")
            && DownloadHistory.effectiveFilter(DownloadHistory.FILTER_HTTP_403, one).equals(DownloadHistory.FILTER_HTTP_403)
            && DownloadHistory.effectiveFilter(DownloadHistory.FILTER_TIMEOUT, one).equals(DownloadHistory.FILTER_ALL),
        "filter helpers: HTTP 403 visible, dead class filters fall back to 전체");
    check(DownloadHistory.countsLine(one).equals("성공 0 · 취소 0 · 실패 1 · HTTP 403 ×1"),
        "counts line of a single HTTP 403 failure: " + DownloadHistory.countsLine(one));
    check(DownloadHistory.newestFailureLabel(one).equals("HTTP 403 (한도 초과·접근 거부)"),
        "newest failure label of an HTTP 403 record");
    // ---- filter pref value is bounded and canonical
    for (String bad : new String[] {null, "", " ", "ALL", "ok ", "ok\n", "fail", repeat('a', 17), "timeout;drop"}) {
      check(DownloadHistory.sanitizeStoredFilter(bad).isEmpty(), "bad stored filter rejected: [" + bad + "]");
    }
    for (int i = 0; i < DownloadHistory.filterCount(); i++) {
      String k = DownloadHistory.filterKeyAt(i);
      check(k.equals(DownloadHistory.sanitizeStoredFilter(k)) && k.equals(DownloadHistory.normalizeFilter(k)),
          "stored filter round-trips: " + k);
    }
    Lang.setActive("ko");
  }

  /**
   * v0.3.11 live: the real GitHub release v0.3.11 shapes recorded in docs/releases/v0.3.11.md and
   * the captured 302 Location pinned as LIVE_LOCATION_0311.
   */
  private static void v0311Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.11 live User-Agent");
    check(LIVE_LOCATION_0311.length() == LIVE_LOCATION_0311_LEN, "v0.3.11 live 302 Location length pinned");
    check(LIVE_LOCATION_0311.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_0311.contains("PadGuard-0.3.11.apk")
            && LIVE_LOCATION_0311.contains("response-content-disposition=attachment"),
        "v0.3.11 live 302 Location points at the signed release asset");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0311) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_0311),
        "v0.3.11: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    AppUpdater.Release fallback = AppUpdater.fallbackRelease("v0.3.11");
    check(fallback.apkUrl.endsWith("/v0.3.11/PadGuard-0.3.11.apk"), "fallbackRelease(v0.3.11) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.11.md");
    check(notes.contains(LIVE_LOCATION_0311) && notes.contains("1213키") && notes.contains("v0.3.12")
            && notes.contains("실기기 미검증"),
        "v0.3.11 release notes record the measured live Location, key count, next candidates and device caveat");
    Lang.setActive("ko");
  }

  /**
   * v0.3.12: ten-record histories with the 16,384-char JSON cap, drop-oldest guard, HTTP 5xx ·
   * 그 밖의 실패 classification (every failure in exactly one class), success-rate trend lines,
   * [진단 공유] header counts + trend, effectiveFilter parity and the check filter pref.
   */
  private static void v0312Progress() throws Exception {
    Lang.setActive("ko");
    long t0 = 1_798_600_000_000L;
    // ---- 1. ten-record download round-trip with every field
    String dh = "";
    for (int i = 0; i < 12; i++) {
      dh = DownloadHistory.append(dh, i % 3 == 0 ? "ok" : (i % 3 == 1 ? "failed" : "sha"), t0 + i * 1000L,
          100L + i, i % 3 == 0 ? "PadGuard-0.3.12.apk" : "", i % 3 == 1 ? "HTTP 503" : "SHA-256 mismatch",
          "0123456789abcdef", "fedcba9876543210");
    }
    List<DownloadHistory.Record> dl = DownloadHistory.parse(dh);
    eq(10, dl.size(), "twelve download outcomes keep ten");
    check(dl.get(0).atMs == t0 + 11000L && dl.get(0).elapsedMs == 111L && dl.get(0).result.equals("sha")
            && dl.get(0).shaExpected.equals("0123456789abcdef") && dl.get(0).shaActual.equals("fedcba9876543210")
            && dl.get(9).atMs == t0 + 2000L,
        "the newest download record keeps ms / detail / sha prefixes and the oldest two dropped");
    check(dh.length() <= DownloadHistory.MAX_RAW_CHARS && dh.contains("\"ms\":111"),
        "ten download records serialize inside 16,384 chars");
    // invalidity guard: invalid append keeps the stored text
    String frozen = DownloadHistory.append(dh, "bogus", t0 + 99000L, 1L, "x.apk", "");
    eq(dh, frozen, "an invalid download outcome leaves the ten-record history unchanged");
    // legacy 3-record download JSON
    String legacy3 = "[{\"result\":\"failed\",\"at\":" + (t0 - 1000) + ",\"detail\":\"HTTP 403\"},"
        + "{\"result\":\"ok\",\"at\":" + (t0 - 2000) + ",\"ms\":275,\"file\":\"PadGuard-0.3.9.apk\"},"
        + "{\"result\":\"canceled\",\"at\":" + (t0 - 3000) + "}]";
    eq(3, DownloadHistory.parse(legacy3).size(), "a v0.3.11 three-record download history reads unchanged");
    eq(4, DownloadHistory.parse(DownloadHistory.append(legacy3, "ok", t0, 300L, "PadGuard-0.3.12.apk", "")).size(),
        "a new outcome grows the old three to four");

    // ---- 2. ten-record check round-trip + legacy five + drop-oldest guard source
    String ch = "";
    for (int i = 0; i < 12; i++) {
      ch = UpdateHistory.append(ch, i % 4 != 0, t0 + i * 1000L, i % 4 == 0 ? "HTTP 403" : "", 800L + i);
    }
    List<UpdateHistory.Record> checks = UpdateHistory.parse(ch);
    eq(10, checks.size(), "twelve check outcomes keep ten");
    check(checks.get(0).atMs == t0 + 11000L && checks.get(0).elapsedMs == 811L && checks.get(0).ok
            && checks.get(9).atMs == t0 + 2000L,
        "the newest check record keeps its ms and the oldest two dropped");
    check(ch.length() <= UpdateHistory.MAX_RAW_CHARS, "ten check records serialize inside 16,384 chars");
    String legacy5 = "";
    for (int i = 0; i < 5; i++) legacy5 = UpdateHistory.append(legacy5, i % 2 == 0, t0 - i * 1000L, i % 2 == 0 ? "" : "timeout", 100L);
    eq(5, UpdateHistory.parse(legacy5).size(), "a v0.3.11 five-record check history reads unchanged");
    eq(6, UpdateHistory.parse(UpdateHistory.append(legacy5, true, t0 + 1000L, "", 100L)).size(),
        "a new check grows the old five to six");
    String uh = read("src/dev/warage/padguard/UpdateHistory.java");
    String dhs = read("src/dev/warage/padguard/DownloadHistory.java");
    check(uh.contains("public static final int MAX_RECORDS = 10;")
            && uh.contains("public static final int MAX_RAW_CHARS = 16384;")
            && uh.contains("while (json.length() > MAX_RAW_CHARS && all.size() > 1) {")
            && uh.contains("return json.length() <= MAX_RAW_CHARS ? json : \"\";")
            && dhs.contains("public static final int MAX_RECORDS = 10;")
            && dhs.contains("public static final int MAX_RAW_CHARS = 16384;")
            && dhs.contains("while (json.length() > MAX_RAW_CHARS && all.size() > 1) {")
            && dhs.contains("return json.length() <= MAX_RAW_CHARS ? json : \"\";"),
        "both histories cap at ten records / 16,384 chars and drop the oldest when a serialized value overflows");
    // ten worst-case quoted check records still round-trip
    String hostile = "\"q\" \\ " + rep('w', 400);
    String big = "";
    for (int i = 0; i < 10; i++) big = UpdateHistory.append(big, false, t0 + i * 1000L, hostile, 100L + i);
    check(big.length() <= UpdateHistory.MAX_RAW_CHARS && UpdateHistory.parse(big).size() == 10
            && UpdateHistory.parse(big).get(0).atMs == t0 + 9000L,
        "ten worst-case quoted check records fit 16,384 chars and round-trip: " + big.length());

    // ---- 3. strict time parsing (true JSON integer literals only)
    check(UpdateHistory.parse("[{\"ok\":true,\"at\":1798600000000}]").size() == 1
            && DownloadHistory.parse("[{\"result\":\"ok\",\"at\":1798600000000}]").size() == 1,
        "integer-literal times parse in both histories");
    for (String bad : new String[] {"1e12", "1.7e12", "1798600000000.0", "1.5", "0", "-5", "1e300", "\"1798600000000\""}) {
      check(UpdateHistory.parse("[{\"ok\":true,\"at\":" + bad + "}]").isEmpty(),
          "UpdateHistory refuses a non-integer-literal time: " + bad);
      check(DownloadHistory.parse("[{\"result\":\"ok\",\"at\":" + bad + "}]").isEmpty(),
          "DownloadHistory refuses a non-integer-literal time: " + bad);
    }

    // ---- 4. HTTP 5xx · 그 밖의 실패 classification on live-shaped reasons (1:1)
    String[][] cases = {
        {"HTTP 403", "http403"}, {"HTTP 500", "http5xx"}, {"HTTP 503", "http5xx"}, {"HTTP 599", "http5xx"},
        {"HTTP 500 / timed out", "http5xx"}, {"HTTP 403 / timeout", "http403"}, {"connect timed out", "timeout"},
        {"SHA-256 mismatch", "checksum"}, {"digest-disagree", "checksum"}, {"sha-asset:len65", "shaasset"},
        {"No space left on device", "space"}, {"HTTP 404", "other"}, {"HTTP 408", "other"},
        {"Unable to resolve host api.github.com", "other"}, {"SSL handshake failed", "tls"},
        {"invalid release json", "other"}, {"blocked redirect", "other"}, {"weird failure", "other"}, {"", "other"}};
    for (String[] c : cases) {
      String res = c[1].equals("checksum") || c[1].equals("shaasset") ? "sha" : (c[1].equals("space") ? "space" : "failed");
      DownloadHistory.Record r = new DownloadHistory.Record(res, t0, 100L, "", c[0]);
      eq(c[1], DownloadHistory.failureClassOf(r), "failureClassOf(" + c[0] + ", " + res + ")");
    }
    eq("", DownloadHistory.failureClassOf(new DownloadHistory.Record("ok", t0, 100L, "a.apk", "")), "ok has no class");
    eq("", DownloadHistory.failureClassOf(new DownloadHistory.Record("canceled", t0, 100L, "", "")), "canceled has no class");
    List<DownloadHistory.Record> mixed = new ArrayList<>();
    mixed.add(new DownloadHistory.Record("ok", t0, 300L, "PadGuard-0.3.12.apk", ""));
    mixed.add(new DownloadHistory.Record("canceled", t0, 60L, "", ""));
    mixed.add(new DownloadHistory.Record("failed", t0, 900L, "", "HTTP 403"));
    mixed.add(new DownloadHistory.Record("failed", t0, 900L, "", "HTTP 503"));
    mixed.add(new DownloadHistory.Record("failed", t0, 1200L, "", "connect timed out"));
    mixed.add(new DownloadHistory.Record("sha", t0, 500L, "", "SHA-256 mismatch", "0123456789abcdef", "fedcba9876543210"));
    mixed.add(new DownloadHistory.Record("sha", t0, 600L, "", "sha-asset:len65"));
    mixed.add(new DownloadHistory.Record("space", t0, 700L, "", "No space left on device"));
    mixed.add(new DownloadHistory.Record("failed", t0, 800L, "", "HTTP 404"));
    int classSum = 0;
    for (int k = 2; k < DownloadHistory.filterCount(); k++) classSum += DownloadHistory.count(mixed, DownloadHistory.filterKeyAt(k));
    eq(7, classSum, "seven failures in the mixed list count exactly once across the seven class chips");
    eq(10, DownloadHistory.filterCount(), "ten download filter keys");
    eq("[all, ok, http403, http5xx, timeout, checksum, shaasset, space, other]",
        DownloadHistory.visibleFilters(mixed, "all").toString(), "every class has its chip in chip order");
    eq("all", DownloadHistory.effectiveFilter("timeout", java.util.Arrays.asList(new DownloadHistory.Record("failed", t0, 1L, "", "HTTP 403"))),
        "a vanished class filter falls back to 전체");
    eq("timeout", DownloadHistory.effectiveFilter("timeout", new ArrayList<DownloadHistory.Record>()),
        "an empty history keeps the restored filter");
    eq("ok", DownloadHistory.effectiveFilter("ok", new ArrayList<DownloadHistory.Record>()),
        "an empty history keeps 성공");
    eq("ok", DownloadHistory.effectiveFilter("ok", java.util.Arrays.asList(new DownloadHistory.Record("failed", t0, 1L, "", "HTTP 403"))),
        "성공 with 0 successes stays selected");
    eq("failure", UpdateHistory.effectiveFilter("failure", new ArrayList<UpdateHistory.Record>()),
        "check effectiveFilter keeps a restored filter on an empty history");
    eq("success", UpdateHistory.effectiveFilter("success", java.util.Arrays.asList(new UpdateHistory.Record(false, t0, "HTTP 403"))),
        "check effectiveFilter keeps 성공 even with 0 successes");
    eq("all", UpdateHistory.effectiveFilter("bogus", null), "check effectiveFilter unknown -> 전체");

    // ---- 5. trend lines on the ten-record window
    eq("성공률 추세 · 이전 3건 33% → 최신 1건 100% (상승)",
        DownloadHistory.trendLine(java.util.Arrays.asList(
            new DownloadHistory.Record("ok", t0, 100L, "a.apk", ""),
            new DownloadHistory.Record("ok", t0 - 1000, 100L, "a.apk", ""),
            new DownloadHistory.Record("failed", t0 - 2000, 100L, "", "HTTP 503"),
            new DownloadHistory.Record("failed", t0 - 3000, 100L, "", "HTTP 503"))),
        "download trend up over 4 records");
    eq("성공률 추세 · 이전 1건 100% → 최신 1건 0% (하락)",
        DownloadHistory.trendLine(java.util.Arrays.asList(
            new DownloadHistory.Record("failed", t0, 100L, "", "HTTP 503"),
            new DownloadHistory.Record("ok", t0 - 1000, 100L, "a.apk", ""))),
        "download trend down");
    eq("성공률 추세 · 이전 1건 100% → 최신 1건 100% (유지)",
        DownloadHistory.trendLine(java.util.Arrays.asList(
            new DownloadHistory.Record("ok", t0, 100L, "a.apk", ""),
            new DownloadHistory.Record("ok", t0 - 1000, 100L, "a.apk", ""))),
        "download trend same");
    eq("", DownloadHistory.trendLine(java.util.Arrays.asList(new DownloadHistory.Record("ok", t0, 100L, "a.apk", ""))),
        "one download record has no trend");
    // twelve-record list uses only the newest ten (the two oldest failures do not count)
    List<UpdateHistory.Record> twelveChecks = new ArrayList<>();
    for (int i = 0; i < 12; i++) {
      twelveChecks.add(new UpdateHistory.Record(i < 10, t0 - i * 1000L, i < 10 ? "" : "HTTP 403", 100L));
    }
    eq("확인 성공률 추세 · 이전 9건 100% → 최신 1건 100% (유지)", UpdateHistory.checkTrendLine(twelveChecks),
        "checkTrendLine uses the newest ten only");
    eq("확인 성공률 추세 · 이전 2건 50% → 최신 1건 100% (상승)",
        UpdateHistory.checkTrendLine(java.util.Arrays.asList(
            new UpdateHistory.Record(true, t0, "", 1200L),
            new UpdateHistory.Record(false, t0 - 1000, "HTTP 403", 800L),
            new UpdateHistory.Record(true, t0 - 2000, "", 900L))),
        "check trend up");
    eq("확인 성공률 추세 · 이전 1건 100% → 최신 1건 0% (하락)",
        UpdateHistory.checkTrendLine(java.util.Arrays.asList(
            new UpdateHistory.Record(false, t0, "HTTP 403"),
            new UpdateHistory.Record(true, t0 - 1000, ""))),
        "check trend down");
    eq("", UpdateHistory.checkTrendLine(null), "null check history has no trend");
    eq("", DownloadHistory.trendLine(null), "null download history has no trend");

    // ---- 6. summary dialog body + diag share header
    List<UpdateHistory.Record> c3 = java.util.Arrays.asList(
        new UpdateHistory.Record(true, t0, "", 1_200L),
        new UpdateHistory.Record(false, t0 - 1000, "HTTP 403", 800L),
        new UpdateHistory.Record(true, t0 - 2000, "", 900L));
    List<DownloadHistory.Record> d2 = java.util.Arrays.asList(
        new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.12.apk", ""),
        new DownloadHistory.Record("sha", t0 - 1000, 600L, "", "sha-asset:len65"));
    String body = UpdateHistory.summaryDialogBody(c3, d2);
    check(body.contains("확인 성공률 추세 · 이전 2건 50% → 최신 1건 100% (상승)")
            && body.contains("성공률 추세 · 이전 1건 0% → 최신 1건 100% (상승)"),
        "summary dialog body carries both trend lines: " + body.replace("\n", " | "));
    List<DownloadHistory.Record> d3 = java.util.Arrays.asList(
        new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.12.apk", ""),
        new DownloadHistory.Record("failed", t0 - 1000, 1000L, "", "HTTP 503"),
        new DownloadHistory.Record("failed", t0 - 2000, 900L, "", "HTTP 403"));
    String ct = DownloadHistory.categoryCountsLine(d3);
    eq("HTTP 403 1 · HTTP 5xx 1 · 시간 초과 0 · 체크섬 0 · 체크섬 파일 손상 0 · 저장 공간 부족 0 · TLS 0 · 그 밖의 실패 0", ct,
        "categoryCountsLine d3");
    eq("실패 없음", DownloadHistory.categoryCountsLine(java.util.Arrays.asList(d2.get(0),
            new DownloadHistory.Record("canceled", t0, 60L, "", ""))), "no failures reads 실패 없음");
    String dlLine = UpdateHistory.diagShareDownloadLine(d3);
    eq("다운로드 실패 분류: " + ct + " · 성공률 추세 · 이전 2건 0% → 최신 1건 100% (상승)", dlLine,
        "diagShareDownloadLine d3");
    String rep = "PadGuard v0.3.12 업데이트 진단\n확인 요약: 전체 3 · 성공 2 · 실패 1";
    String b4 = UpdateHistory.diagShareBody("0.3.12", rep, "all", c3);
    String b5 = UpdateHistory.diagShareBody("0.3.12", rep, "all", c3, d3);
    check(b5.contains("\n" + dlLine + "\n\n" + rep)
            && b5.substring(0, b5.indexOf('\n')).equals(b4.substring(0, b4.indexOf('\n'))),
        "5-arg diagShareBody appends the download counts + trend line under the unchanged first header line");
    eq(b4, UpdateHistory.diagShareBody("0.3.12", rep, "all", c3, null), "5-arg with null downloads == 4-arg");
    eq(b4, UpdateHistory.diagShareBody("0.3.12", rep, "all", c3, new ArrayList<DownloadHistory.Record>()),
        "5-arg with no downloads == 4-arg");
    eq("", UpdateHistory.diagShareBody("0.3.12", "", "all", c3, d3), "empty report -> empty share body");

    // ---- 7. filter prefs: both keys round-trip every valid key and reject damaged values
    eq("update_history_filter", UpdateHistory.PREF_FILTER, "check filter pref key");
    eq("download_history_filter", DownloadHistory.PREF_FILTER, "download filter pref key");
    for (String k : new String[] {"all", "success", "failure", "http403", "http5xx", "timeout", "offline", "other"}) {
      check(UpdateHistory.isValidFilter(k) && k.equals(UpdateHistory.sanitizeStoredFilter(k))
              && k.equals(UpdateHistory.normalizeFilter(k)), "check filter key round-trips: " + k);
    }
    for (String bad : new String[] {null, "", " ", "ok", "bogus", "HTTP5XX", repeat('a', 17), " failure", "FAILURE"}) {
      check(UpdateHistory.sanitizeStoredFilter(bad).isEmpty(), "bad stored check filter rejected: [" + bad + "]");
    }
    for (int i = 0; i < DownloadHistory.filterCount(); i++) {
      String k = DownloadHistory.filterKeyAt(i);
      check(k.equals(DownloadHistory.sanitizeStoredFilter(k)) && k.equals(DownloadHistory.normalizeFilter(k)),
          "download filter key round-trips: " + k);
    }
    for (String bad : new String[] {null, "", " ", "HTTP5XX", "http5xx ", "other\n", "fail", repeat('a', 17)}) {
      check(DownloadHistory.sanitizeStoredFilter(bad).isEmpty(), "bad stored download filter rejected: [" + bad + "]");
    }
    check(DownloadHistory.filterLabel(DownloadHistory.FILTER_HTTP_5XX).equals("HTTP 5xx")
            && DownloadHistory.filterLabel(DownloadHistory.FILTER_OTHER).equals("그 밖의 실패"),
        "ko class labels: HTTP 5xx / 그 밖의 실패");
    check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(DownloadHistory.countsLine(mixed), UiMetrics.CAPTION_SP, 1.15f),
            NarrowLayout.cardContentWidthDp(360)) <= 4,
        "ten-record counts line fits 4 caption lines at 360dp");
    Lang.setActive("ko");
  }

  /**
   * v0.3.12 live: the real GitHub release v0.3.12 shapes recorded in docs/releases/v0.3.12.md and
   * the captured 302 Location pinned as LIVE_LOCATION_0312.
   */
  private static void v0312Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.12 live User-Agent");
    check(LIVE_LOCATION_0312.length() == LIVE_LOCATION_0312_LEN, "v0.3.12 live 302 Location length pinned");
    check(LIVE_LOCATION_0312.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_0312.contains("PadGuard-0.3.12.apk")
            && LIVE_LOCATION_0312.contains("response-content-disposition=attachment"),
        "v0.3.12 live 302 Location points at the signed release asset");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0312) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_0312),
        "v0.3.12: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    AppUpdater.Release fallback = AppUpdater.fallbackRelease("v0.3.12");
    check(fallback.apkUrl.endsWith("/v0.3.12/PadGuard-0.3.12.apk"), "fallbackRelease(v0.3.12) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.12.md");
    check(notes.contains(LIVE_LOCATION_0312) && notes.contains("1229키") && notes.contains("v0.3.13")
            && notes.contains("실기기 미검증"),
        "v0.3.12 release notes record the measured live Location, key count, next candidates and device caveat");
    Lang.setActive("ko");
  }

  /**
   * v0.3.13 progress: HTTP 5xx / 4xx / blocked download next steps and class-named labels on
   * live-shaped reasons, the check failure-class chips / diag header / summary class line,
   * PendingMetaCache + InstallArchiveCache sparse-file guards and the undo wording.
   */
  private static void v0313Progress() throws Exception {
    Lang.setActive("ko");
    long t0 = 1_798_600_000_000L;
    // ---- 1. download failure next steps on live-shaped reasons
    String next5xx = Lang.t("update_dl_next_5xx");
    String next4xx = Lang.t("update_dl_next_4xx");
    String nextBlocked = Lang.t("update_dl_next_blocked");
    String[][] cases = {
        {"HTTP 500", next5xx}, {"HTTP 503", next5xx}, {"HTTP 599", next5xx},
        {"HTTP 500 / timed out", next5xx}, {"HTTP 503 / connect timed out", next5xx},
        {"HTTP 404", next4xx}, {"HTTP 410", next4xx}, {"HTTP 429", next4xx},
        {"blocked redirect", nextBlocked}, {"disallowed download url", nextBlocked},
        {"too many redirects", nextBlocked}
    };
    for (String[] c : cases) {
      DownloadHistory.Record r = new DownloadHistory.Record("failed", t0, 500L, "", c[0]);
      eq(c[1], DownloadHistory.nextAction(r), "nextAction(" + c[0] + ")");
      if (c[1].equals(next5xx)) check(DownloadHistory.retryable(r), "5xx is retryable: " + c[0]);
      if (c[1].equals(nextBlocked)) check(!DownloadHistory.retryable(r), "blocked is not retryable: " + c[0]);
    }
    DownloadHistory.Record r503 = new DownloadHistory.Record("failed", t0, 1003L, "", "HTTP 503");
    eq("다운로드 실패 상세 · HTTP 5xx", DownloadHistory.detailTitle(r503), "503 detail title");
    eq("HTTP 5xx · HTTP 503", DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r503)), "503 newest label");
    check(DownloadHistory.detailMessage(r503, "12-30 14:00").contains("결과 · 실패 · HTTP 5xx")
            && DownloadHistory.detailMessage(r503, "12-30 14:00").contains(next5xx),
        "503 detail body names the class and the 5xx next step");
    check(DownloadHistory.detailRowA11y(r503, "12-30 14:00").contains("다음 행동"),
        "503 row TalkBack keeps the next-step hint");
    eq("update_next_http_5xx", UpdateHistory.nextActionKey("HTTP 503"), "check 503 next key");
    check(UpdateHistory.nextAction(new UpdateHistory.Record(false, t0, "HTTP 503")).contains("HTTP 5xx"),
        "check 503 next action wording");

    // ---- 2. check failure-class chips on a live-shaped mixed list
    List<UpdateHistory.Record> live = new ArrayList<>();
    live.add(new UpdateHistory.Record(true, t0, "", 1200L));
    live.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403", 800L));
    live.add(new UpdateHistory.Record(false, t0 - 2000, "HTTP 500", 900L));
    live.add(new UpdateHistory.Record(false, t0 - 3000, "connect timed out", 16_000L));
    live.add(new UpdateHistory.Record(false, t0 - 4000, "Unable to resolve host api.github.com", 100L));
    live.add(new UpdateHistory.Record(false, t0 - 5000, "invalid release json", 120L));
    eq("HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · TLS 0 · 그 밖의 실패 1",
        UpdateHistory.categoryCountsLine(live), "live check class counts line");
    eq("확인 실패 분류: HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · TLS 0 · 그 밖의 실패 1",
        UpdateHistory.diagShareCheckLine(live), "live diag check class line");
    eq("[http403, http5xx, timeout, offline, other]", UpdateHistory.visibleCategoryFilters(live, "all").toString(),
        "live visible class chips");
    eq("http5xx", UpdateHistory.effectiveFilter("http5xx", live), "live 5xx filter kept");
    eq("all", UpdateHistory.effectiveFilter("http5xx", java.util.Collections.singletonList(
            new UpdateHistory.Record(true, t0, ""))), "vanished 5xx falls back to 전체");
    eq("offline", UpdateHistory.effectiveFilter("offline", new ArrayList<UpdateHistory.Record>()),
        "empty history keeps the restored offline filter");
    eq("HTTP 5xx 1", UpdateHistory.chipLabel("http5xx", live), "live HTTP 5xx chip");
    eq("오프라인 기록이 없어요.", UpdateHistory.emptyFilterText("offline"), "ko offline empty line");
    eq("오프라인 확인 기록 1건 보기", UpdateHistory.filterDesc("offline", live), "ko offline chip TalkBack");
    String report = "PadGuard v0.3.13 업데이트 진단\n확인 기록 (최근 6건):";
    List<DownloadHistory.Record> dl = java.util.Arrays.asList(
        new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.13.apk", ""), r503);
    String body = UpdateHistory.diagShareBody("0.3.13", report, "all", live, dl);
    String[] header = body.substring(0, body.indexOf("\n\n")).split("\n");
    eq(3, header.length, "diag header has first line + check class line + download line");
    check(header[0].startsWith("PadGuard v0.3.13 업데이트 진단 · 필터 선택: 전체 6 · 최근 6건 중 성공 1건 (17%)"),
        "diag first line: " + header[0]);
    eq(UpdateHistory.diagShareCheckLine(live), header[1], "diag check class line second");
    eq(UpdateHistory.diagShareDownloadLine(dl), header[2], "diag download line third");
    String sum = UpdateHistory.summaryDialogBody(live, dl);
    check(sum.contains("확인 실패 분류 · HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · 그 밖의 실패 1")
            && sum.contains("최신 다운로드 실패 · HTTP 5xx · HTTP 503"),
        "summary dialog carries check class line and class-named newest download failure: "
            + sum.replace("\n", " | "));

    // ---- 3. undo wording across six languages
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      check(!Lang.t("update_history_clear_undo_title").equals("update_history_clear_undo_title")
              && Lang.f("update_history_clear_undo_body", 2).contains("2")
              && Lang.f("update_history_undo_done", 2).contains("2")
              && !Lang.t("update_history_undo_none").equals("update_history_undo_none")
              && !Lang.t("update_dl_clear_undo_title").equals("update_dl_clear_undo_title")
              && Lang.f("update_dl_clear_undo_body", 2).contains("2")
              && Lang.f("update_dl_undo_done", 2).contains("2")
              && !Lang.t("update_dl_undo_none").equals("update_dl_undo_none")
              && !Lang.t("update_undo_btn").equals("update_undo_btn"),
          code + " translates the undo wording");
    }
    Lang.setActive("ko");

    // ---- 4. cache sparse-file guard: a file over the 64 MB cap is never cached
    File dir = java.nio.file.Files.createTempDirectory("pg0313-sparse").toFile();
    File huge = new File(dir, "huge.apk");
    java.io.RandomAccessFile raf = new java.io.RandomAccessFile(huge, "rw");
    raf.setLength(AppUpdater.MAX_APK_BYTES + 1L);
    raf.close();
    AppUpdater.PendingMetaCache pmc = new AppUpdater.PendingMetaCache();
    pmc.store(huge, new AppUpdater.PendingMeta(28, 1L, "0.0.1", 1L));
    AppUpdater.InstallArchiveCache iac = new AppUpdater.InstallArchiveCache();
    iac.store(huge, new AppUpdater.InstallArchive("p", "s", 1L));
    check(!pmc.matches(huge) && pmc.misses == 0 && !iac.matches(huge) && iac.misses == 0,
        "files over MAX_APK_BYTES are never cached");
    AppUpdater.SignerCache sc = new AppUpdater.SignerCache();
    sc.put(huge, "fp", 1);
    check(sc.get(huge) == null && sc.misses == 0, "SignerCache also rejects the oversized file");
    huge.delete();
    dir.delete();

    // ---- 5. source: AppUpdater exposes the caches and the manifest stays at 3 permissions
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    String manifest = read("AndroidManifest.xml");
    check(updater.contains("public static final class PendingMetaCache")
            && updater.contains("public static final class InstallArchiveCache")
            && updater.contains("public static final class InstallArchive {")
            && updater.contains("USER_AGENT = \"PadGuard/1.0.1\";"),
        "AppUpdater carries the v0.3.13 caches and User-Agent");
    eq(4, count(manifest, "<uses-permission "), "manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "single service kept");
    Lang.setActive("ko");
  }


  /**
   * v0.3.13 live: the real GitHub release v0.3.13 shapes recorded in docs/releases/v0.3.13.md and
   * the captured 302 Location pinned as LIVE_LOCATION_0313.
   */
  private static void v0313Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.13 live User-Agent");
    check(LIVE_LOCATION_0313.length() == LIVE_LOCATION_0313_LEN, "v0.3.13 live 302 Location length pinned (951)");
    check(LIVE_LOCATION_0313.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_0313.contains("PadGuard-0.3.13.apk")
            && LIVE_LOCATION_0313.contains("response-content-disposition=attachment"),
        "v0.3.13 live 302 Location points at the signed release asset");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0313) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_0313),
        "v0.3.13: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    AppUpdater.Release fallback = AppUpdater.fallbackRelease("v0.3.13");
    check(fallback.apkUrl.endsWith("/v0.3.13/PadGuard-0.3.13.apk"), "fallbackRelease(v0.3.13) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.13.md");
    check(notes.contains(LIVE_LOCATION_0313) && notes.contains("1250키") && notes.contains("v0.3.14")
            && notes.contains("실기기 미검증"),
        "v0.3.13 release notes record the measured live Location, key count, next candidates and device caveat");
    check(notes.contains("782,308") && notes.contains("634 ms") && notes.contains("153 ms")
            && notes.contains("951자") && notes.contains("13개") && notes.contains("11개"),
        "v0.3.13 release notes record the measured size, probe timings, Location length, progress events and TalkBack buckets");
    long now = 1_798_600_000_000L;
    DownloadHistory.Record r503 = new DownloadHistory.Record("failed", now, 1003L, "", "HTTP 503");
    check("다운로드 실패 상세 · HTTP 5xx".equals(DownloadHistory.detailTitle(r503))
            && "HTTP 5xx · HTTP 503".equals(DownloadHistory.newestFailureLabel(java.util.Arrays.asList(r503)))
            && DownloadHistory.nextAction(r503).contains("잠시 뒤 [다시 다운로드]")
            && DownloadHistory.nextAction(new DownloadHistory.Record("failed", now, 1L, "", "HTTP 404")).contains("HTTP 4xx")
            && DownloadHistory.nextAction(new DownloadHistory.Record("failed", now, 1L, "", "blocked redirect")).contains("안전하지 않은 주소"),
        "v0.3.13 live shapes: 5xx/4xx/blocked next steps and class-named labels");
    java.util.List<UpdateHistory.Record> checks = new java.util.ArrayList<>();
    checks.add(new UpdateHistory.Record(true, now, "", 1200L));
    checks.add(new UpdateHistory.Record(false, now - 1000, "HTTP 403", 800L));
    checks.add(new UpdateHistory.Record(false, now - 2000, "HTTP 503", 900L));
    checks.add(new UpdateHistory.Record(false, now - 3000, "connect timed out", 16000L));
    checks.add(new UpdateHistory.Record(false, now - 4000, "Unable to resolve host api.github.com", 100L));
    checks.add(new UpdateHistory.Record(false, now - 5000, "HTTP 404", 120L));
    check("HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · TLS 0 · 그 밖의 실패 1".equals(UpdateHistory.categoryCountsLine(checks))
            && "확인 실패 분류: HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · TLS 0 · 그 밖의 실패 1".equals(UpdateHistory.diagShareCheckLine(checks))
            && UpdateHistory.visibleCategoryFilters(checks, "all").size() == 5
            && UpdateHistory.summaryDialogBody(checks, null).contains("확인 실패 분류 · HTTP 403 1 · HTTP 5xx 1"),
        "v0.3.13 live shapes: check failure-class chips, diag line and summary class line");
    check("확인 기록을 지웠습니다".equals(UpdateHistory.clearUndoTitle())
            && UpdateHistory.clearUndoBody(3).contains("한 번만 되돌릴 수 있어요")
            && "다운로드 기록 2건을 되돌렸습니다".equals(DownloadHistory.undoDoneToast(2)),
        "v0.3.13 live shapes: one-time undo wording");
    Lang.setActive("ko");
  }


  /**
   * v0.3.14 progress: check other-class next action, summary shortcuts, download 6→5 fold labels,
   * filter migration and undo-resurface helpers across six languages.
   */
  private static void v0314Progress() throws Exception {
    Lang.setActive("ko");
    long t0 = 1_798_600_000_000L;
    // ---- 1. download next steps unchanged
    String next5xx = Lang.t("update_dl_next_5xx");
    DownloadHistory.Record r503 = new DownloadHistory.Record("failed", t0, 1003L, "", "HTTP 503");
    eq(next5xx, DownloadHistory.nextAction(r503), "download 503 next step unchanged");
    eq("다운로드 실패 상세 · HTTP 5xx", DownloadHistory.detailTitle(r503), "download 503 title unchanged");
    check(DownloadHistory.nextAction(new DownloadHistory.Record("failed", t0, 1L, "", "HTTP 404")).contains("HTTP 4xx"),
        "download 404 next step unchanged");

    // ---- 2. check failure-class next actions + detail-first across six languages
    String[][] cases = {
      {"HTTP 403", "update_next_http_403"}, {"HTTP 403 / timeout", "update_next_http_403"},
      {"HTTP 500", "update_next_http_5xx"}, {"HTTP 503", "update_next_http_5xx"},
      {"HTTP 599", "update_next_http_5xx"}, {"HTTP 500 / timed out", "update_next_http_5xx"},
      {"connect timed out", "update_next_timeout"}, {"Read timed out", "update_next_timeout"},
      {"Unable to resolve host api.github.com", "update_next_offline"},
      {"SSL handshake failed", "update_next_tls"}, {"certificate verify failed", "update_next_tls"},
      {"invalid release json", "update_next_other"}, {"blocked redirect", "update_next_other"},
      {"HTTP 404", "update_next_other"}, {"weird failure", "update_next_other"}
    };
    for (String[] c : cases) eq(c[1], UpdateHistory.nextActionKey(c[0]), "check nextActionKey(" + c[0] + ")");
    eq("", UpdateHistory.nextActionKey(""), "blank check reason still has no next step");
    eq("", UpdateHistory.nextActionKey(null), "null check reason still has no next step");
    StringBuilder pad = new StringBuilder();
    for (int i = 0; i < 130; i++) pad.append('q');
    UpdateHistory.Record longTls = new UpdateHistory.Record(false, t0, UpdateHistory.sanitizeError(pad + " SSL handshake failed"),
        100L, pad + " SSL handshake failed");
    eq(Lang.t("update_next_tls"), UpdateHistory.nextAction(longTls), "long TLS detail -> tls next step");

    List<UpdateHistory.Record> mixed = new ArrayList<>();
    mixed.add(new UpdateHistory.Record(true, t0, "", 100L));
    mixed.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403"));
    mixed.add(new UpdateHistory.Record(false, t0 - 2000, "HTTP 503"));
    mixed.add(new UpdateHistory.Record(false, t0 - 3000, "connect timed out"));
    mixed.add(new UpdateHistory.Record(false, t0 - 4000, "Unable to resolve host api.github.com"));
    mixed.add(new UpdateHistory.Record(false, t0 - 5000, "HTTP 404"));
    mixed.add(new UpdateHistory.Record(false, t0 - 5500, "SSL handshake failed"));
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (int i = 0; i < UpdateHistory.categoryFilterCount(); i++) {
        String ck = UpdateHistory.categoryFilterKeyAt(i);
        String act = UpdateHistory.categoryNextAction(ck);
        check(!act.isEmpty() && !act.equals(UpdateHistory.categoryNextActionKey(ck)) && !act.contains("%1$"),
            code + " class action translated: " + ck);
        String label = UpdateHistory.filterShortcutLabel(ck, mixed);
        check(label.contains("1") && !label.contains("%1$") && !label.contains("%2$"),
            code + " shortcut label fills its count: " + label);
      }
      String other = Lang.t(code, "update_next_other");
      check(!other.equals("update_next_other") && !other.contains("%1$")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(other, UiMetrics.DIALOG_BODY_SP, 1.15f),
                  UiMetrics.dialogContentWidthDp(360)) <= 4,
          code + " update_next_other fits 4 dialog lines: " + other);
      check(!DownloadHistory.toggleLabel(false).equals("update_history_more")
              && !DownloadHistory.toggleLabel(true).equals("update_history_less")
              && DownloadHistory.toggleA11y(new ArrayList<>(), false).contains("0"),
          code + " download fold labels translated");
      check(UpdateHistory.migrateStoredFilter(" http5xx ").equals("http5xx")
              && DownloadHistory.migrateStoredFilter(" http5xx ").equals("http5xx"),
          code + " filter migration is language-independent");
    }
    Lang.setActive("ko");
    eq("서버가 잠시 응답하지 않았어요(HTTP 5xx). 잠시 뒤 [다시 확인]을 눌러 주세요.", UpdateHistory.categoryNextAction("http5xx"), "ko 5xx class action");
    eq("인터넷 연결을 확인한 뒤 [다시 확인]을 눌러 주세요.", UpdateHistory.categoryNextAction("offline"), "ko offline class action");
    eq("네트워크가 느려요. 연결을 확인한 뒤 [다시 확인]을 눌러 주세요.", UpdateHistory.categoryNextAction("timeout"), "ko timeout class action");
    eq(Lang.t("update_next_http_403"), UpdateHistory.categoryNextAction("http403"), "ko 403 class action");
    eq(Lang.t("update_next_other"), UpdateHistory.categoryNextAction("other"), "ko other class action");
    eq("", UpdateHistory.categoryNextAction("all"), "all has no class action");
    eq("", UpdateHistory.categoryNextAction("bogus"), "unknown class has no action");

    // ---- 3. summary filter lines + shortcuts in ko
    List<DownloadHistory.Record> dls = new ArrayList<>();
    dls.add(new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.14.apk", ""));
    dls.add(new DownloadHistory.Record("failed", t0 - 1000, 900L, "", "HTTP 503"));
    String sum = UpdateHistory.summaryDialogBody(mixed, dls, "all", "all");
    check(sum.contains("필터 선택: 전체 7") && sum.contains("필터 선택: 전체 2"), "ko summary filter lines");
    check(UpdateHistory.summaryDialogBody(mixed, dls, "http5xx", "http5xx").contains("필터 선택: HTTP 5xx 1"),
        "ko summary selected class filter");
    eq("확인 · HTTP 5xx 1", UpdateHistory.filterShortcutLabel("http5xx", mixed), "ko 5xx shortcut");

    // ---- 4. download fold helpers in ko
    List<DownloadHistory.Record> ten = new ArrayList<>();
    for (int i = 0; i < 10; i++) ten.add(new DownloadHistory.Record(i % 2 == 0 ? "ok" : "failed", t0 - i * 1000L, 200L,
        i % 2 == 0 ? "PadGuard-0.3.14.apk" : "", i % 2 == 0 ? "" : "HTTP 503"));
    check(DownloadHistory.collapsible(ten) && !DownloadHistory.collapsible(ten.subList(0, 5)),
        "ten download rows fold, five do not");
    eq(5, DownloadHistory.visibleRecords(ten, false).size(), "collapsed five");
    eq(10, DownloadHistory.visibleRecords(ten, true).size(), "expanded ten");
    eq("자세히 보기", DownloadHistory.toggleLabel(false), "ko fold collapsed label");
    eq("접기", DownloadHistory.toggleLabel(true), "ko fold expanded label");
    eq("다운로드 기록 10건 자세히 보기", DownloadHistory.toggleA11y(ten, false), "ko fold collapsed a11y");
    eq("다운로드 기록 10건 접기", DownloadHistory.toggleA11y(ten, true), "ko fold expanded a11y");

    // ---- 5. undo re-surface helpers + sources
    check(UpdateHistory.canUndo("x", 1, "") && UpdateHistory.canUndo("x", 1, "[{}]")
            && DownloadHistory.canUndo("x", 1, "") && DownloadHistory.canUndo("x", 1, "[{}]")
            && !UpdateHistory.canUndo("x", 1, "[{\"ok\":true,\"at\":1798600000000}]")
            && !DownloadHistory.canUndo("x", 1, "[{\"result\":\"ok\",\"at\":1798600000000}]"),
        "canUndo helpers accept only a still-empty history");
    String downloadHistory = read("src/dev/warage/padguard/DownloadHistory.java");
    String updateHistory = read("src/dev/warage/padguard/UpdateHistory.java");
    String manifest = read("AndroidManifest.xml");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(downloadHistory.contains("public static final int COLLAPSED_VISIBLE_RECORDS = 5;")
            && downloadHistory.contains("public static final int MIN_COLLAPSE_RECORDS = 6;")
            && downloadHistory.contains("public static boolean collapsible(List<Record> shown)")
            && downloadHistory.contains("public static List<Record> visibleRecords(List<Record> shown, boolean expanded)")
            && downloadHistory.contains("public static String toggleLabel(boolean expanded)")
            && downloadHistory.contains("public static String toggleA11y(List<Record> shown, boolean expanded)")
            && downloadHistory.contains("public static String migrateStoredFilter(Object raw)")
            && downloadHistory.contains("public static String filterStateLine(String filter, List<Record> records)")
            && downloadHistory.contains("public static boolean canUndo(String stashRaw, int count, String storedRaw)"),
        "DownloadHistory exposes the v0.3.14 fold, migration, filter line and undo helpers");
    check(updateHistory.contains("public static String migrateStoredFilter(Object raw)")
            && updateHistory.contains("public static String categoryNextActionKey(String category)")
            && updateHistory.contains("public static String categoryNextAction(String category)")
            && updateHistory.contains("public static String filterShortcutLabel(String filter, List<Record> records)")
            && updateHistory.contains("public static boolean canUndo(String stashRaw, int count, String storedRaw)")
            && updateHistory.contains("String checkFilter,\n      String downloadFilter)"),
        "UpdateHistory exposes the v0.3.14 migration, class action, shortcut, undo and 4-arg summary helpers");
    check(updater.contains("USER_AGENT = \"PadGuard/1.0.1\";"), "AppUpdater carries PadGuard/1.0.1");
    eq(4, count(manifest, "<uses-permission "), "manifest still exactly three permissions");
    check(!manifest.contains("<receiver"), "no receiver added");
    eq(1, count(manifest, "<service"), "single service kept");
    Lang.setActive("ko");
  }


  /**
   * v0.3.15 progress: 6-language shapes of the TLS class and next steps, shared check/download
   * shortcuts, tap-again-to-clear toggles, waiting-APK meta and compat notice, and summary lines.
   */
  private static void v0315Progress() throws Exception {
    long t0 = 1_798_620_000_000L;
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {"update_dl_class_tls", "update_next_tls", "update_dl_next_tls",
          "update_summary_dl_shortcut", "update_summary_dl_classes", "update_pending_meta_line",
          "update_pending_warn_minsdk", "update_pending_warn_same"}) {
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
      }
      String tlsAction = UpdateHistory.categoryNextAction("tls");
      check(tlsAction.equals(Lang.t(code, "update_next_tls")) && !tlsAction.contains("%1$"),
          code + " TLS class action uses update_next_tls");
      check(UpdateHistory.categoryNextAction("other").equals(Lang.t(code, "update_next_other"))
              && !UpdateHistory.categoryNextAction("other").contains("TLS"),
          code + " other class action uses update_next_other and no longer mentions TLS");
      DownloadHistory.Record tls = new DownloadHistory.Record("failed", t0, 500L, "", "SSL handshake failed");
      check(DownloadHistory.nextAction(tls).equals(Lang.t(code, "update_dl_next_tls")),
          code + " download TLS action uses update_dl_next_tls");
      check(DownloadHistory.filterShortcutLabel("tls", java.util.Arrays.asList(tls))
              .equals(Lang.f("update_summary_dl_shortcut", Lang.t(code, "update_dl_class_tls"), 1)),
          code + " download TLS shortcut label");
      String meta = DownloadHistory.pendingMetaInfoLine(56, 28);
      check(meta.equals(Lang.f("update_pending_meta_line", "versionCode 56 · minSdk 28")),
          code + " pending meta info line");
      String minsdkNotice = DownloadHistory.pendingCompatNotice(34, 56, 33, 55);
      String sameNotice = DownloadHistory.pendingCompatNotice(28, 56, 33, 56);
      check(minsdkNotice.equals(Lang.f("update_pending_warn_minsdk", 34, 33)) && !minsdkNotice.contains("%1$"),
          code + " minSdk compat notice");
      check(sameNotice.equals(Lang.f("update_pending_warn_same", 56)) && !sameNotice.contains("%1$"),
          code + " same-versionCode compat notice");
      check(DownloadHistory.toggleClassFilter("tls", "tls").equals(DownloadHistory.FILTER_ALL)
              && UpdateHistory.toggleClassFilter("tls", "tls").equals(UpdateHistory.FILTER_ALL),
          code + " class chip re-tap clears to 전체");
    }
    Lang.setActive("ko");
    List<UpdateHistory.Record> checks = new ArrayList<>();
    checks.add(new UpdateHistory.Record(true, t0, "", 100L));
    checks.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403"));
    checks.add(new UpdateHistory.Record(false, t0 - 2000, "HTTP 503"));
    checks.add(new UpdateHistory.Record(false, t0 - 3000, "connect timed out"));
    checks.add(new UpdateHistory.Record(false, t0 - 4000, "Unable to resolve host api.github.com"));
    checks.add(new UpdateHistory.Record(false, t0 - 4500, "SSL handshake failed"));
    checks.add(new UpdateHistory.Record(false, t0 - 5000, "HTTP 404"));
    List<DownloadHistory.Record> dls = new ArrayList<>();
    dls.add(new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.15.apk", ""));
    dls.add(new DownloadHistory.Record("failed", t0 - 1000, 900L, "", "HTTP 503"));
    dls.add(new DownloadHistory.Record("failed", t0 - 2000, 900L, "", "SSL handshake failed"));
    String body = UpdateHistory.summaryDialogBody(checks, dls, "all", "all");
    check(body.contains("확인 실패 분류 · HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · TLS 1 · 그 밖의 실패 1")
            && body.contains("다운로드 실패 분류 · HTTP 5xx 1 · TLS 1"),
        "ko summary: compact check classes with TLS and the download classes line");
    List<UpdateHistory.SummaryShortcut> sc = UpdateHistory.summaryFilterShortcuts(checks, dls, "all", "all", 2);
    check(sc.size() == 2 && !sc.get(0).downloads && "http403".equals(sc.get(0).filter)
            && sc.get(1).downloads && "http5xx".equals(sc.get(1).filter),
        "ko two shortcuts alternate check → download in chip order");
    check("확인 · TLS 1".equals(UpdateHistory.filterShortcutLabel("tls", checks))
            && "다운로드 · TLS 1".equals(DownloadHistory.filterShortcutLabel("tls", dls)),
        "ko TLS shortcut labels");
    check(Lang.keyCount() == 1361, "1271 keys");
    check(DownloadHistory.filterCount() == 10 && UpdateHistory.categoryFilterCount() == 6,
        "10 download filter keys and 6 check failure-class chips");
    check(UpdateHistory.nextActionKey("SSL handshake failed").equals("update_next_tls")
            && UpdateHistory.nextActionKey("HTTP 503 / SSL").equals("update_next_http_5xx")
            && UpdateHistory.nextActionKey("connect timed out / SSL").equals("update_next_timeout")
            && UpdateHistory.nextActionKey("invalid release json").equals("update_next_other"),
        "check next-action priority with TLS");
    check(DownloadHistory.failureClassOf(new DownloadHistory.Record("failed", t0, 1L, "", "SSL handshake failed")).equals("tls")
            && DownloadHistory.failureClassOf(new DownloadHistory.Record("sha", t0, 1L, "", "SSL handshake failed")).equals("checksum")
            && DownloadHistory.failureClassOf(new DownloadHistory.Record("space", t0, 1L, "", "SSL handshake failed")).equals("space"),
        "download class priority with TLS");
    check(DownloadHistory.pendingMetaLine(56, 28).equals("versionCode 56 · minSdk 28")
            && DownloadHistory.pendingMetaLine(0, 0).isEmpty()
            && DownloadHistory.pendingCompatNotice(34, 56, 33, 55).contains("34")
            && DownloadHistory.pendingCompatNotice(28, 56, 33, 56).contains("56")
            && DownloadHistory.pendingCompatNotice(28, 55, 33, 56).isEmpty(),
        "waiting APK meta and compat notice boundaries");
    DownloadHistory.Record okRec = new DownloadHistory.Record("ok", t0, 300L, "PadGuard-0.3.15.apk", "");
    String d9 = DownloadHistory.detailMessage(okRec, "12-30 17:00", "PadGuard-0.3.15.apk", 794596L,
        "35e79252e21bdd7e28747dcf45a1dec6d8f8668ffdccb6e4f8de53b1ff2eff30", "612dfbf9\u202632948c", 1,
        DownloadHistory.pendingMetaInfoLine(56, 28), DownloadHistory.pendingCompatNotice(28, 56, 33, 56));
    check(d9.contains("대기 APK 정보 · versionCode 56 · minSdk 28")
            && d9.contains(DownloadHistory.pendingCompatNotice(28, 56, 33, 56)),
        "9-arg detail carries meta info and compat notice");
    Lang.setActive("ko");
  }

  /**
   * v0.3.16 progress: six-language wording for the blocked waiting-APK card, chip/shortcut a11y,
   * UpdateStorage line/talk/toast and the compact summary counts line, plus the 1291-key table.
   */
  private static void v0316Progress() throws Exception {
    long t0 = 1_798_620_000_000L;
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {"update_pending_install_btn", "update_install_blocked_btn",
          "update_pending_delete_hint", "update_summary_shortcut_a11y", "update_storage_title",
          "update_storage_pending", "update_storage_leftover", "update_storage_no_leftover",
          "update_storage_clean_btn", "update_storage_clean_a11y", "update_storage_clean_none",
          "update_storage_clean_failed", "update_storage_clean_partial", "update_storage_clean_done",
          "update_storage_busy_toast", "whatsnew_v100_1", "whatsnew_v100_2", "whatsnew_v100_3",
          "whatsnew_v100_4", "whatsnew_v100_5"}) {
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
      }
      check(InstallCheck.MIN_SDK.equals(InstallCheck.pendingBlock("", 34, 57, 33, 56))
              && InstallCheck.SAME_VERSION.equals(InstallCheck.pendingBlock("", 28, 57, 33, 57))
              && InstallCheck.OK.equals(InstallCheck.pendingBlock("", 28, 57, 33, 56))
              && InstallCheck.isBlocked("minsdk") && !InstallCheck.isBlocked("ok"),
          code + " pendingBlock decisions");
      String minsdkNotice = DownloadHistory.pendingCompatNotice(34, 57, 33, 56);
      check(minsdkNotice.equals(Lang.f("update_pending_warn_minsdk", 34, 33)) && !minsdkNotice.contains("%1$"),
          code + " minSdk compat notice matches the block reason");
      String hint = Lang.t("update_pending_delete_hint");
      check(!hint.isEmpty() && !hint.contains("%1$"), code + " delete hint text");
      String label = UpdateHistory.filterShortcutLabel("http5xx", java.util.Arrays.asList(new UpdateHistory.Record(false, t0, "HTTP 503")));
      String a11y = Lang.f("update_summary_shortcut_a11y", label);
      check(a11y.contains(label) && !a11y.contains("%1$"), code + " shortcut a11y names the shortcut");
      String space = UpdateStorage.spaceLine(true, 692_045L, 3, 1_500L);
      check(space.startsWith(Lang.t("update_storage_title"))
              && space.contains(Lang.f("update_storage_pending", "692.05 KB"))
              && space.contains(Lang.f("update_storage_leftover", 3, "1.50 KB"))
              && !space.contains("%1$") && !space.contains("%2$"),
          code + " storage spaceLine composes the localized parts: " + space);
      check(UpdateStorage.spaceLine(true, 692_045L, 0, 0L).endsWith(Lang.t("update_storage_no_leftover")),
          code + " storage pending-only line says no leftovers");
      check(UpdateStorage.cleanButtonA11y(3, 1_500L).equals(Lang.f("update_storage_clean_a11y", 3, "1.50 KB")),
          code + " storage clean a11y");
      check(UpdateStorage.cleanToast(0, 0L, 0).equals(Lang.t("update_storage_clean_none"))
              && UpdateStorage.cleanToast(0, 0L, 2).equals(Lang.t("update_storage_clean_failed"))
              && UpdateStorage.cleanToast(2, 1_500L, 0).equals(Lang.f("update_storage_clean_done", 2, "1.50 KB"))
              && UpdateStorage.cleanToast(1, 100L, 1).equals(Lang.f("update_storage_clean_partial", 1, 1)),
          code + " storage clean toasts");
      DownloadHistory.Record okRec = new DownloadHistory.Record("ok", t0, 300L, "PadGuard-0.3.16.apk", "");
      DownloadHistory.Record shaRec = new DownloadHistory.Record("sha", t0 - 1000, 100L, "", "sha-asset:len65");
      DownloadHistory.Record cancelRec = new DownloadHistory.Record("canceled", t0 - 2000, 100L, "", "");
      List<DownloadHistory.Record> mixed = java.util.Arrays.asList(okRec, shaRec, cancelRec);
      check(DownloadHistory.summaryCountsLine(mixed).equals(Lang.f("update_dl_counts", 1, 1, 1)),
          code + " summaryCountsLine uses update_dl_counts");
      String body = UpdateHistory.summaryDialogBody(java.util.Collections.singletonList(new UpdateHistory.Record(false, t0, "HTTP 503")), mixed, "all", "all");
      check(body.contains(Lang.f("update_summary_counts", Lang.f("update_dl_counts", 1, 1, 1)))
              && body.contains(Lang.f("update_summary_dl_classes", DownloadHistory.summaryCategoryLine(mixed))),
          code + " summary body pairs the compact counts line with the class line");
    }
    Lang.setActive("ko");
    check(Lang.keyCount() == 1361, "1291 keys");
    check("성공 1 · 취소 1 · 실패 1".equals(DownloadHistory.summaryCountsLine(java.util.Arrays.asList(
            new DownloadHistory.Record("ok", t0, 1L, "a.apk", ""),
            new DownloadHistory.Record("sha", t0 - 1, 1L, "", "sha-asset:len65"),
            new DownloadHistory.Record("canceled", t0 - 2, 1L, "", "")))),
        "ko summaryCountsLine");
    check("저장 공간 정리 · 받아 둔 업데이트 파일 692.05 KB · 오래된 .idsig/.part 3건 1.50 KB"
            .equals(UpdateStorage.spaceLine(true, 692_045L, 3, 1_500L)),
        "ko storage spaceLine exact");
    check("오래된 .idsig·.part 파일 3건 (1.50 KB) 정리".equals(UpdateStorage.cleanButtonA11y(3, 1_500L)),
        "ko storage clean a11y exact");
    check("오래된 파일 2건 · 1.50 KB를 정리했습니다".equals(UpdateStorage.cleanToast(2, 1_500L, 0)),
        "ko storage clean toast exact");
    check("설치할 수 없어요".equals(Lang.t("update_install_blocked_btn"))
            && "업데이트 설치".equals(Lang.t("update_pending_install_btn"))
            && "[파일 지우기]로 지우고 공식 릴리스를 다시 확인해 주세요.".equals(Lang.t("update_pending_delete_hint"))
            && "오래된 파일 정리".equals(Lang.t("update_storage_clean_btn")),
        "ko v0.3.16 labels");
    check(InstallCheck.pendingBlock("", 35, 57, 33, 56).equals(InstallCheck.MIN_SDK)
            && InstallCheck.pendingBlock("", 28, 57, 33, 57).equals(InstallCheck.SAME_VERSION)
            && InstallCheck.pendingBlock("", 28, 58, 33, 57).equals(InstallCheck.OK)
            && InstallCheck.pendingBlock(InstallCheck.SIGNER_MISMATCH, 35, 57, 33, 57).equals(InstallCheck.SIGNER_MISMATCH),
        "pendingBlock priority: install check → minSdk → same versionCode");
    check(DownloadHistory.filterCount() == 10 && UpdateHistory.categoryFilterCount() == 6,
        "filter counts unchanged (10 download keys, 6 check classes)");
    // ten-record summary budget: 22 lines after the compact counts line
    List<UpdateHistory.Record> checks = new ArrayList<>();
    checks.add(new UpdateHistory.Record(true, t0, "", 100L));
    checks.add(new UpdateHistory.Record(false, t0 - 1000, "HTTP 403"));
    checks.add(new UpdateHistory.Record(false, t0 - 2000, "HTTP 503"));
    checks.add(new UpdateHistory.Record(false, t0 - 3000, "connect timed out"));
    checks.add(new UpdateHistory.Record(false, t0 - 4000, "Unable to resolve host api.github.com"));
    checks.add(new UpdateHistory.Record(false, t0 - 4500, "SSL handshake failed"));
    checks.add(new UpdateHistory.Record(false, t0 - 5000, "HTTP 404"));
    for (int i = 0; i < 3; i++) checks.add(new UpdateHistory.Record(false, t0 - 6000 - i * 100, "HTTP 503"));
    DownloadHistory.Record[] cyc = {
      new DownloadHistory.Record("ok", t0, 305L, "PadGuard-0.3.16.apk", ""),
      new DownloadHistory.Record("failed", t0 - 1000, 1000L, "", "HTTP 403"),
      new DownloadHistory.Record("failed", t0 - 2000, 1000L, "", "HTTP 503"),
      new DownloadHistory.Record("failed", t0 - 3000, 1200L, "", "connect timed out"),
      new DownloadHistory.Record("sha", t0 - 4000, 500L, "", "SHA-256 mismatch", "0123456789abcdef", "fedcba9876543210"),
      new DownloadHistory.Record("sha", t0 - 5000, 600L, "", "sha-asset:len65"),
      new DownloadHistory.Record("space", t0 - 6000, 700L, "", "No space left on device"),
      new DownloadHistory.Record("failed", t0 - 7000, 800L, "", "SSL handshake failed")
    };
    List<DownloadHistory.Record> fullDl = new ArrayList<>();
    for (int i = 0; i < 10; i++) fullDl.add(cyc[i % cyc.length]);
    float dialogW = UiMetrics.dialogContentWidthDp(360);
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      String body = UpdateHistory.summaryDialogBody(checks, fullDl, "all", "all");
      check(!body.contains("×1") && !body.contains("%1$") && !body.contains("%4$"), code + " compact summary fills its slots");
      check(UiMetrics.wrappedLines(UiMetrics.textWidthDp(body, UiMetrics.DIALOG_BODY_SP, 1.15f), dialogW) <= 22,
          code + " ten-record summary body fits 22 dialog lines");
    }
    Lang.setActive("ko");
    check(UpdateHistory.canUndo("raw", 2, "[]") && UpdateHistory.canUndo("raw", 2, "[{}]")
            && DownloadHistory.canUndo("raw", 2, "[]")
            && !UpdateHistory.canUndo("raw", 2, "[{\"ok\":true,\"at\":1798600000000}]")
            && !DownloadHistory.canUndo("raw", 2, "[{\"result\":\"ok\",\"at\":1798600000000}]"),
        "canUndo: only a real stored record blocks [되돌리기]");
  }

  /**
   * v0.3.17 progress: six-language wording for the diagnostics block reason / storage lines and
   * the What's New bullets, InstallCheck.installedStamp / installedStateStale and
   * DownloadHistory.pendingBlockReason across the six languages, plus the 1298-key table.
   */
  private static void v0317Progress() throws Exception {
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {"update_diag_pending_block", "update_diag_storage",
          "whatsnew_v100_1", "whatsnew_v100_2", "whatsnew_v100_3", "whatsnew_v100_4",
          "whatsnew_v100_5"}) {
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
      }
      check(Lang.f("update_diag_pending_block", "R").contains("R") && !Lang.f("update_diag_pending_block", "R").contains("%1$"),
          code + " diag pending-block line fills its slot");
      check(Lang.f("update_diag_storage", "R").contains("R") && !Lang.f("update_diag_storage", "R").contains("%1$"),
          code + " diag storage line fills its slot");
      check("58|1798650000000".equals(InstallCheck.installedStamp(58, 1_798_650_000_000L))
              && InstallCheck.installedStateStale("58|1", "58|2") && !InstallCheck.installedStateStale("", "58|1"),
          code + " installed stamp rules");
      check(Lang.f("update_pending_warn_minsdk", 34, 33).equals(
              DownloadHistory.pendingBlockReason(InstallCheck.pendingBlock("", 34, 50, 33, 50), 34, 50, 33, 50)),
          code + " pendingBlockReason follows the minSdk compat notice");
      check(Lang.f("update_pending_warn_same", 58).equals(
              DownloadHistory.pendingBlockReason(InstallCheck.pendingBlock("", 28, 58, 33, 58), 28, 58, 33, 58)),
          code + " pendingBlockReason follows the same-versionCode compat notice");
      check(Lang.t("update_blocked_title").equals(DownloadHistory.pendingBlockReason("unknown", 0, 0, 33, 58)),
          code + " unknown block reason falls back to the title");
    }
    Lang.setActive("ko");
    check(Lang.keyCount() == 1361, "1298 keys");
    check("대기 APK 차단: 업데이트를 설치할 수 없어요".equals(Lang.f("update_diag_pending_block", Lang.t("update_blocked_title"))),
        "ko diag pending-block line");
    check("저장 공간 잔존: 저장 공간 정리 · 오래된 .idsig/.part 2건 1.50 KB".equals(
            Lang.f("update_diag_storage", UpdateStorage.spaceLine(false, 0L, 2, 1_500L))),
        "ko diag storage line with the storage spaceLine");
    check("파일 지우기".equals(Lang.t("update_dl_delete_btn"))
            && Lang.t("update_dl_delete_a11y").contains("업데이트 파일"),
        "ko popup delete shortcut labels");
    Lang.setActive("ko");
  }

  /**
   * v0.3.16 live: the real GitHub release v0.3.16 shapes recorded in docs/releases/v0.3.16.md and
   * the captured 302 Location pinned as LIVE_LOCATION_0316.
   */
  private static void v0316Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.16 live User-Agent");
    check(LIVE_LOCATION_0316.length() == LIVE_LOCATION_0316_LEN,
        "v0.3.16 live 302 Location length pinned (" + LIVE_LOCATION_0316_LEN + ")");
    check(LIVE_LOCATION_0316.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_0316.contains("PadGuard-0.3.16.apk")
            && LIVE_LOCATION_0316.contains("response-content-disposition=attachment"),
        "v0.3.16 live 302 Location points at the signed release asset");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0316) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_0316),
        "v0.3.16: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    AppUpdater.Release fallback = AppUpdater.fallbackRelease("v0.3.16");
    check(fallback.apkUrl.endsWith("/v0.3.16/PadGuard-0.3.16.apk"),
        "fallbackRelease(v0.3.16) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.16.md");
    check(notes.contains(LIVE_LOCATION_0316) && notes.contains("1291키") && notes.contains("v0.3.17")
            && notes.contains("802,788") && notes.contains("22줄"),
        "v0.3.16 notes record the live Location, key count, APK size, 22-line budget and next candidates");
    check(notes.contains("b92ea9fbcf7eb12f535c06b2558212625e97d6a9389a11418b894510450937ad")
            && notes.contains(" ms"),
        "v0.3.16 notes carry the APK SHA-256 and live timing");
    check(InstallCheck.pendingBlock("", 35, 57, 33, 56).equals(InstallCheck.MIN_SDK)
            && InstallCheck.pendingBlock("", 28, 57, 33, 57).equals(InstallCheck.SAME_VERSION)
            && InstallCheck.pendingBlock("", 28, 58, 33, 57).equals(InstallCheck.OK),
        "v0.3.16 live: pendingBlock minsdk / same / ok");
    check("저장 공간 정리 · 받아 둔 업데이트 파일 692.05 KB · 오래된 .idsig/.part 3건 1.50 KB"
            .equals(UpdateStorage.spaceLine(true, 692_045L, 3, 1_500L)),
        "v0.3.16 live: UpdateStorage.spaceLine ko");
    check("성공 1 · 취소 0 · 실패 1".equals(DownloadHistory.summaryCountsLine(java.util.Arrays.asList(
            new DownloadHistory.Record("ok", 1_798_620_000_000L, 1L, "PadGuard-0.3.16.apk", ""),
            new DownloadHistory.Record("failed", 1_798_620_000_000L - 1, 1L, "", "HTTP 503")))),
        "v0.3.16 live: summaryCountsLine");
    check("필터 적용: 확인 · HTTP 5xx 1".equals(Lang.f("update_summary_shortcut_a11y", "확인 · HTTP 5xx 1")),
        "v0.3.16 live: ko shortcut a11y");
    check("설치할 수 없어요".equals(Lang.t("update_install_blocked_btn"))
            && Lang.t("update_pending_delete_hint").startsWith("[파일 지우기]"),
        "v0.3.16 live: ko blocked button and delete hint");
    check(Lang.keyCount() == 1361 && AppUpdater.MAX_APK_BYTES == 67108864L,
        "v0.3.16 live shapes: 1291 keys and the 64 MB APK cap");
    Lang.setActive("ko");
  }

  /**
   * v0.3.17 live: the real GitHub release v0.3.17 shapes recorded in docs/releases/v0.3.17.md and
   * the captured 302 Location pinned as LIVE_LOCATION_0317.
   */
  private static void v0317Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.17 live User-Agent");
    check(LIVE_LOCATION_0317.length() == LIVE_LOCATION_0317_LEN,
        "v0.3.17 live 302 Location length pinned (" + LIVE_LOCATION_0317_LEN + ")");
    check(LIVE_LOCATION_0317.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_0317.contains("PadGuard-0.3.17.apk")
            && LIVE_LOCATION_0317.contains("response-content-disposition=attachment"),
        "v0.3.17 live 302 Location points at the signed release asset");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0317) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_0317),
        "v0.3.17: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    AppUpdater.Release fallback = AppUpdater.fallbackRelease("v0.3.17");
    check(fallback.apkUrl.endsWith("/v0.3.17/PadGuard-0.3.17.apk"),
        "fallbackRelease(v0.3.17) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.17.md");
    check(notes.contains(LIVE_LOCATION_0317) && notes.contains("1298키") && notes.contains("v0.3.18")
            && notes.contains("806,884"),
        "v0.3.17 notes record the live Location, key count, APK size and next candidates");
    check(notes.contains("835bc5835c10f526b1f74b200d582b873cb88d0ec69326d6da1f0c070be61f57")
            && notes.contains(" ms"),
        "v0.3.17 notes carry the APK SHA-256 and live timing");
    check("58|1798650000000".equals(InstallCheck.installedStamp(58, 1_798_650_000_000L))
            && InstallCheck.installedStateStale("58|1798650000000", "58|1798650000001")
            && !InstallCheck.installedStateStale("", "58|1798650000000"),
        "v0.3.17 live: installedStamp / installedStateStale");
    check(DownloadHistory.pendingBlockReason(InstallCheck.pendingBlock("", 35, 58, 33, 57), 35, 58, 33, 57)
                .equals(DownloadHistory.pendingCompatNotice(35, 58, 33, 57))
            && DownloadHistory.pendingBlockReason("signer_mismatch", 0, 0, 33, 57)
                .equals(Lang.t("update_sig_mismatch_text"))
            && DownloadHistory.pendingBlockReason("mystery", 0, 0, 33, 57)
                .equals(Lang.t("update_blocked_title")),
        "v0.3.17 live: pendingBlockReason minsdk / signer / fallback");
    check(Lang.f("update_diag_pending_block", "사유").equals("대기 APK 차단: 사유")
            && Lang.f("update_diag_storage", "줄").equals("저장 공간 잔존: 줄")
            && "파일 지우기".equals(Lang.t("update_dl_delete_btn")),
        "v0.3.17 live: ko diagnostics lines and popup delete label");
    check(Lang.keyCount() == 1361 && AppUpdater.MAX_APK_BYTES == 67108864L,
        "v0.3.17 live shapes: 1298 keys and the 64 MB APK cap");
    Lang.setActive("ko");
  }

  /**
   * v1.0.0 progress: six-language wording for the final release What's New bullets and the audit
   * helpers (signerCompatState · orphan 6h boundary · diagnosticsWithRecords · complete-line
   * codec cut), plus the 1303-key table.
   */
  private static void v100Progress() throws Exception {
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {"whatsnew_v100_1", "whatsnew_v100_2", "whatsnew_v100_3",
          "whatsnew_v100_4", "whatsnew_v100_5"}) {
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
        check(!v.contains("MiB") && !v.contains("KiB") && !v.contains("GiB") && !v.contains("TiB"),
            code + " " + k + " has no binary unit");
      }
      check(InstallCheck.signerCompatState("aaaa", "bbbb,aaaa") == InstallCheck.SIGNER_STATE_MATCH
              && InstallCheck.signerCompatState("aaaa", "bbbb") == InstallCheck.SIGNER_STATE_MISMATCH
              && InstallCheck.signerCompatState("", "aaaa") == InstallCheck.SIGNER_STATE_UNKNOWN,
          code + " signer rotation compat state");
      long max = AppUpdater.ORPHAN_PART_MAX_AGE_MS;
      check(!AppUpdater.isOrphanPartStale(1_000_000L, 1_000_000L + max, max)
              && AppUpdater.isOrphanPartStale(1_000_000L, 1_000_001L + max, max),
          code + " orphan part 6h boundary");
    }
    Lang.setActive("ko");
    check(Lang.keyCount() == 1361, "1303 keys");
    String report = UpdateHistory.diagnosticsWithRecords(
        Lang.t("update_diag_title"),
        java.util.Arrays.asList("고정 줄"),
        java.util.Arrays.asList("\u2022 다운로드 1"),
        "다운로드 통계",
        java.util.Arrays.asList("확인 요약"),
        java.util.Arrays.asList("\u2022 확인 1"));
    check(report.contains("고정 줄") && report.contains("다운로드 통계") && report.contains("확인 요약")
            && report.contains("\u2022 확인 1") && !report.contains("MiB")
            && report.startsWith(Lang.t("update_diag_title")),
        "ko diagnosticsWithRecords wording and order");
    check(ScoreReading.decode("v1\ncom.kakao.talk|10|0|1798600000000").size() == 1
            && ScoreReading.decode("v1\ncom.kakao.talk|10|0|").isEmpty(),
        "reading codec accepts a full time and skips a missing one");
    check("최종 정식 1.0.0 릴리스".equals(Lang.t("whatsnew_v100_1").split(" — ")[0]),
        "ko v1.0.0 whatsnew lead");
    Lang.setActive("ko");
  }

  /**
   * v1.0.0 live: the real GitHub release v1.0.0 shapes recorded in docs/releases/v1.0.0.md and
   * the captured 302 Location pinned as LIVE_LOCATION_100.
   */
  private static void v100Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v1.0.0 live User-Agent");
    check(LIVE_LOCATION_100.length() == LIVE_LOCATION_100_LEN,
        "v1.0.0 live 302 Location length pinned (" + LIVE_LOCATION_100_LEN + ")");
    check(LIVE_LOCATION_100.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_100.contains("PadGuard-1.0.0.apk")
            && LIVE_LOCATION_100.contains("response-content-disposition=attachment"),
        "v1.0.0 live 302 Location points at the signed release asset");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_100) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_100),
        "v1.0.0: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    AppUpdater.Release fallback = AppUpdater.fallbackRelease("v1.0.0");
    check(fallback.apkUrl.endsWith("/v1.0.0/PadGuard-1.0.0.apk"),
        "fallbackRelease(v1.0.0) builds the canonical download URL");
    String notes = read("docs/releases/v1.0.0.md");
    check(notes.contains(LIVE_LOCATION_100) && notes.contains("1303키") && notes.contains("v1.0.1")
            && notes.contains("806,884"),
        "v1.0.0 notes record the live Location, key count, APK size and next candidates");
    check(notes.contains("3295f2f8873588bdaf46dc26fb958643e74f8fef47f0f7f124eb8e21eb8e4bc4")
            && notes.contains(" ms"),
        "v1.0.0 notes carry the APK SHA-256 and live timing");
    check(InstallCheck.SIGNER_STATE_MATCH == InstallCheck.signerCompatState("aaaa", "bbbb,aaaa")
            && InstallCheck.SIGNER_STATE_MISMATCH == InstallCheck.signerCompatState("aaaa", "bbbb"),
        "v1.0.0 live: signerCompatState");
    check(UpdateHistory.diagnosticsWithRecords(
                "헤더", java.util.Arrays.asList("줄"), null, null, null, null)
            .equals(UpdateHistory.diagnostics("헤더", java.util.Arrays.asList("줄"))),
        "v1.0.0 live: diagnosticsWithRecords with no records equals the plain diagnostics");
    check(Lang.keyCount() == 1361 && AppUpdater.MAX_APK_BYTES == 67108864L,
        "v1.0.0 live shapes: 1303 keys and the 64 MB APK cap");
    Lang.setActive("ko");
  }

  /**
   * v0.3.14 live: the real GitHub release v0.3.14 shapes recorded in docs/releases/v0.3.14.md and
   * the captured 302 Location pinned as LIVE_LOCATION_0314.
   */
  private static void v0314Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.14 live User-Agent");
    check(LIVE_LOCATION_0314.length() == LIVE_LOCATION_0314_LEN, "v0.3.14 live 302 Location length pinned (" + LIVE_LOCATION_0314_LEN + ")");
    check(LIVE_LOCATION_0314.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_0314.contains("PadGuard-0.3.14.apk")
            && LIVE_LOCATION_0314.contains("response-content-disposition=attachment"),
        "v0.3.14 live 302 Location points at the signed release asset");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0314) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_0314),
        "v0.3.14: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    AppUpdater.Release fallback = AppUpdater.fallbackRelease("v0.3.14");
    check(fallback.apkUrl.endsWith("/v0.3.14/PadGuard-0.3.14.apk"), "fallbackRelease(v0.3.14) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.14.md");
    check(notes.contains(LIVE_LOCATION_0314) && notes.contains("1258키") && notes.contains("v0.3.15")
            && notes.contains("실기기 미검증"),
        "v0.3.14 release notes record the measured live Location, key count, next candidates and device caveat");
    check(notes.contains("790,500") && notes.contains("848 ms") && notes.contains("370 ms")
            && notes.contains("947자") && notes.contains("14개") && notes.contains("11개"),
        "v0.3.14 release notes record the measured size, probe timings, Location length, progress events and TalkBack buckets");
    long now = 1_798_620_000_000L;
    check("update_next_tls".equals(UpdateHistory.nextActionKey("SSL handshake failed"))
            && "update_next_other".equals(UpdateHistory.nextActionKey("invalid release json"))
            && "update_next_other".equals(UpdateHistory.nextActionKey("blocked redirect"))
            && "update_next_other".equals(UpdateHistory.nextActionKey("HTTP 404"))
            && "update_next_http_403".equals(UpdateHistory.nextActionKey("HTTP 403"))
            && "update_next_http_5xx".equals(UpdateHistory.nextActionKey("HTTP 503"))
            && "".equals(UpdateHistory.nextActionKey("")),
        "v0.3.14 live shapes: check next action keys including the other-class guidance");
    check(Lang.t("update_next_other").startsWith("응답 형식·차단·403 아닌 4xx")
            && "update_next_other".equals(UpdateHistory.categoryNextActionKey("other"))
            && UpdateHistory.categoryNextAction("other").equals(Lang.t("update_next_other")),
        "v0.3.14 live shapes: other-class next action sentence");
    List<UpdateHistory.Record> checks = new ArrayList<>();
    checks.add(new UpdateHistory.Record(true, now, "", 100L));
    checks.add(new UpdateHistory.Record(false, now - 1000, "HTTP 403"));
    checks.add(new UpdateHistory.Record(false, now - 2000, "HTTP 503"));
    checks.add(new UpdateHistory.Record(false, now - 3000, "connect timed out"));
    checks.add(new UpdateHistory.Record(false, now - 4000, "Unable to resolve host api.github.com"));
    checks.add(new UpdateHistory.Record(false, now - 5000, "HTTP 404"));
    List<DownloadHistory.Record> dls = java.util.Arrays.asList(
        new DownloadHistory.Record("ok", now, 305L, "PadGuard-0.3.14.apk", ""),
        new DownloadHistory.Record("failed", now - 1000, 900L, "", "HTTP 503"),
        new DownloadHistory.Record("failed", now - 2000, 900L, "", "HTTP 403"));
    String s4 = UpdateHistory.summaryDialogBody(checks, dls, "all", "all");
    check(s4.contains("필터 선택: 전체 6") && s4.contains("필터 선택: 전체 3")
            && !s4.contains("%1$") && !s4.contains("%4$"),
        "v0.3.14 live shapes: 4-arg summary filter state lines");
    check("확인 · HTTP 5xx 1".equals(UpdateHistory.filterShortcutLabel("http5xx", checks))
            && "확인 · 그 밖의 실패 1".equals(UpdateHistory.filterShortcutLabel("other", checks))
            && UpdateHistory.filterShortcutLabel("all", checks).isEmpty(),
        "v0.3.14 live shapes: summary shortcut labels");
    check("http5xx".equals(UpdateHistory.migrateStoredFilter(" http5xx "))
            && UpdateHistory.migrateStoredFilter("bogus").isEmpty()
            && UpdateHistory.migrateStoredFilter(null).isEmpty()
            && "timeout".equals(DownloadHistory.migrateStoredFilter(" timeout "))
            && DownloadHistory.migrateStoredFilter("fail").isEmpty(),
        "v0.3.14 live shapes: filter pref migration");
    List<DownloadHistory.Record> ten = new ArrayList<>();
    for (int i = 0; i < 10; i++) ten.add(new DownloadHistory.Record(i % 2 == 0 ? "ok" : "failed", now - i * 1000L, 200L,
        i % 2 == 0 ? "PadGuard-0.3.14.apk" : "", i % 2 == 0 ? "" : "HTTP 503"));
    check(DownloadHistory.collapsible(ten) && !DownloadHistory.collapsible(ten.subList(0, 5))
            && DownloadHistory.visibleRecords(ten, false).size() == 5
            && DownloadHistory.visibleRecords(ten, true).size() == 10
            && "자세히 보기".equals(DownloadHistory.toggleLabel(false))
            && "접기".equals(DownloadHistory.toggleLabel(true))
            && "다운로드 기록 10건 자세히 보기".equals(DownloadHistory.toggleA11y(ten, false)),
        "v0.3.14 live shapes: download 6→5 fold");
    check(NarrowLayout.dialogBoxCapPx(2040, 1200, 840) == 2040
            && NarrowLayout.dialogBoxCapPx(306, 360, 72) == 432
            && NarrowLayout.dialogBoxCapPx(2040, 2600, 72) == 2672
            && NarrowLayout.dialogBoxCapPx(0, 0, 0) == 0,
        "v0.3.14 live shapes: dialogBoxCapPx floor");
    List<DownloadHistory.Record> damaged = new ArrayList<>();
    for (int i = 0; i < 10; i++) damaged.add(new DownloadHistory.Record("weird", now - i * 1000L, 50L, "", "HTTP 403"));
    damaged.add(new DownloadHistory.Record("failed", now - 20_000L, 900L, "", "HTTP 503"));
    check(DownloadHistory.validCount(damaged) == 1 && DownloadHistory.failureCount(damaged) == 1
            && DownloadHistory.categoryCountsLine(damaged).contains("HTTP 5xx 1")
            && "HTTP 5xx · HTTP 503".equals(DownloadHistory.newestFailureLabel(damaged))
            && UpdateHistory.recordsSummary(java.util.Collections.singletonList(new UpdateHistory.Record(true, now, "", 100L)), damaged)
                .equals("확인 1건(성공률 100%) · 다운로드 1건(성공률 0%)"),
        "v0.3.14 live shapes: unknown download outcomes excluded from the window and recordsSummary");
    StringBuilder pad = new StringBuilder();
    for (int i = 0; i < 130; i++) pad.append('q');
    String lr = pad + " HTTP 503";
    UpdateHistory.Record longRec = new UpdateHistory.Record(false, now, UpdateHistory.sanitizeError(lr), 100L, lr);
    check(UpdateHistory.nextAction(longRec).equals(Lang.t("update_next_http_5xx"))
            && "확인 실패 상세 · HTTP 503".equals(UpdateHistory.detailTitle(longRec))
            && UpdateHistory.line(longRec, "12-30 15:00").endsWith("— HTTP 503"),
        "v0.3.14 live shapes: 400-char detail classification on every check surface");
    check(UpdateHistory.canUndo("raw", 3, "") && UpdateHistory.canUndo("raw", 3, "[{}]")
            && DownloadHistory.canUndo("raw", 2, "  ") && !DownloadHistory.canUndo("", 2, "")
            && !UpdateHistory.canUndo("raw", 3, "[{\"ok\":true,\"at\":1798600000000}]"),
        "v0.3.14 live shapes: canUndo re-surface rule");
    check("필터 선택: 전체 1".equals(UpdateHistory.filterStateLine("http5xx", java.util.Collections.singletonList(checks.get(1))))
            && "필터 선택: HTTP 403 1".equals(UpdateHistory.filterStateLine("http403", java.util.Collections.singletonList(checks.get(1))))
            && UpdateHistory.diagShareBody("0.3.14", "REPORT", "http5xx", java.util.Collections.singletonList(checks.get(1)))
                .startsWith("PadGuard v0.3.14 업데이트 진단 · 필터 선택: 전체 1 · 최근 1건 중 성공 0건 (0%)")
            && "필터 선택: HTTP 5xx 1".equals(DownloadHistory.filterStateLine("http5xx", dls)),
        "v0.3.14 live shapes: effectiveFilter on filter state lines and share header");
    check(Lang.keyCount() == 1361 && AppUpdater.MAX_APK_BYTES == 67108864L,
        "v0.3.14 live shapes: 1258 keys and the 64 MB APK cap");
    Lang.setActive("ko");
  }

  /**
   * v0.3.15 live: the real GitHub release v0.3.15 shapes recorded in docs/releases/v0.3.15.md and
   * the captured 302 Location pinned as LIVE_LOCATION_0315.
   */
  private static void v0315Live() throws Exception {
    Lang.setActive("ko");
    check(AppUpdater.USER_AGENT.equals("PadGuard/1.0.1"), "v0.3.15 live User-Agent");
    check(LIVE_LOCATION_0315.length() == LIVE_LOCATION_0315_LEN,
        "v0.3.15 live 302 Location length pinned (" + LIVE_LOCATION_0315_LEN + ")");
    check(LIVE_LOCATION_0315.startsWith("https://release-assets.githubusercontent.com/")
            && LIVE_LOCATION_0315.contains("PadGuard-0.3.15.apk")
            && LIVE_LOCATION_0315.contains("response-content-disposition=attachment"),
        "v0.3.15 live 302 Location points at the signed release asset");
    check(AppUpdater.isAllowedDownloadUrl(LIVE_LOCATION_0315) && AppUpdater.hasUrlSafeChars(LIVE_LOCATION_0315),
        "v0.3.15: the live signed 302 Location passes isAllowedDownloadUrl and hasUrlSafeChars");
    AppUpdater.Release fallback = AppUpdater.fallbackRelease("v0.3.15");
    check(fallback.apkUrl.endsWith("/v0.3.15/PadGuard-0.3.15.apk"),
        "fallbackRelease(v0.3.15) builds the canonical download URL");
    String notes = read("docs/releases/v0.3.15.md");
    check(notes.contains(LIVE_LOCATION_0315) && notes.contains("1271키") && notes.contains("v0.3.16")
            && notes.contains("실기기 미검증"),
        "v0.3.15 release notes record the measured live Location, key count, next candidates and device caveat");
    check(notes.contains("794,596") && notes.contains("588 ms") && notes.contains("470 ms")
            && notes.contains("949자") && notes.contains("14개") && notes.contains("11개"),
        "v0.3.15 release notes record the measured size, probe timings, Location length, progress events and TalkBack buckets");
    long now = 1_798_620_000_000L;
    check("update_next_tls".equals(UpdateHistory.nextActionKey("SSL handshake failed"))
            && "update_next_other".equals(UpdateHistory.nextActionKey("invalid release json"))
            && "update_next_other".equals(UpdateHistory.nextActionKey("blocked redirect"))
            && "update_next_other".equals(UpdateHistory.nextActionKey("HTTP 404"))
            && "update_next_http_403".equals(UpdateHistory.nextActionKey("HTTP 403"))
            && "update_next_http_5xx".equals(UpdateHistory.nextActionKey("HTTP 503"))
            && "".equals(UpdateHistory.nextActionKey("")),
        "v0.3.15 live shapes: check next action keys including the TLS split");
    check(Lang.t("update_next_other").startsWith("응답 형식·차단·403 아닌 4xx")
            && Lang.t("update_next_tls").contains("Wi-Fi")
            && "update_next_tls".equals(UpdateHistory.categoryNextActionKey("tls"))
            && UpdateHistory.categoryNextAction("tls").equals(Lang.t("update_next_tls")),
        "v0.3.15 live shapes: TLS and other next action sentences");
    List<UpdateHistory.Record> checks = new ArrayList<>();
    checks.add(new UpdateHistory.Record(true, now, "", 100L));
    checks.add(new UpdateHistory.Record(false, now - 1000, "HTTP 403"));
    checks.add(new UpdateHistory.Record(false, now - 2000, "HTTP 503"));
    checks.add(new UpdateHistory.Record(false, now - 3000, "connect timed out"));
    checks.add(new UpdateHistory.Record(false, now - 4000, "Unable to resolve host api.github.com"));
    checks.add(new UpdateHistory.Record(false, now - 4500, "SSL handshake failed"));
    checks.add(new UpdateHistory.Record(false, now - 5000, "HTTP 404"));
    List<DownloadHistory.Record> dls = java.util.Arrays.asList(
        new DownloadHistory.Record("ok", now, 305L, "PadGuard-0.3.15.apk", ""),
        new DownloadHistory.Record("failed", now - 1000, 900L, "", "HTTP 503"),
        new DownloadHistory.Record("failed", now - 2000, 900L, "", "SSL handshake failed"));
    String s4 = UpdateHistory.summaryDialogBody(checks, dls, "all", "all");
    check(s4.contains("필터 선택: 전체 7") && s4.contains("필터 선택: 전체 3")
            && s4.contains("확인 실패 분류 · HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 · 오프라인 1 · TLS 1 · 그 밖의 실패 1")
            && s4.contains("다운로드 실패 분류 · HTTP 5xx 1 · TLS 1")
            && !s4.contains("HTTP 403 0") && !s4.contains("%1$") && !s4.contains("%4$"),
        "v0.3.15 live shapes: 4-arg summary filter lines, compact check classes with TLS and download classes");
    List<UpdateHistory.SummaryShortcut> sc = UpdateHistory.summaryFilterShortcuts(checks, dls, "all", "all", 2);
    check(sc.size() == 2 && !sc.get(0).downloads && "http403".equals(sc.get(0).filter)
            && sc.get(1).downloads && "http5xx".equals(sc.get(1).filter),
        "v0.3.15 live shapes: two shortcuts alternate check → download");
    List<UpdateHistory.SummaryShortcut> one = UpdateHistory.summaryFilterShortcuts(checks,
        java.util.Collections.singletonList(new DownloadHistory.Record("failed", now, 900L, "", "SSL handshake failed")),
        "all", "all", 1);
    check(one.size() == 1 && one.get(0).downloads && "tls".equals(one.get(0).filter),
        "v0.3.15 live shapes: the single slot goes to the newer download TLS failure");
    check("확인 · TLS 1".equals(UpdateHistory.filterShortcutLabel("tls", checks))
            && "다운로드 · TLS 1".equals(DownloadHistory.filterShortcutLabel("tls", dls))
            && UpdateHistory.filterShortcutLabel("all", checks).isEmpty()
            && DownloadHistory.filterShortcutLabel("ok", dls).isEmpty(),
        "v0.3.15 live shapes: shortcut labels");
    check("tls".equals(UpdateHistory.toggleClassFilter("all", "tls"))
            && "all".equals(UpdateHistory.toggleClassFilter("tls", "tls"))
            && "http5xx".equals(UpdateHistory.toggleClassFilter("tls", "http5xx"))
            && "success".equals(UpdateHistory.toggleClassFilter("success", "success"))
            && "all".equals(DownloadHistory.toggleClassFilter("tls", "tls"))
            && "ok".equals(DownloadHistory.toggleClassFilter("ok", "ok"))
            && DownloadHistory.isClassFilter("tls") && !DownloadHistory.isClassFilter("ok"),
        "v0.3.15 live shapes: tap-again-to-clear toggles");
    check(DownloadHistory.pendingMetaLine(56, 28).equals("versionCode 56 · minSdk 28")
            && DownloadHistory.pendingMetaInfoLine(56, 28).equals("대기 APK 정보 · versionCode 56 · minSdk 28")
            && DownloadHistory.pendingCompatNotice(34, 56, 33, 55).contains("Android API 34")
            && DownloadHistory.pendingCompatNotice(28, 56, 33, 56).contains("versionCode가 같아요(56)")
            && DownloadHistory.pendingCompatNotice(34, 56, 33, 56).contains("Android API 34")
            && DownloadHistory.pendingCompatNotice(28, 55, 33, 56).isEmpty()
            && DownloadHistory.pendingCompatNotice(0, 0, 33, 56).isEmpty(),
        "v0.3.15 live shapes: waiting APK meta and compat notice");
    DownloadHistory.Record okRec = new DownloadHistory.Record("ok", now, 300L, "PadGuard-0.3.15.apk", "");
    String d7 = DownloadHistory.detailMessage(okRec, "12-30 17:00", "PadGuard-0.3.15.apk", 794596L,
        "35e79252e21bdd7e28747dcf45a1dec6d8f8668ffdccb6e4f8de53b1ff2eff30", "612dfbf9\u202632948c", 1);
    String d9 = DownloadHistory.detailMessage(okRec, "12-30 17:00", "PadGuard-0.3.15.apk", 794596L,
        "35e79252e21bdd7e28747dcf45a1dec6d8f8668ffdccb6e4f8de53b1ff2eff30", "612dfbf9\u202632948c", 1,
        DownloadHistory.pendingMetaInfoLine(56, 28), DownloadHistory.pendingCompatNotice(28, 56, 33, 56));
    check(d7.equals(DownloadHistory.detailMessage(okRec, "12-30 17:00", "PadGuard-0.3.15.apk", 794596L,
            "35e79252e21bdd7e28747dcf45a1dec6d8f8668ffdccb6e4f8de53b1ff2eff30", "612dfbf9\u202632948c", 1, "", ""))
            && d9.contains("대기 APK 서명 키 · 612dfbf9\u202632948c · 일치\n대기 APK 정보 · versionCode 56 · minSdk 28\n")
            && d9.endsWith("설치해도 버전이 바뀌지 않아요."),
        "v0.3.15 live shapes: 7-arg equals 9-arg with empty extras and 9-arg appends meta then notice");
    check("tls".equals(DownloadHistory.failureClassOf(new DownloadHistory.Record("failed", now, 1L, "", "SSL handshake failed")))
            && "http5xx".equals(DownloadHistory.failureClassOf(new DownloadHistory.Record("failed", now, 1L, "", "HTTP 503 / SSL")))
            && "checksum".equals(DownloadHistory.failureClassOf(new DownloadHistory.Record("sha", now, 1L, "", "SSL handshake failed")))
            && "space".equals(DownloadHistory.failureClassOf(new DownloadHistory.Record("space", now, 1L, "", "SSL handshake failed"))),
        "v0.3.15 live shapes: download class priority with TLS");
    check(Lang.keyCount() == 1361 && AppUpdater.MAX_APK_BYTES == 67108864L,
        "v0.3.15 live shapes: 1271 keys and the 64 MB APK cap");
    Lang.setActive("ko");
  }

  private static String rep(char c, int n) {
    StringBuilder sb = new StringBuilder(n);
    for (int i = 0; i < n; i++) sb.append(c);
    return sb.toString();
  }

  private static void eq(Object want, Object got, String label) {
    check(want == null ? got == null : want.equals(got),
        label + " (want " + want + ", got " + got + ")");
  }

  private static String read(String path) throws IOException {
    return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
  }

  private static void check(boolean ok, String label) {
    checks++;
    if (!ok) throw new AssertionError("FAILED: " + label);
  }

  private static final class MapStore implements Lang.Store {
    private final Map<String, String> data = new HashMap<>();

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
