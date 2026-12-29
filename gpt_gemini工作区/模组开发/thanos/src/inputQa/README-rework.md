# 玩家灭霸正式版回归探针

仅用于 QA 包。使用 -PthanosInputQa 编译，以 -Dthanos.rework.qa=true 启动中央隔离客户端；不启用旧 thanos.input.qa。中央启动器 --dual-graphics，另加载候选 aureliacombathud 和正式 starbolt，--replace-prefix photon-。不要在正式世界运行：探针会在一次性平地放测试墙，生成靶牛，操作测试玩家物品并触发测试死亡。

每种画质依次验证普通模式/主手变身器、Epic Fight/主手剑与副手变身器（潜行使用），按键及服务端录像来源明确：进出变身走客户端真实使用入口，VBR 以 ClassSkills 的 C2S 槽位包发送，ZXC 使用模组 C2S 包。冷却、伤害和库存均读整合服务器上的 ServerPlayer，不从动画推断结果。50+项检查包括友军、墙后、穿墙限制、重按、武器优先、攻击属性、旧 NBT 重载、死亡掉落和两种 keepInventory。假玩家只用于阵营分流；不模拟跨机器丢包/高延迟。实际真玩家手感、第三方未注册技能物品仍要额外实测。

验收判据是每个画质的 client_launch.log 出现 THANOS_REWORK_QA_END 且 failures=0、无 ABORT、正常退出，而非只看启动器返回码。收工保留少量一/三人称代表图及两份 disk_postflight。