"""Original engraved heraldry and brushed metal maps. Coordinates in 1024 design units."""
import numpy as np,sys
from PIL import Image,ImageDraw
from math import sin,cos,pi,tau
from pathlib import Path
out=Path(sys.argv[1])/'textures/fx/radiance'
rng=np.random.default_rng(2640)
y,x=np.mgrid[:256,:128]
for name,palette in zip(('onyx','platinum','ember','ormolu'),[
 ['ffc35c','573221','100e1b','433446','151627','090712','9b5721','ffd978'],
 ['fff4cf','ffc37a','957259','fff3cf','c7afa1','fff7db'],
 ['610b20','c91b12','ff641f','ffbf50','ff4612','720820'],
 ['63331d','f59538','ffe089','a3531c','703415','fcd278']]):
 v=(x+.5)/128
 a=np.stack([np.interp(v,np.linspace(0,1,len(palette)),[bytes.fromhex(q)[i] for q in palette]) for i in range(3)],-1)
 light=1+.13*np.cos(y*.06+x*.013)+rng.normal(0,.032,(256,128))+.06*np.sin(x*.8)
 im=Image.fromarray(np.clip(a*light[:,:,None],0,255).astype('uint8'))
 d=ImageDraw.Draw(im)
 if name in ('onyx','ember'):
  for h in range(-16,260,64):
   d.line([(23,h),(64,h+35),(104,h),(64,h+51),(23,h)],fill='#e69036' if name=='onyx' else '#ffda79',width=3)
 im.save(out/(name+'.png'))
G='#ffbe49'; L='#ffe39a'; D='#140f1c'; A='#924420'; R='#f43c18'
for key,n in zip('zxcvbr',[3,5,8,6,12,9]):
 im=Image.new('RGBA',(2048,2048));d=ImageDraw.Draw(im)
 def path(points,c=G,w=6,fill=None):
  pts=[(1024+2*x,1024+2*y) for x,y in points]
  if fill:d.polygon(pts,fill)
  d.line(pts,c,width=w*2,joint='curve')
 def disc(r,c,w,fill=None,dx=0,dy=0):
  d.ellipse(tuple(1024+2*k for k in (dx-r,dy-r,dx+r,dy+r)),fill,c,w*2)
 def ray(a,pts,*args):path([(u*cos(a)-v*sin(a),v*cos(a)+u*sin(a)) for u,v in pts],*args)
 disc(509,D,11,(22,10,19,154));disc(505,G,5);disc(488,A,4);disc(438,L,4);disc(425,D,9);disc(419,G,3)
 for i in range(n*8):
  a=i*tau/(n*8)
  ray(a,[(-12,476),(0,448),(12,476),(0,465),(-12,476)],G if i%2 else L,4)
  ray(a,[(0,483),(0,501)],R if i%4==0 else G,6)
 for i in range(n):
  a=i*tau/n
  ray(a,[(0,426),(-76,332),(-36,252),(0,313),(36,252),(76,332),(0,426)],G,6,D)
  ray(a,[(0,409),(-35,349),(0,307),(35,349),(0,409)],L,5,A)
  ray(a,[(0,397),(-14,350),(0,322),(14,350),(0,397)],G,3,R)
  for s in (-1,1):
   ray(a,[(s*25,260),(s*123,246),(s*81,314),(0,418)],G,5)
   ray(a,[(s*40,267),(s*90,263),(s*73,290)],L,4)
 disc(267,D,18,D);disc(262,G,7);disc(244,A,5)
 if key in 'zx':
  for s in (-1,1):
   for i in range(4):
    ray(s*(.73+i*.43),[(0,228),(-58,101),(0,52),(58,101),(0,228)],G,5,A if i%2 else D)
   path([(0,-100),(s*153,-140),(s*120,-18),(s*61,93),(0,142)],G,9,D)
   path([(s*14,-48),(s*107,-80),(s*57,-18),(s*14,-48)],L,7,R)
   path([(0,52),(s*44,8),(s*87,71),(s*33,84),(0,65)],G,9)
   path([(s*50,89),(s*72,82),(s*43,129)],L,5,L)
  path([(-41,24),(41,24),(0,59),(-41,24)],G,5,R)
 if key in 'cvz':
  h=-120 if key=='z' else 0
  path([(x,y+h) for x,y in [(-154,-42),(-77,4),(0,-102),(77,4),(154,-42),(110,67),(-110,67),(-154,-42)]],L,9,G)
  path([(-108,h+87),(108,h+87)],G,10)
  if key!='z':path([(0,-66),(-37,14),(0,57),(37,14),(0,-66)],A,6,R)
 if key=='v':path([(-191,-79),(0,-184),(191,-79),(148,103),(0,213),(-148,103),(-191,-79)],G,12)
 if key=='c':
  for s in (-1,1):ray(0,[(s*26,104),(0,230),(0,106)],L,5,R)
 if key=='x':
  for s in (-1,1):path([(s*219,-29),(s*160,111),(0,222),(s*96,107)],L,9,G)
 if key in 'br':
  disc(155,R,19,'#9e1913');disc(135,L,6,D,0,-23)
  if key=='b':
   for i in range(4):ray(i*pi/2,[(-55,96),(0,25),(55,96),(0,203),(-55,96)],G,7,R)
  else:disc(71,G,7);disc(28,L,6,R)
 if key in 'zb':
  original=im
  im=Image.new('RGBA',(2048,2048));d=ImageDraw.Draw(im)
  disc(507,G,5);disc(474,D,58);disc(493,L,4);disc(448,A,5);disc(439,G,5)
  for i in range(36 if key=='z' else 48):
   a=tau*i/(36 if key=='z' else 48)
   ray(a,[(-24,481),(0,453),(24,481),(0,471),(-24,481)],G,4,R if i%3==0 else A)
   ray(a,[(0,443),(0,427),(-12,418),(0,403),(12,418),(0,427)],L,4,D)
   ray(a,[(-6,418),(0,410),(6,418),(0,424),(-6,418)],R,3,R)
  im.resize((1024,1024),Image.Resampling.LANCZOS).save(out/('band_'+key+'.png'))
  im=original
 im.resize((1024,1024),Image.Resampling.LANCZOS).save(out/('crest_'+key+'.png'))
