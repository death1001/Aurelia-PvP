// 史诗战斗默认自带左 Alt 翻滚（epicfight:roll）：
// - 玩家登录、重生、切换维度或在线 /reload 时，自动学习并装备 epicfight:roll 到 DODGE 槽位
// - 若玩家已自行装备了其他闪避技能（如垫步 epicfight:step），仅确保学会翻滚而不覆盖当前装备
(function () {
    var ServerPlayer = Java.loadClass('net.minecraft.server.level.ServerPlayer');
    var EpicFightCapabilities = Java.loadClass('yesman.epicfight.world.capabilities.EpicFightCapabilities');
    var SkillSlots = Java.loadClass('yesman.epicfight.skill.SkillSlots');
    var EpicFightSkills = Java.loadClass('yesman.epicfight.gameasset.EpicFightSkills');
    var SkillManager = Java.loadClass('yesman.epicfight.api.data.reloader.SkillManager');
    var EpicFightNetworkManager = Java.loadClass('yesman.epicfight.network.EpicFightNetworkManager');
    var SPAddLearnedSkill = Java.loadClass('yesman.epicfight.network.server.SPAddLearnedSkill');
    var ServerLifecycleHooks = Java.loadClass('net.minecraftforge.server.ServerLifecycleHooks');
    var JArray = Java.loadClass('java.lang.reflect.Array');
    var JObject = Java.loadClass('java.lang.Object');
    var JString = Java.loadClass('java.lang.String');
    var EMPTY_ARGS = JArray.newInstance(JObject, 0);

    function getRollSkill() {
        var roll = EpicFightSkills.ROLL;
        if (!roll) {
            roll = SkillManager.getSkill('epicfight:roll');
        }
        return roll;
    }

    function ensureDefaultRoll(player) {
        if (!player || !(player instanceof ServerPlayer)) return;
        if (player.level.isClientSide()) return;

        var rollSkill = getRollSkill();
        if (!rollSkill) return;

        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (!patch) return;

        var skillCap = patch.getSkillCapability();
        if (!skillCap) return;

        var dodgeContainer = skillCap.getSkillContainerFor(SkillSlots.DODGE);
        if (!dodgeContainer) return;

        var learnable = rollSkill.getCategory().learnable();
        if (dodgeContainer.isEmpty()) {
            if (dodgeContainer.setSkill(rollSkill)) {
                if (learnable) {
                    skillCap.addLearnedSkill(rollSkill);
                }
                dodgeContainer.setDisabled(false);
                EpicFightNetworkManager.sendToPlayer(
                    dodgeContainer.createSyncPacketToLocalPlayer(),
                    player,
                    EMPTY_ARGS
                );
                EpicFightNetworkManager.sendToAllPlayerTrackingThisEntity(
                    dodgeContainer.createSyncPacketToRemotePlayer(),
                    player,
                    EMPTY_ARGS
                );
            }
        } else if (learnable && !skillCap.hasLearned(rollSkill)) {
            skillCap.addLearnedSkill(rollSkill);
            var names = JArray.newInstance(JString, 1);
            names[0] = String(rollSkill.toString());
            EpicFightNetworkManager.sendToPlayer(
                new SPAddLearnedSkill(names),
                player,
                EMPTY_ARGS
            );
        }
    }

    function ensureAllOnline(server) {
        if (!server || !server.playerList) return;
        var players = server.playerList.players;
        if (!players) return;
        for (var i = 0; i < players.size(); i++) {
            ensureDefaultRoll(players.get(i));
        }
    }

    function scheduleEnsureAllOnline(server) {
        if (!server) return;
        if (typeof server.execute === 'function') {
            server.execute(function () {
                ensureAllOnline(server);
            });
        } else {
            ensureAllOnline(server);
        }
    }

    global.aureliaEnsureDefaultRoll = ensureDefaultRoll;
    global.aureliaEnsureDefaultRollDimension = function (event) {
        if (event && event.entity) {
            ensureDefaultRoll(event.entity);
        }
    };

    PlayerEvents.loggedIn(function (event) {
        ensureDefaultRoll(event.entity);
    });

    PlayerEvents.respawned(function (event) {
        ensureDefaultRoll(event.entity);
    });

    ServerEvents.loaded(function (event) {
        scheduleEnsureAllOnline(event.server);
    });

    // 支持在线 /reload 立即对当前在线玩家生效（切回服务端主线程执行）
    try {
        var currentServer = ServerLifecycleHooks.getCurrentServer();
        if (currentServer) {
            scheduleEnsureAllOnline(currentServer);
        }
    } catch (e) {}
})();
