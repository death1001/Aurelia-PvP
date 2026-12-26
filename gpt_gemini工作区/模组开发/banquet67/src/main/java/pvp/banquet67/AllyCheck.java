package pvp.banquet67;

import pvp.banquet67.domain.BanquetRules;
import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import pvp.banquet67.entity.BanquetCoreEntity;
import pvp.banquet67.entity.Performer;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Aurelia-PvP 统一友伤与目标筛选判定（对齐 joker / spiderman 规范）：
 *  - 排除联合施法者本人、旁观/创造玩家、原版队伍队友、al_t1~t4 标签队友、FTB Teams 同队、驯服宠物
 *  - 领域效果仅作用于敌对玩家与敌对怪物（Enemy），友好 NPC 不受任何影响
 */
public final class AllyCheck {
    private AllyCheck() {}

    /** 两名玩家是否为同队友方（用于双人共振判定与友伤保护）。 */
    public static boolean isFriendlyPlayer(ServerPlayer a, ServerPlayer b) {
        if (a == null || b == null) return false;
        if (a == b || a.getUUID().equals(b.getUUID())) return true;
        return BanquetRules.allies(BanquetRules.team(a.getTags()), BanquetRules.team(b.getTags()),
                () -> a.isAlliedTo(b) || b.isAlliedTo(a) || Ftb.sameTeam(a.getUUID(), b.getUUID()));
    }

    /** target 对单个 caster 是否为友方（true = 免疫伤害/效果）。 */
    public static boolean isFriendly(ServerPlayer caster, LivingEntity target) {
        if (target == null || !target.isAlive()) return true;
        if (caster == null) return false;
        if (caster == target || caster.getUUID().equals(target.getUUID())) return true;
        if (target.isSpectator() || (target instanceof Player p && p.isCreative())) return true;
        if (target instanceof ServerPlayer foe) return isFriendlyPlayer(caster, foe);
        if (caster.isAlliedTo(target) || target.isAlliedTo(caster)) return true;
        if (target instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null) {
            UUID owner = ownable.getOwnerUUID();
            if (caster.getUUID().equals(owner)) return true;
            ServerPlayer ownerPlayer = caster.serverLevel().getServer().getPlayerList().getPlayer(owner);
            if (ownerPlayer != null) return isFriendlyPlayer(caster, ownerPlayer);
            if (Ftb.sameTeam(caster.getUUID(), owner)) return true;
        }
        return false;
    }

    /** target 对联合施法者集合中的任意一人是否为友方。 */
    public static boolean isFriendlyToAny(MinecraftServer server, Collection<UUID> casterIds, LivingEntity target) {
        if (target == null || !target.isAlive()) return true;
        if (target.isSpectator() || (target instanceof Player p && p.isCreative())) return true;
        if (casterIds.contains(target.getUUID())) return true;
        for (UUID cid : casterIds) {
            ServerPlayer caster = server != null ? server.getPlayerList().getPlayer(cid) : null;
            if (caster != null && isFriendly(caster, target)) return true;
            if (target instanceof OwnableEntity ownable && cid.equals(ownable.getOwnerUUID())) return true;
        }
        return false;
    }

    /** 领域有效敌对目标：敌对玩家及除本模组演出实体/核心/盔甲架/友方外的所有活体目标（含中立生物、假人与 Boss）。 */
    public static boolean isValidDomainTarget(MinecraftServer server, Collection<UUID> casterIds, LivingEntity target) {
        if (target == null || !target.isAlive() || target.isRemoved()) return false;
        if (target instanceof BanquetCoreEntity || target instanceof Performer || target instanceof ArmorStand) return false;
        if (target instanceof Player && !(target instanceof ServerPlayer)) return false;
        return !isFriendlyToAny(server, casterIds, target);
    }

    private static final class Ftb {
        static final boolean PRESENT = ModList.get().isLoaded("ftbteams");
        static final AtomicBoolean WARNED = new AtomicBoolean();
        record Api(Method api, Method loaded, Method manager, Method same) {}
        static final Api HOOK = bind();

        static void warn(Throwable e) {
            if (WARNED.compareAndSet(false, true)) {
                LogUtils.getLogger().warn("Banquet67: FTB Teams check unavailable; using explicit teams only", e);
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

        static boolean sameTeam(UUID a, UUID b) {
            if (!PRESENT) return false;
            if (HOOK == null) return false;
            try {
                Object api = HOOK.api.invoke(null);
                return (boolean) HOOK.loaded.invoke(api)
                        && (boolean) HOOK.same.invoke(HOOK.manager.invoke(api), a, b);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                warn(e);
                return false;
            }
        }
    }
}
