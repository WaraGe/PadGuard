<div align="center">

# PadGuard

한국어 | [English](README.en.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [Русский](README.ru.md) | [ไทย](README.th.md)

**OPPO Pad Mini · OPD2515 · ColorOS 17**　[최신 배포 APK](https://github.com/WaraGe/PadGuard/releases/latest) · [변경 이력](CHANGELOG.md) · [v1.0.0 릴리스 노트](docs/releases/v1.0.0.md)

PadGuard는 OPPO Pad Mini에서 자식 프로세스 제한을 전환하고, 알림이 늦게 오는 앱의 배터리·자동 시작 설정을 점검합니다.

<div align="left">

- **보호 · 타일**에서 여러 프로세스가 필요한 앱을 쓸 때 제한을 풀고, 사용 후 다시 켤 수 있습니다.
- **알림 점검**에서 앱을 등록하고 배터리 최적화, 알림 권한과 자동 시작 설정을 확인합니다. 자동 시작과 최근 앱 잠금은 직접 확인해야 합니다.
- **Service Doctor**에서 조치가 필요한 항목을 필터링하고 PC용 ADB 명령을 모아 볼 수 있습니다. 실행 전 대상 앱과 변경할 설정을 확인하세요.
- **절전 설정 전후 알림 도착 비교** 카드(`AlertCompare` · `buildAlertCompareCard`)에서 추적 앱마다 변경 전 / 변경 후 결과를 **미측정 · 도착 · 지연 · 미도착**으로 기록합니다. 공유 요약(`AlertCompare.shareSummary`)은 줄바꿈·유니코드 공백·대소문자·접두 비밀 키까지 가려요.
- **ColorOS 숨은 푸시 차단 점검**(`AdbDoctor.colorosScript` · `adb_coloros_label` · `adb_coloros_copy`)에서 잠자기 최적화(`deepsleep_switch_state`)와 중지 상태를 푸는 `cmd package unstop` 명령을 복사합니다. 32 KB 경계(`MAX_ENCODED_CHARS`)와 `DozeTest` 종료 확인을 심층 감사했고, 테스트 `AlertCompareTest` · `v022Features` · `v022Audit`는 `run-tests.sh`로 실행합니다.

</div>

**v1.0.0** · 최종 안정화 메이저 릴리스 — 버그 감사 5건(서명 키 회전 계보 설치 요약 '일치' 표시 `InstallCheck.signerCompatState` · 진단 보고서 4,000자 접기 순서 `UpdateHistory.diagnosticsWithRecords` · `DownloadHistory.reportBullets`/`reportHeading` · `.part` 6시간 경계 통일 `AppUpdater.isOrphanPartStale` · 상한 초과 저장 기록 줄 중간 잘림 차단 `ScoreHistory.decode`/`ScoreReading.decode`) · 6개 언어/README 정리 (`v100Features` · `v100Audit` · `v100ReleaseDocs` · `v100Progress` · `v100Live`) | **1303키** · PadGuard-1.0.0.apk 806,884 bytes (806.88 KB · 0.81 MB · SHA-256 `3295f2f8873588bdaf46dc26fb958643e74f8fef47f0f7f124eb8e21eb8e4bc4`) · 99,217체크 (`sh tests/run-tests.sh`) · docs/releases/v1.0.0.md · versionName 1.0.0 · versionCode 59 · `LIVE_LOCATION_100`.  v0.3.17 유지: PadGuard-0.3.17.apk · docs/releases/v0.3.17.md · versionName 0.3.17 · versionCode 58.
**v0.3.17** · 차단된 대기 APK 업데이트 팝업 `[파일 지우기]` 바로가기(확인 창 연결 · `popupBlock` · `popupBlocked`) · 설치 상태 캐시 수명주기(`InstallCheck.installedStamp` · `installedStateStale` · `noteInstalledState` · `refreshInstalledState`) · 차단 사유 문장 통합(`DownloadHistory.pendingBlockReason` · `pendingBlockReasonText`) · 진단 보고서 차단 사유·저장 공간 잔존 요약(`update_diag_pending_block` · `update_diag_storage`) · 심층 감사(대기 파일 자신의 차단 판정 · 카드 중복 안내 제거 · 빈 슬롯 삭제 토스트 · 설치 상태 캐시 무효화 · 원시 키 폴백) (`v0317Features` · `v0317Audit` · `v0317ReleaseDocs` · `v0317Progress` · `v0317Live`) | **1298키** · PadGuard-0.3.17.apk 806,884 bytes (806.88 KB · 0.81 MB · SHA-256 `835bc5835c10f526b1f74b200d582b873cb88d0ec69326d6da1f0c070be61f57`) · 98,768체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.17.md · versionName 0.3.17 · versionCode 58 · `LIVE_LOCATION_0317`. v0.3.16 유지: PadGuard-0.3.16.apk · docs/releases/v0.3.16.md · versionName 0.3.16 · versionCode 57.
**v0.3.16** · 차단된 대기 APK 카드 — `[설치할 수 없어요]` 비활성·`[파일 지우기]` 안내(`InstallCheck.pendingBlock` · `isBlocked` · `installBlockedBody` · `update_install_blocked_btn` · `update_pending_delete_hint` · `update_pending_install_btn`) · 분류 칩·`[기록 요약]` 바로가기 포커스 복귀·TalkBack 설명 보강(`pendingChipFocusTag` · `focusChipView` · `update_summary_shortcut_a11y`) · 저장 공간 정리 안내(`UpdateStorage` · `spaceLine` · `cleanButtonA11y` · `cleanToast` · `cleanStaleUpdateFiles` — 오래된 `.idsig`/`.part` 십진 `KB`/`MB`, NOFOLLOW 원탭 정리) · 요약 줄 나눔 최적화(`summaryCountsLine` — 10건 요약 26줄 → 22줄) · 심층 감사(빈 `[]` 저장값 `[되돌리기]` 복원 · 대기 APK 우선 설치 · `installCompatibility` 캐시 · 바로가기 필터 가드) (`v0316Features` · `v0316Audit` · `v0316ReleaseDocs` · `v0316Progress` · `v0316Live`) | **1291키** · PadGuard-0.3.16.apk 802,788 bytes (802.79 KB · 0.80 MB · SHA-256 `b92ea9fbcf7eb12f535c06b2558212625e97d6a9389a11418b894510450937ad`) · 98,093체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.16.md · versionName 0.3.16 · versionCode 57 · `LIVE_LOCATION_0316`. v0.3.15 유지: PadGuard-0.3.15.apk · docs/releases/v0.3.15.md · versionName 0.3.15 · versionCode 56.
**v0.3.15** · TLS(보안 연결) 전용 분류 칩·건수 분리 · `[기록 요약]` 확인·다운로드 실패 분류 바로가기 공용 배분 · 다운로드 필터 바로가기와 요약 분류 줄 정리 · 분류 칩 다시 탭 시 `전체` 해제 · 대기 APK 호환성 사전 안내(minSdk·versionCode)와 상세·팝업 정보 줄 · 심층 감사 (`FILTER_TLS` · `update_dl_class_tls` · `update_next_tls` · `update_dl_next_tls` · `SummaryShortcut` · `summaryFilterShortcuts` · `DownloadHistory.filterShortcutLabel` · `visibleClassFilters` · `summaryCategoryLine` · `update_summary_dl_shortcut` · `update_summary_dl_classes` · `toggleClassFilter` · `isClassFilter` · `pendingMetaLine` · `pendingMetaInfoLine` · `pendingCompatNotice` · `update_pending_meta_line` · `update_pending_warn_minsdk` · `update_pending_warn_same` · `detailMessage` 9인자 · `installedVersionCode` · `v0315Features` · `v0315Audit` · `v0315ReleaseDocs` · `v0315Progress` · `v0315Live`) | **1271키** · PadGuard-0.3.15.apk 794,596 bytes (794.60 KB · 0.79 MB · SHA-256 `35e79252e21bdd7e28747dcf45a1dec6d8f8668ffdccb6e4f8de53b1ff2eff30`) · 96,539체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.15.md · versionName 0.3.15 · versionCode 56 · `LIVE_LOCATION_0315`. v0.3.14 유지: PadGuard-0.3.14.apk · docs/releases/v0.3.14.md · versionName 0.3.14 · versionCode 55.
**v0.3.14** · [되돌리기] 확인 창의 화면 재생성 유지 · 확인 실패 `그 밖의 실패`(TLS·응답 형식·차단) 전용 다음 행동(`update_next_other`) · `[기록 요약]` 필터 상태 줄·확인 분류 바로가기(최대 2개 · 전체 ≤6버튼) · 다운로드 6건 이상 5건 기본 접힘 + `[자세히 보기]` · 필터 pref 시작 정리·이전 · 다이얼로그 상자 상한 바닥값(`dialogBoxCapPx`) · `[진단 공유]` `effectiveFilter` 정합 · 심층 감사(400자 상세 기준 다음 행동·제목·라벨 · 알 수 없는 다운로드 결과 창 제외 · `recordsSummary`) (`undoDialogKind` · `restoreUndoDialogAfterRecreate` · `canUndo` · `update_next_other` · `categoryNextActionKey` · `categoryNextAction` · `classifySource` · `filterShortcutLabel` · `summaryDialogBody` 4인자 · `filterStateLine` · `COLLAPSED_VISIBLE_RECORDS` · `MIN_COLLAPSE_RECORDS` · `visibleRecords` · `toggleLabel` · `toggleA11y` · `update_summary_check_shortcut` · `update_dl_history_toggle_a11y` · `open.update_dl_history` · `migrateStoredFilter` · `dialogBoxCapPx` · `effectiveFilter` · `v0314Features` · `v0314Audit` · `v0314ReleaseDocs` · `v0314Progress` · `v0314Live`) | **1258키** · PadGuard-0.3.14.apk 790,500 bytes (790.50 KB · 0.79 MB · SHA-256 `e5c2db2e597707d0214309eb02ec18ff3f70a224a0e15e9247a4bc15e4fd31a8`) · 95,020체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.14.md · versionName 0.3.14 · versionCode 55 · `LIVE_LOCATION_0314`. v0.3.13 유지: PadGuard-0.3.13.apk · docs/releases/v0.3.13.md · versionName 0.3.13 · versionCode 54.
**v0.3.13** · HTTP 5xx·4xx·차단 전용 다음 행동과 최신 실패 라벨 분류 이름 병기 · 확인 기록 실패 분류 필터 칩 5종(`HTTP 403` · `HTTP 5xx` · `시간 초과` · `오프라인` · `그 밖의 실패`) · `[진단 공유]` 셋째 줄·`[기록 요약]` 확인 실패 분류 줄 · 지운 기록 1회 `[되돌리기]` 확인 창 · 대기 APK `PendingMetaCache`+`InstallArchiveCache`(아카이브 1회 읽기 공유) · 회전/테마 캐시 키 점검 · 심층 감사(`sanitizeDetail` 400자 분류 · 요약 20줄 예산 · 정적 되돌리기 보관) (`update_dl_next_5xx` · `update_dl_next_4xx` · `update_dl_next_blocked` · `update_next_http_5xx` · `failureLabelWithClass` · `FILTER_HTTP_403` · `FILTER_HTTP_5XX` · `FILTER_TIMEOUT` · `FILTER_OFFLINE` · `FILTER_OTHER` · `visibleCategoryFilters` · `effectiveFilter` · `categoryCountsLine` · `diagShareCheckLine` · `update_diag_check_classes` · `update_summary_check_classes` · `update_hist_filter_class_desc` · `undoClearUpdateHistory` · `undoClearDownloadHistory` · `showUndoClearCheckDialog` · `showUndoClearDownloadDialog` · `clearUndoBody` · `undoDoneToast` · `update_undo_btn` · `PendingMetaCache` · `InstallArchiveCache` · `InstallArchive` · `readPendingArchive` · `PendingArchive` · `sanitizeDetail`)  · 테스트 `v0313Features` · `v0313Audit` · `v0313ReleaseDocs` · `v0313Progress` · `v0313Live` · **1250키** · PadGuard-0.3.13.apk 782,308 bytes (782.31 KB · 0.78 MB · SHA-256 `5e7392cc18c955551c21a3d028473af718c56e0b077af3c98dd72e4a717a62a5`) · 94,073체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.13.md · versionName 0.3.13 · versionCode 54 · `LIVE_LOCATION_0313`. v0.3.12 유지: PadGuard-0.3.12.apk · docs/releases/v0.3.12.md · versionName 0.3.12 · versionCode 53.
**v0.3.12** · 확인·다운로드 기록 최근 10건(`MAX_RECORDS` · `MAX_RAW_CHARS` 16,384 · drop-oldest 가드) + 다운로드 실패 분류 `HTTP 5xx` · `그 밖의 실패` 추가(모든 실패 1:1 `failureClassOf` · `FILTER_HTTP_5XX` · `FILTER_OTHER` · `effectiveFilter` 패리티) · 확인 기록 필터 재시작 유지(`update_history_filter` · `cleanCheckFilterPref` · `persistCheckFilter`) · `[기록 요약]` 성공률 추세 줄(`update_dl_trend` · `update_check_trend` · `update_trend_up`/`down`/`same`)과 확인·다운로드 기록 지우기 바로가기(`update_summary_clear_checks` · `update_summary_clear_downloads`, 확인 창) · `[진단 공유]` 머리말 분류별 건수·추세(`categoryCountsLine` · `diagShareDownloadLine` · `update_diag_dl_classes` · `update_dl_no_failures`) · 심층 감사 수정(`CHECK_HISTORY_LOCK` 확인 기록 지우기 경합 · 16,384자 drop-oldest · 확인 시각 정수 리터럴만 · 10건 창 통일 · 알 수 없는 결과 코드 건너뜀 · 빈 기록 필터 유지) · 테스트 `v0312Features` · `v0312Audit` · `v0312ReleaseDocs` · `v0312Progress` · `v0312Live` · **1229키** · PadGuard-0.3.12.apk 774,116 bytes (774.12 KB · 0.77 MB · SHA-256 `8d421998ae2300e81bcf2ff914c06848bd34abd424a530188cd388ba5bcbdc64`) · 92,390체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.12.md · versionName 0.3.12 · versionCode 53 · `LIVE_LOCATION_0312`. v0.3.11 유지: PadGuard-0.3.11.apk · docs/releases/v0.3.11.md · versionName 0.3.11 · versionCode 52.
**v0.3.11** · 다운로드 실패 분류별 필터 칩 `HTTP 403` · `시간 초과` · `체크섬` · `체크섬 파일 손상` · `저장 공간 부족` + 최근 실패에만 `[다시 다운로드]`(`DownloadHistory.failureClassOf` · `visibleFilters` · `effectiveFilter` · `filteredTitle` · `countsLine` · `isNewestFailure` · `Views.filterChip`) · 다운로드 필터 선택 재시작 유지(`download_history_filter` · `sanitizeStoredFilter` · `cleanDownloadFilterPref`) · 최근 4초 구간 남은 시간(`UpdateProgress.EtaWindow` · `etaSeconds`) · 대기 APK 서명 키 캐시(`SignerCache`) + 성공 상세 서명 키 줄(`signerLine` · `update_dl_signer_line`) · 통합 `[기록 요약]` 다이얼로그(`summaryDialogBody` · `showUpdateSummaryDialog`) · 심층 감사(멈춤 반영 ETA · 건수 줄 40자 캡 · SHA 앞부분 비교) · 테스트 `v0311Features` · `v0311Audit` · `v0311ReleaseDocs` · `v0311Progress` · `v0311Live` · **1213키** · PadGuard-0.3.11.apk 770,020 bytes (770.02 KB · 0.77 MB · SHA-256 `15c9fa3d17509432562b907d3cc08648c9e3bdea15de8780a2516486be564c7b`) · 90,898체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.11.md · versionName 0.3.11 · versionCode 52 · `LIVE_LOCATION_0311`. v0.3.10 유지: PadGuard-0.3.10.apk · docs/releases/v0.3.10.md · versionName 0.3.10 · versionCode 51.
**v0.3.10** · 평균 속도 남은 시간 `내려받는 중 45% · 630 KB / 1.39 MB · 남은 시간 약 2초` + chunked 십진 수신 크기(`UpdateProgress.etaSeconds` · `etaText` · `progressBody` · `updateDownloadStartNanos` · `update_download_eta`) · `.sha256` 자산 손상 원인 세분화 `체크섬 파일 손상 · 원인: 65자 해시`(`AppUpdater.parseSha256Asset` · `ShaAsset` · `sha-asset` · `update_reason_sha_asset`) · 대기 APK 요약 줄 + `[파일 지우기]`(NOFOLLOW · 다운로드 중 거부 · 확인 창) + 성공 기록 상세 다이얼로그(`DownloadHistory.pendingSummary` · `detailOpenable` · `deletePendingFile` · `confirmDeletePendingApk`) · 다운로드 기록 전체·성공·실패 필터 칩 + 기록만 `[공유]`(`chipLabel` · `shareBody`) · 심층 감사(빈 시각 TalkBack 구분점 · `at` 정수 리터럴 · NOFOLLOW SHA-256 캐시·검증 다이제스트 저장) · 테스트 `v0310Features` · `v0310Audit` · `v0310ReleaseDocs` · `v0310Progress` · `v0310Live` · **1184키** · PadGuard-0.3.10.apk 757,732 bytes (757.73 KB · 0.76 MB · SHA-256 `35d304f6384ef7fed97d85fae8539af4039925ae5f284091f25d94c96e1fcb9b`) · 88,659체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.10.md · versionName 0.3.10 · versionCode 51 · `LIVE_LOCATION_0310`. v0.3.9 유지: PadGuard-0.3.9.apk · docs/releases/v0.3.9.md · versionName 0.3.9 · versionCode 50.
**v0.3.9** · 실패 상세 `[복사]` + 실패 줄 길게 눌러 복사 + 긴 사유 캡 `ScrollView`(`Views.detailRow` 5인자 · `Views.cappedScroll` · `DownloadHistory.detailRowA11y` · `copyDownloadDetail`, 정직한 성공/빈값/실패 토스트) · 업데이트 카드 기록 영역 압축 — 확인·다운로드 기록이 둘 다 3건 이상이면 `확인 5건(성공률 60%) · 다운로드 3건(성공률 33%)` 한 줄 + `[기록 펼치기]`/`[기록 접기]`(`UpdateHistory.recordsCompressible` · `recordsSummary` · `recordsToggleLabel` · `recordsToggleA11y` · `open.update_records` · `AccordionPrefs` `update_records`) · 교차 패치(다운로드 통계 한 줄 `DownloadHistory.statsLine` · 진단 `다운로드 통계:` · 체크섬 실패 `SHA 기대 01234567… · 실제 fedcba98…` 앞 8자 · 실패 기록 16 hex `shaWant`/`shaGot` · `UPDATE_CANCEL_LOCK` · `op_ic_help` 원형 ⓘ · 아코디언 헤더 48 dp · 실제 GitHub 302 `Location` 통과 — PadCTS v1.3.16 · PadFont v1.3.14 · PayCal v0.6.1) · 심층 감사(첫 진행 콜백 64 KB 스로틀 누락 = v0.3.6 진행 테스트 간헐 플레이크 원인 수정 · 취소–완료 경합 · `space` 실패 제목 분류 · ScrollView 0 높이 폴백) · 테스트 `v039Features` · `v039Audit` · `v039ReleaseDocs` · `v039Progress` · `v039Live` · **1145키** · PadGuard-0.3.9.apk 749,540 bytes (749.54 KB · 0.75 MB · SHA-256 `08a17368523b3d607db54aa1b015cba16dbf917b5863a37cf616ea40fa5777f0`) · 85,879체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.9.md · versionName 0.3.9 · versionCode 50 · `LIVE_LOCATION_039`. v0.3.8 유지: PadGuard-0.3.8.apk · docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49.
**v0.3.8** · 다운로드 기록 실패 줄 상세 다이얼로그 + [다시 다운로드] + 단조 시계 소요 `ms`(`DownloadHistory.detailMessage` · `detailA11y` · `detailTitle` · `isFailure` · `retryable` · `nextAction` · `elapsedMs` · `update_dl_detail_title_fail` · `update_dl_retry_btn` · `update_dl_next_verify` · `update_dl_next_space`, 실패 줄 48 dp 터치 행, 최대 200자 토큰 마스킹 사유, 성공 기록 포함 JSON `"ms"` · 진단 보고서 반영) · TalkBack 진행 라이브 안내(`ACCESSIBILITY_LIVE_REGION_POLITE` · `updateAnnounceBucket` · `downloadAnnounceBucket` · `UpdateProgress.announceBucket` 10% / 1 MB 버킷, 재시도·검증·취소 강제 낭독) · 재시도 막대 0% / 불확정 초기화 · 교차 패치(`CANCEL_TOO_LATE` · `cancelOutcome` · `update_download_cancel_late` 늦은 취소 안내, 오래된 워커 `finally` 소유 스레드 가드, 단일 `finishedAt`) · 심층 감사 · 테스트 `v038Features` · `v038Audit` · `v038ReleaseDocs` · `v038Progress` · `v038Live` · **1127키** · PadGuard-0.3.8.apk 741,348 bytes (741.35 KB · 0.74 MB · SHA-256 `d3735613d13eea83903b4264ee434d04c0bb1b2a2f804424014f249bffc4b992`) · 84,509체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.8.md · versionName 0.3.8 · versionCode 49 · `LIVE_LOCATION_038`. v0.3.7 유지: PadGuard-0.3.7.apk · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48.
**v0.3.7** · 가져오기 미리보기 앱별 점수 변화 요약 — `기존 62 → 새 87 (+25)` 한 줄(`AppMergePreview.scoreChangeLine` · `lastScore` · `mergedScore` · `deltaText` · `protect_history_import_app_score` · `protect_history_import_app_score_new`, 새 앱은 `새 87 (첫 기록)`) · 접힌 확인 기록 숨은 건수 안내(`hiddenCount` · `hiddenCaption` — `아래 4건 더 있음` `update_history_hidden_more`, 토글 TalkBack `update_history_toggle_a11y_hidden` — `확인 기록 5건, 아래 4건 더 있음, 자세히 보기`) · 교차 패치(가로 진행 막대 `UpdateProgress.barState` · `BAR_INDETERMINATE` · `BAR_HIDDEN` · 단색 `Views.SolidBar`(`UPDATE_BAR_DP = 8`, 0% 그라데이션, 취소 시 숨김) · 다운로드 기록 3건 `DownloadHistory`(`update_download_history` · `recordDownloadOutcome` · `DOWNLOAD_HISTORY_LOCK` · `update_dl_history_title` · 자체 [기록 비우기] 확인 다이얼로그로 20개) · 진단 보고서 블록 `DownloadHistory.reportLines` · `Authorization: Bearer ghp_…` 이중 마스킹 `Bearer ***` 정규화 — PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11) · 심층 감사 · 테스트 `v037Features` · `v037Audit` · `v037ReleaseDocs` · `v037Progress` · `v037Live` · **1112키** · PadGuard-0.3.7.apk 737,252 bytes (737.25 KB · 0.74 MB · SHA-256 `36e370200879b84c1a6801957195bcec2f3944205c08375f15146e70fe58ff04`) · 83,257체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.7.md · versionName 0.3.7 · versionCode 48 · `LIVE_LOCATION_037`. v0.3.6 유지: PadGuard-0.3.6.apk · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47.
**v0.3.6** · 확인 기록 접기/펼치기 — 보이는 기록이 3건 이상이면 최신 1건 + [자세히 보기]/[접기](`UpdateHistory.collapsible` · `visibleRecords` · `toggleLabel` · `toggleA11y`, 상태 `open.update_history` · `AccordionPrefs` 화이트리스트·고아 정리, 빈 기록 렌더 필터 보존) · 가져오기 전 앱별 병합 미리보기(`previewMerge` · `AppMergePreview` · `protect_history_import_app_row` 기존 N개 + 새 K개 → M개, 추적 목록 밖 앱 CheckBox 제외 `mergeExcluding`) · 교차 패치(십진 `UpdateProgress` 내려받는 중 45% · 630 KB / 1.39 MB · `shouldNotifyProgress` 64 KB·1% 스로틀 `PROGRESS_MIN_STEP_BYTES` · 불변 `DownloadProgress` 스냅샷 `updateProgressLine` · 취소 중 우선 `update_download_progress`/`update_download_retry_prefix` · `AUTH_HEADER` `{1,}` · `isSymlink` fail-closed — PadCTS v1.3.13 · NextStop v0.1.32 · PadFont v1.3.10) · 사용자 즉시 지시(아코디언 헤더 행 전체 터치 `chevron.setClickable(false)` · `arrow.setClickable(false)`, 물음표 → 둥근 ⓘ `op_ic_help` = `op_ic_info` 정보 벡터) · 심층 감사 · 테스트 `v036Features` · `v036Audit` · `v036ReleaseDocs` · `v036Progress` · **1094키** · PadGuard-0.3.6.apk 729,060 bytes (729.06 KB · 0.73 MB · SHA-256 `872a45c2170e02d0169ad93dea348cc0575d4365f397f511455306ed6e2adf0c`) · 81,756체크 (`sh tests/run-tests.sh`) · docs/releases/v0.3.6.md · versionName 0.3.6 · versionCode 47 · `LIVE_LOCATION_036`. v0.3.5 유지: PadGuard-0.3.5.apk · docs/releases/v0.3.5.md · versionName 0.3.5 · versionCode 46. **v0.3.5** · 확인 기록 실패 줄 상세 다이얼로그 — 실패한 줄만 48dp 터치 행(`Views.detailRow` · TalkBack `detailA11y` `탭하여 오류 사유를 자세히 봅니다`)으로 바꿔 누르면 토큰 마스킹된 정제 사유 전문(최대 400자 `MAX_DETAIL_CHARS` · `sanitizeDetail`)·소요 ms·분류(`detailTitle` · `update_detail_title_fail`)·다음 행동을 한 화면(`detailMessage`)에서 보고 [복사]하는 불투명 유리 다이얼로그(19번째 다이얼로그, 새 권한·리시버 0) · 교차 패치(다운로드 재시도 `다시 시도 1/2` 안내 `update_download_retry` + `[다운로드 취소]` `update_download_cancel_btn` — `Thread.interrupt()`, `.part` 일반 파일만 삭제, 워커 `finally`에서 `Thread.interrupted()` 초기화, 워커 시작 전 취소 기억, 취소 안내 `update_download_canceled` · 저장 공간 안내 `update_download_space` · `RetryListener` · `onRetry` · `isInterruptError` · `UpdateHistory.maskTokens` 멱등 토큰 마스킹(정제→마스킹→자르기, `MAX_RAW_CHARS = 8192`) · `시간 초과 (16초 예산)` `update_reason_timeout_budget` · `[진단 공유]` 제목 `update_diag_subject`(`PadGuard v0.3.5 진단`)·머리말 `update_diag_header`·`update_filter_state` 템플릿(`diagShareSubject` · `diagShareBody`)·폴백 `공유 앱이 없어 복사했습니다` `share_no_app_copied` — PadCTS v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29 · PadFont v1.3.9) · 심층 감사(토큰 노출 차단 · 8,192자 상한 · 인터럽트 플래그 실행기 오염 방지 · 워커 시작 전 취소 유실 수정) · 테스트 `v035Features` · `v035Audit` · `v035ReleaseDocs` · `v035Live` · **1076키** · 720,868 bytes (720.87 KB · 0.72 MB · SHA-256 `a4593b1f7f37014b1969f16b7c801e02b838a296a0a78e28b49e288614883835`) · 79,486체크 (`sh tests/run-tests.sh`). v0.3.4 유지 (PadGuard-0.3.4.apk · docs/releases/v0.3.4.md · versionName 0.3.4 · versionCode 45): 확인 기록 소요 시간(ms) — 단조 시계(`UpdateHistory.elapsedSince` · `elapsedText` · `update_hist_elapsed`, `UpdateHistory.MAX_ELAPSED_MS = 60000`)로 `성공 · 12-29 17:40 · 1,200 ms`처럼 표시(JSON 정수만 수용, `1.9` 거부) + `[진단 복사]`·`[진단 공유]`에 `확인 요약:` 줄(`historySummary` · `update_diag_summary`)과 기록별 소요 ms · 교차 패치(다운로드 재시도 최대 3회 `DOWNLOAD_MAX_TRIES = 3` · `downloadRetryPauseMs` 800/1,600 ms · `DOWNLOAD_TOTAL_MS = 180_000` 3분 예산 · `.part` 안전 정리(일반 파일만) · `isSpaceFailure` ENOSPC 즉시 중단 · `short read` 재시도 · 선언 `Content-Length` 64 MB 사전 거부 · `isRetryableDownloadError` · `openFollowingRedirects` 소켓 누수 방지 · `UpdateCheck` 시계 뺄셈 오버플로 방지 · `expired` 나노초 정확 판정 — PayCal v0.5.6 · NextStop v0.1.30 · PadRemote v0.1.28) · 심층 감사(Error(OOM) 뒤 `.part` 정리 · 일반 파일만 삭제 · JSON 정수 ms 경계) · 테스트 `v034Features` · `v034Audit` · `v034ReleaseDocs` · **1049키** · 712,676 bytes (712.68 KB · 0.71 MB · SHA-256 `50c0e7f95bf02118528b73474250b1c59ca319d9e52101f822b190850fbbef68`) · 77,186체크 (`sh tests/run-tests.sh`). v0.3.3 유지 (PadGuard-0.3.3.apk · docs/releases/v0.3.3.md · versionName 0.3.3 · versionCode 44): 확인 기록 최대 5건(`UpdateHistory.MAX_RECORDS = 5`) + 필터 칩 건수 배지(`UpdateHistory.count` · `chipLabel` — 전체 5 · 성공 3 · 실패 2, TalkBack 건수 포함) + 최근 성공률 한 줄(`UpdateHistory.summaryLine` · `update_hist_summary` — 최근 5건 중 성공 3건 (60%)) · 교차 패치(16초 확인 예산 `UpdateCheck` · `TOTAL_MS = 16000` · 홉별 남은 예산 · `hopTimeout` 오버플로 방지 · `reconcileSha` 불일치 거부 · 엄격 `.sha256` 뒷줄 스캔 · `httpStatus` 단어 경계 · HTTP 우선 분류 · `isHostOnlyOffline` — SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29) · 심층 감사(확인 결과 다시 읽을 때 과대 history pref 폐기 · 실행 거부된 확인 기록 누락 수정) · 테스트 `v033Features` · `v033Audit` · `v033ReleaseDocs` · **1042키** · 704,484 bytes (704.48 KB · 0.70 MB · SHA-256 `a7fc41a1cf5ec0c497a3a64a99cbca8b0e9dc9a0776181536f0b784dac9aa365`) · 76,359체크 (`sh tests/run-tests.sh`). v0.3.2 유지: PadGuard-0.3.2.apk (700,388 bytes · SHA-256 5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23 · 75,544 · 1036) · docs/releases/v0.3.2.md · versionName 0.3.2 · versionCode 43 · 업데이트 확인 기록 `전체 · 성공 · 실패` 필터 칩(`update_hist_filter_all` · `update_hist_filter_success` · `update_hist_filter_failure` · `update_hist_empty_failure` · `UpdateHistory.filter` — 기록 0건이면 숨김, 비우기 시 전체 초기화, 회전 유지) + 실패별 다음 행동 콜아웃(`update_next_offline` · `update_next_http_403` · `update_next_timeout`) + 원탭 [다시 확인](`update_hist_retry_btn` · `update_hist_retry_a11y`) · 교차 패치(`sha256Digest` 엄격 검증 · `MAX_JSON_DEPTH = 64` · `startCheck` prefs `RuntimeException` 가드 · `canonicalReleaseTag` · `UPDATE_CHECK.complete()` 정규 v<버전> 태그) · 심층 감사(실패 뒤 묵은 "최신 버전입니다" 제거 · 과대 history pref 폐기 · 손상 태그 무시) · 테스트 `v032Features` · `v032Audit` · `v032ReleaseDocs` · **1036키** · 700,388 bytes (700.39 KB · 0.70 MB · SHA-256 `5093281a9c2d86892d85668c957dfc45d9e192a7f93464c99cab99ee0933bb23`) · 75,544체크 (`sh tests/run-tests.sh`). v0.3.1 유지: PadGuard-0.3.1.apk (696,292 bytes · SHA-256 d16197b405ae7c7bf618927413fef778fc539d1935599bbd8a94763661764fa4 · 73,938체크 · 1016키) · docs/releases/v0.3.1.md · versionName 0.3.1 · versionCode 42 · `v031Features` · `v031Audit` · `v031ReleaseDocs` · `UpdateHistory` · `update_history_title` · `update_history_clear_btn` · `update_diag_copy_btn` · `update_diag_share_btn` · `update_reason_http_403` · `protect_history_range` · `maxScore` · `minScore` · `update_check_history` · `MAX_AT_MS` · `getAll()` · `recordUpdateCheckOutcome`. v0.3.0 유지: PadGuard-0.3.0.apk (684,004 bytes · SHA-256 e8cddef2772036f47eea6a8f3a51d9870a7befd9b5e41dfc1719a7aefa694d1a · 71,584체크 · 986키) · docs/releases/v0.3.0.md · versionName 0.3.0 · versionCode 41 · `v030Features` · `v030Audit` · `ScoreHistory.withinDays` · `notify_trend_caption` · `notify_trend_7` · `ScoreSparklineView` · `HEIGHT_DP = 24` · `update_install_summary` · `update_signer_match` · `update_sha_ok_caption` · `update_sha_apk` · `update_notes_version` · `releaseDownloadPath` · `isAllowedReleasesApiPath` · `shortSha`. v0.2.9 유지: `ScoreHistory.importJson` · `ScoreHistory.merge` · `protect_history_import_btn` · `REQ_HISTORY_IMPORT` · `ScoreTrend` · `ScoreTrendView` · `protect_history_graph_desc` · `notify_reserved_installed_line` · `newlyInstalledReserved` · `DOWNLOAD_URL_MAX` · `v029Features` · `v029Audit` · 952. 이전 기능 유지: `UiTokens.scaleAlpha` · `isAllowedCheckUrl` · `isAllowedTagLocation` · `Diagnostic.clean` · `NarrowLayout.contentLeftDp` · `trackedBatteryReadScript` · `colorosGmsPushReadScript` · `heartbeatLinkState` · `NumberField` · `numberControl` · `ProtectionScore` · `ColorOsState` · `google_restric_info` · `AlertCompare.withHeartbeat` · `heroStats` · `onAttachedToWindow` · `v024Features` · `v024Heartbeat` · `ProtectionScoreTest` · `LiquidGlassTabBar` · `TabBarMath` · `UiTokens` · `Views.hero` · `BottomHairline` · `v023UiOverhaul` · `v023Audit` · `AlertCompare.stored` · `trustedReleaseAssetUrl` · `AdbDoctor.colorosReadScript` · `AdbDoctor.colorosScript` · `deepsleep_switch_state` · `cmd package unstop` · `adb_coloros_label` · `adb_coloros_copy` · `AlertCompare.shareSummary` · `MAX_ENCODED_CHARS` · `DozeTest` · `AlertCompareTest` · `v022Features` · `v022Audit` · `run-tests.sh` · `v025Features` · `v025Audit` · ProtectionScore.lowScoreFirst · filterLowScore · actionPlan · protect_badge_desc · TrackerBackup.exportSelectionJson · SelectionPreview · classify · selected_preview_added · TabBarMath.isTapWithin · scaleRectInside · ACTION_POINTER_UP · gestureCancelled · isAllowedDownloadUrl · openAllowedDownload · tagFromLatestPageBody · v026Features · v026Audit · 886 · 843 · 908 · ScoreReading · ScoreHistory · protect_action_paste · protect_paste_applied · protect_history_trend · crossedBoundary · boundaryHapticDue · NumberField.Draft · restoreDraft · update_notes_summary · update_apk_size · update_pending_meta · summarizeLine · formatBytes · PendingMeta · isOfficialLink · hasUrlSafeChars · hasSafePath · v027Features · v027Audit · TrackerBackup.selectedPackages · notify_reserved_chip · ScoreHistory.exportJson · removeApp · protect_history_clear_app · notesCollapsible · notesFull · shortFingerprint · releasePageUrl · update_signer_fingerprint · downloadBytes · MAX_REDIRECT_HOPS · isAllowedReleasePageUrl · v028Features · v028Audit · 931.

> OPD2515와 ColorOS 17 실기기에서는 아직 검증하지 않았습니다. 기기에 따라 설정 화면과 타일 표시가 다를 수 있습니다.

## 설치하고 쓰는 방법

<div align="left">

1. [최신 릴리스](https://github.com/WaraGe/PadGuard/releases/latest)에서 `PadGuard-0.3.5.apk`를 받아 설치합니다. `.sha256`으로 무결성을 확인할 수 있습니다.
2. 앱을 열고 **[보호 · 타일]** 탭에서 원하는 방법 하나를 고릅니다.
   - **ADB 권한 (루트 불필요, 1회)**
     ```bash
     adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS
     ```
     또는 PC 없이 임시 루팅(Shark-en v2.6.1 + KernelSU v3.3.1)이 켜져 있으면 KernelSU에서 PadGuard의 `su` 요청을 허용합니다.
   - **ADB로 직접 켜고 끄기** (PadGuard 권한 없이도 됨)
     ```bash
     # 해제
     adb shell settings put global settings_enable_monitor_phantom_procs 0
     # 제한
     adb shell settings put global settings_enable_monitor_phantom_procs 1
     ```
     > ADB 모드에서는 이 값만 바꿔요. dumpsys의 max_phantom_processes=32는 그대로일 수 있으니 `adb shell settings get global settings_enable_monitor_phantom_procs`(0=해제)로 확인하고, dumpsys는 따옴표로 감싼 `adb shell "dumpsys activity settings | grep max_phantom_processes"`(Windows는 `| findstr max_phantom_processes`도 가능)로 확인하세요.
3. **빠른 설정 타일 추가**: 알림 패널을 내려 편집(연필) → **PadGuard 자식 프로세스 제한** 타일을 길게 눌러 위로 끌어다 놓습니다. 이제 패널에서 바로 켜고 끕니다.
4. **[알림 점검]** 탭에서 앱을 검색해 추가하고 **[배터리 설정] · [자동 시작] · [알림 설정]** 버튼으로 해당 화면을 열어 허용합니다. PC ADB로 한 번에 배터리 최적화 제외를 걸려면 목록 아래 **[N개 ADB 명령 복사]** 블록을 붙여넣어 실행하세요(Doze 화이트리스트 — `adb shell dumpsys deviceidle whitelist +<pkg>`).

</div>

> 임시 루팅은 완전 재부팅하면 풀립니다. PadGuard는 `su`가 있을 때만 `su` 경로를 쓰고, 없으면 ADB 권한 경로나 안내로 동작합니다.

## 타일 상태 읽기

| 타일 표시 | 뜻 |
|---|---|
| **제한 해제됨** (활성) | `settings_enable_monitor_phantom_procs = 0` 또는 `max_phantom_processes` 무제한 |
| **제한 켜짐** (비활성) | Android 기본값(앱당 자식 프로세스 32개 제한)이 켜져 있음 |
| **권한 필요** (비활성) | PadGuard가 아직 값을 바꿀 권한(ADB 또는 Root)을 못 받은 상태 |

<details>
<summary>제한 판정과 알림 점검 항목</summary>

<div align="left">

  - `Settings.Global` `settings_enable_monitor_phantom_procs` — Android 12L+ 개발자 옵션의 "자식 프로세스 제한 해제" 스위치가 쓰는 값 그대로입니다. (`0` = 해제, `1` 또는 미설정 = 제한)
  - `DeviceConfig` `activity_manager max_phantom_processes` — AOSP 기본 32, 무제한은 `2147483647`. 일부 중국롬은 위 설정 값이 `null`이고 이 값만 씁니다. 이 값 읽기/쓰기는 shell(ADB) 또는 `su`가 필요합니다.
  - 둘 중 하나라도 해제면 "제한 해제됨"으로 판정하고, 읽을 수 없는 값은 지어내지 않고 "확인 필요"로 표시합니다.

  1. **`WRITE_SECURE_SETTINGS`가 있으면** → `Settings.Global.putInt()`로 즉시 쓰고 **다시 읽어서 확인**합니다. 루트 불필요.
  2. **없고 `su`(임시 루팅)가 되면** → `settings put global settings_enable_monitor_phantom_procs <0|1>` + `device_config put/delete activity_manager max_phantom_processes`를 8초 타임아웃으로 실행하고 다시 읽어 확인합니다. 거부·타임아웃·실행 실패는 각각 다른 안내로 알려 줍니다.
  3. **둘 다 없으면** → 아무것도 바꾸지 않고 "권한 필요 (ADB 또는 Root)" 안내와 **1탭 복사 ADB 명령**을 보여 줍니다. 타일을 누르면 같은 안내를 여는 앱 화면이 열립니다.

</div>

| 항목 | PadGuard가 하는 일 |
|---|---|
| 배터리 최적화 제외 | `PowerManager.isIgnoringBatteryOptimizations(pkg)` — **실제 값**을 읽어 "제외됨 / 제한 있음" 표시 |
| 배터리 최적화 제외 일괄 ADB | 제외가 필요한 설치된 추적 앱마다 `adb shell dumpsys deviceidle whitelist +<pkg>` 한 줄을 복사 블록으로 제공하고, 이미 제외된 앱은 (-) 되돌리기 명령으로 전환해 복사(`BatteryWhitelist`, 복사 전용 — 자동 실행 없음) |
| 알림 상태 | `AppOpsManager.checkOpNoThrow("android:post_notification")` — 허용 / 차단 / **확인 필요**(읽을 수 없을 때) |
| 배터리 설정 | `IGNORE_BATTERY_OPTIMIZATION_SETTINGS` 목록 열기 → 실패 시 앱 정보 |
| 자동 시작 | ColorOS/OPlus 내부 화면 후보 10개를 최신 패키지부터 시도 → 모두 실패하면 앱 정보로 이동(안내 토스트) |
| 알림 설정 | `APP_NOTIFICATION_SETTINGS` (패키지·UID extras) → 실패 시 앱 정보 |
| 앱 정보 | `APPLICATION_DETAILS_SETTINGS` (`package:` URI) |
| 최근 앱 잠금 | 상태를 읽을 수 없으므로 **"수동 확인" 팁**으로만 안내 |
| 빠른 동결 (`com.oplus.athena`) | su가 있을 때 `pm list packages -d/-e`만 읽어 **활성 / 비활성화됨 / 미확인** (명령은 수동 복사) |

</details>

## 권한 (정확히 3개)

| 권한 | 쓰는 곳 |
|---|---|
| `INTERNET` | 앱 내 업데이트 확인·다운로드 (공식 GitHub Releases만) |
| `REQUEST_INSTALL_PACKAGES` | 다운로드한 업데이트 APK의 시스템 설치 화면 열기 |
| `WRITE_SECURE_SETTINGS` | (ADB로 한 번 허용, 선택) 루트 없이 `settings_enable_monitor_phantom_procs` 값을 바꿀 때만 사용. 허용하지 않으면 임시 루팅(`su`)으로 동작 |

<div align="left">

- 추가 권한 없음: `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `READ_LOGS`, `QUERY_ALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, 접근성, 저장소 권한 모두 없습니다.
- 앱 목록은 Android 11+ 패키지 가시성에 따라 **런처 아이콘이 있는 앱**과 아래 `<queries>`에 명시한 패키지만 조회합니다: `com.kakao.talk`, `com.sampleapp`, `com.google.android.gm`, `dev.warage.padcts`, `dev.warage.nextstop`, `dev.warage.padlink`, `dev.idroid.panel`, 그리고 자동 시작 화면 후보 패키지(`com.oplus.battery`, `com.oplus.safecenter`, `com.coloros.safecenter`, `com.oppo.safe`, `com.oneplus.security`, `com.coloros.oppoguardelf`).

</div>

기기별 확인 사항과 버전별 테스트 기록은 [이전 README 전문](https://github.com/WaraGe/PadGuard/blob/f93c78620f0b9d117cfe0808fbf0a85f308e96e5/README.md)을 참고하세요.

## 빌드와 테스트

<div align="left">

```bash
# JDK 17 + Android SDK 35 (build-tools 35.0.0), Gradle 없음
export ANDROID_HOME=/path/to/android-sdk
./build.sh                 # -> padguard-unsigned.apk (aapt2, javac, d8, zipalign)

# 데스크톱 JVM 테스트 (Android 기기 불필요)
sh tests/run-tests.sh      # ALL TESTS PASSED
```

</div>

<div align="left">

- 패키지 `dev.warage.padguard` · `versionName 0.3.12` · `versionCode 53` · minSdk 28 · targetSdk 35 · 순수 Java.
- 테스트에서는 프로세스 제한 판정, 명령 생성, 권한 거부와 시간 초과 처리, 타일 상태를 확인합니다.
- 테스트에는 프로세스 제한 판정, 명령 생성, ColorOS 푸시 점검 블록과 심층 감사 회귀(`AlertCompareTest` · `v022Features` · `v022Audit`)가 포함됩니다.
- 서명: APK Signature Scheme **v3-only** 전용 키(`/workspace/padguard-keystore`, 비공개).

</div>

## 파일

<div align="left">

- `docs/releases/v0.3.5.md` — 릴리스 노트 (크기·해시·서명 지문·검증 내역)
- `CHANGELOG.md` — 버전별 변경 이력
- `docs/icon.png` — 기본 아이콘 미리보기

</div>

## 라이선스

GPL-3.0-only. 자세한 내용은 [LICENSE](LICENSE) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)를 참고하세요.

</div>
