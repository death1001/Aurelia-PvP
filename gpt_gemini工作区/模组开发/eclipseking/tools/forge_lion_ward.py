"""Rebuild the ward and blade strip, using authored symmetric vector plates, without downloaded art."""
from PIL import Image, ImageDraw
from pathlib import Path
import math
out=Path(__file__).resolve().parents[1]/'src/main/resources/assets/eclipseking/textures/fx'
out.mkdir(parents=True,exist_ok=True)
S=3
im=Image.new('RGBA',(256*S,256*S))
d=ImageDraw.Draw(im)
def poly(points,fill,edge=None,w=1):
    xy=[(round(x*S),round(y*S)) for x,y in points]
    d.polygon(xy,fill=fill)
    if edge:d.line(xy+[xy[0]],fill=edge,width=w*S,joint='curve')
def mirror(points):return [(256-x,y) for x,y in points]
dark=(38,22,39,240); amber=(196,121,47,250); gold=(253,209,111,250); ivory=(255,238,169,255)
# Faceted scalloped nimbus around a negative-space monarch face.
for i in range(36):
    a=math.tau*i/36;b=a+math.tau/36*.71
    def at(t,r):return 128+math.sin(t)*r,128-math.cos(t)*r
    poly([at(a,116),at(a,120),at(b,120),at(b,116)],gold)
for pts,c in [
    ([(128,33),(111,47),(71,30),(78,65),(43,69),(63,90),(29,110),(53,119),(40,149),(65,144),(58,177),(82,166),(86,193),(106,179),(128,213)],dark),
    ([(108,61),(75,38),(81,69),(93,75)],gold),
    ([(86,68),(51,74),(71,87),(89,80)],amber),
    ([(69,87),(38,109),(60,111),(83,94)],gold),
    ([(61,117),(45,143),(70,134),(85,106)],amber),
    ([(76,139),(64,166),(88,152),(98,124)],gold),
    ([(91,154),(88,182),(112,164),(114,143)],amber),
    ([(113,170),(107,179),(128,206),(128,184)],gold),
    ([(128,67),(111,64),(92,81),(83,101),(106,94),(122,105),(128,93)],amber),
    ([(85,95),(100,82),(125,98),(123,110),(109,100)],gold),
    ([(95,103),(116,112),(119,118),(104,115)],ivory),
    ([(91,112),(101,121),(112,121),(108,135),(95,147),(87,142)],amber),
    ([(128,110),(119,115),(111,132),(120,140),(128,137)],gold),
    ([(128,143),(119,143),(109,151),(119,159),(128,155)],ivory),
    ([(114,162),(119,163),(120,174)],ivory),
]:
    poly(pts,c);poly(mirror(pts),c)
poly([(99,57),(94,28),(115,42),(128,17),(141,42),(162,28),(157,57),(128,69)],dark,gold,2)
poly([(128,30),(134,49),(128,58),(122,49)],ivory)
poly([(115,139),(128,135),(141,139),(128,149)],dark,gold)
im.resize((256,256),Image.Resampling.LANCZOS).save(out/'lion_ward.png')
im=Image.new('RGBA',(32,16));d=ImageDraw.Draw(im)
for y,c in enumerate([(0,0,0,0),(32,18,34,48),(36,22,35,170),(56,34,40,230),(118,57,28,244),(185,103,30,240),(235,159,59,255),(255,216,112,255),(255,240,164,253),(251,199,94,244),(229,132,52,192),(139,60,33,120),(53,30,37,70),(27,19,31,38),(10,10,10,10),(0,0,0,0)]):
    d.line((0,y,31,y),fill=c)
im.save(out/'halberd_edge.png')
