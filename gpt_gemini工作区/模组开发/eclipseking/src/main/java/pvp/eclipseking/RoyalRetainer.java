package pvp.eclipseking;

import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;
import java.util.*;

/** Short-lived virtual guard. Attacks are real server-owned damage, not client particle hits. */
public final class RoyalRetainer extends PathfinderMob implements OwnableEntity,GeoEntity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER=SynchedEntityData.defineId(RoyalRetainer.class,EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> RANGED=SynchedEntityData.defineId(RoyalRetainer.class,EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation IDLE=RawAnimation.begin().thenLoop("animation.cinder_warden.idle"),
        WALK=RawAnimation.begin().thenLoop("animation.cinder_warden.walk"),
        CLEAVE=RawAnimation.begin().thenPlay("animation.cinder_warden.cleave"),
        SHOOT=RawAnimation.begin().thenPlay("animation.cinder_warden.cast");
    static final net.minecraft.resources.ResourceKey<DamageType> CUT=key("retainer_melee"), BOLT=key("retainer_bolt");
    private static net.minecraft.resources.ResourceKey<DamageType> key(String id){return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,new ResourceLocation(EclipseKing.ID,id));}
    static boolean fromGuard(DamageSource src){return src.is(CUT)||src.is(BOLT);}
    private int cleaveStart=-100;
    public int bladeAge(){return tickCount-cleaveStart;}
    @Override public void handleEntityEvent(byte code){
        if(code==77){cleaveStart=tickCount;return;}
        super.handleEntityEvent(code);
    }
    private LivingEntity focus;
    private int windup,delay;
    private boolean shooting;
    public RoyalRetainer(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setPersistenceRequired();setCanPickUpLoot(false);xpReward=0;}
    static AttributeSupplier.Builder attributes(){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,Retainers.HEALTH).add(Attributes.ATTACK_DAMAGE,Retainers.MELEE).add(Attributes.MOVEMENT_SPEED,.29).add(Attributes.FOLLOW_RANGE,36);}
    void initialize(ServerPlayer p){
        entityData.set(OWNER,Optional.of(p.getUUID()));
        setHealth((float)Retainers.HEALTH);setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.NETHERITE_SWORD));setDropChance(EquipmentSlot.MAINHAND,0);
    }
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(OWNER,Optional.empty());entityData.define(RANGED,false);}
    @Override public UUID getOwnerUUID(){return entityData.get(OWNER).orElse(null);}
    public boolean isRanged(){return entityData.get(RANGED);}
    @Override public boolean isAlliedTo(Entity e){return e!=null&&(Objects.equals(getOwnerUUID(),e.getUUID())||e instanceof RoyalRetainer r&&Objects.equals(getOwnerUUID(),r.getOwnerUUID())||super.isAlliedTo(e));}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar c){
        c.add(new AnimationController<>(this,"main",3,state->state.setAndContinue(state.isMoving()?WALK:IDLE)).triggerableAnim("cleave",CLEAVE).triggerableAnim("cast",SHOOT));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    @Override public boolean hurt(DamageSource src,float amount){
        if(level().isClientSide)return false;
        ServerPlayer owner=Retainers.owner(this);if(owner==null)return false;
        Entity a=src.getEntity();if(a instanceof Projectile shot)a=shot.getOwner();
        if(a!=null&&(isAlliedTo(a)||a instanceof LivingEntity l&&!Retainers.target(owner,l)))return false;
        return super.hurt(src,amount);
    }
    @Override protected void dropCustomDeathLoot(DamageSource src,int looting,boolean recentlyHit){}
    @Override protected void dropEquipment(){}
    @Override protected net.minecraft.resources.ResourceLocation getDefaultLootTable(){return net.minecraft.world.level.storage.loot.BuiltInLootTables.EMPTY;}
    private static boolean reachable(RoyalRetainer u,LivingEntity v){return v!=null&&u.hasLineOfSight(v);}
    private boolean valid(ServerPlayer p,LivingEntity t){return t!=null&&Retainers.target(p,t)&&t.distanceToSqr(p)<=Retainers.FOLLOW*Retainers.FOLLOW&&distanceToSqr(t)<=Retainers.FOLLOW*Retainers.FOLLOW;}
    private LivingEntity choose(ServerPlayer p){
        return level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(Retainers.FOLLOW,10,Retainers.FOLLOW),v->valid(p,v)).stream().min(Comparator.comparingDouble(v->distanceToSqr(v)+(hasLineOfSight(v)?0:25))).orElse(null);
    }
    private void face(LivingEntity t){getLookControl().setLookAt(t,45,30);double dx=t.getX()-getX(),dz=t.getZ()-getZ();setYRot((float)Math.toDegrees(Math.atan2(-dx,dz)));yBodyRot=getYRot();}
    @Override public void tick(){
        super.tick();if(level().isClientSide||!isAlive())return;
        ServerPlayer p=Retainers.owner(this);if(p==null||distanceToSqr(p)>48*48){discard();return;}
        if(delay>0)delay--;
        if(windup>0){
            if(!valid(p,focus)){windup=0;focus=null;return;}
            getNavigation().stop();face(focus);
            if(--windup==0){
                if(shooting&&distanceToSqr(focus)<=24*24&&reachable(this,focus))RoyalBolt.fire(this,p,focus);
                else if(!shooting&&distanceToSqr(focus)<=3.2*3.2&&reachable(this,focus)){
                    DamageSource src=new DamageSource(level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(CUT),this,p);
                    if(focus.hurt(src,(float)Retainers.MELEE))RoyalBolt.sparks((ServerLevel)level(),focus.position().add(0,focus.getBbHeight()*.55,0));
                }
            }
            return;
        }
        if(!valid(p,focus)||tickCount%10==0)focus=choose(p);
        if(focus==null){entityData.set(RANGED,false);if(tickCount%10==0){if(distanceToSqr(p)>6*6)getNavigation().moveTo(p,1.05);else getNavigation().stop();}return;}
        face(focus);
        double d=distanceToSqr(focus);boolean los=reachable(this,focus);
        if(los&&d<=3.1*3.1){getNavigation().stop();entityData.set(RANGED,false);if(delay==0){shooting=false;windup=7;delay=26;triggerAnim("main","cleave");level().broadcastEntityEvent(this,(byte)77);}return;}
        if(los&&d<=24*24){getNavigation().stop();entityData.set(RANGED,true);if(delay==0){shooting=true;windup=6;delay=34;triggerAnim("main","cast");}return;}
        if(tickCount%7==0)getNavigation().moveTo(focus,1.12);
    }
}
