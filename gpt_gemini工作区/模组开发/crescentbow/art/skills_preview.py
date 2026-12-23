from PIL import Image,ImageDraw,ImageFont
from pathlib import Path
im=Image.new('RGB',(3360,1680),'#090e21')
d=ImageDraw.Draw(im,"RGBA")
font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',46)
for i,n in enumerate(['wings','mirror','sky0','sky1','sky2','sky3','sky4','sky5']):
 data=[list(map(float,l.split())) for l in Path(f'build/{n}.txt').read_text().splitlines()]
 x,y=i%4*840,i//4*840
 d.rounded_rectangle((x+12,y+12,x+828,y+828),radius=40,fill='#141d39')
 cx,cy=[(max(p[k] for p in data)+min(p[k] for p in data))/2 for k in [0,1]]
 s=680/max(max(p[k] for p in data)-min(p[k] for p in data) for k in [0,1])
 for j in range(0,len(data),4):
  q=data[j:j+4]
  pts=[(x+420+(a-cx)*s,y+387-(b-cy)*s) for a,b,z,col,alpha in q]
  col=int(q[0][3])
  rgb=(col>>16,(col>>8)&255,col&255)
  if q[1][4]==0 and q[0][4]>0:
   ox,oy=pts[0]
   for k in range(12,0,-1):
    d.polygon([(ox+(a-ox)*k/12,oy+(b-oy)*k/12) for a,b in pts],fill=rgb+(int(q[0][4]/12),))
  else:
   d.polygon(pts,fill=rgb+(int(q[0][4]),))
 d.text((x+420,y+766),['凌月踏空','折月镜面','开阵','新月','弦月','盈月','月蚀','终波'][i],font=font,fill='#ffedbd',anchor='mm')
im.resize((1120,560),Image.Resampling.LANCZOS).save('art/skills-preview.png')
