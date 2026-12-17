from base import *
reg=set(json.load(open('reg.json')))
people='山门 天文院 藏书楼 东翼 酒馆 旅舍 会馆 木工坊 花房 染坊 茶室 书铺 钟表店 引航所 驿站 A01 A04 A11 A12 B01 B05 B06 B08 B09 B11 D00 D01 D02 D03 D04 D06 D08'.split()
levels=list(map(int,'34322332222222264334433422222222'))
roles='guard stars books coins bar beds council timber flowers dye tea books clock maps post throne jewels music guard altar lab bake maps coins dye bake dye lab maps art clay flowers'.split()
roofs={'igris':['waxed_oxidized_cut_copper','waxed_weathered_cut_copper'],'ochre':['waxed_cut_copper','waxed_exposed_cut_copper'],'cotta':['brick','polished_granite'],'pruce':['deepslate_tile','deepslate_brick']}
tiles={n.split(' ')[0]:next(m.split()[-1][:-1] for m in ms if '覆瓦' in m) for n,c,*p,ms in geo if '飞檐与尖山花' in n and not c.startswith('99')}
houses={}
for n,c,x,a,y,u,b,t,ms in geo:
 if '楼身' not in n or c.startswith('99'):continue
 k=n.split()[0];idx=people.index(k);X=round(x+u);w=max(6,round(u-x)-1);d=max(5,round(b-a)-1)
 Y,Z,f=([(20,-85,-1),(-12,-109,-1),(-44,-108,-1),(-76,-101,-1),(20,7,1),(-12,34,1),(-44,59,1),(-76,56,1),(-108,43,1)][sum(idx>=i for i in [4,9,13,15,19,22,25,27])])
 if k in ('D06','D08'):Y,Z=-76,56
 X={'D00':-64,'D01':-43,'D08':-21,'D06':33,'D02':-34,'D03':-9,'D04':20,'B05':-19,'B06':16,'B01':60,'B09':-44,'B11':-10,'B08':31,'A04':17,'A11':46,'A12':-62,'酒馆':-58,'旅舍':-28,'木工坊':32,'花房':60}.get(k,X)
 houses[k]=(X,Y,Z,w,d,f,levels[idx],roles[idx],tiles[k])
def deco(n,face=T,**p):return B(ff+n,facing=face,waterlogged=False,**p)
def furnishing(n,face,color):return B(hc+'spruce_'+n,facing=face,color=color,waterlogged=False)
def warm(x,y,z):
 put(x,y,z,chain);put(x,y-1,z,lantern(True))
def props(role,f):
 a=deco('book_stack',f,books=2);b=deco('paper_stack',f);c=deco('nordic_mead_bottles',f,bottles=2)
 d=deco('nordic_sweetrolls',f,rolls=2);e=deco('royal_candelabra',f);g=deco('coin_stack_gold',f);l=deco('potion_bottles',f,potions=2)
 m=deco('bolts_of_cloth',f);t=deco('dunmer_pottery_0',f)
 globe=B(sup+'globe',facing=f,rotation=0,waterlogged=False,powered=False)
 clock=B(sup+'clock_block',facing=f,hour=8,two_faced=False,waterlogged=False)
 flower=B('potted_allium');fruit=deco('berry_basket_strawberry',f)
 return dict(guard=[b,clock,a],stars=[globe,b,a],books=[a,a,b],coins=[g,b,a],bar=[c,d,fruit],beds=[d,flower,a],council=[b,e,g],timber=[a,t,b],flowers=[flower,fruit,B('potted_fern')],dye=[m,t,m],tea=[d,t,fruit],clock=[clock,g,clock],maps=[globe,b,e],post=[b,a,b],throne=[e,g,e],jewels=[g,l,t],music=[a,e,b],altar=[e,a,e],lab=[l,t,l],bake=[B('farmersdelight:apple_pie',facing=f,bites=0),d,fruit],art=[t,m,l],clay=[t,t,flower])[role]
