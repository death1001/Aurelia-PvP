from plan import *
from safe import copy
import struct,codec,os
base=Path('PvP');bk=base/'backup';stage=base/'stage';live=world/'region'
Q=[]
for i,(x,z) in enumerate(P):
 u,v=P[i-1];w,t=P[(i+1)%len(P)]
 Q.append((x+14*int(np.sign(t-v)),z-14*int(np.sign(w-u))))
M={}
for (x,z),(w,t) in zip(Q,Q[1:]+Q[:1]):
 for a in range(min(x,w),max(x,w)+1):
  for b in range(min(z,t),max(z,t)+1):
   M.setdefault(region(a,b),{}).setdefault(ind(a,b),np.zeros((16,16),bool))[b%16,a%16]=1
def survey(n):
 d=(bk/n).read_bytes();h=collections.Counter()
 for k,m in M[n].items():
  c=parse(rec(d,k));assert c['DataVersion']==3465 and c['Status']=='minecraft:full'
  assert set(int(s['Y']) for s in c['sections'])==set(range(-4,127))
  for e in c['block_entities']:
   if m[int(e['z'])%16,int(e['x'])%16]:print('ENTITY',e['id'],e['x'],e['y'],e['z'],flush=True)
  for s in c['sections']:
   b=s['block_states'];p=b['palette']
   if len(p)==1:h[str(p[0]['Name'])]+=int(m.sum())*16
   else:
    for i,j in enumerate(np.bincount(unpack(b)[:,m].ravel())):
     if j:h[str(p[i]['Name'])]+=int(j)
 return h
if __name__=='__main__':
 print(Q,len(M),sum(map(len,M.values())))
 with lock():
  bk.mkdir()
  for n in M:copy(live/n,bk/n)
 with mp.Pool(5) as pool:h=sum(pool.map(survey,M),collections.Counter())
 print(sum(h.values()),h)
 json.dump(h,open(base/'hist.json','w'))
