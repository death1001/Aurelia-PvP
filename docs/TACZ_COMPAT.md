# 永恒枪械工坊（TaCZ）兼容与接入说明

> 目标环境：**Minecraft 1.20.1 / Forge 47.4.10**（Aurelia-PvP）

---

## 一、新增模组与版本锁定

| 模组 | 文件名 | 来源 / 说明 |
|---|---|---|
| `[TaCZ] Timeless and Classics Zero` | `mods/tacz-forge-1.20.1-1.2.0-hotfix2.jar` | Modrinth (`SzzJttH8`) `1.2.0-hotfix2`，内置默认枪包 |
| `Epic Fight × TacZ First-Person Compat` | `mods/epictaczcompat_1.20.1_1201-0.6.0.jar` | GitHub `Ardelhite/epic-tacz` `v1201-0.6.0`，专用于 MC 1.20.1 + Epic Fight `20.14.17` + PlayerAnimator `1.0.2-rc1+1.20` |

> 已通过 `javap` 字节码校验：`epictaczcompat` 引用的 `IGun`、`IAnimationItem`、`InnerThirdPersonManager.setRotationAnglesHead`、`LocalPlayerPatch` 等签名与 `tacz 1.2.0-hotfix2` 及当前 `epic-fight-20.14.17` 完全一致。

---

## 二、核心配置调整

