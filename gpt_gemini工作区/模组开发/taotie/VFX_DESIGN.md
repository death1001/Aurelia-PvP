# 魔武饕餮 · 焚纹兽铠 & 炼狱爪｜技能美术特效设计表（VFX Workflow 2.0）

> [!NOTE]
> - **适用版本**：Minecraft 1.20.1 / Forge 47.4.10 · `taotie` 分支 `dot/taotie-shadow-gluttony`（`a668092`）
> - **验收基准**：严格以 **无光影环境** 为唯一基准（不依赖光影/泛光插件；所有色彩靠自绘亮度梯度与清晰轮廓成立）
> - **工具链锁定**：`AAA Particles 2.2.3` + `Effekseer 1.70e`（`runtime_format 1710`）、`Photon 1.1.17`、`Blender 4.2.9`、`tools/vfx/` 脚手架（`vfx_env.json`）
> - **时间换算基准**：`1 server tick = 50 ms = 3 Effekseer frames (60 FPS)`；所有视觉峰值严格对齐服务端真实伤害/位移判定 tick

---

## 1. 全局视觉语言与美术红线

### 1.1 双色域战斗语义（与焚纹兽铠/六技能绘卷同源）

为避免无光影下“满屏红光糊成白片”盖住「焚纹兽铠」黑曜/朱漆/青铜剪影与加长版 45% 焰晶爪，全套特效拆成两个高辨识度色域：

| 语义体系 | 覆盖技能 | 主色 / 芯色（无光影 RGB 参考） | 辅助色 / 描边 | 核心形态语言 |
| --- | --- | --- | --- | --- |
| **炼狱魔焰系**（近战爆发 / 强压制） | 觉醒、吞噬完成、普攻、**Z 狱炎裂爪**、**C 炼狱乱舞** | 暗红朱漆 `#B81D24` → 炽金焰芯 `#FFB443` | 焦黑炭烟 `#1C1014` + 青铜金边 `#C79A4B` | 锐利交叉爪痕、高速斜切弧刃、青铜云雷纹裂地环 |
| **饕餮深渊系**（吞噬 / 穿透 / 位移 / 夺势） | 吞噬引导、**X 魔爪贯空**、**V 饕餮噬魂**、**B 噬影·夺步**、**R 天饥·夺势** | 深渊暗紫 `#4D1979` → 亮紫晶 `#C45BFF` | 嵌玉青碧魂火 `#4EF2D2` / 暗红血丝 `#D92B4B` | 向心涡流吸卷、三束穿刺紫刃、空间裂隙、跨实体抽离丝带 |

### 1.2 第一人称与无光影硬约束
- **第一人称视野保护**：加长版炼狱爪本身占屏面积偏大，所有施法者原位特效（`AWAKEN`、`Z`、`C`、`V`、`R_ABSORB`）在距眼位 `< 1.4m` 中心区必须**挖空或下压至腰腹高度（`y + 0.7~1.0m`）**，严禁在屏幕中心叠多层大面积 Additive 贴图。
- **核心轮廓优先**：每个 `.efkefc` 严格控制在 **1–2 层核心 3D 网格**（Blender 生成 `.efkmodel`）+ 少量锐利次级火花，不堆厚雾面片。
- **残影零遮挡**：`SKILL_B_ECHO` 原点残影已经使用零实体 `ShadowEchoClient` + 新版 `taotie_layer_1/2.png`，特效只做脚底薄环与稀疏紫烟，**绝不遮蔽皮肤与甲片轮廓**。

---

## 2. 技术路线总览（按工具擅长场景分工）

```mermaid
flowchart LR
    S["服务端 TaotieVfx / Entity"] --> A["AAA Particles + Effekseer 1.70e<br/>(瞬发爪光 / 漩涡 / 地裂 / 爆发)"]
    S --> J["Java 动态几何 / 自定义实体渲染<br/>(X 紫刃波 / B 残影 / R 跨实体连线)"]
    S --> P["Photon 1.1.17 (.fx)<br/>(吞噬引导 / R 6秒势能持续态)"]
    A --> V["vfx_validate.py → vfx_preview.py"]
    P --> V
    V --> G["无光影实机验收 → vfx_benchmark.py"]
    J --> G
```

