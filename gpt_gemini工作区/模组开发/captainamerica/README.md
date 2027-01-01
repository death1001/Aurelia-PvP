# 美国队长 · Geckolib + EpicFight 模组（v1.0.0）

> 目标整合包：Aurelia PvP（MC 1.20.1 / Forge 47.4.10 / Geckolib 4.8.6 / classskills / EpicFight 20.14.17）。
> 源码位置：`gpt_gemini工作区/模组开发/captainamerica/`。

## 两种形式

1. **生物 NPC**：`/give @s captainamerica:spawn_egg` 或 `/summon captainamerica:captain_america`。
   - 中立、50 颗心（100 HP）、`ATTACK_DAMAGE=5.0`；**平时近战**，**目标太远（4.5~20 格）投掷振金盾牌**（3 秒冷却，命中 5 点绑定归属伤害）；
   - 手持能量棒右键招募，再右键自己的美国队长回血 12 点；按"狗的逻辑"护主，低血 20% 脱离并逃跑 10 秒后可重新招募；
   - 伤害归属、友伤过滤、无目标不投盾、闲置动画不发射实弹均按项目审查规范实现。
2. **玩家变身**：`/give @s captainamerica:morpher` 右键变身，再次右键解除。
   - 沿用蜘蛛侠变身框架：`ClassSkillsAPI.setOverride` 接管 V/B/R 身体技，TOKEN 防刷闭环（BOUND/LOCK NBT + 背包空位校验 + 3 mixin + 每 tick `valid()`）；全套战甲 `Unbreakable`；
   - **变身后获得绑定振金盾牌**（`captainamerica:shield`，继承 `SwordItem`，被 EpicFight 识别为单手武器）；解除变身时收回。

## 振金先锋 · 玩家重制（网络协议 4，内部模组版本保留 1.0.0 兼容 PvPBattle）

盾牌的节奏是“格挡/掩护 → 储振 → 掷盾 → 接回”。储振保留 6 秒、不叠层；下次投盾立即消耗储振，首个实际扣血或扣黄心的目标额外受到 8 点标称伤害。盾脱手期间仍可使用身体技。表中为无加成、无护甲目标的基础伤害：

| 按键 | 名称 | 冷却 | 效果 |
|---|---|---|---|
| V | 奔袭擒抱 | 6秒 | 向前最多 6 格，真实体积避障，沿途 14 伤；普通敌人短暂动作减速。起步即被挡不消耗冷却。 |
| B | 格斗卸力 | 7秒 | 0.6 秒内正前方 140°、6 格内首次有效近战减伤 80%，反击 8 + min(6, 来伤×0.35)，获得储振。落空返半冷却。 |
| R | 集结号令 | 30秒 | 自身储振，半径 12 格内可见友方获得 10 秒速度、力量与抗性 I；轻推可见敌方。 |
| Z | 回旋飞盾 | 6秒 | 沿准星飞 16 格，至多穿透 2 敌，各 16 伤；撞墙或到上限折返。 |
| X | 壁垒护盾 | 14秒 | 原地半径 6 格、持续 2.5 秒，保护友军不受弹幕伤害，爆炸与坠落减半；每次展开仅首次拦下敌方投射物可储振。 |
| C | 振金弹跳 | 16秒 | 首次向 16 格内可见最近敌人飞去，续跳 9 格，至多 4 个不同敌人，各 15 伤。无敌人则立即回手。 |

储振以五道金色能量向内收拢示意；强化飞盾命中显示垂直于飞行方向的十道冲击线与红色冲击环。队友不会被飞盾锁定。NPC 的变身以外玩法、装备和掉落保持原状。

所有冷却与状态由服务端 NBT 存储（死亡重生克隆保留），客户端按键只发包，不能篡改冷却；未变身或未持盾按 Z/X/C 直接提示失败且不进冷却。

## 编译与验证

```bash
export JAVA_HOME=D:/workbuddy/jdk-17.0.2
export GRADLE_USER_HOME=D:/workbuddy/gradle-home
./gradlew clean build --offline   # compileJava + reobfJar + ruleChecks
```

产物：`build/libs/captainamerica-1.0.0.jar`（mods.toml 版本 1.0.0）。
