# Aurelia Virtual Refit 1.1.0

Minecraft 1.20.1 Forge 47.4.10 / TaCZ 1.2.0-hotfix2。仅针对 Aurelia-PvP 游戏玩法：手持 TaCZ 游戏物品，按 I 打开原装配界面，点右上相应部位，右侧的兼容项目不要求背包拥有配件。原分页、预览、模型、适配器与变体机制均保留。左上属性表正常；沿用独立 aureliarefitui 修复，不干预 Epic Fight 的战斗模式自动切换。

每次成功装配默认冷却 40 游戏 tick（20 tick=1秒），可以在该世界 serverconfig/aureliavirtualrefit-server.toml 的 cooldownTicks 调整1–200。只允许当前主手、当下活着非旁观、非其他容器内、有同一服务器选中物品会话令牌且符合 TaCZ 原生允许类型/物品规则的请求。射击冷却、拉栓、装填、瞄准或切换动作中拒绝。虚拟配件沿用 TaCZ 原生 VirtualOemAttachment 标签，存入本体 NBT，不是发给角色的真实物品；换装或移除不发物品。有真正旧配件时先确认空余槽，退回一次再修改，否则拒绝；不消耗背包库存。原生三个装卸消息由服务器阻断，避免绕过该机制，包括客户端只改显示和直接旧协议操作；原有变体、适配器原生逻辑未改变。原生弹匣变更仍按 TaCZ 既有卸弹逻辑处理。

运行时同时需要客户端与服务器安装此 mod；同版联机协商必须满足。旧存档不用迁移，虚拟标记兼容该 TaCZ hotfix2 的原生标记。回退退出客户端和服务器后移出同一个独立 JAR；已有虚拟配件仍由原版本识别为虚拟，不做实物退还。不要改写第三方 JAR。

## 源码构建
执行 Windows PowerShell: .\build.ps1 -Instance "PCL实例绝对路径"。需本机已有 JDK17、ForgeGradle SRG 缓存、当前版本 TaCZ、Epic Fight 与 Forge 及依赖库。更换机器调整 JDK 路径。无联网下载。生成 aurelia-virtual-refit-1.1.0.jar；不包含任何 QA 脚本。
## 1.1.0：金箱狙击类游戏物品
手持物品 → 默认 I → 镜位。仅对金箱三个注册类型为 sniper 的游戏物品，首屏把三种已有高倍率镜提前（标准变倍、固定 8×、高变倍）。原生配件索引、白名单、裸枪掉落、拆卸与 40 tick 设置不变。紫箱 SKS 注册类型是 DMR，不受本次优先显示与伤害调整影响。倍率以实际显示资源的 zoom 数组为准，而不是文件名。

Minecraft 服务器端按当前命中、距离衰减、附件和既有游戏配置计算后，M700 ×1.25、SVD ×1.20；金箱 AWP 不动。调节世界 serverconfig/aureliavirtualrefit-server.toml 的 [chestSnipers] 节 m700、svd、pvpFraction；无须手动改玩家存档或重置世界。玩家对玩家新增的伤害以目标最大 HP 的 90% 为上限（护甲前、一发的合计，非独立给各段封顶）；既有伤害本身超过此线的，保留旧值不继续加强。由此保留已有的 AWP 高伤，以及低血量上限、无甲时本就致命的 M700 爆头，不新造秒杀阈值。对怪物不套 PvP 增量封顶。原有独立 TaCZ 结算不叠加职业、物伤或 RPG 随机暴击。未调整其他物品、弹道、箱子概率或配套弹药。所有数值都是 MC 游戏单位。

离线构建见上。qa/build-qa.ps1 -Instance <实例> 与 qa/run_qa.py <全新 QA 输出目录> 是测试专用探针和受锁保护的中央轻量客户端入口；不要将 input-qa.jar 放在正式 mods/。切回 1.0.0 时退出游戏，以原 JAR 替换 1.1.0；已有的虚拟配件标记兼容旧版。