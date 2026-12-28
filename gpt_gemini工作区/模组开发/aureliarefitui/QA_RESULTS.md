# 实机验收：上下文 F（2026-12-28）
正式版 aurelia-refit-ui-0.2.0.jar，SHA-256: 9C8775F1BCFDC4CFC8E998217A459B5942DD63C2A0189EB1B644C132F752790B。旧 0.1.0 留在 backups/context-f-before-0.2.0-20261228/。无需替换服务端。正式 options.txt 未改。
使用 Forge 47.4.10、Epic Fight 20.14.17、TaCZ 1.2.0-hotfix2、既有兼容与虚拟装配模块，26 模组共用极小 QA；无光影，键盘事件由同版本 Minecraft 原生处理器派发，不等于真人键盘/独立多人服务器验收。

PASS known mainhand and offhand, 3 rounds
PASS native TaCZ input enabled
PASS formal F swap binding
PASS formal native alternate binding retained
PASS chat ignores F
PASS inventory does not reload
PASS one native reload for press + repeat + repeat + release
PASS reload changed ammunition and preserved both hands
PASS holding non-gun apple
PASS non-gun vanilla swap confirmed in live world
PASS empty main hand
PASS empty hand vanilla swap
PASS switch back to gun
PASS old F no longer triggers after local rebind
PASS two deliberate presses on rebound F15, got 3 total native calls; current screen=null
PASS shared native/swap key total calls=4 (expected 4)
PASS gun retained through rebound inputs
COMPLETE