| 路线 | 覆盖项 | 选择依据（遵循 `VFX_WORKFLOW.md` 第一步） |
| --- | --- | --- |
| **Effekseer 1.70e (`.efkefc`)** | `1: AWAKEN`、`3: DEVOUR_COMPLETE`、`4: CLAW_BASIC_HIT`、`5: CLAW_Z_DASH`、`6/7: CLAW_X_CAST/HIT`、`8/9/10: CLAW_C_START/SLASH/SLAM`、`11: SKILL_V_DEVOUR`、`18: SKILL_B_ARRIVE`、`20: SKILL_R_ABSORB` | 瞬发刀光、交叉爪痕、扇形涡流、地裂法阵，可完全用 `tools/vfx/taotie/` 脚本重建，且支持 `vfx_validate.py` + `vfx_preview.py` 自动化回归。 |
| **Java 实体 / 动态几何** | `ClawWaveEntity`（X 三道紫刃）、`17: SKILL_B_ECHO`（已有残影 + 轻粒子）、`19: SKILL_R_SIPHON`（R 动态位移抽离带） | 投射物实时飞行旋转、零实体玩家皮肤剪影、动态距离的跨实体连线，Java 渲染精度和成本均优于固定长度 `.efkefc`。 |
| **Photon (`.fx`)** | `2: DEVOUR_CHANNEL`（1.2s 持续吞噬）、**`[新增建议]` R 6 秒势能持续光环** | 持续状态效果优先 Photon（绑定玩家实体、支持中断/切维度/死亡即停）；若初期希望降低依赖复杂度，也可用客户端轻量状态环过渡，待二期升 Photon。 |

---

## 3. 全节点详细设计表

### 3.1 核心武器技（第一期 P0 优先）

#### ① `[Z]` 狱炎裂爪 — `5: CLAW_Z_DASH`（CD 6s）
| 设计项 | 详细设计 |
| --- | --- |
| **战斗信息** | 饕餮沿水平朝向 `horiz` 高速突进约 `6.0m`；判定在 **tick 0** 一次性结算路径 `[start, start+6m]` 宽 `3.5m` 敌人（物理 7 + 魔法 4 + 减速 II 1.5s）。敌人通过交叉焰爪与路径残痕立即感知突进方向与减速威胁。 |
| **视觉语言** | 主轮廓：**向前拉伸的“X”交叉双爪裂痕** + 地面低伏突进冲击风刃；暗红朱漆外焰 + 炽金锋刃芯；亮度峰值在 tick `0–2`；第一人称视野中心留空（双爪痕从屏幕左右外侧斜切交错，不糊准星）。 |
| **分层** | 1. 核心形态：Blender `claw_cross_x.efkmodel`（交叉双弧爪网格，长度 5.5m 贴合突进段）<br>2. 表面纹理：`slash_claw_4stripe.png`（四道并行爪抓纹理，UV 沿突进方向高速滚动）<br>3. 辅助结构：地面两侧向后掀起的窄冲锋风带<br>4. 次级粒子：16–20 颗暗红/炽金斜向飞溅火星 |
| **时间轴（20 TPS / 60 FPS）** | • **蓄力**：无（服务端 tick 0 即刻判定）<br>• **释放/命中（tick 0–2 / F0–6）**：交叉双爪网格 2 tick 内从 `scale 0.35 → 1.05` 瞬亮成型；同步 `PLAYER_ATTACK_SWEEP`（后期可补低频撕裂金属音）<br>• **滞留（tick 3–6 / F9–18）**：UV 向前刮擦滑动，火星沿路径飘散<br>• **消散（tick 7–10 / F21–30）**：芯色转暗红碳化并沿宽度收细消失 |
| **性能预算** | 同屏上限 6 实例｜网格层 2｜粒子 ≤ 24｜最长寿命 `10 tick (0.50s)`｜渲染距离 48m（>32m 隐藏火星）｜单实例增量 `< 0.25 ms` |

---

