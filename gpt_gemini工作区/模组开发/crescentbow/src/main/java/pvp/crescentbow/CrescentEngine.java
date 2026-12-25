package pvp.crescentbow;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Server-authoritative rhythm-draw sniper bow engine:
 * - Right-click hold rhythm draw with golden perfect-release window
 * - Left-click Flowing Cloud 3-arrow fan repel shot
 * - Z Lunar Aerial Leap (low-gravity hover + 2x draw speed + locked perfect window)
 * - X Crescent Ricochet Arrow (bounces off blocks with boosted homing)
 * - C Starfall Arrow Rain (multi-wave homing arrow barrage at aimed target zone)
 */
public final class CrescentEngine {
    private static final int HOLD_TIMEOUT_TICKS = 10;

    private static final Map<UUID, PlayerState> STATES = new ConcurrentHashMap<>();
    private static final List<StarfallZone> STARFALLS = new ArrayList<>();
    private static long serverTick = 0;

    private CrescentEngine() {}

    static final class PlayerState {
        boolean drawing;
        int drawTicks;
        int lastPhase;
        boolean perfectCuePlayed;
        long drawExpiresTick;
        long fanReadyTick;
        int fanTotal = 50;
        final long[] skillReadyTick = new long[3];
        final int[] skillTotal = {180, 200, 360};
        long hoverUntilTick;
        int hoverTotal = 30;
        long fallImmuneUntilTick;
        boolean dirty = true;
    }

    static final class StarfallZone {
        final UUID casterId;
        final ResourceKey<Level> dimension;
        final Vec3 center;
        final double radius;
        final int waveInterval;
        final int arrowsPerWave;
        int waveIndex;
        int wavesRemaining;
        long nextWaveTick;

        StarfallZone(UUID casterId, ResourceKey<Level> dim, Vec3 center, double radius,
                     int waves, int waveInterval, int arrowsPerWave, long firstWaveTick) {
            this.casterId = casterId;
            this.dimension = dim;
            this.center = center;
            this.radius = radius;
            this.wavesRemaining = waves;
            this.waveInterval = waveInterval;
            this.arrowsPerWave = arrowsPerWave;
            this.nextWaveTick = firstWaveTick;
        }
    }

    private static Rhythm rhythm() {
        return new Rhythm(Tuning.DRAW_FULL_TICKS.get(), Tuning.DRAW_PERFECT_START.get(),
            Tuning.DRAW_PERFECT_END.get(), Tuning.DRAW_MAX_TICKS.get());
    }

