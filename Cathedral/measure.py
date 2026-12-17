from scan import *
from safe import lock
root=Path('White_Cathedral_3D');data=json.load(open(root/'model/architecture.json'));print(data['landmarks'],data['stairs'])
g=[];m=None
for l in open(root/'model/cathedral.obj'):
 if l.startswith('o '):o=l.split()[1]
 if l.startswith('g '):g.append([o,m,[]])
 if l.startswith('usemtl '):g[-1][1]=m=l.split()[1]
 if l.startswith('v '):g[-1][2].append(list(map(float,l.split()[1:])))
assert sum(len(t) for n,m,t in g)==data['vertices']
pickle.dump(g,open('geom','wb'))
for n in dict.fromkeys(q[0] for q in g):
 t=np.array([r for a,b,c in g if a==n for r in c]);print(n,*np.round(np.r_[t.min(0),t.max(0)],1))
with lock():
 d=(world/'region/r.26.-5.mca').read_bytes();counters=collections.Counter()
 for x in range(13536,13824,16):
  for z in range(-2544,-2064,16):
   c=parse(rec(d,ind(x,z)))
   assert c['DataVersion']==3465 and len(c['sections'])==131 and c['Status']=='minecraft:full'
   counters[max(int(s['Y']) for s in c['sections'] if any(t['Name']!='minecraft:air' for t in s['block_states']['palette']))]+=1
 print(counters);Path('baseline').write_text(hashlib.sha256(d).hexdigest())
s=Path('check.py').read_text();exec('if True:\n'+s[s.index(' states={}'):s.index(' for p in [')])
json.dump([str(e['K']) for e in nb.load(world/'level.dat')['fml']['Registries']['minecraft:block']['ids']],open('reg.json','w'))
