"""Read only the 11x11 terrain chunks around the court and the boss entity chunk into a fresh private flat QA world.
This is not a world copy. Never copy level/player data, inventories, other dimensions or other entity records.
"""
from court_vitality_check import *
import shutil,os
import vfx_ingame_launch as runner
original=runner.prepare_sandbox
def prepare(sandbox,jar,name,mode,extras):
    assert runner.ACTIVE.projected_extra_mib>=48
    original(sandbox,jar,name,mode,extras)
    target=sandbox/'saves'/name
    with worldlock():
        cx,cz=dimpos
        terrain={}
        for x in range(cx-5,cx+6):
            for z in range(cz-5,cz+6):
                region=rname(x,z);i=rid(x,z)
                if region not in terrain:
                    source=(world/'region'/region).read_bytes()
                    terrain[region]=(source,bytearray(8192))
                src,dst=terrain[region];record=rawchunk(src,i)
                if record:append(dst,i,record,src[4096+4*i:4100+4*i])
        total=sum(len(v[1]) for v in terrain.values());assert total<48*1024**2
        (target/'region').mkdir(exist_ok=True)
        for key,(src,chunk) in terrain.items():(target/'region'/key).write_bytes(chunk)
        # Copy only the UUID being validated into the one fixture entity chunk; no other entities.
        found=skan();assert len(found)==1 and found[0][0]==world/'entities'/rname(cx,cz)
        _,idx,boss=found[0];i=rid(cx,cz);assert idx==i
        fixture=n.File({'DataVersion':n.Int(3465),'Position':n.IntArray(dimpos),'Entities':n.List[n.Compound]([n.Compound(boss)])})
        f=io.BytesIO();fixture.write(f);payload=b'\x02'+zlib.compress(f.getvalue());part=bytearray(8192)
        append(part,i,len(payload).to_bytes(4,'big')+payload,int(time.time()).to_bytes(4,'big'))
        (target/'entities').mkdir(exist_ok=True);(target/'entities'/rname(cx,cz)).write_bytes(part)
        cfg=target/'serverconfig';cfg.mkdir(exist_ok=True);shutil.copyfile(world/'serverconfig/malga-server.toml',cfg/'malga-server.toml')
        print('[FORMAL SLICE] terrain bytes=',total,'uuid=',uid(boss),'hp=',float(boss['Health']),'persistent=',int(boss['PersistenceRequired']),flush=True)
        level=n.load(target/'level.dat');d=level['Data']
        for k,v in zip('XYZ',(13824,-7,-2832)):d['Spawn'+k]=n.Int(v)
        level.save()
runner.prepare_sandbox=prepare
if __name__=='__main__':sys.exit(runner.main())
