# 方块胖蜘蛛侠 · Geckolib 模组（v1.5.1 稳定版）

> 目标整合包：Aurelia PvP（MC 1.20.1 / Forge 47.4.10 / Geckolib 4.8.6 已装）。
> 源码位置：`gpt_gemini工作区/模组开发/spiderman/`（与其他自研模组一致）。

## v1.5.1 修正（护主 AI + 创造模式物品栏）

1. **已招募蜘蛛侠 = 狗的逻辑护主**：新增 `OwnerAssistTargetGoal`（相当于原版狼的 `OwnerHurtTargetGoal` + `OwnerHurtByTargetGoal` 合并版）：
   - 主人攻击了哪个生物，蜘蛛侠就把 **同一个生物** 设为目标并一起打；
   - 哪个生物攻击了主人，蜘蛛侠就锁定它保护主人；
   - 主人中途换目标时同步切换；主人潜行（待命）时不出击；
   - 不打主人、主人的队友/盟友/宠物（`AllyCheck`）；只响应最近 5 秒内的攻击事件，战斗结束后不追旧目标。
2. **近战优先于跟随**：`MeleeAttackGoal` 优先级 2、`FollowOwnerGoal` 优先级 3（与原版狼一致），战斗时不会因主人走远被跟随 AI 拉走。
3. **野生中立**：不注册 `NearestAttackableTargetGoal`，不会主动攻击任何生物；自己被打时由 `HurtByTargetGoal` 反击攻击者。`canAttack` 恢复为 `super.canAttack` + 主人/友方过滤，不再是恒 false。
4. **所有自研物品进入创造模式物品栏**：`SpidermanMod#buildCreativeTabs` 监听 `BuildCreativeModeTabContentsEvent`：
   - 战斗（COMBAT）：变身面具 `transform_item` + 蜘蛛侠全套盔甲 `helmet/chestplate/leggings/boots`；
   - 食物与饮品（FOOD_AND_DRINKS）：滚木辣条 `latiao`；
   - 刷怪蛋（SPAWN_EGGS）：蜘蛛侠刷怪蛋 `spawn_egg`。
5. **测试**：`RuleChecks` **84 项通过**，`runGameTestServer` 3/3 通过。

## v1.5 体验修正（领域 / 盔甲朝向 / 蛛丝粒子）

1. **领域释放者不受效果**：`DomainManager.playersInside` 排除施法者本人，施法者不会再被发辣条/弹提示；`applyDomainDamage` 跳过施法者 UUID，不扣血。
2. **领域范围加大**：`RADIUS` 8 → **12 格**，屏障粒子改为 64 点 × 5 层彩色圆筒，盒子检测范围同步扩大。
3. **领域不伤己方随从**：扣血结算跳过 `AllyCheck.isFriendly(caster, e)` 为真的目标（驯服宠物、`OwnableEntity` 主人为施法者、同队队友/盟友），自己的蜘蛛侠随从/宠物/队友在领域内不掉血。
4. **变身盔甲脸朝向修复**：`tools_gen_armor_geo.py` 重写——把实体 geo 的 72 个 cube 绕竖轴旋转 180°（box-UV 展开为逐面 `uv`/`uv_size`），左右臂/腿来源对调，生成的 `geo/item/spiderman_armor.json` 正面朝 -Z，玩家变身后脸不再反；脚本内置“逐面 UV 重烘焙 == 旋转后 quad”回验断言。
5. **蛛丝改为白色粒子**：`WebProjectile` 移除 Geckolib 模型/动画，改为客户端每 tick 沿飞行轨迹铺纯白 + 淡白 `DustParticleOptions` 粒子线，粘住后散落白点；`WebProjectileRenderer` 改为不绘制几何体的占位渲染器；删除 `WebProjectileModel` 与 `web.json` geo/anim、`web.png`；实体 `updateInterval` 10 → 1，消除一卡一卡的位置跳变。
6. **测试**：`RuleChecks` 68 项通过（新增领域/粒子/朝向校验）。

