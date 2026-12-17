from plan import *
from safe import copy
import functools
bk=Path('backup');stage=Path('stage');live=world/'region'
M=json.load(open('verified.json'))
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
visits,towers=json.load(open('points.json'))
@functools.lru_cache(32)
def getreg(n):return (live/n).read_bytes()
@functools.lru_cache(128)
def get(cx,cz):
 c=parse(rec(getreg(region(cx*16,cz*16)),ind(cx*16,cz*16)))
 assert c['isLightOn']==0 and c['DataVersion']==3465
 return {int(s['Y']):s['block_states']for s in c['sections']}
@functools.lru_cache(240)
def layer(cx,cz,y):
 b=get(cx,cz)[y];return [str(t['Name'])[10:] for t in b['palette']],unpack(b)
def at(x,y,z):
 p,v=layer(x//16,z//16,y//16);return p[int(v[y%16,z%16,x%16])]
def free(x,y,z):return all(at(x,j,z)=='air' for j in range(y,y+2))
def verify():
 for n,(l,h) in M.items():assert sha(live/n)==h
 for x,z,f,y,r,dx,dz in towers:
  assert free(x,r+1,z) and free(x,y+1,z) and free(x,f+1,z)
  assert all(at(x+5,l,z-5)=='ladder' for l in range(f+1,r+1))
  assert all(free(x+dx*j,f+1,z+dz*j)for j in range(11))
 for x,z,f,y in visits:
  assert free(x,y,z) and free(x,f,z)
  if f==63:assert all(at(x,62,z+j)=='water' and free(x,63,z+j) for j in range(-10,11))
  else:assert at(x,f-1,z)=='polished_andesite'
 for z in range(-1692,-1687):assert at(13312,40,z)=='rail'
 print('passed')
if __name__=='__main__':
 with lock():
  assert all((live/n).read_bytes()==(bk/n).read_bytes() and sha(stage/n)==h for n,(l,h) in M.items())
  changed=[]
  try:
   for n in M:copy(stage/n,live/n);changed.append(n)
   verify()
  except BaseException:
   for n in changed:copy(bk/n,live/n)
   raise
  print(len(M),sum(a for a,b in M.values()))