def room(k,x,y,z,w,d,f,j,F,role):
 face=T if f==1 else N;back=N if f==1 else T
 col=['red','cyan','blue','green','brown','purple'][(people.index(k)+j)%6]
 def p(a,h,b,v):put(x+a,y+h,z+b*f,v)
 item=props(role,face)
 for a in range(-w+4,w-2):
  for b in range(-2,3):p(a,1,b,B(('yellow' if abs(b)==2 and a%3==0 else col)+'_carpet'))
 for a in range(-w+4,w-1):
  if role in ('books','post','stars','maps','council') or j%3==2:
   for h in range(1,4):p(a,h,2-d,B('bookshelf') if (a+h)%5 else beam())
  else:
   p(a,1,2-d,dark if a%2 else furnishing('nightstand',face,col));p(a,2,2-d,item[a%3])
 if role in ('bar','tea','bake','lab','dye','timber','clay','flowers','clock','guard','music','art','coins','jewels'):
  bench={'bake':B('farmersdelight:stove',lit=True,facing=W),'bar':B('farmersdelight:stove',lit=True,facing=W),'dye':B('loom',facing=W),'timber':B('crafting_table'),'music':B('jukebox',has_record=False),'clay':B('bricks'),'guard':B('smithing_table'),'flowers':B('moss_block'),'lab':B('cauldron'),'jewels':B('amethyst_block'),'coins':gold,'art':B('cartography_table')}.get(role,beam())
  for b in range(3-d,d-2):
   p(w-2,1,b,bench if b%2==0 else dark)
   if b%2 or role not in ('lab','bake','bar'):p(w-2,2,b,item[b%3])
   if role=='clock':p(w-2,3,b,beam())
   if role=='flowers':p(w-2,3,b,leaf('flowering_azalea'))
 if role in ('throne','altar') and j==0:
  for a in range(-3,4):
   p(a,1,2-d,gold);p(a,1,3-d,B('red_wool'));p(a,1,4-d,st('quartz',back))
   if abs(a) in (2,3):
    for h in range(2,5):p(a,h,2-d, gold if abs(a)==3 else B('blue_wool'))
    p(a,2,3-d,item[0])
  p(0,2,3-d,st('dark_oak',back));p(0,3,2-d,gold)
 elif role=='stars' and j==0:
  for i in range(32):
   a=round(2*cos(i*pi/16));h=round(2*sin(i*pi/16));p(a,3+h,0,brass);p(0,3+h,a,gold)
  p(0,3,0,light)
 elif role=='beds' or j>0 and (j==F-1 or role in ('beds','bar')):
  for a in [0,1]:
   for b,part in [(0,'foot'),(-1,'head')]:p(a,1,b,B(col+'_bed',part=part,occupied=False,facing=back))
  for a in (-1,2):
   for b in (-2,1):
    for h in range(1,5):p(a,h,b,fence)
   p(a,1,-1,furnishing('nightstand',face,col));p(a,2,-1,lantern())
  for a in range(-1,3):
   for b in range(-2,2):p(a,4,b,B(col+'_wool'))
 else:
  for a in range(-min(2,w-5),min(2,w-5)+1):
   p(a,1,0,furnishing('desk',face,col));p(a,2,0,item[(a+j)%3])
   if a%2==0:
    p(a,1,-1,furnishing('chair',face,col))
    if a:p(a,1,1,B('mcwfurnitures:spruce_chair',facing=back))
 for a in [-2,2]:
  p(a,4,2,lantern(True))
 if j<F-1:
  for b in range(-d+3,d-2):p(3-w,1,b,rail0)
  for i in range(5):
   b=2-i
   for h in range(1,9):p(2-w,h,b,0)
   p(2-w,i+1,b,st('spruce',back))
   if i>0:p(2-w,i,b,st('spruce',face,True))
def cap(x,y,z,r,tile,height):
 for h in range(height):
  a=max(.7,(r+.5)*(1-h/height)**1.5)
  for i in range(-r-1,r+2):
   for j in range(-r-1,r+2):
    q=hypot(i,j)
    if a-2.3<q<=a+.35:
     put(x+i,y+h,z+j,gold if not i*j or abs(i)==abs(j) else (slab(tile) if q>a and h<2 else B({'brick':'bricks','deepslate_tile':'deepslate_tiles','deepslate_brick':'deepslate_bricks'}.get(tile,tile))))
 pole(x,y+height-2,z,y+height,gold);put(x,y+height+1,z,lantern())
