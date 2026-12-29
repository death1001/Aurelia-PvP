from pathlib import Path
import math,json,collections
from nbtlib import File,Compound,List,Int,String,IntArray
P=Path(__file__).resolve().parent
D={}
S='polished_blackstone_bricks'; B='polished_blackstone'; T='chiseled_polished_blackstone'; G='gold_block'; R='red_nether_bricks'; C='crimson_planks'; L='ochre_froglight'; H='shroomlight'; N='netherite_block'
def setb(x,y,z,b,props=None):
 assert -20<=x<=20 and 0<=y<18 and -20<=z<=20
 D[(x,y,z)]=(b,tuple(sorted((props or {}).items())))
def mark(x,y,z,b):setb(x,y,z,b)
def metric(x,z):return max(abs(x),abs(z),(abs(x)+abs(z))/1.414213562)
def ring(x,z,r):return abs(math.hypot(x,z)-r)<.56
def ray(x,z,n=8,w=.32):
 a=math.atan2(z,x); return abs(math.sin(a*n/2))*math.hypot(x,z)<w
# Full octagonal tectonic shell, stepped domed ceiling; foundation and floor are unbroken.
for z in range(-20,21):
 for x in range(-20,21):
  m=metric(x,z); r=math.hypot(x,z);a=math.atan2(z,x)
  if m>20:continue
  for y in range(18):
   # roof at y=16/17 crown, springing wall at y=10
   limit=17.7 if y<=10 else (17.7*math.sqrt(max(0,1-((y-10)/7.8)**2)))
   if y==0:mark(x,y,z,B)
   elif y==1:
    b=S if ((x//3+z//3)%2) else B
    if r<4.2:b=N
    if ring(x,z,5) or ring(x,z,15) or (5.6<r<14.4 and ray(x,z,8,.40)):b=G
    if 8<r<13.6 and ray(x,z,16,.20) and not ray(x,z,8,.4):b=T
    for sx in [-12,12]:
     rr=math.hypot(x-sx,z)
     if rr<1.55:b=L if (abs(x-sx)+abs(z)<2) else G
     elif 2.1<rr<3.15:b=G
    if m>=17.6:b=T
    if m>=16.5 and (x%5==0 or z%5==0) and m<17.6:b=H
    mark(x,y,z,b)
   elif y>=17 or m>=limit:
    # not extending beyond the stone octagon, interior exposed surfaces use ornamented voussoirs.
    b=S
    rib=abs(math.sin(a*8))*max(1,r)<.92
    if y>=11 and rib:b=B if y%3 else G
    if y>=11 and r<2.1:b=L if y==16 and r<1.2 else G
    if y<=10:
     if y in (2,10):b=B
     if y in (3,9):b=G
     if y in (4,5,6,7,8):
      # recess in every wall panel with tall red fabric-like pilasters, patterned stone arches
      u=(x if abs(z)>=abs(x) else z); bay=(u+18)%6; d=abs(bay-3)
      if d==0 or (y==8 and d<=2):b=T
      elif d==1 and y==7:b=G
      elif y in (4,5,6,7):b=R if y in (4,7) else C
      if y==5 and d==1:b=H
    mark(x,y,z,b)
   else:mark(x,y,z,'air')
# Decorative ribs on the wall only, preserve radius >=16 flat field and vertical clearance.
for i in range(16):
 t=math.tau*i/16
 m=metric(math.cos(t),math.sin(t))
 x=round(17.3*math.cos(t)/m);z=round(17.3*math.sin(t)/m)
 for y in range(2,11):
  b=T if y in (2,4,8,10) else B
  if y in (3,9):b=G
  if y in (5,7):b=H
  if metric(x,z)>=16.3:mark(x,y,z,b)
# Eclipse medallions on north and south walls, exactly flush with inward wall face.
for zz in [-18,18]:
 for xx in range(-7,8):
  for yy in range(3,10):
   dx=xx;dy=yy-6;r=math.hypot(dx,dy)
   if r<2.4:b=N
   elif r<3.3:b=G
   elif r<6 and (abs(dx)<=.1 or abs(dy)<=.1 or abs(abs(dx)-abs(dy))<.1):b=G
   elif abs(dx)>=6 and yy==5:b=L
   else:b=R if abs(dx)%2==0 else C
   mark(xx,yy,zz,b)
# preserve north/south relief on visible plane one cell inside shell, from y=3 upward only; flat clear combat.
for zz in [-17,17]:
 for xx in range(-4,5):
  for yy in range(3,10):
   r=math.hypot(xx,yy-6)
   if r<=2.5:mark(xx,yy,zz,N)
   elif r<=3.45:mark(xx,yy,zz,G)
# Ornament the actually exposed underside (rather than concealed shell blocks)
for z in range(-17,18):
 for x in range(-17,18):
  r=math.hypot(x,z)
  for y in range(11,18):
   if D.get((x,y-1,z),('',))[0]=='air' and D.get((x,y,z),('',))[0] not in ('','air'):
    if r<1.6:mark(x,y,z,L)
    elif r<2.7:mark(x,y,z,G)
    elif ray(x,z,8,.72):mark(x,y,z,L if round(r)%5==0 else G)
    elif ring(x,z,10):mark(x,y,z,H if (abs(x)+abs(z))%5==0 else T)
    break
# Embers in the eight crown tips prevent hostile-mob spawning in the otherwise dark central ring.
for x,z in [(5,0),(-5,0),(0,5),(0,-5),(4,3),(-4,3),(4,-3),(-4,-3)]:mark(x,1,z,L)
# Wide flat center and each spawn clear six vertical blocks; no hazard/stateful blocks.
for x,z in [(0,0),(-12,0),(12,0)]:
 for dx in (-1,0,1):
  for dz in (-1,0,1):
   assert D[(x+dx,1,z+dz)][0]!='air'
   for y in range(2,8):assert D[(x+dx,y,z+dz)][0]=='air'
# Every open cell is enclosed; all floor air reachable horizontally from center.
A={p for p,b in D.items() if b[0]=='air'}
for x,y,z in A:
 for dx,dy,dz in [(1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)]:
  assert (x+dx,y+dy,z+dz) in D or metric(x+dx,z+dz)>20,(x,y,z)
 assert y>=2
floor={ (x,z) for x,y,z in A if y==2}
seen={(0,0)};pending=[(0,0)]
while pending:
 x,z=pending.pop()
 for p in [(x+1,z),(x-1,z),(x,z+1),(x,z-1)]:
  if p in floor and p not in seen:seen.add(p);pending.append(p)
assert seen==floor
palette=sorted(set(D.values())); index={p:i for i,p in enumerate(palette)}
pal=[]
for b,pr in palette:
 c=Compound({'Name':String('minecraft:'+b)})
 if pr:c['Properties']=Compound({k:String(v) for k,v in pr})
 pal.append(c)
blocks=[Compound({'pos':List[Int]([x+20,y,z+20]),'state':Int(index[b])}) for (x,y,z),b in sorted(D.items())]
root=File({'DataVersion':Int(3465),'size':List[Int]([41,18,41]),'palette':List[Compound](pal),'blocks':List[Compound](blocks),'entities':List[Compound]()},gzipped=True)
root.save(P/'tribunal.nbt')
report={'origin':[14652,-36,-2180],'max':[14692,-19,-2140],'floor_y':-35,'spawns':[[14660.5,-34,-2159.5,-90,0],[14684.5,-34,-2159.5,90,0]],'footprint_cells':len(floor),'blocks':len(D),'air':len(A),'states':dict(collections.Counter(b[0] for b in D.values()))}
(P/'geometry.json').write_text(json.dumps(report,indent=2),encoding='utf8')
print(json.dumps(report,indent=2))
