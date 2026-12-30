package pvp.pvpbattle;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Only disposable central fixture. */
public final class HolyBellSkillQA {
    private static final Map<UUID,ItemStack> previous=new HashMap<>();
    private static int count;
    static void ck(boolean x,String msg){if(!x)throw new AssertionError("holy bell skill "+msg);System.out.println("[BELL_SKILL_PASS] "+(++count)+" "+msg);}
    static boolean loaded(String mod){if(ModList.get().isLoaded(mod))return true;System.out.println("[BELL_SKILL_SKIP] "+mod+" not loaded");return false;}
    static Class<?> cl(String n)throws Exception{return Class.forName(n);}
    static Field f(Class<?> c,String n)throws Exception{var f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    static Object call(Class<?> c,String name,Class<?>[] types,Object... args)throws Exception{var m=c.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(null,args);}
    static void hold(ServerPlayer p,String id){p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)))));}
    static Object lumen(ServerPlayer p)throws Exception{return ((Map<?,?>)f(cl("pvp.lumenstaff.Spells"),"states").get(null)).get(p.getUUID());}
    public static void prepare(ServerPlayer p)throws Exception{
        if(!loaded("lumenstaff"))return;
        ck(!HolyBell.blocksActiveSkill(p),"fixture pre-domain");previous.put(p.getUUID(),p.getMainHandItem());hold(p,"lumenstaff:piercer");
        call(cl("pvp.lumenstaff.Spells"),"hold",new Class<?>[]{ServerPlayer.class,boolean.class},p,true);
        var s=lumen(p);ck(s!=null&&f(s.getClass(),"beamId").getInt(s)!=0,"native continuous beam actually started");
    }
    public static void run(ServerPlayer p)throws Exception{
        ck(HolyBell.blocksActiveSkill(p),"actual eligible domain actor");
        var saved=previous.getOrDefault(p.getUUID(),p.getMainHandItem());
        try{
            if(loaded("lumenstaff")){
                if(previous.containsKey(p.getUUID())){var s=lumen(p);ck(s!=null&&f(s.getClass(),"beamId").getInt(s)==0&&f(s.getClass(),"holdUntil").getLong(s)==-1,"native active beam canceled on entry");}
                else System.out.println("[BELL_SKILL_SKIP] existing beam fixture not prearmed");
                hold(p,"lumenstaff:piercer");var c=cl("pvp.lumenstaff.Spells");call(c,"hold",new Class<?>[]{ServerPlayer.class,boolean.class},p,true);
                var s=lumen(p);ck(s==null||f(s.getClass(),"beamId").getInt(s)==0,"right-use beam cannot restart");
                call(c,"hold",new Class<?>[]{ServerPlayer.class,boolean.class},p,false);
                call(c,"cast",new Class<?>[]{ServerPlayer.class,int.class},p,1);
                s=lumen(p);ck(s==null||((List<?>)f(s.getClass(),"orbs").get(s)).isEmpty(),"native Lumen skill denied");
            }
            if(loaded("classskills"))classSkill(p);
            if(loaded("guandao")){
                hold(p,"guandao:guandao");long cd=p.getPersistentData().getLong("guandao_cd1");
                ck(Boolean.FALSE.equals(call(cl("pvp.guandao.Magic"),"cast",new Class<?>[]{ServerPlayer.class,int.class},p,1))&&cd==p.getPersistentData().getLong("guandao_cd1"),"native Qinglong denied without cost");
            }
            if(loaded("excalibur")){
                hold(p,"excalibur:excalibur");
                ck(Boolean.FALSE.equals(call(cl("pvp.excalibur.Magic"),"cast",new Class<?>[]{ServerPlayer.class,int.class},p,3)),"native Excalibur charge denied");
            }
            if(loaded("hulk")){
                hold(p,"hulk:morpher");var device=p.getMainHandItem();var old=device.getTag()==null?null:device.getTag().copy();Class<?> a=cl("pvp.hulk.ability.HulkAbilities");
                ck(!Boolean.TRUE.equals(call(a,"isTransformed",new Class<?>[]{Player.class},p)),"Hulk actor starts untransformed");
                call(cl("pvp.hulk.item.HulkArmor"),"toggle",new Class<?>[]{ServerPlayer.class,ItemStack.class},p,device);
                ck(!Boolean.TRUE.equals(call(a,"isTransformed",new Class<?>[]{Player.class},p))&&device.getCount()==1&&Objects.equals(old,device.getTag()),"actual Hulk morph denied: no consumed/locked item");
            }
            if(loaded("saiyan")){
                hold(p,"saiyan:saiyan_morpher");var c=cl("pvp.saiyan.ability.SaiyanManager");Object d=call(c,"getDataIfPresent",new Class<?>[]{UUID.class},p.getUUID()),a=d==null?null:f(d.getClass(),"action").get(d);
                call(c,"requestTransformOrAscend",new Class<?>[]{ServerPlayer.class,InteractionHand.class},p,InteractionHand.MAIN_HAND);
                Object now=call(c,"getDataIfPresent",new Class<?>[]{UUID.class},p.getUUID());ck(now==d&&(now==null||f(now.getClass(),"action").get(now)==a),"native Saiyan awakening denied before escrow");
            }
            if(loaded("eclipseking")){Object r=call(cl("pvp.eclipseking.Crowning"),"eligible",new Class<?>[]{ServerPlayer.class},p);ck(r instanceof String&&r.toString().contains("白夜圣钟"),"crown eligibility seal denial");}
            if(loaded("qinggong"))ck(Boolean.FALSE.equals(call(cl("pvp.Qinggong"),"trySpendExtraJump",new Class<?>[]{ServerPlayer.class,int.class},p,2)),"native enhanced jump refused");
            if(loaded("magicbroom")){
                hold(p,"magicbroom:magic_broom");var broom=p.getMainHandItem();
                ck(broom.getItem().use(p.level(),p,InteractionHand.MAIN_HAND).getResult()==net.minecraft.world.InteractionResult.FAIL&&!p.isUsingItem(),"native magic broom charge denied");
                ck(broom.getItem().finishUsingItem(broom,p.level(),p)==broom&&!p.isPassenger()&&broom.getCount()==1,"late broom finish denied without consuming");
            }
        }finally{p.setItemInHand(InteractionHand.MAIN_HAND,saved);previous.remove(p.getUUID());}
    }
    private static void classSkill(ServerPlayer p)throws Exception{
        Class<?> mod=cl("pvp.classskills.ClassSkillsMod"),api=cl("pvp.classskills.ClassSkillsAPI"),slot=cl("pvp.classskills.ClassSkillsAPI$OverrideSlot"),loadout=cl("pvp.classskills.ClassSkillsAPI$OverrideLoadout"),handler=cl("pvp.classskills.ClassSkillsAPI$OverrideCastHandler");
        @SuppressWarnings("unchecked") Map<UUID,Object> states=(Map<UUID,Object>)f(mod,"OVERRIDES").get(null);Object prev=states.get(p.getUUID());AtomicInteger casts=new AtomicInteger();
        Object proxy=Proxy.newProxyInstance(handler.getClassLoader(),new Class<?>[]{handler},(o,m,args)->{if(m.getName().equals("cast"))casts.incrementAndGet();return null;});
        try{
            List<Object> slots=new ArrayList<>();var c=slot.getConstructor(String.class,String.class,String.class,int.class,int.class);for(int i=0;i<3;i++)slots.add(c.newInstance("pvpbattle:bell_qa"+i,"Fixture","minecraft:stick",0,1));
            call(api,"setOverride",new Class<?>[]{ServerPlayer.class,loadout},p,loadout.getConstructor(String.class,List.class,handler).newInstance("bell_qa",slots,proxy));
            call(mod,"handleCast",new Class<?>[]{ServerPlayer.class,int.class,UUID.class},p,0,null);
            ck(casts.get()==0,"actual class override-handler blocked before its early return");
        }finally{if(prev==null)states.remove(p.getUUID());else states.put(p.getUUID(),prev);call(api,"syncToClient",new Class<?>[]{ServerPlayer.class},p);}
    }
    public static void prepareBasics(ServerPlayer p)throws Exception{
        Class<?> ef=cl("yesman.epicfight.world.capabilities.EpicFightCapabilities"),patchClass=cl("yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch");
        Object patch=call(ef,"getEntityPatch",new Class<?>[]{net.minecraft.world.entity.Entity.class,Class.class},p,patchClass);
        ck(patch!=null,"real Epic Fight server player patch");
        patchClass.getMethod("toEpicFightMode",boolean.class).invoke(patch,true);
        float maximum=((Number)patchClass.getMethod("getMaxStamina").invoke(patch)).floatValue();
        patchClass.getMethod("setStamina",float.class).invoke(patch,maximum);
        ck(Boolean.TRUE.equals(patchClass.getMethod("isEpicFightMode").invoke(patch))&&maximum>0,"real battle mode and stamina ready");
        verifyEpicSlots(p,patch,patchClass);
        if(ModList.get().isLoaded("aureliadodge")){
            Class<?> srv=cl("pvp.dodge.Server"),slotType=cl("yesman.epicfight.skill.SkillContainer");
            Object slot=call(srv,"slot",new Class<?>[]{patchClass},patch);
            ck(slot!=null,"native dodge skill container present");
            call(srv,"grant",new Class<?>[]{ServerPlayer.class,slotType},p,slot);
            ck(Boolean.TRUE.equals(call(srv,"eligible",new Class<?>[]{ServerPlayer.class,slotType},p,slot)),"native ordinary dodge slot granted");
        }
    }
    private static void verifyEpicSlots(ServerPlayer p,Object patch,Class<?> patchClass)throws Exception{
        Class<?> slots=cl("yesman.epicfight.skill.SkillSlots"),slot=cl("yesman.epicfight.skill.SkillSlot");
        Method get=patchClass.getMethod("getSkill",slot);
        for(Object entry:slots.getEnumConstants()){
            String n=((Enum<?>)entry).name();Object container=get.invoke(patch,entry);if(container==null)continue;
            boolean active=Set.of("WEAPON_INNATE","IDENTITY","MOVER").contains(n);
            ck(HolyBellSkillState.blocksEpicSkill(container,patch)==active,"actual EF slot "+n+" active="+active);
            if(active&&Boolean.TRUE.equals(container.getClass().getMethod("hasSkill").invoke(container))){
                var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try{
                    var cast=container.getClass().getMethod("requestCasting",patchClass,net.minecraft.network.FriendlyByteBuf.class);
                    var held=container.getClass().getMethod("requestHold",patchClass,net.minecraft.network.FriendlyByteBuf.class);
                    ck(Boolean.FALSE.equals(cast.invoke(container,patch,data))&&Boolean.FALSE.equals(held.invoke(container,patch,data)),
                       "native equipped EF "+n+" requests denied");
                }finally{data.release();}
            }
        }
    }
    public static void runBasics(ServerPlayer p)throws Exception{
        prepareBasics(p);
        ck(HolyBell.blocksActiveSkill(p),"normal actions tested in active seal");var old=p.getMainHandItem();var off=p.getOffhandItem();p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
        try{
            if(loaded("battleblockguard")){
                Class<?> api=cl("battleblockguard.GuardApi"),srv=cl("battleblockguard.GuardServer"),input=cl("battleblockguard.GuardNet$Input");var ctor=input.getDeclaredConstructor(long.class,int.class,int.class,int.class);ctor.setAccessible(true);long seq=System.nanoTime()&Long.MAX_VALUE;
                ck(call(api,"profile",new Class<?>[]{Player.class},p)!=null,"normal guard profile present");
                try{call(srv,"request",new Class<?>[]{ServerPlayer.class,input},p,ctor.newInstance(seq,1,0,p.getInventory().selected));
                    ck(Boolean.TRUE.equals(call(api,"isGuarding",new Class<?>[]{Player.class},p)),"actual ordinary guard activated");
                }finally{call(srv,"request",new Class<?>[]{ServerPlayer.class,input},p,ctor.newInstance(seq+1,0,0,p.getInventory().selected));}
            }
            if(loaded("aureliadodge"))ck(Boolean.TRUE.equals(call(cl("pvp.dodge.Server"),"cast",new Class<?>[]{ServerPlayer.class,int.class,int.class},p,1,0)),"ordinary directional dodge accepted");
        }finally{p.setItemInHand(InteractionHand.MAIN_HAND,old);p.setItemInHand(InteractionHand.OFF_HAND,off);}
    }
}
