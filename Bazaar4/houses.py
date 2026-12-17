from hall import *
def construct(i):
 name,x,z,w,d,f,h,Flo,t,k=A[i];u,v=F[f]
 if u:w,d=d,w
 front=face(u,v);back=face(-u,-v);right=face(v,-u);left=face(-v,u)
 def pos(a,b):return x+a*v+b*u,z-a*u+b*v
 def p(a,j,b,val):
  X,Z=pos(a,b);put(X,h+j,Z,val)
 def col(a,j,b,end,val):
  for m in range(j,end+1):p(a,m,b,val)
 def bed(a,j,b):
  for q,part in enumerate(['foot','head']):p(a,j,b-q,B('red_bed',facing=back,part=part,occupied=False,waterlogged=False))
 L=7 if k in ('nord','bard','bank','books','stable') else 6
 mat=B(['white_terracotta','stripped_spruce_wood','white_terracotta','stone_bricks','bricks','spruce_planks'][t],**({'axis':'y'} if t==1 else {}))
 tile=['dark_oak','deepslate_tile','waxed_oxidized_cut_copper','deepslate_brick','brick','spruce'][t]
 roofmat=[dark,B('deepslate_tiles'),B('waxed_weathered_cut_copper'),B('deepslate_bricks'),B('bricks'),wood][t]
 for a in range(-w,w+1):
  for b in range(-d,d+1):
   X,Z=pos(a,b);pole(X,min(h-2,Y(X,Z)),Z,h-1,pick(base));pole(X,h+1,Z,h+L*Flo,0)
   for j in range(Flo+1):
    if j==1 and k in ('bard','books','nord') and abs(a)<w-5 and abs(b)<d-4:
     if abs(a)==w-6 or abs(b)==d-5:p(a,L+1,b,rail0)
     continue
    p(a,j*L,b,beam('x' if v else 'z') if b%4==0 else wood)
 for j in range(Flo):
  y=j*L;r=int(j==0 and t in [0,2,4]);W0=w-r;D0=d-r
  for side in range(4):
   l,m=(W0,D0) if side<2 else (D0,W0);s=1 if side%2==0 else -1;dr=[front,back,right,left][side]
   for a in range(-l,l+1):
    def wall(J,o,val):
     A0,B0=(a,(m+o)*s) if side<2 else ((m+o)*s,a)
     p(A0,y+J,B0,val)
    stud=abs(a)==l or a%4==2
    if stud:wall(L-1,1,support(dr));wall(L,1,beam())
    if j==0 and side==0 and (abs(a)<2 or t==5 and not stud):continue
    for J in range(1,L):
     wall(J,0,beam() if stud else pick(base) if j==0 and J<3 else cross if t in [0,2] and J==L-1 else mat)
    if a%4==0 and abs(a)<l-1:
     for J in range(2,5):wall(J,0,glass(dr,('bottom','middle','top')[J-2],t in (2,3)))
     wall(1,1,slab('spruce',True));wall(5,1,st(tile,dr,True))
     if j:wall(2,1,B('potted_fern'))
    if t==0 and abs(a)%4==1:
     for J in [2,3]:wall(J,1,shutter(dr,s))
  for a in range(-w+4,w-2,5):
   for b in range(3-d,d-1,5):
    if j==0 and k in ('bard','books','nord') and abs(a)<w-5 and abs(b)<d-4:continue
    p(a,y+L-1,b,lantern(True));p(a,y+L,b,beam())
  def table(a,b,r,food):
   for m in range(-r,r+1):
    p(a+m,y+1,b,desk(front));p(a+m,y+2,b,pick(food))
    if m%2==0:
     for s in [-1,1]:p(a+m,y+1,b+s,seat(back if s>0 else front))
  for b in range(3-d,d-2,3):
   p(w-2,y+1,b,barrel);p(w-2,y+2,b,pick([candle,books,vase,fruit]))
  if j and k=='moon':
   for a in [-6,6]:
    for b in [-6,6]:
     for m in range(-4,5):
      if abs(m)>1:col(a+m,y+1,b-(3 if b>0 else -3),y+5,iv)
      col(a-4,y+1,b+m,y+5,frame)
     bed(a,y+1,b);bed(a+1,y+1,b);p(a-2,y+1,b,desk(front));p(a-2,y+2,b,books)
     col(a+3,y+1,b, y+3,barrel);p(a,y+5,b,lantern(True))
  elif j and k in ('nord','inn','clinic'):
   for a in range(1-w+4,w-2,4):
    bed(a,y+1,3-d);col(a+1,y+1,3-d,y+3,wool('blue'));p(a,y+1,5-d,rug('red'))
   table(0,4,3,[ale,mug,roll])
  elif k in ('bard','nord','moon','soup','grill','bread','inn'):
   if k=='bard':
    if not j:
     for a in range(-7,8):
      for b in range(1-d,1):
       if hypot(a,b+d-2)<7:p(a,1,b,wood)
     for a in [-4,0,4]:p(a,2,3-d,B('jukebox',has_record=False));p(a,3,3-d,candle)
     for a in [-6,5]:table(a,4,2,[mug,ale,candle])
    else:table(0,d-3,5,[ale,mug])
   elif k=='inn' and not j:
    for a in [-6,6]:
     for b in range(-9,9,2):p(a,1,b,sack);p(a,1,b+1,barrel)
   else:
    table(0,3,min(w-5,5),[mug,roll,ale,fruit])
    for a in range(4-w,w-2):
     p(a,y+1,2-d,stove(front) if a%3==0 else counter(front));p(a,y+2,2-d,pot(front) if a%3==0 else cutting(front) if a%3==1 else pick(crate))
     if k=='nord':col(a,1,1-d,4,barrel)
    for a in [-2,-1,0,1,2]:p(a,y+1,-2,sofa(front) if k=='moon' else counter(front));p(a,y+2,-2,0 if k=='moon' else ale)
    for a in range(-4,-1):
     col(a,y+1,3-d,y+5,B('bricks'));p(a,y+1,4-d,fire())
  else:other(k,j,y,w,d,p,col,table,bed,front,back,left,right)
 # continuous staircase
 for j in range(Flo-1):
  for q in range(L):
   for a in [2-w,3-w]:
    b=3-q;J=j*L+q+1
    col(a,J+1,b,J+4,0);p(a,J,b,st('spruce',back));p(a,J-1,b,dark)
  for a in range(2-w,6-w):
   for b in (4,3-L):col(a,j*L+1 if b==4 else (j+1)*L+1,b,(j if b==4 else j+1)*L+3,0)
 top=L*Flo
 roof(x,h+top+1,z,d if u else w,w if u else d,roofmat,tile,.81+i%5*.13,bool(u)^(i%3==1))
 if i%3!=2:
  a=(w//2)*(1 if i%2 else -1);X,Z=pos(a,d-3)
  roof(X,h+top,z if False else Z,5 if not u else 6,6 if not u else 5,roofmat,tile,1.3,not u)
  for b in range(d,d+3):
   for q in range(-3,4):
    p(a+q,L,b,wood);p(a+q,L+1,b,rail0 if b==d+2 else 0)
  for q in [-3,3]:p(a+q,L-1,d+1,support(front));p(a+q,L+1,d+1,rail0)
  for q in [-1,0,1]:col(a+q,L+1,d,L+3,0)
 if k in ('alchemy','books','star','clinic','bard','bank'):
  X,Z=pos(w-3,3-d)
  for a in range(-4,5):
   for b in range(-4,5):
    if 3.25<hypot(a,b)<4.45:
     pole(X+a,h+1,Z+b,h+top+6,brick if a*b else beam())
     if not a*b:pole(X+a,h+top+2,Z+b,h+top+5,B('cyan_stained_glass'))
  cone(X,h+top+7,Z,5,14,B('purple_terracotta') if k=='alchemy' else roofmat,3 if t==2 else 0)
 if k in ('smith','armor','nord','bread','grill','soup','moon'):
  col(-4,top,3-d,top+max(w,d)+2,B('bricks'));p(-4,top+max(w,d)+3,3-d,fire())
 for a in range(-4,5):
  for b in range(d+1,d+4):p(a,5-int(b>d+2),b,wool(['red','orange','cyan','purple','green','blue'][i%6] if a%2 else 'white'))
 for a in [-4,4]:col(a,1,d+3,4,fence)
 p(3,3,d+3,board(front));p(-3,3,d+3,lantern(True));p(3,1,d+2,pick(crate))
 for a in [-1,0,1]:
  for b in range(d-1,d+5):col(a,1,b,3,0)
def other(k,j,y,w,d,p,col,table,bed,front,back,left,right):
 def row(a,b,o):p(a,y+1,b,counter(front));p(a,y+2,b,o)
 if k in ('smith','armor'):
  for a in range(-4,5):
   col(a,y+1,2-d,y+5,brick)
   if abs(a)<=2:
    p(a,y+1,3-d,B('blast_furnace',facing=front,lit=True));p(a,y+2,3-d,fire());p(a,y+3,3-d,st('stone_brick',back,True))
   else:p(a,y+1,4-d,chest(front))
  for a in [-3,0,3]:
   p(a,y+1,1,B('anvil',facing=front));p(a,y+1,3,B('smithing_table'));p(a,y+1,-1,B('water_cauldron',level=3))
   p(a,y+1,5,B('grindstone',face='floor',facing=front))
  if not j:
   for a in [5,6]:p(a,1,d+2,stove(front));p(a,2,d+2,fire())
 elif k in ('herb','alchemy','clinic'):
  for a in range(4-w,w-1):
   row(a,2-d,pick([potion,potion,B('potted_red_mushroom'),vase]))
   p(a,y+4,2-d,herbs);p(a,y+5,2-d,beam())
  if k=='clinic':
   for a in [-6,-2,2,6]:
    bed(a,1,2);col(a+1,1,1,4,wool('white'));p(a,1,4,lantern())
   col(0,1,3-d,4,gold)
   for a in [-1,1]:p(a,3,3-d,gold)
  else:
   table(0,2,2,[books,paper,potion])
   for a in [-2,0,2]:
    p(a,y+1,-2,B('water_cauldron',level=3));p(a,y+1,-4,B('brewing_stand',has_bottle_0=False,has_bottle_1=False,has_bottle_2=False))
   for a in range(-4,5):
    for b in range(4,8):
     p(a,y+L0(j),b,B('green_stained_glass'))
 elif k in ('books','enchant','star'):
  for a in range(1-w,w):
   for l in range(1,6):p(a,y+l,1-d,bookcase(front) if a%3==0 and l==2 else B('bookshelf'))
  for b in range(2-d,d-1):col(w-2,y+1,b,y+4,B('bookshelf'))
  if not j:
   for a in range(-4,5):
    for b in range(-4,5):
     if 3<hypot(a,b)<4.4:p(a,0,b,light if a*b else gold)
   p(0,1,0,B('enchanting_table'))
   for a in [-3,3]:
    for b in [-3,3]:p(a,4,b,candle)
  else:table(0,d-3 if k=='books' else 0,3,[globe,books,paper,candle])
  if k=='books':
   route=[(-2,-2),(-1,-2),(0,-2),(1,-2),(2,-2),(2,-1),(2,0),(2,1),(2,2),(1,2),(0,2),(-1,2),(-2,2),(-2,1),(-2,0),(-2,-1)]
   col(5,y+1,0,y+7,beam())
   if j<2:
    for m in range(17):
     a,b=route[(m+j*8)%16];h=y+round(m*7/16)
     col(a+5,h+1,b,h+3,0);p(a+5,h,b,wood)
     p(5+round(a/2),h,round(b/2),beam())
 elif k in ('stable','broom','post'):
  if k=='stable':
   for b in range(3-d,d-2,5):
    for a in range(2,w-1):
     col(a,y+1,b,y+2,fence);p(a,y+1,b+1,hay)
    p(2,y+1,b+2,B('water_cauldron',level=3));col(3,y+1,b+3,y+3,fence)
  elif k=='broom':
   for a in range(-4,5,2):
    col(a,y+1,-3,y+1,hay);col(a,y+2,-3,y+4,fence);p(a,y+5,-3,brass)
   table(0,3,2,[mug,vase,globe])
  else:
   table(0,0,3,[globe,paper,books]);p(0,y+3,1-d,clock(front))
   for a in range(-4,5):col(a,y+1,2-d,y+2,barrel)
 elif k=='bank':
  if j==0:
   for a in range(-8,9):
    row(a,0,pick([coin,books,paper]))
    if a%3==0:col(a,2,0,5,rail('iron_bars'))
    p(a,1,3-d,chest(front));p(a,2,3-d,gold)
    col(a,1,5-d,5,B('iron_block') if abs(a)>1 else B('blackstone'))
  else:
   for a in range(-8,9):
    for b in range(-6,9):
     r=hypot(a,b+4)
     if b>=-4 and 4<=r<10:
      t=int((r-4)/2);col(a,y+1,b,y+t,wood)
      if int(r)%2==0:p(a,y+t+1,b,st('dark_oak',front))
   p(0,y+1,-5,lect(front))
   for a in [-3,3]:p(a,y+1,-5,gold);p(a,y+2,-5,B('diamond_block'))
 else:
  for a in range(4-w,w-1):
   row(a,-2,cloth if k=='cloth' else pick(crate+[sack]))
   for l in range(1,4):p(a,y+l,2-d,pick(crate) if k=='supply' else wool(pick(['blue','green','purple','red'])) if k=='cloth' else barrel)
  for a in [-3,3]:
   p(a,y+1,3,B('loom',facing=front) if k=='cloth' else B('cauldron') if k=='hide' else sack)
   if k=='hide':col(a,y+2,3,y+4,wool('brown'))
def L0(j):return 6
