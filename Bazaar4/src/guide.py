from walk import *
from base import ox,oy,oz
from pathlib import Path
import math,html
pts=pickle.load(open('walk.dat','rb'))
cards=[]
def entry(section,name,x,y,z,tx,tz,pitch,fly=False):
 if not fly:
  options=[]
  for i in range(-6,7):
   for j in range(-6,7):
    a,b=x+i,z+j
    if (a,y,b) in pts and not v[y+241:y+244,b+144,a+224].any() and not p[v[y+240,b+144,a+224]][0].endswith(('slab','stairs','ladder')):options.append((i*i+j*j,a,b))
  assert options,name
  d,x,z=min(options)
 yaw=round(math.degrees(math.atan2(x-tx,tz-z)))
 cmd=f'/tp @s {x+ox+.5} {y+oy+1} {z+oz+.5} {yaw} {pitch}'
 cards.append((section,name,cmd))
air='空中全景 · 仅限飞行或旁观'
entry(air,'南城全景',0,44,286,0,0,16,True)
entry(air,'北城全景',-7,14,-310,0,-50,10,True)
entry(air,'断崖与伴生浮石',235,-119,112,15,-36,-13,True)
entry(air,'云冠与铜顶',-80,141,66,0,-36,41,True)
entry(air,'圣都与树城同框',-245,-2,439,-245,-18,10,True)
for k,(x,y,z,w,d,f,F,role,c) in H.items():
 entry('南城宫阁与民居' if f==1 else '北城灯市',k,x,y,z+f*(d+5),x,z,-16)
for k,(x,y,z) in P.items():entry('亭塔与草甸',k,x+1,y,z+2,x,z,12)
for k,x,y,z in [('南城云梯上站',-94,20,77),('南城云梯底站',-94,-108,77),('北城云梯上站',-93,20,-122),('北城云梯底站',-93,-76,-122),('西屿石板路',-133,12,-36)]:
 entry('栈道与云梯',k,x,y,z,x-10,z,-6)
for k,(x,y,z,w,d,f,F,role,c) in H.items():
 for j in range(F):entry('室内逐层',k+' · '+str(j+1)+' 层',x,y+5*j,z+f*(d-2),x,z,7)
s="""<!doctype html><html lang=zh-CN><meta charset=utf-8><meta name=viewport content="width=device-width, initial-scale=1"><title>云上树城 · 游览手册</title><style>body{background:#101e22;color:#efe5cb;font:16px/1.65 system-ui;margin:auto;padding:28px;max-width:1050px}h1{font:42px serif}h2,summary{color:#e6ba72;font-size:21px;cursor:pointer}details{margin:20px 0}section{display:grid;gap:9px;grid-template-columns:repeat(auto-fit,minmax(315px,1fr))}button{cursor:pointer;background:#1c3438;color:#f6ecd7;text-align:left;font-size:16px;border:1px solid #365459;border-radius:6px;padding:13px}button:hover{border-color:#efb669}code{display:block;color:#93daca;font-size:14px}img{width:100%}p{color:#b0c5bd}input{padding:10px;width:75%;border-radius:6px}</style>
<h1>云上树城 · 浮空岛</h1><p>AURELIA　 /　1.20.1　 /　南城向南，北城向北</p>
<img src=south.png alt=南侧方块投影><p>离线方块投影示意，颜色和碰撞以游戏为准。点击地点复制传送指令，在已允许指令的世界中粘贴使用。空中机位下方没有平台，请先开启飞行或旁观。初次加载请等光照重算。</p>
<input id=q placeholder="输入楼名、编号或分区筛选"><span id=msg></span>"""
txt=''
for cat in dict.fromkeys(i[0] for i in cards):
 s+='<details '+('open' if cat!='室内逐层' else '')+'><summary>'+cat+'</summary><section>';txt+='\n'+cat+'\n'
 for section,name,cmd in cards:
  if section!=cat:continue
  s+=f'<button>{name}<code>{cmd}</code></button>';txt+=name+'    '+cmd+'\n'
 s+='</section></details>'
s+="""<img src=north.png alt=北侧方块投影><script>
for(const b of document.querySelectorAll('button'))b.onclick=async()=>{let c=b.querySelector('code');try{await navigator.clipboard.writeText(c.textContent);msg.textContent='  已复制 '+b.firstChild.data;b.style.borderColor='#efb669'}catch{let r=document.createRange();r.selectNodeContents(c);let s=getSelection();s.removeAllRanges();s.addRange(r);msg.textContent=' 已选中，请按 Ctrl+C'}}
q.oninput=()=>{for(const d of document.querySelectorAll('details')){d.open=true;for(const b of d.querySelectorAll('button'))b.hidden=!(b.textContent+d.querySelector('summary').textContent).toLowerCase().includes(q.value.toLowerCase());d.hidden=!d.querySelector('button:not([hidden])')}}
</script></html>"""
Path('tour.html').write_text(s,encoding='utf8');Path('tour.txt').write_text(txt,encoding='utf-8-sig')
print(len(cards));print(txt[:450]);print([i for i in cards if i[1] in ('酒馆','天文院','西屿八柱观云亭','南城云梯底站','D03')])
