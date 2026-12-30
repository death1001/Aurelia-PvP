# 战斗可读性 · 模组扩展协议（API v1 / PvPBattle 1.3.0）

## 新增技能接入（Forge 1.20.1）

- 将 pvpbattle 声明为 soft dependency，compileOnly 使用与本工程相同 MC/Forge mappings 的 dev API；在 ModList 确认存在、版本符合、capabilities() 包含所需能力后再加载单独集成类。没有这个模组时原技能仍应完整工作。不要从客户端或配置任意文本触发服务端反馈。
- 只在逻辑服务器线程调用以下注册/开始/结束接口。不接收客户端指定的目标、真实伤害、伤害归因和时间等数据。
- 稳定 ID 用自己模组命名空间；同 ID、标签和颜色重复注册成功，冲突失败；名称限制48个字、不能带格式控制。新技能不必修改核心枚举。API major=1；新能力用 capabilities() 判断，不根据网络协议号推断 API。客户端和服务端 PvPBattle 网络协议需同步升级。
- begin() 只用于已锁定的真实几何，beginNotice() 仅用于公开、可被当前受威胁玩家合法感知的动态/全域技能，绝不发送虚假地面边界。两者都从实际服务器状态导出命中 tick，由技能在打断、换段、转形、死亡、被删除时及时 close。核心同时有过期、维度、移除、断开、最大128并发保护。
- eligible 每次刷新使用实际敌我、受影响条件和可见性。预警几何不是命中承诺：墙体、高度和实体碰撞盒仍由实际判定决定。friendly 只可在来源已通过受众过滤且确认同阵营时返回 true，默认友军轮廓不显示，可开启低亮度蓝色。不要把普通队伍标签当皇家决斗阵营。
- XY 不是平面坐标：DangerSpec.Shape.CIRCLE(x,y,z,r,0,0) 是水平圆；SECTOR 是以弧度 yaw 为中轴、width 为半张角；STRIP radius 为长度、width 半宽；COLUMN radius 为水平半径、width 为原点向上高度。NOTICE 应用 beginNotice() 产生无位置消息。圆/柱最大半径128，柱高128，最大持续200 tick。
- 要做技能真正命中归属，用 try (var scope=CombatReadability.hit(attacker,target,skillId)) { target.hurt(...); }。只包住实际同步伤害，而非整段动画或异步调用。唯一专用 damage type 才可 bindDamage()，不要绑定 minecraft:player_attack / generic magic 到一个技能。延迟弹体应保留真实技能上下文，不能从攻击者当前手持物猜。
- subscribeSettled 返回真实、非负的生命和吸收扣除，实际护甲/抗性已结算、过量只计剩余值。对自编 setHealth 绕过原伤害入口的路径没有可信扣值则保留未知，不能伪造。同一伤害只在一套正式 UI 显示；DamagePop 通过该接口替代旧事件监听而非额外发包。
- defensive() 仅在真实防守结果已经确认时调用，例如权威闪避分支正好取消一击、真正的 BLOCKED 类型；不能把任意 canceled=true、视觉残影、伤害0或普通无敌帧翻译为闪避。原生盾牌已有反馈，不重复调用。核心按个人节流。
- CombatReadabilityClient.friendly(Entity) 保守识别服务端明确同步的同队在线同维玩家且 scoreboard 双向一致。opacity(source) 给独立友方 VFX 层提供遮罩强度；未识别身份保持1。禁止把此方法用于伤害判定或向服务器传身份。

## 示例（仅演示注册和生命周期，不依赖具体旧技能）

    var id = new ResourceLocation("newmod", "nova");
    CombatReadability.register(new CombatReadability.Skill(id, "新星爆发", 0x79cfff));
    var warn = CombatReadability.begin(caster, id,
        new DangerSpec(DangerSpec.Shape.CIRCLE,locked.x,locked.y,locked.z,actualRadius,0,0),
        realHitTick,p->actualSkillCanWarn(p),p->actualPartyAlly(p));
    try (var scope = CombatReadability.hit(caster,victim,id)) {
        victim.hurt(actualSource,actualAmount);
    }
    // 取消、完成或卸载时:
    if(warn!=null)warn.close();

## 覆盖表
| 模块 | 危险提示 | 归因/反馈/视觉 |
| --- | --- | --- |
| 玛尔迦正式0.8.0 | 熔炉圆、锁链指定锁定者、深渊重锤、八柱危险扇、坠星、处刑动态文字 | BLAST真实伤害调用，其他通用 mobAttack 不猜；八柱安全位/坠星减伤由原逻辑 |
| 白夜2.0.0 | 裂隙、贯星、圣裁末段锁线，剑阵/剑闪逐段与六轨迹 | 原路径/AABB/墙体条件保留；贴身普攻无预警 |
| 祖蓝1.0.0 | 非普攻震地、冲锋、光束横扫、引力重击时序文字 | 动态追踪与遮挡/跳跃、友方迷你不伪造精确圆 |
| 君王正式1.0.5 | 终阳末段敌方近距提示，不造安全扇区 | 专属领域、近卫伤害类型；未验收1.0.6保留且不覆盖 |
| 贯穿1.3.0 | 真实100格高刻印柱、高位文字提示 | 与 sealBirth/delay/radius 同源 |
| 凝视1.2.0 | 天穹同维无坐标文字 | 原生匿名魔法目标作用域确认主人和技能 |
| 灭霸1.0.0、浩克1.0.0 | 真正待释放响指/怒吼，实时可见且合法威胁者动态文字 | 原生 VFX 及游戏伤害不改 |
| 赛亚人1.0.0 | 主要光束、爆气前摇文字 | 直接脉冲同步作用域归因；异步弹体未知时回退；只读客户端外缘适配 |
| 乖离剑 | 原生固定攻击轨迹 | 独占门扉光剑 damage type |
| 普通轻武器、立即释放、普通普攻、无明确蓄力 | 保留原生效果，不强塞红圈 | 真实结算/原生伤害标签/有专属 type 则注册 |
| EpicFight/方向闪避/直感格挡/盾墙/赛亚人进阶保护/轻身落地/君王免疫 | 无额外施法预警 | 仅正式版本明确成功分支反馈 |
| DamagePop | — | 一套原生3D数字、右侧合并日志，生命实际扣除与黄色◇吸收分开，无重复普通伤害数字 |
| 未提供稳定真实几何或源版本不可核对的独立粒子系统 | 保留原生，不猜动画图案 | 现有粒子不存在可验证 owner 时不得全局缩淡、未来用新 API 接入 |

