package pvp.banquet67.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import pvp.banquet67.Banquet67Mod;
import pvp.banquet67.domain.BanquetRules;
import pvp.banquet67.domain.DomainManager;

import java.util.UUID;

/**
 * MJ 分身实体：领域内随机瞬移并锁定敌对目标交替发射牛奶/红肠投掷物，存活 5 秒自动销毁。
 */
public class MjCloneEntity extends Performer {

    @Nullable
    private UUID domainId;
    private int lifeTicks = BanquetRules.CLONE_LIFETIME_TICKS;
    private LivingEntity tracked;
    private boolean finale;
    private int actionTick = 0;
    private boolean shootMilkNext = true;

    public MjCloneEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
    }

    private void serverBurst() {
        if (level() instanceof ServerLevel server)
            server.sendParticles(ParticleTypes.FIREWORK, getX(), getY() + 1, getZ(), 10, .3, .45, .3, .04);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D);
    }

    public void bindDomain(UUID domainId, int lifetimeTicks) {
        this.domainId = domainId;
        this.lifeTicks = lifetimeTicks;
        this.finale = lifetimeTicks == BanquetRules.FINISHER_DURATION_TICKS;
    }

    @Nullable
    public UUID getDomainId() {
        return domainId;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (tickCount % 4 == 0) {
                double t = tickCount * .32;
                level().addParticle(ParticleTypes.REVERSE_PORTAL, getX()+.42*Math.cos(t),
                        getY()+.2, getZ()+.42*Math.sin(t), 0, .04, 0);
            }
            return;
        }

        lifeTicks--;
        actionTick++;
        if (lifeTicks == 0) {
            serverBurst();
        } else if (lifeTicks <= 12) {
            perform(Action.COLLAPSE);
        } else if (actionTick == 1 || actionTick % 22 == 17) {
            perform(Action.IDLE);
        }
        if (lifeTicks <= 0 || domainId == null || !DomainManager.isDomainActive(domainId)) {
            this.discard();
            return;
        }

        if (!(level() instanceof ServerLevel serverLevel)) return;
        if (actionTick == 1 || (actionTick + getId()) % 5 == 0 || actionTick % 22 == 10) {
            tracked = DomainManager.findNearestTarget(domainId, position());
        }
        LivingEntity target = tracked;
        if (target != null && (!target.isAlive() || target.level() != level()
                || !DomainManager.isPositionInside(domainId,target.getX(),target.getY(),target.getZ()))) tracked = target = null;
        if (target == null) return;

        // 面向目标
        Vec3 diff = target.getEyePosition().subtract(this.getEyePosition());
        float yaw = (float) (Math.atan2(diff.z, diff.x) * (180.0D / Math.PI)) - 90.0F;
        this.setYRot(yaw);
        this.yHeadRot = yaw;
        this.yBodyRot = yaw;

        // Short collision-aware dash. No contact damage or change to the projectile cadence.
        if (finale && actionTick <= 11) {
            Vec3 horizontal = new Vec3(diff.x, 0, diff.z);
            double distance = horizontal.length();
            if (distance > 2.2) {
                Vec3 v = horizontal.scale(Math.min(.55, distance-2.2)/distance);
                if (DomainManager.isPositionInside(domainId,getX()+v.x,getY(),getZ()+v.z)
                        && level().noCollision(this,getBoundingBox().move(v))) {
                    setDeltaMovement(v.x,getDeltaMovement().y,v.z);
                    hasImpulse = true;
                }
            }
        }
        // 每 25 ticks 随机瞬移到目标附近 4~8 格
        if (actionTick % 25 == 0) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double dist = 4.0D + random.nextDouble() * 4.0D;
            double nx = target.getX() + Math.cos(angle) * dist;
            double nz = target.getZ() + Math.sin(angle) * dist;
            double ny = target.getY();
            if (DomainManager.isPositionInside(domainId, nx, ny, nz)) {
                serverLevel.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.0, getZ(), 10, 0.3, 0.6, 0.3, 0.1);
                if (lifeTicks > 12) perform(Action.BLINK);
                for (int j = 0; j < 12; j++) {
                    double a = Math.PI * j / 6;
                    serverLevel.sendParticles(ParticleTypes.END_ROD, nx+.61*Math.cos(a), ny+.04,
                            nz+.61*Math.sin(a), 1, 0, .04, 0, .025);
                }
                this.teleportTo(nx, ny, nz);
                pvp.banquet67.StageAudio.play(serverLevel, position(), "blink", .48F, 1.34F);
                serverLevel.sendParticles(ParticleTypes.PORTAL, nx, ny + 1.0, nz, 10, 0.3, 0.6, 0.3, 0.1);
            }
        }

        // 每 22 ticks 交替发射牛奶 / 红肠投掷物
        if (actionTick % 22 == 10) {
            if (lifeTicks > 12) perform(Action.SERVE);
            pvp.banquet67.StageAudio.play(serverLevel, position(), "serve", .27F, 1.12F);
            Vec3 from = this.getEyePosition();
            Vec3 dir = target.getEyePosition().subtract(from).normalize();
            if (shootMilkNext) {
                MilkProjectileEntity milk = new MilkProjectileEntity(Banquet67Mod.MILK_PROJECTILE.get(), serverLevel);
                milk.setPos(from.x, from.y, from.z);
                milk.bindDomain(domainId);
                milk.setDeltaMovement(dir.scale(1.25D));
                serverLevel.addFreshEntity(milk);
                DomainManager.trackProjectile(domainId, milk.getUUID());
            } else {
                SausageProjectileEntity sausage = new SausageProjectileEntity(Banquet67Mod.SAUSAGE_PROJECTILE.get(), serverLevel);
                sausage.setPos(from.x, from.y, from.z);
                sausage.bindDomain(domainId);
                sausage.setDeltaMovement(dir.scale(1.35D));
                serverLevel.addFreshEntity(sausage);
                DomainManager.trackProjectile(domainId, sausage.getUUID());
            }
            shootMilkNext = !shootMilkNext;
        }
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
        tag.putInt("LifeTicks", lifeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("BanquetDomainId")) domainId = tag.getUUID("BanquetDomainId");
        if (tag.contains("LifeTicks")) lifeTicks = tag.getInt("LifeTicks");
    }

}
