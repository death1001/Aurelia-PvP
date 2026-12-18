# 星轨之门 · Skyportal 1.0.0

Minecraft Java 1.20.1 · Forge 47.4.10 · Java 17 · Official Mojang Mappings

## 运行与构建

客户端与服务器均需安装同一版本的 `skyportal-1.0.0.jar`。单人游戏只需在对应版本的 mods 目录安装一份。完整重启客户端或服务器，不支持热加载。安装包不自动改写其他存档。

1. 设置 JAVA_HOME 指向 JDK 17，确保 java 在 PATH 内。使用 Python 3.10 或更高版本，首次可运行 `python -m pip install Pillow`。
2. Windows 双击 `build-skyportal.bat`。也可在项目根目录依次运行下列指令。PNG 已随源码提供，只编译时可以跳过素材生成。首次联网构建需下载 Gradle 和 Forge 依赖。

```sh
python generate_assets.py
./gradlew build
java -ea -cp build/libs/skyportal-1.0.0.jar Check.java
```

Windows PowerShell 可改用 `.\gradlew.bat build`。Linux 解压后如有必要先执行 `chmod +x gradlew`。产物在 build/libs。Check.java 测试几何与计时，不会启动游戏。

## 地图搭建

创造模式在工具栏找星轨传送阵和法阵链接杖，或由管理员执行下列命令。为一个核心留出 5×5 平整地面和至少四格净空。右键地面放置。准星对准中央一格底部，或站在阵里改名。

```mcfunction
/give @s skyportal:portal_array 2
/give @s skyportal:portal_linker
/skyportal name 东境空岛 · 登天阵
/skyportal style sky_gold
/skyportal style star_violet
/skyportal list
/skyportal unlink
```

- 每端独立命名。用杖右键 A，再右键 B，第一端的主题应用到两端。再次选中 A 可以取消选择。换绑会解除原有双方的链接。
- Shift + 右键切换主题，配对后两端同步。未配对时只显示灰白微光。链接杖仅创造可用，管理命令要求权限等级 2。
- 同维度使用。踏入 1.8 格内停留 20 个服务器 tick，脚部高度差限 -0.2 到 +2 格。离开取消。落点为中心上方 0.25 格，目标不安全时离阵重试。
- 抵达后前 30 tick 显示护盾提示，随后显示冷却倒计时。个人冷却共 60 tick，离开落点阵并在冷却结束后进入才能再传。主动近战或造成归属于自己的伤害会撤销保护。直接修改生命值或绕过 Forge 伤害事件的技能不在拦截范围内。
- 创造拆除会解绑。坐标、名称、主题、链接身份由方块实体保存，按维度索引在 skyportal_index.dat。未完成蓄力在离线时取消。冷却及保护使用玩家持久数据与世界时间。远端加载为服务端同步加载，首次跨远距离可能受磁盘速度影响。
- 客户端采用实体自发光着色器、按透明度加法混合、关闭剔除和深度写入，保留深度检测。光环、光束、星芒均为渲染器几何。命令与状态同步依靠服务端，SimpleChannel 仅负责向客户端发爆发效果。

## 本机 Aurelia 专用点位

下表为核心方块坐标。源码和 JAR 不携带存档。地面阵中心约在出生点西侧 14 格和东侧 15 格。

|配色|起点 X Y Z|终点 X Y Z|
|---|---|---|
|青金|圣都西庭 14293 68 -2008|浮空圣所 13826 545 -2834|
|青金|圣都东庭 14319 67 -2012|云上树城 14881 673 -2796|
|星紫|圣所星桥 13815 545 -2827|树城星桥 14854 641 -2768|

建议先到 `/tp @s 14293.5 68 -2004.5 180 12` 附近观察。走入阵心后不要立即移动。重启后用 list 检查六端，双人测试取消、同阵先后传送、远端加载、反击撤盾和护盾结束。分别开关光影观察透明层。测试拆除请用副本。

## 回滚

退出世界。若尚无后续建设，可从版本目录 Rampart/SkyPortalInstall/backup 恢复对应四个 region 文件，并移出新增的 saves/Aurelia/data/skyportal_index.dat。level.dat 仅作留底。若已有后续建设，优先在游戏中创造拆除六个核心，避免覆盖后续改动。卸载模组前应先清理方块并备份存档。
