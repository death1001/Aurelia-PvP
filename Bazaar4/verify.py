from walk import *
from pathlib import Path
from collections import Counter
report=Counter();mods=Counter();positions=[]
for n,x,z,w,d,f,h,m,t,k in A:
 u,b=F[f];a=x+u*(w+2);l=z+b*(d+2)
 _,i,j,y=min((abs(a-i)+abs(l-j)+3*abs(y-h),i,j,y) for i,y,j in seen if abs(i-a)<9 and abs(j-l)<9 and not v[y+9:y+11,j+160,i+160].any())
 positions.append(f'{n}    {i+X} {y+1} {j+Z}')
print(positions[:5]);Path('visit.txt').write_text('\n'.join(positions),encoding='utf-8-sig')
for n,h in json.load(open('hashes5.json')).items():
 before=Path('backups/4.2',n).read_bytes();after=(world/'region'/n).read_bytes();assert hashlib.sha256(after).hexdigest()==h
 for k in range(1024):
  r=rec(after,k)
  if r==rec(before,k):report['unchanged']+=1;continue
  c=parse(r);assert c['isLightOn']==0 and c['DataVersion']==3465 and len(c['sections'])==131
  report['modified']+=1
  for s in c['sections']:
   h=int(s['Y'])*16+8
   if h<0 or h>=144:continue
   b=s['block_states'];ids=unpack(b)
   x=int(c['xPos'])*16-X+160;z=int(c['zPos'])*16-Z+160
   t=v[h:h+16,max(0,z):z+16,max(0,x):x+16];a=ids[:len(t),max(0,-z):min(16,320-z),max(0,-x):min(16,320-x)]
   for i in np.unique(t):
    if i==65535:continue
    m=t==i;q=np.unique(a[m]);assert len(q)==1
    state=b['palette'][int(q[0])];assert state['Name']==p[i][0] and dict(state.get('Properties',{}))==p[i][1]
    if i:mods[p[i][0]]+=int(m.sum())
assert sum(mods.values())==np.sum((v>0)&(v<65535))
print(report,sum(mods.values()),len(mods),sum(i[7] for i in A))
json.dump(dict(report=report,blocks=mods),open('verified.json','w'),indent=2)
