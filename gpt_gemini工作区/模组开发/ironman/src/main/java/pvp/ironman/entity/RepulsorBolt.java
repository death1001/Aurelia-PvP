package pvp.ironman.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pvp.ironman.AllyCheck;
import pvp.ironman.IronManMod;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;

/**
 * 蓝色激光弹体：
 *  - 60 格/秒、无重力无下坠，50 米内笔直飞行；
 *  - 命中实体造成可配置伤害，排除发射者/友方；撞墙或超时即消失；
 *  - 仅绘制细长蓝色像素光束，不附加粒子或尾迹特效。
 */
public class RepulsorBolt extends Projectile implements GeoEntity {

    /** 飞行速度（格/秒）：60，50 米内 ~0.83 秒到达。 */
    public static final double SPEED = 60.0D;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private float damage = 2.0F;
    private int life = 100; // 5 秒

    public RepulsorBolt(EntityType<? extends RepulsorBolt> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    /** 兼容生物实体普攻调用。 */
    public RepulsorBolt(Level level, double x, double y, double z,
                        Vec3 velocity, @Nullable Entity shooter) {
        this(level, new Vec3(x, y, z), velocity, shooter, 4.0F);
    }

    public RepulsorBolt(Level level, Vec3 from, Vec3 velocity,
                        @Nullable Entity shooter, float damage) {
        this(IronManMod.LASER.get(), level);
        this.setPos(from.x, from.y, from.z);
        this.setDeltaMovement(velocity);
        if (shooter != null) setOwner(shooter);
        this.damage = damage;
        syncRotation();
    }

    private void syncRotation() {
        Vec3 v = getDeltaMovement();
        double hor = Math.sqrt(v.x * v.x + v.z * v.z);
        setYRot((float) (Mth.atan2(v.x, v.z) * 180.0D / Math.PI));
        setXRot((float) (-Mth.atan2(v.y, hor) * 180.0D / Math.PI));
    }

    @Override
    protected void defineSynchedData() { }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;

        Vec3 start = position();
        Vec3 end = start.add(getDeltaMovement());
        var wall = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        Vec3 nearest = wall.getLocation();
        Entity shooter = getOwner();
        LivingEntity target = null;
        var path = getBoundingBox().expandTowards(nearest.subtract(start)).inflate(0.35);
        for (LivingEntity candidate : level().getEntitiesOfClass(LivingEntity.class, path)) {
            if (candidate == shooter || !candidate.isAlive() || candidate.isSpectator()) continue;
            if (shooter instanceof ServerPlayer sp && AllyCheck.isFriendly(sp, candidate)) continue;
            var hit = LaserDisc.contact(start, nearest, candidate.getBoundingBox());
            if (hit.isPresent()) {
                nearest = hit.get();
                target = candidate;
            }
        }
        setPos(nearest);
        if (target != null) {
            target.hurt(target.damageSources().thrown(this, shooter), damage);
            discard();
            return;
        }
        if (wall.getType() != HitResult.Type.MISS) {
            discard();
            return;
        }
        if (--life <= 0) this.discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", life);
        tag.putFloat("Damage", damage);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Life")) life = tag.getInt("Life");
        if (tag.contains("Damage")) damage = tag.getFloat("Damage");
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    // ---------- Geckolib ----------
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "idle", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
