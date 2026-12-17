from pathlib import Path
def change(name,old,new):
 p=Path(name+'.py');s=p.read_text();assert old in s;p.write_text(s.replace(old,new))
change('city','B(ff+n,facing=face,**p)','B(ff+n,facing=face,waterlogged=False,**p)')
change('city','p(a,h+1,0,gold)','p(a,top+d+2+(d-2)//3,0,gold)')
change('city','p(0,top+d+2,0,B(sup','p(0,top+d+2+(d-2)//3,0,B(sup')
change('city','p(a,Y+1,d+3,rail0)','p(a,Y+1,d+3,rail0 if a%2 else B("mcwtrpdoors:spruce_classic_trapdoor",facing=back,half="bottom",open=True,powered=False,waterlogged=False))')
change('city','p(0,H+3,4,B(sup','p(0,H+5,0,B("bell",facing=face,powered=False,attachment="ceiling"));p(0,H+6,0,beam());p(0,H+3,4,B(sup')
change('city','for h in (H+2,H+5)','for h in (H+2,H+4)')
change('city','for a in range(-w-2,w+3):\n  for b in range(-d-2,d+3):\n   t=', 'for a in range(-w-2,w+3):\n  for b in range(-d-2,d+3):\n   t=')
change('build','if side==1 and abs(i)<2','if abs(i)<2')
change('build','for k,(x,y,z,w,d,f,F,role,col) in houses.items():','''for k,(x,y,z,w,d,f,F,role,col) in houses.items():
 # sloping stone corbels below the foundations''')
change('build','# trim unsupported','''# independently shaped outriggers and lantern strings
for k,(x,y,z,w,d,f,F,role,col) in houses.items():
 for sign in (-1,1):
  for i in range(1,10):
   pole(x+sign*(w-1),y-i-2,z+f*(d-i),y-i,zbeam if False else beam('z'))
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
# trim unsupported'''.replace("zbeam if False else ",""))
p=Path('base.py');s=p.read_text();a=s.index(' for j in range(67):');b=s.index('def garden()',a)
p.write_text(s[:a]+''' for j in range(24):
  x=rd(-159,159);z=rd(-65,-11);y=rd(-178,-72);r=rd(3,11);skew=rng.uniform(-.48,.55)
  for i in range(rd(3,7)):
   X=x+rd(-r,r);Z=z+rd(-r,r);Y=y+rd(-r,r);u=rd(2,r);v=rd(2,r);h=rd(3,2*r)
   for k in range(-h,h//2+1):
    t=max(.15,1-abs(k)/(h*(1.1 if k<0 else .65)))
    ball(X+round(k*skew),Y+k,Z+k//5,round(u*t),0,round(v*t),rock[((k+X//3)//3)%5])
   drop(X-round(h*skew),Y-h-1,Z-h//5,rd(2,9))
''' +s[b:])

