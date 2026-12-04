#!/usr/bin/env bash
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

version=${1:?Usage: scripts/build-tester-apk.sh VERSION OUTPUT_DIRECTORY}
destination=${2:?Usage: scripts/build-tester-apk.sh VERSION OUTPUT_DIRECTORY}
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK path}"
: "${TESTER_SIGNER_SHA256:?Set TESTER_SIGNER_SHA256 to the approved tester certificate digest}"

for file in debug.keystore app/google-services.json; do
  if [[ ! -s "$file" ]] || ! git check-ignore -q "$file"; then
    echo "Supply $file as ignored local configuration." >&2
    exit 1
  fi
done
if [[ -n "$(git status --porcelain)" ]]; then
  echo 'Build tester APKs from a clean, committed source tree.' >&2
  exit 1
fi

tools="$ANDROID_HOME/build-tools/36.0.0"
./gradlew --no-daemon --continue :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest
apk=app/build/outputs/apk/debug/app-debug.apk
badging=$("$tools/aapt" dump badging "$apk")
grep -Fq "package: name='com.aistudio.mycolorday.rkwpnm'" <<< "$badging"
grep -Fq "versionName='$version'" <<< "$badging"
grep -Fq "launchable-activity: name='com.example.MainActivity'" <<< "$badging"

resources=$("$tools/aapt2" dump resources "$apk")
for resource in google_app_id project_id google_api_key default_web_client_id; do
  grep -Eq "string/$resource([[:space:]]|$)" <<< "$resources"
done
signature=$("$tools/apksigner" verify --verbose --print-certs "$apk")
actual_signer=$(awk '/^Signer #1 certificate SHA-256 digest:/{print $NF}' <<< "$signature")
if [[ "$actual_signer" != "${TESTER_SIGNER_SHA256,,}" ]]; then
  echo "APK signer does not match the approved tester certificate." >&2
  exit 1
fi
"$tools/apksigner" verify app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

mkdir -p "$destination"
filename="Color-Day-$version.apk"
cp "$apk" "$destination/$filename"
(
  cd "$destination"
  sha256sum "$filename" | tee "$filename.sha256"
)
git rev-parse HEAD
grep -m1 '^package:' <<< "$badging"
printf 'Signer SHA-256: %s\n' "$actual_signer"
