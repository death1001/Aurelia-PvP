package pvp.classskills;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 整合包统一物品栏详细说明（按住 Shift 展开完整机制与数值）。
 * 覆盖全部 15 个自研模组的武器、变身器、特殊装备、卷轴与功能道具。
 */
@Mod.EventBusSubscriber(modid = ClassSkillsMod.MOD_ID, value = Dist.CLIENT)
public final class AureliaTooltips {

    private record Entry(String summary, List<String> details) {}

    private static final Component SHIFT_HINT = Component.literal("§8按住 §7[Shift] §8查看详细机制与数值");
    private static final Map<String, Entry> ENTRIES = new HashMap<>();

    static {
        // ==================== 一、武器类 ====================
        put("eastaff:ea", "§6乖离剑 · 三段法术武器（Z / X / C）", List.of(
                "§e基础属性：§f钻石剑底板 +4 攻击，攻速 -2.6（不可修复）",
                "§b[Z] 空间裂隙 §7(2.8s CD) §f— 70° 扇形范围，造成 §c14 §f点魔法伤害",
                "§b[X] 天之锁 §7(12s CD) §f— 半径 12 格束缚敌方，每跳 §c2 §f点魔法伤害",
                "§b[C] 王之财宝 §7(45s CD) §f— 高空 48 格展开光门，半径 48 格持续 20 波剑雨（每波 §c8 §f点魔法伤害）"
        ));

        put("excalibur:excalibur", "§6誓约胜利之剑 · 圣剑三技（Z / X / C）", List.of(
                "§e基础属性：§f钻石剑底板 +3 攻击，攻速 -2.4",
                "§b[Z] 风王铁槌 §7(3.2s CD) §f— 100° 扇形风压斩击，造成 §c21 §f点魔法伤害",
                "§b[X] 阿瓦隆反击 §7(7s 失手CD) §f— 0.7s 格挡窗口，受击时 6 格内反击 §c12 §f点伤害并强力击退",
                "§b[C] 誓约胜利之剑 §7(18s CD) §f— 0.5s 蓄力后发射 42 格圣光洪流（持续 2s），造成 §c36 §f点魔法伤害"
        ));

        put("guandao:guandao", "§6青龙偃月刀 · 重型长柄武器（Z / X / C）", List.of(
                "§e基础属性：§f下界合金底板 +5 攻击，攻速 -3.0，近战命中可积攒强化状态",
                "§b[Z] 一技能 §7(5s CD) §f— 12 格范围斩击（强化状态延伸至 17 格）",
                "§b[X] 二技能 §7(9s CD) §f— 突进/横扫控场连段",
                "§b[C] 三技能 §7(24s CD) §f— 终结重斩爆发"
        ));

        put("lumenstaff:piercer", "§6光杖 · 远程三技圣光法杖（Z / X / C）", List.of(
                "§b[Z] 光矛穿刺 §f— 直线穿透光束，走魔法伤害事件",
                "§b[X] 圣光柱/区域 §f— 圆柱范围魔法打击与控制",
                "§b[C] 终极圣辉 §f— 大范围高额魔法爆发（自动排除友方与己方随从）"
        ));

        put("starbolt:starbolt_crossbow", "§6星弩 · 追踪光矢连弩（Z / X / C）", List.of(
                "§e机制：§f享受弓/弩弹速属性加成，发射高速星光追踪箭矢",
                "§b[Z] 滑步射击 §f— 灵活位移并齐射追踪箭",
                "§b[X] 星链牵引 §f— 锁定目标施加星光束缚",
                "§b[C] 超载模式 §f— 进入超载状态，大幅强化射速与箭矢威力"
        ));

        put("thegaze:gaze_staff", "§6凝视法杖 · 远程瞳术控制法杖", List.of(
                "§e机制：§f右键/施法释放凝视领域与射线，压制视野内目标",
                "§7· 内置长冷却（最长 120s），自动遵循 PvP 友伤保护规则"
        ));

        put("arcanegrapple:grapple", "§6奥术抓钩枪 · 128 格超远立体机动", List.of(
                "§e核心数值：§f最大射程 §a128 格 §f· 最大绳长 §a140 格 §f· 牵引速度 §a2.5",
                "§e冷却机制：§f空钩/短钩 §70.3s CD §f· 完整牵引 §71.5s CD",
                "§a被动：§f脱钩后保留 4s 摔落缓冲保护，松手保留 2.3 倍惯性甩飞"
        ));

        put("infinitygauntlet:infinity_gauntlet", "§6无限手套 · 镶嵌 6 颗无限宝石的终极神器", List.of(
                "§e机制：§f主手可近战攻击；集齐/切换 6 颗宝石可触发对应权能",
                "§7· 力量(7s) / 空间(12s) / 现实(10s) / 灵魂(18s) / 时间(11s) / 心灵(9s)"
        ));
        put("infinitygauntlet:power_stone", "§5力量宝石 · 无限宝石（7s CD）", List.of("§e机制：§f释放高额紫能冲击波，破坏与击退范围敌人"));
        put("infinitygauntlet:space_stone", "§9空间宝石 · 无限宝石（12s CD）", List.of("§e机制：§f瞬间空间折跃/传送，大幅提升战场机动性"));
        put("infinitygauntlet:reality_stone", "§c现实宝石 · 无限宝石（10s CD）", List.of("§e机制：§f展开现实结界，干扰并削弱范围内敌人"));
        put("infinitygauntlet:soul_stone", "§6灵魂宝石 · 无限宝石（18s CD）", List.of("§e机制：§f汲取/震慑灵魂，造成强力爆发与回复效果"));
        put("infinitygauntlet:time_stone", "§a时间宝石 · 无限宝石（11s CD）", List.of("§e机制：§f操纵时间流速，减速敌人或回溯自身状态"));
        put("infinitygauntlet:mind_stone", "§e心灵宝石 · 无限宝石（9s CD）", List.of("§e机制：§f发射心灵光束控制/干扰敌方目标"));

        // ==================== 二、变身器与特殊装备类 ====================
        put("spiderman:transform_item", "§6蜘蛛侠变身器 · 右键变身 / 解除（接管职业技能栏）", List.of(
                "§b套装属性：§f总护甲 20 §7(头3/胸8/腿6/脚3) §f· 韧性 0 · 击退抗性 0% §7(全套绑定)",
                "§e职业技能替换（V / B / R）：",
                "  §b[V] 蛛丝减速 §7(5s CD) §f— 发射蛛丝，命中施加 3s 缓慢 II",
                "  §b[B] 蛛丝拉扯 §7(10s CD) §f— 发射蛛丝，命中将敌人拉向自身",
                "  §b[R] 辣条领域 §7(5min CD) §f— 半径 12 格持续 30s，敌方未吃辣条每秒受 1 心魔法伤害",
                "§a机动被动：§f空格超级跳（地面免费，空中续跳消耗 4 点耐力） · 免疫摔落伤害 · 贴墙自动爬墙"
        ));

        put("witherstorm:wither_storm_morpher", "§5凋零风暴变身器 · 右键变身 / 解除（接管职业技能栏）", List.of(
                "§b套装属性：§f总护甲 20 §7(头3/胸8/腿6/脚3) §f· 韧性 12 · 击退抗性 40% §7(下界合金级/全套绑定)",
                "§e职业技能替换（V / B / R）：",
                "  §d[V] 重力立场 §7(20s CD) §f— 半径 16 格，2s 预警后造成 §c5 §f点伤害 + 缓慢 III + 飘浮 I (5s)",
                "  §d[B] 凋零炸弹 §7(5发充能/每5s回1发) §f— 半径 4 格爆炸造成 §c10 §f点伤害并小幅击飞",
                "  §d[R] 风暴 §7(35s CD/持续6s) §f— 锁定 26 格内最多 2 名敌人发射射线，每次 §c11 §f点伤害 + 凋零 II (3s)"
        ));

        put("joker:joker_mask", "§a小丑面具 · 右键变身 / 解除方块胖小丑", List.of(
                "§b套装属性：§f总护甲 20 §7(头3/胸8/腿6/脚3) §f，变身强制穿戴全套战甲",
                "§e职业技能替换（V / B / R）：",
                "  §d[V] 转圈舞 §7(30s CD) §f— 跳起 + 10秒50%概率免伤，附近小丑同步跳舞",
                "  §d[B] 发射卡牌 §7(3s CD) §f— 立体扑克牌，60格/秒，50米内不下坠，命中6点伤害",
                "  §d[R] 巧克力领域 §7(5min CD) §f— 半径12格持续30s，敌方未吃巧克力每秒受1心伤害",
                "§a机动被动：§f空格超级跳（地面免费，空中续跳消耗 4 点耐力） · 免疫摔落伤害 · 贴墙自动爬墙"
        ));
        put("joker:transformer", "§a小丑变身器 · 右键变身 / 解除方块胖小丑", List.of(
                "§b套装属性：§f总护甲 20 §7(头3/胸8/腿6/脚3) §f，变身强制穿戴全套战甲",
                "§e职业技能替换（V / B / R）：",
                "  §d[V] 转圈舞 §7(30s CD) §f— 跳起 + 10秒50%概率免伤，附近小丑同步跳舞",
                "  §d[B] 发射卡牌 §7(3s CD) §f— 立体扑克牌，60格/秒，50米内不下坠，命中6点伤害",
                "  §d[R] 巧克力领域 §7(5min CD) §f— 半径12格持续30s，敌方未吃巧克力每秒受1心伤害",
                "§a机动被动：§f空格超级跳（地面免费，空中续跳消耗 4 点耐力） · 免疫摔落伤害 · 贴墙自动爬墙"
        ));

        put("qinggong:eagle_chestplate", "§b飞鹰胸甲 · 钻石级轻功机动护甲", List.of(
                "§b装备属性：§f护甲 8 · 盔甲韧性 2.0 · 耐久 528 · 附魔亲和 10（同钻石胸甲）",
                "§a轻功被动：§f穿戴于胸甲槽时授予 1 段抛物线轻功跳跃（消耗 4 点耐力），当次落地免疫摔落伤害"
        ));

        // ==================== 三、战术卷轴、消耗品与功能道具 ====================
        put("pvpbattle:teleport_scroll", "§b传送卷轴 · 战术突袭卷轴", List.of(
                "§e机制：§f右键打开目标菜单，可将自身传送至选定敌方玩家附近安全地形",
                "§7· 地形搜索失败不消耗道具，带独立使用冷却"
        ));
        put("pvpbattle:revival_scroll", "§a复活卷轴 · 团队救援卷轴", List.of(
                "§e机制：§f右键选择已阵亡的同队队友并将其复活重返战场",
                "§7· 仅限对局内队友，带独立使用冷却"
        ));
        put("pvpbattle:binding_scroll", "§e束缚卷轴 · 战术控制卷轴", List.of(
                "§e机制：§f右键锁定敌方目标施加长时间强力束缚控制，限制其位移"
        ));
        put("pvpbattle:demon_scroll", "§c恶魔卷轴 · 高风险高回报战术卷轴", List.of(
                "§e机制：§f右键释放恶魔契约效果，大幅强化爆发或对敌方施加诅咒压制"
        ));
        put("pvpbattle:swap_scroll", "§d交换卷轴 · 阵营改写战术卷轴", List.of(
                "§e机制：§f按住右键瞄准 24 格内玩家并用滚轮切模式，松开右键生效并全图播报",
                "§7· ① 加入对方队伍  ② 交换对方队伍  ③ 将对方拉入己方队伍（左键取消）"
        ));
        put("flashbang:flashbang", "§e闪光蛋 · 战术致盲投掷物", List.of(
                "§e机制：§f右键投掷，碰墙反弹并在落地约 1 秒后引爆（最长 3 秒保险引爆）",
                "§7· 32 格内直视起爆点触发随机全屏画面与音效，背身或掩体后可躲避"
        ));

        put("geminiitems:pill", "§d神秘药丸 · 概率赌命强化道具", List.of(
                "§e右键服用触发随机判定（对局结束自动重置）：",
                "  §a50% §f永久增加 §a+1 颗心 §f最大生命值",
                "  §e49% §f永久减少 §c-1 颗心 §f最大生命值（归零则暴毙）",
                "  §41% §f当场暴毙"
        ));

        put("magicbroom:magic_broom", "§b魔法扫帚 · 蓄力召唤飞行载具", List.of(
                "§e机制：§f长按右键蓄力召唤并骑乘魔法扫帚，支持空中高速机动",
                "§7· 按 Left Ctrl 下降，载具受击会被击落"
        ));

        put("pvploot:player_compass", "§e玩家指南针 · 追踪最近敌方玩家", List.of(
                "§e机制：§f右键/手持实时指向同维度最近的敌方玩家方向与距离（自动忽略队友）"
        ));
        put("pvploot:treasure_compass", "§6寻宝指南针 · 追踪附近物资箱", List.of(
                "§e机制：§f右键扫描并指向附近未开启的普通/稀有/传奇物资箱位置"
        ));

        put("skyportal:portal_array", "§b天空传送阵 · 配对双向传送方块", List.of(
                "§e核心数值：§f蓄力 §a1s §f· 传送冷却 §73s §f· 落地无敌保护 §a1.5s",
                "§7· 放置两个传送阵并配对后，站立蓄力即可高速双向传送"
        ));

        put("spiderman:latiao", "§c滚木辣条 · 蜘蛛侠招募 / 领域保命道具", List.of(
                "§e随从交互：§f手持吸引野生蜘蛛侠；右键招募，右键己方蜘蛛侠回血 §a12 点",
                "§e食用效果：§f右键吃下获得 §a3s 滚木辣条效果§f，期间免疫蜘蛛侠领域每秒扣血"
        ));

        put("joker:chocolate", "§a巧克力 · 小丑招募 / 领域保命道具", List.of(
                "§e随从交互：§f手持吸引野生小丑；右键招募，右键己方小丑回血12点",
                "§e食用效果：§f右键吃下获得 §a3s 巧克力效果§f，期间免疫巧克力领域每秒扣血"
        ));
    }

