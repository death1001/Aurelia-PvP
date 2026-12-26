package pvp.zulantitan.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import pvp.zulantitan.ZulanTitanMod;
import pvp.zulantitan.config.ZulanConfig;
import pvp.zulantitan.network.ZulanNetwork;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.UUID;

/**
 * 祖蓝泰坦独立浮游单元（最多 4 枚由服务端槽位权威管理，可被玩家独立击毁）。
 * 复用 geometry.zulan_satellite 与 animation.zulan_satellite.hover（40 tick 循环）。
 */
public class ZulanSatelliteEntity extends Mob implements GeoEntity {
    private static final EntityDataAccessor<Integer> DATA_SLOT =
        SynchedEntityData.defineId(ZulanSatelliteEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_OVERLOADED =
        SynchedEntityData.defineId(ZulanSatelliteEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation HOVER_ANIM = RawAnimation.begin().thenLoop("animation.zulan_satellite.hover");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    @Nullable
    private UUID ownerUuid;
    private int fireCooldown = 28;
    private int lifeTicks = 0;

    public ZulanSatelliteEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = false;
        this.xpReward = 15;
        if (!level.isClientSide) {
            AttributeInstance hp = this.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) {
                hp.setBaseValue(ZulanConfig.SATELLITE_HEALTH.get());
                this.setHealth(this.getMaxHealth());
            }
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 60.0D)
            .add(Attributes.ARMOR, 4.0D)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.5D)
            .add(Attributes.MOVEMENT_SPEED, 0.35D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_SLOT, 0);
        this.entityData.define(DATA_OVERLOADED, false);
    }

    public void bindToTitan(UUID titanUuid, int slot) {
        this.ownerUuid = titanUuid;
        this.entityData.set(DATA_SLOT, slot);
        this.fireCooldown = 25 + slot * 8;
    }

    @Nullable
    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public int getSlotIndex() {
        return this.entityData.get(DATA_SLOT);
    }

    public boolean isOverloaded() {
        return this.entityData.get(DATA_OVERLOADED);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (attacker instanceof ZulanTitanEntity t && t.getUUID().equals(ownerUuid)) return false;
        if (attacker instanceof ZulanSatelliteEntity) return false;
        boolean ok = super.hurt(source, amount);
        if (ok && !level().isClientSide && attacker instanceof LivingEntity le) {
            ZulanTitanEntity owner = resolveOwner();
            if (owner != null) {
                owner.onSatelliteDamagedBy(le);
            }
        }
        return ok;
    }

    @Nullable
    private ZulanTitanEntity resolveOwner() {
        if (ownerUuid == null || !(level() instanceof ServerLevel sl)) return null;
        Entity e = sl.getEntity(ownerUuid);
        return (e instanceof ZulanTitanEntity t && t.isAlive()) ? t : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;

        lifeTicks++;
        ZulanTitanEntity owner = resolveOwner();
        if (owner == null || !owner.isHostile()) {
            this.discard();
            return;
        }

        boolean overloaded = owner.getFormPhase().isOverloadedCombat();
        this.entityData.set(DATA_OVERLOADED, overloaded);

        // 分散追踪不同敌对玩家（slot % targets.size()）
        List<LivingEntity> hostiles = owner.getHostileTargets(32.0);
        LivingEntity focus = hostiles.isEmpty() ? owner.getTarget() : hostiles.get(getSlotIndex() % hostiles.size());

        Vec3 anchor = (focus != null) ? focus.position() : owner.position();
        double orbitAngle = (lifeTicks * 0.055) + (getSlotIndex() * Math.PI * 0.5);
        double orbitRadius = (focus != null) ? 5.2 : 4.2;
        double desiredY = anchor.y + 3.4 + 0.65 * Math.sin(lifeTicks * 0.11 + getSlotIndex());
        Vec3 desired = new Vec3(
            anchor.x + Math.cos(orbitAngle) * orbitRadius,
            desiredY,
            anchor.z + Math.sin(orbitAngle) * orbitRadius
        );

        Vec3 delta = desired.subtract(position());
        Vec3 vel = delta.scale(0.16);
        if (vel.length() > 0.62) vel = vel.normalize().scale(0.62);
        this.setDeltaMovement(vel);
        this.hurtMarked = true;

        if (focus != null) {
            double dx = focus.getX() - getX();
            double dz = focus.getZ() - getZ();
            float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
            this.setYRot(yaw);
            this.yBodyRot = yaw;
            this.yHeadRot = yaw;

            fireCooldown--;
            if (fireCooldown <= 0 && distanceTo(focus) <= 22.0 && hasLineOfSight(focus)) {
                int baseCd = ZulanConfig.SATELLITE_FIRE_INTERVAL.get();
                fireCooldown = overloaded ? Math.max(18, (int) (baseCd * 0.72)) : baseCd;
                fireEnergyBeam((ServerLevel) level(), focus, overloaded);
            }
        }
    }

    private void fireEnergyBeam(ServerLevel sl, LivingEntity target, boolean overloaded) {
        Vec3 start = position().add(0, 0.48, 0);
        Vec3 end = target.position().add(0, target.getBbHeight() * 0.55, 0);
        float dmg = ZulanConfig.SATELLITE_BEAM_DAMAGE.get().floatValue() * (overloaded ? 1.25F : 1.0F);
        target.hurt(damageSources().indirectMagic(this, resolveOwner() != null ? resolveOwner() : this), dmg);
        sl.playSound(null, getX(), getY(), getZ(), ZulanTitanMod.SFX_SATELLITE_FIRE.get(), getSoundSource(), 0.80F, overloaded ? 1.12F : 1.0F);
        ZulanNetwork.sendBeamLink(sl, 0, start, end, overloaded, 8);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerUuid != null) tag.putUUID("OwnerTitan", ownerUuid);
        tag.putInt("Slot", getSlotIndex());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerTitan")) ownerUuid = tag.getUUID("OwnerTitan");
        this.entityData.set(DATA_SLOT, tag.getInt("Slot"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "hover", 0, state -> state.setAndContinue(HOVER_ANIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
