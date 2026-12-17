from pathlib import Path
import json,sys
sys.path.insert(0,'Rampart')
from plan import P
V,T=json.load(open('Rampart/points.json'))
Q=[(x+14*((P[(i+1)%12][1]>P[i-1][1])-(P[(i+1)%12][1]<P[i-1][1])),z-14*((P[(i+1)%12][0]>P[i-1][0])-(P[(i+1)%12][0]<P[i-1][0])))for i,(x,z)in enumerate(P)]
bands=[(-3357,-3190,13667,15309),(-3189,-2814,13579,15309),(-2813,-2371,13299,15309),(-2370,-1699,13299,15061),(-1698,-1347,13299,14733)]
assert sum((b-a+1)*(d-c+1) for a,b,c,d in bands)==3507609
roofs={(x,z):r+1 for x,z,f,y,r,dx,dz in T}
doc=Path('Aurelia-PvP边界与坐标.md')
obj=dict(world='Aurelia',dimension='minecraft:overworld',version='1.20.1',minY=-64,maxYExclusive=2032,wallXZ=P,barrierXZ=Q,bandsInclusive=[dict(minZ=a,maxZ=b,minX=c,maxX=d)for a,b,c,d in bands],towers=[dict(x=x,z=z,roofFeetY=r+1,deckFeetY=y+1)for x,z,f,y,r,dx,dz in T],gates=[dict(name=n,x=x,z=z,passageY=f,deckFeetY=y)for n,(x,z,f,y)in zip('北东南西水',V)])
Path('Aurelia-PvP.json').write_text(json.dumps(obj,ensure_ascii=False,indent=2),encoding='utf8')
s="""# Aurelia · PvP 边界与坐标

**活动范围以屏障内侧为准，包含整圈城墙和塔楼。** 推荐把下表当作投放、据点和计分的统一判定条件。适用 Java 1.20.1 / Forge 47.4.10，存档文件夹 `Aurelia`，维度 `minecraft:overworld`。

[读取 JSON 数据](Aurelia-PvP.json) · [城墙平面图](Rampart/map.svg) · [全部传送点](Rampart/tour.txt) · [返回逻辑](gpt_gemini工作区/模组开发/aureliabounds/src/main/java/pvp/bounds/Boundary.java) · [范围函数](gpt_gemini工作区/模组开发/aureliabounds/src/main/java/pvp/bounds/Arena.java)

## 1．判定活动范围

X 向东增大，Z 向南增大。对玩家脚部坐标向下取整，负数也用 floor。按 Z 选一行，再判断 X。表内两端均算界内。脚部 Y 满足 `-64 <= y < 2032`。全区共 **3,507,609** 个水平格，含水面、建筑和陡坡。

| 地带 | Z 闭区间 | X 闭区间 |
|---|---:|---:|
"""
for name,(a,b,c,d)in zip(['北山','西北转折','中央宽段','东侧退进','南部平原'],bands):s+=f'| {name} | {a} ～ {b} | {c} ～ {d} |\n'
s+="""
例如 (14304, -2016) 在城内，(15000, -1500) 和 (13400, -3300) 虽在外接矩形内，却分别落在东南、西北墙外。地下屏障为避让矿道等设施有局部外绕，活动规则沿用地表范围，地下也不向外扩张。

## 2．十二处转角

从西北侧北墙起点顺时针排列，末行连回首行。城墙中心线长 7,936 格，屏障向外平移 14 格。屏障坐标指屏障方块本身，不能用作落脚点。到塔顶时给 X 和 Z 各加 0.5，Y 已是脚部高度。

| 编号 | 墙线 X | 墙线 Z | 塔顶 Y | 屏障 X | 屏障 Z |
|---|---:|---:|---:|---:|---:|
"""
for i,((x,z),(u,v)) in enumerate(zip(P,Q),1):s+=f'| C{i:02} | {x} | {z} | {roofs[x,z]} | {u} | {v} |\n'
s+="""
## 3．城门与集合点

| 地点 | 门下 X Y Z | 巡道 X Y Z |
|---|---|---|
"""
for name,(x,z,f,y)in zip('北东南西水',V):s+=f'| {name}门 | {x+.5} {f} {z+.5}{"（水面）" if name=="水" else ""} | {x+.5} {y} {z+.5} |\n'
s+="""
南门巡道适合作为集结点。水门下方是水面，集合请用巡道。JSON 的 towers 数组收录 85 座塔楼，roofFeetY 与 deckFeetY 分别为塔顶与巡道脚部高度，X、Z 是整数方块坐标。

## 4．越界返回

安装文件为 [aureliabounds-1.0.0.jar](mods/aureliabounds-1.0.0.jar)。在下次启动此 Forge 实例后生效。存档改名需同步修改源码中的文件夹判断。复制到专用服务器时也要安装该模组并核对世界目录名。

- 每个玩家服务端 tick 结束时检查，适用于存活的生存和冒险玩家。创造、旁观和其他维度豁免。没有对局开关，非比赛期间也生效。
- 按水平距离从近到远尝试四座哨塔，优先塔顶，再试同塔巡道。要求脚下完整碰撞面、上方三格空气。四塔全部堵塞时，每 tick 轮换检查另一座塔。所有落点都堵塞时会继续重试。
- 返回时脱离坐骑，结束鞘翅滑翔，保留朝向，清除速度及累计坠落距离。坐骑不随人传回。没有额外伤害、无敌、回血或背包操作。
- 验收时可在测试副本用创造模式飞到南墙外，再切冒险模式，检查是否收到返回提示。普通步行被屏障拦住时尚未越界，因此不会触发传送。

## 5．随机战利品宝箱接入

建议先从 X = 13299..15309、Z = -3357..-1347 的整数矩形等概率抽样，再按下列函数拒绝无效点。边距 32 是普通宝箱的建议值，预筛后有 3,254,297 个水平候选格。城墙专项宝箱可另用 towers 坐标，在巡道两侧人工选位。

```js
// arena 为 Aurelia-PvP.json 解析结果
function insideXZ(arena, x, z) {
  x = Math.floor(x)
  z = Math.floor(z)
  return arena.bandsInclusive.some(b =>
    b.minZ <= z && z <= b.maxZ && b.minX <= x && x <= b.maxX)
}
function lootCandidate(arena, x, z, margin = 32) {
  return [-margin, margin].every(dx =>
    [-margin, margin].every(dz => insideXZ(arena, x + dx, z + dz)))
}
```

1. **选择高度。** 按地表、室内楼层、城墙、空岛分池采样。只查最高方块容易把箱子放在树冠、屋顶或空岛上。检查脚下可承重，箱位和上方为空气，至少一侧可站立，排除水、岩浆、屏障、危险方块及现有方块实体。
2. **预留通道。** 建议跳过塔心 4 格、城门中心 12 格及出生点 (14304, 68, -2016) 周围 16 格。记录已选位置，限制重试次数，避免把所有空位反复塞满。
3. **登记战利品。** 本机已安装 `pvploot`，三个 ID 为 `pvploot:common_loot_chest`、`pvploot:rare_loot_chest`、`pvploot:legendary_loot_chest`。优先在服务端主线程用正常方块放置流程，触发 [LootChestBlock.onPlace](gpt_gemini工作区/模组开发/pvploot/src/main/java/pvp/pvploot/LootChestBlock.java) 的 `LootChestSavedData.get(sl).registerChest(pos, tier)`。直接写 MCA 会跳过该回调。奖池见 [config/pvploot/pools](config/pvploot/pools)。
4. **维护。** 变更墙线后同步更新 JSON、Arena.java、判定测试和本文，重新编译部署。当前模组内置坐标，单改 JSON 不会改变越界判定。本次没有生成宝箱。
"""
doc.write_text(s,encoding='utf-8-sig')
print(Q)