    private static PlayerState stateOf(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new PlayerState());
    }

    static void cancelDraw(ServerPlayer player) {
        PlayerState st = STATES.get(player.getUUID());
        if (st == null || !st.drawing) return;
        st.drawing = false;
        st.drawTicks = 0;
        st.perfectCuePlayed = false;
        syncHud(player, st);
    }

    public static void onDrawPacket(ServerPlayer player, boolean drawing) {
        if (!BattleAccess.canUse(player)) return;
        PlayerState st = stateOf(player);
        if (st.drawing && serverTick > st.drawExpiresTick) cancelDraw(player);
        if (drawing && BowHand.active(player)) {
            if (!st.drawing) {
                st.drawing = true;
                st.drawTicks = 0;
                st.perfectCuePlayed = false;
                player.serverLevel().playSound(null, player.blockPosition(),
                    SoundEvents.CROSSBOW_LOADING_START, SoundSource.PLAYERS, 0.55f, 1.35f);
            }
            st.drawExpiresTick = serverTick + HOLD_TIMEOUT_TICKS;
            st.dirty = true;
        } else if (st.drawing) {
            releaseDrawShot(player, st);
        }
    }

    public static void onFanAttackPacket(ServerPlayer player) {
        if (!BattleAccess.canUse(player) || !BowHand.active(player)) return;
        PlayerState st = stateOf(player);
        if (serverTick < st.fanReadyTick) {
            syncHud(player, st);
            return;
        }
        // Cancel any active draw without firing a draw arrow when panic-repelling.
        if (st.drawing) {
            st.drawing = false;
            st.drawTicks = 0;
            st.perfectCuePlayed = false;
        }

        int cd = Tuning.FAN_COOLDOWN_TICKS.get();
        st.fanTotal = cd;
        st.fanReadyTick = serverTick + cd;
        st.dirty = true;

        int count = Tuning.FAN_COUNT.get();
        double spread = Tuning.FAN_SPREAD_DEG.get();
        double speed = Tuning.FAN_SPEED.get() * BattleAccess.projectileSpeedMultiplier(player);
        Vec3 baseLook = player.getLookAngle().normalize();
        animate(player,12,9,count);

        for (int i = 0; i < count; i++) {
            double offset = count <= 1 ? 0.0 : (i - (count - 1) * 0.5) * spread;
            Vec3 dir = HomingMath.rotateYaw(baseLook, offset);
            spawnArrow(player, CrescentArrowEntity.KIND_FAN, dir,
                Tuning.FAN_DAMAGE.get().floatValue(), speed, Tuning.FAN_GRAVITY.get(),
                Tuning.FAN_HOMING_DEG.get(), Tuning.FAN_HOMING_CONE.get(), Tuning.FAN_HOMING_RANGE.get(),
                Tuning.HOMING_DELAY_TICKS.get(), 45, 0, Tuning.FAN_KNOCKBACK.get());
        }

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.9f, 1.45f);
        syncHud(player, st);
    }

    public static void onSkillPacket(ServerPlayer player, byte slot, byte moveForward, byte moveStrafe) {
        if (!BattleAccess.canUse(player) || !BowHand.active(player)) return;
        if (slot < 1 || slot > 3) return;
        PlayerState st = stateOf(player);
        int idx = slot - 1;
        if (serverTick < st.skillReadyTick[idx]) {
            syncHud(player, st);
            return;
        }
        switch (slot) {
            case 1 -> castLeap(player, st, Integer.compare(moveForward, 0), Integer.compare(moveStrafe, 0));
            case 2 -> castRicochet(player, st);
            case 3 -> castStarfall(player, st);
            default -> {}
        }
    }

    private static void releaseDrawShot(ServerPlayer player, PlayerState st) {
        int ticks = st.drawTicks;
        st.drawing = false;
        st.drawTicks = 0;
        st.perfectCuePlayed = false;
        st.dirty = true;

        if (!BattleAccess.canUse(player) || !BowHand.active(player)) {
            syncHud(player, st);
            return;
        }

        boolean hovering = serverTick < st.hoverUntilTick;
        Rhythm timing = rhythm();
        int fullTicks = timing.full();
        boolean isPerfect = timing.phase(ticks, hovering) == 3;
        boolean isFull = ticks >= fullTicks;

        double speedMult = BattleAccess.projectileSpeedMultiplier(player);
        Vec3 look = player.getLookAngle().normalize();
        ServerLevel level = player.serverLevel();

        animate(player,14,8,isPerfect?3:isFull?2:1);
        if (isPerfect) {
            spawnArrow(player, CrescentArrowEntity.KIND_PERFECT, look,
                Tuning.PERFECT_DAMAGE.get().floatValue(),
                Tuning.PERFECT_SPEED.get() * speedMult,
                Tuning.PERFECT_GRAVITY.get(),
                Tuning.PERFECT_HOMING_DEG.get(),
                Tuning.PERFECT_HOMING_CONE.get(),
                Tuning.PERFECT_HOMING_RANGE.get(),
                Tuning.HOMING_DELAY_TICKS.get(), 80,
                Tuning.PERFECT_SHIELD_DISABLE_TICKS.get(), 0.35);

            Vec3 muzzle = muzzlePos(player);
            CrescentNet.burst(level,muzzle,look,9);
            level.sendParticles(ParticleTypes.END_ROD, muzzle.x, muzzle.y, muzzle.z, 10, 0.15, 0.15, 0.15, 0.12);
            level.playSound(null, player.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0f, 0.82f);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.55f);
        } else if (isFull) {
            spawnArrow(player, CrescentArrowEntity.KIND_FULL, look,
                Tuning.FULL_DAMAGE.get().floatValue(),
                Tuning.FULL_SPEED.get() * speedMult,
                Tuning.FULL_GRAVITY.get(),
                Tuning.FULL_HOMING_DEG.get(),
                Tuning.FULL_HOMING_CONE.get(),
                Tuning.FULL_HOMING_RANGE.get(),
                Tuning.HOMING_DELAY_TICKS.get(), 70, 0, 0.15);

            level.playSound(null, player.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.95f, 1.05f);
        } else {
            spawnArrow(player, CrescentArrowEntity.KIND_QUICK, look,
                Tuning.QUICK_DAMAGE.get().floatValue(),
                Tuning.QUICK_SPEED.get() * speedMult,
                Tuning.QUICK_GRAVITY.get(),
                Tuning.QUICK_HOMING_DEG.get(),
                Tuning.QUICK_HOMING_CONE.get(),
                Tuning.QUICK_HOMING_RANGE.get(),
                Tuning.HOMING_DELAY_TICKS.get(), 55, 0, 0.0);

            level.playSound(null, player.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.8f, 1.35f);
        }
        syncHud(player, st);
    }

    private static void castLeap(ServerPlayer player, PlayerState st, int moveForward, int moveStrafe) {
        int cd = Tuning.LEAP_COOLDOWN_TICKS.get();
        int hoverDur = Tuning.LEAP_HOVER_TICKS.get();
        st.skillTotal[0] = cd;
        st.skillReadyTick[0] = serverTick + cd;
        st.hoverTotal = hoverDur;
        st.hoverUntilTick = serverTick + hoverDur;
        st.fallImmuneUntilTick = serverTick + Tuning.LEAP_FALL_IMMUNE_TICKS.get();
        st.dirty = true;

        Vec3 vel = HomingMath.computeLeapVelocity(player.getLookAngle(), moveForward, moveStrafe,
            Tuning.LEAP_IMPULSE.get(), Tuning.LEAP_LIFT.get());
        player.setDeltaMovement(vel);
        player.hurtMarked = true;
        player.fallDistance = 0.0f;

        ServerLevel level = player.serverLevel();
        CrescentNet.nearby(level, player, new CrescentNet.Fx(1, player.getId(), player.position(), vel, 1, hoverDur, 0));
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.15, player.getZ(), 8, 0.35, 0.12, 0.35, 0.08);
        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.85f, 1.55f);
        syncHud(player, st);
    }

    private static void castRicochet(ServerPlayer player, PlayerState st) {
        int cd = Tuning.RICOCHET_COOLDOWN_TICKS.get();
        st.skillTotal[1] = cd;
        st.skillReadyTick[1] = serverTick + cd;
        st.dirty = true;

        double speed = Tuning.RICOCHET_SPEED.get() * BattleAccess.projectileSpeedMultiplier(player);
        CrescentArrowEntity arrow = spawnArrow(player, CrescentArrowEntity.KIND_RICOCHET,
            player.getLookAngle().normalize(),
            Tuning.RICOCHET_DAMAGE.get().floatValue(), speed, Tuning.RICOCHET_GRAVITY.get(),
            Tuning.RICOCHET_HOMING_DEG.get(), Tuning.RICOCHET_HOMING_CONE.get(), Tuning.RICOCHET_HOMING_RANGE.get(),
            Tuning.HOMING_DELAY_TICKS.get(), 85, 0, 0.2);

        animate(player,13,12,0);
        arrow.configureRicochet(
            Tuning.RICOCHET_MAX_BOUNCES.get(),
            Tuning.RICOCHET_BOUNCE_DAMAGE_BONUS.get().floatValue(),
            Tuning.RICOCHET_BOUNCE_HOMING_DEG.get(),
            Tuning.RICOCHET_BOUNCE_HOMING_CONE.get());

        ServerLevel level = player.serverLevel();
        Vec3 muzzle = muzzlePos(player);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, muzzle.x, muzzle.y, muzzle.z, 10, 0.15, 0.15, 0.15, 0.12);
        level.playSound(null, player.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.95f, 0.9f);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85f, 1.7f);
        syncHud(player, st);
    }

    private static void castStarfall(ServerPlayer player, PlayerState st) {
        Vec3 target = resolveStarfallTarget(player, Tuning.STARFALL_CAST_RANGE.get());
        if (target == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!BattleAccess.insideWorldBorder(level, target)) {
            return;
        }

        int cd = Tuning.STARFALL_COOLDOWN_TICKS.get();
        st.skillTotal[2] = cd;
        st.skillReadyTick[2] = serverTick + cd;
        st.dirty = true;

        double radius = Tuning.STARFALL_RADIUS.get();
        int warn = Tuning.STARFALL_WARNING_TICKS.get();
        STARFALLS.removeIf(z -> z.casterId.equals(player.getUUID()));
        CrescentNet.nearby(level,player,new CrescentNet.Fx(11,player.getId(),target,Vec3.ZERO,
            (float)radius, Math.max(1,warn),0));
        STARFALLS.add(new StarfallZone(
            player.getUUID(), level.dimension(), target, radius,
            Tuning.STARFALL_WAVES.get(), Tuning.STARFALL_WAVE_INTERVAL.get(),
            Tuning.STARFALL_ARROWS_PER_WAVE.get(), serverTick + warn));

        CrescentNet.nearby(level, player, new CrescentNet.Fx(6, player.getId(), target, Vec3.ZERO,
            (float) radius, warn + 5, 0));
        level.playSound(null, target.x, target.y, target.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.55f);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.25f);
        syncHud(player, st);
    }

    private static Vec3 resolveStarfallTarget(ServerPlayer player, double maxRange) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(maxRange));

        BlockHitResult blockHit = level.clip(new ClipContext(
            eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double maxDist = blockHit.getType() == HitResult.Type.MISS ? maxRange : eye.distanceTo(blockHit.getLocation());

        AABB search = new AABB(eye, eye.add(look.scale(maxDist))).inflate(1.8);
        LivingEntity bestEntity = null;
        double bestDist = maxDist;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, search, cand -> BattleAccess.validTarget(player, cand))) {
            var clip = e.getBoundingBox().inflate(0.6).clip(eye, eye.add(look.scale(maxDist)));
            if (clip.isPresent()) {
                double d = eye.distanceTo(clip.get());
                if (d < bestDist) {
                    bestDist = d;
                    bestEntity = e;
                }
            }
        }
        if (bestEntity != null) {
            return bestEntity.position();
        }
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            return blockHit.getLocation();
        }
        return null;
    }

    private static CrescentArrowEntity spawnArrow(ServerPlayer player, byte kind, Vec3 dir,
                                                  float damage, double speed, double gravity,
                                                  double turnDeg, double coneDeg, double range,
                                                  int delayTicks, int lifeTicks, int shieldDisable, double knockback) {
        ServerLevel level = player.serverLevel();
        CrescentArrowEntity arrow = new CrescentArrowEntity(level, player, kind);
        arrow.configure(damage, gravity, turnDeg, coneDeg, range, delayTicks, lifeTicks, shieldDisable, knockback);

        Vec3 norm = dir.normalize();
        Vec3 spawn = muzzlePos(player);
        arrow.setPos(spawn.x, spawn.y, spawn.z);
        arrow.shoot(norm.x, norm.y, norm.z, (float) speed, 0.0f);
        level.addFreshEntity(arrow);
        return arrow;
    }

    private static Vec3 muzzlePos(ServerPlayer player) {
        Vec3 look = player.getLookAngle().normalize();
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() > 1.0e-5 ? right.normalize().scale(0.16) : Vec3.ZERO;
        return player.getEyePosition().add(look.scale(0.55)).add(right).add(0.0, -0.08, 0.0);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        serverTick++;
        MinecraftServer server = event.getServer();

        Rhythm timing = rhythm();
        int perfStart = timing.start();
        int perfEnd = timing.end();
        int maxDraw = timing.max();
        int fullTicks = timing.full();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerState st = STATES.get(player.getUUID());
            if (st == null) {
                if (BowHand.active(player)) {
                    st = stateOf(player);
                    syncHud(player, st);
                }
                continue;
            }

            boolean holdingBow = BowHand.active(player);
            boolean hovering = serverTick < st.hoverUntilTick;

            if (hovering && holdingBow && !player.onGround()) {
                Vec3 vel = player.getDeltaMovement();
                if (vel.y < -0.06) {
                    player.setDeltaMovement(vel.x, Math.max(-0.06, vel.y * 0.45), vel.z);
                    player.hurtMarked = true;
                }
                player.fallDistance = 0.0f;
            }

            if (st.drawing) {
                if (!holdingBow || serverTick > st.drawExpiresTick) {
                    cancelDraw(player);
                } else {
                    int step = hovering ? 2 : 1;
                    st.drawTicks = Math.min(maxDraw, st.drawTicks + step);
                    if (hovering && st.drawTicks >= fullTicks) {
                        st.drawTicks = Math.min(perfEnd, Math.max(perfStart, st.drawTicks));
                    }
                    if (!hovering && serverTick % 5 == 0) {
                        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 8, 0, true, false, false));
                    }
                    if (!st.perfectCuePlayed && st.drawTicks >= perfStart) {
                        st.perfectCuePlayed = true;
                        player.serverLevel().playSound(null, player.blockPosition(),
                            SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.65f, 1.65f);
                    }
                    st.dirty = true;
                }
            }

            boolean edge = serverTick == st.fanReadyTick
                || serverTick == st.hoverUntilTick
                || serverTick == st.skillReadyTick[0]
                || serverTick == st.skillReadyTick[1]
                || serverTick == st.skillReadyTick[2];
            boolean periodic = serverTick % 20 == 0 && (
                serverTick < st.fanReadyTick
                || serverTick < st.hoverUntilTick
                || serverTick < st.skillReadyTick[0]
                || serverTick < st.skillReadyTick[1]
                || serverTick < st.skillReadyTick[2]
            );
            if (holdingBow && (st.dirty || edge || periodic)) {
                syncHud(player, st);
                st.dirty = false;
            }
        }

        tickStarfallZones(server);
    }

    private static void tickStarfallZones(MinecraftServer server) {
        if (STARFALLS.isEmpty()) return;
        Iterator<StarfallZone> it = STARFALLS.iterator();
        while (it.hasNext()) {
            StarfallZone zone = it.next();
            ServerLevel level = server.getLevel(zone.dimension);
            ServerPlayer caster = server.getPlayerList().getPlayer(zone.casterId);
            if (level == null || caster == null || !BattleAccess.canUse(caster) || caster.level() != level) {
                it.remove();
                continue;
            }
            if (serverTick < zone.nextWaveTick) {
                continue;
            }

            int stage = zone.wavesRemaining == 1 ? 5 : Math.min(4, ++zone.waveIndex);
            CrescentNet.nearby(level, caster, new CrescentNet.Fx(6, caster.getId(), zone.center, Vec3.ZERO,
                (float) zone.radius, stage == 5 ? 9 : zone.waveInterval + 2, 0));
            CrescentNet.nearby(level, caster, new CrescentNet.Fx(7, caster.getId(), zone.center, Vec3.ZERO,
                (float) zone.radius, stage==5 ? 15 : zone.waveInterval, stage));
            RandomSource rng = level.random;
            double speed = Tuning.STARFALL_ARROW_SPEED.get() * BattleAccess.projectileSpeedMultiplier(caster);
            float dmg = Tuning.STARFALL_ARROW_DAMAGE.get().floatValue();
            double turn = Tuning.STARFALL_HOMING_DEG.get();
            double cone = Tuning.STARFALL_HOMING_CONE.get();

            for (int i = 0; i < zone.arrowsPerWave; i++) {
                double ang = rng.nextDouble() * Math.PI * 2.0;
                double rad = Math.sqrt(rng.nextDouble()) * zone.radius;
                double tx = zone.center.x + Math.cos(ang) * rad;
                double tz = zone.center.z + Math.sin(ang) * rad;
                double ty = zone.center.y;

                double sx = tx + (rng.nextDouble() - 0.5) * 3.2;
                double sz = tz + (rng.nextDouble() - 0.5) * 3.2;
                double sy = ty + 14.0 + rng.nextDouble() * 4.0;

                Vec3 spawn = new Vec3(sx, sy, sz);
                Vec3 dir = new Vec3(tx - sx, ty - sy, tz - sz).normalize();

                CrescentArrowEntity arrow = new CrescentArrowEntity(level, caster, CrescentArrowEntity.KIND_STARFALL);
                arrow.configure(dmg, 0.008, turn, cone, 24.0, 0, 50, 0, 0.0);
                arrow.setPos(spawn.x, spawn.y, spawn.z);
                arrow.shoot(dir.x, dir.y, dir.z, (float) speed, 0.0f);
                level.addFreshEntity(arrow);
            }

            level.playSound(null, zone.center.x, zone.center.y + 4.0, zone.center.z,
                SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.85f, 1.35f);

            zone.wavesRemaining--;
            if (zone.wavesRemaining <= 0) {
                it.remove();
            } else {
                zone.nextWaveTick = serverTick + zone.waveInterval;
            }
        }
    }

    // Accepted shots only. The action packet carries no gameplay authority.
    private static void animate(ServerPlayer player,int kind,int ticks,int stage){
        CrescentNet.NET.send(net.minecraftforge.network.PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
            new CrescentNet.Fx(kind,player.getId(),muzzlePos(player),player.getLookAngle(),1,ticks,stage));
    }

    private static void syncHud(ServerPlayer player, PlayerState st) {
        Rhythm timing = rhythm();
        int phase = st.drawing ? timing.phase(st.drawTicks, serverTick < st.hoverUntilTick) : 0;
        if (phase != st.lastPhase || (phase != 0 && serverTick % 3 == 0)) {
            st.lastPhase = phase;
            CrescentNet.NET.send(net.minecraftforge.network.PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new CrescentNet.Fx(0, player.getId(), player.position(), Vec3.ZERO,
                    Math.min(1f, (float) st.drawTicks / timing.start()), 12, phase));
        }
        CrescentNet.sendHud(player, new CrescentNet.S2CHudPacket(
            st.drawing ? st.drawTicks : 0,
            timing.max(),
            timing.start(),
            timing.end(),
            st.drawing, phase,
            (int) Math.max(0, st.hoverUntilTick - serverTick), st.hoverTotal,
            (int) Math.max(0, st.fanReadyTick - serverTick), st.fanTotal,
            (int) Math.max(0, st.skillReadyTick[0] - serverTick), st.skillTotal[0],
            (int) Math.max(0, st.skillReadyTick[1] - serverTick), st.skillTotal[1],
            (int) Math.max(0, st.skillReadyTick[2] - serverTick), st.skillTotal[2]
        ));
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerState st = STATES.get(player.getUUID());
            if (st != null && serverTick <= st.fallImmuneUntilTick) {
                event.setDamageMultiplier(0.0f);
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancelActive(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        cancelActive(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        cancelActive(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStop(ServerStoppingEvent event) {
        STATES.clear();
        STARFALLS.clear();
        serverTick = 0;
    }

    private static void cancelActive(UUID id) {
        PlayerState st = STATES.get(id);
        if (st != null) {
            st.drawing = false;
            st.drawTicks = 0;
            st.perfectCuePlayed = false;
            st.hoverUntilTick = 0;
            st.fallImmuneUntilTick = 0;
            st.dirty = true;
        }
        STARFALLS.removeIf(z -> z.casterId.equals(id));
    }
}
