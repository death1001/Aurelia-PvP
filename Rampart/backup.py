from terrain import *
from safe import copy
with lock():
 Path('backup').mkdir()
 for n in area:copy(world/'region'/n,Path('backup')/n)
 print(nb.load(world/'level.dat')['Data']['Player']['Pos'])
with zipfile.ZipFile(glob.glob('../*.jar')[0]) as f:
 json.dump({Path(a).stem:json.loads(f.read(a))for a in f.namelist() if a.startswith('assets/minecraft/blockstates/') and a.endswith('.json')},open('blocks.json','w'))
