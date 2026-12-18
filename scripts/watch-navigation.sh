#!/usr/bin/env bash
set -euo pipefail

adb_bin="${ADB:-adb}"

while true; do
    now=$(date '+%Y-%m-%d %H:%M:%S %z')
    if ! state=$("$adb_bin" shell '
        user=$(am get-current-user)
        dumpsys accessibility | awk -v user="$user" "
            /attributes:\\{id=/ {
                active = index(\$0, \"attributes:{id=\" user \",\" ) > 0
                section = \"\"
            }
            !active { next }
            /[[:alpha:]]+ services:/ {
                section = \$1
                if (section == \"Bound\") found = 1
            }
            /VenOS · (Navigasi|Navigation)|com[.]vendsar[.]venos\/(com[.]vendsar[.]venos)?[.]NavigationService/ {
                seen[section] = 1
            }
            END {
                if (!found) printf \"aksesibilitas=tidak_diketahui\"
                else printf \"terdaftar=%d tersambung=%d menyambung=%d crash=%d\",
                    seen[\"Enabled\"], seen[\"Bound\"], seen[\"Binding\"], seen[\"Crashed\"]
            }
        "
        pid=$(pidof com.vendsar.venos)
        printf " pid=%s bilah=" "${pid:-tidak_ada}"
        settings get global force_fsg_nav_bar
        dumpsys window windows | awk "
            /Window #[0-9]+/ { own = /u[0-9]+ com[.]vendsar[.]venos[}\/]/ }
            own && /mAttrs=.*ty=ACCESSIBILITY_OVERLAY/ { zones++ }
            END { printf \"overlay=%d\\n\", zones }
        "
    ' 2>/dev/null); then
        printf '%s ADB tidak tersedia\n' "$now"
    else
        printf '%s %s\n' "$now" "$(printf '%s' "$state" | tr '\r\n' ' ')"
    fi
    sleep "${VENOS_POLL_SECONDS:-3}"
done
