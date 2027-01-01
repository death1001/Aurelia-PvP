package pvp.pvpbattle;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.*;

/**
 * 服务端大逃杀观战附着管理器：
 * - 负责维护淘汰旁观者与被观战存活玩家的绑定关系；
 * - 利用原版 ServerPlayer.setCamera(target) 保证区块加载、实体追踪、粒子与音效始终围绕目标；
 * - 处理切人（左/右键）、Shift 脱离自由飞行、V 重新附着、目标阵亡延迟切人、跨维跟随、复活卷轴与对局结束清理。
 */
public final class SpectateManager {
    public static final int ACTION_NEXT = 1;
    public static final int ACTION_PREV = 2;
    public static final int ACTION_DETACH = 3;
    public static final int ACTION_REATTACH = 4;
    public static final int ACTION_SELECT = 5;

    private static final class Session {
        @Nullable UUID targetId;
        String lastTargetName = "";
        boolean freeRoam = false;
        long pendingSwitchTick = 0L;
        long lastActionTick = 0L;
        long lastSyncTick = 0L;
        float lastHp = -1.0F;
        float lastAbs = -1.0F;
        int lastKills = -1;
        int lastAliveCount = -1;
        int lastTargetIndex = -1;
        boolean lastAttached = false;
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Map<UUID, UUID> LAST_KILLER = new HashMap<>();

    private SpectateManager() {}

    static void resetForNewMatch(MinecraftServer server) {
        clearAll(server);
        LAST_KILLER.clear();
    }

    static void noteDeath(UUID victimId, @Nullable UUID killerId) {
        if (victimId == null) return;
        if (killerId != null && !killerId.equals(victimId)) {
            LAST_KILLER.put(victimId, killerId);
        } else {
            LAST_KILLER.remove(victimId);
        }
    }

    static void onTargetInvalidated(MinecraftServer server, UUID deadTargetId, String deadName) {
        if (server == null || deadTargetId == null || !BattleManager.isRunning()) return;
        long now = server.overworld().getGameTime();
        int linger = Math.max(0, PvpBattleConfig.SPECTATE_DEATH_LINGER_TICKS.get());
        for (Map.Entry<UUID, Session> entry : SESSIONS.entrySet()) {
            Session s = entry.getValue();
            if (!s.freeRoam && deadTargetId.equals(s.targetId)) {
                ServerPlayer spec = server.getPlayerList().getPlayer(entry.getKey());
                if (spec == null || !spec.isSpectator()) continue;
                s.lastTargetName = deadName == null ? s.lastTargetName : deadName;
                if (linger <= 0) {
                    s.pendingSwitchTick = now;
                } else {
                    s.pendingSwitchTick = now + linger;
                    spec.displayClientMessage(Component.literal("§e" + s.lastTargetName + " §7已阵亡/离线，即将自动切换下一位存活玩家…"), true);
                }
            }
        }
    }

    static void onEliminatedEnterSpectator(ServerPlayer spectator) {
        if (spectator == null || spectator.server == null || !BattleManager.isRunning()) return;
        if (!spectator.isSpectator()) return;

        Session s = SESSIONS.computeIfAbsent(spectator.getUUID(), k -> new Session());
        s.pendingSwitchTick = 0L;

        if (!PvpBattleConfig.AUTO_ATTACH_ON_ELIMINATION.get()) {
            s.freeRoam = true;
            s.targetId = null;
            sendSync(spectator, s, true);
            return;
        }

        List<ServerPlayer> candidates = collectCandidates(spectator.server, spectator);
        if (candidates.isEmpty()) {
            s.freeRoam = true;
            s.targetId = null;
            sendSync(spectator, s, true);
            return;
        }

        ServerPlayer chosen = pickPriorityTarget(spectator, candidates);
        if (chosen != null) {
            attachInternal(spectator, s, chosen, true);
        } else {
            s.freeRoam = true;
            s.targetId = null;
            sendSync(spectator, s, true);
        }
    }

    static void onPlayerLogout(ServerPlayer sp) {
        if (sp == null) return;
        UUID uid = sp.getUUID();
        SESSIONS.remove(uid);
        if (sp.server != null && BattleManager.isRunning()) {
            onTargetInvalidated(sp.server, uid, sp.getName().getString());
        }
    }

    static void clearSpectator(ServerPlayer sp) {
        if (sp == null) return;
        Session removed = SESSIONS.remove(sp.getUUID());
        LAST_KILLER.remove(sp.getUUID());
        if (sp.getCamera() != sp) {
            sp.setCamera(sp);
        }
        if (removed != null || sp.connection != null) {
            sendInactive(sp);
        }
    }