## v1.4 玩法重做（3 技能 + 领域 + 中立生物）

1. **血量 50 颗心**：`createAttributes` 设 `MAX_HEALTH=100`（原 40）。
2. **中立生物**：移除 `MeleeAttackGoal` / `BellyBashGoal` / `HurtByTargetGoal` / `NearestAttackableTargetGoal` 与攻击属性，`canAttack` 恒为 false，不会自动攻击任何生物。
3. **变身直接套建模**：盔甲物品改为 `SpiderArmorItem implements GeoItem`，由 `GeoArmorRenderer` + `SpiderArmorModel` 把 `geo/item/spiderman_armor.json`（由 `tools_gen_armor_geo.py` 从实体 geo 按盔甲骨骼名拆分出 72 个 cube）渲染到玩家身上，复用实体贴图/动画，不再依赖原版盔甲贴图。
4. **技能冲突清理 & 跳跃上限**：移除 G 摆荡与 H/J/K/L 表情按键；保留 R 超级跳，但空中最多 2 下（`MAX_JUMPS=2`，落地清零），第 3 次起被拒绝并提示。
5. **最终 3 个技能（含冷却）**：
   | 键 | 技能 | 冷却 | 实现 |
   |---|---|---|---|
   | Z | 发射蛛丝给敌人缓慢效果 | 5 秒 | `WebProjectile.MODE_SLOW`，命中施加 3 秒缓慢 II |
   | X | 发射蛛丝把敌人拉取过来 | 10 秒 | `WebProjectile.MODE_PULL`，命中把目标朝发射者拉，`hurtMarked` 同步 |
   | C | 展开领域 | 5 分钟 | `DomainManager`，以玩家为中心的彩色圆形屏障，维持 30 秒 |
   - 冷却由 `SkillCooldowns` 按 tick 记录，`CooldownPacket` 同步到客户端，`AbilityHud` 在图标上压暗并显示倒计时（5 分钟显示 `4:59` 这类分秒）。
6. **C 领域机制**：
   - 半径 8 格、跟随玩家中心的红/蓝/青 `DustParticleOptions` 彩色圆筒屏障，30 秒（600 tick）后消散。
   - 领域内玩家一次性获得 **16 个滚木辣条**，屏幕（动作栏 + 聊天栏）提示：`你必须吃掉这些辣条,不然mj会配了你`。
   - 辣条现在可食用（右键吃下，约 1.6 秒），吃 1 个获得 **3 秒「滚木辣条效果」**（自定义 MobEffect，HUD 显示图标）。
   - 拥有该效果且身处领域内时 `LivingHurtEvent` 取消全部伤害；否则每秒**直接扣 1 颗心**（`setHealth` 绕过护甲与无敌帧，生物同样直接扣血），归零时用 `genericKill` 触发死亡。
   - 领域在主人死亡/退出/切维度/对局重置时移除。
7. **测试**：`RuleChecks` 61 项 + `WorldChecks` 3 个 GameTest（招募/回血/逃跑、友伤/清理、强制战甲）。

> 编译：`./gradlew clean build gameTestClasses`（JDK17）。`ruleChecks` 61 项通过，`runGameTestServer` 3/3 通过。

