# Aurelia-PvP 赛事统计 1.3.2 / API v1

面向单机开启局域网和独立服务端。全部在逻辑服务端记录；无外部上传、网络包、额外实体或数据库。关闭游戏后也可阅读本地数据。默认开启，位于实例根目录 `aurelia-match-stats/`，并非地图存档内。`config/pvpbattle-common.toml` 中 `[statistics] enabled=false` 完全停用（当前未完结统计自动放弃）；`retainMatches` 默认100、5–200（变更后新进程/写入器生效）；`balanceRevision` 在同模组版本改伤害或技能配置时改一次。可安全删除统计目录（应先关闭游戏避免正在原子写入），不影响比赛进度。`/matchstats` 仅房主/OP显示内存写入状态，不读取磁盘。

## 指标口径
- 分母：真实游戏已登记参赛玩家/局；观战、创造、训练以及比赛外事件不计。每局每武器按唯一有效使用者计一次；高频攻击的 use_events 是有效结算次数而非点击或持有。选用率 = 该武器用过的参赛人次 / 同版本同结果组全部参赛人次。只统计有可靠武器来源的玩家对敌方参赛者或合法Boss的真生命/吸收损失（以及未来武器显式成功动作API），不中的挥空、普通无目标测试、拿起、装备、背包持有不计。普通小怪不纳入这张PvP选择榜。
- 击杀数 = 真实玩家死亡（ServerPlayer.die完成），允许真实复活后的再次死亡；finalKills是当时不允许自然复活的终结事件，不等同永久不能被后续合法复活卷轴救回。训练假死、取消的死亡、重复回调不计。真实致死伤害与同tick同一来源一致才归因，绝不借用原生最后攻击者历史。来源可靠但武器不明为unknown；环境、强制处决、情侣联死、无法可靠归因另计unattributed。击杀率是该武器至少击杀一人的使用者/该武器使用者；击杀占比以有合法归因的总击杀为分母，绝非爆头率、命中率或伤害倍率。
- Boss：官方祖蓝、白夜、玛尔迦场地里的正规Boss（祖蓝友方mini不计），合法参赛者首次实际损失HP开始计时；服务端tick为单位，原生重置/脱战、卸载、无可靠完成归因分别记录abandoned，比赛结束尚未完成为unfinished；只有已确认击杀计入耗时，平均为完成tick/完成次数/20。没有发生任何实际伤害的敌人出现、仇恨唤醒、挥空不算首次接战；指令杀和环境杀不冒充成功讨伐。服务器卡顿时现实秒数可能高于游戏tick换算。
- 变身：自然成功激活，不记录获得物品、失败、解除或OP指令。每位玩家每种变身每局分母最多一，曾经实际使用即计（不要求最终仍维持变身）。分子是使用过且其队伍获胜的玩家（普通队伍包括早先战败但队伍获胜的原成员；君王和讨伐队、情侣按原本结束判定）。无胜者、平局、提前结束不混进胜率；弃赛独立记录并排除。君王即位、灭霸、浩克、钢铁侠、美国队长、小丑、蜘蛛侠、饕餮、赛亚人权威事件适配；未安装的新DIO不伪造数据。其他模组需明确注册。胜率是玩家-局比例，不是独立队伍样本或跨局某个人的胜率。
- 版本：记录聚合规则版本和已加载模组版本、赛局规则与手动balanceRevision的SHA指纹。不同版本/规则及正式胜利、平局、无胜者、中止等结果单独汇总。同版本字节码/外部未纳入的平衡配置变化要手动递增 balanceRevision。不会自动修改武器与数值。

## 接入新内容
`MatchStats.API_VERSION=1` 与 `MatchSources.API_VERSION=1`，可选依赖并在 common setup 时注册真实物品/特定唯一最终伤害源/专属投射物：`MatchSources.registerItem(id)`、`registerProjectile(entityType,weaponId)`、`registerDamageType(damageType,weaponId)`、`registerSkill(skillId,weaponId)`。最后一种配合 `CombatReadability.register(Skill)` 与原生同步 hurt 调用附近的 `try(var scope=CombatReadability.hit(caster,victim,skillId)){victim.hurt(...);}`；不应在tick、持物变化、C2S客户端事件上报告使用。独占成功非伤害动作可在真正服务端执行后调用 `MatchStats.weaponUse(player,"namespace:weapon")`；新变身在真实成功激活后调用 `MatchStats.transformation(player,"namespace:device")`。Boss注册 `MatchStats.registerBoss(type,serverSideEligibility)`，谓词必须轻量并排除训练、召唤友军、非法场地；在确认自然重置时调用 `MatchStats.bossReset(entity)`；正常真实承伤/死亡/卸载自动接通。所有API仅主线程合法赛事生效。未知来源必须保留未知，不从手持、物品名称、技能动画猜射弹来源。

