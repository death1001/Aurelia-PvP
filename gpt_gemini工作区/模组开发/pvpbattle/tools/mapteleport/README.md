# FTB Chunks 地图传送关闭 · PvPBattle 1.2.6

正式配置 `config/pvpbattle-common.toml`：

```toml
[mapTeleport]
allowFtbChunksTeleport = false
```

默认 false，全局适用于 FTB Chunks 2001.3.9 地图/标点传送，包括管理员（OP）。所拦截的是唯一的原生 `TeleportFromMapPacket.handle(PacketContext)` 服务端收包入口，在检查权限、访问目标维度和目标区块之前即返回，不能靠改客户端、手发数据包、切换维度或未知Y位置绕过。原生 /tp、比赛与训练场内部的服务端传送逻辑不受影响。

客户端由服务器同步此开关（默认收包前也是关闭）。M 地图保持可用，主地图 T、图标悬停 T、地图标点右键传送、标点列表右键传送都被禁止或隐藏，只影响传送动作，保留其他原生标点和分享项目。不会隐藏地图设置、也不会剥夺管理员权限。若日后有明确需求恢复，可将配置设 true；此时仍遵守 FTB Chunks 本身的 OP 权限检查。服务器与所有客户端需要同步 1.2.6 并重启（PvPBattle 网络协议 11）。

采用现有软依赖 Mixin 插件守卫，缺少 FTB Chunks 时不会应用这些 Mixin。未修改第三方 JAR、正式存档、FTB Chunks 标点数据或 FTB Teams 分享配置。

## 针对性 QA
`-PmapTeleportQA build` 生成仅用于中央微型隔离测试世界的验证包；一般 build 不含 QA 类。实际客户端打开 M 地图、新建标点、检查两个原生右键菜单、T 键与悬停图标、以真正 OP 身份发送 FTB 原始 C2S 包（已知Y/未知Y）。显式临时开启配置后验证原包导致真实传送，重新关闭后再验证拒绝；正向控制确认原生命令 /tp 与服务端直接传送正常。测试包不部署正式实例。不声称全包真人联机、卷轴/竞技场完整回归或无 FTB 环境已完整重跑。
