from pathlib import Path
import math,sys,subprocess,shutil
from PIL import Image,ImageDraw
import numpy as np
T=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(T/'crescentbow'))
from build_effeks import sprite_node,wrap_project
M=T.parents[1]/'gpt_gemini工作区/模组开发/malga'
A=M/'src/main/resources/assets/malga'
W=T/'.work/malga/forge2/build'
P=W/'projects';E=W/'effeks';B=M/'art/forge2'
for d in (P,E,B,A/'textures/fx'):d.mkdir(exist_ok=True,parents=True)
def run(tool,*args):
    subprocess.run([sys.executable,'-B',T/(tool+'.py'),*map(str,args)],check=True)
run('blender_run','--script',T/'malga/forge_basalt.py','--',B)
shutil.copy2(B/'slabs.json',A/'slabs.json')
run('tex_gen','seamless_noise',W/'grain.png','--size',512,'--seed',228)
N=512
Y,X=np.mgrid[-1:1:N*1j,-1:1:N*1j]
r=np.hypot(X,Y);a=np.arctan2(Y,X)
rng=np.random.default_rng(574)
def noise(n):
    q=rng.random((n,n)).astype('f')
    return np.asarray(Image.fromarray(q).resize((N,N),Image.Resampling.BICUBIC))-.5
g=noise(8)*.53+noise(20)*.27+noise(56)*.16+noise(144)*.10+noise(380)*.08
grain=np.asarray(Image.open(W/'grain.png').convert('L'))/255-.5
f=g+grain*.32
def cells(n):
    x=(X+1)*n+g*.54;y=(Y+1)*n+grain*.47
    pts=rng.uniform(.12,.88,(2,n*2+4,n*2+4))
    ds=[]
    for u in range(-1,2):
        for v in range(-1,2):
            i=x.astype(int)+u;j=y.astype(int)+v
            ds.append((x-i-pts[0,i,j])**2+(y-j-pts[1,i,j])**2)
    first,second=np.partition(ds,1,axis=0)[:2]
    return np.sqrt(second)-np.sqrt(first)
def sat(t):return np.clip(t,0,1)
def img(t,alpha=1,key=('160e18','42202a','9b2619','fa5511','ffab26','fff4ab')):
    colors=np.array([list(bytes.fromhex(c)) for c in key])
    rgb=[np.interp(sat(t),np.linspace(0,1,len(key)),c) for c in colors.T]
    return Image.fromarray(np.uint8(np.stack(rgb+[sat(alpha+0*X)*255],axis=-1)))
def crest(sun):
    im=Image.new('RGBA',(2048,2048));d=ImageDraw.Draw(im)
    def line(coords,c,w):
        pts=[(1024+1000*t*math.cos(h),1024+1000*t*math.sin(h)) for t,h in coords]
        d.line(pts,'#260e1b',w+11,joint='curve');d.line(pts,c,w,joint='curve')
    gold='#ffd588';hot='#ff7130';copper='#d58942'
    for rad,w in [(.996,16),(.953,5),(.79,7),(.76,14),(.43,10),(.395,6)]:
        line([(rad,i*math.tau/256) for i in range(257)],hot if rad>.95 else gold,w)
    count=12 if sun else 8
    for i in range(count):
        t=i*math.tau/count;h=math.pi/count
        if sun:
            line([(.43,t-h),(.54,t-h*.66),(.92,t+.42*h),(.53,t+h*.22),(.44,t+h)],gold,19)
            line([(.47,t),(.63,t+.4*h),(.72,t+.68*h)],hot,13)
        else:
            line([(.38,t),(.54,t-h*.55),(.75,t),(.54,t+h*.55),(.38,t)],copper,18)
            line([(.46,t),(.59,t-.09),(.94,t),(.59,t+.09),(.46,t)],gold,11)
            line([(.73,t-h*.96),(.6,t-h*.96)],hot,21)
        for j in range(4):
            b=t+h*(j+.5)*.5
            line([(.955,b),(.985,b)],gold,12)
            line([(.825,b-.028),(.912,b+.032),(.915,b-.02),(.83,b+.026)],gold,11)
            if (i+j)%3:line([(.815,b),(.93,b)],copper,8)
    return im.resize((N,N),Image.Resampling.LANCZOS)
