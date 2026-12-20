> 2.0 使用 Relic 动态几何和独立动画。请按 README 中的新版工具生成资源。以下为 1.x 的历史交接，旧模型覆盖包会禁用动态剑身。

# 明日美术交接｜乖离剑（给本地 Codex）
**当前状态：可用的原创临时模型、效果与音色，非终稿。** 不要等待模型再测战斗，不要为换图重写判定。外形语言：黑金握柄，三段红黑柱状刃反向旋转；鎏金纹从裂缝透出。X 是金链；C 是高空成阵的金门、实体感剑尖向地面贯落。不要用全屏白闪、遮挡准星或给客户端增加逐剑实体。

## 资源根
本项目内 `src/main/resources/assets/eastaff/`；以下是相对这个根的**真实运行路径**，不是示例。可在资源包中直接以 `assets/eastaff/...` 覆盖；资源包放 `pack.mcmeta`（1.20.1 客户端资源包格式 15）。F3+T 重载，重入测试地图再复演。模型、HUD、音效、效果共用相同 ID；不改注册名 `eastaff:ea`。

| 素材 / 槽位 | 路径及现状 | 正式资源交付标准 |
|---|---|---|
| 物品模型 | `models/item/ea.json`，短时旋刃姿态 `ea_phase1.json`、`ea_phase2.json`；`eastaff:phase` 属性切 0/0.1/0.2。Z 施法后 8 tick 内播放。 | Blockbench Java Item 导出，可另存 .bbmodel、.blend；第一人称/第三人称/GUI 各查，杖底抓点对齐当前 display。保留基模型的 overrides，两个姿态不要递归指回基模型；切勿只交 Blender 工程。 |
| 物品贴图 | `textures/item/ea_atlas.png`，32×32 RGBA | 可用 64/128/256 方形图集。黑曜、暗红、鎏金、发亮裂缝四区，更新三个姿态的 UV。黑色区不能纯黑；物品模型本身不保证真泛光。 |
| 快捷键 HUD | `textures/gui/rift.png`、`chain.png`、`crown.png`，32×32 RGBA | 高对比轮廓，善用留白，保持 32×32 或同步改 Client.draw 的原图尺寸；游戏实际约 23px。 |
| 裂界 | `textures/effect/rift.png`，红黑裂面条带；`sounds/rift.ogg` | 64×64 RGBA，纵向透明边，白色/浅灰承色以便代码添色。短裂响，第一拍立即可辨。 |
| 天之锁 | `textures/effect/chain.png`，四面链条；`sounds/chain.ogg` | 纵向链节，头尾可接，暗背景看得见；2 秒束缚不能靠粒子假装。 |
| 王之财宝·空 | `textures/effect/gate.png`，三层水平金阵，可自底看到；`sounds/gate.ogg` | 正方形环形蒙版，透明外围，中心暗；以旋纹与宝库刻印取代高粒子量。 |
| 王之财宝·落 | `textures/effect/blade.png`、`textures/effect/warning.png`、`sounds/volley.ogg` | 剑图 **UV 顶端为剑尖**，落点环外缘贴合真实攻击半径。低画质不能隐去红线/预警；不要让演出比实际危险点窄。 |
| 声音与文字 | `sounds.json`、`lang/en_us.json`、`lang/zh_cn.json` | 4 个独立 OGG Vorbis（单声道，建议 22.05/44.1kHz），保留事件及字幕 ID。原版没 shader 时也清楚可辨。 |

效果在 `src/main/java/pvp/eastaff/client/Fx.java` 的同名纹理批次里绘制，全部是**客户端特效**，不依赖 GeckoLib。若要加外圈薄雾、剑身光屑、锁链流光，在相应批次或客户端本地一次性发射；不能为 256 个金门逐个生成服务器实体/逐 tick 发粒子包。保留 Net.Crown / Net.Wave 的种子、次序、警告和命中时刻。若要改非阻挡装饰可以自行发挥，命中宽度、墙/屋顶、8 波落点与服务端 Magic.java 必须一致。切勿引入第二套对魔法伤害的判断。

## 交接与验收
1. `tools/placeholder_art.py` 可重建原始占位（Python 3 + Pillow + ffmpeg，只在美术开发机使用；不属于游戏运行依赖）。**替换终稿后不要运行它覆盖正式资源。** 标准 Gradle 构建不调用此脚本。
2. 仅提交有权公开的导出物；未经授权的原作/第三方模型、贴图、音频不要入公开仓库。大体积可编辑源文件可私下交付；备注版本、所对应代码 SHA、许可/来源与原路径。检查 `git status --ignored`，避免运行时 PNG/OGG 只在本机存在。工程自带限定在本模组的资源例外，不改仓库全局规则。
3. 在干净 checkout 打包，`python tools/check_assets.py` 核对完整 JAR（若更换分辨率/结构，同时更新校验的预期尺寸）。实际装包或叠资源包；取物品，检查工具栏、手持和 HUD，普通/史诗战斗两种模式运行 Z/X/C，拍摄近身裂界、背面敌人锁链、抬头金门、俯视落点。低画质与无遮罩 HUD 测试；不可据编辑器渲染宣称实机已验证。
