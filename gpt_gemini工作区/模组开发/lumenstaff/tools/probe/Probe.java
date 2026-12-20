package pvp.lumenstaff.client;
import net.minecraft.client.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import pvp.lumenstaff.*;
@Mod.EventBusSubscriber(modid="lumenstaff",value=Dist.CLIENT)
public class Probe {
 static int tick,wait;
 @SubscribeEvent public static void step(TickEvent.ClientTickEvent e){
    if(e.phase!=TickEvent.Phase.END)return;
    var mc=Minecraft.getInstance();
    if(++wait>2400){mc.stop();return;}
    if(mc.player==null || mc.getSingleplayerServer()==null)return;
    mc.options.pauseOnLostFocus=false;
    var p=mc.player;
    if(mc.screen!=null && tick<1)return;
    int t=++tick;
    var server=mc.getSingleplayerServer();
    var uuid=p.getUUID();
    server.execute(()->{
        var sp=server.getPlayerList().getPlayer(uuid);
        if(sp==null)return;
        if(t==1){
            var level=sp.serverLevel();
            level.setDayTime(6000);
            for(int i=-13;i<=13;i++) for(int j=-13;j<=13;j++)
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(i,150,j),net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES.defaultBlockState());
            sp.teleportTo(level,.5,151,.5,0,0);
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(LumenStaff.PIERCER.get()));
        }
        if(t==295)Spells.cast(sp,3);
    });
    if(t==3){mc.options.setCameraType(CameraType.FIRST_PERSON);p.setYRot(0);p.setXRot(0);}
    if(t>=30&&t<286){
        var points=new java.util.ArrayList<net.minecraft.world.phys.Vec3>();
        double dist=t<225?9:t<245?22:t<265?40:70;
        for(int i=0;i<=10;i++){
            double a=i*.59+t*.057;
            points.add(p.getEyePosition().add(3.75-i*.78,1+.43*Math.sin(a),dist+i*.38+.58*Math.sin(a)));
        }
        LightRenderer.receive(new FxPacket(6,99999,points,8,p.getId(),mc.level.getGameTime()));
    }
    if(t==296)mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    if(t==395)mc.stop();
    if(java.util.Set.of(49,68,83,230,251,275,330,348,380).contains(t))
        Screenshot.grab(mc.gameDirectory,"opt-"+t+".png",mc.getMainRenderTarget(),m->{});
 }
 static long last;
 static java.util.List<Long> frames=new java.util.ArrayList<>();
 @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e){
    if(e.phase!=TickEvent.Phase.END||tick<95||tick>222)return;
    long now=System.nanoTime();
    if(last!=0)frames.add(now-last);
    last=now;
    if(tick>=220 && !frames.isEmpty()){
        frames.sort(null);
        System.out.println("FRAME n="+frames.size()+" median="+frames.get(frames.size()/2)/1e6+" p95="+frames.get(frames.size()*95/100)/1e6);
        frames.clear();last=0;tick=223;
    }
 }
}
