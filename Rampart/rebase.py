from install import *
import subprocess,time,sys
from datetime import datetime
while True:
 try:f=lock();break
 except PermissionError:time.sleep(4)
with f:
 new=Path('prewall_'+datetime.now().strftime('%H%M%S'));new.mkdir()
 for n in M:copy(live/n,new/n)
 print(new,flush=True)
 (Path('current.txt')).write_text(str(new))
 pl=nb.load(world/'level.dat')['Data']['Player']['Pos']
 x,y,z=map(math.floor,pl);print(x,y,z,flush=True)
 p,C=pickle.load(open('wall','rb'))
 assert (x//16,z//16) not in C or not C[x//16,z//16][z%16,x%16,y-1:y+3].any()
 subprocess.run([sys.executable,'edit.py'],check=True,stdout=open('latest.txt','w'))
 M=json.load(open('verified.json'))
 import install
 install.M=M
 assert all((live/n).read_bytes()==(new/n).read_bytes() and sha(stage/n)==h for n,(l,h) in M.items())
 import ast
 def hist(file):return ast.literal_eval(Path(file).read_text(encoding='utf-8-sig').split('Counter(')[-1].split(')')[0])
 a=hist('run6.log');b=hist('latest.txt')
 print([(k,v-a.get(k,0))for k,v in b.items() if v!=a.get(k,0)],flush=True)
 assert not set(b)-set(a)
 changed=[]
 try:
  for n in M:copy(stage/n,live/n);changed.append(n)
  verify()
 except BaseException:
  for n in changed:copy(new/n,live/n)
  raise
 print('live ok',len(M),sum(a for a,b in M.values()))

