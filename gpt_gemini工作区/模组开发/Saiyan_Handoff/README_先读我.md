# 赛亚人五形态｜Codex 本地接力包 1.1
这是美术资源、动画和实现规格的交接包，不是安装用 JAR；不要把这个大 ZIP 放入 mods 或 resourcepacks。尚无 Java 实现，未宣称在 Minecraft 内运行。仅本地构建，不包含任何仓库操作。

**复制给本地 Codex：** 先读 docs/01_统一玩法规格与本地验收.md 和 docs/02_模型动画接入.md。找出本地整合包已有变身器、队伍判定、Epic Fight 键位与通用伤害接口。不要改原素材。先接基础形态和普通/战斗两种模式，再逐档接 30 个键位动作；每完成一档做单机与独立服务器验证。本包没有部署或推送历史，不覆盖其他人的工作。

|目录|用途|
|---|---|
|originals/|收到的 8 个原件，逐字节保留；原规格中的冲突以 01 的裁定为准|
|editable/|7 个可继续编辑的 Blockbench 工程。清除贴图本机路径、赋予独立工程标识、保留内嵌贴图；5 套人物已补动作|
|src/main/resources/assets/saiyan/|供本地模组读取的 geo、animations 和 textures/entity 目录。选择复制进目标模组；不要把 originals/editable 编入 JAR|
|qa/|资源清单、源件 SHA-256、迁移动作的保留/省略骨骼、已执行的静态测试|
|tools/|prepare.py 从原件重建；verify.py 独立检查。Python 3.10+、Pillow。先在交接包副本运行：python tools/prepare.py；python tools/verify.py|

Windows 下先完整解压，再让 Codex 打开解压文件夹。目标 modid 如非 saiyan，可保留独立资源命名空间 saiyan；在渲染器写对应的 ResourceLocation，而不是随手重命名动画键。资源是协作者提供；未核实对第三方角色的商业/公开再分发授权。
