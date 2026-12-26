package pvp.crescentbow;

import java.io.File;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// Isolated quick-play client only. Launcher supplies the shared capture directory.
@Mod.EventBusSubscriber(modid="crescentbow",value=Dist.CLIENT)
public final class BowShowcase {
    static final String out=System.getProperty("taotie.vfx.capture","");
    static volatile String pending;
    static volatile boolean first,finished;
    static int t=-100;
    static void place(ServerPlayer p,double y,float pitch){
        p.teleportTo(p.serverLevel(),.5,y,.5,0,pitch);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked=true;
    }
    @SubscribeEvent public static void drive(TickEvent.ServerTickEvent event){
        if(out.isBlank() || event.phase!=TickEvent.Phase.END || event.getServer().getPlayerCount()==0)return;
        var p=event.getServer().getPlayerList().getPlayers().get(0);
        var w=p.serverLevel();
        if(t==20 && !p.getMainHandItem().is(CrescentBowMod.CRESCENT_BOW.get())) throw new AssertionError("No bow");
        t++;
        if(t>=105 && t<=121 && t%4==1 || t>=145 && t<=171 && t%4==1)
            CrescentEngine.onDrawPacket(p,true);
        switch(t){
            case 20 -> {
                p.setGameMode(GameType.CREATIVE);
                p.getInventory().selected=0;
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
                p.getInventory().setItem(0,new ItemStack(CrescentBowMod.CRESCENT_BOW.get()));
                p.inventoryMenu.broadcastChanges();
                w.setDayTime(6000);
                w.setWeatherParameters(12000,0,false,false);
                for(int x=-16;x<=16;x++)for(int z=-14;z<=39;z++)
                    w.setBlockAndUpdate(new BlockPos(x,159,z),Blocks.STONE_BRICKS.defaultBlockState());
                place(p,160,0);
                var h=EntityType.HUSK.create(w);
                h.setPos(.5,160,15.5);h.setNoAi(true);w.addFreshEntity(h);
                first=true;
            }
            case 90 -> place(p,160,0);
            case 113 -> pending="01_draw.png";
            case 121 -> pending="02_gold.png";
            case 123 -> CrescentEngine.onDrawPacket(p,false);
            case 125 -> pending="03_release.png";
            case 129 -> pending="04_hit.png";
            case 170 -> pending="05_late.png";
            case 175 -> {CrescentEngine.cancelDraw(p);first=false;
                for(var h:w.getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class,p.getBoundingBox().inflate(32)))h.discard();
                place(p,160,9);
            }
            case 195 -> CrescentEngine.onFanAttackPacket(p);
            case 197 -> pending="06_fan.png";
            case 215 -> {
                first=true;place(p,160,0);
                for(int x=-3;x<=3;x++)for(int y=160;y<=164;y++)
                    w.setBlockAndUpdate(new BlockPos(x,y,9),Blocks.DEEPSLATE_TILES.defaultBlockState());
            }
            case 225 -> CrescentEngine.onSkillPacket(p,(byte)2,(byte)0,(byte)0);
            case 230 -> pending="07_mirror.png";
            case 248 -> {
                first=false;
                for(int x=-3;x<=3;x++)for(int y=160;y<=164;y++)
                    w.setBlockAndUpdate(new BlockPos(x,y,9),Blocks.AIR.defaultBlockState());
                place(p,160,8);
            }
            case 255 -> CrescentEngine.onSkillPacket(p,(byte)1,(byte)1,(byte)0);
            case 259 -> pending="08_step.png";
            case 260,264,268 -> CrescentEngine.onDrawPacket(p,true);
            case 267 -> pending="09_wings.png";
            case 269 -> first=true;
            case 274 -> pending="10_hover.png";
            case 275 -> CrescentEngine.onDrawPacket(p,false);
            case 300 -> {place(p,160,-50);first=true;}
            case 310 -> CrescentEngine.onSkillPacket(p,(byte)3,(byte)0,(byte)0);
            case 314 -> pending="11_miss.png";
            case 337 -> {first=false;place(p,160,4.1f);}
            case 350 -> {
                if(Tuning.STARFALL_RADIUS.get()!=11.0)throw new AssertionError("Expected 11 block radius");
                CrescentEngine.onSkillPacket(p,(byte)3,(byte)0,(byte)0);
            }
            case 355 -> pending="12_warning.png";
            case 357 -> place(p,160,-11);
            case 364 -> pending="13_crescent.png";
            case 375 -> pending="14_rain.png";
            case 387 -> pending="15_eclipse.png";
            case 421 -> pending="16_clear.png";
            case 425 -> {first=true;place(p,160,0);}
            case 438 -> CrescentEngine.onFanAttackPacket(p);
            case 440 -> pending="17_fan_first.png";
            case 453 -> first=false;
            case 458,462,466,470,474 -> CrescentEngine.onDrawPacket(p,true);
            case 475 -> pending="18_draw_third.png";
            case 477 -> CrescentEngine.onDrawPacket(p,false);
            case 480 -> pending="19_release_third.png";
            case 500 -> finished=true;
        }
    }
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){
        if(out.isBlank() || e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null)return;
        var view=first?CameraType.FIRST_PERSON:CameraType.THIRD_PERSON_BACK;
        if(mc.options.getCameraType()!=view)mc.options.setCameraType(view);
        var file=pending;
        if(file!=null){
            pending=null;
            Screenshot.grab(new File(out),file,mc.getMainRenderTarget(),msg->System.out.println("Bow capture "+file+" "+mc.options.graphicsMode().get()));
        }
        if(finished)mc.stop();
    }
}
