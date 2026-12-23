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

## 技能体系（文档两套机制零重合）

| 体系 | 键 | 技能 | 冷却 | 效果 |
|---|---|---|---|---|
| 身体技（V/B/R，无盾亦可） | V | 奔袭擒抱 | 7s | 突进 4 格 + 6 点钝击 + 1s 僵直（前方有墙拒绝释放且不进冷却；大型 BOSS 免疫僵直） |
| | B | 格斗卸力 | 9s | 1.2s 近战反制窗口，反弹部分伤害 + 击退 + 减速；未受击返还一半冷却；箭矢/爆炸不触发 |
| | R | 集结号令 | 40s | 9 格球形友方 18s 移速/攻击/减伤，敌方轻微震退 |
| 盾牌技（Z/X/C，持盾触发） | Z | 回旋飞盾 | 30s | 飞出 8 格、穿透最多 2 敌，撞墙/到上限折返追踪玩家回手或掉落 |
| | X | 壁垒护盾 | 14s | 2s 6 格屏障挡弹幕，友方爆炸/坠落减半，不反击不击退 |
| | C | 振金弹跳 | 18s | 脱手盾在最多 4 个敌人间链式跳弹后回手 |

所有冷却与状态由服务端 NBT 存储（死亡重生克隆保留），客户端按键只发包，不能篡改冷却；未变身或未持盾按 Z/X/C 直接提示失败且不进冷却。

## 编译与验证

```bash
export JAVA_HOME=D:/workbuddy/jdk-17.0.2
export GRADLE_USER_HOME=D:/workbuddy/gradle-home
./gradlew clean build --offline   # compileJava + reobfJar + ruleChecks
```

产物：`build/libs/captainamerica-1.0.0.jar`（mods.toml 版本 1.0.0）。
