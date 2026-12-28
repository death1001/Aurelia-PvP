# PvP 四职业技能树、武器词条与技能结晶系统说明

> **历史版本说明｜2026-12-28 核对**
> 下文保留旧方案供追溯，并非当前验收规范。现行战士、法师、弓箭手、辅助技能树均不提供轻功。旧文中的轻功节点、标签授予和解锁测试不再适用；模组仍识别兼容标签不代表技能树会授予它们。
> 维护时以 `global_packs/required_data/pvp_character_skills/data/pvp_skills/puffish_skills/` 下的 `config.json` 及各职业的 `categories/<职业>/skills.json`、`definitions.json` 为准。装备能力另查 `gpt_gemini工作区/模组开发/qinggong/src/main/java/pvp/`。


> 适用环境：Minecraft `1.20.1` + Forge `47.4.10`  
> 核心依赖：`puffish_skills 0.19.2`、`puffish_attributes 0.8.4`、`pufferfishskillsjs 1.3.0`、`kubejs 2001.6.5`、`globalpacks 19.3.7`、`epic-fight 20.14.17`、`ftb-teams`、`qinggong 1.0.0`  
> 本文档对应当前实例已完成重构的真实文件与代码逻辑，可直接用于团队验收、日常维护与后续扩展。

---

## 一、完整新增 / 修改 / 删除文件路径清单

以下路径均以当前版本根目录 `1.20.1-Forge_47.4.10/` 为基准：

### 1. 全局数据包（`global_packs/required_data/pvp_character_skills/`）

| 状态 | 相对路径 | 说明 |
|---|---|---|
| **修改** | `global_packs/required_data/pvp_character_skills/pack.mcmeta` | 更新数据包描述为四职业技能树与武器分类词条系统（`pack_format: 15`） |
| **修改** | `global_packs/required_data/pvp_character_skills/data/pvp_skills/puffish_skills/config.json` | 将 `categories` 重构为 `["warrior", "mage", "archer", "support"]`（`version: 3`） |
| **删除** | `global_packs/required_data/pvp_character_skills/data/pvp_skills/puffish_skills/categories/character_build/` | 彻底移除旧单棵技能树 `pvp_skills:character_build` 目录及其全部 JSON 配置，消除冲突残留 |
| **新增** | `global_packs/required_data/pvp_character_skills/data/pvp_skills/tags/items/weapons.json` | 武器分类 Item Tag（`#pvp_skills:weapons`） |
| **新增** | `global_packs/required_data/pvp_character_skills/data/pvp_skills/tags/items/staves.json` | 法杖分类 Item Tag（`#pvp_skills:staves`） |
| **新增** | `global_packs/required_data/pvp_character_skills/data/pvp_skills/tags/items/bows.json` | 弓箭分类 Item Tag（`#pvp_skills:bows`） |
| **新增** | `global_packs/required_data/pvp_character_skills/data/pvp_skills/puffish_skills/categories/warrior/{category,definitions,skills,connections}.json` | 【战士】技能树完整配置（共 4 个文件） |
| **新增** | `global_packs/required_data/pvp_character_skills/data/pvp_skills/puffish_skills/categories/mage/{category,definitions,skills,connections}.json` | 【法师】技能树完整配置（共 4 个文件） |
| **新增** | `global_packs/required_data/pvp_character_skills/data/pvp_skills/puffish_skills/categories/archer/{category,definitions,skills,connections}.json` | 【弓箭手】技能树完整配置（共 4 个文件） |
| **新增** | `global_packs/required_data/pvp_character_skills/data/pvp_skills/puffish_skills/categories/support/{category,definitions,skills,connections}.json` | 【辅助】技能树完整配置（共 4 个文件） |

### 2. KubeJS 脚本与资源（`kubejs/`）

