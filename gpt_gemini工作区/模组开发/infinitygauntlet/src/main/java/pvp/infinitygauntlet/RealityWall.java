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
    private UUID owner; private long scope,expires;
    public RealityWall(EntityType<? extends RealityWall> type,Level w){super(type,w);noPhysics=true;}
    @Override protected void defineSynchedData(){entityData.define(ALONG_X,true);}
    public boolean alongX(){return entityData.get(ALONG_X);}
    static AABB box(Vec3 p,boolean x){
        double a=x?WIDTH/2:.085,b=x?.085:WIDTH/2;
        return new AABB(p.x-a,p.y,p.z-b,p.x+a,p.y+HEIGHT,p.z+b);
    }
    static RealityWall create(ServerPlayer p,Vec3 at,boolean x){
        var w=new RealityWall(Gauntlet.WALL.get(),p.serverLevel());w.owner=p.getUUID();
        w.scope=BattleBridge.scope(p);w.expires=Snap.now(p)+Settings.REALITY_TICKS.get();
        w.entityData.set(ALONG_X,x);w.setPos(at); w.setBoundingBox(box(at,x));return w;
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> k){super.onSyncedDataUpdated(k);if(k==ALONG_X)setBoundingBox(box(position(),alongX()));}
    @Override public void tick(){
        super.tick();setBoundingBox(box(position(),alongX()));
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
