"""Validate the reobfuscated release against current sources and a reviewed showcase."""
from pathlib import Path
import hashlib,json,re,sys,zipfile
root=Path(__file__).resolve().parents[3]
module=root/'gpt_gemini工作区/模组开发/white_night'
src=module/'src/main'
output=root/'tools/vfx/.work/white_night'
def digest(data):return hashlib.sha256(data).hexdigest()
jar=module/'build/libs/white_night-2.0.0.jar'
with zipfile.ZipFile(jar) as z:
    assert z.testzip() is None
    names=z.namelist()
    assert len(set(names))==len(names)
    classes=[p for p in names if p.endswith('.class')]
    assert all('showcase' not in p.lower() and 'test' not in p.lower() and 'RuleChecks' not in p for p in names)
    for cls in classes:
        source=cls.split('$')[0].removesuffix('.class')+'.java'
        assert (src/'java'/source).is_file(),source
        assert b'whitenight.vfx.capture' not in z.read(cls)
    assert 'pvp/whitenight/entity/KnightArena.class' in classes
    assert 'pvp/whitenight/client/WhiteNightClientVfx$Scene.class' in classes
    for res in (src/'resources').rglob('*'):
        if res.is_file():assert z.read(res.relative_to(src/'resources').as_posix())==res.read_bytes(),res
    for key in ['wake','flare','corona']:
        assert z.read('assets/white_night/effeks/'+key+'.efkefc')[:4]==b'EFKE'
    anim=json.loads(z.read('assets/white_night/animations/vesper_cantor.animation.json'))['animations']
    code=(src/'java/pvp/whitenight/entity/VesperAnimationState.java').read_text('utf8')
    clips=re.findall(r'"(animation\.vesper_cantor\.[a-z0-9_]+)",\s*(\d+),\s*(?:true|false),',code)
    assert len(clips)==23,len(clips)
    for key,ticks in clips:
        assert abs(anim[key]['animation_length']*20-int(ticks))<.001,key
    with zipfile.ZipFile(output/'reviewed.jar') as qa:
        assert set(classes)=={k for k in qa.namelist() if k.endswith('.class') and 'WhiteNightVfxShowcase' not in k}
        for key in classes:
            assert qa.read(key)==z.read(key),key
        for key in names:
            if key.startswith('assets/') and not key.endswith('/'):assert qa.read(key)==z.read(key),key
    print(len(classes),'production classes match reviewed client, zero test classes;',len(clips),'body clips')
    manifest={p:digest(z.read(p)) for p in names if not p.endswith('/')}
manifest[jar.name]=digest(jar.read_bytes())
(output/'release.json').write_text(json.dumps(manifest,indent=2),encoding='utf8')
print(jar.name,manifest[jar.name])
