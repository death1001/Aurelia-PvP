package pvp.ironman.client;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid="ironman",value=Dist.CLIENT)
public final class ReactorHud {
    private static int energy=100; private static boolean flight=false;
    public static void update(int e,boolean f){energy=e;flight=f;}
    @SubscribeEvent public static void paint(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();if(!ClientAbilityState.localTransformed()||mc.options.hideGui||mc.player.isSpectator()||(!flight&&energy==100))return;
        var g=event.getGuiGraphics();int x=g.guiWidth()/2-20,y=g.guiHeight()/2+17;
        int lit=energy<=20?0xffffad50:0xff72e6fa;
        g.fill(x-1,y-1,x+41,y+3,0x990d1c29);
        for(int i=0;i<10;i++){int n=Math.max(0,Math.min(3,(energy-i*10)*3/10));g.fill(x+i*4,y,x+i*4+3,y+2,0xff305364);if(n>0)g.fill(x+i*4,y,x+i*4+n,y+2,lit);}
    }
}
