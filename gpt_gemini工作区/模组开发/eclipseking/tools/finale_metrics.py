"""Verify the release run (in addition to court_events.py TAG --final)."""
from pathlib import Path
import json,re,sys,numpy as np,csv
from collections import Counter
v=Path(__file__).resolve().parents[4]/'tools/vfx'
sys.path.insert(0,str(v))
from vfx_benchmark import summarize
q=v/'.work/eclipseking/solarV'/sys.argv[1]
for p in sorted(q.glob('g*_*')):
 if not (p/'disk_postflight.json').exists():continue
 post=json.loads((p/'disk_postflight.json').read_text())
 assert post['client_rc']==0 and post['ownership_marker_removed'] and not post['cleanup_error']
 log=(p/'client_launch.log').read_text('utf8',errors='replace')
 assert 'SOLAR END' in log and 'POLEARM WITNESS FAILED' not in log and 'CourtWitness.audio(' not in log
 a=np.loadtxt(p/'frames.csv',delimiter=',',skiprows=1)
 case,tick,ms=a.T
 stats={}
 for label,i,l,r in [('基线',6,96,148),('单次 Z',6,1090,1120),('十次 Z',6,150,450),('四组',6,460,760),('八组',6,760,1060),('恢复',6,1121,1149),('八近卫',5,30,199),('R 全程',15,10,371),('R 爆发',15,100,125)]:
  vals=ms[(case==i)&(tick>=l)&(tick<r)]
  f=p/'interval.csv'
  f.write_text('frame_ms\n'+'\n'.join(map(str,vals)))
  st=summarize(f,'frame_ms')
  f.unlink()
  st['median_ms']=float(np.median(vals))
  for k in ('p95_ms','p99_ms'):st['delta_'+k]=st[k]-stats.get('基线',st)[k]
  stats[label]=st
  print(p.name,label,*[round(x,2) for x in st.values()])
 (p/'stats.json').write_text(json.dumps(stats,ensure_ascii=False,indent=2),encoding='utf8')
 for n,offset in [(4,460),(8,760)]:
  times=[int(x)/1e6 for x in re.findall(fr'^BATCH {n} (?:true|false) (\d+)',log,re.M)]
  assert len(times)==20
  print('server batch',n,'p95 ms',np.percentile(times,95))
  stack={int(j):int(s) for j,s in re.findall(r'^STACK (\d+) (\d+)',log,re.M)}
  for k in range(offset,offset+300,30):
   assert any(stack.get(j)==n for j in range(k+1,k+23)),k
   assert any(stack.get(j)==0 for j in range(k+25,k+30)),k
 for i in (3,11,13,14):
  rows=[(int(t),int(n)) for t,n in re.findall(fr'^BREATH {i} (\d+) (\d+)',log,re.M)]
  assert max(n for t,n in rows)==1 and rows[-1][1]==0
  print('breath',i,'last active',max(t for t,n in rows if n))
 table=re.findall(r'^(CUE|SOURCE) (-?\d+) (\d+) (\w+)(.*)$',log,re.M)
 with (p/'audio.csv').open('w',newline='') as f:
  w=csv.writer(f);w.writerow(['event','case','tick','sound','volume','pitch'])
  for tag,i,t,n,meta in table:w.writerow([tag,i,t,n,*(meta.split() or ['',''])])
 cue=[(int(i),int(t),n) for tag,i,t,n,_ in table if tag=='CUE']
 src=[(int(i),int(t),n) for tag,i,t,n,_ in table if tag=='SOURCE']
 diff=Counter(n for _,_,n in cue)-Counter(n for _,_,n in src)
 print(len(cue),'requests',len(src),'sources',diff)
 assert not any(n=='vortex_burst' and i in (11,13,14) or n=='ward_raise' and i==4 for i,t,n in cue)
 expected={0:{'stomp_ring_inner':[19,27],'stomp_ring_mid':[22,30],'stomp_ring_outer':[25,33]},
  1:{'charge_launch':[21],'charge_impact':[33]},2:{'spear_lock':[34],'spear_impact':list(range(50,79,4))},
  3:{'vortex_pull':[24],'vortex_burst':[74]},5:{'ward_raise':[22]},11:{'vortex_cancel':[36]},
  15:{'totality_start':[10],'totality_rise':[24],'totality_charge':[42,58,74],'totality_pillar':list(range(80,102,3)),
  'totality_impact':[110],'domain_open':[110],'totality_landing':[132],'domain_pulse':list(range(130,351,20)),'domain_close':[370]}}
 errors=[]
 for i,events in expected.items():
  for n,times in events.items():
   actual=[t for k,t,name in cue if i==k and n==name]
   assert len(actual)==len(times),(i,n,actual)
   errors.extend(abs(x-y) for x,y in zip(actual,times))
 print(len(errors),'scheduled requests max delta',max(errors))
 assert max(errors)<=1
 assert all(any(n==sound for _,_,n in src) for sound in ['vortex_breath','vortex_cancel','spear_impact','stomp_ring_mid','charge_impact','ward_raise','totality_impact'])
 assert re.search('^DRAW 15 12 40 ',log,re.M) and re.search('^DRAW 15 11 100 ',log,re.M)
 print('PASS',p.name)
