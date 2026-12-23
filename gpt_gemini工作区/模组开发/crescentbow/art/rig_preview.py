from PIL import Image,ImageDraw,ImageFont
from pathlib import Path
import math
s=3
im=Image.new('RGB',(1250*s,490*s),'#0b1125')
d=ImageDraw.Draw(im)
font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',18*s)
for i,title in enumerate(['静弦','搭箭','蓄力','黄金弦鸣','过弦']):
    data=[list(map(float,l.split())) for l in Path(f'build/rig{i}.txt').read_text().splitlines()]
    verts=[data[n:n+4] for n in range(0,len(data),4)]
    cx=(min(p[0] for p in data)+max(p[0] for p in data))/2
    d.rounded_rectangle(((i*250+4)*s,6*s,(i*250+246)*s,484*s),radius=13*s,fill='#111d36')
    for q in sorted(verts,key=lambda q:sum(p[2] for p in q)):
        d.polygon([((125+i*250+(x-cx)*375)*s,(220-(y-.7071)*375)*s) for x,y,z,c,alpha in q],fill='#%06x'%int(q[0][3]))
    d.text(((125+i*250)*s,450*s),title,font=font,anchor='mm',fill='#ffe7a8')
im.resize((1250,490),Image.Resampling.LANCZOS).save('art/rig-preview.png')