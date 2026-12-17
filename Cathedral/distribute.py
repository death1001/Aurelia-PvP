from pool import *
import shutil,os,sys
root=Path('hall/drop');root.mkdir(exist_ok=True)
src=world/'datapacks/AlbaHall';old=root/'original';stage=root/'candidate'
def manifest(p):return {str(x.relative_to(p)):hashlib.sha256(x.read_bytes()).hexdigest() for x in p.rglob('*') if x.is_file()}
with lock():
 if not old.exists():shutil.copytree(src,old)
 assert manifest(old)==manifest(src)
 if not stage.exists():shutil.copytree(old,stage)
D=stage/'data/alba';F=D/'functions'
P=json.load(open('hall/points.json'));N=len(P)
assert N==len(set(tuple(a[1:4])for a in P))==300 and set(Counter(a[0]for a in P).values())=={3}
def write(f,s):f.parent.mkdir(exist_ok=True,parents=True);f.write_text(s.strip()+'\n',encoding='utf8')
def fn(n,*a):write(F/(n+'.mcfunction'),'\n'.join(a))
def orig(n):return (old/'data/alba/functions'/(n+'.mcfunction')).read_text(encoding='utf8').strip()
def txt(t):return json.dumps({'text':t,'color':'gold'},ensure_ascii=False)
write(D/'predicates/coin.json','{"condition":"minecraft:random_chance","chance":0.5}')
fn('load',orig('load'),'scoreboard objectives add al_slot dummy','scoreboard players add #batch alba 0')
fn('drop/refill','scoreboard players add #batch alba 1',f'scoreboard players set #free alba {N}')
fn('drop/draw','execute unless score #free alba matches 1.. run function alba:drop/refill','scoreboard players set @s al_slot 0',*[f'execute if predicate alba:coin run scoreboard players add @s al_slot {2**i}' for i in range(30)],'scoreboard players operation @s al_slot %= #free alba',*[f'execute if score @s al_slot matches {i}.. if score #u{i} alba = #batch alba run scoreboard players add @s al_slot 1' for i in range(N)],*[f'execute if score @s al_slot matches {i}..{i+19} run function alba:drop/page{i}' for i in range(0,N,20)],'scoreboard players remove #free alba 1')
for i in range(0,N,20):
 a=[]
 for j in range(i,i+20):
  name,x,y,z,yaw=P[j];pre=f'execute if score @s al_slot matches {j} run '
  a.extend([pre+f'scoreboard players operation #u{j} alba = #batch alba',pre+f'execute in minecraft:overworld run tp @s {x+.5} {y} {z+.5} {yaw} 0',pre+'tellraw @s '+txt('启程地点 · '+name+'  '+str(j%3+1)+'/3')])
 fn('drop/page'+str(i),*a)
fn('launch',*[s for s in orig('launch').splitlines() if not s.startswith('tellraw')], 'function alba:drop/refill','execute as @a[gamemode=!spectator,sort=random] run function alba:drop/draw')
fn('late',*orig('late').splitlines()[:3],'function alba:drop/draw')
fn('act3',orig('act3').replace('五秒后南门开放。','倒计时五秒后，每人随机抵达一处地标，同队也会分开。'))
with open(root/'落点表.csv','w',encoding='utf-8-sig',newline='') as f:
 w=csv.writer(f);w.writerow(['地标','点位','X','Y','Z','朝向','脚下方块'])
 for i,(name,x,y,z,r) in enumerate(P):
  assert all(block(x,y+j,z)=='air' for j in range(3))
  assert all(block(x+a,y-1,z+b) not in ('air','water','lava') for a in range(-1,2)for b in range(-1,2))
  w.writerow([name,i%3+1,x+.5,y,z+.5,r,block(x,y-1,z)])
sys.path.insert(0,'hall/parser')
from mecha import Mecha
m=Mecha(version='1.20.1')
for f in stage.rglob('*.json'):json.loads(f.read_text(encoding='utf8'))
for f in F.rglob('*.mcfunction'):
 s=f.read_text(encoding='utf8');m.parse(s)
 for t in re.findall(r'function alba:([a-z0-9_/]+)',s):assert (F/(t+'.mcfunction')).exists(),t
import random
for trial in range(50):
 used=set()
 for count in range(N):
  k=random.getrandbits(30)%(N-count)
  for i in sorted(used):
   if k>=i:k+=1
  assert k not in used and k<N;used.add(k)
print('checked',N,len(manifest(stage)))
if 'commit' in sys.argv:
 with lock():
  assert manifest(src)==manifest(old)
  expected=manifest(stage)
  tmp=world/'alba_prior_temp'
  assert not tmp.exists()
  os.rename(src,tmp)
  try:
   os.rename(stage,src);assert manifest(src)==expected
  except BaseException:
   if src.exists():os.rename(src,stage)
   os.rename(tmp,src);raise
  os.rename(tmp,root/'prior_live')
  print('live verified')
