from hall import *
def life():
 reserved=set();stalls=[]
 def free(x,z,r):
  for a in range(x-r,x+r+1):
   for b in range(z-r,z+r+1):
    if not inside[b+160,a+160] or (a,b) in reserved or (a,b) in road or hypot(a,b)<22 or hypot(a,b+104)<19:return False
    if any(abs(a-X)<=w+3 and abs(b-Z)<=d+3 for n,X,Z,w,d,*_ in A):return False
    if abs(Y(a,b)-Y(x,z))>2 or at(a,Y(a,b)+1,b)!=0:return False
  return True
 def reserve(x,z,r):
  reserved.update((a,b) for a in range(x-r,x+r+1) for b in range(z-r,z+r+1))
 def wagon(x,z):
  y=Y(x,z)+1
  for i in [-2,2]:
   for j in [-2,2]:pole(x+i,Y(x+i,z+j),z+j,y+1,log);put(x+i,y+1,z+j,brass)
  box(x-2,y+1,z-3,x+2,y+1,z+3,wood)
  for j in range(-3,4):
   for s in [-1,1]:
    pole(x+2*s,y+2,z+j,y+3,dark if j%3 else beam())
    put(x+s,y+4,z+j,wool('white'));put(x+2*s,y+4,z+j,wool('red'))
   put(x,y+5,z+j,wool('white'));put(x,y+2,z+j,pick([barrel,hay,sack]))
  for s in [-1,1]:box(x+s,y+1,z+4,x+s,y+1,z+6,beam('z'))
 def well(x,z):
  y=Y(x,z);plinth(x,y,z,3,3)
  box(x-2,y+1,z-2,x+2,y+1,z+2,brick);box(x-1,y+1,z-1,x+1,y+1,z+1,B('water',level=0))
  for s in [-2,2]:pole(x+s,y+1,z,y+5,beam())
  box(x-2,y+5,z,x+2,y+5,z,beam('x'));pole(x,y+2,z,y+4,chain);cone(x,y+6,z,4,4,B('bricks'))
 for x,z in [(30,36),(48,44),(-82,-88),(-80,-34),(-13,39),(42,-48),(99,-34),(-45,24),(60,-91),(4,119)]:
  if free(x,z,4):
   (wagon if len(reserved)%2==0 else well)(x,z);reserve(x,z,5)
 spots=[]
 for x,z,h in centers:
  for dx,dz in [(0,1),(0,-1),(1,0),(-1,0)]:
   for r in (8,10,12):spots.append((x+dx*r,z+dz*r,-dx,-dz))
 rng.shuffle(spots)
 for x,z,u,v in spots:
  if len(stalls)>=40:break
  if not free(x,z,3):continue
  y=Y(x,z);idx=len(stalls);stalls.append((x+X,y,z+Z));reserve(x,z,5)
  color=['red','cyan','orange','blue','purple','yellow','green','magenta'][idx%8]
  def p(a,j,b,t):put(x+a*v+b*u,y+j,z-a*u+b*v,t)
  plinth(x,y,z,3,3,wood)
  for a in range(-3,4):
   for b in range(-2,3):
    if abs(a)==3 and abs(b)==2:
     for j in range(1,5):p(a,j,b,fence)
    p(a,4+(2-abs(b) if idx%2 else int(abs(a)<2)),b,wool(color if (a+idx)%3 else 'white'))
   if abs(a)<3:
    p(a,1,1,counter(face(u,v)))
    p(a,2,1,pick([crate,[ale,roll,mug],[potion,globe,vase],[cloth,books,paper],[coin,brass,barrel],[fruit,roll,candle]][idx%6]))
  p(3,3,1,lantern(True));p(-3,3,1,lantern(True));p(-2,1,-2,pick([sack,barrel,hay]))
 # festival lanterns
 for name,pts in list(ways.items())[:6]:
  for (x,z,h),(a,b,k) in zip(pts,pts[1:]):
   u,v=(0,1) if abs(x-a)>abs(z-b) else (1,0);x=(x+a)//2;z=(z+b)//2
   if hypot(x,z)<27:continue
   if any(at(x+j*u,Y(x+j*u,z+j*v)+3,z+j*v)!=0 for j in range(-5,6)):continue
   y=max(Y(x+j*u,z+j*v) for j in range(-5,6))
   for j in range(-5,6):
    i=x+j*u;l=z+j*v;t=y+6+abs(j)//2
    if abs(j)==5:pole(i,Y(i,l)+1,l,t,beam())
    else:put(i,t,l,B('chain',axis='x' if u else 'z',waterlogged=False))
    if j in [-3,0,3]:put(i,t-1,l,lantern(True))
    if j in [-1,1]:put(i,t-1,l,wool(pick(['red','orange','blue'])))
 # open stage
 for i in range(-6,7):
  for j in range(-3,4):
   if hypot(i,j)<6.3:pole(i,Y(i,19+j),19+j,80,wood)
 for x in [-4,4]:pole(x,81,18,85,beam());put(x,86,18,lantern())
 box(-4,85,18,4,85,18,beam('x'));put(0,81,18,B('jukebox',has_record=False))
 for x in [-3,3]:put(x,81,19,seat(N));put(x,81,20,candle)
 for i in [-19,19]:
  for j in [-5,5]:lamp(i,79,j)
 for x,z in [(-16,-7),(16,7),(-7,16),(7,-16)]:
  signpost(x,79,z,T)
 for a,b in [(-20,0),(20,0)]:
  for j in [-8,8]:
   for i in range(-2,3):put(a+i,80,j,st('spruce',N if j<0 else T))
 for j in range(2600):
  x=rd(-110,115);z=rd(-119,130)
  if not free(x,z,1):continue
  y=Y(x,z)
  if j<175 and free(x,z,3):
   reserve(x,z,3);pole(x,y+1,z,y+6,log)
   for i in range(-3,4):
    for b in range(-3,4):
     for h in range(4,10):
      if i*i+b*b+(h-6)**2<=rd(6,12) and not at(x+i,y+h,z+b):put(x+i,y+h,z+b,pick(leaves))
  elif at(x,y,z)==grass:put(x,y+1,z,B(pick(['grass','fern','allium','poppy','dandelion','cornflower'])))
 print('street',len(stalls),len(reserved));json.dump(stalls,open('stalls.json','w'))
 # break up individual silhouettes
 for idx,(name,x,z,w,d,f,h,m,t,k) in enumerate(A):
  if not idx:continue
  u,v=F[f];a,b=(d,w) if u else (w,d);L=7 if k in ('nord','bard','bank','books','stable') else 6;top=h+m*L
  def place(i,j,q,val):put(x+i*v+q*u,j,z-i*u+q*v,val)
  if k in ('alchemy','books','star','clinic','bard','bank'):
   X1=x+(a-3)*v+(3-b)*u;Z1=z-(a-3)*u+(3-b)*v
   r=4 if k!='alchemy' else 6;H1=top+14+(k=='alchemy')*6
   for i in range(-r,r+1):
    for j in range(-r,r+1):
     if r-1<hypot(i,j)<=r+.3:
      for y in range(top+2,H1+1):
       put(X1+i,y,Z1+j,brass if y in (H1-6,H1) else beam() if abs(i)==abs(j) or not i*j else B('cyan_stained_glass') if H1-5<=y<H1 else brick)
   cone(X1,H1+1,Z1,r+2,12,B('purple_terracotta') if k=='alchemy' else B('waxed_weathered_cut_copper') if idx%2 else B('deepslate_tiles'),2 if t==2 else 0)
  for q in [-1,1]:
   for i in range(-a+4,a-2,4):
    place(i,h+L+1,q*(b+1),slab('spruce',True))
    place(i,h+L+2,q*(b+1),B('potted_allium'))
    if idx%2 and i%3:
     for j in range(1,rd(3,6)):place(i,h+L-j,q*(b+1),leaves[-1])
   for i in (-a+1,a-1):
    place(i,h+5,q*(b+1),beam());place(i,h+4,q*(b+1),lantern(True))
  if k in ('herb','alchemy','moon','bread','supply','grill','clinic','post','hide','broom'):
   # off-centre side conservatory
   side=1 if idx%2 else -1
   for i in range(a+1,a+5):
    for j in range(-4,4):
     ax=x+i*side*v+j*u;az=z-i*side*u+j*v
     if (ax,az) in road:continue
     pole(ax,min(Y(ax,az),h),az,h,brick)
     if i==a+4 or j in (-4,3):
      pole(ax,h+1,az,h+4,beam() if j in (-4,3,0) else B('light_blue_stained_glass'))
     if i==a+2:put(ax,h+1,az,wood);put(ax,h+2,az,pick([vase,fruit,B('potted_fern')]))
     put(ax,h+5+int(i<=a+2),az,B('glass') if k in ('herb','alchemy') else slab('spruce'))
   for j in (-1,-2):
    for i in (a-1,a,a+1):
     for r in (1,2,3):place(side*i,h+r,j,0)
  if k in ('smith','armor','nord','inn','grill','stable'):
   for i in range(3,a+1):
    for j in range(b+1,b+6):
     place(i,h+6-(j-b)//3,j,slab('dark_oak',True))
     if i in (3,a) and j==b+5:
      for l in range(-2,5):place(i,h+l,j,beam())
   for i in range(4,a):place(i,h+1,b+2,pick([sack,barrel,hay]) if k in ('inn','stable') else counter(face(u,v)))
  # varied dormers
  if idx%3!=1 and t!=5:
   for i in range(3-a,a-1,7):
    for off in range(-2,3):
     for j in range(b-3,b+1):
      y=top+6-abs(off)
      if j==b:
       for l in range(top+1,y):place(i+off,l,j,beam() if off else B('yellow_stained_glass'))
      place(i+off,y,j,dark if off else brass)
    place(i,top+2,b-1,light)
 # light gardens along retained slopes
 for x,z in [(-87,-104),(-81,-99),(-26,-85),(34,-106),(47,-104),(89,-44),(104,-35),(-19,-25),(23,-27),(-44,27),(-73,47),(26,64),(64,47),(32,89),(-86,85),(-15,125),(9,119),(-90,114),(-97,-9)]:
  if not free(x,z,2):continue
  y=Y(x,z);pole(x,y+1,z,y+7,log)
  for i in range(-4,5):
   for j in range(-4,5):
    for l in range(5,11):
     if i*i+j*j+(l-7)**2<rd(10,21) and at(x,y+l,z+j)==0 and not at(x+i,y+l,z+j):put(x+i,y+l,z+j,pick(leaves))
 # market direction boards
 for x,z in [(-18,5),(18,-5),(-8,-19),(8,20)]:
  pole(x,80,z,84,beam());put(x,85,z,lantern())
  for j,(f,(u,v)) in enumerate(dirs.items()):put(x+u,81+j,z+v,B('spruce_wall_sign',facing=f,waterlogged=False))
