// 补全未由 AureliaTooltips 统一覆写、或需保留原模组动态充能/配置说明的自研物品 Tooltip
// 所有基础数值均核对自对应模组 Java 源码与 config 配置（不含职业/属性后续增伤）
// 说明：arcanegrapple (3.0.0-alpha1) 自管说明，此处不追加或修改任何旧数值。
ItemEvents.tooltip(function (event) {
    function hasSubstring(textList, needle) {
        for (var i = 0; i < textList.size(); i++) {
            var entry = textList.get(i);
            if (entry != null && String(entry.getString()).indexOf(needle) !== -1) {
                return true;
            }
        }
        return false;
    }

    function addIfMissing(textList, line, uniqueKey) {
        if (!hasSubstring(textList, uniqueKey)) {
            textList.add(Text.of(line));
        }
    }

    function removeMatching(textList, needles) {
        for (var i = textList.size() - 1; i >= 1; i--) {
            var entry = textList.get(i);
            if (entry == null) continue;
            var str = String(entry.getString());
            for (var j = 0; j < needles.length; j++) {
                if (str.indexOf(needles[j]) !== -1) {
                    textList.remove(i);
                    break;
                }
            }
        }
    }

    // 1. 刷怪蛋（原版 ForgeSpawnEggItem 无自带说明，补全伙伴/Boss 召唤与招募规则）
    event.addAdvanced('joker:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名中立的方块小丑（100 生命，低血逃跑脱驯）', '中立的方块小丑');
        addIfMissing(text, '§a招募方式：§f手持【巧克力】右键招募为己方战友（再次右键回血 12 点）', '招募为己方战友');
    });

    event.addAdvanced('spiderman:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名中立的方块蜘蛛侠（100 生命，低血逃跑脱驯）', '中立的方块蜘蛛侠');
        addIfMissing(text, '§a招募方式：§f手持【滚木辣条】右键招募为己方战友（再次右键回血 12 点）', '招募为己方战友');
    });

    event.addAdvanced('ironman:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名中立的钢铁侠（100 生命，低血逃跑脱驯）', '中立的钢铁侠');
        addIfMissing(text, '§a招募方式：§f手持【钢铁侠能量棒】右键招募为己方战友（再次右键回血 12 点）', '钢铁侠能量棒');
    });

    event.addAdvanced('captainamerica:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名中立的美国队长（100 生命，中距掷盾基础 7.5 伤）', '中立的美国队长');
        addIfMissing(text, '§a招募方式：§f手持【美国队长能量棒】右键招募为己方战友（再次右键回血 12 点）', '美国队长能量棒');
    });

    event.addAdvanced('hulk:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名野生浩克（140 生命 / 8 护甲 / 75% 抗击退）', '野生浩克');
        addIfMissing(text, '§a招募方式：§f手持【自助餐炒饭】右键驯服（每次 1/3 概率，至多 3 次必成，再次右键回血 25 点）', '自助餐炒饭');
    });

    event.addAdvanced('thanos:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名野生灭霸（240 生命 / 10 护甲，死亡触发 10 格 20 伤亡语响指）', '野生灭霸');
        addIfMissing(text, '§a招募方式：§f手持【小浣熊的浮木】右键 30% 概率驯服（失败不激怒，驯服后右键切坐下/跟随）', '小浣熊的浮木');
    });

    event.addAdvanced('zulan_titan:zulan_titan_spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤祖蓝泰坦 Boss（1500 生命 / 12 护甲 / 6 韧性，受击苏醒，≤30% 血过载）', '1500 生命');
        addIfMissing(text, '§a击破奖励：§f掉落微型召唤器与反应核各 1，全队回 25% 已损生命并获 120s 泰坦协议', '泰坦协议');
    });

    event.addAdvanced('white_night:vesper_cantor_spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤白夜·圣骸骑士 Boss（对局内击杀可掉落【白夜圣钟】）', '白夜圣钟');
    });

    // 2. 动态充能/配置自管物品补充（保留原模组动态行数，仅按需补全缺失的精确规则）
    event.addAdvanced('infinitygauntlet:infinity_gauntlet', function (item, advanced, text) {
        addIfMissing(text, '§c响指规则：§f主背包与快捷栏(不含副手)集齐六色宝石右键触发，随机淘汰同维度半数存活参赛者（含自身与队友，无视护甲与不死图腾）', '随机淘汰');
        addIfMissing(text, '§7限制：需 ≥2 名合规玩家，每局全局限成功 1 次，触发永久消耗手套与六色宝石各 1（创造亦消耗）；主手左键基础 +7 攻', '每局全局限成功 1 次');
    });

    event.addAdvanced('pvpbattle:holy_bell', function (item, advanced, text) {
        addIfMissing(text, '§7放置与限制：右键 6 格内坚固方块放置，破碎/结束后 2s 恢复冷却；领域内封禁传送、卷轴与丘比特，主人死亡/离场即解除', '6 格内坚固方块');
    });

    event.addAdvanced('pvpbattle:cupid_arrow', function (item, advanced, text) {
        addIfMissing(text, '§7细节：空投 30% 概率产出，无基础伤害、飞行 5s 消散，可被正面举盾挡下', '飞行 5s 消散');
    });

    event.addAdvanced('zulan_titan:zulan_mini_summoner', function (item, advanced, text) {
        addIfMissing(text, '§7补充属性：2s 冷却 · 8 护甲 / 3 韧性 / 75% 抗击退 / 最多 2 浮游单元 · 18 格护航索敌', '8 护甲');
    });

    event.addAdvanced('zulan_titan:zulan_reactor_core', function (item, advanced, text) {
        addIfMissing(text, '§7补充细节：浮游单元 30 HP，20 格内每 1.8s 射基础 4.5 魔伤（主人死亡/切维度消失）；蓝环跳过 1.05 格可躲', '每 1.8s 射基础 4.5');
    });

    // 3. 伴随能量棒与当前版本变身器/武器补充（classskills 重新编译后由 AureliaTooltips 统一接管，不重复）
    event.addAdvanced('ironman:energy', function (item, advanced, text) {
        addIfMissing(text, '§b所属伙伴：§f钢铁侠专用招募 / 回血道具（不可食用）', '钢铁侠专用');
        addIfMissing(text, '§a右键钢铁侠：§f未招募时招募为己方战友；已招募时回复 12 点生命', '回复 12 点生命');
    });

    event.addAdvanced('captainamerica:ration', function (item, advanced, text) {
        addIfMissing(text, '§b所属伙伴：§f美国队长专用招募 / 回血道具（不可食用）', '美国队长专用');
        addIfMissing(text, '§a右键美国队长：§f未招募时招募为己方战友；已招募时回复 12 点生命', '回复 12 点生命');
    });

    event.addAdvanced('ironman:transformer', function (item, advanced, text) {
        addIfMissing(text, '§b战甲与反应堆：§f护甲 20 (3/8/6/3) · 韧性 0 · 免摔伤；能量上限 100（耗能停回 1s，接地 12/s 回复）', '能量上限 100');
        addIfMissing(text, '§7基础数值：V 8×5 伤(全中 40) · B 6×3.5 魔伤(10 格/全中 21) · R 6 伤/枚(限 6 发=36) · 飞行 8 能+12/s · 双空手右键 4 能', '8×5 伤');
    });

    event.addAdvanced('captainamerica:morpher', function (item, advanced, text) {
        addIfMissing(text, '§b绑定战甲：§f护甲 20 (3/8/6/3) · 韧性 0 · 抗击退 0%（不损坏）；振金共鸣持续 6s', '振金共鸣持续 6s');
        addIfMissing(text, '§7补充：B 反击基础 8~14 物伤+2s 缓慢 II；C 初锁 16 格 / 链弹 9 格', '初锁 16 格');
    });

    event.addAdvanced('captainamerica:shield', function (item, advanced, text) {
        addIfMissing(text, '§e基础属性：§f基础 10.5 攻 / 2.0 攻速（绑定版不损坏，左键不破坏方块）', '基础 10.5 攻');
        addIfMissing(text, '§7技能基础值：Z 6s CD / 16 格穿 2 敌 16 伤 · X 14s CD / 2.5s 6 格屏障 · C 16s CD / 4 敌 15 伤', '16 格穿 2 敌');
    });

    event.addAdvanced('hulk:morpher', function (item, advanced, text) {
        addIfMissing(text, '§7补充：免疫摔伤；V 常规落地全半径基础 13 伤；怒气 ≥25 连击溅射 / ≥50 减伤 6% 且 V 7 格 / ≥75 抗击退 +12%', '常规落地全半径基础 13 伤');
    });

    event.addAdvanced('crescentbow:crescent_bow', function (item, advanced, text) {
        addIfMissing(text, '§e主手不损坏免带箭 §7（左键 2.5s CD 3×基础 4 伤；右键速射 5 / 满弦 9 / 黄金区 0.7~1.1s 13 伤破盾 2.5s）', '主手不损坏免带箭');
        addIfMissing(text, '§7冷却：§6[Z] §f9s(1.5s滞空/2.5s免摔) §7｜ §6[X] §f10s(9.5 伤，每弹 +2) §7｜ §6[C] §f18s(56 格/半径 11 格/5波×5×6.5)', '半径 11 格');
    });

    event.addAdvanced('saiyan:saiyan_morpher', function (item, advanced, text) {
        addIfMissing(text, '§b绑定战甲：§f护甲 20 (3/8/6/3) · 韧性 8.0 · 抗击退 40%（不损坏）· 双击空格限时飞行 3~4s', '韧性 8.0');
        addIfMissing(text, '§d五形态：§f基础→超1(1.12x)→超2(1.25x)→超3(1.38x)→超4(1.55x，耗背包【月光】)；上限 1.80x / 减伤上限 35%', '减伤上限 35%');
        addIfMissing(text, '§7结算：连击与 6 技位(V/B/R+Z/X/C) 经源码终伤 ×2.0、蓄力减半；超3 C 降回超2，超4 C 解除变身', '终伤 ×2.0');
    });

    event.addAdvanced('banquet67:banquet_invitation', function (item, advanced, text) {
        addIfMissing(text, '§c使用前提：§f变身小丑或蜘蛛侠（或创造）右键展开（不消耗，90s CD）；同队双人 16 格内按 C 亦可融合', '90s CD');
        addIfMissing(text, '§d领域效果：§f半径 24 格持续 28s+3s 终结（核心 80 HP），敌方每秒 -1 饱食(<6 每秒基础 2 伤)并受牵引禁传', '核心 80 HP');
        addIfMissing(text, '§6终结与反制：§f终结基础 12 魔伤；吃拌面减伤 70%(终结前禁打本体)，第 6s 后用北极贝砸核心可破域', '基础 12 魔伤');
    });
});
