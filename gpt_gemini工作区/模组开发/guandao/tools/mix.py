"""Offline CC0 foley mixer. Run fetch_audio.py first, then mix.py from project root."""
from pathlib import Path
import numpy as np,subprocess as sp,json
S=44100
cache=Path('build/audio')
root=Path('src/main/resources/assets/guandao')
out=root/'sounds'
out.mkdir(exist_ok=True)
rng=np.random.default_rng(1987)
def ff(*opts,data=None):
 return sp.run(['ffmpeg','-loglevel','error','-y',*opts],input=data,stdout=sp.PIPE,check=True).stdout
def norm(x):
 return x/max(.00001,abs(x).max())
samples={}
for path in cache.glob('*'):
 if path.suffix not in ('.ogg','.mp3'):continue
 a=np.frombuffer(ff('-i',str(path),'-ac','1','-ar',str(S),'-f','f32le','-'),np.float32)
 if path.stem=='whinny':a=a[int(10.54*S):int(12.53*S)]
 a=norm(a)
 i=np.flatnonzero(abs(a)>.026)
 samples[path.stem]=a[max(0,i[0]-440):i[-1]+1]
def src(k,rate=1,gain=1):
 a=samples[k]
 return np.interp(np.arange(0,len(a),rate),np.arange(len(a)),a)*gain
def tone(a,b,secs,gain,decay=3):
 t=np.arange(round(S*secs))/S
 return np.sin(2*np.pi*(t*b+(a-b)*(1-np.exp(-7*t/secs))*secs/7))*np.exp(-decay*t/secs)*gain
def air(secs,amp,width=40):
 t=np.arange(round(S*secs))/S
 r=np.convolve(rng.normal(size=len(t)),np.hanning(width),'same')
 return norm(r)*amp*np.sin(np.pi*t/secs)**1.6
def bell(p):return tone(p,p*.995,.79,.49,5)+tone(p*2.76,p*2.72,.79,.18,8)
def drum(p):return tone(2.8*p,p,.78,.92,5)+tone(p*1.61,p*1.44,.78,.42,6)
bank={}
def mix(name,duration,*layers):
 v=np.zeros(int(S*duration))
 for delay,sound in layers:
  i=int(delay*S);n=min(len(v)-i,len(sound))
  if n>0:v[i:i+n]+=sound[:n]
 for d,a in [(.045,.115),(.097,.08),(.181,.048)]:
  k=int(d*S)
  if k<len(v):v[k:]+=a*v[:-k].copy()
 v=np.tanh(norm(v)*1.8)
 v[:132]*=np.linspace(0,1,132)
 n=min(len(v)//4,6200);v[-n:]*=np.linspace(1,0,n)
 v=norm(v)*.75;bank[name]=v
 ff('-f','f32le','-ar',str(S),'-ac','1','-i','-','-c:a','libvorbis','-q:a','6',str(out/(name+'.ogg')),data=v.astype('<f4').tobytes())
B='impactBell_heavy_000';M='impactMetal_heavy_000';L='impactMetal_light_000';W='impactWood_heavy_000'
P='impactPunch_heavy_000';R='impactMining_000';T='impactPlate_heavy_000';G='impactGlass_light_000'
E='explosionCrunch_000';F='lowFrequency_explosion_000';K='knifeSlice';D='drawKnife1';H='forceField_000'
mix('rune',.58,(0,src(G,1.4)),(.03,bell(1174)))
mix('gain',.53,(0,src(L,1.43,.5)),(.01,bell(783)),(.095,bell(1174)))
mix('awaken',1.24,(0,src(B,.63)),(.03,drum(74)),(.06,src('roar',1.32,.66)),(.1,air(.98,.42)))
mix('spend',.58,(0,src(H,1.45,.4)),(0,air(.27,.62)),(.11,src(G,.84)))
mix('swing',.44,(0,air(.31,.97,64)),(.079,src('cloth2',.66,.7)),(.08,tone(246,51,.29,.42)))
mix('slice',.51,(0,src(K,.97)),(.018,src(L,.74,.57)),(.01,air(.2,.4)))
mix('heavy',.67,(0,src(P,.86)),(.02,src(M,.7,.84)),(0,drum(72)))
mix('whirl',.71,(0,air(.48,1,93)),(.05,src(D,.69,.42)),(.14,tone(264,80,.46,.47)))
mix('circle',.82,(0,src('roar',1.72,.71)),(.01,air(.69,.85)),(.14,src(H,1.5,.3)))
mix('reverse',.73,(0,src(K,.6,.65)),(.08,src(T,.88,.57)),(.03,air(.46,.7,90)),(.12,drum(107)))
mix('grind',.65,(0,src(D,.49)),(.05,src(R,1.41,.57)),(.18,src(L,1.47,.39)),(.29,src(D,.83,.48)))
mix('hooves',.66,*[(t,src(k,r,g)) for t,k,r,g in [(0,W,.79,.9),(.056,T,1.24,.45),(.135,W,.96,.93),(.184,P,1.35,.62),(.32,W,.74,.97),(.38,T,1.12,.39),(.45,W,.99,.75),(.5,P,1.3,.6)]])
mix('neigh',1.62,(0,src('whinny',1.14)),(.07,src('whinny',1.09,.23)))
mix('launch',.65,(0,src('chop',.72)),(.01,src(D,1.12,.72)),(.02,air(.36,.75)),(.05,tone(104,422,.43,.26)))
mix('return_cut',.7,(0,air(.28,1)),(.1,src(K,.75)),(.14,src(M,.85)),(.16,drum(81)))
mix('spirit',1.34,(0,src(B,.51,.69)),(.05,src(H,.59,.32)),(.24,air(.98,.63,120)),(.55,bell(392)))
mix('drums',1.18,(0,drum(61)),(.02,src(W,.4,.43)),(.42,drum(67)),(.74,drum(83)),(.93,drum(89)))
mix('roar',1.98,(0,src('roar',.81)),(.04,src('roar',.58,.55)),(.14,air(1.54,.31,124)))
mix('sunder',1.53,(0,src(T,.63,.94)),(.018,src(F,.8)),(.07,src(E,.72,.66)),(.02,drum(51)),(.1,air(.92,.42,135)))
mix('fracture',.74,(0,src(E,.94,.78)),(.012,src(R,.69,.79)),(.13,src(W,.84,.56)),(.24,src(R,.93,.53)),(.36,src(G,.6,.39)))
(root/'sounds.json').write_text(json.dumps({k:{'sounds':[{'name':'guandao:'+k,'attenuation_distance':48 if k in ('roar','sunder','drums','spirit','fracture') else 28}]} for k in bank},indent=2))
song=np.zeros(S*12)
for off,name,amp in [(0,'rune',.45),(.46,'gain',.43),(.91,'awaken',.73),(2.35,'whirl',.82),(2.55,'circle',.7),(2.94,'reverse',.84),(4.12,'neigh',.63),(4.16,'hooves',.64),(4.27,'grind',.43),(4.8,'launch',.68),(5.54,'return_cut',.72),(6.85,'drums',.71),(7.05,'spirit',.58),(7.58,'roar',.78),(8.05,'sunder',.9),(8.13,'fracture',.62),(8.76,'fracture',.46),(9.33,'roar',.42)]:
 i=int(off*S);song[i:i+len(bank[name])]+=bank[name]*amp
ff('-f','f32le','-ar',str(S),'-ac','1','-i','-','-c:a','libmp3lame','-b:a','192k','sound-demo.mp3',data=(norm(song)*.87).astype('<f4').tobytes())
print(len(bank),'events')
