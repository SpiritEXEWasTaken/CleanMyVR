#!/usr/bin/env bash
# Install the CleanMyVR guard as a systemd user timer (Linux). It re-removes debloated apps that Meta
# reinstalled, every 3 hours, while the headset is connected. Log: ~/.local/state/cleanmyvr/guard.log
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
app=$(cd "$here/../../app" && pwd)
units=$HOME/.config/systemd/user
mkdir -p "$units" "$HOME/.local/state/cleanmyvr"
for u in cleanmyvr-guard.service cleanmyvr-guard.timer; do
  sed "s|@APP@|$app|" "$here/$u" > "$units/$u"
done
systemctl --user daemon-reload
systemctl --user enable --now cleanmyvr-guard.timer
echo "Installed. Check with: systemctl --user list-timers cleanmyvr-guard.timer"
echo "Run once now: systemctl --user start cleanmyvr-guard.service"
