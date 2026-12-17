import pickle,numpy as np,collections
V,p,*_=pickle.load(open('city.dat','rb'))
a=V==0;ok=np.array([i and not n.endswith(('railing','chair','desk','chain','brass_lantern','glass','leaves','bookshelf','stack','globe')) for i,(n,d) in enumerate(p)],bool)[V];ok[:-2]&=a[1:-1]&a[2:]
todo=collections.deque([(0,0,144)]);seen=set(todo)
while todo:
 x,y,z=todo.popleft()
 for i,j in ((1,0),(-1,0),(0,-1),(0,1)):
  for h in [y,y-1,y+1]:
   k=x+i,h,z+j
   if ok[h+96,z+j+128,x+i+128] and k not in seen and (h==y or a[y+99,z+128,x+128] if h>=y else a[y+98,z+j+128,x+i+128]):seen.add(k);todo.append(k)
print(len(seen),collections.Counter(y for x,y,z in seen).most_common(30))
for t in [(0,0,13),(-22,26,0),(52,26,52),(-52,26,52),(52,26,-52),(-52,26,-52),(0,0,60)]:print(t,t in seen)
print([(int(q[0]),int(q[-1])) for q in [np.flatnonzero(V.any(t))for t in ((1,2),(0,2),(0,1))]])

