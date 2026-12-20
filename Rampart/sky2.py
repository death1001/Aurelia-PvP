exec(open('addgates.py',encoding='utf8').read().split('pair=[')[0])
exec(open('overlap.py').read().split('for X,Z')[0])
base=Path('Sky2');bk=base/'backup';stage=base/'stage'
sites.extend([(13827,120,-2855,'圣所山麓'),(13827,545,-2855,'圣所天阶'),(14859,88,-2796,'树城林谷'),(14859,673,-2796,'树城云台')])
changes=collections.defaultdict(list)
def put(x,y,z,name,be=None,**props):
 token=nb.Compound(Name=nb.String(name))
 if props:token['Properties']=nb.Compound({k:nb.String(v)for k,v in props.items()})
 if be:be.update(dict(x=nb.Int(x),y=nb.Int(y),z=nb.Int(z)))
 changes[region(x,z)].append((x,y,z,token,be))
def face(lines):
 return nb.Compound(messages=nb.List[nb.String]([nb.String(json.dumps({'text':a},ensure_ascii=False))for a in lines]),color=nb.String('yellow'),has_glowing_text=nb.Byte(1))
def run():
 index=nb.load(idx);nodes=index['data']['nodes'];assert len(nodes)==6
 for i,(x,y,z,name)in enumerate(sites):
  X,Y,Z,label=sites[i^1]
  if i>=6:
   if i%2==0:pair=uid()
   put(x,y,z,'skyportal:portal_array',nb.Compound(id=nb.String('skyportal:portal_array'),Name=nb.String(name),Destination=nb.String(label),Violet=nb.Byte(0),Identity=uid(),Pair=pair,Target=pos(X,Y,Z)))
   nodes.append(nb.Compound(pos=pos(x,y,z),text=nb.String(f'{name} @ {x}, {y}, {z} ⇄ {label} @ {X}, {Y}, {Z}')))
  else:assert at(x,y,z)=='portal_array'
  def ok(u,v):
   return at(u,y-1,v).endswith(('planks','quartz','bricks','stone','grass_block','diorite')) and all(at(u,h,v)=='air' for h in range(y,y+4))
  options=[(a,b) for r in [3,2,4]for a in [-r,r] for b in [-r,r]if ok(x+a,z+b) and ok(x-a,z-b)]
  a,b=options[0];print(name,a,b)
  for f in [-1,1]:
   u,v=x+f*a,z+f*b
   put(u,y,v,'minecraft:chiseled_quartz_block')
   lines=[name,'✦ 通往 ✦',label,'踏入停留1秒']
   put(u,y+1,v,'minecraft:dark_oak_sign',nb.Compound(id=nb.String('minecraft:sign'),front_text=face(lines),back_text=face(lines),is_waxed=nb.Byte(1)),rotation=str(2 if a*b<0 else 6),waterlogged='false')
   j=next((j for j in [1,-1] if ok(u+f*j,v)),None)
   if not j:
    dz=next((r for r in [1,-1] if ok(u,v+r)),None)
    if dz:v+=dz;j=2
   if j:
    u+=f*j if j!=2 else 0
    for h,t in enumerate(['quartz_bricks','amethyst_block' if i in [4,5] else 'gold_block','sea_lantern','purple_stained_glass' if i in [4,5] else 'light_blue_stained_glass']):put(u,y+h,v,'minecraft:'+t)
 index.save(stage/idx.name)
 if not (bk/idx.name).exists():copy(idx,bk/idx.name)
 assert idx.read_bytes()==(bk/idx.name).read_bytes()
 for n in changes:
  if not (bk/n).exists():copy(world/'region'/n,bk/n)
  assert reg(n)==(bk/n).read_bytes()
 for n,edits in changes.items():
  d=reg(n);new=bytearray(d);chunks={}
  for x,y,z,t,be in edits:
   k=ind(x,z)
   if k not in chunks:chunks[k]=parse(rec(d,k))
   c=chunks[k];assert c['DataVersion']==3465
   s=next(q for q in c['sections']if q['Y']==y//16);b=s['block_states'];p=b['palette'];v=unpack(b)
   assert p[int(v[y%16,z%16,x%16])]['Name']=='minecraft:air'
   q=next((i for i,r in enumerate(p)if r==t),len(p))
   if q==len(p):p.append(t)
   v[y%16,z%16,x%16]=q;b['data']=pack(v,len(p))
   if be:
    c['block_entities']=nb.List[nb.Compound](c['block_entities']);c['block_entities'].append(be)
  for k,c in chunks.items():
   c['isLightOn']=nb.Byte(0);c.pop('Heightmaps',None)
   for s in c['sections']:s.pop('SkyLight',None);s.pop('BlockLight',None)
   stream=io.BytesIO();c.write(stream);q=zlib.compress(stream.getvalue());r=struct.pack('>IB',len(q)+1,2)+q
   size=(len(r)+4095)//4096;struct.pack_into('>I',new,k*4,len(new)//4096*256+size);new.extend(r.ljust(size*4096,b'\0'))
  (stage/n).write_bytes(new)
  for k in range(1024):
   if k not in chunks:assert rec(new,k)==rec(d,k)
  for x,y,z,t,be in edits:
   c=parse(rec(new,ind(x,z)));b=next(q for q in c['sections']if q['Y']==y//16)['block_states']
   assert b['palette'][int(unpack(b)[y%16,z%16,x%16])]==t
   if be:assert any((e['x'],e['y'],e['z'],e['id'])==(x,y,z,be['id'])for e in c['block_entities'])
 print(len(changes),sum(map(len,changes.values())))
 if 'commit' not in sys.argv:return
 assert installed.read_bytes()==(bk/installed.name).read_bytes()
 try:
  copy(jar,installed)
  for n in changes:copy(stage/n,world/'region'/n)
  copy(stage/idx.name,idx)
  assert len(nb.load(idx)['data']['nodes'])==10
  for n in changes:assert (world/'region'/n).read_bytes()==(stage/n).read_bytes()
  print('LIVE OK')
 except:
  for n in changes:copy(bk/n,world/'region'/n)
  copy(bk/idx.name,idx);copy(bk/installed.name,installed);raise
import sys
with lock():run()

