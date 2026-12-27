// 补全战利品箱子中自制模组物品缺失/不完整的物品栏悬停描述（Tooltip）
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

    // 13. 钢铁侠变身器（补全套装护甲属性、三技能精确数值、空手激光与喷气飞行/免摔说明）
    event.addAdvanced('ironman:transformer', function (item, advanced, text) {
        removeMatching(text, [
            '变身 / 解除钢铁侠',
            '职业技能替换',
            '[V] 火力全开',
            '[B] 旋转激光',
            '[R] 导弹齐射',
            '双击跳跃',
            '空手右键'
        ]);
        addIfMissing(text, '§6右键使用：§f变身 / 解除钢铁侠（原护甲自动收入背包）', '变身 / 解除钢铁侠');
        addIfMissing(text, '§b套装属性：§f总护甲 20 §7(头3/胸8/腿6/脚3) §f· 韧性 0 · 击退抗性 0% §7(全套绑定/无限耐久)', '总护甲 20');
        addIfMissing(text, '§e职业技能替换（V / B / R）：', '职业技能替换');
        addIfMissing(text, '  §b[V] 火力全开 §7(10s CD) §f— 向前连发 20 道蓝色激光（1 伤/道，穿透无敌帧，全中 20 伤）', '全中 20 伤');
        addIfMissing(text, '  §b[B] 旋转激光 §7(15s CD) §f— 展开半径 10 格激光圆盘持续 5s（每 0.25s 造成 0.5 魔伤，全中 10 伤）', '全中 10 伤');
        addIfMissing(text, '  §b[R] 导弹齐射 §7(30s CD) §f— 发射 24 枚短距追踪微型导弹（1.5 伤/枚，单目标上限 6 枚 = 9 伤）', '单目标上限 6 枚');
        addIfMissing(text, '§a机动被动：§f双击跳跃喷气飞行 5s（按住上升/松开缓降，落地前不可再起飞）· 免疫摔落伤害', '免疫摔落伤害');
        addIfMissing(text, '§b空手右键：§f发射蓝色激光（3s CD，2 点伤害）', '3s CD，2 点伤害');
    });

    // 14. 美国队长变身器（清理原模组复制残留的钢铁侠描述，补全美队战甲、V/B/R 身体技与 Z/X/C 盾牌技）
    event.addAdvanced('captainamerica:morpher', function (item, advanced, text) {
        removeMatching(text, [
            '钢铁侠',
            '职业技能替换',
            '火力全开',
            '旋转激光',
            '导弹齐射',
            '喷气飞行',
            '蓝色激光'
        ]);
        addIfMissing(text, '§6右键使用：§f变身 / 解除美国队长（原护甲自动收入背包，并发放绑定振金盾牌）', '变身 / 解除美国队长');
        addIfMissing(text, '§b套装属性：§f总护甲 20 §7(头3/胸8/腿6/脚3) §f· 韧性 0 · 击退抗性 0% §7(全套绑定/无限耐久)', '总护甲 20');
        addIfMissing(text, '§e身体格斗技（V / B / R，替换职业技能，无盾可放）：', '身体格斗技');
        addIfMissing(text, '  §b[V] 奔袭擒抱 §7(7s CD) §f— 水平突进 4 格，造成 6 点伤害并施加 1s 僵直', '奔袭擒抱');
        addIfMissing(text, '  §b[B] 格斗卸力 §7(9s CD) §f— 1.2s 近战反制（减伤 40%、反伤 50% 并击退减速；未受击返半 CD）', '格斗卸力');
        addIfMissing(text, '  §b[R] 集结号令 §7(40s CD) §f— 9 格内自身与友方获 18s 速度/力量/抗性 I，轻微震退敌人', '集结号令');
        addIfMissing(text, '§6振金盾牌技（Z / X / C，变身且主手持盾释放）：', '振金盾牌技');
        addIfMissing(text, '  §6[Z] 回旋飞盾 §7(30s CD) §f— 飞出 8 格穿透最多 2 敌（5 伤），撞墙或到上限折返回手', '回旋飞盾');
        addIfMissing(text, '  §6[X] 壁垒护盾 §7(14s CD) §f— 展开 2s 半径 6 格半球屏障，挡弹幕、友军爆炸/坠落伤害减半', '壁垒护盾');
        addIfMissing(text, '  §6[C] 振金弹跳 §7(18s CD) §f— 盾牌在最多 4 名敌人间链式弹跳（5 伤）后折返回手', '振金弹跳');
    });

    // 15. 振金盾牌（补全 Z/X/C 盾牌专属技冷却与具体效果）
    event.addAdvanced('captainamerica:shield', function (item, advanced, text) {
        addIfMissing(text, '  §6[Z] 回旋飞盾 §7(30s CD) §f— 飞出 8 格穿透最多 2 敌（5 伤）后回手', '30s CD');
        addIfMissing(text, '  §6[X] 壁垒护盾 §7(14s CD) §f— 2s 半径 6 格半球屏障，挡弹幕、友军爆炸/坠落减半', '14s CD');
        addIfMissing(text, '  §6[C] 振金弹跳 §7(18s CD) §f— 最多 4 敌链式弹跳（5 伤）后回手', '18s CD');
    });

    // 16. 钢铁侠 刷怪蛋 & 能量棒（区分同名“能量棒”并补全招募/回血说明）
    event.addAdvanced('ironman:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名中立的钢铁侠', '中立的钢铁侠');
        addIfMissing(text, '§a招募方式：§f手持【钢铁侠能量棒】右键即可招募为己方战友（再次右键回血 12 点）', '钢铁侠能量棒');
    });
    event.addAdvanced('ironman:energy', function (item, advanced, text) {
        addIfMissing(text, '§b所属伙伴：§f钢铁侠专用招募 / 回血道具', '钢铁侠专用');
        addIfMissing(text, '§6手持交互：§f吸引未招募的钢铁侠前来跟随', '吸引未招募的钢铁侠');
        addIfMissing(text, '§a右键钢铁侠：§f未招募时招募为己方战友；已招募时回复 12 点生命', '招募为己方战友');
    });

    // 17. 美国队长 刷怪蛋 & 能量棒（区分同名“能量棒”并补全招募/回血说明）
    event.addAdvanced('captainamerica:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名中立的美国队长', '中立的美国队长');
        addIfMissing(text, '§a招募方式：§f手持【美国队长能量棒】右键即可招募为己方战友（再次右键回血 12 点）', '美国队长能量棒');
    });
    event.addAdvanced('captainamerica:ration', function (item, advanced, text) {
        addIfMissing(text, '§b所属伙伴：§f美国队长专用招募 / 回血道具', '美国队长专用');
        addIfMissing(text, '§6手持交互：§f吸引未招募的美国队长前来跟随', '吸引未招募的美国队长');
        addIfMissing(text, '§a右键美国队长：§f未招募时招募为己方战友；已招募时回复 12 点生命', '招募为己方战友');
    });

    // 18. 浩克 刷怪蛋（原版 ForgeSpawnEggItem 无自带说明，补全召唤与驯服/回血方式）
    event.addAdvanced('hulk:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名野生浩克（140 生命，具备狂暴与怒吼击飞）', '野生浩克');
        addIfMissing(text, '§a招募方式：§f手持【自助餐炒饭】右键驯服（最多 3 次必成功，再次右键回血 25 点）', '自助餐炒饭');
    });

    // 19. 灭霸 刷怪蛋（原版 ForgeSpawnEggItem 无自带说明，补全召唤与驯服方式）
    event.addAdvanced('thanos:spawn_egg', function (item, advanced, text) {
        addIfMissing(text, '§6右键地面：§f召唤 1 名野生灭霸（240 生命，死亡触发亡语打响指）', '野生灭霸');
        addIfMissing(text, '§a招募方式：§f手持【小浣熊的浮木】右键 30% 概率驯服（失败不激怒，驯服后右键切换坐下/跟随）', '小浣熊的浮木');
    });

    // 20. 赛亚人变身器（补全护甲属性、五形态阶梯与超四媒介说明）
    event.addAdvanced('saiyan:saiyan_morpher', function (item, advanced, text) {
        addIfMissing(text, '§b套装属性：§f总护甲 20 §7(头3/胸8/腿6/脚3) §f· 韧性 2 · 击退抗性 10% §7(全套绑定)', '总护甲 20');
        addIfMissing(text, '§d五形态阶梯：§f基础 → 超1(1.12x) → 超2(1.25x) → 超3(1.38x) → 超4(1.55x，需背包持有【月光】)', '需背包持有【月光】');
    });
});
