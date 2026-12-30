from pathlib import Path
import hashlib,zipfile,math,json,re,sys
from PIL import Image
import io
module=Path(__file__).resolve().parents[1]
root=module.parents[2]
base=root/'mods/eclipseking-1.0.5.jar'
if not base.exists():base=root/'backups/eclipseking-solarIV/eclipseking-1.0.5.jar'
assert hashlib.sha256(base.read_bytes()).hexdigest().upper()=='8D345DC7BB64BE6B7D06CBD4663F959BA75F937E843AC0EFEDF190292ADDF9F7'
jar=module/'build/libs/eclipseking-1.0.6.jar'
if not jar.exists():jar=root/'mods/eclipseking-1.0.6.jar'
def contents(p):
 with zipfile.ZipFile(p) as z:
  assert not z.testzip() and len(set(z.namelist()))==len(z.namelist())
  return {n:z.read(n) for n in z.namelist() if not n.endswith('/')}
old,cur=map(contents,(base,jar))
assert not old.keys()-cur.keys()
for n,b in cur.items():
 assert not re.search('witness|gametest|^test/|probe|checks|tribunal.nbt',n,re.I)
 if old.get(n)==b:continue
 print(n)
 if n.endswith('.class'):
  assert n.startswith('pvp/eclipseking/client/') and Path(n).stem.split('$')[0] in 'Court RegaliaArt TotalityFX RoyalImpact RoyalSky Radiance RoyalEffek'.split()
 elif n.endswith('.png'):
  assert Path(n).stem in ('rift','spire_r','diadem','impact_r')
  im=Image.open(io.BytesIO(b));im.load()
  if n.endswith('rift.png'):assert im.crop((0,0,1,512)).tobytes()==im.crop((1023,0,1024,512)).tobytes()
 elif n.endswith('obelisk.mesh'):
  rows=b.decode().splitlines();assert len(rows)==124
  for row in rows:
   f=list(map(float,row.split()));assert len(f)==13 and f[0] in range(4) and all(math.isfinite(x) and abs(x)<10 for x in f)
 else: assert n.endswith(('eclipse_sky.fsh','mods.toml'))
assert b'14' in cur['pvp/eclipseking/KingSync.class']
sig={n:hashlib.sha256(b).hexdigest() for n,b in cur.items()}
sha=hashlib.sha256(jar.read_bytes()).hexdigest()
print('PASS',len(cur),sum(n.endswith('.class') for n in cur),sha)
if len(sys.argv)>1:
 p=root/'tools/vfx/.work/eclipseking/solarIV'/sys.argv[1]
 p.parent.mkdir(parents=True,exist_ok=True)
 f=p.with_suffix('.entries.json')
 if f.exists():assert json.loads(f.read_text())==sig
 else:f.write_text(json.dumps(sig,indent=2))
 if p.exists():print('tested', (p/'candidate.sha256').read_text())
