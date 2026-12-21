# Aurelia · 誓约胜利之剑 1.3.0

Minecraft Java 1.20.1，Forge 47.4.10，Java 17，网络协议 6。使用 /give @s excalibur:excalibur 获取。主手持剑时使用 Z、X、C。Epic Fight 20.14.17 为可选依赖。

## 默认战斗设置

实际数值由存档 serverconfig/excalibur-server.toml 决定。升级客户端特效不会重写存档配置。

- Z 风王铁槌在 15 格、100° 水平扇形内即时判定，垂直容差 2.6 格，基础伤害 21，冷却 64 tick。风刃推进和拖尾仅供显示，命中后才播放碎晶、音效和短促镜头反馈。
- X 阿瓦隆默认格挡窗口 14 tick，落空冷却 140 tick。成功格挡后显示剑鞘与屏障并清空冷却。6 格内反击基础伤害 12。远射格挡不触发远距离反伤。
- C 誓约光波在蓄力时跟随瞄准，松手或满 60 tick 时定向。每 20 tick 提升一段，默认半径依次为 6、9、12、15 格，长度依次为 42、63、84、105 格。以每 tick 8 格推进，推进完成后持续 40、80、120、160 tick，每个目标最多受到一次基础伤害 36。冷却 360 tick。切手取消蓄力不退还冷却。

## 开发与验证

使用 gradlew.bat clean build，成品位于 build/libs/excalibur-1.3.0.jar。使用 gradlew.bat runGameTestServer 运行世界测试，增加 -PtestEpic 可加载 Epic Fight 并执行动作断言。python tools/check_jar.py 检查成品资源。旧版本的 ART.md 和 TESTING.md 保留历史记录，当前参数以本页与代码为准。
