# 凝视 | The Gaze

Minecraft 1.20.1 · Forge 47.4.10 · JDK 17 · Official Mojang Mappings · Gradle 8.8

## 构建

在工程根目录执行。Windows 本机可先运行 `$env:JAVA_HOME='D:\我的世界\Java\java17'`。其他机器请指向自己的 JDK 17。

```powershell
python -m pip install Pillow
python generate_assets.py
.\gradlew.bat clean build
python verify.py
```

Linux / macOS 使用 `chmod +x gradlew` 后执行 `./gradlew build`。本机依赖已缓存，可加 `--offline`。生成的 PNG、JSON 已入工程，直接构建时无需 Python。修改 JSON 后再次执行生成器会覆盖它们。verify.py 检查产物结构和公共类引用，不会启动游戏。

## 安装与取物

将 build/libs/thegaze-1.1.0.jar 同时放入 Forge 服务端与各客户端 mods，重启。无需 Epic Fight。战斗创造栏或指令 `/give @s thegaze:gaze_staff` 获取。未添加合成配方。

## 联机验收

在独立测试世界中进行。演出有强烈抖动和尖啸，请先降低玩家音量。伤害可能直接杀死生存玩家。使用高生命测试角色观察完整状态持续时间。

1. 主手对空气按住右键，在 1.5 秒前释放。确认进度条消失且可以立即再次蓄力。测试移动、旋转、切换物品、副手与双持。
2. 一人蓄满，另一人在同维度 100 格外观察，第三人在下界观察。前两人应看见黑天，向南偏东仰角约34度可见巨眼。下界玩家不受影响。
3. 爆发后 40 个游戏刻，同维度敌方普通玩家受到 14 点基础魔法伤害和 2 秒恐惧压迫（移速×0.8、无法疾跑）。直视巨眼累积16 tick另触发一次审判魔伤（3.5 HP）。施法者只看演出。以爆发点为圆心，在 63 和 65 格处放置僵尸，比较受击情况。生物范围采用三维距离，筛选 Enemy、NeutralMob 和 MONSTER，其他模组自定义阵营可能不匹配。原版免疫和模组伤害事件仍生效。magic() 不记录玩家击杀归属。
4. 85 至 115 刻闭眼恢复。尝试换另一根法杖、死亡重生和重登，检查剩余冷却。服务端按世界游戏时间计时，停服期间不递减。低 TPS 会延长现实时间。中途进入维度不会补播已经发出的开场。
5. 分别关闭和开启 Oculus 光影，检查天空、地形遮挡、雾色、FPS 和恢复。检查 Embeddium、Particle Core 下的尘粒数量，以及 Epic Fight 20.14.17 战斗模式下单手与双手动作、拖尾和右键冲突。光影包后处理可能改变颜色和深度。拖尾使用渐变纹理，发光强度受渲染器影响。
6. 两人错峰爆发，分别核对两次服务端结算。重叠演出共用一个天空，以当前遮光较强的一次为主。观察 logs/latest.log 是否出现模型、贴图、网络或类加载错误。

## 参数与实现

Gaze.java 管理物品、服务端、网络注册和冷却。AFFECT_CASTER、DAMAGE 控制施法者豁免与基础伤害。S2CGazeEclipsePacket.java 的正持续时间为爆发，0 为取消，-1 为开始蓄力，-2 为命中，-100 以下用于重登或重生时校准剩余冷却。Client.java 管理接收、音效、HUD、粒子和相机。Sky.java 绘制世界空间天空球与流云，FearJudgment.java 管理恐惧和审判。详见 SKY_RENDER_CN.md、DREAD_JUDGMENT_CN.md。

已通过构建、静态包装检查；实机 QA 使用独立世界及 Forge FakePlayer，真人联机验收待进行。
