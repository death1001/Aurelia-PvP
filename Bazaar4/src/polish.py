from walk import *
from base import dirs
import collections
beam=next(i for i,(n,k) in enumerate(p) if n.endswith(':spruce_beam') and k['axis']=='y')
for rep in range(2):
 q=v>0
 for k in range(3):q&=~((np.roll(v,1,k)>0)|(np.roll(v,-1,k)>0))
 for h,b,a in zip(*np.where(q)):
  if any(abs(a-224-x)<=w and abs(b-144-z)<=d and y<=h-240<=y+5*F for x,y,z,w,d,f,F,*_ in H.values()):continue
  n=p[v[h,b,a]][0]
  if n.endswith(('spruce_stairs','spruce_beam','dark_oak_stairs')):
   for t in (1,-1):
    if v[h+t,b+1,a] or v[h+t,b-1,a] or v[h+t,b,a+1] or v[h+t,b,a-1] or v[h+2*t,b,a]:
     v[h+t,b,a]=beam;break
   else:v[h,b,a]=0
  else:v[h,b,a]=0
for i,(n,k) in enumerate(p):
 if n.endswith('_bed'):
  dx,dz=dirs[k['facing']];s=1 if k['part']=='foot' else -1
  for h,b,a in zip(*np.where(v==i)):
   other=p[v[h,b+s*dz,a+s*dx]]
   assert other[0]==n and other[1]['part']!=k['part'] and other[1]['facing']==k['facing']
 if n.endswith('_leaves'):assert k['persistent']=='true'
 if n.endswith('_stairs'):assert set(k)==set('facing half waterlogged shape'.split())
 if n.endswith(('railing','fence')):assert set(k)==set(dirs)|{'waterlogged'}
ids,counts=np.unique(v,return_counts=True)
print(len(ids)-1,len(set(p[i][0] for i in ids[1:])),sum(counts[1:]))
c=collections.Counter()
for i,t in zip(ids[1:],counts[1:]):c[p[i][0].split(':')[0]]+=int(t)
print(c)
pickle.dump((v,p,H,P),open('city.dat','wb'))
walk()
