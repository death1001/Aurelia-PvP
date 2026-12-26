"""Offline rebuild. Python 3.10+ and Pillow; never needs an account or network."""
from pathlib import Path
import base64, collections, copy, hashlib, io, json, math, shutil, sys, uuid
from PIL import Image
P=Path(__file__).resolve().parents[1]; O=P/'originals'; A=P/'src/main/resources/assets/saiyan'; report={}; transfer={}
art={'base':'赛亚人','ssj1':'超级赛亚人','ssj2':'超级赛亚人2','ssj3':'超级赛亚人3','ssj4':'超级赛亚人4','big_bang_reference':'大爆炸攻击模型','dragon':'龙'}
def write(p,v):
 p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(v,ensure_ascii=False,allow_nan=False,separators=(',',':')),encoding='utf-8')
def src(n):return json.loads(next(O.glob(n+'(1).bbmodel')).read_text(encoding='utf-8-sig'))
def digest(x):return hashlib.sha256(x).hexdigest()
def gid(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,'urn:saiyan-handoff:'+s))
def trxyz(v,chan):return [v[0]*(-1 if chan in ('position','rotation') else 1), v[1]*(-1 if chan=='rotation' else 1), v[2]]
def val(k):return [float(k['data_points'][0][i])for i in 'xyz']
def ident(j):return {g['name']:g for g in j['groups']}
def hierarchy(j):
 nodes={x['uuid']:x for x in j['groups']};par={}; elems={}
 def walk(k,p):
  if isinstance(k,str):assert k not in elems;elems[k]=p;return
  u=k['uuid'];assert u in nodes and u not in par;par[u]=p
  for child in k['children']:walk(child,u)
 for root in j['outliner']:walk(root,None)
 assert len(par)==len(nodes) and len(elems)==len(j['elements'])
 return par,elems
def newclip(name,length,loop):return {'uuid':gid(name),'name':name,'loop':loop,'override':False,'length':length,'snapping':24,'selected':False,'saved':True,'animators':{}}
def track(a,g,ch,keys):
 t=a['animators'].setdefault(g['uuid'],{'name':g['name'],'type':'bone','rotation_global':False,'quaternion_interpolation':False,'keyframes':[]})
 for i,(time,v) in enumerate(keys):
  t['keyframes'].append({'channel':ch,'time':time,'uuid':gid(a['uuid']+g['uuid']+ch+str(i)),'data_points':[dict(zip('xyz',map(str,v)))],'color':-1,'interpolation':'linear'})
def offbones(j):
 res=set()
 for a in j['animations']:
  for uid,t in a['animators'].items():
   if any(k['channel']=='scale' and k['time']==0 and max(map(abs,val(k)))<.005 for k in t.get('keyframes',[])):res.add(uid)
 res.difference_update(g['uuid'] for g in j['groups'] if g['name'] in {'Root','AllBody','UpBody','DownBody','Head','AllHead','Hair','RightArm','LeftArm','LeftLeg','RightLeg'})
 return res
def add_motion(j,f):
 gs=ident(j); byid={g['uuid']:g for g in gs.values()};hidden=offbones(j)
 for name,duration,loop in [('idle',2.4,'loop'),('jump',.8,'hold')]:
  a=newclip(name,duration,loop);a['uuid']=gid(f+name)
  for u in sorted(hidden):track(a,byid[u],'scale',[(0,[0,0,0])])
  if name=='idle':
   times=[0,.6,1.2,1.8,2.4];weights=[0,.5,1,.5,0]
   poses={'UpBody':[1.8,0,0],'Head':[-1.2,.9,0],'LeftArm':[.6,0,-1.7],'RightArm':[.6,0,1.7],'LeftForeArm':[-1.5,0,0],'RightForeArm':[-1.5,0,0]}
   track(a,gs['AllBody'],'position',list(zip(times,[[0,.24*w,0]for w in weights])))
  else:
   times=[0,.1,.26,.50,.8];weights=[0,-.28,1,.82,.53]
   poses={'UpBody':[-7,0,0],'Head':[3,0,0],'LeftArm':[-16,0,-12],'RightArm':[12,0,12],'LeftForeArm':[-14,0,0],'RightForeArm':[-12,0,0],'LeftLeg':[-28,0,0],'RightLeg':[14,0,0],'LeftLowerLeg':[32,0,0],'RightLowerLeg':[22,0,0]}
  for n,v in poses.items():track(a,gs[n],'rotation',list(zip(times,[[round(x*w,5)for x in v]for w in weights])))
  j['animations'].append(a)
 return hidden
