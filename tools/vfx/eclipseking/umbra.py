"""Spherical Voronoi obsidian and two radial feather masks. Seed 4145."""
import numpy as np,sys
from pathlib import Path
from PIL import Image
out=Path(sys.argv[-1])/'textures/fx/radiance'
rng=np.random.default_rng(4145)
def save(name,*channels):
 im=Image.fromarray(np.clip(np.stack(channels,-1),0,255).astype('uint8'))
 im.save(out/(name+'.png'))
lat,lon=np.mgrid[-np.pi/2:np.pi/2:512j,0:2*np.pi:1024j]
x,y,z=np.cos(lat)*np.cos(lon),np.sin(lat),np.cos(lat)*np.sin(lon)
def noise(s):
 return (np.sin(s*(x+y*.4))+np.sin(s*(z-y*.84))+.65*np.cos(s*(x+z-y)))/2.65
w=noise(13)*.05+noise(34)*.022+noise(91)*.009+noise(215)*.004
a=b=np.full_like(x,10.)
for v in rng.normal(size=(64,3)):
 i,j,k=v/np.linalg.norm(v)
 d=1-(x+w)*i-(y-w)*j-(z+w*.62)*k
 b=np.minimum(b,np.maximum(a,d));a=np.minimum(a,d)
s=(b-a)*300
f=np.exp(-s)*(.6+.4*noise(8))
h=np.exp(-s*5)
m=7+4*noise(34)+2*noise(128)
save('rift',m+205*f+99*h,m*.57+41*f+89*h,m+6+17*f+19*h,np.full_like(m,255))
Y,X=np.mgrid[-1:1:768j,-1:1:768j]
r=np.hypot(X,Y);t=np.arctan2(Y,X)
f=lambda a: np.clip(a,0,1)
a=.5+.5*np.sin(47*t+7*np.sin(9*t)+4*np.cos(21*t+r*19))
b=.5+.5*np.cos(137*t+12*np.sin(11*t+r*13))
edge=np.exp(-abs(r-.583)*130)
flare=np.exp(-abs(r-.583)*10)*(a*.62+b*.33+.28)
save('diadem',255+0*r,77+128*edge+42*a,25+110*edge,255*f(edge+flare)*f((1-r)*9)*f((r-.54)*40))
u,v=np.mgrid[0:1:512j,0:1:256j]
filament=(.5+.5*np.sin(6*np.pi*v+u*7+np.sin(11*u)))**4
save('spire_r',255+0*u,81+150*filament,22+101*filament,255*f(6*u)*f(5*(1-u))*(.4+.6*filament))

# Exact radial falloff. The outermost texels stay transparent even with repeating UVs.
save('impact_r',255+0*r,255+0*r,255+0*r,255*f((1-r)*240)*(.81+.19*np.cos(36*t+2*np.sin(r*10))**12))
