# Aurelia-PvP 技能特效工作流 2.0

适用于 Minecraft 1.20.1 Forge。本项目以**无光影**为验收基准。无需开启、切换或测试光影。离线校验、近似预览、无光影实机、多人性能分别记录，未执行的项目明确写“未测”。

所有示例从实例根目录运行。工具路径、版本和本机已验证文件的 SHA-256 基线集中于 [vfx_env.json](../tools/vfx/vfx_env.json)。Python 依赖为 NumPy、Pillow、nbtlib。换机器只调整配置中的路径。升级工具先核对来源和版本，单独评审基线变更，禁止遇到哈希不符就自动更新。

## 第零步　隔离实例与磁盘预算（硬性闸门）

中央启动器默认生成种子 20261228 的 Y=80 平坦石基测试世界，不读/复制正式世界或旧 saves/test。现有 Forge libraries、assets、natives 共享，模组依赖只复制轻量白名单和指定 QA JAR，不装 Distant Horizons；renderDistance=4、simulationDistance=5，无光影，保留完整渲染优化栈。临时世界每次新建、同一全局跨进程客户端锁保证只运行一套客户端；如果玩家/其他 Agent 的 MC 已在运行则拒绝。双画质依次运行。复制前检查预计用量、空闲地板及路径（含 symlink/junction）；持续监测实际用量、截图数与空间。默认 20 GiB 空闲下限、1536 MiB 单次临时预算、96 张 PNG、128 MiB 截图预算。超限终止**本次**自有客户端并保留预算内证据，返回非零。每次输出 disk_postflight.json，记录模式、预检/清理后空间、捕获数和清理标记。

- --out 必须是全新的项目 QA 证据目录；--sandbox 可省略，自动创建一次性运行目录（旧复用目录不得覆盖）。目录限制为 tools/vfx/.work 或单模块 qa/run/build；路径跨界、链接、已有运行文件一律拒绝。
- 特定隔离场地：--world-template <已关闭的独立测试世界> --reason "必要性"。仅正式地图相关验收才可加 --full-map，明确选择必要维度/模板；完整整合包加 --full-pack 并注明兼容性目标。自定义 prepare hook 额外复制须声明 --projected-extra-mib；未声明的完整 mod 集被拒绝。平地不能替代地图联机。
- 真正需要视频连续帧才加 --sequence --reason "..." --max-screenshots <N> --evidence-mib <MiB>（上限 1500 / 768）。记录逐帧 CSV，优先保留精选帧、紧凑视频/日志，归档校验后删除重复原图。超限结果不能标为验收成功。
- --keep-sandbox-saves 已废弃；正常退出、异常、超时或 Ctrl+C 一律清理本次运行状态；如果异常断电，OS 锁自动释放，超过 24 小时且进程确已结束的自有默认实例才自动回收。未知旧目录不猜测删除。不得接受未授权 EULA；禁止擅停他人的游戏。
- 本流程不触碰正式 saves、mods、配置和原始美术，也不自动发布；不跑 Photon 光影。真实地图/完整整合包、多人性能等各自独立记录。


### 磁盘闸门验收（2026-12-28）

运行 `python -B tools/vfx/test_vfx_sandbox.py`：12 项，11 通过，1 项因 Windows 不允许创建符号链接跳过；另有实际 Windows junction 拒绝通过。包括跨进程锁、空间预算拒绝、目录边界、已存在文件拒绝、占用中的 session.lock 拒绝、固定地图、截图上限、异常及遗留实例安全清理。已接入 vfx_check.py 回归。

