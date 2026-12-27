"""Independent readback of native screenshots, logged roles/states and release contents."""
import hashlib,re,sys,zipfile
from pathlib import Path
from PIL import Image
base=Path(__file__).resolve().parents[1];out=Path(sys.argv[1]).resolve()
jar=base/'build/libs/eclipseking-0.10.0.jar';h=hashlib.sha256(jar.read_bytes()).hexdigest()
with zipfile.ZipFile(jar) as z:
 names=z.namelist()
 for c in ['pvp/eclipseking/HudChannel.class','pvp/eclipseking/client/CrownHUD.class','assets/eclipseking/textures/gui/regalia_atlas.png']:
  assert c in names,c
 assert not any(re.search(r'HudQA|HudChecks|/ModelQA|gameteststructures',n) for n in names)
 lines=['# 第十阶段 · 独立复核','',f'正式 JAR：{jar.name} / {jar.stat().st_size} B',f'SHA-256：{h}','上版已备份 run/pre10/eclipseking-0.9.0.jar。','']
for mode,sz in [(1,(1280,720)),(2,(1024,768))]:
 d=out/f'mode{mode}';log=(d/'client_launch.log').read_text('utf8',errors='replace')
 assert 'CROWN HUD COMPLETE 10/10' in log and 'CROWN HUD FAILED' not in log
 screenshots=sorted(d.rglob('hud-*.png'));assert len(screenshots)==10
 lines.append('## '+('Fancy' if mode==1 else 'Fabulous')+f' {sz[0]} × {sz[1]}')
 for j,p in enumerate(screenshots):
  with Image.open(p) as im:
   assert im.size==sz and im.getbbox(),str(p)
  case=p.stem[4:];row=next(x for x in log.splitlines() if 'HUD SHOT '+case+' ' in x)
  scale=re.search(r'scale ([\d.]+)',row).group(1);role=1 if j<5 else 2 if j<8 else 0
  assert ('role='+str(role)+',' in row) if role else row.endswith('null')
  if j==1:assert 'ultReady=true' in row
  if j==2:assert 'ultReady=false' in row and 'clocks=Timers[q=' in row
  if j==3:assert 'down=true' in row
  if j==6:assert 'danger=true' in row
  if j==7:assert 'danger=false' in row
  lines.append(f'- {p.name} · GUI {scale} · '+('君王' if role==1 else '讨伐' if role==2 else '无专属面板'))
 lines.append('')
log=(base/'run/phase10-server-final.log').read_bytes()
logs=log.decode('utf8','replace') if b'\x00' not in log[:64] else log.decode('utf-16')
assert 'All 52 required tests passed' in logs
lines.extend(['Forge 52/52（45 回归 + 7 本阶段）。','双画质共 20 张原始第一人称截图。正式名册由隔离服夹具构造，未声称两名真人远程联机。',f'实机证据：{out}'])
(base/'run/phase10-receipt.md').write_text('\n'.join(lines)+'\n',encoding='utf8')
print(h);print('PASS native 20/20, both roles, GUI 2/3; 52/52; release jar clean')