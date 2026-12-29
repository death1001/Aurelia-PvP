"""Rebuild the forge sample. Only publish explicitly named, validated assets."""
from pathlib import Path
import sys,shutil,subprocess,math
from PIL import Image,ImageDraw
T=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(T/'crescentbow'))
from build_effeks import sprite_node,model_node,wrap_project
W=T/'.work/malga/forge1/art'
P=W/'projects'
E=W/'effeks'
for d in (P,E): d.mkdir(exist_ok=True,parents=True)
def run(tool,*args):
    subprocess.run([sys.executable,'-B',T/(tool+'.py'),*map(str,args)],check=True)
def seal():
    im=Image.new('RGBA',(2048,2048))
    d=ImageDraw.Draw(im)
    gold='#ffb347'
    pale='#ffe59a'
    red='#df5423'
    def xy(r,a):return 1024+r*math.cos(a),1024+r*math.sin(a)
    def stroke(points,col,w):
        path=[xy(*q) for q in points]
        d.line(path,fill='#45161a',width=w+8,joint='curve')
        d.line(path,fill=col,width=w,joint='curve')
    def circle(r,col,w):
        stroke([(r,i*math.tau/360) for i in range(361)],col,w)
    for r,w in [(955,6),(910,15),(755,9),(732,5),(553,12),(498,6),(311,6)]:
        circle(r,gold if r>600 else red,w)
    for i in range(96):
        a=i*math.tau/96
        stroke([(920,a),(980 if i%4==0 else 946,a)],pale,8)
    for i in range(32):
        a=i*math.tau/32
        s=1 if i%2 else -1
        stroke([(790,a-.05*s),(861,a+.05*s),(879,a),(835,a-.055*s),(792,a+.05*s)],gold,11)
        if i%4<2:stroke([(788,a),(889,a)],pale,8)
    for i in range(8):
        a=i*math.pi/4
        stroke([(552,a-.39),(740,a),(552,a+.39)],gold,10)
        stroke([(412,a),(635,a+.11),(801,a),(635,a-.11),(412,a)],pale,12)
        stroke([(350,a-.13),(434,a),(350,a+.13)],red,16)
    im.resize((1024,1024),Image.Resampling.LANCZOS).save(P/'ducal_seal.png')
seal()
run('blender_run','--script',T/'crescentbow/gen_meshes.py','--',W/'fbx')
run('effekseer_build','fbx2model',W/'fbx/shock_cone.fbx',P/'anvil.efkmodel','--scale',1)
run('tex_gen','radial_glow',P/'ember.png','--size',128,'--seed',761)
fire=model_node('Bronze','anvil.efkmodel','ducal_seal.png',life=17,scale_start=(.35,)*3,scale_end=(1.25,)*3,color_start=(255,231,171),color_end=(244,92,45),alpha_start=234,alpha_end=45,blend=1,fade_in=1,fade_out=6)
for name,n,speed,sz,life,c in [('Brass',19,.105,.34,18,(255,214,92)),('Carmine',14,.065,.21,24,(255,87,26)),('Pin',9,.135,.14,15,(255,237,178))]:
    fire+=sprite_node(name,'ember.png',count=n,life=life,life_var=3,vel=(0,speed,0),vel_var=(speed,.06,speed),acc=(0,-.009,0),scale_start=(sz*.45,sz,sz),scale_end=(.015,)*3,color_start=c,color_end=(170,36,9),alpha_start=248,alpha_end=72,blend=1,fade_in=1,fade_out=7)
(P/'anvil.efkproj').write_text(wrap_project(fire,32),encoding='utf8')
run('vfx_validate',P)
for name in ('ember.png','anvil.efkmodel','ducal_seal.png'):shutil.copy2(P/name,E)
run('effekseer_build','export',P/'anvil.efkproj',E/'anvil.efkefc')
run('vfx_validate',E,'--strict-color')
run('vfx_preview',P,'--out',W/'preview','--span',6,'--yaw',-25)
A=T.parents[1]/'gpt_gemini工作区/模组开发/malga/src/main/resources/assets/malga/effeks'
for name in ('ember.png','anvil.efkmodel','ducal_seal.png','anvil.efkefc'):shutil.copy2(E/name,A)
