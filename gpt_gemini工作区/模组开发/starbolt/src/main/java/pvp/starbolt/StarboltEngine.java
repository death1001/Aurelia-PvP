package pvp.starbolt;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Server-authoritative magazine, cooldown, soft-homing firing, and skill engine. */
public final class StarboltEngine {
    private static final int HOLD_TIMEOUT_TICKS = 10;

    private static final Map<UUID, PlayerState> STATES = new ConcurrentHashMap<>();
    private static final List<TetherField> FIELDS = new ArrayList<>();
    private static long serverTick = 0;

    private StarboltEngine() {}

    static final class PlayerState {
        int ammo;
        int rechargeDelay;
        int rechargeProgress;
        boolean holding;
        long holdExpiresTick;
        long nextLightShotTick;
        long heavyReadyTick;
        int heavyTotal = 50;
        final long[] skillReadyTick = new long[3];
        final int[] skillTotal = {160, 220, 320};
        long overdriveUntilTick;
        int overdriveTotal = 90;
        long fallImmuneUntilTick;
        boolean dirty = true;

        PlayerState() {
            this.ammo = Tuning.MAX_AMMO.get();
        }
    }

    static final class TetherField {
        final UUID casterId;
        final ResourceKey<Level> dimension;
        final Vec3 center;
        final double radius;
        final double pullStrength;
        long expiresTick;

        TetherField(UUID casterId, ResourceKey<Level> dim, Vec3 center, double radius, double pull, long expiresTick) {
            this.casterId = casterId;
            this.dimension = dim;
            this.center = center;
            this.radius = radius;
            this.pullStrength = pull;
            this.expiresTick = expiresTick;
        }
    }

