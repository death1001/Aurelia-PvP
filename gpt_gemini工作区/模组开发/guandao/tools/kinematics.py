from motion import *
import glob
rest=rig(glob.glob('../../../mods/epic-fight*.jar')[0])
mesh=json.loads((BASE/'src/main/resources/assets/guandao/models/item/held.json').read_text())['elements']
corners=np.array([p for b in mesh for p in [b['from'],b['to']]])
xyz=(corners-8)*1.09/16
vertices=np.array([-xyz[:,2],xyz[:,0],-xyz[:,1]-.1925]).T
def assess(v):
 l=make_pose(rest,[0,*v])
 w={'Root':np.eye(4)}
 for k,(pa,_) in rest.items():
  if pa:w[k]=w[pa]@l[k]
 axis=-w['Tool_R'][:3,2]
 grip=w['Tool_R'][:3,3]
 diff=w['Tool_L'][:3,3]-grip
 assert np.linalg.norm(diff-axis*diff.dot(axis))<.001
 pts=grip+vertices@w['Tool_R'][:3,:3].T
 head=(w['Head']@np.array([0,.21,0,1]))[:3]
 d=np.linalg.norm(pts-head,axis=1).min()

 return d,pts[:,1].min()+.76,pts[vertices[:,2]<-.55,1].min()+.76

if __name__=='__main__':
 for name,keys in clips.items():
  a=np.array([assess(sample(keys,t)) for t in np.arange(0,keys[-1][0],.25)])
  assert a[:,0].min()>.25 and a[:,1].min()>0, name
  print(name,a.min(0).round(3),a.argmin(0)/4)
  if name in ('cleave','drag'):
   for v in keys:print(v[0],np.array(assess(v[1:])).round(3))

