# Aurelia-PvP 技能特效工作流 2.0

适用于 Minecraft 1.20.1 Forge。本项目以**无光影**为验收基准。无需开启、切换或测试光影。离线校验、近似预览、无光影实机、多人性能分别记录，未执行的项目明确写“未测”。

所有示例从实例根目录运行。工具路径、版本和本机已验证文件的 SHA-256 基线集中于 [vfx_env.json](../tools/vfx/vfx_env.json)。Python 依赖为 NumPy、Pillow、nbtlib。换机器只调整配置中的路径。升级工具先核对来源和版本，单独评审基线变更，禁止遇到哈希不符就自动更新。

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

```powershell
python tools/vfx/effekseer_build.py export source/skill.efkproj output/skill.efkefc
python tools/vfx/photon_fx.py unpack source/aura.fx work/aura.json
python tools/vfx/photon_fx.py pack work/aura.json output/aura.fx
```

Photon 禁止手写二进制。修改带 NBT 类型的 JSON 后打包，脚本重新读取临时文件并检查类型、内容、根名称和压缩状态。NBT 往返不能证明 Photon 节点语义正确。

## 第三步　资产校验与动态预览

```powershell
python tools/vfx/vfx_validate.py output
python tools/vfx/vfx_validate.py tools/vfx/.work/noise.png --tile
python tools/vfx/vfx_preview.py source/skill.efkproj --out tools/vfx/.work/preview --span 9 --yaw -25
```

- 对实际交付目录复查。校验器检查 EFKE 分块、INFO 与 BIN_ 中 SKFE 的格式号 1710、相对路径及大小写、PNG 解码、静态 v5 单帧模型的顶点和索引、Photon NBT。资源引用必须位于该特效目录内。其他模型格式需另行验证。未解析完整运行时指令，仍需实机加载。
- `--tile` 仅用于应平铺的 PNG。逐通道比较接缝与内部平均相邻差，超过内部均值三倍加 1 即报错。查看贴图和滚动效果，留意局部接缝。
- 预览输入为 XML 工程或包含工程的目录。输出 GIF、六帧 PNG 和逐 tick JSON。使用实际网格、UV 和贴图，固定随机种子，按 60 帧时间轴每三帧取样。检查形状、颜色、节奏、残留和裁切，可调整视野宽度 `--span` 和角度 `--yaw`。
- CPU 预览面向月弓式单层节点、位置速度加速度、缩放及颜色缓动、普通和加法混合。相机、缓动、生成时间、混合均为近似。未模拟深度、材质、复杂父子关系和引擎所有参数。其他工程或 Photon 改用对应编辑器或无光影实机预览，写清未覆盖项。禁止将近似图标为游戏截图。

## 第四步　游戏接入与无光影验收

将已验证资源放入对应模组、资源包或 KubeJS。重新检查最终包内资源路径和大小写。每个新增技能提供可复现的测试指令或已有触发入口，注明权限、位置、朝向和预期表现。调试入口不得绕过正式服权限。

检查第一人称、第三人称、对手视角与远距离裁剪。对照设计表记录起手、命中、音效同步、消散和打断，保留关键截图或短录屏。只修改工作流时运行离线回归即可，不为此改动游戏配置。

## 第五步　性能复测与归档

保持分辨率、视距、机位、地图与画面设置一致，预热后采集空场、单次、连续十次、四人和八人同时释放的逐帧间隔。每组建议录制 30 秒、重复三次。记录特效结束后的残留、帧时间恢复、实例峰值和观察者视野。多人条件不足时单独标记未测。

```powershell
python tools/vfx/vfx_benchmark.py idle.csv single.csv repeat.csv four.csv eight.csv --column frame_ms
```

输入为外部采集的 CSV，每行一个正数毫秒间隔，至少 100 帧。脚本不采集游戏数据。输出平均帧时间、P95、P99、最大值、平均 FPS、最慢 1% 帧平均耗时对应的 FPS 和相对空场的 P99 增量。对照第一步预算判定，超标优先缩小透明覆盖、减少叠层和远距离实例，保留关键预警。

交付时列出源工程或可重建脚本、资产位置、构建命令、版本和清单、预览、实机入口、各项验收结果及已知限制。归档到项目目录，按反馈迭代并重复受影响步骤。
