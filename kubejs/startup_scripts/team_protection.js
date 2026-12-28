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
        if (typeof entity.getOwnerUUID === 'function') {
            var ownerUuid = entity.getOwnerUUID();
            if (ownerUuid && entity.server && entity.server.playerList) {
                var ownerPlayer = entity.server.playerList.getPlayer(ownerUuid);
                if (ownerPlayer) return ownerPlayer;
            }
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
    var teamB = getAlbaTeamTag(ownerB);
    if (teamA && teamB) {
        return teamA === teamB;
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
// 注意：若目标身上已有同类旧效果（例如敌人施加的减速/中毒），还原旧效果快照而不是直接清除，防止变成“免费净化”漏洞
var $MobEffectInstance = Java.loadClass('net.minecraft.world.effect.MobEffectInstance');
ForgeEvents.onEvent('net.minecraftforge.event.entity.living.MobEffectEvent$Added', event => {
    try {
        var target = event.entity;
        var effectInst = event.effectInstance;
        var source = event.effectSource;
        if (!target || !effectInst || !source || source === target) return;
        var effect = effectInst.effect;
        if (!effect || !effect.category) return;
        if (String(effect.category.name()) === 'HARMFUL' && areTeammates(source, target)) {
            var oldInst = event.oldEffectInstance;
            if (oldInst) {
                var restored = new $MobEffectInstance(oldInst);
                target.removeEffect(effect);
                target.addEffect(restored);
            } else {
                target.removeEffect(effect);
            }
        }
    } catch (e) {}
});

// 拦截 TaCZ 枪械子弹对队友（含宠物/召唤物）的伤害、爆头与击退
(function () {
    try {
        Java.loadClass('com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre');
    } catch (e) {
        return;
    }
    ForgeEvents.onEvent('com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre', event => {
        try {
            var target = event.getHurtEntity();
            if (!target) return;
            var attacker = event.getAttacker();
            if (!attacker) {
                var bullet = event.getBullet();
                if (bullet && typeof bullet.getOwner === 'function') {
                    attacker = bullet.getOwner();
                }
            }
            if (!attacker || attacker === target) return;
            if (areTeammates(attacker, target)) {
                event.setCanceled(true);
            }
        } catch (e) {}
    });
})();
