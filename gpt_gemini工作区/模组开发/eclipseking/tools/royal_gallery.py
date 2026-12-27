from pathlib import Path
from PIL import Image,ImageDraw
import sys
root=Path(sys.argv[1]).resolve()
for sub in root.iterdir():
    shots=sorted(sub.rglob('royal-*.png')) if sub.is_dir() else []
    if not shots:continue
    out=Image.new('RGB',(1080,174*((len(shots)+2)//3)),(30,28,37));d=ImageDraw.Draw(out)
    for i,path in enumerate(shots):
        image=Image.open(path).convert('RGB');image.thumbnail((358,150))
        x=i%3*360;y=i//3*174;out.paste(image,(x+(360-image.width)//2,y))
        d.text((x+6,y+152),path.stem,fill=(244,210,147))
    out.save(root/(sub.name+'.jpg'),quality=91)

from html import escape
cards=[]
for sub in sorted(root.glob('g*')):
    if not sub.is_dir():continue
    cards.append('<h2>'+escape(sub.name)+'</h2><div class="grid">')
    for shot in sorted(sub.rglob('royal-*.png')):
        href=escape(shot.relative_to(root).as_posix())
        cards.append('<figure><a href="'+href+'"><img loading="lazy" src="'+href+'"></a><figcaption>'+escape(shot.stem)+'</figcaption></figure>')
    cards.append('</div>')
(root/'index.html').write_text('<meta charset="utf-8"><title>蚀日君王 · 常规五技实机验收</title><style>body{font:16px system-ui;background:#191821;color:#efdfb4;padding:2rem}.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:12px}figure{margin:0;background:#292530;padding:8px}img{width:100%}</style><h1>蚀日君王 · 实机原图</h1><p>高品质 / 极佳 · 第一人称 / 第三人称 / 领域赤日与离场。点击查看原图。</p>'+''.join(cards),'utf8')