## v1.3 关键修复（阻塞性 Bug）
1. **实体属性注册**：补 `EntityAttributeCreationEvent`，修复生成蜘蛛侠即 NPE 崩溃。
2. **刷怪蛋**：改用 `ForgeSpawnEggItem`（惰性引用），修复注册阶段 `Registry Object not present` 崩溃。
3. **移除空监听器**：删除无 `@SubscribeEvent` 方法的 `EVENT_BUS.register(this)`。
4. **双端隔离**：`AbilityStatePacket` 用 `DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)`，专用服不再 `NoClassDefFoundError`。
5. **速度同步**：`SpiderAbilities` 所有 `setDeltaMovement` 后补 `hurtMarked = true`，超级跳/摆荡/爬墙在客户端生效。
6. **物品模型**：补齐 latiao / transform_item / spawn_egg 的 `models/item/*.json` 与面具贴图，不再紫黑方块。
7. **友伤过滤**：`AllyCheck` 接入 scoreboard / `al_t1~t4` 队伍标签 / FTB Teams，蛛丝不误伤主人与队友。
8. **生命周期清理**：`LifecycleCleanup` 在死亡/切维度/退出/对局重置时清理变身状态与影子实体。
9. **测试**：`RuleChecks`（30 项纯 Java 规则校验）+ `WorldChecks`（GameTest：招募/回血/逃跑/友伤/清理/强制战甲），`./gradlew check` 与 `runGameTestServer` 可跑。
10. **体积修复**：Geckolib 已把 geo 像素坐标自动 `/16`（16 像素 = 1 格），渲染器却又乘了 `1/16` 量级的系数，造成双重缩小（蜘蛛侠仅 0.11 格高、蛛丝仅 0.03 格）。改为相对倍数：`SpiderManRenderer.withScale(1.0f, 0.95f)` → 约 1.44 宽 × 1.9 高，贴合 `sized(1.2f, 1.9f)` 碰撞箱；`WebProjectileRenderer.withScale(0.8f)` → 约 0.5 格，贴合 `sized(0.5f, 0.5f)`。NPC、变身影子、蛛丝弹射物共用这两个渲染器，一并生效。
11. **脸朝向修复**：Geckolib 的 `applyRotations` 按 `180° - yaw` 旋转，要求模型正面朝 -Z；导出的 geo 面部（眼睛层）在 +Z 导致后脑勺朝前。`SpiderManRenderer.render` 在 `super.render` 前绕 Y 轴转 180° 修正。
12. **变身 = 强制穿全套蜘蛛侠战甲**：新增 4 件盔甲 `spiderman:helmet / chestplate / leggings / boots`（`SpiderArmorMaterial` 护甲值 3/8/6/3）。右键面具变身时 `SpiderArmor.equipFull` 强制换上全套（原护甲退回背包），每 tick `enforce` 锁定无法脱下/替换；解除变身、死亡、切维度、退出、对局重置时 `removeAll` 卸下。不再隐身、不再生成影子实体。
13. **技能图标 HUD**：`AbilityHud` 注册 `RegisterGuiOverlaysEvent`，变身后屏幕右下角显示两张图标——蛛网 = G 蛛丝摆荡，上升箭头 = R 超级跳（`textures/gui/skill_grapple.png`、`skill_jump.png`）。

> 编译：`./gradlew clean build gameTestClasses`（JDK17）。`ruleChecks` 30 项通过，`runGameTestServer` 3/3 通过。

## 这是什么

把 `spiderman-voxel` 的方块蜘蛛侠做成真正的生物实体 + 完整行为逻辑，不再是纯皮肤替身：

- **动态 NPC**：会 idle/走路/近战/受击，还会因为肚子撞人、定期抽风表演滑稽动作（拍肚子/跳舞/生气/挠头/发丝手势）
- **战斗策略**：近战 +「肚子撞人」冲锋重击（蓄力→猛冲→命中击退+拍肚子）
- **玩家可扮演**：右键面具变身，解锁真实能力——蛛丝摆荡、爬墙、超级跳（不再是纯视觉皮肤）

## v1.1 本次升级

### 1. 修复骨架硬伤
- `geo.json` 7 个骨骼补 `parent`（body 为根，其余挂 body）。此前平级导致 victory 转身只有躯干转、头/四肢散架。
- 近战命中时把 `DATA_STATE` 设 2，真正播放 attack 动画（此前留了状态位但没接回调）。
- 重新导出资源后已用 `tools_add_anims.py` 补回 webshoot/angry/confused 三条动画（保持 9 条）。

### 2. 玩家能力系统（`ability/` + `network/` + 按键）
变身后作用在**玩家本体**（影子实体只做视觉跟随）：

