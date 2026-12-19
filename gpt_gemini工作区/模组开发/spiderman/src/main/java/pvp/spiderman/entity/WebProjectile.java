package pvp.spiderman.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.AllyCheck;

import javax.annotation.Nullable;

/**
 * 蛛丝投射物：由蜘蛛侠 webshoot 动作发射，有 Geckolib 建模（丝团+放射丝线）、
 * 飞行旋转动画与命中动画。命中实体会造成短暂缓慢，命中方块则粘住消失。
 */
public class WebProjectile extends Projectile implements GeoEntity {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private static final EntityDataAccessor<Boolean> DATA_STUCK =
            SynchedEntityData.defineId(WebProjectile.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");
    private static final RawAnimation IMPACT = RawAnimation.begin().thenPlay("impact");

    /** 0 = 缓慢蛛丝（Z / 原版蛛丝），1 = 拉取蛛丝（X）。 */
    public static final int MODE_SLOW = 0;
    public static final int MODE_PULL = 1;

    @Nullable private Entity shooter;
    private int life = 100;
    private int mode = MODE_SLOW;

    public WebProjectile(EntityType<? extends WebProjectile> type, Level level) {
        super(type, level);
    }

    public WebProjectile(Level level, double x, double y, double z,
                         Vec3 velocity, @Nullable Entity shooter) {
        this(level, new Vec3(x, y, z), velocity, shooter, MODE_SLOW);
    }

    public WebProjectile(Level level, Vec3 from, Vec3 velocity,
                         @Nullable Entity shooter, int mode) {
        this(SpidermanMod.WEB.get(), level);
        this.setPos(from.x, from.y, from.z);
        this.setDeltaMovement(velocity);
        this.shooter = shooter;
        this.mode = mode;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_STUCK, false);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "web", 0, state -> {
            boolean stuck = state.getAnimatable().entityData.get(DATA_STUCK);
            return state.setAndContinue(stuck ? IMPACT : FLY);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public double getTick(Object o) {
        return this.tickCount;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;

        boolean stuck = this.entityData.get(DATA_STUCK);
        if (!stuck) {
            // 轻微重力 + 空气阻力
            Vec3 v = this.getDeltaMovement();
            this.setDeltaMovement(v.x * 0.99D, v.y - 0.02D, v.z * 0.99D);
            this.move(MoverType.SELF, this.getDeltaMovement());

            // 命中实体：排除发射者本人、驯服主人与同队队友，避免误伤自己人
            for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class,
                    this.getBoundingBox().inflate(0.4))) {
                if (target == shooter) continue;
                if (shooter instanceof net.minecraft.server.level.ServerPlayer sp
                        && AllyCheck.isFriendly(sp, target)) continue;
                if (mode == MODE_PULL) {
                    // X：把命中的敌人朝发射者拉过来
                    if (shooter != null) {
                        Vec3 pull = shooter.position().add(0, shooter.getEyeHeight() * 0.5, 0)
                                .subtract(target.position()).normalize().scale(1.4D);
                        target.setDeltaMovement(pull.x, Math.max(0.32D, pull.y), pull.z);
                        target.hurtMarked = true; // 同步速度到客户端
                        target.hasImpulse = true;
                    }
                } else {
                    // Z：给敌人缓慢效果
                    target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                }
                stick();
                return;
            }
            // 命中方块
            var pos = this.blockPosition();
            if (level().getBlockState(pos).isSolid()) {
                stick();
                return;
            }
        }

        if (--life <= 0) this.discard();
    }

    private void stick() {
        this.entityData.set(DATA_STUCK, true);
        this.setDeltaMovement(Vec3.ZERO);
        life = 40; // 粘住后再显示一会儿命中动画
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", life);
        tag.putBoolean("Stuck", this.entityData.get(DATA_STUCK));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Life")) life = tag.getInt("Life");
        this.entityData.set(DATA_STUCK, tag.getBoolean("Stuck"));
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }
}
