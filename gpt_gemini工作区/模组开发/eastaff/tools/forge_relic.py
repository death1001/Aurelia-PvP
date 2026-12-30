"""Generate original Epic Fight tracks and a polar inlay atlas. Run from eastaff."""
from pathlib import Path
import numpy as np
import json, math
from PIL import Image, ImageDraw
assets=Path('src/main/resources/assets/eastaff')
dest=assets/'animmodels/animations'
dest.mkdir(parents=True,exist_ok=True)
def rot(axis,degrees):
    a=math.radians(degrees)
    c,s=math.cos(a),math.sin(a)
    m=np.eye(3); i,j=(axis+1)%3,(axis+2)%3
    m[i,i]=m[j,j]=c;m[i,j]=-s;m[j,i]=s
    return m
def frame(r=np.eye(3),xyz=(0,0,0)):
    m=np.eye(4);m[:3,:3]=r;m[:3,3]=xyz
    return m.round(6).flatten().tolist()
def unit(v):return v/np.linalg.norm(v)
def aim(v,side):
    y=unit(v); z=unit(np.cross([side,0,0],y))*side
    return np.stack([np.cross(y,z),y,z],axis=1)
# Seconds, yaw, pitch, stance depth, blade pitch, right and left wrist targets in chest space.
idle=(0,3,.02,22,.26,-.37,-.34,-.31,-.44,-.16)
guard=(9,6,.045,12,.09,-.17,-.43,-.045,-.205,-.35)
clips={
 'rift':[(0,guard),(.28,(31,9,.07,44,.32,-.23,-.32,.14,-.24,-.34)),
 (.56,(53,-6,.085,98,.43,.14,-.23,.24,.08,-.29)),
 (.68,(23,4,.067,71,.21,.09,-.46,.06,.05,-.39)),
 (.79,(-29,14,.053,34,-.09,-.04,-.43,-.22,-.1,-.37)),
 (.98,(-51,19,.09,-12,-.22,-.19,-.23,-.35,-.22,-.14)),(1.19,(-38,13,.06,3,-.13,-.25,-.3,-.29,-.26,-.21)),(1.6,guard)],
 'chains':[(0,idle),(.3,(13,-5,.035,-16,.4,-.39,-.1,-.39,-.19,-.37)),
 (.63,(26,-10,.028,-34,.52,-.34,.06,-.45,.21,-.32)),
 (.85,(-19,9,.055,-23,.43,-.4,-.07,-.21,.04,-.53)),
 (1.05,(-16,6,.05,-16,.41,-.36,-.15,-.23,.02,-.51)),
 (1.23,(12,-5,.036,8,.33,-.39,-.22,-.15,-.09,-.28)),(1.48,(9,-2,.03,11,.29,-.38,-.26,-.16,-.1,-.29)),(1.8,idle)],
 'crown':[(0,idle),(.48,(24,12,.08,-21,.45,-.38,.05,-.19,-.3,-.32)),
 (.79,(15,-5,.04,26,.5,.01,-.37,-.44,-.24,-.22)),
 (1.25,(6,-18,.012,67,.3,.49,-.17,-.63,.02,-.14)),
 (1.82,(0,-16,.01,84,.25,.54,-.05,-.73,.075,-.06)),
 (2.32,(-8,-10,.026,79,.26,.5,-.12,-.69,.02,-.12)),
 (2.56,(-24,13,.075,14,.095,.03,-.49,-.57,-.28,.025)),
 (2.73,(-21,11,.06,3,.11,-.12,-.46,-.48,-.35,-.03)),(3,idle)]}
def pose(values):
    yaw,pitch,depth,sword,*hands=values
    d={'Coord':frame(rot(0,90)),'Root':frame(rot(1,yaw*.17),(0,.76-depth,0)),
       'Torso':frame(rot(1,yaw*.39)@rot(0,pitch*.4),(0,.05,0)),
       'Chest':frame(rot(1,yaw*.44)@rot(0,pitch*.6),(0,.30,0)),
       'Head':frame(rot(1,-yaw*.66)@rot(0,-pitch*.45),(0,.4,0))}
    for sign,key in [(1,'R'),(-1,'L')]:
        bend=math.degrees(math.acos(1-depth/.76))
        d['Thigh_'+key]=frame(rot(0,180+bend)@rot(2,sign*8),(.125*sign,0,0))
        d['Leg_'+key]=frame(rot(0,-2*bend),(0,.375,0))
        sh=np.array([sign*.37,-.12,0])
        shoulder=aim(sh,sign)
        d['Shoulder_'+key]=frame(shoulder,(0,.4,0))
        wrist=np.array(hands[:3] if sign==1 else hands[3:])
        v=wrist-sh; length=min(.568,np.linalg.norm(v));axis=unit(v)
        pole=np.array([sign*.47,-.73,.64])
        forward=(length**2+.3**2-.27**2)/(2*length)
        arm=axis*forward+unit(pole-axis*np.dot(pole,axis))*math.sqrt(.09-forward**2)
        fore=axis*length-arm
        u,h=aim(arm,sign),aim(fore,sign)
        d['Arm_'+key]=frame(shoulder.T@u,(0,.389,0))
        d['Hand_'+key]=frame(u.T@h,(0,.3,0))
        d['Tool_'+key]=frame(h.T@rot(0,sword if sign==1 else 0),(0,.27,0))
    return d
for name,keys in clips.items():
    samples=[pose(v) for t,v in keys]
    tracks=[dict(name=k,time=[t for t,v in keys],transform=[p[k] for p in samples]) for k in samples[0]]
    (dest/(name+'.json')).write_text(json.dumps(dict(animation=tracks),separators=(',',':')))
# Repeating etched lamellae, stepped borders, paired chevrons and individually cut seals.
img=Image.new('RGB',(512,512),'#190f1b')
draw=ImageDraw.Draw(img)
for i in range(16):
    x=i*32
    for u in range(32):
        b=math.sin(u*math.pi/32)**2
        draw.line((x+u,0,x+u,511),(int(42+88*b),int(9+12*b),int(22+13*b)))
    for y in range(0,512,128):
        draw.polygon([(x+16,y+5),(x+27,y+28),(x+24,y+98),(x+16,y+122),(x+8,y+98),(x+5,y+28)],'#1b1021','#ed9955')
        draw.line([(x+16,y+13),(x+21,y+33),(x+16,y+109),(x+11,y+33),(x+16,y+13)],'#ff3424',3)
        for j in range(4):
            m=y+34+j*15
            side=1 if ((i+3*j+y//128)%5)<2 else -1
            draw.polygon([(x+16-side*6,m-3),(x+16+side*6,m),(x+16-side*6,m+4)],'#ffda88')
        draw.line((x+1,y,x+1,y+128),'#e19546',2)
img.resize((128,64),Image.Resampling.LANCZOS).save(assets/'textures/item/engraving.png')
