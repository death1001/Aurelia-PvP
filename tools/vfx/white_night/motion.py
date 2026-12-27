"""Author combat key poses in Blockbench degrees. No runtime interpolation of hit tests."""
from pathlib import Path
import json
p=Path(__file__).resolve().parents[3]/'gpt_gemini工作区/模组开发/white_night/src/main/resources/assets/white_night/animations/vesper_cantor.animation.json'
doc=json.loads(p.read_text('utf8'))
A=doc['animations']
# torso pitch, coil, bank, sword arm pitch/yaw, hip stride, cloak lift, crouch
rest=(0,0,0,0,0,0,3,0)
load=(-17,42,-9,-54,-58,24,22,-3)
cut=(-13,-44,12,-86,47,-32,34,-2)
drive=(-32,18,-12,-92,-16,55,65,-4)
lift=(-9,32,-13,-144,-32,27,36,-2)
kneel=(-25,4,4,-36,14,58,17,-7)
guard=(-6,-8,0,-53,34,15,11,-1)
def clip(name,keys,wing=False):
    bones={}
    for t,(pitch,yaw,bank,arm,reach,stride,wind,low) in sorted(keys.items()):
        channels={'body':[pitch,yaw,bank],'head':[-pitch*.8,-yaw*.68,-bank*.66],
         'leg_r':[stride,8,7],'leg_l':[-stride*.72,-8,-8],
         'arm_r':[arm,reach,-abs(reach)*.48],'hand_r':[arm*.26,reach*.47,arm*.37],
         'arm_l':[wind*.93-abs(arm)*.23,-yaw*.36,10+wind*.6],
         'cape_l':[-wind,9,wind*.22],'cape_r':[-wind*.93,-9,-wind*.22],
         'tabard':[stride*.48,0,bank*.55]}
        if wing:
            for i in range(1,4):
                for sign,side in [(1,'l'),(-1,'r')]:
                    channels[f'orbit_{side}{i}']=[-wind*.9,sign*yaw*.33,sign*(wind*.52-4*i)]
        stamp=f'{t/20:.2f}'
        for b,v in channels.items():
            bones.setdefault(b,{'rotation':{}})['rotation'][stamp]=[round(x,2) for x in v]
        bones.setdefault('root',{'position':{}})['position'][stamp]=[0,low,0]
    A['animation.vesper_cantor.'+name]=dict(loop=False,animation_length=max(keys)/20,bones=bones)
clip('rift',{0:rest,3:load,6:load,8:drive,10:cut,13:guard,17:rest},True)
clip('step',{0:rest,3:load,6:(-17,28,26,-40,-32,-41,47,-3),9:lift,12:cut,15:guard,19:rest},True)
clip('holy_verdict',{0:rest,5:load,7:load,10:cut,13:guard,16:(-18,-28,15,-25,32,-37,39,-4),18:cut,21:lift,24:guard,29:lift,31:lift,33:drive,35:cut,39:guard,42:rest},True)
clip('guard_counter',{0:guard,3:load,5:drive,8:load,11:cut,14:guard,18:rest},True)
clip('lance',{0:rest,8:guard,19:load,27:load,29:drive,33:drive,38:kneel,52:kneel,60:rest})
for name,n in [('array',3),('flash',6)]:
    k={0:rest,5:guard,11:load}
    for i in range(n):
        t=12+14*i
        k[t]=guard
        k[t+7]=[load,cut,kneel,lift,lift,load][i]
        k[t+9]=drive if i!=4 else lift
        k[t+12]=[cut,lift,cut,load,cut,drive][i]
    k.update({56:guard,66:rest} if n==3 else {98:lift,106:load,110:guard,116:kneel,140:kneel,151:rest})
    clip(name,k)
clip('phase_transition',{0:rest,15:kneel,26:kneel,35:guard,46:load,50:lift,55:cut,64:rest},True)
# The fifth approach lifts the armour before striking down.
A['animation.vesper_cantor.flash']['bones']['root']['position'].update(
    {'3.65':[0,8,0],'3.75':[0,18,0],'3.85':[0,23,0],'3.95':[0,9,0]})
root=A['animation.vesper_cantor.flash']['bones']['root']
root['position']=dict(sorted(root['position'].items()))
for i in range(1,4):
    for sign,side in [(1,'l'),(-1,'r')]:
        A['animation.vesper_cantor.run']['bones'][f'orbit_{side}{i}']={'rotation':[-49,sign*13,sign*(18+i*4)]}
p.write_text(json.dumps(doc,separators=(',',':'))+'\n',encoding='utf8')
