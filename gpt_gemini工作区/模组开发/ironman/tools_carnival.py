"""Draw the original carnival sprites and combat atlas. Run from the joker directory."""
from PIL import Image,ImageDraw,ImageFont
from pathlib import Path
from math import *
import json
root=Path('src/main/resources/assets/joker')
tex=root/'textures'
K='#170f2f';V='#892bbe';P='#e288ff';G='#84f03a';D='#147253';Y='#ffbd36';W='#fff4ce';R='#f32154';B='#48215e'
def begin(n=32):
 global im,d
 im=Image.new('RGBA',(n,n));d=ImageDraw.Draw(im)
def poly(x,c,o=K): d.polygon(x,c,o)
def line(x,c=K,w=1):d.line(x,c,w)
def circ(x,y,r,c,o=None):d.ellipse((x-r,y-r,x+r,y+r),c,o)
def spark(x,y,r,c):poly([x,y-r,x+1,y-1,x+r,y,x+1,y+1,x,y+r,x-1,y+1,x-r,y,x-1,y-1],c,None)
def gem(x,y,w,h,c):poly([x,y-h,x+w,y,x,y+h,x-w,y],c)
def mirror(): im.paste(im.crop((0,0,16,32)).transpose(Image.Transpose.FLIP_LEFT_RIGHT),(16,0))
def bell(x,y):
 circ(x,y,3,Y,K);line([x-1,y-1,x,y-2],W);line([x-1,y+1,x+1,y+1])
items=[]
def save(name):
 im.save(tex/('gui' if name.startswith('skill') else 'item')/(name+'.png'));items.append(im.copy())
def hat():
 poly([4,11,5,3,12,4,16,9,22,2,28,5,28,12,23,8,22,15,9,15,9,8],V)
 poly([16,10,22,3,27,5,27,8,23,7,20,14,16,14],G,None)
 line([6,5,11,6,14,10],P,2);bell(4,12);bell(28,12)
 line([9,15,15,13,22,15],Y,2)
begin()
poly([2,6,10,4,15,8,23,3,29,6,26,20,19,29,11,28,4,19], '#c695bb')
poly([4,7,10,6,15,10,23,5,27,6,24,18,18,26,11,25,6,18],W,None)
gem(9,12,4,6,V);gem(22,11,4,6,G)
line([6,11,12,14],K,2);line([18,13,25,9],K,2)
poly([6,17,14,20,25,16,19,24,13,24],R)
line([11,20,16,21,21,19],W,2);circ(15,15,3,R,K);circ(14,14,1,W);spark(26,5,5,Y)
save('joker_mask')
begin();bell(16,4)
for r,c in [(12,K),(11,Y),(9,B),(8,V)]:circ(16,17,r,c)
gem(16,17,6,8,G);gem(16,17,3,5,K);spark(16,16,3,W);spark(7,10,4,W);save('transformer')
begin();poly([6,13,15,8,25,13,25,25,18,29,8,26],K);poly([8,14,23,13,22,23,16,27,9,23],V)
line([9,17,15,20,22,17],K,4);line([10,17,14,19],W);line([17,19,22,17],G);hat();save('helmet')
begin();poly([1,7,10,3,16,8,16,25,6,30,7,16,1,17],B)
poly([2,8,9,5,14,10,11,23,8,26,9,13,2,14],V)
line([3,9,8,7],P,2);line([6,18,6,15,1,16],Y);mirror()
poly([9,5,16,9,22,5,16,23],G);poly([10,6,20,11,20,6,10,11],R);circ(15,8,2,Y,K)
for y in [15,20,25]:circ(16,y,1,Y)
save('chestplate')
begin();poly([4,3,16,3,16,14,14,29,3,29],V);line([5,7,5,27],P,2);mirror()
d.rectangle([4,3,27,7],B,K);d.rectangle([12,3,19,7],Y,K)
for x in [9,22]:
 for y in [12,21]:gem(x,y,4,5,G if (x+y)%2 else K)
