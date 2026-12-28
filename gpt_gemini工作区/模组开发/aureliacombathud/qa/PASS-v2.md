# 统一战斗 HUD v0.2 实机验收（2026-12-28）
## 实测结果
Windows/RTX4060/Forge 47.4.10、Minecraft 1.20.1，正式 Epic Fight20.14.17、掠影步1.1.0、ClassSkills、Guandao、Excalibur、Alex、EclipseKing 等 26 个真实模组；受控 Fancy 无光影单客户端 + 集成服务端。没有复制/修改正式存档、配置、JAR 或 Git；未启 Photon。
**18/18**，日志 `qa/run-1-fbcc39fe56a74ad6a27a09362f532781/client_launch.log`。三张同世界同分辨率1920×1080原图：有效 GUI2、3、4，面板实际像素矩形完全一致 `x=1578,y=860,w=336,h=214`，实际变换为1、2/3、1/2。原生快捷栏/小地图与其他HUD仍随正常GUI缩放，统一六槽固定大小；技能实际图标、中文名称和当前键位显示。Epic Fight 核心图标搬到面板上侧，未删机制。
- 真实服务器状态：血40/40、耐15/15、饱食20/20 → 血15/40、耐5.4/15、饱食7/20、吸收55（大于普通最大生命）；真实魔法伤害扣吸收而非普通血；清空吸收、切换Excalibur图标通过。生命红色、独立吸收金色 +55；护甲原版 overlay 不重复。
- Z 通过游戏 KeyMapping 输入触发真实偃月刀原生网络与服务器CD；B 的课槽由真实 ClassSkillsAPI 测试 override 使用实际 WarriorSkills 元数据和服务端计时发送，用于验证独立CD同步，不冒充实际职业 B 造成伤害。正常职业配点或正式地图未改。
- 真正调用 `Transformation.begin` / `Transformation.end` 完成君王试炼变身→解除。实际同步 Regalia 权威 HP=420.00003/700，与客户端玩家生命代理不同；六槽来自王权同步数据、实际 atlas 与绑定。原顶部独立王权/韧性/领域面板及 F8 速查保留；无旧六槽重复。恢复普通生命读数验证通过。
- F1、原生背包、普通、创造模式不绘制/不取消原生 overlay；实际 GLFW 窄窗口700×400响应缩小，通过极小窗口回退公式。其余旁观、乘骑、F3 等有代码守卫，未逐一实际操作。
- 真实截图逐张核对：GUI2 `libfile_80e8677586c48191826ab76e39952a6a`，GUI3 `libfile_6e315518249081918e0efe9754181c96`，GUI4 `libfile_081fb5bae20c819197cc59762f20a4d8`，吸收/CD `libfile_86bcea49f370819197b335ef2d1983a7`，君王 `libfile_b2469b3054d0819185fac27e1f027a1e`。
- 君王旧顶部 `ceil(420.00003)=421`，实拍的 0.2.0 新面板按普通数值规则显示420，因此 0.2.1 决定独立HP严格采用同一 ceil，普通数值不变。这是同一浮点权威量的显示精度修正，绝非重算或变更君王HP池。预览照片来自已真实运行 0.2.0；0.2.1 的显示与额外保守回退补丁仅纯数学测试和构建验证，不虚称二次实拍。
## 覆盖边界
- **实机通过**：Guandao、Excalibur 武器切换、真实 ClassSkills 三槽与同步CD、EclipseKing 真正变身/解除与权威生命；原生 Epic Fight 偏移。
- **已经实际罐装 JAR/源码接口、图标尺寸审核和编译，但这轮未逐一实机**：Ea、CrescentBow、LumenStaff、Starbolt、Alex、SwordMagic、CaptainAmerica 武器；Thanos、Saiyan、Taotie、CaptainAmerica 变身ZXC；Hulk、Ironman、Joker VBR 使用原 ClassSkills override 的已知结构。因此尚不承诺全这些模组联机完整显示。
- **保留整个原生HUD**：未知、未加载/版本不符、过期待确认状态、原生选择器、复杂蓄力/追击/额外提示无法完整容纳时、Taotie吞噬引导、星弩长资源说明、Witherstorm额外资源、Spiderman临时技能描边（0.2.1额外严格保护）；独立君王数据失效时不绘制任何误导代理数值。缺少确证的弓枪混合、ArcaneGrapple、TheGaze、无限手套等不猜测三个槽。若遇不在适配列表的其它HUD应保留原生、逐项纳入兼容验收。
- Forge overlay 通过确切 ID 控制，CrownHUD.slots 普通优先级的原生重绘仅在己方已知且统一绘制时被 HIGHEST 已取消事件阻断；保留 CrownHUD.draw，不对原 class 施加 Mixin。取消不涉及任何服务器数据或技能调用。
## 留存与清理
两次共享客户端闸门拒绝时未启动/关闭任何他人进程；最终正常退出0、临时运行约62.08MB回收，`disk_postflight.json` 标记 ownership removed、cleanup_error=null。仅保留5张最终截图约1.91MiB、报告与构建日志。纯几何验证10094/10094（含0.2.1 King显示一致）。
候选0.2.0（真实预览）：release/aureliacombathud-0.2.0-preview.jar，SHA256 C06657CA2C97F747673F526A8BFA8A56B8181B5444BE738D06455C0DA23700FF。正式未安装，后续候选0.2.1见audit-v21.json。
