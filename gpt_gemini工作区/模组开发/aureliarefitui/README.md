# Aurelia Refit UI 0.2.0

0.2.0 新增上下文换弹，详见 [F 键行为与复验](CONTEXTUAL_F.md)。旧版的 I 改装界面补丁保留。

## 0.1.0 历史验收与构建说明
客户端兼容补丁。Minecraft Java 1.20.1 / Forge 47.4.10 / Epic Fight 20.14.17 / TaCZ 1.2.0-hotfix2。
TaCZ 的 GunRefitScreen 打开时，仅阻止 Epic Fight 绘制锁定目标的世界轮廓、头顶目标标记和血条。关面板后沿用 Epic Fight 原判定，世界可见背景不变。没有修改目标选择、持枪与收枪模式逻辑、伤害结算或服务器代码。

### 安装 / 回退
已装到正式客户端 mods/aurelia-refit-ui-0.1.0.jar。服务端不需要装。回退时完全退出游戏，只取出该 JAR，再启动；不改 Epic Fight 或 TaCZ 文件。
发布版 SHA-256：6A464398C503FCEB1DDF15C606E3F777CDF080715FED2EF075CACAAE3B01D20C。
### 构建
Windows PowerShell，传入此 PCL Forge 实例的绝对路径： .\build.ps1 -Instance "实例根目录"。需要 Java 17、现有 SRG 缓存与这两个确切版本的模组；更换机器请先调整 build.ps1 的 JDK 路径。编译输出为模块根目录同名 JAR。重编档案时间戳可能不同，不以重建 SHA 相同作为兼容判据。
### 验收
130158 隔离实例使用正式 110 个模组加本补丁。Fancy/Fabulous 同一在场目标，开页前、开页、关闭、再开依次有/无/有/无，关闭后射击成功。正式目录已核对全旧清单及新增 JAR，不额外启动正式世界。
