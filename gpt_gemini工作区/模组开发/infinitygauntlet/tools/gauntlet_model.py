"""Generate a closed fist in Minecraft model units, with +Z on the back of the hand."""
import json
from pathlib import Path
from PIL import Image

assets = Path(__file__).resolve().parents[1]/'src/main/resources/assets/infinitygauntlet'
colors = ('261827 492633 773b20 ab561e da8625 fbbd3b ffe389 fff6cf '
          '6b18bf c265ff 124fcf 44cdff b9113c ff455c d54a0c ff9237 '
          '048657 33ef96 e99400 fff13e').split()
atlas = Image.new('RGBA',(64,64))
for n,c in enumerate(colors):
    u,v = n%4*16,n//4*8
    atlas.paste('#'+c,(u,v,u+16,v+8))
atlas.save(assets/'textures/item/gauntlet_metal.png')
parts = []
def box(name,x,y,z,w,h,t,c):
    def face(n):
        n = min(n,7) if c < 8 else c
        u,v = n%4*4,n//4*2
        return {'uv':[u+.25,v+.25,u+3.75,v+1.75],'texture':'#metal'}
    parts.append({'name':name,'from':[x,y,z],'to':[round(x+w,3),round(y+h,3),round(z+t,3)],
                  'faces':{side:face(max(0,c+offset)) for side,offset in
                           zip(('north','south','east','west','up','down'),(-1,0,-1,0,1,-2))}})

def band(y,size,h,c):
    a=8-size/2
    opening = 4.6
    wall = round((size-opening)/2,3)
    for edge in (a,10.3):
        box('cuff',a,y,edge,size,h,wall,c)
        box('cuff',edge,y,5.7,wall,h,opening,c)

# Cuff and bracer, extending up the arm behind the wrist pivot.
band(1.9,5.7,.48,5)
band(2.38,5.45,1.32,2)
band(3.7,5.62,.32,5)
band(4.02,5.05,2.12,3)
band(6.14,5.28,.45,5)
band(6.59,4.95,.41,1)
for x in (5.55,6.35,9.15,9.95):
    box('fluting',x,4.08,10.51,.5,2,.21,4)
for x in (5.85,7.65,9.45):
    box('rivet',x,2.7,10.7,.7,.65,.19,6)
for x in (5.21,10.45):
    box('side rail',x,4.12,6.1,.34,1.96,3.8,4)
for x in (6.04,7.48,8.92):
    box('palm guard',x,4.08,5.31,1.04,1.94,.2,4)
    box('palm inlay',x+.29,4.28,5.21,.46,1.52,.12,2)
    box('stud',x+.2,2.7,5.09,.64,.65,.21,5)
box('spine',7.22,3.82,10.66,1.56,3.1,.22,2)
box('spine inlay',7.73,4,10.86,.54,2.62,.11,6)
# Liner covers the 4x4 vanilla arm and its outer sleeve.
box('liner',5.57,7,5.57,4.86,4.38,4.86,0)
box('metacarpal',5.41,7.06,9.96,5.18,3.52,.76,4)
for x in (5.38,10.18):
    box('edge',x,7.15,10.65,.44,2.6,.23,6)
for j,dy in enumerate((-.22,.1,.22,0)):
    x=5.35+j*1.34
    box('knuckle',x,10.12+dy,8.27,1.22,1.98,2.64,5)
    box('curl',x,10.18+dy,5.34,1.22,1.82,2.86,4)
    box('finger pad',x,8.53+dy,5.32,1.22,1.56,.9,3)
    box('bezel',x+.05,10.24+dy,10.88,1.12,1.31,.19,1)
    box('stone',x+.16,10.42+dy,11.05,.9,.94,.27,8+j*2)
    box('facet',x+.18,10.73+dy,11.3,.55,.58,.09,9+j*2)
box('thumb root',10.29,7.25,5.21,1.16,2.6,3.43,4)
box('thumb',8.31,7.86,4.79,2.97,1.45,1.05,5)
box('thumb ring',10.2,8.62,5.12,1.37,.42,3.66,2)
box('emerald',10.55,7.44,8.61,.77,.98,.32,16)
box('emerald facet',10.59,7.8,8.9,.47,.57,.1,17)
for y,w,h,z,c in [(6.94,2.3,3.12,10.75,2),(7.5,3.42,2,10.78,2),
                  (7.15,1.9,2.7,10.82,6),(7.77,2.94,1.46,10.85,6),
                  (7.44,1.68,2.12,10.91,1),(7.63,1.33,1.74,10.98,18),
                  (7.94,1.76,1.12,11.06,19),(8.14,1.18,1.15,11.12,19)]:
    box('sun setting',round(8-w/2,3),y,z,w,h,.25,c)
box('glint',7.57,8.73,11.36,.55,.46,.08,7)

def pose(rot,offset,s):
    return {'rotation':rot,'translation':offset,'scale':[s]*3}
display={'gui':pose([22,-26,-12],[0,1,0],1.14),
         'ground':pose([0,25,0],[0,2,0],.82),
         'fixed':pose([0,180,0],[0,1,0],1.24)}
for hand in ('righthand','lefthand'):
    # Vanilla translates to the grip two units below the arm centre.
    display['thirdperson_'+hand]=pose([-90,90,0],[0,2,0],1)
    display['firstperson_'+hand]=pose([-46,-24,-12],[-2,1,-1],1.48)
model={'textures':{'metal':'infinitygauntlet:item/gauntlet_metal','particle':'#metal',
                   'layer0':'infinitygauntlet:item/infinity_gauntlet'},
       'display':display,'elements':parts}
(assets/'models/item/infinity_gauntlet.json').write_text(
    json.dumps(model,indent=2).split('"elements":')[0]+'"elements": [\n    '+
    ',\n    '.join(json.dumps(p,separators=(',',':')) for p in parts)+'\n  ]\n}\n')
