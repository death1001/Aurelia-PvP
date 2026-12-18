package pvp.starbolt;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * High-velocity soft-homing energy bolt extending AbstractArrow so it naturally integrates with
 * Aurelia's #pvp_skills:bows scaling and the Archer "Distance Lock" signature passive.
 */
public final class StarboltArrowEntity extends AbstractArrow {
    public static final byte KIND_LIGHT = 0;
    public static final byte KIND_HEAVY = 1;
    public static final byte KIND_TETHER = 2;

    private static final EntityDataAccessor<Byte> DATA_KIND =
        SynchedEntityData.defineId(StarboltArrowEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_OVERDRIVE =
        SynchedEntityData.defineId(StarboltArrowEntity.class, EntityDataSerializers.BOOLEAN);

    private float fixedDamage = 5.0f;
    private double customGravity = 0.012;
    private double homingTurnDeg = 3.2;
    private double homingConeDeg = 15.0;
    private double homingRange = 24.0;
    private int homingDelayTicks = 2;
    private int maxLifeTicks = 55;
    private int shieldDisableTicks = 0;
    private boolean exploded = false;

    public StarboltArrowEntity(EntityType<? extends StarboltArrowEntity> type, Level level) {
        super(type, level);
        this.pickup = Pickup.DISALLOWED;
        this.setNoGravity(true);
    }

    public StarboltArrowEntity(Level level, ServerPlayer owner, byte kind, boolean overdrive) {
        super(StarboltMod.STARBOLT_ARROW.get(), owner, level);
        this.pickup = Pickup.DISALLOWED;
        this.setNoGravity(true);
        this.entityData.set(DATA_KIND, kind);
        this.entityData.set(DATA_OVERDRIVE, overdrive);
    }

    public void configure(float damage, double gravity, double turnDeg, double coneDeg, double range,
                          int delayTicks, int lifeTicks, int shieldDisable) {
        this.fixedDamage = damage;
        this.customGravity = gravity;
        this.homingTurnDeg = turnDeg;
        this.homingConeDeg = coneDeg;
        this.homingRange = range;
        this.homingDelayTicks = delayTicks;
        this.maxLifeTicks = lifeTicks;
        this.shieldDisableTicks = shieldDisable;
        this.setBaseDamage(damage);
    }

    public byte getKind() {
        return this.entityData.get(DATA_KIND);
    }

    public boolean isOverdrive() {
        return this.entityData.get(DATA_OVERDRIVE);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_KIND, KIND_LIGHT);
        this.entityData.define(DATA_OVERDRIVE, false);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    protected ItemStack getPickupItem() {
        return ItemStack.EMPTY;
    }

    @Override
    protected float getWaterInertia() {
        return 0.96f;
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide()) {
            if (this.tickCount > this.maxLifeTicks || !BattleAccess.insideWorldBorder((ServerLevel) this.level(), this.position())) {
                this.discard();
                return;
            }
            applySoftHoming();
            Vec3 vel = this.getDeltaMovement();
            if (this.customGravity > 0.0) {
                this.setDeltaMovement(vel.x, vel.y - this.customGravity, vel.z);
            }
        }
        super.tick();
        if (!this.level().isClientSide() && this.inGround) {
            this.discard();
        }
    }

    private void applySoftHoming() {
        if (!HomingMath.shouldGuide(this.tickCount, this.homingDelayTicks)) {
            return;
        }
        if (this.homingTurnDeg <= 0.0 || this.homingConeDeg <= 0.0 || this.homingRange <= 0.0) {
            return;
        }
        Entity owner = this.getOwner();
        if (!(owner instanceof ServerPlayer caster)) {
            return;
        }
        Vec3 pos = this.position();
        Vec3 vel = this.getDeltaMovement();
        double speed = vel.length();
        if (speed < 0.2) {
            return;
        }
        Vec3 dir = vel.scale(1.0 / speed);
        double minDot = Math.cos(Math.toRadians(this.homingConeDeg));

        AABB search = this.getBoundingBox().expandTowards(dir.scale(this.homingRange)).inflate(this.homingRange * 0.45);
        List<LivingEntity> candidates = this.level().getEntitiesOfClass(LivingEntity.class, search,
            e -> BattleAccess.validTarget(caster, e));

        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : candidates) {
            Vec3 aimPoint = e.position().add(0.0, e.getBbHeight() * 0.55, 0.0);
            Vec3 to = aimPoint.subtract(pos);
            double dist = to.length();
            if (dist < 0.6 || dist > this.homingRange) {
                continue;
            }
            double dot = dir.dot(to.scale(1.0 / dist));
            if (dot < minDot) {
                continue;
            }
            if (!hasLineOfSight(pos, aimPoint)) {
                continue;
            }
            // Prefer targets closer to the current flight axis, breaking ties by proximity.
            double anglePenalty = (1.0 - dot) * 40.0;
            double score = anglePenalty + dist * 0.15;
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }

