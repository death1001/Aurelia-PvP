from pool import *
good=set('cracked_stone_bricks mossy_stone_bricks smooth_quartz calcite_bricks chiseled_calcite gilded_sandstone smooth_sandstone gold_block blue_glazed_terracotta lapis_ore_bricks heavy_calcite_bricks sandstone prismarine_bricks ochre_froglight deepslate_tiles stone_bricks polished_andesite spruce_planks spruce_beam dark_oak_planks polished_blackstone lapis_block sea_lantern quartz_block quartz_bricks polished_diorite andesite cobblestone stone'.split())
allpts=[];used=set()
for name,x,y,z,r in L:
 rad=19 if name=='巨剑喷泉广场' else 14 if y<500 else 11
 gd=good|({'grass_block','dirt','coarse_dirt','gravel'} if name.startswith('引水') or '石板路' in name or '烤肉' in name else set())
 floor={(i,j)for i in range(-rad-2,rad+3)for j in range(-rad-2,rad+3) if block(x+i,y-1,z+j) in gd}
 walk={(i,j) for i,j in floor if all(block(x+i,y+t,z+j)=='air' for t in range(2))}
 def area(i,j,w=1):return {(i+a,j+b) for a in range(-w,w+1) for b in range(-w,w+1)}
 cand={k for k in walk if math.hypot(*k)<=rad and area(*k)<=floor and len(area(*k)&walk)>=6 and block(x+k[0],y+2,z+k[1])=='air' and (x+k[0],y,z+k[1]) not in used}
 def comp(k):
  seen={k};q=[k]
  for i,j in q:
   for a in [(i-1,j),(i+1,j),(i,j-1),(i,j+1)]:
    if a in walk and a not in seen:q.append(a);seen.add(a)
  return seen
 if not cand:print(name,'none',len(floor),len(walk));continue
 near=min(cand,key=lambda k:math.hypot(*k));group=comp(near)
 if len(group)<24:group=max((comp(k) for k in cand),key=len)
 cand&=group
 if 0<len(cand)<40:
  groups=[comp(k) for k in cand]
  group=max(groups,key=lambda g:(len(g&cand),len(g)))
 pts=[]
 for _ in range(3):
  def merit(k):
   dist=min([math.dist(k,p)for p in pts]+[9])
   return 4*dist+len(area(*k)&walk)+len(area(*k,2)&floor)*.35-math.hypot(*k)*.54
  if not cand:break
  k=max(sorted(cand),key=merit);pts.append(k);cand.remove(k)
 if len(pts)<3 or len(group)<20: print(name,'small',pts,len(group));continue
 if min(math.dist(a,b) for a in pts for b in pts if a!=b)<3:
  import itertools
  C=[k for k in group if area(*k)<=floor and len(area(*k)&walk)>=5 and math.hypot(*k)<=rad and block(x+k[0],y+2,z+k[1])=='air' and (x+k[0],y,z+k[1]) not in used]
  def quality(ps):return min(4,min(math.dist(a,b) for a,b in itertools.combinations(ps,2)))*10-sum(math.hypot(*k) for k in ps)*.3
  pts=max(itertools.combinations(sorted(C,key=lambda k:math.hypot(*k))[:30],3),key=quality,default=pts)
 if min(math.dist(a,b) for a in pts for b in pts if a!=b)<3:print('close',name,pts)
 for i,j in pts:
  u,v=x+i,z+j
  yaw=max(range(-180,180,45),key=lambda h:sum((5-m) for m in range(1,5) if (i-round(math.sin(math.radians(h))*m),j+round(math.cos(math.radians(h))*m)) in walk)+math.cos(math.radians(h-r))*2)
  allpts.append((name,u,y,v,yaw));used.add((u,y,v))
print(len(L),len(allpts),len(used))
json.dump(allpts,open('hall/points.json','w'))

