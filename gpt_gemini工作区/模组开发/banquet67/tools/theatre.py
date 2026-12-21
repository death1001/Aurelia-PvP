"""Generate the stage atlas, interface and decorative textures."""
from pathlib import Path
import json,math
import numpy as np
from PIL import Image,ImageDraw,ImageFont
R=Path(__file__).resolve().parents[1]/'src/main/resources/assets/banquet67'
T=R/'textures/gui'
T.mkdir(exist_ok=True)
gold='#ffc764';light='#fff4c6';dark='#200e25';wine='#781431';red='#f73068';ice='#79edff'
def tile(n):
 global im,d
 im=Image.new('RGBA',(256,256));d=ImageDraw.Draw(im);tiles[n]=im
def text(x,y,s,size,c=light,stroke=0):
 f=ImageFont.truetype('C:/Windows/Fonts/arialbd.ttf',size)
 d.text((x,y),s,fill=c,font=f,anchor='mm',stroke_width=stroke,stroke_fill=dark)
def star(x,y,r,c):
 d.polygon([(x+r*(1 if j%2==0 else .3)*math.cos(j*math.pi/4),y+r*(1 if j%2==0 else .3)*math.sin(j*math.pi/4)) for j in range(8)],c)
tiles={}
tile(0)
for x in range(256):
 v=(math.sin(x*.24)+1)/2
 h=round(70+48*math.sin(x/255*math.pi))
 d.line((x,0,x,h),(int(85+135*v),int(9+21*v),int(33+43*v)))
 d.line((x,h-10,x,h-7),gold)
 d.point((x,h-1),light)
 if x%8==0:d.line((x,h,x,h+10),gold,2)
 for a in [x,255-x]:
  if a<37:d.line((a,0,a,255),(int(90+86*v),12,43))
for x in (18,238):
 d.rectangle((x-17,163,x+17,173),gold);star(x,167,13,light)
for j in range(9):
 x=44+j*21;y=51+27*math.sin(j*math.pi/8)
 star(x,y,6,gold)
tile(1)
for x in range(256):
 k=math.sin(math.pi*x/255)*(.65+.35*math.cos(x*.15))
 d.line((x,0,x,255),(int(51+161*k),int(7+37*k),int(24+36*k)))
for x in (10,28,228,246):d.line((x,0,x,256),gold,5)
for y in (4,12,239,249):d.line((0,y,256,y),gold,6)
for y in (46,128,210):star(128,y,29,gold);star(128,y,16,wine)
tile(2)
for i in range(5):d.rounded_rectangle((14+i*5,35+i*5,242-i*5,221-i*5),44,fill=dark,outline=[wine,gold,dark,red,gold][i],width=3)
text(128,82,'BANQUET',26,gold);text(128,136,'67',95,light,3);text(128,187,'M E M B E R S',15,gold)
for x in (44,212):star(x,129,13,red)
tile(3)
for r in [123,117,91,86,46]:
 d.ellipse((128-r,128-r,128+r,128+r),outline=gold,width=2)
for i in range(24):
 a=i*math.pi/12
 x=128+103*math.cos(a);y=128+103*math.sin(a)
 star(x,y,8 if i%2==0 else 4,light)
 if i%3==0:
  d.line((128+46*math.cos(a),128+46*math.sin(a),128+85*math.cos(a),128+85*math.sin(a)),red,3)
text(128,126,'67',59,gold)
tile(4)
for x in range(8,256,16):
 y=14+round(42*abs(math.sin(x*.052)))
 d.line((x,0,x,y+80),gold,2)
 for j in range(3):d.ellipse((x-3,y+j*17,x+3,y+j*17+7),light)
 d.polygon([(x,y+50),(x-7,y+76),(x,y+127),(x+7,y+76)],light)
 d.polygon([(x,y+50),(x-7,y+76),(x,y+127)],'#ffa649')
 star(x,y+75,10,'white')
