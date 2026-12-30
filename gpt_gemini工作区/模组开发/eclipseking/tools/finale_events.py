"""Compare skill identity, lock coordinates, local tick windows and observed render intervals."""
from pathlib import Path
import re,sys,json
root=Path(__file__).resolve().parents[4]
final=True
folder=root/'tools/vfx/.work/eclipseking'/('solarV' if final else 'solarIII')/sys.argv[1]
for p in sorted(folder.glob('g*_*')):
 log=(p/'client_launch.log').read_text('utf8',errors='replace')
 if 'SOLAR END' not in log:continue
 server={}
 observed={}
 for tag,i,t,uid,end,points in re.findall(r'^(CLOCK|VIEWCLOCK) (\d+) (\d+) (\S+) (-?\d+) (.*)$',log,re.M):
  (server if tag=='CLOCK' else observed)[int(i),uid,int(t)]=(int(end),points)
 frames=[(int(i),int(kind),int(t),int(end),uid,int(j)) for i,kind,t,end,uid,j in
         re.findall(r'^DRAW (\d+) (\d+) (\d+) (-?\d+) (\S+) (\d+)',log,re.M)]
 results=[]
 for i,kind,events in [(0,6,[9,12,15,17,20,23]),(2,8,range(40,69,4)),(3,9,[64]),(5,10,[12])]+[(i,7,[int(re.search(fr'^STOP {i} end=(\d+)',log,re.M)[1])]) for i in (1,7,8,9,10)]:
  for t in events:
   uid=next(uid for (case,uid,tick) in server if case==i and tick==t)
   end,points=server[i,uid,t]
   # Recast can be accepted just after the server END probe at t.
   if kind==7 and end<0:end,points=server[i,uid,t+1]
   if kind in (7,9):assert end==t
   if kind in (8,10):assert points!='[]'
   draws=[(age,j) for case,k,age,stop,id,j in frames if case==i and kind==k and id==uid and stop==end and age>=t]
   assert draws,(i,t)
   age,j=min(draws)
   assert age-t<=1,(i,t,age)
   synced=[a for (case,id,a),v in observed.items() if case==i and uid==id and a>=t and v==(end,points)]
   assert synced and min(synced)-t<=1,(i,t,points)
   results.append(dict(case=i,kind=kind,event=t,client_age=age,client_tick=j,packet_sample=min(synced),id=uid))
 steps=[]
 for i in (1,7,8,9,10):
  for (case,uid,t),(end,points) in server.items():
   if case!=i or t<11 or end>=0 or points=='[]':continue
   view=observed.get((case,uid,t))
   steps.append(dict(case=i,tick=t,same=view is not None and view[1]==points,points=points,decoded=view[1] if view else None))
 (p/'steps.json').write_text(json.dumps(steps,indent=2))
 print(p.name,'same-tick movement',sum(s['same'] for s in steps),'/',len(steps),'exceptions',[(s['case'],s['tick']) for s in steps if not s['same']])
 # A newer cumulative packet may already have appended one point at the sampled client age.
 for step in steps:
  i,t=step['case'],step['tick']
  prefix=step['points'][:-1]
  matches=[a for (case,id,a),(end,path) in observed.items() if case==i and path.startswith(prefix) and abs(a-t)<=1]
  assert matches,(i,t,prefix)
  step['prefix_delta']=min(matches,key=lambda a:abs(a-t))-t
  assert re.search(fr'^STOP {i} end=\d+ error=0.0 ',log,re.M)
 (p/'steps.json').write_text(json.dumps(steps,indent=2))
 print('max prefix delta',max(abs(s['prefix_delta']) for s in steps))
 assert len({uid for i,k,t,end,uid,j in frames if i==6 and k==6 and (not final or 150<=j<450)})==10
 assert all(points=='[]' for (i,uid,t),(end,points) in server.items() if i==6)
 assert not any(i==11 and end==64 for i,k,t,end,uid,j in frames)
 assert all('CONTACT' in log and re.search('^CONTACT .*'+s,log,re.M) for s in ('RoyalRetainer','RoyalBolt'))
 assert re.search('^LOAD 5 .* 8 [1-8] ',log,re.M)
 slices=[int(x) for x in re.findall(r'^BLADE \d+ \d+ (\d+)',log,re.M)]
 assert 1<max(slices)<=12
 for pat in ['REFUND sun=8 cd=0 span=0','VIEWS 11 43 \\[\\]','VIEWS 12 (51|66) \\[\\] king=false','VIEWS 13 7[1237] \\[\\]','VIEWS 14 43 \\[\\] king=false','LOAD 6 5 0 0 0','result=QUEUED']:
  assert re.search(pat,log),pat
 print(p.name,len(results),'events, max observed age delta',max(x['client_age']-x['event'] for x in results),'blade frames',len(slices))
 (p/'timing.json').write_text(json.dumps(results,indent=2))