    private static void put(String id, String summary, List<String> details) {
        ENTRIES.put(id, new Entry(summary, details));
    }

    private AureliaTooltips() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
        if (key == null) return;
        Entry entry = ENTRIES.get(key.toString());
        if (entry == null) return;

        List<Component> tip = event.getToolTip();
        if (tip.isEmpty()) return;

        // 保留第 0 行物品名，以及原版属性/附魔/高级提示行；清理原模组自带的零散描述避免重复
        Component title = tip.get(0);
        List<Component> tail = new ArrayList<>();
        boolean inVanillaTail = false;
        for (int i = 1; i < tip.size(); i++) {
            Component line = tip.get(i);
            String raw = line.getString();
            if (!inVanillaTail && (raw.isEmpty() || raw.contains("在主手") || raw.contains("When in")
                    || raw.contains("护甲") && raw.startsWith("+") || raw.startsWith("minecraft:")
                    || raw.startsWith(key.getNamespace() + ":"))) {
                inVanillaTail = true;
            }
            if (inVanillaTail) {
                tail.add(line);
            }
        }

        tip.clear();
        tip.add(title);
        tip.add(Component.literal(entry.summary()));
        if (Screen.hasShiftDown()) {
            for (String d : entry.details()) {
                tip.add(Component.literal(d));
            }
        } else {
            tip.add(SHIFT_HINT);
        }
        tip.addAll(tail);
    }
}
