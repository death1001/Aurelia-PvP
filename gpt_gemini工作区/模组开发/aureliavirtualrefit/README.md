# Aurelia Virtual Refit 1.0.0

Minecraft 1.20.1 Forge 47.4.10 / TaCZ 1.2.0-hotfix2。仅针对 Aurelia-PvP 游戏玩法：手持 TaCZ 游戏物品，按 I 打开原装配界面，点右上相应部位，右侧的兼容项目不要求背包拥有配件。原分页、预览、模型、适配器与变体机制均保留。左上属性表正常；沿用独立 aureliarefitui 修复，不干预 Epic Fight 的战斗模式自动切换。

每次成功装配默认冷却 40 游戏 tick（20 tick=1秒），可以在该世界 serverconfig/aureliavirtualrefit-server.toml 的 cooldownTicks 调整1–200。只允许当前主手、当下活着非旁观、非其他容器内、有同一服务器选中物品会话令牌且符合 TaCZ 原生允许类型/物品规则的请求。射击冷却、拉栓、装填、瞄准或切换动作中拒绝。虚拟配件沿用 TaCZ 原生 VirtualOemAttachment 标签，存入本体 NBT，不是发给角色的真实物品；换装或移除不发物品。有真正旧配件时先确认空余槽，退回一次再修改，否则拒绝；不消耗背包库存。原生三个装卸消息由服务器阻断，避免绕过该机制，包括客户端只改显示和直接旧协议操作；原有变体、适配器原生逻辑未改变。原生弹匣变更仍按 TaCZ 既有卸弹逻辑处理。

运行时同时需要客户端与服务器安装此 mod；同版联机协商必须满足。旧存档不用迁移，虚拟标记兼容该 TaCZ hotfix2 的原生标记。回退退出客户端和服务器后移出同一个独立 JAR；已有虚拟配件仍由原版本识别为虚拟，不做实物退还。不要改写第三方 JAR。

## 源码构建
执行 Windows PowerShell: .\build.ps1 -Instance "PCL实例绝对路径"。需本机已有 JDK17、ForgeGradle SRG 缓存、当前版本 TaCZ、Epic Fight 与 Forge 及依赖库。更换机器调整 JDK 路径。无联网下载。生成 aurelia-virtual-refit-1.0.0.jar；不包含任何 QA 脚本。