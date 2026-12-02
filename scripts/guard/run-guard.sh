#!/usr/bin/env bash
# Run the CleanMyVR guard once by hand: re-remove debloated Meta apps that came back. Headset must be connected.
cd "$(dirname "$0")/../../app" && exec python3 -m cleanmyvr --guard
