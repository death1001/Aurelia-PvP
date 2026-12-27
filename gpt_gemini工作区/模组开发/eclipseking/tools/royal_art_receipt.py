"""Audit QA markers and file counts. A screenshot alone is not a pass."""
from pathlib import Path
import argparse,hashlib,re,statistics,zipfile,tarfile
from datetime import datetime
mod=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser();parser.add_argument('root',type=Path);args=parser.parse_args()
base=args.root
jar=mod/'build/libs/eclipseking-0.10.1.jar'
with zipfile.ZipFile(jar) as z:
 names=z.namelist()
 assert not any('/qa/' in n or n.endswith('QA.class') or 'Checks.class' in n or 'gameteststructures/' in n or '/ArtDirectorQA' in n for n in names)
 for n in ['RegaliaArt.class','RoyalSky.class','RoyalImpact.class','RoyalCloudCurtain.class','eclipse_sky.fsh','royal_solid.png','HudChannel.class','RoyalSkills.class']:
  assert any(k.endswith(n) for k in names),n
 report=['# 蚀日君王 0.10.1｜本地验收记录','',f'记录写入时间：{datetime.now():%Y-%m-%d %H:%M:%S}（北京）。',f'正式 JAR：`{jar.name}`，{jar.stat().st_size:,} B，{len(names)} 项；无 QA/测试类。',f'SHA-256：`{hashlib.sha256(jar.read_bytes()).hexdigest()}`','']
log=(mod/'run/day-crown-final-test.log').read_text('utf8',errors='replace')
assert 'All 52 required tests passed' in log and 'BUILD SUCCESSFUL' in log
report+=['## 玩法及兼容回归','独立 Forge Server GameTest：52/52，通过。网络消息、目标选择、数值、阶段切换、伤害、冷却等原有服务端源码与开工时备份逐字节相同。', '可关闭震屏，客户端仅对 roll 加有上限的短脉冲；准星和服务端射线不随震屏移动。','',
'## 真机隔离客户端','图像来自 1.20.1 / Forge 47.4.10 的临时副本，非 Blender/概念图。按键测试与固定时刻渲染回放分开记录。下列各组含迭代中间版本；并非每个观察点均在每一补丁版本重新截取。','',
'|隔离测试|实际完成标记|实机图|是否真人多人|','|---|---|---:|---|']
for path in sorted(base.glob('*/frames/client_launch.log')):
 name=path.parents[1].name
 s=path.read_text('utf8',errors='replace')
 matches=re.findall(r'(?:ULTIMATE COMPLETE live=\d+ replay=\d+|ART TURN TABLE COMPLETE \d+|MELEE COMPLETE observed=\d+[^\n]*|FORMS COMPLETE \d+|ROYAL COMPLETE keys=\d+ domain=\d+)',s)
 if not matches:continue
 cnt=len(list((path.parent/'screenshots').glob('*.png')))
 report.append(f'|{name}|{matches[-1].strip()}|{cnt}|否|')
report+=['','`plates`：由 QA 在隔离游戏中重放同步快照并固定机位，25 景覆盖动作、领域、屋顶、背向、远景和恢复，不计作输入测试。`royal` / `melee` / `forms` / `G`：原阶段的实际输入/服务器状态与回放夹具。','','## 审图后修正','- Photon 对较大的半透实体面容易呈现为实心罩。已移除填满画面的爆炸半球，保留经纬骨架与碎焰。安全扇区保留青箭头、清晰边界、内部标线，地面可见。','- 普通画质下，原版低空方块云会横截黑日。现在只在当地王权天空接管时跳过原版云绘制；抬头看日冕、转头看云、进石屋只见屋顶，技能结束后恢复原天色与云。','- R 加强了金属边缘、渐变矛脊与叉翼；强化第八矛在锁定后即显示 3.5 格外圈。从视角背面亦能看到战戟上挑蓝银刃。','- G 八根柱子先后点亮，高潮时留下细金余迹；天际黑日与阵地球是两个不同空间层级。','','## 性能与边界','快照在原服务端同步上重建，未增加逐帧网络包或网络实体；有限实例上限、地面远距细节裁减、天空球 VBO 缓存。帧率只属本机观察，不是对照基准，制作过程存在其他 Minecraft/Gradle 并发。原版/Photon 的真实多人网络抖动、高密度多人并发、第三方透明方块、所有光影均未穷举。','原 Launcher/测试夹具可能报告缺失无关配方、可选整合或 Epic Fight 联网检查失败；非本次网络或玩法变更。','', '## 本地路径',f'完整截图与客户端日志：`{base}`。', '旧 JAR 和源码快照：`run/pre-vfx-0.10.1/`。不应将 QA 包或旧版同时装进 mods。']
with tarfile.open(mod/'run/pre-vfx-0.10.1/source-before.tar') as t:
 for e in t.getmembers():
  if not e.isfile(): continue
  q=e.name
  if q.startswith('src/main/java/pvp/eclipseking/') and '/client/' not in q and not q.endswith('HudLayout.java'):
   assert (mod/q).read_bytes()==t.extractfile(e).read(),q
doc=mod/'王权特效-0.10.1实测记录.md';doc.write_text('\n'.join(report)+'\n','utf8');print(doc)
