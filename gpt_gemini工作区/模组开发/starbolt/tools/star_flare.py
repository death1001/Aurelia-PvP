"""Procedural expansion sequence, one texture per frame to avoid UV bleeding."""
import numpy as np
from PIL import Image
from pathlib import Path
out=Path(__file__).resolve().parents[1]/'src/main/resources/assets/starbolt/textures/effect'
y,x=np.mgrid[-127.5:128,-127.5:128]/128
r=np.hypot(x,y)
a=np.arctan2(y,x)
def save(key,alpha):
    im=Image.new('RGBA',(256,256),'white')
    im.putalpha(Image.fromarray(np.clip(alpha*255,0,255).astype('uint8')))
    im.save(out/(key+'.png'))
save('halo',np.exp(-5*r*r)*(1-r*r))
save('plume',(np.exp(-10*((x+.16*y*y)/(.84-y*y*.69))**2)*np.maximum(0,1-y*y)*
              (.48+.52*(np.cos(56*y-20*abs(x))>-.28))+np.exp(-850*(x+.16*y*y)**2)*(1-y*y)))
for i in range(6):
    t=i/5
    rays=(.5+.5*np.cos(13*a+np.sin(9*a)*4+t))**18
    rim=.15+.68*t+.08*np.sin(8*a+t)*np.cos(5*a)
    save('nova'+str(i),((1-t)*np.exp(-9*r*r)+
        np.exp(-1000*(r-rim)**2)*(.65+.35*np.cos(6*a))+
        rays*np.exp(-14*(r-.55*t-.16)**2))*np.clip(6*(1-r),0,1))
