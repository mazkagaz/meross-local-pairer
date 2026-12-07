#!/usr/bin/env python3
"""Check the pairer documentation before pushing."""
from __future__ import annotations

import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def main() -> int:
    command = [sys.executable, str(ROOT / "tools" / "check_docs_translations.py"),
               "--check"]
    print("$ " + " ".join(command))
    result = subprocess.run(command, cwd=ROOT)
    if result.returncode:
        print("preflight: documentation translations are stale", file=sys.stderr)
        return result.returncode
    print("preflight: OK")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
