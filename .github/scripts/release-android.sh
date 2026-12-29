#!/usr/bin/env bash
set -euo pipefail

: "${ALFALAH_KEYSTORE_BASE64:?Missing Android keystore}"
: "${ALFALAH_KEYSTORE_PASSWORD:?Missing Android keystore password}"
: "${ALFALAH_KEY_ALIAS:?Missing Android signing alias}"
: "${ALFALAH_KEY_PASSWORD:?Missing Android signing key password}"
umask 077
ALFALAH_KEYSTORE_FILE=$(mktemp "$RUNNER_TEMP/alfalah-keystore.XXXXXXXX")
export ALFALAH_KEYSTORE_FILE
trap 'rm -f -- "$ALFALAH_KEYSTORE_FILE"' EXIT
printf '%s' "$ALFALAH_KEYSTORE_BASE64" | base64 --decode > "$ALFALAH_KEYSTORE_FILE"
unset ALFALAH_KEYSTORE_BASE64
bash ./gradlew --no-daemon --no-build-cache --stacktrace -PalfalahPlatform=android :androidApp:assembleRelease
unset ALFALAH_KEYSTORE_PASSWORD ALFALAH_KEY_PASSWORD

output=androidApp/build/outputs/apk/release
apk_name=$(jq -er --arg version "$RELEASE_VERSION" --argjson build "$RELEASE_BUILD" '
    select(.applicationId == "com.alfalah.android")
    | .elements
    | select(length == 1 and .[0].versionName == $version and .[0].versionCode == $build)
    | .[0].outputFile
' "$output/output-metadata.json")
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs "$output/$apk_name"

assets=build/release-assets
mkdir -p "$assets"
cp "$output/$apk_name" "$assets/Al-Falah-v$RELEASE_VERSION.apk"
gzip -n -9 -c androidApp/build/outputs/mapping/release/mapping.txt > "$assets/mapping.txt.gz"
