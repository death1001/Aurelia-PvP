from palette import *
import sys
VOID=65535;V.fill(VOID)
zz,xx=np.mgrid[-160:160,-160:160]
soil=np.load('soil.npy');ogr=np.clip(soil,62,83).astype(float);target=ogr.copy()
ways['东巷'][3]=(75,4,72);ways['东巷'].insert(4,(75,30,71))
ways['西上街'][1]=(-56,-26,77)
mask=Image.new('1',(320,320));ImageDraw.Draw(mask).polygon([(x+160,z+160) for x,z in border],1)
inside=np.array(mask);active=inside.copy()
for i in range(9):active|=np.roll(active,1,0)|np.roll(active,-1,0)|np.roll(active,1,1)|np.roll(active,-1,1)
protect=((zz<=-106)&(xx>=58)&(xx<=86))|((xx<=-113)&(zz<=-20))|(zz<=-132)|((zz<=-121)&(xx>90))
active&=~protect
road={};centers=[]
def ln(x,z,u,v):
 n=max(abs(x-u),abs(z-v),1)
 for i in range(n+1):yield round(x+(u-x)*i/n),round(z+(v-z)*i/n),i/n
def street(points,w,main):
 for (x,z,h),(u,v,k) in zip(points,points[1:]):
  for a,b,t in ln(x,z,u,v):
   y=h+(k-h)*t
   centers.append((a,b,y))
   for i in range(-w,w+1):
    for j in range(-w,w+1):
     d=hypot(i,j)
     if d>w+.3:continue
     loc=a+i,b+j
     if loc not in road or road[loc][0]>d:road[loc]=(d,y,w,main)
for i,pts in enumerate(ways.values()):street(pts,5 if i<2 else 4 if i<6 else 3,i<6)
def entry(lot):
 name,x,z,w,d,f,h,*_=lot;u,v=F[f]
 return x+u*w,z+v*d,h
for lot in A[1:]:
 x,z,h=entry(lot);u,v=F[lot[5]]
 a,b,y=min(centers,key=lambda t:hypot(x+4*u-t[0],z+4*v-t[1])+max(0,(x-t[0])*u+(z-t[1])*v)*3)
 street([(x,z,h),(x+u*3,z+v*3,h),(a,b,y)],2,False)
street([(-32,-83,76),(-18,-99,76),(0,-100,76)],3,False)
hard=np.zeros_like(active)
for (x,z),(d,h,w,m) in road.items():target[160+z,160+x]=h;hard[160+z,160+x]=1
for x,z,r,h in [(0,0,25,79),(0,-104,17,76)]:
 q=np.hypot(xx-x,zz-z)<=r;hard[q]=True;target[q]=h
for name,x,z,w,d,f,h,*_ in A:
 q=(abs(xx-x)<=w+1)&(abs(zz-z)<=d+1);hard[q]=1;target[q]=h
for t in range(130):
 b=(np.roll(target,1,0)+np.roll(target,-1,0)+np.roll(target,1,1)+np.roll(target,-1,1))*.25
 q=active&~hard;target[q]=.982*b[q]+.018*ogr[q]
target=np.rint(target).astype(int)
target[(zz==-105)&(abs(xx-72)<=6)]=67
def Y(x,z):return int(target[160+z,160+x])
grass=B('grass_block',snowy=False);dirt=B('dirt');cob=B('cobblestone');stone=B('stone');path=[cob,B('andesite'),B('polished_andesite'),B('stone'),B('gravel'),B('coarse_dirt')]
barrel=B('barrel',facing='up',open=False);hay=B('hay_block',axis='y')
def plinth(x,y,z,w,d,b=brick):
 for i in range(x-w,x+w+1):
  for j in range(z-d,z+d+1):
   pole(i,min(y,Y(i,j)),j,y,b)
def lamp(x,y,z):
 put(x,y+1,z,cob);pole(x,y+2,z,y+4,fence);put(x,y+5,z,lantern())
def terrain():
 for b,a in zip(*np.where(active)):
  x,z=int(a)-160,int(b)-160;y=Y(x,z);h=int(soil[b,a])
  if not hard[b,a] and not inside[b,a] and abs(y-max(h,62))<=1:continue
  if h<62 and not hard[b,a] and y<=62:continue
  if h==0:h=16
  pole(x,min(y-2,h),z,y-2,stone);put(x,y-1,z,dirt);put(x,y,z,grass);pole(x,y+1,z,107,0)
  if (x,z) in road:
   dist,_,w,m=road[x,z];put(x,y,z,brick if dist>w-.75 else pick(path[:5] if m else path))
   if dist<=.6 and (x+z)%8==0:put(x,y,z,B('polished_andesite'))
  r=hypot(x,z)
  if r<25.5:
   angle=math.atan2(z,x);t=round(r)
   put(x,y,z,brass if t in (9,22) or abs(r-14-4*cos(8*angle))<.55 else B('deepslate_tiles') if t in (8,23) or abs(sin(8*angle))*r<1 else pick(path[:4]))
  if hypot(x,z+104)<17:put(x,y,z,B('sandstone') if hypot(x,z+104)<11 else pick([dirt,B('coarse_dirt'),wood]))
