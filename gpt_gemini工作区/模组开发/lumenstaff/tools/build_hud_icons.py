"""Generate original HUD pictograms with supersampled workshop line art."""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter
OUT=Path(__file__).resolve().parents[1]/"src/main/resources/assets/lumenstaff/textures/gui"
OUT.mkdir(parents=True,exist_ok=True)
SS=5
CYAN=(114,225,255,255)
ICE=(231,254,255,255)
GOLD=(255,208,119,250)
VIOLET=(156,136,255,240)
def icon(kind):
    im=Image.new("RGBA",(48*SS,48*SS))
    d=ImageDraw.Draw(im)
    def path(pts,c=ICE,w=1):
        d.line([(round(x*SS),round(y*SS)) for x,y in pts],fill=c,width=round(w*SS),joint="curve")
    def ellipse(x,y,rx,ry,c,w=0):
        box=[round(a*SS) for a in (x-rx,y-ry,x+rx,y+ry)]
        if w:d.ellipse(box,outline=c,width=round(w*SS))
        else:d.ellipse(box,fill=c)
    def diamond(x,y,r,c=GOLD):
        d.polygon([(round(a*SS),round(b*SS)) for a,b in [(x,y-r),(x+r*.75,y),(x,y+r),(x-r*.75,y)]],fill=c)
    def reg(x,y,r,n,a=0):
        return [(x+r*math.cos(a+i*math.tau/n),y+r*math.sin(a+i*math.tau/n)) for i in range(n)]
    def closed(p,c,w=1):
        path(p+[p[0]],c,w)
    if kind=="orbs":
        ellipse(24,23,18,14.7,(64,135,204,235),.75)
        for i,(x,y) in enumerate(reg(24,23,18,8,-math.pi/2)):
            y=23+(y-23)*.816
            ellipse(x,y,2.9,2.9,CYAN if i%2 else VIOLET,.9)
            ellipse(x,y,1.35,1.35,ICE)
            path([(x+(x-24)*.17,y+(y-23)*.17),(x+(x-24)*.26,y+(y-23)*.26)],GOLD,.8)
        diamond(24,23,5.8,ICE)
        path([(17,23),(31,23)],CYAN,.9)
        path([(24,16),(24,31)],CYAN,.9)
    elif kind=="seal":
        ellipse(24,27,19,14,VIOLET,1)
        ellipse(24,27,15.7,11.5,CYAN,1)
        pts=reg(24,27,14.5,6,-math.pi/2)
        pts=[(x,27+(y-27)*.75) for x,y in pts]
        closed(pts[::2],(138,196,255,230),.85)
        closed(pts[1::2],(138,196,255,230),.85)
        for x,y in pts:diamond(x,y,1.4,GOLD)
        bolt=[(28,4),(17,21),(23,20),(19,34),(33,15),(26,16),(29,4)]
        d.polygon([(int(x*SS),int(y*SS)) for x,y in bolt],fill=ICE)
        path([(28,4),(17,21),(23,20),(19,34)],CYAN,1.4)
    else:
        path([(5,39),(13,40),(23,36),(28,29),(27,23),(22,21),(16,23),(12,29),(15,33),(21,31),(24,27),(27,19),(31,13),(40,10)],(58,165,224,208),3.2)
        path([(5,39),(13,40),(23,36),(28,29),(27,23),(22,21),(16,23),(12,29),(15,33),(21,31),(24,27),(27,19),(31,13),(40,10)],ICE,1.5)
        closed([(26,23),(10,9),(13,17),(6,14),(10,23),(17,22)],CYAN,1.2)
        closed([(26,23),(34,17),(43,20),(37,23),(40,28),(34,26)],CYAN,1.2)
        closed([(29,17),(31,12),(35,8),(35,4),(39,9),(43,10),(46,13),(39,15),(43,17),(35,17),(30,19)],ICE,1.25)
        diamond(41,12,1.35,GOLD)
        for x,y in [(7,33),(13,7),(35,35),(41,24)]: diamond(x,y,1.25,GOLD)
    glow=im.filter(ImageFilter.GaussianBlur(1.65*SS))
    return Image.alpha_composite(glow,im).resize((48,48),Image.Resampling.LANCZOS)
if __name__=="__main__":
    for kind in ("orbs","seal","dragon"):
        im=icon(kind)
        assert im.mode=="RGBA" and im.getchannel("A").getextrema()==(0,255)
        im.save(OUT/f"{kind}.png",optimize=True)
