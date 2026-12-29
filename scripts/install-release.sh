#!/usr/bin/env bash
# Builds the release APK, which runs much smoother than debug, signs it with the local debug key so it can
# replace a debug install while keeping app data, installs it, then grants WRITE_SECURE_SETTINGS.
# A release install is not debuggable: `run-as` cannot read VenOS preferences until a debug build is back.
set -euo pipefail

if (( $# > 1 )); then
    printf 'Penggunaan: %s [serial-perangkat]\n' "$0" >&2
    exit 2
fi

repo_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
serial="${1:-${ANDROID_SERIAL:-}}"
if [[ -z "$serial" ]]; then
    serial="$(adb get-serialno)"
fi
device=(adb -s "$serial")
if [[ "$("${device[@]}" get-state)" != device ]]; then
    printf 'Perangkat %s belum siap di ADB.\n' "$serial" >&2
    exit 1
fi

keystore="${VENOS_KEYSTORE:-$HOME/Documents/key_store/venos_keystore_debug.keystore}"
if [[ ! -f "$keystore" ]]; then
    printf 'Kunci %s tidak ditemukan. Pulihkan dari cadangan: APK dengan kunci lain tidak bisa dipasang di atas VenOS yang ada.\n' "$keystore" >&2
    exit 1
fi

cd "$repo_dir"
sdk_dir="${ANDROID_HOME:-$(sed -n 's/^sdk\.dir=//p' local.properties)}"
build_tools="$(ls -d "$sdk_dir"/build-tools/* | sort -V | tail -1)"

./gradlew :app:assembleRelease
out_dir="app/build/outputs/apk/release"
"$build_tools/zipalign" -f -p 4 "$out_dir/app-release-unsigned.apk" "$out_dir/app-release-aligned.apk"
"$build_tools/apksigner" sign --ks "$keystore" --ks-pass pass:android --key-pass pass:android \
    --ks-key-alias androiddebugkey --out "$out_dir/app-release.apk" "$out_dir/app-release-aligned.apk"
"${device[@]}" install -r "$out_dir/app-release.apk"
"${device[@]}" shell pm grant com.vendsar.venos android.permission.WRITE_SECURE_SETTINGS
printf 'VenOS rilis terpasang di %s dengan izin WRITE_SECURE_SETTINGS.\n' "$serial"
