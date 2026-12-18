from pathlib import Path
from PIL import Image
from io import BytesIO
import zipfile,json
base=Path(__file__).resolve().parent
res=base/'src/main/resources'
with zipfile.ZipFile(base/'build/libs/arcanegrapple-1.0.1.jar') as z:
    assert z.testzip() is None
    for p in res.rglob('*'):
        if not p.is_file():continue
        b=z.read(p.relative_to(res).as_posix())
        assert b==p.read_bytes(),p
        if p.suffix in ['.json','.mcmeta']:json.loads(b)
        if p.suffix=='.png':
            im=Image.open(BytesIO(b))
            n=32 if p.stem=='grapple_icon' else 64
            assert im.size==(n,n)
            im.verify()
    for f in z.namelist():
        if not f.endswith('.class'):continue
        b=z.read(f)
        assert int.from_bytes(b[6:8],'big')==61
        if '/client/' not in f:
            for bad in (b'net/minecraft/client/',b'net/minecraftforge/client/',b'arcane/client/',b'com/mojang/blaze3d/'):
                assert bad not in b,(f,bad)
    for f in (base/'src/main/java').rglob('*.java'):
        assert f.relative_to(base/'src/main/java').with_suffix('.class').as_posix() in z.namelist()
    root='assets/arcanegrapple/'
    for name in ('grapple','grapple_deployed'):
        item=json.loads(z.read(root+'models/item/'+name+'.json'))
        assert item['loader']=='forge:separate_transforms'
        model=json.loads(z.read(root+'models/'+item['base']['parent'].split(':')[1]+'.json'))
        assert root+'textures/'+model['textures']['steel'].split(':')[1]+'.png' in z.namelist()
        for part in model['elements']:
            assert all(-16<=a<b<=32 for a,b in zip(part['from'],part['to']))
    assert set(json.loads(z.read(root+'lang/en_us.json')))==set(json.loads(z.read(root+'lang/zh_cn.json')))
    print('PASS: archive, Java 17, side isolation, image dimensions, model links, locale keys.')