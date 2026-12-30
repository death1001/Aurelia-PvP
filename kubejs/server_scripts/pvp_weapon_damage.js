// 武器三分类全伤害增幅与投射物/延时技能/史诗格斗追踪系统（严格兼容 team_protection.js）

if (!global.pvpDamageBonusCache) {
    global.pvpDamageBonusCache = {};
}

var ServerPlayerClass = Java.loadClass('net.minecraft.server.level.ServerPlayer');
var PlayerClass = Java.loadClass('net.minecraft.world.entity.player.Player');
var ProjectileClass = Java.loadClass('net.minecraft.world.entity.projectile.Projectile');
var AbstractArrowClass = Java.loadClass('net.minecraft.world.entity.projectile.AbstractArrow');
var ThrownTridentClass = Java.loadClass('net.minecraft.world.entity.projectile.ThrownTrident');
var MobEffectsClass = Java.loadClass('net.minecraft.world.effect.MobEffects');
var DamageTypeTagsClass = Java.loadClass('net.minecraft.tags.DamageTypeTags');
var LivingEntityClass = Java.loadClass('net.minecraft.world.entity.LivingEntity');
var SoundEventsClass = Java.loadClass('net.minecraft.sounds.SoundEvents');
var SoundSourceClass = Java.loadClass('net.minecraft.sounds.SoundSource');
var UUIDClass = Java.loadClass('java.util.UUID');

var GazeDamageContextClass = null;
try { GazeDamageContextClass = Java.loadClass('abyss.GazeDamageContext'); } catch (ignored) {}

var PlayerStatsAPIClass = null;
try {
    PlayerStatsAPIClass = Java.loadClass('pvp.playerstats.PlayerStatsAPI');
} catch (err) {
    PlayerStatsAPIClass = null;
}

var EpicFightDamageSourceClass = null;
try {
    EpicFightDamageSourceClass = Java.loadClass('yesman.epicfight.world.damagesource.EpicFightDamageSource');
} catch (err) {
    EpicFightDamageSourceClass = null;
}

var EntityKineticBulletClass = null;
try {
    EntityKineticBulletClass = Java.loadClass('com.tacz.guns.entity.EntityKineticBullet');
} catch (err) {
    EntityKineticBulletClass = null;
}

var EXCLUDED_ITEM_ID = 'magicbroom:magic_broom';
var PVP_DMG_TAG_REGEX = /^pvp_dmg_(weapons|staves|bows)_(\d+)(?:_[a-z0-9_]+)?$/;
var CAPTAIN_SHIELD_PROJECTILE_TYPE = 'captainamerica:shield_projectile';
var NON_WEAPON_PROJECTILE_TYPES = {
    'ironman:laser': true,
    'ironman:micro_missile': true,
    'joker:card': true,
    'spiderman:web': true,
    'witherstorm:wither_bomb': true,
    'banquet67:milk_projectile': true,
    'banquet67:sausage_projectile': true,
    'banquet67:arctic_shell_projectile': true,
    'tacz:bullet': true
};

function isTaczGunDamage(source, directEntity) {
    if (EntityKineticBulletClass != null && directEntity != null && (directEntity instanceof EntityKineticBulletClass)) {
        return true;
    }
    if (directEntity != null && String(directEntity.type) === 'tacz:bullet') {
        return true;
    }
    if (source != null) {
        var dmgType = String(source.getType());
        if (dmgType === 'tacz.bullet' || dmgType === 'tacz.bullet_ignore_armor' ||
            dmgType === 'tacz.bullet_void' || dmgType === 'tacz.bullet_void_ignore_armor' ||
            dmgType.indexOf('tacz.') === 0) {
            return true;
        }
    }
    return false;
}

// 凝视（thegaze:gaze_staff）延时降罚与受击追踪表
var gazePendingStrikes = [];
var gazeRecentCast = {};
var gazeTargetLinks = {};

// 亚历克斯圣金重战斧（alexweapon:alex_axe）协同斩击短窗口追踪
var alexAxeRecentHit = {};

