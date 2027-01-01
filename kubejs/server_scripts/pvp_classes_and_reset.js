// 四职业互斥锁职、技能结晶使用、死亡清零原子重置、旧存档对账、OP /resetskills 指令

if (!global.pvpDamageBonusCache) {
    global.pvpDamageBonusCache = {};
}

global.invalidatePvpDamageCache = function (playerOrUuid) {
    if (!playerOrUuid || !global.pvpDamageBonusCache) return;
    var key = typeof playerOrUuid === 'string' ? playerOrUuid : String(playerOrUuid.uuid);
    delete global.pvpDamageBonusCache[key];
};

var PVP_CLASSES = {
    'pvp_skills:warrior': {
        catId: 'pvp_skills:warrior',
        id: 'warrior',
        tag: 'pvp_class_warrior',
        root: 'root_warrior',
        display: '战士'
    },
    'pvp_skills:mage': {
        catId: 'pvp_skills:mage',
        id: 'mage',
        tag: 'pvp_class_mage',
        root: 'root_mage',
        display: '法师'
    },
    'pvp_skills:archer': {
        catId: 'pvp_skills:archer',
        id: 'archer',
        tag: 'pvp_class_archer',
        root: 'root_archer',
        display: '弓箭手'
    },
    'pvp_skills:support': {
        catId: 'pvp_skills:support',
        id: 'support',
        tag: 'pvp_class_support',
        root: 'root_support',
        display: '辅助'
    }
};

var ALL_CLASS_CATS = [
    'pvp_skills:warrior',
    'pvp_skills:mage',
    'pvp_skills:archer',
    'pvp_skills:support'
];

var TRAINING_POINT_SOURCE = 'aurelia_training:practice';

var STANDARD_POINT_SOURCES = [
    'puffish_skills:starting',
    'puffish_skills:commands',
    'puffish_skills:experience',
    'puffish_skills:exchange',
    'puffish_skills:legacy',
    TRAINING_POINT_SOURCE
];

var QINGGONG_TAGS = {
    'pvp_parabolic_jump': true,
    'pvp_parabolic_jump_plus': true,
    'pvp_triple_jump': true,
    'pvp_no_fall_damage': true
};

var KEYSTONE_PAIRS = {
    'warrior_keystone_bastion': 'warrior_keystone_rampage',
    'warrior_keystone_rampage': 'warrior_keystone_bastion',
    'mage_keystone_singularity': 'mage_keystone_astral',
    'mage_keystone_astral': 'mage_keystone_singularity',
    'archer_keystone_sniper': 'archer_keystone_skirmisher',
    'archer_keystone_skirmisher': 'archer_keystone_sniper',
    'support_keystone_sanctuary': 'support_keystone_commander',
    'support_keystone_commander': 'support_keystone_sanctuary'
};

var resettingUuids = {};

function getClassByTag(tagName) {
    for (var i = 0; i < ALL_CLASS_CATS.length; i++) {
        var cfg = PVP_CLASSES[ALL_CLASS_CATS[i]];
        if (cfg.tag === tagName) return cfg;
    }
    return null;
}

function getPlayerClassTags(player) {
    var result = [];
    if (!player || !player.tags) return result;
    var arr = player.tags.toArray();
    for (var i = 0; i < arr.length; i++) {
        var t = String(arr[i]);
        if (t.indexOf('pvp_class_') === 0) {
            result.push(t);
        }
    }
    return result;
}

function getUnlockedRootConfigs(player) {
    var result = [];
    if (!player) return result;
    for (var i = 0; i < ALL_CLASS_CATS.length; i++) {
        var cfg = PVP_CLASSES[ALL_CLASS_CATS[i]];
        if (PufferfishSkills.hasCategory(cfg.catId) && PufferfishSkills.isSkillUnlocked(player, cfg.catId, cfg.root)) {
            result.push(cfg);
        }
    }
    return result;
}

