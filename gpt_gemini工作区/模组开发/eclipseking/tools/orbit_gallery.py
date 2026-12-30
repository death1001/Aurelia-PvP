"""Link selected original frames without copying or modifying them."""
from pathlib import Path
import sys, hashlib
base=Path(__file__).resolve().parents[4]/'tools/vfx/.work/eclipseking/solarII'/sys.argv[1]
items=[
 ('cast0_6','Z 抬膝'),('cast0_9','Z 踏地'),('cast0_13','Z 动作结束后'),
 ('cast1_15','X 第一人称'),('stop1','X 直线终结'),('cast7_39','X 左转残焰'),('cast8_39','X 右转残焰'),
 ('stop9','X 提前终结'),('stop10','X 撞墙'),
 ('cast2_19','C 举戟'),('cast2_24','C 锁点'),('cast2_44','C 第二矛'),
 ('cast5_4','V 收戟'),('cast5_9','V 举戟'),('cast5_11','V 下压'),('cast5_14','V 王印'),
 ('cast3_14','B 立戟发力'),('cast3_64','B 爆发'),
 ('cast6_15','R 上升'),('cast6_29','R 悬停'),('cast6_69','R 第一人称'),
 ('cast6_95','R 蓄力'),('cast6_100','R 爆发'),('cast6_122','R 落地'),('cast6_136','R 起身'),('pulse','领域首轮脉冲')]
page=["""<!doctype html><html lang=zh-CN><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>君王 1.0.4 · 实机核对</title><style>
body{background:#141318;color:#f4ecd9;font:16px/1.6 system-ui;max-width:1200px;margin:auto;padding:4vw}
header{color:#d9b778}h1{font-size:clamp(26px,4vw,48px);margin:.2em 0}h2{font-size:20px;color:#efc887;margin:2em 0 .5em}
section{display:grid;grid-template-columns:1fr 1fr;gap:16px}a{color:#d5ccc1;text-decoration:none}img{display:block;width:100%;margin-bottom:6px;border-radius:6px}
@media(max-width:720px){section{grid-template-columns:1fr}}
</style><header>蚀日君王　/　1.0.4　/　16–25</header><h1>动作与场地实机对照</h1>
<p>Forge 1.20.1 · 无光影 · 720 × 405 · 单机试炼。点击查看原始截图。侧面和俯视为 QA 机位，帧名采用客户端采样年龄。</p>"""]
for key,title in items:
 links=[]
 for mode,label in [('g1_fancy','高品质'),('g2_fabulous','极佳')]:
  path=base/mode/'screenshots'/(key+'.png')
  if not path.exists() and '_' in key:
   prefix,age=key.split('_')
   path=path.with_name(prefix+'_'+str(int(age)+1)+'.png')
  if path.exists():
   url=path.relative_to(base).as_posix()
   links.append(f'<a href="{url}"><img loading=lazy src="{url}" alt="{title}">{label}　{path.name}</a>')
 if links:page.append(f'<h2>{title}</h2><section>{"".join(links)}</section>')
(base/'index.html').write_text(''.join(page)+'</html>',encoding='utf8')
(base/'frames.sha256').write_text(''.join(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.relative_to(base).as_posix()+chr(10) for p in sorted(base.rglob('*.png'))),encoding='utf8')
