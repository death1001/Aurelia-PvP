package pvp.banquet67.client;

import net.minecraft.client.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import pvp.banquet67.domain.DomainManager;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.GameType;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayerFactory;

@Mod.EventBusSubscriber(modid="banquet67", value=Dist.CLIENT)
public class StageProbe {
    static int tick,wait;
    static long last;
    static List<Long> frames=new ArrayList<>();
    @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || tick<25)return;
        long n=System.nanoTime();
        if(last!=0) frames.add(n-last);
        last=n;
    }
    static void log(int t) {
        if(frames.isEmpty())return;
        Collections.sort(frames);
        System.out.println("BANQUET_FRAME tick="+t+" n="+frames.size()+" median="+frames.get(frames.size()/2)/1e6+" p95="+frames.get(frames.size()*95/100)/1e6);
        frames.clear();
    }
    @SubscribeEvent public static void step(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(++wait>2200){mc.stop();return;}
        var server=mc.getSingleplayerServer();
        if(mc.player==null || server==null || (tick==0 && mc.screen!=null))return;
        int t=++tick;
        var uuid=mc.player.getUUID();
        if(t>=383 && t<=418) {
            mc.player.getInventory().selected=0;
            mc.options.keyUse.setDown(true);
        }
        if(t==419) mc.options.keyUse.setDown(false);
        server.execute(()->{
            var sp=server.getPlayerList().getPlayer(uuid);
            if(sp==null)return;
            var level=sp.serverLevel();
            var center=new Vec3(.5,151,.5);
            if(t==1) {
                level.setDayTime(13600);
                sp.setGameMode(GameType.CREATIVE);
                for(int x=-28;x<=28;x++)for(int z=-28;z<=28;z++)
                    level.setBlockAndUpdate(new BlockPos(x,150,z),Blocks.DEEPSLATE_TILES.defaultBlockState());
                sp.teleportTo(level,.5,151,11,180,-12);
            }
            if(t==105) DomainManager.activate(level,center,24,List.of(sp));
            if(t==205) {
                DomainManager.clearAll(null);
                sp.setGameMode(GameType.SURVIVAL);
                sp.getAbilities().invulnerable=true;
                sp.onUpdateAbilities();
                sp.getInventory().clearContent();
                sp.getFoodData().setFoodLevel(20);
                sp.getFoodData().setSaturation(20);
                DomainManager.activate(level,center,24,List.of(FakePlayerFactory.getMinecraft(level)));
            }
            if(t==231) System.out.println("CHECK_FULL_FOOD="+sp.getFoodData().getFoodLevel());
            if(t==242)sp.teleportTo(level,32,151,0,180,-10);
            if(t==245)System.out.println("CHECK_XZ="+(sp.position().distanceTo(center)<24));
            if(t==252)sp.teleportTo(level,.5,179,3,180,-10);
            if(t==255)System.out.println("CHECK_Y="+(sp.getY()<=163));
            if(t==275)sp.getFoodData().setFoodLevel(5);
            if(t==431)sp.teleportTo(level,.5,151,26,180,-10);
            if(t==434)System.out.println("CHECK_FED_EXIT="+(sp.getZ()>24.5));
            if(t==765 || t==780) {
                var id=DomainManager.itemDomain(DomainManager.testItem(sp,pvp.banquet67.Banquet67Mod.ARCTIC_SHELL.get(),1));
                if (id==null) {
                    var core=level.getEntitiesOfClass(pvp.banquet67.entity.BanquetCoreEntity.class,
                        new net.minecraft.world.phys.AABB(center,center).inflate(3));
                    if(!core.isEmpty())id=core.get(0).getDomainId();
                }
                System.out.println("CHECK_DAMAGE_"+t+"="+DomainManager.projectileDamage(id,sp,3)+","+DomainManager.projectileDamage(id,sp,1));
            }
            if(t>=205 && t<824 && t%3==0 && !(t>=240 && t<=255) && !(t>=429 && t<=435)) {
                sp.teleportTo(level,.5,151,10,180,t>=684?-22:-11);
                sp.setDeltaMovement(Vec3.ZERO);
            }
            if(t==407)System.out.println("CHECK_USING="+sp.isUsingItem()+" "+sp.getUseItemRemainingTicks());
            if(t==423) System.out.println("BANQUET_EAT="+sp.getFoodData().getFoodLevel());
            if(t==415 || t==610 || t==650) {
                for(var core:level.getEntitiesOfClass(pvp.banquet67.entity.BanquetCoreEntity.class,
                        new net.minecraft.world.phys.AABB(center,center).inflate(2))) {
                    core.setHealth(t==415?54:t==610?32:12);
                }
            }
            if(t==866) {
                System.out.println("CHECK_VOID_REJECT="+!DomainManager.activate(level,center.add(0,14,0),24,List.of(sp)));
                level.setBlockAndUpdate(new BlockPos(0,152,0),Blocks.STONE.defaultBlockState());
                System.out.println("CHECK_WALL_REJECT="+!DomainManager.activate(level,center,24,List.of(sp)));
                level.setBlockAndUpdate(new BlockPos(0,152,0),Blocks.AIR.defaultBlockState());
                DomainManager.clearAll(null);
            }
            if(t==880) {
                sp.setGameMode(GameType.CREATIVE);
                DomainManager.activate(level,center,24,List.of(sp));
            }
            if(t==940) {
                var shell=DomainManager.testItem(sp,pvp.banquet67.Banquet67Mod.ARCTIC_SHELL.get(),1);
                System.out.println("BANQUET_ICE="+DomainManager.tryBreakByArcticShell(level,center.add(0,1.4,0),shell));
            }
            if(t==475)DomainManager.activate(level,center.add(11,0,4),24,List.of(sp));
            if(t==585)DomainManager.onCasterLost(uuid);
            if(t==855)System.out.println("BANQUET_CLEAN="+!DomainManager.hasActiveDomainForCaster(FakePlayerFactory.getMinecraft(level).getUUID()));
        });
        if(t==5) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.options.chatOpacity().set(.1);
        }
        if(Set.of(100,200,465,580,690,815).contains(t))log(t);
        if(Set.of(177,278,365,460,540,670,741,770,779,791,850,944).contains(t))
            Screenshot.grab(mc.gameDirectory,"fix-"+t+".png",mc.getMainRenderTarget(),m->{});
        if(t==978)mc.stop();
    }
}
