"""Generate editable Bedrock/Blockbench clips. Coordinates below are runtime local degrees, 20 ticks/s.
Every row is choreographed directly; no sampled screen movement or animation events trigger gameplay."""
from pathlib import Path
import json, math
P=Path(__file__).resolve().parents[1]; A=P/'src/main/resources/assets/eclipseking'
# spine X/Y; right shoulder X/Z; left shoulder X/Z; right/left elbow flex; hip R/L; knee R/L; wrist yaw; COM drop in pixels
# Positive X sends a downward limb forward (model-forward is -Z after the player yaw correction).
D={
'neutral':(0,0,0,0,0,0,0,0,0,0,0,0,0,0),
'coil':(7,-37,-38,-29,32,17,34,46,17,-11,-30,-8,-28,1.1),
'sweep':(-6,36,51,39,43,24,15,31,-9,22,-10,-28,33,.7),
'follow':(-8,40,57,28,36,19,11,31,-7,19,-12,-27,27,.75),
'low':(-14,25,-31,20,27,13,41,40,29,-10,-44,-9,22,2.1),
'rise':(10,-24,83,-23,55,17,25,30,-7,17,-9,-26,-21,.45),
'load':(15,-16,104,-20,64,23,46,50,21,-18,-34,-23,-22,1.4),
'apex':(17,-18,123,-13,83,26,40,49,25,-12,-43,-18,-16,1.9),
'slam':(-22,14,-29,18,8,16,9,25,53,-4,-80,-28,15,4.0),
'brace':(-11,9,-21,12,12,14,16,29,44,0,-62,-24,10,3.4),
'ward':(-6,12,39,-11,56,-13,32,60,17,-12,-30,-18,39,1.6),
'flinch':(-13,19,30,-14,67,-17,38,76,26,-13,-42,-22,46,2.6),
'ram':(1,-23,62,22,87,-5,14,15,-5,24,-12,-31,-18,1.4),
'lift':(-7,-12,29,-18,22,14,36,41,78,-2,-95,-6,-12,.65),
'stomp':(-14,9,4,8,-10,17,19,21,28,4,-47,-14,16,2.8),
'step':(-6,7,-8,8,0,14,18,22,13,6,-23,-13,9,1.5),
'launch':(-15,-9,64,-18,36,15,29,34,43,-30,-52,-28,-38,2.7),
'drive':(-18,-10,67,-16,42,18,23,31,-30,50,-23,-82,-42,1.4),
'drive2':(-18,-10,68,-16,42,18,24,32,52,-30,-84,-22,-43,1.4),
'stop':(-17,12,1,13,-8,23,19,33,39,-14,-70,-24,23,3.4),
'call':(3,-13,11,-14,88,17,32,56,10,-8,-15,-12,-12,.65),
'point':(6,-18,14,-17,125,11,30,24,16,-5,-23,-14,-10,1),
'seal':(2,-10,9,-12,99,18,28,42,9,-5,-14,-10,-5,.6),
'set':(6,-10,61,-18,37,19,42,55,22,-7,-37,-13,-28,1.6),
'stake':(-13,11,4,7,20,19,26,49,30,-9,-49,-18,-2,2.8),
'hold':(-8,6,2,6,53,16,26,54,25,-6,-39,-14,0,2.3),
'judge':(8,-11,23,13,105,31,29,31,13,0,-17,-9,3,.8),
'fold':(-20,0,47,-20,52,20,54,58,42,30,-76,-52,-22,3.5),
'unfurl':(14,0,28,41,29,-41,25,24,11,-13,-15,-19,8,1.0),
'float':(6,-4,35,25,39,-25,31,38,19,-18,-44,-23,-8,0),
'gather':(13,-3,64,39,76,-37,54,52,31,-17,-58,-23,-25,0),
'crown':(18,0,95,25,111,-26,23,24,25,-17,-49,-22,-20,0),
'verdict':(-16,9,-9,38,5,-34,13,16,48,0,-65,-28,14,.15),
'fall':(-9,4,10,21,22,-23,30,31,54,-9,-73,-30,-6,0),
'kneel':(-25,8,16,15,24,-8,40,49,71,-21,-102,-70,6,5.5),
'weary':(-15,3,11,8,15,-4,36,34,54,-12,-77,-43,2,4.2)
}
D.update({
'weight':(-9,-6,17,-12,32,19,39,46,30,9,-54,-31,-15,2.2),
'stamp_load':(-10,-8,33,-19,32,19,40,49,60,10,-87,-36,-17,2.1),
'order':(-10,14,55,12,82,18,18,20,25,-8,-41,-15,11,2.0),
'reel':(-6,-21,18,-22,31,13,65,61,14,-10,-25,-14,-23,1.2),
'standard':(9,-12,86,-12,54,12,35,47,22,-6,-37,-13,-16,.7),
'declare':(-12,6,6,6,36,19,24,40,35,-5,-53,-17,3,2.9),
})
C={
'cleave':[(0,'neutral'),(3.8,'coil'),(5,'sweep'),(7,'follow'),(12,'neutral')],
'riser':[(0,'neutral'),(5.5,'low'),(7,'rise'),(9.5,'rise'),(15,'neutral')],
'breaker':[(0,'neutral'),(6,'load'),(11.4,'apex'),(13,'slam'),(16,'brace'),(19,'brace'),(24,'neutral')],
'guard':[(0,'neutral'),(2.5,'ward'),(60,'ward')],
'counter':[(0,'ward'),(3.5,'flinch'),(5,'ram'),(8,'ram'),(13,'neutral')],
'stomp':[(0,'neutral'),(2.5,'weight'),(6,'lift'),(7.9,'stamp_load'),(9,'stomp'),(10,'step'),(12,'neutral')],
'charge':[(0,'neutral'),(6,'low'),(10,'launch'),(11.5,'drive'),(15,'drive2'),(18.5,'drive'),(22,'drive2'),(23,'drive2'),(24.25,'stop'),(26,'neutral')],
'sentence':[(0,'neutral'),(6,'reel'),(14,'standard'),(20,'apex'),(24,'order'),(27,'neutral')],
'submit':[(0,'neutral'),(6,'set'),(11,'stake'),(14,'fold'),(17,'neutral')],
'summon':[(0,'neutral'),(4,'reel'),(9,'standard'),(11.25,'declare'),(12,'neutral')],
'ascend2':[(0,'neutral'),(5,'low'),(10,'fold'),(14,'unfurl'),(21,'judge'),(30,'neutral')],
'ascend3':[(0,'neutral'),(6,'kneel'),(10,'fold'),(14,'unfurl'),(20,'crown'),(24,'judge'),(30,'neutral')],
'totality':[(0,'neutral'),(5,'unfurl'),(16,'float'),(29,'gather'),(48,'crown'),(68,'gather'),(92,'crown'),(96,'crown'),(100,'verdict'),(107,'fall'),(117,'fall'),(122,'kneel'),(126,'kneel'),(134,'weary'),(140,'neutral')]}
def pose(s):
 a,b,r,z,l,w,er,el,hr,hl,kr,kl,wy,drop=D[s]
 return {'body':(a,b,b*.075),'head':(-a*.53,-b*.58,-b*.065),'arm_r':(r,b*.12,z),'arm_l':(l,-b*.15,w),'elbow_r':(er,0,-er*.08),'elbow_l':(el,0,el*.09),'hand_r':(-er*.36,wy*.24,0),'hand_l':(-el*.34,0,0),'red_grip':(-r*.17,wy,-z*.13),'leg_r':(hr,-b*.08,3 if drop>0 else 0),'leg_l':(hl,b*.08,-3 if drop>0 else 0),'knee_r':(kr,0,0),'knee_l':(kl,0,0),'foot_r':(-.7*(hr+kr),0,0),'foot_l':(-.72*(hl+kl),0,0),'cape':(min(0,-abs(a)*.63-abs(b)*.2),b*-.19,0),'cape_l':(-abs(a)*.24,-b*.10,abs(b)*.11),'cape_r':(-abs(a)*.28,-b*.10,-abs(b)*.1),'tabard':(abs(hr+hl)*.15,0,b*.1),'sunwheel':(-a*.1,b*.11,b*.14),'root#position':(0,-drop,0)}
out={'format_version':'1.8.0','animations':{}}
for name,keys in C.items():
 bones={}; 
 for t,k in keys:
  for target,v in pose(k).items():
   n,_,field=target.partition('#'); prop=field or 'rotation'; tr=bones.setdefault(n,{}).setdefault(prop,{})
   # Runtime uses Gecko pivots reflected about X; editable Bedrock authoring angles are inverse along X/Y.
   vec=((-v[0],-v[1],v[2]) if prop=='rotation' else (-v[0],v[1],v[2]))
   tr[format(t/20,'.5g')]={'post':[round(q,3) for q in vec],'lerp_mode':'linear'}
 out['animations']['animation.eclipseking.'+name]={'animation_length':keys[-1][0]/20,'bones':bones}
f=A/'animations/eclipse_king_combat.animation.json';f.parent.mkdir(exist_ok=True);f.write_text(json.dumps(out,separators=(',',':')),'utf-8')
print('combat clips',len(C),'authored poses',len(D),'key channels',sum(len(ch) for a in out['animations'].values() for b in a['bones'].values() for ch in b.values()))
