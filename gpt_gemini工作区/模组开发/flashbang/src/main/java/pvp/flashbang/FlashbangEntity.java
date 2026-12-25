package pvp.flashbang;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public class FlashbangEntity extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Boolean> DATA_ARMED =
            SynchedEntityData.defineId(FlashbangEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RESTING =
            SynchedEntityData.defineId(FlashbangEntity.class, EntityDataSerializers.BOOLEAN);

    private static final double RESTITUTION = 0.45;
    private static final double FRICTION = 0.78;
    private static final double REST_SPEED_SQ = 0.008;

    private int ageTicks = 0;
    private int armedTicks = 0;
    private int lastBounceSoundTick = -10;
    private Vec3 pendingPostTickVel = null;

    public FlashbangEntity(EntityType<? extends FlashbangEntity> type, Level level) {
        super(type, level);
    }

    public FlashbangEntity(Level level, LivingEntity shooter) {
        super(FlashbangMod.FLASHBANG_ENTITY.get(), shooter, level);
    }

    public FlashbangEntity(Level level, double x, double y, double z) {
        super(FlashbangMod.FLASHBANG_ENTITY.get(), x, y, z, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ARMED, false);
        this.entityData.define(DATA_RESTING, false);
    }

    @Override
    protected Item getDefaultItem() {
        return FlashbangMod.FLASHBANG_ITEM.get();
    }

    @Override
    protected float getGravity() {
        return isResting() ? 0.0F : 0.045F;
    }

    public boolean isArmed() {
        return this.entityData.get(DATA_ARMED);
    }

    public boolean isResting() {
        return this.entityData.get(DATA_RESTING);
    }

    @Override
    public void tick() {
        if (isResting()) {
            // If supporting block underneath was broken, resume falling.
            if (level().noCollision(this, this.getBoundingBox().move(0.0, -0.08, 0.0))) {
                this.entityData.set(DATA_RESTING, false);
            } else {
                this.setDeltaMovement(Vec3.ZERO);
            }
        }
        pendingPostTickVel = null;
        super.tick();
        if (pendingPostTickVel != null) {
            // Apply post-bounce velocity for next tick so ThrowableProjectile.tick() cannot
            // advance into an adjacent wall/floor without collision checks on the bounce tick.
            this.setDeltaMovement(pendingPostTickVel);
            pendingPostTickVel = null;
        }

        ageTicks++;
        if (isArmed()) {
            armedTicks++;
        }

        if (level().isClientSide) {
            if (isArmed() && ageTicks % 3 == 0) {
                level().addParticle(
                        ParticleTypes.ELECTRIC_SPARK,
                        getX(), getY() + 0.15, getZ(),
                        (random.nextDouble() - 0.5) * 0.08,
                        0.06 + random.nextDouble() * 0.05,
                        (random.nextDouble() - 0.5) * 0.08
                );
            }
            return;
        }

        int landDelay = FlashbangConfig.COMMON.landDelayTicks.get();
        int maxFuse = FlashbangConfig.COMMON.maxFuseTicks.get();
        if ((isArmed() && armedTicks >= landDelay) || ageTicks >= maxFuse) {
            FlashbangExplosion.detonate(this);
            this.discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        Direction face = result.getDirection();
        Vec3 hitPos = result.getLocation();
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());

        Vec3 vel = this.getDeltaMovement();
        double[] bounced = FlashbangMath.computeBounceVelocity(
                vel.x, vel.y, vel.z,
                normal.x, normal.y, normal.z,
                RESTITUTION, FRICTION
        );
        Vec3 nextVel = new Vec3(bounced[0], bounced[1], bounced[2]);

        // Nudge slightly out of the hit surface so it does not re-collide inside the block next tick.
        this.setPos(
                hitPos.x + normal.x * 0.05,
                hitPos.y + normal.y * 0.05,
                hitPos.z + normal.z * 0.05
        );

        if (face == Direction.UP && !isArmed()) {
            this.entityData.set(DATA_ARMED, true);
        }

        if (face == Direction.UP && nextVel.lengthSqr() < REST_SPEED_SQ) {
            this.setDeltaMovement(Vec3.ZERO);
            this.pendingPostTickVel = Vec3.ZERO;
            this.entityData.set(DATA_RESTING, true);
            this.entityData.set(DATA_ARMED, true);
        } else {
            // Defer applying bounced velocity until after ThrowableProjectile.tick() finishes its move step.
            this.setDeltaMovement(Vec3.ZERO);
            this.pendingPostTickVel = nextVel;
        }

        if (!level().isClientSide && vel.lengthSqr() > 0.015 && ageTicks - lastBounceSoundTick >= 3) {
            lastBounceSoundTick = ageTicks;
            float pitch = 0.95F + random.nextFloat() * 0.2F;
            level().playSound(
                    null,
                    getX(), getY(), getZ(),
                    FlashbangSounds.BOUNCE.get(),
                    SoundSource.NEUTRAL,
                    0.75F,
                    pitch
            );
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (result.getEntity() == this.getOwner() && ageTicks < 5) {
            return;
        }
        // Bounce lightly off entities instead of vanishing, without tunneling through walls on the same tick.
        Vec3 vel = this.getDeltaMovement();
        Vec3 hitLoc = result.getLocation();
        this.setPos(hitLoc.x, hitLoc.y, hitLoc.z);
        this.setDeltaMovement(Vec3.ZERO);
        this.pendingPostTickVel = new Vec3(-vel.x * 0.35, Math.max(0.15, Math.abs(vel.y) * 0.35), -vel.z * 0.35);
        if (!level().isClientSide && ageTicks - lastBounceSoundTick >= 3) {
            lastBounceSoundTick = ageTicks;
            level().playSound(
                    null,
                    getX(), getY(), getZ(),
                    FlashbangSounds.BOUNCE.get(),
                    SoundSource.NEUTRAL,
                    0.65F,
                    1.15F
            );
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("AgeTicks", ageTicks);
        tag.putInt("ArmedTicks", armedTicks);
        tag.putBoolean("Armed", isArmed());
        tag.putBoolean("Resting", isResting());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ageTicks = tag.getInt("AgeTicks");
        armedTicks = tag.getInt("ArmedTicks");
        this.entityData.set(DATA_ARMED, tag.getBoolean("Armed"));
        this.entityData.set(DATA_RESTING, tag.getBoolean("Resting"));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
