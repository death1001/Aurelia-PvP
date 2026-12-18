"""Run with Python, Pillow and NumPy. Generated resources are shipped directly."""
from pathlib import Path
import json, math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageColor

root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/starbolt'
tex=root/'textures'
name='starbolt_crossbow'
elements=[]
def box(material,x,y,z,w,h,l,axis='x',angle=0):
    def corner(s):
        return [round(a+s*b/2,4) for a,b in zip((x,y,z),(w,h,l))]
    u,v=4*(material%4),4*(material//4)
    face=dict(texture='#body',uv=[u,v,u+4,v+4])
    obj={'from':corner(-1),'to':corner(1),'faces':dict.fromkeys('up down north south east west'.split(),face)}
    if angle: obj['rotation']=dict(origin=[x,y,z],axis=axis,angle=angle)
    if material in (2,6): obj['shade']=False
    elements.append(obj)

# Receiver, grip, skeletal stock and cut crystal
box(0,8,8,6,3.3,1.6,12)
box(4,8,6,10.5,1.75,5,2,'x',-22.5)
box(1,8,3.95,11.35,2,0.6,2.3,'x',-22.5)
box(3,8,8.3,14,1.9,1,5)
box(0,8,6.65,14,1,.65,5,'x',22.5)
box(4,8,7,16.45,2.1,3.9,1)
box(1,8,7,16,2.2,.65,1)
box(1,8,7.1,6,3.6,.65,4.2)
box(5,8,6.25,6,3.15,2.55,2.55,'x',45)
box(6,8,6.28,6,3.38,1.88,1.88,'x',45)
box(1,8,8,0,3.7,1.65,1)
box(2,8,8,-1,1,.5,3)
box(0,8,8.7,10,3.6,1,3)
# Open diamond sight
for s in (-1,1):
    for t in (-1,1):
        box(1 if t<0 else 2,8+s*.72,10.55+t*.72,10,.25,2.15,.4,'z',s*t*45)
box(6,8,10.55,10,.34,.34,.33,'z',45)
for s in (-1,1):
    def wing(m,d,y,z,w,h,l,a=0):
        box(m,8+s*d,y,z,w,h,l,'y',s*a)
    wing(3,1.24,8.85,2.9,.91,.93,12)
    wing(2,1.24,9.35,2.9,.43,.12,11.85)
    wing(1,1.24,8.87,-2.2,1.05,1.04,.66)
    wing(0,2.25,8,1.7,1.65,2.4,3.45)
    wing(1,2.25,9.35,1.7,1.55,.43,1.55,45)
    wing(6,2.25,9.62,1.7,.91,.25,.91,45)
    wing(3,5.15,8.32,.72,5.6,1.08,1.53,22.5)
    wing(2,5.15,8.9,.72,5.5,.14,.48,22.5)
    wing(0,5.22,7.41,2.22,5.6,.75,.94,22.5)
    wing(1,7.58,8,.28,1.35,2.03,2.38,22.5)
    wing(4,9.28,8,1.83,5.02,1.19,1.24,-45)
    wing(2,9.28,8.65,1.83,5.06,.2,.62,-45)
    wing(3,9.45,7.52,.69,4.13,.6,1.16,-22.5)
    wing(1,11,8.58,3.64,1.03,2.56,1.58,-45)
    wing(1,11.7,8,4.58,.62,.72,2.58,-22.5)
    wing(6,11.96,8.23,5.24,.41,.42,1.48,-22.5)
    wing(2,5.5,9.59,6,12,.13,.13,22.5)
    wing(1,1.72,8,7.46,.35,1.88,.53)
    for i in range(3):
        wing(2,1.69,8,3.5+i,.22,.8,.46)
    wing(1,1.73,8,10.3,.26,1.2,1.24,0)
    wing(6,1.9,8,10.3,.16,.7,.7)
box(1,8,9.32,8.32,.72,.83,.72,'y',45)
assert 35<=len(elements)<=65
print(len(elements),'elements')
def transform(r,t,k):return dict(rotation=r,translation=t,scale=[k]*3)
display=dict(gui=transform([32,135,0],[0,-.5,0],.64),
             ground=transform([0,0,0],[0,2,0],.43),
             fixed=transform([90,180,0],[0,0,0],.58))
for hand in ['lefthand','righthand']:
    display['thirdperson_'+hand]=transform([0,0,0],[0,1.6,-2],.8)
    display['firstperson_'+hand]=transform([3,12,0],[-3.25,2,-4.4],.56)
for over in (False,True):
    stem=name+('_overdrive' if over else '')
    model=dict(textures={'body':'starbolt:item/'+stem,'particle':'#body'},display=display,elements=elements)
    if not over:model['overrides']=[{'predicate':{'starbolt:overdrive':1},'model':'starbolt:item/'+name+'_overdrive'}]
    (root/'models/item'/f'{stem}.json').write_text(json.dumps(model,indent=1))
    atlas=Image.new('RGBA',(64,64))
    for i,base in enumerate(['#293957','#ffca57','#ffad25' if over else '#29edcf','#536b8d','#1d293d','#8b5223','#ffe969' if over else '#80fff5','#364259']*2):
        rgb=np.array(ImageColor.getrgb(base))
        d=ImageDraw.Draw(atlas)
        u,v=i%4*16,i//4*16
        for y in range(16):
            for x in range(16):
                edge=min(x,y,15-x,15-y)
                light=1.15-y*.029+.19*((x+y//2)%13<3)+.07*(y%4==0)
                if edge==0:light=.46
                elif edge==1:light=1.45 if x==1 or y==1 else .72
                if i%8 in (2,6):light=.48+1.12*(1-abs(y-7.5)/8)
                color=rgb*light+max(0,light-1)*105
                d.point((u+x,v+y),tuple(np.clip(color,0,255).astype(int)))
        if i%8 in (0,3,4):
            for a in [3,12]:
                d.rectangle((u+a-1,v+6,u+a+1,v+9),'#111727')
                d.line((u+a,v+7,u+a,v+8),'#fcd26b')
            d.line((u+5,v+8,u+10,v+8),'#162338')
    atlas.save(tex/'item'/f'{stem}.png')

# Polar masks. The outer edge of each dial is the unit circle.
y,x=np.mgrid[-255.5:256,-255.5:256]/256
r=np.hypot(x,y)
a=np.arctan2(y,x)
def glow(d,w):return np.exp(-(d/w)**2)+.36*np.exp(-(d/(4*w))**2)
def save(path,mask):
    im=Image.new('RGBA',(mask.shape[1],mask.shape[0]),'white')
    im.putalpha(Image.fromarray(np.clip(mask*255,0,255).astype('uint8')))
    im.save(tex/(path+'.png'))
for n,key in [(8,'ring'),(6,'tether')]:
    f=(a*n/math.tau+.5)%1-.5
    dial=glow(r-.993,.006)+glow(r-.942,.004)+glow(r-.75,.005)*(abs(f)<.34)
    dial+=glow(np.sin(a*n*6)*r,.08)*((r>.865)&(r<.915))
    dial+=glow(abs(f)*.74+abs(r-.84)-.124,.009)+glow(abs(f)*.7+abs(r-.84),.055)
    dial+=glow(r-.795,.012)*(abs(f)>.25)
    if n==6:
        for phase in [0,math.pi/3]:
            dial+=glow(r*np.cos((a+phase)% (math.tau/3)-math.pi/3)-.36,.005)*(r<.72)
        dial+=glow(r-.36,.008)
    save('effect/'+key,dial*(r<=1))
save('effect/burst',(glow(r,.14)+glow(x,.009/(r+.1))+glow(y,.009/(r+.1))+
    .55*glow(np.minimum(abs(x+y),abs(x-y)),.018)*np.maximum(0,1-2*r))*np.maximum(0,1-r))
save('effect/trail',glow(y[:,:128],.155)*.8)
save('effect/shard',np.clip(1.1-abs(x)*2-abs(y),0,1)*2+glow(abs(x)*2+abs(y)-.88,.04))
save('effect/wing',sum(glow(y+.8*abs(x)-.15-k*.17,.04)*((abs(x)>.12)&(abs(x)<.99-k*.14)) for k in range(4)))
save('entity/starbolt_arrow',((abs(y)<(.09+.13*(x<-.55)))|(abs(y)<(.95-x)*.77)*(x>.21)|
    ((abs(y+.25*x)<.07)&(x<-.37)))*.95+glow(y,.13)*.44)

for key,c in [('slide','#4df7d4'),('tether','#bd8aff'),('overdrive','#ffe066')]:
    icon=Image.new('RGBA',(48,48))
    d=ImageDraw.Draw(icon)
    if key=='slide':
        for i in [0,13]:
            d.polygon([(3+i,11),(17+i,11),(30+i,22),(10+i,36),(1+i,36),(20+i,22)],c)
            d.line([(8+i,13),(16+i,13),(26+i,22),(10+i,33)],'white',2)
        for k in range(3):d.rectangle((28+5*k,34,30+5*k,40),'#fff5a9')
    if key=='tether':
        for i in range(4):
            d.arc((6,6,42,42),90*i+10,90*i+76,c,4)
            d.arc((11,11,37,37),90*i+20,90*i+69,'#4df7d4',2)
        d.polygon([(24,7),(35,24),(24,41),(13,24)],c)
        d.polygon([(24,14),(29,24),(24,34),(19,24)],'white')
        d.line((2,24,12,24),'#4df7d4',3)
        d.line((36,24,46,24),'#4df7d4',3)
    if key=='overdrive':
        for i in [0,9,18]:
            d.polygon([(4+i,43-i//2),(15+i,20-i//2),(14+i,29-i//2)],'#ff9a33')
        for size,color in [(22,c),(13,'white')]:
            d.polygon([(26+math.cos(k*math.pi/4)*size*(.26 if k%2 else .95),22+math.sin(k*math.pi/4)*size*(.26 if k%2 else .95)) for k in range(8)],color)
    Image.alpha_composite(icon.filter(ImageFilter.GaussianBlur(3)),icon).save(tex/'gui'/f'{key}.png')

