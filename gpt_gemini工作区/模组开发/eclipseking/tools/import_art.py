"""Read supplied archives as data only. No execution of embedded scripts."""
from pathlib import Path
import json,zipfile,hashlib
from PIL import Image
from io import BytesIO
base=Path(__file__).resolve().parents[1]
dest=base/'src/main/resources/assets/eclipseking'
def archive(s):
    f=Path.home()/'Downloads'/s
    z=zipfile.ZipFile(f)
    assert z.testzip() is None
    print(f.name,hashlib.sha256(f.read_bytes()).hexdigest())
    return z
def emit(path,data):
    p=dest/path
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_bytes(data if isinstance(data,bytes) else json.dumps(data,ensure_ascii=False,separators=(',',':')).encode())
king=archive('Aurelia-蚀日君王-三格变身模型-v1.2-立体狮冠.zip')
weapon=archive('Aurelia-赤衡-双月方天战戟-EpicFight-1.20.1.zip')
geo=json.loads(king.read('package/eclipse_king.geo.json'))
g=geo['minecraft:geometry'][0]
bones=g['bones']
grip=next(b for b in bones if b['name']=='halberd')
assert grip['parent']=='hand_r'
g['bones']=[b for b in bones if not b['name'].startswith('halberd')]
g['bones'].append(dict(name='red_grip',parent='hand_r',pivot=grip['pivot']))
names={b['name'] for b in g['bones']}
assert len(names)==27 and all(b.get('parent','root') in names for b in g['bones'])
assert sum(len(b.get('cubes',[])) for b in g['bones'])==463
emit('geo/eclipse_king.geo.json',geo)
for suffix in ['','_glowmask']:
    name='eclipse_king'+suffix+'.png'
    raw=king.read('package/'+name)
    im=Image.open(BytesIO(raw));im.load()
    assert im.size==(256,256) and im.mode=='RGBA'
    emit('textures/entity/'+name,raw)
for ext in ['obj','mtl','json','png','gui.png']:
    name='red_meridian'+('_' if ext=='gui.png' else '.')+ext
    path=('textures/' if ext.endswith('png') else 'models/')+'item/'+name
    raw=weapon.read('pack/assets/aurelia_art/'+path)
    if ext.endswith('png'): Image.open(BytesIO(raw)).verify()
    else: raw=raw.replace(b'aurelia_art:',b'eclipseking:')
    if ext=='json':
        path='models/item/halberd.json'
        raw=json.loads(raw)
        assert raw['base']['loader']=='forge:obj'
    if ext=='obj':
        ys=[float(line.split()[2]) for line in raw.splitlines() if line.startswith(b'v ')]
        assert max(ys)-min(ys)==3.25
    emit(path,raw)
print('Validated geometry, grip, OBJ and textures')
