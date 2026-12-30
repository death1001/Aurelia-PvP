"""Offline verification. Usage: python -B tools/umbra_metrics.py <tag>."""
from pathlib import Path
import csv,sys,json,re
import numpy as np
base=Path(__file__).resolve().parents[4]/'tools/vfx'
sys.path.insert(0,str(base))
from vfx_benchmark import summarize
folder=base/'.work/eclipseking/solarIV'/sys.argv[1]
for mode in ['g1_fancy','g2_fabulous']:
 p=folder/mode
 if not (p/'disk_postflight.json').exists():continue
 post=json.loads((p/'disk_postflight.json').read_text())
 assert post['ownership_marker_removed'] and post['mode']=='lightweight' and not post['client_rc']
 log=(p/'client_launch.log').read_text('utf8',errors='replace')
 assert 'UMBRA FAILED' not in log and 'UMBRA END null null' in log and 'Invalid court mesh' not in log
 assert 'PHOTO 100 100 40 ' in log and 'PHOTO 368 -1 -1 0.0' in log
 assert re.search(r'^RCAST 0 99 .*\[1000.0, 1000.0, 1000.0, 1000.0, 1000.0\] domain=false',log,re.M)
 assert re.search(r'^RCAST 0 100 .*\[920.0, 940.0, 960.0, 1000.0, 940.0\] domain=true',log,re.M)
 assert len(set(re.findall('^CLIENT R (.*)',log,re.M)))==12
 assert len(re.findall(r'^KEY \d+ 82$',log,re.M))==12
 assert not re.search('^RCAST 11 100 |^DOM 11 ',log,re.M)
 for i in range(11):
  assert re.search(fr'^RCAST {i} 100 .*domain=true',log,re.M)
  uid=re.search(fr'^DOM {i} 40 (\S+)',log,re.M)[1]
  assert [int(a) for a in re.findall(fr'^PULSE {uid} (\d+)',log,re.M)]==list(range(60,281,20)),i
 with (p/'frames.csv').open() as f:
  data=np.array([[float(x) for x in row.values()] for row in csv.DictReader(f)])
 tick,age,dom,blend,ms=data.T
 assert all((age[-18:]==-1)&(dom[-18:]==-1)&(blend[-18:]==0))
 assert np.max(blend)==1
 for i in range(11):
  segment=(tick>=270+382*i)&(tick<270+382*(i+1))
  assert np.any(segment&(age==100)&(dom==40)),i
  assert np.any(segment&(tick>=270+382*i+375)&(age==-1)&(dom==-1)&(blend==0)),i
 if sys.argv[1]!='sol':
  assert 'FIXTURE local ember' in log
  assert (p/'screenshots/fp100.png').exists()
 print(mode,'12 inputs, 11 impacts, 132 pulses, interrupt + cleanup OK')
 stats={}
 for name,test in [('idle',(tick>=178)&(tick<270)),('single',(tick>=281)&(tick<641)),
                   ('repeat',(tick>=652)&(tick<4472)),('cast',(age>=0)&(age<100)&(tick>=1034)&(tick<4472)),
                   ('peak',(age>=100)&(age<110)&(tick>=1034)&(tick<4472)),
                   ('domain',(age<0)&(dom>=80)&(tick>=1034)&(tick<4472)),
                   ('restored',(tick>=1034)&(tick<4472)&((tick-270)%382>=374))]:
  v=ms[test]
  sub=p/(name+'.csv')
  sub.write_text('frame_ms\n'+'\n'.join(map(str,v)))
  s=summarize(sub,'frame_ms')
  sub.unlink()
  s['median_ms']=np.median(v)
  s['delta_p99_ms']=s['p99_ms']-stats.get('idle',s)['p99_ms']
  stats[name]=s
  print(name,*[round(s[x],2) for x in ['frames','mean_ms','median_ms','p95_ms','p99_ms','max_ms','fps']])
 (p/'stats.json').write_text(json.dumps(stats,indent=2))
