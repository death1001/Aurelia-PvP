package pvp.zulantitan;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Aurelia-PvP 统一友军与队伍判定（零硬依赖，与 classskills / banquet67 完全对齐）：
 * 1. AlbaHall 小队标签 (al_t1 ~ al_t4) 最高优先级；
 * 2. 原版 Scoreboard 队伍 (isAlliedTo)；
 * 3. FTB Teams 反射软挂钩；
 * 4. OwnableEntity / TraceableEntity 召唤物归属链。
 */
public final class ZulanAllyUtil {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String[] ALBA_TEAM_TAGS = { "al_t1", "al_t2", "al_t3", "al_t4" };

    private ZulanAllyUtil() {}

    @Nullable
    public static String getAlbaTeamTag(@Nullable Entity e) {
        if (e == null) return null;
        Set<String> tags = e.getTags();
        if (tags.isEmpty()) return null;
        for (String t : ALBA_TEAM_TAGS) {
            if (tags.contains(t)) return t;
        }
        return null;
    }

    @Nullable
    public static Entity resolveOwner(@Nullable Entity e) {
        if (e == null) return null;
        if (e instanceof OwnableEntity ownable) {
            LivingEntity owner = ownable.getOwner();
            if (owner != null) return owner;
            UUID id = ownable.getOwnerUUID();
            if (id != null && e.getServer() != null) {
                ServerPlayer online = e.getServer().getPlayerList().getPlayer(id);
                if (online != null) return online;
            }
        }
        if (e instanceof TraceableEntity traceable) {
            Entity owner = traceable.getOwner();
            if (owner != null) return owner;
        }
        return e;
    }

    @Nullable
    public static UUID resolveOwnerUuid(@Nullable Entity e) {
        if (e == null) return null;
        if (e instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null) {
            return ownable.getOwnerUUID();
        }
        Entity resolved = resolveOwner(e);
        return resolved != null ? resolved.getUUID() : null;
    }

    /**
     * 纯规则判断：已知两方的 Alba 标签与 fallback 友军函数，判断是否为同队友军。
     */
    public static boolean areTeamsAllied(@Nullable String albaA, @Nullable String albaB, boolean fallbackAllied) {
        if (albaA != null && albaB != null) {
            return albaA.equals(albaB);
        }
        return fallbackAllied;
    }

    public static boolean areAllies(@Nullable Entity a, @Nullable Entity b) {
        if (a == null || b == null) return false;
        if (a == b) return true;
        Entity oa = resolveOwner(a);
        Entity ob = resolveOwner(b);
        UUID ua = resolveOwnerUuid(a);
        UUID ub = resolveOwnerUuid(b);
        if (ua != null && ua.equals(ub)) return true;

        String albaA = getAlbaTeamTag(oa);
        String albaB = getAlbaTeamTag(ob);
        boolean fallback = (oa != null && ob != null && (oa.isAlliedTo(ob) || ob.isAlliedTo(oa)))
            || (ua != null && ub != null && Ftb.sameTeam(ua, ub));
        return areTeamsAllied(albaA, albaB, fallback);
    }

    public static boolean isValidFriendlyUnitTarget(@Nullable Entity ownerOrUnit, @Nullable LivingEntity candidate) {
        if (candidate == null || !candidate.isAlive() || candidate.isRemoved()) return false;
        if (candidate instanceof ArmorStand) return false;
        if (candidate.isSpectator() || (candidate instanceof Player p && p.isCreative())) return false;
        if (ownerOrUnit != null && areAllies(ownerOrUnit, candidate)) return false;
        return true;
    }

    /**
     * 获取与击杀者同队的全部在线存活玩家（含本人，不跨维度）。
     */
    public static List<ServerPlayer> collectTeammates(ServerPlayer killer) {
        List<ServerPlayer> list = new ArrayList<>();
        if (killer == null) return list;
        MinecraftServer server = killer.getServer();
        if (server == null) {
            if (killer.isAlive()) list.add(killer);
            return list;
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!sp.isAlive() || sp.isSpectator()) continue;
            if (sp.level() != killer.level()) continue;
            if (sp == killer || areAllies(killer, sp)) {
                list.add(sp);
            }
        }
        if (list.isEmpty() && killer.isAlive()) {
            list.add(killer);
        }
        return list;
    }

    private static final class Ftb {
        static final boolean PRESENT = ModList.get().isLoaded("ftbteams");
        static final AtomicBoolean WARNED = new AtomicBoolean();
        record Api(Method api, Method loaded, Method manager, Method same) {}
        static final Api HOOK = bind();

        static Api bind() {
            if (!PRESENT) return null;
            try {
                Method api = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api");
                Class<?> t = api.getReturnType();
                Method mgr = t.getMethod("getManager");
                return new Api(api, t.getMethod("isManagerLoaded"), mgr,
                    mgr.getReturnType().getMethod("arePlayersInSameTeam", UUID.class, UUID.class));
            } catch (Throwable e) {
                if (WARNED.compareAndSet(false, true)) {
                    LOG.warn("ZulanTitan: FTB Teams hook unavailable, using AlbaHall + Scoreboard teams only", e);
                }
                return null;
            }
        }

        static boolean sameTeam(UUID a, UUID b) {
            if (HOOK == null || a == null || b == null) return false;
            try {
                Object api = HOOK.api().invoke(null);
                if (!Boolean.TRUE.equals(HOOK.loaded().invoke(api))) return false;
                Object mgr = HOOK.manager().invoke(api);
                return Boolean.TRUE.equals(HOOK.same().invoke(mgr, a, b));
            } catch (Throwable e) {
                if (WARNED.compareAndSet(false, true)) {
                    LOG.warn("ZulanTitan: FTB Teams check failed", e);
                }
                return false;
            }
        }
    }
}
