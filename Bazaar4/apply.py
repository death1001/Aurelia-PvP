from hall import *
from safe import lock,copy
import codec,struct,os
step=int(sys.argv[1])
allowset=set(Path('approved.txt').read_text().splitlines());reg=set(json.load(open('reg.json')))
def make():
 terrain();square();walls();guild()
 if step>=3:
  from houses import construct
  for i in range(1,8):construct(i)
 if step>=4:
  for i in range(8,len(A)):construct(i)
 if step>=5:
  from street import life
  life()
 for val in (pali,rail0,fence):
  for h,j,i in zip(*np.where(V==val)):
   links={}
   for f,(u,v) in dirs.items():
    r=int(V[h,j+v,i+u])
    links[f]=r not in (0,VOID) and not any(t in pal[r][0] for t in ('lantern','carpet','chain','candle','flower','potted','grass','air','leaves','support'))
   V[h,j,i]=rail(pal[val][0],**links)
 for i,(n,d) in enumerate(pal):
  assert n in reg,n
  if not n.startswith('minecraft:'):
   t=n+('['+','.join(k+'='+v for k,v in sorted(d.items()))+']' if d else '')
   assert t in allowset,t
  if n.endswith('_bed'):
   u,v=dirs[d['facing']];r=1 if d['part']=='foot' else -1
   for h,z,x in zip(*np.where(V==i)):
    b=V[h,z+v*r,x+u*r];assert b!=VOID and pal[b][0]==n and pal[b][1]['part']!=d['part'],(n,x-160,h-8,z-160)
 assert not np.any(V[:,protect]!=VOID),'protect'
def item(n,slot=-1):
 t=nb.Compound(id=nb.String('minecraft:'+n),Count=nb.Byte(1))
 if slot>=0:t['Slot']=nb.Byte(slot)
 return t
def entity(i,x,y,z):
 n=pal[i][0];k=n.split(':')[1]
 if k.endswith('_bed'):n='minecraft:bed'
 t=nb.Compound(id=nb.String(n),x=nb.Int(x),y=nb.Int(y),z=nb.Int(z),keepPacked=nb.Byte(0));empty=nb.List[nb.Compound]
 if k in ('notice_board','lectern'):
  title=['失落的星图','林地调查','护送南行商队','收集蓝兰花','云上树城来信','古桥巡查'][(x+3*y+z)%6]
  book=item('written_book',0 if k=='notice_board' else -1)
  book['tag']=nb.Compound(title=nb.String(title),author=nb.String('奥瑞利亚冒险者协会'),pages=nb.List[nb.String]([nb.String(json.dumps({'text':'【公会委托】\n'+title+'\n\n编号 '+str((x*7+y+z)%1000)+'\n请在一楼东侧柜台登记，归来后凭记录领取赏金。'},ensure_ascii=False))]))
  if k=='notice_board':t.update(Items=empty([book]),PageNumber=nb.Int(0))
  else:t.update(Book=book,Page=nb.Int(0))
 elif k=='spruce_wall_sign':
  title={'south':'商队与马厩 ↘','east':'锻造装备街 →','north':'协会总坛 ↑','west':'← 酒馆美食街'}[pal[i][1]['facing']]
  text=nb.Compound(messages=nb.List[nb.String]([nb.String(json.dumps({'text':a})) for a in ['奥瑞利亚',title,'↙ 魔法奇珍街','']]),color=nb.String('yellow'),has_glowing_text=nb.Byte(1))
  t.update(id=nb.String('minecraft:sign'),front_text=text,back_text=text,is_waxed=nb.Byte(1))
 elif k=='chiseled_bookshelf':t.update(Items=empty([item('book',j) for j in range(6)]),last_interacted_slot=nb.Int(0))
 elif k=='stove':t.update(Inventory=nb.Compound(Size=nb.Int(6),Items=empty([])),CookingTimes=nb.IntArray([0]*6),CookingTotalTimes=nb.IntArray([0]*6))
 elif k=='campfire':t.update(Items=empty([]),CookingTimes=nb.IntArray([0]*4),CookingTotalTimes=nb.IntArray([0]*4))
 elif k in ('sack','barrel','chest','brewing_stand','furnace','blast_furnace','smoker'):t['Items']=empty([item('iron_ingot' if x%2 else 'emerald',0)] if k=='chest' else [])
 return t
def changes():
 old=np.full_like(V,VOID)
 if step>2:
  v,p=pickle.load(open(f'v{step-1}.dat','rb'))
  remap={str(t):i for i,t in enumerate(pal)}
  lut=np.full(65536,65534,np.uint16);lut[VOID]=VOID
  for i,t in enumerate(p):lut[i]=remap.get(str(t),65534)
  old=lut[v]
 assert not np.any((old!=VOID)&(V==VOID))
 coords={}
 for x in range(14064,14400,16):
  for z in range(-1920,-1584,16):
   a=x-X+160;b=z-Z+160
   R={}
   for h in range(0,9):
    j=h*16+8;sl=np.s_[j:j+16,max(b,0):b+16,max(a,0):a+16]
    if not np.any(V[sl]!=old[sl]):continue
    r=np.full((16,16,16),VOID,np.uint16)
    part=V[sl].copy();part[part==old[sl]]=VOID
    r[:len(part),max(0,-b):min(16,320-b),max(0,-a):min(16,320-a)]=part
    R[h]=r
   if R:coords.setdefault(region(x,z),{})[ind(x,z)]=(x,z,R)
 return coords
