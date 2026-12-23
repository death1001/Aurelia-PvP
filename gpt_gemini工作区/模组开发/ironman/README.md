# 钢铁侠 · Geckolib 模组（v1.2.1 审核修复版）

> 目标整合包：Aurelia PvP（MC 1.20.1 / Forge 47.4.10 / Geckolib 4.8.6 / classskills）。
> 源码位置：`gpt_gemini工作区/模组开发/ironman/`。

## 两种形式

1. **生物 NPC**：`/give @s ironman:spawn_egg` 或 `/summon ironman:ironman`。
   - 中立、50 颗心（100 HP）、可飞行；手持能量棒右键招募（消耗 1 个），再右键自己的钢铁侠回血 12 点；
   - 已招募后按"狗的逻辑"护主（`OwnerAssistTargetGoal`），低血 20% 脱离并逃跑 10 秒后可重新招募；
   - 近战自带 `ATTACK_DAMAGE=4.0`，掌心炮/火力全开/旋转激光/导弹齐射仅在**存在锁定目标**时释放，不误伤路人与友方；
   - 追击飞行有限速（0.6）且失去目标 5 秒后缓慢降落，飞行状态写入 NBT。
2. **玩家变身**：`/give @s ironman:transformer` 右键变身，再次右键解除。
   - 严格对齐蜘蛛侠变身框架：`ClassSkillsAPI.setOverride` 接管 V/B/R 三技能槽位，TOKEN 防刷闭环
     （BOUND/LOCK NBT + 背包空位校验 + 3 个 mixin + 每 tick `valid()` 校验）；
   - 全套战甲带 `Unbreakable`，PvP 挨打不耗耐久，不会因耐久归零强制解除变身；
   - 客户端右键空手发 `PalmLaserPacket` 到服务端（Forge 1.20.1 的 `RightClickEmpty` 仅在客户端触发）；
   - 双击空格喷气飞行 5 秒：起飞后 8 tick 宽限跳过 `onGround` 竞态，每 tick 重置
     `ServerGamePacketListenerImpl.aboveGroundTickCount` 防反作弊踢出，按住跳跃上升、松开缓降。

## 技能与伤害（变身态）

| 触发 | 技能 | 冷却 | 伤害 / 机制 |
|---|---|---|---|
| 空手右键 | 掌心激光 | 3 秒 | 2 点，60 格/秒，穿透无敌帧 |
| V | 火力全开 | 10 秒 | 20 发 × 1.0 点（每 2 tick 一发，穿透无敌帧，全中 20 点） |
| B | 旋转激光圆盘 | 15 秒 | 水平半径 10 格圆柱，每 5 tick 0.5 点（全中 10 点），`indirectMagic(sp, sp)` 归属击杀 |
| R | 导弹齐射 | 30 秒 | 24 枚微型导弹短距追踪，单目标真实命中上限 6 发 × 1.5 点（9 点） |

友伤过滤统一走 `AllyCheck`（scoreboard / `al_t1~t4` 队伍标签 / FTB Teams / 驯服宠物归属）。

## 审核修复记录（v1.2.1）

- 补 `Attributes.ATTACK_DAMAGE`，修复 NPC 近战崩溃；
- 空手右键改客户端发包 `PalmLaserPacket`；
- 喷气飞行地面竞态 + `aboveGroundTickCount` 防踢 + 悬停/缓降操控；
- NPC 技能仅在有战斗目标时释放，圆盘只打目标/挑衅者，闲置随机动作不再发射实弹，
  `/ironman` 指令加 OP 权限且动画与实弹解耦；
- 高频低伤技能清零无敌帧，导弹命中计数改为 `hurt()` 成功后累加；
- 激光/导弹渲染器重写 `applyRotations` 按飞行方向旋转；
- 战甲 `Unbreakable`、菜单与丢弃同步、退出清理去重、客户端断线清空缓存、冷却死亡克隆复制；
- 清理空壳 `energy_effect` 与未接入的死代码，更新本 README 与 WorldChecks/RuleChecks。

## 编译与验证

```bash
export JAVA_HOME=D:/workbuddy/jdk-17.0.2
export GRADLE_USER_HOME=D:/workbuddy/gradle-home
./gradlew clean build --offline   # compileJava + reobfJar + ruleChecks（69 项）
```

产物：`build/libs/ironman-1.2.0.jar`（mods.toml 版本 1.2.0）。
> 注：`runGameTestServer` 的 4 个 WorldChecks 测试代码已编译通过，但 dev 环境使用官方映射，
> 与 `puffish_skills`（classskills 的上游依赖）生产 jar 的 SRG refmap 不兼容，需在完整整合包环境运行。