| 状态 | 相对路径 | 说明 |
|---|---|---|
| **新增** | `kubejs/startup_scripts/skill_crystal.js` | 注册消耗性技能点道具 `kubejs:skill_point_crystal` |
| **新增** | `kubejs/client_scripts/weapon_category_tooltips.js` | 基于 `ItemEvents.tooltip` + `addAdvancedToAll` 动态读取武器三分类 Tag 并添加词条 |
| **新增** | `kubejs/server_scripts/pvp_classes_and_reset.js` | 四职业互斥锁职、跨职业二次拦截、技能结晶右键消耗、死亡/重生原子重置、登录旧档对账、OP `/resetskills [target]` 指令 |
| **新增** | `kubejs/server_scripts/pvp_weapon_damage.js` | `LivingHurtEvent` 全伤害追踪放大（普攻、Epic Fight、投射物/召唤物、澜刀、圣金重战斧、凝视延时降罚） |
| **新增** | `kubejs/assets/kubejs/textures/item/skill_point_crystal.png` | 自制 `16×16` RGBA 像素风发光结晶贴图 |
| **新增** | `kubejs/assets/kubejs/models/item/skill_point_crystal.json` | `kubejs:skill_point_crystal` 物品模型（`minecraft:item/generated`） |
| **新增** | `kubejs/assets/kubejs/lang/zh_cn.json` | 简体中文本地化（物品名“技能结晶”与 Tooltip 说明） |
| **新增** | `kubejs/assets/kubejs/lang/en_us.json` | 英文本地化（物品名“Skill Crystal”与 Tooltip 说明） |
| **未修改** | `kubejs/startup_scripts/team_protection.js` | **保持字节级未修改，完整保留**（队友伤害拦截与负面药水清理逻辑零改动） |

### 3. 轻功模组（`qinggong`）与交付文档

| 状态 | 相对路径 | 说明 |
|---|---|---|
| **修改** | `gpt_gemini工作区/模组开发/qinggong/src/main/java/pvp/Qinggong.java` | 移除硬编码 `pvp_skills:character_build` 与旧 `/resetskills` 指令；保留 4 个轻功/免摔 Tag 监听 |
| **修改** | `gpt_gemini工作区/模组开发/qinggong/build.gradle` | 修正 `compileOnly` 依赖路径为 `../../../mods` |
| **修改** | `gpt_gemini工作区/模组开发/qinggong/build-install.ps1` | 修正产物部署路径为 `../../../mods/` |
| **更新** | `mods/qinggong-1.0.0.jar` | 离线 Gradle 重新编译并替换后的模组 JAR |
| **新增** | `gpt_gemini工作区/PvP四职业技能树与武器词条系统说明.md` | 本文档 |

---

## 二、四职业技能树与武器分类系统总览

### 1. 四职业技能树结构与节点明细

所有 4 棵职业树均统一配置了以下基础规则：
- `unlocked_by_default: true`：无职业预览态下 4 棵树全部可见、可浏览全部节点与说明；
- `starting_points: 1`：初始与每次重生/重置后，每棵树仅有 `1` 点初始转职点；
- `erase_on_death: true`：死亡自动清零基础数据（配合服务端原子重置逻辑兜底）。

| 职业分类 ID | 中文名 | 职业身份 Tag | 根节点（消耗 1 点） | 总节点数 |
|---|---|---|---|---|
| `pvp_skills:warrior` | 战士 | `pvp_class_warrior` | `root_warrior` | 9（1 根 + 8 分支） |
| `pvp_skills:mage` | 法师 | `pvp_class_mage` | `root_mage` | 8（1 根 + 7 分支） |
| `pvp_skills:archer` | 弓箭手 | `pvp_class_archer` | `root_archer` | 9（1 根 + 8 分支） |
| `pvp_skills:support` | 辅助 | `pvp_class_support` | `root_support` | 8（1 根 + 7 分支） |

#### （1）战士 `pvp_skills:warrior`
- **根节点**：`root_warrior`（转职：战士，坐标 `(0, 0)`，消耗 `1`，奖励 `pvp_class_warrior`）
- **左侧分支 — 武器全伤害链**（累计【分类：武器】全伤害 **+45%**）：
  - `warrior_dmg_1`（兵刃精通 I，`(-72, 0)`，消耗 `1`）：Tag `pvp_dmg_weapons_10_t1`（+10%）
  - `warrior_dmg_2`（兵刃精通 II，`(-144, 0)`，消耗 `2`）：Tag `pvp_dmg_weapons_15_t2`（+15%）
  - `warrior_dmg_3`（兵刃精通 III，`(-216, 0)`，消耗 `2`）：Tag `pvp_dmg_weapons_20_t3`（+20%）
