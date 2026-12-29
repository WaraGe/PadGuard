// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java one-tap diagnostic report (v0.0.2). No Android imports so the report format
// is covered by the desktop JVM tests.
package dev.warage.padguard;

/**
 * Builds the plain-text diagnostic summary the Guard tab can copy or share in one tap: verdict,
 * the raw values behind it, the DeviceConfig sync mode, which change methods are available, and
 * the notification guard's counts. Values that could not be read are printed as unknown — the
 * report never guesses — and it contains no personal data beyond the device model line.
 */
public final class Diagnostic {
  private Diagnostic() {}

  /** Longest value one report line prints; a longer value is cut with an ellipsis. */
  public static final int MAX_FIELD_CHARS = 80;

  /**
   * v0.1.16: longest Service Doctor line the shared report prints. The localized detail lines
   * (Russian / Thai) are longer than a plain field value, so they get their own bound — still
   * one line each (control characters folded) and still cut with an ellipsis.
   */
  public static final int MAX_DOCTOR_LINE_CHARS = 240;

  /** Notification states, the same numeric contract as {@code AppStatus}. */
  public static final int NOTIF_UNKNOWN = -1;
  public static final int NOTIF_BLOCKED = 0;
  public static final int NOTIF_ALLOWED = 1;

  /**
   * Live per-app checks the Android layer supplies (a test seam: the tally below stays pure Java).
   */
  public interface AppCheck {
    boolean installed(String pkg);

    boolean batteryExempt(String pkg);

    /** {@link #NOTIF_UNKNOWN}, {@link #NOTIF_BLOCKED} or {@link #NOTIF_ALLOWED}. */
    int notificationState(String pkg);
  }

  /**
   * Fills the report's tracked-app counters from the tracked list. v0.0.3: the total counts the
   * apps that are actually installed (the same apps the other three counters look at), so a
   * tracked package that was later uninstalled can no longer make the report read like
   * {@code total=8 battery_exempt=5} with an unexplained gap. v0.0.4: needs-attention uses the one
   * shared rule {@link TrackerApps#needsAttention(boolean, int)} (battery optimization still on,
   * notifications blocked, or notifications unreadable) — the same rule as the Notify tab summary,
   * the 완료 badge and the 점검 필요만 filter.
   */
  public static void tally(Report r, java.util.List<String> tracked, AppCheck check) {
    if (r == null || tracked == null || check == null) return;
    int total = 0;
    int exempt = 0;
    int allowed = 0;
    int attention = 0;
    for (String pkg : tracked) {
      if (pkg == null || !check.installed(pkg)) continue;
      total++;
      boolean isExempt = check.batteryExempt(pkg);
      int ns = check.notificationState(pkg);
      if (isExempt) exempt++;
      if (ns == NOTIF_ALLOWED) allowed++;
      if (TrackerApps.needsAttention(isExempt, ns)) attention++;
    }
    r.trackedTotal = total;
    r.trackedBatteryExempt = exempt;
    r.trackedNotifAllowed = allowed;
    r.trackedNeedsAttention = attention;
  }

  /**
   * Everything the report prints. Defaults describe an unread state. v0.0.6: adds the read-only
   * ColorOS Athena status, the Settings.Global boot counter and the tracked-list backup schema
   * version, and splits out how many installed tracked apps still need a battery exemption.
   */
  public static final class Report {
    public String appVersion = "";
    public String time = "";
    /** v0.1.11: when the Guard state was last checked successfully (blank = not shown). */
    public String lastCheck = "";
    public String device = "";
    public String android = "";
    public int monitor = PhantomProcess.MONITOR_UNSET;
    public long maxPhantom = -1;
    public int verdict = PhantomProcess.VERDICT_UNKNOWN;
    public int source = PhantomProcess.SOURCE_NONE;
    public int sync = PhantomProcess.SYNC_UNKNOWN;
    public boolean adbGranted;
    public boolean rootCached;
    /** v0.0.6: ColorOS Athena fast-freeze status (enabled / disabled / unknown). */
    public int athena = PhantomProcess.ATHENA_UNKNOWN;
    /** v0.0.6: {@code Settings.Global boot_count} (the stamp that decides cache validity), or -1. */
    public int bootCount = -1;
    /** v0.0.6: schema version the tracked-list backup export writes ({@link TrackerBackup#VERSION}). */
    public int backupSchema = TrackerBackup.VERSION;
    public int trackedTotal;
    public int trackedBatteryExempt;
    public int trackedNotifAllowed;
    public int trackedNeedsAttention;
    /** v0.1.16: Service Doctor rows (7) and detected OEM id; null / default when not collected. */
    public java.util.List<ServiceDoctor.Check> doctorChecks;
    public String doctorOem = OemGuide.GENERIC;
  }

