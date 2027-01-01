package pvp.pvploot;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Intercept the mapped physical mouse press before Epic Fight or vanilla consume it.
 * No target is required: identical paths for air, attackable entities and blocks.
 * Keyboard remaps also use a press edge, never vanilla's held-use repeats. */
@Mod.EventBusSubscriber(modid="pvploot",value=Dist.CLIENT)
public final class ReconInput {
    private static boolean ready(Minecraft m){return m.screen==null&&m.level!=null&&m.player!=null&&m.getConnection()!=null&&m.isWindowActive()&&ReconAction.held(m.player);}
    static void send(Minecraft m,int button){PvpLootMod.NET.sendToServer(new ReconAction(button,m.player.getInventory().selected));}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void mouse(InputEvent.MouseButton.Pre e){
        var m=Minecraft.getInstance(); if(!ready(m))return;
        int btn=m.options.keyAttack.matchesMouse(e.getButton())?0:m.options.keyUse.matchesMouse(e.getButton())?1:-1;
        if(btn<0)return;
        // Do not intercept releases: older held bindings must be able to release.
        if(e.getAction()==GLFW.GLFW_PRESS){e.setCanceled(true);send(m,btn);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void key(InputEvent.Key e){
        var m=Minecraft.getInstance(); if(!ready(m)||e.getAction()!=GLFW.GLFW_PRESS)return;
        if(m.options.keyAttack.matches(e.getKey(),e.getScanCode()))send(m,0);
        else if(m.options.keyUse.matches(e.getKey(),e.getScanCode()))send(m,1);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void action(InputEvent.InteractionKeyMappingTriggered e){
        var m=Minecraft.getInstance(); if(!ready(m)||(!e.isAttack()&&!e.isUseItem()))return;
        e.setSwingHand(false);e.setCanceled(true);
    }
}