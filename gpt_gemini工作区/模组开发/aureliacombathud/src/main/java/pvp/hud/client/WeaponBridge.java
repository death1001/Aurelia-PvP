package pvp.hud.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Read-only adapters for the actual Forge 1.20.1 combat client caches.
 * No invocation of game actions, no packet sending and no native bytecode modifications.
 * The optional dependencies are looked up lazily: a mismatched mod version fails open to its native HUD.
 */
final class WeaponBridge {
    private WeaponBridge(){}
    private static final Map<String, Optional<Class<?>>> CLASSES = new HashMap<>();
    private static final Map<String, Optional<Field>> FIELDS = new HashMap<>();
    private static final Map<String, Optional<Method>> METHODS = new HashMap<>();
    private static final Map<String,String> OVERLAYS = Map.of(
        "thegaze","gaze_skills","guandao","guandao_skills", "excalibur","saber_skills", "eastaff","ea_skills",
        "crescentbow","crescentbow_hud","lumenstaff","piercer_skills","starbolt","starbolt_hud",
        "alexweapon","alexweapon_skills","swordmagic","skills","captainamerica","captainamerica_shield_hud");

    static ResourceLocation overlay(SkillBridge.Track t){
        if(t==null)return null;
        String path=OVERLAYS.get(t.source());
        return path==null ? null : new ResourceLocation(t.source(),path);
    }

    static SkillBridge.Track read(Minecraft mc) {
        if(mc==null||mc.player==null||!mc.player.isAlive()||mc.player.isSpectator()) return null;
        for(String id:List.of("thegaze","guandao","excalibur","eastaff","crescentbow","lumenstaff","starbolt","alexweapon","captainamerica","swordmagic")){
            if(!ModList.get().isLoaded(id))continue;
            try {
                SkillBridge.Track track=switch(id){
                    case "thegaze" -> direct(mc,id,"abyss.GazeSkills","holding","abyss.Sigils","abyss.Sigils","cds","total",new String[]{"凝视之眼","无处遁形","天穹凝视"});
                    case "guandao" -> direct(mc,id,"pvp.guandao.Saber","holding","pvp.guandao.client.Client","pvp.guandao.client.Client","cds","total",new String[]{"青龙摆尾","单刀赴会","青龙断岳"});
                    case "excalibur" -> direct(mc,id,"pvp.excalibur.Saber","holding","pvp.excalibur.client.Client","pvp.excalibur.client.Client","cds","total",new String[]{"风王铁槌","阿瓦隆","誓约光波"});
                    case "eastaff" -> direct(mc,id,"pvp.eastaff.Ea","holding","pvp.eastaff.client.Client","pvp.eastaff.client.Client","cds","total",new String[]{"裂界","天之锁","王之财宝"});
                    case "crescentbow" -> direct(mc,id,"pvp.crescentbow.BowHand","active","pvp.crescentbow.client.CrescentHud","pvp.crescentbow.client.CrescentKeys","skillRem","skillTotal",new String[]{"凌月踏空","折月回风矢","落星贯月阵"});
                    case "lumenstaff" -> direct(mc,id,"pvp.lumenstaff.StaffHand","active","pvp.lumenstaff.client.StaffHud","pvp.lumenstaff.client.StaffKeys","remaining","total",new String[]{"星轮八曜","天罚刻印","曙光之龙"});
                    case "starbolt" -> direct(mc,id,"pvp.starbolt.CrossbowHand","active","pvp.starbolt.client.StarboltHud","pvp.starbolt.client.StarboltKeys","skillRem","skillTotal",new String[]{"战术滑步","磁锚绊索箭","过载星瀑"});
                    case "alexweapon" -> alex(mc);
                    case "captainamerica" -> shield(mc);
                    case "swordmagic" -> swordmagic(mc);
                    default -> null;
                };
                if(track!=null) return track;
            } catch(ReflectiveOperationException|LinkageError|RuntimeException ignored) {
                // Keep native overlays untouched whenever their bridge cannot be proven safe.
            }
        }
        return null;
    }

