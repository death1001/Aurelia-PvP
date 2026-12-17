from scan import *
with lock():print('free')
A=np.zeros((160,192),int)
for f in (world/'region').glob('*.mca'):
 _,x,z,_=f.name.split('.');x=int(x)-25;z=int(z)+7
 if not(0<=x<6 and 0<=z<5):continue
 d=f.read_bytes()
 for k in range(1024):
  r=rec(d,k)
  if not r:continue
  u=zlib.decompress(r[5:])
  A[z*32+k//32,x*32+k%32]=2 if any(b in u for b in (b'architects_palette:',b'minecraft:smooth_quartz',b'minecraft:quartz_block',b'handcrafted:',b'minecraft:blue_concrete')) else int(b'minecraft:full' in u)
np.save('map',A)
for j in range(0,160,4):
 print(-3584+16*j,''.join(' .#'[max(b)] if min(b) or max(b)==2 else '-' if max(b) else ' ' for b in A[j:j+4].reshape(4,-1,4).transpose(1,0,2).reshape(-1,16)))
j,i=np.where(A==2);print(i.min()*16+12800,i.max()*16+12815,j.min()*16-3584,j.max()*16-3569)
