"""Reproduce contextual-F acceptance with the project's single-client disk/lock gate."""
from pathlib import Path
import os, sys, shutil
here=Path(__file__).resolve().parent
root=next(p for p in here.parents if (p/"tools/vfx/vfx_ingame_launch.py").is_file())
sys.path.insert(0,str(root/"tools/vfx"))
import vfx_ingame_launch as v
orig=v.prepare_sandbox
def prepare(sandbox,*args):
    orig(sandbox,*args)
    keys=[s for s in (root/"options.txt").read_text(encoding="utf-8").splitlines() if s.startswith("key_")]
    with (sandbox/"options.txt").open("a",encoding="utf-8") as f:
        f.write("\n".join(keys)+"\n")
    for name in ["tacz-client.toml","tacz-common.toml"]:
        if (root/"config"/name).exists(): shutil.copy2(root/"config"/name,sandbox/"config"/name)
v.prepare_sandbox=prepare
sys.argv=[str(v.__file__),"--mod-jar",str(here.parent/"aurelia-refit-ui-0.2.0.jar"),"--extra-mod",str(here/"input-qa.jar"),"--out",sys.argv[1],"--projected-extra-mib","2","--reason","Actual keyboard ingress in shared minimal test world, with current key bindings and two small TaCZ config files","--max-screenshots","2","--evidence-mib","8","--timeout","200","--width","768","--height","432"]
for prefix in ["tacz-forge","aurelia-virtual-refit","epictaczcompat","player-animation-lib","playerstats"]:
    sys.argv.extend(["--extra-mod",str(next((root/"mods").glob(prefix+"*.jar")))])
report=root/sys.argv[sys.argv.index('--out')+1]/'checks.txt'
rc=v.main()
sys.exit(rc or (0 if report.is_file() and report.read_text().rstrip().endswith('COMPLETE') else 1))
