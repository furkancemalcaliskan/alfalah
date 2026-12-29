<div align="center">

<img src="repo_assets/alfalah_transparent.png" alt="Al-Falah app icon" width="256" />

# Al-Falah

An open-source prayer times and Qibla app for Android and iOS.

</div>

Check daily and monthly prayer times, see the countdown to the next prayer, and find the Qibla with the compass. Al-Falah calculates times on your device. Choose a location manually or use your device’s location, and fine-tune individual times to match a local timetable.

Set prayer reminders and see the timetable and countdown in home screen widgets. Android also supports a timetable in the notification shade and a choice of reminder sound. The interface is available in Arabic, English, and Turkish.

## Screenshots

### Android

<p align="center">
  <img src="repo_assets/screenshots/android/1.png" alt="Al-Falah on Android, screenshot 1" width="150" />
  <img src="repo_assets/screenshots/android/2.png" alt="Al-Falah on Android, screenshot 2" width="150" />
  <img src="repo_assets/screenshots/android/3.png" alt="Al-Falah on Android, screenshot 3" width="150" />
  <img src="repo_assets/screenshots/android/4.png" alt="Al-Falah on Android, screenshot 4" width="150" />
  <img src="repo_assets/screenshots/android/5.png" alt="Al-Falah on Android, screenshot 5" width="150" />
</p>

### iOS

<p align="center">
  <img src="repo_assets/screenshots/ios/1.png" alt="Al-Falah on iOS, screenshot 1" width="150" />
  <img src="repo_assets/screenshots/ios/2.png" alt="Al-Falah on iOS, screenshot 2" width="150" />
  <img src="repo_assets/screenshots/ios/3.png" alt="Al-Falah on iOS, screenshot 3" width="150" />
  <img src="repo_assets/screenshots/ios/4.png" alt="Al-Falah on iOS, screenshot 4" width="150" />
  <img src="repo_assets/screenshots/ios/5.png" alt="Al-Falah on iOS, screenshot 5" width="150" />
</p>

## Resources

- [GitHub Releases](https://github.com/furkancemalcaliskan/alfalah/releases)
- [Support](SUPPORT.md) and [Privacy Policy](PRIVACY.md)

## Build from source

Use JDK 25 and Android SDK Platform 36 with Build Tools 36.0.0.

```sh
bash ./gradlew -PalfalahPlatform=android :androidApp:assembleDebug :shared:jvmTest
```

On macOS, use JDK 25, Xcode 26.3, and XcodeGen.

```sh
cd iosApp
xcodegen generate
xcodebuild -project AlFalah.xcodeproj -scheme AlFalah -configuration Release \
  -destination 'generic/platform=iOS' CODE_SIGNING_ALLOWED=NO build
```

## Credits

Prayer calculations use [Adhan](third_party/Adhan-LICENSE.txt). The bundled location directory uses [GeoNames data](third_party/location/GeoNames.txt).

## License

Al-Falah is available under the [GNU General Public License v3.0](LICENSE). Third-party data, fonts, and libraries retain their [own terms](third_party/).
