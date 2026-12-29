#!/usr/bin/env bash
set -euo pipefail

: "${ALFALAH_IOS_CERTIFICATE_BASE64:?Missing Apple Distribution certificate}"
: "${ALFALAH_IOS_CERTIFICATE_PASSWORD:?Missing certificate password}"
: "${ALFALAH_IOS_APP_PROFILE_BASE64:?Missing App Store app provisioning profile}"
: "${ALFALAH_IOS_WIDGET_PROFILE_BASE64:?Missing App Store widget provisioning profile}"
: "${ALFALAH_IOS_TEAM_ID:?Missing Apple Developer team ID}"
: "${RELEASE_VERSION:?Missing release version}"
: "${RELEASE_BUILD:?Missing release build number}"

umask 077
work=$(mktemp -d "$RUNNER_TEMP/alfalah-ios.XXXXXXXX")
keychain="$work/signing.keychain-db"
touch "$work/installed-profiles"
cleanup() {
    security delete-keychain "$keychain" >/dev/null 2>&1 || true
    while IFS= read -r path; do
        rm -f -- "$path"
    done < "$work/installed-profiles"
    rm -rf -- "$work"
}
trap cleanup EXIT

export ALFALAH_IOS_WORK="$work"
python3 - <<'PY'
import base64
import os
from pathlib import Path

work = Path(os.environ["ALFALAH_IOS_WORK"])
for secret, name in (
    ("ALFALAH_IOS_CERTIFICATE_BASE64", "certificate.p12"),
    ("ALFALAH_IOS_APP_PROFILE_BASE64", "app.mobileprovision"),
    ("ALFALAH_IOS_WIDGET_PROFILE_BASE64", "widget.mobileprovision"),
):
    encoded = "".join(os.environ[secret].split())
    (work / name).write_bytes(base64.b64decode(encoded, validate=True))
PY
unset ALFALAH_IOS_CERTIFICATE_BASE64 ALFALAH_IOS_APP_PROFILE_BASE64 ALFALAH_IOS_WIDGET_PROFILE_BASE64

for target in app widget; do
    security cms -D -i "$work/$target.mobileprovision" > "$work/$target.plist"
done

python3 - <<'PY'
import os
import plistlib
from pathlib import Path

work = Path(os.environ["ALFALAH_IOS_WORK"])
team = os.environ["ALFALAH_IOS_TEAM_ID"]
profiles = {}
for target, bundle in (("app", "com.alfalah.ios"), ("widget", "com.alfalah.ios.widget")):
    profile = plistlib.loads((work / f"{target}.plist").read_bytes())
    entitlements = profile["Entitlements"]
    if (
        team not in profile["TeamIdentifier"]
        or entitlements["application-identifier"] != f"{team}.{bundle}"
        or profile.get("ProvisionedDevices")
        or profile.get("ProvisionsAllDevices")
        or entitlements.get("get-task-allow")
        or "group.com.alfalah.shared" not in entitlements.get("com.apple.security.application-groups", [])
    ):
        raise SystemExit(f"Use an App Store profile for {bundle} with the Al-Falah App Group and the configured team.")
    profiles[bundle] = profile["Name"]

(work / "export.plist").write_bytes(plistlib.dumps({
    "destination": "export",
    "method": "app-store-connect",
    "teamID": team,
    "manageAppVersionAndBuildNumber": False,
    "signingStyle": "manual",
    "signingCertificate": "Apple Distribution",
    "provisioningProfiles": profiles,
}))
PY

profiles_dir="$HOME/Library/Developer/Xcode/UserData/Provisioning Profiles"
mkdir -p "$profiles_dir"
for target in app widget; do
    id=$(/usr/bin/plutil -extract UUID raw "$work/$target.plist")
    [[ "$id" =~ ^[0-9a-fA-F-]+$ ]]
    path="$profiles_dir/$id.mobileprovision"
    if [[ -e "$path" ]]; then
        cmp -s "$work/$target.mobileprovision" "$path"
    else
        cp "$work/$target.mobileprovision" "$path"
        printf '%s\n' "$path" >> "$work/installed-profiles"
    fi
done
app_profile=$(/usr/bin/plutil -extract Name raw "$work/app.plist")
widget_profile=$(/usr/bin/plutil -extract Name raw "$work/widget.plist")

keychain_password=$(openssl rand -hex 32)
security create-keychain -p "$keychain_password" "$keychain"
security set-keychain-settings -lut 21600 "$keychain"
security unlock-keychain -p "$keychain_password" "$keychain"
security import "$work/certificate.p12" -P "$ALFALAH_IOS_CERTIFICATE_PASSWORD" -t cert -f pkcs12 -k "$keychain" -T /usr/bin/codesign
security set-key-partition-list -S apple-tool:,apple: -k "$keychain_password" "$keychain" >/dev/null
keychains=("$keychain")
while IFS= read -r path; do
    [[ -n "$path" && "$path" != "$keychain" ]] && keychains+=("$path")
done < <(security list-keychains -d user | sed -n 's/^[[:space:]]*"\(.*\)"[[:space:]]*$/\1/p')
security list-keychains -d user -s "${keychains[@]}"
unset ALFALAH_IOS_CERTIFICATE_PASSWORD
rm "$work/certificate.p12"

(cd iosApp && xcodegen generate)
xcodebuild -project iosApp/AlFalah.xcodeproj -scheme AlFalah -configuration Release \
    -destination 'generic/platform=iOS' -archivePath "$work/AlFalah.xcarchive" \
    CODE_SIGN_STYLE=Manual DEVELOPMENT_TEAM="$ALFALAH_IOS_TEAM_ID" \
    CODE_SIGN_IDENTITY="Apple Distribution" \
    ALFALAH_APP_PROFILE="$app_profile" ALFALAH_WIDGET_PROFILE="$widget_profile" archive
xcodebuild -exportArchive -archivePath "$work/AlFalah.xcarchive" \
    -exportOptionsPlist "$work/export.plist" -exportPath "$work/export"

shopt -s nullglob
exports=("$work/export/"*.ipa)
test "${#exports[@]}" -eq 1
unzip -q "${exports[0]}" -d "$work/verify"
app="$work/verify/Payload/AlFalah.app"
bash .github/scripts/verify-ios-app.sh "$app"
codesign --verify --deep --strict "$app"
mkdir -p build/release-assets
cp "${exports[0]}" "build/release-assets/Al-Falah-v$RELEASE_VERSION.ipa"