## 玩家设置
pvpbattle-client.toml 的 combatReadability 节控制 showWarnings、showFriendlyWarnings、showDefenseResult、allyVfxOpacity。
DamagePop 原有配置（飘字透明、尺寸、持续、合并、可见范围）继续有效。新版服务端主动过滤遮挡，防止透墙泄漏。

## 测试及发布
用同一中央最小 QA 启动器，统一检验实际 Forge 服务端与真实客户端，顺序 Fancy→Fabulous；不复制正式存档、不替换其它模组未验源码。仅运行批准的共享入口。普通数值不改。需同包更新 PvPBattle 1.3.0（协议13）与 DamagePop 1.1.0（协议3），不允许旧客户端混连。

## 2026-12-30 实际验收和正式更新（第二轮）
- 已逐项核查正式模组 metadata、真实方法和二进制。34 模组中央轻量实例，Forge 47.4.10，世界种子 20261228，Y80，渲染4格；无复制正式世界。Fancy 94/94、Fabulous 94/94（两档皆完整完成）。独立 Java 17 128 条离线断言通过。
- 真实运行的测试：扩展命名空间注册幂等及冲突拒绝，同施法者并行友敌 cue、独立取消、限时、作用域退出；生物过量伤害真正只扣6 HP＋3吸收、旧 DamagePop 世界飘字准确各一条，非重复。护甲5输入→3.8实际，旧组装训练假死事件路径取消时不出死亡回顾，生命20＋吸收4的真实死亡、箭归属、坠落末因、重生/离开回顾生命周期。
- 玛尔迦锁链仅锁定者，真实锤击圆，八柱8方向全部逐点核对 Arena.danger 与时序，中断无残留；白夜贯星原生锁线、碰撞截断和28帧；祖蓝动态扫射实际24帧无坐标提示及取消；贯穿刻印原生 X、100格柱实际80格高命中边界内外；凝视原生 C、全维无坐标预警、真实匿名伤害上下文（同步归属）、离场清理；方向闪避真实 EpicFight 槽位原生 cast，环境/普通事件未误报、真实敌击取消触发、同tick防重复；赛亚人测试 fixture 进入正式客户端VFX_BEAM真实渲染，两个画质输出薄外缘。此项不是实机远端赛亚人 vs 人类对战，未改变伤害半径。
- 源码挂钩但未逐招端到端实机：玛尔迦坠星/处刑、白夜全部连斩、祖蓝全部动态技能、君王正式1.0.5大招、灭霸响指、浩克怒吼、其他格挡/免疫分支（正式字节码和具体取消点核验），非默认/额外模块缺失路径，以及多客户端真实延迟和完整正式场地测试。未知版本、无源身份的旧粒子、未安装 DIO、未验收君王1.0.6保留原逻辑，不保证覆盖。无伤瞬发不强制警示，不能准确复原移动判定只提示技能时序，不宣称圈内必定命中或圈外绝对安全。
- 优先处理了有证据的明确赛亚人视觉错配：真实原生 beamRadius，而旧亮芯 radius ×0.34（并受 clamp），只加薄外缘，直接采用官方渲染截墙后的实时起止点与第一人称 fade，不重打赛亚人 JAR。真实确认同队在线同维时仅这层可缩淡，不改变已有无 owner 的粒子。
- 生产包与 QA 包 217 个共享非空条目 SHA-256 逐项相同，生产包未含 QA/Showcase。当前正式唯一 PvPBattle 1.3.0 SHA-256 A3A6204411AED05FAB89727D760417FAC0B0103934A1CB0C33A2DF873DA1DBA2；DamagePop 1.1.0 SHA-256 A9560094A9DDB26CF16E265DD72021987631F7158FB996CC0C0C16FB8E9EDB72。原包备份在版本根 backups/combat-readability-before-1.3.0-20261230，仅旧双 JAR。确认君王、玛尔迦、赛亚人正式 JAR SHA 没变，未动地图。联机两端必须同时部署这两个新版本，远端服务器未部署。
- 两次中央闸门回收91,413,401 / 91,406,352 bytes。过程截图和测试包等由本轮清理，资料空间保留三张实际截图。第一轮 QA 中飘字屏幕未加载完，因此废弃该张；极佳画质后确证金黄◇3和白6。
- build 顺序：先 pvpbattle 的 Gradle compileJava 或 build，再 damagepop 的 Gradle build（compileOnly 使用本地同 mappings PvPBattle API classes；正式兼容桥可选）。新功能未提交推送；此前基线 main 已是 144e1c774a63dee742e801148bdaeb035465f280。
