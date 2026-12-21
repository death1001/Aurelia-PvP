package pvp.pvpbattle;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 对局期间消除 FTB Teams 与 AlbaHall 小队（al_t1~al_t4）的双轨冲突：
 * - 若同一 FTB Party 内存在不同 AlbaHall 小队的参赛玩家，自动将冲突成员移出该 Party
 * - 若 FTB Party 将敌对 AlbaHall 小队成员设为 ALLY，自动解除该 Ally 关系
 * 纯反射可选接入，不引入编译期依赖。
 */
final class FtbTeamSync {
    private static final boolean PRESENT = ModList.get().isLoaded("ftbteams");
    private static final AtomicBoolean WARNED = new AtomicBoolean();
    private static final Hooks HOOKS = bind();

    private record Hooks(
        Method api,
        Method isManagerLoaded,
        Method getManager,
        Method getTeamForPlayerID,
        Method isPartyTeam,
        Method getMembers,
        Method getPlayersByRank,
        Method partyLeave,
        Method partyRemoveAlly,
        Object rankAlly
    ) {}

    private FtbTeamSync() {}

    private static void warn(Throwable e) {
        if (WARNED.compareAndSet(false, true)) {
            LogUtils.getLogger().warn("PvpBattle: FTB Teams sync unavailable", e);
        }
    }

    private static Hooks bind() {
        if (!PRESENT) return null;
        try {
            Class<?> apiCls = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
            Method api = apiCls.getMethod("api");
            Class<?> apiRet = api.getReturnType();
            Method loaded = apiRet.getMethod("isManagerLoaded");
            Method getMgr = apiRet.getMethod("getManager");
            Class<?> mgrCls = getMgr.getReturnType();
            Method getTeam = mgrCls.getMethod("getTeamForPlayerID", UUID.class);

            Class<?> teamCls = Class.forName("dev.ftb.mods.ftbteams.api.Team");
            Class<?> rankCls = Class.forName("dev.ftb.mods.ftbteams.api.TeamRank");
            Object rankAlly = Enum.valueOf(rankCls.asSubclass(Enum.class), "ALLY");
            Method isParty = teamCls.getMethod("isPartyTeam");
            Method getMembers = teamCls.getMethod("getMembers");
            Method getByRank = teamCls.getMethod("getPlayersByRank", rankCls);

            Class<?> partyCls = Class.forName("dev.ftb.mods.ftbteams.data.PartyTeam");
            Method leave = partyCls.getMethod("leave", UUID.class);
            Method removeAlly = partyCls.getMethod("removeAlly", CommandSourceStack.class, Collection.class);

            return new Hooks(api, loaded, getMgr, getTeam, isParty, getMembers, getByRank, leave, removeAlly, rankAlly);
        } catch (Throwable e) {
            warn(e);
            return null;
        }
    }

    /**
     * 清理所有跨 AlbaHall 小队的 FTB Party 同队与 Ally 关系。
     * @param rosterTeams 参赛玩家 UUID -> AlbaHall teamKey（t1~t4 或 solo:uuid）
     */
    @SuppressWarnings("unchecked")
    static void clearOpposingRelations(MinecraftServer server, Map<UUID, String> rosterTeams) {
        if (!PRESENT || HOOKS == null || server == null || rosterTeams == null || rosterTeams.size() < 2) return;
        try {
            Object apiObj = HOOKS.api.invoke(null);
            if (!(boolean) HOOKS.isManagerLoaded.invoke(apiObj)) return;
            Object manager = HOOKS.getManager.invoke(apiObj);

            // 收集所有涉及参赛玩家的 FTB PartyTeam（按引用去重）
            Set<Object> parties = Collections.newSetFromMap(new IdentityHashMap<>());
            for (UUID uid : rosterTeams.keySet()) {
                Optional<?> opt = (Optional<?>) HOOKS.getTeamForPlayerID.invoke(manager, uid);
                if (opt.isPresent()) {
                    Object team = opt.get();
                    if ((boolean) HOOKS.isPartyTeam.invoke(team)) {
                        parties.add(team);
                    }
                }
            }
            if (parties.isEmpty()) return;

            CommandSourceStack adminSrc = server.createCommandSourceStack().withSuppressedOutput().withPermission(4);
            Set<UUID> notified = new HashSet<>();

            for (Object party : parties) {
                Set<UUID> members = new HashSet<>((Set<UUID>) HOOKS.getMembers.invoke(party));

                // 1. 检查该 Party 内是否存在不同 AlbaHall 小队的参赛玩家
                Set<String> distinctAlbaTeams = new HashSet<>();
                List<UUID> rosterMembers = new ArrayList<>();
                for (UUID m : members) {
                    String tk = rosterTeams.get(m);
                    if (tk != null) {
                        distinctAlbaTeams.add(tk);
                        rosterMembers.add(m);
                    }
                }
                if (distinctAlbaTeams.size() >= 2) {
                    // 存在跨队冲突：将所有冲突参赛成员移出该 FTB Party（回到个人 PlayerTeam）
                    for (UUID m : rosterMembers) {
                        try {
                            HOOKS.partyLeave.invoke(party, m);
                            notified.add(m);
                        } catch (Throwable ignored) {}
                    }
                    continue;
                }

                // 2. Party 内参赛成员同属一个 AlbaHall 小队：检查是否有敌对小队成员被设为 ALLY
                if (distinctAlbaTeams.size() == 1) {
                    String partyAlbaTeam = distinctAlbaTeams.iterator().next();
                    Map<UUID, ?> allies = (Map<UUID, ?>) HOOKS.getPlayersByRank.invoke(party, HOOKS.rankAlly);
                    if (allies != null && !allies.isEmpty()) {
                        List<GameProfile> toRemove = new ArrayList<>();
                        for (UUID allyId : new ArrayList<>(allies.keySet())) {
                            String allyAlbaTeam = rosterTeams.get(allyId);
                            if (allyAlbaTeam != null && !allyAlbaTeam.equals(partyAlbaTeam)) {
                                GameProfile prof = resolveProfile(server, allyId);
                                if (prof != null) {
                                    toRemove.add(prof);
                                    notified.add(allyId);
                                }
                            }
                        }
                        if (!toRemove.isEmpty()) {
                            try {
                                HOOKS.partyRemoveAlly.invoke(party, adminSrc, toRemove);
                                notified.addAll(rosterMembers);
                            } catch (Throwable ignored) {}
                        }
                    }
                }
            }

            for (UUID uid : notified) {
                ServerPlayer sp = server.getPlayerList().getPlayer(uid);
                if (sp != null) {
                    sp.sendSystemMessage(Component.literal(
                        "§e[小队同步] §f已自动解除与敌对小队成员的 FTB Teams 同队/结盟关系，以确保对局公平！"
                    ));
                }
            }
        } catch (Throwable e) {
            warn(e);
        }
    }

    private static GameProfile resolveProfile(MinecraftServer server, UUID uuid) {
        ServerPlayer online = server.getPlayerList().getPlayer(uuid);
        if (online != null) return online.getGameProfile();
        var cache = server.getProfileCache();
        if (cache != null) {
            var opt = cache.get(uuid);
            if (opt.isPresent()) return opt.get();
        }
        return new GameProfile(uuid, uuid.toString().substring(0, 8));
    }
}
