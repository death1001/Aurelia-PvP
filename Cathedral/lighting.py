from survey_ground import *
v,p,*_=pickle.load(open('city.dat','rb'))
orig=v.copy()
def b(s):
 return next(i for i,(name,d) in enumerate(p) if name=='minecraft:'+s)
warm=b('ochre_froglight');ice=b('sea_lantern');trim=b('gold_block');ivory=b('smooth_quartz');ch=b('chain')
def at(x,y,z):return v[32+y,z+240,x+144]
def put(x,y,z,i):v[32+y,z+240,x+144]=i
def rod(x,y,z,h,i):
 for j in range(y,h+1):put(x,j,z,i)
def pendant(x,y,z,r):
 # Hang from first overhead block
 top=next((j for j in range(y+4,110) if at(x,j,z)),None)
 if not top:return
 rod(x,y,z,top-1,ch)
 for a in range(-r,r+1):
  for c in range(-r,r+1):
   d=np.hypot(a,c)
   if not a*c or abs(d-r)<.48:put(x+a,y,z+c,trim)
   if abs(d-r)<.48 and (a*c==0 or abs(a)==abs(c)):
    put(x+a,y-1,z+c,warm);put(x+a,y+1,z+c,ice)
 put(x,y-1,z,trim);put(x,y-2,z,warm)
def floor():
 for z in range(-185,154):
  for x in range(-110,111):
   if not ((abs(x)<44 and -145<=z<154) or (abs(z+32)<22 and abs(x)<=110) or (z<-145 and x*x+(z+145)**2<42**2)):continue
   y=4 if -139<=z<=-109 and abs(x)<=13 else 3 if -140<=z<=-61 and abs(x)<=18 else 0
   if not at(x,y,z):continue
   if (abs(x) in [4,12,18,26,34,40] and z%6==0) or (abs(z+32) in (4,12,18) and x%6==0) or (z<-145 and x%7==0 and z%7==0):
    put(x,y,z,warm if abs(x) in (4,18,34) else ice)
    for dx,dz in [(-1,0),(1,0),(0,1),(0,-1)]:
     if at(x+dx,y,z+dz) in [ivory,b('polished_diorite')]:put(x+dx,y,z+dz,trim)
 for x in range(-20,21,5):
  for z in [138,145,152]:put(x,20,z,warm)
def decorate():
 floor()
 for s in [-1,1]:
  for z in list(range(-140,-56,12))+list(range(-4,125,12)):
   x=s*33;pendant(x,11,z,2)
  for z in [-145,-122,-100,-78,-55,-10,12,35,58,80,102,125]:
   for u in [-1,1]:
    x=s*22+u*4
    for base in [6,20,38,53]:
     put(x-u,base+2,z,trim);put(x,base+2,z,trim);put(x,base+1,z,ice);put(x,base,z,warm);put(x,base-1,z,trim)
  for z in range(-5,119,6):
   if 54<z<64:continue
   for x in (6,18):put(s*x,3,z+1,warm)
  for x in [17,34,50,67,84,101]:
   for dz in [-12,12]:pendant(x*s,14,-32+dz,2)
  for z in [-122,-99,-76,1,23,45,68,90,113]:
   pendant(s*10,15,z,3)
  for a in range(10):
   x=round(s*32*np.cos(a*np.pi/20));z=-145-round(32*np.sin(a*np.pi/20));pendant(x,13,z,2)
  for y in [6,13,20]:
   for dx,dz in [(1,0),(-1,0),(0,-1),(0,1)]:put(s*37+dx*2,y,136+dz*2,warm)
  for x in [s*28,s*45]:pendant(x,30,147,3)
 for z in [-156,-136,-101,-80,-58,-32,-5,20,45,70,95,120]:
  pendant(0,19,z,4 if z!=-32 else 7)
 for y in [18,37,67,90]:
  for x in range(-20,21):
   for z in range(-52,-11):
    if at(x,y,z)==trim and (x+z)%3==0:put(x,y,z,warm)
 # illuminated tracery
 for y in range(10,90):
  for z in [154,155,156]:
   for x in range(-55,56):
    if at(x,y,z)==trim and y%3==0:put(x,y,z,ice)
def levels(a):
 # conservative, air-only block light
 light=np.where((a==warm)|(a==ice),15,0).astype(np.int8)
 for j in range(14):
  out=light.copy()
  for i in range(3):
   hi=[slice(None)]*3;lo=hi.copy();hi[i]=slice(1,None);lo[i]=slice(None,-1);hi=tuple(hi);lo=tuple(lo)
   np.maximum(out[hi],light[lo]-1,out=out[hi]);np.maximum(out[lo],light[hi]-1,out=out[lo])
  light=np.where((a==0)|(light>0),out,0)
 return light
def report(a):
 q=levels(a[32:49,50:396,30:259]);z,x=np.mgrid[-190:156,-114:115]
 area=((abs(x)<43)&(z>=-145)&(z<152))|((abs(x)<110)&(abs(z+32)<21))|((z<-145)&(x*x+(z+145)**2<41**2))
 mask=area&(a[33,50:396,30:259]==0)&(a[34,50:396,30:259]==0)&(a[32,50:396,30:259]!=0)
 val=q[1][mask];print(len(val),val.mean(),val.min(),np.sum(val==0),np.sum(val<5))
 return np.argwhere(mask&(q[1]<5))
if __name__=='__main__':
 report(orig);decorate();v[28:35,459,138:151]=0
 for z,x in report(v):
  if (x+z)%3==0 and at(x-114,0,z-190) in [ivory,b('polished_diorite'),b('gold_block'),31]:put(x-114,0,z-190,ice)
 report(v);print('new',np.sum((v!=orig)&((v==warm)|(v==ice))))
 pickle.dump((v,p,{},{}),open(work/'city.dat','wb'))
