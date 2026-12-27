"""Run only against a disposable fixture. Audio is rendered to OpenAL Soft's null backend.
Requires the original PCL workspace and its VFX test launcher; does not open the real save.
"""
from pathlib import Path
import os
import sys
import tempfile
import subprocess

mod = Path(__file__).resolve().parents[1]
instance = mod.parents[2]
game = instance / "tools/vfx/vfx_ingame_launch.py"
jar = mod / "build/libs/eclipseking-1.0.0.jar"
probe = mod / "run/build-witness/libs/crownwitness-1.0.0.jar"
profiles = ("pvpbattle-1.2.2.jar","alexweapon*.jar","curios-forge*.jar","crescentbow*.jar","ftb-chunks*.jar","aureliacurios*.jar","playerstats*.jar")
extra = [probe]
for pattern in profiles:
    matches = list((instance / "mods").glob(pattern))
    if len(matches) != 1: raise RuntimeError((pattern,len(matches)))
    extra += matches
if not all(p.is_file() for p in [jar,*extra]): raise RuntimeError("missing build or witness")
out = mod / "run/sfx-final-evidence"
out.mkdir(parents=True,exist_ok=True)
sandbox = Path(tempfile.mkdtemp(prefix="ek-sfx-"))
args = ["--mod-jar",str(jar),"--out",str(out),"--sandbox",str(sandbox),"--width","960","--height","540","--timeout","180","--extra-jvm=-Dcrown.release.test=true","--extra-jvm=-Dking.gilt.slots=true","--extra-jvm=-Dking.sfx.verify=true","--extra-jvm=-Dking.damage.verify=true"]
for f in extra: args+=["--extra-mod",str(f)]
os.environ["ALSOFT_DRIVERS"]="null"
# The upstream launcher always mutes its sandbox. Adjust only the in-memory
# launcher copy and the disposable options file so the audio engine allocates channels.
source = game.read_text(encoding="utf-8")
if source.count('    "photon-",') != 1: raise RuntimeError("cannot guarantee the no-Photon fixture")
source = source.replace('    "photon-",','')
old='"soundCategory_master:0.0"'
assert source.count(old)==1
source=source.replace(old,'"soundCategory_master:1.0"')
sys.argv=[str(game),*args]
exec(compile(source,str(game),"exec"),{"__file__":str(game),"__name__":"__main__"})