#### ② `[X]` 魔爪贯空 — `6: CLAW_X_CAST` + `ClawWaveEntity` + `7: CLAW_X_HIT`（CD 9s）
| 设计项 | 详细设计 |
| --- | --- |
| **战斗信息** | 施法者从眼位 `-0.25m` 沿 `-14° / 0° / +14°` 扇形齐射 3 道穿透剑气波（速度 `1.35 m/tick`，寿命 `14 tick` ≈ `18.9m`，碰撞体约 `2.7×2.0m`，单目标最多吃 2 道，每道 8 魔伤 + 3s 点燃）。敌人可横向闪避扇形空隙，并清晰预判弹道宽度。 |
| **视觉语言** | 与绘卷图标严格一致：**三束斜倾紫晶锐刃**（深紫刃背 `#5E17A8` + 亮紫电光 `#D47BFF` + 极细白金锋口 `#FFF0FF`）；第一人称起手阵放在身前 `0.9m` 下缘，三道波体向外散开不挡视野。 |
| **分层** | • **`CLAW_X_CAST`（`.efkefc`）**：起手 1 层窄扇形紫晶裂弧 + 10 颗紫电火星<br>• **`ClawWaveEntity`（Java 自定义渲染器替换 `NoopRenderer`）**：每道波体绘制 **3 条并行微弧爪刃薄片网格**（宽 `1.6m` 贴合实际判定宽，按速度向量自动对齐 yaw/pitch，边缘半透明自发光不吃暗部阴影）+ 短紫晶尾带（4–5 节）<br>• **`CLAW_X_HIT`（`.efkefc`）**：命中点短促斜切紫晶十字爆裂 + 8 颗余焰火花 |
| **时间轴** | • **tick 0（F0）**：`CLAW_X_CAST` 爆发 + `BLAZE_SHOOT`（可替换为紫晶破空啸音）<br>• **tick 1–12**：3 道 `ClawWaveEntity` 满尺寸飞行，尾带随位移平滑拖曳；每次穿敌触发 `CLAW_X_HIT`（寿命 `7 tick`）<br>• **tick 13–14**：波体末段纵向拉薄、透明度线性归零，无残影滞留 |
| **性能预算** | 同屏上限 12 波（4 人齐射）｜每波纯静态/程序化三角面 ≤ 36 面 + 4 节尾带｜`CAST`/`HIT` 粒子各 ≤ 12｜最长寿命 `14 tick (0.70s)`｜渲染距离 64m｜单波 `< 0.08 ms` |

---

#### ③ `[C]` 炼狱乱舞 — `8: CLAW_C_START` / `9: CLAW_C_SLASH` / `10: CLAW_C_SLAM`（CD 14s）
| 设计项 | 详细设计 |
| --- | --- |
| **战斗信息** | 1.15s 持续连段：tick 0 起势；tick `2 / 7 / 12 / 17` 四段 `4.5m` 前方锥形物理连爪（每段 4.5 伤 + 25% 吸血）；tick `23` 在身前 `2.2m` 处发动半径 `4.8m` 重爪地裂（9.0 魔伤，≤45% 血 ×1.35 斩杀 + 击飞）。**死亡或切手立即中止**。敌人听到起势兽吼并看到四段渐强爪光时，必须交位移/无敌躲避第 23 tick 斩杀地裂。 |
| **视觉语言** | 节奏递进：**起势低吼震环 → 四段交替斜角血金弧爪 → 终结 4.8m 青铜纹地裂火山裂爪**；四连斩复用同一套 `.efkefc`，客户端按 `extra = 2/7/12/17` 依次施加 Roll 倾角 **`-28° → +28° → -8° → +42°`** 与微增缩放 `0.95 → 1.0 → 1.05 → 1.12`，制造真实连招韵律。 |
| **分层** | • **`CLAW_C_START`（`.efkefc`）**：1 层脚底收缩朱红咆哮环（半径 2.2m，仅 6 tick，绝不提前画长预告避免打断残留）<br>• **`CLAW_C_SLASH`（`.efkefc`）**：1 层高锐度四道并排爪痕弧面网格 `flurry_arc.efkmodel`（半径 4.2m 贴合 4.5m 判定）+ 10 颗炽金火星<br>• **`CLAW_C_SLAM`（`.efkefc`）**：核心 2 层——① 地面半径 **4.8m** 精确边界的**青铜云雷裂纹焦土盘**（贴地 `y+0.08m`，一眼读出斩杀半径）；② 中心向上撕裂的三道赤金冲天爪柱 + 24 颗弹跳熔岩碎屑 |
| **时间轴** | • **tick 0（F0–18）**：`CLAW_C_START` + `RAVAGER_ROAR`（起势预警）<br>• **tick 2 / 7 / 12 / 17**：每次触发 1 个 `CLAW_C_SLASH`（寿命 `6 tick / 18 F`，峰值在发射后第 1–2 tick）+ 递增音高 `PLAYER_ATTACK_SWEEP`<br>• **tick 23（F0–48）**：`CLAW_C_SLAM` 瞬爆（F0–6 地裂张开至 4.8m + 爪柱冲起，F6–30 裂纹红金脉动，F30–48 碳化收熄）+ `GENERIC_EXPLODE`<br>• **打断策略**：因 5 个节点均由服务端逐拍下发，死亡/切手后后续节拍不发送，已播短效 ≤ 0.3s 自然收尾 |
| **性能预算** | `SLASH` 单段 ≤ 14 粒子 / 1 网格；`SLAM` ≤ 30 粒子 / 2 网格 / 寿命 `16 tick (0.80s)`；同屏上限 4 套完整 `SLAM`；渲染距离 56m；单次 `SLAM` 峰值 `< 0.35 ms` |

