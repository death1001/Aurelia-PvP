// 队伍保护全局兜底脚本（兼容 AlbaHall al_t1~al_t4 + 原版 /team + FTB Teams + Teams Friendly Fire Addon）
// 1. 拦截队友（含宠物/召唤物）之间的所有技能与普攻伤害
// 2. 自动清除队友施加的负面状态效果（HARMFUL），同时保留队友给予的增益效果（BENEFICIAL）

var ALBA_TEAM_TAGS = ['al_t1', 'al_t2', 'al_t3', 'al_t4'];

function resolveOwner(entity) {
    if (!entity) return null;
    try {
        if (typeof entity.getOwner === 'function') {
            var owner = entity.getOwner();
            if (owner) return owner;
        }
    } catch (e) {}
    return entity;
}

function getAlbaTeamTag(entity) {
    if (!entity) return null;
    try {
        var tags = typeof entity.getTags === 'function' ? entity.getTags() : entity.tags;
        if (!tags) return null;
        for (var i = 0; i < ALBA_TEAM_TAGS.length; i++) {
            if (tags.contains(ALBA_TEAM_TAGS[i])) {
                return ALBA_TEAM_TAGS[i];
            }
        }
    } catch (e) {}
    return null;
}

function areTeammates(a, b) {
    if (!a || !b) return false;
    var ownerA = resolveOwner(a);
    var ownerB = resolveOwner(b);
    if (!ownerA || !ownerB) return false;
    if (ownerA.uuid && ownerB.uuid && String(ownerA.uuid) === String(ownerB.uuid)) {
        // 同一人与其自身宠物/召唤物之间也视为友军，但本人对自己(a === b)由调用方排除
        return a !== b;
    }
    var teamA = getAlbaTeamTag(ownerA);
    if (teamA && teamA === getAlbaTeamTag(ownerB)) {
        return true;
    }
    try {
        if (ownerA.isAlliedTo(ownerB) || ownerB.isAlliedTo(ownerA)) {
            return true;
        }
    } catch (e) {}
    return false;
}

// 兜底拦截队友伤害（覆盖普攻、史诗格斗、自定义模组技能与投射物）
ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingAttackEvent', event => {
    try {
        var target = event.entity;
        var source = event.source;
        if (!target || !source) return;
        var attacker = source.getActual() || source.getImmediate();
        if (!attacker || attacker === target) return;
        if (areTeammates(attacker, target)) {
            event.setCanceled(true);
        }
    } catch (e) {}
});

// 拦截队友施加的负面状态效果（减速、中毒、凋零、眩晕等 HARMFUL 效果），保留增益 Buff
ForgeEvents.onEvent('net.minecraftforge.event.entity.living.MobEffectEvent$Added', event => {
    try {
        var target = event.entity;
        var effectInst = event.effectInstance;
        var source = event.effectSource;
        if (!target || !effectInst || !source || source === target) return;
        var effect = effectInst.effect;
        if (!effect || !effect.category) return;
        if (String(effect.category.name()) === 'HARMFUL' && areTeammates(source, target)) {
            target.removeEffect(effect);
        }
    } catch (e) {}
});
