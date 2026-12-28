"""Audit Blender topology, production assets, timing and isolated gameplay evidence."""
import json,sys,re,math,hashlib,shutil,zipfile
from collections import Counter
from pathlib import Path
from PIL import Image
T=Path(__file__).resolve().parents[1]
P=T.parents[1]/'gpt_gemini工作区/模组开发/malga'
W=T/'.work/malga/star'
D=P/'previews/star'
A=P/'src/main/resources/assets/malga'
def require(ok,why):
    if not ok: raise ValueError(why)
def digest(data):return hashlib.sha256(data).hexdigest()
for label,n in [('near',1280),('distant',320)]:
    v,f=json.loads((A/'star'/f'{label}.json').read_bytes())
    require(len(f)==n and all(.84<math.hypot(*p)<1.12 for p in v),'extent')
    edges=Counter()
    for i,j,k in f:
        a,b,c=v[i],v[j],v[k]
        require(sum(a[h]*(b[h-2]*c[h-1]-b[h-1]*c[h-2]) for h in range(3))>0,'inverted face')
        edges.update([(i,j),(j,k),(k,i)])
    require(all(x==1 and edges[j,i]==1 for (i,j),x in edges.items()),'non-manifold')
    print(label,len(f),'outward triangles',len(v),'vertices')
mark=json.loads((A/'motion.json').read_bytes())['inferno_star']
require(mark['duration']==110 and mark['events']==[12,25,54,72,80],'timeline')
with Image.open(A/'star/basalt.png') as img:img.verify()
tests=(W/'server-check.log').read_text(errors='replace')
require('tests passed' in tests and 'BUILD SUCCESSFUL' in tests and 'wrong material' in tests,'GameTest result')
print('GameTest assertions logged',tests.count('[MALGA PASS]'))
if '--offline' in sys.argv:sys.exit()
D.mkdir(exist_ok=True,parents=True)
jar=P/'build/libs/malga-0.6.0.jar'
qa=W/'malga-0.6.0-starqa.jar'
with zipfile.ZipFile(jar) as prod,zipfile.ZipFile(qa) as trial:
    names=set(prod.namelist())
    require(set(trial.namelist())-names=={'pvp/malga/StarShowcase.class'},'unexpected packaging')
    require(not any(re.search('Showcase|CombatChecks|Tester|gameteststructures|Studio|Reel',n) for n in names),'QA leak')
    for n in names:
        if n.endswith('.class') or n.startswith('assets/'):require(trial.read(n)==prod.read(n),n)
    for p in ('star/near.json','star/distant.json','star/basalt.png','shaders/core/inferno.json','shaders/core/inferno.vsh','shaders/core/inferno.fsh'):
        require(prod.read('assets/malga/'+p)==(A/p).read_bytes(),p)
    print('production',sum(n.endswith('.class') for n in names),'classes',digest(jar.read_bytes()))
(D/'server.txt').write_text('\n'.join(s for s in tests.splitlines() if '[MALGA PASS]' in s or 'tests passed' in s or 'BUILD SUCCESSFUL' in s),encoding='utf8')
shots={'s0_10':'开门','s0_22':'发射锁链','s0_36':'双链锁定','s5_56':'巨幅下拉','s0_67':'加速逼近','s0_72':'撞击','s0_77':'径向冲击','s0_86':'岩壳解体','s1_43':'第一人称仰视','s2_68':'临撞预警','s2_76':'无遮蔽命中','s3_76':'实柱后减伤','s4_61':'远处重新追踪','cancel':'施法中致死','clean':'移除后清场'}
modes={'g1_fancy':'高品质','g2_fabulous':'极佳'}
for mode in modes:
    source=W/sys.argv[1]/mode
    dst=D/mode
    dst.mkdir(exist_ok=True)
    log=(source/'client_launch.log').read_text(encoding='utf8',errors='replace')
    lines=[s for s in log.splitlines() if re.match(r'^\[(STAR|HIT|CANCEL|TRACK|DODGE|SHOT|MEAN|REMOVED)\]',s) or 'GL_INVALID' in s]
    (D/(mode+'.txt')).write_text('\n'.join(lines),encoding='utf8')
    hits={int(i):(c,float(h)) for i,c,h in re.findall(r'^\[HIT\] (\d+) covered=(\w+) hp=([\d.]+)',log,re.M)}
    require('[DODGE] true' in log and hits[1]==('false',20) and hits[2][0]=='false' and hits[3][0]=='true' and hits[2][1]<hits[3][1]<20,'counterplay')
    require(6 not in hits and '[CANCEL] DEATH' in log and log.count('cast=REST party=0')==17,'cleanup')
    uid=re.search(r'\[STAR\] start 4 id=(\d+)',log).group(1)
    require(log.count('[TRACK] '+uid+' tick=')>=2 and '[SHOT] s4_61' in log,'tracking')
    require(log.count('physical=true art=STAR')==17 and len(hits)==16,'cast count')
    require(not any('null' in s for s in lines if s.startswith('[SHOT] s')),'hand pose')
    for name in shots:
        path=source/'screenshots'/(name+'.png')
        with Image.open(path) as img:img.verify()
        shutil.copyfile(path,dst/path.name)
    for group in ['idle','single','close','repeat']:
        shutil.copyfile(source/(group+'.csv'),dst/(group+'.csv'))
    print(mode,hits[1],hits[2],hits[3],log.count('GL_INVALID'),[s for s in lines if s.startswith('[MEAN]')])
    for k in ('fps','entities','particles'):
        x=list(map(int,re.findall(k+r'=(\d+)', '\n'.join(lines))))
        print(k,min(x),max(x))
html=['''<!doctype html><html lang="zh-CN"><meta charset="utf-8"><title>天坠 · 炼狱之星</title>
<style>body{background:#14131a;color:#f8ecdc;font:16px/1.65 system-ui;max-width:1550px;margin:4vw auto;padding:0 3vw}section{display:grid;grid-template-columns:1fr 1fr;gap:12px}img{display:block;width:100%}figure{margin:0}a,h2{color:#ffa366}h1{font-size:36px}small{letter-spacing:3px;color:#dfa782}</style>
<small>MALGA / 06</small><h1>天坠 · 炼狱之星</h1><p>Forge 47.4.10　·　无光影实机　·　点击查看原图。不同机位来自独立施法。</p>
<a href="server.txt">专服检查</a> · <a href="g1_fancy.txt">高品质记录</a> · <a href="g2_fabulous.txt">极佳记录</a>''']
for k,title in shots.items():
    html.append(f'<h2>{title}</h2><section>')
    for mode,label in modes.items():
        src=f'{mode}/{k}.png'
        html.append(f'<figure>{label}<a href="{src}"><img loading="lazy" src="{src}" alt="{title}"></a></figure>')
    html.append('</section>')
(D/'index.html').write_text('\n'.join(html),encoding='utf8')
(D/'sha256.json').write_text(json.dumps({p.relative_to(D).as_posix():digest(p.read_bytes()) for p in D.rglob('*') if p.is_file() and p.name!='sha256.json'},indent=2))
shutil.copyfile(jar,P/'releases'/jar.name)
