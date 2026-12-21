# 乖离剑 · Ea（Aurelia-PvP）
独立的 Forge 模组；武器长得像三段旋刃，普攻使用 Epic Fight 长剑模板，技能沿用法杖类别。适用于 Minecraft Java 1.20.1 / Forge 47.4.10 / JDK 17。无需开始对局，无需 Epic Fight 才能运行。不含原作拆包素材。

## 安装 / 试用
将 `eastaff-2.0.1.jar` 安装到客户端和服务器的 `mods/`（双方同版本；不要与旧 eastaff 并存）。在「战斗用品」创造标签页找到乖离剑，或执行 `/give @s eastaff:ea`。请先在**新测试存档**主手持杖，用 Z / X / C；Esc → 控制 → 按键绑定 → 乖离剑技能可改键。主手基础面板攻击伤害 8，攻击速度 1.4。三个独立的 Epic Fight ActionAnimation 由服务器同步。Z、X、C 分别在第 14、17、52 tick 生效。起手期间换武器或受击会打断施法，冷却从起手算起。带整合包时通过 `#pvp_skills:staves` 及短暂的 `pvp_skill_damage_cat=staves` 衔接原法杖类别及魔法伤害归属。

| 键 | 技能 | 默认行为 | 试玩 CD |
|---|---|---|---|
| Z | 裂界 | 沿视线 15 格、70° 圆锥内按目标包围盒中心测距；实墙阻挡，每敌一次 14 魔法伤害 | 2.8 秒 |
| X | 天之锁 | 12 格球形；所有符合敌我判定的目标，包括背后，不需要准星或视线。锚定 40 tick，可转头反击；每 10 tick 请求 2 点，共 4 次，受原游戏伤害规则影响 | 12 秒 |
| C | 王之财宝 | 脚下半径 48 格，上方 48 格开启宝库。20 波，每波 160 柄，每 10 tick 一波，落点预警 10 tick，第 200 tick 末波命中，每波每目标至多 8 点魔法伤害。插地光剑保留至末波结束后 5 秒，随后由内向外消散，无碰撞和额外伤害 | 45 秒 |

C 打击检查的是光剑竖直圆柱与目标的交集，不是整个圆盘统一扣血；每道剑默认半径 1.15 格，同一波被多剑命中只算一次。固定区可撤离，屋顶可挡，已报点后新盖屋顶也能挡。无地形爆破、无强加载区块、无常驻法阵/光剑实体。两名施法者的不同大招可同时运行，原版受伤无敌帧照常生效。云层/建筑遮挡和摄影视角可能让空中圈阵不明显，可抬头观察；不降低高度来伪造宏伟感。同一目标的锁不叠加或续期；自然解锁后有 20 tick 防连控窗口。新进入的大招旁观者补收当前预警，刚进入的玩家至少获得完整预警时间才会受该大招伤害。离线、死亡或跨维不遗留无限束缚。没有向原整合包存档、箱子、公共键位写配置。

## 构建
编译需实例 mods 下的 Epic Fight 20.14.17，也可用 `-PepicFightJar=路径` 指定。客户端与服务端须同步更新。已有存档的 gate 配置需同步改为 groundRadius=48、portals=3200、heightAboveCaster=48、bladeRadius=1.725、waves=20、waveIntervalTicks=10、warningTicks=10。使用原版赤金包时运行 `python tools/pack_vermilion.py 原包.zip 输出包.zip` 一次并启用输出包。

在本子工程目录用 JDK 17 运行 `./gradlew clean build`（Windows：`gradlew.bat clean build`）。产物在 `build/libs/eastaff-2.0.1.jar`。首次构建需可访问 ForgeGradle / Minecraft 官方依赖；有正确缓存可离线。位置与数值在本世界 `serverconfig/eastaff-server.toml`，修改前停服，时长单位游戏 tick（正常 20 TPS）。共用的伤害、门数/高度/半径/波数/间隔、预警、剑宽和三个 CD 均有独立配置。正式美术和验收入口见 [ART.md](ART.md)、[TESTING.md](TESTING.md)。


## 2.0 美术与动画工程

用安装了 NumPy 和 Pillow 的 Python 在本目录运行 `python tools/forge_relic.py`，重新生成三个技能的骨骼轨道和刻纹贴图。关键帧时间以秒计，左右手目标以胸部为原点，手臂通过两段逆向运动学计算。EpicArts 负责在 Epic Fight 注册并播放动作。

Relic 生成剑柄、护手、三段旋刃和晶体。资源包应保留技能贴图并移除旧的 ea 静态物品模型覆盖，否则动态渲染器无法接管。Effects 与 Treasury 负责无光影粒子、镜头反馈、锁链和剑冢，镜头震动随游戏画面效果比例缩放。低粒子档位降低远处光剑与锁链的细节。

## 2.0.1 王之财宝

单剑柱形判定与预警圈半径为 1.725 格，保留每个施法者每波对同一目标最多命中一次的规则。开门蓄力、宝库展开、破空、落地及消散分别绑定独立音效。素材出处见 [SOUND-CREDITS.md](SOUND-CREDITS.md)，可通过 `python tools/mix_treasury.py` 重新混音。
