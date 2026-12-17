import pickle,numpy as np,collections
v,p,H,P=pickle.load(open('city.dat','rb'))
def walk():
 clear=np.array([n.endswith(('air','_carpet',':ladder',':grass','_vines','_vines_plant')) and not n.endswith('chair') for n,k in p])
 solid=np.array([any(t in n for t in ['planks','beam','stone','bricks','andesite','lantern','froglight','grass_block','moss_block','stairs','slab','ladder','gilded','wood','copper','terracotta','wool','dirt']) and 'lantern' not in n for n,k in p])
 g=clear[v];ok=solid[v];ok[:-2]&=g[1:-1]&g[2:]
 pts=set();Q=collections.deque([(-94,20,22)])
 while Q:
  x,y,z=Q.popleft()
  if (x,y,z) in pts:continue
  pts.add((x,y,z));a,b,c=y+240,z+144,x+224
  for i,j in [(-1,0),(1,0),(0,-1),(0,1)]:
   for t in (0,1,-1):
    if ok[a+t,b+j,c+i] and (not t or (g[a+3,b,c] if t>0 else g[a+2,b+j,c+i])):
     Q.append((x+i,y+t,z+j));break
  if p[v[a,b,c]][0].endswith('ladder') or p[v[a+1,b,c]][0].endswith('ladder'):
   for t in (-1,1):
    if ok[a+t,b,c]:Q.append((x,y+t,z))
 print('walk',len(pts))
 for k,(x,y,z,w,d,f,F,*_) in H.items():
  for i in range(F):
   if not any((x+a,y+i*5,z+b) in pts for a in range(2-w,w-1) for b in range(2-d,d-1)):print('miss',k,i)
 for k,(x,y,z) in P.items():
  if not any((x+a,y,z+b) in pts for a in range(-3,4) for b in range(-3,4)):print('miss',k)
 print([(h,sum(y==h for x,y,z in pts)) for h in [20,-12,-44,-76,-108,12]])
 pickle.dump(pts,open('walk.dat','wb'))
if __name__=='__main__':walk()