- **右侧分支 — 生存续航链**：
  - `warrior_hp_1`（战意体魄，`(72, 0)`，消耗 `1`）：`minecraft:generic.max_health` +8.0（`addition`）
  - `warrior_res_1`（铁壁护体，`(144, 0)`，消耗 `2`）：`puffish_attributes:resistance` +0.08（`addition`）
  - `warrior_lifesteal`（嗜血狂战，`(216, 0)`，消耗 `2`）：`puffish_attributes:life_steal` +0.06（`addition`）
- **上方分支 — 轻功机动链**：
  - `warrior_qinggong_1`（轻功·疾风突进，`(0, -72)`，消耗 `1`）：Tag `pvp_parabolic_jump`
  - `warrior_qinggong_plus`（轻功·超距喷射，`(0, -144)`，消耗 `2`）：Tag `pvp_parabolic_jump_plus`

#### （2）法师 `pvp_skills:mage`
- **根节点**：`root_mage`（转职：法师，坐标 `(0, 0)`，消耗 `1`，奖励 `pvp_class_mage`）
- **左侧分支 — 法杖全伤害链**（累计【分类：法杖】全伤害 **+45%**）：
  - `mage_dmg_1`（法杖共鸣 I，`(-72, 0)`，消耗 `1`）：Tag `pvp_dmg_staves_10_t1`（+10%）
  - `mage_dmg_2`（法杖共鸣 II，`(-144, 0)`，消耗 `2`）：Tag `pvp_dmg_staves_15_t2`（+15%）
  - `mage_dmg_3`（法杖共鸣 III，`(-216, 0)`，消耗 `2`）：Tag `pvp_dmg_staves_20_t3`（+20%）
- **右侧分支 — 法抗生存链**：
  - `mage_mres_1`（奥术屏障，`(72, 0)`，消耗 `1`）：`puffish_attributes:magic_resistance` +0.12（`addition`）
  - `mage_hp_1`（秘法生机，`(144, 0)`，消耗 `2`）：`minecraft:generic.max_health` +6.0（`addition`）
- **上方分支 — 机动拉扯链**：
  - `mage_speed_1`（灵动步法，`(0, -72)`，消耗 `1`）：`minecraft:generic.movement_speed` +0.10（`multiply_base`）
  - `mage_qinggong_1`（轻功·御风闪避，`(0, -144)`，消耗 `1`）：Tag `pvp_parabolic_jump`

#### （3）弓箭手 `pvp_skills:archer`
- **根节点**：`root_archer`（转职：弓箭手，坐标 `(0, 0)`，消耗 `1`，奖励 `pvp_class_archer`）
- **左侧分支 — 弓箭全伤害链**（累计【分类：弓箭】全伤害 **+45%**）：
  - `archer_dmg_1`（穿云箭术 I，`(-72, 0)`，消耗 `1`）：Tag `pvp_dmg_bows_10_t1`（+10%）
  - `archer_dmg_2`（穿云箭术 II，`(-144, 0)`，消耗 `2`）：Tag `pvp_dmg_bows_15_t2`（+15%）
  - `archer_dmg_3`（穿云箭术 III，`(-216, 0)`，消耗 `2`）：Tag `pvp_dmg_bows_20_t3`（+20%）
- **右侧分支 — 箭速与疾跑链**：
  - `archer_vel_1`（疾风弦音，`(72, 0)`，消耗 `1`）：`puffish_attributes:bow_projectile_speed` +0.15（`multiply_base`）
  - `archer_speed_1`（林间游侠，`(144, 0)`，消耗 `1`）：`minecraft:generic.movement_speed` +0.12（`multiply_base`）
  - `archer_sprint_1`（极速追猎，`(216, 0)`，消耗 `2`）：`puffish_attributes:sprinting_speed` +0.15（`multiply_base`）
- **上方分支 — 三段踏空轻功链**：
  - `archer_qinggong_1`（轻功·逐风跃，`(0, -72)`，消耗 `1`）：Tag `pvp_parabolic_jump`
  - `archer_qinggong_triple`（轻功·三段踏空，`(0, -144)`，消耗 `2`）：Tag `pvp_triple_jump`

#### （4）辅助 `pvp_skills:support`
- **根节点**：`root_support`（转职：辅助，坐标 `(0, 0)`，消耗 `1`，奖励 `pvp_class_support`）
- **左侧分支 — 高生命与免摔链**：
  - `support_hp_1`（庇护生机 I，`(-72, 0)`，消耗 `1`）：`minecraft:generic.max_health` +10.0（`addition`）
  - `support_hp_2`（庇护生机 II，`(-144, 0)`，消耗 `2`）：`minecraft:generic.max_health` +10.0（`addition`）
  - `support_nofall`（轻身免摔，`(-216, 0)`，消耗 `1`）：`puffish_attributes:fall_reduction` +1.0（`addition`） + Tag `pvp_no_fall_damage`
