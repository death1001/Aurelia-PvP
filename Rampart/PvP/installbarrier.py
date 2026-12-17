from apply import *
from collections import deque
for line in (L,{(int(n.split('.')[1])*512+k%32*16+int(x),int(n.split('.')[2])*512+k//32*16+int(z))for n,o in M.items()for k,m in o.items()for z,x in zip(*np.where(m))}):
 seen=bytearray(2100*2100)
 for x,z in line:seen[(z+3400)*2100+x-13250]=1
 todo=deque([2101])
 while todo:
  i=todo.popleft()
  for j in (i+1,i-1,i+2100,i-2100):
   if 0<=j<len(seen) and not seen[j]:seen[j]=1;todo.append(j)
 assert not seen[1100*2100+1054]
 print('closed',len(line),seen.count(0))
R=json.load(open(base/'verified.json'))
with lock():
 assert all((live/n).read_bytes()==(bk/n).read_bytes() and hashlib.sha256((stage/n).read_bytes()).hexdigest()==h for n,(_,_,h) in R.items())
 changed=[]
 try:
  for n in R:copy(stage/n,live/n);changed.append(n)
  for n,(_,_,h) in R.items():assert hashlib.sha256((live/n).read_bytes()).hexdigest()==h
  for x,z in [(14208,-3358),(15310,-2880),(14208,-1346),(13298,-2304),(14944,-1698)]:
   c=parse(rec((live/region(x,z)).read_bytes(),ind(x,z)))
   for s in c['sections']:
    y=int(s['Y']);b=s['block_states']
    if y>=20 or (x==14944 and y==4):assert all(b['palette'][int(j)]['Name']=='minecraft:barrier' for j in unpack(b)[:,z%16,x%16])
  print('live ok')
 except BaseException:
  for n in changed:copy(bk/n,live/n)
  raise
