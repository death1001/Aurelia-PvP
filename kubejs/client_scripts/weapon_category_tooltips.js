// 客户端武器分类词条 Tooltip（基于 Item Tag 动态判定，支持后续扩展任意武器模组）
ItemEvents.tooltip(function (event) {
    var WEAPON_TAG_LINES = [
        { tag: 'pvp_skills:weapons', line: '§6【分类：武器】' },
        { tag: 'pvp_skills:staves', line: '§d【分类：法杖】' },
        { tag: 'pvp_skills:bows', line: '§a【分类：弓箭】' }
    ];

    function hasTooltipLine(textList, targetLine) {
        for (var i = 0; i < textList.size(); i++) {
            var entry = textList.get(i);
            if (entry != null && String(entry.getString()) === targetLine) {
                return true;
            }
        }
        return false;
    }

    event.addAdvancedToAll(function (item, advanced, text) {
        if (!item || item.isEmpty()) return;
        if (String(item.id) === 'tacz:modern_kinetic_gun') {
            if (!hasTooltipLine(text, '§e【分类：现代枪械（独立结算）】')) {
                text.add(Text.of('§e【分类：现代枪械（独立结算）】'));
            }
            if (!hasTooltipLine(text, '§7不吃职业武器增伤/RPG暴击，保留原生爆头')) {
                text.add(Text.of('§7不吃职业武器增伤/RPG暴击，保留原生爆头'));
            }
            return;
        }
        for (var i = 0; i < WEAPON_TAG_LINES.length; i++) {
            var spec = WEAPON_TAG_LINES[i];
            if (item.hasTag(spec.tag)) {
                if (!hasTooltipLine(text, spec.line)) {
                    text.add(Text.of(spec.line));
                }
            }
        }
    });
});
