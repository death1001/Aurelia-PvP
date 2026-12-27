"""Validate the output of the two Forge launches and link unmodified originals."""
from pathlib import Path
from hashlib import sha256
from PIL import Image
import json

root=Path(__file__).resolve().parents[4]/'tools/vfx/.work/eclipseking'
run=root/'model2'
titles=['正面与握点','背部日轮与披风','第一人称','行走','冲刺','腾空','落地','受击与开甲','蹲姿']
html=['''<!doctype html><html lang="zh"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>蚀日君王 · 双画质验收</title>
<style>body{margin:4%;font:16px system-ui;background:#111418;color:#eee}h1,h2{color:#edc77e}main{max-width:1460px;margin:auto}section{display:grid;grid-template-columns:1fr 1fr;gap:16px}a{color:#dacfb6;text-decoration:none}img{width:100%;display:block;border-radius:6px;margin:8px 0}p{color:#bfc7d0}@media(max-width:740px){section{grid-template-columns:1fr}}</style>
<main><h1>蚀日君王 · 赤衡双月方天战戟</h1><p>0.3.0　/　Forge 47.4.10　/　无光影　/　1280 × 720　/　点击查看实机原图</p>''']
def pair(paths,labels):
    html.append('<section>')
    for p,label in zip(paths,labels):
        with Image.open(p) as im:
            assert im.size==(1280,720)
            im.verify()
        link=p.relative_to(root).as_posix()
        html.append(f'<a href="{link}">{label}<img loading="lazy" src="{link}" alt="{label}"></a>')
    html.append('</section>')
groups=[]
for g in ('g1_fancy','g2_fabulous'):
    files=sorted((run/g/'screenshots').glob('*.png'))
    assert len(files)==9
    log=(run/g/'client_launch.log').read_text(encoding='utf-8',errors='replace')
    for marker in ['KING RESTORE 1.8','KING SERVER SIZE 0.95 3.0 2.65','KING CLIENT SIZE 0.95 3.0 2.65','Shaders are disabled','05-run sprint=true','06-jump sprint=true grounded=false']:
        assert marker in log,marker
    groups.append(files)
for i,title in enumerate(titles):
    html.append(f'<h2>{i+1:02}　{title}</h2>')
    pair([group[i] for group in groups],['高品质 · Fancy','极佳 · Fabulous'])
obs=root/'observer2/screenshots'
html.append('<h2>模拟远端玩家</h2><p>单客户端接收服务器生成的远端玩家数据包，非真人联机。</p>')
pair([obs/f'observer-{n}.png' for n in [35,48,74,104]],['追踪','受击','移动','解除'])
(root/'index.html').write_text(''.join(html)+'</main></html>',encoding='utf8')
files=[p for d in [run,obs.parent] for p in d.rglob('*') if p.suffix in ['.png','.log']]
(root/'sha256.json').write_text(json.dumps({p.relative_to(root).as_posix():sha256(p.read_bytes()).hexdigest() for p in files},indent=2))
print(root/'index.html')
