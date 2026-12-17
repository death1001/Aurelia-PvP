// 注册消耗性技能点道具：kubejs:skill_point_crystal（技能结晶）
StartupEvents.registry('item', function (event) {
    event.create('kubejs:skill_point_crystal')
        .maxStackSize(64)
        .rarity('rare')
        .glow(true)
        .tooltip(Text.translatable('tooltip.kubejs.skill_point_crystal.use'));
});
