package pvp.hud.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import static pvp.hud.client.SkillBridge.*;

/** Read-only observation of installed server-synchronized transform clients; never writes their caches. */
final class TransformBridge {
    private static final int[] KING_COSTS={1,2,2,3,4,8}, KING_CD={180,240,320,440,1200,1500};
    private static final String KING_SYNC="pvp.eclipseking.KingSync", KING_HUD="pvp.eclipseking.client.CrownHUD";
    private static final String[] KING_NAME={"践踏","征伐","裁决","臣服","王之近卫","终焉"};
    private static final String TAOTIE="pvp.taotie.TaotieClient", THANOS="pvp.thanos.client.ThanosClientKeys",
        SAIYAN="pvp.saiyan.client.SaiyanClientKeys", SHIELD="pvp.captainamerica.client.ShieldKeys";
    private static final Map<String,Optional<Class<?>>> TYPES=new ConcurrentHashMap<>();
    private static final Map<String,Optional<Field>> FIELDS=new ConcurrentHashMap<>();
    private static final Map<String,Optional<Method>> METHODS=new ConcurrentHashMap<>();
    private static Class<?> type(String name){
        return TYPES.computeIfAbsent(name,n->{try{return Optional.of(Class.forName(n,false,TransformBridge.class.getClassLoader()));}
            catch(ReflectiveOperationException|LinkageError|RuntimeException e){return Optional.empty();}}).orElse(null);
    }
    private static Object field(Object object,String n){
        if(object==null)return null; Class<?> c=object instanceof Class<?> cls?cls:object.getClass();
        try{Field f=FIELDS.computeIfAbsent(c.getName()+"#"+n,k->{try{Field f0=c.getDeclaredField(n);return f0.trySetAccessible()?Optional.of(f0):Optional.empty();}
            catch(ReflectiveOperationException|LinkageError|RuntimeException e){return Optional.empty();}}).orElse(null);
            return f==null?null:f.get(object instanceof Class<?>?null:object);}
        catch(ReflectiveOperationException|LinkageError|RuntimeException e){return null;}
    }
    private static Object invoke(Object object,String name,Class<?>[] sig,Object... args){
        if(object==null)return null;Class<?> c=object instanceof Class<?> cls?cls:object.getClass();
        try{Method m=METHODS.computeIfAbsent(c.getName()+"#"+name+Arrays.toString(sig),k->{try{Method m0=c.getDeclaredMethod(name,sig);return m0.trySetAccessible()?Optional.of(m0):Optional.empty();}
            catch(ReflectiveOperationException|LinkageError|RuntimeException e){return Optional.empty();}}).orElse(null);
            return m==null?null:m.invoke(object instanceof Class<?>?null:object,args);}
        catch(ReflectiveOperationException|LinkageError|RuntimeException e){return null;}
    }
    private static Object call(Object o,String n){return invoke(o,n,new Class<?>[0]);}
    private static boolean yes(Object b){return Boolean.TRUE.equals(b);}
    private static Number num(Object n){return n instanceof Number x?x:null;}
    private static int iv(Object o,int fallback){var n=num(o);return n!=null?n.intValue():fallback;}
    private static long lv(Object o,long fallback){var n=num(o);return n!=null?n.longValue():fallback;}
    private static int ticks(Object end,long now){long n=lv(end,-1);return n<0?-1:(int)Math.min(Integer.MAX_VALUE,Math.max(0,n-now));}
    private static KeyMapping bind(Object o){return o instanceof KeyMapping k?k:null;}
    private static String label(KeyMapping key){return key==null||key.isUnbound()?"—":key.getTranslatedKeyMessage().getString();}
    private static ResourceLocation icon(Minecraft mc,Object path){
        ResourceLocation id=path instanceof ResourceLocation r?r:path instanceof String str?ResourceLocation.tryParse(str):null;
        return id!=null&&mc.getResourceManager().getResource(id).isPresent()?id:null;
    }
    private static Slot skill(Minecraft mc,KeyMapping key,String title,Object tex,int cd,int total,boolean eligible){
        var ic=icon(mc,tex);boolean known=cd>=0&&total>=0&&ic!=null&&key!=null;
        return new Slot(label(key),title,ic,known?cd:-1,known?Math.max(total,1):-1,known&&eligible&&cd==0&&!key.isUnbound(),known);
    }
    private static boolean complete(List<Slot> slots){return slots.size()==3&&slots.stream().allMatch(Slot::known);}
    private static Transform active(String id,Track w){return new Transform(id,w,null,null,null,false,true);}
    private static boolean installed(String id){return ModList.get().isLoaded(id);}
    static Transform read(Minecraft mc){
        if(mc.player==null||mc.level==null||mc.getConnection()==null||!mc.player.isAlive()||mc.player.isSpectator())return null;
        try {
            Transform t=king(mc);if(t!=null)return t;
            t=saiyan(mc);if(t!=null)return t;
            t=thanos(mc);if(t!=null)return t;
            t=taotie(mc);if(t!=null)return t;
            t=captain(mc);if(t!=null)return t;
            if(installed("hulk")&&yes(invoke(type("pvp.hulk.client.ClientHulkState"),"isTransformed",new Class<?>[]{UUID.class},mc.player.getUUID())))return active("hulk",null);
            for(String m:List.of("ironman","spiderman","joker")){
                if(installed(m)&&yes(call(type("pvp."+m+".client.ClientAbilityState"),"localTransformed")))return active(m,null);
            }
        }catch(LinkageError|RuntimeException ignored){}
        return null;
    }
    static ResourceLocation overlay(Transform t){
        if(t==null||!t.active())return null;
        return switch(t.source()){
            case "thanos" -> ResourceLocation.fromNamespaceAndPath("thanos","thanos_extra_skills");
            case "saiyan" -> ResourceLocation.fromNamespaceAndPath("saiyan","saiyan_extra_skills");
            case "taotie" -> ResourceLocation.fromNamespaceAndPath("taotie","taotie_hud");
            case "captainamerica" -> ResourceLocation.fromNamespaceAndPath("captainamerica","captainamerica_shield_hud");
            default -> null;
        };
    }
    static int kingJudgmentTicks(){return installed("eclipseking")?iv(call(type(KING_HUD),"localJudgmentTicks"),-1):-1;}
    private static Transform king(Minecraft mc){
        if(!installed("eclipseking"))return null;
        boolean active=yes(invoke(type(KING_SYNC),"clientActive",new Class<?>[]{UUID.class},mc.player.getUUID()));
        Object v=call(type(KING_HUD),"current");
        if(v==null||iv(call(v,"role"),0)!=1)return active?active("eclipseking",null):null;
        Number hp=num(call(v,"hp")),max=num(call(v,"max"));
        boolean authoritative=hp!=null&&max!=null&&Float.isFinite(hp.floatValue())&&Float.isFinite(max.floatValue())&&max.floatValue()>0;
        if(!authoritative)return active("eclipseking",null);
        int phase=iv(call(v,"phase"),-1),sun=iv(call(v,"sun"),-1),blocked=iv(call(v,"blockedMask"),-1),recast=iv(call(v,"recastMask"),-1),fast=iv(call(v,"fastCdMask"),-1);
        Object clocks=call(v,"clocks"),atlas=icon(mc,"eclipseking:textures/gui/regalia_atlas.png");
        if(phase<1||sun<0||blocked<0||recast<0||fast<0||clocks==null||atlas==null)
            return new Transform("eclipseking",null,null,hp.floatValue(),max.floatValue(),true,true);
        Class<?> keys=type("pvp.eclipseking.client.HalberdKeys");List<Slot> ws=new ArrayList<>(), ps=new ArrayList<>();
        for(int i:new int[]{0,1,2,4,3,5}){
            KeyMapping k=bind(invoke(keys,"slot",new Class<?>[]{int.class},i));
            int remain=ticks(invoke(clocks,"at",new Class<?>[]{int.class},i),mc.level.getGameTime());
            boolean isRecast=(recast&(1<<i))!=0;
            int total=(fast&(1<<i))!=0?KING_CD[i]*4/5:KING_CD[i];
            boolean ok=isRecast||(remain==0&&phase>=(i==5?2:1)&&sun>=KING_COSTS[i]&&(blocked&(1<<i))==0&&(i!=5||yes(call(v,"ultReady"))));
            boolean known=remain>=0&&k!=null;
            String title=isRecast?"再施"+KING_NAME[i]:KING_NAME[i];
            ResourceLocation retainer=i==4?icon(mc,"eclipseking:textures/gui/royal_retainer_icon.png"):null; boolean individual=retainer!=null; ResourceLocation pic=individual?retainer:(ResourceLocation)atlas; if(i==4&&!individual)known=false;
            Slot s=new Slot(label(k),title,pic,known?(isRecast?0:remain):-1,known?total:-1,known&&ok&&!k.isUnbound(),known,
                    ItemStack.EMPTY,individual?new Atlas(0,0,24,24,24,24):new Atlas(i*24,0,24,24,168,24));
            (i<3?ws:ps).add(s);
        }
        boolean replace=complete(ws)&&complete(ps);
        return new Transform("eclipseking",new Track("eclipseking",List.copyOf(ws),replace,"王 · 武技"),
             new Track("eclipseking",List.copyOf(ps),replace,"王 · 权柄"),hp.floatValue(),max.floatValue(),true,true);
    }
    private static Transform thanos(Minecraft mc){
        if(!installed("thanos"))return null;
        Object e=call(type("pvp.thanos.client.ClientThanosState"),"local");
        if(!yes(field(e,"transformed"))&&!yes(field(e,"untransforming")))return null;
        if(!yes(field(e,"transformed")))return active("thanos",null);
        if(yes(call(type(THANOS),"weaponOwnsExtraKeys")))return active("thanos",WeaponBridge.read(mc));
        long now=mc.level.getGameTime();String[] key={"KEY_REALITY","KEY_BEAM","KEY_SNAP"};
        String[] end={"realityCdEndTick","beamCdEndTick","snapCdEndTick"};
        String[] total={"REALITY_TICKS","BEAM_TICKS","SNAP_TICKS"};
        String[] titles={"现实宝石","六宝石射线","响指"},assets={"reality_stone","six_beam","snap"};
        List<Slot> slots=new ArrayList<>(); Class<?> keys=type(THANOS),cds=type("pvp.thanos.ability.SkillCooldowns");
        boolean transition=yes(field(e,"untransforming")),beam=yes(field(e,"beamActive")),windup=yes(field(e,"snapWindup"));
        for(int i=0;i<3;i++){
            int cd=ticks(field(e,end[i]),now);
            slots.add(skill(mc,bind(field(keys,key[i])),titles[i],"thanos:textures/gui/"+assets[i]+".png",cd,iv(field(cds,total[i]),-1),!transition&&!beam&&!windup));
        }
        int buff=ticks(field(e,"timeBuffEndTick"),now);String status=transition?"解除过渡":buff>0?"预知"+(buff+19)/20+"s":"灭霸宝石";
        // While an active skill/transition displays its special visual cue, leave the original HUD.
        boolean replace=!transition&&!beam&&!windup&&buff>=0&&complete(slots);
        return active("thanos",new Track("thanos",List.copyOf(slots),replace,status));
    }
    private static Transform saiyan(Minecraft mc){
        if(!installed("saiyan"))return null;
        var e=call(type("pvp.saiyan.client.ClientSaiyanState"),"local");
        if(!yes(call(e,"isTransformed")))return yes(call(e,"isLocked"))?active("saiyan",null):null;
        Object form=field(e,"form"),action=field(e,"action");
        if(form==null)return active("saiyan",null);
        var sk=type("pvp.saiyan.SaiyanSkillId");var keys=type(SAIYAN);long now=mc.level.getGameTime();
        Object rawEnds=field(e,"extraCdEnd"),rawTotals=field(e,"extraCdTotal");
        if(!(rawEnds instanceof long[] ends)||!(rawTotals instanceof int[] totals)||ends.length<3||totals.length<3)return active("saiyan",null);
        boolean blocked=yes(call(action,"blocksSkillInput"));String[] key={"KEY_Z","KEY_X","KEY_C"};List<Slot> slots=new ArrayList<>();
        for(int i=0;i<3;i++){
            Object s=invoke(sk,"forFormSlot",new Class<?>[]{form.getClass(),int.class},form,3+i);
            if(s==null)return active("saiyan",null);
            Object n=field(s,"displayName");
            boolean used=s instanceof Enum<?> en&&en.name().equals("SSJ4_X")&&yes(call(e,"isSsj4LimitUsed"));
            slots.add(skill(mc,bind(field(keys,key[i])),String.valueOf(n),field(s,"iconTexture"),ticks(ends[i],now),totals[i],!blocked&&!used));
        }
        String status=String.valueOf(field(form,"displayName"));
        if(yes(call(e,"isKaioken")))status+="·界王拳";else if(yes(call(e,"isSsj4Limit")))status+="·极限";else if(yes(call(e,"isSsj3Boost")))status+="·爆气";
        boolean special=String.valueOf(action).equals("TRANSFORM")||String.valueOf(action).equals("UNTRANSFORM");
        return active("saiyan",new Track("saiyan",List.copyOf(slots),!special&&complete(slots),status));
    }
    private static Transform taotie(Minecraft mc){
        if(!installed("taotie"))return null;Class<?> c=type(TAOTIE);
        if(!yes(field(c,"active")))return null;
        Object cd=field(c,"clawCds"),tot=field(c,"CLAW_TOTAL_CDS"),ks=field(c,"CLAW_KEYS"),pics=field(c,"CLAW_ICONS");
        if(!(cd instanceof int[] cds)||!(tot instanceof int[] totals)||!(ks instanceof KeyMapping[] keys)||!(pics instanceof ResourceLocation[] icons)||
            cds.length!=3||totals.length!=3||keys.length!=3||icons.length!=3)return active("taotie",null);
        boolean held=yes(call(c,"holdingClawAndActive"));String[] names={"狱炎裂爪","魔爪贯空","炼狱乱舞"};
        List<Slot> slots=new ArrayList<>();for(int i=0;i<3;i++)slots.add(skill(mc,keys[i],names[i],icons[i],cds[i],totals[i],held));
        int stacks=iv(field(c,"stacks"),-1),devour=iv(field(c,"devourTicks"),-1),max=iv(field(type("pvp.taotie.TaotieStats"),"MAX_DEVOUR_STACKS"),-1);
        // Retain native channeling HUD; never suppress the devour progress bar.
        return active("taotie",new Track("taotie",List.copyOf(slots),devour==0&&stacks>=0&&max>0&&complete(slots),stacks<0||max<=0?"魔武饕餮":"吞噬 "+stacks+"/"+max));
    }
    private static Transform captain(Minecraft mc){
        if(!installed("captainamerica")||!yes(call(type("pvp.captainamerica.client.ClientAbilityState"),"localTransformed")))return null;
        Class<?> c=type(SHIELD);boolean held=yes(call(c,"usable"));
        if(!held)return active("captainamerica",null);
        Object cd=field(c,"CLIENT_CD"),tot=field(c,"COOLDOWN_SECONDS"),ks=field(c,"KEYS"),pics=field(c,"ICONS");
        if(!(cd instanceof int[] cds)||!(tot instanceof int[] totals)||!(ks instanceof KeyMapping[] keys)||!(pics instanceof ResourceLocation[] icons)||
            cds.length!=3||totals.length!=3||keys.length!=3||icons.length!=3)return active("captainamerica",null);
        List<Slot> slots=new ArrayList<>();String[] titles={"回旋飞盾","壁垒护盾","振金弹跳"};
        for(int i=0;i<3;i++)slots.add(skill(mc,keys[i],titles[i],icons[i],cds[i],totals[i]*20,held));
        return active("captainamerica",new Track("captainamerica",List.copyOf(slots),complete(slots),"振金盾牌"));
    }
}
