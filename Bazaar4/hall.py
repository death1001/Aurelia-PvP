from ground import *
def face(a,b):return next(k for k,t in dirs.items() if t==(a,b))
def chest(f):return B('chest',facing=f,type='single',waterlogged=False)
def lect(f):return B('lectern',facing=f,has_book=True,powered=False)
def bookcase(f):return B('chiseled_bookshelf',facing=f,**{'slot_%d_occupied'%i:True for i in range(6)})
def rug(col):return B(col+'_carpet')
def wool(col):return B(col+'_wool')
def lampRing(x,h,z,r):
 pole(x,h,z,h+3,chain)
 for i in range(-r,r+1):
  for j in range(-r,r+1):
   if r-.6<hypot(i,j)<r+.45:
    put(x+i,h,z+j,chand if i*j else brass)
    if i*j==0:put(x+i,h-1,z+j,lantern(True))
   if not i*j and abs(i+j)<r:put(x+i,h,z+j,beam('x' if i else 'z'))
def fireplace(x,y,z):
 for i in range(-3,4):
  pole(x+i,y+1,z,y+5,B('bricks'));put(x+i,y+5,z+1,st('stone_brick',N,True))
  if abs(i)<=1:put(x+i,y+1,z+1,fire())
  else:pole(x+i,y+1,z+1,y+4,brick)
 for a in [-2,2]:put(x+a,y+6,z+1,lantern())
def roof(x,y,z,w,d,mat,tile,slope=1,along=False,warp=1):
 for u in range(-w-2,w+3):
  for b in range(-d-2,d+3):
   i,j=(b,u) if along else (u,b);W0,D0=(d,w) if along else (w,d)
   t=D0+2-abs(j)
   h=y+round(max(0,t-1)*slope*(.64+.36*t/(D0+2)))+int(abs(i)>W0 and warp)+int(abs(i)==W0+2 and j==0)
   f=(W if j>0 else E) if along else (N if j>0 else T)
   if abs(i)<=W0 and abs(j)<=D0 and abs(i)==W0:
    pole(x+u,y-1,z+b,h-1,beam() if j%4==0 else iv)
    if abs(j)%4==2 and h>y+4:pole(x+u,y+1,z+b,y+3,B('orange_stained_glass'))
   pole(x+u,max(y-1,h-2),z+b,h-1,mat if abs(i)<=W0 else dark)
   put(x+u,h,z+b,(brass if i%5==0 else mat) if j==0 else slab(tile) if t==0 else st(tile,f))
