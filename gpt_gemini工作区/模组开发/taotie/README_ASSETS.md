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

在 `TaotieVfx.playClient(TaotieNet.VfxS2C msg)` 中已为以下 16 个阶段预留了独立 `effectId`（按本仓库 `docs/VFX_WORKFLOW.md` 制作 AAA Particles `.efkefc` 或 Photon 特效后，直接按 ID 替换即可）：

- `1: AWAKEN` —— 右键不可逆觉醒爆发
- `2: DEVOUR_CHANNEL` —— 按住右键吞噬自制武器的吸力引导
- `3: DEVOUR_COMPLETE` —— 吞噬完成永久强化脉冲
- `4: CLAW_BASIC_HIT` —— 炼狱爪普攻附加魔焰命中
- `5: CLAW_Z_DASH` —— `[Z]` 狱炎裂爪突进交叉爪痕
- `6: CLAW_X_CAST` / `7: CLAW_X_HIT` —— `[X]` 魔爪贯空起手与命中
- `8: CLAW_C_START` / `9: CLAW_C_SLASH` / `10: CLAW_C_SLAM` —— `[C]` 炼狱乱舞四连斩与重爪地裂
- `11: SKILL_V_DEVOUR` —— `[V]` 饕餮噬魂吞噬漩涡牵引
- `12: SKILL_B_MAGMA_START` / `13: SKILL_B_MAGMA_TICK` —— `[B]` 魔躯焚狱开启与周身魔焰
- `14: SKILL_R_DOMAIN_START` / `15: SKILL_R_DOMAIN_TICK` / `16: SKILL_R_DOMAIN_BURST` —— `[R]` 万兵归墟 9m 领域展开、脉冲与坍缩终爆

## 3. 打包与安装命令

美术素材放入后，在本目录执行：

```powershell
.\gradlew.bat build
```

生成的混淆后 JAR 位于 `build/libs/taotie-1.0.0.jar`，复制到整合包 `mods/` 目录，并按需将 `taotie:taotie_morpher` 加入 `config/pvploot/pools/{rare,legendary}.json` 的 `[5. 变身器]` 分组即可。
