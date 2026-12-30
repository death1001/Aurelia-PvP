package pvp.eclipseking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraft.world.damagesource.DamageSource;

/** Fictional magical cinder projectile; never explodes, never becomes an item, cannot hit bystanders. */
public final class RoyalBolt extends ThrowableItemProjectile {
    public RoyalBolt(EntityType<? extends RoyalBolt> type,Level w){super(type,w);}
    @Override protected Item getDefaultItem(){return Items.FIRE_CHARGE;}
    @Override protected float getGravity(){return 0;}
    static void fire(RoyalRetainer unit,ServerPlayer player,LivingEntity target){
        if(!Retainers.target(player,target)||unit.level().isClientSide)return;
        RoyalBolt bolt=EclipseKing.RETAINER_BOLT.get().create(unit.level());if(bolt==null)return;
        bolt.setOwner(unit);Vec3 look=unit.getLookAngle(),o=unit.position().add(0,1.40,0).add(look.scale(.38));bolt.setPos(o.x,o.y,o.z);
        Vec3 aim=target.position().add(0,target.getBbHeight()*.52,0).subtract(o);if(aim.lengthSqr()<.01)return;
        bolt.shoot(aim.x,aim.y,aim.z,1.35f,0);if(unit.level().addFreshEntity(bolt))KingSounds.guard((net.minecraft.server.level.ServerLevel)unit.level(),o,true);
    }
    private ServerPlayer monarch(){return getOwner() instanceof RoyalRetainer r?Retainers.owner(r):null;}
    @Override public void tick(){if(!level().isClientSide&&(tickCount>30||monarch()==null)){discard();return;}super.tick();}
    @Override protected boolean canHitEntity(Entity e){ServerPlayer p=monarch();return p!=null&&e instanceof LivingEntity l&&Retainers.target(p,l)&&super.canHitEntity(e);}
    static void sparks(net.minecraft.server.level.ServerLevel world,Vec3 at){
        KingSounds.guard(world,at,false);
        world.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,at.x,at.y,at.z,4,.12,.13,.12,.13);
        world.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1,.31f,.035f),.92f),at.x,at.y,at.z,4,.17,.16,.17,.04);
    }
    @Override protected void onHitEntity(EntityHitResult hit){
        ServerPlayer p=monarch();if(!level().isClientSide&&p!=null&&hit.getEntity() instanceof LivingEntity v&&Retainers.target(p,v)){
            DamageSource src=new DamageSource(level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(RoyalRetainer.BOLT),this,p);
            v.hurt(src,(float)Retainers.RANGED);
        }
        if(!level().isClientSide){sparks((net.minecraft.server.level.ServerLevel)level(),hit.getLocation());discard();}
    }
    @Override protected void onHitBlock(BlockHitResult hit){if(!level().isClientSide){sparks((net.minecraft.server.level.ServerLevel)level(),hit.getLocation());discard();}}
}
