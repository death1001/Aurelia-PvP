"""Original 24px regalia seals. Rebuild with Pillow; all paths module-relative."""
from pathlib import Path
from PIL import Image, ImageDraw
import math
out=Image.new("RGBA",(24*7,24))
for i in range(7):
 im=Image.new("RGBA",(24,24));d=ImageDraw.Draw(im)
 gold="#e9bd70"; light="#fff5cb"; shadow="#986149"; red="#fc845b"; pale="#a5d5d0"
 def line(p,c=gold,w=1): d.line(p,fill=c,width=w)
 def poly(p,c): d.polygon(p,fill=c)
 def arc(box,a,b,c=gold):d.arc(box,a,b,fill=c,width=1)
 if i==0: # a lion paw striking stone
  for x,y in [(4,8),(9,5),(14,5),(19,8)]:poly([(x,y+4),(x-1,y),(x+1,y-2),(x+2,y+1)],light)
  poly([(5,15),(9,10),(14,10),(18,15),(16,17),(12,15),(7,17)],gold)
  line([(2,18),(7,19),(6,21),(11,18),(16,19),(21,17)],red)
 if i==1: # three ribbons of pursuit and a hooked lance
  poly([(2,20),(12,9),(10,8),(21,3),(17,13),(16,10)],gold)
  line([(3,16),(10,9)],light);line([(6,20),(14,13)],red);line([(13,8),(19,5)],light)
 if i==2: # eight radial adjudication spears
  for j in range(8):
   a=j*math.pi/4;x=math.cos(a);y=math.sin(a)
   poly([(11+x*4,11+y*4),(11+x*9-y*1.5,11+y*9+x*1.5),(11+x*11,11+y*11),(11+x*9+y*1.5,11+y*9-x*1.5)],gold if j%2 else light)
  d.ellipse((9,9,13,13),fill=red)
 if i==3: # reversed crown pressing down
  poly([(3,5),(8,8),(12,3),(16,8),(21,5),(18,12),(6,12)],gold)
  line([(6,14),(18,14)],light,2);poly([(8,17),(16,17),(12,22)],red)
 if i==4: # ringed sun / enclosing domain
  d.ellipse((7,5,17,15),fill=red);arc((8,5,17,14),180,280,light)
  for n in [0,3]:arc((1+n,10+n,22-n,19+n),0,359,gold if n==0 else shadow)
  line([(12,1),(12,3)],light);line([(2,8),(5,9)],gold);line([(19,9),(22,7)],gold)
 if i==5: # broken corona and black solar disk
  for j in range(10):
   a=j*math.pi/5;line([(11+8*math.cos(a),11+8*math.sin(a)),(11+11*math.cos(a+.09),11+11*math.sin(a+.09))],red)
  d.ellipse((5,5,17,17),fill="#362337",outline=gold,width=2);arc((6,6,16,16),305,105,light);line([(4,20),(19,3)],gold)
 if i==6: # individual regalia medallion
  poly([(12,1),(21,11),(12,22),(3,11)],shadow);poly([(12,3),(19,11),(12,20),(5,11)],gold);poly([(12,6),(16,11),(12,17),(8,11)],"#51313b");line([(12,8),(12,14)],light,2)
 out.paste(im,(24*i,0))
p=Path(__file__).resolve().parents[1]/"src/main/resources/assets/eclipseking/textures/gui/regalia_atlas.png";p.parent.mkdir(parents=True,exist_ok=True);out.save(p)