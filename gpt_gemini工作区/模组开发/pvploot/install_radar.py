from pathlib import Path
import zipfile,json,sys,os,shutil,msvcrt
base=Path('../../..');world=base/'saves/Aurelia'
bak=Path('../../存档备份/双罗盘施工前')
jar=Path('build/libs/pvploot-1.0.0.jar')
dst=base/'mods'/jar.name
with zipfile.ZipFile(jar) as z:
 assert not z.testzip()
 assert json.loads(z.read('assets/pvploot/lang/zh_cn.json'))['item.pvploot.player_compass']=='玩家罗盘'
 for name in ['PlayerCompass','PlayerCompass$Radar','PvpLootClient','PvpLootMod']:assert z.read('pvp/pvploot/'+name+'.class')[:4]==bytes.fromhex('cafebabe')
 assert b'starterkit' in z.read('pvp/pvploot/PvpLootMod.class')
rel=Path('AlbaHall/data/alba/functions')
fresh=bak/'before_merge'
shutil.copytree(world/'datapacks'/'AlbaHall',fresh/'AlbaHall')
shutil.copy2(bak/jar.name,fresh/jar.name)
bak=fresh
def old(n):return (bak/rel/(n+'.mcfunction')).read_text(encoding='utf8')
changes={'launch':'''execute if score #state alba matches 1 if score #timer alba matches 0 run function alba:open_match
''','open_match':'''scoreboard players set #loot alba 0
execute store result score #loot alba run pvploot start
execute if score #loot alba matches 1 run function alba:depart
execute unless score #loot alba matches 1 run function alba:cancel
execute unless score #loot alba matches 1 run tellraw @a {"text":"宝箱初始化失败，已暂停启程。","color":"red"}
''','depart':old('launch'),'late':old('late').rstrip()+'\npvploot starterkit\n','act3':old('act3').replace('function alba:menu','''tellraw @s {"text":"五  开局发放双罗盘。右键玩家罗盘锁定最近敌人 10 秒，冷却 60 秒。青色为队友，红色为目标。","color":"aqua"}
function alba:menu''')}
assert sum(v.count('pvploot start\n') for v in changes.values())==1
assert 'pvploot start\n' not in changes['late']
del changes['launch'],changes['depart']
changes['timer']=old('timer').replace('function alba:launch','function alba:open_match')
assert changes['timer'].count('function alba:open_match')==1
changes['open_match']=changes['open_match'].replace('function alba:depart','function alba:launch')
files={dst:jar.read_bytes()}
for k,s in changes.items():
 f=world/'datapacks'/rel/(k+'.mcfunction')
 files[f]=s.encode()
with (world/'session.lock').open('rb+') as lock:
 msvcrt.locking(lock.fileno(),msvcrt.LK_NBLCK,1)
 before={}
 for f in files:
  backup=bak/jar.name if f==dst else bak/rel/f.name
  before[f]=backup.read_bytes() if backup.exists() else None
  assert before[f]==(f.read_bytes() if f.exists() else None)
 done=[]
 try:
  for f,v in files.items():
   temp=f.with_suffix('.pvptmp');assert not temp.exists()
   temp.write_bytes(v);os.replace(temp,f);done.append(f)
   assert f.read_bytes()==v
  print('installed',len(done),dst.stat().st_size)
 except BaseException:
  for f in done:
   if before[f] is None:f.unlink()
   else:f.write_bytes(before[f])
  raise
