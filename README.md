# Orchard Android

Unofficial Android client for [Hack Club Orchard](https://orchard.hackclub.com) — Material 3 Expressive, Jetpack Compose.

![build](https://github.com/blavingadtheplushie/orchard-android/actions/workflows/android.yml/badge.svg)

## Features

- **Dashboard**: health summary across every app and database, organization switcher, search, filters (needs attention / in progress / stopped), builds running right now, projects at a glance.
- **App detail**, in seven tabs:
  - *Overview*: live build progress, problems (crashing pods, warnings, apply/build errors), CPU / memory / requests / error-rate tiles, domains, pods with restarts, source and live release, resources.
  - *Logs*: live streaming console (SSE) with search highlighting, level filters, pause, wrap, copy, multi-pod labels.
  - *Builds*: current build log streaming live, build history, full-screen build log viewer.
  - *Files*: browse pod folders, switch pods, upload/download, create folders, rename and delete. Full-screen Material 3 Expressive text editor with line numbers, active-line highlight, undo/redo, search, word wrap and unsaved-change protection.
  - *Releases*: image history with one-tap rollback to any release.
  - *Metrics*: CPU, memory and network charts over 1h / 6h / 24h / 7d, compared with the requested resources.
  - *Settings*: rename, scale replicas, CPU / memory requests, environment variable editor (secrets, paste a `.env`), deploy-on-push and branch, image update, delete.
- **Actions**: restart, redeploy, cancel build, stop / start, rollback, scale, delete, open in the web dashboard.
- **Deploy new apps** from GitHub (repository and branch pickers when GitHub is linked, Railpack / Dockerfile / auto-detect, root directory) or from a container image, with port, public URL, replicas and env vars.
- **Projects**: create in any organization, edit, delete.
- **Databases** (PostgreSQL): status, storage usage, credentials on demand with copy, start / stop / restart, backups (list and create), delete.
- **Activity**: builds in progress and recent releases across all apps, grouped by day, auto-refreshing.
- **Accounts**: several instances and accounts, tokens encrypted with the Android Keystore; light / dark / system theme, optional wallpaper colors.

## Getting a token

In the Orchard dashboard: **Account settings → API tokens → Create token** (`/user/settings`). Use a token with the `exec` scope for the file browser; `read` and `deploy` tokens can use the other app features.

## Building

```bash
./gradlew assembleDebug
```

Or grab the APK from [releases](https://github.com/blavingadtheplushie/orchard-android/releases).

## Stack

Kotlin · Jetpack Compose (BOM 2026.11.01) · Material 3 Expressive 1.5.0 · Retrofit + OkHttp · kotlinx.serialization · Hilt · DataStore · minSdk 26 · compileSdk 37.1

## License

MIT