- **右侧分支 — 支援机动与回复骨架**：
  - `support_speed_1`（支援步伐，`(72, 0)`，消耗 `1`）：`minecraft:generic.movement_speed` +0.10（`multiply_base`）
  - `support_regen_1`（持续愈合，`(144, 0)`，消耗 `2`）：`puffish_attributes:natural_regeneration` +0.20（`multiply_base`）
  - `support_res_1`（坚实守护，`(216, 0)`，消耗 `2`）：`puffish_attributes:resistance` +0.08（`addition`）
- **上方分支 — 轻功支援**：
  - `support_qinggong_1`（轻功·踏风支援，`(0, -72)`，消耗 `1`）：Tag `pvp_parabolic_jump`

---

### 2. 互斥锁职与防跨职业机制（`pvp_classes_and_reset.js`）

1. **未选职业阶段**：4 棵职业树均为已解锁预览状态，各含 `1` 点初始点数。若玩家绕过根节点尝试解锁非根节点，服务端立即回滚锁定并提示先解锁职业根节点。
2. **首次选职即锁定**：玩家在任意职业树点亮根节点（消耗 `1` 点）后，服务端 `PufferfishSkillsEvents.skillUnlock` 立即执行：
   - 强制赋予唯一职业 Tag（如 `pvp_class_warrior`）；
   - 将其余 3 棵职业树的所有点数来源（`puffish_skills:starting`、`commands`、`experience`、`exchange`、`legacy` 等）全部清零；
   - 重置其余 3 棵树并调用 `PufferfishSkills.lockCategory` 锁定隐藏；
   - 聊天栏提示 `§a转职成功！你已成为【<职业名>】，其余职业技能树已锁定。`。
3. **二次校验拦截**：已持有某职业 Tag 的玩家若通过任何方式触发其他职业树的节点解锁，服务端立即 `lockSkill` + `resetSkills` + 清零点数 + `lockCategory`，并保留原职业树与原职业 Tag，防止跨职业白嫖。
4. **旧存档登录对账**：`PlayerEvents.loggedIn` 会对旧存档上线玩家做状态核对——无职业者自动清理旧版 `character_build` 遗留的 `pvp_dmg_*` 与轻功 Tag 并补齐 4 树预览及 1 点转职点；已选职业者自动维持其余 3 树锁定态。

---

### 3. 武器三分类词条与全伤害追踪放大机制（`weapon_category_tooltips.js` + `pvp_weapon_damage.js`）

#### （1）三分类 Tag 与当前已纳入物品
- `#pvp_skills:weapons` → 客户端词条 `§6【分类：武器】`
  - `swordmagic:lan_dao`（澜刀）
  - `alexweapon:alex_axe`（亚历克斯·圣金重战斧）
  - 原版木/石/铁/金/钻石/下界合金剑与斧、`minecraft:trident`（三叉戟）
- `#pvp_skills:staves` → 客户端词条 `§d【分类：法杖】`
  - `thegaze:gaze_staff`（凝视）
- `#pvp_skills:bows` → 客户端词条 `§a【分类：弓箭】`
  - `minecraft:bow`（弓）、`minecraft:crossbow`（弩）
- **显式排除工具类**：`magicbroom:magic_broom` 不加入任何 Tag，且在 `pvp_weapon_damage.js` 中显式排除，既不显示武器分类词条，也不触发任何职业增伤。

#### （2）服务端 `LivingHurtEvent` 三路径全伤害解析（防切武器漏洞）
伤害按 `finalAmount = event.amount * (1 + totalBonusPct / 100)` 进行最终倍率放大，匹配所有 `^pvp_dmg_(weapons|staves|bows)_(\d+)(?:_[a-z0-9_]+)?$` 标签求和（并在 `skillUnlock`/`skillLock`/`loggedIn`/`respawned`/`/resetskills` 时自动失效缓存、下次命中懒重算）：

