from survey_ground import *
import codec,struct,sys
v,p,*_=pickle.load(open(work/'city.dat','rb'));ref=Path(n).read_bytes();d=(work/n).read_bytes()
orig=pickle.load(open('city.dat','rb'))[0]
def idof(n,**kw):
 key='minecraft:'+n,kw
 if key not in p:p.append(key)
 return p.index(key)
stone=idof('stone');dirt=idof('dirt');grass=idof('grass_block',snowy='false');brick=idof('stone_bricks');gravel=idof('gravel');slab=idof('polished_diorite')
base=np.load('ground/heights.npy')
z,x=np.mgrid[-256:256,-368:144]
inside=np.zeros_like(x,bool);inside[16:496,224:512]=v[9:33].any(0)
edge=inside.copy();dist=np.full(x.shape,55,int);dist[inside]=0
for k in range(1,36):
 a=np.pad(edge,1,mode='constant');edge=np.logical_or.reduce([a[i:i+512,j:j+512] for i,j in [(0,1),(1,0),(2,1),(1,2)]+([(0,0),(0,2),(2,0),(2,2)] if k%2==0 else [])]);dist[edge]=np.minimum(dist[edge],k)
natural=np.maximum(62,base)
ratio=np.clip((dist-3)/30,0,1);ratio=ratio*ratio*(3-2*ratio)
level=73-np.clip((z-160)/3,0,5)
target=np.rint(level*(1-ratio)+natural*ratio).astype(int)
target[inside]=np.where(z[inside]>=168,69,74)
path=(z>=221)&(abs(x)<=10)&(z<=249)
target[path]=69
active=(dist<=32)&((natural!=target)|(dist<=8))
active|=path
active&=(x<142)&(z<254)&(z>-254)
active|=inside
assert not active[331,473]
print('area',active.sum(),(base[active].min(),base[active].max()))
codec.p=p
lut={(a,tuple(sorted(b.items()))):i for i,(a,b) in enumerate(p)}
def read(s):
 b=s['block_states'];labels=[]
 for t in b['palette']:
  k=str(t['Name']),tuple(sorted((str(a),str(b))for a,b in t.get('Properties',{}).items()))
  if k not in lut:lut[k]=len(p);p.append((k[0],dict(k[1])))
  labels.append(lut[k])
 return np.array(labels,dtype=np.uint16)[unpack(b)]
