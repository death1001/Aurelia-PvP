"""Polar filigree for the solar wheel, impact crest and charged lens."""
from PIL import Image,ImageDraw,ImageFilter
from math import sin,cos,pi
from pathlib import Path
im=Image.new('RGBA',(768,768))
d=ImageDraw.Draw(im)
gold=(255,183,62,235);white=(255,252,198,255)
def point(a,r):return (384+cos(a)*r,384+sin(a)*r)
def ring(r,w,c):d.ellipse((384-r,384-r,384+r,384+r),outline=c,width=w)
for r,w,c in [(136,3,gold),(151,5,white),(218,2,gold),(289,4,gold),(304,3,white),(320,2,gold)]:ring(r,w,c)
for i in range(8):
 a=i*pi/4
 for s in (-1,1):
  d.line([point(a,362),point(a+.073*s,280),point(a+.37*s,201),point(a+.19*s,157),point(a,108)],gold,5)
  d.line([point(a,335),point(a+.09*s,241),point(a+.36*s,160)],white,3)
  d.line([point(a,282),point(a+.39*s,310),point(a+.4*s,230)],gold,3)
 d.polygon([point(a,359),point(a+.041,313),point(a,272),point(a-.041,313)],fill=white)
 for r in (155,215,245):
  x,y=point(a,r);d.ellipse((x-6,y-6,x+6,y+6),fill=white)
for i in range(128):
 a=2*pi*i/128
 d.line([point(a,322),point(a,338 if i%4==0 else 327)],gold,3)
out=Path(__file__).resolve().parents[1]/'src/main/resources/assets/lumenstaff/textures/effect/solar.png'
Image.alpha_composite(im.filter(ImageFilter.GaussianBlur(8)),im).resize((256,256),Image.Resampling.LANCZOS).save(out)
