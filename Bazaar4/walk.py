from plan import *
from collections import deque
v,p=pickle.load(open('v5.dat','rb'));q=np.zeros(65536,bool);g=q.copy()
for i,(n,d) in enumerate(p):
 q[i]=i==0 or n.endswith(('carpet',':grass',':fern','poppy','allium','dandelion','cornflower'))
 g[i]=not q[i] and not any(t in n for t in ('rail','water','fence','sack','chair','lamp','barrel','bed','lantern','lightning','desk','couch','trapdoor'))
ok=g[v];a=q[v];ok[:-2]&=a[1:-1]&a[2:]
todo=deque([(72,67,-105)]);seen=set(todo)
while todo:
 x,y,z=todo.popleft()
 for u,b in F.values():
  for h in (y,y-1,y+1):
   if ok[h+8,z+b+160,x+u+160] and (x+u,h,z+b) not in seen:
    seen.add((x+u,h,z+b));todo.append((x+u,h,z+b))
print(len(seen))
for n,x,z,w,d,f,h,m,t,k in A:
 levels=[h+q for q in ([0,9,17] if k=='guild' else [a*(7 if k in ('nord','bard','bank','books','stable') else 6) for a in range(m)])]
 for y in levels:
  if not any((x+i,y,z+j) in seen for i in range(2-w,w-1)for j in range(2-d,d-1)):print(n,y)
print('arena',(0,76,-104) in seen)
print('Wagon',sum(len(np.where(v==i)[0]) for i,(n,d) in enumerate(p) if 'hay_block' in n))
