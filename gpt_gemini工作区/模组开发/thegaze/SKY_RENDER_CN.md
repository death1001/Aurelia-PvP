# 凝视 · 蚀瞳云天

Forge 1.20.1 / 47.4.10，Java 17。长按原有凝视法杖右键，蓄满 30 tick 后触发；向南偏东（Java 版 yaw 约 -17°）抬头约 34° 能看见巨眼。转向别处只能看到同一片天空的其他部分，进入有实心屋顶的室内不会透顶看见眼睛。原有第 40 tick 命中、115 tick 天象时长、伤害、目标、冷却及组队判定均未改动。网络仍只沿用原服务端技能消息，不传云、粒子坐标，不更改时间天气。

## 实现
- 客户端 Sky.java；ShaderPackSky.java 仅通过可选 Iris 公共 API 判断光影是否开启。shader 在 assets/thegaze/shaders/core/eclipse_sky.{json,vsh,fsh}，噪声图 sky_noise.png 为可重复的 64×64 纹理。
- 常规管线：Forge AFTER_SKY 一次绘制复用 1,824 三角面的天空球。追随相机平移、**不锁视线方向**，在地形之前绘制。原版自己的低空方块云仍按游戏设置显示。
- Oculus + Photon：实测延迟合成会覆盖 AFTER_SKY。只在光影启用时，在 AFTER_LEVEL 的远平面画同一个带世界朝向的天空球，使用 LEQUAL 比较已有场景深度，不写深度；实心地形、柱子、屋顶不受天空覆盖。非写深度的特殊透明材质以及其他光影的自定义渲染管线仍须逐包测试。
- 天幕由水平雾带、异速卷动的两层云场、向巨眼方向照亮的云缘与带睁闭动画的虹膜组成。调色直接由着色器完成，不强制额外后期。世界重载、换维清理沿用原客户端状态；水、熔岩、细雪视角不盖天空。
- 天空阶段的原世界广播范围、原音效/受击镜头/雾及场景粒子未改。后续 v1.1 单独改为恐惧压迫与视线审判，见 DREAD_JUDGMENT_CN.md。代码没有写入原存档和正式 mods。

## 本机构建与复验
用 JDK 17 从本模块执行 `gradlew.bat build`，正式包在 `build/libs/thegaze-1.1.0.jar`。可运行 `python verify.py` 检查重混淆包、资源、模型、语言及 Epic Fight 数据。关闭游戏，将旧同模组 JAR 移出 mods 作备份，再放新包；不要并排放两个相同 mod ID。不希望改正式整合包时可先用副本。正式 JAR 不含 QA 类。

可选 QA：`gradlew.bat -PskyQa build` 后，从模块目录运行 `python src/skyQa/launch_sky_qa.py`、增加 `--fabulous` 切画质、`--photon` 测 Photon v1.4。该脚本依赖本 Aurelia 整合包根目录原有 tools/vfx 和模板存档；每次在 .work 下创建独立沙盒。只有专用 QA JAR、明确 QA JVM 开关及 GazeTrial 测试世界同时满足才运行夹具。调用真实主手右键入口，截图前→显现→转头约95°→封闭石屋→消退→复原，全程不是绘图或预渲染。原版普通玩家包不包含该自动化。

本地 RTX 4060 Laptop，1280×720，Forge 47.4.10、Epic Fight 20.14.17、Embeddium 0.3.31、Oculus 1.8.0。Fancy、Fabulous、Photon v1.4 各有实机对照；客户端在天象期间读到的 FPS 中位分别 118、85、117。不同运行存在着色器预热及其他任务并发，**不是 FPS 提升或损耗对比**。未跑多人联机、高人数压力、其他光影包及所有透明方块。未替换正式 mods，未提交 Git。
