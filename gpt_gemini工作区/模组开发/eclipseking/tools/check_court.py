from pathlib import Path
import hashlib,io,math,re,zipfile
from PIL import Image
module=Path(__file__).resolve().parents[1]
root=module.parents[2]
old=root/'mods/eclipseking-1.0.4.jar'
if not old.exists():old=root/'backups/eclipseking-solarIII/eclipseking-1.0.4.jar'
assert hashlib.sha256(old.read_bytes()).hexdigest().upper()=='FF9FF0DC373E32FA2E44A54409B03D9D8B3AE3CED501FF56A145464133224A13'
jar=module/'build/libs/eclipseking-1.0.5.jar'
if not jar.exists():jar=root/'mods/eclipseking-1.0.5.jar'
def read(j):
 with zipfile.ZipFile(j) as z:
  assert not z.testzip()
  return {n:z.read(n) for n in z.namelist() if not n.endswith('/')}
a,b=map(read,(old,jar))
assert not a.keys()-b.keys()
for name,data in b.items():
 assert not re.search('Witness|QA|Checks|Probe|^test/|tribunal.nbt|gametest',name,re.I)
 if a.get(name)==data:continue
 if name.endswith('.class'):
  assert Path(name).stem.split('$')[0] in 'KingSync RoyalBolt RoyalRetainer RoyalSkills Radiance RegaliaArt RetainerRenderer RoyalEffek Court'.split(),name
 elif name.endswith('.png') and name not in a:
  img=Image.open(io.BytesIO(data));img.load()
  assert img.size in ((1024,1024),(128,256))
 elif name.endswith('.mesh') and name not in a:
  rows=data.decode().splitlines()
  assert 0<len(rows)<320
  for row in rows:
   vals=list(map(float,row.split()))
   assert len(vals)==13 and vals[0] in range(4) and all(math.isfinite(x) and abs(x)<5 for x in vals)
  if 'verdict' in name:
   ys=[float(k) for row in rows for k in row.split()[2::3]]
   assert min(ys)==0 and max(ys)==4.22
 else:assert name=='META-INF/mods.toml',name
assert len({b['assets/eclipseking/textures/fx/radiance/crest_'+s+'.png'] for s in 'zxcvbr'})==6
for mesh,count in [('verdict',132),('mantle',32),('cinder',66),('falchion',70)]:
 assert len(b[f'assets/eclipseking/models/radiance/{mesh}.mesh'].splitlines())==count
assert b'14' in b['pvp/eclipseking/KingSync.class']
print('PASS' ,hashlib.sha256(jar.read_bytes()).hexdigest(),len(b),'entries',sum(x.endswith('.class') for x in b),'classes')
