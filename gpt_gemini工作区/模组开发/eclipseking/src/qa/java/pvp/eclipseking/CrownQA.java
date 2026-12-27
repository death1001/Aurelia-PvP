package pvp.eclipseking;

import java.io.File;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class CrownQA {
    static final boolean ENABLE=Boolean.getBoolean("king.crown") && System.getProperty("taotie.vfx.capture")!=null;
    static volatile int t;
    static volatile boolean done;
    static int last;
    static final boolean STRESS=Boolean.getBoolean("king.pressure");
    static long prior;
    static int burst;
    static final java.util.ArrayList<String> frames=new java.util.ArrayList<>();
    @SubscribeEvent public static void timing(TickEvent.RenderTickEvent e) {
        if(!ENABLE || !STRESS || t<400 || t>=1600 || e.phase!=TickEvent.Phase.END)return;
        long now=System.nanoTime();
        if(prior!=0)frames.add((t<1000?"empty":"skills")+","+((now-prior)/1e6));
        prior=now;
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e) {
        if(!ENABLE || done || e.phase!=TickEvent.Phase.END || !e.getServer().isSingleplayer() || e.getServer().getPlayerCount()!=1)return;
        var p=e.getServer().getPlayerList().getPlayers().get(0);
        try {
            int n=++t;
            var l=p.serverLevel();
            if(n==35){
                int x=p.getBlockX(),y=p.getBlockY()+14,z=p.getBlockZ();
                for(int a=-10;a<=10;a++)for(int b=-10;b<=10;b++)l.setBlockAndUpdate(new BlockPos(x+a,y-1,z+b),
                    (a%5==0 || b%5==0?Blocks.POLISHED_ANDESITE:Blocks.STONE_BRICKS).defaultBlockState());
                p.teleportTo(l,x+.5,y,z+.5,0,0);p.setGameMode(GameType.SURVIVAL);
                p.getInventory().clearContent();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(EclipseKing.AUTHORITY.get()));
                l.setDayTime(3300);l.setWeatherParameters(12000,0,false,false);
            }
            if(n==85){
                var hand=InteractionHand.MAIN_HAND;
                var result=EclipseKing.AUTHORITY.get().use(l,p,hand);
                p.setItemInHand(hand,result.getObject());
                System.out.println("CROWN EQUIP "+Crowning.wearing(p)+" "+Crowning.eligible(p));
                if(!Crowning.wearing(p) || Crowning.eligible(p)!=null) throw new AssertionError("crown");
            }
            if(n==164 && Transformation.active(p)) throw new AssertionError("early");
            if(n==166 && !Transformation.active(p)) throw new AssertionError("not active");
            if(n==198) Crowning.victory(e.getServer(),1);
            if(n==266) {Crowning.emit(p,3);Transformation.end(p);}
            if(n==310) Crowning.victory(e.getServer(),2);
            if(n==(STRESS?1680:387)){
                if(Transformation.active(p) || !Crowning.scenes.isEmpty())throw new AssertionError("residue");
                System.out.println("CROWN COMPLETE");done=true;
            }
        }catch(Throwable ex){System.out.println("CROWN FAILED "+ex);ex.printStackTrace();done=true;}
    }
    @SubscribeEvent public static void ui(RenderGuiEvent.Post e){
        if(!ENABLE || t<45 || t>81)return;
        var g=e.getGuiGraphics();var mc=Minecraft.getInstance();
        var stack=new ItemStack(EclipseKing.AUTHORITY.get());
        g.pose().pushPose();g.pose().translate(g.guiWidth()/2-46,g.guiHeight()/2-70,0);g.pose().scale(5,5,5);
        g.renderItem(stack,0,0);g.pose().popPose();
        g.renderTooltip(mc.font,stack,g.guiWidth()/2-120,g.guiHeight()/2+28);
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(!ENABLE || e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(done){
            if(STRESS && !frames.isEmpty()){
                try{java.nio.file.Files.write(java.nio.file.Path.of(System.getProperty("taotie.vfx.capture"),"frames.csv"),frames);}
                catch(Exception failure){throw new RuntimeException(failure);}
                frames.clear();
            }
            mc.stop();return;
        }
        if(mc.player==null || t<40)return;
        int n=t;
        if(STRESS && n>=1000 && n<1600 && n>=1000+burst*60){
            burst++;
            var world=mc.level;
            for(int i=0;i<4;i++){
                var id=java.util.UUID.randomUUID();
                var at=mc.player.position().add((i-1.5)*2,0,-4);
                int skill=i%2==0?6:9;
                KingSync.SKILLS.put(id,new KingSync.SkillView(id,id,skill,world.getGameTime(),at,at,0,skill==6?24:76,1,java.util.List.of(),false,world.dimension().location().toString()));
            }
        }
        if(n>=1600) KingSync.SKILLS.clear();
        mc.options.hideGui=n>=83 && !(n>=182 && n<197);
        mc.options.setCameraType(n>=182 && n<197?CameraType.FIRST_PERSON:CameraType.THIRD_PERSON_FRONT);
        mc.player.yBodyRot=mc.player.yBodyRotO=mc.player.getYRot();
        mc.player.setXRot(n>=182 && n<197?5:-12);
        for(int moment:new int[]{62,76,99,118,137,158,176,192,231,279,344}) {
            if(n>=moment && n<moment+4 && last<moment) {
                last=moment;
                Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),"ritual-"+moment+".png",mc.getMainRenderTarget(),c->{});
            }
        }
    }
}