### 1. 史诗格斗（Epic Fight）联动
- [config/epicfight-client.toml](file:///d:/我的世界/PCL.Snapshot%202.10.8/PCL/.minecraft/versions/1.20.1-Forge_47.4.10/config/epicfight-client.toml)：
  - `mining_preferred_items = ["tacz:modern_kinetic_gun"]`，手持枪械时自动切回原版模式，配合 `epictaczcompat` 保留第一/第三人称持枪、换弹与检视动画。

### 2. 地图防破坏与友军穿透
- [config/tacz-common.toml](file:///d:/我的世界/PCL.Snapshot%202.10.8/PCL/.minecraft/versions/1.20.1-Forge_47.4.10/config/tacz-common.toml)：
  - `ExplosiveAmmoDestroysBlock = false`（禁止爆炸弹药破坏地图方块）
  - `DestroyGlass = false`、`DestroyBlocks = []`、`DestroyBlockHardnessThreshold = 0.0`（禁止子弹打碎玻璃或低硬度方块）
  - `IgniteBlock = false`（禁止弹药引燃方块）
  - `IgnoreTeamFriendlyFire = true`（关闭友伤时子弹直接穿透同记分板队友且不消耗穿透次数）

### 3. PvP 伤害倍率校准
- [defaultconfigs/tacz-server.toml](file:///d:/我的世界/PCL.Snapshot%202.10.8/PCL/.minecraft/versions/1.20.1-Forge_47.4.10/defaultconfigs/tacz-server.toml)（已同步至 `saves/Aurelia/serverconfig/tacz-server.toml` 与 `saves/test/serverconfig/tacz-server.toml`）：
  - `DamageBaseMultiplier = 0.45`（按 Aurelia-PvP 四职业 20～31.5 EHP 曲线压低基础单发伤害，避免全自动步枪瞬秒）
  - `ArmorIgnoreBaseMultiplier = 0.75`
  - `HeadShotBaseMultiplier = 1.0`（保留 TaCZ 原生爆头倍率）

---

## 三、KubeJS PvP 战斗与友伤桥接

1. **队友免伤拦截**（[kubejs/startup_scripts/team_protection.js](file:///d:/我的世界/PCL.Snapshot%202.10.8/PCL/.minecraft/versions/1.20.1-Forge_47.4.10/kubejs/startup_scripts/team_protection.js)）：
   - 监听 `com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre`（含类存在性防呆），复用 `areTeammates(attacker, target)` 在命中瞬间取消同队子弹伤害、爆头与击退。
2. **枪械独立结算**（[kubejs/server_scripts/pvp_weapon_damage.js](file:///d:/我的世界/PCL.Snapshot%202.10.8/PCL/.minecraft/versions/1.20.1-Forge_47.4.10/kubejs/server_scripts/pvp_weapon_damage.js)）：
   - 将 `tacz:bullet` / `EntityKineticBullet` 与 `tacz.*` 伤害类型从 `aureliaOnWeaponHurt` 中短路返回：
     - 不吃 `pvp_skills:weapons` / `staves` / `bows` 分类增伤与减免；
     - 不吃 `playerstats` 通用物理增伤；
     - **屏蔽 RPG 概率暴击**，仅保留 TaCZ 原生爆头判定。
   - 经 `javap` 确认 `EntityKineticBullet` 继承自 `Projectile`（非 `AbstractArrow`），不会误触弓箭手专属被动「定距」。
3. **客户端词条提示**（[kubejs/client_scripts/weapon_category_tooltips.js](file:///d:/我的世界/PCL.Snapshot%202.10.8/PCL/.minecraft/versions/1.20.1-Forge_47.4.10/kubejs/client_scripts/weapon_category_tooltips.js)）：
   - 为 `tacz:modern_kinetic_gun` 添加 `【分类：现代枪械（独立结算）】` 与 `不吃职业武器增伤/RPG暴击，保留原生爆头` 提示。

---

## 四、按键冲突去重（`options.txt`）

为避免与职业技能（`V / B / R`）、武器技能（`Z / X / C`）及 JEI 冲突，已更新 [options.txt](file:///d:/我的世界/PCL.Snapshot%202.10.8/PCL/.minecraft/versions/1.20.1-Forge_47.4.10/options.txt)：

| TaCZ 动作 | 键位 | 原冲突避让 |
|---|---|---|
| 射击 (`key.tacz.shoot.desc`) | 鼠标左键 (`key.mouse.left`) | — |
| 瞄准 (`key.tacz.aim.desc`) | 鼠标右键 (`key.mouse.right`) | — |
| 换弹 (`key.tacz.reload.desc`) | `` ` `` (`key.keyboard.grave.accent`) | 避开 `R`（职业技能 3 / JEI） |
| 开火模式 (`key.tacz.fire_select.desc`) | `H` (`key.keyboard.h`) | 避开 `B`（职业技能 2） |
| 近战 (`key.tacz.melee.desc`) | `Y` (`key.keyboard.y`) | 避开 `V`（职业技能 1 / 观战 / 箭袋） |
| 改装 (`key.tacz.refit.desc`) | `I` (`key.keyboard.i`) | 避开 `Z`（武器技能 1） |
| 检视 (`key.tacz.inspect.desc`) | `O` (`key.keyboard.o`) | 避开 `H` |
| 爬行 (`key.tacz.crawl.desc`) | `,` (`key.keyboard.comma`) | 避开 `Z / C` |
| 缩放 (`key.tacz.zoom.desc`) | `.` (`key.keyboard.period`) | — |
| 卸弹 (`key.tacz.unload.desc`) | `;` (`key.keyboard.semicolon`) | 避开 `Alt + R` |
| 持械互动 (`key.tacz.interact.desc`) | `\` (`key.keyboard.backslash`) | 避开 `U` |

---

## 五、大逃杀战利品池接入（`pvploot`）

枪械均为裸枪，不预装配件；三个档位不再独立掉落配件。普通枪械保留原预装状态，新增的两种单次装填游戏道具按原生状态初始化。特殊转轮机枪直接使用玩家背包中的匹配游戏弹药，没有内置弹匣。

- **绿箱**（[config/pvploot/pools/common.json](file:///d:/我的世界/PCL.Snapshot%202.10.8/PCL/.minecraft/versions/1.20.1-Forge_47.4.10/config/pvploot/pools/common.json)）：25% 刷出 1 把基础手枪/冲锋枪/霰弹枪（`glock_17`、`hk_mp5a5`、`m870`），45% 刷出 1~2 份 `9mm` / `12g` 弹药。
- **紫箱**（[config/pvploot/pools/rare.json](file:///d:/我的世界/PCL.Snapshot%202.10.8/PCL/.minecraft/versions/1.20.1-Forge_47.4.10/config/pvploot/pools/rare.json)）：45% 刷出 1 把突击步枪/精确射手步枪（`ak47`、`m4a1`、`hk416d`、`scar_l`、`sks_tactical`），65% 刷出 1~2 份 `556x45` / `762x39` 弹药。
- **金箱**（[config/pvploot/pools/legendary.json](file:///d:/我的世界/PCL.Snapshot%202.10.8/PCL/.minecraft/versions/1.20.1-Forge_47.4.10/config/pvploot/pools/legendary.json)）：60% 刷出 1 把狙击步枪/重型步枪/轻机枪（`ai_awp`、`m700`、`svd`、`scar_h`、`m249`、`pkm`）以及低权重的 `rpg7`、`m320`、`minigun`。rpg7 与 m320 分别匹配 `rpg_rocket` 与 `40mm`；minigun 使用现有 `308` 补给。80% 刷出 1~2 份游戏弹药。各档概率不变。补给独立抽取，不保证与同箱枪匹配。

---

## 六、验证状态记录

1. **离线校验**：
   - `javap` 字节码校验通过（`epictaczcompat` 与 `tacz 1.2.0-hotfix2` / `epic-fight 20.14.17` 签名一致）。
   - `common.json`、`rare.json`、`legendary.json` 通过 Python `json.load()` 语法校验。
2. **无光影同构实机双画质验收（`Embeddium + Oculus(无光影) + ImmediatelyFast + Particle Core + EntityCulling`）**：
   - 在隔离沙盒 `tools/vfx/.work/tacz_client/` 中分别以 `graphicsMode:1`（高品质）与 `graphicsMode:2`（极佳）启动进入单人世界验证：
     - 第一人称 `M4A1` 持枪模型、手臂、准星渲染正常，未被 Epic Fight 覆盖；
     - 第三人称持枪站姿由 `epictaczcompat` + `PlayerAnimator` 正常还原；
     - 右下角 TaCZ 弹药 HUD（`031 / 0060`、`A` 自动模式）清晰无遮挡、无 `ImmediatelyFast` 批处理花屏；
     - `team_protection.js`、`pvp_weapon_damage.js`、`weapon_category_tooltips.js` 及 `pvploot` 3 个战利品池均 0 报错加载（日志中仅存既有脚本 `epicfight_default_roll.js#13` 的历史过滤类报错，与本次接入无关）。
3. **待多人实机跟进**：
   - 正式多人对局中的实弹射击手感、开镜倍率与大逃杀缩圈 TTK 节奏建议在联机测试局中按需微调 `DamageBaseMultiplier`。
