"""Create original layered Effekseer 1.70e emitters using our Blender-baked art."""
from pathlib import Path
import shutil,sys,subprocess
mod=Path(__file__).resolve().parents[1];tool=mod.parents[2]/'tools/vfx'
sys.path.insert(0,str(tool/'crescentbow'))
from build_effeks import sprite_node,wrap_project
p=mod/'art/radiance/effekseer';p.mkdir(parents=True,exist_ok=True)
target=mod/'src/main/resources/assets/eclipseking/effeks';target.mkdir(parents=True,exist_ok=True)
baked=mod/'src/main/resources/assets/eclipseking/textures/fx/radiance'
for n in ['sunhalo','sunstreak','solar_stream','corona_burst','solar_shock']:
 shutil.copyfile(baked/(n+'.png'),p/(n+'.png'));shutil.copyfile(baked/(n+'.png'),target/(n+'.png'))
def scale(a):return (a,a,a)
WHITE=(255,242,188);GOLD=(255,166,44);FIRE=(255,71,29);ICE=(139,228,255)
for name,hue,tail,r,life,drift in [('royal_slash',GOLD,FIRE,1.2,21,.081),('royal_stomp',GOLD,FIRE,2.4,35,.13),('royal_thunder',ICE,GOLD,1.75,28,.10),('royal_final',GOLD,FIRE,3.6,50,.16)]:
 # Explicit artist-controlled alpha body, luminous aureole, tiny point sparks and glowing streaks.
 layers=sprite_node('Solar heart','sunhalo.png',life=life//2,life_var=0,scale_start=scale(r*.52),scale_end=scale(r*1.16),color_start=WHITE,alpha_start=195,color_end=hue,alpha_end=56,blend=1,fade_in=1,fade_out=life//3)
 layers+=sprite_node('Ion corona','corona_burst.png',life=life,life_var=0,rot_vel=(0,0,2.8),scale_start=scale(.4*r),scale_end=scale(1.7*r),color_start=hue,alpha_start=250,color_end=tail,alpha_end=110,fade_in=1,fade_out=life//2)
 layers+=sprite_node('Filament rain','solar_stream.png',count=16 if r<3 else 29,life=life,life_var=5,gen_time=.45,pos_var=scale(r*.38),vel=(0,.035,0),vel_var=(drift,drift*1.2,drift),acc=(0,-.0015,0),rot_vel_var=(0,0,6),scale_start=(.13*r,.64*r,.13*r),scale_end=(.018*r,.20*r,.018*r),color_start=WHITE,color_end=tail,alpha_start=255,alpha_end=90,fade_in=1,fade_out=life//2)
 layers+=sprite_node('White hot embers','sunstreak.png',count=22 if r<3 else 36,life=life-4,life_var=6,gen_time=.35,pos_var=scale(r*.35),vel=(0,.046,0),vel_var=(drift*1.65,drift,drift*1.65),acc=(0,-.002,0),rot_vel_var=(0,0,8),scale_start=scale(.13*r),scale_end=scale(.035*r),color_start=WHITE,color_end=hue,alpha_start=255,alpha_end=40,fade_in=1,fade_out=life//2)
 (p/(name+'.efkproj')).write_text(wrap_project(layers,life+18),'utf8')
 subprocess.run([sys.executable,str(tool/'effekseer_build.py'),'export',str(p/(name+'.efkproj')),str(target/(name+'.efkefc'))],check=True)
subprocess.run([sys.executable,str(tool/'vfx_validate.py'),str(target),'--strict-color'],check=True)
print('EFFEKSEER AUTHORED AND EXPORTED 4 originals')
