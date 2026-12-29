"""Read actual installed Anvil block states and compare all structure voxels to NBT."""
from pathlib import Path
import io,struct,zlib,collections,json
import nbtlib,numpy as np
P=Path(__file__).resolve().parent
raw=(P.parents[2]/'saves/Aurelia/region/r.28.-5.mca').read_bytes()
s=nbtlib.load(P/'tribunal.nbt');origin=(14652,-36,-2180)
cache={}; mismatches=[];count=0
for b in s['blocks']:
 x,y,z=[int(p)+q for p,q in zip(b['pos'],origin)]
 key=x//16,z//16,y//16
 if key not in cache:
  cx,cz,sy=key;i=((cx&31)+(cz&31)*32)*4
  off=int.from_bytes(raw[i:i+3],'big')*4096
  l,t=struct.unpack('>IB',raw[off:off+5]);assert t==2
  c=nbtlib.File.parse(io.BytesIO(zlib.decompress(raw[off+5:off+4+l])))
  bs=next(v['block_states'] for v in c['sections'] if int(v['Y'])==sy)
  p=bs['palette']
  if len(p)==1:a=np.zeros(4096,dtype='u8')
  else:
   bits=max(4,(len(p)-1).bit_length());n=64//bits
   a=(np.asarray(bs['data'],dtype='i8').view('u8')[:,None]>>(np.arange(n,dtype='u8')*bits)&((1<<bits)-1)).ravel()[:4096]
  cache[key]=p,a
 p,a=cache[key];got=p[int(a[(y&15)*256+(z&15)*16+(x&15)])];want=s['palette'][int(b['state'])]
 if got!=want:mismatches.append((x,y,z,str(got),str(want)))
 count+=1
 if len(mismatches)>4:raise AssertionError(mismatches)
assert not mismatches,mismatches
print(json.dumps({'all_structure_voxels_match':count,'sections':len(cache),'world_readback':'pass'}))
