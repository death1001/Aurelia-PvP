from scan import *
from functools import lru_cache
@lru_cache(None)
def reg(n):return (world/'region'/n).read_bytes()
@lru_cache(2000)
def sec(x,z):
 c=parse(rec(reg(region(x*16,z*16)),ind(x*16,z*16)))
 return {int(s['Y']):s['block_states'] for s in c['sections']}
def find(x,z,low,high):
 a=np.zeros(((high-low)*16,160,160),np.uint8);names={}
 for i in range(10):
  for j in range(10):
   for k in range(low,high):
    b=sec(x//16+i,z//16+j)[k];p=[str(t['Name']).split(':')[-1] for t in b['palette']]
    if p==['air']:continue
    v=unpack(b);a[(k-low)*16:(k-low+1)*16,j*16:j*16+16,i*16:i*16+16]=np.array([0 if n=='air' else 1 if n.endswith(('planks','bricks','quartz','grass_block','polished_diorite','stone','smooth_stone')) else 2 for n in p])[v]
 mask=(a[:-4]==1)&(a[1:-3]==0)&(a[2:-2]==0)&(a[3:-1]==0)&(a[4:]==0)
 for r in range(1):mask=np.logical_and.reduce([np.roll(mask,(i,j),(1,2))for i in [-1,0,1] for j in [-1,0,1]])
 h,b,c=np.where(mask[:,2:-2,2:-2]);pts=[]
 for idx in np.argsort((b-84)**2+(c-91)**2):
  u,v,w=int(c[idx]+2),int(b[idx]+2),int(h[idx])
  if any(abs(u-i)+abs(v-j)<18 for i,j,k in pts):continue
  pts.append((u,v,w));print(x+u,low*16+w+1,z+v,'sky',not a[w+1:,v,u].any())
  if len(pts)==3:break
with lock():
 for t in [(13744,-2928,32,41),(14768,-2896,32,51),(13744,-2928,3,16),(14768,-2896,3,16)]:print(t);find(*t)


