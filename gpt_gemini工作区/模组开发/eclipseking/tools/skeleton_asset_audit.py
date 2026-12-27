"""Compare released models, linked rigs, action coverage and every unrelated runtime resource."""
import json,zipfile,hashlib,struct,sys
from pathlib import Path
P=Path(__file__).resolve().parents[1]; work=P/'run/skeleton_0103'
old=work/'baseline/eclipseking-0.10.2.jar'; new=work/'release-build/libs/eclipseking-0.10.3.jar'
geo='assets/eclipseking/geo/eclipse_king.geo.json'; anim='assets/eclipseking/animations/eclipse_king_combat.animation.json'
h=lambda a:hashlib.sha256(a).hexdigest()
def verify():
 with zipfile.ZipFile(old) as a,zipfile.ZipFile(new) as b:
  g=lambda z:json.loads(z.read(geo))['minecraft:geometry'][0]['bones']
  oldg={q['name']:q for q in g(a)};ng={q['name']:q for q in g(b)}; nold=sum(len(q.get('cubes',[])) for q in oldg.values());nnew=sum(len(q.get('cubes',[])) for q in ng.values())
  assert len(oldg)==27 and len(ng)==33 and nnew==nold+6
  for n,q in ng.items():
   stack={n};x=q
   while 'parent' in x:
    assert x['parent'] not in stack and x['parent'] in ng;stack.add(x['parent']);x=ng[x['parent']]
  assert set(oldg).issubset(ng)
  for n in oldg: assert oldg[n]['pivot']==ng[n]['pivot']
  for side in ['l','r']:
   assert ng['hand_'+side]['parent']=='elbow_'+side and ng['foot_'+side]['parent']=='knee_'+side
   for root,parts in [('leg',['leg','knee','foot']),('arm',['arm','elbow'])]:
    oc=oldg[root+'_'+side]['cubes']
    nc=sum([ng[b+'_'+side]['cubes'] for b in parts],[])
    def vol(c):return c['size'][0]*c['size'][1]*c['size'][2]
    assert abs(sum(map(vol,nc))-sum(map(vol,oc)))<1e-4
    for deco in oc[1:]: assert deco in nc, (side,root,'old armour surface changed')
    base=[ng[b+'_'+side]['cubes'][0] for b in parts]
    for face in ['north','east','south','west']:
     runs=sorted((c['uv'][face]['uv'][1],c['uv'][face]['uv_size'][1]) for c in base)
     start=oc[0]['uv'][face]['uv'][1]
     for y,height in runs: assert abs(start-y)<1e-5;start+=height
     assert abs(start-oc[0]['uv'][face]['uv'][1]-oc[0]['uv'][face]['uv_size'][1])<1e-5
  origAssets={n for n in a.namelist() if n.startswith('assets/') and not n.endswith('/')}
  assert all(a.read(n)==b.read(n) for n in origAssets-{geo})
  server=[n for n in a.namelist() if n.startswith('pvp/eclipseking/') and '/' not in n[len('pvp/eclipseking/'):] and n.endswith('.class')]
  assert all(a.read(n)==b.read(n) for n in server)
  clips=json.loads(b.read(anim))['animations']; keys=0
  assert len(clips)==13
  for name,c in clips.items():
   for n,props in c['bones'].items():
    assert n in ng; 
    for track in props.values():
     assert list(map(float,track))==sorted(map(float,track)) and '0' in track
     for t,v in track.items():
      assert len(v['post'])==3 and all(isinstance(x,(int,float)) and abs(x)<181 for x in v['post'])
     keys+=len(track)
  assert 'pvp/eclipseking/client/SkeletonProbe.class' not in b.namelist()
  report={'old_sha256':h(old.read_bytes()),'release_sha256':h(new.read_bytes()),'old_bones':len(oldg),'new_bones':len(ng),'old_cubes':nold,'new_cubes':nnew,'clips':len(clips),'keyed_vectors':keys,'unchanged_nonrig_assets':len(origAssets)-1,'unchanged_server_classes':len(server),'old_armor_details_and_side_uv':True}
  print(json.dumps(report,indent=2));(work/'audit.json').write_text(json.dumps(report,indent=2),'utf8')
if __name__=='__main__': verify()
