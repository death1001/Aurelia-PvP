from terrain import *
import random
random.seed(17)
gates.update({0:14208,1:-2880,6:14208,4:14944})
B=json.load(open('blocks.json'));pal=[None]
def block(name,**kw):
 if name=='ochre_froglight':kw['axis']='y'
 s=B[name]
 if 'variants' in s:
  assert any(all(not x or kw.get(x.split('=')[0])==x.split('=')[1] for x in v.split(',')) for v in s['variants']),name
 pal.append(('minecraft:'+name,kw));return len(pal)-1
air,brick,crack,cob,stone,andes,pol,cut,wood,dark,glow,warm,black,light,barrel=[block(n) for n in 'air stone_bricks cracked_stone_bricks cobblestone stone andesite polished_andesite chiseled_stone_bricks spruce_planks dark_oak_planks glowstone ochre_froglight black_stained_glass light_gray_stained_glass crafting_table'.split()]
log=block('stripped_spruce_log',axis='y')
lamp=block('lantern',hanging='false',waterlogged='false')
sl=block('stone_brick_slab',type='bottom',waterlogged='false')
top=block('stone_brick_slab',type='top',waterlogged='false')
dirs=['east','south','west','north']
def conn(name,h):
 return block(name,waterlogged='false',**{d:str((j%2==0)==h).lower() for j,d in enumerate(dirs)})
fence=[conn('spruce_fence',h) for h in [False,True]]
bars=[conn('iron_bars',h) for h in [False,True]]
lad=block('ladder',facing='south',waterlogged='false')
stairs={d:block('stone_brick_stairs',facing=d,shape='straight',half='top',waterlogged='false') for d in dirs}
C={}
def col(x,z):
 k=x//16,z//16
 if k not in C:C[k]=np.zeros((16,16,352),np.uint16)
 return C[k][z%16,x%16]
