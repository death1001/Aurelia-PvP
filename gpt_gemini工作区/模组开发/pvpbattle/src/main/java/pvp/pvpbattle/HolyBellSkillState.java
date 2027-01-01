package pvp.pvpbattle;

import java.lang.reflect.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/** Version-pinned, per-entrant cancellation. No global damage cancellation, entity search, inventory wipe or cooldown refund. */
public final class HolyBellSkillState {
    private HolyBellSkillState(){}
    private static final Map<String,String> VERSIONS=Map.ofEntries(
        Map.entry("classskills","1.0.1"),Map.entry("saiyan","1.0.0"),Map.entry("thanos","1.0.0"),
        Map.entry("hulk","1.0.0"),Map.entry("ironman","1.2.0"),Map.entry("captainamerica","1.0.0"),
        Map.entry("joker","1.1.1"),Map.entry("spiderman","1.2.1"),Map.entry("taotie","1.1.0"),
        Map.entry("witherstorm","1.0.0"),Map.entry("lumenstaff","1.3.1"),
        Map.entry("guandao","1.3.2"),Map.entry("eastaff","2.1.0"),Map.entry("excalibur","1.3.0"),
        Map.entry("thegaze","1.2.0"),Map.entry("arcanegrapple","1.2.0"),Map.entry("magicbroom","1.0.0"),Map.entry("swordmagic","1.4.0"),Map.entry("crescentbow","3.0.0"),Map.entry("epicfight","20.14.17"));
    private static final Set<String> failed=new HashSet<>();
    private static final Map<String,Boolean> versions=new HashMap<>();
    private static final Map<String,Class<?>> classes=new HashMap<>();
    private static final Map<String,Field> fields=new HashMap<>();
    private static final Map<String,Method> methods=new HashMap<>();
    private static boolean odmV2(){return versions.computeIfAbsent("arcane_2",k->ModList.get().getModContainerById("arcanegrapple").map(c->c.getModInfo().getVersion().getMajorVersion()==2).orElse(false));}
    private static boolean version(String mod,String version){return versions.computeIfAbsent(mod+"@"+version,k->ModList.get().getModContainerById(mod).map(c->version.equals(c.getModInfo().getVersion().toString())).orElse(false));}
    private static boolean modernRig(){return odmV2()||version("arcanegrapple","3.0.0-alpha1")||version("arcanegrapple","3.0.0-alpha2");}
    private static boolean supported(String mod){
        if("arcanegrapple".equals(mod)&&modernRig() || "spiderman".equals(mod)&&version(mod,"1.3.0"))return true;
        return versions.computeIfAbsent(mod,m->ModList.get().getModContainerById(m).map(c->("eclipseking".equals(m)?KingCompatibility.supports(c.getModInfo().getVersion().toString()):Objects.equals(VERSIONS.get(m),c.getModInfo().getVersion().toString()))).orElse(false));
    }
    private static Class<?> cls(String n){return classes.computeIfAbsent(n,k->{try{return Class.forName(k,false,HolyBellSkillState.class.getClassLoader());}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}});}
    private static Field f(Class<?> c,String n){return fields.computeIfAbsent(c.getName()+"#"+n,k->{try{Field x=c.getDeclaredField(n);x.setAccessible(true);return x;}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}});}
    private static Object get(Class<?> c,String n,Object target){try{return f(c,n).get(target);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
    private static Object get(Object x,String n){return get(x.getClass(),n,x);}
    private static void set(Object x,String name,Object val){try{f(x.getClass(),name).set(x,val);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
    private static Method meth(Class<?> c,String n,Class<?>... arg){String key=c.getName()+"#"+n+Arrays.toString(arg);return methods.computeIfAbsent(key,k->{try{Method m=c.getDeclaredMethod(n,arg);m.setAccessible(true);return m;}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}});}
    private static Object call(Class<?> c,String n,Class<?>[] arg,Object[] val,Object target){try{return meth(c,n,arg).invoke(target,val);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
    private static Object playerCall(Class<?> c,String n,ServerPlayer p){return call(c,n,new Class<?>[]{ServerPlayer.class},new Object[]{p},null);}
    private static Map<?,?> map(Class<?> c,String n){return (Map<?,?>)get(c,n,null);}
    private static Object remove(Class<?> c,String n,ServerPlayer p){return map(c,n).remove(p.getUUID());}
    private static boolean has(Class<?> c,String n,ServerPlayer p){return map(c,n).containsKey(p.getUUID());}
    private static void run(String key,String mod,ServerPlayer p,Consumer<ServerPlayer> work){
        if(p==null||!p.server.isSameThread()||failed.contains(key)||!supported(mod))return;
        try{work.accept(p);}catch(RuntimeException|LinkageError ex){failed.add(key);CombatReadability.failure(new ResourceLocation(mod,"holy_bell_"+key),ex);}
    }
    /** Used solely for native toggle entry; an existing real transformation may always be undone. */
    public static boolean transformed(ServerPlayer p,String mod){
        if(p==null||!supported(mod))return false;
        try{
            if(mod.equals("witherstorm"))return has(cls("pvp.witherstorm.WitherStormManager"),"active",p);
            String clazz=switch(mod){
                case "hulk"->"pvp.hulk.ability.HulkAbilities";
                case "ironman"->"pvp.ironman.ability.IronManAbilities";
                case "captainamerica"->"pvp.captainamerica.ability.CaptainAmericaAbilities";
                case "joker"->"pvp.joker.ability.JokerAbilities";
                case "spiderman"->"pvp.spiderman.ability.SpiderAbilities";
                default->null;};
            return clazz!=null&&Boolean.TRUE.equals(call(cls(clazz),"isTransformed",new Class<?>[]{Player.class},new Object[]{p},null));
        }catch(RuntimeException|LinkageError ex){CombatReadability.failure(new ResourceLocation(mod,"holy_bell_toggle"),ex);return false;}
    }
    public static boolean anyBlocked(Collection<ServerPlayer> players){if(players==null)return false;for(ServerPlayer p:players)if(HolyBell.blocksActiveSkill(p))return true;return false;}
    public static void cancelContinuous(ServerPlayer p){
        run("epic","epicfight",p,HolyBellSkillState::cancelEpicHold);
        cancelLumen(p);cancelSaiyan(p);cancelEa(p);cancelSaber(p);cancelTaotie(p);cancelArcane(p);
        run("broom","magicbroom",p,HolyBellSkillState::broom);
        run("landao","swordmagic",p,HolyBellSkillState::landao);
        run("crescent","crescentbow",p,HolyBellSkillState::crescent);
        run("thanos","thanos",p,HolyBellSkillState::thanos);
        run("hulk","hulk",p,HolyBellSkillState::hulk);
        if(version("spiderman","1.3.0"))run("spider","spiderman",p,HolyBellSkillState::spider);
        run("captain","captainamerica",p,x->nativeCancel(cls("pvp.captainamerica.ability.CaptainAmericaAbilities"),x));
        run("ironman","ironman",p,HolyBellSkillState::ironman);
        run("joker","joker",p,x->remove(cls("pvp.joker.ability.JokerAbilities"),"GRAPPLES",x));
        run("gaze","thegaze",p,HolyBellSkillState::gaze);
        run("guandao","guandao",p,HolyBellSkillState::guandao);
        run("wither","witherstorm",p,HolyBellSkillState::wither);
        run("warrior","classskills",p,HolyBellSkillState::warrior);
        cancelKingHalberd(p);cancelKing(p);
    }
    public static void cancelLumen(ServerPlayer p){run("lumen","lumenstaff",p,x->playerCall(cls("pvp.lumenstaff.Spells"),"interruptForGuard",x));}
    public static void cancelSaiyan(ServerPlayer p){run("saiyan","saiyan",p,HolyBellSkillState::saiyan);}
    public static boolean denySaiyanCommit(ServerPlayer p,Object data){
        if(!HolyBell.blocksActiveSkill(p)||data==null)return false;
        try{return get(data,"action") instanceof Enum<?> a&&a.name().equals("TRANSFORM");}
        catch(RuntimeException|LinkageError ex){CombatReadability.failure(new ResourceLocation("saiyan","holy_bell_commit"),ex);return false;}
    }
    private static void saiyan(ServerPlayer p){
        Class<?> manager=cls("pvp.saiyan.ability.SaiyanManager"),data=cls("pvp.saiyan.ability.SaiyanPlayerData");
        Object d=call(manager,"getDataIfPresent",new Class<?>[]{UUID.class},new Object[]{p.getUUID()},null);if(d==null)return;
        String action=((Enum<?>)get(d,"action")).name();long now=p.level().getGameTime();
        if(action.equals("TRANSFORM")&&!Boolean.TRUE.equals(call(data,"isTransformed",new Class<?>[0],new Object[0],d))){
            // Initial transformation already escrowed gear. Restore through the native full rollback, not a stale lock.
            call(manager,"forceResetToNormal",new Class<?>[]{ServerPlayer.class,boolean.class},new Object[]{p,false},null);return;
        }
        Object cast=get(d,"activeCast");boolean cancel=cast!=null||action.equals("TRANSFORM");
        if(action.equals("TRANSFORM"))set(d,"ascendProtectEndTick",0L);
        if(cast!=null&&Boolean.TRUE.equals(get(cast,"damagePhaseCommitted"))){
            Object penalty=get(cast,"commitDowngradeForm");
            if(penalty!=null){
                call(data,"clearActionToIdle",new Class<?>[]{long.class},new Object[]{now},d);
                // A committed terminal skill still pays its original downgrade cost, avoiding a silencing exploit.
                call(cls("pvp.saiyan.ability.SaiyanSkills"),"applyCommitmentDowngrade",
                    new Class<?>[]{ServerPlayer.class,data,cls("pvp.saiyan.SaiyanForm"),long.class},new Object[]{p,d,penalty,now},null);
                cancel=false;
            }
        }
        if(cancel){call(data,"clearActionToIdle",new Class<?>[]{long.class},new Object[]{now},d);
            call(manager,"broadcastSnapshot",new Class<?>[]{ServerPlayer.class,boolean.class},new Object[]{p,false},null);}
        set(d,"barrageHeld",false);set(d,"jumpHeld",false);
        call(manager,"stopFlight",new Class<?>[]{ServerPlayer.class,data,boolean.class},new Object[]{p,d,false},null);
    }
    private static void thanos(ServerPlayer p){
        Class<?> c=cls("pvp.thanos.ability.ThanosAbilities");
        boolean any=remove(c,"PUNCH_TICK",p)!=null;any|=remove(c,"SNAP_BURST_TICK",p)!=null;any|=remove(c,"ACTIVE_BEAMS",p)!=null;
        if(any)call(c,"broadcastState",new Class<?>[]{ServerPlayer.class,int.class,int.class,boolean.class},new Object[]{p,0,0,false},null);
    }
    private static final Map<Class<?>,Optional<Method>> CANCEL_ENTRIES=new HashMap<>();
    private static boolean nativeCancel(Class<?> c,ServerPlayer p){
        var m=CANCEL_ENTRIES.computeIfAbsent(c,k->{try{return Optional.of(k.getMethod("cancelActiveSkills",ServerPlayer.class));}catch(NoSuchMethodException e){return Optional.empty();}});
        if(m.isEmpty())return false;
        try{m.get().invoke(null,p);return true;}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private static void spider(ServerPlayer p){
        Class<?> c=cls("pvp.spiderman.ability.SpiderAbilities");if(nativeCancel(c,p))return;
        Object grip=map(c,"GRIPS").get(p.getUUID());
        if(grip!=null){set(grip,"climbing",false);set(grip,"expires",Long.MIN_VALUE);}
    }
    private static void hulk(ServerPlayer p){
        Class<?> c=cls("pvp.hulk.ability.HulkAbilities");
        if(nativeCancel(c,p))return;
        // Gamma and the original Hulk declare identical mod versions. Probe the ABI; keep rage and cooldowns.
        try{Class<?> gamma=Class.forName("pvp.hulk.ability.GammaCombat",false,c.getClassLoader());
            Object state=map(gamma,"states").get(p.getUUID());
            if(state!=null)set(state,"cast",null);
            return;
        }catch(ClassNotFoundException legacy){}
        boolean any=remove(c,"SUPER_JUMP_START",p)!=null;any|=remove(c,"PENDING_ROAR_TICK",p)!=null;
        if(any)call(c,"broadcastState",new Class<?>[]{ServerPlayer.class,int.class,int.class,boolean.class},new Object[]{p,0,0,false},null);
    }
    private static void ironman(ServerPlayer p){
        Class<?> c=cls("pvp.ironman.ability.IronManAbilities"),fx=cls("pvp.ironman.ability.IronManFx");
        if(nativeCancel(c,p))return;
        boolean flight=has(c,"FLIGHT_UNTIL",p);
        // Preserve the airborne spent-flight latch; only landing may unlock it.
        try{c.getDeclaredMethod("stopFlight",ServerPlayer.class);
            if(flight)playerCall(c,"stopFlight",p);
        }catch(NoSuchMethodException legacy){remove(c,"FLIGHT_UNTIL",p);remove(c,"FLIGHT_START",p);if(flight)playerCall(fx,"stopJetpack",p);}
        remove(c,"FLIGHT_ASCENDING",p);
        remove(c,"FULLPOWER_QUEUE",p);remove(c,"FULLPOWER_NEXT",p);
        if(remove(c,"SPIN_DISC",p)!=null)playerCall(fx,"playSpinStop",p);
    }
    private static void gaze(ServerPlayer p){
        if(remove(cls("abyss.GazeSkills"),"charging",p)!=null){
            int cancel=((Number)get(cls("abyss.S2CGazeEclipsePacket"),"CANCEL",null)).intValue();
            call(cls("abyss.Gaze"),"send",new Class<?>[]{ServerPlayer.class,int.class},new Object[]{p,cancel},null);
        }
    }
    public static void cancelEa(ServerPlayer p){run("ea","eastaff",p,x->{
        if(remove(cls("pvp.eastaff.Magic"),"casts",x)==null)return;
        Class<?> motion=cls("pvp.eastaff.Net$Motion");
        try{var ctor=motion.getDeclaredConstructor(int.class,int.class,long.class);ctor.setAccessible(true);Object packet=ctor.newInstance(x.getId(),0,0L);
            call(cls("pvp.eastaff.Net"),"near",new Class<?>[]{ServerLevel.class,Vec3.class,Object.class},new Object[]{x.serverLevel(),x.position(),packet},null);
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    });}
    public static void cancelSaber(ServerPlayer p){run("saber","excalibur",p,x->{
        Class<?> c=cls("pvp.excalibur.Magic");Object wave=map(c,"waves").get(x.getUUID());
        if(wave!=null&&!Boolean.TRUE.equals(get(wave,"released")))playerCall(c,"cancel",x);
        // Do not erase a light wave already released into the world.
    });}
    public static void cancelTaotie(ServerPlayer p){run("taotie","taotie",p,x->{
        playerCall(cls("pvp.taotie.ClawSkills"),"clearPlayer",x);
        call(cls("pvp.taotie.TaotieManager"),"setDevourHolding",new Class<?>[]{ServerPlayer.class,boolean.class},new Object[]{x,false},null);
    });}
    public static void cancelArcane(ServerPlayer p){run("arcane","arcanegrapple",p,x->{
        Class<?> c=cls("arcane.Grapples");
        if(modernRig()){playerCall(c,"releaseOdm",x);return;}
        Object hook=remove(c,"ACTIVE",x);
        if(hook!=null)call(hook.getClass(),"retractByPlayer",new Class<?>[]{ServerPlayer.class},new Object[]{x},hook);
        // Official forceClear resets charges; remove only the controlled glide and preserve the original charge cost.
        remove(c,"glides",x);
    });}
    private static void guandao(ServerPlayer p){
        Class<?> c=cls("pvp.guandao.Magic");Object s=map(c,"states").get(p);
        if(s==null)return;
        if(((Number)get(s,"action")).intValue()==0&&((Number)get(s,"follow")).intValue()==0)return;
        call(cls("pvp.guandao.Motions"),"stop",new Class<?>[]{ServerPlayer.class,s.getClass()},new Object[]{p,s},null);
        call(s.getClass(),"cancel",new Class<?>[0],new Object[0],s);
    }
    private static void wither(ServerPlayer p){
        Object state=map(cls("pvp.witherstorm.WitherStormManager"),"active").get(p.getUUID());if(state==null)return;
        boolean active=get(state,"center")!=null||((Number)get(state,"end")).longValue()>0||!((List<?>)get(state,"rays")).isEmpty();
        if(!active)return;
        set(state,"center",null);set(state,"burst",0L);set(state,"end",0L);((List<?>)get(state,"rays")).clear();
        call(state.getClass(),"sync",new Class<?>[0],new Object[0],state);
        // Existing independently spawned WitherBombEntity objects are retained.
    }
    private static final Set<String> EF_ACTIVE=Set.of("WEAPON_INNATE","IDENTITY","MOVER");
    private static boolean epicActiveSlot(Object container)throws ReflectiveOperationException {
        if(container==null)return false;
        Object slot=container.getClass().getMethod("getSlot").invoke(container);
        return slot instanceof Enum<?> e&&EF_ACTIVE.contains(e.name());
    }
    public static boolean blocksEpicSkill(Object container,Object patch){
        if(container==null||patch==null||!supported("epicfight"))return false;
        try{
            Object actual=patch.getClass().getMethod("getOriginal").invoke(patch);
            return actual instanceof ServerPlayer p&&HolyBell.blocksActiveSkill(p)&&epicActiveSlot(container);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            CombatReadability.failure(new ResourceLocation("epicfight","holy_bell_active_slot"),ex);return false;
        }
    }
    private static void cancelEpicHold(ServerPlayer p){
        try{
            Class<?> patchType=cls("yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch");
            Object patch=cls("yesman.epicfight.world.capabilities.EpicFightCapabilities")
                .getMethod("getEntityPatch",net.minecraft.world.entity.Entity.class,Class.class).invoke(null,p,patchType);
            if(patch==null)return;
            Object holding=patchType.getMethod("getHoldingSkill").invoke(patch);
            if(holding==null)return;
            Object skill=cls("yesman.epicfight.skill.modules.HoldableSkill").getMethod("asSkill").invoke(holding);
            Object container=patchType.getMethod("getSkill",cls("yesman.epicfight.skill.Skill")).invoke(patch,skill);
            if(epicActiveSlot(container))patchType.getMethod("resetHolding").invoke(patch);
            // Never interrupt native basic combo, guard, dodge/wakeup or an unknown slot/animation.
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private static void landao(ServerPlayer p){
        Class<?> c=cls("swordmagic.LanDaoTasks"),task=cls("swordmagic.LanDaoTasks$Task");
        // Unfired portions of a caster-controlled volley only; already-launched waves and placed Domain are retained.
        ((List<?>)get(c,"bursts",null)).removeIf(b->get(task,"caster",b)==p);
    }
    private static void crescent(ServerPlayer p){
        Object s=map(cls("pvp.crescentbow.CrescentEngine"),"STATES").get(p.getUUID());
        if(s!=null&&((Number)get(s,"hoverUntilTick")).longValue()>0){set(s,"hoverUntilTick",0L);set(s,"dirty",true);}
        // Preserve native fall grace and ordinary bow draw/shoot state.
    }
    private static void broom(ServerPlayer p){
        if(p.isUsingItem()&&p.getUseItem().getItem().getClass().getName().equals("starbroom.BroomItem"))p.stopUsingItem();
        var ride=p.getVehicle();if(ride==null||!ride.getClass().getName().equals("starbroom.MagicBroomEntity"))return;
        var escrow=p.getPersistentData().getCompound("magicbroom.ride");
        // Only dismount a proven native escrow. Native removePassenger recovers the item once and grants 60t fall grace.
        if(escrow.hasUUID("Vehicle")&&escrow.getUUID("Vehicle").equals(ride.getUUID())
                &&!net.minecraft.world.item.ItemStack.of(escrow.getCompound("Stack")).isEmpty())p.stopRiding();
    }
    private static void warrior(ServerPlayer p){
        Class<?> c=cls("pvp.classskills.skills.WarriorSkills");
        if(remove(c,"ACTIVE_CHARGES",p)!=null){
            UUID mod=(UUID)get(c,"CHARGE_KB_UUID",null);var attribute=p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if(attribute!=null)attribute.removeModifier(mod);
        }
    }
    public static void denyKingIntent(ServerPlayer p,Object move,int op){
        run("king_reply","eclipseking",p,k->{
            Class<?> result=cls("pvp.eclipseking.KingSync$Result");
            call(cls("pvp.eclipseking.KingSync"),"reply",new Class<?>[]{ServerPlayer.class,int.class,int.class,result},
                new Object[]{k,get(move,"sequence"),op,get(result,"LOCKED",null)},null);
        });
    }
    public static void cancelKingHalberd(ServerPlayer p){run("king_halberd","eclipseking",p,k->{
        Class<?> h=cls("pvp.eclipseking.Halberd");Object move=playerCall(h,"view",k);if(move==null)return;
        int pending=((Number)get(move,"pending")).intValue();
        if(pending!=0){set(move,"pending",0);denyKingIntent(k,move,pending);}
        if(!Objects.equals(get(move,"type"),get(h,"COUNTER",null)))return;
        // Only interrupt a paid RIPOSTE in progress. Leave idle, sweep/rise/slam, shield wall and cooldown intact.
        set(move,"type",0);set(move,"last",0);set(move,"nextUntil",-1);set(move,"buffered",false);
        Class<?> r=cls("pvp.eclipseking.Regalia");call(r,"interrupt",new Class<?>[0],new Object[0],playerCall(r,"of",k));
    });}
    public static void cancelKing(ServerPlayer p){run("king","eclipseking",p,HolyBellSkillState::king);}
    private static void king(ServerPlayer p){
        playerCall(cls("pvp.eclipseking.Crowning"),"cancel",p);
        Class<?> c=cls("pvp.eclipseking.RoyalSkills");Object cast=map(c,"casts").get(p);
        if(cast==null)return;
        Class<?> r=cls("pvp.eclipseking.Regalia");Object regalia=playerCall(r,"of",p);
        call(r,"interrupt",new Class<?>[0],new Object[0],regalia);
        call(c,"stop",new Class<?>[]{ServerPlayer.class,cast.getClass()},new Object[]{p,cast},null);
        call(c,"dodgeLock",new Class<?>[]{ServerPlayer.class,boolean.class},new Object[]{p,false},null);
        // Previously deployed royal retainers, trails and separate domains intentionally remain independent.
    }
}
