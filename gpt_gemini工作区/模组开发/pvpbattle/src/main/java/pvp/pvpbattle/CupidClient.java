package pvp.pvpbattle;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Private status packet only goes to one of the two bonded players. No scoreboard/buff broadcast. */
@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID,value=Dist.CLIENT)
public final class CupidClient {
    private static final ResourceLocation ICON=new ResourceLocation("pvpbattle","textures/item/cupid_arrow.png");
    static boolean active;
    static void receive(boolean v){active=v;}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){active=false;}
    @SubscribeEvent public static void render(RenderGuiOverlayEvent.Post e){
        Minecraft mc=Minecraft.getInstance();
        if(!active||mc.player==null||mc.player.isSpectator()||!mc.player.isAlive()||mc.options.hideGui||mc.level==null
            ||mc.level.dimension()!=Level.OVERWORLD||!e.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id()))return;
        var g=e.getGuiGraphics();int x=mc.getWindow().getGuiScaledWidth()/2-115,y=mc.getWindow().getGuiScaledHeight()-23;
        g.fill(x,y,x+22,y+22,0xd627122b);g.fill(x,y,x+22,y+1,0xfff6c875);
        g.fill(x,y+21,x+22,y+22,0xffad446d);g.blit(ICON,x+1,y+1,20,20,0,0,32,32,32,32);
    }
}