function resolveExistingClassConfig(player, excludeCatId) {
    if (!player) return null;
    var classTags = getPlayerClassTags(player);
    var unlockedRoots = getUnlockedRootConfigs(player);

    // 优先匹配同时拥有职业 Tag 与已解锁根节点的职业
    for (var i = 0; i < classTags.length; i++) {
        var tagCfg = getClassByTag(classTags[i]);
        if (!tagCfg) continue;
        if (excludeCatId && tagCfg.catId === excludeCatId) continue;
        for (var j = 0; j < unlockedRoots.length; j++) {
            if (unlockedRoots[j].catId === tagCfg.catId) {
                return tagCfg;
            }
        }
    }

    // 次选已有职业 Tag
    for (var k = 0; k < classTags.length; k++) {
        var cfgByTag = getClassByTag(classTags[k]);
        if (cfgByTag && (!excludeCatId || cfgByTag.catId !== excludeCatId)) {
            return cfgByTag;
        }
    }

    // 兜底：检查其他技能树是否已解锁根节点
    for (var m = 0; m < unlockedRoots.length; m++) {
        if (!excludeCatId || unlockedRoots[m].catId !== excludeCatId) {
            return unlockedRoots[m];
        }
    }

    return null;
}

function getVerifiedActiveClass(player) {
    if (!player) return null;
    var classTags = getPlayerClassTags(player);
    for (var i = 0; i < classTags.length; i++) {
        var cfg = getClassByTag(classTags[i]);
        if (!cfg) continue;
        if (
            PufferfishSkills.hasCategory(cfg.catId) &&
            PufferfishSkills.isCategoryUnlocked(player, cfg.catId) &&
            PufferfishSkills.isSkillUnlocked(player, cfg.catId, cfg.root)
        ) {
            return cfg;
        }
    }
    return null;
}

function zeroAllCategoryPoints(player, catId, silent) {
    if (!PufferfishSkills.hasCategory(catId)) return;
    var seen = {};
    var sourcesToZero = [];

    var existingSources = PufferfishSkills.getPointsSources(player, catId);
    if (existingSources) {
        for (var i = 0; i < existingSources.size(); i++) {
            var srcStr = String(existingSources.get(i));
            if (!seen[srcStr]) {
                seen[srcStr] = true;
                sourcesToZero.push(srcStr);
            }
        }
    }

    for (var j = 0; j < STANDARD_POINT_SOURCES.length; j++) {
        var stdSrc = STANDARD_POINT_SOURCES[j];
        if (!seen[stdSrc]) {
            seen[stdSrc] = true;
            sourcesToZero.push(stdSrc);
        }
    }

    for (var k = 0; k < sourcesToZero.length; k++) {
        var sourceId = sourcesToZero[k];
        if (silent) {
            PufferfishSkills.setPointsSilently(player, catId, sourceId, 0);
        } else {
            PufferfishSkills.setPoints(player, catId, sourceId, 0);
        }
    }
}

function lockOtherCategories(player, activeCatId) {
    for (var i = 0; i < ALL_CLASS_CATS.length; i++) {
        var otherCat = ALL_CLASS_CATS[i];
        if (otherCat === activeCatId) continue;
        if (!PufferfishSkills.hasCategory(otherCat)) continue;
        zeroAllCategoryPoints(player, otherCat, false);
        PufferfishSkills.resetSkills(player, otherCat);
        PufferfishSkills.lockCategory(player, otherCat);
    }
}

function enforceSingleClassTag(player, activeTag) {
    var tags = getPlayerClassTags(player);
    for (var i = 0; i < tags.length; i++) {
        if (tags[i] !== activeTag) {
            player.removeTag(tags[i]);
        }
    }
    if (activeTag && !player.tags.contains(activeTag)) {
        player.addTag(activeTag);
    }
}

function stripAllPvpTags(player) {
    if (!player || !player.tags) return;
    var arr = player.tags.toArray();
    var toRemove = [];
    for (var i = 0; i < arr.length; i++) {
        var t = String(arr[i]);
        if (
            t.indexOf('pvp_class_') === 0 ||
            t.indexOf('pvp_dmg_') === 0 ||
            t.indexOf('pvp_skill_') === 0 ||
            t.indexOf('pvp_active_skill_') === 0 ||
            t.indexOf('pvp_cdr_') === 0 ||
            t.indexOf('pvp_mech_') === 0 ||
            t.indexOf('pvp_keystone_') === 0 ||
            QINGGONG_TAGS[t]
        ) {
            toRemove.push(t);
        }
    }
    for (var j = 0; j < toRemove.length; j++) {
        player.removeTag(toRemove[j]);
    }
}

