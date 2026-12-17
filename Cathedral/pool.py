from spots import *
from collections import Counter
for l in open('../Bazaar4/visit.txt',encoding='utf-8-sig'):
 n,x,y,z=l.split();f=next(t[7] for t in csv.reader(open('../Bazaar4/lots.csv',encoding='utf-8-sig')) if t[1]==n)
 L.append((n,int(x),int(y),int(z),dict(S=180,N=0,E=90,W=-90)[f]))
L+= [('浮空圣所正殿',13824,545,-2827,180),('浮空圣所前庭',13824,545,-2780,180),('浮空圣所东翼',13876,571,-2788,135),('浮空圣所西翼',13772,571,-2788,-135)]
for l in open('../gpt_gemini工作区/建筑项目/cloud16/tour.txt',encoding='utf-8-sig').readlines()[9:73]:
 if '@s' in l:
  x,y,z,r,_=map(float,l.split('@s')[1].split());L.append(('树城'+l.split()[0],math.floor(x),int(y),math.floor(z),int(r)))
L[14]=('外城水门巡道',14944,119,-1712,90)
L[6]=('引水渠拱脚',14108,66,-1866,180)
if __name__=='__main__':
 for name,x,y,z,r in L:
  c=Counter(block(x+i,y-1,z+j)for i in range(-6,7)for j in range(-6,7))
  print(name,*[k for k,v in c.most_common(3)])
 print([(a,block(14944+a,62,-1712))for a in range(0,65,4)])

