# 侦察罗盘（pvploot 1.1.0；网络协议 3，双端同步）
- 开局只发 1 枚：pvploot:treasure_compass（兼容已有存档）。主手攻击键寻箱、使用键索敌，兼容改键。罗盘不代替钩爪，也不改换弹键。
- 箱：仅本维度、本局未开启且在原配置半径内的候选箱；数量上限、持续时长、CD 仍读旧配置。敌：只锁本维度最近的存活敌对非创造、非旁观玩家，持续 10 秒，冷却 60 秒。未找到不消耗索敌 CD；索敌中可继续寻箱。两类操作互不占冷却，同维度队友标记留用。
- 旧 pvploot:player_compass 仅保留存档兼容，既不独立发放也不作为第二次扫描；领开局装备时原位转换/去重。满包且无罗盘时挂起补发，不向地面扔物资。PvPBattle 的开局、重连、复活及 AlbaHall 中途入场统一走 /pvploot starterkit。
- 服务端按当前选中物品、槽位、对局与玩家状态检查，无须客户端回传目标或坐标。信道 2 老客户端不能与信道 3 服务端混用。恢复旧版时服务端和客户端一起回滚。
- 中央启动器专用 QA：Gradle -PreconCompassProbe + -Dpvploot.recon.qa=true，需 Epic Fight；可选 -Dpvploot.recon.qa.stop=true。在隔离地图以真实本地玩家发送鼠标事件和网络包，读取 recon-results.txt 及 recon-active.png。正式构建不含 probe。旧 modify.py、install_radar.py 属于 1.0.0 历史迁移脚本，切勿用于当前版本。