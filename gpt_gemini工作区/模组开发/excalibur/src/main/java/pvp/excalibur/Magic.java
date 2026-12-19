package pvp.excalibur;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import org.joml.Vector3f;

public final class Magic {
    private static final String TIMES="excalibur_ready";
    private record Guard(int slot,ItemStack blade,long end){
        boolean active(ServerPlayer p,long tick){return p!=null&&tick<end&&p.getInventory().selected==slot&&p.getMainHandItem()==blade&&Saber.holding(p);}
    }
    private static final Map<UUID,Guard> guards=new HashMap<>();
    private record Wave(ServerLevel world,Vec3 origin,Vec3 aim,long start,int slot,ItemStack blade,int charge,int range,float yaw,float pitch,Set<UUID> hit){}
    private static final Map<UUID,Wave> waves=new HashMap<>();
    private static boolean countering;
    private static final DustParticleOptions GOLD=new DustParticleOptions(new Vector3f(1f,.78f,.18f),1.3f), WHITE=new DustParticleOptions(new Vector3f(1f,.96f,.78f),1.55f), WIND=new DustParticleOptions(new Vector3f(.66f,.92f,1f),.9f);
    private Magic(){}
    static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
    static long[] times(ServerPlayer p){var v=p.getPersistentData().getLongArray(TIMES);return v.length==3?v:new long[3];}
    static void set(ServerPlayer p,int i,long deadline){var v=times(p);v[i-1]=deadline;p.getPersistentData().putLongArray(TIMES,v);}
    // NBT returns its backing long[]: never project HUD-relative time into stored absolute deadlines.
    static void hud(ServerPlayer p){var t=times(p).clone();long n=now(p);for(int i=0;i<3;i++)t[i]=Math.min(12000,Math.max(0,t[i]-n));
        Net.to(p,new Net.Hud((int)t[0],(int)t[1],(int)t[2],Config.ZCD.get(),Config.XCD.get(),Config.CCD.get()));}
    static boolean cast(ServerPlayer p,int s){
        if(s<1||s>3||!BattleAccess.canCast(p)||!Saber.holding(p)||p.isUsingItem()||times(p)[s-1]>now(p))return false;
        long n=now(p);UUID id=p.getUUID();
        if(s==3&&waves.containsKey(id)||s==2&&guards.containsKey(id)&&guards.get(id).active(p,n))return false;
        set(p,s,n+Config.cooldown(s));
        if(s==1){Motions.start(p,Motions.Clip.WIND);sweep(p);}
        else if(s==2){guards.put(id,new Guard(p.getInventory().selected,p.getMainHandItem(),n+Config.WINDOW.get()));Motions.start(p,Motions.Clip.GUARD);}
        else{var wave=new Wave(p.serverLevel(),p.getEyePosition(),p.getLookAngle().normalize(),n,p.getInventory().selected,p.getMainHandItem(),Config.CHARGE.get(),Config.RANGE.get(),p.getYRot(),p.getXRot(),new HashSet<>());
            waves.put(id,wave);Motions.charge(p,wave.charge);sound(p,SoundEvents.BEACON_ACTIVATE,.6f,1.8f);paint(p,wave,0,0,true);}
        hud(p);return true;
    }
    static void sound(ServerPlayer p,SoundEvent s,float vol,float pitch){p.level().playSound(null,p.blockPosition(),s,SoundSource.PLAYERS,vol,pitch);}
    static void dot(ServerLevel w,Vec3 v,DustParticleOptions c){
        w.sendParticles(c,v.x,v.y,v.z,1,0,0,0,0);
    }
    static double clip(ServerPlayer p, Vec3 a,Vec3 b){
        // Stop before unavailable chunks; effects cannot wake or generate distant terrain.
        Vec3 delta=b.subtract(a);int steps=Math.max(1,(int)Math.ceil(delta.length()/0.5));
        for(int i=0;i<=steps;i++){Vec3 v=a.add(delta.scale(i/(double)steps));
            if(!p.level().hasChunkAt(BlockPos.containing(v))||!BattleAccess.area(p.serverLevel(),v))return -1;}
        var w=p.level();if(!w.getBlockState(BlockPos.containing(a)).getCollisionShape(w,BlockPos.containing(a)).isEmpty()){
            var pos=BlockPos.containing(a);if(w.getBlockState(pos).getCollisionShape(w,pos).toAabbs().stream().anyMatch(box->box.move(pos).contains(a)))return 0;
        }
        var hit=w.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.MISS?delta.length()+1e-5:a.distanceTo(hit.getLocation());
    }
    static boolean clear(ServerPlayer p,Vec3 a,Vec3 b){return clip(p,a,b)>=a.distanceTo(b);}
    static void sweep(ServerPlayer p){
        var w=p.serverLevel();var o=p.getEyePosition();double yaw=Math.toRadians(p.getYRot()),fx=-Math.sin(yaw),fz=Math.cos(yaw),angle=Config.ANGLE.get();
        for(var e:w.getEntitiesOfClass(LivingEntity.class,new AABB(o,o).inflate(15.1,3.5,15.1),v->BattleAccess.target(p,v))){
            Vec3 c=e.getBoundingBox().getCenter(),d=c.subtract(o);
            if(Shape.fan(d.x,d.y,d.z,fx,fz,angle)&&clear(p,o,c))BattleAccess.damage(p,e,Config.ZDMG.get().floatValue());
        }
        for(int i=0;i<=24;i++){double a=yaw+Math.toRadians(angle*(i/24.-.5));var dir=new Vec3(-Math.sin(a),0,Math.cos(a));
            double l=Math.min(15,clip(p,o,o.add(dir.scale(15))));for(double r:new double[]{4,9,14.9})if(r<=l)dot(w,o.add(dir.scale(r)),WIND);}
        sound(p,SoundEvents.PLAYER_ATTACK_SWEEP,1,1.05f);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void guard(LivingAttackEvent e){
        if(countering||!(e.getEntity() instanceof ServerPlayer p)||!Saber.holding(p)||e.getAmount()<=0||(!guards.containsKey(p.getUUID())||!guards.get(p.getUUID()).active(p,now(p))))return;
        var s=e.getSource();if(!(s.getEntity() instanceof LivingEntity a)||!BattleAccess.target(p,a))return;
        if(s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || !(s.getDirectEntity()==a || s.getDirectEntity() instanceof Projectile))return;
        guards.remove(p.getUUID());e.setCanceled(true);set(p,2,0);hud(p);Motions.start(p,Motions.Clip.RIPOSTE);sound(p,SoundEvents.SHIELD_BLOCK,1,1.4f);
        for(int i=0;i<16;i++){double t=i*Math.PI/8;dot(p.serverLevel(),p.position().add(Math.cos(t),1,Math.sin(t)),GOLD);}
        if(p.distanceToSqr(a)>Math.pow(Config.REACH.get(),2))return;
        countering=true;try{BattleAccess.damage(p,a,Config.XDMG.get().floatValue());}finally{countering=false;}
        Vec3 diff=a.position().subtract(p.position());if(diff.horizontalDistanceSqr()<1e-8)diff=Vec3.directionFromRotation(0,p.getYRot());
        a.knockback(Config.PUSH.get(),-diff.x,-diff.z);a.hurtMarked=true;
        if(a instanceof ServerPlayer victim)Net.to(victim,new Net.Shake(6));
    }
    static boolean lane(ServerPlayer p,Wave w,Vec3 c,double along){
        Vec3 side=c.subtract(w.origin.add(w.aim.scale(along))),start=w.origin.add(side);
        return clear(p,w.origin,start)&&clear(p,start,c);
    }
    static void paint(ServerPlayer p,Wave w,double from,double to,boolean warn){
        Vec3 a=w.aim.cross(Math.abs(w.aim.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize(),b=w.aim.cross(a);
        // Parallel rays around the true boundary, with independent solid cover.
        int lanes=warn?6:13;
        for(int i=0;i<lanes;i++){double t=2*Math.PI*i/(warn?6:12);
            Vec3 side=i==12?Vec3.ZERO:a.scale(3*Math.cos(t)).add(b.scale(3*Math.sin(t)));var start=w.origin.add(side);
            if(!clear(p,w.origin,start))continue;
            double end=warn?w.range:to,limit=Math.min(end,clip(p,start,start.add(w.aim.scale(end))));
            for(double z=warn?2:from;z<=limit;z+=warn?7:2.3){
                var pos=start.add(w.aim.scale(z));dot(w.world,pos,i==12?WHITE:GOLD);
                if(warn&&(i==0||i==3)){
                    var ground=w.world.clip(new ClipContext(pos,pos.add(0,-5,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                    if(ground.getType()!=HitResult.Type.MISS)dot(w.world,ground.getLocation().add(0,.04,0),WIND);
                }
            }
        }
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;Motions.tick();long n=e.getServer().overworld().getGameTime();guards.entrySet().removeIf(x->{var p=e.getServer().getPlayerList().getPlayer(x.getKey());return !x.getValue().active(p,n);});
        for(var id:List.copyOf(waves.keySet())){var w=waves.get(id);var p=e.getServer().getPlayerList().getPlayer(id);long age=n-w.start;
            if(p==null||p.level()!=w.world||!p.isAlive()||age<=w.charge&&(p.getInventory().selected!=w.slot||p.getMainHandItem()!=w.blade||!Saber.holding(p))){waves.remove(id);if(p!=null)Motions.cancelLight(p);continue;}
            if(age<w.charge){dot(w.world,p.getEyePosition().add(w.aim.scale(.7)),GOLD);continue;}
            double from=(age-w.charge)*Shape.SPEED,to=Math.min(w.range,from+Shape.SPEED);if(from>=w.range){waves.remove(id);continue;}
            if(from==0){Motions.release(p,w.charge,w.yaw,w.pitch);sound(p,SoundEvents.BEACON_POWER_SELECT,1.6f,.85f);}
            var box=new AABB(w.origin.add(w.aim.scale(from)),w.origin.add(w.aim.scale(to))).inflate(3.1);
            for(var enemy:w.world.getEntitiesOfClass(LivingEntity.class,box,v->BattleAccess.target(p,v)&&!w.hit.contains(v.getUUID()))){
                var c=enemy.getBoundingBox().getCenter();var d=c.subtract(w.origin);double u=d.dot(w.aim),v2=d.subtract(w.aim.scale(u)).lengthSqr();
                if(Shape.wave(u,v2,from,to)&&lane(p,w,c,u)){w.hit.add(enemy.getUUID());BattleAccess.damage(p,enemy,Config.CDMG.get().floatValue());}
            }
            paint(p,w,from,to,false);if(to>=w.range)waves.remove(id);
        }
    }
    static void cancel(ServerPlayer p){Motions.cancel(p);guards.remove(p.getUUID());waves.remove(p.getUUID());}
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)hud(p);}
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){if(e.getEntity() instanceof ServerPlayer p)p.getPersistentData().putLongArray(TIMES,times((ServerPlayer)e.getOriginal()));}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)cancel(p);}
    @SubscribeEvent public static void dim(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p){cancel(p);hud(p);}}
    @SubscribeEvent public static void death(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)cancel(p);}
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p)hud(p);}
    @SubscribeEvent public static void stop(ServerStoppedEvent e){waves.clear();guards.clear();countering=false;Motions.reset();}
}
