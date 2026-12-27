"""Record per-run results and package raw screenshots for local review."""
from pathlib import Path
import sys,json,subprocess,hashlib,zipfile,shutil
V=Path(__file__).resolve().parents[1]
R=V.parents[1]
W=V/'.work/white_night'
A=R/'gpt_gemini工作区/模组开发/white_night'
B=W/'bench2'
manifest=json.loads((W/'release.json').read_text(encoding='utf8'))
J='white_night-2.0.0.jar'
assert manifest[J]==hashlib.sha256((A/'build/libs'/J).read_bytes()).hexdigest()
paths=[B/(label+'.csv') for label in ['idle','single','repeat','four','eight']]
lines=subprocess.check_output([sys.executable,V/'vfx_benchmark.py',*paths,'--column','frame_ms'],text=True).splitlines()
stats=[]
for path,line in zip(paths,lines):
    x=json.loads(line)
    values=x.get('stats',x.get('baseline'))
    stats.append(values)
    print(path.stem,values)
output=W/'validation.md'
with output.open('w',encoding='utf8') as f:
    f.write("""# 白夜·圣骸骑士 2.0 实机记录

Forge 47.4.10，Minecraft 1.20.1，RTX 4060 Laptop，854 × 480，视距 8，模拟距离 6。隔离场地为石英砖和深板岩，未改动 Aurelia。高品质与极佳画质均由 vfx_ingame_launch.py 挂载 Embeddium、Oculus、ImmediatelyFast、Particle Core、EntityCulling、Epic Fight、ClassSkills。两次日志均确认光影关闭。

## 视觉与战斗

- 运行环境检查、3 组 Effekseer 工程、2 个 Blender 网格、编译后资源引用与颜色校验通过。CPU 预览检查了气浪、碎光、爆环。动态剑轨、残影及骨骼动作以实机为准。
- 最终高品质、极佳各 23 张原图逐张复核。剑弧能看到银蓝渐变与金边，节点预警贴地，解放光翼与圣环完整。近身准星可见，背后第三人称的玩家模型会占据部分中心视野。格挡镜头可见锁定红边，侧移时会有短暂残影交叠。极佳使用 Java 动态几何，省去高品质的 AAA 短粒子层。
- 实机柱前停止于 Z=6.5，目标 500 HP；移除石柱后白隙终点 Z=-3.5，目标 493.112 HP，剑势 1。正面格挡成功时本体 1000 HP，剑势 2。硬直、转阶段与复位日志见下。测试驱动在 49% 附近模拟受击，半血边界另由离线规则检查。
- 启动阶段两档出现 GL_INVALID_ENUM。高品质还在加载 flare 和 corona 附近各记录一次。尚未定位原因，未见整层缺失、白屏或崩溃。游戏测试默认静音，未试听混音。未进入正式存档，未做多人联机与网络延迟验证。

## 性能

同一高品质客户端，固定机位，预热后每组采集 600 个游戏 tick 的实际渲染帧间隔，各做一轮。单次为六闪，连发为星轨剑阵十次。四体和八体使用本地无敌 Boss 同时释放星轨剑阵十次。读数包括模拟、驱动、同步等待和客户端其他模组。没有真实四人、八人客户端数据，也没有三轮统计。目标为单体相对空场 P99 增量不超过 3 ms。

|场景|帧数|平均 FPS|平均 ms|P95 ms|P99 ms|最长 ms|1% Low FPS|P99 增量 ms|
|---|---:|---:|---:|---:|---:|---:|---:|---:|
""")
    for name,x in zip(['空场','单次六闪','星轨十次','四体同屏','八体同屏'],stats):
        f.write(f"|{name}|{x['frames']}|{x['fps']:.1f}|{x['mean_ms']:.2f}|{x['p95_ms']:.2f}|{x['p99_ms']:.2f}|{x['max_ms']:.2f}|{x['low_1pct_fps']:.1f}|{x.get('delta_p99_ms',0):+.2f}|\n")
    history=W/'bench/before.md'
    if history.is_file():
        f.write("\n### 优化前的对照记录\n\n18 格以外限制残影数量、减少小环分段之前，同一测试脚本的记录如下。两次分别测量，跨轮波动也会影响结果。\n\n")
        for row in history.read_text(encoding='utf8').splitlines():
            if row.startswith('|'): f.write(row+'\n')
    for mode in ['g1_fancy','g2_fabulous']:
        log=(W/'run4'/mode/'client_launch.log').read_text('utf8',errors='replace')
        f.write('\n## '+mode+'\n\n```text\n'+'\n'.join(l.split(']: ')[-1] for l in log.splitlines() if '[WN_CHECK]' in l or '[WN_AI]' in l)+'\n```\n')
    f.write('\n## 正式包 SHA-256\n\n'+manifest[J]+'\n')
shutil.copy2(output,A/'实机验收.md')
with zipfile.ZipFile(W/'WhiteNight-2.0-review.zip','w',compression=zipfile.ZIP_DEFLATED) as z:
    for item in [W/'index.html',W/'release.json',output,*paths,*sorted((W/'run4').glob('*/screenshots/*.png')),*sorted((W/'preview').glob('*.png'))]:
        z.write(item,item.relative_to(W))
    for item in (W/'bench').glob('*.csv'):
        z.write(item,item.relative_to(W))
with zipfile.ZipFile(W/'WhiteNight-2.0-review.zip') as z:
    assert z.testzip() is None
    assert sum('/screenshots/' in k for k in z.namelist())==46