已用既有 Gaze QA JAR 在新世界 GazeTrial 实机跑通：
- 旧测试驱动使用错误 world 名称时启动成功但 120s 超时，退出非零，52,376,156 字节临时状态已清，0 张图片，`qa-disk-smoke-20261228-152117/disk_postflight.json`。
- Fancy：20 模组，7 张实机图，2,185,754 字节证据，58,572,266 字节运行状态清理，返回 0；`qa-disk-capture-20261228-152340/disk_postflight.json`。
- Fabulous：20 模组，7 张实机图，2,193,402 字节证据，58,571,209 字节运行状态清理，返回 0；`qa-disk-final-20261228-152659/disk_postflight.json`。运行日志证实 simulationDistance=5、实际登录平坦场地，SKYQA 完成 115 次采样。以上路径均相对 tools/vfx/.work；临时 runs 目录最终为空。均未启用光影。
- 只验证中央隔离流程、平地客户端和该 QA 捕获入口；不等于已重新验收全模组、各自专服、正式地图或联机延迟。训练场与 Malga 自定义模板包装器已迁移显式参数，下一次各自的 QA 批次再验证。


## 快速回归

```powershell
python tools/vfx/vfx_doctor.py
python tools/vfx/vfx_check.py
```

第二条已包含环境检查。它在独立的 `tools/vfx/.work/check-*/` 下运行单元测试、生成周期噪声、用 Blender 重建四个网格、转换静态模型、编译月弓七个参考工程、验证资源并生成预览和 SHA-256 清单。任何步骤失败都会返回非零值。只将存在完整 `sha256.json` 的本次运行视为成功。回归不会安装模组。每次保留独立结果，按需清理旧目录。

## 第一步　设计、选型与素材准备

新增或大改技能先写设计表，局部修复只更新受影响项。保留本次使用的脚本、参数、随机种子和可编辑工程，禁止把唯一源文件留在忽略目录。

| 设计项 | 必填内容 |
| --- | --- |
| 战斗信息 | 谁在释放、攻击朝向、范围、命中 tick、敌人能做出的反应 |
| 视觉语言 | 主轮廓、主色与辅助色、亮度峰值、第一人称遮挡限制 |
| 分层 | 核心形态、表面纹理、辅助结构、次级粒子、环境反馈，按需取舍 |
| 时间轴 | 分别写蓄力、释放、命中、消散的起止 tick、动作、音效触发点和视觉变化 |
| 性能预算 | 同屏实例上限、粒子数、最长寿命、最大距离、降级策略、目标帧时间 |

按正常 20 TPS 规划，1 tick 对应 50 ms 或 Effekseer 3 帧（60 帧/秒）。伤害时刻以服务端实际判定为准。检查取消施法、死亡、切换世界时持续效果和声音的停止逻辑。

- 爆发、法阵、刀光优先 AAA Particles + Effekseer，可配 Blender。模板目录读取配置的 `effekseer_samples`。
- 持续状态优先 Photon。实体动作可用 GeckoLib、AzureLib 或 Epic Fight。实时追踪、跨实体连线可用 Java 动态几何，起止点和命中再组合粒子。
- 优先用一到两层核心轮廓。检查透明叠加、贴图硬边和攻击预警可见性。避免大面积加法混合遮挡目标。
- 所有工具通过脚手架调用。自定义生成器放在 `tools/vfx/<项目>/`。音频剪辑使用配置的 FFmpeg，记录源素材和偏移量。

```powershell
python tools/vfx/tex_gen.py slash_gradient tools/vfx/.work/slash.png --size 256
python tools/vfx/tex_gen.py seamless_noise tools/vfx/.work/noise.png --size 256 --seed 7
python tools/vfx/blender_run.py --script tools/vfx/crescentbow/gen_meshes.py -- tools/vfx/.work/fbx
python tools/vfx/effekseer_build.py fbx2model tools/vfx/.work/fbx/slash_arc.fbx --scale 1
```

检查导出后的 XYZ 跨度、正面朝向、原点、单位、UV 流动方向和接缝。Blender 与导出坐标可能不同，例如月弓 shock_cone 在 Blender 沿 Z，现有模型长轴沿 Y。结合游戏渲染端旋转确认方向。

