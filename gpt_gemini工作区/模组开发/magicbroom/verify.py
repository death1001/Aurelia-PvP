import json,zipfile,io
from pathlib import Path
from PIL import Image
root=Path(__file__).resolve().parent
res=root/'src/main/resources'
with zipfile.ZipFile(root/'build/libs/magicbroom-1.0.0.jar') as z:
    assert z.testzip() is None
    for f in res.rglob('*'):
        if not f.is_file():continue
        path=f.relative_to(res).as_posix()
        data=z.read(path)
        assert data==f.read_bytes(),path
        if f.suffix in ['.json','.mcmeta']:json.loads(data)
        if f.suffix=='.png':
            img=Image.open(io.BytesIO(data))
            n=32 if 'icon' in f.name else 64
            assert img.size==(n,n)
            img.verify()
    for name in z.namelist():
        if not name.endswith('.class'):continue
        code=z.read(name)
        assert int.from_bytes(code[6:8],'big')==61
        assert 'FlightTest' not in name
        if '/client/' not in name:
            for key in [b'net/minecraft/client/',b'net/minecraftforge/client/',b'starbroom/client/',b'org/lwjgl/',b'com/mojang/blaze3d/']:
                assert key not in code,(name,key)
    for f in (root/'src/main/java').rglob('*.java'):
        assert f.relative_to(root/'src/main/java').with_suffix('.class').as_posix() in z.namelist()
    print('PASS: JAR, resources, Java 17 and common-side references.')