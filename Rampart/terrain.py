from plan import *
H=pickle.load(open('h','rb'))
def ground(x,z):return int(H[region(x,z)][ind(x,z)][z%16,x%16])
edges=[]
for i,((x,z),(X,Z)) in enumerate(zip(P,P[1:]+P[:1])):
 a,b=(min(x,X),z) if z==Z else (min(z,Z),x)
 L=abs(x-X)+abs(z-Z)
 def pos(t,d=0,b=b,r=z==Z):return (t,b+d) if r else (b+d,t)
 edges.append((a,b,L,pos,z==Z))
 if __name__=='__main__':
  h=np.array([[ground(*pos(t,d)) for d in range(-9,10)] for t in range(a,a+L)])
  print(i,a,b,L,h.min(),h.max(),[int(np.median(h[j:j+96])) for j in range(0,L,96)])
  if i in gates:
   for k in range(gates[i]-96,gates[i]+97,32):
    r=np.array([ground(*pos(k+t,d)) for d in range(-16,17) for t in range(-10,11)])
    print(k,r.min(),r.max(),int(r.mean()),end=' | ')
   print()
