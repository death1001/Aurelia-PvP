# 0.4.1 专属充能资源审计

## 原生 Epic Fight
本机安装 Epic Fight 20.14.17；BattleModeGui 的 renderWeaponInnateSkill 对应 SkillSlots.WEAPON_INNATE，原生右下角约 32×32 图标及充能文本（right=42，bottom=48 的逻辑定位）。它不是任意模组公用的充能槽：真正具有固有技的武器仍需显示其自身堆叠/技能图标。不能借用这条资源作为假弹匣或假日权。按 past 审美确认，0.4.1 仅在真实青龙叠层/连弩弹药/君王日权当前有效且整套 HUD 接管时，精确取消 epicfight:weapon_innate 原生 Forge overlay，保留一枚专属徽章而非两个图。其他武器/普通模式/待同步仍保留原回调和必要位置避让。只改渲染事件，不改固有技输入、能力容器、资源或消耗。

## 真实资源
|对象|真实字段/来源|图标|规则|
|---|---|---|---|
|青龙|pvp.guandao.client.Client.stacks（Net.Hud同步）|原 guandao:textures/gui/dragon.png|0–3，真实战斗叠层|
|逐星魔导连弩|pvp.starbolt.client.StarboltHud.ammo/maxAmmo/rechargeRem/rechargeTotal/overdriveRem|原 starbolt:textures/item/starbolt_crossbow.png|当前弹量/真实最大值，充能时环状进度，只替代固有技显示、不改固有技实际机制|
|君王|经 CrownHUD.current() 本人/时效/会话/维度校验的 HudChannel.View.sun()|原 eclipseking:textures/gui/regalia_atlas.png 第6索引|0–8 日权，仅本人有效 KING；不将韧性当日权|

青龙与连弩接收器使用只读可选 @Pseudo Mixin 记下本地实际成功接收同步的见证；必须当前玩家/世界/手持物品一致，切换/掉线/换维度清掉见证。缓存未被真实包确认时原 HUD 保留。君王辅助顶部读取与原 HUD 同一快照，且要确认六槽、独立 HP 及日权已准备好才接管；资源越界、无纹理、反射签名不匹配则回退权威原版。没有对机制、CD、伤害、原网络包或服务端做修改。