global.clearPvpSkillCombatState = function (uuidStr) {
    if (!uuidStr) return;
    delete gazeRecentCast[uuidStr];
    delete alexAxeRecentHit[uuidStr];

    var remaining = [];
    for (var i = 0; i < gazePendingStrikes.length; i++) {
        if (gazePendingStrikes[i].casterUuid !== uuidStr) {
            remaining.push(gazePendingStrikes[i]);
        }
    }
    gazePendingStrikes = remaining;

    for (var targetUuid in gazeTargetLinks) {
        if (gazeTargetLinks[targetUuid] && gazeTargetLinks[targetUuid].casterUuid === uuidStr) {
            delete gazeTargetLinks[targetUuid];
        }
    }
};

function getItemWeaponCategory(stack) {
    if (!stack || stack.isEmpty()) return null;
    if (String(stack.id) === EXCLUDED_ITEM_ID) return null;
    if (stack.hasTag('pvp_skills:weapons')) return 'weapons';
    if (stack.hasTag('pvp_skills:staves')) return 'staves';
    if (stack.hasTag('pvp_skills:bows')) return 'bows';
    return null;
}

function getPlayerBerserkWeaponBonusPct(player) {
    if (!player || !player.level || !player.level.server) return 0;
    try {
        var pd = player.persistentData;
        if (!pd || !pd.contains('pvp_berserk_dmg_pct') || !pd.contains('pvp_berserk_expire')) return 0;
        var expire = Number(pd.getLong('pvp_berserk_expire'));
        var now = Number(player.level.server.getOverworld().getTime());
        if (now > expire) return 0;
        var pct = Number(pd.getInt('pvp_berserk_dmg_pct'));
        return pct > 0 ? pct : 0;
    } catch (err) {
        return 0;
    }
}

function getPlayerClassTempWeaponBonusPct(player, weaponCat) {
    if (!player || !weaponCat || !player.level || !player.level.server) return 0;
    try {
        var pd = player.persistentData;
        var pctKey = 'pvp_class_dmg_' + weaponCat + '_pct';
        var expKey = 'pvp_class_dmg_' + weaponCat + '_expire';
        if (!pd || !pd.contains(pctKey) || !pd.contains(expKey)) return 0;
        var expire = Number(pd.getLong(expKey));
        var now = Number(player.level.server.getOverworld().getTime());
        if (now > expire) return 0;
        var pct = Number(pd.getInt(pctKey));
        return pct > 0 ? pct : 0;
    } catch (err) {
        return 0;
    }
}

function getPlayerWeaponDamageBonusPct(player, weaponCat) {
    if (!player || !weaponCat) return 0;
    var uuidStr = String(player.uuid);
    var cached = global.pvpDamageBonusCache[uuidStr];
    if (!cached) {
        cached = { weapons: 0, staves: 0, bows: 0 };
        var arr = player.tags.toArray();
        for (var i = 0; i < arr.length; i++) {
            var match = PVP_DMG_TAG_REGEX.exec(String(arr[i]));
            if (match) {
                var cat = match[1];
                var pct = parseInt(match[2], 10);
                if (!isNaN(pct) && pct > 0) {
                    cached[cat] = (cached[cat] || 0) + pct;
                }
            }
        }
        global.pvpDamageBonusCache[uuidStr] = cached;
    }
    return (cached[weaponCat] || 0)
        + getPlayerBerserkWeaponBonusPct(player)
        + getPlayerClassTempWeaponBonusPct(player, weaponCat);
}

function getServerPlayerByUuid(level, uuidStr) {
    if (!level || !uuidStr) return null;
    var server = level.server;
    if (!server) return null;
    try {
        return server.playerList.getPlayer(UUIDClass.fromString(uuidStr));
    } catch (err) {
        return null;
    }
}

function getOverworldTick(level) {
    if (!level || !level.server) return 0;
    return Number(level.server.getOverworld().getTime());
}