| 能力 | 按键 | 实现 |
|------|------|------|
| 蛛丝摆荡 | G（按住收绳/松开甩出） | 绳长约束 + 重力切向投影 = 真钟摆；瞄准方块发射，最长 30 格；松手保留切向速度增益甩出；白色粒子画蛛丝 |
| 爬墙 | 贴墙移动自动触发 | 检测 `horizontalCollision` + 水平移动意图，抵消下滑并缓慢上爬 |
| 超级跳 | R | 起跳纵向速度 0.95（原版 ~0.42）+ 水平 1.3 倍，带云粒子 |
| 滑稽动作 | H/J/K/L | 拍肚子/跳舞/生气/挠头，走网络包让影子实体播放 |

- 网络包：`GrapplePacket`/`SuperJumpPacket`/`EmotePacket`（C→S）+ `AbilityStatePacket`（S→C 同步变身状态）。
- 变身状态由 `SpiderAbilities` 服务端维护，退出登录自动清理；`TransformItem` 变身/解除时同步状态。

### 3. NPC 行为 AI（`entity/goal/`）
- `BellyBashGoal`：锁定目标 2.5~10 格 → 蓄力 0.6s（生气动作）→ 冲锋 → 命中造成 9 点伤害+击退+拍肚子，冷却 5~9s。
- `FunnyEmoteGoal`：空闲且无目标时随机播放滑稽动作，附近有玩家时优先朝其表演；发现敌人可中断。

## v1.2 本次新增（滚木辣条 / 招募 / 蛛丝）

### 物品：滚木辣条 `spiderman:latiao`
- 16×16 像素风辣条图标（`textures/item/latiao.png`）。
- **讨食**：手持辣条时，未招募的蜘蛛侠会被吸引过来，用大肚子顶你（伴随拍肚子动画与轻推）。
- **招募**：手持辣条右键未招募蜘蛛侠 → 消耗 1 个，招募成功。
- **回血**：手持辣条右键"自己的"蜘蛛侠 → 消耗 1 个，恢复 12 点血量（满血时不消耗）。

### 招募行为（像狗一样）
- `FollowOwnerGoal`：寻路跟随主人，太远会自动传送回身边，主人潜行(蹲下)时原地待命。
- `FleeOwnerGoal`：**血量低于 20%** 时挣脱归属（取消跟随）并逃离玩家，持续约 10 秒，期间无法再被招募。
- 归属/状态写入 NBT，重进游戏保持。

### 蛛丝投射物 `spiderman:web`（建模 + 动作 + 逻辑）
- Geckolib 建模：`geo/entity/web.json`（丝团 core + 6 条放射丝线 strands）。
- 动画：`animations/entity/web.json` —— `fly`（飞行旋转）与 `impact`（命中铺开）。
- 逻辑：蜘蛛侠 `webshoot` 动作时朝前方发射；命中实体施加 10 秒缓慢 I，命中方块粘住消失。

### 刷怪蛋
- `spiderman:spawn_egg` 保留，放出未招募的蜘蛛侠，可直接用辣条招募。

**游戏内流程**：
```
/give @s spiderman:spawn_egg   → 放出蜘蛛侠
/give @s spiderman:latiao      → 拿辣条，蜘蛛侠会顶你
手持辣条右键蜘蛛侠            → 招募（像狗跟随）
受伤后右键自己的蜘蛛侠        → 回血
血低于 20%                    → 自动脱离并逃跑
/spiderman webshoot            → 让附近影子蜘蛛侠发射蛛丝（或用变身后的动作）
```

## 目录结构

