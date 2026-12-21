"""Validate production archive against the authored files and CC0 credit list."""
import json,zipfile,subprocess,re
from pathlib import Path
jar=Path('build/libs/banquet67-2.1.0.jar')
z=zipfile.ZipFile(jar)
assert z.testzip() is None
root='assets/banquet67/'
assert b'version="2.1.0"' in z.read('META-INF/mods.toml')
assert not any('Probe.class' in f for f in z.namelist())
for n in z.namelist():
 if not n.startswith(root) or n.endswith('/'):continue
 assert z.read(n)==(Path('src/main/resources')/n).read_bytes(),n
 if n.endswith('.json'):json.loads(z.read(n))
defs=json.loads(z.read(root+'sounds.json'))
assert len(defs)==21
credits=z.read('BANQUET-AUDIO.md').decode()
assert 'CC0 1.0' in credits
for name,d in defs.items():
 assert name+'.ogg' in credits
 assert d['sounds']==['banquet67:'+name]
 for lang in ('zh_cn','en_us'):
  assert d['subtitle'] in json.loads(z.read(root+'lang/'+lang+'.json'))
 data=z.read(root+'sounds/'+name+'.ogg')
 assert data.startswith(b'OggS') and b'vorbis' in data
 pcm=subprocess.check_output(['ffmpeg','-v','error','-xerror','-i','pipe:0','-f','s16le','pipe:1'],input=data)
 assert len(pcm)>1000 and len(set(pcm))>80
assert len([n for n in z.namelist() if n.endswith('.ogg')])==21
for tex in ('plate','hall','edge','veins','burst'):
 assert z.read(root+'textures/gui/'+tex+'.png').startswith(b'\x89PNG')
print('Archive, resource consistency, 21 decoded OGGs, CC0 credits, HUD and stage atlas OK')

