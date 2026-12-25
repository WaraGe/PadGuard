# PadGuard 변경 이력 (CHANGELOG)

PadGuard의 버전별 전체 변경점입니다. 최신 릴리스 요약과 다운로드는 [README.md](README.md) · [GitHub Releases](https://github.com/WaraGe/PadGuard/releases)를 참고하세요.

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
