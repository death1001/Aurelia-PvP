from alba import *
def rib(x,z,dx,dz,base,r):
 for i in range(-r,r+1):
  y=base+arch(i,r)
  for t in [-1,0,1]:
   pole(x+round(dx*i)+t*int(dz!=0),y-1,z+round(dz*i)+t*int(dx!=0),y+2,Q if t else gold)
def pillar(x,z,h):
 disk(x,0,z,4,A)
 for i,j in [(0,0),(2,0),(-2,0),(0,-2),(0,2)]:
  for a,b in [(0,0),(1,0),(-1,0),(0,1),(0,-1)]:pole(x+i+a,1,z+j+b,h,I)
 for y in [1,2,4,h-4,h-2,h-1,h]:disk(x,y,z,4,Q if y%2 else gold)
def nave():
 for z0 in [-145+22.5*i for i in range(4)]+[-10+22.5*i for i in range(6)]:
  z=round(z0+11.25)
  for s in [-1,1]:
   f=E if s>0 else W
   panel(s*45,z,f,11,0,45)
   panel(s*23,z,f,11,0,54,'open');panel(s*23,z,f,11,55,87)
   for i in range(23,48):
    y=61-round((i-23)*.66);box(s*i,y-2,z-11,s*i,y,z+11,Q if i%6 else P)
   X=s*51;Z=round(z0)
   box(X-2,0,Z-2,X+2,59,Z+2,P)
   pole(X,60,Z,90,I);spire(X,83,Z,3,12)
   for i in range(23,53):
    for h in [65,82]:
     y=h-round(sqrt(1-((i-23)/30)**2)*14)
     box(s*i,y,Z-1,s*i,y+3,Z+1,Q);put(s*i,y+4,Z,gold)
   pillar(s*22,Z,59)
   rib(34*s,Z,1,0,22,11)
  rib(0,round(z0),1,0,50,22)
  for a in [-.50,.50]:rib(0,z,1,a,50,22)
  for i in range(-21,22):
   for j in range(-11,12):
    y=52+arch(i,22)
    pole(i,y,z+j,y+1,P)
 for s in [-1,1]:
  for j in [22,45,68,90]:
   x=s*(j+11)
   for t in [-1,1]:
    panel(x,-32+t*23,T if t>0 else N,11,0,44);panel(x,-32+t*23,T if t>0 else N,11,44,87)
    pillar(s*j,-32+t*22,56)
    pole(s*j,56,-32+t*25,89,I);spire(s*j,88,-32+t*25,3,12)
   rib(s*j,-32,0,1,50,22)
   for a in [-.5,.5]:rib(x,-32,a,1,50,22)
   for i in range(-21,22):
    y=52+arch(i,22);box(x-11,y,i-32,x+11,y+1,i-32,P)
  portal(s*112,-32,E if s>0 else W)
  pillar(s*22,-10,59);rib(0,-10,1,0,50,22)
  pillar(s*22,-55,59);rib(0,-55,1,0,50,22)
 # half-round ambulatory
 for x in range(-47,48):
  for z in range(-47,1):
   d=hypot(x,z);j=z-145;ang=math.atan2(x,-z);t=abs(sin(ang*8))
   if 43<=d<46:
    pole(x,0,j,45,I if t>.91 else P)
    if t<.91:pole(x,6,j,41-round(t*8),S1 if t>.09 else Q)
   if 21<d<24:
    pole(x,0,j,87,I)
    if t<.90:pole(x,1,j,51-round(t*11),0);pole(x,58,j,81-round(t*6),S1)
   if d<46:
    y=round(114-d*1.1 if d<=24 else 61-(d-24)*.69);pole(x,y-2,j,y,P if t<.9 else Q)
def chandelier(x,z,h,r):
 pole(x,h,z,h+16,chain)
 for j in range(2):
  t=r-j*3;y=h-j*4
  for i in range(t*12):
   a=i*pi2/(t*12);u=round(t*cos(a));v=round(t*sin(a));put(x+u,y,z+v,G if i%3 else gold)
   if not i%t:put(x+u,y+1,z+v,light);put(x+u,y+2,z+v,lantern())
  box(x-t,y,z,x+t,y,z,brass);box(x,y,z-t,x,y,z+t,brass)
 pole(x,h-6,z,h,L)
def statue(x,y,z):
 disk(x,y,z,2,gold);pole(x,y+1,z,y+8,I)
 for i in [-1,1]:
  pole(x+i,y+1,z,y+6,Q);pole(x+2*i,y+4,z-1,y+9,C);put(x+i,y+6,z+1,gold)
 put(x,y+9,z,G);put(x,y+5,z+1,B('bookshelf'))