    static void clearAll(MinecraftServer server) {
        if (server != null) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (sp.getCamera() != sp) {
                    sp.setCamera(sp);
                }
                sendInactive(sp);
            }
        }
        SESSIONS.clear();
        LAST_KILLER.clear();
    }

    static void revalidatePermissions(MinecraftServer server) {
        if (server == null || !BattleManager.isRunning()) return;
        if (PvpBattleConfig.SPECTATE_ALLOW_ANY_ALIVE.get()) return;
        for (Map.Entry<UUID, Session> entry : new ArrayList<>(SESSIONS.entrySet())) {
            ServerPlayer spec = server.getPlayerList().getPlayer(entry.getKey());
            if (spec == null || !spec.isSpectator()) continue;
            Session s = entry.getValue();
            if (s.freeRoam || s.targetId == null) continue;
            List<ServerPlayer> allowed = collectCandidates(server, spec);
            boolean stillAllowed = allowed.stream().anyMatch(p -> p.getUUID().equals(s.targetId));
            if (!stillAllowed) {
                if (!allowed.isEmpty()) {
                    attachInternal(spec, s, allowed.get(0), true);
                } else {
                    detachInternal(spec, s, false);
                }
            }
        }
    }

    static void handleAction(ServerPlayer spectator, int action, @Nullable UUID requestedTarget) {
        if (spectator == null || spectator.server == null || !BattleManager.isRunning()) return;
        if (!spectator.isSpectator()) {
            clearSpectator(spectator);
            return;
        }
        MinecraftServer server = spectator.server;
        long now = server.overworld().getGameTime();
        Session s = SESSIONS.computeIfAbsent(spectator.getUUID(), k -> new Session());
        if (now - s.lastActionTick < 3L && action != ACTION_DETACH) {
            return;
        }
        s.lastActionTick = now;

        switch (action) {
            case ACTION_NEXT -> cycleTarget(spectator, s, 1);
            case ACTION_PREV -> cycleTarget(spectator, s, -1);
            case ACTION_DETACH -> {
                if (PvpBattleConfig.SPECTATE_ALLOW_FREE_ROAM.get()) {
                    detachInternal(spectator, s, true);
                } else {
                    spectator.displayClientMessage(Component.literal("§c当前房间配置已禁用自由飞行观战"), true);
                }
            }
            case ACTION_REATTACH -> {
                List<ServerPlayer> candidates = collectCandidates(server, spectator);
                if (candidates.isEmpty()) {
                    spectator.displayClientMessage(Component.literal("§7当前没有可附着的存活玩家"), true);
                    s.freeRoam = true;
                    s.targetId = null;
                    sendSync(spectator, s, true);
                    return;
                }
                ServerPlayer chosen = null;
                if (s.targetId != null) {
                    for (ServerPlayer c : candidates) {
                        if (c.getUUID().equals(s.targetId)) {
                            chosen = c;
                            break;
                        }
                    }
                }
                if (chosen == null) {
                    chosen = pickPriorityTarget(spectator, candidates);
                }
                if (chosen != null) {
                    attachInternal(spectator, s, chosen, true);
                }
            }
            case ACTION_SELECT -> {
                if (requestedTarget == null) return;
                List<ServerPlayer> candidates = collectCandidates(server, spectator);
                for (ServerPlayer c : candidates) {
                    if (c.getUUID().equals(requestedTarget)) {
                        attachInternal(spectator, s, c, true);
                        return;
                    }
                }
                spectator.displayClientMessage(Component.literal("§7该玩家当前不可观战（已阵亡或不在可观战列表）"), true);
            }
        }
    }

    static String commandSpectate(ServerPlayer spectator, @Nullable ServerPlayer target) {
        if (!BattleManager.isRunning()) {
            return "§7当前没有进行中的大逃杀对局。";
        }
        if (!spectator.isSpectator()) {
            return "§c仅旁观者可使用附着观战。";
        }
        Session s = SESSIONS.computeIfAbsent(spectator.getUUID(), k -> new Session());
        if (target == null) {
            handleAction(spectator, ACTION_REATTACH, null);
            return "§a已尝试附着到存活玩家背后。";
        }
        if (!isValidAliveTarget(target, spectator)) {
            return "§c目标玩家当前未处于对局存活状态。";
        }
        attachInternal(spectator, s, target, true);
        return "§a已附着观战 §e" + target.getName().getString() + "§a。";
    }

    static void tick(MinecraftServer server) {
        if (server == null || !BattleManager.isRunning()) return;
        long now = server.overworld().getGameTime();

        // 1. 清理离线或已离开旁观模式的会话
        Iterator<Map.Entry<UUID, Session>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Session> en = it.next();
            ServerPlayer sp = server.getPlayerList().getPlayer(en.getKey());
            if (sp == null) {
                it.remove();
                continue;
            }
            if (!sp.isSpectator()) {
                if (sp.getCamera() != sp) {
                    sp.setCamera(sp);
                }
                sendInactive(sp);
                it.remove();
            }
        }

        // 2. 巡检所有在线旁观者（兼容手动切旁观者点击玩家附身的情况）
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!sp.isSpectator()) continue;

            UUID uid = sp.getUUID();
            Session s = SESSIONS.get(uid);
            Entity cam = sp.getCamera();

            // 兼容原版旁观者左键点击某个存活玩家附身：自动升级为平滑背后跟随视角
            if (cam instanceof ServerPlayer camPlayer && camPlayer != sp && isValidAliveTarget(camPlayer, sp)) {
                if (s == null) {
                    s = SESSIONS.computeIfAbsent(uid, k -> new Session());
                }
                if (s.freeRoam || !camPlayer.getUUID().equals(s.targetId)) {
                    // 校验是否允许观战该目标
                    List<ServerPlayer> allowed = collectCandidates(server, sp);
                    boolean ok = allowed.stream().anyMatch(p -> p.getUUID().equals(camPlayer.getUUID()));
                    if (ok) {
                        s.freeRoam = false;
                        s.targetId = camPlayer.getUUID();
                        s.lastTargetName = camPlayer.getName().getString();
                        s.pendingSwitchTick = 0L;
                        sendSync(sp, s, true);
                    } else {
                        sp.setCamera(sp);
                        s.freeRoam = true;
                        s.targetId = null;
                        sendSync(sp, s, true);
                    }
                    continue;
                }
            }

            if (s == null) {
                // 对局内的旁观者自动建立空闲会话（显示底部“按 V 附着”提示，但不强行抢夺手动旁观者的镜头）
                if (BattleManager.isEliminated(uid) && PvpBattleConfig.AUTO_ATTACH_ON_ELIMINATION.get()) {
                    onEliminatedEnterSpectator(sp);
                    continue;
                }
                s = SESSIONS.computeIfAbsent(uid, k -> new Session());
                s.freeRoam = true;
                s.targetId = null;
                sendSync(sp, s, true);
                continue;
            }

            // 处理目标阵亡后的延迟切人倒计时
            if (s.pendingSwitchTick > 0L) {
                if (now >= s.pendingSwitchTick) {
                    s.pendingSwitchTick = 0L;
                    List<ServerPlayer> candidates = collectCandidates(server, sp);
                    if (!candidates.isEmpty()) {
                        ServerPlayer next = pickPriorityTarget(sp, candidates);
                        if (next != null) {
                            attachInternal(sp, s, next, true);
                            continue;
                        }
                    }
                    detachInternal(sp, s, false);
                } else {
                    if (now - s.lastSyncTick >= 5L) {
                        sendSync(sp, s, false);
                    }
                }
                continue;
            }

            if (s.freeRoam || s.targetId == null) {
                // 自由飞行态：每 20 tick 同步一次存活人数变化
                if (now - s.lastSyncTick >= 20L) {
                    sendSync(sp, s, false);
                }
                continue;
            }

            // 处于附着态：核验目标有效性、维度跟随、Shift 脱离
            ServerPlayer target = server.getPlayerList().getPlayer(s.targetId);
            if (target == null || !isValidAliveTarget(target, sp)) {
                int linger = Math.max(0, PvpBattleConfig.SPECTATE_DEATH_LINGER_TICKS.get());
                if (sp.getCamera() != sp) {
                    sp.setCamera(sp);
                }
                if (linger <= 0) {
                    List<ServerPlayer> candidates = collectCandidates(server, sp);
                    if (!candidates.isEmpty()) {
                        attachInternal(sp, s, candidates.get(0), true);
                    } else {
                        detachInternal(sp, s, false);
                    }
                } else {
                    s.pendingSwitchTick = now + linger;
                    String label = s.lastTargetName.isEmpty() ? "当前目标" : s.lastTargetName;
                    sp.displayClientMessage(Component.literal("§e" + label + " §7已阵亡/离线，即将自动切换下一位存活玩家…"), true);
                    sendSync(sp, s, true);
                }
                continue;
            }

            // 若原版 ServerPlayer.tick() 把 camera 弹回了自己
            if (cam != target) {
                if (sp.isShiftKeyDown()) {
                    if (PvpBattleConfig.SPECTATE_ALLOW_FREE_ROAM.get()) {
                        detachInternal(sp, s, true);
                    } else {
                        // 配置禁用自由飞行时立即重绑
                        rebindCamera(sp, target);
                    }
                } else {
                    // 目标发生跨维度/远距传送导致原版丢 camera，自动跨维跟随重绑
                    rebindCamera(sp, target);
                }
                continue;
            }

            // 跨维度检测（目标通过传送门/领域切换了维度）
            if (sp.serverLevel() != target.serverLevel()) {
                rebindCamera(sp, target);
                continue;
            }

            // 正常附着中：高频（5 tick）或血量/击杀变化时推送目标信息到观战者底部 HUD
            if (now - s.lastSyncTick >= 5L
                || Math.abs(target.getHealth() - s.lastHp) > 0.05F
                || Math.abs(target.getAbsorptionAmount() - s.lastAbs) > 0.05F
                || BattleManager.killsOf(target.getUUID()) != s.lastKills) {
                sendSync(sp, s, false);
            }
        }
    }

    private static void cycleTarget(ServerPlayer spectator, Session s, int delta) {
        MinecraftServer server = spectator.server;
        if (server == null) return;
        List<ServerPlayer> candidates = collectCandidates(server, spectator);
        if (candidates.isEmpty()) {
            spectator.displayClientMessage(Component.literal("§7当前没有可观战的存活玩家"), true);
            detachInternal(spectator, s, false);
            return;
        }
        int idx = -1;
        if (s.targetId != null) {
            for (int i = 0; i < candidates.size(); i++) {
                if (candidates.get(i).getUUID().equals(s.targetId)) {
                    idx = i;
                    break;
                }
            }
        }
        int nextIdx;
        if (idx < 0) {
            nextIdx = delta >= 0 ? 0 : candidates.size() - 1;
        } else if (candidates.size() == 1) {
            nextIdx = 0;
        } else {
            nextIdx = (idx + delta + candidates.size()) % candidates.size();
        }
        ServerPlayer chosen = candidates.get(nextIdx);
        boolean switched = s.freeRoam || !chosen.getUUID().equals(s.targetId) || spectator.getCamera() != chosen;
        if (!switched && candidates.size() == 1) {
            spectator.displayClientMessage(Component.literal("§7当前只有一名可观战玩家：§f" + chosen.getName().getString()), true);
        }
        attachInternal(spectator, s, chosen, switched);
    }

    private static void attachInternal(ServerPlayer spectator, Session s, ServerPlayer target, boolean forceSync) {
        s.targetId = target.getUUID();
        s.lastTargetName = target.getName().getString();
        s.freeRoam = false;
        s.pendingSwitchTick = 0L;
        rebindCamera(spectator, target);
        sendSync(spectator, s, forceSync);
    }

    private static void rebindCamera(ServerPlayer spectator, ServerPlayer target) {
        if (spectator.serverLevel() != target.serverLevel()
            || spectator.distanceToSqr(target) > 96.0D * 96.0D) {
            spectator.teleportTo(
                target.serverLevel(),
                target.getX(), target.getY(), target.getZ(),
                target.getYRot(), target.getXRot()
            );
        }
        spectator.setCamera(target);
    }

    private static void detachInternal(ServerPlayer spectator, Session s, boolean notify) {
        if (spectator.getCamera() != spectator) {
            spectator.setCamera(spectator);
        }
        s.freeRoam = true;
        s.pendingSwitchTick = 0L;
        sendSync(spectator, s, true);
        if (notify) {
            spectator.displayClientMessage(Component.literal("§7已切换为自由飞行观战 §8| §f按 §eV §f重新附着玩家背后"), true);
        }
    }

    private static boolean isValidAliveTarget(ServerPlayer candidate, ServerPlayer spectator) {
        if (candidate == null || candidate == spectator || Judgment.participant(candidate.getUUID())) return false;
        if (candidate.isSpectator() || candidate.isRemoved() || candidate.hasDisconnected() || !candidate.isAlive()) {
            return false;
        }
        return BattleManager.isPlayerAliveInMatch(candidate);
    }

    private static List<ServerPlayer> collectCandidates(MinecraftServer server, ServerPlayer spectator) {
        List<ServerPlayer> allAlive = new ArrayList<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (isValidAliveTarget(sp, spectator)) {
                allAlive.add(sp);
            }
        }
        if (allAlive.isEmpty()) return List.of();

        allAlive.sort(
            Comparator.comparingInt((ServerPlayer p) -> {
                int t = BattleManager.teamIndexOf(p);
                return t == 0 ? 99 : t;
            })
            .thenComparing(p -> p.getName().getString(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(ServerPlayer::getUUID)
        );

        if (PvpBattleConfig.SPECTATE_ALLOW_ANY_ALIVE.get()) {
            return allAlive;
        }

        // 优先仅限本队存活队友，全队团灭后自动解锁全场
        int myTeam = BattleManager.teamIndexOf(spectator);
        if (myTeam >= 1 && myTeam <= 4) {
            List<ServerPlayer> teammates = new ArrayList<>();
            for (ServerPlayer sp : allAlive) {
                if (BattleManager.teamIndexOf(sp) == myTeam) {
                    teammates.add(sp);
                }
            }
            if (!teammates.isEmpty()) {
                return teammates;
            }
        }
        return allAlive;
    }

    @Nullable
    private static ServerPlayer pickPriorityTarget(ServerPlayer spectator, List<ServerPlayer> candidates) {
        if (candidates.isEmpty()) return null;
        // 1. 优先存活同队队友
        int myTeam = BattleManager.teamIndexOf(spectator);
        if (myTeam >= 1 && myTeam <= 4) {
            for (ServerPlayer c : candidates) {
                if (BattleManager.teamIndexOf(c) == myTeam) {
                    return c;
                }
            }
        }
        // 2. 其次击杀自己的凶手
        UUID killerId = LAST_KILLER.get(spectator.getUUID());
        if (killerId != null) {
            for (ServerPlayer c : candidates) {
                if (c.getUUID().equals(killerId)) {
                    return c;
                }
            }
        }
        // 3. 否则列表首位存活玩家
        return candidates.get(0);
    }

    private static void sendSync(ServerPlayer spectator, Session s, boolean force) {
        if (spectator == null || spectator.connection == null || spectator.server == null) return;
        MinecraftServer server = spectator.server;
        List<ServerPlayer> candidates = collectCandidates(server, spectator);
        int aliveCount = candidates.size();

        boolean attached = !s.freeRoam && s.targetId != null && s.pendingSwitchTick == 0L;
        ServerPlayer target = attached ? server.getPlayerList().getPlayer(s.targetId) : null;
        if (attached && (target == null || !isValidAliveTarget(target, spectator))) {
            attached = false;
            target = null;
        }

        int targetIndex = 0;
        if (target != null) {
            for (int i = 0; i < candidates.size(); i++) {
                if (candidates.get(i).getUUID().equals(target.getUUID())) {
                    targetIndex = i + 1;
                    break;
                }
            }
        }

        float hp = target != null ? target.getHealth() : 0.0F;
        float maxHp = target != null ? Math.max(1.0F, target.getMaxHealth()) : 20.0F;
        float abs = target != null ? target.getAbsorptionAmount() : 0.0F;
        int kills = target != null ? BattleManager.killsOf(target.getUUID()) : 0;

        if (!force
            && attached == s.lastAttached
            && aliveCount == s.lastAliveCount
            && targetIndex == s.lastTargetIndex
            && Math.abs(hp - s.lastHp) < 0.05F
            && Math.abs(abs - s.lastAbs) < 0.05F
            && kills == s.lastKills) {
            s.lastSyncTick = server.overworld().getGameTime();
            return;
        }

        s.lastSyncTick = server.overworld().getGameTime();
        s.lastAttached = attached;
        s.lastAliveCount = aliveCount;
        s.lastTargetIndex = targetIndex;
        s.lastHp = hp;
        s.lastAbs = abs;
        s.lastKills = kills;

        PvpBattleMod.S2CSpectateSyncPacket pkt = new PvpBattleMod.S2CSpectateSyncPacket(
            true,
            attached,
            target != null ? target.getId() : -1,
            target != null ? target.getUUID() : null,
            target != null ? target.getName().getString() : "",
            target != null ? BattleManager.teamIndexOf(target) : 0,
            target != null ? BattleManager.detectClassShort(target) : "",
            hp,
            maxHp,
            abs,
            kills,
            targetIndex,
            aliveCount,
            PvpBattleConfig.SPECTATE_ALLOW_FREE_ROAM.get()
        );
        PvpBattleMod.NET.send(PacketDistributor.PLAYER.with(() -> spectator), pkt);
    }

    private static void sendInactive(ServerPlayer spectator) {
        if (spectator == null || spectator.connection == null) return;
        PvpBattleMod.S2CSpectateSyncPacket pkt = new PvpBattleMod.S2CSpectateSyncPacket(
            false, false, -1, null, "", 0, "", 0.0F, 20.0F, 0.0F, 0, 0, 0, true
        );
        PvpBattleMod.NET.send(PacketDistributor.PLAYER.with(() -> spectator), pkt);
    }
}
