from check import *
import math,random,collections
from math import sin,cos,pi,hypot,sqrt
rng=random.Random(617);pick=rng.choice;rd=rng.randint
geo=json.load(open('geometry.json'));S=json.load(open('states.json'));L=json.load(open('loot.json'))
ox,oy,oz=14845,652,-2816
V=np.zeros((384,272,448),np.uint16)
pal=[('minecraft:air',{})];keys={}
dirs={'north':(0,-1),'east':(1,0),'south':(0,1),'west':(-1,0)}
N,E,T,W=dirs
ap='architects_palette:';db='decorative_blocks:';sup='supplementaries:';ff='fantasyfurniture:decorations/';hc='handcrafted:'
def B(n,**d):
 if ':' not in n:n='minecraft:'+n
 p={k:str(v).lower() for k,v in d.items()};key=(n,tuple(sorted(p.items())))
 if key not in keys:
  assert n in S and (n in L or n.startswith('minecraft:')),(n,'missing')
  j=S[n]
  if 'variants' in j:
   assert any(all(not t or p.get(t.split('=')[0])==t.split('=')[1] for t in v.split(',')) for v in j['variants']),(n,p)
  if 'multipart' in j:
   for u in j['multipart']:
    for k in u.get('when',{}):
     if k not in ('AND','OR'):assert k in p,(n,k)
  keys[key]=len(pal);pal.append((n,p))
 return keys[key]
def put(x,y,z,b):V[y+240,z+144,x+224]=b
def at(x,y,z):return int(V[y+240,z+144,x+224])
def box(l,h,a,r,k,b,v):
 if r>=l and k>=h and b>=a: V[h+240:k+241,a+144:b+145,l+224:r+225]=v
def pole(x,y,z,t,b):box(x,y,z,x,t,z,b)
def slab(n='spruce',top=False):return B(n+'_slab',type='top' if top else 'bottom',waterlogged=False)
def st(n,f,top=False):return B(n+'_stairs',facing=f,half='top' if top else 'bottom',shape='straight',waterlogged=False)
def beam(axis='y'):return B(db+'spruce_beam',axis=axis)
def lantern(h=False):return B(ap+'nether_brass_lantern',hanging=h,waterlogged=False)
def support(f):return B(db+'spruce_support',up=True,vertical='big',horizontal='big',waterlogged=False,facing=f)
def leaf(n):return B(n+'_leaves',persistent=True,distance=7,waterlogged=False)
def rail(n=ap+'spruce_railing',**kw):return B(n,waterlogged=False,**{k:kw.get(k,False) for k in dirs})
rail0=rail();fence=rail('dark_oak_fence')
gold=B(ap+'gilded_sandstone');brass=B('waxed_cut_copper');wood=B('spruce_planks');dark=B('dark_oak_planks');iv=B(sup+'daub');cross=B(sup+'daub_cross_brace');frame=B(sup+'daub_frame')
rock=[B(i) for i in 'stone andesite tuff dripstone_block granite brown_terracotta gray_terracotta cobblestone mossy_cobblestone'.split()]
brick=B('stone_bricks');base=[brick,brick,B('cracked_stone_bricks'),B('andesite'),B('polished_andesite'),B('mossy_stone_bricks')]
chain=B('chain',axis='y',waterlogged=False);light=B('ochre_froglight',axis='y');log=B('dark_oak_wood',axis='y')
leaves=[leaf(i) for i in ['oak','azalea','oak','spruce','flowering_azalea']]
def drop(x,y,z,h):
 for i in range(h):
  if at(x,y-i,z):break
  put(x,y-i,z,B('cave_vines',age=25,berries=True) if i==h-1 or at(x,y-i-1,z) else B('cave_vines_plant',berries=rd(0,3)==0))
def ball(x,y,z,r,a,c,v,fluff=False):
 for j in range(-a,a+1):
  for k in range(-c,c+1):
   for i in range(-r,r+1):
    q=(i/(r+.36))**2+(j/(a+.36))**2+(k/(c+.36))**2
    if fluff:
     if q<.22 or q>1.25 or rng.random()<.12+max(0,q-.7)*1.4 or at(x+i,y+j,z+k):continue
     put(x+i,y+j,z+k,v if rd(0,5) else pick(leaves))
    elif q<=1:put(x+i,y+j,z+k,v)
def limb(P,r,v=log):
 for a,b in zip(P,P[1:]):
  n=max(abs(i-j) for i,j in zip(a,b))*2 or 1
  for s in range(n+1):
   x,y,z,w=[round(i+(j-i)*s/n) for i,j in zip(a,b)]
   ball(x,y,z,w,w,w,v)
