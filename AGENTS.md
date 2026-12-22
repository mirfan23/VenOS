# VenOS

Every user-visible transition must have an animation. This applies to opening and closing panels, folders and dialogs, changing screens or Studio pages, and moving between Home pages when supported. Use existing VenOS motion or the platform transition where it already provides one.

Use direction-aware motion for push and back, keep gesture-driven transitions attached to the finger, and honor Android's animator duration setting. Keep outgoing content mounted until its exit finishes. When changing navigation, verify entry and exit, including Back and interrupted transitions.

## Device installation

When the user asks to install or update VenOS on a phone over ADB, run `bash scripts/install-debug.sh` from the repository root. Pass the device serial as the first argument if multiple devices are connected. The script builds the current debug APK, installs it while preserving app data, then grants `WRITE_SECURE_SETTINGS` to VenOS after installation succeeds. If the script fails, report the failing step and its error.

For daily use the user prefers the release build, which runs much smoother than debug: `bash scripts/install-release.sh` builds it, signs it with the local debug key so it replaces a debug install while keeping app data, installs it, and grants `WRITE_SECURE_SETTINGS`. A release install is not debuggable, so `run-as` cannot back up or restore VenOS preferences. Install the debug build first when a device test needs that, and measure performance on the release build.

## Development status

Start with `docs/DEVELOPMENT_STATUS.md` for current priorities, verification, and pending checks. Read the relevant linked sections when a task needs history or diagnostic details.

Update `docs/DEVELOPMENT_STATUS.md` as part of every VenOS change. Keep current outcomes and pending checks concise. Record dated changes and detailed verification in `docs/CHANGELOG.md` where applicable.

## MainActivity decomposition

`MainActivity.kt` is being split according to `docs/MAINACTIVITY_SPLIT.md`. Every change that moves, splits, or adds code in `MainActivity` must update that document in the same change: progress table, file size, rules learned, and the log row with verification.

## Versioning

Bump the version in `app/build.gradle.kts` in every `feat` or `fix` commit, never in docs-only or refactor-only commits. Increase `versionCode` by 1. Raise the minor part of `versionName` for a feature (`0.5.0` → `0.6.0`) and the patch part for a fix (`0.5.0` → `0.5.1`). Name the new version in `docs/DEVELOPMENT_STATUS.md` and in the dated `docs/CHANGELOG.md` section.

