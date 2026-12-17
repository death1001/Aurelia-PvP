from lib import *
from survey import data
import pickle
g=pickle.load(open('geom','rb'))
tau=2*pi
G=B('gold_block');Q=B('smooth_quartz');P=B(ap+'calcite_bricks');D=B('polished_blackstone');C=B('waxed_oxidized_copper');sea=B('sea_lantern');blue=B('lapis_block');col=B('quartz_pillar',axis='y')
def polar(a,r):return round(r*cos(a)),round(r*sin(a))
def disk(x,y,z,r,b,inner=0):
 for u,v,d,a in circle(math.ceil(r)):
  if inner<=d<=r:put(x+u,y,z+v,b)
def circle(r):
 for i in range(-r,r+1):
  for j in range(-r,r+1):
   d=hypot(i,j)
   if d<=r+.6:yield i,j,d,math.atan2(j,i)
def line(A,F,b):
 n=max(abs(i-j) for i,j in zip(A,F))*2 or 1
 for k in range(n+1):put(*(round(i+(j-i)*k/n) for i,j in zip(A,F)),b)
def ring(x,y,z,r,b):
 for i in range(round(r*12)+1):
  u,v=polar(i/(r*12)*tau,r);put(x+u,y,z+v,b)
def rockwork():
 rings=4*np.array(g[0][2]).reshape(15,128,3)
 stone=[B(n) for n in ['deepslate_tiles','polished_basalt','blackstone','cobbled_deepslate','tuff','polished_deepslate'] if n!='polished_basalt']
 for i in range(128):
  r=rings[:,i];s=rings[:,(i+1)%128]
  for j in range(9):
   pts=(r+(s-r)*j/9)[::-1];ys=np.arange(-88,-1);a=tau*(i+j/9)/128
   R=np.hypot(np.interp(ys,pts[:,1],pts[:,0]),np.interp(ys,pts[:,1],pts[:,2]))
   for y,t in zip(ys,R):
    for k in range(-3,2):
     x,z=polar(a,t+k);put(x,int(y),z,stone[(int(y+x*.22+z*.12)//5+int(k==1 and rd(0,7)==0))%len(stone)])
 for n,m,t in g:
  if n=='Rock_Spires':
   A=np.array(t)*4;l=A.min(0);r=A.max(0);x,_,z=np.rint((r+l)/2).astype(int)
   for y in range(round(l[1]),round(r[1])+1):
    d=max(.5,(r[0]-l[0])*.5*((y-l[1]+1)/(r[1]-l[1]+1))**.6)
    disk(x,y,z,d,pick(stone[:3]))
 for n,m,t in g:
  if n=='Glow_Ivy':
   A=np.array(t)*4;x,y,z=np.rint(A.mean(0)).astype(int)
   if y< -3:put(x,y,z,sea if m=='VineLight' else C)
 for x,z,r,a in circle(112):
  pole(x,-4,z,-1,D if r>109 else P)
  if r>107:put(x,-2,z,gold);put(x,-3,z,C)
  q=min(abs(math.sin(a)),abs(math.cos(a)))*r
  v=G if any(abs(r-k)<.52 for k in (12,31,42,69,102,110)) or abs(q-6)<.6 else D if q<5 and r>41 else Q if q<6 else P if (round(r)//5+round(a*16/pi))%3==0 else B('polished_diorite')
  if r>43 and abs(sin(a*16))*r<6:v=gold if round(r)%6==0 else B('smooth_stone')
  put(x,0,z,v)
  if 109.4<r<110.65 and not(z>0 and abs(x)<8):put(x,1,z,rail0)
 for j in range(96):
  x,z=polar(tau*j/96,110)
  if z>0 and abs(x)<8:continue
  pole(x,1,z,2,D);put(x,3,z,lantern())
  if j%4==0:pole(x,3,z,6,gold);put(x,7,z,sea);put(x,8,z,G)
  h=rd(6,48);p0=(x,-4,z)
  for i in range(5,h+1):
   u,v=polar(tau*j/96+.016*sin(i/6),110-i*.055)
   line(p0,(u,-i,v),C);p0=u,-i,v
   if i%8==0:put(u,-i,v,sea)
  put(*p0,sea)
 for n in sorted(set(n for n,_,_ in g if n.startswith('Garden_'))):
  t=np.array([p for o,m,P0 in g if o==n for p in P0]);x,y,z=np.rint(2*(t.min(0)+t.max(0))).astype(int)
  disk(x,1,z,10,gold);disk(x,2,z,9,D);disk(x,2,z,8,B('moss_block'))
  for j in range(3):
   u,v=polar(j*tau/3,4);h=[18,12,9][j];pole(x+u,3,z+v,h,log)
   for i in range(5,h+4):disk(x+u,i,z+v,max(.6,(h+4-i)*.18),leaf('spruce') if i%3 else leaf('azalea'))
  for j in range(12):
   u,v=polar(j*pi/6,8);put(x+u,3,z+v,lantern() if j%3==0 else leaf('flowering_azalea'))
if __name__=='__main__':
 rockwork();pickle.dump((V,pal,keys),open('land','wb'));print(np.count_nonzero(V))