def cloneclip(j,donor,which,form,hidden):
 gs=ident(j);byid={g['uuid']:g for g in gs.values()};ds=ident(donor)
 a=copy.deepcopy(next(a for a in donor['animations'] if a['name']==which)); t0=a.pop('animators'); a['animators']={};a['uuid']=gid(form+which);missing=[];rest_adjusted=[]
 for uid,t in t0.items():
  if not t.get('keyframes'):continue
  n=t['name']; g=byid.get(uid)
  if not g or g['name']!=n:g=gs.get(n)
  if not g:missing.append(n);continue
  if g['origin']!=ds[n]['origin'] or g['rotation']!=ds[n]['rotation']:rest_adjusted.append(n)
  if n=='Hair' and which=='azure_volley':
   # Donor hides natural hair for its exclusive MidnightCrown, absent on target forms.
   t['keyframes']=[k for k in t['keyframes'] if k['channel']!='scale']
   if not t['keyframes']:continue
  for k in t['keyframes']:k['uuid']=gid(a['uuid']+k['uuid'])
  a['animators'][g['uuid']]=t
 nmatched=len(a['animators'])
 for u in sorted(hidden):
  t=a['animators'].get(u,{})
  if not any(k['channel']=='scale'for k in t.get('keyframes',[])):track(a,byid[u],'scale',[(0,[0,0,0])])
 assert nmatched>=5
 transfer[form+'/'+which]={'matched_active_tracks':nmatched,'relative_tracks_target_rest_pose_differs':rest_adjusted,'omitted_donor_bones':missing,'fx_layer':'fx_'+which}
 j['animations'].append(a);return missing
def export_geo(j,form,subset=None):
 byid={g['uuid']:g for g in j['groups']};par,els=hierarchy(j);bs={}
 for u,p in par.items():
  g=byid[u];b={'name':g['name'],'pivot':trxyz(g['origin'],'position')};bs[u]=b
  if p:b['parent']=byid[p]['name']
  if any(g['rotation']):b['rotation']=trxyz(g['rotation'],'rotation')
 for e in j['elements']:
  bone=bs[els[e['uuid']]]
  if subset is not None and bone['name'] not in subset:continue
  assert e.get('type')=='cube' and not e['box_uv'] and e.get('export',True)
  f=e['from'];t=e['to'];c={'origin':[-t[0],f[1],f[2]],'size':[round(b-a,8)for a,b in zip(f,t)],'uv':{}}
  if any(e.get('rotation',[])):c.update(pivot=trxyz(e['origin'],'position'),rotation=trxyz(e['rotation'],'rotation'))
  for n,face in e['faces'].items():
   if face.get('texture') is None:continue
   assert str(face['texture'])=='0' and not face.get('rotation')
   x,y,z,w=face['uv']
   if n in ('up','down'):x,y,z,w=z,w,x,y
   c['uv'][n]={'uv':[x,y],'uv_size':[round(z-x,8),round(w-y,8)]}
  bone.setdefault('cubes',[]).append(c)
 if subset is not None:
  keep={u for u,b in bs.items() if b.get('cubes')}
  for leaf in list(keep):
   u=leaf
   while par[u] is not None:u=par[u];keep.add(u)
  bs={u:b for u,b in bs.items() if u in keep}
 w,h,y=j['visible_box']; out={'description':{'identifier':'geometry.saiyan.'+form,'texture_width':j['resolution']['width'],'texture_height':j['resolution']['height'],'visible_bounds_width':w,'visible_bounds_height':h,'visible_bounds_offset':[0,y,0]},'bones':list(bs.values())}
 return {'format_version':'1.12.0','minecraft:geometry':[out]}
def vec(times,vs,i,t):
 # Uniform cubic approximation for smoother editor curves; runtime only uses linear keys.
 a,b=times[i:i+2];s=(t-a)/(b-a); p0,p1,p2,p3=vs[max(i-1,0)],vs[i],vs[i+1],vs[min(i+2,len(vs)-1)]
 return [round(.5*((2*v1)+(-v0+v2)*s+(2*v0-5*v1+4*v2-v3)*s*s+(-v0+3*v1-3*v2+v3)*s**3),7) for v0,v1,v2,v3 in zip(p0,p1,p2,p3)]
def runtime_anim(j,only=None):
 result={}
 for a in j['animations']:
  if only and a['name']!=only:continue
  out={'loop':{'hold':'hold_on_last_frame','once':False,'loop':True}[a['loop']],'animation_length':a['length'],'bones':{}}
  for t in a['animators'].values():
   if not t.get('keyframes'):continue
   bone={};out['bones'][t['name']]=bone
   for ch in ['position','rotation','scale']:
    ks=sorted((k for k in t['keyframes']if k['channel']==ch),key=lambda k:k['time'])
    if not ks:continue
    times=[k['time']for k in ks]; vs=[trxyz(val(k),ch) for k in ks];res={}
    assert len(times)==len(set(times)) and all(len(k['data_points'])==1 and k['interpolation'] in ('linear','step','catmullrom') for k in ks)
    for i,k in enumerate(ks):
     res[str(times[i])]=vs[i]
     if i+1>=len(ks):continue
     dt=times[i+1]-times[i]
     if k['interpolation']=='step' and vs[i]!=vs[i+1]:res[str(round(times[i+1]-min(dt/100,.0001),8))]=vs[i]
     elif k['interpolation']=='catmullrom' or ks[i+1]['interpolation']=='catmullrom':
      parts=math.ceil(dt*30)
      for n in range(1,parts):
       tt=round(times[i]+dt*n/parts,8);res[str(tt)]=vec(times,vs,i,tt)
    bone[ch]=res
  result['animation.saiyan.'+a['name']]=out
 return {'format_version':'1.8.0','animations':result}
