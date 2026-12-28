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
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
@Mod.EventBusSubscriber(modid=Dodge.ID,value=Dist.CLIENT) public final class ProbeClient{
 static int count=0;static float before;static double z;static final File out=new File(System.getProperty("taotie.vfx.capture","."));
 static void event(int type){MinecraftForge.EVENT_BUS.post(new InputEvent.Key(GLFW.GLFW_KEY_LEFT_ALT,0,type,0));}
 static void check(String key,boolean ok){System.out.println("STAMINA_CLIENT "+key+"="+ok);if(!ok)throw new AssertionError(key);}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(!Boolean.getBoolean("dodge.qa")||e.phase!=TickEvent.Phase.END)return;var m=Minecraft.getInstance();if(m.player==null||m.level==null||m.screen!=null||!Client.enabled||!m.isWindowActive())return;count++;var pp=EpicFightCapabilities.getEntityPatch(m.player,LocalPlayerPatch.class);if(pp==null)return;
 if(count==320){before=pp.getStamina();z=m.player.getZ();m.options.setCameraType(CameraType.THIRD_PERSON_BACK);event(GLFW.GLFW_PRESS);}
 if(count>=321&&count<=330){event(GLFW.GLFW_REPEAT);if(count==325)shot(m,"stamina.png");}
 if(count==331){event(GLFW.GLFW_RELEASE);System.out.println("STAMINA_CLIENT before="+before+" after="+pp.getStamina()+" displacement="+Math.abs(m.player.getZ()-z));check("left_alt_exact_shared_cost",Math.abs(before-pp.getStamina()-Server.cost(pp))<.05);check("dodge_moved",Math.abs(m.player.getZ()-z)>1);}
 if(count==370)m.stop();}
 static void shot(Minecraft m,String name){Screenshot.grab(out,name,m.getMainRenderTarget(),msg->System.out.println("STAMINA_CAPTURE "+msg.getString()));}
}
