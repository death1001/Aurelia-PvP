# 掠影步 v1.0.0 实体游戏验收
日期：2026-12-27 北京时间。Minecraft Forge 1.20.1-47.4.10 + Epic Fight 20.14.17。
实际 Windows RTX4060 客户端，隔离测试世界，Embeddium/Oculus 无光影 / ImmediatelyFast / Particle Core / EntityCulling。**未装载 Photon**。无训练场保护模块。不改正式地图、mods、Git。
## 结果
- 纯 Java RulesRegression：698项数学断言通过（单位方向、默认后撤、非法方向拒绝、冷却时间、6 tick边界）。
- Fancy（graphicsMode=1）、Fabulous（graphicsMode=2）两次真实客户端+集成服务端均退出0；每档19个服务端断言（合计38个）。包含默认技能授予、独立普攻与 indirectMagic 基线扣血、真魔法免伤、同tick重复不耗次数、tick5免伤、tick6可受普攻伤害、仙人掌伤害保留。斜向距离 3.9999999999999996 格。墙 x=1，冲前玩家AABB minX=3.199999988079071，冲后 minX=2.0，精确停在外表面。
- 2→1→0，空次数拒绝，99 tick不恢复，100 tick恢复一层，200 tick恢复两层。
- 客户端实际运行 Forge InputEvent.Key 左Alt PRESS/REPEAT/RELEASE 流程（自动化合成，不是手指物理按键）；双视角第二次按下均触发成功。服务器通过网络向客户端同步真实位置与残影；6个0.6667格移动采样可见，终点后无额外位移，重复键事件不消耗次数。每次3个残影，HUD显示1/2→0/2。实拍4张原始PNG，按图形模式分目录。
- Fancy 第一次验收发现 Epic Fight 原生判定错误排除了间接魔法；已修复。Entity.move 在本地 Epic Fight 补丁/服务端实际调用时位移为0，因此改用原版碰撞形状AABB扫掠，并由服务器将碰撞修正位置同步；复测成功。每tick位置校正，高延迟网络的镜头连续性仍需验证。
## 尚未完成的项目
未进行真实多人/高延迟网络、正式发行版Dedicated server实机登录及联机、全部Boss变身模块、四个方向硬件按键实测、玩家退出重登/复活/跨维度真实流程、边境及复杂角落、多种独立技能通过自定义源和直接状态/击退的实测；以上代码路径有守卫或规则，但未冒充已验证。未测试自定义铠甲几何、手持武器残影（目前残影捕获皮肤/四个原版盔甲部位贴图）。环境伤害经仙人掌实测；开发版Dedicated GameTest检查 void/admin 过滤返回false；BYPASS_DODGE代码明确排除，但未执行击杀性质实测。

## Dedicated Forge GameTest（开发服）
使用本机映射缓存中的 Epic Fight 20.14.17，实际 headless ForgeGameTestServer；初次运行 refmap 映射错误，配置官方 SRG→MCP remap 后重试，正式最终日志记录 11/11 断言通过、1 GAME TESTS COMPLETE、BUILD SUCCESSFUL；无 Critical injection failure、无 DEDICATED_SERVER 非法客户端类加载。此为真实无图形开发服测试，不等同发行版专用服务器多人登录。测试源码不在发行JAR中。