line([5,26,13,26],Y,2);line([18,26,26,26],Y,2);save('leggings')
begin();poly([7,5,15,5,14,27,4,27,0,22,3,16,6,20],V);line([7,8,14,8],G,3);line([5,25,13,25],B,3)
line([9,12,8,19,5,21],P,2);bell(4,16);gem(11,14,3,3,Y);mirror();save('boots')
def sludge(frame):
 begin()
 edge='#090908';deep='#191511';mid='#35281c';slick='#58452a';wet='#b1a763'
 # Black spill, irregular lobes and a liquid fringe.
 for x,y,w,h in [(15,21,13,4),(9,24,5,2),(22,24,6,2),(26,20,4,2),(4,19,3,2),(16,26,2,2)]:
  d.ellipse((x-w,y-h,x+w,y+h),deep,edge)
 for x,y,w,h in [(14,18,11,5),(11,16,6,4),(19,15,6,5),(15,12,5,4)]:
  d.ellipse((x-w,y-h,x+w,y+h),mid,edge)
 poly([5,18,10,16,15,17,19,13,24,15,26,20,20,22,16,21,11,23,5,21],deep,None)
 line([6,17,9,14,13,14,15,16,20,16,22,14],slick,2)
 line([12,12,14,10,17,10],slick,2)
 line([13,11,15,10],wet);line([8,15,10,14],wet)
 line([6,21,10,20,13,21,17,19,21,20,25,18],mid,2)
 line([8,23,12,22],slick);line([19,23,22,22,25,23],slick)
 for x,y in [(10,18),(21,17),(17,23),(6,20),(23,12),(15,14),(27,21)]:
  d.point((x,y),wet)
 for x,y,t in [(7,11,0),(22,9,3),(16,18,6)]:
  k=(frame+t)%8
  if k<6:
   r=1+k//3
   circ(x,y-k//3,r,deep,edge);d.point((x-1,y-1-k//3),wet)
  else:
   d.point((x-2,y-3),slick);d.point((x+2,y-4),wet)
 for x,y in [(2,24),(12,28),(28,27),(29,15)]:
  circ(x,y,1,mid,edge)
 for x,t in [(8,4),(23,0)]:
  y=25+(t+frame)%6
  line([x,24,x,min(y,27)],edge,2);circ(x,y,1,deep,edge)
 for x,t in [(11,0),(18,3),(26,6)]:
  h=(frame+t)%8
  line([x,8-h//3,x-1,6-h//3,x+1,4-h//3,x,2-h//3],('#748337' if h<5 else '#474b21'))
 return im
frames=[sludge(i) for i in range(8)]
items.append(frames[0])
strip=Image.new('RGBA',(32,256))
for i,t in enumerate(frames):strip.paste(t,(0,32*i))
strip.save(tex/'item/chocolate.png')
(tex/'item/chocolate.png.mcmeta').write_text(json.dumps({'animation':{'frametime':3,'interpolate':False}}))
begin();d.ellipse((5,2,26,29),B,K);d.ellipse((7,4,23,25),V);gem(15,16,7,10,G);gem(15,16,4,6,K);spark(11,8,4,W);bell(16,18);save('spawn_egg')
(root/'models/item/spawn_egg.json').write_text(json.dumps(dict(parent='minecraft:item/generated',textures={'layer0':'joker:item/spawn_egg'}),indent=2))
def suit(i,x,y,r,c):
 if i==0:
  for a in [-1,1]:circ(x+a*r*.43,y-r*.34,r*.5,c)
  poly([x-r*.92,y-r*.25,x+r*.92,y-r*.25,x,y+r],c,None)
 elif i==1:poly([x,y-r,x+r*.74,y,x,y+r,x-r*.74,y],c,None)
 else:
  for a in [-1,1]:circ(x+a*r*.43,y+r*.14,r*.5,c)
  if i==2:circ(x,y-r*.48,r*.5,c)
  else:poly([x-r*.92,y+r*.06,x+r*.92,y+r*.06,x,y-r],c,None)
  poly([x,y,x-r*.42,y+r,x+r*.42,y+r],c,None)
tiles=[]
for i in range(4):
 begin(64);d.rounded_rectangle((2,2,61,61),6,W,K,3);d.rounded_rectangle((6,6,57,57),4,None,Y,2)
 for x,y,r in [(32,32,17),(13,13,5),(50,50,5)]:suit(i,x,y,r,R if i<2 else K)
 tiles.append(im)
for i in range(4):
 begin(64);suit(i,32,32,30,W);tiles.append(im)
begin(64);d.rectangle((0,0,63,63),'white');tiles.append(im)
begin(64)
for r in range(31,0,-1):circ(32,32,r,(255,255,255,int(255*(1-r/32)**2)))
tiles.append(im)
begin(64);spark(32,32,31,'white');tiles.append(im)
begin(64)
font=ImageFont.truetype('C:/Windows/Fonts/arialbd.ttf',19)
d.text((31,32),'MISS!',anchor='mm',font=font,fill=Y,stroke_width=2,stroke_fill=K)
tiles.append(im)
begin(64)
for r,c,w in [(30,Y,2),(26,P,1),(15,G,2)]:d.ellipse((32-r,32-r,32+r,32+r),outline=c,width=w)
for i in range(12):
 a=i*pi/6;gem(32+20*cos(a),32+20*sin(a),3,4,G if i%2 else Y)
suit(3,32,32,12,W);tiles.append(im)
begin(64)
for i in range(16):
 a=i*pi/8
 poly([32,32,32+30*cos(a),32+30*sin(a),32+30*cos(a+pi/8),32+30*sin(a+pi/8)],V if i%2 else G,None)
tiles.append(im)
begin(64);im.alpha_composite(items[6].resize((64,64),0));tiles.append(im)
begin(64)
for y in range(64):line([0,y,63,y],(255,255,255,255-int(y*3.99)))
tiles.append(im)
atlas=Image.new('RGBA',(256,256))
for i,t in enumerate(tiles):atlas.paste(t,(64*(i%4),64*(i//4)))
atlas.save(tex/'entity/show.png')
for i,name in enumerate(['z','x','c','jump']):
 begin(64);d.rectangle([0,0,63,63],K)
 for r in range(32,0,-1):circ(32,32,r,(74-r,21,110-r*2))
 for k in range(12):
  a=k*pi/6;line([32,32,32+45*cos(a),32+45*sin(a)],V,2)
 if i==0:
  d.ellipse([4,32,60,54],outline=G,width=4);circ(32,16,6,Y)
  for points in [[32,22,30,37,17,56],[30,37,45,40,50,31],[9,18,31,26,54,8]]:line(points,W,6)
  spark(12,14,8,Y);spark(52,43,8,G)
 if i==1:
  for k in range(3):
   line([2,51+k*5,38,13+k*8],G,3)
   im.alpha_composite(tiles[[0,3,1][k]].resize((22,32),0).rotate(27-k*28,expand=True),(3+k*13,6+k*5))
  spark(51,47,9,Y)
 if i==2:
  d.rectangle((10,31,54,56),V,K)
  for x in [14,27,40]:d.rectangle((x,32,x+6,53),G)
  poly([4,34,31,11,60,34],R);poly([21,34,31,11,42,34],W)
  line([5,34,59,34],Y,4);gem(32,46,9,11,K);spark(31,11,10,Y)
  im.alpha_composite(items[6].resize((37,37),0),(27,26))
 if i==3:
  poly([6,33,32,4,57,33,40,27,35,53,25,53,24,27],G);spark(33,20,9,W)
  d.arc((5,37,58,59),0,180,Y,4)
 d.rectangle([0,0,63,63],outline=[G,Y,P,G][i],width=2);save('skill_'+name)
sheet=Image.new('RGB',(768,244),'#232133')
for i,t in enumerate(items):
 n=96 if i<8 else 128
 tile=t.resize((n,n),0);sheet.paste(tile,(96*i if i<8 else 32+192*(i-8),0 if i<8 else 104),tile)
sheet.save('carnival-icons.png')
preview=Image.new('RGB',(576,192),'#938480')
for i in range(3):
 t=frames[i*3].resize((192,192),0);preview.paste(t,(192*i,0),t)
preview.save('sludge-preview.png')