def furnishings():
 for z in range(-5,119,6):
  if 54<z<64:continue
  for s in [-1,1]:
   for a in range(6,19):
    put(a*s,1,z,st('dark_oak',T));put(a*s,1,z+1,dark);put(a*s,2,z+1,slab('spruce'))
   for a in [6,18]:pole(a*s,1,z+1,3,beam());put(a*s,4,z+1,gold)
 for z in [0,23,45,68,90,113,-78,-101,-124]:
  chandelier(0,z,37,6);pole(0,53,z,90,chain)
  for s in [-1,1]:
   statue(s*39,1,z);pole(s*32,1,z,4,brass);put(s*32,5,z,lantern())
 for x in [-90,-46,46,90]:
  chandelier(x,-32,39,6);pole(x,55,-32,90,chain)
 chandelier(0,-32,67,12);pole(0,83,-32,145,chain)
 for i in range(4):box(-18,0,-140,18,i,-55-i*2,P)
 box(-13,3,-139,13,4,-109,Q)
 for s in [-1,1]:
  for z in range(-135,-61):
   put(16*s,4,z,st('dark_oak',E if s<0 else W));pole(17*s,4,z,10 if z%4 else 13,beam());put(17*s,11,z,gold)
   if z%6==0:put(15*s,4,z,lantern())
  for z in [-150,-140,-130]:statue(s*12,5,z)
 for x in range(-12,13,4):
  pole(x,5,-138,18 if x else 27,I);spire(x,18,-138,2,10)
 cross(0,12,-130,6)
 box(-8,5,-123,8,8,-118,Q);box(-8,8,-123,8,8,-118,gold);box(-6,8,-122,6,8,-118,R)
 for x in range(-7,8,2):put(x,9,-120,B('candle',lit=True,candles=3,waterlogged=False))
 put(0,9,-119,B('lectern',facing=T,has_book=False,powered=False))
 for i in [-1,1]:
  put(i*6,9,-118,B('potted_lily_of_the_valley'))
  pole(i*10,5,-120,14,G);put(i*10,15,-120,light)
 # baptistery and Marian chapel
 disk(-75,1,-44,9,A);disk(-75,2,-44,7,G);disk(-75,3,-44,7,Q);disk(-75,3,-44,5,L);disk(-75,4,-44,7,Q);disk(-75,4,-44,5,B('water',level=0))
 for i in range(8):a=pi*i/4;put(-75+round(6*cos(a)),5,-44+round(6*sin(a)),lantern())
 box(68,1,-52,88,2,-38,Q);statue(78,3,-46)
 for i in range(-10,11):
  pole(78+i,24-abs(i),-49,26-abs(i),Q)
  if abs(i)>=9:pole(78+i,3,-49,15,I)
 box(72,3,-41,84,5,-39,gold)
 for i in [-5,-3,3,5]:put(78+i,6,-40,lantern())
 disk(-13,1,-17,4,dark);disk(-13,2,-17,3,wood);put(-13,3,-17,B('lectern',facing=T,has_book=False,powered=False))
def loft():
 box(-23,18,136,23,20,154,wood)
 for x in range(-23,24):
  put(x,21,136,rail0);put(x,19,136,gold)
  if x%6==0:put(x,22,136,lantern());pole(x,1,137,17,I)
 for a in range(-3,4):
  for i in range(-2,3):
   x=a*5+i;y=47-abs(a)*4-abs(i)*2
   pole(x,21,150,y,dark);pole(x,25,149,y-1,I if i%2 else B('iron_block'));put(x,y,149,gold)
 box(-18,21,148,18,24,151,dark)
 for x in range(-6,7):put(x,22,147,Q if x%3 else D);put(x,21,146,st('dark_oak',T))
 for s in (-1,1):
  X=s*37;Z=136
  box(X-8,1,Z-8,X+8,26,Z+8,0)
  for x in range(-7,8):
   for z in range(-7,8):
    r=hypot(x,z)
    if r<=2:pole(X+x,1,Z+z,23,I);continue
    if r>7.4:continue
    a=(math.atan2(z,x)+pi/2)%pi2
    for t in [a,a+pi2]:
     if t>3*pi+.05:continue
     y=round(t*20/(3*pi));pole(X+x,y-1,Z+z,y,Q if r<6 else gold)
     if r>6.2 and 1<y<19:put(X+x,y+1,Z+z,rail0)
  box(min(X,20*s),19,140,max(X,20*s),20,143,wood);box(min(X,20*s),21,140,max(X,20*s),25,143,0)
  box(X-3,1,120,X+3,6,132,0)
def build():
 plinth();nave();portal(0,155,T);tower(-39);tower(39);roof();furnishings();loft()
 for y,z,x in zip(*np.where(V==rail0)):
  V[y,z,x]=rail(**{f:bool(V[y,z+v,x+u]) for f,(u,v) in dirs.items()})
 reg=set(json.load(open('reg.json')));assert all(n in reg for n,d in pal)
 print(len(pal),np.count_nonzero(V));pickle.dump((V,pal,{},{}),open('city.dat','wb'))
if __name__=='__main__':build()