        if (best != null) {
            Vec3 aimPoint = best.position().add(0.0, best.getBbHeight() * 0.55, 0.0);
            Vec3 nextVel = HomingMath.steerVelocity(vel, aimPoint.subtract(pos), this.homingTurnDeg, this.homingConeDeg);
            this.setDeltaMovement(nextVel);
            this.hasImpulse = true;
        }
    }

    private boolean hasLineOfSight(Vec3 from, Vec3 to) {
        BlockHitResult clip = this.level().clip(new ClipContext(
            from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return clip.getType() == HitResult.Type.MISS;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (!super.canHitEntity(target)) return false;
        Entity owner = this.getOwner();
        if (owner instanceof ServerPlayer caster) {
            if (!(target instanceof LivingEntity living)) return false;
            return BattleAccess.validTarget(caster, living);
        }
        return true;
    }

    @Override
    protected EntityHitResult findHitEntity(Vec3 start, Vec3 end) {
        AABB box = this.getBoundingBox().expandTowards(this.getDeltaMovement()).inflate(1.2);
        double bestDistSq = Double.MAX_VALUE;
        Entity best = null;
        Vec3 bestPos = null;
        for (Entity candidate : this.level().getEntities(this, box, this::canHitEntity)) {
            AABB inflated = candidate.getBoundingBox().inflate(0.38);
            var hit = inflated.clip(start, end);
            if (hit.isPresent()) {
                double d2 = start.distanceToSqr(hit.get());
                if (d2 < bestDistSq) {
                    bestDistSq = d2;
                    best = candidate;
                    bestPos = hit.get();
                }
            }
        }
        return best == null ? null : new EntityHitResult(best, bestPos);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (this.level().isClientSide()) {
            return;
        }
        Entity hitEntity = result.getEntity();
        Entity owner = this.getOwner();
        if (!(owner instanceof ServerPlayer caster) || !(hitEntity instanceof LivingEntity target)) {
            this.discard();
            return;
        }
        if (!BattleAccess.validTarget(caster, target)) {
            this.discard();
            return;
        }

        byte kind = getKind();
        if (kind == KIND_HEAVY && this.shieldDisableTicks > 0 && target instanceof Player p && p.isBlocking()) {
            p.disableShield(true);
            p.getCooldowns().addCooldown(Items.SHIELD, this.shieldDisableTicks);
            this.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 0.9f, 1.1f);
        }

        boolean hurt = target.hurt(this.damageSources().arrow(this, caster), this.fixedDamage);
        if (hurt && kind == KIND_HEAVY) {
            Vec3 push = this.getDeltaMovement();
            Vec3 flat = new Vec3(push.x, 0.0, push.z);
            if (flat.lengthSqr() > 1.0e-5) {
                flat = flat.normalize();
                target.push(flat.x * 0.45, 0.14, flat.z * 0.45);
                target.hurtMarked = true;
            }
        }

        Vec3 hitPos = result.getLocation();
        byte vfx = kind == KIND_HEAVY ? StarboltNet.VFX_HIT_HEAVY : StarboltNet.VFX_HIT_LIGHT;
        StarboltNet.broadcastVfx((ServerLevel) this.level(), vfx,
            hitPos.x, hitPos.y, hitPos.z, 0, 0, 0, kind == KIND_HEAVY ? 1.4f : 0.85f, 12,
            caster.getId(), target.getId());

        this.level().playSound(null, hitPos.x, hitPos.y, hitPos.z,
            kind == KIND_HEAVY ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.ARROW_HIT,
            SoundSource.PLAYERS, 0.75f, kind == KIND_HEAVY ? 0.9f : 1.35f);

        triggerImpactExtras(caster, hitPos, target);
        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        if (this.level().isClientSide()) {
            return;
        }
        Vec3 hitPos = result.getLocation();
        Entity owner = this.getOwner();
        if (owner instanceof ServerPlayer caster) {
            byte kind = getKind();
            byte vfx = kind == KIND_HEAVY ? StarboltNet.VFX_HIT_HEAVY : StarboltNet.VFX_HIT_LIGHT;
            StarboltNet.broadcastVfx((ServerLevel) this.level(), vfx,
                hitPos.x, hitPos.y, hitPos.z, 0, 0, 0, 0.8f, 10, caster.getId(), -1);
            triggerImpactExtras(caster, hitPos, null);
        }
        this.discard();
    }

    private void triggerImpactExtras(ServerPlayer caster, Vec3 impactPos, LivingEntity directTarget) {
        if (this.exploded) return;
        this.exploded = true;
        ServerLevel level = (ServerLevel) this.level();

        if (getKind() == KIND_TETHER) {
            StarboltEngine.spawnTetherField(level, caster, impactPos);
        }

        if (isOverdrive()) {
            double r = Tuning.OVERDRIVE_SPLASH_RADIUS.get();
            float dmg = Tuning.OVERDRIVE_SPLASH_DAMAGE.get().floatValue();
            AABB box = new AABB(impactPos, impactPos).inflate(r);
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != directTarget && BattleAccess.validTarget(caster, e))) {
                if (foe.position().add(0, foe.getBbHeight() * 0.5, 0).distanceToSqr(impactPos) <= r * r) {
                    BattleAccess.dealBowSkillDamage(caster, foe, dmg);
                }
            }
            StarboltNet.broadcastVfx(level, StarboltNet.VFX_HIT_OVERDRIVE,
                impactPos.x, impactPos.y, impactPos.z, 0, 0, 0, (float) r, 14,
                caster.getId(), directTarget == null ? -1 : directTarget.getId());
            level.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.7f, 1.45f);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("sbKind", getKind());
        tag.putBoolean("sbOverdrive", isOverdrive());
        tag.putFloat("sbDamage", this.fixedDamage);
        tag.putInt("sbMaxLife", this.maxLifeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_KIND, tag.getByte("sbKind"));
        this.entityData.set(DATA_OVERDRIVE, tag.getBoolean("sbOverdrive"));
        if (tag.contains("sbDamage")) this.fixedDamage = tag.getFloat("sbDamage");
        if (tag.contains("sbMaxLife")) this.maxLifeTicks = tag.getInt("sbMaxLife");
    }
}
