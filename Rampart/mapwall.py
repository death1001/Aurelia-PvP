from install import *
s=['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 2440 2430"><rect width="2440" height="2430" fill="#132c38"/><g transform="translate(-13084,3570)" font-family="Microsoft YaHei" fill="#f8e7c0" text-anchor="middle">']
def label(x,z,t,size=32):s.append(f'<text x="{x}" y="{z}" font-size="{size}">{t}</text>')
label(14304,-3475,'奥瑞利亚   /   外城防线',52)
s.append('<polygon points="'+' '.join(f'{x},{z}'for x,z in P)+'" fill="#264752" stroke="#e8be7c" stroke-width="12"/>')
for x in range(13400,15300,200):
 s.append(f'<path d="M{x} -3320v1910" stroke="#5a7777" opacity=".45" stroke-width="2"/>')
 label(x,-1190,x,22)
for z in range(-3200,-1300,200):
 s.append(f'<path d="M13312 {z}h1984" stroke="#5a7777" opacity=".45" stroke-width="2"/>')
 label(13200,z,z,22)
for j,i in zip(*np.where(np.load('map.npy')==2)):
 s.append(f'<rect x="{12800+i*16}" y="{-3584+j*16}" width="16" height="16" fill="#427c86"/>')
for x,z,*_ in towers:s.append(f'<rect x="{x-11}" y="{z-11}" width="22" height="22" fill="#fff1ca" stroke="#122e35" stroke-width="3"/>')
for (x,z,f,y),name,(a,b) in zip(visits,'北东南西海',[(0,-45),(-105,12),(0,75),(107,12),(0,-58)]):
 s.append(f'<circle cx="{x}" cy="{z}" r="17" fill="#ee8958"/>')
 label(x+a,z+b,name+'门')
for x,z,name in [(14304,-2825,'圣都皇宫'),(13824,-2840,'浮空圣所'),(14845,-2816,'云上树城'),(13680,-2270,'白昼大教堂'),(14304,-2390,'内城'),(14232,-1740,'冒险者集市')]:label(x,z,name)
label(14304,-1148,'北 ↑     浅金为墙线及塔楼    ·    蓝绿色为检测到建筑特征方块的区块    ·    网格间距 200 格',26)
Path('map.svg').write_text(''.join(s)+'</g></svg>',encoding='utf8')
import install
install.live=stage
lines=[]
for (x,z,f,y),name,yaw in zip(visits,['北门','东门','南门','西门','水门'],[0,90,180,-90,180]):
 for l,n in [(f,'门下' if name!='水门' else '水面，入水'),(y,'巡道')]:
  assert free(x,l,z);lines.append(f'{name} · {n}  /tp @s {x+.5} {l} {z+.5} {yaw} 0')
for x,z,f,y,r,dx,dz in towers:
 lines.append(f'方塔望台  /tp @s {x+.5} {r+1} {z+.5} 180 8')
Path('tour.txt').write_text('\n'.join(lines),encoding='utf-8-sig')