for y in [2,14,21]:d.line((0,y,256,y),gold,6)
tile(5)
d.rectangle((112,71,144,243),gold)
for x in [74,110,146,182]:d.rounded_rectangle((x-8,5,x+8,87),6,light)
d.rectangle((66,78,190,98),gold);star(128,220,17,light)
tile(6)
d.polygon([(87,148),(87,68),(123,5),(155,5),(155,148)],light)
d.rectangle((113,148,154,249),gold);d.rectangle((79,133,178,149),gold)
tile(7)
for y in range(256):
 l=round(38*math.sin(y*.065))
 d.line((0,y,255,y),(198+l,173+l,180+l))
for y in [3,11,194,200,244]:d.line((0,y,255,y),gold,6)
for x in [26,76,126,176,226]:star(x,166,18,light)
tile(8)
d.rounded_rectangle((27,14,228,241),8,fill='#f7dcaa',outline=gold,width=6)
d.rectangle((38,25,217,229),outline=wine,width=3)
text(128,59,'MENU',32,wine)
for i in range(7):d.line((64,91+i*14,191-i%3*19,91+i*14),wine,4)
text(128,203,'67',25,wine)
tile(9)
d.polygon([(26,10),(228,10),(209,107),(133,153),(133,230),(207,240),(207,249),(50,249),(50,240),(121,230),(121,153),(45,107)],'#ffdfaad0')
d.polygon([(44,56),(210,56),(195,101),(128,139),(59,101)],wine)
d.line((49,24,66,91),light,6)
tile(10)
for x in range(256):
 a=math.sin(x*math.pi/255)
 d.line((x,0,x,255),(int(140+105*a),int(61+150*a),int(18+89*a)))
tile(11)
for r,c in [(121,gold),(112,light),(86,wine),(81,light),(74,'#e1b983')]:
 d.ellipse((128-r,128-r,128+r,128+r),fill=c)
text(128,126,'67',64,wine)
tile(12)
star(128,128,124,light)
tile(13)
for x in range(256):
 d.line((x,0,x,255),(130+int(60*math.cos(x*.22)),9,39))
d.line((0,245,256,245),gold,10)
tile(14)
d.rectangle((0,0,255,255),light)
tile(15)
for y in range(256):
 d.line((0,y,255,y),(255,203,89,int(255*(1-y/256)**2)))
atlas=Image.new('RGBA',(1024,1024))
for i,t in tiles.items():atlas.paste(t,(i%4*256,i//4*256))
atlas.save(T/'hall.png')
tile(16)
for i in range(3):d.rounded_rectangle((4+i*4,6+i*4,250-i*4,248-i*4),24,fill='#1c0b21e8',outline=[gold,wine,gold][i],width=2)
for x in [22,232]:star(x,128,16,gold)
im.save(T/'plate.png')
tile(17)
d.polygon([(128+121*(1 if j%2==0 else .65)*math.cos(j*.314159),128+112*(1 if j%2==0 else .58)*math.sin(j*.314159)) for j in range(20)],red,outline=gold,width=5)
text(128,128,'MJ!',86,light,6)
im.save(T/'burst.png')
tile(18)
for x in range(256):
 for y in range(256):
  edge=max(abs(x-127.5),abs(y-127.5))/127.5
  im.putpixel((x,y),(59,9,76,round(199*edge**7)))
for k in [0,1]:
 for j in [0,1]:
  x,y=255*k,255*j;a,b=1-2*k,1-2*j
  d.line((x+4*a,y+35*b,x+4*a,y+9*b,x+10*a,y+4*b,x+35*a,y+4*b),gold,1)
  star(x+11*a,y+11*b,5,gold)
im.save(T/'edge.png')
tile(19)
for k in [0,1]:
 for j in range(12):
  pts=[(255*k+(1-2*k)*(4+21*abs(math.sin(y*.06+j*.6))+4*math.cos(y*.12+j)),y) for y in range(256)]
  d.line(pts,(211,83,255,120),2)
im.save(T/'veins.png')
