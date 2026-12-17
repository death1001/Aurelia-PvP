from city import *
# all coordinates relative to the central cliff
roads={(20,1):22,(-12,1):49,(-44,1):74,(-76,1):73,(-108,1):59,(20,-1):-99,(-12,-1):-125,(-44,-1):-124,(-76,-1):-117}
towers=[(-103,77,-108),(-102,-122,-76)]
pavs={'A15':(-88,20,6),'A10':(72,20,6),'C07':(-60,-12,33),'C05':(96,-12,33),'C01':(-126,-44,54),'C02':(-74,-44,55),'C03':(2,-44,93),'C04':(84,-44,58),'东瞭台':(96,20,-83),'西瞭台':(-78,20,-83),'落霞亭':(-121,-12,-102),'飞雨亭':(121,-12,-108),'石泉塔':(-79,-44,-109),'南塔':(90,-44,-108),'西屿八柱观云亭':(-160,12,-36)}
crowns={'A02':('A01',-9),'A03':('A01',9),'A09':('A04',6),'A14':('A12',-7),'B02':('B01',9),'C06':('C05',0)}
decks=collections.defaultdict(set)
def path(y,x,z,X,Z,w=2,curve=False):
 n=max(abs(x-X),abs(z-Z)) or 1
 for i in range(n+1):
  a=round(x+(X-x)*i/n);b=round(z+(Z-z)*i/n)+round(2*sin(i*pi*2/n)) *curve
  for u in range(a-w,a+w+1):
   for v in range(b-w,b+w+1):decks[y].add((u,v))
def arc(x,y,z,axis):
 for a in range(-8,9):
  h=round(9-sqrt(64-a*a));i=x+a*axis;j=z+a*(1-axis)
  pole(i,y-h-2,j,y-2,brick if h>4 else pick(base))
  put(i,y-h-3,j,slab('stone_brick',True))