## 第二步　工程构建与编译

AAA Particles 2.2.3 统一使用 Effekseer 1.70e，禁止用 1.8x 导出。先把依赖按工程相对路径置于目标目录。编译器在源文件旁临时导出，保留资源相对路径，校验目标目录后才替换单个输出。源目录需可写。以下为相互独立的命令，按项目替换路径。

> **Effekseer 1.70e 脚本生成 XML 避坑要点**：
> - 使用 1.6x `<ColorAll_Easing>` / `<Color_Easing>` 标签时，`<ToolVersion>` 必须填 `1.60`（触发 Effekseer 1.70e 迁移逻辑，将全部 RGB/Alpha 正确写入 `1710` 二进制）；若填 `1.70e` 会静默丢弃颜色退化为纯白。
> - Sprite 固定朝向为 `<Billboard>2</Billboard>`（`3` 为 RotatedBillboard 会竖直面向镜头）；地面法阵/裂纹优先使用 XZ 平面 3D 静态网格（如 `ground_disc.efkmodel`）确保任意视角 100% 贴地。
> - 无光影环境下避免「纯白贴图 + 多层高 Alpha 加法混合」造成屏幕过曝泛白；优先将暗边到亮芯的色阶直接烘焙进 RGBA 贴图，以普通透明（`AlphaBlend=1`）塑造白天高对比主轮廓，仅用低 Alpha 加法层（`AlphaBlend=2`）点缀高光。

```powershell
python tools/vfx/effekseer_build.py export source/skill.efkproj output/skill.efkefc
python tools/vfx/photon_fx.py unpack source/aura.fx work/aura.json
python tools/vfx/photon_fx.py pack work/aura.json output/aura.fx
```

Photon 禁止手写二进制。修改带 NBT 类型的 JSON 后打包，脚本重新读取临时文件并检查类型、内容、根名称和压缩状态。NBT 往返不能证明 Photon 节点语义正确。

## 第三步　资产校验与动态预览

```powershell
python tools/vfx/vfx_validate.py tools/vfx/.work/<项目>/projects
python tools/vfx/vfx_validate.py output --strict-color
python tools/vfx/vfx_validate.py tools/vfx/.work/noise.png --tile
python tools/vfx/vfx_preview.py source/skill.efkproj --out tools/vfx/.work/preview --span 9 --yaw -25
```

- 对源工程目录（`.efkproj`）与实际交付目录（`.efkefc`）双重复查。校验器检查 EFKE 分块、INFO 与 BIN_ 中 SKFE 的格式号 1710、相对路径及大小写、PNG 解码、静态 v5 单帧模型的顶点和索引、Photon NBT；静态防线同时拦截 `.efkproj` 误用 `<ToolVersion>1.70e</ToolVersion>` 混用 1.6x 颜色标签（静默变纯白）以及 `<Billboard>3</Billboard>` 搭配 `X=90` 地面法阵，`--strict-color` 进一步核验编译后 `EDIT` 块保留了颜色键。资源引用必须位于该特效目录内。未解析完整运行时指令，仍需实机加载。
- `--tile` 仅用于应平铺的 PNG。逐通道比较接缝与内部平均相邻差，超过内部均值三倍加 1 即报错。查看贴图和滚动效果，留意局部接缝。
- 预览输入为 XML 工程或包含工程的目录。输出 GIF、六帧 PNG 和逐 tick JSON。使用实际网格、UV 和贴图，固定随机种子，按 60 帧时间轴每三帧取样。检查形状、颜色、节奏、残留和裁切，可调整视野宽度 `--span` 和角度 `--yaw`。
- CPU 预览面向月弓式单层节点、位置速度加速度、缩放及颜色缓动、普通和加法混合。相机、缓动、生成时间、混合均为近似。未模拟深度、材质、复杂父子关系和引擎所有参数。其他工程或 Photon 改用对应编辑器或无光影实机预览，写清未覆盖项。禁止将近似图标为游戏截图。

