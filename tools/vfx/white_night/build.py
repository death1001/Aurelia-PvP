"""Run from instance root. Reuses the pinned mesh and node scaffolds."""
from pathlib import Path
import subprocess,sys,shutil
T=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(T/'crescentbow'))
from build_effeks import sprite_node,model_node,wrap_project
W=T/'.work/white_night'
P=W/'projects'
E=W/'effeks'
def run(tool,*args):
    subprocess.run([sys.executable,T/(tool+'.py'),*map(str,args)],check=True)
run('blender_run','--script',T/'crescentbow/gen_meshes.py','--',W/'fbx')
for tex,kind in [('spark','radial_glow'),('edge','slash_gradient'),('circle','ring_aura')]:
    run('tex_gen',kind,P/(tex+'.png'),'--size',256,'--seed',672)
for mesh in ['slash_arc','shock_cone']:
    run('effekseer_build','fbx2model',W/'fbx'/(mesh+'.fbx'),P/(mesh+'.efkmodel'),'--scale',1)
for name,mesh,hue,life in [('wake','shock_cone',(98,194,255),13),('flare','slash_arc',(255,206,112),12),('corona','shock_cone',(164,136,255),22)]:
    layers=model_node('Silk',mesh+'.efkmodel','edge.png',life=life,scale_start=(.25,)*3,scale_end=(1.4,)*3,color_start=hue,color_end=(32,60,136),alpha_start=164,alpha_end=52,blend=1,fade_in=1,fade_out=8)
    layers+=sprite_node('Corona','circle.png',life=life,life_var=0,scale_start=(.3,)*3,scale_end=(2,)*3,color_start=hue,color_end=(56,89,175),alpha_start=171,alpha_end=60,blend=1,fade_out=9)
    layers+=sprite_node('Filings','spark.png',count=19,life=life,life_var=2,vel_var=(.085,.07,.085),scale_start=(.08,.25,.08),scale_end=(.01,)*3,color_start=(255,234,153),color_end=hue,blend=1,fade_in=1,fade_out=7)
    (P/(name+'.efkproj')).write_text(wrap_project(layers,life+6),encoding='utf8')
run('vfx_validate',P)
E.mkdir(exist_ok=True)
for f in P.iterdir():
    if f.suffix in ['.png','.efkmodel']: shutil.copy2(f,E)
for f in P.glob('*.efkproj'):
    run('effekseer_build','export',f,E/(f.stem+'.efkefc'))
run('vfx_validate',E,'--strict-color')
run('vfx_preview',P,'--out',W/'preview','--span',5,'--yaw',-25)
shutil.copytree(E,T.parents[1]/'gpt_gemini工作区/模组开发/white_night/src/main/resources/assets/white_night/effeks',dirs_exist_ok=True)
