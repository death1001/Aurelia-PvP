package pvp.banquet67.entity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import pvp.banquet67.Banquet67Mod;
import pvp.banquet67.domain.BanquetRules;
import pvp.banquet67.domain.DomainManager;

import java.util.UUID;

/**
 * 红肠投掷物：棕红色粒子尾迹，命中有效敌对目标造成 3 点伤害 + 3 秒缓慢 I。
 */
public class SausageProjectileEntity extends ThrowableItemProjectile {
    private static final DustParticleOptions TRAIL = new DustParticleOptions(new Vector3f(0.62F, 0.16F, 0.14F), 1.0F);
    @Nullable
    private UUID domainId;
    private int age = 0;

    public SausageProjectileEntity(EntityType<? extends ThrowableItemProjectile> type, Level level) {
        super(type, level);
    }

    public void bindDomain(UUID domainId) {
        this.domainId = domainId;
    }

    @Override
    protected Item getDefaultItem() {
        return Banquet67Mod.SAUSAGE_PROJECTILE_ITEM.get();
    }

    @Override
    protected float getGravity() {
        return 0.025F;
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        if (level().isClientSide) {
            level().addParticle(TRAIL, getX(), getY(), getZ(), 0, 0, 0);
        } else if (age > 90 || (domainId != null && !DomainManager.isDomainActive(domainId))) {
            this.discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (level().isClientSide) return;
        Entity e = result.getEntity();
        if (e instanceof LivingEntity target && domainId != null
                && DomainManager.isValidTargetForDomain(domainId, target)) {
            target.hurt(level().damageSources().thrown(this, getOwner()), DomainManager.projectileDamage(domainId, target, BanquetRules.SAUSAGE_DAMAGE));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BanquetRules.PROJECTILE_SLOW_TICKS, 0));
            if (target instanceof ServerPlayer sp) {
                DomainManager.sendThrottledActionBar(domainId, sp, "hit_slow",
                        "§c【被红肠命中】受到伤害并减速！", 40);
            }
            this.discard();
        }
    }

    @Override
    protected void onHit(HitResult result) {
        if (level() instanceof net.minecraft.server.level.ServerLevel server) {
            Vec3 hit = result.getLocation();
            pvp.banquet67.StageAudio.play(server, hit, "sausage", .45F, 1F);
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                    hit.x, hit.y, hit.z, 9, .16, .16, .16, .09);
        }
        super.onHit(result);
        if (!level().isClientSide && result.getType() == HitResult.Type.BLOCK) {
            this.discard();
        }
    }
}
