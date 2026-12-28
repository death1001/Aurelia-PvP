"""Forge sparks + spatial mono impacts. One-shot noise and resonant metal, no music."""
import sys,subprocess,shutil,json,math,wave
from pathlib import Path
import numpy as np
T=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(T/'crescentbow'))
from build_effeks import sprite_node,model_node,wrap_project
A=T.parents[1]/'gpt_gemini工作区/模组开发/malga/src/main/resources/assets/malga'
W=T/'.work/malga/combat'
P=W/'projects'
E=W/'effeks'
P.mkdir(parents=True,exist_ok=True)
E.mkdir(exist_ok=True)
def run(tool,*args):
    subprocess.run([sys.executable,T/(tool+'.py'),*map(str,args)],check=True)
run('blender_run','--script',T/'crescentbow/gen_meshes.py','--',W/'fbx')
run('tex_gen','radial_glow',P/'coal.png','--size',128,'--seed',410)
run('tex_gen','slash_gradient',P/'edge.png','--size',256,'--seed',410)
run('effekseer_build','fbx2model',W/'fbx/shock_cone.fbx',P/'shock_cone.efkmodel','--scale',1)
fire=model_node('Bloom','shock_cone.efkmodel','edge.png',life=14,scale_start=(.21,)*3,scale_end=(1.15,)*3,color_start=(255,153,32),color_end=(155,22,5),alpha_start=172,alpha_end=12,blend=1,fade_in=1,fade_out=7)
fire+=sprite_node('Cinders','coal.png',count=16,life=17,life_var=3,vel=(0,.085,0),vel_var=(.092,.065,.092),acc=(0,-.009,0),scale_start=(.12,.31,.12),scale_end=(.018,)*3,color_start=(255,201,61),color_end=(186,25,3),alpha_start=238,alpha_end=68,blend=1,fade_in=1,fade_out=8)
(P/'slag.efkproj').write_text(wrap_project(fire,24),encoding='utf8')
run('vfx_validate',P)
for f in P.iterdir():
    if f.suffix in ['.png','.efkmodel']:shutil.copy2(f,E)
run('effekseer_build','export',P/'slag.efkproj',E/'slag.efkefc')
run('vfx_validate',E,'--strict-color')
run('vfx_preview',P,'--out',W/'preview','--span',4,'--yaw',-25)
shutil.copytree(E,A/'effeks',dirs_exist_ok=True)
ff=json.loads((T/'vfx_env.json').read_bytes())['ffmpeg']
rng=np.random.default_rng(987)
bank={}; lang={'entity.malga.ashen_grand_duke':'灰烬大公·玛尔迦'}
for i,(name,title) in enumerate(zip(['wind','iron','shackle','quake','drag','charge','vent'],['巨锤破风','焚铁撞击','重链绷紧','岩层崩裂','锤头刮地','炉心升温','炉心泄压'])):
    sr=44100
    t=np.arange(int(sr*[.32,.65,.53,.95,.48,.6,.83][i]))/sr
    x=t/t[-1]
    noise=rng.normal(size=len(x))
    rumble=np.convolve(noise,np.hanning(160)/9,mode='same')
    grit=np.convolve(noise,np.hanning(10)/2,mode='same')
    body=np.sin(math.tau*(43*t+2.5*(1-np.exp(-28*t))))*np.exp(-6*t)
    metal=sum(np.sin(math.tau*f*t)*np.exp(-dec*t) for f,dec in [(388,12),(1027,9),(1753,16),(2550,23)])
    if i==0:y=(rumble*.63+grit*.23)*np.sin(np.pi*x**1.6)**2
    if i==1:y=body+metal*.27+grit*np.exp(-33*t)
    if i==2:y=sum(np.roll((grit+metal*.65)*np.exp(-32*t),int(at*sr)) for at in (0,.057,.105,.209,.27,.35))
    if i==3:y=body+rumble*np.exp(-3*t)+.5*grit*np.exp(-6*t)*(np.sin(t*95)**4+.3)
    if i==4:y=(grit*.28+metal*.1+rumble*.4)*(.5+.5*np.sin(120*t)**4)
    if i==5:y=(rumble*.6+np.sin(math.tau*(56*t+114*t*t))*.5)*x**.72
    if i==6:y=body+rumble*np.exp(-3*t)+grit*.4*np.exp(-4*t)
    y=np.tanh(y*1.15)*np.minimum(1,t*650)*np.minimum(1,(1-x)*9)
    wav=W/(name+'.wav')
    with wave.open(str(wav),'wb') as f:
        f.setparams((1,2,sr,0,'NONE','NONE'));f.writeframes((y*23800).astype('<i2').tobytes())
    subprocess.run([ff,'-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','5',str(A/'sounds'/(name+'.ogg'))],check=True)
    bank[name]={'subtitle':'subtitles.malga.'+name,'sounds':[{'name':'malga:'+name,'attenuation_distance':36}]}
    lang['subtitles.malga.'+name]=title
(A/'sounds.json').write_text(json.dumps(bank,indent=2))
(A/'lang/zh_cn.json').write_text(json.dumps(lang,ensure_ascii=False,indent=2),encoding='utf8')
(A/'lang/en_us.json').write_text(json.dumps({'entity.malga.ashen_grand_duke':'Ashen Grand Duke Malga',**{'subtitles.malga.'+n:'Malga: '+n for n in bank}},indent=2))
print('7 mono cues built')
