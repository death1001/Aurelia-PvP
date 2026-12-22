"""Synthesize positional mono Vorbis cues with numpy and ffmpeg."""
from pathlib import Path
import numpy as np, subprocess, json
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/crescentbow'
(root/'sounds').mkdir(exist_ok=True)
rng=np.random.default_rng(321)
bank={
 'release':(.31,[659,988,1976],.37),
 'impact':(.51,[165,330,1319,2637],.65),
 'summon':(.82,[147,220,330,494,740],.15),
 'resonance':(.72,[880,1320,1760],.02),
 'leap':(.84,[294,440,587,880],.31),
 'mirror':(.45,[1175,1760,2350],.085),
 'shatter':(.59,[1480,1980,2490,3170,3520],.4),
 'rain':(.48,[392,294,196],.55),
 'eclipse':(1.34,[73,147,220,440,659,880],.47)}
for name,(length,notes,noise) in bank.items():
 t=np.arange(int(length*44100))/44100
 x=np.zeros_like(t)
 for i,f in enumerate(notes):
  s=np.maximum(0,t-i*.026)
  env=(1-np.exp(-s*620))*np.exp(-s*5/length)
  x+=env*(np.sin(2*np.pi*f*s)+.28*np.sin(2*np.pi*f*2.008*s))/(1+i*.23)
 n=rng.normal(size=len(t))
 x+=noise*np.convolve(n,np.ones(9)/3,'same')*np.exp(-t*8/length)
 if name=='release':
  x+=.85*np.sin(2*np.pi*(730*t-1040*t*t))*np.exp(-15*t)
 if name=='summon':
  x+=.52*np.sin(2*np.pi*(110*t+225*t*t))*np.sin(np.pi*t/length)**2
 if name in ('leap','rain','eclipse'):
  x+=np.sin(2*np.pi*(130*t+(330 if name=='leap' else -51)*t*t))*np.sin(np.pi*t/length)**2*.84
 x*=np.minimum(1,(length-t)*18)*np.minimum(1,t*1000)
 subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar','44100','-ac','1','-i','-','-c:a','libvorbis','-q:a','5',str(root/'sounds'/(name+'.ogg'))],input=(x*.78/np.max(abs(x))).astype('<f4').tobytes(),check=True)
(root/'sounds.json').write_text(json.dumps({n:{'sounds':['crescentbow:'+n]} for n in bank},indent=2))
