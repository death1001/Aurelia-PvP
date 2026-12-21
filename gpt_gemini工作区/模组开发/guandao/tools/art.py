"""Generate the guandao mesh, material atlas and orthographic inventory sprite."""
from pathlib import Path
from PIL import Image,ImageDraw
import json,math
root=Path(__file__).resolve().parents[1]
res=root/'src/main/resources/assets/guandao'
models=res/'models/item'
tex=res/'textures/item'
gui=res/'textures/gui'
for p in [models,tex,gui]:p.mkdir(exist_ok=True,parents=True)
palette=['0c1925','183845','175057','087266','0ead88','54efbb','d1fff0','684021','af682a','e59d39','ffda70','fff5bf','5c102b','b51631','f64334','ff9560','437684','7dbfc3','ecffff','fff6ac']
atlas=Image.new('RGB',(64,64))
a=ImageDraw.Draw(atlas)
for i,c in enumerate(palette):
 x=i%5*12;y=i//5*16
 a.rectangle((x,y,x+11,y+15),'#'+c)
atlas.save(tex/'jade.png')
mesh=[]
def face(c):
 x=c%5*3;y=c//5*4
 return {'uv':[x+.5,y+.5,x+2.5,y+3.5],'texture':'#jade'}
def box(name,x,y,w,h,depth,c,side=None,z=0):
 # Positive y runs from the butt spike to the cutting tip.
 l,b,r,t=8+x-w/2,y,8+x+w/2,y+h
 elem={'name':name,'from':[l,b,8+z-depth/2],'to':[r,t,8+z+depth/2],
       'faces':{f:face(c if f in ['north','south'] or side is None else side) for f in ['north','south','up','down','east','west']}}
 for k in ['from','to']:elem[k]=[round(v,4) for v in elem[k]]
 mesh.append(elem)
def band(y,w,h,c):
 box('ferrule',0,y,w,h,w,c,8)
 box('glint',-.23*w,y,w*.19,h,w+.03,11 if c>=9 else 9)
box('black lacquer',0,-11.7,1.02,28.4,1.02,1,0)
box('jade inlay',-.22,-11.6,.26,28,1.06,3)
for i in range(3):
 y=-10.8+i*9.0
 for k in range(9):
  box('cord',0,y+k*.48,1.15,.34,1.15,2 if k%2 else 0,1)
 for dy in [-.52,4.31]:
  band(y+dy,1.32,.32,9)
  band(y+dy+.32,1.23,.1,10)
for i in range(4):
 band(-12.75+i*.29,[1.22,1.68,1.86,1.51][i],.29,[8,10,9,7][i])
for i in range(6):
 w=.23+i*.17
 box('butt spike',0,-15.75+i*.5,w,.5,w,16,1)
 box('butt edge',-w*.28,-15.75+i*.5,w*.39,.5,w+.04,18)
# Swept crescent with a hooked spine. Each row has a dark spine,
# enamel core, a bevel and a separate thin polished cutting edge.
profile=[(0,-1.1,1.15),(2,-1.3,1.75),(3,-2.25,3.45),(4,-2.35,4.12),
 (5,-1.25,4.46),(5.5,-1.5,4.52),(6.5,-2.95,4.59),(7,-2.1,4.58),
 (8,-1.68,4.43),(9,-1.62,4.2),(10,-1.7,3.72),(11,-1.98,3.12),
 (12,-2.4,2.35),(13,-2.97,1.25),(14,-3.62,-.1),(15,-4.47,-1.83),(16,-5.18,-5.1)]
def bounds(v):
 for (y,l,r),(Y,L,R) in zip(profile,profile[1:]):
  if y<=v<=Y:
   f=(v-y)/(Y-y)
   return (l+(L-l)*f,r+(R-r)*f)
for i in range(40):
 y=i*.4
 l,r=bounds(y+.2);r+=.3 if i==39 else 0;w=r-l
 pos=l
 for label,k,c,d in [('spine',.102,10 if 7<i<19 else 8,1.15),('steel',.48,2 if i%9 else 3,.92),
   ('jade',.08,4,.84),('bevel',.17,17 if i%13<10 else 6,.65),('edge',.17,18,.33)]:
  box(label,pos+w*k/2,16+y,w*k,.4,d,c,16 if c>=16 else 1)
  pos+=w*k
# Gilded sinuous dragon with pearl, cheek spurs and dorsal fins.
for i in range(32):
 y=3.45+i*.31
 l,r=bounds(y)
 x=l+(r-l)*(.344+.122*math.sin(i*.45))
 box('coiled dragon',x,16+y,.57-i*.012,.35,1.04,10 if i%4 else 9)
 if i%3==0 and i<25:box('fin',x-.38,16+y,.33,.19,1.05,9)
for x,y,w,h,c in [(.1,3.8,1.53,.72,9),(.45,4.43,1.16,.4,10),(.99,4.79,.56,.4,11),(-.76,4.23,.53,.27,10),(-1.02,4.49,.39,.3,9),(.52,4.09,.35,.26,0),(1.6,5.65,.48,.48,11)]:
 box('dragon crest',x,16+y,w,h,1.1+(c==0)*.07,c)
# Sculpted dragon jaws around the socket.
for y,w,d,c in [(13.4,1.47,1.49,8),(13.8,1.87,1.7,10),(14.2,2.32,1.86,7),(14.6,2.7,2.04,9),(15,3.35,2.2,8),(15.4,3.93,2.4,10),(15.8,3.36,2.42,9),(16.2,3.03,2.12,8),(16.6,2.85,1.9,10)]:
 box('dragon head',0,y,w,.4,d,c,7)
