package test;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import java.io.File;

@Mod("crownwitness")
@Mod.EventBusSubscriber(modid="crownwitness",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public class CrownWitness {
    static int tick;
    // Isolated client acceptance only, never part of the shipping source set.
    static net.minecraft.world.entity.animal.Cow damageDummy;
    static final boolean DAMAGE_PROBE=Boolean.getBoolean("king.damage.verify");
    // Explicit extra path for the native-spear release; previous release witnesses keep their own clock.
    static final boolean GUARD_PROBE=Boolean.getBoolean("king.guard.verify");
    static volatile boolean guardRequest,guardSeen,counterSeen;
    static int guardPhase;
    static java.lang.reflect.Method mouseEvent;
    static void button(Minecraft mc,int button,int press) throws Exception {
        if(mouseEvent==null){for(var m:net.minecraft.client.MouseHandler.class.getDeclaredMethods())
            if(java.util.Arrays.equals(m.getParameterTypes(),new Class<?>[]{long.class,int.class,int.class,int.class})){mouseEvent=m;break;}
            if(mouseEvent==null)throw new AssertionError("GLFW mouse entry");mouseEvent.setAccessible(true);}
        mouseEvent.invoke(mc.mouseHandler,mc.getWindow().getWindow(),button,press,0);
    }
    static void guardClient(Minecraft mc) throws Exception {
        if(!guardRequest || mc.player==null)return;
        var ef=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(mc.player,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
        var sync=Class.forName("pvp.eclipseking.KingSync");
        Object state=sync.getMethod("get",java.util.UUID.class).invoke(null,mc.player.getUUID());
        int melee=state==null?0:(int)sync.getMethod("melee").invoke(state);
        if(guardPhase==0){mc.setWindowActive(true);ef.toEpicFightMode(true);guardPhase++;return;}
        if(!ef.isEpicFightMode())return;
        if(guardPhase==1){button(mc,1,1);guardPhase++;return;}
        if(guardPhase==2&&melee==4){guardSeen=true;button(mc,0,1);guardPhase++;return;}
        if(guardPhase==3){button(mc,0,0);guardPhase++;return;}
        if(guardPhase==4&&melee==5){counterSeen=true;button(mc,1,0);guardPhase++;System.out.println("GUARD CLIENT PASS actual RMB -> wall, held RMB + LMB -> counter");}
    }
    static volatile boolean shot,done;
    static float hpAtZ,hpAtB;
    static float bossHP(net.minecraft.server.level.ServerPlayer p){return p.getPersistentData().getCompound("eclipseking:trial_v1").getCompound("combat").getFloat("hp");}
    static void near(float a,float want,String id){if(Math.abs(a-want)>.01f)throw new AssertionError(id+" actual="+a+" expected="+want);}
    static boolean took;
    static volatile int slot;
    static final boolean SHARED=Boolean.getBoolean("king.gilt.slots");
    @SubscribeEvent public static void test(TickEvent.ServerTickEvent e) {
        if(!Boolean.getBoolean("crown.release.test") || System.getProperty("taotie.vfx.capture")==null || done ||
            e.phase!=TickEvent.Phase.END || !e.getServer().isSingleplayer() || e.getServer().getPlayerCount()!=1)return;
        var p=e.getServer().getPlayerList().getPlayers().get(0);
        var s=e.getServer();
        try {
            ++tick;
            if(tick==40){
                if(GUARD_PROBE){s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"fill -12 120 -12 12 120 12 minecraft:quartz_block");p.teleportTo(p.serverLevel(),0.5,121,0.5,0,0);}
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.getInventory().clearContent();
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"eclipseking give "+p.getScoreboardName());
                var item=ForgeRegistries.ITEMS.getValue(new ResourceLocation("eclipseking","authority"));
                if(item==null || !p.getInventory().contains(new ItemStack(item)))throw new AssertionError("give");
                p.getInventory().clearContent();
                p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(item));
            }
            if(tick==130) {
                if(p.getBbHeight()!=3 || !p.getMainHandItem().is(ForgeRegistries.ITEMS.getValue(new ResourceLocation("eclipseking","halberd"))))
                    throw new AssertionError("transformation");
                shot=true;
            }
            if(SHARED){
                if(DAMAGE_PROBE && tick==136){
                    float before=bossHP(p);p.invulnerableTime=0;
                    p.hurt(p.damageSources().magic(),10);near(before-bossHP(p),8.5f,"10 incoming magic");
                    float move=(float)(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)/p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getBaseValue());
                    near(move,1.4f,"base speed");p.setHealth(p.getHealth()-20);hpAtZ=bossHP(p);
                    System.out.println("PASSIVES LIVE incoming=8.5/10 speed="+move+" ledger="+hpAtZ);
                    damageDummy=net.minecraft.world.entity.EntityType.COW.create(p.serverLevel());
                    damageDummy.setNoAi(true);damageDummy.setNoGravity(true);
                    damageDummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
                    damageDummy.setHealth(100);damageDummy.setPos(p.getX()+1.25,p.getY(),p.getZ());
                    p.serverLevel().addFreshEntity(damageDummy);
                }
                if(tick==137)slot=90;
                if(DAMAGE_PROBE && tick==169){
                    if (Math.abs(damageDummy.getHealth()-52)>0.001) throw new AssertionError("real Z wrong health: "+damageDummy.getHealth());
                    near(bossHP(p)-hpAtZ,7.2f,"Z siphon");hpAtB=bossHP(p);System.out.println("PASSIVES LIVE Z siphon="+(hpAtB-hpAtZ));
                    System.out.println("REAL KEY DAMAGE Z=48, HP 100->52");damageDummy.setHealth(100);damageDummy.invulnerableTime=0;
                    damageDummy.setPos(p.getX()+1.25,p.getY(),p.getZ());
                }
                if(DAMAGE_PROBE && tick==253){
                    if (Math.abs(damageDummy.getHealth()-68)>0.001) throw new AssertionError("real B wrong health: "+damageDummy.getHealth());
                    near(bossHP(p)-hpAtB,4.8f,"B siphon");System.out.println("PASSIVES LIVE B siphon="+(bossHP(p)-hpAtB));
                    System.out.println("REAL KEY DAMAGE B=32, HP 100->68");damageDummy.discard();
                }
                if(tick==175)slot=66;
                if(tick==197){
                    var combat=p.getPersistentData().getCompound("eclipseking:trial_v1").getCompound("combat");
                    if(!combat.contains("cdQ")||!combat.contains("cdF"))throw new AssertionError("shared slots "+combat);
                    System.out.println("GILT CAST PASS Z stomp B vortex");
                }
            }
            if(GUARD_PROBE&&tick==254){guardRequest=true;}
            if(GUARD_PROBE&&tick==330){if(!guardSeen||!counterSeen)throw new AssertionError("real battle guard/counter: "+guardSeen+"/"+counterSeen+" phase="+guardPhase);System.out.println("GUARD SERVER WITNESS PASS");}
            if(tick==(GUARD_PROBE?336:SHARED?262:164))s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"eclipseking off "+p.getScoreboardName());
            if(tick==(Boolean.getBoolean("king.sfx.verify")?600:GUARD_PROBE?355:SHARED?275:176)){
                if(p.getBbHeight()>1.81)throw new AssertionError("cleanup");
                System.out.println("RELEASE WITNESS PASS give wear 80t halberd height restore");
                done=true;
            }
        }catch(Throwable failure){failure.printStackTrace();done=true;}
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(!shot && !done)return;
        var mc=Minecraft.getInstance();
        if(done){mc.stop();return;}
        if(slot!=0 && e.phase==TickEvent.Phase.END){
            int code=slot;slot=0;
            mc.setWindowActive(true);
            for(int action:new int[]{1,0})
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.InputEvent.Key(code,0,action,0));
        }
        if(GUARD_PROBE && e.phase==TickEvent.Phase.END)try{guardClient(mc);}catch(Throwable failure){failure.printStackTrace();done=true;}
        if(!took){took=true;Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),"installed.png",mc.getMainRenderTarget(),c->{});}
    }
}
