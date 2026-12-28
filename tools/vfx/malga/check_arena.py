"""Check production bytecode, test evidence and timings. Generate the local review sheet."""
import hashlib,json,re,shutil,sys,zipfile
from pathlib import Path
T=Path(__file__).resolve().parents[1]
M=T.parents[1]/'gpt_gemini工作区/模组开发/malga'
C=T/'.work/malga/combat'
P=M/'previews/arena'
P.mkdir(exist_ok=True,parents=True)
jar=M/'build/libs/malga-0.5.0.jar'
with zipfile.ZipFile(jar) as prod, zipfile.ZipFile(C/'malga-0.5.0-combatqa.jar') as qa:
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
    assert len(entries)==8
    assert motion['eight_pillars']['events']==[32,56,80,104]
    assert motion['phase2_transition']['events']==[24,40]
    for name,duration,hit,slot in entries:
        mark=motion[name]
        assert int(duration)==mark['duration'] and int(hit) in mark['events']
    sounds=json.loads(prod.read(prefix+'sounds.json'))
    assert len(sounds)==7
    for key in sounds:
        assert prod.read(prefix+'sounds/'+key+'.ogg').startswith(b'OggS')
    print('production',len(classes),'classes, matching QA, only driver removed',hashlib.sha256(jar.read_bytes()).hexdigest())
if '--jar' in sys.argv:sys.exit()
tests=(C/'tests5.log').read_text(errors='replace')
assert 'tests passed' in tests and 'BUILD SUCCESSFUL' in tests
(P/'server.txt').write_text('\n'.join(s for s in tests.splitlines() if s.startswith('[MALGA PASS]') or 'tests passed' in s or 'BUILD SUCCESSFUL' in s),encoding='utf8')
html=['''<!doctype html><html lang="zh-CN"><meta charset="utf-8"><title>玛尔迦 · 六技实机</title><style>
body{margin:4vw auto;max-width:1360px;background:#151319;color:#faf2df;font:16px/1.7 system-ui;padding:0 3vw}h2,a{color:#efaa61}section{display:grid;grid-template-columns:repeat(2,1fr);gap:12px}img{display:block;width:100%;margin-top:8px}h1{font-size:34px}figure{margin:0}p{color:#cebfa8}</style>
<h1>灰烬大公 · 玛尔迦</h1><p>Forge 47.4.10　/　无光影　/　第五批战斗截图　·　点击原图放大。前五技观察机位与生存视角之后，附八柱与过载近景。命中帧指技能判定后的画面，观察机位使用不可见的模拟目标。</p>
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
            data=[s for s in log.splitlines() if re.match(r'^\[(SHOT|RESULT|PERF|COMBAT|DODGE|ARENA|FIFTH|BENCH|TRACK|WARD)\]',s) or 'GL_INVALID' in s]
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
series={'pillars_10':'点火','pillars_25':'八区预警','pillars_36':'第一波','pillars_60':'第二波','pillars_84':'第三波','pillars_108':'第四波','pillars_126':'熄炉','phase_14':'跪撑','phase_25':'过载','phase_36':'起身','hot':'灰烬之怒','return_60':'重新追踪 · 第二波','return_84':'重新追踪 · 第三波','return_108':'重新追踪 · 第四波','return_126':'二阶段熄炉','ground_50':'生存视角 · 安全区','ground_74':'生存视角 · 危险区','ground_84':'生存视角 · 喷发'}
for mode in ['g1_fancy','g2_fabulous']:
    log=(P/(mode+'.txt')).read_text(encoding='utf8')
    assert '[WARD] dodge=true' in log
    hits=re.findall(r'\[WARD\] wave=(\d) danger=(\w+) hp=([\d.]+)',log)
    assert len(hits)==4 and hits[0][1:]==('true','20.0') and hits[1][1:]==('false','20.0'),hits
    assert all(danger=='true' and float(hp)<20 for _,danger,hp in hits[2:])
    uid=re.search(r'\[FIFTH\] pillars_36 id=(\d+)',log).group(1)
    assert log.count('[TRACK] '+uid+' tick=')>=2
    assert re.search(r'return_\d+ id='+uid+r' age=\d+ phase=2',log)
    for timing in ['idle','waves']:
        shutil.copyfile(C/sys.argv[1]/mode/(timing+'.csv'),P/mode/(timing+'.csv'))
for name,title in series.items():
    html.append(f'<h2>{title}</h2><section>')
    for mode,label in [('g1_fancy','高品质'),('g2_fabulous','极佳')]:
        path=C/sys.argv[1]/mode/'screenshots'/(name+'.png')
        shutil.copyfile(path,P/mode/path.name)
        html.append(f'<figure>{label}<a href="{mode}/{path.name}"><img alt="{title}" src="{mode}/{path.name}"></a></figure>')
    html.append('</section>')
(P/'index.html').write_text('\n'.join(html),encoding='utf8')
