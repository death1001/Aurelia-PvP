# 凝视 | The Gaze 1.2.0
Minecraft 1.20.1 · Forge 47.4.10 · Java 17。主手持杖，Z/X/C 对应凝视之眼、无处遁形、天穹凝视。右键不再引导。战斗模式走整合包右下角统一面板；非战斗模式保留精简三槽。
- Z：准星 24 格内首个可见合法敌人，10 魔伤，烙印 4 秒；空击无冷却，成功施放冷却 8 秒。
- X：12 格球形范围，12 魔伤；本人烙印额外 6，合并一次命中，禁疾跑 1 秒；冷却 12 秒。
- C：点按自动蓄力 30 tick，展开原天穹，40 tick 后原判定造成 14 魔伤并施加 2 秒恐惧；直视判定另算 3.5。冷却 120 秒；换走法杖中断未完成的蓄力。
- 服务器权威、队友保护、印记按施法者隔离。伤害归属桥接脚本随本地整合包一起更新；视线追加不套入新增职业增幅。详见 [设计与时序](GAZE_TRIPTYCH.md)。

## 构建、安装、验收
Java 17 环境下执行 `.\gradlew.bat --offline clean build`，发布 `build/libs/thegaze-1.2.0.jar` 到服务端与每个客户端。客户端统一 HUD 版本为 `aureliacombathud-0.5.1.jar`；整合包服务端和单人实例要同步 `kubejs/server_scripts/pvp_weapon_damage.js`。不要同时安装同 mod 的两份 JAR。物品 ID 不变：`/give @s thegaze:gaze_staff`。
图标、魔纹纹理已入源码，无需重新生成。可通过 `art/Build-SigilIcons.ps1` 与 `art/Build-EdictRing.ps1` 重建；旧模型贴图仍由 `generate_assets.py` 管理。

`verify.py [产物路径]` 只检查发行包；需要 Pillow。视觉/交互验收另用 `.\gradlew.bat --offline -PskyQa build`，启动 `src/skyQa/run_triptych.py --graphics-mode 1 --out tools/vfx/.work/<唯一名称>`，再以 `--graphics-mode 2` 和新的输出名复测。从整合包根目录运行，默认一次性平地，通过中央启动器并保留证据。QA 验 Z/X/C 主手按键、旧右键取消、队友、标记/禁跑、冷却、双画质、满属性倍率和 HUD。不要将 QA JAR 放入正式实例。
`SKY_RENDER_CN.md` / `DREAD_JUDGMENT_CN.md` 为历史版天空、恐惧和视线机制说明；其中旧右键触发/旧版本号不再适用。
