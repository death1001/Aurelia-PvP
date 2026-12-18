package arcane;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.NetworkHooks;
import static arcane.Mechanics.*;
import static arcane.S2CCablePacket.State.*;

public final class GrappleHookEntity extends Entity {
    public static final net.minecraft.network.syncher.EntityDataAccessor<Integer> OWNER=net.minecraft.network.syncher.SynchedEntityData.defineId(GrappleHookEntity.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    S2CCablePacket.State state=EXTENDING;
    Vec3 direction=Vec3.ZERO,previous;
    boolean off;
    private double travelled;
    private BlockPos block;
    private int stuck,away,pullTicks;
    public GrappleHookEntity(EntityType<? extends GrappleHookEntity> type,Level level){
        super(type,level);
        setNoGravity(true);
        noPhysics=true;
    }
    @Override protected void defineSynchedData(){entityData.define(OWNER,-1);}
    @Override protected void addAdditionalSaveData(CompoundTag t){t.putDouble("travelled",travelled);}
    @Override protected void readAdditionalSaveData(CompoundTag t){travelled=t.getDouble("travelled");}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return true;}
    private BlockHitResult trace(ServerPlayer p,Vec3 a,Vec3 b){
        return level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
    }
    boolean advance(ServerPlayer p){
        Vec3 eye=p.getEyePosition();
        if(eye.distanceToSqr(position())>MAX_ROPE*MAX_ROPE)return false;
        boolean main=p.getMainHandItem().is(Arcane.GUN.get()),other=p.getOffhandItem().is(Arcane.GUN.get());
        boolean oldOff=off;
        if(main||other){away=0;off=!main||off&&other;}
        else if(state!=PULLING&&++away>10)return false;
        if(state==EXTENDING){
            double step=Mechanics.step(travelled);
            Vec3 next=position().add(direction.scale(step));
            if(eye.distanceToSqr(next)>MAX_ROPE*MAX_ROPE)return false;
            var hit=trace(p,position(),next);
            travelled+=step;
            if(hit.getType()==HitResult.Type.BLOCK){
                block=hit.getBlockPos();
                setPos(hit.getLocation());
                state=LATCHED;
                playSound(SoundEvents.ANVIL_LAND,.32f,1.8f);
                playSound(SoundEvents.AMETHYST_BLOCK_HIT,.9f,1.55f);
                Vec3 v=position().subtract(direction.scale(.13));
                p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,v.x,v.y,v.z,18,.13,.13,.13,.19);
                p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.CHAIN_HIT,SoundSource.PLAYERS,.55f,1.4f);
            }else{
                setPos(next);
                if(travelled>=RANGE)return false;
            }
            Grapples.sync(p,this,state);
            return true;
        }
        if(!level().hasChunkAt(block))return false;
        var check=trace(p,position().subtract(direction.scale(.04)),position().add(direction.scale(.04)));
        if(check.getType()!=HitResult.Type.BLOCK||!check.getBlockPos().equals(block))return false;
        if(oldOff!=off||p.tickCount%20==0)Grapples.sync(p,this,state);
        if(state!=PULLING)return true;
        Vec3 delta=position().subtract(p.position().add(0,p.getBbHeight()*.55,0));
        p.fallDistance=0;
        if(delta.length()<RELEASE){
            p.setDeltaMovement(p.getDeltaMovement().add(0,.42,0));
            p.hurtMarked=true;
            return false;
        }
        if(previous!=null&&previous.distanceToSqr(p.position())<.008)stuck++;else stuck=0;
        previous=p.position();
        if(stuck>=8||++pullTicks>160)return false;
        p.setDeltaMovement(Mechanics.pull(p.getDeltaMovement(),delta));
        p.hurtMarked=true;
        if(pullTicks%7==1){
            p.level().playSound(null,p.blockPosition(),SoundEvents.CHAIN_STEP,SoundSource.PLAYERS,.48f,1.72f);
            p.level().playSound(null,p.blockPosition(),SoundEvents.PHANTOM_FLAP,SoundSource.PLAYERS,.35f,1.45f);
        }
        return true;
    }
}