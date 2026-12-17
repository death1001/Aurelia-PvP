from plan import *
v,p=pickle.load(open('v5.dat','rb'));v[v==65535]=0
def color(n):
 for t,c in [('leaves','568b46'),('grass','789553'),('daub','f1dfba'),('deepslate','3c4155'),('gilded','e6ad54'),('copper','499e93'),('water','4992ac'),('lantern','ffdf62'),('wool','a43f35'),('window','97cbce'),('stone','94918d'),('brick','a55a46'),('andesite','9c9b9a'),('dirt','9a7156'),('gravel','b0aba6'),('beam','4d3226'),('oak','613b2a'),('spruce','926744'),('terracotta','efe2c9')]:
  if t in n:return list(bytes.fromhex(c))
 return [162,127,85]
a,b,c=np.where(v);x=c*4+b;y=b*3-3*a+420-c//2;B=np.full((1400,1610),-1)
order=np.argsort(b*3+a*4-c*.75)
R=np.array([color(n) for n,d in p])[v[a,b,c]].astype(float)
for i in (1,4,9,15):R[v[np.minimum(143,a+i),np.minimum(319,b+i//2),np.maximum(0,c-i//2)]>0]*=.83
for i in range(4):
 for j in range(4):np.maximum.at(B,(y[order]+i,x[order]+j),np.arange(len(a)))
img=np.full((1400,1610,3),[38,57,61],np.uint8);img[B>=0]=R[order[B[B>=0]]]
Image.fromarray(img[80:1200]).resize((805,560)).save('view.png')
