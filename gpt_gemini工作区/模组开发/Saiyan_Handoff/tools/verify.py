"""Independent offline audit of emitted package; no runtime/network action."""
import base64, collections, hashlib, io, json, math
from pathlib import Path
from PIL import Image
R=Path(__file__).resolve().parents[1]; A=R/'src/main/resources/assets/saiyan'; O=R/'originals'
def read(p):return json.loads(p.read_text('utf-8-sig'),parse_constant=lambda n:(_ for _ in ()).throw(ValueError(n)))
manifest=read(R/'qa/runtime_manifest.json'); checks=[]
for p in sorted(O.iterdir()):assert hashlib.sha256(p.read_bytes()).hexdigest()==read(R/'qa/original_sha256.json')[p.name]
checks.append('8 original SHA-256 verified'); assert len(list(O.iterdir()))==8
names={'base':'赛亚人','ssj1':'超级赛亚人','ssj2':'超级赛亚人2','ssj3':'超级赛亚人3','ssj4':'超级赛亚人4','big_bang_reference':'大爆炸攻击模型','dragon':'龙'}
for f,n in names.items():
 j=read(O/(n+'(1).bbmodel')); e=read(R/'editable'/(f+'.bbmodel'));new={a['name']:a for a in e['animations']}
 assert all(j[k]==e[k]for k in ['elements','groups','outliner','resolution'])
 assert all(new[a['name']]==a for a in j['animations']);assert e['textures'][0]['source']==j['textures'][0]['source']
 assert base64.b64decode(j['textures'][0]['source'].split(',')[1])==(A/manifest[f]['texture']).read_bytes()
 if f in list(names)[:5]:
  assert {'idle','jump','ssj_threshold'}<=new.keys();assert new['idle']['loop']=='loop' and new['jump']['loop']=='hold'
  for motion in ['idle','jump']:
   t=new[motion]['animators'];assert any(k['time']>0 and k['channel']=='rotation' for tr in t.values()for k in tr.get('keyframes',[]));assert all(tr['name']!='Hair'for tr in t.values())
 checks.append(f+': source geometry, original clips and embedded texture identical')
for f,m in manifest.items():
 g=read(A/'geo'/(f+'.geo.json'))['minecraft:geometry'][0];b={v['name']:v for v in g['bones']};assert len(b)==len(g['bones'])
 assert len([v for v in b.values()if 'parent' not in v])==1
 for name in b:
  seen=set();p=name
  while p is not None:assert p in b and p not in seen;seen.add(p);p=b[p].get('parent')
 with Image.open(A/m['texture']) as im:im.load();w,h=im.size
 assert [w,h]==m['texture_px'] and w==g['description']['texture_width'] and h==g['description']['texture_height']
 cubes=[c for bone in b.values()for c in bone.get('cubes',[])];assert len(cubes)==m['cubes']
 for c in cubes:
  assert all(math.isfinite(v)for k in ['origin','size','pivot','rotation']for v in c.get(k,[])) and min(c['size'])>=0
  for face in c['uv'].values():
   x,y=face['uv'];u,v=face['uv_size'];assert min(x,y,x+u,y+v)>=-.0001 and max(x,x+u)<=w+.0001 and max(y,y+v)<=h+.0001
 clips=read(A/'animations'/(f+'.animation.json'))['animations'];assert clips.keys()==m['clips'].keys()
 for n,a in clips.items():
  assert set(a['bones'])<=b.keys() and n.startswith('animation.saiyan.') and a['animation_length']>0
  for ts in a['bones'].values():
   for c,ks in ts.items():
    assert c in ('position','scale','rotation');times=list(map(float,ks));assert times==sorted(set(times)) and min(times)>=0 and max(times)<=a['animation_length']+.005
    assert all(len(v)==3 and all(math.isfinite(i)for i in v)for v in ks.values())
 if f.startswith('fx_'):
  assert all(not bone.get('cubes') for n,bone in b.items()if n in ['Head','AllBody','UpBody','RightArm','LeftArm','Hair','Root'])
 checks.append(f+f": {len(b)} valid bones, {len(cubes)} cubes, {w}x{h} PNG, {len(clips)} clips, all UV and timestamps verified")
for f,required in {'ssj3':['azure_volley','ssj2_radial_burst'],'ssj4':['azure_volley'],'dragon':['aurum_glide']}.items():
 assert all('animation.saiyan.'+s in manifest[f]['clips']for s in required)
checks+=['Five forms × idle and jump + three missing skills covered','No in-game / GPU profiling / Java gameplay / network test was performed.']
(R/'qa'/'STATIC_TESTS.txt').write_text('\n'.join(checks)+'\n','utf-8');print('\n'.join(checks))
