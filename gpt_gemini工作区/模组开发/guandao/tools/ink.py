"""Procedural alpha masks for the shared Guandao renderer, row-major 4x4 atlas."""
from pathlib import Path
from math import *
from PIL import Image,ImageDraw
import random
rng=random.Random(148)
S=128
im=Image.new('RGBA',(4*S,4*S),(255,255,255,0))
def draw(i):
 global ox,oy
 ox=i%4*S;oy=i//4*S
def col(a):return (255,255,255,min(255,max(0,int(a))))
d=ImageDraw.Draw(im)
def line(pts,a=255,w=2):
 d.line([(ox+x,oy+y) for x,y in pts],col(a),w,joint='curve')
def poly(pts,a=255):d.polygon([(ox+x,oy+y) for x,y in pts],col(a))
def disk(x,y,r,a):d.ellipse((ox+x-r,oy+y-r,ox+x+r,oy+y+r),col(a))
draw(0);d.rectangle((0,0,127,127),col(255))
for i in (1,2,3,4,5,6,7):
 draw(i)
 for y in range(S):
  for x in range(S):
   a=(x-63.5)/64;b=(y-63.5)/64;r=hypot(a,b)
   if i==1:v=exp(-5*r*r)*(1-min(r,1))
   if i==2:v=(1-abs(b))**1.7*(.73+.2*sin(y*2+sin(x*.05))+.07*rng.random())
   if i==3:v=(1-abs(b))**.52*(.55+.45*rng.random())*(.5+.5*sin(y*1.77+sin(.1*x)))**.45
   if i==4:v=max(0,1-abs(a)-abs(b))**.12
   if i==5:v=max(0,1-abs(a))**1.9*exp(-22*b*b)
   if i==6:v=max(0,1-r)**.62*(.5+.5*rng.random())*(.66+.31*sin(x*.14+sin(y*.14)))
   if i==7:v=exp(-28*(abs(b+.21*sin(a*pi))**2))*max(0,1-abs(a)**2)
   im.putpixel((ox+x,oy+y),col(v*255))
draw(8)
for row in range(3):
 for x in range(0,128,32):
  k=x+(row%2)*16
  line([(k-14,15+row*34),(k-10,29+row*34),(k,37+row*34),(k+10,29+row*34),(min(k+14,127),15+row*34)],240,3)
  line([(k-6,24+row*34),(k,29+row*34),(k+6,24+row*34)],140,2)
draw(9)
for x,y,r in [(39,69,19),(72,52,27),(98,74,14)]:
 line([(x+r*i/180*cos(i*.063),y+r*i/180*sin(i*.063)) for i in range(181)],235,4)
line([(5,93),(25,86),(106,87),(122,79)],200,3)
line([(18,101),(42,94),(102,95)],150,2)
draw(10)
poly([(4,22),(35,38),(89,40),(124,25),(103,67),(55,87),(24,70)],230)
poly([(14,38),(66,52),(112,37),(91,65),(54,77),(31,63)],255)
poly([(54,36),(69,55),(58,89),(49,61)],0)
line([(5,10),(44,28),(86,30),(118,19)],215,6)
draw(11)
for i in range(78):
 y=rng.randint(5,122);x=rng.randint(1,44)
 line([(x,y),(68,y+rng.randint(-4,4)),(rng.randint(82,126),min(126,y+rng.randint(-5,4)))],rng.randint(90,239),rng.randint(1,4))
draw(12)
# Broken double border and taiji with two contrasting fish.
for r in (47,54,58):
 for i in range(8):
  line([(64+r*cos(j*pi/180),64+r*sin(j*pi/180)) for j in range(i*45+2,i*45+44)],235,2)
disk(64,64,42,72)
d.pieslice((ox+22,oy+22,ox+106,oy+106),90,270,col(212))
disk(64,43,21,212);disk(64,85,21,72);disk(64,43,6,0);disk(64,85,6,255)
draw(13)
# Horns, snout, cheek flames and a coiling tail.
line([(41,73),(23,59),(23,37),(39,18),(68,13),(95,28),(108,48),(108,73),(91,94),(56,107),(31,100)],180,5)
poly([(18,103),(48,81),(58,61),(48,47),(62,50),(53,21),(78,42),(98,28),(84,53),(99,62),(81,62),(68,83),(41,94)],255)
line([(59,64),(72,59)],0,5);line([(22,110),(48,103),(60,92)],240,3)
draw(14)
for i in range(98):
 a=i*.815;r=42*rng.random()
 disk(64+r*cos(a),64+r*sin(a),rng.uniform(1,12),rng.randint(60,219))
draw(15)
poly([(18,119),(39,80),(23,55),(41,63),(51,12),(74,62),(97,25),(88,83),(107,67),(84,120)],235)
poly([(42,118),(52,66),(66,87),(82,57),(71,120)],110)
p=Path(__file__).resolve().parents[1]/'src/main/resources/assets/guandao/textures/effect/ink.png'
p.parent.mkdir(exist_ok=True,parents=True)
im.save(p)