def patch(r,x,z,R):
 c=parse(r);assert c['Status']=='minecraft:full' and c['DataVersion']==3465 and c['xPos']==x//16 and c['zPos']==z//16
 assert len(c['sections'])==131
 def touched(t):
  a,h,b=[int(t[q]) for q in 'xyz']
  return h//16 in R and R[h//16][h%16,b%16,a%16]!=VOID
 for k in ['block_entities','block_ticks','fluid_ticks']:
  if k not in c:continue
  if step==2 and k=='block_entities':assert not any(touched(t) for t in c[k])
  c[k]=nb.List[nb.Compound]([t for t in c[k] if not touched(t)])
 for s in c['sections']:
  s.pop('SkyLight',None);s.pop('BlockLight',None);h=int(s['Y'])
  if h not in R:continue
  b=s['block_states'];idx=codec.decode(b).reshape(16,16,16);new=R[h];m=new!=VOID
  if step==2:
   for t in np.unique(idx[m]):
    n=str(b['palette'][int(t)]['Name'])
    assert not any(l in n for l in ('quartz','architects_palette','planks','smooth_sandstone','farmland','bricks','fence','lantern','lapis_block','ochre_froglight')),(x,z,n)
  labels=np.array([lookup.setdefault((str(q['Name']),tuple(sorted((str(k),str(w)) for k,w in q.get('Properties',{}).items()))),-1) for q in b['palette']])
  for j in np.flatnonzero(labels==-1):
   q=b['palette'][int(j)];key=str(q['Name']),tuple(sorted((str(k),str(w)) for k,w in q.get('Properties',{}).items()))
   labels[j]=lookup[key]=len(codec.p);codec.p.append((key[0],dict(key[1])))
  data=labels[idx];data[m]=new[m]
  s['block_states']=codec.encode(data)
  for j,b1,a in zip(*np.where(isbe[new])):
   c['block_entities'].append(entity(int(new[j,b1,a]),x+int(a),h*16+int(j),z+int(b1)))
 c.pop('Heightmaps',None);c['isLightOn']=nb.Byte(0)
 buf=io.BytesIO();c.write(buf);d=zlib.compress(buf.getvalue());return struct.pack('>IB',len(d)+1,2)+d
def check(d,q,updates):
 for k in range(1024):
  if k not in updates:assert rec(d,k)==rec(q,k);continue
  x,z,R=updates[k];c=parse(rec(q,k));old=parse(rec(d,k));assert c['isLightOn']==0 and 'Heightmaps' not in c and len(c['sections'])==131
  bes={(int(t['x']),int(t['y']),int(t['z'])) for t in c['block_entities']}
  for s,o in zip(c['sections'],old['sections']):
   assert 'SkyLight' not in s and 'BlockLight' not in s
   h=int(s['Y']);b=s['block_states'];a=codec.decode(b).reshape(16,16,16)
   if h not in R:assert b==o['block_states'];continue
   before=o['block_states'];ids=codec.decode(before).reshape(16,16,16);new=R[h];m=new!=VOID
   for i in np.unique(new[m]):
    vals=np.unique(a[new==i]);assert len(vals)==1 and b['palette'][int(vals[0])]==codec.block(i)
   for i in np.unique(ids[~m]):
    vals=np.unique(a[(ids==i)&~m]);assert len(vals)==1 and b['palette'][int(vals[0])]==before['palette'][int(i)]
   for j,v,u in zip(*np.where(isbe[new])):assert (x+u,h*16+j,z+v) in bes
def digest(d):return hashlib.sha256(d).hexdigest()
make();updates=changes()
isbe=np.zeros(65536,bool)
for i,(n,d) in enumerate(pal):
 isbe[i]=n.endswith('_bed') or n.split(':')[1] in 'spruce_wall_sign notice_board lectern chiseled_bookshelf sack barrel chest brewing_stand campfire stove cooking_pot cutting_board globe clock_block furnace blast_furnace smoker enchanting_table jukebox bell'.split()
lookup={(n,tuple(sorted(d.items()))):i for i,(n,d) in enumerate(pal)};codec.p=pal.copy()
dr=world/'region';expected=json.load(open('baseline.json' if step==2 else f'hashes{step-1}.json'))
temp=Path(f'test{step}');temp.mkdir(exist_ok=True)
for name,U in updates.items():
 d=(dr/name).read_bytes();assert digest(d)==expected[name],'world changed';q=bytearray(d)
 for k,(x,z,R) in U.items():
  r=patch(rec(d,k),x,z,R);n=(len(r)+4095)//4096;assert n<256
  pos=int.from_bytes(d[k*4:k*4+3],'big');size=d[k*4+3]
  if n>size:
   q[pos*4096:(pos+size)*4096]=bytes(4096*size);pos=len(q)//4096;size=n
  struct.pack_into('>I',q,k*4,pos*256+size)
  q[pos*4096:(pos+size)*4096]=r.ljust(size*4096,b'\0')
 (temp/name).write_bytes(q);check(d,q,U)
 print(name,len(U),sum(np.sum(t!=VOID) for x,z,R in U.values() for t in R.values()),flush=True)
pickle.dump((V,pal),open(f'v{step}.dat','wb'))
if 'commit' in sys.argv:
 with lock():
  backup=Path('backups')/f'4.{step}';backup.mkdir(parents=True)
  for n in updates:
   assert digest((dr/n).read_bytes())==expected[n]
   copy(dr/n,backup/n)
  try:
   for n in updates:copy(temp/n,dr/n)
   for n,U in updates.items():
    q=(dr/n).read_bytes();assert q==(temp/n).read_bytes();check((backup/n).read_bytes(),q,U);expected[n]=digest(q)
   json.dump(expected,open(f'hashes{step}.json','w'))
   print('LIVE OK',step,flush=True)
  except BaseException:
   for n in updates:copy(backup/n,dr/n)
   raise


