"""Split articulated model in place preserving the 0.10.2 neutral silhouette and the face UVs."""
from pathlib import Path
import json, math, copy, zipfile
P=Path(__file__).resolve().parents[1]; A=P/'src/main/resources/assets/eclipseking'; path=A/'geo/eclipse_king.geo.json'
doc=json.loads(path.read_text('utf-8')); bones=doc['minecraft:geometry'][0]['bones']; by={b['name']:b for b in bones}
if 'elbow_l' not in by:
 for side in ('l','r'):
  for name,cut,child,tip in [('arm',28.5,'elbow','hand'),('leg',9,'knee',None),('knee',3.85,'foot',None)]:
   parent=by[name+'_'+side]; below=[]; above=[]
   for i,c in enumerate(parent['cubes']):
    lo=c['origin'][1]; hi=lo+c['size'][1]
    shaft=i==0 and lo<cut<hi and not any(c.get('rotation',[]))
    if shaft:
     for lower in [False,True]:
      q=copy.deepcopy(c); a,z=(lo,cut) if lower else (cut,hi)
      q['origin'][1]=a;q['size'][1]=z-a
      for face in ('north','south','east','west'):
       uv=q['uv'][face]; turn=uv['uv_size'][1]; uv['uv'][1]+=turn*(hi-z)/(hi-lo);uv['uv_size'][1]=turn*(z-a)/(hi-lo)
      (below if lower else above).append(q)
    else:
     (below if (lo+hi)/2<cut else above).append(c)
   parent['cubes']=above; k=child+'_'+side
   b={'name':k,'parent':parent['name'],'pivot':[parent['pivot'][0],cut,0],'cubes':below}
   bones.append(b);by[k]=b
   if tip:by[tip+'_'+side]['parent']=k
 path.write_text(json.dumps(doc,separators=(',',':')),'utf-8')
print('rig bones:',len(bones),'cubes:',sum(len(x.get('cubes',[])) for x in bones))
