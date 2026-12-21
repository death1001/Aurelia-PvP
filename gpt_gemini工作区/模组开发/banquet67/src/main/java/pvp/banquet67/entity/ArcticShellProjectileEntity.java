package pvp.banquet67.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pvp.banquet67.Banquet67Mod;
import pvp.banquet67.domain.DomainManager;

/**
 * 右键抛出的北极贝投掷物：靠近所属宴席核心 <= 2.0 格时直接击碎领域；落地未命中则还原为可拾取物品。
 */
public class ArcticShellProjectileEntity extends ThrowableItemProjectile {
    public ArcticShellProjectileEntity(EntityType<? extends ThrowableItemProjectile> type, Level level) {
        super(type, level);
    }

    public ArcticShellProjectileEntity(Level level, LivingEntity shooter) {
        super(Banquet67Mod.ARCTIC_SHELL_PROJECTILE.get(), shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Banquet67Mod.ARCTIC_SHELL.get();
    }

    @Override
    public void tick() {
        if (!level().isClientSide && DomainManager.expired(getItem())) {
            discard();
            return;
        }
        super.tick();
        if (isRemoved()) return;
        if (level().isClientSide) {
            double t = tickCount * 1.3;
            level().addParticle(ParticleTypes.SNOWFLAKE, getX() + Math.cos(t)*.18, getY() + Math.sin(t)*.18, getZ(), 0, .01, 0);
            level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), 0, 0, 0);
            return;
        }
        if (DomainManager.tryBreakByArcticShell(level(), this.position(), getItem())) {
            this.discard();
        }
    }

    @Override
    protected void onHit(HitResult result) {
        if (level() instanceof net.minecraft.server.level.ServerLevel server) {
            Vec3 hit = result.getLocation();
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                    hit.x, hit.y, hit.z, 9, .16, .16, .16, .09);
        }
        super.onHit(result);
        if (level().isClientSide) return;
        if (DomainManager.tryBreakByArcticShell(level(), result.getLocation(), getItem())) {
            this.discard();
            return;
        }
        // 未砸中核心则掉落回地面，避免玩家浪费北极贝
        ItemEntity drop = new ItemEntity(level(), getX(), getY(), getZ(), getItem().copyWithCount(1));
        drop.setGlowingTag(true);
        drop.setPickUpDelay(10);
        level().addFreshEntity(drop);
        this.discard();
    }
}