function pruneGazeState(level) {
    var nowOverworld = getOverworldTick(level);

    var nextStrikes = [];
    for (var i = 0; i < gazePendingStrikes.length; i++) {
        var s = gazePendingStrikes[i];
        if (nowOverworld <= s.overworldExpireTick) {
            nextStrikes.push(s);
        }
    }
    gazePendingStrikes = nextStrikes;

    for (var castUuid in gazeRecentCast) {
        var rec = gazeRecentCast[castUuid];
        if (!rec || nowOverworld > rec.overworldExpireTick) {
            delete gazeRecentCast[castUuid];
        }
    }

    for (var targetUuid in gazeTargetLinks) {
        var link = gazeTargetLinks[targetUuid];
        if (!link || nowOverworld > link.overworldExpireTick) {
            delete gazeTargetLinks[targetUuid];
        }
    }
}

function hasActiveSwordmagicSkill(player) {
    if (!player || !player.level || !player.level.server) return false;
    try {
        var nbt = player.nbt;
        if (!nbt || !nbt.contains('ForgeData')) return false;
        var forgeData = nbt.getCompound('ForgeData');
        if (!forgeData.contains('PlayerPersisted')) return false;
        var persisted = forgeData.getCompound('PlayerPersisted');
        if (!persisted.contains('swordmagic')) return false;

        var sm = persisted.getCompound('swordmagic');
        var overworldTime = Number(player.level.server.getOverworld().getTime());
        var windows = {
            'swordmagic:dash_slash': 75,
            'swordmagic:slot_2': 36,
            'swordmagic:slot_3': 115
        };

        for (var skillKey in windows) {
            if (sm.contains(skillKey)) {
                var entry = sm.getCompound(skillKey);
                var endTick = Number(entry.getLong('end'));
                var totalTicks = Number(entry.getInt('total'));
                if (totalTicks > 0 && endTick > 0) {
                    var castTick = endTick - totalTicks;
                    if (overworldTime >= castTick && overworldTime <= castTick + windows[skillKey]) {
                        return true;
                    }
                }
            }
        }
    } catch (err) {}
    return false;
}

function hasActiveAlexAxeWindow(player) {
    if (!player || !player.level) return false;
    var uuidStr = String(player.uuid);
    var rec = alexAxeRecentHit[uuidStr];
    if (!rec) return false;
    var nowTick = Number(player.level.getTime());
    var dim = String(player.level.dimension);
    return rec.dimension === dim && nowTick >= rec.tick && nowTick <= rec.tick + 2;
}

function resolveSpawnedProjectileCategory(entity, owner) {
    if (EntityKineticBulletClass != null && (entity instanceof EntityKineticBulletClass)) {
        return 'none';
    }
    var entityType = String(entity.type);
    if (NON_WEAPON_PROJECTILE_TYPES[entityType]) {
        return 'none';
    }
    if (entityType === CAPTAIN_SHIELD_PROJECTILE_TYPE) {
        if (Item.of('captainamerica:shield').hasTag('pvp_skills:weapons')) {
            return 'weapons';
        }
        return null;
    }

    if (entity instanceof ThrownTridentClass) {
        if (Item.of('minecraft:trident').hasTag('pvp_skills:weapons')) {
            return 'weapons';
        }
        return null;
    }

    if (owner.isUsingItem()) {
        var useCat = getItemWeaponCategory(owner.getUseItem());
        if (useCat) return useCat;
    }

    if (entity instanceof AbstractArrowClass) {
        if (owner.mainHandItem && owner.mainHandItem.hasTag('pvp_skills:bows')) return 'bows';
        if (owner.offHandItem && owner.offHandItem.hasTag('pvp_skills:bows')) return 'bows';
    }

    var mainCat = getItemWeaponCategory(owner.mainHandItem);
    if (mainCat) return mainCat;
    return getItemWeaponCategory(owner.offHandItem);
}

// 1. 投射物与召唤物生成瞬间记录发射时的武器分类标签与归属者 UUID
EntityEvents.spawned(function (event) {
    if (!event.level || event.level.isClientSide()) return;
    var entity = event.entity;
    if (!entity) return;

    var isProjectile = entity instanceof ProjectileClass;
    var hasOwnerFn = typeof entity.getOwner === 'function';
    if (!isProjectile && !hasOwnerFn) return;

    var owner = null;
    try {
        if (hasOwnerFn) {
            owner = entity.getOwner();
        }
    } catch (err) {
        owner = null;
    }

    if (!owner || !(owner instanceof PlayerClass)) return;

    var cat = resolveSpawnedProjectileCategory(entity, owner);
    if (typeof global.aureliaSignatureArrow === 'function') global.aureliaSignatureArrow(entity, owner, cat === 'none' ? null : cat);
    if (!cat) return;

    entity.persistentData.putString('pvp_weapon_cat', cat);
    entity.persistentData.putString('pvp_shooter_uuid', String(owner.uuid));
});

