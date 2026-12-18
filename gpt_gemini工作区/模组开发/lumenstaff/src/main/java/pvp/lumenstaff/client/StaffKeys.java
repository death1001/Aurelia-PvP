package pvp.lumenstaff.client;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import pvp.lumenstaff.LumenStaff;
import pvp.lumenstaff.StaffNet;

/** V/B/R remain class keys. Rebinding these staff keys is local to the client. */
@Mod.EventBusSubscriber(modid=LumenStaff.ID,value=Dist.CLIENT)
public final class StaffKeys {
    static KeyMapping key(String name,int code){
        return new KeyMapping("key.lumenstaff."+name,InputConstants.Type.KEYSYM,code,"key.categories.lumenstaff");
    }
    static final KeyMapping[] KEYS={key("orbs",GLFW.GLFW_KEY_Z),key("seal",GLFW.GLFW_KEY_X),key("dragon",GLFW.GLFW_KEY_C)};
    @Mod.EventBusSubscriber(modid=LumenStaff.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){for(var k:KEYS)e.register(k);}
    }
    @SubscribeEvent public static void endTick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        boolean held=mc.player!=null && mc.screen==null && !mc.isPaused() &&
            (mc.player.getMainHandItem().is(LumenStaff.PIERCER.get())||mc.player.getOffhandItem().is(LumenStaff.PIERCER.get()));
        for(int i=0;i<KEYS.length;i++){
            boolean clicked=false;
            while(KEYS[i].consumeClick())clicked=true;
            if(held&&clicked)StaffNet.NET.sendToServer(new StaffNet.Key(i+1));
        }
    }
}
