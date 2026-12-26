"""Trim licensed field recordings. No synthesis, pitch shifting or mixing."""
import json, subprocess, zipfile, hashlib, io
from pathlib import Path
import numpy as np
import urllib.request
root=Path(__file__).resolve().parents[3]
d=root/'tools/vfx/.work/crescentbow'
d.mkdir(parents=True,exist_ok=True)
ff=json.loads((root/'tools/vfx/vfx_env.json').read_text(encoding="utf8"))['ffmpeg']
a=root/'gpt_gemini工作区/模组开发/crescentbow/src/main/resources/assets/crescentbow'
base='https://opengameart.org/sites/default/files/'
metal='185596.mp3'
storm='thunder-very-close-rain-01.wav'
files={metal:'https://cdn.freesound.org/previews/185/185596_71257-hq.mp3',
       storm:base+'Thunder%2C%20Very%20Close%2C%20Rain%2C%2001.wav',
       'swishes-sound-pack.zip':base+'swishes.zip',
       'archers-shooting.flac':base+'Archers-shooting.flac',
       'bow-arrow-shot.ogg':base+'shoot.ogg'}
pins=Path(__file__).with_name('recordings.json')
hashes={}
for name,url in files.items():
    src=d/name
    if not src.exists(): urllib.request.urlretrieve(url,src)
    hashes[name]=hashlib.sha256(src.read_bytes()).hexdigest()
if pins.exists() and json.loads(pins.read_text())!=hashes: raise ValueError("Recording changed")
if not pins.exists(): pins.write_text(json.dumps(hashes,indent=2))
with zipfile.ZipFile(d/'swishes-sound-pack.zip') as z:
    for i in (1,4,6):z.extract(f'swishes/swish-{i}.wav',d)
clips={'release':('bow-arrow-shot.ogg',0,.438),'draw':('swishes/swish-1.wav',0,.125),
       'leap':('swishes/swish-6.wav',0,.32),'rain':('archers-shooting.flac',0,.29),
       'impact':(metal,152.78,.34),'resonance':(metal,60.96,.46),
       'mirror':(metal,78.35,.31),'shatter':(metal,150.36,.56),
       'confirm':(metal,170.41,.14),'reject':('swishes/swish-4.wav',0,.18),
       'summon':(storm,3.31,.72),'eclipse':(storm,1.12,1.58)}
for name,(src,start,length) in clips.items():
    pcm=subprocess.check_output([ff,'-v','error','-i',str(d/src),'-ss',str(start),'-t',str(length),'-ac','1','-ar','44100','-f','f32le','-'])
    data=np.frombuffer(pcm,dtype='<f4')
    duration=len(data)/44100
    gain=(.41 if name in ('confirm','draw','rain','reject') else .76)/max(abs(data))
    fade=min(duration*.28,.2)
    out=a/'sounds'/(name+'.ogg')
    subprocess.run([ff,'-v','error','-y','-ar','44100','-ac','1','-f','f32le','-i','-','-af',
        f'volume={gain},afade=t=in:d=0.003,afade=t=out:st={duration-fade}:d={fade}',
        '-c:a','libvorbis','-q:a','6',str(out)],input=pcm,check=True)
    print(name,round(duration,3))
(a/'sounds.json').write_text(json.dumps({k:{'sounds':['crescentbow:'+k]} for k in clips},indent=2)+'\n')