1. **路径 1 — 凝视（`thegaze:gaze_staff`）2 秒延时巨眼降罚**：
   - `LivingEntityUseItemEvent$Finish`（限定主手 `MAIN_HAND` 施法）在蓄力结束瞬间记录施法者、维度、位置与 `dueTick = gameTime + 40`（2.0 秒）；
   - `MobEffectEvent$Added` 只读监听降罚前施加的 `BLINDNESS` / `DARKNESS` 效果源，建立 2 tick 短效目标关联；
   - `LivingHurtEvent` 严格通过本路径识别 `entity == null && directEntity == null && msgId == 'magic' && |amount - 28.0| < 0.05`，精准回溯施法者并按 `'staves'` 增幅。
2. **路径 2 — 投射物与召唤物（弓箭、弩箭、三叉戟、具 `getOwner()` 实体）**：
   - `EntityEvents.spawned` 在实体生成瞬间读取发射者的使用中物品或主/副手武器分类，将 `pvp_weapon_cat` 与 `pvp_shooter_uuid` 写入实体 `persistentData`；
   - 命中时优先读取发射瞬间固化的标签，**杜绝射箭后切武器逃避检测或跨职业白嫖**。
3. **路径 3 — 玩家直接攻击、Epic Fight 连招与武器技能窗口兜底**：
   - 若伤害源为 `EpicFightDamageSource`，直接读取 `source.getUsedItem()` 判断武器分类；
   - 否则（`!isEpicFight`）优先检测 `swordmagic:lan_dao`（`ForgeData.PlayerPersisted.swordmagic` 中的澜刀技能活跃窗口：`dash_slash` 75t、`slot_2` 36t、`slot_3` 115t）与 `alexweapon:alex_axe`（2 tick 协同斩击窗口），命中即归类为 `'weapons'`，**优先于非 `weapons` 主手物品判断**（从而防止释放剑域/重斧技能后切至 `staves`/`bows` 武器白嫖跨职业增伤，同时确保 `magicbroom:magic_broom` 仍被排除）；
   - 若未处于上述武器技能活跃窗口，再按主手物品 Tag 判定武器分类（持 `alexweapon:alex_axe` 命中时同步刷新 2 tick 协同斩击窗口）；`thegaze:gaze_staff` 不产生近战 `playerAttack` 伤害，仅由路径 1 专门追踪。
4. **队友保护严格兼容**：
   - `team_protection.js` 在 `LivingAttackEvent`（先于 `LivingHurtEvent`）取消队友间攻击，并在 `MobEffectEvent$Added` 自动清除队友施加的 `HARMFUL` 效果；
   - `pvp_weapon_damage.js` 在 `LivingHurtEvent` 跳过 `event.isCanceled()` 的伤害，且 `MobEffectEvent$Added` 仅作只读追踪，绝不干扰或恢复队友伤害与负面效果。

---

### 4. 消耗性技能结晶（`kubejs:skill_point_crystal`）与死亡清零 / OP 重置

- **物品属性**：中文名 `技能结晶`，英文名 `Skill Crystal`，最大堆叠 `64`，稀有度 `rare`（青色），带附魔光效与说明行 `§b右键消耗：为当前职业 +1 技能点（需先选择职业）`。
- **右键防浪费**：
  - 未选择职业时：**不消耗物品**，播放拒绝音效并提示 `§c你尚未选择职业！请先按 K 键选择一个职业后再使用技能结晶。`；
  - 已选择职业时：非创造模式消耗 `1` 个结晶，为当前唯一已选职业增加 `1` 点技能点（`puffish_skills:commands`），播放经验球+紫水晶音效并生成 `minecraft:enchant` 粒子，聊天栏提示当前剩余技能点数。
- **死亡清零与重生**：
  - `EntityEvents.death` 在玩家死亡瞬间清除全部 `pvp_class_*`、`pvp_dmg_*`、`pvp_skill_*` 及 4 个轻功 Tag 并清空伤害缓存与延迟技能追踪状态；
  - `PlayerEvents.respawned` 在 `!event.keepData`（即排除穿过末地返回传送门）时执行原子重置 `resetPlayerToUnclassed`，擦除全部 4 棵树已学技能与所有点数来源（包含通过技能结晶获得的全部未用点数），重新开放 4 棵树预览并恢复每棵树 `1` 点初始转职点。
