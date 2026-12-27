"""Run a two-quality matrix, avoiding retesting an identical QA binary + complete screenshots."""
from pathlib import Path
from hashlib import sha256
import json,sys,subprocess,re,time
P=Path(__file__).resolve().parents[1]; w=P/'run/skeleton_0103'
quality=sys.argv[1]; assert quality in ('fancy','fabulous')
jar=w/'qa-build/libs/eclipseking-0.10.3.jar'; digest=sha256(jar.read_bytes()).hexdigest()
suites={'melee':14,'royal':25,'forms':13,'ultimate':140}; receipt={}
def valid(d,s):
 log=d/'frames/client_launch.log'
 if not log.exists():return False
 text=log.read_text('utf8',errors='replace')
 return (s.upper()+' COMPLETE') in text and len(list((d/'frames/screenshots').glob('*.png')))>=suites[s] and ('RIG MODE requested='+('true actual=true' if quality=='fabulous' else 'false actual=false')) in text
def oldhash(f):
 if not f.exists():return ''
 b=f.read_bytes(); text=b.decode('utf-16' if b[:2] in (b'\xff\xfe',b'\xfe\xff') else 'utf8',errors='replace')
 m=re.search('artifact SHA256: ([0-9a-f]{64})',text)
 return m.group(1) if m else ''
# Existing exploratory run may be finishing on the same physical computer: let it go first.
for i in range(280):
 d=w/('ultimate-'+quality)
 if valid(d,'ultimate'):break
 if d.exists() and not (d/'client/saves/vfx_stage').exists() and (d/'frames/client_launch.log').exists() and i>3:break
 if any((w/(s+'-'+quality+'.log')).exists() and b'QA failed:' in (w/(s+'-'+quality+'.log')).read_bytes().replace(b'\x00',b'') for s in suites):break
 time.sleep(2)
for s in suites:
 d=w/(s+'-'+quality)
 if not (oldhash(w/(s+'-'+quality+'.log'))==digest and valid(d,s)):
  stem='approved-'+s+'-'+quality+'-'+digest[:7];d=w/stem
  if d.exists() and not valid(d,s):stem+='-'+str(int(time.time()));d=w/stem
  if not valid(d,s):
   if sha256(jar.read_bytes()).hexdigest()!=digest:raise RuntimeError('QA binary changed mid-run')
   with (w/(stem+'.log')).open('w',encoding='utf8') as out:
    ret=subprocess.call([sys.executable,str(P/'tools/skeleton_trial.py'),s,quality,'--out',str(d)],cwd=P,stdout=out,stderr=subprocess.STDOUT)
   if ret or not valid(d,s):raise RuntimeError('Runtime verification failed: '+str(d))
 receipt[s]={'directory':d.name,'png':len(list((d/'frames/screenshots').glob('*.png'))),'qa_sha256':digest}
 print(s,receipt[s],flush=True)
 (w/('matrix-'+quality+'.json')).write_text(json.dumps(receipt,indent=2),'utf8')
