# 君王联机边界修复（Forge 1.20.1 / EclipseKing 1.0.7）

## 运行规则

- 进入王权决斗时，场外晋阶动作不锁住决斗操作。已过吼声帧的阶段保留；未过吼声帧的目标保留，脱离决斗后按原时机再过渡，不提前晋阶。决斗内的 100 HP 不触发场外阈值。
- 只有已提交的讨伐君王事务允许携带意外进入未装备槽位的普通物品；选槽、持戟、四甲、光标、合成格、容器和绑定事务仍校验。服务端发到副手的普通物品在讨伐资格检查时退入背包；背包满按原版掉地。随身非绑定物不重复发放、不生成替代装备。绑定异常维持严格回退，普通训练变身恢复规则未改。
- 原版箭的 `AbstractArrow.playerTouch → tryPickup → Inventory.add` 不走普通掉落物拾取事件。本修复不与每种外部发物来源分别耦合。

## 离线构建与实机入口

从模组目录，使用本机 JDK 17 和 Gradle 8.8，`$g` 为 gradle.bat：
```powershell
$w = 'run/duel-audit-20261230'
$api = (Resolve-Path '../pvpbattle/build/classes/java/main').Path
$common = @('--offline','-I','tools/duel_edge_audit.gradle',"-PjudgmentBattleApi=$api")
& $g @common jar compileGameTestJava
# $base 是修改前 EclipseKing 正式 1.0.7 JAR（SHA 见下方），不是重新编译的整包。
& ./tools/package_duel_edge_audit.ps1 -BaseJar $base -AuditOut $w
& $g @common -PkingAuditProbe jar
& ./tools/package_duel_edge_audit.ps1 -BaseJar $base -AuditOut $w -Probe
```
中央隔离实机挂 `$w/qa/eclipseking-1.0.7.jar`，由整合测试从游戏主线程调用 `pvp.eclipseking.KingAuditProbe.run(MinecraftServer,ServerPlayer)`；必须看 `[AUDIT_PASS] KING_DUEL_EDGE`，不能只看进程退出码。探针用临时 FakePlayer 不加载正式存档。也可通过上述 Gradle init 提供的可选 GameTest `duelAndCargo` 重用同一组检查。正式构建不包含探针。

## 交付保护

基于旧正式包 SHA-256 `FAE07B6AE5F41A025278AFE6E184AD09FC04273FE4370100CF3DF488DD7E4E05` 制作增量，逐条校验全部 ZIP 条目。白名单仅已 reobf 的 `Regalia.class`、`Transformation.class`、`RaidLink.class`。内容未变的条目（含客户端、HUD、GL、网络和美术）来自原正式包，不随工作区的其他未验改动发布。探针版相对清洁候选只多一项 KingAuditProbe.class。版本号、兼容协议和数值均未调整。