- **OP 专用 `/resetskills [玩家]`**：
  - 原 `qinggong` 模组中的旧 `/resetskills` 已彻底移除；现由 KubeJS 注册并限定 `hasPermission(2)`（OP 权限等级 ≥ 2）可执行；
  - 支持 `/resetskills`（重置自己）与 `/resetskills <玩家>`（重置指定在线玩家）恢复无职业 + 1 点选职点初始态。

---

## 三、游戏内 6 步验收流程

> 建议准备两名处于同一 FTB Teams 队伍的测试玩家（或一名测试号 + 一名队友 + 一名靶子生物/敌对玩家），先按正常流程开启游戏并进入测试存档。

### 第 1 步：预览与初始选职
1. 以无职业新玩家（或刚被重置的状态）按 **`K`** 键打开技能树界面。
2. **预期结果**：
   - 左侧/顶部标签页完整显示 **战士 / 法师 / 弓箭手 / 辅助** 4 棵职业技能树；
   - 4 棵树均可自由切换浏览所有节点文本，且每棵树可用技能点均为 **`1`**；
   - 尝试直接点击非根节点不会成功解锁（若意外触发服务端会立即回滚并提示先点根节点）；
   - 点击任意一棵树的根节点（例如战士 `root_warrior`），成功消耗这 `1` 点。

### 第 2 步：互斥锁职与防跨职业校验
1. 承接第 1 步点击转职根节点后，观察聊天栏与技能树界面。
2. **预期结果**：
   - 聊天栏提示：`§a转职成功！你已成为【战士】，其余职业技能树已锁定。`；
   - 当前所选职业树剩余点数变为 `0`；
   - 其余 3 棵职业树立即从可点界面中锁定隐藏（且后台可用点数被清零）；
   - 若使用管理员指令尝试强行解锁其他职业树节点，服务端会立即拦截回滚、保持原职业锁定状态并提示 `§c你已转职为【...】，禁止跨职业解锁其他技能树！`。

### 第 3 步：武器词条与全伤害放大验证
1. 获取并打开背包查看以下物品 Tooltip：
   - `swordmagic:lan_dao`（澜刀）、`alexweapon:alex_axe`（圣金重战斧）、原版剑/斧/三叉戟 → 显示 **`§6【分类：武器】`**；
   - `thegaze:gaze_staff`（凝视） → 显示 **`§d【分类：法杖】`**；
   - `minecraft:bow`（弓）、`minecraft:crossbow`（弩） → 显示 **`§a【分类：弓箭】`**；
   - `magicbroom:magic_broom`（魔法扫帚） → **不显示任何分类词条**。
2. 分别测试各职业 +45% 满增伤链（可先用技能结晶点满对应 3 级增伤节点）的实战伤害：
   - **战士（武器 +45%）**：
     - 持 `swordmagic:lan_dao` 打出原版普攻、Epic Fight 连招、剑气与剑域，伤害均放大至 `1.45×`；在释放剑气/剑域后立刻将主手切换为空手或扫帚，持续命中的剑气/剑域仍保持 `1.45×` 增伤。
     - 持 `alexweapon:alex_axe` 释放技能震荡波、突进砸地与协同英灵斩击，伤害均放大至 `1.45×`。
   - **法师（法杖 +45%）**：
     - 持 `thegaze:gaze_staff` 长按右键完成 30 tick 施法，等待 2 秒（40 tick）后巨眼降罚命中目标（即使等待期间切换为空手或扫帚），原 `28.0` 点魔法伤害应被放大至 **`40.6`** 左右（`28 × 1.45`）。
   - **弓箭手（弓箭 +45%）**：
     - 用弓或弩射出箭矢后，在箭矢飞行途中立刻切换主手为近战武器或扫帚，箭矢命中目标时仍按发射瞬间记录的 `bows` 分类享受 `1.45×` 放大（反之，战士持弓射箭后切剑也不会获得武器增伤）。
   - **扫帚不触发 & 队友保护兼容**：
     - 直接用 `magicbroom:magic_broom` 攻击目标，无任何技能树增伤；
     - 在同 FTB Teams 队友之间使用普攻、澜刀剑域与凝视降罚，伤害与负面效果仍被 `team_protection.js` 正常拦截。

### 第 4 步：技能结晶加点与防浪费验证
1. 执行 `/give @s kubejs:skill_point_crystal 10`，检查背包物品贴图（16×16 发光青紫色结晶）、中文名称“技能结晶”与 Tooltip 说明。
2. **未选职业测试**（先重置为无职业态）：手持 `kubejs:skill_point_crystal` 右键点击。
   - **预期结果**：物品数量**不减少**，播放拒绝音效并提示 `§c你尚未选择职业！请先按 K 键选择一个职业后再使用技能结晶。`。
