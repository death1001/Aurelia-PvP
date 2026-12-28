from pathlib import Path
import re,sys,json,zipfile,hashlib,statistics,shutil
T=Path(__file__).resolve().parents[1]
P=T.parents[1]/'gpt_gemini工作区/模组开发/malga'
W=T/'.work/malga'
D=P/'previews/batch7'
D.mkdir(exist_ok=True)
S=W/sys.argv[1]
log=(S/'server.log').read_text(errors='replace')
assert 'BUILD SUCCESSFUL' in log and 'natural seven skills' in log and 'all gone cleanup' in log
(D/'server.txt').write_text('\n'.join(l for l in log.splitlines() if re.search('SOAK|FLOW|MALGA PASS|tests passed|BUILD SUCCESSFUL',l)))
print(log.count('MALGA PASS'))
qa=W/'batch7/malga-0.7.0-starqa.jar'
jar=P/'build/libs/malga-0.7.0.jar'
with zipfile.ZipFile(jar) as a,zipfile.ZipFile(qa) as b:
    assert set(b.namelist())-set(a.namelist())=={'pvp/malga/StarShowcase.class'}
    for n in a.namelist():
        assert not re.search('Showcase|CombatChecks|gameteststructures|Tester',n)
        if n.endswith('.class') or n.startswith('assets/'):assert a.read(n)==b.read(n)
    print(hashlib.sha256(jar.read_bytes()).hexdigest())
for name in sys.argv[2:]:
    f=W/'batch7'/name
    d=D/f.name
    d.mkdir(exist_ok=True)
    report=json.loads((f/'disk_postflight.json').read_text())
    assert report['client_rc']==0 and report['ownership_marker_removed'] and not report['cleanup_error']
    log=(f/'client_launch.log').read_text(errors='replace')
    assert '[DODGE] true' in log and '[HIT] 1 covered=false hp=20.0' in log
    assert '[STAMINA] after=11.0' in log and '[TPS]' in log and log.count('cast=REST party=0')==27 and '[AUDIT] mask=255' in log and '[HIT] 3 covered=true hp=15.1' in log and '[HIT] 2 covered=false hp=6.0' in log
    lines=[l for l in log.splitlines() if re.match(r'^\[(AUDIT|TPS|LONG|SHOT|TRACK|HIT|DODGE|STAMINA|READ|REMOVED|STAR|MEAN)\]',l) or 'GL_INVALID' in l]
    (d/'events.txt').write_text('\n'.join(lines))
    print(name,[l for l in lines if l.startswith(('[LONG]','[READ]','[TPS]'))][:20])
    for group in ['idle','single','close','repeat']:
        p=f/(group+'.csv')
        x=[float(l) for l in p.read_text().splitlines()[1:]]
        q=statistics.quantiles(x,n=100,method='inclusive')
        print(group,len(x),*(round(v,2) for v in (1000/statistics.mean(x),q[94],q[98],max(x))),sum(v>33 for v in x))
        shutil.copyfile(p,d/p.name)
    for k in ['s0_11','s0_36','s0_87','s0_93','s2_68','s5_15','cancel','clean']:
        p=f/'screenshots'/(k+'.png')
        assert p.stat().st_size>1000
    shutil.copyfile(f/'disk_postflight.json',d/'disk_postflight.json')
if len(sys.argv)==4:shutil.copyfile(jar,P/'releases'/jar.name)

