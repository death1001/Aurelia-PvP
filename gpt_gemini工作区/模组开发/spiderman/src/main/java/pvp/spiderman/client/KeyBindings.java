package pvp.spiderman.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.ability.SpiderTravel;
import pvp.spiderman.ability.SpiderWall;
import pvp.spiderman.network.ModPackets;
import pvp.spiderman.network.SuperJumpPacket;

/** Uses the player's actual remappable movement/jump mappings, including mouse-bound jump. */
@Mod.EventBusSubscriber(modid=SpidermanMod.MODID,value=Dist.CLIENT)
public final class KeyBindings {
    private static LocalPlayer owner;
    private static boolean down,wallInput;
    private static int oldF,oldL,age;
    private KeyBindings(){}
    private static int axis(boolean positive,boolean negative){return (positive?1:0)-(negative?1:0);}
    private static void send(int op,int f,int l){ModPackets.CHANNEL.sendToServer(new SuperJumpPacket(op,f,l));}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onInput(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.START)return;
        Minecraft mc=Minecraft.getInstance();LocalPlayer p=mc.player;
        boolean held=mc.options.keyJump.isDown();
        if(owner!=p){owner=p;down=held;wallInput=false;age=0;return;}
        boolean edge=held && !down;down=held;
        if(p==null || !ClientAbilityState.localTransformed()){wallInput=false;return;}
        boolean accept=mc.screen==null && mc.isWindowActive() && !mc.isPaused() && p.isAlive() && !p.isSpectator()
                && !mc.options.keyShift.isDown() && !p.isPassenger() && !p.getAbilities().flying;
        int f=axis(mc.options.keyUp.isDown(),mc.options.keyDown.isDown());
        int l=axis(mc.options.keyLeft.isDown(),mc.options.keyRight.isDown());
        if(accept && edge)send(p.onGround()?SpiderTravel.GROUND:SpiderTravel.AIR,f,l);
        // Only near actual walls while airborne: a quiet street never generates climb traffic.
        boolean contact=accept && !p.onGround() && (f!=0||l!=0) && !p.isInWaterOrBubble() &&
                SpiderTravel.wall(SpiderWall.contacts(p),SpiderTravel.wish(p.getYRot(),f,l),true)!=null;
        if(contact){
            if(!wallInput || oldF!=f || oldL!=l || ++age>=SpiderTravel.REFRESH){
                send(SpiderTravel.WALL,f,l);age=0;oldF=f;oldL=l;
            }
        }else if(wallInput){send(SpiderTravel.RELEASE,0,0);age=0;}
        wallInput=contact;
    }
}