  public static String build(Report r) {
    Report x = r == null ? new Report() : r;
    StringBuilder sb = new StringBuilder();
    String ver = text(x.appVersion);
    sb.append("PadGuard");
    if (!ver.isEmpty() && !"unknown".equals(ver)) sb.append(' ').append(ver);
    sb.append(" diagnostic report\n");
    sb.append("time: ").append(text(x.time)).append('\n');
    if (x.lastCheck != null && !x.lastCheck.trim().isEmpty()) {
      sb.append("last check: ").append(text(x.lastCheck)).append('\n');
    }
    sb.append("device: ").append(text(x.device)).append('\n');
    sb.append("android: ").append(text(x.android)).append('\n');
    sb.append("verdict: ").append(stateName(x.verdict)).append('\n');
    sb.append("source: ").append(sourceName(x.source)).append('\n');
    sb.append("settings_enable_monitor_phantom_procs: ").append(monitorName(x.monitor)).append('\n');
    sb.append("device_config max_phantom_processes: ").append(maxName(x.maxPhantom)).append('\n');
    sb.append("device_config sync_disabled_for_tests: ").append(syncName(x.sync)).append('\n');
    sb.append("athena fast freeze: ").append(athenaName(x.athena)).append('\n');
    sb.append("boot_count: ").append(bootCountName(x.bootCount)).append('\n');
    sb.append("WRITE_SECURE_SETTINGS: ").append(x.adbGranted ? "granted" : "not granted").append('\n');
    sb.append("su (cached root): ").append(x.rootCached ? "available" : "not available").append('\n');
    int total = Math.max(0, x.trackedTotal);
    int exempt = Math.max(0, x.trackedBatteryExempt);
    sb.append("tracked apps: total=")
        .append(total)
        .append(" battery_exempt=")
        .append(exempt)
        .append(" battery_exempt_needed=")
        .append(Math.max(0, total - exempt))
        .append(" notifications_allowed=")
        .append(Math.max(0, x.trackedNotifAllowed))
        .append(" needs_attention=")
        .append(Math.max(0, x.trackedNeedsAttention))
        .append('\n');
    sb.append("backup schema: ")
        .append(x.backupSchema > 0 ? String.valueOf(x.backupSchema) : "unknown")
        .append('\n');
    // v0.1.16: the same Service Doctor verdicts the Guard card's [진단 요약 복사] button copies —
    // counts, detected OEM name and one line per check (state code, check id, localized title and
    // detail). Every line goes through the one-line sanitizer (secret / path masking included).
    if (x.doctorChecks != null && !x.doctorChecks.isEmpty()) {
      java.util.List<ServiceDoctor.Check> dr = x.doctorChecks;
      sb.append("service doctor: ")
          .append(ServiceDoctor.count(dr, ServiceDoctor.STATE_OK))
          .append(" ok, ")
          .append(ServiceDoctor.count(dr, ServiceDoctor.STATE_MANUAL))
          .append(" manual, ")
          .append(ServiceDoctor.count(dr, ServiceDoctor.STATE_UNKNOWN))
          .append(" unknown\n");
      sb.append("service doctor oem: ")
          .append(oneLine(Lang.t(OemGuide.nameKey(x.doctorOem)), MAX_DOCTOR_LINE_CHARS))
          .append('\n');
      for (ServiceDoctor.Check c : dr) {
        if (c == null) continue;
        sb.append("service doctor [")
            .append(ServiceDoctor.stateCode(c.state))
            .append("] ")
            .append(oneLine(c.id == null ? "?" : c.id, 40))
            .append(": ")
            .append(oneLine(c.titleKey == null ? null : Lang.t(c.titleKey), MAX_DOCTOR_LINE_CHARS))
            .append(" — ")
            .append(oneLine(c.detail, MAX_DOCTOR_LINE_CHARS))
            .append('\n');
      }
    }
    return sb.toString();
  }

