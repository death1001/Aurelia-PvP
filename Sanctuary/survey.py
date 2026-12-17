from scan import *
from safe import lock
root=Path('Celestial_Floating_Sanctuary_3D')
data=json.load(open(root/'model/architecture.json'))
if __name__=='__main__':
 g=[];o=''
 for l in open(root/'model/sanctuary.obj'):
  if l.startswith('o '):o=l.split()[1]
  if l.startswith('g '):g.append([o,None,[]])
  if l.startswith('usemtl '):g[-1][1]=l.split()[1]
  if l.startswith('v '):g[-1][2].append(list(map(float,l.split()[1:])))
 assert sum(len(t) for n,m,t in g)==data['vertices']
 pickle.dump(g,open('geom','wb'))
 for n in dict.fromkeys(q[0] for q in g):
  if n.startswith(('Step','Tower_2','Tower_3','Tower_4','Stacks_0','Stacks_1','Garden_1','Garden_2','Garden_3')):continue
  t=np.array([r for a,b,c in g if n==a for r in c]);print(n,len(t),*np.round(np.r_[t.min(0),t.max(0)],2))
 with lock():
  R={};cnt=0;top=0;bad=[]
  for x in range(13696,13952,16):
   for z in range(-2960,-2672,16):
    n=region(x,z)
    if n not in R:R[n]=(world/'region'/n).read_bytes()
    c=parse(rec(R[n],ind(x,z)));cnt+=1
    assert c['DataVersion']==3465 and len(c['sections'])==131 and c['Status']=='minecraft:full'
    for s in c['sections']:
     if any(t['Name']!='minecraft:air' for t in s['block_states']['palette']):
      top=max(top,int(s['Y'])*16+15)
      if s['Y']>=28:bad.append((x,z,int(s['Y'])))
  print(cnt,top,len(bad),bad[:5]);json.dump({k:hashlib.sha256(d).hexdigest() for k,d in R.items()},open('baseline.json','w'))
 s=Path('check.py').read_text();exec('if True:\n'+s[s.index(' states={}'):s.index(' for p in [')])
 json.dump([str(e['K']) for e in nb.load(world/'level.dat')['fml']['Registries']['minecraft:block']['ids']],open('reg.json','w'))
