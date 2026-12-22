"""Original pixel sprites. Run from the mod root with Pillow."""
from PIL import Image,ImageDraw,ImageFont
from pathlib import Path
import json
root=Path('src/main/resources/assets/crescentbow')
ink,navy,blue,ice,white,bronze,gold,light,violet=['#'+c for c in '10132c 25315c 427ac6 62eafa efffff 955235 f9b948 fff4a4 9a78ff'.split()]
def canvas(n):
 global im,d
 im=Image.new('RGBA',(n,n))
 d=ImageDraw.Draw(im)
def save(name):
 p=root/('textures/'+name+'.png')
 p.parent.mkdir(parents=True,exist_ok=True)
 im.save(p)
def star(x,y,r,c):
 for i in range(-r,r+1):
  w=max(0,int(r*.45)-abs(i))
  d.line((x-w,y+i,x+w,y+i),c)
 d.line((x-r,y,x+r,y),c)
 d.point((x,y),white)
def model(name,obj):
 (root/('models/item/'+name+'.json')).write_text(json.dumps(obj,indent=2)+'\n')
bows=[]
names=['crescent_bow','nock','draw','perfect','overdraw']
for k,name in enumerate(names):
 canvas(64)
 a=[7,9,12,14,14][k]
 b=[33,39,47,55,55][k]
 c=[ice,ice,ice,gold,violet][k]
 hi=light if k==3 else white
 string=[(59,a),(b,b),(a,59)]
 d.line(string,navy,3)
 d.line(string,c)
 if k:
  h=2 if b>54 else 3
  d.line((h,h,b,b),ink,4)
  d.line((h,h,b,b),c,2)
  d.line((h,h,b,b),hi)
  d.polygon([(h,h),(h+13,h+5),(h+7,h+7),(h+5,h+13)],ink)
  d.polygon([(h+1,h+1),(h+10,h+5),(h+5,h+5),(h+5,h+10)],c)
  for i in (2,5,8):
   d.line([(b-i-5,b-i),(b-i,b-i),(b-i,b-i-5)],c,2)
 for flip in [False,True]:
  def pts(p):return [(y,x) if flip else (x,y) for x,y in p]
  def poly(col,*p):d.polygon(pts(p),col)
  def line(col,w,*p):d.line(pts(p),col,w)
  t=a-7
  poly(ink,(17,22),(18,13),(26,5),(39,1),(33,7),(46,5+t),(53,6+t),(62,2+t),(60,12+t),(54,16+t),(54,12+t),(43,14+t),(37,19+t),(38,14+t),(26,21),(22,25))
  poly(navy,(19,21),(21,13),(29,8),(47,6+t),(56,8+t),(42,13+t),(24,21))
  poly(blue,(22,16),(32,8),(49,7+t),(39,11+t),(29,13))
  poly(c,(23,16),(31,9),(45,7+t),(34,10+t),(28,13))
  line(hi,1,(24,15),(31,9),(41,8+t))
  poly(bronze,(18,19),(20,13),(27,6),(37,2),(27,12),(24,19))
  poly(gold,(19,17),(21,12),(27,6),(37,2),(28,8),(24,15))
  line(light,1,(20,14),(27,7),(34,4))
  line(gold,2,(25,20),(39,13+t),(51,11+t),(58,8+t))
  poly(gold,(49,6+t),(56,7+t),(61,3+t),(58,12+t),(55,14+t),(56,10+t))
  line(light,1,(51,7+t),(57,8+t),(60,5+t))
  line(ink,3,(44,12+t),(45,19+t))
  line(gold,1,(44,12+t),(45,19+t))
  x,y=pts([(45,20+t)])[0]
  star(x,y,3,c)
  if k==3:
   for x,y in pts([(35,24),(49,37)]):star(x,y,3,light)
 linepts=[(14,28),(28,14)]
 for w,col in [(10,ink),(7,bronze),(5,gold),(3,navy)]:d.line(linepts,col,w)
 for r,col in [(8,ink),(6,gold),(5,navy),(4,c),(2,hi)]:
  d.polygon([(21-r,21),(21,21-r),(21+r,21),(21,21+r)],col)
 if k==3:star(21,21,10,white)
 save('item/'+name)
 bows.append(im)
 obj={'parent':'minecraft:item/bow','textures':{'layer0':'crescentbow:item/'+name},'overrides':[]}
 if not k:obj['overrides']=[{'predicate':{'crescentbow:phase':i/4},'model':'crescentbow:item/'+n} for i,n in enumerate(names) if i]
 if k: model(name,obj)
icons=[]
for i,n in enumerate(['leap','ricochet','starfall']):
 canvas(20)
 if i==0:
  d.ellipse((2,2,17,17),blue)
  d.ellipse((3,2,17,16),ice)
  d.ellipse((6,0,19,14),ink)
  for y in [10,6]:
   d.line([(8,y+4),(12,y),(16,y+4)],white if y==6 else blue,2)
  star(12,3,2,gold)
 if i==1:
  d.line([(1,7),(8,15),(16,4)],violet,3)
  d.line([(1,7),(8,15),(16,4)],white)
  d.line([(10,4),(17,3),(17,10)],ice,2)
  d.line((2,18,14,18),gold)
  star(8,15,3,light)
 if i==2:
  for x,y,r in [(4,10,2),(15,14,2),(8,14,4)]:
   d.polygon([(x-1,y),(x+5,y-13),(x+1,y)],bronze)
   d.line((x,y,x+4,y-11),gold)
   star(x,y,r,light)
 if i==0:
  d.arc((1,1,18,18),90,191,light)
  star(4,14,1,white)
 elif i==1:
  d.line([(3,16),(8,11),(13,16)],gold)
  star(16,4,2,white)
 else:
  d.arc((1,1,18,18),195,328,light)
  star(14,3,2,white)
 save('gui/'+n)
 icons.append(im)
arrows=[]
for n,c in zip(['quick','full','perfect','fan','ricochet','starfall'],[blue,ice,gold,'#76ffc0',violet,'#ff8862']):
 canvas(32)
 d.rectangle((1,1,15,3),navy)
 d.line((1,2,15,2),white)
 d.polygon([(15,2),(10,0),(9,0),(11,2),(9,4),(10,4)],c)
 for x in [0,2,4]:d.line([(x,0),(x+2,2),(x,4)],c)
 d.point((13,2),white)
 d.rectangle((0,5,4,9),navy)
 star(2,7,2,c)
 save('entity/'+n)
 arrows.append(im)
sheet=Image.new('RGBA',(1200,484),ink)
s=ImageDraw.Draw(sheet)
def label(x,y,t,size=18):
 s.text((x,y),t,font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',size),fill=light,anchor='mm')
label(600,35,'弦月 · 落星神弓     /     月相与弦鸣',26)
def place(pic,x,y,m):
 sheet.alpha_composite(pic.resize((pic.width*m,pic.height*m),Image.Resampling.NEAREST),(x,y))
for i,pic in enumerate(bows):
 x=120+i*240
 place(pic,x-96,72,3)
 label(x,282,['静弦','搭箭','蓄力','黄金弦鸣','过弦'][i])
s.line((30,311,1170,311),navy,2)
for i,pic in enumerate(icons):
 x=88+i*148
 place(pic,x-50,337,5)
 label(x,457,['凌月踏空','折月回风','落星贯月'][i])
for i,pic in enumerate(arrows):
 x=510+228*(i%3)
 y=339+73*(i//3)
 place(pic.crop((0,0,16,5)),x,y,6)
 label(x+137,y+15,['速射','满弦','完美','流云','折月','落星'][i])
sheet.save('art/preview.png')

