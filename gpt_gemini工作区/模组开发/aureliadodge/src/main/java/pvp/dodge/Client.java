package pvp.dodge;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.client.input.EpicFightKeyMappings;
@Mod.EventBusSubscriber(modid=Dodge.ID,value=Dist.CLIENT) public final class Client {
 static int debt; static long synced;static boolean enabled,held;static Object world;
 static void update(Net.State s){var m=Minecraft.getInstance();world=m.level;enabled=s.enabled();debt=s.debt();synced=m.level==null?0:m.level.getGameTime();}
 static void edge(boolean down){if(!down){held=false;return;}if(held)return;held=true;var m=Minecraft.getInstance();if(!enabled||m.player==null||m.screen!=null||!m.isWindowActive()||m.player.isSpectator())return;
 var o=m.options;Net.CH.sendToServer(new Net.Intent((o.keyUp.isDown()?1:0)-(o.keyDown.isDown()?1:0),(o.keyLeft.isDown()?1:0)-(o.keyRight.isDown()?1:0)));}
 @SubscribeEvent public static void key(InputEvent.Key e){if(e.getAction()!=2&&EpicFightKeyMappings.DODGE.matches(e.getKey(),e.getScanCode()))edge(e.getAction()==1);}
 @SubscribeEvent public static void mouse(InputEvent.MouseButton.Post e){if(EpicFightKeyMappings.DODGE.matchesMouse(e.getButton()))edge(e.getAction()==1);}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){var m=Minecraft.getInstance();if(m.level!=world){world=m.level;enabled=false;held=false;}if(!m.isWindowActive())held=false;}
 @SubscribeEvent public static void hud(RenderGuiOverlayEvent.Post e){var m=Minecraft.getInstance();if(!e.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())||!enabled||m.options.hideGui||m.player==null)return;
 int remaining=(int)Math.max(0,debt-(m.level.getGameTime()-synced));int count=Rules.charges(0,remaining);
 int x=8,y=e.getWindow().getGuiScaledHeight()-28;var g=e.getGuiGraphics();g.drawString(m.font,Component.translatable("hud.aureliadodge.charges",count),x,y-10,0xD6F6FF);
 for(int i=0;i<2;i++){int a=x+i*20;g.fill(a,y,a+18,y+4,0xB0283B4B);int width=i<count?18:i==count?18*(100-((remaining-1)%100+1))/100:0;if(width>0)g.fill(a,y,a+width,y+4,i<count?0xFF72EEE9:0xFF7396A9);}}
}