function syncPlayerStatsSafe(player) {
    if (!player) return;
    try {
        var statsApi = Java.loadClass('pvp.playerstats.PlayerStatsAPI');
        statsApi.syncToClient(player);
    } catch (e) {}
}

function clearClassSkillSlotsSafe(player) {
    if (!player) return;
    try {
        var api = Java.loadClass('pvp.classskills.ClassSkillsAPI');
        api.clearSlots(player);
    } catch (e) {}
    syncPlayerStatsSafe(player);
}

function syncClassSkillSlotsSafe(player) {
    if (!player) return;
    try {
        var api = Java.loadClass('pvp.classskills.ClassSkillsAPI');
        api.syncToClient(player);
    } catch (e) {}
    syncPlayerStatsSafe(player);
}

function clearPlayerCombatAndCache(player) {
    if (!player) return;
    if (typeof global.aureliaResetSignatures === 'function') global.aureliaResetSignatures(player, true);
    var uuidStr = String(player.uuid);
    global.invalidatePvpDamageCache(uuidStr);
    if (typeof global.clearPvpSkillCombatState === 'function') {
        global.clearPvpSkillCombatState(uuidStr);
    }
}

function getServerResetEpoch(server) {
    if (!server) return 0;
    try {
        return Number(server.persistentData.getInt('pvp_skill_reset_epoch')) || 0;
    } catch (e) {
        return 0;
    }
}

function stampPlayerResetEpoch(player) {
    if (!player || !player.level || !player.level.server) return;
    try {
        var epoch = getServerResetEpoch(player.level.server);
        player.persistentData.putInt('pvp_skill_reset_epoch', epoch);
    } catch (e) {}
}

function checkAndApplyPendingEpochReset(player) {
    if (!player || !player.level || !player.level.server || !player.isAlive()) return false;
    var serverEpoch = getServerResetEpoch(player.level.server);
    if (serverEpoch <= 0) return false;
    var playerEpoch = 0;
    try {
        playerEpoch = Number(player.persistentData.getInt('pvp_skill_reset_epoch')) || 0;
    } catch (e) {}
    if (playerEpoch < serverEpoch) {
        if (!resetPlayerToUnclassed(player)) return false;
        stampPlayerResetEpoch(player);
        player.tell(Text.of('§e上一局游戏已结束，你的职业与技能树已自动重置（恢复 1 点初始转职点）！'));
        return true;
    }
    return false;
}

function resetPlayerToUnclassed(player) {
    if (!player) return false;
    var uuidStr = String(player.uuid);
    if (resettingUuids[uuidStr]) return false;

    resettingUuids[uuidStr] = true;
    try {
        // Do not erase skill override/journals before the owning forms return real gear.
        // Live raid King is handled by the authoritative PvPBattle round reset, never by this bridge.
        try {
            var forms = Java.loadClass('pvp.classskills.ClassSkillsAPI');
            var king = Java.loadClass('pvp.eclipseking.Transformation');
            if (!king.finishTrainingTrial(player) || !forms.exitHeroForms(player)) return false;
        } catch (err) { return false; }
        stripAllPvpTags(player);
        for (var i = 0; i < ALL_CLASS_CATS.length; i++) {
            var catId = ALL_CLASS_CATS[i];
            if (!PufferfishSkills.hasCategory(catId)) continue;
            // 先 resetSkills 完整卸载属性奖励并触发 SKILL_LOCK，再 eraseCategory 彻底清零重建
            PufferfishSkills.resetSkills(player, catId);
            PufferfishSkills.eraseCategory(player, catId);
            PufferfishSkills.unlockCategory(player, catId);
            zeroAllCategoryPoints(player, catId, true);
            PufferfishSkills.setPoints(player, catId, 'puffish_skills:starting', 1);
        }
        clearClassSkillSlotsSafe(player);
        clearPlayerCombatAndCache(player);
        if (player.isAlive()) {
            stampPlayerResetEpoch(player);
        }
        return true;
    } finally {
        delete resettingUuids[uuidStr];
    }
}

