"""Check the release JAR itself, not just source files. Python standard library only."""
import hashlib,json,pathlib,struct,sys,zipfile
root=pathlib.Path(__file__).resolve().parents[1]
jar=pathlib.Path(sys.argv[1]) if len(sys.argv)>1 else root/'build/libs/eastaff-2.0.1.jar'
P='assets/eastaff/'
with zipfile.ZipFile(jar) as z:
    files=set(z.namelist());assert z.testzip() is None
    def obj(local):return json.loads(z.read(P+local))
    assert 'eastaff:ea' in json.loads(z.read('data/pvp_skills/tags/items/staves.json'))['values']
    assert 'META-INF/mods.toml' in files and 'pvp/eastaff/Magic.class' in files
    assert not any('WorldChecks' in f or 'TickProbe' in f or 'structures/empty.nbt' in f for f in files)
    for f in files:
        if f.endswith(('.json','.mcmeta')):json.loads(z.read(f))
    model=obj('models/item/ea.json')
    assert model['parent']=='builtin/entity'
    assert 'pvp/eastaff/client/Relic.class' in files
    assert not any('TestScene' in f for f in files)
    assert json.loads(z.read('data/eastaff/capabilities/weapons/ea.json'))['type']=='epicfight:longsword'
    assert obj('item_skins/ea.json')['trail']['lifetime']>0
    for name,length in [('rift',1.6),('chains',1.8),('crown',3)]:
        tracks=obj('animmodels/animations/'+name+'.json')['animation']
        assert {'Root','Torso','Chest','Hand_L','Hand_R','Arm_R','Arm_L','Tool_R'} <= {x['name'] for x in tracks}
        for track in tracks:
            times=track['time']
            assert times==sorted(set(times)) and times[0]==0 and times[-1]==length
            assert len(times)==len(track['transform']) and all(len(x)==16 for x in track['transform'])
    assert struct.unpack('>II',z.read(P+'textures/item/engraving.png')[16:24])==(128,64)
    assert P+'textures/effect/ivory.png' in files
    textures={'item/ea_atlas':32,'gui/rift':32,'gui/chain':32,'gui/crown':32}
    textures.update({'effect/'+s:64 for s in ['rift','chain','gate','blade','warning']})
    for k,dim in textures.items():
        data=z.read(P+'textures/'+k+'.png');assert data.startswith(b'\x89PNG') and struct.unpack('>II',data[16:24])==(dim,dim)
    for key,entry in obj('sounds.json').items():
        assert entry['subtitle'] in obj('lang/zh_cn.json') and entry['subtitle'] in obj('lang/en_us.json')
        for sound in entry['sounds']:
            assert z.read(P+'sounds/'+sound.split(':')[1]+'.ogg').startswith(b'OggS')
    print('EA ASSET PASS: dynamic model, 3 animations, 11 PNGs, 11 OGGs, languages, tag, class, manifest, CRC; no GameTest fixtures.')
print(hashlib.sha256(jar.read_bytes()).hexdigest(),jar.name)