3. **已选职业测试**（先按 K 选职）：手持 `kubejs:skill_point_crystal` 右键点击（生存模式）。
   - **预期结果**：消耗 `1` 个结晶，播放经验球+紫水晶音效与附魔粒子，聊天栏提示增加 1 点技能点及当前剩余点数；按 `K` 可消耗点数逐级点亮伤害、属性与轻功分支节点，并即时生效。

### 第 5 步：死亡清零与重新选职验证
1. 在已选职业、已点亮若干技能节点且包内/技能树内仍有剩余未使用技能点数的状态下，让角色死亡并点击重生。
2. **预期结果**：
   - 聊天栏提示：`§e你已死亡，职业与全部技能点已清零重置。请按 K 键重新选择职业！`；
   - 按 `K` 打开界面：全部已学技能、职业身份、先前用技能结晶换取的所有剩余点数均已彻底清零作废，4 棵职业树重新开放预览且各恢复为 `1` 点初始选职点；
   - 轻功、额外血量、武器增伤等效果全部失效，可重新任选新职业（例如从战士改选法师）。
3. **补充边界确认**：已选职业状态下穿过末地返回主世界传送门（`keepData = true`），不会误触发技能清零。

### 第 6 步：OP `/resetskills [玩家]` 权限与功能验证
1. **非 OP 玩家权限验证**：将测试玩家降为普通玩家（`/deop <玩家>`），尝试输入 `/resetskills`。
   - **预期结果**：指令提示无权限/不可用，普通玩家无法通过指令洗点或重置他人。
2. **OP 执行验证**：恢复 OP（`/op <玩家>`，权限等级 ≥ 2），分别测试 `/resetskills` 与 `/resetskills <目标玩家名>`。
   - **预期结果**：目标玩家立即被重置为无职业初始态（4 棵树预览 + 各 `1` 点初始点），全标签与缓存清零，且服务器日志无任何旧 `pvp_skills:character_build` 报错。

---

## 四、后续扩展速查指南

### 1. 如何新增任意武器模组到三分类（无需修改脚本）

只需编辑对应分类的 Item Tag JSON 文件，并在游戏内执行 **`/reload`**，客户端分类词条与服务端全伤害放大即刻自动生效：

| 分类 | Tag 名称 | 文件路径 | 客户端词条 |
|---|---|---|---|
| 武器 | `#pvp_skills:weapons` | `global_packs/required_data/pvp_character_skills/data/pvp_skills/tags/items/weapons.json` | `§6【分类：武器】` |
| 法杖 | `#pvp_skills:staves` | `global_packs/required_data/pvp_character_skills/data/pvp_skills/tags/items/staves.json` | `§d【分类：法杖】` |
| 弓箭 | `#pvp_skills:bows` | `global_packs/required_data/pvp_character_skills/data/pvp_skills/tags/items/bows.json` | `§a【分类：弓箭】` |

**修改示例（例如向法杖分类新增 `examplemod:arcane_wand`）**：
```json
{
  "replace": false,
  "values": [
    "thegaze:gaze_staff",
    "examplemod:arcane_wand"
  ]
}
```
> **注意**：
> 1. 工具类物品不要加入以上 3 个 Tag 文件；
> 2. 所有普通近战攻击、Epic Fight 连招、标准投射物（箭矢/法球/飞刀）及带 `getOwner()` 的召唤物，加入 Tag 后即可**免改脚本直接生效**；仅当未来引入像 `thegaze:gaze_staff` 那样“伤害源完全无攻击者实体（`entity == null`）”的特殊延时魔法时，才需在 `kubejs/server_scripts/pvp_weapon_damage.js` 中为其补充施法者追踪规则。

---

### 2. 如何在 4 棵职业技能树中扩展新技能节点

每个职业目录（`warrior` / `mage` / `archer` / `support`）下均由 `definitions.json`（节点定义）、`skills.json`（节点坐标）、`connections.json`（连线关系）三份文件组成，修改后执行 **`/reload`** 生效。