def guild():
 z=-65;y=81
 box(-22,79,-82,22,81,-48,brick)
 for i in range(-21,22):
  for j in range(-16,17):
   put(i,81,z+j,beam('z') if i%6==0 else wood)
   if abs(i)<=3:put(i,82,z+j,rug('yellow' if abs(i)==3 else 'red'))
   if abs(i)>12 or abs(j)>9:put(i,90,z+j,wood)
   if (abs(i)==13 and abs(j)<=10 or abs(j)==10 and abs(i)<=13):put(i,91,z+j,rail0)
   put(i,98,z+j,wood);put(i,105,z+j,wood)
 for f,(u,v) in dirs.items():
  w,d=(22,17) if v else (17,22)
  for a in range(-w,w+1):
   x=u*d+a*v;b=z+v*d-a*u
   for h in range(1,25):
    t=(h-1)%8
    val=beam() if a%6==3 or abs(a)==w else dark if h in (9,17,24) else pick(base) if h<4 else cross if t==7 else iv
    if a%6 in [0,1,5] and abs(a)<w-1 and t in (2,3,4,5,6):val=glass(f,'bottom' if t==2 else 'top' if t==6 else 'middle')
    put(x,y+h,b,val)
   if a%6==3:
    pole(x+u,81,b+v,105,beam());put(x+u,89,b+v,brass);put(x+2*u,88,b+2*v,support(f))
    put(x+u,104,b+v,gold)
 for x in (-13,13):
  for j in (-12,-6,0,6,12):
   pole(x,82,z+j,104,beam());put(x,83,z+j,brick)
   for h in [88,96,103]:
    for a in [-1,1]:
     put(x+a,h,z+j,support(E if a>0 else W));put(x+a,h+1,z+j,beam('x'))
    put(x,h,z+j,brass);put(x+(1 if x<0 else -1),h-1,z+j,lantern(True))
 for h in [97,104]:
  for j in range(-12,13,6):
   box(-21,h,z+j,21,h,z+j,beam('x'))
   for a in range(-12,13):
    if abs(a)>7:put(a,h-1-(abs(a)-8)//2,z+j,st('dark_oak',E if a>0 else W,True))
 for j in [-6,6]:lampRing(0,94,z+j,4)
 for h in [89,97,104]:
  for i in [-18,18]:
   for j in [-10,0,10]:put(i,h,z+j,lantern(True))
 for h in [81,90]:
  for s in [-1,1]:
   for i in range(9 if h==81 else 8):
    b=z+7-i
    for x in range(15,19):
     pole(s*x,h+i+2,b,h+i+4,0)
     put(s*x,h+1+i,b,st('spruce',N));put(s*x,h+i,b,dark)
    put(14*s,h+i+2,b,rail0);put(14*s,h+i+1,b,beam())
 for i in range(-15,16):
  pole(i,82,-80,87,dark)
  if i%5==0:pole(i,82,-79,87,beam());put(i,86,-78,lantern(True));put(i,87,-78,support(T))
  else:
   for h in (83,84,85):put(i,h,-79,board(T))
   put(i,82,-79,st('dark_oak',N,True))
 for b in range(-74,-53):
  put(8,82,b,counter(W));put(8,83,b,pick([coin,paper,candle,0,books]))
  if b%5==0:put(10,82,b,chest(W));put(7,82,b,lect(W))
 for j in range(-11,12,7):
  for x in range(-11,-4):
   put(x,82,z+j,desk(T));put(x,83,z+j,pick([mug,ale,roll,candle,fruit]))
   for s in [-1,1]:put(x,82,z+j+s,seat(N if s==1 else T))
 for i in range(-12,13,4):
  put(-21,86,z+i,trophy(E,pick(['bear','wolf','goat'])))
  put(21,86,z+i,trophy(W,pick(['bear','wolf','goat'])))
 fireplace(-17,81,-81)
 for x in range(-20,21):
  for h in [90,98]:
   for j in range(1,6):put(x,h+j,-81,bookcase(T) if j==2 and x%3==0 else B('bookshelf'))
  if x%5==0:put(x,96,-80,lantern(True))
 for x in range(-8,9):
  put(x,91,-78,desk(T));put(x,92,-78,globe if x in [-6,6] else pick([books,paper,candle]))
  if x%3==0:put(x,91,-77,seat(N))
 for x in range(-12,13):
  for b in range(-80,-49):
   put(x,99,b,rug('yellow' if abs(x)==12 or b%10==0 else 'red'))
   if b==-74 or b==-57:
    put(x,99,b,beam() if x%5==0 else B('bookshelf'))
    if abs(x)>2:pole(x,100,b,103,cross if x%3==1 else iv)
    else:put(x,99,b,0)
 for x in range(-6,7):
  put(x,99,-69,desk(T));put(x,100,-69,pick([books,paper,coin,globe,candle]));put(x,99,-68,sofa(N))
 for x in (-17,17):fireplace(x,98,-81)
 for i in [-8,0,8]:lampRing(i,102,-64,2)
 for x in range(-4,5):
  pole(x,82,-48,89-max(0,abs(x)-1),0);pole(x,82,-47,89-max(0,abs(x)-1),0)
  put(x,90-max(0,abs(x)-1),-47,gold if not x else dark)
 for s in [-1,1]:
  for a in range(8,12):
   pole(s*a,88+abs(a-10),-46,102,wool('red' if s<0 else 'blue'));put(s*a,103,-46,brass)
  for i in range(7):
   for j in range(12):
    if i<=min(6,1+j):
     put(s*i,91+j,-46,brass if i==min(6,1+j) or j==11 else wool('blue' if s<0 else 'red'))
 pole(0,92,-45,104,B('iron_block'));box(-3,100,-45,3,100,-45,gold);put(0,103,-45,gold)
 roof(0,106,z,22,17,B('deepslate_tiles'),'deepslate_tile',.92)
 roof(0,106,-57,8,10,B('waxed_oxidized_cut_copper'),'waxed_oxidized_cut_copper',1.45,True)
 for h in range(98,121):
  for i in range(-5,6):
   for j in range(-5,6):
    if max(abs(i),abs(j))==5:put(15+i,h,-59+j,beam() if abs(i*j)==25 else brick if h%6==0 else frame)
 for f,(u,v) in dirs.items():
  for j in range(-3,4):
   for h in range(-3,4):
    if hypot(h,j)<=3.4:put(15+6*u+j*v,115+h,-59+6*v-j*u,gold if hypot(h,j)>2.4 or j==0 and h>=0 or j==h and j<0 else B('black_concrete'))
 cone(15,121,-59,7,11,B('waxed_oxidized_cut_copper'))
 for x in range(-16,17):
  for b in range(-120,-87):
   r=hypot(x,b+104)
   if 10<r<=11.4:put(x,76,b,dark)
   if 12<r<17 and abs(x)>6:pole(x,77,b,77+int(r-12),wood);put(x,78+int(r-12),b,st('spruce',E if x>0 else W))
 for i in [-8,-4,0,4,8]:
  pole(i,77,-116,78,fence);put(i,79,-116,B('target',power=0))
  pole(i,77,-92,78,hay);put(i,79,-92,B('carved_pumpkin',facing=N))
  for a in [-1,1]:put(i+a,78,-92,fence)
 # direct rear stairs around notice wall
 for s in [-1,1]:
  for a in range(17,20):
   pole(a*s,82,-82,85,0)
   for j in range(6):
    pole(a*s,76,-83-j,80-j,brick);put(a*s,81-j,-83-j,st('stone_brick',T));pole(a*s,82-j,-83-j,85,0)

