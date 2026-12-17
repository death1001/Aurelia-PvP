from lobby import *
import shutil
pack=root/'AlbaHall';dst=world/'datapacks/AlbaHall'
files=list(pack.rglob('*.mcfunction'))
total=0
for f in files:
 for line in f.read_text(encoding='utf8').splitlines():
  total+=1
  for name in re.findall(r'function alba:([a-z0-9_]+)',line):assert (f.parent/(name+'.mcfunction')).exists(),name
  if 'summon minecraft:' in line:
   t=nb.parse_nbt(line[line.index('{'):])
   if 'text' in t:json.loads(t['text'])
  for k in ['tellraw @s ','tellraw @a ','title @s actionbar ','title @a title ']:
   if k in line:json.loads(line.split(k)[1])
print('commands',total,'functions',len(files))
def verify(dat,mca):
 a=nb.load(dat)['Data'];assert [int(a[k]) for k in ['SpawnX','SpawnY','SpawnZ','GameType']]==[13680,75,-2336,2]
 assert all(a['GameRules'][k]=='false' for k in ['doMobSpawning','mobGriefing'])
 q=mca.read_bytes();assert q==(root/'stage.mca').read_bytes()
 cnt=0
 for k in range(1024):
  if rec(d,k)==rec(q,k):continue
  for s in parse(rec(q,k))['sections']:
   if int(s['Y']) not in (4,5,6):continue
   b=s['block_states'];pal=b['palette'];assert len(set(t.snbt() for t in pal))==len(pal)
   A=unpack(b);assert A.max()<len(pal)
   for i,t in enumerate(pal):
    if t['Name']=='minecraft:barrier':cnt+=int((A==i).sum())
 print('barriers',cnt);assert cnt>300
verify(root/'stage.dat',root/'stage.mca')
if 'commit' in sys.argv:
 with lock():
  level=world/'level.dat'
  assert not dst.exists() and live.read_bytes()==d and level.read_bytes()==(root/'level.dat').read_bytes()
  shutil.copytree(pack,dst)
  try:
   copy(root/'stage.mca',live);copy(root/'stage.dat',level)
   verify(level,live)
   for f in pack.rglob('*'):
    if f.is_file():assert f.read_bytes()==(dst/f.relative_to(pack)).read_bytes()
   print('COMMITTED')
  except BaseException:
   copy(root/n,live);copy(root/'level.dat',level);os.replace(dst,root/'failedpack');raise
