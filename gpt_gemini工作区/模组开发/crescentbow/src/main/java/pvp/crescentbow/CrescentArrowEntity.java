package pvp.crescentbow;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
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
 * High-velocity soft-homing spirit arrow extending AbstractArrow so it integrates cleanly
 * with Aurelia's #pvp_skills:bows scaling and the Archer "Distance Lock" passive.
 */
public final class CrescentArrowEntity extends AbstractArrow {
    public static final byte KIND_QUICK = 0;
    public static final byte KIND_FULL = 1;
    public static final byte KIND_PERFECT = 2;
    public static final byte KIND_FAN = 3;
    public static final byte KIND_RICOCHET = 4;
    public static final byte KIND_STARFALL = 5;

    private static final EntityDataAccessor<Byte> DATA_KIND =
        SynchedEntityData.defineId(CrescentArrowEntity.class, EntityDataSerializers.BYTE);

    private final Vec3[] history = new Vec3[8];
    public Vec3 previousPoint(int index) { return (index < 0 || index >= history.length) ? null : history[index]; }
    public int historySize() { return history.length; }
    private LivingEntity tracked;
    private int nextScan;
    private int bounceIndex;
    private float fixedDamage = 8.0f;
    private double customGravity = 0.008;
    private double homingTurnDeg = 3.5;
    private double homingConeDeg = 16.0;
    private double homingRange = 40.0;
    private int homingDelayTicks = 1;
    private int maxLifeTicks = 70;
    private int shieldDisableTicks = 0;
    private double knockbackStrength = 0.0;
    private int remainingBounces = 0;
    private float bounceDamageBonus = 0.0f;
    private double bounceHomingDeg = 5.5;
    private double bounceHomingCone = 28.0;

    public CrescentArrowEntity(EntityType<? extends CrescentArrowEntity> type, Level level) {
        super(type, level);
        this.pickup = Pickup.DISALLOWED;
        this.setNoGravity(true);
    }

    public CrescentArrowEntity(Level level, ServerPlayer owner, byte kind) {
        super(CrescentBowMod.CRESCENT_ARROW.get(), owner, level);
        this.pickup = Pickup.DISALLOWED;
        this.setNoGravity(true);
        this.entityData.set(DATA_KIND, kind);
    }

    public void configure(float damage, double gravity, double turnDeg, double coneDeg, double range,
                          int delayTicks, int lifeTicks, int shieldDisable, double knockback) {
        this.fixedDamage = damage;
        this.customGravity = gravity;
        this.homingTurnDeg = turnDeg;
        this.homingConeDeg = coneDeg;
        this.homingRange = range;
        this.homingDelayTicks = delayTicks;
        this.maxLifeTicks = lifeTicks;
        this.shieldDisableTicks = shieldDisable;
        this.knockbackStrength = knockback;
        this.setBaseDamage(damage);
    }

    public void configureRicochet(int bounces, float damageBonus, double bounceTurnDeg, double bounceConeDeg) {
        this.remainingBounces = Math.max(0, bounces);
        this.bounceDamageBonus = Math.max(0.0f, damageBonus);
        this.bounceHomingDeg = Math.max(this.homingTurnDeg, bounceTurnDeg);
        this.bounceHomingCone = Math.max(this.homingConeDeg, bounceConeDeg);
    }