---

#### ④ `[V]` 饕餮噬魂 — `11: SKILL_V_DEVOUR`（CD 12s）
| 设计项 | 详细设计 |
| --- | --- |
| **战斗信息** | 瞬发 tick 0：施法者获 1.5s 免控，对前方 `130°` 扇形、半径 `8.5m`（近身 `2.5m` 全周）敌人造成牵引至身前 `1.8m` + 减速 II 1.5s + 魔伤 + 60% 高额吸血。视觉必须**准确传达 `130° × 8.5m` 扇形边界与向心吸力方向**，不能画成误导性的全圆。 |
| **视觉语言** | 与绘卷「饕餮兽口吞入青色魂影」严格呼应：前方 `130°` 暗紫黑洞扇形吸卷涡流 + 边缘青铜饕餮纹虚弧 + **青碧色 `#4EF2D2` 魂影流丝**从 `8.5m` 扇缘急速倒灌至施法者身前 `1.8m` 吞噬口；随 `extra = devourStacks`（0..40）在 0 / 15 / 30 层微调魂丝密度（最多 +35%）。 |
| **分层** | 1. 核心形态：Blender `devour_fan_vortex.efkmodel`（130° 贴地扇形导流曲面，长 8.5m，UV 反向高速向原点收缩）<br>2. 辅助结构：施法者身前 `1.8m` 处一个短暂张合的深渊暗紫旋口环（下压在 `y+0.85m`，不挡第一人称准星）<br>3. 次级粒子：18–26 条青碧/亮紫细长牵引流丝（向心加速度收敛） |
| **时间轴** | • **tick 0–2（F0–6）**：扇形轮廓从外缘亮起并瞬间向内抽吸 + `WARDEN_SONIC_BOOM`（可叠低频吸气兽啸）<br>• **tick 3–10（F9–30）**：青碧魂丝持续沿 130° 扇面回卷汇聚到 `1.8m` 吸口<br>• **tick 11–14（F33–42）**：吸口向内坍缩闭合，外缘扇纹淡出 |
| **性能预算** | 同屏上限 4 实例｜网格 2 层｜粒子 ≤ 28｜寿命 `14 tick (0.70s)`｜渲染距离 56m｜单实例 `< 0.35 ms` |

---

### 3.2 新版职业技 B / R 与生命周期反馈（第二期 P1）

#### ⑤ `[B]` 噬影·夺步 — `17: SKILL_B_ECHO` + `18: SKILL_B_ARRIVE`（CD 18s）
| 设计项 | 详细设计 |
| --- | --- |
| **战斗信息** | 准星锁定 16m 内可见敌人后 tick 0 瞬移至其背后安全落点，原地留 1.25s（25t）非实体视觉残影。敌人靠残影区分真身已撤离、靠落点裂缝与音效瞬间警觉背后遇袭。 |
| **视觉语言** | 冷峻克制：**深渊暗紫 `#5A1E99` + 极细冷青切线 `#52E5FF`**（呼应 `shadow_step.png` 图标）。 |
| **分层** | • **`17: SKILL_B_ECHO`**：保留现有 `ShadowEchoClient`（皮肤 + 焚纹兽铠兼容层，17t 稳态 + 8t 淡出），仅在脚底 `y+0.06m` 补 1 层极薄暗紫步印裂环 + 6 颗缓升紫尘，**绝对不遮盖躯干剪影**。<br>• **`18: SKILL_B_ARRIVE`（`.efkefc`）**：背后落脚点 `y+0.08m` 展开 1 道窄裂地紫缝 + 向上收束的 1 层竖向暗紫空间切膜（宽 1.1m，避免误导成护盾）+ 10 颗青紫收束点。 |
| **时间轴** | • **tick 0（F0）**：原点残影成型 + 落点裂缝瞬间切开 + `ENDERMAN_TELEPORT`<br>• **tick 1–8（F3–24）**：落点空间切膜向内收合消失；原点脚底裂环缓慢散开<br>• **tick 17–25**：`ShadowEchoClient` 平滑淡出至 alpha=0 |
| **性能预算** | `ARRIVE` 网格 1 层 / 粒子 ≤ 12 / 寿命 `8 tick (0.40s)`；`ECHO` 同屏已有 32 上限；单次释放 `< 0.15 ms` |

