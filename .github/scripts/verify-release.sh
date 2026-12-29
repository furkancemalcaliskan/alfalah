#!/usr/bin/env bash
set -euo pipefail

if [[ ! "$GITHUB_REF_NAME" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "::error::Release tags must use vMAJOR.MINOR.PATCH."
    exit 1
fi
tag_ref="refs/tags/$GITHUB_REF_NAME"
test "$(git cat-file -t "$tag_ref")" = tag
test "$(git rev-parse "$tag_ref^{commit}")" = "$(git rev-parse HEAD)"
git merge-base --is-ancestor HEAD origin/main
tag_sha=$(git rev-parse "$tag_ref")
test "$(gh api "repos/$GITHUB_REPOSITORY/git/tags/$tag_sha" --jq .verification.verified)" = true

version=${GITHUB_REF_NAME#v}
android_version=$(sed -n 's/^[[:space:]]*versionName = "\([^"]*\)".*/\1/p' androidApp/build.gradle.kts)
android_build=$(sed -n 's/^[[:space:]]*versionCode = \([0-9][0-9]*\).*/\1/p' androidApp/build.gradle.kts)
ios_version=$(sed -n 's/^[[:space:]]*MARKETING_VERSION: "\([^"]*\)".*/\1/p' iosApp/project.yml)
ios_build=$(sed -n 's/^[[:space:]]*CURRENT_PROJECT_VERSION: "\([0-9][0-9]*\)".*/\1/p' iosApp/project.yml)

if [[ "$version" != "$android_version" || "$version" != "$ios_version" ||
      ! "$android_build" =~ ^[1-9][0-9]*$ || "$android_build" != "$ios_build" ]]; then
    echo "::error::Match the Android and iOS versions and build numbers to the release."
    exit 1
fi
printf 'version=%s\nbuild=%s\n' "$version" "$android_build" >> "$GITHUB_OUTPUT"
