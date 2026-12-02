# Changelog

## 1.6.1

### Bug fixes
- "What's new" shows the changelog formatted (headings, lists, bold, code) in the command line and the GUI.

## 1.6.0

### New features
- After an update, CleanMyVR shows what's new once, in the command line and the GUI.
- Block permanently now covers every debloated Meta app that has a placeholder: Meta Move, Mixed Reality
  Capture setup, Ruler, Hyperscape capture, In-headset promotions, Performance metrics, Bug report uploader,
  Quest for Business management (on top of WhatsApp, Facebook, Instagram, Theater Elsewhere, Help & Tips,
  Privacy Checkup and the hand-tracking tutorial).
- Guard: `python3 -m cleanmyvr --guard` re-removes debloated apps that Meta put back, with no prompts.
  `scripts/guard/` adds a Linux systemd timer (every 3 hours) and `run-guard.sh` to run it by hand.

### Bug fixes
- Block permanently refuses system apps even when they're already removed for a profile (the check now
  includes removed apps).

### Removed
- "Balanced + block updates" debloat level, and the update blocking behind it (the updater restriction
  and the nux.ota removal). It couldn't stop Horizon OS updates, which still got through. Debloat records
  made with it still work and count as Balanced.
- `scripts/lists/no-updates.txt` and its `no-updates` option in `scripts/debloat.sh`.
