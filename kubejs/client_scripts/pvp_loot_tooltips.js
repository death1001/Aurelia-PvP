// 补全战利品箱子中 12 件自制模组物品缺失/不完整的物品栏悬停描述（Tooltip）
// 所有数值均核对自对应模组源码与 saves/Aurelia/serverconfig 配置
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

    // 1. 巧克力（原版 Item 类未实现 appendHoverText，补全完整说明）
    event.addAdvanced('joker:chocolate', function (item, advanced, text) {
        addIfMissing(text, '§6手持交互：§f吸引未招募的方块小丑前来讨食', '吸引未招募的方块小丑');
        addIfMissing(text, '§a右键小丑：§f未招募时招募为己方战友；已招募时回复 12 点生命', '招募为己方战友');
        addIfMissing(text, '§d自己食用：§f获得 3 秒巧克力效果，可免疫【巧克力领域】扣血', '巧克力领域');
    });

    // 2. 滚木辣条（原版 Item 类未实现 appendHoverText，补全完整说明）
    event.addAdvanced('spiderman:latiao', function (item, advanced, text) {
        addIfMissing(text, '§6手持交互：§f吸引未招募的方块蜘蛛侠前来讨食', '吸引未招募的方块蜘蛛侠');
        addIfMissing(text, '§a右键蜘蛛侠：§f未招募时招募为己方战友；已招募时回复 12 点生命', '招募为己方战友');
        addIfMissing(text, '§d自己食用：§f获得 3 秒滚木辣条效果，可免疫【辣条领域】扣血', '辣条领域');
    });

    // 3. 方块小丑 刷怪蛋
    event.addAdvanced('joker:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名中立的方块小丑', '中立的方块小丑');
        addIfMissing(text, '§a招募方式：§f手持【巧克力】右键即可招募为己方战友（再次右键回血 12 点）', '招募为己方战友');
    });

    // 4. 方块蜘蛛侠 刷怪蛋
    event.addAdvanced('spiderman:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名中立的方块蜘蛛侠', '中立的方块蜘蛛侠');
        addIfMissing(text, '§a招募方式：§f手持【滚木辣条】右键即可招募为己方战友（再次右键回血 12 点）', '招募为己方战友');
    });

    // 5. 贯穿法杖（原 Tooltip 仅显示技能名，补全光束数值与 Z/X/C 技能效果与冷却）
    event.addAdvanced('lumenstaff:piercer', function (item, advanced, text) {
        addIfMissing(text, '§8── 技能详情 ──', '技能详情');
        addIfMissing(text, '  §b[左键] 光束 §7— 射程 64 格，每 0.5s 造成 5.5 魔法伤害', '每 0.5s 造成 5.5');
        addIfMissing(text, '  §b[Z] 星轮八曜 §7(7s CD) §f— 召唤 8 颗追踪星轮，命中爆炸半径 2.5 格（5 伤/颗）', '7s CD');
        addIfMissing(text, '  §b[X] 天罚刻印 §7(6s CD) §f— 准星指地展开半径 7 格法阵，短暂预警后降下 14 魔法伤害光柱', '6s CD');
        addIfMissing(text, '  §b[C] 曙光之龙 §7(16s CD) §f— 召唤光龙盘旋追敌，接触造成 8 魔法伤害', '16s CD');
    });

    // 6. 小丑面具（补全套装护甲属性、领域伤害与机动被动，与蜘蛛侠/凋零风暴对齐）
    event.addAdvanced('joker:joker_mask', function (item, advanced, text) {
        addIfMissing(text, '§b套装属性：§f总护甲 20 §7(头3/胸8/腿6/脚3) §f· 韧性 0 · 击退抗性 0% §7(全套绑定)', '总护甲 20');
        addIfMissing(text, '§e技能补充：§7[V] 附近小丑同步跳舞 · [R] 敌方未吃巧克力每秒受 1 心伤害', '敌方未吃巧克力');
        addIfMissing(text, '§a机动被动：§f空格替换为二段超级跳 · 免疫摔落伤害 · 贴墙自动爬墙', '二段超级跳');
    });

    // 7. 67 会员制餐厅邀请函（补全展开后的领域效果与破解方式）
    event.addAdvanced('banquet67:banquet_invitation', function (item, advanced, text) {
        addIfMissing(text, '§c使用前提：§f需先变身小丑或蜘蛛侠方可右键展开', '需先变身小丑或蜘蛛侠');
        addIfMissing(text, '§d领域效果：§f半径 24 格持续 28 秒，敌方每秒扣饥饿（饥饿<6 每秒受 1 心伤）并遭分身/弹幕压制', '半径 24 格持续 28 秒');
        addIfMissing(text, '§6终结与反制：§f结束触发 12 点终结伤害；吃拌面减伤 70%，第 6 秒后用北极贝砸核心可打断', '12 点终结伤害');
    });

    // 8. 魔导机械勾爪（补回原代码循环漏显示的 tip.3 充能与免摔说明）
    event.addAdvanced('arcanegrapple:grapple', function (item, advanced, text) {
        addIfMissing(text, '§7最多存储 3 次充能 · 每 8 秒恢复 1 次 · 松钩免摔 4 秒', '最多存储 3 次充能');
    });

    // 9. 弦月 · 落星神弓（补全无需箭矢、左键冷却与 Z/X/C 冷却及核心数值）
    event.addAdvanced('crescentbow:crescent_bow', function (item, advanced, text) {
        addIfMissing(text, '§e自带能量箭矢 · 无需背包带箭 §7（左键三连矢 2.5s CD / 4伤×3；满弦黄金区 13 伤破盾 2.5s）', '无需背包带箭');
        addIfMissing(text, '§7冷却：§6[Z] §f9s §7｜ §6[X] §f10s（9.5伤，每次反弹+2） §7｜ §6[C] §f18s（56格射程/半径5.5格）', '56格射程');
    });

    // 10. 逐星 · 魔导连弩（补全重矢消耗/冷却与 Z/X/C 冷却及核心数值）
    event.addAdvanced('starbolt:starbolt_crossbow', function (item, advanced, text) {
        addIfMissing(text, '§e无需箭矢 §7（左键 5 伤；右键耗 2 发 / 2.5s CD / 9 伤破盾 2.5s）', '右键耗 2 发');
        addIfMissing(text, '§7冷却：§b[Z] §f8s §7｜ §b[X] §f11s（半径4.2格/3.5s） §7｜ §b[C] §f16s（持续4.5s/溅射4.5伤）', '半径4.2格');
    });

    // 11. 无限手套（补全左键伤害与右键响指的真实淘汰规则）
    event.addAdvanced('infinitygauntlet:infinity_gauntlet', function (item, advanced, text) {
        addIfMissing(text, '§c响指效果：§f从同维度所有存活玩家（含自己与队友）中随机淘汰一半，无视护甲与不死图腾', '随机淘汰一半');
        addIfMissing(text, '§7限制：每局对局全局仅可成功响指 1 次；主手左键附带 +7 拳击伤害', '每局对局全局仅可成功响指');
    });

    // 12. 恶魔卷轴（补全具体作用半径）
    event.addAdvanced('pvpbattle:demon_scroll', function (item, advanced, text) {
        addIfMissing(text, '§7生效范围：以自身为中心的 §f8 格 §7球形半径内所有敌方单位', '8 格');
    });
});