def house(k,args):
 x,y,z,w,d,f,F,role,color=args;face=T if f==1 else N;back=N if f==1 else T
 tileset=roofs[color];top=y+F*5
 def p(a,h,b,v):put(x+a,h,z+b*f,v)
 box(x-w-2,y-1,z-d-2,x+w+2,top+d+2,z+d+2,0)
 for a in range(-w-2,w+3):
  for b in range(-d-2,d+3):
   if abs(a)+abs(b)>w+d+2:continue
   p(a,y,b,pick(base));p(a,y-1,b,brick)
   if abs(a)==w+2 or abs(b)==d+2 and abs(a)>2:p(a,y+1,b,rail0)
 for j in range(F):
  Y=y+5*j;u=w-(j==0);v=d-(j==0)
  for h in (Y,Y+5):
   box(x-u,h,z-v,x+u,h,z+v,wood)
   for a in range(-u,u+1,4):box(x+a,h,z-v,x+a,h,z+v,beam('z'))
  for side in range(4):
   l,m=(u,v) if side<2 else (v,u);s=1 if side%2==0 else -1;dr=[face,back,E,W][side]
   def wall(i,h,b,value):
    a,q=(i,(m+b)*s) if side<2 else ((m+b)*s,i)
    p(a,Y+h,q,value)
   for i in range(-l,l+1):
    stud=abs(i)==l or i%4==2
    for h in range(1,5):
     wall(i,h,0,beam() if j and stud else (pick(base) if not j else (cross if h==4 and i%3==0 else (B(sup+'daub_brace',flipped=i<0) if h==1 else iv))))
    wall(i,5,0,beam('x' if side<2 else 'z'))
    if stud:
     wall(i,4,1,support(dr));wall(i,5,1,beam())
     if j and abs(i)<l:wall(i,1,1,st('dark_oak',dr,True))
    elif i%4==0 and abs(i)<=l-2:
     for h in (2,3):wall(i,h,0,B('mcwwindows:spruce_window',part='bottom' if h==2 else 'top',facing=N if side<2 else E))
     for a in (-1,1):
      for h in (2,3):wall(i+a,h,1,B('mcwwindows:spruce_shutter',facing=dr,open=True,hinge='left' if a<0 else 'right'))
     wall(i,4,1,st('dark_oak',dr,True));wall(i,1,1,slab('dark_oak',True))
     if j and (j+side+i//4)%3:wall(i,2,1,B(pick(['potted_poppy','potted_fern','potted_allium'])))
  if j==0 or j%2:
   for a in (-1,0,1):
    for h in range(1,4):
     for b in range(v,v+2):p(a,Y+h,b,0)
    p(a,Y+4,v+1,gold if not a else st('stone_brick',W if a<0 else E,True))
   for a in [-2,2]:p(a,Y+3,v+1,lantern(True))
   if j:
    for a in range(-3,4):
     for b in range(d+1,d+4):p(a,Y,b,wood)
     p(a,Y+1,d+3,rail0 if a%2 else B("mcwtrpdoors:spruce_classic_trapdoor",facing=back,half="bottom",open=True,powered=False,waterlogged=False))
     if abs(a)==3:
      for b in [d+1,d+2]:p(a,Y+1,b,rail0)
      p(a,Y-1,d+1,support(face));p(a,Y-1,d+2,st('dark_oak',back,True));drop(x+a,Y-1,z+f*(d+3),rd(2,5))
  room(k,x,Y,z,w,d,f,j,F,role)
 # stair openings after floors
 for j in range(F-1):
  for i in range(5):
   Y=y+j*5; b=2-i
   for h in range(i+2,9):p(2-w,Y+h,b,0)
   p(2-w,Y+i+1,b,st('spruce',back))
 for a in range(-w-2,w+3):
  for b in range(-d-2,d+3):
   t=d+2-abs(b);h=top+1+max(0,t-2)+max(0,(t-4)//3)+int(abs(a)>=w+1 and t<=2)
   tile=pick([tileset[0]]*5+[tileset[1]])
   if abs(a)<=w and abs(b)<=d:
    for Y in range(top+1,h):p(a,Y,b,(beam() if b%3==0 else frame) if abs(a)==w else dark if Y>=h-2 else 0)
   p(a,h,b,gold if b==0 or abs(a)==w+2 and t%3==0 else slab(tile) if t==0 else st(tile,back if b>0 else face))
   if t>2:p(a,h-1,b,st(tile,face if b>0 else back,True))
 for a in (-w-2,w+2):p(a,top+d+2+(d-2)//3,0,gold)
 center=(1 if people.index(k)%2 else -1)*(w//3)
 for i in range(-3,4):
  Y=top+6-abs(i)
  for b in range(1,d+2):
   if b<d-4:continue
   if b==d+1:
    for H in range(top+1,Y):p(center+i,H,b,beam() if abs(i)==2 else iv if abs(i)>0 else B('yellow_stained_glass'))
   p(center+i,Y,b,gold if i==0 else st(tileset[0],E if i<0 else W))
  p(center+i,Y,d+2,st('dark_oak',E if i<0 else W))
 p(center,top+2,d,light)
 a=(w-2)*(-1 if center>0 else 1)
 for Y in range(top+1,top+d+5):p(a,Y,-2,B('bricks'))
 p(a,top+d+5,-2,B('campfire',facing=face,lit=True,waterlogged=False,signal_fire=False))
 for i,j in dirs.values():p(a+i,top+d+5,-2+j,slab('brick'))
 p(0,top+d+2+(d-2)//3,0,B(sup+'wind_vane',waterlogged=False,wind_strength=1))
 if k in ('A01','B01','山门','天文院','会馆','A12','钟表店'):
  H=top+d+1
  for i in range(-3,4):
   for b in range(-3,4):
    if max(abs(i),abs(b))==3:
     for h in range(top+2,H+7):p(i,h,b,beam() if abs(i)==abs(b) else gold if h in [H,H+6] else B('light_blue_stained_glass'))
  p(0,H+5,0,B("bell",facing=face,powered=False,attachment="ceiling"));p(0,H+6,0,beam());p(0,H+3,4,B(sup+'clock_block',facing=face,hour=10,two_faced=False,waterlogged=False))
  for h in (H+2,H+4):p(0,h,0,light)
  cap(x,H+7,z,5,tileset[0],10);flag(x,H+17,z)

