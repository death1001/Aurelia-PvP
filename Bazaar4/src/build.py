from roads import *
import pickle
a,p,q,s=pickle.load(open('land.dat','rb'));V[:]=a;pal[:]=p;keys.update(q);rng.setstate(s);del a
# carve and support stepped hollow galleries
for k,(x,y,z,w,d,f,F,role,col) in houses.items():
 # sloping stone corbels below the foundations
 for i in range(-w-1,w+2):
  arch=round(5-sqrt(max(0,25-((i+5)%10-5)**2)))
  for j in range(-d-1,d+2):
   if abs(i)+abs(j)>w+d+1:continue
   pole(x+i,y-2,z+j,y-1,pick(base))
   if abs(i)==w or abs(j)==d:
    pole(x+i,y-4-arch,z+j,y-2,pick(base))
    if i%4==0:put(x+i,y-5-arch,z+j,slab('stone_brick',True))
 for a in (-w+1,w-1):
  for b in [-d+1,d-1]:
   pole(x+a,y-9,z+b,y-2,beam());put(x+a,y-10,z+b,gold)
   for i in range(1,abs(z)-1):
    u=z+b-i*f;h=y-3-i//4
    if at(x+a,h,u) in rock or i>abs(z)-7:break
    put(x+a,h,u,beam('z'));put(x+a,h-1,u,beam('z'))
    if i%12==0:drop(x+a,h-2,u,rd(3,7))
 house(k,houses[k])
 # side wing and bay, varying left/right
 side=-1 if people.index(k)%3==0 else 1
 H=y+5;off=(people.index(k)%3)-1
 for i in range(-2,3):
  for j in range(1,4):
   X=x+side*(w+j);Z=z+off+i
   put(X,H,Z,beam('x'));put(X,H-1,Z,support(E if side==1 else W) if j==1 else st('dark_oak',W if side==1 else E,True))
   for b in range(1,5):
    put(X,H+b,Z,0 if abs(i)<2 and j<3 else beam() if abs(i)==2 else B('light_blue_stained_glass') if b in (2,3) else cross)
   put(X,H+5,Z,dark)
   put(X,H+6-abs(i),Z,st(roofs[col][0],N if i>0 else T) if i else gold)
   if i==0 and j==3:put(X+side,H+1,Z,slab('dark_oak',True));put(X+side,H+2,Z,B('potted_fern'))
   if abs(i)<2:pole(x+w,H+1,Z,H+3,0)
 # stone arch and flower garlands
 for sign in [-1,1]:
  for i in range(3):
   X=x+sign*(w-i);Z=z+f*(d+2)
   for j in range(rd(1,4)):put(X,y+5-j,Z,leaves[-1] if j%2 else leaf('azalea'))
   if i==0:drop(X,y-2,Z,rd(4,11))
 for j in range(F):
  h=y+j*5
  for b in (-3,3):
   for i in range(2-w,5-w):pole(x+i,h+1,z+f*b,h+3,0)
  if j<F-1:
   for i in range(5):
    zt=z+f*(2-i);pole(x+2-w,h+i+2,zt,h+i+4,0);put(x+2-w,h+i+1,zt,st('spruce',N if f==1 else T))
  # wall lights and exposed beams
  for b in range(3-d,d-1,4):
   for i in range(4-w,w-1):
    if not at(x+i,h+4,z+f*b):put(x+i,h+4,z+f*b,beam('x'))
   put(x+w-2,h+4,z+f*b,light)
  for a in (-1,1):
   if w>=8:warm(x+a*3,h+4,z+f*(d-3))
roadnet()
for k,(x,y,z) in pavs.items():
 pavilion(k,x,y,z,8 if k=='C05' else 7,k!='C05')
 # timber buttress attaching cliff
 if y!=12:
  for a in [-2,2]:
   for i in range(0,abs(z)-4):
    j=z-i*(1 if z>0 else -1);h=y-4-i//5
    if at(x+a,h,j) in rock:break
    pole(x+a,h,j,h+1,beam('z'))
    if i%9==0:put(x+a,h-1,j,lantern(True))
 else:
  for a in range(-6,7):
   for b in range(-6,7):
    if hypot(a,b)<6.6:pole(x+a,6,z+b,y-1,brick)
