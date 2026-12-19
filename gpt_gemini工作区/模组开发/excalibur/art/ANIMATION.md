# 誓约胜利之剑 · 动作交接

四段原创上半身动作基于 Epic Fight 20.14.17 的 BIPED 关节：Z「风王横扫」0.55 秒、X「阿瓦隆架剑」0.55 秒、X「格挡反击」0.60 秒、C「誓约光波」1.05 秒。模型和上半身动作独立；这里只引用必要的骨架和关节名，不包含 Epic Fight 的模型网格、贴图或现有动作。

| 游戏资源 | 表现与节奏 |
|---|---|
| `wind_sweep.json` | 0 tick 开始横扫，2.7 tick 过身体中线，5–11 tick 收剑。Z 伤害始终由原逻辑在按下时结算。 |
| `avalon_guard.json` | 0 tick 挡在身前，1–7 tick 持架势，未挡到时收回；挡到时被反击动作替代。 |
| `avalon_riposte.json` | 实际格挡成功才开始，3 tick 快速反斩；X 重按可打断这一段。 |
| `light_wave.json` | 双腕抬至头顶，10 tick（Blender 第 11 帧）进入向原锁定方向的下劈。配置变更时起手时间跟随真实蓄力，等服务端释放信号才过下劈标记。 |

- 原始可编辑姿势：`motion_poses.json`，每行含 tick、躯干 XYZ 转角、左右腕目标和剑刃指向。角色坐标 x 向右、y 向上、z 向前；位置相对髋部；右手工具骨保持原握点。生成器用固定骨长的双段逆向运动学求手肘，不对 Root、腿或角色实体位移下关键帧。
- 也可用 Blender 4.3.2（含 NumPy）编辑随包的 `Excalibur-Motions.blend`。在「动画剪辑编辑器 / Action Editor」切换四个同名 Action；时间轴 20 FPS，第 1 帧对应 0 tick。C 的下劈标记第 11 帧不要移动。预览人台是中性代理模型，不是替换玩家皮肤或游戏剑的资源。
- 游戏运行路径固定为 `src/main/resources/assets/excalibur/animmodels/animations/biped/excalibur/`。以模组根目录为工作目录，`EPIC` 指向玩家本地安装的 20.14.17 官方 Forge JAR，自行替换路径后运行：

```sh
EPIC=/path/to/epic-fight-20.14.17-mc1.20.1-forge.jar
python tools/export_motions.py "$EPIC"
python tools/export_motions.py "$EPIC" --check

# 由游戏关键帧重建可编辑 Blender 文件。
blender -b --factory-startup --python-exit-code 1 --python tools/blender_motions.py -- build "$EPIC" Excalibur-Motions.blend
# 导出 Blender 编辑过的 4 段动作。先导到临时目录，确认无误再复制这 4 个 JSON 覆盖游戏资源。
blender -b Excalibur-Motions.blend --python-exit-code 1 --python tools/blender_motions.py -- export "$EPIC" exported
```

若选 Blender 路线，保存编辑后的 `.blend` 作为同一版本的源，不要再运行程序化生成覆盖最终游戏 JSON。若改姿势 JSON，则以该文件为源。两种工作流都不要求修改 Java。20.14.17 加载矩阵时会对首轨套用 Blender→游戏坐标转换，两个导出器都自动对首条 Torso 轨预补偿；Root 不参与动作。实测由游戏 JSON 生成 Blender 源并导回，四段时标与关节名逐一相同，矩阵最大误差 (1×10⁻⁶)。

## 对接约束
1. 技能接受、格挡成功与 C 释放仍由服务器判定。动画无攻击判定、无行动约束、无 Root 位移、无伤害回调；姿势朝向不转动相机或玩家命中方向。新增会话协议第 2 版，服端、客户端更新同一安装包。
2. Epic Fight 同步传给施法者与追踪该玩家的客户端；C 的锁定朝向（仰角也保留）走展示数据包。原版模式仅在本模组动作播放时请求 Epic Fight 骨架渲染，不切换玩家战斗模式，不修改可移动性或第一人称开关。要稳定观察全身请切第三人称，或者从另一客户端看施法者。
3. 无 Epic Fight 时仍可在原版 Forge 世界使用武器，改播原版挥手动作；没有尝试为其他 Epic Fight 版本假定 API 兼容。状态结束或切武器、换维度、死亡时取消本模组动作。
