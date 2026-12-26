# PadGuard 변경 이력 (CHANGELOG)

PadGuard의 버전별 전체 변경점입니다. 최신 릴리스 요약과 다운로드는 [README.md](README.md) · [GitHub Releases](https://github.com/WaraGe/PadGuard/releases)를 참고하세요.

## v0.1.3 (2026-12-26) — ADB 복사 피드백 · SafePrefs 전수 정리 · 링크된 updates 디렉터리/고아 .part · HTML 경계 재검증 (정식)

- **① ADB 명령 복사 성공 안내 개선 (`copyText`, `copyFromButton`, `copyButton`, `copy_done_label`, `copy_failed_toast`)**: `copyText`가 클립보드 쓰기 성공 여부를 `boolean`으로 돌려주어, 실제로 복사된 경우에만 성공 토스트를 보여 줍니다. 실패하면 `copy_failed_toast`("클립보드에 복사하지 못했어요. 상자를 길게 눌러 직접 복사해요.")로 안내합니다. `copyFromButton`은 성공 시 버튼 글자를 **`✓ 복사됨`**(`copy_done_label`)으로 바꾸고 1800 ms(`COPY_FEEDBACK_MS`) 동안 비활성화했다가 원래 라벨로 되돌립니다(실패하면 버튼은 그대로). 공용 `copyButton` 헬퍼를 [보호 · 타일] `ADB / ROOT` 카드의 복사 버튼 6개(권한 부여·해제·제한·동기화 막기·동기화 되돌리기·확인 명령), 권한 안내 다이얼로그의 권한 명령 복사, `COLOROS TIPS` 빠른 동결 복사, [알림 점검] 배터리 최적화 제외/되돌리기 명령 복사에 적용했습니다. 새 문자열 2개 × 6개 언어, 키 392 → **394**.
- **`SafePrefs` 전수 점검 — 모든 타입 읽기를 한 곳으로**: 새 `SafePrefs`(`bool`, `integer`, `number`, `text`)가 null 안전 + `RuntimeException`(타입 불일치 `ClassCastException`) 방어로 기본값을 돌려줍니다. `MainActivity`(업데이트 설정 9개·아이콘 ID·`langStore`), `PhantomGuard`(루트·DeviceConfig·Athena 캐시·동기화 플래그 7개 읽기 경로), `TrackingStore`, `ThemePreference`, `GlassDock`, `LiquidGlassDrawable`, `Views.disclosure`의 직접 호출을 모두 `SafePrefs`로 옮겼습니다. `SafePrefs.java` 밖에서 `SharedPreferences.getString/getInt/getLong/getBoolean`을 직접 부르는 곳은 **0건**이며 `TrackerTest.v013Audit`이 소스 전수 스캔으로 고정합니다.
- **`AppUpdater` — HTML5 경계 재검증 · 멈춘 스트림 · 링크된 `updates` 디렉터리 · 고아 `.part` 6시간 경계**:
  - `--!>`·빈 주석(`<!-->`·`<!--->`)·CDATA(`]]]>`)·DOCTYPE 내부 서브셋(대소문자·따옴표 안의 `]`/`>`)·HTML5 중첩 주석 오류 경로(`<!-- <!--> -->`)를 섞은 페이지를 **모든 청크 경계**에서 재검증했고, 닫히지 않은 `<!--!>`·`--!->`·CDATA·DOCTYPE은 모든 경계에서 링크를 삼킨 채 남습니다.
  - **`MAX_ZERO_READS = 64`**: `readHtmlTag`·`readUtf8`(`response stalled`)·`downloadToFile`(`download stalled`)이 0바이트를 연속 64회 넘게 돌려주는 스트림을 `IOException`으로 거부합니다(간간이 0을 돌려주는 정상 스트림은 통과, 실패한 다운로드는 `.part`도 남기지 않음).
  - **`updatesDirSafe(File)`**: `downloadToFile`은 부모 `cache/updates`가 심볼릭 링크면 `unsafe updates dir`로 거부(`mkdirs` 전후), `pruneUpdateDownloads`·`pruneOrphanParts`는 `dir` 자체가 링크면 0을 돌려주고 아무것도 나열·삭제하지 않으며, `UpdateFileProvider.resolveApk`는 canonical 검사 전에 링크 디렉터리를 거부합니다. `MainActivity.loadUpdateState`는 링크 디렉터리의 대기 파일을 읽거나 지우지 않고 슬롯만 비우고, `startUpdate` 작업자는 다운로드 전후 링크를 거부하며, `beginInstall`은 부모가 링크인 APK를 링크를 따라 삭제하지 않고 `InstallCheck.CORRUPT`(차단 다이얼로그)로 처리합니다.
  - **`ORPHAN_PART_MAX_AGE_MS = 6시간` · `isOrphanPartStale` · `pruneOrphanParts`**: `PadGuard-*.apk.part` 중 마지막 수정 시각이 **정확히 6시간을 초과**한 것만 정리하고(정확히 6시간·방금 쓴 파일·미래 mtime·mtime 미상은 보존), 같은 이름의 링크는 링크만 해제하며, 무관한 `*.part`·완성된 `.apk`·실제 하위 디렉터리는 건드리지 않습니다. `loadUpdateState`(앱 시작)와 `startUpdate`(다운로드 직전)에서 호출합니다.
- **`RootRunner` · `PhantomProcess` · `PhantomGuard` · 타일 · 패키지명**: `RootRunner.exec`이 `ProcessBuilder.start()`(`SecurityException` 등)·stdin·드레인 시작·`waitFor`·`exitValue`·`killHard`의 `RuntimeException`을 모두 `Result`로 보고합니다(`launchFailed`, `detailOf`). `PhantomProcess.oneLine(raw, MAX_DETAIL_CHARS=240)`이 제어문자·공백 연속을 공백 하나로 접고 240자 초과 시 뒤쪽 239자를 `…`와 함께 남기며, `RootRunner.Result.failureDetail`(stderr/stdout/실행 오류)과 `PhantomProcess.brief`(`classify` 거부 사유)가 이를 써서 `PhantomGuard.describe`→상태 카드 문제 안내가 한 줄·240자 안으로 정리됩니다. `TrackerApps.MAX_PACKAGE_CHARS = 255`(255자 허용·256자 거부·제어문자 거부), `SettingsJumps.MAX_COMPONENT_CHARS = 255`와 `validComponent` 제어문자 거부를 추가했습니다. 빠른 설정 타일은 3판정×2권한의 6조합 부제 키·상태 매핑, `updateTile`의 `readQuickState`+`capable`→라벨→부제→상태→`updateTile()` 순서, `onClick`의 방향→ADB 직접→su→실패 안내 순서, `redrawAfterChange` 분기를 `v013Audit`으로 재고정했습니다(코드 변경 없이 계약 재확인).
- **심층 감사 재확인**: `Diagnostic` 한 줄 안전화(v0.1.2), `TrackerBackup`·`BackupFile`, `AppUpdater` HTML 생성 스킵·`pendingState`/`verifySha256`/`apkFileIntact`, 기존 단색 배경·불투명 다이얼로그·5종 아이콘·Athena 읽기 전용·권한 3개 규칙을 기존 테스트 그대로 통과시켰습니다.
- **테스트**: `sh tests/run-tests.sh` ALL TESTS PASSED — `PhantomProcessTest` 1,273 · `TrackerTest` 1,321 · `LangTest` 12,615 · `UiModelTest` (2,012) · `AppUpdaterTest` 596 · `SliderTouchTest` 56 · `RootRunnerTest` 68 — 합계 **17,941체크**.
- 버전: `v0.1.3` (`versionName="0.1.3"`, `versionCode="13"`) · UA `PadGuard/0.1.3` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.1.3.apk` 446,363 bytes · SHA-256 `fcfaccd3eda5dc4b5b57d0076a8f1cac9c678735c013aff62c34499c5326ce3e`.
- 릴리스 노트: [docs/releases/v0.1.3.md](docs/releases/v0.1.3.md)

## v0.1.2 (2026-12-26) — 주석 `--!>` 종료 · 심링크/접두 보호 · 최근 점검 캡션 (정식)

- **① Guard 최근 점검 캡션 (`guard_checked_at`, `lastGuardCheckMs`)**: [보호 · 타일] 탭 상태 카드의 상태 pill과 설명 바로 아래(빠른 점검 배지·구분선 위)에 **`최근 점검 · 12:34`** 캡션을 표시합니다. 시각은 상태 읽기가 실제로 판정을 돌려준 때(첫 읽기·다시 확인·조용한 재확인·토글/동기화 완료 후 재읽기)에만 기록하고, 실패한 읽기(`guardError`)에서는 이전 성공 시각을 유지합니다. 화면 회전에서는 `guardCheckMs`로 저장·복원되고, 첫 성공 읽기 전에는 보이지 않습니다. 새 문자열 1개 × 6개 언어(`최근 점검 · %1$s` 등), 순수 Java `CheckStamp.clock` 재사용. 키 391 → **392**.
- **버그 수정 — `AppUpdater.readHtmlTag` HTML5 `--!>` 주석 종료 (`COMMENT_END_BANG`)**: HTML5 토크나이저의 comment end bang 상태를 `skipComment`에 추가했습니다. `<!-- a --!><link rel="canonical" …>`·`<!-- a --!><a href="/releases/tag/…">`가 이제 `-->`처럼 주석을 닫아 뒤의 링크를 읽습니다. `--!` 뒤 `-`는 한 대시 상태로, 다른 문자는 본문으로 돌아가며 `<!--!>`·`--!->`는 HTML5처럼 닫히지 않습니다. 모든 청크 경계와 20만 개 `--!>` 주석(1.8 MB, 선형 시간)을 회귀 테스트로 고정했습니다.
- **버그 수정 — 캐시 정리 `.part`/`.idsig`의 `PadGuard-` 접두 보호 (`pruneUpdateDownloads`)**: 예전에는 디렉터리의 모든 `*.part`를 지워 `notes.part`·`Other.apk.part`까지 지웠습니다. 이제 `PadGuard-` 접두의 `.apk` · `.apk.part` · `.apk.idsig`만 지우고 무관한 파일과 실제 하위 디렉터리는 보존합니다.
- **버그 수정 — 심볼릭 링크 방어 (`isSymlink`, `apkFileIntact`, `verifySha256`, `downloadToFile`, `UpdateFileProvider`)**: `apkFileIntact(File)`이 링크·ZIP 헤더·EOCD 레코드로 캐시 APK 구조를 검사하고, `pendingState(…, fileIntact, …)`·`MainActivity.loadUpdateState`가 링크·손상된 대기 APK를 지웁니다. `verifySha256`는 링크를 거부하고, `downloadToFile`은 `.part`·대상 자리의 링크를 쓰기 전에 링크만 제거하며(링크 대상 파일 불변), `pruneUpdateDownloads`는 `PadGuard-` 이름의 링크(끊긴 링크 포함)를 링크 자체만 해제하고, `UpdateFileProvider.resolveApk`는 `cache/updates` 안의 링크를 설치자에게 넘기지 않습니다. `MainActivity.beginInstall`은 링크·손상 APK를 `InstallCheck.CORRUPT`(삭제 + 차단 다이얼로그)로 처리하고, `startUpdate`는 릴리스 에셋 이름을 `UpdateFileProvider.safeApkName`으로 검증합니다.
- **버그 수정 — 백업 파일 멈춘 스트림 무한 루프 (`BackupFile.readBounded`, `STALLED`, `MAX_ZERO_READS=64`)**: `read(byte[])`가 계속 0을 돌려주는 DocumentsProvider 스트림에서 가져오기 작업자가 영원히 돌던 문제를 막았습니다. 연속 64회 빈 읽기면 `IOException("backup stream stalled")`로 거부하고, 0을 한두 번 돌려준 정상 스트림과 4 MB 초과 거부(`TOO_LARGE`)는 그대로입니다.
- **버그 수정 — 손상 JSON 내부 BOM 복구 (`TrackerBackup`, `isJsonWs`, `trimEntry`)**: 문서 중간(`{"\uFEFF"packages":…}`, 쉼표 뒤, 배열 요소 앞)에 끼어든 U+FEFF를 JSON 공백으로 취급해 `bad_json`·항목 무효가 되지 않게 했습니다. 엔트리 가장자리의 BOM은 잘라내고 패키지 이름 안의 BOM은 계속 거부하며, 잘린 문서는 여전히 `bad_json`입니다.
- **버그 수정 — 안전한 진단 요약 (`Diagnostic.text`, `MAX_FIELD_CHARS=80`)**: 값 안의 개행·CR·탭·NUL 등 제어문자를 공백 하나로 접어 `device:` 값으로 `verdict:`/`source:` 줄을 위조할 수 없게 했고, 공백 연속은 하나로 합치며, 80자 넘는 값은 말줄임표로 자릅니다. 빈 값·제어문자만 있는 값은 `unknown`입니다.
- **버그 수정 — 타일 전환 후 라벨/부제 최신화 (`PhantomTileService.redrawAfterChange`)**: su 토글이 느려 패널을 닫았다 다시 열면 새 인스턴스가 listening이 되어, 끝난 뒤 이전 인스턴스의 `updateTile()`이 null 타일로 조용히 끝나 방금 연 패널이 옛 라벨/부제를 붙잡던 문제를 고쳤습니다. `listening`이면 제자리에서 `updateTile()`, 아니면 `PhantomGuard.refreshTile(app)`으로 현재 인스턴스에 다시 그리기를 요청합니다(성공·예외 두 경로, ADB 직접 전환의 비-listening 경로 포함). `tileState`/`tileSubtitleKey` 3×2 조합 일치, `updateTile`의 라벨 → 부제 → 상태 순서, `listening` volatile을 `PhantomProcessTest.v012Audit`로 재고정했습니다.
- **심층 감사 재확인**: `RootRunner`(stdin 닫힘 → 타임아웃 → `destroyForcibly()` → reap → 300 ms 드레인 조인, 인터럽트도 `timedOut`, 16 MB 캡처 상한 후에도 읽어 파이프 막힘 방지, 데몬 드레인), `PhantomGuard` 캐시 `boot_count`·`CACHE_LOCK`/epoch, `TrackerBackup` JSON 경계(4 MB·깊이 64·BOM·lone surrogate), `AppUpdater.readHtmlTag` 기존 규칙(빈 주석·CDATA·DOCTYPE 서브셋·예산 컷·엄격 sha256sum)을 소스 계약과 회귀 테스트로 다시 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` ALL TESTS PASSED — `PhantomProcessTest` 1,209 · `TrackerTest` 1,272 · `LangTest` 12,551 · `UiModelTest` 1,937 · `AppUpdaterTest` 527 · `SliderTouchTest` 56 · `RootRunnerTest` 68 — 합계 **17,620체크**.
- 버전: `v0.1.2` (`versionName="0.1.2"`, `versionCode="12"`) · UA `PadGuard/0.1.2` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.1.2.apk` 442,267 bytes · SHA-256 `847cdebe6525b6478e1d29696e114f1acca7af2ff5ed55910c525ede50413c68`.
- 릴리스 노트: [docs/releases/v0.1.2.md](docs/releases/v0.1.2.md)

## v0.1.1 (2026-12-26) — Guard 빠른 점검 배지 · HTML 빈 주석/CDATA · 타입 안전 환경설정 (정식)

- **① Guard 한 줄 빠른 점검 배지 (`QuickAction`, `quickActionRow`)**: [보호 · 타일] 탭 상태 카드의 상태 pill과 설명 바로 아래에 **한 줄 배지**를 추가했습니다. `QuickAction.state` 가 (`WRITE_SECURE_SETTINGS` 허용, 캐시된 `su`, 판정) 조합으로 상태를 고르고, 배지 문구는 `바로 조치 가능 · ADB + su` / `ADB 권한` / `su 사용 가능`, 권한이 없으면 경고 `ADB 권한 필요 · 한 번 허용하면 조치` + **[권한 안내 보기]** 버튼(ADB 부여 명령 복사 다이얼로그), 조치할 수 있지만 상태를 못 읽으면 경고 `상태 미확인 · 다시 점검 필요` + **[다시 확인]** 버튼(작업 중이면 비활성)입니다. 준비된 상태에는 버튼을 늘리지 않습니다(아래 전환 카드가 다음 동작). `Views.levelPill` · `Views.tonalTextButton` 만 쓰고 이 줄에는 셸·`su` 실행이 없습니다. 새 문자열 6개 × 6개 언어, 360dp 한 줄 예산(배지 ≤ 40자·버튼 ≤ 20자) 테스트.
- **버그 수정 — `AppUpdater.readHtmlTag` HTML5 빈 주석 · CDATA · DOCTYPE 서브셋**:
  - **HTML5 빈 주석 `<!-->` · `<!--->`**: 둘이 닫히지 않아 문서 끝까지 주석으로 삼켜져 뒤의 canonical 링크를 놓치던 재현(`<!--><link rel="canonical" …>` → `null`)을 `skipComment` 로 고쳤습니다. HTML5 토크나이저처럼 여는 즉시 닫히고(`COMMENT_START`/`COMMENT_START_DASH`), `<!-- >` 처럼 해당하지 않는 주석은 그대로 열린 채 남습니다.
  - **CDATA는 `]]>` 에서만 종료 (`CDATA_OPEN`, `DECL_CDATA*`)**: `<![CDATA[ a > b <link rel="canonical" …v9.9.9> ]]>` 안의 `>` 가 섹션을 조기 종료해 `v9.9.9` 가 이기던 재현을 고쳤습니다.
  - **DOCTYPE 내부 서브셋 `[ … ]` (`DOCTYPE_OPEN`, `DECL_SUBSET*`)**: 서브셋 안의 링크·인용부호 `>` 가 선언을 끝내던 재현을 고쳤습니다. 처리 명령어(`<?…?>`)와 기타 `<!…>` 도 한 선언으로 건너뜁니다.
  - **첫 링크 폴백도 선언·PI·CDATA 스킵 (`classifyConstruct`)**: `scanHtmlTagBytes` 가 주석만 건너뛰어 `<!DOCTYPE SYSTEM "/releases/tag/v9.9.9">` · `<?php /releases/tag/v9.9.9 ?>` · `<![CDATA[ /releases/tag/v9.9.9 ]]>` 안의 링크를 반환하던 재현을 고쳤습니다. 두 스캐너가 `skipComment` · `skipDeclaration` · `classifyConstruct` 를 공유하고 상태를 `int[4]` 로 청크 경계 너머로 유지합니다.
  - **선형 시간·청크 경계**: 400k 빈 주석(1.6 MB) · 1.5 MB CDATA · 130k 마커 페이지가 각각 2초 미만(선형), 모든 새 규칙을 모든 청크 경계(1..len-1)에서 고정. `MAX_TAG_BYTES` 256 · 예산 중단 조각 거부(`response too large`) · 인용부호 `>` 처리는 유지.
- **버그 수정 — `SharedPreferences` 타입 불일치 (`ClassCastException`)**: 저장된 값의 타입이 다르면 `getBoolean`/`getLong`/`getString` 이 `ClassCastException` 을 던져, `onCreate` → `loadUpdateState()`·`enabledIconFromPackage()` 가 첫 프레임 전에 앱을 죽이던 경로를 막았습니다. `MainActivity.prefBool` · `prefLong` · `prefStr` 로 모든 업데이트 설정 9개와 아이콘 ID를 읽고, `Views.disclosure` 의 열림 상태도 try/catch로 감쌉니다. `PhantomGuard` 캐시 읽기/쓰기는 원래부터 `RuntimeException` 을 잡고 있었고 소스 계약으로 재고정했습니다.
- **심층 감사 재확인 (`PhantomProcessTest.v011Audit`)**: `PhantomTileService` 단일 비행 게이트·더블탭 무시·메인스레드 su 금지·`listening` volatile·`getQsTile()` 가드·패널 재열림 `refreshTile(app)`, `PhantomGuard` 모든 캐시 쓰기의 `boot_count` 스탬프와 `sameBoot`/`cacheFresh` 재부팅 만료·`CACHE_LOCK`/epoch, `RootRunner` 타임아웃 SIGKILL·손자 파이프·stdin 닫힘·16 MB 상한, `TrackerBackup` JSON 경계(4 MB·깊이 64·BOM) 를 다시 고정했습니다.
- **문서·문자열**: 새 문자열 6개(`quick_badge_need_perm`, `quick_badge_ready_adb`, `quick_badge_ready_root`, `quick_badge_ready_both`, `quick_badge_unknown`, `quick_badge_perm_btn`) × 6개 언어 = 36개 번역, 키 385 → **391**. 7개 README(한국어 원본 + 6개 언어)를 v0.1.1 사실로 갱신하고 `UiModelTest.readmeLinks` 로 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` ALL TESTS PASSED — `PhantomProcessTest` 1,137 · `TrackerTest` 1,237 · `LangTest` 12,519 · `UiModelTest` 1,896 · `AppUpdaterTest` 466 · `SliderTouchTest` 56 · `RootRunnerTest` 68 — 합계 **17,398체크**.
- 버전: `v0.1.1` (`versionName="0.1.1"`, `versionCode="11"`) · UA `PadGuard/0.1.1` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.1.1.apk` 442,267 bytes · SHA-256 `81cb6a27f6b0da224d103af8914b8635fb842914e94e29698ac744d92f820116`.
- 릴리스 노트: [docs/releases/v0.1.1.md](docs/releases/v0.1.1.md)

## v0.1.0 (2026-12-26) — PadGuard 정보 카드 · 최종 감사 (정식)

- **① PadGuard 정보 카드 — 버전 · 권한(3개) · Athena 읽기 전용 요약 (`AppFacts`, `buildAppInfoCard`)**: 설정 탭의 UPDATE·GUIDE 카드 사이에 **PadGuard 정보** 카드(`app_overline`·`app_info_title`·`app_info_summary`)를 추가했습니다. 버전 pill(`AppFacts.versionLabel`), **권한 (3개)** pill + 선언된 세 권한 칩(`AppFacts.PERMISSIONS` = `INTERNET` · `REQUEST_INSTALL_PACKAGES` · `WRITE_SECURE_SETTINGS`, `Views.chipFlow` 로 360dp에서 줄바꿈), ADB 권한 상태 pill(`app_info_perm_granted`/`app_info_perm_not_granted`), **Athena 빠른 동결**의 **읽기 전용 · 활성/비활성화됨/미확인** pill(`app_info_athena_pill`, `app_info_athena_caption`)을 한곳에 정리했습니다. 설정 탭을 열면 `refreshAthena(false)` 로 캐시된 상태를 다시 읽고, 이 카드는 표시만 합니다(끄기·되돌리기 명령은 복사 전용 상수 2개뿐 — `com.oplus.athena` 읽기 전용 원칙 유지). `AppFacts` 는 순수 Java이며 매니페스트 권한 목록·순서와 테스트로 대조합니다.
- **② 백업 파일 내보내기 결과에 추적 앱 수 표시 (`TrackerBackup.exportedCount`, `backup_file_exported_count`)**: SAF 내보내기가 끝나면 **"백업 파일 저장됨 · 추적 앱 N개"** 스낵을 띄우고 같은 문구를 파일 버튼 아래 캡션(`backupExportNotice`)으로 남깁니다. N은 `exportJson` 이 실제로 쓴 유효·중복 제거 패키지 수이고, 캡션은 화면 재생성에도 보존되며 복원 적용 시 지워집니다.
- **③ 야간/주간 전환 시 열린 다이얼로그 팔레트 즉시 재적용 (`dialogPaletteHooks`, `restyleActiveDialog`, `Views.applyButtonPalette`)**: 다섯 커스텀 다이얼로그를 `dialogBox()`·`dialogText()`·`dialogOutput()`·`dialogButton()` 으로 만들고 팔레트 hook을 기록해, 제자리 render 뒤에도 열린 다이얼로그의 불투명 배경(`DIALOG_PERCENT=0`)·텍스트·출력 상자·버튼 색을 즉시 다시 칠합니다. 닫힘/교체/`onDestroy` 에서 hook을 비웁니다.
- **버그 수정 — 최종 감사**:
  - **`AppUpdater.readHtmlTag` 주석·선언·처리 명령어 오인**: `<!-- <link rel="canonical" …v9.9.9> -->` 뒤의 진짜 canonical(`v0.1.0`)을 `v9.9.9` 가 이기던 문제를 `scanCanonicalTagBytes`/`scanHtmlTagBytes`·`indexOfCommentStart` 로 고쳤습니다(canonical·첫 링크 폴백 모두 주석·`<!DOCTYPE>`·`<?…?>` 건너뜀, 청크 경계 안전).
  - **`readHtmlTag` 인용 속성의 `>`**: `<link rel="canonical" title="a>b" href="…">` 가 `a>` 에서 끊겨 옛 링크로 폴백하던 문제를 따옴표 바깥에서만 `>` 를 찾도록 고쳤습니다.
  - **`readHtmlTag` 비선형 스캔**: 1.5 MB 태그 실행은 청크마다 재스캔(O(n²)), 마커 13만 개 페이지는 주석 탐색 반복(~400 ms)을 `MAX_TAG_BYTES = 256` 건너뛰기와 버퍼당 1회 주석 탐색으로 고쳐 선형(수~수십 ms)으로 만들었습니다.
  - **예산 중단 조각 태그 방어 재확인**: 예산이 태그 중간에서 끝나면 조각을 반환하지 않고 `response too large` 로 거부함을 모든 컷·청크 경계 회귀 테스트로 고정했습니다(canonical 컷·2 MB `MAX_HTML_BYTES` 컷 포함).
- **종합 회귀 감사**: `AppUpdaterTest` v010Audit(예산 컷 전수·청크 누수 0, 주석/DOCTYPE/PI/따옴표 `>` 모든 청크 경계, `MAX_TAG_BYTES` 256 경계, 선형 시간, 엄격 `parseSha256File`, `parseLatestRelease` 깊이 63/64(`MAX_JSON_DEPTH`, `StackOverflowError` 없는 `nesting too deep`), `pendingState`/`pruneUpdateDownloads`), `TrackerTest` v010Audit(`exportedCount`, `BackupFile` 4 MB 경계·조기 중단·BOM·lone surrogate·CESU-8→U+FFFD, `suggestedName` 연도/분/서머타임, SAF 취소·`RejectedExecutionException`·회전(`configChanges`)·`backupExportNotice` 저장/복원, `AppFacts`, info 카드·새 13키×6언어), `PhantomProcessTest` v010Audit(Athena 쓰기 금지, `CACHE_LOCK` 4헬퍼·epoch 캡처 순서, SDK 28–37 명령, `BatteryWhitelist` 메타문자 차단, 타일 단일 비행·읽기 전용 프로브·API 34 PendingIntent, 다이얼로그 팔레트 hook·`onDestroy` 정리), `UiModelTest` v010Features(info 카드·360dp 길이 예산·대비·키 385·14 카드 빌더·README v0.1.0 고정).
- **문서·문자열**: 새 문자열 13개 × 6개 언어 = 78개 번역, 키 372 → **385**. 7개 README(한국어 원본 + 6개 언어)를 v0.1.0 사실로 갱신하고 `UiModelTest.readmeLinks` 로 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` ALL TESTS PASSED — `PhantomProcessTest` 1,077 · `TrackerTest` 1,237 · `LangTest` 12,333 · `UiModelTest` 1,727 · `AppUpdaterTest` 423 · `SliderTouchTest` 56 · `RootRunnerTest` 68 — 합계 **16,921체크**.
- 버전: `v0.1.0` (`versionName="0.1.0"`, `versionCode="10"`) · UA `PadGuard/0.1.0` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.1.0.apk` 438,171 bytes · SHA-256 `4c17a146829b874e9f034e980807da8dd7d1bc0932f3f0166d7946ec47d0131d`.
- 릴리스 노트: [docs/releases/v0.1.0.md](docs/releases/v0.1.0.md)

## v0.0.9 (2026-12-26) — SAF 백업 파일 · 마감 감사 (정식)

- **① 백업 JSON 파일 내보내기 / 불러오기 (`BackupFile`, `MainActivity`)**: NOTIFICATION GUARD 카드의 백업 · 복원 블록 아래에 **[파일로 내보내기] / [파일에서 불러오기]**(`backup_file_caption`·`backup_export_file_btn`·`backup_import_file_btn`) 한 줄을 추가했습니다. 내보내기는 `Intent.ACTION_CREATE_DOCUMENT`(SAF)로 기본 이름 `PadGuard-backup-YYYYMMDD-HHmm.json`(`BackupFile.suggestedName`)을 제안하고 고른 문서 Uri에 UTF-8 JSON을 `openOutputStream(uri, "wt")`로 워커 스레드에서 씁니다. 불러오기는 `Intent.ACTION_OPEN_DOCUMENT`(`EXTRA_MIME_TYPES` = `application/json`, `text/plain`)로 고른 파일을 `BackupFile.readBounded`로 **최대 4 MB**까지만 읽어(초과 시 `backup_invalid_too_large`) 붙여넣기 복원과 같은 `TrackerBackup.parse` → 확인 다이얼로그(합치기/덮어쓰기)로 이어집니다. 시스템 문서 선택기가 고른 파일 하나만 허용하므로 **추가 권한 0개**(매니페스트는 그대로 정확히 3개), 파일 경로 없이 ContentResolver 문서 Uri만 사용, 취소는 조용한 no-op, `onDestroy` 뒤 도착한 결과(`RejectedExecutionException`)는 무시합니다(`REQ_BACKUP_EXPORT`=4101, `REQ_BACKUP_IMPORT`=4102).
- **② NOTIFICATION GUARD 카드 — 방금 점검 시각 (`CheckStamp`, `notify_checked_at`)**: 배터리·알림 상태를 라이브로 읽은 직후 `lastNotifyCheckMs`를 기록하고 요약 pill 아래에 **"방금 점검 · 06:30"** 캡션으로 표시합니다. 상태를 읽은 시점과 표시 시각이 항상 같고 재렌더·재점검마다 갱신됩니다.
- **버그 수정 — 마감 감사**:
  - **`AppUpdater` JSON 파서 중첩 제한 64 (`MAX_JSON_DEPTH`, `Parser.enter`)**: 재귀 하강 파서에 깊이 제한이 없어 약 2만 단계 중첩된 배열/객체 응답에서 `StackOverflowError`로 끝나던 문제를 재현·수정했습니다. 컨테이너 진입 시 64단계를 넘으면 `IOException("JSON nesting too deep")`을 던지고 `checkLatestFromUrls`는 웹 `/releases/latest` 폴백으로 넘어갑니다(폴백 실패 시 사유 문자열에 `nesting too deep`). 정상 릴리스 JSON(최대 5단계)은 영향 없음.
  - **`TrackerBackup` 최상위 필드 스캐너 (`topLevelValueStart`, `skipValue`) + 중첩 제한 64 (`MAX_JSON_DEPTH`, `REASON_TOO_DEEP`)**: `"app"`/`"schema"`/`"packages"` 키를 문서 전체에서 `indexOf`로 찾아 중첩 객체 안의 같은 이름 키를 먼저 읽던 문제(`{"meta":{"packages":["com.fake.one"]},"packages":["com.real.two"]}` → `com.fake.one`)를 최상위 멤버만 순서대로 읽는 스캐너로 고쳤습니다(이스케이프 키 인식, `:` 누락 멤버는 `bad_json`, 첫 중복 키 우선·후행 바이트 허용 유지). 다른 필드나 packages 배열 요소가 64단계보다 깊으면(100k 중첩 포함) 끝까지 스캔하지 않고 즉시 `too_deep`(`backup_invalid_too_deep`)으로 거부합니다.
- **심층 감사 회귀 테스트**: `AppUpdaterTest`(깊이 63/64/65 경계, 2만 단계 배열·객체 IOException, `/apideep` API 응답 → 웹 폴백·폴백 실패 사유), `TrackerTest` v009Audit(중첩 키 무시·이스케이프 키·`bad_json`, 64단계 경계, 100k 즉시 `too_deep`, `BackupFile` 이름/UTF-8/BOM/잘못된 바이트/4 MB 상한/왕복, `CheckStamp`, 1000개 대량 처리 5초 이내, 새 문자열 9키×6언어, SAF 소스 계약), `PhantomProcessTest` v009Audit(Athena 쓰기 금지 재확인 — 읽기 전용 `pm list packages -d/-e`만, Android 12/13+/14+/16 `device_config` 명령 선택, 판정·동기화 위험 표, `CACHE_LOCK`·`setProbeStateIfEpoch`·`setRootStateIfEpoch`·`toggleDirect`→su 폴백, 타일 수명주기·`refreshTile`, MainActivity `postUi`·`onDestroy`·다이얼로그 5개·상태 보존), `UiModelTest` v009Features(SAF 요청 코드·문서 인텐트·`Views.actions` 360dp 행·라벨 예산·권한 3개).
- **문서·문자열**: 새 문자열 9개(`backup_file_caption`, `backup_export_file_btn`, `backup_import_file_btn`, `backup_file_exported`, `backup_file_export_failed`, `backup_file_read_failed`, `backup_file_unavailable`, `backup_invalid_too_deep`, `notify_checked_at`) × 6개 언어 = 54개 번역, 키 363 → **372**. 7개 README(한국어 원본 + 6개 언어)를 v0.0.9 사실로 갱신하고 `UiModelTest.readmeLinks`로 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` 전체 통과 — `PhantomProcessTest` 905 · `TrackerTest` 1,042 · `LangTest` 11,919 · `UiModelTest` 1,409 · `AppUpdaterTest` 378 · `SliderTouchTest` 56 · `RootRunnerTest` 68 — 합계 **15,777체크**.
- 버전: `v0.0.9` (`versionName="0.0.9"`, `versionCode="9"`) · UA `PadGuard/0.0.9` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.0.9.apk` 434,075 bytes · SHA-256 `4bd68f2f5562a7397cbf7c515af6af6c459f07e47ed637cf8121c2178242bcc2`.
- 릴리스 노트: [docs/releases/v0.0.9.md](docs/releases/v0.0.9.md)

## v0.0.8 (2026-12-26) — 최종 안정화 · 심층 감사 (정식)

- **① 추적 앱 목록 정렬 토글 (`TrackerApps.nameOrder`/`sortedForDisplay`, `MainActivity`)**: NOTIFICATION GUARD 카드의 전체 / 점검 필요만 필터 아래에 한 줄 정렬 토글 **[점검 필요 우선] / [이름순]**(`notify_sort_attention`·`notify_sort_name`, 설명 `notify_sort_attention_desc`·`notify_sort_name_desc`)을 추가했습니다. 이름순은 표시 이름(없으면 패키지명) 대소문자 무시 비교 → 표시 이름 원문 → 패키지명 순의 결정적 정렬(중복 보존, null만 건너뜀)이고, 정렬은 화면에만 적용되어 저장 순서는 그대로입니다(`notify_sort_caption` 갱신). 필터·빠른 검색과 함께(AND) 적용되고 검색 결과 순서도 유지되며, `notifySortByName`은 상태 저장·복원과 회전·야간/주간 전환 재렌더에도 보존됩니다.
- **버그 수정 — 최종 심층 감사**:
  - **`AppUpdater.readHtmlTag` canonical 우선**: 페이지 앞에 다른 릴리스로 가는 `/releases/tag/` 링크가 있어도 `<link rel="canonical" href="…/releases/tag/TAG">`(속성 순서·따옴표·대소문자·상대 경로 자유)와 `<meta property="og:url" content="…">`/`twitter:url`의 태그를 먼저 반환하고, canonical이 없는 페이지에서만 첫 링크로 폴백합니다. 요소 스캔도 청크 경계 안전(1바이트 읽기 포함 모든 경계 검증)이며 잘못된 UTF-8 속성값도 U+FFFD로 안전하게 디코드합니다.
  - **`AppUpdater` `prerelease:true`/`draft:true` 거부**: API 응답이 draft/prerelease로 표시되면 `IOException("release is a draft")`/`"release is a prerelease"`로 웹 `/releases/latest` 폴백으로 넘어가고, 폴백도 실패하면 두 사유를 오류에 남깁니다.
  - **`AppUpdater.parseSha256File` 엄격 sha256sum 형식**: 첫 줄의 첫 토큰만 인정 — `<64 hex>` 단독, `<64 hex>  <파일명>`/`<64 hex> *<파일명>`, `sha256:<64 hex>` 단독(API digest). 라벨·URL·HTML·파일명 안에 박힌 해시, 63자 해시 뒤 64자 파일명 토큰, 구분자 없는 파일명, 둘째 줄 이하 해시는 거부(선행 BOM 허용, 파일명 제어문자 거부).
  - **`AppUpdater.pendingState` — `update_pending_apk` 검증·정리**: 순수 Java `pendingState(name, safeName, exists, currentVersion)`(`PENDING_NONE`/`USE`/`CLEAR`)·`versionFromApkName`·`pendingStillUseful`을 추가하고, `MainActivity.loadUpdateState`가 `UpdateFileProvider.safeApkName`으로 이름을 검증한 뒤에만 `cache/updates` 경로를 만들어 안전하지 않은 이름·사라진 파일·이미 설치된(같거나 낮은) 버전이면 슬롯을 비우고 오래된 캐시 APK를 삭제합니다.
  - **`PhantomGuard` 성공 프로브·토글의 cache epoch 경합**: `setRootState(c, true)`도 `CACHE_LOCK` 안에서 epoch를 올리도록 바꾸고, 성공 프로브는 새 `setProbeStateIfEpoch(c, max, epochAtStart)`로 epoch 비교→root ok→DeviceConfig 캐시 기록을 한 잠금 안에서 처리합니다(기존 `setCachedMaxIfEpoch` 대체). 토글·동기화 변경도 epoch를 올려 그 전에 시작한 모든 프로브를 무효화합니다.
  - **`PhantomTileService` 패널이 새 인스턴스로 열린 경우**: 백그라운드 su 프로브가 끝났을 때 이전 인스턴스가 더 이상 listening이 아니면 `PhantomGuard.refreshTile(app)`으로 시스템에 다시 그리기를 요청합니다(기존 listening 인스턴스는 그대로 `updateTile()`).
- **심층 감사 회귀 테스트**: `AppUpdaterTest`(canonical 우선·청크 경계, `prerelease`/`draft` 서버 거부·폴백, 엄격 sha256sum 12종, `pendingState` 10종+8스레드 일관성, `loadUpdateState` 안전 이름 계약), `PhantomProcessTest`(v008Audit: `setRootState` 단일 잠금·양방향 epoch, `setProbeStateIfEpoch` 순서, `readState` 성공 경로 CAS, `toggleDirect`→su 폴백, 타일 `refreshTile(app)`, Android 12/13/14/15/16 `device_config`, Diagnostic 정합성), `TrackerTest`(v008Audit: `nameOrder`/`sortedForDisplay`/필터·검색 AND, 550개(중복 포함)·500개 대량 복원·화이트리스트·성능, 10만 깊이 JSON 무 StackOverflow, 짝 없는 서로게이트(원문·escape·UTF-8 바이트·검색·export), 정렬 토글·상태 보존·`configChanges` 계약), `UiModelTest`(v008Lifecycle: `configChanges` 전체 목록, 상태 저장·복원 8종, 다이얼로그 5개 단일 `presentDialog`, `onDestroy` 순서).
- **문서·문자열**: 새 문자열 4개(`notify_sort_attention`, `notify_sort_name`, `notify_sort_attention_desc`, `notify_sort_name_desc`) × 6개 언어 = 24개 번역, `notify_sort_caption` 갱신, 키 359 → **363**. 7개 README(한국어 원본 + 6개 언어)를 v0.0.8 사실로 갱신하고 `UiModelTest.readmeLinks`로 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` 전체 통과 — `PhantomProcessTest` 786 · `TrackerTest` 882 · `LangTest` 11,631 · `UiModelTest` 1,380 · `AppUpdaterTest` 366 · `SliderTouchTest` 56 · `RootRunnerTest` 68 — 합계 **15,169체크**.
- 버전: `v0.0.8` (`versionName="0.0.8"`, `versionCode="8"`) · UA `PadGuard/0.0.8` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.0.8.apk` 429,979 bytes · SHA-256 `2439bc482ed71c17dc1c67a443707735061daf211d1b9a3d07275bed15a5a554`.
- 릴리스 노트: [docs/releases/v0.0.8.md](docs/releases/v0.0.8.md)

## v0.0.7 (2026-12-26) — UX 정돈 · 심층 감사 (정식)

- **① 추적 앱 목록 빠른 검색 (`TrackerApps.matchesQuery`/`filterQuery`, `MainActivity`)**: NOTIFICATION GUARD 카드의 전체 / 점검 필요만 필터 아래에 검색 입력을 추가했습니다. 앱 이름 또는 패키지명 부분 일치(대소문자 무시·앞뒤 공백 무시, 한국어/일본어 라벨 포함)로 즉시 행을 거르고, 입력하는 동안 전체 화면을 다시 그리지 않아 키보드와 커서가 유지됩니다. 검색 중에는 `N개 표시` / 결과 없음 안내가 뜨고, 검색어(`notifyListQuery`)는 화면 재생성에도 보존됩니다. 점검 필요만 필터와 함께(AND) 적용됩니다.
- **② 배터리 최적화 제외 현황 배지 (`MainActivity.buildWhitelistSection`)**: 같은 카드의 배터리 최적화 제외 일괄 ADB 명령 블록에 **제외 필요 N개 · 완료 M개**(`notify_whitelist_badge_pill`) pill 배지를 추가했습니다(설치된 추적 앱 기준, 필요가 없으면 초록 OK).
- **버그 수정 — 심층 감사**:
  - **`AppUpdater.readHtmlTag` 청크 경계에서 태그가 잘리던 문제**: 16 KB 읽기 경계가 `/releases/tag/v0.0.7` 중간에 걸리면 `v0.0` 같은 잘린 태그를 반환했습니다. 이제 바이트 단위 증분 스캐너로 바꿔 태그 문자가 버퍼 끝까지 이어지면 구분자(또는 EOF)가 올 때까지 보류하고, 매 청크마다 전체 버퍼를 UTF-8로 다시 디코딩·재스캔하던 O(n²)도 한 번씩만 스캔하도록 줄였습니다.
  - **`PhantomGuard` 음성 root 프로브가 토글의 새 캐시를 지우던 창**: `readState`/`probeAthena`가 시작 시 `CACHE_EPOCH`를 캡처하고, su 거부·실행 실패 시 `setRootStateIfEpoch(c, false, epochAtStart)`로 epoch가 그대로일 때만 반영합니다. v0.0.6이 성공 프로브의 stale 쓰기를 막았던 같은 규칙을 음성 분기에도 적용했습니다. `CACHE_LOCK` 안에서는 같은 잠금 헬퍼만 중첩(재진입)하고 su를 실행하지 않아 교착이 없음을 회귀 테스트로 고정했습니다.
  - **`PhantomTileService` 서비스 누수·해제 후 콜백**: su 토글 워커가 `TileService` 인스턴스 대신 application context로 `PhantomGuard.toggle(app, lift)`을 호출하고, `updateTile()`의 `getQsTile()`을 try 안으로 옮겨 서비스가 해제된 뒤 MAIN.post로 늦게 도착한 갱신이 조용한 no-op이 되게 했습니다.
  - **`MainActivity` 다이얼로그 중복·핸들러 정리**: `activeDialog` + `presentDialog()`로 한 번에 하나의 다이얼로그만 띄웁니다(새 다이얼로그가 기존 것을 교체해 두 타일 실행의 권한 안내 등이 겹쳐 쌓이지 않음). `onDestroy`에서 `main.removeCallbacksAndMessages(null)`과 `activeDialog.dismiss()`를 수행하고, 타일의 권한 안내 요청은 `frame.post` 대신 `postUi`로 보냅니다(진행 중 결과를 버리면 안 되는 `onPause`에서는 정리하지 않음).
  - **`AppCatalog` 캐시 스레드 안전성**: UI 스레드(검색 결과·추천)와 워커 스레드([전부 재점검])가 공유하는 정적 캐시의 `installed()`/`invalidate()`를 `synchronized`로 묶고 게시 목록을 unmodifiable 스냅샷으로 만들었습니다.
  - **`TrackerBackup` plain 복원의 Unicode 구분자**: 전각 공백 U+3000·NBSP·제로폭 공백 U+200B·CJK 목록 구분자(、 ， ；)를 구분자로 인식해 한국/중국/일본 페이지나 채팅에서 복사한 목록도 복원됩니다. 제어문자 항목은 계속 건너뛰고 셈(기존 규칙 유지).
  - **`TrackerApps.parse` 단독 CR 줄바꿈**: LF·CRLF뿐 아니라 단독 CR도 줄바꿈으로 처리합니다.
  - **200개 추적 앱 성능**: `buildTrackedListCard`가 추적 앱마다 한 번 `TrackedRow` 스냅샷(설치·제외·알림 상태·라벨·아이콘)을 만들어 요약·점검 필요 집합·검색 행·화이트리스트 블록이 재사용합니다. 행마다·필터마다 반복하던 binder 조회와 검색 타이핑마다의 재조회가 사라졌습니다.
- **심층 감사 회귀 테스트**: `AppUpdaterTest`(readHtmlTag 모든 청크 경계 1바이트 포함, 마커 분할, EOF 종료 태그, 구분자 규칙, 불량 후보 건너뛰기), `PhantomProcessTest`(v007Audit: `setRootStateIfEpoch` 원자성·적용, `CACHE_LOCK` 내 su/2차 모니터 없음, 타일 application context·`updateTile` 가드), `TrackerTest`(v007Audit: `matchesQuery`/`filterQuery`, 단독 CR, Unicode 구분자 6종+혼합+제어문자 유지, 0/1/200개 라운드트립·need/exempt/스크립트 수, 검색·배지·스냅샷·상태 보존·configChanges 소스 계약), `LangTest`(새 키 5개×6개 언어 자리표시자 + 모든 키 줄바꿈 개수 6개 언어 일치 검사 추가), `UiModelTest`(v007Lifecycle: `presentDialog` 5개 호출·중복 방지·`onDestroy` 정리·`postUi` 가드·`AppCatalog` 동기화·`notifyListQuery` 상태 보존).
- **문서·문자열**: 새 문자열 5개(`notify_list_search_hint`, `notify_list_search_count`, `notify_list_search_none`, `notify_whitelist_badge_label`, `notify_whitelist_badge_pill`) × 6개 언어 = 30개 번역, 키 354 → **359**. 7개 README(한국어 원본 + 6개 언어)를 v0.0.7 사실로 갱신하고 `UiModelTest.readmeLinks`로 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` 전체 통과 — `PhantomProcessTest` 733 · `TrackerTest` 797 · `LangTest` 11,503 · `UiModelTest` 1,347 · `AppUpdaterTest` 285 · `SliderTouchTest` 56 · `RootRunnerTest` 68 — 합계 **14,789체크**.
- 버전: `v0.0.7` (`versionName="0.0.7"`, `versionCode="7"`) · UA `PadGuard/0.0.7` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.0.7.apk` 425,883 bytes · SHA-256 `c5a46f2f017d3d85ee7f97722377ef2b92c6033c6895bb4e3a00ec98a119227f`.
- 릴리스 노트: [docs/releases/v0.0.7.md](docs/releases/v0.0.7.md)

## v0.0.6 (2026-12-26) — 검색 · 심층 감사 (정식)

- **① 배터리 최적화 제외 되돌리기(-) 명령 토글·복사 (`BatteryWhitelist`)**: 이미 배터리 최적화에서 제외된 추적 앱이 있으면 NOTIFICATION GUARD 카드의 같은 블록에 **[배터리 제외 되돌리기 명령 (-) 보기]** 버튼이 나타나 `adb shell dumpsys deviceidle whitelist -<pkg>` 한 줄씩을 보여 주고 복사합니다. 순수 Java `BatteryWhitelist.exemptTracked`(설치·제외된 추적 앱, 추적 순서·검증·중복 제거)와 `adbRestoreScript`가 만들며, 추가 명령(`+`)과 같이 **복사 전용**입니다. 전환 상태는 화면 재생성에도 유지됩니다.
- **② 진단 리포트 보강 (`Diagnostic`)**: [진단 복사]·[진단 공유] 텍스트에 `athena fast freeze: enabled|disabled|unknown`, `boot_count: <값>|unknown`, `tracked apps` 줄의 `battery_exempt_needed=<N>`, `backup schema: 2`를 추가했습니다. 못 읽은 값은 계속 `unknown`이며 패키지 이름·식별자는 넣지 않습니다.
- **버그 수정 — 심층 감사**:
  - **`CACHE_EPOCH` 확인-쓰기 TOCTOU (`PhantomGuard`)**: 확인 직후 토글이 쓰고 낡은 프로브가 덮어쓸 수 있던 창을 `CACHE_LOCK`으로 닫았습니다. 모든 캐시 쓰기(epoch 증가 + prefs 기록)가 같은 잠금 안이고, 프로브는 `setCachedMaxIfEpoch`로 비교-쓰기를 원자적으로 합니다(부정적 root 프로브의 epoch 증가·캐시 삭제도 같은 잠금).
  - **512 KB 초과 200 HTML 폴백 실패 (`AppUpdater.readHtmlTag`)**: 실제 GitHub 릴리스 페이지처럼 큰 200 HTML에서 `response too large`로 실패하던 것을, 태그를 찾는 즉시 멈추는 증분 스캔(상한 2 MB)으로 고쳤습니다.
  - **SHA-256 파싱 (`AppUpdater.parseSha256File`/digest)**: 65자 이상 16진수 실행을 앞 64자로 잘라 SHA-256으로 오인하던 문제와 `sha512:` 다이제스트를 SHA-256으로 쓰던 문제를 고쳐, 정확히 64자 토큰과 `sha256:`만 받습니다.
  - **SemVer 프리릴리스 비교 (`AppUpdater.compareVersions`)**: `beta.2`가 `beta.10`보다 새롭다고 보던 문자열 비교를 점 단위 식별자 비교로 고쳤고(숫자는 수치 비교, 숫자 < 문자, 빌드 메타데이터 `+…` 무시) 회귀 테스트를 추가했습니다.
  - **`TrackerBackup` 감사**: 잘린 JSON 객체를 `no_packages` 대신 `bad_json`으로; 문자열 안 제어문자 항목을 `trim()`이 고쳐 쓰지 않고 건너뜀; 역슬래시+실제 줄바꿈·CR/LF를 `bad_json`으로; `exportedAt`의 제어문자(끝 줄바꿈 포함) 거부(40자 이하·안전 문자만); `merge`가 현재 목록도 검증·중복 제거; `package: <pkg>`(콜론 뒤 공백)의 빈 `package:` 토큰을 건너뜀.
  - **`parseDumpsysMax` 따옴표 키 (`PhantomProcess`)**: `"max_phantom_processes": 64` / `'max_phantom_processes': 64`도 읽습니다.
  - **WCAG 1.4.11 비텍스트 3:1 대비**: 슬라이더 트랙과 검색·백업 입력/아이콘 선택 테두리가 3:1에 못 미치던 색을 조정했습니다(라이트 `op_slider_track`/`op_track` `#75879B`·`op_choice_stroke` `#6F8296`, 다크 `#607089`·`#667790`). 슬라이더는 `op_slider_track`, 입력·아이콘 칸 테두리는 `op_choice_stroke`를 쓰고, 장식용 `op_outline`은 그대로입니다.
- **심층 감사 회귀 테스트**: `BatteryWhitelist` 셸 메타문자·공백·제어문자 28종 주입 차단과 0/1/120개·줄바꿈 형식, `TrackerBackup` UTF-8/제어문자/긴 `exportedAt`/v1·v2·미래 schema/중복/합치기 vs 덮어쓰기, `PhantomGuard`/`PhantomTileService` 원자성·`toggleDirect`→su 폴백·Android 12/13/14+ `device_config`, `AppUpdater`/`InstallCheck` 403→302·200 HTML(작은/큰 페이지)·손상 APK 삭제·`REQUEST_INSTALL_PACKAGES` 왕복, WCAG 비텍스트 3:1, 360dp 라벨 예산.
- **문서·문자열**: 새 문자열 6개(6개 언어 × 6 = 36개 번역, 키 348 → 354, 자리표시자 일치), 7개 README(한국어 원본 + 6개 언어)를 v0.0.6 사실로 갱신하고 `UiModelTest.readmeLinks`로 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` 전체 통과 — `PhantomProcessTest` 709 · `TrackerTest` 729 · `LangTest` 9,219 · `UiModelTest` 1,327 · `AppUpdaterTest` 277 · `SliderTouchTest` 56 · `RootRunnerTest` 68 — 합계 **12,385체크**.
- 버전: `v0.0.6` (`versionName="0.0.6"`, `versionCode="6"`) · UA `PadGuard/0.0.6` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.0.6.apk` 421,787 bytes · SHA-256 `a55d1e36176c4f02be33064dca0a478a1436f5eafa5d0070fbb795c3d211f479`.
- 릴리스 노트: [docs/releases/v0.0.6.md](docs/releases/v0.0.6.md)

## v0.0.5 (2026-12-26) — 벤치마크 · 정밀 감사 (정식)

- **벤치마크**: Don't Kill My App(oppo), DKMA Monster, appalive, Monik(ColorOS Shizuku 도구), Shizuku #237, appstraction #34 등에서 배터리 최적화 제외의 표준 shell 경로 `adb shell dumpsys deviceidle whitelist +<pkg>`(제거 `-`, 조회 `=`)와 ColorOS가 재부팅·앱 업데이트 후 화이트리스트를 되돌릴 수 있다는 실기기 보고를 확인했습니다. OEM 자동 시작은 adb로도 바꿀 수 없어 계속 수동입니다 — 새 권한 없이 **복사 전용** 블록만 채택했습니다.
- **① 배터리 최적화 제외 일괄 ADB 명령 (`BatteryWhitelist`, NEW, 순수 Java)**: NOTIFICATION GUARD 카드의 추적 목록 아래에서 **설치돼 있고 아직 배터리 최적화가 켜진** 추적 앱마다 `adb shell dumpsys deviceidle whitelist +<pkg>` 한 줄을 복사 블록으로 제공하고 [N개 ADB 명령 복사] 버튼으로 클립보드에 담습니다. PadGuard는 이 명령을 실행하지 않습니다(복사 전용 — 회귀 테스트). 제외가 필요한 앱이 없으면 안내 문구만 표시합니다.
- **② 백업 JSON 메타 필드 + 상세 복원 오류 (`TrackerBackup`)**: 내보내기 형식이 `{"app":"PadGuard","type":"tracked_apps","schema":2,"exportedAt":"2026-12-26T04:30:00+09:00","packages":[...]}`로 바뀌고 복원 확인 다이얼로그에 백업 시각을 표시합니다. v0.0.4 백업(`"version":1`)도 복원됩니다. UTF-8 BOM 허용, 1,000,000자(`MAX_INPUT_CHARS`) 초과 거부, 중복 항목 제거, 그리고 거부 사유 7종(`empty`·`too_large`·`bad_json`·`no_packages`·`unsupported_schema`·`empty_list`·`no_valid_packages`)을 정확한 6개 언어 메시지로 안내합니다.
- **버그 수정 — 정밀 감사**:
  - **`parseDumpsysMax` 비숫자 항목에서 멈추던 문제 (`PhantomProcess`)**: `max_phantom_processes=null` 같은 먼저 나온 비숫자 줄 이후에 숫자 줄이 있어도 `-1`을 돌려주던 것을, 비숫자 항목을 건너뛰고 계속 스캔하도록 고쳤습니다.
  - **ADB 전용 토글이 DeviceConfig 재정의를 무시하고 성공을 보고하던 문제 (`PhantomGuard.toggleDirect`/`toggle`)**: 전역 스위치만 바꾸고 값 일치만 확인해, DeviceConfig `max_phantom_processes`가 판정을 쥔 상태(예: `monitor=1` + 무제한)에서도 성공을 보고했습니다. 이제 `PhantomProcess.evaluate(after, cachedMax(c))`의 전체 판정이 목표 방향에 도달해야만 성공이며, 실패하면 su 경로(device_config 포함)로 넘어가고 타일은 앱 안내를 엽니다(타일 메인 스레드는 여전히 su 금지).
  - **su 경로가 `device_config` 실패를 숨기던 문제 (`PhantomGuard.toggle`)**: `device_config` 명령 실패 시 캐시를 지워 기본값으로 되돌린 것처럼 보이던 것을, 직전에 알던 DeviceConfig 값을 유지(`prevMax`)하고 settings 값과 전체 판정 둘 다 검증하도록 고쳤습니다.
  - **타일 프로브 vs 탭 전환 캐시 경합 (`PhantomGuard.CACHE_EPOCH`)**: 패널을 열 때 시작한 읽기 전용 su 프로브가 토글보다 늦게 캐시를 쓰면 토글의 새 값을 낡은 값으로 덮을 수 있던 문제를 `AtomicLong CACHE_EPOCH`로 막았습니다(epoch이 그대로일 때만 캐시 기록, 부정적 root 프로브도 epoch 증가).
  - **업데이터 200 응답 HTML 폴백이 닫는 따옴표에서 실패하던 문제 (`AppUpdater.tagFromHtml`)**: 403 → `releases/latest` 폴백에서 프록시가 리다이렉트를 풀어 200 HTML을 주면 `href="…/releases/tag/v0.0.5"`의 따옴표를 거부해 실패했습니다. 구분자에서 태그를 끝내고 `v1%20bad` 같은 불투명 경로는 건너뜁니다.
  - **`fallbackRelease` 태그 검증 (`AppUpdater.isVersionLike`)**: `release-1.0` 같은 비버전 태그를 거부하고 선행 릴리스(`1.2.0-beta.1`)는 허용합니다.
  - **`RootRunner` stderr 폭주 상한 회귀 테스트**: 20 MB stderr 폭주가 파이프를 막지 않고 정상 종료하며 캡처가 16 MB(`MAX_CAPTURE_BYTES`)에서 멈추는 것과, 끝없는 stderr 출력이 타임아웃 후 빠르게 SIGKILL·회수되는 것을 실제 `sh` 테스트로 고정했습니다.
- **문서·문자열**: 새 문자열 14개(6개 언어 × 14 = 84개 번역, 키 334 → 348, 자리표시자 일치), 7개 README(한국어 원본 + 6개 언어)를 v0.0.5 사실로 갱신하고 `UiModelTest.readmeLinks`로 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` 전체 통과 — `PhantomProcessTest` 643 · `TrackerTest` 486 · `LangTest` 9,073 · `UiModelTest` 1,297 · `AppUpdaterTest` 253 · `SliderTouchTest` 56 · `RootRunnerTest` 68 — 합계 **11,876체크**.
- 버전: `v0.0.5` (`versionName="0.0.5"`, `versionCode="5"`) · UA `PadGuard/0.0.5` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.0.5.apk` 421,787 bytes · SHA-256 `56aa9b5de76713802660d30e7c06f1335ba8b6b9b9dddc5fe7e742f973f6ec4d`.
- 릴리스 노트: [docs/releases/v0.0.5.md](docs/releases/v0.0.5.md)

## v0.0.4 (2026-12-26) — UX 다듬기 · Athena 상태 · 백업 · 감사 (정식)

- **① ColorOS 빠른 동결(`com.oplus.athena`) 읽기 전용 상태 pill (`COLOROS TIPS`, `PhantomProcess`/`PhantomGuard`/`MainActivity`)**: su(임시 루트)가 있을 때만 `pm list packages -d com.oplus.athena` / `pm list packages -e com.oplus.athena`를 **읽기만** 해서 `활성`(WARN) / `비활성화됨`(OK) / `미확인`(INFO) pill로 보여 줍니다. 끄기/되돌리기 명령(`adb shell pm disable-user --user 0 com.oplus.athena` / `adb shell pm enable com.oplus.athena`)은 지금처럼 복사 버튼으로만 제공하며, PadGuard는 Athena를 절대 자동으로 바꾸지 않습니다(소스에 `disable-user`/`pm enable` 없음 — 회귀 테스트). su가 없으면 `미확인` + 안내 캡션, 같은 부팅 10초 캐시(`ATHENA_CACHE_MS`), 알림 점검 탭 진입·[전부 재점검]에서 갱신합니다. `notify_tips_summary`·`notify_footer_honest`·`guide_limit_body`를 새 사실에 맞게 고쳤습니다.
- **② 추적 앱 목록 JSON 백업·복원 (`TrackerBackup`, NOTIFICATION GUARD 카드)**: [목록 백업 복사]가 `{"app":"PadGuard","type":"tracked_apps","version":1,"packages":[...]}` JSON을 클립보드로 복사하고, 붙여넣기 칸 + [붙여넣은 목록 복원]이 확인 다이얼로그(5번째 불투명 다이얼로그, [합치기]/[덮어쓰기]/[닫기])를 띄웁니다. JSON 객체·문자열 배열·줄바꿈/쉼표 목록·`pm list packages` 출력(`package:`)까지 가져오고, `TrackerApps.isValidPackage` 검사·중복 제거(순서 유지)·건너뛴 개수 보고·형식 오류 토스트를 포함합니다. 붙여넣기 텍스트는 화면 재생성에도 보존됩니다.
- **③ "전체 알림 체크 완료" 배지 + `전체 / 점검 필요만` 필터 (`TrackerApps`, `MainActivity`)**: 배터리 최적화 제외 + 알림 허용이 모두 확인된 앱 행에 `✓ 전체 알림 체크 완료` 칩을 붙입니다. 요약 pill 아래 [전체 N] / [점검 필요 M] 토글로 점검 필요한 앱만 볼 수 있고, 없으면 "점검 필요한 앱이 없어요" 안내를 보여 줍니다. 필터 상태는 recreate에도 보존됩니다.
- **버그 수정 — 감사**:
  - **손상된 APK가 설치 화면으로 넘어가던 문제 (`InstallCheck.CORRUPT`/`checkParsed`, `installCompatibility`/`beginInstall`)**: `getPackageArchiveInfo`가 null(잘린/손상 파일)이면 `OK`로 통과해 시스템 설치 화면이 조용히 실패했습니다. 이제 `CORRUPT`로 분류해 손상 파일을 삭제·pending 슬롯을 비우고 "내려받은 APK가 손상돼 설치할 수 없어요" 다이얼로그를 띄웁니다. 서명 불일치·다운그레이드·패키지 불일치로 막힌 APK도 캐시에서 삭제합니다.
  - **REQUEST_INSTALL_PACKAGES 왕복 순서 (`onResume`)**: `reconcileUpdateState()`가 pending 설치 확인보다 뒤에 있어, 이미 수동 업데이트된 뒤에도 낡은 pending APK로 설치 화면을 다시 열 수 있었습니다. reconcile을 먼저 실행하고 설치 화면을 열기 전에 pending 슬롯을 비웁니다. 캐시 파일이 사라진 pending 이름은 `loadUpdateState`에서 정리합니다.
  - **"최신 버전" 문구가 더 낮은 태그를 말하던 문제 (`AppUpdater.upToDateVersion`)**: 설치 버전이 GitHub 최신 릴리스보다 높을 때(철회된 릴리스 등) 설치 버전과 최신 태그 중 높은 쪽을 말합니다. "최신"으로 끝난 확인은 낡은 pending 다운로드를 정리합니다(`clearPendingInstall`).
  - **빠른 설정 타일이 외부 ADB 변경을 놓치던 문제 (`PhantomTileService.refreshFromSuIfStale`, `PhantomGuard.maxCacheFresh`)**: 화면이 꺼진 사이 PC ADB의 `device_config put/delete`로 값을 바꾸면 타일이 최대 24시간 낡은 캐시를 보여 줬습니다. 패널을 열 때(`onStartListening`) 캐시가 10초(`PROBE_MIN_INTERVAL_MS`)보다 오래됐거나 지난 부팅 것이면 **읽기 전용** su 프로브(`readState(app, true)`)를 백그라운드에서 한 번 실행(`SingleFlight PROBE`)하고, 패널이 열려 있을 때만(`listening`) 타일을 다시 그립니다. `setCachedMax`는 값을 모를 때도 프로브 시각을 남기고, `cachedMax`/`maxCacheFresh`는 `PhantomProcess.cacheFresh` 하나를 공유합니다.
  - **360dp 좁은 화면에서 러시아어·태국어 아이콘 이름이 잘리던 문제 (`NarrowLayout.iconLabelWraps`, `iconOptionCell`)**: 좁은 3열 그리드(글자 예산 ~89dp)에서 한 줄 타원(…)으로 잘리던 아이콘 이름을 좁은 그리드에서만 두 줄까지 줄바꿈합니다(≥560dp 5열은 한 줄 유지).
  - **점검 필요 규칙 통일 (`TrackerApps.needsAttention`/`allChecksPassed`)**: 알림 상태를 읽지 못한(`확인 필요`) 앱이 경고 칩을 달고도 "모두 준비됨"으로 세어지던 모순을 고쳐, 요약 pill·`점검 필요만` 필터·완료 배지·`Diagnostic.tally`가 모두 "완료 = 제외 + 허용, 점검 필요 = 그 부정(제한·차단·확인 필요)" 하나를 씁니다.
  - **요약 총계 불일치 (`buildTrackedListCard`)**: 분모가 추적 목록 전체(`tracked.size()`)라 미설치 앱까지 세던 것을 설치된 추적 앱 수(`installedCount`)로 바꿨습니다(v0.0.3 `Diagnostic.tally`와 같은 기준).
- **문서·문자열**: 새 문자열 28개(6개 언어, 키 306 → 334, 자리표시자 일치), 기존 문자열 3개 갱신, 7개 README(한국어 원본 + 6개 언어)를 v0.0.4 사실로 갱신하고 `UiModelTest.readmeLinks`로 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` 전체 통과 — `PhantomProcessTest` 605 · `TrackerTest` 388 · `LangTest` 8,717 · `UiModelTest` 1,258 · `AppUpdaterTest` 239 · `SliderTouchTest` 56 · `RootRunnerTest` 55 — 합계 **11,333체크**.
- 버전: `v0.0.4` (`versionName="0.0.4"`, `versionCode="4"`) · UA `PadGuard/0.0.4` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.0.4.apk` 413,595 bytes · SHA-256 `9d8ac7d761a389c19404582417d6cac6e53e26720b45407d79def36489b87e34`.
- 릴리스 노트: [docs/releases/v0.0.4.md](docs/releases/v0.0.4.md)

## v0.0.3 (2026-12-26) — 3차 정밀 감사 · 인덱스 (정식)

- **벤치마크 (Android 15/16 · ColorOS 15–17)**: `agnostic-apollo/Android-Docs`("Phantom, cached and empty processes"), `termux/termux-app#2366`, `termux/termux-app` commit `b696303`(dumpsys 파서·Android 12~16 동일), `Droid-Deck/DroidDeck` `docs/phantom-processes.md`·issue #713(2026-10~11, HyperOS·ColorOS·MagicOS·OriginOS에서 `settings_enable_monitor_phantom_procs`가 `null`이고 `device_config activity_manager max_phantom_processes`만 씀), AOSP `DeviceConfigService.java`(`get_sync_disabled_for_tests`/`is_sync_disabled_for_tests`), OEM 자동 시작 자료(`juanamd/react-native-battery-whitelist`, `android-oem-settings`, ColorOS 15/16 자동 시작 안내)를 확인했습니다. 핵심 사실: ① `dumpsys activity settings | grep max_phantom_processes`는 `device_config get`이 `null`이어도 ActivityManager가 실제로 적용 중인 값을 보여 줌. ② Android 12는 `is_sync_disabled_for_tests`(true/false)만, Android 13+는 `get_sync_disabled_for_tests`(persistent/until_reboot/none)를 지원. ③ `max_phantom_processes`만 올리면 32개 초과 정리만 꺼지고, 모니터링 스위치가 1이면 백그라운드 앱의 과도한 CPU 사용 종료 검사는 계속 켜져 있음. ④ ColorOS 15/16 자동 시작은 `com.oplus.battery` 계열 화면이고 상태 읽기는 여전히 불가. 저위험 2가지만 채택했고 자동 시작 후보 변경·Shizuku 연동·새 권한은 제외했습니다.
- **① Android 버전에 맞춘 ADB 확인 명령 (`PhantomProcess.adbVerifyScript`, `[ADB / ROOT]` 카드)**: 지금 기기의 SDK에 맞춰 `settings get`, `device_config get`, `get_sync_disabled_for_tests`(Android 13+) 또는 `is_sync_disabled_for_tests`(Android 12), `dumpsys activity settings | grep max_phantom_processes` 4줄을 복사 버튼 하나로 제공합니다. su 프로브의 동기화 읽기도 `readSync(root, sdkInt)`로 바꿔 Android 12에서는 boolean 명령만 사용합니다.
- **② 알림 점검 [전부 재점검] + 스피너, su 프로브 범위 축소 (`MainActivity`)**: 알림 점검 탭 헤더에 [전부 재점검] 버튼과 진행 스피너(`점검 중…`)를 추가했습니다. 앱 카탈로그 갱신은 워커 스레드에서 하고 상태 행은 돌아온 뒤 최신 값으로 다시 그립니다. `onResume`은 알림 점검 탭에서 su 프로브를 더 이상 띄우지 않고(가드 탭 또는 상태 미확인일 때만), 조용한 su 프로브는 `guardQuietRunning` 게이트로 한 번만 실행합니다.
- **정직한 부분 해제 안내 (`PhantomProcess.partialLiftOnly`)**: `settings_enable_monitor_phantom_procs = 1`인데 DeviceConfig 한도만 올라간 상태에는 "32개 초과 제한만 풀렸고 과도한 CPU 사용 종료 검사는 아직 켜져 있음" 캡션을 표시합니다.
- **버그 수정 — 정밀 감사**:
  - **부팅 스탬프 오판 (`PhantomProcess.sameBoot`, `PhantomGuard`)**: `elapsedRealtime()`이 부팅 직후 `0`이거나 부팅 초반(예: 3초)에 찍힌 스탬프는 다음 부팅에서도 "같은 부팅"으로 통과해 재부팅 후 낡은 su 캐시·DeviceConfig 캐시를 신뢰할 수 있었습니다. `Settings.Global`의 `boot_count`를 스탬프와 함께 저장해 두 카운터가 모두 읽히면 카운터로만 판정하고, `0` 스탬프는 시계가 `0`일 때만 신뢰합니다. `pm clear`처럼 prefs가 비워진 경우(스탬프 없음)는 계속 신뢰하지 않습니다.
  - **제한을 다시 켤 때 동기화 블록이 남던 문제 (`PhantomGuard.toggle`)**: `WRITE_SECURE_SETTINGS`(ADB) 경로는 `toggleDirect` 성공 시 즉시 반환해서, PadGuard가 직접 `persistent`로 막아 둔 DeviceConfig 동기화를 함께 `none`으로 되돌리는 단계를 건너뛰었습니다. 이제 두 경로 모두 `restoreOwnSyncIfNeeded`를 거칩니다. 타일의 `toggleDirect` 메인 스레드 경로는 여전히 `su`를 쓰지 않습니다.
  - **동기화 고정 기록 누락 (`PhantomGuard.setSyncDisabled`)**: `set_sync_disabled_for_tests persistent`가 exit 0으로 끝났는데 재읽기 검증이 실패하면 PadGuard가 막았다는 사실을 기억하지 못했습니다. 이제 명령이 exit 0이면 `guard_sync_set_by_app`을 기록하고, `none` 복원은 검증까지 통과해야 해제합니다.
  - **진단 리포트 추적 앱 집계 불일치 (`Diagnostic.tally`)**: `total`이 추적 목록 전체(설치 안 된 앱 포함)라 다른 세 집계와 어긋났습니다. 설치된 추적 앱만 세도록 순수 Java 헬퍼로 분리했습니다(`needs_attention` 규칙은 화면의 `점검 필요` 판정과 동일).
  - **공유 대상이 없을 때 빈 선택창 (`shareDiagnostic`, `<queries>`)**: `resolveActivity`로 핸들러를 확인하고 없으면 진단 내용을 클립보드에 복사 + 토스트합니다. Android 11+ 패키지 가시성을 위해 `<queries>`에 `ACTION_SEND` `text/plain`을 추가했습니다(권한 추가 없음, 3개 유지).
  - **진단 리포트 타임존 오프셋 제거**: 공유용 리포트 시간에서 `+0900` 같은 UTC 오프셋을 뺐습니다.
  - **dumpsys 파서 정밀화 (`parseDumpsysMax`)**: `max_phantom_processes = 32`, `:` 구분, CRLF, 뒤따르는 부가 텍스트를 허용하고, 더 긴 식별자(`mymax_phantom_processes=…`)의 부분 문자열은 무시합니다.
  - **`attentionFirst` 감사·정정 (`TrackerApps`)**: 자동 정렬 후에도 행은 패키지 이름 자체를 들고 있고 삭제도 패키지 이름으로 하므로 "정렬 후 잘못된 앱 삭제" 버그는 없음을 회귀 테스트로 고정했습니다. 다만 중복 항목이 있으면 조용히 하나로 합치던 동작은 주석("never drops or duplicates")에 맞게 보존하도록 고쳤습니다(중복은 그대로 유지, null만 건너뜀).
- **문서**: 7개 README(한국어 원본 + 6개 언어)를 v0.0.3 사실로 갱신하고 `UiModelTest.readmeLinks`로 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` 전체 통과 — `PhantomProcessTest` 534 · `TrackerTest` 281 · `LangTest` 7,994 · `UiModelTest` 1,225 · `AppUpdaterTest` 211 · `SliderTouchTest` 56 · `RootRunnerTest` 55 — 합계 **10,356체크** (언어 키 300 → 306, 새 키 6개 × 6개 언어 자리표시자 일치).
- 버전: `v0.0.3` (`versionName="0.0.3"`, `versionCode="3"`) · UA `PadGuard/0.0.3` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.0.3.apk` 405,403 bytes · SHA-256 `0fea2497cfc2fef77759cf945167ffc536cfb2af18ccf020ed3bc758dd975b10`.
- 릴리스 노트: [docs/releases/v0.0.3.md](docs/releases/v0.0.3.md)

## v0.0.2 (2026-12-26) — 벤치마크 · 안정화 (정식)

- **벤치마크 (유사 앱·공식 문서)**: Termux 공식 문서(`agnostic-apollo/Android-Docs` "Phantom, cached and empty processes"), `termux/termux-app#2366`, `DroidDeck/docs/phantom-processes.md`, `Phantom-Process-Killer`·`adb-disable-phantom-process-killer`·`TermuxDisableProcces` 도우미, ColorOS/OEM 알림 쪽은 `judemanutd/AutoStarter`, `OmarAbuShanb/enhanced-autostarter`, `dirkam/backgroundable-android`, `dontkillmyapp.com/oppo`, `urbandroid-team/dont-kill-my-app#51`을 확인했습니다. 그중 **저위험·유용한 3가지**만 채택했습니다(아래 ①~③).
- **① `device_config sync_disabled_for_tests` 정직한 상태 행 + 선택적 고정/되돌리기 (`PhantomProcess`, `PhantomGuard`, `MainActivity`)**:
  - su 프로브가 `device_config get_sync_disabled_for_tests`(Android 13+: `persistent` / `until_reboot` / `none`)를 읽고, Android 12에서는 `device_config is_sync_disabled_for_tests`(`true`/`false` — `true`는 지속 여부를 구분할 수 없다고 솔직히 표시)로 폴백합니다. 못 읽으면 "확인 필요".
  - **[보호 · 타일] 상태 카드**에 `device_config sync_disabled_for_tests` 행을 추가했습니다. `persistent`에서 제한이 DeviceConfig까지 쓰는 중이면 "재부팅 후 값이 되돌아갈 수 있어요" 경고 카드가 뜨고, **[동기화 영구히 막기] / [동기화 다시 켜기]** 버튼이 나옵니다.
  - **탭 한 번으로 자동 변경하지 않습니다.** 버튼은 확인 다이얼로그(불투명 고정)로 한 번 더 묻고, 전역 테스트 스위치라 다른 Android 설정의 자동 복구(RescueParty·롤백)가 막힐 수 있다는 점과 OS 업데이트 전에는 되돌리라는 안내를 그대로 보여줍니다. 실행 후 모드를 다시 읽어 검증합니다.
  - **PadGuard가 직접 `persistent`로 막은 경우**에만, 제한을 다시 켜는 동작이 그 동기화 블록도 함께 `none`으로 되돌리고 알림에 알려 줍니다. 사용자가 직접 바꾼 동기화는 건드리지 않습니다.
  - **[ADB / ROOT] 카드**에 동기화 막기/되돌리기 ADB 명령(`adb shell device_config set_sync_disabled_for_tests persistent|none`)과 복사 버튼 2개를 추가했습니다.
- **② 원탭 진단 복사/공유 (`Diagnostic`)**: 상태 카드의 **[진단 복사] · [진단 공유]** — 판정·근거(settings/device_config 값), 동기화 모드, `WRITE_SECURE_SETTINGS`·su 상태, 알림 점검 집계(전체/배터리 제외/알림 허용/점검 필요), 기기·Android 버전을 평문으로 만듭니다. 못 읽은 값은 `unknown`으로 적고 추측하지 않습니다.
- **③ 알림 점검 `점검 필요` 요약 + 위로 정렬 (`TrackerApps.attentionFirst`)**: 목록 카드 맨 위에 `점검 필요 N / M`(또는 `모두 준비됨`) 요약 행, 배터리 제한·알림 차단 앱을 위로 그리는 표시 전용 정렬을 넣었습니다. 저장 순서는 그대로이고, 새 항목 추가·제거·직렬화는 바꾸지 않습니다.
- **버그 수정 — 빠른 설정 타일 수명주기** (`PhantomTileService`):
  - **빠른 더블탭 경합**: su 전환이 끝나기 전 두 번째 탭도 같은 방향으로 또 다른 su 스레드를 띄우던 문제. 프로세스 전역 `SingleFlight` 게이트로 su 전환을 하나만 허용하고 추가 탭은 타일만 새로 읽습니다. 스레드 시작 실패·예외 시 게이트를 반드시 해제합니다.
  - **타일 추가 직후 갱신**: `onTileAdded()`에서 타일을 바로 그리고 `requestListeningState()`를 요청합니다.
  - **재부팅 후 `su` 캐시**: 프로브를 `SystemClock.elapsedRealtime()` 스탬프와 함께 저장해(`PhantomProcess.sameBoot`) 지난 부팅의 스탬프는 신뢰하지 않습니다. 완전 재부팅 후 일시 루팅이 풀리면 타일이 "권한 필요"로 정직하게 표시되고 앱 안내를 엽니다.
  - **타일 상태 어긋남**: 전체 프로브가 읽은 DeviceConfig 값을 같은 부팅·24시간 안에서만 캐시(`guard_max_cache`)해 빠른 상태에 사용합니다. 중국롬처럼 `settings_enable_monitor_phantom_procs`가 `null`이고 DeviceConfig만으로 해제한 경우 타일이 "확인 필요/제한 켜짐"으로 어긋나던 문제를 막습니다. 전환 직후에는 캐시를 방향에 맞게 즉시 갱신합니다.
- **버그 수정 — 자동 테마 전환 중 화면 재생성이 작업을 끊던 문제** (`DeferredRecreate`, `MainActivity.onConfigurationChanged`): 자동 테마에서 시스템 라이트/다크가 바뀌면 `onConfigurationChanged`가 무조건 `recreate()`를 불러, 토글·동기화 변경·업데이트 다운로드 중 결과가 파괴된 화면으로 가 버리고 새 화면이 전환 전 값을 읽을 수 있었습니다. 이제 작업 중에는 `DeferredRecreate`에 플래그만 남기고 작업이 끝난 뒤(`finishToggle`·`finishSyncToggle`·`onDownloaded`) 한 번만 재생성하며, 전환이 되돌아오면 플래그를 지웁니다.
- **버그 수정 — `su` 타임아웃·좀비·파이프 정리** (`RootRunner`):
  - 타임아웃 시 `destroyForcibly()`(SIGKILL — PadCTS v1.2.4 교훈: SIGSTOP된 프로세스에는 SIGTERM이 닿지 않음)로 죽이고 `waitFor(2초)`로 회수합니다.
  - 손자 프로세스가 stdout 파이프를 쥐고 있으면 기존 드레인 조인(3초+3초)이 호출자를 타임아웃보다 6초 더 붙잡던 문제. 타임아웃 뒤에는 300 ms씩만 기다리고, 출력 복사는 드레인 스레드와 같은 `synchronized (sink)` 안에서 합니다(데이터 레이스 제거).
  - 자식의 stdin 파이프를 시작 직후 닫아 어떤 명령도 stdin을 기다리지 않게 합니다.
- **슬라이더 트랙 높이 점검**: `GlassSeekBar`는 고정 6dp 트랙(`trackHalf = 3f * density`, 세로 가운데 정렬), 48dp 높이, 11dp 손잡이이며 세로 스와이프는 `ScrollView`에 양보합니다 — 26dp 뚱뚱한 알약이 아님을 회귀 테스트로 고정했습니다.
- **다이얼로그 불투명 정책**: 새로 추가된 동기화 확인 다이얼로그까지 4개 다이얼로그 모두 `DIALOG_PERCENT = 0` 고정 불투명 표면을 씁니다. 배경은 중성 `#F5F6F8` / `#0E1014` 그대로입니다.
- **문서**: 7개 README(한국어 원본 + 6개 언어) 링크·버전·테스트 수를 서로 맞췄고, 이 시점을 회귀 테스트(`UiModelTest.readmeLinks`)로 고정했습니다.
- **테스트**: `sh tests/run-tests.sh` 전체 통과 — `PhantomProcessTest` 352 · `TrackerTest` 258 · `LangTest` 7,838 · `UiModelTest` 1,176 · `AppUpdaterTest` 211 · `SliderTouchTest` 56 · `RootRunnerTest` 55 — 합계 **9,946체크** (언어 키 263 → 300, 새 키 37개 · 6개 언어 자리표시자 일치).
- 버전: `v0.0.2` (`versionName="0.0.2"`, `versionCode="2"`) · UA `PadGuard/0.0.2` · 서명: 같은 전용 키 `612dfbf9…f32948c` v3-only · 권한 3개 유지(`INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`).
- 파일: `PadGuard-0.0.2.apk` 401,307 bytes · SHA-256 `a20e54ad9385635cad4a9594c5de7bcc43be586b2b1de0877c71381a58b73bd9`.
- 릴리스 노트: [docs/releases/v0.0.2.md](docs/releases/v0.0.2.md)

## v0.0.1 (2026-12-26) — 첫 공개 (정식)

- **새 앱 `PadGuard`** (`dev.warage.padguard`, versionName `0.0.1`, versionCode `1`, minSdk 28, targetSdk 35, 순수 Java) — PadFont·PadCTS와 같은 앱 틀 위에 자식 프로세스("팬텀 프로세스") 제한 타일과 중국롬 알림 점검기를 묶었습니다.
- **자식 프로세스 제한 — 빠른 설정 타일** (`PhantomTileService`, `PhantomProcess`, `PhantomGuard`):
  - `TileService`(`QS_TILE`)가 패널을 열 때마다 실제 상태를 읽어 **제한 해제됨**(활성) / **제한 켜짐**(비활성) / **권한 필요**(비활성, 실패 사유별 보조 제목)로 표시합니다. 라벨 `자식 프로세스 제한`(+6개 언어), 아이콘 `ic_tile_guard`.
  - 읽기: `Settings.Global` `settings_enable_monitor_phantom_procs`(0/1/null)와, root가 있으면 `device_config get activity_manager max_phantom_processes`(+ 미설정 시 `dumpsys activity settings | grep max_phantom_processes`). 둘 중 하나라도 해제(0 또는 2147483647/32 초과)면 "제한 해제됨", 아무것도 읽지 못하면 정직하게 "확인 필요".
  - 전환 3단계: ① `WRITE_SECURE_SETTINGS`가 있으면 `Settings.Global.putInt()`로 즉시 쓰고 **다시 읽어 검증** ② 없으면 `su -c`로 `settings put global … <0|1>` + `device_config put/delete activity_manager max_phantom_processes`, 각 명령 **8초 타임아웃**, 거부·타임아웃·실행 실패를 `PhantomProcess.classify`로 구분해 안내 ③ 둘 다 없으면 아무것도 바꾸지 않고 "권한 필요 (ADB 또는 Root)" 안내 + 1탭 복사 ADB 명령. 타일을 누르면 같은 안내를 여는 앱 화면이 열립니다.
  - `su`는 항상 백그라운드 스레드(타일은 전용 스레드)에서 실행해 UI 스레드를 붙잡지 않습니다. 변경 후 `TileService.requestListeningState()`로 타일을 즉시 새로 읽게 합니다.
  - **[보호 · 타일]** 탭: ① PHANTOM PROCESS — 지금 상태(상태 pill + 설명, `settings_enable_monitor_phantom_procs`·`device_config max_phantom_processes`·전환 방법 상세) ② ONE-TAP — 큰 전환 버튼 + 성공/실패 안내 + iDroid 팁 ③ ADB / ROOT — 두 권한 pill + 권한 부여 명령·직접 해제/제한 명령 + 복사 버튼 ④ QUICK SETTINGS — 타일 추가 4단계 안내.
- **중국롬 "알림 안 죽게 지키기" 원탭 점검기** (`TrackerApps`, `TrackingStore`, `AppCatalog`, `AppStatus`, `SettingsJumps`):
  - 추적 앱 목록(SharedPreferences `ui` / `tracked_apps`, 줄바꿈 직렬화): 첫 실행엔 설치된 기본 추천만 시드 — `com.kakao.talk`, `com.sampleapp`(배달의민족), `com.google.android.gm`, `dev.warage.padcts`, `dev.warage.nextstop`, `dev.warage.padlink`, `dev.idroid.panel`. 앱 이름·패키지 **검색으로 임의 앱 추가**, 삭제, 기본 추천 다시 넣기.
  - 실제로 읽는 값: **배터리 최적화 제외**(`PowerManager.isIgnoringBatteryOptimizations`)와 **알림 상태**(`AppOpsManager.checkOpNoThrow("android:post_notification")` → 허용/차단/확인 필요).
  - 1탭 바로가기: 배터리 목록(`IGNORE_BATTERY_OPTIMIZATION_SETTINGS`), ColorOS/OPlus **자동 시작 후보 10개**(최신 패키지부터, 실패 시 토스트와 함께 앱 정보로 폴백), 알림 설정(`APP_NOTIFICATION_SETTINGS` + 패키지·UID extras), 앱 정보(`APPLICATION_DETAILS_SETTINGS`). 모든 계획은 항상 앱 정보 폴백으로 끝나며 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`는 절대 쓰지 않습니다.
  - ColorOS 내부 값(자동 시작·최근 앱 잠금·빠른 동결)은 읽을 수 없어 지어내지 않고 **바로가기 / 수동 확인**으로만 표시합니다. **최근 앱 잠금(자물쇠)** 방법과 **빠른 동결(`com.oplus.athena`)** 끄기/되돌리기 명령을 복사용으로 제공하며 자동 실행하지 않습니다.
- **PadFont/PadCTS v1.2.2와 같은 앱 틀**:
  - 순수 뉴트럴 단색 배경만 — 라이트 `#F5F6F8` / 다크 `#0E1014` (`AmbientBackground`, `op_background`도 동일). 색깔 그라데이션·광원 오브 없음.
  - 3탭 Liquid Glass 하단 도크: **보호 · 타일** / **알림 점검** / **설정 · 가이드**.
  - 투명도 슬라이더 2개 분리: 하단 바 `dock_glass_pct`(기본 35%) / 카드 `card_glass_pct`(기본 20%), 100%에서 진짜 맑은 유리(`clipOutPath` 바깥 그림자, 블러 소멸). **모든 다이얼로그/팝업은 불투명 고정(`DIALOG_PERCENT = 0`)**.
  - 테마 자동(시스템)/라이트/다크, 언어 6개(ko/en/zh/ja/ru/th, 그 외 English), 263개 키(자리표시자 6개 언어 일치).
  - **앱 아이콘 5종**(`activity-alias`: LauncherClassic/Mono/White/Tile/Bell — 클래식 가드·모노 다크·미니멀 화이트·퀵 타일·알림 가드), 앱 안 상단 로고 즉시 연동, 선택 타일은 동일 그리드 + 선택 링·체크 배지.
  - **앱 내 업데이트**: 실행 시 팝업 ON/OFF, 일일 자동 확인, 수동 확인, `WaraGe/PadGuard` Releases API → 403 시 `github.com/releases/latest` 302 폴백, APK + `.sha256`/digest SHA-256 검증, 설치 전 서명·버전 호환 검사, 재생성 화면 이어받기(`SingleFlight`).
  - 섹션 분리: 탭마다 카드가 한 가지 일만 하고 카드마다 고유 섹션 머리글을 붙였습니다. 버튼 50dp·토널 버튼 48dp·아이콘 버튼 48dp·검색 필드 50dp·검색 결과 행 56dp.
- **권한 정확히 3개**: `INTERNET`, `REQUEST_INSTALL_PACKAGES`, `WRITE_SECURE_SETTINGS`(ADB 선택). `POST_NOTIFICATIONS`·`FOREGROUND_SERVICE`·`READ_LOGS`·`QUERY_ALL_PACKAGES`·`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`·저장소·접근성 없음. 앱 목록은 `<queries>`의 MAIN/LAUNCHER와 명시 패키지로만 조회.
- **테스트**: `sh tests/run-tests.sh` 전체 통과 — `PhantomProcessTest` 185 · `TrackerTest` 238 · `LangTest` 6,894 · `UiModelTest` 1,072 · `AppUpdaterTest` 211 · `SliderTouchTest` 49 — 합계 **8,649체크**.
- 버전: `v0.0.1` (`versionName="0.0.1"`, `versionCode="1"`) · UA `PadGuard/0.0.1` · 서명: 새 전용 키 `612dfbf9…f32948c` v3-only.
- 파일: `PadGuard-0.0.1.apk` 389,019 bytes · SHA-256 `46597a5a9871a79828c7b2d6ff5ecde0a943d8e2487250cd4f618275203b3e0c`.
- 릴리스 노트: [docs/releases/v0.0.1.md](docs/releases/v0.0.1.md)
