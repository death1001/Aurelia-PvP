# 0.4.0-preview 实机验收记录

Windows Forge 1.20.1 47.4.10、Epic Fight 20.14.17，真实 1920×1080 Fancy 客户端；中央轻量测试平地，不复制正式地图。Client 实机 26/26 assertions PASS；纯几何 10084/10084。对应日志 run-1-bb8a837000f04a29883a59e892a1c998/client_launch.log 与 disk_postflight.json，geometry-v4.log。运行正常退出 0。

- GUI2：336×178；GUI3：504×267；GUI4：672×356。保持旧的 GUI2 基准，原生放大倍率 1/1.5/2；快捷栏及右上小地图不被覆盖。左侧原生固有技正确保留。
- 六槽只画真实图标与当前按键，按组边框区分；技能冷却暗化无数字。武器切换到 Excalibur 时无不相关资源徽章。空职业槽保持为空。
- 青龙首次接收服务器同步 0/3，服务端 QA 通过真实 State.gain 形成 2/3 并收到真实包；Z 按键触发实际武器冷却。职业 B 使用真实服务器 override/元数据注入 CD fixture，并非完整伤害实战。
- 真吸收 +55，超过40普通血上限；真实魔法伤害后吸收减少，验证数值分段与消失。只在有效 HUD 时隐藏原生血量、护甲、饱食、耐力重复项。
- 君王由真正的服务端 Transformation.begin/end 完成变身与还原。QA 服务端 Regalia 设实际 60% HP 和 SUN=5；接收者快照为真实权威 HP 420.00003，按原 CrownHUD ceil 显示 421/700；日权显示5/8。顶部仅去重 HP、日权，真实阶段/韧性/核心/F8卡片保留。
- 连弩真实服务端 tryFireHeavy 消耗弹药从6/6降至4/6，充能进度0.125，随后真实恢复6/6。
- 实机 GLFW 窄窗、非战斗、创造、背包界面、F1 检验；不会遮挡其他原始状态和菜单。
- 6张导出的实拍 PNG（HDR/无二次绘制）保留：HUD-v4-01-gui2.png 至 HUD-v4-06-starbolt-resource.png。Library 副本已交付。退出后清除隔离运行目录约62,750,496B，postflight ownership_marker_removed=true，cleanup_error=null。

## 验收边界
当前 v4 真实游戏验收仅上述精选配置，并非全整合包或真人多人延迟验收。其他可选桥接 Ea/CrescentBow/LumenStaff/Alex/SwordMagic/Captain Shield/Thanos/Saiyan/Taotie 与其他 ClassSkills override 仅已审查实际 JAR/接口/原图标，未逐技能实机；不认识的复杂状态保留原 HUD。君王猎人侧没有接管。当前版本 Fancy 实测，未对 v4 独立跑 Fabulous 或 Photon；不要求 Photon/DH，不复制正式存档。
生产候选不包含任何 QA 入口，未安装正式版。