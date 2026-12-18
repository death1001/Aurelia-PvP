from __future__ import annotations
import argparse,json,math
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont

p=argparse.ArgumentParser()
p.add_argument('resource_root',type=Path)
p.add_argument('namespace')
p.add_argument('item')
p.add_argument('--preview',type=Path)
a=p.parse_args()
res=a.resource_root/'assets'/a.namespace
for rel in ['models/item','textures/item','textures/particle']:
    (res/rel).mkdir(parents=True,exist_ok=True)

# Clean 16-pixel tiles. Hard highlights give a metal profile without random noise.
pal = {
    'charcoal': ((7,16,29),(47,79,106),(101,157,170)),
    'trim': ((85,53,36),(202,154,70),(255,224,139)),
    'azure': ((10,66,94),(40,203,218),(208,255,251)),
    'lens': ((17,102,142),(95,232,236),(246,255,255)),
    'ivory': ((39,67,89),(138,183,201),(234,245,248)),
    'inner': ((10,31,59),(45,92,130),(137,220,246)),
    'obsidian': ((4,8,19),(19,25,53),(70,75,122)),
    'warm': ((100,54,28),(229,152,54),(255,248,185)),
}
def mix(x,y,t):
    return tuple(round(u+(v-u)*t) for u,v in zip(x,y))
atlas=Image.new('RGBA',(64,64),(5,12,27,255))
tile={}
for i,(name,c) in enumerate(pal.items()):
    ox=i%4*16; oy=i//4*16
    tile[name]=[ox/4,oy/4,(ox+16)/4,(oy+16)/4]
    for y in range(16):
        for x in range(16):
            k=(x+1)/16
            t=(.66+.34*math.cos((k-.40)*math.pi*1.9))*(.91+.09*y/15)
            q=mix(c[0],c[1],max(0,min(1,t)))
            highlight=(x in (1,7,13) and name in ('trim','ivory','warm')) or (x in (3,10) and name in ('azure','lens'))
            if highlight:
                q=mix(q,c[2],.50 if x in (7,10) else .34)
            if y==1:
                q=mix(q,c[2],.48)
            elif y==14:
                q=mix(q,c[0],.53)
            atlas.putpixel((ox+x,oy+y),(*q,255))
# Facets on the central crystal, with a four-point reflection.
for y in range(16):
    for x in range(16):
        u,v=x-7.5,y-7.5
        tint = ((20,132,195),(85,247,240),(201,255,252),(39,184,227))[int((math.atan2(v,u)+math.pi)*2/math.pi)%4]
        q=mix((10,56,137),tint,1-(max(abs(u),abs(v))/9)**3)
        if abs(u+1.5)+abs(v+1.5)<3 or (min(abs(u+1.5),abs(v+1.5))==0 and max(abs(u),abs(v))<5):
            q=(254,255,230)
        atlas.putpixel((48+x,y),(*q,255))
atlas.save(res/'textures/item'/f'{a.item}_atlas.png',optimize=True)

elements=[]
dirs=('north','south','east','west','up','down')
def elem(mn,mx,key,pivot=None,axis=None,angle=0):
    part={'from':mn,'to':mx,'faces':{side:{'uv':tile[key], 'texture':'#atlas'} for side in dirs}}
    if pivot is not None:
        part['rotation']={'origin':pivot,'axis':axis,'angle':angle,'rescale':False}
    if key=='lens':
        part['shade']=False
    elements.append((part,key))
# Dark shaft and nested prismatic inlays
elem([7.35,0.75,7.35],[8.65,12.15,8.65],'charcoal')
elem([7.50,2.8,7.11],[8.50,6.30,8.89],'obsidian')
for y in (2.75,3.8,4.85,5.9,6.25):
    elem([7.2,y,7.05],[8.8,y+.20,8.95],'trim')
for x in (7.30,8.42):
    elem([x,6.48,7.22],[x+.28,10.9,8.78],'ivory')
