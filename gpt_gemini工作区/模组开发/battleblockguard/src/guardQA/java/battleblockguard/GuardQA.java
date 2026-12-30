package battleblockguard;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.client.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid="battleblockguard",value=Dist.CLIENT)
public final class GuardQA {
    private static volatile int step;private static int checks;private static long sequence=100000;private static boolean wants,started;
    private static GuardApi.Button button=GuardApi.Button.RIGHT;
    private static Mob enemy;private static Object patch;private static Method setStamina,getStamina;
    private static volatile boolean poseVerified,remoteSeen,remoteCleared;private static volatile UUID remoteId;private static volatile boolean remoteClosing;private static boolean damageVerified;
    private static final String OUT=System.getProperty("taotie.vfx.capture","");
    static void ck(boolean b,String msg){if(!b)throw new AssertionError("Guard QA: "+msg);System.out.println("[GUARD_PASS] "+(++checks)+" "+msg);}
    static Method m(Class<?> type,String name,Class<?>... args)throws Exception{var method=type.getDeclaredMethod(name,args);method.setAccessible(true);return method;}
    static Object f(Class<?> type,String name,Object obj)throws Exception{var field=type.getDeclaredField(name);field.setAccessible(true);return field.get(obj);}
    static ItemStack item(String id){return new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id))));}
    static void input(ServerPlayer p,int action){
        var msg=new GuardNet.Input(++sequence,action,button.ordinal(),p.getInventory().selected);
        Minecraft.getInstance().execute(()->GuardNet.NET.sendToServer(msg));
    }
    static void down(ServerPlayer p,GuardApi.Button b){button=b;wants=true;input(p,1);}
    static void up(ServerPlayer p){wants=false;input(p,0);}
    static void stamina(float value)throws Exception{setStamina.invoke(patch,value);}
    static float stamina()throws Exception{return ((Number)getStamina.invoke(patch)).floatValue();}
    static GuardServer.State state(ServerPlayer p)throws Exception{return (GuardServer.State)((Map<?,?>)f(GuardServer.class,"states",null)).get(p.getUUID());}
    public static void begin(ServerPlayer p)throws Exception{
        if(OUT.isBlank()||!net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().toString().contains(".work")||!p.server.isSameThread())throw new IllegalStateException("QA only");
        var ef=Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");var type=Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch");
        patch=ef.getMethod("getEntityPatch",Entity.class,Class.class).invoke(null,p,type);ck(patch!=null,"real EpicFight player patch");
        try{ck(((Number)f(ServerPlayer.class,"f_8921_",p)).intValue()<=0,"vanilla post-respawn protection finished");}catch(NoSuchFieldException ignored){}
        patch.getClass().getMethod("toEpicFightMode",boolean.class).invoke(patch,true);
        getStamina=patch.getClass().getMethod("getStamina");setStamina=patch.getClass().getMethod("setStamina",float.class);
        for(var s:EquipmentSlot.values())if(s.getType()==EquipmentSlot.Type.ARMOR)p.setItemSlot(s,ItemStack.EMPTY);
        p.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);p.setHealth(p.getMaxHealth());p.setAbsorptionAmount(0);
        for(String id:List.of("excalibur:excalibur","eastaff:ea","guandao:guandao","swordmagic:lan_dao","alexweapon:alex_axe","taotie:inferno_claw","thegaze:gaze_staff","lumenstaff:piercer","minecraft:iron_sword","minecraft:iron_axe","epicfight:iron_spear","epicfight:iron_dagger")){
            p.setItemSlot(EquipmentSlot.MAINHAND,item(id));var pr=GuardApi.profile(p);
            ck(pr!=null&&pr.button()==(id.equals("lumenstaff:piercer")?GuardApi.Button.LEFT:GuardApi.Button.RIGHT)&&GuardPose.motionName(pr.stance()).endsWith("GUARD"),"actual weapon profile "+id);
        }
        for(String id:List.of("minecraft:bow","minecraft:crossbow","minecraft:trident","minecraft:shield","captainamerica:shield","eclipseking:halberd")){
            p.setItemSlot(EquipmentSlot.MAINHAND,item(id));ck(GuardApi.profile(p)==null,"preserved native input "+id);
        }
        p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));ck(GuardApi.profile(p)==null,"offhand shield native precedence");
        p.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
        p.teleportTo(p.serverLevel(),p.getX(),p.getY(),p.getZ(),0,0);
        enemy=EntityType.ZOMBIE.create(p.serverLevel());enemy.setNoAi(true);enemy.moveTo(p.getX()+4,p.getY(),p.getZ()+3,0,0);p.serverLevel().addFreshEntity(enemy);
        ck(GuardApi.profile(p)!=null&&GuardServer.blockable(p,p.damageSources().mobAttack(enemy)),"frontal native game damage");
        ck(GuardServer.blockable(p,p.damageSources().indirectMagic(enemy,enemy)),"frontal attributed vanilla magic guardable even when ordinary shield bypasses armor");
        ck(!GuardServer.blockable(p,p.damageSources().fall())&&!GuardServer.blockable(p,p.damageSources().genericKill()),"environment and execution excluded");
        started=true;
        Minecraft.getInstance().execute(()->Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
    }
    static void hit(ServerPlayer p,float raw,float expected)throws Exception{
        p.invulnerableTime=0;p.setHealth(p.getMaxHealth());p.setAbsorptionAmount(0);
        boolean accepted=p.hurt(p.damageSources().mobAttack(enemy),raw);float lost=p.getMaxHealth()-p.getHealth();
        ck(accepted&&Math.abs(lost-expected)<.15f,"actual HP settlement expected "+expected+" got "+lost);
    }
    public static boolean tick(ServerPlayer p)throws Exception{
        step++;if(wants&&step%4==0)input(p,1);
        if(step==4){ck(GuardPose.canHold(p),"real initial EF state valid");down(p,GuardApi.Button.RIGHT);}
        if(step==12){
            ck(GuardApi.isGuarding(p)&&GuardApi.inputHeld(p),"real client C2S press activated server stance");
            ck(poseVerified,"client tracked server guard native composite pose");
            stamina(10);float before=stamina();float r=GuardServer.qualifyingReduction(p,p.damageSources().mobAttack(enemy),10);
            ck(r>.1f&&r<=.701f,"early guard fraction "+r);
            hit(p,10,10*(1-r));ck(Math.abs(stamina()-(before-2))<.01,"one successful hit pays exactly 2 stamina");
            hit(p,10,10*(1-r));ck(Math.abs(stamina()-(before-2))<.01,"same-tick multihit costs no second stamina");
            p.invulnerableTime=0;p.setHealth(p.getMaxHealth());p.setAbsorptionAmount(10);boolean shield=p.hurt(p.damageSources().mobAttack(enemy),10);ck(shield&&p.getHealth()==p.getMaxHealth()&&Math.abs(p.getAbsorptionAmount()-10*r)<.15f,"absorption reduced before actual shield debit");ck(Math.abs(stamina()-(before-2))<.01,"absorption multihit shares same bill");p.setAbsorptionAmount(0);
            p.invulnerableTime=0;p.setHealth(p.getMaxHealth());boolean magic=p.hurt(p.damageSources().indirectMagic(enemy,enemy),10);ck(magic&&Math.abs(p.getMaxHealth()-p.getHealth()-10*(1-r))<.15f,"actual attributed magic reduced equally");ck(Math.abs(stamina()-(before-2))<.01,"magic shares the same paid window");
            damageVerified=true;
        }
        if(step==20){p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));}
        if(step==24){float before=stamina();float hp=p.getMaxHealth();p.setHealth(hp);p.invulnerableTime=0;p.addTag("qa_guard_cancel_damage");try{p.hurt(p.damageSources().mobAttack(enemy),10);}finally{p.removeTag("qa_guard_cancel_damage");}ck(Math.abs(p.getHealth()-hp)<.01&&Math.abs(stamina()-before)<.01,"native canceled LivingHurt spends no stamina");float r=GuardServer.qualifyingReduction(p,p.damageSources().mobAttack(enemy),10);ck(p.getArmorValue()>0&&r>.1,"equipped real armor; guard still held");float toughness=(float)p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);hit(p,10,net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(10,p.getArmorValue(),toughness)*(1-r));p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);}
        if(step==25){var remote=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(p.serverLevel());remoteId=remote.getUUID();GuardNet.stateFor(p,remote,true,GuardServer.now(p));}
        if(step==30){ck(remoteSeen,"actual S2C tracking packet yields separate remote guarded state");var remote=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(p.serverLevel());remoteClosing=true;GuardNet.stateFor(p,remote,false,0);}
        if(step==32){
            ck(GuardApi.isGuarding(p),"long hold kept despite confirmed attacks");ck(remoteCleared,"actual remote false state clears without affecting local stance");
            float r=state(p).clock.reductionAt(GuardServer.now(p));ck(Math.abs(r-.1f)<.0001,"24 ticks reaches minimum 10 percent");
            enemy.moveTo(p.getX(),p.getY(),p.getZ()-3,0,0);ck(!GuardServer.blockable(p,p.damageSources().mobAttack(enemy)),"rear attack not guardable");enemy.moveTo(p.getX(),p.getY(),p.getZ()+3,0,0);
            up(p);
        }
        if(step==35)down(p,GuardApi.Button.RIGHT);
        if(step==39){
            ck(GuardApi.isGuarding(p)&&Math.abs(state(p).clock.reductionAt(GuardServer.now(p))-.1)<.0001,"short release cannot restore 70 percent");
            up(p);
        }
        if(step==51)down(p,GuardApi.Button.RIGHT);
        if(step==56){ck(GuardApi.isGuarding(p)&&state(p).clock.reductionAt(GuardServer.now(p))>.5,"full release restores starting mitigation");p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_AXE));}
        if(step==60){ck(!GuardApi.isGuarding(p),"weapon switch while held disarms");up(p);}
        if(step==73)down(p,GuardApi.Button.RIGHT);
        if(step==80){
            ck(GuardApi.isGuarding(p),"axe valid after physical release");
            stamina(0);ck(GuardServer.qualifyingReduction(p,p.damageSources().mobAttack(enemy),10)==0,"insufficient stamina new billing window yields zero mitigation");
            hit(p,10,10);ck(stamina()<.01,"no stamina charged on failed guard");up(p);
        }
        if(step==99){
            p.setItemSlot(EquipmentSlot.MAINHAND,item("lumenstaff:piercer"));
            Class<?> spells=Class.forName("pvp.lumenstaff.Spells");
            m(spells,"hold",ServerPlayer.class,boolean.class).invoke(null,p,true);
            var state=((Map<?,?>)f(spells,"states",null)).get(p.getUUID());
            ck(state!=null&&((Number)f(state.getClass(),"holdUntil",state)).longValue()>=GuardServer.now(p),"native new right-key beam hold accepted");
            down(p,GuardApi.Button.LEFT);
        }
        if(step==105){
            ck(GuardApi.isGuarding(p)&&GuardApi.profile(p).button()==GuardApi.Button.LEFT,"left-key staff guard actual network");
            Class<?> spells=Class.forName("pvp.lumenstaff.Spells");var st=((Map<?,?>)f(spells,"states",null)).get(p.getUUID());
            ck(st==null||((Number)f(st.getClass(),"holdUntil",st)).longValue()<0,"guard immediately interrupts active beam");
            m(spells,"hold",ServerPlayer.class,boolean.class).invoke(null,p,true);st=((Map<?,?>)f(spells,"states",null)).get(p.getUUID());
            ck(st==null||((Number)f(st.getClass(),"holdUntil",st)).longValue()<0,"simultaneous right hold denied while left guard");
            up(p);
        }
        if(step==118){
            ck(!GuardApi.isGuarding(p)&&damageVerified,"release clears actual state");
            enemy.discard();Minecraft.getInstance().execute(()->Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
            System.out.println("[GUARD_COMPLETE] "+checks);return true;
        }
        return false;
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST) public static void cancellation(net.minecraftforge.event.entity.living.LivingHurtEvent e){if(started&&e.getEntity().getTags().contains("qa_guard_cancel_damage"))e.setCanceled(true);}
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){
        if(!started||OUT.isBlank()||e.phase!=TickEvent.Phase.END)return;
        if(remoteId!=null){var mc=Minecraft.getInstance();if(mc.level!=null){var sample=new net.minecraft.client.player.RemotePlayer(mc.level,new com.mojang.authlib.GameProfile(remoteId,"GuardQAObserver"));boolean on=GuardApi.isGuarding(sample);if(!remoteClosing&&on)remoteSeen=true;if(remoteClosing&&!on)remoteCleared=true;}}
        if(step<10||poseVerified)return;
        try{
            var mc=Minecraft.getInstance();if(mc.player==null||mc.screen!=null||!GuardApi.isGuarding(mc.player))return;
            var nativeClass=Class.forName("battleblockguard.client.GuardPoseClient$Native");var map=(Map<?,?>)f(nativeClass,"APPLIED",null);
            if(map.keySet().stream().anyMatch(a->a instanceof yesman.epicfight.api.client.animation.ClientAnimator animation&&animation.currentCompositeMotion()==yesman.epicfight.api.animation.LivingMotions.BLOCK)){poseVerified=true;Screenshot.grab(new java.io.File(OUT),"03-unified-guard-pose.png",mc.getMainRenderTarget(),message->{});}
        }catch(Exception ex){System.out.println("[GUARD_RENDER_ERROR] "+ex);}
    }
}




