"""Build a 2x client pack from the original Vermilion release."""
import json
import math
import sys
import zipfile
from pathlib import Path

def enlarge(data):
    model = json.loads(data)
    for name, display in model["display"].items():
        if name == "gui":
            continue
        scale = display["scale"][1]
        display["scale"] = [round(x * 2, 5) for x in display["scale"]]
        if "person" in name:
            # Keep the center of the wrapped grip (-3.80 .. 0.88) in place.
            x, y, z = map(math.radians, display["rotation"])
            dx = -math.sin(z) * math.cos(y)
            dy = math.cos(z) * math.cos(x) - math.sin(z) * math.sin(y) * math.sin(x)
            dz = math.cos(z) * math.sin(x) + math.sin(z) * math.sin(y) * math.cos(x)
            display["translation"] = [
                round(a + 9.46 * scale * b, 4)
                for a, b in zip(display["translation"], (dx, dy, dz))
            ]
    return json.dumps(model, ensure_ascii=False, separators=(",", ":")).encode()

if __name__ == "__main__":
    source, target = map(Path, sys.argv[1:])
    assert source.resolve() != target.resolve()
    with zipfile.ZipFile(source) as old, zipfile.ZipFile(target, "w") as new:
        for entry in old.infolist():
            data = old.read(entry)
            if entry.filename.startswith("assets/eastaff/models/item/ea") and entry.filename.endswith(".json"):
                data = enlarge(data)
            new.writestr(entry, data)