    private static Class<?> type(String name)throws ClassNotFoundException{
        var v=CLASSES.get(name);
        if(v==null){try{v=Optional.of(Class.forName(name,false,WeaponBridge.class.getClassLoader()));}
            catch(ClassNotFoundException|LinkageError e){v=Optional.empty();}
            CLASSES.put(name,v);}
        if(v.isEmpty())throw new ClassNotFoundException(name);
        return v.get();
    }
    private static Field field(Class<?> c,String name)throws NoSuchFieldException{
        String id=c.getName()+"#"+name;
        Optional<Field> v=FIELDS.get(id);
        if(v==null){try{Field f=c.getDeclaredField(name);v=f.trySetAccessible()?Optional.of(f):Optional.empty();}
            catch(NoSuchFieldException ex){v=Optional.empty();}FIELDS.put(id,v);}
        return v.orElseThrow(()->new NoSuchFieldException(id));
    }
    private static Method method(Class<?> c,String name,Class<?>... p)throws NoSuchMethodException{
        String id=c.getName()+"#"+name+java.util.Arrays.toString(p);
        Optional<Method> v=METHODS.get(id);
        if(v==null){try{Method m=c.getDeclaredMethod(name,p);v=m.trySetAccessible()?Optional.of(m):Optional.empty();}
            catch(NoSuchMethodException ex){v=Optional.empty();}METHODS.put(id,v);}
        return v.orElseThrow(()->new NoSuchMethodException(id));
    }
    private static boolean gate(String c,String name,Minecraft mc)throws ReflectiveOperationException{
        return Boolean.TRUE.equals(method(type(c),name,Player.class).invoke(null,mc.player));
    }
    private static Object val(Class<?> c,String name)throws ReflectiveOperationException{return field(c,name).get(null);}
    private static int integer(Class<?> c,String name)throws ReflectiveOperationException{return field(c,name).getInt(null);}
    private static boolean bool(Class<?> c,String name)throws ReflectiveOperationException{return field(c,name).getBoolean(null);}
    private static String key(KeyMapping k){return k.isUnbound()?"未绑定":k.getTranslatedKeyMessage().getString();}
    private static String sec(int ticks){return Integer.toString(Math.max(0,(ticks+19)/20))+"秒";}
    private static SkillBridge.Slot slot(Minecraft mc, KeyMapping k,String label,ResourceLocation icon,int cooldown,int duration,boolean ready) {
        boolean valid=cooldown>=0 && duration>=0 && icon!=null && mc.getResourceManager().getResource(icon).isPresent();
        int size=icon==null?32:switch(icon.getNamespace()){case "guandao","crescentbow" ->20; case "lumenstaff","starbolt" ->48;default ->32;};
        return new SkillBridge.Slot(key(k),label,icon,valid?cooldown:-1,valid?duration:0,valid&&ready&&!k.isUnbound(),valid,net.minecraft.world.item.ItemStack.EMPTY,new SkillBridge.Atlas(0,0,size,size,size,size));
    }
    private static SkillBridge.Track direct(Minecraft mc,String id,String gateClass,String gateMethod,String hudClass,String keysClass,
                                             String remField,String totalField,String[] labels)throws ReflectiveOperationException{
        if(!gate(gateClass,gateMethod,mc))return null;
        Class<?> hud=type(hudClass),keys=type(keysClass);
        int[] rem=(int[])val(hud,remField),total=(int[])val(hud,totalField);
        KeyMapping[] bindings=(KeyMapping[])val(keys,"KEYS");
        ResourceLocation[] icons=(ResourceLocation[])val(hud,"ICONS");
        if(rem.length!=3||total.length!=3||bindings.length!=3||icons.length!=3)return null;
        List<SkillBridge.Slot> slots=new ArrayList<>(3);
        String detail="";
        boolean preserve=false;
        int follow=0,overdrive=0;
        if(id.equals("guandao")){
            int stacks=integer(hud,"stacks"), charge=integer(hud,"charge");
            follow=integer(hud,"follow");
            detail="叠层 "+stacks+"/3"+(charge>0?" · 蓄势 "+sec(charge):"")+(follow>0?" · 追击 "+sec(follow):"");
        } else if(id.equals("excalibur")){
            // Central charge stage, radius, damage and range cannot be reduced to a single string without losing information.
            preserve=bool(hud,"charging");
            if(preserve)detail="蓄力 "+integer(hud,"chargeTicks")+"/"+integer(hud,"chargeMax");
        } else if(id.equals("starbolt")){
            int ammo=integer(hud,"ammo"),max=integer(hud,"maxAmmo");
            int recharge=integer(hud,"rechargeRem"), heavy=integer(hud,"heavyRem");
            overdrive=integer(hud,"overdriveRem");
            detail="弹匣 "+ammo+"/"+max+(ammo<max?" · 回充 "+sec(recharge):heavy>0?" · 重击 "+sec(heavy):"")+(overdrive>0?" · 过载 "+sec(overdrive):"");
        } else if(id.equals("crescentbow")){
            // Native charge reticle and precise draw meter intentionally retained.
            int hover=integer(hud,"hoverRem"),fan=integer(hud,"fanRem");
            preserve=bool(hud,"drawing")||hover>0||integer(hud,"feedbackLife")>0;
            detail=hover>0?"踏空 "+sec(hover):fan>0?"散射 "+sec(fan):"";
        }
        for(int i=0;i<3;i++){
            boolean alternate=(id.equals("guandao")&&i==1&&follow>0);
            boolean ready=rem[i]<=0 || alternate;
            slots.add(slot(mc,bindings[i],labels[i],icons[i],alternate?0:rem[i],Math.max(0,total[i]),ready));
        }
        return track(id,slots,!preserve,detail);
    }