#### （1）武器伤害加成 Tag 命名规范（重要）
服务端按正则 `^pvp_dmg_(weapons|staves|bows)_(\d+)(?:_[a-z0-9_]+)?$` 扫描玩家标签并求和。扩展新伤害节点时：
- **必须保证每个节点的 Tag 全局唯一**（推荐加上节点后缀，如 `_t4`、`_crit` 等），防止不同节点共享同一 Tag 导致锁定/重置互扰；
- **格式**：`pvp_dmg_<分类>_<整数百分比>_<唯一后缀>`
  - 示例：`pvp_dmg_weapons_25_t4`（武器伤害 +25%）、`pvp_dmg_staves_12_burst`（法杖伤害 +12%）、`pvp_dmg_bows_18_sniper`（弓箭伤害 +18%）。

#### （2）三件套 JSON 扩展模板（以向 `warrior` 添加第 4 级武器增伤节点为例）

1. **`definitions.json` 新增节点定义**：
```json
  "warrior_dmg_4": {
    "title": "兵刃精通 IV",
    "description": "所有【分类：武器】造成的全伤害额外 +25%。",
    "icon": {
      "type": "item",
      "data": { "item": "minecraft:netherite_sword" }
    },
    "cost": 3,
    "rewards": [
      {
        "type": "puffish_skills:tag",
        "data": { "tag": "pvp_dmg_weapons_25_t4" }
      }
    ]
  }
```

2. **`skills.json` 新增节点坐标**（间隔建议 `72` 像素，避免图标重叠）：
```json
  "warrior_dmg_4": {
    "definition": "warrior_dmg_4",
    "x": -288,
    "y": 0,
    "root": false
  }
```

3. **`connections.json` 新增前置连线**：
```json
      ["warrior_dmg_3", "warrior_dmg_4"]
```

> 若新节点同时需要属性加成，可在 `rewards` 数组中继续追加 `"type": "puffish_skills:attribute"` 条目（参考 `support_nofall` 的写法）。

#### （3）常用已核实属性 ID 速查（`puffish_attributes` & 原版）

| 属性 ID | 作用说明 | 常用 `operation` | 数值示例 |
|---|---|---|---|
| `minecraft:generic.max_health` | 最大生命值（2 点 = 1 颗心） | `addition` | `8.0` |
| `minecraft:generic.movement_speed` | 基础移动速度 | `multiply_base` | `0.10`（+10%） |
| `minecraft:generic.attack_speed` | 攻击速度 | `multiply_base` | `0.10` |
| `minecraft:generic.armor` | 护甲值 | `addition` | `4.0` |
| `puffish_attributes:resistance` | 全伤害减免 | `addition` | `0.08`（+8%） |
| `puffish_attributes:magic_resistance` | 魔法伤害减免 | `addition` | `0.12`（+12%） |
| `puffish_attributes:fall_reduction` | 摔落伤害减免（`1.0` = 全免） | `addition` | `1.0` |
| `puffish_attributes:life_steal` | 攻击生命偷取比例 | `addition` | `0.06`（6%） |
| `puffish_attributes:sprinting_speed` | 疾跑速度加成 | `multiply_base` | `0.15`（+15%） |
| `puffish_attributes:jump` | 跳跃高度/力度 | `multiply_base` | `0.15` |
| `puffish_attributes:bow_projectile_speed` | 弓箭投射物初速 | `multiply_base` | `0.15`（+15%） |
| `puffish_attributes:crossbow_projectile_speed` | 弩箭投射物初速 | `multiply_base` | `0.15` |
| `puffish_attributes:healing` | 受到的治疗效果提升 | `multiply_base` | `0.15` |
| `puffish_attributes:natural_regeneration` | 自然生命恢复效率 | `multiply_base` | `0.20`（+20%） |

#### （4）轻功模组（`qinggong 1.0.0`）Tag 速查

| Tag 名称 | 效果说明 |
|---|---|
| `pvp_parabolic_jump` | 解锁滞空按空格沿面朝方向抛物线突进（基础二段跳） |
| `pvp_parabolic_jump_plus` | 强化抛物线突进水平速度与升力（需先持有 `pvp_parabolic_jump`） |
| `pvp_triple_jump` | 每次滞空可释放 2 次抛物线突进，总计三段跳（需先持有 `pvp_parabolic_jump`） |
| `pvp_no_fall_damage` | 完全免除摔落伤害（取消 `LivingFallEvent` 与 `IS_FALL` 伤害） |
