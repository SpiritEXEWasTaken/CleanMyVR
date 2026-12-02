"""Unattended guard: re-removes debloated apps that Meta put back, with no questions asked.

Runs the same check as Recheck and only acts on "came back" items (the debloat level already chosen for that
profile). Used by scripts/guard/ (a systemd user timer on this computer): `python3 -m cleanmyvr --guard`.
Output goes to stdout; the timer writes it to ~/.local/state/cleanmyvr/guard.log.
"""
from __future__ import annotations

import time

from . import actions
from . import state as S
from .session import connect


def _log(msg: str) -> None:
    print(f"{time.strftime('%Y-%m-%d %H:%M:%S')}  {msg}", flush=True)


def run() -> int:
    r = connect(progress=_log)
    if r["status"] != "ok":
        _log(f"no headset ({r['status']}): {r['message']}")
        return 0
    h = r["headset"]
    if not h.tested:
        _log(f"{h.profile['name']} isn't tested; nothing to do")
        return 0
    acted = False
    for it in actions.recheck(h)["items"]:
        if it["area"] != "debloat" or it["status"] != "drift":
            continue
        level = S.user_state(S.load(h), it["user"]).get("debloat_level") or "balanced"
        _log(f"profile {it['user']}: came back: {', '.join(it['came_back'])}; removing again")
        actions.debloat(h, level, it["user"], _log)
        acted = True
    _log("done" if acted else "nothing came back")
    return 0
