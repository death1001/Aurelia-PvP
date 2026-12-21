package pvp.banquet67.entity;

import net.minecraft.nbt.CompoundTag;
import pvp.banquet67.domain.DomainManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import pvp.banquet67.domain.BanquetRules;

import java.util.UUID;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 宴席核心（80 血，1.2x1.8 碰撞箱，四档鎏金餐罩）。
 * 固定悬浮在领域中心，免疫击退与重力，作为玩家集火拆核与北极贝破域的目标。
 */
public class BanquetCoreEntity extends Mob implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation[] PULSE = java.util.stream.IntStream.range(0, 4)
            .mapToObj(i -> RawAnimation.begin().thenLoop("pulse" + i)).toArray(RawAnimation[]::new);

    public int stage() {
        return BanquetRules.coreStage(getHealth());
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "pulse", 1,
                state -> state.setAndContinue(PULSE[stage()])));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Nullable
    private UUID domainId;
    @Nullable
    private Vec3 anchorPos;

    public BanquetCoreEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setNoAi(true);
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, BanquetRules.CORE_MAX_HP)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D);
    }

    public void bindDomain(UUID domainId, Vec3 anchor) {
        this.domainId = domainId;
        this.anchorPos = anchor;
        this.setPos(anchor.x, anchor.y, anchor.z);
    }

    @Nullable
    public UUID getDomainId() {
        return domainId;
    }

    @Override
    public void tick() {
        if (!level().isClientSide && !DomainManager.isDomainActive(domainId)) {
            discard();
            return;
        }
        super.tick();
        if (level().isClientSide && stage() > 0 && tickCount % (5 - stage()) == 0) {
            double t = tickCount * .61;
            level().addParticle(stage() == 3 ? net.minecraft.core.particles.ParticleTypes.FLAME
                    : net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    getX()+.44*Math.cos(t), getY()+.81, getZ()+.44*Math.sin(t), 0, .04, 0);
        }
        if (!level().isClientSide) {
            if (anchorPos != null) {
                this.setPos(anchorPos.x, anchorPos.y, anchorPos.z);
            }
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {
        // 不可推动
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
        if (domainId != null) tag.putUUID("BanquetDomainId", domainId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("BanquetDomainId")) domainId = tag.getUUID("BanquetDomainId");
    }
}
