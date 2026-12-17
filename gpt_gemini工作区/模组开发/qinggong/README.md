# 轻功模组
本机已安装到上级 mods。多人游戏客户端和服务端均需安装相同版本，依赖 Epic Fight 20.14.17、Pufferfish’s Skills 0.19.2。
在 src/main/java/pvp/Qinggong.java 顶部调整 BASE 和 PLUS。四项依次为水平初速、垂直初速、补偿持续 tick 数、每 tick 水平速度保留比例。GAP 是两次空中起跳间隔。AIR_DRAG 对应原版空气阻力，建议保留 0.91。
关闭游戏后在此目录用 PowerShell 运行 .\build-install.ps1，使用本机已有 JDK 17 和 Gradle 8.8 缓存重新构建并覆盖上级 mods 中的同名 JAR。
测试记录见 test-results.txt。QTEST 列为客户端 tick、X、Y、Z、速度向量、是否着地、生命值。QSERVER 为服务端 tick、标签、剩余点数。两端起算时间不同。
probe/Probe.java 仅用于隔离测试，会自动建世界。正式构建不带 -Pprobe，禁止把测试包放进正常游戏目录。
