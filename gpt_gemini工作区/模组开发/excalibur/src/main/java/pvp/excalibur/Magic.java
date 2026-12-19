package pvp.excalibur;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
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


public final class Magic {
    private static final String TIMES="excalibur_ready";
    private record Guard(int slot,ItemStack blade,long end){
        boolean active(ServerPlayer p,long tick){return p!=null&&tick<end&&p.getInventory().selected==slot&&p.getMainHandItem()==blade&&Saber.holding(p);}
    }
    private static final Map<UUID,Guard> guards=new HashMap<>();
    private record Wave(long id,int caster,ServerLevel world,Vec3 origin,Vec3 aim,long start,int slot,ItemStack blade,int charge,int range,float yaw,float pitch,Set<UUID> hit){}
    private static final Map<UUID,Wave> waves=new HashMap<>();
    private static boolean countering;
    private static long sequence;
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
        else if(s==2){int win=Config.WINDOW.get();guards.put(id,new Guard(p.getInventory().selected,p.getMainHandItem(),n+win));Motions.start(p,Motions.Clip.GUARD);
            sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,.65f,1.55f);Net.near(p.serverLevel(),p.position(),new Net.FxGuard(p.getId(),win));}
        else{var wave=new Wave(++sequence,p.getId(),p.serverLevel(),p.getEyePosition(),p.getLookAngle().normalize(),n,p.getInventory().selected,p.getMainHandItem(),Config.CHARGE.get(),Config.RANGE.get(),p.getYRot(),p.getXRot(),new HashSet<>());
            waves.put(id,wave);Motions.charge(p,wave.charge);sound(p,SoundEvents.BEACON_ACTIVATE,.6f,1.8f);
            Net.near(wave.world,wave.origin,new Net.FxLightCharge(p.getId(),wave.id,wave.origin,wave.aim,wave.range,length(p,wave),wave.charge));}
        hud(p);return true;
    }
    static void sound(ServerPlayer p,SoundEvent s,float vol,float pitch){p.level().playSound(null,p.blockPosition(),s,SoundSource.PLAYERS,vol,pitch);}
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
            if(Shape.fan(d.x,d.y,d.z,fx,fz,angle)&&clear(p,o,c)&&BattleAccess.damage(p,e,Config.ZDMG.get().floatValue()))
                Net.near(w,c,new Net.FxHit(p.getId(),c,1));
        }
        float[] radii=new float[25];
        for(int i=0;i<=24;i++){double a=yaw+Math.toRadians(angle*(i/24.-.5));var dir=new Vec3(-Math.sin(a),0,Math.cos(a));
            radii[i]=(float)Math.max(0,Math.min(15,clip(p,o,o.add(dir.scale(15)))));
        }
        Net.near(w,o,new Net.FxWind(p.getId(),o,Mth.wrapDegrees((float)Math.toDegrees(yaw)),(float)angle,radii));
        sound(p,SoundEvents.PLAYER_ATTACK_SWEEP,1,1.05f);
        sound(p,SoundEvents.TRIDENT_THROW,.7f,1.35f);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void guard(LivingAttackEvent e){
        if(countering||!(e.getEntity() instanceof ServerPlayer p)||!Saber.holding(p)||e.getAmount()<=0||(!guards.containsKey(p.getUUID())||!guards.get(p.getUUID()).active(p,now(p))))return;
        var s=e.getSource();if(!(s.getEntity() instanceof LivingEntity a)||!BattleAccess.target(p,a))return;
        if(s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || !(s.getDirectEntity()==a || s.getDirectEntity() instanceof Projectile))return;
        guards.remove(p.getUUID());e.setCanceled(true);set(p,2,0);hud(p);Motions.start(p,Motions.Clip.RIPOSTE);
        sound(p,SoundEvents.SHIELD_BLOCK,1,1.4f);sound(p,SoundEvents.AMETHYST_CLUSTER_BREAK,.85f,1.25f);
        boolean countered=false;
        if(p.distanceToSqr(a)<=Math.pow(Config.REACH.get(),2)){
            countering=true;try{countered=BattleAccess.damage(p,a,Config.XDMG.get().floatValue());}finally{countering=false;}
            Vec3 diff=a.position().subtract(p.position());if(diff.horizontalDistanceSqr()<1e-8)diff=Vec3.directionFromRotation(0,p.getYRot());
            a.knockback(Config.PUSH.get(),-diff.x,-diff.z);a.hurtMarked=true;
            if(a instanceof ServerPlayer victim)Net.to(victim,new Net.Shake(6));
        }
        Net.near(p.serverLevel(),p.position(),new Net.FxRiposte(p.getId(),++sequence,p.position(),Mth.wrapDegrees(p.getYRot()),countered));
    }
    static boolean lane(ServerPlayer p,Wave w,Vec3 c,double along){
        Vec3 side=c.subtract(w.origin.add(w.aim.scale(along))),start=w.origin.add(side);
        return clear(p,w.origin,start)&&clear(p,start,c);
    }
    private static float length(ServerPlayer p,Wave w){
        // A missing far chunk must not hide the entire loaded prefix.
        double limit=clip(p,w.origin,w.origin.add(w.aim.scale(w.range)));
        if(limit>=0)return (float)Math.min(limit,w.range);
        double lo=0,hi=w.range;
        while(hi-lo>.125){
            double mid=(lo+hi)*.5;
            double d=clip(p,w.origin,w.origin.add(w.aim.scale(mid)));
            if(d<0)hi=mid;
            else if(d<mid)return (float)d;
            else lo=mid;
        }
        return (float)lo;
    }
    private static void release(ServerPlayer p,Wave w){
        float len=length(p,w);
        List<Net.Ground> ground=new ArrayList<>();
        for(int i=1;i<=3;i++){
            var v=w.origin.add(w.aim.scale(len*i/4.0));
            var bottom=v.add(0,-Shape.RADIUS,0);
            if(len<1||clip(p,v,bottom)<0)continue;
            var h=w.world.clip(new ClipContext(v,bottom,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(h.getType()!=HitResult.Type.BLOCK||h.getDirection()!=net.minecraft.core.Direction.UP||h.isInside())continue;
            double z=h.getLocation().subtract(w.origin).dot(w.aim);
            if(z>=0&&z<=len)ground.add(new Net.Ground(h.getLocation(),Vec3.atLowerCornerOf(h.getDirection().getNormal())));
        }
        Net.near(w.world,w.origin,new Net.FxLightRelease(w.caster,w.id,w.origin,w.aim,w.range,len,(float)Shape.SPEED,ground));
    }
    private static void cancelFx(Wave w){
        if(w!=null)Net.near(w.world,w.origin,new Net.FxLightCancel(w.caster,w.id));
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;Motions.tick();long n=e.getServer().overworld().getGameTime();guards.entrySet().removeIf(x->{var p=e.getServer().getPlayerList().getPlayer(x.getKey());return !x.getValue().active(p,n);});
        for(var id:List.copyOf(waves.keySet())){var w=waves.get(id);var p=e.getServer().getPlayerList().getPlayer(id);long age=n-w.start;
            if(p==null||p.level()!=w.world||!p.isAlive()||age<=w.charge&&(p.getInventory().selected!=w.slot||p.getMainHandItem()!=w.blade||!Saber.holding(p))){cancelFx(waves.remove(id));if(p!=null)Motions.cancelLight(p);continue;}
            if(age<w.charge)continue;
            double from=(age-w.charge)*Shape.SPEED,to=Math.min(w.range,from+Shape.SPEED);if(from>=w.range){waves.remove(id);continue;}
            if(from==0){release(p,w);Motions.release(p,w.charge,w.yaw,w.pitch);
                sound(p,SoundEvents.BEACON_POWER_SELECT,1.6f,.85f);
                sound(p,SoundEvents.GENERIC_EXPLODE,.75f,1.35f);
                sound(p,SoundEvents.LIGHTNING_BOLT_THUNDER,.45f,1.5f);}
            var box=new AABB(w.origin.add(w.aim.scale(from)),w.origin.add(w.aim.scale(to))).inflate(3.1);
            for(var enemy:w.world.getEntitiesOfClass(LivingEntity.class,box,v->BattleAccess.target(p,v)&&!w.hit.contains(v.getUUID()))){
                var c=enemy.getBoundingBox().getCenter();var d=c.subtract(w.origin);double u=d.dot(w.aim),v2=d.subtract(w.aim.scale(u)).lengthSqr();
                if(Shape.wave(u,v2,from,to)&&lane(p,w,c,u)){w.hit.add(enemy.getUUID());if(BattleAccess.damage(p,enemy,Config.CDMG.get().floatValue()))Net.near(w.world,c,new Net.FxHit(p.getId(),c,2));}
            }
            if(to>=w.range)waves.remove(id);
        }
    }
    static void cancel(ServerPlayer p){Motions.cancel(p);guards.remove(p.getUUID());cancelFx(waves.remove(p.getUUID()));}
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)hud(p);}
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){if(e.getEntity() instanceof ServerPlayer p)p.getPersistentData().putLongArray(TIMES,times((ServerPlayer)e.getOriginal()));}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)cancel(p);}
    @SubscribeEvent public static void dim(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p){cancel(p);hud(p);}}
    @SubscribeEvent public static void death(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)cancel(p);}
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p)hud(p);}
    @SubscribeEvent public static void stop(ServerStoppedEvent e){waves.clear();guards.clear();countering=false;Motions.reset();}
}
