"""Render from a copied vfx_stage save; never install to production or reuse someone else's test folder."""
import importlib.util, argparse, shutil, tempfile, sys
from pathlib import Path
mod=Path(__file__).resolve().parents[1]; root=mod.parents[2]
p=argparse.ArgumentParser();p.add_argument('suite',choices=['melee','royal','forms','ultimate','showcase','reference','interrupt']);p.add_argument('quality',choices=['fancy','fabulous','photon']);p.add_argument('--out',type=Path)
p.add_argument('--final',action='store_true');args=p.parse_args()
if args.quality=='photon' and not __import__('os').environ.get('KING_EXPLICIT_PHOTON_QA'):
 print('SKIP: user requested no further automatic Photon QA; use explicit opt-in only.')
 raise SystemExit(4)
spec=importlib.util.spec_from_file_location('runner',root/'tools/vfx/vfx_ingame_launch.py')
runner=importlib.util.module_from_spec(spec);spec.loader.exec_module(runner)
out=args.out or Path(tempfile.mkdtemp(prefix='regalia-art-',dir=root/'tools/vfx/.work/eclipseking'))
out=out.resolve();out.mkdir(parents=True,exist_ok=True); box=out/'client'
if box.exists(): raise SystemExit('Already used; choose a new output directory.')
prepare0=runner.prepare_sandbox
def prepare(*items,**kw):
 prepare0(*items,**kw)
 prop=box/'config/oculus.properties'
 lines=[s for s in (prop.read_text('utf8') if prop.exists() else '').splitlines() if not s.startswith(('enableShaders=','shaderPack='))]
 if args.quality=='photon':
  archive=root/'shaderpacks/photon_v1.4.zip';(box/'shaderpacks').mkdir(exist_ok=True);shutil.copy2(archive,box/'shaderpacks'/archive.name);lines+=['shaderPack='+archive.name,'enableShaders=true']
 else: lines+=['enableShaders=false']
 prop.write_text('\n'.join(lines)+'\n','utf8')
runner.prepare_sandbox=prepare
patterns=['curios-forge*.jar','crescentbow*.jar','ftb-chunks*.jar','aureliacurios*.jar','playerstats*.jar']
extras=[next((root/'mods').glob(p)) for p in patterns]+[mod.parent/'pvpbattle/build/libs/pvpbattle-1.2.1.jar']
if args.suite=='reference':extras.append(next((root/'mods').glob('excalibur-*.jar')))
jar=mod/'run/skeleton_0103/qa-build/libs/eclipseking-0.10.3.jar'
if args.suite=='interrupt' or args.final:jar=mod/'run/skeleton_0103/qa-interrupt/libs/eclipseking-0.10.3.jar'
if args.suite=='interrupt' and (mod/'run/skeleton_0103/qa-cut-fix/libs/eclipseking-0.10.3.jar').exists():jar=mod/'run/skeleton_0103/qa-cut-fix/libs/eclipseking-0.10.3.jar'
settings=argparse.Namespace(sandbox=box,mod_jar=jar,world='vfx_stage',extra_mod=extras,width=1280,height=720,timeout=300,extra_jvm=['-Dking.model=true','-Dking.'+args.suite+'=true'],keep_sandbox_saves=False, max_screenshots=192, evidence_mib=192)
settings.extra_jvm += ['-Dking.rigtest=true','-Dking.testbattle='+('true' if args.quality=='fabulous' else 'false')]
if args.suite=='reference':settings.extra_jvm+=['-Dking.showcase=true','-Dking.refblade=true']
# Only one graphics driver bootstrap at a time on this PC; independent tests still keep their own worlds.
import msvcrt,time,os
guard_path=mod/'run/skeleton_0103/client-graphics.lock'
guard_path.parent.mkdir(parents=True,exist_ok=True)
gate=guard_path.open('a+b')
if guard_path.stat().st_size==0:gate.write(b'1');gate.flush()
while True:
    try:gate.seek(0);msvcrt.locking(gate.fileno(),msvcrt.LK_NBLCK,1);break
    except OSError:time.sleep(2)
import hashlib
print('QA root:',out,'instrumented artifact SHA256:',hashlib.sha256(jar.read_bytes()).hexdigest(),flush=True)
rc=runner.run_once(settings,out/'frames','2' if args.quality=='fabulous' else '1')
log=(out/'frames/client_launch.log').read_text('utf8',errors='replace')
flags={'interrupt':'INTERRUPT COMPLETE','ultimate':'ULTIMATE COMPLETE','royal':'ROYAL COMPLETE','forms':'FORMS COMPLETE','melee':'MELEE COMPLETE','showcase':'ART TURN TABLE COMPLETE 25','reference':'ART TURN TABLE COMPLETE 3'}
shots=list((out/'frames/screenshots').glob('*.png'))
if len(shots)<{'melee':14,'royal':25,'forms':13,'ultimate':140}.get(args.suite,1) or rc or flags[args.suite] not in log or ('ART SAMPLE' in log and len(shots)<(3 if args.suite=='reference' else 25)):
 raise SystemExit(f'QA failed: exit={rc}, required={flags[args.suite]}, png={len(shots)}')
print(f'Verified {flags[args.suite]} with {len(shots)} captures.')