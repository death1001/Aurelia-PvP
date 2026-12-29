# 蚀日王冠 · 赝品 / 玛尔迦双奖池

- 真品：`eclipseking:authority` 不变；赝品：`eclipseking:authority_replica`，普通 `Item`，与原冠共用同一模型，拥有相同稀有度与堆叠限制，无佩戴接口、属性、技能或使用效果，无法启动加冕。
- 赝品可在战斗创造标签中获得，也可 `/give @s eclipseking:authority_replica`。真实冠仍走原有的佩戴/80 tick 加冕路线。
- `MalgaCrownReward` 在服务端、Forge 正常可取消掉落流程内，仅按 `malga:ashen_grand_duke` 精确实体 ID 并核验合法生存玩家的死亡归因。随机 `nextBoolean()` 只添加一顶真品或赝品；并保持其他战利品。玩家来源含投射物的攻击者及最近有效伤害归因，不包含创造、旁观、FakePlayer、管理 kill、虚空销毁、无归因环境致死、无掉落规则。通过持久化 `eclipseking:malga_crown_settled` 防止同一实体死亡重复发放。
- 没有 Malga 时事件不会匹配，不需要链接 Malga 类。正式 Malga 和未安装的第二批 VFX 原件均保持不动。无新增依赖、无修改君王技能和数值。客户端 HUD 0.5.0 追加赝品的单一精确 ID，按非武器轨道展示统一战斗面板，避免误隐藏，保留射击 HUD 原有逻辑。
- 使用 `tools/replica_smoke.ps1`，以 Gradle -I tools/smoke.gradle -PwitnessBuildDir=run/build-replica-witness jar 构建独立 witness；在共享中央隔离平地、正式渲染栈/无光影双画质运行，严格检查日志 PASS，不触碰正式存档。
- 测试 24 次正式 Duke 的真实服务端伤害死亡事件、每尸体一顶且重复结算拒绝、已结算 NBT 重新加载不再掉落、20,000 确定性随机样本、管理员 kill/丢弃、无关实体、游戏规则、所有者投射物、创造攻击；真实客户端双模式右键、强制头槽、原真品加冕及解除、HUD 和图标模型一致、中文 tooltip。没有多人实服/正式地图的死亡试验，没有模拟网络延迟。

## 验收结果 2026-12-29

- 正式同构 Fancy、Fabulous 两轮均 `REPLICA WITNESS PASS checks=134`，总 268 条；各 24 真实死亡的抽样结果均 12 真/12 赝；固定种子 20,000 次为 10,002 真、9,998 赝。双方模型烘焙顶点、各视角变换、粒子图集 ID 完全相同；库存中文 tooltip 确认。两轮框架均返回 0，运行目录已删除；去除无意义单帧与测试构建目录。`run/replica-qa-115818/` 保留两轮日志、精选截图、磁盘验收及候选哈希。
- 正式 King SHA256 `64A93A537913AA7C6B0B75458369B8E97C122976B1B35AE723219D92B6E8B5EA`；战斗 HUD SHA256 `34ADC76E63DD8B423DA09A28CFE59A2C7F37712A702BFA97FAD7952590982BE9`。原版本在 `backups/replica-crown-20261229-120103`，无测试类新增至正式 JAR；HUD 除 MorpherItems.class 完全不变；Malga 原 SHA 与 forge2 候选 SHA 未改变。
