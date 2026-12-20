"""Validate the runtime rig contract and material tile bounds."""
import json
from pathlib import Path
from PIL import Image
base=Path(__file__).resolve().parents[1]/'src/main/resources/assets/lumenstaff'
data=json.loads((base/'geo/dawn.geo.json').read_text())['minecraft:geometry'][0]
bones={b['name']:b for b in data['bones']}
assert len(bones)==len(data['bones'])==26
for i in range(10):
    b=bones[f'link{i}']
    assert 'parent' not in b and b['pivot']==[0,0,i*16]
for side in (-1,1):
    parent='link2'
    for i in range(3):
        name=f'wing{i}_{side}'
        assert bones[name]['parent']==parent
        parent=name
    for leg in (2,4):
        assert bones[f'foot{leg}_{side}']['parent']==f'leg{leg}_{side}'
assert bones['jaw']['parent']=='head' and bones['head']['parent']=='link0'
with Image.open(base/'textures/entity/dawn.png') as atlas:
    assert atlas.size==(512,512)
    count=0
    for b in bones.values():
        for c in b['cubes']:
            w,h,d=c['size']
            u,v=c['uv']
            assert min(w,h,d)>0 and (w+d)*2<128 and h+d<128
            assert u%128==v%128==0 and 0<=u<512 and 0<=v<512
            alpha=atlas.getpixel((u,v))[3]
            assert 0<alpha<255 if (u,v)==(0,256) else alpha==255
            count+=1
    print(f'Validated {len(bones)} bones and {count} cubes')

