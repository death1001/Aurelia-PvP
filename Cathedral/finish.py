from interior import *
plinth();nave();portal(0,155,T);tower(-39);tower(39);roof();furnishings();loft()
for s in [-1,1]:
 for z in [-55,-9]:
  for i in range(-7,8):
   x=34*s+i;y=17+arch(i,7)
   pole(x,1,z,y,0);box(x,1,z-3,x,y,z+3,0);box(x,y+1,z-2,x,y+2,z+2,gold if abs(i)==7 else Q)
 for i in range(3):box(min(s*(18+i),s*18),0,-134,max(s*(18+i),s*18),3-i,-65,P)
 for z in range(-140,124,9):
  for x in [8,30,41]:
   if at(s*x,0,z) and not at(s*x,1,z):put(s*x,0,z,L)
 for z in range(-140,125,22):
  for x in [24,43]:
   pole(x*s,24,z,44,chain);put(x*s,23,z,lantern(True))
 for z in [-145,-122,-100,-77,12,35,57,80,102]:
  for x in range(23,52):
   y=82-round(sqrt(1-((x-23)/30)**2)*14)
   put(s*x,y+5,z,slab('quartz'))
 for x in [-39,39]:
  box(x-16,44,155,x+16,46,157,P)
  for a in [-8,0,8]:pole(x+a,118,157,150,I)
 for i in range(-12,13):
  x=s*6;put(x,0,i-32,L if i%4==0 else gold)
 for z in [-180,-167,-156]:
  x=round(s*sqrt(39**2-(z+145)**2));statue(x,1,z);put(x,11,z,L)
 for i in range(-20,21,5):
  pole(i,1,164,3,I);put(i,4,164,lantern())
 for a in range(-22,23):
  if abs(a)<=8:box(a,1,164,a,4,164,0)
# emphasize ribs in roof planes
for i in range(-24,25):
 h=115-round(abs(i)*1.08)
 for z in range(-145,155,15):
  if abs(z+32)>25:put(i,h,z,st('quartz',W if i>0 else E))
 for x in range(-110,111,15):
  if abs(x)>25:put(x,h,-32+i,st('quartz',N if i>0 else T))
for x,z,y,r,h in [(-39,140,152,15,82),(39,140,152,15,82),(0,-32,141,21,58)]:
 for j in range(h):
  t=max(1,round(r*(1-j/h)))
  for k in range(8):
   a=pi*(k+.5)/4;dx=round(t*cos(a)*1.1);dz=round(t*sin(a)*1.1)
   put(x+dx,y+j,z+dz,G if j%15==0 else I)
   if j<h*.32:
    put(x+round(t*.92*cos(k*pi/4)),y+j,z+round(t*.92*sin(k*pi/4)),S1)
for y,z,x in zip(*np.where(V==rail0)):
 V[y,z,x]=rail(**{f:bool(V[y,z+v,x+u]) for f,(u,v) in dirs.items()})
reg=set(json.load(open('reg.json')));assert all(n in reg for n,d in pal)
print(len(pal),np.count_nonzero(V));pickle.dump((V,pal,{},{}),open('city.dat','wb'))

