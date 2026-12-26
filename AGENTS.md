# Aurelia-PvP 协作规则

- 所有 `workbuddy/*` 分支（包括本地 `workbuddy/*` 和远端 `origin/workbuddy/*`）均为**协作者分支**，不是用户本人的分支。
- 在展示分支列表、排查未合并分支、查询创建者或对比差异时，必须明确将 `workbuddy/*` 标注为「协作者（workbuddy）」，即使其 Git commit author 显示为 `death1001`。
- 未经用户明确要求，不要擅自合并、删除或修改 `workbuddy/*` 分支。

# MC 技能特效制作固定流程（Gemini / GPT 通用）

- 凡涉及技能特效制作、修改或升级（`AAA Particles` / `Effekseer`、`Photon`、特效贴图、3D 特效网格、技能音效同步），**必须先阅读 `docs/VFX_WORKFLOW.md`** 并严格按其中 5 步流程执行。
- 统一通过 `tools/vfx/` 下的脚手架调用工具链（`vfx_env.json`、`blender_run.py`、`effekseer_build.py`、`photon_fx.py`、`tex_gen.py`），不得硬编码外部工具路径，也不得跳过导出校验直接交付未验证的二进制特效文件。
- `AAA Particles` 特效必须通过 `tools/vfx/effekseer_build.py`（底层锁定 Effekseer 1.70e）导出 `.efkefc`，发布前运行 `vfx_validate.py <projects目录>` 与 `vfx_validate.py <effeks目录> --strict-color` 校验运行时格式、网格、资源引用及颜色保留。手工/脚本生成 `.efkproj` 时须使用 `<ToolVersion>1.60</ToolVersion>` 让 Effekseer 1.70e 正确迁移并保留节点颜色（避免写 `1.70e` 导致旧标签颜色静默丢失变纯白），固定面精灵用 `<Billboard>2</Billboard>`（`3` 为 RotatedBillboard），地面法阵优先使用 3D 水平圆盘网格。
- **强制同构实机游戏实例验收（硬性闸门）**：凡新增、重做或大改技能特效，以及修改客户端渲染器、渲染 Mixin、3D 模型/贴图、HUD 或渲染相关模组时，交付前**必须启动真实无光影 Minecraft 1.20.1 Forge 客户端实例**（通过 `tools/vfx/vfx_ingame_launch.py` 在隔离目录 `tools/vfx/.work/vfx_client/` 中**默认挂载正式整合包渲染栈**：`Embeddium + Oculus(无光影) + ImmediatelyFast + Particle Core + EntityCulling`，并对齐正式 `options.txt` 与 `config/`；涉及 `AAA Particles` / 自定义 FBO / Mixin 渲染时须传 `--dual-graphics` 同时验收 **`graphicsMode:1` 高品质与 `graphicsMode:2` 极佳画质**）。必须逐张目视审查每个技能的真实原图（第三人称、必要时第一人称准星遮挡、颜色层次无泛白、朝向/高度/地面贴合不插地、端面羽化、与其它模组 HUD 防遮挡），不得仅凭退出码 `0`、离线校验或 CPU 近似预览交付。测试驱动仅通过独立 Gradle opt-in 开关启用，正式包构建后须校验零测试类混入再安装到 `mods/`。纯服务端数值/逻辑或纯文档维护可仅跑离线回归与单测。
- 以无光影环境为验收基准，不要求光影测试，不主动切换玩家光影设置。分别记录离线校验、近似预览、无光影实机与多人性能验收状态，不能互相替代。
- 新增或大改特效先明确视觉轮廓、时间轴、伤害判定与性能预算。工作流回归可运行 `python tools/vfx/vfx_check.py`，产物只写入 `tools/vfx/.work/`。
