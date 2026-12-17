from scan import *
from functools import lru_cache
import math,csv
@lru_cache(5)
def reg(n):return (world/'region'/n).read_bytes()
@lru_cache(500)
def sec(cx,cz):
 c=parse(rec(reg(region(cx*16,cz*16)),ind(cx*16,cz*16)));assert c['DataVersion']==3465
 return {int(s['Y']):s['block_states'] for s in c['sections'] if 2<=s['Y']<=50 and 'block_states' in s}
@lru_cache(1000)
def tile(cx,cy,cz):
 b=sec(cx,cz)[cy]
 return np.array([str(t['Name']).split(':')[1] for t in b['palette']],object)[unpack(b)]
def block(x,y,z):return tile(x//16,y//16,z//16)[y%16,z%16,x%16]
L=[('皇宫前庭',14304,233,-2706,180),('御座大殿',14304,233,-2761,180),('空中花园台地',14304,164,-2524,180),('皇家赛车场',14653,175,-2569,128),('圣城正门',14304,81,-2091,180),('商业大道',14304,83,-2221,180),('引水渠',14108,105,-1866,180),('仪仗桥',14304,68,-2016,180),('协会演武场',14232,77,-1858,0),('巨剑喷泉广场',14232,80,-1754,180)]
for l in open('../Rampart/tour.txt',encoding='utf-8-sig'):
 if '门下' in l or '水面' in l:
  x,y,z,r,_=map(float,l.split('@s')[1].split());L.append(('外城'+l[:2],math.floor(x),int(y),math.floor(z),int(r)))
if __name__=='__main__':
 for name,x,y,z,r in L:
  print(name,[(j+1,block(x,j,z))for j in range(y+9,45,-1) if block(x,j,z)!='air' and block(x,j+1,z)=='air'][:4])

