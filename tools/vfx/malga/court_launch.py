"""Central isolated client. Set the generated flat height and spawn for the court fixture."""
from pathlib import Path
import sys,shutil,nbtlib as n
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import vfx_ingame_launch as v
original=v.prepare_sandbox
def prepare(sandbox,jar,world,mode,extras):
    original(sandbox,jar,world,mode,extras)
    if v.ACTIVE.world_template:return
    assert v.ACTIVE.projected_extra_mib>=16
    p=sandbox/'saves'/world
    dat=n.load(p/'level.dat')
    d=dat['Data']
    for k,val in zip('XYZ',(13824,-7,-2832)):d['Spawn'+k]=n.Int(val)
    d['WorldGenSettings']['dimensions']['minecraft:overworld']['generator']['settings']['layers'][1]['height']=n.Int(55)
    dat.save()
    cfg=p/'serverconfig'
    cfg.mkdir(exist_ok=True)
    shutil.copyfile(v.ROOT/'gpt_gemini工作区/模组开发/malga/docs/EmberCourt.toml',cfg/'malga-server.toml')
v.prepare_sandbox=prepare
sys.exit(v.main())
