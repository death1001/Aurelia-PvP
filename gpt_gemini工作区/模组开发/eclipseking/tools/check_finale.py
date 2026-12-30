from pathlib import Path
import zipfile,json,hashlib,re
m=Path(__file__).resolve().parents[1]
r=m.parents[2]
q=r/'tools/vfx/.work/eclipseking/solarV'
old=next(p/'eclipseking-1.0.6.jar' for p in [r/'mods',r/'backups/eclipseking-solarV'] if (p/'eclipseking-1.0.6.jar').exists())
new=next(p/'eclipseking-1.0.7.jar' for p in [m/'build/libs',r/'mods'] if (p/'eclipseking-1.0.7.jar').exists())
sha=lambda b:hashlib.sha256(b).hexdigest()
assert sha(old.read_bytes())=='17c29613795089b0b8ce936bb0a085592e704d2675c7a6680b579b13db41bdcf'
def read(p):
 with zipfile.ZipFile(p) as z:
  assert not z.testzip() and len(set(z.namelist()))==len(z.namelist())
  return {n:sha(z.read(n)) for n in z.namelist() if not n.endswith('/')}
a,b=map(read,[old,new])
assert b.keys()-a.keys()=={'assets/eclipseking/sounds/vortex_breath.ogg','pvp/eclipseking/client/CourtAudio.class','pvp/eclipseking/client/CourtAudio$Native.class'}
assert not a.keys()-b.keys()
assert b['assets/eclipseking/sounds/vortex_breath.ogg']==sha((m/'src/main/resources/assets/eclipseking/sounds/vortex_breath.ogg').read_bytes())
changed=[n for n in a if a[n]!=b[n]]
print([n for n in changed if not n.endswith('.ogg')])
assert not any(re.search('witness|gametest|^test/|probe|checks|tribunal.nbt',n,re.I) for n in b)
assert sum(n.endswith('.ogg') for n in changed)==39
for n in changed:
 assert n.endswith(('.ogg','zh_cn.json','mods.toml','KingSounds.class','RoyalSkills.class','RoyalBolt.class','RegaliaArt.class','RoyalVisuals.class','sounds.json')),n
 if n.endswith('.ogg'):assert b[n]==sha((m/'src/main/resources'/n).read_bytes())
manifest=q/'entries.json'
if manifest.exists():assert json.loads(manifest.read_text())==b
else:manifest.write_text(json.dumps(b,indent=2))
print('PASS',len(b),sum(n.endswith('.class') for n in b),sha(new.read_bytes()))
