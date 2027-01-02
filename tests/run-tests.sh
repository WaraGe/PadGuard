#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-only
# Runs PadGuard's desktop JVM tests: pure-Java core (PhantomProcess, TrackerApps/SettingsJumps,
# Lang, AppUpdater/InstallCheck, UI model invariants, slider touch) — no Android device needed.
set -eu

ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"
JAVAC=${JAVAC:-javac}
JAVA=${JAVA:-java}

echo "== Compiling pure-Java core =="
rm -rf build/test-classes
mkdir -p build/test-classes
"$JAVAC" -encoding UTF-8 --release 8 -d build/test-classes \
  src/dev/warage/padguard/Lang.java \
  src/dev/warage/padguard/Tabs.java \
  src/dev/warage/padguard/IconChoice.java \
  src/dev/warage/padguard/GuideLinks.java \
  src/dev/warage/padguard/Readiness.java \
  src/dev/warage/padguard/PhantomProcess.java \
  src/dev/warage/padguard/GuardHistory.java \
  src/dev/warage/padguard/TrackerApps.java \
  src/dev/warage/padguard/TrackerBackup.java \
  src/dev/warage/padguard/BackupStamp.java \
  src/dev/warage/padguard/BackupFile.java \
  src/dev/warage/padguard/AppFacts.java \
  src/dev/warage/padguard/CheckStamp.java \
  src/dev/warage/padguard/BatteryWhitelist.java \
  src/dev/warage/padguard/SettingsJumps.java \
  src/dev/warage/padguard/ThemeMode.java \
  src/dev/warage/padguard/GlassLevel.java \
  src/dev/warage/padguard/GlassSliderGesture.java \
  src/dev/warage/padguard/NarrowLayout.java \
  src/dev/warage/padguard/UiMetrics.java \
  src/dev/warage/padguard/UiTokens.java \
  src/dev/warage/padguard/TabBarMath.java \
  src/dev/warage/padguard/SingleFlight.java \
  src/dev/warage/padguard/DeferredRecreate.java \
  src/dev/warage/padguard/Diagnostic.java \
  src/dev/warage/padguard/NumberField.java \
  src/dev/warage/padguard/QuickAction.java \
  src/dev/warage/padguard/RootRunner.java \
  src/dev/warage/padguard/AppUpdater.java \
  src/dev/warage/padguard/UpdateProgress.java \
  src/dev/warage/padguard/DockMotion.java \
  src/dev/warage/padguard/SettingsGroups.java \
  src/dev/warage/padguard/InstallCheck.java \
  src/dev/warage/padguard/ServiceDoctor.java \
  src/dev/warage/padguard/AdbDoctor.java \
  src/dev/warage/padguard/OemGuide.java \
  src/dev/warage/padguard/RomGuide.java \
  src/dev/warage/padguard/Glossary.java \
  src/dev/warage/padguard/AlertCompare.java \
  src/dev/warage/padguard/DozeTest.java \
  src/dev/warage/padguard/ColorOsState.java \
  src/dev/warage/padguard/ProtectionScore.java \
  src/dev/warage/padguard/ScoreReading.java \
  src/dev/warage/padguard/ScoreHistory.java \
  src/dev/warage/padguard/ScoreTrend.java \
  src/dev/warage/padguard/UpdateHistory.java \
  src/dev/warage/padguard/UpdateStorage.java \
  src/dev/warage/padguard/DownloadHistory.java \
  src/dev/warage/padguard/AccordionPrefs.java \
  src/dev/warage/padguard/UpdateCheck.java \
  tests/dev/warage/padguard/PhantomProcessTest.java \
  tests/dev/warage/padguard/TrackerTest.java \
  tests/dev/warage/padguard/LangTest.java \
  tests/dev/warage/padguard/AlertCompareTest.java \
  tests/dev/warage/padguard/ProtectionScoreTest.java \
  tests/dev/warage/padguard/UiModelTest.java \
  tests/dev/warage/padguard/AppUpdaterTest.java \
  tests/dev/warage/padguard/SliderTouchTest.java \
  tests/dev/warage/padguard/RootRunnerTest.java

echo "== Running JVM unit tests =="
"$JAVA" -cp build/test-classes dev.warage.padguard.PhantomProcessTest
"$JAVA" -cp build/test-classes dev.warage.padguard.TrackerTest
"$JAVA" -cp build/test-classes dev.warage.padguard.LangTest
"$JAVA" -cp build/test-classes dev.warage.padguard.AlertCompareTest
"$JAVA" -cp build/test-classes dev.warage.padguard.ProtectionScoreTest
"$JAVA" -cp build/test-classes dev.warage.padguard.UiModelTest
"$JAVA" -cp build/test-classes dev.warage.padguard.AppUpdaterTest
"$JAVA" -cp build/test-classes dev.warage.padguard.SliderTouchTest
"$JAVA" -cp build/test-classes dev.warage.padguard.RootRunnerTest

echo ""
echo "ALL TESTS PASSED"
