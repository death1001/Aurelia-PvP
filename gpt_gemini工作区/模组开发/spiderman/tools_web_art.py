"""Original pixel assets for the web gear. Run from the project root."""
from PIL import Image, ImageDraw
from pathlib import Path
from math import *
import json
root=Path('src/main/resources/assets/spiderman')
ink='#110f24'; red='#ed2442'; dark='#851736'; pink='#ff826a'; blue='#28489d'; navy='#192756'; cyan='#64edff'; gold='#ffb42b'; white='#fff9df'
sheet=Image.new('RGB',(672,216),'#212337')
def start(n=32):
 global im,d
 im=Image.new('RGBA',(n,n));d=ImageDraw.Draw(im)
def poly(coords,c,o=ink):d.polygon(coords,c,o)
def l(coords,c=ink,w=1):d.line(coords,c,w)
def dot(x,y,r,c):d.ellipse((x-r,y-r,x+r,y+r),c)
def star(x,y,r,c):
 poly([(x,y-r),(x+1,y-1),(x+r,y),(x+1,y+1),(x,y+r),(x-1,y+1),(x-r,y),(x-1,y-1)],c,None)
def web(x,y,r,c,w=1):
 for i in range(8):
  a=i*pi/4
  l((x,y,x+r*cos(a),y+r*sin(a)),c,w)
 for k in [.4,.78]:
  l([(x+k*r*cos(i*pi/8)*(1 if i%2==0 else .76),y+k*r*sin(i*pi/8)*(1 if i%2==0 else .76)) for i in range(17)],c,w)
def save(name,i):
 slot='item' if i<7 else 'gui'
 im.save(root/f'textures/{slot}/{name}.png')
 n=96 if i<7 else 112
 tile=im.resize((n,n),0)
 sheet.paste(tile,(i*96 if i<7 else 32+(i-7)*160,0 if i<7 else 100),tile)
def half():
 global d
 im.paste(im.crop((0,0,16,32)).transpose(Image.Transpose.FLIP_LEFT_RIGHT),(16,0))
 d=ImageDraw.Draw(im)
