from survey_ground import *
import math,struct,codec,sys,os
root=Path('hall');d=(root/n).read_bytes()
sites=[(-21,0,'加入小队','aqua','diamond_sword','diamond_block'),(21,0,'随机组队','light_purple','ender_eye','amethyst_block'),(-21,12,'游戏介绍','yellow','enchanted_book','honeycomb_block'),(21,12,'准备 / 取消','green','emerald','emerald_block'),(0,-20,'开始游戏','gold','nether_star','gold_block'),(-21,-12,'封印圣物','gray','echo_shard','polished_andesite'),(21,-12,'训练场 · 未开放','light_purple','bow','purpur_block')]
X,Z=13680,-2336
def build():
 blocks={}
 def put(x,y,z,m):blocks[X+x,74+y,Z+z]='minecraft:'+m
 q,g,b,l,w='smooth_quartz','gold_block','lapis_block','sea_lantern','ochre_froglight'
 for x in range(-13,14):
  for z in range(-13,14):
   r=math.hypot(x,z);t=math.atan2(x,z);k=abs(math.cos(4*t))
   if r>13.4:continue
   m=q if r<12 else b
   if r<10:m=b if r>4+5.9*k**4 else g if r>3+5.9*k**4 else q
   if abs(r-11)<.48 or r>=12.7 or abs(r-3)<.45:m=g
   if (k>.983 and r>9) or abs(r-4)<.4 or r<1.5:m=l if r>4 else w
   elif r<3:m=g
   put(x,0,z,m)
 for i,(x,z,_,_,_,gem) in enumerate(sites):
  for a in range(-3,4):
   for h in range(-3,4):
    r=math.hypot(a,h)
    if r<3.6:put(x+a,0,z+h,g if r>=3 else l if not a*h else b)
  for a,h in [(1,0),(-1,0),(0,1),(0,-1)]:put(x+a,1,z+h,q)
  put(x,1,z,g);put(x,2,z,gem)
  for s in [-1,1]:
   u,v=(x+3*s,z-3) if i==4 else (x+(2 if x>0 else -2),z+2*s)
   ht=7 if i==4 else 3
   for j in range(1,ht+1):put(u,j,v,g if j in (1,ht-1) else w if j==ht else b if j==3 else 'chiseled_quartz_block')
   if i==2:put(u,1,v,'bookshelf')
   if i==4:
    for j in range(4):put(u+s*(j+1),6+j//2,v,g);put(u+s*(j+1),7+j//2,v,l if j==3 else q)
 for x in range(-10,11):
  for y in range(1,33):put(x,y,188,'barrier')
 new=bytearray(d);changed=set();p=[];codec.p=p
 for k in set(ind(x,z) for x,y,z in blocks):
  c=parse(rec(d,k));assert c['DataVersion']==3465
  for t in c['block_entities']:assert tuple(map(int,[t['x'],t['y'],t['z']])) not in blocks
  for s in c['sections']:
   s.pop('SkyLight',None);s.pop('BlockLight',None)
   sub=[(x,y,z,m) for (x,y,z),m in blocks.items() if ind(x,z)==k and y//16==s['Y']]
   if not sub:continue
   B=s['block_states'];off=len(p)
   for t in B['palette']:p.append((str(t['Name']),dict(t.get('Properties',{}))))
   A=np.array([p.index(t) for t in p[off:]])[unpack(B)]
   for x,y,z,m in sub:
    loc=y%16,z%16,x%16
    old=p[A[loc]][0]
    if m=='minecraft:barrier' and old!='minecraft:air':continue
    assert old=='minecraft:air' if y>74 else old!='minecraft:air',(x,y,z,old)
    if (m,{}) not in p:p.append((m,{}))
    A[loc]=p.index((m,{}))
   s['block_states']=codec.encode(A)
  c['isLightOn']=nb.Byte(0);c.pop('Heightmaps',None)
  out=io.BytesIO();c.write(out);r=zlib.compress(out.getvalue());r=struct.pack('>IB',len(r)+1,2)+r
  pos=int.from_bytes(d[4*k:4*k+3],'big');cnt=d[4*k+3]
  if len(r)>4096*cnt:pos=len(new)//4096;cnt=(len(r)+4095)//4096
  struct.pack_into('>I',new,k*4,pos*256+cnt);new[pos*4096:(pos+cnt)*4096]=r.ljust(cnt*4096,b'\0');changed.add(k)
 (root/'stage.mca').write_bytes(new)
 for k in range(1024):
  if k not in changed:assert rec(d,k)==rec(new,k);continue
  c=parse(rec(new,k));assert c['isLightOn']==0
  for s in c['sections']:
   if int(s['Y']) not in [4,5,6]:continue
   B=s['block_states'];A=unpack(B);assert A.max()<len(B['palette'])
   for (x,y,z),m in blocks.items():
    if ind(x,z)==k and y//16==s['Y'] and m!='minecraft:barrier':assert B['palette'][int(A[y%16,z%16,x%16])]['Name']==m
 print(len(changed),len(blocks))
 a=nb.load(root/'level.dat');t=a['Data'];assert t['DataVersion']==3465
 t.update(SpawnX=nb.Int(X),SpawnY=nb.Int(75),SpawnZ=nb.Int(Z),SpawnAngle=nb.Float(180),GameType=nb.Int(2))
 for k,v in dict(spawnRadius='0',mobGriefing='false',doMobSpawning='false').items():t['GameRules'][k]=nb.String(v)
 t['DataPacks']['Enabled'].append(nb.String('file/AlbaHall'))
 a.save(root/'stage.dat')
if __name__=='__main__':build()

