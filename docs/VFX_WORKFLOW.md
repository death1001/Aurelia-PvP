# Aurelia-PvP 技能特效制作标准流程（Gemini / GPT 通用）

本文档为本工作区（MC 1.20.1 Forge）所有 AI 代理（Gemini、GPT 等）制作、修改、升级技能特效时的统一 SOP。

---

## 1. 本地工具链与环境

所有工具路径统一维护在 `tools/vfx/vfx_env.json`，**不要在脚本或命令里硬编码其它路径**：

| 工具 | 用途 | 默认路径 / 调用方式 |
| :--- | :--- | :--- |
| **Effekseer 1.70e** | 生成与编译 `AAA Particles 2.2.3` 兼容的 `.efkefc` 及 `.efkmodel` | `python tools/vfx/effekseer_build.py ...` |
| **Blender 4.2.9 LTS** | 无头生成定制 3D 特效网格（刀光弧面、法阵、冲击波、龙卷风等）并展流动 UV | `python tools/vfx/blender_run.py ...` |
| **Photon NBT 转换器** | 无损解包/打包 Photon `.fx`（NBT ↔ JSON） | `python tools/vfx/photon_fx.py ...` |
| **程序化贴图生成器** | 生成灰度/RGBA 光晕、刀光梯度、法阵环、无缝噪声贴图 | `python tools/vfx/tex_gen.py ...` |
| **FFmpeg** | 序列帧合成、预览图/视频处理、`.ogg` 技能音效混音裁剪 | `ffmpeg` |
| **官方 Effekseer 模板库** | 刀光、雷电、法阵、火球、溶解、龙卷风等现成参考工程与贴图 | `D:/MC_VFX_Tools/Effekseer/Sample/` |

> **版本红线**：本工作区使用 `aaa_particles-forge-1.20.1-2.2.3.jar`，底层运行时为 **Effekseer 1.70x**（`EFKE` 格式）。严禁使用 Effekseer 1.8x 新特性导出 `.efkefc`，必须统一通过 `tools/vfx/effekseer_build.py` 调用 1.70e 导出。

---

## 2. 技术路线选型

| 需求类型 | 首选方案 | 适用场景 |
| :--- | :--- | :--- |
| 华丽 3D 粒子 / 刀光 / 法阵 / 溶解 / 冲击波 | **AAA Particles (`.efkefc`)** + **Blender 网格** | 大招、武器斩击、爆发冲击、领域法阵 |
| 绑定实体/方块状态的轻量级持续特效 | **Photon (`.fx`)** | 持续光环、武器常驻附魔气场、状态指示 |
| 实体形态变化 / 召唤物 / 武器骨骼动作 | **GeckoLib / AzureLib** + **Epic Fight** | 召唤巨剑、投射物实体、联动攻击动画 |

---

## 3. 固定 5 步制作流水线

### Step 1：程序化素材准备（贴图 + 3D 网格）
1. **贴图**：优先使用白底+Alpha 灰度图（方便在特效里动态染色），可通过 `tex_gen.py` 或自定义 Python（`Pillow` + `NumPy`）生成：
   ```powershell
   python tools/vfx/tex_gen.py slash_gradient <out.png> --size 256
   python tools/vfx/tex_gen.py seamless_noise <noise.png> --size 256 --seed 7
   ```
2. **定制 3D 网格**（刀光弧面、半球波、螺旋风柱等）：写 Blender Python 脚本，确保 UV 沿运动方向平滑展开并导出 `.fbx`，再转为 `.efkmodel`：
   ```powershell
   python tools/vfx/blender_run.py --script <gen_mesh.py> -- <out.fbx>
   python tools/vfx/effekseer_build.py fbx2model <out.fbx> <out.efkmodel> --scale 1.0
   ```

### Step 2：特效工程构建与编译
- **AAA Particles 路线**：基于 `D:/MC_VFX_Tools/Effekseer/Sample/` 模板或脚本生成 `.efkproj`（XML），统一编译并校验 `EFKE` 文件头：
  ```powershell
  python tools/vfx/effekseer_build.py export <in.efkproj> <out.efkefc>
  ```
- **Photon 路线**：严禁手写二进制 `.fx`，先解包为带类型的 JSON，修改后再打包：
  ```powershell
  python tools/vfx/photon_fx.py unpack <in.fx> <work.fx.json>
  python tools/vfx/photon_fx.py pack <work.fx.json> <out.fx>
  ```

### Step 3：资产自检（禁止“盲交”）
交付前必须逐项确认：
- 产出的 `.efkefc` / `.efkmodel` / `.fx` 文件存在且非空；
- `.efkefc` 头部为 `EFKE`，引用的贴图与 `.efkmodel` 相对路径与目标资源包/模组目录完全一致；
- 生成的 PNG 贴图若支持视觉检查，先读取查看形状与边缘是否干净无硬边。

### Step 4：游戏内接入与测试入口
- 将特效资产放入对应资源包 / `kubejs` / 模组资产目录；
- 同步提供或挂载**一键实机触发测试指令**（例如通过 KubeJS 命令在玩家前方 3 格处释放技能特效），方便用户进游戏立刻验收。

### Step 5：Oculus 光影适配与视觉迭代闭环
- 本工作区启用了 **Oculus 光影**：
  - 使用 **Additive（加法混合）** 时，核心亮度与叠层数量要克制，避免光影 Bloom 下整片过曝发白；
  - 尽量用 **1~2 层核心主形（3D 网格/大主贴片）+ 少量高辨识度副粒子（火花/烟尘/环波）** 替代海量小粒子堆叠，兼顾 PvP 帧率与视野清晰度。
- 用户在游戏内验收后，若提供 `screenshots/` 截帧或 2~3 秒录屏，按实机画面反馈（尺寸、持续时间、颜色饱和度、前后摇节奏）继续微调。