def fire(f=T):return B('campfire',facing=f,lit=True,waterlogged=False,signal_fire=False)
def cone(x,h,z,r,t,mat,lean=0):
 for j in range(t):
  a=max(.6,(r+.45)*(1-j/t)**1.42);dx=round(lean*(j/t)**2)
  for i in range(-r,r+1):
   for k in range(-r,r+1):
    b=hypot(i,k)
    if a-2.5<b<=a+.45:put(x+i+dx,h+j,z+k,brass if (i==0 or k==0) and j%4==0 else mat)
 pole(x+lean,h+t-1,z,h+t+1,gold);put(x+lean,h+t+2,z,lantern())
def signpost(x,y,z,f):
 pole(x,y,z,y+3,beam());put(x,y+4,z,lantern());put(x,y+2,z,board(f))
def square():
 for x in range(-8,9):
  for z in range(-8,9):
   r=hypot(x,z)
   if r<7.7:
    put(x,79,z,light if (x+z)%4==0 else B('prismarine_bricks'))
    put(x,80,z,B('water',level=0) if r<6.5 else B('polished_andesite'))
    if r<2.8:pole(x,80,z,83,brick);put(x,84,z,gold)
 for s in [-1,1]:
  for i in range(6):
   put(s*i,95+int(i>3),0,gold);put(s*i,94+int(i>3),0,brass)
  for i in range(2,10):
   put(s,85+i,0,B('iron_block'));put(0,85+i,s,B('light_blue_stained_glass'))
  for a,b in [(s*2,0),(0,s*2)]:put(a,84,b,B('water',level=0))
 pole(0,85,0,94,B('diamond_block'));pole(0,95,0,99,log);put(0,100,0,gold)
 for x,z,f in [(-13,-13,T),(13,-13,T),(-13,13,N),(13,13,N)]:
  for a in [-3,3]:pole(x+a,80,z,84,beam());put(x+a,85,z,lantern())
  box(x-3,83,z,x+3,83,z,beam('x'));box(x-2,84,z,x+2,84,z,slab('dark_oak'))
  for a in range(-2,3):put(x+a,82,z,board(f));put(x+a,81,z,wood)
def walls():
 gates=[(72,-105),(-115,14),(134,0),(-35,134),(23,137),(-105,-33)]
 for (x,z),(u,v) in zip(border,border[1:]):
  for i,j,t in ln(x,z,u,v):
   if any(hypot(i-a,j-b)<8 for a,b in gates) or protect[j+160,i+160]:continue
   y=Y(i,j);pole(i,y-1,j,y+1,cob);pole(i,y+2,j,y+4,pali)
   if (i+j)%7==0:pole(i,y+1,j,y+5,beam());put(i,y+6,j,lantern())
 for x,z in border[:-1]:
  if (x,z) in gates:continue
  y=Y(x,z);plinth(x,y+1,z,3,3)
  for a in (-3,3):
   for b in (-3,3):pole(x+a,y+1,z+b,y+13,beam())
  for i in (4,9):
   box(x-4,y+i,z-4,x+4,y+i,z+4,wood)
   for a in range(-4,5):
    for s in [-4,4]:put(x+a,y+i+1,z+s,rail0);put(x+s,y+i+1,z+a,rail0)
  pole(x,y+2,z,y+13,beam())
  for i in range(2,11):put(x,y+i,z+1,B('ladder',facing=T,waterlogged=False))
  put(x+1,y+12,z,lantern(True));cone(x,y+13,z,5,7,B('deepslate_tiles'))
 for x,z in gates:
  if z==-105:z+=5
  y=Y(x,z);u,v=(1,0) if abs(x)<100 else (0,1)
  for i in range(-7,8):
   a,b=x+i*u,z+i*v
   if abs(i)==6:pole(a,Y(a,b),b,y+10,beam());put(a,y+11,b,lantern())
   pole(a,y+8-(max(0,abs(i)-3)),b,y+8,wood);put(a,y+9,b,slab('deepslate_tile'))
   if abs(i)==3:put(a,y+7,b,lantern(True))

