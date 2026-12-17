from island import *
v,p,k=pickle.load(open('land','rb'));V[:]=v;pal[:]=p;keys.update(k)
ivy=[t for n,m,t in g if n=='Glow_Ivy']
for t in ivy[::11]:
 pts=np.rint(np.array(t).reshape(-1,4,3).mean(1)*4).astype(int)
 for a,b in zip(pts,pts[1:]):line(a,b,C)
 for a in pts[2::2]:put(*a,sea)
def dome(x,z,r,b,h,n,rings):
 for u,w,d,a in circle(r+1):
  if d>r+.7:continue
  def height(q):return round(b+h*sqrt(max(0,1-(q/r)**2)))
  lo=height(d+.76);hi=height(max(0,d-.76))
  rib=abs(sin(a*n/2))*d*2/n<.64
  for j in range(lo,hi+1):
   band=abs(math.asin(min(1,(j-b)/h))*2*rings/pi-round(math.asin(min(1,(j-b)/h))*2*rings/pi))*pi*h/(2*rings)<.5
   mat=G if rib or band else B('light_blue_stained_glass' if (j-b)%9 else 'cyan_stained_glass')
   put(x+u,j,z+w,mat)
   if rib and j==lo:put(x+u,j-1,z+w,D)
 for j in range(n):
  last=None
  for angle in np.linspace(0,pi/2,160):
   u,w=polar(j*tau/n,(r+.68)*cos(angle));pt=(x+u,round(b+(h+.65)*sin(angle)),z+w)
   if last:line(last,pt,G)
   last=pt
 for i in range(n):
  u,w=polar(i*tau/n,r+1);pole(x+u,b,z+w,b+3,gold);put(x+u,b+4,z+w,lantern())
 for j,t in enumerate([4,3,2,1,1,2,2,1,1,0,0,0] if n==16 else [2,2,1,1,1,1,0,0,0]):
  disk(x,b+h+j,z,t,sea if j in (2,5,6) else G)
def hall(x,z,main=False):
 r,n,b,h=(40,16,52,44) if main else (17,10,44,20)
 start=0 if main else math.atan2(-z,-x)
 for i,j,d,a in circle(r+3):
  X=x+i;Z=z+j;idx=round((a-start)*n/tau);s=abs((a-start)*n/tau-idx)
  if (d>=16 or not main) and d<=r+.35:
   put(X,25,Z,D);put(X,26,Z,G if round(d) in (17,31,38) else Q if main else wood)
   if main and d<17.2 and not(i<0 and abs(j)<=5):put(X,27,Z,rail0)
  if d<r-2 or d>r+2:continue
  for l,(bottom,top) in enumerate([(0,26),(26,b)]):
   door=idx%4==(2 if l else 0) if main else idx%10==0 or (not l and idx%10==5)
   span=r*pi/n;u=2*s*span
   arch=top-3-span+sqrt(max(0,span**2-u*u))
   if abs(d-r)<=1.2:pole(X,top-2,Z,top,D);put(X,top-1,Z,G)
   if s>.403:
    pole(X,bottom+1,Z,top,D if d>=r else col)
    for y in (bottom+1,bottom+2,top-4,top):put(X,y,Z,gold)
    if s>.47 and d>r+1:pole(X,bottom+3,Z,top-5,brass)
   elif abs(d-r)<.84:
    for y in range(bottom+1,top-2):
     if y>=arch-1:mat=gold if y<arch+.6 else D
     elif door:continue
     elif y<=bottom+2:mat=brick
     elif u<.55 or abs(u-span*.53)<.4 or y==top-8:mat=gold
     else:mat=B('yellow_stained_glass') if y%7 else B('orange_stained_glass')
     put(X,y,Z,mat)
    if not door and d<r and s<.36:
     for y in range(bottom+4,top-5,6):
      if u<.65:put(X,y,Z,light)
 for y in [0,26,b]:
  ring(x,y,z,r+1,G);ring(x,y-1,z,r+1,D)
 for i in range(n):
  a=start+tau*i/n;u,w=polar(a,r-2)
  if i%4!=0 if main else i not in [0,5]:
   for y in [3,29]:put(x+u,y,z+w,lantern());put(x+u,y-1,z+w,gold);put(x+u,y-2,z+w,D)
  if main:
   for l in [0,1]:
    if not any(n=='Stacks_%02d_%d'%(i,l) for n,m,t in g):continue
    for t in range(-5,6):
     q=a+t/36;u,w=polar(q,36)
     for j in range(1,12):put(u,j+26*l,w,beam() if abs(t)==5 else dark if j in (1,6,11) else B('bookshelf'))
     if abs(t)==4:put(u,12+l*26,w,lantern())
 dome(x,z,r,b,h,n,6 if main else 4)
def chair(f):return B('handcrafted:spruce_chair',facing=f,color='blue',waterlogged=False)
def table(x,y,z,f,prop):
 put(x,y+1,z,B('handcrafted:spruce_desk',facing=f,color='brown',waterlogged=False))
 put(x,y+2,z,prop)