  /** v0.0.6: ColorOS Athena fast-freeze status label for the report. */
  public static String athenaName(int status) {
    if (status == PhantomProcess.ATHENA_ENABLED) return "enabled";
    if (status == PhantomProcess.ATHENA_DISABLED) return "disabled";
    return "unknown";
  }

  /** v0.0.6: boot counter label; an unreadable counter is printed as unknown, never as 0. */
  public static String bootCountName(int bootCount) {
    return bootCount >= 0 ? String.valueOf(bootCount) : "unknown";
  }

  public static String stateName(int verdict) {
    if (verdict == PhantomProcess.VERDICT_LIFTED) return "LIFTED";
    if (verdict == PhantomProcess.VERDICT_RESTRICTED) return "RESTRICTED";
    return "UNKNOWN";
  }

  public static String sourceName(int source) {
    switch (source) {
      case PhantomProcess.SOURCE_SETTINGS:
        return "SETTINGS";
      case PhantomProcess.SOURCE_DEVICE_CONFIG:
        return "DEVICE_CONFIG";
      case PhantomProcess.SOURCE_BOTH:
        return "SETTINGS+DEVICE_CONFIG";
      default:
        return "NONE";
    }
  }

  public static String monitorName(int monitor) {
    if (monitor == 0) return "0 (off)";
    if (monitor == 1) return "1 (on)";
    return "unset/null";
  }

  public static String maxName(long max) {
    if (max < 0) return "unknown/unset";
    return String.valueOf(max);
  }

  public static String syncName(int sync) {
    switch (sync) {
      case PhantomProcess.SYNC_NONE:
        return "none";
      case PhantomProcess.SYNC_UNTIL_REBOOT:
        return "until_reboot";
      case PhantomProcess.SYNC_PERSISTENT:
        return "persistent";
      case PhantomProcess.SYNC_LEGACY_ON:
        return "disabled (Android 12 boolean, mode unknown)";
      default:
        return "unknown";
    }
  }

  /**
   * v0.1.2 audit: one report value stays on one line. Control characters (newline, carriage
   * return, tab, NUL …) become a single space and whitespace runs collapse, so a device model or
   * any other supplied value can never forge an extra "verdict:" / "source:" line in the shared
   * report; values longer than {@link #MAX_FIELD_CHARS} are cut with an ellipsis and blank values
   * still print as "unknown".
   *
   * <p>v0.1.4 audit: the Unicode line/paragraph separators U+2028 and U+2029 and the next-line
   * control U+0085 are folded like CR/LF too — some viewers and chat apps break a line on them,
   * so a device value containing them can no longer forge a report line either.
   */
  private static String text(String s) {
    return oneLine(s, MAX_FIELD_CHARS);
  }

  /**
   * v0.1.16: one report line of at most {@code maxChars} UTF-16 units, shared by the plain field
   * values ({@link #MAX_FIELD_CHARS}) and the Service Doctor lines ({@link #MAX_DOCTOR_LINE_CHARS}).
   * Control characters (newline, tab, NUL, U+2028 …) fold into a single space so a supplied value
   * can never forge an extra report line; secrets, tokens and user paths are masked first.
   *
   * <p>v0.1.17: package-private ({@link #oneLine}) so {@link ServiceDoctor#summaryReport(Inputs)}
   * folds its version and detail lines through the same sanitizer instead of appending raw text.
   */
  static String oneLine(String s, int maxChars) {
    // v0.2.5 audit: a non-positive budget means an empty line (same rule as PhantomProcess.oneLine
    // and PadCTS Diagnostics.clip/tail), never a 1-char guess produced by clamping max to 1.
    if (maxChars <= 0) return "";
    if (s == null) return "unknown";
    // v0.1.13: a lone surrogate (half an emoji) is dropped before folding so the cut can never
    // leave a broken character in the report.
    String clean = AppUpdater.stripLoneSurrogates(s);
    // v0.2.2 audit: fold FIRST, then mask. The old order ran redactSensitive on the raw value
    // before folding, so a line break or Unicode space between a secret key and its '='
    // ("token\n=abc", "token\u00A0=abc", "token\u3000=abc") dodged the mask and the folded
    // report then printed "token =abc" unmasked. After folding the value is one line, so no
    // pattern can cross a line and every horizontal blank is a plain space the masks know.
    StringBuilder sb = new StringBuilder(Math.min(clean.length(), 256));
    boolean pendingSpace = false;
    for (int i = 0; i < clean.length(); i++) {
      char c = clean.charAt(i);
      if (isBreakOrControl(c)) {
        if (sb.length() > 0) pendingSpace = true;
        continue;
      }
      if (pendingSpace) {
        sb.append(' ');
        pendingSpace = false;
      }
      sb.append(c);
    }
    String folded = sb.toString().trim();
    if (folded.isEmpty()) return "unknown";
    String masked = redactSensitive(folded);
    int max = maxChars;
    if (masked.length() <= max) return masked;
    // v0.1.13: the cut never splits a surrogate pair (an emoji at the boundary).
    return AppUpdater.cutWithEllipsis(masked, max);
  }