v=cells(6);edge=np.exp(-v*13)
vein=cells(3)
gap=sat(1-abs(X+f*.67))
lava=.25+gap*.47+f*.57+edge*.24+np.exp(-vein*23)*.2
rock=.08+f*.38+edge*.085+np.exp(-vein*45)*.23
flame=sat(1-abs(X+.34*g)*1.4)*sat(.47+Y*.53)
hot=.33+.65*flame+f*.45
cor=abs(r-.76+g*.14+.034*np.sin(a*17))
ray=np.power(abs(np.sin(17*a+g*2)),9)
star=sat(1-r)**4+.72*np.exp(-abs(X*Y)*260)*sat(1-r)**1.4
tiles=[crest(False),crest(True),
img(lava,sat((1-abs(X))*20)),
img(rock,1,('170f1b','402833','774031','e05314','ffb34a')),
img(hot,sat((flame+.36*f-.24)*4)*sat((1-r)*7)),
img(.26+f*.17,sat((1-r+f*.69)*1.7)*sat((1-r)*4),('221723','685153','a68369')),
img(1-cor*2+g*.6,sat(1-cor*5+g*.93)*sat((1-r)*8)),
img(.05+.28*f+.5*np.exp(-vein*20)+.29*ray,sat((1-r+g*.2)*4)),
img(.52+.28*np.cos(Y*13+abs(X)*3)+f*.21,sat(.17+.78*(abs(X)>.91)+.46*(np.cos(Y*13+abs(X)*3)>.8))*sat((1-abs(X))*45)),
img(.95-.32*abs(X),sat(1-r)**.8),
img(.85+.15*star,sat(star)),
img(.62+g*.45,sat(1-r)**2),
img(.42+edge*.67+g*.63,sat(edge*.78+f*.78+.15)*sat((1-abs(Y))*6)),
img(.32+.49*edge+f*.4),
img(.94-r*.41+f*.33,sat((1-r+g*.29)*2.7)*sat((1-r)*8)),
img(1+0*X,1,('ffffff','ffffff'))]
atlas=Image.new('RGBA',(4*N,4*N))
for i,im in enumerate(tiles):atlas.paste(im,(i%4*N,i//4*N))
atlas.save(A/'textures/fx/caldera.png')
for name,k in [('coke',9),('flare',10)]:tiles[k].resize((128,128)).save(P/(name+'.png'))
for name,n in [('fault_spray',24),('sun_bloom',18)]:
    nodes=''
    for layer,count,tex,rise,sz in [('Ash',n,'coke',.13,.28),('Hot',9,'flare',.08,.38)]:
        nodes+=sprite_node(layer,tex+'.png',count=count,life=19,life_var=4,vel=(0,rise if n==24 else .025,0),vel_var=(.14,.088,.14),acc=(0,-.008,0),scale_start=(sz,sz*1.7,sz),scale_end=(.04,)*3,color_start=(255,238,138),color_end=(235,74,32),alpha_start=238,alpha_end=62,blend=1,fade_in=1,fade_out=9)
    (P/(name+'.efkproj')).write_text(wrap_project(nodes,27),encoding='utf8')
run('vfx_validate',P)
for f in P.glob('*.png'):shutil.copy2(f,E)
for proj in P.glob('*.efkproj'):run('effekseer_build','export',proj,E/(proj.stem+'.efkefc'))
run('vfx_validate',E,'--strict-color')
run('vfx_preview',P,'--out',W/'preview','--span',6,'--yaw',-25)
for f in E.iterdir():shutil.copy2(f,A/'effeks')
