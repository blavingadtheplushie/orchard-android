# Orchard Android

Unofficial Android client for [Hack Club Orchard](https://orchard.hackclub.com) — Material 3 Expressive, Jetpack Compose.

![build](https://github.com/blavingadtheplushie/orchard-android/actions/workflows/android.yml/badge.svg)

## Features

- **Multi-instance, multi-account**: sign in with an instance URL + API token, switch accounts and instances anytime. Tokens are encrypted with the Android Keystore.
- **Projects dashboard**: apps per project, live status, quick actions.
- **App detail**: overview (URLs, image, replicas, build status), logs, build history, settings.
- **Deploy new apps** from a GitHub repo or an image.
- **Actions**: restart, rebuild, rollback, scale, stop, delete.
- **Material You**: dynamic color, dark mode, expressive springs and wavy progress indicators.

## Getting a token

In the Orchard dashboard: **Account settings → API tokens → Create token** (access level `read` or `deploy`).

## Building

```bash
./gradlew assembleDebug
```

Or grab the APK from [releases](https://github.com/blavingadtheplushie/orchard-android/releases).

## Stack

Kotlin · Jetpack Compose (BOM 2026.11.01) · Material 3 Expressive 1.5.0 · Retrofit + OkHttp · kotlinx.serialization · Hilt · DataStore · minSdk 26 · compileSdk 37.1

## License

MIT
