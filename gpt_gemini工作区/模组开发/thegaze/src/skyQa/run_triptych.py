"""Thin QA entry point: inject only two installed KubeJS scripts and three required mods. No formal saves or Photon."""
import sys, shutil
from pathlib import Path
HERE=Path(__file__).resolve()
MOD=HERE.parents[2]
ROOT=next(p for p in HERE.parents if (p/'tools/vfx/vfx_ingame_launch.py').is_file())
sys.path.insert(0,str(ROOT/'tools/vfx'))
import vfx_ingame_launch as launch
prepare=launch.prepare_sandbox
def install(*args,**kw):
    prepare(*args,**kw)
    box=args[0]
    for path in ['kubejs/server_scripts/pvp_weapon_damage.js','kubejs/startup_scripts/aurelia_combat_bridge.js']:
        dest=box/path
        dest.parent.mkdir(parents=True,exist_ok=True)
        shutil.copy2(ROOT/path,dest)
launch.prepare_sandbox=install
sys.argv += ['--mod-jar',str(MOD/'build-sky-qa/libs/thegaze-1.2.0-qa.jar'),'--extra-mod',str(MOD.parent/'aureliacombathud/build/libs/aureliacombathud-0.5.1.jar'),'--reason','Verify real Gaze KubeJS caster attribution, mage scaling, rendering and unified HUD','--projected-extra-mib','1','--replace-prefix','photon-','--world','GazeTriptych','--extra-jvm=-Dthegaze.triptych.qa=true','--extra-jvm=-Dthegaze.mage.qa=true','--timeout','205','--max-screenshots','6','--evidence-mib','14']
for pattern in ['kubejs-forge-*.jar','rhino-forge-*.jar','playerstats-*.jar']:
    [match]=(ROOT/'mods').glob(pattern)
    sys.argv+=['--extra-mod',str(match)]
raise SystemExit(launch.main())