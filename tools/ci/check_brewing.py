"""Check the real-player brewing regression in docs/TESTING.md against a server log."""
import re
import sys
from pathlib import Path


def check(log, player):
    header = f"Lifepath debug skill lifepath:brewing for {player}"
    samples = []
    for section in log.split(header)[1:]:
        line = section.splitlines()[1]
        match = re.search(r"\blevel=(\d+)\s+xp=([\d.]+)", line)
        if match:
            samples.append((int(match[1]), float(match[2])))
        elif "<no progress recorded>" in line:
            samples.append((0, 0.0))
        else:
            raise ValueError(f"Unrecognized skill readout: {line}")

    # Default global multiplier 5, early boost 4 at level 0 and 3.85 at level 1.
    expected = [(0, 0), (0, 4), (0, 14), (0, 24), (0, 38), (1, 58),
                (1, 67.625), (1, 67.625)]
    if samples != expected:
        raise SystemExit(f"Brewing (level, XP) expected {expected}, got {samples}")
    print("Brewing XP passed", samples)


if __name__ == "__main__":
    check(Path(sys.argv[1]).read_text(encoding="utf-8", errors="replace"), sys.argv[2])
