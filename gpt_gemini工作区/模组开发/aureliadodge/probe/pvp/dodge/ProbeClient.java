package pvp.dodge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraft.client.*;
import net.minecraft.client.CameraType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.InputEvent;
import org.lwjgl.glfw.GLFW;
import java.io.File;
@Mod.EventBusSubscriber(modid=Dodge.ID,value=Dist.CLIENT) public final class ProbeClient{
 static int count=0;static final File out=new File(System.getProperty("taotie.vfx.capture","."));
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(!Boolean.getBoolean("dodge.qa")||e.phase!=TickEvent.Phase.END)return;var m=Minecraft.getInstance();if(m.player==null||m.level==null||m.screen!=null||!Client.enabled||!m.isWindowActive())return;count++;
 if(count==460){m.options.setCameraType(CameraType.THIRD_PERSON_BACK);MinecraftForge.EVENT_BUS.post(new InputEvent.Key(GLFW.GLFW_KEY_LEFT_ALT,0,GLFW.GLFW_PRESS,0));}
 if(count>=461&&count<=467){MinecraftForge.EVENT_BUS.post(new InputEvent.Key(GLFW.GLFW_KEY_LEFT_ALT,0,GLFW.GLFW_REPEAT,0));System.out.println("DODGE_QA clientstep "+count+" pos="+m.player.position()+" echoes="+Echo.frames.size()+" debt="+Client.debt);if(count==465)shot(m,"thirdperson.png");}
 if(count==469)MinecraftForge.EVENT_BUS.post(new InputEvent.Key(GLFW.GLFW_KEY_LEFT_ALT,0,GLFW.GLFW_RELEASE,0));
 if(count==490){m.options.setCameraType(CameraType.FIRST_PERSON);MinecraftForge.EVENT_BUS.post(new InputEvent.Key(GLFW.GLFW_KEY_LEFT_ALT,0,GLFW.GLFW_PRESS,0));}
 if(count>=491&&count<=498)System.out.println("DODGE_QA firstperson "+count+" pos="+m.player.position()+" echoes="+Echo.frames.size()+" debt="+Client.debt);if(count==494)shot(m,"firstperson.png");
 if(count==496)MinecraftForge.EVENT_BUS.post(new InputEvent.Key(GLFW.GLFW_KEY_LEFT_ALT,0,GLFW.GLFW_RELEASE,0));
 if(count==520)m.stop();}
 static void shot(Minecraft m,String name){Screenshot.grab(out,name,m.getMainRenderTarget(),msg->System.out.println("DODGE_CAPTURE "+msg.getString()));}
}