// 2. 追踪凝视法杖（thegaze:gaze_staff）蓄力施法结束，记录 2 秒（40 tick）后降罚
global.aureliaOnStaffFinished = function (event) {
    var caster = event.entity;
    if (!caster || caster.level.isClientSide()) return;
    if (!(caster instanceof ServerPlayerClass)) return;
    if (String(caster.usedItemHand) !== 'MAIN_HAND') return;

    var stack = event.item;
    if (!stack || stack.isEmpty()) return;
    if (String(stack.id) !== 'thegaze:gaze_staff') return;

    var casterUuid = String(caster.uuid);
    var dim = String(caster.level.dimension);
    var nowTick = Number(caster.level.getTime());
    var nowOverworld = getOverworldTick(caster.level);

    pruneGazeState(caster.level);
    gazePendingStrikes.push({
        casterUuid: casterUuid,
        dimension: dim,
        x: Number(caster.x),
        y: Number(caster.y),
        z: Number(caster.z),
        dueTick: nowTick + 40,
        overworldExpireTick: nowOverworld + 60
    });
    gazeRecentCast[casterUuid] = {
        dimension: dim,
        expireTick: nowTick + 60,
        overworldExpireTick: nowOverworld + 60
    };
};

// 3. 只读监听凝视惩罚前施加的失明/黑暗效果，建立目标 -> 施法者短效关联（绝不干预 team_protection.js）
global.aureliaOnMarkedEffect = function (event) {
    var target = event.entity;
    if (!target || target.level.isClientSide()) return;

    var effectInst = event.effectInstance;
    var source = event.effectSource;
    if (!effectInst || !(source instanceof ServerPlayerClass)) return;

    var effect = effectInst.effect;
    if (effect !== MobEffectsClass.BLINDNESS && effect !== MobEffectsClass.DARKNESS) return;

    pruneGazeState(target.level);

    var sourceUuid = String(source.uuid);
    var dim = String(target.level.dimension);
    var nowTick = Number(target.level.getTime());
    var nowOverworld = getOverworldTick(target.level);

    var matchedCaster = false;
    var recent = gazeRecentCast[sourceUuid];
    if (recent && recent.dimension === dim && nowTick <= recent.expireTick) {
        matchedCaster = true;
    } else {
        for (var i = 0; i < gazePendingStrikes.length; i++) {
            var s = gazePendingStrikes[i];
            if (s.casterUuid === sourceUuid && s.dimension === dim && nowTick >= s.dueTick - 5 && nowTick <= s.dueTick + 5) {
                matchedCaster = true;
                break;
            }
        }
    }

    if (matchedCaster) {
        gazeTargetLinks[String(target.uuid)] = {
            casterUuid: sourceUuid,
            cat: 'staves',
            expireTick: nowTick + 2,
            overworldExpireTick: nowOverworld + 2
        };
    }
};