new=bytearray(d);changes={};stats=collections.Counter();wanted=0
for k in range(1024):
 i=k%32*16;j=k//32*16;loc=np.s_[j:j+16,i:i+16];mask=active[loc];a=i-224;b=j-16
 if not mask.any() and not (0<=a<288 and 0<=b<480):continue
 r=rec(d,k);c=parse(r);sections={int(s['Y']):s for s in c['sections']};affected={};refs={}
 if 0<=a<288 and 0<=b<480:
  for Y in range(22,40):
   tile=orig[(Y-22)*16:(Y-21)*16,b:b+16,a:a+16]
   if tile.any():
    A=read(sections[Y]);m=tile!=0
    if not np.array_equal(A[m],tile[m]):
     for old,now in zip(tile[m][A[m]!=tile[m]],A[m][A[m]!=tile[m]]):stats[(p[old][0],p[now][0])]+=1
    A[m]=0;affected[Y]=A;wanted+=m.sum()
 if mask.any():
  cube=np.concatenate([read(sections[Y]) for Y in range(1,8)])
  before=cube.copy()
  for l,u in zip(*np.where(mask)):
   h=target[j+l,i+u]-16;g=max(3,base[j+l,i+u]-16)
   col=cube[:,l,u];col[h+1:]=0
   if g<h:col[g:h]=stone
   col[h-2:h]=dirt;col[h]=grass
   if inside[j+l,i+u]:col[max(0,min(g,31)):h+1]=stone
   elif path[j+l,i+u]:
    if abs(i+u-368)<=7:col[h]=brick if abs(i+u-368)==7 else slab if (i+u+j+l)%5 else gravel
   elif h==46 and g<46:col[g:47]=before[g:47,l,u]
  for Y in range(1,8):
   sl=slice((Y-1)*16,Y*16)
   if not np.array_equal(cube[sl],before[sl]):
    old=before[sl];different=old!=cube[sl]
    for t in np.unique(old[different]):
     name=p[t][0];assert not any(w in name for w in ['planks','chest','fence','architects_palette','bricks','quartz','lantern','farmland','crafting_table','stairs']), (i,j,name)
    affected[Y]=cube[sl]
 if 0<=a<288 and 0<=b<480:
  for Y in range(3,20):
   lo=Y*16-42;tile=v[lo:lo+16,b:b+16,a:a+16];m=tile!=0
   if not m.any():continue
   A=affected[Y] if Y in affected else read(sections[Y])
   A[m]=tile[m];affected[Y]=A
 if not affected:continue
 for s in c['sections']:
  s.pop('BlockLight',None);s.pop('SkyLight',None)
  Y=int(s['Y'])
  if Y in affected:s['block_states']=codec.encode(affected[Y])
 c['isLightOn']=nb.Byte(0);c.pop('Heightmaps',None)
 for t in c['block_entities']:
  if t['y']>=361:
   assert t['id']=='minecraft:lectern';t['y']=nb.Int(int(t['y'])-310)
  elif t['y']>=16:assert not mask[int(t['z'])%16,int(t['x'])%16]
 for kind in ['block_ticks','fluid_ticks']:
  c[kind]=nb.List[nb.Compound]([t for t in c.get(kind,[]) if t['y']<16 or not mask[int(t['z'])%16,int(t['x'])%16]])
 out=io.BytesIO();c.write(out);q=zlib.compress(out.getvalue());record=struct.pack('>IB',len(q)+1,2)+q
 pos=int.from_bytes(d[k*4:k*4+3],'big');size=d[k*4+3];cnt=(len(record)+4095)//4096
 if cnt>size:
  new[pos*4096:(pos+size)*4096]=bytes(size*4096);pos=len(new)//4096;size=cnt
 struct.pack_into('>I',new,k*4,pos*256+size);new[pos*4096:(pos+size)*4096]=record.ljust(size*4096,b'\0')
 changes[k]=affected
print('old',wanted,stats,'chunks',len(changes),flush=True)
assert wanted==np.count_nonzero(orig)
def verify(q):
 total=0;lect=[]
 for k in range(1024):
  if k not in changes:assert rec(q,k)==rec(d,k);continue
  c=parse(rec(q,k));assert c['DataVersion']==3465 and c['isLightOn']==0 and len(c['sections'])==131 and 'Heightmaps' not in c
  i=k%32*16-224;j=k//32*16-16
  for t in c['block_entities']:
   if t['id']=='minecraft:lectern':lect.append(int(t['y']))
  for s in c['sections']:
   Y=int(s['Y']);assert 'BlockLight' not in s and 'SkyLight' not in s
   if Y in changes[k]:assert np.array_equal(read(s),changes[k][Y])
   if Y>=22:assert not read(s).any()
   if 3<=Y<20 and 0<=i<288 and 0<=j<480:
    tile=v[Y*16-42:Y*16-26,j:j+16,i:i+16];m=tile!=0
    if m.any():assert np.array_equal(read(s)[m],tile[m]);total+=int(m.sum())
 print(total,lect,flush=True);assert total==np.count_nonzero(v) and sorted(lect)==[77,83]
 return dict(total=total,changed=len(changes),sha256=hashlib.sha256(q).hexdigest())
stage=work/'prepared.mca';stage.write_bytes(new);verify(stage.read_bytes())
if 'commit' in sys.argv:
 with lock():
  assert live.read_bytes()==d
  try:
   copy(stage,live);q=live.read_bytes();assert q==new
   json.dump(verify(q),open(work/'verified.json','w'));print('LIVE OK')
  except BaseException:
   copy(work/n,live);raise

