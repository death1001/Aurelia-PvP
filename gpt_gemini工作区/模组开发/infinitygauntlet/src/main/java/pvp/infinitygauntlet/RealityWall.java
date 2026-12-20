package pvp.infinitygauntlet;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.NetworkHooks;

/** Projectile-only finite plane: no block edits, player collision, AI push or save persistence. */
public final class RealityWall extends Entity {
    public static final float WIDTH=3.2f,HEIGHT=2.7f;
    private static final EntityDataAccessor<Boolean> ALONG_X=SynchedEntityData.defineId(RealityWall.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> END=SynchedEntityData.defineId(RealityWall.class,EntityDataSerializers.LONG);
    public long remaining(){return entityData.get(END)-level().getGameTime();}
    private UUID owner; private long scope,expires;
    public RealityWall(EntityType<? extends RealityWall> type,Level w){super(type,w);noPhysics=true;}
    @Override protected void defineSynchedData(){entityData.define(ALONG_X,true);entityData.define(END,0L);}
    public boolean alongX(){return entityData.get(ALONG_X);}
    static AABB box(Vec3 p,boolean x){
        double a=x?WIDTH/2:.085,b=x?.085:WIDTH/2;
        return new AABB(p.x-a,p.y,p.z-b,p.x+a,p.y+HEIGHT,p.z+b);
    }
    static RealityWall create(ServerPlayer p,Vec3 at,boolean x){
        var w=new RealityWall(Gauntlet.WALL.get(),p.serverLevel());w.owner=p.getUUID();
        w.scope=BattleBridge.scope(p);w.expires=Snap.now(p)+Settings.REALITY_TICKS.get();
        w.entityData.set(END,w.expires);
        w.entityData.set(ALONG_X,x);w.setPos(at); w.setBoundingBox(box(at,x));return w;
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> k){super.onSyncedDataUpdated(k);if(k==ALONG_X)setBoundingBox(box(position(),alongX()));}
    private static final net.minecraft.core.particles.DustColorTransitionOptions EDGE=
        new net.minecraft.core.particles.DustColorTransitionOptions(new org.joml.Vector3f(.94f,.28f,.4f),
            new org.joml.Vector3f(1,.72f,.86f),1.15f);
    private void edgeParticles(){
        double f=tickCount%40/40.0;
        for(int i=0;i<4;i++){
            double x=WIDTH*(i==0?f-.5:i==1?.5:i==2?.5-f:-.5);
            double y=HEIGHT*(i==0?0:i==1?f:i==2?1:1-f);
            Vec3 p=position().add(alongX()?x:0,y,alongX()?0:x);
            level().addParticle(EDGE,p.x,p.y,p.z,0,.012,0);
            if(i==tickCount/4%4)level().addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,p.x,p.y,p.z,0,.024,0);
        }
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide && tickCount%4==0)edgeParticles();
        setBoundingBox(box(position(),alongX()));
        if(level() instanceof ServerLevel w){
            var p=owner==null?null:w.getServer().getPlayerList().getPlayer(owner);
            if(p==null || p.level()!=w || !p.isAlive() || p.isSpectator() || Snap.now(p)>=expires || BattleBridge.scope(p)!=scope)discard();
        }
    }
    @Override public boolean canBeHitByProjectile(){return !isRemoved();}
    @Override public boolean isPickable(){return false;}
    @Override public boolean canBeCollidedWith(){return false;}
    @Override protected void readAdditionalSaveData(CompoundTag tag){}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
}