elem([7.73,6.44,6.96],[8.27,10.55,9.04],'azure')
elem([7.06,.35,7.06],[8.94,1.15,8.94],'trim')
elem([7.45,0,7.45],[8.55,.42,8.55],'lens')
elem([7.09,9.95,7.09],[8.91,10.55,8.91],'trim')
elem([6.63,11.52,7.17],[9.37,12.14,8.83],'trim')
elem([7.20,11.98,7.25],[8.80,12.55,8.75],'inner')
# Two opposed forks; an open chamber keeps the cyan core distinct in silhouette.
for side in (-1,1):
    x0=8+side*1.39
    elem([x0-.42,11.62,7.43],[x0+.42,13.16,8.57],'inner',[x0,12.05,8],'z',side*-22.5)
    x1=8+side*2.02
    elem([x1-.43,12.55,7.45],[x1+.43,14.87,8.55],'ivory',[x1,13.54,8],'z',side*-22.5)
    y=14.73
    elem([x1-.43,y-.56,7.36],[x1+.43,y+.56,8.64],'trim',[x1,y,8],'z',side*22.5)
    x2=8+side*1.77
    elem([x2-.22,14.56,7.72],[x2+.22,15.22,8.28],'warm',[x2,14.7,8],'z',side*22.5)
    # Swept outer fins and gold sockets.
    x3=8+side*2.83
    elem([x3-.22,12.23,7.74],[x3+.22,14.22,8.26],'trim',[x3,13.22,8],'z',-45*side)
    elem([x3-.26,13.95,7.72],[x3+.26,14.47,8.28],'azure',[x3,13.22,8],'z',-45*side)
    for z in (7.30,8.70):
        elem([x1-.29,13.27,z-.17],[x1+.29,13.87,z+.17],'azure',[x1,13.63,8],'z',side*-22.5)
# Three crossed cutting prisms share a white lens. Fine inner cage is separate.
for z in (7.72,8.28):
    elem([7.20,12.93,z-.20],[8.80,14.53,z+.20],'azure',[8,13.73,z],'z',45)
elem([7.12,12.86,7.65],[8.88,14.62,8.35],'lens',[8,13.74,8],'z',45)
elem([7.42,13.16,7.41],[8.58,14.32,8.59],'lens',[8,13.74,8],'z',45)
elem([7.83,14.85,7.83],[8.17,15.87,8.17],'azure')
elem([7.58,15.38,7.58],[8.42,16.22,8.42],'warm',[8,15.80,8],'z',45)
m={
    'credit':'Aurelia original procedural item model',
    'ambientocclusion':False,'gui_light':'front',
    'textures':{'atlas':f'{a.namespace}:item/{a.item}_atlas','particle':'#atlas'},
    'display':{
        'gui':{'rotation':[12,28,-39],'translation':[0,0,0],'scale':[.89,.89,.89]},
        'firstperson_righthand':{'rotation':[6,-72,-24],'translation':[-2.4,3.0,0.0],'scale':[.76,.76,.76]},
        'firstperson_lefthand':{'rotation':[6,72,24],'translation':[-2.4,3.0,0.0],'scale':[.76,.76,.76]},
        'thirdperson_righthand':{'rotation':[0,90,-19],'translation':[0,2.0,.4],'scale':[.79,.79,.79]},
        'thirdperson_lefthand':{'rotation':[0,-90,19],'translation':[0,2.0,.4],'scale':[.79,.79,.79]},
        'ground':{'rotation':[0,0,-25],'translation':[0,2,0],'scale':[.50,.50,.50]},
        'fixed':{'rotation':[0,180,-12],'translation':[0,0,0],'scale':[.92,.92,.92]}},
    'elements':[e for e,k in elements]}
