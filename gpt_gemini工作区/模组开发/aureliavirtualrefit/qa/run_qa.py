from pathlib import Path
import shutil,sys
here=Path(__file__).resolve().parent
root=next(p for p in here.parents if (p/"tools/vfx/vfx_ingame_launch.py").is_file())
sys.path.insert(0,str(root/"tools/vfx"))
import vfx_ingame_launch as v
orig=v.prepare_sandbox
def prepare(sandbox,mod,world,mode,extras):
    orig(sandbox,mod,world,mode,extras)
    lines=[x for x in (root/"options.txt").read_text(encoding="utf-8").splitlines() if x.startswith("key_")]
    with (sandbox/"options.txt").open("a",encoding="utf-8") as f: f.write("\n"+"\n".join(lines)+"\nguiScale:2\n")
    cfg=sandbox/"saves"/world/"serverconfig"
    cfg.mkdir(parents=True,exist_ok=True)
    shutil.copy2(root/"defaultconfigs/tacz-server.toml",cfg)
v.prepare_sandbox=prepare
out=Path(sys.argv[1]).resolve()
args=["--mod-jar",str(here.parent/"aurelia-virtual-refit-1.2.0.jar"),"--extra-mod",str(here/"input-qa.jar"),"--out",str(out),"--projected-extra-mib","2","--reason","Formal key bindings and game balance config in one isolated flat world; actual refit UI and integrated server impact.","--replace-prefix","photon-","--replace-prefix","aurelia-virtual-refit","--max-screenshots","5","--evidence-mib","8","--timeout","230","--width","1280","--height","720"]
for pref in ["tacz-forge","aurelia-refit-ui","epictaczcompat","player-animation-lib","playerstats"]:
    args.extend(["--extra-mod",str(next((root/"mods").glob(pref+"*.jar")))])
sys.argv=[str(v.__file__)]+args
rc=v.main()
sys.exit(rc or (0 if (out/"checks.txt").exists() and (out/"checks.txt").read_text().rstrip().endswith("COMPLETE") else 1))
