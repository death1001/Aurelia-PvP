package pvp.joker.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import pvp.joker.network.ShowCue;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import pvp.joker.AllyCheck;
import pvp.joker.JokerMod;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;

/**
 * 飞牌投射物（Geckolib 立体扑克牌模型 + 自转动画）：
 *  - 极高速（60 格/秒），无重力、无空气阻力，50 米内几乎笔直不下坠；
 *  - 命中实体造成伤害 + 击退（技能2）；排除发射者/友方。
 */
public class CardProjectile extends Projectile implements GeoEntity {

    private static final EntityDataAccessor<Boolean> DATA_STUCK =
            SynchedEntityData.defineId(CardProjectile.class, EntityDataSerializers.BOOLEAN);

    /** 飞行速度（格/秒）：60，50 米内 ~0.83 秒到达，几乎无下坠。 */
    public static final double SPEED = 60.0D;

    public static final int MODE_DAMAGE = 2;   // 技能2：伤害卡牌
    public static final int MODE_SLOW = 0;     // 兼容旧
    public static final int MODE_PULL = 1;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public int suit() { return getUUID().hashCode() & 3; }
    public boolean stuck() { return entityData.get(DATA_STUCK); }

    private int life = 100;      // 5 秒
    private int mode = MODE_DAMAGE;

    public CardProjectile(EntityType<? extends CardProjectile> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public CardProjectile(Level level, double x, double y, double z,
                         Vec3 velocity, @Nullable Entity shooter) {
        this(level, new Vec3(x, y, z), velocity, shooter, MODE_DAMAGE);
    }

    public CardProjectile(Level level, Vec3 from, Vec3 velocity,
                         @Nullable Entity shooter, int mode) {
        this(JokerMod.WEB.get(), level);
        this.setPos(from.x, from.y, from.z);
        this.setDeltaMovement(velocity);
        if (shooter!=null) setOwner(shooter);
        this.mode = mode;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_STUCK, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (!stuck()) {
            Vec3 start=position(), end=start.add(getDeltaMovement());
            var wall=level().clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
            Vec3 nearest=wall.getLocation();
            Entity shooter=getOwner();
            LivingEntity target=null;
            var path=getBoundingBox().expandTowards(nearest.subtract(start)).inflate(.3);
            for (LivingEntity candidate:level().getEntitiesOfClass(LivingEntity.class,path)) {
                if (candidate==shooter || !candidate.isAlive() || candidate.isSpectator()) continue;
                if (shooter instanceof net.minecraft.server.level.ServerPlayer sp && AllyCheck.isFriendly(sp,candidate)) continue;
                var hit=CardSweep.contact(start,nearest,candidate.getBoundingBox());
                if (hit.isPresent()) {
                    nearest=hit.get();
                    target=candidate;
                }
            }
            setPos(nearest);
            if (target!=null) {
                if (mode == MODE_DAMAGE) {
                    DamageSource src = target.damageSources().thrown(this, shooter);
                    target.hurt(src, 6.0F);
                    // 击退
                    Vec3 kb = this.getDeltaMovement().normalize().scale(0.8D);
                    target.setDeltaMovement(kb.x, Math.max(0.3D, kb.y), kb.z);
                    target.hurtMarked = true;
                } else if (mode == MODE_PULL && shooter != null) {
                    Vec3 pull = shooter.position().add(0, shooter.getEyeHeight() * 0.5, 0)
                            .subtract(target.position()).normalize().scale(1.4D);
                    target.setDeltaMovement(pull.x, Math.max(0.32D, pull.y), pull.z);
                    target.hurtMarked = true;
                } else {
                    target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                }
                ShowCue.send(this,ShowCue.HIT,nearest,suit());
                discard();
                return;
            }
            if (wall.getType()!=HitResult.Type.MISS) {
                ShowCue.send(this,ShowCue.WALL,nearest,suit());
                stick();
                return;
            }
        }

        if (--life <= 0) this.discard();
    }

    private void stick() {
        this.entityData.set(DATA_STUCK, true);
        this.setDeltaMovement(Vec3.ZERO);
        life = 20;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", life);
        tag.putBoolean("Stuck",stuck());
        tag.putInt("Mode", mode);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_STUCK,tag.getBoolean("Stuck"));
        if (tag.contains("Life")) life = tag.getInt("Life");
        if (tag.contains("Mode")) mode = tag.getInt("Mode");
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    // ---------- Geckolib ----------
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "spin", 0, state ->
                state.setAndContinue(software.bernie.geckolib.core.animation.RawAnimation.begin()
                        .thenLoop("spin"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
