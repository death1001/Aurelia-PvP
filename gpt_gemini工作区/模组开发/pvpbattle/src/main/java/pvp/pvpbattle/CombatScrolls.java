package pvp.pvpbattle;

import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** All target decisions, timers and positions are authoritative server state, never sent by clients. */
final class CombatScrolls {
    private CombatScrolls() { }
    static final double AIM_RANGE = 16.0;
    private record Root(UUID caster, ResourceKey<Level> world, Vec3 anchor, long end) {}
    private static final Map<UUID, Root> roots = new HashMap<>();
    private static final Map<UUID, Long> immunity = new HashMap<>();

    static boolean rooted(ServerPlayer p) {
        Root r = roots.get(p.getUUID());
        return r != null && r.world().equals(p.level().dimension()) && p.server.overworld().getGameTime() < r.end();
    }
    static void clear() { roots.clear(); immunity.clear(); }
    static void invalidate(UUID id) {
        roots.entrySet().removeIf(e -> e.getKey().equals(id) || e.getValue().caster().equals(id));
        // Keep short-lived immunity until its natural end: reconnecting or changing
        // dimensions cannot turn a freed player into a fresh chain-control target.
    }
    private static ServerPlayer aim(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), delta = p.getViewVector(1F).scale(AIM_RANGE), end = eye.add(delta);
        var wall = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double limit = wall.getType() == HitResult.Type.MISS ? AIM_RANGE * AIM_RANGE : eye.distanceToSqr(wall.getLocation());
        if (limit <= 0.000001) return null;
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end,
                p.getBoundingBox().expandTowards(delta).inflate(1.0),
                e -> e instanceof ServerPlayer && e != p && e.isPickable() && !e.isSpectator(),
                limit + (wall.getType() == HitResult.Type.MISS ? 0.000001 : 0.0));
        if (hit == null || !(hit.getEntity() instanceof ServerPlayer t)) return null;
        return t;
    }
    /** clicked may be null for a vanilla use-in-air; never trust an interaction packet's entity alone. */
    static boolean bind(ServerPlayer p, ServerPlayer clicked) {
        ServerPlayer t = aim(p);
        if (t == null || (clicked != null && t != clicked) || !BattleScrolls.enemy(p,t)
                || !BattleManager.inCombatArea(t) || t.isSleeping()) {
            BattleScrolls.message(p,"aim_enemy"); return false;
        }
        long now = p.server.overworld().getGameTime();
        if (immunity.getOrDefault(t.getUUID(),Long.MIN_VALUE) > now) {
            BattleScrolls.message(p,"root_immune"); return false;
        }
        if (t.isPassenger()) t.stopRiding();
        roots.put(t.getUUID(),new Root(p.getUUID(), t.level().dimension(), t.position(), now + ScrollTimers.ROOT));
        immunity.put(t.getUUID(),now + ScrollTimers.ROOT + ScrollTimers.IMMUNITY);
        hold(t,t.position());
        vine(t,now);
        BattleScrolls.message(t,"bound_target");
        return true;
    }
    static boolean demon(ServerPlayer p) {
        double r = PvpBattleConfig.DEMON_RADIUS.get();
        double squared = r*r;
        boolean hit = false;
        for (ServerPlayer t : p.server.getPlayerList().getPlayers()) {
            if (!BattleScrolls.enemy(p,t) || !BattleManager.inCombatArea(t) || p.distanceToSqr(t) > squared) continue;
            // Vanilla addEffect merges stronger/longer effects, including hidden lower-tier tails.
            t.setRemainingFireTicks(Math.max(t.getRemainingFireTicks(), ScrollTimers.CURSE));
            t.addEffect(new MobEffectInstance(MobEffects.WITHER, ScrollTimers.CURSE, 0), p);
            t.addEffect(new MobEffectInstance(MobEffects.POISON, ScrollTimers.CURSE, 0), p);
            hit = true;
        }
        if (!hit) BattleScrolls.message(p,"no_in_range");
        return hit;
    }
    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        immunity.values().removeIf(until -> until <= now);
        var it = roots.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            var root = entry.getValue();
            ServerPlayer t = server.getPlayerList().getPlayer(entry.getKey());
            ServerPlayer caster = server.getPlayerList().getPlayer(root.caster());
            if (now >= root.end() || t == null || caster == null || !t.level().dimension().equals(root.world())
                    || !BattleManager.inCombatArea(t) || !BattleScrolls.enemy(caster,t)
                    || !BattleManager.isRoundLive()) { it.remove(); continue; }
            if (t.isPassenger()) t.stopRiding();
            if (t.level().getBlockCollisions(t,t.getBoundingBox().move(root.anchor().subtract(t.position()))).iterator().hasNext()) {
                it.remove(); continue; // Never pin a player into a block placed after the cast.
            }
            hold(t,root.anchor());
            if (now % 4 == 0) vine(t,now);
        }
    }
    private static void hold(ServerPlayer t, Vec3 pos) {
        t.setDeltaMovement(Vec3.ZERO);
        t.fallDistance=0F;
        // No recurring blind teleport: keep turning and attacking; correct real drift only.
        if (t.position().distanceToSqr(pos) > 0.000001)
            t.connection.teleport(pos.x,pos.y,pos.z,t.getYRot(),t.getXRot());
    }
    private static void vine(ServerPlayer t,long tick) {
        ServerLevel w=t.serverLevel();
        double h=Math.max(0.7,t.getBbHeight()), radius=t.getBbWidth()*0.52+0.09, phase=(tick%100)*0.035;
        // count=0 sends the three payload doubles as particle speeds verbatim; one packet for both helices.
        w.sendParticles(VineParticles.VINE.get(),t.getX(),t.getY(),t.getZ(),0,radius,h,phase,1.0);
    }
}