start()
poly([2,9,9,3,21,2,28,7,26,20,18,29,11,27,4,20],dark)
poly([3,9,10,4,20,3,24,7,21,19,14,26,6,20],red,None)
l([4,10,10,5,19,4],pink,2)
l([3,12,13,15,26,8,24,17,14,22,6,19],ink,3)
poly([5,13,11,16,12,19,7,17],cyan,None)
poly([15,16,24,11,21,16,15,19],white,None)
l([9,6,13,11,18,5],dark)
l([10,23,14,25,20,20],pink)
star(26,6,5,white)
save('transform_item',0)
frames=[]
for x in range(-5,40,4):
 f=im.copy()
 for y in range(32):
  for a in range(32):
   if f.getpixel((a,y))[3] and abs(a+y//3-x)<2:
    f.putpixel((a,y),tuple(min(255,v+85) for v in f.getpixel((a,y))))
 frames.append(f)
strip=Image.new('RGBA',(32,32*len(frames)))
for i,f in enumerate(frames): strip.paste(f,(0,32*i))
strip.save(root/'textures/item/transform_item.png')
(root/'textures/item/transform_item.png.mcmeta').write_text(json.dumps(dict(animation=dict(frames=[dict(index=0,time=64)]+list(range(1,len(frames)))))))
start()
poly([3,9,8,4,17,4,17,28,6,26,3,23],dark)
poly([5,10,9,6,16,6,16,24,6,22],red,None)
l([6,11,10,7,16,7],pink,2)
poly([3,14,16,12,16,21,6,22],navy)
l([6,16,14,15],cyan,2)
l([8,24,16,26],ink,2)
half()
poly([15,11,18,16,15,22,13,16],gold)
save('helmet',1)
start()
poly([1,7,10,3,14,7,17,7,17,29,6,27,6,17,1,16],navy)
poly([2,8,9,5,15,10,16,26,10,24,7,13,2,14],red)
l([3,9,8,7,14,11],pink,2)
l([8,18,10,24,14,26],blue,2)
half()
web(15.5,15,8,ink)
poly([15,10,19,15,16,21,12,15],ink)
star(15,15,3,white)
save('chestplate',2)
start()
poly([5,3,17,3,17,12,14,14,13,29,2,29],navy)
poly([6,7,15,7,11,26,4,26],blue)
l([7,9,5,24], '#5a83ea',2)
poly([4,18,12,20,10,24,4,22],red)
l([6,5,16,5],red,3)
half()
d.rectangle([13,4,18,7],gold,ink)
save('leggings',3)
start()
poly([5,5,14,5,14,28,1,28,1,22,5,18],navy)
poly([6,9,13,9,12,25,2,25,3,22,7,18],red)
l([7,11,7,18,4,22],pink,2)
l([6,13,12,16,6,17,12,20],dark)
l([3,26,13,26],ink,2)
half()
save('boots',4)
start()
for x,y in [(8,5),(15,1),(21,4)]:
 l([x,y+1,x-2,19],ink,6);l([x,y+2,x-2,19], '#dc4b14',4);l([x-1,y+2,x-3,18],gold,1)
 for k in range(3):dot(x,y+3+k*3,1,'#992415')
poly([2,14,26,9,24,27,7,31],dark)
poly([4,15,24,11,22,25,8,29],red,None)
l([4,15,25,11],gold,2)
l([7,28,23,25],gold,2)
poly([17,13,10,21,15,21,12,26,21,17,16,18],white,None)
star(26,7,4,gold)
save('latiao',5)
start()
d.ellipse((5,2,26,29),navy,ink,2)
d.ellipse((7,4,23,25),red)
web(16,16,10,dark)
dot(16,17,5,ink);star(16,17,4,cyan);star(11,8,3,white)
save('spawn_egg',6)
(root/'models/item/spawn_egg.json').write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'spiderman:item/spawn_egg'}},indent=2))
for i,(key,c,bg) in enumerate(zip('zxcj',[cyan,'#ff5364',gold,'#50ffc7'],['#133c80','#7d102f','#ac3211','#075a68'])):
 start(64)
 for r in range(46,0,-1):
  col=tuple(int(a+(b-a)*(1-r/46)) for a,b in zip(bytes.fromhex(ink[1:]),bytes.fromhex(bg[1:])))
  dot(32,32,r,col)
 for a in range(0,360,18):
  def point(r,t):return (32+r*cos(radians(t)),32+r*sin(radians(t)))
  poly([point(48,a-4),point(17+a%13,a),point(48,a+3)],bg,None)
 if i==0:
  dot(32,21,10,ink)
  poly([8,54,14,35,32,29,50,35,56,54],ink,None)
  web(32,32,42,c,4);web(32,32,42,white,2)
  star(32,32,8,white)
 if i==1:
  for y in [6,15,24]:l([59,y,12,43+y//3],white,3)
  poly([4,43,19,29,31,42,20,59,5,58],red,ink)
  for k in range(3):
   x=14+6*k;y=26+4*k
   d.rounded_rectangle([x,y,x+12,y+14],3,c,ink,2)
   l([x+3,y+3,x+8,y+3],white,2)
  l([37,36,36,48,55,47],white,5)
  poly([31,52,47,35,48,51],white,None)
  star(49,18,8,white)
 if i==2:
  for w,h in [(27,24),(14,24)]:d.arc((32-w,17,32+w,17+2*h),180,360,gold,3)
  d.ellipse([4,35,60,52],dark,gold,4)
  poly([30,54,17,44,20,29,27,36,36,7,39,32,47,23,47,43,40,53],red,ink)
  poly([31,51,24,41,29,43,35,26,40,44,37,51],gold,None)
  star(33,44,7,white)
  for x,y in [(11,12),(52,9),(56,29)]:star(x,y,5,gold)
 if i==3:
  poly([6,34,32,4,58,34,40,27,36,54,28,54,24,27],white,c)
  l([8,43,31,55,56,43],c,4)
 d.rectangle((0,0,63,63),outline=c,width=2)
 save('skill_'+('jump' if i==3 else key),7+i)
sheet.save('icons-1.1.png')
