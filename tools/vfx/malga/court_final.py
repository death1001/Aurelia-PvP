"""Verify the tested court build and summarize the final frame samples."""
from tribunal_verify import digest, contents, M, T, root
from pathlib import Path
import sys, json, subprocess
import numpy as np

stage, directory=sys.argv[1:]
out=Path(directory).resolve()
assert out.is_relative_to((T/'.work/malga/courtFinal').resolve())
out.mkdir(parents=True,exist_ok=True)
if stage=='stats':
    for d in (out/'g1_fancy',out/'g2_fabulous'):
        post=json.loads((d/'disk_postflight.json').read_text())
        assert post['client_rc']==0 and post['ownership_marker_removed'] and not post['cleanup_error']
        log=(d/'client_launch.log').read_text(errors='replace')
        assert '[MASK] 170' in log and 'remaining=0' in log and log.count('[SHOT]')==17
        ticks,ms=np.loadtxt(d/'frames.csv',delimiter=',').T
        files=[]
        for name,start,end in [('idle',0,1),('single',1,2),('ten',2,4),('four',4,5),('eight',5,6)]:
            f=d/(name+'.csv')
            files.append(f)
            np.savetxt(f,ms[(ticks>=1780+start*600)&(ticks<1780+end*600)],header='frame_ms',comments='',fmt='%.6f')
        stats=subprocess.check_output([sys.executable,'-B',T/'vfx_benchmark.py',*files])
        (d/'stats.jsonl').write_bytes(stats)
        for f,line in zip(files,stats.splitlines()):
            r=json.loads(line)
            s=r.get('stats',r.get('baseline'))
            print(d.name,f.stem,*[round(s[k],2) for k in ('fps','p95_ms','p99_ms','max_ms')])
    sys.exit()
assert stage in ('qa','release')
prev=M/'releases/malga-0.8.0-forge3-candidate.jar'
hot=M/'releases/malga-0.8.0-aggro-candidate.jar'
assert digest(prev)=='b7704b1b10b455e896020ce08e66f6beb671952173b67b9e30e41a9a45163813'
assert digest(hot)=='ed7a3b272c4b074518f9a4d6b50f5dc919bab49097cd6f3a18ef2cca75109791'
qa=stage=='qa'
jar=M/'build/courtFinal/libs'/('malga-0.8.0-court-qa.jar' if qa else 'malga-0.8.0.jar')
data,base,old=map(contents,(jar,prev,hot))
if qa:data.pop('pvp/malga/CourtFinalQA.class')
assert set(data)==set(base),set(data)^set(base)
changed={n for n in data if data[n]!=base[n]}
print(changed)
assert changed<={'pvp/malga/Embers.class','pvp/malga/Embers$1.class','pvp/malga/StarMesh.class','assets/malga/shaders/core/inferno.fsh','assets/malga/shaders/core/molten.fsh'}
for suffix in ('','$1','$Threat'):
    n='pvp/malga/Duke'+suffix+'.class'
    assert data[n]==old[n]
if qa:(out/'tested.json').write_text(json.dumps(data,sort_keys=True,indent=2))
else:assert data==json.loads((out/'tested.json').read_text())
print(len(data),sum(n.endswith('.class') for n in data),digest(jar))
