package pvp.ironman.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pvp.ironman.AllyCheck;
import pvp.ironman.IronManMod;
import pvp.ironman.ability.IronManFx;
import pvp.ironman.ability.SkillActions;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;

/**
 * 横置像素微型导弹（技能3 导弹齐射）：
 *  - 20 格/秒，寿命 3 秒，10 格内短距追踪最近敌人，转向速率约 12°/tick；
 *  - 单目标最多吃 6 发（每发 1.5 点），排除发射者/友方；
 *  - 模型沿 +Z 横置，仅绘制导弹本体，不附加尾迹/爆炸特效。
 */
public class MicroMissile extends Projectile implements GeoEntity {

    public static final double SPEED = 20.0D;
    public static final double HOMING_RANGE = 10.0D;
    private static final double TURN_RATE = 0.22D;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int life = 60; // 3 秒

    public MicroMissile(EntityType<? extends MicroMissile> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public MicroMissile(Level level, Vec3 from, Vec3 velocity, @Nullable Entity shooter) {
        this(IronManMod.MICRO_MISSILE.get(), level);
        this.setPos(from.x, from.y, from.z);
        this.setDeltaMovement(velocity);
        if (shooter != null) setOwner(shooter);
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
        if (level().isClientSide) {
            syncRotation();
            return;
        }
        if (--life <= 0) {
            discard();
            return;
        }

        Entity shooter = getOwner();
        LivingEntity target = findTarget(shooter);
        if (target != null) {
            Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5D, 0)
                    .subtract(position()).normalize();
            Vec3 cur = getDeltaMovement().normalize();
            setDeltaMovement(cur.lerp(aim, TURN_RATE).normalize().scale(SPEED / 20.0D));
        }
        syncRotation();

        Vec3 start = position();
        Vec3 end = start.add(getDeltaMovement());
        var wall = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        Vec3 nearest = wall.getLocation();
        LivingEntity hitTarget = null;
        AABB path = getBoundingBox().expandTowards(nearest.subtract(start)).inflate(0.35);
        for (LivingEntity candidate : level().getEntitiesOfClass(LivingEntity.class, path)) {
            if (candidate == shooter || !candidate.isAlive() || candidate.isSpectator()) continue;
            if (shooter instanceof ServerPlayer sp && AllyCheck.isFriendly(sp, candidate)) continue;
            if (shooter instanceof IronManEntity mob && !mob.canAttack(candidate)) continue;
            var hit = LaserDisc.contact(start, nearest, candidate.getBoundingBox());
            if (hit.isPresent()) {
                nearest = hit.get();
                hitTarget = candidate;
            }
        }
        setPos(nearest);
        if (level() instanceof ServerLevel sl) {
            IronManFx.tickMissileTrail(sl, nearest);
        }
        if (hitTarget != null) {
            // 先检查配额（不计数）；真正扣血成功后再累加，避免无敌帧吞伤害却耗掉命中次数
            if (shooter instanceof ServerPlayer sp
                    && !SkillActions.canMissileHit(sp, hitTarget)) {
                discard();
                return;
            }
            hitTarget.invulnerableTime = 0;
            boolean damaged = hitTarget.hurt(hitTarget.damageSources().thrown(this, shooter),
                    shooter instanceof ServerPlayer ? SkillActions.MISSILE_DAMAGE : 1.5F);
            if (damaged && shooter instanceof ServerPlayer sp) {
                SkillActions.recordMissileHit(sp, hitTarget);
            }
            if (level() instanceof ServerLevel sl) IronManFx.playMissileImpact(sl, nearest);
            discard();
            return;
        }
        if (wall.getType() != HitResult.Type.MISS) {
            if (level() instanceof ServerLevel sl) IronManFx.playMissileImpact(sl, nearest);
            discard();
        }
    }

    @Nullable
    private LivingEntity findTarget(@Nullable Entity shooter) {
        LivingEntity best = null;
        double bestDist = HOMING_RANGE * HOMING_RANGE;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(HOMING_RANGE))) {
            if (e == shooter || !e.isAlive() || e.isSpectator()) continue;
            if (shooter instanceof ServerPlayer sp && AllyCheck.isFriendly(sp, e)) continue;
            if (shooter instanceof IronManEntity mob && !mob.canAttack(e)) continue;
            double d = distanceToSqr(e);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", life);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Life")) life = tag.getInt("Life");
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "idle", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