noise=np.random.default_rng(192).choice([brick,crack,cob,andes,stone],(347,368),p=[.79,.055,.035,.08,.04]).astype(np.uint16)
def fill(c,x,z,l,h):
 c[l:h]=noise[(x*11+z*23)%347,l:h]
 if (x//3+z//3)%7==1:c[l+5:h:17]=cob
T={};R=[];height={};nodes=[]
for i,(a,b,L,pos,h) in enumerate(edges):
 piv=[a,a+L]
 if i in gates:piv[1:1]=[gates[i]-23,gates[i]+23]
 ts=set(piv)
 for j,k in zip(piv,piv[1:]):
  n=max(1,round((k-j)/98))
  ts.update(round(j+(k-j)*m/n) for m in range(1,n))
 for t in ts:
  X=pos(t);T.setdefault(X,[]).append((i,t))
 for t in range(a,a+L+1):
  X=pos(t);r=min(abs(t-u) for u in ts)
  level=max(62,max(ground(*pos(t,d))for d in range(-8,9)))+56
  height[X]=max(height.get(X,0),level)
  if t>a:nodes.append((pos(t-1),X,int(r>14 and t%4==0)))
 R.append(ts)
for _ in range(4):
 for A,D,k in nodes:height[D]=max(height[D],height[A]-k)
 for A,D,k in nodes[::-1]:height[A]=max(height[A],height[D]-k)
assert all(abs(height[a]-height[b])<=k for a,b,k in nodes)
print('deck',min(height.values()),max(height.values()),len(T))
for i,(a,b,L,pos,h) in enumerate(edges):
 for t in range(a,a+L+1):
  Y=height[pos(t)];u=t%12;g=t-gates.get(i,99999)
  for d in range(-9,10):
   x,z=pos(t,d);c=col(x,z);m=abs(d);l=max(3,ground(x,z)-4);foot=max(l+3,65);mid=Y-27
   if m<=5:
    if m==5:fill(c,x,z,l,Y)
    else:c[l:Y]=brick
    c[Y]=wood if m<4 else dark if m==4 else pol
    c[Y+1:Y+6]=air
    if m==5:
     c[Y+1]=brick;c[Y+2]=fence[h]
     if t%4==0:c[Y+1:Y+4]=[cut,pol,lamp]
     if t%4==2:c[Y+1]=pol
     for y in range(Y-10,foot+2,-10):
      if (u+(y-Y)//10*4)%12 in (4,5):c[y]=top;c[y-1]=sl
   elif m==6:
    fill(c,x,z,l,foot+3);c[foot+3]=sl
    c[mid:mid+2]=[pol,sl];c[Y-2:Y+1]=[brick,pol,brick]
    if t%2==0:c[Y-3]=stairs[dirs[(2 if d>0 else 0)+(1 if h else 0)]]
    if u in (11,0,1):
     fill(c,x,z,l,Y-2);c[mid]=pol;c[Y-4]=cut
     if u==0:c[mid+2:Y-5]=log;c[Y-7]=warm
    if u in (2,10):c[mid-3:mid]=brick
    if u in (3,9):c[mid-1]=brick
    if u==6:c[mid+2:mid+5]=[cut,warm,sl]
   elif u in (11,0,1):
    end=(mid if m==7 else foot+7 if m==8 else foot+2)
    fill(c,x,z,l,end);c[end:end+2]=[pol,sl]
    if m==7:c[mid-3]=cut
   if m==6 and Y-foot>83:
    for line in range(Y-55,foot+8,-26):
     c[line:line+2]=[pol,sl]
     if u in (11,0,1):c[line-1:line+3]=[brick,cut,brick,sl]
     if u==6:c[line+2:line+5]=[cut,warm,sl]
   if abs(g)<=11 and 5<=m<=6:
    c[Y-38:Y-4]=brick if m==5 else air
    if m==5:
     for v in range(-12,13):
      if abs(g)<=1 or (abs(g)<=6 and abs(v-3)<=1) or abs(g)==8 and abs(abs(v)-6)<2:
       c[Y-21+v]=glow
    elif abs(g) in (1,9):c[Y-34:Y-8]=log
    elif abs(g)<=6:c[Y-18]=dark
print('curtain',len(C))

water=block("water",level="0")
visits=[];roads=[]
for i,g in gates.items():
 a,b,L,pos,h=edges[i];Y=height[pos(g)];sea=i==4
 F={0:92,1:91,6:77,7:70,4:62}[i]
 for w in range(-12,13):
  q=abs(w);roof=F+15+int(math.sqrt(max(0,100-q*q)))
  for d in range(-28,29):
   x,z=pos(g+w,d);c=col(x,z);m=abs(d)
   if q<=9 and not sea:
    G=ground(x,z);y=round(F+(max(63,ground(*pos(g+(0 if q<8 else w),28 if d>0 else -28)))-F)*max(0,m-14)/14)
    c[max(4,min(y,G)-3):y]=brick;c[y]=pol if q in (0,8) else cut if m%4==0 and q==7 else brick
    c[y+1:max(G+4,y+9)]=air
    if w==0:roads.append((x,y,z))
   if sea and q<=9 and m<=10:
    c[56:63]=water;c[63:74]=air
   if m>8:continue
   if q<=9:
    c[F+1:roof]=air
    if m<=7:
     c[roof:roof+2]=pol if m in (4,7) else brick
     if m==6:c[roof+2:roof+4]=cut
     if m==4 and w%2==0:c[roof-3:roof]=log
     if m in (1,6) and q%4==0:c[roof]=warm
   else:
    fill(c,x,z,max(4,ground(x,z)-4),F+19)
    c[F+18:F+20]=[cut,sl]
    if m==7:c[F+1:F+16]=log
    if m==8 and q==11:c[F+7:F+10]=[cut,warm,sl]
   if m==6 and q<=10 and roof+4<Y-35:c[roof+4:Y-35]=brick
 visits.append((*pos(g),F+1,Y+1))
print('gates',visits)
doors=[]
for (X,Z),locs in T.items():
 Y=height[X,Z];special=len(locs)>1 or any(abs(t-gates.get(i,99999))==23 for i,t in locs)
 roof=Y+(23 if special else 15)
 openways=set()
 for i,t in locs:
  a,b,L,pos,h=edges[i]
  for r in [-1,1]:
   if a<=t+r<=a+L:openways.add((r,0) if h else (0,r))
 options=[(dx,dz) for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)) if (dx,dz) not in openways]
 dx,dz=min(options,key=lambda r:(X+50*r[0]-14304)**2+(Z+50*r[1]+2352)**2)
 F=max(63,ground(X+10*dx,Z+10*dz))
 F=min(Y-10,F)
 doors.append((X,Z,F,Y,roof,dx,dz))
 for u in range(-11,12):
  for v in range(-11,12):
   x,z=X+u,Z+v;c=col(x,z);m=max(abs(u),abs(v));q=min(abs(u),abs(v))
   side=(u//m,0) if m and abs(u)==m else (0,v//m) if m else (0,0)
   l=max(3,min(F,ground(x,z))-4)
   if m<=9:
    c[l:roof+6]=air;c[l:F]=brick
    if m>=8:
     fill(c,x,z,l,roof)
     if q==8:c[F+3:roof-3]=log
     for y in (F+2,Y-26,Y-3,Y+8,roof-4):
      if y>F:c[y]=pol
     for y in list(range(Y-6,F+5,-9))+list(range(Y+4,roof-3,8)):
      if q in (3,4):c[y:y+2]=[sl,top]
      if q==0:c[y]=cut
     if side in openways and q<=2:
      c[Y]=wood;c[Y+1:Y+7-(q==2)]=air
     if side==(dx,dz) and q<=2:
      c[F]=pol;c[F+1:F+7-(q==2)]=air
    else:
     c[F]=wood
     for y in range(Y-10,F+5,-10):c[y]=dark if u%5==0 else wood
     c[Y]=wood if m<6 else dark
     if q==6:
      c[F+1:roof]=log
      for y in range(Y-8,F,-10):c[y]=warm
      c[Y+3]=warm
     if m==7 and q==0:
      for y in range(Y-7,F+5,-10):c[y]=warm
     if m==6 and q in (3,4) and v>0:c[Y+1]=barrel if q==4 else dark
     if v==-6 and u==5:c[F+1:roof+1]=log
     if v==-5 and u==5:c[F+1:roof+1]=lad
     if m==4 and q==4:c[Y+5:roof]=log;c[Y+4]=warm
   if m==10:
    if side not in openways or q>=7:
     fill(c,x,z,l,F+3);c[F+3]=sl
     if q>=8:
      fill(c,x,z,l,roof-3);c[Y-3]=cut;c[Y+2:roof-4]=log
     if side==(dx,dz) and q<=2:c[F]=pol;c[F+1:F+7]=air
    for y in ([Y] if side in openways else [F] if side==(dx,dz) else []):
     if q==3:c[y+1:y+7]=log
     if q<=3:c[y+6:y+8]=[dark,sl]
     if q==4:c[y+2:y+4]=[cut,lamp]
    if q%2==0:c[roof-4:roof-2]=[brick,cut]
    c[roof-2:roof]=[brick,pol]
   if m==11:
    c[roof-1:roof+2]=[pol,brick,brick]
    if q%3==2:
     c[roof+1:roof+4]=[cut,brick,sl if q!=11 else lamp]
    else:c[roof+2]=sl
   elif not (v==-5 and u==5):c[roof]=wood if m<9 else brick
   if m==9 and q==0:c[roof+1:roof+3]=[cut,lamp]
 for r in range(11,17):
  for w in range(-2,3):
   x,z=X+dx*r+dz*w,Z+dz*r+dx*w;c=col(x,z);g=ground(x,z)
   f=round(F+np.clip(ground(X+dx*16,Z+dz*16)-F,-5,5)*(r-11)/5)
   c[max(3,min(g,f)-3):f]=brick;c[f]=pol;c[f+1:max(g+3,f+6)]=air
for x in range(13310,13315):
 for z in range(-1694,-1685):col(x,z)[:44]=0
# continuous walk check
for A,D,k in nodes:
 for X in (A,D):
  c=col(*X);y=height[X];assert c[y]>1 and not (c[y+1:y+4]>1).any(),(X,y,c[y:y+5])
for x,y,z in roads:assert col(x,z)[y]>1 and not (col(x,z)[y+1:y+4]>1).any()
for x,z,f,y,r,dx,dz in doors:
 assert all(col(x+5,z-5)[f+1:r+1]==lad)
json.dump([visits,doors],open('points.json','w'))
C={k:c for k,c in C.items() if c.any()}
print(len(C),sum(np.sum(c>1) for c in C.values()))
pickle.dump((pal,C),open('wall','wb'),protocol=5)