function resolveGazeStrikeAttacker(target) {
    // Gaze 1.2 C scopes the real caster to this single synchronous 14-HP damage event.
    // Retain the old right-use heuristic for older Gaze versions; neither Z/X nor the 3.5 judgment enters this path.
    if (GazeDamageContextClass != null) {
        var scopedCaster = GazeDamageContextClass.skyOwner(target);
        if (scopedCaster) return scopedCaster;
    }
    var dim = String(target.level.dimension);
    var nowTick = Number(target.level.getTime());
    var targetUuid = String(target.uuid);

    var link = gazeTargetLinks[targetUuid];
    if (link) {
        if (nowTick <= link.expireTick) {
            var linkedCaster = getServerPlayerByUuid(target.level, link.casterUuid);
            if (linkedCaster) return linkedCaster;
        } else {
            delete gazeTargetLinks[targetUuid];
        }
    }

    for (var i = gazePendingStrikes.length - 1; i >= 0; i--) {
        var s = gazePendingStrikes[i];
        if (s.dimension !== dim) continue;
        if (nowTick >= s.dueTick - 3 && nowTick <= s.dueTick + 3) {
            var dx = Number(target.x) - s.x;
            var dy = Number(target.y) - s.y;
            var dz = Number(target.z) - s.z;
            var distSq = dx * dx + dy * dy + dz * dz;
            if (distSq <= 4096.0 || (target instanceof PlayerClass)) {
                var caster = getServerPlayerByUuid(target.level, s.casterUuid);
                if (caster) return caster;
            }
        }
    }
    return null;
}