def roadnet():
 for (y,f),z in roads.items():
  x=-94 if f==1 else -93;end={(20,1):72,(-12,1):96,(-44,1):84,(-76,1):41,(-108,1):29,(20,-1):96,(-12,-1):121,(-44,-1):90,(-76,-1):20}[y,f]
  path(y,x,z,end,z,3,True);path(y,x,z,x,77 if f==1 else -122)
  path(y,x,77 if f==1 else -122,x-4,77 if f==1 else -122)
  if y==20:
   path(y,-132,z,x,z,3)
   for a in [-123,-107]:arc(a,y,z,1)
 for x,y,z,w,d,f,*_ in houses.values():
  path(y,x,z+f*(d+3),x,roads[y,f])
 for k,(x,y,z) in pavs.items():
  if y==12:continue
  f=1 if z>0 else -1;Z=roads[y,f]
  if x<-105:
   path(y,x,z,x,Z);path(y,x,Z,-115,Z);path(y,-115,Z,-115,Z-19*f);path(y,-115,Z-19*f,-94,Z-19*f);path(y,-94,Z-19*f,-94,Z)
  else:path(y,x,z,x,Z)
 for z,s in [(22,-1),(-99,1)]:
  for i in range(30):
   h=20-min(8,i//2);q=z+s*i
   for x in range(-135,-128):
    pole(x,h-2,q,h+5,0);pole(x,h-2,q,h-1,brick)
    put(x,h,q,st('stone_brick',T if s==-1 else N) if i<16 and i%2==1 else pick(base))
    if x in (-135,-129):put(x,h+1,q,rail0)
  path(12,-132,q,-132,-36)
 path(12,-160,-36,-132,-36)
 for y,D in decks.items():
  for x,z in sorted(D):
   edge=any((x+i,z+j) not in D for i,j in dirs.values())
   pole(x,y,z,y+4,0)
   put(x,y,z,(beam('x') if edge else (wood if (x+z)%6 else B('oak_planks'))) if y!=12 else pick(base))
   if y==12:
    for h in range(1,6):
     if at(x,y-h,z):break
     put(x,y-h,z,brick)
   elif edge:
    put(x,y-1,z,beam('z') if x%7 else gold)
    if x%8==0:put(x,y-2,z,beam());drop(x,y-3,z,rd(3,10))
   if edge:
    put(x,y+1,z,rail0)
    if (x+2*z)%13==0:
     pole(x,y+1,z,y+3,fence);put(x,y+4,z,lantern())
    elif (x+z)%9==0:put(x,y+1,z,leaves[-1])
   if not edge and (x-z)%11==0:put(x,y,z,light)
  for x,z in sorted(D):
   if (x,z+3) in D and (x,z-3) in D and (x,z+4) not in D and (x,z-4) not in D and x%4==0:
    box(x,y-1,z-3,x,y-1,z+3,beam('z'))
    for a in (-3,3):
     for i in range(4):
      if (x+i,z+a) in D:put(x+i,y-2-min(i,4-i),z+a,beam('x') if i%2==0 else st('spruce',W if i==1 else E,True))
 # openings at joins
 for k,(x,y,z,w,d,f,*_) in houses.items():
  for a in range(-1,2):
   for b in range(d,abs(roads[y,f]-z)+1):pole(x+a,y+1,z+b*f,y+3,0)
 for z,s in [(22,-1),(-99,1)]:
  for i in range(35):
   q=z+s*i;h=20-min(8,max(0,(i-3)//2))
   for x in range(-134,-129):
    pole(x,h+1,q,h+4,0);put(x,h,q,st('stone_brick',T if s==-1 else N) if 3<=i<19 and i%2==0 else brick)
def pavilion(k,x,y,z,r=7,roof=True):
 tile=roofs[['igris','ochre','pruce','cotta'][sum(map(ord,k))%4]][0]
 for a in range(-r,r+1):
  for b in range(-r,r+1):
   q=hypot(a,b)
   if q>r+.36:continue
   pole(x+a,y+1,z+b,y+7,0)
   put(x+a,y,z+b,gold if r-1.5<q<r-.4 or q<1 else dark if q>r-.5 else wood)
   if q>r-.7 and min(abs(a),abs(b))>1:put(x+a,y+1,z+b,rail0)
   if roof and q<r-1:put(x+a,y+7,z+b,beam('x'))
   if k not in crowns and y!=12:
    for j in range(1,max(2,round((r+.5-q)*1.55))):
     put(x+a,y-j,z+b,pick(base) if j>1 else dark)
 for i in range(8):
  a=round((r-1)*cos((i+.5)*pi/4));b=round((r-1)*sin((i+.5)*pi/4))
  pole(x+a,y+1,z+b,y+6,beam());put(x+a,y+1,z+b,brick);put(x+a,y+6,z+b,gold)
  if i%2 and k not in crowns:drop(x+a,y-3,z+b,rd(4,12))
  if i%2==0:warm(x+a//2,y+6,z+b//2)
 put(x,y+1,z,furnishing('side_table',T,'brown'));put(x,y+2,z,deco('nordic_sweetrolls',T,rolls=2))
 for a in [-2,2]:put(x+a,y+1,z,st('polished_andesite',W if a<0 else E))
 put(x+1,y+1,z-2,fence);put(x+1,y+2,z-2,B('lightning_rod',facing=E,powered=False,waterlogged=False));put(x+2,y+2,z-2,brass)
 if roof:cap(x,y+8,z,r+1,tile,r+3)
def spiral(x,z,lo):
 box(x-6,lo,z-6,x+6,29,z+6,0)
 for a in range(-6,7):
  for b in range(-6,7):
   if hypot(a,b)<=6.5:put(x+a,lo-1,z+b,brick);put(x+a,lo,z+b,wood)
 for a in [-5,5]:
  for b in [-5,5]:
   pole(x+a,lo-1,z+b,27,beam())
   for j in range(lo,22,8):put(x+a,j,z+b,gold);put(x+a,j+1,z+b//abs(b)*4,lantern())
 box(x-1,lo-4,z-1,x+1,27,z+1,beam())
 route=[(4,b) for b in range(0,4)]+[(a,4) for a in range(4,-4,-1)]+[(-4,b) for b in range(4,-4,-1)]+[(a,-4) for a in range(-4,4)]+[(4,b) for b in range(-4,0)]
 for i in range(21-lo):
  a,b=route[i%32];h=lo+i;u,v=route[(i+1)%32];f=next(k for k,t in dirs.items() if t==(u-a,v-b))
  dx=int(abs(a)==4)*(1 if a>0 else -1);dz=int(abs(b)==4)*(1 if b>0 else -1)
  put(x+a,h,z+b,wood if dx*dz or not i%32 else st('spruce',f))
  put(x+a,h-1,z+b,beam('x' if dx else 'z'))
  if not dx*dz:
   put(x+a-dx,h,z+b-dz,wood);put(x+a-dx*2,h,z+b-dz*2,light if i%4==0 else wood)
   if i%32 not in (31,0,1):
    put(x+a+dx,h,z+b+dz,dark);put(x+a+dx,h+1,z+b+dz,rail0)
  if i%32==0:
   box(x+5,h,z-1,x+10,h,z+1,wood);box(x+5,h+1,z-1,x+10,h+4,z+1,0)
   for b in (-2,2):box(x+5,h,z+b,x+8,h,z+b,dark);box(x+5,h+1,z+b,x+8,h+1,z+b,rail0)
 for a in range(-6,7):
  for b in range(-6,7):
   if hypot(a,b)<6.3 and not (a>=2 and b<0):put(x+a,20,z+b,wood)
 cap(x,27,z,8,roofs['igris'][0],12);flag(x,39,z)

