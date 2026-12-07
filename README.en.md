<p align="center">
  <img src="docs/assets/frequentum-icon.png" width="120" height="120" alt="Frequentum app icon">
</p>

<h1 align="center">Frequentum</h1>

<p align="center"><a href="README.md">简体中文</a> · <strong>English</strong></p>

Frequentum is an Android tool for inspecting nearby Bluetooth devices, Wi‑Fi access points, and NFC tags.

- **Bluetooth** · Scan on demand and inspect connected or paired devices, signal strength, advertising data, and chipset information for supported headphones.
- **Wi‑Fi** · See signal strength, band, channel, and security for your current connection and nearby access points.
- **NFC** · Read tags and write or erase NDEF records.

Scan results and history stay on your device. The app does not request internet access.

## Download

Get the APK from [GitHub Releases](https://github.com/EOVANS/frequentum/releases/latest). Frequentum supports Android 10 and later.

Version 1.0 uses a new signing certificate and requires a clean install if you are using the beta. Export any data you want to keep before uninstalling the beta.

## Build from source

You will need JDK 21, Android SDK 37.1, Build Tools 36.0.0, NDK 28.2.13676358, Rust 1.100.1, and `cargo-ndk`. Set `sdk.dir` in `local.properties`, then run `./gradlew assembleDebug` or `.\gradlew.bat assembleDebug` on Windows.

The interface uses Kotlin and Jetpack Compose. Rust handles protocol parsing and local storage.

## License

Frequentum is licensed under the [MIT License](LICENSE). See **Settings → Open Source Licenses** in the app for the main third-party licenses.
