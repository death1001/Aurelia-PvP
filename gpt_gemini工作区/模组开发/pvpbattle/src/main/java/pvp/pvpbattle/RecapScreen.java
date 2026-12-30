package pvp.pvpbattle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="pvpbattle",value=Dist.CLIENT)
public final class RecapScreen {
    private static String[] rows; private static int wait; private static boolean seen;
    static void receive(PrivateRecap msg){rows=msg.text().split("\\n",6);seen=false;wait=60;}
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){rows=null;}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END||rows==null)return;
        if(Minecraft.getInstance().screen instanceof DeathScreen){seen=true;return;}if(seen||--wait<=0)rows=null;}
    @SubscribeEvent public static void render(ScreenEvent.Render.Post e){
        if(!(e.getScreen() instanceof DeathScreen s)||rows==null)return;
        int w=s.width,h=s.height,x=5,y,ww;
        int side=w/2-108-2*x,hh=7+rows.length*11;
        if(side>=134){ww=Math.min(side,210);y=Math.max(4,(h-hh)/2);}
        else{ww=Math.min(w-12,242);x=(w-ww)/2;y=h-hh-4;if(y<=h/4+124)return;}
        var g=e.getGuiGraphics();var font=Minecraft.getInstance().font;
        g.fill(x,y,x+ww,y+hh,0xd7191312);g.fill(x,y,x+2,y+hh,0xffe5aa5d);
        for(int i=0;i<rows.length;i++){String line=rows[i];int space=ww-13;
            if(font.width(line)>space)line=font.plainSubstrByWidth(line,space-font.width("…"))+"…";
            g.drawString(font,line,x+6,y+4+11*i,0xffffffff,false);}
    }
}
