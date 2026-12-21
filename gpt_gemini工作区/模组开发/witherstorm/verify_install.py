"""Offline verification after building classskills, witherstorm and pvploot."""
from pathlib import Path
from zipfile import ZipFile
from io import BytesIO
import json
from PIL import Image

here=Path(__file__).resolve().parent
game=here.parents[2]
key='witherstorm:wither_storm_morpher'
entry=dict(item=key,weight=3,minCount=1,maxCount=1)
pool=json.loads((game/'config/pvploot/pools/legendary.json').read_text('utf-8-sig'))
assert [e for e in pool['entries'] if e['item']==key]==[entry]
import sys
for name in (sys.argv[1:] or ('classskills','witherstorm','pvploot')):
    project=here.parent/name
    path=game/'mods'/f'{name}-1.0.0.jar'
    assert path.read_bytes()==(project/'build/libs'/path.name).read_bytes()
    with ZipFile(path) as jar:
        assert jar.testzip() is None
        names=set(jar.namelist())
        root=project/'build/classes/java/main'
        classes={p.relative_to(root).as_posix() for p in root.rglob('*.class')}
        assert classes and classes<=names, classes-names
        root=project/'src/main/resources'
        resources={p.relative_to(root).as_posix() for p in root.rglob('*') if p.is_file()}
        assert resources<=names, resources-names
        for n in names:
            if n.endswith(('.json','.mcmeta')): json.loads(jar.read(n).decode('utf-8-sig'))
        print(name,len(classes),'classes,',len(resources),'resources, JAR/JSON OK')
        if name=='pvploot':
            assert key.encode() in jar.read('pvp/pvploot/LootPoolManager.class')
        if name!='witherstorm': continue
        assert b'MixinConfigs: witherstorm.mixins.json' in jar.read('META-INF/MANIFEST.MF')
        for cls in json.loads(jar.read('witherstorm.mixins.json'))['mixins']:
            assert f'pvp/witherstorm/mixin/{cls}.class' in classes
        base='assets/witherstorm/'
        events=json.loads(jar.read(base+'sounds.json'))
        assert set(events)=={'awaken','vortex','aim','fire','rock','rend','collapse'}
        assert len(events['fire']['sounds'])==4
        for event in events.values():
            for sound in event['sounds']:
                data=jar.read(base+'sounds/'+sound.split(':')[1]+'.ogg')
                assert data.startswith(b'OggS') and b'vorbis' in data
        for icon in ('gravity','bomb','storm'):
            assert base+'textures/gui/'+icon+'.png' in names
        for n in resources:
            if n.endswith('.png'):
                im=Image.open(BytesIO(jar.read(n)))
                assert im.size==((2048,2048) if '/vfx/' in n else (64,32) if '/armor/' in n else (64,64) if "/gui/" in n else (16,16))
                assert im.getchannel('A').getextrema()==(0,255)
                im.load()
        for part in ('helmet','chestplate','leggings','boots','morpher'):
            item='wither_storm_'+part
            model=json.loads(jar.read(base+'models/item/'+item+'.json'))
            assert model['textures']['layer0']=='witherstorm:item/'+item
            assert base+'textures/item/'+item+'.png' in names
            for lang in ('zh_cn','en_us'):
                assert json.loads(jar.read(base+'lang/'+lang+'.json'))['item.witherstorm.'+item]
        for layer in (1,2):
            assert base+f'textures/models/armor/wither_storm_layer_{layer}.png' in names
        assert base+'textures/vfx/wither_storm.png' in names
print('Installation verified')
