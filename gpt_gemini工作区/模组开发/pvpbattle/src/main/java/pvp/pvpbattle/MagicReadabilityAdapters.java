package pvp.pvpbattle;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Optional adapters, never inventing a cast from an item, animation, cooldown or input packet.
 * A server cast produces one closeable warning. Moving attacks use text, not stale ground shapes.
 * No optional mod class is linked at load time. Changed/absent optional APIs cannot stop the others.
 */
public final class MagicReadabilityAdapters {
    private MagicReadabilityAdapters(){}
    private static ResourceLocation id(String ns,String path){return new ResourceLocation(ns,path);}
    private static ResourceLocation skill(String ns,String path,String label,int rgb){
        ResourceLocation key=id(ns,path);
        CombatReadability.register(new CombatReadability.Skill(key,label,rgb));
        return key;
    }
    private static Class<?> type(String name){
        try{return Class.forName(name,false,MagicReadabilityAdapters.class.getClassLoader());}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private static Field field(Class<?> c,String name){
        try{Field f=c.getDeclaredField(name); f.setAccessible(true);return f;}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private static Method method(Class<?> c,String name,Class<?>... args){
        try{Method m=c.getDeclaredMethod(name,args);m.setAccessible(true);return m;}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private static Object read(Field f,Object x){
        try{return f.get(x);}catch(IllegalAccessException e){throw new IllegalStateException(e);}
    }
    private static Number number(Field f,Object x){return (Number)read(f,x);}
    private static Object call(Method m,Object... args){
        try{return m.invoke(null,args);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private static boolean yes(Method m,Object... args){return Boolean.TRUE.equals(call(m,args));}
    private static Map<?,?> entries(Field f){return (Map<?,?>)read(f,null);}
    private static boolean visible(ServerPlayer viewer,ServerPlayer caster){
        return viewer!=caster && caster.level()==viewer.level() && !caster.isInvisibleTo(viewer) && viewer.hasLineOfSight(caster);
    }
    private interface Scan {void run(MinecraftServer server);}
    private record Module(String mod,String version,Supplier<Scan> factory){}
    private record Key(ResourceLocation skill,UUID owner,int serial){}
    private record Active(ServerLevel level,long due,Object token,CombatReadability.Warning warning){}
    private static final List<Module> MODULES=List.of(
        new Module("lumenstaff","1.3.0",MagicReadabilityAdapters::lumen),
        new Module("thegaze","1.2.0",MagicReadabilityAdapters::gaze),
        new Module("thanos","1.0.0",MagicReadabilityAdapters::thanos),
        new Module("hulk","1.0.0",MagicReadabilityAdapters::hulk),
        new Module("saiyan","1.0.0",MagicReadabilityAdapters::saiyan),
        new Module("eastaff","2.1.0",MagicReadabilityAdapters::ea));
    private static final Map<String,Scan> scans=new LinkedHashMap<>();
    private static final Map<Key,Active> live=new HashMap<>();
    private static final Set<Key> seen=new HashSet<>();
    private static final Set<String> failedAudience=new HashSet<>();
    private static MinecraftServer session;
    private static Method gazeSky,gazeSkill,saData,saInternal;
    private static Field saCast,saRoot,saName;
    private static boolean gazeContextFailed,saContextFailed;

    public static void reset(){
        live.values().forEach(a->a.warning().close());live.clear();seen.clear();scans.clear();failedAudience.clear();session=null;
        gazeSky=null;gazeSkill=null;saData=null;saInternal=null;saCast=null;saRoot=null;saName=null;
        gazeContextFailed=false;saContextFailed=false;
    }
    public static void tick(MinecraftServer server){
        if(session!=server){
            reset();session=server;
            for(Module m:MODULES)if(ModList.get().isLoaded(m.mod()))try{
                String loaded=ModList.get().getModContainerById(m.mod()).orElseThrow().getModInfo().getVersion().toString();
                if(!m.version().equals(loaded)&&!(m.mod().equals("lumenstaff")&&loaded.equals("1.3.1")))throw new IllegalStateException("unsupported version "+loaded+"; expected "+m.version());
                scans.put(m.mod(),m.factory().get());
            }catch(RuntimeException|LinkageError ex){CombatReadability.failure(id(m.mod(),"readability_adapter"),ex);}
        }
        seen.clear();
        for(var it=scans.entrySet().iterator();it.hasNext();){
            var entry=it.next();if(failedAudience.contains(entry.getKey())){it.remove();continue;}try{entry.getValue().run(server);}
            catch(RuntimeException|LinkageError ex){
                CombatReadability.failure(id(entry.getKey(),"readability_adapter"),ex);
                seen.removeIf(k->k.skill().getNamespace().equals(entry.getKey()));it.remove();
            }
        }
        live.entrySet().removeIf(e->{if(seen.contains(e.getKey()))return false;e.getValue().warning().close();return true;});
    }
    private static void show(ServerPlayer player,ResourceLocation skill,int serial,long due,Object token,
                             DangerSpec shape,Predicate<ServerPlayer> eligible){
        long now=player.level().getGameTime();
        if(failedAudience.contains(skill.getNamespace())||due<=now||due-now>200||!player.isAlive()||player.isRemoved()||player.isSpectator())return;
        Key k=new Key(skill,player.getUUID(),serial);Active old=live.get(k);
        if(old!=null&&old.warning().active()&&old.level()==player.serverLevel()&&old.due()==due&&old.token()==token){seen.add(k);return;}
        if(old!=null){old.warning().close();live.remove(k);}
        Predicate<ServerPlayer> guarded=v->{
            if(failedAudience.contains(skill.getNamespace()))return false;
            try{return eligible.test(v);}catch(RuntimeException|LinkageError ex){failedAudience.add(skill.getNamespace());throw ex;}
        };
        var w=shape==null ? CombatReadability.beginNotice(player,skill,due,guarded) :
                CombatReadability.begin(player,skill,shape,due,guarded,null);
        if(w!=null){live.put(k,new Active(player.serverLevel(),due,token,w));seen.add(k);}
    }
    private static Scan ea(){
        var sword=skill("eastaff","gate_sword","乖离剑·门扉光剑",0xffcf58);
        CombatReadability.bindDamage(id("eastaff","gate_sword"),sword);
        return server->{};
    }
    private static Scan lumen(){
        var key=skill("lumenstaff","seal","天罚刻印",0xffe48a);
        Class<?> owner=type("pvp.lumenstaff.Spells"), state=type("pvp.lumenstaff.Spells$State");
        Field states=field(owner,"states"),dim=field(state,"dim"),seal=field(state,"seal"),born=field(state,"sealBirth"),
                radius=field(state,"sealRadius"),serial=field(state,"sealId");
        int delay=number(field(type("pvp.lumenstaff.StaffRules"),"RUNE_DELAY"),null).intValue();
        Method enemy=method(type("pvp.lumenstaff.BattleAccess"),"target",ServerPlayer.class,LivingEntity.class);
        Field height=field(type("pvp.lumenstaff.SpellGeometry"),"SEAL_HEIGHT");
        double tall=number(height,null).doubleValue();
        return server->{
            for(var e:entries(states).entrySet()){
                Object st=e.getValue();Vec3 center=(Vec3)read(seal,st);if(center==null)continue;
                ServerPlayer p=server.getPlayerList().getPlayer((UUID)e.getKey());
                if(p==null||!p.level().dimension().equals(read(dim,st)))continue;
                double r=number(radius,st).doubleValue();long remaining=number(born,st).longValue()+delay-server.overworld().getGameTime();
                if(remaining<=0)continue;
                DangerSpec circle=new DangerSpec(DangerSpec.Shape.COLUMN,center.x,center.y,center.z,r,0,tall);
                show(p,key,number(serial,st).intValue(),p.level().getGameTime()+remaining,center,circle,
                     v->v.getBoundingBox().maxY>center.y&&v.getBoundingBox().minY<center.y+tall&&yes(enemy,p,v));
            }
        };
    }
    private static Scan gaze(){
        var key=skill("thegaze","sky","天穹凝视",0xdcb7ff);
        Class<?> g=type("abyss.Gaze"), strike=type("abyss.Gaze$Strike"), ctx=type("abyss.GazeDamageContext");
        Field pending=field(g,"pending"),caster=field(strike,"caster"),world=field(strike,"level"),due=field(strike,"due");
        Method ally=method(type("abyss.AllyCheck"),"isFriendly",ServerPlayer.class,LivingEntity.class);
        gazeSky=method(ctx,"skyOwner",LivingEntity.class);gazeSkill=method(ctx,"skillOwner",LivingEntity.class);
        // The original eclipse is already broadcast across the whole dimension including hostility; no caster location is sent here.
        return server->{for(Object s:(List<?>)read(pending,null)){
            ServerPlayer p=server.getPlayerList().getPlayer((UUID)read(caster,s));
            if(p==null||p.level()!=read(world,s))continue;
            show(p,key,0,number(due,s).longValue(),s,null,v->v!=p&&!yes(ally,p,v));
        }};
    }
    private static Scan thanos(){
        var key=skill("thanos","snap","灭霸·打响指",0xffbc59);
        Class<?> a=type("pvp.thanos.ability.ThanosSkillActions");
        Field pending=field(type("pvp.thanos.ability.ThanosAbilities"),"SNAP_BURST_TICK");
        Method enemy=method(a,"enemy",ServerPlayer.class,LivingEntity.class),
               line=method(a,"visible",ServerPlayer.class,Vec3.class,LivingEntity.class);
        return server->{for(var e:entries(pending).entrySet()){
            ServerPlayer p=server.getPlayerList().getPlayer((UUID)e.getKey());if(p==null)continue;
            show(p,key,0,((Number)e.getValue()).longValue(),null,null,
              v->p.distanceToSqr(v)<=196&&yes(enemy,p,v)&&visible(v,p)&&yes(line,p,p.getEyePosition(),v));
        }};
    }
    private static Scan hulk(){
        var key=skill("hulk","hulk_roar","浩克怒吼",0x9ae76e);
        Class<?> acts=type("pvp.hulk.ability.HulkSkillActions");
        // Gamma builds retain the old mod version, but wind-up is now a locked-origin cast, not a timestamp.
        try {
            Class<?> gamma=Class.forName("pvp.hulk.ability.GammaCombat",false,acts.getClassLoader());
            Class<?> st=type(gamma.getName()+"$State"),ct=type(gamma.getName()+"$Cast");
            Field states=field(gamma,"states"),cast=field(st,"cast"),slot=field(ct,"slot"),due=field(ct,"due"),origin=field(ct,"origin"),dir=field(ct,"dir");
            double range=number(field(acts,"ROAR_RANGE"),null).doubleValue();
            Method cone=method(acts,"isInRoarCone",Vec3.class,Vec3.class,Vec3.class,double.class),enemy=method(gamma,"enemy",ServerPlayer.class,LivingEntity.class);
            return server->{for(var e:entries(states).entrySet()){
                Object action=read(cast,e.getValue());if(action==null||number(slot,action).intValue()!=2)continue;
                ServerPlayer p=server.getPlayerList().getPlayer((UUID)e.getKey());if(p==null)continue;
                Vec3 o=(Vec3)read(origin,action),d=(Vec3)read(dir,action);
                show(p,key,0,number(due,action).longValue(),action,null,v->yes(enemy,p,v)&&yes(cone,o,d,v.position(),range)&&visible(v,p)&&p.hasLineOfSight(v)&&
                    p.level().clip(new ClipContext(o.add(0,1.2,0),v.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS);
            }};
        }catch(ClassNotFoundException legacy){}
        Field pending=field(type("pvp.hulk.ability.HulkAbilities"),"PENDING_ROAR_TICK");
        final double range=number(field(acts,"ROAR_RANGE"),null).doubleValue();
        Method cone=method(acts,"isInRoarCone",Vec3.class,Vec3.class,Vec3.class,double.class),
               look=method(acts,"horizontalLook",ServerPlayer.class),
               ally=method(type("pvp.hulk.AllyCheck"),"isFriendly",ServerPlayer.class,LivingEntity.class);
        return server->{for(var e:entries(pending).entrySet()){
            ServerPlayer p=server.getPlayerList().getPlayer((UUID)e.getKey());if(p==null)continue;
            show(p,key,0,((Number)e.getValue()).longValue(),null,null,
              v->p.getBoundingBox().inflate(range,6.5,range).intersects(v.getBoundingBox())&&
                yes(cone,p.position(),(Vec3)call(look,p),v.position(),range)&&!yes(ally,p,v)&&visible(v,p));
        }};
    }
    private static final Set<String> BEAMS=Set.of("KAMEHAMEHA","SUPER_KAMEHAMEHA","KAME_10X","KAME_100X");
    private static final Set<String> RADIAL=Set.of("RADIAL_BURST","SSJ3_LIMIT_BURST");
    private static Scan saiyan(){
        String base="pvp.saiyan.ability.";
        Class<?> manager=type(base+"SaiyanManager"),data=type(base+"SaiyanPlayerData"),
                cast=type(base+"SaiyanPlayerData$ActiveCast"),step=type(base+"SaiyanPlayerData$CastStep"),
                moves=type(base+"SaiyanSkills"),books=type("pvp.saiyan.SaiyanSkillId");
        Method lookup=method(manager,"getDataIfPresent",UUID.class),
               ray=method(moves,"raycastBeamLength",ServerPlayer.class,Vec3.class,Vec3.class,double.class),
               ally=method(type("pvp.saiyan.AllyCheck"),"isFriendly",ServerPlayer.class,LivingEntity.class);
        Field active=field(data,"activeCast"),root=field(cast,"rootSkill"),current=field(cast,"currentStep"),
              kind=field(step,"kind"),birth=field(step,"stepStartTick"),charge=field(step,"chargeTicks"),
              range=field(step,"beamRange"),radius=field(step,"beamRadius"),sid=field(books,"id"),label=field(books,"displayName");
        Map<Object,ResourceLocation> known=new IdentityHashMap<>();
        for(Object en:books.getEnumConstants())known.put(en,skill("saiyan",(String)read(sid,en),(String)read(label,en),0x88d9ff));
        saInternal=method(manager,"isInternalSkillDamage");saCast=active;saData=lookup;saRoot=root;saName=label;
        return server->{for(ServerPlayer p:server.getPlayerList().getPlayers()){
            Object d=call(lookup,p.getUUID());if(d==null)continue;
            Object c=read(active,d);if(c==null)continue;
            Object s=read(current,c);if(s==null)continue;
            long hit=number(birth,s).longValue()+number(charge,s).intValue();
            if(hit<=p.level().getGameTime())continue;
            String k=((Enum<?>)read(kind,s)).name();ResourceLocation sk=known.get(read(root,c));
            if(sk==null||(!BEAMS.contains(k)&&!RADIAL.contains(k)))continue;
            double length=number(range,s).doubleValue(), width=number(radius,s).doubleValue();
            if(!Double.isFinite(length)||length<=0||!Double.isFinite(width)||width<0)continue;
            // Party, geometry, and aim are checked again per viewer. Only a public charge, not a target lock.
            show(p,sk,0,hit,s,null,v->{
                if(v==p||v.level()!=p.level())return false;
                if(RADIAL.contains(k)){
                    if(v.distanceToSqr(p)>length*length||!p.getBoundingBox().inflate(length,5,length).intersects(v.getBoundingBox()))return false;
                    return !yes(ally,p,v)&&visible(v,p)&&p.level().clip(new ClipContext(p.position().add(0,1,0),v.getEyePosition(),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.BLOCK;
                }
                Vec3 eye=p.getEyePosition(),dir=p.getLookAngle().normalize(),center=v.position().add(0,v.getBbHeight()*.5,0);
                double t=center.subtract(eye).dot(dir),reach=width+v.getBbWidth()*.5;
                if(t<0||t>length+.8||eye.add(dir.scale(t)).distanceToSqr(center)>reach*reach||yes(ally,p,v)||!visible(v,p))return false;
                double actual=((Number)call(ray,p,eye,dir,length)).doubleValue();
                return t<=actual+.8&&new net.minecraft.world.phys.AABB(eye,eye.add(dir.scale(actual))).inflate(width+.6).intersects(v.getBoundingBox());
            });
        }};
    }
    /** Gaze C uses anonymous vanilla magic: only its own target-matched, synchronous native scope is valid. */
    static ServerPlayer contextOwner(DamageSource source,ServerPlayer target){
        if(source==null||target==null||gazeSky==null||gazeContextFailed||source.getEntity()!=null||
           !source.is(net.minecraft.world.damagesource.DamageTypes.MAGIC))return null;
        try{return (ServerPlayer)call(gazeSky,target);}
        catch(RuntimeException|LinkageError ex){gazeContextFailed=true;CombatReadability.failure(id("thegaze","damage_context"),ex);return null;}
    }
    private static final StackWalker STACK=StackWalker.getInstance();
    static String contextLabel(DamageSource source,ServerPlayer target){
        if(source==null||target==null)return null;
        if(contextOwner(source,target)!=null)return "天穹凝视";
        if(!(source.getEntity() instanceof ServerPlayer caster))return null;
        if(gazeSkill!=null&&!gazeContextFailed&&source.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)){
            try{if(call(gazeSkill,target)==caster)return "凝视法杖";}
            catch(RuntimeException|LinkageError ex){gazeContextFailed=true;CombatReadability.failure(id("thegaze","damage_context"),ex);}
        }
        if(saData!=null&&!saContextFailed&&source.getDirectEntity()==caster&&source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)){
            try{
                if(!yes(saInternal))return null;
                // Projectiles can land during a later cast. Only direct, currently executing pulses have a reliable root skill.
                boolean direct=STACK.walk(st->st.limit(100).anyMatch(f->f.getClassName().equals("pvp.saiyan.ability.SaiyanSkills")&&
                        switch(f.getMethodName()){case "executeBeamPulse","executeRadialBurst","executeAzureVolleyBolt"->true;default->false;}));
                if(!direct)return null;
                Object d=call(saData,caster.getUUID());Object c=d==null?null:read(saCast,d);
                return c==null?null:(String)read(saName,read(saRoot,c));
            }catch(RuntimeException|LinkageError ex){saContextFailed=true;CombatReadability.failure(id("saiyan","damage_context"),ex);}
        }
        return null;
    }
}