## 资源及输出
主线程只进行事件驱动有界记录；无逐tick玩家/世界扫描，只有既有START边界检查极少数同tick待验证事件；每局最多256参赛键/512武器ID/96变身ID/64Boss类型/128并发Boss尝试，异常超额记录丢弃计数或溢出桶；一份不含姓名、玩家UUID、队伍身份、坐标和聊天的不可变计数快照进入容量8非阻塞队列。独立单写线程原子保存 `match-[随机局ID].json` 与 `summary.csv`，滚动保留最近100局；`recent-match-ids.json` 保留最近1024个随机局ID用于防重放。队满或写入失败仅日志/状态告警，不阻塞战斗；CSV失败后下一次写入重算。开启/关闭局域网世界之间复用同一个写入器进程，JVM退出钩子在独立线程最多等待1.5秒排空，不阻塞服务端主线程。异常强制关闭或掉电可能丢失尚未写完的最后一局。CSV中`group_participant_slots`、`group_deaths`、`group_attributed_deaths`是直接分母，`weapon_user_rate_pct`、`weapon_kill_share_pct`、`unique_user_kill_rate_pct`、`transformation_win_rate_pct`、`mean_completed_boss_seconds`为直接汇总指标。无数据/分母0留空，unknown/overflow武器的选用率与使用者击杀率也留空，击杀贡献仍展示。普通箭无可靠原始武器ID，明确未知；特定技能可选适配缺失或版本变更时按未知退化。所有输出均仅游戏内匿名数值。

## 2026-12-30 验收与正式上线
- 纯Java有界聚合/原子导出/故障恢复共36项全通过（本次复测10万重复事件约73ms，首次47ms）。
- 轻量平地实际客户端高画质：41个Boss检查、12个正式来源检查、21次主验收断言（等待CSV期间4项重复），全部通过。首轮模拟玩家攻击未触发取消夹具，修正真实取消入口后通过；第二轮实际client_rc=0，中央视觉工具因无PNG返回1，数据任务以STATS_COMPLETE与实际输出为验收，不为图片多开实例。
- 10万次真实收集门控微基准：启用2.9436ms、禁用2.2477ms（首轮4.2091/4.2252ms），只测本地门控分支，不是全服务器TPS。启用后主线程事件聚合，有界队列搬运，磁盘JSON/CSV在单独后台线程；不会每tick写盘或发送网络。
- QA模拟局JSON 1060B、CSV 1194B。真实局大小随武器/变身和Boss种类变化，单局格式受有界计数约束。样例仅Library：libfile_661518be41b8819199620ce7ddc15b4d / libfile_b8d079d1907c8191a1bf577eb34b1b3a，不写入正式统计目录。
- 正式训练维度在平地QA中不存在，已明确跳过，训练排除由真实比赛登记/Overworld/战斗区域与状态检查保证，尚无实际训练维度与外网多人延迟测试。Boss的真实原生伤害/复位/击杀测试同tick，非零战斗计时边界已由纯模型断言覆盖。未单独触发所有变身器，仅浩克实际成功/失败/命令/退出；其余八类正式签名与版本门控已核对，缺失来源返回未知。
- 正式pvpbattle-1.3.2.jar SHA256: 59630E0DBA9A09918C6A888A6514C324829F012F0A2F8CBF610C6CC90AA994B5。源文件与实际QA JAR逐非空正式条目哈希完全一致，正式包没有3个测试类。其他114个正式JAR逐一回读哈希不变。旧1.3.1备份 backups/match-stats-before-20261230（SHA C381F631AEC2E21A50A4E83E1C7B85131913FEA61A0DF45BDD81603BC918AD6D）。客户端服务端建议均更新；协议13不变。未改变任何伤害/掉落/比赛规则，无Git推送。