// 1. 职业解锁互斥锁与跨职业二次校验拦截
PufferfishSkillsEvents.skillUnlock(function (event) {
    var player = event.player;
    if (!player) return;

    var uuidStr = String(player.uuid);
    if (resettingUuids[uuidStr]) return;

    var catId = String(event.categoryId);
    var cfg = PVP_CLASSES[catId];
    if (!cfg) return;

    var skillId = String(event.skillId);
    var existingCfg = resolveExistingClassConfig(player, null);

    // 若玩家尚无职业（或正首次解锁本职业根节点）
    if (!existingCfg || (existingCfg.catId === catId && !player.tags.contains(cfg.tag) && skillId === cfg.root)) {
        if (skillId !== cfg.root) {
            resettingUuids[uuidStr] = true;
            try {
                PufferfishSkills.lockSkill(player, catId, skillId);
                global.invalidatePvpDamageCache(uuidStr);
                player.tell(Text.of('§c请先解锁职业根节点以选择职业！'));
            } finally {
                delete resettingUuids[uuidStr];
            }
            return;
        }

        resettingUuids[uuidStr] = true;
        try {
            enforceSingleClassTag(player, cfg.tag);
            lockOtherCategories(player, catId);
            global.invalidatePvpDamageCache(uuidStr);
            syncClassSkillSlotsSafe(player);
            player.tell(Text.of('§a转职成功！你已成为【' + cfg.display + '】，其余职业技能树已锁定。'));
        } finally {
            delete resettingUuids[uuidStr];
        }
        return;
    }

    // 玩家已有职业：拦截一切跨职业树解锁
    if (existingCfg.catId !== catId) {
        resettingUuids[uuidStr] = true;
        try {
            PufferfishSkills.lockSkill(player, catId, skillId);
            PufferfishSkills.resetSkills(player, catId);
            zeroAllCategoryPoints(player, catId, false);
            PufferfishSkills.lockCategory(player, catId);

            if (!PufferfishSkills.isCategoryUnlocked(player, existingCfg.catId)) {
                PufferfishSkills.unlockCategory(player, existingCfg.catId);
            }
            enforceSingleClassTag(player, existingCfg.tag);
            global.invalidatePvpDamageCache(uuidStr);
            player.tell(Text.of('§c你已转职为【' + existingCfg.display + '】，禁止跨职业解锁其他技能树！'));
        } finally {
            delete resettingUuids[uuidStr];
        }
        return;
    }

    // 终极基石二选一互斥校验：已点选同职业另一基石时拦截并退还技能点
    var siblingKeystone = KEYSTONE_PAIRS[skillId];
    if (siblingKeystone && PufferfishSkills.isSkillUnlocked(player, catId, siblingKeystone)) {
        resettingUuids[uuidStr] = true;
        try {
            PufferfishSkills.lockSkill(player, catId, skillId);
            global.invalidatePvpDamageCache(uuidStr);
            player.playSound('minecraft:entity.villager.no', 0.9, 1.0);
            player.tell(Text.of('§c每职业仅可选择 1 个终极基石！已退还技能点。'));
        } finally {
            delete resettingUuids[uuidStr];
        }
        return;
    }

    // 本职业内正常加点：立即失效伤害加成缓存（SKILL_UNLOCK 先于 TagReward 执行，由下一次 Hurt 懒重算）
    enforceSingleClassTag(player, existingCfg.tag);
    global.invalidatePvpDamageCache(uuidStr);
});

PufferfishSkillsEvents.skillLock(function (event) {
    if (event.player) {
        var cfg = PVP_CLASSES[String(event.categoryId)];
        var id = String(event.skillId);
        if (cfg && (id === cfg.root || id === cfg.id + '_signature') &&
            typeof global.aureliaResetSignatures === 'function') global.aureliaResetSignatures(event.player, false);
        global.invalidatePvpDamageCache(event.player);
    }
});