---

#### ⑥ `[R]` 天饥·夺势 — `19: SKILL_R_SIPHON` + `20: SKILL_R_ABSORB` + `[新增建议] 6s 势能持续态`（CD 45s）
| 设计项 | 详细设计 |
| --- | --- |
| **战斗信息** | 瞬发扫描 `9.0m` 球形可见敌人，最多剥离 4 项战斗增益（每人 ≤ 2 项），转化为自身 `6.0s (120t)` 临时属性（`power = 1..6`：每点 +1 攻 / +1 甲 / +2% 移速）。**核心可读性需求**：被偷目标知道增益被扒、全场都能看清饕餮进入 6 秒强化窗口及强弱档位。 |
| **视觉语言** | 主色 **猩红 `#E02447` + 深紫 `#6A1FB5` + 金白核心高光**（呼应 `heavenly_hunger.png` 吞吸层叠光点），**严禁做成地面伤害领域**。 |
| **分层** | • **`19: SKILL_R_SIPHON`（Java 动态贝塞尔光带 + 起点小火花）**：沿服务端传入的 `dir = casterMid - targetMid` 真实位移向量，生成 1 条上拱弧形红紫抽离丝带（寿命 `10 tick`，头端亮金白光球高速飞向施法者），被偷目标身上同时闪 1 颗小剥离碎环。<br>• **`20: SKILL_R_ABSORB`（`.efkefc`）**：施法者胸口向内收缩的红紫吞吸环 + 上升势能纹光；按 `extra = power` 分两档（`1–3` 低档单环 / `4–6` 满势双交错环 + 金红脉冲）。<br>• **`[新增建议]` R 6 秒势能持续态（Photon `.fx` 或轻量客户端环）**：在 `harvestEnds > now` 期间（需把 `harvestPower` 同步到 `HudSyncS2C` 或广播实体状态），仅在施法者**双肩/双腕**环绕低遮挡暗红紫电余焰（不遮身体，第一人称隐藏），到期 / 死亡 / 换维度 / 登出立即终止。 |
| **时间轴** | • **tick 0（F0）**：所有 `SIPHON` 光带同时从被偷目标起飞 + `SCULK_CATALYST_BLOOM`<br>• **tick 2–8（F6–24）**：光带汇入施法者，`ABSORB` 环在 tick 2 达到亮度峰值<br>• **tick 8–120**：持续态余焰维持 6 秒，最后 10 tick 渐弱熄灭 |
| **性能预算** | `SIPHON` 每次最多 4 条（服务端上限 4 项增益）；`ABSORB` 网格 1–2 层 / 粒子 ≤ 20 / 寿命 `12 tick`；6s 持续态 ≤ 8 粒子/秒且 48m 外剔除 |

---

