from scan import *
from safe import copy
import struct,uuid,os
jar=Path('../gpt_gemini工作区/模组开发/skyportal/build/libs/skyportal-1.0.0.jar')
installed=Path('../mods')/jar.name
base=Path('SkyPortalInstall');stage=base/'stage';bk=base/'backup'
idx=world/'data/skyportal_index.dat'
sites=[(14293,68,-2008,'圣都西庭'),(13826,545,-2834,'浮空圣所'),(14319,67,-2012,'圣都东庭'),(14881,673,-2796,'云上树城'),(13815,545,-2827,'圣所星桥'),(14854,641,-2768,'树城星桥')]
def pos(x,y,z,*_):return nb.Long(((x&67108863)<<38)|((z&67108863)<<12)|(y&4095))
def uid():return nb.IntArray(np.frombuffer(uuid.uuid4().bytes,dtype='>i4').copy())
def pack(v,n):
 bits=max(4,(n-1).bit_length());r=64//bits
 d=np.zeros(((4095+r)//r)*r,dtype=np.uint64);d[:4096]=v.ravel()
 return nb.LongArray(np.bitwise_or.reduce(d.reshape(-1,r)<<(np.arange(r,dtype=np.uint64)*bits),1).view('int64'))
pair=[uid()for i in range(3)]
nodes=nb.List[nb.Compound]();regs=collections.defaultdict(dict)
for i,(x,y,z,name) in enumerate(sites):
 X,Y,Z,label=sites[i^1]
 nodes.append(nb.Compound(pos=pos(x,y,z),text=nb.String(f'{name} @ {x}, {y}, {z} ⇄ {label} @ {X}, {Y}, {Z}')))
 regs[region(x,z)].setdefault(ind(x,z),[]).append(i)
def block(c,x,y,z):
 b=next(s['block_states']for s in c['sections']if int(s['Y'])==y//16)
 return str(b['palette'][int(unpack(b)[y%16,z%16,x%16])]['Name'])
def prepare(n):
 d=(bk/n).read_bytes();new=bytearray(d)
 for k,ids in regs[n].items():
  c=parse(rec(d,k));assert c['DataVersion']==3465 and c['Status']=='minecraft:full'
  for i in ids:
   x,y,z,name=sites[i];X,Y,Z,label=sites[i^1]
   assert all(block(c,x,h,z)=='minecraft:air' for h in range(y,y+4))
   b=next(s['block_states'] for s in c['sections'] if s['Y']==y//16)
   v=unpack(b);v[y%16,z%16,x%16]=len(b['palette']);b['palette'].append(nb.Compound(Name=nb.String('skyportal:portal_array')))
   b['data']=pack(v,len(b['palette']))
   c['block_entities']=nb.List[nb.Compound](c['block_entities'])
   c['block_entities'].append(nb.Compound(id=nb.String('skyportal:portal_array'),x=nb.Int(x),y=nb.Int(y),z=nb.Int(z),Name=nb.String(name),Destination=nb.String(label),Violet=nb.Byte(i>=4),Identity=uid(),Pair=pair[i//2],Target=pos(X,Y,Z)))
  c['isLightOn']=nb.Byte(0);c.pop('Heightmaps',None)
  for s in c['sections']:s.pop('BlockLight',None);s.pop('SkyLight',None)
  f=io.BytesIO();c.write(f);out=zlib.compress(f.getvalue());r=struct.pack('>IB',len(out)+1,2)+out
  a=int.from_bytes(d[k*4:k*4+3],'big');size=d[k*4+3]
  if len(r)>size*4096:a=len(new)//4096;size=(len(r)+4095)//4096
  new[a*4096:(a+size)*4096]=r.ljust(size*4096,b'\0');struct.pack_into('>I',new,k*4,256*a+size)
 (stage/n).write_bytes(new)
def verify(folder,index):
 assert len(nb.load(index)['data']['nodes'])==6
 for n in regs:
  d=(bk/n).read_bytes();q=(folder/n).read_bytes()
  for k in range(1024):
   if k not in regs[n]:assert rec(q,k)==rec(d,k);continue
   c=parse(rec(q,k));o=parse(rec(d,k));assert c['isLightOn']==0
   for s,t in zip(c['sections'],o['sections']):
    if not any(sites[i][1]//16==s['Y'] for i in regs[n][k]):continue
    a=unpack(s['block_states']);b=unpack(t['block_states'])
    assert np.count_nonzero(a!=b)==sum(sites[i][1]//16==s['Y'] for i in regs[n][k])
   for i in regs[n][k]:
    x,y,z,name=sites[i];assert block(c,x,y,z)=='skyportal:portal_array'
    be=next(t for t in c['block_entities'] if (t['x'],t['y'],t['z'])==(x,y,z))
    assert be['Target']==pos(*sites[i^1]) and np.array_equal(be['Pair'],pair[i//2]) and be['Violet']==(i>=4)
with lock():
 assert not installed.exists() and not idx.exists()
 with zipfile.ZipFile(jar) as f:assert f.testzip()==None and 'sky/Sky.class' in f.namelist()
 bk.mkdir(parents=True,exist_ok=True);stage.mkdir(exist_ok=True)
 for n in regs:
  if not (bk/n).exists():copy(world/'region'/n,bk/n)
  assert (bk/n).read_bytes()==(world/'region'/n).read_bytes()
 if not (bk/'level.dat').exists():copy(world/'level.dat',bk/'level.dat')
 for n in regs:prepare(n)
 nb.File({'data':nb.Compound(nodes=nodes),'DataVersion':nb.Int(3465)},gzipped=True).save(stage/idx.name)
 verify(stage,stage/idx.name);print('stage OK',regs)
 copy(jar,installed)
 try:
  for n in regs:copy(stage/n,world/'region'/n)
  copy(stage/idx.name,idx);verify(world/'region',idx)
  print('LIVE OK')
 except BaseException:
  for n in regs:copy(bk/n,world/'region'/n)
  if idx.exists() and idx.read_bytes()==(stage/idx.name).read_bytes():idx.unlink()
  raise

