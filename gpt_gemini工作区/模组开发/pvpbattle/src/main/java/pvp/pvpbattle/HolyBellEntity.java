package pvp.pvpbattle;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** A stationary, hit-testable ordinary living target so native melee combos can break it. */
public final class HolyBellEntity extends Mob {
    private static final EntityDataAccessor<Integer> END=SynchedEntityData.defineId(HolyBellEntity.class,EntityDataSerializers.INT);
    public HolyBellEntity(EntityType<? extends Mob> type,Level world){super(type,world);setNoAi(true);setNoGravity(true);xpReward=0;}
    public static AttributeSupplier.Builder attributes(){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,HolyBellRules.BREAK_HP)
        .add(Attributes.KNOCKBACK_RESISTANCE,1).add(Attributes.MOVEMENT_SPEED,0).add(Attributes.FOLLOW_RANGE,0);}
    @Override protected void registerGoals(){}
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(END,0);}
    void arm(){entityData.set(END,(int)(level().getGameTime()+HolyBellRules.LIFETIME));setHealth(getMaxHealth());}
    public int getRemainingTicks(){int ticks=entityData.get(END)-(int)level().getGameTime();return Math.max(0,Math.min(HolyBellRules.LIFETIME,ticks));}
    public float getFieldRadius(){return HolyBellRules.RADIUS;}
    @Override public boolean removeWhenFarAway(double distance){return false;}
    @Override public boolean canBeLeashed(Player p){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public void push(double x,double y,double z){}
    @Override public void travel(Vec3 movement){setDeltaMovement(Vec3.ZERO);}
    @Override public void tick(){setDeltaMovement(Vec3.ZERO);super.tick();setDeltaMovement(Vec3.ZERO);}
    @Override public boolean hurt(DamageSource source,float amount){
        if(level().isClientSide||!HolyBell.canDamage(this,source)||!Float.isFinite(amount)||amount<=0)return false;
        boolean hit=super.hurt(source,amount);
        if(hit&&isDeadOrDying())HolyBell.broken(this);
        return hit;
    }
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
}
