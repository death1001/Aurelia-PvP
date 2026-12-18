package pvp.lumenstaff;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/** Server-thread-only compatibility adapter for the scroll-enabled pvpbattle. */
public final class BattleAccess {
    private static final String CATEGORY = "pvp_skill_damage_cat";
    private static final String[] TEAMS = {"al_t1", "al_t2", "al_t3", "al_t4"};
    private static final AtomicBoolean REPORTED = new AtomicBoolean();
    private static volatile boolean broken;

    private BattleAccess() {}

    private record Hooks(Method live, Method round, Method cast, Method combatArea, Method view,
                         Method actor, Method team, Method bounds, Method cathedral, Teams ftb) {}
    private record Teams(Method api, Method managerLoaded, Method manager, Method sameTeam) {}
    private static final class Binding {
        private static final Hooks HOOKS = connect();
    }

    private static Method method(Class<?> owner, String name, Class<?>... args)
            throws ReflectiveOperationException {
        Method result = owner.getDeclaredMethod(name, args);
        if (!result.trySetAccessible()) {
            throw new IllegalAccessException(owner.getName() + "." + name + " is not accessible");
        }
        return result;
    }

    private static Hooks connect() {
        try {
            Class<?> battle = Class.forName("pvp.pvpbattle.BattleManager");
            Class<?> arena = Class.forName("pvp.pvpbattle.ArenaBounds");
            Method view = method(battle, "scrollView", ServerPlayer.class);
            Teams teams = null;
            if (ModList.get().isLoaded("ftbteams")) {
                Class<?> ftb = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
                Method api = ftb.getMethod("api");
                Class<?> apiType = api.getReturnType();
                Method manager = apiType.getMethod("getManager");
                teams = new Teams(api, apiType.getMethod("isManagerLoaded"), manager,
                    manager.getReturnType().getMethod("arePlayersInSameTeam",
                        java.util.UUID.class, java.util.UUID.class));
            }
            return new Hooks(method(battle, "isRoundLive"), method(battle, "scrollRound"),
                method(battle, "canCast", ServerPlayer.class), method(battle, "inCombatArea", ServerPlayer.class),
                view, method(view.getReturnType(), "actor"), method(battle, "teamKeyOf", ServerPlayer.class),
                arena.getMethod("insideXZ", int.class, int.class),
                arena.getMethod("insideCathedral", double.class, double.class), teams);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            fail(e);
            return null;
        }
    }

    private static void fail(Throwable e) {
        broken = true;
        if (REPORTED.compareAndSet(false, true)) {
            LogUtils.getLogger().warn("Lumen Staff disabled arena actions: incompatible battle/team integration", e);
        }
    }

    private static Hooks hooks() {
        return broken ? null : Binding.HOOKS;
    }

    public static boolean canCast(ServerPlayer p) {
        if (p == null || !p.server.isSameThread() || !p.server.isPvpAllowed()) return false;
        Hooks h = hooks();
        if (h == null) return false;
        try {
            return (boolean) h.cast.invoke(null, p) && area(p.serverLevel(), p.position());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            fail(e);
            return false;
        }
    }

    public static boolean target(ServerPlayer caster, ServerPlayer target) {
        if (target == null || caster == null || caster.getUUID().equals(target.getUUID())
                || caster.serverLevel() != target.serverLevel() || !canCast(caster)) return false;
        Hooks h = hooks();
        if (h == null) return false;
        try {
            // Unlike canCast, the actor test accepts a rostered enemy who is riding.
            if (!(boolean) h.combatArea.invoke(null, target)
                    || !(boolean) h.actor.invoke(h.view.invoke(null, target))
                    || !area(target.serverLevel(), target.position())
                    || h.team.invoke(null, caster).equals(h.team.invoke(null, target))
                    || caster.isAlliedTo(target) || target.isAlliedTo(caster)) return false;
            // Treat any shared genuine match tag as allied even if conflicting tags were added.
            for (String team : TEAMS) {
                if (caster.getTags().contains(team) && target.getTags().contains(team)) return false;
            }
            if (h.ftb == null) return true;
            Object api = h.ftb.api.invoke(null);
            return (boolean) h.ftb.managerLoaded.invoke(api)
                && !(boolean) h.ftb.sameTeam.invoke(h.ftb.manager.invoke(api), caster.getUUID(), target.getUUID());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            fail(e);
            return false;
        }
    }

    public static boolean area(ServerLevel level, Vec3 pos) {
        if (level == null || pos == null || level != level.getServer().overworld()
                || !Double.isFinite(pos.x) || !Double.isFinite(pos.y) || !Double.isFinite(pos.z)) return false;
        var border = level.getWorldBorder();
        if (pos.x < border.getMinX() || pos.x >= border.getMaxX()
                || pos.z < border.getMinZ() || pos.z >= border.getMaxZ()) return false;
        Hooks h = hooks();
        if (h == null) return false;
        try {
            return (boolean) h.bounds.invoke(null, Mth.floor(pos.x), Mth.floor(pos.z))
                && !(boolean) h.cathedral.invoke(null, pos.x, pos.z);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            fail(e);
            return false;
        }
    }

    public static long round() {
        Hooks h = hooks();
        if (h == null) return -1;
        try {
            return (boolean) h.live.invoke(null) ? (long) h.round.invoke(null) : -1;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            fail(e);
            return -1;
        }
    }

    public static boolean damage(ServerPlayer caster, ServerPlayer foe, float amount) {
        if (!Float.isFinite(amount) || amount <= 0 || !target(caster, foe)) return false;
        // Vanilla indirect magic honors hurt cooldown and invulnerability. Decline if
        // a datapack has made that damage type bypass either guard.
        var source = caster.damageSources().indirectMagic(caster, caster);
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypeTags.BYPASSES_COOLDOWN)) return false;
        var data = caster.getPersistentData();
        Tag before = data.get(CATEGORY);
        if (before != null) before = before.copy();
        data.putString(CATEGORY, "staves");
        try {
            return foe.hurt(source, amount);
        } finally {
            if (before == null) data.remove(CATEGORY);
            else data.put(CATEGORY, before);
        }
    }
}
