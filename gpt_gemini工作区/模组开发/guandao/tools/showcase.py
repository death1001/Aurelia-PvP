"""Combine the two offline renders at combat speed with illustrative mono audio."""
from pathlib import Path
import subprocess as sp
import numpy as np

root = Path(__file__).resolve().parents[1]
rate = 44100
mix = np.zeros(round(4.5*rate), dtype=np.float32)
for name, start, gain in [
    ('grind',0,.6), ('hooves',0,.8), ('neigh',0,.55), ('launch',.50,1),
    ('return_cut',1.10,1), ('spirit',1.50,.8), ('drums',1.50,.7),
    ('circle',1.56,.45), ('sunder',2.70,1), ('roar',2.70,.77),
    ('fracture',2.72,.65), ('fracture',3.30,.5)]:
    path = root / 'src/main/resources/assets/guandao/sounds' / (name+'.ogg')
    sample = np.frombuffer(sp.check_output(['ffmpeg','-v','error','-i',str(path),
                            '-ar',str(rate),'-ac','1','-f','f32le','-']),np.float32)
    t = round(start*rate)
    portion = mix[t:t+len(sample)]
    portion += gain*sample[:len(portion)]
mix *= .9 / np.max(np.abs(mix))
mix[-4410:] *= np.linspace(1,0,4410)
sp.run(['ffmpeg','-v','error','-y','-i','rush.mp4','-i','sunder.mp4',
        '-f','f32le','-ar',str(rate),'-ac','1','-i','-','-filter_complex',
        '[0:v]setpts=0.30*(PTS-STARTPTS),fps=30[x];[1:v]setpts=0.50*(PTS-STARTPTS),fps=30[c];[x][c]concat=n=2:v=1:a=0[v]',
        '-map','[v]','-map','2:a','-c:v','libx264','-crf','16','-c:a','aac','-movflags','+faststart','showcase.mp4'],
        cwd=root,input=mix.tobytes(),check=True)