for k,(par,a) in crowns.items():
 if par=='C05':
  x,y,z=pavs[par];H=y+8;X=x;Z=z
 else:
  x,y,z,w,d,f,F,_,c=houses[par];H=y+F*5+5;X=x+a;Z=z-3
  box(X-3,H-6,Z-3,X+3,H-1,Z+3,frame)
  for i in [-3,3]:
   for j in [-3,3]:pole(X+i,H-6,Z+j,H,beam())
 pavilion(k,X,H,Z,4 if par!='C05' else 6)
 pavs[k]=(X,H,Z)
 u=X+(-2 if a>0 else 2);v=Z
 for h in range(H-9 if par!='C05' else y+1,H+1):
  put(u,h,v-1,beam());put(u,h,v,B('ladder',facing=T,waterlogged=False))
  pole(u,h,v+1,h,0)
 put(u,H+1,v,0);put(u,H+2,v,0)
for args in towers:spiral(*args)
# protect landing links
for y,D in decks.items():
 for x,z in D:
  if all((x+i,z+j) in D for i,j in dirs.values()) and not any(max(abs(x-a),abs(z-b))<=7 for a,b,lo in towers):
   if not at(x,y,z):put(x,y,z,wood)
   if not any(Y==y and hypot(x-X,z-Z)<7 for X,Y,Z in pavs.values()):
    pole(x,y+1,z,y+3,0)
# independently shaped outriggers and lantern strings
for k,(x,y,z,w,d,f,F,role,col) in houses.items():
 for sign in (-1,1):
  for i in range(1,10):
   pole(x+sign*(w-1),y-i-2,z+f*(d-i),y-i,beam('z'))
  for j in range(0,F,2):
   a=x+sign*(w-1);b=z+f*(d+1);h=y+5*j+4
   if not at(a,h-1,b):
    put(a,h,b,beam('z'));put(a,h-1,b,lantern(True))
 if k in ('酒馆','茶室','花房','书铺','染坊','钟表店','B06','木工坊','旅舍','D00','D04'):
  cloth=['red','cyan','orange','green','blue'][people.index(k)%5]
  for a in range(-3,4):
   for b in range(d,d+3):
    put(x+a,y+5-int(b==d+2),z+f*b,B((cloth if a%2 else 'white')+'_wool'))
  for a in [-3,3]:
   pole(x+a,y+1,z+f*(d+2),y+3,fence);put(x+a,y+3,z+f*(d+1),lantern(True));put(x+a,y+4,z+f*(d+1),beam())
 # bluebell roof vents and chimneys
for y,D in decks.items():
 for x,z in sorted(D):
  if (x,z+3) in D and (x,z-3) in D and (x,z+4) not in D and (x,z-4) not in D and x%17==0 and abs(x)<82:
   for j in (-1,1):
    pole(x,y+1,z+3*j,y+6,beam())
    put(x,y+5,z+2*j,support(N if j==1 else T))
    put(x,y+6,z+2*j,beam('z'))
   for a in range(-2,3):
    put(x,y+7,z+a,beam('z'));put(x,y+8,z+a,slab('waxed_weathered_cut_copper'))
   warm(x,y+6,z)
# trim unsupported hanging leaves, ground plants and vine gaps
for i,(n,p) in enumerate(pal[:]):
 if n.split(':')[1] in ('grass','allium','azure_bluet','oxeye_daisy','fern','poppy','cornflower','cave_vines','cave_vines_plant','lantern','nether_brass_lantern'):
  a,b,c=np.where(V==i);j=1 if 'vines' in n or p.get('hanging')=='true' else -1
  V[a[V[a+j,b,c]==0],b[V[a+j,b,c]==0],c[V[a+j,b,c]==0]]=0
for i in (rail0,fence):
 for h,b,a in zip(*np.where(V==i)):
  links={}
  for dr,(du,dv) in dirs.items():
   q=int(V[h,b+dv,a+du]);n=pal[q][0]
   links[dr]=q!=0 and not any(k in n for k in ['lantern','ladder','carpet','potted','flower','vines','chain','chair','support','campfire','lightning','trapdoor'])
  V[h,b,a]=rail(pal[i][0],**links)
used,counts=np.unique(V,return_counts=True)
print('occupied',sum(counts[1:]),len(used),'unknown',set(n for n,p in pal)-reg,'no loot',set(n for n,p in pal)-L.keys())
assert all(pal[i][0] in reg and pal[i][0] in L for i in used[1:])
print('bbox',[(int(q[0])-o,int(q[-1])-o) for q,o in [(np.flatnonzero(V.any((1,2))),240),(np.flatnonzero(V.any((0,2))),144),(np.flatnonzero(V.any((0,1))),224)]])
pickle.dump((V,pal,houses,pavs),open('city.dat','wb'))

