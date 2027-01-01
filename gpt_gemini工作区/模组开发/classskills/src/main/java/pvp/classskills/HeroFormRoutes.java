package pvp.classskills;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Optional server-only integrations. Resolve once per installed mod, and probe on transitions only. */
final class HeroFormRoutes {
    private HeroFormRoutes() {}
    record Route(String id, String monitor, String predicate, String closer, String close, boolean flag) {}
    private static Route suit(String id,String ability,String armor) {
        String prefix="pvp."+id+".";
        return new Route(id,prefix+"ability."+ability+"Abilities","isTransformed",prefix+"item."+armor+"Armor","stop",false);
    }
    static final List<Route> ROUTES=List.of(
        suit("captainamerica","CaptainAmerica","CaptainAmerica"),suit("ironman","IronMan","IronMan"),suit("hulk","Hulk","Hulk"),suit("spiderman","Spider","Spider"),
        new Route("joker","pvp.joker.ability.JokerAbilities","isTransformed","pvp.joker.LifecycleCleanup","cleanup",false),
        new Route("saiyan","pvp.saiyan.ability.SaiyanManager","isWeaponLocked","pvp.saiyan.ability.SaiyanManager","forceResetToNormal",true),
        new Route("thanos","pvp.thanos.ability.ThanosAbilities","isWeaponLocked","pvp.thanos.item.ThanosMorphStorage","completeStopAndRestore",false),
        new Route("taotie","pvp.taotie.TaotieManager","isTransformed","pvp.taotie.TaotieManager","forceReset",false),
        new Route("witherstorm","pvp.witherstorm.WitherStormManager","isTransformed","pvp.witherstorm.WitherStormManager","stop",false));
    private static final java.util.Map<Route, Method> READ=new ConcurrentHashMap<>(), END=new ConcurrentHashMap<>();
    private static final Set<String> REPORTED=ConcurrentHashMap.newKeySet();
    private static final String UNKNOWN="classskills:unresolved";
    private static void report(String key,Throwable t) {
        if(REPORTED.add(key)) LogUtils.getLogger().error("Hero integration {} failed; preserving player equipment",key,t);
    }
    static String normal(String key){return "saiyan_form".equals(key)?"saiyan":key;}
    private static boolean validThread(ServerPlayer p){return p!=null && p.server!=null && p.server.isSameThread();}
    private static String override(ServerPlayer p){var value=ClassSkillsMod.OVERRIDES.get(p.getUUID());return value==null?"":normal(value.loadout().overrideClassId());}
    private static boolean king(ServerPlayer p){return p.getPersistentData().contains("eclipseking:trial_v1") || "eclipseking".equals(override(p));}
    private static boolean journal(ServerPlayer p,Route r){return ("saiyan".equals(r.id)||"thanos".equals(r.id)) && p.getPersistentData().contains(r.id+"_stashed_gear");}
    private static volatile boolean legacyStorm;
    // Prior Storm builds sync the override and mark each real suit part with a bound session UUID.
    // They have no public state or stop API; don't disable other heroes on a partial upgrade.
    private static boolean oldStormSuit(ServerPlayer p) {
        for(var armor:p.getArmorSlots())if(armor.hasTag() && armor.getTag().getBoolean("witherstorm_bound")
                && armor.getTag().hasUUID("witherstorm_session"))return true;
        return false;
    }
    // -1 is an unsupported/broken live integration, not permission to overwrite player gear.
    private static int state(ServerPlayer p,Route r){
        if (r.id.equals(override(p)) || journal(p,r)) return 1;
        if (!ModList.get().isLoaded(r.id)) return 0;
        if (legacyStorm && "witherstorm".equals(r.id))return oldStormSuit(p)?1:0;
        try {
            Method method=READ.get(r);
            if(method==null){method=Class.forName(r.monitor).getMethod(r.predicate,Player.class);READ.put(r,method);}
            return Boolean.TRUE.equals(method.invoke(null,p))?1:0;
        } catch(NoSuchMethodException ex){
            if("witherstorm".equals(r.id)){legacyStorm=true;return oldStormSuit(p)?1:0;}
            report(r.id+".state",ex);return -1;
        } catch(ReflectiveOperationException|LinkageError ex){report(r.id+".state",ex);return -1;}
    }
    static boolean canEnter(ServerPlayer p,String raw) {
        if(!validThread(p)||!p.isAlive()||p.isSpectator()||p.isSleeping()||raw==null||raw.isBlank())return false;
        String id=normal(raw);
        if(king(p)&&!"eclipseking".equals(id))return false;
        for(var r:ROUTES)if(!r.id.equals(id)&&state(p,r)!=0)return false;
        return true;
    }
    static String activeForm(ServerPlayer p) {
        if(!validThread(p))return UNKNOWN;
        if(king(p))return "eclipseking";
        boolean unknown=false;
        for(var r:ROUTES){int s=state(p,r);if(s==1)return r.id;unknown|=s<0;}
        return unknown?UNKNOWN:"";
    }
    static boolean exitRegularForms(ServerPlayer p) {
        if(!validThread(p))return false;
        boolean clean=true;
        for(var r:ROUTES) {
            int state=state(p,r);
            if(state<0){clean=false;continue;}
            if(state==0)continue;
            try {
                Method end=END.get(r);
                if(end==null){Class<?> c=Class.forName(r.closer);end=r.flag?c.getMethod(r.close,ServerPlayer.class,boolean.class):c.getMethod(r.close,ServerPlayer.class);END.put(r,end);}
                if(r.flag)end.invoke(null,p,false);else end.invoke(null,p);
                if(state(p,r)!=0)clean=false;
            }catch(ReflectiveOperationException|LinkageError ex){report(r.id+".exit",ex);clean=false;}
        }
        return clean;
    }
}
