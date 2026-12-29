"""Copy only actual keybinds into the centrally-owned tiny QA instance. Never writes formal options."""
from pathlib import Path
import sys
root=next(p for p in Path(__file__).resolve().parents if (p/"tools/vfx/vfx_ingame_launch.py").is_file())
sys.path.insert(0,str(root/"tools/vfx"))
import vfx_ingame_launch as launcher
original=launcher.prepare_sandbox
def prepare(sandbox,mod,world,mode,extras):
    original(sandbox,mod,world,mode,extras)
    bindings=[s for s in (root/"options.txt").read_text(encoding="utf-8").splitlines() if s.startswith("key_")]
    with (sandbox/"options.txt").open("a",encoding="utf-8") as stream:
        stream.write("\n"+"\n".join(bindings)+"\n")
launcher.prepare_sandbox=prepare
sys.exit(launcher.main())
