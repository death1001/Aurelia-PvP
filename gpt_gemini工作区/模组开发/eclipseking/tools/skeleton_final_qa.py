"""Verify one frozen binary in both modes; every attempt gets a unique world and capture directory."""
from pathlib import Path
import json,sys,subprocess,hashlib,time,re
P=Path(__file__).resolve().parents[1];w=P/'run/skeleton_0103'
qa=w/'qa-interrupt/libs/eclipseking-0.10.3.jar';digest=hashlib.sha256(qa.read_bytes()).hexdigest()
entries=[(s,q) for s in ('ultimate','melee','royal','forms') for q in ('fancy','fabulous')]
out={}
for s,q in entries:
 key=s+'-'+q;folder='final-'+key+'-'+digest[:7];d=w/folder
 expected={'ultimate':140,'royal':25,'forms':13,'melee':14}[s]
 def good():
  logp=d/'frames/client_launch.log'
  if not logp.exists():return False
  txt=logp.read_text('utf8',errors='replace');a='true' if q=='fabulous' else 'false'
  return s.upper()+' COMPLETE' in txt and f'RIG MODE requested={a} actual={a}' in txt and len(list((d/'frames/screenshots').glob('*.png')))>=expected
 if not good():
  if d.exists():folder+='-'+str(int(time.time()));d=w/folder
  for attempt in range(2):
   assert hashlib.sha256(qa.read_bytes()).hexdigest()==digest
   with (w/(folder+'.log')).open('w',encoding='utf8') as log:
    rc=subprocess.call([sys.executable,str(P/'tools/skeleton_trial.py'),s,q,'--out',str(d),'--final'],cwd=P,stdout=log,stderr=subprocess.STDOUT)
   if rc==0 and good():break
   # One isolated retry on a failed native pre-world bootstrap only.
   txt=(d/'frames/client_launch.log').read_text('utf8',errors='replace') if (d/'frames/client_launch.log').exists() else ''
   if 'KING SERVER SIZE' in txt:raise RuntimeError(f'World test failed in {d}')
   folder=folder+'-retry';d=w/folder
  if not good():raise RuntimeError(f'Unverified {d}')
 out[key]={'directory':d.name,'qa_sha256':digest,'png':len(list((d/'frames/screenshots').glob('*.png')))}
 (w/'final-matrix.json').write_text(json.dumps(out,indent=2),'utf8')
 print(key,out[key],flush=True)
