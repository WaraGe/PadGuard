#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Builds PadGuard with only the Android SDK command-line tools (aapt2, javac, d8, zipalign).
# No Gradle. JDK 17 + Android SDK 35 build-tools 35.0.0.
# libs/*.jar — optional Shizuku API 13.0.0 (MIT) client, merged into classes.dex.
# Output: padguard-unsigned.apk
set -euo pipefail

sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}"
tools="$sdk/build-tools/35.0.0"
jar="$sdk/platforms/android-35/android.jar"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes" "$work/dex" "$work/gen"

libs_cp=$(printf '%s:' libs/*.jar)

"$tools/aapt2" compile --dir res -o "$work/res.zip"
"$tools/aapt2" link -I "$jar" --java "$work/gen" --manifest AndroidManifest.xml -A assets -o "$work/base.apk" "$work/res.zip"

find src -name '*.java' > "$work/sources.txt"
find "$work/gen" -name '*.java' >> "$work/sources.txt"
javac -encoding UTF-8 --release 8 -cp "$jar:${libs_cp%:}" -d "$work/classes" @"$work/sources.txt"

"$tools/d8" --min-api 28 --lib "$jar" --output "$work/dex" $(find "$work/classes" -name '*.class') libs/*.jar

python3 - "$work/base.apk" "$work/dex/classes.dex" <<'PY'
import sys, zipfile
apk, dex = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk, 'a', zipfile.ZIP_DEFLATED) as z:
    z.write(dex, 'classes.dex')
PY

"$tools/zipalign" -f 4 "$work/base.apk" padguard-unsigned.apk
"$tools/aapt" dump badging padguard-unsigned.apk | head -c 1400 || true
echo
ls -l padguard-unsigned.apk
