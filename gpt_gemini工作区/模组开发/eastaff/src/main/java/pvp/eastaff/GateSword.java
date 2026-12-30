package pvp.eastaff;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.NetworkHooks;

/** Four short-lived server-guided light swords. No client hit requests or replacement attack counters. */
public final class GateSword extends Projectile {
    private static final EntityDataAccessor<Integer> SLOT=SynchedEntityData.defineId(GateSword.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> START=SynchedEntityData.defineId(GateSword.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> FACING=SynchedEntityData.defineId(GateSword.class,EntityDataSerializers.FLOAT);
    private static final ResourceKey<DamageType> TYPE=ResourceKey.create(Registries.DAMAGE_TYPE,new ResourceLocation("eastaff","gate_sword"));
    private UUID target;
    private Vec3 velocity=Vec3.ZERO,remote;
    private int steps;
    public GateSword(EntityType<? extends GateSword> type,Level w){super(type,w);setNoGravity(true);}
    protected void defineSynchedData(){entityData.define(SLOT,0);entityData.define(START,0);entityData.define(FACING,0f);}
    public int age(){return (int)level().getGameTime()-entityData.get(START);}
    public int slot(){return entityData.get(SLOT);}
    public int delay(){return 6+slot()*2;}
    public float facing(){return entityData.get(FACING);}
    public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    static boolean visible(ServerLevel w,ServerPlayer p,Vec3 a,Vec3 b){
        return w.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    static LivingEntity aim(ServerPlayer p){
        var w=p.serverLevel();var eye=p.getEyePosition();var f=p.getLookAngle();
        var list=w.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(24),e->{
            Vec3 delta=e.getBoundingBox().getCenter().subtract(eye);
            return BattleAccess.target(p,e)&&delta.lengthSqr()<=24*24&&delta.normalize().dot(f)>-.05&&visible(w,p,eye,e.getBoundingBox().getCenter());
        });
        return list.stream().min(Comparator.comparingDouble(e->{var delta=e.getBoundingBox().getCenter().subtract(eye);return delta.length()*(2.2-delta.normalize().dot(f));})).orElse(null);
    }
    static void volley(ServerPlayer p){
        var f=Vec3.directionFromRotation(0,p.getYRot());var right=f.cross(new Vec3(0,1,0));var w=p.serverLevel();
        LivingEntity foe=aim(p);var at=p.position().add(f.scale(-1.0));
        for(int i=0;i<4;i++){
            var s=Ea.SWORD.get().create(w);if(s==null)continue;
            s.entityData.set(SLOT,i);s.entityData.set(START,(int)w.getGameTime());s.entityData.set(FACING,p.getYRot());
            double side=i==0?-1.16:i==1?1.16:i==2?-.55:.55;
            var pos=at.add(right.scale(side)).add(0,i<2?1.98:2.85,0);
            s.setPos(pos);s.setOwner(p);s.target=foe==null?null:foe.getUUID();s.velocity=f.scale(.7);
            s.getPersistentData().putString("pvp_weapon_cat","staves");s.getPersistentData().putString("pvp_shooter_uuid",p.getStringUUID());
            w.addFreshEntity(s);
        }
        Magic.play(w,at,Ea.GATE.get(),.45f,1.38f);
    }
    @Override public void lerpTo(double x,double y,double z,float yr,float xr,int n,boolean teleport){
        remote=new Vec3(x,y,z);steps=teleport?1:2;
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide()){if(steps>0)setPos(position().lerp(remote,1.0/steps--));return;}
        if(!(level() instanceof ServerLevel w)||!(getOwner() instanceof ServerPlayer p)||p.level()!=w||!p.isAlive()||age()>42){discard();return;}
        if(age()<delay())return;
        LivingEntity foe=target==null?null:w.getEntity(target) instanceof LivingEntity e?e:null;
        var here=position();
        if(foe!=null && (!BattleAccess.target(p,foe)||foe.distanceToSqr(this)>32*32||!visible(w,p,here,foe.getBoundingBox().getCenter()))){target=null;foe=null;}
        var dir=foe==null?velocity.normalize():velocity.normalize().lerp(foe.getBoundingBox().getCenter().subtract(here).normalize(),.63).normalize();
        velocity=dir.scale(1.25);Vec3 next=here.add(velocity);
        if(!w.hasChunkAt(net.minecraft.core.BlockPos.containing(next))||!BattleAccess.area(w,next)){discard();return;}
        var wall=w.clip(new ClipContext(here,next,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        boolean blocked=wall.getType()!=HitResult.Type.MISS;
        Vec3 end=blocked?wall.getLocation():next;
        if(foe!=null){
            var box=foe.getBoundingBox().inflate(.10);
            if(box.contains(here)||box.clip(here,end).isPresent()){
                // Only these four blades bypass the hurt timer. Other damage immunity and teams remain vanilla.
                var source=new DamageSource(w.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(TYPE),this,p);
                foe.hurt(source,2f);discard();return;
            }
        }
        if(blocked){discard();return;}
        setPos(next);setYRot((float)Math.toDegrees(Math.atan2(-dir.x,dir.z)));setXRot((float)-Math.toDegrees(Math.asin(dir.y)));
    }
}