  // ---------------------------------------------------------------- v0.2.5 clean (release notes)

  /** True for characters that must never be shown from remote or device text. */
  public static boolean isUnsafe(char c) {
    if (c < 0x20 || c == 0x7f) return true; // C0 controls incl. ESC, \r, \n, \t, NUL
    if (c >= 0x80 && c <= 0x9f) return true; // C1 controls
    // Every Unicode FORMAT character (Cf): bidi overrides/isolates, zero-width space/joiners,
    // word joiner, soft hyphen, BOM, Mongolian vowel separator — one rule (Trojan Source style).
    return Character.getType(c) == Character.FORMAT;
  }

  /**
   * v0.2.5 audit (cross-patch with PadCTS v1.2.8): removes ANSI/VT escape sequences and unsafe
   * characters, maps tab/newline/CR/Unicode spaces and U+2028/U+2029 to a single space and
   * collapses whitespace runs. Reaches the update popup through {@code summarizeNotes} so remote
   * release notes can never reorder text with bidi controls, hide a line with an escape sequence
   * or draw invisible zero-width characters. Result has no leading/trailing space. Never null.
   */
  public static String clean(String raw) {
    if (raw == null) return "";
    String s = raw;
    // Fixed-point removal: a nested escape such as ESC ESC [ 3 1 m must not leave ESC [ 3 1 m.
    String prev;
    int guard = 0;
    do {
      prev = s;
      s = stripEscapes(s);
      if (++guard > 8) break;
    } while (!s.equals(prev));
    StringBuilder out = new StringBuilder(s.length());
    boolean pendingSpace = false;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '\n'
          || c == '\r'
          || c == '\t'
          || c == ' '
          || c == 0x00A0
          || c == 0x3000
          || c == 0x2028
          || c == 0x2029) {
        if (out.length() > 0) pendingSpace = true;
        continue;
      }
      if (isUnsafe(c)) continue;
      if (Character.isSurrogate(c)) {
        // Keep well-formed surrogate pairs, drop unpaired halves.
        if (Character.isHighSurrogate(c)
            && i + 1 < s.length()
            && Character.isLowSurrogate(s.charAt(i + 1))) {
          if (pendingSpace) {
            out.append(' ');
            pendingSpace = false;
          }
          out.append(c).append(s.charAt(++i));
        }
        continue;
      }
      if (pendingSpace) {
        out.append(' ');
        pendingSpace = false;
      }
      out.append(c);
    }
    return out.toString();
  }

  /** Removes ESC-introduced sequences (CSI, OSC, two-char escapes) in one pass. */
  private static String stripEscapes(String s) {
    int n = s.length();
    if (s.indexOf('\u001b') < 0) return s;
    StringBuilder b = new StringBuilder(n);
    for (int i = 0; i < n; i++) {
      char c = s.charAt(i);
      if (c != '\u001b') {
        b.append(c);
        continue;
      }
      if (i + 1 >= n) break;
      char next = s.charAt(i + 1);
      if (next == '[') {
        // CSI: parameters 0x30–0x3F, intermediates 0x20–0x2F, final 0x40–0x7E.
        int j = i + 2;
        while (j < n && s.charAt(j) >= 0x20 && s.charAt(j) <= 0x3F) j++;
        if (j < n && s.charAt(j) >= 0x40 && s.charAt(j) <= 0x7E) j++;
        i = j - 1;
      } else if (next == ']') {
        // OSC: terminated by BEL or ST (ESC \\); bounded to avoid swallowing the whole line.
        int j = i + 2;
        int limit = Math.min(n, i + 256);
        while (j < limit) {
          char cj = s.charAt(j);
          if (cj == '\u0007') {
            j++;
            break;
          }
          if (cj == '\u001b' && j + 1 < n && s.charAt(j + 1) == '\\') {
            j += 2;
            break;
          }
          j++;
        }
        i = j - 1;
      } else if (next == '\u001b') {
        // Nested ESC (ESC ESC [ 3 1 m): drop only this ESC and let the next pass handle the rest.
        continue;
      } else {
        i++; // two-character escape: drop ESC and the following char
      }
    }
    return b.toString();
  }

  /**
   * v0.1.4: C0/DEL controls, whitespace and the Unicode line breaks (U+0085, U+2028, U+2029).
   * v0.2.2 audit: every Unicode space character ({@link Character#isSpaceChar(char)} — NBSP,
   * figure space, narrow NBSP, en/em/thin spaces, ideographic space) and the invisible separators
   * U+FEFF / U+180E / U+200B fold into a single space too, so they can neither forge a visual gap
   * nor split a secret key away from its '='.
   */
  private static boolean isBreakOrControl(char c) {
    // v0.2.3 audit: the invisible format characters U+00AD (soft hyphen), U+200C (ZWNJ),
    // U+200D (ZWJ) and U+2060 (word joiner) were missing while AppUpdater.isBlankColumn already
    // knew them — "token\u200D=abc" or "Bearer\u200Dtoken" slipped through unmasked. They now
    // fold into a space in oneLine() and are accepted as blanks around a secret separator.
    return c < 0x20 || c == 0x7F || c == '\u0085' || c == '\u2028' || c == '\u2029'
        || c == '\uFEFF' || c == '\u180E' || c == '\u200B' || c == '\u00AD'
        || c == '\u200C' || c == '\u200D' || c == '\u2060'
        || Character.isWhitespace(c) || Character.isSpaceChar(c);
  }

  // ---------------------------------------------------------------- v0.1.11 sanitizer

  /**
   * v0.2.2 audit: the horizontal blanks a secret key and its separator may be joined by, and that
   * may follow "Bearer"/"Basic": ASCII space/tab plus Unicode spaces (NBSP U+00A0, ogham U+1680,
   * U+180E, en/em/thin spaces U+2000–U+200A, zero-width space U+200B, narrow NBSP U+202F, medium
   * mathematical space U+205F, ideographic space U+3000, BOM U+FEFF). Line breaks stay out on
   * purpose so a mask never crosses a line in multi-line text; {@link #oneLine} folds first and
   * then masks, so a folded single line still gets masked.
   */
  private static final String BLANKS =
      " \\t\\u00A0\\u00AD\\u1680\\u180E\\u2000-\\u200D\\u202F\\u205F\\u2060\\u3000\\uFEFF";

  private static final java.util.regex.Pattern URL_CREDS =
      java.util.regex.Pattern.compile("(?i)([a-z][a-z0-9+.-]*://)[^/\\s@]+@");
  /**
   * v0.1.19 audit: "Bearer"/"Basic" takes blanks or tabs only — the old \\s+ crossed a newline and
   * masked the first word of the next report line ("bearer\nnextline" swallowed "nextline").
   * v0.2.2 audit: Unicode blanks after Bearer/Basic are accepted too ("Bearer\u00A0token" used to slip
   * through unmasked).
   */
  private static final java.util.regex.Pattern AUTH_VALUE =
      java.util.regex.Pattern.compile(
          "(?i)\\b(bearer|basic)[" + BLANKS + "]+[A-Za-z0-9._~+/=-]{4,}");
  private static final java.util.regex.Pattern TOKEN_VALUE =
      java.util.regex.Pattern.compile(
          "\\b(?:gh[pousr]_[A-Za-z0-9]{8,}|github_pat_[A-Za-z0-9_]{10,}|sk-[A-Za-z0-9_-]{8,}"
              + "|AIza[0-9A-Za-z_\\-]{10,}|AKIA[0-9A-Z]{12,}|ASIA[0-9A-Z]{12,}"
              + "|xox[abprs]-[A-Za-z0-9-]{8,}|eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}"
              + "(?:\\.[A-Za-z0-9_-]+)?)");
  /**
   * v0.2.2 audit: the key regex now also accepts
   *
   * <ul>
   *   <li>a compound key written without a separator when its prefix is an auth word
   *       ({@code accesstoken}, {@code authtoken}, {@code refreshtoken}, {@code clientsecret},
   *       {@code userpassword}, {@code sessiontoken} — the lower-case and ALL-CAPS spellings of
   *       the camelCase keys v0.2.0 covered, which all bypassed the mask);
   *   <li>digits attached directly after the secret word ({@code token2}, {@code password1},
   *       {@code access_token2}, {@code apiKey2});
   *   <li>Unicode blanks around the separator ({@code token\u00A0=}, {@code token\u3000=}).
   * </ul>
   *
   * Ordinary words still stay untouched: {@code mytoken=5}, {@code tokenize}, {@code Secretary},
   * {@code PasswordManager}, {@code SessionIdle}.
   */
  private static final java.util.regex.Pattern SECRET_PAIR =
      java.util.regex.Pattern.compile(
          // v0.1.15 audit: the old pattern started with \b(token|secret|…), so a prefixed key
          // such as access_token, refresh_token, id_token, client_secret or my_password (the
          // underscore is a word character, so there is no \b before "token") slipped through
          // unmasked — including in URL queries like ?access_token=abc. The key may now carry
          // identifier prefixes joined by '_' or '-' (access_token, x-api-key …); the whole key
          // is captured as group 1 so the mask keeps it ("access_token=[redacted]").
          //
          // v0.1.19 audit: the trailing \b treated '_' and '-' as word characters, so a key with
          // an extra underscore/hyphen segment after the secret word (access_token_v2,
          // client_secret_key, my_password_2, x-api-key-v2) had no boundary and slipped through.
          // Extra joined segments are consumed now; a bracketed array key (token[]=) is accepted
          // after the boundary too. The separator blanks never cross a line break (v0.1.19) and
          // accept Unicode spaces too (v0.2.2).
          "(?i)(?<![A-Za-z0-9])((?:[a-z0-9]+[_-])*"
              + "(?:access|refresh|auth|oauth|id|api|session|client|user|login|account|service|app"
              + "|device|push|fcm|csrf|xsrf|jwt|sso|bearer|sign|signing|root|admin|db|database"
              + "|master|private|public|shared|security|personal|pass|backup|recovery|sync|local"
              + "|remote|webhook|bot|server|token|password|secret|credential)?"
              + "(?:token|password|passwd|pwd|secret|api[_-]?key|apikey"
              + "|auth(?:orization)?|cookie|session(?:[_-]?id)?|credential|private[_-]?key"
              + "|su[_-]?pass(?:word)?)(?:[_-][a-z0-9]+|[0-9]+)*)"
              + "\\b(?:\\[[0-9a-z_\\-]*\\])?[\"']?[" + BLANKS + "]*[:=][" + BLANKS + "]*"
              + "(\"[^\"]*\"|'[^']*'|[^\\s,;]+)");
  /**
   * v0.1.19 audit (cross-app fix): lowerCamelCase secret keys — accessToken=, refreshToken=,
   * clientSecret=, idToken=, myPassword=, sessionId=, xApiKey=, privateKey=. The case-insensitive
   * {@link #SECRET_PAIR} cannot tell them apart from ordinary lowercase words ("mytoken=5" must
   * stay untouched), so this case-sensitive rule only masks a camel-case secret word inside a
   * name and keeps the key name itself.
   *
   * <p>v0.2.0 audit: the prefix had to start with a lowercase letter, so PascalCase-prefixed keys
   * ({@code AccessToken}, {@code RefreshToken}, {@code ClientSecret}, {@code NewPassword},
   * {@code MySessionId}, {@code XApiKey}, {@code IdToken}, {@code AuthToken}) slipped through
   * unmasked — Android/Java-style field names are commonly capitalized. The prefix may now start
   * with any letter, and {@code SessionID}/{@code apiKey} are accepted inside the prefixed group
   * too ({@code mySessionID}, {@code MyapiKey}). Ordinary words such as {@code Secretary} /
   * {@code PasswordManager} / {@code tokenize} still have no boundary after the secret word and
   * stay untouched; lowercase {@code mytoken=5} still does not match.
   *
   * <p>v0.2.2 audit: trailing digits ({@code myAccessToken2}) and Unicode blanks around the
   * separator ({@code clientSecret\u00A0=}) are accepted too.
   */
  private static final java.util.regex.Pattern CAMEL_SECRET_PAIR =
      java.util.regex.Pattern.compile(
          "(?<![A-Za-z0-9])((?:(?:[A-Za-z][a-zA-Z0-9]*)?(?:Token|Secret|Password|Passwd|ApiKey|apiKey"
              + "|PrivateKey|Credential|Signature|SessionId|SessionID)|sessionId|sessionID|SessionId"
              + "|apiKey)(?:[0-9]+)?)"
              + "\\b[\"']?[" + BLANKS + "]*[:=][" + BLANKS + "]*"
              + "(\"[^\"]*\"|'[^']*'|[^\\s,;]+)");
  private static final java.util.regex.Pattern PIPE_SU =
      java.util.regex.Pattern.compile(
          "(?i)[^\\n]*\\|[" + BLANKS + "]*(?:su|sudo)\\b[^\\n]*");
  /** v0.1.19 audit: the shell arguments take blanks/tabs only (\\s+ crossed a newline). */
  private static final java.util.regex.Pattern SHELL_CMD =
      java.util.regex.Pattern.compile(
          "(?i)\\b(adb[" + BLANKS + "]+shell|su[" + BLANKS + "]+-c|sh[" + BLANKS + "]+-c"
              + "|sudo[" + BLANKS + "]+-S)\\b[^\\n]*");
  /**
   * v0.1.12: a PEM private-key block (any key type) is masked as one [redacted] token before the
   * line-based patterns run — a copied key header is not a "token=value" pair and used to survive
   * the sanitizer verbatim. v0.1.14: the OpenPGP armor form
   * ({@code -----BEGIN PGP PRIVATE KEY BLOCK----- … -----END PGP PRIVATE KEY BLOCK-----}) is
   * matched too; the old pattern only allowed a header ending with the PRIVATE KEY dashes, so
   * an armored OpenPGP private key went out in a shared report unredacted.
   */
  private static final java.util.regex.Pattern PRIVATE_KEY_BLOCK =
      java.util.regex.Pattern.compile(
          "(?i)-----BEGIN [A-Z0-9 ]*PRIVATE KEY(?: BLOCK)?-----[\\s\\S]*?"
              + "(?:-----END [A-Z0-9 ]*PRIVATE KEY(?: BLOCK)?-----|$)");
  private static final java.util.regex.Pattern USER_PATH =
      java.util.regex.Pattern.compile(
          "(?i)(?:/(?:data|storage|sdcard|home|Users|mnt|media|var|system|proc|run/user|tmp|root)/"
              + "[^\\s,;\"']+|[A-Za-z]:\\\\Users\\\\[^\\s,;\"']+"
              + "|[A-Za-z]:/Users/[^\\s,;\"']+|~/[^\\s,;\"']+|%USERPROFILE%[^\\s,;\"']*)");

  /**
   * v0.1.11: masks accidental credentials before a value enters the shared support report:
   * URL user-info, Authorization Bearer/Basic values, common API token prefixes, secret
   * key=value/key:value pairs, raw shell commands/credentials ({@code adb shell}, {@code su -c},
   * {@code | su}) and absolute file paths that carry a user identifier. Ordinary words such as a
   * device model or the report's own {@code verdict:} lines are left untouched.
   */
  public static String redactSensitive(String value) {
    if (value == null || value.isEmpty()) return value;
    String out = PRIVATE_KEY_BLOCK.matcher(value).replaceAll("[redacted]");
    out = URL_CREDS.matcher(out).replaceAll("$1[redacted]@");
    out = AUTH_VALUE.matcher(out).replaceAll("$1 [redacted]");
    out = TOKEN_VALUE.matcher(out).replaceAll("[redacted]");
    // v0.1.19: camelCase secret keys first (case-sensitive), then the general key=value rule.
    out = CAMEL_SECRET_PAIR.matcher(out).replaceAll("$1=[redacted]");
    out = SECRET_PAIR.matcher(out).replaceAll("$1=[redacted]");
    out = PIPE_SU.matcher(out).replaceAll("[shell command]");
    out = SHELL_CMD.matcher(out).replaceAll("[shell command]");
    out = USER_PATH.matcher(out).replaceAll("[path]");
    return out;
  }
}
