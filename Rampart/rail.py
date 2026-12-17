from plan import *
p,C=pickle.load(open('wall','rb'))
for n in area:
 d=(Path('backup')/n).read_bytes()
 for k in area[n]:
  r=rec(d,k)
  if b'minecraft:rail' not in zlib.decompress(r[5:]):continue
  c=parse(r);x,z=int(c['xPos']),int(c['zPos'])
  if (x,z) not in C:continue
  for s in c['sections']:
   y=int(s['Y'])*16
   if y<0 or y>=352:continue
   b=s['block_states'];rail=np.array([t['Name']=='minecraft:rail' for t in b['palette']])
   if rail.any():
    for j,v,u in zip(*np.where(rail[unpack(b)])):
     if C[x,z][v,u,y+j]:print(x*16+u,y+j,z*16+v)
