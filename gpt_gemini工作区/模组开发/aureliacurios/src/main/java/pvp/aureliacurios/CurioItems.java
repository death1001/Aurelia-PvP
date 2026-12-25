package pvp.aureliacurios;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import pvp.aureliacurios.CurioSpec.AttrEntry;
import pvp.aureliacurios.CurioSpec.Tier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 注册全部 20 件 Aurelia-PvP 饰品（10 大槽位 × 稀有/传说双阶）及专属创造标签页。
 */
public final class CurioItems {
    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(ForgeRegistries.ITEMS, AureliaCuriosMod.MOD_ID);

    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AureliaCuriosMod.MOD_ID);

    private static final List<RegistryObject<AureliaCurioItem>> ALL_LIST = new ArrayList<>();

    // ==================== 1. 戒指 (ring) ====================
    public static final RegistryObject<AureliaCurioItem> BLOODHUNT_RING = reg(new CurioSpec(
        "bloodhunt_ring", "追猎血戒", "Bloodhunt Ring",
        "ring", "戒指", Tier.RARE, "暴击续航 · 黏人追击",
        List.of(
            new AttrEntry("playerstats:crit_damage", 0.18, Operation.ADDITION, "暴击伤害 +18%")
        ),
        List.of(),
        List.of(
            "§d【绯红追猎】§f暴击命中敌方玩家时迸发血色斩光，",
            "对其施加 §e2 秒缓慢 I§f，并立刻回复自身 §a1.5 点生命§f。"
        ),
        "冷却 5 秒 · 仅对敌方玩家暴击触发",
        List.of(
            "直接挂钩 playerstats 暴击体系，暴击率越高触发越稳。",
            "推荐职业：狂战暴击流战士、星辰会心流法师、鹰眼弓手。",
            "对局定位：中前期单挑换血利器，配合暴击技能树收益翻倍。"
        )
    ));

    public static final RegistryObject<AureliaCurioItem> THUNDER_VERDICT_RING = reg(new CurioSpec(
        "thunder_verdict_ring", "雷鸣裁决戒", "Thunder Verdict Ring",
        "ring", "戒指", Tier.LEGENDARY, "连击落雷 · 魔法追伤",
        List.of(
            new AttrEntry("playerstats:crit_chance", 0.08, Operation.ADDITION, "全武器/技能暴击率 +8%")
        ),
        List.of(),
        List.of(
            "§6【四象雷裁】§f每累计命中敌方玩家 §e4 次§f（近战/弓/法杖均可），",
            "从天降下视觉雷霆（不损地形），额外造成 §b4.0 点魔法追伤§f。"
        ),
        "8 秒未命中重置计数 · 触发冷却 8 秒 · 追伤上限为目标当前血量 25%",
        List.of(
            "多段连击武器（连弩、星弹幕、史诗格斗快攻）可极速叠满 4 层。",
            "魔法追伤无视普通物理护甲，但受法抗与 25% 当前血量护栏约束。",
            "推荐职业：全输出职业通用毕业戒指。"
        )
    ));

    // ==================== 2. 手镯 (bracelet) ====================
    public static final RegistryObject<AureliaCurioItem> TIMESAND_BRACELET = reg(new CurioSpec(
        "timesand_bracelet", "时砂手镯", "Timesand Bracelet",
        "bracelet", "手镯", Tier.RARE, "技能冷却 · 施法拉扯",
        List.of(),
        List.of("职业主动技能冷却时间 -12%（全来源总上限 35%）"),
        List.of(
            "§d【流砂步伐】§f每次施放职业主动技能后，",
            "自身获得 §e2.5 秒移速 +10%§f，便于拉扯或追击。"
        ),
        "无额外触发冷却 · 每次成功施放职业主动技即时刷新",
        List.of(
            "直接介入 classskills 施法事件，与技能树 CDR 叠加并遵守 35% 硬上限。",
            "推荐职业：高频率技能循环的法师、辅助与疾风游侠弓手。",
            "若技能树已点满 25% CDR，佩戴本手镯可刚好触及 35% 极限冷却。"
        )
    ));

    public static final RegistryObject<AureliaCurioItem> ASTRAL_ECHO_BRACELET = reg(new CurioSpec(
        "astral_echo_bracelet", "星律回响镯", "Astral Echo Bracelet",
        "bracelet", "手镯", Tier.LEGENDARY, "技能冷却 · 星爆刷新",
        List.of(),
        List.of("职业主动技能冷却时间 -10%（全来源总上限 35%）"),
        List.of(
            "§6【星律回响】§f施放职业主动技能后 §e4 秒§f内，下一次命中敌方玩家",
            "引爆星辉：本次伤害 §c+20%§f（上限 §c+3.0 点§f），并立即缩减",
            "其余冷却中职业主动技能 §b1.5 秒§f 剩余冷却。"
        ),
        "星爆冷却 10 秒 · 4 秒窗口过期自动消散",
        List.of(
            "鼓励「主动技能 + 普攻/箭矢/法杖」交错连招，显著提升输出上限。",
            "减冷却效果实时同步至底部职业技能栏 HUD。",
            "推荐职业：爆发连招战士、错拍共鸣法师、技能流游侠。"
        )
    ));

    // ==================== 3. 手饰 (hands) ====================
    public static final RegistryObject<AureliaCurioItem> SHIELDBREAKER_KNUCKLES = reg(new CurioSpec(
        "shieldbreaker_knuckles", "碎盾指虎", "Shieldbreaker Knuckles",
        "hands", "手饰", Tier.RARE, "破盾对策 · 克制护盾流",
        List.of(
            new AttrEntry("playerstats:physical_damage_bonus", 0.05, Operation.ADDITION, "物理伤害加成 +5%")
        ),
        List.of(),
        List.of(
            "§d【碎盾重击】§f攻击当前拥有§e吸收护盾（黄心）§f的敌方玩家时，",
            "本次伤害额外 §c+30%§f，并直接额外削减目标 §e2.0 点§f 吸收护盾。"
        ),
        "冷却 4 秒 · 仅对带有吸收黄心的敌方玩家触发",
        List.of(
            "精准克制辅助【圣辉庇护】全队盾、法师【奥术过载】护盾与金苹果。",
            "破盾瞬间会爆发金色碎裂粒子与清脆碎盾音效提示。",
            "推荐场景：敌方小队有辅助或决赛圈人均吃金苹果时必换装备。"
        )
    ));

    public static final RegistryObject<AureliaCurioItem> FLAMECHAIN_GAUNTLETS = reg(new CurioSpec(
        "flamechain_gauntlets", "炽链拳套", "Flamechain Gauntlets",
        "hands", "手饰", Tier.LEGENDARY, "三连震荡 · 灼烧削弱",
        List.of(
            new AttrEntry("minecraft:generic.attack_speed", 0.08, Operation.MULTIPLY_BASE, "攻击速度 +8%")
        ),
        List.of(),
        List.of(
            "§6【炽链爆裂】§f6 秒内连续命中同一敌方玩家 §e3 次§f，",
            "引爆炽炎冲击：将其小幅挑飞打断节奏，并附加 §c3 秒灼烧§f 与 §e1.5 秒虚弱 I§f。"
        ),
        "单目标冷却 14 秒 · 严格遵循友军保护不伤队友",
        List.of(
            "近战武器、弓弩连射或法杖连续命中均可累加连击层数。",
            "挑飞与虚弱 I 在城墙塔楼边缘和高强度对拼中极具压制力。",
            "推荐职业：贴脸连招战士、高频星弹法师、连弩射手。"
        )
    ));

    // ==================== 4. 胸饰 (body) ====================
    public static final RegistryObject<AureliaCurioItem> ARROWWARD_BROOCH = reg(new CurioSpec(
        "arrowward_brooch", "避矢银徽", "Arrowward Brooch",
        "body", "胸饰", Tier.RARE, "抗狙对策 · 克制远距弓手",
        List.of(
            new AttrEntry("playerstats:bow_damage_reduction", 0.08, Operation.ADDITION, "弓箭伤害减免 +8%")
        ),
        List.of(),
        List.of(
            "§d【远矢偏折】§f承受来自 §e16 格及以上§f 的敌方投射物或远程攻击时，",
            "激起银色偏折光纹，该次伤害额外再减免 §b15%§f。"
        ),
        "常驻生效无冷却 · 与技能树弓箭减免共同受 80% 上限约束",
        List.of(
            "专门克制弓手【穿云狙杀箭】、【远距狙神】基石与【定距】被动。",
            "城墙高塔对射或开阔广场跑圈时防猝死效果极佳。",
            "推荐职业：容易被远距点杀的法师、辅助与前排战士。"
        )
    ));

    public static final RegistryObject<AureliaCurioItem> AZURE_MIRROR_EMBLEM = reg(new CurioSpec(
        "azure_mirror_emblem", "苍镜护心徽", "Azure Mirror Emblem",
        "body", "胸饰", Tier.LEGENDARY, "法抗反伤 · 防爆发震退",
        List.of(
            new AttrEntry("playerstats:staff_damage_reduction", 0.08, Operation.ADDITION, "法杖伤害减免 +8%"),
            new AttrEntry("puffish_attributes:resistance", 0.03, Operation.MULTIPLY_BASE, "通用全伤害减免 +3%")
        ),
        List.of(),
        List.of(
            "§6【苍镜反震】§f单次承受敌方玩家 §c≥10 点§f 结算后净伤害时，",
            "周身炸开灵能光环：将 §b30%§f（上限 §b4.5 点§f）以魔法伤害反弹给攻击者，",
            "并将周围 §e4 格§f 内所有敌方强力震退。"
        ),
        "冷却 16 秒 · 仅响应敌方玩家爆发攻击（不响应缩圈真伤）",
        List.of(
            "专治高爆秒杀流（凝视降罚、血怒斩杀、满蓄光矢、星弹集火）。",
            "震退光环能瞬间打断战士贴脸连招，为自己争取喝药/位移窗口。",
            "推荐职业：全职业决赛圈防猝死顶级胸饰。"
        )
    ));

    // ==================== 5. 项链 (necklace) ====================
    public static final RegistryObject<AureliaCurioItem> PURITY_PENDANT = reg(new CurioSpec(
        "purity_pendant", "清净吊坠", "Purity Pendant",
        "necklace", "项链", Tier.RARE, "韧性减控 · 抗异常状态",
        List.of(
            new AttrEntry("minecraft:generic.armor", 2.0, Operation.ADDITION, "护甲值 +2")
        ),
        List.of("减速/虚弱/中毒/凋零/失明/黑暗持续时间 -35%"),
        List.of(
            "§d【明心抗压】§f受到强控或致盲效果（重减速/失明/黑暗/定身）时，",
            "立即自动获得 §b2 秒抗性提升 I§f，防止被控期间一套秒杀。"
        ),
        "抗性触发冷却 15 秒 · 负面时长缩减实时常驻生效",
        List.of(
            "大幅削弱凝视失明、折跃冰爆减速、霜棘陷阱及毒药水的压制时长。",
            "推荐职业：最怕吃控暴毙的突进战士、风筝弓手与核心辅助。"
        )
    ));

    public static final RegistryObject<AureliaCurioItem> DESPERATION_HEARTLOCK = reg(new CurioSpec(
        "desperation_heartlock", "绝境心锁链", "Desperation Heartlock",
        "necklace", "项链", Tier.LEGENDARY, "低血护盾 · 绝境净化",
        List.of(
            new AttrEntry("minecraft:generic.max_health", 4.0, Operation.ADDITION, "最大生命值 +4（+2 颗心）")
        ),
        List.of(),
        List.of(
            "§6【绝境护心】§f生命值跌破 §c35%§f 时瞬间爆发金色护幕：",
            "立即获得 §e6 点吸收护盾（5 秒）§f与 §b3 秒速度 II§f，",
            "并瞬间净化自身当前的§f减速、失明与黑暗§f效果。"
        ),
        "冷却 45 秒 · 护盾 5 秒到期后自动回收未消耗部分",
        List.of(
            "常驻血量严格克制在 +4，避免放大辅助群体盾造成失衡。",
            "危机时刻自动套盾 + 加速 + 解盲，极大提升残血反打与撤退容错。",
            "推荐职业：所有职业在禁复活决赛圈的极强保命项链。"
        )
    ));

    // ==================== 6. 首饰 (head) ====================
    public static final RegistryObject<AureliaCurioItem> SHADOWSEER_CIRCLET = reg(new CurioSpec(
        "shadowseer_circlet", "窥影头环", "Shadowseer Circlet",
        "head", "首饰", Tier.RARE, "雷达反隐 · 残血追踪",
        List.of(),
        List.of("周期性主动侦测 22 格内潜伏目标"),
        List.of(
            "§d【窥影脉冲】§f每 §e6 秒§f 自动扫描周围 §e22 格§f：",
            "强制揭示范围内§b隐身中§f或§c生命值 ≤40%§f 的敌方玩家，",
            "施加 §e2.5 秒发光§f 并在行动栏提示发现目标数量。"
        ),
        "扫描周期 6 秒 · 仅锁定非友方存活玩家",
        List.of(
            "完美反制紫/金箱隐身药水与【幽影替身符】的隐身偷袭与逃遁。",
            "在 Aurelia 复杂室内楼层与城墙巷战中极易抓住残血收割机会。",
            "推荐职业：队伍侦察位、追杀收割战士与游侠弓手。"
        )
    ));

    public static final RegistryObject<AureliaCurioItem> STARVAULT_CROWN = reg(new CurioSpec(
        "starvault_crown", "星穹王冠", "Starvault Crown",
        "head", "首饰", Tier.LEGENDARY, "免盲抗暗 · 团队星辉光环",
        List.of(
            new AttrEntry("minecraft:generic.max_health", 4.0, Operation.ADDITION, "最大生命值 +4（+2 颗心）")
        ),
        List.of("永久免疫失明、黑暗与反胃状态"),
        List.of(
            "§6【星穹号令】§f每 §e12 秒§f 释放一次星辉脉冲，",
            "使 §e12 格§f 内所有存活友方（含自身）获得 §b4 秒攻速 +10% & 移速 +8%§f。"
        ),
        "脉冲周期 12 秒 · 多个星穹王冠增益刷新不叠加",
        List.of(
            "永久免疫失明与黑暗，直接废除凝视法杖与折跃冰爆的致盲干扰。",
            "4 人小队团战中持续拉高全队机动与输出节奏。",
            "推荐职业：辅助与团队指挥核心位毕业首饰。"
        )
    ));

    // ==================== 7. 背饰 (back) ====================
    public static final RegistryObject<AureliaCurioItem> WINDRIDER_CAPE = reg(new CurioSpec(
        "windrider_cape", "乘风滑翔披风", "Windrider Cape",
        "back", "背饰", Tier.RARE, "立体机动 · 塔楼借风",
        List.of(),
        List.of("摔落伤害 -50%"),
        List.of(
            "§d【御风着陆】§f从 §e≥5 格§f 高处落地时（完美联动城墙塔楼/轻功/勾爪），",
            "脚下卷起青风气流，立即获得 §b3 秒移速 +22%§f 与 §e3 秒跳跃提升 I§f。"
        ),
        "触发冷却 10 秒 · 摔落减免常驻生效",
        List.of(
            "Aurelia 城邦拥有 85 座高塔与百格落差，本披风让高低差转点如履平地。",
            "落地瞬间爆速既可高速追击残敌，也能瞬间脱离包夹。",
            "推荐职业：全职业通用跑图与高机动打法。"
        )
    ));

    public static final RegistryObject<AureliaCurioItem> METEOR_WARCLOAK = reg(new CurioSpec(
        "meteor_warcloak", "陨星战披", "Meteor Warcloak",
        "back", "背饰", Tier.LEGENDARY, "高空砸击 · 陨星震荡波",
        List.of(),
        List.of("摔落伤害 -65%"),
        List.of(
            "§6【天坠陨星】§f从 §e≥8 格§f 高处落地时向周围 §e5 格§f 引爆陨星冲击波，",
            "对范围内敌方造成 §c5.0 ~ 8.0 点§f 物理范围伤害（随高度递增封顶）",
            "并造成强力浮空，伴随炽金星尘环爆发。"
        ),
        "冷却 18 秒 · 严格遵循友军保护不误伤队友",
        List.of(
            "配合【魔导机械勾爪】、轻功三段跳或城墙巡道空降开团极其炸裂！",
            "8 格落高造成 5.0 伤，16 格及以上封顶 8.0 伤，高空先手开团神装。",
            "推荐职业：开团战士、高空突袭流玩家，娱乐与实战兼备。"
        )
    ));

    // ==================== 8. 腰带 (belt) ====================
    public static final RegistryObject<AureliaCurioItem> PURIFIER_BELT = reg(new CurioSpec(
        "purifier_belt", "净界抗毒腰带", "Purifier Belt",
        "belt", "腰带", Tier.RARE, "缩圈对策 · 极限进圈续航",
        List.of(),
        List.of("大逃杀缩圈外真实伤害 -30%"),
        List.of(
            "§d【净界渡厄】§f身处毒圈外时大幅减免缩圈真伤；",
            "当你在吃毒后成功§a跨入安全区§f，瞬间净化气息回复 §a4.0 点生命§f。"
        ),
        "进圈回血冷却 20 秒 · 无直接交战面板，专攻地图运营",
        List.of(
            "精准拦截 pvpbattle 缩圈真伤（不干扰虚空跌落与普通战斗伤害）。",
            "适合前期贪金箱、后期绕毒圈偷袭背身，以及与箭袋进行腰带位取舍。",
            "推荐场景：大逃杀中后期圈边卡毒、绕后运营专用。"
        )
    ));

    public static final RegistryObject<AureliaCurioItem> ARCANE_ENGINE_BELT = reg(new CurioSpec(
        "arcane_engine_belt", "魔导引擎腰带", "Arcane Engine Belt",
        "belt", "腰带", Tier.LEGENDARY, "勾爪超载 · 战术卷轴增幅",
        List.of(),
        List.of("深度联动魔导机械勾爪与大逃杀战术卷轴"),
        List.of(
            "§6【动能过载】§f使用§b魔导机械勾爪§f摆荡脱手后 §e2.5 秒§f 内：",
            "获得 §b移速 +20%§f，且下一次命中敌方玩家伤害 §c+15%§f（上限 §c+3.0 点§f）；",
            "§6【卷轴护佑】§f使用传送/束缚/恶魔/复活卷轴后立即获 §e3 秒抗性提升 I§f。"
        ),
        "勾爪攻击增幅冷却 8 秒 · 卷轴护佑冷却 10 秒",
        List.of(
            "开局全员自带魔导机械勾爪，戴上此腰带瞬间化身立体机动刺客！",
            "使用传送卷轴落地或恶魔卷轴开团时自带 3 秒抗性 I，大幅提升容错。",
            "推荐职业：全职业立体机动高手。"
        )
    ));

    // ==================== 9. 护符 (charm) ====================
    public static final RegistryObject<AureliaCurioItem> CRIMSON_BOUNTY_CHARM = reg(new CurioSpec(
        "crimson_bounty_charm", "猩红赏金符", "Crimson Bounty Charm",
        "charm", "护符", Tier.RARE, "击杀成长 · 高风险滚雪球",
        List.of(),
        List.of("本局击杀叠层成长（上限 5 层，死亡清零）"),
        List.of(
            "§d【血色悬赏】§f每击杀 1 名敌方玩家叠加 §e1 层赏金§f（最多 §c5 层§f）：",
            "每层提供 §c+3% 全武器/法杖/弓箭伤害§f 与 §b+2% 移速§f",
            "（满层总计 §c+15% 全伤 / +10% 移速§f，周身散发猩红微光）。"
        ),
        "无击杀冷却 · 阵亡或对局重置时赏金层数清零",
        List.of(
            "大逃杀前期 0~2 圈激进找架打可快速叠满 5 层，以战养战！",
            "层数存储在饰品本身并绑定佩戴状态，取下或阵亡即失去加成。",
            "推荐职业：个人能力强、主打收割的战士/法师/弓手。"
        )
    ));

    public static final RegistryObject<AureliaCurioItem> PHANTOM_DECOY_CHARM = reg(new CurioSpec(
        "phantom_decoy_charm", "幽影替身符", "Phantom Decoy Charm",
        "charm", "护符", Tier.LEGENDARY, "致命替身 · 烟雾假身脱战",
        List.of(),
        List.of("高光翻盘底牌（不消耗物品，长冷却循环）"),
        List.of(
            "§6【幽影蝉蜕】§f承受敌方/环境§c致死伤害§f时自动触发替身：",
            "抵挡本次致命伤并保留 §a2.0 点生命§f，原地炸开浓雾与幻影粒子，",
            "立即获得 §b2.5 秒隐身 + 移速 +40% + 1 秒短暂无敌§f 供极限脱身。"
        ),
        "冷却 90 秒 · 不抵挡大逃杀缩圈真伤（防止毒圈苟活）",
        List.of(
            "在决赛圈禁复活阶段堪称第二条命，与一次性不死图腾形成定位区分。",
            "触发隐身后仍会被【窥影头环】或发光技能反制，存在策略博弈。",
            "推荐职业：全职业决赛圈核心翻盘传说护符。"
        )
    ));

    // ==================== 10. 通用饰品 (curio) ====================
    public static final RegistryObject<AureliaCurioItem> CONCORD_SIGIL = reg(new CurioSpec(
        "concord_sigil", "同心契印", "Concord Sigil",
        "curio", "饰品", Tier.RARE, "小队协同 · 圣光急救连线",
        List.of(),
        List.of("12 格内存在存活队友时激活常驻同心光环"),
        List.of(
            "§d【并肩同心】§f12 格内有存活队友时，自身获得 §b全免伤 +4%§f",
            "且脱战时每 §e2 秒回复 1 点生命§f；",
            "§d【急难共济】§f10 格内队友血量低于 §c30%§f 时，自动牵引圣光连线",
            "瞬间为其回复 §a4.0 点生命§f。"
        ),
        "急救连线冷却 25 秒 · 自动兼容 FTB Teams / 小队分组",
        List.of(
            "专为 Aurelia 4 人小队模式打造，拉满抱团推进与残血救援体验。",
            "队友吃连线治疗时双方之间会渲染一条清晰的金色圣光粒子束。",
            "推荐职业：双排/四排小队辅助与联动前排。"
        )
    ));

    public static final RegistryObject<AureliaCurioItem> HYPER_MORPH_CORE = reg(new CurioSpec(
        "hyper_morph_core", "超维变身核", "Hyper Morph Core",
        "curio", "饰品", Tier.LEGENDARY, "五大变身器 & 无限原石联动",
        List.of(
            new AttrEntry("playerstats:crit_chance", 0.04, Operation.ADDITION, "全武器/技能暴击率 +4%"),
            new AttrEntry("playerstats:crit_damage", 0.12, Operation.ADDITION, "暴击伤害 +12%")
        ),
        List.of("整合包专属终极联动核心"),
        List.of(
            "§6【变身超维共振】§f处于任意自制变身形态（钢铁侠/蜘蛛侠/小丑/",
            "美国队长/凋零风暴）时，额外激活 §b全免伤 +6% & 移速 +10%§f，",
            "变身期间击杀敌方立即获 §e4 秒力量 I + 4 点吸收盾§f；",
            "§6【原石共鸣】§f背包每携带 1 颗不同§d无限原石§f，额外 §c暴击率 +1.5%§f（上限 +9%）。"
        ),
        "变身击杀增益冷却 12 秒 · 原石暴击动态实时结算",
        List.of(
            "完美串联本整合包特色的五大英雄/反派变身器与六颗无限原石！",
            "未变身时亦提供基础暴击面板，拿到变身器或原石后战力质变。",
            "推荐场景：拾取紫/金箱变身器或收集无限原石时绝对核心。"
        )
    ));

    public static final RegistryObject<CreativeModeTab> CREATIVE_TAB = TABS.register("aurelia_curios", () ->
        CreativeModeTab.builder()
            .title(Component.literal("Aurelia PvP 饰品"))
            .icon(() -> new ItemStack(STARVAULT_CROWN.get()))
            .displayItems((params, output) -> {
                for (RegistryObject<AureliaCurioItem> ro : ALL_LIST) {
                    output.accept(ro.get());
                }
            })
            .build()
    );

    private static RegistryObject<AureliaCurioItem> reg(CurioSpec spec) {
        RegistryObject<AureliaCurioItem> ro = ITEMS.register(spec.id(), () -> new AureliaCurioItem(spec));
        ALL_LIST.add(ro);
        return ro;
    }

    public static List<RegistryObject<AureliaCurioItem>> all() {
        return Collections.unmodifiableList(ALL_LIST);
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
    }

    private CurioItems() {}
}