// 4. 统一 LivingHurtEvent 伤害解析与最终增幅倍率放大
global.aureliaOnWeaponHurt = function (event) {
    if (!event || event.isCanceled() || event.amount <= 0) return;
    var target = event.entity;
    if (!target || target.level.isClientSide()) return;

    var source = event.source;
    if (!source) return;

    var attackerPlayer = null;
    var weaponCategory = null;
    var srcEntity = source.getActual();
    var directEntity = source.getImmediate();

    // 永恒枪械工坊（TaCZ）保持独立结算：不吃职业武器增伤/减免、物理增伤与 RPG 随机暴击，仅保留原生爆头
    if (isTaczGunDamage(source, directEntity)) {
        return;
    }

    var isGazeDelayedStrike = false;

    // 路径 1：凝视 2 秒延时巨眼降罚（msgId == "magic", entity == null, directEntity == null, 14.0F）
    if (
        srcEntity == null &&
        directEntity == null &&
        String(source.getType()) === 'magic' &&
        Math.abs(Number(event.amount) - 14.0) < 0.05
    ) {
        var gazeCaster = resolveGazeStrikeAttacker(target);
        if (gazeCaster) {
            attackerPlayer = gazeCaster;
            weaponCategory = 'staves';
            isGazeDelayedStrike = true;
        }
    }
    // 凝视瞬发 Z/X：显式标记只在当次同步伤害回调有效，避免克隆包装实体身份导致归属丢失。
    else if (String(source.getType()) === 'indirectMagic' && GazeDamageContextClass != null && GazeDamageContextClass.skillOwner(target) != null) {
        attackerPlayer = GazeDamageContextClass.skillOwner(target);
        weaponCategory = 'staves';
    }
    // 路径 2：投射物与召唤物（弓箭、弩箭、三叉戟、具有 getOwner 的召唤物）
    else if (
        (directEntity != null && directEntity !== srcEntity) ||
        (srcEntity != null && !(srcEntity instanceof ServerPlayerClass))
    ) {
        var carrier = directEntity != null ? directEntity : srcEntity;
        var cat = null;
        var shooterUuid = null;

        if (carrier && carrier.persistentData) {
            cat = String(carrier.persistentData.getString('pvp_weapon_cat') || '');
            shooterUuid = String(carrier.persistentData.getString('pvp_shooter_uuid') || '');
        }
        if (!cat && srcEntity && srcEntity !== carrier && !(srcEntity instanceof ServerPlayerClass) && srcEntity.persistentData) {
            cat = String(srcEntity.persistentData.getString('pvp_weapon_cat') || '');
            if (!shooterUuid) {
                shooterUuid = String(srcEntity.persistentData.getString('pvp_shooter_uuid') || '');
            }
        }

        if (srcEntity instanceof ServerPlayerClass) {
            attackerPlayer = srcEntity;
        } else {
            var ownerCandidate = null;
            try {
                if (directEntity && typeof directEntity.getOwner === 'function') {
                    ownerCandidate = directEntity.getOwner();
                }
                if (!ownerCandidate && srcEntity && typeof srcEntity.getOwner === 'function') {
                    ownerCandidate = srcEntity.getOwner();
                }
            } catch (err) {
                ownerCandidate = null;
            }
            if (ownerCandidate instanceof ServerPlayerClass) {
                attackerPlayer = ownerCandidate;
            } else if (shooterUuid) {
                attackerPlayer = getServerPlayerByUuid(target.level, shooterUuid);
            }
        }

        var directType = directEntity != null ? String(directEntity.type) : '';
        if (NON_WEAPON_PROJECTILE_TYPES[directType] || cat === 'none') {
            weaponCategory = null;
        } else if (cat === 'weapons' || cat === 'staves' || cat === 'bows') {
            weaponCategory = cat;
        } else if (directType === CAPTAIN_SHIELD_PROJECTILE_TYPE && Item.of('captainamerica:shield').hasTag('pvp_skills:weapons')) {
            weaponCategory = 'weapons';
        } else if (directEntity instanceof ThrownTridentClass && Item.of('minecraft:trident').hasTag('pvp_skills:weapons')) {
            weaponCategory = 'weapons';
        }
    }
    // 路径 3：玩家直接攻击（史诗格斗连招 / 主手快速判定 / 切武器慢路径技能兜底）
    else if (srcEntity instanceof ServerPlayerClass && (directEntity === srcEntity || directEntity == null)) {
        attackerPlayer = srcEntity;

        var isEpicFight = EpicFightDamageSourceClass != null && (source instanceof EpicFightDamageSourceClass);
        if (isEpicFight && typeof source.getUsedItem === 'function') {
            weaponCategory = getItemWeaponCategory(source.getUsedItem());
        } else {
            var mainHand = attackerPlayer.mainHandItem;
            var mainCat = getItemWeaponCategory(mainHand);
            if (mainCat !== 'weapons' && (hasActiveSwordmagicSkill(attackerPlayer) || hasActiveAlexAxeWindow(attackerPlayer))) {
                weaponCategory = 'weapons';
            } else {
                weaponCategory = mainCat;
                if (weaponCategory === 'weapons' && mainHand && String(mainHand.id) === 'alexweapon:alex_axe') {
                    alexAxeRecentHit[String(attackerPlayer.uuid)] = {
                        dimension: String(attackerPlayer.level.dimension),
                        tick: Number(attackerPlayer.level.getTime())
                    };
                }
            }
        }
    }

    // 路径 3B：非玩家生物攻击（用于让受击玩家的各类武器伤害减免在 PvE 中同样生效）
    else if (srcEntity instanceof LivingEntityClass && !(srcEntity instanceof ServerPlayerClass)) {
        weaponCategory = getItemWeaponCategory(srcEntity.mainHandItem);
    }

    // 兜底：若由 classskills / 自制武器 / 变身器通过 pvp_skill_damage_cat 显式指定了分类（或显式 'none' 隔离手持武器标签），优先采纳
    var explicitNone = false;
    if (attackerPlayer instanceof ServerPlayerClass) {
        try {
            var pdSkill = attackerPlayer.persistentData;
            if (pdSkill && pdSkill.contains('pvp_skill_damage_cat')) {
                var explicitCat = String(pdSkill.getString('pvp_skill_damage_cat') || '');
                if (explicitCat === 'none') {
                    weaponCategory = null;
                    explicitNone = true;
                } else if (explicitCat === 'weapons' || explicitCat === 'staves' || explicitCat === 'bows') {
                    weaponCategory = explicitCat;
                }
            }
        } catch (eSkillCat) {}
    }

    // 兜底：若为箭矢投射物且尚未归类（例如骷髅射出的箭），归入弓箭类供受击者弓箭减免生效
    if (!weaponCategory && !explicitNone && directEntity instanceof AbstractArrowClass) {
        weaponCategory = 'bows';
    }

    var finalAmount = Number(event.amount);
    var modified = false;

    // ========== 进攻端统一增幅与 RPG 暴击 ==========
    if (attackerPlayer instanceof ServerPlayerClass) {
        // 1. 三类武器全伤害加成（技能树 Tag + 狂暴 Buff + playerstats 属性）
        if (weaponCategory === 'weapons' || weaponCategory === 'staves' || weaponCategory === 'bows') {
            var tagBonusPct = getPlayerWeaponDamageBonusPct(attackerPlayer, weaponCategory);
            var attrBonusFrac = 0.0;
            if (PlayerStatsAPIClass != null) {
                try {
                    attrBonusFrac = Number(PlayerStatsAPIClass.getAttributeWeaponDamageBonus(attackerPlayer, weaponCategory));
                } catch (e1) {}
            }
            var totalWeaponMult = Math.max(0.1, 1.0 + tagBonusPct / 100.0 + attrBonusFrac);
            if (Math.abs(totalWeaponMult - 1.0) > 0.0001) {
                finalAmount *= totalWeaponMult;
                modified = true;
            }
        }

        // 2. 物理伤害加成 / 凝视延时魔法伤害加成兜底
        if (PlayerStatsAPIClass != null) {
            var msgId = String(source.getType());
            var isMagicDamage = msgId === 'magic' || msgId === 'indirectMagic';
            if (!isMagicDamage) {
                try {
                    if (source.is(DamageTypeTagsClass.WITCH_RESISTANT_TO)) {
                        isMagicDamage = true;
                    }
                } catch (e2) {}
            }

            if (!isMagicDamage) {
                try {
                    var physBonus = Number(PlayerStatsAPIClass.getPhysicalDamageBonus(attackerPlayer));
                    if (Math.abs(physBonus) > 0.0001) {
                        finalAmount *= Math.max(0.1, 1.0 + physBonus);
                        modified = true;
                    }
                } catch (e3) {}
            } else if (isGazeDelayedStrike) {
                // 仅在 entity == null 的凝视延时降罚路径补齐 puffish_attributes 魔法增伤，避免普通魔法重复叠乘
                try {
                    var magicBonus = Number(PlayerStatsAPIClass.getMagicDamageBonus(attackerPlayer));
                    if (Math.abs(magicBonus) > 0.0001) {
                        finalAmount *= Math.max(0.1, 1.0 + magicBonus);
                        modified = true;
                    }
                } catch (e4) {}
            }

            // 3. 全武器/技能通用 RPG 概率暴击判定（默认 5% 暴击率 / 150% 暴击伤害）
            try {
                var critChance = Number(PlayerStatsAPIClass.getCritChance(attackerPlayer));
                var critDamage = Number(PlayerStatsAPIClass.getCritDamage(attackerPlayer));
                if (critChance > 0.0 && critDamage > 1.0 && Math.random() < critChance) {
                    finalAmount *= critDamage;
                    modified = true;
                    try {
                        attackerPlayer.persistentData.putLong('pvp_last_crit_tick', getOverworldTick(attackerPlayer.level));
                        attackerPlayer.persistentData.putString('pvp_last_crit_target', String(target.uuid));
                    } catch (eCritMark) {}
                    var tLevel = target.level;
                    tLevel.spawnParticles('minecraft:crit', true, target.x, target.y + target.bbHeight * 0.6, target.z, 0.35, 0.35, 0.35, 14, 0.25);
                    tLevel.spawnParticles('minecraft:enchanted_hit', true, target.x, target.y + target.bbHeight * 0.6, target.z, 0.25, 0.25, 0.25, 8, 0.15);
                    tLevel.playSound(null, target.x, target.y, target.z, SoundEventsClass.PLAYER_ATTACK_CRIT, SoundSourceClass.PLAYERS, 0.85, 1.15);
                }
            } catch (e5) {}
        }
    }

    // ========== 防守端：三类武器伤害减免（上限由配置钳制，默认 80%） ==========
    if (
        PlayerStatsAPIClass != null &&
        target instanceof ServerPlayerClass &&
        (weaponCategory === 'weapons' || weaponCategory === 'staves' || weaponCategory === 'bows')
    ) {
        try {
            var reduction = Number(PlayerStatsAPIClass.getWeaponDamageReduction(target, weaponCategory));
            if (reduction > 0.0001) {
                finalAmount *= Math.max(0.0, 1.0 - reduction);
                modified = true;
            }
        } catch (e6) {}
    }

    if (modified && !isFinite(finalAmount)) throw new Error("Invalid weapon damage");
    if (modified) {
        event.setAmount(Math.max(0.0, finalAmount));
    }
};
