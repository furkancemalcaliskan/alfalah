#!/usr/bin/env bash
set -euo pipefail

ipa=${1:?Pass the unsigned IPA output path}
work=$(mktemp -d "${RUNNER_TEMP:?Missing runner temp directory}/alfalah-ios.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT

xcodebuild -version
xcrun --sdk iphoneos --show-sdk-version
command -v xcodegen >/dev/null || brew install xcodegen
(cd iosApp && xcodegen generate)

xcodebuild -project iosApp/AlFalah.xcodeproj -scheme AlFalah -configuration Release \
    -derivedDataPath "$work" -destination 'generic/platform=iOS' \
    CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO build

app="$work/Build/Products/Release-iphoneos/AlFalah.app"
bash .github/scripts/verify-ios-app.sh "$app"

mkdir -p "$work/Payload" "$(dirname "$ipa")"
/usr/bin/ditto "$app" "$work/Payload/AlFalah.app"
/usr/bin/ditto -c -k --keepParent "$work/Payload" "$ipa"
/usr/bin/unzip -tq "$ipa"
