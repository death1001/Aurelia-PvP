"""Compare production assets and classes against the opt-in, in-game tested jar."""
from pathlib import Path
import hashlib
import json
import sys
from zipfile import ZipFile


def verify(release, tested):
    with ZipFile(release) as jar, ZipFile(tested) as qa:
        for archive in (jar, qa):
            if (bad := archive.testzip()) is not None:
                raise ValueError(f"Invalid ZIP entry: {bad}")
        names = set(jar.namelist())
        classes = {name for name in names if name.endswith(".class")}
        leftovers = [name for name in names if any(
            word in name.lower() for word in ("showcase", "rulechecks", "gametest", "/test/", "hotbarlockmixin")
        )]
        if leftovers:
            raise ValueError(f"Unexpected release entries: {leftovers}")
        if "pvp/saiyan/SaiyanVfxShowcase.class" not in qa.namelist():
            raise ValueError("Reference must be the showcase jar")
        for name in json.loads(jar.read("saiyan.mixins.json"))["mixins"]:
            if f"pvp/saiyan/mixin/{name}.class" not in classes:
                raise ValueError(f"Missing mixin {name}")
        for name in qa.namelist():
            if name.startswith(("assets/", "data/", "pvp/")) or name == "saiyan.mixins.json":
                if not name.endswith("/") and "SaiyanVfxShowcase" not in name:
                    if jar.read(name) != qa.read(name):
                        raise ValueError(f"Mismatch from tested build: {name}")
        print(f"Verified {len(classes)} production classes, no test driver, QA content matches")
    print(hashlib.sha256(Path(release).read_bytes()).hexdigest(), release)


if __name__ == "__main__":
    verify(*sys.argv[1:])
