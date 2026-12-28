"""Check production bytecode, test evidence and timings. Generate the local review sheet."""
import hashlib,json,re,shutil,sys,zipfile
from pathlib import Path
T=Path(__file__).resolve().parents[1]
M=T.parents[1]/'gpt_gemini工作区/模组开发/malga'
C=T/'.work/malga/combat'
P=M/'previews/combat'
P.mkdir(exist_ok=True,parents=True)
jar=M/'build/libs/malga-0.4.0.jar'
with zipfile.ZipFile(jar) as prod, zipfile.ZipFile(C/'malga-0.4.0-combatqa.jar') as qa:
    names=prod.namelist()
    classes=[n for n in names if n.endswith('.class')]
    assert all(not any(k in n for k in ('Studio','Reel','CombatChecks','CombatShowcase','Tester')) for n in names)
    assert set(qa.namelist())-set(names)=={'pvp/malga/CombatShowcase.class'}
    assert 'pvp/malga/Duke.class' in classes
    for n in names:
        if n.endswith('.class') or n.startswith('assets/'):
            assert qa.read(n)==prod.read(n),n
    prefix='assets/malga/'
    motion=json.loads(prod.read(prefix+'motion.json'))
    arts=(M/'src/main/java/pvp/malga/Art.java').read_text(encoding='utf8')
    entries=re.findall(r'\("([a-z0-9_]+)",(\d+),(\d+),(\d)\)',arts)
    assert len(entries)==7
    for name,duration,hit,slot in entries:
        mark=motion[name]
        assert int(duration)==mark['duration'] and int(hit)==mark['events'][-1]
    sounds=json.loads(prod.read(prefix+'sounds.json'))
    assert len(sounds)==7
    for key in sounds:
        assert prod.read(prefix+'sounds/'+key+'.ogg').startswith(b'OggS')
    print('production',len(classes),'classes, matching QA, only driver removed',hashlib.sha256(jar.read_bytes()).hexdigest())
if '--jar' in sys.argv:sys.exit()
tests=(C/'tests.log').read_text(errors='replace')
assert 'tests passed' in tests and 'BUILD SUCCESSFUL' in tests
(P/'server.txt').write_text('\n'.join(s for s in tests.splitlines() if s.startswith('[MALGA PASS]') or 'tests passed' in s or 'BUILD SUCCESSFUL' in s),encoding='utf8')
html=['''<!doctype html><html lang="zh-CN"><meta charset="utf-8"><title>玛尔迦 · 五技实机</title><style>
body{margin:4vw auto;max-width:1360px;background:#151319;color:#faf2df;font:16px/1.7 system-ui;padding:0 3vw}h2,a{color:#efaa61}section{display:grid;grid-template-columns:repeat(2,1fr);gap:12px}img{display:block;width:100%;margin-top:8px}h1{font-size:34px}figure{margin:0}p{color:#cebfa8}</style>
<h1>灰烬大公 · 玛尔迦</h1><p>Forge 47.4.10　/　无光影　/　第四批战斗截图　·　点击原图放大。前七组为观察机位，末组为生存角色第一视角。命中帧指技能判定后的画面，观察机位使用不可见的模拟目标。</p>
<a href="server.txt">专服检查</a> · <a href="g1_fancy.txt">高品质记录</a> · <a href="g2_fabulous.txt">极佳记录</a>''']
for i,(key,title) in enumerate(zip(['A1','A2','A3','CHAIN','QUAKE','RUSH','BLAST','BLAST'],['焚铁横扫 · 起手','焚铁横扫 · 反扫','焚铁横扫 · 纵砸','缚罪锁链','深渊重锤','地狱行刑','熔炉爆裂','第一人称 · 熔炉爆裂'])):
    html.append(f'<h2>{title}</h2><section>')
    for mode,label in [('g1_fancy','高品质'),('g2_fabulous','极佳')]:
        src=C/sys.argv[1]/mode
        if i==0:
            log=(src/'client_launch.log').read_text(encoding='utf8',errors='replace')
            assert len(re.findall(r'^\[DODGE\] \w+ true',log,re.M))==5
            assert len(re.findall(r'^\[RESULT\] (?:8|9|10|11|12) \w+ hp=20.0 .*caught=false',log,re.M))==5
            assert '[PERF]' in log
            data=[s for s in log.splitlines() if re.match(r'^\[(SHOT|RESULT|PERF|COMBAT|DODGE)\]',s) or 'GL_INVALID' in s]
            (P/(mode+'.txt')).write_text('\n'.join(data),encoding='utf8')
            print(mode,[s for s in data if s.startswith('[PERF]')],log.count('GL_INVALID'))
            for k in ('fps','entities','particles'):
                values=list(map(int,re.findall(k+r'=(\d+)',log)))
                print(k,min(values),max(values))
        (P/mode).mkdir(exist_ok=True)
        for suffix,stage in [('warn','预警'),('hit','判定后')]:
            path=f'{i}_{key}_{suffix}.png'
            shutil.copyfile(src/'screenshots'/path,P/mode/path)
            html.append(f'<figure>{label} · {stage}<a href="{mode}/{path}"><img alt="{title}" src="{mode}/{path}"></a></figure>')
    html.append('</section>')
(P/'index.html').write_text('\n'.join(html),encoding='utf8')
