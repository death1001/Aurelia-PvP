from pathlib import Path
import json, hashlib, zipfile, shutil, re, csv, io, sys
from PIL import Image,ImageDraw,ImageFont,ImageOps
P=Path(__file__).resolve().parents[1];w=P/'run/skeleton_0103';out=w/'delivery';out.mkdir(exist_ok=True)
matrix=json.loads((w/'final-matrix.json').read_text('utf8')); assert len(matrix)==8
metadata=json.loads((w/'audit.json').read_text('utf8'));qa=w/'qa-interrupt/libs/eclipseking-0.10.3.jar';release=w/'release-build/libs/eclipseking-0.10.3.jar'
assert hashlib.sha256(release.read_bytes()).hexdigest()==metadata['release_sha256']
qaHash=hashlib.sha256(qa.read_bytes()).hexdigest();assert all(row['qa_sha256']==qaHash for row in matrix.values())
with zipfile.ZipFile(release) as a,zipfile.ZipFile(qa) as b:
 runtimeNames=[n for n in a.namelist() if n.endswith('.class') or n.startswith('assets/') and not n.endswith('/')]
 altered=[n for n in runtimeNames if a.read(n)!=b.read(n)];assert not altered,altered
assert 'All 52 required tests passed' in (w/'release-accepted.log').read_text('utf8',errors='replace')
fonts=Path('C:/Windows/Fonts')
def font(s):return ImageFont.truetype(str(fonts/'msyh.ttc'),s)
def shots(s,q):return w/matrix[s+'-'+q]['directory']/'frames/screenshots'
q='fabulous';m=shots('melee',q);r=shots('royal',q);g=shots('ultimate',q);f=shots('forms',q)
def sheet(imgs,dest,title,subtitle,cols,w0,h0):
 rows=(len(imgs)+cols-1)//cols;pad=20;gap=10;bmp=Image.new('RGB',(pad*2+cols*w0+(cols-1)*gap,99+rows*(h0+48+gap)+10),(18,20,25));draw=ImageDraw.Draw(bmp)
 draw.text((pad,12),title,font=font(33),fill='#f4dfab');draw.text((pad,60),subtitle,font=font(17),fill='#c1c5cc')
 for i,(pic,label) in enumerate(imgs):
  im=Image.open(pic).convert('RGB');x=pad+(i%cols)*(w0+gap);y=97+(i//cols)*(h0+48+gap)
  im.thumbnail((w0,h0),Image.Resampling.LANCZOS);bmp.paste(im,(x+(w0-im.width)//2,y+(h0-im.height)//2))
  draw.rectangle((x,y+h0,x+w0-1,y+h0+45),fill='#282b34');draw.text((x+11,y+h0+8),label,font=font(18),fill='#e8e8ec')
 bmp.save(out/dest,quality=92,subsampling=0)
me=[(m/('melee-third-'+n+'.png'),t) for n,t in [('01-sweep','01　横扫：腰带肩，刃走横线'),('02-rise','02　逆斩：由低挑高'),('03-slam','03　重砸：戟刃落地'),('04-wall','04　持盾：屈肘支撑')]]+[(r/'royal-third-1-windup.png','Q　践踏抬腿'),(r/'royal-third-2-impact.png','E　逐日冲锋'),(r/'royal-third-4-impact.png','F　插戟后开甲'),(m/'melee-first-03-slam.png','第一视角　重砸落势')]
sheet(me,'君王-骨骼与动作实机对照.jpg','蚀日君王　 /　技能动作实机','Forge 1.20.1 · Epic Fight 20.14.17 · Fabulous · 真实客户端截图，未合成游戏内容',2,630,354)
extra=[(m/'melee-third-05-perfect.png','精准格挡　盾臂反冲'),(m/'melee-third-06-counter.png','反震　盾臂弹开'),(r/'royal-third-3-windup.png','R　举臂锁定'),(r/'royal-third-3-impact.png','R　落矛引导'),(r/'royal-third-5-plant.png','V　戟尾落地'),(r/'royal-first-5-domain-restored.png','V　领域结束'),(f/'forms-to2-bow.png','转二阶段　蓄势'),(f/'forms-to3-roar.png','转三阶段　展开')]
sheet(extra,'君王-格挡与转阶段实机.jpg','蚀日君王　 /　格挡与转阶段','Forge 1.20.1 · Epic Fight 20.14.17 · Fabulous · 真实客户端截图，未合成游戏内容',2,630,354)
st=[(3,'01　立戟'),(19,'02　升空、战戟回手'),(30,'03　碎晶重组'),(52,'04　高举黑日'),(81,'05　八柱预告'),(97,'06　收拢蓄力'),(101,'07　裁决释放'),(123,'08　跪地开甲')]
sheet([(g/('ultimate-audit-%03d.png'%tick),('%s　t%d'%(n,tick))) for tick,n in st],'君王-G八阶段实机回放.jpg','终焉 · 蚀日降临　 /　八阶段动作','真实 G 键施放后，同一服务端动作在 MC 客户端按 tick 回放；原始按键实拍另附。',2,630,354)
liveSet=[('plant','按键现场　立戟起势'),('lift','按键现场　升空留戟'),('shards','按键现场　重组'),('sun','按键现场　黑日'),('columns','按键现场　八柱'),('impact','按键现场　裁决'),('kneel','按键现场　落地跪姿'),('fade','按键现场　退出')]
sheet([(g/('ultimate-live-'+n+'.png'),t) for n,t in liveSet],'君王-G按键现场实拍.jpg','终焉 · 蚀日降临　 /　按键现场','Minecraft 客户端实际 G 键释放的实时画面；这里不是动作快照回放。',2,630,354)
lines=['quality,suite,clip,tick,remote,blade_tip_y,haft_butt_y,offhand_wrist_shaft_gap,foot_left_pivot_y,foot_right_pivot_y']
for key,row in matrix.items():
 text=(w/row['directory']/'frames/client_launch.log').read_text('utf8',errors='replace');s,q=key.split('-')
 for vals in re.findall(r'RIG FRAME (\w+) (\d+) remote=(\w+) canceledVanilla=true blade=([-\d.]+) butt=([-\d.]+) shaftWrist=([-\d.]+) footL=([-\d.]+) footR=([-\d.]+)',text):
  lines.append(','.join([q,s,*vals]))
(out/'pose-samples.csv').write_text('\n'.join(lines)+'\n','utf8')
assert len(lines)>200
cutqa=w/'qa-cut-fix/libs/eclipseking-0.10.3.jar'
with zipfile.ZipFile(release) as a,zipfile.ZipFile(cutqa) as b:
 assert all(a.read(n)==b.read(n) for n in runtimeNames)
cut=w/'accepted-interrupt-fancy/frames/client_launch.log'
if not cut.is_file() or 'INTERRUPT COMPLETE' not in cut.read_text('utf8',errors='replace'):raise RuntimeError('Missing live interrupt acceptance')
meta={**metadata,'qa_sha256':qaHash,'release_entries_identical_to_tested_payload':len(runtimeNames),'matrix':matrix,'skeleton_samples':len(lines)-1,'live_interrupt':True,'interrupt_qa_sha256':hashlib.sha256(cutqa.read_bytes()).hexdigest()}
(out/'qa.json').write_text(json.dumps(meta,ensure_ascii=False,indent=2),'utf8')
pkg=out/'蚀日君王-0.10.3-骨骼动画与实机验收.zip'
with zipfile.ZipFile(pkg,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
 z.write(release,'安装/'+release.name)
 for n in ['KingPose','KingRenderer','KingMotion','KingRig']:
  src=Path('src/main/java/pvp/eclipseking/client/'+n+'.java');z.write(P/src,'工程补丁/'+src.as_posix())
 for src in map(Path,['src/main/resources/assets/eclipseking/geo/eclipse_king.geo.json','src/main/resources/assets/eclipseking/animations/eclipse_king_combat.animation.json','src/main/resources/META-INF/mods.toml','build.gradle','tools/author_king_rig.py','tools/author_king_motion.py','tools/skeleton_asset_audit.py','tools/skeleton_trial.py','tools/skeleton_final_qa.py','tools/skeleton_delivery.py','src/qa/java/pvp/eclipseking/client/SkeletonProbe.java','src/qa/java/pvp/eclipseking/SkeletonInterruptQA.java','src/qa/java/pvp/eclipseking/UltimateQA.java','src/qa/java/pvp/eclipseking/ModelQA.java']):
  z.write(P/src,'工程补丁/'+src.as_posix())
 for pic in (P/'src/main/resources/assets/eclipseking/textures/entity').glob('*.png'):z.write(pic,'工程补丁/src/main/resources/assets/eclipseking/textures/entity/'+pic.name)
 for x in out.glob('*.jpg'):z.write(x,x.name)
 for x in ['pose-samples.csv','qa.json']:z.write(out/x,'验收/'+x)
 z.write(P/'骨骼动画-0.10.3交接说明.md','README-中文.md')
 z.write(w/'release-accepted.log','验收/52项历史服务端回归原始日志.txt')
 for key,row in matrix.items():
  lt=(w/row['directory']/'frames/client_launch.log').read_text('utf8',errors='replace')
  evidence=[i for i in lt.splitlines() if re.search(r'KING SHOT|RIG MODE|RIG FRAME|COMPLETE|LIVE RECOVERY|ULT QA ACTUAL',i)]
  z.writestr('验收/客户端-'+key+'.txt','\n'.join(evidence)+'\n')
 z.writestr('验收/客户端-取消与切换.txt','\n'.join(i for i in cut.read_text('utf8',errors='replace').splitlines() if re.search(r'KING SHOT|RIG FRAME|INTERRUPT COMPLETE|RIG MODE',i))+'\n')
 for key,row in matrix.items():
  folder=w/row['directory']/'frames/screenshots'
  for x in folder.glob('*.png'):
   # Raw, unmodified key captures + live G snapshots. Full 140-tick series remains local on each quality.
   if x.name.startswith('ultimate-audit-') and int(x.stem.split('-')[-1]) not in [t for t,_ in st]:continue
   if key.endswith('fancy') and not ('first' in x.name or 'remote' in x.name or x.name.endswith('restored.png')):continue
   z.write(x,'实机原图/'+key+'/'+x.name)
 for x in (w/'accepted-interrupt-fancy/frames/screenshots').glob('*.png'):z.write(x,'实机原图/取消与切换/'+x.name)
with zipfile.ZipFile(pkg) as z:assert z.testzip() is None;print(pkg,len(z.namelist()),pkg.stat().st_size,metadata['release_sha256'],len(lines)-1)
