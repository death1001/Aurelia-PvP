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
    static volatile boolean shot,done;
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
                    damageDummy=net.minecraft.world.entity.EntityType.COW.create(p.serverLevel());
                    damageDummy.setNoAi(true);damageDummy.setNoGravity(true);
                    damageDummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
                    damageDummy.setHealth(100);damageDummy.setPos(p.getX()+1.25,p.getY(),p.getZ());
                    p.serverLevel().addFreshEntity(damageDummy);
                }
                if(tick==137)slot=90;
                if(DAMAGE_PROBE && tick==169){
                    if (Math.abs(damageDummy.getHealth()-68)>0.001) throw new AssertionError("real Z wrong health: "+damageDummy.getHealth());
                    System.out.println("REAL KEY DAMAGE Z=32, HP 100->68");damageDummy.setHealth(100);damageDummy.invulnerableTime=0;
                    damageDummy.setPos(p.getX()+1.25,p.getY(),p.getZ());
                }
                if(DAMAGE_PROBE && tick==253){
                    if (Math.abs(damageDummy.getHealth()-68)>0.001) throw new AssertionError("real B wrong health: "+damageDummy.getHealth());
                    System.out.println("REAL KEY DAMAGE B=32, HP 100->68");damageDummy.discard();
                }
                if(tick==175)slot=66;
                if(tick==197){
                    var combat=p.getPersistentData().getCompound("eclipseking:trial_v1").getCompound("combat");
                    if(!combat.contains("cdQ")||!combat.contains("cdF"))throw new AssertionError("shared slots "+combat);
                    System.out.println("GILT CAST PASS Z stomp B vortex");
                }
            }
            if(tick==(SHARED?262:164))s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"eclipseking off "+p.getScoreboardName());
            if(tick==(Boolean.getBoolean("king.sfx.verify")?600:SHARED?275:176)){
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
        if(!took){took=true;Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),"installed.png",mc.getMainRenderTarget(),c->{});}
    }
}
