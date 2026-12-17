import pickle,numpy as np,collections
V,p,*_=pickle.load(open('ground/city.dat','rb'))
a=V==0;ok=np.array([i and not n.endswith(('railing','chair','desk','chain','brass_lantern','glass','leaves','bookshelf','stack','globe')) for i,(n,d) in enumerate(p)],bool)[V];ok[:-2]&=a[1:-1]&a[2:]
todo=collections.deque([(0,-5,196)]);seen=set(todo)
while todo:
 x,y,z=todo.popleft()
 for i,j in ((1,0),(-1,0),(0,-1),(0,1)):
  for h in [y,y-1,y+1]:
   k=x+i,h,z+j
   if ok[h+32,z+j+240,x+i+144] and k not in seen and (h==y or a[y+35,z+240,x+144] if h>=y else a[y+34,z+j+240,x+i+144]):seen.add(k);todo.append(k)
print(len(seen),collections.Counter(y for x,y,z in seen).most_common(30))
for t in [(0,0,165),(0,0,130),(0,0,36),(0,0,-32),(-75,0,-32),(75,0,-32),(0,4,-115),(0,20,141),(-37,20,141),(37,20,141),(0,0,-165)]:print(t,t in seen)
