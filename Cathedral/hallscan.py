from survey_ground import *
from pathlib import Path
root=Path('hall');root.mkdir(exist_ok=True)
with lock():
 for t in [live,world/'level.dat']:
  if not (root/t.name).exists():copy(t,root/t.name)
  assert (root/t.name).read_bytes()==t.read_bytes()
d=(root/n).read_bytes()
a=np.zeros((35,288,101),bool)
for z in range(-2416,-2160+48,16):
 for x in range(13616,13744,16):
  c=parse(rec(d,ind(x,z)))
  for s in c['sections']:
   y=int(s['Y'])*16
   if y not in [64,80,96]:continue
   b=s['block_states'];u=np.array([p['Name']!='minecraft:air' for p in b['palette']])[unpack(b)]
   for j in range(16):
    if 75<=y+j<110:
     for i in range(16):
      if -2400<=z+i<-2112:
       l=max(0,13630-x);r=min(16,13731-x);a[y+j-75,z+i+2400,x+l-13630:x+r-13630]=u[j,i,l:r]
for z in list(range(-32,33,2))+list(range(180,208,2)):
 print(z,''.join('#' if b else '.' for b in a[:5,z+64,24:77].any(0)))
