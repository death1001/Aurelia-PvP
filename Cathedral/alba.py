from lib import *
import pickle
geo=pickle.load(open('geom','rb'))
Q=B('smooth_quartz');P=B(ap+'calcite_bricks');A=B('polished_diorite');C=B('calcite');D=B('light_gray_concrete');G=B('gold_block');L=B('sea_lantern');I=B('quartz_pillar',axis='y');S1=B('light_blue_stained_glass');S2=B('blue_stained_glass');S3=B('cyan_stained_glass');R=B('white_concrete');pi2=pi*2
def disk(x,y,z,r,b):
 for i in range(-r,r+1):
  q=round(sqrt(r*r-i*i));box(x+i,y,z-q,x+i,y,z+q,b)
def cross(x,y,z,r):
 pole(x,y,z,y+r*3,G);box(x-r,y+r*2,z,x+r,y+r*2,z,G);put(x,y+r*2,z,L)
def plinth():
 pts=[(-84,13),(-81,21),(-73,27),(-54,28),(-33,28),(-29,53),(-26,56),(-.75,56),(3,52),(7,28),(63,28),(67,24)]
 for z in range(-210,221):
  w=round(2.5*np.interp(z/2.5,*zip(*(pts if z<=167 else [(66,23.6),(76,23.6),(82,21),(88,11)]))))
  h=0 if z<=167 else -5
  for x in range(-w,w+1):
   j=w-abs(x)
   if h==0:
    for l,k,a,b in [(-23,-20,8,A),(-19,-16,6,P),(-15,-14,3,Q),(-13,-6,2,A),(-5,-4,1,Q),(-3,-1,1,P)]:
     if j>=a:pole(x,l,z,k,b)
   else:pole(x,-16,z,-6,P)
   put(x,h,z,gold if j in [2,6] or abs(x) in [6,21,40] else P if x%9==0 or z%9==0 else Q if abs(x)<6 else A)
   if j==1 or z in [-209,219] or z==167 and abs(x)>=33:
    put(x,h+1,z,rail0)
    if (x+z)%13==0:pole(x,h+1,z,h+3,I);put(x,h+4,z,lantern())
  if 168<=z<=182:
   y=-((z-168)//3);box(-32,-5,z,32,y,z,Q)
   if z%3==2:box(-32,y,z,32,y,z,st('quartz',N))
 for x,z,r,h in [(0,-32,21,0),(0,195,13,-5),(0,68,14,0),(-123,-32,10,0),(123,-32,10,0)]:
  for i in range(-r,r+1):
   for j in range(-r,r+1):
    d=hypot(i,j);a=math.atan2(i,j)
    if d<r:put(x+i,h,z+j,gold if abs(d-r+1)<.7 or abs(d-r*(.55+.32*cos(a*8)))<.8 else L if d<2 else P if d<r*.6 else Q)
 for s in [-1,1]:
  for x,z,y in [(s*42,193,-5),(s*124,-55,0),(s*124,-10,0)]:
   disk(x,y,z,9,L);disk(x,y+1,z,9,Q);disk(x,y+1,z,7,B('water',level=0));disk(x,y+1,z,2,G);pole(x,y+2,z,y+7,I);put(x,y+8,z,L)
def arch(i,r):return round(sqrt(max(0,4*r*r-(abs(i)+r)**2)))
def panel(x,z,f,w,b,h,kind='window'):
 u,v=dirs[f]
 def setv(i,t,y,k,m):pole(x+v*i+u*t,y,z-u*i+v*t,k,m)
 r=w-3
 for i in range(-w,w+1):
  a=h-3-arch(0,r)+arch(i,r)
  for t in [-1,0,1]:
   setv(i,t,b,h,P if t==1 else Q)
   if abs(i)<=r:
    setv(i,t,b if kind=='open' else b+3,a,0)
    if kind!='open' and not t:
     setv(i,t,b+3,a,S1 if abs(i)%4 else Q)
     for y in range(b+6,a,8):setv(i,t,y,y,S3 if i%4 else G)
     if i==0:setv(i,t,a-5,a-4,L)
   if abs(i)<=r+1:setv(i,t,a+1,a+2,Q if t else gold)
  if abs(i)>=w-1:setv(i,2,b,h,I);setv(i,2,b+1,b+3,A);setv(i,2,h-3,h-2,gold)
  if abs(i)<=r:setv(i,2,a+2,a+2,slab('quartz'))
  setv(i,2,h,h,Q)
def rose(x,z,f,w,r,y,h):
 u,v=dirs[f]
 for i in range(-w,w+1):
  X=x+i*v;Z=z-i*u
  for j in range(y-r-4,h+1):
   d=hypot(i,j-y);a=math.atan2(i,j-y)
   for t in [-1,0,1,2]:
    m=Q if j%6 else P
    if d<=r:
     m=0
     if t==0:m=[S1,S2,S3,S1][int((a+pi)*24/pi)%4]
     if t in (1,-1) and (abs(d-r*.28)<.65 or abs(d-r*.81)<.7 or abs(sin(a*8))*d/8<.54 or abs(d-r*(.58+.2*cos(16*a)))<.65):m=Q
     if d<1.6:m=L
    elif d<r+1.3:m=gold
    elif d<r+3:m=I
    elif t==2:m=0
    put(X+u*t,j,Z+v*t,m)
def portal(x,z,f):
 u,v=dirs[f]
 for i in range(-22,23):
  for t in range(-2,6):
   r=9+max(0,t);a=20+arch(i,r)
   X=x+i*v+u*t;Z=z-i*u+v*t
   if t<=1:pole(X,0,Z,44,P)
   if abs(i)<=r:pole(X,1,Z,a,0);pole(X,a+1,Z,a+2,Q if t%2 else gold)
   if r<abs(i)<=r+2:pole(X,1,Z,23,I);pole(X,21,Z,23,gold)
   if t==5:pole(X,39-abs(i)//2,Z,41-abs(i)//2,Q)
 rose(x,z,f,22,18,65,89)
 for i in range(-23,24):
  X=x+i*v;Z=z-i*u;top=115-abs(i)
  pole(X,88,Z,top,P);pole(X+u,89,Z+v,top-2,S1 if i%4 else I);pole(X+2*u,top-1,Z+2*v,top+1,Q)
 cross(x,116,z,3)
def spire(x,y,z,r,h):
 for j in range(h):
  t=max(1,round(r*(1-j/h)))
  for a in range(-t,t+1):
   for b in range(-t,t+1):
    d=max(abs(a),abs(b),(abs(a)+abs(b))*.707)
    if t-1.6<d<t+.3:put(x+a,y+j,z+b,Q if j%10==0 or not a*b or abs(a)==abs(b) else P)
 cross(x,y+h,z,2 if h<30 else 3)
def tower(x):
 z=140
 for f,(u,v) in dirs.items():
  X=x+16*u;Z=z+16*v
  if v==1:
   panel(X,Z,f,16,0,43);rose(X,Z,f,16,11,61,80)
  else:
   panel(X,Z,f,16,0,42,'open' if not v and x*u<0 or v==-1 else 'window');panel(X,Z,f,16,43,80)
  for a in (-8,8):
   panel(X+a*v,Z-a*u,f,8,81,116)
   panel(X+a*v,Z-a*u,f,8,117,151,'open')
  for i in range(-17,18):
   for h in [42,80,116,151]:pole(X+2*u+i*v,h-1,Z+2*v-i*u,h+1,Q)
 for h in [80,116,151]:box(x-16,h,z-16,x+16,h,z+16,P)
 for a in [-15,15]:
  for b in [-15,15]:
   pole(x+a,1,z+b,156,I);spire(x+a,153,z+b,4,24)
 for j in range(11):disk(x,134-j,z,3+j//2,G if j%3 else brass)
 pole(x,134,z,150,chain);put(x,123,z,L)
 spire(x,152,z,15,82)
def roof():
 for i in range(-25,26):
  H=114-round(abs(i)*1.08)
  for j in range(-145,156):
   if abs(j+32)<abs(i):continue
   pole(i,H-2,j,H,Q if j%22==0 else P)
  for j in range(-112,113):
   if abs(j)<abs(i):continue
   pole(j,H-2,i-32,H,Q if j%22==0 else P)
 for j in range(-144,154,11):pole(0,115,j,117,I)
 for a in range(-23,24):
  for b in range(-23,24):
   d=max(abs(a),abs(b),.707*(abs(a)+abs(b)))
   if 20<d<=23:
    angle=math.atan2(a,b);s=abs(sin(4*angle))
    pole(a,90,b-32,141,I if s>.84 else P)
    if s<=.84:pole(a,114,b-32,136-int(s*6),S1 if s>.08 else Q)
    for h in [108,139]:put(a,h,b-32,gold)
   if d<21:pole(a,85,b-32,116,0)
 spire(0,141,-32,21,58)

