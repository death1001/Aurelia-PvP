"""Compare the clean release with the JAR exercised in the isolated client."""
from pathlib import Path
from zipfile import ZipFile
import argparse, hashlib, json, re
root=Path(__file__).resolve().parents[3]
parser=argparse.ArgumentParser()
parser.add_argument('directory',type=Path)
args=parser.parse_args()
d=args.directory
jar=root/'gpt_gemini工作区/模组开发/crescentbow/build/libs/crescentbow-3.0.0.jar'
qa=root/'tools/vfx/.work/vfx_client/mods'/jar.name
def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()
report={'release':digest(jar),'showcase':digest(qa)}
with ZipFile(jar) as clean, ZipFile(qa) as show:
    files=set(clean.namelist())
    assert not any(re.search(r'Showcase|BowChecks|MeshChecks|/test/',n) for n in files)
    assert 'pvp/crescentbow/BowShowcase.class' in show.namelist()
    prefix='assets/crescentbow/'
    assert prefix+'CREDITS.md' in files
    sounds=json.loads(clean.read(prefix+'sounds.json'))
    assert len(sounds)==12
    for key in sounds:
        assert clean.read(prefix+'sounds/'+key+'.ogg').startswith(b'OggS')
    expected={Path(n).stem for n in files if n.endswith('.efkefc')}
    assert len(expected)==7
    for name in set(show.namelist())|files:
        if name.endswith('/') or 'Showcase' in name or name=='META-INF/MANIFEST.MF':continue
        assert clean.read(name)==show.read(name),name
    report['resources']={n:hashlib.sha256(clean.read(n)).hexdigest() for n in sorted(files) if n.startswith(prefix) and not n.endswith('/')}
for mode,quality in [('g1_fancy','fancy'),('g2_fabulous','fabulous')]:
    log=(d/mode/'client_launch.log').read_text(encoding='utf8',errors='replace')
    captured=re.findall(r'Bow capture (\S+.png) '+quality,log)
    assert len(set(captured))==19,(mode,captured)
    if quality=='fancy':assert all('Loaded effek crescentbow:'+name in log for name in expected)
    else:assert 'Loaded effek crescentbow:' not in log
    report[mode]={n:digest(d/mode/'screenshots'/n) for n in captured}
(d/'sha256.json').write_text(json.dumps(report,indent=2))
print('PASS: 38 captures, both graphics modes, 7 effects, 12 clips, identical production files and zero test classes.')
