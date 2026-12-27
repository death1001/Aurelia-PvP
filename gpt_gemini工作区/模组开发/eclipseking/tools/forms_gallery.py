"""Assemble a comparison from actual Forge frames, never from generated art."""
from pathlib import Path
import argparse,html
from PIL import Image,ImageDraw,ImageFont
ap=argparse.ArgumentParser();ap.add_argument('folder',type=Path);args=ap.parse_args();root=args.folder
def font(s):
    return ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',s)
def card(draw,text,x,y,fill='#eee0bd',sz=18): draw.text((x,y),text,font=font(sz),fill=fill)
dirs=[p.parent for p in root.rglob('client_launch.log')]
assert len(dirs)==2
links=[]
for d in sorted(dirs):
 shots={f.stem:f for f in d.rglob('forms-*.png')};assert len(shots)==13,shots.keys()
 for p in shots.values():
    with Image.open(p) as im: im.verify()
 links.append('<h2>'+html.escape(d.name)+'</h2>'+''.join('<figure><a href="'+p.relative_to(root).as_posix()+'"><img loading="lazy" src="'+p.relative_to(root).as_posix()+'"/></a><figcaption>'+html.escape(k)+'</figcaption></figure>' for k,p in sorted(shots.items())))
sheet=Image.new('RGB',(1440,1112),'#171519');draw=ImageDraw.Draw(sheet);card(draw,'蚀日君王   /   三阶段实机对照',26,16,sz=32);card(draw,'ECLIPSE REGENT     •     FORGE 1.20.1     /     CLIENT FRAME CAPTURES',28,65,'#ca9a60',15)
for i,(title,sub) in enumerate([('Ⅰ   辉日君王','黑金甲 / 完整日轮'),('Ⅱ   蚀日暴君','暗红纹 / 黑日食盘'),('Ⅲ   神陨之前','赤金裂纹 / 半开王心 / 环绕残片')],1):
 x=20+(i-1)*472;card(draw,title,x,105,sz=23);card(draw,sub,x,142,'#d0b7a5',15)
 for j,v in enumerate(['front','back','hud']):
    f=next(sorted(dirs)[0].rglob(f'forms-form{i}-{v}.png'))
    with Image.open(f) as im:
        im=im.convert('RGB')
        if j<2:
            w,h=im.size;im=im.crop((round(w*.30),round(h*.14),round(w*.70),round(h*.98)))
        im.thumbnail((462,274))
        y=175+j*310;sheet.paste(im,(x+(462-im.width)//2,y))
        card(draw,['正面','背部日轮','第一人称 / 状态栏'][j],x,y+276,'#c7a785',15)
sheet.save(root/'三形态-实机对照.jpg',quality=91)
(root/'index.html').write_text('<!doctype html><meta charset="utf-8"><title>蚀日君王 · 实机图集</title><style>body{background:#181419;color:#f0cfaa;font:16px system-ui;margin:3vw}figure{margin:.8em;display:inline-block;width:min(29vw,450px)}img{width:100%}h2{color:#ef964c}a{color:#ffb}</style><h1>三形态实机图集</h1><a href="三形态-实机对照.jpg">打开对照图</a>'+''.join(links),encoding='utf-8')
