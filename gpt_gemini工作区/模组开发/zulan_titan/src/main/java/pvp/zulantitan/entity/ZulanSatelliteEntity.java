package pvp.zulantitan.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import pvp.zulantitan.ZulanAllyUtil;
import pvp.zulantitan.ZulanTitanMod;
import pvp.zulantitan.config.ZulanConfig;
import pvp.zulantitan.network.ZulanNetwork;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 祖蓝浮游单元（支持 3 种权威归属模式，实现 OwnableEntity 自动兼容全整合包友伤豁免）：
 * 1. 野生 Boss 伴生（最多 4 枚，60 HP）；
 * 2. 友方微型泰坦伴生（最多 2 枚，25 HP，伤害 1/3，继承主人友军关系）；
 * 3. 祖蓝反应核召唤（2 枚，30 HP，持续 60 秒自动护航射击，绝不误伤队友）。
 */
public class ZulanSatelliteEntity extends Mob implements GeoEntity, OwnableEntity {
    private static final EntityDataAccessor<Integer> DATA_SLOT =
        SynchedEntityData.defineId(ZulanSatelliteEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_OVERLOADED =
        SynchedEntityData.defineId(ZulanSatelliteEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> DATA_PLAYER_OWNER =
        SynchedEntityData.defineId(ZulanSatelliteEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private static final RawAnimation HOVER_ANIM = RawAnimation.begin().thenLoop("animation.zulan_satellite.hover");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    @Nullable
    private UUID titanOwnerUuid;
    private boolean playerBoundMode = false;
    private boolean miniMode = false;
    private int maxLifeTicks = 0; // 0 = 随母体生命周期；>0 = 定时寿命（如反应核 60 秒 = 1200 ticks）
    private int fireCooldown = 28;
    private int lifeTicks = 0;

    public ZulanSatelliteEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = false;
        this.xpReward = 15;
        if (!level.isClientSide) {
            applyHealth(ZulanConfig.SATELLITE_HEALTH.get());
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 60.0D)
            .add(Attributes.ARMOR, 4.0D)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.5D)
            .add(Attributes.MOVEMENT_SPEED, 0.35D);
    }

    private void applyHealth(double hp) {
        AttributeInstance inst = this.getAttribute(Attributes.MAX_HEALTH);
        if (inst != null) {
            inst.setBaseValue(hp);
            this.setHealth((float) hp);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_SLOT, 0);
        this.entityData.define(DATA_OVERLOADED, false);
        this.entityData.define(DATA_PLAYER_OWNER, Optional.empty());
    }

    public void bindToTitan(UUID titanUuid, int slot, @Nullable UUID playerOwnerUuid, boolean mini) {
        this.titanOwnerUuid = titanUuid;
        this.playerBoundMode = false;
        this.miniMode = mini;
        this.maxLifeTicks = 0;
        this.entityData.set(DATA_SLOT, slot);
        this.entityData.set(DATA_PLAYER_OWNER, Optional.ofNullable(playerOwnerUuid));
        this.fireCooldown = 25 + slot * 8;
        if (mini) {
            this.xpReward = 0;
            applyHealth(ZulanConfig.MINI_TITAN_SATELLITE_HEALTH.get());
        } else {
            applyHealth(ZulanConfig.SATELLITE_HEALTH.get());
        }
    }

    public void bindToPlayer(UUID playerUuid, int slot, int durationTicks) {
        this.titanOwnerUuid = null;
        this.playerBoundMode = true;
        this.miniMode = false;
        this.maxLifeTicks = Math.max(20, durationTicks);
        this.entityData.set(DATA_SLOT, slot);
        this.entityData.set(DATA_PLAYER_OWNER, Optional.of(playerUuid));
        this.fireCooldown = 20 + slot * 10;
        this.xpReward = 0;
        applyHealth(ZulanConfig.REACTOR_CORE_ORB_HEALTH.get());
    }

    @Nullable
    public UUID getOwnerUuid() {
        return titanOwnerUuid;
    }

    @Override
    @Nullable
    public UUID getOwnerUUID() {
        return this.entityData.get(DATA_PLAYER_OWNER).orElse(null);
    }

    @Override
    @Nullable
    public LivingEntity getOwner() {
        UUID pid = getOwnerUUID();
        if (pid == null) return null;
        if (level() instanceof ServerLevel sl && sl.getServer() != null) {
            ServerPlayer sp = sl.getServer().getPlayerList().getPlayer(pid);
            if (sp != null) return sp;
        }
        return level().getPlayerByUUID(pid);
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
        if (attacker instanceof ZulanTitanEntity t && t.getUUID().equals(titanOwnerUuid)) return false;
        if (attacker instanceof ZulanSatelliteEntity sat && sameOwnership(sat)) return false;
        if (getOwnerUUID() != null && attacker != null && ZulanAllyUtil.areAllies(this, attacker)) {
            return false;
        }

        boolean ok = super.hurt(source, amount);
        if (ok && !level().isClientSide && attacker instanceof LivingEntity le && !playerBoundMode) {
            ZulanTitanEntity owner = resolveTitanOwner();
            if (owner != null) {
                owner.onSatelliteDamagedBy(le);
            }
        }
        return ok;
    }

    private boolean sameOwnership(ZulanSatelliteEntity other) {
        if (titanOwnerUuid != null && titanOwnerUuid.equals(other.titanOwnerUuid)) return true;
        UUID myP = getOwnerUUID();
        return myP != null && myP.equals(other.getOwnerUUID());
    }

    @Nullable
    private ZulanTitanEntity resolveTitanOwner() {
        if (titanOwnerUuid == null || !(level() instanceof ServerLevel sl)) return null;
        Entity e = sl.getEntity(titanOwnerUuid);
        return (e instanceof ZulanTitanEntity t && t.isAlive()) ? t : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;

        lifeTicks++;
        if (maxLifeTicks > 0 && lifeTicks >= maxLifeTicks) {
            this.discard();
            return;
        }

        if (playerBoundMode) {
            tickPlayerBound((ServerLevel) level());
        } else {
            tickTitanBound((ServerLevel) level());
        }
    }

    private void tickPlayerBound(ServerLevel sl) {
        LivingEntity owner = getOwner();
        if (owner == null || !owner.isAlive() || owner.level() != sl) {
            this.discard();
            return;
        }
        this.entityData.set(DATA_OVERLOADED, false);

        LivingEntity focus = findPlayerOrbTarget(sl, owner);
        double orbitAngle = (lifeTicks * 0.068) + (getSlotIndex() * Math.PI);
        Vec3 desired = new Vec3(
            owner.getX() + Math.cos(orbitAngle) * 2.4,
            owner.getY() + 2.35 + 0.35 * Math.sin(lifeTicks * 0.14 + getSlotIndex()),
            owner.getZ() + Math.sin(orbitAngle) * 2.4
        );
        if (desired.distanceToSqr(position()) > 22.0 * 22.0) {
            this.moveTo(desired.x, desired.y, desired.z, getYRot(), 0.0F);
        } else {
            Vec3 vel = desired.subtract(position()).scale(0.22);
            if (vel.length() > 0.72) vel = vel.normalize().scale(0.72);
            this.setDeltaMovement(vel);
            this.hurtMarked = true;
        }

        if (focus != null) {
            faceEntity(focus);
            fireCooldown--;
            if (fireCooldown <= 0 && distanceTo(focus) <= 20.0 && hasLineOfSight(focus)) {
                fireCooldown = 36;
                float dmg = ZulanConfig.REACTOR_CORE_ORB_DAMAGE.get().floatValue();
                fireEnergyBeam(sl, focus, owner, dmg, false);
            }
        }
    }

    @Nullable
    private LivingEntity findPlayerOrbTarget(ServerLevel sl, LivingEntity owner) {
        LivingEntity revenge = owner.getLastHurtByMob();
        if (isOrbValidTarget(owner, revenge) && revenge.distanceToSqr(owner) <= 22.0 * 22.0) return revenge;
        LivingEntity attacked = owner.getLastHurtMob();
        if (isOrbValidTarget(owner, attacked) && attacked.distanceToSqr(owner) <= 22.0 * 22.0) return attacked;

        List<LivingEntity> list = sl.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(20.0),
            e -> isOrbValidTarget(owner, e) && (e instanceof Player || e instanceof Enemy));
        return list.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(owner))).orElse(null);
    }

    private boolean isOrbValidTarget(LivingEntity owner, @Nullable LivingEntity candidate) {
        if (!ZulanAllyUtil.isValidFriendlyUnitTarget(owner, candidate)) return false;
        if (candidate instanceof ZulanTitanEntity zt && !zt.isMiniAlly() && !zt.isHostile()) {
            // 不主动骚扰尚未唤醒的野生沉眠祖蓝泰坦
            return false;
        }
        return true;
    }

    private void tickTitanBound(ServerLevel sl) {
        ZulanTitanEntity owner = resolveTitanOwner();
        if (owner == null || (!owner.isMiniAlly() && !owner.isHostile())) {
            this.discard();
            return;
        }

        boolean overloaded = owner.getFormPhase().isOverloadedCombat();
        this.entityData.set(DATA_OVERLOADED, overloaded);

        List<LivingEntity> hostiles = owner.getHostileTargets(miniMode ? 22.0 : 32.0);
        LivingEntity focus = hostiles.isEmpty() ? owner.getTarget() : hostiles.get(getSlotIndex() % hostiles.size());

        Vec3 anchor = (focus != null) ? focus.position() : owner.position();
        double orbitAngle = (lifeTicks * 0.055) + (getSlotIndex() * Math.PI * 0.5);
        double orbitRadius = (focus != null) ? (miniMode ? 3.8 : 5.2) : (miniMode ? 2.8 : 4.2);
        double desiredY = anchor.y + (miniMode ? 2.6 : 3.4) + 0.55 * Math.sin(lifeTicks * 0.11 + getSlotIndex());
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

        if (focus != null && (!miniMode || ZulanAllyUtil.isValidFriendlyUnitTarget(this, focus))) {
            faceEntity(focus);
            fireCooldown--;
            if (fireCooldown <= 0 && distanceTo(focus) <= 22.0 && hasLineOfSight(focus)) {
                int baseCd = ZulanConfig.SATELLITE_FIRE_INTERVAL.get();
                fireCooldown = overloaded ? Math.max(18, (int) (baseCd * 0.72)) : baseCd;
                float scale = miniMode ? ZulanConfig.MINI_TITAN_DAMAGE_SCALE.get().floatValue() : 1.0F;
                float dmg = ZulanConfig.SATELLITE_BEAM_DAMAGE.get().floatValue() * scale * (overloaded ? 1.25F : 1.0F);
                LivingEntity credit = getOwner() != null ? getOwner() : owner;
                fireEnergyBeam(sl, focus, credit, dmg, overloaded);
            }
        }
    }

    private void faceEntity(LivingEntity focus) {
        double dx = focus.getX() - getX();
        double dz = focus.getZ() - getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    private void fireEnergyBeam(ServerLevel sl, LivingEntity target, LivingEntity credit, float dmg, boolean overloaded) {
        Vec3 start = position().add(0, 0.48, 0);
        Vec3 end = target.position().add(0, target.getBbHeight() * 0.55, 0);
        target.hurt(damageSources().indirectMagic(this, credit), dmg);
        sl.playSound(null, getX(), getY(), getZ(), ZulanTitanMod.SFX_SATELLITE_FIRE.get(), getSoundSource(), 0.78F, overloaded ? 1.12F : 1.0F);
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
        if (titanOwnerUuid != null) tag.putUUID("OwnerTitan", titanOwnerUuid);
        UUID pid = getOwnerUUID();
        if (pid != null) tag.putUUID("OwnerPlayer", pid);
        tag.putBoolean("PlayerBound", playerBoundMode);
        tag.putBoolean("MiniMode", miniMode);
        tag.putInt("MaxLife", maxLifeTicks);
        tag.putInt("LifeTicks", lifeTicks);
        tag.putInt("Slot", getSlotIndex());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerTitan")) titanOwnerUuid = tag.getUUID("OwnerTitan");
        if (tag.hasUUID("OwnerPlayer")) this.entityData.set(DATA_PLAYER_OWNER, Optional.of(tag.getUUID("OwnerPlayer")));
        this.playerBoundMode = tag.getBoolean("PlayerBound");
        this.miniMode = tag.getBoolean("MiniMode");
        this.maxLifeTicks = tag.getInt("MaxLife");
        this.lifeTicks = tag.getInt("LifeTicks");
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
