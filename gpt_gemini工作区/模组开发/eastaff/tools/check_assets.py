"""Check the release JAR itself, not just source files. Python standard library only."""
import hashlib,json,pathlib,struct,sys,zipfile
root=pathlib.Path(__file__).resolve().parents[1]
jar=pathlib.Path(sys.argv[1]) if len(sys.argv)>1 else root/'build/libs/eastaff-1.0.0.jar'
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
    assert [v['predicate']['eastaff:phase'] for v in model['overrides']]==[.1,.2]
    for f in ['ea','ea_phase1','ea_phase2']:
        m=obj('models/item/'+f+'.json')
        assert len(m['elements'])>=3 and m['textures']['skin']=='eastaff:item/ea_atlas'
    textures={'item/ea_atlas':32,'gui/rift':32,'gui/chain':32,'gui/crown':32}
    textures.update({'effect/'+s:64 for s in ['rift','chain','gate','blade','warning']})
    for k,dim in textures.items():
        data=z.read(P+'textures/'+k+'.png');assert data.startswith(b'\x89PNG') and struct.unpack('>II',data[16:24])==(dim,dim)
    for key,entry in obj('sounds.json').items():
        assert entry['subtitle'] in obj('lang/zh_cn.json') and entry['subtitle'] in obj('lang/en_us.json')
        assert z.read(P+'sounds/'+key+'.ogg').startswith(b'OggS')
    print('EA ASSET PASS: 3 models, 9 PNGs, 4 OGGs, languages, tag, class, manifest, CRC; no GameTest fixtures.')
print(hashlib.sha256(jar.read_bytes()).hexdigest(),jar.name)