## 第四步　游戏接入与无光影同构实机验收（硬性闸门）

将已验证资源放入对应模组、资源包或 KubeJS。重新检查最终包内资源路径和大小写。每个新增技能提供可复现的测试指令或已有触发入口，注明权限、位置、朝向和预期表现。调试入口不得绕过正式服权限。

**硬性实机实例验证规范**：凡新增、重做或大改局内特效，以及改动客户端渲染器、渲染 Mixin、3D 模型/贴图、HUD 或升级渲染模组时，交付前**必须拉起真实无光影 Minecraft 1.20.1 Forge 客户端实例**完成视觉验收：

```powershell
# 默认自动挂载正式整合包渲染栈（Embeddium + Oculus 无光影 + ImmediatelyFast + Particle Core + EntityCulling）
# 并对齐正式实例的 options.txt 与 config/；加 --dual-graphics 同时连测 graphicsMode=1（高品质）与 graphicsMode=2（极佳画质）
python tools/vfx/vfx_ingame_launch.py --mod-jar <showcase-jar> --out tools/vfx/.work/<项目>/ingame --dual-graphics
```

1. **同构渲染栈与双画质防回归**：中央启动器分配的隔离目录 必须加载正式实例的渲染优化模组并同步 `config/`，严禁在剔除 `Embeddium/Oculus/ImmediatelyFast` 的“裸奔沙箱”里宣告验收通过；涉及 `AAA Particles` / 自定义 FBO / Mixin 渲染时必须双测 `graphicsMode:1` 与 `graphicsMode:2`（防止 Fabulous 透明合成通道导致离屏 FBO 丢弃或深度错乱）。
2. **逐技原图目视核验（禁止只看退出码 `0`）**：必须逐张查看每个技能的真实截图，对照检查：
   - 第三人称主轮廓饱满度与动态辨识度；
   - 冲刺/近身技能的第一人称准星无遮挡、无白屏过曝；
   - 颜色层次清晰（暗边到亮芯过渡，无纯白块）；
   - 地面法阵 100% 贴地、宽弧斩击不单侧插地、裂隙柱顶底羽化无硬切；
   - 客户端 HUD 与 Epic Fight / ClassSkills 等其它模组无位置重叠。
3. **隔离测试与正式包纯净校验**：测试用截图驱动仅通过独立 Gradle opt-in sourceSet 编译；全部视觉问题迭代通过后，必须以无测试 flag 的 `clean build` 构建正式包，脚本核验正式 JAR 零测试类混入后安装至 `mods/`。不修改玩家正式存档与光影设置。
4. **分级触发边界**：纯服务端数值/冷却/判定逻辑、纯工作流文档或脚本维护仅需运行离线回归与单测，不强制拉起客户端。

## 第五步　性能复测与归档

保持分辨率、视距、机位、地图与画面设置一致，预热后采集空场、单次、连续十次、四人和八人同时释放的逐帧间隔。每组建议录制 30 秒、重复三次。记录特效结束后的残留、帧时间恢复、实例峰值和观察者视野。多人条件不足时单独标记未测。

```powershell
python tools/vfx/vfx_benchmark.py idle.csv single.csv repeat.csv four.csv eight.csv --column frame_ms
```

输入为外部采集的 CSV，每行一个正数毫秒间隔，至少 100 帧。脚本不采集游戏数据。输出平均帧时间、P95、P99、最大值、平均 FPS、最慢 1% 帧平均耗时对应的 FPS 和相对空场的 P99 增量。对照第一步预算判定，超标优先缩小透明覆盖、减少叠层和远距离实例，保留关键预警。

交付时列出源工程或可重建脚本、资产位置、构建命令、版本和清单、预览、实机入口、各项验收结果及已知限制。归档到项目目录，按反馈迭代并重复受影响步骤。