def descendants(j,seeds):
 byid={g['uuid']:g['name']for g in j['groups']};par,_=hierarchy(j);s=set(seeds)
 for uid,p in par.items():
  if p and byid[p] in s:s.add(byid[uid])
 return s
def emit(j,form,subset=None,clip=None,tex=None):
 geo=export_geo(j,form,subset); ani=runtime_anim(j,clip);tex=tex or form
 data=base64.b64decode(j['textures'][0]['source'].split(',',1)[1],validate=True)
 im=Image.open(io.BytesIO(data));im.load();assert im.format=='PNG' and im.size==(j['resolution']['width'],j['resolution']['height'])
 tp=A/'textures/entity'/f'{tex}.png';tp.parent.mkdir(parents=True,exist_ok=True)
 if tp.exists():assert data==tp.read_bytes()
 else:tp.write_bytes(data)
 if subset is not None:
  included={g['name'] for g in geo['minecraft:geometry'][0]['bones']}
  for a in ani['animations'].values():a['bones']={n:t for n,t in a['bones'].items() if n in included}
 write(A/'geo'/f'{form}.geo.json',geo);write(A/'animations'/f'{form}.animation.json',ani)
 b=geo['minecraft:geometry'][0]['bones']; names={g['name']for g in b};assert len(names)==len(b) and all(g.get('parent') in names for g in b if 'parent' in g)
 for a in ani['animations'].values():assert set(a['bones'])<=names
 count=sum(len(g.get('cubes',[]))for g in b); assert count==len(j['elements']) if subset is None else count>0
 report[form]={'bones':len(b),'cubes':count,'triangles_upper_bound':12*count,'texture':'textures/entity/'+tex+'.png','texture_px':list(im.size),'texture_sha256':digest(data),'clips':{n:{'s':a['animation_length'],'loop':a['loop']}for n,a in ani['animations'].items()}}
def main():
 donor=src(art['ssj2']);overlays={}
 for f,n in art.items():
  j=src(n);original_geo=digest(json.dumps([j['groups'],j['outliner'],j['elements']],ensure_ascii=False).encode())
  for a in j['animations']:
   for u,t in a['animators'].items():
    if t.get('keyframes'):assert u in {g['uuid']for g in j['groups']} and max(k['time'] for k in t['keyframes'])<a['length']+.005
  if f in ('base','ssj1','ssj2','ssj3','ssj4'):
   hidden=add_motion(j,f)
   for clip in ({'ssj3':['ssj2_radial_burst','azure_volley'],'ssj4':['azure_volley']}.get(f,[])):
    missing=cloneclip(j,donor,clip,f,hidden);s=descendants(donor,{'BurstStage'} if clip=='ssj2_radial_burst' else {'AzureVolley','IonPalm_R','IonPalm_L'});assert s<=descendants(donor,missing)
    # Auxiliary layers must not render any source player body branches.
    assert not {'AllBody','Root','Head','Hair','RightArm','LeftArm','RightLeg','LeftLeg'}&s
    if clip in overlays:assert s==overlays[clip]
    else:overlays[clip]=s
  assert original_geo==digest(json.dumps([j['groups'],j['outliner'],j['elements']],ensure_ascii=False).encode())
  j['model_identifier']='saiyan.'+f
  for t in j['textures']:t['path']='';t['name']=f+'.png'
  write(P/'editable'/f'{f}.bbmodel',j);emit(j,f)
  if f=='big_bang_reference':emit(j,'fx_palm_sun',descendants(j,['PalmSunCore','PalmSunWaves']),'palm_sun',f)
 for clip,s in overlays.items():emit(donor,'fx_'+clip,s,clip,'ssj2')
 write(P/'qa'/'runtime_manifest.json',report);write(P/'qa'/'retarget.json',transfer)
 write(P/'qa'/'original_sha256.json',{p.name:digest(p.read_bytes())for p in sorted(O.iterdir()) if p.is_file()})
 print([(f,q['cubes'],len(q['clips']))for f,q in report.items()])
if __name__=='__main__': main()
