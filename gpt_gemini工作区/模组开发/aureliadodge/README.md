# 掠影步（Aurelia Afterstep）v1.0.0
Minecraft Java 1.20.1 / Forge 47.4.10 / Epic Fight 20.14.17（双端安装）。
独立模块；不替换依赖 JAR，不要求对局或技能书。玩家原有 Epic Fight DODGE 按键（默认左 Alt）启动；保留玩家自定义键。WASD 相对当前服务器朝向，斜向单位化，无输入后撤。只在地面、未乘骑、未睡眠、非飞行非游泳、Epic Fight 当前可用技能且未锁移动时启动。
每次 4 格目标位移，6 tick 连续服务器碰撞移动，上限受方块和边境影响；无敌判定从获准时瞬时生效，精确六个世界 tick。消耗一层，容量二，100 tick 依次恢复。计时采用服务器主世界 gameTime 和玩家 NBT，死亡克隆/维度切换/退出清除在途动作，不重置充能。网络注册限定方向，意图只接受方向整数。
有攻击者归因的普通物理/魔法及自定义源可躲避；明确 BYPASS_DODGE、BYPASSES_INVULNERABILITY、爆炸、未归因环境伤害不拦截。未直接取消其它模组副作用事件；如其它模组直接施加状态而不经过伤害事件，不提供自动免疫。遵循现有 Epic Fight dodge slot disabled，以及服务器 tag 或 persistent bool aureliadodge.disabled（适合特殊 Boss 明确限制闪避的测试/联动）。不强制改变变身状态。
客户端仅显示皮肤与原版形状盔甲贴图、3 个采样位置的半透明残影（12 tick 消退），非实体、没有生命值或碰撞；复杂自定义盔甲几何、手持物模型不复制。动画重用本机 Epic Fight 四向 step clip 为纯显示，不使用原生 DodgeAnimation 附加伤害免疫与根运动。
## 编译
使用 JDK17、本机 Gradle 8.8、ForgeGradle 6.0.54；依赖从正式实例的 mods 目录只读定位。执行 gradle --offline build，产物 build/libs/aureliadodge-1.0.0.jar。正式安装包不含可选 probe；服务器与客户端使用同 JAR。请从备份好的实例中自行安装，未自动复制进正式 mods。
## 验收
qa/RulesRegression.java 纯数学回归（698 项）。另可用 -Pprobe 构建 opt-in QA 包，再以 -Ddodge.qa=true 启动隔离实机（不要在生产实例使用此测试 JAR）。QA 工具复用项目下的无光影启动器并排除 Photon，仅在独立副本创建测试地面/攻击者。qa 目录内保存实测证据；真人网络抖动、整合包全部自定义 Boss 兼容需本地多人验收。
