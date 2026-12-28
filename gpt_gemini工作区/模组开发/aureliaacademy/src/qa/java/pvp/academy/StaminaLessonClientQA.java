package pvp.academy;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraft.client.*;
import org.lwjgl.glfw.GLFW;
import pvp.academy.client.AcademyClient;
import java.io.File;
@Mod.EventBusSubscriber(modid="aureliaacademy",value=Dist.CLIENT)
public final class StaminaLessonClientQA {
 static String prior="";static int age,cooldown,done;
 static void key(int action){MinecraftForge.EVENT_BUS.post(new InputEvent.Key(GLFW.GLFW_KEY_LEFT_ALT,0,action,0));}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
 if(!Boolean.getBoolean("academy.staminaqa")||e.phase!=TickEvent.Phase.END)return;
 var m=Minecraft.getInstance();if(m.player==null||m.level==null||!m.isWindowActive())return;
 if(cooldown>0)cooldown--;var target=AcademyClient.view().expected();
 if(!target.equals(prior)){age=0;prior=target;if(target.equals("dodge2"))Screenshot.grab(new File(System.getProperty("taotie.vfx.capture",".")),"academy-stamina.png",m.getMainRenderTarget(),msg->System.out.println("ACADEMY_STAMINA_CAPTURE "+msg.getString()));}age++;
 if((target.equals("dodge1")||target.equals("dodge2"))&&age>=20&&cooldown==0){if(m.screen!=null)m.setScreen(null);key(GLFW.GLFW_PRESS);key(GLFW.GLFW_RELEASE);cooldown=20;}
 var integrated=m.getSingleplayerServer();if(integrated!=null&&StaminaLessonQA.stage==3&&++done>20){m.stop();}
 }
}
