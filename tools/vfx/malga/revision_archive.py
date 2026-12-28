"""Preserve selected shots in project, checksum the small QA set before deduplication."""
from pathlib import Path
import hashlib,zipfile,json,sys
T=Path(__file__).resolve().parents[1]
W=T/'.work/malga/final7'
D=T.parents[1]/'gpt_gemini工作区/模组开发/malga/previews/revision'
shots=[p for name in ('client','eight','gate') for p in (W/name).glob('g*/screenshots/*.png')]
assert 16<=len(shots)<=32
h=lambda data:hashlib.sha256(data).hexdigest()
manifest={}
with zipfile.ZipFile(W/'revision.zip','x') as z:
    for p in shots:
        key=p.relative_to(W).as_posix()
        data=p.read_bytes()
        z.writestr(key,data)
        manifest[key]=h(data)
        if key.startswith('gate/') and p.stem in ('s0_11','s0_36','s0_87','s0_93','s5_15','s2_68','clean'):
            dest=D/p.parents[1].name/p.name
            dest.write_bytes(data)
            assert h(dest.read_bytes())==manifest[key]
with zipfile.ZipFile(W/'revision.zip') as z:
    assert all(h(z.read(k))==v for k,v in manifest.items())
(W/'revision.json').write_text(json.dumps(manifest,indent=2))
print('archived',len(manifest),'selected',len(list(D.glob('g*/*.png'))))
