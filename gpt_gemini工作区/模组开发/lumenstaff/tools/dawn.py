"""Blockbench-compatible dawn wyrm. Body faces -Z, each spine link spans 16 model units."""
from pathlib import Path
from PIL import Image
import json
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/lumenstaff'
(root/'geo').mkdir(exist_ok=True)
(root/'textures/entity').mkdir(exist_ok=True)
palette=['103661','146ca3','38accc','f7e9c9','e99b32','ffe392','6fffff','153050','37adcd','ffffff','215598','40ffea']
atlas=Image.new('RGBA',(512,512))
for i,col in enumerate(palette):
    rgb=bytes.fromhex(col)
    for y in range(128):
        for x in range(128):
            k=1 if i in (6,9,11) else .88+.09*((x//2+y//3)%3)+(.18 if (y+abs(x%8-4))%9==0 else 0)
            atlas.putpixel((i%4*128+x,i//4*128+y),tuple(min(255,int(c*k)) for c in rgb)+(155 if i==8 else 255,))
atlas.save(root/'textures/entity/dawn.png')
bones=[]
def bone(n,p,parent=None):
    b=dict(name=n,pivot=list(p),cubes=[])
    if parent:b['parent']=parent
    bones.append(b)
    return b
def box(b,c,x,y,z,w,h,d,rx=0,ry=0,rz=0):
    assert w+d<64 and h+d<128
    a=dict(origin=[round(v-u/2,3) for v,u in zip((x,y,z),(w,h,d))],size=[w,h,d],uv=[c%4*128,c//4*128])
    if rx or ry or rz:a.update(pivot=[x,y,z],rotation=[rx,ry,rz])
    b['cubes'].append(a)
for i in range(10):
    z=i*16
    b=bone('link'+str(i),(0,0,z))
    r=[7,7,9,9,8,7,6,5,3.7,2.4][i]
    box(b,0,0,0,z+8,r*1.72,r*1.45,20)
    box(b,3,0,-r*.57,z+8,r*1.23,r*.48,17)
    for k in (0,1):
        a=z+4+k*8
        box(b,1,0,r*.56,a,r*1.58,r*.54,9,-6)
        box(b,4,0,r*.78,a-3,r*1.43,.85,1.4)
        box(b,2,0,r*.93,a+1,r*.36,r*.51,6,-23)
        for s in (-1,1):
            box(b,1+k,s*r*.81,0,a,r*.37,r*1.07,9,0,s*9)
            box(b,6,s*r*.99,r*.13,a,.58,.83,7,-17)
    box(b,5,0,r*1.27,z+9,1.5,r*.94,2.2,-32)
    if i in (2,4):
        for s in (-1,1):
            leg=bone('leg%d_%d'%(i,s),(s*6,-2,z+4),b['name'])
            box(leg,1,s*9,-6,z+6,6,10,7,-24)
            box(leg,4,s*9,-10,z+8,5,3,6)
            foot=bone('foot%d_%d'%(i,s),(s*9,-10,z+8),leg['name'])
            box(foot,2,s*9,-13,z+6,4,8,4,30)
            box(foot,0,s*9,-17,z+3,6,3,6)
            for j in (-1,0,1):box(foot,5,s*9+j*2,-18,z-.6,1.3,2,4,-18)
    if i==9:
        for s in (-1,1):
            box(b,2,4*s,0,z+9,5,1.7,16,0,s*30)
            box(b,5,6*s,.5,z+11,1.2,1.4,16,0,s*36)
head=bone('head',(0,0,0),'link0')
box(head,1,0,1,-5,17,13,15)
box(head,0,0,.6,-14,12,7,9)
box(head,3,0,-1,-19,10,4,5)
box(head,4,0,4,-13,3,2,12,-21)
box(head,6,0,8,-9,4,2,5,-19,0,45)
jaw=bone('jaw',(0,-3,-5),'head')
box(jaw,3,0,-5,-13,10,3,15)
box(jaw,7,0,-3.4,-14,9,1,12)
for s in (-1,1):
    x=s*8
    box(head,7,x,2,-9,2,4,7,15)
    box(head,11,x*1.08,2,-9,2,2,5,16)
    box(head,9,x*1.16,2,-10,1,2,1)
    box(head,5,x,4.7,-9,3,1.5,10,19)
    box(head,7,s*3,1,-20,2,1,2)
    box(head,4,s*6,9,1,4,5,12,-39)
    box(head,4,s*6,11,4,3,5,4)
    box(head,5,s*7,14,8,2,3,12,-26,s*10)
    box(head,5,s*6,14,3,1.5,7,2,-18)
    for k in range(3):
        box(head,2,s*(10-k),2-k*3,2-k,4,3,13,-21+k*13,s*26)
        box(head,5,s*(13-k),4-k*3,7-k,1,1,6,-22+k*13,s*26)
        box(head,3,s*4,-3.1,-17+k*3,1,2.6,1)
    for i in range(3):
        x=6+i*20
        n='wing%d_%d'%(i,s)
        b=bone(n,(s*x,5,35),'link2' if i==0 else 'wing%d_%d'%(i-1,s))
        box(b,0,s*(x+10),5,35,21,3.1-i*.7,3.5-i*.65)
        box(b,5,s*(x+10),6.4-i*.32,35,21,.8,1.9)
        box(b,4,s*(x+1),5,35,4,4,5)
        for k in range(4):
            length=40-i*11+[0,-5,-8,-7][k]
            box(b,8,s*(x+2.5+k*5),5,35+length/2,5,.45,length)
            box(b,6,s*(x+2.5+k*5),5,35+length,5,.65,1)
        box(b,4,s*(x+1),5,51-i*3,1.4,1.2,34-i*7)
        box(b,5,s*(x+1),5,31,1.4,1.4,8)
geo={'description':dict(identifier='geometry.lumenstaff.dawn',texture_width=512,texture_height=512,visible_bounds_width=24,visible_bounds_height=16,visible_bounds_offset=[0,0,0]),'bones':bones}
(root/'geo/dawn.geo.json').write_text(json.dumps({'format_version':'1.12.0','minecraft:geometry':[geo]},separators=(',',':')))
print(len(bones),sum(len(b['cubes']) for b in bones))

