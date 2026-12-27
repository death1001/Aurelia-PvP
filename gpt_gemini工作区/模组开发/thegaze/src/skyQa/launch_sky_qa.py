"""Safely run the visual QA in a NEW isolated client directory; never launch the normal instance."""
from pathlib import Path
import argparse, importlib.util, shutil, tempfile
MOD=Path(__file__).resolve().parents[2]
ROOT=MOD.parents[2]
spec=importlib.util.spec_from_file_location("runner",ROOT/"tools/vfx/vfx_ingame_launch.py")
runner=importlib.util.module_from_spec(spec)
spec.loader.exec_module(runner)
cli=argparse.ArgumentParser()
cli.add_argument("--photon",action="store_true")
cli.add_argument("--fabulous",action="store_true")
flags=cli.parse_args()
work=ROOT/"tools/vfx/.work"
work.mkdir(exist_ok=True)
out=Path(tempfile.mkdtemp(prefix="gaze-sky-",dir=work))
real_prepare=runner.prepare_sandbox
def prepare(*args,**kwargs):
    real_prepare(*args,**kwargs)
    box=args[0]
    prop=box/"config/oculus.properties"
    config=prop.read_text("utf8") if prop.exists() else ""
    lines=[s for s in config.splitlines() if not s.startswith(("shaderPack=","enableShaders="))]
    if flags.photon:
        pack=ROOT/"shaderpacks/photon_v1.4.zip"
        if not pack.is_file(): raise FileNotFoundError(pack)
        (box/"shaderpacks").mkdir(exist_ok=True)
        shutil.copy2(pack,box/"shaderpacks"/pack.name)
        lines.extend(["shaderPack="+pack.name,"enableShaders=true"])
    else: lines.append("enableShaders=false")
    prop.write_text("\n".join(lines)+"\n","utf8")
runner.prepare_sandbox=prepare
settings=argparse.Namespace(sandbox=out/"client",mod_jar=MOD/"build-sky-qa/libs/thegaze-1.1.0-qa.jar",
    world="GazeTrial",extra_mod=[],width=1280,height=720,timeout=180,
    extra_jvm=["-Dthegaze.sky.qa=true"],keep_sandbox_saves=False)
print("Output directory:",out,flush=True)
raise SystemExit(runner.run_once(settings,out/"frames","2" if flags.fabulous else "1"))
