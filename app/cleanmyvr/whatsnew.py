""""What's new": shows the CHANGELOG.md section for the installed version, once per version.

The first time CleanMyVR starts after an update (or the first start ever), take() returns that section and
remembers the version, so the next start shows nothing. Used by the command line and the GUI.
"""
from __future__ import annotations

import json
import re

from . import __version__
from .adb import data_dir
from .device import _resource_dir

CHANGELOG = _resource_dir() / "CHANGELOG.md"
SEEN = data_dir() / "seen-version.json"


def notes(version: str = __version__) -> str | None:
    """The changelog section for `version` (without its heading), or None if there isn't one."""
    if not CHANGELOG.exists():
        return None
    text = CHANGELOG.read_text(encoding="utf-8")
    m = re.search(rf"^## {re.escape(version)}\b[^\n]*\n(.*?)(?=^## |\Z)", text, re.M | re.S)
    return m.group(1).strip() if m else None


def _seen_version() -> str | None:
    try:
        return json.loads(SEEN.read_text(encoding="utf-8")).get("version")
    except (OSError, ValueError):
        return None


def take() -> str | None:
    """The notes to show now, or None. Marks this version as seen, so it's shown only once."""
    if _seen_version() == __version__:
        return None
    SEEN.write_text(json.dumps({"version": __version__}), encoding="utf-8")
    return notes() or None
