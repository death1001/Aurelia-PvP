# 玛尔迦 0.8.0：正式索敌热修（与第二轮特效分开）

## 行为：只修改服务器索敌、追击、脱战
- 正式王庭圆形战斗边界半径约51格，四实柱安全台延伸至约58格，原 battleRadius 59。旧代码要求玩家持续位于 Arena.inside（圆半径51、垂直±5，柱台例外），离开立即移除；所有玩家不可见200tick（10秒）则回满，失去 focus 也瞬间复位。原原生寻路属性 FOLLOW_RANGE 48格、目标复核20tick。
- 新逻辑：合法玩家首次造成真实伤害才入威胁名单；横向准入72格、纵向±12格；实际参战者已登记后保留80格、纵向±16格。未攻击的路人、创造/观战/已死亡/异维度不是目标。既有七类技能、连招动作、伤害、冷却、视线要求、法术范围不改。
- FOLLOW_RANGE=80，最多每10tick重选，保持已存在的可用路径而非每tick重建；受阻尝试附近角度，短暂无路径/视线遮挡不清空仇恨、不回血。Boss主动导航目标限中心60格内，64格横向硬防越界（纵向±6）；超过只纠正至附近合法区域，不为施法回中心。
- 只在全部合法参战者均离开保留范围、死亡或离线连续600个已加载服务端tick（30秒）才脱战、恢复1200真HP并回王座。旧 disengageTicks=200 属旧不可见规则，此热修不再以LOS计时。中途有效参战者恢复立即清除空场计时；死亡/异维度/离线者需重新实际伤害登记，仍有参战者/空场宽限期间不会复位。暂时走出边界但未退出、死亡的在本次战斗可继续。
- 活跃战斗 NBT 保存实际HP、已登记 UUID、威胁、阶段与技能冷却；加载时重新连接有效玩家对象。旧版存档只有 returning 标记且受损、没有名单，升级保留受损HP并给30秒重新参战窗口；不伪造目标。旧遗存首次固定血量迁移仍按原代码。
- 原掉落桥在 EclipseKing，非本次变化；Boss实体ID、1200真HP、技能数据、王冠50/50、所有渲染资源维持。未触正式存档。

## 可重现构建
原正式 malga-0.8.0.jar SHA256 ADF359F4FAE0610AB6A6A9ADC45F65EEC306FC8384EEF0513B5EA8A7A652095E；暂停的 releases/malga-0.8.0-forge2-candidate.jar SHA256 9613C0959F74DC50218B6991C29863E087BB667742D7E67CC6415A1FD4D8732E。两者 Duke、Threat、Arena、Tuning、Encounter、Vitality 字节一致；暂停工作区无修改 Duke 隔离重编与正式三 Duke 类逐字节一致：
- Duke.class F3FFC010FC74A46F70E07B6A9FE57E3FB677DD37F1A57607314827F721584685
- Duke$Threat.class E181E0083478A2854051540F4C4C2FFCF4D4960C347E854B647B9698D36B31DA
- Duke$1.class 75F9DC1F4B4E867BBF9FC8A6B563BCA8770AE50DFC365917292920ABB795B14D

暂停特效源工作区不应被覆盖或误推进。热修完整 Java 源为本目录 Duke.java，明确仅此源替换。重新启用第二轮 VFX 时，应将此 Duke.java 合并正常主源并验证，禁止未获批准安装 forge2。项目 build/aggro-source/java 独立暂存复制正常 src/main/java/pvp，用本目录 Duke.java 覆盖暂存副本的 pvp/malga/Duke.java；运行 gradle --offline -I aggro-patch/compile.gradle jar，aggro-patch/assemble.ps1 -FormalBaseline <ADF359F4...原完整正式Jar> 从原正式包组装，仅替换三个 Duke 内部类，验证其余所有 Zip 条目逐一 SHA256 相同。不要直接安装隔离编译整包（它含暂停 VFX 资源）。
候选 releases/malga-0.8.0-aggro-candidate.jar，SHA256 ED7A3B272C4B074518F9A4D6B50F5DC919BAB49097CD6F3A18EF2CCA75109791。
QA 源在本目录 witness；gradle --offline -I aggro-patch/witness.gradle jar，再运行 smoke.ps1。中央轻量实例独占锁，无 Photon、无正式图副本；QA 源/驱动不进入候选。

## 2026-12-29 验收
真实 Forge 渲染客户端 + 真实集成服务端，两个独立 UUID 的注册 ServerPlayer 通过内存协议连接（不是两个真实远程玩家）。平地按正式王庭51/59范围与柱体障碍构造，实际受击、原生寻路、真实死亡/退出、NBT 保存重读、日志和截图。Fancy 60/60，通过实际62+格投射物入战、77格与+15纵向保留、未参战73格拒绝、+13垂直拒绝、260tick不可见不脱战、合法目标切换、真实死亡、近战/远程/八柱/天坠全部7技能偏离中心实际触发、600tick完整空场恢复、宽限中途重新进入、1200真HP与外部旧血值、路人20/20等。记录 build/aggro-evidence/fancy-130321，实际客户端退出0且独占运行目录自动清理。未实际验证三真人远程高延迟、正式地形的每条路径、全量服务器模组联动；未将模拟等同真人。

## 正式部署
北京时间2026-12-29 13:06:49，Minecraft客户端/服务器均未运行；旧正式JAR哈希与暂停forge2候选哈希复核，验证通过的ED7A3B27…9791原子替换 mods/malga-0.8.0.jar，读回SHA正确、该mod唯一JAR，保留 backups/malga-aggro-20261229-130649/ 原JAR与transaction.json。禁止热更新/不改正式存档；多人服务端与客户端建议使用同一正式版本。无Git提交。