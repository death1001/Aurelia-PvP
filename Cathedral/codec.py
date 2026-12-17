from scan import *
import struct
def block(i):
 n,k=p[i];c=nb.Compound(Name=nb.String(n))
 if k:c['Properties']=nb.Compound({u:nb.String(w) for u,w in k.items()})
 return c
def decode(b):
 n=len(b['palette']);assert 0<n<=4096
 if n==1:return np.zeros(4096,int)
 bits=max(4,(n-1).bit_length());r=64//bits
 d=np.array(b['data'],dtype=np.int64).view(np.uint64)
 assert len(d)==(4095+r)//r
 u=((d[:,None]>>(np.arange(r,dtype=np.uint64)*bits))&((1<<bits)-1)).flatten()[:4096]
 assert u.max()<n
 return u.astype(int)
def encode(A):
 ids,I=np.unique(A.ravel(),return_inverse=True)
 b=nb.Compound(palette=nb.List[nb.Compound]([block(i) for i in ids]))
 if len(ids)>1:
  bits=max(4,(len(ids)-1).bit_length());r=64//bits
  d=np.zeros(((4095+r)//r)*r,dtype=np.uint64);d[:4096]=I
  b['data']=nb.LongArray(np.bitwise_or.reduce(d.reshape(-1,r)<<(np.arange(r,dtype=np.uint64)*bits),1).view('int64'))
 return b

