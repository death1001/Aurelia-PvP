# 《赛亚人五形态》待制作贴图素材清单

> **统一规范**：全部输出 **PNG（RGBA 透明背景）**；文件名全小写英文下划线，严禁含中文或空格。
> **放置根目录**：`src/main/resources/assets/saiyan/`
> **说明**：5 套人物模型、`dragon` 与 `fx_*` 实体贴图（`textures/entity/` 共 7 张）已由交接包提供并校验通过，无需重做。

## 一、物品贴图（3 张必做，目录 `textures/item/`，16×16 PNG）

| 文件名 | 用途 | 画面要求 |
| --- | --- | --- |
| `saiyan_morpher_transform.png` | 赛亚人变身器（模式 0：变身 / 进阶） | 圆形金属胶囊装置，银灰外壳带金色纹路，中央嵌橙红色发光能量珠，边缘 1px 深色描线 |
| `saiyan_morpher_untransform.png` | 赛亚人变身器（模式 1：解除变身） | 同款胶囊装置，能量珠熄灭为暗灰、外壳带细裂纹、整体偏冷灰蓝调 |
| `moonlight.png` | 道具「月光」（超三→超四进阶消耗品） | 银白至淡蓝满月光球，外圈柔和星芒与微光晕 |

## 二、技能栏图标（22 张必做，目录 `textures/gui/`，建议 32×32 PNG，16×16 亦可）

| 文件名 | 对应技能 | 覆盖档位/键位 | 画面建议 |
| --- | --- | --- | --- |
| `skill_ki_blast.png` | 气功波 | 基础 V | 单颗青白色高速能量光球 + 短拖尾 |
| `skill_ki_barrage.png` | 连续气功波 | 基础 B | 多颗青白/浅金小型气弹斜向连发 |
| `skill_kamehameha.png` | 龟派气功 | 基础 R / 超一 B / 超二 V | 经典亮蓝色横向能量光束 + 掌心聚光点 |
| `skill_instant_transmission.png` | 瞬间移动 | 基础 Z | 白色微光残影 + 闪烁十字瞬移星芒 |
| `skill_kaioken.png` | 界王拳 | 基础 X | 炽烈深红/绯红爆发气焰包裹拳影或人形轮廓 |
| `skill_genki_dama.png` | 元气弹 | 基础 C | 巨型明亮蔚蓝色球体 + 四周向心汇聚光点 |
| `skill_blue_barrage.png` | 连续蓝色能量光波 | 超一 V | 密集纯蓝高速光波连射，区别于基础 B |
| `skill_it_kamehameha.png` | 瞬移龟派气功 | 超一 R / 超二 B | 白色瞬移星芒残影衔接蓝色龟派气功光束 |
| `skill_ssj1_kaioken.png` | 超一界王拳 | 超一 Z | 金黄与深红交织的双色烈焰气场 |
| `skill_big_bang.png` | 大爆炸攻击 | 超一 X | 掌前耀眼青蓝高密度爆裂球体 + 放射电弧 |
| `skill_super_kamehameha.png` | 超级龟派气功 | 超一 C / 超二 R / 超三 V | 比普通版更粗壮的亮蓝光柱 + 金色外晕 |
| `skill_radial_burst.png` | 径向爆发 | 超二 Z | 中心向外扩张的金黄色半圆冲击波 + 闪电弧 |
| `skill_azure_volley.png` | 连续最终闪光 | 超二 X | 多道密集青蓝/电蓝能量波柱齐射 + 闪电 |
| `skill_full_barrage.png` | 火力全开 | 超二 C / 超四 R | 多色能量弹与光束交错齐发的狂暴爆发意象 |
| `skill_it_super_kamehameha.png` | 瞬移超级龟派气功 | 超三 B / 超四 V | 瞬移星芒衔接蓝心金边粗壮超级光柱 |
| `skill_prince_combo.png` | 王子战法 | 超三 R | 三段递进连击能量轨迹（气波→爆球→闪光） |
| `skill_limit_burst.png` | 极限蓄力爆气 | 超三 Z | 金色暴烈电光爆发 + 向上跃升的强化光纹 |
| `skill_dragon_fist.png` | 龙拳爆发 | 超三 X / 超四 B | 缠绕炽烈金色神龙的突进拳影 |
| `skill_final_ki.png` | 最后一点气释放 | 超三 C | 超级龟派蓝光与金龙合击、带燃尽红金警示感 |
| `skill_kamehameha_10x.png` | 10 倍超级龟派气功 | 超四 Z | 炽烈猩红核心 + 金蓝外焰的超巨型光柱 |
| `skill_ssj4_limit_break.png` | 极限爆发 | 超四 X | 冲天巨幅深红狂暴气焰（超四专属觉醒气场） |
| `skill_kamehameha_100x.png` | 100 倍超级龟派气功 | 超四 C | 铺满视野的终极蓝白炽金毁灭光柱 |

## 三、怒气 HUD 装饰贴图（2 张可选，目录 `textures/gui/`）

| 文件名 | 尺寸 | 用途 | 画面要求 |
| --- | --- | --- | --- |
| `rage_orb.png` | 32×32 | 满怒气槽顶旋转能量珠 | 红金色炽热发光能量核，带旋转火环/星芒 |
| `rage_flow_mask.png` | 32×128（竖向无缝平铺） | 怒气柱内部流动能量纹理 | 白色半透明细腻上升能量波纹，供程序叠加渐变滚动 |
