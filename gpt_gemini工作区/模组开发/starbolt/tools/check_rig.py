"""Validate the deployed mod, including generated groups, mixin metadata and particle frames."""
from pathlib import Path
import json,zipfile,io
from PIL import Image
base=Path(__file__).resolve().parents[1]
installed=base.parents[2]/'mods/starbolt-1.0.0.jar'
assert installed.read_bytes()==(base/'build/libs'/installed.name).read_bytes()
z=zipfile.ZipFile(installed)
assert not z.testzip()
assert not any('Probe' in f for f in z.namelist())
assert b'MixinConfigs: starbolt.mixins.json' in z.read('META-INF/MANIFEST.MF')
for c in json.loads(z.read('starbolt.mixins.json'))['client']:
    assert z.read('pvp/starbolt/client/mixin/'+c+'.class')
for c in ('Motion','Rig','Rig$Assets','EpicBridge','Stardust','StarboltDraw','StarboltVfxRenderer','StarboltArrowRenderer'):
    assert z.read('pvp/starbolt/client/'+c+'.class')
for suffix in ('','_overdrive'):
    ids='frame core sled bolt root0 root1 tip0 tip1 line0 line1 vent0 vent1 rail0 rail1 pip0 pip1 pip2 pip3 pip4 pip5'.split()
    group=[json.loads(z.read('assets/starbolt/models/rig/'+k+suffix+'.json')) for k in ids]
    assert sum(len(g['elements']) for g in group)==65
    assert all(g['textures']['body']=='starbolt:item/starbolt_crossbow'+suffix for g in group)
for name in ['plume','halo']+['nova'+str(i) for i in range(6)]:
    im=Image.open(io.BytesIO(z.read('assets/starbolt/textures/effect/'+name+'.png')))
    assert im.size==(256,256) and im.mode=='RGBA' and im.getchannel('A').getextrema()[1]>100
print('Rig, mixins, production classes and FX frames verified. No test driver.')
