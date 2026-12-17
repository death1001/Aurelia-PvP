package starbroom;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class MagicBroomEntity extends Entity {
    static final String KEY="magicbroom.ride", GRACE="magicbroom.grace";
    private static final EntityDataAccessor<Byte> BANK=SynchedEntityData.defineId(MagicBroomEntity.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> CLIMB=SynchedEntityData.defineId(MagicBroomEntity.class,EntityDataSerializers.BYTE);
    UUID owner;
    private ItemStack held=ItemStack.EMPTY;
    private int steps,lastInput=-20;
    private Vec3 destination=Vec3.ZERO;
    private float targetYaw,targetPitch,health=12;
    public float bank,previousBank;
    public int forward,side,lift;
    public MagicBroomEntity(EntityType<? extends MagicBroomEntity> type,Level level){
        super(type,level);
        setNoGravity(true);
    }
    @Override protected void defineSynchedData(){
        entityData.define(BANK,(byte)0);
        entityData.define(CLIMB,(byte)0);
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public LivingEntity getControllingPassenger(){return getFirstPassenger() instanceof Player p?p:null;}
    @Override protected boolean canAddPassenger(Entity e){return !isVehicle()&&e.getUUID().equals(owner);}
    @Override public double getPassengersRidingOffset(){return .35;}
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity rider){return position();}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public boolean isPickable(){return isAlive();}
    @Override public boolean hurt(DamageSource source,float amount){
        if(isInvulnerableTo(source)||isRemoved()||amount<=0||hasPassenger(source.getEntity()))return false;
        if(!level().isClientSide&&(health-=amount)<=0)discard();
        return true;
    }
    void store(ServerPlayer rider,ItemStack stack){
        held=stack.copy();
        CompoundTag tag=new CompoundTag();
        tag.putUUID("Vehicle",getUUID());
        tag.put("Stack",held.save(new CompoundTag()));
        rider.getPersistentData().put(KEY,tag);
    }
    // Only the player journal can authorize a return. The vehicle is never saved in chunks.
    static void recover(ServerPlayer p,MagicBroomEntity source,boolean drop){
        var data=p.getPersistentData();
        if(!data.contains(KEY))return;
        var tag=data.getCompound(KEY);
        if(source!=null&&(!tag.hasUUID("Vehicle")||!source.getUUID().equals(tag.getUUID("Vehicle"))))return;
        ItemStack item=source!=null&&!source.held.isEmpty()?source.held:ItemStack.of(tag.getCompound("Stack"));
        if(item.isEmpty())return;
        data.remove(KEY);
        if(source!=null)source.held=ItemStack.EMPTY;
        data.putLong(GRACE,p.level().getGameTime()+60);
        p.fallDistance=0;
        if(!drop){
            if(p.getMainHandItem().isEmpty())p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,item);
            else if(p.getInventory().getFreeSlot()!=-1)p.getInventory().placeItemBackInInventory(item);
            else {
                var dropped=p.drop(item,false);
                if(dropped!=null){
                    dropped.setTarget(p.getUUID());
                    dropped.setNoPickUpDelay();
                    dropped.setDeltaMovement(Vec3.ZERO);
                }
            }
        } else p.drop(item,false);
        p.level().playSound(null,p.blockPosition(),SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,.65f,.84f);
    }
    static boolean protectedFromFall(ServerPlayer p){
        return p.getVehicle() instanceof MagicBroomEntity||p.getPersistentData().getLong(GRACE)>p.level().getGameTime();
    }
    @Override protected void removePassenger(Entity passenger){
        super.removePassenger(passenger);
        if(passenger instanceof ServerPlayer p)recover(p,this,false);
    }
    @Override public void remove(RemovalReason reason){
        if(getFirstPassenger() instanceof ServerPlayer p)recover(p,this,false);
        super.remove(reason);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag){
        if(!held.isEmpty())tag.put("Broom",held.save(new CompoundTag()));
        if(owner!=null)tag.putUUID("Owner",owner);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){
        held=ItemStack.of(tag.getCompound("Broom"));
        if(tag.hasUUID("Owner"))owner=tag.getUUID("Owner");
    }
    void acceptInput(byte f,byte s,byte up){
        lastInput=tickCount;
        entityData.set(BANK,s);
        float pitch=getControllingPassenger().getXRot();
        entityData.set(CLIMB,(byte)Mth.clamp(Math.round(pitch*f-up*32),-55,55));
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int count,boolean teleport){
        if(isControlledByLocalInstance())return;
        destination=new Vec3(x,y,z);
        targetYaw=yaw;
        targetPitch=pitch;
        steps=3;
        if(position().distanceToSqr(destination)>100)steps=1;
    }
    @Override public void tick(){
        super.tick();
        fallDistance=0;
        var rider=getControllingPassenger();
        if(!level().isClientSide){
            if(rider==null||!rider.getUUID().equals(owner)||!rider.isAlive()){discard();return;}
            rider.fallDistance=0;
            if(tickCount-lastInput>10){entityData.set(BANK,(byte)0);entityData.set(CLIMB,(byte)0);}
            return;
        }
        previousBank=bank;
        float oldYaw=getYRot();
        boolean local=rider!=null&&isControlledByLocalInstance();
        if(local){
            steps=0;
            float yaw=rider.getYRot();
            setYRot(Mth.rotLerp(.48f,getYRot(),yaw));
            Vec3 v=Flight.step(getDeltaMovement(),yaw,rider.getXRot(),forward,side,lift);
            if(!level().hasChunkAt(blockPosition().offset((int)Math.signum(v.x)*3,0,(int)Math.signum(v.z)*3)))v=Vec3.ZERO;
            if(getY()+v.y>level().getMaxBuildHeight()-2&&v.y>0||getY()+v.y<level().getMinBuildHeight()&&v.y<0)
                v=new Vec3(v.x,0,v.z);
            setDeltaMovement(v);
            move(MoverType.SELF,v);
            setXRot(Mth.lerp(.32f,getXRot(),(float)(-v.y*20)));
        }else if(steps>0){
            float f=1f/steps--;
            setPos(position().lerp(destination,f));
            setYRot(Mth.rotLerp(f,getYRot(),targetYaw));
            setXRot(Mth.lerp(f,getXRot(),targetPitch*.8f+entityData.get(CLIMB)*.2f));
        }
        float turn=Mth.wrapDegrees(getYRot()-oldYaw);
        bank=Mth.lerp(.3f,bank,Mth.clamp((local?side:entityData.get(BANK))*19-turn*.85f,-33,33));
    }
}