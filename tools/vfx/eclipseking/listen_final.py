"""Local dry fold-down for review. No ambient/game music or other mods. Not a recording."""
import csv,subprocess,json
import numpy as np
from pathlib import Path
v=Path(__file__).resolve().parents[1]
q=v/'.work/eclipseking/solarV'
ff=json.loads((v/'vfx_env.json').read_text('utf-8-sig'))['ffmpeg']
rows=list(csv.DictReader((q/'regent/g1_fancy/audio.csv').open()))
cache={}
def read(n):
 if n not in cache:
  f=Path('src/main/resources/assets/eclipseking/sounds')/(n+'.ogg')
  cache[n]=np.frombuffer(subprocess.check_output([ff,'-v','error','-i',str(f),'-ac','1','-ar','24000','-f','f32le','pipe:1']),'<f4')
 return cache[n]
clips=[(0,30),(1,45),(2,80),(5,38),(11,35),(3,90),(15,385)]
out=[]
for scene,duration in clips:
 buf=np.zeros(duration*1200)
 for r in rows:
  if int(r['case'])!=scene or r['event']!='SOURCE':continue
  start=(int(r['tick'])-10)*1200
  if start<0 or start>=len(buf):continue
  raw=read(r['sound'])
  samples=np.interp(np.arange(0,len(raw),float(r['pitch'])),np.arange(len(raw)),raw)*min(1,float(r['volume']))
  if scene==11 and r['sound']=='vortex_breath':
   samples=samples[:27*1200-start];samples[-120:]*=np.linspace(1,0,120)
  buf[start:start+len(samples)]+=samples[:len(buf)-start]
 print(scene,round(sum(map(len,out))/24000,3),round(20*np.log10(abs(buf).max()),2))
 out.extend([buf,np.zeros(7200)])
samples=np.concatenate(out)
samples*=min(1,.82/abs(samples).max())
subprocess.run([ff,'-v','error','-y','-f','f32le','-ar','24000','-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','5',str(q/'skill-preview.ogg')],input=samples.astype('<f4').tobytes(),check=True)