def flag(x,y,z):
 pole(x,y,z,y+7,beam());put(x,y+8,z,gold)
 for i in range(1,8):
  for k in range(3+(i%3==0)):
   put(x+i,y+7-k-(i//4),z+(i in (3,4,5)),B('yellow_wool' if i==2 and k==1 else 'red_wool'))
def floorY(x,z):
 return round(10+1.8*sin(x*.055)+1.3*cos(z*.16+x*.05)+sin(z*.21-x*.11))
def isle():
 for x in range(-207,208):
  for z in range(-95,18):
   d=math.hypot(x/204,(z+38+4*sin(x*.038))/49)+.027*sin(x*.12+z*.09)+.019*cos(z*.18-x*.07)+.011*sin(x*.43+z*.28)
   if d>1.02:continue
   top=floorY(x,z);thick=11+42*(1-d)+max(0,*[h-1.5*hypot(x-u,1.25*(z-v)) for u,v,h in [(-18,-33,147),(27,-29,121),(-76,-48,89),(99,-28,75),(-137,-32,52),(149,-34,54),(58,-57,91)]])
   bot=top-round(thick+5*sin(x*.21+z*.09)+3*cos(x*.4-z*.29)+rd(-2,2))
   fault=round(5*sin(x*.058+z*.021))+((x+z//3)//39%3)*4
   yy=np.arange(bot,top);t=(yy-round(.174*x+.032*z)-fault)%26
   out=np.array(rock)[np.select([t<2,t<6,t<9,t<14,t<15,t<23],[6,2,4,3,5,0],1)]
   groove=(np.maximum(0,4-abs(t-4))*1.6+np.sin(yy*.41+x*.14)*1.3)
   out[(yy<top-3)&(groove>(1.025-d)*105+(top-yy)*.065)]=0
   V[bot+240:top+240,z+144,x+224]=out
   pole(x,top-2,z,top-1,B('dirt'));put(x,top,z,B('grass_block',snowy=False) if rd(0,7) else B('moss_block'))
   if rd(1,6)==1:put(x,top+1,z,B(pick(['grass']*7+['allium','cornflower','azure_bluet','oxeye_daisy','poppy','fern'])))
   if d>.88 and rd(0,6)==0:drop(x,bot-1,z,rd(3,15))
   if d>.94 and rd(0,14)==0:
    for i in range(rd(4,24)):put(x,top-i,z,log)
   if d>.84:
    for y in range(bot+1,top-2):
     if not at(x,y,z) and at(x,y-1,z) and rd(0,2)==0:put(x,y,z,pick([slab('andesite'),st('stone',pick(list(dirs))),slab('cobblestone')]))
 for j in range(24):
  x=rd(-159,159);z=rd(-65,-11);y=rd(-178,-72);r=rd(3,11);skew=rng.uniform(-.48,.55)
  for i in range(rd(3,7)):
   X=x+rd(-r,r);Z=z+rd(-r,r);Y=y+rd(-r,r);u=rd(2,r);v=rd(2,r);h=rd(3,2*r)
   for k in range(-h,h//2+1):
    t=max(.15,1-abs(k)/(h*(1.1 if k<0 else .65)))
    ball(X+round(k*skew),Y+k,Z+k//5,round(u*t),0,round(v*t),rock[((k+X//3)//3)%5])
   drop(X-round(h*skew),Y-h-1,Z-h//5,rd(2,9))
def garden():
 for side in [-1,1]:
  x=side*56
  limb([(x,0,-38,11),(x-side*9,31,-38,9),(x+side*6,49,-37,6),(x+side*13,58,-32,4)],0)
  for k in range(10):
   a=k*.628;dx=round(30*cos(a));dz=round(28*sin(a))
   limb([(x,20,-38,6),(x+dx//2,11,-38+dz//2,4),(x+dx,4,-38+dz,2),(x+dx+3,-13,-38+dz,0)],0)
 for n,c,x1,z1,y1,x2,z2,y2,m in geo:
  if 'lobes' not in n or not c.startswith('03'):continue
  x=round(x1+x2);z=-round(z1+z2);s=1 if x>0 else -1
  z=min(-15,z);y=max(30,round(y1+y2)+9)
  u=s*56;h=min(y-19,39)
  limb([(u-s*6,h,-38,5),((u+x)//2,h+(y-h)//2+5,(z-38)//2,4),((u+3*x)//4,y-6,z-4,2),(x,y,z,1)],0)
  for j in range(12):
   a=j*2.4;r=rd(6,22);p=x+round(cos(a)*r);q=z+round(sin(a)*r*.69);t=y+rd(-4,8)
   limb([(x,y,z,2),((x+p)//2,y-2,(z+q)//2,1),(p,t,q,0)],0)
   ball(p,t+1,q,rd(5,10),rd(3,6),rd(5,9),pick(leaves[:4]),True)
   if j%3==0:drop(p,t-5,q,rd(3,9))
 for i in range(48):
  x=pick([-1,1])*rd(104,181);z=rd(-69,-9);y=floorY(x,z)
  if not at(x,y,z) or abs(z+36)<7 or abs(x+160)<11:continue
  limb([(x,y,z,1),(x+1,y+6,z,1),(x+5,y+10,z,0)],0)
  for k in range(5):ball(x+rd(1,8),y+rd(9,13),z+rd(-4,4),4,3,4,pick(leaves),True)

