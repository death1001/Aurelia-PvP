from PIL import Image,ImageColor
import numpy as np,pickle
V,p,*_=pickle.load(open('city.dat','rb'))
def col(n):
 for q,c in [('light_blue','62bfee'),('cyan_st','2887ba'),('yellow','ffdb8a'),('orange','f29b4d'),('gold','ffc454'),('gilded','efb654'),('blackstone','242132'),('deepslate','35435c'),('tuff','52667a'),('copper','32897f'),('leaves','24604f'),('wood','533831'),('planks','774b3b'),('sea_lantern','9fffff'),('lantern','ffca64'),('beam','765438'),('diorite','c3c7d9')]:
  if q in n:return ImageColor.getrgb('#'+c)
 return (226,220,209)
a,b,c=np.where(V)
x=c*3-b*3+1440;y=930-4*a+b+c
R=np.array([col(n) for n,d in p])[V[a,b,c]].astype(float)
for i in (1,4,10,22):R[V[np.minimum(287,a+i),np.minimum(479,b+i//2),np.maximum(0,c-i//2)]>0]*=.82
O=np.argsort(4*b+4*c+2*a);buf=np.full((1800,2340),-1)
for i in range(6):
 for j in range(6):np.maximum.at(buf,(y[O]+i,x[O]+j),np.arange(len(a)))
im=np.full((1800,2340,3),[18,32,56],np.uint8);im[buf>=0]=R[O[buf[buf>=0]]]
Image.fromarray(im[0:1630,120:2200]).resize((884,693)).save('model.png')
