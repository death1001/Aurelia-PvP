"""Run one isolated Forge regression with the installed mod set. Does not write to saves/Aurelia."""
import argparse
import sys
import shutil
import time
from pathlib import Path
import nbtlib

ROOT = Path(__file__).resolve().parents[5]
sys.path.insert(0, str(ROOT / "tools/vfx"))
import vfx_ingame_launch as v

SUITES = {"handoff": "HANDOFF SUCCESS", "armory": "ARMORY COMPLETE", "practiceQA": "ACADEMY SUCCESS"}


def validate(log, suite):
    text = log.read_text(encoding="utf-8", errors="replace")
    return SUITES[suite] in text and SUITES[suite].split()[0] + " FAIL " not in text


src=v.ROOT/'saves/Aurelia'
base=v.ROOT/'gpt_gemini工作区/模组开发'
old=v.prepare_sandbox
def prep(s,m,w,g,*extra):
    old(s,m,w,g,*extra)
    for d in ['dimensions/aurelia/training_ground','datapacks/AureliaTraining','datapacks/AlbaHall']:shutil.copytree(src/d,s/'saves'/w/d,dirs_exist_ok=True,ignore=shutil.ignore_patterns('DistantHorizons*','session.lock','playerdata'))
    for d in ['kubejs','config/pvploot','config/puffish_skills','defaultconfigs']:
        if (v.ROOT/d).exists():shutil.copytree(v.ROOT/d,s/d,dirs_exist_ok=True)
    for f in (v.ROOT/'config').glob('*-common.toml'):shutil.copy2(f,s/'config'/f.name)
    for f in (src/'serverconfig').glob('*.toml'):
        (s/'saves'/w/'serverconfig').mkdir(exist_ok=True)
        shutil.copy2(f,s/'saves'/w/'serverconfig'/f.name)

    installed = {f.name for f in (v.ROOT/'mods').glob('*.jar') if not f.name.startswith('aureliatraining-')}
    loaded = {f.name for f in (s/'mods').glob('*.jar')}
    if loaded != installed | {m.name}:
        raise RuntimeError(f"Unexpected sandbox mod set: {loaded ^ (installed | {m.name})}")
    print("Full mod set", len(loaded))
    f=nbtlib.load(s/'saves'/w/'level.dat')
    f['Data']['confirmedExperimentalSettings']=nbtlib.Byte(1)
    f.save()
    with (s/'options.txt').open('a') as opts:opts.write('lang:zh_cn\n')

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("suite", choices=SUITES)
    args = parser.parse_args()
    if ROOT != v.ROOT.resolve():
        raise RuntimeError("Wrong Forge instance")
    target = ROOT / "tools/vfx/.work" / (args.suite + str(time.time_ns())) / "client"
    jar = base/"aureliatraining/build/libs/aureliatraining-1.4.1-qa.jar"
    if not jar.is_file():
        parser.error("Build the QA jar with -PtrainingQA first")
    # Explicitly size the additional selected map and config copies before launch.
    selected = [src/d for d in ['dimensions/aurelia/training_ground','datapacks/AureliaTraining','datapacks/AlbaHall','serverconfig']]
    selected += [v.ROOT/d for d in ['kubejs','config/pvploot','config/puffish_skills','defaultconfigs']]
    extra_bytes = sum(v.safety.scan(p) for p in selected if p.exists())
    extra_bytes += sum(p.stat().st_size for p in (v.ROOT/'config').glob('*-common.toml'))
    reserve = (extra_bytes + v.safety.MIB - 1)//v.safety.MIB + 16
    v.prepare_sandbox = prep
    sys.argv = ["qa", "--mod-jar", str(jar), "--out", str(target), "--sandbox", str(target),
                "--timeout", "290", "--world", "training_stage", "--full-pack", "--full-map",
                "--reason", "Training integration requires selected training dimension and complete mod pack",
                "--replace-prefix", "aureliatraining-", "--projected-extra-mib", str(reserve),
                "--extra-mod", str(base/'aureliacurios/build/libs/aureliacurios-1.0.0.jar')]
    rc = v.main()
    if rc:
        return rc
    return 0 if validate(target/"client_launch.log", args.suite) else 1


if __name__ == "__main__":
    sys.exit(main())
