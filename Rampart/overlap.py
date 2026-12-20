exec(open("skyscan.py").read().split("def find")[0])
@lru_cache(2048)
def layer(x,z,h):
 b=sec(x,z)[h];return [str(t['Name']).split(':')[-1] for t in b['palette']],unpack(b)
def at(x,y,z):
 p,v=layer(x//16,z//16,y//16);return p[int(v[y%16,z%16,x%16])]
def clear(x,y,z,r):
 return all(at(i,y-1,j).endswith(('planks','quartz','bricks','stone','grass_block','diorite')) and all(at(i,h,j)=='air' for h in range(y,y+4)) for i in range(x-r,x+r+1) for j in range(z-r,z+r+1))
for X,Z,g,t in [(13824,-2855,120,[545]),(14857,-2796,88,[673,693,641,545,577])]:
 a=[]
 for x in range(X-25,X+26):
  for z in range(Z-25,Z+26):
   for y in t:
    if clear(x,y,z,1):
     for h in range(g-3,g+6):
      if clear(x,h,z,1) and all(at(x,k,z)=='air' for k in range(h,190)):
       a.append((int(clear(x,h,z,2))+int(clear(x,y,z,2)),-abs(x-X)-abs(z-Z),x,z,h,y,at(x,y-1,z),at(x,h-1,z)))
 print(sorted(a,reverse=True)[:6])
