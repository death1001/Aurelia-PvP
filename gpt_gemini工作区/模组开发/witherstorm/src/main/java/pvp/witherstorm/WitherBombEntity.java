package pvp.witherstorm;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.particles.ParticleTypes;
import static pvp.witherstorm.StormSkills.*;

public final class WitherBombEntity extends ThrowableProjectile {
    private StormSkills state;
    WitherBombEntity(EntityType<? extends WitherBombEntity> type,Level level) { super(type,level); }
    WitherBombEntity(StormSkills s) {
        super(WitherStormMod.BOMB.get(),s.player,s.level);
        state=s;
        var v=s.player.getLookAngle();
        shoot(v.x,v.y+LIFT,v.z,SPEED,0);
    }
    @Override protected void defineSynchedData() {}
    @Override protected float getGravity() { return GRAVITY; }
    @Override protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && (!(e instanceof LivingEntity living) || state==null || state.enemy(living));
    }
    @Override protected void onHit(HitResult hit) {
        if (!level().isClientSide && !isRemoved()) {
            discard();
            state.explode(hit.getLocation());
        }
    }
    @Override public void tick() {
        if (!level().isClientSide && (state==null || tickCount>BOMB_LIFE ||
            !WitherStormManager.valid(state.player,state))) {
            discard();
            return;
        }
        super.tick();
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.SMOKE,getX(),getY(),getZ(),0,0,0);
            level().addParticle(ParticleTypes.REVERSE_PORTAL,getX(),getY(),getZ(),0,.02,0);
        }
    }
}
