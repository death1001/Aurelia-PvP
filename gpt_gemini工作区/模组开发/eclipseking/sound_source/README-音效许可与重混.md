# 蚀日君王 · 自定义非音乐音效制作和许可

本轮新增 49 条独立同名音效。它们是经剪裁、混合、降速/升速、频段整形、非音乐程序合成瞬态与限幅制作的游戏音效，不是音乐、影视或其他商业游戏原声。全部使用 mono 48 kHz OGG Vorbis 编码（q5），保留适度峰值间余量。未加入常驻循环声，也不需要音乐。

## 原料许可

- 作者：Kenney / Kenney Vleugels（https://kenney.nl/）
- 授权：Creative Commons Zero 1.0 Universal（CC0-1.0）；https://creativecommons.org/publicdomain/zero/1.0/
- 获取并核对日期：2026-12-27（北京时间）
- 原包页面：[Impact Sounds](https://kenney.nl/assets/impact-sounds)、[RPG Audio](https://kenney.nl/assets/rpg-audio)、[Sci-Fi Sounds](https://kenney.nl/assets/sci-fi-sounds)；三个原包的官网页面均明确标注 CC0，许可副本各保存在 licenses/。
- 官网当次点击式免费下载接口返回 forbidden，因此从明确提供 CC0 原始包及许可文件的公开免费再发行仓库获取： https://github.com/GeorgeQLe/assets-sfx-combat ；原始 ZIP： https://codeload.github.com/GeorgeQLe/assets-sfx-combat/zip/refs/heads/main 。获取时 main commit: 9662dc1bed3b06ae753045915f9accfac044c7ce；固定版本页面 https://github.com/GeorgeQLe/assets-sfx-combat/tree/9662dc1bed3b06ae753045915f9accfac044c7ce ；获取的 ZIP SHA-256 A4AAAC5590C8B7030E3958CC796320CC0EA1BAD5325F091E3CD548CFFDD12FF3。
- CC0 不要求署名，但本项目主动保留署名、来源、许可、原文件 SHA-256 与变换清单，便于协作者核查。
- 每个原始音频的 pack/文件名（见 effect_provenance.csv）在上述 commit 的 `assets/kenney/<pack>/` 中；原包里 Impact/Sci-Fi 音效位于 Audio 子目录，RPG 音效路径按固定版本仓库实际布局。raw/ 只保留本项目确实用到的原始 OGG，未把其他 186 个素材打包。
- 本轮混音中另加了由数值噪声、单次扫频、非谐波金属衰减和非旋律冲击振荡生成的原创音效层；不使用受保护音乐，亦不复制其他游戏的特征音效。

## 音效设计

- 普攻与武器动作：用压低的金属片、刀刃、短空气切音做瞬态。横断、逆斩、崩落有不同音高走向与消散速度，反震与盾牌是更亮的金属锤击。
- 王壁：展开、格挡、精准格挡、盾破和收回可区分，精准格挡带短非谐波亮响，破碎带层叠碎片。
- Q 践踏：预警低沉狮形咆哮质感（并非真实狮子录音），三个落地环的冲击递进。
- E 征伐：短蓄势、低频喷射/兽吼质地、停止撞击；将机械引擎原料降速并过滤掉过多高频。
- R 裁决：预警、锁点、单独落矛；落矛极短、衰减，以应对连续触发。
- F 臣服：低频牵引和停止提示，与爆发时的压力波区分。
- V 领域：宣布/开启时的单次钟响和低频开启音，灼烧脉冲短小且较低响度，关闭为收束音。
- G 终焉：升空动势、黑日充能、八柱短击、留出崩落前空隙，再以低频压力波收尾。
- 加冕、取消、完成、阶段二/三、破甲、恢复、死亡、两方胜利都有独立音效；胜利提示是非音乐短钟/冲击，不是旋律。
- 相邻触发（落矛、八柱、连脉冲）各自有较低峰值和短尾音。极限情况下多个玩家同时触发仍需实机多人听感复核，不能把单样本峰值等同于总体游戏混音电平。

## 如何重做

安装 Python 及 numpy、ffmpeg/ffprobe 后执行 `python tools/author_king_sound.py`。该脚本只写本模块的 49 个 OGG 与 sound_source/ 的明细/试听；不改玩法或着色器。原始 WAV/OGG 的细节不依赖网络即可重混，raw/ 保留已使用的 69 个原始文件。
- effect_provenance.csv：每条成品的精确长度、解码后的峰值与 RMS、SHA256、真实原料名、各层偏移、变速比、滤波截止、音量权重。
- raw_sha256.csv：原料文件、授权版本和 SHA256（原始文件未改）。
- 试听时间表.md / skill_sfx_preview.ogg：约 17 秒非音乐代表性效果试听；并不是游戏录像，实际触发时序以服务器代码为准。

