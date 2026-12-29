#!/usr/bin/env bash
# Prepares a GitHub release of VenOS: builds the release APK from a clean, committed tree, signs it with the same
# key as scripts/install-release.sh so it installs over the phone's VenOS without losing data, then writes the APK,
# its SHA-256 checksum, and release notes taken from docs/CHANGELOG.md to dist/. It creates no tag and uploads
# nothing: the last lines say how to publish the release.
#
# Usage: scripts/package-release.sh [--allow-dirty]
#   --allow-dirty  build even with uncommitted changes, for a trial run; the result must not be published.
set -euo pipefail

allow_dirty=false
case "${1:-}" in
    "") ;;
    --allow-dirty) allow_dirty=true ;;
    *) printf 'Penggunaan: %s [--allow-dirty]\n' "$0" >&2; exit 2 ;;
esac

repo_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_dir"

if [[ -n "$(git status --porcelain)" ]] && ! $allow_dirty; then
    printf 'Ada perubahan yang belum di-commit. Commit dulu agar APK sama dengan kode di tag rilis.\n' >&2
    printf 'Untuk uji coba saja, jalankan dengan --allow-dirty (hasilnya jangan dirilis).\n' >&2
    exit 1
fi

version="$(sed -n 's/^ *versionName = "\(.*\)"$/\1/p' app/build.gradle.kts)"
code="$(sed -n 's/^ *versionCode = \([0-9]*\)$/\1/p' app/build.gradle.kts)"
if [[ -z "$version" || -z "$code" ]]; then
    printf 'versionName atau versionCode tidak ditemukan di app/build.gradle.kts.\n' >&2
    exit 1
fi
tag="v$version"
if git rev-parse -q --verify "refs/tags/$tag" >/dev/null; then
    printf 'Tag %s sudah ada. Naikkan versi di app/build.gradle.kts sebelum rilis berikutnya.\n' "$tag" >&2
    exit 1
fi

keystore="${VENOS_KEYSTORE:-$HOME/Documents/key_store/venos_keystore_debug.keystore}"
if [[ ! -f "$keystore" ]]; then
    printf 'Kunci %s tidak ditemukan. Pulihkan dari cadangan: APK dengan kunci lain tidak bisa dipasang di atas VenOS yang ada.\n' "$keystore" >&2
    exit 1
fi
sdk_dir="${ANDROID_HOME:-$(sed -n 's/^sdk\.dir=//p' local.properties)}"
build_tools="$(ls -d "$sdk_dir"/build-tools/* | sort -V | tail -1)"

./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease

out_dir="app/build/outputs/apk/release"
dist_dir="dist"
apk="$dist_dir/VenOS-$version.apk"
mkdir -p "$dist_dir"
"$build_tools/zipalign" -f -p 4 "$out_dir/app-release-unsigned.apk" "$out_dir/app-release-aligned.apk"
"$build_tools/apksigner" sign --ks "$keystore" --ks-pass pass:android --key-pass pass:android \
    --ks-key-alias androiddebugkey --v4-signing-enabled false --out "$apk" "$out_dir/app-release-aligned.apk"
"$build_tools/apksigner" verify "$apk"
certificate="$("$build_tools/apksigner" verify --print-certs "$apk" | sed -n 's/.*certificate SHA-256 digest: //p' | head -1)"
(cd "$dist_dir" && shasum -a 256 "VenOS-$version.apk" > "VenOS-$version.apk.sha256")

# Notes: every "### Versi X" section of the changelog newer than the last release tag, newest first; for the
# first release, only its own version and release candidates.
previous="$(git tag --list 'v*' --sort=-version:refname | head -1)"
notes="$dist_dir/VenOS-$version-notes.md"
python3 - "$version" "${previous#v}" "$code" "$certificate" "$(git rev-parse --short HEAD)" > "$notes" <<'PY'
import re, sys

version, previous, code, certificate, commit = sys.argv[1:6]

def key(text):
    """Orders 1.0.0-rc1 before 1.0.0, and 0.9.2 before 0.10.0."""
    main, _, pre = text.partition("-")
    numbers = [int(part) for part in main.split(".")]
    return numbers, (0, pre) if pre else (1, "")

lines = open("docs/CHANGELOG.md", encoding="utf-8").read().splitlines()
sections, current = [], None
for line in lines:
    heading = re.match(r"### Versi ([0-9][0-9A-Za-z.\-]*)(.*)", line)
    if heading:
        current = [heading.group(1), [f"## {heading.group(1)}{heading.group(2)}"]]
        sections.append(current)
    elif line.startswith(("## ", "### ")):
        current = None
    elif current is not None:
        current[1].append(line)

if previous:
    wanted = [body for name, body in sections if key(previous) < key(name) <= key(version)]
else:
    # The first GitHub release lists only its own version and its release candidates, not the whole history.
    wanted = [body for name, body in sections if key(name)[0] == key(version)[0] and key(name) <= key(version)]
print(f"# VenOS {version}\n")
print(f"Kode versi {code}, dari commit `{commit}`.")
if previous:
    print(f"Perubahan sejak v{previous}.\n")
else:
    print("Rilis pertama di GitHub. Riwayat versi sebelumnya ada di docs/CHANGELOG.md.\n")
if not wanted:
    print("Belum ada bagian \"### Versi\" untuk versi ini di docs/CHANGELOG.md.\n")
for body in sorted(wanted, key=lambda b: key(b[0].split()[1].rstrip(":")), reverse=True):
    print("\n".join(body).strip() + "\n")
print("## Pemasangan\n")
print("Pasang di atas VenOS yang ada dengan `adb install -r`, lalu berikan izin")
print("`adb shell pm grant com.vendsar.venos android.permission.WRITE_SECURE_SETTINGS`.")
print(f"\nSHA-256 sertifikat tanda tangan: `{certificate}`")
PY

prerelease=""
[[ "$version" == *-* ]] && prerelease=" --prerelease"
printf '\nSiap dirilis di %s:\n' "$dist_dir"
printf '  %s\n  %s.sha256\n  %s\n' "$apk" "$apk" "$notes"
printf '\nLangkah rilis:\n'
printf '  git tag -a %s -m "VenOS %s" && git push origin %s\n' "$tag" "$version" "$tag"
printf '  Lalu di GitHub: Releases → Draft a new release → pilih tag %s, tempel isi %s, lampirkan APK dan .sha256.\n' "$tag" "$notes"
printf '  Atau dengan GitHub CLI: gh release create %s %s %s.sha256 --title "VenOS %s" --notes-file %s%s\n' \
    "$tag" "$apk" "$apk" "$version" "$notes" "$prerelease"
