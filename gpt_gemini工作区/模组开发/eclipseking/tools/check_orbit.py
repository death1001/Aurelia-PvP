from pathlib import Path
import json,zipfile,hashlib,re,sys
module=Path(__file__).resolve().parents[1]
root=module.parents[2]
def read(path):
 with zipfile.ZipFile(path) as z:
  assert not z.testzip()
  return {n:z.read(n) for n in z.namelist() if not n.endswith('/')}
jar=module/'build/libs/eclipseking-1.0.4.jar'
old=root/'mods/eclipseking-1.0.3.jar'
if not old.exists():old=root/'backups/eclipseking-solarII/eclipseking-1.0.3.jar'
assert hashlib.sha256(old.read_bytes()).hexdigest().upper()=='44800722DD136BA99496F8B91D2E8FD7E35ECE2C9A4BE621940FE0E1F15CDDF9'
a,b=read(old),read(jar)
assert not any(re.search('Witness|QA|Checks|Probe|^test/|tribunal.nbt|gametest',i,re.I) for i in b)
print(hashlib.sha256(jar.read_bytes()).hexdigest(),sum(i.endswith('.class') for i in b))
diff=[i for i in a.keys()|b.keys() if a.get(i)!=b.get(i)]
print(sorted(diff))
motion='assets/eclipseking/animations/eclipse_king_combat.animation.json'
assert all(n.endswith('.class') or n in [motion,'META-INF/mods.toml','META-INF/MANIFEST.MF'] for n in diff)
for n in ['Totality','Regalia','RoyalRecovery','Halberd','RoyalPolearm','KingCombat','client/SolarEdge','client/RoyalSky','client/HalberdKeys','client/TotalityFX']:
 assert 'pvp/eclipseking/'+n+'.class' not in diff
before,after=[json.loads(x[motion])['animations'] for x in (a,b)]
for name in 'cleave riser breaker guard counter ascend2 ascend3'.split():
 k='animation.eclipseking.'+name
 assert before[k]==after[k]
for name,end in zip('stomp charge sentence submit summon totality'.split(),[12,26,27,17,12,140]):
 clip=after['animation.eclipseking.'+name]
 assert clip['animation_length']*20==end
 for n,bone in clip['bones'].items():
  keys=next(iter(bone.values()))
  assert list(keys.values())[-1]['post']==[0,0,0]
  if n.startswith('knee'):assert all(0<=x['post'][0]<=105 for x in keys.values())
print('OFFLINE PASS')

if len(sys.argv)>1:
 folder=root/'tools/vfx/.work/eclipseking/solarII'/sys.argv[1]
 if (folder/'candidate.sha256').read_text().split()[0].lower()!=hashlib.sha256(jar.read_bytes()).hexdigest():
  expected=json.loads((folder/'tested-entries.json').read_text())
  with zipfile.ZipFile(jar) as z:
   assert len(z.namelist())==len(expected)
   assert expected=={n:hashlib.sha256(z.read(n)).hexdigest() for n in z.namelist()}
 for mode in ['g1_fancy','g2_fabulous']:
  p=folder/mode
  disk=json.loads((p/'disk_postflight.json').read_text())
  assert disk['mode']=='lightweight' and disk['ownership_marker_removed'] and disk['client_rc']==0
  log=(p/'client_launch.log').read_text('utf8',errors='replace')
  assert 'WITNESS FAILED' not in log
  for mark in ['SIX LOOP PASS','IDLE/HOLD PASS','RAPID PASS','siphon=36.0','VANILLA PASS','SOLAR END',
               'REFUND sun=8 cd=0 span=0','VIEWS 11 43 []','VIEWS 12 43 [13]','VIEWS 12 51 [] king=false',
               'VIEWS 13 77 []','VIEWS 14 43 [] king=false','minecraft:the_nether] alive=true','alive=false']:
   assert mark in log,mark
  assert re.search('RESUME 2[01].*longsword_auto1',log)
  assert re.findall(r'^PULSE (\d+)',log,re.M)==list(map(str,range(60,281,20)))
  assert re.findall(r'^DOMAIN (\d+)',log,re.M)==list(map(str,range(40,281,20)))
  for i in range(15):
   assert re.search(fr'^STATE {i} \d+ . action=true',log,re.M),i
  for i in (1,7,8,9,10):
   end,error,n,x=re.search(fr'^STOP {i} end=(\d+) error=(\S+) points=(\d+) \(([^,]+)',log,re.M).groups()
   assert float(error)<=.15 and 2<=int(n)<=13
   assert (int(end)==23 if i<9 else int(end)<23)
   if i in (7,8):
    assert (float(x)-.5)*(1 if i==7 else -1)>1
    assert float(re.search(fr'^BEND {i} (\S+)',log,re.M)[1])>.15
   last=max(map(int,re.findall(fr'^TRAIL {i} \d+ until=(\d+)',log,re.M)))
   assert last==int(re.search(fr'^ASH {i} age=\d+ until=(\d+)',log,re.M)[1])
   assert last==40+int(n)+9
  for i in [1,7,8]:
   assert f'VIEWS {i} 66 [13]' in log and f'VIEWS {i} 77 []' in log
  assert 'VIEWS 6 375 []' in log
  queue=re.search(r'seq=(\d+), op=3, result=QUEUED',log)
  assert queue and f'seq={queue[1]}, op=3, result=ACCEPT' in log
  assert 'LIFT 30 125.0' in log and 'LIFT 123 121.0' in log
  seals=re.search(r'^SEALS \d+ (.*)$',log,re.M)[1]
  assert 'guards=2 '+seals in log
  assert log.count('result=RECAST')==2
  print(mode,'PASS',seals,disk['retained_screenshots'])