    private static SkillBridge.Track track(String id,List<SkillBridge.Slot> slots,boolean allowed,String detail){
        boolean replaceable=allowed&&slots.size()==3&&slots.stream().allMatch(s->s.known());
        return new SkillBridge.Track(id,List.copyOf(slots),replaceable,detail);
    }

    private static SkillBridge.Track alex(Minecraft mc)throws ReflectiveOperationException{
        Class<?> state=type("com.alexweapon.client.ClientSkillState");
        if(!Boolean.TRUE.equals(method(state,"isHoldingAlexAxe").invoke(null)))return null;
        Class<?> keys=type("com.alexweapon.client.ModKeyBindings"),hud=type("com.alexweapon.client.AlexHudOverlay");
        int[] rem=(int[])val(state,"remainingTicks"),total=(int[])val(state,"totalTicks");
        ResourceLocation[] icons=(ResourceLocation[])val(hud,"SKILL_ICONS");
        List<SkillBridge.Slot> slots=new ArrayList<>(3);
        String[] labels={"战神震岳","裂空闪袭","英灵降世"};
        for(int i=0;i<3;i++){
            KeyMapping k=(KeyMapping)val(keys,"SKILL_"+(i+1));
            slots.add(slot(mc,k,labels[i],icons[i],rem[i],total[i],rem[i]<=0));
        }
        int spirit=integer(state,"spiritRemainingTicks"),spiritTotal=integer(state,"spiritTotalTicks");
        String detail=spirit>0?"英灵 "+sec(spirit)+"/"+sec(spiritTotal):"";
        // The native spirit glow/refresh flash is represented only as time, so the full native HUD stays active.
        return track("alexweapon",slots,spirit<=0&&integer(state,"refreshFlashTicks")<=0,detail);
    }

    private static SkillBridge.Track shield(Minecraft mc)throws ReflectiveOperationException{
        Class<?> hud=type("pvp.captainamerica.client.ShieldKeys");
        if(!Boolean.TRUE.equals(method(hud,"usable").invoke(null)))return null;
        KeyMapping[] ks=(KeyMapping[])val(hud,"KEYS");ResourceLocation[] ic=(ResourceLocation[])val(hud,"ICONS");
        int[] rem=(int[])val(hud,"CLIENT_CD"),seconds=(int[])val(hud,"COOLDOWN_SECONDS");
        String[] labels={"飞盾","盾墙","弹射"};
        List<SkillBridge.Slot> slots=new ArrayList<>(3);
        for(int i=0;i<3;i++)slots.add(slot(mc,ks[i],labels[i],ic[i],rem[i],seconds[i]*20,rem[i]<=0));
        return track("captainamerica",slots,true,"");
    }

    private static SkillBridge.Track swordmagic(Minecraft mc)throws ReflectiveOperationException{
        Class<?> client=type("swordmagic.client.Client");
        Object load=method(client,"held").invoke(null);if(load==null)return null;
        long clock=field(client,"clock").getLong(null);
        Map<?,?> timers=(Map<?,?>)val(client,"timers");
        KeyMapping[] ks=(KeyMapping[])val(client,"keys");
        List<SkillBridge.Slot> slots=new ArrayList<>(3);boolean complete=true;
        Class<?> skill=type("swordmagic.IWeaponSkill");
        for(int i=0;i<3;i++){
            Object s=method(type("swordmagic.IMultiSkillWeapon$Loadout"),"at",int.class).invoke(load,i);
            if(s==null){complete=false;slots.add(new SkillBridge.Slot(key(ks[i]),"",null,-1,0,false,false));continue;}
            ResourceLocation id=(ResourceLocation)method(skill,"id").invoke(s);
            ResourceLocation icon=(ResourceLocation)method(skill,"icon").invoke(s);
            String name=((Component)method(skill,"name").invoke(s)).getString();
            Object timer=timers.get(id);int rem=0,total=(Integer)method(skill,"cooldownTicks").invoke(s);
            if(timer!=null){
                long end=field(timer.getClass(),"end").getLong(timer);
                rem=(int)Math.max(0,Math.min(Integer.MAX_VALUE,end-clock));total=field(timer.getClass(),"total").getInt(timer);
            }
            slots.add(slot(mc,ks[i],name,icon,rem,total,rem<=0));
        }
        Class<?> flair=type("swordmagic.client.Flair");
        int hits=integer(flair,"hits"),life=integer(flair,"life");
        return track("swordmagic",slots,complete,life>0?"连击 "+hits:"");
    }
}