    public byte getKind() {
        return this.entityData.get(DATA_KIND);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_KIND, KIND_FULL);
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
        return 0.97f;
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
        } else {
            System.arraycopy(history,0,history,1,history.length-1);
            history[0]=position();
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

        if (tracked != null && tickCount < nextScan && BattleAccess.validTarget(caster, tracked)) {
            Vec3 aim = tracked.position().add(0, tracked.getBbHeight() * .55, 0);
            Vec3 delta = aim.subtract(pos);
            double distance = delta.length();
            if (distance >= .5 && distance <= homingRange && dir.dot(delta) >= minDot * distance
                    && hasLineOfSight(pos, aim)) {
                setDeltaMovement(HomingMath.steerVelocity(vel, delta, homingTurnDeg, homingConeDeg));
                hasImpulse = true;
                return;
            }
        }
        if (tracked == null && tickCount < nextScan) return;
        nextScan = tickCount + 2;
        AABB search = this.getBoundingBox().expandTowards(dir.scale(this.homingRange)).inflate(this.homingRange * 0.45);
        List<LivingEntity> candidates = this.level().getEntitiesOfClass(LivingEntity.class, search,
            e -> BattleAccess.validTarget(caster, e));

        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : candidates) {
            Vec3 aimPoint = e.position().add(0.0, e.getBbHeight() * 0.55, 0.0);
            Vec3 to = aimPoint.subtract(pos);
            double dist = to.length();
            if (dist < 0.5 || dist > this.homingRange) {
                continue;
            }
            double dot = dir.dot(to.scale(1.0 / dist));
            if (dot < minDot) {
                continue;
            }
            if (!hasLineOfSight(pos, aimPoint)) {
                continue;
            }
            double anglePenalty = (1.0 - dot) * 42.0;
            double score = anglePenalty + dist * 0.14;
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }

        tracked = best;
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
        AABB box = this.getBoundingBox().expandTowards(this.getDeltaMovement()).inflate(1.25);
        double bestDistSq = Double.MAX_VALUE;
        Entity best = null;
        Vec3 bestPos = null;
        for (Entity candidate : this.level().getEntities(this, box, this::canHitEntity)) {
            AABB inflated = candidate.getBoundingBox().inflate(0.42);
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
        if (this.shieldDisableTicks > 0 && target instanceof Player p && p.isBlocking()) {
            p.disableShield(true);
            p.getCooldowns().addCooldown(Items.SHIELD, this.shieldDisableTicks);
            this.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 0.9f, 1.15f);
        }

        boolean hurt = target.hurt(this.damageSources().arrow(this, caster), this.fixedDamage);
        if (hurt && this.knockbackStrength > 0.0) {
            Vec3 push = this.getDeltaMovement();
            Vec3 flat = new Vec3(push.x, 0.0, push.z);
            if (flat.lengthSqr() > 1.0e-5) {
                flat = flat.normalize();
                target.push(flat.x * this.knockbackStrength, 0.16, flat.z * this.knockbackStrength);
                target.hurtMarked = true;
            }
        }

        Vec3 hitPos = result.getLocation();
        ServerLevel sl = (ServerLevel) this.level();
        if (kind == KIND_RICOCHET || kind == KIND_PERFECT || kind == KIND_FAN)
            CrescentNet.burst(sl, hitPos, getDeltaMovement().normalize(), kind == KIND_FAN ? 5 : kind == KIND_PERFECT ? 10 : 4);
        if (kind == KIND_STARFALL) {
            CrescentNet.burst(sl, hitPos, Vec3.ZERO, 15);
            sl.sendParticles(ParticleTypes.END_ROD, hitPos.x, hitPos.y, hitPos.z, 4, 0.18, 0.18, 0.18, 0.08);
        } else if (kind == KIND_PERFECT || kind == KIND_RICOCHET) {
            sl.sendParticles(ParticleTypes.END_ROD, hitPos.x, hitPos.y, hitPos.z, 10, 0.25, 0.25, 0.25, 0.12);
        } else {
            sl.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 6, 0.2, 0.2, 0.2, 0.10);
        }
        sl.playSound(null, hitPos.x, hitPos.y, hitPos.z,
            kind == KIND_PERFECT ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.ARROW_HIT,
            SoundSource.PLAYERS, 0.8f, kind == KIND_PERFECT ? 1.05f : 1.35f);

        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        if (this.level().isClientSide()) {
            return;
        }
        ServerLevel sl = (ServerLevel) this.level();
        Vec3 hitPos = result.getLocation();

        if (getKind()==KIND_PERFECT) CrescentNet.burst(sl,hitPos,getDeltaMovement().normalize(),10);
        if (this.remainingBounces > 0) {
            tracked = null;
            nextScan = 0;
            this.remainingBounces--;
            Direction face = result.getDirection();
            Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
            Vec3 reflected = HomingMath.reflect(this.getDeltaMovement(), normal);
            if (reflected.lengthSqr() < 0.05) {
                this.discard();
                return;
            }

            this.fixedDamage += this.bounceDamageBonus;
            this.setBaseDamage(this.fixedDamage);
            this.homingTurnDeg = this.bounceHomingDeg;
            this.homingConeDeg = this.bounceHomingCone;
            this.homingDelayTicks = 0;
            this.inGround = false;

            Vec3 nextPos = hitPos.add(normal.scale(0.14));
            this.setPos(nextPos.x, nextPos.y, nextPos.z);
            this.setDeltaMovement(reflected);
            this.hasImpulse = true;

            // Keep the actual reflected direction and face for the short mirror glint.
            CrescentNet.nearby(sl,null,new CrescentNet.Fx(++bounceIndex==1?2:3,getId(),nextPos,
                reflected.normalize(),1,9,face.get3DDataValue()+1));
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, nextPos.x, nextPos.y, nextPos.z, 12, 0.2, 0.2, 0.2, 0.15);
            sl.playSound(null, nextPos.x, nextPos.y, nextPos.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.55f);
            applySoftHoming();
            return;
        }

        if (getKind() == KIND_STARFALL) {
            CrescentNet.burst(sl, hitPos, Vec3.ZERO, 15);
            sl.sendParticles(ParticleTypes.END_ROD, hitPos.x, hitPos.y + 0.1, hitPos.z, 3, 0.12, 0.08, 0.12, 0.06);
        } else {
            sl.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 4, 0.1, 0.1, 0.1, 0.05);
        }
        this.discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("cb_bounceDamageBonus", bounceDamageBonus);
        tag.putInt("cb_bounceIndex", bounceIndex);
        tag.putInt("cb_tickCount", tickCount);
        tag.putInt("cb_shieldDisableTicks", shieldDisableTicks);
        tag.putInt("cb_homingDelayTicks", homingDelayTicks);
        tag.putDouble("cb_bounceHomingCone", bounceHomingCone);
        tag.putDouble("cb_bounceHomingDeg", bounceHomingDeg);
        tag.putDouble("cb_knockbackStrength", knockbackStrength);
        tag.putDouble("cb_homingRange", homingRange);
        tag.putDouble("cb_homingConeDeg", homingConeDeg);
        tag.putDouble("cb_homingTurnDeg", homingTurnDeg);
        tag.putDouble("cb_customGravity", customGravity);
        tag.putByte("cbKind", getKind());
        tag.putFloat("cbDamage", this.fixedDamage);
        tag.putInt("cbMaxLife", this.maxLifeTicks);
        tag.putInt("cbBounces", this.remainingBounces);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("cb_bounceDamageBonus")) bounceDamageBonus = tag.getFloat("cb_bounceDamageBonus");
        if (tag.contains("cb_bounceIndex")) bounceIndex = tag.getInt("cb_bounceIndex");
        if (tag.contains("cb_tickCount")) tickCount = tag.getInt("cb_tickCount");
        if (tag.contains("cb_shieldDisableTicks")) shieldDisableTicks = tag.getInt("cb_shieldDisableTicks");
        if (tag.contains("cb_homingDelayTicks")) homingDelayTicks = tag.getInt("cb_homingDelayTicks");
        if (tag.contains("cb_bounceHomingCone")) bounceHomingCone = tag.getDouble("cb_bounceHomingCone");
        if (tag.contains("cb_bounceHomingDeg")) bounceHomingDeg = tag.getDouble("cb_bounceHomingDeg");
        if (tag.contains("cb_knockbackStrength")) knockbackStrength = tag.getDouble("cb_knockbackStrength");
        if (tag.contains("cb_homingRange")) homingRange = tag.getDouble("cb_homingRange");
        if (tag.contains("cb_homingConeDeg")) homingConeDeg = tag.getDouble("cb_homingConeDeg");
        if (tag.contains("cb_homingTurnDeg")) homingTurnDeg = tag.getDouble("cb_homingTurnDeg");
        if (tag.contains("cb_customGravity")) customGravity = tag.getDouble("cb_customGravity");
        this.entityData.set(DATA_KIND, tag.getByte("cbKind"));
        if (tag.contains("cbDamage")) this.fixedDamage = tag.getFloat("cbDamage");
        if (tag.contains("cbMaxLife")) this.maxLifeTicks = tag.getInt("cbMaxLife");
        if (tag.contains("cbBounces")) this.remainingBounces = tag.getInt("cbBounces");
    }
}
