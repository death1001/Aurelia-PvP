package pvp.spiderman.entity;

import net.minecraft.core.particles.DustParticleOptions;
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
import org.joml.Vector3f;
import pvp.spiderman.AllyCheck;
import pvp.spiderman.SpidermanMod;

import javax.annotation.Nullable;

/** Flight and hit logic. Client geometry uses synchronized shooter and mode. */
public class WebProjectile extends Projectile {

    private static final EntityDataAccessor<Boolean> DATA_STUCK =
            SynchedEntityData.defineId(WebProjectile.class, EntityDataSerializers.BOOLEAN);

    /** 0 = 缓慢蛛丝（Z / 原版蛛丝），1 = 拉取蛛丝（X）。 */
    public static final int MODE_SLOW = 0;
    public static final int MODE_PULL = 1;

    private static final DustParticleOptions CORE =
            new DustParticleOptions(new Vector3f(1.0f, 1.0f, 1.0f), 1.0f);   // 纯白主线
    private static final DustParticleOptions SPARK =
            new DustParticleOptions(new Vector3f(0.92f, 0.95f, 1.0f), 0.6f); // 淡白碎点

    @Nullable private Entity shooter;
    private static final EntityDataAccessor<Integer> SOURCE =
            SynchedEntityData.defineId(WebProjectile.class, EntityDataSerializers.INT);
    public int source() { return Math.abs(entityData.get(SOURCE)); }
    public boolean pulling() { return entityData.get(SOURCE)<0; }
    public boolean stuck() { return entityData.get(DATA_STUCK); }

    private int life = 100;
    private int mode = MODE_SLOW;
    /** 客户端上一次铺粒子时的位置，用于把一 tick 的位移连成不断裂的白线。 */
    @Nullable private Vec3 lastTrail;

    public WebProjectile(EntityType<? extends WebProjectile> type, Level level) {
        super(type, level);
        this.noCulling = true;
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
        if (shooter != null) entityData.set(SOURCE, mode == MODE_PULL ? -shooter.getId() : shooter.getId());
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_STUCK, false);
        entityData.define(SOURCE, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            spawnWhiteTrail();
            return;
        }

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
                pvp.spiderman.network.FxPacket.send(target,
                        mode == MODE_PULL ? pvp.spiderman.network.FxPacket.PULL : pvp.spiderman.network.FxPacket.SLOW,
                        shooter == null ? -1 : shooter.getId());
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

    /** 客户端：沿上一帧到当前位置铺白色粒子蛛丝；粘住后散落少量白点。 */
    private void spawnWhiteTrail() {
        Vec3 cur = position();
        if (this.entityData.get(DATA_STUCK)) {
            for (int i = 0; i < 2; i++) {
                level().addParticle(SPARK,
                        cur.x + (random.nextDouble() - 0.5D) * 0.35D,
                        cur.y + (random.nextDouble() - 0.5D) * 0.35D,
                        cur.z + (random.nextDouble() - 0.5D) * 0.35D,
                        0.0D, 0.015D, 0.0D);
            }
            lastTrail = null;
            return;
        }

        Vec3 prev = lastTrail;
        if (prev == null || prev.distanceToSqr(cur) > 25.0D) {
            prev = cur;
        }
        lastTrail = cur;

        double dx = cur.x - prev.x;
        double dy = cur.y - prev.y;
        double dz = cur.z - prev.z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = Math.max(3, (int) Math.ceil(dist / 0.12D));
        steps = Math.min(24, steps);
        for (int i = 0; i < steps; i++) {
            double t = i / (double) steps;
            double jx = (random.nextDouble() - 0.5D) * 0.07D;
            double jy = (random.nextDouble() - 0.5D) * 0.07D;
            double jz = (random.nextDouble() - 0.5D) * 0.07D;
            level().addParticle(i % 3 == 0 ? CORE : SPARK,
                    prev.x + dx * t + jx,
                    prev.y + dy * t + jy,
                    prev.z + dz * t + jz,
                    0.0D, 0.0D, 0.0D);
        }
    }

    private void stick() {
        this.entityData.set(DATA_STUCK, true);
        this.setDeltaMovement(Vec3.ZERO);
        life = 40; // 粘住后再显示一会儿粒子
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
