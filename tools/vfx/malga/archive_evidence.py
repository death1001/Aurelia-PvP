"""Copy existing Malga evidence only. Never modify source files."""
from pathlib import Path
import datetime,zipfile,json,hashlib,sys
T=Path(__file__).resolve().parents[1]
root=T.parents[1]
work=T/'.work/malga'
project=root/'gpt_gemini工作区/模组开发/malga'
paths=sorted({p for base in [work,project/'previews'] for p in base.rglob('*') if p.suffix.lower() in ('.png','.jpg','.jpeg','.webp') and ('screenshots' in p.parts or 'previews' in p.parts) and not 'star' in p.parts})
prefix='Malga-before-star-'
if '--star' in sys.argv:
    prefix='Malga-star-0.6-'
    base=work/'star'
    paths=sorted(p for run in ['gate','run2'] for p in (base/run).rglob('*') if p.is_file() and p.suffix in ('.png','.log','.csv'))
    paths+=sorted(base.glob('*.log'))
    for mode in ['g1_fancy','g2_fabulous']:
        shots=base/'gate'/mode/'screenshots'
        assert len(list(shots.glob('*.png')))==23
        kept=list((project/'previews/star'/mode).glob('*.png'))
        assert len(kept)==15 and all(f.read_bytes()==(shots/f.name).read_bytes() for f in kept)
    print('png',sum(p.suffix=='.png' for p in paths))
dest=Path(root.anchor)/'Aurelia-Backups'/(prefix+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
dest.mkdir(parents=True,exist_ok=False)
manifest={}
archive=dest/'evidence.zip'
print(dest,flush=True)
with zipfile.ZipFile(archive,'x',allowZip64=True) as z:
    for p in paths:
        name=p.relative_to(root).as_posix()
        data=p.read_bytes()
        z.writestr(name,data)
        manifest[name]=hashlib.sha256(data).hexdigest()
with zipfile.ZipFile(archive) as z:
    assert set(z.namelist())==set(manifest)
    for name,h in manifest.items(): assert hashlib.sha256(z.read(name)).hexdigest()==h
(dest/'sha256.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf8')
print('verified',len(paths),archive.stat().st_size,'bytes',len(set(manifest.values())),'unique')