// 2. 技能结晶右键消耗与防浪费逻辑（注意 EventExit：禁止在 try/catch 中调用 event.cancel() / event.success()）
ItemEvents.rightClicked('kubejs:skill_point_crystal', function (event) {
    if (event.level.isClientSide()) return;

    var player = event.player;
    if (!player) return;

    var activeCfg = getVerifiedActiveClass(player);
    if (!activeCfg) {
        player.tell(Text.of('§c你尚未选择职业！请先按 K 键选择一个职业后再使用技能结晶。'));
        player.playSound('minecraft:entity.villager.no', 1.0, 1.0);
        event.cancel();
        return;
    }

    if (!player.isCreative()) {
        event.item.shrink(1);
    }

    PufferfishSkills.addPoints(player, activeCfg.catId, 'puffish_skills:commands', 1);
    var left = PufferfishSkills.getPointsLeft(player, activeCfg.catId);

    player.playSound('minecraft:entity.experience_orb.pickup', 1.0, 1.1);
    player.playSound('minecraft:block.amethyst_block.chime', 0.9, 1.2);
    player.level.spawnParticles('minecraft:enchant', true, player.x, player.y + 1.0, player.z, 0.4, 0.6, 0.4, 24, 0.15);
    player.tell(Text.of('§a使用技能结晶成功！为【' + activeCfg.display + '】增加 1 点技能点，当前剩余技能点：§e' + left));
    event.success();
});

// 3. 死亡不清零职业与技能树，仅清理临时战斗缓存（单局结束由 /resetskillsall 统一清零）
EntityEvents.death('minecraft:player', function (event) {
    var player = event.entity;
    if (!player || player.level.isClientSide()) return;
    clearPlayerCombatAndCache(player);
});

PlayerEvents.respawned(function (event) {
    var player = event.entity;
    if (!player || player.level.isClientSide()) return;
    if (!checkAndApplyPendingEpochReset(player)) {
        syncClassSkillSlotsSafe(player);
    }
});

// 4. 登录对账（兼容旧存档残留技能标签、跨局掉线补重置与已选职业防错乱）
PlayerEvents.loggedIn(function (event) {
    var player = event.entity;
    if (!player || player.level.isClientSide()) return;

    var uuidStr = String(player.uuid);
    global.invalidatePvpDamageCache(uuidStr);

    if (checkAndApplyPendingEpochReset(player)) {
        return;
    }

    var classTags = getPlayerClassTags(player);
    var unlockedRoots = getUnlockedRootConfigs(player);

    if (classTags.length === 0 && unlockedRoots.length === 0) {
        resettingUuids[uuidStr] = true;
        try {
            stripAllPvpTags(player);
            for (var i = 0; i < ALL_CLASS_CATS.length; i++) {
                var catId = ALL_CLASS_CATS[i];
                if (!PufferfishSkills.hasCategory(catId)) continue;
                if (!PufferfishSkills.isCategoryUnlocked(player, catId)) {
                    PufferfishSkills.unlockCategory(player, catId);
                }
                if (PufferfishSkills.getSpentPoints(player, catId) === 0 && PufferfishSkills.getPointsLeft(player, catId) < 1) {
                    PufferfishSkills.setPoints(player, catId, 'puffish_skills:starting', 1);
                }
            }
        } finally {
            delete resettingUuids[uuidStr];
        }
        return;
    }

    var activeCfg = resolveExistingClassConfig(player, null);
    if (activeCfg) {
        resettingUuids[uuidStr] = true;
        try {
            if (!PufferfishSkills.isCategoryUnlocked(player, activeCfg.catId)) {
                PufferfishSkills.unlockCategory(player, activeCfg.catId);
            }
            enforceSingleClassTag(player, activeCfg.tag);
            lockOtherCategories(player, activeCfg.catId);
        } finally {
            delete resettingUuids[uuidStr];
        }
    }
});

