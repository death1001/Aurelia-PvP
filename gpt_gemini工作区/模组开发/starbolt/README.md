# Aurelia: 逐星 · 魔导连弩（Starbolt Repeater）1.0.0

Minecraft Java **1.20.1 / Forge 47.4.10 / Java 17**。独立模组，无硬依赖，原生适配 **Epic Fight 战斗模式与原版模式**。

## 取得方式
- 创造栏「战斗」页签或 `/give @s starbolt:starbolt_crossbow`
- 已接入 `#pvp_skills:bows`（客户端自动显示 `【分类：弓箭】`，自动吃弓手技能树全伤害增幅、暴击、`bow_projectile_speed` 与「定距」被动）
- 已接入 `config/pvploot/pools/legendary.json` 金箱技能武器必出池（游戏内 `/pvploot reload` 生效）

## 操作与机制（主手持弩 · 零拉弦减速）

| 操作 | 效果 | 默认数值 |
|---|---|---|
| **按住 / 点按攻击键（默认左键）** | 疾风连射：高速低坠星矢，出膛 2 tick 后在正前方 15° 锥角 / 24 格内有视线时以最高 3.2°/tick 柔和修正追踪；Epic Fight 战斗模式下不会触发空手出拳 | 消耗 1 箭匣，射速 11 tick/发，初速 4.6 格/tick，基础 5.0 伤 |
| **右键（对空气/非交互方块）** | 穿星重矢：瞬发超高速穿甲重矢（极弱 8° / 1.2°/tick 微修正），命中举盾目标破盾并禁用盾牌 2.5 秒 + 轻击退 | 消耗 2 箭匣，CD 2.5 秒，初速 6.2 格/tick，基础 9.0 伤 |
| **Z · 战术滑步** | 沿当前 WASD 移动方向（无按键则后撤）高速低空滑步并附 25 tick 免摔，立刻回复 3 发箭匣 | CD 8 秒 |
| **X · 磁锚绊索箭** | 不耗弹匣，射出特化绊索箭；命中敌人或方块后张开半径 4.2 格、持续 3.5 秒的磁锚力场，减速并轻微拉回场内敌人 | CD 11 秒，直击 7.0 伤 |
| **C · 过载星瀑** | 立刻回复 2 发箭匣并进入 4.5 秒过载：箭匣回充加速（16t → 9t/发），微追踪增强至 4.2°/tick，箭矢命中额外产生 2.6 格星爆溅射 | CD 16 秒，溅射 4.5 伤 |

- **能量箭匣**：默认上限 6 发，停火 6 tick 后每 16 tick 自动回复 1 发；全部在服务端权威结算，切手/重连不刷满弹。
- **配置调整**：世界存档 `serverconfig/starbolt-server.toml` 可调所有速度、追踪锥角/角速度、伤害、冷却与弹匣参数。

## 构建与检验
```powershell
powershell -ExecutionPolicy Bypass -File .\build-install.ps1
```
GameTest 验证：
```powershell
$env:JAVA_HOME = 'D:\我的世界\Java\java17'
& (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName --offline runGameTestServer
```

## 占位美术与特效替换位置
当前已内置可运行占位素材，由 `tools/generate_placeholders.py` 生成：
- 3D 武器模型：`src/main/resources/assets/starbolt/models/item/starbolt_crossbow.json`
- 武器贴图：`src/main/resources/assets/starbolt/textures/item/starbolt_crossbow.png`
- 箭矢贴图与渲染器：`textures/entity/starbolt_arrow.png` + `client/StarboltArrowRenderer.java`
- 技能 HUD 图标：`textures/gui/{slide,tether,overdrive}.png`
- 特效贴图与渲染器：`textures/effect/{ring,tether,burst,trail}.png` + `client/StarboltVfxRenderer.java`
