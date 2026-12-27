package pvp.eastaff;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class Magic {
    private Magic(){}
    static record Bond(ServerLevel w,UUID owner,UUID victim,Vec3 pos,long start,float pulse){}
    static record Storm(ServerLevel w,UUID owner,Net.Crown crown, float damage,Map<Integer,List<Net.Pillar>> foretold,Map<UUID,Long> watchers){}
    static record Grace(ServerLevel w,long until){}
    private static final Map<UUID,Grace> grace=new HashMap<>();
    private static final Map<UUID,Bond> bonds=new HashMap<>();
    private static final Map<Long,Storm> storms=new LinkedHashMap<>();
    private static long next;
    private record Cast(ServerLevel level,int slot,long fire){}
    private static final Map<UUID,Cast> casts=new HashMap<>();
    private static final String TIMES="eastaff_next";
    private static long[] deadlines(ServerPlayer p){long[] a=p.getPersistentData().getLongArray(TIMES);return a.length==3?a:new long[3];}
    private static int left(long t,long now){return (int)Math.max(0,Math.min(12000,t-now));}
    static void hud(ServerPlayer p){var n=deadlines(p);long t=p.server.overworld().getGameTime();Net.to(p,new Net.Hud(left(n[0],t),left(n[1],t),left(n[2],t),Config.cooldown(1),Config.cooldown(2),Config.cooldown(3)));}
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)hud(p);}
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){if(e.getEntity() instanceof ServerPlayer p&&e.getOriginal() instanceof ServerPlayer old)p.getPersistentData().putLongArray(TIMES,deadlines(old));}
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p)hud(p);}
    @SubscribeEvent public static void dim(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p){cancel(p);hud(p);}}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)cancel(p);}
    private static void cancel(ServerPlayer p){casts.remove(p.getUUID());grace.remove(p.getUUID());bonds.values().removeIf(x->x.owner.equals(p.getUUID())||x.victim.equals(p.getUUID()));storms.values().removeIf(s->{if(!s.owner.equals(p.getUUID()))return false;broadcast(s,new Net.End(s.crown.id()));return true;});}
    @SubscribeEvent public static void clear(ServerStoppedEvent e){casts.clear();bonds.clear();grace.clear();storms.clear();next=0;}
    static void play(ServerLevel w,Vec3 p,SoundEvent s,float vol,float pitch){w.playSound(null,p.x,p.y,p.z,s,SoundSource.PLAYERS,vol,pitch);}
    public static boolean cast(ServerPlayer p,int slot){
        if(casts.containsKey(p.getUUID())||slot<1||slot>3||!BattleAccess.canCast(p)||!Ea.holding(p))return false;
        long now=p.server.overworld().getGameTime();long[] cds=deadlines(p);if(cds[slot-1]>now)return false;
        // Deduct first: two inputs received in the same server tick cannot duplicate a spell.
        cds[slot-1]=now+Config.cooldown(slot);p.getPersistentData().putLongArray(TIMES,cds);
        Net.near(p.serverLevel(),p.position(),new Net.Motion(p.getId(),slot,p.level().getGameTime()));
        if(net.minecraftforge.fml.ModList.get().isLoaded("epicfight")){EpicArts.play(p,slot);if(slot==3)EpicArts.superArmor(p);}
        if(slot==3)play(p.serverLevel(),p.position(),Ea.SUMMON.get(),1f,1f);
        casts.put(p.getUUID(),new Cast(p.serverLevel(),slot,p.level().getGameTime()+(slot==1?14:slot==2?17:52)));
        hud(p);return true;
    }
    static boolean windingUp(ServerPlayer player){return casts.containsKey(player.getUUID());}
    private static void release(ServerPlayer p,int slot){
        switch(slot){case 1 -> rift(p);case 2 -> chains(p);case 3 -> storm(p);}
    }
    static void resolveCast(ServerPlayer p){
        var cast=casts.remove(p.getUUID());
        if(cast!=null)release(p,cast.slot);
    }
    private static void rift(ServerPlayer p){
        var w=p.serverLevel();Vec3 o=p.getEyePosition(),dir=p.getLookAngle().normalize();double angle=Config.HALFANGLE.get(),cos=Math.cos(Math.toRadians(angle));
        for(var e:w.getEntitiesOfClass(LivingEntity.class,new AABB(o,o).inflate(15.01),v->BattleAccess.target(p,v))){
            Vec3 center=e.getBoundingBox().getCenter(),d=center.subtract(o);
            if(!Pattern.inCone(d.x,d.y,d.z,dir.x,dir.y,dir.z,cos))continue;
            if(w.clip(new ClipContext(o,center,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            BattleAccess.damage(p,e,Config.ZDMG.get().floatValue());
        }
        Net.near(w,o,new Net.Rift(p.getId(),o,dir,(float)angle,w.getGameTime()));play(w,o,Ea.RIFT.get(),1.15f,1.0f);
    }
    private static void chains(ServerPlayer p){
        var w=p.serverLevel();var o=p.position();double r=Config.XRADIUS.get();long now=w.getGameTime();var packet=new ArrayList<Net.Bind>(64);
        for(var e:w.getEntitiesOfClass(LivingEntity.class,new AABB(o,o).inflate(r+1),v->BattleAccess.target(p,v)&&v.position().distanceToSqr(o)<=r*r)){
            var recovery=grace.get(e.getUUID());
            if(bonds.containsKey(e.getUUID())||(recovery!=null&&recovery.w==w&&recovery.until>now))continue;
            e.stopRiding();var pos=e.position();bonds.put(e.getUUID(),new Bond(w,p.getUUID(),e.getUUID(),pos,now,Config.XDMG.get().floatValue()));
            hold(e,pos);packet.add(new Net.Bind(e.getId(),pos));if(packet.size()==64){Net.near(w,o,new Net.Chains(now,List.copyOf(packet)));packet.clear();}
        }
        if(!packet.isEmpty())Net.near(w,o,new Net.Chains(now,List.copyOf(packet)));
        play(w,o,Ea.CHAIN.get(),1.0f,1.0f);
    }
    private static void hold(LivingEntity e,Vec3 a){
        e.setDeltaMovement(Vec3.ZERO);e.fallDistance=0;
        if(e instanceof Mob m)m.getNavigation().stop();
        if(e.position().distanceToSqr(a)>.0001){
            if(e instanceof ServerPlayer v)v.connection.teleport(a.x,a.y,a.z,v.getYRot(),v.getXRot());
            else e.teleportTo(a.x,a.y,a.z);
        }
    }
    private static void storm(ServerPlayer p){
        var w=p.serverLevel();var o=p.position();var c=new Net.Crown(++next,w.getGameTime(),o,w.random.nextLong(),Config.GATES.get(),Config.WAVES.get(),Config.PERIOD.get(),Config.WARNING.get(),Config.HEIGHT.get(),Config.RADIUS.get(),w.getMaxBuildHeight(),Config.BLADE.get().floatValue());
        var s=new Storm(w,p.getUUID(),c,Config.CDMG.get().floatValue(),new HashMap<>(),new HashMap<>());
        storms.put(c.id(),s);syncWatchers(s);prepare(s,0,p);play(w,o,Ea.GATE.get(),2.2f,1f);
    }
    // Use horizontal distance, including spectators high above or deep below the cast.
    // A client entering mid-storm receives the seed and any already live telegraphs; no invisible first hit.
    private static void syncWatchers(Storm s){
        var c=s.crown;var w=s.w;var present=new HashSet<UUID>();
        for(var viewer:w.players()){
            double x=viewer.getX()-c.pos().x,z=viewer.getZ()-c.pos().z;if(x*x+z*z>160*160)continue;
            UUID id=viewer.getUUID();present.add(id);
            if(s.watchers.putIfAbsent(id,w.getGameTime())==null){
                Net.to(viewer,c);for(var entry:s.foretold.entrySet())Net.to(viewer,new Net.Wave(c.id(),entry.getKey(),false,entry.getValue()));
            }
        }
        s.watchers.keySet().removeIf(id->{if(present.contains(id))return false;var v=w.getServer().getPlayerList().getPlayer(id);if(v!=null&&v.level()==w)Net.to(v,new Net.End(c.id()));return true;});
    }
    private static void broadcast(Storm s,Object message){for(var id:s.watchers.keySet()){
        var p=s.w.getServer().getPlayerList().getPlayer(id);if(p!=null&&p.level()==s.w)Net.to(p,message);
    }}
    public static Vec3 gate(Net.Crown c,int i){
        var v=Pattern.gate(c.seed(),i,c.count(),c.radius());
        return new Vec3(c.pos().x+v.dx(),Pattern.top(c.pos().y,c.height(),v.lift(),c.limit()),c.pos().z+v.dz());
    }
    // Grid DDA is vertical: X/Z never cross into a neighboring unloaded chunk.
    static double hitFloor(ServerLevel w, Vec3 top,ServerPlayer p){
        int x=Mth.floor(top.x),z=Mth.floor(top.z);if(!w.hasChunk(x>>4,z>>4)||!BattleAccess.area(w,top))return Double.NaN;
        // Heightmap fast-path skips all air above the highest motion-blocking block.
        int max=w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,x,z);
        double start=Math.min(top.y,max+1.0),bottom=w.getMinBuildHeight()+0.01;
        if(start<=bottom)return bottom;
        var hit=w.clip(new ClipContext(new Vec3(top.x,start,top.z),new Vec3(top.x,bottom,top.z),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.MISS?bottom:hit.getLocation().y;
    }
    private static List<Net.Pillar> columns(Storm s,int n,ServerPlayer p){
        var c=s.crown;var a=new ArrayList<Net.Pillar>();for(int i=n;i<c.count();i+=c.waves()){
            Vec3 top=gate(c,i);double y=hitFloor(s.w,top,p);if(Double.isFinite(y)&&y<top.y-.02)a.add(new Net.Pillar(i,y));
        }return a;
    }
    private static void prepare(Storm s,int n,ServerPlayer p){
        var a=columns(s,n,p);
        if(!a.isEmpty())play(s.w,s.crown.pos(),Ea.FLIGHT.get(),.68f,1f+(n%3)*.025f);s.foretold.put(n,a);broadcast(s,new Net.Wave(s.crown.id(),n,false,a));
    }
    static boolean blade(Vec3 top,double y,AABB box,double r){
        double dx=Pattern.axisDistance(top.x,box.minX,box.maxX),dz=Pattern.axisDistance(top.z,box.minZ,box.maxZ);
        return box.maxY>y+.02 && box.minY<top.y && dx*dx+dz*dz<=r*r;
    }
    private static void strike(Storm s,int n,ServerPlayer p){
        var c=s.crown;var prior=s.foretold.remove(n);if(prior==null)return;
        var a=new ArrayList<Net.Pillar>();double bottom=Double.POSITIVE_INFINITY,topY=-Double.MAX_VALUE;
        for(var v:prior){Vec3 top=gate(c,v.i());double now=hitFloor(s.w,top,p);if(!Double.isFinite(now))continue;
            // A newly placed roof blocks at once. Removing a roof cannot introduce an unwarned strike below it.
            double y=Math.max(now,v.y());if(y>=top.y-.02)continue;
            a.add(new Net.Pillar(v.i(),y));bottom=Math.min(bottom,y);topY=Math.max(topY,top.y);}
        if(!a.isEmpty()){
            var o=c.pos();double r=c.radius()+c.blade()+1;
            var foes=s.w.getEntitiesOfClass(LivingEntity.class,new AABB(o.x-r,bottom,o.z-r,o.x+r,topY,o.z+r),e->BattleAccess.target(p,e));
            Vec3[] tops=new Vec3[a.size()];for(int j=0;j<a.size();j++)tops[j]=gate(c,a.get(j).i());
            for(var e:foes){
                if(e instanceof ServerPlayer && s.w.getGameTime()-s.watchers.getOrDefault(e.getUUID(),s.w.getGameTime())<c.warning())continue;
                for(int j=0;j<a.size();j++)if(blade(tops[j],a.get(j).y(),e.getBoundingBox(),c.blade())){BattleAccess.damage(p,e,s.damage);break;}
            }
            play(s.w,o,Ea.VOLLEY.get(),.86f,.94f+(n%5)*.03f);
        }broadcast(s,new Net.Wave(c.id(),n,true,a));
    }
    @SubscribeEvent public static void knockback(LivingKnockBackEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var cast=casts.get(p.getUUID());
            if(cast!=null&&cast.slot==3)e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;var srv=event.getServer();
        for(var id:List.copyOf(casts.keySet())){
            var cast=casts.get(id);
            var player=srv.getPlayerList().getPlayer(id);
            if(cast==null)continue;
            if(player==null||player.level()!=cast.level||!Ea.holding(player)||(cast.slot!=3&&player.hurtTime>0)){
                casts.remove(id);
                if(player!=null)Net.near(cast.level,player.position(),new Net.Motion(player.getId(),0,0));
            }else if(cast.level.getGameTime()>=cast.fire)resolveCast(player);
            else if(cast.slot==3&&net.minecraftforge.fml.ModList.get().isLoaded("epicfight"))EpicArts.superArmor(player);
        }
        grace.values().removeIf(v->v.w.getGameTime()>=v.until);
        for(var it=bonds.values().iterator();it.hasNext();){
            var b=it.next();var p=srv.getPlayerList().getPlayer(b.owner);
            var v=b.w.getEntity(b.victim);
            if(p==null||p.level()!=b.w||!(v instanceof LivingEntity e)||!BattleAccess.target(p,e)){it.remove();continue;}
            long age=b.w.getGameTime()-b.start;
            if(age>40){it.remove();continue;}
            if(age<40)hold(e,b.pos);
            if(age>0&&age%10==0)BattleAccess.damage(p,e,b.pulse);
            if(age==40){grace.put(b.victim,new Grace(b.w,b.w.getGameTime()+20));it.remove();}
        }
        for(var it=storms.values().iterator();it.hasNext();){
            var s=it.next();var c=s.crown;var p=srv.getPlayerList().getPlayer(s.owner);
            if(p==null||!p.isAlive()||p.isSpectator()||p.level()!=s.w){broadcast(s,new Net.End(c.id()));it.remove();continue;}
            syncWatchers(s);long age=s.w.getGameTime()-c.start();
            for(int n=0;n<c.waves();n++){if(n>0&&age==(long)n*c.period())prepare(s,n,p);if(age==(long)n*c.period()+c.warning())strike(s,n,p);}
            if(age>=(long)(c.waves()-1)*c.period()+c.warning())it.remove();
        }
    }
    static int locked(){return bonds.size();}
    static Net.Crown active(long id){var s=storms.get(id);return s==null?null:s.crown;}
    static long lastId(){return next;}
}
