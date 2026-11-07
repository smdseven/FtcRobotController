#!/bin/bash
# Connect this Mac to the REV Control Hub over Wi-Fi ADB.
# Join the hub's Wi-Fi network first (the name usually ends in -RC).
#
# A normal run opens a new ADB session. If a previous session is still
# registered but offline, `adb connect` reports "already connected" and
# does not open a new socket. This script drops that session and connects again.

HUB_HOST="192.168.43.1"
HUB_PORT="5555"
HUB_ADDRESS="${HUB_HOST}:${HUB_PORT}"

if command -v adb >/dev/null 2>&1; then
  ADB="adb"
elif [[ -x "${HOME}/Library/Android/sdk/platform-tools/adb" ]]; then
  ADB="${HOME}/Library/Android/sdk/platform-tools/adb"
else
  echo "adb was not found." >&2
  echo "Install Android Studio, then confirm this file exists:" >&2
  echo "  ${HOME}/Library/Android/sdk/platform-tools/adb" >&2
  exit 1
fi

hub_state() {
  "${ADB}" devices | awk -v serial="${HUB_ADDRESS}" '
    $1 == serial { print $2; found = 1 }
    END { if (!found) print "missing" }
  '
}

if ! ifconfig 2>/dev/null | grep -Eq 'inet 192\.168\.43\.'; then
  echo "This Mac is not on the Control Hub Wi-Fi." >&2
  echo "Join the network whose name usually ends in -RC, then run this script again." >&2
  exit 1
fi

echo "Connecting to the Control Hub at ${HUB_ADDRESS}"
"${ADB}" connect "${HUB_ADDRESS}"
state="$(hub_state)"

if [[ "${state}" != "device" ]]; then
  sleep 1
  state="$(hub_state)"
fi

if [[ "${state}" != "device" ]]; then
  echo "Control Hub is ${state}. Clearing the old ADB session and connecting again."
  "${ADB}" disconnect || true
  "${ADB}" kill-server || true
  "${ADB}" start-server
  echo "Connecting to the Control Hub at ${HUB_ADDRESS}"
  "${ADB}" connect "${HUB_ADDRESS}"
  state="$(hub_state)"
fi

echo
echo "Connected devices:"
"${ADB}" devices

if [[ "${state}" != "device" ]]; then
  echo "The Control Hub is still ${state}. A deploy needs the state \"device\"." >&2
  echo "Confirm the hub is powered on and this Mac is joined to its Wi-Fi, then run this script again." >&2
  exit 1
fi
