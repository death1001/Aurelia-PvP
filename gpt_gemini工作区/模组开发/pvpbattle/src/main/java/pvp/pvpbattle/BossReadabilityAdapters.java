package pvp.pvpbattle;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;

/**
 * Read-only optional-module bridges. The pinned versions are ABI/geometry approvals, not a
 * dependency: a missing or newer mod keeps its own native effects and damage, never guessed shapes.
 * Entity join tracking avoids walking every loaded entity per tick. No optional types in signatures.
 */
@Mod.EventBusSubscriber(modid="pvpbattle",bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class BossReadabilityAdapters {
    private BossReadabilityAdapters(){}
    private enum Boss {
        DUKE("malga","0.8.0","pvp.malga.Duke"), NIGHT("white_night","2.0.0","pvp.whitenight.entity.VesperCantorEntity"),
        TITAN("zulan_titan","1.0.0","pvp.zulantitan.entity.ZulanTitanEntity"), KING("eclipseking",null,"pvp.eclipseking.RoyalSkills");
        final String mod,version,implementation;
        Boss(String m,String v,String i){mod=m;version=v;implementation=i;}
        Boolean enabled;
        boolean available(){if(enabled==null) enabled=ModList.get().getModContainerById(mod).map(c->this==KING?KingCompatibility.supports(c.getModInfo().getVersion().toString()):version.equals(c.getModInfo().getVersion().toString())).orElse(false);return enabled;}
        void disable(Throwable err){enabled=false;CombatReadability.failure(new ResourceLocation(mod,"readability_adapter"),err);}
    }
    private static ResourceLocation skill(Boss b,String path,String text,int color){
        var id=new ResourceLocation(b.mod,path);CombatReadability.register(new CombatReadability.Skill(id,text,color));return id;
    }
    private static final int FIRE=0xff9451,MOON=0xe1d5ff,AZURE=0x80ceff,GOLD=0xffd87c;
    private static final ResourceLocation CHAIN=skill(Boss.DUKE,"chain_capture","玛尔迦·锁链捕获",FIRE),
        QUAKE=skill(Boss.DUKE,"abyss_hammer","玛尔迦·深渊重锤",FIRE), PILLARS=skill(Boss.DUKE,"eight_pillars","玛尔迦·八柱裁决",FIRE),
        STAR=skill(Boss.DUKE,"inferno_star","玛尔迦·陨星将至",FIRE), RUSH=skill(Boss.DUKE,"execution","玛尔迦·处刑突进",FIRE),
        RIFT=skill(Boss.NIGHT,"rift","白夜·裂隙突斩",MOON), LANCE=skill(Boss.NIGHT,"lance","白夜·贯星枪",MOON),
        VERDICT=skill(Boss.NIGHT,"holy_verdict","白夜·圣裁终斩",MOON), ARRAY=skill(Boss.NIGHT,"sword_array","白夜·剑阵连斩",MOON),
        FLASH=skill(Boss.NIGHT,"sword_flash","白夜·交错剑闪",MOON),
        DASH=skill(Boss.TITAN,"charge_dash","祖蓝·冲锋",AZURE), SWEEP=skill(Boss.TITAN,"light_sweep","祖蓝·光束横扫",AZURE),
        PUNCH=skill(Boss.TITAN,"ground_punch","祖蓝·震地重拳",AZURE), GRAV=skill(Boss.TITAN,"gravity_slam","祖蓝·引力重击",AZURE),
        TOTAL=skill(Boss.KING,"totality_impact","君王·终末日蚀",GOLD), DOMAIN=skill(Boss.KING,"domain_burn","君王·领域灼烧",GOLD),
        RET_BOLT=skill(Boss.KING,"retainer_bolt","君王随从·远袭",GOLD), RET_MELEE=skill(Boss.KING,"retainer_melee","君王随从·近袭",GOLD);
    private static final Map<Entity,State> tracked=new IdentityHashMap<>();
    private static final Map<ServerPlayer,State> royals=new IdentityHashMap<>();
    private static final DangerSpec NOTICE=new DangerSpec(DangerSpec.Shape.NOTICE,0,0,0,1,0,0);
    private static boolean bound;
    private static final class State {
        final Boss boss;Object cast;
        final Map<String,CombatReadability.Warning> handles=new HashMap<>();
        final Set<String> keep=new HashSet<>();
        State(Boss b){boss=b;}
        void sequence(Object seq){if(!Objects.equals(cast,seq)){close();cast=seq;}}
        void close(){for(var w:handles.values())w.close();handles.clear();keep.clear();}
        void finish(){handles.entrySet().removeIf(en->{if(keep.contains(en.getKey())&&en.getValue().active())return false;en.getValue().close();return true;});keep.clear();}
        void show(String part,Entity e,ResourceLocation id,DangerSpec area,long hit,Predicate<ServerPlayer> targets){
            if(hit<=e.level().getGameTime()||area==null||!area.valid())return;
            keep.add(part);
            var w=handles.get(part);
            if(w!=null&&w.active()&&w.hit==hit&&w.area.equals(area))return;
            if(w!=null)w.close();
            if(!boss.available())return;
            Predicate<ServerPlayer> isolated=p->{
                if(!boss.available())return false;
                try{return targets.test(p);}catch(RuntimeException|LinkageError ex){boss.disable(ex);return false;}
            };
            w=CombatReadability.begin(e,id,area,hit,isolated,null);if(w!=null)handles.put(part,w);
        }
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel level)||!(e.getEntity() instanceof Mob mob))return;
        final String name=mob.getClass().getName();for(Boss b:Boss.values())if(b!=Boss.KING&&name.equals(b.implementation)&&b.available()){
            Runnable add=()->{if(!mob.isRemoved()&&mob.level()==level)tracked.computeIfAbsent(mob,k->new State(b));};
            if(level.getServer().isSameThread())add.run();else level.getServer().execute(add);return;
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        tracked.values().forEach(State::close);royals.values().forEach(State::close);tracked.clear();royals.clear();
    }
    public static void tick(MinecraftServer server){
        if(!server.isSameThread())return;
        if(!bound){bound=true;if(Boss.KING.available())for(var id:List.of(DOMAIN,RET_BOLT,RET_MELEE))CombatReadability.bindDamage(id,id);}
        for(var it=tracked.entrySet().iterator();it.hasNext();){
            var en=it.next();var e=en.getKey();var s=en.getValue();
            if(e.isRemoved()||e.getServer()!=server||!e.isAlive()||!s.boss.available()){s.close();it.remove();continue;}
            try{switch(s.boss){case DUKE->duke(e,s);case NIGHT->night(e,s);case TITAN->titan(e,s);default->{}}
                s.finish();}catch(RuntimeException|LinkageError ex){s.close();s.boss.disable(ex);it.remove();}
        }
        if(Boss.KING.available()){
            try {for(ServerPlayer p:server.getPlayerList().getPlayers()){
                Object c=call(cl(Boss.KING.implementation),null,"view",new Class<?>[]{ServerPlayer.class},p);
                if(c==null||!p.isAlive()||fieldInt(c,"type")!=((Number)get(cl(Boss.KING.implementation),null,"G")).intValue())continue;
                State s=royals.computeIfAbsent(p,v->new State(Boss.KING));s.sequence(c);king(p,s,c);
            }}catch(RuntimeException|LinkageError ex){Boss.KING.disable(ex);}
        }
        royals.entrySet().removeIf(en->{var s=en.getValue();s.finish();if(s.handles.isEmpty()||!Boss.KING.available()){s.close();return true;}return false;});
    }
    // Cache optional ABI resolution, including private custom (non-Minecraft/non-remapped) members.
    private record MKey(Class<?> owner,String name,List<Class<?>> sig){}
    private record FKey(Class<?> owner,String name){}
    private static final Map<String,Class<?>> classes=new HashMap<>();
    private static final Map<MKey,Method> methods=new HashMap<>();private static final Map<FKey,Field> fields=new HashMap<>();
    private static final Class<?>[] NONE={}, PLAYER={ServerPlayer.class}, LIVING={LivingEntity.class}, INT={int.class}, STRING={String.class};
    private static Class<?> cl(String n){return classes.computeIfAbsent(n,k->{try{return Class.forName(k,false,BossReadabilityAdapters.class.getClassLoader());}catch(ClassNotFoundException x){throw new IllegalStateException(k,x);}});}
    private static Object call(Class<?> owner,Object self,String name,Class<?>[] sig,Object... args){
        try{Method m=methods.computeIfAbsent(new MKey(owner,name,List.of(sig)),k->{try{var v=owner.getDeclaredMethod(name,sig);v.setAccessible(true);return v;}catch(ReflectiveOperationException x){throw new IllegalStateException(k.toString(),x);}});
            return m.invoke(self,args);}catch(ReflectiveOperationException x){throw new IllegalStateException(name,x);}
    }
    private static Object call(Object self,String n,Class<?>[] sig,Object...args){return call(self.getClass(),self,n,sig,args);}
    private static Object get(Class<?> type,Object self,String n){
        try{return fields.computeIfAbsent(new FKey(type,n),k->{try{var f=type.getDeclaredField(n);f.setAccessible(true);return f;}catch(ReflectiveOperationException x){throw new IllegalStateException(k.toString(),x);}}).get(self);}
        catch(ReflectiveOperationException x){throw new IllegalStateException(n,x);}
    }
    private static int num(Object e,String n){return ((Number)call(e,n,NONE)).intValue();}
    private static int fieldInt(Object e,String n){return ((Number)get(e.getClass(),e,n)).intValue();}
    private static boolean bool(Object e,String n,Class<?>[] sig,Object...a){return Boolean.TRUE.equals(call(e,n,sig,a));}
    private static boolean visible(Entity e,ServerPlayer p){return !e.isInvisibleTo(p)&&e.level()==p.level();}
    private static Vec3 point(CompoundTag t,String k){if(!t.contains(k+"x")||!t.contains(k+"y")||!t.contains(k+"z"))return null;return new Vec3(t.getDouble(k+"x"),t.getDouble(k+"y"),t.getDouble(k+"z"));}
    private static DangerSpec circle(Vec3 c,double r){return c==null?null:new DangerSpec(DangerSpec.Shape.CIRCLE,c.x,c.y,c.z,r,0,0);}
    private static DangerSpec strip(Vec3 a,Vec3 b,double width){
        if(a==null||b==null)return null;double x=b.x-a.x,z=b.z-a.z;return new DangerSpec(DangerSpec.Shape.STRIP,a.x,a.y,a.z,Math.hypot(x,z),Math.atan2(z,x),width);
    }
    private static final Map<Class<?>,Object[]> arts=new HashMap<>(); 
    private static void duke(Entity e,State s){
        CompoundTag tag=(CompoundTag)call(e,"cast",NONE);int seq=tag.getInt("seq");s.sequence(seq);
        if(!tag.contains("start")||!tag.contains("skill"))return;
        Class<?> art=cl("pvp.malga.Art");Object[] values=arts.computeIfAbsent(art,Class::getEnumConstants);int ordinal=tag.getInt("skill");if(ordinal<0||ordinal>=values.length)return;
        Object v=values[ordinal];String kind=((Enum<?>)v).name();
        long start=tag.getLong("start"),now=e.level().getGameTime();int age=(int)(now-start);int at=fieldInt(v,"hit");
        Predicate<ServerPlayer> member=p->visible(e,p)&&bool(e,"member",PLAYER,p);
        Predicate<ServerPlayer> seen=p->member.test(p)&&bool(e,"visible",PLAYER,p);
        Vec3 c=point(tag,"center");double r=tag.getDouble("r");
        switch(kind){
            case "CHAIN"->{if(age>=at)break;for(int i=0;i<Math.min(2,tag.getInt("count"));i++){final int index=i;s.show("chain"+i,e,CHAIN,strip(point(tag,"o"),point(tag,"end"+i),tag.getDouble("width")),start+at,p->seen.test(p)&&!p.isPassenger()&&call(e,"locked",INT,index)==p);}}
            case "QUAKE"->s.show("impact",e,QUAKE,circle(c,r),start+at,seen);
            case "RUSH"->{if(age<at)s.show("rush",e,RUSH,NOTICE,start+at,p->seen.test(p)&&p.distanceToSqr(e)<64*64);}
            case "STAR"->{int h=((Number)call(cl("pvp.malga.Inferno"),null,"hit",new Class<?>[]{CompoundTag.class},tag)).intValue();
                if(age>=h-36)s.show("star",e,STAR,circle(c,r),start+h,member);}
            case "PILLARS"->{if(c==null)break;int[] safe=tag.getIntArray("safe"),times=(int[])get(cl("pvp.malga.Arena"),null,"IMPACT");double rad=tag.getDouble("axis");
                for(int i=0;i<Math.min(times.length,safe.length);i++){int h=times[i];if(age<h-16||age>=h)continue;
                    int mask=safe[i]&255;double height=((Number)((Supplier<?>)get(cl("pvp.malga.Tuning"),null,"HEIGHT")).get()).doubleValue();
                    Predicate<ServerPlayer> allowed=p->member.test(p)&&Math.abs(p.getY()-c.y)<=height;
                    if(mask==0){s.show("wave"+i,e,PILLARS,circle(c,r),start+h,allowed);continue;}
                    for(int j=0;j<8;j++)if((mask&(1<<j))==0&&(mask&(1<<((j+7)&7)))!=0){
                        int n=1;while(n<8&&(mask&(1<<((j+n)&7)))==0)n++;
                        double yaw=rad+(j+(n-1)*.5)*Math.PI/4;
                        s.show("wave"+i+"/"+j,e,PILLARS,new DangerSpec(DangerSpec.Shape.SECTOR,c.x,c.y,c.z,r,yaw,n*Math.PI/8),start+h,allowed);
                    }
                }}
            default->{} // BLAST is handled by MalgaBlastMixin. Native melee/lingering cracks need no second telegraph.
        }
    }
    private static Vec3 pt(Entity e,String k){return (Vec3)call(e,"point",STRING,k);}
    private static void night(Entity e,State s){
        String anim=((Enum<?>)call(e,"getBodyClip",NONE)).name();int t=num(e,"getBodyElapsed");s.sequence(num(e,"getBodySeq"));
        // Stored elapsed is the next animation frame; END of server tick precedes its evaluation by 1.
        long base=e.level().getGameTime()+1L-t;
        Predicate<ServerPlayer> target=p->visible(e,p)&&p.hasLineOfSight(e)&&bool(e,"isValidDamageTarget",LIVING,p);
        switch(anim){
            case "RIFT","LANCE","HOLY_VERDICT"->{boolean rift=anim.equals("RIFT"),lance=anim.equals("LANCE");
                int hit=rift?7:lance?28:32;if(t<=hit&&(rift||lance||t>25))s.show("dash",e,rift?RIFT:lance?LANCE:VERDICT,strip(pt(e,"a"),pt(e,"b"),rift?1.32:lance?1.9:2),base+hit,target);}
            case "ARRAY","FLASH"->{boolean flash=anim.equals("FLASH");int count=flash?6:num(e,"getPhase")==2?3:2;
                for(int i=0;i<count;i++){int lock=12+14*i,hit=lock+9;if(t>lock&&t<=hit)s.show("leg"+i,e,flash?FLASH:ARRAY,strip(pt(e,"a"),pt(e,"b"),1.24),base+hit,target);}
                if(flash&&t>=96&&t<=110)for(int i=0;i<6;i++)s.show("cross"+i,e,FLASH,strip(pt(e,"s"+i),pt(e,"e"+i),1.35),base+110,target);}
            default->{}
        }
    }
    private static void titan(Entity e,State s){
        String anim=((Enum<?>)call(e,"getBodyClip",NONE)).name();int t=num(e,"getBodyElapsed");s.sequence(num(e,"getBodySeq"));
        // Moving/clipped beams, melee boxes and jump-clear waves cannot be expressed as a filled static sector.
        // Notice is cast timing ONLY. Never reveal a hidden NPC or a mini-summon's location.
        if(!bool(e,"isHostile",NONE)||bool(e,"isMiniAlly",NONE))return;
        int hit;double near;ResourceLocation id;
        switch(anim){
            case "CHARGE_DASH"->{hit=12;near=32;id=DASH;}
            case "LIGHT_SWEEP"->{hit=24;near=64;id=SWEEP;}
            case "GROUND_PUNCH"->{if(bool(e,"isBasicMelee",NONE))return;hit=24;near=32;id=PUNCH;}
            case "GRAVITY_PULL"->{if(t<32)return;hit=51;near=32;id=GRAV;}
            default->{return;}
        }
        if(t<hit)s.show("notice",e,id,NOTICE,e.level().getGameTime()+hit-t,p->visible(e,p)&&p.distanceToSqr(e)<=near*near&&p.hasLineOfSight(e)&&bool(e,"isValidHostileCandidate",LIVING,p));
    }
    private static void king(ServerPlayer p,State s,Object c){
        Class<?> rk=cl(Boss.KING.implementation),rt=cl("pvp.eclipseking.Totality");
        if(p.level()!=get(c.getClass(),c,"level"))return;
        int t=((Number)call(rk,null,"age",new Class<?>[]{ServerPlayer.class,c.getClass()},p,c)).intValue();
        int hit=((Number)get(rt,null,"IMPACT")).intValue();if(t<hit-35||t>=hit)return;
        Vec3 anchor=(Vec3)get(c.getClass(),c,"origin");double r=((Number)get(rt,null,"RADIUS")).doubleValue();
        // True damage is tiered three-dimensional distance; no bogus flat circle/safe wedge. Use a local notice.
        s.show("totality",p,TOTAL,NOTICE,p.level().getGameTime()+hit-t,q->visible(p,q)&&q.distanceToSqr(anchor)<=Math.pow(r+12,2)&&q.hasLineOfSight(p)&&
          Boolean.TRUE.equals(call(cl("pvp.eclipseking.Halberd"),null,"target",new Class<?>[]{ServerPlayer.class,LivingEntity.class},p,q)));
    }
}