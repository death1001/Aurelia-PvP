from walk import *
from PIL import Image,ImageColor
def color(n):
 for q,c in [("leaves","619340" if 'oak' in n else "819e43" if 'azalea' in n else "406849"),('vines','7a992a'),('grass','89ad57'),('moss','788652'),('lantern','ffca59'),('gilded','efbe60'),('gold','fab936'),('froglight','ffda92'),('oxidized','368879'),('weathered','54a58f'),('copper','bb6d3b'),('daub','f9e7c7'),('window','84b4be'),('campfire','ff9845'),('shutter','805132'),('brick','b65537' if 'stone' not in n else '999188'),('granite','986a54'),('deepslate','364350'),('red_wool','bf232c'),('planks','996940'),('dark_oak','503420'),('beam','583925'),('spruce','765032'),('chain','554444'),('terracotta','685047'),('dripstone','977e69'),('tuff','676963'),('stone','8b8985')]:
  if q in n:return ImageColor.getrgb('#'+c)
 return (135,128,119)
def view(north=False):
 t=v[:,::-1,::-1] if north else v
 col=np.array([color(n) for n,k in p])
 a,b,c=np.where(t)
 X=2*c+b//2;Y=2*(385-a)+b//2-c//8+70
 img=np.zeros((1000,1100,3),np.uint8);img[:]=[184,211,226]
 order=(b.astype(float)+.25*a+.25*c).argsort()
 for i,j,k,s in [(0,0,0,1.0),(1,0,0,.72),(0,1,0,.88)]:
  m=t[a+i,b+j,c+k]==0
  ids=order[m[order]]
  u,w,h=a[ids],b[ids],c[ids]
  R=col[t[u,w,h]]*s
  for shift in (2,6,13,25,48):
   R[t[np.minimum(383,u+shift),np.minimum(271,w+shift//2),h-shift//2]!=0]*=.86
  if not i:continue
 # depth sorted surface centers
 m=(t[a+1,b,c]==0)|(t[a,b+1,c]==0)|(t[a,b,c+1]==0)
 ids=order[m[order]];u,w,h=a[ids],b[ids],c[ids]
 R=col[t[u,w,h]].astype(float)
 for shift in (2,6,13,25,48):
  R[t[np.minimum(383,u+shift),np.minimum(271,w+shift//2),h-shift//2]!=0]*=.83
 R[t[u+1,w,h]!=0]*=.78
 buf=np.full(img.shape[:2],-1,int)
 for i,j,s in [(1,1,.83),(1,0,.89),(0,1,.94),(0,0,1),(2,0,.85),(0,2,.78)]:
  np.maximum.at(buf,(Y[ids]+j,X[ids]+i),np.arange(len(ids)))
 img[buf>=0]=R[buf[buf>=0]]
 Image.fromarray(img[80:900]).save('north.png' if north else 'south.png')
view();view(True)
