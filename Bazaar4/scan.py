from check import *
import pickle,collections,msvcrt
from safe import lock
def unpack(b):
 n=len(b['palette'])
 if n==1:return np.zeros((16,16,16),int)
 bits=max(4,(n-1).bit_length());k=64//bits
 t=np.asarray(b['data']).astype(np.int64).view('uint64')
 assert len(t)==4095//k+1
 a=((t[:,None]>>(np.arange(k,dtype='uint64')*bits))&((1<<bits)-1)).flat[:4096].astype(int)
 assert a.max()<n
 return a.reshape(16,16,16)
def region(x,z):return 'r.%d.%d.mca'%(x//512,z//512)
def ind(x,z):return (z//16%32)*32+x//16%32
if __name__=='__main__':
 with lock():print('free')
 R={};M={};cx=13952;cz=-2080
 H=np.zeros((544,704),int);D=H.copy();G=H.copy();counts=collections.Counter()
 for x in range(cx,cx+704,16):
  for z in range(cz,cz+544,16):
   n=region(x,z)
   if n not in R:R[n]=(world/'region'/n).read_bytes()
   r=rec(R[n],ind(x,z))
   if not r:continue
   c=parse(r);counts[str(c['Status']),int(c['DataVersion'])]+=1
   for s in sorted(c['sections'],key=lambda a:-a['Y']):
    if 'block_states' not in s:continue
    b=s['block_states'];names=[str(i['Name']).split(':')[-1] for i in b['palette']]
    if names==['air']:continue
    ids=np.array([M.setdefault(t,len(M)+1) if t not in ['air','cave_air','void_air'] else 0 for t in names])
    t=ids[unpack(b)]
    loc=np.s_[z-cz:z-cz+16,x-cx:x-cx+16]
    for a,arr in [(t,H),(np.where(np.isin(t,[M.get(k) for k in names if k.endswith(('leaves','log','grass','flower','fern','vine','snow','bush','poppy','dandelion'))]),0,t),G)]:
     mask=(arr[loc]==0)&a.any(axis=0);j=15-np.argmax(a[::-1]>0,axis=0)
     arr[loc][mask]=(j+int(s['Y'])*16)[mask]
     if arr is H:D[loc][mask]=np.take_along_axis(t,j[None],axis=0)[0][mask]
    if G[loc].all():break
 print(counts)
 pickle.dump((H,G,D,['']+list(M)),open('map.dat','wb'))
