#!/usr/bin/env bash
set -euo pipefail

app=${1:?Pass the built AlFalah.app path}
widget="$app/PlugIns/AlFalahWidget.appex"
app_info="$app/Info.plist"
widget_info="$widget/Info.plist"

plist_value() {
    /usr/bin/plutil -extract "$1" raw "$2"
}

app_version=$(plist_value CFBundleShortVersionString "$app_info")
app_build=$(plist_value CFBundleVersion "$app_info")
test "$app_version" = "${RELEASE_VERSION:-$app_version}"
test "$app_build" = "${RELEASE_BUILD:-$app_build}"

test "$(plist_value CFBundleIdentifier "$app_info")" = com.alfalah.ios
test "$(plist_value CFBundleIdentifier "$widget_info")" = com.alfalah.ios.widget
test "$(plist_value CFBundleShortVersionString "$widget_info")" = "$app_version"
test "$(plist_value CFBundleVersion "$widget_info")" = "$app_build"
test "$(plist_value NSExtension.NSExtensionPointIdentifier "$widget_info")" = com.apple.widgetkit-extension
test "$(plist_value UIBackgroundModes.0 "$app_info")" = fetch
test "$(plist_value BGTaskSchedulerPermittedIdentifiers.0 "$app_info")" = com.alfalah.ios.prayer-refresh
test -s "$app/$(plist_value CFBundleExecutable "$app_info")"
test -s "$widget/$(plist_value CFBundleExecutable "$widget_info")"
test -z "$(find "$app" -iname 'google_sans*.ttf' -print)"
test -s "$app/prayer-locations.dat"
test -s "$app/GeoNames.txt"
