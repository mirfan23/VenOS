#!/usr/bin/env bash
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

cd "$repo_dir"
./gradlew :app:assembleDebug
"${device[@]}" install -r app/build/outputs/apk/debug/app-debug.apk
"${device[@]}" shell pm grant com.vendsar.venos android.permission.WRITE_SECURE_SETTINGS
printf 'VenOS terpasang di %s dengan izin WRITE_SECURE_SETTINGS.\n' "$serial"
