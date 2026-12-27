"""Build two form atlases from the original UV palette; preserve the knight's black visor."""
from pathlib import Path
from math import sin,cos,atan2,hypot,pi
from PIL import Image
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/eclipseking/textures'
base=Image.open(root/'entity/eclipse_king.png').convert('RGBA'); glow=Image.open(root/'entity/eclipse_king_glowmask.png').convert('RGBA')
for f in (2,3):
    out=base.copy(); em=glow.copy()
    for y in range(base.height):
        for x in range(base.width):
            r,g,b,a=base.getpixel((x,y))
            if not a or max(r,g,b)<12: continue
            R,G,B,A=glow.getpixel((x,y))
            metal=b>=r*.92 and g>=r*.80
            # Branching, broken fault line in atlas coordinates. Retain broad shadow planes.
            seam=min(abs((x*.71-y*.43+abs((y%13)-6)*.95+6*sin(y*.14))%15-7.5),
                     abs((x*.47+y*.80+4*sin(x*.32))%23-11.5) if (x//8+y//9)%3==0 else 22)
            tone=max(r,g,b)
            if metal and seam<(1.1 if f==2 else 1.42):
                if f==2: color=(min(166,65+tone//2),15,32,255); light=(117,11,24,145)
                else: color=(255,199,94,255) if seam<.57 else (218,58,26,255);light=color
                out.putpixel((x,y),color);em.putpixel((x,y),light)
            elif metal:out.putpixel((x,y),(min(255,int(r*(.99 if f==2 else 1.25))+7),int(g*.68),int(b*.72),a))
            elif r>g*1.65 and b>g:out.putpixel((x,y),(min(225,int(r*(.82 if f==2 else 1.3))),max(8,int(g*.62)),int(b*.67),a))
            elif r>g>b and r>120:
                out.putpixel((x,y),(min(255,r+10),int(g*(.56 if f==2 else .8)),int(b*.57),a))
            if A:em.putpixel((x,y),(min(255,R+14),int(G*(.34 if f==2 else .72)),int(B*.42),A))
    out.save(root/f'entity/eclipse_form{f}.png');em.save(root/f'entity/eclipse_form{f}_glow.png')
    disk=Image.new('RGBA',(128,128))
    for y in range(128):
        for x in range(128):
            dx=(x-63.5)/62;dy=(y-63.5)/62; d=hypot(dx,dy); ang=atan2(dy,dx)
            rim=.73+.015*sin(ang*7)+.007*cos(ang*19)
            if d<rim-.035:val=(17,8,23,255)
            elif d<rim:val=(162,35,39,255)
            elif d<rim+.033:val=(255,173 if f==2 else 218,84,255)
            else:
                reach=.085+.115*(.5+.5*cos(ang*12+sin(ang*5)))**4
                val=(255,70 if f==2 else 104,34,round(175*max(0,1-(d-rim-.033)/reach)**2))
            disk.putpixel((x,y),val)
    disk.save(root/f'fx/eclipse_disc{f}.png')
