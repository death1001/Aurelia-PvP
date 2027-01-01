package pvp.hulk;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 整合包统一友伤判定：排除自己、旁观者、创造模式、己方驯服宠物、原版计分板队友、al_t1~t4 队伍标签及 FTB Teams 同队。
 */
public final class AllyCheck {
    private static final String[] TEAM_TAGS = {"al_t1", "al_t2", "al_t3", "al_t4"};

    private AllyCheck() {}

    public static boolean isFriendly(ServerPlayer caster, LivingEntity target) {
        if (target == null || !target.isAlive()) return true;
        if (caster == target || caster.getUUID().equals(target.getUUID())) return true;
        if (target.isSpectator() || target instanceof Player p && p.isCreative()) return true;
        if (caster.isAlliedTo(target) || target.isAlliedTo(caster)) return true;

        if (sameTags(caster,target)) return true;
        if (target instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null) {
            UUID owner = ownable.getOwnerUUID();
            if (caster.getUUID().equals(owner)) return true;
            ServerPlayer ownerPlayer = caster.serverLevel().getServer().getPlayerList().getPlayer(owner);
            if (ownerPlayer != null && (sameTags(caster,ownerPlayer) || caster.isAlliedTo(ownerPlayer) || friendlyTeams(caster.getUUID(), owner))) {
                return true;
            }
        }
        if (target instanceof ServerPlayer foe) {
            return !Ftb.opponents(caster.getUUID(), foe.getUUID());
        }
        return false;
    }

    private static boolean sameTags(ServerPlayer caster, LivingEntity target) {
        for (String tag:TEAM_TAGS)
            if (caster.getTags().contains(tag) && target.getTags().contains(tag)) return true;
        return false;
    }

    private static boolean friendlyTeams(UUID a, UUID b) {
        return !Ftb.opponents(a, b);
    }

    private static final class Ftb {
        static final boolean PRESENT = ModList.get().isLoaded("ftbteams");
        static final AtomicBoolean WARNED = new AtomicBoolean();
        record Api(Method api, Method loaded, Method manager, Method same) {}
        static final Api HOOK = bind();

        static void warn(Throwable e) {
            if (WARNED.compareAndSet(false, true)) {
                LogUtils.getLogger().warn("Hulk: FTB Teams check unavailable; protecting team targets", e);
            }
        }

        static Api bind() {
            if (!PRESENT) return null;
            try {
                Method api = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api");
                Class<?> t = api.getReturnType();
                Method mgr = t.getMethod("getManager");
                return new Api(api, t.getMethod("isManagerLoaded"), mgr,
                        mgr.getReturnType().getMethod("arePlayersInSameTeam", UUID.class, UUID.class));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                warn(e);
                return null;
            }
        }

        static boolean opponents(UUID a, UUID b) {
            if (!PRESENT) return true;
            if (HOOK == null) return false;
            try {
                Object api = HOOK.api.invoke(null);
                return (boolean) HOOK.loaded.invoke(api)
                        && !(boolean) HOOK.same.invoke(HOOK.manager.invoke(api), a, b);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                warn(e);
                return false;
            }
        }
    }
}
