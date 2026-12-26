package abyss;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModList;

public final class AllyCheck {
    private AllyCheck() {}

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final ForgeConfigSpec.BooleanValue PROTECT_NEUTRAL = BUILDER
        .comment("Protect non-enemy mobs unless targeting the caster or an ally.")
        .define("protectNeutralMobs", false);
    static final ForgeConfigSpec CONFIG = BUILDER.build();

    public static boolean isFriendly(ServerPlayer caster, LivingEntity target) {
        if (target.isSpectator() || target instanceof Player p && p.isCreative() || target instanceof ArmorStand) return true;
        if (allied(caster, target)) return true;
        if (target instanceof Player || target instanceof Enemy) return false;
        if (!PROTECT_NEUTRAL.get()) return false;
        if (!(target instanceof Mob mob)) return true;
        LivingEntity victim = mob.getTarget();
        // Passive protection alone does not make a mob a teammate.
        return victim == null || !victim.isAlive() || !allied(caster, victim);
    }

    private static boolean allied(ServerPlayer caster, LivingEntity target) {
        UUID self = caster.getUUID();
        if (caster == target || self.equals(target.getUUID())
                || caster.isAlliedTo(target) || target.isAlliedTo(caster)) return true;
        if (target instanceof Player) return Ftb.friendly(self, target.getUUID());
        if (!(target instanceof OwnableEntity ownable)) return false;
        LivingEntity actualOwner = ownable.getOwner();
        if (actualOwner != null && (actualOwner == caster || caster.isAlliedTo(actualOwner)
                || actualOwner.isAlliedTo(caster))) return true;
        UUID owner = ownable.getOwnerUUID();
        if (owner == null) return false;
        if (self.equals(owner)) return true;
        var server = caster.serverLevel().getServer();
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player != null) {
            if (player.isCreative() || player.isSpectator()
                    || caster.isAlliedTo(player) || player.isAlliedTo(caster)) return true;
        } else if (caster.getTeam() != null) {
            // Vanilla scoreboard membership is keyed by player name, even offline.
            var cache = server.getProfileCache();
            var profile = cache == null ? Optional.<com.mojang.authlib.GameProfile>empty() : cache.get(owner);
            if (profile.isEmpty()) return true;
            var team = server.getScoreboard().getPlayersTeam(profile.get().getName());
            if (team != null && team.isAlliedTo(caster.getTeam())) return true;
        }
        return Ftb.friendly(self, owner);
    }

    private static final class Ftb {
        private static final boolean LOADED = ModList.get().isLoaded("ftbteams");
        private static boolean warned;
        private static final Methods METHODS = resolve();

        private record Methods(Method api, Method manager, Method same, Method team,
                               Method id, Method rank) {}

        private static Methods resolve() {
            if (!LOADED) return null;
            try {
                String path = "dev.ftb.mods.ftbteams.api.";
                Method api = Class.forName(path + "FTBTeamsAPI").getMethod("api");
                Method manager = api.getReturnType().getMethod("getManager");
                Class<?> type = manager.getReturnType();
                Class<?> team = Class.forName(path + "Team");
                return new Methods(api, manager,
                    type.getMethod("arePlayersInSameTeam", UUID.class, UUID.class),
                    type.getMethod("getTeamForPlayerID", UUID.class),
                    team.getMethod("getId"), team.getMethod("getRankForPlayer", UUID.class));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                warn(ex);
                return null;
            }
        }

        private static void warn(Throwable ex) {
            if (!warned) {
                warned = true;
                LogUtils.getLogger().warn("The Gaze: FTB Teams check failed, protecting unresolved targets", ex);
            }
        }

        private static boolean ally(Object team, UUID player) throws ReflectiveOperationException {
            return team != null && "ALLY".equals(((Enum<?>) METHODS.rank.invoke(team, player)).name());
        }

        static boolean friendly(UUID a, UUID b) {
            if (!LOADED) return false;
            if (METHODS == null) return true;
            try {
                Object manager = METHODS.manager.invoke(METHODS.api.invoke(null));
                if ((boolean) METHODS.same.invoke(manager, a, b)) return true;
                Object x = ((Optional<?>) METHODS.team.invoke(manager, a)).orElse(null);
                Object y = ((Optional<?>) METHODS.team.invoke(manager, b)).orElse(null);
                if (ally(x, b) || ally(y, a)) return true;
                if (x == null || y == null) return false;
                UUID left = (UUID) METHODS.id.invoke(x);
                UUID right = (UUID) METHODS.id.invoke(y);
                return left.equals(right) || ally(x, right) || ally(y, left);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                warn(ex);
                return true;
            }
        }
    }
}
