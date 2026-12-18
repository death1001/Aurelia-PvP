from PIL import Image,ImageDraw,ImageFilter,ImageChops
from math import *
from pathlib import Path
import json
root=Path(__file__).resolve().parent/'src/main/resources/assets/skyportal'
def file(n):
 p=root/n;p.parent.mkdir(exist_ok=True,parents=True);return p
def emit(n,a):file(n+'.json').write_text(json.dumps(a,ensure_ascii=False,indent=2),encoding='utf8')
def save(n,img):img.save(file('textures/'+n+'.png'))
def glow(n,mask):
 mask=mask.resize((256,256),Image.Resampling.LANCZOS)
 mask=ImageChops.add(mask,mask.filter(ImageFilter.GaussianBlur(2.4)))
 im=Image.new('RGBA',mask.size,'white');im.putalpha(mask);save('fx/'+n,im)
for outer in (True,False):
 mask=Image.new('L',(1024,1024));d=ImageDraw.Draw(mask)
 def p(r,t):return 512+4*r*cos(t),512+4*r*sin(t)
 def circle(r,w=1):d.ellipse((512-4*r,)*2+(512+4*r,)*2,outline=255,width=round(4*w))
 def line(a,w=1):d.line(a,255,round(4*w),joint='curve')
 for r in ([81,85,99,102,118,123] if outer else [14,25,66,73,109,115]):circle(r,1.7 if r in (118,109,25) else .85)
 for i in range(12):
  a=i*pi/6
  if outer:
   line([p(85,a-.25),p(98,a),p(85,a+.25)])
   line([p(101,a-.07),p(123,a),p(101,a+.07),p(78,a),p(101,a-.07)],1.4)
   for j in range(10):
    t=a+j*pi/60;line([p(122,t),p(127 if j%5==0 else 124,t)],.8)
   for j in (1,2,3):
    t=a+j*pi/24
    line([p(105,t),p(115,t),p(110,t+.034),p(107,t-.033)])
    line([p(108+(i+j)%5,t),p(114 if j%2 else 106,t-.034)])
  else:
   line([p(26,a-.24),p(106 if i%2==0 else 82,a),p(26,a+.24),p(52,a),p(26,a-.24)],1.6)
   line([p(73+29*sin(j*pi/48),a+j*pi/288)for j in range(49)])
   for r in (88,96,104):
    x,y=p(r,a+.26);d.ellipse((x-6,y-6,x+6,y+6),fill=255)
 for i in range(3):
  t=i*pi/6;line([p(81 if outer else 66,t+j*pi/2)for j in range(5)])
 glow('array_outer' if outer else 'array_inner',mask)
for n,w,h in [('beam_gradient',64,256),('star',64,64)]:
 im=Image.new('RGBA',(w,h),'white')
 def alpha(i,j):
  x=abs(2*i/(w-1)-1);y=j/(h-1)
  if h==256:return (1-x*x)**3*y**1.8*(.64+.36*exp(-90*x*x))
  y=abs(2*y-1);return min(1,exp(-12*(x*x+y*y))+exp(-80*x*y)*(1-max(x,y))**1.6)
 im.putalpha(Image.frombytes('L',im.size,bytes(round(255*alpha(i,j)) for j in range(h) for i in range(w))))
 save('fx/'+n,im)
gold='#ffd86b';blue='#38e8ff';ink='#102349';white='#eeffff'
for n in ('portal_array','portal_linker'):
 im=Image.new('RGBA',(32,32));d=ImageDraw.Draw(im)
 if n=='portal_array':
  for y,c in [(15,ink),(13,gold),(11,ink),(9,blue)]:
   d.ellipse((1,y,30,y+15),fill=ink,outline=c,width=2)
  d.ellipse((6,12,25,21),outline=gold)
  for i in range(8):
   a=i*pi/4;d.line((16,16,16+11*cos(a),16+5*sin(a)),white)
  d.polygon([(16,1),(20,9),(16,16),(12,9)],fill=blue,outline=white)
 else:
  d.line((3,29,22,10),ink,6);d.line((3,29,22,10),gold,3);d.line((3,29,22,10),'#9c50dc')
  d.ellipse((12,1,30,19),fill=ink,outline=gold,width=2)
  d.polygon([(21,2),(27,10),(21,18),(15,10)],fill=blue,outline=white)
  d.line((21,6,21,13),white,2)
 save('item/'+n,im)
 emit('models/item/'+n,dict(parent='minecraft:item/'+('handheld' if n.endswith('linker') else 'generated'),textures={'layer0':'skyportal:item/'+n}))
emit('blockstates/portal_array',{'variants':{'':{'model':'skyportal:block/portal_array'}}})
emit('models/block/portal_array',{'textures':{'particle':'skyportal:item/portal_array'},'elements':[]})
for lang,a,b in [('zh_cn','星轨传送阵','法阵链接杖'),('en_us','Astral Portal Array','Portal Linker')]:
 emit('lang/'+lang,{'block.skyportal.portal_array':a,'item.skyportal.portal_linker':b})