#### ⑦ 生命周期与高频节点 — `1: AWAKEN` / `2: DEVOUR_CHANNEL` / `3: DEVOUR_COMPLETE` / `4: CLAW_BASIC_HIT`
| 节点 | 路线 | 视觉与时间轴摘要 | 性能预算 |
| --- | --- | --- | --- |
| **`1: AWAKEN`**（变身觉醒） | Effekseer `.efkefc` | 地面 2.4m 青铜云雷纹觉醒法阵 + 短暂 12t 暗红冲天焰柱 + 紫电扩散；tick 0–4 展开、tick 4–16 焰柱收束、tick 16–24 消散；同步 `WITHER_SPAWN` | 网格 2 层 / 粒子 ≤ 36 / 寿命 `24 tick (1.2s)` |
| **`2: DEVOUR_CHANNEL`**（1.2s 吞噬引导） | Photon `.fx`（或轻量客户端环） | 半径 1.6m 向手部炼狱爪/嘴部螺旋吸入的暗紫纹流 + 武器碎屑光点；随 `devourTicks (4..24)` 转速递增，松手/切手即停 | 粒子 ≤ 12/s / 实时绑定手位，绝不残留 |
| **`3: DEVOUR_COMPLETE`**（吞噬完成） | Effekseer `.efkefc` | 1.8m 朱红金边收缩吞噬波 + 向上脉动强化环；`extra >= 40`（满层护盾）额外叠加一道金红护盾闪光；寿命 `12 tick` | 网格 1 层 / 粒子 ≤ 20 / 寿命 `12 tick (0.6s)` |
| **`4: CLAW_BASIC_HIT`**（普攻命中，最高频） | 极简 `.efkefc` 或优化粒子 | 短促 0.9m 单道斜向红金爪痕贴片 + 4 颗炽金火花（**无复杂网格、极低透明面积**，防 2.2 攻速多人混战掉帧）；寿命 `5 tick` | 粒子 ≤ 6 / 寿命 `5 tick (0.25s)` / `< 0.04 ms` |

---

## 4. 工程目录、脚本化构建与分期计划

### 4.1 目录规划（严格遵守 `VFX_WORKFLOW.md`）
- **可复现生成器**：`tools/vfx/taotie/`
  - `gen_meshes.py`（通过 `tools/vfx/blender_run.py` 生成 5–6 个核心 FBX，再经 `effekseer_build.py fbx2model` 转 `.efkmodel`）
  - `gen_textures.py`（基于 `tools/vfx/tex_gen.py` 固定随机种子生成无硬边/可平铺纹理）
  - `build_effeks.py`（生成全部 `.efkproj` 并统一通过 `effekseer_build.py export` 输出 Effekseer 1.70e `format 1710` `.efkefc`）
- **临时产物**：仅写入 `tools/vfx/.work/taotie/`（不入 Git）
- **模组交付路径**：`gpt_gemini工作区/模组开发/taotie/src/main/resources/assets/taotie/effeks/`（与 `crescentbow` 保持完全一致的资源组织方式）

### 4.2 两期交付路线
1. **第一期（P0，战斗手感立竿见影）**：
   - `ClawWaveEntity` 紫晶三刃自定义渲染器（替换 `NoopRenderer`）
   - `tools/vfx/taotie/` 脚手架 + 首批 6 个核心 `.efkefc`：`claw_z_dash`、`claw_x_cast`、`claw_x_hit`、`claw_c_slash`（4 倾角复用）、`claw_c_slam`、`skill_v_devour`
   - 接入 `TaotieClientVfx`（依赖 `aaa_particles` 可选软加载，未装 AAA Particles 时优雅回退原版粒子不崩溃！）
2. **第二期（P1，全套闭环与持续态）**：
   - 补齐 `awaken`、`devour_complete`、`claw_basic_hit`、`skill_b_arrive`、`skill_r_absorb`
   - `SKILL_R_SIPHON` 升级为 Java 弧形抽离光带；新增 R 6 秒势能持续外观反馈（Photon `.fx` 或状态环）
   - 按需使用配置好的 FFmpeg 定制专属兽吼/利爪撕裂音效

---

## 5. 四项独立验收口径（交付时逐项填报，绝不互替）

