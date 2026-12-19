#!/usr/bin/env bash
# Restores the TV to the state saved before Maverick Launcher was installed (other apps' data is kept).
# Usage: tools/revert_tv.sh <tv-ip> [backup-file] [--uninstall]
set -euo pipefail
IP="${1:?TV IP address}"; FILE="${2:-$(ls -t "$(dirname "$0")"/tv-backup/*.txt | head -1)}"
ADB="${ADB:-$HOME/Android/Sdk/platform-tools/adb}"; S="-s $IP:5555"
source <(grep -E '^[A-Z_]+=' "$FILE" | sed -E 's/^([A-Z_]+)=(.*)$/\1="\2"/')
$ADB connect "$IP:5555" >/dev/null
# 1) Re-enable the system launchers that were NOT disabled back then.
for p in com.google.android.apps.tv.launcherx com.google.android.tvlauncher; do
  if [[ " $DISABLED " == *" $p "* ]]; then $ADB $S shell pm disable-user --user 0 "$p" >/dev/null || true
  else $ADB $S shell pm enable "$p" >/dev/null || true; fi
done
# 2) Accessibility services as before.
$ADB $S shell settings put secure enabled_accessibility_services "'$ACCESSIBILITY'"
$ADB $S shell settings put secure accessibility_enabled "$ACCESSIBILITY_ENABLED"
# 3) Previous launcher becomes the default again.
$ADB $S shell cmd role add-role-holder --user 0 android.app.role.HOME "$HOME_ROLE"
[[ "${3:-}" == "--uninstall" ]] && $ADB $S uninstall com.maverick.launcher || true
$ADB $S shell am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null
echo "Vraceno: launcher $HOME_ROLE"
