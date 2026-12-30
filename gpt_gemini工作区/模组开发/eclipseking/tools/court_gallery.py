"""Create a read-only, offline contact sheet of selected original frames."""
import hashlib,sys
from pathlib import Path
folder=Path(__file__).resolve().parents[4]/'tools/vfx/.work/eclipseking/solarIII'/sys.argv[1]
modes=['g1_fancy','g2_fabulous']
items=[
('cast0_16','践踏 · 三重王印与台阶',0),('cast0_20','强化波 · 第一人称',1),
('cast1_20','征伐 · 狮王冲锋',0),('stop7','弯道终结 · 四格王印',1),
('cast7_39','停步以后 · 残焰路径',0),('stop10','撞墙 · 深度遮挡',1),
('cast2_19','裁决 · 冠阵悬矛',0),('cast2_40','三处锁定 · 第一矛落地',1),
('cast2_68','强化末矛 · 赤金刃心',0),('cast5_13','王庭 · 两名自然召唤',1),
('cast5_17','八名近卫 · 测试夹具',0),('guard48','近卫 · 近身剑迹',1),
('guard125','近卫 · 实体弹齐射',0),('guard130','近卫 · 命中',1),
('cast3_28','臣服 · 牵引与爆发分界',1),('cast3_64','臣服 · 服务端确认爆发',0),
('cancel','主动取消 · 场地清空',1),('cast7_18','征伐 · 第 18 tick 转弯复查',1)]
html="""<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>蚀日君王 · 第三阶段实机图录</title><style>
body{background:#16131a;color:#f4e6c9;font:16px system-ui;margin:auto;max-width:1500px;padding:4vw}
h1{color:#f8c468;font-size:clamp(26px,4vw,52px);margin:0}main{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(440px,100%),1fr));gap:26px}
figure{margin:0}img{width:100%;display:block}figcaption{padding:12px 0}small{color:#deaf75;float:right}p{line-height:1.7;margin-bottom:34px}a{color:#f0bd66}
</style><h1>蚀日君王 · 王印与近卫</h1><p>1.0.5　/　Minecraft Forge 1.20.1　/　无光影　/　点击查看 864 × 486 原图<br>
本地集成服，部分第三人称机位隐藏 HUD。八名近卫由测试夹具补足，未进行真人联机。</p>"""
for n,d in enumerate(modes):
 html+=f'<p>{["Fancy","Fabulous"][n]}　<a href="{d}/frames.csv">逐帧 CSV</a>　<a href="{d}/stats.json">帧时间统计</a>　<a href="{d}/timing.json">事件时钟</a>　<a href="{d}/steps.json">逐步路径</a></p>'
html+='<main>'
hashes=[]
for stem,title,n in items:
 d=folder/modes[n]/'screenshots'
 f=d/(stem+'.png')
 if not f.exists() and stem.startswith('cast'):
  prefix,t=stem.split('_')
  f=d/(prefix+'_'+str(int(t)+1)+'.png')
 assert f.is_file(),f
 url=f.relative_to(folder).as_posix()
 hashes.append(hashlib.sha256(f.read_bytes()).hexdigest()+'  '+url)
 html+=f'<figure><a href="{url}"><img alt="{title}" src="{url}"></a><figcaption><small>{["Fancy","Fabulous"][n]}</small>{title}</figcaption></figure>'
(folder/'index.html').write_text(html+'</main></html>',encoding='utf8')
(folder/'frames.sha256').write_text('\n'.join(hashes)+'\n',encoding='ascii')