| 验收阶段 | 执行手段 | 达标标准 | 当前状态 |
| --- | --- | --- | --- |
| **1. 离线校验** | `python tools/vfx/vfx_validate.py gpt_gemini工作区/模组开发/taotie/src/main/resources/assets/taotie/effeks` + `crackle_noise.png --tile` + `gradle verifyTaotieRules verifyShadowHungerRules` | 全部 11 个 `.efkefc` 格式号 `1710`、7 个 v5 静态模型、9 张 RGBA 贴图与无缝噪声零报错；`735` 条暗影天饥 + `53` 项饕餮规则全过 | **已通过**（v2 重做版，零报错） |
| **2. 近似预览** | `python tools/vfx/vfx_preview.py tools/vfx/.work/taotie/projects --out tools/vfx/.work/taotie/preview_v2 --span 9 --yaw -25` | 11 套工程均生成 6 帧静态图 + GIF + 逐 tick JSON（**不冒充实机截图**） | **已通过**（产物在 `tools/vfx/.work/taotie/preview_v2`） |
| **3. 无光影实机** | `python tools/vfx/vfx_ingame_launch.py` 拉起真实无光影 1.20.1 Forge 客户端（含 AAA Particles 2.2.3 + GeckoLib 4.8.6 + Epic Fight + ClassSkills），两轮采集共 13 张 1280×720 实机截图并逐张视觉复核 | 无过曝泛白、地面法阵 100% 贴地、第一人称准星清晰、C 乱舞弧刃双侧完整不插地、裂隙柱顶部羽化、右下角 HUD 不再与 Epic Fight `0` 图标重叠 | **已通过**（首轮问题已全部修复，v2 截图存档于 `tools/vfx/.work/taotie/ingame_after_v2/screenshots/`） |
| **4. 多人性能** | `python tools/vfx/vfx_benchmark.py idle.csv single.csv repeat.csv four.csv eight.csv --column frame_ms` | 4 人/8 人同时施放 P99 增量可控、释放结束后帧时间完全回落至空场水平 | **未测**（需多人局内采集帧间隔 CSV 后复测） |

### 5.1 v2 实机重做核心修复记录（根因 -> 方案）
1. **全特效纯白过曝根因**：此前脚本写 `<ToolVersion>1.70e</ToolVersion>` 配合 1.6x 颜色标签，导致 Effekseer 1.70e 编译时静默丢弃全部节点颜色退化为纯白，再叠加纯白贴图与高 Alpha 加法混合形成“白屏闪光弹”。现改为 `<ToolVersion>1.60</ToolVersion>`（实测 `SKFE 1710` 完整保留全部 RGB/Alpha）并改用 9 张多色阶 RGBA 烘焙贴图 + 普通透明主轮廓 + 低 Alpha 加法点缀。
2. **地面法阵竖立面向镜头根因**：Effekseer 1.70e 中 `<Billboard>3</Billboard>` 为 `RotatedBillboard` 而非固定面（固定面为 `2`）。现全部地面法阵/裂痕/上升光环改用 Blender 生成的真正水平 XZ 网格 `ground_disc.efkmodel` + 3D 冲击波冠 `shock_dome.efkmodel`，任意视角 100% 贴地。
3. **第三人称薄片/插地/顶边硬切修复**：
   - `C` 四连斩 `claw_arc_fan` 改为 1.55m 高立体曲面外墙弧刃，并将 `TaotieClientVfx` roll 倾角收敛至 `±18°` 且抬高 `0.35m`，消除半边插地；
   - `Z` 突进放大 3D 交叉爪痕并追加前冲冲击环，同时保留近脸中空确保第一人称准星清晰；
   - `Awaken / B / R` 裂隙柱贴图 `rift_mask.png` 增加有机顶部羽化，消除柱顶水平硬边；
   - `ClawWaveRenderer`（`X` 三波）升级为暗紫基底 + 炽紫锋芯 + 交叉立刃背鳍；`TaotieDynamicVfx`（`R` 抽离光带与 6 秒势能环）升级为双层猩红赤金反旋缎带；
   - `TaotieClient` 右下角 Z/X/C HUD 上移至 `height - 92`，彻底避让 Epic Fight 右下角图标。

---

## 6. 待你确认的 3 个决策点

1. **R 6 秒势能持续态**：是否同意在第二期给 `HudSyncS2C` / 实体同步加一个极轻量字段，用来在饕餮进入 R 6 秒爆发期时显示肩/腕红紫余焰（让双方都能看清强弱窗口）？
2. **AAA Particles 依赖策略**：`taotie` 接入 `.efkefc` 时，采用**软依赖反射/条件代理**（装了 `aaa_particles` 就播 `.efkefc`，空白 QA 测试服未装时自动回退现有粒子，保证 `ShadowHungerForgeProbe` 无额外依赖也能继续跑），还是直接硬依赖 `aaa_particles`？
3. **音效范围**：第一期先复用现有原版音效调优音高/节奏，第二期再用 FFmpeg 制作定制兽吼与利爪撕裂音效，还是第一期就一并定制音效？