```
src/main/java/pvp/spiderman/
├── SpidermanMod.java            # 注册实体/物品/刷怪蛋 + 网络包
├── SpidermanCommands.java       # /spiderman 指令
├── ability/
│   ├── SpiderAbilities.java     # 能力核心 + 每 tick 物理 + 网络响应
│   └── GrappleState.java        # 单个玩家摆荡状态
├── network/
│   ├── ModPackets.java          # SimpleChannel 注册
│   ├── GrapplePacket.java / SuperJumpPacket.java / EmotePacket.java  (C→S)
│   └── AbilityStatePacket.java  (S→C)
├── entity/
│   ├── SpiderManEntity.java     # 实体 + AI + 动画状态机 + 影子实体
│   ├── SpiderManModel.java      # GeoModel 资源路径
│   └── goal/
│       ├── BellyBashGoal.java   # 肚子撞人冲锋
│       └── FunnyEmoteGoal.java  # 闲时滑稽表演
├── client/
│   ├── KeyBindings.java         # Z/X/C 三技能 + R 超级跳（空中最多 2 下）
│   ├── ClientAbilityState.java  # 客户端变身状态缓存
│   ├── ClientCooldowns.java     # 技能冷却倒计时缓存
│   ├── AbilityHud.java          # 变身时显示 3 个技能图标与冷却
│   ├── SpiderArmorRenderer.java / SpiderArmorModel.java  # 把 geo 建模套到玩家身上
│   └── SpiderManRenderer.java / ClientSetup.java
├── ability/
│   ├── SkillActions.java        # Z/X/C 服务端入口
│   ├── SkillCooldowns.java      # 5s / 10s / 5min 冷却
│   └── SpiderAbilities.java     # 能力核心 + 每 tick 物理 + 网络响应
├── domain/DomainManager.java    # C 领域屏障 / 辣条 / 免伤 / 直接扣血
├── item/
│   ├── SpiderArmorItem.java     # GeoItem 盔甲
│   ├── SpiderArmorMaterial.java / SpiderArmor.java
│   ├── LatiaoItem.java          # 可食用，吃下获得 3 秒滚木辣条效果
│   ├── LatiaoEffect.java        # 自定义效果
│   └── TransformItem.java       # 变身面具

src/main/resources/assets/spiderman/
├── geo/entity/spiderman.json        # 72 方块 / 7 骨骼（含 parent 层级）
├── animations/entity/spiderman.json # 9 条动画
├── textures/entity/spiderman.png    # 192x32 调色板
└── lang/{zh_cn,en_us}.json
```

## 编译与安装

```bash
# 本机特殊环境（C 盘满）
export JAVA_HOME=D:/workbuddy/jdk-17.0.2
export GRADLE_USER_HOME=D:/workbuddy/gradle-home
./gradlew build --offline          # 产物 build/libs/spiderman-1.0.0.jar
```
把 jar 放入整合包 `mods/`（mods.toml 已声明 geckolib 为 AFTER 依赖）。

游戏内：
1. `/give @s spiderman:spawn_egg` 放出 NPC 蜘蛛侠（会自己战斗、肚子撞人、抽风表演）
2. `/give @s spiderman:transform_item` 右键面具变身
3. 变身后：Z 蛛丝缓慢、X 蛛丝拉取、C 展开领域（各带冷却）；R 超级跳（空中最多 2 下）
4. `/spiderman taunt|victory|angry|confused|webshoot|reset` 指令版动作；再右键面具解除

## 校验状态
- 编译：BUILD SUCCESSFUL（19 class + 全部资源）。
- 动作预览器：`../../spiderman-anim.html`（单文件，内嵌 three.js），9 个动作按钮可切换，已同步含 parent 层级的新 geo.json。

## 已知限制 / 进阶 TODO
1. **第一人称手部**：变身现在是 Geckolib 盔甲渲染整只蜘蛛侠模型，原隐身+影子实体方案已废弃；第一人称手臂由原版玩家模型绘制。
2. **影子实体代发攻击**：玩家攻击仍是原身结算；若要蜘蛛侠模型代发攻击，需拦截 LivingHurtEvent 改来源。
3. **爬墙手感**：目前用 horizontalCollision 判定，特殊方块/斜角可能需微调阈值。
4. **数值平衡**：血量/伤害/速度在 `createAttributes()`，摆荡/跳跃参数在 `SpiderAbilities` 顶部常量，按整合包调整。
5. **资源改动**：改 `../gen.py` 方块定义后重跑 `python tools_export_model.py` 再 `python ../../tools_add_anims.py` 补回 3 条动画。
