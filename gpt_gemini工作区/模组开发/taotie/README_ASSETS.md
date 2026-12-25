# 魔武饕餮（taotie）美术 / 建模 / 特效对接清单（供 GPT 制作素材并打包 JAR）

本项目已完成全部逻辑代码（不可逆变身、自制武器按住右键吞噬成长、炼狱爪与 6 大主动技能、防刷 Mixin 与网络同步），位于 `gpt_gemini工作区/模组开发/taotie/`。

## 1. 需要制作并放入的模型与贴图路径

所有资源根目录：`src/main/resources/assets/taotie/`

| 资源类型 | 注册 ID | 目标路径 | 说明 |
|---|---|---|---|
| 变身器物品 | `taotie:taotie_morpher` | `models/item/taotie_morpher.json` + `textures/item/taotie_morpher.png` | 魔武饕餮核心/徽记造型 |
| 自带武器 | `taotie:inferno_claw` | `models/item/inferno_claw.json` + `textures/item/inferno_claw.png` | 炼狱爪（建议 3D 自定义手持拳套/利爪模型） |
| 战甲物品图标 | `taotie:taotie_{helmet,chestplate,leggings,boots}` | `models/item/taotie_*.json` + `textures/item/taotie_*.png` | 4 件绑定战甲物品栏图标 |
| 战甲穿戴模型/贴图 | `TaotieMod.TaotieArmorItem` | `textures/models/armor/taotie_layer_{1,2}.png`（或替换为 GeckoLib 3D 战甲渲染器） | 暗黑魔焰 + 饕餮兽首风格 |
| 剑气波实体渲染 | `taotie:claw_wave` | `TaotieClient.ModBusEvents.registerRenderers` | 当前为 `NoopRenderer`，可替换为 3D 暗红爪气模型渲染器 |

## 2. 特效挂载点（`pvp.taotie.TaotieVfx`）

在 `TaotieClientVfx.playClient(TaotieNet.VfxS2C msg)` 中已为以下阶段预留了独立 `effectId`（按本仓库 `docs/VFX_WORKFLOW.md` 制作 AAA Particles `.efkefc` 或 Photon 特效后，直接按 ID 替换即可）：

- `1: AWAKEN` —— 右键不可逆觉醒爆发
- `2: DEVOUR_CHANNEL` —— 按住右键吞噬自制武器的吸力引导
- `3: DEVOUR_COMPLETE` —— 吞噬完成永久强化脉冲
- `4: CLAW_BASIC_HIT` —— 炼狱爪普攻附加魔焰命中
- `5: CLAW_Z_DASH` —— `[Z]` 狱炎裂爪突进交叉爪痕
- `6: CLAW_X_CAST` / `7: CLAW_X_HIT` —— `[X]` 魔爪贯空起手与命中
- `8: CLAW_C_START` / `9: CLAW_C_SLASH` / `10: CLAW_C_SLAM` —— `[C]` 炼狱乱舞四连斩与重爪地裂
- `11: SKILL_V_DEVOUR` —— `[V]` 饕餮噬魂吞噬漩涡牵引
- 12–16 是旧版保留号；不要将旧美术绑定到新技能。两端同时升级到 taotie 网络协议 2。
- `17: SKILL_B_ECHO`：原点角色皮肤及甲片的短时站姿/步态剪影；方向字段为施放前 yaw、pitch，extra 为施法者实体 ID。运行时无实体无物品；原点可加暗紫拖影，勿遮蔽轮廓。
- `18: SKILL_B_ARRIVE`：目标背后的落脚裂缝与收束光，不要复用开盾动画。
- `19: SKILL_R_SIPHON`：每项成功移除的增益一条从原持有者到施法者的粒子轨迹；方向为位移向量，不是单位向量。
- `20: SKILL_R_ABSORB`：施法者一次红紫收束；extra 是本次势能 1–6；不是地面伤害领域。

### 已实装 3D 战甲与技能 HUD 图标（焚纹兽铠 · Cinder Liturgy）
- **GeckoLib 3D 战甲渲染**（`TaotieArmorRenderer` / `TaotieArmorModel`）：
  - `geo/armor/cinder_liturgy.geo.json` + `textures/entity/armor/cinder_liturgy.png` + `animations/armor/cinder_liturgy.animation.json`
- **原版兼容层与 B 残影兜底贴图**：
  - `textures/models/armor/taotie_layer_1.png`、`taotie_layer_2.png`（同时供 `ShadowEchoClient` 渲染噬影残影）
- **四件绑定战甲物品图标**：
  - `textures/item/taotie_{helmet,chestplate,leggings,boots}.png`
- **炼狱爪 3D 武器模型与 Epic Fight 适配**：
  - `models/item/inferno_claw.json`（148 部件加长版 3D 手持模型）+ `textures/item/inferno_claw.png`
  - `item_skins/inferno_claw.json`（Epic Fight 原生拳套手持渲染 `alwaysInHand=true`）
  - `data/taotie/capabilities/weapons/inferno_claw.json`（Epic Fight `epicfight:fist` 拳套动作配置，`impact=0.7`）
- **六技能 HUD 图标**：
  - 炼狱爪武器技（`TaotieClient.renderHud`）：`rending_dash.png`（Z）、`claw_waves.png`（X）、`inferno_flurry.png`（C）
  - 职业覆盖技（`TaotieSkills.sync`）：`soul_devour.png`（V 饕餮噬魂）、`shadow_step.png`（B 噬影·夺步）、`heavenly_hunger.png`（R 天饥·夺势）
  - `magma_body.png` / `abyss_domain.png` 保留在 `textures/gui/skills/` 归档备用。详见 [规则和验收](SKILL_BR.md)。

## 3. 打包与安装命令

美术素材放入后，在本目录执行：

```powershell
.\gradlew.bat build
```

生成的混淆后 JAR 位于 `build/libs/taotie-1.1.0.jar`，客户端和服务端均用此文件替换原 1.0.0（`mods/` 不可并存两份饕餮），并按需将 `taotie:taotie_morpher` 加入 `config/pvploot/pools/{rare,legendary}.json` 的 `[5. 变身器]` 分组即可。
