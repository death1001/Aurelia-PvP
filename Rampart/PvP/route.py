from avoid import *
avoid=set(map(tuple,json.load(open(base/'avoid.json'))))
line=set()
for (x,z),(w,t) in zip(Q,Q[1:]+Q[:1]):
 for a in range(min(x,w),max(x,w)+1):
  for b in range(min(z,t),max(z,t)+1):line.add((a,b))
print(len(line&avoid),sorted(line&avoid)[:15])
def nei(x,z):return [(x+1,z),(x-1,z),(x,z+1),(x,z-1)]
def outside(x,z):
 return sum(x<u and min(v,t)<=z<max(v,t)for (u,v),(w,t) in zip(Q,Q[1:]+Q[:1]))%2==0
orig=line.copy();skip=set()
while line&avoid:
 A=line&avoid;skip.update(A);line-=A
 for x,z in A:
  for a,b in nei(x,z):
   if (a,b) not in skip and (a,b) not in orig and outside(a,b):line.add((a,b))
print(len(line),len(skip),[(x,z)for x,z in line if ind(x,z) not in M.get(region(x,z),{})][:10])
json.dump(list(line),open(base/'line.json','w'))

json.dump(list(skip),open(base/'skip.json','w'))
