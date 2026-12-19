# 美术交接：誓约胜利之剑
不含原作提取素材，不依赖光影、外部音频或额外美术包。
- 武器 ID：excalibur:excalibur。assets/excalibur/models/item/excalibur.json 当前使用原版 handheld 持握变换，32×32 透明像素剑，左下握柄、右上剑尖。可替换为原版元素 JSON，留足第一人称视野；带显式 elements 的模型不要继承 generated 或 handheld，另设 display 和左右手变换。
- assets/excalibur/textures/item/excalibur.png：银白刃、金护手、深蓝缠柄。tools/placeholder_art.py（Pillow）可重新生成全部四枚原创 PNG。
- textures/gui/{wind,avalon,light}.png：32×32 RGBA，风弧、盾形剑鞘、纵向光流三种轮廓。HUD 根据真实绑定键和服务端冷却覆盖，不将文字烘入贴图。
- 当前特效由服务端使用原版 dust / sound，入口为 Magic.sweep、guard、paint，没有另行注册的粒子图集。后续批量客户端渲染可替换视觉层，不能让材质扩大或遮挡命中边界。X 的震屏只发给被反击玩家，不晃全场；局部相机 roll 不改变瞄准输入。
- C 的预警轨迹与光波共享起点、方向与三格半径；施法时已在 5 格内可见地表绘出边界点；美术可强化这段地面投影但不能拿地面位置代替三维命中。低特效客户端应保留预警。

见 [动作编辑与导出说明](art/ANIMATION.md)。本次骨骼动作可与同一物品 ID 的独立美术资源包组合。
