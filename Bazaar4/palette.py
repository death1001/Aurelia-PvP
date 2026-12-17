from lib import *
from plan import *
def deco(n,**state):return B(ff+n,facing=T,waterlogged=False,**state)
def seat(f):return B(hc+'spruce_chair',color='red',facing=f,waterlogged=False)
def desk(f):return B(hc+'spruce_desk',color='brown',facing=f,waterlogged=False)
def sofa(f):return B(hc+'spruce_couch',color='red',facing=f,waterlogged=False,shape='single')
def board(f):return B(sup+'notice_board',facing=f,has_book=True,culled=False,powered=False)
def glass(f,i,g=True):return B('mcwwindows:stone_brick_gothic',facing=f,part=i,open=False) if g else B('mcwwindows:spruce_window',facing=N if f in (N,T) else E,part=i)
def counter(f):return B('mcwfurnitures:spruce_counter',facing=f)
def trap(f):return B('mcwtrpdoors:spruce_classic_trapdoor',facing=f,half='bottom',open=True,waterlogged=False,powered=False)
def shutter(f,s):return B('mcwwindows:spruce_shutter',facing=f,open=True,hinge='left' if s==1 else 'right')
fd='farmersdelight:'
def stove(f):return B(fd+'stove',facing=f,lit=True)
def pot(f):return B(fd+'cooking_pot',support='none',waterlogged=False,facing=f)
def cutting(f):return B(fd+'cutting_board',waterlogged=False,facing=f)
def clock(f):return B(sup+'clock_block',hour=8,two_faced=False,facing=f,waterlogged=False)
globe=B(sup+'globe',rotation=0,powered=False,facing=T,waterlogged=False)
sack=B(sup+'sack',open=False,waterlogged=False);chand=B(db+'chandelier')
pali=rail(db+'spruce_palisade')
crate=[B(fd+n+'_crate') for n in ['tomato','onion','cabbage','carrot','potato']]
ale=deco('nordic_mead_bottles',bottles=2);roll=deco('nordic_sweetrolls',rolls=2);books=deco('book_stack',books=2);potion=deco('potion_bottles',potions=2);mug=deco('tankards_honeymead',tankards=1)
cloth,coin,vase,paper,fruit,candle,herbs=[deco(n) for n in 'bolts_of_cloth coin_stack_gold dunmer_pottery_0 paper_stack berry_basket_strawberry royal_candelabra hanging_herbs'.split()]
def trophy(f,n):return B(hc+n+'_trophy',facing=f,waterlogged=False)
def allow():
 for f in dirs:
  for func in (seat,desk,sofa,board,counter,trap,stove,pot,cutting,clock,support):func(f)
  for i in ('bottom','middle','top'):
   for g in [True,False]:glass(f,i,g)
  for n in ('bear','wolf','goat'):trophy(f,n)
  for s in [1,-1]:shutter(f,s)
 for i in range(16):
  for n in [db+'spruce_palisade',ap+'spruce_railing']:rail(n,**{f:bool(i>>k&1) for k,f in enumerate(dirs)})
 for i in 'xyz':beam(i)
 for h in (True,False):lantern(h);B(sup+'daub_brace',flipped=h)
 out=[];reg=set(json.load(open('reg.json')))
 for n,d in pal:
  if n.startswith('minecraft:'):continue
  assert n in reg and n in L and n in S
  if 'multipart' in S[n]:
   for k,v in d.items():
    if k=='waterlogged':continue
    opts=[str(t) for t in re.findall('"'+k+'": "([^"]+)"',json.dumps(S[n]))]
    assert any(v in t.split('|') for t in opts) or v=='false' and 'true' in opts,(n,k,v)
  out.append(n+('['+','.join(k+'='+v for k,v in sorted(d.items()))+']' if d else ''))
 return sorted(set(out))
if __name__=='__main__':
 out=allow();print(len(out),collections.Counter(n.split(':')[0] for n in out));Path('approved.txt').write_text('\n'.join(out))