(res/'models/item'/f'{a.item}.json').write_text(json.dumps(m,ensure_ascii=False,separators=(',',':'))+'\n')
# Compact alpha sprites for optional use by client particles or future resource packs.
for label,rgb,kind in [('prism_core',(104,234,252),'core'),('solar_orb',(255,194,84),'orb'),
                       ('storm_sigil',(150,153,255),'sigil'),('dragon_scale',(106,238,206),'scale')]:
    N=64; im=Image.new('RGBA',(N,N))
    for py in range(N):
        for px in range(N):
            x=(px+0.5-N/2)/(N/2); y=(py+0.5-N/2)/(N/2)
            rad=(x*x+y*y)**.5; theta=math.atan2(y,x)
            if kind=='core':
                ray=max(0,1-min(abs(x),abs(y))/.075)*max(0,1-rad)**1.7
                power=max(ray*.8,max(0,1-rad/.67)**1.9)
            elif kind=='orb':
                power=max(0,1-rad)**1.4+.40*max(0,1-abs(rad-.63)/.048)
            elif kind=='sigil':
                power=max(max(0,1-abs(rad-.68)/.069),.8*max(0,1-abs(rad-.49)/.045))
                power=max(power,.78*max(0,1-abs(rad-.78)/.11)*max(0,math.cos(12*theta))**7)
            else:
                shape=abs(x)*.72+abs(y)*1.05
                power=max(0,1-shape/.87)**.7*max(.30,.70+.30*math.cos(8*x))
            power=min(1,power)
            im.putpixel((px,py),(*mix(rgb,(244,252,255),power*.83),round(250*power)))
    im.save(res/'textures/particle'/f'{label}.png',optimize=True)
if a.preview:
    # Render from the very same cuboids for an honest, hardware-independent material sheet.
    N=4; W=360*N; H=360*N
    im=Image.new('RGB',(W,H),(6,17,31)); d=ImageDraw.Draw(im)
    for y in range(H):
        t=y/(H-1); d.line((0,y,W,y),fill=mix((20,37,58),(5,12,24),t))
    for r in (39,61,100,139):
        d.ellipse(((180-r)*N,(174-r)*N,(180+r)*N,(174+r)*N),outline=(36,63,82),width=N)
    for i in range(24):
        theta=i*math.tau/24
        d.line(tuple(q*N for q in (180+139*math.cos(theta),174+139*math.sin(theta),180+143*math.cos(theta),174+143*math.sin(theta))),fill=(57,92,111),width=N)
    def rotate(v,axis,degrees):
        x,y,z=v;c=math.cos(math.radians(degrees));s=math.sin(math.radians(degrees))
        if axis=='x': return (x,c*y-s*z,s*y+c*z)
        if axis=='y': return (c*x+s*z,y,-s*x+c*z)
        return (c*x-s*y,s*x+c*y,z)
    polys=[]
    idx=[(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)]
    for e,key in elements:
        a0=e['from']; b=e['to']
        pts=[]
        for xi in (0,1):
            for yi in (0,1):
                for zi in (0,1):
                    Q=[(a0,b)[u][i] for i,u in enumerate((xi,yi,zi))]
                    if 'rotation' in e:
                        R=e['rotation']; O=R['origin']
                        Q=[v+o for v,o in zip(rotate([v-o for v,o in zip(Q,O)],R['axis'],R['angle']),O)]
                    Q=rotate(rotate(rotate([v-8 for v in Q],'y',-30),'x',12),'z',-40)
                    pts.append(Q)
        for k,group in enumerate(idx):
            vs=[pts[i] for i in group]
            avg=sum(p[2] for p in vs)/4
            c=mix(pal[key][0],pal[key][2],(.35,.73,.28,.62,.80,.47)[k])
            if key=='lens': c=mix(c,(245,255,255),.55)
            polys.append((avg,[(int((180+x*16)*N),int((174-y*16)*N)) for x,y,z in vs],c,key))
    for _,poly,c,key in sorted(polys):
        d.polygon(poly,fill=c,outline=mix(c,(180,219,235),.54 if key=='lens' else .20),width=N)
    try:
        font=ImageFont.truetype('arial.ttf',11*N)
    except OSError:
        font=ImageFont.load_default()
    d.text((18*N,18*N),'AURELIA / PRISM STAFF',font=font,fill=(190,218,232))
    a.preview.parent.mkdir(parents=True,exist_ok=True)
    im.resize((720,720),Image.Resampling.LANCZOS).save(a.preview,optimize=True)
