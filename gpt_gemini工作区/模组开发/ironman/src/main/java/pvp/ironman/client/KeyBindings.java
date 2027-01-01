package pvp.ironman.client;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.ironman.network.*;
/** Rebindable movement inputs; send changes and one short lease refresh while airborne. */
@Mod.EventBusSubscriber(modid="ironman",value=Dist.CLIENT)
public final class KeyBindings {
    private static int last=-1,age,lastPress=-100;private static boolean down=false;
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;var m=Minecraft.getInstance();age++;
        if(!ClientAbilityState.localTransformed()||m.player==null||m.player.isCreative()||m.player.isSpectator()||m.player.getAbilities().flying){last=-1;down=false;lastPress=-100;return;}
        boolean active=m.screen==null&&m.isWindowActive();
        var o=m.options;
        boolean jump=active&&o.keyJump.isDown();
        int keys=!active?0:(jump?1:0)|(o.keyUp.isDown()?2:0)|(o.keyDown.isDown()?4:0)|(o.keyLeft.isDown()?8:0)|(o.keyRight.isDown()?16:0)|(o.keyShift.isDown()?32:0);
        if(keys!=last||(!m.player.onGround()&&age%5==0)){ModPackets.CHANNEL.sendToServer(new FlightControlPacket(keys));last=keys;}
        if(jump&&!down){if(age-lastPress<=7){ModPackets.CHANNEL.sendToServer(new SuperJumpPacket());lastPress=-100;}else lastPress=age;}
        down=jump;
    }
}