for sign in [-1,1]:
 for i in range(5):
  box('horn',sign*(1.56+i*.24),16+i*.45,.83-i*.11,.49,1.58-i*.16,10 if i>1 else 9,8)
  box('mane',sign*(1.18+i*.22),15.45-i*.39,.72-i*.09,.43,1.66-i*.08,4 if i<3 else 3,2)
 box('brow',.88*sign,15.89,1.21,.35,2.61,11)
 box('eye socket',.82*sign,15.33,.87,.55,2.55,0)
 box('eye',.85*sign,15.44,.54,.27,2.64,5)
for y,w,c in [(14.5,.46,4),(14.85,.86,5),(15.2,.46,6)]:box('pearl',0,y,w,.35,2.68,c)
for i in range(5):
 for sign in [-1,1]:
  box('whiskers',sign*(1.23+.23*i),15.55-.22*i,.31,.21,2.61,10)
  box('fang',sign*(.94+.04*i),16.2+.32*i,.51-.077*i,.32,2.18,11,9)
for i in range(2):
 for k in range(6):
  box('lozenge',0,-5.68+9*i+.53*k,.53 if k%3==1 else .21,.37,1.13,9 if k%3==1 else 4)
# Two windblown strips of vermilion silk.
band(12.85,1.69,.49,13)
for k in range(2):
 for i in range(14-k*3):
  x=-.71-.42*i+.35*math.sin(i*.6)
  y=12.93-i*(.31+k*.28)+.47*math.sin(i*.46)
  box('silk',x,y,.91,.83 if i<11 else .55,.32,13 if i%7<4 else 12,12,k*.5)
  box('silk highlight',x,y+.48,.83,.26,.36,14 if i%7<4 else 13,12,k*.5)
band(13.26,1.83,.16,10)
def display(angle,offset,size):return dict(rotation=angle,translation=offset,scale=[size]*3)
trans={}
for hand,h in [('righthand',1),('lefthand',-1)]:
 trans['thirdperson_'+hand]=display([0,-90*h,0],[0,1,0],1.09)
 trans['firstperson_'+hand]=display([0,-76*h,16*h],[1,1,-4],.77)
trans['ground']=display([0,0,-70],[0,3,0],.44)
trans['fixed']=display([0,180,45],[0,0,0],.42)
base=dict(textures={'jade':'guandao:item/jade','particle':'guandao:item/jade'},display=trans,elements=mesh)
icon={'parent':'minecraft:item/generated','textures':{'layer0':'guandao:item/guandao'}}
item={'loader':'forge:separate_transforms','gui_light':'front','textures':{'particle':'guandao:item/jade'},'base':{'parent':'guandao:item/held'},'perspectives':{'gui':icon}}
for n,data in [('held',base),('guandao',item)]:
 (models/(n+'.json')).write_text(json.dumps(data,separators=(',',':')),encoding='utf8')
print(len(mesh),'cuboids')
# Render directly from mesh faces. Compress the haft for inventory readability.
def render(canvas,center,scale,angle,mini=False,tilt=0):
 d=ImageDraw.Draw(canvas)
 cs,sn=math.cos(angle),math.sin(angle)
 def point(x,y,z):
  x=x-8+tilt*(z-8)
  if mini:
   x*=1.34
   y=13+(y-13)*(.58 if y<13 else 1)
   y-=14
  else:y-=8
  return center[0]+scale*(cs*x+sn*y),center[1]+scale*(sn*x-cs*y)
 def color(f):
  x,y,*_=f['uv'];return '#'+palette[int(x//3)+5*int(y//4)]
 for b in sorted(mesh,key=lambda e:e['to'][2]):
  x,y,z=b['from'];X,Y,Z=b['to']
  if tilt:
   d.polygon([point(x,y,z),point(x,Y,z),point(x,Y,Z),point(x,y,Z)],color(b['faces']['west']))
  d.polygon([point(x,y,Z),point(X,y,Z),point(X,Y,Z),point(x,Y,Z)],color(b['faces']['south']))
inv=Image.new('RGBA',(64,64))
render(inv,(34,37),2.08,.86,True)
inv.save(tex/'guandao.png')
preview=Image.new('RGB',(1100,510),'#0a1822')
render(preview,(541,296),21,1.245,tilt=.36)
render(preview,(120,115),5.9,.86,True)
preview.save(root/'preview.png')
for n in ['sweep','rush','dragon']:
 im=Image.new('RGB',(20,20),'#0c202b')
 d=ImageDraw.Draw(im)
 mint='#65ffd0';gold='#ffd570'
 if n=='sweep':
  d.arc((1,4,18,15),140,450,mint,2)
  d.arc((4,7,15,12),210,510,gold)
  d.polygon([(1,9),(7,14),(1,15)],gold)
 elif n=='rush':
  for i in (2,8):d.line([(i,4),(i+6,10),(i,16)],mint if i==8 else gold,3)
  d.line((1,10,5,10),'#fff9db')
 else:
  d.polygon([(10,1),(15,11),(10,17),(5,11)],gold)
  d.polygon([(10,5),(12,11),(10,14),(8,11)],'#036553')
  for i in (1,-1):d.line([(10+i*3,16),(10+i*8,12),(10+i*7,6)],mint,2)
 im.save(gui/(n+'.png'))


