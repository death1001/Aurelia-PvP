#!/usr/bin/env python3
"""Generate original replaceable pixel-art textures. Packaging does not run this script."""
from pathlib import Path
from PIL import Image,ImageDraw
from math import sin,cos,pi
ROOT=Path(__file__).resolve().parents[1]/"src/main/resources/assets/infinitygauntlet/textures"
STONES=[
 ("power", (166,79,238), [(16,2),(25,7),(27,20),(17,30),(6,23),(4,11)]),
 ("space", (66,144,247), [(9,4),(23,4),(28,10),(25,23),(17,29),(6,23),(4,11)]),
 ("reality",(229,54,92), [(17,2),(27,13),(22,24),(12,30),(5,21),(8,10)]),
 ("soul",(249,138,55), [(17,2),(25,11),(28,20),(23,27),(13,30),(5,23),(5,15)]),
 ("time",(66,200,131), [(11,3),(23,5),(27,12),(25,23),(18,29),(8,26),(4,17),(6,9)]),
 ("mind",(251,211,58), [(17,2),(24,8),(26,19),(18,29),(10,25),(6,16),(9,8)])]
def shade(c,k):return tuple(max(0,min(255,round(v*k))) for v in c)
def gem(name,col,poly):
 im=Image.new("RGBA",(32,32));d=ImageDraw.Draw(im);d.polygon(poly,fill=(26,26,45))
 center=(16,16); inner=[(round((x*3+16)/4),round((y*3+16)/4)) for x,y in poly]
 for i,(p,q) in enumerate(zip(inner,inner[1:]+inner[:1])):
  d.polygon([p,q,center],fill=shade(col,[1.05,1.23,.83,.50,.70,.98,1.15,1.08][i]))
 d.polygon([(11,11),(17,7),(23,12),(18,21),(12,22),(8,17)],fill=shade(col,.94))
 d.line([(9,16),(12,11),(17,8),(21,11)],fill=shade(col,1.4),width=1)
 d.line([(11,10),(14,8)],fill=(254,249,229),width=2)
 d.point((20,23),fill=(242,228,217)); im.save(ROOT/"item"/(name+"_stone.png"))
def gauntlet():
 im=Image.new("RGBA",(32,32));d=ImageDraw.Draw(im)
 fingers=[(8,7,11,16),(12,4,15,15),(16,3,19,15),(20,5,23,16)]
 for i,(x,y,X,Y) in enumerate(fingers):
  d.rounded_rectangle((x,y,X,Y),1,fill=(101,62,32),outline=(52,35,35))
  d.line((x+1,y+1,x+1,Y-2),fill=(245,200,108))
  d.rectangle((x+1,y+3,X-1,y+5),fill=STONES[i][1])
 d.polygon([(7,12),(23,12),(25,16),(28,12),(30,14),(27,21),(21,26),(10,25),(6,19)],fill=(135,81,42),outline=(57,38,40))
 d.polygon([(8,14),(21,13),(24,17),(20,23),(11,22)],fill=(211,155,76),outline=(106,68,41))
 d.polygon([(14,15),(18,14),(21,17),(18,21),(14,20),(12,17)],fill=(37,31,51),outline=(255,213,123))
 d.polygon([(15,16),(18,15),(19,17),(17,20),(14,18)],fill=STONES[5][1])
 d.rectangle((24,16,26,18),fill=STONES[4][1])
 d.polygon([(9,23),(21,24),(20,30),(9,29)],fill=(128,77,48),outline=(53,37,39))
 d.line((11,25,19,26),fill=(245,199,116),width=2);im.save(ROOT/"item/infinity_gauntlet.png")
def wall():
 im=Image.new("RGBA",(64,64),(236,52,91,38));d=ImageDraw.Draw(im)
 d.rectangle((0,0,63,63),outline=(255,132,163,216),width=2)
 d.rectangle((4,4,59,59),outline=(226,87,119,108))
 for o in range(-72,130,12):
  d.line([(o,4),(o+54,59)],fill=(252,116,158,50),width=1)
  d.line([(o,4),(o-54,59)],fill=(255,173,180,42),width=1)
 d.polygon([(32,12),(45,32),(32,52),(19,32)],outline=(255,172,193,160),width=2)
 d.polygon([(32,21),(39,32),(32,43),(25,32)],outline=(255,221,226,180));im.save(ROOT/"entity/reality_wall.png")
if __name__=="__main__":
 for sub in ("item","entity"):(ROOT/sub).mkdir(parents=True,exist_ok=True)
 for n,c,p in STONES:gem(n,c,p)
 gauntlet();wall()
