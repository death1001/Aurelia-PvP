"""Summarize the captured client frame intervals and server / decoded skill clocks."""
import csv,json,re,sys
import numpy as np
from pathlib import Path
root=Path(__file__).resolve().parents[4]
sys.path.insert(0,str(root/'tools/vfx'))
from vfx_benchmark import summarize
folder=root/'tools/vfx/.work/eclipseking/solarIII'/sys.argv[1]
for p in sorted(folder.glob('g*_*')):
 if not (p/'frames.csv').exists():continue
 log=(p/'client_launch.log').read_text('utf8',errors='replace')
 disk=json.loads((p/'disk_postflight.json').read_text())
 assert disk['mode']=='lightweight' and disk['ownership_marker_removed'] and disk['client_rc']==0
 print(p.name)
 with (p/'frames.csv').open() as f:
  frames=[(int(r['case']),int(r['tick']),float(r['frame_ms'])) for r in csv.DictReader(f)]
 stats={}
 for name,i,a,b in [('idle',6,98,149),('single',0,11,35),('x',1,11,43),('v',5,11,50),('repeat',6,150,450),('eight',5,32,198),('melee',5,44,98),('ranged',5,104,198),('c',2,12,85),('b',3,11,85)]:
  v=np.array([x for k,j,x in frames if k==i and a<=j<b])
  if not len(v):continue
  if len(v)>=100:
   sub=p/(name+'.csv')
   sub.write_text('frame_ms\n'+'\n'.join(map(str,v)))
   s=summarize(sub,'frame_ms')
   sub.unlink()
  else:
   s=dict(frames=len(v),mean_ms=v.mean(),p95_ms=np.percentile(v,95),p99_ms=np.percentile(v,99),max_ms=v.max(),fps=1000/v.mean())
  s['median_ms']=np.median(v);stats[name]=s
  print(name,*[round(s[x],2) for x in ['frames','mean_ms','median_ms','p95_ms','p99_ms','max_ms','fps']])
 (p/'stats.json').write_text(json.dumps(stats,indent=2))
 for marker in ['SOLAR END','WITNESS PASS','REFUND sun=8 cd=0 span=0','VIEWS 11 43 []','VIEWS 14 43 [] king=false','FIXTURE EIGHT','LOAD 6 5 0 0 0']:
  assert marker in log,marker
 assert re.search(r'VIEWS 13 7[1237] \[\]',log)
 assert re.search(r'VIEWS 12 (51|66) \[\] king=false',log)
 assert 'WITNESS FAILED' not in log and 'Invalid court mesh' not in log
 assert not re.search(r'^VIEWCLOCK 11 \d+ \S+ 64 ',log,re.M)
 for i in [1,7,8,9,10]:
  err=float(re.search(fr'^STOP {i} end=\d+ error=(\S+)',log,re.M)[1])
  assert err<=.2
 for i in [0,2,3,5,6,11]:
  rows=re.findall(fr'^VIEWCLOCK {i} (\d+) (\S+) (-?\d+) (.*)',log,re.M)
  print(i,len(set(x[1] for x in rows)),[(k,min(int(x[0]) for x in rows if x[2]==k)) for k in set(x[2] for x in rows)])
 print('LOAD',re.findall('^LOAD 5 .*',log,re.M)[::30])
