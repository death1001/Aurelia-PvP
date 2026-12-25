# Aurelia-PvP 协作规则

- 所有 `workbuddy/*` 分支（包括本地 `workbuddy/*` 和远端 `origin/workbuddy/*`）均为**协作者分支**，不是用户本人的分支。
- 在展示分支列表、排查未合并分支、查询创建者或对比差异时，必须明确将 `workbuddy/*` 标注为「协作者（workbuddy）」，即使其 Git commit author 显示为 `death1001`。
- 未经用户明确要求，不要擅自合并、删除或修改 `workbuddy/*` 分支。

# MC 技能特效制作固定流程（Gemini / GPT 通用）

- 凡涉及技能特效制作、修改或升级（`AAA Particles` / `Effekseer`、`Photon`、特效贴图、3D 特效网格、技能音效同步），**必须先阅读 `docs/VFX_WORKFLOW.md`** 并严格按其中 5 步流程执行。
- 统一通过 `tools/vfx/` 下的脚手架调用工具链（`vfx_env.json`、`blender_run.py`、`effekseer_build.py`、`photon_fx.py`、`tex_gen.py`），不得硬编码外部工具路径，也不得跳过导出校验直接交付未验证的二进制特效文件。
- `AAA Particles` 特效必须通过 `tools/vfx/effekseer_build.py`（底层锁定 Effekseer 1.70e）导出 `.efkefc`，发布前校验运行时格式、网格和资源引用。
- 以无光影环境为验收基准，不要求光影测试，不主动切换玩家光影设置。分别记录离线校验、近似预览、无光影实机与多人性能验收状态，不能互相替代。
- 新增或大改特效先明确视觉轮廓、时间轴、伤害判定与性能预算。工作流回归可运行 `python tools/vfx/vfx_check.py`，产物只写入 `tools/vfx/.work/`。
