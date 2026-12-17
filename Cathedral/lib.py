from check import *
import math,random,collections
from math import sin,cos,pi,hypot,sqrt
rng=random.Random(617);pick=rng.choice;rd=rng.randint
S=json.load(open('states.json'));L=json.load(open('loot.json'))
ox,oy,oz=13680,384,-2304
V=np.zeros((288,480,288),np.uint16)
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
def put(x,y,z,b):V[y+32,z+240,x+144]=b
def at(x,y,z):return int(V[y+32,z+240,x+144])
def box(l,h,a,r,k,b,v):
 if r>=l and k>=h and b>=a: V[h+32:k+33,a+240:b+241,l+144:r+145]=v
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
