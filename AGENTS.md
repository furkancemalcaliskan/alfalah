# Al-Falah repository instructions

- Preserve offline prayer calculation, existing preferences, and consistent times across the app, notifications, and widgets.
- Before development, read this file and the applicable GitHub templates and workflows. Check the branch, linked issue, milestone, GitHub Project fields, and pull request when they exist.
- Use an English `<type>(<scope>): <imperative description>` issue title, a short scope paragraph, and an `## Acceptance criteria` checklist. Assign the active milestone and add the issue to the [Al-Falah GitHub Project](https://github.com/users/furkancemalcaliskan/projects/9) with Status, Priority, Area, Type, Size, and Release Gate.
- Branch from `develop` as `<type>/<issue>-<description>`. Use `#<issue> <type>(<scope>): <description>` commits, conventional PR titles, and `Closes #<issue>`. Squash-merge topic PRs into `develop` after CI and review.
- Run relevant builds and host tests. The maintainer performs all emulator and device acceptance. Record the maintainer’s result or waiver and the checks that actually ran.
- Preserve third-party notices. Keep signing material and local configuration outside Git. Edit the README only when requested.

## Release preparation

1. Check the active milestone and verify that the Android and iOS versions and build numbers match. Apply the [branch and tag rulesets](.github/rulesets/) once the initial branches exist. Provision Android production signing and the iOS app and widget App Store profiles through the secrets used by the [release workflow](.github/workflows/release.yml).
2. Promote `develop` to `main` with a merge-commit PR after passing CI and maintainer acceptance or waiver. After publication is authorized, push a signed annotated `vMAJOR.MINOR.PATCH` tag on the promoted commit.
3. Review the single release draft with the signed APK, App Store IPA, R8 mapping, and SHA-256 checksums. Confirm the signed APK matches an unsigned rebuild and check the IPA’s App Store export before publishing the draft.

For Android reproducibility, use clean Linux checkouts of the same tag, the same JDK 25 build, SDK Platform 36, Build Tools 36.0.0, and the Gradle wrapper. Keep the Android signing variables unset.

```sh
bash ./gradlew --no-daemon --no-build-cache -PalfalahPlatform=android :androidApp:assembleRelease
sha256sum androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk
apksigcopier compare --unsigned Al-Falah-v1.0.0.apk androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk
```

Record the commit, toolchain versions, APK hash, and comparison result. The Google Play preflight lanes and localized store metadata are in [Fastlane](fastlane/).