    private static PlayerState stateOf(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new PlayerState());
    }

    public static void onHoldPacket(ServerPlayer player, boolean holding) {
        if (!BattleAccess.canUse(player)) return;
        PlayerState st = stateOf(player);
        if (holding && CrossbowHand.active(player)) {
            st.holding = true;
            st.holdExpiresTick = serverTick + HOLD_TIMEOUT_TICKS;
            tryFireLight(player, st);
        } else {
            st.holding = false;
        }
    }

    public static boolean tryFireHeavy(ServerPlayer player) {
        if (!BattleAccess.canUse(player) || !CrossbowHand.active(player)) return false;
        PlayerState st = stateOf(player);
        int cost = Tuning.HEAVY_AMMO_COST.get();
        if (serverTick < st.heavyReadyTick || st.ammo < cost) {
            return false;
        }

        st.ammo -= cost;
        st.rechargeDelay = Tuning.RECHARGE_DELAY_TICKS.get();
        st.rechargeProgress = 0;
        int cd = Tuning.HEAVY_COOLDOWN_TICKS.get();
        st.heavyTotal = cd;
        st.heavyReadyTick = serverTick + cd;
        st.dirty = true;

        boolean overdrive = serverTick < st.overdriveUntilTick;
        double speed = Tuning.HEAVY_SPEED.get() * BattleAccess.projectileSpeedMultiplier(player);
        double turn = overdrive ? Math.max(Tuning.HEAVY_HOMING_DEG.get(), Tuning.LIGHT_HOMING_DEG.get() * 0.75)
            : Tuning.HEAVY_HOMING_DEG.get();

        spawnBolt(player, StarboltArrowEntity.KIND_HEAVY, overdrive,
            Tuning.HEAVY_DAMAGE.get().floatValue(), speed, Tuning.HEAVY_GRAVITY.get(),
            turn, Tuning.HEAVY_HOMING_CONE.get(), Tuning.LIGHT_HOMING_RANGE.get() + 12.0,
            Tuning.HOMING_DELAY_TICKS.get(), 65, Tuning.HEAVY_SHIELD_DISABLE_TICKS.get());

        ServerLevel level = player.serverLevel();
        Vec3 muzzle = muzzlePos(player);
        Vec3 look = player.getLookAngle();
        StarboltNet.broadcastVfx(level, StarboltNet.VFX_MUZZLE_HEAVY,
            muzzle.x, muzzle.y, muzzle.z, look.x, look.y, look.z, 1.0f, 8, player.getId(), -1);
        level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0f, 0.78f);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.45f);
        syncHud(player, st);
        return true;
    }

    private static boolean tryFireLight(ServerPlayer player, PlayerState st) {
        if (!BattleAccess.canUse(player) || !CrossbowHand.active(player)) return false;
        if (serverTick < st.nextLightShotTick || st.ammo <= 0) return false;

        st.ammo--;
        st.rechargeDelay = Tuning.RECHARGE_DELAY_TICKS.get();
        st.rechargeProgress = 0;
        st.nextLightShotTick = serverTick + Tuning.LIGHT_FIRE_INTERVAL.get();
        st.dirty = true;

        boolean overdrive = serverTick < st.overdriveUntilTick;
        double speed = Tuning.LIGHT_SPEED.get() * BattleAccess.projectileSpeedMultiplier(player);
        double turn = overdrive ? Tuning.OVERDRIVE_HOMING_DEG.get() : Tuning.LIGHT_HOMING_DEG.get();

        spawnBolt(player, StarboltArrowEntity.KIND_LIGHT, overdrive,
            Tuning.LIGHT_DAMAGE.get().floatValue(), speed, Tuning.LIGHT_GRAVITY.get(),
            turn, Tuning.LIGHT_HOMING_CONE.get(), Tuning.LIGHT_HOMING_RANGE.get(),
            Tuning.HOMING_DELAY_TICKS.get(), 55, 0);

        ServerLevel level = player.serverLevel();
        Vec3 muzzle = muzzlePos(player);
        Vec3 look = player.getLookAngle();
        StarboltNet.broadcastVfx(level, StarboltNet.VFX_MUZZLE_LIGHT,
            muzzle.x, muzzle.y, muzzle.z, look.x, look.y, look.z, 0.7f, 6, player.getId(), -1);
        level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.75f, 1.35f);
        syncHud(player, st);
        return true;
    }

    public static void onSkillPacket(ServerPlayer player, byte slot, byte moveForward, byte moveStrafe) {
        if (!BattleAccess.canUse(player) || !CrossbowHand.active(player)) return;
        if (slot < 1 || slot > 3) return;
        PlayerState st = stateOf(player);
        int idx = slot - 1;
        if (serverTick < st.skillReadyTick[idx]) {
            syncHud(player, st);
            return;
        }
        switch (slot) {
            case 1 -> castSlide(player, st, Integer.compare(moveForward, 0), Integer.compare(moveStrafe, 0));
            case 2 -> castTether(player, st);
            case 3 -> castOverdrive(player, st);
            default -> {}
        }
    }

    private static void castSlide(ServerPlayer player, PlayerState st, int moveForward, int moveStrafe) {
        int cd = Tuning.SLIDE_COOLDOWN_TICKS.get();
        st.skillTotal[0] = cd;
        st.skillReadyTick[0] = serverTick + cd;
        st.ammo = Math.min(Tuning.MAX_AMMO.get(), st.ammo + Tuning.SLIDE_AMMO_RESTORE.get());
        st.fallImmuneUntilTick = serverTick + 25;
        st.dirty = true;

        Vec3 start = player.position();
        Vec3 vel = HomingMath.computeSlideVelocity(player.getLookAngle(), moveForward, moveStrafe,
            Tuning.SLIDE_IMPULSE.get(), player.onGround() ? 0.30 : 0.18);
        player.setDeltaMovement(vel);
        player.hurtMarked = true;
        player.fallDistance = 0f;

        ServerLevel level = player.serverLevel();
        StarboltNet.broadcastVfx(level, StarboltNet.VFX_SKILL_SLIDE,
            start.x, start.y, start.z, vel.x, vel.y, vel.z, 1.4f, 16, player.getId(), -1);
        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.85f, 1.45f);
        syncHud(player, st);
    }

    private static void castTether(ServerPlayer player, PlayerState st) {
        int cd = Tuning.TETHER_COOLDOWN_TICKS.get();
        st.skillTotal[1] = cd;
        st.skillReadyTick[1] = serverTick + cd;
        st.dirty = true;

        boolean overdrive = serverTick < st.overdriveUntilTick;
        double speed = Tuning.TETHER_SPEED.get() * BattleAccess.projectileSpeedMultiplier(player);
        spawnBolt(player, StarboltArrowEntity.KIND_TETHER, overdrive,
            Tuning.TETHER_DIRECT_DAMAGE.get().floatValue(), speed, 0.010,
            Tuning.LIGHT_HOMING_DEG.get(), Tuning.LIGHT_HOMING_CONE.get(), Tuning.LIGHT_HOMING_RANGE.get(),
            Tuning.HOMING_DELAY_TICKS.get(), 65, 0);

        ServerLevel level = player.serverLevel();
        Vec3 muzzle = muzzlePos(player);
        Vec3 look = player.getLookAngle();
        StarboltNet.broadcastVfx(level, StarboltNet.VFX_MUZZLE_HEAVY,
            muzzle.x, muzzle.y, muzzle.z, look.x, look.y, look.z, 1.15f, 10, player.getId(), -1);
        level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.95f, 0.95f);
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.65f, 1.6f);
        syncHud(player, st);
    }

    private static void castOverdrive(ServerPlayer player, PlayerState st) {
        int cd = Tuning.OVERDRIVE_COOLDOWN_TICKS.get();
        int dur = Tuning.OVERDRIVE_DURATION_TICKS.get();
        st.skillTotal[2] = cd;
        st.skillReadyTick[2] = serverTick + cd;
        st.overdriveTotal = dur;
        st.overdriveUntilTick = serverTick + dur;
        st.ammo = Math.min(Tuning.MAX_AMMO.get(), st.ammo + Tuning.OVERDRIVE_AMMO_RESTORE.get());
        st.dirty = true;

        ServerLevel level = player.serverLevel();
        StarboltNet.broadcastVfx(level, StarboltNet.VFX_SKILL_OVERDRIVE,
            player.getX(), player.getY(), player.getZ(), 0, 0, 0, 1.8f, dur, player.getId(), -1);
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9f, 1.4f);
        syncHud(player, st);
    }

    public static void spawnTetherField(ServerLevel level, ServerPlayer caster, Vec3 center) {
        double radius = Tuning.TETHER_RADIUS.get();
        int dur = Tuning.TETHER_DURATION_TICKS.get();
        // Keep at most one active tether field per caster.
        FIELDS.removeIf(f -> f.casterId.equals(caster.getUUID()));
        FIELDS.add(new TetherField(caster.getUUID(), level.dimension(), center, radius,
            Tuning.TETHER_PULL_STRENGTH.get(), serverTick + dur));
        StarboltNet.broadcastVfx(level, StarboltNet.VFX_SKILL_TETHER,
            center.x, center.y, center.z, 0, 0, 0, (float) radius, dur, caster.getId(), -1);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.9f, 1.3f);
    }

    private static void spawnBolt(ServerPlayer player, byte kind, boolean overdrive,
                                  float damage, double speed, double gravity,
                                  double turnDeg, double coneDeg, double range,
                                  int delayTicks, int lifeTicks, int shieldDisable) {
        ServerLevel level = player.serverLevel();
        StarboltArrowEntity bolt = new StarboltArrowEntity(level, player, kind, overdrive);
        bolt.configure(damage, gravity, turnDeg, coneDeg, range, delayTicks, lifeTicks, shieldDisable);

        Vec3 look = player.getLookAngle().normalize();
        Vec3 spawn = muzzlePos(player);
        bolt.setPos(spawn.x, spawn.y, spawn.z);
        bolt.shoot(look.x, look.y, look.z, (float) speed, 0.0f);
        level.addFreshEntity(bolt);
    }

    private static Vec3 muzzlePos(ServerPlayer player) {
        Vec3 look = player.getLookAngle().normalize();
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() > 1.0e-5) {
            right = right.normalize().scale(0.18);
        } else {
            right = Vec3.ZERO;
        }
        return player.getEyePosition().add(look.scale(0.55)).add(right).add(0.0, -0.10, 0.0);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        serverTick++;
        var server = event.getServer();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerState st = STATES.get(player.getUUID());
            if (st == null) {
                if (CrossbowHand.active(player)) {
                    st = stateOf(player);
                    syncHud(player, st);
                }
                continue;
            }

            boolean holdingWeapon = CrossbowHand.active(player);
            if (!holdingWeapon || serverTick > st.holdExpiresTick) {
                st.holding = false;
            }
            if (st.holding && holdingWeapon) {
                tryFireLight(player, st);
            }

            int maxAmmo = Tuning.MAX_AMMO.get();
            if (st.ammo < maxAmmo) {
                if (st.rechargeDelay > 0) {
                    st.rechargeDelay--;
                } else {
                    int req = serverTick < st.overdriveUntilTick
                        ? Tuning.OVERDRIVE_RECHARGE_TICKS.get()
                        : Tuning.RECHARGE_TICKS.get();
                    st.rechargeProgress++;
                    if (st.rechargeProgress >= req) {
                        st.rechargeProgress = 0;
                        st.ammo++;
                        st.dirty = true;
                    }
                }
            } else {
                st.rechargeProgress = 0;
            }

            boolean edge = serverTick == st.heavyReadyTick
                || serverTick == st.overdriveUntilTick
                || serverTick == st.skillReadyTick[0]
                || serverTick == st.skillReadyTick[1]
                || serverTick == st.skillReadyTick[2];
            boolean periodicCalibration = serverTick % 20 == 0 && (
                st.ammo < maxAmmo
                || serverTick < st.heavyReadyTick
                || serverTick < st.overdriveUntilTick
                || serverTick < st.skillReadyTick[0]
                || serverTick < st.skillReadyTick[1]
                || serverTick < st.skillReadyTick[2]
            );
            if (holdingWeapon && (st.dirty || edge || periodicCalibration)) {
                syncHud(player, st);
                st.dirty = false;
            }
        }

        tickTetherFields(server);
    }

    private static void tickTetherFields(net.minecraft.server.MinecraftServer server) {
        if (FIELDS.isEmpty()) return;
        Iterator<TetherField> it = FIELDS.iterator();
        while (it.hasNext()) {
            TetherField field = it.next();
            if (serverTick >= field.expiresTick) {
                it.remove();
                continue;
            }
            if (serverTick % 5 != 0) continue;
            ServerLevel level = server.getLevel(field.dimension);
            ServerPlayer caster = server.getPlayerList().getPlayer(field.casterId);
            if (level == null || caster == null || !BattleAccess.canUse(caster) || caster.level() != level) {
                it.remove();
                continue;
            }
            double r = field.radius;
            AABB box = new AABB(field.center, field.center).inflate(r);
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, box, e -> BattleAccess.validTarget(caster, e))) {
                Vec3 toCenter = field.center.subtract(foe.position());
                double dist = toCenter.length();
                if (dist > r) continue;
                foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 18, 1, false, true, true), caster);
                if (dist > 0.85) {
                    Vec3 pull = toCenter.scale(field.pullStrength / dist);
                    Vec3 cur = foe.getDeltaMovement();
                    double nextY = cur.y > 0.15 ? cur.y * 0.55 : cur.y;
                    foe.setDeltaMovement(cur.x + pull.x, nextY, cur.z + pull.z);
                    foe.hurtMarked = true;
                }
            }
        }
    }

    private static void syncHud(ServerPlayer player, PlayerState st) {
        int maxAmmo = Tuning.MAX_AMMO.get();
        int rechargeTotal = serverTick < st.overdriveUntilTick
            ? Tuning.OVERDRIVE_RECHARGE_TICKS.get()
            : Tuning.RECHARGE_TICKS.get();
        int rechargeRem = st.ammo >= maxAmmo ? 0 : Math.max(0, rechargeTotal - st.rechargeProgress);
        StarboltNet.sendHud(player, new StarboltNet.S2CHudPacket(
            st.ammo, maxAmmo, rechargeRem, rechargeTotal,
            (int) Math.max(0, st.heavyReadyTick - serverTick), st.heavyTotal,
            (int) Math.max(0, st.skillReadyTick[0] - serverTick), st.skillTotal[0],
            (int) Math.max(0, st.skillReadyTick[1] - serverTick), st.skillTotal[1],
            (int) Math.max(0, st.skillReadyTick[2] - serverTick), st.skillTotal[2],
            (int) Math.max(0, st.overdriveUntilTick - serverTick), st.overdriveTotal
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
        FIELDS.clear();
        serverTick = 0;
    }

    private static void cancelActive(UUID id) {
        PlayerState st = STATES.get(id);
        if (st != null) {
            st.holding = false;
            st.overdriveUntilTick = 0;
        }
        FIELDS.removeIf(f -> f.casterId.equals(id));
    }

    /** Exposed for GameTests to inspect authoritative state cleanly. */
    public static int ammoOf(ServerPlayer player) {
        return stateOf(player).ammo;
    }

    public static boolean isOverdrive(ServerPlayer player) {
        PlayerState st = STATES.get(player.getUUID());
        return st != null && serverTick < st.overdriveUntilTick;
    }

    public static int activeFieldCount() {
        return FIELDS.size();
    }
}
