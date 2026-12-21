from pathlib import Path
import zipfile, json, glob, io, struct
jar=next(Path('build/libs').glob('excalibur-1.3.0.jar'))
base='assets/excalibur/'
with zipfile.ZipFile(jar) as z:
    files=set(z.namelist())
    assert z.testzip() is None
    assert not any(n.startswith(('assets/minecraft/','data/minecraft/','yesman/')) or 'WorldChecks' in n or 'Probe.class' in n for n in files)
    assert 'pvp/excalibur/client/ExcaliburFx.class' in files
    assert base+'textures/item/excalibur.png' not in files
    for name,parts in [('item/excalibur',55),('effect/avalon_scabbard',24)]:
        obj=json.loads(z.read(base+'models/'+name+'.json'))
        assert len(obj['elements'])==parts
        if parts==55: assert len(obj['display'])==8
    for folder,count,size in [('gui',3,32),('item',1,128),('effect',20,256)]:
        png=[n for n in files if n.startswith(base+'textures/'+folder+'/') and n.endswith('.png')]
        assert len(png)==count
        assert all(struct.unpack('>II',z.read(n)[16:24])==(size,size) for n in png)
    assert sum(n.startswith(base+'animmodels/') and n.endswith('.json') for n in files)==4
    assert all(k not in z.read('pvp/excalibur/Magic.class') for k in (b'DustParticleOptions',b'sendParticles'))
    print('PASS: 55/24 elements, 8 displays, 3 HUD, 1 atlas, 20 effects, 4 animations, renderer and namespace')

# Optional installed baseline with the same spell protocol.
import sys
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as before, zipfile.ZipFile(jar) as after:
        changed={n for n in set(before.namelist()) | set(after.namelist())
                 if n not in before.NameToInfo or n not in after.NameToInfo or before.read(n)!=after.read(n)}
        unexpected={n for n in changed if n!='META-INF/mods.toml' and not n.startswith('pvp/excalibur/client/')}
        assert not unexpected, sorted(unexpected)
        print('Changed entries:', sorted(changed))
