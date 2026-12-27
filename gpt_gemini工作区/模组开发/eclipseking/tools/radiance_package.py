"""Package 0.10.2 real Blender + Effekseer art along with runtime source changes."""
from pathlib import Path
import sys,hashlib,tarfile,zipfile,re,collections
from datetime import datetime
mod=Path(__file__).resolve().parents[1];b=Path(sys.argv[1]);out=b/'deliver';out.mkdir(exist_ok=True)
sha=lambda x:hashlib.sha256(x).hexdigest()
with tarfile.open(mod/'run/pre-art-0.10.2/source-before.tar') as f:
 orig={x.name.replace(chr(92),'/').removeprefix('./'):sha(f.extractfile(x).read()) for x in f if x.isfile()}
src=[p for p in (mod/'src').rglob('*') if p.is_file()]
delta=[p for p in src if sha(p.read_bytes())!=orig.get(p.relative_to(mod).as_posix())]
for p in delta:
 q=p.relative_to(mod).as_posix()
 assert q in ['src/main/java/pvp/eclipseking/client/RegaliaArt.java','src/main/java/pvp/eclipseking/client/Radiance.java','src/main/java/pvp/eclipseking/client/RoyalEffek.java','src/main/resources/META-INF/mods.toml','src/qa/java/pvp/eclipseking/ArtDirectorQA.java'] or '/fx/radiance/' in q or '/models/radiance/' in q or '/effeks/' in q,q
# This also detects any deletion in the approved sky or gameplay sources.
for p,h in orig.items():
 if p.startswith('src/main/') and not any(p==v.relative_to(mod).as_posix() for v in delta):
  assert (mod/p).is_file() and sha((mod/p).read_bytes())==h,p
jar=mod/'build/libs/eclipseking-0.10.2.jar'
with zipfile.ZipFile(jar) as z:
 files=z.namelist()
 assert 'pvp/eclipseking/client/Radiance.class' in files
 assert 'pvp/eclipseking/client/RoyalEffek.class' in files
 assert len([n for n in files if n.endswith('.efkefc')])==4
 assert len([n for n in files if '/fx/radiance/' in n and n.endswith('.png')])==9
 assert not any('/ArtDirectorQA' in n or 'gameteststructures/' in n or n.endswith('QA.class') or n.endswith('Checks.class') for n in files)
 assert z.testzip() is None
log=(mod/'run/radiance-release-regression.log').read_text('utf8',errors='replace')
assert 'All 52 required tests passed' in log and 'BUILD SUCCESSFUL' in log
report=['# 0.10.2｜炽冕独立美术层与效果验收','',
 f'正式 JAR：{jar.name}；{jar.stat().st_size:,} bytes；SHA256 {sha(jar.read_bytes())}。','正式 Forge 游戏逻辑回归：52/52。',
 '原 0.10.1 JAR 以 SHA256 b004ef5be242442d6e4a1ab8b576a474ed0e88ca61501786f0067dabd71463c8 备份。天空源码、着色器、噪声、云接管及原震屏、全部服务端数值/技能判定/协议未变化。','',
 '## 真机运行记录',
 '固定机位样片用于审图；实际输入夹具与回放分别统计。未测试真人多人。历史迭代不冒充最终构建。near-* 为最终近距衰减后重验；之前 final-* 名称不代表近距衰减补丁已合入，实际以测试记录时的版本为准。Photon 已有迭代证据，按 past 要求不安排更多 Photon 测试。','',
 '|试验|日志完成标志|截图|Effekseer触发日志计数|','|---|---|---:|---:|']
for f in sorted(b.glob('*/frames/client_launch.log')):
 raw=f.read_text('utf8',errors='replace');name=f.parents[1].name
 match=re.findall(r'(?:ULTIMATE COMPLETE live=\d+ replay=\d+|ART TURN TABLE COMPLETE \d+|MELEE COMPLETE observed=\d+[^\n]*|FORMS COMPLETE \d+|ROYAL COMPLETE keys=\d+ domain=\d+)',raw)
 if match:
  report.append(f'|{name}|{match[-1].strip()}|{len(list((f.parent/"screenshots").glob("*.png")))}|{raw.count("REGALIA EFFEK ")}|')
report+=['','参考 Excalibur 1.3.0：同一安装的原版客户端，在隔离 Fancy 场景重放 C 技能视觉载荷，未修改 Excalibur 文件。其原生特效在 Fancy 显示，Photon 参考回放未能显示，不能当成对照。实机截图无后期。','',
 '## 使用方法','先关闭游戏，备份并替换 eclipseking-0.10.1.jar；不要同时安装两个版本。服务端与客户端使用同版。无需 AAA Particles 或第三方光影也能使用原生材质/几何；有 AAA Particles 2.2.3 且非 Fabulous 时可播放附加 Effekseer 纹理火花。Fabulous 保留同一 Blender 贴图和网格退化，不额外启用 AAA，避免独立粒子合成缓冲丢失。','',
 '## 美术源与差量','真实使用 Blender 4.2.9，文件 royal_radiance.blend 包含狮面雕模（55部件/7440三角）及 9 个透明 512×512发光纹理烘焙场景。独立 Blender Python 脚本可重新构建；所有白底图均为 RGBA，不需外部素材。','真实使用 Effekseer 1.70e CLI 编译自建 4套 .efkproj，包含由 Blender 渲染的太阳/火花贴图，输出 .efkefc 与关联PNG。','原生层沿用 Excalibur 三层视觉方法：实体轮廓、自发光材质主体、加法光晕；在 AFTER_PARTICLES 批处理。光柱白核、流动螺旋、刀光贴图层、法阵/碎屑分色。技能触发仅从现有同步重建。','保持大招青色边界和四个开放避险方向；终焉粒子位于空中。审图发现初次实按 E 时第三人称可能钻入巨狮模型、R光柱白热芯太近会过曝；最终采用镜头与模型距离、相机至光柱轴的距离渐隐并抑制贴脸 Effekseer。近距实际截图验收已恢复可见目标。','本次不安装正式实例、不修改地图或保存、不推送 Git。source_delta 必须叠加已有第10阶段0.10.1全工程，非完整仓库。','未穷举全整合包、多机延迟和所有第三方光影；帧率非基准测试。']
doc=out/'README-0.10.2.md';doc.write_text('\n'.join(report)+'\n','utf8')
zip_path=out/'蚀日君王-0.10.2-Blender与Effekseer-视觉重制.zip'
with zipfile.ZipFile(zip_path,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
 z.write(jar,jar.name);z.write(doc,'README-0.10.2.md')
 for f in sorted(out.glob('*.jpg')):z.write(f,'preview/'+f.name)
 for f in delta+[mod/'build.gradle',mod/'tools/blender_royal_art.py',mod/'tools/effekseer_royal_art.py',mod/'tools/radiance_trial.py',mod/'tools/radiance_package.py']:
  z.write(f,'source_delta/'+f.relative_to(mod).as_posix())
 for f in (mod/'art/radiance').rglob('*'):
  if f.is_file() and f.suffix in ['.blend','.efkproj','.png']:z.write(f,f.relative_to(mod).as_posix())
with zipfile.ZipFile(zip_path) as z:assert z.testzip() is None;print('items',len(z.namelist()))
print('JAR',jar.stat().st_size,sha(jar.read_bytes()));print('ZIP',zip_path.stat().st_size,sha(zip_path.read_bytes()),zip_path)