book=B('fantasyfurniture:decorations/book_stack',books=2,waterlogged=False,facing=T)
roll=B('fantasyfurniture:decorations/nordic_sweetrolls',rolls=2,waterlogged=False,facing=N)
globe=B('supplementaries:globe',rotation=0,powered=False,facing=T,waterlogged=False)
hall(0,0,True)
for k,t in enumerate(data['towers']):
 x,z=round(t['x']*4),round(t['z']*4);hall(x,z);s=x//52;q=z//52
 for i in range(23,46):
  for j in range(-6,7):
   X=s*i;Z=q*(i+j);d=(i+j/2)*sqrt(2)
   if 36<d<60:
    pole(X,25,Z,26,Q if abs(j)<5 else gold);pole(X,27,Z,32,0)
    if abs(j)>=5 and 41<d<56:
     put(X,27,Z,rail0);pole(X,round(23-((d-49)/5)**2),Z,24,D)
     if i%6==0:put(X,28,Z,lantern())
 for y in (0,26):
  for i in (-1,1):
   X=x+7*i;Z=z-7*i*s*q
   for a in range(-2,3):table(X+a,y,Z,T,[book,roll,globe,candle if False else book][(k+a)%4])
   for j in (-1,1):put(X+j,y+1,Z+1,chair(N))
   for a in range(-3,4):pole(X+a,y+1,Z-3,y+5,B('bookshelf'))
  ring(x,y,z,5,G);disk(x,y,z,2,blue);put(x,y,z,sea)
 for i in range(8):
  u,w=polar((i+.5)*pi/4,11);pole(x+u,38,z+w,43,chain);put(x+u,37,z+w,lantern(True))
for i in range(8):
 x,z=polar((i+.5)*pi/4,20);pole(x,1,z,24,col)
 for y in [1,2,23,24]:disk(x,y,z,1.55,gold)
for i in range(4):
 x,z=polar((i+.5)*pi/2,26);ring(x,0,z,5,brass)
 for j in range(-3,4):table(x+j,0,z,T,book if j%2 else roll)
 for j in (-2,0,2):
  for s in [-1,1]:put(x+j,1,z+s,chair(N if s>0 else T))
 pole(x,19,z,24,chain);ring(x,18,z,3,gold)
 for u,w in dirs.values():line((x,18,z),(x+3*u,18,z+3*w),brass);put(x+3*u,17,z+3*w,lantern(True))
# south pier
for z in range(108,145):
 for x in range(-7,8):
  pole(x,-2,z,0,wood if abs(x)<6 else dark)
  if abs(x)==7:
   put(x,1,z,rail0)
   if z%6==0:put(x,2,z,lantern())
for i,j,d,a in circle(13):
 if d>12.5:continue
 pole(i,-3,144+j,0,dark if d>11 else wood)
 if d>11 and j>=-8:put(i,1,144+j,rail0)
for j in range(8):
 x,z=polar((j+.5)*pi/4,11);pole(x,1,144+z,13,beam());put(x,12,144+z,G)
for i,j,d,a in circle(13):
 y=12+round(9*max(0,1-d/13)**1.6);pole(i,y-2,144+j,y,brass if abs(sin(a*4))*d<2 else C)
pole(0,21,144,24,G);put(0,17,144,sea)
# central stair, 450 degrees
for x,z,d,a in circle(10):
 if d<=3.8:pole(x,1,z,26,D);continue
 t=(a-pi/2)%tau
 for w in [t,t+tau]:
  if w>tau*1.25+.05:continue
  y=round(w/(tau*1.25)*26)
  pole(x,y-1,z,y,gold if d>9 else wood)
  if d>9 and 1<y<25:put(x,y+1,z,rail0)
box(-17,25,-5,-9,26,1,wood);box(-18,27,-5,-8,30,1,0)
for y in range(27,39):disk(0,y,0,3 if y<30 else 1,G if y%2 else D)
for j in range(4):
 for t in range(420):
  a=t*tau/420;u=round(7*cos(a));w=round(7*sin(a))
  x,y,z=[(u,w,0),(0,u,w),(w,0,u),(u,round(w*.7),round(w*.7))][j]
  put(x,42+y,z,[G,brass,G,C][j])
for y in range(-3,4):disk(0,42+y,0,sqrt(10-y*y),sea if y%2 else light)
for x,z,r,a in circle(108):
 if r>45 and round(r) in (48,67,92,106) and abs(sin(a*24))*r<12 and not at(x,1,z):put(x,0,z,sea)
 if r<40 and (x%9==0 and z%9==0):
  put(x,0,z,light)
  if 18<r<37:put(x,26,z,light)
for X,Z,R,n,b in [(0,0,40,16,52)]+[(i,j,17,10,44) for i in [-52,52] for j in [-52,52]]:
 for i in range(n):
  a=(i+.5)*tau/n+(math.atan2(-Z,-X) if X else 0)
  u,v=polar(a,R+2)
  for y in [5,17,31,b-4]:
   put(X+u,y,Z+v,light);put(X+u,y+1,Z+v,gold)
  u,v=polar(a,R-3)
  for y in [9,21,35]:
   put(X+u,y,Z+v,light);put(X+u,y+1,Z+v,brass)
for val in [rail0]:
 for y,z,x in zip(*np.where(V==val)):
  put(x-128,y-96,z-128,rail(**{f:bool(V[y,z+v,x+u]) for f,(u,v) in dirs.items()}))
used=np.unique(V);assert all(pal[i][0] in json.load(open('reg.json')) for i in used)
print(len(used),np.count_nonzero(V))
pickle.dump((V,pal,{},{}),open('city.dat','wb'))
