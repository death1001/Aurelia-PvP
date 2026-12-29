package test;

import java.io.File;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

@Mod.EventBusSubscriber(modid="crownwitness",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class SkillFlowWitness {
    static final boolean ON=Boolean.getBoolean("king.skillflow.verify");
    static volatile boolean done;
    static volatile int input;
    static volatile int tick, stage=-1, stageStart, castTick; static int cd0,nativeHits;
    static boolean outcome;
    static double startX; static long dodgeDebt;
    static ServerPlayer king;
    static Cow target, nativeDummy, safe;
    static final List<Float> skillHits=new ArrayList<>();
    static final int[] KEYS={90,88,67,66,86,82};
    static final String[] IDS={"Q","E","R","F","V","G"};
    static final int[] LENGTH={42,48,100,90,320,170};
    static void must(boolean b,String s){if(!b) throw new AssertionError(s);}
    static void near(double a,double b,String s){must(Math.abs(a-b)<.025,s+" actual="+a+" expected="+b);}
    static CompoundTag data(){return king.getPersistentData().getCompound("eclipseking:trial_v1").getCompound("combat");}
    static PlayerPatch<?> patch(net.minecraft.world.entity.player.Player p){return EpicFightCapabilities.getEntityPatch(p,PlayerPatch.class);}
    static void fail(Throwable t){System.err.println("SKILL FLOW FAILED "+t);t.printStackTrace();done=true;}
    static void drop(Cow c){if(c!=null)c.discard();}
    static Cow cow(double x,double z){
        Cow c=EntityType.COW.create(king.serverLevel());c.setNoAi(true);c.setNoGravity(true);
        c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        c.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);c.setHealth(1000);
        c.moveTo(king.getX()+x,king.getY(),king.getZ()+z,180,0);king.serverLevel().addFreshEntity(c);return c;
    }
    static void prep(int index){
        drop(target);drop(nativeDummy);drop(safe);target=null;nativeDummy=null;safe=null;stage=index;stageStart=tick;castTick=0;skillHits.clear();nativeHits=0;
        king.teleportTo(king.serverLevel(),.5,121,.5,0,0);
        CompoundTag d=data();d.putInt("sun",8);d.remove("open");d.remove("weak");d.remove("shiftStart");d.remove("formGoal");
        int f=index<=4?1:2;d.putInt("form",f);king.setHealth(d.getInt("max")*(f==1?.95f:.6f));d.remove("down");d.remove("cd"+IDS[index]);
        cd0=d.getInt("cd"+IDS[index]);startX=king.getX();
        if(index==0)target=cow(1.25,0);
        if(index==2)target=cow(0,10);
        if(index==3)target=cow(1.25,0);
        if(index==5){target=cow(2.5,2.5);safe=cow(0,5);}
        // Real client key release/press only, after inventory/pose and server cooldown snapshot settle.
        System.out.println("FLOW PREP "+IDS[index]+" tick="+tick);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent e){
        if(!ON||done||king==null||e.getSource().getEntity()!=king)return;
        if(e.getEntity()!=target&&e.getEntity()!=nativeDummy&&e.getEntity()!=safe)return;
        boolean nativeHit=e.getSource() instanceof EpicFightDamageSource src&&src.isBasicAttack();
        if(e.getEntity()==nativeDummy&&nativeHit){nativeHits++;System.out.println("FLOW NATIVE HIT during "+IDS[stage]+" tick="+tick+" amount="+e.getAmount());}
        if(e.getEntity()==target&&!nativeHit){skillHits.add(e.getAmount());int age=tick-castTick;int expected=stage==0?9:stage==2?(skillHits.size()==1?40:44):stage==3?64:stage==5?100:age;must(Math.abs(age-expected)<=2,"scheduled damage age expected="+expected+", actual="+age);System.out.println("FLOW SKILL HIT "+IDS[stage]+" tick="+tick+" amount="+e.getAmount()+" start="+castTick);}
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
        if(!ON||done||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer()||e.getServer().getPlayerCount()!=1)return;
        king=e.getServer().getPlayerList().getPlayers().get(0);
        try{
            ++tick;
            if(tick==40){
                var s=e.getServer();s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"fill -36 120 -36 36 120 36 minecraft:quartz_block");
                king.teleportTo(king.serverLevel(),.5,121,.5,0,0);king.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                king.getInventory().clearContent();
                var item=ForgeRegistries.ITEMS.getValue(new ResourceLocation("eclipseking","authority"));
                king.setItemSlot(EquipmentSlot.HEAD,new ItemStack(item));
            }
            if(tick==140){must(king.getBbHeight()==1.8f,"transformation");patch(king).toEpicFightMode(true);input=100;}
            if(tick==147)input=104;
            if(tick==156)prep(0);
            if(stage>=0&&stage<6){
                int t=tick-stageStart;CompoundTag d=data();
                if(t==10)input=KEYS[stage];
                if(castTick==0&&d.getInt("cd"+IDS[stage])!=cd0){castTick=tick;System.out.println("FLOW REAL KEY "+IDS[stage]+" accepted tick="+castTick+" CD="+d.getInt("cd"+IDS[stage]));}
                if(t==25)must(castTick!=0,"skill not accepted "+IDS[stage]);
                if(stage==0&&t==38){int prior=d.getInt("cdQ");cd0=prior;input=90;}
                if(stage==0&&t==42){must(d.getInt("cdQ")==cd0,"cooldown rewritten by duplicate key");near(target.getHealth(),952,"Z physical actual");must(skillHits.equals(List.of(48f)),"Z single hit");}
                if(stage==1&&t==45){must(skillHits.isEmpty(),"X miss negative");System.out.println("FLOW X miss, no targets");}
                if(stage==2&&castTick!=0&&tick-castTick==30){nativeDummy=cow(0,2);input=101;}
                if(stage==2&&t==95){must(nativeHits==1,"native attack while C pending");near(nativeDummy.getHealth(),970,"C recovery native damage");near(target.getHealth(),952,"C two scheduled magic impacts");must(skillHits.equals(List.of(24f,24f)),"C hit count");}
                if(stage==3&&castTick!=0&&tick-castTick==19){startX=king.getX();input=102;}
                if(stage==3&&castTick!=0&&tick-castTick==32){input=103;must(Math.abs(king.getX()-startX)>.4,"B movement locked");}
                if(stage==3&&castTick!=0&&tick-castTick==37){must(!king.getTags().contains("aureliadodge.disabled"),"dodge tag not released");dodgeDebt=king.getPersistentData().getLong("AureliaAfterstepFullAt");input=342;} if(stage==3&&castTick!=0&&tick-castTick==46){must(king.getPersistentData().getLong("AureliaAfterstepFullAt")>dodgeDebt,"actual Left Alt did not dodge after B recovery");System.out.println("FLOW DODGE PASS during B lingering cast");} if(stage==3&&t==88){near(target.getHealth(),968,"B delayed damage");must(skillHits.equals(List.of(32f)),"B one magic hit");}
                if(stage==4&&castTick!=0&&tick-castTick==15){startX=king.getX();input=102;}
                if(stage==4&&castTick!=0&&tick-castTick==32){input=103;must(Math.abs(king.getX()-startX)>.4,"V movement locked");}
                if(stage==4&&t==52){must(d.getInt("domain")==0&&king.serverLevel().getEntitiesOfClass(pvp.eclipseking.RoyalRetainer.class,king.getBoundingBox().inflate(32)).size()==2,"V summons two and does not open domain");}
                if(stage==5&&castTick!=0&&tick-castTick==20){must(king.getTags().contains("aureliadodge.disabled"),"R lock tag missing");dodgeDebt=king.getPersistentData().getLong("AureliaAfterstepFullAt");input=342;} if(stage==5&&castTick!=0&&tick-castTick==30){must(king.getPersistentData().getLong("AureliaAfterstepFullAt")==dodgeDebt,"R hard lock allowed dodge");System.out.println("FLOW DODGE PASS ultimate hard-lock rejected");} if(stage==5&&t==90){near(target.getHealth(),1000,"ultimate telegraph no early damage");}
                if(stage==5&&t==150){near(target.getHealth(),920,"ultimate inner damage");near(safe.getHealth(),920,"former safe sector no longer immune");must(skillHits.equals(List.of(80f)),"ultimate one hit");}
                if(t>=LENGTH[stage]){
                    System.out.println("FLOW SKILL PASS "+IDS[stage]+" hits="+skillHits+" nativeHits="+nativeHits);
                    if(stage<5)prep(stage+1);
                    else{drop(target);drop(safe);drop(nativeDummy);e.getServer().getCommands().performPrefixedCommand(e.getServer().createCommandSourceStack(),"eclipseking off "+king.getScoreboardName());stage=6;stageStart=tick;}
                }
            }
            if(stage==6&&tick-stageStart>=12){must(king.getBbHeight()<1.81,"restore height");System.out.println("SKILL FLOW WITNESS PASS all six");done=true;}
            if(tick>1150)throw new AssertionError("timeout");
        }catch(Throwable t){fail(t);}
    }
    static Method mouse,impact;
    static long lastImpact(UUID id)throws Exception{if(impact==null)impact=Class.forName("pvp.eclipseking.KingSync").getMethod("lastImpact",UUID.class);return (long)impact.invoke(null,id);}
    static void button(Minecraft mc,int action)throws Exception{
        if(mouse==null){for(var m:MouseHandler.class.getDeclaredMethods())if(Arrays.equals(m.getParameterTypes(),new Class<?>[]{long.class,int.class,int.class,int.class})){mouse=m;break;}must(mouse!=null,"mouse handler");mouse.setAccessible(true);}
        mouse.invoke(mc.mouseHandler,mc.getWindow().getWindow(),0,action,0);
    }
    static void key(Minecraft mc,int k,int a){mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),k,0,a,0);}
    static boolean release; static boolean cardCheck;
    static long baselineImpact; static int impactStage=-2; static boolean observedImpact;
    static final Set<String> screens=new HashSet<>();
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(!ON||e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();if(done){mc.stop();return;}if(mc.player==null||mc.level==null)return;
        try{
            if(release){button(mc,0);release=false;} if(cardCheck){var f=Class.forName("pvp.eclipseking.client.KingQuickCard").getDeclaredField("showing");f.setAccessible(true);must(!f.getBoolean(null),"F8 card dismissal");System.out.println("FLOW CARD PASS auto display and F8 dismissal");cardCheck=false;}
            int currentStage=stage; if(currentStage!=impactStage){baselineImpact=lastImpact(mc.player.getUUID());impactStage=currentStage;observedImpact=false;} if(currentStage>=0&&currentStage<6){long newest=lastImpact(mc.player.getUUID());if(newest!=baselineImpact){observedImpact=true;must(currentStage!=1&&currentStage!=4,"impact on missed/non-damaging skill");}if(tick-stageStart>=LENGTH[currentStage]-4){must(observedImpact==(currentStage!=1&&currentStage!=4),"impact feedback expected="+(currentStage!=1&&currentStage!=4)+" stage="+currentStage);}} int cmd=input;if(cmd>0){input=0;mc.setWindowActive(true);
              if(cmd==100){mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);patch(mc.player).toEpicFightMode(true);mc.player.setYRot(0);mc.player.setXRot(0);capture(mc,"onboarding.png");}
              else if(cmd==101){button(mc,1);release=true;}
              else if(cmd==102)key(mc,65,1);
              else if(cmd==103)key(mc,65,0);
              else if(cmd==104){var f=Class.forName("pvp.eclipseking.client.KingQuickCard").getDeclaredField("showing");f.setAccessible(true);must(f.getBoolean(null),"auto reference card did not display");capture(mc,"reference_card.png");key(mc,297,1);key(mc,297,0);cardCheck=true;}
              else{key(mc,cmd,1);key(mc,cmd,0);System.out.println("FLOW CLIENT actual keyboard callback key="+cmd);}
            }
            if(stage>=0&&stage<6&&castTick>0&&tick-castTick>=16){String id=IDS[stage]+"_cast.png";if(screens.add(id)){capture(mc,id);Object v=Class.forName("pvp.eclipseking.client.CrownHUD").getMethod("current").invoke(null);must(v!=null,"HUD snapshot");Object clocks=v.getClass().getMethod("clocks").invoke(v);long ready=(long)clocks.getClass().getMethod("at",int.class).invoke(clocks,currentStage);must(ready>mc.level.getGameTime(),"HUD cooldown not shown stage="+currentStage);System.out.println("FLOW HUD COOLDOWN PASS "+IDS[currentStage]+" ready="+ready); }}
        }catch(Throwable t){fail(t);}
    }
    static void capture(Minecraft mc,String id){Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),id,mc.getMainRenderTarget(),message->{});}
}







