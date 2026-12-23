package pvp.captainamerica;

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
 * 整合包统一友伤判定（仿照 thegaze / lumenstaff 的规范）：
 *  - 排除自己、旁观者、创造模式、被驯服的宠物（含钢铁侠自己）
 *  - 排除原版 scoreboard 队友、al_t1~t4 队伍标签队友
 *  - 通过反射接入 FTB Teams 同队/盟友判定（无 FTB 时不误伤）
 */
public final class AllyCheck {
    private static final String[] TEAM_TAGS = {"al_t1", "al_t2", "al_t3", "al_t4"};
    private AllyCheck() {}

    /** caster 是否应当把 target 视作友方（true=不能伤害）。 */
    public static boolean isFriendly(ServerPlayer caster, LivingEntity target) {
        if (target == null || !target.isAlive()) return true;
        if (caster == target || caster.getUUID().equals(target.getUUID())) return true;
        if (target.isSpectator() || target instanceof Player p && p.isCreative()) return true;
        // 原版队伍/盟友
        if (caster.isAlliedTo(target) || target.isAlliedTo(caster)) return true;
        // 驯服的宠物（OwnableEntity 覆盖狗/猫/本 Mod 钢铁侠若有 owner）
        if (target instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null) {
            UUID owner = ownable.getOwnerUUID();
            if (caster.getUUID().equals(owner)) return true;
            ServerPlayer ownerPlayer = caster.serverLevel().getServer().getPlayerList().getPlayer(owner);
            if (ownerPlayer != null) {
                if (caster.isAlliedTo(ownerPlayer) || friendlyTeams(caster.getUUID(), owner)) return true;
                for (String tag : TEAM_TAGS) {
                    if (caster.getTags().contains(tag) && ownerPlayer.getTags().contains(tag)) return true;
                }
            }
        }
        // 玩家目标：队伍标签 + FTB Teams
        if (target instanceof ServerPlayer foe) {
            for (String tag : TEAM_TAGS) {
                if (caster.getTags().contains(tag) && foe.getTags().contains(tag)) return true;
            }
            return !Ftb.opponents(caster.getUUID(), foe.getUUID());
        }
        return false;
    }

    private static boolean friendlyTeams(UUID a, UUID b) {
        return !Ftb.opponents(a, b);
    }

    /** 可选 FTB Teams 适配，反射调用，缺失时返回 true（保护目标）。 */
    private static final class Ftb {
        static final boolean PRESENT = ModList.get().isLoaded("ftbteams");
        static final AtomicBoolean WARNED = new AtomicBoolean();
        record Api(Method api, Method loaded, Method manager, Method same) {}
        static final Api HOOK = bind();

        static void warn(Throwable e) {
            if (WARNED.compareAndSet(false, true)) {
                LogUtils.getLogger().warn("CaptainAmerica: FTB Teams check unavailable; protecting team targets", e);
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

        /** true = 明确是敌对（可伤害）；false = 同队/未知（保护）。 */
        static boolean opponents(UUID a, UUID b) {
            if (!PRESENT) return true;   // 无 FTB：靠 scoreboard / 标签，不主动保护
            if (HOOK == null) return false; // 有 FTB 但反射失败：保护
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
