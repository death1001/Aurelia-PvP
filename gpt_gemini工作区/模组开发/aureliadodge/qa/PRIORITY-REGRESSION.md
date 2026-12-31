# 最高优先闪避（MC 1.20.1 / Epic Fight 20.14.17）

- 保留 Left Alt、方向、体力和重量算法、8 tick 最短间隔、6 tick 无敌及例外来源、残影与空中/地面距离。输入沿只表达意图，只有服务端验资、校验状态并接受后才会终止动作。
- 普通 Epic Fight 出招与闪避均走服务器 animator。闪避借用原 step clip，使用 MainFrameAnimation 的最高动作层；不使用原生位移或第二套免伤。头 3 tick 抑制抢按的普攻/使用，再沿用原设计的追击取消规则。
- 独立动作队列通过两条可选 Forge IMC 注册：`afterstep_permitted_v1` 的 `Predicate<ServerPlayer>` 仅做资格检查；`afterstep_accepted_v1` 的 `Consumer<ServerPlayer>` 在接受后调用一次。注册期间不要访问世界。后者只丢弃施法者还没执行的段和输入；保留已生成的弹体/领域、已扣资源、冷却、真正强制状态。按顺序执行，所有模块必须在同一服务端主线程正确处理。
- 君王蓄力、普通王技、戟的连招缓冲或格挡可让位，已标记的外部禁用不由君王解开。王的大招升空演出、阶段转换与事务未完成仍拒绝。赛亚人 普攻/蓄力/释放/收招退出旧动作，取消待发段，若已进入伤害释放结算则保留超三/超四大招降阶惩罚；变身过程不可中断。均不退款。
- 其他模组中独立的世界效果不是 EF 动作。凝视 C、誓约 C、灭霸 C 等非接入模组的自身定时效果仍执行原有结算；不是“取消所有已经发出的伤害”。目前不改变白钟封技、外部控制、倒地、环境伤害或决斗边界。
- 离线构建生产：各项目 Gradle `--offline build`，闪避不加 QA 属性。联合验收只替换中央临时实例的 dodge 包为 `--offline -PpriorityQA build` 输出的 `build-priority-qa/libs/aureliadodge-1.1.0.jar`，同时挂载本轮君王与赛亚人候选。服务端线程调用 `pvp.dodge.PriorityQA.run(MinecraftServer)`。一次运行，无自启/退出，无用户存档读写。通过标记 `DODGE_PRIORITY_QA PASS`；切勿将 QA 包装入正式 mods。
