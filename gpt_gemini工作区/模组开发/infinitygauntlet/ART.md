# 美术占位交接｜Aurelia 无限手套

现有贴图均为本工程原创的临时像素图，可直接加载；不是缺失纹理，也未打包影视、第三方模组或网络素材。注册 ID 和文件名是稳定接口。滤镜默认 Minecraft 像素最近邻，不需要安装建模软件。

## 物品与实体

资源根：`src/main/resources/assets/infinitygauntlet/`。下表为相对该目录的完整路径。物品栏七件分开，不要将六颗石头合并进手套贴图作为玩法状态。手套现有宝石色点只是装饰，实际收集判定来自背包。

|中文|注册 ID|模型 JSON|PNG|
|---|---|---|---|
|无限手套|infinitygauntlet:infinity_gauntlet|models/item/infinity_gauntlet.json|textures/item/infinity_gauntlet.png|
|力量宝石|infinitygauntlet:power_stone|models/item/power_stone.json|textures/item/power_stone.png|
|空间宝石|infinitygauntlet:space_stone|models/item/space_stone.json|textures/item/space_stone.png|
|现实宝石|infinitygauntlet:reality_stone|models/item/reality_stone.json|textures/item/reality_stone.png|
|灵魂宝石|infinitygauntlet:soul_stone|models/item/soul_stone.json|textures/item/soul_stone.png|
|时间宝石|infinitygauntlet:time_stone|models/item/time_stone.json|textures/item/time_stone.png|
|心灵宝石|infinitygauntlet:mind_stone|models/item/mind_stone.json|textures/item/mind_stone.png|
|现实帷幕|infinitygauntlet:reality_wall|由 client/WallRenderer.java 绘制双面矩形，不读取物品 JSON|textures/entity/reality_wall.png|

- 手套和宝石：现为 **32×32 透明 RGBA PNG**，可同名替换 16、32 或 64 像素方图；边缘留 1–2 像素透明空隙，图标用轮廓和色相双重区分。手套模板使用 `minecraft:item/handheld`，宝石为 `minecraft:item/generated`。只换图无需改 Java；若改成立体手套，可用自制 Blockbench Java 版物品 JSON 同名覆盖，并补齐该 JSON 自己引用的贴图。此版本没有穿戴层和手指骨骼动画。
- 帷幕：现为 **64×64 RGBA**，中心保持半透明以便瞄准，外框纹理更亮。渲染时拉伸到 3.2×2.7 格；判定盒不随贴图改动。只改图不会影响碰撞、穿行、期限。
- 中文、英文：`lang/zh_cn.json`、`lang/en_us.json`。不要重命名 `item.infinitygauntlet.*` 或已有消息键。
- `tools/make_placeholders.py` 可重新生成当前 8 张图；它会覆盖同名 PNG。已有自制美术时不要运行。构建并不会运行此工具。

## 粒子与音效

现版**没有**未填的音频/粒子文件：暂用 Minecraft 内置事件或 Forge 服务端带色 dust；没有隐藏的 .ogg 依赖。色板定义在 `Stone.java`，粒子入口在 `Fx.java` 与 `Effects.java`。

|场景|占位视觉|当前声音事件|
|---|---|---|
|力量/震碎|紫 #A454FF 预告和扩散扇面|minecraft:block.beacon.power_select；minecraft:entity.generic.explode|
|空间/折门|蓝 #448AFF 双圈门框|minecraft:block.beacon.activate；minecraft:entity.enderman.teleport|
|现实/易界|红 #F04767 的半透明菱形幕面|minecraft:block.amethyst_cluster.place|
|灵魂/护魂|橙 #FFA33B 印记，触发时碎光|暂不播放额外声音|
|时间/回刻|绿 #4DE99A 锚圈、人形光尘与回溯火花|minecraft:block.amethyst_block.chime|
|心灵/显念|黄 #FFDC56 宝石；私有快捷栏文字显示方位、距离、移动方向，不给敌人发轮廓|minecraft:block.amethyst_block.chime|
|响指|入选者白色末地烛光粒+一次暗响|minecraft:block.respawn_anchor.deplete|

如果要给手套**独立定制声音**，建议预留 `sounds/snap.ogg` 和 `sounds.json` 的 `snap` 项；还需在 Java 注册 `infinitygauntlet:snap` 并把 Fx.snap 的调用切换为该事件。宝石的推荐键为 `cast_power`、`cast_space`、`cast_reality`、`cast_soul`、`cast_time`、`cast_mind`（对应 `sounds/cast_*.ogg`）；仅放音频不生效，不要替换全游戏共用的原版音效。空间位置声音优先使用单声道 Ogg Vorbis。

自定义粒子也需注册 ParticleType 及仅客户端 Provider；例如 `particles/space_gate.json` 的 textures 项指向 `infinitygauntlet:space_gate`，对应 `textures/particle/space_gate.png`（建议 16 或 32 正方形透明 PNG）。上列所有未来路径均为约定，不是当前已接入素材。

## 不重编替换图

资源包根目录创建 `pack.mcmeta`：`{"pack":{"pack_format":15,"description":"Aurelia Infinity artwork"}}`，将上述 assets 路径原样放在 `assets/infinitygauntlet/` 下。打包时 `pack.mcmeta` 在 ZIP 第一层；在客户端选择资源包后 F3+T 刷新。不需要修改服务端 JAR。要永久纳入工程，替换源文件并重新构建即可。