// 5. OP 专用指令：/resetskills [target]
ServerEvents.commandRegistry(function (event) {
    var Commands = event.commands;
    var playerArg = event.arguments.PLAYER;
    var intArg = event.arguments.INTEGER;

    function executeReset(ctx, target) {
        if (!target) return 0;
        if (!resetPlayerToUnclassed(target)) {
            ctx.source.sendSystemMessage(Text.of('§c当前变身尚未安全解除，未重置职业。'));
            return 0;
        }
        var targetName = String(target.name.getString());
        var msg = Text.of('§a已重置玩家 ' + targetName + ' 的全部职业与技能树，恢复为无职业状态（1 点初始选职点）。');

        try {
            ctx.source.sendSuccess(function () { return msg; }, true);
        } catch (err) {
            ctx.source.sendSystemMessage(msg);
        }

        if (ctx.source.entity !== target) {
            target.tell(Text.of('§e管理员已重置你的全部职业与技能树，请按 K 键重新选择职业！'));
        }
        return 1;
    }

    event.register(
        Commands.literal('resetskills')
            .requires(function (src) {
                return src.hasPermission(2);
            })
            .executes(function (ctx) {
                var target = ctx.source.playerOrException;
                return executeReset(ctx, target);
            })
            .then(
                Commands.argument('target', playerArg.create(event))
                    .executes(function (ctx) {
                        var target = playerArg.getResult(ctx, 'target');
                        return executeReset(ctx, target);
                    })
            )
    );

    // 单局游戏结束统一重置全服玩家天赋树（供 pvpbattle BattleManager.stopMatch 或管理员调用）
    event.register(
        Commands.literal('resetskillsall')
            .requires(function (src) {
                return src.hasPermission(2);
            })
            .executes(function (ctx) {
                var server = ctx.source.server;
                if (!server) return 0;
                var nextEpoch = getServerResetEpoch(server) + 1;
                server.persistentData.putInt('pvp_skill_reset_epoch', nextEpoch);

                var players = server.playerList.players;
                var count = 0;
                for (var i = 0; i < players.size(); i++) {
                    var p = players.get(i);
                    if (p.isAlive() && resetPlayerToUnclassed(p)) {
                        p.tell(Text.of('§e本局游戏已结束，全员职业与技能树已清零重置（恢复 1 点初始转职点）！'));
                        count++;
                    }
                }
                var summary = Text.of('§a已重置全服 ' + count + ' 名玩家的职业与技能树（局号 #' + nextEpoch + '）。');
                try {
                    ctx.source.sendSuccess(function () { return summary; }, true);
                } catch (err) {
                    ctx.source.sendSystemMessage(summary);
                }
                return count;
            })
    );

    // 训练场专用技能点与洗点桥接指令（供 aureliatraining 内部调用）
    event.register(
        Commands.literal('trainskills')
            .requires(function (src) {
                return src.hasPermission(2);
            })
            .then(
                Commands.literal('reset')
                    .executes(function (ctx) {
                        var target = ctx.source.playerOrException;
                        if (!resetPlayerToUnclassed(target)) {
                            target.tell(Text.of('§c当前变身尚未安全解除，未重置职业。'));
                            return 0;
                        }
                        target.tell(Text.of('§a已重置职业与全部技能树（恢复无职业 1 点初始转职点），可按 §bK§a 键重新选职加点。'));
                        return 1;
                    })
                    .then(
                        Commands.literal('silent')
                            .executes(function (ctx) {
                                var target = ctx.source.playerOrException;
                                return resetPlayerToUnclassed(target) ? 1 : 0;
                            })
                    )
            )
            .then(
                Commands.literal('add')
                    .then(
                        Commands.argument('amount', intArg.create(event))
                            .executes(function (ctx) {
                                var target = ctx.source.playerOrException;
                                var amount = Number(intArg.getResult(ctx, 'amount')) || 0;
                                amount = Math.max(1, Math.min(60, amount));

                                var activeCfg = getVerifiedActiveClass(target);
                                var targets = activeCfg ? [activeCfg.catId] : ALL_CLASS_CATS;
                                var firstCat = null;
                                var appliedDelta = 0;

                                for (var i = 0; i < targets.length; i++) {
                                    var catId = targets[i];
                                    if (!PufferfishSkills.hasCategory(catId)) continue;
                                    if (!PufferfishSkills.isCategoryUnlocked(target, catId)) {
                                        PufferfishSkills.unlockCategory(target, catId);
                                    }
                                    if (!activeCfg && PufferfishSkills.getSpentPoints(target, catId) === 0 && PufferfishSkills.getPointsLeft(target, catId) < 1) {
                                        PufferfishSkills.setPoints(target, catId, 'puffish_skills:starting', 1);
                                    }
                                    var curTotal = PufferfishSkills.getSpentPoints(target, catId) + PufferfishSkills.getPointsLeft(target, catId);
                                    var delta = Math.max(0, Math.min(amount, 60 - curTotal));
                                    if (delta > 0) {
                                        PufferfishSkills.addPoints(target, catId, TRAINING_POINT_SOURCE, delta);
                                    }
                                    if (!firstCat) {
                                        firstCat = catId;
                                        appliedDelta = delta;
                                    }
                                }

                                if (!firstCat) return 0;
                                if (appliedDelta <= 0) {
                                    target.tell(Text.of('§e训练技能点已达上限（60 点）。'));
                                } else {
                                    var left = PufferfishSkills.getPointsLeft(target, firstCat);
                                    var total = PufferfishSkills.getSpentPoints(target, firstCat) + left;
                                    target.tell(Text.of('§a已增加 §e' + appliedDelta + '§a 点训练技能点（当前剩余 §e' + left + '§a / 总计 §e' + total + '§a 点），按 §bK§a 键自由加点！'));
                                }
                                return 1;
                            })
                    )
            )
            .then(
                Commands.literal('set')
                    .then(
                        Commands.argument('total', intArg.create(event))
                            .executes(function (ctx) {
                                var target = ctx.source.playerOrException;
                                var total = Number(intArg.getResult(ctx, 'total')) || 1;
                                total = Math.max(1, Math.min(60, total));

                                var activeCfg = getVerifiedActiveClass(target);
                                if (activeCfg) {
                                    var spent = PufferfishSkills.getSpentPoints(target, activeCfg.catId);
                                    if (spent > total) {
                                        target.tell(Text.of('§e当前【' + activeCfg.display + '】已分配 §f' + spent + '§e 点，超过目标档位 §f' + total + '§e 点；请先点击「重置技能树洗点」再切换。'));
                                        return 0;
                                    }
                                    if (!PufferfishSkills.isCategoryUnlocked(target, activeCfg.catId)) {
                                        PufferfishSkills.unlockCategory(target, activeCfg.catId);
                                    }
                                    PufferfishSkills.setPoints(target, activeCfg.catId, TRAINING_POINT_SOURCE, Math.max(0, total - 1));
                                    var leftActive = PufferfishSkills.getPointsLeft(target, activeCfg.catId);
                                    target.tell(Text.of('§a已将训练技能点设为 §e' + total + '§a 点档（当前剩余 §e' + leftActive + '§a 点），按 §bK§a 键自由加点！'));
                                } else {
                                    var sampleCat = null;
                                    for (var i = 0; i < ALL_CLASS_CATS.length; i++) {
                                        var catId = ALL_CLASS_CATS[i];
                                        if (!PufferfishSkills.hasCategory(catId)) continue;
                                        if (!PufferfishSkills.isCategoryUnlocked(target, catId)) {
                                            PufferfishSkills.unlockCategory(target, catId);
                                        }
                                        PufferfishSkills.setPoints(target, catId, 'puffish_skills:starting', 1);
                                        PufferfishSkills.setPoints(target, catId, TRAINING_POINT_SOURCE, Math.max(0, total - 1));
                                        if (!sampleCat) sampleCat = catId;
                                    }
                                    var leftUnclassed = sampleCat ? PufferfishSkills.getPointsLeft(target, sampleCat) : total;
                                    target.tell(Text.of('§a已将训练技能点设为 §e' + total + '§a 点档（当前剩余 §e' + leftUnclassed + '§a 点），按 §bK§a 键自由加点！'));
                                }
                                return 1;
                            })
                    )
            )
            .then(
                Commands.literal('clearcd')
                    .executes(function (ctx) {
                        var target = ctx.source.playerOrException;
                        clearPlayerCombatAndCache(target);
                        return 1;
                    })
            )
    );
});
